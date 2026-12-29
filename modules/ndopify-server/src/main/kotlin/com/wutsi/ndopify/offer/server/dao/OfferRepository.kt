package com.wutsi.ndopify.offer.server.dao

import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository
import java.util.Date

/** Number of offers of a mandate, whatever their state. */
interface MandateOfferCount {
    val mandateId: Long
    val total: Long
}

/** Number of offers a listing received. */
interface ListingOfferCount {
    val listingId: Long
    val total: Long
}

@Repository
interface OfferRepository : CrudRepository<OfferEntity, Long> {
    /** The offers of a mandate, newest first: the *Offres* thread's page. */
    fun findByMandateIdOrderByIdDesc(mandateId: Long, page: Pageable): List<OfferEntity>

    /** The whole set of a mandate's offers, for the thread's total. */
    fun countByMandateId(mandateId: Long): Long

    /** The agent's own offers in [statuses] (its search mandates'), newest first: the home's sent list. */
    fun findByMandateAgentIdAndStatusInOrderByIdDesc(
        agentId: Long,
        statuses: Collection<OfferStatus>,
        page: Pageable,
    ): List<OfferEntity>

    /**
     * The offers another agent's buyer made on the agent's listings in [statuses], newest first: the home's received
     * list. An own-inventory offer (the agent is both sides) is excluded: it is the agent's own, in its sent list. An
     * `[expired]` offer is received only once it reached the owner (`transmittedAt`): a buyer-stage expiry is never
     * the listing agent's to see.
     */
    @Query(
        """
        SELECT o FROM OfferEntity o
        WHERE o.listing.agent.id = :agentId
          AND o.mandate.agentId <> :agentId
          AND (o.status IN :statuses OR (o.status = :expired AND o.transmittedAt IS NOT NULL))
        ORDER BY o.id DESC
        """
    )
    fun findReceivedByListingAgentId(
        agentId: Long,
        statuses: Collection<OfferStatus>,
        expired: OfferStatus,
        page: Pageable,
    ): List<OfferEntity>

    /** The offers of [matchIds], any status: the closed-listing grace reads each match's newest offer. */
    fun findByMatchIdIn(matchIds: Collection<Long>): List<OfferEntity>

    /** The offers of each mandate, whatever their state: the search mandates' activity line. */
    @Query(
        "SELECT o.mandate.id AS mandateId, COUNT(o) AS total FROM OfferEntity o " +
            "WHERE o.mandate.id IN :mandateIds GROUP BY o.mandate.id"
    )
    fun countByMandateIds(mandateIds: Collection<Long>): List<MandateOfferCount>

    /**
     * The mandate's offers in [statuses] on the listing, oldest first: the one-open-offer check, which then leaves out
     * a late one (`OfferStatuses.isLate`), and the conflict names the first left.
     */
    fun findByMandateIdAndListingIdAndStatusInOrderByIdAsc(
        mandateId: Long,
        listingId: Long,
        statuses: Collection<OfferStatus>,
    ): List<OfferEntity>

    /**
     * The offers a listing received, newest first: B's thread — from the handoff on, never a buyer-signed offer.
     * [statuses] ([OfferStatuses.RECEIVED]) and the
     * [expired] offers that reached the owner (`transmittedAt`), never a buyer-stage expiry.
     */
    @Query(
        "SELECT o FROM OfferEntity o WHERE o.listing.id = :listingId AND " +
            "(o.status IN :statuses OR (o.status = :expired AND o.transmittedAt IS NOT NULL)) ORDER BY o.id DESC"
    )
    fun findReceivedByListingId(
        listingId: Long,
        statuses: Collection<OfferStatus>,
        expired: OfferStatus,
        page: Pageable,
    ): List<OfferEntity>

    /** The whole received set of a listing, for the thread's total: as [findReceivedByListingId]. */
    @Query(
        "SELECT COUNT(o) FROM OfferEntity o WHERE o.listing.id = :listingId AND " +
            "(o.status IN :statuses OR (o.status = :expired AND o.transmittedAt IS NOT NULL))"
    )
    fun countReceivedByListingId(
        listingId: Long,
        statuses: Collection<OfferStatus>,
        expired: OfferStatus,
    ): Long

