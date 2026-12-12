package com.wutsi.ndopify.refdata.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.refdata.server.dao.TenantRepository
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * A tenant's reference data. Tenants are global, write-less rows, so a row read once is served from memory until
 * [TenantCacheProperties.ttl] expires: the request filter, the mailets, the services and the jobs all resolve a tenant
 * through here, and a page that makes many calls reads `T_TENANT` at most once per TTL. A missing id is not cached, so
 * a tenant provisioned after a miss resolves on its next read; [search] always reads, as it lists rather than resolves.
 */
@Service
@EnableConfigurationProperties(TenantCacheProperties::class)
class TenantService(
    private val dao: TenantRepository,
    private val clock: Clock,
    private val properties: TenantCacheProperties,
) {
    /** A tenant row and the instant its entry stops being served; the detached row is shared read-only across threads. */
    private data class CachedTenant(val tenant: TenantEntity, val expiresAt: Instant)

    private val tenants = ConcurrentHashMap<Long, CachedTenant>()

    fun findById(id: Long): TenantEntity {
        return findByIdOrNull(id)
            ?: throw NotFoundException(Error(ErrorCode.TENANT_NOT_FOUND))
    }

    fun findByIdOrNull(id: Long): TenantEntity? {
        // A non-positive TTL disables the cache outright (the qa profile): read the row every time, as before.
        if (properties.ttl <= Duration.ZERO) {
            return dao.findById(id).orElse(null)
        }

        val now = clock.instant()
        tenants[id]?.let { cached ->
            if (now.isBefore(cached.expiresAt)) {
                return cached.tenant
            }
            tenants.remove(id, cached)
        }

        val tenant = dao.findById(id).orElse(null) ?: return null
        tenants[id] = CachedTenant(tenant, now.plus(properties.ttl))
        return tenant
    }

    fun search(status: Boolean?): List<TenantEntity> {
        return if (status == null) {
            dao.findAll().toList()
        } else {
            dao.findByActive(status)
        }
    }
}
