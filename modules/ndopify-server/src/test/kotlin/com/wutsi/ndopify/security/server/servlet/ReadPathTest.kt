package com.wutsi.ndopify.security.server.servlet

import kotlin.test.Test
import kotlin.test.assertEquals

class ReadPathTest {
    @Test
    fun `entity - the first segment after v1`() {
        assertEquals("mandates", ReadPath.entity("/v1/mandates/5"))
        assertEquals("contracts", ReadPath.entity("/v1/contracts/c-1"))
        assertEquals("tenants", ReadPath.entity("/v1/tenants"))
    }

    @Test
    fun `entity - a path without an entity is unknown`() {
        assertEquals("unknown", ReadPath.entity("/v1"))
        assertEquals("unknown", ReadPath.entity("/"))
    }
}
