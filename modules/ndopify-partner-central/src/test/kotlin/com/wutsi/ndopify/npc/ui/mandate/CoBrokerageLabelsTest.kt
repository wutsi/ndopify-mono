package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.refdata.dto.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The co-brokerage wording: the share, its estimate and base on the mandate page, and the cards' block. */
class CoBrokerageLabelsTest {
    private val formatter = TenantFixtures.FORMATTER

    @Test
    fun `the row's parts carry the share, the compact amount and the base`() {
        val parts = CoBrokerageLabels.parts(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")), formatter)

        assertEquals("50 %", parts.share)
        assertEquals(formatter.compactMoney(6_250_000, "XAF"), parts.amount)
        assertEquals(formatter.compactMoney(250_000_000, "XAF"), parts.base)
    }

    @Test
    fun `without an estimate the parts leave the amount and the base out`() {
        val parts = CoBrokerageLabels.parts(CoBrokerage(50), formatter)

        assertEquals("50 %", parts.share)
        assertNull(parts.amount)
        assertNull(parts.base)
        assertEquals("0 %", CoBrokerageLabels.parts(CoBrokerage(0), formatter).share)
    }

    @Test
    fun `a zero share with a base carries a zero estimate`() {
        val parts = CoBrokerageLabels.parts(CoBrokerage(0, Money(0, "XAF"), Money(25_000_000, "XAF")), formatter)

        assertEquals("0 %", parts.share)
        assertEquals(formatter.compactMoney(0, "XAF"), parts.amount)
        assertEquals(formatter.compactMoney(25_000_000, "XAF"), parts.base)
    }

    @Test
    fun `an amount without a base carries the amount alone`() {
        val parts = CoBrokerageLabels.parts(CoBrokerage(50, Money(150_000, "XAF")), formatter)

        assertEquals("50 %", parts.share)
        assertEquals(formatter.compactMoney(150_000, "XAF"), parts.amount)
        assertNull(parts.base)
    }

    @Test
    fun `AC3 - the cards and the row show the rounded estimate`() {
        val offer = CoBrokerage(50, Money(123_000, "XAF"), Money(2_940_000, "XAF"))

        assertEquals(
            CoBrokerageCallout("Co-courtage :", "50 % - " + formatter.compactMoney(123_000, "XAF")),
            CoBrokerageLabels.other(offer, formatter),
        )
        val parts = CoBrokerageLabels.parts(offer, formatter)
        assertEquals(formatter.compactMoney(123_000, "XAF"), parts.amount)
        assertEquals(formatter.compactMoney(2_940_000, "XAF"), parts.base)
    }

    @Test
    fun `the cards read the label then the rate then the amount after a dash`() {
        val offer = CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF"))

        assertEquals(
            CoBrokerageCallout("Votre co-courtage :", "50 % - 150K FCFA"),
            CoBrokerageLabels.own(offer, formatter),
        )
        assertEquals(
            CoBrokerageCallout("Co-courtage :", "50 % - 150K FCFA"),
            CoBrokerageLabels.other(offer, formatter),
        )
        assertEquals(
            CoBrokerageCallout("Co-courtage :", "40 %"),
            CoBrokerageLabels.other(CoBrokerage(40), formatter),
        )
    }
}
