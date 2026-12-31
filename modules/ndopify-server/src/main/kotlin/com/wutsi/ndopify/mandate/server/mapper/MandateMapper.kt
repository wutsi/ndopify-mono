package com.wutsi.ndopify.mandate.server.mapper

import com.wutsi.ndopify.mandate.dto.EarnedCommission
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateSummary
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateNationality
import com.wutsi.ndopify.refdata.dto.Money
import org.springframework.stereotype.Service

/**
 * The mandate's API views. [Mandate.expat] and [MandateSummary.expat] are derived from the nationality and
 * [tenantCountry] ([MandateNationality.isExpat]); the nationality itself is only in [Mandate], and only when
 * [withNationality] (the caller may see it, `MandateAccessService.canSeeNationality`).
 */
@Service
class MandateMapper {
    fun toMandate(
        entity: MandateEntity,
        visitFee: Money = Money(),
        tenantCountry: String? = null,
        withNationality: Boolean = false,
        earnedCommission: EarnedCommissionEntity? = null,
    ): Mandate {
        return Mandate(
            id = entity.id ?: -1,
            customerId = entity.customerId,
            agentId = entity.agentId,
            contractId = entity.contractId,
            visitFee = visitFee,
            originListingId = entity.originListingId,
            propertyCategory = entity.propertyCategory,
            status = entity.status,
            mandateType = entity.mandateType,
            listingType = entity.listingType,
            financingType = entity.financingType,
            titleDocuments = entity.titleDocuments,
            ownershipDocuments = entity.ownershipDocuments,
            cityId = entity.cityId,
            neighborhoodIds = entity.neighborhoodIds,
            propertyType = entity.propertyType,
            furnitureType = entity.furnitureType,
            rooms = entity.rooms,
            parkings = entity.parkings,
            area = entity.area,
            levels = entity.levels,
            units = entity.units,
            waterMeter = entity.waterMeter,
            dedicatedWaterMeter = entity.dedicatedWaterMeter,
            waterTank = entity.waterTank,
            waterWell = entity.waterWell,
            electricityMeter = entity.electricityMeter,
            dedicatedElectricityMeter = entity.dedicatedElectricityMeter,
            generatorSet = entity.generatorSet,
            solarPanel = entity.solarPanel,
            roadPaved = entity.roadPaved,
            trackAccessibleByCar = entity.trackAccessibleByCar,
            trackInaccessibleByCar = entity.trackInaccessibleByCar,
            securedFenced = entity.securedFenced,
            securityGuard = entity.securityGuard,
            videoSurveillance = entity.videoSurveillance,
            price = toPrice(entity),
            securityDeposit = entity.securityDeposit,
            advanceRent = entity.advanceRent,
            leaseTerm = entity.leaseTerm,
            noticePeriod = entity.noticePeriod,
            movingPeriod = entity.movingPeriod,
            availableFrom = entity.availableFrom,
            preferredContactPeriod = entity.preferredContactPeriod,
            nationality = entity.nationality.takeIf { withNationality },
            expat = MandateNationality.isExpat(entity.nationality, tenantCountry),
            comments = entity.comments,
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
            approvedAt = entity.approvedAt,
            closedAt = entity.closedAt,
            age = entity.age,
            finalPrice = entity.finalPrice,
            dealOfferId = entity.dealOfferId,
            dealMatchId = entity.dealMatchId,
            dealOutside = entity.dealOutside,
            earnedCommission = earnedCommission?.let { toEarnedCommission(it) },
            cancellationCode = entity.cancellationCode,
            cancellationReason = entity.cancellationReason,
            version = entity.version ?: 0,
        )
    }

    fun toMandateSummary(entity: MandateEntity, tenantCountry: String? = null): MandateSummary {
        return MandateSummary(
            id = entity.id ?: -1,
            customerId = entity.customerId,
            agentId = entity.agentId,
            status = entity.status,
            mandateType = entity.mandateType,
            listingType = entity.listingType,
            propertyCategory = entity.propertyCategory,
            propertyType = entity.propertyType,
            cityId = entity.cityId,
            neighborhoodIds = entity.neighborhoodIds,
            furnitureType = entity.furnitureType,
            rooms = entity.rooms,
            parkings = entity.parkings,
            area = entity.area,
            waterMeter = entity.waterMeter,
            dedicatedWaterMeter = entity.dedicatedWaterMeter,
            waterTank = entity.waterTank,
            waterWell = entity.waterWell,
            electricityMeter = entity.electricityMeter,
            dedicatedElectricityMeter = entity.dedicatedElectricityMeter,
            generatorSet = entity.generatorSet,
            solarPanel = entity.solarPanel,
            roadPaved = entity.roadPaved,
            trackAccessibleByCar = entity.trackAccessibleByCar,
            trackInaccessibleByCar = entity.trackInaccessibleByCar,
            securedFenced = entity.securedFenced,
            securityGuard = entity.securityGuard,
            videoSurveillance = entity.videoSurveillance,
            price = toPrice(entity),
            movingPeriod = entity.movingPeriod,
            availableFrom = entity.availableFrom,
            expat = MandateNationality.isExpat(entity.nationality, tenantCountry),
            contractId = entity.contractId,
            closedAt = entity.closedAt,
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
        )
    }

    /**
     * The recorded closing figures (#941, PRD-009 §7) as a closed Mandate's Agent reads them (#942): the contract's
     * Commission rate, the Mandate's own rounded Commission, the Deal's base and lease term, the Co-brokerage rate and
     * share when two Agents shared the Deal, and the Earned commission.
     */
    fun toEarnedCommission(entity: EarnedCommissionEntity): EarnedCommission {
        val currency = entity.currencyCode
        return EarnedCommission(
            rate = entity.commissionRate.toDouble(),
            commission = Money(entity.commissionAmount, currency),
            base = Money(entity.base, currency),
            leaseTerm = entity.leaseTerm,
            coBrokerageRate = entity.coBrokerageRate,
            coBrokerageShare = entity.coBrokerageShare?.let { Money(it, currency) },
            earned = Money(entity.earnedAmount, currency),
        )
    }

    private fun toPrice(entity: MandateEntity): Money {
        return Money(
            amount = entity.price,
            currency = entity.currencyCode,
            periodicity = entity.pricePeriodicityType,
        )
    }
}
