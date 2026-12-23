package com.wutsi.ndopify.onboarding.server.endpoint

import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import org.springframework.test.context.jdbc.Sql
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/onboarding/OnboardingPositionEndpoint.sql"])
class TelegramPositionCaptureEndpointTest : AbstractTelegramOnboardingEndpointTest() {
    companion object {
        private const val ETIENNE_IDENTITY =
            "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois"
        private const val CHANTAL_IDENTITY =
            "Appartement, Bastos · mandat n° 208 · Chantal Mbarga · 175K FCFA / mois"
        private const val MIREILLE_IDENTITY =
            "Villa, maison, Bonapriso · mandat n° 197 · Mireille Ebongue · 45M FCFA"
        private const val SOLE_IDENTITY =
            "Studio, Bastos · mandat n° 210 · Propriétaire Unique · 90K FCFA / mois"
        private const val TENANT2_IDENTITY =
            "Appartement, Bastos · mandat n° 900 · Client Autre · 200K FCFA / mois"
        private const val ETIENNE_CHOICE = "🔑 n° 203 · 150K · Étienne · Bastos"
        private const val CHANTAL_CHOICE = "🔑 n° 208 · 175K · Chantal · Bastos"
        private const val MIREILLE_CHOICE = "🔑 n° 197 · 45M · Mireille · Bonapriso"
        private const val SOLE_CHOICE = "🔑 n° 210 · 90K · Propriétaire · Bastos"
        private const val LAT = 3.8925
        private const val LONG = 11.5114
        private const val OUT_LAT = 3.8480
        private const val OUT_LONG = 11.4990
        private const val TTL_MS = 48L * 3_600_000L
    }

    private fun chooser() = "Capturer la position d'un bien\n\nChoisissez le bien parmi tous vos biens en brouillon :"

    private fun pinRequest(identity: String, hasPosition: Boolean): String =
        "Envoyer la position du bien\n\n$identity (${OnboardingCopy.positionStatus(hasPosition)}).\n\n" +
            if (hasPosition) OnboardingCopy.POSITION_REPLACE_REQUEST else OnboardingCopy.POSITION_PIN_REQUEST

    private fun cancelButton() = TelegramButton("Annuler", callbackData = "onb:position-cancel")

    private fun capturerButton() =
        TelegramButton(OnboardingCopy.CAPTURER_POSITION, callbackData = "onb:${com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions.POSITION}")

    private fun assertNoListingPositionChanged() {
        assertNull(listing(1001)!!.latitude)
        assertNull(listing(1001)!!.longitude)
        assertNull(listing(1002)!!.latitude)
        assertNull(listing(1002)!!.longitude)
        assertEquals(4.0471, listing(1003)!!.latitude)
        assertEquals(9.7032, listing(1003)!!.longitude)
        assertNull(listing(1004)!!.latitude)
        assertNull(listing(1005)!!.latitude)
        assertNull(listing(1006)!!.latitude)
        assertNull(listing(900, 2L)!!.latitude)
    }

    @Test
    fun `AC1 - position from a linked verified agent lists drafts, unlinked, unverified and group chats get their guidance and change nothing`() {
        val sent = sendText(CHAT_ID, "/position")

        assertEquals(1, sent.size)
        assertEquals(chooser(), sent.single().text)
        assertEquals(
            listOf(
                "onb:position-listing:1001",
                "onb:position-listing:1002",
                "onb:position-listing:1003",
                "onb:position-cancel",
            ),
            sent.single().buttons.map { it.callbackData },
        )
        assertEquals(0, countTable("T_POSITION_SELECTION"))
        assertEquals(0, countTable("T_ONBOARDING_DRAFT"))
        assertNoListingPositionChanged()

        val unlinked = sendText(9999L, "/position")
        assertEquals(1, unlinked.size)
        assertEquals(
            "Ajouter un bien est réservé aux comptes agents liés à Ndopify.\n" +
                "Pour lier ce compte :\n" +
                "1. Dans votre espace agent, ouvrez la page Telegram et demandez votre lien.\n" +
                "2. Ouvrez le lien reçu par e-mail depuis l'appareil où Telegram est installé.\n" +
                "3. Appuyez sur Démarrer.",
            unlinked.single().text,
        )
        assertTrue(unlinked.single().buttons.isEmpty())

        val unverified = sendText(UNVERIFIED_CHAT_ID, "/position")
        assertEquals(1, unverified.size)
        assertEquals(
            "Votre compte agent doit être vérifié pour ajouter un bien.\n" +
                "Complétez votre vérification d'identité dans Partner Central, puis revenez dans cette conversation.",
            unverified.single().text,
        )
        assertEquals(
            listOf(TelegramButton("Vérifier mon identité", url = "https://npc.example/kyc")),
            unverified.single().buttons,
        )

        val group = sendText(CHAT_ID, "/position", type = "group")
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

        assertEquals(0, countTable("T_POSITION_SELECTION"))
        assertNull(draft(20L))
        assertNull(positionSelection())
        assertNoListingPositionChanged()
    }

