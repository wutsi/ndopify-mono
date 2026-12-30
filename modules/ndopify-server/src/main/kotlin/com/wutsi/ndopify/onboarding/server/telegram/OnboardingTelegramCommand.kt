package com.wutsi.ndopify.onboarding.server.telegram

import com.wutsi.ndopify.agent.server.domain.AgentTelegramEntity
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.IncomingPhoto
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCommands
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.PhotoAcknowledgement
import com.wutsi.ndopify.onboarding.server.conversation.PhotoReply
import com.wutsi.ndopify.onboarding.server.service.MandateListService
import com.wutsi.ndopify.onboarding.server.service.OnboardingConversationService
import com.wutsi.ndopify.onboarding.server.service.PhotoUploadService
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
 * The Telegram entry point of the property-onboarding conversation, the later position capture and photo upload and
 * the open-mandates list: `/add` and its unlisted `/ajouter` alias, `/cancel` and its unlisted `/annuler` alias,
 * `/done`, `/photos`, `/position` and `/mandates` (also `<command>@<bot>`, case-insensitive), the plain-text answers
 * of a linked chat, location pins and inbound photo/document messages.
 *
 * The webhook carries no tenant: every command refuses a group chat with the private-chat link before any lookup,
 * tells an unlinked chat how to link without naming a tenant, and otherwise runs in the chat link's tenant (set in
 * [TenantContext], session reopened). `/add` calls [OnboardingConversationService.start], `/photos` calls
 * [PhotoUploadService.start], `/position` calls [PositionCaptureService.start] with [TELEGRAM_CAPABILITIES],
 * `/mandates` calls [MandateListService.start], and `/cancel` clears the pending position selection
 * ([PositionCaptureService.cancelCommand]), then the pending photo selection ([PhotoUploadService.cancelCommand]),
 * then the onboarding draft ([OnboardingConversationService.cancel]), concatenating their non-empty messages in that
 * order; when all three are empty, [OnboardingConversationService.nothingToCancel] answers the idle reply for a
 * verified agent. `/done` asks [PhotoUploadService.doneCommand] first (a selection with a saved photo finishes like *Terminer*,
 * a zero-photo selection is kept and guided), then [PositionCaptureService.doneCommand] (a pending capture is kept and
 * guided), then [OnboardingConversationService.doneCommand] (an `/add` draft is kept and guided; with nothing in
 * progress a verified agent gets the idle reply and an unverified agent no message); an empty combined reply maps to
 * no outgoing message (not even a default `OK`). A plain-text answer is never
 * consumed in a group chat or for an unlinked chat (it returns null, so the update handler answers `OK`); a linked
 * chat runs [OnboardingConversationService.onText] in the link's tenant and leaves a null reply unconsumed.
 *
 * A location message in a private linked chat hands its coordinates to [PositionCaptureService.onPin] with
 * [TELEGRAM_CAPABILITIES]; a group or unlinked location is ignored (null, `OK`) and stores nothing. A photo or
 * document message in a private linked chat picks the largest photo size (or the document), refuses a file declared
 * over [DirectUploadService.MAX_BYTES] before any `getFile`/download, downloads it through the bounded
 * [TelegramClient.downloadFile] and hands a channel-neutral [IncomingPhoto] to [OnboardingConversationService.onPhoto]:
 * a non-null onboarding reply (the onboarding photo step) keeps precedence, otherwise [PhotoUploadService.onPhoto]
 * handles the photo (or returns the unsolicited-photo reply). A group or unlinked message is ignored (null, `OK`) and
 * stores nothing; the caption is never read.
 *
 * A batch acknowledgement — an accepted photo's, or a photo refused at the cap in `/photos` — is delivered straight
 * through [TelegramClient] rather than returned as the reply: a stored [PhotoAcknowledgement.previousMessageId] is
 * updated in place with [TelegramClient.editMessageText], falling back to a new message when the update fails, and
 * the id of a sent message is recorded through the flow that produced it
 * ([OnboardingConversationService.recordPhotoAcknowledgement] or
 * [PhotoUploadService.recordPhotoAcknowledgement]) inside the same tenant context. An invalid-file refusal, a prompt
 * or a replay, and the onboarding step's cap turn when it already holds an acknowledgement (an empty reply), map to
 * the returned reply. An acknowledgement delivery failure is contained, logged as `ACK_FAILED` and never turned into
 * the `unavailable` reply because the photo is already kept.
 *
 * Download, validation and photo-handling failures are contained and answered with
 * [OnboardingConversationService.unavailable]. Logs carry only the action and outcome, never the chat id, message id,
 * message text, coordinates, file id/path/name, storage path, bytes, owner data or token. [TenantContext] is always
 * removed.
 */
