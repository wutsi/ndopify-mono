package com.wutsi.ndopify.esignature.ui.signin

import com.auth0.jwt.interfaces.DecodedJWT
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.esignature.client.ndopify.NdAuthClient
import com.wutsi.ndopify.esignature.client.ndopify.NdOtpClient
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateOtpRequest
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.web.core.service.security.AccessTokenService
import com.wutsi.ndopify.web.core.service.security.JwtAuthentication
import jakarta.servlet.http.HttpServletRequest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpSession
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.core.context.SecurityContextImpl
import org.springframework.web.client.HttpClientErrorException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SignInStepsTest {
    private val now: Instant = Instant.parse("2026-12-10T08:14:00Z")
    private val otpClient = mock<NdOtpClient>()
    private val authClient = mock<NdAuthClient>()
    private val accessTokenService = mock<AccessTokenService>()
    private val steps = SignInSteps(otpClient, authClient, accessTokenService, Clock.fixed(now, ZoneOffset.UTC))
    private val session = MockHttpSession()
    private val linkKey = "offer:6f1c2a"
    private val unknown = "Aucune offre pour cette adresse. Utilisez celle qui a reçu ce lien."
    private val pending = PendingSignIn(linkKey, "sandrine@exemple.com", now.toEpochMilli() + 300_000)

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `a pending sign-in opens only its own link`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)

        assertEquals(pending, steps.pending(session, linkKey))
        assertNull(steps.pending(session, "offer:other"))
        assertNull(steps.pending(session, "cp-customer"))
    }

    @Test
    fun `the session attribute`() {
        assertEquals("nes.pending-sign-in", PendingSignIn.SESSION_ATTRIBUTE)
    }

    @Test
    fun `requests a code for the normalized e-mail`() {
        val result = steps.requestCode(session, linkKey, OtpForm(email = " Sandrine@Exemple.com "), unknown)

        val request = argumentCaptor<CreateOtpRequest>()
        verify(otpClient).create(request.capture())
        assertEquals(CreateOtpRequest(email = "sandrine@exemple.com", ttl = 300), request.firstValue)
        assertEquals(SignInSteps.CodeRequest.Sent(resent = false), result)
        assertEquals(pending, session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE))
    }

    @Test
    fun `a resend reuses this link's pending e-mail`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending.copy(expiresAt = 0))

        val result = steps.requestCode(session, linkKey, OtpForm(email = "other@exemple.com", resend = true), unknown)

        val request = argumentCaptor<CreateOtpRequest>()
        verify(otpClient).create(request.capture())
        assertEquals("sandrine@exemple.com", request.firstValue.email)
        assertEquals(SignInSteps.CodeRequest.Sent(resent = true), result)
    }

    @Test
    fun `a resend without this link's pending sends nothing`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending.copy(linkKey = "offer:other"))

        val result = steps.requestCode(session, linkKey, OtpForm(resend = true), unknown)

        assertEquals(SignInSteps.CodeRequest.NoPending, result)
        verify(otpClient, never()).create(any())
    }

    @Test
    fun `an unknown e-mail reads the page's sentence and clears the pending`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        doThrow(error(HttpStatus.NOT_FOUND, ErrorCode.USER_NOT_FOUND)).whenever(otpClient).create(any())

        val result = steps.requestCode(session, linkKey, OtpForm(email = "other@exemple.com"), unknown)

        assertEquals(SignInSteps.CodeRequest.Refused("other@exemple.com", unknown), result)
        assertNull(session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE))
    }

    @Test
    fun `a locked account says how long to wait`() {
        doThrow(error(HttpStatus.CONFLICT, ErrorCode.AUTH_ACCOUNT_LOCKED, mapOf("lockedUntil" to inMinutes(42))))
            .whenever(otpClient).create(any())

        val result = steps.requestCode(session, linkKey, OtpForm(email = "sandrine@exemple.com"), unknown)

        assertEquals(
            SignInSteps.CodeRequest.Refused("sandrine@exemple.com", "Trop de tentatives. Réessayez dans 42 minutes."),
            result,
        )
    }

    @Test
    fun `a throttled request says when to retry`() {
        doThrow(error(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.AUTH_RATE_LIMITED, mapOf("retryAt" to inMinutes(42))))
            .whenever(otpClient).create(any())

        val result = steps.requestCode(session, linkKey, OtpForm(email = "sandrine@exemple.com"), unknown)

        assertEquals(
            SignInSteps.CodeRequest.Refused(
                "sandrine@exemple.com",
                "Trop de demandes de code. Réessayez dans 42 minutes.",
            ),
            result,
        )
    }

    @Test
    fun `any other refusal`() {
        doThrow(HttpClientErrorException(HttpStatus.BAD_REQUEST)).whenever(otpClient).create(any())

        val result = steps.requestCode(session, linkKey, OtpForm(email = "sandrine"), unknown)

        assertEquals(SignInSteps.CodeRequest.Refused("sandrine", SignInSteps.OTP_FAILED), result)
    }

    @Test
    fun `verify signs in with the pending e-mail`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        doReturn(AuthenticateResponse("token-1")).whenever(authClient).authenticate(any())
        val request = mock<HttpServletRequest>()

        val result = steps.verify(request, session, linkKey, VerifyForm(code = "123 456"), unknown)

        val auth = argumentCaptor<AuthenticateRequest>()
        verify(authClient).authenticate(auth.capture())
        assertEquals("sandrine@exemple.com", auth.firstValue.email)
        assertEquals(ApplicationCode.E_SIGNATURE, auth.firstValue.applicationCode)
        assertEquals("123456", auth.firstValue.secret)
        assertEquals(SignInSteps.Verification.SignedIn, result)
        assertNull(session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE))
        verify(request).changeSessionId() // A new session id once signed in (session fixation)
        verify(accessTokenService).set("token-1")
    }

    @Test
    fun `verify without this link's pending`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending.copy(linkKey = "cp-customer"))

        val result = steps.verify(MockHttpServletRequest(), session, linkKey, VerifyForm("123456"), unknown)

        assertEquals(SignInSteps.Verification.NoPending, result)
        verify(authClient, never()).authenticate(any())
    }

    @Test
    fun `a wrong code says the attempts left and keeps the pending`() {
        assertVerifyError(
            ErrorCode.AUTH_INVALID_CREDENTIALS,
            "Code incorrect. Encore 2 tentatives avant le blocage de votre compte.",
            mapOf("remainingAttempts" to 2),
        )
        assertVerifyError(ErrorCode.AUTH_INVALID_CREDENTIALS, SignInSteps.CODE_WRONG)
        assertVerifyError(ErrorCode.AUTH_CREDENTIALS_EXPIRED, SignInSteps.CODE_EXPIRED)
        assertVerifyError(ErrorCode.AUTH_CREDENTIALS_ALREADY_USED, SignInSteps.CODE_ALREADY_USED)
        assertVerifyError(ErrorCode.AUTH_ACCESS_DENIED, unknown)
        assertVerifyError(
            ErrorCode.AUTH_ACCOUNT_LOCKED,
            "Trop de tentatives. Réessayez dans 42 minutes.",
            mapOf("lockedUntil" to inMinutes(42)),
        )
        assertVerifyError(null, SignInSteps.AUTH_FAILED)
    }

    @Test
    fun `signed in only with a token`() {
        assertFalse(steps.signedIn())

        SecurityContextHolder.setContext(SecurityContextImpl(JwtAuthentication(JwtPrincipal(mock<DecodedJWT>()))))

        assertTrue(steps.signedIn())
    }

    @Test
    fun `logout clears the cookie and the session`() {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)

        steps.logout(session)

        verify(accessTokenService).remove()
        assertTrue(session.isInvalid)
    }

    @Test
    fun `the signed-out notice's session attribute`() {
        assertEquals("nes.signed-out-notice", SignedOutNotice.SESSION_ATTRIBUTE)
    }

    @Test
    fun `completing an answer clears the session and leaves a short-lived notice`() {
        val request = MockHttpServletRequest()
        val old = request.getSession(true)!! as MockHttpSession

        steps.complete(request, old, linkKey, SignedOutNotice.REFUSED, owner = true)

        verify(accessTokenService).remove()
        assertTrue(old.isInvalid)
        val newSession = request.getSession(false)!!
        assertEquals(
            SignedOutNotice(linkKey, SignedOutNotice.REFUSED, owner = true, expiresAt = now.toEpochMilli() + 300_000),
            newSession.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE),
        )
    }

    @Test
    fun `the notice is consumed by its own link only`() {
        val notice = SignedOutNotice(linkKey, SignedOutNotice.SIGNED, false, now.toEpochMilli() + 300_000)
        session.setAttribute(SignedOutNotice.SESSION_ATTRIBUTE, notice)

        assertNull(steps.notice(session, "cp-other"))
        assertEquals(notice, session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
        assertEquals(notice, steps.notice(session, linkKey))
        assertNull(session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
        assertNull(steps.notice(session, linkKey))
    }

    @Test
    fun `an expired notice is none and is removed`() {
        session.setAttribute(
            SignedOutNotice.SESSION_ATTRIBUTE,
            SignedOutNotice(linkKey, SignedOutNotice.SIGNED, false, now.toEpochMilli() - 1),
        )

        assertNull(steps.notice(session, linkKey))
        assertNull(session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE))
    }

    private fun assertVerifyError(code: String?, message: String, data: Map<String, Any>? = null) {
        session.setAttribute(PendingSignIn.SESSION_ATTRIBUTE, pending)
        doThrow(error(HttpStatus.CONFLICT, code, data)).whenever(authClient).authenticate(any())

        val result = steps.verify(MockHttpServletRequest(), session, linkKey, VerifyForm("12 345"), unknown)

        assertEquals(SignInSteps.Verification.Refused(pending, "12345", message), result)
        assertEquals(pending, session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE))
        verify(accessTokenService, never()).set(any())
    }

    private fun inMinutes(minutes: Long): String = now.plus(minutes, ChronoUnit.MINUTES).toString()

    private fun error(status: HttpStatus, code: String?, data: Map<String, Any>? = null): HttpClientErrorException {
        val ex = HttpClientErrorException(status)
        if (code != null) {
            ex.setBodyConvertFunction { ErrorResponse(Error(code = code, data = data)) }
        }
        return ex
    }
}
