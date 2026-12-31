package com.wutsi.ndopify.listing.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.server.service.verifier.ListingImageInfoExtractor
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals

@Sql(value = ["/db/test/clean.sql", "/db/test/listing/VerifyListingsJob.sql"])
class VerifyListingTriggeredEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    override val roles = arrayOf(RoleCode.ADMIN)

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @MockitoBean
    private lateinit var extractor: ListingImageInfoExtractor

    @Test
    fun `AC1 - a listing sent for verification is verified without the job`() {
        send(100L)

        awaitAsyncTasks()

        val listing = listing(100L)
        assertEquals("VERIFIED", listing["status"])
        assertEquals(null, listing["error_codes"])
        assertEquals(0, listing["retries"])
    }

    @Test
    fun `AC1 - a listing a verifier rejects is sent back to draft without the job`() {
        send(101L)

        awaitAsyncTasks()

        val listing = listing(101L)
        assertEquals("DRAFT", listing["status"])
        assertEquals(ErrorCode.LISTING_OUTSIDE_NEIGHBORHOOD, listing["error_codes"])
    }

    @Test
    fun `AC1 - a verifier failure leaves the listing for the job to retry`() {
        send(102L)

        awaitAsyncTasks()

        val listing = listing(102L)
        assertEquals("UNDER_VERIFICATION", listing["status"])
        assertEquals(1, listing["retries"])
        assertEquals(ErrorCode.INTERNAL_ERROR, listing["error_codes"])
    }

    private fun send(id: Long) {
        val response = rest.postForEntity("/v1/listings/$id/verify", null, ErrorResponse::class.java)
        assertEquals(HttpStatus.OK, response.statusCode)
    }

    // Read without the tenant filter: the test thread has no tenant
    private fun listing(id: Long): Map<String, Any?> =
        jdbc.queryForMap("SELECT status, error_codes, retries FROM T_LISTING WHERE id=?", id)
}
