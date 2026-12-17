package com.wutsi.ndopify.npc.ui.listing

import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.BONAPRISO
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.DOUALA
import java.time.LocalDate
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals

class ListingSummariesTest {
    @Test
    fun `AC7 - a readable closed listing maps to the summary the card reads`() {
        val closedAt = Date(1_770_000_000_000L)
        val publishedAt = Date(1_760_000_000_000L)
        val listing = ListingViewsTest.LISTING.copy(
            id = 3012,
            mandateId = 301,
            agentId = 20,
            heroImageId = 42,
            listingType = com.wutsi.ndopify.listing.dto.ListingType.RENTAL,
            status = ListingStatus.RENTED,
            underOffer = true,
            cityId = DOUALA,
            neighborhoodId = BONAPRISO,
            rooms = 3,
            bathrooms = 2,
            area = 120,
            levels = 2,
            units = 4,
            price = 240000,
            currencyCode = "XAF",
            pricePeriodicityType = com.wutsi.ndopify.refdata.dto.PeriodicityType.MONTHLY,
            availableFrom = LocalDate.of(2026, 12, 1),
            leaseTerm = 12,
            title = "Appartement fermé",
            summary = "Résumé",
            url = "/douala/bonapriso/listing/3012",
            publishedAt = publishedAt,
            closedAt = closedAt,
        )

        val summary = ListingSummaries.of(listing)

        assertEquals(3012L, summary.id)
        assertEquals(301L, summary.mandateId)
        assertEquals(20L, summary.agentId)
        assertEquals(42L, summary.heroImageId)
        assertEquals(listing.propertyCategory, summary.propertyCategory)
        assertEquals(listing.listingType, summary.listingType)
        assertEquals(ListingStatus.RENTED, summary.status)
        assertEquals(true, summary.underOffer)
        assertEquals(DOUALA, summary.cityId)
        assertEquals(BONAPRISO, summary.neighborhoodId)
        assertEquals(listing.propertyType, summary.propertyType)
        assertEquals(listing.furnitureType, summary.furnitureType)
        assertEquals(3, summary.rooms)
        assertEquals(2, summary.bathrooms)
        assertEquals(120, summary.area)
        assertEquals(2, summary.levels)
        assertEquals(4, summary.units)
        assertEquals(240000L, summary.price)
        assertEquals("XAF", summary.currencyCode)
        assertEquals(listing.pricePeriodicityType, summary.pricePeriodicityType)
        assertEquals(LocalDate.of(2026, 12, 1), summary.availableFrom)
        assertEquals(12, summary.leaseTerm)
        assertEquals("Appartement fermé", summary.title)
        assertEquals("Résumé", summary.summary)
        assertEquals("/douala/bonapriso/listing/3012", summary.url)
        assertEquals(listing.createdAt, summary.createdAt)
        assertEquals(listing.modifiedAt, summary.modifiedAt)
        assertEquals(publishedAt, summary.publishedAt)
        assertEquals(closedAt, summary.closedAt)
    }
}
