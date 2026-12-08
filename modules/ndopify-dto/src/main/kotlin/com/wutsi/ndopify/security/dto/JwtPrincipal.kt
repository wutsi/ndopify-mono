package com.wutsi.ndopify.security.dto

import com.auth0.jwt.interfaces.DecodedJWT
import java.security.Principal

open class JwtPrincipal(private val jwt: DecodedJWT) : Principal {
    companion object {
        const val CLAIM_USER_ID = "userId"
        const val CLAIM_TENANT_ID = "tenantId"
        const val CLAIM_PARTY_ID = "partyId"
        const val CLAIM_APPLICATION = "application"
        const val CLAIM_ROLE = "role"

        // Only a token minted from an API key carries them: a normal token carries neither.
        const val CLAIM_SCOPE = "scope"
        const val CLAIM_API_KEY_ID = "apiKeyId"
    }

    override fun getName(): String? {
        return getUserId().toString()
    }

    fun getUserId(): Long {
        return jwt.getClaim(CLAIM_USER_ID).asLong()
    }

    fun getTenantId(): Long? {
        return jwt.getClaim(CLAIM_TENANT_ID).asLong()
    }

    /** The user's party in the token's tenant; null for a party-less member (ex: an admin), or an older token. */
    fun getPartyId(): Long? {
        return jwt.getClaim(CLAIM_PARTY_ID).asLong()
    }

    fun getSubject(): String {
        return jwt.subject
    }

    fun getApplication(): String {
        return jwt.getClaim(CLAIM_APPLICATION).`as`(String::class.java)
    }

    fun getRoles(): Array<String> {
        return jwt.getClaim(CLAIM_ROLE).asArray(String::class.java)
    }

    /** The read-only scope of a token minted from an API key; null for a normal token. */
    fun getScope(): String? {
        return jwt.getClaim(CLAIM_SCOPE).asString()
    }

    /** The id of the API key a token was minted from; null for a normal token. */
    fun getApiKeyId(): Long? {
        return jwt.getClaim(CLAIM_API_KEY_ID).asLong()
    }
}
