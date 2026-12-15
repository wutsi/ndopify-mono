package com.wutsi.ndopify.platform.mail.verification

/**
 * The e-mail verification port: the only provider-specific code is its adapter (see `EmailVerifierSES`). It throws
 * when the provider fails; fail-open and caching are the caller's. No caller today: kept for a future use (#717).
 */
fun interface EmailVerifier {
    fun verify(email: String): EmailVerification
}
