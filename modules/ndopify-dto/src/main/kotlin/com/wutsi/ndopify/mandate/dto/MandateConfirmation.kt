package com.wutsi.ndopify.mandate.dto

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.refdata.dto.Money

/**
 * What a confirmation link resolves to: its state, the request's recap (`READY`), and the address masked for display.
 * It never carries the raw token nor the plaintext address.
 */
data class MandateConfirmation(
    val mandateId: Long = -1,
    val state: MandateConfirmationState = MandateConfirmationState.UNKNOWN,
    val mandateType: MandateType = MandateType.UNKNOWN,
    val listingType: ListingType = ListingType.UNKNOWN,
    val cityName: String? = null,
    val neighborhoodName: String? = null,
    val price: Money = Money(),
    val maskedEmail: String = "",
    val ttlHours: Int = 0,
)
