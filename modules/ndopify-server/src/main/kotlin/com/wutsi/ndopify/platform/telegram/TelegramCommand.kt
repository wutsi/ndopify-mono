package com.wutsi.ndopify.platform.telegram

import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity

/**
 * One message a command sends back, with its inline keyboard (empty when it has no buttons) and its formatting
 * entities (empty when plain).
 */
data class TelegramOutgoing(
    val text: String,
    val buttons: List<TelegramButton> = emptyList(),
    val entities: List<TelegramMessageEntity> = emptyList(),
)

/** The messages a command answers with, sent in order. */
data class TelegramReply(val messages: List<TelegramOutgoing>) {
    companion object {
        fun of(text: String, buttons: List<TelegramButton> = emptyList()) = TelegramReply(listOf(TelegramOutgoing(text, buttons)))
    }
}

/**
 * A bot command: the reply to send to a message, or null when the message isn't its command, so that the next
 * command gets it (and `TelegramUpdateHandler` answers `OK` when none does).
 */
interface TelegramCommand {
    fun replyTo(message: TelegramMessage): TelegramReply?
}
