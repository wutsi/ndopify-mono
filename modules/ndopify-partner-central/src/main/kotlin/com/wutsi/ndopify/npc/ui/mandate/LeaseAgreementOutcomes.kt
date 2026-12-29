package com.wutsi.ndopify.npc.ui.mandate

/**
 * The Lease agreement pages' outcome flashes and their wording, tones and icons: the prototype's success sentences
 * for a saved, updated, sent, resent or cancelled agreement, the stale warning and the failure sentence. The French
 * copy lives here once; the controller flashes the outcome key and the view renders its [LeaseFlashView].
 */
object LeaseAgreementOutcomes {
    const val SAVED = "saved"
    const val UPDATED = "updated"
    const val SENT = "sent"
    const val RESENT = "resent"
    const val CANCELLED = "cancelled"
    const val CHANGED = "changed"
    const val ERROR = "error"

    val OUTCOMES = listOf(SAVED, UPDATED, SENT, RESENT, CANCELLED, CHANGED, ERROR)

    const val SAVED_TEXT = "Brouillon enregistré."
    const val UPDATED_TEXT = "Modifications enregistrées."
    const val SENT_TEXT = "Contrat de bail envoyé au propriétaire et au locataire pour signature."
    const val RESENT_TEXT = "Contrat de bail renvoyé au propriétaire et au locataire pour signature."
    const val CANCELLED_TEXT = "Contrat de bail annulé."
    const val CHANGED_TEXT =
        "Ce contrat de bail a changé entre-temps : vérifiez son état avant de recommencer."
    const val ERROR_TEXT = "Action impossible pour le moment. Réessayez dans quelques instants."

    private val TEXTS = mapOf(
        SAVED to SAVED_TEXT,
        UPDATED to UPDATED_TEXT,
        SENT to SENT_TEXT,
        RESENT to RESENT_TEXT,
        CANCELLED to CANCELLED_TEXT,
        CHANGED to CHANGED_TEXT,
        ERROR to ERROR_TEXT,
    )

    private val STYLES = mapOf(
        SAVED to "success",
        UPDATED to "success",
        SENT to "success",
        RESENT to "success",
        CANCELLED to "success",
        CHANGED to "warning",
        ERROR to "error",
    )

    fun text(outcome: String): String? = TEXTS[outcome]

    fun style(outcome: String): String = STYLES[outcome] ?: ""
}
