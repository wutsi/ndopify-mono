package com.wutsi.ndopify.demo.endpoint

import kotlin.test.Test
import kotlin.test.assertEquals

class DemoContractContentEndpointsTest {
    @Test
    fun `serves the committed contract only`() {
        val endpoints = DemoContractContentEndpoints()

        assertEquals(200, endpoints.content("ctr-3005.html").statusCode.value())
        assertEquals(404, endpoints.content("ctr-3003.html").statusCode.value())
    }
}
