package com.wutsi.ndopify.demo.security

/** The signed-in persona of a request, from its verified demo token: its user, party and application (`ApplicationCode`). */
data class DemoPrincipal(val userId: Long, val partyId: Long?, val application: String)
