package com.wutsi.ndopify.esignature.ui.signin

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.esignature.client.ndopify.NdAuthClient
import com.wutsi.ndopify.esignature.client.ndopify.NdOtpClient
import com.wutsi.ndopify.esignature.ui.layout.ServerErrors
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.dto.CreateOtpRequest
import com.wutsi.ndopify.web.core.service.security.AccessTokenService
import com.wutsi.ndopify.web.core.service.security.JwtAuthentication
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpSession
import org.slf4j.LoggerFactory
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Service
import org.springframework.web.client.HttpClientErrorException
import java.time.Clock
import java.time.Duration

/**
 * The e-mail → code steps a signer goes through before a link shows anything, shared by the contract page
 * (`/sign/{contractPartyId}`) and the buyer's offer page (`/offers/{linkId}`). Each page names its link by a `linkKey`:
 * the [PendingSignIn] recorded by [requestCode] only opens the code step of that link, and [verify] reads the e-mail
 * from it, never from the form, then authenticates with `ApplicationCode.E_SIGNATURE`. The pages render the steps; the
 * sentences here are the shared ones, except the "unknown address" one, which each page words (`emailUnknown`).
 *
 * Messages: a locked account's 409 `AUTH_ACCOUNT_LOCKED` is the wait ([OtpLockMessage.locked]), a refused code request's
 * 429 `AUTH_RATE_LIMITED` the retry time ([OtpLockMessage.throttled]), a wrong code the attempts left
 * ([OtpLockMessage.invalid]); a 404 `USER_NOT_FOUND` (code) or 409 `AUTH_ACCESS_DENIED` (auth) is `emailUnknown`.
 * Warn logs carry the status and error code only.
 */
