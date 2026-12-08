package com.wutsi.ndopify.cli

import com.wutsi.ndopify.security.dto.WhoAmIResponse
import java.time.format.DateTimeFormatter

/**
 * Renders `whoami` for standard output. The JSON key order (`userId`, `email`, `tenantId`, `tenantName`, `scope`,
 * `expiresAt`) is the CLI's stdout contract; `--pretty` prints the same facts as four lines, the expiry as an ISO-8601
 * UTC instant, without colour. Neither form carries the key or a token.
 */
object WhoAmI {
    fun json(response: WhoAmIResponse): String = jsonMapper.writeValueAsString(response)

    fun pretty(response: WhoAmIResponse): String = buildString {
        appendLine("user: ${response.email} (${response.userId})")
        appendLine("tenant: ${response.tenantName} (${response.tenantId})")
        appendLine("scope: ${response.scope}")
        append("key expires: ${iso(response.expiresAt.toInstant())}")
    }

    internal fun iso(instant: java.time.Instant): String = DateTimeFormatter.ISO_INSTANT.format(instant)
}
