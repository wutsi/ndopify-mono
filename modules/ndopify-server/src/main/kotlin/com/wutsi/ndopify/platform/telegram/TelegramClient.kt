package com.wutsi.ndopify.platform.telegram

import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.platform.telegram.model.TelegramBooleanResponse
import com.wutsi.ndopify.platform.telegram.model.TelegramBotCommand
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramFile
import com.wutsi.ndopify.platform.telegram.model.TelegramFileResponse
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageResponse
import com.wutsi.ndopify.platform.telegram.model.TelegramResponse
import com.wutsi.ndopify.platform.telegram.model.TelegramUpdate
import com.wutsi.ndopify.platform.telegram.model.TelegramUpdatesResponse
import com.wutsi.ndopify.platform.telegram.model.TelegramUser
import com.wutsi.ndopify.platform.telegram.model.TelegramUserResponse
import com.wutsi.ndopify.platform.util.http.Http
import com.wutsi.ndopify.platform.util.http.HttpFile

/**
 * The Bot API calls ndopify-server makes, over [Http].
 *
 * The bot token is part of every URL: it is never logged, and no exception carries the URL (only Telegram's
 * `description`).
 */
open class TelegramClient(
    private val token: String,
    private val http: Http,
) {
    companion object {
        private const val BASE_URL = "https://api.telegram.org"
    }

    /**
     * Sends [text] with [buttons] as its inline keyboard and [entities] as its formatting ranges (omitted from the
     * payload when empty), and returns the sent message's id, opaque to the caller and never logged, or null when
     * Telegram's answer carries no result. A failed or empty answer is a [TelegramException] whose message carries no
     * URL or token.
     */
    open fun sendMessage(
        chatId: Long,
        text: String,
        buttons: List<TelegramButton> = emptyList(),
        entities: List<TelegramMessageEntity> = emptyList(),
    ): Long? {
        val payload = buildMap<String, Any> {
            put("chat_id", chatId)
            put("text", text)
            if (buttons.isNotEmpty()) {
                put("reply_markup", mapOf("inline_keyboard" to buttons.toKeyboard()))
            }
            if (entities.isNotEmpty()) {
                put(
                    "entities",
                    entities.map { mapOf("type" to it.type, "offset" to it.offset, "length" to it.length) },
                )
            }
        }
        return http.post(
            url("sendMessage"),
            payload,
            TelegramMessageResponse::class.java,
            emptyMap(),
        ).check().result?.messageId
    }

    /**
     * The same [sendMessage], with the keyboard's rows given explicitly: one row per button list. [sendMessage] gives
     * each button its own row; this method keeps a caller's grouping, ex: a digest labels its buttons per listing.
     */
    open fun sendMessageRows(chatId: Long, text: String, rows: List<List<TelegramButton>>) {
        val keyboard = TelegramButtons.rows(rows)
            .map { row -> row.map { button -> button.toPayload() } }
        val payload = buildMap<String, Any> {
            put("chat_id", chatId)
            put("text", text)
            if (keyboard.isNotEmpty()) {
                put("reply_markup", mapOf("inline_keyboard" to keyboard))
            }
        }
        http.post(
            url("sendMessage"),
            payload,
            TelegramMessageResponse::class.java,
            emptyMap(),
        ).check()
    }

    /** Answers the tap of a button: Telegram shows [text] as a toast, once per tap. */
    open fun answerCallbackQuery(callbackQueryId: String, text: String) {
        http.post(
            url("answerCallbackQuery"),
            mapOf("callback_query_id" to callbackQueryId, "text" to text),
            TelegramBooleanResponse::class.java,
            emptyMap(),
        ).check()
    }

    /**
     * Replaces a message's text, its keyboard and its formatting [entities]: the empty button default removes the
     * buttons, and empty entities are omitted from the payload.
     */
    open fun editMessageText(
        chatId: Long,
        messageId: Long,
        text: String,
        buttons: List<TelegramButton> = emptyList(),
        entities: List<TelegramMessageEntity> = emptyList(),
    ) {
        val payload = buildMap<String, Any> {
            put("chat_id", chatId)
            put("message_id", messageId)
            put("text", text)
            put("reply_markup", mapOf("inline_keyboard" to buttons.toKeyboard()))
            if (entities.isNotEmpty()) {
                put(
                    "entities",
                    entities.map { mapOf("type" to it.type, "offset" to it.offset, "length" to it.length) },
                )
            }
        }
        http.post(
            url("editMessageText"),
            payload,
            TelegramMessageResponse::class.java,
            emptyMap(),
        ).check()
    }

    /**
     * Sends [photo] as a photo message whose caption is [caption] and whose keyboard is [buttons]. The image is
     * uploaded by us (a `multipart/form-data` file); the other [sendPhoto] gives Telegram a URL to fetch instead.
     * Telegram caps the caption at 1024 characters.
     */
    open fun sendPhoto(
        chatId: Long,
        photo: ByteArray,
        filename: String,
        contentType: String,
        caption: String,
        buttons: List<TelegramButton> = emptyList(),
    ) {
        val fields = buildMap<String, Any> {
            put("chat_id", chatId)
            put("caption", caption)
            if (buttons.isNotEmpty()) {
                put("reply_markup", mapOf("inline_keyboard" to buttons.toKeyboard()))
            }
        }
        http.postMultipart(
            url("sendPhoto"),
            fields,
            HttpFile("photo", filename, contentType, photo),
            TelegramMessageResponse::class.java,
            emptyMap(),
        ).check()
    }

    /**
     * Sends the image at [photoUrl] as a photo message whose caption is [caption] and whose keyboard is [buttons].
     * Telegram fetches the URL itself: unlike the other [sendPhoto], nothing is uploaded. Used for the resized
     * listing photo (ImageKit serves it); Telegram caps the caption at 1024 characters.
     */
    open fun sendPhoto(
        chatId: Long,
        photoUrl: String,
        caption: String,
        buttons: List<TelegramButton> = emptyList(),
    ) {
        val fields = buildMap<String, Any> {
            put("chat_id", chatId)
            put("photo", photoUrl)
            put("caption", caption)
            if (buttons.isNotEmpty()) {
                put("reply_markup", mapOf("inline_keyboard" to buttons.toKeyboard()))
            }
        }
        http.post(url("sendPhoto"), fields, TelegramMessageResponse::class.java, emptyMap()).check()
    }

    open fun getMe(): TelegramUser {
        val response = http.get(
            url("getMe"),
            TelegramUserResponse::class.java,
            emptyMap(),
        ).check()
        return response.result ?: throw TelegramException("Empty response from Telegram")
    }

    open fun getUpdates(offset: Long?, timeoutSeconds: Int): List<TelegramUpdate> {
        val response = http.get(
            url("getUpdates?offset=${offset ?: ""}&timeout=$timeoutSeconds"),
            TelegramUpdatesResponse::class.java,
            emptyMap(),
        ).check()
        return response.result ?: emptyList()
    }

    open fun setWebhook(url: String, secret: String) {
        http.post(
            url("setWebhook"),
            mapOf("url" to url, "secret_token" to secret),
            TelegramBooleanResponse::class.java,
            emptyMap(),
        ).check()
    }

    open fun deleteWebhook() {
        http.post(
            url("deleteWebhook"),
            emptyMap<String, Any>(),
            TelegramBooleanResponse::class.java,
            emptyMap(),
        ).check()
    }

    /**
     * Resolves [fileId] to its Telegram [TelegramFile] (size and temporary path) through `getFile`. Any failure is a
     * [TelegramException] whose message carries no URL or token.
     */
    open fun getFile(fileId: String): TelegramFile {
        return try {
            val response = http.post(
                url("getFile"),
                mapOf("file_id" to fileId),
                TelegramFileResponse::class.java,
                emptyMap(),
            ).check()
            response.result ?: throw TelegramException("Empty response from Telegram")
        } catch (ex: TelegramException) {
            throw ex
        } catch (ex: Exception) {
            throw TelegramException("Unable to get file from Telegram")
        }
    }

    /**
     * Downloads a Telegram file at [filePath], reading at most [maxBytes] bytes (the Telegram file API serves it at
     * `/file/bot<token>/<file_path>`; the URL is never logged and never put in an exception). A failure or an
     * oversize file is a [TelegramException] with no URL, token or path in its message.
     */
    open fun downloadFile(filePath: String, maxBytes: Int = DirectUploadService.MAX_BYTES.toInt()): ByteArray {
        return try {
            http.getBytes(
                "$BASE_URL/file/bot$token/${filePath.removePrefix("/")}",
                emptyMap(),
                maxBytes,
            )
        } catch (ex: Exception) {
            throw TelegramException("Unable to download file from Telegram")
        }
    }

    /** Publishes the bot's command menu, replacing the previous one. */
    open fun setMyCommands(commands: List<TelegramBotCommand>) {
        val payload = mapOf(
            "commands" to commands.map { mapOf("command" to it.command, "description" to it.description) },
        )
        http.post(
            url("setMyCommands"),
            payload,
            TelegramBooleanResponse::class.java,
            emptyMap(),
        ).check()
    }

    private fun url(path: String) = "$BASE_URL/bot$token/$path"

    /** One button per keyboard row: Telegram truncates a caption that shares its row with another button. */
    private fun List<TelegramButton>.toKeyboard(): List<List<Map<String, String>>> =
        TelegramButtons.keyboard(this).map { button -> listOf(button.toPayload()) }

    private fun TelegramButton.toPayload(): Map<String, String> = buildMap {
        put("text", text)
        callbackData?.let { put("callback_data", it) }
        url?.let { put("url", it) }
    }

    private fun <T : TelegramResponse> T?.check(): T {
        if (this == null) {
            throw TelegramException("Empty response from Telegram")
        }
        if (!ok) {
            throw TelegramException(description ?: "Telegram API error")
        }
        return this
    }
}
