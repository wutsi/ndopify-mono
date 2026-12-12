package com.wutsi.ndopify.npc.ui.confirmmandate

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConfirmMandateRulesTest {
    @Test
    fun `a GET without Sec-Fetch headers is not a navigation`() {
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, null, null, null))
    }

    @Test
    fun `a HEAD is never a navigation, even with the navigation headers`() {
        assertFalse(ConfirmMandateRules.isUserNavigation("HEAD", null, null, "navigate", "?1"))
    }

    @Test
    fun `a prefetch or prerender purpose wins`() {
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", "prefetch", null, "navigate", "?1"))
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", "prefetch;prerender", null, "navigate", "?1"))
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, "prefetch", "navigate", "?1"))
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, "prerender", "navigate", "?1"))
    }

    @Test
    fun `a navigate GET with Sec-Fetch-User is a navigation`() {
        assertTrue(ConfirmMandateRules.isUserNavigation("GET", null, null, "navigate", "?1"))
    }

    @Test
    fun `navigate without Sec-Fetch-User is not a navigation`() {
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, null, "navigate", null))
    }

    @Test
    fun `a non-navigate Sec-Fetch-Mode is not a navigation`() {
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, null, "cors", "?1"))
    }

    @Test
    fun `Sec-Fetch-User other than ?1 is not a navigation`() {
        assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, null, "navigate", "?0"))
    }
}
