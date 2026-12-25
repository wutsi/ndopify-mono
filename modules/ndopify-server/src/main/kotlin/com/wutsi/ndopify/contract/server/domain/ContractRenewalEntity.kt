package com.wutsi.ndopify.contract.server.domain

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.TenantId
import java.util.Date
import java.util.UUID

/**
 * One past renewal of a contract (PRD-007): the end date it anchored on ([renewedAt]) and the new end date it reached
 * ([validUntil]). Prints and compares by `id` only, like [ContractEntity].
 */
@Entity
@Table(name = "T_CONTRACT_RENEWAL")
data class ContractRenewalEntity(
    @Id
    val id: String = UUID.randomUUID().toString(),

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current tenant
    @TenantId
    val tenantId: Long? = null,

    val contractId: String = "",
    val renewedAt: Date = Date(),
    val validUntil: Date = Date(),
) {
    override fun toString(): String = "ContractRenewalEntity(id=$id)"

    override fun equals(other: Any?): Boolean = other is ContractRenewalEntity && other.id == id

    override fun hashCode(): Int = id.hashCode()
}
