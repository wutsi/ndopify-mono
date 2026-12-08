package com.wutsi.ndopify.security.dto

/** The signed-in admin's own keys, newest first. A list never carries a secret. */
data class SearchApiKeyResponse(
    val apiKeys: List<ApiKey> = emptyList(),
)
