package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.offer.dto.CloseOfferRequest
import com.wutsi.ndopify.offer.dto.GetOfferResponse
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.security.server.service.AccessTokenService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.resttestclient.TestRestTemplate
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The accepted offer closes at its frozen price: A (the search mandate's agent) alone closes it, both mandates go
 * CLOSED together with the deal recorded, the offer keeps OWNER_APPROVED with its close date, the listing leaves the
 * market and the open visits are cancelled. B, an admin and another tenant are refused; a mandate that left
 * UNDER_OFFER refuses the whole close.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/HandoffOfferEndpoint.sql",
        "/db/test/offer/CloseOfferEndpoint.sql",
    ],
)
class OfferCloseEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var mandateDao: MandateRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var accessTokenService: AccessTokenService

    @Value("\${local.server.port}")
    private var port: Int = 0

    @Test
    fun `closes both mandates at the offer price`() {
        val response = close(6300)

        assertEquals(HttpStatus.OK, response.statusCode)
        val search = mandateDao.findById(1L).orElseThrow()
        assertEquals(MandateStatus.CLOSED, search.status)
        assertEquals(245000L, search.finalPrice)
        assertEquals(6300L, search.dealOfferId)
        assertNotNull(search.closedAt)
        assertEquals(search.closedAt, search.modifiedAt)
        val age = Duration.ofMillis(search.closedAt!!.time - search.approvedAt!!.time).toDays().toInt()
        assertEquals(age, search.age)

        val listing = mandateDao.findById(20L).orElseThrow()
        assertEquals(MandateStatus.CLOSED, listing.status)
        assertEquals(245000L, listing.finalPrice)
            // The offer's own price, never a typed one
        assertEquals(6300L, listing.dealOfferId)
        val listingAge = Duration.ofMillis(listing.closedAt!!.time - listing.approvedAt!!.time).toDays().toInt()
        assertEquals(listingAge, listing.age)

        // The offer records the close and keeps its accepted status
        val offer = offerDao.findById(6300L).orElseThrow()
        assertEquals(OfferStatus.OWNER_APPROVED, offer.status)
        assertNotNull(offer.closedAt)
        assertEquals(OfferCloseReason.DEAL_CLOSED, offer.closeReason)
    }

    @Test
    fun `closes a sale at the offer price`() {
        assertEquals(HttpStatus.OK, close(6301).statusCode)

        assertEquals(240000000L, mandateDao.findById(5L).orElseThrow().finalPrice)
        assertEquals(240000000L, mandateDao.findById(17L).orElseThrow().finalPrice)
        assertEquals(6301L, mandateDao.findById(5L).orElseThrow().dealOfferId)
    }

    @Test
    fun `the published listing of a rental is rented`() {
        assertEquals(HttpStatus.OK, close(6300).statusCode)

        val listing = jdbc.queryForMap("SELECT status, closed_at FROM T_LISTING WHERE id=120")
        assertEquals("RENTED", listing["status"])
        assertNotNull(listing["closed_at"])
    }

    @Test
    fun `the published listing of a sale is sold`() {
        assertEquals(HttpStatus.OK, close(6301).statusCode)

        val listing = jdbc.queryForMap("SELECT status, closed_at FROM T_LISTING WHERE id=104")
        assertEquals("SOLD", listing["status"])
        assertNotNull(listing["closed_at"])
    }

    @Test
    fun `a listing not published is left as is`() {
        assertEquals(HttpStatus.OK, close(6302).statusCode)

        val listing = jdbc.queryForMap("SELECT status, closed_at FROM T_LISTING WHERE id=103")
        assertEquals("SOLD", listing["status"])
        assertNull(listing["closed_at"])
    }

    @Test
    fun `cancels the open visits and leaves a checked-in one`() {
        assertEquals(HttpStatus.OK, close(6300).statusCode)
        awaitAsyncTasks()

        assertEquals("CANCELLED", visitStatus(7001))
        assertEquals("CANCELLED", visitStatus(7002))
        assertEquals("CANCELLED", visitStatus(7003))
        assertEquals("CHECKED_IN", visitStatus(7004))
        assertEquals("CANCELLED", visitStatus(7005))
        assertEquals("COMPLETED", visitStatus(7006))
        assertEquals("SYSTEM", jdbc.queryForObject("SELECT cancelled_by FROM T_VISIT WHERE id=7001", String::class.java))
    }

    @Test
    fun `refuses a mandate that is not under offer`() {
        val response = close(6303)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, response.body?.error?.code)
        assertEquals(MandateStatus.UNDER_OFFER, mandateDao.findById(1L).orElseThrow().status)
        assertEquals(MandateStatus.APPROVED, mandateDao.findById(21L).orElseThrow().status)
        assertNull(offerDao.findById(6303L).orElseThrow().closedAt)
    }

    @Test
    fun `refuses an offer not accepted by the owner`() {
        val response = close(6304)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_OWNER_APPROVED, response.body?.error?.code)
        assertEquals(MandateStatus.UNDER_OFFER, mandateDao.findById(1L).orElseThrow().status)
    }

    @Test
    fun `refuses a stale version`() {
        val response = close(6307, version = 2)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_VERSION_CONFLICT, response.body?.error?.code)
        assertEquals(MandateStatus.UNDER_OFFER, mandateDao.findById(1L).orElseThrow().status)
        assertNull(offerDao.findById(6307L).orElseThrow().closedAt)
    }

    @Test
    fun `refuses a second close`() {
        assertEquals(HttpStatus.OK, close(6300).statusCode)

        val response = close(6300)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_OWNER_APPROVED, response.body?.error?.code)
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM T_MANDATE WHERE id=1 AND status='CLOSED'", Int::class.java))
    }

    @Test
    fun `refuses the listing agent`() {
        userId = 12L // Agent 30, the listing's agent

        val response = close(6300)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
        assertEquals(MandateStatus.UNDER_OFFER, mandateDao.findById(1L).orElseThrow().status)
    }

    @Test
    fun `refuses an admin`() {
        val response = asAdmin { close(6300) }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `another tenant is not found`() {
        val response = close(6305)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `no token`() {
        anonymousUser = true

        val response = close(6300)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
    }

    @Test
    fun `an unknown offer is not found`() {
        val response = close(999999)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.OFFER_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `never carries contact, document or evidence`() {
        assertEquals(HttpStatus.OK, close(6300).statusCode)

        val offer = rest.getForEntity("/v1/offers/6300", GetOfferResponse::class.java).body!!.offer.toString()

        // The close adds no contact, document, path nor signature evidence to what the search agent may read
        listOf(
            "customer@example.com",
            "owner@example.com",
            "192.168",
            "Mozilla",
            "0123456789abcdef",
            "signatureSalt",
            "ipAddress",
            "userAgent",
        ).forEach { secret -> assertFalse(offer.contains(secret), secret) }
    }

    @Test
    fun `two closes race, exactly one wins`() {
        val clients = listOf(client(user = 11L), client(user = 11L))
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val futures = clients.map { template ->
                pool.submit<Int> {
                    start.await()
                    template.postForEntity(url("/v1/offers/6300/close"), CloseOfferRequest(), ErrorResponse::class.java)
                        .statusCode.value()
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

    private fun close(id: Long, version: Long = 0): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/offers/$id/close", CloseOfferRequest(version = version), ErrorResponse::class.java)

    private fun visitStatus(id: Long): String? =
        jdbc.queryForObject("SELECT status FROM T_VISIT WHERE id=$id", String::class.java)

    private fun url(path: String): String = "http://localhost:$port$path"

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
