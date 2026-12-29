package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.contract.dto.LeaseAgreement
import com.wutsi.ndopify.contract.dto.LeaseAgreementSource
import com.wutsi.ndopify.contract.dto.LeaseChargeBearer
import com.wutsi.ndopify.contract.dto.ProofOfIdentityType
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateContractLabels
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Generates the HTML *Contrat de bail* from `/contract/lease-agreement.mjml`: the parties' identities and contact
 * details, the Property and the lease terms, each formatted in French. The fixed clauses 1–9 keep their numbers when
 * an optional clause is left out, and only the listing Agent's phone number is printed. Must run with `TenantContext`
 * set; callers pass the normalized lease fields.
 */
@Service
class LeaseAgreementContractGenerator(
    private val tenantService: TenantService,
    private val locationService: LocationService,
    private val bodyResolver: MailBodyResolver,
) {
    companion object {
        private const val TEMPLATE = "/contract/lease-agreement.mjml"

        private val PROOF_TYPES = mapOf(
            ProofOfIdentityType.NATIONAL_ID to "Carte nationale d'identité",
            ProofOfIdentityType.PASSPORT to "Passeport",
        )

        private val BEARERS = mapOf(
            LeaseChargeBearer.OWNER to "Propriétaire",
            LeaseChargeBearer.RENTER to "Locataire",
        )

        private val FURNITURES = mapOf(
            FurnitureType.FULLY_FURNISHED to "meublé",
            FurnitureType.UNFURNISHED to "non meublé",
        )
    }

    fun generate(
        mandate: MandateEntity,
        contract: ContractEntity,
        agreement: LeaseAgreement,
        source: LeaseAgreementSource,
    ): String = bodyResolver.resolve(TEMPLATE, context(mandate, contract, agreement, source))

    private fun context(
        mandate: MandateEntity,
        contract: ContractEntity,
        agreement: LeaseAgreement,
        source: LeaseAgreementSource,
    ): Map<String, Any?> {
        val tenant = tenantService.findById(mandate.tenantId!!)
        val formatter = TenantFormatter(tenant)
        val amenities = amenityLabels(mandate)
        val city = locationService.findByIdOrNull(mandate.cityId)?.name ?: ""
        val neighbourhoods = mandate.neighborhoodIds
            .mapNotNull { id -> locationService.findByIdOrNull(id)?.name }
            .joinToString(", ")
            .ifEmpty { null }

        return mapOf(
            // Contract
            "contract_number" to contract.number,
            "contract_date" to formatter.date(contract.createdAt),
            "duration_months" to contract.durationMonths,
            "auto_renewal" to contract.autoRenewal,
            "lease_start_date" to agreement.leaseStartDate?.let { date -> formatter.date(date) },

            // Parties
            "owner_name" to source.owner.name,
            "owner_email" to source.owner.email,
            "owner_id_type" to agreement.ownerIdType?.let { type -> PROOF_TYPES[type] },
            "owner_id_number" to agreement.ownerIdNumber,
            "renter_name" to source.renter.name,
            "renter_email" to source.renter.email,
            "renter_id_type" to agreement.renterIdType?.let { type -> PROOF_TYPES[type] },
            "renter_id_number" to agreement.renterIdNumber,
            "agent_name" to source.agent.name,
            "agent_phone" to formatter.phone(source.agent.phoneNumber),
            "agent_email" to source.agent.email,

            // Property
            "property_type" to MandateContractLabels.propertyType(mandate.propertyType),
            "rooms" to MandateContractLabels.rooms(mandate.rooms),
            "area" to mandate.area,
            "furniture" to mandate.furnitureType?.let { type -> FURNITURES[type] },
            "city" to city,
            "neighbourhoods" to neighbourhoods,
            "has_amenities" to amenities.isNotEmpty(),
            "amenities" to amenities,

            // Terms
            "rent" to rent(source, formatter),
            "advance_rent" to months(source.advanceRent),
            "security_deposit" to months(source.securityDeposit),

            // Clauses
            "permitted_use" to agreement.permittedUse,
            "restrictions" to agreement.restrictions,
            "taxes_bearer" to bearer(agreement.taxesBearer),
            "upkeep_bearer" to bearer(agreement.upkeepBearer),
            "structure_bearer" to bearer(agreement.structureBearer),
            "alterations_bearer" to bearer(agreement.alterationsBearer),
            "utilities_bearer" to bearer(agreement.utilitiesBearer),
            "special_conditions" to agreement.specialConditions,
        )
    }

    // Every checked amenity, in the mandate contract's group order
    private fun amenityLabels(mandate: MandateEntity): List<String> =
        MandateContractLabels.amenityList(
            mandate.waterMeter to MandateContractLabels.WATER_METER,
            mandate.dedicatedWaterMeter to MandateContractLabels.DEDICATED_WATER_METER,
            mandate.waterTank to MandateContractLabels.WATER_TANK,
            mandate.waterWell to MandateContractLabels.WATER_WELL,
            mandate.electricityMeter to MandateContractLabels.ELECTRICITY_METER,
            mandate.dedicatedElectricityMeter to MandateContractLabels.DEDICATED_ELECTRICITY_METER,
            mandate.generatorSet to MandateContractLabels.GENERATOR_SET,
            mandate.solarPanel to MandateContractLabels.SOLAR_PANEL,
            mandate.roadPaved to MandateContractLabels.ROAD_PAVED,
            mandate.trackAccessibleByCar to MandateContractLabels.TRACK_BY_CAR,
            mandate.trackInaccessibleByCar to MandateContractLabels.TRACK_ON_FOOT,
            mandate.securedFenced to MandateContractLabels.SECURED_FENCED,
            mandate.securityGuard to MandateContractLabels.SECURITY_GUARD,
            mandate.videoSurveillance to MandateContractLabels.VIDEO_SURVEILLANCE,
        )

    // Ex: 150 000 XAF / mois
    private fun rent(source: LeaseAgreementSource, formatter: TenantFormatter): String {
        val amount = formatter.money(source.rent.amount, source.rent.currency)
        val periodicity = if (source.rent.periodicity == PeriodicityType.MONTHLY) " / mois" else ""
        return "$amount$periodicity"
    }

    private fun months(value: Int?): String? = value?.takeIf { it > 0 }?.let { "$it mois" }

    private fun bearer(value: LeaseChargeBearer?): String? = value?.let { BEARERS[it] }
}
