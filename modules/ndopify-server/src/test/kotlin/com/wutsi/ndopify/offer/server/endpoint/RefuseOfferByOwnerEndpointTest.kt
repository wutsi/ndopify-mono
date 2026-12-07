package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OwnerRefuseOfferRequest
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.dao.OfferSignatureRepository
import com.wutsi.ndopify.offer.server.event.OfferOwnerOutcome
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The owner refuses the offer transmitted to him, with his reason and optional *Précisions*: his own `REFUSED` row (no
 * hash, salt nor QR code), the offer `OWNER_REFUSED` with closedAt, the mandates untouched. Only the listing mandate's
 * customer may, from the e-signature portal, once.
 */
class RefuseOfferByOwnerEndpointTest : AbstractOwnerAnswerEndpointTest() {
    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var signatureDao: OfferSignatureRepository

    @Test
    fun `refuses with the reason and comment`() {
        userId = OWNER_USER

        val response = refuseByOwner(
            LINK_WITH_OWNER,
            OwnerRefuseOfferRequest(
                contentHash = CONTENT_HASH_WITH_OWNER,
                ipAddress = "192.168.1.10",
                userAgent = "Mozilla/5.0 (Owner)",
                reason = OfferRefusalReason.PRICE,
                comment = "  Le prix est trop haut.  ",
            ),
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = offerDao.findById(6006).orElseThrow()
        assertEquals(OfferStatus.OWNER_REFUSED, offer.status)
        assertNotNull(offer.closedAt)

        val signature = signatureDao.findByOfferIdOrderByDecidedAtAsc(6006)
            .single { answer -> answer.role == OfferSignatureRole.OWNER }
        assertEquals(OfferSignatureRole.OWNER, signature.role)
        assertEquals(OfferSignatureDecision.REFUSED, signature.decision)
        assertEquals(OWNER_PARTY, signature.partyId)
        assertEquals(OWNER_NAME, signature.legalName)
        assertEquals(OWNER_EMAIL, signature.legalEmail)
        assertEquals("Le prix est trop haut.", signature.comment)
        assertEquals(OfferRefusalReason.PRICE, signature.reason)
        assertFalse(signature.relayed)
        // The portal's evidence, as the buyer's refusal: never a hash, salt nor QR code
        assertEquals("192.168.1.10", signature.ipAddress)
        assertEquals("Mozilla/5.0 (Owner)", signature.userAgent)
        assertNull(signature.signatureHash)
        assertNull(signature.signatureSalt)
        assertNull(signature.qrCodeUrl)

        assertEquals("APPROVED", mandateStatus(SEARCH_MANDATE))
        assertEquals("APPROVED", mandateStatus(LISTING_MANDATE))
        assertEquals(
            listOf(OfferOwnerOutcome.OWNER_REFUSED),
            recorder.events.filter { it.offerId == 6006L }.map { it.outcome },
        )
    }

    @Test
    fun `a late owner answer is 409 OFFER_EXPIRED and writes nothing`() {
        userId = OWNER_USER
        jdbc.update("UPDATE T_OFFER SET owner_deadline = '2026-01-20 10:00:00' WHERE id = 6006")

        val response = refuseByOwner(
            LINK_WITH_OWNER,
            OwnerRefuseOfferRequest(
                contentHash = CONTENT_HASH_WITH_OWNER,
                ipAddress = "192.168.1.10",
                userAgent = "Mozilla/5.0 (Owner)",
                reason = OfferRefusalReason.PRICE,
            ),
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_EXPIRED, response.body?.error?.code)
        assertEquals(OfferStatus.WITH_OWNER, offerDao.findById(6006).orElseThrow().status)
        assertEquals(0, ownerSignatureCount(6006))
    }

    @Test
    fun `a missing reason`() {
        userId = OWNER_USER

        assertInvalid(
            refuseByOwner(LINK_WITH_OWNER, request(reason = OfferRefusalReason.UNKNOWN)),
            "reason",
        )
        assertEquals("WITH_OWNER", status(6006))
        assertEquals(0, ownerSignatureCount(6006))
    }

    @Test
    fun `a 1001-char comment`() {
        userId = OWNER_USER

        assertInvalid(
            refuseByOwner(LINK_WITH_OWNER, request(reason = OfferRefusalReason.OTHER, comment = "x".repeat(1001))),
            "comment",
        )
        assertEquals("WITH_OWNER", status(6006))
        assertEquals(0, ownerSignatureCount(6006))
    }

    @Test
    fun `rejects a changed hash`() {
        userId = OWNER_USER

        val response = refuseByOwner(
            LINK_WITH_OWNER,
            request(reason = OfferRefusalReason.PRICE).copy(contentHash = "b".repeat(64)),
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_CONTENT_MISMATCH, response.body?.error?.code)
        assertEquals("WITH_OWNER", status(6006))
        assertEquals(0, ownerSignatureCount(6006))
    }

    @Test
    fun `a second refusal`() {
        userId = OWNER_USER
        assertEquals(
            HttpStatus.OK,
            refuseByOwner(LINK_WITH_OWNER, request(reason = OfferRefusalReason.PRICE)).statusCode,
        )

        val response = refuseByOwner(LINK_WITH_OWNER, request(reason = OfferRefusalReason.TERMS))

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_WITH_OWNER, response.body?.error?.code)
        assertEquals(1, ownerSignatureCount(6006))
        assertEquals(2, signatureCount(6006)) // The buyer's fixture row and the owner's
        assertEquals(1, recorder.events.size)
    }

    @Test
    fun `another party`() {
        // The buyer's own token (user 13, party 100)
        assertForbidden(refuseByOwner(LINK_WITH_OWNER, request(reason = OfferRefusalReason.PRICE)))

        userId = OTHER_CUSTOMER
        assertForbidden(refuseByOwner(LINK_WITH_OWNER, request(reason = OfferRefusalReason.PRICE)))

        userId = AGENT
        app = ApplicationCode.E_SIGNATURE
        assertForbidden(refuseByOwner(LINK_WITH_OWNER, request(reason = OfferRefusalReason.PRICE)))
    }

    @Test
    fun `refuses an admin`() {
        userId = OWNER_USER
        app = ApplicationCode.ADMIN_CONSOLE
        admin = true

        assertForbidden(refuseByOwner(LINK_WITH_OWNER, request(reason = OfferRefusalReason.PRICE)))
    }

    @Test
    fun `another tenant`() {
        val response = refuseByOwner(LINK_OTHER_TENANT, request(reason = OfferRefusalReason.PRICE))

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    private fun request(
        reason: OfferRefusalReason,
        comment: String? = null,
        contentHash: String = CONTENT_HASH_WITH_OWNER,
    ) = OwnerRefuseOfferRequest(
        contentHash = contentHash,
        ipAddress = "192.168.1.10",
        userAgent = "Mozilla/5.0 (Owner)",
        reason = reason,
        comment = comment,
    )

    private fun assertInvalid(response: ResponseEntity<ErrorResponse>, parameter: String) {
        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals(parameter, response.body?.error?.parameter?.name)
        assertNull(response.body?.error?.parameter?.value)
        assertTrue(recorder.events.isEmpty())
    }

    private fun assertForbidden(response: ResponseEntity<ErrorResponse>) {
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.OFFER_ACCESS_DENIED, response.body?.error?.code)
        assertEquals("WITH_OWNER", status(6006))
        assertEquals(0, ownerSignatureCount(6006))
        assertTrue(recorder.events.isEmpty())
    }
}
