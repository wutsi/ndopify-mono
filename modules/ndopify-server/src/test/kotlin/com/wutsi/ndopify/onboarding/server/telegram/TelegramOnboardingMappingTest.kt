package com.wutsi.ndopify.onboarding.server.telegram

import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.onboarding.server.conversation.ChatButton
import com.wutsi.ndopify.onboarding.server.conversation.ChatMessage
import com.wutsi.ndopify.onboarding.server.conversation.ChatReply
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingActions
import com.wutsi.ndopify.platform.telegram.TelegramOutgoing
import com.wutsi.ndopify.platform.telegram.TelegramReply
import com.wutsi.ndopify.platform.telegram.model.TelegramButton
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
}
