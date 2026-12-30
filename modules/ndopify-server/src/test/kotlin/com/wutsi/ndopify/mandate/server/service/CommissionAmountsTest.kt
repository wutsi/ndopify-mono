package com.wutsi.ndopify.mandate.server.service

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals

/** The commission amount's rounding rule: half-up to the nearest 1 000, a positive amount never below 1 000. */
class CommissionAmountsTest {
    @Test
    fun `AC3 - rounds half-up to the nearest 1 000`() {
        assertEquals(245_000, CommissionAmounts.round(BigDecimal("244902")))
        assertEquals(2_000, CommissionAmounts.round(BigDecimal("1500")))
        assertEquals(1_000, CommissionAmounts.round(BigDecimal("1499")))
        assertEquals(123_000, CommissionAmounts.round(BigDecimal("122500")))
    }

    @Test
    fun `AC3 - a positive amount is never below 1 000, a non-positive amount is 0`() {
        assertEquals(1_000, CommissionAmounts.round(BigDecimal("1")))
        assertEquals(1_000, CommissionAmounts.round(BigDecimal("500")))
        assertEquals(0, CommissionAmounts.round(BigDecimal("0")))
        assertEquals(0, CommissionAmounts.round(BigDecimal("-500")))
    }

    @Test
    fun `AC3 - the commission and the share round in two steps`() {
        assertEquals(245_000, CommissionAmounts.commission(8.33, 2_940_000))
        assertEquals(123_000, CommissionAmounts.share(245_000, 50))
        assertEquals(0, CommissionAmounts.share(245_000, 0))
        assertEquals(1_000, CommissionAmounts.share(1_000, 1))
    }
}
