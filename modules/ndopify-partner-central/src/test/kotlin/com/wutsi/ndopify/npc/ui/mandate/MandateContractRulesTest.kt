package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.RequestMandateApprovalRequest
import com.wutsi.ndopify.refdata.dto.Money
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateContractRulesTest {
    @Test
    fun `prefill - from the contract, or 6 months and the default commission`() {
        assertEquals(
            MandateContractForm("3", "5"),
            MandateContractRules.prefill(Contract(durationMonths = 3), ",", sale = true),
        )
        assertEquals(MandateContractForm("6", "5"), MandateContractRules.prefill(null, ",", sale = true))
        assertEquals(MandateContractForm("6", "8,33"), MandateContractRules.prefill(null, ",", sale = false))
        // Set through the API, outside the page's range: kept as is
        assertEquals(
            MandateContractForm("24", "5"),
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
    fun `errors - duration 1 to 12`() {
        assertEquals(emptyMap(), MandateContractRules.errors(MandateContractForm("6", "5")))
        assertTrue(MandateContractRules.errors(MandateContractForm("0", "5")).containsKey("durationMonths"))
        assertTrue(MandateContractRules.errors(MandateContractForm("13", "5")).containsKey("durationMonths"))
        assertTrue(MandateContractRules.errors(MandateContractForm("abc", "5")).containsKey("durationMonths"))
        assertEquals(emptyMap(), MandateContractRules.errors(MandateContractForm("24", "5"), currentDuration = 24))
        assertTrue(
            MandateContractRules.errors(MandateContractForm("25", "5"), currentDuration = 24)
                .containsKey("durationMonths"),
        )
    }

    @Test
    fun `errors - the rate is checked whatever the mandate's type`() {
        assertEquals(emptyMap(), MandateContractRules.errors(MandateContractForm("6", "5"), sale = true))
        assertEquals(emptyMap(), MandateContractRules.errors(MandateContractForm("6", "8,33"), sale = false))
        assertEquals(emptyMap(), MandateContractRules.errors(MandateContractForm("6", "8.33"), sale = false))
        for (invalid in listOf("", "0", "21", "-1", "8,333", "abc", "1,2,3")) {
            assertTrue(
                MandateContractRules.errors(MandateContractForm("6", invalid), sale = true)
                    .containsKey("commissionRate"),
                invalid,
            )
            assertTrue(
                MandateContractRules.errors(MandateContractForm("6", invalid), sale = false)
                    .containsKey("commissionRate"),
                invalid,
            )
        }
    }

    @Test
    fun `AC7 - the contract request sends no visit fee`() {
        val request = MandateContractRules.request(MandateContractForm("3", "8,33"))

        assertEquals(RequestMandateApprovalRequest(3, null, 8.33, false), request)
        assertNull(request.visitFee)
    }

    @Test
    fun `AC3 - prefill and request carry auto-renewal, off by default`() {
        assertEquals(
            MandateContractForm("3", "5", autoRenewal = true),
            MandateContractRules.prefill(Contract(durationMonths = 3, autoRenewal = true), ",", sale = true),
        )
        assertEquals(false, MandateContractRules.prefill(null, ",", sale = true).autoRenewal)
        assertEquals(true, MandateContractRules.request(MandateContractForm("3", "5", autoRenewal = true)).autoRenewal)
        assertEquals(false, MandateContractRules.request(MandateContractForm("3", "5")).autoRenewal)
    }

    @Test
    fun `request - the rate is sent for a rental too`() {
        assertEquals(
            7.0,
            MandateContractRules.request(MandateContractForm("6", "7")).commissionRate,
        )
        assertEquals(
            8.33,
            MandateContractRules.request(MandateContractForm("6", "8,33")).commissionRate,
        )
    }

    @Test
    fun `base - a sale's price, a rental's rent over its lease term`() {
        val sale = Mandate(listingType = ListingType.SALE, price = Money(250_000_000, "XAF"))
        assertEquals(250_000_000, MandateContractRules.base(sale))
        assertEquals(240_000_000, MandateContractRules.base(sale.copy(finalPrice = 240_000_000)))
        val rental = Mandate(listingType = ListingType.RENTAL, price = Money(120_000, "XAF"), leaseTerm = 12)
        assertEquals(1_440_000, MandateContractRules.base(rental))
    }

    @Test
    fun `base - none without a price, nor for a rental without a lease term`() {
        assertNull(MandateContractRules.base(Mandate(listingType = ListingType.SALE)))
        assertNull(MandateContractRules.base(Mandate(listingType = ListingType.RENTAL, price = Money(120_000, "XAF"))))
        assertNull(
            MandateContractRules.base(
                Mandate(listingType = ListingType.RENTAL, price = Money(120_000, "XAF"), leaseTerm = 0),
            ),
        )
    }

    @Test
    fun `AC2 - estimate - the typed rate of the base, rounded half-up to the nearest 1 000`() {
        assertEquals(12_500_000, MandateContractRules.estimate("5", 250_000_000))
        assertEquals(120_000, MandateContractRules.estimate("8,33", 1_440_000))
        assertEquals(120_000, MandateContractRules.estimate("8.33", 1_440_000))
        // PRD-009 §5.6: 245 000 × 12 at 8,33 % = 244 902 → 245 000
        assertEquals(245_000, MandateContractRules.estimate("8,33", 2_940_000))
        assertEquals(2_000, MandateContractRules.estimate("5", 30_000))
        assertEquals(1_000, MandateContractRules.estimate("1", 50))
    }

    @Test
    fun `AC1 - commission - the contract rate on the base, rounded half-up to the nearest 1 000`() {
        assertEquals(245_000, MandateContractRules.commission(8.33, 2_940_000))
        assertEquals(2_000, MandateContractRules.roundCommission(BigDecimal("1500")))
        assertEquals(1_000, MandateContractRules.roundCommission(BigDecimal("500")))
        assertEquals(0, MandateContractRules.roundCommission(BigDecimal("0")))
    }

    @Test
    fun `estimate - none without a base or for an invalid rate`() {
        assertNull(MandateContractRules.estimate("5", null))
        for (invalid in listOf("", "0", "21", "8,333", "abc")) {
            assertNull(MandateContractRules.estimate(invalid, 250_000_000), invalid)
        }
    }
}
