package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.conversation.AnswerResult
import com.wutsi.ndopify.onboarding.server.conversation.AvailabilityChoice
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.ChatSpan
import com.wutsi.ndopify.onboarding.server.conversation.DateResult
import com.wutsi.ndopify.onboarding.server.conversation.IncomingPhoto
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingAmenity
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingAreaParser
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingAvailability
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingDraftSummary
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingEdit
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingPriceParser
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingRules
import com.wutsi.ndopify.onboarding.server.conversation.PhotoAcknowledgement
import com.wutsi.ndopify.onboarding.server.conversation.PhotoReply
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPolicy
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.refdata.dto.SearchLocationRequest
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * Drives the channel-neutral rental and sale onboarding conversation of one linked agent: entry/access gate, prompts,
 * typed answers, button actions, optional photos, recap edits, confirmation and the draft lifecycle (resume,
 * restart, cancel and configured-window expiry). Every answer lives in the agent's single draft row, saved after each
 * accepted answer; every handled interaction on an active draft refreshes its last activity (`modified_at`). After the
 * owner's WhatsApp answer the conversation enters the optional photo step: [onPhoto] validates and keeps an
 * [IncomingPhoto] with the draft through [OnboardingPhotoService] and replies with the count, the cap notice or the
 * refusal. A batch of photos is acknowledged once in the chat: the count and cap notices are a [PhotoReply] carrying
 * the draft's opaque [OnboardingDraftEntity.photoAckMessageId] for the channel to update in place (null for the first
 * acknowledgement of a batch, whose id the adapter records through [recordPhotoAcknowledgement]); the refusal is its
 * own message, an extra photo at the cap replies nothing once a reference is held, and leaving the photo step clears
 * the reference. *Passer* or *Continuer* moves to the recap, which shows the kept count. Editing updates the draft and
 * returns to the recap without creating anything; the picker offers the current transaction's answers (including
 * Photos), and changing the transaction clears its branch-specific answers before walking the new branch back to the
 * recap while preserving the draft's photos. Confirmation delegates the atomic customer/mandate/listing and image
 * creation to [creationService] and its failure propagates to the adapter, which replies with [confirmFailed] or
 * [unavailable].
 *
 * The tenant comes from [TenantContext] (the caller sets it). The service knows nothing of any transport and imports
 * no Telegram type. [start] refuses an agent whose party is not KYC-verified; with an active draft it offers
 * *Reprendre* or *Recommencer* without changing it, with an expired one it discards it and explains the expiry, and
 * only with none does it create the transaction-step draft. The same gate runs on every [onText], [onAction] and
 * [onPhoto] turn after the expiry check — except [OnboardingActions.CANCEL], which still discards the draft like
 * [cancel] — so an agent whose party lost VERIFIED after starting the draft cannot answer, send a photo, edit or
 * confirm and keeps the draft and its photos unchanged. A draft last modified strictly
 * before the configured window ([OnboardingDraftPolicy]) is discarded on the next message,
 * photo, action or [cancel] and processed no further. [onAction] resumes the interrupted step on [OnboardingActions.RESUME],
 * restarts a fresh draft on [OnboardingActions.RESTART], cancels on [OnboardingActions.CANCEL], and treats any action
 * that does not belong to the current step as stale and re-sends the current prompt. Key facts are three consecutive
 * optional prompts at the key-facts step: rooms stored by [OnboardingStep.FACTS] (kept as the rooms question so
 * existing drafts resume there), bathrooms at [OnboardingStep.FACTS_BATHROOMS] and area at
 * [OnboardingStep.FACTS_AREA] (typed alone in m² and validated by [OnboardingAreaParser]), each skippable; editing
 * them keeps an existing answer on *Passer* and confirms with [OnboardingCopy.FACTS_UPDATED]. After them the optional
 * *Meublé ?* question ([OnboardingStep.FURNITURE]) is asked when [OnboardingRules.asksFurniture] holds for the
 * category and type, then the optional water, electricity and access questions ([OnboardingStep.AMENITIES_WATER],
 * [OnboardingStep.AMENITIES_ELECTRICITY], [OnboardingStep.AMENITIES_ACCESS]) when [OnboardingRules.asksAmenities] holds
 * for the transaction and type, before the rent for a rental or the sale price for a sale, which then skips the rental
 * terms and availability. A water or electricity tap toggles its amenity, saves the draft and returns an in-place reply
 * ([ChatReply.inPlace]) re-rendering the prompt with its ticks; *Valider* or *Passer* keeps the selection and moves on
 * with the selected labels. The single-choice access question sets one choice, clears the other two, and *Passer*
 * clears all three, then moves on to the price. Typed text at water or electricity is refused with the prompt and its
 * ticks kept, at *Meublé ?* or access it re-sends the prompt, and none stores an answer. Editing the key facts ends with
 * *Meublé ?* when it applies before confirming with [OnboardingCopy.FACTS_UPDATED]; *Équipements* from the picker
 * (offered only when [OnboardingRules.asksAmenities] holds) opens the water question with the stored ticks and walks
 * electricity and access back to the recap with [OnboardingCopy.AMENITIES_UPDATED]. *Passer* while editing keeps the
 * current furnishing and access choice. Commands (`/...`)
 * stay with the channel handler: [onText] returns null for them and when no draft exists; [onPhoto] returns null
 * without a draft and when the draft is not at the photo step (storing nothing and leaving the draft untouched). Cities and neighbourhoods are always validated against
 * the tenant's country and the chosen city.
 */
