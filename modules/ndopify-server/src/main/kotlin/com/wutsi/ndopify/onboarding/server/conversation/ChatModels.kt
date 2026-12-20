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

/** One outgoing message: its [text] and the buttons offered under it. */
data class ChatMessage(val text: String, val buttons: List<ChatButton> = emptyList())

/** The ordered messages one conversation turn sends. */
data class ChatReply(val messages: List<ChatMessage>) {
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
