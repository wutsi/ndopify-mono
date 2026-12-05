package com.wutsi.ndopify.offer.server.dao

import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

@Repository
interface OfferRepository : CrudRepository<OfferEntity, Long> {
    /** The offers of a mandate, newest first: the *Offres* thread's page. */
    fun findByMandateIdOrderByIdDesc(mandateId: Long, page: Pageable): List<OfferEntity>

    /** The whole set of a mandate's offers, for the thread's total. */
    fun countByMandateId(mandateId: Long): Long

    /** Whether the mandate has an offer in [statuses] on the listing: one open offer per mandate × listing. */
    fun existsByMandateIdAndListingIdAndStatusIn(
        mandateId: Long,
        listingId: Long,
        statuses: Collection<OfferStatus>,
    ): Boolean

    /** The open offer the create conflict names. */
    fun findFirstByMandateIdAndListingIdAndStatusInOrderByIdAsc(
        mandateId: Long,
        listingId: Long,
        statuses: Collection<OfferStatus>,
    ): OfferEntity?

    // Serializes the transitions of an offer (send, sign, refuse, withdraw, expire): each re-checks the status and the
    // deadline under the lock, so concurrent ones end in exactly one outcome. Take it before the offer is loaded in the
    // transaction: Hibernate doesn't refresh an entity it already holds.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM OfferEntity o WHERE o.id = :id")
    fun findByIdForUpdate(id: Long): OfferEntity?

    /** The offer the buyer's link names (a DRAFT has none). */
    fun findByLinkId(linkId: String): OfferEntity?

    /** As [findByIdForUpdate], by the buyer's link. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM OfferEntity o WHERE o.linkId = :linkId")
    fun findByLinkIdForUpdate(linkId: String): OfferEntity?
}
