package com.wutsi.ndopify.security.server.service

import com.wutsi.ndopify.platform.logger.KVLogger
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.stereotype.Component

/**
 * The only trace of a key action: this slice has no access table. Adds the action, the outcome, the denial reason, the
 * key and user ids when known, and the request's tenant to the request's [KVLogger], then flushes one line — the event
 * listeners' pattern, with `DynamicKVLogger` picking the request-scoped logger. Call it **before** throwing a denial,
 * so the line survives the error response.
 *
 * Ids and rule names only: never the key string, the admin password, the request body or a record. The retention is
 * the log drain's, not this application's, and the line is not queryable like a table.
 */
@Component
class ApiKeyLog(private val logger: KVLogger) {
    companion object {
        const val MINT = "mint"
        const val LIST = "list"
        const val REVOKE = "revoke"
        const val EXCHANGE = "exchange"
        const val WHOAMI = "whoami"

        const val REASON_UNKNOWN = "unknown"
        const val REASON_EXPIRED = "expired"
        const val REASON_REVOKED = "revoked"
        const val REASON_TENANT_MISMATCH = "tenant_mismatch"
        const val REASON_USER_INVALID = "user_invalid"
        const val REASON_USER_NOT_ADMIN = "user_not_admin"
        const val REASON_NOT_ADMIN = "not_admin"
        const val REASON_SCOPE_INVALID = "scope_invalid"
        const val REASON_SESSION_REQUIRED = "session_required"
        const val REASON_NOT_FOUND = "not_found"

        private const val SUCCESS = "success"
        private const val DENIED = "denied"
    }

    fun success(action: String, apiKeyId: Long? = null, userId: Long? = null) =
        record(action, SUCCESS, null, apiKeyId, userId)

    fun denied(action: String, reason: String, apiKeyId: Long? = null, userId: Long? = null) =
        record(action, DENIED, reason, apiKeyId, userId)

    private fun record(action: String, outcome: String, reason: String?, apiKeyId: Long?, userId: Long?) {
        logger.add("api_key_action", action)
        logger.add("api_key_outcome", outcome)
        logger.add("api_key_reason", reason)
        logger.add("api_key_id", apiKeyId)
        logger.add("user_id", userId)
        logger.add("tenant_id", TenantContext.get())
        logger.log()
    }
}
