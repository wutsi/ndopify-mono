package com.wutsi.ndopify.npc.ui.telegram

/** Rules and wording of the Telegram connection page, kept free of HTTP. */
object TelegramRules {
    /** Flash attribute of the "link sent" confirmation, shown once by the alert. */
    const val SENT = "telegramLinkSent"

    /**
     * Session attribute of the link's expiry (epoch millis): the state that outlives the flash, since the token is
     * valid that long. A refresh keeps step 1 demoted until it passes.
     */
    const val SENT_UNTIL = "npc.telegram-link-sent-until"

    /** Flash attribute of a failed request or disconnect, worded by the controller. */
    const val ERROR = "telegramError"

    /** Model attribute of the open disconnect confirmation (`GET /telegram?disconnect=1` on a connected agent). */
    const val DISCONNECT = "telegramDisconnect"

    /** Flash attribute of a completed disconnect, worded by the controller. */
    const val OUTCOME = "telegramOutcome"

    const val DISCONNECTED = "disconnected"

    const val ALREADY_CONNECTED = "Votre compte Telegram est déjà connecté."
    const val SEND_FAILED = "L'envoi du lien a échoué. Réessayez dans quelques instants."
    const val DISCONNECT_FAILED = "La déconnexion a échoué. Réessayez dans quelques instants."
}
