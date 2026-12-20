package com.wutsi.ndopify.onboarding.server.conversation

import kotlin.test.Test
import kotlin.test.assertEquals

class OnboardingMenuTest {
    @Test
    fun `AC9 - a pin-capable channel lists Ajouter un bien and Capturer la position d'un bien, while a pin-less channel omits position`() {
        assertEquals(
            listOf(
                ChatMenuCommand("ajouter", "Ajouter un bien"),
                ChatMenuCommand("position", "Capturer la position d'un bien"),
            ),
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = true)),
        )
        assertEquals(
            listOf(ChatMenuCommand("ajouter", "Ajouter un bien")),
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = false)),
        )
    }
}
