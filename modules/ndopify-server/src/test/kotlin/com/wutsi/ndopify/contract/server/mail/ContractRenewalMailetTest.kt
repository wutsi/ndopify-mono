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

class ContractRenewalMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val mailProvider = mock<MandateMailProvider>()
    private val mailet = ContractRenewalMailet(tenantService, mailService, mailBodyResolver, mailProvider)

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
        number = "MNDT-2026-000302",
        type = ContractType.SEARCH,
        autoRenewal = true,
        validUntil = Date.from(Instant.parse("2027-05-29T00:00:00Z")),
    )
    private val contractParty = ContractPartyEntity(
        id = "cp-1",
        contract = contract,
        role = ContractPartyRole.MANDATOR,
        legalName = "Carine Mbarga",
        legalEmail = "c.mbarga@example.com",
        signatureRequired = true,
    )
    private val agentParty = ContractPartyEntity(
        id = "cp-2",
        contract = contract,
        role = ContractPartyRole.AGENT,
        legalName = "Serge Ngono",
        legalEmail = "serge@example.com",
        signatureRequired = false,
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim@example.com"),
        whatsappNumber = "+237699000001",
    )
    private val renewedAt = Date.from(Instant.parse("2026-11-29T00:00:00Z"))
    private val validUntil = Date.from(Instant.parse("2027-05-29T00:00:00Z"))

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn("<html>renewal</html>").whenever(mailBodyResolver).resolve(any(), any())
    }

    @Test
    fun `customer copy carries the agent voice and the contract link`() {
        doReturn(MandateMail(agent, " · mandat 302")).whenever(mailProvider).of("c-1")

        mailet.sendToCustomer(contract, contractParty, renewedAt, validUntil)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/renewal_customer.mjml"), context.capture())
        assertEquals("Mandat de recherche", context.firstValue["contract_type"])
        assertEquals("MNDT-2026-000302", context.firstValue["contract_number"])
        assertEquals("29/11/2026", context.firstValue["renewed_at"])
        assertEquals("29/05/2027", context.firstValue["valid_until"])
        assertEquals("https://sign.ndopify.com/contracts/cp-1", context.firstValue["contract_url"])
        assertEquals("Kim Possible", context.firstValue["agent_full_name"])
        assertEquals("Carine Mbarga", context.firstValue["recipient_name"])

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("c.mbarga@example.com", email.firstValue.recipient.email)
        assertEquals("Carine Mbarga", email.firstValue.recipient.displayName)
        assertEquals("Votre contrat MNDT-2026-000302 a été renouvelé · mandat 302", email.firstValue.subject)
        assertEquals("Kim Possible", email.firstValue.sender?.displayName)
    }

    @Test
    fun `customer copy without a mandate keeps the platform subject and no sender`() {
        doReturn(null).whenever(mailProvider).of("c-1")

        mailet.sendToCustomer(contract, contractParty, renewedAt, validUntil)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/renewal_customer.mjml"), context.capture())
        assertNull(context.firstValue["agent_full_name"])
        assertEquals("https://sign.ndopify.com/contracts/cp-1", context.firstValue["contract_url"])

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Votre contrat MNDT-2026-000302 a été renouvelé", email.firstValue.subject)
        assertNull(email.firstValue.sender)
    }

    @Test
    fun `a tenant without portal URLs has no contract link`() {
        doReturn(tenant.copy(eSignaturePortalUrl = null)).whenever(tenantService).findById(1L)
        doReturn(MandateMail(agent, " · mandat 302")).whenever(mailProvider).of("c-1")

        mailet.sendToCustomer(contract, contractParty, renewedAt, validUntil)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/renewal_customer.mjml"), context.capture())
        assertNull(context.firstValue["contract_url"])
    }

    @Test
    fun `agent copy carries the mandate link and platform voice`() {
        doReturn(MandateMail(agent, " · mandat 302")).whenever(mailProvider).of("c-1")

        mailet.sendToAgent(contract, agentParty, contractParty, renewedAt, validUntil, 302L)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/renewal_agent.mjml"), context.capture())
        assertEquals("Serge Ngono", context.firstValue["recipient_name"])
        assertEquals("Carine Mbarga", context.firstValue["customer_name"])
        assertEquals("Mandat de recherche", context.firstValue["contract_type"])
        assertEquals("MNDT-2026-000302", context.firstValue["contract_number"])
        assertEquals("29/11/2026", context.firstValue["renewed_at"])
        assertEquals("29/05/2027", context.firstValue["valid_until"])
        assertEquals("https://app.ndopify.com/mandates/302#terms-title", context.firstValue["mandate_url"])

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("serge@example.com", email.firstValue.recipient.email)
        assertEquals("Serge Ngono", email.firstValue.recipient.displayName)
        assertEquals("Ndopify: Le contrat MNDT-2026-000302 a été renouvelé · mandat 302", email.firstValue.subject)
        assertNull(email.firstValue.sender)
    }

    @Test
    fun `agent copy without a mandate has no link and no customer`() {
        doReturn(null).whenever(mailProvider).of("c-1")

        mailet.sendToAgent(contract, agentParty, null, renewedAt, validUntil, null)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/renewal_agent.mjml"), context.capture())
        assertNull(context.firstValue["mandate_url"])
        assertNull(context.firstValue["customer_name"])

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Ndopify: Le contrat MNDT-2026-000302 a été renouvelé", email.firstValue.subject)
    }

    @Test
    fun `a lease agreement is named Contrat de bail`() {
        doReturn(null).whenever(mailProvider).of("c-1")

        mailet.sendToCustomer(contract.copy(type = ContractType.LEASE_AGREEMENT), contractParty, renewedAt, validUntil)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/renewal_customer.mjml"), context.capture())
        assertEquals("Contrat de bail", context.firstValue["contract_type"])
    }
}
