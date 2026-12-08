package com.wutsi.ndopify.security.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.error.server.exception.UnauthorizedException
import com.wutsi.ndopify.error.server.exception.WutsiException
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.refdata.server.service.ApplicationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.ExchangeApiKeyRequest
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.security.dto.WhoAmIResponse
import com.wutsi.ndopify.security.server.dao.ApiKeyRepository
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * Exchanges a key for a short-lived, non-renewable `admin-console` session, and answers `whoami` from it. The key's
 * tenant must equal the request's `X-Tenant-ID` (the credential names it), and the lookup stays under Hibernate's
 * multi-tenancy. The user is re-checked on every exchange — membership, the `admin-console` application and its
 * `admin` role — so a demotion or removal takes effect there (AUTH-5); an expired or revoked key is refused before its
 * user is read.
 *
 * Checks run in this order: malformed/unknown key (401 [ErrorCode.API_KEY_INVALID]), tenant mismatch (403
 * [ErrorCode.API_KEY_TENANT_MISMATCH]), revoked (401 [ErrorCode.API_KEY_REVOKED]), expired (401
 * [ErrorCode.API_KEY_EXPIRED]), user invalid (403 [ErrorCode.API_KEY_USER_INVALID]), user not admin (403
 * [ErrorCode.API_KEY_USER_NOT_ADMIN]). Every denial logs its reason before the error response, with ids only.
 */
@Service
class ApiKeyExchangeService(
    private val dao: ApiKeyRepository,
    private val userService: UserService,
    private val membershipService: MembershipService,
    private val applicationService: ApplicationService,
    private val userApplicationService: UserApplicationService,
    private val tenantService: TenantService,
    private val tokenService: AccessTokenService,
    private val log: ApiKeyLog,
    private val clock: Clock,
) {
    fun exchange(request: ExchangeApiKeyRequest): AuthenticateResponse {
        val parsed = ApiKeySecret.parse(request.apiKey)
            ?: return deny(
                ApiKeyLog.EXCHANGE,
                ApiKeyLog.REASON_UNKNOWN,
                UnauthorizedException(Error(code = ErrorCode.API_KEY_INVALID)),
            )
        val tenantId = TenantContext.get() ?: -1L
        if (parsed.tenantId != tenantId) {
            return deny(
                ApiKeyLog.EXCHANGE,
                ApiKeyLog.REASON_TENANT_MISMATCH,
                ForbiddenException(Error(code = ErrorCode.API_KEY_TENANT_MISMATCH)),
            )
        }
        val key = dao.findBySecretHash(ApiKeySecret.hash(parsed.secret))
            ?: return deny(
                ApiKeyLog.EXCHANGE,
                ApiKeyLog.REASON_UNKNOWN,
                UnauthorizedException(Error(code = ErrorCode.API_KEY_INVALID)),
            )
        val keyId = key.id
        val userId = key.user.id
        if (key.revokedAt != null) {
            return deny(
                ApiKeyLog.EXCHANGE,
                ApiKeyLog.REASON_REVOKED,
                UnauthorizedException(Error(code = ErrorCode.API_KEY_REVOKED)),
                keyId,
                userId,
            )
        }
        if (!key.expiresAt.after(Date.from(clock.instant()))) {
            return deny(
                ApiKeyLog.EXCHANGE,
                ApiKeyLog.REASON_EXPIRED,
                UnauthorizedException(Error(code = ErrorCode.API_KEY_EXPIRED)),
                keyId,
                userId,
            )
        }
        val user = userService.findByIdOrNull(key.user.id ?: -1)
            ?: return deny(
                ApiKeyLog.EXCHANGE,
                ApiKeyLog.REASON_USER_INVALID,
                ForbiddenException(Error(code = ErrorCode.API_KEY_USER_INVALID)),
                keyId,
                userId,
            )
        val membership = membershipService.findByUserOrNull(user)
            ?: return deny(
                ApiKeyLog.EXCHANGE,
                ApiKeyLog.REASON_USER_INVALID,
                ForbiddenException(Error(code = ErrorCode.API_KEY_USER_INVALID)),
                keyId,
                userId,
            )
        val application = applicationService.findByCode(ApplicationCode.ADMIN_CONSOLE)
        val userApplication = userApplicationService.findByMembershipAndApplicationOrNull(membership, application)
            ?.takeIf { access -> access.roles.any { role -> role.code == RoleCode.ADMIN } }
            ?: return deny(
                ApiKeyLog.EXCHANGE,
                ApiKeyLog.REASON_USER_NOT_ADMIN,
                ForbiddenException(Error(code = ErrorCode.API_KEY_USER_NOT_ADMIN)),
                keyId,
                userId,
            )

        val token = tokenService.create(
            application = ApplicationCode.ADMIN_CONSOLE,
            userId = user.id ?: -1,
            roles = userApplication.roles.map { it.code }.toTypedArray(),
            tenantId = membership.tenantId,
            partyId = membership.party?.id,
            nonRenewable = true,
            scope = ApiKeyScope.READ_ONLY,
            apiKeyId = key.id,
        )
        log.success(ApiKeyLog.EXCHANGE, apiKeyId = key.id, userId = user.id)
        return AuthenticateResponse(accessToken = token)
    }

    /** The key's identity for `whoami`; 403 [ErrorCode.API_KEY_SESSION_REQUIRED] unless the token came from a key. */
    fun me(principal: JwtPrincipal): WhoAmIResponse {
        val apiKeyId = principal.getApiKeyId()
        if (principal.getScope() != ApiKeyScope.READ_ONLY || apiKeyId == null) {
            return deny(
                ApiKeyLog.WHOAMI,
                ApiKeyLog.REASON_SESSION_REQUIRED,
                ForbiddenException(Error(code = ErrorCode.API_KEY_SESSION_REQUIRED)),
                userId = principal.getUserId(),
            )
        }
        val key = dao.findById(apiKeyId).orElse(null)
            ?: return deny(
                ApiKeyLog.WHOAMI,
                ApiKeyLog.REASON_NOT_FOUND,
                NotFoundException(Error(code = ErrorCode.API_KEY_NOT_FOUND)),
                apiKeyId = apiKeyId,
                userId = principal.getUserId(),
            )
        val user = userService.findById(principal.getUserId())
        val tenant = tenantService.findById(TenantContext.get() ?: -1L)
        log.success(ApiKeyLog.WHOAMI, apiKeyId = key.id, userId = user.id)
        return WhoAmIResponse(
            userId = user.id ?: -1,
            email = user.email,
            tenantId = tenant.id ?: -1,
            tenantName = tenant.name,
            scope = key.scope,
            expiresAt = key.expiresAt,
        )
    }

    private fun deny(
        action: String,
        reason: String,
        ex: WutsiException,
        apiKeyId: Long? = null,
        userId: Long? = null,
    ): Nothing {
        log.denied(action, reason, apiKeyId = apiKeyId, userId = userId)
        throw ex
    }
}
