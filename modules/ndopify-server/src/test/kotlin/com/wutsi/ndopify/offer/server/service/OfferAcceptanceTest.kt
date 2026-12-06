package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.RelayOfferRefusalRequest
import com.wutsi.ndopify.offer.server.endpoint.AbstractOwnerAnswerEndpointTest
import com.wutsi.ndopify.offer.server.event.OfferOwnerOutcome
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * One acceptance is one transaction: both mandates go `UNDER_OFFER`, every other open offer of the listing closes as
 * `OTHER_OFFER_ACCEPTED` and every other open offer of the buyer's search mandate as `BUYER_ACCEPTED_OTHER_OFFER`, the
 * accepted one stays open. If either mandate left `APPROVED`, nothing is written, not even the owner's signature. Two
 * racing approvals, or an approval racing a relay, end in exactly one outcome.
 */
class OfferAcceptanceTest : AbstractOwnerAnswerEndpointTest() {
    @Test
    fun `parks both mandates`() {
        asOwner { approve(LINK_WITH_OWNER) }

        assertEquals("UNDER_OFFER", mandateStatus(SEARCH_MANDATE))
        assertEquals("UNDER_OFFER", mandateStatus(LISTING_MANDATE))
    }

    @Test
    fun `keeps the accepted open`() {
        asOwner { approve(LINK_WITH_OWNER) }

        assertEquals(OfferStatus.OWNER_APPROVED, OfferStatus.valueOf(status(6006)))
        assertNull(closedAt(6006))
        assertNull(closeReason(6006))
    }

    @Test
    fun `closes the listing's competitors`() {
        asOwner { approve(LINK_WITH_OWNER) }

        // Every other open offer of listing 120, the draft included
        listOf(6001L, 6003L, 6005L, 6101L, 6102L, 6201L).forEach { id ->
            assertEquals("CLOSED_BY_ACCEPTANCE", status(id), "offer $id")
            assertNotNull(closedAt(id), "offer $id")
            assertEquals("OTHER_OFFER_ACCEPTED", closeReason(id), "offer $id")
        }
    }

    @Test
    fun `closes the buyer's other offers`() {
        asOwner { approve(LINK_WITH_OWNER) }

        // The search mandate's open offers on other listings (5001/5002 are awaiting the buyer, 6002 is signed)
        listOf(5001L, 5002L, 6002L).forEach { id ->
            assertEquals("CLOSED_BY_ACCEPTANCE", status(id), "offer $id")
            assertNotNull(closedAt(id), "offer $id")
            assertEquals("BUYER_ACCEPTED_OTHER_OFFER", closeReason(id), "offer $id")
        }
    }

    @Test
    fun `leaves the answered competitor`() {
        asOwner { approve(LINK_WITH_OWNER) }

        assertEquals("OWNER_REFUSED", status(6007)) // Closed before: no closure, no new reason
    }

