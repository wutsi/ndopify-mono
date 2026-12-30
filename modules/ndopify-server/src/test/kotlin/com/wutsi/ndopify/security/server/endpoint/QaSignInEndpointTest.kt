package com.wutsi.ndopify.security.server.endpoint

import com.auth0.jwt.JWT
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.common.dto.HttpHeader
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.dto.QaSignInRequest
import com.wutsi.ndopify.security.server.service.AccessTokenService
import com.wutsi.ndopify.security.server.service.QaSignInLog
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/security/QaSignInEndpoint.sql"])
class QaSignInEndpointTest : TenantAwareEndpointIntegrationTest() {
    companion object {
        private const val SECRET = "qa-sign-in-secret-not-for-prod"
        private const val BUSY_USER_ID = 1001L
        private const val NEW_USER_ID = 1002L
        private const val REJECTED_USER_ID = 1003L
        private const val BUSY_PARTY_ID = 1101L
        private const val NEW_PARTY_ID = 1102L
        private const val REJECTED_PARTY_ID = 1103L
        private const val BUYER_USER_ID = 1004L
        private const val BUYER_PARTY_ID = 1104L
        private const val SECOND_USER_ID = 1005L
        private const val SECOND_PARTY_ID = 1105L
        private const val BUSY_MEMBERSHIP_ID = 1201L
    }

    @Autowired private lateinit var tokenService: AccessTokenService

    @Autowired private lateinit var jdbc: JdbcTemplate

    @MockitoBean private lateinit var log: QaSignInLog

    @Test
    fun `AC2 - each fixed QA persona signs in as its own partner-central Agent in the tenant`() {
        val personas = mapOf(
            "busy-agent" to (BUSY_USER_ID to BUSY_PARTY_ID),
            "new-agent" to (NEW_USER_ID to NEW_PARTY_ID),
            "rejected-agent" to (REJECTED_USER_ID to REJECTED_PARTY_ID),
            "second-agent" to (SECOND_USER_ID to SECOND_PARTY_ID),
        )

        personas.forEach { (persona, expected) ->
            val response = success(persona)

            assertEquals(HttpStatus.OK, response.statusCode)
            val token = response.body!!.accessToken
            assertFalse(token.contains(SECRET))
            val principal = tokenService.decode(token)
            assertEquals(expected.first, principal.getUserId())
            assertEquals(expected.second, principal.getPartyId())
            assertEquals(TENANT_ID, principal.getTenantId())
            assertEquals(ApplicationCode.PARTNER_CENTRAL, principal.getApplication())
            verify(log).success(persona, expected.first)
        }
    }

    @Test
    fun `AC1 - the second-agent QA persona signs in as its Partner Central Agent in the tenant`() {
        val response = success("second-agent")

        assertEquals(HttpStatus.OK, response.statusCode)
        val token = response.body!!.accessToken
        assertFalse(token.contains(SECRET))
        val principal = tokenService.decode(token)
        assertEquals(SECOND_USER_ID, principal.getUserId())
        assertEquals(SECOND_PARTY_ID, principal.getPartyId())
        assertEquals(TENANT_ID, principal.getTenantId())
        assertEquals(ApplicationCode.PARTNER_CENTRAL, principal.getApplication())
        assertFalse(principal.getRoles().contains(RoleCode.ADMIN))
        verify(log).success("second-agent", SECOND_USER_ID)
    }

    @Test
    fun `AC4 - the buyer QA persona signs in as its E-signature Customer in the tenant`() {
        val response = success("buyer")

        assertEquals(HttpStatus.OK, response.statusCode)
        val token = response.body!!.accessToken
        assertFalse(token.contains(SECRET))
        val principal = tokenService.decode(token)
        assertEquals(BUYER_USER_ID, principal.getUserId())
        assertEquals(BUYER_PARTY_ID, principal.getPartyId())
        assertEquals(TENANT_ID, principal.getTenantId())
        assertEquals(ApplicationCode.E_SIGNATURE, principal.getApplication())
        assertEquals(0, principal.getRoles().size)
        verify(log).success("buyer", BUYER_USER_ID)
    }

    @Test
    fun `AC2 - a missing or wrong secret is refused with 401 AUTH_UNAUTHORIZED and no token`() {
        listOf(null, "", "wrong-secret").forEach { secret ->
            val response = refusal("busy-agent", secret)

            assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
            assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
            assertFalse(response.body.toString().contains("accessToken"))
        }

        verify(log, times(3)).denied(QaSignInLog.REASON_INVALID_SECRET, "busy-agent")
    }

    @Test
    fun `AC2 - an unknown persona or an e-mail address is refused with 400 HTTP_INVALID_PARAMETER`() {
        listOf("guest", "busy-agent@qa.invalid", "").forEach { persona ->
            val response = refusal(persona)

            assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
            val text = response.body.toString()
            assertFalse(text.contains("accessToken"))
            if (persona.isNotEmpty()) {
                assertFalse(text.contains(persona), text)
            }
        }

        verify(log, times(3)).denied(QaSignInLog.REASON_UNKNOWN_PERSONA)
    }

