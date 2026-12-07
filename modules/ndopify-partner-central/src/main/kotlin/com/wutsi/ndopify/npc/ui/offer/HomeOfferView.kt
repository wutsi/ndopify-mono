package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.mandate.MandateRules

/**
 * One live offer card of the Espace agent's *Offres* section: its linked title (number and compact price), B- or
 * A-side status pill, one date line ([facts]: what is waited for and until when) and the buyer · property line
 * ([context]). Never a term, a document nor a contact detail.
 */
data class HomeOfferView(
    val id: Long,
    val href: String,
    val title: String,
    val tag: MandateRules.Tag,
    val facts: String,
    val context: String,
)

/**
 * The home's two groups: [received], another agent's buyer on the agent's listings, and [sent], its own offers.
 * [unavailable] is a failed read — rendered as the section's error, never as an empty section; [empty] is a successful
 * read with nothing running, and the section is not rendered at all.
 */
data class HomeOffersView(
    val received: List<HomeOfferView>,
    val sent: List<HomeOfferView>,
    val unavailable: Boolean = false,
) {
    val count: Int get() = received.size + sent.size
    val empty: Boolean get() = !unavailable && count == 0
}
