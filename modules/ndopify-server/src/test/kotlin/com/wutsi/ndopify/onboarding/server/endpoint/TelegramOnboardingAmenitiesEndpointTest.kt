package com.wutsi.ndopify.onboarding.server.endpoint

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity
import org.junit.jupiter.api.DisplayName
import org.mockito.Mockito.verify
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingFlowEndpoint.sql"])
class TelegramOnboardingAmenitiesEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    private val furnitureAsk = "Meublé\u00A0?"
    private val waterAsk = "Quel accès à l'eau\u00A0? (plusieurs choix possibles)"
    private val electricityAsk = "Quel accès à l'électricité\u00A0? (plusieurs choix possibles)"
    private val accessAsk = "Comment accède-t-on au bien\u00A0?"
    private val furnitureText = OnboardingCopy.FACTS_META + "\n" + furnitureAsk
    private val waterText = OnboardingCopy.AMENITIES_META + "\n" + waterAsk
    private val electricityText = OnboardingCopy.AMENITIES_META + "\n" + electricityAsk
    private val accessText = OnboardingCopy.AMENITIES_META + "\n" + accessAsk
    private val rentText = OnboardingCopy.RENT_META + "\nQuel est le loyer mensuel ? Ex. : 150K FCFA"
    private val salePriceText = OnboardingCopy.SALE_PRICE_META + "\nQuel est le prix de vente ? Ex. : 45M FCFA"
    private val confirmationText = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"
    private val confirmationButtons = listOf(
        TelegramButton("Confirmer", callbackData = "onb:confirm"),
        TelegramButton("Modifier", callbackData = "onb:modify"),
        TelegramButton("Annuler", callbackData = "onb:cancel"),
    )
    private val furnitureButtons = listOf(
        TelegramButton("Meublé", callbackData = "onb:furniture:FULLY_FURNISHED"),
        TelegramButton("Non meublé", callbackData = "onb:furniture:UNFURNISHED"),
        TelegramButton("Passer", callbackData = "onb:skip"),
    )
    private val waterChoices = listOf(
        "waterMeter" to "Compteur d'eau",
        "dedicatedWaterMeter" to "Compteur d'eau individuel",
        "waterTank" to "Citerne",
        "waterWell" to "Forage",
    )
    private val electricityChoices = listOf(
        "electricityMeter" to "Compteur électrique",
        "dedicatedElectricityMeter" to "Compteur électrique individuel",
        "generatorSet" to "Groupe électrogène",
        "solarPanel" to "Panneaux solaires",
    )
    private val accessChoices = listOf(
        "roadPaved" to "Route bitumée",
        "trackAccessibleByCar" to "Piste accessible en voiture",
        "trackInaccessibleByCar" to "Piste accessible à pied seulement",
    )

    @Test
    fun `AC1 - an apartment asks Meublé after the area, an office does not`() {
        val furniture = toFurniture()
        assertPrompt(furniture, furnitureText, furnitureButtons, bold(furnitureText, furnitureAsk))
        var stored = assertNotNull(draft(20L))
        assertEquals(120, stored.area)
        assertEquals(OnboardingStep.FURNITURE, stored.step)
        assertNull(stored.furnitureType)

        val water = tap(
            CHAT_ID,
            "onb:furniture:UNFURNISHED",
            messageId = 50L,
            text = furnitureText,
            entities = bold(furnitureText, furnitureAsk),
        )
        verify(client).answerCallbackQuery("cb-1", "")
        assertEquals(1, water.size)
        assertPrompt(water, waterText, amenityButtons(waterChoices, emptySet()), bold(waterText, waterAsk))
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    "$furnitureText\nRéponse : Non meublé",
                    emptyList(),
                    bold(furnitureText, furnitureAsk),
                ),
            ),
            editedMessages(),
        )
        stored = assertNotNull(draft(20L))
        assertEquals(FurnitureType.UNFURNISHED, stored.furnitureType)
        assertEquals(OnboardingStep.AMENITIES_WATER, stored.step)

        tap(CHAT_ID, "onb:restart")
        tap(CHAT_ID, "onb:transaction:RENTAL")
        tap(CHAT_ID, "onb:category:COMMERCIAL")
        tap(CHAT_ID, "onb:type:OFFICE")
        tap(CHAT_ID, "onb:city:2370101")
        tap(CHAT_ID, "onb:neighbourhood:237010101")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        val officeWater = sendText(CHAT_ID, "120")
        assertEquals(1, officeWater.size)
        assertPrompt(officeWater, waterText, amenityButtons(waterChoices, emptySet()), bold(waterText, waterAsk))
        stored = assertNotNull(draft(20L))
        assertEquals(PropertyCategory.COMMERCIAL, stored.propertyCategory)
        assertEquals(PropertyType.OFFICE, stored.propertyType)
        assertEquals(120, stored.area)
        assertEquals(OnboardingStep.AMENITIES_WATER, stored.step)
        assertNull(stored.furnitureType)
        assertFalse(officeWater.any { it.text.contains("Meublé") })
        assertNoConversationCreation()
    }

    @Test
    fun `AC2 - water toggles edit the same message and Valider moves on`() {
        val water = toWater()
        assertPrompt(
            water,
            waterText,
            listOf(
                TelegramButton("Compteur d'eau", callbackData = "onb:amenity:waterMeter"),
                TelegramButton("Compteur d'eau individuel", callbackData = "onb:amenity:dedicatedWaterMeter"),
                TelegramButton("Citerne", callbackData = "onb:amenity:waterTank"),
                TelegramButton("Forage", callbackData = "onb:amenity:waterWell"),
                TelegramButton("Passer", callbackData = "onb:skip"),
            ),
            bold(waterText, waterAsk),
        )
        val entities = bold(waterText, waterAsk)

        val first = tap(CHAT_ID, "onb:amenity:waterMeter", messageId = 50L, text = waterText, entities = entities)
        assertTrue(first.isEmpty(), "a toggle must edit in place, not send a message")
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    waterText,
                    amenityButtons(waterChoices, setOf("waterMeter")),
                    entities,
                ),
            ),
            editedMessages(),
        )
        var stored = assertNotNull(draft(20L))
        assertTrue(stored.waterMeter)
        assertFalse(stored.waterWell)
        assertEquals(OnboardingStep.AMENITIES_WATER, stored.step)
        assertNoConversationCreation()

        val second = tap(CHAT_ID, "onb:amenity:waterWell", messageId = 50L, text = waterText, entities = entities)
        assertTrue(second.isEmpty())
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    waterText,
                    amenityButtons(waterChoices, setOf("waterMeter", "waterWell")),
                    entities,
                ),
            ),
            editedMessages(),
        )
        stored = assertNotNull(draft(20L))
        assertTrue(stored.waterMeter)
        assertTrue(stored.waterWell)

        val unticked = tap(CHAT_ID, "onb:amenity:waterWell", messageId = 50L, text = waterText, entities = entities)
        assertTrue(unticked.isEmpty())
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    waterText,
                    amenityButtons(waterChoices, setOf("waterMeter")),
                    entities,
                ),
            ),
            editedMessages(),
        )
        stored = assertNotNull(draft(20L))
        assertTrue(stored.waterMeter)
        assertFalse(stored.waterWell)

        val tickedAgain = tap(CHAT_ID, "onb:amenity:waterWell", messageId = 50L, text = waterText, entities = entities)
        assertTrue(tickedAgain.isEmpty())
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    waterText,
                    amenityButtons(waterChoices, setOf("waterMeter", "waterWell")),
                    entities,
                ),
            ),
            editedMessages(),
        )
        stored = assertNotNull(draft(20L))
        assertTrue(stored.waterMeter)
        assertTrue(stored.waterWell)

        val electricity = tap(CHAT_ID, "onb:validate", messageId = 50L, text = waterText, entities = entities)
        verify(client).answerCallbackQuery("cb-1", "")
        assertEquals(1, electricity.size)
        assertPrompt(
            electricity,
            electricityText,
            amenityButtons(electricityChoices, emptySet()),
            bold(electricityText, electricityAsk),
        )
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    "$waterText\nRéponse : Compteur d'eau, Forage",
                    emptyList(),
                    entities,
                ),
            ),
            editedMessages(),
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, stored.step)
        assertTrue(stored.waterMeter)
        assertTrue(stored.waterWell)
        assertNoConversationCreation()
    }

    @Test
    fun `AC3 - electricity toggles then access`() {
        toWater()
        val electricity = tap(CHAT_ID, "onb:skip")
        assertPrompt(
            electricity,
            electricityText,
            listOf(
                TelegramButton("Compteur électrique", callbackData = "onb:amenity:electricityMeter"),
                TelegramButton("Compteur électrique individuel", callbackData = "onb:amenity:dedicatedElectricityMeter"),
                TelegramButton("Groupe électrogène", callbackData = "onb:amenity:generatorSet"),
                TelegramButton("Panneaux solaires", callbackData = "onb:amenity:solarPanel"),
                TelegramButton("Passer", callbackData = "onb:skip"),
            ),
            bold(electricityText, electricityAsk),
        )
        val entities = bold(electricityText, electricityAsk)

        val ticked = tap(CHAT_ID, "onb:amenity:generatorSet", messageId = 50L, text = electricityText, entities = entities)
        assertTrue(ticked.isEmpty())
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    electricityText,
                    amenityButtons(electricityChoices, setOf("generatorSet")),
                    entities,
                ),
            ),
            editedMessages(),
        )
        var stored = assertNotNull(draft(20L))
        assertTrue(stored.generatorSet)
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, stored.step)

        val unticked = tap(CHAT_ID, "onb:amenity:generatorSet", messageId = 50L, text = electricityText, entities = entities)
        assertTrue(unticked.isEmpty())
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    electricityText,
                    listOf(
                        TelegramButton("Compteur électrique", callbackData = "onb:amenity:electricityMeter"),
                        TelegramButton("Compteur électrique individuel", callbackData = "onb:amenity:dedicatedElectricityMeter"),
                        TelegramButton("Groupe électrogène", callbackData = "onb:amenity:generatorSet"),
                        TelegramButton("Panneaux solaires", callbackData = "onb:amenity:solarPanel"),
                        TelegramButton("Passer", callbackData = "onb:skip"),
                    ),
                    entities,
                ),
            ),
            editedMessages(),
        )
        stored = assertNotNull(draft(20L))
        assertFalse(stored.generatorSet)
        assertFalse(stored.electricityMeter)
        assertFalse(stored.solarPanel)

        val access = tap(CHAT_ID, "onb:skip", messageId = 50L, text = electricityText, entities = entities)
        verify(client).answerCallbackQuery("cb-1", "")
        assertEquals(1, access.size)
        assertPrompt(
            access,
            accessText,
            listOf(
                TelegramButton("Route bitumée", callbackData = "onb:amenity:roadPaved"),
                TelegramButton("Piste accessible en voiture", callbackData = "onb:amenity:trackAccessibleByCar"),
                TelegramButton("Piste accessible à pied seulement", callbackData = "onb:amenity:trackInaccessibleByCar"),
                TelegramButton("Passer", callbackData = "onb:skip"),
            ),
            bold(accessText, accessAsk),
        )
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    "$electricityText\nRéponse : Passer",
                    emptyList(),
                    entities,
                ),
            ),
            editedMessages(),
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.AMENITIES_ACCESS, stored.step)
        assertFalse(stored.generatorSet)
        assertNoConversationCreation()
    }

    @Test
    fun `AC4 - access answers and asks the rent`() {
        toWater()
        tap(CHAT_ID, "onb:skip")
        val access = tap(CHAT_ID, "onb:skip")
        assertPrompt(
            access,
            accessText,
            listOf(
                TelegramButton("Route bitumée", callbackData = "onb:amenity:roadPaved"),
                TelegramButton("Piste accessible en voiture", callbackData = "onb:amenity:trackAccessibleByCar"),
                TelegramButton("Piste accessible à pied seulement", callbackData = "onb:amenity:trackInaccessibleByCar"),
                TelegramButton("Passer", callbackData = "onb:skip"),
            ),
            bold(accessText, accessAsk),
        )
        val entities = bold(accessText, accessAsk)

        val rent = tap(
            CHAT_ID,
            "onb:amenity:trackInaccessibleByCar",
            messageId = 50L,
            text = accessText,
            entities = entities,
        )
        verify(client).answerCallbackQuery("cb-1", "")
        assertEquals(1, rent.size)
        assertPrompt(rent, rentText, emptyList(), bold(rentText, "Quel est le loyer mensuel ? Ex. : 150K FCFA"))
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    "$accessText\nRéponse : Piste accessible à pied seulement",
                    emptyList(),
                    entities,
                ),
            ),
            editedMessages(),
        )
        val stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RENT, stored.step)
        assertFalse(stored.roadPaved)
        assertFalse(stored.trackAccessibleByCar)
        assertTrue(stored.trackInaccessibleByCar)
        assertNoConversationCreation()
    }

    @Test
    fun `AC5 - a building sale goes from the area to the sale price`() {
        sendText(CHAT_ID, "/ajouter")
        tap(CHAT_ID, "onb:transaction:SALE")
        tap(CHAT_ID, "onb:category:COMMERCIAL")
        tap(CHAT_ID, "onb:type:BUILDING")
        tap(CHAT_ID, "onb:city:2370101")
        tap(CHAT_ID, "onb:neighbourhood:237010101")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        val price = sendText(CHAT_ID, "120")

        assertEquals(1, price.size)
        assertPrompt(
            price,
            salePriceText,
            emptyList(),
            bold(salePriceText, "Quel est le prix de vente ? Ex. : 45M FCFA"),
        )
        var stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.SALE_PRICE, stored.step)
        assertEquals(ListingType.SALE, stored.listingType)
        assertEquals(PropertyType.BUILDING, stored.propertyType)
        assertEquals(120, stored.area)
        assertNull(stored.furnitureType)
        assertFalse(stored.waterMeter)
        assertFalse(stored.electricityMeter)
        assertFalse(stored.roadPaved)
        assertFalse(price.any { it.text.contains("Meublé") || it.text.contains("accès") })

        sendText(CHAT_ID, "45 000 000")
        sendText(CHAT_ID, "Jean")
        sendText(CHAT_ID, "Dupont")
        sendText(CHAT_ID, "jean.dupont@exemple.test")
        sendText(CHAT_ID, "6 90 00 00 43")
        val recap = tap(CHAT_ID, "onb:skip")
        assertEquals(3, recap.size)
        assertTrue(recap[1].text.startsWith("Récapitulatif\n"))
        assertTrue(recap[1].text.contains("Type de bien : Immeuble entier"))
        assertTrue(recap[1].text.contains("Prix de vente : 45M FCFA"))
        for (absent in listOf("Meublé", "Eau :", "Électricité :", "Accès :", "Équipements")) {
            assertFalse(recap[1].text.contains(absent), "building sale recap must not contain '$absent'")
        }
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertNull(stored.furnitureType)
        assertFalse(stored.waterMeter)
        assertFalse(stored.roadPaved)
        assertNoConversationCreation()
    }

    @Test
    fun `AC6 - recap lines and the Équipements edit walk`() {
        val recap = walkToRecap(
            ownerEmail = "qa.834-ac6@exemple.test",
            ownerFirstName = "Test",
            ownerLastName = "QA",
            furnitureAction = "onb:furniture:UNFURNISHED",
            waterKeys = listOf("waterMeter", "waterWell"),
            electricityKeys = listOf("electricityMeter", "generatorSet"),
            accessAction = "onb:amenity:roadPaved",
        )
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
                "Meublé : Non meublé",
                "Eau : Compteur d'eau, Forage",
                "Électricité : Compteur électrique, Groupe électrogène",
                "Accès : Route bitumée",
                "Loyer : 150K FCFA / mois",
                "Dépôt de garantie : 2 mois",
                "Avance : 1 mois",
                "Durée du bail : 12 mois",
                "Disponible à partir du : 15 janv. 2027",
                "Propriétaire",
                "Prénom : Test",
                "Nom : QA",
                "E-mail : qa.834-ac6@exemple.test",
                "Numéro WhatsApp : +237 6 90 00 00 42",
                "Photos",
                "Photos : Aucune",
            ).joinToString("\n"),
            recap[0].text,
        )
        assertTrue(recap[0].buttons.isEmpty())
        assertEquals(confirmationText, recap[1].text)
        assertEquals(confirmationButtons, recap[1].buttons)

        val picker = tap(CHAT_ID, "onb:modify")
        assertEquals(1, picker.size)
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

        val pickerText = picker.single().text
        val pickerEntities = bold(pickerText, "Que voulez-vous modifier ?")
        val water = tap(CHAT_ID, "onb:edit:amenities", messageId = 50L, text = pickerText, entities = pickerEntities)
        verify(client).answerCallbackQuery("cb-1", "")
        assertEquals(1, water.size)
        assertPrompt(
            water,
            waterText,
            amenityButtons(waterChoices, setOf("waterMeter", "waterWell")),
            bold(waterText, waterAsk),
        )
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    "$pickerText\nRéponse : Équipements",
                    emptyList(),
                    pickerEntities,
                ),
            ),
            editedMessages(),
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.AMENITIES_WATER, stored.step)
        assertTrue(stored.editing)

        val waterEntities = bold(waterText, waterAsk)
        val electricity = tap(CHAT_ID, "onb:validate", messageId = 50L, text = waterText, entities = waterEntities)
        assertEquals(1, electricity.size)
        assertPrompt(
            electricity,
            electricityText,
            amenityButtons(electricityChoices, setOf("electricityMeter", "generatorSet")),
            bold(electricityText, electricityAsk),
        )
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    "$waterText\nRéponse : Compteur d'eau, Forage",
                    emptyList(),
                    waterEntities,
                ),
            ),
            editedMessages(),
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, stored.step)
        assertTrue(stored.editing)

        val electricityEntities = bold(electricityText, electricityAsk)
        val access = tap(CHAT_ID, "onb:validate", messageId = 50L, text = electricityText, entities = electricityEntities)
        assertEquals(1, access.size)
        assertPrompt(
            access,
            accessText,
            listOf(
                TelegramButton("Route bitumée", callbackData = "onb:amenity:roadPaved"),
                TelegramButton("Piste accessible en voiture", callbackData = "onb:amenity:trackAccessibleByCar"),
                TelegramButton("Piste accessible à pied seulement", callbackData = "onb:amenity:trackInaccessibleByCar"),
                TelegramButton("Passer", callbackData = "onb:skip"),
            ),
            bold(accessText, accessAsk),
        )
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    "$electricityText\nRéponse : Compteur électrique, Groupe électrogène",
                    emptyList(),
                    electricityEntities,
                ),
            ),
            editedMessages(),
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.AMENITIES_ACCESS, stored.step)
        assertTrue(stored.editing)

        val accessEntities = bold(accessText, accessAsk)
        val updated = tap(
            CHAT_ID,
            "onb:amenity:trackAccessibleByCar",
            messageId = 50L,
            text = accessText,
            entities = accessEntities,
        )
        assertEquals(3, updated.size)
        assertEquals(OnboardingCopy.AMENITIES_UPDATED, updated[0].text)
        assertTrue(updated[0].buttons.isEmpty())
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
                "Meublé : Non meublé",
                "Eau : Compteur d'eau, Forage",
                "Électricité : Compteur électrique, Groupe électrogène",
                "Accès : Piste accessible en voiture",
                "Loyer : 150K FCFA / mois",
                "Dépôt de garantie : 2 mois",
                "Avance : 1 mois",
                "Durée du bail : 12 mois",
                "Disponible à partir du : 15 janv. 2027",
                "Propriétaire",
                "Prénom : Test",
                "Nom : QA",
                "E-mail : qa.834-ac6@exemple.test",
                "Numéro WhatsApp : +237 6 90 00 00 42",
                "Photos",
                "Photos : Aucune",
            ).joinToString("\n"),
            updated[1].text,
        )
        assertTrue(updated[1].buttons.isEmpty())
        assertEquals(confirmationText, updated[2].text)
        assertEquals(confirmationButtons, updated[2].buttons)
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    "$accessText\nRéponse : Piste accessible en voiture",
                    emptyList(),
                    accessEntities,
                ),
            ),
            editedMessages(),
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertFalse(stored.editing)
        assertEquals(FurnitureType.UNFURNISHED, stored.furnitureType)
        assertTrue(stored.waterMeter)
        assertTrue(stored.waterWell)
        assertTrue(stored.electricityMeter)
        assertTrue(stored.generatorSet)
        assertFalse(stored.roadPaved)
        assertTrue(stored.trackAccessibleByCar)
        assertFalse(stored.trackInaccessibleByCar)
        assertNoConversationCreation()
    }

    @Test
    @DisplayName("AC8 - resume keeps the ticks, typed text is refused, a legacy draft at RENT reaches the recap with Équipements : Non renseignés")
    fun `AC8 - resume keeps the ticks, typed text is refused, a legacy draft at RENT reaches the recap with Équipements Non renseignés`() {
        toWater()
        val waterEntities = bold(waterText, waterAsk)
        tap(CHAT_ID, "onb:amenity:waterMeter", messageId = 50L, text = waterText, entities = waterEntities)
        tap(CHAT_ID, "onb:amenity:waterWell", messageId = 50L, text = waterText, entities = waterEntities)
        var stored = assertNotNull(draft(20L))
        assertTrue(stored.waterMeter)
        assertTrue(stored.waterWell)

        val draftExists = sendText(CHAT_ID, "/ajouter")
        assertEquals(1, draftExists.size)
        val draftExistsText = "Brouillon en cours\n" +
            "Vous avez un brouillon en cours :\n\n" +
            "Location · Appartement · Yaoundé — Bastos (étape 4 sur 8).\n\n" +
            "Reprendre ou recommencer ? Recommencer efface ce brouillon."
        assertEquals(draftExistsText, draftExists.single().text)
        assertEquals(
            listOf(
                TelegramButton("Reprendre", callbackData = "onb:resume"),
                TelegramButton("Recommencer", callbackData = "onb:restart"),
            ),
            draftExists.single().buttons,
        )
        val draftExistsEntities = bold(draftExistsText, "Reprendre ou recommencer ? Recommencer efface ce brouillon.")
        val resumedText = OnboardingCopy.AMENITIES_META + "\n" +
            "Reprenons : Location · Appartement · Yaoundé — Bastos.\n" +
            waterAsk
        val resumed = tap(
            CHAT_ID,
            "onb:resume",
            messageId = 50L,
            text = draftExistsText,
            entities = draftExistsEntities,
        )
        verify(client).answerCallbackQuery("cb-1", "")
        assertEquals(1, resumed.size)
        assertPrompt(
            resumed,
            resumedText,
            amenityButtons(waterChoices, setOf("waterMeter", "waterWell")),
            bold(resumedText, waterAsk),
        )
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    "$draftExistsText\nRéponse : Reprendre",
                    emptyList(),
                    draftExistsEntities,
                ),
            ),
            editedMessages(),
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.AMENITIES_WATER, stored.step)
        assertTrue(stored.waterMeter)
        assertTrue(stored.waterWell)

        val refusedWater = sendText(CHAT_ID, "Compteur d'eau")
        val refusedWaterText = OnboardingCopy.AMENITIES_META + "\n" +
            OnboardingCopy.AMENITIES_INVALID + "\n" +
            waterAsk
        assertPrompt(
            refusedWater,
            refusedWaterText,
            amenityButtons(waterChoices, setOf("waterMeter", "waterWell")),
            bold(refusedWaterText, waterAsk),
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.AMENITIES_WATER, stored.step)
        assertTrue(stored.waterMeter)
        assertTrue(stored.waterWell)

        val electricity = tap(CHAT_ID, "onb:validate", messageId = 50L, text = waterText, entities = waterEntities)
        assertEquals(1, electricity.size)
        assertEquals(electricityText, electricity.single().text)
        val electricityEntities = bold(electricityText, electricityAsk)
        val ticked = tap(
            CHAT_ID,
            "onb:amenity:generatorSet",
            messageId = 50L,
            text = electricityText,
            entities = electricityEntities,
        )
        assertTrue(ticked.isEmpty())
        assertEquals(
            listOf(
                EditedMessage(
                    CHAT_ID,
                    50L,
                    electricityText,
                    amenityButtons(electricityChoices, setOf("generatorSet")),
                    electricityEntities,
                ),
            ),
            editedMessages(),
        )

        val refusedElectricity = sendText(CHAT_ID, "Groupe électrogène")
        val refusedElectricityText = OnboardingCopy.AMENITIES_META + "\n" +
            OnboardingCopy.AMENITIES_INVALID + "\n" +
            electricityAsk
        assertPrompt(
            refusedElectricity,
            refusedElectricityText,
            amenityButtons(electricityChoices, setOf("generatorSet")),
            bold(refusedElectricityText, electricityAsk),
        )
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.AMENITIES_ELECTRICITY, stored.step)
        assertTrue(stored.generatorSet)
        assertFalse(stored.electricityMeter)
        assertNoConversationCreation()

        val cancelled = sendText(CHAT_ID, "/annuler")
        assertEquals(1, cancelled.size)
        assertNull(draft(20L))

        inTenant(TENANT_ID) {
            draftDao.save(
                OnboardingDraftEntity(
                    agentId = 20,
                    step = OnboardingStep.RENT,
                    listingType = ListingType.RENTAL,
                    propertyCategory = PropertyCategory.RESIDENTIAL,
                    propertyType = PropertyType.APARTMENT,
                    cityId = 2370101,
                    neighborhoodId = 237010101,
                    rooms = "3",
                    bathrooms = 2,
                    area = 120,
                    createdAt = FIXED_DATE,
                    modifiedAt = FIXED_DATE,
                ),
            )
        }
        sendText(CHAT_ID, "150K FCFA")
        sendText(CHAT_ID, "2 mois")
        sendText(CHAT_ID, "1 mois")
        sendText(CHAT_ID, "12 mois")
        tap(CHAT_ID, "onb:availability:other")
        sendText(CHAT_ID, "15/01/2027")
        sendText(CHAT_ID, "Jean")
        sendText(CHAT_ID, "Dupont")
        sendText(CHAT_ID, "legacy@exemple.test")
        val photoPrompt = sendText(CHAT_ID, "6 90 00 00 43")
        assertEquals(
            OnboardingCopy.PHOTOS_META + "\n" + OnboardingCopy.PHOTOS_PROMPT,
            photoPrompt.single().text,
        )
        val legacyRecap = tap(CHAT_ID, "onb:skip")
        assertEquals(3, legacyRecap.size)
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
                "Prénom : Jean",
                "Nom : Dupont",
                "E-mail : legacy@exemple.test",
                "Numéro WhatsApp : +237 6 90 00 00 43",
                "Photos",
                "Photos : Aucune",
            ).joinToString("\n"),
            legacyRecap[1].text,
        )
        assertFalse(legacyRecap[1].text.contains("Meublé :"))
        assertFalse(legacyRecap[1].text.contains("Eau :"))
        assertFalse(legacyRecap[1].text.contains("Électricité :"))
        assertFalse(legacyRecap[1].text.contains("Accès :"))
        stored = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, stored.step)
        assertNull(stored.furnitureType)
        assertNoConversationCreation()
    }

    private fun toFurniture(): List<SentMessage> {
        sendText(CHAT_ID, "/ajouter")
        tap(CHAT_ID, "onb:transaction:RENTAL")
        tap(CHAT_ID, "onb:category:RESIDENTIAL")
        tap(CHAT_ID, "onb:type:APARTMENT")
        tap(CHAT_ID, "onb:city:2370101")
        tap(CHAT_ID, "onb:neighbourhood:237010101")
        tap(CHAT_ID, "onb:rooms:3")
        tap(CHAT_ID, "onb:bathrooms:2")
        return sendText(CHAT_ID, "120")
    }

    private fun toWater(): List<SentMessage> {
        toFurniture()
        return tap(CHAT_ID, "onb:skip")
    }

    private fun amenityButtons(
        choices: List<Pair<String, String>>,
        ticked: Set<String>,
        access: Boolean = false,
    ): List<TelegramButton> {
        val validate = !access && ticked.isNotEmpty()
        return choices.map { (key, label) ->
            TelegramButton(
                if (!access && key in ticked) "\u2713 $label" else label,
                callbackData = "onb:amenity:$key",
            )
        } + TelegramButton(
            if (validate) "Valider" else "Passer",
            callbackData = if (validate) "onb:validate" else "onb:skip",
        )
    }

    private fun bold(text: String, line: String): List<TelegramMessageEntity> =
        listOf(TelegramMessageEntity("bold", text.length - line.length, line.length))

    private fun assertPrompt(
        sent: List<SentMessage>,
        text: String,
        buttons: List<TelegramButton>,
        entities: List<TelegramMessageEntity>,
    ) {
        assertEquals(1, sent.size, "expected exactly one sent message: $sent")
        assertEquals(CHAT_ID, sent.single().chatId)
        assertEquals(text, sent.single().text)
        assertEquals(buttons, sent.single().buttons)
        assertEquals(entities, sent.single().entities)
    }
}
