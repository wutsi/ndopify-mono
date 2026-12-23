package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.onboarding.server.conversation.DraftListingChoiceLabel
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import org.springframework.stereotype.Service

/**
 * The mandate choice label of the open-mandates list: the shared short label of
 * [DraftListingChoiceLabel.of] prefixed with the emoji of the mandate's type — `🔑` Listing, `🔍` Search, `📋` UNKNOWN
 * — for example `🔑 n° {mandateId} · {compact price} · {customer first name} · {neighbourhood}` for a Listing
 * mandate. A missing customer first name, price (unset `< 0` or blank currency) or neighbourhood is omitted with its
 * separator; the mandate number always stays; several neighbourhoods show the first resolved name and ` +N` for the
 * other resolved names. Reads the tenant's location and customer data in the caller's tenant context.
 */
@Service
class MandateListLabels(
    private val locationService: LocationService,
    private val customerService: CustomerService,
) {
    fun of(mandate: MandateEntity, tenant: TenantEntity): String {
        val formatter = TenantFormatter(tenant)
        val price = if (mandate.price < 0 || mandate.currencyCode.isBlank()) {
            null
        } else {
            formatter.compactNumber(mandate.price)
        }
        val firstName = customerService.findByIdOrNull(mandate.customerId)?.party?.firstName
        return DraftListingChoiceLabel.of(
            mandate.mandateType,
            mandate.id!!,
            price,
            firstName,
            neighbourhood(mandate),
        )
    }

    private fun neighbourhood(mandate: MandateEntity): String? {
        val names = mandate.neighborhoodIds.mapNotNull { id ->
            locationService.findByIdOrNull(id)?.name?.trim()?.takeIf { it.isNotEmpty() }
        }
        val first = names.firstOrNull() ?: return null
        return if (names.size > 1) "$first +${names.size - 1}" else first
    }
}
