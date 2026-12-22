package com.wutsi.ndopify.onboarding.server.conversation

/**
 * Pure formatting of a draft listing's full identity for the position-capture and photo-upload conversations, built
 * from already-resolved fragments: `{type}, {neighbourhood} · mandat n° {mandateId} · {ownerName} · {price}`. Missing
 * or blank fragments are omitted; the mandate number is always kept, and no id or `null` is ever printed.
 */
object PositionListingLabel {
    fun identity(
        typeLabel: String?,
        neighbourhood: String?,
        mandateId: Long,
        ownerName: String?,
        price: String?,
    ): String {
        val place = listOf(typeLabel, neighbourhood)
            .mapNotNull { it?.trim()?.takeIf { value -> value.isNotEmpty() } }
            .joinToString(", ")
            .takeIf { it.isNotEmpty() }
        val parts = listOfNotNull(
            place,
            "mandat n° $mandateId",
            ownerName?.trim()?.takeIf { it.isNotEmpty() },
            price?.trim()?.takeIf { it.isNotEmpty() },
        )
        return parts.joinToString(" · ")
    }
}
