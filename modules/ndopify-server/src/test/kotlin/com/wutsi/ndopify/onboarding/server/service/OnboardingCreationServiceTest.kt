package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.inOrder
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.dto.CreateCustomerRequest
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.mandate.server.service.OnboardedMandate
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingRules
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class OnboardingCreationServiceTest {
    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        countryCode = "CM",
        currencyCode = "XAF",
        currencySymbol = "FCFA",
        locales = listOf("fr-CM"),
        numberFormat = "#,##0",
        monetaryFormat = "#,##0 FCFA",
        dateFormat = "dd MMM yyyy",
        timeFormat = "HH:mm",
        timeZone = "Africa/Douala",
        partnerCentralUrl = "https://npc.example",
    )
    private val agent = AgentEntity(
        id = 7L,
        cityId = 10L,
        party = PartyEntity(id = 70L, kycStatus = KycStatus.VERIFIED),
    )
    private val clock: Clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)

    private val draftDao = mock<OnboardingDraftRepository>()
    private val customerService = mock<CustomerService>()
    private val mandateService = mock<MandateService>()
    private val listingService = mock<ListingService>()
    private val service = OnboardingCreationService(
        customerService,
        mandateService,
        listingService,
        draftDao,
        clock,
    )

    @Test
    fun `AC7 - create locks the draft, finds or creates the customer, saves the active mandate and draft listing and deletes the draft`() {
        val draft = draft()
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        val listing = ListingEntity(id = 11L)
        doReturn(draft).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doReturn(listing).whenever(listingService).createForOnboarded(mandate, 2)

        val created = service.create(agent, tenant, DRAFT_ID, "TELEGRAM")

        assertEquals(OnboardingCreationService.Created(customer, mandate, listing), created)

        val customerRequest = argumentCaptor<CreateCustomerRequest>()
        verify(customerService).findOrCreate(customerRequest.capture())
        assertEquals(
            CreateCustomerRequest(
                firstName = "Étienne",
                lastName = "Nkoulou",
                email = "etienne.nkoulou@exemple.test",
                whatsappNumber = "+237690000042",
            ),
            customerRequest.firstValue,
        )

        val mandateRequest = argumentCaptor<OnboardedMandate>()
        val mandateNow = argumentCaptor<Date>()
        verify(mandateService).createOnboarded(mandateRequest.capture(), mandateNow.capture())
        assertEquals(Date(clock.millis()), mandateNow.firstValue)
        assertEquals(
            OnboardedMandate(
                agentId = 7L,
                customerId = 5L,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                listingType = ListingType.RENTAL,
                cityId = 10L,
                neighborhoodIds = listOf(100L),
                propertyType = PropertyType.APARTMENT,
                rooms = "3",
                area = 120,
                price = 150_000L,
                currencyCode = "XAF",
                securityDeposit = 2,
                advanceRent = 1,
                leaseTerm = 12,
                availableFrom = LocalDate.of(2027, 1, 15),
                attestationText = OnboardingCopy.ATTESTATION,
                attestationSource = "TELEGRAM",
            ),
            mandateRequest.firstValue,
        )
        assertEquals(PropertyCategory.RESIDENTIAL, OnboardingRules.category(PropertyType.APARTMENT))
        verify(listingService).createForOnboarded(mandate, 2)
        verify(draftDao).deleteById(DRAFT_ID)

        val order = inOrder(draftDao, customerService, mandateService, listingService)
        order.verify(draftDao).findByIdForUpdate(DRAFT_ID)
        order.verify(customerService).findOrCreate(any())
        order.verify(mandateService).createOnboarded(any(), any())
        order.verify(listingService).createForOnboarded(mandate, 2)
        order.verify(draftDao).deleteById(DRAFT_ID)
        verifyNoMoreInteractions(draftDao, customerService, mandateService, listingService)
    }

    @Test
    fun `AC6 - create saves a SALE mandate with NONE periodicity and no rental terms and its DRAFT sale listing`() {
        val draft = draft().copy(listingType = ListingType.SALE)
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        val listing = ListingEntity(id = 11L)
        doReturn(draft).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doReturn(listing).whenever(listingService).createForOnboarded(mandate, 2)

        val created = service.create(agent, tenant, DRAFT_ID, "TELEGRAM")

        assertEquals(OnboardingCreationService.Created(customer, mandate, listing), created)

        val customerRequest = argumentCaptor<CreateCustomerRequest>()
        verify(customerService).findOrCreate(customerRequest.capture())
        assertEquals(
            CreateCustomerRequest(
                firstName = "Étienne",
                lastName = "Nkoulou",
                email = "etienne.nkoulou@exemple.test",
                whatsappNumber = "+237690000042",
            ),
            customerRequest.firstValue,
        )

        val mandateRequest = argumentCaptor<OnboardedMandate>()
        val mandateNow = argumentCaptor<Date>()
        verify(mandateService).createOnboarded(mandateRequest.capture(), mandateNow.capture())
        assertEquals(Date(clock.millis()), mandateNow.firstValue)
        assertEquals(
            OnboardedMandate(
                agentId = 7L,
                customerId = 5L,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                listingType = ListingType.SALE,
                cityId = 10L,
                neighborhoodIds = listOf(100L),
                propertyType = PropertyType.APARTMENT,
                rooms = "3",
                area = 120,
                price = 150_000L,
                currencyCode = "XAF",
                securityDeposit = null,
                advanceRent = null,
                leaseTerm = null,
                availableFrom = null,
                attestationText = OnboardingCopy.ATTESTATION,
                attestationSource = "TELEGRAM",
            ),
            mandateRequest.firstValue,
        )
        verify(listingService).createForOnboarded(mandate, 2)
        verify(draftDao).deleteById(DRAFT_ID)

        val order = inOrder(draftDao, customerService, mandateService, listingService)
        order.verify(draftDao).findByIdForUpdate(DRAFT_ID)
        order.verify(customerService).findOrCreate(any())
        order.verify(mandateService).createOnboarded(any(), any())
        order.verify(listingService).createForOnboarded(mandate, 2)
        order.verify(draftDao).deleteById(DRAFT_ID)
        verifyNoMoreInteractions(draftDao, customerService, mandateService, listingService)
    }

    @Test
    fun `AC6 - a sale listing failure propagates and keeps the draft`() {
        val draft = draft().copy(listingType = ListingType.SALE)
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        doReturn(draft).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doThrow(IllegalStateException("boom")).whenever(listingService).createForOnboarded(mandate, 2)

        val exception = assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM")
        }

        assertEquals("boom", exception.message)
        verify(draftDao).findByIdForUpdate(DRAFT_ID)
        verify(customerService).findOrCreate(any())
        verify(mandateService).createOnboarded(any(), any())
        verify(listingService).createForOnboarded(mandate, 2)
        verify(draftDao, never()).deleteById(any())
    }

    @Test
    fun `AC7 - a listing failure propagates and does not delete the draft`() {
        val draft = draft()
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        doReturn(draft).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doThrow(IllegalStateException("boom")).whenever(listingService).createForOnboarded(mandate, 2)

        val exception = assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM")
        }

        assertEquals("boom", exception.message)
        verify(draftDao).findByIdForUpdate(DRAFT_ID)
        verify(customerService).findOrCreate(any())
        verify(mandateService).createOnboarded(any(), any())
        verify(listingService).createForOnboarded(mandate, 2)
        verify(draftDao, never()).deleteById(any())
    }

    @Test
    fun `AC7 - a missing or already confirmed draft creates nothing`() {
        doReturn(null).whenever(draftDao).findByIdForUpdate(DRAFT_ID)

        val missing = assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM")
        }
        assertEquals("draft already confirmed", missing.message)

        doReturn(draft().copy(step = OnboardingStep.DEPOSIT)).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM")
        }

        doReturn(draft().copy(editing = true)).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM")
        }

        verify(draftDao, never()).deleteById(any())
        verifyNoInteractions(customerService, mandateService, listingService)
    }

    @Test
    fun `AC7 - create refuses an agent no longer KYC-verified without creating or deleting the draft`() {
        doReturn(draft()).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        val unverified = agent.copy(party = agent.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION))

        val exception = assertFailsWith<IllegalStateException> {
            service.create(unverified, tenant, DRAFT_ID, "TELEGRAM")
        }

        assertEquals("agent is not KYC-verified", exception.message)
        verify(draftDao).findByIdForUpdate(DRAFT_ID)
        verify(draftDao, never()).deleteById(any())
        verifyNoInteractions(customerService, mandateService, listingService)
    }

    @Test
    fun `AC7 - create refuses a draft that belongs to another agent`() {
        doReturn(draft()).whenever(draftDao).findByIdForUpdate(DRAFT_ID)

        val exception = assertFailsWith<IllegalStateException> {
            service.create(agent.copy(id = 8L), tenant, DRAFT_ID, "TELEGRAM")
        }

        assertEquals("draft belongs to another agent", exception.message)
        verify(draftDao).findByIdForUpdate(DRAFT_ID)
        verify(draftDao, never()).deleteById(any())
        verifyNoInteractions(customerService, mandateService, listingService)
    }

    private fun draft() = OnboardingDraftEntity(
        id = DRAFT_ID,
        agentId = 7L,
        step = OnboardingStep.RECAP,
        editing = false,
        propertyType = PropertyType.APARTMENT,
        cityId = 10L,
        neighborhoodId = 100L,
        rooms = "3",
        bathrooms = 2,
        area = 120,
        price = 150_000L,
        securityDeposit = 2,
        advanceRent = 1,
        leaseTerm = 12,
        availableFrom = LocalDate.of(2027, 1, 15),
        ownerFirstName = "Étienne",
        ownerLastName = "Nkoulou",
        ownerEmail = "etienne.nkoulou@exemple.test",
        ownerWhatsapp = "+237690000042",
        createdAt = Date(0),
        modifiedAt = Date(0),
    )

    companion object {
        private const val DRAFT_ID = 42L
    }
}
