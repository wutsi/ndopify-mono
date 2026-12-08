package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.dto.MandateDocument
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.npc.ui.document.MandateDocumentLabels
import com.wutsi.ndopify.npc.ui.document.MandateDocumentRules
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.offer.dto.CreateOfferRequest
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.UpdateOfferRequest
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.core.service.TenantFormatter
import java.util.Date

/**
 * The offer form's pure rules: the prefill from a listing or an existing offer, the local validation, and the
 * requests sent to ndopify-server. The offer's property is the accepted match's listing, so neither request names it;
 * the server re-checks every rule and stays authoritative.
 *
 * A rental carries its rent, advance, deposit and lease term; a sale its price and an optional earnest money. The
 * form's fields are the ids the page's error summary and fields use.
 */
object OfferRules {
    /** A comment is 1 000 characters at most. */
    const val MAX_COMMENT = 1000

    /** An advance or a deposit is 24 months at most. */
    const val MAX_MONTHS = 24

    /** The lease terms the form offers: 1 to 12 months. */
    val LEASE_TERMS: IntRange = 1..12

    const val RENT_REQUIRED = "Saisissez un loyer supérieur à 0."
    const val PRICE_REQUIRED = "Saisissez un prix supérieur à 0."
    const val LEASE_TERM_REQUIRED = "Indiquez la durée du bail."
    const val ADVANCE_TOO_LONG = "L'avance ne peut pas dépasser 24 mois."
    const val DEPOSIT_TOO_LONG = "La caution ne peut pas dépasser 24 mois."
    const val COMMENT_TOO_LONG = "Le commentaire dépasse 1 000 caractères."
    const val DOCUMENT_NOT_ELIGIBLE =
        "Retirez la carte nationale d'identité : les pièces d'identité ne sont jamais jointes."

    /**
     * The form pre-filled from a listing, as the approved prototype does: the full amount, a rental's advance and
     * deposit as their months (0 when the listing states none) and its lease term only when it is one the form offers
     * (1 to 12). A sale leaves every rental field empty.
     */
    fun forListing(listing: Listing): OfferForm =
        if (FindPropertyRules.isSale(listing.listingType)) {
            OfferForm(price = MandateLabels.formatNumber(listing.price))
        } else {
            OfferForm(
                rent = MandateLabels.formatNumber(listing.price),
                advanceRent = (listing.advanceRent ?: 0).toString(),
                securityDeposit = (listing.securityDeposit ?: 0).toString(),
                leaseTerm = listing.leaseTerm?.takeIf { it in LEASE_TERMS }?.toString() ?: "",
            )
        }

    /** The form of an existing offer, prefilled in full so an edit changes only what the agent means to. */
    fun forOffer(offer: Offer): OfferForm {
        val rental = !FindPropertyRules.isSale(offer.listingType)
        return OfferForm(
            rent = if (rental) MandateLabels.formatNumber(offer.price.amount) else "",
            price = if (rental) "" else MandateLabels.formatNumber(offer.price.amount),
            advanceRent = if (rental) (offer.advanceRent ?: 0).toString() else "",
            securityDeposit = if (rental) (offer.securityDeposit ?: 0).toString() else "",
            leaseTerm = if (rental) (offer.leaseTerm?.toString() ?: "") else "",
            earnestMoney = if (rental) "" else (offer.earnestMoney?.amount?.let { MandateLabels.formatNumber(it) } ?: ""),
            comment = offer.comment.orEmpty(),
            documentIds = offer.documentIds,
            version = offer.version,
        )
    }

    /**
     * The form's French errors by field id: a rent or price above 0, a rental's lease term (1 to 12), its advance and
     * deposit (0 to 24 months), a comment of 1 000 characters at most, and only the documents the mandate offers
     * ([eligibleIds]). An ineligible id is the identity piece the prototype's error rejects: the server also refuses a
     * foreign or non-extracted document.
     */
    fun errors(form: OfferForm, listing: Listing, eligibleIds: Collection<Long>): Map<String, String> {
        val errors = linkedMapOf<String, String>()
        if (FindPropertyRules.isSale(listing.listingType)) {
            if ((FindPropertyRules.parseAmount(form.price) ?: 0) <= 0) errors["price"] = PRICE_REQUIRED
        } else {
            if ((FindPropertyRules.parseAmount(form.rent) ?: 0) <= 0) errors["rent"] = RENT_REQUIRED
            if (form.leaseTerm.trim().toIntOrNull() !in LEASE_TERMS) errors["leaseTerm"] = LEASE_TERM_REQUIRED
            if ((form.advanceRent.trim().toIntOrNull() ?: 0) !in 0..MAX_MONTHS) {
                errors["advanceRent"] = ADVANCE_TOO_LONG
            }
            if ((form.securityDeposit.trim().toIntOrNull() ?: 0) !in 0..MAX_MONTHS) {
                errors["securityDeposit"] = DEPOSIT_TOO_LONG
            }
        }
        if (form.comment.length > MAX_COMMENT) errors["comment"] = COMMENT_TOO_LONG
        if (form.documentIds.any { it !in eligibleIds }) errors["documentIds"] = DOCUMENT_NOT_ELIGIBLE
        return errors
    }

