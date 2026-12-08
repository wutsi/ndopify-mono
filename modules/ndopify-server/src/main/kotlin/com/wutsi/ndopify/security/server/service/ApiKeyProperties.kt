package com.wutsi.ndopify.security.server.service

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * `ndopify.api-key`: how long a minted key lives. There is no per-key duration in v1, and no access-log setting:
 * the application keeps no history of its own (every action is a KV line for the log drain).
 */
@ConfigurationProperties("ndopify.api-key")
data class ApiKeyProperties(
    val ttl: Duration = Duration.ofDays(90),
)
