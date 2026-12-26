package com.wutsi.ndopify.sandbox.endpoint

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.dto.SignContractRequest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.sandbox.security.SandboxAuthenticationFilter
import com.wutsi.ndopify.sandbox.security.SandboxPrincipal
import com.wutsi.ndopify.sandbox.world.Personas
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import com.wutsi.ndopify.sandbox.world.SandboxWorld
import org.springframework.mock.web.MockHttpServletRequest
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ContractAccessTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)
    private val world = SandboxWorld(clock)
    private val personas = Personas(world)
    private val mandates = SandboxMandates(world, personas)
    private val request = MockHttpServletRequest()
    private val access = ContractAccess(CurrentPersona(personas, request), mandates, clock)
    private val contract = mandates.contracts.single { it.id == SandboxMandates.PURCHASE_CONTRACT }

    private fun signRequest(partyId: String) = SignContractRequest(partyId, contentHash = mandates.contractContentHash)

    @Test
    fun `AC8 - a party that need not sign`() {
        // An e-signature principal of the agent's party: no persona, since the busy agent signs in to Partner Central
        request.setAttribute(SandboxAuthenticationFilter.PRINCIPAL, SandboxPrincipal(1003, 1003, ApplicationCode.E_SIGNATURE))

        access.ensureCanSign(contract, SandboxMandates.PURCHASE_AGENT_PARTY)
        val ex = assertFailsWith<ConflictException> { access.checkSignature(contract, signRequest(SandboxMandates.PURCHASE_AGENT_PARTY)) }
        assertEquals(ErrorCode.CONTRACT_PARTY_SIGNATURE_NOT_REQUIRED, ex.code)
    }

    @Test
    fun `AC8 - a signature past the deadline is refused`() {
        val late = ContractAccess(
            CurrentPersona(personas, request),
            mandates,
            Clock.offset(clock, Duration.ofDays(SandboxMandates.PURCHASE_DEADLINE_DAYS + 1)),
        )

        val ex = assertFailsWith<ConflictException> { late.checkSignature(contract, signRequest(SandboxMandates.PURCHASE_MANDATOR)) }
        assertEquals(ErrorCode.CONTRACT_EXPIRED, ex.code)
    }

    @Test
    fun `AC8 - an already signed party is refused`() {
        val signed = contract.copy(parties = contract.parties.map { it.copy(signed = true) })

        val ex = assertFailsWith<ConflictException> { access.checkSignature(signed, signRequest(SandboxMandates.PURCHASE_MANDATOR)) }
        assertEquals(ErrorCode.CONTRACT_PARTY_ALREADY_SIGNED, ex.code)
    }

    @Test
    fun `AC6 - a stop once the end date is reached is refused`() {
        request.setAttribute(SandboxAuthenticationFilter.PRINCIPAL, SandboxPrincipal(1003, 1003, ApplicationCode.PARTNER_CENTRAL))
        val renewable = mandates.contracts.single { it.id == SandboxMandates.RENEWABLE_CONTRACT }
        val atEnd = ContractAccess(
            CurrentPersona(personas, request),
            mandates,
            Clock.fixed(renewable.validUntil!!.toInstant(), ZoneOffset.UTC),
        )

        val ex = assertFailsWith<ConflictException> { atEnd.stopRenewal(renewable.id) }
        assertEquals(ErrorCode.CONTRACT_NOT_RENEWABLE, ex.code)
    }

    @Test
    fun `AC6 - a stop of a signed contract whose mandate ended is refused`() {
        request.setAttribute(SandboxAuthenticationFilter.PRINCIPAL, SandboxPrincipal(1003, 1003, ApplicationCode.PARTNER_CENTRAL))
        // On the server, a closed mandate's contract; the world has none, and its cancelled one is refused on its status
        val ended = mandates.contracts.single { it.id == SandboxMandates.RENEWABLE_CONTRACT }.copy(renewalEnded = true)
        val closedWorld = mock<SandboxMandates>()
        doReturn(listOf(ended)).whenever(closedWorld).contracts
        doReturn(mandates.mandates).whenever(closedWorld).mandates
        val closed = ContractAccess(CurrentPersona(personas, request), closedWorld, clock)

        val ex = assertFailsWith<ConflictException> { closed.stopRenewal(ended.id) }
        assertEquals(ErrorCode.CONTRACT_NOT_RENEWABLE, ex.code)
    }

    @Test
    fun `AC6 - a stop from another application is refused`() {
        request.setAttribute(SandboxAuthenticationFilter.PRINCIPAL, SandboxPrincipal(1003, 1003, "other"))

        val ex = assertFailsWith<AccessDeniedException> { access.stopRenewal(SandboxMandates.RENEWABLE_CONTRACT) }
        assertEquals(ErrorCode.CONTRACT_ACCESS_DENIED, ex.code)
    }
}
