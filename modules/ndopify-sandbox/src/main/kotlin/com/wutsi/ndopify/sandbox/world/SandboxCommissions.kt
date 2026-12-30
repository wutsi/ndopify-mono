package com.wutsi.ndopify.sandbox.world

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * The sandbox's mirror of the commission rounding rule (PRD-009 §5.6, D16), as ndopify-server's
 * `CommissionAmounts` and `CoBrokerageEstimates.of` compute it: half-up to the nearest 1 000 units of the mandate's
 * currency, a positive amount never below 1 000, a zero share 0. Prices, rents and bases are never rounded.
 */
object SandboxCommissions {
    const val PRECISION = 1_000L

    /** [amount] rounded half-up to the nearest 1 000; 0 for a non-positive amount, at least 1 000 otherwise. */
    fun round(amount: BigDecimal): Long {
        if (amount.signum() <= 0) return 0
        val rounded = amount.divide(BigDecimal.valueOf(PRECISION), 0, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(PRECISION))
            .toLong()
        return maxOf(PRECISION, rounded)
    }

    /** The co-brokerage estimate: the rounded commission of [commissionRate] percent on [base], times [rate], rounded. */
    fun coBrokerage(commissionRate: Double, base: Long, rate: Int): Long {
        val commission = round(
            BigDecimal.valueOf(commissionRate).multiply(BigDecimal.valueOf(base)).movePointLeft(2),
        )
        if (rate <= 0) return 0
        return round(BigDecimal.valueOf(commission).multiply(BigDecimal.valueOf(rate.toLong())).movePointLeft(2))
    }
}
