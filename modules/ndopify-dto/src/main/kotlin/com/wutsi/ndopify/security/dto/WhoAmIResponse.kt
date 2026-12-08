package com.wutsi.ndopify.security.dto

import java.util.Date

/** The key's owner, tenant, scope and expiry: what `whoami` proves about the credential. Never the key. */
data class WhoAmIResponse(
    val userId: Long = -1,
    val email: String = "",
    val tenantId: Long = -1,
    val tenantName: String = "",
    val scope: String = "",
    val expiresAt: Date = Date(),
)
