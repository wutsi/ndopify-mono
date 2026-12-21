package com.wutsi.ndopify.npc.ui.mandate

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import org.junit.jupiter.api.Test
import org.springframework.web.client.RestClientException
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class ListingPublicationLookupTest {
    private val listingClient = mock<NdListingClient>()
    private val lookup = ListingPublicationLookup(listingClient)
    private val mandate = MANDATE.copy(mandateType = MandateType.LISTING)

    @Test
    fun `a search mandate has no listing to publish`() {
        assertEquals(false, lookup.published(mandate.copy(mandateType = MandateType.SEARCH), 20))

        verify(listingClient, never()).findIdByMandate(any(), any())
    }

    @Test
    fun `a listing mandate without a listing is not published`() {
        doReturn(null).whenever(listingClient).findIdByMandate(201, 20)

        assertEquals(false, lookup.published(mandate, 20))
    }

    @Test
    fun `a draft listing is not published`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, 20)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.DRAFT, publishedAt = null))
            .whenever(listingClient).get(501)

        assertEquals(false, lookup.published(mandate, 20))
    }

    @Test
    fun `a published listing is published`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, 20)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = Date()))
            .whenever(listingClient).get(501)

        assertEquals(true, lookup.published(mandate, 20))
    }

    @Test
    fun `a failed listing read is unknown`() {
        doThrow(RestClientException("down")).whenever(listingClient).findIdByMandate(any(), any())
        assertNull(lookup.published(mandate, 20))

        doReturn(501L).whenever(listingClient).findIdByMandate(201, 20)
        doThrow(RestClientException("down")).whenever(listingClient).get(501)
        assertNull(lookup.published(mandate, 20))
    }
}
