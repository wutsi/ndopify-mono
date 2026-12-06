package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.dto.CloseOfferRequest
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import java.time.Clock
import java.util.Date
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertFailsWith

/** What the endpoint test can't see: a refusal after the mandates were touched leaves no offer write behind. */
class OfferCloseServiceTest {
    private val dao = mock<OfferRepository>()
    private val listingDao = mock<ListingRepository>()
    private val mandateService = mock<MandateService>()
    private val access = mock<OfferAccessService>()
    private val clock = mock<Clock>()

    private val service = OfferCloseService(dao, listingDao, mandateService, access, clock)

    private val now = 1_800_000_000_000L
    private val searchMandate = MandateEntity(id = 1L, agentId = 20L)
    private val listingMandate = MandateEntity(id = 2L, agentId = 30L)
    private val listing = ListingEntity(id = 501L, mandate = listingMandate)
    private val offer = OfferEntity(
        id = 8007L,
        mandate = searchMandate,
        listing = listing,
        status = OfferStatus.OWNER_APPROVED,
        price = 245000L,
        version = 3L,
    )

    @Test
    fun `a mandate refusal rolls the offer back`() {
        doReturn(now).whenever(clock).millis()
        doReturn(offer).whenever(dao).findByIdForUpdate(8007L)
        doReturn(Optional.of(listing)).whenever(listingDao).findById(501L)
        doThrow(ConflictException(Error(ErrorCode.MANDATE_NOT_UNDER_OFFER)))
            .whenever(mandateService).closeOnOffer(1L, 2L, 8007L, 245000L, Date(now))

        assertFailsWith<ConflictException> { service.close(8007L, CloseOfferRequest(version = 3L)) }
        verify(dao, never()).save(any())
    }
}
