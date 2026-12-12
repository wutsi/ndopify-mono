package com.wutsi.ndopify.contract.server.mail

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.domain.ContractPartyEntity
import com.wutsi.ndopify.contract.server.service.ContractConversation
import com.wutsi.ndopify.contract.server.service.MandateMail
import com.wutsi.ndopify.contract.server.service.MandateMailProvider
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.EmailAttachment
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

class ContractSignedMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val mailProvider = mock<MandateMailProvider>()
    private val mailet = ContractSignedMailet(tenantService, mailService, mailBodyResolver, mailProvider)

    private val tenant = TenantEntity(id = 1L, name = "Ndopify", logoUrl = "https://cdn.ndopify.com/logo.png")
    private val contract = ContractEntity(
        id = "c-1",
        tenantId = 1L,
        number = "MNDT-2026-000001",
        type = ContractType.LEASE_AGREEMENT,
        signedAt = Date.from(Instant.parse("2026-10-18T13:32:00Z")),
        validFrom = Date.from(Instant.parse("2026-10-18T13:32:00Z")),
        validUntil = Date.from(Instant.parse("2027-10-18T13:32:00Z")),
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim@example.com"),
        whatsappNumber = "+237699000001",
    )
    private val party = ContractPartyEntity(
        id = "cp-1",
        contract = contract,
        legalName = "Ray Sponsible",
        legalEmail = "ray@example.com",
    )
    private val conversation = ContractConversation(
        subject = "Votre recherche : appartement à Yaounde · mandat 7",
        messageId = "mandate-1-7-abc@wutsi.com",
        inReplyTo = "mandate-1-7@wutsi.com",
        references = listOf("mandate-1-7@wutsi.com"),
    )
    private val attachment = EmailAttachment(
        name = "contrat-MNDT-2026-000001.pdf",
        content = "%PDF-signed".toByteArray(),
        contentType = "application/pdf",
    )

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn("<html>signed</html>").whenever(mailBodyResolver).resolve(any(), any())
    }

    @Test
    fun `the platform copy carries the attachment and the platform subject`() {
        mailet.send(contract, party, attachment)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("ray@example.com", email.firstValue.recipient.email)
        assertEquals("Ndopify: Votre contrat MNDT-2026-000001 signé", email.firstValue.subject)
        assertEquals(listOf(attachment), email.firstValue.attachments)
        assertNull(email.firstValue.messageId)
        assertNull(email.firstValue.inReplyTo)
        assertEquals(emptyList<String>(), email.firstValue.references)
        assertNull(email.firstValue.sender)
    }

    @Test
    fun `a mandate's customer copy joins its conversation in the agent's voice`() {
        doReturn(MandateMail(agent, conversation)).whenever(mailProvider).of("c-1")

        mailet.send(contract, party, attachment)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Votre recherche : appartement à Yaounde · mandat 7", email.firstValue.subject)
        assertEquals("mandate-1-7-abc@wutsi.com", email.firstValue.messageId)
        assertEquals("mandate-1-7@wutsi.com", email.firstValue.inReplyTo)
        assertEquals(listOf("mandate-1-7@wutsi.com"), email.firstValue.references)
        assertEquals("Kim Possible", email.firstValue.sender?.displayName)
        assertEquals(listOf(attachment), email.firstValue.attachments)
    }

    @Test
    fun `the agent party keeps the platform copy`() {
        doReturn(MandateMail(agent, conversation)).whenever(mailProvider).of("c-1")

        mailet.send(contract, party.copy(signatureRequired = false), attachment)

        verify(mailProvider, never()).of(any())
        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Ndopify: Votre contrat MNDT-2026-000001 signé", email.firstValue.subject)
        assertNull(email.firstValue.sender)
    }

    @Test
    fun `the template context carries the formatted dates and the shared type label`() {
        mailet.send(contract, party, attachment)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/signed.mjml"), context.capture())
        assertEquals(
            mapOf(
                "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
                "tenant_name" to "Ndopify",
                "recipient_name" to "Ray Sponsible",
                "contract_type" to "Contrat de bail",
                "contract_number" to "MNDT-2026-000001",
                "signed_at" to "18/10/2026",
                "valid_from" to "18/10/2026",
                "valid_until" to "18/10/2027",
            ),
            context.firstValue,
        )
    }

    @Test
    fun `the first conversation e-mail records the relay's id`() {
        doReturn(MandateMail(agent, conversation.copy(messageId = "mandate-1-7@wutsi.com", inReplyTo = null, references = emptyList())))
            .whenever(mailProvider).of("c-1")
        doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())

        mailet.send(contract, party, attachment)

        verify(mailProvider).recordRoot("c-1", "0101-abc@email.amazonses.com")
    }

    @Test
    fun `a lease never opens a conversation`() {
        mailet.send(contract, party, attachment)

        verify(mailProvider, never()).recordRoot(any(), anyOrNull())
        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Ndopify: Votre contrat MNDT-2026-000001 signé", email.firstValue.subject)
    }
}
