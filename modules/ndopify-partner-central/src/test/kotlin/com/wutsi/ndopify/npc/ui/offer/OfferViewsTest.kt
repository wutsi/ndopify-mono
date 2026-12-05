package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.CREATED
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.LOCATIONS
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE_OFFER
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfferViewsTest {
    @Test
    fun `a rental draft reads its property, its terms and its document`() {
        val view = OfferViews.of(RENTAL_OFFER, RENTAL, LOCATIONS, "Sandrine Eboa", FORMATTER)

        assertEquals(8002L, view.id)
        assertEquals("OFF-2026-000042", view.number)
        assertEquals(MandateRules.Tag("Brouillon", "neutral"), view.tag)
        assertEquals("Location", view.typeLabel)
        assertEquals("Appartement · 2 chambres", view.listingTitle)
        assertEquals("Bonapriso, Douala", view.place)
        assertEquals("/listings/3012", view.listingUrl)
        assertEquals("Sandrine Eboa", view.customerName)
        assertEquals(FORMATTER.date(CREATED), view.createdAt)
        assertEquals(204L, view.mandateId)
        assertTrue(view.editable)
        assertTrue(view.deletable)
        assertEquals(
            listOf(
                ReviewRowView("Loyer mensuel", FORMATTER.money(235_000) + " / mois"),
                ReviewRowView("Avance", "3 mois"),
                ReviewRowView("Caution", "2 mois"),
                ReviewRowView("Durée du bail", "12 mois"),
                ReviewRowView("Commentaire", RENTAL_OFFER.comment.orEmpty(), multiline = true),
            ),
            view.terms,
        )
        assertEquals(1, view.documents.size)
        assertEquals("Bulletin de paie", view.documents.single().typeLabel)
    }

    @Test
    fun `a sale draft reads the price and the arrhes`() {
        val view = OfferViews.of(SALE_OFFER, SALE, LOCATIONS, "Patrice Owona", FORMATTER)

        assertEquals("Vente", view.typeLabel)
        assertEquals("Villa · 4 chambres", view.listingTitle)
        assertEquals(
            listOf(
                ReviewRowView("Prix", FORMATTER.money(240_000_000)),
                ReviewRowView("Arrhes", FORMATTER.money(5_000_000)),
                ReviewRowView("Commentaire", SALE_OFFER.comment.orEmpty(), multiline = true),
            ),
            view.terms,
        )
    }

    @Test
    fun `a missing listing leaves the property line with the listing number`() {
        val view = OfferViews.of(RENTAL_OFFER, null, LOCATIONS, null, FORMATTER)

        assertEquals("Annonce n° 3012", view.listingTitle)
        assertNull(view.place)
        assertNull(view.customerName)
    }

    @Test
    fun `a sale without arrhes has no row`() {
        val view = OfferViews.of(SALE_OFFER.copy(earnestMoney = null), SALE, LOCATIONS, null, FORMATTER)

        assertFalse(view.terms.any { it.label == "Arrhes" })
    }

    @Test
    fun `the form's property is the listing's label, place and asked price`() {
        val property = OfferViews.property(RENTAL, LOCATIONS, FORMATTER)

        assertEquals("Appartement · 2 chambres", property.title)
        assertEquals("Bonapriso, Douala", property.place)
        assertEquals("Appartement · 2 chambres · Bonapriso, Douala", property.label)
        assertEquals(3012L, property.listingId)
        assertEquals(FORMATTER.money(300_000) + " / mois", property.askedPrice)
        assertTrue(property.linked)
    }

    @Test
    fun `a property that can't be read keeps its listing number`() {
        val property = OfferViews.property(null, 3012, LOCATIONS, FORMATTER)

        assertEquals("Annonce n° 3012", property.label)
        assertNull(property.place)
        assertNull(property.askedPrice)
        assertFalse(property.linked)
    }
}
