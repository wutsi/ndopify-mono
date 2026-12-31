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
    fun sent() {
        assertEquals("Offre envoyée à votre client.", OfferOutcomes.text("sent"))
        assertNull(OfferOutcomes.title("sent"))
        assertEquals("success", OfferOutcomes.style("sent"))
    }

    @Test
    fun withdrawn() {
        assertEquals("Offre retirée.", OfferOutcomes.text("withdrawn"))
        assertEquals("success", OfferOutcomes.style("withdrawn"))
    }

    @Test
    fun `already sent`() {
        assertEquals("Offre déjà envoyée", OfferOutcomes.title("already-sent"))
        assertEquals("Elle attend la signature de votre client.", OfferOutcomes.text("already-sent"))
        assertEquals("warning", OfferOutcomes.style("already-sent"))
    }

    @Test
    fun `send changed`() {
        assertEquals("Offre non envoyée", OfferOutcomes.title("send-changed"))
        assertEquals("Le brouillon a changé entre-temps. Relisez-le, puis envoyez-le.", OfferOutcomes.text("send-changed"))
        assertEquals("warning", OfferOutcomes.style("send-changed"))
    }

    @Test
    fun `a refused send names its reason`() {
        assertEquals(OfferOutcomes.SEND_UNPUBLISHED, OfferOutcomes.blocked("send-unpublished"))
        assertEquals(OfferOutcomes.SEND_MATCH, OfferOutcomes.blocked("send-match"))
        assertEquals(OfferOutcomes.SEND_MANDATE, OfferOutcomes.blocked("send-mandate"))
        assertNull(OfferOutcomes.blocked("sent"))
        assertNull(OfferOutcomes.text("send-unpublished"))
    }

    @Test
    fun `an unknown outcome has no text`() {
        assertNull(OfferOutcomes.text("unknown"))
    }

    // #516: the handoff and the transmission. #629: the relayed refusal outcome is gone.

    @Test
    fun `a forward to the listing's agent says so`() {
        assertEquals("Offre envoyée à l'agent du bien.", OfferOutcomes.text(OfferOutcomes.FORWARDED))
        assertEquals("success", OfferOutcomes.style(OfferOutcomes.FORWARDED))
    }

    // #520: the accepted offer's close.

    @Test
    fun `the closed outcome names the deal in the offer's type`() {
        assertEquals("Location clôturée.", OfferOutcomes.text(OfferOutcomes.CLOSED))
        assertEquals("Vente clôturée.", OfferOutcomes.text(OfferOutcomes.CLOSED, sale = true))
        assertEquals("success", OfferOutcomes.style(OfferOutcomes.CLOSED))
        assertNull(OfferOutcomes.title(OfferOutcomes.CLOSED))
    }

    @Test
    fun `a close the server refused says what happened`() {
        assertEquals("Clôture non enregistrée", OfferOutcomes.title(OfferOutcomes.CLOSE_CHANGED))
        assertEquals(
            "L'offre a changé entre-temps. Vérifiez ses conditions, puis confirmez de nouveau.",
            OfferOutcomes.text(OfferOutcomes.CLOSE_CHANGED),
        )
        assertEquals("warning", OfferOutcomes.style(OfferOutcomes.CLOSE_CHANGED))

        assertEquals("Clôture impossible", OfferOutcomes.title(OfferOutcomes.CLOSE_NOT_ACCEPTED))
        assertEquals(
            "L'offre n'est plus acceptée : elle ne peut pas être clôturée.",
            OfferOutcomes.text(OfferOutcomes.CLOSE_NOT_ACCEPTED),
        )
        assertEquals("warning", OfferOutcomes.style(OfferOutcomes.CLOSE_NOT_ACCEPTED))

        assertEquals("Clôture impossible", OfferOutcomes.title(OfferOutcomes.CLOSE_NOT_UNDER_OFFER))
        assertEquals(
            "Un des deux mandats n'est plus sous offre.",
            OfferOutcomes.text(OfferOutcomes.CLOSE_NOT_UNDER_OFFER),
        )
        assertEquals("warning", OfferOutcomes.style(OfferOutcomes.CLOSE_NOT_UNDER_OFFER))
    }

    // #519: the accepted deal's fall-through.

    @Test
    fun `the sans-suite outcome is a success with no title`() {
        assertEquals("Sans suite enregistré.", OfferOutcomes.text(OfferOutcomes.FALLEN_THROUGH))
        assertNull(OfferOutcomes.title(OfferOutcomes.FALLEN_THROUGH))
        assertEquals("success", OfferOutcomes.style(OfferOutcomes.FALLEN_THROUGH))
    }

    // #920: the e-mail resend on the offer's page.

    @Test
    fun `resent says the e-mail left, and the throttle says to wait`() {
        assertEquals("Un e-mail a été renvoyé au client.", OfferOutcomes.text(OfferOutcomes.RESENT))
        assertNull(OfferOutcomes.title(OfferOutcomes.RESENT))
        assertEquals("success", OfferOutcomes.style(OfferOutcomes.RESENT))

        assertEquals(
            "Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes.",
            OfferOutcomes.text(OfferOutcomes.RATE_LIMITED),
        )
        assertNull(OfferOutcomes.title(OfferOutcomes.RATE_LIMITED))
        assertEquals("warning", OfferOutcomes.style(OfferOutcomes.RATE_LIMITED))
    }

    @Test
    fun `TRANSMITTED - the listing's Agent's transmission wording follows the listing type`() {
        assertEquals("Offre transmise à votre propriétaire.", OfferOutcomes.text(OfferOutcomes.TRANSMITTED))
        assertEquals("Offre transmise à votre vendeur.", OfferOutcomes.text(OfferOutcomes.TRANSMITTED, sale = true))
        assertNull(OfferOutcomes.title(OfferOutcomes.TRANSMITTED))
        assertEquals("success", OfferOutcomes.style(OfferOutcomes.TRANSMITTED))
    }

    @Test
    fun `TRANSMIT_CHANGED and TRANSMIT_ERROR - the transmission outcome flashes`() {
        assertEquals(
            "Cette offre a changé entre-temps : vérifiez-la avant de recommencer.",
            OfferOutcomes.text(OfferOutcomes.TRANSMIT_CHANGED),
        )
        assertEquals("Offre non transmise", OfferOutcomes.title(OfferOutcomes.TRANSMIT_CHANGED))
        assertEquals("warning", OfferOutcomes.style(OfferOutcomes.TRANSMIT_CHANGED))
        assertEquals(
            "Action impossible pour le moment. Réessayez dans quelques instants.",
            OfferOutcomes.text(OfferOutcomes.TRANSMIT_ERROR),
        )
        assertEquals("Transmission impossible", OfferOutcomes.title(OfferOutcomes.TRANSMIT_ERROR))
        assertEquals("error", OfferOutcomes.style(OfferOutcomes.TRANSMIT_ERROR))
    }
}
