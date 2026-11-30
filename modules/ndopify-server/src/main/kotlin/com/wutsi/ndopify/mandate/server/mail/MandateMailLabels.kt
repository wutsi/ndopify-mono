package com.wutsi.ndopify.mandate.server.mail

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.FinancingType
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter

/** How the mandate e-mails word a mandate's criteria, shared by [MandateOfferMailet] and [MandateApprovedMailet]. */
internal object MandateMailLabels {
    private val PROPERTY_TYPES = mapOf(
        PropertyType.ROOM to "Chambre",
        PropertyType.STUDIO to "Studio",
        PropertyType.APARTMENT to "Appartement",
        PropertyType.VILLA to "Villa",
        PropertyType.DUPLEX to "Duplex",
        PropertyType.HOUSE to "Maison",
        PropertyType.BUILDING to "Immeuble",
        PropertyType.LAND to "Terrain",
        PropertyType.RETAIL to "Local commercial",
        PropertyType.INDUSTRIAL to "Local industriel",
        PropertyType.OFFICE to "Bureau",
    )

    private val PERIODICITIES = mapOf(
        PeriodicityType.DAILY to "jour",
        PeriodicityType.WEEKLY to "semaine",
        PeriodicityType.MONTHLY to "mois",
        PeriodicityType.QUARTERLY to "trimestre",
        PeriodicityType.YEARLY to "an",
    )

    // How a purchase is financed (FinancingType): a buyer's declaration, shown to the agent.
    private val FINANCING_TYPES = mapOf(
        FinancingType.CASH to "Comptant",
        FinancingType.BANK_LOAN to "Prêt bancaire",
        FinancingType.TRANSFER_FROM_ABROAD to "Transfert depuis l'étranger",
        FinancingType.UNDECIDED to "Pas encore décidé",
    )

    // The title documents a buyer may require (TitleDocumentType).
    private val TITLE_DOCUMENTS = mapOf(
        TitleDocumentType.LAND_TITLE to "Titre foncier",
        TitleDocumentType.SURVEY_PLAN to "Plan de bornage",
        TitleDocumentType.CERTIFICATE_OF_OWNERSHIP to "Certificat de propriété",
    )

    // A customer searching buys, an owner listing sells
    fun listingType(mandate: MandateEntity): String =
        when {
            mandate.listingType != ListingType.SALE -> "Location"
            mandate.mandateType == MandateType.LISTING -> "Vente"
            else -> "Achat"
        }

    // Whether the mandate is a sale: its e-mail then words the buyer's or the seller's flow. A rental's copy never
    // changes, so a mailet that doesn't set it keeps the rental wording.
    fun sale(mandate: MandateEntity): Boolean =
        mandate.listingType == ListingType.SALE

    // The label of a property's amount in an e-mail (the `price_label` context key, a listing's amount): "Prix" for a
    // sale, "Loyer" for a rental. Not to be confused with [amountLabel]: this one words a property, that one names a
    // sale *mandate's* amount to its agent, so a SALE SEARCH is a "Budget" where this one would say "Prix".
    fun priceLabel(mandate: MandateEntity): String =
        if (mandate.listingType == ListingType.SALE) "Prix" else "Loyer"

    // The amount's label in a sale mandate's Telegram message: the seller's listing is a "Prix", the buyer's search a
    // "Budget" (see [priceLabel] for the e-mail's property label). Used by [amount], only on a sale: a rental's
    // message keeps its bare amount.
    fun amountLabel(mandate: MandateEntity): String =
        if (mandate.mandateType == MandateType.LISTING) "Prix" else "Budget"

    // What ends a bot message's property line: " — 150 000 XAF / mois" for a rental, and
    // " — Budget : 250 000 000 XAF" (a search) / " — Prix : …" (a listing) for a sale.
    fun amount(mandate: MandateEntity, formatter: TenantFormatter): String {
        val budget = budget(mandate, formatter)
        return if (sale(mandate)) " — ${amountLabel(mandate)} : $budget" else " — $budget"
    }

    fun propertyType(type: PropertyType?): String? = type?.let { PROPERTY_TYPES[it] }

    fun propertyType(mandate: MandateEntity): String? = propertyType(mandate.propertyType)

    /**
     * "Co-courtage de l'agent du bien : 50 % — 150K FCFA"; the share alone without an estimate. Never a customer's: the
     * offer is an arrangement between agents.
     */
    fun coBrokerage(offer: CoBrokerage, formatter: TenantFormatter): String =
        "Co-courtage de l'agent du bien : ${offer.rate} %" +
            (offer.amount?.let { " — " + formatter.compactMoney(it.amount, it.currency) } ?: "")

