package com.wutsi.ndopify.mandate.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.inOrder
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.CancelMandateRequest
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.mandate.dto.UpdateMandateRequest
import com.wutsi.ndopify.mandate.server.dao.AssignmentRepository
import com.wutsi.ndopify.mandate.server.dao.EarnedCommissionRepository
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.event.ExistingSearchInterestEvent
import com.wutsi.ndopify.mandate.server.event.MandateApprovedEvent
import com.wutsi.ndopify.mandate.server.event.MandateClosedEvent
import com.wutsi.ndopify.mandate.server.event.MandateConfirmationRequestedEvent
import com.wutsi.ndopify.mandate.server.event.MandateCreatedEvent
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.party.server.service.PartyService
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.security.server.service.CallerService
import com.wutsi.ndopify.security.server.service.ConfirmedEmailService
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.context.ApplicationEventPublisher
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.util.Date
import java.util.Optional
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Approving, closing, cancelling and the fee read: the age, the events and the notification, that the endpoint tests can't see. */
class MandateServiceTest {
    private val dao = mock<MandateRepository>()
    private val assignmentDao = mock<AssignmentRepository>()
    private val earnedCommissionDao = mock<EarnedCommissionRepository>()
    private val eventPublisher = mock<ApplicationEventPublisher>()
    private val clock = mock<Clock>()
    private val customerService = mock<CustomerService>()
    private val confirmedEmailService = mock<ConfirmedEmailService>()
    private val confirmationService = mock<MandateConfirmationService>()
    private val agentService = mock<AgentService>()
    private val contractService = mock<ContractService>()
    private val mandateContractService = mock<MandateContractService>()
    private val approvedNotifier = mock<MandateApprovedNotifier>()
    private val originListingResolver = mock<OriginListingResolver>()
    private val listingPublication = mock<MandateListingPublication>()
    private val tenantService = mock<TenantService>()
    private val partyService = mock<PartyService>()
    private val callerService = mock<CallerService>()
    private val dispatcher = mock<MandateDispatcher>()
    private val service = service()

    private fun service(coBrokerageRate: Int = 50, maxNewSearchesPerDay: Long = 3) = MandateService(
        dao = dao,
        em = mock(),
        assignmentDao = assignmentDao,
        clock = clock,
        customerService = customerService,
        confirmedEmailService = confirmedEmailService,
        confirmationService = confirmationService,
        partyService = partyService,
        callerService = callerService,
        agentService = agentService,
        eventPublisher = eventPublisher,
        contractService = contractService,
        mandateContractService = mandateContractService,
        dispatcher = dispatcher,
        access = mock(),
        approvedNotifier = approvedNotifier,
        originListingResolver = originListingResolver,
        listingPublication = listingPublication,
        tenantService = tenantService,
        coBrokerageRate = coBrokerageRate,
        maxNewSearchesPerDay = maxNewSearchesPerDay,
        earnedCommissionDao = earnedCommissionDao,
    )

    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    private fun givenMandate(mandate: MandateEntity) {
        doReturn(Optional.of(mandate)).whenever(dao).findById(1L)
        doReturn(mandate.contractId).whenever(dao).findContractIdById(1L)
        doReturn(mandate).whenever(dao).findByIdForUpdate(1L)
        doReturn(emptyList<Any>()).whenever(assignmentDao).findByMandateAndStatusIn(any(), any())
    }

    private fun mandate(status: MandateStatus, approvedAt: Date? = null) = MandateEntity(
        id = 1L,
        status = status,
        createdAt = Date(now - 30 * day),
        approvedAt = approvedAt,
    )

    // What the visitor posts from the listing's page: contact, moving period and origin listing, never a criterion
    private val visitor = CreateMandateRequest(
        cityId = 9999L,
        neighbourhoodIds = listOf(99L),
        rooms = "9",
        price = Money(1, "EUR", PeriodicityType.YEARLY),
        movingPeriod = MovingPeriod.WITHIN_1_MONTH,
        firstName = "Awa",
        lastName = "Ndiaye",
        email = "awa@example.com",
        whatsappNumber = "+237650000001",
        originListingId = 7L,
    )

    // What the listing resolver returns: the listing's criteria, without any contact
    private val criteria = CreateMandateRequest(
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        cityId = 2370201L,
        neighbourhoodIds = listOf(11L),
        rooms = "2",
        waterTank = true,
        price = Money(175_000, "XAF", PeriodicityType.MONTHLY),
    )

    private fun givenCustomer() {
        doReturn(CustomerEntity(id = 10L)).whenever(customerService).findOrCreate(any())
        doAnswer { inv ->
            val entity = inv.getArgument<MandateEntity>(0)
            if (entity.id == null) entity.copy(id = 1L) else entity
        }.whenever(dao).save(any())
    }

    @Test
    fun `create seeds the criteria and the budget from the origin listing`() {
        givenCustomer()
        doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)

        val mandate = service.create(visitor)

