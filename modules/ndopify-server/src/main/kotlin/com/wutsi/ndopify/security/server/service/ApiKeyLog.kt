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
        const val READ = "read"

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
        const val REASON_READ_EXCLUDED = "read_excluded"

        private const val SUCCESS = "success"
        private const val DENIED = "denied"
    }

    fun success(action: String, apiKeyId: Long? = null, userId: Long? = null) =
        record(action, SUCCESS, null, apiKeyId, userId)

    fun denied(action: String, reason: String, apiKeyId: Long? = null, userId: Long? = null) =
        record(action, DENIED, reason, apiKeyId, userId)

    /**
     * One operator read: the entity, every request query filter, the number of records returned and the caller's ids.
     * The filters are the request's own query parameters (repeated values stay repeated), never the response body or a
     * record field; [resultCount] is the rows the read returned, 1 for a single record and 0 on a denial. [reason] is
     * the denial's error code and turns the line into a `denied` one, written before the error response.
     */
    fun read(
        entity: String,
        filters: Map<String, List<String>>,
        resultCount: Int,
        apiKeyId: Long? = null,
        userId: Long? = null,
        reason: String? = null,
    ) {
        add(READ, if (reason == null) SUCCESS else DENIED, reason, apiKeyId, userId)
        logger.add("entity", entity)
        filters.forEach { (name, values) -> logger.add("filter_$name", values) }
        logger.add("result_count", resultCount.toLong())
        logger.log()
    }

    private fun record(action: String, outcome: String, reason: String?, apiKeyId: Long?, userId: Long?) {
        add(action, outcome, reason, apiKeyId, userId)
        logger.log()
    }

    private fun add(action: String, outcome: String, reason: String?, apiKeyId: Long?, userId: Long?) {
        logger.add("api_key_action", action)
        logger.add("api_key_outcome", outcome)
        logger.add("api_key_reason", reason)
        logger.add("api_key_id", apiKeyId)
        logger.add("user_id", userId)
        logger.add("tenant_id", TenantContext.get())
    }
}
