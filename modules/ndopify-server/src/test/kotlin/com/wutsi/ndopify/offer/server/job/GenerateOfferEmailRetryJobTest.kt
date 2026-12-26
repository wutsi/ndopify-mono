package com.wutsi.ndopify.offer.server.job

import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.offer.server.domain.OfferEmailSide
import com.wutsi.ndopify.offer.server.service.OfferEmailService
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import java.time.Duration
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The Offer e-mail retry job (#920) recomputes each tenant's waiting offers from the recorded delivery state: fixtures
 * cover a never-attempted buyer, a recent attempt, an already-recorded buyer send, a late offer, a never-attempted
 * owner, an already-recorded owner send and tenant 2's offer.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/HandoffOfferEndpoint.sql",
        "/db/test/offer/OfferEmailRetryJob.sql",
    ],
)
class GenerateOfferEmailRetryJobTest : BaseEndpointIntegrationTest() {
    @Autowired
    private lateinit var jobs: OfferJobs

    @Autowired
    private lateinit var service: OfferEmailService

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var tenantService: TenantService

    @Test
    fun `AC5 - sends again each tenant's waiting e-mails that never left`() {
        val provisionalDeadline = assertNotNull(date("deadline", 6201L))
        val before = System.currentTimeMillis()

        jobs.emailRetry()

        assertTrue(smtp.waitForIncomingEmail(5000, 3), "three emails expected")
        assertFalse(smtp.waitForIncomingEmail(1000, 4), "only three emails expected")
        assertEquals(
            setOf(
                "Synthetic Customer <customer@example.com>", // 6201: tenant 1's buyer
                "Synthetic Owner <owner@example.com>", // 6205: tenant 1's owner
                "Two Customer <tenant2.customer@example.com>", // 6207: tenant 2's buyer
            ),
            smtp.receivedMessages.map { it.allRecipients.single().toString() }.toSet(),
        )
        val buyerSentAt = assertNotNull(date("buyer_email_sent_at", 6201L))
        assertTrue(buyerSentAt.time >= before - 1000)
        assertEquals(
            buyerSentAt.time + Duration.ofDays(7).toMillis(),
            assertNotNull(date("deadline", 6201L)).time,
        )
        val ownerSentAt = assertNotNull(date("owner_email_sent_at", 6205L))
        assertEquals(
            ownerSentAt.time + Duration.ofDays(7).toMillis(),
            assertNotNull(date("owner_deadline", 6205L)).time,
        )
        assertNull(date("buyer_email_sent_at", 6202L))
        assertNotNull(date("buyer_email_sent_at", 6203L))
        assertNull(date("buyer_email_sent_at", 6204L))
        assertNotNull(date("owner_email_sent_at", 6206L))
        assertNotNull(date("buyer_email_sent_at", 6207L))

        // The buyer's e-mail shows the anchored deadline, not the provisional one it was waiting on
        val formatter = TenantFormatter(tenantService.findById(1L))
        val anchoredDate = formatter.date(Date(buyerSentAt.time + Duration.ofDays(7).toMillis()))
        val provisionalDate = formatter.date(provisionalDeadline)
        val buyerMail = smtp.receivedMessages.single {
            it.allRecipients.single().toString() == "Synthetic Customer <customer@example.com>"
        }
        val body = buyerMail.content.toString()
        assertTrue(body.contains(anchoredDate), "expected the anchored deadline $anchoredDate in the buyer's e-mail")
        assertFalse(body.contains(provisionalDate), "the provisional deadline $provisionalDate must not show")
    }

