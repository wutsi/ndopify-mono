package com.wutsi.ndopify.demo.security

/** The signed-in persona of a request, from its verified demo token. */
data class DemoPrincipal(val userId: Long, val partyId: Long?)
