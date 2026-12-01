package com.wutsi.ndopify.match.dto

import java.util.Date

data class Match(
    val id: Long = -1,
    val mandateId: Long = -1,
    val listingId: Long = -1,
    val agentId: Long = -1, // The search mandate's agent: on a co-brokerage match, not the listing's agent
    // True when the listing belongs to another agent's inventory (co-brokerage fallback)
    val coBrokerage: Boolean = false,
    val status: MatchStatus = MatchStatus.UNKNOWN,

    val score: Double = 0.0,
    val typeScore: Double = 1.0,
    val neighborhoodScore: Double = 0.0,
    val priceScore: Double = 0.0,
    val roomsScore: Double = 0.0,

    /** Closeness of the building's units; 1.0 when either side states none, or for any other pair. */
    val unitsScore: Double = 1.0,

    /** Closeness of the building's storeys (étages); 1.0 when either side states none, or for any other pair. */
    val levelsScore: Double = 1.0,

    /** Closeness of a rental's lease terms, shorter / longer; 1.0 when either side states none, or for any other pair. */
    val leaseTermScore: Double = 1.0,
    val amenitiesScore: Double = 0.0,
    val availabilityScore: Double = 0.0,
    val furnitureScore: Double = 0.0,
    // From the listing's neighbourhood to the nearest searched one: 0 inside, null when not nearby or none searched
    val distanceKm: Double? = null,
    val missingAmenities: List<String> = emptyList(), // Searched but not on the listing, by field name (ex: waterTank)
    val listingPrice: Long = -1, // When last scored, or when dismissed, proposed or rejected
    val rejectionReasonCode: MatchRejectionReason? = null,
    val rejectionReason: String? = null,

    val proposedAt: Date? = null,
    val answeredAt: Date? = null, // When the customer accepted or rejected it

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
)
