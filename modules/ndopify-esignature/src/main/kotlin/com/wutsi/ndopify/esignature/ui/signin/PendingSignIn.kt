package com.wutsi.ndopify.esignature.ui.signin

import java.io.Serializable

/**
 * A sign-in waiting for its one-time code, kept in the HTTP session between a page's `POST …/otp` and `POST …/verify`.
 * It only opens the code step of the link it was started from, [linkKey]: the contract page's `contractPartyId`, the
 * offer page's `offer:{linkId}` (see [SignInSteps]).
 */
data class PendingSignIn(
    val linkKey: String,
    val email: String,
    val expiresAt: Long,
) : Serializable {
    companion object {
        const val SESSION_ATTRIBUTE = "nes.pending-sign-in"
    }
}
