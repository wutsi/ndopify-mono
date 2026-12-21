package com.wutsi.ndopify.platform.telegram

import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity
import com.wutsi.ndopify.platform.telegram.model.TelegramUpdate
import org.slf4j.LoggerFactory

/**
 * Answers a Telegram update: a `callback_query` (the tap on an inline button) goes to the first [TelegramCallbackHandler]
 * whose `handles(data)` accepts it and is ignored when none does; a `message` gets the reply of the first
 * [TelegramCommand] that recognizes it, every message of its [TelegramReply] being sent in order with its buttons
 * and formatting entities, or `OK` when none does; every other update type (`edited_message`, ...) is ignored.
 *
 * A failing send is logged and contained so the update is acknowledged (not redelivered to a stateful handler that has
 * already advanced); the remaining messages of the reply are still attempted. Neither the chat id nor the message text
 * is logged.
 */
class TelegramUpdateHandler(
    private val client: TelegramClient,
    private val commands: List<TelegramCommand>,
    private val callbackHandlers: List<TelegramCallbackHandler> = emptyList(),
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(TelegramUpdateHandler::class.java)
    }

    fun handle(update: TelegramUpdate) {
        update.callbackQuery?.let { callback ->
            callbackHandlers.firstOrNull { it.handles(callback.data) }?.handle(callback)
            return
        }

        val message = update.message ?: return
        val reply = commands.firstNotNullOfOrNull { it.replyTo(message) }
        if (reply == null) {
            send(message.chat.id, "OK")
            return
        }
        reply.messages.forEach { outgoing -> send(message.chat.id, outgoing.text, outgoing.buttons, outgoing.entities) }
    }

    private fun send(
        chatId: Long,
        text: String,
        buttons: List<TelegramButton> = emptyList(),
        entities: List<TelegramMessageEntity> = emptyList(),
    ) {
        try {
            client.sendMessage(chatId, text, buttons, entities)
        } catch (ex: Exception) {
            LOGGER.warn("Unable to send Telegram message: {}", ex.javaClass.simpleName)
        }
    }
}