    @Test
    fun `rolls back when a mandate is not approved`() {
        jdbc.update("UPDATE T_MANDATE SET status = 'ASSIGNED' WHERE id = 20")

        val response = asOwner { approve(LINK_WITH_OWNER) }

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_APPROVED, response.body?.error?.code)
        assertEquals("WITH_OWNER", status(6006))
        assertEquals(0, ownerSignatureCount(6006))
        assertTrue(recorder.events.isEmpty())
        assertEquals("APPROVED", mandateStatus(SEARCH_MANDATE))
        assertEquals("ASSIGNED", mandateStatus(LISTING_MANDATE))
        assertEquals("BUYER_SIGNED", status(6001)) // No competitor closed
        assertTrue(dir.walkTopDown().none { file -> file.name.contains("signature-owner") })
    }

    @Test
    fun `two approvals race`() {
        val owner = client(ApplicationCode.E_SIGNATURE, OWNER_USER)
        val responses = race(
            first = {
                owner.postForEntity(
                    url("/v1/offers/links/$LINK_WITH_OWNER/approve"),
                    request(CONTENT_HASH_WITH_OWNER),
                    ErrorResponse::class.java,
                )
            },
            second = {
                owner.postForEntity(
                    url("/v1/offers/links/$LINK_RACE/approve"),
                    request(CONTENT_HASH_RACE),
                    ErrorResponse::class.java,
                )
            },
        )

        assertEquals(listOf(HttpStatus.OK, HttpStatus.CONFLICT), responses.map { it.statusCode }.sortedBy { status -> status.value() })
        val accepted = listOf(6006L, 6102L).single { id -> status(id) == "OWNER_APPROVED" }
        val closed = listOf(6006L, 6102L).single { id -> id != accepted }
        assertEquals("CLOSED_BY_ACCEPTANCE", status(closed))
        assertEquals("UNDER_OFFER", mandateStatus(SEARCH_MANDATE))
        assertEquals("UNDER_OFFER", mandateStatus(LISTING_MANDATE))
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM T_OFFER_SIGNATURE WHERE role = 'OWNER'", Int::class.java))
        assertEquals(
            listOf(OwnerOutcome(accepted, OfferOwnerOutcome.OWNER_APPROVED)),
            recorder.events.filter { it.offerId in listOf(6006L, 6102L) }.map { OwnerOutcome(it.offerId, it.outcome) },
        )
    }

    @Test
    fun `two approvals on distinct search mandates race`() {
        val owner = client(ApplicationCode.E_SIGNATURE, OWNER_USER)
        val responses = race(
            first = {
                owner.postForEntity(
                    url("/v1/offers/links/$LINK_WITH_OWNER/approve"),
                    request(CONTENT_HASH_WITH_OWNER),
                    ErrorResponse::class.java,
                )
            },
            second = {
                owner.postForEntity(
                    url("/v1/offers/links/$LINK_DISTINCT_MANDATE/approve"),
                    request(CONTENT_HASH_DISTINCT_MANDATE),
                    ErrorResponse::class.java,
                )
            },
        )

        assertEquals(listOf(HttpStatus.OK, HttpStatus.CONFLICT), responses.map { it.statusCode }.sortedBy { it.value() })
        // Two different buyers competing on one listing: one deal, the other offer refused by the acceptance
        val accepted = listOf(6006L, 6201L).single { id -> status(id) == "OWNER_APPROVED" }
        val closed = listOf(6006L, 6201L).single { id -> id != accepted }
        assertEquals("CLOSED_BY_ACCEPTANCE", status(closed))
        assertEquals("OTHER_OFFER_ACCEPTED", closeReason(closed))
        assertEquals("UNDER_OFFER", mandateStatus(LISTING_MANDATE))
        val winnerMandate = if (accepted == 6006L) SEARCH_MANDATE else OTHER_SEARCH_MANDATE
        val loserMandate = if (accepted == 6006L) OTHER_SEARCH_MANDATE else SEARCH_MANDATE
        assertEquals("UNDER_OFFER", mandateStatus(winnerMandate))
        assertEquals("UNDER_OFFER", mandateStatus(LISTING_MANDATE))
        assertEquals("APPROVED", mandateStatus(loserMandate)) // Only the accepted buyer's search is parked
        assertEquals(
            1,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM T_OFFER_SIGNATURE WHERE role = 'OWNER' AND offer_id IN (6006, 6201)",
                Int::class.java,
            ),
        )
        assertEquals(
            listOf(OwnerOutcome(accepted, OfferOwnerOutcome.OWNER_APPROVED)),
            recorder.events.filter { it.offerId in listOf(6006L, 6201L) }.map { OwnerOutcome(it.offerId, it.outcome) },
        )
    }

    @Test
    fun `an approval racing a relay ends once`() {
        val owner = client(ApplicationCode.E_SIGNATURE, OWNER_USER)
        val listingAgent = client(ApplicationCode.PARTNER_CENTRAL, 12L) // B
        val responses = race(
            first = {
                owner.postForEntity(
                    url("/v1/offers/links/$LINK_WITH_OWNER/approve"),
                    request(CONTENT_HASH_WITH_OWNER),
                    ErrorResponse::class.java,
                )
            },
            second = {
                listingAgent.postForEntity(
                    url("/v1/offers/6006/relay-refusal"),
                    RelayOfferRefusalRequest(version = 0, reason = OfferRefusalReason.PRICE),
                    ErrorResponse::class.java,
                )
            },
        )

        assertEquals(listOf(HttpStatus.OK, HttpStatus.CONFLICT), responses.map { it.statusCode }.sortedBy { status -> status.value() })
        assertEquals(1, ownerSignatureCount(6006))
        val event = recorder.events.single { it.offerId == 6006L }
        when (status(6006)) {
            "OWNER_APPROVED" -> {
                assertEquals(OfferOwnerOutcome.OWNER_APPROVED, event.outcome)
                assertEquals("UNDER_OFFER", mandateStatus(SEARCH_MANDATE))
                assertEquals("UNDER_OFFER", mandateStatus(LISTING_MANDATE))
            }

            "OWNER_REFUSED" -> {
                assertEquals(OfferOwnerOutcome.OWNER_REFUSED, event.outcome)
                assertEquals("APPROVED", mandateStatus(SEARCH_MANDATE))
                assertEquals("APPROVED", mandateStatus(LISTING_MANDATE))
            }

            else -> throw AssertionError("unexpected status ${status(6006)}")
        }
    }

    @Test
    fun `a late acceptance is OFFER_EXPIRED and writes nothing`() {
        jdbc.update("UPDATE T_OFFER SET owner_deadline = '2026-01-20 10:00:00' WHERE id = 6006")

        val response = asOwner { approve(LINK_WITH_OWNER) }

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_EXPIRED, response.body?.error?.code)
        assertEquals("WITH_OWNER", status(6006))
        assertEquals(0, ownerSignatureCount(6006))
        assertEquals("APPROVED", mandateStatus(SEARCH_MANDATE))
        assertEquals("APPROVED", mandateStatus(LISTING_MANDATE))
        assertTrue(recorder.events.none { it.offerId == 6006L })
    }

    private data class OwnerOutcome(val offerId: Long, val outcome: Any)

    private fun <T> race(first: () -> T, second: () -> T): List<T> {
        val ready = CountDownLatch(2)
        val go = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        try {
            val futures = listOf(first, second).map { call ->
                executor.submit<T> {
                    ready.countDown()
                    go.await()
                    call()
                }
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS))
            go.countDown()
            return futures.map { future -> future.get(60, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }
    }
}
