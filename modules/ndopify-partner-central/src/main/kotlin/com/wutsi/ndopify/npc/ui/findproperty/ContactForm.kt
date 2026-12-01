package com.wutsi.ndopify.npc.ui.findproperty

import com.wutsi.ndopify.listing.dto.ContactPeriodType

/** Step "contact". */
data class ContactForm(
    val firstName: String = "",
    val lastName: String = "",
    /** ISO 3166-1 alpha-2 code; required (#448). */
    val nationality: String = "",
    val email: String = "",
    val whatsappNumber: String = "",
    val preferredContactPeriod: ContactPeriodType? = null,
    val comments: String = "",
)
