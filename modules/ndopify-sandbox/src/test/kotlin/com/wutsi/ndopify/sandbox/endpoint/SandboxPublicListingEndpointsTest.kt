package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.sandbox.SandboxTest
import org.springframework.http.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SandboxPublicListingEndpointsTest : SandboxTest() {
    @Test
    fun `AC1 - the public listings route lists every public listing's URL`() {
        val response = get("/sandbox/public-listings", null, String::class.java)

        assertEquals(200, response.statusCode.value())
        assertTrue(MediaType.TEXT_PLAIN.isCompatibleWith(response.headers.contentType!!), "${response.headers.contentType}")
        val lines = response.body!!.lines().filter { it.isNotBlank() }
        lines.forEach { line ->
            assertTrue(Regex("^(rental|sale|under-offer|sold|rented) http://localhost:8082/douala/[a-z]+/listing/\\d+/[a-z0-9-]+$").matches(line), line)
        }

        val states = lines.associate { line -> line.substringAfter("/listing/").substringBefore('/').toLong() to line.substringBefore(' ') }
        assertEquals(
            mapOf(
                5004L to "rental",
                5101L to "rental",
                5102L to "rental",
                5103L to "rental",
                5104L to "rental",
                5105L to "rental",
                5106L to "rental",
                5107L to "sale",
                5108L to "under-offer",
                5109L to "sold",
                5110L to "rented",
                5111L to "rental",
                5112L to "rental",
                5113L to "under-offer",
                5114L to "under-offer",
                5117L to "under-offer",
                5118L to "under-offer",
                5119L to "under-offer",
                5120L to "under-offer",
                5121L to "under-offer",
                5122L to "sold",
                5123L to "rented",
                5124L to "rented",
                5125L to "rented",
            ),
            states,
        )
        assertEquals(states.keys.sorted(), states.keys.toList())
    }
}
