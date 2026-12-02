package com.wutsi.ndopify.contract.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.isNull
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.CreateContractParty
import com.wutsi.ndopify.contract.dto.CreateContractRequest
import com.wutsi.ndopify.contract.server.dao.ContractPartyRepository
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.domain.ContractPartyEntity
import com.wutsi.ndopify.contract.server.mail.ContractSignatureMailet
import com.wutsi.ndopify.contract.server.mail.ContractSignedMailet
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.party.server.service.PartyService
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.context.ApplicationEventPublisher
import org.springframework.transaction.support.TransactionTemplate
import java.math.BigDecimal
import java.time.Clock
import java.util.Optional
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** The terms set at send: the duration bound, the fee's currency and the contracts that can no longer change. */
class ContractServiceTest {
    private val dao = mock<ContractRepository>()
    private val partyDao = mock<ContractPartyRepository>()
    private val mandateDao = mock<MandateRepository>()
    private val agentService = mock<AgentService>()
    private val tenantService = mock<TenantService>()
    private val partyService = mock<PartyService>()
    private val numberGenerator = mock<ContractNumberGenerator>()
    private val signedMailet = mock<ContractSignedMailet>()
    private val service = ContractService(
        dao = dao,
        partyDao = partyDao,
        mandateDao = mandateDao,
        agentService = agentService,
        partyService = partyService,
        signerService = mock<ContractSignerService>(),
        tenantService = tenantService,
        numberGenerator = numberGenerator,
        signatureMailet = mock<ContractSignatureMailet>(),
        signedMailet = signedMailet,
        eventPublisher = mock<ApplicationEventPublisher>(),
        clock = mock<Clock>(),
        tx = mock<TransactionTemplate>(),
        signatureTtlDays = 7,
    )

    @BeforeTest
    fun setUp() {
        TenantContext.set(1L)
        doReturn(TenantEntity(id = 1L, currencyCode = "XAF")).whenever(tenantService).findById(1L)
        // create(): the saved contract is the one read back
        doAnswer { invocation -> invocation.arguments[0] }.whenever(dao).save(any())
        doReturn("MNDT-2026-000001").whenever(numberGenerator).generate(any(), any(), any(), any())
        doReturn(mock<PartyEntity>()).whenever(partyService).findById(any())
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    @Test
    fun `findAllByIds - returns the rows it has, ignoring the others`() {
        doReturn(listOf(ContractEntity(id = "c-1"), ContractEntity(id = "c-2")))
            .whenever(dao).findAllById(listOf("c-1", "c-2", "c-3"))

        assertEquals(listOf("c-1", "c-2"), service.findAllByIds(listOf("c-1", "c-2", "c-3")).map { it.id })
    }

    @Test
    fun `create - a rental keeps its decimal commission`() {
        val contract = service.create(request(ContractType.SEARCH, commissionRate = 8.33))

        assertEquals(BigDecimal("8.33"), contract.successCommissionRate)
    }

    @Test
    fun `create - a mandate contract needs a commission`() {
        for (type in listOf(ContractType.SEARCH, ContractType.SALE_SEARCH)) {
            val exception = assertFailsWith<BadRequestException> { service.create(request(type, commissionRate = null)) }

            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, exception.error.code)
            assertEquals("commissionRate", exception.error.parameter?.name)
        }
    }

    @Test
    fun `create - an out-of-range commission is 400`() {
        for (rate in listOf(0.0, 21.0)) {
            assertEquals("commissionRate", assertFailsWith<BadRequestException> {
                service.create(request(ContractType.SALE_SEARCH, commissionRate = rate))
            }.error.parameter?.name)
        }
        verify(dao, never()).save(any())
    }

    @Test
    fun `create - more than two decimals is 400`() {
        assertEquals("commissionRate", assertFailsWith<BadRequestException> {
            service.create(request(ContractType.SEARCH, commissionRate = 8.333))
        }.error.parameter?.name)
    }

    @Test
    fun `create - a lease agreement ignores the commission`() {
        val contract = service.create(request(ContractType.LEASE_AGREEMENT, commissionRate = 7.0))

        assertNull(contract.successCommissionRate)
    }

