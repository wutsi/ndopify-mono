package com.wutsi.ndopify.party.server.domain

import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.dto.KycVerificationType
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.util.Date

/**
 * A KYC verification. Prints and compares by `id` only, so a loaded case can print it without recursing through
 * [case]. Its id is nullable: a transient verification is equal only to itself.
 */
@Entity
@Table(name = "T_KYC_VERIFICATION")
data class KycVerificationEntity(
    @Id
    val id: String? = null,

    @ManyToOne
    @JoinColumn(name = "case_id")
    val case: KycCaseEntity = KycCaseEntity(),

    @ManyToOne
    @JoinColumn(name = "payment_method_id")
    val paymentMethod: PaymentMethodEntity? = null,

    val type: KycVerificationType = KycVerificationType.UNKNOWN,
    val status: KycStatus = KycStatus.UNKNOWN,
    val score: Int? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
) {
    override fun toString(): String = "KycVerificationEntity(id=$id)"

    override fun equals(other: Any?): Boolean =
        this === other || (other is KycVerificationEntity && id != null && id == other.id)

    override fun hashCode(): Int = id?.hashCode() ?: System.identityHashCode(this)
}
