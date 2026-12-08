package com.wutsi.ndopify.cli

import java.net.URI
import java.net.URISyntaxException

/**
 * The CLI's configuration: the server it targets and whether an API key is present.
 *
 * It carries only a boolean for the key, never its value: the key is read to decide presence and is not retained,
 * printed, logged or put in an error (SEC-4, TRUST-5).
 */
data class CliConfig(val serverUrl: String, val apiKeyConfigured: Boolean)

/** The outcome of [ConfigReader.read]: a usable [CliConfig] or the one-line message that stops the CLI. */
sealed interface ConfigResult {
    /** The environment holds a valid configuration. */
    data class Valid(val config: CliConfig) : ConfigResult

    /** The environment is unusable; [message] names the problem and the variable, without the key's value. */
    data class Invalid(val message: String) : ConfigResult
}

/**
 * Reads and validates the CLI configuration from the environment.
 *
 * `NDOPIFY_SERVER_URL` is required and must be an absolute `http` or `https` URL with a host; `NDOPIFY_API_KEY` is
 * optional, and unset or blank means not configured. The server URL is checked for presence first, then for shape, so
 * a missing variable never reports as malformed.
 */
object ConfigReader {
    private const val SERVER_URL = "NDOPIFY_SERVER_URL"
    private const val API_KEY = "NDOPIFY_API_KEY"

    /** Returns [ConfigResult.Valid] for a usable environment and [ConfigResult.Invalid] otherwise. */
    fun read(environment: Map<String, String>): ConfigResult {
        val serverUrl = environment[SERVER_URL]?.trim().orEmpty()
        if (serverUrl.isBlank()) {
            return ConfigResult.Invalid("missing $SERVER_URL: set it to the ndopify-server base URL")
        }
        if (!isAbsoluteHttpUrl(serverUrl)) {
            return ConfigResult.Invalid("invalid $SERVER_URL: expected an absolute http(s) URL")
        }
        return ConfigResult.Valid(CliConfig(serverUrl, !environment[API_KEY].isNullOrBlank()))
    }

    private fun isAbsoluteHttpUrl(value: String): Boolean {
        val uri = try {
            URI(value)
        } catch (_: URISyntaxException) {
            return false
        }
        return uri.scheme?.lowercase() in setOf("http", "https") && !uri.host.isNullOrBlank()
    }
}
