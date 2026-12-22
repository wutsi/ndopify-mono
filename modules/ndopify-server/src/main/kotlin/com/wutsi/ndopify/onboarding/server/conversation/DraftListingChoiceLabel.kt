package com.wutsi.ndopify.onboarding.server.conversation

/**
 * Pure formatting of a draft listing's short choice label in the Telegram mandate selectors (`/photos` and
 * `/position`): `n° {mandateId} · {compact price} · {owner first name} · {neighbourhood}`. Missing or blank optional
 * fragments are omitted with their separator; the mandate number is always kept.
 */
object DraftListingChoiceLabel {
    fun of(
        mandateId: Long,
        price: String?,
        ownerFirstName: String?,
        neighbourhood: String?,
    ): String = listOfNotNull(
        "n° $mandateId",
        price?.trim()?.takeIf { it.isNotEmpty() },
        ownerFirstName?.trim()?.takeIf { it.isNotEmpty() },
        neighbourhood?.trim()?.takeIf { it.isNotEmpty() },
    ).joinToString(" · ")
}
