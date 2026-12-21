package com.wutsi.ndopify.onboarding.server.telegram

import com.wutsi.ndopify.agent.server.domain.AgentTelegramEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.IncomingPhoto
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.PhotoAcknowledgement
import com.wutsi.ndopify.onboarding.server.service.OnboardingConversationService
import com.wutsi.ndopify.onboarding.server.service.PositionCaptureService
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.platform.telegram.TelegramClient
import com.wutsi.ndopify.platform.telegram.TelegramCommand
import com.wutsi.ndopify.platform.telegram.TelegramException
import com.wutsi.ndopify.platform.telegram.TelegramOutgoing
import com.wutsi.ndopify.platform.telegram.TelegramReply
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.platform.tenant.jpa.TenantSessionScope
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

/**
 * The Telegram entry point of the property-onboarding conversation and the later position capture: `/ajouter`,
 * `/position` and `/annuler` (also `<command>@<bot>`, case-insensitive), the plain-text answers of a linked chat,
 * location pins and inbound photo/document messages.
 *
 * The webhook carries no tenant: `/ajouter`, `/position` and `/annuler` refuse a group chat with the private-chat link
 * before any lookup, tell an unlinked chat how to link without naming a tenant, and otherwise run in the chat link's
 * tenant (set in [TenantContext], session reopened). `/ajouter` calls [OnboardingConversationService.start],
 * `/position` calls [PositionCaptureService.start] with [TELEGRAM_CAPABILITIES], and `/annuler` clears both the
 * pending position selection ([PositionCaptureService.cancelCommand]) and the onboarding draft
 * ([OnboardingConversationService.cancel]), concatenating their non-empty messages with the position selection reply
 * first; an empty combined reply maps to no outgoing message (not even a default `OK`). A plain-text answer is never
 * consumed in a group chat or for an unlinked chat (it returns null, so the update handler answers `OK`); a linked
 * chat runs [OnboardingConversationService.onText] in the link's tenant and leaves a null reply unconsumed.
 *
 * A location message in a private linked chat hands its coordinates to [PositionCaptureService.onPin] with
 * [TELEGRAM_CAPABILITIES]; a group or unlinked location is ignored (null, `OK`) and stores nothing. A photo or
 * document message in a private linked chat picks the largest photo size (or the document), refuses a file declared
 * over [DirectUploadService.MAX_BYTES] before any `getFile`/download, downloads it through the bounded
 * [TelegramClient.downloadFile] and hands a channel-neutral [IncomingPhoto] to [OnboardingConversationService.onPhoto].
 * A group, unlinked or no-draft message is ignored (null, `OK`) and stores nothing; the caption is never read.
 *
 * An accepted photo's batch acknowledgement (the count line or the cap notice with *Continuer*) is delivered straight
 * through [TelegramClient] rather than returned as the reply: a stored [PhotoAcknowledgement.previousMessageId] is
 * updated in place with [TelegramClient.editMessageText], falling back to a new message when the update fails, and the
 * id of a sent message is recorded through [OnboardingConversationService.recordPhotoAcknowledgement] inside the same
 * tenant context. A refusal, prompt, replay or extra photo at the cap (no acknowledgement) maps to the returned reply.
 * An acknowledgement delivery failure is contained, logged as `ACK_FAILED` and never turned into the `unavailable`
 * reply because the photo is already kept.
 *
 * Download, validation and [OnboardingConversationService.onPhoto] failures are contained and answered with
 * [OnboardingConversationService.unavailable]. Logs carry only the action and outcome, never the chat id, message id,
 * message text, coordinates, file id/path/name, storage path, bytes, owner data or token. [TenantContext] is always
 * removed.
 */
