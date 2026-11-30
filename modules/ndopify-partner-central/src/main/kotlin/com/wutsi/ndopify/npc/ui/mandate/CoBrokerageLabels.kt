package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * A match or proposal card's co-brokerage block: the label naming whose share it is, the rate as the leading figure,
 * then the compact amount; [amount] is null without an estimate.
 */
data class CoBrokerageCallout(
    val label: String,
    val rate: String,
    val amount: String? = null,
)

/**
 * The co-brokerage wording: the share, the estimate and the base it was computed on, and whose mandate it is. The
 * amounts go through the tenant's compact money; a whole share reads "50 %".
 */
object CoBrokerageLabels {
    /** "50 % — 6,25M FCFA, sur 250M FCFA"; the share alone without an estimate. */
    fun value(offer: CoBrokerage, formatter: TenantFormatter): String {
        val amount = offer.amount?.let { formatter.compactMoney(it.amount, it.currency) }
        val base = offer.base?.let { formatter.compactMoney(it.amount, it.currency) }
        return if (amount == null) {
            "${offer.rate} %"
        } else if (base == null) {
            "${offer.rate} % — $amount"
        } else {
            "${offer.rate} % — $amount, sur $base"
        }
    }

    /** The estimate sentence, per the mandate's base; null is the section's own when it has no estimate. */
    fun hint(sale: Boolean): String = if (sale) {
        "Estimé sur le prix du mandat ; le montant définitif dépend de la vente."
    } else {
        "Estimé sur le loyer du mandat ; le montant définitif dépend du bail\u00A0signé."
    }

    /** The listing-side card: the mandate agent's own share, and what it would pay. */
    fun own(offer: CoBrokerage, formatter: TenantFormatter): CoBrokerageCallout =
        CoBrokerageCallout(
            "Votre co-courtage :",
            "${offer.rate} %",
            offer.amount?.let { "— " + formatter.compactMoney(it.amount, it.currency) },
        )

    /** The search-side card: the listing agent's share, from its own mandate. */
    fun other(offer: CoBrokerage, formatter: TenantFormatter): CoBrokerageCallout =
        CoBrokerageCallout(
            "Co-courtage de l'agent du bien :",
            "${offer.rate} %",
            offer.amount?.let { "— " + formatter.compactMoney(it.amount, it.currency) },
        )
}
