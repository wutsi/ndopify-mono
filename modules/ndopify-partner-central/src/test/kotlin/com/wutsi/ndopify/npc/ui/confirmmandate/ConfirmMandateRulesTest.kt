package com.wutsi.ndopify.npc.ui.confirmmandate

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConfirmMandateRulesTest {
    @Test
    fun `AC1 - a GET navigating without Sec-Fetch-User is a user navigation`() {
        assertTrue(ConfirmMandateRules.isUserNavigation("GET", null, null, "navigate"))
        assertTrue(ConfirmMandateRules.isUserNavigation("GET", null, null, "NAVIGATE"))
    }

    @Test
    fun `AC2 - a GET without Sec-Fetch-Mode navigate is not a navigation`() {
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, null, null))
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, null, "cors"))
    }

    @Test
    fun `AC2 - a HEAD is never a navigation, even with Sec-Fetch-Mode navigate`() {
        assertFalse(ConfirmMandateRules.isUserNavigation("HEAD", null, null, "navigate"))
    }

    @Test
    fun `AC2 - a prefetch or prerender purpose wins`() {
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", "prefetch", null, "navigate"))
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", "prefetch;prerender", null, "navigate"))
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, "prefetch", "navigate"))
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, "prerender", "navigate"))
    }
}
