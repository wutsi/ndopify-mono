package com.wutsi.ndopify.npc.ui.match

/** The card groups of *Suivi des correspondances*, in the order of whose turn it is (the prototype's groups). */
enum class MatchGroup(val label: String) {
    NEW("Nouveaux · Retenus"),
    REQUESTED("À confirmer"),
    TO_DO("À faire"),
    WAITING("En attente"),
    UNDER_OFFER("Sous offre"),
}

/**
 * A group of cards under its visible heading: the label, then its card count when more than one; the section has
 * no summary line.
 */
data class MatchGroupView(val label: String, val matches: List<MatchView>)