@Component
class OnboardingTelegramCommand(
    private val conversation: OnboardingConversationService,
    private val positionService: PositionCaptureService,
    private val telegramService: AgentTelegramService,
    private val tenantSession: TenantSessionScope,
    private val client: TelegramClient,
    @Value("\${ndopify.telegram.username}") private val botUsername: String,
) : TelegramCommand {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java)
        private const val ADD_COMMAND = "/ajouter"
        private const val POSITION_COMMAND = "/position"
        private const val CANCEL_COMMAND = "/annuler"
        private const val PRIVATE_CHAT = "private"
        private const val ACTION_ADD = "AJOUTER"
        private const val ACTION_POSITION = "POSITION"
        private const val ACTION_CANCEL = "ANNULER"
        private const val ACTION_TEXT = "TEXT"
        private const val ACTION_LOCATION = "LOCATION"
        private const val ACTION_MEDIA = "MEDIA"
        private val WHITESPACE = Regex("\\s+")
    }

    override fun replyTo(message: TelegramMessage): TelegramReply? {
        if (message.location != null) {
            return location(message)
        }
        if (message.photo.isNullOrEmpty() && message.document == null) {
            val text = message.text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val head = text.split(WHITESPACE, limit = 2)[0].lowercase()
            if (head.startsWith("/")) {
                return when {
                    head == ADD_COMMAND || head.startsWith("$ADD_COMMAND@") -> start(message)
                    head == POSITION_COMMAND || head.startsWith("$POSITION_COMMAND@") -> position(message)
                    head == CANCEL_COMMAND || head.startsWith("$CANCEL_COMMAND@") -> cancel(message)
                    else -> null
                }
            }
            return plainText(message, text)
        }
        return media(message)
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

    private fun position(message: TelegramMessage): TelegramReply {
        if (message.chat.type != PRIVATE_CHAT) {
            return TelegramOnboardingMapping.toReply(OnboardingCopy.group(botUsername))
        }
        return try {
            val link = telegramService.findByChatId(message.chat.id)
            if (link == null) {
                TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked())
            } else {
                TelegramOnboardingMapping.toReply(
                    inTenant(link) { positionService.start(link.agentId, TELEGRAM_CAPABILITIES) },
                )
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_POSITION, "UNAVAILABLE")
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
                TelegramOnboardingMapping.toReply(
                    inTenant(link) {
                        val positionReply = positionService.cancelCommand(link.agentId)
                        val draftReply = conversation.cancel(link.agentId)
                        ChatReply(positionReply?.messages.orEmpty() + draftReply.messages)
                    },
                )
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_CANCEL, "UNAVAILABLE")
            TelegramOnboardingMapping.toReply(conversation.unavailable())
        }
    }

    private fun location(message: TelegramMessage): TelegramReply? {
        if (message.chat.type != PRIVATE_CHAT) {
            return null
        }
        return try {
            val link = telegramService.findByChatId(message.chat.id) ?: return null
            val coordinates = message.location ?: return null
            val reply = inTenant(link) {
                positionService.onPin(
                    link.agentId,
                    coordinates.latitude,
                    coordinates.longitude,
                    TELEGRAM_CAPABILITIES,
                )
            } ?: return null
            TelegramOnboardingMapping.toReply(reply)
        } catch (ex: Exception) {
            logOutcome(ACTION_LOCATION, "UNAVAILABLE")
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
            inTenant(link) {
                val turn = conversation.onPhoto(link.agentId, download(selected)) ?: return@inTenant null
                val acknowledgement = turn.acknowledgement
                    ?: return@inTenant TelegramOnboardingMapping.toReply(turn.reply)
                val outgoing = TelegramOnboardingMapping.toReply(turn.reply).messages.single()
                deliverAcknowledgement(link, message.chat.id, acknowledgement, outgoing)
                TelegramReply(emptyList())
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_MEDIA, "UNAVAILABLE")
            TelegramOnboardingMapping.toReply(conversation.unavailable())
        }
    }

    /**
     * Updates the batch acknowledgement in place when [acknowledgement] holds a previous id, falling back to a new
     * message when that update fails, and records the sent message's id. Any send or record failure is contained and
     * logged as `ACK_FAILED` without the chat id, message id, text or file data.
     */
    private fun deliverAcknowledgement(
        link: AgentTelegramEntity,
        chatId: Long,
        acknowledgement: PhotoAcknowledgement,
        outgoing: TelegramOutgoing,
    ) {
        try {
            val previousMessageId = acknowledgement.previousMessageId
            if (previousMessageId != null) {
                try {
                    client.editMessageText(chatId, previousMessageId, outgoing.text, outgoing.buttons)
                    return
                } catch (ex: Exception) {
                    // A deleted message or a Telegram refusal falls back to a fresh acknowledgement below.
                }
            }
            val sentId = client.sendMessage(chatId, outgoing.text, outgoing.buttons)
            if (sentId != null) {
                conversation.recordPhotoAcknowledgement(link.agentId, sentId)
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_MEDIA, "ACK_FAILED")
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