    @Test
    fun `AC5 - attempts an offer again once the retry interval has passed`() {
        jdbc.update(
            "UPDATE T_OFFER SET buyer_email_attempt_at = UTC_TIMESTAMP() - INTERVAL 16 MINUTE WHERE id = 6202",
        )
        val before = System.currentTimeMillis()

        jobs.emailRetry()

        assertTrue(smtp.waitForIncomingEmail(5000, 4), "four emails expected")
        assertFalse(smtp.waitForIncomingEmail(1000, 5), "only four emails expected")
        val buyerSentAt = assertNotNull(date("buyer_email_sent_at", 6202L))
        assertTrue(buyerSentAt.time >= before - 1000)
        assertEquals(
            buyerSentAt.time + Duration.ofDays(7).toMillis(),
            assertNotNull(date("deadline", 6202L)).time,
        )
    }

    @Test
    fun `AC6 - nothing is sent on the next run`() {
        jobs.emailRetry()
        assertTrue(smtp.waitForIncomingEmail(5000, 3), "three emails expected")

        jobs.emailRetry()

        assertFalse(smtp.waitForIncomingEmail(1000, 4), "no more email expected")
    }

    @Test
    fun `AC7 - the deadline runs from the first e-mail that leaves`() {
        jobs.emailRetry()
        assertTrue(smtp.waitForIncomingEmail(5000, 3), "three emails expected")
        val buyerSentAt = assertNotNull(date("buyer_email_sent_at", 6201L))
        val buyerDeadline = assertNotNull(date("deadline", 6201L))
        assertEquals(buyerSentAt.time + Duration.ofDays(7).toMillis(), buyerDeadline.time)
        val ownerSentAt = assertNotNull(date("owner_email_sent_at", 6205L))
        val ownerDeadline = assertNotNull(date("owner_deadline", 6205L))
        assertEquals(ownerSentAt.time + Duration.ofDays(7).toMillis(), ownerDeadline.time)

        // A later resend of each side keeps both the recorded sent time and the deadline
        TenantContext.set(1L)
        try {
            assertTrue(service.deliver(6201L, OfferEmailSide.BUYER))
            assertTrue(service.deliver(6205L, OfferEmailSide.OWNER))
        } finally {
            TenantContext.remove()
        }
        assertTrue(smtp.waitForIncomingEmail(5000, 5), "two more emails expected")
        assertFalse(smtp.waitForIncomingEmail(1000, 6), "only five emails expected")
        assertEquals(buyerSentAt, date("buyer_email_sent_at", 6201L))
        assertEquals(buyerDeadline, date("deadline", 6201L))
        assertEquals(ownerSentAt, date("owner_email_sent_at", 6205L))
        assertEquals(ownerDeadline, date("owner_deadline", 6205L))
    }

    @Test
    fun `AC8 - an offer whose e-mail was already recorded is left alone`() {
        val attemptBefore = date("buyer_email_attempt_at", 6203L)
        val buyerSentBefore = date("buyer_email_sent_at", 6203L)
        val ownerSentBefore = date("owner_email_sent_at", 6206L)

        jobs.emailRetry()

        assertTrue(smtp.waitForIncomingEmail(5000, 3), "three emails expected")
        assertEquals(attemptBefore, date("buyer_email_attempt_at", 6203L))
        assertNotNull(attemptBefore)
        assertEquals(buyerSentBefore, date("buyer_email_sent_at", 6203L))
        assertNotNull(buyerSentBefore)
        assertEquals(ownerSentBefore, date("owner_email_sent_at", 6206L))
        assertNotNull(ownerSentBefore)
    }

    @Test
    fun `a tenant's run leaves the other tenant's offer alone`() {
        TenantContext.set(1L)
        try {
            assertEquals(2, service.retryFailed())
        } finally {
            TenantContext.remove()
        }

        assertNotNull(date("buyer_email_sent_at", 6201L))
        assertNull(date("buyer_email_sent_at", 6207L), "tenant 2's offer untouched by tenant 1's run")
    }

    // Read with SQL rather than the repository, whose queries are filtered by the tenant
    private fun date(column: String, offerId: Long): Date? =
        jdbc.queryForObject("SELECT $column FROM T_OFFER WHERE id = ?", Date::class.java, offerId)
}
