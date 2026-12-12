package com.wutsi.ndopify.web.core.client

import com.wutsi.ndopify.common.dto.HttpHeader
import jakarta.servlet.http.HttpServletRequest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes

class ForwardedClientIpClientHttpRequestInterceptorTest {
    @AfterEach
    fun tearDown() {
        RequestContextHolder.resetRequestAttributes()
    }

    @Test
    fun `adds the visitor address and the shared secret`() {
        val (server, rest) = client("s3cret") { incoming("203.0.113.7") }
        server.expect(requestTo("http://localhost:8080/v1/mandates"))
            .andExpect(header(HttpHeader.FORWARDED_CLIENT_IP, "203.0.113.7"))
            .andExpect(header(HttpHeader.FORWARDED_CLIENT_IP_SECRET, "s3cret"))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))

        rest.post().uri("/v1/mandates").retrieve().body<String>()

        server.verify()
    }

    @Test
    fun `keeps the headers set by the caller`() {
        val (server, rest) = client("s3cret") { incoming("203.0.113.7") }
        server.expect(requestTo("http://localhost:8080/v1/mandates"))
            .andExpect(header(HttpHeader.FORWARDED_CLIENT_IP, "198.51.100.9"))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))

        rest.post().uri("/v1/mandates")
            .header(HttpHeader.FORWARDED_CLIENT_IP, "198.51.100.9")
            .retrieve().body<String>()

        server.verify()
    }

    @Test
    fun `adds nothing when the secret is blank`() {
        val (server, rest) = client("") { incoming("203.0.113.7") }
        server.expect(requestTo("http://localhost:8080/v1/mandates"))
            .andExpect(headerDoesNotExist(HttpHeader.FORWARDED_CLIENT_IP))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))

        rest.post().uri("/v1/mandates").retrieve().body<String>()

        server.verify()
    }

    @Test
    fun `adds nothing outside a web request`() {
        val (server, rest) = client("s3cret") { null }
        server.expect(requestTo("http://localhost:8080/v1/mandates"))
            .andExpect(headerDoesNotExist(HttpHeader.FORWARDED_CLIENT_IP))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))

        rest.post().uri("/v1/mandates").retrieve().body<String>()

        server.verify()
    }

    @Test
    fun `reads the current request from RequestContextHolder by default`() {
        RequestContextHolder.setRequestAttributes(ServletRequestAttributes(incoming("203.0.113.7")))
        val builder = RestClient.builder().requestInterceptor(ForwardedClientIpClientHttpRequestInterceptor("s3cret"))
        val server = MockRestServiceServer.bindTo(builder).build()
        val rest = builder.baseUrl("http://localhost:8080").build()
        server.expect(requestTo("http://localhost:8080/v1/mandates"))
            .andExpect(header(HttpHeader.FORWARDED_CLIENT_IP, "203.0.113.7"))
            .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON))

        rest.post().uri("/v1/mandates").retrieve().body<String>()

        server.verify()
    }

    private fun incoming(remoteAddr: String) = MockHttpServletRequest().apply { this.remoteAddr = remoteAddr }

    private fun client(secret: String, request: () -> HttpServletRequest?): Pair<MockRestServiceServer, RestClient> {
        val builder = RestClient.builder()
            .requestInterceptor(ForwardedClientIpClientHttpRequestInterceptor(secret, request))
        val server = MockRestServiceServer.bindTo(builder).build()
        return server to builder.baseUrl("http://localhost:8080").build()
    }
}
