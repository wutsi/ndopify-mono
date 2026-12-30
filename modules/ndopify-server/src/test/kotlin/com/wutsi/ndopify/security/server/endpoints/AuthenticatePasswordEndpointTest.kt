package com.wutsi.ndopify.security.server.endpoints

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.platform.mail.verification.EmailAddress
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.server.dao.ConfirmedEmailRepository
import com.wutsi.ndopify.security.server.service.AccessTokenService
import com.wutsi.ndopify.security.server.service.AuthFactorService
import com.wutsi.ndopify.security.server.service.OtpGenerator
import com.wutsi.ndopify.security.server.service.PasswordEncryptor
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/security/AuthenticatePasswordEndpoint.sql"])
class AuthenticatePasswordEndpointTest : TenantAwareEndpointIntegrationTest() {
    @MockitoBean
    private lateinit var passwordEncryptor: PasswordEncryptor

    /** Not used: the same mocks as [AuthenticateOtpEndpointTest], to share its Spring context. */
    @MockitoBean
    private lateinit var otpGenerator: OtpGenerator

    @Autowired
    private lateinit var accessTokenService: AccessTokenService

    @Autowired
    private lateinit var authFactorService: AuthFactorService

    @Autowired
    private lateinit var confirmedEmailRepository: ConfirmedEmailRepository

    private var now = -1L

    @BeforeEach
    override fun setUp() {
        super.setUp()

        doReturn(true).whenever(passwordEncryptor).matches(any(), any(), anyOrNull())

        now = System.currentTimeMillis()
    }

    @Test
    fun login() {
        Thread.sleep(1000L)

        val request = AuthenticateRequest(
            email = "ray.sponsible@gmail.com",
            secret = "secret",
            applicationCode = ApplicationCode.PUBLIC_PORTAL,
            authType = AuthType.PASSWORD
        )
        val response = rest.postForEntity("/v1/auth", request, AuthenticateResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val principal = accessTokenService.decode(response.body!!.accessToken)
        assertEquals(1L, principal.getUserId())
        assertEquals("1", principal.getSubject())
        assertEquals(request.applicationCode, principal.getApplication())
        assertEquals(TENANT_ID, principal.getTenantId())
        assertEquals(listOf("ADMIN", "SUPPORT"), principal.getRoles().toList())

        val authFactor = authFactorService.findByIdOrNull(1L)
        assertTrue(authFactor!!.lastLoggedInAt!!.time >= now)

        // A password sign-in never confirms the address: only an OTP sign-in or a mandate confirmation does
        assertFalse(confirmedEmailRepository.existsById(EmailAddress.hash("ray.sponsible@gmail.com")))
    }

    @Test
    fun `password mismatch`() {
        doReturn(false).whenever(passwordEncryptor).matches(any(), any(), anyOrNull())

        val request = AuthenticateRequest(
            email = "ray.sponsible@gmail.com",
            secret = "secret",
            applicationCode = ApplicationCode.PUBLIC_PORTAL,
            authType = AuthType.PASSWORD
        )
        val response = rest.postForEntity("/v1/auth", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)

        assertEquals(ErrorCode.AUTH_INVALID_CREDENTIALS, response.body?.error?.code)
    }

    @Test
    fun `five wrong passwords lock the account`() {
        doReturn(false).whenever(passwordEncryptor).matches(any(), any(), anyOrNull())

        for (remaining in 4 downTo 1) {
            val response = login("ray.sponsible@gmail.com", "secret")

            assertEquals(HttpStatus.CONFLICT, response.statusCode)
            assertEquals(ErrorCode.AUTH_INVALID_CREDENTIALS, response.body?.error?.code)
            assertEquals(remaining, response.body?.error?.data?.get("remainingAttempts"))
        }

        val locked = login("ray.sponsible@gmail.com", "secret")

        assertEquals(HttpStatus.CONFLICT, locked.statusCode)
        assertEquals(ErrorCode.AUTH_ACCOUNT_LOCKED, locked.body?.error?.code)
        assertNotNull(locked.body?.error?.data?.get("lockedUntil"))

        // Counted on the PASSWORD row, not an OTP one
        val authFactor = authFactorService.findById(1L)
        assertEquals(5, authFactor.failedAttempts)
        assertTrue(authFactor.isLocked(java.time.Clock.systemUTC()))
        assertNull(authFactor.lastLoggedInAt)
    }

    @Test
    fun `the right password is refused while locked`() {
        val response = login("locked-password@gmail.com", "secret")

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.AUTH_ACCOUNT_LOCKED, response.body?.error?.code)
        assertEquals("2099-01-01T00:00:00Z", response.body?.error?.data?.get("lockedUntil"))

        // The token field is absent (the body is an ErrorResponse): nothing was issued, and the row is untouched
        val authFactor = authFactorService.findById(5L)
        assertEquals(5, authFactor.failedAttempts)
        assertNull(authFactor.lastLoggedInAt)
    }