    @Test
    fun `AC2 - all the agent's draft listings are listed with exact labels including a positioned listing and similar bastos apartments, excluding non-draft and foreign listings`() {
        val sent = sendText(CHAT_ID, "/position")

        assertEquals(1, sent.size)
        assertEquals(chooser(), sent.single().text)
        assertEquals(
            listOf(
                ETIENNE_CHOICE,
                CHANTAL_CHOICE,
                MIREILLE_CHOICE,
                "Annuler",
            ),
            sent.single().buttons.map { it.text },
        )
        assertEquals(
            listOf(
                "onb:position-listing:1001",
                "onb:position-listing:1002",
                "onb:position-listing:1003",
                "onb:position-cancel",
            ),
            sent.single().buttons.map { it.callbackData },
        )
        val labels = sent.single().buttons.joinToString("\n") { it.text }
        for (excluded in listOf("1004", "1005", "900", "140K", "120K", "200K")) {
            assertFalse(labels.contains(excluded), "excluded listing must not be offered: $labels")
        }
        assertEquals(0, countTable("T_POSITION_SELECTION"))
        assertNoListingPositionChanged()
    }

    @Test
    fun `AC5 - a sole draft is offered directly and no draft gives the Partner Central fallback with a button only when the tenant has a URL`() {
        val sole = sendText(1002L, "/position")
        assertEquals(1, sole.size)
        assertEquals(
            "Capturer la position d'un bien\n\nChoisissez le bien :\n\n" +
                "Un seul bien en brouillon — $SOLE_IDENTITY (position non enregistrée).",
            sole.single().text,
        )
        assertEquals(
            listOf(
                SOLE_CHOICE,
                "Annuler",
            ),
            sole.single().buttons.map { it.text },
        )
        assertEquals(
            listOf("onb:position-listing:1006", "onb:position-cancel"),
            sole.single().buttons.map { it.callbackData },
        )
        assertNull(listing(1006)!!.latitude)

        val emptyTenant1 = sendText(1003L, "/position")
        assertEquals(1, emptyTenant1.size)
        assertEquals(OnboardingCopy.POSITION_EMPTY, emptyTenant1.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listing/position")),
            emptyTenant1.single().buttons,
        )

        val emptyTenant2 = sendText(2002L, "/position")
        assertEquals(1, emptyTenant2.size)
        assertEquals(OnboardingCopy.POSITION_EMPTY, emptyTenant2.single().text)
        assertTrue(emptyTenant2.single().buttons.isEmpty())

        assertEquals(0, countTable("T_POSITION_SELECTION"))
        assertNoListingPositionChanged()
    }

