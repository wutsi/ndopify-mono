package com.wutsi.ndopify.offer.server.dao

import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.CrudRepository
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.Date

@Repository
interface OfferSignatureRepository : CrudRepository<OfferSignatureEntity, Long> {
    /** An offer's answers, oldest first. */
    fun findByOfferIdOrderByDecidedAtAsc(offerId: Long): List<OfferSignatureEntity>

    /** The answers of a page of offers, oldest first: one query for the thread's signatures. */
    fun findByOfferIdInOrderByDecidedAtAsc(offerIds: Collection<Long>): List<OfferSignatureEntity>

    /** The answer a public check names, by its offer and hash. */
    fun findByOfferIdAndSignatureHash(offerId: Long, signatureHash: String): OfferSignatureEntity?

    /**
     * The ids of the offers [role] answered between [from] and [to] with no final PDF yet, oldest answer first:
     * the catch-up job's batch. The signature row and the offer are both tenant-scoped, so the query runs inside
     * the job's tenant context.
     */
    @Query(
        """
        SELECT s.offerId FROM OfferSignatureEntity s
        WHERE s.role = :role AND s.decidedAt >= :from AND s.decidedAt < :to
          AND s.offerId IN (SELECT o.id FROM OfferEntity o WHERE o.finalPdfPath IS NULL)
        ORDER BY s.decidedAt ASC, s.offerId ASC
        """,
    )
    fun findOfferIdsWithoutFinalPdf(
        @Param("role") role: OfferSignatureRole,
        @Param("from") from: Date,
        @Param("to") to: Date,
        page: Pageable,
    ): List<Long>
}
