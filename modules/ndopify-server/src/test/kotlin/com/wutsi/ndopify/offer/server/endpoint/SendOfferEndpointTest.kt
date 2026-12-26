package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.server.dao.MandateDocumentRepository
import com.wutsi.ndopify.mandate.server.service.document.DocumentDataCodec
import com.wutsi.ndopify.mandate.server.service.document.PaySlipData
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.SendOfferRequest
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.service.OfferHasher
import com.wutsi.ndopify.offer.server.service.OfferSnapshot
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.refdata.server.dao.ApplicationRepository
import com.wutsi.ndopify.security.server.dao.MembershipRepository
import com.wutsi.ndopify.security.server.dao.UserApplicationRepository
import com.wutsi.ndopify.security.server.dao.UserRepository
import com.wutsi.ndopify.util.jpa.JsonHelper
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import java.math.BigDecimal
import java.time.Duration
import java.util.Date
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A sends his DRAFT offer to his customer: it is frozen (terms and the documents' figures), gets a 7-day deadline and a
 * random link, and the buyer receives one e-mail. Only the search mandate's agent may send it, and every refusal
 * writes nothing and sends nothing.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql", "/db/test/offer/SendOfferEndpoint.sql"])
class SendOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var documentDao: MandateDocumentRepository

    @Autowired
    private lateinit var codec: DocumentDataCodec

    @Autowired
    private lateinit var json: JsonHelper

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
    fun `sends a draft`() {
        val before = System.currentTimeMillis()
        val response = send(5001, 0)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = offerDao.findById(5001).orElseThrow()
        assertEquals(OfferStatus.AWAITING_BUYER, offer.status)
        assertNotNull(offer.sentAt)
        assertTrue(offer.sentAt!!.time >= before - 1000)
        // #920: the deadline runs from the first e-mail that left, the send until then
        assertEquals(
            (offer.buyerEmailSentAt ?: offer.sentAt)!!.time + Duration.ofDays(7).toMillis(),
            offer.deadline!!.time,
        )
        assertEquals(offer.linkId, UUID.fromString(offer.linkId).toString()) // A random UUID, never the id
        assertNull(offer.withdrawnAt)
        assertNull(offer.expiredAt)

        // The snapshot keeps the announced documents' projection, in the mandate's order, and the hash covers it
        val snapshot = OfferSnapshot.read(offer.snapshot, json)!!
        assertEquals(listOf(DocumentType.LAND_TITLE, DocumentType.PAY_SLIP), snapshot.documents.map { it.type })
        assertEquals("500000", field(snapshot.documents[1].fields, "grossSalary"))
        assertEquals(OfferHasher.contentHash(offer, snapshot.documents), offer.contentHash)

        // The buyer may now sign in to the e-signature portal
        val user = userDao.findByEmailIgnoreCase("customer@example.com").orElseThrow()
        val membership = membershipDao.findByUser(user)!!
        assertEquals(100L, membership.party?.id)
        val application = applicationDao.findByCode(ApplicationCode.E_SIGNATURE).get()
        assertEquals(1, userApplicationDao.findByMembershipAndApplication(membership, application).stream().count())

        // One e-mail, in the agent's voice, with the link to the offer's page
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
        val mailed = offerDao.findById(5001).orElseThrow()
        val buyerSentAt = assertNotNull(mailed.buyerEmailSentAt)
        assertNotNull(mailed.buyerEmailAttemptAt)
        assertEquals(buyerSentAt.time + Duration.ofDays(7).toMillis(), mailed.deadline!!.time)
        val message = smtp.receivedMessages.single()
        assertEquals("Synthetic Customer <customer@example.com>", message.allRecipients.single().toString())
        assertTrue(message.from.single().toString().startsWith("Kim Possible"))
        assertNull(message.getHeader("Reply-To"))
        val body = message.content.toString()
        assertTrue(body.contains("https://sign.ndopify.com/offers/${offer.linkId}"))
        assertTrue(body.contains("OFF-2026-000100"))
        assertTrue(body.contains("Synthetic apartment 107"))
        assertFalse(body.contains("Synthetic Corp")) // No document figure
        assertFalse(body.contains("Offre synthetique")) // No comment
        assertFalse(body.contains("150 000")) // No term
    }

    @Test
    fun `freezes the figures`() {
        assertEquals(HttpStatus.OK, send(5001, 0).statusCode)

        // A document is re-read, another deleted: the sent offer keeps what was sent
        val document = documentDao.findById(1001).orElseThrow()
        documentDao.save(
            document.copy(
                data = codec.write(
                    PaySlipData(
                        detectedType = "PAY_SLIP",
                        employerName = "Synthetic Corp",
                        employeeName = "Synthetic Person",
                        payMonth = "2026-08",
                        grossSalary = BigDecimal("650000"),
                        netSalary = BigDecimal("500000"),
                        currency = "XAF",
                        valid = true,
                        confidence = 0.9,
                    )
                ),
                modifiedAt = Date(),
            )
        )
        jdbc.update("DELETE FROM T_OFFER_DOCUMENT WHERE document_id = 1002")
        jdbc.update("DELETE FROM T_MANDATE_DOCUMENT WHERE id = 1002")

        val offer = get(5001)
        assertEquals(OfferStatus.AWAITING_BUYER, offer.status)
        assertEquals(listOf(DocumentType.LAND_TITLE, DocumentType.PAY_SLIP), offer.documents.map { it.type })
        assertEquals("500000", field(offer.documents[1].fields, "grossSalary"))
        assertNotNull(offer.sentAt)
        assertNotNull(offer.deadline)
        assertNull(offer.contentHash) // Only the buyer's read carries it
    }

    @Test
    fun `a second send is refused`() {
        assertEquals(HttpStatus.OK, send(5001, 0).statusCode)

        // Even with the version read before the first send: the status is checked first
        assertRefused(sendError(5001, 0), HttpStatus.CONFLICT, ErrorCode.OFFER_NOT_DRAFT, sent = true)
        assertRefused(sendError(5001, 1), HttpStatus.CONFLICT, ErrorCode.OFFER_NOT_DRAFT, sent = true)

        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no email received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "only one email expected")
    }

    @Test
    fun `rejects a stale version`() {
        assertRefused(sendError(5001, 3), HttpStatus.CONFLICT, ErrorCode.OFFER_VERSION_CONFLICT)
    }

    @Test
    fun `rejects an unapproved mandate`() {
        jdbc.update("UPDATE T_MANDATE SET status = 'CLOSED' WHERE id = 1")

        assertRefused(sendError(5001, 0), HttpStatus.CONFLICT, ErrorCode.MANDATE_NOT_APPROVED)
    }

    @Test
    fun `rejects a match no longer accepted`() {
        jdbc.update("UPDATE T_MATCH SET status = 'EXPIRED' WHERE id = 7")

        assertRefused(sendError(5001, 0), HttpStatus.CONFLICT, ErrorCode.MATCH_NOT_ACCEPTED)
    }

    @Test
    fun `rejects an unpublished listing`() {
        jdbc.update("UPDATE T_LISTING SET status = 'RENTED' WHERE id = 107")

        assertRefused(sendError(5001, 0), HttpStatus.CONFLICT, ErrorCode.LISTING_NOT_PUBLISHED)
    }

    @Test
    fun `rejects a document no longer eligible`() {
        jdbc.update("UPDATE T_MANDATE_DOCUMENT SET status = 'FAILED' WHERE id = 1001")

        val response = sendError(5001, 0)

        assertRefused(response, HttpStatus.BAD_REQUEST, ErrorCode.HTTP_INVALID_PARAMETER)
        assertEquals("documentIds", response.body?.error?.parameter?.name)
    }

    @Test
    fun `refuses another agent and an admin`() {
        userId = 12L // Agent 30's
        assertRefused(sendError(5001, 0), HttpStatus.FORBIDDEN, ErrorCode.MANDATE_ACCESS_DENIED)

        userId = 11L
        admin = true
        assertRefused(sendError(5001, 0), HttpStatus.FORBIDDEN, ErrorCode.MANDATE_ACCESS_DENIED)
    }

    @Test
    fun `another tenant`() {
        val response = sendError(5004, 0)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
        assertEquals("DRAFT", jdbc.queryForObject("SELECT status FROM T_OFFER WHERE id = 5004", String::class.java))
    }

    @Test
    fun `unknown offer`() {
        val response = sendError(9999, 0)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `no token`() {
        anonymousUser = true

        assertRefused(sendError(5001, 0), HttpStatus.UNAUTHORIZED, ErrorCode.AUTH_UNAUTHORIZED)
    }

    private fun send(id: Long, version: Long) =
        rest.postForEntity("/v1/offers/$id/send", SendOfferRequest(version = version), Any::class.java)

    private fun sendError(id: Long, version: Long) =
        rest.postForEntity("/v1/offers/$id/send", SendOfferRequest(version = version), ErrorResponse::class.java)

    private fun get(id: Long): Offer =
        rest.getForEntity("/v1/offers/$id", GetOfferResponse::class.java).body!!.offer

    private fun field(fields: List<DocumentField>, key: String): String? =
        fields.firstOrNull { it.key == key }?.value

    // A refusal changes nothing and sends nothing: the offer stays as it was
    private fun assertRefused(
        response: ResponseEntity<ErrorResponse>,
        status: HttpStatus,
        code: String,
        sent: Boolean = false,
    ) {
        assertEquals(status, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        if (!sent) {
            val offer = offerDao.findById(5001).orElseThrow()
            assertEquals(OfferStatus.DRAFT, offer.status)
            assertNull(offer.linkId)
            assertNull(offer.snapshot)
            assertFalse(smtp.waitForIncomingEmail(1000, 1), "no email expected")
        }
    }
}
