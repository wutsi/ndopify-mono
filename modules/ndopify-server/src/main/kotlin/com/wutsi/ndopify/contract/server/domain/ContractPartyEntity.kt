package com.wutsi.ndopify.contract.server.domain

import com.wutsi.ndopify.contract.dto.ContractPartyRole
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.TenantId
import java.util.Date
import java.util.UUID

/**
 * A contract's party. Prints and compares by `id` only, so its signature salt, hash, IP address and user agent never
 * reach a log, and a loaded contract can print it without recursing through [contract].
 */
@Entity
@Table(name = "T_CONTRACT_PARTY")
data class ContractPartyEntity(
    @Id
    val id: String = UUID.randomUUID().toString(),

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current
    // tenant on insert — mirrors PartyEntity.tenantId exactly.
    @TenantId
    val tenantId: Long? = null,

    @ManyToOne
    @JoinColumn(name = "contract_id")
    val contract: ContractEntity = ContractEntity(),

    val role: ContractPartyRole = ContractPartyRole.UNKNOWN,
    val partyId: Long = -1,
    val legalName: String = "",
    val legalEmail: String = "",
    val signatureRequired: Boolean = true,
    val signed: Boolean = false,
    val ipAddress: String? = null,
    val userAgent: String? = null,
    val signedAt: Date? = null,
    val signatureSalt: String? = null, // Random, first input of signatureHash (ContractHasher). Stored only
    val signatureHash: String? = null, // SHA-256 of the signature (ContractHasher), set by the signature
) {
    override fun toString(): String = "ContractPartyEntity(id=$id)"

    override fun equals(other: Any?): Boolean = other is ContractPartyEntity && other.id == id

    override fun hashCode(): Int = id.hashCode()
}
