package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.TransmitOfferRequest
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.refdata.server.dao.ApplicationRepository
import com.wutsi.ndopify.security.server.dao.MembershipRepository
import com.wutsi.ndopify.security.server.dao.UserApplicationRepository
import com.wutsi.ndopify.security.server.dao.UserRepository
import org.junit.jupiter.api.BeforeEach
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
 * B transmits the offer received from A to the owner of the listing. Only B may, and only once it reached him; every
 * refusal writes nothing and sends nothing.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql", "/db/test/offer/HandoffOfferEndpoint.sql"])
class TransmitOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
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

    @BeforeEach
    fun setUpListingAgent() {
        userId = 12L // B, the listing agent
    }

    @Test
    fun `transmits to the owner`() {
        val response = transmit(6003, 0)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = offerDao.findById(6003).orElseThrow()
        assertEquals(OfferStatus.WITH_OWNER, offer.status)
        assertNotNull(offer.transmittedAt)

        // #518: the owner has seven days from the transmission to answer
        assertEquals(offer.transmittedAt!!.time + Duration.ofDays(7).toMillis(), offer.ownerDeadline!!.time)

        // The listing mandate's customer (customer 12 / party 102), not the search mandate's buyer, may sign in
        assertOwnerMaySignIn("owner@example.com", 102L)

        // The owner's e-mail in B's voice, on the listing mandate's conversation, with the portal link
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        val message = smtp.receivedMessages.single()
        assertEquals("Synthetic Owner <owner@example.com>", message.allRecipients.single().toString())
        assertTrue(message.from.single().toString().startsWith("John Doe"))
        assertNull(message.getHeader("Reply-To"))
        val body = message.content.toString()
        assertTrue(body.contains("OFF-2026-000202"))
        assertTrue(body.contains("Synthetic apartment 120"))
        assertTrue(body.contains("https://sign.ndopify.com/offers/00000000-0000-4000-8000-000000006003"))
        assertFalse(body.contains("150")) // No figure
    }

    @Test
    fun `a second transmit is refused`() {
        assertEquals(HttpStatus.OK, transmit(6003, 0).statusCode)

        val response = transmit(6003, 0)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_WITH_AGENT, response.body?.error?.code)
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
    }

    @Test
    fun `a forward not received`() {
        // The offer is still signed by the buyer only: it never reached B
        assertRefused(transmit(6001, 0), ErrorCode.OFFER_NOT_WITH_AGENT)

        assertEquals("BUYER_SIGNED", status(6001))
        assertNull(offerDao.findById(6001).orElseThrow().transmittedAt)
    }

    @Test
    fun `a stale version`() {
        assertRefused(transmit(6003, 5), ErrorCode.OFFER_VERSION_CONFLICT)

        assertEquals("WITH_AGENT", status(6003))
        assertNull(offerDao.findById(6003).orElseThrow().transmittedAt)
    }

    @Test
    fun `an unapproved listing mandate or unpublished listing`() {
        jdbc.update("UPDATE T_MANDATE SET status = 'CLOSED' WHERE id = 20")
        assertRefused(transmit(6003, 0), ErrorCode.MANDATE_NOT_APPROVED)

        jdbc.update("UPDATE T_MANDATE SET status = 'APPROVED' WHERE id = 20")
        jdbc.update("UPDATE T_LISTING SET status = 'RENTED' WHERE id = 120")
        assertRefused(transmit(6003, 0), ErrorCode.LISTING_NOT_PUBLISHED)

        assertEquals("WITH_AGENT", status(6003))
    }

    @Test
    fun `refuses the search agent and an admin`() {
        userId = 11L // A: the search agent
        assertForbidden(transmit(6003, 0))

        userId = 12L
        admin = true
        assertForbidden(transmit(6003, 0))
    }

    @Test
    fun `another tenant`() {
        val response = transmit(5004, 0)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    private fun transmit(id: Long, version: Long): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/offers/$id/transmit", TransmitOfferRequest(version = version), ErrorResponse::class.java)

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
