package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingRules
import com.wutsi.ndopify.onboarding.server.conversation.PositionListingLabel
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import org.springframework.stereotype.Service

/**
 * The shared chat identity of a draft listing for the later actions (position capture and photo upload): its
 * property type and neighbourhood, mandate number, owner full name and compact price, with ` / mois` only for a
 * monthly rent — built through [PositionListingLabel.identity] so missing fragments are omitted and no id or `null`
 * is printed. Reads the tenant's location and customer data in the caller's tenant context.
 */
@Service
class DraftListingIdentity(
    private val locationService: LocationService,
    private val customerService: CustomerService,
) {
    fun of(listing: ListingEntity, tenant: TenantEntity): String {
        val formatter = TenantFormatter(tenant)
        val typeLabel = listing.propertyType?.let { OnboardingRules.typeLabel(it) }
        val neighbourhood = listing.neighborhoodId?.let { locationService.findByIdOrNull(it)?.name }
        val ownerName = customerService.findByIdOrNull(listing.mandate.customerId)?.party?.fullName()
        val price = formatter.compactMoney(listing.price, listing.currencyCode) +
            if (listing.pricePeriodicityType == PeriodicityType.MONTHLY) " / mois" else ""
        return PositionListingLabel.identity(
            typeLabel,
            neighbourhood,
            listing.mandate.id!!,
            ownerName,
            price,
        )
    }
}
