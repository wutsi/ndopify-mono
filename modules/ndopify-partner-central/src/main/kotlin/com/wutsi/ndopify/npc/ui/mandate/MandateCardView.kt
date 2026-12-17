package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.npc.ui.listing.ListingLineView

/**
 * A mandate, as its card in the Espace agent's *Mes mandats* shows it: in progress, or ended read-only in *Terminés*
 * ([closedOn] set).
 */
data class MandateCardView(
    val id: Long,
    val title: String,
    /** The client the mandate is for, the card's title; null when the customer couldn't be loaded (the title leads). */
    val clientName: String? = null,
    /** A landlord's listing (the key icon before the title), not a search (the magnifying glass). */
    val owner: Boolean,
    /** A SALE mandate: the card carries the "Vente" tag. */
    val sale: Boolean,
    val tag: MandateRules.Tag,
    /** Sector (neighbourhoods only: the city is the agent's), amount and moving date: term → value. */
    val facts: List<Pair<String, String>>,
    /** A landlord's signed mandate only: its listing's status; null when the listings can't be had. */
    val listing: ListingLineView?,
    /** A published listing only: "2 intéressés · 3 visites"; null before, or when its stats can't be had. */
    val stats: String? = null,
    /** A signed search only: "12 biens · 1 intéressé · 3 visites"; null before or when its stats can't be had. */
    val searchStats: SearchStatsView? = null,
    /** An ended mandate only: "Clôturé le …" / "Annulé le …". */
    val closedOn: String? = null,
)
