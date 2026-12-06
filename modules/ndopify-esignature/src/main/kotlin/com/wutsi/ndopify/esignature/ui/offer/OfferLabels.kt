package com.wutsi.ndopify.esignature.ui.offer

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.core.service.TenantFormatter
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException

/**
 * The French words of the buyer's offer page, as Partner Central's offer page words them (`OfferRules`,
 * `ListingViews.label`, `MandateDocumentLabels`, `DocumentFieldLabels`, `DocumentFieldValues`), kept here since the
 * portal has no build-time dependency on Partner Central. One difference: the buyer reads every amount in full
 * (« 450 000 FCFA »), the document figures included, as the approved prototype shows them.
 */
object OfferLabels {
    private val PROPERTY_TYPES: Map<PropertyType, String> = mapOf(
        PropertyType.ROOM to "Chambre",
        PropertyType.STUDIO to "Studio",
        PropertyType.APARTMENT to "Appartement",
        PropertyType.HOUSE to "Maison",
        PropertyType.VILLA to "Villa",
        PropertyType.DUPLEX to "Duplex",
        PropertyType.RETAIL to "Boutique",
        PropertyType.OFFICE to "Bureau",
        PropertyType.INDUSTRIAL to "Entrepôt",
        PropertyType.BUILDING to "Immeuble",
        PropertyType.LAND to "Terrain",
    )

    private val DOCUMENT_TYPES: Map<DocumentType, String> = mapOf(
        DocumentType.NATIONAL_ID to "Carte nationale d'identité",
        DocumentType.PASSPORT to "Passeport",
        DocumentType.LAND_TITLE to "Titre foncier",
        DocumentType.CERTIFICATE_OF_OWNERSHIP to "Certificat de propriété",
        DocumentType.SURVEY_PLAN to "Plan de bornage",
        DocumentType.POWER_OF_ATTORNEY to "Procuration",
        DocumentType.LEASE_CONTRACT to "Contrat de bail",
        DocumentType.UTILITY_BILL to "Facture d'eau ou d'électricité",
        DocumentType.TAX_RECEIPT to "Quittance d'impôt",
        DocumentType.PAY_SLIP to "Bulletin de paie",
        DocumentType.BANK_PRE_APPROVAL to "Accord de principe bancaire",
        DocumentType.PROOF_OF_FUNDS to "Justificatif de fonds",
        DocumentType.OTHER to "Document",
    )

    // Partner Central's messages.properties `document.field.*`
    private val FIELDS: Map<String, String> = mapOf(
        "number" to "Numéro",
        "firstName" to "Prénom(s)",
        "lastName" to "Nom",
        "dateOfBirth" to "Date de naissance",
        "issueDate" to "Date de délivrance",
        "expiryDate" to "Date d'expiration",
        "countryCode" to "Pays",
        "titleNumber" to "Numéro du titre",
        "owners" to "Propriétaires",
        "department" to "Département",
        "arrondissement" to "Arrondissement",
        "locality" to "Localité",
        "surface" to "Surface",
        "parcelReference" to "Référence de la parcelle",
        "coordinates" to "Coordonnées",
        "grantor" to "Mandant",
        "attorney" to "Mandataire",
        "purpose" to "Objet",
        "notary" to "Notaire",
        "holderName" to "Titulaire",
        "address" to "Adresse",
        "provider" to "Fournisseur",
        "title" to "Titre",
        "summary" to "Résumé",
        "employerName" to "Employeur",
        "employeeName" to "Salarié",
        "payMonth" to "Mois de paie",
        "grossSalary" to "Salaire brut",
        "netSalary" to "Salaire net",
        "bankName" to "Banque",
        "beneficiaries" to "Bénéficiaires",
        "amount" to "Montant",
        "validityDate" to "Valable jusqu'au",
        "amountKind" to "Nature du montant",
        "accountHolder" to "Titulaire du compte",
        "statementDate" to "Date du relevé",
        "accountLast4" to "Compte",
    )
    private const val FIELD_UNKNOWN = "Autre donnée"

    private const val CURRENCY = "currency"
    private val DATES = setOf("issueDate", "expiryDate", "validityDate", "statementDate", "dateOfBirth")
    private val AMOUNTS = setOf("amount", "grossSalary", "netSalary")
    private val AMOUNT_KINDS = mapOf("BALANCE" to "Solde", "CERTIFIED" to "Attesté")

