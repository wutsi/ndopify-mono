package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import java.time.LocalDate

/**
 * The property answers an agent gave when onboarding a mandate over Telegram, with the agent's attestation. The
 * optional furnishing ([furnitureType], null when unanswered or not asked) and the eleven water, electricity and
 * access amenities ([waterMeter], [dedicatedWaterMeter], [waterTank], [waterWell], [electricityMeter],
 * [dedicatedElectricityMeter], [generatorSet], [solarPanel], [roadPaved], [trackAccessibleByCar],
 * [trackInaccessibleByCar], false when unanswered or not asked) default to nothing stored.
 */
data class OnboardedMandate(
    val agentId: Long,
    val customerId: Long,
    val propertyCategory: PropertyCategory,
    val listingType: ListingType,
    val cityId: Long,
    val neighborhoodIds: List<Long>,
    val propertyType: PropertyType,
    val furnitureType: FurnitureType? = null,
    val rooms: String?,
    val area: Int?,
    val price: Long,
    val currencyCode: String,
    val securityDeposit: Int?,
    val advanceRent: Int?,
    val leaseTerm: Int?,
    val availableFrom: LocalDate?,
    val waterMeter: Boolean = false,
    val dedicatedWaterMeter: Boolean = false,
    val waterTank: Boolean = false,
    val waterWell: Boolean = false,
    val electricityMeter: Boolean = false,
    val dedicatedElectricityMeter: Boolean = false,
    val generatorSet: Boolean = false,
    val solarPanel: Boolean = false,
    val roadPaved: Boolean = false,
    val trackAccessibleByCar: Boolean = false,
    val trackInaccessibleByCar: Boolean = false,
    val attestationText: String,
    val attestationSource: String,
)
