package com.wutsi.ndopify.npc.ui.offer

/**
 * The relayed-refusal form of the own-inventory and received pages: the reason's `OfferRefusalReason` name, the
 * optional *Précisions* and the offer's version. Strings so a hand-edited value is a field error, never a 400.
 */
data class OfferRelayForm(
    val reason: String = "",
    val comment: String = "",
    val version: Long = 0,
)
