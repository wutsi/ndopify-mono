package com.wutsi.ndopify.listing.server.job

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.BaseEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.listing.server.service.verifier.ListingImageInfoExtractor
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The job's catch-up of a listing left UNDER_VERIFICATION, against the real database: it verifies it, re-tries a
 * failure, and sends back one a verifier rejects. No mock of the services, the job or the verifiers. The request path
 * is covered by `VerifyListingTriggeredEndpointTest` and `PublishListingEndpointTest` (AC1, AC2).
 *
 * Only the vision LLM is mocked, never called anyway: the photos are already VERIFIED, but one that can't be
 * downloaded.
 */
@Sql(value = ["/db/test/clean.sql", "/db/test/listing/VerifyListingsJob.sql"])
class VerifyListingsJobTest : BaseEndpointIntegrationTest() {
    @Autowired
    private lateinit var jobs: ListingJobs

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @MockitoBean
    private lateinit var extractor: ListingImageInfoExtractor

    @Test
    fun verified() {
        sendForVerification(100L)

        jobs.verify()

        val listing = listing(100L)
        assertEquals("VERIFIED", listing["status"])
        assertEquals(null, listing["error_codes"])
        assertEquals(0, listing["retries"])
        verify(extractor, never()).extract(any(), any())
    }

    @Test
    fun `verifier error - back to draft, with the error code`() {
        sendForVerification(101L)

        jobs.verify()

        val listing = listing(101L)
        assertEquals("DRAFT", listing["status"])
        assertEquals(ErrorCode.LISTING_OUTSIDE_NEIGHBORHOOD, listing["error_codes"])
    }

    @Test
    fun `verifier failure - left to be retried by the next run`() {
        sendForVerification(102L)

        jobs.verify()

        val listing = listing(102L)
        assertEquals("UNDER_VERIFICATION", listing["status"])
        assertEquals(1, listing["retries"])
        assertEquals(ErrorCode.INTERNAL_ERROR, listing["error_codes"])

        // The next run picks it up again
        jobs.verify()

        assertEquals(2, listing(102L)["retries"])
    }

    // Left UNDER_VERIFICATION by the fixture, as a listing whose verification request was lost or failed is
    private fun sendForVerification(id: Long) {
        jdbc.update("UPDATE T_LISTING SET status = 'UNDER_VERIFICATION' WHERE id = ?", id)
    }

    // Read without the tenant filter: the test thread has no tenant
    private fun listing(id: Long): Map<String, Any?> =
        jdbc.queryForMap("SELECT status, error_codes, retries FROM T_LISTING WHERE id=?", id)
}
