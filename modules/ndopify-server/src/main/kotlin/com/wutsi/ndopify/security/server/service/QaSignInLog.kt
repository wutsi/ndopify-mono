package com.wutsi.ndopify.security.server.service

import com.wutsi.ndopify.platform.logger.KVLogger
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.stereotype.Component

/**
 * The [KVLogger] line of a QA persona sign-in attempt. Adds the outcome, the denial reason when refused, the fixed
 * persona key (only when the attempt named one), the account id when known and the request's tenant, then flushes one
 * line — the [ApiKeyLog] pattern. Call it **before** throwing a denial, so the line survives the error response.
 *
 * Never receives the token, the secret or a submitted value that is not one of the fixed persona keys; the caller
 * passes the persona only after resolving it against the fixed list.
 */
@Component
class QaSignInLog(private val logger: KVLogger) {
    companion object {
        const val SUCCESS = "success"
        const val DENIED = "denied"

        const val REASON_INVALID_SECRET = "invalid_secret"
        const val REASON_UNKNOWN_PERSONA = "unknown_persona"
        const val REASON_ACCESS_DENIED = "access_denied"
    }

    fun success(persona: String, userId: Long) = record(SUCCESS, null, persona, userId)

    fun denied(reason: String, persona: String? = null, userId: Long? = null) =
        record(DENIED, reason, persona, userId)

    private fun record(outcome: String, reason: String?, persona: String?, userId: Long?) {
        logger.add("qa_sign_in_outcome", outcome)
        logger.add("qa_sign_in_reason", reason)
        logger.add("qa_sign_in_persona", persona)
        logger.add("user_id", userId)
        logger.add("tenant_id", TenantContext.get())
        logger.log()
    }
}
