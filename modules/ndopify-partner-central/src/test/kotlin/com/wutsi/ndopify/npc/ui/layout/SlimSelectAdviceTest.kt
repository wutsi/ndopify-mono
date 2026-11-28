package com.wutsi.ndopify.npc.ui.layout

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The deployment's slim-select switch (#406): the `slimSelect` model attribute `fragments/head.html` renders as its
 * meta, which the page scripts read. Not a tenant nor a user preference.
 */
class SlimSelectAdviceTest {
    @Test
    fun `slim select is on`() {
        assertTrue(SlimSelectAdvice(true).slimSelect())
    }

    @Test
    fun `slim select is off`() {
        assertFalse(SlimSelectAdvice(false).slimSelect())
    }
}
