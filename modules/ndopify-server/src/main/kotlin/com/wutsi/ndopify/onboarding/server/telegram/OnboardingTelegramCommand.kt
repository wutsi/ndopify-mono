package com.wutsi.ndopify.onboarding.server.telegram

import com.wutsi.ndopify.agent.server.domain.AgentTelegramEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.onboarding.server.conversation.IncomingPhoto
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.service.OnboardingConversationService
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.TelegramCommand
import com.wutsi.ndopify.platform.telegram.TelegramException
import com.wutsi.ndopify.platform.telegram.TelegramReply
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.platform.tenant.jpa.TenantSessionScope
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

/**
 * The Telegram entry point of the property-onboarding conversation: `/ajouter` and `/annuler` (also
 * `/ajouter@<bot>` / `/annuler@<bot>`, case-insensitive), the plain-text answers of a linked chat and inbound
 * photo/document messages.
 *
 * The webhook carries no tenant: `/ajouter` and `/annuler` refuse a group chat with the private-chat link before any
 * lookup, tell an unlinked chat how to link without naming a tenant, and otherwise run
 * [OnboardingConversationService.start] or [OnboardingConversationService.cancel] in the chat link's tenant (set in
 * [TenantContext], session reopened). An empty cancel reply maps to no outgoing message, so nothing is sent (not even
 * a default `OK` message). A plain-text answer is never consumed in a group chat or for an unlinked chat (it returns
 * null, so the update handler answers `OK`); a linked chat runs [OnboardingConversationService.onText] in the link's
 * tenant and leaves a null reply unconsumed.
 *
 * A photo or document message in a private linked chat picks the largest photo size (or the document), refuses a
 * file declared over [DirectUploadService.MAX_BYTES] before any `getFile`/download, downloads it through the bounded
 * [TelegramClient.downloadFile] and hands a channel-neutral [IncomingPhoto] to
 * [OnboardingConversationService.onPhoto]. A group, unlinked or no-draft message is ignored (null, `OK`) and stores
 * nothing; the caption is never read.
 *
 * Every failure is contained and answered with [OnboardingConversationService.unavailable]; logs carry only the
 * action and outcome, never the chat id, message text, file id/path/name, storage path, bytes, owner data or token.
 * [TenantContext] is always removed.
 */