    @Test
    fun `AC4 - tapping a listing saves the selection and sends the pin request or replacement warning, forged, foreign or non-draft choices select nothing`() {
        val first = tap(CHAT_ID, "onb:position-listing:1001")

        assertEquals(1, first.size)
        assertEquals(pinRequest(ETIENNE_IDENTITY, hasPosition = false), first.single().text)
        assertEquals(listOf(cancelButton()), first.single().buttons)
        val selection = assertNotNull(positionSelection())
        assertEquals(20L, selection.agentId)
        assertEquals(1001L, selection.listingId)
        assertEquals(TENANT_ID, selection.tenantId)
        assertNull(listing(1001)!!.latitude)

        val replaced = tap(CHAT_ID, "onb:position-listing:1003")
        assertEquals(1, replaced.size)
        assertEquals(pinRequest(MIREILLE_IDENTITY, hasPosition = true), replaced.single().text)
        assertEquals(listOf(cancelButton()), replaced.single().buttons)
        val reselected = assertNotNull(positionSelection())
        assertEquals(selection.id, reselected.id)
        assertEquals(1003L, reselected.listingId)
        assertEquals(1, countTable("T_POSITION_SELECTION"))
        assertNoListingPositionChanged()

        for (forged in listOf(
            "onb:position-listing:1004",
            "onb:position-listing:1005",
            "onb:position-listing:900",
            "onb:position-listing:999999",
            "onb:position-listing:abc",
        )) {
            val reply = tap(CHAT_ID, forged)
            assertTrue(reply.isEmpty(), "forged action $forged must send nothing")
        }
        assertEquals(1003L, positionSelection()!!.listingId)
        assertEquals(1, countTable("T_POSITION_SELECTION"))
        assertNoListingPositionChanged()
    }

    @Test
    fun `AC5 - sending a location pin saves the selected listing coordinates, clears the selection and sends the saved or replaced confirmation, a second pin replaces again`() {
        tap(CHAT_ID, "onb:position-listing:1001")
        val saved = sendLocation(CHAT_ID, LAT, LONG)

        assertEquals(1, saved.size)
        assertEquals("Position du bien enregistrée pour $ETIENNE_IDENTITY.", saved.single().text)
        assertTrue(saved.single().buttons.isEmpty())
        assertNull(positionSelection())
        val positioned = assertNotNull(listing(1001))
        assertEquals(LAT, positioned.latitude)
        assertEquals(LONG, positioned.longitude)
        assertEquals(ListingStatus.DRAFT, positioned.status)
        assertEquals(FIXED_DATE, positioned.modifiedAt)
        assertEquals(150_000L, positioned.price)
        assertEquals(203L, positioned.mandate.id)
        assertNull(listing(1002)!!.latitude)
        assertEquals(4.0471, listing(1003)!!.latitude)
        assertEquals(7, countTable("T_LISTING"))
        assertEquals(7, countTable("T_MANDATE"))
        assertEquals(6, countTable("T_CUSTOMER"))
        assertEquals(14, countTable("T_PARTY"))
        assertEquals(0, countTable("T_ASSIGNMENT"))
        assertEquals(0, countTable("T_CONTRACT"))

        val secondRequest = tap(CHAT_ID, "onb:position-listing:1001")
        assertEquals(1, secondRequest.size)
        assertEquals(pinRequest(ETIENNE_IDENTITY, hasPosition = true), secondRequest.single().text)
        val replaced = sendLocation(CHAT_ID, 3.8930, 11.5120)
        assertEquals(1, replaced.size)
        assertEquals("Position du bien remplacée pour $ETIENNE_IDENTITY.", replaced.single().text)
        assertNull(positionSelection())
        assertEquals(3.8930, listing(1001)!!.latitude)
        assertEquals(11.5120, listing(1001)!!.longitude)

        tap(CHAT_ID, "onb:position-listing:1003")
        val replacedHouse = sendLocation(CHAT_ID, 4.0480, 9.7040)
        assertEquals(1, replacedHouse.size)
        assertEquals("Position du bien remplacée pour $MIREILLE_IDENTITY.", replacedHouse.single().text)
        assertNull(positionSelection())
        assertEquals(4.0480, listing(1003)!!.latitude)
        assertEquals(9.7040, listing(1003)!!.longitude)
        assertEquals(ListingStatus.DRAFT, listing(1003)!!.status)

        awaitAsyncTasks()
        assertFalse(smtp.waitForIncomingEmail(500, 1), "no e-mail must be sent on a position capture")
        assertEquals(0, smtp.receivedMessages.size)
    }

