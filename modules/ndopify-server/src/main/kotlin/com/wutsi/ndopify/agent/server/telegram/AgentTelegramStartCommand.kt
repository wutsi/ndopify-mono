package com.wutsi.ndopify.agent.server.telegram

import com.wutsi.ndopify.agent.server.service.AgentTelegramLinkResult
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.agent.server.service.TelegramTokenGenerator
import com.wutsi.ndopify.platform.telegram.TelegramCommand
import com.wutsi.ndopify.platform.telegram.TelegramReply
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import org.springframework.stereotype.Component
import java.time.Clock
import java.util.Date

/**
 * The bot's `/start` command: welcomes the chat, or links it when the deep link carries a connection token.
 *
 * Telegram sends `/start@<bot>` in a group and `/start <token>` for a deep link, so the command's head is the text up
 * to the first space, matched case-insensitively with or without the bot's name; the rest is the payload. Without a
 * payload the chat is welcomed, or told it is already connected. A payload that isn't a well-formed token is refused
 * without a database read and without being counted, so a confused user typing `/start bonjour` locks nothing.
 * `AgentTelegramService.connect` answers a chat already linked before consuming the token, counting the attempt or
 * touching either link: another agent's valid link gets [CHAT_LINKED], anything else [ALREADY_CONNECTED].
 */
@Component
class AgentTelegramStartCommand(
    private val service: AgentTelegramService,
    private val generator: TelegramTokenGenerator,
    private val clock: Clock,
) : TelegramCommand {
    companion object {
        val WELCOME = """
            Bienvenue sur le bot Ndopify.

            Ce bot vous envoie vos notifications Ndopify (mandats, visites, messages).

            Pour le connecter à votre compte :
            1. Dans votre espace agent, ouvrez la page Telegram et demandez votre lien.
            2. Ouvrez le lien reçu par e-mail depuis l'appareil où Telegram est installé.
            3. Appuyez sur Démarrer.

            Vos notifications arrivent ensuite dans cette conversation.
        """.trimIndent()

        const val ALREADY_CONNECTED =
            "Votre compte Telegram est déjà connecté à Ndopify. Vos notifications arrivent dans cette conversation."
        const val CONNECTED =
            "Votre compte Telegram est connecté. Vous recevrez désormais vos notifications Ndopify ici."
        const val INVALID =
            "Ce lien est invalide ou expiré. Demandez un nouveau lien depuis la page Telegram de votre espace agent."
        const val CHAT_LINKED =
            "Cette conversation Telegram est déjà liée à un autre compte agent. Contactez le support Ndopify."
        const val LOCKED_LATER = "Trop de tentatives. Réessayez plus tard."

        private const val START = "/start"
        private val WHITESPACE = Regex("\\s+")

        /** The lock reply, in minutes rounded up (never under 1, singular for 1); [LOCKED_LATER] once past. */
        fun locked(retryAt: Date, now: Date): String {
            val millis = retryAt.time - now.time
            if (millis <= 0) {
                return LOCKED_LATER
            }
            val minutes = (millis + 59_999) / 60_000
            return if (minutes == 1L) {
                "Trop de tentatives. Réessayez dans 1 minute."
            } else {
                "Trop de tentatives. Réessayez dans $minutes minutes."
            }
        }
    }

    override fun replyTo(message: TelegramMessage): TelegramReply? {
        val text = message.text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val parts = text.split(WHITESPACE, limit = 2)
        val head = parts[0].lowercase()
        if (head != START && !head.startsWith("$START@")) {
            return null
        }

        val payload = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        if (payload == null) {
            return TelegramReply.of(if (service.isLinked(message.chat.id)) ALREADY_CONNECTED else WELCOME)
        }
        if (!generator.isToken(payload)) {
            return TelegramReply.of(INVALID)
        }

        return TelegramReply.of(
            when (val result = service.connect(payload, message.chat.id)) {
                AgentTelegramLinkResult.Connected -> CONNECTED
                AgentTelegramLinkResult.InvalidLink -> INVALID
                AgentTelegramLinkResult.AlreadyConnected -> ALREADY_CONNECTED
                AgentTelegramLinkResult.ChatAlreadyLinked -> CHAT_LINKED
                is AgentTelegramLinkResult.Locked -> locked(result.retryAt, Date(clock.millis()))
            },
        )
    }
}
