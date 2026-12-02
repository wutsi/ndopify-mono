package com.wutsi.ndopify.match.server.service

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.LocalDate
import kotlin.math.abs

/**
 * Rules out or scores one (search mandate, listing) pair. Pure: what the pair needs from elsewhere (distances, today)
 * is passed in. See `docs/superpowers/specs/2026-11-06-match-property-type-score-design.md` for the property type
 * matrix, and `docs/superpowers/plans/2026-10-31-search-listing-matching.md` for the weights and the other rules.
 *
 * Ruled out (`MatchResult.RuledOut`), reporting the first rule the chain hits:
 * 1. an incompatible `propertyType` (`typeScore` is 0.0): `LAND` against non-land, residential against commercial,
 *    `ROOM` against a housing type other than `STUDIO`, an unknown listed type;
 * 2. the listing is the search customer's own property;
 * 3. other `listingType`, `cityId`, or `propertyCategory` (a `BUILDING` or `LAND` pair is decided by its type
 *    instead);
 * 4. a sale requiring a document the seller didn't declare (any one of the required documents is enough, whatever the
 *    two property types; a search requiring none, or an `UNKNOWN`-only requirement, never rules a pair out);
 * 5. with a budget: other `currencyCode` or `pricePeriodicityType`;
 * 6. with a budget: a price over the budget + `priceTolerance`;
 * 7. a housing sibling (ex: a `HOUSE` for an `APARTMENT` search) whose rooms are not the searched count or one more
 *    (`rooms` partial under [MIN_SIBLING_ROOMS]); a search without a rooms count keeps every sibling.
 *
 * The score is the weighted sum of its partials multiplied by `typeScore`: 1.0 for the searched type (or none),
 * 0.8-0.9 for a commercial or housing sibling. See also
 * `docs/superpowers/specs/2026-11-08-match-residential-siblings-design.md`.
 *
 * A building sold as a whole, against a building sold as a whole, is scored on the closeness of its units and its
 * levels instead of its rooms, amenities and furniture (see [MatchScore.building]).
 *
 * A rental pair (#446) has its own weight set: amenities weigh [WEIGHT_RENTAL_AMENITIES] and the lease term
 * [WEIGHT_LEASE_TERM] (see [MatchScore.rental]). The lease-term partial is the shorter term divided by the longer, the
 * listing's term being its own, else its mandate's; it is 1.0 when either side states none (or ≤ 0), and for any other
 * pair. It is never a rule-out.
 */
