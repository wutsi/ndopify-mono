package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * A match or proposal card's (or another agent's listing's) co-brokerage line: the label, then the figure, the only
 * bold part — the rate with the compact amount after a dash, "50 % - 150K FCFA", or the rate alone without an estimate.
 */
data class CoBrokerageCallout(
    val label: String,
    val figure: String,
)

/**
 * The *Co-courtage* row's parts — the share, the estimate and the base it was computed on — so the page can
 * emphasise each as the prototype does. A whole share reads "50 %"; [amount] and [base] are null together without
 * an estimate.
 */
data class CoBrokerageParts(
    val share: String,
    val amount: String? = null,
    val base: String? = null,
)

/**
 * The co-brokerage wording: the share, the estimate and the base it was computed on, and whose mandate it is. The
 * amounts go through the tenant's compact money; a whole share reads "50 %".
 */
object CoBrokerageLabels {
    /** The row's parts: the share, the compact amount and the compact base. */
    fun parts(offer: CoBrokerage, formatter: TenantFormatter): CoBrokerageParts =
        CoBrokerageParts(
            share = "${offer.rate} %",
            amount = offer.amount?.let { formatter.compactMoney(it.amount, it.currency) },
            base = offer.base?.let { formatter.compactMoney(it.amount, it.currency) },
        )

    /** The listing-side card: the mandate agent's own share, and what it would pay. */
    fun own(offer: CoBrokerage, formatter: TenantFormatter): CoBrokerageCallout =
        CoBrokerageCallout("Votre co-courtage :", figure(offer, formatter))

    /** The search-side card and another agent's listing: the listing agent's share, from its own mandate. */
    fun other(offer: CoBrokerage, formatter: TenantFormatter): CoBrokerageCallout =
        CoBrokerageCallout("Co-courtage :", figure(offer, formatter))

    private fun figure(offer: CoBrokerage, formatter: TenantFormatter): String =
        "${offer.rate} %" + (offer.amount?.let { " - " + formatter.compactMoney(it.amount, it.currency) } ?: "")
}
