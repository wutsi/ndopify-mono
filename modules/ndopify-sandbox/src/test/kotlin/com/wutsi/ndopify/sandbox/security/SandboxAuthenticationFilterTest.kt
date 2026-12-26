package com.wutsi.ndopify.sandbox.security

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.GetListingResponse
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.SearchListingImageResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.world.Personas
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Who reads the listings without a sandbox token, as the server's `PublicEndpoints` and `JwtAuthenticationFilter` let them. */
class SandboxAuthenticationFilterTest : SandboxTest() {
    @Test
    fun `AC9 - a published listing is read without a token, without its exact location`() {
        val response = get("/v1/listings/5101", null, GetListingResponse::class.java)

        assertEquals(200, response.statusCode.value())
        val listing = response.body!!.listing
        assertEquals(5101L, listing.id)
        assertNull(listing.accessDirections)
        assertNull(listing.latitude)
        assertNull(listing.longitude)
    }

    @Test
    fun `AC9 - a draft is a 404 without a token`() {
        listOf("/v1/listings/5002", "/v1/listings/5002/images").forEach { path ->
            val response = get(path, null, ErrorResponse::class.java)
            assertEquals(404, response.statusCode.value(), path)
            assertEquals(ErrorCode.LISTING_NOT_FOUND, response.body!!.error.code, path)
        }
    }

    @Test
    fun `AC9 - only verified photos without a token`() {
        val images = get("/v1/listings/5004/images", null, SearchListingImageResponse::class.java).body!!.images

        assertEquals(5, images.size)
        assertTrue(images.all { it.status == ImageStatus.VERIFIED })

        // A visitor asking for the refused ones still gets the VERIFIED photos only
        val asked = get("/v1/listings/5004/images?status=REJECTED", null, SearchListingImageResponse::class.java)
        assertTrue(asked.body!!.images.all { it.status == ImageStatus.VERIFIED })
    }

    @Test
    fun `AC9 - a foreign token reads as a visitor`() {
        val published = get("/v1/listings/5101", "not-a-sandbox-token", GetListingResponse::class.java)
        assertEquals(200, published.statusCode.value())
        assertNull(published.body!!.listing.latitude)

        val draft = get("/v1/listings/5002", "not-a-sandbox-token", ErrorResponse::class.java)
        assertEquals(404, draft.statusCode.value())
        assertEquals(ErrorCode.LISTING_NOT_FOUND, draft.body!!.error.code)
    }

    @Test
    fun `AC9 - the busy agent still reads his draft through the optional route`() {
        val token = signIn(Personas.BUSY_AGENT)

        val listing = get("/v1/listings/5002", token, GetListingResponse::class.java)
        assertEquals(200, listing.statusCode.value())
        assertNotNull(listing.body!!.listing.latitude)

        val images = get("/v1/listings/5002/images", token, SearchListingImageResponse::class.java).body!!.images
        assertTrue(images.any { it.status == ImageStatus.REJECTED })
    }

    @Test
    fun `AC9 - other routes still need a token`() {
        listOf(
            "/v1/listings",
            "/v1/listings/stats?listing-id=5101",
            "/v1/listings/co-brokerage?listing-id=5101",
            "/v1/mandates",
            "/v1/mandates/3002",
            "/v1/agents/1004",
        ).forEach { path ->
            val response = get(path, null, ErrorResponse::class.java)
            assertEquals(401, response.statusCode.value(), path)
            assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body!!.error.code, path)
        }
    }
}
