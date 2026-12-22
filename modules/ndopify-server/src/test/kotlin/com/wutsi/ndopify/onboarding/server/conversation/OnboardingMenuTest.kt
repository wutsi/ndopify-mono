package com.wutsi.ndopify.onboarding.server.conversation

import kotlin.test.Test
import kotlin.test.assertEquals

class OnboardingMenuTest {
    @Test
    fun `AC1 and AC9 - the menu lists ajouter, photos, position and mandates in order, while a pin-less channel omits only position`() {
        assertEquals(
            listOf(
                ChatMenuCommand("ajouter", "Ajouter un bien"),
                ChatMenuCommand("photos", "Ajouter des photos"),
                ChatMenuCommand("position", "Capturer la position d'un bien"),
                ChatMenuCommand("mandates", "Mes mandats"),
            ),
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = true)),
        )
        assertEquals(
            listOf(
                ChatMenuCommand("ajouter", "Ajouter un bien"),
                ChatMenuCommand("photos", "Ajouter des photos"),
                ChatMenuCommand("mandates", "Mes mandats"),
            ),
            OnboardingMenu.commands(ChatCapabilities(supportsLocationPin = false)),
        )
    }
}
