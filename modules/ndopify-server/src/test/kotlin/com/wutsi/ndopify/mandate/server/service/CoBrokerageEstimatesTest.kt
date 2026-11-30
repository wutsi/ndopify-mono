package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.refdata.dto.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The co-brokerage estimate: the mandate's own commission (its contract's rate on its base) times the share. */
class CoBrokerageEstimatesTest {
    @Test
    fun `the amount is the commission rate on the base times the share`() {
        assertEquals(
            CoBrokerage(50, Money(625_000, "XAF"), Money(25_000_000, "XAF")),
            CoBrokerageEstimates.of(50, 5.0, 25_000_000, "XAF"),
        )
        assertEquals(
            CoBrokerage(50, Money(49_980, "XAF"), Money(1_200_000, "XAF")),
            CoBrokerageEstimates.of(50, 8.33, 1_200_000, "XAF"),
        )
    }

    @Test
    fun `a zero share computes a zero amount`() {
        assertEquals(
            CoBrokerage(0, Money(0, "XAF"), Money(25_000_000, "XAF")),
            CoBrokerageEstimates.of(0, 5.0, 25_000_000, "XAF"),
        )
    }

    @Test
    fun `no rate, no base nor a currency is the share alone`() {
        for (offer in listOf(
            CoBrokerageEstimates.of(50, null, 25_000_000, "XAF"),
            CoBrokerageEstimates.of(50, 5.0, null, "XAF"),
            CoBrokerageEstimates.of(50, 5.0, 25_000_000, ""),
        )) {
            assertEquals(50, offer.rate)
            assertNull(offer.amount)
            assertNull(offer.base)
        }
    }

    @Test
    fun `a sale's base is its price, the final price once closed`() {
        assertEquals(25_000_000, CoBrokerageEstimates.base(ListingType.SALE, 25_000_000, null, null))
        assertEquals(30_000_000, CoBrokerageEstimates.base(ListingType.SALE, 25_000_000, null, 30_000_000))
        assertNull(CoBrokerageEstimates.base(ListingType.SALE, 0, null, null))
    }

    @Test
    fun `a rental's base is its rent times its lease term`() {
        assertEquals(1_200_000, CoBrokerageEstimates.base(ListingType.RENTAL, 100_000, 12, null))
        assertEquals(1_440_000, CoBrokerageEstimates.base(ListingType.RENTAL, 120_000, 12, 120_000))
        assertNull(CoBrokerageEstimates.base(ListingType.RENTAL, 100_000, null, null))
        assertNull(CoBrokerageEstimates.base(ListingType.RENTAL, 0, 12, null))
    }
}
