package com.wutsi.ndopify.cli

/**
 * A key read from the environment, with the tenant id its string carries (`ndk_<tenantId>.<secret>`). The [value] is
 * held only to be sent to the server: it is never printed, logged or put in an error.
 */
data class OperatorKey(val tenantId: Long, val value: String)

/** The outcome of [KeyReader.read]: a usable [OperatorKey] or the one-line message that stops the CLI. */
sealed interface KeyResult {
    data class Valid(val key: OperatorKey) : KeyResult
    data class Invalid(val message: String) : KeyResult
}

/**
 * Reads `NDOPIFY_API_KEY` and checks its shape before any call. A missing or blank variable and a malformed value name
 * the variable, never the value; the tenant is parsed from the string so `whoami` can send `X-Tenant-ID` without a
 * lookup.
 */
object KeyReader {
    private const val VARIABLE = "NDOPIFY_API_KEY"
    private val PATTERN = Regex("""^ndk_(\d{1,19})\.([A-Za-z0-9_-]{43})$""")

    fun read(environment: Map<String, String>): KeyResult {
        val value = environment[VARIABLE]?.trim().orEmpty()
        if (value.isBlank()) {
            return KeyResult.Invalid("missing $VARIABLE: set it to the key printed by 'ndopify key mint'")
        }
        val match = PATTERN.matchEntire(value)
            ?: return KeyResult.Invalid("invalid $VARIABLE: expected ndk_<tenant>.<secret>")
        val tenantId = match.groupValues[1].toLongOrNull()
            ?: return KeyResult.Invalid("invalid $VARIABLE: expected ndk_<tenant>.<secret>")
        return KeyResult.Valid(OperatorKey(tenantId, value))
    }
}
