package com.wutsi.ndopify.security.server.service

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * `ndopify.security.password`: how many wrong passwords lock an account, and for how long. Policy, not an invariant:
 * an environment may tune it without a rebuild, independently of the one-time codes' policy.
 */
@ConfigurationProperties("ndopify.security.password")
data class PasswordProperties(
    /** Wrong passwords after which the account is locked. */
    val maxFailedAttempts: Int = 5,
    /** How long the account stays locked. */
    val lockDuration: Duration = Duration.ofHours(1),
)
