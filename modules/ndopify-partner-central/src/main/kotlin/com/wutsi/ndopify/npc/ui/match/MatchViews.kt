package com.wutsi.ndopify.npc.ui.match

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.ui.agent.AgentCardViews
import com.wutsi.ndopify.npc.ui.listing.ListingViews
import com.wutsi.ndopify.npc.ui.mandate.CoBrokerageLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.offer.MatchOfferCardView
import com.wutsi.ndopify.npc.ui.offer.OfferLabels
import com.wutsi.ndopify.npc.ui.visit.VisitCardView
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.web.core.service.TenantFormatter
import java.time.LocalDate

/**
 * Builds the mandate page's *Suivi des correspondances* from the matches, their listings, the open visits and each match's
 * newest offer. Each open visit sits in the card of the match that led to it, and the cards are grouped by whose
 * turn it is ([group]).
 */
object MatchViews {
    /**
     * [matches] or [listings] null (their search failed) is [MatchSectionView.unavailable]. A match whose listing isn't
     * in [listings] (unpublished meanwhile) is left out; REJECTED and DISMISSED ones are only counted. [visits] maps a
     * match id to its open visit: a requested one leads *À confirmer* ahead of a waiting offer, a confirmed or started
     * one waits in *En attente* ahead of the other waiting cards. [offers] maps a match id to its newest offer, the
     * group rule's other input. [agents] holds the co-brokerage cards' listing agents by id: an unreadable one leaves
     * a null card, which the footer renders as "un autre agent". [coBrokerage] holds the listings' offers by listing
     * id, read by the caller for the co-brokerage matches only: a missing one leaves the card without its block.
     */
    fun section(
        mandate: Mandate,
        matches: List<Match>?,
        listings: Map<Long, ListingSummary>?,
        visits: Map<Long, VisitCardView>,
        locations: Map<Long, Location>,
        today: LocalDate,
        formatter: TenantFormatter,
        agents: Map<Long, Agent> = emptyMap(),
        coBrokerage: Map<Long, CoBrokerage> = emptyMap(),
        offers: Map<Long, MatchOfferCardView> = emptyMap(),
    ): MatchSectionView {
        if (matches == null || listings == null) {
            return MatchSectionView(unavailable = true)
        }
        val ordered = matches
            .filter { it.status in MatchRules.ORDER }
            .sortedWith(
                compareBy<Match> { group(it, visits[it.id], offers[it.id]).ordinal }
                    .thenComparator { a, b -> compare(a, b, visits, offers) },
            )
        return MatchSectionView(
            matches = ordered.mapNotNull { match ->
                listings[match.listingId]?.let { listing ->
                    view(match, mandate, listing, visits[match.id], locations, today, formatter, agents, coBrokerage, offers[match.id])
                }
            },
            dismissed = matches.count { it.status == MatchStatus.DISMISSED },
            outcomes = MatchRules.outcomes(matches),
        )
    }

    /**
     * Requested visits soonest expiry first; in *En attente* a confirmed or started visit first and soonest first;
     * every other group by score.
     */
    private fun compare(
        a: Match,
        b: Match,
        visits: Map<Long, VisitCardView>,
        offers: Map<Long, MatchOfferCardView>,
    ): Int =
        when (group(a, visits[a.id], offers[a.id])) {
            MatchGroup.REQUESTED -> compareNullable(visits[a.id]?.expiresAt, visits[b.id]?.expiresAt)
            MatchGroup.WAITING -> {
                val aUpcoming = visits[a.id]?.status in UPCOMING_VISITS
                val bUpcoming = visits[b.id]?.status in UPCOMING_VISITS
                when {
                    aUpcoming && bUpcoming -> compareNullable(visits[a.id]?.at, visits[b.id]?.at)
                    aUpcoming -> -1
                    bUpcoming -> 1
                    else -> b.score.compareTo(a.score)
                }
            }
            else -> b.score.compareTo(a.score)
        }

    private val UPCOMING_VISITS = setOf(VisitStatus.CONFIRMED, VisitStatus.CHECKED_IN)

    /** Nulls last. */
    private fun compareNullable(a: Long?, b: Long?): Int =
        when {
            a == null && b == null -> 0
            a == null -> 1
            b == null -> -1
            else -> a.compareTo(b)
        }