    @Test
    fun `set terms - a rental's commission`() {
        doReturn(ContractEntity(id = "c-2", status = ContractStatus.DRAFT, type = ContractType.SEARCH))
            .whenever(dao).findByIdForUpdate("c-2")

        assertEquals(BigDecimal("8.33"), service.setTerms("c-2", commissionRate = 8.33).successCommissionRate)
    }

    @Test
    fun `set terms - an out-of-range or over-precise commission is 400`() {
        doReturn(ContractEntity(id = "c-1", status = ContractStatus.DRAFT, type = ContractType.SALE_LISTING))
            .whenever(dao).findByIdForUpdate("c-1")

        for (rate in listOf(0.0, 21.0, 8.333)) {
            assertEquals("commissionRate", assertFailsWith<BadRequestException> {
                service.setTerms("c-1", commissionRate = rate)
            }.error.parameter?.name)
        }
    }

    private fun request(type: ContractType, commissionRate: Double?) = CreateContractRequest(
        type = type,
        durationMonths = 6,
        commissionRate = commissionRate,
        parties = listOf(
            CreateContractParty(
                partyId = 100L,
                legalName = "Ray Sponsible",
                legalEmail = "ray.sponsible@gmail.com",
                role = ContractPartyRole.MANDATOR,
            ),
        ),
    )

    @Test
    fun `set terms - applies the duration and the fee`() {
        val contract = ContractEntity(id = "c-1", status = ContractStatus.DRAFT, durationMonths = 6)
        doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
        doReturn(contract.copy(durationMonths = 3, visitFeeAmount = 5000, visitFeeCurrency = "XAF"))
            .whenever(dao).save(any())

        val updated = service.setTerms("c-1", durationMonths = 3, visitFee = Money(5000, "XAF"))

        assertEquals(3, updated.durationMonths)
        assertEquals(5000, updated.visitFeeAmount)
        assertEquals("XAF", updated.visitFeeCurrency)
    }

    @Test
    fun `set terms - a blank fee currency is the tenant's and nulls keep the current values`() {
        val contract = ContractEntity(id = "c-1", status = ContractStatus.DRAFT, durationMonths = 6)
        doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
        doReturn(contract.copy(visitFeeAmount = 5000, visitFeeCurrency = "XAF")).whenever(dao).save(any())

        val updated = service.setTerms("c-1", visitFee = Money(5000, ""))

        assertEquals(6, updated.durationMonths)
        assertEquals(5000, updated.visitFeeAmount)
        assertEquals("XAF", updated.visitFeeCurrency)
    }

