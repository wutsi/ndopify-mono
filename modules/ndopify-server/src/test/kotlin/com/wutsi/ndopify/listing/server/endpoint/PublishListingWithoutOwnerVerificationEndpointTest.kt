package com.wutsi.ndopify.listing.server.endpoint

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.AlternateConfiguration
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.service.publisher.ListingContentGenerator
import com.wutsi.ndopify.listing.server.service.publisher.ListingContentInfo
import com.wutsi.ndopify.mandate.server.service.OwnershipReasonCodes
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The publication gate off: a PENDING or unusable verdict no longer refuses, a contradicted one still does, and the
 * listing status still does. Fixture: see PublishListingEndpointTest.
 */
@AlternateConfiguration
@Sql(value = ["/db/test/clean.sql", "/db/test/listing/PublishListingEndpoint.sql"])
class PublishListingWithoutOwnerVerificationEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    override val roles = arrayOf(RoleCode.ADMIN) // The changes: see ListingAccessEndpointTest for the others

    @Autowired
    private lateinit var dao: ListingRepository

    @MockitoBean
    private lateinit var generator: ListingContentGenerator

    @BeforeTest
    fun setUpGenerator() {
        doReturn(ListingContentInfo(title = "Appartement à louer, 3 chambres, Yaoundé (Bastos)"))
            .whenever(generator).generate(any())
    }

    @Test
    fun `a pending owner is published`() {
        assertEquals(HttpStatus.OK, publish(103L).statusCode)
        awaitAsyncTasks()

        val listing = dao.findById(103L).get()
        assertEquals(ListingStatus.PUBLISHED, listing.status)
        assertEquals(0, listing.retries)
        assertFalse(listing.ownershipVerified)
    }

    @Test
    fun `a contradicted owner is refused with the reasons`() {
        val response = publish(104L)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.LISTING_OWNERSHIP_NOT_VERIFIED, response.body?.error?.code)
        assertEquals(
            listOf(OwnershipReasonCodes.ID_EXPIRED, OwnershipReasonCodes.DOCUMENT_NAME_MISMATCH),
            reasons(response),
        )
        val listing = dao.findById(104L).get()
        assertEquals(ListingStatus.VERIFIED, listing.status)
        assertFalse(listing.ownershipVerified)
    }

    @Test
    fun `an in-flight owner is published`() {
        assertEquals(HttpStatus.OK, publish(105L).statusCode)
        awaitAsyncTasks()

        val listing = dao.findById(105L).get()
        assertEquals(ListingStatus.PUBLISHED, listing.status)
        assertFalse(listing.ownershipVerified)
    }

    @Test
    fun `the contradiction 409 carries no name, document nor path`() {
        val body = rest.postForEntity("/v1/listings/104/publish", null, String::class.java).body!!

        assertFalse(body.contains("Ray"), body)
        assertFalse(body.contains("Pierre"), body)
        assertFalse(body.contains("TF-"), body)
        assertFalse(body.contains("mandate/"), body)
        assertFalse(body.contains("1003"), body)
    }

    @Test
    fun `a verified owner is published`() {
        assertEquals(HttpStatus.OK, publish(100L).statusCode)
        awaitAsyncTasks()

        assertEquals(ListingStatus.PUBLISHED, dao.findById(100L).get().status)
        assertTrue(dao.findById(100L).get().ownershipVerified)
    }

    @Test
    fun `a listing not verified is still refused`() {
        val response = publish(101L)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.LISTING_NOT_VERIFIED, response.body?.error?.code)
        assertEquals(ListingStatus.UNDER_VERIFICATION, dao.findById(101L).get().status)
    }

    @Test
    fun `not found - 404`() {
        val response = publish(999L)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.LISTING_NOT_FOUND, response.body?.error?.code)
    }

    private fun reasons(response: ResponseEntity<ErrorResponse>): List<*> {
        val reasons = response.body!!.error.data!!["reasons"] as List<*>
        return reasons.map { reason -> (reason as Map<*, *>)["code"] }
    }

    private fun publish(id: Long) =
        rest.postForEntity("/v1/listings/$id/publish", null, ErrorResponse::class.java)
}
