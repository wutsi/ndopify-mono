package com.wutsi.ndopify.contract.server.mail

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.domain.ContractPartyEntity
import com.wutsi.ndopify.contract.server.service.MandateMail
import com.wutsi.ndopify.contract.server.service.MandateMailProvider
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import java.time.Instant
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ContractStopMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val mailProvider = mock<MandateMailProvider>()
    private val mailet = ContractStopMailet(tenantService, mailService, mailBodyResolver, mailProvider)

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        logoUrl = "https://cdn.ndopify.com/logo.png",
        partnerCentralUrl = "https://app.ndopify.com",
        eSignaturePortalUrl = "https://sign.ndopify.com",
    )
    private val contract = ContractEntity(
        id = "c-1",
        tenantId = 1L,
        number = "MNDT-2026-000001",
        type = ContractType.SEARCH,
        autoRenewal = true,
        validUntil = Date.from(Instant.parse("2027-03-28T00:00:00Z")),
    )
    private val contractParty = ContractPartyEntity(
        id = "cp-1",
        contract = contract,
        role = ContractPartyRole.MANDATOR,
        legalName = "Ray Sponsible",
        legalEmail = "ray@example.com",
        signatureRequired = true,
    )
    private val agentParty = ContractPartyEntity(
        id = "cp-2",
        contract = contract,
        role = ContractPartyRole.AGENT,
        legalName = "Kim Possible",
        legalEmail = "kim@example.com",
        signatureRequired = false,
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim@example.com"),
        whatsappNumber = "+237699000001",
    )

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn("<html>stop</html>").whenever(mailBodyResolver).resolve(any(), any())
    }

    @Test
    fun `AC4 - the customer copy carries the agent voice and the contract link`() {
        doReturn(MandateMail(agent, " · mandat 7")).whenever(mailProvider).of("c-1")

        mailet.sendToCustomer(contract, contractParty)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/stop_customer.mjml"), context.capture())
        assertEquals("Mandat de recherche", context.firstValue["contract_type"])
        assertEquals("MNDT-2026-000001", context.firstValue["contract_number"])
        assertEquals("28/03/2027", context.firstValue["valid_until"])
        assertEquals("https://sign.ndopify.com/contracts/cp-1", context.firstValue["contract_url"])
        assertEquals("Kim Possible", context.firstValue["agent_full_name"])

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("ray@example.com", email.firstValue.recipient.email)
        assertEquals("Renouvellement automatique arrêté pour votre contrat · mandat 7", email.firstValue.subject)
        assertEquals("Kim Possible", email.firstValue.sender?.displayName)
    }

    @Test
    fun `AC4 - the customer copy without a mandate keeps the platform subject and no sender`() {
        doReturn(null).whenever(mailProvider).of("c-1")

        mailet.sendToCustomer(contract, contractParty)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/stop_customer.mjml"), context.capture())
        assertNull(context.firstValue["agent_full_name"])
        assertEquals("https://sign.ndopify.com/contracts/cp-1", context.firstValue["contract_url"])

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Renouvellement automatique arrêté pour votre contrat", email.firstValue.subject)
        assertNull(email.firstValue.sender)
    }

    @Test
    fun `AC4 - a tenant without portal URLs has no contract link`() {
        doReturn(tenant.copy(eSignaturePortalUrl = null)).whenever(tenantService).findById(1L)
        doReturn(MandateMail(agent, " · mandat 7")).whenever(mailProvider).of("c-1")

        mailet.sendToCustomer(contract, contractParty)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/stop_customer.mjml"), context.capture())
        assertNull(context.firstValue["contract_url"])
    }

    @Test
    fun `AC4 - the agent copy carries the mandate link and platform voice`() {
        doReturn(MandateMail(agent, " · mandat 7")).whenever(mailProvider).of("c-1")

        mailet.sendToAgent(contract, agentParty, contractParty, 7L)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/stop_agent.mjml"), context.capture())
        assertEquals("Kim Possible", context.firstValue["recipient_name"])
        assertEquals("Ray Sponsible", context.firstValue["customer_name"])
        assertEquals("Mandat de recherche", context.firstValue["contract_type"])
        assertEquals("MNDT-2026-000001", context.firstValue["contract_number"])
        assertEquals("28/03/2027", context.firstValue["valid_until"])
        assertEquals("https://app.ndopify.com/mandates/7#terms-title", context.firstValue["mandate_url"])

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("kim@example.com", email.firstValue.recipient.email)
        assertEquals("Ndopify: Renouvellement automatique arrêté par votre client · mandat 7", email.firstValue.subject)
        assertNull(email.firstValue.sender)
    }

    @Test
    fun `AC4 - a tenant without a partner central URL has no mandate link`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(1L)
        doReturn(MandateMail(agent, " · mandat 7")).whenever(mailProvider).of("c-1")

        mailet.sendToAgent(contract, agentParty, contractParty, 7L)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/stop_agent.mjml"), context.capture())
        assertNull(context.firstValue["mandate_url"])
    }
}
