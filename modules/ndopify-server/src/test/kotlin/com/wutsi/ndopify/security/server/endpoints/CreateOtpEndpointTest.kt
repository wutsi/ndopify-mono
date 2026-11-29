package com.wutsi.ndopify.security.server.endpoints

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.common.dto.HttpHeader
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.security.dto.CreateOtpRequest
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.security.server.dao.AuthFactorRepository
import com.wutsi.ndopify.security.server.dao.UserRepository
import com.wutsi.ndopify.security.server.service.AccessTokenService
import com.wutsi.ndopify.security.server.service.OtpGenerator
import com.wutsi.ndopify.security.server.service.PasswordEncryptor
import jakarta.mail.Message
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.resttestclient.TestRestTemplate
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/security/CreateOtpEndpoint.sql"])
class CreateOtpEndpointTest : TenantAwareEndpointIntegrationTest() {
    companion object {
        const val CODE = "123456"

        // T_AUTH_FACTOR.expires_at is a DATETIME (second precision): allow for rounding on either side.
        const val TOLERANCE_MS = 2000L
        const val MAIL_TIMEOUT_MS = 5000L
    }

    @MockitoBean
    private lateinit var otpGenerator: OtpGenerator

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var authFactorRepository: AuthFactorRepository

    @Autowired
    private lateinit var passwordEncryptor: PasswordEncryptor

    @Value("\${ndopify.security.jwt.secret}")
    private lateinit var jwtSecret: String

    @BeforeEach
    override fun setUp() {
        super.setUp()

        doReturn(CODE).whenever(otpGenerator).generate()
    }

    @Test
    fun `existing user without OTP`() {
        val before = System.currentTimeMillis()
        val response =
            rest.postForEntity("/v1/otp", CreateOtpRequest(email = "ray.sponsible@gmail.com"), Void::class.java)
        val after = System.currentTimeMillis()

        assertEquals(HttpStatus.OK, response.statusCode)

        val user = userRepository.findByEmailIgnoreCase("ray.sponsible@gmail.com").get()
        assertEquals(1L, user.id)

        val otp = authFactorRepository.findByUserAndAuthType(user, AuthType.OTP).get()
        assertNull(otp.salt)
        assertTrue(passwordEncryptor.matches(CODE, otp.data, otp.salt))
        assertNull(otp.lastLoggedInAt)
        assertExpiresIn(300L, before, after, otp.expiresAt?.time)
    }

    @Test
    fun `email is sent to the user`() {
        rest.postForEntity("/v1/otp", CreateOtpRequest(email = "ray.sponsible@gmail.com"), Void::class.java)

        val message = receivedMessage()
        assertEquals("ray.sponsible@gmail.com", recipient(message).address)
        assertEquals("Ray Sponsible", recipient(message).personal)
        assertEquals("Votre code de vérification Ndopify", message.subject)

        val body = message.content.toString()
        assertTrue(body.contains(CODE), "the code must be in the email")
        assertTrue(body.contains("Ray Sponsible"), "the email must greet the user by name")
        assertTrue(body.contains("Ndopify"))
        assertTrue(body.contains("https://com-wutsi-ndopify-test.s3.us-east-1.amazonaws.com/www/assets/images/logo.png"))
        assertTrue(body.contains("pendant 5 minutes"), "the validity must match the default ttl (5 minutes)")
    }

    @Test
    fun `email sent with the code that was stored`() {
        rest.postForEntity("/v1/otp", CreateOtpRequest(email = "ray.sponsible@gmail.com"), Void::class.java)

        val otp = authFactorRepository.findById(authFactorIdOf("ray.sponsible@gmail.com")).get()
        // (?<![#\w]) skips CSS colors such as #000000
        val code = Regex("""(?<![#\w])\d{6}\b""").find(receivedMessage().content.toString())?.value

        assertEquals(CODE, code)
        assertTrue(
            passwordEncryptor.matches(code!!, otp.data, otp.salt),
            "the emailed code must verify against the stored hash"
        )
    }

