package com.wutsi.ndopify.web.ui.listing

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ImageVariant
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.web.service.TenantFixtures.TENANT
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListingPagesTest {
    private val today = LocalDate.of(2026, 10, 30)
    private val tenant = TENANT.copy(publicPortalUrl = "https://www.ndopify.cm/")
    private val douala = Location(id = 2370201, name = "Douala")
    private val bonapriso = Location(id = 5, parentId = 2370201, name = "Bonapriso")

    private val listing = Listing(
        id = 123,
        status = ListingStatus.PUBLISHED,
        listingType = ListingType.RENTAL,
        cityId = 2370201,
        neighborhoodId = 5,
        landmark = "la boulangerie Zepol",
        latitude = 4.0247,
        longitude = 9.6936,
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.FULLY_FURNISHED,
        rooms = 2,
        bathrooms = 2,
        livingRooms = 1,
        kitchens = 1,
        parkings = 1,
        area = 95,
        levels = 3,
        floorLevel = 2,
        dedicatedWaterMeter = true,
        waterWell = true,
        waterTank = true,
        dedicatedElectricityMeter = true,
        generatorSet = true,
        roadPaved = true,
        trackAccessibleByCar = true,
        securedFenced = true,
        securityGuard = true,
        videoSurveillance = true,
        price = 175000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        securityDeposit = 2,
        advanceRent = 3,
        leaseTerm = 12,
        noticePeriod = 1,
        availableFrom = LocalDate.of(2026, 12, 1),
        title = "Appartement meublé 2 chambres à Bonapriso",
        summary = "175K FCFA / mois. Logement audité par Ndopify.",
        description = "Au 2e étage d'un petit immeuble calme.\n\nLe quartier est résidentiel.",
        url = "/douala/bonapriso/listing/123/appartement",
        verifiedAt = Date.from(LocalDate.of(2026, 10, 12).atStartOfDay(ZoneId.of("Africa/Douala")).toInstant()),
    )

    /** A sale in Bonapriso (250M FCFA) carrying a deposit, an advance, a lease term and a notice period saved earlier. */
    private val sale = listing.copy(
        listingType = ListingType.SALE,
        propertyType = PropertyType.VILLA,
        rooms = 5,
        price = 250_000_000,
        pricePeriodicityType = PeriodicityType.NONE,
        title = "Villa 5 chambres à Bonapriso",
        summary = "250M FCFA. Bien audité par Ndopify.",
        url = "/douala/bonapriso/listing/123/villa",
    )

    /**
     * A building sold as a whole: 12 unités on 3 étages, 850 m², carrying the rooms, the parking and the utility
     * flags a sale-only question would no longer save.
     */
    private val building = sale.copy(
        propertyType = PropertyType.BUILDING,
        rooms = 6,
        bathrooms = 4,
        parkings = 3,
        area = 850,
        units = 12,
        levels = 3,
        title = "Immeuble 12 unités à Bonapriso",
        summary = "250M FCFA. Bien audité par Ndopify.",
        url = "/douala/bonapriso/listing/123/immeuble",
    )

    private fun page(
        listing: Listing = this.listing,
        images: List<ListingImage> = emptyList(),
        locations: List<Location> = listOf(douala, bonapriso),
    ) = ListingPages.of(listing, images, locations, tenant, FORMATTER, today)

    @Test
    fun `the page carries the owner verification`() {
        assertFalse(page().ownershipVerified)
        assertTrue(page(listing = listing.copy(ownershipVerified = true)).ownershipVerified)
    }

    @Test
    fun `full listing`() {
        val page = page()

        assertEquals(123L, page.id)
        assertEquals("Appartement meublé 2 chambres à Bonapriso", page.title)
        assertEquals("175K FCFA / mois. Logement audité par Ndopify.", page.metaDescription)
        assertEquals("https://www.ndopify.cm/douala/bonapriso/listing/123/appartement", page.canonicalUrl)
        assertEquals("À louer", page.typeBadge)
        assertEquals("Bonapriso, Douala", page.place)
        assertEquals("près de la boulangerie Zepol", page.landmark)
        assertEquals("12 oct. 2026", page.verifiedAt)
        assertEquals("175K FCFA / mois", page.price)
        assertEquals("175K FCFA", page.priceAmount)
        assertEquals("/ mois", page.pricePeriod)
        assertEquals(
            listOf(
                Fact("bed", "2", "chambres"),
                Fact("bath", "2", "salles de bains"),
                Fact("area", "95", "m²"),
                Fact("sofa", null, "Meublé"),
                Fact("car", "1", "parking"),
            ),
            page.keyFacts,
        )
        assertEquals(
            listOf(
                "Type de bien" to "Appartement",
                "Ameublement" to "Meublé",
                "Chambres" to "2",
                "Salles de bains" to "2",
                "Salons" to "1",
                "Cuisines" to "1",
                "Surface" to "95 m²",
                "Étage" to "2e sur 3",
                "Parkings" to "1",
            ),
            page.specs,
        )
        assertEquals(
            listOf(
                "Loyer" to "175K FCFA / mois",
                "Caution" to "2 mois (350K FCFA)",
                "Avance sur loyer" to "3 mois (525K FCFA)",
                "Durée du bail" to "12 mois",
                "Préavis" to "1 mois",
                "Disponible" to "À partir du 01 déc. 2026",
            ),
            page.terms,
        )
        assertEquals(listOf("Caution : 2 mois", "Avance : 3 mois", "Disponible le 01 déc. 2026"), page.asideTerms)
        assertEquals(listOf("Au 2e étage d'un petit immeuble calme.", "Le quartier est résidentiel."), page.description)
        assertEquals("Apartment", page.schemaType)
        assertEquals("Douala", page.city)
        assertEquals("CM", page.countryCode)
    }

    @Test
    fun `no caution and no advance`() {
        val page = page(listing.copy(securityDeposit = 0, advanceRent = 0))

        assertEquals(
            listOf(
                "Loyer" to "175K\u00a0FCFA / mois",
                "Caution" to "Sans caution",
                "Avance sur loyer" to "Sans avance",
                "Durée du bail" to "12 mois",
                "Préavis" to "1 mois",
                "Disponible" to "À partir du 01 déc. 2026",
            ),
            page.terms,
        )
        assertEquals(listOf("Sans caution", "Sans avance", "Disponible le 01 déc. 2026"), page.asideTerms)
    }

    @Test
    fun `sold listing`() {
        val page = page(
            listing.copy(
                status = ListingStatus.SOLD,
                listingType = ListingType.SALE,
                closedAt = Date.from(LocalDate.of(2026, 10, 12).atStartOfDay(ZoneId.of("Africa/Douala")).toInstant()),
            ),
        )

        assertEquals("Vendu le 12 oct. 2026", page.typeBadge)
        assertEquals("Ce bien a été vendu le 12 oct. 2026.", page.closedNotice)
        assertEquals(
            "Ce bien a été vendu le 12 oct. 2026. Appartement meublé 2 chambres à Bonapriso",
            page.metaDescription,
        )
        assertEquals(emptyList(), page.terms)
        assertEquals(emptyList(), page.asideTerms)
    }

    @Test
    fun `rented listing`() {
        val page = page(
            listing.copy(
                status = ListingStatus.RENTED,
                closedAt = Date.from(LocalDate.of(2026, 10, 12).atStartOfDay(ZoneId.of("Africa/Douala")).toInstant()),
            ),
        )

        assertEquals("Loué le 12 oct. 2026", page.typeBadge)
        assertEquals("Ce bien a été loué le 12 oct. 2026.", page.closedNotice)
    }

    @Test
    fun `closed listing without a closing date`() {
        val page = page(listing.copy(status = ListingStatus.SOLD, closedAt = null))

        assertEquals("Vendu", page.typeBadge)
        assertEquals("Ce bien a été vendu.", page.closedNotice)
    }

    @Test
    fun `published listing has no closed notice`() {
        assertNull(page().closedNotice)
    }

    @Test
    fun `under offer sets the label, the notice, the note and the document title`() {
        val page = page(listing.copy(underOffer = true))

        assertTrue(page.underOffer)
        assertEquals("Sous offre", page.underOfferLabel)
        assertEquals(
            "Une offre a été acceptée par le propriétaire. L'annonce reste visible et les visites continuent ; " +
                "aucune nouvelle offre n'est acceptée.",
            page.underOfferNotice,
        )
        assertEquals(
            "Une offre a été acceptée. L'annonce reste visible et visitable ; aucune nouvelle offre n'est acceptée.",
            page.underOfferNote,
        )
        assertEquals("Appartement meublé 2 chambres à Bonapriso — Sous offre", page.documentTitle)
    }

    @Test
    fun `not under offer has no under-offer copy`() {
        val page = page(listing)

        assertFalse(page.underOffer)
        assertNull(page.underOfferLabel)
        assertNull(page.underOfferNotice)
        assertNull(page.underOfferNote)
        assertEquals("Appartement meublé 2 chambres à Bonapriso", page.documentTitle)
    }

    @Test
    fun `a closed listing is never under offer`() {
        val page = page(
            listing.copy(
                underOffer = true,
                status = ListingStatus.RENTED,
                closedAt = Date.from(LocalDate.of(2026, 10, 12).atStartOfDay(ZoneId.of("Africa/Douala")).toInstant()),
            ),
        )

        assertFalse(page.underOffer)
        assertNull(page.underOfferLabel)
        assertEquals("Loué le 12 oct. 2026", page.typeBadge)
        assertEquals("Appartement meublé 2 chambres à Bonapriso", page.documentTitle)
    }

    @Test
    fun amenities() {
        assertEquals(
            listOf(
                AmenityGroup("Eau", listOf("Compteur d'eau dédié", "Réservoir d'eau", "Forage")),
                AmenityGroup("Électricité", listOf("Compteur électrique dédié", "Groupe électrogène")),
                AmenityGroup("Accès", listOf("Route bitumée", "Accessible en voiture")),
                AmenityGroup("Sécurité", listOf("Clôturé et sécurisé", "Gardien", "Vidéosurveillance")),
            ),
            page().amenities,
        )
    }

    @Test
    fun `dedicated meter replaces the plain one`() {
        val page = page(
            Listing(
                waterMeter = true,
                dedicatedWaterMeter = true,
                electricityMeter = true,
                solarPanel = true,
                trackInaccessibleByCar = true,
            ),
        )

        assertEquals(
            listOf(
                AmenityGroup("Eau", listOf("Compteur d'eau dédié")),
                AmenityGroup("Électricité", listOf("Compteur électrique", "Panneaux solaires")),
                AmenityGroup("Accès", listOf("Piste accessible à pied seulement")),
            ),
            page.amenities,
        )
    }

    @Test
    fun `hero photo first`() {
        val images = listOf(
            ListingImage(id = 1, url = "https://cdn/1.jpg", title = "Salon"),
            ListingImage(id = 2, url = "https://cdn/2.jpg", description = "Chambre principale"),
            ListingImage(id = 3, url = "https://cdn/3.jpg"),
        )

        val page = page(listing.copy(heroImageId = 3), images)

        assertEquals(listOf("https://cdn/3.jpg", "https://cdn/1.jpg", "https://cdn/2.jpg"), page.photos.map { it.src })
        assertEquals(listOf(listing.title, "Salon", "Chambre principale"), page.photos.map { it.alt })
    }

    @Test
    fun `first photo without hero`() {
        val images = listOf(ListingImage(id = 1, url = "https://cdn/1.jpg"), ListingImage(id = 2, url = "https://cdn/2.jpg"))

        assertEquals("https://cdn/1.jpg", page(listing.copy(heroImageId = 99), images).photos.first().src)
    }

    @Test
    fun `no photo`() {
        assertTrue(page().photos.isEmpty())
    }

    @Test
    fun `photos - the view carries the renditions`() {
        val images = listOf(
            ListingImage(
                id = 1,
                url = "https://cdn/1.jpg",
                variants = listOf(
                    ImageVariant(240, 160, "https://ik/1-240.jpg"),
                    ImageVariant(960, 640, "https://ik/1-960.jpg"),
                    ImageVariant(2048, 1365, "https://ik/1-2048.jpg"),
                ),
                socialUrl = "https://ik/1-og.jpg",
            ),
        )

        val photo = page(images = images).photos.single()

        assertEquals("https://ik/1-960.jpg", photo.src)
        assertEquals("https://ik/1-2048.jpg", photo.fullSrc)
        assertEquals("https://ik/1-240.jpg", photo.thumbSrc)
        assertEquals("https://ik/1-og.jpg", photo.socialUrl)
        assertEquals("https://ik/1-240.jpg 240w, https://ik/1-960.jpg 960w, https://ik/1-2048.jpg 2048w", photo.srcSet)
        assertEquals(960, photo.width)
        assertEquals(640, photo.height)
    }

    @Test
    fun `photos - a listing image without variants falls back to its raw URL`() {
        val photo = page(images = listOf(ListingImage(id = 1, url = "https://cdn/1.jpg"))).photos.single()

        assertEquals("https://cdn/1.jpg", photo.src)
        assertEquals("https://cdn/1.jpg", photo.fullSrc)
        assertEquals("https://cdn/1.jpg", photo.thumbSrc)
        assertEquals("", photo.srcSet)
    }

    @Test
    fun `published without generated content`() {
        val page = page(listing.copy(title = null, summary = null, description = null))

        assertEquals("Appartement à louer à Bonapriso", page.title)
        assertEquals(page.title, page.metaDescription)
        assertTrue(page.description.isEmpty())
    }

    @Test
    fun `fallback title of a sale without type nor neighborhood`() {
        val page = page(
            listing.copy(title = null, listingType = ListingType.SALE, propertyType = null, neighborhoodId = null),
            locations = listOf(douala),
        )

        assertEquals("Logement à vendre à Douala", page.title)
        assertEquals("À vendre", page.typeBadge)
    }

    @Test
    fun `sparse listing`() {
        val page = page(
            listing.copy(
                neighborhoodId = null,
                landmark = null,
                rooms = null,
                bathrooms = null,
                furnitureType = FurnitureType.UNFURNISHED,
                parkings = null,
                livingRooms = null,
                kitchens = null,
                area = null,
                floorLevel = null,
                securityDeposit = null,
                advanceRent = null,
                leaseTerm = null,
                noticePeriod = null,
                availableFrom = today.minusDays(1),
                verifiedAt = null,
                url = null,
            ),
            locations = listOf(douala),
        )

        assertEquals("Douala", page.place)
        assertNull(page.landmark)
        assertNull(page.verifiedAt)
        assertNull(page.canonicalUrl)
        assertEquals(listOf(Fact("sofa", null, "Non meublé")), page.keyFacts)
        assertEquals(listOf("Type de bien" to "Appartement", "Ameublement" to "Non meublé"), page.specs)
        assertEquals(listOf("Loyer" to "175K FCFA / mois", "Disponible" to "Immédiatement"), page.terms)
        assertEquals(listOf("Disponible immédiatement"), page.asideTerms)
    }

    @Test
    fun `available without a date`() {
        assertEquals("Disponible" to "Immédiatement", page(listing.copy(availableFrom = null)).terms.last())
    }

    @Test
    fun `plural and floors`() {
        val page = page(listing.copy(rooms = 1, bathrooms = 1, parkings = 2, floorLevel = 1, levels = null))

        assertEquals(listOf("chambre", "salle de bains", "m²", "Meublé", "parkings"), page.keyFacts.map { it.label })
        assertEquals("1er", page.specs.toMap()["Étage"])
        assertEquals("Rez-de-chaussée", page(listing.copy(floorLevel = 0)).specs.toMap()["Étage"])
    }

    @Test
    fun `price periodicity`() {
        assertEquals("175K FCFA / an", page(listing.copy(pricePeriodicityType = PeriodicityType.YEARLY)).price)
        assertEquals("175K FCFA / semaine", page(listing.copy(pricePeriodicityType = PeriodicityType.WEEKLY)).price)
        assertEquals("175K FCFA / jour", page(listing.copy(pricePeriodicityType = PeriodicityType.DAILY)).price)
        val sale = page(listing.copy(price = 25_000_000, pricePeriodicityType = PeriodicityType.NONE))
        assertEquals("25M FCFA", sale.price)
        assertNull(sale.pricePeriod)
        // No amount next to the months of a price that isn't monthly
        assertEquals("Caution" to "2 mois", sale.terms[1])
    }

    @Test
    fun `schema type`() {
        assertEquals("House", page(listing.copy(propertyType = PropertyType.VILLA)).schemaType)
        assertEquals("Room", page(listing.copy(propertyType = PropertyType.ROOM)).schemaType)
        assertEquals("Apartment", page(listing.copy(propertyType = PropertyType.STUDIO)).schemaType)
        assertEquals("Accommodation", page(listing.copy(propertyType = PropertyType.OFFICE)).schemaType)
    }

    @Test
    fun `description paragraphs`() {
        assertEquals(listOf("A", "B", "C"), page(listing.copy(description = "A\n\n B\nC\n\n")).description)
    }

    @Test
    fun `never the agent's remarks`() {
        val page = page(listing.copy(agentRemarks = "Clé chez le gardien"))

        assertFalse(page.toString().contains("Clé chez le gardien"))
    }

    @Test
    fun `the conditions note is neutral`() {
        assertEquals("Les visites sont organisées par votre agent.", page().termsNote)
    }

    @Test
    fun `a sale listing's conditions are price and availability only`() {
        val page = page(sale.copy(availableFrom = LocalDate.of(2026, 12, 1)))

        assertTrue(page.sale)
        assertEquals("Prix et conditions", page.conditionsTitle)
        assertEquals(listOf("Prix", "Disponible"), page.terms.map { it.first })
        assertEquals(listOf("250M\u00A0FCFA", "À partir du 01 déc. 2026"), page.terms.map { it.second })
        assertEquals(listOf("Disponible le 01 déc. 2026"), page.asideTerms)
        assertNull(page.pricePeriod)
        assertEquals("250M\u00A0FCFA", page.price)
    }

    @Test
    fun `a sale listing never renders a stored rental term`() {
        val page = page(sale)
        val terms = page.terms.map { it.first } + page.asideTerms

        // The fixture carries a deposit, an advance, a lease term and a notice period: none reaches the conditions
        listOf("Loyer", "Caution", "Avance sur loyer", "Durée du bail", "Préavis", "Meublé").forEach {
            assertFalse(terms.contains(it), it)
        }
        assertEquals(listOf("Prix", "Disponible"), page.terms.map { it.first })
        assertEquals(listOf("Disponible le 01 déc. 2026"), page.asideTerms)
    }

    @Test
    fun `a sale listing never renders a stored furniture type`() {
        val page = page(sale)

        // The fixture carries a furniture type saved before the sale: no key fact nor spec row shows it
        assertFalse(page.keyFacts.any { it.label == "Meublé" }, "no furniture fact on a sale")
        assertFalse(page.specs.any { it.first == "Ameublement" }, "no furniture row on a sale")

        // A rental keeps both
        assertTrue(page().keyFacts.any { it.label == "Meublé" })
        assertTrue(page().specs.contains("Ameublement" to "Meublé"))
    }

    @Test
    fun `a sale listing available immediately`() {
        val page = page(sale.copy(availableFrom = null))

        assertEquals(listOf("Prix" to "250M\u00A0FCFA", "Disponible" to "Immédiatement"), page.terms)
        assertEquals(listOf("Disponible immédiatement"), page.asideTerms)
    }

    @Test
    fun `a closed sale listing keeps no conditions`() {
        val page = page(
            sale.copy(
                status = ListingStatus.SOLD,
                closedAt = Date.from(LocalDate.of(2026, 10, 12).atStartOfDay(ZoneId.of("Africa/Douala")).toInstant()),
            ),
        )

        assertTrue(page.sale)
        assertEquals("Vendu le 12 oct. 2026", page.typeBadge)
        assertEquals(emptyList(), page.terms)
        assertEquals(emptyList(), page.asideTerms)
    }

    @Test
    fun `a rental listing keeps its rental conditions title`() {
        assertFalse(page().sale)
        assertEquals("Conditions de location", page().conditionsTitle)
    }

    @Test
    fun `a sold building reads its units, its levels and its surface`() {
        val page = page(building)

        assertEquals(
            listOf(
                Fact("building", "12", "unités"),
                Fact("stairs", "3", "étages"),
                Fact("area", "850", "m²"),
            ),
            page.keyFacts,
        )
        assertEquals(
            listOf(
                "Type de bien" to "Immeuble",
                "Unités" to "12",
                "Étages" to "3",
                "Surface" to "850 m²",
            ),
            page.specs,
        )
    }

    @Test
    fun `a sold building shows no amenity, even with utility flags saved`() {
        // The fixture carries water, electricity and access flags: a building sale asks none of them
        assertEquals(emptyList(), page(building.copy(waterMeter = true, waterWell = true, generatorSet = true)).amenities)
    }

    @Test
    fun `a sold building without counts shows neither`() {
        val page = page(building.copy(units = null, levels = null))

        assertEquals(listOf(Fact("area", "850", "m²")), page.keyFacts)
        assertEquals(listOf("Type de bien" to "Immeuble", "Surface" to "850 m²"), page.specs)
    }

    @Test
    fun `a sale villa keeps its rooms, its bathrooms and its parking`() {
        val page = page(sale)

        assertEquals(
            listOf(
                Fact("bed", "5", "chambres"),
                Fact("bath", "2", "salles de bains"),
                Fact("area", "95", "m²"),
                Fact("car", "1", "parking"),
            ),
            page.keyFacts,
        )
        assertEquals(
            listOf(
                "Type de bien" to "Villa",
                "Chambres" to "5",
                "Salles de bains" to "2",
                "Salons" to "1",
                "Cuisines" to "1",
                "Surface" to "95 m²",
                "Étage" to "2e sur 3",
                "Parkings" to "1",
            ),
            page.specs,
        )
        assertTrue(page.amenities.isNotEmpty())
    }

    @Test
    fun `a rented building keeps today's key facts and specs`() {
        val page = page(building.copy(listingType = ListingType.RENTAL, units = null))

        assertEquals(
            listOf(
                Fact("bed", "6", "chambres"),
                Fact("bath", "4", "salles de bains"),
                Fact("area", "850", "m²"),
                Fact("sofa", null, "Meublé"),
                Fact("car", "3", "parkings"),
            ),
            page.keyFacts,
        )
        assertEquals(
            listOf(
                "Type de bien" to "Immeuble",
                "Ameublement" to "Meublé",
                "Chambres" to "6",
                "Salles de bains" to "4",
                "Salons" to "1",
                "Cuisines" to "1",
                "Surface" to "850 m²",
                "Étage" to "2e sur 3",
                "Parkings" to "3",
            ),
            page.specs,
        )
    }
}
