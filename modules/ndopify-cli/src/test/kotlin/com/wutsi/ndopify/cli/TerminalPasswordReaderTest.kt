package com.wutsi.ndopify.cli

import java.io.ByteArrayInputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TerminalPasswordReaderTest {
    private val original = System.`in`

    @AfterTest
    fun restore() {
        System.setIn(original)
    }

    @Test
    fun `read - a piped line is trimmed`() {
        System.setIn(ByteArrayInputStream("pw\n".toByteArray()))

        assertEquals("pw", TerminalPasswordReader.read())
    }

    @Test
    fun `read - a blank line is null`() {
        System.setIn(ByteArrayInputStream("   \n".toByteArray()))

        assertNull(TerminalPasswordReader.read())
    }
}
