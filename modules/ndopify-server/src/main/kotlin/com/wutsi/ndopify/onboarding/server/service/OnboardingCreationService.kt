package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingImageService
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import org.springframework.stereotype.Service

/**
 * Confirms an onboarding draft: checks the draft exists, copies its accepted photos to their public listing image
 * paths outside any lock, then delegates the atomic locked creation to [OnboardingCreationTransaction]. On success
 * the draft's temporary files are deleted after the transaction commits; on any failure the copied files are
 * discarded and the draft answers and photos stay intact for retry. No event is published and no notification is
 * sent.
 */
@Service
class OnboardingCreationService(
    private val draftDao: OnboardingDraftRepository,
    private val photoService: OnboardingPhotoService,
    private val listingImageService: ListingImageService,
    private val creationTransaction: OnboardingCreationTransaction,
) {
    /** The customer, mandate and draft listing created for one confirmed onboarding draft. */
    data class Created(
        val customer: CustomerEntity,
        val mandate: MandateEntity,
        val listing: ListingEntity,
    )

    /**
     * Creates the customer, active mandate and draft listing from [draftId] for [agent] in [tenant], attesting on
     * [channel], with the draft's accepted photos attached in order, and removes the draft and its temporary photo
     * files. A missing (already confirmed) draft throws [IllegalStateException] before touching storage. Photo copies
     * happen before [OnboardingCreationTransaction.create]'s locked transaction; a storage or transaction failure
     * discards the copies and propagates, leaving the draft and its photos intact. Temporary draft files are deleted
     * best-effort only after the transaction has committed.
     */
    fun create(agent: AgentEntity, tenant: TenantEntity, draftId: Long, channel: String): Created {
        draftDao.findById(draftId).orElseThrow { IllegalStateException("draft already confirmed") }
        val photos = photoService.list(draftId)
        val prepared = listingImageService.prepareForOnboarded(
            photos.map { ListingImageService.StoredImage(it.path, it.mimeType) },
        )
        return try {
            val created = creationTransaction.create(agent, tenant, draftId, channel, prepared)
            photoService.deleteStored(photos.map { it.path })
            created
        } catch (ex: Exception) {
            listingImageService.discardPrepared(prepared)
            throw ex
        }
    }
}