        assertEquals(MandateType.SEARCH, mandate.mandateType)
        assertEquals(ListingType.RENTAL, mandate.listingType)
        assertEquals(PropertyCategory.RESIDENTIAL, mandate.propertyCategory)
        assertEquals(2370201L, mandate.cityId)
        assertEquals(listOf(11L), mandate.neighborhoodIds)
        assertEquals("2", mandate.rooms)
        assertTrue(mandate.waterTank)
        assertEquals(175_000L, mandate.price)
        assertEquals("XAF", mandate.currencyCode)
        assertEquals(PeriodicityType.MONTHLY, mandate.pricePeriodicityType)
        assertEquals(MovingPeriod.WITHIN_1_MONTH, mandate.movingPeriod) // the visitor's
        assertEquals(7L, mandate.originListingId)
        assertEquals(10L, mandate.customerId)
    }

    @Test
    fun `create keeps no origin for a listing no longer published`() {
        givenCustomer()
        doReturn(OriginListing(7L, 70L, false, criteria)).whenever(originListingResolver).resolve(7L)

        val mandate = service.create(visitor)

        assertEquals(2370201L, mandate.cityId) // still seeded from it
        assertEquals(175_000L, mandate.price)
        assertNull(mandate.originListingId)
    }

    @Test
    fun `create rejects an unknown origin listing`() {
        doReturn(null).whenever(originListingResolver).resolve(7L)

        val ex = assertFailsWith<NotFoundException> { service.create(visitor) }

        assertEquals(ErrorCode.LISTING_NOT_FOUND, ex.error.code)
        verify(customerService, never()).findOrCreate(any())
        verify(dao, never()).save(any())
    }

    @Test
    fun `create stores the default co-brokerage rate`() {
        givenCustomer()

        val mandate = service.create(CreateMandateRequest(mandateType = MandateType.SEARCH))

        assertEquals(50, mandate.coBrokerageRate)
    }

    @Test
    fun `create stores the configured co-brokerage rate`() {
        givenCustomer()

        val mandate = service(coBrokerageRate = 40).create(CreateMandateRequest(mandateType = MandateType.SEARCH))

        assertEquals(40, mandate.coBrokerageRate)
    }

    @Test
    fun `create with a new address waits for confirmation and publishes the confirmation event`() {
        givenCustomer()
        doReturn(false).whenever(confirmedEmailService).isConfirmed(any())
        doReturn(ConfirmationToken(raw = "raw-token", hash = "token-hash")).whenever(confirmationService).newToken()
        doReturn(Date(now + 72 * 3_600_000L)).whenever(confirmationService).expiresAt(any())

        val mandate = service.create(CreateMandateRequest(mandateType = MandateType.SEARCH))

        assertEquals(MandateStatus.PENDING_CONFIRMATION, mandate.status)
        assertEquals("token-hash", mandate.confirmationTokenHash)
        assertEquals(Date(now), mandate.confirmationSentAt)
        assertEquals(Date(now + 72 * 3_600_000L), mandate.confirmationExpiresAt)
        verify(eventPublisher).publishEvent(
            MandateConfirmationRequestedEvent(mandateId = 1L, tenantId = 1L, token = "raw-token"),
        )
        verify(eventPublisher, never()).publishEvent(MandateCreatedEvent(mandateId = 1L, tenantId = 1L))
    }

    @Test
    fun `create by the address's own signed-in party dispatches directly`() {
        givenCustomer()
        doReturn(PartyEntity(id = 301L, email = visitor.email)).whenever(partyService).findByEmailOrNull(visitor.email)
        doReturn(301L).whenever(callerService).findPartyIdOrNull()
        doReturn(false).whenever(confirmedEmailService).isConfirmed(any())

        val mandate = service.create(CreateMandateRequest(mandateType = MandateType.SEARCH, email = visitor.email))

        assertEquals(MandateStatus.PENDING_ASSIGNMENT, mandate.status)
        verify(eventPublisher).publishEvent(MandateCreatedEvent(mandateId = 1L, tenantId = 1L))
        verify(eventPublisher, never()).publishEvent(any<MandateConfirmationRequestedEvent>())
    }

    @Test
    fun `create from an already-confirmed address dispatches directly`() {
        givenCustomer()
        doReturn(true).whenever(confirmedEmailService).isConfirmed(any())

        val mandate = service.create(CreateMandateRequest(mandateType = MandateType.SEARCH))

        assertEquals(MandateStatus.PENDING_ASSIGNMENT, mandate.status)
        verify(eventPublisher).publishEvent(MandateCreatedEvent(mandateId = 1L, tenantId = 1L))
        verify(eventPublisher, never()).publishEvent(any<MandateConfirmationRequestedEvent>())
    }

    @Test
    fun `create attaching to a PENDING_CONFIRMATION search with a confirmed address dispatches it`() {
        givenCustomer()
        doReturn(true).whenever(confirmedEmailService).isConfirmed(any())
        doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
        val pending = MandateEntity(
            id = 42L,
            customerId = 10L,
            cityId = 2370201L,
            status = MandateStatus.PENDING_CONFIRMATION,
        )
        givenExistingSearch(pending)
        doReturn(pending.copy(status = MandateStatus.PENDING_ASSIGNMENT))
            .whenever(confirmationService).confirm(any<MandateEntity>())

        val mandate = service.create(visitor)

        assertEquals(MandateStatus.PENDING_ASSIGNMENT, mandate.status)
        verify(confirmationService).confirm(any<MandateEntity>())
        verify(eventPublisher).publishEvent(
            ExistingSearchInterestEvent(mandateId = 42L, listingId = 7L, tenantId = 1L, accepted = true),
        )
    }

    private fun givenExistingSearch(mandate: MandateEntity?) {
        doReturn(mandate).whenever(dao)
            .findFirstByCustomerIdAndMandateTypeAndCityIdAndListingTypeAndStatusNotInOrderByIdDesc(
                any(), any(), any(), any(), any(),
            )
    }

    @Test
    fun `create attaches to an active search of the same city and type`() {
        givenCustomer()
        doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
        givenExistingSearch(MandateEntity(id = 42L, customerId = 10L, cityId = 2370201L))

        val mandate = service.create(visitor)

        assertEquals(42L, mandate.id)
        assertEquals(7L, mandate.originListingId) // kept, for its proposal once the search is approved
        verify(eventPublisher).publishEvent(
            ExistingSearchInterestEvent(mandateId = 42L, listingId = 7L, tenantId = 1L, accepted = true),
        )
    }

    @Test
    fun `attaching keeps the search's own origin`() {
        givenCustomer()
        doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
        givenExistingSearch(MandateEntity(id = 42L, customerId = 10L, cityId = 2370201L, originListingId = 5L))

        val mandate = service.create(visitor)

        assertEquals(42L, mandate.id)
        assertEquals(5L, mandate.originListingId)
        verify(dao, never()).save(any())
        verify(eventPublisher).publishEvent(
            ExistingSearchInterestEvent(mandateId = 42L, listingId = 7L, tenantId = 1L, accepted = true),
        )
    }

    @Test
    fun `an anonymous request on an existing search asks for a proposal, not an acceptance`() {
        givenCustomer()
        doReturn(PartyEntity(id = 301L, email = visitor.email)).whenever(partyService).findByEmailOrNull(visitor.email)
        doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
        givenExistingSearch(MandateEntity(id = 42L, customerId = 10L, cityId = 2370201L))

        service.create(visitor)

        verify(eventPublisher).publishEvent(
            ExistingSearchInterestEvent(mandateId = 42L, listingId = 7L, tenantId = 1L, accepted = false),
        )
        // The listing is not remembered as the search's origin: nothing to accept when it is approved later
        verify(dao, never()).save(any())
    }

    @Test
    fun `the customer's own token accepts the interest on its existing search`() {
        givenCustomer()
        doReturn(PartyEntity(id = 301L, email = visitor.email)).whenever(partyService).findByEmailOrNull(visitor.email)
        doReturn(301L).whenever(callerService).findPartyIdOrNull()
        doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
        givenExistingSearch(MandateEntity(id = 42L, customerId = 10L, cityId = 2370201L))

        service.create(visitor)

        verify(eventPublisher).publishEvent(
            ExistingSearchInterestEvent(mandateId = 42L, listingId = 7L, tenantId = 1L, accepted = true),
        )
        val saved = argumentCaptor<MandateEntity>()
        verify(dao).save(saved.capture())
        assertEquals(7L, saved.firstValue.originListingId)
    }

    @Test
    fun `an anonymous request for an existing party seeds no origin on the search it creates`() {
        givenCustomer()
        doReturn(PartyEntity(id = 301L, email = visitor.email)).whenever(partyService).findByEmailOrNull(visitor.email)
        doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
        givenExistingSearch(null)

        val mandate = service.create(visitor)

        assertNull(mandate.originListingId)
        verify(eventPublisher).publishEvent(MandateCreatedEvent(mandateId = 1L, tenantId = 1L))
    }

    @Test
    fun `a new e-mail keeps today's origin`() {
        givenCustomer()
        doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
        givenExistingSearch(null)

        val mandate = service.create(visitor)

        assertEquals(7L, mandate.originListingId)
    }

    @Test
    fun `another city or listing type creates a second mandate`() {
        givenCustomer()
        doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
        givenExistingSearch(null)

        val mandate = service.create(visitor)

        assertEquals(1L, mandate.id)
        assertEquals(2370201L, mandate.cityId)
        verify(eventPublisher).publishEvent(MandateCreatedEvent(mandateId = 1L, tenantId = 1L))
        verify(eventPublisher, never()).publishEvent(
            ExistingSearchInterestEvent(mandateId = 42L, listingId = 7L, tenantId = 1L, accepted = true),
        )
    }

    @Test
    fun `a fourth new search within 24 hours is refused`() {
        givenCustomer()
        doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
        givenExistingSearch(null)
        doReturn(3L).whenever(dao).countByCustomerIdAndMandateTypeAndCreatedAtAfter(any(), any(), any())

        val ex = assertFailsWith<ConflictException> { service.create(visitor) }

        assertEquals(ErrorCode.MANDATE_RATE_LIMITED, ex.error.code)
        verify(dao, never()).save(any())
    }

    @Test
    fun `attaching is not capped`() {
        givenCustomer()
        doReturn(OriginListing(7L, 70L, true, criteria)).whenever(originListingResolver).resolve(7L)
        givenExistingSearch(MandateEntity(id = 42L, customerId = 10L, cityId = 2370201L))
        doReturn(3L).whenever(dao).countByCustomerIdAndMandateTypeAndCreatedAtAfter(any(), any(), any())

        assertEquals(42L, service.create(visitor).id)
    }

    @Test
    fun `a fourth new search from the wizard is refused`() {
        givenCustomer()
        doReturn(3L).whenever(dao).countByCustomerIdAndMandateTypeAndCreatedAtAfter(any(), any(), any())

        val ex = assertFailsWith<ConflictException> {
            service.create(CreateMandateRequest(mandateType = MandateType.SEARCH, email = visitor.email))
        }

        assertEquals(ErrorCode.MANDATE_RATE_LIMITED, ex.error.code)
        verify(dao, never()).save(any())
    }

    @Test
    fun `AC8 - the new-search cap follows the configured value`() {
        val configured = service(maxNewSearchesPerDay = 5)
        givenCustomer()

        doReturn(4L).whenever(dao).countByCustomerIdAndMandateTypeAndCreatedAtAfter(any(), any(), any())
        assertEquals(1L, configured.create(CreateMandateRequest(mandateType = MandateType.SEARCH, email = visitor.email)).id)

        doReturn(5L).whenever(dao).countByCustomerIdAndMandateTypeAndCreatedAtAfter(any(), any(), any())
        val ex = assertFailsWith<ConflictException> {
            configured.create(CreateMandateRequest(mandateType = MandateType.SEARCH, email = visitor.email))
        }

        assertEquals(ErrorCode.MANDATE_RATE_LIMITED, ex.error.code)
    }

    @Test
    fun `a listing mandate is not capped`() {
        givenCustomer()
        doReturn(3L).whenever(dao).countByCustomerIdAndMandateTypeAndCreatedAtAfter(any(), any(), any())

        val mandate = service.create(CreateMandateRequest(mandateType = MandateType.LISTING, email = visitor.email))

        assertEquals(1L, mandate.id)
        verify(dao, never()).countByCustomerIdAndMandateTypeAndCreatedAtAfter(any(), any(), any())
    }

    @Test
    fun `create stores the documents of a sale whatever its type`() {
        givenCustomer()

        val mandate = service.create(
            CreateMandateRequest(
                mandateType = MandateType.SEARCH,
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = PropertyType.HOUSE,
                titleDocuments = listOf(TitleDocumentType.SURVEY_PLAN),
                ownershipDocuments = listOf(
                    TitleDocumentType.LAND_TITLE,
                    TitleDocumentType.LAND_TITLE,
                    TitleDocumentType.UNKNOWN,
                ),
            ),
        )

        assertEquals(listOf(TitleDocumentType.SURVEY_PLAN), mandate.titleDocuments)
        assertEquals(listOf(TitleDocumentType.LAND_TITLE), mandate.ownershipDocuments)
    }

    @Test
    fun `create keeps no documents for a rental`() {
        givenCustomer()

        val mandate = service.create(
            CreateMandateRequest(
                mandateType = MandateType.SEARCH,
                listingType = ListingType.RENTAL,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = PropertyType.HOUSE,
                titleDocuments = listOf(TitleDocumentType.LAND_TITLE),
                ownershipDocuments = listOf(TitleDocumentType.SURVEY_PLAN),
            ),
        )

        assertEquals(emptyList(), mandate.titleDocuments)
        assertEquals(emptyList(), mandate.ownershipDocuments)
    }

    @BeforeTest
    fun setUp() {
        TenantContext.set(1L)
        doReturn(now).whenever(clock).millis()
        doAnswer { it.getArgument<MandateEntity>(0) }.whenever(dao).save(any())
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    @Test
    fun `closeOnOffer closes both mandates at the offer's price`() {
        doReturn(mandate(MandateStatus.UNDER_OFFER, Date(now - 10 * day))).whenever(dao).findByIdForUpdate(1L)
        doReturn(mandate(MandateStatus.UNDER_OFFER, Date(now - 4 * day)).copy(id = 2L))
            .whenever(dao).findByIdForUpdate(2L)

        val closed = service.closeOnOffer(1L, 2L, offerId = 8007L, finalPrice = 245000L, now = Date(now))

        assertEquals(listOf(MandateStatus.CLOSED, MandateStatus.CLOSED), closed.map { it.status })
        assertEquals(listOf(245000L, 245000L), closed.map { it.finalPrice })
        assertEquals(listOf(8007L, 8007L), closed.map { it.dealOfferId })
        assertEquals(listOf(Date(now), Date(now)), closed.map { it.closedAt })
        assertEquals(listOf(Date(now), Date(now)), closed.map { it.modifiedAt })
        verify(dao, times(2)).save(any())
    }

    @Test
    fun `closeOnOffer ages each mandate from its own approval`() {
        doReturn(mandate(MandateStatus.UNDER_OFFER, Date(now - 12 * day - 3_600_000)))
            .whenever(dao).findByIdForUpdate(1L)
        doReturn(mandate(MandateStatus.UNDER_OFFER, Date(now - 60_000)).copy(id = 2L))
            .whenever(dao).findByIdForUpdate(2L)

        val closed = service.closeOnOffer(1L, 2L, offerId = 8007L, finalPrice = 245000L, now = Date(now))

        assertEquals(listOf(12, 0), closed.map { it.age })
    }

    @Test
    fun `closeOnOffer locks the mandates in ascending id order`() {
        doReturn(mandate(MandateStatus.UNDER_OFFER)).whenever(dao).findByIdForUpdate(1L)
        doReturn(mandate(MandateStatus.UNDER_OFFER).copy(id = 2L)).whenever(dao).findByIdForUpdate(2L)

        service.closeOnOffer(2L, 1L, offerId = 8007L, finalPrice = 245000L, now = Date(now))

        inOrder(dao) {
            verify(dao).findByIdForUpdate(1L)
            verify(dao).findByIdForUpdate(2L)
        }
    }

    @Test
    fun `closeOnOffer refuses either mandate not under offer and writes nothing`() {
        doReturn(mandate(MandateStatus.UNDER_OFFER)).whenever(dao).findByIdForUpdate(1L)
        doReturn(mandate(MandateStatus.APPROVED).copy(id = 2L)).whenever(dao).findByIdForUpdate(2L)

        val exception = assertFailsWith<ConflictException> {
            service.closeOnOffer(1L, 2L, offerId = 8007L, finalPrice = 245000L, now = Date(now))
        }

        assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, exception.error.code)
        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any())
    }

    @Test
    fun `closeOnOffer not found`() {
        doReturn(null).whenever(dao).findByIdForUpdate(1L)
        doReturn(mandate(MandateStatus.UNDER_OFFER).copy(id = 2L)).whenever(dao).findByIdForUpdate(2L)

        val exception = assertFailsWith<NotFoundException> {
            service.closeOnOffer(1L, 2L, offerId = 8007L, finalPrice = 245000L, now = Date(now))
        }

        assertEquals(ErrorCode.MANDATE_NOT_FOUND, exception.error.code)
        verify(dao, never()).save(any())
    }

    @Test
    fun `closeOnOffer publishes one event per mandate`() {
        doReturn(mandate(MandateStatus.UNDER_OFFER)).whenever(dao).findByIdForUpdate(1L)
        doReturn(mandate(MandateStatus.UNDER_OFFER).copy(id = 2L)).whenever(dao).findByIdForUpdate(2L)

        service.closeOnOffer(1L, 2L, offerId = 8007L, finalPrice = 245000L, now = Date(now))

        val events = argumentCaptor<MandateClosedEvent>()
        verify(eventPublisher, times(2)).publishEvent(events.capture())
        assertEquals(listOf(1L, 2L), events.allValues.map { it.mandateId })
        assertEquals(listOf(1L, 1L), events.allValues.map { it.tenantId })
    }

    @Test
    fun `cancel - publishes the event`() {
        givenMandate(mandate(MandateStatus.ASSIGNED))

        val cancelled = service.cancel(1L, CancelMandateRequest(cancellationReason = "  "))

        assertEquals(MandateStatus.CANCELLED, cancelled.status)
        assertEquals(null, cancelled.cancellationReason)
        assertEquals(null, cancelled.age)
        val event = argumentCaptor<MandateClosedEvent>()
        verify(eventPublisher).publishEvent(event.capture())
        assertEquals(MandateClosedEvent(mandateId = 1L, tenantId = 1L), event.firstValue)
    }

    @Test
    fun `cancel - cancels its contract before locking the mandate`() {
        givenMandate(mandate(MandateStatus.PENDING_APPROVAL).copy(contractId = "c-1"))

        service.cancel(1L, CancelMandateRequest())

        val order = inOrder(mandateContractService, dao)
        order.verify(mandateContractService).cancel("c-1")
        order.verify(dao).findByIdForUpdate(1L)
        verify(mandateContractService, times(1)).cancel(any())
    }

    @Test
    fun `cancel - also cancels the contract linked meanwhile`() {
        doReturn(mandate(MandateStatus.ASSIGNED).copy(contractId = "c-2")).whenever(dao).findByIdForUpdate(1L)
        doReturn(emptyList<Any>()).whenever(assignmentDao).findByMandateAndStatusIn(any(), any())

        service.cancel(1L, CancelMandateRequest())

        verify(mandateContractService).cancel("c-2")
        verify(mandateContractService, times(1)).cancel(any())
    }

    @Test
    fun `cancel - without contract`() {
        givenMandate(mandate(MandateStatus.ASSIGNED))

        service.cancel(1L, CancelMandateRequest())

        verify(mandateContractService, never()).cancel(any())
    }

    @Test
    fun `cancel - already closed`() {
        givenMandate(mandate(MandateStatus.CLOSED))

        assertFailsWith<ConflictException> { service.cancel(1L, CancelMandateRequest()) }
        verify(eventPublisher, never()).publishEvent(any())
    }

    @Test
    fun `contract signed - approves the mandate and publishes the event`() {
        doReturn(1L).whenever(dao).findIdByContractId("c-1")
        doReturn(mandate(MandateStatus.PENDING_APPROVAL)).whenever(dao).findByIdForUpdate(1L)

        val approved = service.onContractSigned("c-1")

        assertEquals(MandateStatus.APPROVED, approved?.status)
        assertEquals(now, approved?.approvedAt?.time)
        val event = argumentCaptor<MandateApprovedEvent>()
        verify(eventPublisher).publishEvent(event.capture())
        assertEquals(MandateApprovedEvent(mandateId = 1L, tenantId = 1L), event.firstValue)
    }

    @Test
    fun `contract signed - a mandate no longer waiting for approval is left as is`() {
        doReturn(1L).whenever(dao).findIdByContractId("c-1")
        doReturn(mandate(MandateStatus.CANCELLED)).whenever(dao).findByIdForUpdate(1L)

        assertNull(service.onContractSigned("c-1"))
        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any())
    }

    @Test
    fun `contract signed - a contract without mandate`() {
        doReturn(null).whenever(dao).findIdByContractId("c-1")

        assertNull(service.onContractSigned("c-1"))
        verify(dao, never()).findByIdForUpdate(any())
        verify(eventPublisher, never()).publishEvent(any())
    }

    @Test
    fun `contract signed - the mandate is locked before it's loaded`() {
        doReturn(1L).whenever(dao).findIdByContractId("c-1")
        doReturn(mandate(MandateStatus.PENDING_APPROVAL)).whenever(dao).findByIdForUpdate(1L)

        service.onContractSigned("c-1")

        verify(dao, never()).findByContractId(any())
        verify(dao, never()).findById(any())
    }

    @Test
    fun `update - locks the contract, then the mandate`() {
        givenMandate(mandate(MandateStatus.ASSIGNED).copy(contractId = "c-1"))

        val updated = service.update(1L, UpdateMandateRequest(comments = "Vue mer"))

        assertEquals(MandateStatus.ASSIGNED, updated.status)
        assertEquals("Vue mer", updated.comments)
        val order = inOrder(mandateContractService, dao)
        order.verify(mandateContractService).lock("c-1")
        order.verify(dao).findByIdForUpdate(1L)
        verify(dao, never()).findById(any())
        verify(mandateContractService, never()).cancel(any())
    }

    @Test
    fun `update - waiting for approval, its contract is cancelled and it's back to assigned`() {
        givenMandate(mandate(MandateStatus.PENDING_APPROVAL).copy(contractId = "c-1"))

        val updated = service.update(1L, UpdateMandateRequest(comments = "Vue mer"))

        assertEquals(MandateStatus.ASSIGNED, updated.status)
        assertEquals("c-1", updated.contractId)
        verify(mandateContractService).cancel("c-1")
    }

    @Test
    fun `update - without contract`() {
        givenMandate(mandate(MandateStatus.PENDING_ASSIGNMENT))

        val updated = service.update(1L, UpdateMandateRequest(comments = "Vue mer"))

        assertEquals(MandateStatus.PENDING_ASSIGNMENT, updated.status)
        verify(mandateContractService, never()).lock(any())
        verify(mandateContractService, never()).cancel(any())
    }

    @Test
    fun `update - approved`() {
        givenMandate(mandate(MandateStatus.APPROVED).copy(contractId = "c-1"))

        val ex = assertFailsWith<ConflictException> { service.update(1L, UpdateMandateRequest()) }

        assertEquals(ErrorCode.MANDATE_ALREADY_APPROVED, ex.error.code)
        verify(dao, never()).save(any())
        verify(mandateContractService, never()).cancel(any())
    }

    @Test
    fun `update - closed or cancelled`() {
        listOf(MandateStatus.CLOSED, MandateStatus.CANCELLED).forEach { status ->
            givenMandate(mandate(status))

            val ex = assertFailsWith<ConflictException> { service.update(1L, UpdateMandateRequest()) }

            assertEquals(ErrorCode.MANDATE_ALREADY_CLOSED, ex.error.code)
        }
        verify(dao, never()).save(any())
    }

    @Test
    fun `update - contract replaced since it was locked`() {
        doReturn("c-1").whenever(dao).findContractIdById(1L)
        doReturn(mandate(MandateStatus.PENDING_APPROVAL).copy(contractId = "c-2")).whenever(dao).findByIdForUpdate(1L)

        val ex = assertFailsWith<ConflictException> { service.update(1L, UpdateMandateRequest()) }

        assertEquals(ErrorCode.MANDATE_VERSION_CONFLICT, ex.error.code)
        verify(dao, never()).save(any())
        verify(mandateContractService, never()).cancel(any())
    }

    @Test
    fun `update stores the documents of a sale whatever its type`() {
        givenMandate(mandate(MandateStatus.ASSIGNED))

        val updated = service.update(
            1L,
            UpdateMandateRequest(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = PropertyType.HOUSE,
                titleDocuments = listOf(TitleDocumentType.SURVEY_PLAN),
                ownershipDocuments = listOf(
                    TitleDocumentType.LAND_TITLE,
                    TitleDocumentType.LAND_TITLE,
                    TitleDocumentType.UNKNOWN,
                ),
            ),
        )

        assertEquals(listOf(TitleDocumentType.SURVEY_PLAN), updated.titleDocuments)
        assertEquals(listOf(TitleDocumentType.LAND_TITLE), updated.ownershipDocuments)
    }

    @Test
    fun `update keeps no documents for a rental`() {
        givenMandate(mandate(MandateStatus.ASSIGNED))

        val updated = service.update(
            1L,
            UpdateMandateRequest(
                listingType = ListingType.RENTAL,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = PropertyType.LAND,
                titleDocuments = listOf(TitleDocumentType.LAND_TITLE),
                ownershipDocuments = listOf(TitleDocumentType.SURVEY_PLAN),
            ),
        )

        assertEquals(emptyList(), updated.titleDocuments)
        assertEquals(emptyList(), updated.ownershipDocuments)
    }

    @Test
    fun `approved notification - sent to the agent`() {
        val mandate = mandate(MandateStatus.APPROVED).copy(customerId = 10L, agentId = 20L, contractId = "c-1")
        val contract = ContractEntity(id = "c-1")
        val customer = CustomerEntity(id = 10L)
        val agent = AgentEntity(id = 20L)
        doReturn(Optional.of(mandate)).whenever(dao).findById(1L)
        doReturn(contract).whenever(contractService).findById("c-1")
        doReturn(customer).whenever(customerService).findById(10L)
        doReturn(agent).whenever(agentService).findById(20L)

        assertTrue(service.sendApprovedNotification(1L))

        verify(approvedNotifier).send(mandate, contract, customer, agent)
    }

    @Test
    fun `approved notification - not sent once the mandate has moved on`() {
        val mandate = mandate(MandateStatus.CLOSED).copy(agentId = 20L, contractId = "c-1")
        doReturn(Optional.of(mandate)).whenever(dao).findById(1L)

        assertFalse(service.sendApprovedNotification(1L))

        verifyNoInteractions(approvedNotifier)
    }

    @Test
    fun `approved notification - not sent without agent`() {
        val mandate = mandate(MandateStatus.APPROVED).copy(contractId = "c-1")
        doReturn(Optional.of(mandate)).whenever(dao).findById(1L)

        assertFalse(service.sendApprovedNotification(1L))

        verifyNoInteractions(approvedNotifier)
    }

    @Test
    fun `AC2 - a closed listing's co-brokerage reads its recorded share`() {
        val mandate = MandateEntity(
            id = 1L,
            status = MandateStatus.CLOSED,
            mandateType = MandateType.LISTING,
            listingType = ListingType.RENTAL,
            contractId = "c-1",
            price = 300_000,
            leaseTerm = 12,
            currencyCode = "XAF",
            coBrokerageRate = 50,
        )
        doReturn(
            EarnedCommissionEntity(
                mandateId = 1L,
                agentId = 20L,
                listingType = ListingType.RENTAL,
                commissionRate = BigDecimal("8.33"),
                base = 3_600_000,
                leaseTerm = 12,
                currencyCode = "XAF",
                commissionAmount = 300_000,
                coBrokerageRate = 50,
                coBrokerageShare = 150_000,
                earnedAmount = 150_000,
            ),
        ).whenever(earnedCommissionDao).findByMandateId(1L)

        assertEquals(
            CoBrokerage(50, Money(150_000, "XAF"), Money(3_600_000, "XAF")),
            service.coBrokerage(mandate),
        )
    }

    @Test
    fun `AC2 - a closed listing with no recorded share reads the share rate alone`() {
        val mandate = MandateEntity(
            id = 1L,
            status = MandateStatus.CLOSED,
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            contractId = "c-1",
            price = 250_000_000,
            currencyCode = "XAF",
            coBrokerageRate = 40,
        )
        doReturn(
            EarnedCommissionEntity(
                mandateId = 1L,
                agentId = 20L,
                listingType = ListingType.SALE,
                commissionRate = BigDecimal("5"),
                base = 240_000_000,
                currencyCode = "XAF",
                commissionAmount = 12_000_000,
                earnedAmount = 12_000_000,
            ),
        ).whenever(earnedCommissionDao).findByMandateId(1L)

        assertEquals(CoBrokerage(40), service.coBrokerage(mandate))
    }

    @Test
    fun `AC2 - a closed listing with no record reads the share rate alone`() {
        val mandate = MandateEntity(
            id = 1L,
            status = MandateStatus.CLOSED,
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            contractId = "c-1",
            price = 250_000_000,
            currencyCode = "XAF",
            coBrokerageRate = 50,
        )
        doReturn(null).whenever(earnedCommissionDao).findByMandateId(1L)

        assertEquals(CoBrokerage(50), service.coBrokerage(mandate))
    }

    @Test
    fun `AC4 - the recorded commission is read only for a closed mandate`() {
        val record = EarnedCommissionEntity(mandateId = 1L, agentId = 20L)
        doReturn(record).whenever(earnedCommissionDao).findByMandateId(1L)

        assertEquals(record, service.earnedCommission(MandateEntity(id = 1L, status = MandateStatus.CLOSED, agentId = 20L)))
        assertNull(service.earnedCommission(MandateEntity(id = 1L, status = MandateStatus.APPROVED, agentId = 20L)))
        verify(earnedCommissionDao).findByMandateId(1L) // Once: the open mandate queried nothing
    }

    @Test
    fun `visit fee - the mandate's own`() {
        val mandate = mandate(MandateStatus.APPROVED).copy(visitFeeAmount = 5000, visitFeeCurrency = "XAF")

        assertEquals(Money(5000, "XAF"), service.visitFee(mandate))
        verify(contractService, never()).findByIdOrNull(any())
    }

    @Test
    fun `visit fee - none`() {
        assertEquals(Money(), service.visitFee(mandate(MandateStatus.APPROVED)))
    }

    // A mandate written before #835, or outside the API: the amount may be set but its currency blank
    @Test
    fun `visit fee - a legacy blank currency is no fee`() {
        val mandate = mandate(MandateStatus.APPROVED).copy(visitFeeAmount = 5000)

        assertEquals(Money(), service.visitFee(mandate))
    }

    @Test
    fun `markUnderOffer moves an approved mandate`() {
        doReturn(mandate(MandateStatus.APPROVED)).whenever(dao).findByIdForUpdate(1L)

        val updated = service.markUnderOffer(1L)

        assertEquals(MandateStatus.UNDER_OFFER, updated.status)
        assertEquals(Date(now), updated.modifiedAt)
        verify(dao).save(any())
    }

    @Test
    fun `markUnderOffer refuses another status`() {
        doReturn(mandate(MandateStatus.ASSIGNED)).whenever(dao).findByIdForUpdate(1L)

        val ex = assertFailsWith<ConflictException> { service.markUnderOffer(1L) }

        assertEquals(ErrorCode.MANDATE_NOT_APPROVED, ex.error.code)
        verify(dao, never()).save(any())
    }

    @Test
    fun `markUnderOffer - another tenant is not found`() {
        doReturn(null).whenever(dao).findByIdForUpdate(9L)

        val ex = assertFailsWith<NotFoundException> { service.markUnderOffer(9L) }

        assertEquals(ErrorCode.MANDATE_NOT_FOUND, ex.error.code)
    }

    @Test
    fun `returnToApproved reopens an under-offer mandate`() {
        val approved = Date(now - day)
        doReturn(mandate(MandateStatus.UNDER_OFFER, approvedAt = approved)).whenever(dao).findByIdForUpdate(1L)

        val updated = service.returnToApproved(1L, Date(now))

        assertEquals(MandateStatus.APPROVED, updated.status)
        assertEquals(Date(now), updated.modifiedAt)
        assertEquals(approved, updated.approvedAt)
        verify(dao).save(any())
    }

    @Test
    fun `returnToApproved refuses a mandate not under offer and writes nothing`() {
        listOf(MandateStatus.APPROVED, MandateStatus.CLOSED, MandateStatus.CANCELLED).forEach { status ->
            doReturn(mandate(status)).whenever(dao).findByIdForUpdate(1L)

            val ex = assertFailsWith<ConflictException> { service.returnToApproved(1L, Date(now)) }

            assertEquals(ErrorCode.MANDATE_NOT_UNDER_OFFER, ex.error.code)
        }
        verify(dao, never()).save(any())
    }

    @Test
    fun `returnToApproved - an unknown mandate is not found`() {
        doReturn(null).whenever(dao).findByIdForUpdate(9L)

        val ex = assertFailsWith<NotFoundException> { service.returnToApproved(9L, Date(now)) }

        assertEquals(ErrorCode.MANDATE_NOT_FOUND, ex.error.code)
    }

    private fun onboarded() = OnboardedMandate(
        agentId = 20L,
        customerId = 10L,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        listingType = ListingType.RENTAL,
        cityId = 2370201L,
        neighborhoodIds = listOf(11L, 12L),
        propertyType = PropertyType.VILLA,
        rooms = "3",
        area = 120,
        price = 350_000L,
        currencyCode = "XAF",
        securityDeposit = 2,
        advanceRent = 1,
        leaseTerm = 12,
        availableFrom = LocalDate.of(2026, 2, 1),
        attestationText = "Je certifie être propriétaire du bien.",
        attestationSource = "TELEGRAM",
    )

    @Test
    fun `AC7 - createOnboarded saves an active assigned LISTING rental mandate with attestation and no event`() {
        var captured: MandateEntity? = null
        doAnswer { inv ->
            captured = inv.getArgument<MandateEntity>(0)
            captured
        }.whenever(dao).save(any())
        val request = onboarded()
        val at = Date(now)

        val saved = service.createOnboarded(request, at)

        assertEquals(captured, saved)
        assertEquals(MandateStatus.APPROVED, saved.status)
        assertEquals(MandateType.LISTING, saved.mandateType)
        assertEquals(20L, saved.agentId)
        assertEquals(10L, saved.customerId)
        assertEquals(PropertyCategory.RESIDENTIAL, saved.propertyCategory)
        assertEquals(PropertyType.VILLA, saved.propertyType)
        assertEquals(2370201L, saved.cityId)
        assertEquals(listOf(11L, 12L), saved.neighborhoodIds)
        assertEquals("3", saved.rooms)
        assertEquals(120, saved.area)
        assertEquals(350_000L, saved.price)
        assertEquals("XAF", saved.currencyCode)
        assertEquals(PeriodicityType.MONTHLY, saved.pricePeriodicityType)
        assertEquals(2, saved.securityDeposit)
        assertEquals(1, saved.advanceRent)
        assertEquals(12, saved.leaseTerm)
        assertEquals(LocalDate.of(2026, 2, 1), saved.availableFrom)
        assertNull(saved.contractId)
        assertEquals(at, saved.approvedAt)
        assertEquals("Je certifie être propriétaire du bien.", saved.attestationText)
        assertEquals(at, saved.attestedAt)
        assertEquals("TELEGRAM", saved.attestationSource)
        assertEquals(at, saved.createdAt)
        assertEquals(at, saved.modifiedAt)
        assertEquals(50, saved.coBrokerageRate)
        verifyNoInteractions(eventPublisher, contractService, mandateContractService, dispatcher)
    }

    @Test
    fun `AC7 - createOnboarded refuses an invalid deposit or advance`() {
        listOf(
            "securityDeposit" to onboarded().copy(securityDeposit = 25),
            "advanceRent" to onboarded().copy(advanceRent = -1),
        ).forEach { (field, request) ->
            val ex = assertFailsWith<BadRequestException> { service.createOnboarded(request) }

            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, ex.error.code)
            assertEquals(field, ex.error.parameter?.name)
        }
        verify(dao, never()).save(any())
    }

    @Test
    fun `AC7 - createOnboarded prices a sale once without periodicity`() {
        val saved = service.createOnboarded(onboarded().copy(listingType = ListingType.SALE))

        assertEquals(PeriodicityType.NONE, saved.pricePeriodicityType)
    }

    @Test
    fun `AC6 - createOnboarded stores a SALE LISTING mandate with NONE periodicity and null rental terms`() {
        var captured: MandateEntity? = null
        doAnswer { inv ->
            captured = inv.getArgument<MandateEntity>(0)
            captured
        }.whenever(dao).save(any())
        val request = onboarded().copy(
            listingType = ListingType.SALE,
            securityDeposit = null,
            advanceRent = null,
            leaseTerm = null,
            availableFrom = null,
        )
        val at = Date(now)

        val saved = service.createOnboarded(request, at)

        assertEquals(captured, saved)
        assertEquals(MandateStatus.APPROVED, saved.status)
        assertEquals(MandateType.LISTING, saved.mandateType)
        assertEquals(ListingType.SALE, saved.listingType)
        assertEquals(20L, saved.agentId)
        assertEquals(10L, saved.customerId)
        assertEquals(PropertyCategory.RESIDENTIAL, saved.propertyCategory)
        assertEquals(PropertyType.VILLA, saved.propertyType)
        assertEquals(2370201L, saved.cityId)
        assertEquals(listOf(11L, 12L), saved.neighborhoodIds)
        assertEquals("3", saved.rooms)
        assertEquals(120, saved.area)
        assertEquals(350_000L, saved.price)
        assertEquals("XAF", saved.currencyCode)
        assertEquals(PeriodicityType.NONE, saved.pricePeriodicityType)
        assertNull(saved.securityDeposit)
        assertNull(saved.advanceRent)
        assertNull(saved.leaseTerm)
        assertNull(saved.availableFrom)
        assertNull(saved.contractId)
        assertEquals(at, saved.approvedAt)
        assertEquals("Je certifie être propriétaire du bien.", saved.attestationText)
        assertEquals(at, saved.attestedAt)
        assertEquals("TELEGRAM", saved.attestationSource)
        assertEquals(at, saved.createdAt)
        assertEquals(at, saved.modifiedAt)
        assertEquals(50, saved.coBrokerageRate)
        verifyNoInteractions(eventPublisher, contractService, mandateContractService, dispatcher)
    }

    @Test
    fun `AC7 - createOnboarded stores the furnishing and amenities`() {
        var captured: MandateEntity? = null
        doAnswer { inv ->
            captured = inv.getArgument<MandateEntity>(0)
            captured
        }.whenever(dao).save(any())
        val request = onboarded().copy(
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
        val at = Date(now)

        val saved = service.createOnboarded(request, at)

        assertEquals(captured, saved)
        assertEquals(FurnitureType.FULLY_FURNISHED, saved.furnitureType)
        assertTrue(saved.waterMeter)
        assertTrue(saved.dedicatedWaterMeter)
        assertTrue(saved.waterTank)
        assertTrue(saved.waterWell)
        assertTrue(saved.electricityMeter)
        assertTrue(saved.dedicatedElectricityMeter)
        assertTrue(saved.generatorSet)
        assertTrue(saved.solarPanel)
        assertTrue(saved.roadPaved)
        assertTrue(saved.trackAccessibleByCar)
        assertTrue(saved.trackInaccessibleByCar)
        verifyNoInteractions(eventPublisher, contractService, mandateContractService, dispatcher)
    }

    @Test
    fun `AC7 - createOnboarded defaults an unanswered furnishing and amenities to null and false`() {
        val saved = service.createOnboarded(onboarded(), Date(now))

        assertNull(saved.furnitureType)
        assertFalse(saved.waterMeter)
        assertFalse(saved.dedicatedWaterMeter)
        assertFalse(saved.waterTank)
        assertFalse(saved.waterWell)
        assertFalse(saved.electricityMeter)
        assertFalse(saved.dedicatedElectricityMeter)
        assertFalse(saved.generatorSet)
        assertFalse(saved.solarPanel)
        assertFalse(saved.roadPaved)
        assertFalse(saved.trackAccessibleByCar)
        assertFalse(saved.trackInaccessibleByCar)
    }
}
