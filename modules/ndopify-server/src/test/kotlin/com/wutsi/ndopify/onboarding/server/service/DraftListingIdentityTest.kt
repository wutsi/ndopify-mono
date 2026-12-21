package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class DraftListingIdentityTest {
    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        countryCode = "CM",
        currencyCode = "XAF",
        currencySymbol = "FCFA",
        locales = listOf("fr-CM"),
        numberFormat = "#,##0",
        monetaryFormat = "#,##0 FCFA",
        dateFormat = "dd MMM yyyy",
        timeFormat = "HH:mm",
        timeZone = "Africa/Douala",
    )
    private val locationService = mock<LocationService>()
    private val customerService = mock<CustomerService>()
    private val identity = DraftListingIdentity(locationService, customerService)

    private fun customer(firstName: String, lastName: String) = CustomerEntity(
        id = 1L,
        party = PartyEntity(id = 200L, firstName = firstName, lastName = lastName),
    )

    @Test
    @org.junit.jupiter.api.DisplayName("AC2 - the identity renders type, neighbourhood, mandate number, owner and compact price with / mois only for a monthly rent")
    fun `AC2 - the identity renders type, neighbourhood, mandate number, owner and compact price with mois only for a monthly rent`() {
        doReturn(LocationEntity(id = 100L, name = "Bastos", country = "CM")).whenever(locationService).findByIdOrNull(100L)
        doReturn(LocationEntity(id = 200L, name = "Bonapriso", country = "CM")).whenever(locationService)
            .findByIdOrNull(200L)
        doReturn(customer("Étienne", "Nkoulou")).whenever(customerService).findByIdOrNull(503L)
        doReturn(customer("Mireille", "Ebongue")).whenever(customerService).findByIdOrNull(597L)

        val rental = ListingEntity(
            id = 10L,
            mandate = MandateEntity(id = 203L, customerId = 503L),
            status = ListingStatus.DRAFT,
            listingType = ListingType.RENTAL,
            neighborhoodId = 100L,
            propertyType = PropertyType.APARTMENT,
            price = 150_000L,
            currencyCode = "XAF",
            pricePeriodicityType = PeriodicityType.MONTHLY,
        )
        assertEquals(
            "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois",
            identity.of(rental, tenant),
        )

        val sale = ListingEntity(
            id = 12L,
            mandate = MandateEntity(id = 197L, customerId = 597L),
            status = ListingStatus.DRAFT,
            listingType = ListingType.SALE,
            neighborhoodId = 200L,
            propertyType = PropertyType.HOUSE,
            price = 45_000_000L,
            currencyCode = "XAF",
            pricePeriodicityType = PeriodicityType.NONE,
        )
        assertEquals(
            "Villa, maison, Bonapriso · mandat n° 197 · Mireille Ebongue · 45M FCFA",
            identity.of(sale, tenant),
        )

        val sparse = ListingEntity(
            id = 13L,
            mandate = MandateEntity(id = 777L, customerId = 999L),
            status = ListingStatus.DRAFT,
            listingType = ListingType.RENTAL,
            propertyType = null,
            neighborhoodId = null,
            price = 100_000L,
            currencyCode = "XAF",
            pricePeriodicityType = PeriodicityType.NONE,
        )
        val sparseIdentity = identity.of(sparse, tenant)
        assertEquals("mandat n° 777 · 100K FCFA", sparseIdentity)
        assertFalse(sparseIdentity.contains("null"))
        assertFalse(sparseIdentity.contains("999"))
        assertFalse(sparseIdentity.contains("13"))
    }
}
