package com.wutsi.ndopify.listing.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A listing's co-brokerage offer: its own mandate share, its contract's rate and its own base. */
class ListingCoBrokerageServiceTest {
    private val contractService = mock<ContractService>()
    private val service = ListingCoBrokerageService(contractService)

    @Test
    fun `offers reads the distinct contract ids in one call`() {
        doReturn(listOf(contract("c-1", "5.00"), contract("c-2", "8.33")))
            .whenever(contractService).findAllByIds(listOf("c-1", "c-2"))

        service.offers(listOf(listing(1, contractId = "c-1"), listing(2, contractId = "c-2"), listing(3, contractId = "c-1")))

        verify(contractService).findAllByIds(listOf("c-1", "c-2"))
    }

    @Test
    fun `a listing without a contract gets the share alone`() {
        val offer = service.offer(listing(1, contractId = null))

        assertEquals(50, offer.rate)
        assertNull(offer.amount)
        assertNull(offer.base)
    }

    @Test
    fun `a sale's base is the mandate's final price once closed`() {
        doReturn(contract("c-1", "5.00")).whenever(contractService).findByIdOrNull("c-1")

        val offer = service.offer(listing(1, contractId = "c-1", finalPrice = 30_000_000))

        assertEquals(750_000, offer.amount!!.amount)
        assertEquals(30_000_000, offer.base!!.amount)
    }

    @Test
    fun `the listing's lease term wins over the mandate's`() {
        doReturn(contract("c-1", "8.33")).whenever(contractService).findByIdOrNull("c-1")

        val offer = service.offer(
            listing(1, contractId = "c-1", type = ListingType.RENTAL, price = 100_000, leaseTerm = 12, mandateLeaseTerm = 6),
        )

        assertEquals(49_980, offer.amount!!.amount)
        assertEquals(1_200_000, offer.base!!.amount)
    }

    @Test
    fun `the mandate's lease term is the fallback`() {
        doReturn(contract("c-1", "8.33")).whenever(contractService).findByIdOrNull("c-1")

        val offer = service.offer(
            listing(1, contractId = "c-1", type = ListingType.RENTAL, price = 100_000, leaseTerm = null, mandateLeaseTerm = 6),
        )

        assertEquals(24_990, offer.amount!!.amount)
        assertEquals(600_000, offer.base!!.amount)
    }

    private fun contract(id: String, rate: String) = ContractEntity(id = id, commissionRatePercent = BigDecimal(rate))

    private fun listing(
        id: Long,
        contractId: String?,
        type: ListingType = ListingType.SALE,
        price: Long = 25_000_000,
        leaseTerm: Int? = null,
        mandateLeaseTerm: Int? = null,
        finalPrice: Long? = null,
    ) = ListingEntity(
        id = id,
        status = ListingStatus.PUBLISHED,
        listingType = type,
        price = price,
        currencyCode = "XAF",
        leaseTerm = leaseTerm,
        mandate = MandateEntity(
            id = 100 + id,
            contractId = contractId,
            listingType = type,
            price = price,
            leaseTerm = mandateLeaseTerm,
            finalPrice = finalPrice,
            currencyCode = "XAF",
            coBrokerageRate = 50,
        ),
    )
}
