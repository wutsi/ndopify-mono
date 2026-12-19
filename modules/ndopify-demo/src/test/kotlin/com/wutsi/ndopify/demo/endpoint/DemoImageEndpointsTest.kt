package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.DemoTest
import org.springframework.http.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DemoImageEndpointsTest : DemoTest() {
    @Test
    fun `AC3 - a demo photo is served without a token`() {
        val response = get("/demo/images/logement-1.jpg", null, ByteArray::class.java)

        assertEquals(200, response.statusCode.value())
        assertEquals(MediaType.IMAGE_JPEG, response.headers.contentType)
        assertTrue(response.body!!.isNotEmpty())
    }

    @Test
    fun `AC7 - nothing else is served under the photo path`() {
        listOf("/demo/images/../application.yml", "/demo/images/logement-9.jpg", "/demo/images/application.yml")
            .forEach { path ->
                val status = get(path, null, String::class.java).statusCode.value()
                assertTrue(status == 404 || status == 401, "$path answered $status")
            }
    }
}