    /**
     * Whose turn it is, first match wins: a new or kept match first (proposing it starts the client's answer), then a
     * visit the client asked for — the agent must confirm it, ahead of any offer that waits on someone else — then
     * the agent's own actions on a live deal, then what waits on someone else, an accepted offer last. A fallen-through
     * accepted offer is the agent's again, so it stays with the re-offerable ones rather than under offer.
     */
    private fun group(match: Match, visit: VisitCardView?, offer: MatchOfferCardView?): MatchGroup =
        when {
            match.status == MatchStatus.ACTIVE || match.status == MatchStatus.SHORTLISTED -> MatchGroup.NEW
            visit?.status == VisitStatus.REQUESTED -> MatchGroup.REQUESTED
            offer?.status == OfferStatus.DRAFT || offer?.status == OfferStatus.BUYER_SIGNED -> MatchGroup.TO_DO
            offer?.status in OfferLabels.REOPENING -> MatchGroup.TO_DO
            offer?.status == OfferStatus.OWNER_APPROVED && offer.reofferable -> MatchGroup.TO_DO
            offer?.status == OfferStatus.OWNER_APPROVED -> MatchGroup.UNDER_OFFER
            offer?.status in WAITING_OFFERS -> MatchGroup.WAITING
            match.status == MatchStatus.ACCEPTED && visit == null -> MatchGroup.TO_DO
            match.status == MatchStatus.ACCEPTED -> MatchGroup.WAITING
            match.status == MatchStatus.EXPIRED -> MatchGroup.TO_DO
            else -> MatchGroup.WAITING
        }

    private val WAITING_OFFERS = setOf(
        OfferStatus.AWAITING_BUYER,
        OfferStatus.WITH_AGENT,
        OfferStatus.WITH_OWNER,
        OfferStatus.CLOSED_BY_ACCEPTANCE,
    )

    private fun view(
        match: Match,
        mandate: Mandate,
        listing: ListingSummary,
        visit: VisitCardView?,
        locations: Map<Long, Location>,
        today: LocalDate,
        formatter: TenantFormatter,
        agents: Map<Long, Agent>,
        coBrokerage: Map<Long, CoBrokerage>,
        offer: MatchOfferCardView?,
    ): MatchView {
        val available = listing.availableFrom?.takeIf { it.isAfter(today) }
        return MatchView(
            id = match.id,
            listingId = listing.id,
            coBrokerageMatch = match.coBrokerage,
            coBrokerage = if (match.coBrokerage) {
                coBrokerage[listing.id]?.let { CoBrokerageLabels.other(it, formatter) }
            } else {
                null
            },
            agent = if (match.coBrokerage) {
                agents[listing.agentId]
                    ?.let { AgentCardViews.of(it, "/mandates/${mandate.id}#matches-title") }
                    ?.takeIf { it.name.isNotBlank() }
            } else {
                null
            },
            title = ListingViews.label(
                listing.propertyType,
                listing.rooms,
                listing.units,
                listing.levels,
                listing.listingType,
            ),
            tag = MatchRules.tag(match),
            listingUrl = if (match.coBrokerage) "/listings/${listing.id}?match=${match.id}" else "/listings/${listing.id}",
            facts = listOf(
                "Correspondance" to MatchRules.score(match),
                "Quartier" to (
                    listing.neighborhoodId?.let { locations[it]?.name }
                        ?: locations[listing.cityId]?.name
                        ?: "—"
                    ),
                MandateLabels.listingPriceTerm(mandate.listingType) to MandateLabels.price(
                    Money(listing.price, listing.currencyCode, listing.pricePeriodicityType),
                    formatter,
                ),
                "Disponibilité" to (available?.let { "Dès le " + formatter.date(it) } ?: "Libre maintenant"),
            ),
            answer = MatchRules.answer(match, formatter),
            fit = MatchRules.fit(match, mandate, listing),
            actionable = match.status in MatchRules.ACTIONABLE,
            // A sent match the client may still come back to; nothing to resend once its visit is open
            resendable = match.status in MatchRules.RESENDABLE && visit == null,
            // An accepted match on an approved mandate the agent may still book: no visit was asked yet, and
            // never while the mandate is under offer (no scheduling state then).
            schedulable = match.status == MatchStatus.ACCEPTED && visit == null &&
                mandate.status == MandateStatus.APPROVED,
            accepted = match.status == MatchStatus.ACCEPTED,
            // The listing agent appears once: in the card's footer, not again inside its visit block.
            visit = if (match.coBrokerage) visit?.copy(coBrokerage = false, agent = null) else visit,
            sent = match.proposedAt?.let { "Envoyé le ${formatter.date(it)}" },
            group = group(match, visit, offer),
        )
    }
}
