package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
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
    private const val POSITION_LISTING_PREFIX = "position-listing:"

    /** The choice of one draft listing in the position-capture chooser. */
    fun positionListing(listingId: Long): String = "$POSITION_LISTING_PREFIX$listingId"

    /** Parses a [positionListing] action back to the listing id, or null for any other action. */
    fun parsePositionListing(action: String?): Long? =
        action?.removePrefix(POSITION_LISTING_PREFIX)?.takeIf { it != action }?.toLongOrNull()

    /**
     * True for every position-capture action token, including a malformed listing choice so the handler routes it to
     * the position flow (where it changes nothing) instead of the onboarding conversation.
     */
    fun isPosition(action: String?): Boolean =
        action == POSITION || action == POSITION_CANCEL || action?.startsWith(POSITION_LISTING_PREFIX) == true

    /** The photo-upload chooser/restart action; [PHOTO_UPLOAD_CANCEL] is its *Annuler* button. */
    const val PHOTO_UPLOAD = "photo-upload"
    const val PHOTO_UPLOAD_CANCEL = "photo-upload-cancel"
    private const val PHOTO_UPLOAD_LISTING_PREFIX = "photo-upload-listing:"

    /** The choice of one draft listing in the photo-upload chooser. */
    fun photoUploadListing(listingId: Long): String = "$PHOTO_UPLOAD_LISTING_PREFIX$listingId"

    /** Parses a [photoUploadListing] action back to the listing id, or null for any other action. */
    fun parsePhotoUploadListing(action: String?): Long? =
        action?.removePrefix(PHOTO_UPLOAD_LISTING_PREFIX)?.takeIf { it != action }?.toLongOrNull()

    /**
     * True for every photo-upload action token, including a malformed listing choice so the handler routes it to
     * the photo-upload flow (where it changes nothing) instead of the onboarding conversation.
     */
    fun isPhotoUpload(action: String?): Boolean =
        action == PHOTO_UPLOAD || action == PHOTO_UPLOAD_CANCEL || action?.startsWith(PHOTO_UPLOAD_LISTING_PREFIX) == true

    private const val MANDATES_PAGE_PREFIX = "mandates:"

    /** The page-change action of the open-mandates list; carries the 1-based target page. */
    fun mandatesPage(page: Int): String = "$MANDATES_PAGE_PREFIX$page"

    /** Parses a [mandatesPage] action back to its 1-based page, or null for another or non-positive action. */
    fun parseMandatesPage(action: String?): Int? =
        action?.takeIf { it.startsWith(MANDATES_PAGE_PREFIX) }
            ?.removePrefix(MANDATES_PAGE_PREFIX)
            ?.toIntOrNull()
            ?.takeIf { it > 0 }

    /**
     * True for every open-mandates action token, including a malformed page so the handler routes it to the list
     * flow (where it changes nothing) instead of the onboarding conversation.
     */
    fun isMandates(action: String?): Boolean = action?.startsWith(MANDATES_PAGE_PREFIX) == true

    fun transaction(listingType: ListingType) = "transaction:${listingType.name}"

    fun category(category: PropertyCategory) = "category:${category.name}"

    const val TYPE_BACK = "type-back"

    fun type(type: PropertyType) = "type:${type.name}"

    const val CITY_OTHER = "city-other"

    fun city(id: Long) = "city:$id"

    const val NEIGHBOURHOOD_OTHER = "neighbourhood-other"

    fun neighbourhood(id: Long) = "neighbourhood:$id"

    const val SKIP = "skip"
    const val CONTINUE = "continue"

    /** The rooms choice action of the key-facts step, for a value of `OnboardingRules.ROOM_CHOICES`. */
    fun rooms(value: String) = "rooms:$value"

    /** The bathrooms choice action of the key-facts step, for a count of `OnboardingRules.BATHROOM_CHOICES`. */
    fun bathrooms(count: Int) = "bathrooms:$count"

    /** The furnishing choice action of the *Meublé ?* question, for a [FurnitureType] name. */
    fun furniture(type: FurnitureType) = "furniture:${type.name}"

    /** The toggle action of a water, electricity or access amenity, carrying its DTO field key. */
    fun amenity(amenity: OnboardingAmenity) = "amenity:${amenity.key}"

    /** The *Valider* action of a water or electricity question with at least one ticked choice. */
    const val VALIDATE = "validate"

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
    AMENITIES("amenities"),
    SALE_PRICE("sale-price"),
    RENT("rent"),
    DEPOSIT("deposit"),
    ADVANCE("advance"),
    LEASE_TERM("lease-term"),
    AVAILABILITY("availability"),
    OWNER("owner"),
    PHOTOS("photos"),
}
