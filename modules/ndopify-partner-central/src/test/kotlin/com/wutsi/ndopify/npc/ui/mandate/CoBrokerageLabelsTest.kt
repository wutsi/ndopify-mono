package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.refdata.dto.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The co-brokerage wording: the share, its estimate and base on the mandate page, and the cards' block. */
class CoBrokerageLabelsTest {
    private val formatter = TenantFixtures.FORMATTER

    @Test
    fun `the value reads the share, the compact amount and the base`() {
        assertEquals(
            "50 % — 6,25M FCFA, sur 250M FCFA",
            CoBrokerageLabels.value(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")), formatter),
        )
    }

    @Test
    fun `without an estimate the value reads the share alone`() {
        assertEquals("50 %", CoBrokerageLabels.value(CoBrokerage(50), formatter))
        assertEquals("0 %", CoBrokerageLabels.value(CoBrokerage(0), formatter))
    }

    @Test
    fun `a zero share with a base reads a zero estimate`() {
        assertEquals(
            "0 % — 0 FCFA, sur 25M FCFA",
            CoBrokerageLabels.value(CoBrokerage(0, Money(0, "XAF"), Money(25_000_000, "XAF")), formatter),
        )
    }

    @Test
    fun `an amount without a base reads the share and the amount`() {
        assertEquals(
            "50 % — 150K FCFA",
            CoBrokerageLabels.value(CoBrokerage(50, Money(150_000, "XAF")), formatter),
        )
    }

    @Test
    fun `the row's parts carry the share, the compact amount and the base`() {
        val parts = CoBrokerageLabels.parts(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")), formatter)

        assertEquals("50 %", parts.share)
        assertEquals(formatter.compactMoney(6_250_000, "XAF"), parts.amount)
        assertEquals(formatter.compactMoney(250_000_000, "XAF"), parts.base)
    }

    @Test
    fun `the cards name whose share it is and lead with the rate`() {
        val offer = CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF"))

        assertEquals(
            CoBrokerageCallout("Votre co-courtage :", "50 %", "— 150K FCFA"),
            CoBrokerageLabels.own(offer, formatter),
        )
        assertEquals(
            CoBrokerageCallout("Co-courtage de l'agent du bien :", "50 %", "— 150K FCFA"),
            CoBrokerageLabels.other(offer, formatter),
        )
        assertEquals(
            CoBrokerageCallout("Co-courtage de l'agent du bien :", "40 %", null),
            CoBrokerageLabels.other(CoBrokerage(40), formatter),
        )
    }

    @Test
    fun `the hint names the estimate's base per type`() {
        assertTrue(CoBrokerageLabels.hint(sale = true).startsWith("Estimé sur le prix du mandat"))
        assertTrue(CoBrokerageLabels.hint(sale = false).startsWith("Estimé sur le loyer du mandat"))
    }
}
