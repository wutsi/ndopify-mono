package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.offer.server.endpoint.AbstractAnswerOfferEndpointTest
import com.wutsi.ndopify.offer.server.event.OfferAnswerOutcome
import com.wutsi.ndopify.offer.server.event.OfferOwnerOutcome
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.beans.factory.annotation.Autowired
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The expiry of the offers the buyer didn't answer by their deadline (`AnswerOfferEndpoint.sql`: 5002 is past it),
 * as `OfferJobs.expire` runs it for tenant 1: each offer locked and re-checked, one event per expiry, and its agent
 * (not linked to Telegram) e-mailed once.
 */
class ExpireOfferTest : AbstractAnswerOfferEndpointTest() {
    @Autowired
    private lateinit var service: OfferAnswerService

    @Test
    fun `expires a past-deadline offer`() {
        val before = System.currentTimeMillis()

        assertEquals(1, service.expireDue())

        assertEquals("EXPIRED", status(5002))
        val expiredAt = assertNotNull(expiredAt(5002))
        assertTrue(expiredAt.time >= before - 1000)
        assertEquals("AWAITING_BUYER", status(5001)) // Before its deadline
        assertEquals("BUYER_SIGNED", status(5003))
        assertEquals(
            listOf(OfferAnswerOutcome.EXPIRED),
            recorder.events.filter { it.offerId == 5002L && it.tenantId == 1L }.map { it.outcome },
        )

        // The agent is told once, by e-mail: the number, the property, the outcome and the link, never a figure
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        val message = smtp.receivedMessages.single()
        assertEquals("Kim Possible <kim.possible@example.com>", message.allRecipients.single().toString())
        val body = message.content.toString()
        assertTrue(body.contains("OFF-2026-000101"))
        assertTrue(body.contains("Synthetic apartment 108"))
        assertTrue(body.contains("temps")) // ASCII only: the received body's encoding; the copy is OfferAnsweredMailetTest's
        assertFalse(body.contains("Bonne nouvelle"))
        assertFalse(body.contains("160 000"))
    }

    @Test
    fun `one event per expiry`() {
        assertEquals(1, service.expireDue())
        assertEquals(0, service.expireDue())

        assertEquals(1, recorder.events.size)
    }

    @Test
    fun `the job skips an offer signed meanwhile`() {
        // Found by the job's query, then signed before its lock: re-checked under the lock, it's left alone
        jdbc.update("UPDATE T_OFFER SET deadline = '2026-01-17 10:00:00' WHERE id = 5003")

        assertFalse(service.expire(5003))

        assertEquals("BUYER_SIGNED", status(5003))
        assertNull(expiredAt(5003))
        assertTrue(recorder.events.isEmpty())
    }

    @Test
    fun `expires the owner-stage offer with its expiry date and publishes OWNER_EXPIRED`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'WITH_OWNER', transmitted_at = '2026-01-13 10:00:00', " +
                "owner_deadline = '2026-01-20 10:00:00' WHERE id = 5003",
        )

        assertTrue(service.expire(5003))

        assertEquals("EXPIRED", status(5003))
        assertNotNull(expiredAt(5003))
        assertEquals(
            listOf(OfferOwnerOutcome.OWNER_EXPIRED),
            recorder.events.filter { it.offerId == 5003L }.map { it.outcome },
        )
    }

    @Test
    fun `the run expires both stages`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'WITH_OWNER', transmitted_at = '2026-01-13 10:00:00', " +
                "owner_deadline = '2026-01-20 10:00:00' WHERE id = 5003",
        )

        assertEquals(2, service.expireDue())

        assertEquals("EXPIRED", status(5002)) // the buyer's
        assertEquals("EXPIRED", status(5003)) // the owner's
    }

    @Test
    fun `an owner-stage offer is expired once`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'WITH_OWNER', transmitted_at = '2026-01-13 10:00:00', " +
                "owner_deadline = '2026-01-20 10:00:00' WHERE id = 5003",
        )

        assertTrue(service.expire(5003))
        assertFalse(service.expire(5003))

        assertEquals(1, recorder.events.count { it.offerId == 5003L })
    }

    @Test
    fun `two runs racing one owner-stage offer end in one outcome`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'WITH_OWNER', transmitted_at = '2026-01-13 10:00:00', " +
                "owner_deadline = '2026-01-20 10:00:00' WHERE id = 5003",
        )

        // Two transactions lock the same offer: the loser re-reads it EXPIRED and writes nothing
        val outcomes = race({ service.expire(5003) }, { service.expire(5003) })

        assertEquals(1, outcomes.count { it })
        assertEquals(1, recorder.events.count { it.offerId == 5003L })
        assertEquals("EXPIRED", status(5003))
    }

    @Test
    fun `an offer before its deadline is not expired`() {
        assertFalse(service.expire(5001))
        assertFalse(service.expire(9999))

        assertEquals("AWAITING_BUYER", status(5001))
        assertTrue(recorder.events.isEmpty())
    }

    private fun expiredAt(id: Long): Date? =
        jdbc.queryForObject("SELECT expired_at FROM T_OFFER WHERE id = ?", Date::class.java, id)

    private fun <T> race(first: () -> T, second: () -> T): List<T> {
        val ready = CountDownLatch(2)
        val go = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        try {
            val futures = listOf(first, second).map { call ->
                executor.submit<T> {
                    // As the job does: a fresh thread inherits no tenant, and the filter fails closed
                    TenantContext.set(TENANT_ID)
                    try {
                        ready.countDown()
                        go.await()
                        call()
                    } finally {
                        TenantContext.remove()
                    }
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
