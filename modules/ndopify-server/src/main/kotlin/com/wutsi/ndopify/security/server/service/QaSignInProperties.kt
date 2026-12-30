package com.wutsi.ndopify.security.server.service

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * `ndopify.qa.sign-in`: the TEST-only QA persona sign-in. Off by default (`enabled: false`), and only the TEST profile
 * reads the environment to enable it. When enabled, a blank `secret` or `emailDomain` fails the startup, naming the
 * missing property, so the route can never open without both.
 */
@ConfigurationProperties("ndopify.qa.sign-in")
data class QaSignInProperties(
    val enabled: Boolean = false,
    val secret: String = "",
    val emailDomain: String = "",
) {
    init {
        if (enabled) {
            require(secret.isNotBlank()) {
                "ndopify.qa.sign-in.secret must be set when ndopify.qa.sign-in.enabled is true"
            }
            require(emailDomain.isNotBlank()) {
                "ndopify.qa.sign-in.email-domain must be set when ndopify.qa.sign-in.enabled is true"
            }
        }
    }
}
