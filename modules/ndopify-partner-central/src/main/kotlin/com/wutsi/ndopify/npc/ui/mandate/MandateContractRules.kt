package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.RequestMandateApprovalRequest
import com.wutsi.ndopify.refdata.dto.Money
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * The rules of the mandate contract page: pre-fill it from the current contract, check its fields and turn the
 * answers into the request's terms. Pure functions, re-checked by the server. A contract set through the API may have a
 * duration outside the page's 1–12: the page offers it and accepts it unchanged, never silently replacing it.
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

    /** The contract's own terms when it has some, else 6 months, no fee and the default commission for the type. */
    fun prefill(contract: Contract?, separator: String, sale: Boolean): MandateContractForm = MandateContractForm(
        durationMonths = (contract?.durationMonths?.takeIf { it > 0 } ?: DEFAULT_MONTHS).toString(),
        visitFee = (contract?.visitFee?.amount?.takeIf { it > 0 } ?: 0).toString(),
        commissionRate = MandateRates.format(
            contract?.commissionRate?.takeIf { it > 0 }
                ?: if (sale) DEFAULT_SALE_COMMISSION else DEFAULT_RENTAL_COMMISSION,
            separator,
        ),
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
        if (amount(form.visitFee) == null) {
            errors["visitFee"] = "Indiquez un montant en chiffres, ou 0 pour aucun frais de visite."
        }
        return errors
    }

    /** The terms to send: the fee in the tenant's currency (a blank one being no fee), the commission rate. */
    fun request(form: MandateContractForm, currency: String, sale: Boolean = false): RequestMandateApprovalRequest =
        RequestMandateApprovalRequest(
            durationMonths = form.durationMonths.trim().toIntOrNull() ?: DEFAULT_MONTHS,
            visitFee = Money(amount(form.visitFee) ?: 0, currency),
            commissionRate = MandateRates.parse(form.commissionRate),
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

    /**
     * The commission in money, display only: [rate] (as typed) of [base], rounded half-up to the whole unit. Null
     * without a base or for a rate [MandateRates.parse] refuses. `mandate.js` recomputes it as the rate is typed.
     */
    fun estimate(rate: String, base: Long?): Long? {
        if (base == null) return null
        val value = MandateRates.parse(rate) ?: return null
        return BigDecimal.valueOf(value)
            .multiply(BigDecimal.valueOf(base))
            .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
            .toLong()
    }

    // "5 000" -> 5000; blank -> 0; anything that isn't a whole, positive amount -> null (a decimal stays one)
    private fun amount(value: String): Long? {
        val digits = value.replace(" ", "").replace("\u00A0", "").replace("\u202F", "").trim()
        if (digits.isEmpty()) {
            return 0
        }
        return digits.toLongOrNull()?.takeIf { it >= 0 }
    }
}