@Component
class OnboardingTelegramCommand(
    private val conversation: OnboardingConversationService,
    private val positionService: PositionCaptureService,
    private val photoUploadService: PhotoUploadService,
    private val mandateListService: MandateListService,
    private val telegramService: AgentTelegramService,
    private val tenantSession: TenantSessionScope,
    private val client: TelegramClient,
    @Value("\${ndopify.telegram.username}") private val botUsername: String,
) : TelegramCommand {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OnboardingTelegramCommand::class.java)
        private const val PRIVATE_CHAT = "private"
        private const val ACTION_ADD = "ADD"
        private const val ACTION_PHOTOS = "PHOTOS"
        private const val ACTION_POSITION = "POSITION"
        private const val ACTION_MANDATES = "MANDATES"
        private const val ACTION_CANCEL = "CANCEL"
        private const val ACTION_DONE = "DONE"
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
                    matches(head, OnboardingCommands.ADD, OnboardingCommands.LEGACY_ADD) -> start(message)
                    matches(head, OnboardingCommands.PHOTOS) -> photos(message)
                    matches(head, OnboardingCommands.POSITION) -> position(message)
                    matches(head, OnboardingCommands.CANCEL, OnboardingCommands.LEGACY_CANCEL) -> cancel(message)
                    matches(head, OnboardingCommands.DONE) -> done(message)
                    matches(head, OnboardingCommands.MANDATES) -> mandates(message)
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

    private fun photos(message: TelegramMessage): TelegramReply {
        if (message.chat.type != PRIVATE_CHAT) {
            return TelegramOnboardingMapping.toReply(OnboardingCopy.group(botUsername))
        }
        return try {
            val link = telegramService.findByChatId(message.chat.id)
            if (link == null) {
                TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked())
            } else {
                TelegramOnboardingMapping.toReply(inTenant(link) { photoUploadService.start(link.agentId) })
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_PHOTOS, "UNAVAILABLE")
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

    private fun mandates(message: TelegramMessage): TelegramReply {
        if (message.chat.type != PRIVATE_CHAT) {
            return TelegramOnboardingMapping.toReply(OnboardingCopy.group(botUsername))
        }
        return try {
            val link = telegramService.findByChatId(message.chat.id)
            if (link == null) {
                TelegramOnboardingMapping.toReply(OnboardingCopy.unlinked())
            } else {
                TelegramOnboardingMapping.toReply(inTenant(link) { mandateListService.start(link.agentId) })
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_MANDATES, "UNAVAILABLE")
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
                        val photoReply = photoUploadService.cancelCommand(link.agentId)
                        val draftReply = conversation.cancel(link.agentId)
                        val messages = positionReply?.messages.orEmpty() +
                            photoReply?.messages.orEmpty() + draftReply.messages
                        if (messages.isEmpty()) conversation.nothingToCancel(link.agentId) else ChatReply(messages)
                    },
                )
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_CANCEL, "UNAVAILABLE")
            TelegramOnboardingMapping.toReply(conversation.unavailable())
        }
    }

    private fun done(message: TelegramMessage): TelegramReply {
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
                        photoUploadService.doneCommand(link.agentId)
                            ?: positionService.doneCommand(link.agentId)
                            ?: conversation.doneCommand(link.agentId)
                    },
                )
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_DONE, "UNAVAILABLE")
            TelegramOnboardingMapping.toReply(conversation.unavailable())
        }
    }

    private fun matches(head: String, vararg commands: String): Boolean =
        commands.any { head == it || head.startsWith("$it@") }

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
                val photo = download(selected)
                val onboarding = conversation.onPhoto(link.agentId, photo)
                if (onboarding != null) {
                    deliver(message.chat.id, onboarding) { id ->
                        conversation.recordPhotoAcknowledgement(link.agentId, id)
                    }
                } else {
                    deliver(message.chat.id, photoUploadService.onPhoto(link.agentId, photo)) { id ->
                        photoUploadService.recordPhotoAcknowledgement(link.agentId, id)
                    }
                }
            }
        } catch (ex: Exception) {
            logOutcome(ACTION_MEDIA, "UNAVAILABLE")
            TelegramOnboardingMapping.toReply(conversation.unavailable())
        }
    }

    /**
     * Delivers a photo [turn]: maps its plain reply to the returned [TelegramReply], or, when it carries an
     * acknowledgement, delivers the acknowledgement straight through [TelegramClient] and returns an empty reply.
     */
    private fun deliver(chatId: Long, turn: PhotoReply, record: (Long) -> Unit): TelegramReply {
        val acknowledgement = turn.acknowledgement
            ?: return TelegramOnboardingMapping.toReply(turn.reply)
        val outgoing = TelegramOnboardingMapping.toReply(turn.reply).messages.single()
        deliverAcknowledgement(chatId, acknowledgement, outgoing, record)
        return TelegramReply(emptyList())
    }

    /**
     * Updates the batch acknowledgement in place when [acknowledgement] holds a previous id, falling back to a new
     * message when that update fails, and records the sent message's id through [record]. Any send or record failure
     * is contained and logged as `ACK_FAILED` without the chat id, message id, text or file data.
     */
    private fun deliverAcknowledgement(
        chatId: Long,
        acknowledgement: PhotoAcknowledgement,
        outgoing: TelegramOutgoing,
        record: (Long) -> Unit,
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
                record(sentId)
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
