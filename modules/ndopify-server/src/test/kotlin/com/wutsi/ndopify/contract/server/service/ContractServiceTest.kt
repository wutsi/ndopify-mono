package com.wutsi.ndopify.contract.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.CreateContractParty
import com.wutsi.ndopify.contract.dto.CreateContractRequest
import com.wutsi.ndopify.contract.server.dao.ContractPartyRepository
import com.wutsi.ndopify.contract.server.dao.ContractRenewalRepository
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.domain.ContractPartyEntity
import com.wutsi.ndopify.contract.server.domain.ContractRenewalEntity
import com.wutsi.ndopify.contract.server.event.ContractRenewalReminderEvent
import com.wutsi.ndopify.contract.server.event.ContractRenewalStoppedEvent
import com.wutsi.ndopify.contract.server.event.ContractRenewedEvent
import com.wutsi.ndopify.contract.server.mail.ContractReminderMailet
import com.wutsi.ndopify.contract.server.mail.ContractRenewalMailet
import com.wutsi.ndopify.contract.server.mail.ContractSignatureMailet
import com.wutsi.ndopify.contract.server.mail.ContractSignedMailet
import com.wutsi.ndopify.contract.server.mail.ContractStopMailet
import com.wutsi.ndopify.contract.server.mapper.ContractMapper
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.party.server.service.PartyService
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.context.ApplicationEventPublisher
import org.springframework.transaction.support.TransactionCallback
import org.springframework.transaction.support.TransactionTemplate
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.util.Date
import java.util.Optional
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The terms set at send: the duration bound, the fee's currency and the contracts that can no longer change. */
class ContractServiceTest {
    private val dao = mock<ContractRepository>()
    private val partyDao = mock<ContractPartyRepository>()
    private val tenantService = mock<TenantService>()
    private val partyService = mock<PartyService>()
    private val numberGenerator = mock<ContractNumberGenerator>()
    private val signedMailet = mock<ContractSignedMailet>()
    private val renewalDao = mock<ContractRenewalRepository>()
    private val mandateStatus = mock<MandateStatusProvider>()
    private val renewalMailet = mock<ContractRenewalMailet>()
    private val stopMailet = mock<ContractStopMailet>()
    private val reminderMailet = mock<ContractReminderMailet>()
    private val eventPublisher = mock<ApplicationEventPublisher>()
    private val clock = mock<Clock>()
    private val tx = mock<TransactionTemplate>()
    private val service = ContractService(
        dao = dao,
        partyDao = partyDao,
        partyService = partyService,
        signerService = mock<ContractSignerService>(),
        tenantService = tenantService,
        numberGenerator = numberGenerator,
        signatureMailet = mock<ContractSignatureMailet>(),
        signedMailet = signedMailet,
        renewalDao = renewalDao,
        leaseDao = mock(),
        leaseRules = LeaseAgreementRules(),
        mapper = ContractMapper(),
        em = mock(),
        mandateStatus = mandateStatus,
        renewalMailet = renewalMailet,
        stopMailet = stopMailet,
        reminderMailet = reminderMailet,
        eventPublisher = eventPublisher,
        clock = clock,
        tx = tx,
        signatureTtlDays = 7,
    )

    private val now = Instant.parse("2026-12-24T00:00:00Z").toEpochMilli()

    private fun runsCallbacks() {
        doAnswer { invocation -> (invocation.arguments[0] as TransactionCallback<Boolean>).doInTransaction(mock()) }
            .whenever(tx).execute(any<TransactionCallback<Boolean>>())
        doReturn(now).whenever(clock).millis()
    }

