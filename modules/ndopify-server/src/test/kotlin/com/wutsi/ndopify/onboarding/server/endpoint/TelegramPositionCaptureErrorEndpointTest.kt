package com.wutsi.ndopify.onboarding.server.endpoint

import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingPositionEndpoint.sql"])
class TelegramPositionCaptureErrorEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    companion object {
        private const val ETIENNE_IDENTITY =
            "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        private const val LAT = 3.8925
        private const val LONG = 11.5114
    }

    @MockitoSpyBean
    private lateinit var listingService: ListingService

    private fun capturerButton() =
        TelegramButton(OnboardingCopy.CAPTURER_POSITION, callbackData = "onb:${OnboardingActions.POSITION}")

    @Test
    fun `AC7 - an unselected pin attaches to nothing and returns the explanation and chooser button`() {
        val sent = sendLocation(CHAT_ID, LAT, LONG)

        assertEquals(1, sent.size)
        assertEquals(OnboardingCopy.POSITION_UNSOLICITED, sent.single().text)
        assertEquals(listOf(capturerButton()), sent.single().buttons)
        assertEquals(0, countTable("T_POSITION_SELECTION"))
        assertNull(listing(1001)!!.latitude)
        assertNull(listing(1002)!!.latitude)
        assertEquals(4.0471, listing(1003)!!.latitude)
        assertEquals(7, countTable("T_LISTING"))
        assertEquals(7, countTable("T_MANDATE"))
        assertEquals(6, countTable("T_CUSTOMER"))
        assertEquals(14, countTable("T_PARTY"))
    }

    @Test
    fun `AC7 - a save failure keeps the selection, returns save-failed with Annuler, and a retry saves once`() {
        tap(CHAT_ID, "onb:position-listing:1001")
        val selection = assertNotNull(positionSelection())
        var fail = true
        doAnswer { invocation ->
            if (fail) {
                fail = false
                throw IllegalStateException("listing update failed")
            }
            invocation.callRealMethod()
        }.whenever(listingService).updatePositionForAgent(1001L, 20L, LAT, LONG)

        val failed = sendLocation(CHAT_ID, LAT, LONG)

        assertEquals(1, failed.size)
        assertEquals(OnboardingCopy.POSITION_SAVE_FAILED, failed.single().text)
        assertEquals(
            listOf(TelegramButton("Annuler", callbackData = "onb:position-cancel")),
            failed.single().buttons,
        )
        val stillSelected = assertNotNull(positionSelection())
        assertEquals(selection.id, stillSelected.id)
        assertEquals(1001L, stillSelected.listingId)
        assertEquals(FIXED_DATE, stillSelected.modifiedAt)
        assertNull(listing(1001)!!.latitude)
        assertNull(listing(1001)!!.longitude)
        assertEquals(ListingStatus.DRAFT, listing(1001)!!.status)

        val retried = sendLocation(CHAT_ID, LAT, LONG)

        assertEquals(1, retried.size)
        assertEquals("Position du bien enregistrée pour $ETIENNE_IDENTITY.", retried.single().text)
        assertTrue(retried.single().buttons.isEmpty())
        assertNull(positionSelection())
        assertEquals(LAT, listing(1001)!!.latitude)
        assertEquals(LONG, listing(1001)!!.longitude)
        verify(listingService, times(2)).updatePositionForAgent(1001L, 20L, LAT, LONG)
    }

    @Test
    fun `AC8 - annuler in a group or unlinked chat follows the onboarding guidance, with no selection or draft changes`() {
        sendText(CHAT_ID, "/ajouter")
        tap(CHAT_ID, "onb:position-listing:1001")
        val draftBefore = assertNotNull(draft(20L))
        val selectionBefore = assertNotNull(positionSelection())

        val group = sendText(CHAT_ID, "/annuler", type = "group")
        assertEquals(1, group.size)
        assertEquals(
            "Ajouter un bien se fait en conversation privée avec le bot. " +
                "Ouvrez une discussion privée pour continuer.",
            group.single().text,
        )
        assertEquals(
            listOf(TelegramButton("Ouvrir la discussion privée", url = "https://t.me/qa-bot")),
            group.single().buttons,
        )

        val unlinked = sendText(9999L, "/annuler")
        assertEquals(1, unlinked.size)
        assertTrue(unlinked.single().text.startsWith("Ajouter un bien est réservé aux comptes agents liés à Ndopify."))
        assertTrue(unlinked.single().buttons.isEmpty())

        assertSameDraft(draftBefore, draft(20L))
        assertEquals(selectionBefore, positionSelection())
        assertEquals(1, countTable("T_ONBOARDING_DRAFT"))
        assertEquals(1, countTable("T_POSITION_SELECTION"))
        assertNull(listing(1001)!!.latitude)
    }

    @Test
    fun `AC12 - a listing that left DRAFT after selection is not written, the selection clears and the expired copy is sent`() {
        tap(CHAT_ID, "onb:position-listing:1001")
        inTenant(TENANT_ID) {
            val listing = listingDao.findById(1001L).orElseThrow()
            listingDao.save(listing.copy(status = ListingStatus.PUBLISHED))
        }
        assertEquals(ListingStatus.PUBLISHED, listing(1001)!!.status)

        val sent = sendLocation(CHAT_ID, LAT, LONG)

        assertEquals(1, sent.size)
        assertEquals(OnboardingCopy.POSITION_EXPIRED, sent.single().text)
        assertEquals(listOf(capturerButton()), sent.single().buttons)
        assertNull(positionSelection())
        val refused = assertNotNull(listing(1001))
        assertEquals(ListingStatus.PUBLISHED, refused.status)
        assertNull(refused.latitude)
        assertNull(refused.longitude)
        assertEquals(7, countTable("T_LISTING"))
        assertEquals(7, countTable("T_MANDATE"))
        assertEquals(0, countTable("T_ASSIGNMENT"))
        assertEquals(0, countTable("T_CONTRACT"))
    }
}
