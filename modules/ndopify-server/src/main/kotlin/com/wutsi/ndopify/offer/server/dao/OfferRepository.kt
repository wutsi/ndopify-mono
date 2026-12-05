package com.wutsi.ndopify.offer.server.dao

import com.wutsi.ndopify.offer.server.domain.OfferEntity
import org.springframework.data.domain.Pageable
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

@Repository
interface OfferRepository : CrudRepository<OfferEntity, Long> {
    /** The offers of a mandate, newest first: the *Offres* thread's page. */
    fun findByMandateIdOrderByIdDesc(mandateId: Long, page: Pageable): List<OfferEntity>

    /** The whole set of a mandate's offers, for the thread's total. */
    fun countByMandateId(mandateId: Long): Long

    /** Whether the mandate already has an offer on the listing: one live offer per mandate × listing. */
    fun existsByMandateIdAndListingId(mandateId: Long, listingId: Long): Boolean

    /** The existing offer the conflict names, should two creates race after the mandate's lock. */
    fun findFirstByMandateIdAndListingIdOrderByIdAsc(mandateId: Long, listingId: Long): OfferEntity?
}
