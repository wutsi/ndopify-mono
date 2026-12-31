package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.npc.ui.agent.AgentCardView
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import com.wutsi.ndopify.npc.ui.listing.ListingViews
import com.wutsi.ndopify.npc.ui.listing.PublishedListingViews
import com.wutsi.ndopify.npc.ui.listing.SpecView
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.core.service.TenantFormatter
import java.util.Date

/**
 * The offer form's fixed property: its label, its place, the link to the listing and the price the listing asks.
 * When the listing can't be read, [title] keeps its number, [linked] is false and the price is unknown.
 *
 * #591: beside [askedPrice]'s full figure, the listing's asks for the live comparison — the raw asked amount and
 * its period (what the delta script reads), and each rental term's asking figure in words. A term the listing
 * doesn't state stays null, so its field carries no ask; a sale asks its price only.
 */
data class OfferPropertyView(
    val title: String,
    val place: String?,
    val listingId: Long,
    /** True when the listing could be read: its number is then a link to it. */
    val linked: Boolean,
    /** The listing's asked price in full, with " / mois" for a rental; null when the listing can't be read. */
    val askedPrice: String?,
    /** The listing's asked amount, raw; null when unknown or not positive. */
    val askedPriceValue: Long? = null,
    /** " / mois" for a rental's asked price, "" for a sale's; null when the listing can't be read. */
    val askedPricePeriod: String? = null,
    /** The listing's asked advance ("3 mois", "Pas d'avance"); null when it states none, and on a sale. */
    val askedAdvance: String? = null,
    /** The listing's asked caution ("2 mois", "Pas de caution"); null when it states none, and on a sale. */
    val askedDeposit: String? = null,
    /** The listing's asked lease term ("12 mois"); null when it states none, and on a sale. */
    val askedLeaseTerm: String? = null,
) {
    /** "Appartement meublé 2 chambres · Bonapriso, Douala". */
    val label: String get() = listOfNotNull(title, place).joinToString(" · ")
}

/**
 * The form's static signed delta (#591): [amount] is the compact signed figure in the tenant's format ("-65K FCFA /
 * mois", "+20K FCFA / mois"), [tone] its direction for colour ("below" / "above") — the sign, never the colour
 * alone, states the direction. The page script restates the same figure as the agent types (WEB-1: without it,
 * this server-rendered one stays).
 */
data class OfferPriceDeltaView(
    val amount: String,
    val tone: String,
)

