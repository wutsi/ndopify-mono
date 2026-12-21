package com.wutsi.ndopify.onboarding.server.endpoint

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.onboarding.server.domain.OnboardingStep
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingFlowEndpoint.sql"])
class TelegramOnboardingConfirmFailureEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    @MockitoSpyBean
    private lateinit var listingService: ListingService

    @Test
    fun `AC7 and AC8 - a failed confirmation rolls back, keeps the draft and Réessayer creates once`() {
        walkToRecap()
        val draftBefore = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, draftBefore.step)

        var fail = true
        doAnswer { invocation ->
            if (fail) {
                fail = false
                throw IllegalStateException("listing creation failed")
            }
            invocation.callRealMethod()
        }.whenever(listingService).createForOnboarded(any(), anyOrNull())

        val attestationMessage = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"
        val failed = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = attestationMessage)
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, 51L, attestationMessage, emptyList(), emptyList())

        assertEquals(1, failed.size)
        assertEquals(
            "L'enregistrement a échoué. Rien n'a été créé ; vos réponses sont conservées. " +
                "Réessayez dans un instant.",
            failed.single().text,
        )
        assertEquals(
            listOf(
                TelegramButton("Réessayer", callbackData = "onb:confirm"),
                TelegramButton("Annuler", callbackData = "onb:cancel"),
            ),
            failed.single().buttons,
        )
        assertNoConversationCreation()
        assertEquals(0, countTable("T_MANDATE_NEIGHBORHOOD"))
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertSameDraft(draftBefore, draft(20L))

        val retry = tap(
            CHAT_ID,
            "onb:confirm",
            messageId = 52L,
            text = failed.single().text,
        )
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, 52L, failed.single().text, emptyList(), emptyList())

        val mandate = mandateDao.findAll().single()
        val mandateId = assertNotNull(mandate.id)
        assertEquals(
            "Mandat créé.\n" +
                "Appartement, Bastos · Location\n" +
                "Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon " +
                "jusqu'à sa soumission pour vérification.\n" +
                "Quand vous serez sur place, envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central.",
            retry.single().text,
        )
        assertEquals(
            listOf(
                TelegramButton("Voir le mandat", url = "https://npc.example/mandates/$mandateId"),
                TelegramButton("Ajouter un autre bien", callbackData = "onb:start"),
            ),
            retry.single().buttons,
        )
        assertEquals(ListingStatus.DRAFT, listingDao.findAll().single().status)
        assertEquals(1, countTable("T_MANDATE"))
        assertEquals(1, countTable("T_LISTING"))
        assertEquals(1, countTable("T_MANDATE_NEIGHBORHOOD"))
        assertEquals(INITIAL_PARTY_COUNT + 1, countTable("T_PARTY"))
        assertEquals(INITIAL_CUSTOMER_COUNT + 1, countTable("T_CUSTOMER"))
        assertEquals(0, countTable("T_ASSIGNMENT"))
        assertEquals(0, countTable("T_CONTRACT"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertNull(draft(20L))
        verify(listingService, times(2)).createForOnboarded(any(), anyOrNull())

        awaitAsyncTasks()
        assertFalse(smtp.waitForIncomingEmail(500, 1), "no e-mail must be sent on onboarding confirmation")
        assertEquals(0, smtp.receivedMessages.size)
    }

    @Test
    fun `AC6 and AC7 - a failed sale confirmation rolls back, keeps the sale draft and Réessayer creates once`() {
        walkToSaleRecap()
        val draftBefore = assertNotNull(draft(20L))
        assertEquals(OnboardingStep.RECAP, draftBefore.step)
        assertEquals(ListingType.SALE, draftBefore.listingType)
        assertEquals(45_000_000L, draftBefore.price)
        assertNull(draftBefore.securityDeposit)
        assertNull(draftBefore.advanceRent)
        assertNull(draftBefore.leaseTerm)
        assertNull(draftBefore.availableFrom)

        var fail = true
        doAnswer { invocation ->
            if (fail) {
                fail = false
                throw IllegalStateException("sale listing creation failed")
            }
            invocation.callRealMethod()
        }.whenever(listingService).createForOnboarded(any(), anyOrNull())

        val attestationMessage = "En appuyant sur Confirmer, vous attestez :\n$ATTESTATION"
        val failed = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = attestationMessage)
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, 51L, attestationMessage, emptyList(), emptyList())

        assertEquals(1, failed.size)
        assertEquals(
            "L'enregistrement a échoué. Rien n'a été créé ; vos réponses sont conservées. " +
                "Réessayez dans un instant.",
            failed.single().text,
        )
        assertEquals(
            listOf(
                TelegramButton("Réessayer", callbackData = "onb:confirm"),
                TelegramButton("Annuler", callbackData = "onb:cancel"),
            ),
            failed.single().buttons,
        )
        assertNoConversationCreation()
        assertEquals(0, countTable("T_MANDATE_NEIGHBORHOOD"))
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertSameDraft(draftBefore, draft(20L))

        val retry = tap(
            CHAT_ID,
            "onb:confirm",
            messageId = 52L,
            text = failed.single().text,
        )
        verify(client).answerCallbackQuery("cb-1", "")
        verify(client).editMessageText(CHAT_ID, 52L, failed.single().text, emptyList(), emptyList())

        val mandate = mandateDao.findAll().single()
        val mandateId = assertNotNull(mandate.id)
        assertEquals(ListingType.SALE, mandate.listingType)
        assertEquals(
            "Mandat créé.\n" +
                "Villa, maison, Bonapriso · Vente\n" +
                "Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon " +
                "jusqu'à sa soumission pour vérification.\n" +
                "Quand vous serez sur place, envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central.",
            retry.single().text,
        )
        assertEquals(
            listOf(
                TelegramButton("Voir le mandat", url = "https://npc.example/mandates/$mandateId"),
                TelegramButton("Ajouter un autre bien", callbackData = "onb:start"),
            ),
            retry.single().buttons,
        )
        val listing = listingDao.findAll().single()
        assertEquals(ListingStatus.DRAFT, listing.status)
        assertEquals(ListingType.SALE, listing.listingType)
        assertEquals(1, countTable("T_MANDATE"))
        assertEquals(1, countTable("T_LISTING"))
        assertEquals(1, countTable("T_MANDATE_NEIGHBORHOOD"))
        assertEquals(INITIAL_PARTY_COUNT + 1, countTable("T_PARTY"))
        assertEquals(INITIAL_CUSTOMER_COUNT + 1, countTable("T_CUSTOMER"))
        assertEquals(0, countTable("T_ASSIGNMENT"))
        assertEquals(0, countTable("T_CONTRACT"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertNull(draft(20L))
        verify(listingService, times(2)).createForOnboarded(any(), anyOrNull())

        awaitAsyncTasks()
        assertFalse(smtp.waitForIncomingEmail(500, 1), "no e-mail must be sent on onboarding confirmation")
        assertEquals(0, smtp.receivedMessages.size)
    }
}