@Service
class OnboardingConversationService(
    private val draftDao: OnboardingDraftRepository,
    private val agentService: AgentService,
    private val tenantService: TenantService,
    private val locationService: LocationService,
    private val creationService: OnboardingCreationService,
    private val photoService: OnboardingPhotoService,
    private val discardService: OnboardingDraftDiscardService,
    private val policy: OnboardingDraftPolicy,
    private val clock: Clock,
) {
    fun start(agentId: Long): ChatReply {
        val tenant = tenant()
        val agent = agentService.findWithNeighborhoodsById(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) {
            return OnboardingCopy.unverified(tenant.partnerCentralUrl)
        }
        val existing = draftDao.findByAgentId(agentId)
        if (existing != null) {
            expireIfStale(existing)?.let { return it }
            val touched = touch(existing)
            return draftExistsReply(touched)
        }
        val now = Date(clock.millis())
        draftDao.save(
            OnboardingDraftEntity(
                agentId = agentId,
                step = OnboardingStep.TRANSACTION,
                listingType = ListingType.RENTAL,
                createdAt = now,
                modifiedAt = now,
            ),
        )
        return OnboardingCopy.entry(policy.ttlHours())
    }

    fun onText(agentId: Long, text: String): ChatReply? {
        if (text.startsWith("/")) return null
        val draft = draftDao.findByAgentId(agentId) ?: return null
        val tenant = tenant()
        expireIfStale(draft)?.let { return it }
        val agent = agentService.findWithNeighborhoodsById(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) {
            return OnboardingCopy.unverified(tenant.partnerCentralUrl)
        }
        val formatter = TenantFormatter(tenant)
        val current = normalized(draft, agent, tenant)
        return when (current.step) {
            OnboardingStep.TRANSACTION -> {
                touch(current)
                OnboardingCopy.transactionPrompt()
            }
            OnboardingStep.PROPERTY_CATEGORY -> {
                touch(current)
                OnboardingCopy.categoryInvalidPrompt()
            }
            OnboardingStep.PROPERTY_TYPE -> {
                touch(current)
                current.propertyCategory?.let { OnboardingCopy.typeInvalidPrompt(it, current.listingType) }
                    ?: OnboardingCopy.categoryInvalidPrompt()
            }
            OnboardingStep.CITY, OnboardingStep.CITY_LIST ->
                answerCity(current, agent, tenant, formatter, text)
            OnboardingStep.NEIGHBOURHOOD_SECTOR ->
                answerNeighbourhoodSector(current, agent, tenant)
            OnboardingStep.NEIGHBOURHOOD_LIST ->
                searchNeighbourhood(current, agent, tenant, formatter, text)
            OnboardingStep.FACTS -> {
                touch(current)
                OnboardingCopy.roomsPrompt()
            }
            OnboardingStep.FACTS_BATHROOMS -> {
                touch(current)
                OnboardingCopy.bathroomsPrompt()
            }
            OnboardingStep.FACTS_AREA ->
                answerArea(current, tenant, formatter, text)
            OnboardingStep.SALE_PRICE ->
                answerSalePrice(current, tenant, formatter, text)
            OnboardingStep.RENT ->
                answerRent(current, tenant, formatter, text)
            OnboardingStep.DEPOSIT ->
                answerDeposit(current, tenant, formatter, text)
            OnboardingStep.ADVANCE ->
                answerAdvance(current, tenant, formatter, text)
            OnboardingStep.LEASE_TERM ->
                answerLeaseTerm(current, tenant, formatter, text)
            OnboardingStep.AVAILABILITY -> {
                touch(current)
                prompt(current, agent, tenant, formatter)
            }
            OnboardingStep.AVAILABILITY_DATE ->
                answerAvailabilityDate(current, tenant, formatter, text)
            OnboardingStep.OWNER_FIRST_NAME ->
                answerOwnerFirstName(current, text)
            OnboardingStep.OWNER_LAST_NAME ->
                answerOwnerLastName(current, text)
            OnboardingStep.OWNER_EMAIL ->
                answerOwnerEmail(current, formatter, text)
            OnboardingStep.OWNER_WHATSAPP ->
                answerOwnerWhatsapp(current, tenant, formatter, text)
            OnboardingStep.PHOTOS -> {
                touch(current)
                prompt(current, agent, tenant, formatter)
            }
            OnboardingStep.RECAP -> {
                touch(current)
                prompt(current, agent, tenant, formatter)
            }
            OnboardingStep.EDIT_PICKER -> {
                touch(current)
                OnboardingCopy.editPickerPrompt(
                    current.listingType,
                    OnboardingRules.asksAmenities(current.listingType, current.propertyType),
                )
            }
            OnboardingStep.FURNITURE -> {
                touch(current)
                OnboardingCopy.furniturePrompt()
            }
            OnboardingStep.AMENITIES_WATER -> {
                touch(current)
                OnboardingCopy.amenitiesInvalidPrompt(OnboardingAmenity.Group.WATER, current)
            }
            OnboardingStep.AMENITIES_ELECTRICITY -> {
                touch(current)
                OnboardingCopy.amenitiesInvalidPrompt(OnboardingAmenity.Group.ELECTRICITY, current)
            }
            OnboardingStep.AMENITIES_ACCESS -> {
                touch(current)
                OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, current)
            }
            OnboardingStep.UNKNOWN -> {
                touch(current)
                null
            }
        }
    }

    fun onAction(agentId: Long, action: String): ChatReply? {
        if (action == OnboardingActions.START) return start(agentId)
        val draft = draftDao.findByAgentId(agentId) ?: return null
        val tenant = tenant()
        expireIfStale(draft)?.let { return it }
        if (action == OnboardingActions.CANCEL) return cancelDraft(draft)
        val agent = agentService.findWithNeighborhoodsById(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) {
            return OnboardingCopy.unverified(tenant.partnerCentralUrl)
        }
        val formatter = TenantFormatter(tenant)
        when (action) {
            OnboardingActions.RESUME -> {
                val touched = touch(normalized(draft, agent, tenant))
                return OnboardingCopy.answering(
                    withResumed(currentPrompt(touched, agent, tenant), summary(touched)),
                    OnboardingCopy.REPRENDRE,
                )
            }
            OnboardingActions.RESTART -> return OnboardingCopy.answering(
                restart(agentId, draft),
                OnboardingCopy.RECOMMENCER,
            )
        }
        if (action == OnboardingActions.RETRY) {
            val reply = prompt(draft, agent, tenant, formatter)
            if (reply != null) touch(draft)
            return reply
        }
        val current = normalized(draft, agent, tenant)
        return when (current.step) {
            OnboardingStep.TRANSACTION ->
                onTransactionAction(current, formatter, action)
            OnboardingStep.PROPERTY_CATEGORY ->
                onPropertyCategoryAction(current, formatter, action)
            OnboardingStep.PROPERTY_TYPE ->
                onPropertyTypeAction(current, agent, tenant, formatter, action)
            OnboardingStep.CITY ->
                onCityAction(current, agent, tenant, formatter, action)
            OnboardingStep.CITY_LIST ->
                onCityListAction(current, agent, tenant, formatter, action)
            OnboardingStep.NEIGHBOURHOOD_SECTOR ->
                onNeighbourhoodSectorAction(current, agent, tenant, formatter, action)
            OnboardingStep.NEIGHBOURHOOD_LIST ->
                onNeighbourhoodListAction(current, agent, tenant, formatter, action)
            OnboardingStep.FACTS ->
                onRoomsAction(current, agent, tenant, formatter, action)
            OnboardingStep.FACTS_BATHROOMS ->
                onBathroomsAction(current, agent, tenant, formatter, action)
            OnboardingStep.FACTS_AREA ->
                onAreaAction(current, agent, tenant, formatter, action)
            OnboardingStep.FURNITURE ->
                onFurnitureAction(current, tenant, formatter, action)
            OnboardingStep.AMENITIES_WATER ->
                onToggleAction(current, OnboardingAmenity.Group.WATER, action)
            OnboardingStep.AMENITIES_ELECTRICITY ->
                onToggleAction(current, OnboardingAmenity.Group.ELECTRICITY, action)
            OnboardingStep.AMENITIES_ACCESS ->
                onAccessAction(current, tenant, formatter, action)
            OnboardingStep.AVAILABILITY ->
                onAvailabilityAction(current, agent, tenant, formatter, action)
            OnboardingStep.PHOTOS ->
                onPhotosAction(current, formatter, action)
            OnboardingStep.RECAP ->
                onRecapAction(current, agent, tenant, formatter, action)
            OnboardingStep.EDIT_PICKER ->
                onEditPickerAction(current, agent, tenant, formatter, action)
            else -> {
                touch(current)
                prompt(current, agent, tenant, formatter)
            }
        }
    }

    /**
     * Handles an incoming channel-neutral photo: null without a draft or when the draft is not at the photo step (it
     * stores nothing and leaves the draft untouched, so the adapter routes the photo to the photo-upload flow or the
     * unsolicited-photo reply); at the photo step an expired draft is discarded and receives the expired reply; then
     * it validates and keeps the photo through [OnboardingPhotoService] and replies with the count and *Continuer*,
     * the cap notice, or the refusal and *Passer*. The count and cap notices are the batch acknowledgement
     * ([PhotoReply.acknowledgement]) carrying the draft's opaque stored message id
     * ([PhotoAcknowledgement.previousMessageId], null on the first acknowledgement of a batch); the refusal and every
     * prompt or replay reply are not acknowledgements. At the cap with a reference already held the reply is empty
     * (the cap notice is already displayed); without one the cap notice is the acknowledgement. Every handled turn
     * refreshes the draft's last activity. A storage failure propagates to the adapter's unavailable path.
     */
    fun onPhoto(agentId: Long, photo: IncomingPhoto): PhotoReply? {
        val draft = draftDao.findByAgentId(agentId) ?: return null
        if (draft.step != OnboardingStep.PHOTOS) return null
        val tenant = tenant()
        expireIfStale(draft)?.let { return PhotoReply(it) }
        val agent = agentService.findWithNeighborhoodsById(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) {
            return PhotoReply(OnboardingCopy.unverified(tenant.partnerCentralUrl))
        }
        val formatter = TenantFormatter(tenant)
        val current = normalized(draft, agent, tenant)
        if (current.step != OnboardingStep.PHOTOS) {
            touch(current)
            return prompt(current, agent, tenant, formatter)?.let { PhotoReply(it) }
        }
        return when (val outcome = photoService.accept(current, photo)) {
            is PhotoOutcome.Accepted -> {
                save(current)
                val acknowledgement = if (outcome.count >= OnboardingRules.MAX_PHOTOS) {
                    OnboardingCopy.photosLimitPrompt()
                } else {
                    OnboardingCopy.photosCountPrompt(outcome.count)
                }
                PhotoReply(acknowledgement, PhotoAcknowledgement(previousMessageId = current.photoAckMessageId))
            }
            PhotoOutcome.Limit -> {
                touch(current)
                if (current.photoAckMessageId != null) {
                    PhotoReply(ChatReply(emptyList()))
                } else {
                    PhotoReply(OnboardingCopy.photosLimitPrompt(), PhotoAcknowledgement(previousMessageId = null))
                }
            }
            PhotoOutcome.Invalid -> {
                touch(current)
                PhotoReply(OnboardingCopy.photosInvalidPrompt())
            }
        }
    }

    /**
     * Records the channel's opaque id of the message acknowledging the agent's current photo batch, written by the
     * adapter after sending the first acknowledgement of a batch; the id is handed back on the next photo to update
     * that message in place. No-op without a draft or while the draft is not at [OnboardingStep.PHOTOS] (the photo
     * step has ended); otherwise saves the reference and refreshes the draft's last activity. Reads the draft in the
     * caller's [TenantContext].
     */
    fun recordPhotoAcknowledgement(agentId: Long, messageId: Long) {
        val draft = draftDao.findByAgentId(agentId) ?: return
        if (draft.step != OnboardingStep.PHOTOS) return
        save(draft.copy(photoAckMessageId = messageId))
    }

    /**
     * Cancels the agent's active draft (the `/cancel` command, its unlisted `/annuler` alias, and the *Annuler*
     * button): an expired draft is discarded with the expired reply; an active one is discarded and explained with its
     * summary; no draft sends no message (an empty [ChatReply]) and changes nothing, and the `/cancel` command answers
     * [nothingToCancel] when no flow had anything to cancel. Never creates a customer, mandate or listing.
     */
    fun cancel(agentId: Long): ChatReply {
        val draft = draftDao.findByAgentId(agentId) ?: return ChatReply(emptyList())
        val tenant = tenant()
        expireIfStale(draft)?.let { return it }
        return cancelDraft(draft)
    }

    /**
     * Answers `/cancel` once the position-capture, photo-upload and onboarding-draft flows have nothing to cancel for
     * the agent: a verified agent gets the idle reply offering *Ajouter un bien*; an unverified agent gets no message,
     * as `/done`'s idle reply does. Reads only the agent's KYC status; never deletes or saves anything.
     */
    fun nothingToCancel(agentId: Long): ChatReply {
        val agent = agentService.findWithNeighborhoodsById(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) return ChatReply(emptyList())
        return OnboardingCopy.nothingToCancel()
    }

    /**
     * Answers `/done` once the photo-upload and position-capture flows have no pending state for the agent: an active
     * `/add` draft keeps it and returns the reminder to finish the current step or send `/cancel`; with no draft a
     * verified agent gets the idle reply offering `/add` and `/photos`; an unverified agent gets no message, as
     * `/cancel` does today. Never deletes or submits anything.
     */
    fun doneCommand(agentId: Long): ChatReply {
        if (draftDao.findByAgentId(agentId) != null) return OnboardingCopy.draftNothingToFinish()
        val agent = agentService.findWithNeighborhoodsById(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) return ChatReply(emptyList())
        return OnboardingCopy.nothingToFinish()
    }

    // --- Photos ---

    private fun onPhotosAction(
        draft: OnboardingDraftEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        val count = draft.id?.let { photoService.count(it) } ?: 0
        if (action == OnboardingActions.SKIP || action == OnboardingActions.CONTINUE) {
            if (action == OnboardingActions.CONTINUE && count < 1) {
                touch(draft)
                return photosPromptReply(draft)
            }
            val saved = save(
                draft.copy(
                    step = OnboardingStep.RECAP,
                    editing = false,
                    changingTransaction = false,
                    photoAckMessageId = null,
                ),
            )
            val recap = recapReply(saved, formatter)
            return if (action == OnboardingActions.SKIP && count == 0) {
                ChatReply.of(ChatMessage(OnboardingCopy.PHOTOS_NONE), *recap.messages.toTypedArray())
            } else {
                recap
            }
        }
        touch(draft)
        return photosPromptReply(draft)
    }

    private fun photosPromptReply(draft: OnboardingDraftEntity): ChatReply {
        val count = draft.id?.let { photoService.count(it) } ?: 0
        return when {
            count <= 0 -> OnboardingCopy.photosPrompt()
            count >= OnboardingRules.MAX_PHOTOS -> OnboardingCopy.photosLimitPrompt()
            else -> OnboardingCopy.photosCountPrompt(count)
        }
    }

    // --- Recap edits ---

    private fun onRecapAction(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        if (action == OnboardingActions.CONFIRM && !draft.editing && !draft.changingTransaction) {
            // Every fallible read happens before the creation transaction commits, so a lookup error keeps the draft.
            val propertyType = draft.propertyType!!
            val neighbourhoodName = draft.neighborhoodId?.let { locationService.findByIdOrNull(it) }?.name.orEmpty()
            val created = creationService.create(agent, tenant, draft.id!!, "TELEGRAM")
            return OnboardingCopy.handoff(
                propertyType,
                neighbourhoodName,
                created.mandate.id!!,
                tenant.partnerCentralUrl,
                draft.listingType,
            )
        }
        if (action == OnboardingActions.MODIFY && !draft.editing) {
            save(draft.copy(editing = false, step = OnboardingStep.EDIT_PICKER))
            return OnboardingCopy.editPickerPrompt(
                draft.listingType,
                OnboardingRules.asksAmenities(draft.listingType, draft.propertyType),
            )
        }
        touch(draft)
        return prompt(draft, agent, tenant, formatter)!!
    }

    private fun onEditPickerAction(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        if (action == OnboardingActions.RECAP) {
            val saved = save(draft.copy(editing = false, step = OnboardingStep.RECAP))
            return recapReply(saved, formatter)
        }
        val edit = OnboardingEdit.entries.firstOrNull { OnboardingActions.edit(it) == action }
        if (edit == null || !allowsEdit(draft, edit)) {
            touch(draft)
            return OnboardingCopy.editPickerPrompt(
                draft.listingType,
                OnboardingRules.asksAmenities(draft.listingType, draft.propertyType),
            )
        }
        return OnboardingCopy.answering(
            startEdit(draft, agent, tenant, formatter, edit),
            OnboardingCopy.editLabel(edit),
        )
    }

    /** Whether [edit] is offered by the picker of the draft's current transaction and type rules. */
    private fun allowsEdit(draft: OnboardingDraftEntity, edit: OnboardingEdit): Boolean {
        val offered = edit in if (draft.listingType == ListingType.SALE) SALE_EDITS else RENTAL_EDITS
        return offered && (edit != OnboardingEdit.AMENITIES ||
            OnboardingRules.asksAmenities(draft.listingType, draft.propertyType))
    }

    private fun startEdit(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        edit: OnboardingEdit,
    ): ChatReply {
        val step = when (edit) {
            OnboardingEdit.TRANSACTION -> {
                save(draft.copy(editing = false, changingTransaction = true, step = OnboardingStep.TRANSACTION))
                return OnboardingCopy.transactionPrompt()
            }
            OnboardingEdit.SALE_PRICE -> OnboardingStep.SALE_PRICE
            OnboardingEdit.TYPE -> OnboardingStep.PROPERTY_CATEGORY
            OnboardingEdit.CITY ->
                if (registeredCity(agent, tenant) != null) OnboardingStep.CITY else OnboardingStep.CITY_LIST
            OnboardingEdit.NEIGHBOURHOOD -> {
                val city = cityOf(draft, tenant) ?: run {
                    touch(draft)
                    return OnboardingCopy.editPickerPrompt(
                        draft.listingType,
                        OnboardingRules.asksAmenities(draft.listingType, draft.propertyType),
                    )
                }
                if (coveredNeighbourhoods(agent, city.id, tenant).isNotEmpty()) {
                    OnboardingStep.NEIGHBOURHOOD_SECTOR
                } else {
                    OnboardingStep.NEIGHBOURHOOD_LIST
                }
            }
            OnboardingEdit.FACTS -> OnboardingStep.FACTS
            OnboardingEdit.AMENITIES -> OnboardingStep.AMENITIES_WATER
            OnboardingEdit.RENT -> OnboardingStep.RENT
            OnboardingEdit.DEPOSIT -> OnboardingStep.DEPOSIT
            OnboardingEdit.ADVANCE -> OnboardingStep.ADVANCE
            OnboardingEdit.LEASE_TERM -> OnboardingStep.LEASE_TERM
            OnboardingEdit.AVAILABILITY -> OnboardingStep.AVAILABILITY
            OnboardingEdit.OWNER -> OnboardingStep.OWNER_FIRST_NAME
            OnboardingEdit.PHOTOS -> OnboardingStep.PHOTOS
        }
        val cleared = if (edit == OnboardingEdit.TYPE) {
            draft.copy(propertyCategory = null, propertyType = null)
        } else {
            draft
        }
        val saved = save(cleared.copy(editing = true, changingTransaction = false, step = step))
        return prompt(saved, agent, tenant, formatter)!!
    }

    private fun finishEdit(
        draft: OnboardingDraftEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        message: String = OnboardingCopy.UPDATED,
    ): ChatReply {
        val saved = save(draft.copy(editing = false, step = OnboardingStep.RECAP))
        val recap = recapReply(saved, formatter)
        return ChatReply.of(ChatMessage(message), *recap.messages.toTypedArray())
    }

    // --- Transaction ---

    private fun onTransactionAction(
        draft: OnboardingDraftEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        val listingType = listOf(ListingType.RENTAL, ListingType.SALE)
            .firstOrNull { OnboardingActions.transaction(it) == action }
            ?: run {
                touch(draft)
                return OnboardingCopy.transactionPrompt()
            }
        val label = OnboardingCopy.transactionLabel(listingType)
        if (!draft.changingTransaction) {
            save(
                draft.copy(
                    listingType = listingType,
                    propertyCategory = null,
                    propertyType = null,
                    step = OnboardingStep.PROPERTY_CATEGORY,
                ),
            )
            return OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), label)
        }
        val cleared = draft.copy(
            listingType = listingType,
            price = null,
            securityDeposit = null,
            advanceRent = null,
            leaseTerm = null,
            availableFrom = null,
            editing = false,
            changingTransaction = true,
        )
        if (!OnboardingRules.typeFits(draft.propertyCategory, draft.propertyType, listingType)) {
            save(cleared.copy(propertyCategory = null, propertyType = null, step = OnboardingStep.PROPERTY_CATEGORY))
            return OnboardingCopy.answering(OnboardingCopy.categoryPrompt(), label)
        }
        return OnboardingCopy.answering(
            if (listingType == ListingType.SALE) {
                save(cleared.copy(step = OnboardingStep.SALE_PRICE))
                OnboardingCopy.salePricePrompt(formatter)
            } else {
                save(cleared.copy(step = OnboardingStep.RENT))
                OnboardingCopy.rentPrompt(formatter)
            },
            label,
        )
    }

    // --- Category and type ---

    private fun onPropertyCategoryAction(
        draft: OnboardingDraftEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        val category = listOf(PropertyCategory.RESIDENTIAL, PropertyCategory.COMMERCIAL)
            .firstOrNull { OnboardingActions.category(it) == action }
            ?: run {
                touch(draft)
                return OnboardingCopy.categoryPrompt()
            }
        save(draft.copy(propertyCategory = category, propertyType = null, step = OnboardingStep.PROPERTY_TYPE))
        return OnboardingCopy.answering(
            OnboardingCopy.typePrompt(category, draft.listingType),
            OnboardingRules.categoryLabel(category),
        )
    }

    private fun onPropertyTypeAction(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        if (action == OnboardingActions.TYPE_BACK) {
            save(draft.copy(propertyCategory = null, propertyType = null, step = OnboardingStep.PROPERTY_CATEGORY))
            return OnboardingCopy.categoryPrompt()
        }
        val type = PropertyType.entries.firstOrNull { OnboardingActions.type(it) == action }
        val category = draft.propertyCategory
        if (type == null || !OnboardingRules.typeFits(category, type, draft.listingType)) {
            touch(draft)
            return category?.let { OnboardingCopy.typePrompt(it, draft.listingType) }
                ?: OnboardingCopy.categoryPrompt()
        }
        return OnboardingCopy.answering(
            selectType(draft, agent, tenant, formatter, type),
            OnboardingRules.typeLabel(type),
        )
    }

    private fun selectType(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        type: PropertyType,
    ): ChatReply {
        if (draft.editing) {
            return finishEdit(draft.copy(propertyType = type), tenant, formatter)
        }
        if (draft.changingTransaction) {
            return if (draft.listingType == ListingType.SALE) {
                save(draft.copy(propertyType = type, step = OnboardingStep.SALE_PRICE))
                OnboardingCopy.salePricePrompt(formatter)
            } else {
                save(draft.copy(propertyType = type, step = OnboardingStep.RENT))
                OnboardingCopy.rentPrompt(formatter)
            }
        }
        val step = if (registeredCity(agent, tenant) != null) OnboardingStep.CITY else OnboardingStep.CITY_LIST
        val saved = save(draft.copy(propertyType = type, step = step))
        return prompt(saved, agent, tenant, formatter)!!
    }

    // --- City ---

    private fun onCityAction(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        if (action == OnboardingActions.CITY_OTHER) {
            val saved = save(draft.copy(step = OnboardingStep.CITY_LIST))
            return OnboardingCopy.answering(
                prompt(saved, agent, tenant, formatter)!!,
                OnboardingCopy.OTHER_CITY_LABEL,
            )
        }
        val registered = registeredCity(agent, tenant)
        val cityId = cityActionId(action)
        if (registered == null || cityId != registered.id) {
            touch(draft)
            return prompt(draft, agent, tenant, formatter)!!
        }
        return OnboardingCopy.answering(
            selectCity(draft, agent, tenant, formatter, registered),
            registered.name,
        )
    }

    private fun onCityListAction(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        val city = validCity(cityActionId(action), tenant)
        if (city == null) {
            touch(draft)
            return prompt(draft, agent, tenant, formatter)!!
        }
        return OnboardingCopy.answering(selectCity(draft, agent, tenant, formatter, city), city.name)
    }

    private fun answerCity(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        text: String,
    ): ChatReply {
        val city = locationService.findCity(text.trim(), tenant.countryCode)
            ?.takeIf { it.type == LocationType.CITY && it.country.equals(tenant.countryCode, ignoreCase = true) }
            ?: return reject(draft, OnboardingCopy.CITY_NO_MATCH)
        return selectCity(draft, agent, tenant, formatter, city)
    }

    private fun selectCity(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        city: LocationEntity,
    ): ChatReply {
        val covered = coveredNeighbourhoods(agent, city.id, tenant)
        val step = if (covered.isNotEmpty()) OnboardingStep.NEIGHBOURHOOD_SECTOR else OnboardingStep.NEIGHBOURHOOD_LIST
        val saved = save(draft.copy(cityId = city.id, neighborhoodId = null, step = step))
        return prompt(saved, agent, tenant, formatter)!!
    }

    // --- Neighbourhood ---

    private fun onNeighbourhoodSectorAction(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply? {
        val city = cityOf(draft, tenant) ?: run {
            touch(draft)
            return null
        }
        if (action == OnboardingActions.NEIGHBOURHOOD_OTHER) {
            val saved = save(draft.copy(step = OnboardingStep.NEIGHBOURHOOD_LIST))
            return prompt(saved, agent, tenant, formatter)?.let {
                OnboardingCopy.answering(it, OnboardingCopy.OTHER_NEIGHBOURHOOD_LABEL)
            }
        }
        val covered = coveredNeighbourhoods(agent, city.id, tenant)
        val coveredNeighbourhood = neighbourhoodActionId(action)?.let { id -> covered.firstOrNull { it.id == id } }
        if (coveredNeighbourhood == null) {
            touch(draft)
            return prompt(draft, agent, tenant, formatter)
        }
        return OnboardingCopy.answering(
            selectNeighbourhood(draft, coveredNeighbourhood.id, tenant, formatter),
            coveredNeighbourhood.name,
        )
    }

    private fun onNeighbourhoodListAction(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply? {
        val city = cityOf(draft, tenant) ?: run {
            touch(draft)
            return null
        }
        val neighbourhoodId = neighbourhoodActionId(action)
        val neighbourhood = neighbourhoodId?.let { locationService.findByIdOrNull(it) }
            ?.takeIf {
                it.type == LocationType.NEIGHBORHOOD &&
                    it.parentId == city.id &&
                    it.country.equals(tenant.countryCode, ignoreCase = true)
            }
        if (neighbourhood == null) {
            touch(draft)
            return prompt(draft, agent, tenant, formatter)
        }
        return OnboardingCopy.answering(
            selectNeighbourhood(draft, neighbourhood.id, tenant, formatter),
            neighbourhood.name,
        )
    }

    private fun answerNeighbourhoodSector(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
    ): ChatReply? {
        val city = cityOf(draft, tenant) ?: run {
            touch(draft)
            return null
        }
        val covered = coveredNeighbourhoods(agent, city.id, tenant)
        touch(draft)
        return OnboardingCopy.neighbourhoodInvalid(city.name, covered)
    }

    private fun searchNeighbourhood(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        text: String,
    ): ChatReply? {
        val city = cityOf(draft, tenant) ?: run {
            touch(draft)
            return null
        }
        val keyword = text.trim()
        if (keyword.isEmpty()) {
            touch(draft)
            return prompt(draft, agent, tenant, formatter)
        }
        val matches = locationService.search(neighbourhoodRequest(city.id, tenant).copy(keyword = keyword))
        if (matches.isEmpty()) return reject(draft, OnboardingCopy.NEIGHBOURHOOD_NO_MATCH)
        touch(draft)
        return OnboardingCopy.neighbourhoodSearchPrompt(city.name, keyword, matches)
    }

    private fun selectNeighbourhood(
        draft: OnboardingDraftEntity,
        neighbourhoodId: Long,
        tenant: TenantEntity,
        formatter: TenantFormatter,
    ): ChatReply {
        val updated = draft.copy(neighborhoodId = neighbourhoodId)
        if (draft.editing) {
            return finishEdit(updated, tenant, formatter)
        }
        save(updated.copy(step = OnboardingStep.FACTS))
        return OnboardingCopy.roomsPrompt()
    }

    // --- Facts and terms ---

    private fun onRoomsAction(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        val skip = action == OnboardingActions.SKIP
        val rooms = OnboardingRules.ROOM_CHOICES.firstOrNull { OnboardingActions.rooms(it) == action }
        if (!skip && rooms == null) {
            touch(draft)
            return prompt(draft, agent, tenant, formatter)!!
        }
        val updated = if (skip) {
            draft.copy(rooms = if (draft.editing) draft.rooms else null)
        } else {
            draft.copy(rooms = rooms)
        }
        save(updated.copy(step = OnboardingStep.FACTS_BATHROOMS))
        return OnboardingCopy.answering(
            OnboardingCopy.bathroomsPrompt(),
            if (skip) OnboardingCopy.SKIP_LABEL else OnboardingRules.roomsLabel(rooms!!),
        )
    }

    private fun onBathroomsAction(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        val skip = action == OnboardingActions.SKIP
        val bathrooms = OnboardingRules.BATHROOM_CHOICES.firstOrNull { OnboardingActions.bathrooms(it) == action }
        if (!skip && bathrooms == null) {
            touch(draft)
            return prompt(draft, agent, tenant, formatter)!!
        }
        val updated = if (skip) {
            draft.copy(bathrooms = if (draft.editing) draft.bathrooms else null)
        } else {
            draft.copy(bathrooms = bathrooms)
        }
        save(updated.copy(step = OnboardingStep.FACTS_AREA))
        return OnboardingCopy.answering(
            OnboardingCopy.areaPrompt(),
            if (skip) OnboardingCopy.SKIP_LABEL else bathrooms!!.toString(),
        )
    }

    private fun onAreaAction(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        if (action != OnboardingActions.SKIP) {
            touch(draft)
            return prompt(draft, agent, tenant, formatter)!!
        }
        val updated = draft.copy(area = if (draft.editing) draft.area else null)
        return OnboardingCopy.answering(afterFacts(updated, tenant, formatter), OnboardingCopy.SKIP_LABEL)
    }

    private fun answerArea(
        draft: OnboardingDraftEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        text: String,
    ): ChatReply {
        val area = OnboardingAreaParser.parse(text)
            ?: return reject(draft, OnboardingCopy.AREA_INVALID)
        return afterFacts(draft.copy(area = area), tenant, formatter)
    }

    /**
     * Moves on after the key facts: *Meublé ?* when [OnboardingRules.asksFurniture] holds, otherwise the amenities or
     * the price; while editing, a type that does not ask the furnishing question finishes the key-facts edit instead.
     */
    private fun afterFacts(
        draft: OnboardingDraftEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
    ): ChatReply = when {
        OnboardingRules.asksFurniture(draft.propertyCategory, draft.propertyType) -> {
            save(draft.copy(step = OnboardingStep.FURNITURE))
            OnboardingCopy.furniturePrompt()
        }
        draft.editing -> finishEdit(draft, tenant, formatter, OnboardingCopy.FACTS_UPDATED)
        else -> amenitiesOrPrice(draft, formatter)
    }

    // --- Furnishing and amenities ---

    private fun onFurnitureAction(
        draft: OnboardingDraftEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        val skip = action == OnboardingActions.SKIP
        val type = OnboardingRules.FURNITURE_CHOICES.firstOrNull { OnboardingActions.furniture(it) == action }
        if (!skip && type == null) {
            touch(draft)
            return OnboardingCopy.furniturePrompt()
        }
        val updated = when {
            skip -> draft.copy(furnitureType = if (draft.editing) draft.furnitureType else null)
            else -> draft.copy(furnitureType = type)
        }
        val label = if (skip) OnboardingCopy.SKIP_LABEL else OnboardingRules.furnitureLabel(type!!)
        val next = if (draft.editing) {
            finishEdit(updated, tenant, formatter, OnboardingCopy.FACTS_UPDATED)
        } else {
            amenitiesOrPrice(updated, formatter)
        }
        return OnboardingCopy.answering(next, label)
    }

    /**
     * Handles a water or electricity action: an amenity tap of the step's [group] flips it and returns the prompt
     * re-rendered in place from the saved draft; *Valider* or *Passer* keeps the ticks and moves on with the selected
     * labels; any other action is stale and re-sends the current prompt.
     */
    private fun onToggleAction(
        draft: OnboardingDraftEntity,
        group: OnboardingAmenity.Group,
        action: String,
    ): ChatReply {
        val amenity = amenityOf(action)?.takeIf { it.group == group }
        if (amenity != null) {
            val saved = save(amenity.set(draft, !amenity.isSet(draft)))
            return ChatReply(
                messages = OnboardingCopy.amenitiesPrompt(group, saved).messages,
                inPlace = true,
            )
        }
        if (action == OnboardingActions.VALIDATE || action == OnboardingActions.SKIP) {
            val nextGroup = if (group == OnboardingAmenity.Group.WATER) {
                OnboardingAmenity.Group.ELECTRICITY
            } else {
                OnboardingAmenity.Group.ACCESS
            }
            val nextStep = if (nextGroup == OnboardingAmenity.Group.ELECTRICITY) {
                OnboardingStep.AMENITIES_ELECTRICITY
            } else {
                OnboardingStep.AMENITIES_ACCESS
            }
            val saved = save(draft.copy(step = nextStep))
            return OnboardingCopy.answering(
                OnboardingCopy.amenitiesPrompt(nextGroup, saved),
                OnboardingCopy.selectedLabels(group, saved),
            )
        }
        touch(draft)
        return OnboardingCopy.amenitiesPrompt(group, draft)
    }

    /**
     * Handles an access action: an access tap sets that choice and clears the other two, *Passer* clears all three
     * (keeping the current one while editing); then the price, or the recap while editing, with the tapped label or
     * *Passer* as answer line. Any other action is stale and re-sends the prompt.
     */
    private fun onAccessAction(
        draft: OnboardingDraftEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        val skip = action == OnboardingActions.SKIP
        val chosen = amenityOf(action)?.takeIf { it.group == OnboardingAmenity.Group.ACCESS }
        if (!skip && chosen == null) {
            touch(draft)
            return OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, draft)
        }
        val updated = when {
            skip && draft.editing -> draft
            skip -> OnboardingAmenity.of(OnboardingAmenity.Group.ACCESS).fold(draft) { d, a -> a.set(d, false) }
            else -> OnboardingAmenity.of(OnboardingAmenity.Group.ACCESS).fold(draft) { d, a -> a.set(d, a == chosen) }
        }
        val label = if (skip) OnboardingCopy.SKIP_LABEL else chosen!!.label
        val next = if (draft.editing) {
            finishEdit(updated, tenant, formatter, OnboardingCopy.AMENITIES_UPDATED)
        } else {
            askPrice(updated, formatter)
        }
        return OnboardingCopy.answering(next, label)
    }

    private fun amenityOf(action: String): OnboardingAmenity? {
        val key = action.takeIf { it.startsWith("amenity:") }?.removePrefix("amenity:") ?: return null
        return OnboardingAmenity.byKey(key)
    }

    /** Moves on from *Meublé ?* or the key facts: the water question when [OnboardingRules.asksAmenities] holds, else the price. */
    private fun amenitiesOrPrice(draft: OnboardingDraftEntity, formatter: TenantFormatter): ChatReply =
        if (OnboardingRules.asksAmenities(draft.listingType, draft.propertyType)) {
            val saved = save(draft.copy(step = OnboardingStep.AMENITIES_WATER))
            OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, saved)
        } else {
            askPrice(draft, formatter)
        }

    /** Saves [draft] at the price question of its transaction and returns that prompt. */
    private fun askPrice(draft: OnboardingDraftEntity, formatter: TenantFormatter): ChatReply =
        if (draft.listingType == ListingType.SALE) {
            save(draft.copy(step = OnboardingStep.SALE_PRICE))
            OnboardingCopy.salePricePrompt(formatter)
        } else {
            save(draft.copy(step = OnboardingStep.RENT))
            OnboardingCopy.rentPrompt(formatter)
        }

    private fun answerSalePrice(
        draft: OnboardingDraftEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        text: String,
    ): ChatReply = when (val result = OnboardingPriceParser.parseSalePrice(text, tenant, formatter)) {
        is AnswerResult.Invalid -> reject(draft, result.message)
        is AnswerResult.Valid -> {
            val updated = draft.copy(price = result.value)
            when {
                draft.editing -> finishEdit(updated, tenant, formatter, OnboardingCopy.SALE_PRICE_UPDATED)
                draft.changingTransaction -> {
                    val saved = save(
                        updated.copy(
                            step = OnboardingStep.RECAP,
                            editing = false,
                            changingTransaction = false,
                        ),
                    )
                    recapReply(saved, formatter)
                }
                else -> {
                    save(updated.copy(step = OnboardingStep.OWNER_FIRST_NAME))
                    ChatReply.one(OnboardingCopy.ownerFirstNamePrompt(formatter))
                }
            }
        }
    }

    private fun answerRent(
        draft: OnboardingDraftEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        text: String,
    ): ChatReply = when (val result = OnboardingPriceParser.parseRent(text, tenant, formatter)) {
        is AnswerResult.Invalid -> reject(draft, result.message)
        is AnswerResult.Valid -> {
            val updated = draft.copy(price = result.value)
            if (draft.editing) {
                finishEdit(updated, tenant, formatter, OnboardingCopy.RENT_UPDATED)
            } else {
                save(updated.copy(step = OnboardingStep.DEPOSIT))
                OnboardingCopy.depositPrompt()
            }
        }
    }

    private fun answerDeposit(
        draft: OnboardingDraftEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        text: String,
    ): ChatReply {
        val months = OnboardingRules.parseMonths(text)
        if (months == null || months !in 0..OnboardingRules.MAX_MONTHS) {
            return reject(draft, OnboardingCopy.MONTHS_INVALID)
        }
        val updated = draft.copy(securityDeposit = months.takeIf { it > 0 })
        if (draft.editing) {
            return finishEdit(updated, tenant, formatter)
        }
        save(updated.copy(step = OnboardingStep.ADVANCE))
        return OnboardingCopy.advancePrompt()
    }

    private fun answerAdvance(
        draft: OnboardingDraftEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        text: String,
    ): ChatReply {
        val months = OnboardingRules.parseMonths(text)
        if (months == null || months !in 0..OnboardingRules.MAX_MONTHS) {
            return reject(draft, OnboardingCopy.MONTHS_INVALID)
        }
        val updated = draft.copy(advanceRent = months.takeIf { it > 0 })
        if (draft.editing) {
            return finishEdit(updated, tenant, formatter)
        }
        save(updated.copy(step = OnboardingStep.LEASE_TERM))
        return OnboardingCopy.leaseTermPrompt()
    }

    private fun answerLeaseTerm(
        draft: OnboardingDraftEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        text: String,
    ): ChatReply {
        val months = OnboardingRules.parseMonths(text)
        if (months == null || months !in OnboardingRules.MIN_LEASE_MONTHS..OnboardingRules.MAX_LEASE_MONTHS) {
            return reject(draft, OnboardingCopy.LEASE_TERM_INVALID)
        }
        val updated = draft.copy(leaseTerm = months)
        if (draft.editing) {
            return finishEdit(updated, tenant, formatter)
        }
        save(updated.copy(step = OnboardingStep.AVAILABILITY))
        return OnboardingCopy.availabilityPrompt()
    }

    // --- Availability ---

    private fun onAvailabilityAction(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        action: String,
    ): ChatReply {
        val choice = AvailabilityChoice.entries.firstOrNull { OnboardingActions.availability(it) == action }
            ?: run {
                touch(draft)
                return prompt(draft, agent, tenant, formatter)!!
            }
        val label = OnboardingCopy.availabilityLabel(choice)
        if (choice == AvailabilityChoice.OTHER) {
            save(draft.copy(step = OnboardingStep.AVAILABILITY_DATE))
            return OnboardingCopy.answering(OnboardingCopy.availabilityDatePrompt(), label)
        }
        val date = OnboardingAvailability.choice(choice, OnboardingAvailability.today(tenant, clock))!!
        if (draft.editing) {
            return OnboardingCopy.answering(
                finishEdit(draft.copy(availableFrom = date), tenant, formatter),
                label,
            )
        }
        val updated = draft.copy(availableFrom = date)
        if (draft.changingTransaction) {
            val saved = save(
                updated.copy(step = OnboardingStep.RECAP, editing = false, changingTransaction = false),
            )
            return OnboardingCopy.answering(recapReply(saved, formatter), label)
        }
        save(updated.copy(step = OnboardingStep.OWNER_FIRST_NAME))
        return OnboardingCopy.answering(
            ChatReply.one(OnboardingCopy.ownerFirstNamePrompt(formatter, date)),
            label,
        )
    }

    private fun answerAvailabilityDate(
        draft: OnboardingDraftEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        text: String,
    ): ChatReply {
        val today = OnboardingAvailability.today(tenant, clock)
        return when (val result = OnboardingAvailability.parseDate(text, tenant, today, formatter)) {
            is DateResult.Invalid -> reject(draft, result.message)
            is DateResult.Valid -> {
                val updated = draft.copy(availableFrom = result.value)
                when {
                    draft.editing -> finishEdit(updated, tenant, formatter)
                    draft.changingTransaction -> {
                        val saved = save(
                            updated.copy(step = OnboardingStep.RECAP, editing = false, changingTransaction = false),
                        )
                        recapReply(saved, formatter)
                    }
                    else -> {
                        save(updated.copy(step = OnboardingStep.OWNER_FIRST_NAME))
                        ChatReply.one(OnboardingCopy.ownerFirstNamePrompt(formatter, result.value))
                    }
                }
            }
        }
    }

    // --- Owner ---

    private fun answerOwnerFirstName(draft: OnboardingDraftEntity, text: String): ChatReply =
        when (val result = OnboardingRules.cleanName(text, OnboardingCopy.FIRST_NAME_LABEL)) {
            is AnswerResult.Invalid -> reject(draft, result.message)
            is AnswerResult.Valid -> {
                save(draft.copy(ownerFirstName = result.value, step = OnboardingStep.OWNER_LAST_NAME))
                ChatReply.one(OnboardingCopy.ownerLastNamePrompt())
            }
        }

    private fun answerOwnerLastName(draft: OnboardingDraftEntity, text: String): ChatReply =
        when (val result = OnboardingRules.cleanName(text, OnboardingCopy.LAST_NAME_LABEL)) {
            is AnswerResult.Invalid -> reject(draft, result.message)
            is AnswerResult.Valid -> {
                save(draft.copy(ownerLastName = result.value, step = OnboardingStep.OWNER_EMAIL))
                ChatReply.one(OnboardingCopy.ownerEmailPrompt())
            }
        }

    private fun answerOwnerEmail(
        draft: OnboardingDraftEntity,
        formatter: TenantFormatter,
        text: String,
    ): ChatReply = when (val result = OnboardingRules.cleanEmail(text)) {
        is AnswerResult.Invalid -> reject(draft, result.message)
        is AnswerResult.Valid -> {
            save(draft.copy(ownerEmail = result.value, step = OnboardingStep.OWNER_WHATSAPP))
            ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(formatter))
        }
    }

    private fun answerOwnerWhatsapp(
        draft: OnboardingDraftEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
        text: String,
    ): ChatReply = when (val result = OnboardingRules.cleanWhatsapp(text, tenant)) {
        is AnswerResult.Invalid -> reject(draft, result.message)
        is AnswerResult.Valid -> {
            val updated = draft.copy(ownerWhatsapp = result.value)
            if (draft.editing) {
                finishEdit(updated, tenant, formatter)
            } else {
                save(updated.copy(step = OnboardingStep.PHOTOS))
                OnboardingCopy.photosPrompt()
            }
        }
    }

    // --- Prompts ---

    private fun prompt(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
    ): ChatReply? = when (draft.step) {
        OnboardingStep.TRANSACTION -> OnboardingCopy.transactionPrompt()
        OnboardingStep.PROPERTY_CATEGORY -> OnboardingCopy.categoryPrompt()
        OnboardingStep.PROPERTY_TYPE ->
            draft.propertyCategory?.let { OnboardingCopy.typePrompt(it, draft.listingType) }
                ?: OnboardingCopy.categoryPrompt()
        OnboardingStep.CITY ->
            registeredCity(agent, tenant)?.let { OnboardingCopy.cityPrompt(it.id, it.name) } ?: cityListReply(tenant)
        OnboardingStep.CITY_LIST -> cityListReply(tenant)
        OnboardingStep.NEIGHBOURHOOD_SECTOR, OnboardingStep.NEIGHBOURHOOD_LIST ->
            cityOf(draft, tenant)?.let { city ->
                val covered = coveredNeighbourhoods(agent, city.id, tenant)
                if (draft.step == OnboardingStep.NEIGHBOURHOOD_SECTOR && covered.isNotEmpty()) {
                    OnboardingCopy.neighbourhoodSectorPrompt(city.name, covered)
                } else {
                    neighbourhoodListReply(city, tenant, reachedViaOther = covered.isNotEmpty())
                }
            }
        OnboardingStep.FACTS -> OnboardingCopy.roomsPrompt()
        OnboardingStep.FACTS_BATHROOMS -> OnboardingCopy.bathroomsPrompt()
        OnboardingStep.FACTS_AREA -> OnboardingCopy.areaPrompt()
        OnboardingStep.SALE_PRICE ->
            if (draft.editing) {
                OnboardingCopy.salePricePrompt(formatter, draft.price!!)
            } else {
                OnboardingCopy.salePricePrompt(formatter)
            }
        OnboardingStep.RENT ->
            if (draft.editing) {
                OnboardingCopy.editRentPrompt(draft.price!!, formatter)
            } else {
                OnboardingCopy.rentPrompt(formatter)
            }
        OnboardingStep.DEPOSIT -> OnboardingCopy.depositPrompt()
        OnboardingStep.ADVANCE -> OnboardingCopy.advancePrompt()
        OnboardingStep.LEASE_TERM -> OnboardingCopy.leaseTermPrompt()
        OnboardingStep.AVAILABILITY -> OnboardingCopy.availabilityPrompt()
        OnboardingStep.AVAILABILITY_DATE -> OnboardingCopy.availabilityDatePrompt()
        OnboardingStep.OWNER_FIRST_NAME ->
            ChatReply.one(
                OnboardingCopy.ownerFirstNamePrompt(
                    formatter,
                    draft.availableFrom.takeUnless { draft.editing },
                ),
            )
        OnboardingStep.OWNER_LAST_NAME -> ChatReply.one(OnboardingCopy.ownerLastNamePrompt())
        OnboardingStep.OWNER_EMAIL -> ChatReply.one(OnboardingCopy.ownerEmailPrompt())
        OnboardingStep.OWNER_WHATSAPP -> ChatReply.one(OnboardingCopy.ownerWhatsappPrompt(formatter))
        OnboardingStep.PHOTOS -> photosPromptReply(draft)
        OnboardingStep.RECAP -> recapReply(draft, formatter)
        OnboardingStep.EDIT_PICKER -> OnboardingCopy.editPickerPrompt(
            draft.listingType,
            OnboardingRules.asksAmenities(draft.listingType, draft.propertyType),
        )
        OnboardingStep.FURNITURE -> OnboardingCopy.furniturePrompt()
        OnboardingStep.AMENITIES_WATER -> OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.WATER, draft)
        OnboardingStep.AMENITIES_ELECTRICITY ->
            OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ELECTRICITY, draft)
        OnboardingStep.AMENITIES_ACCESS -> OnboardingCopy.amenitiesPrompt(OnboardingAmenity.Group.ACCESS, draft)
        OnboardingStep.UNKNOWN -> null
    }

    private fun recapReply(draft: OnboardingDraftEntity, formatter: TenantFormatter): ChatReply {
        val cityName = draft.cityId?.let { locationService.findByIdOrNull(it) }?.name.orEmpty()
        val neighbourhoodName = draft.neighborhoodId?.let { locationService.findByIdOrNull(it) }?.name.orEmpty()
        val photoCount = draft.id?.let { photoService.count(it) } ?: 0
        return OnboardingCopy.recap(draft, cityName, neighbourhoodName, formatter, photoCount)
    }

    /** The reply after a failed confirmation: the draft is kept and *Réessayer* retries the confirmation. */
    fun confirmFailed(): ChatReply = OnboardingCopy.confirmFailed()

    /** The reply after a transient non-confirmation failure: *Réessayer* re-prompts the current question. */
    fun unavailable(): ChatReply = OnboardingCopy.unavailable()

    private fun cityListReply(tenant: TenantEntity): ChatReply {
        val cities = locationService.search(
            SearchLocationRequest(
                country = tenant.countryCode,
                types = listOf(LocationType.CITY),
                limit = OnboardingRules.LIST_LIMIT,
            ),
        )
        return OnboardingCopy.cityListPrompt(cities)
    }

    private fun neighbourhoodListReply(city: LocationEntity, tenant: TenantEntity, reachedViaOther: Boolean): ChatReply {
        val neighbourhoods = locationService.search(neighbourhoodRequest(city.id, tenant))
        val total = locationService.count(
            SearchLocationRequest(
                parentId = city.id,
                types = listOf(LocationType.NEIGHBORHOOD),
                country = tenant.countryCode,
            ),
        )
        return if (reachedViaOther) {
            OnboardingCopy.neighbourhoodOtherPrompt(city.name, total, neighbourhoods)
        } else {
            OnboardingCopy.neighbourhoodCityPrompt(city.name, total, neighbourhoods)
        }
    }

    private fun neighbourhoodRequest(cityId: Long, tenant: TenantEntity): SearchLocationRequest =
        SearchLocationRequest(
            parentId = cityId,
            types = listOf(LocationType.NEIGHBORHOOD),
            country = tenant.countryCode,
            limit = OnboardingRules.LIST_LIMIT,
        )

    // --- Lookups and helpers ---

    /**
     * Aligns a draft whose expected step or saved answers can no longer be offered: a stored removed step reading as
     * [OnboardingStep.UNKNOWN], a draft without a valid category before the type question and a draft beyond the
     * type question whose saved type is missing or does not fit its saved category for its transaction return to
     * [OnboardingStep.PROPERTY_CATEGORY] with category and type cleared while their other answers stay; a draft at
     * [OnboardingStep.PROPERTY_CATEGORY] drops a stale category or type; a city or sector that vanished falls back
     * to the list question. The corrected draft is saved.
     */
    private fun normalized(draft: OnboardingDraftEntity, agent: AgentEntity, tenant: TenantEntity): OnboardingDraftEntity {
        val category = draft.propertyCategory
            ?.takeIf { it == PropertyCategory.RESIDENTIAL || it == PropertyCategory.COMMERCIAL }
        val fixed = when (draft.step) {
            OnboardingStep.UNKNOWN -> draft.copy(
                step = OnboardingStep.PROPERTY_CATEGORY,
                propertyCategory = null,
                propertyType = null,
            )
            OnboardingStep.PROPERTY_CATEGORY -> draft.copy(propertyCategory = null, propertyType = null)
            OnboardingStep.PROPERTY_TYPE ->
                if (category == null) {
                    draft.copy(
                        step = OnboardingStep.PROPERTY_CATEGORY,
                        propertyCategory = null,
                        propertyType = null,
                    )
                } else {
                    draft.copy(propertyCategory = category)
                }
            OnboardingStep.TRANSACTION -> draft
            else ->
                if (!OnboardingRules.typeFits(category, draft.propertyType, draft.listingType)) {
                    draft.copy(
                        step = OnboardingStep.PROPERTY_CATEGORY,
                        propertyCategory = null,
                        propertyType = null,
                    )
                } else {
                    draft
                }
        }
        val step = when (fixed.step) {
            OnboardingStep.CITY ->
                if (registeredCity(agent, tenant) == null) OnboardingStep.CITY_LIST else fixed.step
            OnboardingStep.NEIGHBOURHOOD_SECTOR -> {
                val city = cityOf(fixed, tenant)
                if (city != null && coveredNeighbourhoods(agent, city.id, tenant).isEmpty()) {
                    OnboardingStep.NEIGHBOURHOOD_LIST
                } else {
                    fixed.step
                }
            }
            else -> fixed.step
        }
        val result = if (step == fixed.step) fixed else fixed.copy(step = step)
        return if (result == draft) draft else save(result)
    }

    private fun registeredCity(agent: AgentEntity, tenant: TenantEntity): LocationEntity? =
        validCity(agent.cityId, tenant)

    private fun cityOf(draft: OnboardingDraftEntity, tenant: TenantEntity): LocationEntity? =
        validCity(draft.cityId, tenant)

    private fun validCity(id: Long?, tenant: TenantEntity): LocationEntity? {
        val location = id?.let { locationService.findByIdOrNull(it) } ?: return null
        if (location.type != LocationType.CITY) return null
        if (!location.country.equals(tenant.countryCode, ignoreCase = true)) return null
        return location
    }

    private fun coveredNeighbourhoods(
        agent: AgentEntity,
        cityId: Long,
        tenant: TenantEntity,
    ): List<LocationEntity> = agent.neighborhoodIds
        .distinct()
        .mapNotNull { locationService.findByIdOrNull(it) }
        .filter {
            it.type == LocationType.NEIGHBORHOOD &&
                it.parentId == cityId &&
                it.country.equals(tenant.countryCode, ignoreCase = true)
        }

    private fun cityActionId(action: String): Long? =
        action.takeIf { it.startsWith("city:") }?.removePrefix("city:")?.toLongOrNull()

    private fun neighbourhoodActionId(action: String): Long? =
        action.takeIf { it.startsWith("neighbourhood:") }?.removePrefix("neighbourhood:")?.toLongOrNull()

    private fun save(draft: OnboardingDraftEntity): OnboardingDraftEntity =
        draftDao.save(draft.copy(modifiedAt = Date(clock.millis())))

    /** Refreshes the active draft's last-activity time without changing its answers or step. */
    private fun touch(draft: OnboardingDraftEntity): OnboardingDraftEntity = save(draft)

    /** Rejects [message] and refreshes the active draft's last activity; nothing else is saved. */
    private fun reject(draft: OnboardingDraftEntity, message: String): ChatReply {
        touch(draft)
        return ChatReply.one(ChatMessage(message))
    }

    /**
     * Discards [draft] when it is expired under the configured cutoff (strictly before it) and returns the expired
     * reply with *Ajouter un bien*; null while the draft is still active.
     */
    private fun expireIfStale(draft: OnboardingDraftEntity): ChatReply? {
        val now = Date(clock.millis())
        if (!policy.isExpired(draft, now)) return null
        discardService.discard(draft.id!!)
        return ChatReply.one(
            ChatMessage(
                OnboardingCopy.expired(),
                listOf(ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)),
            ),
        )
    }

    /** The short draft summary (`Transaction · Type de bien · Ville — Quartier`), resolving place names. */
    private fun summary(draft: OnboardingDraftEntity): String {
        val cityName = draft.cityId?.let { locationService.findByIdOrNull(it) }?.name
        val neighbourhoodName = draft.neighborhoodId?.let { locationService.findByIdOrNull(it) }?.name
        return OnboardingDraftSummary.describe(draft, cityName, neighbourhoodName)
    }

    /** The draft-exists reply with *Reprendre* and *Recommencer*; [draft] is left unchanged apart from its touch. */
    private fun draftExistsReply(draft: OnboardingDraftEntity): ChatReply = ChatReply.one(
        OnboardingCopy.draftExistsPrompt(summary(draft), OnboardingDraftSummary.stepNumber(draft.step)),
    )

    /** Discards the draft and explains what was discarded, with *Ajouter un bien*. Never creates anything. */
    private fun cancelDraft(draft: OnboardingDraftEntity): ChatReply {
        val summary = summary(draft)
        discardService.discard(draft.id!!)
        return ChatReply.one(
            ChatMessage(
                OnboardingCopy.cancelled(summary),
                listOf(ChatButton(OnboardingCopy.AJOUTER_UN_BIEN, action = OnboardingActions.START)),
            ),
        )
    }

    /** Discards the old draft and its photos, then starts a fresh draft at the transaction step (no intro). */
    private fun restart(agentId: Long, draft: OnboardingDraftEntity): ChatReply {
        discardService.discard(draft.id!!)
        val now = Date(clock.millis())
        draftDao.save(
            OnboardingDraftEntity(
                agentId = agentId,
                step = OnboardingStep.TRANSACTION,
                listingType = ListingType.RENTAL,
                createdAt = now,
                modifiedAt = now,
            ),
        )
        return ChatReply.of(
            ChatMessage(OnboardingCopy.draftDiscarded()),
            OnboardingCopy.transactionPrompt().messages.single(),
        )
    }

    /** The current step's prompt (including photos count, recap and edit picker) without changing the draft. */
    private fun currentPrompt(
        draft: OnboardingDraftEntity,
        agent: AgentEntity,
        tenant: TenantEntity,
    ): ChatReply = prompt(draft, agent, tenant, TenantFormatter(tenant)) ?: OnboardingCopy.transactionPrompt()

    /** Prepends `Reprenons : … .` to the first message after its progress meta, keeping its buttons and later messages. */
    private fun withResumed(reply: ChatReply, summary: String): ChatReply {
        val resumed = OnboardingCopy.resumed(summary)
        val first = reply.messages.firstOrNull() ?: return reply
        val parts = first.text.split("\n", limit = 2)
        val hasMeta = parts.first().startsWith("Étape ") || parts.first() == OnboardingCopy.RECAP_META
        val text = when {
            hasMeta && parts.size == 2 -> "${parts[0]}\n$resumed\n${parts[1]}"
            hasMeta -> "${parts[0]}\n$resumed"
            else -> "$resumed\n${first.text}"
        }
        val shift = resumed.length + 1
        val emphasis = first.emphasis.map { ChatSpan(it.start + shift, it.end + shift) }
        return reply.copy(
            messages = listOf(first.copy(text = text, emphasis = emphasis)) + reply.messages.drop(1),
        )
    }

    private fun tenant(): TenantEntity {
        val tenantId = TenantContext.get() ?: throw IllegalStateException("No tenant in context")
        return tenantService.findById(tenantId)
    }

    companion object {
        private val SALE_EDITS = setOf(
            OnboardingEdit.TRANSACTION,
            OnboardingEdit.TYPE,
            OnboardingEdit.CITY,
            OnboardingEdit.NEIGHBOURHOOD,
            OnboardingEdit.FACTS,
            OnboardingEdit.AMENITIES,
            OnboardingEdit.SALE_PRICE,
            OnboardingEdit.OWNER,
            OnboardingEdit.PHOTOS,
        )
        private val RENTAL_EDITS = setOf(
            OnboardingEdit.TRANSACTION,
            OnboardingEdit.TYPE,
            OnboardingEdit.CITY,
            OnboardingEdit.NEIGHBOURHOOD,
            OnboardingEdit.FACTS,
            OnboardingEdit.AMENITIES,
            OnboardingEdit.RENT,
            OnboardingEdit.DEPOSIT,
            OnboardingEdit.ADVANCE,
            OnboardingEdit.LEASE_TERM,
            OnboardingEdit.AVAILABILITY,
            OnboardingEdit.OWNER,
            OnboardingEdit.PHOTOS,
        )
    }
}