@Service
class SignInSteps(
    private val otpClient: NdOtpClient,
    private val authClient: NdAuthClient,
    private val accessTokenService: AccessTokenService,
    private val clock: Clock,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(SignInSteps::class.java)

        val OTP_TTL: Duration = Duration.ofMinutes(5)

        const val OTP_FAILED = "Le code n'a pas pu être envoyé. Vérifiez votre connexion, puis réessayez."
        const val CODE_EXPIRED = "Ce code a expiré. Demandez-en un nouveau ci-dessous."
        const val CODE_ALREADY_USED = "Ce code a déjà été utilisé. Demandez-en un nouveau ci-dessous."
        const val CODE_WRONG = "Code incorrect. Vérifiez les 6 chiffres reçus par e-mail."
        const val AUTH_FAILED = "Connexion impossible pour le moment. Réessayez dans quelques instants."
    }

    /** What became of a code request. */
    sealed interface CodeRequest {
        /** A code was sent, and the pending sign-in recorded: the page opens its code step. */
        data class Sent(val resent: Boolean) : CodeRequest

        /** Refused: the page shows its intro again with [email] and [error]. No pending sign-in is left. */
        data class Refused(val email: String, val error: String) : CodeRequest

        /** A resend without this link's pending sign-in: nothing sent, back to the intro. */
        data object NoPending : CodeRequest
    }

    /** What became of a code. */
    sealed interface Verification {
        /** The token is in the cookie, in a new session id. */
        data object SignedIn : Verification

        /** Refused: the page shows the code step again, for [pending], with the digits typed and [error]. */
        data class Refused(val pending: PendingSignIn, val code: String, val error: String) : Verification

        /** No pending sign-in for this link: nothing checked, back to the intro. */
        data object NoPending : Verification
    }

    fun signedIn(): Boolean = SecurityContextHolder.getContext().authentication is JwtAuthentication

    /** The pending sign-in of this link only: one started from another link opens nothing here. */
    fun pending(session: HttpSession, linkKey: String): PendingSignIn? =
        (session.getAttribute(PendingSignIn.SESSION_ATTRIBUTE) as PendingSignIn?)
            ?.takeIf { pending -> pending.linkKey == linkKey }

    /** Has ndopify-server e-mail a code (trimmed, lowercased address; a resend reuses the pending one). */
    fun requestCode(session: HttpSession, linkKey: String, form: OtpForm, emailUnknown: String): CodeRequest {
        // A resend reuses the pending sign-in's address: the code step doesn't carry the e-mail in the page
        val email = if (form.resend) {
            pending(session, linkKey)?.email ?: return CodeRequest.NoPending
        } else {
            form.email.trim().lowercase()
        }
        try {
            otpClient.create(CreateOtpRequest(email = email, ttl = OTP_TTL.seconds.toInt()))
        } catch (ex: HttpClientErrorException) {
            ServerErrors.warn(LOGGER, ex)

            // A rejected request replaces any earlier one: don't leave a code step open for another address
            session.removeAttribute(PendingSignIn.SESSION_ATTRIBUTE)
            val error = ServerErrors.of(ex)
            val message = when (error?.code) {
                ErrorCode.AUTH_ACCOUNT_LOCKED -> OtpLockMessage.locked(error.data, clock.millis())
                // 429 AUTH_RATE_LIMITED: too many code requests, retryAt says when the next one is allowed
                ErrorCode.AUTH_RATE_LIMITED -> OtpLockMessage.throttled(error.data, clock.millis())
                ErrorCode.USER_NOT_FOUND -> emailUnknown
                else -> OTP_FAILED
            }
            return CodeRequest.Refused(email, message)
        }

        session.setAttribute(
            PendingSignIn.SESSION_ATTRIBUTE,
            PendingSignIn(linkKey = linkKey, email = email, expiresAt = clock.millis() + OTP_TTL.toMillis()),
        )
        return CodeRequest.Sent(form.resend)
    }

    /** Exchanges the code for an `e-signature` access token, kept in the cookie. */
    fun verify(
        request: HttpServletRequest,
        session: HttpSession,
        linkKey: String,
        form: VerifyForm,
        emailUnknown: String,
    ): Verification {
        // The e-mail comes from the session, never the form: it can't be swapped at verify time
        val pending = pending(session, linkKey) ?: return Verification.NoPending
        val code = form.code.filter { it.isDigit() }

        val accessToken = try {
            authClient.authenticate(
                AuthenticateRequest(
                    email = pending.email,
                    applicationCode = ApplicationCode.E_SIGNATURE,
                    authType = AuthType.OTP,
                    secret = code,
                ),
            ).accessToken
        } catch (ex: HttpClientErrorException) {
            ServerErrors.warn(LOGGER, ex)
            return Verification.Refused(pending, code, codeMessage(ex, emailUnknown))
        }

        session.removeAttribute(PendingSignIn.SESSION_ATTRIBUTE)
        // A new session id once signed in, so that an id planted before (session fixation) is worth nothing
        request.changeSessionId()
        accessTokenService.set(accessToken)
        return Verification.SignedIn
    }

    /** "Utiliser une autre adresse" / "Se déconnecter": clears the cookie and the session. */
    fun logout(session: HttpSession) {
        accessTokenService.remove()
        session.invalidate()
    }

    /**
     * Ends the completed answer's session (cookie, invalidation) and records its [SignedOutNotice] in the new one,
     * for the terminal page to render once. A settled or refused answer never calls it: only a completed one does.
     */
    fun complete(
        request: HttpServletRequest,
        session: HttpSession,
        linkKey: String,
        outcome: String,
        owner: Boolean = false,
    ) {
        logout(session)
        request.getSession(true).setAttribute(
            SignedOutNotice.SESSION_ATTRIBUTE,
            SignedOutNotice(linkKey, outcome, owner, clock.millis() + SignedOutNotice.TTL.toMillis()),
        )
    }

    /**
     * Returns this link's notice, removing it: the terminal page renders it once. Null when absent, another
     * link's (which is left in place), or expired (which is removed).
     */
    fun notice(session: HttpSession, linkKey: String): SignedOutNotice? {
        val notice = session.getAttribute(SignedOutNotice.SESSION_ATTRIBUTE) as? SignedOutNotice ?: return null
        if (notice.linkKey != linkKey) return null
        session.removeAttribute(SignedOutNotice.SESSION_ATTRIBUTE)
        return notice.takeIf { it.expiresAt > clock.millis() }
    }

    private fun codeMessage(ex: HttpClientErrorException, emailUnknown: String): String {
        val error = ServerErrors.of(ex)
        return when (error?.code) {
            ErrorCode.AUTH_CREDENTIALS_EXPIRED -> CODE_EXPIRED
            ErrorCode.AUTH_CREDENTIALS_ALREADY_USED -> CODE_ALREADY_USED
            ErrorCode.AUTH_INVALID_CREDENTIALS -> OtpLockMessage.invalid(error.data, CODE_WRONG)
            ErrorCode.AUTH_ACCOUNT_LOCKED -> OtpLockMessage.locked(error.data, clock.millis())
            // A member of the tenant without e-signature access: not one of the signers
            ErrorCode.AUTH_ACCESS_DENIED -> emailUnknown
            else -> AUTH_FAILED
        }
    }
}
