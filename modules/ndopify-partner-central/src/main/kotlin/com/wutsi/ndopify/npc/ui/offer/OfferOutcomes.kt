package com.wutsi.ndopify.npc.ui.offer

/**
 * The wording of an offer action's outcome shown on the offer's own page — the form's save and the edit, the send,
 * its resend, the withdrawal, the handoff and the accepted offer's close.
 * [text] is the sentence, null for an outcome it doesn't know; [title] the flash's bold first line when
 * it has one; [style] its alert tone, like the mandate page's [com.wutsi.ndopify.npc.ui.mandate.MandateOutcomes]. The
 * deletion is worded by the mandate page, not here.
 *
 * A send refused because the draft can no longer leave ([SEND_UNPUBLISHED], [SEND_MATCH], [SEND_MANDATE]) is not a
 * sentence but a view of the draft ([blocked]): the page words its reason, links the way back and drops *Modifier*
 * and *Envoyer au client*, as the approved 2026-12-26 prototype does.
 */
object OfferOutcomes {
    const val CREATED = "created"
    const val UPDATED = "updated"
    const val CHANGED = "changed"
    const val ERROR = "error"
    const val SENT = "sent"

    /** #920: the waiting customer's offer e-mail was sent again. */
    const val RESENT = "resent"

    /** #920: the resend was throttled because an e-mail was just sent. */
    const val RATE_LIMITED = "rate-limited"

    /** #959: the listing's Agent transmitted the Offer to the Owner (sale and rental wording). */
    const val TRANSMITTED = "transmitted"

    /** #959: the transmission was refused because the Offer moved on. */
    const val TRANSMIT_CHANGED = "transmit-changed"

    /** #959: the transmission failed. */
    const val TRANSMIT_ERROR = "transmit-error"
    const val WITHDRAWN = "withdrawn"
    const val FORWARDED = "forwarded"
    const val SEND_CHANGED = "send-changed"
    const val ALREADY_SENT = "already-sent"
    const val SEND_UNPUBLISHED = "send-unpublished"
    const val SEND_MATCH = "send-match"
    const val SEND_MANDATE = "send-mandate"

    /** #520: the accepted offer closed at its price. */
    const val CLOSED = "closed"

    /** #520: the close was refused because the offer moved on. */
    const val CLOSE_CHANGED = "close-changed"

    /** #520: the close was refused because the offer is no longer accepted. */
    const val CLOSE_NOT_ACCEPTED = "close-not-accepted"

    /** #520: the close was refused because a mandate is no longer under offer. */
    const val CLOSE_NOT_UNDER_OFFER = "close-not-under-offer"

    /** #519: the accepted deal was declared sans suite. */
    const val FALLEN_THROUGH = "sans-suite"

    private val BLOCKED = setOf(SEND_UNPUBLISHED, SEND_MATCH, SEND_MANDATE)

    /**
     * The sentence of [outcome], or null when it has none. A [sale] closes in the sale's words (*Vente clôturée*), a
     * rental in the rental's.
     */
    fun text(outcome: String, sale: Boolean = false): String? = when (outcome) {
        CREATED -> "Brouillon enregistré."
        UPDATED -> "Modifications enregistrées."
        CHANGED -> "Cette offre a changé entre-temps : vérifiez-la avant de recommencer."
        ERROR -> "Action impossible pour le moment. Réessayez dans quelques instants."
        SENT -> "Offre envoyée à votre client."
        RESENT -> "Un e-mail a été renvoyé au client."
        RATE_LIMITED -> "Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes."
        TRANSMITTED -> if (sale) "Offre transmise à votre vendeur." else "Offre transmise à votre propriétaire."
        TRANSMIT_CHANGED -> "Cette offre a changé entre-temps : vérifiez-la avant de recommencer."
        TRANSMIT_ERROR -> "Action impossible pour le moment. Réessayez dans quelques instants."
        WITHDRAWN -> "Offre retirée."
        FORWARDED -> "Offre envoyée à l'agent du bien."
        SEND_CHANGED -> "Le brouillon a changé entre-temps. Relisez-le, puis envoyez-le."
        ALREADY_SENT -> "Elle attend la signature de votre client."
        CLOSED -> if (sale) "Vente clôturée." else "Location clôturée."
        CLOSE_CHANGED -> "L'offre a changé entre-temps. Vérifiez ses conditions, puis confirmez de nouveau."
        CLOSE_NOT_ACCEPTED -> "L'offre n'est plus acceptée : elle ne peut pas être clôturée."
        CLOSE_NOT_UNDER_OFFER -> "Un des deux mandats n'est plus sous offre."
        FALLEN_THROUGH -> "Sans suite enregistré."
        else -> null
    }

    /** The bold first line of [outcome]'s flash, or null when it is one sentence. */
    fun title(outcome: String): String? = when (outcome) {
        SEND_CHANGED -> "Offre non envoyée"
        ALREADY_SENT -> "Offre déjà envoyée"
        CLOSE_CHANGED -> "Clôture non enregistrée"
        CLOSE_NOT_ACCEPTED, CLOSE_NOT_UNDER_OFFER -> "Clôture impossible"
        TRANSMIT_CHANGED -> "Offre non transmise"
        TRANSMIT_ERROR -> "Transmission impossible"
        else -> null
    }

    /** `warning` when the offer changed meanwhile or the resend was throttled, `error` on a failure, else `success`. */
    fun style(outcome: String): String = when (outcome) {
        CHANGED, SEND_CHANGED, ALREADY_SENT, RATE_LIMITED,
        CLOSE_CHANGED, CLOSE_NOT_ACCEPTED, CLOSE_NOT_UNDER_OFFER, TRANSMIT_CHANGED -> "warning"
        ERROR, TRANSMIT_ERROR -> "error"
        else -> "success"
    }

    /** [outcome] when it is a send refused because the draft can no longer leave, else null. */
    fun blocked(outcome: String): String? = outcome.takeIf { it in BLOCKED }
}
