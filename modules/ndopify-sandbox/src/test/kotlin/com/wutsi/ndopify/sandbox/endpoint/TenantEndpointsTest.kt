package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.refdata.dto.SearchTenantResponse
import com.wutsi.ndopify.sandbox.SandboxTest
import kotlin.test.Test
import kotlin.test.assertEquals

class TenantEndpointsTest : SandboxTest() {
    @Test
    fun `AC7 - serves one tenant, the sandbox tenant 9999, with the local portal URLs`() {
        val response = rest.getForEntity("/v1/tenants?active=true", SearchTenantResponse::class.java)

        assertEquals(200, response.statusCode.value())
        val tenant = response.body!!.tenants.single()
        assertEquals(9999L, tenant.id)
        assertEquals("http://localhost:8081", tenant.partnerCentralUrl)
        assertEquals("http://localhost:8082", tenant.publicPortalUrl)
        assertEquals("http://localhost:8083", tenant.eSignaturePortalUrl)
        assertEquals("dd MMM yyyy", tenant.dateFormat)
    }
}
