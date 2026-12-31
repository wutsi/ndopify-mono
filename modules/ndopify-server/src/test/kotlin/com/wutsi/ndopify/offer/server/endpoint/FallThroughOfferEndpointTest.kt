package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.GetListingResponse
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.offer.dto.CreateOfferRequest
import com.wutsi.ndopify.offer.dto.CreateOfferResponse
import com.wutsi.ndopify.offer.dto.FallThroughOfferRequest
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.security.server.service.AccessTokenService
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.resttestclient.TestRestTemplate
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.test.context.jdbc.Sql
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A declares the accepted offer *Sans suite*: the offer keeps OWNER_APPROVED and records the end, both mandates go back
 * to APPROVED, the listing takes offers again, and the competitors the acceptance closed stay closed. B, an admin and
 * another tenant are refused, a mandate that left UNDER_OFFER refuses the whole declaration, and two declarations race
 * into exactly one outcome.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/AnswerOfferEndpoint.sql",
        "/db/test/offer/HandoffOfferEndpoint.sql",
        "/db/test/offer/OwnerAnswerEndpoint.sql",
        "/db/test/offer/FallThroughOfferEndpoint.sql",
    ],
)
class FallThroughOfferEndpointTest : AbstractOwnerAnswerEndpointTest() {
    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var mandateDao: MandateRepository

    @Autowired
    private lateinit var accessTokenService: AccessTokenService

    @Value("\${local.server.port}")
    private var port: Int = 0

    // The declaration is the search mandate's agent's: user 11, agent 20
    @BeforeEach
    fun asSearchAgent() {
        userId = AGENT
        app = ApplicationCode.ADMIN_CONSOLE
        admin = false
    }

    @Test
    fun `declares`() {
        val response = fallThrough(6006, comment = "  Le bien a été vendu  ")

        assertEquals(HttpStatus.OK, response.statusCode)
        val offer = offerDao.findById(6006L).orElseThrow()
        assertEquals(OfferStatus.OWNER_APPROVED, offer.status)
        assertNotNull(offer.closedAt)
        assertEquals(OfferCloseReason.FALL_THROUGH, offer.closeReason)
        assertEquals(OfferFallThroughReason.PROPERTY_UNAVAILABLE, offer.fallThroughReason)
        assertEquals("Le bien a été vendu", offer.fallThroughComment)
        assertEquals(offer.closedAt, offer.modifiedAt)
    }

    @Test
    fun `declares after the owner approved`() {
        // From the real acceptance: the owner approves the transmitted offer, then A declares the fall-through
        jdbc.update("UPDATE T_OFFER SET status = 'WITH_OWNER', closed_at = NULL WHERE id = 6006")
        jdbc.update("UPDATE T_MANDATE SET status = 'APPROVED' WHERE id IN (1, 20)")
        jdbc.update("DELETE FROM T_OFFER_SIGNATURE WHERE offer_id = 6006 AND role = 'OWNER'")
        asOwner { assertEquals(HttpStatus.OK, approve(LINK_WITH_OWNER).statusCode) }
        val version = offerDao.findById(6006L).orElseThrow().version ?: 0

        val response = fallThrough(6006, version = version)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(OfferCloseReason.FALL_THROUGH, offerDao.findById(6006L).orElseThrow().closeReason)
        assertEquals(MandateStatus.APPROVED, mandateDao.findById(1L).orElseThrow().status)
        assertEquals(MandateStatus.APPROVED, mandateDao.findById(20L).orElseThrow().status)
    }

    @Test
    fun `returns both mandates to approved`() {
        val approvedAt = mandateDao.findById(1L).orElseThrow().approvedAt

        assertEquals(HttpStatus.OK, fallThrough(6006).statusCode)

        listOf(1L, 20L).forEach { id ->
            val mandate = mandateDao.findById(id).orElseThrow()
            assertEquals(MandateStatus.APPROVED, mandate.status)
            assertEquals(approvedAt, mandate.approvedAt)
            assertEquals(offerDao.findById(6006L).orElseThrow().closedAt, mandate.modifiedAt)
        }
    }