    fun typeLabel(listingType: ListingType): String = when (listingType) {
        ListingType.RENTAL -> "Location"
        ListingType.SALE -> "Vente"
        else -> ""
    }

    /** The owner's refusal reasons, in the approved prototype's order, [OfferRefusalReason.UNKNOWN] left out. */
    fun refusalReasons(): List<OfferReasonView> = listOf(
        OfferReasonView(OfferRefusalReason.PRICE.name, "Prix"),
        OfferReasonView(OfferRefusalReason.TERMS.name, "Conditions"),
        OfferReasonView(OfferRefusalReason.PROPERTY_UNAVAILABLE.name, "Bien indisponible"),
        OfferReasonView(OfferRefusalReason.OTHER.name, "Autre"),
    )

    /** "Appartement · 2 chambres · Bonapriso, Douala"; "Annonce n° {listingId}" when the listing can't be read. */
    fun property(listing: Listing?, listingId: Long, locations: Map<Long, Location>): String {
        listing ?: return "Annonce n° $listingId"

        val type = PROPERTY_TYPES[listing.propertyType] ?: "Bien"
        val details = if (listing.propertyType == PropertyType.BUILDING && listing.listingType == ListingType.SALE) {
            listOf(
                type,
                listing.units?.let { plural(it, "unité", "unités") } ?: "Nombre d'unités non précisé",
                listing.levels?.let { plural(it, "étage", "étages") } ?: "Nombre d'étages non précisé",
            )
        } else {
            listOfNotNull(type, listing.rooms?.let { plural(it, "chambre", "chambres") })
        }
        val place = listOfNotNull(listing.neighborhoodId?.let { locations[it]?.name }, locations[listing.cityId]?.name)
            .joinToString(", ")
            .ifEmpty { null }
        return (details + listOfNotNull(place)).joinToString(" · ")
    }

    /** The full amount, the tenant's money; a monthly price adds " / mois". */
    fun price(price: Money, formatter: TenantFormatter): String {
        val amount = if (price.currency.isBlank()) formatter.money(price.amount) else formatter.money(price.amount, price.currency)
        return if (price.periodicity == PeriodicityType.MONTHLY) "$amount / mois" else amount
    }

    fun months(value: Int): String = if (value == 0) "Aucune" else "$value mois"

    fun documentType(type: DocumentType): String = DOCUMENT_TYPES[type] ?: DOCUMENT_TYPES.getValue(DocumentType.OTHER)

    /** "Salaire net : 450 000 FCFA" per field read, the document's currency being the amounts' unit, never a row. */
    fun figures(fields: List<DocumentField>, formatter: TenantFormatter): List<String> {
        val currency = fields.firstOrNull { it.key == CURRENCY }?.value
        return fields
            .filter { it.key != CURRENCY && !it.value.isNullOrBlank() }
            .map { "${FIELDS[it.key] ?: FIELD_UNKNOWN} : ${value(it.key, it.value.orEmpty(), currency, formatter)}" }
    }

    // As Partner Central's DocumentFieldValues, amounts in full; a value it can't parse reads as sent
    private fun value(key: String, value: String, currency: String?, formatter: TenantFormatter): String = when {
        key in DATES -> parse(value) { formatter.date(LocalDate.parse(it)) }
        key == "payMonth" -> parse(value) {
            formatter.date(YearMonth.parse(it).atDay(1), "MMMM yyyy").replaceFirstChar { c -> c.uppercaseChar() }
        }
        key in AMOUNTS -> try {
            val amount = BigDecimal(value).toLong()
            if (currency.isNullOrBlank()) formatter.money(amount) else formatter.money(amount, currency)
        } catch (ex: NumberFormatException) {
            value
        }
        key == "accountLast4" -> if (value.matches(Regex("\\d{4}"))) "•••• $value" else value
        key == "surface" -> value.toLongOrNull()?.let { formatter.count(it) + " m²" } ?: value
        key == "amountKind" -> AMOUNT_KINDS[value] ?: value
        else -> value
    }

    private fun parse(value: String, format: (String) -> String): String =
        try {
            format(value)
        } catch (ex: DateTimeParseException) {
            value
        }

    private fun plural(count: Int, one: String, many: String): String = "$count " + if (count > 1) many else one
}
