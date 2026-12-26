package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.RefuseOfferRequest
import com.wutsi.ndopify.offer.dto.SignOfferRequest
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxVisitsAndOffers
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.ResponseEntity
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OfferLinkEndpointsTest : SandboxTest() {
    @Autowired
    private lateinit var world: SandboxVisitsAndOffers

    // NdOfferClient.getByLink, sign and refuse
    private val link = "/v1/offers/links/${SandboxVisitsAndOffers.SENT_OFFER_LINK}"

    private fun read(token: String): GetOfferResponse = get(link, token, GetOfferResponse::class.java).body!!

    private fun sign(token: String?, hash: String, path: String = link): ResponseEntity<String> =
        post("$path/sign", token, SignOfferRequest(contentHash = hash, ipAddress = "127.0.0.1", userAgent = "test"), String::class.java)

    private fun refuse(token: String?, hash: String, comment: String? = null, path: String = link): ResponseEntity<String> =
        post(
            "$path/refuse",
            token,
            RefuseOfferRequest(contentHash = hash, ipAddress = "127.0.0.1", userAgent = "test", comment = comment),
            String::class.java,
        )

    private fun assertError(response: ResponseEntity<String>, status: Int, code: String) {
        assertEquals(status, response.statusCode.value(), response.body)
        assertTrue(response.body!!.contains(code), response.body)
    }

    @Test
    fun `AC5 - the buyer reads the sent offer`() {
        val offer = read(signIn(Personas.CONTRACT_PARTY)).offer

        assertEquals(SandboxVisitsAndOffers.SENT_OFFER, offer.id)
        assertEquals(OfferStatus.AWAITING_BUYER, offer.status)
        assertEquals(OfferSignatureRole.BUYER, offer.callerRole)
        assertEquals(world.contentHash(world.offer(SandboxVisitsAndOffers.SENT_OFFER)!!), offer.contentHash)
        assertEquals(230_000L, offer.price.amount)
        assertEquals(PeriodicityType.MONTHLY, offer.price.periodicity)
        assertEquals(12, offer.leaseTerm)
        assertEquals(3, offer.advanceRent)
        assertEquals(2, offer.securityDeposit)
        assertTrue(offer.comment!!.isNotBlank())
        assertEquals("Marc Locataire (démo)", offer.customerName)
        assertTrue(offer.deadline!!.toInstant().isAfter(Instant.now()))
        assertEquals("", offer.sellerName)
        assertEquals(-1L, offer.sellerAgentId)
        assertEquals(-1L, offer.buyerAgentId)
        assertTrue(offer.documentIds.isEmpty())
    }

    @Test
    fun `AC6 - signing and refusing answer success and change nothing`() {
        val token = signIn(Personas.CONTRACT_PARTY)
        val hash = read(token).offer.contentHash!!

        assertEquals(200, sign(token, hash).statusCode.value())
        assertEquals(200, refuse(token, hash.uppercase()).statusCode.value())
        assertEquals(200, refuse(token, hash, "Le loyer dépasse mon budget.").statusCode.value())
        assertEquals(OfferStatus.AWAITING_BUYER, read(token).offer.status)
    }

    @Test
    fun `AC8 - only the buyer reads or answers the link`() {
        val token = signIn(Personas.CONTRACT_PARTY)
        val hash = read(token).offer.contentHash!!

        val agent = signIn(Personas.BUSY_AGENT)
        assertError(get(link, agent, String::class.java), 403, ErrorCode.OFFER_ACCESS_DENIED)
        assertError(sign(agent, hash), 403, ErrorCode.OFFER_ACCESS_DENIED)
        assertError(refuse(agent, hash), 403, ErrorCode.OFFER_ACCESS_DENIED)

        val unknown = "/v1/offers/links/00000000-0000-4000-8000-000000000000"
        assertError(get(unknown, token, String::class.java), 404, ErrorCode.OFFER_NOT_FOUND)
        assertError(sign(token, hash, path = unknown), 404, ErrorCode.OFFER_NOT_FOUND)
        assertError(sign(token, "0".repeat(64)), 409, ErrorCode.OFFER_CONTENT_MISMATCH)
        assertError(refuse(token, "0".repeat(64)), 409, ErrorCode.OFFER_CONTENT_MISMATCH)
        assertError(sign(token, ""), 400, ErrorCode.HTTP_INVALID_PARAMETER)
        assertError(refuse(token, ""), 400, ErrorCode.HTTP_INVALID_PARAMETER)
        assertError(refuse(token, hash, "x".repeat(501)), 400, ErrorCode.HTTP_INVALID_PARAMETER)

        assertEquals(401, get(link, null, String::class.java).statusCode.value())
        assertEquals(401, sign(null, hash).statusCode.value())
        assertEquals(401, refuse(null, hash).statusCode.value())
        listOf("$link/approve", "$link/refuse-owner").forEach { path ->
            assertEquals(501, post(path, token, emptyMap<String, Any>(), String::class.java).statusCode.value(), path)
        }
    }
}