    @Test
    fun `keeps the signatures and the frozen sheet`() {
        val before = offerDao.findById(6006L).orElseThrow()
        val signatures = jdbc.queryForObject(
            "SELECT COUNT(*) FROM T_OFFER_SIGNATURE WHERE offer_id = 6006",
            Int::class.java,
        )

        assertEquals(HttpStatus.OK, fallThrough(6006).statusCode)

        val after = offerDao.findById(6006L).orElseThrow()
        assertEquals(2, signatures)
        assertEquals(
            signatures,
            jdbc.queryForObject("SELECT COUNT(*) FROM T_OFFER_SIGNATURE WHERE offer_id = 6006", Int::class.java),
        )
        assertEquals(before.price, after.price)
        assertEquals(before.snapshot, after.snapshot)
        assertEquals(before.contentHash, after.contentHash)
        assertEquals(before.sentAt, after.sentAt)
    }

    @Test
    fun `the public read no longer says under offer`() {
        val listing = rest.getForEntity("/v1/listings/120", GetListingResponse::class.java).body!!.listing
        assertTrue(listing.underOffer)
        assertEquals(ListingStatus.PUBLISHED, listing.status)

        assertEquals(HttpStatus.OK, fallThrough(6006).statusCode)

        val reopened = rest.getForEntity("/v1/listings/120", GetListingResponse::class.java).body!!.listing
        assertEquals(false, reopened.underOffer)
        assertEquals(ListingStatus.PUBLISHED, reopened.status)
        assertEquals(listing.price, reopened.price)
    }

    @Test
    fun `a new offer on the same match is allowed`() {
        val request = CreateOfferRequest(
            mandateId = 1,
            matchId = 20,
            price = 245000,
            advanceRent = 1,
            securityDeposit = 2,
            leaseTerm = 12,
        )
        val refused = rest.postForEntity("/v1/offers", request, ErrorResponse::class.java)
        assertEquals(HttpStatus.CONFLICT, refused.statusCode)

        assertEquals(HttpStatus.OK, fallThrough(6006).statusCode)

        val response = rest.postForEntity("/v1/offers", request, CreateOfferResponse::class.java)
        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(response.body!!.offerId > 0)
    }

    @Test
    fun `a closed competitor stays closed`() {
        assertEquals(HttpStatus.OK, fallThrough(6006).statusCode)

        val competitor = offerDao.findById(6001L).orElseThrow()
        assertEquals(OfferStatus.CLOSED_BY_ACCEPTANCE, competitor.status)
        assertEquals(OfferCloseReason.OTHER_OFFER_ACCEPTED, competitor.closeReason)
        assertNotNull(competitor.closedAt)
    }

    @Test
    fun `AC2 - a fall-through records no Earned commission and sends no closure e-mail`() {
        assertEquals(HttpStatus.OK, fallThrough(6006).statusCode)

        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM T_EARNED_COMMISSION", Int::class.java))
        awaitAsyncTasks()
        assertFalse(smtp.waitForIncomingEmail(1000, 1), "no closure e-mail on a fall-through")
    }

