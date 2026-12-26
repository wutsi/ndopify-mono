package com.wutsi.ndopify.sandbox.security

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxWorld
import com.wutsi.ndopify.security.dto.JwtPrincipal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SandboxTokenServiceTest {
    private val now = Instant.parse("2026-12-18T10:00:00Z")
    private val clock = MovableClock(now)
    private val personas = Personas(SandboxWorld(clock))
    private val persona = personas.byKey(Personas.NEW_AGENT)!!
    private val service = SandboxTokenService(clock)

    @Test
    fun `AC7 - a token carries the persona, the sandbox tenant and Partner Central`() {
        val jwt = JWT.decode(service.issue(persona))

        assertEquals(1001L, jwt.getClaim(JwtPrincipal.CLAIM_USER_ID).asLong())
        assertEquals(1001L, jwt.getClaim(JwtPrincipal.CLAIM_PARTY_ID).asLong())
        assertEquals(9999L, jwt.getClaim(JwtPrincipal.CLAIM_TENANT_ID).asLong())
        assertEquals(ApplicationCode.PARTNER_CENTRAL, jwt.getClaim(JwtPrincipal.CLAIM_APPLICATION).asString())
        assertEquals(emptyList(), jwt.getClaim(JwtPrincipal.CLAIM_ROLE).asList(String::class.java))
        assertEquals("Ndopify", jwt.issuer)
        assertEquals("1001", jwt.subject)
        assertEquals("HS256", jwt.algorithm)
        assertEquals(Duration.ofHours(12), Duration.between(jwt.issuedAtAsInstant, jwt.expiresAtAsInstant))
        assertEquals(SandboxPrincipal(userId = 1001, partyId = 1001, application = ApplicationCode.PARTNER_CENTRAL), service.verify(service.issue(persona)))
    }

    @Test
    fun `AC7 - refuses a token signed by another instance`() {
        val other = SandboxTokenService(clock)

        assertNull(service.verify(other.issue(persona)))
    }

    @Test
    fun `AC7 - refuses an expired token`() {
        val token = service.issue(persona)
        clock.instant = now.plus(Duration.ofHours(12)).plusSeconds(1)

        assertNull(service.verify(token))
    }

    @Test
    fun `AC7 - refuses an alg=none token`() {
        val token = JWT.decode(service.issue(persona))
        val unsigned = JWT.create()
            .withIssuer(token.issuer)
            .withClaim(JwtPrincipal.CLAIM_USER_ID, 1001L)
            .withExpiresAt(token.expiresAtAsInstant)
            .sign(Algorithm.none())

        assertNull(service.verify(unsigned))
        assertNull(service.verify("garbage"))
    }

    @Test
    fun `a persona's token carries its application and party`() {
        val contractParty = personas.byKey(Personas.CONTRACT_PARTY)!!
        val token = service.issue(contractParty)
        val jwt = JWT.decode(token)

        assertEquals(ApplicationCode.E_SIGNATURE, jwt.getClaim(JwtPrincipal.CLAIM_APPLICATION).asString())
        assertEquals(2003L, jwt.getClaim(JwtPrincipal.CLAIM_PARTY_ID).asLong())
        assertEquals(9999L, jwt.getClaim(JwtPrincipal.CLAIM_TENANT_ID).asLong())
        assertEquals(SandboxPrincipal(2003, 2003, ApplicationCode.E_SIGNATURE), service.verify(token))
    }
}

/** A clock a test moves forward. */
class MovableClock(var instant: Instant) : Clock() {
    override fun instant(): Instant = instant

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this
}
