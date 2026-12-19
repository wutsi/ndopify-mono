package com.wutsi.ndopify.onboarding.server.conversation

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.server.service.RentalTerms
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import kotlin.test.Test
import kotlin.test.assertEquals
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
    fun `AC2 - the approved type lists and categories are stable`() {
        assertEquals(
            listOf(PropertyType.APARTMENT, PropertyType.HOUSE, PropertyType.VILLA, PropertyType.STUDIO, PropertyType.LAND),
            OnboardingRules.MAIN_TYPES,
        )
        assertEquals(
            listOf(
                PropertyType.ROOM,
                PropertyType.DUPLEX,
                PropertyType.BUILDING,
                PropertyType.RETAIL,
                PropertyType.OFFICE,
                PropertyType.INDUSTRIAL,
            ),
            OnboardingRules.MORE_TYPES,
        )
        assertEquals(
            listOf("Appartement", "Maison", "Villa", "Studio", "Terrain"),
            OnboardingRules.MAIN_TYPES.map { OnboardingRules.typeLabel(it) },
        )
        assertEquals(
            listOf("Chambre", "Duplex", "Immeuble", "Local commercial", "Bureau", "Entrepôt"),
            OnboardingRules.MORE_TYPES.map { OnboardingRules.typeLabel(it) },
        )
        listOf(
            PropertyType.APARTMENT,
            PropertyType.HOUSE,
            PropertyType.VILLA,
            PropertyType.STUDIO,
            PropertyType.LAND,
            PropertyType.ROOM,
            PropertyType.DUPLEX,
            PropertyType.BUILDING,
        ).forEach { assertEquals(PropertyCategory.RESIDENTIAL, OnboardingRules.category(it), "category of $it") }
        listOf(PropertyType.RETAIL, PropertyType.OFFICE, PropertyType.INDUSTRIAL).forEach {
            assertEquals(PropertyCategory.COMMERCIAL, OnboardingRules.category(it), "category of $it")
        }
        assertEquals(PropertyCategory.UNKNOWN, OnboardingRules.category(PropertyType.UNKNOWN))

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
            AnswerResult.Invalid("Ce numéro n'est pas un numéro mobile valide. Exemple : +237 6 90 00 00 42"),
            OnboardingRules.cleanWhatsapp("6 90", tenant),
        )
        assertEquals(
            AnswerResult.Invalid("Ce numéro n'est pas un numéro mobile valide. Exemple : +237 6 90 00 00 42"),
            OnboardingRules.cleanWhatsapp("abc", tenant),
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
}
