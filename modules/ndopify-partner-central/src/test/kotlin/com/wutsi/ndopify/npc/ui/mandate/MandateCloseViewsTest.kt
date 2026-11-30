package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.customer.dto.CustomerSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.match.MatchFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.party.dto.Party
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateCloseViewsTest {
    private fun date(iso: String): Date = Date.from(Instant.parse(iso))

    private val answered = date("2026-10-29T10:00:00Z")

    private val listingMatch = Match(
        id = 9001,
        mandateId = 204,
        listingId = 3012,
        status = MatchStatus.ACCEPTED,
        answeredAt = answered,
    )

    private val clientMatch = Match(
        id = 9002,
        mandateId = 204,
        listingId = 501,
        status = MatchStatus.ACCEPTED,
        answeredAt = answered,
    )

    @Test
    fun `a search's candidate - the listing's card`() {
        val view = MandateCloseViews.candidate(
            listingMatch,
            MatchFixtures.LISTING_A,
            MatchFixtures.LOCATIONS,
            FORMATTER,
        )

        assertEquals(9001L, view.matchId)
        assertEquals("Appartement · 3 chambres", view.title)
        assertEquals("annonce n° 3012", view.reference)
        assertEquals("Bonapriso", view.neighbourhood)
        assertEquals("240K\u00a0FCFA / mois", view.rent)
        assertEquals(240000L, view.priceAmount)
        assertEquals("Intéressé le 29 oct. 2026", view.interestLabel)
    }

    @Test
    fun `a search's candidate - a full listing renders the same labels`() {
        val listing = ListingViewsTest.LISTING.copy(id = 3012, rooms = 3, price = 240000)
        val view = MandateCloseViews.candidate(listingMatch, listing, ProfileFixtures.LOCATIONS.associateBy { it.id }, FORMATTER)

        assertEquals(9001L, view.matchId)
        assertEquals("Appartement · 3 chambres", view.title)
        assertEquals("annonce n° 3012", view.reference)
        assertEquals("Bonapriso", view.neighbourhood)
        assertEquals("240K\u00a0FCFA / mois", view.rent)
        assertEquals(240000L, view.priceAmount)
        assertEquals("Intéressé le 29 oct. 2026", view.interestLabel)
    }

    @Test
    fun `a listing's candidate - the client's name`() {
        val view = MandateCloseViews.candidate(
            clientMatch,
            ListingViewsTest.SEARCHES[0],
            ListingViewsTest.CUSTOMERS[0],
            listingPrice = 150000,
            FORMATTER,
        )

        assertEquals(9002L, view.matchId)
        assertEquals("Sandrine Eboa", view.title)
        assertNull(view.reference)
        assertNull(view.neighbourhood)
        assertNull(view.rent)
        assertEquals(150000L, view.priceAmount)
        assertEquals("Intéressé le 29 oct. 2026", view.interestLabel)
    }

    @Test
    fun `a listing's candidate - without the customer's name, its mandate's number`() {
        val view = MandateCloseViews.candidate(clientMatch, ListingViewsTest.SEARCHES[0], null, 150000, FORMATTER)

        assertEquals("Mandat n° 204", view.title)
        assertEquals("Intéressé le 29 oct. 2026", view.interestLabel)
    }

    @Test
    fun `a search's candidate - no neighbourhood name shows the city`() {
        val listing = MatchFixtures.LISTING_A.copy(neighborhoodId = null)
        val view = MandateCloseViews.candidate(listingMatch, listing, MatchFixtures.LOCATIONS, FORMATTER)

        assertEquals("Douala", view.neighbourhood)
    }

    @Test
    fun `a search's candidate - an unknown location shows a dash`() {
        val listing = MatchFixtures.LISTING_A.copy(neighborhoodId = null, cityId = 999)
        val view = MandateCloseViews.candidate(listingMatch, listing, MatchFixtures.LOCATIONS, FORMATTER)

        assertEquals("—", view.neighbourhood)
    }

    @Test
    fun `a full listing - an unknown location shows a dash`() {
        val listing = ListingViewsTest.LISTING.copy(id = 3012, neighborhoodId = null, cityId = 999)
        val view = MandateCloseViews.candidate(listingMatch, listing, emptyMap(), FORMATTER)

        assertEquals("—", view.neighbourhood)
    }

    @Test
    fun `interest label without an answer`() {
        assertNull(MandateCloseViews.interestLabel(listingMatch.copy(answeredAt = null), FORMATTER))
    }

    @Test
    fun `steps - counterpart for a search, omitted when it doesn't apply`() {
        assertEquals(
            listOf("counterpart" to "Bien", "price" to "Loyer", "confirm" to "Confirmation"),
            MandateCloseViews.steps(true, owner = false, sale = false).map { it.name to it.label },
        )
        assertEquals(
            listOf("price" to "Loyer", "confirm" to "Confirmation"),
            MandateCloseViews.steps(false, owner = false, sale = false).map { it.name to it.label },
        )
    }

    @Test
    fun `steps - counterpart for a listing is the client`() {
        assertEquals("Client", MandateCloseViews.steps(true, owner = true, sale = false).first().label)
    }

    @Test
    fun `a sale's steps are the buyer, the price and the confirmation`() {
        assertEquals(
            listOf("Acheteur", "Prix", "Confirmation"),
            MandateCloseViews.steps(counterpartApplicable = true, owner = true, sale = true).map { it.label },
        )
        assertEquals(
            listOf("Bien", "Prix", "Confirmation"),
            MandateCloseViews.steps(counterpartApplicable = true, owner = false, sale = true).map { it.label },
        )
    }

    @Test
    fun `a rental's steps are unchanged`() {
        assertEquals(
            listOf("Client", "Loyer", "Confirmation"),
            MandateCloseViews.steps(counterpartApplicable = true, owner = true, sale = false).map { it.label },
        )
    }

    @Test
    fun `an unknown listing type reads as a rental`() {
        val unknown = MANDATE.copy(listingType = ListingType.UNKNOWN)

        assertEquals(
            listOf("Client", "Loyer", "Confirmation"),
            MandateCloseViews.steps(counterpartApplicable = true, owner = true, sale = unknown.listingType == ListingType.SALE)
                .map { it.label },
        )
        assertEquals(
            "240K\u00a0FCFA / mois",
            MandateCloseViews.recap(unknown, null, null, false, null, null, emptyMap(), 240000, FORMATTER).price,
        )
    }

    @Test
    fun `a sale's recap shows the final price without a month`() {
        val sale = MANDATE.copy(listingType = ListingType.SALE, mandateType = MandateType.LISTING)

        val recap = MandateCloseViews.recap(sale, null, null, true, null, null, emptyMap(), 15_000_000, FORMATTER)

        assertEquals("15M\u00a0FCFA", recap.price)
        assertEquals(
            "Le mandat n° 201 sera fermé, l'annonce marquée vendue. Définitif.",
            recap.note,
        )
    }

    @Test
    fun `a sale's recap names the buyer's mandate`() {
        val owner = MANDATE.copy(listingType = ListingType.SALE, mandateType = MandateType.LISTING)
        val selected = MandateCloseViews.candidate(clientMatch, ListingViewsTest.SEARCHES[0], ListingViewsTest.CUSTOMERS[0], 150000, FORMATTER)

        val recap = MandateCloseViews.recap(owner, 9002, selected, false, null, null, emptyMap(), 15_000_000, FORMATTER)

        assertEquals(
            "Le mandat n° 201 et le mandat de l'acheteur seront fermés, l'annonce marquée vendue. Définitif.",
            recap.note,
        )
    }

    @Test
    fun `a sale's search recap names the seller's mandate`() {
        val sale = MANDATE.copy(listingType = ListingType.SALE)

        val recap = MandateCloseViews.recap(sale, 9001, null, false, null, null, emptyMap(), 15_000_000, FORMATTER)

        assertEquals(
            "Le mandat n° 201 et le mandat du vendeur seront fermés, l'annonce marquée vendue. Définitif.",
            recap.note,
        )
    }

    @Test
    fun `outside-only list - no counterpart step, the price is the first`() {
        val steps = MandateCloseViews.steps(counterpartApplicable = false, owner = false, sale = false)
        val view = MandateCloseViews.of(
            MANDATE.copy(status = MandateStatus.APPROVED),
            emptyList(),
            candidatesUnavailable = false,
            step = "price",
            steps = steps,
            currency = "FCFA",
        )

        assertEquals(201L, view.mandateId)
        assertEquals("Locataire · Maison", view.title)
        assertFalse(view.owner)
        assertTrue(view.candidates.isEmpty())
        assertFalse(view.candidatesUnavailable)
        assertEquals("price", view.step)
        assertEquals(1, view.stepNumber)
        assertEquals(2, view.stepCount)
        assertEquals("FCFA", view.currency)
    }

    @Test
    fun `a listing's page view is owned`() {
        val view = MandateCloseViews.of(
            MANDATE.copy(status = MandateStatus.APPROVED, mandateType = MandateType.LISTING),
            emptyList(),
            candidatesUnavailable = true,
            step = "counterpart",
            steps = MandateCloseViews.steps(true, owner = true, sale = false),
            currency = "FCFA",
        )

        assertEquals("Propriétaire · Maison", view.title)
        assertTrue(view.owner)
        assertTrue(view.candidatesUnavailable)
    }

    @Test
    fun `a customer with a blank name falls back to the mandate's number`() {
        val blank = CustomerSummary(id = 14, party = Party(firstName = "", lastName = " "))
        val view = MandateCloseViews.candidate(clientMatch, ListingViewsTest.SEARCHES[0], blank, null, FORMATTER)

        assertEquals("Mandat n° 204", view.title)
    }

    @Test
    fun `recap - a search's chosen listing, its customer and the agreed rent`() {
        val selected = MandateCloseViews.candidate(listingMatch, MatchFixtures.LISTING_A, MatchFixtures.LOCATIONS, FORMATTER)

        val recap = MandateCloseViews.recap(
            MANDATE,
            matchId = 9001,
            selected = selected,
            outside = false,
            listing = null,
            customer = Party(firstName = "Ray", lastName = "Sponsible"),
            locations = MatchFixtures.LOCATIONS,
            amount = 240000,
            formatter = FORMATTER,
        )

        assertEquals("Appartement · 3 chambres, Bonapriso — annonce n° 3012", recap.property)
        assertEquals("Ray Sponsible", recap.client)
        assertEquals("240K\u00a0FCFA / mois", recap.price)
        assertEquals(
            "Le mandat n° 201 et le mandat du bailleur seront fermés, l'annonce retirée du marché. Définitif.",
            recap.note,
        )
    }

    @Test
    fun `recap - a landlord's listing closing with the client's search`() {
        val listing = ListingViewsTest.COMPLETE.copy(cityId = 100, neighborhoodId = 1001)

        val recap = MandateCloseViews.recap(
            MANDATE.copy(mandateType = MandateType.LISTING),
            matchId = 9001,
            selected = null,
            outside = false,
            listing = listing,
            customer = null,
            locations = MatchFixtures.LOCATIONS,
            amount = 240000,
            formatter = FORMATTER,
        )

        assertEquals(
            "Le mandat n° 201 et la recherche du client seront fermés, l'annonce retirée du marché. Définitif.",
            recap.note,
        )
    }

    @Test
    fun `recap - a landlord's listing and, outside, no client of the searches`() {
        val listing = ListingViewsTest.COMPLETE.copy(cityId = 100, neighborhoodId = 1001)

        val recap = MandateCloseViews.recap(
            MANDATE.copy(mandateType = MandateType.LISTING),
            matchId = null,
            selected = null,
            outside = true,
            listing = listing,
            customer = null,
            locations = MatchFixtures.LOCATIONS,
            amount = 150000,
            formatter = FORMATTER,
        )

        assertEquals("Appartement · 2 chambres, Bonapriso — annonce n° 501", recap.property)
        assertEquals("Un client hors de vos recherches", recap.client)
        assertEquals("150K\u00a0FCFA / mois", recap.price)
        assertEquals(
            "Le mandat n° 201 sera fermé, l'annonce retirée du marché. Définitif.",
            recap.note,
        )
    }

    @Test
    fun `recap - a search without candidates closes only the mandate`() {
        val recap = MandateCloseViews.recap(
            MANDATE,
            matchId = null,
            selected = null,
            outside = false,
            listing = null,
            customer = Party(firstName = "Ray", lastName = "Sponsible"),
            locations = emptyMap(),
            amount = 240000,
            formatter = FORMATTER,
        )

        assertEquals("Un bien", recap.property)
        assertEquals("Ray Sponsible", recap.client)
        assertEquals("240K\u00a0FCFA / mois", recap.price)
        assertEquals(
            "Le mandat n° 201 sera fermé, aucune annonce retirée du marché. Définitif.",
            recap.note,
        )
    }

    @Test
    fun `recap - a stored match whose candidates cannot be read still closes both sides`() {
        val recap = MandateCloseViews.recap(
            MANDATE,
            matchId = 9001,
            selected = null,
            outside = false,
            listing = null,
            customer = Party(firstName = "Ray", lastName = "Sponsible"),
            locations = emptyMap(),
            amount = 240000,
            formatter = FORMATTER,
        )

        assertEquals("Un bien", recap.property)
        assertEquals("Ray Sponsible", recap.client)
        assertEquals(
            "Le mandat n° 201 et le mandat du bailleur seront fermés, l'annonce retirée du marché. Définitif.",
            recap.note,
        )
    }

    @Test
    fun `recap - a landlord's listing without a resolved client nor location falls back`() {
        val listing = ListingViewsTest.COMPLETE.copy(neighborhoodId = null, cityId = 999)

        val recap = MandateCloseViews.recap(
            MANDATE.copy(mandateType = MandateType.LISTING),
            matchId = 9002,
            selected = null,
            outside = false,
            listing = listing,
            customer = null,
            locations = emptyMap(),
            amount = 150000,
            formatter = FORMATTER,
        )

        assertEquals("Appartement · 2 chambres, — — annonce n° 501", recap.property)
        assertEquals("Un client", recap.client)
    }

    @Test
    fun `a page view without a recap has none`() {
        val view = MandateCloseView(
            mandateId = 201,
            title = "Locataire",
            owner = false,
            sale = false,
            candidates = emptyList(),
            candidatesUnavailable = false,
            step = "price",
            stepNumber = 1,
            stepCount = 2,
            steps = MandateCloseViews.steps(false, owner = false, sale = false),
            currency = "FCFA",
        )

        assertNull(view.recap)
    }
}
