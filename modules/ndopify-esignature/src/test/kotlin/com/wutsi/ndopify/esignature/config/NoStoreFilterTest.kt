package com.wutsi.ndopify.esignature.config

import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockFilterChain
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NoStoreFilterTest {
    private val filter = NoStoreFilter()

    private fun cacheControl(path: String): String? {
        val response = MockHttpServletResponse()
        filter.doFilter(MockHttpServletRequest("GET", path), response, MockFilterChain())
        return response.getHeader("Cache-Control")
    }

    @Test
    fun `the sign page is never stored`() = assertEquals("no-store", cacheControl("/sign/cp-1"))

    @Test
    fun `the offer page is never stored`() = assertEquals("no-store", cacheControl("/offers/link-1"))

    @Test
    fun `assets keep their own cache headers`() = assertNull(cacheControl("/assets/css/esignature.css"))

    @Test
    fun `the public verify pages are not affected`() = assertNull(cacheControl("/verify/42/hash"))
}
