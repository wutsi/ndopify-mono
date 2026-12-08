package com.wutsi.ndopify.npc.ui.listing

/** The card groups of a published listing's *Suivi des correspondances* (the prototype's groups, in their display order). */
enum class ProposalGroup(val label: String) {
    REQUESTED("À confirmer"),
    UPCOMING("Visites à venir"),
    TO_DO("À faire"),
    INTERESTED("Intéressés"),
    WAITING("En attente"),
    UNDER_OFFER("Sous offre"),
}

/** A group of proposal cards under its visible heading: "À confirmer (1)". */
data class ProposalGroupView(val label: String, val rows: List<ProposalRow>)
