package com.wutsi.ndopify.npc.ui.listing

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * Builds the shared Listing card (#721, DESIGN.md › Listing card) from a [Listing] (the mandate and visit pages) or a
 * [ListingSummary] (the agent profile). The title is the generated "short type, place" every status reads, a draft
 * included. The facts are rooms, bathrooms and area only; *Meublé* is a separate line, only for a furnished rental
 * (never a sale). The price is the compact amount through [TenantFormatter], followed by " / mois" on a monthly
 * rental only. The badge follows [ListingRules.cardTag]: every status except *Publiée*, *Sous offre* included for a
 * published listing whose mandate is under offer. A listing whose images could not be read, or that could not be
 * loaded at all ([unavailable]), renders *Photo indisponible* and no price, facts, *Meublé* or badge.
 */
object ListingCards {
    private const val MONTHLY_PERIOD = " / mois"
    private const val NO_PHOTO = "Aucune photo"
    private const val PHOTO_UNAVAILABLE = "Photo indisponible"
    private const val UNAVAILABLE_TITLE = "Annonce"
    private const val FALLBACK_TYPE = "Bien"

    fun of(
        listing: Listing,
        url: String,
        place: String?,
        images: List<ListingImage>?,
        formatter: TenantFormatter,
    ): ListingCardView = card(
        id = listing.id,
        url = url,
        type = listing.propertyType,
        place = place,
        heroImageId = listing.heroImageId,
        images = images,
        rooms = listing.rooms,
        bathrooms = listing.bathrooms,
        area = listing.area,
        listingType = listing.listingType,
        furnitureType = listing.furnitureType,
        price = listing.price,
        currencyCode = listing.currencyCode,
        periodicity = listing.pricePeriodicityType,
        formatter = formatter,
        tag = ListingRules.cardTag(listing),
    )

    fun of(
        summary: ListingSummary,
        url: String,
        place: String?,
        images: List<ListingImage>?,
        formatter: TenantFormatter,
    ): ListingCardView = card(
        id = summary.id,
        url = url,
        type = summary.propertyType,
        place = place,
        heroImageId = summary.heroImageId,
        images = images,
        rooms = summary.rooms,
        bathrooms = summary.bathrooms,
        area = summary.area,
        listingType = summary.listingType,
        furnitureType = summary.furnitureType,
        price = summary.price,
        currencyCode = summary.currencyCode,
        periodicity = summary.pricePeriodicityType,
        formatter = formatter,
        tag = ListingRules.cardTag(summary),
    )

    /** A listing that couldn't be read: its one link, *Photo indisponible* and the fallback title, nothing else. */
    fun unavailable(listingId: Long, url: String): ListingCardView = ListingCardView(
        url = url,
        title = UNAVAILABLE_TITLE,
        numberSuffix = numberSuffix(listingId),
        photo = null,
        photoPlaceholder = PHOTO_UNAVAILABLE,
    )

    /** "Appartement, Bonapriso": the short type (else "Bien"), then [place]. */
    fun title(type: PropertyType?, place: String?): String {
        val typeLabel = MandateLabels.shortPropertyType(type) ?: FALLBACK_TYPE
        val cleanPlace = place?.trim()?.ifEmpty { null }
        return listOfNotNull(typeLabel, cleanPlace).joinToString(", ")
    }

    private fun card(
        id: Long,
        url: String,
        type: PropertyType?,
        place: String?,
        heroImageId: Long?,
        images: List<ListingImage>?,
        rooms: Int?,
        bathrooms: Int?,
        area: Int?,
        listingType: ListingType,
        furnitureType: FurnitureType?,
        price: Long,
        currencyCode: String,
        periodicity: PeriodicityType,
        formatter: TenantFormatter,
        tag: ListingRules.Tag?,
    ): ListingCardView {
        val amount = price.takeIf { it > 0 }?.let { formatter.compactMoney(it, currencyCode) }
        return ListingCardView(
            url = url,
            title = title(type, place),
            numberSuffix = numberSuffix(id),
            photo = PublishedListingViews.hero(heroImageId, images),
            photoPlaceholder = if (images == null) PHOTO_UNAVAILABLE else NO_PHOTO,
            facts = facts(rooms, bathrooms, area, formatter),
            amount = amount,
            period = MONTHLY_PERIOD.takeIf { amount != null && periodicity == PeriodicityType.MONTHLY },
            furnished = listingType != ListingType.SALE && furnitureType == FurnitureType.FULLY_FURNISHED,
            tag = tag,
        )
    }

    private fun numberSuffix(id: Long): String = ", annonce n°\u00A0$id"

    private fun facts(rooms: Int?, bathrooms: Int?, area: Int?, formatter: TenantFormatter): List<FactView> = listOfNotNull(
        rooms?.let { FactView("bed", plural(it, "chambre", "chambres")) },
        bathrooms?.let { FactView("bath", plural(it, "salle de bains", "salles de bains")) },
        area?.let { FactView("area", "${formatter.count(it.toLong())} m²") },
    )

    private fun plural(n: Int, one: String, many: String): String = "$n ${if (n > 1) many else one}"
}
