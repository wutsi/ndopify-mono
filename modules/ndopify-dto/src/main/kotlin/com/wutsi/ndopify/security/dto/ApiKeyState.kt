package com.wutsi.ndopify.security.dto

/** The state of an [ApiKey], computed from its expiry and its revocation date. */
enum class ApiKeyState {
    UNKNOWN,
    ACTIVE,
    EXPIRED,
    REVOKED,
}