    @Test
    fun `unknown email fails`() {
        val response = rest.postForEntity("/v1/otp", CreateOtpRequest(email = "NEW.Agent@Gmail.com"), Void::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
    }

    @Test
    fun `email is case insensitive`() {
        val usersBefore = userRepository.count()

        val response =
            rest.postForEntity("/v1/otp", CreateOtpRequest(email = "Ray.Sponsible@GMAIL.com"), Void::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(usersBefore, userRepository.count()) // no duplicate user

        val user = userRepository.findById(1L).get()
        assertNotNull(authFactorRepository.findByUserAndAuthType(user, AuthType.OTP).orElse(null))
        receivedMessage()
    }

    @Test
    fun `custom ttl`() {
        val before = System.currentTimeMillis()
        val response = rest.postForEntity(
            "/v1/otp",
            CreateOtpRequest(email = "ray.sponsible@gmail.com", ttl = 600),
            Void::class.java
        )
        val after = System.currentTimeMillis()

        assertEquals(HttpStatus.OK, response.statusCode)

        val user = userRepository.findById(1L).get()
        val otp = authFactorRepository.findByUserAndAuthType(user, AuthType.OTP).get()
        assertExpiresIn(600L, before, after, otp.expiresAt?.time)

        assertTrue(receivedMessage().content.toString().contains("pendant 10 minutes"))
    }

    @Test
    fun `partial minute ttl is rounded down in the email`() {
        rest.postForEntity("/v1/otp", CreateOtpRequest(email = "ray.sponsible@gmail.com", ttl = 150), Void::class.java)

        // 2.5 minutes: the email must never promise more than the code really lasts
        assertTrue(receivedMessage().content.toString().contains("pendant 2 minutes"))
    }

    @Test
    fun `new request replaces the previous OTP`() {
        val before = System.currentTimeMillis()
        val response = rest.postForEntity("/v1/otp", CreateOtpRequest(email = "has-otp@gmail.com"), Void::class.java)
        val after = System.currentTimeMillis()

        assertEquals(HttpStatus.OK, response.statusCode)

        val user = userRepository.findById(2L).get()
        val otp = authFactorRepository.findByUserAndAuthType(user, AuthType.OTP).get()
        assertEquals(22L, otp.id) // updated in place, not duplicated
        assertNotEquals("old-otp-hash", otp.data)
        assertNull(otp.salt)
        assertTrue(passwordEncryptor.matches(CODE, otp.data, otp.salt))
        assertExpiresIn(300L, before, after, otp.expiresAt?.time) // was expired since 2020

        assertEquals("has-otp@gmail.com", recipient(receivedMessage()).address)
    }

    @Test
    fun `a locked account gets no code`() {
        val response = rest.postForEntity(
            "/v1/otp",
            CreateOtpRequest(email = "locked-otp@gmail.com", ttl = 300),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.AUTH_ACCOUNT_LOCKED, response.body?.error?.code)
        assertEquals("2099-01-01T00:00:00Z", response.body?.error?.data?.get("lockedUntil"))

        // No e-mail, and the stored code is left as it is (a replaced one would still be dead for an hour)
        assertEquals(0, smtp.receivedMessages.size)
        assertEquals("old-hash", authFactorRepository.findById(9L).get().data)
    }

    @Test
    fun `an expired lock gets a code`() {
        val response = rest.postForEntity(
            "/v1/otp",
            CreateOtpRequest(email = "expired-lock-otp@gmail.com", ttl = 300),
            Void::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertTrue(smtp.waitForIncomingEmail(MAIL_TIMEOUT_MS, 1), "no email received")
    }

    @Test
    fun `a new code keeps the count`() {
        val response = rest.postForEntity(
            "/v1/otp",
            CreateOtpRequest(email = "counted-otp@gmail.com", ttl = 300),
            Void::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)

        // A new code buys no attempt: otherwise every resend would give an attacker 5 fresh guesses
        val authFactor = authFactorRepository.findById(23L).get()
        assertEquals(2, authFactor.failedAttempts)
        assertNull(authFactor.lockedUntil)
        assertNotEquals("old-otp-hash", authFactor.data)
    }

    @Test
    fun `other auth factors are left untouched`() {
        rest.postForEntity("/v1/otp", CreateOtpRequest(email = "has-otp@gmail.com"), Void::class.java)

        val user = userRepository.findById(2L).get()
        val password = authFactorRepository.findByUserAndAuthType(user, AuthType.PASSWORD).get()
        assertEquals(21L, password.id)
        assertEquals("secret-password", password.data)
        assertNull(password.expiresAt)
    }

    @Test
    fun `email is branded by the tenant of the request`() {
        overrideTenantId = 2L

        val response =
            rest.postForEntity("/v1/otp", CreateOtpRequest(email = "other-tenant@gmail.com"), Void::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val message = receivedMessage()
        assertEquals("Votre code de vérification Autre Marque", message.subject)
        val body = message.content.toString()
        assertTrue(body.contains("Autre Marque"))
        assertTrue(body.contains("other-logo.png"))
    }

    @Test
    fun `member of two tenants gets the email of the tenant of the request`() {
        overrideTenantId = 2L

        rest.postForEntity("/v1/otp", CreateOtpRequest(email = "has-otp@gmail.com"), Void::class.java)

        assertEquals("Votre code de vérification Autre Marque", receivedMessage().subject)
    }

    @Test
    fun `user who is not a member of the tenant is not found`() {
        // header says tenant 1 (default), the user is only a member of tenant 2
        val response =
            rest.postForEntity("/v1/otp", CreateOtpRequest(email = "other-tenant@gmail.com"), ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.USER_NOT_FOUND, response.body?.error?.code)
        // The message never names the address
        assertNull(response.body?.error?.message)

        val user = userRepository.findById(3L).get()
        assertNull(authFactorRepository.findByUserAndAuthType(user, AuthType.OTP).orElse(null))
        assertEquals(0, smtp.receivedMessages.size)
    }

    @Test
    fun `no tenant`() {
        ignoreTenantIdHeader = true

        val response =
            rest.postForEntity("/v1/otp", CreateOtpRequest(email = "has-otp@gmail.com"), ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.TENANT_MISSING_HEADER, response.body?.error?.code)
        assertEquals(0, smtp.receivedMessages.size)

        // rolled back: the previous OTP is untouched
        assertEquals("old-otp-hash", authFactorRepository.findById(22L).get().data)
    }

    @Test
    fun `expired token is unauthorized, though the endpoint is public`() {
        val expired = JWT.create()
            .withIssuer(AccessTokenService.ISSUER)
            .withClaim(JwtPrincipal.CLAIM_USER_ID, 1L)
            .withClaim(JwtPrincipal.CLAIM_TENANT_ID, TENANT_ID)
            .withExpiresAt(Instant.now().minusSeconds(60))
            .sign(Algorithm.HMAC256(jwtSecret))

        assertUnauthorized(expired)
    }

    @Test
    fun `unsigned token is unauthorized, though the endpoint is public`() {
        val unsigned = JWT.create()
            .withIssuer(AccessTokenService.ISSUER)
            .withClaim(JwtPrincipal.CLAIM_USER_ID, 1L)
            .withClaim(JwtPrincipal.CLAIM_TENANT_ID, TENANT_ID)
            .withExpiresAt(Instant.now().plusSeconds(3600))
            .sign(Algorithm.none())

        assertUnauthorized(unsigned)
    }

    private fun assertUnauthorized(accessToken: String) {
        val headers = HttpHeaders().apply {
            setBearerAuth(accessToken)
            set(HttpHeader.TENANT_ID, TENANT_ID.toString())
        }

        // A template of its own: the shared one's interceptors (earlier test instances) may set another token
        val response = TestRestTemplate().postForEntity(
            "${rest.rootUri}/v1/otp",
            HttpEntity(CreateOtpRequest(email = "has-otp@gmail.com"), headers),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
        assertEquals(ErrorCode.AUTH_UNAUTHORIZED, response.body?.error?.code)
        assertEquals(0, smtp.receivedMessages.size)
        assertEquals("old-otp-hash", authFactorRepository.findById(22L).get().data)
    }

    @Test
    fun `unknown tenant`() {
        overrideTenantId = 999L

        val response =
            rest.postForEntity("/v1/otp", CreateOtpRequest(email = "has-otp@gmail.com"), ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.TENANT_ID_NOT_VALID, response.body?.error?.code)
        assertEquals(0, smtp.receivedMessages.size)
        assertEquals("old-otp-hash", authFactorRepository.findById(22L).get().data)
    }

    @Test
    fun `email delivery failure`() {
        smtp.stop()

        val response = rest.postForEntity(
            "/v1/otp",
            CreateOtpRequest(email = "has-otp@gmail.com"),
            Void::class.java
        )

        // The email is sent asynchronously, once the code is committed: the request no longer knows it failed,
        // and the user asks for a new code
        assertEquals(HttpStatus.OK, response.statusCode)
        assertNotEquals("old-otp-hash", authFactorRepository.findById(22L).get().data)
    }

    @Test
    fun `blank email`() {
        val response = rest.postForEntity("/v1/otp", CreateOtpRequest(email = ""), ErrorResponse::class.java)

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals(4, authFactorRepository.findAll().count { it.authType == AuthType.OTP }) // the fixture's OTPs only
        assertEquals(0, smtp.receivedMessages.size)
    }

    @Test
    fun `ttl below one minute`() {
        val response = rest.postForEntity(
            "/v1/otp",
            CreateOtpRequest(email = "ray.sponsible@gmail.com", ttl = 59),
            ErrorResponse::class.java
        )

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)

        val user = userRepository.findById(1L).get()
        assertNull(authFactorRepository.findByUserAndAuthType(user, AuthType.OTP).orElse(null))
        assertEquals(0, smtp.receivedMessages.size)
    }

    private fun receivedMessage(): MimeMessage {
        assertTrue(smtp.waitForIncomingEmail(MAIL_TIMEOUT_MS, 1), "no email received")
        assertEquals(1, smtp.receivedMessages.size)
        return smtp.receivedMessages[0]
    }

    private fun recipient(message: MimeMessage): InternetAddress =
        message.getRecipients(Message.RecipientType.TO).single() as InternetAddress

    private fun authFactorIdOf(email: String): Long {
        val user = userRepository.findByEmailIgnoreCase(email).get()
        return authFactorRepository.findByUserAndAuthType(user, AuthType.OTP).get().id!!
    }

    private fun assertExpiresIn(ttlSeconds: Long, before: Long, after: Long, expiresAt: Long?) {
        assertNotNull(expiresAt)
        assertTrue(
            expiresAt >= before + ttlSeconds * 1000 - TOLERANCE_MS &&
                expiresAt <= after + ttlSeconds * 1000 + TOLERANCE_MS,
            "expiresAt=$expiresAt is not ~${ttlSeconds}s after the request ($before..$after)"
        )
    }
}
