package com.wutsi.ndopify.match.server.service

/**
 * The partial scores (each 0..1) of a (search mandate, listing) pair, and their weighted sum. With what explains them
 * to the agent: [distanceKm] from the listing's neighbourhood to the nearest searched one (0 inside one, null when not
 * nearby or none searched), and the [missingAmenities] searched that the listing lacks, by DTO field name.
 *
 * A building sold as a whole ([building]) is scored on its units and its levels instead of its rooms, amenities and
 * furniture, which it has none of: its total switches to the building weights, and those three partials stay neutral.
 *
 * A rental pair ([rental]) adds the closeness of its lease terms ([leaseTerm], 1.0 for any other pair): its total
 * switches to the rental weights, where amenities weigh [Matcher.WEIGHT_RENTAL_AMENITIES] and the lease term
 * [Matcher.WEIGHT_LEASE_TERM]. [building] takes precedence, though a building pair is always a sale.
 */
data class MatchScore(
    val neighborhood: Double,
    val price: Double,
    val rooms: Double,
    val amenities: Double,
    val availability: Double,
    val furniture: Double,
    val type: Double = 1.0,
    val distanceKm: Double? = null,
    val missingAmenities: List<String> = emptyList(),
    val units: Double = 1.0,
    val levels: Double = 1.0,
    val building: Boolean = false,
    val leaseTerm: Double = 1.0,
    val rental: Boolean = false,
) {
    val total: Double
        get() = (
            if (building) {
                Matcher.WEIGHT_NEIGHBORHOOD * neighborhood +
                    Matcher.WEIGHT_PRICE * price +
                    Matcher.WEIGHT_UNITS * units +
                    Matcher.WEIGHT_LEVELS * levels +
                    Matcher.WEIGHT_AVAILABILITY * availability
            } else if (rental) {
                Matcher.WEIGHT_NEIGHBORHOOD * neighborhood +
                    Matcher.WEIGHT_PRICE * price +
                    Matcher.WEIGHT_ROOMS * rooms +
                    Matcher.WEIGHT_RENTAL_AMENITIES * amenities +
                    Matcher.WEIGHT_AVAILABILITY * availability +
                    Matcher.WEIGHT_FURNITURE * furniture +
                    Matcher.WEIGHT_LEASE_TERM * leaseTerm
            } else {
                Matcher.WEIGHT_NEIGHBORHOOD * neighborhood +
                    Matcher.WEIGHT_PRICE * price +
                    Matcher.WEIGHT_ROOMS * rooms +
                    Matcher.WEIGHT_AMENITIES * amenities +
                    Matcher.WEIGHT_AVAILABILITY * availability +
                    Matcher.WEIGHT_FURNITURE * furniture
            }
            ) * type
}
