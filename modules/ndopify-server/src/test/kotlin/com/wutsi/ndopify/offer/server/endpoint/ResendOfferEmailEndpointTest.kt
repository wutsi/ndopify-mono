package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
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
 * The Agent's resend of the waiting customer's e-mail (#920): A resends the buyer's while the offer awaits the buyer
 * (`AWAITING_BUYER`), B the owner's while it awaits the owner (`WITH_OWNER`); only that side's agent may, at most once
 * per the minimum interval, before the customer's deadline. An offer awaiting no answer is refused; every refusal
 * writes nothing and sends nothing.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/HandoffOfferEndpoint.sql",
        "/db/test/offer/ResendOfferEmailEndpoint.sql",
    ],
)
class ResendOfferEmailEndpointTest : AbstractOfferEndpointTest() {
    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var tenantService: TenantService

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @BeforeEach
    fun setUpSearchAgent() {
        userId = 11L // A, the search agent
    }

    @Test
    fun `AC3 - A resends the buyer's e-mail while the offer awaits the buyer`() {
        val provisional = assertNotNull(offerDao.findById(6101).orElseThrow().deadline)
        val before = System.currentTimeMillis()

        val response = resend(6101)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        val message = smtp.receivedMessages.single()
        assertEquals("Synthetic Customer <customer@example.com>", message.allRecipients.single().toString())
        assertTrue(message.from.single().toString().startsWith("Kim Possible"))
        val offer = offerDao.findById(6101).orElseThrow()
        assertNotNull(offer.buyerEmailAttemptAt)
        val sentAt = assertNotNull(offer.buyerEmailSentAt)
        assertTrue(sentAt.time >= before - 1000)
        assertEquals(sentAt.time + Duration.ofDays(7).toMillis(), offer.deadline!!.time)
        val body = message.content.toString()
        assertTrue(body.contains("OFF-2026-000301"))
        assertTrue(body.contains("https://sign.ndopify.com/offers/00000000-0000-4000-8000-000000006101"))
        val anchored = printed(Date(sentAt.time + Duration.ofDays(7).toMillis()))
        assertTrue(body.contains(anchored), "expected the anchored deadline $anchored in the e-mail body")
        assertFalse(body.contains(printed(provisional)), "the provisional deadline must not show in the e-mail body")
    }

    @Test
    fun `AC2 - B resends the owner's e-mail while the offer awaits the owner`() {
        userId = 12L // B, the listing's agent
        val before = System.currentTimeMillis()

        val response = resend(6105)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        val message = smtp.receivedMessages.single()
        assertEquals("Synthetic Owner <owner@example.com>", message.allRecipients.single().toString())
        assertTrue(message.from.single().toString().startsWith("John Doe"))
        val body = message.content.toString()
        assertTrue(body.contains("OFF-2026-000305"))
        assertTrue(body.contains("https://sign.ndopify.com/offers/00000000-0000-4000-8000-000000006105"))
        val offer = offerDao.findById(6105).orElseThrow()
        assertNotNull(offer.ownerEmailAttemptAt)
        val sentAt = assertNotNull(offer.ownerEmailSentAt)
        assertTrue(sentAt.time >= before - 1000)
        assertEquals(sentAt.time + Duration.ofDays(7).toMillis(), offer.ownerDeadline!!.time)
    }

    @Test
    fun `AC6 - a resend of an e-mail that already left sends it again and keeps the deadline`() {
        val before = offerDao.findById(6103).orElseThrow()
        val deadline = assertNotNull(before.deadline)
        val sentAt = assertNotNull(before.buyerEmailSentAt)
        val now = System.currentTimeMillis()

        val response = resend(6103)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        val offer = offerDao.findById(6103).orElseThrow()
        assertEquals(deadline, offer.deadline)
        assertEquals(sentAt, offer.buyerEmailSentAt)
        assertTrue(offer.buyerEmailAttemptAt!!.after(sentAt))
        val body = smtp.receivedMessages.single().content.toString()
        assertTrue(body.contains(printed(deadline)), "expected the stored deadline ${printed(deadline)} in the e-mail body")
        assertFalse(
            body.contains(printed(Date(now + Duration.ofDays(7).toMillis()))),
            "a resend must not show a newly anchored deadline",
        )
    }

    @Test
    fun `AC4 - a resend inside the minimum interval is refused`() {
        val attemptBefore = offerDao.findById(6102).orElseThrow().buyerEmailAttemptAt

        assertRefused(resend(6102), ErrorCode.OFFER_RATE_LIMITED)

        val offer = offerDao.findById(6102).orElseThrow()
        assertEquals(attemptBefore, offer.buyerEmailAttemptAt)
        assertNull(offer.buyerEmailSentAt)
    }

