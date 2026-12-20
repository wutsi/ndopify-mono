package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.service.CustomerService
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
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingRules
import com.wutsi.ndopify.onboarding.server.conversation.PositionListingLabel
import com.wutsi.ndopify.onboarding.server.dao.PositionSelectionRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPolicy
import com.wutsi.ndopify.onboarding.server.domain.PositionSelectionEntity
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * The channel-neutral later position-capture flow of one linked agent: `/position` (or the bot-menu action) lists the
 * agent's DRAFT listings in ascending id order, labelled with type, neighbourhood, mandate number, owner, compact price
 * and written position status; choosing one binds the agent's single pending selection and asks for a location pin
 * (or warns it replaces the recorded position); a pin saves or replaces that draft listing's GPS coordinates through
 * [ListingService.updatePositionForAgent], clears the selection and confirms, adding the outside-neighbourhood notice
 * from [ListingVerifierGeoLocalization.isOutsideNeighborhood]. An unsolicited pin attaches to nothing; a save failure
 * keeps the selection retryable; a selection that expired under the shared [OnboardingDraftPolicy] system-wide window
 * (on `/position`, an action, a pin or `/annuler`) is discarded lazily with the expired copy; cancel, `/annuler`,
 * unsupported channels and unverified agents follow the approved copy. No listing is offered or written outside the
 * agent's still-DRAFT own listings in the current tenant.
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
    private val locationService: LocationService,
    private val customerService: CustomerService,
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
     * expired copy; otherwise lists the agent's DRAFT listings (a sole one offered directly, none answered with the
     * Partner Central fallback when the tenant has a URL). Creates no selection and modifies no listing.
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
        }
        val listings = listingDao.findByAgentIdAndStatus(agentId, ListingStatus.DRAFT)
            .sortedBy { it.id ?: Long.MAX_VALUE }
        if (listings.isEmpty()) {
            return ChatReply.one(ChatMessage(OnboardingCopy.POSITION_EMPTY, partnerCentralButton(tenant)))
        }
        if (listings.size == 1) {
            val listing = listings.single()
            val identity = identity(listing, tenant)
            val hasPosition = hasPosition(listing)
            return ChatReply.one(
                ChatMessage(
                    OnboardingCopy.positionSoleMessage(identity, hasPosition),
                    listOf(
                        ChatButton(
                            PositionListingLabel.choiceLabel(identity, hasPosition),
                            action = OnboardingActions.positionListing(listing.id!!),
                        ),
                        ChatButton(OnboardingCopy.ANNULER, action = OnboardingActions.POSITION_CANCEL),
                    ),
                ),
            )
        }
        val choices = listings.map { listing ->
            val identity = identity(listing, tenant)
            ChatButton(
                PositionListingLabel.choiceLabel(identity, hasPosition(listing)),
                action = OnboardingActions.positionListing(listing.id!!),
            )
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
     * binds the selection to the agent's own still-DRAFT listing and asks for the pin (or replacement warning).
     * Returns null without changing anything for a non-position, unparseable, forged, foreign or non-draft action;
     * an unverified agent changes nothing. An expired selection is discarded and answered with the expired copy for
     * any position action.
     */
    fun onAction(agentId: Long, action: String, capabilities: ChatCapabilities): ChatReply? {
        val isPosition = action == OnboardingActions.POSITION ||
            action == OnboardingActions.POSITION_CANCEL ||
            OnboardingActions.parsePositionListing(action) != null
        if (!isPosition) return null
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
                    ?.takeIf { it.agent.id == agentId && it.status == ListingStatus.DRAFT }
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
                val identity = identity(listing, tenant)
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
     * or one whose listing is missing, foreign or no longer DRAFT is discarded with the expired copy. Otherwise the
     * listing's draft position is written through [ListingService.updatePositionForAgent] as sent; a failed write
     * keeps the selection (touched) and returns the retry copy, while success clears the selection and confirms the
     * saved or replaced position, plus the outside-neighbourhood notice when the shared rule flags it.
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
        val identity = identity(listing, tenant)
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
     * Cancels the agent's pending selection for `/annuler`: null when none exists, the expired copy when it expired
     * (discarding it), and the cancelled copy otherwise (discarding it). Never touches a listing.
     */
    fun cancelCommand(agentId: Long): ChatReply? {
        val selection = selectionDao.findByAgentId(agentId) ?: return null
        if (expire(selection)) {
            return expiredReply()
        }
        selectionDao.delete(selection)
        return cancelledReply()
    }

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

    private fun identity(listing: ListingEntity, tenant: TenantEntity): String {
        val formatter = TenantFormatter(tenant)
        val typeLabel = listing.propertyType?.let { OnboardingRules.typeLabel(it) }
        val neighbourhood = listing.neighborhoodId?.let { locationService.findByIdOrNull(it)?.name }
        val ownerName = customerService.findByIdOrNull(listing.mandate.customerId)?.party?.fullName()
        val price = formatter.compactMoney(listing.price, listing.currencyCode) +
            if (listing.pricePeriodicityType == PeriodicityType.MONTHLY) " / mois" else ""
        return PositionListingLabel.identity(
            typeLabel,
            neighbourhood,
            listing.mandate.id!!,
            ownerName,
            price,
        )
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
