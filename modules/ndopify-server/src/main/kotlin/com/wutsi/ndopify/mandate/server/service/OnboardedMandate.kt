package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import java.time.LocalDate

/** The property answers an agent gave when onboarding a mandate over Telegram, with the agent's attestation. */
data class OnboardedMandate(
    val agentId: Long,
    val customerId: Long,
    val propertyCategory: PropertyCategory,
    val listingType: ListingType,
    val cityId: Long,
    val neighborhoodIds: List<Long>,
    val propertyType: PropertyType,
    val rooms: String?,
    val area: Int?,
    val price: Long,
    val currencyCode: String,
    val securityDeposit: Int?,
    val advanceRent: Int?,
    val leaseTerm: Int?,
    val availableFrom: LocalDate?,
    val attestationText: String,
    val attestationSource: String,
)
