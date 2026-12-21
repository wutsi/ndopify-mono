package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.UpdateMandateVisitFeeRequest
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.refdata.dto.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MandateVisitFeeRulesTest {
    @Test
    fun `AC5 - a negative or non-numeric amount is a field error`() {
        for (value in listOf("-1", "abc", "", " ")) {
            assertEquals(
                mapOf("visitFee" to MandateVisitFeeRules.INVALID),
                MandateVisitFeeRules.errors(MandateVisitFeeForm(visitFee = value)),
                value,
            )
        }
        assertEquals("Indiquez un montant en chiffres, ou 0 pour aucun frais de visite.", MandateVisitFeeRules.INVALID)
    }

    @Test
    fun `AC5 - zero is a valid amount`() {
        assertEquals(emptyMap(), MandateVisitFeeRules.errors(MandateVisitFeeForm(visitFee = "0")))
        assertEquals(0L, MandateVisitFeeRules.amount("0"))
        assertEquals(emptyMap(), MandateVisitFeeRules.errors(MandateVisitFeeForm(visitFee = "5 000")))
        assertEquals(5000L, MandateVisitFeeRules.amount("5\u00A0000"))
    }

    @Test
    fun `AC1 - prefill groups the mandate's fee in full, 0 for none`() {
        val form = MandateVisitFeeRules.prefill(
            MANDATE.copy(visitFee = Money(5000, "XAF"), version = 7),
            FORMATTER,
        )

        assertEquals("5 000", form.visitFee.replace('\u00A0', ' '))
        assertEquals(7L, form.version)
        assertEquals("0", MandateVisitFeeRules.prefill(MANDATE.copy(visitFee = Money()), FORMATTER).visitFee)
    }

    @Test
    fun `AC1 - the request carries the amount in the tenant's currency and the page's version`() {
        assertEquals(
            UpdateMandateVisitFeeRequest(Money(5000, "XAF"), version = 7),
            MandateVisitFeeRules.request(MandateVisitFeeForm(visitFee = "5 000", version = 7), "XAF"),
        )
        assertTrue(
            MandateVisitFeeRules.request(MandateVisitFeeForm(visitFee = "0"), "XAF") ==
                UpdateMandateVisitFeeRequest(Money(0, "XAF"), version = null),
        )
    }
}