    /**
     * The create request: the mandate and the accepted match, never a listing (the server derives it). A rental sends
     * its rent and terms, a sale its price and earnest money; a blank optional amount is null.
     */
    fun createRequest(mandateId: Long, matchId: Long, form: OfferForm): CreateOfferRequest =
        CreateOfferRequest(
            mandateId = mandateId,
            matchId = matchId,
            price = amount(form),
            advanceRent = months(form.advanceRent),
            securityDeposit = months(form.securityDeposit),
            leaseTerm = months(form.leaseTerm),
            earnestMoney = FindPropertyRules.parseAmount(form.earnestMoney),
            comment = comment(form),
            documentIds = form.documentIds,
        )

    /** The update request: the offer's terms from the version the agent read; no mandate, match nor listing. */
    fun updateRequest(form: OfferForm): UpdateOfferRequest =
        UpdateOfferRequest(
            version = form.version,
            price = amount(form),
            advanceRent = months(form.advanceRent),
            securityDeposit = months(form.securityDeposit),
            leaseTerm = months(form.leaseTerm),
            earnestMoney = FindPropertyRules.parseAmount(form.earnestMoney),
            comment = comment(form),
            documentIds = form.documentIds,
        )

    /** The mandate's documents an offer may announce: extracted, never an identity piece, in the mandate's order. */
    fun eligible(documents: List<MandateDocument>): List<MandateDocument> =
        documents.filter {
            it.status == DocumentStatus.EXTRACTED && it.type !in MandateDocumentRules.IDENTITY
        }

    /**
     * The badge of [status], as the approved 2026-12-05 prototype tones them (DESIGN.md *Status badges*): `Brouillon`,
     * `Attente client`, `Retirée` and the owner's answer or a competing closure on the listing side are `neutral`
     * (nothing for that side to do); `À transmettre`, `Refusée par votre client` and `Expirée` are `warning` (A's next
     * move). The owner's refusal is `warning` on A's side, which may offer again, and `neutral` on B's
     * ([forListing]). An accepted offer whose deal [closed] reads *Clôturée* `neutral` on A's page; one whose deal
     * [fellThrough] reads *Sans suite* `warning` on A's (A may offer again) and `neutral` on B's; B's page otherwise
     * reads the offer's own status, *Acceptée* `success`, since the owner's acceptance is still what he answered. An
     * unknown status reads as a draft.
     */
    fun tag(
        status: OfferStatus,
        forListing: Boolean = false,
        closed: Boolean = false,
        fallThrough: Boolean = false,
    ): MandateRules.Tag = when {
        fallThrough -> MandateRules.Tag("Sans suite", if (forListing) "neutral" else "warning")
        closed -> MandateRules.Tag("Clôturée", "neutral")
        status == OfferStatus.OWNER_REFUSED -> if (forListing) {
            MandateRules.Tag("Refusée", "neutral")
        } else {
            MandateRules.Tag("Refusée", "warning")
        }
        else -> TAGS[status] ?: TAGS.getValue(OfferStatus.DRAFT)
    }

    /**
     * B's badge on the Espace agent and its received thread: a forwarded offer is B's next move (*À transmettre*,
     * warning), one with the owner is his answer to wait for (*Attente du propriétaire*, info); every other status
     * keeps the shared label ([tag] with [forListing]).
     */
    fun receivedTag(status: OfferStatus): MandateRules.Tag = when (status) {
        OfferStatus.WITH_AGENT -> MandateRules.Tag("À transmettre", "warning")
        OfferStatus.WITH_OWNER -> MandateRules.Tag("Attente du propriétaire", "info")
        else -> tag(status, forListing = true)
    }

    /**
     * The first handoff check a buyer-signed offer fails, in the server's order: the search mandate, the listing
     * mandate, the listing. `"unknown"` when a read failed or when no check fails — a pre-existing buyer-signed offer —
     * and the page then says only that the automatic hand-off to the owner did not happen.
     */
    fun forwardBlocked(
        search: MandateStatus?,
        listingMandate: MandateStatus?,
        listing: ListingStatus?,
    ): String = when {
        search == null || listingMandate == null || listing == null -> "unknown"
        search != MandateStatus.APPROVED -> "search-mandate"
        listingMandate != MandateStatus.APPROVED -> "listing-mandate"
        listing != ListingStatus.PUBLISHED -> "listing-unpublished"
        else -> "unknown"
    }

    /**
     * A fall-through's reason as the page shows it: the approved prototype's short label. An unknown one reads
     * *Autre*, the declaration's *Précisions* saying which.
     */
    fun fallThroughLabel(reason: OfferFallThroughReason?): String = when (reason) {
        OfferFallThroughReason.FINANCING_DECLINED -> "Financement de l'acheteur refusé"
        OfferFallThroughReason.BUYER_WITHDRAWS -> "Le client renonce"
        OfferFallThroughReason.PROPERTY_UNAVAILABLE -> "Le bien n'est plus disponible"
        else -> "Autre"
    }

