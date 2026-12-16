package com.wutsi.ndopify.listing.dto

import com.wutsi.ndopify.refdata.dto.PeriodicityType
import java.time.LocalDate
import java.util.Date

data class ListingSummary(
    val id: Long = -1,
    val mandateId: Long = -1,
    val agentId: Long = -1,
    val heroImageId: Long? = null,

    val propertyCategory: PropertyCategory = PropertyCategory.UNKNOWN,
    val listingType: ListingType = ListingType.UNKNOWN,
    val status: ListingStatus = ListingStatus.UNKNOWN,

    /** The listing's mandate is under offer (#721): a PUBLISHED listing then reads *Sous offre*. */
    val underOffer: Boolean = false,

    val cityId: Long = -1,
    val neighborhoodId: Long? = null,

    val propertyType: PropertyType? = null,
    val furnitureType: FurnitureType? = null,
    val rooms: Int? = null,
    val bathrooms: Int? = null,
    val area: Int? = null,
    val levels: Int? = null,

    /** The building's dwellings/units; a building sale only. */
    val units: Int? = null,

    val price: Long = -1,
    val currencyCode: String = "",
    val pricePeriodicityType: PeriodicityType = PeriodicityType.UNKNOWN,
    val availableFrom: LocalDate? = null,

    /** In months: the listing's own, else its mandate's. */
    val leaseTerm: Int? = null,

    val title: String? = null,
    val summary: String? = null,
    val url: String? = null,

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
    val publishedAt: Date? = null,
    val closedAt: Date? = null,
)
