package com.wutsi.ndopify.mandate.server.service

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateCancellationCode
import com.wutsi.ndopify.mandate.dto.MandateConfirmationState
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.event.MandateCreatedEvent
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.verification.EmailAddress
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.security.server.service.ConfirmedEmailService
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class MandateConfirmationServiceTest {
    companion object {
        private const val NOW = 1_700_000_000_000L
        private const val HOUR = 3_600_000L
    }

    private val dao = mock<MandateRepository>()
    private val confirmedEmailService = mock<ConfirmedEmailService>()
    private val customerService = mock<CustomerService>()
    private val locationService = mock<LocationService>()
    private val eventPublisher = mock<ApplicationEventPublisher>()
    private val clock = Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC)
    private val service = MandateConfirmationService(
        dao = dao,
        confirmedEmailService = confirmedEmailService,
        customerService = customerService,
        locationService = locationService,
        clock = clock,
        eventPublisher = eventPublisher,
        ttlHoursValue = 72,
    )

    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible", email = "Ray.Sponsible@gmail.com"),
    )

    @BeforeTest
    fun setUp() {
        TenantContext.set(1L)
        doReturn(customer).whenever(customerService).findById(10L)
        doReturn(LocationEntity(id = 2370201L, name = "Yaoundé")).whenever(locationService).findByIdOrNull(2370201L)
        doReturn(LocationEntity(id = 111L, name = "Bastos")).whenever(locationService).findByIdOrNull(111L)
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    private fun mandate(
        status: MandateStatus = MandateStatus.PENDING_CONFIRMATION,
        expiresAt: Date? = Date(NOW + 72 * HOUR),
        confirmedAt: Date? = null,
        hash: String? = "hash",
    ) = MandateEntity(
        id = 1L,
        tenantId = 1L,
        customerId = 10L,
        status = status,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
        cityId = 2370201L,
        neighborhoodIds = listOf(111L),
        price = 250_000L,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        confirmationTokenHash = hash,
        confirmationExpiresAt = expiresAt,
        confirmationConfirmedAt = confirmedAt,
    )

    @Test
    fun `newToken is opaque, URL-safe and unique per call`() {
        val first = service.newToken()
        val second = service.newToken()

        assertEquals(43, first.raw.length)
        assertTrue(first.raw.matches(Regex("[A-Za-z0-9_-]{43}")))
        assertEquals(64, first.hash.length)
        assertNotEquals(first.raw, second.raw)
        assertNotEquals(first.hash, second.hash)
    }

    @Test
    fun `expiresAt is the configured 72 hours after now`() {
        assertEquals(Date(NOW + 72 * HOUR), service.expiresAt(Date(NOW)))
        assertEquals(72, service.ttlHours)
    }

    @Test
    fun `lookup - READY for an open request, with the masked address and the recap`() {
        val token = service.newToken()
        doReturn(mandate(hash = token.hash)).whenever(dao).findByConfirmationTokenHash(token.hash)

        val confirmation = service.lookup(token.raw)

        assertEquals(MandateConfirmationState.READY, confirmation.state)
        assertEquals(1L, confirmation.mandateId)
        assertEquals(MandateType.SEARCH, confirmation.mandateType)
        assertEquals(ListingType.RENTAL, confirmation.listingType)
        assertEquals("Yaoundé", confirmation.cityName)
        assertEquals("Bastos", confirmation.neighborhoodName)
        assertEquals(250_000L, confirmation.price.amount)
        assertEquals("XAF", confirmation.price.currency)
        assertEquals("ra•••@gmail.com", confirmation.maskedEmail)
        assertEquals(72, confirmation.ttlHours)
    }

    @Test
    fun `lookup - ALREADY_CONFIRMED once the address is confirmed`() {
        val token = service.newToken()
        doReturn(mandate(status = MandateStatus.PENDING_ASSIGNMENT, confirmedAt = Date(NOW - HOUR), hash = token.hash))
            .whenever(dao).findByConfirmationTokenHash(token.hash)

        assertEquals(MandateConfirmationState.ALREADY_CONFIRMED, service.lookup(token.raw).state)
    }

    @Test
    fun `lookup - EXPIRED past the window`() {
        val token = service.newToken()
        doReturn(mandate(expiresAt = Date(NOW - 1), hash = token.hash))
            .whenever(dao).findByConfirmationTokenHash(token.hash)

        assertEquals(MandateConfirmationState.EXPIRED, service.lookup(token.raw).state)
    }

    @Test
    fun `lookup - EXPIRED when the mandate left PENDING_CONFIRMATION`() {
        val token = service.newToken()
        doReturn(mandate(status = MandateStatus.CANCELLED, hash = token.hash))
            .whenever(dao).findByConfirmationTokenHash(token.hash)

        assertEquals(MandateConfirmationState.EXPIRED, service.lookup(token.raw).state)
    }

    @Test
    fun `lookup - unknown and blank tokens are 404`() {
        doReturn(null).whenever(dao).findByConfirmationTokenHash(any())

        assertEquals(
            ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND,
            assertFailsWith<NotFoundException> { service.lookup("unknown") }.error.code,
        )
        assertEquals(
            ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND,
            assertFailsWith<NotFoundException> { service.lookup("  ") }.error.code,
        )
    }

    @Test
    fun `confirm - transitions the mandate, records the address and publishes the dispatch event`() {
        val token = service.newToken()
        val pending = mandate(hash = token.hash)
        doReturn(pending).whenever(dao).findByConfirmationTokenHashForUpdate(token.hash)
        doAnswer { it.getArgument<MandateEntity>(0) }.whenever(dao).save(any())

        val confirmed = service.confirm(token.raw)

        assertEquals(MandateStatus.PENDING_ASSIGNMENT, confirmed.status)
        assertEquals(Date(NOW), confirmed.confirmationConfirmedAt)
        verify(confirmedEmailService).confirm("Ray.Sponsible@gmail.com")
        val event = argumentCaptor<MandateCreatedEvent>()
        verify(eventPublisher).publishEvent(event.capture())
        assertEquals(MandateCreatedEvent(mandateId = 1L, tenantId = 1L), event.firstValue)
    }

    @Test
    fun `confirm - a used link is 409 and saves nothing`() {
        val token = service.newToken()
        doReturn(mandate(status = MandateStatus.PENDING_ASSIGNMENT, confirmedAt = Date(NOW - HOUR), hash = token.hash))
            .whenever(dao).findByConfirmationTokenHashForUpdate(token.hash)

        val ex = assertFailsWith<ConflictException> { service.confirm(token.raw) }

        assertEquals(ErrorCode.MANDATE_ALREADY_CONFIRMED, ex.error.code)
        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any())
    }

    @Test
    fun `confirm - an expired link is 409 and saves nothing`() {
        val token = service.newToken()
        doReturn(mandate(expiresAt = Date(NOW - 1), hash = token.hash))
            .whenever(dao).findByConfirmationTokenHashForUpdate(token.hash)

        val ex = assertFailsWith<ConflictException> { service.confirm(token.raw) }

        assertEquals(ErrorCode.MANDATE_CONFIRMATION_EXPIRED, ex.error.code)
        verify(dao, never()).save(any())
    }

    @Test
    fun `confirm - unknown and blank tokens are 404`() {
        doReturn(null).whenever(dao).findByConfirmationTokenHashForUpdate(any())

        assertEquals(
            ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND,
            assertFailsWith<NotFoundException> { service.confirm("unknown") }.error.code,
        )
        assertEquals(
            ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND,
            assertFailsWith<NotFoundException> { service.confirm("") }.error.code,
        )
    }

    @Test
    fun `confirm(mandate) - re-locks by id and confirms a PENDING_CONFIRMATION mandate`() {
        val pending = mandate()
        doReturn(pending).whenever(dao).findByIdForUpdate(1L)
        doAnswer { it.getArgument<MandateEntity>(0) }.whenever(dao).save(any())

        val confirmed = service.confirm(pending)

        assertEquals(MandateStatus.PENDING_ASSIGNMENT, confirmed.status)
        verify(dao).findByIdForUpdate(1L)
        verify(confirmedEmailService).confirm("Ray.Sponsible@gmail.com")
        val event = argumentCaptor<MandateCreatedEvent>()
        verify(eventPublisher).publishEvent(event.capture())
        assertEquals(MandateCreatedEvent(mandateId = 1L, tenantId = 1L), event.firstValue)
    }

    @Test
    fun `confirm(mandate) - is a no-op on any other status`() {
        val assigned = mandate(status = MandateStatus.PENDING_ASSIGNMENT)
        doReturn(assigned).whenever(dao).findByIdForUpdate(1L)

        val returned = service.confirm(assigned)

        assertEquals(MandateStatus.PENDING_ASSIGNMENT, returned.status)
        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any())
    }

    @Test
    fun `expired lists the PENDING_CONFIRMATION mandates past their window`() {
        doReturn(listOf(mandate(), mandate().copy(id = 2L)))
            .whenever(dao).findByStatusAndConfirmationExpiresAtBefore(MandateStatus.PENDING_CONFIRMATION, Date(NOW))

        assertEquals(listOf(1L, 2L), service.expired())
    }

    @Test
    fun `expire cancels an unconfirmed mandate with the EXPIRED code`() {
        val pending = mandate()
        doReturn(pending).whenever(dao).findByIdForUpdate(1L)

        service.expire(1L)

        val saved = argumentCaptor<MandateEntity>()
        verify(dao).save(saved.capture())
        assertEquals(MandateStatus.CANCELLED, saved.firstValue.status)
        assertEquals(MandateCancellationCode.EXPIRED, saved.firstValue.cancellationCode)
        assertEquals(Date(NOW), saved.firstValue.closedAt)
    }

    @Test
    fun `expire leaves any other status untouched`() {
        doReturn(mandate(status = MandateStatus.PENDING_ASSIGNMENT)).whenever(dao).findByIdForUpdate(1L)

        service.expire(1L)

        verify(dao, never()).save(any())
    }

    @Test
    fun `the raw token is never logged`() {
        val token = service.newToken()
        val logger = LoggerFactory.getLogger(MandateConfirmationService::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            doReturn(mandate(hash = token.hash)).whenever(dao).findByConfirmationTokenHash(token.hash)
            service.lookup(token.raw)
        } finally {
            logger.detachAppender(appender)
        }

        assertTrue(appender.list.none { it.formattedMessage.contains(token.raw) })
    }

    @Test
    fun `a mandate without a window is expired`() {
        val token = service.newToken()
        doReturn(mandate(expiresAt = null, hash = token.hash)).whenever(dao).findByConfirmationTokenHash(token.hash)

        assertEquals(MandateConfirmationState.EXPIRED, service.lookup(token.raw).state)
    }

    @Test
    fun `lookup never returns the plaintext address nor the token`() {
        val token = service.newToken()
        doReturn(mandate(hash = token.hash)).whenever(dao).findByConfirmationTokenHash(token.hash)

        val confirmation = service.lookup(token.raw)

        assertTrue(!confirmation.maskedEmail.contains("Ray.Sponsible", ignoreCase = true))
        assertEquals(EmailAddress.mask("ray.sponsible@gmail.com"), confirmation.maskedEmail)
    }
}
