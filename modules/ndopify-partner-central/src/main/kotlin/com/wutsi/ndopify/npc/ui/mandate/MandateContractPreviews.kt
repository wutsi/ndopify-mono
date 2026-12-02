package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.core.service.TenantFormatter

/** One row of the contract page's *Ce que le client signera*: the contract's label, its value, and an optional note. */
data class ContractTermView(val term: String, val value: String, val hint: String? = null)

/**
 * The contract page's *Ce que le client signera*: the [identity] line (property type · city — neighbourhoods ·
 * customer), the mandate's [terms] as the contract prints them, and [warning] when editing the mandate cancels the
 * contract already sent (PENDING_APPROVAL).
 */
data class ContractPreviewView(val identity: String, val terms: List<ContractTermView>, val warning: Boolean)

/**
 * Builds the preview of the mandate's terms the customer signs, restating ndopify-server's contract templates
 * (`ndopify-server/src/main/resources/mandate/contract/search.mjml`, `listing.mjml`, `search_sale.mjml`,
 * `listing_sale.mjml`) and the values `MandateContractGenerator` gives them: their labels, their order and their full
 * amounts. A change to those templates or that generator must change this too.
 *
 * - A sale (`listingType` SALE) prints only its price, *Budget maximum* or *Prix de vente demandé*, without periodicity,
 *   a building sale too. Any other listing type is a rental, as the generator's template choice reads it (UNKNOWN
 *   included): *Loyer maximum* / *Loyer demandé* with its periodicity, then *Caution*, *Avance sur loyer*, *Durée du
 *   bail*, *Préavis*, then *Emménagement souhaité* on a search or *Disponible à partir du* on a listing — never both.
 * - A term the mandate leaves unset (null or 0 months, no moving period, no date) has no row, as in the contract,
 *   except a rental's lease term: *non précisée*, with the hint that the commission can't be estimated without it.
 */
object MandateContractPreviews {
    const val LEASE_TERM_MISSING = "non précisée"
    const val LEASE_TERM_HINT =
        "Sans durée du bail, la commission ne peut pas être estimée : modifiez le mandat pour l'indiquer."

    // The generator's PERIODICITIES: " / mois" after a rent
    private val PERIODICITIES = mapOf(
        PeriodicityType.DAILY to "jour",
        PeriodicityType.WEEKLY to "semaine",
        PeriodicityType.MONTHLY to "mois",
        PeriodicityType.QUARTERLY to "trimestre",
        PeriodicityType.YEARLY to "an",
    )

    fun of(
        mandate: Mandate,
        customerName: String?,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
    ): ContractPreviewView =
        ContractPreviewView(
            identity = identity(mandate, customerName, locations),
            terms = if (mandate.listingType == ListingType.SALE) sale(mandate, formatter) else rental(mandate, formatter),
            warning = mandate.status == MandateStatus.PENDING_APPROVAL,
        )

    private fun sale(mandate: Mandate, formatter: TenantFormatter): List<ContractTermView> {
        val label = if (mandate.mandateType == MandateType.LISTING) "Prix de vente demandé" else "Budget maximum"
        return listOf(ContractTermView(label, formatter.money(mandate.price.amount, mandate.price.currency)))
    }

    private fun rental(mandate: Mandate, formatter: TenantFormatter): List<ContractTermView> {
        val listing = mandate.mandateType == MandateType.LISTING
        val price = formatter.money(mandate.price.amount, mandate.price.currency) +
            (PERIODICITIES[mandate.price.periodicity]?.let { " / $it" } ?: "")
        return listOfNotNull(
            ContractTermView(if (listing) "Loyer demandé" else "Loyer maximum", price),
            months(mandate.securityDeposit)?.let { ContractTermView("Caution", it) },
            months(mandate.advanceRent)?.let { ContractTermView("Avance sur loyer", it) },
            months(mandate.leaseTerm)?.let { ContractTermView("Durée du bail", it) }
                ?: ContractTermView("Durée du bail", LEASE_TERM_MISSING, LEASE_TERM_HINT),
            months(mandate.noticePeriod)?.let { ContractTermView("Préavis", it) },
            if (listing) {
                mandate.availableFrom?.let { ContractTermView("Disponible à partir du", formatter.date(it)) }
            } else {
                MandateLabels.MOVE_IN_LABELS[mandate.movingPeriod]?.let { ContractTermView("Emménagement souhaité", it) }
            },
        )
    }

    private fun months(value: Int?): String? = value?.takeIf { it > 0 }?.let { "$it\u00a0mois" }

    // "Appartement · Douala — Bonapriso, Akwa · Jeanne Ngo": each part left out when it can't be had
    private fun identity(mandate: Mandate, customerName: String?, locations: Map<Long, Location>): String {
        val sector = locations[mandate.cityId]?.let { city ->
            val neighborhoods = mandate.neighborhoodIds.mapNotNull { locations[it]?.name }
            if (neighborhoods.isEmpty()) city.name else "${city.name} — ${neighborhoods.joinToString(", ")}"
        }
        return listOfNotNull(MandateLabels.propertyType(mandate.propertyType), sector, customerName?.ifBlank { null })
            .joinToString(" · ")
    }
}
