package com.wutsi.ndopify.npc.ui.match

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import com.wutsi.ndopify.npc.ui.mandate.Amenity
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.web.core.service.TenantFormatter
import kotlin.math.roundToInt

/**
 * The wording of the listings ndopify-server matched to a signed search (`Matcher`'s partial scores as "Pourquoi ce
 * bien ?", tags, the client's answer, the section's outcomes line), after the prototype's `renderMatches`. On the
 * search side, a match the client refused isn't shown: only [outcomes] counts it. On a listing's *Suivi des
 * correspondances* it is a card, and a refused or expired one sits in *Terminés* (#738).
 *
 * Not rendered, though the prototype has them: the *Retenir* action and sending several at once, the client's
 * visit request and coded rejection reasons, the distance of a nearby neighbourhood and the names of the missing
 * amenities. A SHORTLISTED match (shortlisted through the API) is shown and sendable, like an ACTIVE one.
 */
object MatchRules {
    /**
     * The statuses shown, in the section's order (best score first within each). REJECTED and DISMISSED ones are only
     * counted. An EXPIRED one (not answered in time) can be sent again, like an ACTIVE one.
     */
    val ORDER: List<MatchStatus> =
        listOf(MatchStatus.ACCEPTED, MatchStatus.ACTIVE, MatchStatus.SHORTLISTED, MatchStatus.PROPOSED, MatchStatus.EXPIRED)

    /** What can be sent to the client or set aside: never sent (new or kept), or sent and not answered in time. */
    val ACTIONABLE: Set<MatchStatus> = setOf(MatchStatus.ACTIVE, MatchStatus.SHORTLISTED, MatchStatus.EXPIRED)

    /** The listing statuses off the market: an ACCEPTED match there stays only within the closed-listing grace. */
    val CLOSED_LISTING: Set<ListingStatus> = setOf(ListingStatus.CANCELLED, ListingStatus.SOLD, ListingStatus.RENTED)

    /** A sent match the customer may still be brought back to: pending, or interested without a visit yet. */
    val RESENDABLE: Set<MatchStatus> = setOf(MatchStatus.PROPOSED, MatchStatus.ACCEPTED)

    /** What [outcomes] counts (the *Mes mandats* cards search it): [ORDER] and REJECTED. */
    val COUNTED: List<MatchStatus> = ORDER + MatchStatus.REJECTED

    /** What the mandate page searches: [COUNTED] and DISMISSED, to count them. */
    val SEARCHED: List<MatchStatus> = COUNTED + MatchStatus.DISMISSED

    /** Sent to the client, answered or not: a published listing's *Propositions*. */
    val SENT: List<MatchStatus> =
        listOf(MatchStatus.PROPOSED, MatchStatus.ACCEPTED, MatchStatus.REJECTED, MatchStatus.EXPIRED)

    /** In a match's fit, unlike `MandateLabels.furniture` ("Oui" / "Non"). */
    val FURNITURE_LABELS: Map<FurnitureType, String> = mapOf(
        FurnitureType.UNFURNISHED to "Non meublé",
        FurnitureType.FULLY_FURNISHED to "Meublé",
    )

    private val TAGS = mapOf(
        MatchStatus.ACTIVE to MandateRules.Tag("Nouveau", "info"),
        MatchStatus.SHORTLISTED to MandateRules.Tag("Retenu", "success"),
        MatchStatus.PROPOSED to MandateRules.Tag("En attente", "neutral"),
        MatchStatus.ACCEPTED to MandateRules.Tag("Intéressé", "success"),
        MatchStatus.REJECTED to MandateRules.Tag("Refusé", "neutral"),
        MatchStatus.EXPIRED to MandateRules.Tag("Expirée", "warning"),
    )

    // A partial score this close to 1 is full
    private const val FULL = 0.999

    /**
     * A stayed card: its ACCEPTED match's listing left the market (or could not be read, [listing] null), kept only
     * for the server's closed-listing grace (#731). Read-only, after the live groups.
     */
    fun stayed(match: Match, listing: ListingSummary?): Boolean =
        match.status == MatchStatus.ACCEPTED && (listing == null || listing.status in CLOSED_LISTING)

    /** Only a signed search has matches: the matcher runs once the customer signs. */
    fun matched(mandate: Mandate): Boolean =
        mandate.mandateType == MandateType.SEARCH && mandate.status == MandateStatus.APPROVED

