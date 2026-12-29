package com.wutsi.ndopify.contract.server.dao

import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.server.domain.LeaseAgreementEntity
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

@Repository
interface LeaseAgreementRepository : CrudRepository<LeaseAgreementEntity, String> {
    fun findByContractId(contractId: String): LeaseAgreementEntity?

    /** The lease rows of an accepted Offer, newest Contract first. */
    @Query(
        """
        SELECT l FROM LeaseAgreementEntity l JOIN ContractEntity c ON c.id = l.contractId
        WHERE l.offerId = :offerId
        ORDER BY c.createdAt DESC, c.id DESC
        """
    )
    fun findByOfferIdNewestFirst(offerId: Long): List<LeaseAgreementEntity>

    /** The lease Contracts of an accepted Offer in [statuses]: the active-agreement check and its link. */
    @Query(
        """
        SELECT l.contractId FROM LeaseAgreementEntity l JOIN ContractEntity c ON c.id = l.contractId
        WHERE l.offerId = :offerId AND c.status IN :statuses
        """
    )
    fun findContractIdsByOfferIdAndStatusIn(offerId: Long, statuses: Collection<ContractStatus>): List<String>
}