@Component
class OnboardingTelegramCommand(
    private val conversation: OnboardingConversationService,
    private val telegramService: AgentTelegramService,
    private val tenantSession: TenantSessionScope,
    private val client: TelegramClient,
    @Value("\${ndopify.telegram.username}") private val botUsername: String,
) : TelegramCommand {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java)
        private const val ADD_COMMAND = "/ajouter"
        private const val CANCEL_COMMAND = "/annuler"
        private const val PRIVATE_CHAT = "private"
        private const val ACTION_ADD = "AJOUTER"
        private const val ACTION_CANCEL = "ANNULER"
        private const val ACTION_TEXT = "TEXT"
        private const val ACTION_MEDIA = "MEDIA"
        private val WHITESPACE = Regex("\\s+")
    }

    override fun replyTo(message: TelegramMessage): TelegramReply? {
        if (!message.photo.isNullOrEmpty() || message.document != null) {
            return media(message)
        }
        val text = message.text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val head = text.split(WHITESPACE, limit = 2)[0].lowercase()
        if (head.startsWith("/")) {
            return when {
                head == ADD_COMMAND || head.startsWith("$ADD_COMMAND@") -> start(message)
                head == CANCEL_COMMAND || head.startsWith("$CANCEL_COMMAND@") -> cancel(message)
                else -> null
            }
        }
        return plainText(message, text)
    }

    private fun start(message: TelegramMessage): TelegramReply {
        if (message.chat.type != PRIVATE_CHAT) {
            return TelegramOnboardingMapping.toReply(OnboardingCopy.group(botUsername))
        }
        return try {
            val link = telegramService.findByChatId(message.chat.id)
            if (link == null) {
                TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked())
            } else {
                TelegramOnboardingMapping.toReply(inTenant(link) { conversation.start(link.agentId) })
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_ADD, "UNAVAILABLE")
            TelegramOnboardingMapping.toReply(conversation.unavailable())
        }
    }

    private fun cancel(message: TelegramMessage): TelegramReply {
        if (message.chat.type != PRIVATE_CHAT) {
            return TelegramOnboardingMapping.toReply(OnboardingCopy.group(botUsername))
        }
        return try {
            val link = telegramService.findByChatId(message.chat.id)
            if (link == null) {
                TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked())
            } else {
                TelegramOnboardingMapping.toReply(inTenant(link) { conversation.cancel(link.agentId) })
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_CANCEL, "UNAVAILABLE")
            TelegramOnboardingMapping.toReply(conversation.unavailable())
        }
    }

    private fun plainText(message: TelegramMessage, text: String): TelegramReply? {
        if (message.chat.type != PRIVATE_CHAT) {
            return null
        }
        return try {
            val link = telegramService.findByChatId(message.chat.id) ?: return null
            val reply = inTenant(link) { conversation.onText(link.agentId, text) } ?: return null
            TelegramOnboardingMapping.toReply(reply)
        } catch (ex: Exception) {
            logOutcome(ACTION_TEXT, "UNAVAILABLE")
            TelegramOnboardingMapping.toReply(conversation.unavailable())
        }
    }

    private data class MediaFile(val fileId: String, val declaredSize: Long?, val fileName: String?)

    private fun media(message: TelegramMessage): TelegramReply? {
        if (message.chat.type != PRIVATE_CHAT) {
            return null
        }
        return try {
            val link = telegramService.findByChatId(message.chat.id) ?: return null
            val selected = selectMedia(message) ?: return null
            val reply = inTenant(link) {
                conversation.onPhoto(link.agentId, download(selected))
            } ?: return null
            TelegramOnboardingMapping.toReply(reply)
        } catch (ex: Exception) {
            logOutcome(ACTION_MEDIA, "UNAVAILABLE")
            TelegramOnboardingMapping.toReply(conversation.unavailable())
        }
    }

    /** The largest photo size (area, then declared size, then last) or the document; null without a file id. */
    private fun selectMedia(message: TelegramMessage): MediaFile? {
        val photos = message.photo.orEmpty()
        if (photos.isNotEmpty()) {
            val selected = photos.withIndex()
                .maxWithOrNull(
                    compareBy(
                        { it.value.width.toLong() * it.value.height },
                        { it.value.fileSize ?: 0L },
                        { it.index },
                    ),
                )!!.value
            val fileId = selected.fileId ?: return null
            return MediaFile(fileId, selected.fileSize, null)
        }
        val document = message.document ?: return null
        val fileId = document.fileId ?: return null
        return MediaFile(fileId, document.fileSize, document.fileName)
    }

    private fun download(media: MediaFile): IncomingPhoto {
        val declared = media.declaredSize
        if (declared != null && declared > DirectUploadService.MAX_BYTES) {
            return IncomingPhoto(bytes = null, declaredSize = declared, fileName = media.fileName)
        }
        val file = client.getFile(media.fileId)
        if (file.fileSize != null && file.fileSize > DirectUploadService.MAX_BYTES) {
            return IncomingPhoto(bytes = null, declaredSize = file.fileSize, fileName = media.fileName)
        }
        val filePath = file.filePath ?: throw TelegramException("Missing file path")
        val bytes = client.downloadFile(filePath, DirectUploadService.MAX_BYTES.toInt())
        return IncomingPhoto(
            bytes = bytes,
            declaredSize = file.fileSize ?: bytes.size.toLong(),
            fileName = media.fileName,
        )
    }

    private fun <T> inTenant(link: AgentTelegramEntity, call: () -> T): T {
        try {
            TenantContext.set(link.tenantId)
            tenantSession.reopen()
            return call()
        } finally {
            TenantContext.remove()
        }
    }

    // Outcome only: never the chat id, the message text or owner data
    private fun logOutcome(action: String, outcome: String) {
        LOGGER.warn(">>> Onboarding TELEGRAM_COMMAND action=$action outcome=$outcome")
    }
}
