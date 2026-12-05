package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.MANDATE
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.CREATED
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.LOCATIONS
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL_LISTING_SUMMARY
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL_SUMMARY
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE_LISTING_SUMMARY
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE_SUMMARY
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateOfferViewsTest {
    private val listings = listOf(RENTAL_LISTING_SUMMARY, SALE_LISTING_SUMMARY).associateBy { it.id }

    @Test
    fun `the thread lists the offers newest first`() {
        val section = MandateOfferViews.section(
            MANDATE,
            listOf(SALE_SUMMARY, RENTAL_SUMMARY),
            listings,
            LOCATIONS,
            FORMATTER,
        )

        assertFalse(section.unavailable)
        assertEquals(listOf(8002L, 8001L), section.rows.map { it.id })
        val row = section.rows.first()
        assertEquals("OFF-2026-000042", row.number)
        assertEquals(MandateLabels.price(RENTAL_SUMMARY.price, FORMATTER), row.price)
        assertEquals(MandateRules.Tag("Brouillon", "neutral"), row.tag)
        assertEquals("Créée le ${FORMATTER.date(CREATED)} · à finir ou à supprimer", row.dateLine)
        assertEquals("Appartement · 2 chambres", row.title)
        assertEquals("Bonapriso, Douala", row.place)
        assertEquals(3012L, row.listingId)
    }

    @Test
    fun `offers null is unavailable`() {
        val section = MandateOfferViews.section(MANDATE, null, listings, LOCATIONS, FORMATTER)

        assertTrue(section.unavailable)
        assertTrue(section.rows.isEmpty())
    }

    @Test
    fun `an empty thread is not unavailable`() {
        val section = MandateOfferViews.section(MANDATE, emptyList(), listings, LOCATIONS, FORMATTER)

        assertFalse(section.unavailable)
        assertTrue(section.rows.isEmpty())
    }

    @Test
    fun `a missing listing leaves its title and place out`() {
        val section = MandateOfferViews.section(MANDATE, listOf(RENTAL_SUMMARY), emptyMap(), LOCATIONS, FORMATTER)

        val row = section.rows.single()
        assertNull(row.title)
        assertNull(row.place)
        assertEquals(3012L, row.listingId)
    }
}
