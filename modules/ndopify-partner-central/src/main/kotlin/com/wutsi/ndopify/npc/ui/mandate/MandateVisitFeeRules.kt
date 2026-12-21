package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.UpdateMandateVisitFeeRequest
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * The visit-fee page's rules, mirrored server-side by `VisitFees.normalize`: a whole amount >= 0 (0 = no fee) in the
 * tenant's currency, one French error, the mandate's fee pre-filled in full with the tenant's grouping ("5 000") or
 * "0", and the request carrying the mandate's version from the form for the optimistic lock.
 */
object MandateVisitFeeRules {
    const val INVALID = "Indiquez un montant en chiffres, ou 0 pour aucun frais de visite."

    /** The amount as typed: spaces ignored, only digits >= 0 accepted; null for an empty or invalid value. */
    fun amount(text: String): Long? {
        val digits = text.replace(" ", "").replace("\u00A0", "").replace("\u202F", "").trim()
        if (digits.isEmpty()) return null
        return digits.toLongOrNull()?.takeIf { it >= 0 }
    }

    fun prefill(mandate: Mandate, formatter: TenantFormatter): MandateVisitFeeForm =
        MandateVisitFeeForm(
            visitFee = if (mandate.visitFee.amount > 0) formatter.count(mandate.visitFee.amount) else "0",
            version = mandate.version,
        )

    fun errors(form: MandateVisitFeeForm): Map<String, String> =
        if (amount(form.visitFee) == null) mapOf("visitFee" to INVALID) else emptyMap()

    fun request(form: MandateVisitFeeForm, currency: String): UpdateMandateVisitFeeRequest =
        UpdateMandateVisitFeeRequest(
            visitFee = Money(amount(form.visitFee)!!, currency),
            version = form.version,
        )
}
