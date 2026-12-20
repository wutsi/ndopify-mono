package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType

/**
 * The semantic action tokens put in `ChatButton.action`. They are channel-neutral strings: an adapter may prefix
 * them (Telegram uses `onb:`) and must map the round trip back to exactly these values without understanding them.
 */
object OnboardingActions {
    const val START = "start"
    const val RESUME = "resume"
    const val RESTART = "restart"
    const val CANCEL = "cancel"

    /** The position-capture chooser/restart action; [POSITION_CANCEL] is its *Annuler* button. */
    const val POSITION = "position"
    const val POSITION_CANCEL = "position-cancel"

    /** The choice of one draft listing in the position-capture chooser. */
    fun positionListing(listingId: Long): String = "position-listing:$listingId"

    /** Parses a [positionListing] action back to the listing id, or null for any other action. */
    fun parsePositionListing(action: String?): Long? =
        action?.removePrefix("position-listing:")?.takeIf { it != action }?.toLongOrNull()

    fun transaction(listingType: ListingType) = "transaction:${listingType.name}"

    const val TYPE_MORE = "type-more"
    const val TYPE_BACK = "type-back"

    fun type(type: PropertyType) = "type:${type.name}"

    const val CITY_OTHER = "city-other"

    fun city(id: Long) = "city:$id"

    const val NEIGHBOURHOOD_OTHER = "neighbourhood-other"

    fun neighbourhood(id: Long) = "neighbourhood:$id"

    const val SKIP = "skip"
    const val CONTINUE = "continue"

    fun availability(choice: AvailabilityChoice) = "availability:${choice.name.lowercase()}"

    const val CONFIRM = "confirm"
    const val MODIFY = "modify"
    const val RECAP = "recap"
    const val RETRY = "retry"

    fun edit(edit: OnboardingEdit) = "edit:${edit.key}"
}

/** The answers the recap's Modifier picker can edit, each with the stable key in its `edit:` action. */
enum class OnboardingEdit(val key: String) {
    TRANSACTION("transaction"),
    TYPE("type"),
    CITY("city"),
    NEIGHBOURHOOD("neighbourhood"),
    FACTS("facts"),
    SALE_PRICE("sale-price"),
    RENT("rent"),
    DEPOSIT("deposit"),
    ADVANCE("advance"),
    LEASE_TERM("lease-term"),
    AVAILABILITY("availability"),
    OWNER("owner"),
    PHOTOS("photos"),
}