    /**
     * The mandate page follows a signed search while it is active or under offer: an under-offer search still shows
     * its *Suivi des correspondances* (its accepted offer's card under *Sous offre*), though it creates no offer — [matched]
     * stays the offer-creation and home-activity gate.
     */
    fun tracked(mandate: Mandate): Boolean =
        mandate.mandateType == MandateType.SEARCH &&
            mandate.status in setOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER)

    fun tag(match: Match): MandateRules.Tag = TAGS[match.status] ?: TAGS.getValue(MatchStatus.PROPOSED)

    /**
     * A sent match's one line, with the date of its latest step only: "Envoyé le 28 octobre 2026", "Intéressé le 29
     * octobre 2026" (sent, without its answer's date), "Refusé le 29 octobre 2026" (from its answer date, else sent),
     * "Envoyé le 28 octobre 2026, sans réponse" (expired); null before it's sent.
     */
    fun answer(match: Match, formatter: TenantFormatter): String? {
        val sent = "Envoyé" + (match.proposedAt?.let { " le " + formatter.date(it) } ?: "")
        return when (match.status) {
            MatchStatus.PROPOSED -> sent
            MatchStatus.ACCEPTED -> match.answeredAt?.let { "Intéressé le " + formatter.date(it) } ?: sent
            MatchStatus.REJECTED -> match.answeredAt?.let { "Refusé le " + formatter.date(it) } ?: sent
            MatchStatus.EXPIRED -> "$sent, sans réponse"
            else -> null
        }
    }

    /**
     * "Pourquoi ce bien ?": neighbourhood, price, rooms, amenities (only when some were asked), availability,
     * furniture (only when asked) and, last, a rental's lease term (only when the search states one), from the match's
     * partial scores, which ndopify-server's `Matcher` computes. A building sold as a whole reads its units and its
     * étages instead of its rooms, amenities and furniture.
     */
    fun fit(match: Match, mandate: Mandate, listing: ListingSummary): List<FitLine> {
        if (FindPropertyRules.buildingSale(mandate.listingType, mandate.propertyType)) {
            return listOfNotNull(
                neighborhood(match),
                price(match, mandate, listing),
                units(match, mandate, listing),
                levels(match, mandate, listing),
                availability(match, sale = true),
            )
        }
        return listOfNotNull(
            neighborhood(match),
            price(match, mandate, listing),
            rooms(match, mandate, listing),
            type(match, mandate, listing),
            amenities(match, mandate),
            availability(match, FindPropertyRules.isSale(mandate.listingType)),
            furniture(match, mandate, listing),
            leaseTerm(match, mandate, listing),
        )
    }

    /**
     * The section's small line of what its cards hide: the refused ones and the unanswered ones, "1 refusé · 1 sans
     * réponse" (no total); null when there is neither.
     */
    fun outcomes(matches: List<Match>): String? {
        val rejected = matches.count { it.status == MatchStatus.REJECTED }
        val expired = matches.count { it.status == MatchStatus.EXPIRED }
        return listOfNotNull(
            rejected.takeIf { it > 0 }?.let { "$it " + plural(it, "refusé", "refusés") },
            expired.takeIf { it > 0 }?.let { "$it sans réponse" },
        ).joinToString(" · ").ifEmpty { null }
    }

    /**
     * An activity line's interested count, the one wording every page uses: "1 intéressé", "2 intéressés". No
     * *personnes* — the line's visually-hidden prefix says what is counted — and the masculine generic form, the same
     * one a search's line already read. Null at 0, so the line leaves the count out.
     */
    fun interest(accepted: Int): String? =
        accepted.takeIf { it > 0 }?.let { "$it\u00A0" + plural(it, "intéressé", "intéressés") }

    /** "95 %", with a no-break space. */
    fun score(match: Match): String = percent((match.score * 100).roundToInt())

    /** "3 chambres", "1 chambre". */
    fun rooms(count: Int): String = "$count " + plural(count, "chambre", "chambres")

    /** "12 unités", "1 unité". */
    fun units(count: Int): String = "$count " + plural(count, "unité", "unités")

    /** "3 étages", "1 étage". */
    fun levels(count: Int): String = "$count " + plural(count, "étage", "étages")

    /** "12 mois", "1 mois": *mois* is invariable. */
    fun months(count: Int): String = "$count mois"

    private fun neighborhood(match: Match): FitLine =
        when {
            match.neighborhoodScore >= FULL -> FitLine(true, "Dans le secteur recherché")
            match.neighborhoodScore > 0 -> FitLine(false, "Près du secteur recherché")
            else -> FitLine(false, "Hors du secteur recherché")
        }

    private fun price(match: Match, mandate: Mandate, listing: ListingSummary): FitLine {
        val budget = mandate.price.amount
        if (match.priceScore >= FULL || budget <= 0) {
            return FitLine(true, "Dans le budget")
        }
        // At least 1 %: a partial score under 1 is over the budget
        val over = ((listing.price - budget) * 100.0 / budget).roundToInt().coerceAtLeast(1)
        return FitLine(false, percent(over) + " au-dessus du budget")
    }

    private fun rooms(match: Match, mandate: Mandate, listing: ListingSummary): FitLine? {
        val searched = mandate.rooms?.trim()?.ifEmpty { null }
        val count = listing.rooms
            ?: return searched?.let { FitLine(match.roomsScore >= FULL, "Nombre de chambres non précisé") }
        val text = rooms(count)
        return when {
            match.roomsScore >= FULL -> FitLine(true, if (searched == null) text else "$text, comme demandé")
            match.roomsScore >= 0.5 -> FitLine(false, "$text, une de plus que demandé")
            match.roomsScore > 0 -> FitLine(false, "$text, une de moins que demandé")
            else -> FitLine(false, "$text au lieu de $searched")
        }
    }

    /** A building sale's unités: no line when the search didn't state one; a listing that states none says so. */
    private fun units(match: Match, mandate: Mandate, listing: ListingSummary): FitLine? {
        val searched = mandate.units ?: return null
        val count = listing.units ?: return FitLine(false, "Nombre d'unités non précisé")
        val text = units(count)
        return if (match.unitsScore >= FULL) FitLine(true, "$text, comme demandé") else FitLine(false, "$text au lieu de $searched")
    }

    /** A building sale's étages, worded like its unités. */
    private fun levels(match: Match, mandate: Mandate, listing: ListingSummary): FitLine? {
        val searched = mandate.levels ?: return null
        val count = listing.levels ?: return FitLine(false, "Nombre d'étages non précisé")
        val text = levels(count)
        return if (match.levelsScore >= FULL) FitLine(true, "$text, comme demandé") else FitLine(false, "$text au lieu de $searched")
    }

    /**
     * A rental's lease term (#446): no line on a sale, nor when the search states none; a listing that states none (nor
     * its mandate) says so. [ListingSummary.leaseTerm] is the listing's own term, else its mandate's, as the matcher
     * reads it.
     */
    private fun leaseTerm(match: Match, mandate: Mandate, listing: ListingSummary): FitLine? {
        if (mandate.listingType != ListingType.RENTAL) {
            return null
        }
        val searched = mandate.leaseTerm?.takeIf { it > 0 } ?: return null
        val listed = listing.leaseTerm?.takeIf { it > 0 } ?: return FitLine(false, "Durée du bail non précisée")
        return if (match.leaseTermScore >= FULL) {
            FitLine(true, "Bail de ${months(listed)}, comme demandé")
        } else {
            FitLine(false, "Bail de ${months(listed)} au lieu de $searched")
        }
    }

    private fun type(match: Match, mandate: Mandate, listing: ListingSummary): FitLine? {
        val searched = mandate.propertyType?.takeIf { it != PropertyType.UNKNOWN } ?: return null
        val listed = listing.propertyType?.takeIf { it != PropertyType.UNKNOWN } ?: return null
        val listedLabel = MandateLabels.shortPropertyType(listed) ?: return null
        return if (match.typeScore >= FULL) {
            FitLine(true, "$listedLabel, comme demandé")
        } else {
            val searchedLabel = MandateLabels.shortPropertyType(searched) ?: return null
            FitLine(false, "$listedLabel ${insteadOf(searchedLabel.lowercase())}")
        }
    }

    // "au lieu de bureau", elided before a vowel: "au lieu d'appartement"
    private fun insteadOf(word: String): String =
        if (word.firstOrNull()?.let { it in "aàâeéèêiîoôuûy" } == true) "au lieu d'$word" else "au lieu de $word"

    private fun amenities(match: Match, mandate: Mandate): FitLine? {
        // As ndopify-server's Matcher counts them: a track only reachable on foot isn't an amenity
        val requested = (Amenity.of(mandate) - Amenity.TRACK_INACCESSIBLE_BY_CAR).size
        if (requested == 0) {
            return null
        }
        val have = (match.amenitiesScore * requested).roundToInt()
        return when {
            have < requested -> FitLine(false, "$have " + plural(have, "équipement", "équipements") + " sur $requested")
            requested == 1 -> FitLine(true, "L'équipement demandé")
            else -> FitLine(true, "Les $requested équipements demandés")
        }
    }

    /** A sale's availability is read against the purchase: "Disponible avant votre achat". */
    private fun availability(match: Match, sale: Boolean): FitLine {
        val after = if (sale) "votre achat" else "la date d'emménagement"
        return when {
            match.availabilityScore >= FULL -> FitLine(true, "Disponible avant $after")
            match.availabilityScore > 0 -> FitLine(false, "Disponible moins d'un mois après $after")
            else -> FitLine(false, "Disponible plus d'un mois après $after")
        }
    }

    private fun furniture(match: Match, mandate: Mandate, listing: ListingSummary): FitLine? {
        val wanted = FURNITURE_LABELS[mandate.furnitureType] ?: return null
        if (match.furnitureScore >= FULL) {
            return FitLine(true, "$wanted, comme demandé")
        }
        val listed = FURNITURE_LABELS[listing.furnitureType] ?: "Ameublement non précisé"
        return FitLine(false, "$listed : le client le veut ${wanted.lowercase()}")
    }

    private fun percent(value: Int): String = "$value %"

    private fun plural(count: Int, one: String, many: String): String = if (count > 1) many else one
}
