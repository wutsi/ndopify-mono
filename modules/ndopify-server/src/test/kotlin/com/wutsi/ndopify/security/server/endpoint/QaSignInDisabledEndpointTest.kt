package com.wutsi.ndopify.security.server.endpoint

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.common.dto.HttpHeader
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.security.dto.QaSignInRequest
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@Sql(value = ["/db/test/clean.sql", "/db/test/security/QaSignInEndpoint.sql"])
@TestPropertySource(properties = ["ndopify.qa.sign-in.enabled=false"])
class QaSignInDisabledEndpointTest : TenantAwareEndpointIntegrationTest() {
    @Test
    fun `AC5 - the sign-in route is absent when the feature is disabled`() {
        val headers = HttpHeaders().apply { set(HttpHeader.QA_SECRET, "any-secret") }

        val response = rest.postForEntity(
            "/v1/qa/sign-in",
            HttpEntity(QaSignInRequest(persona = "busy-agent"), headers),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.HTTP_NOT_FOUND, response.body?.error?.code)
        assertFalse(response.body.toString().contains("accessToken"))
    }
}
