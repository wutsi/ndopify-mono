package com.wutsi.ndopify.platform.telegram.model

import com.fasterxml.jackson.annotation.JsonProperty

/**
 * The `ok` / `description` pair every Bot API answer carries: a call answered `ok: false` is a failure the client
 * turns into a [com.wutsi.ndopify.platform.telegram.TelegramException].
 */
interface TelegramResponse {
    val ok: Boolean
    val description: String?
}

data class TelegramUpdate(
    @get:JsonProperty("update_id") val updateId: Long = 0,
    @get:JsonProperty("message") val message: TelegramMessage? = null,
    @get:JsonProperty("callback_query") val callbackQuery: TelegramCallbackQuery? = null,
)

/** The tap on an inline keyboard's button: [data] is the `callback_data` the button carried. */
data class TelegramCallbackQuery(
    @get:JsonProperty("id") val id: String = "",
    @get:JsonProperty("data") val data: String? = null,
    @get:JsonProperty("message") val message: TelegramMessage? = null,
)

/** A bot menu entry: [command] is the slash command without its slash, [description] its menu label. */
data class TelegramBotCommand(
    val command: String,
    val description: String,
)

/** An inline keyboard button: either a callback ([callbackData]) or a link ([url]), never both. */
data class TelegramButton(
    @get:JsonProperty("text") val text: String,
    @get:JsonProperty("callback_data") val callbackData: String? = null,
    @get:JsonProperty("url") val url: String? = null,
)

/** One Telegram message entity: a formatting range on [TelegramMessage.text] (offsets in UTF-16 code units). */
data class TelegramMessageEntity(
    @get:JsonProperty("type") val type: String = "",
    @get:JsonProperty("offset") val offset: Int = 0,
    @get:JsonProperty("length") val length: Int = 0,
)

data class TelegramMessage(
    @get:JsonProperty("message_id") val messageId: Long = 0,
    @get:JsonProperty("chat") val chat: TelegramChat = TelegramChat(),
    @get:JsonProperty("text") val text: String? = null,
    @get:JsonProperty("photo") val photo: List<TelegramPhotoSize>? = null,
    @get:JsonProperty("document") val document: TelegramDocument? = null,
    @get:JsonProperty("caption") val caption: String? = null,
    @get:JsonProperty("location") val location: TelegramLocation? = null,
    @get:JsonProperty("entities") val entities: List<TelegramMessageEntity>? = null,
)

/** A Telegram location pin: the coordinates the Bot API sends in `message.location`. */
data class TelegramLocation(
    @get:JsonProperty("latitude") val latitude: Double = 0.0,
    @get:JsonProperty("longitude") val longitude: Double = 0.0,
)

/** One size of a Telegram photo message: the largest pixels wins and the largest file breaks ties. */
data class TelegramPhotoSize(
    @get:JsonProperty("file_id") val fileId: String? = null,
    @get:JsonProperty("file_size") val fileSize: Long? = null,
    @get:JsonProperty("width") val width: Int = 0,
    @get:JsonProperty("height") val height: Int = 0,
)

/** A Telegram document message (any file, including a non-image or an image sent as a file). */
data class TelegramDocument(
    @get:JsonProperty("file_id") val fileId: String? = null,
    @get:JsonProperty("file_size") val fileSize: Long? = null,
    @get:JsonProperty("file_name") val fileName: String? = null,
    @get:JsonProperty("mime_type") val mimeType: String? = null,
)

/** The Bot API `getFile` result: the Telegram file id, its size and the temporary path to download it by. */
data class TelegramFile(
    @get:JsonProperty("file_id") val fileId: String? = null,
    @get:JsonProperty("file_size") val fileSize: Long? = null,
    @get:JsonProperty("file_path") val filePath: String? = null,
)

data class TelegramFileResponse(
    override val ok: Boolean = false,
    @get:JsonProperty("result") val result: TelegramFile? = null,
    override val description: String? = null,
) : TelegramResponse

/** [type] is Telegram's chat kind: `private`, `group`, `supergroup` or `channel`; older payloads default to private. */
data class TelegramChat(
    @get:JsonProperty("id") val id: Long = 0,
    @get:JsonProperty("type") val type: String = "private",
)

data class TelegramUser(
    @get:JsonProperty("id") val id: Long = 0,
    @get:JsonProperty("is_bot") val isBot: Boolean = false,
    @get:JsonProperty("first_name") val firstName: String = "",
    @get:JsonProperty("username") val username: String? = null,
)

data class TelegramUserResponse(
    override val ok: Boolean = false,
    @get:JsonProperty("result") val result: TelegramUser? = null,
    override val description: String? = null,
) : TelegramResponse

data class TelegramUpdatesResponse(
    override val ok: Boolean = false,
    @get:JsonProperty("result") val result: List<TelegramUpdate>? = null,
    override val description: String? = null,
) : TelegramResponse

data class TelegramMessageResponse(
    override val ok: Boolean = false,
    @get:JsonProperty("result") val result: TelegramMessage? = null,
    override val description: String? = null,
) : TelegramResponse

data class TelegramBooleanResponse(
    override val ok: Boolean = false,
    @get:JsonProperty("result") val result: Boolean? = null,
    override val description: String? = null,
) : TelegramResponse
