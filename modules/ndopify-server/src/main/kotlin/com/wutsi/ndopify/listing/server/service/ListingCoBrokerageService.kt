package com.wutsi.ndopify.listing.server.service

import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.listing.dto.ListingCoBrokerage
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.server.service.CoBrokerageEstimates
import org.springframework.stereotype.Service

/**
 * What another agent earns on a listing: the listing's mandate share, its contract's success commission and the
 * listing's own base (its price, or its rent × its lease term, falling back to the mandate's). An estimate is null when
 * a figure is missing; the read never fails for it.
 */
@Service
class ListingCoBrokerageService(
    private val contractService: ContractService,
) {
    /** The offers of several listings, their contracts read in one batch (never one query per row). */
    fun offers(listings: Collection<ListingEntity>): List<ListingCoBrokerage> {
        val contracts = contractService
            .findAllByIds(listings.mapNotNull { it.mandate.contractId }.distinct())
            .associateBy { it.id }
        return listings.map { listing ->
            ListingCoBrokerage(listing.id ?: -1, offer(listing, contracts[listing.mandate.contractId]))
        }
    }

    fun offer(listing: ListingEntity): CoBrokerage =
        offer(listing, listing.mandate.contractId?.let { contractService.findByIdOrNull(it) })

    private fun offer(listing: ListingEntity, contract: ContractEntity?): CoBrokerage {
        val mandate = listing.mandate
        val base = CoBrokerageEstimates.base(
            listing.listingType,
            listing.price,
            listing.leaseTerm ?: mandate.leaseTerm,
            mandate.finalPrice,
        )
        return CoBrokerageEstimates.of(
            mandate.coBrokerageRate,
            contract?.successCommissionRate?.toDouble(),
            base,
            listing.currencyCode,
        )
    }
}
