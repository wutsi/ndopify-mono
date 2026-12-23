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
import com.wutsi.ndopify.mandate.dto.MandateType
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
            mandate = MandateEntity(id = 203L, customerId = 503L, mandateType = MandateType.LISTING),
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
            mandate = MandateEntity(id = 197L, customerId = 597L, mandateType = MandateType.LISTING),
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
            mandate = MandateEntity(id = 777L, customerId = 999L, mandateType = MandateType.LISTING),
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

    @Test
    @org.junit.jupiter.api.DisplayName("AC1 and AC2 - labels return the full identity and the short choice label from one listing")
    fun `AC1 and AC2 - labels return the full identity and the short choice label from one listing`() {
        doReturn(LocationEntity(id = 100L, name = "Bastos", country = "CM")).whenever(locationService)
            .findByIdOrNull(100L)
        doReturn(LocationEntity(id = 200L, name = "Bonapriso", country = "CM")).whenever(locationService)
            .findByIdOrNull(200L)
        doReturn(customer("Étienne", "Nkoulou")).whenever(customerService).findByIdOrNull(503L)
        doReturn(customer("Mireille", "Ebongue")).whenever(customerService).findByIdOrNull(597L)

        val rental = ListingEntity(
            id = 10L,
            mandate = MandateEntity(id = 203L, customerId = 503L, mandateType = MandateType.LISTING),
            status = ListingStatus.DRAFT,
            listingType = ListingType.RENTAL,
            neighborhoodId = 100L,
            propertyType = PropertyType.APARTMENT,
            price = 150_000L,
            currencyCode = "XAF",
            pricePeriodicityType = PeriodicityType.MONTHLY,
        )
        assertEquals(
            DraftListingLabels(
                identity = "Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois",
                choiceLabel = "🔑 n° 203 · 150K · Étienne · Bastos",
            ),
            identity.labels(rental, tenant),
        )

        val sale = ListingEntity(
            id = 12L,
            mandate = MandateEntity(id = 197L, customerId = 597L, mandateType = MandateType.LISTING),
            status = ListingStatus.DRAFT,
            listingType = ListingType.SALE,
            neighborhoodId = 200L,
            propertyType = PropertyType.HOUSE,
            price = 45_000_000L,
            currencyCode = "XAF",
            pricePeriodicityType = PeriodicityType.NONE,
        )
        assertEquals(
            DraftListingLabels(
                identity = "Villa, maison, Bonapriso · mandat n° 197 · Mireille Ebongue · 45M FCFA",
                choiceLabel = "🔑 n° 197 · 45M · Mireille · Bonapriso",
            ),
            identity.labels(sale, tenant),
        )

        val decimalRental = rental.copy(
            id = 11L,
            mandate = MandateEntity(id = 204L, customerId = 503L, mandateType = MandateType.LISTING),
            price = 152_500L,
        )
        assertEquals(
            "🔑 n° 204 · 152,5K · Étienne · Bastos",
            identity.labels(decimalRental, tenant).choiceLabel,
        )
    }

    @Test
    @org.junit.jupiter.api.DisplayName("AC4 - labels omit a missing owner first name price or neighbourhood from the short choice label")
    fun `AC4 - labels omit a missing owner first name price or neighbourhood from the short choice label`() {
        doReturn(LocationEntity(id = 100L, name = "Bastos", country = "CM")).whenever(locationService)
            .findByIdOrNull(100L)
        doReturn(customer("Étienne", "Nkoulou")).whenever(customerService).findByIdOrNull(503L)
        doReturn(customer("", "Nkoulou")).whenever(customerService).findByIdOrNull(603L)

        val withoutFirstName = ListingEntity(
            id = 14L,
            mandate = MandateEntity(id = 203L, customerId = 603L, mandateType = MandateType.LISTING),
            status = ListingStatus.DRAFT,
            listingType = ListingType.RENTAL,
            neighborhoodId = 100L,
            propertyType = PropertyType.APARTMENT,
            price = 150_000L,
            currencyCode = "XAF",
            pricePeriodicityType = PeriodicityType.MONTHLY,
        )
        val withoutFirstNameLabels = identity.labels(withoutFirstName, tenant)
        assertEquals("🔑 n° 203 · 150K · Bastos", withoutFirstNameLabels.choiceLabel)
        assertEquals(
            "Appartement, Bastos · mandat n° 203 · Nkoulou · 150K FCFA / mois",
            withoutFirstNameLabels.identity,
        )

        val blankCurrency = ListingEntity(
            id = 15L,
            mandate = MandateEntity(id = 204L, customerId = 503L, mandateType = MandateType.LISTING),
            status = ListingStatus.DRAFT,
            listingType = ListingType.RENTAL,
            neighborhoodId = 100L,
            propertyType = PropertyType.APARTMENT,
            price = 150_000L,
            currencyCode = "",
            pricePeriodicityType = PeriodicityType.NONE,
        )
        val blankCurrencyLabels = identity.labels(blankCurrency, tenant)
        assertEquals("🔑 n° 204 · Étienne · Bastos", blankCurrencyLabels.choiceLabel)
        assertEquals(
            "Appartement, Bastos · mandat n° 204 · Étienne Nkoulou · 150K",
            blankCurrencyLabels.identity,
        )

        val unsetPrice = ListingEntity(
            id = 16L,
            mandate = MandateEntity(id = 206L, customerId = 503L, mandateType = MandateType.LISTING),
            status = ListingStatus.DRAFT,
            listingType = ListingType.RENTAL,
            neighborhoodId = 100L,
            propertyType = PropertyType.APARTMENT,
            price = -1L,
            currencyCode = "XAF",
            pricePeriodicityType = PeriodicityType.NONE,
        )
        val unsetPriceLabels = identity.labels(unsetPrice, tenant)
        assertEquals("🔑 n° 206 · Étienne · Bastos", unsetPriceLabels.choiceLabel)
        assertEquals(
            "Appartement, Bastos · mandat n° 206 · Étienne Nkoulou · -1 FCFA",
            unsetPriceLabels.identity,
        )

        val withoutNeighbourhood = ListingEntity(
            id = 17L,
            mandate = MandateEntity(id = 205L, customerId = 503L, mandateType = MandateType.LISTING),
            status = ListingStatus.DRAFT,
            listingType = ListingType.RENTAL,
            neighborhoodId = null,
            propertyType = PropertyType.APARTMENT,
            price = 150_000L,
            currencyCode = "XAF",
            pricePeriodicityType = PeriodicityType.MONTHLY,
        )
        val withoutNeighbourhoodLabels = identity.labels(withoutNeighbourhood, tenant)
        assertEquals("🔑 n° 205 · 150K · Étienne", withoutNeighbourhoodLabels.choiceLabel)
        assertEquals(
            "Appartement · mandat n° 205 · Étienne Nkoulou · 150K FCFA / mois",
            withoutNeighbourhoodLabels.identity,
        )
    }

    @Test
    fun `AC5 - the choice label starts with the emoji of the listing's mandate and the identity has none`() {
        doReturn(customer("Étienne", "Nkoulou")).whenever(customerService).findByIdOrNull(503L)
        val listing = ListingEntity(
            id = 10L,
            mandate = MandateEntity(id = 203L, customerId = 503L, mandateType = MandateType.LISTING),
            status = ListingStatus.DRAFT,
            listingType = ListingType.RENTAL,
            neighborhoodId = null,
            propertyType = null,
            price = 150_000L,
            currencyCode = "XAF",
            pricePeriodicityType = PeriodicityType.NONE,
        )

        assertEquals(
            DraftListingLabels(
                identity = "mandat n° 203 · Étienne Nkoulou · 150K FCFA",
                choiceLabel = "🔑 n° 203 · 150K · Étienne",
            ),
            identity.labels(listing, tenant),
        )
        val search = identity.labels(
            listing.copy(mandate = listing.mandate.copy(mandateType = MandateType.SEARCH)),
            tenant,
        )
        assertEquals("mandat n° 203 · Étienne Nkoulou · 150K FCFA", search.identity)
        assertEquals("🔍 n° 203 · 150K · Étienne", search.choiceLabel)
    }
}
