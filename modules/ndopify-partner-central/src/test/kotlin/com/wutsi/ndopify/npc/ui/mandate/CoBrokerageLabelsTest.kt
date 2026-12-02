package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.refdata.dto.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
        assertTrue(CoBrokerageLabels.hint(leaseTerm = null).startsWith("Estimé sur le prix du mandat"))
        assertTrue(CoBrokerageLabels.hint(leaseTerm = 12).startsWith("Estimé sur 12\u00A0mois de loyer"))
    }

    @Test
    fun `a frozen row names the publication and keeps the estimate caveat`() {
        assertEquals(
            "Le co-courtage est figé depuis la publication de l'annonce.",
            CoBrokerageLabels.frozen(hasAmount = false),
        )
        assertEquals(
            "Le co-courtage est figé depuis la publication de l'annonce ; le montant reste une estimation.",
            CoBrokerageLabels.frozen(hasAmount = true),
        )
    }
}
