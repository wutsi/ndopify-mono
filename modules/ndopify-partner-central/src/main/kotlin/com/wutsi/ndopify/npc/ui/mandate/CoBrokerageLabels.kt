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

    /**
     * The estimate sentence, per the mandate's base: a sale's price, or a rental's rent over its [leaseTerm] in
     * months — null for a sale. Naming the months tells the agent the base is the total rent, not the monthly one.
     */
    fun hint(leaseTerm: Int?): String = if (leaseTerm == null) {
        "Estimé sur le prix du mandat ; le montant définitif dépend de la vente."
    } else {
        "Estimé sur $leaseTerm\u00A0mois de loyer ; le montant définitif dépend du bail\u00A0signé."
    }

    /** The frozen row's hint, once the listing is published; the estimate's caveat stays when an amount is shown. */
    fun frozen(hasAmount: Boolean): String =
        "Le co-courtage est figé depuis la publication de l'annonce" +
            if (hasAmount) " ; le montant reste une estimation." else "."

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
