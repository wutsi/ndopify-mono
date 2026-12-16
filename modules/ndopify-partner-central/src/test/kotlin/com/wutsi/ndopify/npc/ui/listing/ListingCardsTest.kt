package com.wutsi.ndopify.npc.ui.listing

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.ImageVariant
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListingCardsTest {
    private val listing = ListingViewsTest.LISTING.copy(
        listingType = ListingType.RENTAL,
        rooms = 2,
        bathrooms = 1,
        area = 80,
        parkings = 1,
        furnitureType = FurnitureType.FULLY_FURNISHED,
    )

    private fun of(listing: Listing = this.listing, images: List<ListingImage>? = emptyList()) =
        ListingCards.of(listing, "/listings/${listing.id}", "Bonapriso", images, FORMATTER)

    private fun summary(
        status: ListingStatus = ListingStatus.PUBLISHED,
        underOffer: Boolean = false,
    ) = ListingSummary(
        id = 501,
        mandateId = 203,
        status = status,
        underOffer = underOffer,
        listingType = ListingType.RENTAL,
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.FULLY_FURNISHED,
        rooms = 2,
        bathrooms = 1,
        area = 80,
        price = 250_000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )

    @Test
    fun `AC8 - title is the short type and the place`() {
        assertEquals("Appartement, Bonapriso", ListingCards.title(PropertyType.APARTMENT, "Bonapriso"))
        assertEquals("Bien", ListingCards.title(null, null))
    }

    @Test
    fun `AC8 - a draft has its generated title and the Brouillon badge`() {
        val card = of(listing.copy(status = ListingStatus.DRAFT))

        assertEquals("Appartement, Bonapriso", card.title)
        assertEquals("Brouillon", card.tag?.label)
    }

    @Test
    fun `AC5 - a published listing has no badge`() {
        val card = of(listing.copy(status = ListingStatus.PUBLISHED, underOffer = false))

        assertNull(card.tag)
    }

    @Test
    fun `AC11 - a published listing under offer reads Sous offre`() {
        val published = of(listing.copy(status = ListingStatus.PUBLISHED, underOffer = true))
        assertEquals("Sous offre", published.tag?.label)
        assertEquals("success", published.tag?.style)

        val fromSummary = ListingCards.of(summary(underOffer = true), "/listings/501", "Bonapriso", emptyList(), FORMATTER)
        assertEquals("Sous offre", fromSummary.tag?.label)
        assertEquals("success", fromSummary.tag?.style)
    }

    @Test
    fun `AC5 - every other status keeps its badge`() {
        assertEquals("En vérification", of(listing.copy(status = ListingStatus.PENDING_VERIFICATION)).tag?.label)
        assertEquals("Vérifiée", of(listing.copy(status = ListingStatus.VERIFIED)).tag?.label)
        assertEquals("Fermée", of(listing.copy(status = ListingStatus.RENTED)).tag?.label)
        assertEquals(
            "À corriger",
            of(listing.copy(status = ListingStatus.DRAFT, errorCodes = listOf(ErrorCode.LISTING_NOT_ENOUGH_IMAGES))).tag?.label,
        )
    }

    @Test
    fun `AC4 - rental price is compact with the period`() {
        val card = of(listing.copy(price = 235_000, currencyCode = "XAF", pricePeriodicityType = PeriodicityType.MONTHLY))

        assertEquals(FORMATTER.compactMoney(235_000, "XAF"), card.amount)
        assertEquals(" / mois", card.period)
    }

    @Test
    fun `AC10 - a sale listing has no period and never shows Meuble`() {
        val card = of(
            listing.copy(
                listingType = ListingType.SALE,
                furnitureType = FurnitureType.FULLY_FURNISHED,
                pricePeriodicityType = PeriodicityType.NONE,
            ),
        )

        assertNull(card.period)
        assertFalse(card.furnished)
    }

    @Test
    fun `AC4 - furnished only for a furnished rental`() {
        assertTrue(of(listing.copy(furnitureType = FurnitureType.FULLY_FURNISHED, listingType = ListingType.RENTAL)).furnished)
        assertFalse(of(listing.copy(furnitureType = FurnitureType.UNFURNISHED, listingType = ListingType.RENTAL)).furnished)
        assertFalse(of(listing.copy(furnitureType = FurnitureType.FULLY_FURNISHED, listingType = ListingType.SALE)).furnished)
    }

    @Test
    fun `AC4 - facts are rooms, bathrooms and area only`() {
        val card = of(
            listing.copy(
                rooms = 2,
                bathrooms = 1,
                area = 80,
                parkings = 1,
                furnitureType = FurnitureType.FULLY_FURNISHED,
            ),
        )

        assertEquals(listOf("bed", "bath", "area"), card.facts.map { it.icon })
        assertEquals(listOf("2 chambres", "1 salle de bains", "80 m²"), card.facts.map { it.value })
    }

    @Test
    fun `AC3 - number suffix`() {
        val card = of(listing.copy(id = 501))

        assertEquals(", annonce n°\u00A0501", card.numberSuffix)
    }

    @Test
    fun `AC12 - photo placeholder is Photo indisponible for unreadable images and Aucune photo for none`() {
        val unavailable = of(images = null)
        assertNull(unavailable.photo)
        assertEquals("Photo indisponible", unavailable.photoPlaceholder)

        val empty = of(images = emptyList())
        assertNull(empty.photo)
        assertEquals("Aucune photo", empty.photoPlaceholder)

        val image = ListingImage(
            id = 9001,
            listingId = 501,
            url = "https://cdn/9001.jpg",
            status = ImageStatus.VERIFIED,
            variants = listOf(ImageVariant(width = 960, height = 640, url = "https://cdn/9001-960.jpg")),
        )
        val card = of(listing.copy(heroImageId = 9001), images = listOf(image))
        assertEquals("https://cdn/9001-960.jpg", card.photo?.url)
    }

    @Test
    fun `AC9 - an unreadable listing renders the fallback card`() {
        val card = ListingCards.unavailable(501, "/listings/501")

        assertEquals("/listings/501", card.url)
        assertEquals("Annonce", card.title)
        assertEquals("Photo indisponible", card.photoPlaceholder)
        assertNull(card.photo)
        assertTrue(card.facts.isEmpty())
        assertNull(card.amount)
        assertNull(card.tag)
        assertFalse(card.furnished)
    }
}
