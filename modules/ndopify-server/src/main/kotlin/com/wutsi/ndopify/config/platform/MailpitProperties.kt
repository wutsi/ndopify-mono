package com.wutsi.ndopify.config.platform

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * `ndopify.mail.mailpit`: the TEST-only routing of QA-domain e-mail to Mailpit. Off by default (`enabled: false`), and
 * only the TEST profile reads the environment to enable it; every other recipient and every other environment stays on
 * SMTP. When enabled, a blank `qaDomain`, `url`, `user` or `password` fails the startup, naming the missing property,
 * so QA-domain e-mail can never silently fall back to SMTP.
 */
@ConfigurationProperties("ndopify.mail.mailpit")
data class MailpitProperties(
    val enabled: Boolean = false,
    val qaDomain: String = "",
    val url: String = "",
    val user: String = "",
    val password: String = "",
) {
    init {
        if (enabled) {
            require(qaDomain.isNotBlank()) {
                "ndopify.mail.mailpit.qa-domain must be set when ndopify.mail.mailpit.enabled is true"
            }
            require(url.isNotBlank()) {
                "ndopify.mail.mailpit.url must be set when ndopify.mail.mailpit.enabled is true"
            }
            require(user.isNotBlank()) {
                "ndopify.mail.mailpit.user must be set when ndopify.mail.mailpit.enabled is true"
            }
            require(password.isNotBlank()) {
                "ndopify.mail.mailpit.password must be set when ndopify.mail.mailpit.enabled is true"
            }
        }
    }
}