@Service
class Matcher(
    @param:Value("\${ndopify.match.price-tolerance}") private val priceTolerance: Double,
    @param:Value("\${ndopify.match.nearby-radius-km}") private val nearbyRadiusKm: Double,
) {
    companion object {
        const val WEIGHT_NEIGHBORHOOD = 0.30
        const val WEIGHT_PRICE = 0.25
        const val WEIGHT_ROOMS = 0.15
        const val WEIGHT_AMENITIES = 0.15
        const val WEIGHT_AVAILABILITY = 0.10
        const val WEIGHT_FURNITURE = 0.05

        // A building sold as a whole: its two counts replace rooms, amenities and furniture
        const val WEIGHT_UNITS = 0.20
        const val WEIGHT_LEVELS = 0.15

        // A rental: the lease term takes 0.05 from the amenities
        const val WEIGHT_RENTAL_AMENITIES = 0.10
        const val WEIGHT_LEASE_TERM = 0.05

        // A housing sibling is kept only with the searched rooms count or one more
        const val MIN_SIBLING_ROOMS = 0.7

        // Commercial types a BUILDING or an INDUSTRIAL one can stand in for
        private val OFFICE_OR_RETAIL = setOf(PropertyType.OFFICE, PropertyType.RETAIL)
        private val INDUSTRIAL_SIBLINGS =
            setOf(PropertyType.OFFICE, PropertyType.RETAIL, PropertyType.BUILDING)

        private val HOUSING = setOf(
            PropertyType.ROOM,
            PropertyType.STUDIO,
            PropertyType.APARTMENT,
            PropertyType.HOUSE,
            PropertyType.VILLA,
            PropertyType.DUPLEX,
        )

        // Asked without a rooms count by the wizards: a single room
        private val SINGLE_ROOM = setOf(PropertyType.ROOM, PropertyType.STUDIO)

        // The types a pair's category doesn't decide: a whole building, and a sold plot of land, are offered under
        // both usages (#293)
        private val CATEGORY_DECIDED_BY_TYPE = setOf(PropertyType.BUILDING, PropertyType.LAND)
    }

    /**
     * Returns the score of the pair, or `null` when it's ruled out. [distances]: neighbourhood id → km to the nearest
     * of the searched ones, the searched ones at 0. [today]: the tenant's local date.
     */
    fun score(
        search: MandateEntity,
        listing: ListingEntity,
        distances: Map<Long, Double>,
        today: LocalDate,
    ): MatchScore? = (evaluate(search, listing, distances, today) as? MatchResult.Scored)?.score

    /**
     * Returns the score of the pair, or the first rule that ruled it out. Same arguments as [score].
     */
    fun evaluate(
        search: MandateEntity,
        listing: ListingEntity,
        distances: Map<Long, Double>,
        today: LocalDate,
    ): MatchResult {
        val type = typeScore(search.propertyType, listing.propertyType)
        if (type == 0.0) {
            return MatchResult.RuledOut(
                MatchRuleOut.PROPERTY_TYPE,
                "search=${search.propertyType} listing=${listing.propertyType}",
            )
        }
        ruleOut(search, listing)?.let { return it }
        val rooms = rooms(search, listing)
        if (type < 1.0 && listing.propertyType in HOUSING && rooms < MIN_SIBLING_ROOMS) {
            return MatchResult.RuledOut(
                MatchRuleOut.SIBLING_ROOMS,
                "search=${search.rooms} listing=${listing.rooms}",
            )
        }
        return MatchResult.Scored(partials(search, listing, distances, today))
    }

    /**
     * The score of a pair the customer explicitly asked for: no rule refuses it but the customer's own property, which
     * isn't a lead. The partials still show the gap (an over-budget price scores 0, a vetoed type multiplies by 0).
     */
    fun scoreInterest(
        search: MandateEntity,
        listing: ListingEntity,
        distances: Map<Long, Double>,
        today: LocalDate,
    ): MatchScore? = if (listing.mandate.customerId == search.customerId) {
        null
    } else {
        partials(search, listing, distances, today)
    }

    private fun partials(
        search: MandateEntity,
        listing: ListingEntity,
        distances: Map<Long, Double>,
        today: LocalDate,
    ): MatchScore {
        val building = buildingPair(search, listing)
        val rental = search.listingType == ListingType.RENTAL
        return MatchScore(
            neighborhood = neighborhood(search, listing, distances),
            price = price(search, listing),
            rooms = if (building) 1.0 else rooms(search, listing),
            amenities = if (building) 1.0 else amenities(search, listing),
            availability = availability(search, listing, today),
            furniture = if (building) 1.0 else furniture(search, listing),
            type = typeScore(search.propertyType, listing.propertyType),
            distanceKm = distanceKm(search, listing, distances),
            missingAmenities = if (building) {
                emptyList()
            } else {
                requested(search, listing).filterNot { (_, has) -> has }.map { (key, _) -> key }
            },
            units = if (building) closeness(search.units, listing.units) else 1.0,
            levels = if (building) closeness(search.levels, listing.levels) else 1.0,
            building = building,
            leaseTerm = if (rental) leaseTerm(search.leaseTerm, listing.effectiveLeaseTerm()) else 1.0,
            rental = rental,
        )
    }

    // The shorter term divided by the longer, the same both ways; 1.0 when either states none (or ≤ 0)
    private fun leaseTerm(wanted: Int?, offered: Int?): Double {
        if (wanted == null || offered == null || wanted <= 0 || offered <= 0) {
            return 1.0
        }
        return minOf(wanted, offered).toDouble() / maxOf(wanted, offered)
    }

    // A building sold as a whole on both sides: the only pair the building weights apply to
    private fun buildingPair(search: MandateEntity, listing: ListingEntity): Boolean =
        search.listingType == ListingType.SALE &&
            search.propertyType == PropertyType.BUILDING &&
            listing.propertyType == PropertyType.BUILDING

    // 1 - |actual - wanted| / wanted, clamped: 0 for a gap at least as wide as the search, 1.0 when either states none
    private fun closeness(wanted: Int?, actual: Int?): Double {
        if (wanted == null || actual == null || wanted <= 0) {
            return 1.0
        }
        return (1.0 - abs(actual - wanted).toDouble() / wanted).coerceIn(0.0, 1.0)
    }

    private fun ruleOut(search: MandateEntity, listing: ListingEntity): MatchResult.RuledOut? = when {
        listing.mandate.customerId == search.customerId ->
            MatchResult.RuledOut(MatchRuleOut.OWN_PROPERTY, "customer=${search.customerId}")
        listing.listingType != search.listingType ->
            MatchResult.RuledOut(MatchRuleOut.LISTING_TYPE, "search=${search.listingType} listing=${listing.listingType}")
        listing.cityId != search.cityId ->
            MatchResult.RuledOut(MatchRuleOut.CITY, "search=${search.cityId} listing=${listing.cityId}")
        categoryMismatch(search, listing) ->
            MatchResult.RuledOut(
                MatchRuleOut.CATEGORY,
                "search=${search.propertyCategory} listing=${listing.propertyCategory}",
            )
        documentsMismatch(search, listing) ->
            MatchResult.RuledOut(
                MatchRuleOut.TITLE_DOCUMENTS,
                "required=${search.titleDocuments} declared=${listing.mandate.ownershipDocuments}",
            )
        search.price > 0 && listing.currencyCode != search.currencyCode ->
            MatchResult.RuledOut(MatchRuleOut.CURRENCY, "search=${search.currencyCode} listing=${listing.currencyCode}")
        search.price > 0 && listing.pricePeriodicityType != search.pricePeriodicityType ->
            MatchResult.RuledOut(
                MatchRuleOut.PERIODICITY,
                "search=${search.pricePeriodicityType} listing=${listing.pricePeriodicityType}",
            )
        search.price > 0 && listing.price > search.price * (1.0 + priceTolerance) ->
            MatchResult.RuledOut(
                MatchRuleOut.OVER_BUDGET,
                "price=${listing.price} budget=${search.price} tolerance=$priceTolerance",
            )
        else -> null
    }

    // The type is the specific fact; the category is derived, and the two wizards map BUILDING, and a sold plot of land,
    // under both usages (#293). With no preferred type the category still decides, as before.
    private fun categoryMismatch(search: MandateEntity, listing: ListingEntity): Boolean =
        listing.propertyCategory != search.propertyCategory &&
            (
                search.propertyType == null ||
                    search.propertyType == PropertyType.UNKNOWN ||
                    (
                        search.propertyType !in CATEGORY_DECIDED_BY_TYPE &&
                            listing.propertyType !in CATEGORY_DECIDED_BY_TYPE
                        )
                )

    // Any one of the required documents is enough; a sale is where both answers exist, whatever the property type.
    private fun documentsMismatch(search: MandateEntity, listing: ListingEntity): Boolean {
        val required = search.titleDocuments.filter { it != TitleDocumentType.UNKNOWN }
        return required.isNotEmpty() &&
            search.listingType == ListingType.SALE &&
            listing.listingType == ListingType.SALE &&
            listing.mandate.ownershipDocuments.none { it != TitleDocumentType.UNKNOWN && it in required }
    }

    // 1.0 for the searched type (or none), 0.8-0.9 for a commercial or housing sibling, 0.0 when incompatible
    private fun typeScore(search: PropertyType?, listing: PropertyType?): Double {
        if (search == null || search == PropertyType.UNKNOWN) {
            return 1.0
        }
        if (listing == null || listing == PropertyType.UNKNOWN) {
            return 0.0
        }
        if (search == listing) {
            return 1.0
        }
        if (search == PropertyType.LAND || listing == PropertyType.LAND) {
            return 0.0
        }
        return when {
            search == PropertyType.BUILDING && listing in OFFICE_OR_RETAIL -> 0.85
            listing == PropertyType.BUILDING && search in OFFICE_OR_RETAIL -> 0.85
            search == PropertyType.OFFICE && listing == PropertyType.RETAIL -> 0.9
            search == PropertyType.RETAIL && listing == PropertyType.OFFICE -> 0.9
            search == PropertyType.INDUSTRIAL && listing in INDUSTRIAL_SIBLINGS -> 0.8
            listing == PropertyType.INDUSTRIAL && search in INDUSTRIAL_SIBLINGS -> 0.8
            pair(search, listing, PropertyType.STUDIO, PropertyType.APARTMENT) -> 0.9
            pair(search, listing, PropertyType.HOUSE, PropertyType.VILLA) -> 0.9
            pair(search, listing, PropertyType.DUPLEX, PropertyType.APARTMENT) -> 0.85
            pair(search, listing, PropertyType.DUPLEX, PropertyType.HOUSE) -> 0.85
            pair(search, listing, PropertyType.DUPLEX, PropertyType.VILLA) -> 0.85
            pair(search, listing, PropertyType.APARTMENT, PropertyType.HOUSE) -> 0.8
            pair(search, listing, PropertyType.APARTMENT, PropertyType.VILLA) -> 0.8
            pair(search, listing, PropertyType.ROOM, PropertyType.STUDIO) -> 0.8
            else -> 0.0
        }
    }

    private fun pair(search: PropertyType, listing: PropertyType, a: PropertyType, b: PropertyType): Boolean =
        (search == a && listing == b) || (search == b && listing == a)

    // In a searched neighbourhood (or none searched): 1. Nearby: 0..0.5 by distance
    private fun neighborhood(search: MandateEntity, listing: ListingEntity, distances: Map<Long, Double>): Double {
        if (search.neighborhoodIds.isEmpty() || listing.neighborhoodId in search.neighborhoodIds) {
            return 1.0
        }
        val distance = listing.neighborhoodId?.let { distances[it] } ?: return 0.0
        return (0.5 * (1.0 - distance / nearbyRadiusKm)).coerceIn(0.0, 0.5)
    }

    // Within the budget (or none): 1. Over it: down to 0 at budget + priceTolerance
    private fun price(search: MandateEntity, listing: ListingEntity): Double {
        if (search.price <= 0 || listing.price <= search.price) {
            return 1.0
        }
        val over = (listing.price - search.price).toDouble()
        return (1.0 - over / (search.price * priceTolerance)).coerceIn(0.0, 1.0)
    }

    // "3": exactly 3 → 1, 4 → 0.7, 2 → 0.3. "5+": 5 or more → 1, 4 → 0.3. A ROOM or STUDIO without rooms: 1
    private fun rooms(search: MandateEntity, listing: ListingEntity): Double {
        val value = search.rooms?.trim()?.ifEmpty { null } ?: return 1.0
        val orMore = value.endsWith("+")
        val wanted = value.removeSuffix("+").trim().toIntOrNull() ?: return 1.0
        val rooms = listing.rooms ?: (if (listing.propertyType in SINGLE_ROOM) 1 else return 0.0)
        return when {
            rooms == wanted || (orMore && rooms > wanted) -> 1.0
            rooms == wanted + 1 -> 0.7
            rooms == wanted - 1 -> 0.3
            else -> 0.0
        }
    }

    // Null when it isn't in a searched or nearby neighbourhood, or none is searched
    private fun distanceKm(search: MandateEntity, listing: ListingEntity, distances: Map<Long, Double>): Double? {
        if (search.neighborhoodIds.isEmpty()) {
            return null
        }
        return listing.neighborhoodId?.let { distances[it] }
    }

    // Share of the amenities requested that the listing has
    private fun amenities(search: MandateEntity, listing: ListingEntity): Double {
        val requested = requested(search, listing)
        if (requested.isEmpty()) {
            return 1.0
        }
        return requested.count { (_, has) -> has }.toDouble() / requested.size
    }

    // The amenities requested (by DTO field name), each with whether the listing has it. trackInaccessibleByCar isn't
    // an amenity
    private fun requested(search: MandateEntity, listing: ListingEntity): List<Pair<String, Boolean>> = listOf(
        Triple("waterMeter", search.waterMeter, listing.waterMeter),
        Triple("dedicatedWaterMeter", search.dedicatedWaterMeter, listing.dedicatedWaterMeter),
        Triple("waterTank", search.waterTank, listing.waterTank),
        Triple("waterWell", search.waterWell, listing.waterWell),
        Triple("electricityMeter", search.electricityMeter, listing.electricityMeter),
        Triple("dedicatedElectricityMeter", search.dedicatedElectricityMeter, listing.dedicatedElectricityMeter),
        Triple("generatorSet", search.generatorSet, listing.generatorSet),
        Triple("solarPanel", search.solarPanel, listing.solarPanel),
        Triple("roadPaved", search.roadPaved, listing.roadPaved),
        Triple("trackAccessibleByCar", search.trackAccessibleByCar, listing.trackAccessibleByCar),
        Triple("securedFenced", search.securedFenced, listing.securedFenced),
        Triple("securityGuard", search.securityGuard, listing.securityGuard),
        Triple("videoSurveillance", search.videoSurveillance, listing.videoSurveillance),
    ).filter { (_, wanted, _) -> wanted }.map { (key, _, has) -> key to has }

    // Available by the moving deadline (or none): 1. Up to a month after it: 0.5
    private fun availability(search: MandateEntity, listing: ListingEntity, today: LocalDate): Double {
        val deadline = when (search.movingPeriod) {
            MovingPeriod.WITHIN_1_MONTH -> today.plusMonths(1)
            MovingPeriod.WITHIN_3_MONTHS -> today.plusMonths(3)
            else -> return 1.0
        }
        val availableFrom = listing.availableFrom ?: return 1.0
        return when {
            !availableFrom.isAfter(deadline) -> 1.0
            !availableFrom.isAfter(deadline.plusMonths(1)) -> 0.5
            else -> 0.0
        }
    }

    private fun furniture(search: MandateEntity, listing: ListingEntity): Double =
        if (search.furnitureType == null ||
            search.furnitureType == FurnitureType.UNKNOWN ||
            search.furnitureType == listing.furnitureType
        ) {
            1.0
        } else {
            0.0
        }
}
