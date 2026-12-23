package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.service.MandateTypeEmoji

/**
 * Pure formatting of a draft listing's short choice label in the Telegram mandate selectors (`/photos` and
 * `/position`): `{emoji} n° {mandateId} · {compact price} · {owner first name} · {neighbourhood}`. The label starts
 * with the emoji of the mandate's type: `🔑` Listing, `🔍` Search, `📋` UNKNOWN. Missing or blank optional
 * fragments are omitted with their separator; the mandate number is always kept.
 */
object DraftListingChoiceLabel {
    fun of(
        mandateType: MandateType,
        mandateId: Long,
        price: String?,
        ownerFirstName: String?,
        neighbourhood: String?,
    ): String = listOfNotNull(
        "${MandateTypeEmoji.of(mandateType)} n° $mandateId",
        price?.trim()?.takeIf { it.isNotEmpty() },
        ownerFirstName?.trim()?.takeIf { it.isNotEmpty() },
        neighbourhood?.trim()?.takeIf { it.isNotEmpty() },
    ).joinToString(" · ")
}
