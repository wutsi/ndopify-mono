package com.wutsi.ndopify.onboarding.server.endpoint

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.onboarding.server.telegram.TelegramOnboardingMapping
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingFlowEndpoint.sql"])
class TelegramOnboardingConversationEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    private val roomsPromptText = "Étape 4 sur 8 · Informations clés (optionnel)\nCombien de pièces ?"
    private val bathroomsPromptText = "Étape 4 sur 8 · Informations clés (optionnel)\nCombien de salles de bain ?"
    private val areaPromptText = "Étape 4 sur 8 · Informations clés (optionnel)\nQuelle est la surface ? (en m²)"
    private val furniturePromptText = "Étape 4 sur 8 · Informations clés (optionnel)\nMeublé\u00A0?"
    private val waterPromptText =
        "Étape 4 sur 8 · Équipements (optionnel)\nQuel accès à l'eau\u00A0? (plusieurs choix possibles)"
    private val electricityPromptText =
        "Étape 4 sur 8 · Équipements (optionnel)\nQuel accès à l'électricité\u00A0? (plusieurs choix possibles)"
    private val accessPromptText = "Étape 4 sur 8 · Équipements (optionnel)\nComment accède-t-on au bien\u00A0?"
    private val roomsButtons = listOf(
        TelegramButton("1", callbackData = "onb:rooms:1"),
        TelegramButton("2", callbackData = "onb:rooms:2"),
        TelegramButton("3", callbackData = "onb:rooms:3"),
        TelegramButton("4", callbackData = "onb:rooms:4"),
        TelegramButton("5 et +", callbackData = "onb:rooms:5+"),
        TelegramButton("Passer", callbackData = "onb:skip"),
    )
    private val bathroomsButtons = listOf(
        TelegramButton("1", callbackData = "onb:bathrooms:1"),
        TelegramButton("2", callbackData = "onb:bathrooms:2"),
        TelegramButton("3", callbackData = "onb:bathrooms:3"),
        TelegramButton("4", callbackData = "onb:bathrooms:4"),
        TelegramButton("Passer", callbackData = "onb:skip"),
    )
    private val areaButtons = listOf(TelegramButton("Passer", callbackData = "onb:skip"))
    private val rentPromptText = "Étape 5 sur 8 · Loyer\nQuel est le loyer mensuel ? Ex. : 150K FCFA"
    private val depositPromptText = "Étape 5 sur 8 · Dépôt de garantie\nCombien de mois ? (0 pour aucun)"
    private val advancePromptText = "Étape 5 sur 8 · Avance\nCombien de mois ? (0 pour aucune)"
    private val leasePromptText = "Étape 5 sur 8 · Durée du bail\nCombien de mois ? Ex. : 12 mois"
    private val availabilityPromptText = "Étape 5 sur 8 · Disponible à partir du\nQuand le bien est-il disponible ?"
    private val photoPromptText = "Étape 7 sur 8 · Photos (optionnel)\n" +
        "Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20 photos au plus."
    private val confirmationText = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"
    private val confirmationButtons = listOf(
        TelegramButton("Confirmer", callbackData = "onb:confirm"),
        TelegramButton("Modifier", callbackData = "onb:modify"),
        TelegramButton("Annuler", callbackData = "onb:cancel"),
    )

    @Test
    fun `AC1 and AC2 - transaction then category then type, filtered lists, type-back and invalid answers`() {
        val entry = sendText(CHAT_ID, "/ajouter")
        assertEquals(2, entry.size)
        assertEquals("Étape 1 sur 8 · Transaction\nLocation ou vente ?", entry[1].text)
        val atTransaction = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.TRANSACTION, atTransaction.step)

        val categoryPrompt = tap(CHAT_ID, "onb:transaction:RENTAL")
        assertEquals(1, categoryPrompt.size)
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            categoryPrompt.single().text,
        )
        assertEquals(listOf("Résidentiel", "Commercial"), categoryPrompt.single().buttons.map { it.text })
        assertEquals(
            listOf("onb:category:RESIDENTIAL", "onb:category:COMMERCIAL"),
            categoryPrompt.single().buttons.map { it.callbackData },
        )
        val atCategory = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, atCategory.step)
        assertEquals(ListingType.RENTAL, atCategory.listingType)
        assertNull(atCategory.propertyCategory)
        assertNull(atCategory.propertyType)

        val invalidCategory = sendText(CHAT_ID, "Résidentiel")
        assertEquals(2, invalidCategory.size)
        assertEquals("Choisissez la catégorie du bien.", invalidCategory[0].text)
        assertTrue(invalidCategory[0].buttons.isEmpty())
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            invalidCategory[1].text,
        )
        var stored = assertNotNull(draft(20L))
        assertSameDraft(atCategory, stored)
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, stored.step)
        assertNull(stored.propertyCategory)

        val residential = tap(CHAT_ID, "onb:category:RESIDENTIAL")
        assertEquals(1, residential.size)
        assertEquals("Étape 2 sur 8 · Type de bien\nQuel type de bien ?", residential.single().text)
        assertEquals(
            listOf("Appartement", "Villa, maison", "Chambre", "Studio", "Duplex", "Retour"),
            residential.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:type:APARTMENT",
                "onb:type:HOUSE",
                "onb:type:ROOM",
                "onb:type:STUDIO",
                "onb:type:DUPLEX",
                "onb:type-back",
            ),
            residential.single().buttons.map { it.callbackData },
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PROPERTY_TYPE, stored.step)
        assertEquals(PropertyCategory.RESIDENTIAL, stored.propertyCategory)
        assertNull(stored.propertyType)

        val invalidType = sendText(CHAT_ID, "Appartement")
        assertEquals(2, invalidType.size)
        assertEquals("Choisissez le type de bien dans la liste.", invalidType[0].text)
        assertEquals("Étape 2 sur 8 · Type de bien\nQuel type de bien ?", invalidType[1].text)
        assertSameDraft(stored, draft(20L))

        val staleMore = tap(CHAT_ID, "onb:type-more")
        assertEquals(residential.single().text, staleMore.single().text)
        assertSameDraft(stored, draft(20L))

        val crossCategory = tap(CHAT_ID, "onb:type:OFFICE")
        assertEquals(residential.single().text, crossCategory.single().text)
        assertSameDraft(stored, draft(20L))

        val back = tap(CHAT_ID, "onb:type-back")
        assertEquals(1, back.size)
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            back.single().text,
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, stored.step)
        assertNull(stored.propertyCategory)
        assertNull(stored.propertyType)

        val commercial = tap(CHAT_ID, "onb:category:COMMERCIAL")
        assertEquals(
            listOf("Bureau", "Boutique, local commercial", "Entrepôt, local industriel", "Retour"),
            commercial.single().buttons.map { it.text },
        )
        assertEquals(
            listOf("onb:type:OFFICE", "onb:type:RETAIL", "onb:type:INDUSTRIAL", "onb:type-back"),
            commercial.single().buttons.map { it.callbackData },
        )
        val office = tap(CHAT_ID, "onb:type:OFFICE")
        assertEquals(
            "Étape 3 sur 8 · Ville\nVotre ville enregistrée est Yaoundé. On continue à Yaoundé ?",
            office.single().text,
        )
        stored = assertNotNull(draft(20L))
        assertEquals(PropertyCategory.COMMERCIAL, stored.propertyCategory)
        assertEquals(PropertyType.OFFICE, stored.propertyType)
        assertEquals(OnboardingStep.CITY, stored.step)

        tap(CHAT_ID, "onb:restart")
        tap(CHAT_ID, "onb:transaction:RENTAL")
        tap(CHAT_ID, "onb:category:RESIDENTIAL")
        val apartment = tap(CHAT_ID, "onb:type:APARTMENT")
        assertEquals(
            "Étape 3 sur 8 · Ville\nVotre ville enregistrée est Yaoundé. On continue à Yaoundé ?",
            apartment.single().text,
        )
        stored = assertNotNull(draft(20L))
        assertEquals(PropertyCategory.RESIDENTIAL, stored.propertyCategory)
        assertEquals(PropertyType.APARTMENT, stored.propertyType)
        assertEquals(OnboardingStep.CITY, stored.step)
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - Modifier then Type de bien restarts at the category question and returns the updated recap`() {
        toRecap()
        assertNoConversationCreation()

        tap(CHAT_ID, "onb:modify")
        val category = tap(CHAT_ID, "onb:edit:type")
        assertEquals(1, category.size)
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            category.single().text,
        )
        var stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, stored.step)
        assertTrue(stored.editing)
        assertNull(stored.propertyCategory)
        assertNull(stored.propertyType)

        val commercial = tap(CHAT_ID, "onb:category:COMMERCIAL")
        assertEquals(
            listOf("Bureau", "Boutique, local commercial", "Entrepôt, local industriel", "Retour"),
            commercial.single().buttons.map { it.text },
        )
        val updated = tap(CHAT_ID, "onb:type:OFFICE")
        assertEquals(3, updated.size)
        assertEquals("Réponse mise à jour.", updated[0].text)
        assertTrue(updated[1].text.contains("Type de bien : Bureau"))
        assertEquals(confirmationText, updated[2].text)
        assertEquals(confirmationButtons, updated[2].buttons)
        stored = assertNotNull(draft(20L))
        assertEquals(PropertyCategory.COMMERCIAL, stored.propertyCategory)
        assertEquals(PropertyType.OFFICE, stored.propertyType)
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertFalse(stored.editing)
        assertNoConversationCreation()
    }

    @Test
    fun `AC2 - registered city, other city list, typed city match and no-match`() {
        toCity()

        val yaounde = tap(CHAT_ID, "onb:city:2370101")
        assertEquals("Étape 3 sur 8 · Quartier\nVotre secteur à Yaoundé :", yaounde.single().text)
        assertEquals(
            listOf("Bastos", "Biyem-Assi", "Nlongkak", "Autre quartier"),
            yaounde.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:neighbourhood:237010101",
                "onb:neighbourhood:237010102",
                "onb:neighbourhood:237010103",
                "onb:neighbourhood-other",
            ),
            yaounde.single().buttons.map { it.callbackData },
        )
        var stored = assertNotNull(draft(20L))
        assertEquals(2370101L, stored.cityId)
        assertNull(stored.neighborhoodId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_SECTOR, stored.step)
        assertEquals(FIXED_DATE, stored.modifiedAt)

        toCity()
        val other = tap(CHAT_ID, "onb:city-other")
        assertEquals(
            "Étape 3 sur 8 · Ville\nChoisissez la ville. Écrivez son nom ou choisissez dans la liste :",
            other.single().text,
        )
        assertEquals(
            listOf("Bafoussam", "Bamenda", "Douala", "Kribi", "Yaoundé"),
            other.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:city:2370302",
                "onb:city:2370301",
                "onb:city:2370201",
                "onb:city:2370303",
                "onb:city:2370101",
            ),
            other.single().buttons.map { it.callbackData },
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.CITY_LIST, stored.step)
        assertNull(stored.cityId)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        val beforeNoMatch = stored

        val noMatch = sendText(CHAT_ID, "Garoua")
        assertEquals(1, noMatch.size)
        assertEquals("Aucune ville ne correspond. Essayez un autre nom.", noMatch.single().text)
        assertTrue(noMatch.single().buttons.isEmpty())
        assertSameDraft(beforeNoMatch, draft(20L))

        val foreign = tap(CHAT_ID, "onb:city:151401")
        assertEquals(
            "Étape 3 sur 8 · Ville\nChoisissez la ville. Écrivez son nom ou choisissez dans la liste :",
            foreign.single().text,
        )
        assertSameDraft(beforeNoMatch, draft(20L))

        val douala = sendText(CHAT_ID, " douala ")
        assertEquals(
            "Étape 3 sur 8 · Quartier\nChoisissez le quartier à Douala (5 quartiers). " +
                "Écrivez son nom ou choisissez dans la liste :",
            douala.single().text,
        )
        assertEquals(
            listOf("Akwa", "Bonamoussadi", "Bonanjo", "Bonapriso", "Deïdo"),
            douala.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:neighbourhood:237020101",
                "onb:neighbourhood:237020104",
                "onb:neighbourhood:237020102",
                "onb:neighbourhood:237020103",
                "onb:neighbourhood:237020105",
            ),
            douala.single().buttons.map { it.callbackData },
        )
        stored = assertNotNull(draft(20L))
        assertEquals(2370201L, stored.cityId)
        assertNull(stored.neighborhoodId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, stored.step)

        toCity()
        tap(CHAT_ID, "onb:city-other")
        val typedYaounde = sendText(CHAT_ID, "Yaoundé")
        assertEquals("Étape 3 sur 8 · Quartier\nVotre secteur à Yaoundé :", typedYaounde.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(2370101L, stored.cityId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_SECTOR, stored.step)
        assertNoConversationCreation()
    }

    @Test
    fun `AC2 - covered neighbourhood, invalid, Autre quartier list and typed search`() {
        toSector()

        val invalid = sendText(CHAT_ID, "Akwa")
        assertEquals(1, invalid.size)
        assertEquals(
            "Choisissez un quartier dans la liste, ou Autre quartier pour tous les quartiers de Yaoundé.",
            invalid.single().text,
        )
        assertEquals(
            listOf("Bastos", "Biyem-Assi", "Nlongkak", "Autre quartier"),
            invalid.single().buttons.map { it.text },
        )
        var stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.NEIGHBOURHOOD_SECTOR, stored.step)
        assertEquals(2370101L, stored.cityId)
        assertNull(stored.neighborhoodId)
        val atSector = stored

        val uncoveredAction = tap(CHAT_ID, "onb:neighbourhood:237010104")
        assertEquals("Étape 3 sur 8 · Quartier\nVotre secteur à Yaoundé :", uncoveredAction.single().text)
        assertSameDraft(atSector, draft(20L))

        val other = tap(CHAT_ID, "onb:neighbourhood-other")
        assertEquals(
            "Étape 3 sur 8 · Quartier\nTous les quartiers de Yaoundé (9). " +
                "Écrivez le nom du quartier pour le rechercher, ou choisissez dans la liste :",
            other.single().text,
        )
        assertEquals(
            listOf(
                "Anguissa",
                "Bastos",
                "Biyem-Assi",
                "Ekié",
                "Ekoudou",
                "Ekoumdoum",
                "Ekounou",
                "Mvog-Mbi",
                "Nlongkak",
            ),
            other.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:neighbourhood:237010104",
                "onb:neighbourhood:237010101",
                "onb:neighbourhood:237010102",
                "onb:neighbourhood:237010105",
                "onb:neighbourhood:237010106",
                "onb:neighbourhood:237010108",
                "onb:neighbourhood:237010107",
                "onb:neighbourhood:237010109",
                "onb:neighbourhood:237010103",
            ),
            other.single().buttons.map { it.callbackData },
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, stored.step)
        assertEquals(2370101L, stored.cityId)
        assertNull(stored.neighborhoodId)
        val atList = stored

        val search = sendText(CHAT_ID, "ek")
        assertEquals("Étape 3 sur 8 · Quartier\nQuartiers de Yaoundé pour « ek » :", search.single().text)
        assertEquals(
            listOf("Ekié", "Ekoudou", "Ekoumdoum", "Ekounou"),
            search.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:neighbourhood:237010105",
                "onb:neighbourhood:237010106",
                "onb:neighbourhood:237010108",
                "onb:neighbourhood:237010107",
            ),
            search.single().buttons.map { it.callbackData },
        )
        assertSameDraft(atList, draft(20L))

        val noMatch = sendText(CHAT_ID, "Bonapriso")
        assertEquals("Aucun quartier ne correspond. Essayez un autre nom.", noMatch.single().text)
        assertSameDraft(atList, draft(20L))

        val wrongCity = tap(CHAT_ID, "onb:neighbourhood:237020103")
        assertEquals(
            "Étape 3 sur 8 · Quartier\nTous les quartiers de Yaoundé (9). " +
                "Écrivez le nom du quartier pour le rechercher, ou choisissez dans la liste :",
            wrongCity.single().text,
        )
        assertSameDraft(atList, draft(20L))

        val selected = tap(CHAT_ID, "onb:neighbourhood:237010106")
        assertEquals(roomsPromptText, selected.single().text)
        assertEquals(roomsButtons, selected.single().buttons)
        stored = assertNotNull(draft(20L))
        assertEquals(237010106L, stored.neighborhoodId)
        assertEquals(OnboardingStep.FACTS, stored.step)
        assertEquals(FIXED_DATE, stored.modifiedAt)

        toSector()
        val bastos = tap(CHAT_ID, "onb:neighbourhood:237010101")
        assertEquals(roomsPromptText, bastos.single().text)
        assertEquals(roomsButtons, bastos.single().buttons)
        stored = assertNotNull(draft(20L))
        assertEquals(237010101L, stored.neighborhoodId)
        assertEquals(OnboardingStep.FACTS, stored.step)
        assertNoConversationCreation()
    }

    @Test
    fun `AC2 - other city neighbourhood list, typed search and pick`() {
        toCity()
        tap(CHAT_ID, "onb:city-other")
        tap(CHAT_ID, "onb:city:2370201")
        val stored = assertNotNull(draft(20L))
        assertEquals(2370201L, stored.cityId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, stored.step)

        val search = sendText(CHAT_ID, "bo")
        assertEquals("Étape 3 sur 8 · Quartier\nQuartiers de Douala pour « bo » :", search.single().text)
        assertEquals(
            listOf("Bonamoussadi", "Bonanjo", "Bonapriso"),
            search.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:neighbourhood:237020104",
                "onb:neighbourhood:237020102",
                "onb:neighbourhood:237020103",
            ),
            search.single().buttons.map { it.callbackData },
        )
        assertSameDraft(stored, draft(20L))

        val picked = tap(CHAT_ID, "onb:neighbourhood:237020103")
        assertEquals(roomsPromptText, picked.single().text)
        assertEquals(roomsButtons, picked.single().buttons)
        val finalDraft = assertNotNull(draft(20L))
        assertEquals(237020103L, finalDraft.neighborhoodId)
        assertEquals(OnboardingStep.FACTS, finalDraft.step)
        assertNoConversationCreation()
    }

    @Test
    fun `AC1 - rooms buttons store 1-4 or 5+ and typed replies re-ask`() {
        toFacts()
        val atRooms = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.FACTS, atRooms.step)

        val typed = sendText(CHAT_ID, "trois")
        assertEquals(roomsPromptText, typed.single().text)
        assertEquals(roomsButtons, typed.single().buttons)
        assertSameDraft(atRooms, draft(20L))

        val bathrooms = tap(CHAT_ID, "onb:rooms:3")
        assertEquals(bathroomsPromptText, bathrooms.single().text)
        assertEquals(bathroomsButtons, bathrooms.single().buttons)
        var stored = assertNotNull(draft(20L))
        assertEquals("3", stored.rooms)
        assertEquals(OnboardingStep.FACTS_BATHROOMS, stored.step)
        assertEquals(FIXED_DATE, stored.modifiedAt)

        toFacts()
        val fivePlus = tap(CHAT_ID, "onb:rooms:5+")
        assertEquals(bathroomsPromptText, fivePlus.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals("5+", stored.rooms)
        assertEquals(OnboardingStep.FACTS_BATHROOMS, stored.step)
        assertNull(stored.bathrooms)
        assertNull(stored.area)
        assertNoConversationCreation()
    }

    @Test
    fun `AC2 - bathrooms buttons store the count and typed replies re-ask`() {
        toBathrooms()
        val atBathrooms = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.FACTS_BATHROOMS, atBathrooms.step)

        val typed = sendText(CHAT_ID, "deux")
        assertEquals(bathroomsPromptText, typed.single().text)
        assertEquals(bathroomsButtons, typed.single().buttons)
        assertSameDraft(atBathrooms, draft(20L))

        val area = tap(CHAT_ID, "onb:bathrooms:2")
        assertEquals(areaPromptText, area.single().text)
        assertEquals(areaButtons, area.single().buttons)
        val stored = assertNotNull(draft(20L))
        assertEquals("3", stored.rooms)
        assertEquals(2, stored.bathrooms)
        assertEquals(OnboardingStep.FACTS_AREA, stored.step)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - area accepts value alone and refuses invalid answers with the French message`() {
        toArea()
        val atArea = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.FACTS_AREA, atArea.step)

        val invalid = sendText(CHAT_ID, "100 mètres")
        assertEquals("Indiquez une surface en m², par exemple 120.", invalid.single().text)
        assertTrue(invalid.single().buttons.isEmpty())
        assertSameDraft(atArea, draft(20L))

        val valid = sendText(CHAT_ID, "1 200 m²")
        assertEquals(furniturePromptText, valid.single().text)
        var stored = assertNotNull(draft(20L))
        assertEquals(1200, stored.area)
        assertEquals(OnboardingStep.FURNITURE, stored.step)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        val water = tap(CHAT_ID, "onb:skip")
        assertEquals(waterPromptText, water.single().text)
        val electricity = tap(CHAT_ID, "onb:skip")
        assertEquals(electricityPromptText, electricity.single().text)
        val access = tap(CHAT_ID, "onb:skip")
        assertEquals(accessPromptText, access.single().text)
        val rent = tap(CHAT_ID, "onb:skip")
        assertEquals(rentPromptText, rent.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RENT, stored.step)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        assertNoConversationCreation()
    }

    @Test
    fun `AC4 - Passer walks the three optional questions to rent without storing facts`() {
        toFacts()
        val atRooms = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.FACTS, atRooms.step)

        val bathrooms = tap(CHAT_ID, "onb:skip")
        assertEquals(bathroomsPromptText, bathrooms.single().text)
        assertEquals(bathroomsButtons, bathrooms.single().buttons)
        var stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.FACTS_BATHROOMS, stored.step)
        assertNull(stored.rooms)

        val area = tap(CHAT_ID, "onb:skip")
        assertEquals(areaPromptText, area.single().text)
        assertEquals(areaButtons, area.single().buttons)
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.FACTS_AREA, stored.step)
        assertNull(stored.rooms)
        assertNull(stored.bathrooms)

        val furniture = tap(CHAT_ID, "onb:skip")
        assertEquals(furniturePromptText, furniture.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.FURNITURE, stored.step)
        assertEquals(FIXED_DATE, stored.modifiedAt)

        val water = tap(CHAT_ID, "onb:skip")
        assertEquals(waterPromptText, water.single().text)
        val electricity = tap(CHAT_ID, "onb:skip")
        assertEquals(electricityPromptText, electricity.single().text)
        val access = tap(CHAT_ID, "onb:skip")
        assertEquals(accessPromptText, access.single().text)
        val rent = tap(CHAT_ID, "onb:skip")
        assertEquals(rentPromptText, rent.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RENT, stored.step)
        assertNull(stored.rooms)
        assertNull(stored.bathrooms)
        assertNull(stored.area)
        assertNull(stored.furnitureType)
        assertFalse(stored.waterMeter)
        assertFalse(stored.electricityMeter)
        assertFalse(stored.roadPaved)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        assertNoConversationCreation()
    }

    @Test
    fun `AC5 - Modifier edits key facts and returns the updated recap without creating`() {
        toRecap()
        tap(CHAT_ID, "onb:modify")
        val rooms = tap(CHAT_ID, "onb:edit:facts")
        assertEquals(roomsPromptText, rooms.single().text)
        assertEquals(roomsButtons, rooms.single().buttons)

        val bathrooms = tap(CHAT_ID, "onb:skip")
        assertEquals(bathroomsPromptText, bathrooms.single().text)
        val area = tap(CHAT_ID, "onb:bathrooms:4")
        assertEquals(areaPromptText, area.single().text)

        val furniture = sendText(CHAT_ID, "130")
        assertEquals(furniturePromptText, furniture.single().text)
        assertEquals(OnboardingStep.FURNITURE, assertNotNull(draft(20L)).step)
        val updated = tap(CHAT_ID, "onb:skip")
        assertEquals(3, updated.size)
        assertEquals("Informations clés mises à jour.", updated[0].text)
        assertTrue(updated[0].buttons.isEmpty())
        assertTrue(updated[1].text.contains("Pièces : 3"))
        assertTrue(updated[1].text.contains("Salles de bain : 4"))
        assertTrue(updated[1].text.contains("Surface : 130 m²"))
        assertEquals(confirmationText, updated[2].text)
        assertEquals(confirmationButtons, updated[2].buttons)
        val stored = assertNotNull(draft(20L))
        assertEquals("3", stored.rooms)
        assertEquals(4, stored.bathrooms)
        assertEquals(130, stored.area)
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertFalse(stored.editing)
        assertNoConversationCreation()
    }

    @Test
    fun `AC6 - a draft stored at FACTS resumes at the rooms question`() {
        inTenant(TENANT_ID) {
            draftDao.save(
                OnboardingDraftEntity(
                    agentId = 20,
                    step = OnboardingStep.FACTS,
                    propertyCategory = PropertyCategory.RESIDENTIAL,
                    propertyType = PropertyType.APARTMENT,
                    cityId = 2370101,
                    neighborhoodId = 237010101,
                ),
            )
        }

        val rooms = sendText(CHAT_ID, "trois")
        assertEquals(roomsPromptText, rooms.single().text)
        assertEquals(roomsButtons, rooms.single().buttons)
        val bathrooms = tap(CHAT_ID, "onb:rooms:5+")
        assertEquals(bathroomsPromptText, bathrooms.single().text)
        val stored = assertNotNull(draft(20L))
        assertEquals("5+", stored.rooms)
        assertEquals(OnboardingStep.FACTS_BATHROOMS, stored.step)
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - rent accepts tenant currency forms and rejects invalid, foreign and below-floor amounts`() {
        toRent()
        val atRent = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RENT, atRent.step)

        val unreadable = sendText(CHAT_ID, "150 mille")
        assertEquals(1, unreadable.size)
        assertEquals("Indiquez un loyer en chiffres, par exemple 150K FCFA.", unreadable.single().text)
        assertSameDraft(atRent, draft(20L))

        val foreign = sendText(CHAT_ID, "150 000 EUR")
        assertEquals("Indiquez le montant en FCFA, ou sans devise.", foreign.single().text)
        assertSameDraft(atRent, draft(20L))

        val belowFloor = sendText(CHAT_ID, "4 999")
        assertEquals("Indiquez un loyer d'au moins 5K FCFA par mois.", belowFloor.single().text)
        assertSameDraft(atRent, draft(20L))

        val accepted = listOf(
            "150 000" to 150_000L,
            "150 000 FCFA" to 150_000L,
            "150K" to 150_000L,
            "150 000 XAF" to 150_000L,
            "152,5K" to 152_500L,
            "150 000 / mois" to 150_000L,
            "150K par mois" to 150_000L,
        )
        for ((input, expected) in accepted) {
            toRent()
            val reply = sendText(CHAT_ID, input)
            assertEquals(depositPromptText, reply.single().text, "rent input '$input'")
            val stored = assertNotNull(draft(20L))
            assertEquals(expected, stored.price, "rent input '$input'")
            assertEquals(OnboardingStep.DEPOSIT, stored.step)
            assertEquals(FIXED_DATE, stored.modifiedAt)
        }
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - deposit, advance and lease term bounds and zero values`() {
        toDeposit()
        var stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.DEPOSIT, stored.step)
        val atDeposit = stored

        for (input in listOf("25", "-1", "2,5")) {
            val reply = sendText(CHAT_ID, input)
            assertEquals("Indiquez un nombre de mois entre 0 et 24.", reply.single().text)
            assertSameDraft(atDeposit, draft(20L))
        }

        val deposit = sendText(CHAT_ID, "24")
        assertEquals(advancePromptText, deposit.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(24, stored.securityDeposit)
        assertEquals(OnboardingStep.ADVANCE, stored.step)
        val atAdvance = stored

        for (input in listOf("25", "-1", "2,5")) {
            val reply = sendText(CHAT_ID, input)
            assertEquals("Indiquez un nombre de mois entre 0 et 24.", reply.single().text)
            assertSameDraft(atAdvance, draft(20L))
        }

        val advance = sendText(CHAT_ID, "24")
        assertEquals(leasePromptText, advance.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(24, stored.advanceRent)
        assertEquals(OnboardingStep.LEASE_TERM, stored.step)

        val atLease = stored
        for (input in listOf("0", "13", "12,5")) {
            val reply = sendText(CHAT_ID, input)
            assertEquals("Indiquez une durée du bail entre 1 et 12 mois.", reply.single().text)
            assertSameDraft(atLease, draft(20L))
        }

        val lease = sendText(CHAT_ID, "12 mois")
        assertEquals(availabilityPromptText, lease.single().text)
        assertEquals(
            listOf("Maintenant", "1 mois", "3 mois", "Autre date"),
            lease.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:availability:now",
                "onb:availability:one_month",
                "onb:availability:three_months",
                "onb:availability:other",
            ),
            lease.single().buttons.map { it.callbackData },
        )
        stored = assertNotNull(draft(20L))
        assertEquals(12, stored.leaseTerm)
        assertEquals(OnboardingStep.AVAILABILITY, stored.step)

        toDeposit()
        val zeroDeposit = sendText(CHAT_ID, "0")
        assertEquals(advancePromptText, zeroDeposit.single().text)
        stored = assertNotNull(draft(20L))
        assertNull(stored.securityDeposit)
        assertEquals(OnboardingStep.ADVANCE, stored.step)
        val zeroAdvance = sendText(CHAT_ID, "0")
        assertEquals(leasePromptText, zeroAdvance.single().text)
        stored = assertNotNull(draft(20L))
        assertNull(stored.advanceRent)
        assertEquals(OnboardingStep.LEASE_TERM, stored.step)
        val minLease = sendText(CHAT_ID, "1")
        assertEquals(availabilityPromptText, minLease.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(1, stored.leaseTerm)
        assertEquals(OnboardingStep.AVAILABILITY, stored.step)
        assertNoConversationCreation()
    }

    @Test
    fun `AC4 - availability choices resolve dates and typed dates validate`() {
        toAvailability()
        val nowReply = tap(CHAT_ID, "onb:availability:now")
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\n" +
                "Disponible à partir du 18 déc. 2026.\n" +
                "Prénom du propriétaire :",
            nowReply.single().text,
        )
        assertTrue(nowReply.single().buttons.isEmpty())
        var stored = assertNotNull(draft(20L))
        assertEquals(LocalDate.of(2026, 12, 18), stored.availableFrom)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, stored.step)
        assertEquals(FIXED_DATE, stored.modifiedAt)

        toAvailability()
        val oneMonth = tap(CHAT_ID, "onb:availability:one_month")
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\n" +
                "Disponible à partir du 18 janv. 2027.\n" +
                "Prénom du propriétaire :",
            oneMonth.single().text,
        )
        stored = assertNotNull(draft(20L))
        assertEquals(LocalDate.of(2027, 1, 18), stored.availableFrom)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, stored.step)

        toAvailability()
        val threeMonths = tap(CHAT_ID, "onb:availability:three_months")
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\n" +
                "Disponible à partir du 18 mars 2027.\n" +
                "Prénom du propriétaire :",
            threeMonths.single().text,
        )
        stored = assertNotNull(draft(20L))
        assertEquals(LocalDate.of(2027, 3, 18), stored.availableFrom)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, stored.step)

        toAvailability()
        val other = tap(CHAT_ID, "onb:availability:other")
        assertEquals(
            "Étape 5 sur 8 · Disponible à partir du\nQuelle date ? Ex. : 15/01/2027",
            other.single().text,
        )
        assertTrue(other.single().buttons.isEmpty())
        stored = assertNotNull(draft(20L))
        assertNull(stored.availableFrom)
        assertEquals(OnboardingStep.AVAILABILITY_DATE, stored.step)
        val atDate = stored

        val badFormat = sendText(CHAT_ID, "15 janvier")
        assertEquals("Indiquez une date au format JJ/MM/AAAA, par exemple 15/01/2027.", badFormat.single().text)
        assertSameDraft(atDate, draft(20L))

        val afterRange = sendText(CHAT_ID, "15/01/2028")
        assertEquals("Choisissez une date entre aujourd'hui et dans 12 mois.", afterRange.single().text)
        assertSameDraft(atDate, draft(20L))

        val yesterday = sendText(CHAT_ID, "17/12/2026")
        assertEquals("Choisissez une date entre aujourd'hui et dans 12 mois.", yesterday.single().text)
        assertSameDraft(atDate, draft(20L))

        val valid = sendText(CHAT_ID, "15/01/2027")
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\n" +
                "Disponible à partir du 15 janv. 2027.\n" +
                "Prénom du propriétaire :",
            valid.single().text,
        )
        stored = assertNotNull(draft(20L))
        assertEquals(LocalDate.of(2027, 1, 15), stored.availableFrom)
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, stored.step)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        assertNoConversationCreation()
    }

    @Test
    fun `AC5 and AC6 - owner fields validate and normalize, recap lists every answer with attestation`() {
        toOwnerFirstName()
        var stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.OWNER_FIRST_NAME, stored.step)
        assertEquals(LocalDate.of(2027, 1, 15), stored.availableFrom)

        val invalidFirstName = sendText(CHAT_ID, "Étienne2")
        assertEquals(
            "Utilisez uniquement des lettres, des espaces, des tirets ou des apostrophes.",
            invalidFirstName.single().text,
        )
        assertSameDraft(stored, draft(20L))

        val lastNamePrompt = sendText(CHAT_ID, "  Étienne  ")
        assertEquals("Étape 6 sur 8 · Propriétaire\nNom du propriétaire :", lastNamePrompt.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(OWNER_FIRST_NAME, stored.ownerFirstName)
        assertEquals(OnboardingStep.OWNER_LAST_NAME, stored.step)
        assertEquals(FIXED_DATE, stored.modifiedAt)

        val invalidLastName = sendText(CHAT_ID, "N@koulou")
        assertEquals(
            "Utilisez uniquement des lettres, des espaces, des tirets ou des apostrophes.",
            invalidLastName.single().text,
        )
        assertSameDraft(stored, draft(20L))

        val emailPrompt = sendText(CHAT_ID, " Nkoulou ")
        assertEquals("Étape 6 sur 8 · Propriétaire\nE-mail du propriétaire :", emailPrompt.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(OWNER_LAST_NAME, stored.ownerLastName)
        assertEquals(OnboardingStep.OWNER_EMAIL, stored.step)

        val invalidEmail = sendText(CHAT_ID, "etienne.nkoulou@exemple")
        assertEquals("Adresse e-mail invalide. Exemple : nom@exemple.test.", invalidEmail.single().text)
        assertSameDraft(stored, draft(20L))

        val whatsappPrompt = sendText(CHAT_ID, "  Etienne.Nkoulou@Exemple.TEST ")
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\n" +
                "Numéro WhatsApp du propriétaire : Ex. : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            whatsappPrompt.single().text,
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OWNER_EMAIL, stored.ownerEmail)
        assertEquals(OnboardingStep.OWNER_WHATSAPP, stored.step)

        val invalidWhatsapp = sendText(CHAT_ID, "abc")
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            invalidWhatsapp.single().text,
        )
        assertSameDraft(stored, draft(20L))

        val photoPrompt = sendText(CHAT_ID, "6 90 00 00 42")
        assertEquals(photoPromptText, photoPrompt.single().text)
        val skipped = tap(CHAT_ID, "onb:skip")
        assertEquals(3, skipped.size)
        val recap = skipped.drop(1)
        assertEquals(2, recap.size)
        assertEquals(
            listOf(
                "Récapitulatif",
                "Bien",
                "Transaction : Location",
                "Type de bien : Appartement",
                "Ville : Yaoundé",
                "Quartier : Bastos",
                "Pièces : 3",
                "Salles de bain : 2",
                "Surface : 120 m²",
                "Équipements : Non renseignés",
                "Loyer : 150K FCFA / mois",
                "Dépôt de garantie : 2 mois",
                "Avance : 1 mois",
                "Durée du bail : 12 mois",
                "Disponible à partir du : 15 janv. 2027",
                "Propriétaire",
                "Prénom : Étienne",
                "Nom : Nkoulou",
                "E-mail : etienne.nkoulou@exemple.test",
                "Numéro WhatsApp : +237 6 90 00 00 42",
                "Photos",
                "Photos : Aucune",
            ).joinToString("\n"),
            recap[0].text,
        )
        assertTrue(recap[0].buttons.isEmpty())
        assertEquals(confirmationText, recap[1].text)
        assertEquals(confirmationButtons, recap[1].buttons)
        val fullCopy = recap.joinToString("\n") { it.text } +
            recap.flatMap { it.buttons }.joinToString("\n") { it.text }
        for (absent in listOf("/position", "Vente")) {
            assertFalse(fullCopy.contains(absent, ignoreCase = true), "recap must not contain '$absent'")
        }
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertEquals(OWNER_WHATSAPP_E164, stored.ownerWhatsapp)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - a WhatsApp number formatted with narrow no-break spaces advances through the webhook`() {
        toOwnerFirstName()
        sendText(CHAT_ID, OWNER_FIRST_NAME)
        sendText(CHAT_ID, OWNER_LAST_NAME)
        val question = sendText(CHAT_ID, OWNER_EMAIL)
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\n" +
                "Numéro WhatsApp du propriétaire : Ex. : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            question.single().text,
        )

        val photoPrompt = sendText(CHAT_ID, "6\u202F90\u202F00\u202F00\u202F42")
        assertEquals(photoPromptText, photoPrompt.single().text)
        val stored = assertNotNull(draft(20L))
        assertEquals(OWNER_WHATSAPP_E164, stored.ownerWhatsapp)
        assertEquals(OnboardingStep.PHOTOS, stored.step)
        assertNoConversationCreation()
    }

    @Test
    fun `AC4 - a plus-prefixed WhatsApp number advances through the webhook`() {
        toOwnerFirstName()
        sendText(CHAT_ID, OWNER_FIRST_NAME)
        sendText(CHAT_ID, OWNER_LAST_NAME)
        val question = sendText(CHAT_ID, OWNER_EMAIL)
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\n" +
                "Numéro WhatsApp du propriétaire : Ex. : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            question.single().text,
        )

        val photoPrompt = sendText(CHAT_ID, "+237 6 90 00 00 42")
        assertEquals(photoPromptText, photoPrompt.single().text)
        val stored = assertNotNull(draft(20L))
        assertEquals(OWNER_WHATSAPP_E164, stored.ownerWhatsapp)
        assertEquals(OnboardingStep.PHOTOS, stored.step)
        assertNoConversationCreation()
    }

    @Test
    fun `AC5 - a legacy rental draft with a removed type returns to the category question through the webhook`() {
        inTenant(TENANT_ID) {
            draftDao.save(
                OnboardingDraftEntity(
                    agentId = 20,
                    step = OnboardingStep.CITY,
                    propertyCategory = PropertyCategory.RESIDENTIAL,
                    propertyType = PropertyType.LAND,
                    cityId = 2370101,
                    neighborhoodId = 237010101,
                ),
            )
        }

        val reply = sendText(CHAT_ID, "Yaoundé")
        assertEquals(2, reply.size)
        assertEquals("Choisissez la catégorie du bien.", reply[0].text)
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            reply[1].text,
        )
        val stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, stored.step)
        assertNull(stored.propertyCategory)
        assertNull(stored.propertyType)
        assertEquals(2370101L, stored.cityId)
        assertEquals(237010101L, stored.neighborhoodId)
        assertNoConversationCreation()
    }

    @Test
    fun `AC6 - recap shows absent optional answers as Non renseignées, Aucun and Aucune`() {
        sendText(CHAT_ID, "/ajouter")
        tap(CHAT_ID, "onb:transaction:RENTAL")
        tap(CHAT_ID, "onb:category:RESIDENTIAL")
        tap(CHAT_ID, "onb:type:APARTMENT")
        tap(CHAT_ID, "onb:city:2370101")
        tap(CHAT_ID, "onb:neighbourhood:237010101")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        sendText(CHAT_ID, "150K FCFA")
        sendText(CHAT_ID, "0")
        sendText(CHAT_ID, "0")
        sendText(CHAT_ID, "6 mois")
        tap(CHAT_ID, "onb:availability:now")
        sendText(CHAT_ID, "Jean")
        sendText(CHAT_ID, "Dupont")
        sendText(CHAT_ID, "Jean.Dupont@Exemple.TEST")
        val photoPrompt = sendText(CHAT_ID, "6 90 00 00 43")
        assertEquals(photoPromptText, photoPrompt.single().text)
        val recap = tap(CHAT_ID, "onb:skip")
        val text = recap[1].text
        assertTrue(text.contains("Informations clés : Non renseignées"))
        assertTrue(text.contains("Équipements : Non renseignés"))
        assertFalse(text.contains("Meublé :"))
        assertTrue(text.contains("Dépôt de garantie : Aucun"))
        assertTrue(text.contains("Avance : Aucune"))
        assertTrue(text.contains("Loyer : 150K FCFA / mois"))
        assertTrue(text.contains("Durée du bail : 6 mois"))
        assertTrue(text.contains("Disponible à partir du : 18 déc. 2026"))
        assertTrue(text.contains("Prénom : Jean"))
        assertTrue(text.contains("Nom : Dupont"))
        assertTrue(text.contains("E-mail : jean.dupont@exemple.test"))
        assertTrue(text.contains("Numéro WhatsApp : +237 6 90 00 00 43"))
        assertFalse(text.contains("Pièces :"))
        assertFalse(text.contains("Salles de bain :"))
        assertFalse(text.contains("Surface :"))
        assertTrue(text.contains("Photos\nPhotos : Aucune"))
        assertFalse(text.contains("/position"))
        assertEquals(
            listOf(
                TelegramButton("Confirmer", callbackData = "onb:confirm"),
                TelegramButton("Modifier", callbackData = "onb:modify"),
                TelegramButton("Annuler", callbackData = "onb:cancel"),
            ),
            recap[2].buttons,
        )
        assertNoConversationCreation()
    }

    @Test
    fun `AC6 - Modifier edits the rent and another answer and returns the updated recap without creating`() {
        toRecap()
        val before = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, before.step)

        val picker = tap(CHAT_ID, "onb:modify")
        assertEquals("Récapitulatif\nQue voulez-vous modifier ?", picker.single().text)
        assertEquals(
            listOf(
                "Transaction",
                "Type de bien",
                "Ville",
                "Quartier",
                "Informations clés",
                "Équipements",
                "Loyer",
                "Dépôt de garantie",
                "Avance",
                "Durée du bail",
                "Disponible à partir du",
                "Propriétaire",
                "Photos",
                "Retour au récapitulatif",
            ),
            picker.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:edit:transaction",
                "onb:edit:type",
                "onb:edit:city",
                "onb:edit:neighbourhood",
                "onb:edit:facts",
                "onb:edit:amenities",
                "onb:edit:rent",
                "onb:edit:deposit",
                "onb:edit:advance",
                "onb:edit:lease-term",
                "onb:edit:availability",
                "onb:edit:owner",
                "onb:edit:photos",
                "onb:recap",
            ),
            picker.single().buttons.map { it.callbackData },
        )
        var stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.EDIT_PICKER, stored.step)
        assertFalse(stored.editing)

        val backToRecap = tap(CHAT_ID, "onb:recap")
        assertEquals(2, backToRecap.size)
        assertTrue(backToRecap[0].text.startsWith("Récapitulatif\n"))
        assertEquals(confirmationText, backToRecap[1].text)
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertFalse(stored.editing)

        tap(CHAT_ID, "onb:modify")
        val rentQuestion = tap(CHAT_ID, "onb:edit:rent")
        assertEquals(
            "Étape 5 sur 8 · Loyer\nNouveau loyer mensuel ? Actuel : 150K FCFA",
            rentQuestion.single().text,
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RENT, stored.step)
        assertTrue(stored.editing)
        assertEquals(150_000L, stored.price)
        val atRentEdit = stored

        val invalidRent = sendText(CHAT_ID, "150 mille")
        assertEquals("Indiquez un loyer en chiffres, par exemple 150K FCFA.", invalidRent.single().text)
        assertSameDraft(atRentEdit, draft(20L))

        val updatedRent = sendText(CHAT_ID, "165K FCFA")
        assertEquals(3, updatedRent.size)
        assertEquals("Loyer mis à jour.", updatedRent[0].text)
        assertTrue(updatedRent[0].buttons.isEmpty())
        assertTrue(updatedRent[1].text.contains("Loyer : 165K FCFA / mois"))
        assertEquals(confirmationText, updatedRent[2].text)
        assertEquals(confirmationButtons, updatedRent[2].buttons)
        stored = assertNotNull(draft(20L))
        assertEquals(165_000L, stored.price)
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertFalse(stored.editing)

        tap(CHAT_ID, "onb:modify")
        val depositQuestion = tap(CHAT_ID, "onb:edit:deposit")
        assertEquals(depositPromptText, depositQuestion.single().text)
        val updatedDeposit = sendText(CHAT_ID, "3 mois")
        assertEquals(3, updatedDeposit.size)
        assertEquals("Réponse mise à jour.", updatedDeposit[0].text)
        assertTrue(updatedDeposit[1].text.contains("Loyer : 165K FCFA / mois"))
        assertTrue(updatedDeposit[1].text.contains("Dépôt de garantie : 3 mois"))
        assertEquals(confirmationText, updatedDeposit[2].text)
        stored = assertNotNull(draft(20L))
        assertEquals(3, stored.securityDeposit)
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertFalse(stored.editing)
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - a failed Telegram send on a plain-text answer is contained and the draft advances once`() {
        toDeposit()
        val before = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.DEPOSIT, before.step)

        val advanceEntities = TelegramOnboardingMapping.toReply(OnboardingCopy.advancePrompt()).messages.single().entities
        doThrow(IllegalStateException("Telegram down"))
            .whenever(client).sendMessage(CHAT_ID, advancePromptText, emptyList(), advanceEntities)

        val sent = sendText(CHAT_ID, "2 mois")

        assertEquals(1, sent.size)
        assertEquals(advancePromptText, sent.single().text)
        val after = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.ADVANCE, after.step)
        assertEquals(2, after.securityDeposit)
        assertNull(after.advanceRent)
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertNoConversationCreation()
    }

    @Test
    fun `AC4 - Modifier then Transaction keeps the earlier answer line and records the new one`() {
        val transactionText = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
        val transactionEntities = listOf(
            TelegramMessageEntity("bold", transactionText.length - "Location ou vente ?".length, "Location ou vente ?".length),
        )
        sendText(CHAT_ID, "/ajouter")
        tap(CHAT_ID, "onb:transaction:RENTAL", messageId = 50L, text = transactionText, entities = transactionEntities)
        verify(client).editMessageText(
            CHAT_ID,
            50L,
            "$transactionText\nRéponse : Location",
            emptyList(),
            transactionEntities,
        )

        tap(CHAT_ID, "onb:category:RESIDENTIAL")
        tap(CHAT_ID, "onb:type:APARTMENT")
        tap(CHAT_ID, "onb:city:2370101")
        tap(CHAT_ID, "onb:neighbourhood:237010101")
        tap(CHAT_ID, "onb:rooms:3")
        tap(CHAT_ID, "onb:bathrooms:2")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        sendText(CHAT_ID, "150K FCFA")
        sendText(CHAT_ID, "2")
        sendText(CHAT_ID, "1")
        sendText(CHAT_ID, "12 mois")
        tap(CHAT_ID, "onb:availability:other")
        sendText(CHAT_ID, "15/01/2027")
        sendText(CHAT_ID, OWNER_FIRST_NAME)
        sendText(CHAT_ID, OWNER_LAST_NAME)
        sendText(CHAT_ID, OWNER_EMAIL)
        sendText(CHAT_ID, OWNER_WHATSAPP)
        val recap = tap(CHAT_ID, "onb:skip")
        assertTrue(recap[1].text.contains("Transaction : Location"))
        assertNoConversationCreation()

        tap(CHAT_ID, "onb:modify", messageId = 51L, text = confirmationText)
        val pickerText = "Récapitulatif\nQue voulez-vous modifier ?"
        val pickerEntities = listOf(
            TelegramMessageEntity(
                "bold",
                pickerText.length - "Que voulez-vous modifier ?".length,
                "Que voulez-vous modifier ?".length,
            ),
        )
        val transaction = tap(CHAT_ID, "onb:edit:transaction", messageId = 52L, text = pickerText, entities = pickerEntities)
        verify(client).editMessageText(
            CHAT_ID,
            52L,
            "$pickerText\nRéponse : Transaction",
            emptyList(),
            pickerEntities,
        )
        assertEquals(transactionText, transaction.single().text)
        assertEquals(transactionEntities, transaction.single().entities)

        val salePrice = tap(CHAT_ID, "onb:transaction:SALE", messageId = 53L, text = transactionText, entities = transactionEntities)
        verify(client).editMessageText(
            CHAT_ID,
            53L,
            "$transactionText\nRéponse : Vente",
            emptyList(),
            transactionEntities,
        )
        verify(client, never()).editMessageText(eq(CHAT_ID), eq(50L), any(), any(), any())
        val salePriceText = "Étape 5 sur 8 · Prix de vente\nQuel est le prix de vente ? Ex. : 45M FCFA"
        assertEquals(salePriceText, salePrice.single().text)
        assertEquals(
            listOf(
                TelegramMessageEntity(
                    "bold",
                    salePriceText.length - "Quel est le prix de vente ? Ex. : 45M FCFA".length,
                    "Quel est le prix de vente ? Ex. : 45M FCFA".length,
                ),
            ),
            salePrice.single().entities,
        )
        assertNoConversationCreation()

        val updated = sendText(CHAT_ID, "45M FCFA")
        assertEquals(2, updated.size)
        assertTrue(updated[0].text.startsWith("Récapitulatif\n"))
        assertTrue(updated[0].text.contains("Transaction : Vente"))
        assertTrue(updated[0].text.contains("Prix de vente : 45M FCFA"))
        assertFalse(updated[0].text.contains("Loyer"))
        assertFalse(updated[0].text.contains("Location"))
        assertFalse(updated[0].text.contains("Disponible à partir du"))
        assertEquals(confirmationText, updated[1].text)
        assertEquals(confirmationButtons, updated[1].buttons)
        assertTrue(updated.none { it.text == "Mandat créé." })
        assertNoConversationCreation()
        val stored = assertNotNull(draft(20L))
        assertEquals(ListingType.SALE, stored.listingType)
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertFalse(stored.editing)
        assertFalse(stored.changingTransaction)
    }

    private fun toCity() {
        if (draft(20L) == null) {
            sendText(CHAT_ID, "/ajouter")
        } else {
            tap(CHAT_ID, "onb:restart")
        }
        tap(CHAT_ID, "onb:transaction:RENTAL")
        tap(CHAT_ID, "onb:category:RESIDENTIAL")
        tap(CHAT_ID, "onb:type:APARTMENT")
    }

    private fun toSector() {
        toCity()
        tap(CHAT_ID, "onb:city:2370101")
    }

    private fun toFacts() {
        toSector()
        tap(CHAT_ID, "onb:neighbourhood:237010101")
    }

    private fun toBathrooms() {
        toFacts()
        tap(CHAT_ID, "onb:rooms:3")
    }

    private fun toArea() {
        toBathrooms()
        tap(CHAT_ID, "onb:bathrooms:2")
    }

    private fun toRent() {
        toFacts()
        repeat(7) { tap(CHAT_ID, "onb:skip") }
    }

    private fun toDeposit() {
        toRent()
        sendText(CHAT_ID, "150K FCFA")
    }

    private fun toAvailability() {
        toFacts()
        tap(CHAT_ID, "onb:rooms:3")
        tap(CHAT_ID, "onb:bathrooms:2")
        sendText(CHAT_ID, "120")
        repeat(4) { tap(CHAT_ID, "onb:skip") }
        sendText(CHAT_ID, "150K FCFA")
        sendText(CHAT_ID, "2")
        sendText(CHAT_ID, "1")
        sendText(CHAT_ID, "12 mois")
    }

    private fun toOwnerFirstName() {
        toAvailability()
        tap(CHAT_ID, "onb:availability:other")
        sendText(CHAT_ID, "15/01/2027")
    }

    private fun toRecap() {
        toOwnerFirstName()
        sendText(CHAT_ID, OWNER_FIRST_NAME)
        sendText(CHAT_ID, OWNER_LAST_NAME)
        sendText(CHAT_ID, OWNER_EMAIL)
        sendText(CHAT_ID, OWNER_WHATSAPP)
        tap(CHAT_ID, "onb:skip")
    }
}
