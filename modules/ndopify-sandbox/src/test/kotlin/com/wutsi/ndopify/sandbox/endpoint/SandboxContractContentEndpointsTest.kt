package com.wutsi.ndopify.sandbox.endpoint

import kotlin.test.Test
import kotlin.test.assertEquals

class SandboxContractContentEndpointsTest {
    @Test
    fun `serves the committed contract only`() {
        val endpoints = SandboxContractContentEndpoints()

        assertEquals(200, endpoints.content("ctr-3005.html").statusCode.value())
        assertEquals(404, endpoints.content("ctr-3003.html").statusCode.value())
    }
}
