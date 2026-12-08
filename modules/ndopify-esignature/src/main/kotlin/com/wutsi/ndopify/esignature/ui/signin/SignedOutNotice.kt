package com.wutsi.ndopify.esignature.ui.signin

import java.io.Serializable
import java.time.Duration

/**
 * What a completed answer leaves in the fresh session after the signer is signed out, so the terminal page can
 * render its outcome ([outcome]) and side ([owner]) without any sign-in. Keyed by the link it completed ([linkKey]),
 * short-lived ([TTL]) and consumed by [SignInSteps.notice]; it carries no personal data.
 */
data class SignedOutNotice(
    val linkKey: String,
    val outcome: String,
    val owner: Boolean,
    val expiresAt: Long,
) : Serializable {
    companion object {
        const val SESSION_ATTRIBUTE = "nes.signed-out-notice"
        val TTL: Duration = Duration.ofMinutes(5)
        const val SIGNED = "signed"
        const val APPROVED = "approved"
        const val REFUSED = "refused"
    }
}
