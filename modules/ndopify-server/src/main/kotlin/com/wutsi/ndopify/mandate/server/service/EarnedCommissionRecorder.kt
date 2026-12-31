package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.server.dao.EarnedCommissionRepository
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.util.Date

/**
 * Records each closed mandate's agent's Earned commission when an accepted Offer closes (#941, PRD-009 §5.1): the
 * mandate contract's rate on the accepted Offer's base (the final sale price, or on a rental its rent × the Offer's
 * lease term), rounded by [CommissionAmounts]. When two agents shared the Deal (the listing mandate's agent is not the
 * search mandate's), the listing mandate records its Co-brokerage share — its co-brokerage rate applied to the listing
 * agent's rounded Commission, rounded by the same rule — and each agent earns its own Commission less the share it
 * owes or plus the share it receives; a same-agent close records no share. A mandate whose contract states no rate
 * records none, and a recorded row is never updated.
 *
 * Called by `OfferCloseService.close` inside its closing transaction, so a refused or rolled-back closing records
 * nothing.
 */
@Service
class EarnedCommissionRecorder(
    private val dao: EarnedCommissionRepository,
    private val contractService: ContractService,
) {
    fun record(
        searchMandate: MandateEntity,
        listingMandate: MandateEntity,
        price: Long,
        leaseTerm: Int?,
        currencyCode: String,
        closedAt: Date,
    ) {
        val listingType = searchMandate.listingType
        val base = CoBrokerageEstimates.base(listingType, price, leaseTerm, finalPrice = null)
        if (base == null || currencyCode.isBlank()) {
            return
        }
        val coBrokered = listingMandate.agentId != null &&
            searchMandate.agentId != null &&
            listingMandate.agentId != searchMandate.agentId
        val listingRate = rate(listingMandate)
        val searchRate = rate(searchMandate)
        val listingCommission = listingRate?.let { CommissionAmounts.commission(it.toDouble(), base) }
        val searchCommission = searchRate?.let { CommissionAmounts.commission(it.toDouble(), base) }
        val share = if (coBrokered && listingCommission != null) {
            CommissionAmounts.share(listingCommission, listingMandate.coBrokerageRate)
        } else {
            null
        }
        val coBrokerageRate = if (coBrokered) listingMandate.coBrokerageRate else null
        val term = leaseTerm?.takeIf { listingType == ListingType.RENTAL }

        if (listingRate != null && listingCommission != null && listingMandate.agentId != null) {
            save(
                mandate = listingMandate,
                rate = listingRate,
                base = base,
                leaseTerm = term,
                currencyCode = currencyCode,
                commissionAmount = listingCommission,
                coBrokerageRate = coBrokerageRate,
                coBrokerageShare = share,
                earnedAmount = listingCommission - (share ?: 0),
                closedAt = closedAt,
            )
        }
        if (searchRate != null && searchCommission != null && searchMandate.agentId != null) {
            save(
                mandate = searchMandate,
                rate = searchRate,
                base = base,
                leaseTerm = term,
                currencyCode = currencyCode,
                commissionAmount = searchCommission,
                coBrokerageRate = coBrokerageRate,
                coBrokerageShare = share,
                earnedAmount = searchCommission + (share ?: 0),
                closedAt = closedAt,
            )
        }
    }

    private fun rate(mandate: MandateEntity): BigDecimal? =
        mandate.contractId?.let { contractService.findByIdOrNull(it)?.successCommissionRate }

    private fun save(
        mandate: MandateEntity,
        rate: BigDecimal,
        base: Long,
        leaseTerm: Int?,
        currencyCode: String,
        commissionAmount: Long,
        coBrokerageRate: Int?,
        coBrokerageShare: Long?,
        earnedAmount: Long,
        closedAt: Date,
    ) {
        dao.save(
            EarnedCommissionEntity(
                mandateId = mandate.id!!,
                agentId = mandate.agentId!!,
                listingType = mandate.listingType,
                closedAt = closedAt,
                commissionRate = rate,
                base = base,
                leaseTerm = leaseTerm,
                currencyCode = currencyCode,
                commissionAmount = commissionAmount,
                coBrokerageRate = coBrokerageRate,
                coBrokerageShare = coBrokerageShare,
                earnedAmount = earnedAmount,
            ),
        )
    }
}
