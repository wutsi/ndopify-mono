package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.dao.EarnedCommissionRepository
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.mail.MandateClosureMailet
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MandateClosureMailServiceTest {
    private val mandateService = mock<MandateService>()
    private val offerDao = mock<OfferRepository>()
    private val listingService = mock<ListingService>()
    private val earnedCommissionDao = mock<EarnedCommissionRepository>()
    private val agentService = mock<AgentService>()
    private val mailet = mock<MandateClosureMailet>()
    private val service = MandateClosureMailService(
        mandateService,
        offerDao,
        listingService,
        earnedCommissionDao,
        agentService,
        mailet,
    )

    private val listing = ListingEntity(id = 120L, listingType = ListingType.RENTAL)
    private val offer = OfferEntity(id = 6300L, listing = listing)
    private val closed = MandateEntity(
        id = 10L,
        agentId = 20L,
        status = MandateStatus.CLOSED,
        dealOfferId = 6300L,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
    )
    private val agent = AgentEntity(id = 20L)
    private val commission = EarnedCommissionEntity(mandateId = 10L, agentId = 20L, commissionAmount = 245_000L)

    @Test
    fun `AC3 - a closed mandate sends its closure e-mail`() {
        doReturn(closed).whenever(mandateService).findByIdOrNull(10L)
        doReturn(Optional.of(offer)).whenever(offerDao).findById(6300L)
        doReturn(listing).whenever(listingService).findById(120L)
        doReturn(commission).whenever(earnedCommissionDao).findByMandateId(10L)
        doReturn(agent).whenever(agentService).findById(20L)

        assertTrue(service.send(10L))

        verify(mailet).send(
            mandate = closed,
            agent = agent,
            listing = listing,
            offer = offer,
            commission = commission,
        )
    }

    @Test
    fun `AC4 - a mandate with no recorded commission sends the no-rate copy`() {
        doReturn(closed).whenever(mandateService).findByIdOrNull(10L)
        doReturn(Optional.of(offer)).whenever(offerDao).findById(6300L)
        doReturn(listing).whenever(listingService).findById(120L)
        doReturn(null).whenever(earnedCommissionDao).findByMandateId(10L)
        doReturn(agent).whenever(agentService).findById(20L)

        assertTrue(service.send(10L))

        verify(mailet).send(closed, agent, listing, offer, null)
    }

    @Test
    fun `AC2 - a mandate without a deal offer or an agent sends nothing`() {
        doReturn(closed.copy(dealOfferId = null)).whenever(mandateService).findByIdOrNull(10L)
        assertFalse(service.send(10L))

        doReturn(closed.copy(agentId = null)).whenever(mandateService).findByIdOrNull(10L)
        assertFalse(service.send(10L))

        doReturn(null).whenever(mandateService).findByIdOrNull(10L)
        assertFalse(service.send(10L))

        verify(mailet, never()).send(any(), any(), any(), any(), any())
    }

    @Test
    fun `AC2 - an unknown deal offer sends nothing`() {
        doReturn(closed).whenever(mandateService).findByIdOrNull(10L)
        doReturn(Optional.empty<OfferEntity>()).whenever(offerDao).findById(6300L)

        assertFalse(service.send(10L))

        verify(mailet, never()).send(any(), any(), any(), any(), any())
    }

    @Test
    fun `AC5 - a cancelled mandate sends nothing`() {
        doReturn(closed.copy(status = MandateStatus.CANCELLED)).whenever(mandateService).findByIdOrNull(10L)

        assertFalse(service.send(10L))

        verify(mailet, never()).send(any(), any(), any(), any(), any())
    }
}
