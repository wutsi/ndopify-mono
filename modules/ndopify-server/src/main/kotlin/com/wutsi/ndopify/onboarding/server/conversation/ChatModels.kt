package com.wutsi.ndopify.onboarding.server.conversation

/**
 * The channel-neutral reply values of the onboarding conversation: a [ChatMessage] carries text and optional
 * [ChatButton]s, and a [ChatReply] is the ordered list of messages to send for one agent action. None of these types
 * knows the transport; the Telegram (or any later) adapter maps them to its own payloads.
 */
data class ChatButton(val label: String, val action: String? = null, val url: String? = null) {
    init {
        require((action == null) != (url == null)) { "a button has exactly one of action or url" }
    }
}

/** A non-empty half-open range [start, end) of a [ChatMessage]'s text a channel renders emphasized (bold). */
data class ChatSpan(val start: Int, val end: Int) {
    init {
        require(start in 0 until end) { "a span must be a non-empty range" }
    }
}

/**
 * One outgoing message: its [text], the [buttons] offered under it and the [emphasis] spans within [text] a channel
 * renders emphasized (bold). Emphasis is channel-neutral: a channel without emphasis renders [text] alone.
 */
data class ChatMessage(
    val text: String,
    val buttons: List<ChatButton> = emptyList(),
    val emphasis: List<ChatSpan> = emptyList(),
)

/**
 * The ordered messages one conversation turn sends, and the [answerLine] (`Réponse : …`) a channel appends to the
 * tapped prompt when the turn accepted a button that answered a question, or null otherwise.
 *
 * When [inPlace] is true the channel replaces the message the agent tapped with this reply's single message (text,
 * buttons and emphasis) and sends nothing else, appending no answer line; a channel that cannot edit sends it as a new
 * message. An in-place reply therefore carries exactly one message and no [answerLine].
 */
data class ChatReply(
    val messages: List<ChatMessage>,
    val answerLine: String? = null,
    val inPlace: Boolean = false,
) {
    init {
        require(!inPlace || (messages.size == 1 && answerLine == null)) {
            "an in-place reply carries exactly one message and no answer line"
        }
    }

    companion object {
        fun one(message: ChatMessage) = ChatReply(listOf(message))

        fun of(vararg messages: ChatMessage) = ChatReply(messages.toList())
    }
}

/** What a chat channel can do: position capture is offered only where location pins are supported. */
data class ChatCapabilities(val supportsLocationPin: Boolean)

/** One entry of a channel's bot menu: the slash command without its slash and its menu label. */
data class ChatMenuCommand(val command: String, val description: String)

/**
 * A channel-neutral inbound photo: the downloaded [bytes] (null when the adapter refused a file declared over the
 * size cap before downloading it), the [declaredSize] in bytes and an optional [fileName]. Never logged.
 */
data class IncomingPhoto(
    val bytes: ByteArray? = null,
    val declaredSize: Long = 0,
    val fileName: String? = null,
)

/**
 * One turn at a photo step — the onboarding draft's optional photo step or the photo-upload flow of a chosen draft
 * listing: the [reply] to send, and the [acknowledgement] when the reply is the batch acknowledgement (the
 * onboarding photo step's count line or cap notice with *Continuer*, or the photo upload's acknowledgement with
 * *Annuler* or the cap notice with *Ouvrir Partner Central* and *Annuler*) that the channel updates in place for the
 * batch. An acknowledgement reply carries exactly one message; [PhotoAcknowledgement.previousMessageId] is the id
 * of the message already acknowledging this batch, or null for the first acknowledgement of a batch.
 */
data class PhotoReply(val reply: ChatReply, val acknowledgement: PhotoAcknowledgement? = null)

/**
 * How the channel delivers a photo batch acknowledgement: [previousMessageId] is the channel's opaque id of the
 * message already acknowledging the batch, to update in place (null starts a new acknowledgement whose id the
 * adapter records on the onboarding draft through
 * [com.wutsi.ndopify.onboarding.server.service.OnboardingConversationService.recordPhotoAcknowledgement] or on the
 * pending photo selection through
 * [com.wutsi.ndopify.onboarding.server.service.PhotoUploadService.recordPhotoAcknowledgement]). Never logged.
 */
data class PhotoAcknowledgement(val previousMessageId: Long? = null)
