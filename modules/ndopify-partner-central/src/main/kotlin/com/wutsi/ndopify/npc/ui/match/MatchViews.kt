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
 * turn it is ([group]); a stayed ACCEPTED match whose listing left the market sits in *Terminés* after the live groups,
 * newest ending first (#731).
 */
object MatchViews {
    /**
     * [matches] or [listings] null (their search failed) is [MatchSectionView.unavailable]. A match whose listing isn't
     * in [listings] (unpublished meanwhile) is left out unless it is ACCEPTED: an ACCEPTED one renders the plain
     * unreadable fallback card instead of being dropped (#731); REJECTED and DISMISSED ones are only counted. [visits]
     * maps a match id to its open visit: a requested one leads *À confirmer* ahead of a waiting offer, a confirmed or
     * started one waits in *En attente* ahead of the other waiting cards. [offers] maps a match id to its newest offer,
     * the group rule's other input. [agents] holds the co-brokerage cards' listing agents by id: an unreadable one
     * leaves a null card, which the footer renders as "un autre agent". [coBrokerage] holds the listings' offers by
     * listing id, read by the caller for the co-brokerage matches only: a missing one leaves the card without its block.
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
            .filter { it.status in MatchRules.ORDER && (it.status == MatchStatus.ACCEPTED || listings.containsKey(it.listingId)) }
            .sortedWith(
                compareBy<Match> { group(it, visits[it.id], offers[it.id], stayed(it, listings)).ordinal }
                    .thenComparator { a, b -> compare(a, b, visits, offers, listings) },
            )
        return MatchSectionView(
            matches = ordered.mapNotNull { match ->
                val listing = listings[match.listingId]
                when {
                    listing != null -> view(
                        match,
                        mandate,
                        listing,
                        visits[match.id],
                        locations,
                        today,
                        formatter,
                        agents,
                        coBrokerage,
                        offers[match.id],
                    )
                    MatchRules.stayed(match, null) -> unreadableView(match, formatter)
                    else -> null
                }
            },
            dismissed = matches.count { it.status == MatchStatus.DISMISSED },
            outcomes = MatchRules.outcomes(matches),
        )
    }

    private fun stayed(match: Match, listings: Map<Long, ListingSummary>): Boolean =
        MatchRules.stayed(match, listings[match.listingId])

    /**
     * Requested visits soonest expiry first; in *En attente* a confirmed or started visit first and soonest first;
     * every other group by score.
     */
    private fun compare(
        a: Match,
        b: Match,
        visits: Map<Long, VisitCardView>,
        offers: Map<Long, MatchOfferCardView>,
        listings: Map<Long, ListingSummary>,
    ): Int =
        when (group(a, visits[a.id], offers[a.id], stayed(a, listings))) {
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
            MatchGroup.ENDED -> {
                val endedA = offers[a.id]?.endedAt
                val endedB = offers[b.id]?.endedAt
                when {
                    endedA == null && endedB == null -> b.score.compareTo(a.score)
                    endedA == null -> 1
                    endedB == null -> -1
                    endedA != endedB -> endedB.compareTo(endedA)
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
    private fun group(match: Match, visit: VisitCardView?, offer: MatchOfferCardView?, stayed: Boolean): MatchGroup =
        when {
            stayed -> MatchGroup.ENDED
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
        val stayed = MatchRules.stayed(match, listing)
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
            facts = listOfNotNull(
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
                // A closed listing has no availability to claim ("Libre maintenant" would be untrue).
                if (stayed) null else "Disponibilité" to (available?.let { "Dès le " + formatter.date(it) } ?: "Libre maintenant"),
            ),
            answer = MatchRules.answer(match, formatter),
            fit = MatchRules.fit(match, mandate, listing),
            actionable = match.status in MatchRules.ACTIONABLE,
            // A sent match the client may still come back to; nothing to resend once its visit is open or it stayed
            resendable = !stayed && match.status in MatchRules.RESENDABLE && visit == null,
            // An accepted match on an approved mandate the agent may still book: no visit was asked yet, and
            // never while the mandate is under offer (no scheduling state then) nor once the listing left the market.
            schedulable = !stayed && match.status == MatchStatus.ACCEPTED && visit == null &&
                mandate.status == MandateStatus.APPROVED,
            accepted = match.status == MatchStatus.ACCEPTED,
            // The listing agent appears once: in the card's footer, not again inside its visit block.
            visit = if (stayed) {
                null
            } else if (match.coBrokerage) {
                visit?.copy(coBrokerage = false, agent = null)
            } else {
                visit
            },
            sent = match.proposedAt?.let { "Envoyé le ${formatter.date(it)}" },
            group = group(match, visit, offer, stayed),
            stayed = stayed,
            listingUnreadable = false,
        )
    }

    /**
     * An ACCEPTED match whose listing can't be read (another agent's cancelled listing, #731): the plain fallback
     * identity *Annonce n° &lt;id&gt;*, no link, no facts, no fit, still in *Terminés* with its ended offer line.
     */
    private fun unreadableView(match: Match, formatter: TenantFormatter): MatchView =
        MatchView(
            id = match.id,
            listingId = match.listingId,
            coBrokerageMatch = match.coBrokerage,
            coBrokerage = null,
            agent = null,
            title = "Annonce n° ${match.listingId}",
            tag = MatchRules.tag(match),
            listingUrl = null,
            facts = emptyList(),
            answer = MatchRules.answer(match, formatter),
            fit = emptyList(),
            actionable = false,
            resendable = false,
            schedulable = false,
            accepted = true,
            visit = null,
            sent = match.proposedAt?.let { "Envoyé le ${formatter.date(it)}" },
            group = MatchGroup.ENDED,
            stayed = true,
            listingUnreadable = true,
        )
}
