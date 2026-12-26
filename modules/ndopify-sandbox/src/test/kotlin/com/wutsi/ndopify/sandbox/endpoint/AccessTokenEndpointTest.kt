package com.wutsi.ndopify.sandbox.endpoint

import com.auth0.jwt.JWT
import com.wutsi.ndopify.contract.dto.GetContractResponse
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.security.SandboxTokenService
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import com.wutsi.ndopify.security.dto.GetUserResponse
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.http.HttpHeaders
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@ExtendWith(OutputCaptureExtension::class)
class AccessTokenEndpointTest : SandboxTest() {
    @Autowired
    private lateinit var tokens: SandboxTokenService

    @Autowired
    private lateinit var personas: Personas

    private val http: HttpClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build()

    /** `GET /sandbox/access-token?persona=<persona>` with no `Authorization` header. */
    private fun accessTokenResponse(persona: String): HttpResponse<String> =
        http.send(
            HttpRequest.newBuilder(URI("http://127.0.0.1:$port/sandbox/access-token?persona=$persona")).GET().build(),
            HttpResponse.BodyHandlers.ofString(),
        )

    @Test
    fun `AC1 - a known persona's access token is the bare token, plain text and not cached`() {
        val response = accessTokenResponse(Personas.BUSY_AGENT)

        assertEquals(200, response.statusCode())
        assertTrue(response.headers().firstValue(HttpHeaders.CONTENT_TYPE).get().startsWith("text/plain"))
        assertEquals("no-store", response.headers().firstValue(HttpHeaders.CACHE_CONTROL).get())

        val token = response.body()
        assertTrue(token.isNotEmpty())
        assertFalse(token.any { it.isWhitespace() })
        val principal = assertNotNull(tokens.verify(token))
        assertEquals(Personas.BUSY_AGENT_ID, principal.userId)
        assertEquals(ApplicationCode.PARTNER_CENTRAL, principal.application)
        val jwt = JWT.decode(token)
        assertEquals(SandboxTokenService.TTL.seconds, jwt.expiresAtAsInstant.epochSecond - jwt.issuedAtAsInstant.epochSecond)

        // The public pattern is the route alone: a bearer-only route still refuses a call without a token
        assertEquals(401, get("/v1/mandates", null, String::class.java).statusCode.value())
        assertEquals(401, get("/sandbox/access-token/more?persona=busy-agent", null, String::class.java).statusCode.value())
    }

    @Test
    fun `AC1 - the contract party's access token is for the e-signature portal`() {
        val token = accessTokenResponse(Personas.CONTRACT_PARTY).body()

        val principal = assertNotNull(tokens.verify(token))
        assertEquals(Personas.CONTRACT_PARTY_ID, principal.userId)
        assertEquals(ApplicationCode.E_SIGNATURE, principal.application)
    }

    @Test
    fun `AC2 - the busy agent's access token reads his user and mandates`() {
        val token = accessTokenResponse(Personas.BUSY_AGENT).body()

        val user = get("/v1/users/1003", token, GetUserResponse::class.java)
        assertEquals(200, user.statusCode.value())
        assertEquals(1003L, user.body!!.user.id)

        val mandates = get("/v1/mandates?limit=100", token, SearchMandateResponse::class.java)
        assertEquals(200, mandates.statusCode.value())
        val signedIn = get("/v1/mandates?limit=100", signIn(Personas.BUSY_AGENT), SearchMandateResponse::class.java)
        assertTrue(mandates.body!!.mandates.isNotEmpty())
        assertEquals(signedIn.body!!.mandates.map { it.id }, mandates.body!!.mandates.map { it.id })

        val other = get("/v1/users/1001", token, ErrorResponse::class.java)
        assertEquals(404, other.statusCode.value())
        assertEquals(ErrorCode.USER_NOT_FOUND, other.body!!.error.code)
    }

    @Test
    fun `AC2 - the contract party's access token reads its contract to sign`() {
        val token = accessTokenResponse(Personas.CONTRACT_PARTY).body()
        val path = "/v1/contracts/${SandboxMandates.PURCHASE_CONTRACT}"

        val response = get(path, token, GetContractResponse::class.java)
        val signedIn = get(path, signIn(Personas.CONTRACT_PARTY), GetContractResponse::class.java)

        assertEquals(200, response.statusCode.value())
        assertEquals(SandboxMandates.PURCHASE_CONTRACT, response.body!!.contract.id)
        assertEquals(signedIn.body!!.contract, response.body!!.contract)
    }

    @Test
    fun `AC3 - an unknown persona is a 404 naming every persona key, with no token`() {
        val response = accessTokenResponse("nobody")

        assertEquals(404, response.statusCode())
        assertTrue(response.headers().firstValue(HttpHeaders.CONTENT_TYPE).get().startsWith("text/plain"))
        assertEquals(signInResponse("nobody").body(), response.body())
        personas.all().forEach { assertTrue(response.body().contains(it.key), it.key) }
        assertFalse(response.headers().firstValue(HttpHeaders.SET_COOKIE).isPresent)
    }

    @Test
    fun `AC4 - the access token is never logged and the sign-in link still works`(output: CapturedOutput) {
        val token = accessTokenResponse(Personas.BUSY_AGENT).body()
        get("/v1/users/1003", token, String::class.java)

        assertFalse(output.out.contains(token))
        assertFalse(output.err.contains(token))

        val signIn = signInResponse(Personas.NEW_AGENT)
        assertEquals(302, signIn.statusCode())
        assertEquals("http://localhost:8081/", signIn.headers().firstValue(HttpHeaders.LOCATION).get())
        assertTrue(signIn.headers().firstValue(HttpHeaders.SET_COOKIE).get().startsWith("__npc_access_token="))
    }
}
