package com.wutsi.ndopify.onboarding.server.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OnboardingFactsParserTest {
    @Test
    fun `AC3 - parses rooms, bathrooms and area in any order`() {
        assertEquals(
            Facts(rooms = "3", bathrooms = 2, area = 120),
            OnboardingFactsParser.parse("3 pièces, 2 salles de bain, 120 m²"),
        )
        assertEquals(
            Facts(rooms = "3", bathrooms = 2, area = 120),
            OnboardingFactsParser.parse("120 m2, 3 chambres, 2 salles d'eau"),
        )
        assertEquals(
            Facts(rooms = "3", bathrooms = 2, area = 120),
            OnboardingFactsParser.parse("3 PIÈCES, 2 SALLES DE BAIN, 120 MÈTRES CARRÉS"),
        )
        assertEquals(
            Facts(rooms = "4", bathrooms = 1, area = 85),
            OnboardingFactsParser.parse("4 pièces – 1 salle de bain – 85 mètre carré"),
        )
        assertEquals(
            Facts(rooms = "2", bathrooms = 2, area = 120),
            OnboardingFactsParser.parse("2\u00A0chambres,\u00A02\u00A0salles de bain,\u00A0120\u00A0m²"),
        )
    }

    @Test
    fun `AC3 - parses partial facts`() {
        assertEquals(Facts(rooms = "1", bathrooms = null, area = null), OnboardingFactsParser.parse("1 pièce"))
        assertEquals(Facts(rooms = null, bathrooms = 3, area = null), OnboardingFactsParser.parse("3 salles d'eau"))
        assertEquals(
            Facts(rooms = null, bathrooms = null, area = 120),
            OnboardingFactsParser.parse("120\u00A0m²"),
        )
        assertEquals(Facts(rooms = null, bathrooms = 0, area = null), OnboardingFactsParser.parse("0 salle de bain"))
        assertEquals(
            Facts(rooms = "5", bathrooms = null, area = 200),
            OnboardingFactsParser.parse("5 chambres, 200 m2"),
        )
    }

    @Test
    fun `AC3 - returns null when no fact is recognised`() {
        assertNull(OnboardingFactsParser.parse(""))
        assertNull(OnboardingFactsParser.parse("   "))
        assertNull(OnboardingFactsParser.parse("beaucoup de pièces"))
        assertNull(OnboardingFactsParser.parse("0 pièce, 0 m²"))
        assertNull(OnboardingFactsParser.parse("Passer"))
    }
}
