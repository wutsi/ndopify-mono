package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.dao.OfferSignatureRepository
import com.wutsi.ndopify.offer.server.event.OfferOwnerOutcome
import com.wutsi.ndopify.offer.server.service.OfferHasher
import com.wutsi.ndopify.offer.server.service.OfferSnapshot
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.util.jpa.JsonHelper
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The owner approves the offer transmitted to him: his own `SIGNED` row with the portal's evidence, a hash over the
 * frozen content and the QR code of its public check page, the offer `OWNER_APPROVED` leaving closedAt null, and both
 * mandates `UNDER_OFFER`. Only the listing mandate's customer may, from the e-signature portal, once.
 */
class ApproveOfferEndpointTest : AbstractOwnerAnswerEndpointTest() {
    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var signatureDao: OfferSignatureRepository

    @Autowired
    private lateinit var json: JsonHelper

    @Test
    fun `approves with the evidence`() {
        userId = OWNER_USER
        val before = System.currentTimeMillis()

        val response = approve(LINK_WITH_OWNER)

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = offerDao.findById(6006).orElseThrow()
        assertEquals(OfferStatus.OWNER_APPROVED, offer.status)
        assertNull(offer.closedAt)

        val signature = signatureDao.findByOfferIdOrderByDecidedAtAsc(6006)
            .single { answer -> answer.role == OfferSignatureRole.OWNER }
        assertEquals(OfferSignatureRole.OWNER, signature.role)
        assertEquals(OfferSignatureDecision.SIGNED, signature.decision)
        assertEquals(OWNER_PARTY, signature.partyId)
        assertEquals(OWNER_NAME, signature.legalName)
        assertEquals(OWNER_EMAIL, signature.legalEmail)
        assertEquals("192.168.1.10", signature.ipAddress)
        assertEquals("Mozilla/5.0 (Owner)", signature.userAgent)
        assertTrue(signature.decidedAt.time >= before - 1000)
        assertNull(signature.comment)
        assertFalse(signature.relayed)

        // Recomputable from what's stored: the frozen content hash and the owner's answer, salted
        assertTrue(Regex("[0-9a-f]{32}").matches(signature.signatureSalt!!))
        assertEquals(OfferHasher.signatureHash(signature, offer), signature.signatureHash)

        // The QR code of the public check page, stored under a random name
        val qrCodeUrl = assertNotNull(signature.qrCodeUrl)
        val path = assertNotNull(storage.pathOf(qrCodeUrl))
        assertTrue(Regex("offer/OFF-2026-000204-[0-9a-f]{32}-signature-owner\\.png").matches(path), path)
        assertNotNull(ImageIO.read(File(dir, path)))

        assertEquals("UNDER_OFFER", mandateStatus(SEARCH_MANDATE))
        assertEquals("UNDER_OFFER", mandateStatus(LISTING_MANDATE))
        assertEquals(
            listOf(OfferOwnerOutcome.OWNER_APPROVED),
            recorder.events.filter { it.offerId == 6006L && it.tenantId == 1L }.map { it.outcome },
        )
    }

    @Test
    fun `signs the frozen content`() {
        userId = OWNER_USER

        assertEquals(HttpStatus.OK, approve(LINK_WITH_OWNER).statusCode)

        // The hash the fixture stores is the OfferHasher.contentHash of the terms and the snapshot frozen at sending
        val offer = offerDao.findById(6006).orElseThrow()
        val documents = OfferSnapshot.read(offer.snapshot, json)!!.documents
        assertEquals(CONTENT_HASH_WITH_OWNER, OfferHasher.contentHash(offer, documents))
        assertEquals(CONTENT_HASH_WITH_OWNER, offer.contentHash)

        // A document re-read or deleted afterwards changes neither what the owner signed nor its proof
        val signature = signatureDao.findByOfferIdOrderByDecidedAtAsc(6006)
            .single { answer -> answer.role == OfferSignatureRole.OWNER }
        assertEquals(OfferHasher.signatureHash(signature, offer), signature.signatureHash)
    }

    @Test
    fun `rejects a changed hash`() {
        userId = OWNER_USER

        val response = approve(LINK_WITH_OWNER, request("b".repeat(64)))

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_CONTENT_MISMATCH, response.body?.error?.code)
        assertEquals("WITH_OWNER", status(6006))
        assertEquals(0, ownerSignatureCount(6006))
        assertTrue(recorder.events.isEmpty())
    }

    @Test
    fun `an invalid IP`() {
        userId = OWNER_USER

        val response = approve(LINK_WITH_OWNER, request(CONTENT_HASH_WITH_OWNER, ipAddress = "not-an-ip"))

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals("ipAddress", response.body?.error?.parameter?.name)
        assertNull(response.body?.error?.parameter?.value)
        assertEquals("WITH_OWNER", status(6006))
        assertEquals(0, ownerSignatureCount(6006))
    }

    @Test
    fun `a late owner answer is 409 OFFER_EXPIRED and writes nothing`() {
        userId = OWNER_USER
        jdbc.update("UPDATE T_OFFER SET owner_deadline = '2026-01-20 10:00:00' WHERE id = 6006")

        val response = approve(LINK_WITH_OWNER)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_EXPIRED, response.body?.error?.code)
        assertEquals(OfferStatus.WITH_OWNER, offerDao.findById(6006).orElseThrow().status)
        assertEquals(0, ownerSignatureCount(6006))
        assertTrue(recorder.events.none { it.offerId == 6006L })
    }

    @Test
    fun `a second approve`() {
        userId = OWNER_USER
        assertEquals(HttpStatus.OK, approve(LINK_WITH_OWNER).statusCode)

        val response = approve(LINK_WITH_OWNER)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_WITH_OWNER, response.body?.error?.code)
        assertEquals(1, ownerSignatureCount(6006))
        assertEquals(2, signatureCount(6006)) // The buyer's fixture row and the owner's
        assertEquals(1, recorder.events.size) // One acceptance, one notification
    }

    @Test
    fun `refuses the buyer`() {
        // The buyer's own token (user 13, party 100) is not the listing mandate's customer
        assertRefused(approve(LINK_WITH_OWNER), ErrorCode.OFFER_ACCESS_DENIED)
    }

    @Test
    fun `refuses an agent`() {
        userId = AGENT
        app = ApplicationCode.E_SIGNATURE

        assertRefused(approve(LINK_WITH_OWNER), ErrorCode.OFFER_ACCESS_DENIED)

        userId = 12L // B, the listing's agent: an agent, not the owner
        assertRefused(approve(LINK_WITH_OWNER), ErrorCode.OFFER_ACCESS_DENIED)
    }

    @Test
    fun `refuses an admin`() {
        userId = OWNER_USER
        app = ApplicationCode.ADMIN_CONSOLE
        admin = true

        assertRefused(approve(LINK_WITH_OWNER), ErrorCode.OFFER_ACCESS_DENIED)
    }

    @Test
    fun `another tenant`() {
        val response = approve(LINK_OTHER_TENANT)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `no token`() {
        anonymousUser = true

        val response = approve(LINK_WITH_OWNER)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }

    private fun assertRefused(response: ResponseEntity<ErrorResponse>, code: String) {
        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        assertEquals("WITH_OWNER", status(6006))
        assertEquals(0, ownerSignatureCount(6006))
        assertTrue(recorder.events.isEmpty())
    }
}
