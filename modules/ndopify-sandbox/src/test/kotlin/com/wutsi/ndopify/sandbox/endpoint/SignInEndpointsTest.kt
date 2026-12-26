package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.security.SandboxTokenService
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxWorld
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.http.HttpHeaders
import java.time.Clock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@ExtendWith(OutputCaptureExtension::class)
class SignInEndpointsTest : SandboxTest() {
    @Autowired
    private lateinit var tokens: SandboxTokenService

    @Autowired
    private lateinit var clock: Clock

    @Test
    fun `AC2 - the sign-in link sets the Partner Central cookie and redirects to its home`(output: CapturedOutput) {
        val response = signInResponse(Personas.NEW_AGENT)

        assertEquals(302, response.statusCode())
        assertEquals("http://localhost:8081/", response.headers().firstValue(HttpHeaders.LOCATION).get())
        val cookie = response.headers().firstValue(HttpHeaders.SET_COOKIE).get()
        val attributes = cookie.split("; ")
        assertTrue(attributes.first().startsWith("__npc_access_token="))
        assertTrue("Path=/" in attributes)
        assertTrue("HttpOnly" in attributes)
        assertTrue("SameSite=Lax" in attributes)
        assertTrue("Max-Age=43200" in attributes)
        assertFalse(attributes.any { it.startsWith("Secure") })

        val token = attributes.first().substringAfter("=")
        assertEquals(Personas.NEW_AGENT_ID, tokens.verify(token)?.userId)
        assertFalse(output.out.contains(token))
    }

    @Test
    fun `AC2 - an unknown persona is a 404 naming the persona keys`() {
        val response = signInResponse("nobody")

        assertEquals(404, response.statusCode())
        assertTrue(response.headers().firstValue(HttpHeaders.CONTENT_TYPE).get().startsWith("text/plain"))
        assertTrue(response.body().contains("new-agent"))
        assertTrue(response.body().contains("rejected-agent"))
    }

    @Test
    fun `AC7 - a persona route without a valid sandbox token is refused`(output: CapturedOutput) {
        val foreign = SandboxTokenService(clock).issue(Personas(SandboxWorld(clock)).byKey(Personas.NEW_AGENT)!!)

        listOf(null, "garbage", foreign).forEach { token ->
            val response = get("/v1/agents/me", token, ErrorResponse::class.java)

            assertEquals(401, response.statusCode.value())
            assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body!!.error.code)
        }
        assertFalse(output.out.contains(foreign))
    }

    @Test
    fun `AC7 - a bearer header of another scheme is refused`() {
        val token = signIn(Personas.NEW_AGENT)
        val headers = HttpHeaders().apply { set(HttpHeaders.AUTHORIZATION, "Basic $token") }

        val response = rest.exchange(
            "/v1/agents/me",
            org.springframework.http.HttpMethod.GET,
            org.springframework.http.HttpEntity<Any>(headers),
            ErrorResponse::class.java,
        )

        assertEquals(401, response.statusCode.value())
    }

    @Test
    fun `AC1 - the contract party's link sets the e-signature cookie and lands on the contract to sign`(output: CapturedOutput) {
        val response = signInResponse(Personas.CONTRACT_PARTY)

        assertEquals(302, response.statusCode())
        assertEquals(
            "http://localhost:8083/sign/ctr-3005-mandator",
            response.headers().firstValue(HttpHeaders.LOCATION).get(),
        )
        val cookies = response.headers().allValues(HttpHeaders.SET_COOKIE)
        assertEquals(1, cookies.size)
        val attributes = cookies.single().split("; ")
        assertTrue(attributes.first().startsWith("__nes_access_token="))
        assertTrue("Path=/" in attributes)
        assertTrue("HttpOnly" in attributes)
        assertTrue("SameSite=Lax" in attributes)
        assertFalse(attributes.any { it.startsWith("Secure") })

        val token = attributes.first().substringAfter("=")
        assertEquals(ApplicationCode.E_SIGNATURE, tokens.verify(token)?.application)
        assertFalse(output.out.contains(token))

        val agent = signInResponse(Personas.BUSY_AGENT)
        assertEquals("http://localhost:8081/", agent.headers().firstValue(HttpHeaders.LOCATION).get())
        assertTrue(agent.headers().firstValue(HttpHeaders.SET_COOKIE).get().startsWith("__npc_access_token="))
    }

    @Test
    fun `AC4 - each persona's sign-in link opens its portal's landing page`() {
        val landings = mapOf(
            Personas.NEW_AGENT to "http://localhost:8081/",
            Personas.REJECTED_AGENT to "http://localhost:8081/",
            Personas.BUSY_AGENT to "http://localhost:8081/",
            Personas.CONTRACT_PARTY to "http://localhost:8083/sign/ctr-3005-mandator",
        )

        assertEquals(landings, landings.mapValues { signInResponse(it.key).headers().firstValue(HttpHeaders.LOCATION).get() })
    }

    @Test
    fun `AC2 - the old demo routes are no longer served`() {
        val path = "/demo/sign-in?persona=${Personas.NEW_AGENT}"

        assertEquals(401, get(path, null, ErrorResponse::class.java).statusCode.value())
        val response = get(path, signIn(Personas.NEW_AGENT), ErrorResponse::class.java)
        assertEquals(501, response.statusCode.value())
        assertEquals("SANDBOX_NOT_IMPLEMENTED", response.body!!.error.code)
    }
}
