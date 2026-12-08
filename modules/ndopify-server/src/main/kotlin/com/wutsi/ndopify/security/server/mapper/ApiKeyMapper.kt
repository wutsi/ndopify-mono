package com.wutsi.ndopify.security.server.mapper

import com.wutsi.ndopify.security.dto.ApiKey
import com.wutsi.ndopify.security.dto.ApiKeyState
import com.wutsi.ndopify.security.server.domain.ApiKeyEntity
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * Maps a key row to the API's [ApiKey]. The state is computed from the clock, never stored: a revoked key reads
 * `REVOKED` even after its expiry, and a key exactly at its expiry instant reads `EXPIRED` — the same comparison the
 * exchange uses.
 */
@Service
class ApiKeyMapper(private val clock: Clock) {
    fun toApiKey(entity: ApiKeyEntity, tenantName: String): ApiKey {
        val now = Date(clock.millis())
        val state = when {
            entity.revokedAt != null -> ApiKeyState.REVOKED
            !entity.expiresAt.after(now) -> ApiKeyState.EXPIRED
            else -> ApiKeyState.ACTIVE
        }
        return ApiKey(
            id = entity.id ?: -1,
            label = entity.label,
            tenantId = entity.tenantId ?: -1,
            tenantName = tenantName,
            scope = entity.scope,
            state = state,
            expiresAt = entity.expiresAt,
            createdAt = entity.createdAt,
            revokedAt = entity.revokedAt,
        )
    }
}
