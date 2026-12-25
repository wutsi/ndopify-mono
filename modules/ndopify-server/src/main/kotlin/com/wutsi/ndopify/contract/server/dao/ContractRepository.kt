package com.wutsi.ndopify.contract.server.dao

import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository
import java.util.Date

@Repository
interface ContractRepository : CrudRepository<ContractEntity, String>, JpaSpecificationExecutor<ContractEntity> {
    // Serializes the writes of a contract (see ContractService.findByIdForUpdate): the last signature always sees the
    // others and marks it SIGNED, and an expiry or a request for signature sees the status the other left
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ContractEntity c WHERE c.id = :id")
    fun findByIdForUpdate(id: String): ContractEntity?

    // The contracts to expire: not signed by all their parties in time, or signed and past their end date
    @Query(
        """
        SELECT c.id FROM ContractEntity c
        WHERE (c.status = :pending AND c.signatureDeadline < :now) OR (c.status = :signed AND c.validUntil < :now)
        ORDER BY c.createdAt
        """
    )
    fun findIdsToExpire(pending: ContractStatus, signed: ContractStatus, now: Date, page: Pageable): List<String>

    // The signed contracts still without signed PDF, signed between from and to
    @Query(
        """
        SELECT c.id FROM ContractEntity c
        WHERE c.status = :signed AND c.signedContentUrl IS NULL AND c.signedAt >= :from AND c.signedAt < :to
        ORDER BY c.signedAt
        """
    )
    fun findIdsWithoutSignedContent(signed: ContractStatus, from: Date, to: Date, page: Pageable): List<String>

    // The signed contracts to renew: auto-renewal on, end date past, oldest end date first (PRD-007)
    @Query(
        """
        SELECT c.id FROM ContractEntity c
        WHERE c.status = :signed AND c.autoRenewal = true AND c.validUntil < :now
        ORDER BY c.validUntil, c.id
        """
    )
    fun findIdsToRenew(signed: ContractStatus, now: Date, page: Pageable): List<String>

    // The signed contracts with auto-renewal on and a positive duration whose current end date is within the reminder
    // horizon and not reminded yet, nearest end date first (PRD-007)
    @Query(
        """
        SELECT c.id FROM ContractEntity c
        WHERE c.status = :signed AND c.autoRenewal = true AND c.durationMonths >= 1
          AND c.validUntil IS NOT NULL AND c.validUntil > :now AND c.validUntil <= :horizon
          AND (c.renewalReminderFor IS NULL OR c.renewalReminderFor <> c.validUntil)
        ORDER BY c.validUntil, c.id
        """
    )
    fun findIdsToRemind(signed: ContractStatus, now: Date, horizon: Date, page: Pageable): List<String>
}
