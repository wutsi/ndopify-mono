package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.ui.match.MatchRules
import com.wutsi.ndopify.npc.ui.visit.VisitStats

/**
 * A signed search's one-line activity: the current matching pool, the client's interest, the visits and the offers on
 * the mandate. See `docs/superpowers/specs/2026-11-05-search-mandate-stats-design.md`.
 */
data class SearchStatsView(
    val mandateId: Long,
    /** Matches still in play: ACTIVE, PROPOSED, ACCEPTED and EXPIRED. */
    val properties: Int,
    /** Matches the client accepted. */
    val interested: Int,
    /** Upcoming + completed visits; null when they can't be read. */
    val visits: Int?,
    /** Every offer of the mandate, whatever its state; null when they can't be read. */
    val offers: Int?,
) {
    /** Whether the mandate page shows the line: a pool, a visit or an offer to count. */
    val shown: Boolean get() = properties > 0 || (visits ?: 0) > 0 || (offers ?: 0) > 0

    /** "12 biens · 1 intéressé · 3 visites · 2 offres", with zero segments left out; the empty state otherwise. */
    val label: String
        get() {
            if (!shown) return EMPTY
            return listOfNotNull(
                properties.takeIf { it > 0 }?.let { "$it\u00A0" + plural(it, "bien", "biens") },
                interested.takeIf { it > 0 }?.let { "$it\u00A0" + plural(it, "intéressé", "intéressés") },
                visits?.takeIf { it > 0 }?.let { "$it\u00A0" + plural(it, "visite", "visites") },
                offers?.takeIf { it > 0 }?.let { "$it\u00A0" + plural(it, "offre", "offres") },
            ).joinToString(" · ")
        }

    val url: String get() = "/mandates/$mandateId#matches-title"

    companion object {
        const val EMPTY = "Aucun bien correspondant pour l'instant"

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

        /** The mandate page, from the matches, visits and offers it already loaded; [offers] null when unreadable. */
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
