package com.wutsi.ndopify.listing.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doNothing
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.listing.dto.CreateListingRequest
import com.wutsi.ndopify.listing.dto.ListingSection
import com.wutsi.ndopify.listing.dto.ListingSectionStatus
import com.wutsi.ndopify.listing.dto.ListingSectionSummary
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.dto.UpdateListingRequest
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.event.ListingPublicationRequestedEvent
import com.wutsi.ndopify.listing.server.event.ListingVerificationRequestedEvent
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.OwnershipVerification
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationReason
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationStatus
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.mandate.server.service.OwnershipReasonCodes
import com.wutsi.ndopify.mandate.server.service.OwnershipVerdictService
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.context.ApplicationEventPublisher
import java.time.Clock
import java.time.LocalDate
import java.util.Date
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListingServiceTest {
    private val dao = mock<ListingRepository>()
    private val mandateService = mock<MandateService>()
    private val agentService = mock<AgentService>()
    private val customerService = mock<CustomerService>()
    private val publishedNotifier = mock<ListingPublishedNotifier>()
    private val sentBackNotifier = mock<ListingSentBackNotifier>()
    private val sectionService = mock<ListingSectionService>()
    private val locationService = mock<LocationService>()
    private val accessService = mock<ListingAccessService>()
    private val ownershipVerdictService = mock<OwnershipVerdictService>()
    private val clock = mock<Clock>()
    private val eventPublisher = mock<ApplicationEventPublisher>()
    private val service = ListingService(
        dao,
        mandateService,
        agentService,
        customerService,
        publishedNotifier,
        sentBackNotifier,
        sectionService,
        locationService,
        accessService,
        ownershipVerdictService,
        true,
        clock,
        eventPublisher,
    )

    private val openService = ListingService(
        dao,
        mandateService,
        agentService,
        customerService,
        publishedNotifier,
        sentBackNotifier,
        sectionService,
        locationService,
        accessService,
        ownershipVerdictService,
        false,
        clock,
        eventPublisher,
    )

    private val agent = AgentEntity(id = 20L)
    private val listing = ListingEntity(
        id = 101L,
        tenantId = 1L,
        status = ListingStatus.DRAFT,
        errorCodes = listOf(ErrorCode.LISTING_NOT_ENOUGH_IMAGES),
        agent = agent,
    )

    private val building = ListingEntity(
        id = 102L,
        tenantId = 1L,
        version = 0L,
        status = ListingStatus.DRAFT,
        listingType = ListingType.SALE,
        propertyType = PropertyType.BUILDING,
        agent = agent,
    )

    @Test
    fun `a sent-back listing notifies its agent`() {
        doReturn(Optional.of(listing)).whenever(dao).findById(101L)

        assertTrue(service.sendSentBackNotification(101L))
        verify(sentBackNotifier).send(listing, agent)
    }

    @Test
    fun `a listing no longer in draft is not notified`() {
        doReturn(Optional.of(listing.copy(status = ListingStatus.VERIFIED))).whenever(dao).findById(101L)

        assertFalse(service.sendSentBackNotification(101L))
        verifyNoInteractions(sentBackNotifier)
    }

    @Test
    fun `a listing without errors is not notified`() {
        doReturn(Optional.of(listing.copy(errorCodes = emptyList()))).whenever(dao).findById(101L)

        assertFalse(service.sendSentBackNotification(101L))
        verifyNoInteractions(sentBackNotifier)
    }

    @Test
    fun `create copies the counts of a building sale mandate`() {
        val mandate = MandateEntity(
            id = 1L,
            agentId = 20L,
            listingType = ListingType.SALE,
            propertyType = PropertyType.BUILDING,
            levels = 3,
            units = 12,
        )
        doReturn(mandate).whenever(mandateService).findById(1L)
        doReturn(false).whenever(dao).existsByMandate(mandate)
        doReturn(agent).whenever(agentService).findById(20L)
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        service.create(CreateListingRequest(mandateId = 1L))

        val captor = argumentCaptor<ListingEntity>()
        verify(dao).save(captor.capture())
        assertEquals(3, captor.firstValue.levels)
        assertEquals(12, captor.firstValue.units)
    }

    @Test
    fun `a property update of a building saves its units and clears bathrooms and parkings`() {
        doReturn(Optional.of(building)).whenever(dao).findById(102L)
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        service.update(
            102L,
            UpdateListingRequest(
                version = 0,
                section = ListingSection.PROPERTY,
                propertyCategory = PropertyCategory.COMMERCIAL,
                propertyType = PropertyType.BUILDING,
                bathrooms = 2,
                parkings = 3,
                area = 850,
                levels = 3,
                units = 12,
            ),
        )

        val captor = argumentCaptor<ListingEntity>()
        verify(dao).save(captor.capture())
        assertEquals(3, captor.firstValue.levels)
        assertEquals(12, captor.firstValue.units)
        assertNull(captor.firstValue.bathrooms)
        assertNull(captor.firstValue.parkings)
    }

    @Test
    fun `a building has no amenities section to save`() {
        doReturn(Optional.of(building)).whenever(dao).findById(102L)

        val exception = assertFailsWith<BadRequestException> {
            service.update(102L, UpdateListingRequest(
                version = 0,
                section = ListingSection.AMENITIES,
                roadPaved = true,
            ))
        }

        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, exception.error.code)
        assertEquals("section", exception.error.parameter?.name)
        verify(dao, never()).save(any())
    }

    @Test
    fun `a villa still saves its amenities`() {
        val villa = building.copy(propertyType = PropertyType.VILLA)
        doReturn(Optional.of(villa)).whenever(dao).findById(102L)
        doReturn(villa).whenever(dao).save(any())

        service.update(
            102L,
            UpdateListingRequest(
                version = 0,
                section = ListingSection.AMENITIES,
                roadPaved = true,
                waterTank = true,
            ),
        )

        verify(dao).save(any())
    }

    @Test
    fun `verify passes a building whose six sections are verified`() {
        doReturn(Optional.of(building)).whenever(dao).findById(102L)
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())
        doReturn(sections()).whenever(sectionService).summaries(building)

        val verified = service.verify(102L)

        assertEquals(ListingStatus.UNDER_VERIFICATION, verified.status)
    }

    @Test
    fun `verify publishes a verification requested event`() {
        doReturn(Optional.of(building)).whenever(dao).findById(102L)
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())
        doReturn(sections()).whenever(sectionService).summaries(building)

        service.verify(102L)

        verify(eventPublisher).publishEvent(ListingVerificationRequestedEvent(listingId = 102L, tenantId = 1L))
    }

    @Test
    fun `a refused verify publishes no event`() {
        doReturn(Optional.of(listing.copy(status = ListingStatus.VERIFIED))).whenever(dao).findById(101L)

        val ex = assertFailsWith<ConflictException> { service.verify(101L) }

        assertEquals(ErrorCode.LISTING_NOT_DRAFT, ex.error.code)
        verifyNoInteractions(eventPublisher)
    }

    @Test
    fun `a verified listing with a verified owner is sent for publication`() {
        val verified = listing.copy(status = ListingStatus.VERIFIED)
        doReturn(OwnershipVerification(status = OwnershipVerificationStatus.VERIFIED))
            .whenever(ownershipVerdictService).verify(verified.mandate)
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        val result = service.publish(verified)

        assertEquals(ListingStatus.PUBLISHING, result.status)
        assertEquals(0, result.retries)
        assertTrue(result.ownershipVerified)
        verifyNoInteractions(eventPublisher)
    }

    @Test
    fun `publish publishes a publication requested event`() {
        val verified = listing.copy(status = ListingStatus.VERIFIED)
        doReturn(Optional.of(verified)).whenever(dao).findById(101L)
        doReturn(OwnershipVerification(status = OwnershipVerificationStatus.VERIFIED))
            .whenever(ownershipVerdictService).verify(verified.mandate)
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        service.publish(101L)

        verify(eventPublisher).publishEvent(ListingPublicationRequestedEvent(listingId = 101L, tenantId = 1L))
    }

    @Test
    fun `a refused publish publishes no event`() {
        doReturn(Optional.of(listing)).whenever(dao).findById(101L)

        val ex = assertFailsWith<ConflictException> { service.publish(101L) }

        assertEquals(ErrorCode.LISTING_NOT_VERIFIED, ex.error.code)
        verifyNoInteractions(eventPublisher)
    }

    @Test
    fun `a listing not verified is refused before the owner verdict`() {
        val ex = assertFailsWith<ConflictException> { service.publish(listing) }

        assertEquals(ErrorCode.LISTING_NOT_VERIFIED, ex.error.code)
        verifyNoInteractions(ownershipVerdictService)
    }

    @Test
    fun `a verified listing whose owner is not verified is refused with the reasons`() {
        val verified = listing.copy(status = ListingStatus.VERIFIED)
        val reasons = listOf(
            OwnershipVerificationReason("OWNERSHIP_ID_MISSING"),
            OwnershipVerificationReason("OWNERSHIP_DOCUMENT_MISSING"),
        )
        doReturn(OwnershipVerification(status = OwnershipVerificationStatus.PENDING, reasons = reasons))
            .whenever(ownershipVerdictService).verify(verified.mandate)

        val ex = assertFailsWith<ConflictException> { service.publish(verified) }

        assertEquals(ErrorCode.LISTING_OWNERSHIP_NOT_VERIFIED, ex.error.code)
        assertEquals(mapOf("reasons" to reasons), ex.error.data)
        verify(dao, never()).save(any())
    }

    @Test
    fun `an in-flight owner verdict with no reason is still refused`() {
        val verified = listing.copy(status = ListingStatus.VERIFIED)
        doReturn(OwnershipVerification(status = OwnershipVerificationStatus.PENDING))
            .whenever(ownershipVerdictService).verify(verified.mandate)

        val ex = assertFailsWith<ConflictException> { service.publish(verified) }

        assertEquals(ErrorCode.LISTING_OWNERSHIP_NOT_VERIFIED, ex.error.code)
        assertEquals(mapOf("reasons" to emptyList<OwnershipVerificationReason>()), ex.error.data)
    }

    @Test
    fun `a failed owner verdict is refused with its reasons`() {
        val verified = listing.copy(status = ListingStatus.VERIFIED)
        val reasons = listOf(
            OwnershipVerificationReason("OWNERSHIP_ID_UNUSABLE", listOf("DOCUMENT_UNREADABLE")),
        )
        doReturn(OwnershipVerification(status = OwnershipVerificationStatus.FAILED, reasons = reasons))
            .whenever(ownershipVerdictService).verify(verified.mandate)

        val ex = assertFailsWith<ConflictException> { service.publish(verified) }

        assertEquals(ErrorCode.LISTING_OWNERSHIP_NOT_VERIFIED, ex.error.code)
        assertEquals(mapOf("reasons" to reasons), ex.error.data)
    }

    @Test
    fun `the access check comes before the owner verdict`() {
        doReturn(Optional.of(listing.copy(status = ListingStatus.VERIFIED))).whenever(dao).findById(101L)
        doThrow(ForbiddenException(Error(ErrorCode.HTTP_ACCESS_DENIED)))
            .whenever(accessService).ensureCanUpdate(any())

        assertFailsWith<ForbiddenException> { service.publish(101L) }
        verifyNoInteractions(ownershipVerdictService)
    }

    @Test
    fun `a pending owner is published when the gate is off`() {
        val verified = listing.copy(status = ListingStatus.VERIFIED)
        doReturn(OwnershipVerification(status = OwnershipVerificationStatus.PENDING))
            .whenever(ownershipVerdictService).verify(verified.mandate)
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        val result = openService.publish(verified)

        assertEquals(ListingStatus.PUBLISHING, result.status)
        assertEquals(0, result.retries)
        assertFalse(result.ownershipVerified)
    }

    @Test
    fun `a contradicted owner is refused when the gate is off`() {
        val verified = listing.copy(status = ListingStatus.VERIFIED)
        listOf(
            OwnershipReasonCodes.ID_NAME_MISMATCH,
            OwnershipReasonCodes.DOCUMENT_NAME_MISMATCH,
            OwnershipReasonCodes.PROPERTY_MISMATCH,
            OwnershipReasonCodes.ID_EXPIRED,
        ).forEach { code ->
            val reasons = listOf(OwnershipVerificationReason(code))
            doReturn(OwnershipVerification(status = OwnershipVerificationStatus.FAILED, reasons = reasons))
                .whenever(ownershipVerdictService).verify(verified.mandate)

            val ex = assertFailsWith<ConflictException> { openService.publish(verified) }

            assertEquals(ErrorCode.LISTING_OWNERSHIP_NOT_VERIFIED, ex.error.code, code)
            assertEquals(mapOf("reasons" to reasons), ex.error.data, code)
        }
        verify(dao, never()).save(any())
    }

    @Test
    fun `a contradiction among unusable reasons is refused when the gate is off`() {
        val verified = listing.copy(status = ListingStatus.VERIFIED)
        val reasons = listOf(
            OwnershipVerificationReason(OwnershipReasonCodes.ID_UNUSABLE, listOf("DOCUMENT_UNREADABLE")),
            OwnershipVerificationReason(OwnershipReasonCodes.PROPERTY_MISMATCH),
        )
        doReturn(OwnershipVerification(status = OwnershipVerificationStatus.FAILED, reasons = reasons))
            .whenever(ownershipVerdictService).verify(verified.mandate)

        val ex = assertFailsWith<ConflictException> { openService.publish(verified) }

        assertEquals(ErrorCode.LISTING_OWNERSHIP_NOT_VERIFIED, ex.error.code)
        assertEquals(mapOf("reasons" to reasons), ex.error.data)
        verify(dao, never()).save(any())
    }

    @Test
    fun `an unusable owner is published when the gate is off`() {
        val verified = listing.copy(status = ListingStatus.VERIFIED)
        val reasons = listOf(
            OwnershipVerificationReason(OwnershipReasonCodes.ID_UNUSABLE, listOf("DOCUMENT_UNREADABLE")),
        )
        doReturn(OwnershipVerification(status = OwnershipVerificationStatus.FAILED, reasons = reasons))
            .whenever(ownershipVerdictService).verify(verified.mandate)
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        val result = openService.publish(verified)

        assertEquals(ListingStatus.PUBLISHING, result.status)
        assertEquals(0, result.retries)
        assertFalse(result.ownershipVerified)
    }

    @Test
    fun `a verified owner is published when the gate is off`() {
        val verified = listing.copy(status = ListingStatus.VERIFIED)
        doReturn(OwnershipVerification(status = OwnershipVerificationStatus.VERIFIED))
            .whenever(ownershipVerdictService).verify(verified.mandate)
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        val result = openService.publish(verified)

        assertEquals(ListingStatus.PUBLISHING, result.status)
        assertTrue(result.ownershipVerified)
    }

    @Test
    fun `a failed owner without a contradiction is published when the gate is off`() {
        val verified = listing.copy(status = ListingStatus.VERIFIED)
        doReturn(OwnershipVerification(status = OwnershipVerificationStatus.FAILED))
            .whenever(ownershipVerdictService).verify(verified.mandate)
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        val result = openService.publish(verified)

        assertEquals(ListingStatus.PUBLISHING, result.status)
    }

    @Test
    fun `a listing not verified is refused without reading the verdict when the gate is off`() {
        val ex = assertFailsWith<ConflictException> { openService.publish(listing) }

        assertEquals(ErrorCode.LISTING_NOT_VERIFIED, ex.error.code)
        verifyNoInteractions(ownershipVerdictService)
    }

    private fun onboardingMandate() = MandateEntity(
        id = 1L,
        agentId = 20L,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        listingType = ListingType.RENTAL,
        cityId = 2370201L,
        neighborhoodIds = listOf(11L),
        propertyType = PropertyType.VILLA,
        rooms = "3",
        area = 120,
        price = 350_000L,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        securityDeposit = 2,
        advanceRent = 1,
        leaseTerm = 12,
        availableFrom = LocalDate.of(2026, 2, 1),
    )

    private fun givenNeighborhood() {
        doReturn(LocationEntity(id = 11L, parentId = 2370201L, type = LocationType.NEIGHBORHOOD))
            .whenever(locationService).findByIdOrNull(11L)
    }

    @Test
    fun `AC7 - createForOnboarded saves a DRAFT listing with the mandate fields and bathrooms`() {
        val mandate = onboardingMandate()
        doReturn(false).whenever(dao).existsByMandate(mandate)
        doReturn(agent).whenever(agentService).findById(20L)
        givenNeighborhood()
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        service.createForOnboarded(mandate, bathrooms = 2)

        val captor = argumentCaptor<ListingEntity>()
        verify(dao).save(captor.capture())
        val listing = captor.firstValue
        assertEquals(ListingStatus.DRAFT, listing.status)
        assertEquals(mandate, listing.mandate)
        assertEquals(agent, listing.agent)
        assertEquals(2370201L, listing.cityId)
        assertEquals(11L, listing.neighborhoodId)
        assertEquals(PropertyCategory.RESIDENTIAL, listing.propertyCategory)
        assertEquals(ListingType.RENTAL, listing.listingType)
        assertEquals(PropertyType.VILLA, listing.propertyType)
        assertEquals(3, listing.rooms)
        assertEquals(2, listing.bathrooms)
        assertEquals(120, listing.area)
        assertEquals(350_000L, listing.price)
        assertEquals("XAF", listing.currencyCode)
        assertEquals(PeriodicityType.MONTHLY, listing.pricePeriodicityType)
        assertEquals(2, listing.securityDeposit)
        assertEquals(1, listing.advanceRent)
        assertEquals(12, listing.leaseTerm)
        assertEquals(LocalDate.of(2026, 2, 1), listing.availableFrom)
        verifyNoInteractions(accessService)
    }

    @Test
    fun `AC6 - createForOnboarded maps 5 et + rooms to 5 and keeps bathrooms`() {
        val mandate = onboardingMandate().copy(rooms = "5+")
        doReturn(false).whenever(dao).existsByMandate(mandate)
        doReturn(agent).whenever(agentService).findById(20L)
        givenNeighborhood()
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        service.createForOnboarded(mandate, bathrooms = 4)

        val captor = argumentCaptor<ListingEntity>()
        verify(dao).save(captor.capture())
        val listing = captor.firstValue
        assertEquals(5, listing.rooms)
        assertEquals(4, listing.bathrooms)
        assertEquals(120, listing.area)
    }

    @Test
    fun `AC6 - createForOnboarded copies a SALE mandate with NONE periodicity and null rental terms to the DRAFT listing`() {
        val mandate = onboardingMandate().copy(
            listingType = ListingType.SALE,
            pricePeriodicityType = PeriodicityType.NONE,
            securityDeposit = null,
            advanceRent = null,
            leaseTerm = null,
            availableFrom = null,
        )
        doReturn(false).whenever(dao).existsByMandate(mandate)
        doReturn(agent).whenever(agentService).findById(20L)
        givenNeighborhood()
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        service.createForOnboarded(mandate, bathrooms = 2)

        val captor = argumentCaptor<ListingEntity>()
        verify(dao).save(captor.capture())
        val listing = captor.firstValue
        assertEquals(ListingStatus.DRAFT, listing.status)
        assertEquals(mandate, listing.mandate)
        assertEquals(agent, listing.agent)
        assertEquals(2370201L, listing.cityId)
        assertEquals(11L, listing.neighborhoodId)
        assertEquals(PropertyCategory.RESIDENTIAL, listing.propertyCategory)
        assertEquals(ListingType.SALE, listing.listingType)
        assertEquals(PropertyType.VILLA, listing.propertyType)
        assertEquals(3, listing.rooms)
        assertEquals(2, listing.bathrooms)
        assertEquals(120, listing.area)
        assertEquals(350_000L, listing.price)
        assertEquals("XAF", listing.currencyCode)
        assertEquals(PeriodicityType.NONE, listing.pricePeriodicityType)
        assertNull(listing.securityDeposit)
        assertNull(listing.advanceRent)
        assertNull(listing.leaseTerm)
        assertNull(listing.availableFrom)
        verifyNoInteractions(accessService)
    }

    @Test
    fun `AC7 - createForOnboarded refuses a mandate without agent or with a listing`() {
        val unassigned = onboardingMandate().copy(id = 2L, agentId = null)
        val noAgent = assertFailsWith<ConflictException> {
            service.createForOnboarded(unassigned, bathrooms = null)
        }
        assertEquals(ErrorCode.MANDATE_NOT_ASSIGNED, noAgent.error.code)

        val mandate = onboardingMandate()
        doReturn(true).whenever(dao).existsByMandate(mandate)
        val existing = assertFailsWith<ConflictException> {
            service.createForOnboarded(mandate, bathrooms = null)
        }
        assertEquals(ErrorCode.LISTING_ALREADY_EXISTS, existing.error.code)
        verify(dao, never()).save(any())
        verifyNoInteractions(accessService)
    }

    @Test
    fun `AC7 - create still checks access and maps no bathrooms`() {
        val mandate = onboardingMandate()
        doReturn(mandate).whenever(mandateService).findById(1L)
        doThrow(ForbiddenException(Error(ErrorCode.HTTP_ACCESS_DENIED)))
            .whenever(accessService).ensureCanCreate(mandate)

        assertFailsWith<ForbiddenException> { service.create(CreateListingRequest(mandateId = 1L)) }
        verify(dao, never()).save(any())

        doNothing().whenever(accessService).ensureCanCreate(mandate)
        doReturn(false).whenever(dao).existsByMandate(mandate)
        doReturn(agent).whenever(agentService).findById(20L)
        givenNeighborhood()
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        service.create(CreateListingRequest(mandateId = 1L))

        verify(accessService, times(2)).ensureCanCreate(mandate)
        val captor = argumentCaptor<ListingEntity>()
        verify(dao).save(captor.capture())
        assertEquals(3, captor.firstValue.rooms)
        assertNull(captor.firstValue.bathrooms)
    }

    private val positionListing = ListingEntity(
        id = 101L,
        tenantId = 1L,
        version = 3L,
        status = ListingStatus.DRAFT,
        agent = agent,
        cityId = 10L,
        neighborhoodId = 100L,
        propertyType = PropertyType.APARTMENT,
        price = 150_000L,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        title = "Bastos apartment",
        createdAt = Date(1_000L),
        modifiedAt = Date(2_000L),
    )

    @Test
    fun `AC5 - updatePositionForAgent saves latitude and longitude on the agent's own DRAFT listing and leaves other fields untouched`() {
        val now = 1_800_000_000_000L
        doReturn(Optional.of(positionListing)).whenever(dao).findById(101L)
        doReturn(now).whenever(clock).millis()
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        val updated = service.updatePositionForAgent(101L, 20L, 3.8925, 11.5114)

        val expected = positionListing.copy(
            latitude = 3.8925,
            longitude = 11.5114,
            modifiedAt = Date(now),
        )
        assertEquals(expected, updated)
        verify(dao).save(expected)
        verifyNoInteractions(publishedNotifier, sentBackNotifier, sectionService, accessService, locationService, ownershipVerdictService)
    }

    @Test
    fun `AC5 - updatePositionForAgent refuses another agent's, another tenant's or non-draft listing without saving`() {
        doReturn(Optional.of(positionListing.copy(agent = AgentEntity(id = 30L)))).whenever(dao).findById(101L)
        assertNull(service.updatePositionForAgent(101L, 20L, 3.8925, 11.5114))

        doReturn(Optional.empty<ListingEntity>()).whenever(dao).findById(101L)
        assertNull(service.updatePositionForAgent(101L, 20L, 3.8925, 11.5114))

        doReturn(Optional.of(positionListing.copy(status = ListingStatus.PUBLISHED))).whenever(dao).findById(101L)
        assertNull(service.updatePositionForAgent(101L, 20L, 3.8925, 11.5114))

        verify(dao, never()).save(any())
    }

    @Test
    fun `AC4 - updatePositionForAgent refuses a draft whose mandate ended without saving`() {
        for (status in listOf(MandateStatus.CANCELLED, MandateStatus.CLOSED)) {
            val ended = positionListing.copy(mandate = MandateEntity(status = status))
            doReturn(Optional.of(ended)).whenever(dao).findById(101L)

            assertNull(service.updatePositionForAgent(101L, 20L, 3.8925, 11.5114), status.name)
        }
        verify(dao, never()).save(any())
    }

    @Test
    fun `AC5 - updatePositionForAgent refuses out-of-range coordinates`() {
        for ((latitude, longitude) in listOf(
            90.1 to 11.5,
            -90.1 to 11.5,
            3.9 to 180.1,
            3.9 to -180.1,
        )) {
            assertFailsWith<IllegalArgumentException> {
                service.updatePositionForAgent(101L, 20L, latitude, longitude)
            }
        }
        verify(dao, never()).findById(101L)
        verify(dao, never()).save(any())
    }

    @Test
    fun `AC5 - updatePositionForAgent replaces existing coordinates on a positioned draft`() {
        val now = 1_800_000_000_000L
        val positioned = positionListing.copy(latitude = 3.80, longitude = 11.40)
        doReturn(Optional.of(positioned)).whenever(dao).findById(101L)
        doReturn(now).whenever(clock).millis()
        doAnswer { it.getArgument<ListingEntity>(0) }.whenever(dao).save(any())

        val updated = service.updatePositionForAgent(101L, 20L, 3.8925, 11.5114)

        assertEquals(3.8925, updated?.latitude)
        assertEquals(11.5114, updated?.longitude)
        assertEquals(ListingStatus.DRAFT, updated?.status)
        assertEquals(Date(now), updated?.modifiedAt)
        verify(dao).save(positioned.copy(latitude = 3.8925, longitude = 11.5114, modifiedAt = Date(now)))
    }

    private fun sections(): List<ListingSectionSummary> = listOf(
        ListingSection.LOCATION,
        ListingSection.GPS,
        ListingSection.PROPERTY,
        ListingSection.TERMS,
        ListingSection.PHOTOS,
        ListingSection.REMARKS,
    ).map { section ->
        ListingSectionSummary(
            section = section,
            status = ListingSectionStatus.VERIFIED,
            required = section != ListingSection.REMARKS,
        )
    }
}
