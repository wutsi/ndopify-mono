package com.wutsi.ndopify.web.ui.listing

import com.wutsi.ndopify.listing.dto.ImageVariant

/**
 * The public page of a listing, as [ListingPages] builds it: every text already formatted, so `listing.html` only
 * prints it. Lists are empty, and texts null, when the listing doesn't say: the template leaves them out.
 */
data class ListingPage(
    val id: Long,
    val title: String,
    val metaDescription: String,
    val canonicalUrl: String?,
    val typeBadge: String,
    /** True for a SALE listing: the page speaks of a *bien*, and its conditions are the price and the availability. */
    val sale: Boolean,
    /** "Prix et conditions" for a sale, "Conditions de location" for a rental. */
    val conditionsTitle: String,
    val place: String,
    val landmark: String?,
    val verifiedAt: String?,
    /** True when the owner's identity and title were verified at publication; false with a [verifiedAt] is the warning state. */
    val ownershipVerified: Boolean,
    val photos: List<Photo>,
    val keyFacts: List<Fact>,
    val description: List<String>,
    val specs: List<Pair<String, String>>,
    val amenities: List<AmenityGroup>,
    /** "175K FCFA / mois"; [priceAmount] and [pricePeriod] are its parts, set apart in the price card and bar. */
    val price: String,
    val priceAmount: String,
    /** "/ mois"; null for a price without periodicity (a sale). */
    val pricePeriod: String?,
    val terms: List<Pair<String, String>>,
    /** "Les visites sont organisées par votre agent." (the public page), or the match page's note with its fee. */
    val termsNote: String,
    val asideTerms: List<String>,
    val schemaType: String,
    val area: Int?,
    val rooms: Int?,
    val bathrooms: Int?,
    val city: String?,
    val countryCode: String,
    /** "Ce bien a été loué le …" for a closed listing's meta description (and the closed-state flag); null while on the market. */
    val closedNotice: String? = null,
    /** True while the listing is under offer (#517): derived on each read, never stored, and never for a closed listing — the closed state wins. */
    val underOffer: Boolean = false,
    /** "Sous offre", the word that always carries the under-offer notice on the public page; null when not under offer. */
    val underOfferLabel: String? = null,
    /** The alert's sentence on the public page: an offer was accepted, the listing stays visible and visitable, and no new offer is taken. */
    val underOfferNotice: String? = null,
    /** The price card's short note, with the same truth in one sentence. */
    val underOfferNote: String? = null,
    /** The document and social title: [title] with " — Sous offre" appended while under offer; [title] itself is unchanged. */
    val documentTitle: String = title,
)

data class Photo(
    val src: String,
    val alt: String,
    val srcSet: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val fullSrc: String = "",
    val thumbSrc: String = "",
    val socialUrl: String = "",
    val variants: List<ImageVariant> = emptyList(),
)

/** A key fact ("2 chambres"): [icon] is the sprite's symbol without `i-` ("bed"); [count] is null for "Meublé". */
data class Fact(val icon: String, val count: String?, val label: String)

data class AmenityGroup(val title: String, val items: List<String>)

/** A day offered by a visit picker (the match page's, the visit page's): [value] is the ISO date posted, the others its label ("sam." "31" "oct."). */
data class VisitDay(val value: String, val dayName: String, val day: String, val month: String)
