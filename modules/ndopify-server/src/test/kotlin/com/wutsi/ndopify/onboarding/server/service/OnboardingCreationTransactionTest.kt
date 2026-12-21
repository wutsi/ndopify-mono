package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.inOrder
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.dto.CreateCustomerRequest
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.mandate.server.service.OnboardedMandate
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftPhotoRepository
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPhotoEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import org.mockito.Mockito.verifyNoInteractions
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingCreationTransactionTest {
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
    private val draftPhotoDao = mock<OnboardingDraftPhotoRepository>()
    private val customerService = mock<CustomerService>()
    private val mandateService = mock<MandateService>()
    private val listingService = mock<ListingService>()
    private val listingImageService = mock<ListingImageService>()
    private val service = OnboardingCreationTransaction(
        draftDao,
        draftPhotoDao,
        customerService,
        mandateService,
        listingService,
        listingImageService,
        clock,
    )

    @Test
    fun `AC5 - confirmation locks the draft, re-checks the ordered photo set, creates customer mandate and listing, records the images and deletes the draft photos and draft`() {
        val draft = draft()
        val photos = listOf(
            photo(1L, "onboarding/drafts/$DRAFT_ID/first.png", "image/png"),
            photo(2L, "onboarding/drafts/$DRAFT_ID/second.jpg", "image/jpeg"),
        )
        val prepared = listOf(
            ListingImageService.PreparedImage(
                photos[0].path,
                "listings/onboarded/first.png",
                "https://cdn.example.com/listings/onboarded/first.png",
                "image/png",
            ),
            ListingImageService.PreparedImage(
                photos[1].path,
                "listings/onboarded/second.jpg",
                "https://cdn.example.com/listings/onboarded/second.jpg",
                "image/jpeg",
            ),
        )
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        val listing = ListingEntity(id = 11L)
        doReturn(draft).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(photos).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doReturn(listing).whenever(listingService).createForOnboarded(mandate, 2)

        val created = service.create(agent, tenant, DRAFT_ID, "TELEGRAM", prepared)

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
        verify(listingService).createForOnboarded(mandate, 2)
        verify(listingImageService).recordForOnboarded(11L, prepared)
        verify(draftPhotoDao).deleteByDraftId(DRAFT_ID)
        verify(draftDao).deleteById(DRAFT_ID)

        val order = inOrder(draftDao, draftPhotoDao, customerService, mandateService, listingService, listingImageService)
        order.verify(draftDao).findByIdForUpdate(DRAFT_ID)
        order.verify(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        order.verify(customerService).findOrCreate(any())
        order.verify(mandateService).createOnboarded(any(), any())
        order.verify(listingService).createForOnboarded(mandate, 2)
        order.verify(listingImageService).recordForOnboarded(11L, prepared)
        order.verify(draftPhotoDao).deleteByDraftId(DRAFT_ID)
        order.verify(draftDao).deleteById(DRAFT_ID)
    }

    @Test
    fun `AC6 - create saves a SALE mandate with NONE periodicity and no rental terms and its DRAFT sale listing`() {
        val draft = draft().copy(listingType = ListingType.SALE)
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        val listing = ListingEntity(id = 11L)
        doReturn(draft).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doReturn(listing).whenever(listingService).createForOnboarded(mandate, 2)

        val created = service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())

        assertEquals(OnboardingCreationService.Created(customer, mandate, listing), created)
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
        verify(listingImageService).recordForOnboarded(11L, emptyList())
        verify(draftPhotoDao).deleteByDraftId(DRAFT_ID)
        verify(draftDao).deleteById(DRAFT_ID)
    }

    @Test
    fun `AC4 - confirmation stores the chosen commercial category instead of deriving it from the type`() {
        val rental = draft().copy(
            listingType = ListingType.RENTAL,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.OFFICE,
        )
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        val listing = ListingEntity(id = 11L)
        doReturn(rental).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doReturn(listing).whenever(listingService).createForOnboarded(mandate, 2)

        service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())

        val sale = draft().copy(
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.BUILDING,
        )
        doReturn(sale).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doReturn(listing).whenever(listingService).createForOnboarded(mandate, 2)

        service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())

        val mandates = argumentCaptor<OnboardedMandate>()
        verify(mandateService, times(2)).createOnboarded(mandates.capture(), any())
        assertEquals(PropertyCategory.COMMERCIAL, mandates.firstValue.propertyCategory)
        assertEquals(PropertyType.OFFICE, mandates.firstValue.propertyType)
        assertEquals(PropertyCategory.COMMERCIAL, mandates.secondValue.propertyCategory)
        assertEquals(PropertyType.BUILDING, mandates.secondValue.propertyType)
        assertEquals(ListingType.SALE, mandates.secondValue.listingType)
    }

    @Test
    fun `AC4 - a draft missing a category or with a mismatched type for its transaction creates nothing and keeps the draft`() {
        val invalids = listOf(
            draft().copy(propertyCategory = null),
            draft().copy(propertyCategory = PropertyCategory.RESIDENTIAL, propertyType = PropertyType.LAND),
            draft().copy(propertyCategory = PropertyCategory.COMMERCIAL, propertyType = PropertyType.APARTMENT),
            draft().copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = PropertyType.BUILDING,
            ),
            draft().copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = PropertyType.ROOM,
            ),
        )
        for (invalid in invalids) {
            doReturn(invalid).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
            doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)

            val exception = assertFailsWith<IllegalStateException> {
                service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())
            }

            assertEquals("draft property category is invalid", exception.message)
        }
        verifyNoInteractions(customerService, mandateService, listingService, listingImageService)
        verify(draftPhotoDao, never()).deleteByDraftId(any())
        verify(draftDao, never()).deleteById(any())
    }

    @Test
    fun `AC6 - create passes 5 et + rooms, bathrooms and area to the mandate and listing`() {
        val draft = draft().copy(rooms = "5+", bathrooms = 4, area = 130)
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        val listing = ListingEntity(id = 11L)
        doReturn(draft).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doReturn(listing).whenever(listingService).createForOnboarded(mandate, 4)

        val created = service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())

        assertEquals(OnboardingCreationService.Created(customer, mandate, listing), created)
        val mandateRequest = argumentCaptor<OnboardedMandate>()
        verify(mandateService).createOnboarded(mandateRequest.capture(), any())
        assertEquals("5+", mandateRequest.firstValue.rooms)
        assertEquals(130, mandateRequest.firstValue.area)
        verify(listingService).createForOnboarded(mandate, 4)
        verify(listingImageService).recordForOnboarded(11L, emptyList())
    }

    @Test
    fun `AC6 - a sale listing failure propagates and keeps the draft`() {
        val draft = draft().copy(listingType = ListingType.SALE)
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        doReturn(draft).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doThrow(IllegalStateException("boom")).whenever(listingService).createForOnboarded(mandate, 2)

        val exception = assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())
        }

        assertEquals("boom", exception.message)
        verify(customerService).findOrCreate(any())
        verify(mandateService).createOnboarded(any(), any())
        verify(listingService).createForOnboarded(mandate, 2)
        verify(listingImageService, never()).recordForOnboarded(any(), any())
        verify(draftPhotoDao, never()).deleteByDraftId(any())
        verify(draftDao, never()).deleteById(any())
    }

    @Test
    fun `AC7 - a listing failure propagates and does not delete the draft`() {
        val draft = draft()
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        doReturn(draft).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doThrow(IllegalStateException("boom")).whenever(listingService).createForOnboarded(mandate, 2)

        val exception = assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())
        }

        assertEquals("boom", exception.message)
        verify(draftPhotoDao, never()).deleteByDraftId(any())
        verify(draftDao, never()).deleteById(any())
    }

    @Test
    fun `AC7 - a missing or already confirmed draft creates nothing`() {
        doReturn(null).whenever(draftDao).findByIdForUpdate(DRAFT_ID)

        val missing = assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())
        }
        assertEquals("draft already confirmed", missing.message)

        doReturn(draft().copy(step = OnboardingStep.DEPOSIT)).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())
        }

        doReturn(draft().copy(editing = true)).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())
        }

        verify(draftPhotoDao, never()).deleteByDraftId(any())
        verify(draftDao, never()).deleteById(any())
        verifyNoInteractions(customerService, mandateService, listingService, listingImageService)
    }

    @Test
    fun `AC7 - create refuses an agent no longer KYC-verified without creating or deleting the draft`() {
        doReturn(draft()).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        val unverified = agent.copy(party = agent.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION))

        val exception = assertFailsWith<IllegalStateException> {
            service.create(unverified, tenant, DRAFT_ID, "TELEGRAM", emptyList())
        }

        assertEquals("agent is not KYC-verified", exception.message)
        verify(draftPhotoDao, never()).deleteByDraftId(any())
        verify(draftDao, never()).deleteById(any())
        verifyNoInteractions(customerService, mandateService, listingService, listingImageService)
    }

    @Test
    fun `AC7 - create refuses a draft that belongs to another agent`() {
        doReturn(draft()).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)

        val exception = assertFailsWith<IllegalStateException> {
            service.create(agent.copy(id = 8L), tenant, DRAFT_ID, "TELEGRAM", emptyList())
        }

        assertEquals("draft belongs to another agent", exception.message)
        verify(draftPhotoDao, never()).deleteByDraftId(any())
        verify(draftDao, never()).deleteById(any())
        verifyNoInteractions(customerService, mandateService, listingService, listingImageService)
    }

    @Test
    fun `AC5 - a changed photo set is refused before any create or image save`() {
        val draft = draft()
        val photos = listOf(
            photo(1L, "onboarding/drafts/$DRAFT_ID/first.png", "image/png"),
            photo(2L, "onboarding/drafts/$DRAFT_ID/second.jpg", "image/jpeg"),
        )
        val prepared = listOf(
            ListingImageService.PreparedImage(
                photos[1].path,
                "listings/onboarded/second.jpg",
                "https://cdn.example.com/listings/onboarded/second.jpg",
                "image/jpeg",
            ),
            ListingImageService.PreparedImage(
                photos[0].path,
                "listings/onboarded/first.png",
                "https://cdn.example.com/listings/onboarded/first.png",
                "image/png",
            ),
        )
        doReturn(draft).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(photos).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)

        val reordered = assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM", prepared)
        }
        assertEquals("draft photos changed", reordered.message)

        val missing = assertFailsWith<IllegalStateException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM", prepared.drop(1))
        }
        assertEquals("draft photos changed", missing.message)

        verify(draftPhotoDao, never()).deleteByDraftId(any())
        verify(draftDao, never()).deleteById(any())
        verifyNoInteractions(customerService, mandateService, listingService, listingImageService)
    }

    @Test
    fun `AC5 - a listing image recording failure propagates and leaves deletion to rollback`() {
        val draft = draft()
        val photos = listOf(photo(1L, "onboarding/drafts/$DRAFT_ID/first.png", "image/png"))
        val prepared = listOf(
            ListingImageService.PreparedImage(
                photos[0].path,
                "listings/onboarded/first.png",
                "https://cdn.example.com/listings/onboarded/first.png",
                "image/png",
            ),
        )
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        val listing = ListingEntity(id = 11L)
        doReturn(draft).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(photos).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doReturn(listing).whenever(listingService).createForOnboarded(mandate, 2)
        doThrow(RuntimeException("record failed")).whenever(listingImageService).recordForOnboarded(11L, prepared)

        val exception = assertFailsWith<RuntimeException> {
            service.create(agent, tenant, DRAFT_ID, "TELEGRAM", prepared)
        }

        assertEquals("record failed", exception.message)
        verify(listingImageService).recordForOnboarded(11L, prepared)
        verify(draftPhotoDao, never()).deleteByDraftId(any())
        verify(draftDao, never()).deleteById(any())
    }

    @Test
    fun `AC7 - stores the answers on the mandate`() {
        val draft = draft().copy(
            furnitureType = FurnitureType.FULLY_FURNISHED,
            waterMeter = true,
            dedicatedWaterMeter = true,
            waterTank = true,
            waterWell = true,
            electricityMeter = true,
            dedicatedElectricityMeter = true,
            generatorSet = true,
            solarPanel = true,
            roadPaved = true,
            trackAccessibleByCar = true,
            trackInaccessibleByCar = true,
        )
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        val listing = ListingEntity(id = 11L)
        doReturn(draft).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doReturn(listing).whenever(listingService).createForOnboarded(mandate, 2)

        val created = service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())

        assertEquals(OnboardingCreationService.Created(customer, mandate, listing), created)
        val request = argumentCaptor<OnboardedMandate>()
        verify(mandateService).createOnboarded(request.capture(), any())
        assertEquals(FurnitureType.FULLY_FURNISHED, request.firstValue.furnitureType)
        assertTrue(request.firstValue.waterMeter)
        assertTrue(request.firstValue.dedicatedWaterMeter)
        assertTrue(request.firstValue.waterTank)
        assertTrue(request.firstValue.waterWell)
        assertTrue(request.firstValue.electricityMeter)
        assertTrue(request.firstValue.dedicatedElectricityMeter)
        assertTrue(request.firstValue.generatorSet)
        assertTrue(request.firstValue.solarPanel)
        assertTrue(request.firstValue.roadPaved)
        assertTrue(request.firstValue.trackAccessibleByCar)
        assertTrue(request.firstValue.trackInaccessibleByCar)
    }

    @Test
    fun `AC7 - drops answers the final type does not ask`() {
        val office = draft().copy(
            listingType = ListingType.RENTAL,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.OFFICE,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            waterWell = true,
        )
        val customer = CustomerEntity(id = 5L)
        val mandate = MandateEntity(id = 9L)
        val listing = ListingEntity(id = 11L)
        doReturn(office).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        doReturn(emptyList<OnboardingDraftPhotoEntity>()).whenever(draftPhotoDao).findByDraftIdOrderById(DRAFT_ID)
        doReturn(customer).whenever(customerService).findOrCreate(any())
        doReturn(mandate).whenever(mandateService).createOnboarded(any(), any())
        doReturn(listing).whenever(listingService).createForOnboarded(mandate, 2)

        service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())

        val buildingSale = draft().copy(
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.BUILDING,
            furnitureType = FurnitureType.FULLY_FURNISHED,
            waterWell = true,
            roadPaved = true,
            trackInaccessibleByCar = true,
        )
        doReturn(buildingSale).whenever(draftDao).findByIdForUpdate(DRAFT_ID)
        service.create(agent, tenant, DRAFT_ID, "TELEGRAM", emptyList())

        val requests = argumentCaptor<OnboardedMandate>()
        verify(mandateService, times(2)).createOnboarded(requests.capture(), any())

        val officeMandate = requests.firstValue
        assertNull(officeMandate.furnitureType)
        assertTrue(officeMandate.waterWell)
        assertFalse(officeMandate.waterMeter)

        val buildingMandate = requests.secondValue
        assertNull(buildingMandate.furnitureType)
        assertFalse(buildingMandate.waterMeter)
        assertFalse(buildingMandate.dedicatedWaterMeter)
        assertFalse(buildingMandate.waterTank)
        assertFalse(buildingMandate.waterWell)
        assertFalse(buildingMandate.electricityMeter)
        assertFalse(buildingMandate.dedicatedElectricityMeter)
        assertFalse(buildingMandate.generatorSet)
        assertFalse(buildingMandate.solarPanel)
        assertFalse(buildingMandate.roadPaved)
        assertFalse(buildingMandate.trackAccessibleByCar)
        assertFalse(buildingMandate.trackInaccessibleByCar)
    }

    private fun photo(id: Long, path: String, mimeType: String) = OnboardingDraftPhotoEntity(
        id = id,
        draftId = DRAFT_ID,
        path = path,
        mimeType = mimeType,
        sizeBytes = 3,
    )

    private fun draft() = OnboardingDraftEntity(
        id = DRAFT_ID,
        agentId = 7L,
        step = OnboardingStep.RECAP,
        editing = false,
        propertyCategory = PropertyCategory.RESIDENTIAL,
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
