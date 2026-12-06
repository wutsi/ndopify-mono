package com.wutsi.ndopify.esignature.ui.signin

/** With [resend], the e-mail is the session's [PendingSignIn]'s, never the posted one. */
data class OtpForm(
    val email: String = "",
    val resend: Boolean = false,
)
