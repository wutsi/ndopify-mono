package com.wutsi.ndopify.cli

import com.wutsi.ndopify.refdata.dto.SearchTenantResponse
import com.wutsi.ndopify.refdata.dto.Tenant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TenantResolverTest {
    private val tenants = listOf(
        Tenant(id = 1, name = "Ndopify", domainName = "localhost"),
        Tenant(id = 2, name = "Other", domainName = "ndopify.com"),
    )
    private val transport = FakeTransport { request ->
        assertEquals("GET", request.method)
        assertEquals("https://api.example.com/v1/tenants", request.url)
        HttpResponse(200, jsonMapper.writeValueAsString(SearchTenantResponse(tenants)))
    }

    @Test
    fun `resolve - digits are an id and make no call`() {
        var calls = 0
        val resolver = TenantResolver(
            ApiClient("https://api.example.com", FakeTransport { calls++; HttpResponse(500, "") }),
        )
        assertEquals(12L, resolver.resolve("12"))
        assertEquals(0, calls)
    }

    @Test
    fun `resolve - a domain is matched case-insensitively`() {
        assertEquals(2L, TenantResolver(ApiClient("https://api.example.com", transport)).resolve("NDOPIFY.COM"))
    }

    @Test
    fun `resolve - an unknown domain stops`() {
        val ex = assertFailsWith<CliException> {
            TenantResolver(ApiClient("https://api.example.com", transport)).resolve("acme.io")
        }
        assertEquals("unknown tenant: acme.io", ex.message)
    }
}
