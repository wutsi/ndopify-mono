package com.wutsi.ndopify.security.dto

/**
 * The one response that carries a key's plaintext, in [apiKey]: it is shown once and never returned again. Everything
 * about the key itself is in [key].
 */
data class CreateApiKeyResponse(
    val key: ApiKey = ApiKey(),
    val apiKey: String = "",
)
