package com.wutsi.ndopify.npc.ui.mandate

/**
 * The wording of a mandate action's outcome flash ([MandateController.OUTCOME]), shared by the mandate page and the
 * contract page ([MandateContractController]) so a send reads the same on both. [text] is the sentence, null for an
 * outcome it doesn't know; [style] its alert tone.
 */
object MandateOutcomes {
    /**
     * The sentence of [outcome], naming the party through [words]. [to] is where the contract went ("à <e-mail>", else
     * [MandateRules.PartyWords.to]); [sale] picks the closing congratulations.
     */
    fun text(outcome: String, words: MandateRules.PartyWords, to: String, sale: Boolean): String? =
        when (outcome) {
            MandateController.ACCEPTED ->
                "Mandat accepté. ${words.theUpper} est prévenu et reçoit vos coordonnées : " +
                    "contactez-le dès maintenant pour démarrer l'accompagnement."
            MandateController.SENT -> "Mandat envoyé $to pour signature."
            MandateController.RESENT -> "Mandat renvoyé $to pour signature."
            MandateController.CLOSED -> if (sale) {
                "Mandat fermé : félicitations pour cette vente !"
            } else {
                "Mandat fermé : félicitations pour ce bail !"
            }
            MandateController.CANCELLED -> "Mandat annulé. Il ne figure plus dans vos mandats en cours."
            MandateController.SAVED -> "Mandat modifié."
            MandateController.SAVED_UNSENT ->
                "Mandat modifié. L'ancienne version ne peut plus être signée : envoyez-le à nouveau pour que " +
                    "${words.the} signe la nouvelle."

            MandateController.CHANGED -> "Ce mandat a changé entre-temps : vérifiez son état avant de recommencer."
            MandateController.EMAIL_CONFLICT ->
                "L'adresse e-mail ${words.of} est déjà utilisée par un autre compte : " +
                    "corrigez-la avant de demander sa signature."
            MandateController.FAILED -> "Action impossible pour le moment. Réessayez dans quelques instants."
            else -> null
        }

    /** `warning` for [MandateController.CHANGED], `error` for a failure or an e-mail conflict, else `success`. */
    fun style(outcome: String): String =
        when (outcome) {
            MandateController.CHANGED -> "warning"
            MandateController.FAILED, MandateController.EMAIL_CONFLICT -> "error"
            else -> "success"
        }
}
