package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.UpdateMandateCoBrokerageRequest

/** The co-brokerage form's one answer; a String on purpose, so a hand-edited value is a field error. */
data class MandateCoBrokerageForm(
    val rate: String = "${MandateCoBrokerageRules.DEFAULT}",
)

/**
 * The co-brokerage form's rules, mirrored server-side by ndopify-server (`UpdateMandateCoBrokerageRequest`): a whole
 * number from 0 to 50 inclusive, one French error, and the answer kept.
 */
object MandateCoBrokerageRules {
    const val DEFAULT = 50
    const val MIN = 0
    const val MAX = 50
    const val INVALID = "Indiquez un nombre entier de 0 à 50."

    /** The whole share as typed, or null for anything outside 0..50 with no decimals. */
    fun rate(value: String): Int? = value.trim().toIntOrNull()?.takeIf { it in MIN..MAX }

    fun prefill(offer: CoBrokerage?): MandateCoBrokerageForm =
        MandateCoBrokerageForm(rate = (offer?.rate ?: DEFAULT).toString())

    fun errors(form: MandateCoBrokerageForm): Map<String, String> =
        if (rate(form.rate) == null) mapOf("rate" to INVALID) else emptyMap()

    fun request(form: MandateCoBrokerageForm, version: Long?): UpdateMandateCoBrokerageRequest =
        UpdateMandateCoBrokerageRequest(rate = rate(form.rate)!!, version = version)
}
