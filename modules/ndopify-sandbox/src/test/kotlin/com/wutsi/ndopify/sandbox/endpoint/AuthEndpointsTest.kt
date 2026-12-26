package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.contract.dto.SearchContractResponse
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.security.SandboxTokenService
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxWorld
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateOtpRequest
import org.springframework.beans.factory.annotation.Autowired
import java.time.Clock
import kotlin.test.Test
import kotlin.test.assertEquals

class AuthEndpointsTest : SandboxTest() {
    @Autowired
    private lateinit var tokens: SandboxTokenService

    @Autowired
    private lateinit var clock: Clock

    @Test
    fun `AC7 - refresh returns a new token for the same persona`() {
        val token = signIn(Personas.REJECTED_AGENT)

        val response = post("/v1/auth/refresh", token, null, AuthenticateResponse::class.java)

        assertEquals(200, response.statusCode.value())
        assertEquals(Personas.REJECTED_AGENT_ID, tokens.verify(response.body!!.accessToken)?.userId)
    }

    @Test
    fun `AC7 - refresh refuses a token this run did not sign`() {
        val foreign = SandboxTokenService(clock).issue(Personas(SandboxWorld(clock)).byKey(Personas.NEW_AGENT)!!)

        listOf(foreign, null).forEach { token ->
            val response = post("/v1/auth/refresh", token, null, ErrorResponse::class.java)

            assertEquals(401, response.statusCode.value())
            assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body!!.error.code)
        }
    }

    @Test
    fun `the refresh keeps the persona's application`() {
        val token = signIn(Personas.CONTRACT_PARTY)

        val response = post("/v1/auth/refresh", token, null, AuthenticateResponse::class.java)

        assertEquals(200, response.statusCode.value())
        val principal = tokens.verify(response.body!!.accessToken)!!
        assertEquals(Personas.CONTRACT_PARTY_ID, principal.userId)
        assertEquals(ApplicationCode.E_SIGNATURE, principal.application)
    }

    private val marc = "marc.locataire@demo.invalid"

    private fun codeSignIn(
        email: String = marc,
        applicationCode: String = ApplicationCode.E_SIGNATURE,
        authType: AuthType = AuthType.OTP,
        secret: String? = "123456",
    ) = AuthenticateRequest(email = email, applicationCode = applicationCode, authType = authType, secret = secret)

    @Test
    fun `AC4 - the fixed code signs the contract party in to the e-signature portal`() {
        listOf(marc, " Marc.Locataire@DEMO.invalid ").forEach { email ->
            assertEquals(200, post("/v1/otp", null, CreateOtpRequest(email), String::class.java).statusCode.value(), email)

            val response = post("/v1/auth", null, codeSignIn(email), AuthenticateResponse::class.java)

            assertEquals(200, response.statusCode.value(), email)
            val token = response.body!!.accessToken
            val principal = tokens.verify(token)!!
            assertEquals(Personas.CONTRACT_PARTY_ID, principal.userId)
            assertEquals(ApplicationCode.E_SIGNATURE, principal.application)
            val found = get("/v1/contracts?contract-party-id=ctr-3010-mandator", token, SearchContractResponse::class.java)
            assertEquals(listOf("ctr-3010"), found.body!!.contracts.map { it.id })
        }
    }

    @Test
    fun `AC4 - another address, code or application is refused`() {
        fun assertRefused(path: String, request: Any, status: Int, code: String) {
            val response = post(path, null, request, ErrorResponse::class.java)
            assertEquals(status, response.statusCode.value(), "$path $request")
            assertEquals(code, response.body!!.error.code, "$path $request")
        }
        val agent = "brigitte.occupee@demo.invalid"

        listOf(agent, "inconnu@demo.invalid").forEach { email ->
            assertRefused("/v1/otp", CreateOtpRequest(email), 404, ErrorCode.USER_NOT_FOUND)
        }
        assertRefused("/v1/auth", codeSignIn(secret = "000000"), 409, ErrorCode.AUTH_INVALID_CREDENTIALS)
        assertRefused("/v1/auth", codeSignIn(email = agent), 409, ErrorCode.AUTH_INVALID_CREDENTIALS)
        assertRefused(
            "/v1/auth",
            codeSignIn(applicationCode = ApplicationCode.PARTNER_CENTRAL),
            409,
            ErrorCode.AUTH_ACCESS_DENIED,
        )
        assertRefused("/v1/auth", codeSignIn(authType = AuthType.PASSWORD), 400, ErrorCode.AUTH_TYPE_NOT_SUPPORTED)
        assertRefused("/v1/auth", codeSignIn(secret = null), 400, ErrorCode.AUTH_MISSING_SECRET)
    }
}
