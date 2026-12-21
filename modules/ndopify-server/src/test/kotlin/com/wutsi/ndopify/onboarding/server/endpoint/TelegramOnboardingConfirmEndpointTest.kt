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
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingFlowEndpoint.sql"])
class TelegramOnboardingConfirmEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    @Test
    fun `AC8 - the Location path still creates its rental mandate and handoff after the transaction step`() {
        walkToRecap()

        assertNoConversationCreation()
        val recapDraft = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, recapDraft.step)
        assertFalse(recapDraft.editing)

        val attestationMessage = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"
        val handoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = attestationMessage)
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, 51L, attestationMessage, emptyList(), emptyList())

        assertEquals(1, handoff.size)
        assertEquals(CHAT_ID, handoff.single().chatId)

        val mandate = mandateDao.findAll().single()
        val mandateId = assertNotNull(mandate.id)
        val listing = listingDao.findAll().single()
        val party = assertNotNull(partyDao.findByEmail(OWNER_EMAIL))
        val customer = assertNotNull(customerDao.findByParty(party))

        assertEquals(
            "Mandat créé.\n" +
                "Appartement, Bastos · Location\n" +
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
        assertEquals(ListingType.RENTAL, mandate.listingType)
        assertEquals(20L, mandate.agentId)
        assertNull(mandate.contractId)
        assertEquals(customer.id, mandate.customerId)
        assertEquals(PropertyCategory.RESIDENTIAL, mandate.propertyCategory)
        assertEquals(PropertyType.APARTMENT, mandate.propertyType)
        assertEquals(2370101L, mandate.cityId)
        assertEquals(listOf(237010101L), mandateWithNeighborhoods.neighborhoodIds)
        assertEquals("3", mandate.rooms)
        assertEquals(120, mandate.area)
        assertEquals(150_000L, mandate.price)
        assertEquals("XAF", mandate.currencyCode)
        assertEquals(PeriodicityType.MONTHLY, mandate.pricePeriodicityType)
        assertEquals(2, mandate.securityDeposit)
        assertEquals(1, mandate.advanceRent)
        assertEquals(12, mandate.leaseTerm)
        assertEquals(LocalDate.of(2027, 1, 15), mandate.availableFrom)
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
        assertEquals(ListingType.RENTAL, listing.listingType)
        assertEquals(2370101L, listing.cityId)
        assertEquals(237010101L, listing.neighborhoodId)
        assertEquals(PropertyType.APARTMENT, listing.propertyType)
        assertEquals(3, listing.rooms)
        assertEquals(2, listing.bathrooms)
        assertEquals(120, listing.area)
        assertEquals(150_000L, listing.price)
        assertEquals("XAF", listing.currencyCode)
        assertEquals(PeriodicityType.MONTHLY, listing.pricePeriodicityType)
        assertEquals(2, listing.securityDeposit)
        assertEquals(1, listing.advanceRent)
        assertEquals(12, listing.leaseTerm)
        assertEquals(LocalDate.of(2027, 1, 15), listing.availableFrom)
        assertEquals(FIXED_DATE, listing.createdAt)
        assertEquals(FIXED_DATE, listing.modifiedAt)
        assertNull(listing.publishedAt)
        assertNull(listing.verifiedAt)

        assertEquals(OWNER_FIRST_NAME, party.firstName)
        assertEquals(OWNER_LAST_NAME, party.lastName)
        assertEquals(OWNER_EMAIL, party.email)
        assertEquals(KycStatus.PENDING_VERIFICATION, party.kycStatus)
        assertEquals(party.id, customer.party.id)
        assertEquals(OWNER_WHATSAPP_E164, customer.whatsappNumber)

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
            listOf(
                "onb:transaction:RENTAL",
                "onb:transaction:SALE",
            ),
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
    fun `AC4 - confirming a commercial Bureau rental stores COMMERCIAL and OFFICE on the mandate and draft listing`() {
        sendText(CHAT_ID, "/ajouter")
        tap(CHAT_ID, "onb:transaction:RENTAL")
        tap(CHAT_ID, "onb:category:COMMERCIAL")
        tap(CHAT_ID, "onb:type:OFFICE")
        tap(CHAT_ID, "onb:city:2370101")
        tap(CHAT_ID, "onb:neighbourhood:237010101")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        tap(CHAT_ID, "onb:skip")
        sendText(CHAT_ID, "150K FCFA")
        sendText(CHAT_ID, "2 mois")
        sendText(CHAT_ID, "1 mois")
        sendText(CHAT_ID, "12 mois")
        tap(CHAT_ID, "onb:availability:other")
        sendText(CHAT_ID, "15/01/2027")
        sendText(CHAT_ID, OWNER_FIRST_NAME)
        sendText(CHAT_ID, OWNER_LAST_NAME)
        sendText(CHAT_ID, OWNER_EMAIL)
        sendText(CHAT_ID, OWNER_WHATSAPP)

        val recap = tap(CHAT_ID, "onb:skip")
        assertTrue(recap.any { it.text.contains("Type de bien : Bureau") }, "recap must show the offer label")
        val handoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = "Récapitulatif")

        assertEquals(1, handoff.size)
        assertTrue(handoff.single().text.contains("Bureau, Bastos · Location"))
        val mandate = mandateDao.findAll().single()
        val listing = listingDao.findAll().single()
        assertEquals(PropertyCategory.COMMERCIAL, mandate.propertyCategory)
        assertEquals(PropertyType.OFFICE, mandate.propertyType)
        assertEquals(PropertyCategory.COMMERCIAL, listing.propertyCategory)
        assertEquals(PropertyType.OFFICE, listing.propertyType)
        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
    }

    @Test
    fun `AC6 - 5 et + rooms are stored on the mandate and map to 5 rooms on the draft listing`() {
        sendText(CHAT_ID, "/ajouter")
        tap(CHAT_ID, "onb:transaction:RENTAL")
        tap(CHAT_ID, "onb:category:RESIDENTIAL")
        tap(CHAT_ID, "onb:type:APARTMENT")
        tap(CHAT_ID, "onb:city:2370101")
        tap(CHAT_ID, "onb:neighbourhood:237010101")
        tap(CHAT_ID, "onb:rooms:5+")
        tap(CHAT_ID, "onb:bathrooms:4")
        sendText(CHAT_ID, "130")
        repeat(4) { tap(CHAT_ID, "onb:skip") }
        sendText(CHAT_ID, "150K FCFA")
        sendText(CHAT_ID, "2 mois")
        sendText(CHAT_ID, "1 mois")
        sendText(CHAT_ID, "12 mois")
        tap(CHAT_ID, "onb:availability:other")
        sendText(CHAT_ID, "15/01/2027")
        sendText(CHAT_ID, OWNER_FIRST_NAME)
        sendText(CHAT_ID, OWNER_LAST_NAME)
        sendText(CHAT_ID, OWNER_EMAIL)
        sendText(CHAT_ID, OWNER_WHATSAPP)

        val recap = tap(CHAT_ID, "onb:skip")
        assertTrue(recap.any { it.text.contains("Pièces : 5 et +") }, "recap must show the 5 et + label")
        assertFalse(recap.any { it.text.contains("Pièces : 5+") }, "recap must not show the stored 5+ value")
        tap(CHAT_ID, "onb:confirm", messageId = 51L, text = "Récapitulatif")

        val mandate = mandateDao.findAll().single()
        val listing = listingDao.findAll().single()
        assertEquals("5+", mandate.rooms)
        assertEquals(130, mandate.area)
        assertEquals(5, listing.rooms)
        assertEquals(4, listing.bathrooms)
        assertEquals(130, listing.area)
        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
    }

    @Test
    fun `AC4 - skipping all key facts creates the mandate and draft listing without rooms, bathrooms or area`() {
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
        sendText(CHAT_ID, "2 mois")
        sendText(CHAT_ID, "1 mois")
        sendText(CHAT_ID, "12 mois")
        tap(CHAT_ID, "onb:availability:other")
        sendText(CHAT_ID, "15/01/2027")
        sendText(CHAT_ID, OWNER_FIRST_NAME)
        sendText(CHAT_ID, OWNER_LAST_NAME)
        sendText(CHAT_ID, OWNER_EMAIL)
        sendText(CHAT_ID, OWNER_WHATSAPP)

        val recap = tap(CHAT_ID, "onb:skip")
        assertTrue(recap.any { it.text.contains("Informations clés : Non renseignées") })
        assertTrue(recap.any { it.text.contains("Équipements : Non renseignés") })
        assertFalse(recap.any { it.text.contains("Pièces :") })
        assertFalse(recap.any { it.text.contains("Salles de bain :") })
        assertFalse(recap.any { it.text.contains("Surface :") })
        tap(CHAT_ID, "onb:confirm", messageId = 51L, text = "Récapitulatif")

        val mandate = mandateDao.findAll().single()
        val listing = listingDao.findAll().single()
        assertNull(mandate.rooms)
        assertNull(mandate.area)
        assertNull(listing.rooms)
        assertNull(listing.bathrooms)
        assertNull(listing.area)
        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
    }

    @Test
    fun `AC1 - an agent whose KYC is no longer verified is refused on continue and confirm and nothing is created`() {
        walkToRecap()
        val draftBefore = assertNotNull(draft(20L))
        jdbc.update("UPDATE T_PARTY SET kyc_status = 'PENDING_VERIFICATION' WHERE id = 200")

        val unverifiedText = "Votre compte agent doit être vérifié pour ajouter un bien.\n" +
            "Complétez votre vérification d'identité dans Partner Central, puis revenez dans cette conversation."
        val unverifiedButtons = listOf(TelegramButton("Vérifier mon identité", url = "https://npc.example/kyc"))

        val continued = sendText(CHAT_ID, "3 mois")
        assertEquals(1, continued.size)
        assertEquals(unverifiedText, continued.single().text)
        assertEquals(unverifiedButtons, continued.single().buttons)
        assertSameDraft(draftBefore, draft(20L))

        val confirmation = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = "Récapitulatif")
        verify(client).answerCallbackQuery("cb-1", "")
        assertEquals(1, confirmation.size)
        assertEquals(unverifiedText, confirmation.single().text)
        assertEquals(unverifiedButtons, confirmation.single().buttons)
        assertSameDraft(draftBefore, draft(20L))
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertNoConversationCreation()
    }

    @Test
    fun `AC7 - confirming with an existing owner email reuses the customer and creates no duplicate party`() {
        walkToRecap(ownerEmail = "  Owner.Existing@Exemple.TEST  ")

        val recapDraft = assertNotNull(draft(20L))
        assertEquals("owner.existing@exemple.test", recapDraft.ownerEmail)
        assertEquals(OnboardingStep.RECAP, recapDraft.step)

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
        assertEquals(mandateId, listing.mandate.id)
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
        walkToRecap(
            furnitureAction = "onb:furniture:UNFURNISHED",
            waterKeys = listOf("waterMeter", "waterWell"),
            electricityKeys = listOf("electricityMeter", "generatorSet"),
            accessAction = "onb:amenity:roadPaved",
        )
        assertNoConversationCreation()
        val recapDraft = assertNotNull(draft(20L))
        assertEquals(FurnitureType.UNFURNISHED, recapDraft.furnitureType)
        assertTrue(recapDraft.waterMeter)
        assertTrue(recapDraft.waterWell)
        assertTrue(recapDraft.electricityMeter)
        assertTrue(recapDraft.generatorSet)
        assertTrue(recapDraft.roadPaved)

        val attestationMessage = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"
        val handoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = attestationMessage)
        assertEquals(1, handoff.size)

        val mandate = mandateDao.findAll().single()
        val listing = listingDao.findAll().single()
        assertEquals(FurnitureType.UNFURNISHED, mandate.furnitureType)
        assertTrue(mandate.waterMeter)
        assertTrue(mandate.waterWell)
        assertTrue(mandate.electricityMeter)
        assertTrue(mandate.generatorSet)
        assertTrue(mandate.roadPaved)
        assertFalse(mandate.dedicatedWaterMeter)
        assertFalse(mandate.waterTank)
        assertFalse(mandate.dedicatedElectricityMeter)
        assertFalse(mandate.solarPanel)
        assertFalse(mandate.trackAccessibleByCar)
        assertFalse(mandate.trackInaccessibleByCar)
        assertEquals(FurnitureType.UNFURNISHED, listing.furnitureType)
        assertTrue(listing.waterMeter)
        assertTrue(listing.waterWell)
        assertTrue(listing.electricityMeter)
        assertTrue(listing.generatorSet)
        assertTrue(listing.roadPaved)
        assertFalse(listing.dedicatedWaterMeter)
        assertFalse(listing.waterTank)
        assertFalse(listing.dedicatedElectricityMeter)
        assertFalse(listing.solarPanel)
        assertFalse(listing.trackAccessibleByCar)
        assertFalse(listing.trackInaccessibleByCar)
        assertNull(draft(20L))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
    }

    @Test
    fun `AC7 - skipping every furnishing and amenity question stores no furnishing and every amenity false`() {
        walkToRecap()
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
