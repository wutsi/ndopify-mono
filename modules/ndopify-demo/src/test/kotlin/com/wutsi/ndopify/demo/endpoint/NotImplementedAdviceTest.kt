package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.DemoTest
import com.wutsi.ndopify.demo.world.Personas
import com.wutsi.ndopify.error.dto.ErrorResponse
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.http.HttpMethod
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@ExtendWith(OutputCaptureExtension::class)
class NotImplementedAdviceTest : DemoTest() {
    @Test
    fun `AC5 - answers 501 DEMO_NOT_IMPLEMENTED for a route the mock does not serve`(output: CapturedOutput) {
        val token = signIn(Personas.NEW_AGENT)

        val response = get("/v1/contracts/ctr-3002/signatures/abc?x=secret@demo.invalid", token, ErrorResponse::class.java)

        assertEquals(501, response.statusCode.value())
        assertEquals("DEMO_NOT_IMPLEMENTED", response.body!!.error.code)
        assertTrue(output.out.contains("not-implemented method=GET path=/v1/contracts/ctr-3002/signatures/abc"))
        assertFalse(output.out.contains("secret@demo.invalid"))
    }

    @Test
    fun `AC5 - answers 501 for a method the mock does not serve on a known path`() {
        val token = signIn(Personas.NEW_AGENT)

        val response = rest.exchange("/v1/agents/me", HttpMethod.PUT, bearer(token), ErrorResponse::class.java)

        assertEquals(501, response.statusCode.value())
        assertEquals("DEMO_NOT_IMPLEMENTED", response.body!!.error.code)
    }
}
