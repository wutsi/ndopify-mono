package com.wutsi.ndopify.security.dto

import jakarta.validation.constraints.NotBlank

/** A key to exchange for a short-lived read-only session. The key travels in the body, never in the URL. */
data class ExchangeApiKeyRequest(
    @get:NotBlank
    val apiKey: String = "",
)
