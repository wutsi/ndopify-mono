package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.FinancingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateLabelsTest {
    @Test
    fun category() {
        assertEquals("Résidentiel", MandateLabels.category(PropertyCategory.RESIDENTIAL))
        assertEquals("Commercial", MandateLabels.category(PropertyCategory.COMMERCIAL))
        assertNull(MandateLabels.category(PropertyCategory.UNKNOWN))
    }

    @Test
    fun propertyType() {
        assertEquals("Appartement", MandateLabels.propertyType(PropertyType.APARTMENT))
        assertEquals("Tout type de bien", MandateLabels.propertyType(null))
        assertEquals("Tout type de bien", MandateLabels.propertyType(PropertyType.UNKNOWN))
    }

    @Test
    fun furniture() {
        assertEquals("Oui", MandateLabels.furniture(FurnitureType.FULLY_FURNISHED))
        assertEquals("Non", MandateLabels.furniture(FurnitureType.UNFURNISHED))
        assertEquals("Indifférent", MandateLabels.furniture(null))
    }

    @Test
    fun price() {
        assertEquals(
            "150K\u00a0FCFA / mois",
            MandateLabels.price(
                Money(amount = 150000, currency = "XAF", periodicity = PeriodicityType.MONTHLY),
                FORMATTER
            ),
        )
        assertEquals("2,5K\u00a0CAD", MandateLabels.price(Money(amount = 2500, currency = "CAD"), FORMATTER))
        assertEquals(
            "152,5K\u00a0FCFA / mois",
            MandateLabels.price(Money(152500, "XAF", PeriodicityType.MONTHLY), FORMATTER),
        )
    }

    @Test
    fun amenityGroups() {
        val mandate = Mandate(waterMeter = true, waterWell = true, securityGuard = true)

        assertEquals(
            listOf("Accès à l'eau" to "Compteur d'eau, Forage", "Sécurité" to "Gardien de sécurité"),
            MandateLabels.amenityGroups(mandate),
        )
        assertEquals(emptyList(), MandateLabels.amenityGroups(Mandate()))
    }

    @Test
    fun `project words a purchase`() {
        assertEquals("Location, usage résidentiel", MandateLabels.project(PropertyCategory.RESIDENTIAL, null))
        assertEquals("Location, usage commercial", MandateLabels.project(PropertyCategory.COMMERCIAL, ListingType.RENTAL))
        assertEquals("Achat, usage résidentiel", MandateLabels.project(PropertyCategory.RESIDENTIAL, ListingType.SALE))
        assertEquals("Achat, usage commercial", MandateLabels.project(PropertyCategory.COMMERCIAL, ListingType.SALE))
        assertNull(MandateLabels.project(null, ListingType.SALE))
    }

    @Test
    fun `the owner project words a sale`() {
        assertEquals("Location, usage résidentiel", MandateLabels.ownerProject(PropertyCategory.RESIDENTIAL, ListingType.RENTAL))
        assertEquals("Vente, usage résidentiel", MandateLabels.ownerProject(PropertyCategory.RESIDENTIAL, ListingType.SALE))
        assertEquals("Vente, usage commercial", MandateLabels.ownerProject(PropertyCategory.COMMERCIAL, ListingType.SALE))
        assertNull(MandateLabels.ownerProject(null, ListingType.SALE))
    }

    @Test
    fun `move in term words a purchase`() {
        assertEquals("Date d'emménagement", MandateLabels.moveInTerm(null, PropertyCategory.RESIDENTIAL))
        assertEquals("Date d'installation", MandateLabels.moveInTerm(ListingType.RENTAL, PropertyCategory.COMMERCIAL))
        assertEquals("Achat prévu", MandateLabels.moveInTerm(ListingType.SALE, PropertyCategory.RESIDENTIAL))
        assertEquals("Achat prévu", MandateLabels.moveInTerm(ListingType.SALE, PropertyCategory.COMMERCIAL))
    }

    @Test
    fun `ownership documents are named or none declared`() {
        assertEquals(
            "Titre foncier · Plan de bornage",
            MandateLabels.ownershipDocuments(listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN)),
        )
        assertEquals("Aucun document déclaré", MandateLabels.ownershipDocuments(emptyList()))
        assertEquals(
            "Certificat de propriété",
            MandateLabels.ownershipDocuments(listOf(TitleDocumentType.CERTIFICATE_OF_OWNERSHIP)),
        )
    }

    @Test
    fun `title documents are named or none`() {
        assertEquals("Titre foncier · Plan de bornage", MandateLabels.titleDocuments(
            listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
        ))
        assertEquals("Aucun document exigé", MandateLabels.titleDocuments(emptyList()))
        assertEquals(
            "Certificat de propriété",
            MandateLabels.titleDocuments(listOf(TitleDocumentType.CERTIFICATE_OF_OWNERSHIP)),
        )
    }

    @Test
    fun party() {
        assertEquals("Propriétaire", MandateLabels.party(MandateType.LISTING))
        assertEquals("Locataire", MandateLabels.party(MandateType.SEARCH))
    }

    @Test
    fun `a sale's parties are the owner and the buyer`() {
        assertEquals("Propriétaire", MandateLabels.party(MandateType.LISTING, ListingType.SALE))
        assertEquals("Acheteur", MandateLabels.party(MandateType.SEARCH, ListingType.SALE))
        assertEquals("Propriétaire", MandateLabels.party(MandateType.LISTING, ListingType.RENTAL))
        assertEquals("Locataire", MandateLabels.party(MandateType.SEARCH, ListingType.RENTAL))

        assertEquals(
            "Propriétaire · Terrain",
            MandateLabels.title(
                Mandate(mandateType = MandateType.LISTING, listingType = ListingType.SALE, propertyType = PropertyType.LAND),
            ),
        )
        assertEquals(
            "Acheteur · Maison",
            MandateLabels.title(
                Mandate(mandateType = MandateType.SEARCH, listingType = ListingType.SALE, propertyType = PropertyType.HOUSE),
            ),
        )
    }

    @Test
    fun `the amount and date terms follow the listing type`() {
        assertEquals("Loyer", MandateLabels.amountTerm(owner = true, listingType = ListingType.RENTAL))
        assertEquals("Prix", MandateLabels.amountTerm(owner = true, listingType = ListingType.SALE))
        assertEquals("Budget", MandateLabels.amountTerm(owner = false, listingType = ListingType.RENTAL))
        assertEquals("Budget", MandateLabels.amountTerm(owner = false, listingType = ListingType.SALE))

        assertEquals("Loyer", MandateLabels.listingPriceTerm(ListingType.RENTAL))
        assertEquals("Prix", MandateLabels.listingPriceTerm(ListingType.SALE))
        assertEquals("Loyer", MandateLabels.listingPriceTerm(null))

        assertEquals("Disponibilité", MandateLabels.dateTerm(owner = true, listingType = ListingType.SALE))
        assertEquals("Disponibilité", MandateLabels.dateTerm(owner = true, listingType = ListingType.RENTAL))
        assertEquals("Achat prévu", MandateLabels.dateTerm(owner = false, listingType = ListingType.SALE))
        assertEquals("Emménagement", MandateLabels.dateTerm(owner = false, listingType = ListingType.RENTAL))
    }

    @Test
    fun `a sale's criteria read its price and its purchase date`() {
        val listing = Mandate(
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            propertyType = PropertyType.LAND,
            cityId = 1,
            price = Money(45_000_000, "XAF", PeriodicityType.NONE),
            availableFrom = LocalDate.of(2026, 12, 1),
        )
        val search = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.SALE,
            propertyType = PropertyType.HOUSE,
            cityId = 1,
            price = Money(45_000_000, "XAF", PeriodicityType.NONE),
            movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
        )

        assertEquals(
            "Prix" to "45M\u00a0FCFA",
            MandateLabels.criteria(listing, LOCATIONS, FORMATTER).first { it.first == "Prix" },
        )
        assertEquals(
            "Disponibilité" to "Dès le 01 déc. 2026",
            MandateLabels.criteria(listing, LOCATIONS, FORMATTER).first { it.first == "Disponibilité" },
        )
        assertEquals(
            "Budget" to "45M\u00a0FCFA",
            MandateLabels.criteria(search, LOCATIONS, FORMATTER).first { it.first == "Budget" },
        )
        assertEquals(
            "Achat prévu" to "Dans 1 à 3\u00a0mois",
            MandateLabels.criteria(search, LOCATIONS, FORMATTER).first { it.first == "Achat prévu" },
        )
    }

    @Test
    fun shortPropertyType() {
        assertEquals("Boutique", MandateLabels.shortPropertyType(PropertyType.RETAIL))
        assertEquals("Entrepôt", MandateLabels.shortPropertyType(PropertyType.INDUSTRIAL))
        assertEquals("Maison", MandateLabels.shortPropertyType(PropertyType.HOUSE))
        assertNull(MandateLabels.shortPropertyType(null))
    }

    @Test
    fun title() {
        assertEquals(
            "Propriétaire · Appartement",
            MandateLabels.title(Mandate(mandateType = MandateType.LISTING, propertyType = PropertyType.APARTMENT)),
        )
        assertEquals("Locataire", MandateLabels.title(Mandate(mandateType = MandateType.SEARCH)))
    }

    @Test
    fun criteria() {
        val mandate = Mandate(
            mandateType = MandateType.SEARCH,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.APARTMENT,
            cityId = 1,
            neighborhoodIds = listOf(11, 12),
            rooms = "3",
            parkings = "0",
            area = 80,
            waterWell = true,
            price = Money(150000, "XAF", PeriodicityType.MONTHLY),
            movingPeriod = MovingPeriod.WITHIN_1_MONTH,
            comments = "Près d'une école",
        )

        assertEquals(
            listOf(
                "Secteurs" to "Kotto, Logpom — Douala",
                "Budget" to "150K\u00a0FCFA / mois",
                "Emménagement" to "Dans moins d'1\u00a0mois",
                "Catégorie" to "Résidentiel",
                "Type de propriété" to "Appartement",
                "Meublé" to "Indifférent",
                "Chambres" to "3",
                "Parking" to "Aucune",
                "Surface souhaitée" to "80 m²",
                "Accès à l'eau" to "Forage",
                "Autres précisions" to "Près d'une école",
            ),
            MandateLabels.criteria(mandate, LOCATIONS, FORMATTER),
        )
    }

    @Test
    fun `criteria - a rental's lease term comes right after the date`() {
        val mandate = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.RENTAL,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.APARTMENT,
            cityId = 1,
            rooms = "3",
            price = Money(150000, "XAF", PeriodicityType.MONTHLY),
            movingPeriod = MovingPeriod.WITHIN_1_MONTH,
            leaseTerm = 2,
        )

        val rows = MandateLabels.criteria(mandate, LOCATIONS, FORMATTER)

        assertEquals("Emménagement", rows[2].first)
        assertEquals("Durée du bail" to "2 mois", rows[3])
        assertEquals(1, rows.count { it.first == "Durée du bail" })
    }

    @Test
    fun `criteria - no lease term row without a term, nor for a sale`() {
        val rental = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.RENTAL,
            cityId = 1,
            price = Money(150000, "XAF", PeriodicityType.MONTHLY),
        )
        val sale = rental.copy(listingType = ListingType.SALE, price = Money(15_000_000, "XAF", PeriodicityType.NONE), leaseTerm = 12)

        assertTrue(MandateLabels.criteria(rental, LOCATIONS, FORMATTER).none { it.first == "Durée du bail" })
        assertTrue(MandateLabels.criteria(sale, LOCATIONS, FORMATTER).none { it.first == "Durée du bail" })
    }

    @Test
    fun `criteria - landlord, whole city, follow-ups that don't apply`() {
        val mandate = Mandate(
            mandateType = MandateType.LISTING,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.LAND,
            cityId = 1,
            rooms = "3",
            parkings = "1",
            price = Money(50000, "XAF", PeriodicityType.MONTHLY),
            movingPeriod = MovingPeriod.AFTER_3_MONTHS,
        )

        assertEquals(
            listOf(
                "Secteur" to "Toute la ville — Douala",
                "Loyer" to "50K\u00a0FCFA / mois",
                "Disponibilité" to "Dans plus de 3\u00a0mois",
                "Catégorie" to "Résidentiel",
                "Type de propriété" to "Terrain",
            ),
            MandateLabels.criteria(mandate, LOCATIONS, FORMATTER),
        )
    }

    @Test
    fun `criteria - a land purchase has no furniture row and shows its financing and documents`() {
        val mandate = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.LAND,
            cityId = 1,
            area = 400,
            furnitureType = FurnitureType.FULLY_FURNISHED, // left over from an earlier answer
            price = Money(10_000_000, "XAF", PeriodicityType.NONE),
            movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
            financingType = FinancingType.CASH,
            titleDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
        )

        val rows = MandateLabels.criteria(mandate, LOCATIONS, FORMATTER)

        assertEquals("10M\u00a0FCFA", rows.single { it.first == "Budget" }.second)
        assertEquals(emptyList(), rows.filter { it.first == "Meublé" })
        assertEquals("Comptant", rows.single { it.first == "Financement" }.second)
        assertEquals(
            "Titre foncier · Plan de bornage",
            rows.single { it.first == "Documents exigés" }.second,
        )
    }

    @Test
    fun `criteria - a land purchase without documents says so`() {
        val mandate = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.LAND,
            cityId = 1,
            price = Money(10_000_000, "XAF", PeriodicityType.NONE),
            financingType = FinancingType.UNDECIDED,
        )

        val rows = MandateLabels.criteria(mandate, LOCATIONS, FORMATTER)

        assertEquals("Pas encore décidé", rows.single { it.first == "Financement" }.second)
        assertEquals("Aucun document exigé", rows.single { it.first == "Documents exigés" }.second)
    }

    @Test
    fun `criteria - a rental is unchanged`() {
        val mandate = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.RENTAL,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.APARTMENT,
            cityId = 1,
            rooms = "3",
            price = Money(150000, "XAF", PeriodicityType.MONTHLY),
            movingPeriod = MovingPeriod.WITHIN_1_MONTH,
            financingType = FinancingType.CASH, // never kept for a rental
        )

        val rows = MandateLabels.criteria(mandate, LOCATIONS, FORMATTER)

        assertEquals("150K\u00a0FCFA / mois", rows.single { it.first == "Budget" }.second)
        assertEquals("Indifférent", rows.single { it.first == "Meublé" }.second)
        assertEquals(emptyList(), rows.filter { it.first == "Financement" })
        assertEquals(emptyList(), rows.filter { it.first == "Documents exigés" })
    }

    @Test
    fun `criteria - landlord, availability date`() {
        val with = Mandate(
            mandateType = MandateType.LISTING,
            cityId = 1,
            availableFrom = LocalDate.of(2026, 11, 3),
            movingPeriod = MovingPeriod.AFTER_3_MONTHS
        )
        val without = with.copy(availableFrom = null)

        assertEquals("Disponibilité" to "Dès le 03 nov. 2026", MandateLabels.criteria(with, LOCATIONS, FORMATTER)[2])
        assertEquals("Disponibilité" to "Dans plus de 3\u00a0mois", MandateLabels.criteria(without, LOCATIONS, FORMATTER)[2])
    }

    @Test
    fun `criteria - client ignores the availability date`() {
        val mandate = Mandate(
            mandateType = MandateType.SEARCH,
            cityId = 1,
            availableFrom = LocalDate.of(2026, 11, 3),
            movingPeriod = MovingPeriod.AFTER_3_MONTHS
        )

        assertEquals("Emménagement" to "Dans plus de 3\u00a0mois", MandateLabels.criteria(mandate, LOCATIONS, FORMATTER)[2])
    }

    @Test
    fun `criteria - client, any type`() {
        // The follow-up questions need a usage: without a category, only the facts are read (#304).
        val rows = MandateLabels.criteria(Mandate(mandateType = MandateType.SEARCH, cityId = 1), LOCATIONS, FORMATTER)

        assertEquals("Type de propriété" to "Indifférent", rows[4])
        assertTrue(rows.none { it.first == "Meublé" || it.first == "Parking" })
    }

    companion object {
        private val LOCATIONS = mapOf(
            1L to Location(id = 1, name = "Douala"),
            11L to Location(id = 11, name = "Kotto"),
            12L to Location(id = 12, name = "Logpom"),
        )
    }

    @Test
    fun `a land sale has no furniture row and shows its documents`() {
        val mandate = Mandate(
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.LAND,
            cityId = 1,
            area = 800,
            furnitureType = FurnitureType.FULLY_FURNISHED, // left over from an earlier answer
            price = Money(45_000_000, "XAF", PeriodicityType.NONE),
            availableFrom = LocalDate.of(2026, 12, 1),
            ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
        )

        val rows = MandateLabels.criteria(mandate, LOCATIONS, FORMATTER)

        assertTrue(rows.none { it.first == "Meublé" })
        assertEquals("Titre foncier · Plan de bornage", rows.first { it.first == "Document de propriété" }.second)
    }

    @Test
    fun `a building sale's criteria read its étages and its unités`() {
        val mandate = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.BUILDING,
            cityId = 1,
            levels = 3,
            units = 12,
            area = 850,
            waterWell = true, // left over from an earlier answer
            price = Money(250_000_000, "XAF", PeriodicityType.NONE),
            movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
        )

        assertEquals(
            listOf(
                "Secteur" to "Toute la ville — Douala",
                "Budget" to "250M\u00a0FCFA",
                "Achat prévu" to "Dans 1 à 3\u00a0mois",
                "Catégorie" to "Commercial",
                "Type de propriété" to "Immeuble",
                "Étages" to "3",
                "Unités" to "12",
                "Surface souhaitée" to "850 m²",
                "Documents exigés" to "Aucun document exigé",
            ),
            MandateLabels.criteria(mandate, LOCATIONS, FORMATTER),
        )
    }

    @Test
    fun `a rented building keeps today's criteria and shows no count`() {
        val mandate = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.RENTAL,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.BUILDING,
            cityId = 1,
            levels = 3, // left over from an earlier answer
            units = 12,
            price = Money(150_000, "XAF", PeriodicityType.MONTHLY),
            movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
        )

        val rows = MandateLabels.criteria(mandate, LOCATIONS, FORMATTER)

        assertEquals(emptyList(), rows.filter { it.first == "Étages" || it.first == "Unités" })
        assertEquals("Indifférent", rows.single { it.first == "Parking" }.second)
        assertTrue(rows.none { it.first == "Chambres" })
    }

    @Test
    fun `a sale villa keeps its rooms and shows no count`() {
        val mandate = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.VILLA,
            cityId = 1,
            rooms = "3",
            levels = 3, // left over from an earlier answer
            units = 12,
            price = Money(45_000_000, "XAF", PeriodicityType.NONE),
            movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
        )

        val rows = MandateLabels.criteria(mandate, LOCATIONS, FORMATTER)

        assertEquals("3", rows.single { it.first == "Chambres" }.second)
        assertTrue(rows.none { it.first == "Étages" || it.first == "Unités" })
    }

    @Test
    fun `a rental criteria is unchanged`() {
        val mandate = Mandate(
            mandateType = MandateType.LISTING,
            listingType = ListingType.RENTAL,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.APARTMENT,
            cityId = 1,
            neighborhoodIds = listOf(11, 12),
            furnitureType = FurnitureType.UNFURNISHED,
            rooms = "3",
            parkings = "0",
            area = 80,
            price = Money(150_000, "XAF", PeriodicityType.MONTHLY),
            availableFrom = LocalDate.of(2026, 12, 1),
        )

        val rows = MandateLabels.criteria(mandate, LOCATIONS, FORMATTER)

        assertTrue(rows.any { it.first == "Meublé" })
        assertTrue(rows.none { it.first == "Document de propriété" })
        assertEquals("150K\u00a0FCFA / mois", rows.first { it.first == "Loyer" }.second)
    }

    @Test
    fun `a sale of any type shows its documents`() {
        val villa = Mandate(
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.HOUSE,
            cityId = 1,
            ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE),
        )

        assertEquals("Titre foncier", MandateLabels.criteria(villa, emptyMap(), FORMATTER).toMap()["Document de propriété"])
        assertNull(
            MandateLabels.criteria(villa.copy(ownershipDocuments = emptyList()), emptyMap(), FORMATTER)
                .toMap()["Document de propriété"],
        )

        val search = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.APARTMENT,
            cityId = 1,
            titleDocuments = emptyList(),
        )
        assertEquals(
            "Aucun document exigé",
            MandateLabels.criteria(search, emptyMap(), FORMATTER).toMap()["Documents exigés"],
        )
    }

    @Test
    fun `a residential sale shows its furniture, a rental office none`() {
        val villa = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.VILLA,
            cityId = 1,
            furnitureType = FurnitureType.FULLY_FURNISHED,
        )
        assertEquals("Oui", MandateLabels.criteria(villa, emptyMap(), FORMATTER).toMap()["Meublé"])

        val office = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.RENTAL,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.OFFICE,
            cityId = 1,
            furnitureType = FurnitureType.FULLY_FURNISHED,
        )
        assertNull(MandateLabels.criteria(office, emptyMap(), FORMATTER).toMap()["Meublé"])
    }

    @Test
    fun `a room's parkings show`() {
        val room = Mandate(
            mandateType = MandateType.SEARCH,
            listingType = ListingType.RENTAL,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.ROOM,
            cityId = 1,
            parkings = "1",
        )

        assertEquals("1", MandateLabels.criteria(room, emptyMap(), FORMATTER).toMap()["Parking"])
    }
}
