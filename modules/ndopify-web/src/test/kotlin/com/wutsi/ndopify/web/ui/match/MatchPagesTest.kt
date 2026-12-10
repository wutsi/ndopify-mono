package com.wutsi.ndopify.web.ui.match

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.customer.dto.Customer
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.party.dto.Party
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitSummary
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.web.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.web.service.TenantFixtures.TENANT
import java.time.Instant
import java.time.LocalDate
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MatchPagesTest {
    private val today = LocalDate.of(2026, 10, 31)
    private val locations = listOf(
        Location(id = 1, name = "Douala"),
        Location(id = 5, name = "Bonapriso"),
        Location(id = 6, name = "Akwa"),
        Location(id = 7, name = "Bonanjo"),
    )

    private val match = Match(
        id = 12,
        mandateId = 7,
        listingId = 123,
        status = MatchStatus.PROPOSED,
        neighborhoodScore = 1.0,
        priceScore = 1.0,
        roomsScore = 1.0,
        furnitureScore = 1.0,
        availabilityScore = 1.0,
        amenitiesScore = 0.66,
        distanceKm = 0.0,
        missingAmenities = listOf("generatorSet"),
    )

    private val mandate = Mandate(
        id = 7,
        agentId = 3,
        cityId = 1,
        neighborhoodIds = listOf(5),
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.UNFURNISHED,
        rooms = "3",
        securedFenced = true,
        waterTank = true,
        generatorSet = true,
        price = Money(250000, "XAF", PeriodicityType.MONTHLY),
        movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
    )

    private val agent = Agent(
        id = 3,
        party = Party(firstName = "Serge", lastName = "Ngono"),
        whatsappNumber = "+237 677 00 01 11",
    )

    private val listing = Listing(
        id = 123,
        status = ListingStatus.PUBLISHED,
        cityId = 1,
        neighborhoodId = 5,
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.UNFURNISHED,
        rooms = 3,
        price = 240000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        availableFrom = LocalDate.of(2026, 12, 1),
        title = "Appartement 3 chambres à Bonapriso",
        agentRemarks = "Propriétaire pressé",
    )

    private val images = listOf(ListingImage(id = 1, url = "https://cdn/1.jpg"))

    /** A SALE SEARCH: a villa for a buyer, 250M FCFA, no periodicity. */
    private val saleMandate = mandate.copy(
        listingType = ListingType.SALE,
        propertyType = PropertyType.VILLA,
        rooms = "4",
        price = Money(250_000_000, "XAF", PeriodicityType.NONE),
    )

    /** The villa proposed to that buyer: 240M FCFA, available on 1 December 2026. */
    private val saleListing = listing.copy(
        listingType = ListingType.SALE,
        propertyType = PropertyType.VILLA,
        rooms = 4,
        price = 240_000_000,
        pricePeriodicityType = PeriodicityType.NONE,
        availableFrom = LocalDate.of(2026, 12, 1),
        title = "Villa 4 chambres à Bonapriso",
    )

    /** A building SALE SEARCH: 12 unités on 3 étages, 250M FCFA, no rooms. */
    private val buildingMandate = saleMandate.copy(
        propertyType = PropertyType.BUILDING,
        rooms = null,
        units = 12,
        levels = 3,
    )

    /** The building proposed to that buyer: the 12 unités on 3 étages it wants, for 240M FCFA. */
    private val buildingListing = saleListing.copy(
        propertyType = PropertyType.BUILDING,
        rooms = null,
        units = 12,
        levels = 3,
        availableFrom = null,
        title = "Immeuble 12 unités à Bonapriso",
    )

    private val open = VisitSummary(id = 9, status = VisitStatus.REQUESTED, type = VisitType.ON_SITE)
    private val accepted = match.copy(status = MatchStatus.ACCEPTED)
    private val approved = mandate.copy(status = MandateStatus.APPROVED, visitFee = Money(5000, "XAF"))

    private fun date(iso: String) = Date.from(Instant.parse(iso))

    private fun page(
        match: Match = this.match,
        mandate: Mandate = this.mandate,
        agent: Agent = this.agent,
        listing: Listing? = this.listing,
        answer: String? = null,
        customer: Customer? = null,
        openVisit: VisitSummary? = null,
        visit: String? = null,
    ) = MatchPages.of(match, mandate, agent, listing, images, locations, TENANT, FORMATTER, today, answer, customer, openVisit, visit)

    @Test
    fun pending() {
        val page = page()

        assertEquals(12, page.id)
        assertEquals(AnswerState.PENDING, page.state)
        assertEquals("Serge vous propose ce logement", page.title)
        assertEquals("Serge", page.agentFirstName)
        assertEquals("Serge Ngono", page.agentName)
        assertEquals("SN", page.agentInitials)
        assertEquals("https://wa.me/237677000111", page.agentWhatsappUrl)
        assertEquals(
            "Pour votre recherche : appartement 3 chambres à Bonapriso, jusqu'à 250K\u00A0FCFA / mois.",
            page.searchSummary,
        )
        assertEquals("Appartement 3 chambres à Bonapriso", page.listing?.title)
        assertEquals("240K\u00A0FCFA / mois", page.listing?.price)
        assertEquals(1, page.listing?.photos?.size)
        assertNull(page.flash)
    }

    @Test
    fun `why this listing`() {
        val reasons = page().reasons

        assertEquals(
            listOf(
                "À Bonapriso, le quartier que vous cherchez",
                "240K\u00A0FCFA / mois, dans votre budget",
                "3 chambres, comme demandé",
                "Non meublé, comme demandé",
                "Disponible le 01 déc. 2026, avant votre emménagement",
            ),
            reasons.map { it.text },
        )
    }

    private fun leaseReasons(searched: Int?, listed: Int?, score: Double, sale: Boolean = false): List<String> = page(
        match = match.copy(leaseTermScore = score),
        mandate = (if (sale) saleMandate else mandate.copy(listingType = ListingType.RENTAL)).copy(leaseTerm = searched),
        listing = (if (sale) saleListing else listing.copy(listingType = ListingType.RENTAL)).copy(leaseTerm = listed),
    ).reasons.map { it.text }

    @Test
    fun `fit - rental same lease term`() {
        val reasons = leaseReasons(12, 12, 1.0)

        assertEquals("Bail de 12 mois, comme demandé", reasons.last())
        assertEquals("Disponible le 01 déc. 2026, avant votre emménagement", reasons[reasons.size - 2])
    }

    @Test
    fun `fit - rental other lease term`() {
        assertTrue(leaseReasons(12, 6, 0.5).none { it.contains("Bail") })
    }

    @Test
    fun `fit - rental listing without own term`() {
        assertTrue(leaseReasons(12, null, 1.0).none { it.contains("Bail") })
    }

    @Test
    fun `fit - rental search without lease term`() {
        assertTrue(leaseReasons(null, 12, 1.0).none { it.contains("Bail") })
    }

    @Test
    fun `fit - rental zero-month lease term counts as missing`() {
        assertTrue(leaseReasons(0, 0, 1.0).none { it.contains("Bail") })
    }

    @Test
    fun `fit - sale has no lease reason`() {
        assertTrue(leaseReasons(12, 12, 1.0, sale = true).none { it.contains("Bail") })
    }

    @Test
    fun `criteria list the searched amenities, matched or missing`() {
        assertEquals(
            listOf(
                AmenityMatch("Réservoir d'eau", true),
                AmenityMatch("Groupe électrogène", false),
                AmenityMatch("Clôturé et sécurisé", true),
            ),
            page().criteria,
        )
    }

    @Test
    fun `criteria are empty when the listing is gone`() {
        assertTrue(page(listing = null).criteria.isEmpty())
    }

    @Test
    fun `why this listing - only the criteria fully met and searched`() {
        val reasons = page(
            match = match.copy(distanceKm = 1.2, priceScore = 0.8, roomsScore = 0.7, missingAmenities = emptyList()),
            mandate = mandate.copy(furnitureType = null),
            listing = listing.copy(availableFrom = null),
        ).reasons

        assertEquals(listOf("Disponible immédiatement"), reasons.map { it.text })
    }

    @Test
    fun `why this listing - nothing to say`() {
        val reasons = page(
            match = match.copy(distanceKm = null, availabilityScore = 0.5, missingAmenities = emptyList()),
            mandate = mandate.copy(furnitureType = null, rooms = null, price = Money(), movingPeriod = MovingPeriod.UNKNOWN),
        ).reasons

        assertTrue(reasons.isEmpty())
    }

    @Test
    fun accepted() {
        val page = page(match = match.copy(status = MatchStatus.ACCEPTED), answer = "accepted", openVisit = open)

        assertEquals(AnswerState.ACCEPTED, page.state)
        assertEquals("C'est noté : ce logement vous intéresse, votre agent est prévenu.", page.flash)
        assertNull(page.confirmation)
    }

    @Test
    fun `confirmation - approved mandate plans a visit`() {
        val page = page(match = accepted, mandate = approved, answer = "accepted")

        assertEquals(AcceptedConfirmation(visitFee = "5K\u00A0FCFA", canPlanVisit = true), page.confirmation)
        assertNull(page.flash)
    }

    @Test
    fun `confirmation - mandate not approved contacts the agent`() {
        val page = page(match = accepted, mandate = approved.copy(status = MandateStatus.PENDING_APPROVAL), answer = "accepted")

        assertEquals(false, page.confirmation?.canPlanVisit)
        assertEquals("https://wa.me/237677000111", page.agentWhatsappUrl)
        assertNull(page.flash)
    }

    @Test
    fun `confirmation - no fee`() {
        val page = page(match = accepted, mandate = approved.copy(visitFee = Money(0, "XAF")), answer = "accepted")

        assertNull(page.confirmation?.visitFee)
        assertNotNull(page.confirmation)
    }

    @Test
    fun `no confirmation without a fresh accept on a state without an open visit`() {
        assertNull(page(match = accepted, mandate = approved, answer = "accepted", openVisit = open).confirmation)
        assertNull(page(match = accepted, mandate = approved, answer = "accepted", listing = null).confirmation)
        assertNull(page(match = accepted, mandate = approved, answer = "rejected").confirmation)
        assertNull(page(match = accepted, mandate = approved).confirmation)
        assertNull(page(mandate = approved, answer = "accepted").confirmation)
        assertEquals(
            "C'est noté : ce logement vous intéresse, votre agent est prévenu.",
            page(match = accepted, mandate = approved, answer = "accepted", openVisit = open).flash,
        )
    }

    @Test
    fun rejected() {
        val page = page(match = match.copy(status = MatchStatus.REJECTED), answer = "rejected")

        assertEquals(AnswerState.REJECTED, page.state)
        assertEquals("C'est noté : vous avez écarté ce logement, votre agent est prévenu.", page.flash)
    }

    @Test
    fun expired() {
        val page = page(match = match.copy(status = MatchStatus.EXPIRED), answer = "accepted")

        assertEquals(AnswerState.EXPIRED, page.state)
        assertNotNull(page.listing)
        assertNull(page.flash)
    }

    @Test
    fun `no flash for another state than the answer`() {
        assertNull(page(answer = "accepted").flash)
        assertNull(page(match = match.copy(status = MatchStatus.REJECTED), answer = "accepted").flash)
        assertNull(page(match = match.copy(status = MatchStatus.ACCEPTED), answer = "x").flash)
    }

    @Test
    fun `the visit fee is stated before the request`() {
        val page = page(mandate = mandate.copy(visitFee = Money(5000, "XAF")))

        assertEquals("5K FCFA", page.visitFee!!.replace('\u00a0', ' '))
        assertEquals(
            "Les visites sont organisées par votre agent. Frais de visite : 5K FCFA par visite, réglés directement à lui."
                .replace('\u00a0', ' '),
            page.listing!!.termsNote.replace('\u00a0', ' '),
        )
    }

    @Test
    fun `no fee reads aucun frais de visite`() {
        val page = page()

        assertNull(page.visitFee)
        assertEquals(
            "Les visites sont organisées par votre agent. Aucun frais de visite.",
            page.listing!!.termsNote,
        )
    }

    @Test
    fun `unavailable - listing not readable`() {
        val page = page(listing = null)

        assertEquals(AnswerState.UNAVAILABLE, page.state)
        assertNull(page.listing)
        assertTrue(page.reasons.isEmpty())
        assertEquals("Serge vous propose ce logement", page.title)
    }

    @Test
    fun `unavailable - listing no longer published, whatever the answer`() {
        val page = page(match = match.copy(status = MatchStatus.ACCEPTED), listing = listing.copy(status = ListingStatus.RENTED))

        assertEquals(AnswerState.UNAVAILABLE, page.state)
        assertNull(page.listing)
    }

    @Test
    fun `unavailable - match not answerable`() {
        assertEquals(AnswerState.UNAVAILABLE, page(match = match.copy(status = MatchStatus.DISMISSED)).state)
    }

    @Test
    fun `search summary - several neighbourhoods, rooms or more, no budget`() {
        val page = page(mandate = mandate.copy(neighborhoodIds = listOf(5, 6, 7), rooms = "5+", price = Money()))

        assertEquals("Pour votre recherche : appartement 5 chambres et + à Bonapriso, Akwa ou Bonanjo.", page.searchSummary)
    }

    @Test
    fun `search summary - the city without neighbourhood, a room, no type`() {
        val page = page(mandate = mandate.copy(neighborhoodIds = emptyList(), rooms = "1", propertyType = null))

        assertEquals("Pour votre recherche : logement 1 chambre à Douala, jusqu'à 250K\u00A0FCFA / mois.", page.searchSummary)
    }

    @Test
    fun `search summary - rooms not a number`() {
        val page = page(mandate = mandate.copy(rooms = "beaucoup", price = Money(250000, "", PeriodicityType.UNKNOWN)))

        assertEquals("Pour votre recherche : appartement à Bonapriso, jusqu'à 250K\u00A0FCFA.", page.searchSummary)
    }

    @Test
    fun `agent photo`() {
        val photo = "https://cdn.ndopify.com/agents/3.jpg"

        assertEquals(photo, page(agent = agent.copy(party = agent.party.copy(photoUrl = photo))).agentPhotoUrl)
        assertNull(page(agent = agent.copy(party = agent.party.copy(photoUrl = " "))).agentPhotoUrl)
    }

    @Test
    fun `agent without name nor WhatsApp`() {
        val page = page(agent = Agent(), answer = "accepted", match = match.copy(status = MatchStatus.ACCEPTED), openVisit = open)

        assertEquals("Votre agent vous propose ce logement", page.title)
        assertEquals("votre agent", page.agentFirstName)
        assertEquals("Votre agent", page.agentName)
        assertEquals("", page.agentInitials)
        assertNull(page.agentPhotoUrl)
        assertNull(page.agentWhatsappUrl)
        assertEquals("C'est noté : ce logement vous intéresse, votre agent est prévenu.", page.flash)
    }

    @Test
    fun `agent's WhatsApp number without digit`() {
        assertNull(page(agent = agent.copy(whatsappNumber = "-")).agentWhatsappUrl)
    }

    @Test
    fun `never the agent's remarks`() {
        assertNotNull(page().listing)
        assertTrue(!page().toString().contains("Propriétaire pressé"))
    }

    @Test
    fun `accepted - visit form`() {
        val page = page(match = match.copy(status = MatchStatus.ACCEPTED), mandate = mandate.copy(status = MandateStatus.APPROVED),
            customer = Customer(party = Party(firstName = "Sandrine", lastName = "Eboa"), whatsappNumber = "+237699887766"))

        assertEquals(7, page.visit?.form?.days?.size)
        assertEquals("2026-11-01", page.visit?.form?.days?.first()?.value)
        assertEquals(25, page.visit?.form?.times?.size)
        assertEquals("Sandrine Eboa · WhatsApp +237699887766", page.visit?.form?.contact)
        assertEquals(true, page.visit?.form?.video)
        assertNull(page.visit?.open)
    }

    @Test
    fun `accepted - open visit replaces the form`() {
        val page = page(match = match.copy(status = MatchStatus.ACCEPTED), mandate = mandate.copy(status = MandateStatus.APPROVED),
            openVisit = VisitSummary(id = 9, status = VisitStatus.REQUESTED, type = VisitType.VIDEO, requestedAt = date("2026-11-07T09:30:00Z")))

        assertEquals(9L, page.visit?.open?.id)
        assertEquals("Visite vidéo · samedi 7 novembre 2026 à 10:30", page.visit?.open?.slot)
        assertNull(page.visit?.form)
    }

    @Test
    fun `accepted - mandate not approved leaves no form`() {
        val page = page(match = match.copy(status = MatchStatus.ACCEPTED), mandate = mandate.copy(status = MandateStatus.PENDING_APPROVAL))
        assertNull(page.visit?.form)
    }

    @Test
    fun `unavailable listing still shows an open visit`() {
        val page = page(match = match.copy(status = MatchStatus.ACCEPTED), listing = null,
            openVisit = VisitSummary(id = 9, status = VisitStatus.REQUESTED, type = VisitType.ON_SITE))

        assertEquals(AnswerState.UNAVAILABLE, page.state)
        assertEquals(9L, page.visit?.open?.id)
        assertNull(page.visit?.form)
    }

    @Test
    fun `accepted - no whatsapp hides the video option`() {
        val page = page(match = match.copy(status = MatchStatus.ACCEPTED), mandate = mandate.copy(status = MandateStatus.APPROVED),
            customer = Customer(party = Party(firstName = "Sandrine"), whatsappNumber = null))
        assertEquals(false, page.visit?.form?.video)
        assertEquals("Sandrine", page.visit?.form?.contact)
    }

    @Test
    fun `visit flashes`() {
        assertEquals("Votre demande de visite est envoyée. L'agent vous confirme la date par e-mail.",
            page(match = match.copy(status = MatchStatus.ACCEPTED), openVisit = VisitSummary(id = 9), visit = "requested").visitFlash)
        assertEquals("Ce créneau n'est plus disponible. Choisissez-en un autre.", page(visit = "invalid-slot").visitFlash)
        assertEquals("La visite n'a pas pu être demandée. Rechargez la page ou contactez votre agent.", page(visit = "conflict").visitFlash)
        assertNull(page(visit = "requested").visitFlash) // no open visit: nothing happened
    }

    @Test
    fun `a sale search's proposal is worded for a buyer`() {
        val page = page(mandate = saleMandate, listing = saleListing)

        assertTrue(page.sale)
        assertEquals("Serge vous propose ce bien", page.title)
        assertFalse(page.searchSummary.contains("/ mois"))
        assertEquals(
            "Pour votre recherche : villa 4 chambres à Bonapriso, jusqu'à 250M\u00A0FCFA.",
            page.searchSummary,
        )
        assertEquals("Disponible le 01 déc. 2026, avant votre achat", page.reasons.last().text)
        assertTrue(page.reasons.map { it.text }.contains("240M\u00A0FCFA, dans votre budget"))
        assertTrue(page.reasons.none { it.text.contains("/ mois") })
    }

    @Test
    fun `a sale search's answers speak of a bien`() {
        assertEquals(
            "C'est noté : ce bien vous intéresse, votre agent est prévenu.",
            page(match = match.copy(status = MatchStatus.ACCEPTED), mandate = saleMandate, listing = saleListing, answer = "accepted", openVisit = open).flash,
        )
        assertEquals(
            "C'est noté : vous avez écarté ce bien, votre agent est prévenu.",
            page(match = match.copy(status = MatchStatus.REJECTED), mandate = saleMandate, listing = saleListing, answer = "rejected").flash,
        )
    }

    @Test
    fun `a sale search's search summary falls back to bien`() {
        val page = page(mandate = saleMandate.copy(propertyType = null), listing = saleListing)

        assertEquals("Pour votre recherche : bien 4 chambres à Bonapriso, jusqu'à 250M\u00A0FCFA.", page.searchSummary)
    }

    @Test
    fun `a sale search with no date is available before the purchase`() {
        val page = page(mandate = saleMandate, listing = saleListing.copy(availableFrom = null))

        assertEquals("Disponible avant votre achat", page.reasons.last().text)
    }

    @Test
    fun `a rental search keeps its rental wording`() {
        val page = page()

        assertFalse(page.sale)
        assertEquals("Serge vous propose ce logement", page.title)
        assertEquals("Disponible le 01 déc. 2026, avant votre emménagement", page.reasons.last().text)
    }

    @Test
    fun `a building proposition reads its units and its étages`() {
        val page = page(
            match = match.copy(availabilityScore = 1.0, roomsScore = 0.0, missingAmenities = emptyList()),
            mandate = buildingMandate,
            listing = buildingListing,
        )

        assertEquals(
            listOf(
                "À Bonapriso, le quartier que vous cherchez",
                "240M\u00A0FCFA, dans votre budget",
                "12 unités, comme demandé",
                "3 étages, comme demandé",
                "Disponible avant votre achat",
            ),
            page.reasons.map { it.text },
        )
        // A building has no amenity question: the card lists none
        assertTrue(page.criteria.isEmpty())
        assertEquals(
            "Pour votre recherche : immeuble de 12 unités sur 3 étages à Bonapriso, jusqu'à 250M\u00A0FCFA.",
            page.searchSummary,
        )
    }

    @Test
    fun `a building's counts read their closeness instead of being ruled out`() {
        val page = page(
            match = match.copy(availabilityScore = 1.0, unitsScore = 0.8, levelsScore = 0.6667),
            mandate = buildingMandate.copy(units = 10, levels = 3),
            listing = buildingListing.copy(units = 12, levels = 4),
        )

        assertEquals(
            listOf(
                "À Bonapriso, le quartier que vous cherchez",
                "240M\u00A0FCFA, dans votre budget",
                "12 unités au lieu de 10",
                "4 étages au lieu de 3",
                "Disponible avant votre achat",
            ),
            page.reasons.map { it.text },
        )
    }

    @Test
    fun `a building that states no count says so`() {
        val page = page(
            match = match.copy(availabilityScore = 1.0),
            mandate = buildingMandate,
            listing = buildingListing.copy(units = null, levels = null),
        )

        assertEquals(
            listOf(
                "À Bonapriso, le quartier que vous cherchez",
                "240M\u00A0FCFA, dans votre budget",
                "Nombre d'unités non précisé",
                "Nombre d'étages non précisé",
                "Disponible avant votre achat",
            ),
            page.reasons.map { it.text },
        )
    }

    @Test
    fun `a building search's summary omits a count it didn't answer`() {
        assertEquals(
            "Pour votre recherche : immeuble de 12 unités à Bonapriso, jusqu'à 250M\u00A0FCFA.",
            page(mandate = buildingMandate.copy(levels = null), listing = buildingListing).searchSummary,
        )
        assertEquals(
            "Pour votre recherche : immeuble de 3 étages à Bonapriso, jusqu'à 250M\u00A0FCFA.",
            page(mandate = buildingMandate.copy(units = null), listing = buildingListing).searchSummary,
        )
        assertEquals(
            "Pour votre recherche : immeuble à Bonapriso, jusqu'à 250M\u00A0FCFA.",
            page(mandate = buildingMandate.copy(units = null, levels = null), listing = buildingListing).searchSummary,
        )
    }

    @Test
    fun `a rented building keeps today's proposal`() {
        val page = page(
            mandate = buildingMandate.copy(
                listingType = ListingType.RENTAL,
                rooms = "4",
                units = null,
                levels = null,
                price = Money(250000, "XAF", PeriodicityType.MONTHLY),
            ),
            listing = buildingListing.copy(
                listingType = ListingType.RENTAL,
                rooms = 4,
                units = null,
                levels = null,
                price = 240000,
                pricePeriodicityType = PeriodicityType.MONTHLY,
            ),
        )

        assertEquals(
            "Pour votre recherche : immeuble 4 chambres à Bonapriso, jusqu'à 250K\u00A0FCFA / mois.",
            page.searchSummary,
        )
        assertTrue(page.reasons.map { it.text }.contains("4 chambres, comme demandé"))
        assertTrue(page.criteria.isNotEmpty())
    }
}
