package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.ForwardOfferRequest
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.refdata.server.dao.ApplicationRepository
import com.wutsi.ndopify.security.server.dao.MembershipRepository
import com.wutsi.ndopify.security.server.dao.UserApplicationRepository
import com.wutsi.ndopify.security.server.dao.UserRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A hands the buyer-signed offer to the listing's agent (B), or straight to the owner when he is that agent too. Only
 * the search agent forwards; every refusal writes nothing and sends nothing.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql", "/db/test/offer/HandoffOfferEndpoint.sql"])
class ForwardOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var userDao: UserRepository

    @Autowired
    private lateinit var membershipDao: MembershipRepository

    @Autowired
    private lateinit var applicationDao: ApplicationRepository

    @Autowired
    private lateinit var userApplicationDao: UserApplicationRepository

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @Test
    fun `forwards to the listing agent`() {
        val response = forward(6001, 0)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = offerDao.findById(6001).orElseThrow()
        assertEquals(OfferStatus.WITH_AGENT, offer.status)
        assertNotNull(offer.forwardedAt)
        assertNull(offer.transmittedAt)

        // B hears about it by e-mail (no Telegram chat linked): buyer, number, property and B's page
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        val message = smtp.receivedMessages.single()
        assertEquals("John Doe <john.doe@example.com>", message.allRecipients.single().toString())
        val body = message.content.toString()
        assertTrue(body.contains("OFF-2026-000200"))
        assertTrue(body.contains("Synthetic apartment 120"))
        assertTrue(body.contains("Synthetic Customer"))
        assertTrue(body.contains("https://partner.ndopify.com/mandates/20/offers-received/6001"))
        assertFalse(body.contains("150")) // No figure
    }

    @Test
    fun `own inventory goes straight to the owner`() {
        // The search agent is also listing 121's agent: no B, the owner's e-mail directly
        val response = forward(6002, 0)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = offerDao.findById(6002).orElseThrow()
        assertEquals(OfferStatus.WITH_OWNER, offer.status)
        assertNotNull(offer.transmittedAt)
        assertNull(offer.forwardedAt)

        // #518: the own-inventory collapse transmits straight to the owner, who gets the same deadline
        assertEquals(offer.transmittedAt!!.time + Duration.ofDays(7).toMillis(), offer.ownerDeadline!!.time)

        // The listing mandate's customer, not the buyer (customer 10 / party 100), may sign in on the portal
        assertOwnerMaySignIn("owner@example.com", 102L)

        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        val message = smtp.receivedMessages.single()
        assertEquals("Synthetic Owner <owner@example.com>", message.allRecipients.single().toString())
        assertTrue(message.from.single().toString().startsWith("Kim Possible"))
        val body = message.content.toString()
        assertTrue(body.contains("OFF-2026-000201"))
        assertTrue(body.contains("Synthetic apartment 121"))
        assertTrue(body.contains("https://sign.ndopify.com/offers/00000000-0000-4000-8000-000000006002"))
    }

    @Test
    fun `a second forward is refused`() {
        assertEquals(HttpStatus.OK, forward(6001, 0).statusCode)

        val response = forward(6001, 0)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_BUYER_SIGNED, response.body?.error?.code)
        assertEquals("WITH_AGENT", status(6001))
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
    }

    @Test
    fun `a stale version`() {
        assertRefused(forward(6001, 5), ErrorCode.OFFER_VERSION_CONFLICT)

        assertEquals("BUYER_SIGNED", status(6001))
        assertNull(offerDao.findById(6001).orElseThrow().forwardedAt)
    }

    @Test
    fun `an unapproved search or listing mandate`() {
        jdbc.update("UPDATE T_MANDATE SET status = 'CLOSED' WHERE id = 1")
        assertRefused(forward(6001, 0), ErrorCode.MANDATE_NOT_APPROVED)

        jdbc.update("UPDATE T_MANDATE SET status = 'APPROVED' WHERE id = 1")
        jdbc.update("UPDATE T_MANDATE SET status = 'CLOSED' WHERE id = 20")
        assertRefused(forward(6001, 0), ErrorCode.MANDATE_NOT_APPROVED)

        assertEquals("BUYER_SIGNED", status(6001))
    }

    @Test
    fun `an unpublished listing`() {
        jdbc.update("UPDATE T_LISTING SET status = 'RENTED' WHERE id = 120")

        assertRefused(forward(6001, 0), ErrorCode.LISTING_NOT_PUBLISHED)
    }

    @Test
    fun `refuses the listing agent and an admin`() {
        userId = 12L // B: the listing agent
        assertForbidden(forward(6001, 0))

        userId = 11L
        admin = true
        assertForbidden(forward(6001, 0))
    }

    @Test
    fun `another tenant`() {
        val response = forward(5004, 0)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `no token`() {
        anonymousUser = true

        val response = forward(6001, 0)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }

    private fun forward(id: Long, version: Long): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/offers/$id/forward", ForwardOfferRequest(version = version), ErrorResponse::class.java)

    private fun status(offerId: Long): String =
        jdbc.queryForObject("SELECT status FROM T_OFFER WHERE id = ?", String::class.java, offerId)!!

    private fun assertRefused(response: ResponseEntity<ErrorResponse>, code: String) {
        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
    }

    private fun assertForbidden(response: ResponseEntity<ErrorResponse>) {
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    // The owner may sign in to the e-signature portal: their membership carries that application
    private fun assertOwnerMaySignIn(email: String, partyId: Long) {
        val user = userDao.findByEmailIgnoreCase(email).orElseThrow()
        val membership = membershipDao.findByUser(user)!!
        assertEquals(partyId, membership.party?.id)
        val application = applicationDao.findByCode(ApplicationCode.E_SIGNATURE).get()
        assertEquals(
            1,
            userApplicationDao.findByMembershipAndApplication(membership, application).stream().count(),
        )
    }
}
