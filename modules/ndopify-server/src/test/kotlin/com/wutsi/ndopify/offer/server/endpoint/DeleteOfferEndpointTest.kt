package com.wutsi.ndopify.offer.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.offer.dto.CreateOfferRequest
import com.wutsi.ndopify.offer.dto.CreateOfferResponse
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * An agent deletes its DRAFT offer: the row and its document references go together, under the mandate's lock, and the
 * property can then receive a new offer. The property's agent alone may delete it.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql"])
class DeleteOfferEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var offerDao: OfferRepository

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private var admin = false

    override val roles: Array<String>
        get() = if (admin) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @Test
    fun `deletes the draft and its document rows`() {
        val response = deleteOk(5001)

        assertEquals(HttpStatus.NO_CONTENT, response.statusCode)
        assertFalse(offerDao.existsById(5001))
        assertEquals(0, documentRows(5001))
    }

    @Test
    fun `frees the property`() {
        assertEquals(HttpStatus.NO_CONTENT, deleteOk(5001).statusCode)

        val response = rest.postForEntity(
            "/v1/offers",
            CreateOfferRequest(mandateId = 1, matchId = 7, price = 200000, leaseTerm = 12),
            CreateOfferResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(3, offerDao.count()) // The fixture's 3 tenant-1 offers, one of them deleted then recreated
        assertFalse(offerDao.existsById(5001))
    }

    @Test
    fun `refuses another agent`() {
        userId = 12L // Agent 30's

        assertRefused(delete(5001), HttpStatus.FORBIDDEN, ErrorCode.MANDATE_ACCESS_DENIED)
        assertEquals(2, documentRows(5001))
    }

    @Test
    fun `refuses an admin`() {
        admin = true

        assertRefused(delete(5001), HttpStatus.FORBIDDEN, ErrorCode.MANDATE_ACCESS_DENIED)
        assertEquals(2, documentRows(5001))
    }

    @Test
    fun `unknown offer`() {
        assertRefused(delete(9999), HttpStatus.NOT_FOUND, ErrorCode.OFFER_NOT_FOUND)
    }

    @Test
    fun `another tenant`() {
        assertRefused(delete(5004), HttpStatus.NOT_FOUND, ErrorCode.OFFER_NOT_FOUND)
    }

    @Test
    fun `refuses an anonymous caller`() {
        anonymousUser = true

        val response = rest.exchange("/v1/offers/5001", HttpMethod.DELETE, null, ErrorResponse::class.java)

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
        assertTrue(offerDao.existsById(5001))
    }

    private fun deleteOk(id: Long): ResponseEntity<Void> =
        rest.exchange("/v1/offers/$id", HttpMethod.DELETE, null, Void::class.java)

    private fun delete(id: Long) =
        rest.exchange("/v1/offers/$id", HttpMethod.DELETE, null, ErrorResponse::class.java)

    private fun documentRows(offerId: Long): Int =
        jdbc.queryForObject("SELECT COUNT(*) FROM T_OFFER_DOCUMENT WHERE offer_id = $offerId", Int::class.java)!!

    private fun assertRefused(
        response: ResponseEntity<ErrorResponse>,
        status: HttpStatus,
        code: String,
    ) {
        assertEquals(status, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        assertTrue(offerDao.existsById(5001))
        assertEquals(2, documentRows(5001))
    }
}
