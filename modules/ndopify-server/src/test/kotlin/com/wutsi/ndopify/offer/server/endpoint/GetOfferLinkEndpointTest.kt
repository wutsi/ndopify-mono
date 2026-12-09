package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OwnerRefuseOfferRequest
import com.wutsi.ndopify.offer.dto.RelayOfferRefusalRequest
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.springframework.http.HttpStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The offer behind a link: the buyer reads it from the send on, the owner from the moment it was transmitted to him;
 * nobody else does, no tenant reads another's, and the response carries the frozen projection only.
 */
class GetOfferLinkEndpointTest : AbstractOwnerAnswerEndpointTest() {
    @Test
    fun `returns the frozen offer to its buyer`() {
        val response = rest.getForEntity("/v1/offers/links/$LINK", GetOfferResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = response.body!!.offer
        assertEquals(5001L, offer.id)
        assertEquals("OFF-2026-000100", offer.number)
        assertEquals(OfferStatus.AWAITING_BUYER, offer.status)
        assertEquals(150000L, offer.price.amount)
        assertEquals("Offre synthetique", offer.comment)
        assertEquals("Synthetic Customer", offer.customerName)
        assertEquals(CONTENT_HASH, offer.contentHash)
        assertEquals(107L, offer.listingId)
        assertEquals(OfferSignatureRole.BUYER, offer.callerRole)
        assertTrue(offer.documentIds.isEmpty())
        assertTrue(offer.signatures.isEmpty())
        // #629: the link read never carries the other side's name nor an agent id
        assertEquals("", offer.sellerName)
        assertEquals(-1, offer.sellerAgentId)
        assertEquals(-1, offer.buyerAgentId)

        // The snapshot, never the live documents (1001 and 1002 are announced, the snapshot froze a single one)
        assertEquals(listOf(DocumentType.PAY_SLIP), offer.documents.map { it.type })
        assertEquals("500000", offer.documents[0].fields.single { it.key == "grossSalary" }.value)
    }

    @Test
    fun `past the deadline is expired`() {
        val response = rest.getForEntity("/v1/offers/links/$LINK_PAST_DEADLINE", GetOfferResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(OfferStatus.EXPIRED, response.body!!.offer.status)
        assertEquals("AWAITING_BUYER", status(5002)) // Read only: the job expires it
    }

    @Test
    fun `a signed offer carries its proof`() {
        val response = rest.getForEntity("/v1/offers/links/$LINK_SIGNED", GetOfferResponse::class.java)

        val offer = response.body!!.offer
        assertEquals(OfferStatus.BUYER_SIGNED, offer.status)
        val signature = offer.signatures.single()
        assertEquals(OfferSignatureRole.BUYER, signature.role)
        assertEquals(OfferSignatureDecision.SIGNED, signature.decision)
        assertEquals("Synthetic Customer", signature.legalName)
        assertEquals("b".repeat(64), signature.signatureHash)
        assertEquals("https://storage.example.com/offer/qr-5003.png", signature.qrCodeUrl)
        assertEquals("https://sign.ndopify.com/verify/offers/5003/${"b".repeat(64)}", signature.verifyUrl)
        assertNull(signature.comment)
    }

    @Test
    fun `the owner reads from with-owner`() {
        userId = OWNER_USER

        val response = rest.getForEntity("/v1/offers/links/$LINK_WITH_OWNER", GetOfferResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = response.body!!.offer
        assertEquals(6006L, offer.id)
        assertEquals(OfferStatus.WITH_OWNER, offer.status)
        assertEquals(OfferSignatureRole.OWNER, offer.callerRole)
        assertEquals(BUYER_NAME, offer.customerName)
        assertEquals(CONTENT_HASH_WITH_OWNER, offer.contentHash)
        // #629: the owner link read carries no seller name nor agent id either
        assertEquals("", offer.sellerName)
        assertEquals(-1, offer.sellerAgentId)
        assertEquals(-1, offer.buyerAgentId)
        assertNotNull(offer.forwardedAt)
        assertNotNull(offer.transmittedAt)
        assertNull(offer.closedAt)
        assertEquals(listOf(DocumentType.PAY_SLIP), offer.documents.map { it.type })
        assertTrue(offer.documentIds.isEmpty()) // Never to the owner
        // The buyer signed the offer the owner is answering: his name and the date of that signature
        val signature = offer.signatures.single()
        assertEquals(OfferSignatureRole.BUYER, signature.role)
        assertEquals(BUYER_NAME, signature.legalName)
        assertNotNull(signature.decidedAt)
    }

    @Test
    fun `the owner before transmit is refused`() {
        userId = OWNER_USER

        assertDenied(LINK_WITH_AGENT)
    }

    @Test
    fun `the owner never reads a never-transmitted competitor closed by the acceptance`() {
        asOwner { approve(LINK_WITH_OWNER) } // Closes 6005 (WITH_AGENT, never transmitted) on the same listing

        assertEquals("CLOSED_BY_ACCEPTANCE", status(6005))
        userId = OWNER_USER
        app = ApplicationCode.E_SIGNATURE

        assertDenied(LINK_WITH_AGENT) // The acceptance did not hand that offer to him: no terms, no buyer
    }

    @Test
    fun `the owner reads after his approval`() {
        asOwner { approve(LINK_WITH_OWNER) }

        userId = OWNER_USER
        val response = rest.getForEntity("/v1/offers/links/$LINK_WITH_OWNER", GetOfferResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = response.body!!.offer
        assertEquals(OfferStatus.OWNER_APPROVED, offer.status)
        assertEquals(OfferSignatureRole.OWNER, offer.callerRole)
        assertEquals(listOf(OfferSignatureRole.BUYER, OfferSignatureRole.OWNER), offer.signatures.map { it.role })
        assertEquals(OWNER_NAME, offer.signatures.last().legalName)
    }

    @Test
    fun `the owner reads after his refusal, with his reason and comment`() {
        asOwner {
            refuseByOwner(
                LINK_WITH_OWNER,
                OwnerRefuseOfferRequest(
                    contentHash = CONTENT_HASH_WITH_OWNER,
                    ipAddress = "192.168.1.10",
                    reason = OfferRefusalReason.PRICE,
                    comment = "Trop cher",
                ),
            )
        }

        userId = OWNER_USER
        val offer = rest.getForEntity("/v1/offers/links/$LINK_WITH_OWNER", GetOfferResponse::class.java).body!!.offer

        assertEquals(OfferStatus.OWNER_REFUSED, offer.status)
        assertEquals(OfferSignatureRole.OWNER, offer.callerRole)
        assertNotNull(offer.closedAt)
        val refusal = offer.signatures.single { it.role == OfferSignatureRole.OWNER }
        assertEquals(OfferRefusalReason.PRICE, refusal.reason)
        assertEquals("Trop cher", refusal.comment)
        assertFalse(refusal.relayed)
        assertNull(refusal.relayedBy)
    }

    @Test
    fun `the owner reads a refusal relayed from with-owner`() {
        userId = 12L // B, the listing's agent
        app = ApplicationCode.PARTNER_CENTRAL
        assertEquals(
            HttpStatus.OK,
            rest.postForEntity(
                "/v1/offers/6006/relay-refusal",
                RelayOfferRefusalRequest(version = 0, reason = OfferRefusalReason.PRICE, comment = "Trop cher"),
                ErrorResponse::class.java,
            ).statusCode,
        )

        userId = OWNER_USER
        app = ApplicationCode.E_SIGNATURE
        val offer = rest.getForEntity("/v1/offers/links/$LINK_WITH_OWNER", GetOfferResponse::class.java).body!!.offer

        assertEquals(OfferStatus.OWNER_REFUSED, offer.status)
        assertEquals(OfferSignatureRole.OWNER, offer.callerRole)
        val refusal = offer.signatures.single { it.role == OfferSignatureRole.OWNER }
        assertTrue(refusal.relayed)
        assertEquals("John Doe", refusal.relayedBy)
        assertEquals("Trop cher", refusal.comment)
    }

    @Test
    fun `the owner reads a refusal relayed from with-agent`() {
        userId = 12L // B, the listing's agent
        app = ApplicationCode.PARTNER_CENTRAL
        assertEquals(
            HttpStatus.OK,
            rest.postForEntity(
                "/v1/offers/6005/relay-refusal",
                RelayOfferRefusalRequest(version = 0, reason = OfferRefusalReason.TERMS),
                ErrorResponse::class.java,
            ).statusCode,
        )

        userId = OWNER_USER
        app = ApplicationCode.E_SIGNATURE
        val offer = rest.getForEntity("/v1/offers/links/$LINK_WITH_AGENT", GetOfferResponse::class.java).body!!.offer

        // Transmitted never happened, but the offer reached him through the relay: the link opens on the outcome
        assertEquals(OfferStatus.OWNER_REFUSED, offer.status)
        assertEquals(OfferSignatureRole.OWNER, offer.callerRole)
        assertTrue(offer.signatures.single().relayed)
    }

    @Test
    fun `the buyer reads after the answer without the owner's identity`() {
        asOwner { approve(LINK_WITH_OWNER) }

        val response = rest.getForEntity("/v1/offers/links/$LINK_WITH_OWNER", String::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        // AC-14: the buyer learns the outcome, never the owner's name, his signature's proof nor his words
        listOf(OWNER_NAME, OWNER_EMAIL, "\"relayedBy\"", "John Doe").forEach { text ->
            assertFalse(response.body!!.contains(text), text)
        }
        val offer = rest.getForEntity("/v1/offers/links/$LINK_WITH_OWNER", GetOfferResponse::class.java).body!!.offer
        assertEquals(OfferStatus.OWNER_APPROVED, offer.status)
        assertEquals(OfferSignatureRole.BUYER, offer.callerRole)
        assertNull(offer.closedAt)
        assertEquals(listOf(OfferSignatureRole.BUYER), offer.signatures.map { it.role })
        assertEquals(BUYER_NAME, offer.signatures.single().legalName)
    }

    @Test
    fun `the buyer reads a refusal without the owner's words`() {
        asOwner {
            refuseByOwner(
                LINK_WITH_OWNER,
                OwnerRefuseOfferRequest(
                    contentHash = CONTENT_HASH_WITH_OWNER,
                    ipAddress = "192.168.1.10",
                    reason = OfferRefusalReason.PRICE,
                    comment = "Trop cher",
                ),
            )
        }

        val body = rest.getForEntity("/v1/offers/links/$LINK_WITH_OWNER", String::class.java).body!!

        listOf(OWNER_NAME, OWNER_EMAIL, "Trop cher", "\"relayedBy\"", "PRICE").forEach { text ->
            assertFalse(body.contains(text), text)
        }
        val offer = rest.getForEntity("/v1/offers/links/$LINK_WITH_OWNER", GetOfferResponse::class.java).body!!.offer
        assertEquals(OfferStatus.OWNER_REFUSED, offer.status)
        assertEquals(listOf(OfferSignatureRole.BUYER), offer.signatures.map { it.role })
    }

    @Test
    fun `the buyer reads the owner's refusal as closed`() {
        val response = rest.getForEntity("/v1/offers/links/00000000-0000-4000-8000-000000006007", GetOfferResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = response.body!!.offer
        assertEquals(OfferStatus.OWNER_REFUSED, offer.status)
        assertEquals(OfferSignatureRole.BUYER, offer.callerRole)
        assertNotNull(offer.closedAt)
    }

    @Test
    fun `never carries`() {
        listOf(LINK, LINK_SIGNED, LINK_WITH_OWNER, LINK_PAST_DEADLINE).forEach { link ->
            val body = rest.getForEntity("/v1/offers/links/$link", String::class.java).body!!
            assertNothingPrivate(body, link)
        }

        // Neither the buyer's nor the owner's read of the transmitted offer
        userId = OWNER_USER
        assertNothingPrivate(
            rest.getForEntity("/v1/offers/links/$LINK_WITH_OWNER", String::class.java).body!!,
            LINK_WITH_OWNER,
        )
    }

    @Test
    fun `refuses another party`() {
        userId = OTHER_CUSTOMER

        assertDenied(LINK)
    }

    @Test
    fun `refuses the agent`() {
        userId = AGENT

        assertDenied(LINK)
    }

    @Test
    fun `refuses an admin`() {
        userId = AGENT
        app = ApplicationCode.ADMIN_CONSOLE
        admin = true

        assertDenied(LINK)
    }

    @Test
    fun `refuses a partner-central token`() {
        app = ApplicationCode.PARTNER_CENTRAL

        assertDenied(LINK)
    }

    @Test
    fun `refuses an anonymous caller`() {
        anonymousUser = true

        val response = rest.getForEntity("/v1/offers/links/$LINK", ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }

    @Test
    fun `a draft link is not found`() {
        jdbc.update("UPDATE T_OFFER SET status = 'DRAFT' WHERE id = 5001")

        assertNotFound(LINK)
    }

    @Test
    fun `an unknown link is not found`() {
        assertNotFound("00000000-0000-4000-8000-000000009999")
    }

    @Test
    fun `another tenant`() {
        assertNotFound(LINK_OTHER_TENANT)
    }

    private fun assertNothingPrivate(body: String, link: String) {
        listOf(
            "\"documentIds\":[1",
            "email",
            "phone",
            "\"path\"",
            "\"pages\"",
            "ipAddress",
            "192.168.1.10",
            "userAgent",
            "Mozilla",
            "salt",
            "0123456789abcdef0123456789abcdef",
        ).forEach { text -> assertFalse(body.contains(text), "$link: $text") }
    }

    private fun assertDenied(link: String) {
        val response = rest.getForEntity("/v1/offers/links/$link", String::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertTrue(response.body!!.contains(ErrorCode.OFFER_ACCESS_DENIED))
        assertFalse(response.body!!.contains("OFF-2026")) // No offer data
    }

    private fun assertNotFound(link: String) {
        val response = rest.getForEntity("/v1/offers/links/$link", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }
}