    @Test
    fun `AC6 - an outside-neighbourhood pin is stored as sent with the outside notice and an inside pin has no notice`() {
        tap(CHAT_ID, "onb:position-listing:1001")
        val outside = sendLocation(CHAT_ID, OUT_LAT, OUT_LONG)

        assertEquals(1, outside.size)
        assertEquals(
            "Position du bien enregistrée pour $ETIENNE_IDENTITY.\n\n" +
                "La position est hors du quartier : elle est enregistrée telle quelle et signalée à la vérification.",
            outside.single().text,
        )
        assertTrue(outside.single().buttons.isEmpty())
        assertNull(positionSelection())
        val stored = assertNotNull(listing(1001))
        assertEquals(OUT_LAT, stored.latitude)
        assertEquals(OUT_LONG, stored.longitude)
        assertEquals(ListingStatus.DRAFT, stored.status)

        tap(CHAT_ID, "onb:position-listing:1002")
        val inside = sendLocation(CHAT_ID, LAT, LONG)

        assertEquals(1, inside.size)
        assertEquals("Position du bien enregistrée pour $CHANTAL_IDENTITY.", inside.single().text)
        assertFalse(inside.single().text.contains(OnboardingCopy.POSITION_OUTSIDE))
        assertNull(positionSelection())
        assertEquals(LAT, listing(1002)!!.latitude)
        assertEquals(LONG, listing(1002)!!.longitude)
    }

