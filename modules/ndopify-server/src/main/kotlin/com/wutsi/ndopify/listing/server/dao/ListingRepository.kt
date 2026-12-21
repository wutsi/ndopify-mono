package com.wutsi.ndopify.listing.server.dao

import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

@Repository
interface ListingRepository : CrudRepository<ListingEntity, Long>, JpaSpecificationExecutor<ListingEntity> {
    fun existsByMandate(mandate: MandateEntity): Boolean

    fun findByAgentIdAndStatus(agentId: Long, status: ListingStatus): List<ListingEntity>

    // Serializes a draft photo cap check and insert: each re-checks ownership, DRAFT and the count under the lock, so
    // two concurrent uploads on a listing at 19 photos leave exactly 20 rows. Take it before the listing is loaded in
    // the transaction: Hibernate doesn't refresh an entity it already holds.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM ListingEntity l WHERE l.id = :id")
    fun findByIdForUpdate(id: Long): ListingEntity?

    // The co-brokerage candidates of a search: another agent's published listings in its city and listing type
    fun findByCityIdAndListingTypeAndStatusAndAgentIdNot(
        cityId: Long,
        listingType: ListingType,
        status: ListingStatus,
        agentId: Long,
    ): List<ListingEntity>

    fun findByMandate(mandate: MandateEntity): ListingEntity?

    fun findByMandateId(mandateId: Long): ListingEntity?

    // #440: the co-brokerage share freezes once the mandate's listing has ever been published
    fun existsByMandateIdAndPublishedAtIsNotNull(mandateId: Long): Boolean

    fun findByStatusAndMandateStatusIn(
        status: ListingStatus,
        mandateStatuses: List<MandateStatus>,
        pageable: Pageable,
    ): List<ListingEntity>

    // The publish job's keyset page: the listings of a status after an id, in id order
    fun findByStatusAndIdGreaterThanOrderByIdAsc(
        status: ListingStatus,
        id: Long,
        pageable: Pageable,
    ): List<ListingEntity>
}
