package com.wutsi.ndopify.sandbox.security

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.exceptions.JWTVerificationException
import com.wutsi.ndopify.sandbox.world.Persona
import com.wutsi.ndopify.sandbox.world.SandboxTenant
import com.wutsi.ndopify.security.dto.JwtPrincipal
import org.springframework.stereotype.Service
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration

/**
 * Issues and verifies the sandbox's access tokens: HS256, with the claims ndopify-server puts in a token of the persona's
 * application ([Persona.application]: Partner Central for an agent, the e-signature portal for a customer; neither has a
 * role there), for the [SandboxTenant]. Each portal's `JwtDecoder` accepts only its own application, so a persona's token
 * signs in to its own portal only.
 *
 * The key is 32 random bytes made by each instance, so at each start of the mock: it is never a property, a file or a
 * log line. So a token verifies only in the run that signed it, and a real server, whose key this is not, refuses
 * every sandbox token. [verify] refuses a bad signature, algorithm, issuer or expiry.
 */
@Service
class SandboxTokenService(private val clock: Clock) {
    companion object {
        const val ISSUER = "Ndopify"
        val TTL: Duration = Duration.ofHours(12) // A demo day
        private const val KEY_BYTES = 32 // HS256's key size
    }

    private val algorithm: Algorithm = Algorithm.HMAC256(ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes))

    fun issue(persona: Persona): String {
        val issuedAt = clock.instant()
        return JWT.create()
            .withIssuer(ISSUER)
            .withSubject(persona.user.id.toString())
            .withClaim(JwtPrincipal.CLAIM_USER_ID, persona.user.id)
            .withClaim(JwtPrincipal.CLAIM_PARTY_ID, persona.party.id)
            .withClaim(JwtPrincipal.CLAIM_TENANT_ID, SandboxTenant.ID)
            .withClaim(JwtPrincipal.CLAIM_APPLICATION, persona.application)
            .withArrayClaim(JwtPrincipal.CLAIM_ROLE, emptyArray<String>())
            .withIssuedAt(issuedAt)
            .withExpiresAt(issuedAt.plus(TTL))
            .sign(algorithm)
    }

    fun verify(token: String): SandboxPrincipal? =
        try {
            // BaseVerification takes the clock that expiry is checked against: the injected one, not the system's.
            val verification = JWT.require(algorithm).withIssuer(ISSUER) as JWTVerifier.BaseVerification
            val jwt = verification.build(clock)
                .verify(token)
            SandboxPrincipal(
                userId = jwt.getClaim(JwtPrincipal.CLAIM_USER_ID).asLong(),
                partyId = jwt.getClaim(JwtPrincipal.CLAIM_PARTY_ID).asLong(),
                application = jwt.getClaim(JwtPrincipal.CLAIM_APPLICATION).asString().orEmpty(),
            )
        } catch (ex: JWTVerificationException) {
            null
        }
}
