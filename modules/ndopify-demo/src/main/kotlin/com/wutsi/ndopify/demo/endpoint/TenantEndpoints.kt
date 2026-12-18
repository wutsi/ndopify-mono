package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.world.DemoTenant
import com.wutsi.ndopify.refdata.dto.SearchTenantResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** `GET /v1/tenants`: public, like the server's. The demo has one tenant, [DemoTenant], whatever the filters. */
@RestController
@RequestMapping("/v1/tenants")
class TenantEndpoints {
    @GetMapping
    fun search(): SearchTenantResponse = SearchTenantResponse(tenants = listOf(DemoTenant.tenant()))
}
