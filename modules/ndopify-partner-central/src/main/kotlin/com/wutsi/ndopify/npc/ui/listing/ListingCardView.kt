package com.wutsi.ndopify.npc.ui.listing

/**
 * One listing as the shared Listing card (#721, DESIGN.md › Listing card): the fragment `fragments/listing-card`.
 * Built by [ListingCards] from a listing (the mandate and visit pages) or a listing summary (the agent profile).
 */
data class ListingCardView(
    val url: String,
    /** The generated title, "Appartement, Bonapriso"; "Annonce" when the listing couldn't be read. */
    val title: String,
    /** The link's visually hidden suffix: ", annonce n° 501" (non-breaking space after n°). */
    val numberSuffix: String,
    /** Null: no photo, or the images/listing couldn't be read; [photoPlaceholder] then says which. */
    val photo: GalleryPhotoView?,
    val photoPlaceholder: String,
    /** Rooms, bathrooms, area, as stated; never furnishing or parking. */
    val facts: List<FactView> = emptyList(),
    /** "235K FCFA", the compact amount; null without a price or when unavailable. */
    val amount: String? = null,
    /** " / mois" on a monthly rental, else null. */
    val period: String? = null,
    val furnished: Boolean = false,
    /** Null for a PUBLISHED listing (not under offer) and when unavailable. */
    val tag: ListingRules.Tag? = null,
)
