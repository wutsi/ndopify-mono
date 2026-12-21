package com.wutsi.ndopify.onboarding.server.endpoint

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.mockito.Mockito.verify
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingFlowEndpoint.sql"])
class TelegramOnboardingSaleConfirmEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    private val saleOwnerFirstName = "Mireille"
    private val saleOwnerLastName = "Ebongue"
    private val saleOwnerEmail = "mireille.ebongue@exemple.test"
    private val saleOwnerWhatsapp = "+237 6 90 00 01 17"
    private val saleOwnerWhatsappE164 = "+237690000117"

    @Test
    fun `AC6 and AC7 - confirming a sale creates the customer, active sale mandate and draft sale listing and hands off`() {
        val recap = walkToSaleRecap(
            CHAT_ID,
            ownerEmail = saleOwnerEmail,
            ownerFirstName = saleOwnerFirstName,
            ownerLastName = saleOwnerLastName,
            ownerWhatsapp = saleOwnerWhatsapp,
        )
        assertEquals(2, recap.size)
        assertTrue(recap[0].text.startsWith("Récapitulatif\n"))
        assertTrue(recap[0].text.contains("Transaction : Vente"))
        assertTrue(recap[0].text.contains("Prix de vente : 45M FCFA"))
        val recapDraft = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, recapDraft.step)
        assertEquals(ListingType.SALE, recapDraft.listingType)
        assertFalse(recapDraft.editing)
        assertNoConversationCreation()

        val attestationMessage = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"
        val handoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = attestationMessage)
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, 51L, attestationMessage, emptyList(), emptyList())

        assertEquals(1, handoff.size)
        assertEquals(CHAT_ID, handoff.single().chatId)

        val mandate = mandateDao.findAll().single()
        val mandateId = assertNotNull(mandate.id)
        val listing = listingDao.findAll().single()
        val party = assertNotNull(partyDao.findByEmail(saleOwnerEmail))
        val customer = assertNotNull(customerDao.findByParty(party))

        assertEquals(
            "Mandat créé.\n" +
                "Villa, maison, Bonapriso · Vente\n" +
                "Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon " +
                "jusqu'à sa soumission pour vérification.\n" +
                "Quand vous serez sur place, envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central.",
            handoff.single().text,
        )
        assertEquals(
            listOf(
                TelegramButton("Voir le mandat", url = "https://npc.example/mandates/$mandateId"),
                TelegramButton("Ajouter un autre bien", callbackData = "onb:start"),
            ),
            handoff.single().buttons,
        )
        assertTrue(handoff.single().text.contains("Quand vous serez sur place, envoyez /position"))

        val mandateWithNeighborhoods = assertNotNull(mandateDao.findWithNeighborhoodsById(mandateId))
        assertEquals(MandateStatus.APPROVED, mandate.status)
        assertEquals(MandateType.LISTING, mandate.mandateType)
        assertEquals(ListingType.SALE, mandate.listingType)
        assertEquals(20L, mandate.agentId)
        assertNull(mandate.contractId)
        assertEquals(customer.id, mandate.customerId)
        assertEquals(PropertyCategory.RESIDENTIAL, mandate.propertyCategory)
        assertEquals(PropertyType.HOUSE, mandate.propertyType)
        assertEquals(2370201L, mandate.cityId)
        assertEquals(listOf(237020103L), mandateWithNeighborhoods.neighborhoodIds)
        assertEquals("3", mandate.rooms)
        assertEquals(120, mandate.area)
        assertEquals(45_000_000L, mandate.price)
        assertEquals("XAF", mandate.currencyCode)
        assertEquals(PeriodicityType.NONE, mandate.pricePeriodicityType)
        assertNull(mandate.securityDeposit)
        assertNull(mandate.advanceRent)
        assertNull(mandate.leaseTerm)
        assertNull(mandate.availableFrom)
        assertEquals(ATTESTATION, mandate.attestationText)
        assertEquals(FIXED_DATE, mandate.attestedAt)
        assertEquals("TELEGRAM", mandate.attestationSource)
        assertEquals(FIXED_DATE, mandate.approvedAt)
        assertEquals(FIXED_DATE, mandate.createdAt)
        assertEquals(FIXED_DATE, mandate.modifiedAt)

        assertEquals(ListingStatus.DRAFT, listing.status)
        assertEquals(mandateId, listing.mandate.id)
        assertEquals(20L, listing.agent.id)
        assertEquals(PropertyCategory.RESIDENTIAL, listing.propertyCategory)
        assertEquals(ListingType.SALE, listing.listingType)
        assertEquals(2370201L, listing.cityId)
        assertEquals(237020103L, listing.neighborhoodId)
        assertEquals(PropertyType.HOUSE, listing.propertyType)
        assertEquals(3, listing.rooms)
        assertEquals(2, listing.bathrooms)
        assertEquals(120, listing.area)
        assertEquals(45_000_000L, listing.price)
        assertEquals("XAF", listing.currencyCode)
        assertEquals(PeriodicityType.NONE, listing.pricePeriodicityType)
        assertNull(listing.securityDeposit)
        assertNull(listing.advanceRent)
        assertNull(listing.leaseTerm)
        assertNull(listing.availableFrom)
        assertEquals(FIXED_DATE, listing.createdAt)
        assertEquals(FIXED_DATE, listing.modifiedAt)
        assertNull(listing.publishedAt)
        assertNull(listing.verifiedAt)

        assertEquals(saleOwnerFirstName, party.firstName)
        assertEquals(saleOwnerLastName, party.lastName)
        assertEquals(saleOwnerEmail, party.email)
        assertEquals(KycStatus.PENDING_VERIFICATION, party.kycStatus)
        assertEquals(party.id, customer.party.id)
        assertEquals(saleOwnerWhatsappE164, customer.whatsappNumber)

        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(INITIAL_PARTY_COUNT + 1, countTable("T_PARTY"))
        assertEquals(INITIAL_CUSTOMER_COUNT + 1, countTable("T_CUSTOMER"))
        assertEquals(1, countTable("T_MANDATE"))
        assertEquals(1, countTable("T_LISTING"))
        assertEquals(0, countTable("T_ASSIGNMENT"))
        assertEquals(0, countTable("T_CONTRACT"))
        assertEquals(0, assignmentDao.count())
        assertEquals(0, contractDao.count())

        awaitAsyncTasks()
        assertFalse(smtp.waitForIncomingEmail(500, 1), "no e-mail must be sent on onboarding confirmation")
        assertEquals(0, smtp.receivedMessages.size)

        val restarted = tap(CHAT_ID, "onb:start", messageId = 52L, text = handoff.single().text)
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, 52L, handoff.single().text, emptyList(), emptyList())
        assertEquals(2, restarted.size)
        assertEquals(
            "Ajouter un bien\n" +
                "Enregistrez le mandat d'un bien que vous gérez déjà pour un client. Votre client n'a rien à signer.\n\n" +
                "Vos réponses sont conservées 48 h ; envoyez /annuler pour effacer.",
            restarted[0].text,
        )
        assertTrue(restarted[0].buttons.isEmpty())
        assertEquals("Étape 1 sur 8 · Transaction\nLocation ou vente ?", restarted[1].text)
        assertEquals(
            listOf("Location", "Vente"),
            restarted[1].buttons.map { it.text },
        )
        assertEquals(
            listOf("onb:transaction:RENTAL", "onb:transaction:SALE"),
            restarted[1].buttons.map { it.callbackData },
        )

        val resetDraft = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.TRANSACTION, resetDraft.step)
        assertEquals(ListingType.RENTAL, resetDraft.listingType)
        assertFalse(resetDraft.changingTransaction)
        assertFalse(resetDraft.editing)
        assertNull(resetDraft.propertyCategory)
        assertNull(resetDraft.propertyType)
        assertNull(resetDraft.cityId)
        assertNull(resetDraft.neighborhoodId)
        assertNull(resetDraft.rooms)
        assertNull(resetDraft.bathrooms)
        assertNull(resetDraft.area)
        assertNull(resetDraft.price)
        assertNull(resetDraft.securityDeposit)
        assertNull(resetDraft.advanceRent)
        assertNull(resetDraft.leaseTerm)
        assertNull(resetDraft.availableFrom)
        assertNull(resetDraft.ownerFirstName)
        assertNull(resetDraft.ownerLastName)
        assertNull(resetDraft.ownerEmail)
        assertNull(resetDraft.ownerWhatsapp)
        assertEquals(FIXED_DATE, resetDraft.createdAt)
        assertEquals(FIXED_DATE, resetDraft.modifiedAt)
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(1, countTable("T_MANDATE"))
        assertEquals(1, countTable("T_LISTING"))
        assertEquals(INITIAL_PARTY_COUNT + 1, countTable("T_PARTY"))
        assertEquals(INITIAL_CUSTOMER_COUNT + 1, countTable("T_CUSTOMER"))
    }

    @Test
    fun `AC4 - confirming a commercial Immeuble entier sale stores COMMERCIAL and BUILDING on the mandate and draft listing`() {
        sendText(CHAT_ID, "/ajouter")
        tap(CHAT_ID, "onb:transaction:SALE")
        tap(CHAT_ID, "onb:category:COMMERCIAL")
        tap(CHAT_ID, "onb:type:BUILDING")
        tap(CHAT_ID, "onb:city-other")
        tap(CHAT_ID, "onb:city:2370201")
        tap(CHAT_ID, "onb:neighbourhood:237020103")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        sendText(CHAT_ID, "45 000 000")
        sendText(CHAT_ID, saleOwnerFirstName)
        sendText(CHAT_ID, saleOwnerLastName)
        sendText(CHAT_ID, saleOwnerEmail)
        sendText(CHAT_ID, saleOwnerWhatsapp)

        val recap = tap(CHAT_ID, "onb:skip")
        assertTrue(recap.any { it.text.contains("Type de bien : Immeuble entier") }, "recap must show the offer label")
        val handoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = "Récapitulatif")

        assertEquals(1, handoff.size)
        assertTrue(handoff.single().text.contains("Immeuble entier, Bonapriso · Vente"))
        val mandate = mandateDao.findAll().single()
        val listing = listingDao.findAll().single()
        assertEquals(PropertyCategory.COMMERCIAL, mandate.propertyCategory)
        assertEquals(PropertyType.BUILDING, mandate.propertyType)
        assertEquals(PropertyCategory.COMMERCIAL, listing.propertyCategory)
        assertEquals(PropertyType.BUILDING, listing.propertyType)
        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
    }

    @Test
    fun `AC7 - confirming a sale with an existing owner email reuses the customer and creates no duplicate party`() {
        val recap = walkToSaleRecap(
            CHAT_ID,
            ownerEmail = "  Owner.Existing@Exemple.TEST  ",
            ownerFirstName = saleOwnerFirstName,
            ownerLastName = saleOwnerLastName,
            ownerWhatsapp = saleOwnerWhatsapp,
        )
        assertEquals(2, recap.size)
        assertEquals(
            "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION",
            recap[1].text,
        )
        val recapDraft = assertNotNull(draft(20L))
        assertEquals("owner.existing@exemple.test", recapDraft.ownerEmail)
        assertEquals(OnboardingStep.RECAP, recapDraft.step)
        assertEquals(ListingType.SALE, recapDraft.listingType)

        val handoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = "Récapitulatif")

        val mandate = mandateDao.findAll().single()
        val mandateId = assertNotNull(mandate.id)
        val listing = listingDao.findAll().single()
        val existingParty = assertNotNull(partyDao.findByEmail("owner.existing@exemple.test"))
        val existingCustomer = customerDao.findById(30L).get()

        assertEquals(300L, existingParty.id)
        assertEquals("Propriétaire", existingParty.firstName)
        assertEquals("Existant", existingParty.lastName)
        assertEquals(300L, existingCustomer.party.id)
        assertNull(existingCustomer.whatsappNumber)
        assertEquals(30L, mandate.customerId)
        assertEquals(INITIAL_PARTY_COUNT, countTable("T_PARTY"))
        assertEquals(INITIAL_CUSTOMER_COUNT, countTable("T_CUSTOMER"))
        assertEquals(1, countTable("T_MANDATE"))
        assertEquals(1, countTable("T_LISTING"))
        assertEquals(0, countTable("T_ASSIGNMENT"))
        assertEquals(0, countTable("T_CONTRACT"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertNull(draft(20L))
        assertEquals(ListingStatus.DRAFT, listing.status)
        assertEquals(ListingType.SALE, listing.listingType)
        assertEquals(mandateId, listing.mandate.id)
        assertEquals(ListingType.SALE, mandate.listingType)
        assertEquals(
            "Mandat créé.\n" +
                "Villa, maison, Bonapriso · Vente\n" +
                "Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon " +
                "jusqu'à sa soumission pour vérification.\n" +
                "Quand vous serez sur place, envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central.",
            handoff.single().text,
        )
        assertEquals(
            listOf(
                TelegramButton("Voir le mandat", url = "https://npc.example/mandates/$mandateId"),
                TelegramButton("Ajouter un autre bien", callbackData = "onb:start"),
            ),
            handoff.single().buttons,
        )
        awaitAsyncTasks()
        assertFalse(smtp.waitForIncomingEmail(500, 1), "no e-mail must be sent on onboarding confirmation")
        assertEquals(0, smtp.receivedMessages.size)
    }

    @Test
    fun `AC7 - the confirmed mandate and its draft listing carry the answers`() {
        val recap = walkToSaleRecap(
            CHAT_ID,
            ownerEmail = saleOwnerEmail,
            ownerFirstName = saleOwnerFirstName,
            ownerLastName = saleOwnerLastName,
            ownerWhatsapp = saleOwnerWhatsapp,
            furnitureAction = "onb:furniture:FULLY_FURNISHED",
            waterKeys = listOf("dedicatedWaterMeter", "waterTank"),
            electricityKeys = listOf("dedicatedElectricityMeter", "solarPanel"),
            accessAction = "onb:amenity:trackAccessibleByCar",
        )
        assertEquals(2, recap.size)
        assertTrue(recap[0].text.contains("Meublé : Meublé"))
        assertTrue(recap[0].text.contains("Eau : Compteur d'eau individuel, Citerne"))
        assertTrue(recap[0].text.contains("Électricité : Compteur électrique individuel, Panneaux solaires"))
        assertTrue(recap[0].text.contains("Accès : Piste accessible en voiture"))
        assertNoConversationCreation()

        val attestationMessage = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"
        val handoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = attestationMessage)
        assertEquals(1, handoff.size)

        val mandate = mandateDao.findAll().single()
        val listing = listingDao.findAll().single()
        assertEquals(FurnitureType.FULLY_FURNISHED, mandate.furnitureType)
        assertTrue(mandate.dedicatedWaterMeter)
        assertTrue(mandate.waterTank)
        assertTrue(mandate.dedicatedElectricityMeter)
        assertTrue(mandate.solarPanel)
        assertTrue(mandate.trackAccessibleByCar)
        assertFalse(mandate.waterMeter)
        assertFalse(mandate.waterWell)
        assertFalse(mandate.electricityMeter)
        assertFalse(mandate.generatorSet)
        assertFalse(mandate.roadPaved)
        assertFalse(mandate.trackInaccessibleByCar)
        assertEquals(FurnitureType.FULLY_FURNISHED, listing.furnitureType)
        assertTrue(listing.dedicatedWaterMeter)
        assertTrue(listing.waterTank)
        assertTrue(listing.dedicatedElectricityMeter)
        assertTrue(listing.solarPanel)
        assertTrue(listing.trackAccessibleByCar)
        assertFalse(listing.waterMeter)
        assertFalse(listing.waterWell)
        assertFalse(listing.electricityMeter)
        assertFalse(listing.generatorSet)
        assertFalse(listing.roadPaved)
        assertFalse(listing.trackInaccessibleByCar)
        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
    }

    @Test
    fun `AC7 - skipping every furnishing and amenity question stores no furnishing and every amenity false`() {
        walkToSaleRecap()
        val attestationMessage = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"
        val handoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = attestationMessage)
        assertEquals(1, handoff.size)

        val mandate = mandateDao.findAll().single()
        val listing = listingDao.findAll().single()
        assertNull(mandate.furnitureType)
        assertFalse(mandate.waterMeter)
        assertFalse(mandate.dedicatedWaterMeter)
        assertFalse(mandate.waterTank)
        assertFalse(mandate.waterWell)
        assertFalse(mandate.electricityMeter)
        assertFalse(mandate.dedicatedElectricityMeter)
        assertFalse(mandate.generatorSet)
        assertFalse(mandate.solarPanel)
        assertFalse(mandate.roadPaved)
        assertFalse(mandate.trackAccessibleByCar)
        assertFalse(mandate.trackInaccessibleByCar)
        assertNull(listing.furnitureType)
        assertFalse(listing.waterMeter)
        assertFalse(listing.dedicatedWaterMeter)
        assertFalse(listing.waterTank)
        assertFalse(listing.waterWell)
        assertFalse(listing.electricityMeter)
        assertFalse(listing.dedicatedElectricityMeter)
        assertFalse(listing.generatorSet)
        assertFalse(listing.solarPanel)
        assertFalse(listing.roadPaved)
        assertFalse(listing.trackAccessibleByCar)
        assertFalse(listing.trackInaccessibleByCar)
        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
    }
}
