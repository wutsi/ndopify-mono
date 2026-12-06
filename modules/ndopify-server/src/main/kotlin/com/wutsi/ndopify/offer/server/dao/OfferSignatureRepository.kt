package com.wutsi.ndopify.offer.server.dao

import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

@Repository
interface OfferSignatureRepository : CrudRepository<OfferSignatureEntity, Long> {
    /** An offer's answers, oldest first. */
    fun findByOfferIdOrderByDecidedAtAsc(offerId: Long): List<OfferSignatureEntity>

    /** The answers of a page of offers, oldest first: one query for the thread's signatures. */
    fun findByOfferIdInOrderByDecidedAtAsc(offerIds: Collection<Long>): List<OfferSignatureEntity>

    /** The answer a public check names, by its offer and hash. */
    fun findByOfferIdAndSignatureHash(offerId: Long, signatureHash: String): OfferSignatureEntity?
}