    // Ex: "500K/mois", "25M": a Telegram line's amount, compact and without currency. The e-mails keep [price].
    fun compactPrice(amount: Long, periodicity: PeriodicityType?, formatter: TenantFormatter): String =
        formatter.compactNumber(amount) + (PERIODICITIES[periodicity]?.let { "/$it" } ?: "")

    // "3 étages · 12 unités", for a building sold as a whole; null for any other mandate
    fun building(mandate: MandateEntity): String? =
        if (mandate.listingType != ListingType.SALE || mandate.propertyType != PropertyType.BUILDING) {
            null
        } else {
            listOfNotNull(
                mandate.levels?.let { count(it, "étage", "étages") },
                mandate.units?.let { count(it, "unité", "unités") },
            ).joinToString(" · ").ifEmpty { null }
        }

    // "1 étage", "3 étages": the same rule as the match card's (MatchRules.levels / units).
    private fun count(value: Int, one: String, many: String): String = "$value " + if (value > 1) many else one

    // Ex: "Comptant"; null for a rental, and for no usable answer.
    fun financingType(mandate: MandateEntity): String? =
        if (mandate.listingType == ListingType.SALE) mandate.financingType?.let { FINANCING_TYPES[it] } else null

    // Ex: "Titre foncier · Plan de bornage"; null without documents. "·", never a comma: a document name may contain one.
    fun titleDocuments(mandate: MandateEntity): String? =
        mandate.titleDocuments
            .mapNotNull { TITLE_DOCUMENTS[it] }
            .joinToString(" · ")
            .ifEmpty { null }

    // Ex: "Titre foncier · Plan de bornage"; null without documents, and outside a sale (a rental). A sale declares its
    // ownership documents whatever its property type: a villa's land title counts as much as a land's.
    // "·", never a comma: a document name may contain one.
    fun ownershipDocuments(mandate: MandateEntity): String? =
        if (mandate.listingType == ListingType.SALE) {
            mandate.ownershipDocuments
                .mapNotNull { TITLE_DOCUMENTS[it] }
                .joinToString(" · ")
                .ifEmpty { null }
        } else {
            null
        }

    fun neighbourhoods(mandate: MandateEntity, locationService: LocationService): String? =
        mandate.neighborhoodIds
            .mapNotNull { id -> locationService.findByIdOrNull(id)?.name }
            .joinToString(", ")
            .ifEmpty { null }

    // Where the mandate is, for a subject. Ex: "Bastos, Mvan (Yaounde)", or "Yaounde" without neighbourhoods
    fun place(mandate: MandateEntity, city: String, locationService: LocationService): String {
        val neighbourhoods = neighbourhoods(mandate, locationService) ?: return city
        return if (city.isEmpty()) neighbourhoods else "$neighbourhoods ($city)"
    }

    // The subject of the customer's conversation about the mandate, fixed at the first e-mail and stored: event-free,
    // never the tenant's name, and naming the mandate so two mandates in one place never share it.
    // Ex: "Votre recherche : appartement à Bastos, Mvan (Yaounde) · mandat 12", "Votre bien à Yaounde · mandat 12"
    fun conversationSubject(mandate: MandateEntity, city: String, locationService: LocationService): String {
        val owner = mandate.mandateType == MandateType.LISTING
        val type = if (owner) null else propertyType(mandate)?.lowercase()
        val where = place(mandate, city, locationService).ifBlank { null }
        val subject = (if (owner) "Votre bien" else "Votre recherche") +
            (type?.let { " : $it" } ?: "") +
            (where?.let { " à $it" } ?: "")
        return "$subject · mandat ${mandate.id}"
    }

    // The subject of an agent's conversation about a mandate, fixed at the first e-mail and stored: the customer the
    // mandate serves, the tenant's name and the mandate number. The product owner approved the customer's name here
    // (PRIV-13 deviation, 2026-11-29): the recipient is the mandate's own agent.
    // Ex: "Ndopify: Votre mandat de recherche - Kim Possible - Mandat 12", "Ndopify: Votre mandat de location - …"
    fun agentConversationSubject(mandate: MandateEntity, customerName: String, tenantName: String): String {
        val kind = if (mandate.mandateType == MandateType.LISTING) listingType(mandate).lowercase() else "recherche"
        return "$tenantName: Votre mandat de $kind - $customerName - Mandat ${mandate.id}"
    }

    // Ex: 150 000 FCFA / mois
    fun budget(mandate: MandateEntity, formatter: TenantFormatter): String =
        price(mandate.price, mandate.currencyCode, mandate.pricePeriodicityType, formatter)

    // Ex: 150 000 FCFA / mois, or 25 000 000 FCFA for a sale
    fun price(amount: Long, currencyCode: String, periodicity: PeriodicityType?, formatter: TenantFormatter): String {
        val suffix = PERIODICITIES[periodicity]?.let { " / $it" } ?: ""
        return "${formatter.money(amount, currencyCode)}$suffix"
    }
}