/**
 * Builds an offer's page from ndopify-server's [Offer]. The property [listing] is secondary: when it can't be read the
 * property line keeps the offer's listing number, and the customer name simply goes out. A draft alone is editable,
 * deletable and sendable; an offer awaiting the buyer before its deadline, or signed by him, is withdrawable, and
 * while he awaits the buyer before the deadline its agent may resend the buyer's e-mail (#920); a closed one (refused,
 * withdrawn, expired) offers a new offer on the same match. Every action is only for the mandate's agent
 * ([actor] false for an admin, who reads). The sheet shows its terms and the figures of its announced documents —
 * ndopify-server sends the frozen ones once the offer is sent. The deadline is a date only; the send, the signature,
 * the refusal and the withdrawal show their date and time. The state panel keeps only the offer's own dates; the
 * owner's approval keeps his name and date ([OfferSignatureView], no proof — #629).
 *
 * An accepted offer is `closed` once its deal closed at its price ([Offer.closedAt]): it then reads *Clôturée* on A's
 * page and takes no action. [underOffer] is the search mandate's `UNDER_OFFER`: only then does the page offer the close
 * ([closeable]), and only to A ([actor]). A buyer-signed offer is A's to forward to the listing's agent only when the
 * signature's automatic hand-off to the owner failed ([forwardable]).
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
        listingAgent: Boolean = false,
        searchActive: Boolean = true,
        searchUnderOffer: Boolean = false,
        forwardBlocked: String? = null,
        sellerAgent: AgentCardView? = null,
        buyerAgent: AgentCardView? = null,
        agentId: Long = -1,
        listingSideActive: Boolean = false,
    ): OfferView {
        val sale = FindPropertyRules.isSale(offer.listingType)
        val draft = offer.status == OfferStatus.DRAFT
        val buyer = offer.signatures.filter { it.role == OfferSignatureRole.BUYER }
        val signature = buyer.lastOrNull { it.decision == OfferSignatureDecision.SIGNED }
        val refusal = buyer.lastOrNull { it.decision == OfferSignatureDecision.REFUSED }
        val owner = offer.signatures.filter { it.role == OfferSignatureRole.OWNER }
        val ownerSignature = owner.lastOrNull { it.decision == OfferSignatureDecision.SIGNED }
        val ownerRefusal = owner.lastOrNull { it.decision == OfferSignatureDecision.REFUSED }
        // The accepted offer stays OWNER_APPROVED after the close or the fall-through: closedAt alone tells the deal
        // is over, and closeReason tells which end it was.
        val ended = OfferRules.ended(offer.status, offer.closedAt)
        val fallThrough = OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)
        val closed = ended && !fallThrough
        return OfferView(
            id = offer.id,
            number = offer.number,
            tag = OfferRules.tag(offer.status, forListing = listingAgent, closed = closed, fallThrough = fallThrough),
            state = when {
                fallThrough -> "sans-suite"
                closed -> "closed"
                else -> STATES[offer.status] ?: "other"
            },
            typeLabel = OfferRules.typeLabel(offer.listingType),
            sale = sale,
            listingTitle = listing?.let {
                ListingViews.label(it.propertyType, it.rooms, it.units, it.levels, it.listingType)
            } ?: "Annonce n° ${offer.listingId}",
            place = listing?.let { place(it, locations) },
            listingUrl = "/listings/${offer.listingId}",
            listingId = offer.listingId,
            parties = parties(offer, sale, customerName, sellerAgent, buyerAgent, agentId),
            terms = terms(offer, sale, formatter),
            documents = offer.documents.map { document -> OfferDocumentViews.of(document, formatter) },
            listing = listing?.let { listingView(it, formatter) },
            price = OfferRules.price(offer.price, formatter),
            createdAt = formatter.date(offer.createdAt),
            customerName = customerName,
            sentAt = offer.sentAt?.let { dateTime(it, formatter) },
            deadline = offer.deadline?.let { formatter.date(it) },
            ownerDeadline = offer.ownerDeadline?.let { formatter.date(it) },
            expiredByOwner = offer.status == OfferStatus.EXPIRED && offer.transmittedAt != null,
            withdrawnAt = offer.withdrawnAt?.let { dateTime(it, formatter) },
            buyerApprovedAt = signature?.let { formatter.date(it.decidedAt) },
            refusal = refusal?.let {
                OfferRefusalView(dateTime(it.decidedAt, formatter), it.comment?.trim()?.ifEmpty { null })
            },
            forwardedAt = offer.forwardedAt?.let { dateTime(it, formatter) },
            transmittedAt = offer.transmittedAt?.let { dateTime(it, formatter) },
            ownerSignature = ownerSignature?.let { signatureView(it, formatter) },
            ownerApprovedAt = ownerSignature?.let { formatter.date(it.decidedAt) },
            ownerRefusal = ownerRefusal?.let { refusalView(it, formatter) },
            closeReasonLabel = closeReasonLabel(offer, listingAgent),
            closedAt = offer.closedAt?.let { dateTime(it, formatter) },
            closedOn = if (closed) offer.closedAt?.let { formatter.date(it) } else null,
            fallThroughReasonLabel = if (fallThrough) OfferRules.fallThroughLabel(offer.fallThroughReason) else null,
            fallThroughComment = if (fallThrough) offer.fallThroughComment?.trim()?.ifEmpty { null } else null,
            editable = actor && draft,
            deletable = actor && draft,
            sendable = actor && draft,
            withdrawable = actor && withdrawable(offer, now),
            resendable = actor && offer.status == OfferStatus.AWAITING_BUYER &&
                (offer.deadline?.let { now.before(it) } ?: true),
            forwardable = actor && offer.status == OfferStatus.BUYER_SIGNED,
            forwardBlocked = if (offer.status == OfferStatus.BUYER_SIGNED) forwardBlocked else null,
            listingSide = listingSide(offer, sale, customerName, active = actor && listingAgent && listingSideActive),
            closeable = actor && searchUnderOffer && !ended && offer.status == OfferStatus.OWNER_APPROVED,
            fallThroughable = actor && searchUnderOffer && !ended && offer.status == OfferStatus.OWNER_APPROVED,
            selfListing = actor && listingAgent,
            reofferUrl = reofferUrl(offer, actor, searchActive, fallThrough),
            mandateId = offer.mandateId,
        )
    }

    /**
     * The owner's approval as a page shows it: his legal name and approval date and time, no proof (#629 — the
     * *Signature* section and its QR/hash stay on the e-signature portal).
     */
    internal fun signatureView(
        signature: com.wutsi.ndopify.offer.dto.OfferSignature,
        formatter: TenantFormatter,
    ) = OfferSignatureView(
        legalName = signature.legalName,
        decidedAt = dateTime(signature.decidedAt, formatter),
    )

    /**
     * The offer's parties (#629), in order: the owner, the owner's agent, the buyer (a renter for a rental), the
     * buyer's agent — the owner's rows read the same for both kinds. The customers always show; the signed-in agent's
     * row ([agentId]) is omitted (both agents on an own-inventory offer, neither for an admin). An agent whose read
     * failed reads *un autre agent*; an agent id the payload doesn't carry (-1) shows only when its card was loaded.
     */
    internal fun parties(
        offer: Offer,
        sale: Boolean,
        buyerName: String?,
        sellerAgent: AgentCardView?,
        buyerAgent: AgentCardView?,
        agentId: Long,
    ): List<OfferPartyView> {
        val rows = mutableListOf<OfferPartyView>()
        offer.sellerName.trim().ifEmpty { null }?.let { name ->
            rows += OfferPartyView("Propriétaire", name)
        }
        agentRow(rows, "Agent du propriétaire", offer.sellerAgentId, sellerAgent, agentId)
        (buyerName?.trim()?.ifEmpty { null } ?: offer.customerName.trim().ifEmpty { null })?.let { name ->
            rows += OfferPartyView(if (sale) "Acheteur" else "Locataire", name)
        }
        agentRow(rows, "Agent de l'acheteur", offer.buyerAgentId, buyerAgent, agentId)
        return rows
    }

    private fun agentRow(
        rows: MutableList<OfferPartyView>,
        role: String,
        id: Long,
        agent: AgentCardView?,
        agentId: Long,
    ) {
        if (id > 0 && id == agentId) return
        if (id <= 0 && agent == null) return
        rows += OfferPartyView(role, agent?.name ?: "un autre agent", agent?.whatsappUrl)
    }

    /** The listing as the offer page compares it (#591): its current facts and asking figures. Shared by both pages. */
    internal fun listingView(listing: Listing, formatter: TenantFormatter): OfferListingView =
        OfferListingView(
            facts = PublishedListingViews.facts(listing, formatter),
            asks = listingAsks(listing, formatter),
            url = "/listings/${listing.id}",
        )

    internal fun refusalView(refusal: com.wutsi.ndopify.offer.dto.OfferSignature, formatter: TenantFormatter) =
        OfferRefusalView(
            decidedAt = dateTime(refusal.decidedAt, formatter),
            comment = refusal.comment?.trim()?.ifEmpty { null },
            reasonLabel = OfferRules.reasonLabel(refusal.reason),
            relayed = refusal.relayed,
            relayedBy = refusal.relayedBy?.ifBlank { null },
        )

    /**
     * A's new offer on the same accepted match: only after a refusal (the buyer's or the owner's), an expiry, a
     * withdrawal or a [fallThrough], and only while the search still stands. An acceptance or a competing closure
     * never reopens it, and a close by #520 is never reofferable.
     */
    private fun reofferUrl(offer: Offer, actor: Boolean, searchActive: Boolean, fallThrough: Boolean): String? =
        if (actor && searchActive && (offer.status in REOFFERABLE || fallThrough)) {
            "/mandates/${offer.mandateId}/offers/new?match=${offer.matchId}"
        } else {
            null
        }

    /** A closure names the side that accepted: the buyer's own other offer, or another buyer's. */
    private fun closeReasonLabel(offer: Offer, listingAgent: Boolean): String? = when (offer.closeReason) {
        OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER -> "Votre client a accepté une autre offre"
        OfferCloseReason.OTHER_OFFER_ACCEPTED -> if (listingAgent) {
            "Votre propriétaire a accepté une autre offre"
        } else {
            "Une autre offre a été acceptée"
        }
        else -> null
    }

    /** "9 déc. 2026 à 14:32", in the tenant's formats and time zone. */
    fun dateTime(date: Date, formatter: TenantFormatter): String = "${formatter.date(date)} à ${formatter.time(date)}"

    // An offer past its deadline is no longer withdrawable even before the expiry job closes it: ndopify-server
    // refuses it (OFFER_NOT_WITHDRAWABLE), so the page doesn't offer it. A forwarded offer is still A's until B
    // transmits it to the owner.
    private fun withdrawable(offer: Offer, now: Date): Boolean = when (offer.status) {
        OfferStatus.AWAITING_BUYER -> offer.deadline?.let { now.before(it) } ?: true
        OfferStatus.BUYER_SIGNED, OfferStatus.WITH_AGENT -> true
        else -> false
    }

    /** #959: the heading of the listing side's block on a same-Agent offer (the approved prototype's copy). */
    const val LISTING_SIDE_HEADING = "Côté annonce"

    /**
     * The listing side's block on a same-Agent offer (#959): the listing's Agent's next step or answer, on the
     * Buyer's Agent's page, only while the listing mandate is active ([active]). The buyer is named as the page names
     * it ([buyerName]); the owner's word follows the listing type (*vendeur* on a sale, *propriétaire* on a rental).
     */
    private fun listingSide(
        offer: Offer,
        sale: Boolean,
        buyerName: String?,
        active: Boolean,
    ): OfferListingSideView? {
        if (!active) return null
        val owner = if (sale) "vendeur" else "propriétaire"
        val fallThrough = OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)
        return when {
            offer.status == OfferStatus.WITH_AGENT -> OfferListingSideView(
                heading = LISTING_SIDE_HEADING,
                body = "L'envoi automatique au propriétaire n'a pas eu lieu. L'acheteur " +
                    (buyerName ?: offer.customerName.trim()) +
                    " a signé l'offre : transmettez-la à votre $owner, qui répond depuis le lien reçu par e-mail.",
                action = "transmit",
                actionLabel = "Transmettre au $owner",
            )
            offer.status == OfferStatus.WITH_OWNER -> OfferListingSideView(
                heading = LISTING_SIDE_HEADING,
                body = "La réponse de votre $owner est attendue.",
                action = "resend",
                actionLabel = "Renvoyer l'e-mail",
            )
            offer.status == OfferStatus.OWNER_APPROVED && offer.closedAt == null && !fallThrough ->
                OfferListingSideView(
                    heading = LISTING_SIDE_HEADING,
                    body = "L'annonce reste visible et visitable sous offre, sans accepter d'offres.",
                    linkLabel = "Voir l'annonce sous offre",
                    linkUrl = "/listings/${offer.listingId}",
                )
            else -> null
        }
    }

    private val STATES: Map<OfferStatus, String> = mapOf(
        OfferStatus.DRAFT to "draft",
        OfferStatus.AWAITING_BUYER to "awaiting",
        OfferStatus.BUYER_SIGNED to "signed",
        OfferStatus.BUYER_REFUSED to "refused",
        OfferStatus.WITHDRAWN to "withdrawn",
        OfferStatus.EXPIRED to "expired",
        OfferStatus.WITH_AGENT to "with-agent",
        OfferStatus.WITH_OWNER to "with-owner",
        OfferStatus.OWNER_APPROVED to "owner-approved",
        OfferStatus.OWNER_REFUSED to "owner-refused",
        OfferStatus.CLOSED_BY_ACCEPTANCE to "closed-by-acceptance",
    )

    /** A's new offer is possible after a refusal only; an acceptance and a competing closure never free the match. */
    private val REOFFERABLE: Set<OfferStatus> = setOf(
        OfferStatus.BUYER_REFUSED,
        OfferStatus.EXPIRED,
        OfferStatus.WITHDRAWN,
        OfferStatus.OWNER_REFUSED,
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
        val sale = FindPropertyRules.isSale(listing.listingType)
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
            askedPriceValue = listing.price.takeIf { it > 0 },
            askedPricePeriod = if (listing.pricePeriodicityType == PeriodicityType.MONTHLY) " / mois" else "",
            askedAdvance = if (sale) {
                null
            } else {
                listing.advanceRent?.let { if (it > 0) "$it mois" else "Pas d'avance" }
            },
            askedDeposit = if (sale) {
                null
            } else {
                listing.securityDeposit?.let { if (it > 0) "$it mois" else "Pas de caution" }
            },
            askedLeaseTerm = if (sale) null else listing.leaseTerm?.let { "$it mois" },
        )
    }

    /**
     * The signed compact delta between what the agent is typing ([form]'s rent, or its price on a sale) and the
     * listing's asking price (#591): null when there's nothing to compare — no readable listing, no positive ask,
     * an empty or non-numeric figure, or a figure equal to the ask (the delta is then hidden).
     */
    fun priceDelta(form: OfferForm, listing: Listing?, formatter: TenantFormatter): OfferPriceDeltaView? {
        if (listing == null || listing.price <= 0) return null
        val sale = FindPropertyRules.isSale(listing.listingType)
        val typed = FindPropertyRules.parseAmount(if (sale) form.price else form.rent) ?: return null
        val diff = typed - listing.price
        if (diff == 0L) return null
        val period = if (listing.pricePeriodicityType == PeriodicityType.MONTHLY) " / mois" else ""
        return OfferPriceDeltaView(
            amount = (if (diff < 0) "-" else "+") +
                formatter.compactMoney(kotlin.math.abs(diff), listing.currencyCode) + period,
            tone = if (diff < 0) "below" else "above",
        )
    }

    /**
     * The listing's asking figures as the offer page compares them (#591): the price every time, then a rental's
     * advance, caution and lease term — each omitted when the listing doesn't state it, a sale's never invented.
     * These are the listing's current figures; the offer's frozen terms stay authoritative.
     */
    internal fun listingAsks(listing: Listing, formatter: TenantFormatter): List<SpecView> {
        fun asked(label: String, amount: Long): SpecView = SpecView(
            label,
            OfferRules.price(Money(amount, listing.currencyCode, listing.pricePeriodicityType), formatter),
        )
        if (FindPropertyRules.isSale(listing.listingType)) {
            return listOfNotNull(listing.price.takeIf { it > 0 }?.let { asked("Prix demandé", it) })
        }
        return listOfNotNull(
            listing.price.takeIf { it > 0 }?.let { asked("Loyer demandé", it) },
            listing.advanceRent?.let { SpecView("Avance demandée", if (it > 0) "$it mois" else "Pas d'avance") },
            listing.securityDeposit?.let {
                SpecView("Caution demandée", if (it > 0) "$it mois" else "Pas de caution")
            },
            listing.leaseTerm?.let { SpecView("Durée du bail demandée", "$it mois") },
        )
    }

    internal fun terms(offer: Offer, sale: Boolean, formatter: TenantFormatter): List<ReviewRowView> {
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
