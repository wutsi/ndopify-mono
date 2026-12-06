package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.AWAITING_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.CREATED
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.DEADLINE
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.DECIDED
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.EXPIRED_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.HASH
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.LOCATIONS
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.NOW
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.REFUSED_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SENT
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SIGNED_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.WITHDRAWN
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.WITHDRAWN_OFFER
import org.junit.jupiter.api.Test
import java.util.Date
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

    // #515: the sent states

    private fun dateTime(date: Date): String = "${FORMATTER.date(date)} à ${FORMATTER.time(date)}"

    private fun of(offer: com.wutsi.ndopify.offer.dto.Offer, actor: Boolean = true, now: Date = NOW) =
        OfferViews.of(offer, RENTAL, LOCATIONS, offer.customerName, FORMATTER, actor, now)

    @Test
    fun `a draft is sendable, not withdrawable, and has no new-offer link`() {
        val view = of(RENTAL_OFFER)

        assertEquals("draft", view.state)
        assertTrue(view.sendable)
        assertFalse(view.withdrawable)
        assertNull(view.reofferUrl)
        assertNull(view.sentAt)
        assertNull(view.deadline)
    }

    @Test
    fun `an awaiting offer shows its send date and time and its deadline as a date only`() {
        val view = of(AWAITING_OFFER)

        assertEquals("awaiting", view.state)
        assertEquals(MandateRules.Tag("Attente client", "neutral"), view.tag)
        assertEquals(dateTime(SENT), view.sentAt)
        assertEquals(FORMATTER.date(DEADLINE), view.deadline)
        assertFalse(view.editable)
        assertFalse(view.deletable)
        assertFalse(view.sendable)
        assertTrue(view.withdrawable)
        assertNull(view.reofferUrl)
        assertNull(view.buyerSignature)
        assertNull(view.refusal)
    }

    @Test
    fun `an awaiting offer past its deadline is not withdrawable`() {
        val view = of(AWAITING_OFFER, now = Date(DEADLINE.time + 1))

        assertFalse(view.withdrawable)
    }

    @Test
    fun `a signed offer shows the buyer's signature row`() {
        val view = of(SIGNED_OFFER)

        assertEquals("signed", view.state)
        assertEquals(MandateRules.Tag("À transmettre", "warning"), view.tag)
        val signature = view.buyerSignature!!
        assertEquals("Sandrine Eboa", signature.legalName)
        assertEquals(dateTime(DECIDED), signature.decidedAt)
        assertEquals(HASH, signature.hash)
        assertEquals("https://cdn.ndopify.com/offer/OFF-2026-000042-abc-signature-buyer.png", signature.qrCodeUrl)
        assertEquals("https://sign.ndopify.com/verify/offers/8002/$HASH", signature.verifyUrl)
        assertTrue(view.withdrawable)
        assertFalse(view.editable)
        assertNull(view.reofferUrl)
    }

    @Test
    fun `a refused offer shows the refusal and its Precisions, and offers a new offer`() {
        val view = of(REFUSED_OFFER)

        assertEquals("refused", view.state)
        assertEquals(MandateRules.Tag("Refusée par votre client", "warning"), view.tag)
        assertEquals(dateTime(DECIDED), view.refusal?.decidedAt)
        assertEquals("Le loyer dépasse mon budget, je peux aller jusqu'à 220 000 FCFA.", view.refusal?.comment)
        assertNull(view.buyerSignature)
        assertFalse(view.withdrawable)
        assertEquals("/mandates/204/offers/new?match=9008", view.reofferUrl)
    }

    @Test
    fun `a refusal without a comment has no Precisions`() {
        val refused = REFUSED_OFFER.copy(signatures = REFUSED_OFFER.signatures.map { it.copy(comment = "  ") })

        assertNull(of(refused).refusal?.comment)
    }

    @Test
    fun `a withdrawn offer shows its date and time and offers a new offer`() {
        val view = of(WITHDRAWN_OFFER)

        assertEquals("withdrawn", view.state)
        assertEquals(MandateRules.Tag("Retirée", "neutral"), view.tag)
        assertEquals(dateTime(WITHDRAWN), view.withdrawnAt)
        assertFalse(view.withdrawable)
        assertEquals("/mandates/204/offers/new?match=9008", view.reofferUrl)
    }

    @Test
    fun `an expired offer keeps its deadline date and offers a new offer`() {
        val view = of(EXPIRED_OFFER)

        assertEquals("expired", view.state)
        assertEquals(MandateRules.Tag("Expirée", "warning"), view.tag)
        assertEquals(FORMATTER.date(DEADLINE), view.deadline)
        assertFalse(view.withdrawable)
        assertEquals("/mandates/204/offers/new?match=9008", view.reofferUrl)
    }

    @Test
    fun `an admin reads every state without any action`() {
        listOf(RENTAL_OFFER, AWAITING_OFFER, SIGNED_OFFER, REFUSED_OFFER, WITHDRAWN_OFFER, EXPIRED_OFFER).forEach {
            val view = of(it, actor = false)
            assertFalse(view.editable, it.status.name)
            assertFalse(view.deletable, it.status.name)
            assertFalse(view.sendable, it.status.name)
            assertFalse(view.withdrawable, it.status.name)
            assertNull(view.reofferUrl, it.status.name)
        }
    }
}
