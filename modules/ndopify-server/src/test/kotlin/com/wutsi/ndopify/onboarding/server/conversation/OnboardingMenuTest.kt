package com.wutsi.ndopify.onboarding.server.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OnboardingMenuTest {
    @Test
    fun `AC1 - the menu lists cancel right after add on every channel, while a pin-less channel omits only position`() {
        assertEquals(
            listOf(
                ChatMenuCommand("add", "Ajouter un bien"),
                ChatMenuCommand("cancel", "Annuler l'ajout d'un bien"),
                ChatMenuCommand("photos", "Ajouter des photos"),
                ChatMenuCommand("position", "Capturer la position d'un bien"),
                ChatMenuCommand("mandates", "Mes mandats"),
            ),
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = true)),
        )
        assertEquals(
            listOf(
                ChatMenuCommand("add", "Ajouter un bien"),
                ChatMenuCommand("cancel", "Annuler l'ajout d'un bien"),
                ChatMenuCommand("photos", "Ajouter des photos"),
                ChatMenuCommand("mandates", "Mes mandats"),
            ),
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = false)),
        )
        assertTrue(
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = true)).none { it.command == "done" },
        )
    }
}
