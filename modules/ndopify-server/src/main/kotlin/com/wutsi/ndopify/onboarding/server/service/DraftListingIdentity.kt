package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.onboarding.server.conversation.DraftListingChoiceLabel
import com.wutsi.ndopify.onboarding.server.conversation.OnboardingRules
import com.wutsi.ndopify.onboarding.server.conversation.PositionListingLabel
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import org.springframework.stereotype.Service

/** The two chat labels of one draft listing: its full [identity] and its short [choiceLabel]. */
data class DraftListingLabels(val identity: String, val choiceLabel: String)

/**
 * The shared full identity and short chooser label of a draft listing for position capture and photo upload: the
 * full identity carries property type and neighbourhood, mandate number, owner full name and compact price with
 * ` / mois` only for a monthly rent, built through [PositionListingLabel.identity]; the short chooser label starts
 * with the emoji of the listing's mandate (`🔑` Listing, `🔍` Search, `📋` UNKNOWN) and is
 * [DraftListingChoiceLabel.of] with the mandate number, compact price, owner first name and neighbourhood. Missing
 * optional fragments are omitted and no id or `null` is printed. Reads the tenant's location and customer data in the
 * caller's tenant context.
 */
@Service
class DraftListingIdentity(
    private val locationService: LocationService,
    private val customerService: CustomerService,
) {
    fun of(listing: ListingEntity, tenant: TenantEntity): String = labels(listing, tenant).identity

    fun labels(listing: ListingEntity, tenant: TenantEntity): DraftListingLabels {
        val formatter = TenantFormatter(tenant)
        val typeLabel = listing.propertyType?.let { OnboardingRules.typeLabel(it) }
        val neighbourhood = listing.neighborhoodId?.let { locationService.findByIdOrNull(it)?.name }
        val customer = customerService.findByIdOrNull(listing.mandate.customerId)
        val ownerName = customer?.party?.fullName()
        val price = formatter.compactMoney(listing.price, listing.currencyCode) +
            if (listing.pricePeriodicityType == PeriodicityType.MONTHLY) " / mois" else ""
        val mandateId = listing.mandate.id!!
        val identity = PositionListingLabel.identity(typeLabel, neighbourhood, mandateId, ownerName, price)
        val compactPrice = if (listing.price < 0 || listing.currencyCode.isBlank()) {
            null
        } else {
            formatter.compactNumber(listing.price)
        }
        val choiceLabel = DraftListingChoiceLabel.of(
            listing.mandate.mandateType,
            mandateId,
            compactPrice,
            customer?.party?.firstName,
            neighbourhood,
        )
        return DraftListingLabels(identity, choiceLabel)
    }
}
