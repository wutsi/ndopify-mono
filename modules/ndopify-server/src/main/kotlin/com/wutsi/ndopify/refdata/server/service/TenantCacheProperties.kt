package com.wutsi.ndopify.refdata.server.service

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * `ndopify.tenant.cache`: how long a tenant row read once is served from memory. Tenant records are reference data with
 * no write endpoint, so this is a safety valve, not an invalidation guarantee: [ttl] is the most a changed row can stay
 * stale. `0s` disables the cache — the `qa` profile uses it so no row outlives a test fixture.
 */
@ConfigurationProperties("ndopify.tenant.cache")
data class TenantCacheProperties(
    val ttl: Duration = Duration.ofDays(1),
)