    @Test
    fun `set terms - refuses an out-of-range duration, a negative fee or a foreign currency`() {
        doReturn(ContractEntity(id = "c-1", status = ContractStatus.DRAFT, durationMonths = 6))
            .whenever(dao).findByIdForUpdate("c-1")

        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, assertFailsWith<BadRequestException> {
            service.setTerms("c-1", durationMonths = 0)
        }.error.code)
        assertEquals("durationMonths", assertFailsWith<BadRequestException> {
            service.setTerms("c-1", durationMonths = 37)
        }.error.parameter?.name)
        assertEquals("visitFee.amount", assertFailsWith<BadRequestException> {
            service.setTerms("c-1", visitFee = Money(-1, "XAF"))
        }.error.parameter?.name)
        assertEquals("visitFee.currency", assertFailsWith<BadRequestException> {
            service.setTerms("c-1", visitFee = Money(1, "EUR"))
        }.error.parameter?.name)
        verify(dao, never()).save(any())
    }

    @Test
    fun `set terms - a signed, cancelled or expired contract is locked`() {
        for (status in listOf(ContractStatus.SIGNED, ContractStatus.CANCELLED, ContractStatus.EXPIRED)) {
            doReturn(ContractEntity(id = "c-1", status = status)).whenever(dao).findByIdForUpdate("c-1")

            assertFailsWith<ConflictException> { service.setTerms("c-1", durationMonths = 3) }
        }
        verify(dao, never()).save(any())
    }

    private val pdf = "%PDF-signed".toByteArray()
    private val signedContract = ContractEntity(
        id = "c-1",
        number = "MNDT-2026-000001",
        status = ContractStatus.SIGNED,
        signedContentUrl = "https://s.com/c-1.pdf",
    )
    private val mandator = ContractPartyEntity(
        id = "cp-1",
        contract = signedContract,
        role = ContractPartyRole.MANDATOR,
        legalName = "Ray Sponsible",
        legalEmail = "ray@example.com",
        signatureRequired = true,
    )
    private val agentParty = ContractPartyEntity(
        id = "cp-2",
        contract = signedContract,
        role = ContractPartyRole.AGENT,
        legalName = "Kim Possible",
        legalEmail = "kim@example.com",
        signatureRequired = false,
    )

    @Test
    fun `sendSignedContentEmails - one e-mail per distinct address`() {
        doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
        doReturn(listOf(mandator, agentParty, mandator.copy(id = "cp-3", legalEmail = "RAY@example.com")))
            .whenever(partyDao).findByContract(signedContract)

        assertEquals(2, service.sendSignedContentEmails("c-1", pdf))

        val parties = argumentCaptor<ContractPartyEntity>()
        verify(signedMailet, times(2)).send(any(), parties.capture(), any(), anyOrNull(), anyOrNull())
        assertEquals(listOf("cp-1", "cp-2"), parties.allValues.map { party -> party.id })
    }

    @Test
    fun `sendSignedContentEmails - skips a party with no address`() {
        doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
        doReturn(listOf(mandator, agentParty.copy(legalEmail = " "))).whenever(partyDao).findByContract(signedContract)

        assertEquals(1, service.sendSignedContentEmails("c-1", pdf))

        verify(signedMailet, times(1)).send(any(), any(), any(), anyOrNull(), anyOrNull())
    }

    @Test
    fun `sendSignedContentEmails - a mandate's signer joins its conversation, the agent keeps the platform copy`() {
        val mandate = MandateEntity(id = 7L, tenantId = 1L, agentId = 20L)
        val agent = AgentEntity(id = 20L, party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible"))
        doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
        doReturn(listOf(mandator, agentParty)).whenever(partyDao).findByContract(signedContract)
        doReturn(mandate).whenever(mandateDao).findByContractId("c-1")
        doReturn(agent).whenever(agentService).findByIdOrNull(20L)

        service.sendSignedContentEmails("c-1", pdf)

        verify(signedMailet).send(eq(signedContract), eq(mandator), any(), eq(agent), eq(mandate))
        verify(signedMailet).send(eq(signedContract), eq(agentParty), any(), isNull(), isNull())
    }

    @Test
    fun `sendSignedContentEmails - a failing party doesn't stop the others`() {
        doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
        doReturn(listOf(mandator, agentParty)).whenever(partyDao).findByContract(signedContract)
        doThrow(IllegalStateException("smtp down")).whenever(signedMailet)
            .send(any(), eq(mandator), any(), anyOrNull(), anyOrNull())

        assertEquals(1, service.sendSignedContentEmails("c-1", pdf))

        verify(signedMailet).send(any(), eq(agentParty), any(), anyOrNull(), anyOrNull())
    }

    @Test
    fun `sendSignedContentEmails - a contract that is no longer signed sends nothing`() {
        doReturn(Optional.of(signedContract.copy(status = ContractStatus.CANCELLED))).whenever(dao).findById("c-1")

        assertEquals(0, service.sendSignedContentEmails("c-1", pdf))

        verify(signedMailet, never()).send(any(), any(), any(), anyOrNull(), anyOrNull())
    }

    @Test
    fun `sendSignedContentEmails - the attachment is the stored PDF`() {
        doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
        doReturn(listOf(mandator)).whenever(partyDao).findByContract(signedContract)

        service.sendSignedContentEmails("c-1", pdf)

        val attachment = argumentCaptor<EmailAttachment>()
        verify(signedMailet).send(any(), any(), attachment.capture(), anyOrNull(), anyOrNull())
        assertEquals("contrat-MNDT-2026-000001.pdf", attachment.firstValue.name)
        assertEquals("application/pdf", attachment.firstValue.contentType)
        assertContentEquals(pdf, attachment.firstValue.content)
    }
}
