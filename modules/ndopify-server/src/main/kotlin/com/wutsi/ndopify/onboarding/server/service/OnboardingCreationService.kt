package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.dto.CreateCustomerRequest
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.mandate.server.service.OnboardedMandate
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingRules
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * Confirms an onboarding draft atomically: locks the draft row, creates or reuses the owner's customer, saves the
 * active LISTING mandate attested by the agent and its DRAFT listing, then deletes the draft so its temporary owner
 * data is gone. Everything runs in one transaction with rollback on any exception, so a failure leaves the draft and
 * creates nothing; the pessimistic draft lock serializes concurrent confirmations and the loser finds the draft
 * already deleted. No event is published and no notification is sent.
 */
@Service
class OnboardingCreationService(
    private val customerService: CustomerService,
    private val mandateService: MandateService,
    private val listingService: ListingService,
    private val draftDao: OnboardingDraftRepository,
    private val clock: Clock,
) {
    /** The customer, mandate and draft listing created for one confirmed onboarding draft. */
    data class Created(
        val customer: CustomerEntity,
        val mandate: MandateEntity,
        val listing: ListingEntity,
    )

    /**
     * Creates the customer, active mandate and draft listing from [draftId] for [agent] in [tenant], attesting on
     * [channel], and deletes the draft. A missing (already confirmed) draft or one not at the recap without editing
     * throws [IllegalStateException], as do a draft owned by another agent and an agent whose party is no longer
     * KYC-verified; nothing is created in any of those cases. Any failure propagates so the transaction rolls back.
     */
    @Transactional(rollbackOn = [Exception::class])
    fun create(agent: AgentEntity, tenant: TenantEntity, draftId: Long, channel: String): Created {
        val draft = draftDao.findByIdForUpdate(draftId) ?: throw IllegalStateException("draft already confirmed")
        if (draft.step != OnboardingStep.RECAP || draft.editing) {
            throw IllegalStateException("draft is not ready for confirmation")
        }
        if (agent.party.kycStatus != KycStatus.VERIFIED) {
            throw IllegalStateException("agent is not KYC-verified")
        }
        if (draft.agentId != agent.id) {
            throw IllegalStateException("draft belongs to another agent")
        }
        val customer = customerService.findOrCreate(
            CreateCustomerRequest(
                firstName = draft.ownerFirstName!!,
                lastName = draft.ownerLastName!!,
                email = draft.ownerEmail!!,
                whatsappNumber = draft.ownerWhatsapp!!,
            ),
        )
        val mandate = mandateService.createOnboarded(
            OnboardedMandate(
                agentId = agent.id!!,
                customerId = customer.id!!,
                propertyCategory = OnboardingRules.category(draft.propertyType!!),
                listingType = ListingType.RENTAL,
                cityId = draft.cityId!!,
                neighborhoodIds = listOf(draft.neighborhoodId!!),
                propertyType = draft.propertyType!!,
                rooms = draft.rooms,
                area = draft.area,
                price = draft.price!!,
                currencyCode = tenant.currencyCode,
                securityDeposit = draft.securityDeposit,
                advanceRent = draft.advanceRent,
                leaseTerm = draft.leaseTerm,
                availableFrom = draft.availableFrom,
                attestationText = OnboardingCopy.ATTESTATION,
                attestationSource = channel,
            ),
            Date(clock.millis()),
        )
        val listing = listingService.createForOnboarded(mandate, draft.bathrooms)
        draftDao.deleteById(draft.id!!)
        return Created(customer, mandate, listing)
    }
}
