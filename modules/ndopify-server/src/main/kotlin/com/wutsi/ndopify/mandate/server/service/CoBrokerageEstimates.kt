package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.refdata.dto.Money
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * The co-brokerage estimate: the mandate's own success commission (its contract's rate on its base) times the share a
 * co-broking agent earns. The platform collects nothing; the agents settle offline. A share of 0 computes 0.
 *
 * The one place that formula lives: the mandate's own read, the listings' projection and the match e-mail all call it.
 */
object CoBrokerageEstimates {
    const val MIN_RATE = 0
    const val MAX_RATE = 50

    /**
     * The commission's base: a sale's final price once the deal is closed, else its price; a rental's total rent over
     * its lease term. Null when the price is unknown, or a rental has no lease term.
     */
    fun base(listingType: ListingType, price: Long, leaseTerm: Int?, finalPrice: Long?): Long? =
        if (listingType == ListingType.SALE) {
            (finalPrice ?: price).takeIf { it > 0 }
        } else {
            val rent = (finalPrice ?: price).takeIf { it > 0 }
            val months = leaseTerm?.takeIf { it > 0 }
            if (rent == null || months == null) null else rent * months
        }

    /** The offer, with the amount on [base] and that base; the share alone without a rate, a base or a currency. */
    fun of(rate: Int, commissionRate: Double?, base: Long?, currency: String): CoBrokerage {
        if (commissionRate == null || base == null || currency.isBlank()) {
            return CoBrokerage(rate)
        }
        val amount = BigDecimal.valueOf(commissionRate)
            .multiply(BigDecimal.valueOf(rate.toLong()))
            .multiply(BigDecimal.valueOf(base))
            .divide(BigDecimal.valueOf(10_000), 0, RoundingMode.HALF_UP)
            .toLong()
        return CoBrokerage(rate, Money(amount, currency), Money(base, currency))
    }
}
