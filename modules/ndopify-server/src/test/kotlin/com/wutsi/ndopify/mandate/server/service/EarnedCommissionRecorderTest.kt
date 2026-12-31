package com.wutsi.ndopify.mandate.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.dao.EarnedCommissionRepository
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import java.math.BigDecimal
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The closing record: each closed mandate's Earned commission from the accepted Offer's facts (PRD-009 §5.1). */
class EarnedCommissionRecorderTest {
    private val dao = mock<EarnedCommissionRepository>()
    private val contractService = mock<ContractService>()
    private val recorder = EarnedCommissionRecorder(dao, contractService)

    private val now = Date(1_800_000_000_000L)
    private val search = MandateEntity(
        id = 1L,
        agentId = 20L,
        contractId = "c-1",
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
    )
    private val listing = MandateEntity(
        id = 20L,
        agentId = 30L,
        contractId = "c-20",
        mandateType = MandateType.LISTING,
        listingType = ListingType.RENTAL,
        coBrokerageRate = 50,
    )

    @BeforeTest
    fun setUp() {
        doAnswer { it.getArgument<EarnedCommissionEntity>(0) }.whenever(dao).save(any())
        doReturn(ContractEntity(id = "c-1", commissionRatePercent = BigDecimal("8.33")))
            .whenever(contractService).findByIdOrNull("c-1")
        doReturn(ContractEntity(id = "c-20", commissionRatePercent = BigDecimal("8.33")))
            .whenever(contractService).findByIdOrNull("c-20")
    }

    private fun saved(times: Int = 2): List<EarnedCommissionEntity> {
        val captor = argumentCaptor<EarnedCommissionEntity>()
        verify(dao, times(times)).save(captor.capture())
        return captor.allValues
    }

    @Test
    fun `AC1 - records both closed mandates from the accepted offer's facts`() {
        recorder.record(search, listing, price = 245_000, leaseTerm = 12, currencyCode = "XAF", closedAt = now)

        val byMandate = saved().associateBy { it.mandateId }
        val searchRecord = byMandate.getValue(1L)
        val listingRecord = byMandate.getValue(20L)

        // 245 000 x 12 = 2 940 000 at 8,33 % = 244 902 -> 245 000; 50 % = 122 500 -> 123 000
        assertEquals(2_940_000, searchRecord.base)
        assertEquals(12, searchRecord.leaseTerm)
        assertEquals("XAF", searchRecord.currencyCode)
        assertEquals(BigDecimal("8.33"), searchRecord.commissionRate)
        assertEquals(245_000, searchRecord.commissionAmount)
        assertEquals(50, searchRecord.coBrokerageRate)
        assertEquals(123_000, searchRecord.coBrokerageShare)
        assertEquals(368_000, searchRecord.earnedAmount)
        assertEquals(20L, searchRecord.agentId)
        assertEquals(ListingType.RENTAL, searchRecord.listingType)
        assertEquals(now, searchRecord.closedAt)

        assertEquals(245_000, listingRecord.commissionAmount)
        assertEquals(123_000, listingRecord.coBrokerageShare)
        assertEquals(122_000, listingRecord.earnedAmount)
        assertEquals(30L, listingRecord.agentId)
    }

    @Test
    fun `AC1 - a sale's base is the final sale price and no lease term is stored`() {
        val saleSearch = search.copy(listingType = ListingType.SALE, contractId = "c-5")
        val saleListing = listing.copy(listingType = ListingType.SALE, contractId = "c-17")
        doReturn(ContractEntity(id = "c-5", commissionRatePercent = BigDecimal("5")))
            .whenever(contractService).findByIdOrNull("c-5")
        doReturn(ContractEntity(id = "c-17", commissionRatePercent = BigDecimal("5")))
            .whenever(contractService).findByIdOrNull("c-17")

        recorder.record(saleSearch, saleListing, price = 240_000_000, leaseTerm = null, currencyCode = "XAF", closedAt = now)

        val record = saved().first { it.mandateId == 1L }
        assertEquals(240_000_000, record.base)
        assertNull(record.leaseTerm)
        assertEquals(12_000_000, record.commissionAmount)
    }

    @Test
    fun `AC1 - the offer's price is the base, not the mandate's own price`() {
        // The mandate's own price is a different 90 000 000; 1 200 000 x 12 at 5 % = 720 000; 50 % = 360 000
        val owned = search.copy(price = 90_000_000, leaseTerm = 12, contractId = "c-5")
        doReturn(ContractEntity(id = "c-5", commissionRatePercent = BigDecimal("5")))
            .whenever(contractService).findByIdOrNull("c-5")

        recorder.record(
            owned,
            listing.copy(contractId = "c-5"),
            price = 1_200_000,
            leaseTerm = 12,
            currencyCode = "XAF",
            closedAt = now,
        )

        val record = saved().first { it.mandateId == 1L }
        assertEquals(1_200_000 * 12, record.base)
        assertEquals(720_000, record.commissionAmount)
        assertEquals(360_000, record.coBrokerageShare)
        assertEquals(1_080_000, record.earnedAmount)
    }

    @Test
    fun `AC1 - a same-agent close records no share and no co-brokerage rate`() {
        val sameListing = listing.copy(agentId = 20L, contractId = "c-1")

        recorder.record(search, sameListing, price = 245_000, leaseTerm = 12, currencyCode = "XAF", closedAt = now)

        saved().forEach { record ->
            assertEquals(245_000, record.commissionAmount)
            assertEquals(245_000, record.earnedAmount)
            assertNull(record.coBrokerageRate)
            assertNull(record.coBrokerageShare)
        }
    }

    @Test
    fun `AC1 - a positive Commission never rounds below 1 000`() {
        val floorSearch = search.copy(listingType = ListingType.SALE, contractId = "c-floor")
        doReturn(ContractEntity(id = "c-floor", commissionRatePercent = BigDecimal("1")))
            .whenever(contractService).findByIdOrNull("c-floor")

        recorder.record(
            floorSearch,
            listing.copy(listingType = ListingType.SALE, contractId = null),
            price = 50_000,
            leaseTerm = null,
            currencyCode = "XAF",
            closedAt = now,
        )

        // 1 % of 50 000 = 500 -> 1 000
        assertEquals(1_000, saved(1).single().commissionAmount)
    }

    @Test
    fun `AC2 - a mandate whose contract states no rate records none`() {
        // A chat-onboarded listing: no contract at all; its search mandate still records its own
        recorder.record(search, listing.copy(contractId = null), price = 245_000, leaseTerm = 12, currencyCode = "XAF", closedAt = now)

        val records = saved(1)
        assertEquals(listOf(1L), records.map { it.mandateId })
        // Co-brokered, but the listing states no rate: no share to owe or receive
        assertEquals(50, records.single().coBrokerageRate)
        assertNull(records.single().coBrokerageShare)
        assertEquals(245_000, records.single().earnedAmount)
    }

    @Test
    fun `AC2 - neither mandate has a rate - nothing is recorded`() {
        recorder.record(
            search.copy(contractId = null),
            listing.copy(contractId = null),
            price = 245_000,
            leaseTerm = 12,
            currencyCode = "XAF",
            closedAt = now,
        )

        verify(dao, never()).save(any())
    }
}
