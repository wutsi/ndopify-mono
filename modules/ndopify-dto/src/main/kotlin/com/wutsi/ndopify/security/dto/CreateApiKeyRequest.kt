package com.wutsi.ndopify.security.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** A request to mint a key: a required label and the scope, which must be [ApiKeyScope.READ_ONLY]. */
data class CreateApiKeyRequest(
    @get:NotBlank
    @get:Size(max = 100)
    val label: String = "",

    val scope: String = "",
)
