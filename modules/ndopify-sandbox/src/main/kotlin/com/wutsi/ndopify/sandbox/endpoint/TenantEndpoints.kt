package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.refdata.dto.SearchTenantResponse
import com.wutsi.ndopify.sandbox.world.SandboxTenant
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** `GET /v1/tenants`: public, like the server's. The sandbox has one tenant, [SandboxTenant], whatever the filters. */
@RestController
@RequestMapping("/v1/tenants")
class TenantEndpoints {
    @GetMapping
    fun search(): SearchTenantResponse = SearchTenantResponse(tenants = listOf(SandboxTenant.tenant()))
}
