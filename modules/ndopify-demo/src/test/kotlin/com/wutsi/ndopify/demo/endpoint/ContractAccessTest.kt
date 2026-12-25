package com.wutsi.ndopify.demo.endpoint

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.dto.SignContractRequest
import com.wutsi.ndopify.demo.security.DemoAuthenticationFilter
import com.wutsi.ndopify.demo.security.DemoPrincipal
import com.wutsi.ndopify.demo.world.DemoMandates
import com.wutsi.ndopify.demo.world.DemoWorld
import com.wutsi.ndopify.demo.world.Personas
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.refdata.dto.ApplicationCode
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
    private val world = DemoWorld(clock)
    private val personas = Personas(world)
    private val mandates = DemoMandates(world, personas)
    private val request = MockHttpServletRequest()
    private val access = ContractAccess(CurrentPersona(personas, request), mandates, clock)
    private val contract = mandates.contracts.single { it.id == DemoMandates.PURCHASE_CONTRACT }

    private fun signRequest(partyId: String) = SignContractRequest(partyId, contentHash = mandates.contractContentHash)

    @Test
    fun `AC8 - a party that need not sign`() {
        // An e-signature principal of the agent's party: no persona, since the busy agent signs in to Partner Central
        request.setAttribute(DemoAuthenticationFilter.PRINCIPAL, DemoPrincipal(1003, 1003, ApplicationCode.E_SIGNATURE))

        access.ensureCanSign(contract, DemoMandates.PURCHASE_AGENT_PARTY)
        val ex = assertFailsWith<ConflictException> { access.checkSignature(contract, signRequest(DemoMandates.PURCHASE_AGENT_PARTY)) }
        assertEquals(ErrorCode.CONTRACT_PARTY_SIGNATURE_NOT_REQUIRED, ex.code)
    }

    @Test
    fun `AC8 - a signature past the deadline is refused`() {
        val late = ContractAccess(
            CurrentPersona(personas, request),
            mandates,
            Clock.offset(clock, Duration.ofDays(DemoMandates.PURCHASE_DEADLINE_DAYS + 1)),
        )

        val ex = assertFailsWith<ConflictException> { late.checkSignature(contract, signRequest(DemoMandates.PURCHASE_MANDATOR)) }
        assertEquals(ErrorCode.CONTRACT_EXPIRED, ex.code)
    }

    @Test
    fun `AC8 - an already signed party is refused`() {
        val signed = contract.copy(parties = contract.parties.map { it.copy(signed = true) })

        val ex = assertFailsWith<ConflictException> { access.checkSignature(signed, signRequest(DemoMandates.PURCHASE_MANDATOR)) }
        assertEquals(ErrorCode.CONTRACT_PARTY_ALREADY_SIGNED, ex.code)
    }

    @Test
    fun `AC6 - a stop once the end date is reached is refused`() {
        request.setAttribute(DemoAuthenticationFilter.PRINCIPAL, DemoPrincipal(1003, 1003, ApplicationCode.PARTNER_CENTRAL))
        val renewable = mandates.contracts.single { it.id == DemoMandates.RENEWABLE_CONTRACT }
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
        request.setAttribute(DemoAuthenticationFilter.PRINCIPAL, DemoPrincipal(1003, 1003, ApplicationCode.PARTNER_CENTRAL))
        // On the server, a closed mandate's contract; the world has none, and its cancelled one is refused on its status
        val ended = mandates.contracts.single { it.id == DemoMandates.RENEWABLE_CONTRACT }.copy(renewalEnded = true)
        val closedWorld = mock<DemoMandates>()
        doReturn(listOf(ended)).whenever(closedWorld).contracts
        doReturn(mandates.mandates).whenever(closedWorld).mandates
        val closed = ContractAccess(CurrentPersona(personas, request), closedWorld, clock)

        val ex = assertFailsWith<ConflictException> { closed.stopRenewal(ended.id) }
        assertEquals(ErrorCode.CONTRACT_NOT_RENEWABLE, ex.code)
    }

    @Test
    fun `AC6 - a stop from another application is refused`() {
        request.setAttribute(DemoAuthenticationFilter.PRINCIPAL, DemoPrincipal(1003, 1003, "other"))

        val ex = assertFailsWith<AccessDeniedException> { access.stopRenewal(DemoMandates.RENEWABLE_CONTRACT) }
        assertEquals(ErrorCode.CONTRACT_ACCESS_DENIED, ex.code)
    }
}
