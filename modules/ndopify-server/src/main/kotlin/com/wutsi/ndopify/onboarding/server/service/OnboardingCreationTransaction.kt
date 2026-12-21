package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.dto.CreateCustomerRequest
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.mandate.server.service.OnboardedMandate
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingAmenity
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingRules
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftPhotoRepository
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * The transactional half of onboarding confirmation: locks the draft row, re-checks it is ready and that its ordered
 * photo paths still match [prepared] (copies prepared outside the lock), then creates or reuses the owner's customer,
 * saves the active LISTING mandate attested by the agent and its DRAFT listing, records the listing images in order,
 * and deletes the draft's photo rows and the draft. Everything runs in one transaction with rollback on any
 * exception, so a failure creates nothing and keeps the draft and its photos intact; the pessimistic draft lock
 * serializes concurrent confirmations and the loser finds the draft already deleted. No event is published and no
 * notification is sent.
 */
@Service
class OnboardingCreationTransaction(
    private val draftDao: OnboardingDraftRepository,
    private val draftPhotoDao: OnboardingDraftPhotoRepository,
    private val customerService: CustomerService,
    private val mandateService: MandateService,
    private val listingService: ListingService,
    private val listingImageService: ListingImageService,
    private val clock: Clock,
) {
    /**
     * Creates the customer, active mandate and draft listing from [draftId] for [agent] in [tenant], attesting on
     * [channel], records [prepared] as the listing's PENDING_VERIFICATION images, and deletes the draft photos and
     * the draft. The draft's transaction drives the mandate: a [ListingType.RENTAL] carries its security deposit,
     * advance rent, lease term and availability date with monthly periodicity, while a [ListingType.SALE] sends none
     * of those rental terms (a stale value on the draft is never stored) and is priced once (`NONE`) by the mandate
     * service. A missing (already confirmed) draft, one not at the recap without editing, a draft whose ordered photo
     * set no longer matches [prepared], a draft owned by another agent, a draft whose property category is missing or
     * whose property type does not fit it for the draft's transaction, and an agent whose party is no longer
     * KYC-verified all throw [IllegalStateException] without creating anything. The chosen category is stored as-is,
     * never derived from the type.
     *
     * The furnishing answer and the eleven water, electricity and access amenities are sent only when the draft's
     * final category, type and transaction still ask them ([OnboardingRules.asksFurniture] and
     * [OnboardingRules.asksAmenities]): otherwise the furnishing is null and every amenity false, so a type changed
     * from *Modifier* after the answers never stores a stale one. An unanswered question stores nothing.
     */
    @Transactional(rollbackOn = [Exception::class])
    fun create(
        agent: AgentEntity,
        tenant: TenantEntity,
        draftId: Long,
        channel: String,
        prepared: List<ListingImageService.PreparedImage>,
    ): OnboardingCreationService.Created {
        val draft = draftDao.findByIdForUpdate(draftId) ?: throw IllegalStateException("draft already confirmed")
        if (draft.step != OnboardingStep.RECAP || draft.editing) {
            throw IllegalStateException("draft not ready")
        }
        val photos = draftPhotoDao.findByDraftIdOrderById(draftId)
        if (photos.map { it.path } != prepared.map { it.sourcePath }) {
            throw IllegalStateException("draft photos changed")
        }
        if (agent.party.kycStatus != KycStatus.VERIFIED) {
            throw IllegalStateException("agent is not KYC-verified")
        }
        if (draft.agentId != agent.id) {
            throw IllegalStateException("draft belongs to another agent")
        }
        if (draft.propertyType == null ||
            !OnboardingRules.typeFits(draft.propertyCategory, draft.propertyType, draft.listingType)
        ) {
            throw IllegalStateException("draft property category is invalid")
        }
        val customer = customerService.findOrCreate(
            CreateCustomerRequest(
                firstName = draft.ownerFirstName!!,
                lastName = draft.ownerLastName!!,
                email = draft.ownerEmail!!,
                whatsappNumber = draft.ownerWhatsapp!!,
            ),
        )
        val rental = draft.listingType == ListingType.RENTAL
        val furniture = draft.furnitureType.takeIf {
            OnboardingRules.asksFurniture(draft.propertyCategory, draft.propertyType)
        }
        val amenities = OnboardingRules.asksAmenities(draft.listingType, draft.propertyType)
        val mandate = mandateService.createOnboarded(
            OnboardedMandate(
                agentId = agent.id!!,
                customerId = customer.id!!,
                propertyCategory = draft.propertyCategory!!,
                listingType = draft.listingType,
                cityId = draft.cityId!!,
                neighborhoodIds = listOf(draft.neighborhoodId!!),
                propertyType = draft.propertyType!!,
                furnitureType = furniture,
                rooms = draft.rooms,
                area = draft.area,
                price = draft.price!!,
                currencyCode = tenant.currencyCode,
                securityDeposit = if (rental) draft.securityDeposit else null,
                advanceRent = if (rental) draft.advanceRent else null,
                leaseTerm = if (rental) draft.leaseTerm else null,
                availableFrom = if (rental) draft.availableFrom else null,
                waterMeter = amenities && OnboardingAmenity.WATER_METER.isSet(draft),
                dedicatedWaterMeter = amenities && OnboardingAmenity.DEDICATED_WATER_METER.isSet(draft),
                waterTank = amenities && OnboardingAmenity.WATER_TANK.isSet(draft),
                waterWell = amenities && OnboardingAmenity.WATER_WELL.isSet(draft),
                electricityMeter = amenities && OnboardingAmenity.ELECTRICITY_METER.isSet(draft),
                dedicatedElectricityMeter = amenities && OnboardingAmenity.DEDICATED_ELECTRICITY_METER.isSet(draft),
                generatorSet = amenities && OnboardingAmenity.GENERATOR_SET.isSet(draft),
                solarPanel = amenities && OnboardingAmenity.SOLAR_PANEL.isSet(draft),
                roadPaved = amenities && OnboardingAmenity.ROAD_PAVED.isSet(draft),
                trackAccessibleByCar = amenities && OnboardingAmenity.TRACK_ACCESSIBLE_BY_CAR.isSet(draft),
                trackInaccessibleByCar = amenities && OnboardingAmenity.TRACK_INACCESSIBLE_BY_CAR.isSet(draft),
                attestationText = OnboardingCopy.ATTESTATION,
                attestationSource = channel,
            ),
            Date(clock.millis()),
        )
        val listing = listingService.createForOnboarded(mandate, draft.bathrooms)
        listingImageService.recordForOnboarded(listing.id!!, prepared)
        draftPhotoDao.deleteByDraftId(draft.id!!)
        draftDao.deleteById(draft.id!!)
        return OnboardingCreationService.Created(customer, mandate, listing)
    }
}
