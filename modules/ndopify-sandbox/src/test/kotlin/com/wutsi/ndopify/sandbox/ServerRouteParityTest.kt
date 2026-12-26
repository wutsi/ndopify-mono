package com.wutsi.ndopify.sandbox

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServerRouteParityTest : SandboxTest() {
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private lateinit var mapping: RequestMappingHandlerMapping

    @Test
    fun `AC8 - every route the mock serves is a server route`() {
        val served = mapping.handlerMethods.keys.flatMap { info ->
            info.methodsCondition.methods.flatMap { method ->
                info.patternValues.map { path -> Routes.normalise(method.name, path) }
            }
        }.filterNot { it.substringAfter(' ').startsWith("/sandbox/") }
        assertTrue("GET /v1/agents/{}" in served, "The check must see the routes with a path variable: $served")

        val orphans = served - Routes.serverRoutes()
        assertEquals(emptyList(), orphans, "Routes the mock serves but ndopify-server does not: $orphans")
    }

    @Test
    fun `AC8 - routes differing only by parameter name or query are the same route`() {
        assertEquals(Routes.normalise("GET", "/v1/agents/{id}"), Routes.normalise("get", "/v1/agents/{agentId}?period=X"))
        assertEquals("POST /v1/kyc/cases/{}/submit", Routes.normalise("post", "/v1/kyc/cases/{caseId}/submit"))
    }
}
