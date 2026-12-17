package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The agent home's ended offers (`GET /v1/offers/home`): every ended outcome whose ending date is within the
 * configured default 7-day grace window, beside the live offers, summaries only. Buyer-side endings stay the search
 * agent's alone; own-inventory offers appear in sent only.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/OfferReceivedEndpoint.sql",
        "/db/test/offer/HomeEndedOffer.sql",
    ]
)
class HomeEndedOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    private fun home(agentId: Long): SearchAgentOffersResponse =
        rest.getForEntity("/v1/offers/home?agent-id=$agentId", SearchAgentOffersResponse::class.java).body!!

    @Test
    fun `AC2 - every ended outcome is returned in the home reads, and buyer-side endings never reach Reçues`() {
        val sent = home(20).sent
        val sentById = sent.associateBy { it.id }

        val expectedEnded = listOf(7101L, 7102L, 7103L, 7104L, 7105L, 7106L, 7107L, 7108L, 7110L, 7111L, 7112L) +
            (7201L..7208L).toList() + 7210L
        assertTrue(sentById.keys.containsAll(expectedEnded))
        assertEquals(OfferStatus.BUYER_REFUSED, sentById[7101L]!!.status)
        assertEquals(OfferStatus.WITHDRAWN, sentById[7102L]!!.status)
        assertEquals(OfferStatus.OWNER_REFUSED, sentById[7103L]!!.status)
        assertEquals(OfferStatus.CLOSED_BY_ACCEPTANCE, sentById[7104L]!!.status)
        assertEquals(OfferStatus.OWNER_APPROVED, sentById[7105L]!!.status)
        assertEquals(OfferStatus.OWNER_APPROVED, sentById[7106L]!!.status)
        assertEquals(OfferStatus.EXPIRED, sentById[7107L]!!.status)
        assertEquals(OfferStatus.EXPIRED, sentById[7108L]!!.status)
        assertEquals(OfferStatus.EXPIRED, sentById[7110L]!!.status)
        assertEquals(OfferStatus.BUYER_REFUSED, sentById[7111L]!!.status)
        assertEquals(OfferStatus.BUYER_REFUSED, sentById[7112L]!!.status)
        assertEquals(OfferStatus.OWNER_REFUSED, sentById[7210L]!!.status)
        // Live sent offers stay beside the ended ones
        assertEquals(
            listOf(7004L, 7003L, 7002L, 7001L, 5002L, 5001L),
            sent.filter { it.id < 7000L || it.id in 7001L..7004L }.map { it.id },
        )

        userId = 12L // Agent 30, the listing's agent
        val received = home(30).received
        assertEquals(
            listOf(7210L, 7205L, 7204L, 7203L, 7202L, 7201L, 7108L, 7106L, 7105L, 7104L, 7103L, 7002L),
            received.map { it.id },
        )
        assertTrue(
            received.none {
                it.id in listOf(7206L, 7207L, 7208L, 7209L, 7101L, 7102L, 7107L, 7109L, 7110L, 7111L, 7112L)
            },
        )
        assertTrue(home(20).received.none { it.id == 7110L })
        // 7109 and 7209 are 8 days old: outside the default 7-day window
        assertFalse(home(20).sent.any { it.id == 7109L || it.id == 7209L })
        assertFalse(home(30).received.any { it.id == 7209L })
    }

    @Test
    fun `AC2 - an ended offer outside the default window is excluded`() {
        assertFalse(home(20).sent.any { it.id == 7109L })
        assertFalse(home(20).sent.any { it.id == 7209L })
        assertFalse(home(20).sent.any { it.id == 7005L || it.id == 7006L })

        userId = 12L
        val received = home(30).received
        assertFalse(received.any { it.id == 7209L })
        assertFalse(received.any { it.id == 7005L })
        assertFalse(received.any { it.id == 7006L })
    }

    @Test
    fun `AC4 - the default 7-day window includes recent endings and excludes older ones`() {
        val sent = home(20).sent.map { it.id }
        assertTrue(sent.containsAll(listOf(7101L, 7102L, 7107L, 7108L, 7111L, 7112L, 7201L, 7203L)))
        assertFalse(sent.any { it == 7109L || it == 7209L })

        userId = 12L
        val received = home(30).received.map { it.id }
        assertTrue(received.containsAll(listOf(7103L, 7108L, 7201L, 7202L, 7204L, 7210L)))
        assertFalse(received.any { it == 7209L })
    }

    @Test
    fun `AC7 - default window keeps an offer ended 5 days ago, drops 8`() {
        val sent = home(20).sent.map { it.id }
        assertTrue(sent.contains(7111L))
        assertFalse(sent.contains(7109L))
        assertFalse(sent.contains(7209L))

        userId = 12L
        val received = home(30).received.map { it.id }
        assertFalse(received.contains(7209L))
    }

    @Test
    fun `AC6 - the home read keeps its access, tenant and summary guarantees`() {
        val missing = rest.getForEntity("/v1/offers/home", ErrorResponse::class.java)
        assertEquals(HttpStatus.BAD_REQUEST, missing.statusCode)
        assertEquals(ErrorCode.HTTP_MISSING_PARAMETER, missing.body?.error?.code)
        assertEquals("agent-id", missing.body?.error?.parameter?.name)

        val blank = rest.getForEntity("/v1/offers/home?agent-id=", ErrorResponse::class.java)
        assertEquals(HttpStatus.BAD_REQUEST, blank.statusCode)
        assertEquals(ErrorCode.HTTP_MISSING_PARAMETER, blank.body?.error?.code)
        assertEquals("agent-id", blank.body?.error?.parameter?.name)

        anonymousUser = true
        val anonymous = rest.getForEntity("/v1/offers/home?agent-id=20", ErrorResponse::class.java)
        assertEquals(HttpStatus.UNAUTHORIZED, anonymous.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, anonymous.body?.error?.code)
        anonymousUser = false

        val body = rest.getForEntity("/v1/offers/home?agent-id=20", String::class.java).body!!
        assertFalse(body.contains("advanceRent"))
        assertFalse(body.contains("securityDeposit"))
        assertFalse(body.contains("leaseTerm"))
        assertFalse(body.contains("comment"))
        assertFalse(body.contains("documentIds"))
        assertFalse(body.contains("customer@example.com"))
        assertFalse(body.contains("other.customer@example.com"))

        val other = rest.getForEntity("/v1/offers/home?agent-id=30", ErrorResponse::class.java)
        assertEquals(HttpStatus.FORBIDDEN, other.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, other.body?.error?.code)

        val admin = asAdmin {
            rest.getForEntity("/v1/offers/home?agent-id=30", SearchAgentOffersResponse::class.java)
        }
        assertEquals(HttpStatus.OK, admin.statusCode)
        assertTrue(admin.body!!.received.any { it.id == 7201L })

        userId = 21L
        overrideTenantId = 2L
        val tenant2 = home(90)
        assertEquals(listOf(5004L), tenant2.sent.map { it.id })
        assertEquals(emptyList(), tenant2.received)

        val otherAgentOfTenant2 = rest.getForEntity("/v1/offers/home?agent-id=20", ErrorResponse::class.java)
        assertEquals(HttpStatus.FORBIDDEN, otherAgentOfTenant2.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, otherAgentOfTenant2.body?.error?.code)
    }
}
