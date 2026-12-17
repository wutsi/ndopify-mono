package com.wutsi.ndopify.npc.ui.match

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.agent.AgentCardView
import com.wutsi.ndopify.npc.ui.mandate.CoBrokerageCallout
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.LISTINGS
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.LISTING_A
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.LOCATIONS
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.MANDATE
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.MATCH_A
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.MATCH_B
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.MATCH_C
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.TODAY
import com.wutsi.ndopify.npc.ui.offer.MatchOfferCardView
import com.wutsi.ndopify.npc.ui.offer.MatchOfferViews
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.visit.VisitCardView
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures
import com.wutsi.ndopify.npc.ui.visit.VisitRules
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.visit.dto.VisitStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MatchViewsTest {
    private fun section(
        matches: List<com.wutsi.ndopify.match.dto.Match> = listOf(MATCH_B, MATCH_A, MATCH_C),
        mandate: Mandate = MANDATE,
        visits: Map<Long, VisitCardView> = emptyMap(),
        agents: Map<Long, Agent> = emptyMap(),
        coBrokerage: Map<Long, CoBrokerage> = emptyMap(),
        offers: Map<Long, MatchOfferCardView> = emptyMap(),
        listings: Map<Long, ListingSummary>? = LISTINGS,
    ) = MatchViews.section(mandate, matches, listings, visits, LOCATIONS, TODAY, FORMATTER, agents, coBrokerage, offers)

    private fun offerCard(status: OfferStatus) =
        MatchOfferViews.byMatch(listOf(OfferFixtures.RENTAL_SUMMARY.copy(status = status)), FORMATTER)[9008L]!!

    private val listingAgent = ProfileFixtures.AGENT.copy(
        party = ProfileFixtures.AGENT.party.copy(firstName = "Clarisse", lastName = "Mbarga"),
        whatsappNumber = "+237699123456",
    )

    private fun visitCard(
        matchId: Long = 9001,
        status: VisitStatus = VisitStatus.REQUESTED,
        expiresAt: Long? = 1_000L,
        at: Long? = 1_000L,
        coBrokerage: Boolean = false,
        agent: AgentCardView? = null,
    ) = VisitCardView(
        id = 7001,
        matchId = matchId,
        customerName = "Sandrine Eboa",
        type = "Sur place",
        video = false,
        status = status,
        kindLabel = "Visite demandée",
        whenText = "pour le sam. 7 novembre 2026 à 10:30",
        tag = null,
        stateTag = VisitRules.tag(
            when (status) {
                VisitStatus.CONFIRMED -> VisitRules.Panel.CONFIRMED
                VisitStatus.CHECKED_IN -> VisitRules.Panel.CHECKED_IN
                else -> VisitRules.Panel.REQUESTED
            },
        ),
        whenLabel = "sam. 7 novembre 2026 à 10:30",
        at = at,
        listing = "Sur place · Appartement 3 chambres · Bonapriso",
        expiresAt = expiresAt,
        expiresIn = expiresAt?.let { "42 h" },
        urgent = false,
        coBrokerage = coBrokerage,
        agent = agent,
    )

    private val closedListings = listOf(
        LISTING_A.copy(status = ListingStatus.CANCELLED),
        MatchFixtures.LISTING_C.copy(status = ListingStatus.RENTED),
        MatchFixtures.LISTING_B.copy(status = ListingStatus.SOLD),
    ).associateBy { it.id }

    @Test
    fun `AC1 - an accepted match on a closed listing is in Terminés after live groups`() {
        val section = section(
            matches = listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED), MATCH_B),
            offers = mapOf(9001L to offerCard(OfferStatus.EXPIRED)),
            listings = closedListings,
        )

        assertEquals(listOf("Nouveaux · Retenus", "Terminés"), section.groups.map { it.label })
        val view = section.matches.first { it.id == 9001L }
        assertEquals(MatchGroup.ENDED, view.group)
        assertTrue(view.stayed)
        assertFalse(view.listingUnreadable)
        assertEquals("Appartement · 3 chambres", view.title)
        assertEquals(listOf("Correspondance", "Quartier", "Loyer"), view.facts.map { it.first })
        assertEquals("/listings/3012", view.listingUrl)
        assertTrue(view.fit.isNotEmpty())
        assertFalse(view.resendable)
        assertFalse(view.schedulable)
        assertFalse(view.actionable)
        assertTrue(offerCard(OfferStatus.EXPIRED).reofferableOnClosedListing)
    }

    @Test
    fun `AC2 - stayed cards order newest ending first`() {
        fun ended(matchId: Long, status: OfferStatus, at: Long) =
            MatchOfferViews.byMatch(
                listOf(
                    OfferFixtures.RENTAL_SUMMARY.copy(
                        matchId = matchId,
                        status = status,
                        modifiedAt = java.util.Date(at),
                        closedAt = null,
                        ownerDeadline = null,
                        deadline = null,
                    ),
                ),
                FORMATTER,
            )[matchId]!!

        val section = section(
            matches = listOf(
                MATCH_A.copy(status = MatchStatus.ACCEPTED),
                MATCH_C.copy(status = MatchStatus.ACCEPTED),
                MATCH_B.copy(status = MatchStatus.ACCEPTED),
            ),
            offers = mapOf(
                9001L to ended(9001L, OfferStatus.WITHDRAWN, 1_000L),
                9002L to ended(9002L, OfferStatus.BUYER_REFUSED, 2_000L),
                9003L to ended(9003L, OfferStatus.BUYER_REFUSED, 2_000L),
            ),
            listings = closedListings,
        )

        assertEquals(listOf(9002L, 9003L, 9001L), section.matches.map { it.id })
        assertEquals(listOf(MatchGroup.ENDED), section.matches.map { it.group }.distinct())
    }

    @Test
    fun `AC7 - an unreadable listing keeps the fallback card`() {
        val section = section(
            matches = listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED, coBrokerage = true)),
            listings = emptyMap(),
        )

        val view = section.matches.single()
        assertEquals("Annonce n° 3012", view.title)
        assertNull(view.listingUrl)
        assertTrue(view.facts.isEmpty())
        assertTrue(view.fit.isEmpty())
        assertTrue(view.listingUnreadable)
        assertTrue(view.stayed)
        assertTrue(view.coBrokerageMatch)
        assertNull(view.agent)
        assertNull(view.coBrokerage)
        assertEquals(MatchGroup.ENDED, view.group)
        assertFalse(view.schedulable)
        assertFalse(view.resendable)
        assertFalse(view.actionable)
        assertTrue(view.accepted)
    }

    @Test
    fun `AC3 - accepted matches on a published listing keep their existing groups`() {
        val section = section(
            matches = listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED)),
            offers = mapOf(9001L to offerCard(OfferStatus.EXPIRED)),
        )

        val view = section.matches.single()
        assertEquals(MatchGroup.TO_DO, view.group)
        assertFalse(view.stayed)
        assertFalse(view.listingUnreadable)
        assertEquals("Disponibilité", view.facts.last().first)
    }

    @Test
    fun `every card is grouped`() {
        val section = section()

        assertFalse(section.unavailable)
        assertFalse(section.visitsUnavailable)
        assertEquals(0, section.dismissed)
        assertEquals(listOf(9001L, 9002L, 9003L), section.matches.map { it.id })
        assertEquals(listOf("Nouveaux · Retenus"), section.groups.map { it.label })
        assertEquals(listOf(3), section.groups.map { it.matches.size })
        assertFalse(section.hasPendingVisit)
        assertNull(section.outcomes)

        val view = section.matches[0]
        assertEquals(3012L, view.listingId)
        assertEquals("Appartement · 3 chambres", view.title)
        assertEquals(MandateRules.Tag("Nouveau", "info"), view.tag)
        assertEquals("/listings/3012", view.listingUrl)
        assertEquals(
            listOf(
                "Correspondance" to "95\u00a0%",
                "Quartier" to "Bonapriso",
                "Loyer" to "240K\u00a0FCFA / mois",
                "Disponibilité" to "Dès le 01 déc. 2026",
            ),
            view.facts,
        )
        assertNull(view.answer)
        assertNull(view.visit)
        assertNull(view.sent)
        assertEquals(MatchGroup.NEW, view.group)
        assertEquals(7, view.fit.size)
        assertTrue(view.actionable)
    }

    @Test
    fun `a sale search's card reads the price and the availability`() {
        val search = MANDATE.copy(listingType = ListingType.SALE)
        val listing = LISTING_A.copy(
            listingType = ListingType.SALE,
            price = 240_000_000,
            pricePeriodicityType = PeriodicityType.NONE,
        )

        val view = MatchViews
            .section(search, listOf(MATCH_A), mapOf(listing.id to listing), emptyMap(), LOCATIONS, TODAY, FORMATTER)
            .matches.single()

        assertEquals(listOf("Correspondance", "Quartier", "Prix", "Disponibilité"), view.facts.map { it.first })
        assertEquals("240M\u00a0FCFA", view.facts[2].second)
        assertEquals("Dès le 01 déc. 2026", view.facts[3].second)
        assertTrue(view.fit.any { it.text == "Disponible avant votre achat" })
    }

    @Test
    fun `a rental search's card is unchanged`() {
        val view = section().matches[0]

        assertEquals("Loyer" to "240K\u00a0FCFA / mois", view.facts[2])
        assertTrue(view.fit.any { it.text == "Disponible avant la date d'emménagement" })
    }

    @Test
    fun `accepted - an accepted match carries the flag`() {
        val view = section(listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED))).matches.single()

        assertTrue(view.accepted)
    }

    @Test
    fun `accepted - an active match does not`() {
        assertFalse(section(listOf(MATCH_A)).matches.single().accepted)
    }

    @Test
    fun `resendable - a proposed match`() {
        assertTrue(section(listOf(MATCH_A.copy(status = MatchStatus.PROPOSED))).matches.single().resendable)
    }

    @Test
    fun `resendable - an accepted match without a visit`() {
        assertTrue(section(listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED))).matches.single().resendable)
    }

    @Test
    fun `resendable - an accepted match with a visit`() {
        val section = section(
            listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED)),
            visits = mapOf(9001L to visitCard()),
        )

        assertFalse(section.matches.single().resendable)
    }

    @Test
    fun `resendable - an active match`() {
        assertFalse(section(listOf(MATCH_A)).matches.single().resendable)
    }

    @Test
    fun `schedulable - an accepted match without a visit`() {
        val view = section(listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED))).matches.single()

        assertTrue(view.schedulable)
        assertTrue(view.resendable)
    }

    @Test
    fun `schedulable - an accepted match with a visit`() {
        val section = section(
            listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED)),
            visits = mapOf(9001L to visitCard()),
        )

        assertFalse(section.matches.single().schedulable)
    }

    @Test
    fun `schedulable - a proposed match`() {
        assertFalse(section(listOf(MATCH_A.copy(status = MatchStatus.PROPOSED))).matches.single().schedulable)
    }

    @Test
    fun `schedulable - an active match`() {
        assertFalse(section(listOf(MATCH_A)).matches.single().schedulable)
    }

    @Test
    fun `an accepted match on an under-offer mandate is not schedulable`() {
        val section = section(
            mandate = MANDATE.copy(status = MandateStatus.UNDER_OFFER),
            matches = listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED)),
        )
        assertFalse(section.matches.single().schedulable)
    }

    @Test
    fun `co-brokerage card links with its match`() {
        val section = section(listOf(MATCH_A.copy(coBrokerage = true)))

        assertEquals("/listings/3012?match=9001", section.matches.single().listingUrl)
    }

    @Test
    fun `a co-brokerage match shows the listing agent's share and estimate`() {
        val section = section(
            listOf(MATCH_A.copy(coBrokerage = true), MATCH_B),
            coBrokerage = mapOf(3012L to CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF"))),
        )

        assertEquals(
            CoBrokerageCallout("Co-courtage :", "50 % - 150K FCFA"),
            section.matches.first { it.id == 9001L }.coBrokerage,
        )
        assertNull(section.matches.first { it.id == 9003L }.coBrokerage)
    }

    @Test
    fun `a co-brokerage match without an estimate shows the share alone`() {
        val section = section(
            listOf(MATCH_A.copy(coBrokerage = true)),
            coBrokerage = mapOf(3012L to CoBrokerage(40)),
        )

        val block = section.matches.single().coBrokerage!!
        assertEquals("40 %", block.figure)
    }

    @Test
    fun `co-brokerage card - the listing agent's card`() {
        val section = section(
            listOf(MATCH_A.copy(coBrokerage = true)),
            agents = mapOf(20L to listingAgent),
        )

        val agent = section.matches.single().agent!!
        assertEquals("Clarisse Mbarga", agent.name)
        assertEquals("/agent?id=20&back=/mandates/204%23matches-title", agent.profileUrl)
        assertEquals("https://wa.me/237699123456", agent.whatsappUrl)
    }

    @Test
    fun `co-brokerage card without the agent keeps the generic footer`() {
        val section = section(listOf(MATCH_A.copy(coBrokerage = true)))

        assertNull(section.matches.single().agent)
    }

    @Test
    fun `own-inventory card - no agent card`() {
        val section = section(listOf(MATCH_A), agents = mapOf(20L to listingAgent))

        assertNull(section.matches.single().agent)
    }

    @Test
    fun `a co-brokerage match with a visit names the agent once`() {
        val visit = visitCard(
            coBrokerage = true,
            agent = AgentCardView(20, "Clarisse Mbarga", "CM", null, "https://wa.me/237699123456", "/agent?id=20"),
        )
        val section = section(
            listOf(MATCH_A.copy(coBrokerage = true)),
            visits = mapOf(9001L to visit),
            agents = mapOf(20L to listingAgent),
        )

        val view = section.matches.single()
        assertEquals("Clarisse Mbarga", view.agent?.name)
        assertFalse(view.visit!!.coBrokerage)
        assertNull(view.visit?.agent)
    }

    @Test
    fun `refused - left out, counted in the outcomes`() {
        val matches = listOf(
            MATCH_A,
            MATCH_B.copy(status = MatchStatus.REJECTED),
            MATCH_C.copy(status = MatchStatus.PROPOSED),
        )

        val section = section(matches)

        assertEquals(listOf(9001L, 9002L), section.matches.map { it.id })
        assertEquals("1 refusé", section.outcomes)
    }

    @Test
    fun `a requested visit sits in À confirmer, after the new matches`() {
        val visit = visitCard(expiresAt = 1_000L)
        val section = section(
            matches = listOf(
                MATCH_A.copy(status = MatchStatus.ACCEPTED, proposedAt = VisitFixtures.date("2026-11-01T10:00:00Z")),
                MATCH_B.copy(status = MatchStatus.ACTIVE),
            ),
            visits = mapOf(9001L to visit),
        )

        val requested = section.matches.first { it.id == 9001L }
        assertEquals(MatchGroup.REQUESTED, requested.group)
        assertEquals(visit, requested.visit)
        assertEquals("Envoyé le 01 nov. 2026", requested.sent)
        assertEquals(listOf("Nouveaux · Retenus", "À confirmer"), section.groups.map { it.label })
        assertEquals(listOf(1, 1), section.groups.map { it.matches.size })
        assertTrue(section.hasPendingVisit)
    }

    @Test
    fun `confirmed visits wait in En attente, soonest first`() {
        val sooner = visitCard(matchId = 9001, status = VisitStatus.CONFIRMED, expiresAt = null, at = 1_000L)
        val later = visitCard(matchId = 9003, status = VisitStatus.CHECKED_IN, expiresAt = null, at = 2_000L)
        val section = section(
            matches = listOf(
                MATCH_B.copy(status = MatchStatus.ACCEPTED),
                MATCH_A.copy(status = MatchStatus.ACCEPTED),
            ),
            visits = mapOf(9003L to later, 9001L to sooner),
        )

        assertEquals(listOf(9001L, 9003L), section.matches.map { it.id })
        assertEquals(listOf("En attente"), section.groups.map { it.label })
        assertFalse(section.hasPendingVisit)
    }

    @Test
    fun `new and kept share the first group`() {
        val section = section(listOf(MATCH_A, MATCH_A.copy(id = 9004, status = MatchStatus.SHORTLISTED)))

        assertEquals(listOf("Nouveaux · Retenus"), section.groups.map { it.label })
        assertEquals(listOf(9001L, 9004L), section.matches.map { it.id })
        assertEquals(MatchGroup.NEW, section.matches.last().group)
        assertEquals(MandateRules.Tag("Retenu", "success"), section.matches.last().tag)
        assertTrue(section.matches.last().actionable)
    }

    @Test
    fun `a requested visit leads a waiting offer`() {
        val section = section(
            listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED)),
            visits = mapOf(9001L to visitCard(status = VisitStatus.REQUESTED)),
            offers = mapOf(9001L to offerCard(OfferStatus.WITH_OWNER)),
        )

        assertEquals(MatchGroup.REQUESTED, section.matches.single().group)
        assertEquals(listOf("À confirmer"), section.groups.map { it.label })
    }

    @Test
    fun `the groups follow whose turn it is`() {
        val accepted = MATCH_A.copy(status = MatchStatus.ACCEPTED)
        val cards = listOf(
            accepted to offerCard(OfferStatus.DRAFT),
            accepted.copy(id = 9002) to offerCard(OfferStatus.AWAITING_BUYER),
            accepted.copy(id = 9003) to offerCard(OfferStatus.OWNER_APPROVED),
            accepted.copy(id = 9004) to null,
            accepted.copy(id = 9005) to offerCard(OfferStatus.BUYER_REFUSED),
            accepted.copy(id = 9006) to offerCard(OfferStatus.CLOSED_BY_ACCEPTANCE),
        )
        val section = section(cards.map { it.first }, offers = cards.mapNotNull { (m, o) -> o?.let { m.id to it } }.toMap())

        assertEquals(listOf("À faire", "En attente", "Sous offre"), section.groups.map { it.label })
        assertEquals(listOf(3, 2, 1), section.groups.map { it.matches.size })
    }

    @Test
    fun `a signed offer and the reopening offers are the agent's to make`() {
        val accepted = MATCH_A.copy(status = MatchStatus.ACCEPTED)
        val cards = listOf(
            accepted to offerCard(OfferStatus.BUYER_SIGNED),
            accepted.copy(id = 9002) to offerCard(OfferStatus.EXPIRED),
            accepted.copy(id = 9003) to offerCard(OfferStatus.WITHDRAWN),
            accepted.copy(id = 9004) to offerCard(OfferStatus.OWNER_REFUSED),
        )
        val section = section(cards.map { it.first }, offers = cards.mapNotNull { (m, o) -> o?.let { m.id to it } }.toMap())

        assertEquals(listOf(MatchGroup.TO_DO), section.matches.map { it.group }.distinct())
        assertEquals(listOf(4), section.groups.map { it.matches.size })
    }

    @Test
    fun `offers waiting on someone else wait`() {
        val accepted = MATCH_A.copy(status = MatchStatus.ACCEPTED)
        val cards = listOf(
            accepted to offerCard(OfferStatus.WITH_AGENT),
            accepted.copy(id = 9002) to offerCard(OfferStatus.WITH_OWNER),
        )
        val section = section(cards.map { it.first }, offers = cards.mapNotNull { (m, o) -> o?.let { m.id to it } }.toMap())

        assertEquals(listOf(MatchGroup.WAITING), section.matches.map { it.group }.distinct())
        assertEquals(listOf(2), section.groups.map { it.matches.size })
    }

    @Test
    fun `a fallen-through accepted offer is the agent's again`() {
        val fallenThrough = MatchOfferViews.byMatch(
            listOf(
                OfferFixtures.RENTAL_SUMMARY.copy(
                    status = OfferStatus.OWNER_APPROVED,
                    closedAt = OfferFixtures.DECIDED,
                    closeReason = OfferCloseReason.FALL_THROUGH,
                ),
            ),
            FORMATTER,
        )[9008L]!!
        assertTrue(fallenThrough.reofferable)

        val section = section(
            listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED)),
            offers = mapOf(9001L to fallenThrough),
        )

        assertEquals(MatchGroup.TO_DO, section.matches.single().group)
    }

    @Test
    fun `a confirmed visit with no offer waits`() {
        val section = section(
            listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED)),
            visits = mapOf(9001L to visitCard(status = VisitStatus.CONFIRMED)),
        )

        assertEquals(MatchGroup.WAITING, section.matches.single().group)
    }

    @Test
    fun `a proposed match waits`() {
        assertEquals(MatchGroup.WAITING, section(listOf(MATCH_A.copy(status = MatchStatus.PROPOSED))).matches.single().group)
    }

    @Test
    fun `outcomes counts refused and unanswered`() {
        val section = section(
            matches = listOf(
                MATCH_A.copy(status = MatchStatus.REJECTED),
                MATCH_B.copy(status = MatchStatus.EXPIRED),
                MATCH_C.copy(status = MatchStatus.ACTIVE),
            ),
        )

        assertEquals("1 refusé · 1 sans réponse", section.outcomes)
    }

    @Test
    fun `a building card's title reads its units and its étages`() {
        val search = MANDATE.copy(
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.BUILDING,
            rooms = null,
            units = 10,
            levels = 3,
        )
        val listing = LISTING_A.copy(
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.BUILDING,
            rooms = null,
            units = 12,
            levels = 3,
        )

        val view = MatchViews
            .section(search, listOf(MATCH_A), mapOf(listing.id to listing), emptyMap(), LOCATIONS, TODAY, FORMATTER)
            .matches
            .single()

        assertEquals("Immeuble · 12 unités · 3 étages", view.title)
        assertEquals(
            listOf("12 unités, comme demandé", "3 étages, comme demandé"),
            view.fit.map { it.text }.filter { it.contains("unité") || it.contains("étage") },
        )
    }

    @Test
    fun `a building card without a count says so`() {
        val search = MANDATE.copy(
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.BUILDING,
            rooms = null,
            units = 10,
            levels = 3,
        )
        val listing = LISTING_A.copy(
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.BUILDING,
            rooms = null,
            units = null,
            levels = 3,
        )

        val view = MatchViews
            .section(search, listOf(MATCH_A), mapOf(listing.id to listing), emptyMap(), LOCATIONS, TODAY, FORMATTER)
            .matches
            .single()

        assertEquals("Immeuble · Nombre d'unités non précisé · 3 étages", view.title)
    }

    @Test
    fun `rent - not round`() {
        val listings = mapOf(3012L to LISTING_A.copy(price = 152_500))

        val view = MatchViews.section(MANDATE, listOf(MATCH_A), listings, emptyMap(), LOCATIONS, TODAY, FORMATTER).matches[0]

        assertEquals("Loyer" to "152,5K\u00a0FCFA / mois", view.facts[2])
    }

    @Test
    fun `available now`() {
        val listings = mapOf(3012L to LISTING_A.copy(availableFrom = TODAY.minusDays(3)))

        val view = MatchViews.section(MANDATE, listOf(MATCH_A), listings, emptyMap(), LOCATIONS, TODAY, FORMATTER).matches[0]

        assertEquals("Disponibilité" to "Libre maintenant", view.facts[3])
    }

    @Test
    fun `available today`() {
        val listings = mapOf(3012L to LISTING_A.copy(availableFrom = TODAY))

        val view = MatchViews.section(MANDATE, listOf(MATCH_A), listings, emptyMap(), LOCATIONS, TODAY, FORMATTER).matches[0]

        assertEquals("Disponibilité" to "Libre maintenant", view.facts[3])
    }

    @Test
    fun `no availability date`() {
        val listings = mapOf(3012L to LISTING_A.copy(availableFrom = null))

        val view = MatchViews.section(MANDATE, listOf(MATCH_A), listings, emptyMap(), LOCATIONS, TODAY, FORMATTER).matches[0]

        assertEquals("Disponibilité" to "Libre maintenant", view.facts[3])
    }

    @Test
    fun `without neighbourhood nor rooms`() {
        val listings = mapOf(3012L to LISTING_A.copy(neighborhoodId = null, rooms = null))

        val view = MatchViews.section(MANDATE, listOf(MATCH_A), listings, emptyMap(), LOCATIONS, TODAY, FORMATTER).matches[0]

        assertEquals("Appartement", view.title)
        assertEquals("Quartier" to "Douala", view.facts[1])
    }

    @Test
    fun `one room`() {
        val listings = mapOf(3012L to LISTING_A.copy(rooms = 1))

        val view = MatchViews.section(MANDATE, listOf(MATCH_A), listings, emptyMap(), LOCATIONS, TODAY, FORMATTER).matches[0]

        assertEquals("Appartement · 1 chambre", view.title)
    }

    @Test
    fun `match without its listing`() {
        val listings = LISTINGS - 3027L

        val section = MatchViews.section(
            MANDATE,
            listOf(MATCH_A, MATCH_C, MATCH_B),
            listings,
            emptyMap(),
            LOCATIONS,
            TODAY,
            FORMATTER,
        )

        assertEquals(listOf(9001L, 9003L), section.matches.map { it.id })
    }

    @Test
    fun dismissed() {
        val matches = listOf(MATCH_A, MATCH_B.copy(status = MatchStatus.DISMISSED), MATCH_C.copy(status = MatchStatus.DISMISSED))

        val section = section(matches)

        assertEquals(listOf(9001L), section.matches.map { it.id })
        assertEquals(2, section.dismissed)
    }

    @Test
    fun `not actionable once proposed`() {
        val matches = listOf(MATCH_A.copy(status = MatchStatus.PROPOSED), MATCH_B.copy(status = MatchStatus.ACCEPTED))

        val section = section(matches)

        assertEquals(listOf(9003L, 9001L), section.matches.map { it.id })
        assertEquals(listOf(MatchGroup.TO_DO, MatchGroup.WAITING), section.matches.map { it.group })
        assertFalse(section.matches.any { it.actionable })
        assertEquals("Envoyé", section.matches[1].answer)
        assertNull(section.matches[1].sent)
    }

    @Test
    fun `expired - actionable again`() {
        val matches = listOf(MATCH_A.copy(status = MatchStatus.EXPIRED))

        val section = section(matches)

        assertEquals(listOf(9001L), section.matches.map { it.id })
        assertEquals(MatchGroup.TO_DO, section.matches[0].group)
        assertTrue(section.matches[0].actionable)
        assertEquals("Expirée", section.matches[0].tag.label)
        assertEquals("Envoyé, sans réponse", section.matches[0].answer)
        assertEquals("1 sans réponse", section.outcomes)
    }

    @Test
    fun `matches unavailable`() {
        val section = MatchViews.section(MANDATE, null, LISTINGS, emptyMap(), LOCATIONS, TODAY, FORMATTER)

        assertTrue(section.unavailable)
        assertTrue(section.matches.isEmpty())
    }

    @Test
    fun `listings unavailable`() {
        val section = MatchViews.section(MANDATE, listOf(MATCH_A), null, emptyMap(), LOCATIONS, TODAY, FORMATTER)

        assertTrue(section.unavailable)
        assertTrue(section.matches.isEmpty())
    }

    @Test
    fun empty() {
        val section = MatchViews.section(MANDATE, emptyList(), emptyMap(), emptyMap(), LOCATIONS, TODAY, FORMATTER)

        assertFalse(section.unavailable)
        assertTrue(section.matches.isEmpty())
        assertTrue(section.groups.isEmpty())
    }
}
