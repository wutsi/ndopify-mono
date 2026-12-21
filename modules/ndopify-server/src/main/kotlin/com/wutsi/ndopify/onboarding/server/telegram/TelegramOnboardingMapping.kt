package com.wutsi.ndopify.onboarding.server.telegram

import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.platform.telegram.TelegramOutgoing
import com.wutsi.ndopify.platform.telegram.TelegramReply
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity

/**
 * Maps the channel-neutral onboarding conversation values to Telegram payloads: a semantic button action becomes
 * callback data prefixed with `onb:` (Telegram caps callback data at 64 UTF-8 bytes, so a forged or too-long action
 * is rejected before anything is sent), a URL button keeps its URL, and a [ChatMessage.emphasis] span becomes a bold
 * message entity. [editedMessage] keeps the tapped message's entities while appending its answer line after the text;
 * [toOutgoing] maps the single message of an in-place reply, whose text, buttons and entities replace the tapped
 * message. An empty [ChatReply] maps to an empty [TelegramReply] so no message is sent. [parseAction] is the reverse
 * round trip and returns null for any data that isn't a non-empty `onb:` action.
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

    fun toReply(reply: ChatReply): TelegramReply = TelegramReply(reply.messages.map(::toOutgoing))

    /**
     * The edited text and entities of a tapped message: [answerLine] is appended on a new line after the message text
     * when non-null (a message without text edits to the answer line alone), and the message's existing entities are
     * kept so a bold question stays bold; the appended line lies outside every entity range.
     */
    fun editedMessage(message: TelegramMessage, answerLine: String?): TelegramEditedMessage {
        val base = message.text.orEmpty()
        val text = when {
            answerLine == null -> base
            base.isEmpty() -> answerLine
            else -> "$base\n$answerLine"
        }
        return TelegramEditedMessage(text, message.entities.orEmpty())
    }

    /**
     * The Telegram payload of one semantic [ChatMessage]: its text, its buttons with their encoded callback data or
     * URL, and its emphasis spans as bold message entities. Used to replace a tapped message in place with the single
     * message of an in-place reply.
     */
    fun toOutgoing(message: ChatMessage): TelegramOutgoing = TelegramOutgoing(
        text = message.text,
        buttons = message.buttons.map(::toButton),
        entities = message.emphasis.map {
            TelegramMessageEntity(type = "bold", offset = it.start, length = it.end - it.start)
        },
    )

    private fun toButton(button: ChatButton): TelegramButton =
        button.action?.let { action -> TelegramButton(button.label, callbackData = encodeAction(action)) }
            ?: TelegramButton(button.label, url = button.url)
}

/** A tapped message after its keyboard was removed: its plain text (with the answer line appended) and bold entities. */
data class TelegramEditedMessage(val text: String, val entities: List<TelegramMessageEntity> = emptyList())
