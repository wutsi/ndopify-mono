package com.wutsi.ndopify.platform.util.http

import com.wutsi.ndopify.common.dto.HttpHeader
import org.springframework.mock.web.MockHttpServletRequest
import kotlin.test.Test
import kotlin.test.assertEquals

class ClientIpTest {
    private fun request(remoteAddr: String = "10.0.0.1") = MockHttpServletRequest().apply { this.remoteAddr = remoteAddr }

    private fun forwarded(request: MockHttpServletRequest, ip: String, secret: String) = request.apply {
        addHeader(HttpHeader.FORWARDED_CLIENT_IP, ip)
        addHeader(HttpHeader.FORWARDED_CLIENT_IP_SECRET, secret)
    }

    @Test
    fun `a trusted forward is the visitor address`() {
        assertEquals("203.0.113.7", ClientIp("s3cret").of(forwarded(request(), "203.0.113.7", "s3cret")))
    }

    @Test
    fun `a wrong secret falls back to the remote address`() {
        assertEquals("10.0.0.1", ClientIp("s3cret").of(forwarded(request(), "203.0.113.7", "other")))
    }

    @Test
    fun `a blank secret never trusts the forward`() {
        assertEquals("10.0.0.1", ClientIp("").of(forwarded(request(), "203.0.113.7", "")))
    }

    @Test
    fun `a forwarded address without the secret header is ignored`() {
        val request = request().apply { addHeader(HttpHeader.FORWARDED_CLIENT_IP, "203.0.113.7") }
        assertEquals("10.0.0.1", ClientIp("s3cret").of(request))
    }

    @Test
    fun `a missing forward is the remote address`() {
        assertEquals("10.0.0.1", ClientIp("s3cret").of(request()))
    }

    @Test
    fun `a blank forwarded address is ignored`() {
        assertEquals("10.0.0.1", ClientIp("s3cret").of(forwarded(request(), " ", "s3cret")))
    }
}
