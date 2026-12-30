package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.RequestMandateApprovalRequest
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * The rules of the mandate contract page: pre-fill it from the current contract, check its fields and turn the
 * answers into the request's terms. Pure functions, re-checked by the server. A contract set through the API may have a
 * duration outside the page's 1–12: the page offers it and accepts it unchanged, never silently replacing it. The
 * auto-renewal option is off by default and reopens on the contract's saved value. The visit fee left this form in
 * #835: it is hidden from the agent app until the payment module (#886), and the request sends none.
 *
 * Every mandate (the page's [sale]) states its commission in % of the base the mandate names — the sale price or the
 * signed lease's total rent: 1..20 with two decimals at most, a comma or a dot, defaulting to [DEFAULT_SALE_COMMISSION]
 * on a sale and [DEFAULT_RENTAL_COMMISSION] on a rental. [MandateRates] mirrors ndopify-server's bounds.
 */
object MandateContractRules {
    const val DEFAULT_MONTHS = 6
    const val MIN_MONTHS = 1
    const val MAX_MONTHS = 12

    const val DEFAULT_SALE_COMMISSION = 5.0
    const val DEFAULT_RENTAL_COMMISSION = 8.33

    /** The contract's own terms when it has some, else 6 months and the default commission for the type. */
    fun prefill(contract: Contract?, separator: String, sale: Boolean): MandateContractForm = MandateContractForm(
        durationMonths = (contract?.durationMonths?.takeIf { it > 0 } ?: DEFAULT_MONTHS).toString(),
        commissionRate = MandateRates.format(
            contract?.commissionRate?.takeIf { it > 0 }
                ?: if (sale) DEFAULT_SALE_COMMISSION else DEFAULT_RENTAL_COMMISSION,
            separator,
        ),
        autoRenewal = contract?.autoRenewal ?: false,
    )

    /** The duration options: 1–12, plus the contract's own one when the API set it outside that range. */
    fun months(contract: Contract?): List<Int> {
        val months = (MIN_MONTHS..MAX_MONTHS).toMutableList()
        contract?.durationMonths?.takeIf { it > MAX_MONTHS }?.let { months.add(it) }
        return months
    }

    /**
     * The field errors, by form field name. An empty map when the form is valid. [currentDuration] is the contract's
     * own duration, which the agent may keep even outside [MIN_MONTHS]..[MAX_MONTHS]. The commission is checked
     * whatever the mandate's type. [sale] names the mandate's type for the page; the rate's rule doesn't depend on it.
     */
    fun errors(form: MandateContractForm, currentDuration: Int? = null, sale: Boolean = false): Map<String, String> {
        val errors = mutableMapOf<String, String>()
        val months = form.durationMonths.trim().toIntOrNull()
        if (months == null || (months !in MIN_MONTHS..MAX_MONTHS && months != currentDuration)) {
            errors["durationMonths"] = "Choisissez une durée de 1 à 12 mois."
        }
        if (MandateRates.parse(form.commissionRate) == null) {
            errors["commissionRate"] = "Indiquez un pourcentage de 1 à 20, avec deux décimales au plus."
        }
        return errors
    }

    /**
     * The terms to send: the duration, the commission rate and the auto-renewal option; no visit fee (hidden since
     * #886, left out in #835).
     */
    fun request(form: MandateContractForm): RequestMandateApprovalRequest =
        RequestMandateApprovalRequest(
            durationMonths = form.durationMonths.trim().toIntOrNull() ?: DEFAULT_MONTHS,
            visitFee = null,
            commissionRate = MandateRates.parse(form.commissionRate),
            autoRenewal = form.autoRenewal,
        )

    /**
     * The commission's base, for the page's estimate: a sale's price, a rental's rent × its lease term — the base
     * ndopify-server's `CoBrokerageEstimates.base` computes (the final price once a deal is closed). Null when the
     * price is unknown or a rental has no lease term: the page then shows no estimate.
     */
    fun base(mandate: Mandate): Long? {
        val price = (mandate.finalPrice ?: mandate.price.amount).takeIf { it > 0 } ?: return null
        if (mandate.listingType == ListingType.SALE) {
            return price
        }
        val months = mandate.leaseTerm?.takeIf { it > 0 } ?: return null
        return price * months
    }

    /** The commission amount's rounding rule (PRD-009 §5.6, D16): half-up to the nearest 1 000, a positive amount
     * never below 1 000; a non-positive amount stays 0. Mirrored by ndopify-server's `CommissionAmounts` and by
     * `mandate.js`. */
    const val COMMISSION_PRECISION = 1_000L

    /** [amount] rounded by the commission rule. */
    fun roundCommission(amount: BigDecimal): Long {
        if (amount.signum() <= 0) return 0
        val rounded = amount.divide(BigDecimal.valueOf(COMMISSION_PRECISION), 0, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(COMMISSION_PRECISION))
            .toLong()
        return maxOf(COMMISSION_PRECISION, rounded)
    }

    /** The commission of [rate] percent on [base], rounded by [roundCommission]. */
    fun commission(rate: Double, base: Long): Long =
        roundCommission(BigDecimal.valueOf(rate).multiply(BigDecimal.valueOf(base)).movePointLeft(2))

    /**
     * The commission in money, display only: [rate] (as typed) of [base], rounded half-up to the nearest 1 000 (a
     * positive amount never below 1 000). Null without a base or for a rate [MandateRates.parse] refuses. `mandate.js`
     * recomputes it as the rate is typed.
     */
    fun estimate(rate: String, base: Long?): Long? {
        if (base == null) return null
        val value = MandateRates.parse(rate) ?: return null
        return roundCommission(BigDecimal.valueOf(value).multiply(BigDecimal.valueOf(base)).movePointLeft(2))
    }
}