    @Test
    fun `an expired lock starts the count over`() {
        doReturn(false).whenever(passwordEncryptor).matches(any(), any(), anyOrNull())

        val response = login("expired-lock-password@gmail.com", "secret")

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.AUTH_INVALID_CREDENTIALS, response.body?.error?.code)
        assertEquals(4, response.body?.error?.data?.get("remainingAttempts"))
    }

    @Test
    fun `the right password after an expired lock clears the row`() {
        val response = rest.postForEntity(
            "/v1/auth",
            request("expired-lock-password@gmail.com", "secret"),
            AuthenticateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)

        val authFactor = authFactorService.findById(6L)
        assertEquals(0, authFactor.failedAttempts)
        assertNull(authFactor.lockedUntil)
    }

    private fun login(email: String, secret: String) = rest.postForEntity(
        "/v1/auth",
        request(email, secret),
        ErrorResponse::class.java,
    )

    private fun request(email: String, secret: String) = AuthenticateRequest(
        email = email,
        secret = secret,
        applicationCode = ApplicationCode.PUBLIC_PORTAL,
        authType = AuthType.PASSWORD,
    )

    @Test
    fun `no password`() {
        val request = AuthenticateRequest(
            email = "no-password@gmail.com",
            secret = "secret",
            applicationCode = ApplicationCode.PUBLIC_PORTAL,
            authType = AuthType.PASSWORD
        )
        val response = rest.postForEntity("/v1/auth", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)

        assertEquals(ErrorCode.AUTH_INVALID_CREDENTIALS, response.body?.error?.code)
    }

    @Test
    fun `user not found`() {
        val request = AuthenticateRequest(
            email = "invalid-user@gmail.com",
            secret = "secret",
            applicationCode = ApplicationCode.PUBLIC_PORTAL,
            authType = AuthType.PASSWORD
        )
        val response = rest.postForEntity("/v1/auth", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)

        assertEquals(ErrorCode.AUTH_INVALID_CREDENTIALS, response.body?.error?.code)
    }

    @Test
    fun `expired password`() {
        val request = AuthenticateRequest(
            email = "expired-password@gmail.com",
            secret = "secret",
            applicationCode = ApplicationCode.PUBLIC_PORTAL,
            authType = AuthType.PASSWORD
        )
        val response = rest.postForEntity("/v1/auth", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)

        assertEquals(ErrorCode.AUTH_CREDENTIALS_EXPIRED, response.body?.error?.code)
    }

    @Test
    fun `no access to app`() {
        val request = AuthenticateRequest(
            email = "ray.sponsible@gmail.com",
            secret = "secret",
            applicationCode = ApplicationCode.ADMIN_CONSOLE,
            authType = AuthType.PASSWORD
        )
        val response = rest.postForEntity("/v1/auth", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)

        assertEquals(ErrorCode.AUTH_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `user of another tenant`() {
        val request = AuthenticateRequest(
            email = "other-tenant@gmail.com",
            secret = "secret",
            applicationCode = ApplicationCode.PUBLIC_PORTAL,
            authType = AuthType.PASSWORD
        )
        val response = rest.postForEntity("/v1/auth", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)

        // Indistinguishable from a wrong secret: a guesser learns nothing about which addresses are members
        assertEquals(ErrorCode.AUTH_INVALID_CREDENTIALS, response.body?.error?.code)
        assertNull(response.body?.error?.message)
        assertFalse(response.body.toString().contains("other-tenant"))
        assertNull(authFactorService.findByIdOrNull(4L)?.lastLoggedInAt)
    }

    @Test
    fun `member of two tenants gets the roles of the tenant it logs into`() {
        overrideTenantId = 2L

        val request = AuthenticateRequest(
            email = "ray.sponsible@gmail.com",
            secret = "secret",
            applicationCode = ApplicationCode.PUBLIC_PORTAL,
            authType = AuthType.PASSWORD
        )
        val response = rest.postForEntity("/v1/auth", request, AuthenticateResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val principal = accessTokenService.decode(response.body!!.accessToken)
        assertEquals(1L, principal.getUserId())
        assertEquals(2L, principal.getTenantId())
        assertEquals(listOf("SUPPORT"), principal.getRoles().toList())
    }

    @Test
    fun `no tenant`() {
        ignoreTenantIdHeader = true

        val request = AuthenticateRequest(
            email = "ray.sponsible@gmail.com",
            secret = "secret",
            applicationCode = ApplicationCode.PUBLIC_PORTAL,
            authType = AuthType.PASSWORD
        )
        val response = rest.postForEntity("/v1/auth", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.TENANT_MISSING_HEADER, response.body?.error?.code)
        assertNull(authFactorService.findByIdOrNull(1L)?.lastLoggedInAt)
    }

    @Test
    fun `invalid app`() {
        val request = AuthenticateRequest(
            email = "ray.sponsible@gmail.com",
            secret = "secret",
            applicationCode = "invalid-app",
            authType = AuthType.PASSWORD
        )
        val response = rest.postForEntity("/v1/auth", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)

        assertEquals(ErrorCode.AUTH_ACCESS_DENIED, response.body?.error?.code)
    }

    @Test
    fun `no secret`() {
        val request = AuthenticateRequest(
            email = "ray.sponsible@gmail.com",
            secret = null,
            applicationCode = ApplicationCode.PUBLIC_PORTAL,
            authType = AuthType.PASSWORD
        )
        val response = rest.postForEntity("/v1/auth", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)

        assertEquals(ErrorCode.AUTH_MISSING_SECRET, response.body?.error?.code)
    }
}