    @Test
    fun `AC8 - annuler, Annuler and an expired selection clear the selection with the cancelled or expired copy, a selection within the configured window saves, the system-wide window applies to both tenant 1 and tenant 2`() {
        // /cancel clears the selection without modifying the listing
        tap(CHAT_ID, "onb:position-listing:1001")
        val commandCancelled = sendText(CHAT_ID, "/cancel")
        assertEquals(1, commandCancelled.size)
        assertEquals(OnboardingCopy.POSITION_CANCELLED, commandCancelled.single().text)
        assertEquals(listOf(capturerButton()), commandCancelled.single().buttons)
        assertNull(positionSelection())
        assertNull(listing(1001)!!.latitude)

        // The unlisted /annuler alias clears it the same way
        tap(CHAT_ID, "onb:position-listing:1001")
        val aliasCancelled = sendText(CHAT_ID, "/annuler")
        assertEquals(1, aliasCancelled.size)
        assertEquals(OnboardingCopy.POSITION_CANCELLED, aliasCancelled.single().text)
        assertEquals(listOf(capturerButton()), aliasCancelled.single().buttons)
        assertNull(positionSelection())
        assertNull(listing(1001)!!.latitude)

        // Annuler clears the selection without modifying the listing
        tap(CHAT_ID, "onb:position-listing:1002")
        val buttonCancelled = tap(CHAT_ID, "onb:position-cancel")
        assertEquals(1, buttonCancelled.size)
        assertEquals(OnboardingCopy.POSITION_CANCELLED, buttonCancelled.single().text)
        assertEquals(listOf(capturerButton()), buttonCancelled.single().buttons)
        assertNull(positionSelection())
        assertNull(listing(1002)!!.latitude)

        // /cancel clears both an active selection and an active onboarding draft, selection message first
        sendText(CHAT_ID, "/add")
        tap(CHAT_ID, "onb:position-listing:1001")
        val both = sendText(CHAT_ID, "/cancel")
        assertEquals(2, both.size)
        assertEquals(OnboardingCopy.POSITION_CANCELLED, both[0].text)
        assertEquals(listOf(capturerButton()), both[0].buttons)
        assertTrue(
            both[1].text.startsWith(
                "Brouillon supprimé. Aucun mandat n'a été créé.\n\nEnvoyez /add ou Ajouter un bien pour recommencer.",
            ),
        )
        assertNull(positionSelection())
        assertNull(draft(20L))

        // An expired selection is discarded on the next interaction without modifying the listing
        tap(CHAT_ID, "onb:position-listing:1001")
        agePositionSelection(modifiedAt = Date(FIXED_DATE.time - TTL_MS - 60_000))
        val expired = sendLocation(CHAT_ID, LAT, LONG)
        assertEquals(1, expired.size)
        assertEquals(OnboardingCopy.POSITION_EXPIRED, expired.single().text)
        assertEquals(listOf(capturerButton()), expired.single().buttons)
        assertNull(positionSelection())
        assertNull(listing(1001)!!.latitude)

        tap(CHAT_ID, "onb:position-listing:1001")
        agePositionSelection(modifiedAt = Date(FIXED_DATE.time - TTL_MS - 1_000))
        val expiredAtCommand = sendText(CHAT_ID, "/position")
        assertEquals(1, expiredAtCommand.size)
        assertEquals(OnboardingCopy.POSITION_EXPIRED, expiredAtCommand.single().text)
        assertEquals(listOf(capturerButton()), expiredAtCommand.single().buttons)
        assertNull(positionSelection())

        // At exactly the cutoff the selection is still active and the pin saves
        tap(CHAT_ID, "onb:position-listing:1002")
        agePositionSelection(modifiedAt = Date(FIXED_DATE.time - TTL_MS))
        val within = sendLocation(CHAT_ID, LAT, LONG)
        assertEquals(1, within.size)
        assertEquals("Position du bien enregistrée pour $CHANTAL_IDENTITY.", within.single().text)
        assertNull(positionSelection())
        assertEquals(LAT, listing(1002)!!.latitude)

        // Tenant 2 shares the same system-wide window and strict boundary
        tap(OTHER_TENANT_CHAT_ID, "onb:position-listing:900")
        agePositionSelection(agentId = 90L, tenantId = 2L, modifiedAt = Date(FIXED_DATE.time - TTL_MS - 1_000))
        val tenant2Expired = sendLocation(OTHER_TENANT_CHAT_ID, LAT, LONG)
        assertEquals(1, tenant2Expired.size)
        assertEquals(OnboardingCopy.POSITION_EXPIRED, tenant2Expired.single().text)
        assertNull(positionSelection(90L, 2L))
        assertNull(listing(900, 2L)!!.latitude)

        tap(OTHER_TENANT_CHAT_ID, "onb:position-listing:900")
        agePositionSelection(agentId = 90L, tenantId = 2L, modifiedAt = Date(FIXED_DATE.time - TTL_MS))
        val tenant2Saved = sendLocation(OTHER_TENANT_CHAT_ID, LAT, LONG)
        assertEquals(1, tenant2Saved.size)
        assertEquals("Position du bien enregistrée pour $TENANT2_IDENTITY.", tenant2Saved.single().text)
        assertNull(positionSelection(90L, 2L))
        assertEquals(LAT, listing(900, 2L)!!.latitude)
    }

    @Test
    fun `AC10 - Location and Vente onboarding handoff messages include the later-position reminder`() {
        walkToRecap(
            ownerEmail = "nouveau.proprio@exemple.test",
            ownerFirstName = "Jean",
            ownerLastName = "Proprio",
        )
        val locationHandoff = tap(CHAT_ID, "onb:confirm", messageId = 51L, text = "Récapitulatif")
        assertEquals(1, locationHandoff.size)
        assertTrue(locationHandoff.single().text.startsWith("Mandat créé.\nAppartement, Bastos · Location\n"))
        assertTrue(locationHandoff.single().text.endsWith(OnboardingCopy.POSITION_REMINDER))
        assertEquals(
            listOf(
                TelegramButton(
                    "Voir le mandat",
                    url = "https://npc.example/mandates/${assertNotNull(mandateDao.findAll().maxByOrNull { it.id!! }!!.id)}",
                ),
                TelegramButton("Ajouter un autre bien", callbackData = "onb:start"),
            ),
            locationHandoff.single().buttons,
        )

        walkToSaleRecap(
            ownerEmail = "vendeur.nouveau@exemple.test",
            ownerFirstName = "Paul",
            ownerLastName = "Vendeur",
        )
        val saleHandoff = tap(CHAT_ID, "onb:confirm", messageId = 53L, text = "Récapitulatif")
        assertEquals(1, saleHandoff.size)
        assertTrue(saleHandoff.single().text.startsWith("Mandat créé.\nVilla, maison, Bonapriso · Vente\n"))
        assertTrue(saleHandoff.single().text.endsWith(OnboardingCopy.POSITION_REMINDER))
        assertEquals(
            listOf(
                TelegramButton(
                    "Voir le mandat",
                    url = "https://npc.example/mandates/${assertNotNull(mandateDao.findAll().maxByOrNull { it.id!! }!!.id)}",
                ),
                TelegramButton("Ajouter un autre bien", callbackData = "onb:start"),
            ),
            saleHandoff.single().buttons,
        )
    }

