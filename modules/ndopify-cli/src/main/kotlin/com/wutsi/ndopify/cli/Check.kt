package com.wutsi.ndopify.cli

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper

/**
 * Renders the configuration check for standard output.
 *
 * The JSON names and their order (`version`, `serverUrl`, `apiKeyConfigured`) are the CLI's stdout contract for
 * scripts: a consumer depends on them, so a change is additive or announced, never silent (API-1). Neither form adds
 * a trailing newline; the caller writes the line.
 */
object Check {
    private val mapper = jacksonObjectMapper()

    /** The compact JSON form: one object, the contract keys in their fixed order. */
    fun json(config: CliConfig, version: String): String =
        mapper.writeValueAsString(
            linkedMapOf(
                "version" to version,
                "serverUrl" to config.serverUrl,
                "apiKeyConfigured" to config.apiKeyConfigured,
            ),
        )

    /** The human form: the version, the server and the key's presence as three lines. */
    fun pretty(config: CliConfig, version: String): String = buildString {
        appendLine("ndopify $version")
        appendLine("server: ${config.serverUrl}")
        append("api key: ${if (config.apiKeyConfigured) "configured" else "not configured"}")
    }
}