    /** The offers each listing received ([statuses], `OfferStatuses.RECEIVED`): the listing mandates' activity line. */
    @Query(
        "SELECT o.listing.id AS listingId, COUNT(o) AS total FROM OfferEntity o " +
            "WHERE o.listing.id IN :listingIds AND o.status IN :statuses GROUP BY o.listing.id"
    )
    fun countReceivedByListingIds(
        listingIds: Collection<Long>,
        statuses: Collection<OfferStatus>,
    ): List<ListingOfferCount>

    /** A listing's offers in [statuses], no page: the acceptance closes its other open offers. */
    fun findByListingIdAndStatusIn(listingId: Long, statuses: Collection<OfferStatus>): List<OfferEntity>

    /**
     * A listing mandate's current accepted Offer: approved by the Owner, with no `closedAt`, on one of its listings;
     * newest first. A Lease agreement derives it from this query, never from the client.
     */
    @Query(
        """
        SELECT o FROM OfferEntity o
        WHERE o.listing.mandate.id = :mandateId AND o.status = :status AND o.closedAt IS NULL
        ORDER BY o.id DESC
        """
    )
    fun findAcceptedByListingMandateId(mandateId: Long, status: OfferStatus, page: Pageable): List<OfferEntity>

    /** A mandate's offers in [statuses], no page: the acceptance closes the buyer's other open offers. */
    fun findByMandateIdAndStatusIn(mandateId: Long, statuses: Collection<OfferStatus>): List<OfferEntity>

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

    /**
     * The ids of the offers in [status] whose deadline is before [now], oldest deadline first: the expiry job's batch.
     * Ids only: each offer is then locked and re-read in its own transaction.
     */
    @Query(
        "SELECT o.id FROM OfferEntity o WHERE o.status = :status AND o.deadline < :now ORDER BY o.deadline ASC, o.id ASC"
    )
    fun findIdsByStatusAndDeadlineBefore(status: OfferStatus, now: Date, page: Pageable): List<Long>

    /** As [findIdsByStatusAndDeadlineBefore], on the owner's deadline: the expiry job's owner-stage batch. */
    @Query(
        "SELECT o.id FROM OfferEntity o WHERE o.status = :status AND o.ownerDeadline < :now " +
            "ORDER BY o.ownerDeadline ASC, o.id ASC"
    )
    fun findIdsByStatusAndOwnerDeadlineBefore(status: OfferStatus, now: Date, page: Pageable): List<Long>

    /**
     * The ids of the offers in [status] still waiting before their deadline whose buyer's e-mail never left and whose
     * last attempt is older than [before]: the e-mail retry job's batch (#920). Ids only: each offer is then claimed
     * under its lock in its own transaction.
     */
    @Query(
        "SELECT o.id FROM OfferEntity o WHERE o.status = :status AND o.deadline > :now " +
            "AND o.buyerEmailSentAt IS NULL AND (o.buyerEmailAttemptAt IS NULL OR o.buyerEmailAttemptAt < :before) " +
            "ORDER BY o.id ASC"
    )
    fun findIdsAwaitingBuyerEmailRetry(status: OfferStatus, now: Date, before: Date, page: Pageable): List<Long>

    /** As [findIdsAwaitingBuyerEmailRetry], on the owner's e-mail and deadline. */
    @Query(
        "SELECT o.id FROM OfferEntity o WHERE o.status = :status AND o.ownerDeadline > :now " +
            "AND o.ownerEmailSentAt IS NULL AND (o.ownerEmailAttemptAt IS NULL OR o.ownerEmailAttemptAt < :before) " +
            "ORDER BY o.id ASC"
    )
    fun findIdsAwaitingOwnerEmailRetry(status: OfferStatus, now: Date, before: Date, page: Pageable): List<Long>
}
