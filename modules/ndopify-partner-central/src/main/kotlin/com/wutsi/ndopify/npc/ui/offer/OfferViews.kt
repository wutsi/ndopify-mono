package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import com.wutsi.ndopify.npc.ui.listing.ListingViews
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.web.core.service.TenantFormatter
import java.util.Date

/**
 * The offer form's fixed property: its label, its place, the link to the listing and the price the listing asks.
 * When the listing can't be read, [title] keeps its number, [linked] is false and the price is unknown.
 */
data class OfferPropertyView(
    val title: String,
    val place: String?,
    val listingId: Long,
    /** True when the listing could be read: its number is then a link to it. */
    val linked: Boolean,
    /** The listing's asked price in full, with " / mois" for a rental; null when the listing can't be read. */
    val askedPrice: String?,
) {
    /** "Appartement meublé 2 chambres · Bonapriso, Douala". */
    val label: String get() = listOfNotNull(title, place).joinToString(" · ")
}

/**
 * Builds an offer's page from ndopify-server's [Offer]. The property [listing] is secondary: when it can't be read the
 * property line keeps the offer's listing number, and the customer name simply goes out. A draft alone is editable,
 * deletable and sendable; an offer awaiting the buyer before its deadline, or signed by him, is withdrawable; a closed
 * one (refused, withdrawn, expired) offers a new offer on the same match. Every action is only for the mandate's agent
 * ([actor] false for an admin, who reads). The sheet shows its terms and the figures of its announced documents —
 * ndopify-server sends the frozen ones once the offer is sent. The deadline is a date only; the send, the signature,
 * the refusal and the withdrawal show their date and time.
 */
object OfferViews {
    fun of(
        offer: Offer,
        listing: Listing?,
        locations: Map<Long, Location>,
        customerName: String?,
        formatter: TenantFormatter,
        actor: Boolean = true,
        now: Date = Date(),
    ): OfferView {
        val sale = FindPropertyRules.isSale(offer.listingType)
        val draft = offer.status == OfferStatus.DRAFT
        val buyer = offer.signatures.filter { it.role == OfferSignatureRole.BUYER }
        val signature = buyer.lastOrNull { it.decision == OfferSignatureDecision.SIGNED }
        val refusal = buyer.lastOrNull { it.decision == OfferSignatureDecision.REFUSED }
        return OfferView(
            id = offer.id,
            number = offer.number,
            tag = OfferRules.tag(offer.status),
            state = STATES[offer.status] ?: "other",
            typeLabel = OfferRules.typeLabel(offer.listingType),
            listingTitle = listing?.let {
                ListingViews.label(it.propertyType, it.rooms, it.units, it.levels, it.listingType)
            } ?: "Annonce n° ${offer.listingId}",
            place = listing?.let { place(it, locations) },
            listingUrl = "/listings/${offer.listingId}",
            listingId = offer.listingId,
            terms = terms(offer, sale, formatter),
            documents = offer.documents.map { document -> OfferDocumentViews.of(document, formatter) },
            createdAt = formatter.date(offer.createdAt),
            customerName = customerName,
            sentAt = offer.sentAt?.let { dateTime(it, formatter) },
            deadline = offer.deadline?.let { formatter.date(it) },
            withdrawnAt = offer.withdrawnAt?.let { dateTime(it, formatter) },
            buyerSignature = signature?.let {
                OfferSignatureView(
                    legalName = it.legalName,
                    decidedAt = dateTime(it.decidedAt, formatter),
                    hash = it.signatureHash.orEmpty(),
                    qrCodeUrl = it.qrCodeUrl?.ifBlank { null },
                    verifyUrl = it.verifyUrl?.ifBlank { null },
                )
            },
            refusal = refusal?.let {
                OfferRefusalView(dateTime(it.decidedAt, formatter), it.comment?.trim()?.ifEmpty { null })
            },
            editable = actor && draft,
            deletable = actor && draft,
            sendable = actor && draft,
            withdrawable = actor && withdrawable(offer, now),
            reofferUrl = if (actor && !OfferRules.open(offer.status) && offer.status in STATES.keys) {
                "/mandates/${offer.mandateId}/offers/new?match=${offer.matchId}"
            } else {
                null
            },
            mandateId = offer.mandateId,
        )
    }

