package com.wutsi.ndopify.security.dto

import java.util.Date

/**
 * A read-only operator key, as the API returns it: never the secret. The plaintext is returned once by
 * [CreateApiKeyResponse.apiKey]; only its SHA-256 hash is stored.
 *
 * [state] is computed from the expiry and the revocation date, never stored: a key that was revoked reads `REVOKED`
 * even after its expiry, and a key exactly at its expiry instant reads `EXPIRED`.
 */
data class ApiKey(
    val id: Long = -1,
    val label: String = "",
    val tenantId: Long = -1,
    val tenantName: String = "",
    val scope: String = "",
    val state: ApiKeyState = ApiKeyState.UNKNOWN,
    val expiresAt: Date = Date(),
    val createdAt: Date = Date(),
    val revokedAt: Date? = null,
)
