package com.wutsi.ndopify.contract.server.domain

import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.TenantId
import java.time.LocalDate

/**
 * The fields the listing Agent enters on a Lease agreement, and its links to the listing mandate and the accepted
 * Offer it is attached to. Keyed by its Contract; prints by contract id only, so the proofs of identity never reach a
 * log.
 */
@Entity
@Table(name = "T_LEASE_AGREEMENT")
data class LeaseAgreementEntity(
    @Id
    val contractId: String = "",

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current
    // tenant on insert — mirrors ContractEntity.tenantId exactly.
    @TenantId
    val tenantId: Long? = null,

    val mandateId: Long = -1,
    val offerId: Long = -1,
    val leaseStartDate: LocalDate? = null,
    val ownerIdType: ProofOfIdentityType? = null,
    val ownerIdNumber: String? = null,
    val renterIdType: ProofOfIdentityType? = null,
    val renterIdNumber: String? = null,
    val permittedUse: String? = null,
    val restrictions: String? = null,
    val taxesBearer: LeaseChargeBearer? = null,
    val upkeepBearer: LeaseChargeBearer? = null,
    val structureBearer: LeaseChargeBearer? = null,
    val alterationsBearer: LeaseChargeBearer? = null,
    val utilitiesBearer: LeaseChargeBearer? = null,
    val specialConditions: String? = null,
) {
    override fun toString(): String = "LeaseAgreementEntity(contractId=$contractId)"

    override fun equals(other: Any?): Boolean = other is LeaseAgreementEntity && other.contractId == contractId

    override fun hashCode(): Int = contractId.hashCode()
}
