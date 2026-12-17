package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.ui.match.MatchRules
import com.wutsi.ndopify.npc.ui.visit.VisitStats

/**
 * A signed search's one-line activity: the current matching pool, the client's interest, the visits and the offers on
 * the mandate, with a zero segment left out; [label] is null when nothing is left to show, as the search's line then
 * renders not at all. See `docs/superpowers/specs/2026-11-05-search-mandate-stats-design.md`.
 */
data class SearchStatsView(
    val mandateId: Long,
    /** Matches still in play: ACTIVE, PROPOSED, ACCEPTED and EXPIRED. */
    val properties: Int,
    /** Matches the client accepted. */
    val interested: Int,
    /** Upcoming + completed visits; null when they can't be read. */
    val visits: Int?,
    /**
     * Every offer of the mandate's live matches, whatever its state (a stayed match's ended offer is excluded on the
     * mandate page, #731); null when they can't be read.
     */
    val offers: Int?,
) {
    /** Whether the line shows: exactly when [label] has a segment (a pool, a visit, an offer or an interest). */
    val shown: Boolean get() = label != null

    /** "12 biens · 1 intéressé · 3 visites · 2 offres", with zero segments left out; null when nothing is left. */
    val label: String?
        get() = listOfNotNull(
            properties.takeIf { it > 0 }?.let { "$it\u00A0" + plural(it, "bien", "biens") },
            MatchRules.interest(interested),
            visits?.takeIf { it > 0 }?.let { "$it\u00A0" + plural(it, "visite", "visites") },
            offers?.takeIf { it > 0 }?.let { "$it\u00A0" + plural(it, "offre", "offres") },
        ).joinToString(" · ").ifEmpty { null }

    val url: String get() = "/mandates/$mandateId#matches-title"

    companion object {
        /** The home card: null when the stats can't be read, so the line is left out. */
        fun of(mandate: Mandate, stats: MandateStats?): SearchStatsView? = stats?.let {
            SearchStatsView(
                mandateId = mandate.id,
                properties = it.properties,
                interested = it.interested,
                visits = it.upcomingVisits + it.completedVisits,
                offers = it.offers,
            )
        }

        /**
         * The mandate page, from the live matches, visits and offers (the caller filters out a stayed match and its
         * offer, #731); [offers] null when unreadable.
         */
        fun of(mandate: Mandate, matches: List<Match>, visits: VisitStats?, offers: Int?): SearchStatsView =
            SearchStatsView(
                mandateId = mandate.id,
                properties = matches.count { it.status in MatchRules.ORDER },
                interested = matches.count { it.status == MatchStatus.ACCEPTED },
                visits = visits?.total,
                offers = offers,
            )

        private fun plural(count: Int, one: String, many: String): String = if (count > 1) many else one
    }
}
