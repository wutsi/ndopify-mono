package com.wutsi.ndopify.sandbox.world

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals

/** The sandbox mirror of the commission rounding rule. */
class SandboxCommissionsTest {
    @Test
    fun `AC3 - the co-brokerage estimate is the rounded commission times the share, rounded`() {
        // PRD-009 §5.6: 245 000 × 12 at 8,33 % = 244 902 → 245 000; 50 % = 122 500 → 123 000
        assertEquals(123_000, SandboxCommissions.coBrokerage(8.33, 2_940_000, 50))
        assertEquals(50_000, SandboxCommissions.coBrokerage(8.33, 1_200_000, 50))
        assertEquals(625_000, SandboxCommissions.coBrokerage(5.0, 25_000_000, 50))
        assertEquals(0, SandboxCommissions.coBrokerage(5.0, 25_000_000, 0))
    }

    @Test
    fun `AC3 - rounds half-up, never below 1 000 for a positive amount`() {
        assertEquals(2_000, SandboxCommissions.round(BigDecimal("1500")))
        assertEquals(1_000, SandboxCommissions.round(BigDecimal("1499")))
        assertEquals(1_000, SandboxCommissions.round(BigDecimal("500")))
        assertEquals(0, SandboxCommissions.round(BigDecimal("0")))
    }
}
