package com.wutsi.ndopify.onboarding.server.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatModelsTest {
    @Test
    fun `an in-place reply carries exactly one message and no answer line`() {
        val message = ChatMessage("Question")
        val reply = ChatReply.one(message).copy(inPlace = true)
        assertTrue(reply.inPlace)
        assertEquals(listOf(message), reply.messages)
        assertNull(reply.answerLine)
        assertEquals(ChatReply(listOf(message)), ChatReply(listOf(message)).copy(inPlace = false))
    }

    @Test
    fun `an in-place reply rejects zero or several messages and an answer line`() {
        assertFailsWith<IllegalArgumentException> { ChatReply(emptyList(), inPlace = true) }
        assertFailsWith<IllegalArgumentException> {
            ChatReply(listOf(ChatMessage("a"), ChatMessage("b")), inPlace = true)
        }
        assertFailsWith<IllegalArgumentException> {
            ChatReply(listOf(ChatMessage("a")), answerLine = "Réponse : Passer", inPlace = true)
        }
    }

    @Test
    fun `existing constructors keep a reply out of place`() {
        assertFalse(ChatReply.one(ChatMessage("x")).inPlace)
        assertFalse(ChatReply(emptyList()).inPlace)
        assertFalse(ChatReply.of(ChatMessage("a"), ChatMessage("b")).inPlace)
        assertFalse(ChatReply(listOf(ChatMessage("x")), answerLine = "Réponse : x").inPlace)
    }
}
