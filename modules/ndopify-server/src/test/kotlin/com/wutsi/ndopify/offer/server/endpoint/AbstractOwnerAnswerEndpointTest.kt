package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.OwnerRefuseOfferRequest
import com.wutsi.ndopify.offer.dto.SignOfferRequest
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.security.server.service.AccessTokenService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.resttestclient.TestRestTemplate
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseEntity
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.test.context.jdbc.Sql
import java.sql.Timestamp

/**
 * The owner's side of an offer (`OwnerAnswerEndpoint.sql`, on top of the buyer's and the handoff's fixtures): user 15
 * (party 102) is the owner of listing 120, customer 12. Offer 6006 (with its buyer's signature) is transmitted to him,
 * 6102 is a second one on the same listing for the same search mandate, 6201 a third one for another search mandate
 * (customer 13), and 6005 has not reached him yet; 6001/6003/6005/6101/6102/6201 are the listing's open competitors and
 * 5001/5002/6002 the buyer's other open offers.
 */
@Sql(
    value = [
        "/db/test/clean.sql",
        "/db/test/offer/OfferEndpoint.sql",
        "/db/test/offer/AnswerOfferEndpoint.sql",
        "/db/test/offer/HandoffOfferEndpoint.sql",
        "/db/test/offer/OwnerAnswerEndpoint.sql",
    ],
)
abstract class AbstractOwnerAnswerEndpointTest : AbstractAnswerOfferEndpointTest() {
    companion object {
        const val OWNER_USER = 15L
        const val OWNER_PARTY = 102L
        const val SEARCH_MANDATE = 1L
        const val OTHER_SEARCH_MANDATE = 30L
        const val LISTING_MANDATE = 20L

        const val LINK_WITH_OWNER = "00000000-0000-4000-8000-000000006006"
        const val LINK_WITH_AGENT = "00000000-0000-4000-8000-000000006005"
        const val LINK_RACE = "00000000-0000-4000-8000-000000006102"
        const val LINK_DISTINCT_MANDATE = "00000000-0000-4000-8000-000000006201"

        const val CONTENT_HASH_WITH_OWNER =
            "8292f895c3cfb308c7fb54dd7cf7bb8c06fd615c1786b1108105ca20aea4ed71"
        const val CONTENT_HASH_RACE =
            "601ba87f835d682a03314e274e06792300e389e47f10c27d59a25eb25b20a93a"
        const val CONTENT_HASH_DISTINCT_MANDATE =
            "8785dd657229f524ceedecbde63fd553fd004a36f0e73e5c703c659519973f91"

        const val OWNER_EMAIL = "owner@example.com"
        const val OWNER_NAME = "Synthetic Owner"
        const val BUYER_EMAIL = "customer@example.com"
        const val BUYER_NAME = "Synthetic Customer"
    }

    @Autowired
    private lateinit var accessTokenService: AccessTokenService

    @Value("\${local.server.port}")
    private var port: Int = 0

    /** Runs [block] as the owner from the e-signature portal, then restores the test's own caller. */
    protected fun <T> asOwner(block: () -> T): T {
        val user = userId
        val application = app
        val administrator = admin
        userId = OWNER_USER
        app = ApplicationCode.E_SIGNATURE
        admin = false
        try {
            return block()
        } finally {
            userId = user
            app = application
            admin = administrator
        }
    }

    protected fun approve(
        link: String,
        request: SignOfferRequest = request(CONTENT_HASH_WITH_OWNER),
    ): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/offers/links/$link/approve", request, ErrorResponse::class.java)

    protected fun refuseByOwner(
        link: String,
        request: OwnerRefuseOfferRequest,
    ): ResponseEntity<ErrorResponse> =
        rest.postForEntity("/v1/offers/links/$link/refuse-owner", request, ErrorResponse::class.java)

    protected fun request(
        contentHash: String,
        ipAddress: String = "192.168.1.10",
        userAgent: String? = "Mozilla/5.0 (Owner)",
    ) = SignOfferRequest(contentHash = contentHash, ipAddress = ipAddress, userAgent = userAgent)

    /**
     * A client of its own for a concurrent call: the shared `rest` carries the test instance's caller, which two
     * threads would race on. Absolute URLs, since a bare [TestRestTemplate] has no root.
     */
    protected fun client(application: String, user: Long): TestRestTemplate {
        val token = accessTokenService.create(
            application = application,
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

    protected fun url(path: String): String = "http://localhost:$port$path"

    protected fun mandateStatus(mandateId: Long): String =
        jdbc.queryForObject("SELECT status FROM T_MANDATE WHERE id = ?", String::class.java, mandateId)!!

    protected fun closeReason(offerId: Long): String? =
        jdbc.queryForObject("SELECT close_reason FROM T_OFFER WHERE id = ?", String::class.java, offerId)

    protected fun closedAt(offerId: Long): Timestamp? =
        jdbc.queryForObject("SELECT closed_at FROM T_OFFER WHERE id = ?", Timestamp::class.java, offerId)

    protected fun signatureCount(): Int =
        jdbc.queryForObject("SELECT COUNT(*) FROM T_OFFER_SIGNATURE", Int::class.java)!!

    /** The owner's own answer on an offer: the buyer's signature, when the fixture has one, is not counted. */
    protected fun ownerSignatureCount(offerId: Long): Int =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM T_OFFER_SIGNATURE WHERE offer_id = ? AND role = 'OWNER'",
            Int::class.java,
            offerId,
        )!!
}
