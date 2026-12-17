package com.wutsi.ndopify.npc.ui.listing

/** The card groups of a listing's *Suivi des correspondances* (the prototype's groups, in their display order). */
enum class ProposalGroup(val label: String) {
    REQUESTED("À confirmer"),
    UPCOMING("Visites à venir"),
    TO_DO("À faire"),
    INTERESTED("Intéressés"),
    WAITING("En attente"),
    UNDER_OFFER("Sous offre"),

    /** Refused and expired proposals: history, after the live groups (#738). */
    ENDED("Terminés"),
}

/**
 * A group of proposal cards under its visible heading: the label, then its card count when more than one.
 */
data class ProposalGroupView(val label: String, val rows: List<ProposalRow>)