    private fun signed(
        id: String = "c-1",
        validUntil: String = "2026-11-29T00:00:00Z",
        autoRenewal: Boolean = true,
        durationMonths: Int = 6,
    ) = ContractEntity(
        id = id,
        status = ContractStatus.SIGNED,
        durationMonths = durationMonths,
        autoRenewal = autoRenewal,
        validFrom = Date.from(Instant.parse("2026-05-29T00:00:00Z")),
        validUntil = Date.from(Instant.parse(validUntil)),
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
    fun `AC4 AC6 - renewalEnded is derived from the contract and its mandate`() {
        doReturn(true).whenever(mandateStatus).isEnded("c-1")
        assertTrue(service.isRenewalEnded(ContractEntity(id = "c-1", status = ContractStatus.SIGNED)))
        assertTrue(service.isRenewalEnded(ContractEntity(id = "c-1", status = ContractStatus.CANCELLED)))

        doReturn(false).whenever(mandateStatus).isEnded("c-1")
        assertFalse(service.isRenewalEnded(ContractEntity(id = "c-1", status = ContractStatus.SIGNED)))
        assertTrue(service.isRenewalEnded(ContractEntity(id = "c-1", status = ContractStatus.CANCELLED)))
    }

    @Test
    fun `AC1 - a signed contract with auto-renewal on renews anchored on its end date`() {
        runsCallbacks()
        doReturn(listOf("c-1")).whenever(dao).findIdsToRenew(eq(ContractStatus.SIGNED), any(), any())
        doReturn(signed()).whenever(dao).findByIdForUpdate("c-1")
        doReturn(false).whenever(mandateStatus).isEnded("c-1")

        assertEquals(1, service.renewDue())

        val renewal = argumentCaptor<ContractRenewalEntity>()
        verify(renewalDao).save(renewal.capture())
        assertEquals("c-1", renewal.firstValue.contractId)
        assertEquals(Date.from(Instant.parse("2026-11-29T00:00:00Z")), renewal.firstValue.renewedAt)
        assertEquals(Date.from(Instant.parse("2027-05-29T00:00:00Z")), renewal.firstValue.validUntil)
        val event = argumentCaptor<Any>()
        verify(eventPublisher).publishEvent(event.capture())
        val renewed = event.firstValue as ContractRenewedEvent
        assertEquals("c-1", renewed.contractId)
        assertEquals(renewal.firstValue.validUntil, renewed.validUntil)
    }

    @Test
    fun `AC2 - every elapsed term renews once, anchored on the previous end date`() {
        runsCallbacks()
        doReturn(listOf("c-1")).whenever(dao).findIdsToRenew(eq(ContractStatus.SIGNED), any(), any())
        doReturn(signed(validUntil = "2026-03-29T00:00:00Z")).whenever(dao).findByIdForUpdate("c-1")
        doReturn(false).whenever(mandateStatus).isEnded("c-1")

        assertEquals(1, service.renewDue())

        val renewals = argumentCaptor<ContractRenewalEntity>()
        verify(renewalDao, times(2)).save(renewals.capture())
        assertEquals(Date.from(Instant.parse("2026-03-29T00:00:00Z")), renewals.firstValue.renewedAt)
        assertEquals(Date.from(Instant.parse("2026-09-29T00:00:00Z")), renewals.firstValue.validUntil)
        assertEquals(Date.from(Instant.parse("2026-09-29T00:00:00Z")), renewals.secondValue.renewedAt)
        assertEquals(Date.from(Instant.parse("2027-03-29T00:00:00Z")), renewals.secondValue.validUntil)
        verify(eventPublisher, times(2)).publishEvent(any<Any>())
    }

    @Test
    fun `AC2 - a second run finds nothing left due`() {
        runsCallbacks()
        doReturn(emptyList<String>()).whenever(dao).findIdsToRenew(eq(ContractStatus.SIGNED), any(), any())

        assertEquals(0, service.renewDue())

        verify(renewalDao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `AC3 - a contract with auto-renewal off or no positive duration never renews`() {
        runsCallbacks()
        doReturn(listOf("c-1")).whenever(dao).findIdsToRenew(eq(ContractStatus.SIGNED), any(), any())

        doReturn(signed(autoRenewal = false)).whenever(dao).findByIdForUpdate("c-1")
        assertEquals(0, service.renewDue())

        doReturn(signed(durationMonths = 0)).whenever(dao).findByIdForUpdate("c-1")
        assertEquals(0, service.renewDue())

        verify(renewalDao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `AC4 - a closed or cancelled mandate never renews`() {
        runsCallbacks()
        doReturn(listOf("c-1")).whenever(dao).findIdsToRenew(eq(ContractStatus.SIGNED), any(), any())
        doReturn(signed()).whenever(dao).findByIdForUpdate("c-1")
        doReturn(true).whenever(mandateStatus).isEnded("c-1")

        assertEquals(0, service.renewDue())

        verify(renewalDao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `AC4 - a cancelled contract never renews`() {
        runsCallbacks()
        doReturn(listOf("c-1")).whenever(dao).findIdsToRenew(eq(ContractStatus.SIGNED), any(), any())
        doReturn(signed().copy(status = ContractStatus.CANCELLED)).whenever(dao).findByIdForUpdate("c-1")

        assertEquals(0, service.renewDue())

        verify(renewalDao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `expireDue - a renewable contract is left to the renewal job`() {
        runsCallbacks()
        doReturn(listOf("c-1")).whenever(dao).findIdsToExpire(any(), any(), any(), any())
        doReturn(signed()).whenever(dao).findByIdForUpdate("c-1")
        doReturn(false).whenever(mandateStatus).isEnded("c-1")

        assertEquals(0, service.expireDue())

        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `expireDue - a closed mandate's signed contract still expires at its end date`() {
        runsCallbacks()
        doReturn(listOf("c-1")).whenever(dao).findIdsToExpire(any(), any(), any(), any())
        doReturn(signed()).whenever(dao).findByIdForUpdate("c-1")
        doReturn(true).whenever(mandateStatus).isEnded("c-1")

        assertEquals(1, service.expireDue())

        verify(dao).save(signed().copy(status = ContractStatus.EXPIRED))
    }

    @Test
    fun `AC3 - expireDue - a contract with no positive duration still expires at its end date`() {
        runsCallbacks()
        doReturn(listOf("c-1")).whenever(dao).findIdsToExpire(any(), any(), any(), any())
        val contract = signed(durationMonths = 0)
        doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
        doReturn(false).whenever(mandateStatus).isEnded("c-1")

        assertEquals(1, service.expireDue())

        verify(dao).save(contract.copy(status = ContractStatus.EXPIRED))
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
    fun `AC5 - create stores auto-renewal, off by default`() {
        assertFalse(service.create(request(ContractType.SEARCH, commissionRate = 8.33)).autoRenewal)
        assertTrue(service.create(request(ContractType.SEARCH, commissionRate = 8.33).copy(autoRenewal = true)).autoRenewal)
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
    fun `set terms - applies the duration`() {
        val contract = ContractEntity(id = "c-1", status = ContractStatus.DRAFT, durationMonths = 6)
        doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
        doReturn(contract.copy(durationMonths = 3)).whenever(dao).save(any())

        val updated = service.setTerms("c-1", durationMonths = 3)

        assertEquals(3, updated.durationMonths)
    }

    @Test
    fun `set terms - a null value keeps the current duration`() {
        val contract = ContractEntity(id = "c-1", status = ContractStatus.DRAFT, durationMonths = 6)
        doReturn(contract).whenever(dao).findByIdForUpdate("c-1")

        val updated = service.setTerms("c-1")

        assertEquals(6, updated.durationMonths)
        verify(dao, never()).save(any())
    }

    @Test
    fun `set terms - refuses an out-of-range duration`() {
        doReturn(ContractEntity(id = "c-1", status = ContractStatus.DRAFT, durationMonths = 6))
            .whenever(dao).findByIdForUpdate("c-1")

        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, assertFailsWith<BadRequestException> {
            service.setTerms("c-1", durationMonths = 0)
        }.error.code)
        assertEquals("durationMonths", assertFailsWith<BadRequestException> {
            service.setTerms("c-1", durationMonths = 37)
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

    @Test
    fun `AC3 - auto-renewal is saved, a null keeps it and a signed contract refuses it`() {
        val draft = ContractEntity(id = "c-1", status = ContractStatus.PENDING_SIGNATURE, autoRenewal = false)
        doReturn(draft).whenever(dao).findByIdForUpdate("c-1")
        doReturn(draft.copy(autoRenewal = true)).whenever(dao).save(any())

        assertTrue(service.setTerms("c-1", autoRenewal = true).autoRenewal)

        val on = ContractEntity(id = "c-2", status = ContractStatus.DRAFT, autoRenewal = true)
        doReturn(on).whenever(dao).findByIdForUpdate("c-2")
        assertTrue(service.setTerms("c-2").autoRenewal)

        doReturn(ContractEntity(id = "c-3", status = ContractStatus.SIGNED, autoRenewal = false))
            .whenever(dao).findByIdForUpdate("c-3")
        assertFailsWith<ConflictException> { service.setTerms("c-3", autoRenewal = true) }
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
        verify(signedMailet, times(2)).send(any(), parties.capture(), any())
        assertEquals(listOf("cp-1", "cp-2"), parties.allValues.map { party -> party.id })
    }

    @Test
    fun `sendSignedContentEmails - skips a party with no address`() {
        doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
        doReturn(listOf(mandator, agentParty.copy(legalEmail = " "))).whenever(partyDao).findByContract(signedContract)

        assertEquals(1, service.sendSignedContentEmails("c-1", pdf))

        verify(signedMailet, times(1)).send(any(), any(), any())
    }

    @Test
    fun `sendSignedContentEmails - a failing party doesn't stop the others`() {
        doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
        doReturn(listOf(mandator, agentParty)).whenever(partyDao).findByContract(signedContract)
        doThrow(IllegalStateException("smtp down")).whenever(signedMailet)
            .send(any(), eq(mandator), any())

        assertEquals(1, service.sendSignedContentEmails("c-1", pdf))

        verify(signedMailet).send(any(), eq(agentParty), any())
    }

    @Test
    fun `sendSignedContentEmails - a contract that is no longer signed sends nothing`() {
        doReturn(Optional.of(signedContract.copy(status = ContractStatus.CANCELLED))).whenever(dao).findById("c-1")

        assertEquals(0, service.sendSignedContentEmails("c-1", pdf))

        verify(signedMailet, never()).send(any(), any(), any())
    }

    @Test
    fun `sendSignedContentEmails - the attachment is the stored PDF`() {
        doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
        doReturn(listOf(mandator)).whenever(partyDao).findByContract(signedContract)

        service.sendSignedContentEmails("c-1", pdf)

        val attachment = argumentCaptor<EmailAttachment>()
        verify(signedMailet).send(any(), any(), attachment.capture())
        assertEquals("contrat-MNDT-2026-000001.pdf", attachment.firstValue.name)
        assertEquals("application/pdf", attachment.firstValue.contentType)
        assertContentEquals(pdf, attachment.firstValue.content)
    }

    private val renewedAt = Date.from(Instant.parse("2026-11-29T00:00:00Z"))
    private val validUntil = Date.from(Instant.parse("2027-05-29T00:00:00Z"))

    @Test
    fun `AC7 - one customer copy per distinct signing address and one agent copy`() {
        val first = mandator.copy(signed = true)
        doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
        doReturn(listOf(first, agentParty, first.copy(id = "cp-3", legalEmail = "RAY@example.com")))
            .whenever(partyDao).findByContract(signedContract)
        doReturn(302L).whenever(mandateStatus).mandateId("c-1")

        assertEquals(2, service.sendRenewalEmails("c-1", renewedAt, validUntil))

        val customer = argumentCaptor<ContractPartyEntity>()
        verify(renewalMailet, times(1)).sendToCustomer(eq(signedContract), customer.capture(), eq(renewedAt), eq(validUntil))
        assertEquals("cp-1", customer.firstValue.id)
        verify(renewalMailet).sendToAgent(signedContract, agentParty, first, renewedAt, validUntil, 302L)
    }

    @Test
    fun `AC7 - a failing party doesn't stop the others`() {
        val first = mandator.copy(signed = true)
        val second = mandator.copy(id = "cp-3", legalEmail = "john@example.com", signed = true)
        doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
        doReturn(listOf(first, second, agentParty)).whenever(partyDao).findByContract(signedContract)
        doReturn(302L).whenever(mandateStatus).mandateId("c-1")
        doThrow(IllegalStateException("smtp down")).whenever(renewalMailet)
            .sendToCustomer(any(), eq(first), any(), any())

        assertEquals(2, service.sendRenewalEmails("c-1", renewedAt, validUntil))

        verify(renewalMailet).sendToCustomer(eq(signedContract), eq(second), eq(renewedAt), eq(validUntil))
        verify(renewalMailet).sendToAgent(eq(signedContract), eq(agentParty), eq(first), eq(renewedAt), eq(validUntil), eq(302L))
    }

    @Test
    fun `AC7 - a contract without an agent party sends no agent copy`() {
        val first = mandator.copy(signed = true)
        doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
        doReturn(listOf(first)).whenever(partyDao).findByContract(signedContract)
        doReturn(302L).whenever(mandateStatus).mandateId("c-1")

        assertEquals(1, service.sendRenewalEmails("c-1", renewedAt, validUntil))

        verify(renewalMailet, never()).sendToAgent(any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `AC7 - a contract without a mandate sends no agent copy`() {
        val first = mandator.copy(signed = true)
        doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
        doReturn(listOf(first, agentParty)).whenever(partyDao).findByContract(signedContract)
        doReturn(null).whenever(mandateStatus).mandateId("c-1")

        assertEquals(1, service.sendRenewalEmails("c-1", renewedAt, validUntil))

        verify(renewalMailet).sendToCustomer(eq(signedContract), eq(first), eq(renewedAt), eq(validUntil))
        verify(renewalMailet, never()).sendToAgent(any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `AC7 - a contract that is no longer signed sends nothing`() {
        doReturn(Optional.of(signedContract.copy(status = ContractStatus.CANCELLED))).whenever(dao).findById("c-1")

        assertEquals(0, service.sendRenewalEmails("c-1", renewedAt, validUntil))

        verify(renewalMailet, never()).sendToCustomer(any(), any(), any(), any())
        verify(renewalMailet, never()).sendToAgent(any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `AC1 AC2 - stopping turns auto-renewal off and leaves the term and dates untouched`() {
        val contract = signed(validUntil = "2027-03-28T00:00:00Z")
        doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
        doReturn(false).whenever(mandateStatus).isEnded("c-1")
        doReturn(now).whenever(clock).millis()

        val stopped = service.stopRenewal("c-1")

        assertFalse(stopped.autoRenewal)
        assertEquals(contract.validUntil, stopped.validUntil)
        assertEquals(contract.validFrom, stopped.validFrom)
        assertEquals(contract.status, stopped.status)
        val event = argumentCaptor<Any>()
        verify(eventPublisher).publishEvent(event.capture())
        val stoppedEvent = event.firstValue as ContractRenewalStoppedEvent
        assertEquals("c-1", stoppedEvent.contractId)
        assertNull(stoppedEvent.stoppedByContractPartyId)
    }

    @Test
    fun `AC2 - a customer stop names the contract party that stopped it`() {
        val contract = signed(validUntil = "2027-03-28T00:00:00Z")
        doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
        doReturn(false).whenever(mandateStatus).isEnded("c-1")
        doReturn(now).whenever(clock).millis()

        service.stopRenewal("c-1", "cp-1")

        val event = argumentCaptor<Any>()
        verify(eventPublisher).publishEvent(event.capture())
        assertEquals("cp-1", (event.firstValue as ContractRenewalStoppedEvent).stoppedByContractPartyId)
    }

    @Test
    fun `AC3 - a stop that cannot apply is refused and changes nothing`() {
        doReturn(now).whenever(clock).millis()
        val future = "2027-03-28T00:00:00Z"
        val refusals = listOf(
            signed(validUntil = future).copy(status = ContractStatus.PENDING_SIGNATURE),
            signed(validUntil = future, autoRenewal = false),
            signed(validUntil = future).copy(status = ContractStatus.CANCELLED),
            signed(validUntil = future).copy(status = ContractStatus.EXPIRED),
            signed(), // end date before now
        )
        for (contract in refusals) {
            doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
            val exception = assertFailsWith<ConflictException> { service.stopRenewal("c-1") }
            assertEquals(ErrorCode.CONTRACT_NOT_RENEWABLE, exception.error.code)
        }

        val ended = signed(validUntil = future)
        doReturn(ended).whenever(dao).findByIdForUpdate("c-1")
        doReturn(true).whenever(mandateStatus).isEnded("c-1")
        val exception = assertFailsWith<ConflictException> { service.stopRenewal("c-1") }
        assertEquals(ErrorCode.CONTRACT_NOT_RENEWABLE, exception.error.code)

        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `AC4 - an agent stop confirms to the customer and a customer stop notifies the agent`() {
        val contract = signed(validUntil = "2027-03-28T00:00:00Z")
        val customer = ContractPartyEntity(
            id = "cp-1", contract = contract, signatureRequired = true, signed = true,
            legalEmail = "ray.sponsible@gmail.com",
        )
        val agent = ContractPartyEntity(
            id = "cp-2", contract = contract, role = ContractPartyRole.AGENT,
            signatureRequired = false, legalEmail = "kim.possible@gmail.com",
        )
        doReturn(Optional.of(contract)).whenever(dao).findById("c-1")
        doReturn(listOf(customer, agent)).whenever(partyDao).findByContract(contract)
        doReturn(7L).whenever(mandateStatus).mandateId("c-1")

        assertEquals(1, service.sendRenewalStoppedEmails("c-1", null))
        verify(stopMailet).sendToCustomer(contract, customer)

        assertEquals(1, service.sendRenewalStoppedEmails("c-1", "cp-1"))
        verify(stopMailet).sendToAgent(contract, agent, customer, 7L)
    }

    @Test
    fun `AC4 - one party's failure does not stop the other copies`() {
        val contract = signed(validUntil = "2027-03-28T00:00:00Z")
        val first = ContractPartyEntity(
            id = "cp-1", contract = contract, signatureRequired = true, signed = true,
            legalEmail = "a@example.com",
        )
        val second = ContractPartyEntity(
            id = "cp-2", contract = contract, signatureRequired = true, signed = true,
            legalEmail = "b@example.com",
        )
        doReturn(Optional.of(contract)).whenever(dao).findById("c-1")
        doReturn(listOf(first, second)).whenever(partyDao).findByContract(contract)
        doThrow(IllegalStateException("smtp")).whenever(stopMailet).sendToCustomer(contract, first)

        assertEquals(1, service.sendRenewalStoppedEmails("c-1", null))

        verify(stopMailet).sendToCustomer(contract, second)
    }

    @Test
    fun `AC8 - a lease agreement without a mandate confirms the stop to its signing parties and sends no agent copy`() {
        val contract = signed(validUntil = "2027-03-28T00:00:00Z")
        val customer = ContractPartyEntity(
            id = "cp-1", contract = contract, signatureRequired = true, signed = true,
            legalEmail = "ray.sponsible@gmail.com",
        )
        val coSigner = ContractPartyEntity(
            id = "cp-3", contract = contract, signatureRequired = true, signed = true,
            legalEmail = "john@example.com",
        )
        val agent = ContractPartyEntity(
            id = "cp-2", contract = contract, role = ContractPartyRole.AGENT,
            signatureRequired = false, legalEmail = "kim.possible@gmail.com",
        )
        doReturn(Optional.of(contract)).whenever(dao).findById("c-1")
        doReturn(listOf(customer, coSigner, agent)).whenever(partyDao).findByContract(contract)
        doReturn(null).whenever(mandateStatus).mandateId("c-1")

        assertEquals(2, service.sendRenewalStoppedEmails("c-1", "cp-1"))

        verify(stopMailet).sendToCustomer(contract, customer)
        verify(stopMailet).sendToCustomer(contract, coSigner)
        verify(stopMailet, never()).sendToAgent(any(), any(), any(), any())
    }

    private fun signedFrom(validFrom: String, validUntil: String) = ContractEntity(
        id = "c-1",
        status = ContractStatus.SIGNED,
        durationMonths = 6,
        autoRenewal = true,
        validFrom = Date.from(Instant.parse(validFrom)),
        validUntil = Date.from(Instant.parse(validUntil)),
    )

    @Test
    fun `AC5 - a reminder is due 30 days before the end date, once per term`() {
        runsCallbacks()
        val contract = signedFrom("2026-06-24T00:00:00Z", "2027-01-15T00:00:00Z")
        doReturn(listOf("c-1")).whenever(dao).findIdsToRemind(eq(ContractStatus.SIGNED), any(), any(), any())
        doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
        doReturn(false).whenever(mandateStatus).isEnded("c-1")
        doReturn(emptyList<ContractRenewalEntity>()).whenever(renewalDao).findByContractIdOrderByRenewedAtAsc("c-1")
        doReturn(contract).whenever(dao).save(any())

        assertEquals(1, service.remindDue())

        verify(dao).save(contract.copy(renewalReminderFor = contract.validUntil))
        val event = argumentCaptor<Any>()
        verify(eventPublisher).publishEvent(event.capture())
        val reminder = event.firstValue as ContractRenewalReminderEvent
        assertEquals("c-1", reminder.contractId)
        assertEquals(1L, reminder.tenantId)
        assertEquals(contract.validUntil, reminder.validUntil)

        doReturn(contract.copy(renewalReminderFor = contract.validUntil)).whenever(dao).findByIdForUpdate("c-1")
        assertEquals(0, service.remindDue())
    }

    @Test
    fun `AC5 - no reminder before the threshold`() {
        runsCallbacks()
        val contract = signedFrom("2026-08-15T00:00:00Z", "2027-02-15T00:00:00Z")
        doReturn(listOf("c-1")).whenever(dao).findIdsToRemind(eq(ContractStatus.SIGNED), any(), any(), any())
        doReturn(contract).whenever(dao).findByIdForUpdate("c-1")

        assertEquals(0, service.remindDue())

        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `AC5 - a term shorter than 30 days reminds at the term start`() {
        runsCallbacks()
        val contract = signedFrom("2026-06-20T00:00:00Z", "2027-01-17T00:00:00Z")
        doReturn(listOf("c-1")).whenever(dao).findIdsToRemind(eq(ContractStatus.SIGNED), any(), any(), any())
        doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
        doReturn(false).whenever(mandateStatus).isEnded("c-1")
        doReturn(
            listOf(
                ContractRenewalEntity(
                    contractId = "c-1",
                    renewedAt = Date.from(Instant.parse("2026-12-20T00:00:00Z")),
                    validUntil = Date.from(Instant.parse("2027-01-17T00:00:00Z")),
                ),
            ),
        ).whenever(renewalDao).findByContractIdOrderByRenewedAtAsc("c-1")
        doReturn(contract).whenever(dao).save(any())

        assertEquals(1, service.remindDue()) // Term started 2026-12-20, 28 days: due at the term start

        // A 28-day term that only starts later today: not due until its term start
        val later = signedFrom("2026-06-20T00:00:00Z", "2027-01-21T00:00:00Z")
        doReturn(later).whenever(dao).findByIdForUpdate("c-1")
        doReturn(
            listOf(
                ContractRenewalEntity(
                    contractId = "c-1",
                    renewedAt = Date.from(Instant.parse("2026-12-24T12:00:00Z")),
                    validUntil = Date.from(Instant.parse("2027-01-21T00:00:00Z")),
                ),
            ),
        ).whenever(renewalDao).findByContractIdOrderByRenewedAtAsc("c-1")
        assertEquals(0, service.remindDue())
    }

    @Test
    fun `AC5 - a stopped, ended, cancelled or past contract gets no reminder`() {
        runsCallbacks()
        doReturn(listOf("c-1")).whenever(dao).findIdsToRemind(eq(ContractStatus.SIGNED), any(), any(), any())
        val future = "2027-01-15T00:00:00Z"
        val skipped = listOf(
            signedFrom("2026-06-24T00:00:00Z", future).copy(autoRenewal = false),
            signedFrom("2026-06-24T00:00:00Z", future).copy(status = ContractStatus.CANCELLED),
            signedFrom("2026-06-24T00:00:00Z", "2026-12-20T00:00:00Z"),
        )
        for (contract in skipped) {
            doReturn(contract).whenever(dao).findByIdForUpdate("c-1")
            assertEquals(0, service.remindDue())
        }
        val ended = signedFrom("2026-06-24T00:00:00Z", future)
        doReturn(ended).whenever(dao).findByIdForUpdate("c-1")
        doReturn(true).whenever(mandateStatus).isEnded("c-1")
        assertEquals(0, service.remindDue())

        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `AC5 - the reminder e-mails the customer and the agent once per party`() {
        val contract = signedFrom("2026-06-24T00:00:00Z", "2027-01-15T00:00:00Z")
        val first = ContractPartyEntity(
            id = "cp-1", contract = contract, signatureRequired = true, signed = true,
            legalEmail = "a@example.com",
        )
        val same = ContractPartyEntity(
            id = "cp-2", contract = contract, signatureRequired = true, signed = true,
            legalEmail = "A@example.com",
        )
        val agent = ContractPartyEntity(
            id = "cp-3", contract = contract, role = ContractPartyRole.AGENT,
            signatureRequired = false, legalEmail = "kim@example.com",
        )
        doReturn(Optional.of(contract)).whenever(dao).findById("c-1")
        doReturn(listOf(first, same, agent)).whenever(partyDao).findByContract(contract)
        doReturn(7L).whenever(mandateStatus).mandateId("c-1")

        assertEquals(2, service.sendRenewalReminderEmails("c-1", contract.validUntil!!))

        verify(reminderMailet).sendToCustomer(contract, first)
        verify(reminderMailet, never()).sendToCustomer(contract, same)
        verify(reminderMailet).sendToAgent(contract, agent, first, 7L)
    }

    @Test
    fun `AC5 - a contract stopped, renewed or cancelled since the reminder sends nothing`() {
        val contract = signedFrom("2026-06-24T00:00:00Z", "2027-01-15T00:00:00Z")
        doReturn(Optional.of(contract)).whenever(dao).findById("c-1")
        // The end date moved since the reminder committed (a renewal ran meanwhile)
        assertEquals(0, service.sendRenewalReminderEmails("c-1", Date.from(Instant.parse("2027-02-15T00:00:00Z"))))
        // The contract was stopped since the reminder committed
        doReturn(Optional.of(contract.copy(autoRenewal = false))).whenever(dao).findById("c-1")
        assertEquals(0, service.sendRenewalReminderEmails("c-1", contract.validUntil!!))
        verify(reminderMailet, never()).sendToCustomer(any(), any())
        verify(reminderMailet, never()).sendToAgent(any(), any(), any(), any())
    }

    @Test
    fun `AC5 - a lease agreement without a mandate sends no agent copy`() {
        val contract = signedFrom("2026-06-24T00:00:00Z", "2027-01-15T00:00:00Z")
        val customer = ContractPartyEntity(
            id = "cp-1", contract = contract, signatureRequired = true, signed = true,
            legalEmail = "a@example.com",
        )
        val agent = ContractPartyEntity(
            id = "cp-2", contract = contract, role = ContractPartyRole.AGENT,
            signatureRequired = false, legalEmail = "kim@example.com",
        )
        doReturn(Optional.of(contract)).whenever(dao).findById("c-1")
        doReturn(listOf(customer, agent)).whenever(partyDao).findByContract(contract)
        doReturn(null).whenever(mandateStatus).mandateId("c-1")

        assertEquals(1, service.sendRenewalReminderEmails("c-1", contract.validUntil!!))

        verify(reminderMailet).sendToCustomer(contract, customer)
        verify(reminderMailet, never()).sendToAgent(any(), any(), any(), any())
    }
}
