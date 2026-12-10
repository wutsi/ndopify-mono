package com.wutsi.ndopify.npc.ui.listing

import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.npc.ui.match.MatchRules
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListingStatsViewTest {
    @Test
    fun label() {
        assertEquals("2\u00A0personnes intéressées · 3\u00A0visites", ListingStatsView.of(ListingStats(501, 2, 1, 2))?.label)
        assertEquals("1\u00A0personne intéressée · 1\u00A0visite", ListingStatsView.of(ListingStats(501, 1, 0, 1))?.label)
        assertNull(ListingStatsView.of(ListingStats(501, 0, 0, 0))?.label)
        assertEquals(
            "2\u00A0visites",
            ListingStatsView.of(ListingStats(501, 0, 0, 2))?.label,
        )
        assertEquals("2\u00A0personnes intéressées", ListingStatsView(MatchRules.interest(2), null, 0).label)
        assertNull(ListingStatsView(MatchRules.interestShort(0), null, 0).label)
        assertNull(ListingStatsView.of(null))
    }

    @Test
    fun `ends with the offers`() {
        assertEquals(
            "2\u00A0personnes intéressées · 3\u00A0visites · 3\u00A0offres",
            ListingStatsView.of(ListingStats(501, 2, 1, 2, 3))?.label,
        )
    }

    @Test
    fun `one offer is singular`() {
        assertEquals(
            "2\u00A0personnes intéressées · 3\u00A0visites · 1\u00A0offre",
            ListingStatsView.of(ListingStats(501, 2, 1, 2, 1))?.label,
        )
    }

    @Test
    fun `no offer, no segment`() {
        assertEquals(
            "2\u00A0personnes intéressées · 3\u00A0visites",
            ListingStatsView.of(ListingStats(501, 2, 1, 2, 0))?.label,
        )
    }
}
