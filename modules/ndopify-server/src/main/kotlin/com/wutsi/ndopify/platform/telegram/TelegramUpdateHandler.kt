package com.wutsi.ndopify.platform.telegram

import com.wutsi.ndopify.platform.telegram.model.TelegramUpdate

/**
 * Answers a Telegram update: a `callback_query` (the tap on an inline button) goes to the first [TelegramCallbackHandler]
 * whose `handles(data)` accepts it and is ignored when none does; a `message` gets the reply of the first
 * [TelegramCommand] that recognizes it, every message of its [TelegramReply] being sent in order, or `OK` when none
 * does; every other update type (`edited_message`, ...) is ignored.
 */
class TelegramUpdateHandler(
    private val client: TelegramClient,
    private val commands: List<TelegramCommand>,
    private val callbackHandlers: List<TelegramCallbackHandler> = emptyList(),
) {
    fun handle(update: TelegramUpdate) {
        update.callbackQuery?.let { callback ->
            callbackHandlers.firstOrNull { it.handles(callback.data) }?.handle(callback)
            return
        }

        val message = update.message ?: return
        val reply = commands.firstNotNullOfOrNull { it.replyTo(message) }
        if (reply == null) {
            client.sendMessage(message.chat.id, "OK")
            return
        }
        reply.messages.forEach { outgoing -> client.sendMessage(message.chat.id, outgoing.text, outgoing.buttons) }
    }
}
