package com.wutsi.ndopify.npc.ui.listing

import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.npc.ui.match.MatchRules
import com.wutsi.ndopify.npc.ui.visit.VisitStats

/** A published listing's activity: who it interested, its visits and the offers it received. */
data class ListingStatsView(val interest: String?, val visits: VisitStats?, val offers: Int) {
    /**
     * "2 personnes intéressées · 3 visites · 3 offres"; the visits are left out when they can't be read, a zero
     * segment is left out, and null when nothing is left to show (no line). The mandate page builds [interest] with
     * `MatchRules.interestShort` and so reads "2 intéressées · 3 visites · 3 offres".
     */
    val label: String?
        get() = listOfNotNull(
            interest,
            visits?.totalLabel,
            offers.takeIf { it > 0 }?.let { "$it\u00A0" + plural(it, "offre", "offres") },
        ).joinToString(" · ").ifEmpty { null }

    companion object {
        /** Null when the stats can't be had: the line is then left out. */
        fun of(stats: ListingStats?): ListingStatsView? = stats?.let {
            ListingStatsView(
                interest = MatchRules.interest(it.interested),
                visits = VisitStats(it.upcomingVisits, it.completedVisits),
                offers = it.offers,
            )
        }

        private fun plural(count: Int, one: String, many: String): String = if (count > 1) many else one
    }
}
