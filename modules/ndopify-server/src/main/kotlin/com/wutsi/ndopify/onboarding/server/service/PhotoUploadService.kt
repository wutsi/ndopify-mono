package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.DraftPhotoUpload
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.IncomingPhoto
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingRules
import com.wutsi.ndopify.onboarding.server.conversation.PhotoAcknowledgement
import com.wutsi.ndopify.onboarding.server.conversation.PhotoReply
import com.wutsi.ndopify.onboarding.server.dao.PhotoSelectionRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPolicy
import com.wutsi.ndopify.onboarding.server.domain.PhotoSelectionEntity
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * The channel-neutral later photo-upload flow of one linked agent: `/photos` (or the bot-menu action) lists all the
 * agent's DRAFT listings whose mandate has not ended in ascending id order, each choice button labelled through
 * [DraftListingIdentity] with the short choice label (a sole listing's full identity and photo count stay in its
 * body); choosing one binds the agent's single pending selection and asks for the photos (or explains the 20-photo
 * cap); each accepted image is attached through [ListingImageService.addDraftPhotoForAgent] and acknowledged as one
 * batch message updated in place ([PhotoAcknowledgement]), which also counts the photos refused at the cap. A photo
 * without a pending selection attaches to nothing; an invalid file or a failed save keeps the selection retryable,
 * its refusal showing *Terminer* once a photo was saved since the choice; a listing that left DRAFT (or vanished / is
 * foreign) or whose mandate has ended stores nothing and clears the selection; a selection expired under the shared
 * [OnboardingDraftPolicy]
 * system-wide window is discarded lazily on every interaction (start, action, photo, cancel). Ending the selection
 * (`/cancel` or its unlisted `/annuler` alias, or the cancel-slot button) replies with the finish summary once at least one photo was saved in it
 * (or the expired copy when its listing is missing or another agent's), and the cancelled copy otherwise.
 *
 * All operations run in the caller's [TenantContext]: selections and listings are scoped by tenant and agent, and
 * only the agent's own DRAFT listings whose mandate has not ended are offered or written. The service imports no
 * Telegram type; photo bytes, storage paths, public URLs, listing labels, owner data, message text and chat ids are
 * never logged: failures log ids and outcome only.
 */
@Service
class PhotoUploadService(
    private val selectionDao: PhotoSelectionRepository,
    private val listingDao: ListingRepository,
    private val listingImageService: ListingImageService,
    private val agentService: AgentService,
    private val tenantService: TenantService,
    private val identity: DraftListingIdentity,
    private val policy: OnboardingDraftPolicy,
    private val clock: Clock,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(PhotoUploadService::class.java)
    }

    /**
     * Starts the photo-upload chooser for [agentId]: refuses an unverified party with the identity-check copy; an
     * expired pending selection is discarded and answered with the expired copy; an active pending selection is
     * touched; otherwise lists all the agent's DRAFT listings whose mandate has not ended in ascending id order (a
     * sole one offered directly with its full identity and photo count in the body, none answered with the Partner
     * Central fallback when the tenant has a URL), each choice button labelled with the short choice label; only a
     * sole listing reads its photo count. Creates no selection and modifies no listing.
     */
    fun start(agentId: Long): ChatReply {
        val (agent, tenant) = load(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) {
            return OnboardingCopy.unverified(tenant.partnerCentralUrl)
        }
        selectionDao.findByAgentId(agentId)?.let { selection ->
            if (expire(selection)) return OnboardingCopy.photoUploadExpired()
            touch(selection)
        }
        val listings = listingDao.findByAgentIdAndStatus(agentId, ListingStatus.DRAFT)
            .filter { it.isOpenDraftOf(agentId) }
            .sortedBy { it.id ?: Long.MAX_VALUE }
        if (listings.isEmpty()) {
            return OnboardingCopy.photoUploadEmpty(tenant.partnerCentralUrl)
        }
        if (listings.size == 1) {
            val listing = listings.single()
            val count = listingImageService.count(listing.id!!)
            val labels = identity.labels(listing, tenant)
            val choice = ChatButton(
                labels.choiceLabel,
                action = OnboardingActions.photoUploadListing(listing.id!!),
            )
            return OnboardingCopy.photoUploadSole(labels.identity, count, choice)
        }
        val choices = listings.map { listing ->
            val labels = identity.labels(listing, tenant)
            ChatButton(labels.choiceLabel, action = OnboardingActions.photoUploadListing(listing.id!!))
        }
        return OnboardingCopy.photoUploadChooser(choices)
    }

    /**
     * Handles a photo-upload button action for [agentId]: returns null for any other action, an unverified agent or
     * an unparseable, forged, foreign, non-draft or ended-mandate listing choice. An expired selection is discarded
     * and answered with the expired copy for any photo action; `PHOTO_UPLOAD` restarts the chooser,
     * `PHOTO_UPLOAD_CANCEL` ends the selection — replying with the finish summary when at least one photo was saved in
     * it (or the expired copy when its listing is missing or another agent's), the cancelled copy otherwise — and
     * `photo-upload-listing:<id>` binds the selection to the agent's own still-DRAFT listing whose mandate has not
     * ended (replacing any previous one and resetting its acknowledgement batch) and sends the photo request or, at
     * the cap, the cap notice with the Partner Central link.
     */
    fun onAction(agentId: Long, action: String): ChatReply? {
        if (!OnboardingActions.isPhotoUpload(action)) return null
        val (agent, tenant) = load(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) return null
        val selection = selectionDao.findByAgentId(agentId)
        if (selection != null && expire(selection)) {
            return OnboardingCopy.photoUploadExpired()
        }
        return when (action) {
            OnboardingActions.PHOTO_UPLOAD -> start(agentId)
            OnboardingActions.PHOTO_UPLOAD_CANCEL -> selection?.let {
                finishOrCancel(agentId, it, tenant)
            } ?: OnboardingCopy.photoUploadCancelled()
            else -> {
                val listingId = OnboardingActions.parsePhotoUploadListing(action) ?: return null
                val listing = listingDao.findById(listingId).orElse(null)
                    ?.takeIf { it.isOpenDraftOf(agentId) }
                    ?: return null
                val timestamp = now()
                if (selection == null) {
                    selectionDao.save(
                        PhotoSelectionEntity(
                            agentId = agentId,
                            listingId = listingId,
                            createdAt = timestamp,
                            modifiedAt = timestamp,
                        ),
                    )
                } else {
                    selectionDao.save(
                        selection.copy(
                            listingId = listingId,
                            photoAckMessageId = null,
                            photoAckCount = 0,
                            photoRefusedCount = 0,
                            modifiedAt = timestamp,
                        ),
                    )
                }
                val count = listingImageService.count(listingId)
                val label = identity.of(listing, tenant)
                if (count >= OnboardingRules.MAX_PHOTOS) {
                    OnboardingCopy.photoUploadCapNotice(label, count, listingId, tenant.partnerCentralUrl)
                } else {
                    OnboardingCopy.photoUploadPrompt(label, count)
                }
            }
        }
    }

    /**
     * Handles an incoming channel-neutral [photo] for [agentId]'s pending photo selection: an unverified agent gets
     * the KYC reply; without a selection the unsolicited-photo guidance is returned and nothing is created; an
     * expired selection, or a selected listing that is missing or another agent's, is discarded and answered with the
     * expired copy; a listing that left DRAFT is discarded and answered with the left-draft copy naming it; a listing
     * whose mandate has ended stores nothing and is discarded with the mandate-ended copy naming it. Otherwise
     * the image is attached through [ListingImageService.addDraftPhotoForAgent]: an accepted photo increments the
     * batch count and returns the batch acknowledgement carrying the stored message reference; an invalid file keeps
     * the selection and returns the refusal (*Terminer* once a photo was saved in the selection, *Annuler*
     * otherwise); a photo at the cap keeps the selection, counts the refusal and returns the batch acknowledgement,
     * or the cap notice when the batch accepted none, with the refused count; a failure keeping the selection returns
     * the save-failed reply (*Terminer* once a photo was saved, *Annuler* otherwise); a locked write that finds the
     * listing no longer eligible clears the selection and returns the left-draft copy, or the mandate-ended copy when
     * its mandate has ended. Only ids and outcome are logged, never identity, path, URL or bytes.
     */
    fun onPhoto(agentId: Long, photo: IncomingPhoto): PhotoReply {
        val (agent, tenant) = load(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) {
            return PhotoReply(OnboardingCopy.unverified(tenant.partnerCentralUrl))
        }
        val selection = selectionDao.findByAgentId(agentId)
            ?: return PhotoReply(OnboardingCopy.photoUploadUnsolicited())
        if (expire(selection)) {
            return PhotoReply(OnboardingCopy.photoUploadExpired())
        }
        val listing = listingDao.findById(selection.listingId).orElse(null)
        if (listing == null || listing.agent.id != agentId) {
            selectionDao.delete(selection)
            return PhotoReply(OnboardingCopy.photoUploadExpired())
        }
        val label = identity.of(listing, tenant)
        if (listing.status != ListingStatus.DRAFT) {
            selectionDao.delete(selection)
            return PhotoReply(OnboardingCopy.photoUploadLeftDraft(label))
        }
        val outcome = try {
            listingImageService.addDraftPhotoForAgent(listing.id!!, agentId, photo.bytes, photo.declaredSize)
        } catch (ex: Exception) {
            LOGGER.warn(
                ">>> Photo upload SAVE_FAILED tenant_id={} agent_id={} listing_id={} outcome=FAILED",
                TenantContext.get(),
                agentId,
                listing.id,
            )
            touch(selection)
            return PhotoReply(OnboardingCopy.photoUploadSaveFailed(selection.photoAckCount > 0))
        }
        return when (outcome) {
            is DraftPhotoUpload.Added -> {
                val added = selection.photoAckCount + 1
                selectionDao.save(selection.copy(photoAckCount = added, modifiedAt = now()))
                PhotoReply(
                    OnboardingCopy.photoUploadAcknowledgement(
                        label,
                        added,
                        outcome.count,
                        listing.id!!,
                        tenant.partnerCentralUrl,
                        selection.photoRefusedCount,
                    ),
                    PhotoAcknowledgement(previousMessageId = selection.photoAckMessageId),
                )
            }
            DraftPhotoUpload.Invalid -> {
                touch(selection)
                PhotoReply(OnboardingCopy.photoUploadInvalid(selection.photoAckCount > 0))
            }
            DraftPhotoUpload.Limit -> {
                val refused = selection.photoRefusedCount + 1
                selectionDao.save(selection.copy(photoRefusedCount = refused, modifiedAt = now()))
                val reply = if (selection.photoAckCount > 0) {
                    OnboardingCopy.photoUploadAcknowledgement(
                        label,
                        selection.photoAckCount,
                        OnboardingRules.MAX_PHOTOS,
                        listing.id!!,
                        tenant.partnerCentralUrl,
                        refused,
                    )
                } else {
                    OnboardingCopy.photoUploadCapNotice(
                        label,
                        OnboardingRules.MAX_PHOTOS,
                        listing.id!!,
                        tenant.partnerCentralUrl,
                        refused,
                    )
                }
                PhotoReply(reply, PhotoAcknowledgement(previousMessageId = selection.photoAckMessageId))
            }
            DraftPhotoUpload.NotEligible -> {
                selectionDao.delete(selection)
                PhotoReply(OnboardingCopy.photoUploadLeftDraft(label))
            }
            DraftPhotoUpload.MandateEnded -> {
                selectionDao.delete(selection)
                PhotoReply(OnboardingCopy.photoUploadMandateEnded(label))
            }
        }
    }

    /**
     * Records the channel's opaque id of the message acknowledging the agent's current photo batch on the active
     * selection (refreshing its last activity); no-op without a selection. Reads the selection in the caller's
     * [TenantContext].
     */
    fun recordPhotoAcknowledgement(agentId: Long, messageId: Long) {
        val selection = selectionDao.findByAgentId(agentId) ?: return
        selectionDao.save(selection.copy(photoAckMessageId = messageId, modifiedAt = now()))
    }

    /**
     * Ends the agent's pending photo selection for `/cancel` (or its unlisted `/annuler` alias): null when none
     * exists, the expired copy when it expired (discarding it), and otherwise discards it — replying with the finish
     * summary when at least one photo was saved in the selection (or the expired copy when its listing is missing or
     * another agent's), the cancelled copy otherwise. Never touches a listing or its images.
     */
    fun cancelCommand(agentId: Long): ChatReply? {
        val selection = selectionDao.findByAgentId(agentId) ?: return null
        if (expire(selection)) {
            return OnboardingCopy.photoUploadExpired()
        }
        val (_, tenant) = load(agentId)
        return finishOrCancel(agentId, selection, tenant)
    }

    /**
     * Answers `/done` for the agent's pending photo selection: null when none exists; a selection with at least one
     * saved photo finishes exactly as the *Terminer* button (the finish reply, selection deleted, listing untouched);
     * a selection with no saved photo is kept and answered with the *Aucune photo à terminer* guidance. Never touches
     * a listing, its images or a stored file.
     */
    fun doneCommand(agentId: Long): ChatReply? {
        val selection = selectionDao.findByAgentId(agentId) ?: return null
        if (selection.photoAckCount > 0) return cancelCommand(agentId)
        return OnboardingCopy.photoUploadNothingToFinish()
    }

    /**
     * Ends [selection]: deletes it, then returns the finish summary when at least one photo was saved in the
     * selection (or the expired copy if its listing is missing or another agent's), and the cancelled copy otherwise.
     */
    private fun finishOrCancel(agentId: Long, selection: PhotoSelectionEntity, tenant: TenantEntity): ChatReply {
        selectionDao.delete(selection)
        if (selection.photoAckCount <= 0) return OnboardingCopy.photoUploadCancelled()
        val listing = listingDao.findById(selection.listingId).orElse(null)
            ?.takeIf { it.agent.id == agentId }
            ?: return OnboardingCopy.photoUploadExpired()
        return OnboardingCopy.photoUploadFinished(
            identity.of(listing, tenant),
            selection.photoAckCount,
            listing.id!!,
            tenant.partnerCentralUrl,
        )
    }

    private fun expire(selection: PhotoSelectionEntity): Boolean {
        if (!policy.isExpired(selection.modifiedAt, now())) return false
        selectionDao.delete(selection)
        return true
    }

    private fun touch(selection: PhotoSelectionEntity) {
        selectionDao.save(selection.copy(modifiedAt = now()))
    }

    private fun load(agentId: Long): Pair<AgentEntity, TenantEntity> {
        val tenantId = TenantContext.get() ?: throw IllegalStateException("No tenant in context")
        val agent = agentService.findWithNeighborhoodsById(agentId)
        val tenant = tenantService.findById(tenantId)
        return agent to tenant
    }

    private fun now(): Date = Date(clock.millis())
}
