package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import com.wutsi.ndopify.mandate.server.service.MandateDocumentLabels
import com.wutsi.ndopify.offer.dto.OfferDocument
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferSignatureEntity
import com.wutsi.ndopify.offer.server.mapper.OfferMapper
import com.wutsi.ndopify.platform.qrcode.QrCodes
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException
import java.util.Base64

/**
 * Builds the final PDF's view ([OfferFinalPdfView]) from an answered offer: its frozen terms and the snapshot's
 * documents (never the mandate's live ones), the two parties with their legal names, e-mail addresses and masked
 * mandate identities, the property's published description, the buyer's signature and the owner's answer. One
 * document for both customers. The identity arguments are the masked labels [OfferPartyIdentityService] read from
 * each party's mandate; the full number never reaches this class.
 * Every date and amount goes through the tenant's [TenantFormatter]; document figures are the snapshot
 * [DocumentField]s keyed as Partner Central shows them, with full amounts on the PDF. Each signature's QR code is
 * built during rendering from [OfferMapper.verifyUrl] (a data URI, nothing fetched); a refusal, and a relayed
 * refusal, carry none.
 */
@Component
class OfferFinalPdfLabels(
    private val locationService: LocationService,
    private val mapper: OfferMapper,
) {
    companion object {
        private const val RELAYED_DECLARATION =
            "Refus déclaré par l'agent du bien, pour le compte du propriétaire."
        private const val DOCUMENTS_NOTE =
            "Données extraites des documents du mandat. L'original a été présenté en main propre ; " +
                "aucune pièce d'identité n'est incluse."

        private const val CURRENCY = "currency"
        private val DATES = setOf("issueDate", "expiryDate", "validityDate", "statementDate", "dateOfBirth")
        private val AMOUNTS = setOf("amount", "grossSalary", "netSalary")
        private val AMOUNT_KINDS = mapOf("BALANCE" to "Solde", "CERTIFIED" to "Attesté")

        // The French words of the extracted fields, keyed as Partner Central's DocumentFieldLabels: the same
        // keys, read here because the server cannot depend on that app. The identity document's `number` never
        // reaches a snapshot; a land title's is `titleNumber`.
        private val FIELD_LABELS = mapOf(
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

        private val REFUSAL_REASONS = mapOf(
            OfferRefusalReason.PRICE to "Prix",
            OfferRefusalReason.TERMS to "Conditions",
            OfferRefusalReason.PROPERTY_UNAVAILABLE to "Bien indisponible",
            OfferRefusalReason.OTHER to "Autre",
        )
    }

    fun view(
        offer: OfferEntity,
        listing: ListingEntity,
        buyer: OfferSignatureEntity,
        owner: OfferSignatureEntity,
        tenant: TenantEntity,
        documents: List<OfferDocument>,
        buyerIdentity: String? = null,
        ownerIdentity: String? = null,
    ): OfferFinalPdfView {
        val formatter = TenantFormatter(tenant)
        val sale = listing.listingType == ListingType.SALE
        val refused = owner.decision == OfferSignatureDecision.REFUSED

        return OfferFinalPdfView(
            tenantName = tenant.name,
            title = if (sale) "Offre de vente" else "Offre de location",
            documentDate = formatter.date(owner.decidedAt),
            offerNumber = offer.number,
            parties = parties(buyer, owner, buyerIdentity, ownerIdentity),
            property = property(listing, sale, formatter),
            terms = terms(offer, sale, formatter),
            documents = documents.map { document(it, tenant, formatter) },
            hasDocuments = documents.isNotEmpty(),
            buyerSignature = buyerSignature(buyer, offer, tenant, formatter),
            ownerSignature = ownerSignature(owner, offer, tenant, formatter),
            disclaimer = disclaimer(tenant.name, refused),
            documentsNote = DOCUMENTS_NOTE,
        )
    }

    private fun disclaimer(tenantName: String, refused: Boolean): String {
        val intro = "Document généré par $tenantName. Une copie est envoyée à chaque client. "
        return if (refused) {
            intro + "Le refus met fin à cette offre ; l'agent de l'acheteur peut en proposer une nouvelle. " +
                "Ce document est le relevé de l'accord des parties ; il ne constitue ni un contrat de location " +
                "ni un contrat de vente."
        } else {
            intro + "Ce document est le relevé de l'accord des parties ; il ne constitue ni un contrat de location " +
                "ni un contrat de vente."
        }
    }

    private fun parties(
        buyer: OfferSignatureEntity,
        owner: OfferSignatureEntity,
        buyerIdentity: String?,
        ownerIdentity: String?,
    ): List<OfferFinalPdfParty> =
        listOf(
            OfferFinalPdfParty("Acheteur", buyer.legalName.trim(), buyer.legalEmail.trim(), buyerIdentity),
            OfferFinalPdfParty("Propriétaire", owner.legalName.trim(), owner.legalEmail.trim(), ownerIdentity),
        )

    private fun terms(offer: OfferEntity, sale: Boolean, formatter: TenantFormatter): List<OfferFinalPdfRow> {
        val terms = mutableListOf<OfferFinalPdfRow>()
        if (sale) {
            terms += OfferFinalPdfRow("Prix", formatter.money(offer.price, offer.currencyCode))
        } else {
            terms += OfferFinalPdfRow(
                "Loyer mensuel",
                MandateMailLabels.price(offer.price, offer.currencyCode, offer.pricePeriodicityType, formatter),
            )
            months(offer.advanceRent)?.let { terms += OfferFinalPdfRow("Avance", it) }
            months(offer.securityDeposit)?.let { terms += OfferFinalPdfRow("Caution", it) }
            months(offer.leaseTerm)?.let { terms += OfferFinalPdfRow("Durée du bail", it) }
        }
        offer.earnestMoney?.let { terms += OfferFinalPdfRow("Arrhes", formatter.money(it, offer.currencyCode)) }
        offer.comment?.ifBlank { null }?.let { terms += OfferFinalPdfRow("Commentaire", it) }
        return terms
    }

    // The deposit, advance and lease term are numbers of months; a legacy 0 is none of them
    private fun months(value: Int?): String? = value?.takeIf { it > 0 }?.let { "$it mois" }

    private fun property(
        listing: ListingEntity,
        sale: Boolean,
        formatter: TenantFormatter,
    ): List<OfferFinalPdfRow> {
        val rows = mutableListOf<OfferFinalPdfRow>()
        listing.id?.let { rows += OfferFinalPdfRow("Annonce", "n° $it") }
        (listing.title?.ifBlank { null } ?: MandateMailLabels.propertyType(listing.propertyType))
            ?.let { rows += OfferFinalPdfRow("Titre", it) }
        address(listing)?.let { rows += OfferFinalPdfRow("Adresse", it) }
        rows += OfferFinalPdfRow(
            if (sale) "Prix demandé" else "Loyer demandé",
            MandateMailLabels.price(listing.price, listing.currencyCode, listing.pricePeriodicityType, formatter),
        )
        if (!sale) {
            months(listing.advanceRent)?.let { rows += OfferFinalPdfRow("Avance", it) }
            months(listing.securityDeposit)?.let { rows += OfferFinalPdfRow("Caution", it) }
            months(listing.effectiveLeaseTerm())?.let { rows += OfferFinalPdfRow("Durée du bail", it) }
        }
        listing.availableFrom?.let { rows += OfferFinalPdfRow("Disponible le", formatter.date(it)) }
        return rows
    }

    // The neighbourhood and city, then the landmark: null when none is known, so the row prints nothing
    private fun address(listing: ListingEntity): String? {
        val place = listOfNotNull(
            listing.neighborhoodId?.let { locationService.findByIdOrNull(it)?.name?.ifBlank { null } },
            locationService.findByIdOrNull(listing.cityId)?.name?.ifBlank { null },
        ).joinToString(", ").ifBlank { null }
        val landmark = listing.landmark?.trim()?.ifBlank { null }?.let { "près de $it" }
        return listOfNotNull(place, landmark).joinToString(" — ").ifBlank { null }
    }

    // A data URI built while rendering from the signature's public check page: null without a hash or a portal URL
    private fun qrCode(tenant: TenantEntity, offerId: Long, hash: String?): String? =
        hash?.let { mapper.verifyUrl(tenant.eSignaturePortalUrl, offerId, it) }
            ?.let { "data:image/png;base64," + Base64.getEncoder().encodeToString(QrCodes.png(it)) }

    private fun document(
        document: OfferDocument,
        tenant: TenantEntity,
        formatter: TenantFormatter,
    ): OfferFinalPdfDocument {
        val type = MandateDocumentLabels.title(document.type)
        val currency = document.fields.firstOrNull { field -> field.key == CURRENCY }
            ?.value?.ifBlank { null } ?: tenant.currencyCode
        return OfferFinalPdfDocument(
            type = type,
            title = document.title.ifBlank { null }?.takeIf { it != type },
            figures = document.fields
                .filter { field -> field.key != CURRENCY && !field.value.isNullOrBlank() }
                .map { field -> "${FIELD_LABELS[field.key] ?: FIELD_UNKNOWN} : ${figure(field, currency, formatter)}" },
        )
    }

    // A figure as the PDF prints it; one it can't parse (an older payload, a value the AI wrote in words) reads
    // as sent, never dropped
    private fun figure(field: DocumentField, currency: String, formatter: TenantFormatter): String {
        val value = field.value!!
        return when {
            field.key in DATES -> try {
                formatter.date(LocalDate.parse(value))
            } catch (ex: DateTimeParseException) {
                value
            }

            field.key == "payMonth" -> try {
                formatter.month(YearMonth.parse(value))
            } catch (ex: DateTimeParseException) {
                value
            }

            field.key in AMOUNTS -> try {
                formatter.money(BigDecimal(value).toLong(), currency)
            } catch (ex: NumberFormatException) {
                value
            }

            field.key == "accountLast4" -> if (value.matches(Regex("\\d{4}"))) "•••• $value" else value
            field.key == "surface" -> if (value.endsWith("m²")) value else "$value m²"
            field.key == "amountKind" -> AMOUNT_KINDS[value] ?: value
            else -> value
        }
    }

    private fun buyerSignature(
        buyer: OfferSignatureEntity,
        offer: OfferEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
    ): OfferFinalPdfSignature =
        OfferFinalPdfSignature(
            label = "Accord de l'acheteur",
            decision = null,
            tone = "",
            reason = null,
            comment = null,
            decidedAt = "${formatter.date(buyer.decidedAt)} à ${formatter.time(buyer.decidedAt)}",
            declaration = null,
            hash = buyer.signatureHash,
            qrCodeDataUri = qrCode(tenant, offer.id ?: -1, buyer.signatureHash),
        )

    private fun ownerSignature(
        owner: OfferSignatureEntity,
        offer: OfferEntity,
        tenant: TenantEntity,
        formatter: TenantFormatter,
    ): OfferFinalPdfSignature {
        val refused = owner.decision == OfferSignatureDecision.REFUSED
        val hash = if (!refused) owner.signatureHash else null
        return OfferFinalPdfSignature(
            label = "Décision du propriétaire",
            decision = when (owner.decision) {
                OfferSignatureDecision.SIGNED -> "Approuvée"
                OfferSignatureDecision.REFUSED -> "Refusée"
                else -> null
            },
            tone = if (refused) "refused" else "approved",
            reason = if (refused) owner.reason?.let { REFUSAL_REASONS[it] } else null,
            comment = if (refused) owner.comment?.ifBlank { null } else null,
            decidedAt = formatter.date(owner.decidedAt),
            declaration = if (owner.relayed) RELAYED_DECLARATION else null,
            hash = hash,
            qrCodeDataUri = qrCode(tenant, offer.id ?: -1, hash),
        )
    }
}
