package com.wutsi.ndopify.npc.ui.home

import com.wutsi.ndopify.npc.ui.common.ReviewRowView

/**
 * An assignment, as its card on the Espace agent shows it. Anti-bypass: nothing about the customer (no id, no comments),
 * and the neighbourhoods are the only location, until the agent accepts.
 */
data class AssignmentView(
    val id: Long,
    val title: String,
    /** A landlord's listing (the key icon before the title), not a search (the magnifying glass). */
    val owner: Boolean,
    /** A SALE mandate: the card carries the "Vente" tag. */
    val sale: Boolean,
    val sectorTerm: String,
    val sector: String?,
    val priceTerm: String,
    val price: String,
    val movingTerm: String,
    val moving: String?,
    /** Epoch ms, for home.js' countdown. */
    val expiresAt: Long,
    /** The time left when the page was rendered: what the page shows without JS. */
    val remaining: String,
    /** True under 15 minutes left: the page can treat the card as urgent before home.js runs. */
    val urgent: Boolean,
    /** The "Voir les détails" rows: term → value. */
    val details: List<ReviewRowView>,
    /**
     * The customer is an expat (`MandateSummary.expat`, ndopify-server's rule): the card's *Expat* badge (#448). The
     * only customer attribute before acceptance — never the nationality itself.
     */
    val expat: Boolean = false,
)
