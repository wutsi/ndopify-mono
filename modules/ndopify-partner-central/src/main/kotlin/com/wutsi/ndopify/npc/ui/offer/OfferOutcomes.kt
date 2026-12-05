package com.wutsi.ndopify.npc.ui.offer

/**
 * The wording of an offer action's outcome, the form's save, the edit and the deletion. [text] is the sentence, null
 * for an outcome it doesn't know; [style] its alert tone, like the mandate page's [com.wutsi.ndopify.npc.ui.mandate.MandateOutcomes].
 */
object OfferOutcomes {
    const val CREATED = "created"
    const val UPDATED = "updated"
    const val CHANGED = "changed"
    const val ERROR = "error"
    const val DELETED = "offer-deleted"

    /** The sentence of [outcome], or null when it has none. */
    fun text(outcome: String): String? = when (outcome) {
        CREATED -> "Brouillon enregistré."
        UPDATED -> "Modifications enregistrées."
        CHANGED -> "Cette offre a changé entre-temps : vérifiez-la avant de recommencer."
        ERROR -> "Action impossible pour le moment. Réessayez dans quelques instants."
        DELETED -> "Brouillon supprimé. Le bien peut de nouveau recevoir une offre."
        else -> null
    }

    /** `warning` when the offer changed meanwhile, `error` on a failure, else `success`. */
    fun style(outcome: String): String = when (outcome) {
        CHANGED -> "warning"
        ERROR -> "error"
        else -> "success"
    }
}
