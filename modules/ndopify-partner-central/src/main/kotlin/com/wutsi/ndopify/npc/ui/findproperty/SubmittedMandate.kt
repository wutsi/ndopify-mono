package com.wutsi.ndopify.npc.ui.findproperty

import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.ListingType
import java.io.Serializable

/**
 * A sent request, kept in the HTTP session after `POST /find-property/review` so the confirmation survives a reload.
 * Its presence is what allows the confirmation to be shown. Its project words the confirmation (a rental by default).
 */
data class SubmittedMandate(
    val email: String,
    val whatsappNumber: String,
    val preferredContactPeriod: ContactPeriodType?,
    val listingType: ListingType = ListingType.RENTAL,

    /** True when the mandate waits for the customer to confirm the submitted address before any agent is offered it. */
    val confirmationRequired: Boolean = false,

    /** The confirmation window sent by ndopify-server, for the page's copy; 0 when no confirmation is required. */
    val confirmationTtlHours: Int = 0,

    /** The submitted address, masked by ndopify-server; blank when the response predates this story. */
    val maskedEmail: String = "",
) : Serializable {
    companion object {
        const val SESSION_ATTRIBUTE = "npc.submitted-mandate"
    }
}
