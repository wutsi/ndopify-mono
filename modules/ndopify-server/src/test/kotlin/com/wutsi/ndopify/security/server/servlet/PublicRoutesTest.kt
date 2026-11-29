package com.wutsi.ndopify.security.server.servlet

import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PublicRoutesTest {
    private val storage = "/storage/listings/101/images/a.png"

    @Test
    fun `local storage - the route is public and tenant-independent`() {
        val routes = PublicRoutes("local", "/storage")

        assertTrue(routes.open.any { it.matches(MockHttpServletRequest("GET", storage)) })
        assertTrue(routes.tenantIndependent.any { it.matches(MockHttpServletRequest("GET", storage)) })
        assertTrue(routes.open.any { it.matches(MockHttpServletRequest("GET", "/v1/tenants")) })
    }

    @Test
    fun `s3 - the route is not public but needs no tenant`() {
        val routes = PublicRoutes("s3", "/storage")

        assertFalse(routes.open.any { it.matches(MockHttpServletRequest("GET", storage)) })
        assertTrue(routes.tenantIndependent.any { it.matches(MockHttpServletRequest("GET", storage)) })
    }

    @Test
    fun `s3 - a look-alike path is neither`() {
        val routes = PublicRoutes("s3", "/storage")
        val request = MockHttpServletRequest("GET", "/storagefoo/a.png")

        assertFalse(routes.open.any { it.matches(request) })
        assertFalse(routes.tenantIndependent.any { it.matches(request) })
    }
}