    @Test
    fun `refuses an offer not accepted`() {
        val response = fallThrough(6002)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_OWNER_APPROVED, response.body?.error?.code)
        assertNull(offerDao.findById(6002L).orElseThrow().closedAt)
        assertEquals(MandateStatus.UNDER_OFFER, mandateDao.findById(1L).orElseThrow().status)
    }

    @Test
    fun `refuses an ended offer`() {
        assertEquals(HttpStatus.OK, fallThrough(6006).statusCode)
        val closedAt = offerDao.findById(6006L).orElseThrow().closedAt

        val response = fallThrough(6006)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_OWNER_APPROVED, response.body?.error?.code)
        assertEquals(closedAt, offerDao.findById(6006L).orElseThrow().closedAt)
        assertEquals(MandateStatus.APPROVED, mandateDao.findById(1L).orElseThrow().status)
    }

    @Test
    fun `refuses a mandate not under offer`() {
        jdbc.update("UPDATE T_MANDATE SET status = 'APPROVED' WHERE id = 20")

        val response = fallThrough(6006)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code)
        assertNull(offerDao.findById(6006L).orElseThrow().closedAt)
        assertEquals(MandateStatus.UNDER_OFFER, mandateDao.findById(1L).orElseThrow().status)
        assertEquals(MandateStatus.APPROVED, mandateDao.findById(20L).orElseThrow().status)
    }

    @Test
    fun `a stale version`() {
        val response = fallThrough(6006, version = 5)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_VERSION_CONFLICT, response.body?.error?.code)
        assertNull(offerDao.findById(6006L).orElseThrow().closedAt)
        assertEquals(MandateStatus.UNDER_OFFER, mandateDao.findById(1L).orElseThrow().status)
    }

    @Test
    fun `a missing reason`() {
        val response = fallThrough(6006, reason = OfferFallThroughReason.UNKNOWN)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals("reason", response.body?.error?.parameter?.name)
        assertNull(offerDao.findById(6006L).orElseThrow().closedAt)
    }

    @Test
    fun `an unknown reason`() {
        val response = fallThrough(6006, reason = OfferFallThroughReason.UNKNOWN)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals("reason", response.body?.error?.parameter?.name)
        assertNull(offerDao.findById(6006L).orElseThrow().closedAt)
    }

    @Test
    fun `a comment over 1 000`() {
        val response = fallThrough(6006, comment = "x".repeat(1001))

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals("comment", response.body?.error?.parameter?.name)
        assertNull(offerDao.findById(6006L).orElseThrow().closedAt)
    }

    @Test
    fun `refuses the listing agent and an admin`() {
        userId = 12L // Agent 30, the listing's agent

        val fromListing = fallThrough(6006)

        assertEquals(HttpStatus.FORBIDDEN, fromListing.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, fromListing.body?.error?.code)

        val fromAdmin = asAdmin { fallThrough(6006) }

        assertEquals(HttpStatus.FORBIDDEN, fromAdmin.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, fromAdmin.body?.error?.code)
        assertEquals(MandateStatus.UNDER_OFFER, mandateDao.findById(1L).orElseThrow().status)
    }

    @Test
    fun `another tenant is not found`() {
        val response = fallThrough(6305)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `no token`() {
        anonymousUser = true

        val response = fallThrough(6006)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }

    @Test
    fun `two declarations race`() {
        val clients = listOf(client(user = AGENT), client(user = AGENT))
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val futures = clients.map { template ->
                pool.submit<Int> {
                    start.await()
                    template.postForEntity(
                        url("/v1/offers/6006/fall-through"),
                        FallThroughOfferRequest(version = 0, reason = OfferFallThroughReason.OTHER),
                        ErrorResponse::class.java,
                    ).statusCode.value()
                }
            }
            start.countDown()
            val statuses = futures.map { it.get(30, TimeUnit.SECONDS) }

            assertEquals(listOf(200), statuses.filter { it == 200 })
            assertEquals(1, statuses.count { it == 409 })
        } finally {
            pool.shutdownNow()
        }
    }

    private fun fallThrough(
        id: Long,
        version: Long = 0,
        reason: OfferFallThroughReason = OfferFallThroughReason.PROPERTY_UNAVAILABLE,
        comment: String? = null,
    ): ResponseEntity<ErrorResponse> =
        rest.postForEntity(
            "/v1/offers/$id/fall-through",
            FallThroughOfferRequest(version = version, reason = reason, comment = comment),
            ErrorResponse::class.java,
        )

    /** A client of its own for a concurrent call: the shared `rest` carries the test's caller, which two threads race on. */
    private fun client(user: Long): TestRestTemplate {
        val token = accessTokenService.create(
            application = ApplicationCode.ADMIN_CONSOLE,
            userId = user,
            roles = arrayOf("ROLE_USER"),
            tenantId = TENANT_ID,
            ttlSeconds = 3600,
        )
        val template = TestRestTemplate()
        template.restTemplate.interceptors.add(
            ClientHttpRequestInterceptor { request, body, execution ->
                request.headers.set(HttpHeaders.AUTHORIZATION, "Bearer $token")
                request.headers.set(HttpHeaders.USER_AGENT, "concurrent-test")
                request.headers.set("X-Device-ID", BaseEndpointIntegrationTest.DEVICE_ID)
                execution.execute(request, body)
            },
        )
        return template
    }
}
