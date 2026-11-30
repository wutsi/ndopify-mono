package com.wutsi.ndopify.npc.ui.mandate

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MandateRatesTest {
    @Test
    fun `parse accepts a comma or a dot, two decimals at most`() {
        assertEquals(8.33, MandateRates.parse("8,33"))
        assertEquals(8.33, MandateRates.parse("8.33"))
        assertEquals(8.0, MandateRates.parse("8"))
        assertEquals(20.0, MandateRates.parse("20"))
    }

    @Test
    fun `parse refuses a blank, an out-of-range or an over-precise rate`() {
        for (value in listOf("", "0", "21", "8,333", "abc", "1,2,3")) {
            assertNull(MandateRates.parse(value), value)
        }
    }

    @Test
    fun `format uses the tenant separator and drops trailing zeros`() {
        assertEquals("8,33", MandateRates.format(8.33, ","))
        assertEquals("5", MandateRates.format(5.0, ","))
        assertEquals("8.33", MandateRates.format(8.33, "."))
    }
}
