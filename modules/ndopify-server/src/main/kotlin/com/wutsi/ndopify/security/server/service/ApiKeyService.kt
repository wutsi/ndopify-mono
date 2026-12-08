package com.wutsi.ndopify.security.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.security.dto.ApiKey
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.security.dto.SearchApiKeyResponse
import com.wutsi.ndopify.security.server.dao.ApiKeyRepository
import com.wutsi.ndopify.security.server.domain.ApiKeyEntity
import com.wutsi.ndopify.security.server.mapper.ApiKeyMapper
import jakarta.transaction.Transactional
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * Mints, lists and revokes an admin's own read-only keys. Only an `admin-console` admin may call any of them, and only
 * on its own keys: another admin's or another tenant's key is a 404 [ErrorCode.API_KEY_NOT_FOUND], never a 403 that
 * confirms it. The scope is checked before anything is written, in every environment: production can never mint a
 * writable key.
 *
 * Every call leaves one [ApiKeyLog] line before it returns or throws; the plaintext exists only in the
 * [CreateApiKeyResponse] that [mint] returns, and only its hash is stored.
 */
@Service
@EnableConfigurationProperties(ApiKeyProperties::class)
class ApiKeyService(
    private val dao: ApiKeyRepository,
    private val mapper: ApiKeyMapper,
    private val log: ApiKeyLog,
    private val userService: UserService,
    private val tenantService: TenantService,
    private val properties: ApiKeyProperties,
    private val callerService: CallerService,
    private val clock: Clock,
) {
    /** The one place a key's plaintext is returned; the row holds only its SHA-256 hash. */
    @Transactional
    fun mint(principal: JwtPrincipal, request: CreateApiKeyRequest): CreateApiKeyResponse {
        ensureAdmin(principal, ApiKeyLog.MINT)
        if (request.scope != ApiKeyScope.READ_ONLY) {
            log.denied(ApiKeyLog.MINT, ApiKeyLog.REASON_SCOPE_INVALID, userId = principal.getUserId())
            throw BadRequestException(Error(code = ErrorCode.API_KEY_SCOPE_INVALID))
        }

        val now = clock.instant()
        val secret = ApiKeySecret.generate()
        val entity = dao.save(
            ApiKeyEntity(
                user = userService.findById(principal.getUserId()),
                label = request.label.trim(),
                secretHash = ApiKeySecret.hash(secret),
                scope = request.scope,
                expiresAt = Date.from(now.plus(properties.ttl)),
                createdAt = Date.from(now),
            )
        )
        log.success(ApiKeyLog.MINT, apiKeyId = entity.id, userId = principal.getUserId())

        val tenantId = entity.tenantId ?: TenantContext.get() ?: -1L
        return CreateApiKeyResponse(
            key = mapper.toApiKey(entity, tenantName()),
            apiKey = ApiKeySecret.format(tenantId, secret),
        )
    }

    /** The caller's own keys, newest first; never a secret. */
    fun list(principal: JwtPrincipal): SearchApiKeyResponse {
        ensureAdmin(principal, ApiKeyLog.LIST)
        val keys = dao.findByUserOrderByCreatedAtDesc(userService.findById(principal.getUserId()))
            .map { mapper.toApiKey(it, tenantName()) }
        log.success(ApiKeyLog.LIST, userId = principal.getUserId())
        return SearchApiKeyResponse(apiKeys = keys)
    }

    /** Revokes the caller's own key; repeating it returns the same state. 404 [ErrorCode.API_KEY_NOT_FOUND] otherwise. */
    @Transactional
    fun revoke(principal: JwtPrincipal, id: Long): ApiKey {
        ensureAdmin(principal, ApiKeyLog.REVOKE)
        val entity = dao.findById(id).orElse(null)?.takeIf { it.user.id == principal.getUserId() }
        if (entity == null) {
            log.denied(ApiKeyLog.REVOKE, ApiKeyLog.REASON_NOT_FOUND, apiKeyId = id, userId = principal.getUserId())
            throw NotFoundException(Error(code = ErrorCode.API_KEY_NOT_FOUND))
        }

        val revoked = if (entity.revokedAt != null) {
            entity
        } else {
            dao.save(entity.copy(revokedAt = Date.from(clock.instant())))
        }
        log.success(ApiKeyLog.REVOKE, apiKeyId = id, userId = principal.getUserId())
        return mapper.toApiKey(revoked, tenantName())
    }

    private fun ensureAdmin(principal: JwtPrincipal, action: String) {
        if (callerService.isAdmin(principal)) {
            return
        }
        log.denied(action, ApiKeyLog.REASON_NOT_ADMIN, userId = principal.getUserId())
        throw ForbiddenException(Error(code = ErrorCode.AUTH_ACCESS_DENIED))
    }

    private fun tenantName(): String = tenantService.findById(TenantContext.get() ?: -1L).name
}
