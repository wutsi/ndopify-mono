package com.wutsi.ndopify.npc.ui.offer

/**
 * The wording of an offer action's outcome shown on the offer's own page — the form's save and the edit, the send,
 * the withdrawal, the handoff, the own-inventory transmission and the relayed refusal. [text] is the sentence, null
 * for an outcome it doesn't know; [title] the flash's bold first line when
 * it has one; [style] its alert tone, like the mandate page's [com.wutsi.ndopify.npc.ui.mandate.MandateOutcomes]. The
 * deletion is worded by the mandate page, not here.
 *
 * A send refused because the draft can no longer leave ([SEND_UNPUBLISHED], [SEND_MATCH], [SEND_MANDATE]) is not a
 * sentence but a view of the draft ([blocked]): the page words its reason, links the way back and drops *Modifier*
 * and *Envoyer au client*, as the approved 2026-12-05 prototype does.
 */
object OfferOutcomes {
    const val CREATED = "created"
    const val UPDATED = "updated"
    const val CHANGED = "changed"
    const val ERROR = "error"
    const val SENT = "sent"
    const val WITHDRAWN = "withdrawn"
    const val FORWARDED = "forwarded"
    const val TRANSMITTED = "transmitted"
    const val RELAYED = "relayed"
    const val SEND_CHANGED = "send-changed"
    const val ALREADY_SENT = "already-sent"
    const val SEND_UNPUBLISHED = "send-unpublished"
    const val SEND_MATCH = "send-match"
    const val SEND_MANDATE = "send-mandate"

    private val BLOCKED = setOf(SEND_UNPUBLISHED, SEND_MATCH, SEND_MANDATE)

    /**
     * The sentence of [outcome], or null when it has none. A forward on the own inventory went straight to the owner
     * ([selfListing]): A is also the listing's agent, so no listing agent receives it.
     */
    fun text(outcome: String, selfListing: Boolean = false): String? = when (outcome) {
        CREATED -> "Brouillon enregistré."
        UPDATED -> "Modifications enregistrées."
        CHANGED -> "Cette offre a changé entre-temps : vérifiez-la avant de recommencer."
        ERROR -> "Action impossible pour le moment. Réessayez dans quelques instants."
        SENT -> "Offre envoyée à votre client."
        WITHDRAWN -> "Offre retirée."
        FORWARDED -> if (selfListing) {
            "Offre transmise au propriétaire."
        } else {
            "Offre envoyée à l'agent du bien."
        }
        TRANSMITTED -> "Offre transmise au propriétaire."
        RELAYED -> "Refus déclaré. L'agent de l'acheteur est prévenu."
        SEND_CHANGED -> "Le brouillon a changé entre-temps. Relisez-le, puis envoyez-le."
        ALREADY_SENT -> "Elle attend la signature de votre client."
        else -> null
    }

    /** The bold first line of [outcome]'s flash, or null when it is one sentence. */
    fun title(outcome: String): String? = when (outcome) {
        SEND_CHANGED -> "Offre non envoyée"
        ALREADY_SENT -> "Offre déjà envoyée"
        else -> null
    }

    /** `warning` when the offer changed meanwhile, `error` on a failure, else `success`. */
    fun style(outcome: String): String = when (outcome) {
        CHANGED, SEND_CHANGED, ALREADY_SENT -> "warning"
        ERROR -> "error"
        else -> "success"
    }

    /** [outcome] when it is a send refused because the draft can no longer leave, else null. */
    fun blocked(outcome: String): String? = outcome.takeIf { it in BLOCKED }
}
