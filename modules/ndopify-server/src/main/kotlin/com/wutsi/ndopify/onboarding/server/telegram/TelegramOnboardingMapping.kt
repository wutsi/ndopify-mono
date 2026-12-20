package com.wutsi.ndopify.onboarding.server.telegram

import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.platform.telegram.TelegramOutgoing
import com.wutsi.ndopify.platform.telegram.TelegramReply
import com.wutsi.ndopify.platform.telegram.model.TelegramButton

/**
 * Maps the channel-neutral onboarding conversation values to Telegram payloads: a semantic button action becomes
 * callback data prefixed with `onb:` (Telegram caps callback data at 64 UTF-8 bytes, so a forged or too-long action
 * is rejected before anything is sent), a URL button keeps its URL. An empty [ChatReply] maps to an empty
 * [TelegramReply] so no message is sent. [parseAction] is the reverse round trip and returns null for any data that
 * isn't a non-empty `onb:` action.
 */
object TelegramOnboardingMapping {
    const val PREFIX = "onb:"
    const val MAX_CALLBACK_BYTES = 64

    fun encodeAction(action: String): String {
        val data = "$PREFIX$action"
        require(data.toByteArray(Charsets.UTF_8).size <= MAX_CALLBACK_BYTES) {
            "Telegram callback data exceeds $MAX_CALLBACK_BYTES UTF-8 bytes"
        }
        return data
    }

    fun parseAction(data: String?): String? {
        if (data == null || !data.startsWith(PREFIX)) {
            return null
        }
        return data.removePrefix(PREFIX).takeIf { it.isNotEmpty() }
    }

    fun toReply(reply: ChatReply): TelegramReply =
        if (reply.messages.isEmpty()) TelegramReply(emptyList()) else TelegramReply(reply.messages.map(::toOutgoing))

    private fun toOutgoing(message: ChatMessage): TelegramOutgoing = TelegramOutgoing(
        text = message.text,
        buttons = message.buttons.map(::toButton),
    )

    private fun toButton(button: ChatButton): TelegramButton =
        button.action?.let { action -> TelegramButton(button.label, callbackData = encodeAction(action)) }
            ?: TelegramButton(button.label, url = button.url)
}
