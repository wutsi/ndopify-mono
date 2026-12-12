package com.wutsi.ndopify.security.server.endpoints

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateOtpRequest
import com.wutsi.ndopify.security.server.dao.AuthFactorRepository
import com.wutsi.ndopify.security.server.dao.UserRepository
import com.wutsi.ndopify.security.server.service.OtpGenerator
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * `POST /v1/otp`'s send limit: one code per window here (`max-per-hour=1`), and no minimum interval so that the
 * window's own count is what the test exercises.
 */
@TestPropertySource(
    properties = [
        "ndopify.security.otp.rate-limit.min-interval=0s",
        "ndopify.security.otp.rate-limit.max-per-hour=1",
    ],
)
@Sql(value = ["/db/test/clean.sql", "/db/test/security/CreateOtpEndpoint.sql"])
class CreateOtpRateLimitEndpointTest : TenantAwareEndpointIntegrationTest() {
    companion object {
        const val CODE = "123456"
        const val MAIL_TIMEOUT_MS = 5000L
    }

    @MockitoBean
    private lateinit var otpGenerator: OtpGenerator

    @Autowired
    private lateinit var authFactorRepository: AuthFactorRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @BeforeEach
    override fun setUp() {
        super.setUp()

        doReturn(CODE).whenever(otpGenerator).generate()
    }

    @Test
    fun `a second code in the window is refused without sending one`() {
        assertEquals(HttpStatus.OK, post("ray.sponsible@gmail.com").statusCode)
        assertTrue(smtp.waitForIncomingEmail(MAIL_TIMEOUT_MS, 1))
        val before = authFactorRepository.findById(authFactorIdOf("ray.sponsible@gmail.com")).get()

        val response = post("ray.sponsible@gmail.com")

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, response.statusCode)
        assertEquals(ErrorCode.AUTH_RATE_LIMITED, response.body?.error?.code)
        val retryAt = response.body?.error?.data?.get("retryAt")
        assertNotNull(retryAt)
        assertTrue(Instant.parse(retryAt as String).isAfter(Instant.now()))

        // Nothing written, nothing sent: the code received still works
        val after = authFactorRepository.findById(before.id!!).get()
        assertEquals(before.data, after.data)
        assertEquals(before.expiresAt, after.expiresAt)
        assertEquals(before.failedAttempts, after.failedAttempts)
        assertEquals(1, smtp.receivedMessages.size) // only the first code was e-mailed
    }

    @Test
    fun `an unknown email is not limited but is not found`() {
        val response = post("nobody@gmail.com")

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.USER_NOT_FOUND, response.body?.error?.code)
        assertNull(response.body?.error?.message)
        assertEquals(0, smtp.receivedMessages.size)
    }

    @Test
    fun `a locked account gets a code, then the send limit applies`() {
        assertEquals(HttpStatus.OK, post("locked-otp@gmail.com").statusCode)
        assertTrue(smtp.waitForIncomingEmail(MAIL_TIMEOUT_MS, 1))

        val second = post("locked-otp@gmail.com")

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, second.statusCode)
        assertEquals(ErrorCode.AUTH_RATE_LIMITED, second.body?.error?.code)
    }

    @Test
    fun `the right code still signs in after a refused send`() {
        assertEquals(HttpStatus.OK, post("ray.sponsible@gmail.com").statusCode)
        assertTrue(smtp.waitForIncomingEmail(MAIL_TIMEOUT_MS, 1))
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, post("ray.sponsible@gmail.com").statusCode)

        val response = rest.postForEntity(
            "/v1/auth",
            AuthenticateRequest(
                email = "ray.sponsible@gmail.com",
                secret = CODE,
                applicationCode = ApplicationCode.PARTNER_CENTRAL,
                authType = AuthType.OTP,
            ),
            AuthenticateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
    }

    private fun post(email: String) = rest.postForEntity(
        "/v1/otp",
        CreateOtpRequest(email = email),
        ErrorResponse::class.java,
    )

    private fun authFactorIdOf(email: String): Long {
        val user = userRepository.findByEmailIgnoreCase(email).get()
        return authFactorRepository.findByUserAndAuthType(user, AuthType.OTP).get().id!!
    }
}
