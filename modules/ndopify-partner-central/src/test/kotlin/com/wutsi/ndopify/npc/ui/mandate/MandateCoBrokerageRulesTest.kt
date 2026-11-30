package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.UpdateMandateCoBrokerageRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The co-brokerage form's rules: a whole number 0..50, one French error, every answer kept. */
class MandateCoBrokerageRulesTest {
    @Test
    fun `a whole number from 0 to 50 is accepted`() {
        assertEquals(0, MandateCoBrokerageRules.rate("0"))
        assertEquals(50, MandateCoBrokerageRules.rate("50"))
        assertEquals(30, MandateCoBrokerageRules.rate(" 30 "))
    }

    @Test
    fun `a blank, a decimal or an out-of-range value is refused`() {
        for (value in listOf("", "50,5", "51", "-1", "abc")) {
            assertNull(MandateCoBrokerageRules.rate(value), value)
        }
    }

    @Test
    fun `a wrong value is one field error`() {
        assertEquals(
            mapOf("rate" to "Indiquez un nombre entier de 0 à 50."),
            MandateCoBrokerageRules.errors(MandateCoBrokerageForm(rate = "51")),
        )
        assertTrue(MandateCoBrokerageRules.errors(MandateCoBrokerageForm(rate = "50")).isEmpty())
    }

    @Test
    fun `the form is pre-filled from the offer, else the default`() {
        assertEquals("40", MandateCoBrokerageRules.prefill(CoBrokerage(40)).rate)
        assertEquals("50", MandateCoBrokerageRules.prefill(null).rate)
    }

    @Test
    fun `the request carries the share and the mandate's version`() {
        assertEquals(
            UpdateMandateCoBrokerageRequest(rate = 30, version = 4),
            MandateCoBrokerageRules.request(MandateCoBrokerageForm(rate = "30"), 4),
        )
    }
}