    @Test
    fun `AC2 - a fixed persona whose account, membership or partner-central access is absent is refused with 409`() {
        // Partner Central access absent
        jdbc.update("DELETE FROM T_USER_APPLICATION WHERE membership_id = ?", BUSY_MEMBERSHIP_ID)
        assertAccessDenied()

        // Membership absent
        jdbc.update("UPDATE T_MEMBERSHIP SET deleted = true WHERE id = ?", BUSY_MEMBERSHIP_ID)
        assertAccessDenied()

        // Account absent
        jdbc.update("DELETE FROM T_MEMBERSHIP WHERE id = ?", BUSY_MEMBERSHIP_ID)
        jdbc.update("DELETE FROM T_USER WHERE id = ?", BUSY_USER_ID)
        assertAccessDenied()

        verify(log, times(2)).denied(QaSignInLog.REASON_ACCESS_DENIED, "busy-agent", BUSY_USER_ID)
        verify(log).denied(QaSignInLog.REASON_ACCESS_DENIED, "busy-agent")
    }

    @Test
    fun `AC2 - a persona of another tenant is refused with 409`() {
        overrideTenantId = 2

        val response = refusal("busy-agent")

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.AUTH_ACCESS_DENIED, response.body?.error?.code)
        verify(log).denied(QaSignInLog.REASON_ACCESS_DENIED, "busy-agent", BUSY_USER_ID)
    }

    @Test
    fun `AC3 - a QA persona token is partner-central only and opens no admin-console operation`() {
        val token = success("busy-agent").body!!.accessToken

        val principal = tokenService.decode(token)
        assertEquals(ApplicationCode.PARTNER_CENTRAL, principal.getApplication())
        assertFalse(principal.getRoles().contains(RoleCode.ADMIN))

        val headers = HttpHeaders().apply { set(HttpHeaders.AUTHORIZATION, "Bearer $token") }
        val response = rest.postForEntity(
            "/v1/api-keys",
            HttpEntity(CreateApiKeyRequest(label = "qa", scope = ApiKeyScope.READ_ONLY), headers),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.AUTH_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `AC4 - the token lives 3600 seconds and cannot be renewed`() {
        val token = success("busy-agent").body!!.accessToken

        val jwt = JWT.decode(token)
        assertEquals(3600L, Duration.between(jwt.issuedAtAsInstant, jwt.expiresAtAsInstant).seconds)
        assertTrue(jwt.getClaim(AccessTokenService.CLAIM_NON_RENEWABLE).asBoolean())

        val headers = HttpHeaders().apply { set(HttpHeaders.AUTHORIZATION, "Bearer $token") }
        val response = rest.exchange(
            "/v1/auth/refresh",
            HttpMethod.POST,
            HttpEntity<Void>(null, headers),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.AUTH_CREDENTIALS_EXPIRED, response.body?.error?.code)
    }

    @Test
    fun `AC1 - signing in sends no e-mail code`() {
        assertEquals(HttpStatus.OK, success("busy-agent").statusCode)

        assertTrue(smtp.receivedMessages.isEmpty())
        assertEquals(
            0,
            jdbc.queryForObject("SELECT COUNT(*) FROM T_AUTH_FACTOR", Int::class.java),
        )
    }

    @Test
    fun `AC6 - a sign-in and a refusal both log through QaSignInLog`() {
        val response = success("new-agent")
        assertEquals(HttpStatus.OK, response.statusCode)
        val userId = tokenService.decode(response.body!!.accessToken).getUserId()
        verify(log).success("new-agent", userId)

        val refused = refusal("nobody")
        assertEquals(HttpStatus.BAD_REQUEST, refused.statusCode)
        verify(log).denied(QaSignInLog.REASON_UNKNOWN_PERSONA)
    }

    private fun assertAccessDenied() {
        val response = refusal("busy-agent")

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.AUTH_ACCESS_DENIED, response.body?.error?.code)
        assertFalse(response.body.toString().contains("accessToken"))
    }

    private fun headers(secret: String?): HttpHeaders =
        HttpHeaders().apply {
            if (secret != null) {
                set(HttpHeader.QA_SECRET, secret)
            }
        }

    private fun success(persona: String, secret: String? = SECRET): ResponseEntity<AuthenticateResponse> =
        rest.postForEntity(
            "/v1/qa/sign-in",
            HttpEntity(QaSignInRequest(persona = persona), headers(secret)),
            AuthenticateResponse::class.java,
        )

    private fun refusal(persona: String, secret: String? = SECRET): ResponseEntity<ErrorResponse> =
        rest.postForEntity(
            "/v1/qa/sign-in",
            HttpEntity(QaSignInRequest(persona = persona), headers(secret)),
            ErrorResponse::class.java,
        )
}
