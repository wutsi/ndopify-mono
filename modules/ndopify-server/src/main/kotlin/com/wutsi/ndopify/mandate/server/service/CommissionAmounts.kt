package com.wutsi.ndopify.mandate.server.service

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * The one rounding rule of every commission amount (PRD-009 §5.6, D16): half-up to the nearest 1 000 units of the
 * mandate's currency, a positive amount never below 1 000; a computed zero (a zero share) stays 0. Prices, rents and
 * bases are never rounded here. The live co-brokerage estimate ([CoBrokerageEstimates]) and the closing record call
 * it, so the estimate and the final figure agree.
 */
object CommissionAmounts {
    const val PRECISION = 1_000L

    /** [amount] rounded half-up to the nearest 1 000; 0 for a non-positive amount, at least 1 000 otherwise. */
    fun round(amount: BigDecimal): Long {
        if (amount.signum() <= 0) return 0
        val rounded = amount.divide(BigDecimal.valueOf(PRECISION), 0, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(PRECISION))
            .toLong()
        return maxOf(PRECISION, rounded)
    }

    /** The commission of [commissionRate] percent on [base], rounded by [round]. */
    fun commission(commissionRate: Double, base: Long): Long =
        round(BigDecimal.valueOf(commissionRate).multiply(BigDecimal.valueOf(base)).movePointLeft(2))

    /** The share of [commission] at [rate] percent, rounded by [round]; a zero share computes zero. */
    fun share(commission: Long, rate: Int): Long =
        if (rate <= 0) {
            0
        } else {
            round(BigDecimal.valueOf(commission).multiply(BigDecimal.valueOf(rate.toLong())).movePointLeft(2))
        }
}
