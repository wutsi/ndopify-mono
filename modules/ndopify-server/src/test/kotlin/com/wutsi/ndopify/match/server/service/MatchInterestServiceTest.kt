package com.wutsi.ndopify.match.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.match.server.event.MatchInterestAcceptedEvent
import com.wutsi.ndopify.match.server.event.MatchProposedEvent
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import org.springframework.context.ApplicationEventPublisher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MatchInterestServiceTest {
    private val matchService = mock<MatchService>()
    private val mandateService = mock<MandateService>()
    private val eventPublisher = mock<ApplicationEventPublisher>()
    private val service = MatchInterestService(
        matchService,
        mandateService,
        eventPublisher,
        DefaultKVLogger(),
    )

    private fun match(
        mandateStatus: MandateStatus = MandateStatus.APPROVED,
        status: MatchStatus = MatchStatus.ACCEPTED,
    ) = MatchEntity(
        id = 9L,
        tenantId = 1L,
        mandate = MandateEntity(id = 1L, tenantId = 1L, customerId = 10L, agentId = 20L, status = mandateStatus),
        listing = ListingEntity(id = 2L),
        status = status,
    )

    @Test
    fun `AC1 - a changed interest e-mails the customer and sends no agent notification`() {
        doReturn(Interest(match(), true)).whenever(matchService).acceptInterest(1L, 2L)

        assertEquals(9L, service.registerInterest(1L, 2L))

        verify(eventPublisher).publishEvent(MatchInterestAcceptedEvent(9L, 1L))
    }

    @Test
    fun `an already accepted match is neither notified nor e-mailed`() {
        doReturn(Interest(match(mandateStatus = MandateStatus.ASSIGNED), false)).whenever(matchService).acceptInterest(1L, 2L)

        service.registerInterest(1L, 2L)

        verify(eventPublisher, never()).publishEvent(any<MatchInterestAcceptedEvent>())
    }

    @Test
    fun `AC1 - a proposed interest e-mails the customer, never the agent`() {
        doReturn(Interest(match(status = MatchStatus.PROPOSED), true)).whenever(matchService).proposeInterest(1L, 2L)

        assertEquals(9L, service.proposeInterest(1L, 2L))

        verify(eventPublisher).publishEvent(MatchProposedEvent(listOf(9L), 1L))
        verify(eventPublisher, never()).publishEvent(any<MatchInterestAcceptedEvent>())
    }

    @Test
    fun `an already proposed match is not e-mailed again`() {
        doReturn(Interest(match(status = MatchStatus.PROPOSED), false)).whenever(matchService).proposeInterest(1L, 2L)

        assertEquals(9L, service.proposeInterest(1L, 2L))

        verify(eventPublisher, never()).publishEvent(any<MatchProposedEvent>())
    }

    @Test
    fun `nothing is proposed when nothing can be`() {
        doReturn(null as Interest?).whenever(matchService).proposeInterest(1L, 2L)

        assertNull(service.proposeInterest(1L, 2L))

        verify(eventPublisher, never()).publishEvent(any())
    }

    @Test
    fun `AC6 - proposeOrigin accepts the origin and e-mails the customer, never the agent`() {
        doReturn(approvedMandate(originListingId = 2L)).whenever(mandateService).findByIdOrNull(1L)
        doReturn(Interest(match(), true)).whenever(matchService).acceptInterest(1L, 2L)

        assertEquals(9L, service.proposeOrigin(1L))

        verify(eventPublisher).publishEvent(MatchInterestAcceptedEvent(9L, 1L))
    }

    @Test
    fun `no origin, nothing accepted`() {
        doReturn(approvedMandate(originListingId = null)).whenever(mandateService).findByIdOrNull(1L)

        assertNull(service.proposeOrigin(1L))

        verify(matchService, never()).acceptInterest(any(), any())
    }

    @Test
    fun `a sold listing is not accepted`() {
        doReturn(approvedMandate(originListingId = 2L)).whenever(mandateService).findByIdOrNull(1L)
        doReturn(null as Interest?).whenever(matchService).acceptInterest(1L, 2L)

        assertNull(service.proposeOrigin(1L))
    }

    private fun approvedMandate(originListingId: Long?) = MandateEntity(
        id = 1L,
        tenantId = 1L,
        customerId = 10L,
        agentId = 20L,
        originListingId = originListingId,
        status = MandateStatus.APPROVED,
    )
}