    /** "9 déc. 2026 à 14:32", in the tenant's formats and time zone. */
    fun dateTime(date: Date, formatter: TenantFormatter): String = "${formatter.date(date)} à ${formatter.time(date)}"

    // An offer past its deadline is no longer withdrawable even before the expiry job closes it: ndopify-server
    // refuses it (OFFER_NOT_WITHDRAWABLE), so the page doesn't offer it.
    private fun withdrawable(offer: Offer, now: Date): Boolean = when (offer.status) {
        OfferStatus.AWAITING_BUYER -> offer.deadline?.let { now.before(it) } ?: true
        OfferStatus.BUYER_SIGNED -> true
        else -> false
    }

    private val STATES: Map<OfferStatus, String> = mapOf(
        OfferStatus.DRAFT to "draft",
        OfferStatus.AWAITING_BUYER to "awaiting",
        OfferStatus.BUYER_SIGNED to "signed",
        OfferStatus.BUYER_REFUSED to "refused",
        OfferStatus.WITHDRAWN to "withdrawn",
        OfferStatus.EXPIRED to "expired",
    )

    /** The form's fixed property from the match's listing. */
    fun property(
        listing: Listing,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
    ): OfferPropertyView = property(listing, listing.id, locations, formatter)

    /**
     * The form's property, [listing] null when it can't be read: the line then keeps the offer's listing number and
     * states no price. A rental's asked price reads "300 000 FCFA / mois", a sale's "250 000 000 FCFA".
     */
    fun property(
        listing: Listing?,
        listingId: Long,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
    ): OfferPropertyView {
        if (listing == null) {
            return OfferPropertyView(
                title = "Annonce n° $listingId",
                place = null,
                listingId = listingId,
                linked = false,
                askedPrice = null,
            )
        }
        val price = if (listing.price > 0) {
            OfferRules.price(Money(listing.price, listing.currencyCode, listing.pricePeriodicityType), formatter)
        } else {
            null
        }
        return OfferPropertyView(
            title = ListingViews.label(
                listing.propertyType,
                listing.rooms,
                listing.units,
                listing.levels,
                listing.listingType,
            ),
            place = place(listing, locations),
            listingId = listing.id,
            linked = true,
            askedPrice = price,
        )
    }

    private fun terms(offer: Offer, sale: Boolean, formatter: TenantFormatter): List<ReviewRowView> {
        val comment = offer.comment?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { ReviewRowView("Commentaire", it, multiline = true) }
        return if (sale) {
            listOfNotNull(
                ReviewRowView("Prix", OfferRules.price(offer.price, formatter)),
                offer.earnestMoney?.takeIf { it.amount > 0 }
                    ?.let { ReviewRowView("Arrhes", OfferRules.price(it, formatter)) },
                comment,
            )
        } else {
            listOfNotNull(
                ReviewRowView("Loyer mensuel", OfferRules.price(offer.price, formatter)),
                offer.advanceRent?.let { ReviewRowView("Avance", months(it)) },
                offer.securityDeposit?.let { ReviewRowView("Caution", months(it)) },
                offer.leaseTerm?.let { ReviewRowView("Durée du bail", "$it mois") },
                comment,
            )
        }
    }

    private fun place(listing: Listing, locations: Map<Long, Location>): String? =
        listOfNotNull(
            listing.neighborhoodId?.let { locations[it]?.name },
            locations[listing.cityId]?.name,
        ).joinToString(", ").ifEmpty { null }

    private fun months(value: Int): String = if (value == 0) "Aucune" else "$value mois"
}