    /** A refusal's reason as the approved prototype words it; an unknown one reads *Autre*. */
    fun reasonLabel(reason: OfferRefusalReason?): String = when (reason) {
        OfferRefusalReason.PRICE -> "Prix"
        OfferRefusalReason.TERMS -> "Conditions"
        OfferRefusalReason.PROPERTY_UNAVAILABLE -> "Bien indisponible"
        else -> "Autre"
    }

    /**
     * An open offer — a draft, one awaiting the buyer, signed by him, with the listing's agent or the owner — holds
     * its property: the match card offers no new offer. A closed one frees it, except when an acceptance closed it.
     */
    fun open(status: OfferStatus): Boolean = status in OPEN

    /**
     * Whether an accepted offer's deal ended (closed at its price, or fallen through): the offer keeps
     * [OfferStatus.OWNER_APPROVED], so its close date is the end's record, never its status.
     */
    fun ended(status: OfferStatus, closedAt: Date?): Boolean =
        status == OfferStatus.OWNER_APPROVED && closedAt != null

    /** Whether the accepted deal ended by a fall-through: the same end, told apart by its [closeReason]. */
    fun fellThrough(status: OfferStatus, closedAt: Date?, closeReason: OfferCloseReason): Boolean =
        ended(status, closedAt) && closeReason == OfferCloseReason.FALL_THROUGH

    /** "Location" or "Vente". */
    fun typeLabel(listingType: ListingType): String = when (listingType) {
        ListingType.RENTAL -> "Location"
        ListingType.SALE -> "Vente"
        else -> ""
    }

    /** The full amount, the tenant's money; a monthly price adds " / mois". */
    fun price(price: Money, formatter: TenantFormatter): String {
        val amount = if (price.currency.isBlank()) {
            formatter.money(price.amount)
        } else {
            formatter.money(price.amount, price.currency)
        }
        return if (price.periodicity == PeriodicityType.MONTHLY) "$amount / mois" else amount
    }

    /** A document type's French name, shared with the mandate's documents. */
    fun documentLabel(type: DocumentType): String = MandateDocumentLabels.type(type)

    /**
     * The field error of ndopify-server's 400 `HTTP_INVALID_PARAMETER` on [parameter], worded as the form words that
     * field; empty when the form shows no such field (a hand-edited post the page can't correct). The server names the
     * DTO's field, `price`, for a rental's rent as for a sale's price; the page renders it under the field its type shows.
     */
    fun serverError(parameter: String?): Map<String, String> = when (parameter) {
        "price" -> mapOf("price" to PRICE_REQUIRED)
        "rent" -> mapOf("rent" to RENT_REQUIRED)
        "leaseTerm" -> mapOf("leaseTerm" to LEASE_TERM_REQUIRED)
        "advanceRent" -> mapOf("advanceRent" to ADVANCE_TOO_LONG)
        "securityDeposit" -> mapOf("securityDeposit" to DEPOSIT_TOO_LONG)
        "comment" -> mapOf("comment" to COMMENT_TOO_LONG)
        "documentIds" -> mapOf("documentIds" to DOCUMENT_NOT_ELIGIBLE)
        else -> emptyMap()
    }

    private val TAGS: Map<OfferStatus, MandateRules.Tag> =
        mapOf(
            OfferStatus.DRAFT to MandateRules.Tag("Brouillon", "neutral"),
            OfferStatus.AWAITING_BUYER to MandateRules.Tag("Attente client", "neutral"),
            OfferStatus.BUYER_SIGNED to MandateRules.Tag("À transmettre", "warning"),
            OfferStatus.BUYER_REFUSED to MandateRules.Tag("Refusée par votre client", "warning"),
            OfferStatus.WITHDRAWN to MandateRules.Tag("Retirée", "neutral"),
            OfferStatus.EXPIRED to MandateRules.Tag("Expirée", "warning"),
            OfferStatus.WITH_AGENT to MandateRules.Tag("Chez l'agent du bien", "info"),
            OfferStatus.WITH_OWNER to MandateRules.Tag("Chez le propriétaire", "info"),
            OfferStatus.OWNER_APPROVED to MandateRules.Tag("Acceptée", "success"),
            OfferStatus.CLOSED_BY_ACCEPTANCE to MandateRules.Tag("Refusée", "neutral"),
        )

    private val OPEN = setOf(
        OfferStatus.DRAFT,
        OfferStatus.AWAITING_BUYER,
        OfferStatus.BUYER_SIGNED,
        OfferStatus.WITH_AGENT,
        OfferStatus.WITH_OWNER,
    )

    // A rental's rent, a sale's price: only one is filled by the prefill.
    private fun amount(form: OfferForm): Long =
        (FindPropertyRules.parseAmount(form.rent) ?: FindPropertyRules.parseAmount(form.price)) ?: 0

    private fun months(value: String): Int? = value.trim().toIntOrNull()

    private fun comment(form: OfferForm): String? = form.comment.trim().ifEmpty { null }
}
