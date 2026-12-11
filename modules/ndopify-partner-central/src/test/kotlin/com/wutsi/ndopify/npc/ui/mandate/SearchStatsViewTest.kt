package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SearchStatsViewTest {
    private val mandate = Mandate(
        id = 201,
        mandateType = MandateType.SEARCH,
        status = MandateStatus.APPROVED,
    )

    @Test
    fun `label - pool, interest, visits and offers`() {
        val stats = SearchStatsView.of(mandate, MandateStats(201, 12, 1, 1, 2, offers = 2))!!

        assertEquals(12, stats.properties)
        assertEquals(1, stats.interested)
        assertEquals("12\u00A0biens · 1\u00A0intéressé · 3\u00A0visites · 2\u00A0offres", stats.label)
        assertEquals("/mandates/201#matches-title", stats.url)
    }

    @Test
    fun `label drops zero segments`() {
        assertEquals("12\u00A0biens", SearchStatsView.of(mandate, MandateStats(201, 12, 0, 0, 0))!!.label)
        assertEquals(
            "12\u00A0biens · 3\u00A0visites",
            SearchStatsView.of(mandate, MandateStats(201, 12, 0, 1, 2))!!.label,
        )
        assertEquals(
            "12\u00A0biens · 1\u00A0intéressé",
            SearchStatsView.of(mandate, MandateStats(201, 12, 1, 0, 0))!!.label,
        )
    }

    @Test
    fun `label - empty`() {
        val stats = SearchStatsView.of(mandate, MandateStats(201))!!
        assertNull(stats.label)
        assertFalse(stats.shown)
    }

    @Test
    fun `shown exactly when the label exists`() {
        // A visit alone
        val visits = SearchStatsView(1, 0, 0, 2, 0)
        assertEquals("2\u00A0visites", visits.label)
        assertTrue(visits.shown)
        // An interested client, no pool
        val interested = SearchStatsView(1, 0, 1, 0, 0)
        assertEquals("1\u00A0intéressé", interested.label)
        assertTrue(interested.shown)
        // Nothing at all
        val none = SearchStatsView(1, 0, 0, 0, 0)
        assertNull(none.label)
        assertFalse(none.shown)
    }

    @Test
    fun `label - no pool but visits`() {
        val stats = SearchStatsView.of(mandate, MandateStats(201, properties = 0, interested = 0, upcomingVisits = 1, completedVisits = 1))!!
        assertEquals("2\u00A0visites", stats.label)
        assertTrue(stats.shown)
    }

    @Test
    fun `stats unavailable`() {
        assertNull(SearchStatsView.of(mandate, null))
    }

    @Test
    fun `label - plural interest`() {
        assertEquals(
            "2\u00A0biens · 2\u00A0intéressés",
            SearchStatsView(1, 2, 2, 0, 0).label,
        )
    }

    @Test
    fun `label - singular`() {
        assertEquals(
            "1\u00A0bien · 1\u00A0intéressé · 1\u00A0visite · 1\u00A0offre",
            SearchStatsView.of(mandate, MandateStats(201, 1, 1, 0, 1, offers = 1))!!.label,
        )
    }

    @Test
    fun `mandate page - visits unavailable`() {
        val stats = SearchStatsView.of(mandate, emptyList(), null, null)

        assertNull(stats.label)
        assertNull(stats.visits)
    }

    @Test
    fun `ends with the offers`() {
        assertEquals(
            "12\u00A0biens · 1\u00A0intéressé · 3\u00A0visites · 2\u00A0offres",
            SearchStatsView(1, 12, 1, 3, 2).label,
        )
    }

    @Test
    fun `one offer is singular`() {
        assertEquals(
            "1\u00A0bien · 1\u00A0intéressé · 1\u00A0visite · 1\u00A0offre",
            SearchStatsView(1, 1, 1, 1, 1).label,
        )
    }

    @Test
    fun `no offer, no segment`() {
        assertEquals(
            "12\u00A0biens · 1\u00A0intéressé · 3\u00A0visites",
            SearchStatsView(1, 12, 1, 3, 0).label,
        )
    }

    @Test
    fun `the offers can't be read - no offer segment`() {
        val stats = SearchStatsView(1, 12, 1, 3, null)

        assertEquals("12\u00A0biens · 1\u00A0intéressé · 3\u00A0visites", stats.label)
        assertTrue(stats.shown)
    }

    @Test
    fun `an offer alone shows the line`() {
        val stats = SearchStatsView(1, 0, 0, 0, 1)

        assertTrue(stats.shown)
        assertEquals("1\u00A0offre", stats.label)
    }

    @Test
    fun `of mandate and stats copies the offers`() {
        assertEquals(4, SearchStatsView.of(mandate, MandateStats(201, offers = 4))!!.offers)
    }
}
