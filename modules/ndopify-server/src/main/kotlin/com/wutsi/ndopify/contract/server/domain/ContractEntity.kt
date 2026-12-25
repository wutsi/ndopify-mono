package com.wutsi.ndopify.contract.server.domain

import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.TenantId
import java.math.BigDecimal
import java.util.Date
import java.util.UUID

/**
 * A contract. Prints and compares by `id` only, so a loaded contract can be logged or compared without following
 * [contractParties] back into itself and a party's signature evidence is never printed.
 */
@Entity
@Table(name = "T_CONTRACT")
data class ContractEntity(
    @Id
    val id: String = UUID.randomUUID().toString(),

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current
    // tenant on insert — mirrors PartyEntity.tenantId exactly.
    @TenantId
    val tenantId: Long? = null,

    @OneToMany(mappedBy = "contract")
    val contractParties: List<ContractPartyEntity> = listOf(),

    val number: String = "",
    val type: ContractType = ContractType.UNKNOWN,
    val status: ContractStatus = ContractStatus.UNKNOWN,
    val contentUrl: String? = null, // Set by POST /v1/contracts/{id}/content
    val contentHash: String? = null, // SHA-256 of the content's bytes (ContractHasher), null when unknown
    val signedContentUrl: String? = null, // The signed PDF, set once all parties signed (SignedContractService)
    val signedContentHash: String? = null, // SHA-256 of the signed PDF's bytes (ContractHasher), set with signedContentUrl
    val durationMonths: Int = 0,

    // Chosen at contract send; off by default (PRD-007)
    val autoRenewal: Boolean = false,

    // The end date a renewal reminder was last sent for; the reminder job sends one per term (PRD-007)
    val renewalReminderFor: Date? = null,

    // The legacy whole-percent column (V17_0): read only, V29_0 moves it to commissionRatePercent
    val commissionRate: Int? = null,

    // The success commission in % of the contract's base (the final sale price, or the signed lease's total rent), two
    // decimals at most; null on a legacy rental row. V29_0 backfills it from commissionRate
    val commissionRatePercent: BigDecimal? = null,
    val signatureRequestedAt: Date? = null, // Set by each request for signature, with signatureDeadline
    val signatureDeadline: Date? = null, // Set by each request for signature
    val validFrom: Date? = null, // Set by the last signature, with validUntil
    val validUntil: Date? = null,
    val createdAt: Date = Date(),
    val signedAt: Date? = null,

    // Optimistic locking: a write based on a stale read fails (409) instead of silently overwriting the change
    @Version
    val version: Long? = null,
) {
    // A contract written before V29_0 carries only the legacy whole percentage: read it as the rate
    val successCommissionRate: BigDecimal?
        get() = commissionRatePercent ?: commissionRate?.toBigDecimal()

    override fun toString(): String = "ContractEntity(id=$id)"

    override fun equals(other: Any?): Boolean = other is ContractEntity && other.id == id

    override fun hashCode(): Int = id.hashCode()
}
