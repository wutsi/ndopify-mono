package com.wutsi.ndopify.sandbox.security

/** The signed-in persona of a request, from its verified sandbox token: its user, party and application (`ApplicationCode`). */
data class SandboxPrincipal(val userId: Long, val partyId: Long?, val application: String)
