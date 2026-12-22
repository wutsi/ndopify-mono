package com.wutsi.ndopify.onboarding.server.telegram

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.ChatSpan
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingAmenity
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingCopy
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingEdit
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingRules
import com.wutsi.ndopify.platform.telegram.TelegramOutgoing
import com.wutsi.ndopify.platform.telegram.TelegramReply
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
import com.wutsi.ndopify.platform.telegram.model.TelegramChat
import com.wutsi.ndopify.platform.telegram.model.TelegramMessage
import com.wutsi.ndopify.platform.telegram.model.TelegramMessageEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TelegramOnboardingMappingTest {
    @Test
    fun `AC9 - mapping encodes semantic actions with onb prefix and keeps URL buttons`() {
        val reply = ChatReply.of(
            ChatMessage(
                text = "Quel type de bien ?",
                buttons = listOf(
                    ChatButton("Maison", action = OnboardingActions.type(PropertyType.HOUSE)),
                    ChatButton("Voir le mandat", url = "https://npc.example/mandates/10"),
                ),
            ),
            ChatMessage(text = "Confirmez-vous ?", buttons = listOf(ChatButton("Confirmer", action = OnboardingActions.CONFIRM))),
        )

        val mapped = TelegramOnboardingMapping.toReply(reply)

        assertEquals(
            TelegramReply(
                listOf(
                    TelegramOutgoing(
                        "Quel type de bien ?",
                        listOf(
                            TelegramButton("Maison", callbackData = "onb:type:HOUSE"),
                            TelegramButton("Voir le mandat", url = "https://npc.example/mandates/10"),
                        ),
                    ),
                    TelegramOutgoing(
                        "Confirmez-vous ?",
                        listOf(TelegramButton("Confirmer", callbackData = "onb:confirm")),
                    ),
                ),
            ),
            mapped,
        )
    }

    @Test
    fun `AC9 - an action whose callback data exceeds 64 UTF-8 bytes is rejected`() {
        val tooLong = "x".repeat(61) // 4 bytes of prefix + 61 = 65 bytes
        val atLimit = "x".repeat(60) // 64 bytes exactly

        assertFailsWith<IllegalArgumentException> { TelegramOnboardingMapping.encodeAction(tooLong) }
        assertEquals("onb:${"x".repeat(60)}", TelegramOnboardingMapping.encodeAction(atLimit))

        val forged = ChatReply.one(
            ChatMessage(
                "Forgé",
                buttons = listOf(ChatButton("Forgé", action = "é".repeat(31))), // 4 + 62 bytes
            ),
        )
        assertFailsWith<IllegalArgumentException> { TelegramOnboardingMapping.toReply(forged) }
    }

    @Test
    fun `AC7 - an empty reply maps to no outgoing message and action callback data stays within 64 bytes`() {
        assertEquals(TelegramReply(emptyList()), TelegramOnboardingMapping.toReply(ChatReply(emptyList())))

        for ((action, data) in listOf(
            OnboardingActions.RESUME to "onb:resume",
            OnboardingActions.RESTART to "onb:restart",
            OnboardingActions.CANCEL to "onb:cancel",
            OnboardingActions.START to "onb:start",
        )) {
            val encoded = TelegramOnboardingMapping.encodeAction(action)
            assertEquals(data, encoded)
            assertTrue(encoded.toByteArray(Charsets.UTF_8).size <= TelegramOnboardingMapping.MAX_CALLBACK_BYTES)
            assertEquals(action, TelegramOnboardingMapping.parseAction(encoded))
        }
    }

    @Test
    fun `AC1 - furniture, amenity, validate and amenities-edit actions round trip within 64 bytes`() {
        val actions = OnboardingRules.FURNITURE_CHOICES.map { OnboardingActions.furniture(it) } +
            FurnitureType.entries.map { OnboardingActions.furniture(it) } +
            OnboardingAmenity.entries.map { OnboardingActions.amenity(it) } +
            OnboardingActions.VALIDATE +
            OnboardingActions.edit(OnboardingEdit.AMENITIES)
        for (action in actions) {
            val encoded = TelegramOnboardingMapping.encodeAction(action)
            assertTrue(encoded.startsWith("onb:"), action)
            val bytes = encoded.toByteArray(Charsets.UTF_8).size
            assertTrue(bytes <= TelegramOnboardingMapping.MAX_CALLBACK_BYTES, "$action -> $bytes bytes")
            assertEquals(action, TelegramOnboardingMapping.parseAction(encoded))
        }
        assertEquals(37, actions.maxOf { "onb:$it".toByteArray(Charsets.UTF_8).size })
        assertEquals(
            "onb:amenity:dedicatedElectricityMeter",
            TelegramOnboardingMapping.encodeAction(
                OnboardingActions.amenity(OnboardingAmenity.DEDICATED_ELECTRICITY_METER),
            ),
        )
        assertEquals("onb:validate", TelegramOnboardingMapping.encodeAction(OnboardingActions.VALIDATE))
        assertEquals(
            "onb:furniture:FULLY_FURNISHED",
            TelegramOnboardingMapping.encodeAction(OnboardingActions.furniture(FurnitureType.FULLY_FURNISHED)),
        )
        assertEquals("onb:amenity:waterMeter", TelegramOnboardingMapping.encodeAction(OnboardingActions.amenity(OnboardingAmenity.WATER_METER)))
        assertEquals("onb:edit:amenities", TelegramOnboardingMapping.encodeAction(OnboardingActions.edit(OnboardingEdit.AMENITIES)))
    }

    @Test
    fun `AC6 - category, type and type-back actions round trip through the onb prefix`() {
        for ((action, data) in listOf(
            OnboardingActions.category(PropertyCategory.COMMERCIAL) to "onb:category:COMMERCIAL",
            OnboardingActions.type(PropertyType.OFFICE) to "onb:type:OFFICE",
            OnboardingActions.TYPE_BACK to "onb:type-back",
        )) {
            val encoded = TelegramOnboardingMapping.encodeAction(action)
            assertEquals(data, encoded)
            assertTrue(encoded.toByteArray(Charsets.UTF_8).size <= TelegramOnboardingMapping.MAX_CALLBACK_BYTES)
            assertEquals(action, TelegramOnboardingMapping.parseAction(encoded))
        }
    }

    @Test
    fun `AC9 - parseAction strips the onb prefix and rejects foreign or empty data`() {
        assertEquals("confirm", TelegramOnboardingMapping.parseAction("onb:confirm"))
        assertEquals("type:HOUSE", TelegramOnboardingMapping.parseAction("onb:type:HOUSE"))
        assertEquals("confirm", TelegramOnboardingMapping.parseAction(TelegramOnboardingMapping.encodeAction("confirm")))

        assertNull(TelegramOnboardingMapping.parseAction(null))
        assertNull(TelegramOnboardingMapping.parseAction(""))
        assertNull(TelegramOnboardingMapping.parseAction("onb:"))
        assertNull(TelegramOnboardingMapping.parseAction("accept:99"))
        assertNull(TelegramOnboardingMapping.parseAction("ONB:confirm"))
    }

    @Test
    fun `AC11 - position actions encode with the onb prefix within 64 bytes and empty replies map to no outgoing message`() {
        assertEquals(TelegramReply(emptyList()), TelegramOnboardingMapping.toReply(ChatReply(emptyList())))

        for ((action, data) in listOf(
            OnboardingActions.POSITION to "onb:position",
            OnboardingActions.POSITION_CANCEL to "onb:position-cancel",
            OnboardingActions.positionListing(10L) to "onb:position-listing:10",
            OnboardingActions.positionListing(Long.MAX_VALUE) to "onb:position-listing:9223372036854775807",
        )) {
            val encoded = TelegramOnboardingMapping.encodeAction(action)
            assertEquals(data, encoded)
            assertTrue(encoded.toByteArray(Charsets.UTF_8).size <= TelegramOnboardingMapping.MAX_CALLBACK_BYTES)
            assertEquals(action, TelegramOnboardingMapping.parseAction(encoded))
        }
        assertEquals(10L, OnboardingActions.parsePositionListing("position-listing:10"))
        assertNull(OnboardingActions.parsePositionListing(OnboardingActions.POSITION))
        assertNull(OnboardingActions.parsePositionListing("position-listing:"))
        assertNull(OnboardingActions.parsePositionListing(null))
    }

    @Test
    fun `AC1 - a ChatMessage emphasis maps to a bold entity on the asked line and plain messages carry none`() {
        val text = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
        val start = text.length - "Location ou vente ?".length
        val mapped = TelegramOnboardingMapping.toReply(
            ChatReply.one(ChatMessage(text, emphasis = listOf(ChatSpan(start, text.length)))),
        )
        assertEquals(TelegramOutgoing(text, emptyList(), listOf(TelegramMessageEntity("bold", start, "Location ou vente ?".length))), mapped.messages.single())
        assertEquals(TelegramOutgoing("Réponse mise à jour."), TelegramOnboardingMapping.toReply(ChatReply.one(ChatMessage("Réponse mise à jour."))).messages.single())
    }

    @Test
    fun `AC2 - an edited answered message appends the answer line and keeps its bold entities`() {
        val text = "Étape 1 sur 8 · Transaction\nLocation ou vente ?"
        val start = text.length - "Location ou vente ?".length
        val entity = TelegramMessageEntity("bold", start, "Location ou vente ?".length)
        val message = TelegramMessage(messageId = 50L, chat = TelegramChat(id = 123L), text = text, entities = listOf(entity))

        val edited = TelegramOnboardingMapping.editedMessage(message, "Réponse : Location")
        assertEquals("$text\nRéponse : Location", edited.text)
        assertEquals(listOf(entity), edited.entities)

        assertEquals(TelegramEditedMessage(text, listOf(entity)), TelegramOnboardingMapping.editedMessage(message, null))
        assertEquals(TelegramEditedMessage("Réponse : Location"), TelegramOnboardingMapping.editedMessage(message.copy(text = null, entities = null), "Réponse : Location"))
    }

    @Test
    fun `AC2 - toOutgoing maps one message with its buttons and bold entity for an in-place edit`() {
        val ask = "Quel accès à l'eau ? (plusieurs choix possibles)"
        val text = "Étape 4 sur 8 · Équipements (optionnel)\n$ask"
        val start = text.length - ask.length
        val message = ChatMessage(
            text = text,
            buttons = listOf(
                ChatButton("✓ Compteur d'eau", action = OnboardingActions.amenity(OnboardingAmenity.WATER_METER)),
            ),
            emphasis = listOf(ChatSpan(start, text.length)),
        )

        val outgoing = TelegramOnboardingMapping.toOutgoing(message)

        assertEquals(
            TelegramOutgoing(
                text,
                listOf(TelegramButton("✓ Compteur d'eau", callbackData = "onb:amenity:waterMeter")),
                listOf(TelegramMessageEntity("bold", start, ask.length)),
            ),
            outgoing,
        )
    }

    @Test
    fun `AC8 - chooser button labels map as plain Telegram text with no bold entity`() {
        val label = "n° 203 · 150K · Étienne · Bastos"
        val reply = OnboardingCopy.photoUploadChooser(
            listOf(ChatButton(label, action = OnboardingActions.photoUploadListing(203L))),
        )

        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()

        assertEquals(
            listOf(
                TelegramButton(label, callbackData = "onb:photo-upload-listing:203"),
                TelegramButton("Annuler", callbackData = "onb:photo-upload-cancel"),
            ),
            outgoing.buttons,
        )
        val prompt = "Choisissez le bien parmi tous vos biens en brouillon :"
        val start = outgoing.text.length - prompt.length
        assertEquals(
            listOf(TelegramMessageEntity("bold", start, prompt.length)),
            outgoing.entities,
        )
        assertTrue(outgoing.buttons.all { it.text == label || it.text == "Annuler" })
    }

    @Test
    fun `AC9 - photo upload actions encode with the onb prefix within 64 bytes and round trip`() {
        for ((action, data) in listOf(
            OnboardingActions.PHOTO_UPLOAD to "onb:photo-upload",
            OnboardingActions.PHOTO_UPLOAD_CANCEL to "onb:photo-upload-cancel",
            OnboardingActions.photoUploadListing(12345678901L) to "onb:photo-upload-listing:12345678901",
        )) {
            val encoded = TelegramOnboardingMapping.encodeAction(action)
            assertEquals(data, encoded)
            assertTrue(encoded.toByteArray(Charsets.UTF_8).size <= TelegramOnboardingMapping.MAX_CALLBACK_BYTES)
            assertEquals(action, TelegramOnboardingMapping.parseAction(encoded))
        }
        val reply = OnboardingCopy.photoUploadPrompt("Appartement, Bastos · mandat n° 203", 2)
        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        val prompt = OnboardingCopy.PHOTOS_PROMPT
        val start = outgoing.text.length - prompt.length
        assertEquals(
            listOf(TelegramMessageEntity("bold", start, prompt.length)),
            outgoing.entities,
        )
        assertNull(reply.answerLine)
    }

    @Test
    fun `AC5 - position capture messages carry no bold entity and no answer line`() {
        val reply = ChatReply.one(ChatMessage("Capturer la position d'un bien\n\nChoisissez le bien parmi tous vos biens en brouillon :", listOf(ChatButton("Annuler", action = OnboardingActions.POSITION_CANCEL))))
        val outgoing = TelegramOnboardingMapping.toReply(reply).messages.single()
        assertTrue(outgoing.entities.isEmpty())
        assertNull(reply.answerLine)
    }
}