    @Test
    fun `AC4 - a resend after the minimum interval is allowed`() {
        jdbc.update(
            "UPDATE T_OFFER SET buyer_email_attempt_at = UTC_TIMESTAMP() - INTERVAL 16 MINUTE WHERE id = 6102",
        )
        val before = System.currentTimeMillis()

        val response = resend(6102)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        val offer = offerDao.findById(6102).orElseThrow()
        val sentAt = assertNotNull(offer.buyerEmailSentAt)
        assertTrue(sentAt.time >= before - 1000)
        assertEquals(sentAt.time + Duration.ofDays(7).toMillis(), offer.deadline!!.time)
    }

    @Test
    fun `AC4 - an owner resend inside the minimum interval is refused`() {
        userId = 12L // B, the listing's agent
        val attemptBefore = offerDao.findById(6108).orElseThrow().ownerEmailAttemptAt

        assertRefused(resend(6108), ErrorCode.OFFER_RATE_LIMITED)

        val offer = offerDao.findById(6108).orElseThrow()
        assertEquals(attemptBefore, offer.ownerEmailAttemptAt)
        assertNull(offer.ownerEmailSentAt)
    }

    @Test
    fun `AC4 - an owner resend after the minimum interval is allowed`() {
        userId = 12L // B, the listing's agent
        jdbc.update(
            "UPDATE T_OFFER SET owner_email_attempt_at = UTC_TIMESTAMP() - INTERVAL 16 MINUTE WHERE id = 6108",
        )
        val before = System.currentTimeMillis()

        val response = resend(6108)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        assertEquals(
            "Synthetic Owner <owner@example.com>",
            smtp.receivedMessages.single().allRecipients.single().toString(),
        )
        val offer = offerDao.findById(6108).orElseThrow()
        val sentAt = assertNotNull(offer.ownerEmailSentAt)
        assertTrue(sentAt.time >= before - 1000)
        assertEquals(sentAt.time + Duration.ofDays(7).toMillis(), offer.ownerDeadline!!.time)
    }

    @Test
    fun `AC4 - a recent buyer attempt does not throttle the owner's resend`() {
        userId = 12L // B, the listing's agent
        val before = System.currentTimeMillis()

        val response = resend(6105)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        val offer = offerDao.findById(6105).orElseThrow()
        assertNotNull(offer.ownerEmailAttemptAt)
        val sentAt = assertNotNull(offer.ownerEmailSentAt)
        assertTrue(sentAt.time >= before - 1000)
    }

    @Test
    fun `AC3 - an offer awaiting no answer is refused`() {
        assertRefused(resend(6107), ErrorCode.OFFER_NOT_AWAITING_ANSWER)

        userId = 12L // B, on the same offer received from the listing side
        assertRefused(resend(6107), ErrorCode.OFFER_NOT_AWAITING_ANSWER)

        userId = 11L // A, on a DRAFT
        assertRefused(resend(5001), ErrorCode.OFFER_NOT_AWAITING_ANSWER)
    }

    @Test
    fun `AC3 - past the customer's deadline is refused expired`() {
        assertRefused(resend(6104), ErrorCode.OFFER_EXPIRED)

        userId = 12L // B, past the owner's deadline
        assertRefused(resend(6106), ErrorCode.OFFER_EXPIRED)
    }

    @Test
    fun `AC3 - the other side's agent, another agent and an admin are refused`() {
        userId = 12L // B on 6101, awaiting the buyer
        assertForbidden(resend(6101))

        userId = 11L // A on 6105, awaiting the owner
        assertForbidden(resend(6105))

        userId = 13L // another agent of the tenant
        assertForbidden(resend(6101))
        assertForbidden(resend(6105))

        admin = true // an admin has no bypass
        assertForbidden(resend(6101))
        assertForbidden(resend(6105))
    }

    @Test
    fun `an unknown offer and another tenant's offer are not found`() {
        assertNotFound(resend(9999))
        assertNotFound(resend(5004))
    }

    @Test
    fun `no token`() {
        anonymousUser = true

        val response = resend(6101)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
    }

    private fun resend(id: Long): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/offers/$id/resend-email", null, ErrorResponse::class.java)

    // How the server's tenant formatter prints a date in the buyer's e-mail
    private fun printed(date: Date): String = TenantFormatter(tenantService.findById(1L)).date(date)

    private fun assertRefused(response: ResponseEntity<ErrorResponse>, code: String) {
        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
    }

    private fun assertForbidden(response: ResponseEntity<ErrorResponse>) {
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
    }

    private fun assertNotFound(response: ResponseEntity<ErrorResponse>) {
        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
    }
}
