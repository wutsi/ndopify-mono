package com.wutsi.ndopify.web.ui.confirmmandate

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.dto.Tenant
import com.wutsi.ndopify.web.core.service.TenantFormatter
import com.wutsi.ndopify.web.ui.layout.PartnerCentralUrls

/**
 * The confirmation page's wording: the request's recap (label, amount term and formatted amount) and the link back to
 * Partner Central's wizard when the link is expired or invalid.
 */
object ConfirmMandatePages {
    private const val REBOOK_LISTING = "/offer-property"
    private const val REBOOK_SEARCH = "/find-property"

    /**
     * The request's title: a listing's sale or rental ("Bien à vendre", "Bien à louer"), else a search's purchase or
     * rental ("Recherche d'un bien à acheter", "Recherche d'un logement à louer"), followed by ` · {neighborhood},
     * {city}` leaving out blank place components and the separator when none is left.
     */
    fun requestLabel(confirmation: MandateConfirmation): String {
        val owner = confirmation.mandateType == MandateType.LISTING
        val sale = confirmation.listingType == ListingType.SALE
        val kind = when {
            owner && sale -> "Bien à vendre"
            owner -> "Bien à louer"
            sale -> "Recherche d'un bien à acheter"
            else -> "Recherche d'un logement à louer"
        }
        val place = listOfNotNull(confirmation.neighborhoodName, confirmation.cityName)
            .filter { it.isNotBlank() }
            .joinToString(", ")
        return if (place.isEmpty()) kind else "$kind · $place"
    }

    /** The amount row's label: "Prix" for a listing sale, "Loyer" for a listing rental, "Budget" for a search. */
    fun amountTerm(confirmation: MandateConfirmation): String = when {
        confirmation.mandateType == MandateType.LISTING && confirmation.listingType == ListingType.SALE -> "Prix"
        confirmation.mandateType == MandateType.LISTING -> "Loyer"
        else -> "Budget"
    }

    /**
     * The amount in the tenant's compact format ("250K FCFA"), with ` / mois` only for a monthly price and prefixed
     * `Jusqu'à ` for a search.
     */
    fun amount(confirmation: MandateConfirmation, formatter: TenantFormatter): String {
        val price = formatter.compactMoney(confirmation.price.amount, confirmation.price.currency)
        val withPeriod = if (confirmation.price.periodicity == PeriodicityType.MONTHLY) "$price / mois" else price
        return if (confirmation.mandateType == MandateType.LISTING) withPeriod else "Jusqu'à $withPeriod"
    }

    /**
     * Where "Refaire ma demande" links on an expired or invalid link: Partner Central's offer wizard for a listing,
     * its find wizard for a search or an unknown type; null when the tenant has no `partnerCentralUrl`.
     */
    fun rebookUrl(tenant: Tenant, confirmation: MandateConfirmation?): String? =
        PartnerCentralUrls.of(
            tenant,
            if (confirmation?.mandateType == MandateType.LISTING) REBOOK_LISTING else REBOOK_SEARCH,
        )
}
