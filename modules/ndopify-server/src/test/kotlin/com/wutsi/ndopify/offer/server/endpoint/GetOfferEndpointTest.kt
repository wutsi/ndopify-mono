package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.server.dao.MandateDocumentRepository
import com.wutsi.ndopify.mandate.server.service.document.DocumentDataCodec
import com.wutsi.ndopify.mandate.server.service.document.PaySlipData
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * An offer's page: its terms, and the current figures of the mandate documents it announces (never a stored copy).
 * Its search agent, its listing agent or an admin may read it; only the search agent receives the announced document
 * ids, and B reads the frozen projection without the buyer's contact.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/OfferReceivedEndpoint.sql",
    ]
)
class GetOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var documentDao: MandateDocumentRepository

    @Autowired
    private lateinit var codec: DocumentDataCodec

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @Test
    fun `returns the terms and the live document figures`() {
        val offer = get(5001)

        assertEquals("OFF-2026-000100", offer.number)
        assertEquals(OfferStatus.DRAFT, offer.status)
        assertEquals(1, offer.mandateId)
        assertEquals(7, offer.matchId)
        assertEquals(107, offer.listingId)
        assertEquals(ListingType.RENTAL, offer.listingType)
        assertEquals(150000, offer.price.amount)
        assertEquals("XAF", offer.price.currency)
        assertEquals(PeriodicityType.MONTHLY, offer.price.periodicity)
        assertEquals(1, offer.advanceRent)
        assertEquals(2, offer.securityDeposit)
        assertEquals(6, offer.leaseTerm)
        assertEquals("Offre synthetique", offer.comment)

        // In the mandate's order: document 1002 then 1001
        assertEquals(listOf(DocumentType.LAND_TITLE, DocumentType.PAY_SLIP), offer.documents.map { it.type })
        assertEquals("Titre foncier synthetique", offer.documents[0].title)
        assertEquals("TF-SYNTH-001", field(offer.documents[0].fields, "titleNumber"))
        assertEquals(LocalDate.of(2026, 2, 1), offer.documents[0].issuedAt)
        assertEquals("Synthetic Corp", field(offer.documents[1].fields, "employerName"))
        assertEquals("500000", field(offer.documents[1].fields, "grossSalary"))

        // The document is re-read: the offer shows the new figure, never a stored copy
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

        assertEquals("650000", field(get(5001).documents[1].fields, "grossSalary"))
    }

    @Test
    fun `an offer past its deadline reads expired before the job runs`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'AWAITING_BUYER', deadline = '2026-01-17 10:00:00' WHERE id = 5001",
        )

        assertEquals(OfferStatus.EXPIRED, get(5001).status)
        // Nothing is written: the job closes it
        val stored = jdbc.queryForObject("SELECT status FROM T_OFFER WHERE id = 5001", String::class.java)
        assertEquals("AWAITING_BUYER", stored)
    }

    @Test
    fun `leaves out a deleted document`() {
        jdbc.update("DELETE FROM T_OFFER_DOCUMENT WHERE document_id = 1002")
        jdbc.update("DELETE FROM T_MANDATE_DOCUMENT WHERE id = 1002")

        val offer = get(5001)

        assertEquals(listOf(DocumentType.PAY_SLIP), offer.documents.map { it.type })
    }

    @Test
    fun `returns documentIds only to the agent`() {
        assertEquals(setOf(1001L, 1002L), get(5001).documentIds.toSet())

        admin = true
        val adminOffer = get(5001)
        assertTrue(adminOffer.documentIds.isEmpty())
        assertEquals(2, adminOffer.documents.size) // The admin still reads the figures
    }

    @Test
    fun `never carries a page, path or URL`() {
        admin = true

        val body = rest.getForEntity("/v1/offers/5001", String::class.java).body!!

        assertFalse(body.contains("\"path\""))
        assertFalse(body.contains("\"pages\""))
        assertFalse(body.contains("\"url\""))
        assertFalse(body.contains("\"data\""))
        assertFalse(body.contains("1001")) // No announced document id for an admin
        assertFalse(body.contains("1002"))
    }

    @Test
    fun `names the buyer`() {
        assertEquals("Synthetic Customer", get(5001).customerName)
    }

    @Test
    fun `A's read carries the seller and both agents`() {
        // 7002: search mandate 7 (agent 20, customer 11), listing 130 (agent 30, mandate 30, customer 12)
        val offer = get(7002)

        assertEquals("Other Customer", offer.customerName)
        assertEquals("Synthetic Owner", offer.sellerName)
        assertEquals(30, offer.sellerAgentId)
        assertEquals(20, offer.buyerAgentId)
    }

    @Test
    fun `B's read carries the seller and both agents`() {
        userId = 12L // The listing mandate's agent

        val offer = get(7002)

        assertEquals("Synthetic Owner", offer.sellerName)
        assertEquals(30, offer.sellerAgentId)
        assertEquals(20, offer.buyerAgentId)
    }

    @Test
    fun `an admin's read carries the parties`() {
        admin = true

        val offer = get(7002)

        assertEquals("Synthetic Owner", offer.sellerName)
        assertEquals(30, offer.sellerAgentId)
        assertEquals(20, offer.buyerAgentId)
    }

    @Test
    fun `a sent offer reads the snapshot`() {
        val sent = "2026-12-01 10:00:00"
        jdbc.update(
            """
            UPDATE T_OFFER SET status = 'AWAITING_BUYER', sent_at = ?, deadline = '2099-12-08 10:00:00',
              link_id = '5c4f3e2d-1b0a-4f9e-8d7c-6b5a4f3e2d1c', content_hash = ?,
              snapshot = '{"documents":[{"type":"PAY_SLIP","title":"Bulletin fige","fields":[{"key":"grossSalary","value":"420000"}],"issuedAt":"2026-07-01"}]}'
            WHERE id = 5001
            """.trimIndent(),
            sent,
            "a".repeat(64),
        )

        val offer = get(5001)

        // The frozen figures, never the live documents (1001 still reads 500000, 1002 is no longer shown)
        assertEquals(OfferStatus.AWAITING_BUYER, offer.status)
        assertEquals(listOf(DocumentType.PAY_SLIP), offer.documents.map { it.type })
        assertEquals("Bulletin fige", offer.documents[0].title)
        assertEquals("420000", field(offer.documents[0].fields, "grossSalary"))
        assertEquals(LocalDate.of(2026, 7, 1), offer.documents[0].issuedAt)
        assertTrue(offer.sentAt != null)
        assertTrue(offer.deadline!!.after(offer.sentAt))
    }

    @Test
    fun `an answered offer shows the buyer's answer, never its evidence`() {
        jdbc.update("UPDATE T_TENANT SET e_signature_portal_url = 'https://sign.ndopify.com' WHERE id = 1")
        jdbc.update(
            """
            UPDATE T_OFFER SET status = 'BUYER_SIGNED', sent_at = '2026-12-01 10:00:00', deadline = '2026-12-08 10:00:00',
              link_id = '5c4f3e2d-1b0a-4f9e-8d7c-6b5a4f3e2d1c', content_hash = ?, snapshot = '{"documents":[]}'
            WHERE id = 5001
            """.trimIndent(),
            "a".repeat(64),
        )
        jdbc.update(
            """
            INSERT INTO T_OFFER_SIGNATURE(tenant_id, offer_id, role, decision, party_id, legal_name, legal_email,
              decided_at, ip_address, user_agent, signature_salt, signature_hash, qr_code_url)
            VALUES (1, 5001, 'BUYER', 'SIGNED', 100, 'Synthetic Customer', 'customer@example.com', '2026-12-02 09:30:00',
              '192.168.1.10', 'Mozilla/5.0 (Synthetic)', '0123456789abcdef0123456789abcdef', ?, 'https://storage.example.com/qr.png')
            """.trimIndent(),
            "b".repeat(64),
        )

        val offer = get(5001)

        val signature = offer.signatures.single()
        assertEquals(OfferSignatureDecision.SIGNED, signature.decision)
        assertEquals("Synthetic Customer", signature.legalName)
        assertEquals("b".repeat(64), signature.signatureHash)
        assertEquals("https://storage.example.com/qr.png", signature.qrCodeUrl)
        assertEquals("https://sign.ndopify.com/verify/offers/5001/${"b".repeat(64)}", signature.verifyUrl)
        assertNull(offer.contentHash) // Only the buyer's read carries it

        val body = rest.getForEntity("/v1/offers/5001", String::class.java).body!!
        listOf("192.168.1.10", "Mozilla", "0123456789abcdef", "customer@example.com").forEach { text ->
            assertFalse(body.contains(text), text)
        }
    }

    @Test
    fun `a sent offer can no longer be updated or deleted`() {
        jdbc.update("UPDATE T_OFFER SET status = 'AWAITING_BUYER' WHERE id = 5001")

        val update = rest.postForEntity(
            "/v1/offers/5001",
            UpdateOfferRequest(price = 200000, leaseTerm = 12, version = 0),
            ErrorResponse::class.java,
        )
        assertEquals(HttpStatus.CONFLICT, update.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_DRAFT, update.body?.error?.code)

        val delete = rest.exchange("/v1/offers/5001", HttpMethod.DELETE, null, ErrorResponse::class.java)
        assertEquals(HttpStatus.CONFLICT, delete.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_DRAFT, delete.body?.error?.code)

        val offer = get(5001)
        assertEquals(150000, offer.price.amount) // Unchanged
        assertEquals(OfferStatus.AWAITING_BUYER, offer.status)
    }

    @Test
    fun `unknown offer`() {
        val response = rest.getForEntity("/v1/offers/9999", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `another agent`() {
        val response = rest.getForEntity("/v1/offers/5003", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `another tenant`() {
        val response = rest.getForEntity("/v1/offers/5004", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `refuses an anonymous caller`() {
        anonymousUser = true

        val response = rest.getForEntity("/v1/offers/5001", ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }

    @Test
    fun `B reads the offer without document ids`() {
        userId = 12L // The listing mandate's agent

        val offer = get(7002)

        assertEquals(OfferStatus.WITH_AGENT, offer.status)
        assertEquals("Other Customer", offer.customerName)
        assertTrue(offer.documentIds.isEmpty())
        // The frozen snapshot, never the live documents
        assertEquals(listOf(DocumentType.PAY_SLIP), offer.documents.map { it.type })
        assertEquals("Bulletin fige", offer.documents[0].title)
        assertEquals("420000", field(offer.documents[0].fields, "grossSalary"))
        val owner = offer.signatures.single { signature -> signature.role == OfferSignatureRole.OWNER }
        assertEquals(OfferSignatureDecision.REFUSED, owner.decision)
        assertEquals("Synthetic Owner", owner.legalName)
        assertTrue(owner.relayed)
        assertEquals("John Doe", owner.relayedBy)
    }

    @Test
    fun `a late owner offer reads expired for A`() {
        jdbc.update(
            "UPDATE T_OFFER SET status = 'WITH_OWNER', transmitted_at = '2026-01-13 10:00:00', " +
                "owner_deadline = '2026-01-20 10:00:00' WHERE id = 7001",
        )

        val offer = get(7001)

        assertEquals(OfferStatus.EXPIRED, offer.status)
    }

    @Test
    fun `B reads the owner-stage expired offer`() {
        userId = 12L // The listing mandate's agent

        val offer = get(7005)

        assertEquals(OfferStatus.EXPIRED, offer.status)
        assertNotNull(offer.transmittedAt)
    }

    @Test
    fun `B does not read the buyer-stage expired offer`() {
        userId = 12L // The listing mandate's agent

        val response = rest.getForEntity("/v1/offers/7006", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `B reads no buyer contact`() {
        userId = 12L // The listing mandate's agent

        val body = rest.getForEntity("/v1/offers/7002", String::class.java).body!!

        listOf("other.customer@example.com", "customer@example.com", "owner@example.com").forEach { text ->
            assertFalse(body.contains(text), text)
        }
    }

    @Test
    fun `B is refused a buyer-signed offer`() {
        userId = 12L // The listing mandate's agent, before A forwarded it

        val response = rest.getForEntity("/v1/offers/7001", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
        assertNoOfferData(rest.getForEntity("/v1/offers/7001", String::class.java).body!!)
    }

    @Test
    fun `B is refused a draft`() {
        userId = 12L // The listing mandate's agent, before the offer reached him

        val response = rest.getForEntity("/v1/offers/7003", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
        assertNoOfferData(rest.getForEntity("/v1/offers/7003", String::class.java).body!!)
    }

    @Test
    fun `B is refused an offer awaiting its buyer`() {
        userId = 12L // The listing mandate's agent, before the buyer signed

        val response = rest.getForEntity("/v1/offers/7004", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
        assertNoOfferData(rest.getForEntity("/v1/offers/7004", String::class.java).body!!)
    }

    @Test
    fun `A reads its own draft`() {
        val offer = get(7003)

        assertEquals(OfferStatus.DRAFT, offer.status)
        assertEquals(listOf(1010L), offer.documentIds)
    }

    @Test
    fun `an admin reads a draft`() {
        admin = true

        val offer = get(7003)

        assertEquals(OfferStatus.DRAFT, offer.status)
        assertTrue(offer.documentIds.isEmpty())
    }

    @Test
    fun `another listing agent is refused`() {
        userId = 13L // Agent 40, neither side of the offer

        val response = rest.getForEntity("/v1/offers/7002", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `an admin reads a listing's offer`() {
        admin = true

        val offer = get(7002)

        assertEquals(OfferStatus.WITH_AGENT, offer.status)
        assertTrue(offer.documentIds.isEmpty())
        assertEquals(1, offer.documents.size)
    }

    private fun get(id: Long): Offer =
        rest.getForEntity("/v1/offers/$id", GetOfferResponse::class.java).body!!.offer

    private fun field(fields: List<com.wutsi.ndopify.mandate.dto.DocumentField>, key: String): String? =
        fields.firstOrNull { it.key == key }?.value

    private fun assertNoOfferData(body: String) {
        listOf("\"price\"", "\"customerName\"", "\"documents\"", "\"signatures\"", "\"number\"").forEach { text ->
            assertFalse(body.contains(text), text)
        }
    }
}
