package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.dao.ListingRepository
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.listing.server.service.verifier.ListingVerifierGeoLocalization
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatCapabilities
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.dao.PositionSelectionRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPolicy
import com.wutsi.ndopify.onboarding.server.domain.PositionSelectionEntity
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * The channel-neutral later position-capture flow of one linked agent: `/position` (or the bot-menu action) lists the
 * agent's DRAFT listings whose mandate has not ended in ascending id order, labelled with the short choice label
 * (mandate number, compact price, owner's first name and neighbourhood); choosing one binds the agent's single
 * pending selection and asks for a location pin (or warns it replaces the recorded position). The chooser buttons and
 * sole-listing body use the shared [DraftListingIdentity]: the sole body, pin request, replacement notice and
 * confirmations keep the full identity and written position status. A pin saves or replaces that draft listing's GPS
 * coordinates through [ListingService.updatePositionForAgent], clears the selection and confirms, adding the
 * outside-neighbourhood notice from [ListingVerifierGeoLocalization.isOutsideNeighborhood]; a pin whose selected
 * listing's mandate has ended stores nothing, clears the selection and answers with the mandate-ended copy. An
 * unsolicited pin attaches to nothing; a save failure keeps the selection retryable; a selection that expired under
 * the shared [OnboardingDraftPolicy] system-wide window (on `/position`, an action, a pin or `/cancel`) is discarded lazily with
 * the expired copy; cancel, `/cancel` (or its unlisted `/annuler` alias), unsupported channels and unverified agents
 * follow the approved copy. No listing is offered or written outside the agent's still-DRAFT own listings whose
 * mandate has not ended in the current tenant.
 *
 * The tenant comes from [TenantContext] (the caller sets it). The service imports no Telegram type; the adapter maps
 * the semantic [OnboardingActions] values and [ChatCapabilities]. Exact coordinates, owner data, listing labels,
 * message text and chat ids are never logged: failures log ids and outcome only.
 */
@Service
class PositionCaptureService(
    private val selectionDao: PositionSelectionRepository,
    private val listingDao: ListingRepository,
    private val listingService: ListingService,
    private val agentService: AgentService,
    private val tenantService: TenantService,
    private val identity: DraftListingIdentity,
    private val geoLocalization: ListingVerifierGeoLocalization,
    private val policy: OnboardingDraftPolicy,
    private val clock: Clock,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(PositionCaptureService::class.java)
        private const val PARTNER_CENTRAL_POSITION_PATH = "/listing/position"
    }

    /**
     * Starts the position-capture chooser for [agentId]: refuses an unverified party with the identity-check copy and
     * an unsupported channel with the unsupported copy; an expired pending selection is discarded and answered with the
     * expired copy; an active pending selection is touched; otherwise lists the agent's DRAFT listings whose mandate
     * has not ended (a sole one offered directly, none answered with the Partner Central fallback when the tenant
     * has a URL). Creates no selection and modifies no listing.
     */
    fun start(agentId: Long, capabilities: ChatCapabilities): ChatReply {
        val (agent, tenant) = load(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) {
            return OnboardingCopy.unverified(tenant.partnerCentralUrl)
        }
        if (!capabilities.supportsLocationPin) {
            return unsupported(tenant)
        }
        selectionDao.findByAgentId(agentId)?.let { selection ->
            if (expire(selection)) return expiredReply()
            selectionDao.save(selection.copy(modifiedAt = Date(clock.millis())))
        }
        val listings = listingDao.findByAgentIdAndStatus(agentId, ListingStatus.DRAFT)
            .filter { it.isOpenDraftOf(agentId) }
            .sortedBy { it.id ?: Long.MAX_VALUE }
        if (listings.isEmpty()) {
            return ChatReply.one(ChatMessage(OnboardingCopy.POSITION_EMPTY, partnerCentralButton(tenant)))
        }
        if (listings.size == 1) {
            val listing = listings.single()
            val labels = identity.labels(listing, tenant)
            val hasPosition = hasPosition(listing)
            return ChatReply.one(
                ChatMessage(
                    OnboardingCopy.positionSoleMessage(labels.identity, hasPosition),
                    listOf(
                        ChatButton(
                            labels.choiceLabel,
                            action = OnboardingActions.positionListing(listing.id!!),
                        ),
                        ChatButton(OnboardingCopy.ANNULER, action = OnboardingActions.POSITION_CANCEL),
                    ),
                ),
            )
        }
        val choices = listings.map { listing ->
            val labels = identity.labels(listing, tenant)
            ChatButton(labels.choiceLabel, action = OnboardingActions.positionListing(listing.id!!))
        }
        return ChatReply.one(
            ChatMessage(
                OnboardingCopy.positionChooserMessage(),
                choices + ChatButton(OnboardingCopy.ANNULER, action = OnboardingActions.POSITION_CANCEL),
            ),
        )
    }

    /**
     * Handles a position-capture button action for [agentId]: `POSITION` restarts the chooser, `POSITION_CANCEL`
     * discards an active selection and confirms the cancellation (even without one), and `position-listing:<id>`
     * binds the selection to the agent's own still-DRAFT listing whose mandate has not ended and asks for the pin (or
     * replacement warning). Returns null without changing anything for a non-position, unparseable, forged, foreign,
     * non-draft or ended-mandate action; an unverified agent changes nothing. An expired selection is discarded and
     * answered with the expired copy for any position action.
     */
    fun onAction(agentId: Long, action: String, capabilities: ChatCapabilities): ChatReply? {
        if (!OnboardingActions.isPosition(action)) return null
        val (agent, tenant) = load(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) return null
        val selection = selectionDao.findByAgentId(agentId)
        if (selection != null && expire(selection)) {
            return expiredReply()
        }
        return when {
            action == OnboardingActions.POSITION -> start(agentId, capabilities)
            action == OnboardingActions.POSITION_CANCEL -> {
                selection?.let { selectionDao.delete(it) }
                cancelledReply()
            }
            else -> {
                val listingId = OnboardingActions.parsePositionListing(action) ?: return null
                val listing = listingDao.findById(listingId).orElse(null)
                    ?.takeIf { it.isOpenDraftOf(agentId) }
                    ?: return null
                val timestamp = Date(clock.millis())
                if (selection == null) {
                    selectionDao.save(
                        PositionSelectionEntity(
                            agentId = agentId,
                            listingId = listingId,
                            createdAt = timestamp,
                            modifiedAt = timestamp,
                        ),
                    )
                } else {
                    selectionDao.save(selection.copy(listingId = listingId, modifiedAt = timestamp))
                }
                val identity = identity.of(listing, tenant)
                val hasPosition = hasPosition(listing)
                ChatReply.one(
                    ChatMessage(
                        OnboardingCopy.positionPinRequest(identity, hasPosition),
                        listOf(ChatButton(OnboardingCopy.ANNULER, action = OnboardingActions.POSITION_CANCEL)),
                    ),
                )
            }
        }
    }

    /**
     * Handles a Telegram location pin ([latitude], [longitude]) for [agentId]: refuses an unverified agent or a
     * pin-less channel without writing; without a selection returns the unsolicited-pin guidance; an expired selection
     * or one whose listing is missing, foreign or no longer DRAFT is discarded with the expired copy; a selection whose
     * listing's mandate has ended stores nothing, clears the selection and answers with the mandate-ended copy naming
     * the listing. Otherwise the listing's draft position is written through [ListingService.updatePositionForAgent]
     * as sent; a failed write keeps the selection (touched) and returns the retry copy, a write whose listing is no
     * longer an open draft clears the selection with the expired copy, while success clears the selection and
     * confirms the saved or replaced position, plus the outside-neighbourhood notice when the shared rule flags it.
     */
    fun onPin(agentId: Long, latitude: Double, longitude: Double, capabilities: ChatCapabilities): ChatReply? {
        val (agent, tenant) = load(agentId)
        if (agent.party.kycStatus != KycStatus.VERIFIED) {
            return OnboardingCopy.unverified(tenant.partnerCentralUrl)
        }
        if (!capabilities.supportsLocationPin) {
            return unsupported(tenant)
        }
        val selection = selectionDao.findByAgentId(agentId) ?: return unsolicitedReply()
        if (expire(selection)) {
            return expiredReply()
        }
        val listing = listingDao.findById(selection.listingId).orElse(null)
        if (listing == null || listing.agent.id != agentId || listing.status != ListingStatus.DRAFT) {
            selectionDao.delete(selection)
            return expiredReply()
        }
        val identity = identity.of(listing, tenant)
        if (listing.mandate.hasEnded()) {
            selectionDao.delete(selection)
            return OnboardingCopy.positionMandateEnded(identity)
        }
        val replaced = hasPosition(listing)
        val outside = geoLocalization.isOutsideNeighborhood(
            listing.cityId,
            listing.neighborhoodId,
            latitude,
            longitude,
        )
        val updated = try {
            listingService.updatePositionForAgent(selection.listingId, agentId, latitude, longitude)
        } catch (ex: Exception) {
            LOGGER.warn(
                ">>> Position capture SAVE_FAILED tenant_id={} agent_id={} listing_id={} outcome=FAILED",
                TenantContext.get(),
                agentId,
                selection.listingId,
            )
            selectionDao.save(selection.copy(modifiedAt = Date(clock.millis())))
            return ChatReply.one(
                ChatMessage(
                    OnboardingCopy.POSITION_SAVE_FAILED,
                    listOf(ChatButton(OnboardingCopy.ANNULER, action = OnboardingActions.POSITION_CANCEL)),
                ),
            )
        }
        if (updated == null) {
            selectionDao.delete(selection)
            return expiredReply()
        }
        selectionDao.delete(selection)
        return ChatReply.one(ChatMessage(OnboardingCopy.positionSavedConfirmation(identity, replaced, outside)))
    }

    /**
     * Cancels the agent's pending selection for `/cancel` (or its unlisted `/annuler` alias): null when none exists,
     * the expired copy when it expired (discarding it), and the cancelled copy otherwise (discarding it). Never
     * touches a listing.
     */
    fun cancelCommand(agentId: Long): ChatReply? {
        val selection = selectionDao.findByAgentId(agentId) ?: return null
        if (expire(selection)) {
            return expiredReply()
        }
        selectionDao.delete(selection)
        return cancelledReply()
    }

    /**
     * Answers `/done` while the agent has a pending position capture: null when none exists, otherwise the *Aucune
     * photo à terminer* guidance inviting to send the location pin or `/cancel`, leaving the selection untouched.
     */
    fun doneCommand(agentId: Long): ChatReply? =
        if (selectionDao.findByAgentId(agentId) == null) null else OnboardingCopy.positionNothingToFinish()

    private fun expire(selection: PositionSelectionEntity): Boolean {
        if (!policy.isExpired(selection.modifiedAt, Date(clock.millis()))) return false
        selectionDao.delete(selection)
        return true
    }

    private fun load(agentId: Long): Pair<AgentEntity, TenantEntity> {
        val tenantId = TenantContext.get() ?: throw IllegalStateException("No tenant in context")
        val agent = agentService.findWithNeighborhoodsById(agentId)
        val tenant = tenantService.findById(tenantId)
        return agent to tenant
    }

    private fun hasPosition(listing: ListingEntity): Boolean =
        listing.latitude != null && listing.longitude != null

    private fun partnerCentralButton(tenant: TenantEntity): List<ChatButton> {
        val base = tenant.partnerCentralUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() } ?: return emptyList()
        return listOf(ChatButton(OnboardingCopy.OUVRIR_PARTNER_CENTRAL, url = "$base$PARTNER_CENTRAL_POSITION_PATH"))
    }

    private fun unsupported(tenant: TenantEntity): ChatReply = ChatReply.one(
        ChatMessage(OnboardingCopy.POSITION_UNSUPPORTED, partnerCentralButton(tenant)),
    )

    private fun expiredReply(): ChatReply = ChatReply.one(
        ChatMessage(
            OnboardingCopy.POSITION_EXPIRED,
            listOf(ChatButton(OnboardingCopy.CAPTURER_POSITION, action = OnboardingActions.POSITION)),
        ),
    )

    private fun cancelledReply(): ChatReply = ChatReply.one(
        ChatMessage(
            OnboardingCopy.POSITION_CANCELLED,
            listOf(ChatButton(OnboardingCopy.CAPTURER_POSITION, action = OnboardingActions.POSITION)),
        ),
    )

    private fun unsolicitedReply(): ChatReply = ChatReply.one(
        ChatMessage(
            OnboardingCopy.POSITION_UNSOLICITED,
            listOf(ChatButton(OnboardingCopy.CAPTURER_POSITION, action = OnboardingActions.POSITION)),
        ),
    )
}