    @Test
    fun `AC10 - done with a pending capture keeps it and returns the position guidance`() {
        tap(CHAT_ID, "onb:position-listing:1001")
        val before = assertNotNull(positionSelection())

        val done = sendText(CHAT_ID, "/done")

        assertEquals(1, done.size)
        assertEquals(
            "Aucune photo à terminer. Envoyez la position du bien : pièce jointe › Position, " +
                "ou /cancel pour annuler la sélection.",
            done.single().text,
        )
        assertTrue(done.single().buttons.isEmpty())
        val kept = assertNotNull(positionSelection())
        assertEquals(before.id, kept.id)
        assertEquals(1001L, kept.listingId)
        assertNull(listing(1001)!!.latitude)
        assertNull(listing(1001)!!.longitude)

        val cancelled = sendText(CHAT_ID, "/cancel")
        assertEquals(1, cancelled.size)
        assertEquals(OnboardingCopy.POSITION_CANCELLED, cancelled.single().text)
        assertEquals(listOf(capturerButton()), cancelled.single().buttons)
        assertNull(positionSelection())
    }

    @Test
    fun `AC1 - drafts whose mandate was cancelled or closed are left out of the position chooser`() {
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CANCELLED", 208L)
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CLOSED", 197L)

        val sent = sendText(CHAT_ID, "/position")

        assertEquals(1, sent.size)
        assertEquals(
            listOf("onb:position-listing:1001", "onb:position-cancel"),
            sent.single().buttons.map { it.callbackData },
        )
        assertEquals(0, countTable("T_POSITION_SELECTION"))
        assertNoListingPositionChanged()
    }

    @Test
    fun `AC2 - all drafts whose mandate ended leave the position chooser with the empty fallback`() {
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CANCELLED", 203L)
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CLOSED", 208L)
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CANCELLED", 197L)

        val sent = sendText(CHAT_ID, "/position")

        assertEquals(1, sent.size)
        assertEquals(OnboardingCopy.POSITION_EMPTY, sent.single().text)
        assertEquals(
            listOf(TelegramButton("Ouvrir Partner Central", url = "https://npc.example/listing/position")),
            sent.single().buttons,
        )
        assertEquals(0, countTable("T_POSITION_SELECTION"))
    }

    @Test
    fun `AC3 - tapping a listing whose mandate ended sends nothing and creates no selection`() {
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CANCELLED", 203L)

        val reply = tap(CHAT_ID, "onb:position-listing:1001")

        assertTrue(reply.isEmpty())
        assertNull(positionSelection())
        assertEquals(0, countTable("T_POSITION_SELECTION"))
        assertNoListingPositionChanged()
    }

    @Test
    fun `AC4 - a location sent after the mandate ended is refused with the reason and saves nothing`() {
        tap(CHAT_ID, "onb:position-listing:1001")
        jdbc.update("UPDATE T_MANDATE SET status = ? WHERE id = ?", "CANCELLED", 203L)

        val sent = sendLocation(CHAT_ID, LAT, LONG)

        assertEquals(1, sent.size)
        assertEquals(
            "Le mandat du bien $ETIENNE_IDENTITY est terminé. La position n'a pas été enregistrée. " +
                "Envoyez /position pour choisir un autre bien.",
            sent.single().text,
        )
        assertEquals(listOf(capturerButton()), sent.single().buttons)
        assertNull(positionSelection())
        assertNoListingPositionChanged()
    }
}
