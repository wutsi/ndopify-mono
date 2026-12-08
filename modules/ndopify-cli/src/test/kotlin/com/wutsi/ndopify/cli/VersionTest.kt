package com.wutsi.ndopify.cli

import kotlin.test.Test
import kotlin.test.assertEquals

class VersionTest {
    @Test
    fun `current - a classpath run reports dev`() {
        assertEquals("dev", Version.current())
    }
}
