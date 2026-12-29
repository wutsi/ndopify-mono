package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service
import java.math.BigDecimal

/**
 * Generates the HTML content of a mandate's contract, from its MJML template under `/mandate/contract/`. Every value
 * is formatted here, in French: the templates only print them, and leave out the criteria the mandate doesn't set.
 * Must run with `TenantContext` set, since it loads the mandate's customer and agent.
 */
@Service
class MandateContractGenerator(
    private val tenantService: TenantService,
    private val customerService: CustomerService,
    private val agentService: AgentService,
    private val locationService: LocationService,
    private val bodyResolver: MailBodyResolver,
) {
    companion object {
        private val TEMPLATES = mapOf(
            MandateType.SEARCH to "/mandate/contract/search.mjml",
            MandateType.LISTING to "/mandate/contract/listing.mjml",
        )

        private val SALE_TEMPLATES = mapOf(
            MandateType.SEARCH to "/mandate/contract/search_sale.mjml",
            MandateType.LISTING to "/mandate/contract/listing_sale.mjml",
        )

        private val CATEGORIES = mapOf(
            PropertyCategory.RESIDENTIAL to "Résidentiel",
            PropertyCategory.COMMERCIAL to "Commercial",
        )

        private val FURNITURES = mapOf(
            FurnitureType.FULLY_FURNISHED to "Oui",
            FurnitureType.UNFURNISHED to "Non",
        )

        private val PARKINGS = mapOf(
            "0" to "Sans parking",
            "1" to "1 place de parking",
            "2" to "2 places de parking",
            "3+" to "3 places de parking et +",
        )

        private val MOVING_PERIODS = mapOf(
            MovingPeriod.WITHIN_1_MONTH to "Dans moins d'1 mois",
            MovingPeriod.WITHIN_3_MONTHS to "Dans 1 à 3 mois",
            MovingPeriod.AFTER_3_MONTHS to "Dans plus de 3 mois",
        )

        private val CONTACT_PERIODS = mapOf(
            ContactPeriodType.MORNING to "Le matin",
            ContactPeriodType.AFTERNOON to "L'après-midi",
            ContactPeriodType.EVENING to "Le soir",
        )

        private val PERIODICITIES = mapOf(
            PeriodicityType.DAILY to "jour",
            PeriodicityType.WEEKLY to "semaine",
            PeriodicityType.MONTHLY to "mois",
            PeriodicityType.QUARTERLY to "trimestre",
            PeriodicityType.YEARLY to "an",
        )
    }

    fun generate(mandate: MandateEntity, contract: ContractEntity): String {
        // A sale mandate has its own document; a rental, and a legacy mandate whose listing type is unknown, keep theirs
        val templates = if (mandate.listingType == ListingType.SALE) SALE_TEMPLATES else TEMPLATES
        val path = templates[mandate.mandateType]
            ?: throw IllegalArgumentException("No contract template for the mandates ${mandate.mandateType}")
        return bodyResolver.resolve(path, context(mandate, contract))
    }

    private fun context(mandate: MandateEntity, contract: ContractEntity): Map<String, Any?> {
        val tenant = tenantService.findById(mandate.tenantId!!)
        val formatter = TenantFormatter(tenant) // Dates as the parties read them
        val customer = customerService.findById(mandate.customerId)
        val agent = mandate.agentId?.let { id -> agentService.findById(id) }

        // A building sold as a whole is worded by its storeys and its units, never by its rooms, its parkings nor its
        // utilities (AC 9): neither wizard asks them, and a legacy row's — or an interest-seeded search's — stored
        // values must not be printed either
        val soldBuilding = mandate.listingType == ListingType.SALE && mandate.propertyType == PropertyType.BUILDING
        val rooms = MandateContractLabels.rooms(mandate.rooms).takeUnless { soldBuilding }
        val parkings = mandate.parkings?.let { PARKINGS[it] ?: it.ifBlank { null } }.takeUnless { soldBuilding }
        val water = MandateContractLabels.amenities(
            mandate.waterMeter to MandateContractLabels.WATER_METER,
            mandate.dedicatedWaterMeter to MandateContractLabels.DEDICATED_WATER_METER,
            mandate.waterTank to MandateContractLabels.WATER_TANK,
            mandate.waterWell to MandateContractLabels.WATER_WELL,
        ).takeUnless { soldBuilding }
        val electricity = MandateContractLabels.amenities(
            mandate.electricityMeter to MandateContractLabels.ELECTRICITY_METER,
            mandate.dedicatedElectricityMeter to MandateContractLabels.DEDICATED_ELECTRICITY_METER,
            mandate.generatorSet to MandateContractLabels.GENERATOR_SET,
            mandate.solarPanel to MandateContractLabels.SOLAR_PANEL,
        ).takeUnless { soldBuilding }
        val roadAccess = MandateContractLabels.amenities(
            mandate.roadPaved to MandateContractLabels.ROAD_PAVED,
            mandate.trackAccessibleByCar to MandateContractLabels.TRACK_BY_CAR,
            mandate.trackInaccessibleByCar to MandateContractLabels.TRACK_ON_FOOT,
        ).takeUnless { soldBuilding }
        val security = MandateContractLabels.amenities(
            mandate.securedFenced to MandateContractLabels.SECURED_FENCED,
            mandate.securityGuard to MandateContractLabels.SECURITY_GUARD,
            mandate.videoSurveillance to MandateContractLabels.VIDEO_SURVEILLANCE,
        ).takeUnless { soldBuilding }
        val contactPeriod = mandate.preferredContactPeriod?.let { CONTACT_PERIODS[it] }
        val comments = mandate.comments?.ifBlank { null }

        return mapOf(
            // Contract
            "contract_number" to contract.number,
            "contract_date" to formatter.date(contract.createdAt),
            // Generated before the signature, from which the contract is valid: no dates yet
            "duration_months" to contract.durationMonths,
            "auto_renewal" to contract.autoRenewal,
            // "5 %" / "8,33 %": the templates name the base it applies to, a rate and never an amount
            "commission" to contract.successCommissionRate
                ?.takeIf { rate -> rate > BigDecimal.ZERO }
                ?.let { rate -> "${formatter.rate(rate)} %" },

            // Parties
            "tenant_name" to tenant.name,
            "tenant_logo_url" to tenant.logoUrl,
            "client_name" to customer.party.fullName(),
            "client_phone" to formatter.phone(customer.whatsappNumber),
            "client_email" to customer.party.email.ifBlank { null },
            "agent_name" to agent?.party?.fullName(),

            // Property
            "property_category" to CATEGORIES[mandate.propertyCategory],
            "property_type" to MandateContractLabels.propertyType(mandate.propertyType),
            "furniture" to mandate.furnitureType?.let { FURNITURES[it] },
            "rooms" to rooms,
            "parkings" to parkings,
            "levels" to mandate.levels,
            "units" to mandate.units,
            "area" to mandate.area,

            // Location
            "city" to (locationService.findByIdOrNull(mandate.cityId)?.name ?: ""),
            "neighbourhoods" to neighbourhoods(mandate),

            // Amenities
            "has_amenities" to listOf(water, electricity, roadAccess, security).any { it != null },
            "water" to water,
            "electricity" to electricity,
            "road_access" to roadAccess,
            "security" to security,

            // Terms
            "budget" to budget(mandate, formatter),
            "security_deposit" to months(mandate.securityDeposit),
            "advance_rent" to months(mandate.advanceRent),
            "lease_term" to months(mandate.leaseTerm),
            "notice_period" to months(mandate.noticePeriod),
            "moving_period" to MOVING_PERIODS[mandate.movingPeriod],
            "available_from" to mandate.availableFrom?.let { date -> formatter.date(date) },

            // Contact
            "has_contact" to (contactPeriod != null || comments != null),
            "preferred_contact_period" to contactPeriod,
            "comments" to comments,
        )
    }

    private fun neighbourhoods(mandate: MandateEntity): String? =
        mandate.neighborhoodIds
            .mapNotNull { id -> locationService.findByIdOrNull(id)?.name }
            .joinToString(", ")
            .ifEmpty { null }

    // Ex: 150 000 FCFA / mois
    private fun budget(mandate: MandateEntity, formatter: TenantFormatter): String {
        val amount = formatter.money(mandate.price, mandate.currencyCode)
        val periodicity = PERIODICITIES[mandate.pricePeriodicityType]?.let { " / $it" } ?: ""
        return "$amount$periodicity"
    }

    // The deposit, advance, lease term and notice period are numbers of months; a legacy 0 is no deposit/advance
    private fun months(value: Int?): String? = value?.takeIf { it > 0 }?.let { "$it mois" }
}
