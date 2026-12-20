package com.wutsi.ndopify.onboarding.server.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OnboardingAreaParserTest {
    @Test
    fun `AC3 - accepts whole square-metre values with optional spaces, separators or m²`() {
        assertEquals(120, OnboardingAreaParser.parse("120"))
        assertEquals(1200, OnboardingAreaParser.parse("1 200"))
        assertEquals(1200, OnboardingAreaParser.parse("1\u00A0200"))
        assertEquals(1200, OnboardingAreaParser.parse("1\u202F200"))
        assertEquals(1200, OnboardingAreaParser.parse("1.200"))
        assertEquals(1200, OnboardingAreaParser.parse("1,200"))
        assertEquals(1200, OnboardingAreaParser.parse("1'200"))
        assertEquals(120, OnboardingAreaParser.parse("120 m²"))
        assertEquals(120, OnboardingAreaParser.parse("120m2"))
        assertEquals(1200, OnboardingAreaParser.parse("1 200 M²"))
        assertEquals(120, OnboardingAreaParser.parse("  120  "))
    }

    @Test
    fun `AC3 - refuses zero, negative, decimal, unreadable and overflowing areas`() {
        assertNull(OnboardingAreaParser.parse(""))
        assertNull(OnboardingAreaParser.parse("   "))
        assertNull(OnboardingAreaParser.parse("0"))
        assertNull(OnboardingAreaParser.parse("-12"))
        assertNull(OnboardingAreaParser.parse("12,5"))
        assertNull(OnboardingAreaParser.parse("12.5"))
        assertNull(OnboardingAreaParser.parse("100 mètres"))
        assertNull(OnboardingAreaParser.parse("120 m3"))
        assertNull(OnboardingAreaParser.parse("beaucoup"))
        assertNull(OnboardingAreaParser.parse("2147483648"))
    }
}
