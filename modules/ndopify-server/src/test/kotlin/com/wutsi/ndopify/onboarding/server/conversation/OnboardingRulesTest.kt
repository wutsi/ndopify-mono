package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.server.service.RentalTerms
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingRulesTest {
    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        countryCode = "CM",
        currencyCode = "XAF",
        currencySymbol = "FCFA",
        locales = listOf("fr-CM"),
        numberFormat = "#,##0",
        monetaryFormat = "#,##0 FCFA",
        dateFormat = "dd MMM yyyy",
        timeFormat = "HH:mm",
        timeZone = "Africa/Douala",
    )

    @Test
    fun `AC6 - category and type maps and labels mirror Proposer un bien`() {
        val residential = PropertyCategory.RESIDENTIAL
        val commercial = PropertyCategory.COMMERCIAL

        assertEquals(
            listOf(
                PropertyType.APARTMENT, PropertyType.HOUSE, PropertyType.ROOM, PropertyType.STUDIO,
                PropertyType.DUPLEX,
            ),
            OnboardingRules.propertyTypes(residential, ListingType.RENTAL),
        )
        assertEquals(
            listOf(PropertyType.OFFICE, PropertyType.RETAIL, PropertyType.INDUSTRIAL),
            OnboardingRules.propertyTypes(commercial, ListingType.RENTAL),
        )
        assertFalse(OnboardingRules.propertyTypes(residential, ListingType.RENTAL).contains(PropertyType.LAND))
        assertFalse(OnboardingRules.propertyTypes(residential, ListingType.RENTAL).contains(PropertyType.BUILDING))
        assertFalse(OnboardingRules.propertyTypes(commercial, ListingType.RENTAL).contains(PropertyType.LAND))
        assertFalse(OnboardingRules.propertyTypes(commercial, ListingType.RENTAL).contains(PropertyType.BUILDING))

        assertEquals(
            listOf(
                PropertyType.APARTMENT, PropertyType.HOUSE, PropertyType.STUDIO, PropertyType.DUPLEX,
                PropertyType.LAND,
            ),
            OnboardingRules.propertyTypes(residential, ListingType.SALE),
        )
        assertEquals(
            listOf(
                PropertyType.OFFICE, PropertyType.RETAIL, PropertyType.INDUSTRIAL, PropertyType.LAND,
                PropertyType.BUILDING,
            ),
            OnboardingRules.propertyTypes(commercial, ListingType.SALE),
        )
        assertFalse(OnboardingRules.propertyTypes(residential, ListingType.SALE).contains(PropertyType.ROOM))
        assertFalse(OnboardingRules.propertyTypes(commercial, ListingType.SALE).contains(PropertyType.ROOM))

        assertTrue(OnboardingRules.typeFits(residential, PropertyType.APARTMENT, ListingType.RENTAL))
        assertTrue(OnboardingRules.typeFits(commercial, PropertyType.OFFICE, ListingType.RENTAL))
        assertFalse(OnboardingRules.typeFits(commercial, PropertyType.APARTMENT, ListingType.RENTAL))
        assertFalse(OnboardingRules.typeFits(residential, PropertyType.LAND, ListingType.RENTAL))
        assertFalse(OnboardingRules.typeFits(residential, PropertyType.BUILDING, ListingType.RENTAL))
        assertFalse(OnboardingRules.typeFits(commercial, PropertyType.LAND, ListingType.RENTAL))
        assertFalse(OnboardingRules.typeFits(commercial, PropertyType.BUILDING, ListingType.RENTAL))
        assertFalse(OnboardingRules.typeFits(null, PropertyType.APARTMENT, ListingType.RENTAL))
        assertFalse(OnboardingRules.typeFits(residential, PropertyType.UNKNOWN, ListingType.RENTAL))
        assertFalse(OnboardingRules.typeFits(residential, PropertyType.VILLA, ListingType.RENTAL))
        assertFalse(OnboardingRules.typeFits(residential, null, ListingType.RENTAL))
        assertTrue(OnboardingRules.typeFits(residential, PropertyType.LAND, ListingType.SALE))
        assertTrue(OnboardingRules.typeFits(commercial, PropertyType.LAND, ListingType.SALE))
        assertTrue(OnboardingRules.typeFits(commercial, PropertyType.BUILDING, ListingType.SALE))
        assertFalse(OnboardingRules.typeFits(residential, PropertyType.BUILDING, ListingType.SALE))
        assertFalse(OnboardingRules.typeFits(residential, PropertyType.ROOM, ListingType.SALE))
        assertFalse(OnboardingRules.typeFits(commercial, PropertyType.ROOM, ListingType.SALE))

        assertEquals(
            listOf(
                "Appartement",
                "Villa, maison",
                "Chambre",
                "Studio",
                "Duplex",
                "Bureau",
                "Boutique, local commercial",
                "Entrepôt, local industriel",
                "Terrain",
                "Immeuble entier",
            ),
            listOf(
                PropertyType.APARTMENT,
                PropertyType.HOUSE,
                PropertyType.ROOM,
                PropertyType.STUDIO,
                PropertyType.DUPLEX,
                PropertyType.OFFICE,
                PropertyType.RETAIL,
                PropertyType.INDUSTRIAL,
                PropertyType.LAND,
                PropertyType.BUILDING,
            ).map { OnboardingRules.typeLabel(it) },
        )
        assertEquals("VILLA", OnboardingRules.typeLabel(PropertyType.VILLA))
        assertEquals("Résidentiel", OnboardingRules.categoryLabel(PropertyCategory.RESIDENTIAL))
        assertEquals("Commercial", OnboardingRules.categoryLabel(PropertyCategory.COMMERCIAL))

        assertEquals(5_000L, OnboardingRules.MIN_MONTHLY_RENT)
        assertEquals(RentalTerms.MAX_MONTHS, OnboardingRules.MAX_MONTHS)
        assertEquals(1, OnboardingRules.MIN_LEASE_MONTHS)
        assertEquals(12, OnboardingRules.MAX_LEASE_MONTHS)
        assertEquals(10, OnboardingRules.LIST_LIMIT)
    }

    @Test
    fun `AC5 - names, e-mail and WhatsApp are validated and normalised`() {
        assertEquals(AnswerResult.Valid("Étienne"), OnboardingRules.cleanName("  Étienne  ", "prénom"))
        assertEquals(AnswerResult.Valid("Jean-Pierre"), OnboardingRules.cleanName("Jean-Pierre", "prénom"))
        assertEquals(AnswerResult.Valid("N'Guessan"), OnboardingRules.cleanName("N'Guessan", "nom"))
        assertEquals(AnswerResult.Valid("O’Neil"), OnboardingRules.cleanName("O’Neil", "nom"))
        assertEquals(
            AnswerResult.Invalid("Ce champ est obligatoire. Envoyez le prénom du propriétaire."),
            OnboardingRules.cleanName("   ", "prénom"),
        )
        assertEquals(
            AnswerResult.Invalid("Ce champ est obligatoire. Envoyez le prénom du propriétaire."),
            OnboardingRules.cleanName(null, "prénom"),
        )
        assertEquals(
            AnswerResult.Invalid("Ce champ est obligatoire. Envoyez le nom du propriétaire."),
            OnboardingRules.cleanName("", "nom"),
        )
        assertEquals(
            AnswerResult.Invalid("Utilisez uniquement des lettres, des espaces, des tirets ou des apostrophes."),
            OnboardingRules.cleanName("Étienne2", "prénom"),
        )
        assertEquals(
            AnswerResult.Invalid("Utilisez uniquement des lettres, des espaces, des tirets ou des apostrophes."),
            OnboardingRules.cleanName("Aïcha T.", "prénom"),
        )

        assertEquals(
            AnswerResult.Valid("etienne.nkoulou@exemple.test"),
            OnboardingRules.cleanEmail("  Etienne.Nkoulou@Exemple.TEST "),
        )
        assertEquals(
            AnswerResult.Invalid("Ce champ est obligatoire. Envoyez l'e-mail du propriétaire."),
            OnboardingRules.cleanEmail("  "),
        )
        assertEquals(
            AnswerResult.Invalid("Ce champ est obligatoire. Envoyez l'e-mail du propriétaire."),
            OnboardingRules.cleanEmail(null),
        )
        assertEquals(
            AnswerResult.Invalid("Adresse e-mail invalide. Exemple : nom@exemple.test."),
            OnboardingRules.cleanEmail("etienne.nkoulou@exemple"),
        )
        assertEquals(
            AnswerResult.Invalid("Adresse e-mail invalide. Exemple : nom@exemple.test."),
            OnboardingRules.cleanEmail("Nkoulou"),
        )

        assertEquals(AnswerResult.Valid("+237690000042"), OnboardingRules.cleanWhatsapp("+237 6 90 00 00 42", tenant))
        assertEquals(AnswerResult.Valid("+237690000042"), OnboardingRules.cleanWhatsapp("690000042", tenant))
        assertEquals(
            AnswerResult.Invalid("Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire."),
            OnboardingRules.cleanWhatsapp(" ", tenant),
        )
        assertEquals(
            AnswerResult.Invalid("Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire."),
            OnboardingRules.cleanWhatsapp(null, tenant),
        )
        assertEquals(
            AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))),
            OnboardingRules.cleanWhatsapp("6 90", tenant),
        )
        assertEquals(
            AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))),
            OnboardingRules.cleanWhatsapp("abc", tenant),
        )
    }

    @Test
    fun `AC2 - invalid WhatsApp refusal names the tenant national example`() {
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant)),
        )
        assertEquals(
            AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))),
            OnboardingRules.cleanWhatsapp("6 90", tenant),
        )
        assertEquals(
            AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))),
            OnboardingRules.cleanWhatsapp("abc", tenant),
        )
        assertEquals(
            AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))),
            OnboardingRules.cleanWhatsapp("06 90 00 00 42", tenant),
        )

        val senegal = tenant.copy(countryCode = "SN")
        val expected = OnboardingCopy.whatsappInvalidMessage(TenantFormatter(senegal))
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 7\u20600 1\u20602\u20603 4\u20605 6\u20607",
            expected,
        )
        assertFalse(expected.contains("+237"))
        assertEquals(AnswerResult.Invalid(expected), OnboardingRules.cleanWhatsapp("abc", senegal))
        assertEquals(AnswerResult.Invalid(expected), OnboardingRules.cleanWhatsapp("6 90", senegal))

        val noExample = tenant.copy(countryCode = "")
        assertEquals(
            AnswerResult.Invalid("Ce numéro n'est pas un numéro mobile valide."),
            OnboardingRules.cleanWhatsapp("abc", noExample),
        )
    }

    @Test
    fun `AC3 - a national number is prefixed with the tenant country code, stored E164 and accepted with unicode spaces`() {
        assertEquals(AnswerResult.Valid("+237690000042"), OnboardingRules.cleanWhatsapp("6 90 00 00 42", tenant))
        assertEquals(AnswerResult.Valid("+237690000042"), OnboardingRules.cleanWhatsapp("690000042", tenant))
        assertEquals(
            AnswerResult.Valid("+237690000042"),
            OnboardingRules.cleanWhatsapp("6\u00A090\u00A000\u00A000\u00A042", tenant),
        )
        assertEquals(
            AnswerResult.Valid("+237690000042"),
            OnboardingRules.cleanWhatsapp("6\u202F90\u202F00\u202F00\u202F42", tenant),
        )
        assertEquals(
            AnswerResult.Valid("+237690000042"),
            OnboardingRules.cleanWhatsapp("6\u206090\u206000\u206000\u206042", tenant),
        )
        assertEquals(
            AnswerResult.Valid("+237671234567"),
            OnboardingRules.cleanWhatsapp("6 7\u20601 2\u20603 4\u20605 6\u20607", tenant),
        )
        assertEquals(
            AnswerResult.Invalid("Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire."),
            OnboardingRules.cleanWhatsapp("   ", tenant),
        )
        assertEquals(
            AnswerResult.Invalid("Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire."),
            OnboardingRules.cleanWhatsapp(null, tenant),
        )
        assertEquals(
            AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))),
            OnboardingRules.cleanWhatsapp("2 22 00 00 00", tenant),
        )

        val senegal = tenant.copy(countryCode = "SN")
        assertEquals(AnswerResult.Valid("+221701234567"), OnboardingRules.cleanWhatsapp("70 123 45 67", senegal))
        assertEquals(
            AnswerResult.Valid("+221701234567"),
            OnboardingRules.cleanWhatsapp("70\u202F123\u202F45\u202F67", senegal),
        )
        assertEquals(
            AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(senegal))),
            OnboardingRules.cleanWhatsapp("6 90", senegal),
        )
    }

    @Test
    fun `AC4 - a plus-prefixed number is accepted as given and stored E164`() {
        assertEquals(AnswerResult.Valid("+237690000042"), OnboardingRules.cleanWhatsapp("+237 6 90 00 00 42", tenant))
        assertEquals(
            AnswerResult.Valid("+237690000042"),
            OnboardingRules.cleanWhatsapp("+237 6 90 00 00 42", tenant.copy(countryCode = "SN")),
        )
        assertEquals(AnswerResult.Valid("+221701234567"), OnboardingRules.cleanWhatsapp("+221 70 123 45 67", tenant))
        assertEquals(
            AnswerResult.Invalid(OnboardingCopy.whatsappInvalidMessage(TenantFormatter(tenant))),
            OnboardingRules.cleanWhatsapp("+237 6 90", tenant),
        )
    }

    @Test
    fun `AC3 - deposits, advances and lease terms accept only whole months in range`() {
        assertEquals(0, OnboardingRules.parseMonths("0"))
        assertEquals(2, OnboardingRules.parseMonths("2"))
        assertEquals(2, OnboardingRules.parseMonths(" 2 mois "))
        assertEquals(12, OnboardingRules.parseMonths("12"))
        assertEquals(24, OnboardingRules.parseMonths("24"))
        assertNull(OnboardingRules.parseMonths("-1"))
        assertNull(OnboardingRules.parseMonths("2,5"))
        assertNull(OnboardingRules.parseMonths("2.5"))
        assertNull(OnboardingRules.parseMonths("deux"))
        assertNull(OnboardingRules.parseMonths(""))
        assertNull(OnboardingRules.parseMonths(null))
        assertNull(OnboardingRules.parseMonths("999999999999"))

        assertEquals("Indiquez un nombre de mois entre 0 et 24.", OnboardingCopy.MONTHS_INVALID)
        assertEquals("Indiquez une durée du bail entre 1 et 12 mois.", OnboardingCopy.LEASE_TERM_INVALID)
    }

    @Test
    fun `AC3 - the sale floor is 1M FCFA`() {
        assertEquals(1_000_000L, OnboardingRules.MIN_SALE_PRICE)
    }

    @Test
    fun `AC2 - the photo cap is 20 and the size copy follows the upload limit`() {
        assertEquals(20, OnboardingRules.MAX_PHOTOS)
        assertEquals((DirectUploadService.MAX_BYTES / (1024 * 1024)).toInt(), OnboardingRules.MAX_PHOTO_MB)
        assertEquals(5, OnboardingRules.MAX_PHOTO_MB)
        assertTrue(OnboardingCopy.PHOTOS_PROMPT.contains("${OnboardingRules.MAX_PHOTO_MB} Mo"))
        assertTrue(OnboardingCopy.PHOTOS_PROMPT.contains("${OnboardingRules.MAX_PHOTOS} photos"))
        assertTrue(OnboardingCopy.PHOTOS_INVALID.contains("${OnboardingRules.MAX_PHOTO_MB} Mo"))
        assertTrue(OnboardingCopy.PHOTOS_LIMIT.contains("${OnboardingRules.MAX_PHOTOS} photos"))
    }

    @Test
    fun `AC1 - transaction labels are Location and Vente`() {
        assertEquals("Location", OnboardingCopy.transactionLabel(ListingType.RENTAL))
        assertEquals("Vente", OnboardingCopy.transactionLabel(ListingType.SALE))
    }

    @Test
    fun `AC1 - asks furniture for residential types but land`() {
        for (listingType in listOf(ListingType.RENTAL, ListingType.SALE)) {
            for (category in listOf(PropertyCategory.RESIDENTIAL, PropertyCategory.COMMERCIAL)) {
                for (type in OnboardingRules.propertyTypes(category, listingType)) {
                    val expected = category == PropertyCategory.RESIDENTIAL &&
                        type != PropertyType.LAND &&
                        type != PropertyType.BUILDING
                    assertEquals(
                        expected,
                        OnboardingRules.asksFurniture(category, type),
                        "asksFurniture($category, $type) for $listingType",
                    )
                }
            }
        }
        assertFalse(OnboardingRules.asksFurniture(null, PropertyType.APARTMENT))
        assertFalse(OnboardingRules.asksFurniture(PropertyCategory.RESIDENTIAL, null))

        assertEquals(
            listOf(FurnitureType.FULLY_FURNISHED, FurnitureType.UNFURNISHED),
            OnboardingRules.FURNITURE_CHOICES,
        )
        assertEquals("Meublé", OnboardingRules.furnitureLabel(FurnitureType.FULLY_FURNISHED))
        assertEquals("Non meublé", OnboardingRules.furnitureLabel(FurnitureType.UNFURNISHED))
    }

    @Test
    fun `AC5 - asks amenities for every type but a building sale`() {
        for (listingType in listOf(ListingType.RENTAL, ListingType.SALE)) {
            for (category in listOf(PropertyCategory.RESIDENTIAL, PropertyCategory.COMMERCIAL)) {
                for (type in OnboardingRules.propertyTypes(category, listingType)) {
                    val expected = !(listingType == ListingType.SALE && type == PropertyType.BUILDING)
                    assertEquals(
                        expected,
                        OnboardingRules.asksAmenities(listingType, type),
                        "asksAmenities($listingType, $type) for $category",
                    )
                }
            }
        }
        assertTrue(OnboardingRules.asksAmenities(ListingType.SALE, PropertyType.LAND))
        assertTrue(OnboardingRules.asksAmenities(ListingType.RENTAL, PropertyType.BUILDING))
        assertFalse(OnboardingRules.asksAmenities(ListingType.SALE, PropertyType.BUILDING))
        assertTrue(OnboardingRules.asksAmenities(null, PropertyType.BUILDING))
        assertTrue(OnboardingRules.asksAmenities(ListingType.SALE, null))
    }
}
