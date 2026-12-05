package com.wutsi.ndopify.npc.ui.offer

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OfferOutcomesTest {
    @Test
    fun created() {
        assertEquals("Brouillon enregistré.", OfferOutcomes.text("created"))
        assertEquals("success", OfferOutcomes.style("created"))
    }

    @Test
    fun updated() {
        assertEquals("Modifications enregistrées.", OfferOutcomes.text("updated"))
        assertEquals("success", OfferOutcomes.style("updated"))
    }

    @Test
    fun changed() {
        assertEquals(
            "Cette offre a changé entre-temps : vérifiez-la avant de recommencer.",
            OfferOutcomes.text("changed"),
        )
        assertEquals("warning", OfferOutcomes.style("changed"))
    }

    @Test
    fun error() {
        assertEquals(
            "Action impossible pour le moment. Réessayez dans quelques instants.",
            OfferOutcomes.text("error"),
        )
        assertEquals("error", OfferOutcomes.style("error"))
    }

    @Test
    fun `offer deleted`() {
        assertEquals(
            "Brouillon supprimé. Le bien peut de nouveau recevoir une offre.",
            OfferOutcomes.text("offer-deleted"),
        )
        assertEquals("success", OfferOutcomes.style("offer-deleted"))
    }

    @Test
    fun `an unknown outcome has no text`() {
        assertNull(OfferOutcomes.text("unknown"))
    }
}
