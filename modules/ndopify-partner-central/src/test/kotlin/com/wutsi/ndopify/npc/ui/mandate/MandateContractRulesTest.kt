package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.mandate.dto.RequestMandateApprovalRequest
import com.wutsi.ndopify.refdata.dto.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MandateContractRulesTest {
    @Test
    fun `prefill - from the contract, or 6 months and no fee`() {
        assertEquals(
            MandateContractForm("3", "5000", "5"),
            MandateContractRules.prefill(Contract(durationMonths = 3, visitFee = Money(5000, "XAF")), ",", sale = true),
        )
        assertEquals(MandateContractForm("6", "0", "5"), MandateContractRules.prefill(null, ",", sale = true))
        assertEquals(MandateContractForm("6", "0", "8,33"), MandateContractRules.prefill(null, ",", sale = false))
        // Set through the API, outside the page's range: kept as is
        assertEquals(
            MandateContractForm("24", "0", "5"),
            MandateContractRules.prefill(Contract(durationMonths = 24), ",", sale = true),
        )
    }

    @Test
    fun `prefill - a rental opens on the rental default`() {
        assertEquals(
            "8,33",
            MandateContractRules.prefill(null, ",", sale = false).commissionRate,
        )
    }

    @Test
    fun `prefill - a sale opens on the sale default`() {
        assertEquals("5", MandateContractRules.prefill(null, ",", sale = true).commissionRate)
    }

    @Test
    fun `prefill - a contract's decimal rate`() {
        assertEquals(
            "10",
            MandateContractRules.prefill(Contract(commissionRate = 10.0), ",", sale = false).commissionRate,
        )
        assertEquals(
            "8,33",
            MandateContractRules.prefill(Contract(commissionRate = 8.33), ",", sale = false).commissionRate,
        )
    }

    @Test
    fun `months - 1 to 12, plus the contract's own duration when it is outside`() {
        assertEquals((1..12).toList(), MandateContractRules.months(null))
        assertEquals((1..12).toList() + 24, MandateContractRules.months(Contract(durationMonths = 24)))
    }

    @Test
    fun `errors - duration 1 to 12 and a whole amount`() {
        assertEquals(emptyMap(), MandateContractRules.errors(MandateContractForm("6", "5 000", "5")))
        assertTrue(MandateContractRules.errors(MandateContractForm("0", "0", "5")).containsKey("durationMonths"))
        assertTrue(MandateContractRules.errors(MandateContractForm("13", "0", "5")).containsKey("durationMonths"))
        assertTrue(MandateContractRules.errors(MandateContractForm("abc", "0", "5")).containsKey("durationMonths"))
        assertEquals(emptyMap(), MandateContractRules.errors(MandateContractForm("24", "0", "5"), currentDuration = 24))
        assertTrue(
            MandateContractRules.errors(MandateContractForm("25", "0", "5"), currentDuration = 24)
                .containsKey("durationMonths"),
        )
        assertTrue(MandateContractRules.errors(MandateContractForm("6", "abc", "5")).containsKey("visitFee"))
        assertTrue(MandateContractRules.errors(MandateContractForm("6", "-1", "5")).containsKey("visitFee"))
        assertTrue(MandateContractRules.errors(MandateContractForm("6", "1.5", "5")).containsKey("visitFee"))
        assertEquals(emptyMap(), MandateContractRules.errors(MandateContractForm("6", "", "5")))
    }

    @Test
    fun `errors - the rate is checked whatever the mandate's type`() {
        assertEquals(emptyMap(), MandateContractRules.errors(MandateContractForm("6", "0", "5"), sale = true))
        assertEquals(emptyMap(), MandateContractRules.errors(MandateContractForm("6", "0", "8,33"), sale = false))
        assertEquals(emptyMap(), MandateContractRules.errors(MandateContractForm("6", "0", "8.33"), sale = false))
        for (invalid in listOf("", "0", "21", "-1", "8,333", "abc", "1,2,3")) {
            assertTrue(
                MandateContractRules.errors(MandateContractForm("6", "0", invalid), sale = true)
                    .containsKey("commissionRate"),
                invalid,
            )
            assertTrue(
                MandateContractRules.errors(MandateContractForm("6", "0", invalid), sale = false)
                    .containsKey("commissionRate"),
                invalid,
            )
        }
    }

    @Test
    fun `request - a blank fee is zero, in the tenant currency`() {
        assertEquals(
            RequestMandateApprovalRequest(3, Money(5000, "XAF"), null),
            MandateContractRules.request(MandateContractForm("3", "5 000"), "XAF"),
        )
        assertEquals(Money(0, "XAF"), MandateContractRules.request(MandateContractForm("6", "", "5"), "XAF").visitFee)
    }

    @Test
    fun `request - the rate is sent for a rental too`() {
        assertEquals(
            7.0,
            MandateContractRules.request(MandateContractForm("6", "0", "7"), "XAF", sale = true).commissionRate,
        )
        assertEquals(
            8.33,
            MandateContractRules.request(MandateContractForm("6", "0", "8,33"), "XAF", sale = false).commissionRate,
        )
    }
}
