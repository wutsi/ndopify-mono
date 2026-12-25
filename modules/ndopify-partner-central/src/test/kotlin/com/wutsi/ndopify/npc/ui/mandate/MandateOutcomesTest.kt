package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateOutcomesTest {
    private val client = MandateRules.words(MandateType.SEARCH, ListingType.RENTAL)
    private val landlord = MandateRules.words(MandateType.LISTING, ListingType.RENTAL)

    @Test
    fun `sent names the address`() {
        assertEquals("Mandat envoyé à a@b.cm pour signature.", MandateOutcomes.text(MandateController.SENT, client, "à a@b.cm", false))
        assertEquals("Mandat renvoyé au locataire pour signature.", MandateOutcomes.text(MandateController.RESENT, client, client.to, false))
    }

    @Test
    fun `email-conflict is worded for the landlord`() {
        assertTrue(MandateOutcomes.text(MandateController.EMAIL_CONFLICT, landlord, landlord.to, false)!!.contains("du propriétaire"))
        assertTrue(MandateOutcomes.text(MandateController.EMAIL_CONFLICT, client, client.to, false)!!.contains("du locataire"))
    }

    @Test
    fun `closed is worded for a sale or a lease`() {
        assertEquals("Mandat fermé : félicitations pour cette vente !", MandateOutcomes.text(MandateController.CLOSED, client, client.to, true))
        assertEquals("Mandat fermé : félicitations pour ce bail !", MandateOutcomes.text(MandateController.CLOSED, client, client.to, false))
    }

    @Test
    fun `an unknown outcome has no text`() {
        assertNull(MandateOutcomes.text("whatever", client, client.to, false))
    }

    @Test
    fun `changed is a warning, email-conflict and error are errors, sent is a success`() {
        assertEquals("warning", MandateOutcomes.style(MandateController.CHANGED))
        assertEquals("error", MandateOutcomes.style(MandateController.EMAIL_CONFLICT))
        assertEquals("error", MandateOutcomes.style(MandateController.FAILED))
        assertEquals("success", MandateOutcomes.style(MandateController.SENT))
    }

    @Test
    fun `renewal stop outcomes have the approved wording and tones`() {
        assertEquals(
            "Le renouvellement automatique est arrêté.",
            MandateOutcomes.text(MandateController.RENEWAL_STOPPED, client, client.to, false),
        )
        assertEquals(
            "Le renouvellement n'a pas pu être modifié. Réessayez.",
            MandateOutcomes.text(MandateController.RENEWAL_STOP_FAILED, client, client.to, false),
        )
        assertEquals("success", MandateOutcomes.style(MandateController.RENEWAL_STOPPED))
        assertEquals("error", MandateOutcomes.style(MandateController.RENEWAL_STOP_FAILED))
    }
}
