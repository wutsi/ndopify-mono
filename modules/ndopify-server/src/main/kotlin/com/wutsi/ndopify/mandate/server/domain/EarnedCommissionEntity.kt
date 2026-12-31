package com.wutsi.ndopify.mandate.server.domain

import com.wutsi.ndopify.listing.dto.ListingType
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.TenantId
import java.math.BigDecimal
import java.util.Date

/**
 * The Earned commission one closed mandate recorded at Closing (#941, PRD-009 §5.1): the mandate's agent, its Listing
 * type, the closing date, the mandate contract's [commissionRate], the accepted Offer's [base] — the final sale price,
 * or on a rental the rent × the Offer's [leaseTerm] — the currency, the mandate's own rounded [commissionAmount], the
 * Deal's [coBrokerageRate] and [coBrokerageShare] when two agents shared the Deal (null otherwise), and the agent's
 * [earnedAmount] (own Commission less the Co-brokerage share it owes, or plus the share it receives). One row per
 * closed mandate with a rate, unique per Tenant (`UNIQUE(tenant_id, mandate_id)`); a mandate whose contract states no
 * rate has none, and a recorded row is never updated.
 */
@Entity
@Table(name = "T_EARNED_COMMISSION")
data class EarnedCommissionEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current
    // tenant on insert — mirrors MandateEntity.tenantId exactly.
    @TenantId
    val tenantId: Long? = null,

    val mandateId: Long = -1,
    val agentId: Long = -1,
    val listingType: ListingType = ListingType.UNKNOWN,
    val closedAt: Date = Date(),
    val commissionRate: BigDecimal = BigDecimal.ZERO,
    val base: Long = 0,
    val leaseTerm: Int? = null,
    val currencyCode: String = "",
    val commissionAmount: Long = 0,
    val coBrokerageRate: Int? = null,
    val coBrokerageShare: Long? = null,
    val earnedAmount: Long = 0,
)
