package com.wutsi.ndopify.security.server.service

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.exceptions.TokenExpiredException
import com.auth0.jwt.interfaces.DecodedJWT
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.error.server.exception.UnauthorizedException
import com.wutsi.ndopify.security.dto.JwtPrincipal
import jakarta.servlet.http.HttpServletRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.http.HttpHeaders
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Instant

/**
 * A verified access token with the instants a renewal needs: [issuedAt] is the issue time of this token (so
 * `expiresAt - issuedAt` is its lifetime class) and [sessionStartedAt] the first sign-in it belongs to, copied across
 * renewals and read as [issuedAt] for a token issued before the claim existed. [nonRenewable] marks a customer link
 * token: [AuthenticationService.refresh] refuses it, so it is never extended past its own expiry.
 */
data class AccessToken(
    val principal: JwtPrincipal,
    val issuedAt: Instant,
    val expiresAt: Instant,
    val sessionStartedAt: Instant,
    val nonRenewable: Boolean = false,
)

/**
 * Issues and verifies the access tokens, signed with HS256. The secret (`ndopify.security.jwt.secret`) is a dummy one
 * in local dev and tests, and the `JWT_SECRET` environment variable on deployed servers. Only ndopify-server has it:
 * Partner Central and the e-signature portal read the claims without checking the signature, ndopify-server checks it
 * on each of their calls. A token lives as long as its application's TTL ([AccessTokenProperties]) and records the
 * session it belongs to, so that a renewal can cap it. A link token also carries [CLAIM_NON_RENEWABLE]: it is what
 * bounds a customer e-mail link, since its 30-day TTL is below the session cap and a renewal would otherwise extend it.
 * Only the API-key exchange sets the `scope` and `apiKeyId` claims: such a token is non-renewable and confined to
 * reads by `ReadOnlyScopeFilter`.
 */
@Service
@EnableConfigurationProperties(AccessTokenProperties::class)
open class AccessTokenService(
    private val clock: Clock,
    private val request: HttpServletRequest,
    @Value("\${ndopify.security.jwt.secret}") secret: String,
    private val properties: AccessTokenProperties,
) {
    companion object {
        const val ISSUER = "Ndopify"
        const val MIN_SECRET_BYTES = 32 // HS256's key size

        // The session's first sign-in (epoch millis), copied across renewals: it is what caps a session.
        const val CLAIM_SESSION_STARTED_AT = "sessionStartedAt"

        // A link token is issued with it and never renewed: no client acts on it, only `AuthenticationService.refresh`.
        const val CLAIM_NON_RENEWABLE = "nonRenewable"
    }

    private val algorithm: Algorithm

    init {
        require(secret.toByteArray().size >= MIN_SECRET_BYTES) {
            "ndopify.security.jwt.secret must have at least $MIN_SECRET_BYTES bytes"
        }
        algorithm = Algorithm.HMAC256(secret)
    }

    fun create(
        application: String,
        userId: Long,
        roles: Array<String>,
        tenantId: Long?,
        ttlSeconds: Int = properties.ttl(application).seconds.toInt(),
        partyId: Long? = null,
        // Nullable so that the defaults are computed here, not by the synthetic `$default` method: a test mocks this
        // service, and that method would read the mock's uninitialized `clock`.
        issuedAt: Instant? = null,
        sessionStartedAt: Instant? = null,
        nonRenewable: Boolean = false,
        scope: String? = null,
        apiKeyId: Long? = null,
    ): String {
        val issued = issuedAt ?: Instant.ofEpochMilli(clock.millis())
        val started = sessionStartedAt ?: issued
        val algo = getAlgorithm()
        val builder = JWT.create()
            .withIssuer(ISSUER)
            .withClaim(JwtPrincipal.CLAIM_USER_ID, userId)
            .withClaim(JwtPrincipal.CLAIM_TENANT_ID, tenantId)
            .withClaim(JwtPrincipal.CLAIM_APPLICATION, application)
            .withArrayClaim(JwtPrincipal.CLAIM_ROLE, roles)
            .withSubject(userId.toString())
            .withIssuedAt(issued)
            .withExpiresAt(issued.plusSeconds(ttlSeconds.toLong()))
            .withClaim(CLAIM_SESSION_STARTED_AT, started.toEpochMilli())

        if (tenantId != null) {
            builder.withClaim(JwtPrincipal.CLAIM_TENANT_ID, tenantId)
        }
        // So that a client knows its party without looking up the user. The server itself doesn't rely on it:
        // CallerService still finds the party through the membership.
        if (partyId != null) {
            builder.withClaim(JwtPrincipal.CLAIM_PARTY_ID, partyId)
        }
        if (nonRenewable) {
            builder.withClaim(CLAIM_NON_RENEWABLE, true)
        }
        // Only the API-key exchange sets them: a token with the read-only scope is non-renewable and confined to reads.
        if (scope != null) {
            builder.withClaim(JwtPrincipal.CLAIM_SCOPE, scope)
        }
        if (apiKeyId != null) {
            builder.withClaim(JwtPrincipal.CLAIM_API_KEY_ID, apiKeyId)
        }

        return builder.sign(algo)
    }

    @Throws(TokenExpiredException::class)
    fun decode(accessToken: String): JwtPrincipal {
        return JwtPrincipal(verify(accessToken))
    }

    /** The current request's token, verified, with the instants a renewal needs. */
    fun getAccessToken(): AccessToken {
        val header = request.getHeader(HttpHeaders.AUTHORIZATION)
            ?: throw UnauthorizedException(error = Error(code = ErrorCode.AUTH_UNAUTHORIZED))
        val jwt = try {
            verify(header.removePrefix("Bearer "))
        } catch (ex: Exception) {
            throw ForbiddenException(Error(code = ErrorCode.AUTH_UNAUTHORIZED, message = ex.message), ex)
        }
        val issuedAt = requireNotNull(jwt.issuedAtAsInstant)
        return AccessToken(
            principal = JwtPrincipal(jwt),
            issuedAt = issuedAt,
            expiresAt = requireNotNull(jwt.expiresAtAsInstant),
            sessionStartedAt = jwt.getClaim(CLAIM_SESSION_STARTED_AT).asLong()
                ?.let { Instant.ofEpochMilli(it) } ?: issuedAt,
            nonRenewable = jwt.getClaim(CLAIM_NON_RENEWABLE).asBoolean() ?: false,
        )
    }

    fun getPrincipal(): JwtPrincipal {
        return getPrincipalOrNull()
            ?: throw UnauthorizedException(
                error = Error(code = ErrorCode.AUTH_UNAUTHORIZED)
            )
    }

    fun getPrincipalOrNull(): JwtPrincipal? {
        val accessToken = request.getHeader("Authorization")
            ?.removePrefix("Bearer ")
            ?: return null

        try {
            return decode(accessToken)
        } catch (ex: Exception) {
            throw ForbiddenException(
                error = Error(code = ErrorCode.AUTH_UNAUTHORIZED, message = ex.message),
                ex = ex,
            )
        }
    }

    private fun verify(accessToken: String): DecodedJWT {
        val verifier = JWT.require(getAlgorithm())
            .withIssuer(Companion.ISSUER)
            .build()
        return verifier.verify(accessToken)
    }

    private fun getAlgorithm(): Algorithm {
        return algorithm
    }
}
