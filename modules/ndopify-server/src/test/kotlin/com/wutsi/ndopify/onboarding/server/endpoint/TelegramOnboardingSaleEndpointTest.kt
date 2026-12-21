package com.wutsi.ndopify.onboarding.server.endpoint

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity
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
class TelegramOnboardingSaleEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    private val roomsPromptText = "Étape 4 sur 8 · Informations clés (optionnel)\nCombien de pièces ?"
    private val bathroomsPromptText = "Étape 4 sur 8 · Informations clés (optionnel)\nCombien de salles de bain ?"
    private val areaPromptText = "Étape 4 sur 8 · Informations clés (optionnel)\nQuelle est la surface ? (en m²)"
    private val furniturePromptText = "Étape 4 sur 8 · Informations clés (optionnel)\nMeublé\u00A0?"
    private val waterPromptText =
        "Étape 4 sur 8 · Équipements (optionnel)\nQuel accès à l'eau\u00A0? (plusieurs choix possibles)"
    private val electricityPromptText =
        "Étape 4 sur 8 · Équipements (optionnel)\nQuel accès à l'électricité\u00A0? (plusieurs choix possibles)"
    private val accessPromptText = "Étape 4 sur 8 · Équipements (optionnel)\nComment accède-t-on au bien\u00A0?"
    private val salePricePromptText = "Étape 5 sur 8 · Prix de vente\n" +
        "Quel est le prix de vente ? Ex. : 45M FCFA"
    private val salePriceInvalidText = "Indiquez un prix de vente en chiffres, par exemple 45M FCFA."
    private val ownerFirstNamePromptText = "Étape 6 sur 8 · Propriétaire\nPrénom du propriétaire :"
    private val rentPromptText = "Étape 5 sur 8 · Loyer\nQuel est le loyer mensuel ? Ex. : 150K FCFA"
    private val depositPromptText = "Étape 5 sur 8 · Dépôt de garantie\nCombien de mois ? (0 pour aucun)"
    private val advancePromptText = "Étape 5 sur 8 · Avance\nCombien de mois ? (0 pour aucune)"
    private val leasePromptText = "Étape 5 sur 8 · Durée du bail\nCombien de mois ? Ex. : 12 mois"
    private val availabilityPromptText = "Étape 5 sur 8 · Disponible à partir du\nQuand le bien est-il disponible ?"
    private val transactionPromptText = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
    private val photoPromptText = "Étape 7 sur 8 · Photos (optionnel)\n" +
        "Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20 photos au plus."
    private val confirmationText = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"
    private val confirmationButtons = listOf(
        TelegramButton("Confirmer", callbackData = "onb:confirm"),
        TelegramButton("Modifier", callbackData = "onb:modify"),
        TelegramButton("Annuler", callbackData = "onb:cancel"),
    )

    private val saleOwnerFirstName = "Mireille"
    private val saleOwnerLastName = "Ebongue"
    private val saleOwnerEmail = "mireille.ebongue@exemple.test"
    private val saleOwnerWhatsapp = "+237 6 90 00 01 17"
    private val saleOwnerWhatsappE164 = "+237690000117"

    @Test
    fun `AC1 - ajouter then Vente asks the category before the sale type question`() {
        val entry = sendText(CHAT_ID, "/ajouter")
        assertEquals(2, entry.size)
        val atTransaction = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.TRANSACTION, atTransaction.step)
        assertEquals(ListingType.RENTAL, atTransaction.listingType)

        val sent = tap(CHAT_ID, "onb:transaction:SALE")

        assertEquals(1, sent.size)
        assertEquals(CHAT_ID, sent.single().chatId)
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            sent.single().text,
        )
        assertEquals(
            listOf("Résidentiel", "Commercial"),
            sent.single().buttons.map { it.text },
        )
        assertEquals(
            listOf("onb:category:RESIDENTIAL", "onb:category:COMMERCIAL"),
            sent.single().buttons.map { it.callbackData },
        )
        val draft = assertNotNull(draft(20L))
        assertEquals(atTransaction.id, draft.id)
        assertEquals(OnboardingStep.PROPERTY_CATEGORY, draft.step)
        assertEquals(ListingType.SALE, draft.listingType)
        assertFalse(draft.changingTransaction)
        assertFalse(draft.editing)
        assertNull(draft.propertyCategory)
        assertNull(draft.propertyType)
        assertNull(draft.price)
        assertEquals(FIXED_DATE, draft.modifiedAt)
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertNoConversationCreation()

        val residential = tap(CHAT_ID, "onb:category:RESIDENTIAL")
        assertEquals(1, residential.size)
        assertEquals("Étape 2 sur 8 · Type de bien\nQuel type de bien ?", residential.single().text)
        assertEquals(
            listOf("Appartement", "Villa, maison", "Studio", "Duplex", "Terrain", "Retour"),
            residential.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:type:APARTMENT",
                "onb:type:HOUSE",
                "onb:type:STUDIO",
                "onb:type:DUPLEX",
                "onb:type:LAND",
                "onb:type-back",
            ),
            residential.single().buttons.map { it.callbackData },
        )
        val atType = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.PROPERTY_TYPE, atType.step)
        assertEquals(PropertyCategory.RESIDENTIAL, atType.propertyCategory)
        assertNull(atType.propertyType)

        val roomRefused = tap(CHAT_ID, "onb:type:ROOM")
        assertEquals(residential.single().text, roomRefused.single().text)
        assertSameDraft(atType, draft(20L))

        val back = tap(CHAT_ID, "onb:type-back")
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            back.single().text,
        )
        val commercial = tap(CHAT_ID, "onb:category:COMMERCIAL")
        assertEquals(
            listOf(
                "Bureau",
                "Boutique, local commercial",
                "Entrepôt, local industriel",
                "Terrain",
                "Immeuble entier",
                "Retour",
            ),
            commercial.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:type:OFFICE",
                "onb:type:RETAIL",
                "onb:type:INDUSTRIAL",
                "onb:type:LAND",
                "onb:type:BUILDING",
                "onb:type-back",
            ),
            commercial.single().buttons.map { it.callbackData },
        )
        val apartmentRefused = tap(CHAT_ID, "onb:type:APARTMENT")
        assertEquals(commercial.single().text, apartmentRefused.single().text)
        val atCommercialType = assertNotNull(draft(20L))
        assertEquals(PropertyCategory.COMMERCIAL, atCommercialType.propertyCategory)
        val building = tap(CHAT_ID, "onb:type:BUILDING")
        assertEquals(
            "Étape 3 sur 8 · Ville\nVotre ville enregistrée est Yaoundé. On continue à Yaoundé ?",
            building.single().text,
        )
        val stored = assertNotNull(draft(20L))
        assertEquals(PropertyCategory.COMMERCIAL, stored.propertyCategory)
        assertEquals(PropertyType.BUILDING, stored.propertyType)
        assertEquals(OnboardingStep.CITY, stored.step)
        assertNoConversationCreation()
    }

    @Test
    fun `AC2 - the sale branch appends the tapped label`() {
        val tappedText = transactionPromptText
        val tappedEntities = listOf(
            TelegramMessageEntity("bold", tappedText.length - "Location ou vente ?".length, "Location ou vente ?".length),
        )
        sendText(CHAT_ID, "/ajouter")

        val category = tap(CHAT_ID, "onb:transaction:SALE", text = tappedText, entities = tappedEntities)

        verify(client).editMessageText(
            CHAT_ID,
            50L,
            "$tappedText\nRéponse : Vente",
            emptyList(),
            tappedEntities,
        )
        assertEquals(
            "Étape 2 sur 8 · Catégorie\nLe bien est-il pour y habiter ou pour une activité ?",
            category.single().text,
        )
        assertEquals(
            listOf(
                TelegramMessageEntity(
                    "bold",
                    category.single().text.length - "Le bien est-il pour y habiter ou pour une activité ?".length,
                    "Le bien est-il pour y habiter ou pour une activité ?".length,
                ),
            ),
            category.single().entities,
        )
        assertNoConversationCreation()

        toSaleRecap()
        val pickerText = "Récapitulatif\nQue voulez-vous modifier ?"
        val pickerEntities = listOf(
            TelegramMessageEntity(
                "bold",
                pickerText.length - "Que voulez-vous modifier ?".length,
                "Que voulez-vous modifier ?".length,
            ),
        )
        tap(CHAT_ID, "onb:modify")
        val priceQuestion = tap(CHAT_ID, "onb:edit:sale-price", text = pickerText, entities = pickerEntities)

        verify(client).editMessageText(
            CHAT_ID,
            50L,
            "$pickerText\nRéponse : Prix de vente",
            emptyList(),
            pickerEntities,
        )
        val priceText = "Étape 5 sur 8 · Prix de vente\nNouveau prix de vente ? Actuel : 45M FCFA"
        assertEquals(priceText, priceQuestion.single().text)
        assertEquals(
            listOf(
                TelegramMessageEntity(
                    "bold",
                    priceText.length - "Nouveau prix de vente ? Actuel : 45M FCFA".length,
                    "Nouveau prix de vente ? Actuel : 45M FCFA".length,
                ),
            ),
            priceQuestion.single().entities,
        )
        assertNoConversationCreation()
    }

    @Test
    fun `AC2 - sale type, city, neighbourhood and key facts advance from webhook answers`() {
        sendText(CHAT_ID, "/ajouter")
        tap(CHAT_ID, "onb:transaction:SALE")
        tap(CHAT_ID, "onb:category:RESIDENTIAL")

        val city = tap(CHAT_ID, "onb:type:HOUSE")
        assertEquals(
            "Étape 3 sur 8 · Ville\nVotre ville enregistrée est Yaoundé. On continue à Yaoundé ?",
            city.single().text,
        )
        assertEquals(listOf("Yaoundé", "Autre ville"), city.single().buttons.map { it.text })
        assertEquals(
            listOf("onb:city:2370101", "onb:city-other"),
            city.single().buttons.map { it.callbackData },
        )
        var stored = assertNotNull(draft(20L))
        assertEquals(PropertyType.HOUSE, stored.propertyType)
        assertEquals(OnboardingStep.CITY, stored.step)
        assertEquals(ListingType.SALE, stored.listingType)

        val neighbourhoods = sendText(CHAT_ID, " douala ")
        assertEquals(
            "Étape 3 sur 8 · Quartier\nChoisissez le quartier à Douala (5 quartiers). " +
                "Écrivez son nom ou choisissez dans la liste :",
            neighbourhoods.single().text,
        )
        assertEquals(
            listOf("Akwa", "Bonamoussadi", "Bonanjo", "Bonapriso", "Deïdo"),
            neighbourhoods.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:neighbourhood:237020101",
                "onb:neighbourhood:237020104",
                "onb:neighbourhood:237020102",
                "onb:neighbourhood:237020103",
                "onb:neighbourhood:237020105",
            ),
            neighbourhoods.single().buttons.map { it.callbackData },
        )
        stored = assertNotNull(draft(20L))
        assertEquals(2370201L, stored.cityId)
        assertNull(stored.neighborhoodId)
        assertEquals(OnboardingStep.NEIGHBOURHOOD_LIST, stored.step)
        assertEquals(ListingType.SALE, stored.listingType)

        val search = sendText(CHAT_ID, "bo")
        assertEquals("Étape 3 sur 8 · Quartier\nQuartiers de Douala pour « bo » :", search.single().text)
        assertEquals(
            listOf("Bonamoussadi", "Bonanjo", "Bonapriso"),
            search.single().buttons.map { it.text },
        )
        assertSameDraft(stored, draft(20L))

        val facts = tap(CHAT_ID, "onb:neighbourhood:237020103")
        assertEquals(roomsPromptText, facts.single().text)
        assertEquals(
            listOf(
                TelegramButton("1", callbackData = "onb:rooms:1"),
                TelegramButton("2", callbackData = "onb:rooms:2"),
                TelegramButton("3", callbackData = "onb:rooms:3"),
                TelegramButton("4", callbackData = "onb:rooms:4"),
                TelegramButton("5 et +", callbackData = "onb:rooms:5+"),
                TelegramButton("Passer", callbackData = "onb:skip"),
            ),
            facts.single().buttons,
        )
        stored = assertNotNull(draft(20L))
        assertEquals(237020103L, stored.neighborhoodId)
        assertEquals(OnboardingStep.FACTS, stored.step)
        assertEquals(ListingType.SALE, stored.listingType)

        val bathrooms = tap(CHAT_ID, "onb:rooms:3")
        assertEquals(bathroomsPromptText, bathrooms.single().text)
        val area = tap(CHAT_ID, "onb:bathrooms:2")
        assertEquals(areaPromptText, area.single().text)
        val furniture = sendText(CHAT_ID, "120")
        assertEquals(furniturePromptText, furniture.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(120, stored.area)
        assertEquals(OnboardingStep.FURNITURE, stored.step)
        assertEquals(waterPromptText, tap(CHAT_ID, "onb:skip").single().text)
        assertEquals(electricityPromptText, tap(CHAT_ID, "onb:skip").single().text)
        assertEquals(accessPromptText, tap(CHAT_ID, "onb:skip").single().text)
        val salePrice = tap(CHAT_ID, "onb:skip")
        assertEquals(salePricePromptText, salePrice.single().text)
        assertTrue(salePrice.single().buttons.isEmpty())
        assertFalse(salePrice.single().text.contains("Loyer"))
        stored = assertNotNull(draft(20L))
        assertEquals("3", stored.rooms)
        assertEquals(2, stored.bathrooms)
        assertEquals(120, stored.area)
        assertEquals(OnboardingStep.SALE_PRICE, stored.step)
        assertEquals(ListingType.SALE, stored.listingType)
        assertNull(stored.price)
        assertNull(stored.securityDeposit)
        assertNull(stored.advanceRent)
        assertNull(stored.leaseTerm)
        assertNull(stored.availableFrom)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        assertNoConversationCreation()

        tap(CHAT_ID, "onb:restart")
        tap(CHAT_ID, "onb:transaction:SALE")
        tap(CHAT_ID, "onb:category:RESIDENTIAL")
        tap(CHAT_ID, "onb:type:HOUSE")
        tap(CHAT_ID, "onb:city:2370101")
        tap(CHAT_ID, "onb:neighbourhood:237010101")
        assertEquals(bathroomsPromptText, tap(CHAT_ID, "onb:skip").single().text)
        assertEquals(areaPromptText, tap(CHAT_ID, "onb:skip").single().text)
        assertEquals(furniturePromptText, tap(CHAT_ID, "onb:skip").single().text)
        assertEquals(waterPromptText, tap(CHAT_ID, "onb:skip").single().text)
        assertEquals(electricityPromptText, tap(CHAT_ID, "onb:skip").single().text)
        assertEquals(accessPromptText, tap(CHAT_ID, "onb:skip").single().text)
        val skipped = tap(CHAT_ID, "onb:skip")
        assertEquals(salePricePromptText, skipped.single().text)
        assertFalse(skipped.single().text.contains("Loyer"))
        stored = assertNotNull(draft(20L))
        assertNull(stored.rooms)
        assertNull(stored.bathrooms)
        assertNull(stored.area)
        assertEquals(OnboardingStep.SALE_PRICE, stored.step)
        assertEquals(ListingType.SALE, stored.listingType)
        assertNull(stored.price)
        assertNull(stored.securityDeposit)
        assertNull(stored.advanceRent)
        assertNull(stored.leaseTerm)
        assertNull(stored.availableFrom)
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - sale price answers are validated, stored and refused when foreign, invalid or below 1M`() {
        toSalePrice()
        val atPrice = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.SALE_PRICE, atPrice.step)
        assertEquals(ListingType.SALE, atPrice.listingType)
        assertNull(atPrice.price)

        val invalid = listOf(
            "45 millions" to salePriceInvalidText,
            "45 000 000 EUR" to "Indiquez le montant en FCFA, ou sans devise.",
            "500 000" to "Indiquez un prix d'au moins 1M FCFA.",
            "0" to salePriceInvalidText,
            "-1" to salePriceInvalidText,
            "45 000 000 / mois" to salePriceInvalidText,
        )
        for ((input, message) in invalid) {
            val reply = sendText(CHAT_ID, input)
            assertEquals(listOf(message), reply.map { it.text }, "sale price input '$input'")
            assertTrue(reply.single().buttons.isEmpty())
            assertEquals(atPrice, draft(20L), "sale price input '$input' must not change the draft")
        }
        assertNoConversationCreation()

        val accepted = listOf(
            "45 000 000" to 45_000_000L,
            "45M" to 45_000_000L,
            "45 000 000 FCFA" to 45_000_000L,
        )
        for ((input, expected) in accepted) {
            toSalePrice()
            val reply = sendText(CHAT_ID, input)
            assertEquals(ownerFirstNamePromptText, reply.single().text, "sale price input '$input'")
            assertTrue(reply.single().buttons.isEmpty())
            val stored = assertNotNull(draft(20L))
            assertEquals(expected, stored.price, "sale price input '$input'")
            assertEquals(OnboardingStep.OWNER_FIRST_NAME, stored.step)
            assertEquals(ListingType.SALE, stored.listingType)
            assertNull(stored.securityDeposit)
            assertNull(stored.advanceRent)
            assertNull(stored.leaseTerm)
            assertNull(stored.availableFrom)
            assertEquals(FIXED_DATE, stored.modifiedAt)
        }
        assertNoConversationCreation()
    }

    @Test
    fun `AC5 - the sale owner WhatsApp question and refusal use the national example`() {
        toSalePrice()
        val priceReply = sendText(CHAT_ID, "45 000 000")
        assertEquals(ownerFirstNamePromptText, priceReply.single().text)
        sendText(CHAT_ID, saleOwnerFirstName)
        sendText(CHAT_ID, saleOwnerLastName)
        val whatsappQuestion = sendText(CHAT_ID, saleOwnerEmail)
        assertEquals(
            "Étape 6 sur 8 · Propriétaire\n" +
                "Numéro WhatsApp du propriétaire : Ex. : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            whatsappQuestion.single().text,
        )
        var stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.OWNER_WHATSAPP, stored.step)

        val invalidWhatsapp = sendText(CHAT_ID, "abc")
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 7\u20601 2\u20603 4\u20605 6\u20607",
            invalidWhatsapp.single().text,
        )
        assertSameDraft(stored, draft(20L))

        val photoPrompt = sendText(CHAT_ID, "6 90 00 01 18")
        assertEquals(photoPromptText, photoPrompt.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals("+237690000118", stored.ownerWhatsapp)
        assertEquals(OnboardingStep.PHOTOS, stored.step)

        val skipped = tap(CHAT_ID, "onb:skip")
        assertEquals(3, skipped.size)
        val recap = skipped[1].text
        assertTrue(recap.contains("Numéro WhatsApp : +237 6 90 00 01 18"))
        assertTrue(recap.contains("Transaction : Vente"))
        assertNoConversationCreation()
    }

    @Test
    fun `AC4 - the sale recap is sent with attestation and creates nothing`() {
        toSalePrice()
        val atWhatsapp = toSaleOwner()
        assertEquals(OnboardingStep.OWNER_WHATSAPP, atWhatsapp.step)
        assertEquals(ListingType.SALE, atWhatsapp.listingType)
        assertEquals(45_000_000L, atWhatsapp.price)
        assertNoConversationCreation()

        val photoPrompt = sendText(CHAT_ID, saleOwnerWhatsapp)
        assertEquals(photoPromptText, photoPrompt.single().text)
        val skipped = tap(CHAT_ID, "onb:skip")
        assertEquals(3, skipped.size)
        val recap = skipped.drop(1)

        assertEquals(2, recap.size)
        assertTrue(recap.all { it.chatId == CHAT_ID })
        assertEquals(
            listOf(
                "Récapitulatif",
                "Bien",
                "Transaction : Vente",
                "Type de bien : Villa, maison",
                "Ville : Douala",
                "Quartier : Bonapriso",
                "Pièces : 3",
                "Salles de bain : 2",
                "Surface : 120 m²",
                "Équipements : Non renseignés",
                "Prix de vente : 45M FCFA",
                "Propriétaire",
                "Prénom : Mireille",
                "Nom : Ebongue",
                "E-mail : mireille.ebongue@exemple.test",
                "Numéro WhatsApp : +237 6 90 00 01 17",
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
        for (absent in listOf(
            "Loyer",
            "Dépôt de garantie",
            "Avance",
            "Durée du bail",
            "Disponible à partir du",
            "/position",
            "Location",
        )) {
            assertFalse(fullCopy.contains(absent, ignoreCase = true), "sale recap must not contain '$absent'")
        }
        val stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertEquals(ListingType.SALE, stored.listingType)
        assertEquals(45_000_000L, stored.price)
        assertEquals(saleOwnerWhatsappE164, stored.ownerWhatsapp)
        assertFalse(stored.editing)
        assertFalse(stored.changingTransaction)
        assertNull(stored.securityDeposit)
        assertNull(stored.advanceRent)
        assertNull(stored.leaseTerm)
        assertNull(stored.availableFrom)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        assertNoConversationCreation()
    }

    @Test
    fun `AC5 - Modifier edits the sale price and transaction and returns updated recaps`() {
        toSaleRecap()

        // Sale price edit: 45M -> 50M FCFA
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
                "Prix de vente",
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
                "onb:edit:sale-price",
                "onb:edit:owner",
                "onb:edit:photos",
                "onb:recap",
            ),
            picker.single().buttons.map { it.callbackData },
        )
        assertFalse(picker.single().buttons.any { it.text.contains("Loyer", ignoreCase = true) })
        var stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.EDIT_PICKER, stored.step)
        assertEquals(ListingType.SALE, stored.listingType)
        assertFalse(stored.editing)

        val priceQuestion = tap(CHAT_ID, "onb:edit:sale-price")
        assertEquals(
            "Étape 5 sur 8 · Prix de vente\nNouveau prix de vente ? Actuel : 45M FCFA",
            priceQuestion.single().text,
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.SALE_PRICE, stored.step)
        assertTrue(stored.editing)
        assertFalse(stored.changingTransaction)
        assertEquals(45_000_000L, stored.price)
        val atPriceEdit = stored

        val invalidPrice = sendText(CHAT_ID, "45 millions")
        assertEquals(salePriceInvalidText, invalidPrice.single().text)
        assertSameDraft(atPriceEdit, draft(20L))

        val updatedPrice = sendText(CHAT_ID, "50M FCFA")
        assertEquals(3, updatedPrice.size)
        assertEquals("Prix de vente mis à jour.", updatedPrice[0].text)
        assertTrue(updatedPrice[0].buttons.isEmpty())
        assertTrue(updatedPrice[1].text.startsWith("Récapitulatif\n"))
        assertTrue(updatedPrice[1].text.contains("Transaction : Vente"))
        assertTrue(updatedPrice[1].text.contains("Type de bien : Villa, maison"))
        assertTrue(updatedPrice[1].text.contains("Ville : Douala"))
        assertTrue(updatedPrice[1].text.contains("Quartier : Bonapriso"))
        assertTrue(updatedPrice[1].text.contains("Pièces : 3"))
        assertTrue(updatedPrice[1].text.contains("Prix de vente : 50M FCFA"))
        assertTrue(updatedPrice[1].text.contains("Prénom : Mireille"))
        assertFalse(updatedPrice[1].text.contains("Loyer"))
        assertFalse(updatedPrice[1].text.contains("Prix de vente : 45M FCFA"))
        assertEquals(confirmationText, updatedPrice[2].text)
        assertEquals(confirmationButtons, updatedPrice[2].buttons)
        stored = assertNotNull(draft(20L))
        assertEquals(50_000_000L, stored.price)
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertEquals(ListingType.SALE, stored.listingType)
        assertFalse(stored.editing)
        assertFalse(stored.changingTransaction)
        assertNull(stored.securityDeposit)
        assertNull(stored.advanceRent)
        assertNull(stored.leaseTerm)
        assertNull(stored.availableFrom)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        assertNoConversationCreation()

        // Transaction change: Vente -> Location walks rent, deposit, advance, lease and availability
        tap(CHAT_ID, "onb:modify")
        val transactionQuestion = tap(CHAT_ID, "onb:edit:transaction")
        assertEquals(transactionPromptText, transactionQuestion.single().text)
        assertEquals(listOf("Location", "Vente"), transactionQuestion.single().buttons.map { it.text })
        assertEquals(
            listOf("onb:transaction:RENTAL", "onb:transaction:SALE"),
            transactionQuestion.single().buttons.map { it.callbackData },
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.TRANSACTION, stored.step)
        assertTrue(stored.changingTransaction)
        assertFalse(stored.editing)
        assertEquals(ListingType.SALE, stored.listingType)
        assertEquals(50_000_000L, stored.price)

        val rentQuestion = tap(CHAT_ID, "onb:transaction:RENTAL")
        assertEquals(rentPromptText, rentQuestion.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(ListingType.RENTAL, stored.listingType)
        assertNull(stored.price)
        assertNull(stored.securityDeposit)
        assertNull(stored.advanceRent)
        assertNull(stored.leaseTerm)
        assertNull(stored.availableFrom)
        assertEquals(OnboardingStep.RENT, stored.step)
        assertTrue(stored.changingTransaction)
        assertFalse(stored.editing)
        assertEquals(PropertyType.HOUSE, stored.propertyType)
        assertEquals(2370201L, stored.cityId)
        assertEquals(237020103L, stored.neighborhoodId)
        assertEquals("3", stored.rooms)
        assertEquals(2, stored.bathrooms)
        assertEquals(120, stored.area)
        assertEquals(saleOwnerFirstName, stored.ownerFirstName)
        assertEquals(saleOwnerLastName, stored.ownerLastName)
        assertEquals(saleOwnerEmail, stored.ownerEmail)
        assertEquals(saleOwnerWhatsappE164, stored.ownerWhatsapp)

        val depositQuestion = sendText(CHAT_ID, "175K FCFA")
        assertEquals(depositPromptText, depositQuestion.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(175_000L, stored.price)
        assertEquals(OnboardingStep.DEPOSIT, stored.step)
        assertTrue(stored.changingTransaction)

        val advanceQuestion = sendText(CHAT_ID, "2 mois")
        assertEquals(advancePromptText, advanceQuestion.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(2, stored.securityDeposit)
        assertEquals(OnboardingStep.ADVANCE, stored.step)
        assertTrue(stored.changingTransaction)

        val leaseQuestion = sendText(CHAT_ID, "1 mois")
        assertEquals(leasePromptText, leaseQuestion.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(1, stored.advanceRent)
        assertEquals(OnboardingStep.LEASE_TERM, stored.step)
        assertTrue(stored.changingTransaction)

        val availabilityQuestion = sendText(CHAT_ID, "12 mois")
        assertEquals(availabilityPromptText, availabilityQuestion.single().text)
        assertEquals(
            listOf("Maintenant", "1 mois", "3 mois", "Autre date"),
            availabilityQuestion.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:availability:now",
                "onb:availability:one_month",
                "onb:availability:three_months",
                "onb:availability:other",
            ),
            availabilityQuestion.single().buttons.map { it.callbackData },
        )
        stored = assertNotNull(draft(20L))
        assertEquals(12, stored.leaseTerm)
        assertEquals(OnboardingStep.AVAILABILITY, stored.step)
        assertTrue(stored.changingTransaction)

        val locationRecap = tap(CHAT_ID, "onb:availability:now")
        assertEquals(2, locationRecap.size)
        assertEquals(
            listOf(
                "Récapitulatif",
                "Bien",
                "Transaction : Location",
                "Type de bien : Villa, maison",
                "Ville : Douala",
                "Quartier : Bonapriso",
                "Pièces : 3",
                "Salles de bain : 2",
                "Surface : 120 m²",
                "Équipements : Non renseignés",
                "Loyer : 175K FCFA / mois",
                "Dépôt de garantie : 2 mois",
                "Avance : 1 mois",
                "Durée du bail : 12 mois",
                "Disponible à partir du : 18 déc. 2026",
                "Propriétaire",
                "Prénom : Mireille",
                "Nom : Ebongue",
                "E-mail : mireille.ebongue@exemple.test",
                "Numéro WhatsApp : +237 6 90 00 01 17",
                "Photos",
                "Photos : Aucune",
            ).joinToString("\n"),
            locationRecap[0].text,
        )
        assertFalse(locationRecap[0].text.contains("Prix de vente"))
        assertEquals(confirmationText, locationRecap[1].text)
        assertEquals(confirmationButtons, locationRecap[1].buttons)
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertEquals(ListingType.RENTAL, stored.listingType)
        assertEquals(175_000L, stored.price)
        assertEquals(2, stored.securityDeposit)
        assertEquals(1, stored.advanceRent)
        assertEquals(12, stored.leaseTerm)
        assertEquals(LocalDate.of(2026, 12, 18), stored.availableFrom)
        assertFalse(stored.changingTransaction)
        assertFalse(stored.editing)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        assertNoConversationCreation()

        // Transaction change back: Location -> Vente asks the sale price and returns the sale recap with no update line
        tap(CHAT_ID, "onb:modify")
        tap(CHAT_ID, "onb:edit:transaction")
        val salePriceQuestion = tap(CHAT_ID, "onb:transaction:SALE")
        assertEquals(salePricePromptText, salePriceQuestion.single().text)
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.SALE_PRICE, stored.step)
        assertEquals(ListingType.SALE, stored.listingType)
        assertNull(stored.price)
        assertNull(stored.securityDeposit)
        assertNull(stored.advanceRent)
        assertNull(stored.leaseTerm)
        assertNull(stored.availableFrom)
        assertTrue(stored.changingTransaction)
        assertFalse(stored.editing)
        assertEquals(PropertyType.HOUSE, stored.propertyType)
        assertEquals(2370201L, stored.cityId)
        assertEquals(237020103L, stored.neighborhoodId)
        assertEquals(saleOwnerFirstName, stored.ownerFirstName)
        val atSalePriceChange = stored

        val invalidSalePrice = sendText(CHAT_ID, "45 millions")
        assertEquals(salePriceInvalidText, invalidSalePrice.single().text)
        assertSameDraft(atSalePriceChange, draft(20L))

        val saleRecap = sendText(CHAT_ID, "60 000 000")
        assertEquals(2, saleRecap.size)
        assertTrue(saleRecap[0].text.startsWith("Récapitulatif\n"))
        assertTrue(saleRecap[0].text.contains("Transaction : Vente"))
        assertTrue(saleRecap[0].text.contains("Type de bien : Villa, maison"))
        assertTrue(saleRecap[0].text.contains("Ville : Douala"))
        assertTrue(saleRecap[0].text.contains("Quartier : Bonapriso"))
        assertTrue(saleRecap[0].text.contains("Prix de vente : 60M FCFA"))
        assertTrue(saleRecap[0].text.contains("Prénom : Mireille"))
        assertFalse(saleRecap[0].text.contains("Loyer"))
        assertFalse(saleRecap[0].text.contains("Disponible à partir du"))
        assertTrue(saleRecap.none { it.text == "Réponse mise à jour." })
        assertEquals(confirmationText, saleRecap[1].text)
        assertEquals(confirmationButtons, saleRecap[1].buttons)
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertEquals(ListingType.SALE, stored.listingType)
        assertEquals(60_000_000L, stored.price)
        assertNull(stored.securityDeposit)
        assertNull(stored.advanceRent)
        assertNull(stored.leaseTerm)
        assertNull(stored.availableFrom)
        assertFalse(stored.changingTransaction)
        assertFalse(stored.editing)
        assertEquals(FIXED_DATE, stored.modifiedAt)
        assertNoConversationCreation()
    }

    private fun toSalePrice(): OnboardingDraftEntity {
        if (draft(20L) == null) {
            sendText(CHAT_ID, "/ajouter")
        } else {
            tap(CHAT_ID, "onb:restart")
        }
        tap(CHAT_ID, "onb:transaction:SALE")
        tap(CHAT_ID, "onb:category:RESIDENTIAL")
        tap(CHAT_ID, "onb:type:HOUSE")
        tap(CHAT_ID, "onb:city-other")
        tap(CHAT_ID, "onb:city:2370201")
        tap(CHAT_ID, "onb:neighbourhood:237020103")
        tap(CHAT_ID, "onb:rooms:3")
        tap(CHAT_ID, "onb:bathrooms:2")
        sendText(CHAT_ID, "120")
        repeat(4) { tap(CHAT_ID, "onb:skip") }
        return assertNotNull(draft(20L))
    }

    private fun toSaleOwner(): OnboardingDraftEntity {
        sendText(CHAT_ID, "45 000 000")
        sendText(CHAT_ID, saleOwnerFirstName)
        sendText(CHAT_ID, saleOwnerLastName)
        sendText(CHAT_ID, saleOwnerEmail)
        return assertNotNull(draft(20L))
    }

    private fun toSaleRecap(): List<SentMessage> {
        toSalePrice()
        toSaleOwner()
        sendText(CHAT_ID, saleOwnerWhatsapp)
        return tap(CHAT_ID, "onb:skip")
    }
}
