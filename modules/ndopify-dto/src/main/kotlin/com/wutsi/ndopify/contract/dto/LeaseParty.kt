package com.wutsi.ndopify.contract.dto

/**
 * A party a Lease agreement's form and page name with its contact details: the platform's records, never entered.
 * [phoneNumber] is the platform's WhatsApp number (the customer record or the agent's profile).
 */
data class LeaseParty(
    val name: String = "",
    val email: String = "",
    val phoneNumber: String? = null,
)
