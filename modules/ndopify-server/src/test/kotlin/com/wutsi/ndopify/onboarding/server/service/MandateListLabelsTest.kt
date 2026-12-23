package com.wutsi.ndopify.onboarding.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import kotlin.test.Test
import kotlin.test.assertEquals

class MandateListLabelsTest {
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
    private val labels = MandateListLabels(locationService, customerService)

    private fun customer(firstName: String) = CustomerEntity(
        id = 1L,
        party = PartyEntity(id = 200L, firstName = firstName, lastName = "Client"),
    )

    private fun mandate(
        id: Long,
        price: Long = 150_000L,
        currencyCode: String = "XAF",
        customerId: Long = 503L,
        neighborhoods: List<Long> = listOf(100L),
        mandateType: MandateType = MandateType.LISTING,
    ) = MandateEntity(
        id = id,
        customerId = customerId,
        price = price,
        currencyCode = currencyCode,
        neighborhoodIds = neighborhoods,
        mandateType = mandateType,
    )

    private fun stubLocation(id: Long, name: String) {
        doReturn(LocationEntity(id = id, name = name, country = "CM")).whenever(locationService).findByIdOrNull(id)
    }

    @Test
    fun `AC2 - the mandate label is the shared short label with compact amount, customer first name and neighbourhood`() {
        stubLocation(100L, "Bastos")
        stubLocation(200L, "Bonapriso")
        doReturn(customer("Étienne")).whenever(customerService).findByIdOrNull(503L)
        doReturn(customer("Mireille")).whenever(customerService).findByIdOrNull(597L)

        assertEquals(
            "🔑 n° 203 · 150K · Étienne · Bastos",
            labels.of(mandate(203L, 150_000L), tenant),
        )
        assertEquals(
            "🔑 n° 197 · 45M · Mireille · Bonapriso",
            labels.of(
                mandate(197L, 45_000_000L, customerId = 597L, neighborhoods = listOf(200L)),
                tenant,
            ),
        )
        assertEquals(
            "🔑 n° 203 · 152,5K · Étienne · Bastos",
            labels.of(mandate(203L, 152_500L), tenant),
        )
    }

    @Test
    fun `AC2 - several neighbourhoods show the first resolved name with the count of the others`() {
        stubLocation(100L, "Bastos")
        stubLocation(101L, "Biyem-Assi")
        stubLocation(102L, "Nlongkak")
        doReturn(customer("Étienne")).whenever(customerService).findByIdOrNull(503L)

        assertEquals(
            "🔑 n° 203 · 150K · Étienne · Bastos +2",
            labels.of(mandate(203L, neighborhoods = listOf(100L, 101L, 102L)), tenant),
        )
        assertEquals(
            "🔑 n° 203 · 150K · Étienne · Biyem-Assi +1",
            labels.of(mandate(203L, neighborhoods = listOf(999L, 101L, 102L)), tenant),
        )
    }

    @Test
    fun `AC2 - a missing first name, price or neighbourhood is omitted with its separator and the number stays`() {
        stubLocation(100L, "Bastos")
        doReturn(customer("Étienne")).whenever(customerService).findByIdOrNull(503L)
        doReturn(customer("")).whenever(customerService).findByIdOrNull(603L)
        doReturn(null).whenever(customerService).findByIdOrNull(999L)

        assertEquals(
            "🔑 n° 205 · 150K · Bastos",
            labels.of(mandate(205L, customerId = 603L), tenant),
        )
        assertEquals(
            "🔑 n° 204 · Étienne · Bastos",
            labels.of(mandate(204L, price = -1L), tenant),
        )
        assertEquals(
            "🔑 n° 204 · Étienne · Bastos",
            labels.of(mandate(204L, currencyCode = ""), tenant),
        )
        assertEquals(
            "🔑 n° 206 · 150K · Étienne",
            labels.of(mandate(206L, neighborhoods = emptyList()), tenant),
        )
        assertEquals(
            "🔑 n° 207",
            labels.of(mandate(207L, price = -1L, customerId = 999L, neighborhoods = emptyList()), tenant),
        )
    }

    @Test
    fun `AC1 and AC2 - the label starts with the emoji of the mandate's type, for rent and for sale`() {
        stubLocation(100L, "Bastos")
        doReturn(customer("Étienne")).whenever(customerService).findByIdOrNull(503L)

        for (listingType in listOf(ListingType.RENTAL, ListingType.SALE)) {
            val listing = mandate(203L).copy(listingType = listingType)
            assertEquals("🔑 n° 203 · 150K · Étienne · Bastos", labels.of(listing, tenant))
            assertEquals(
                "🔍 n° 203 · 150K · Étienne · Bastos",
                labels.of(listing.copy(mandateType = MandateType.SEARCH), tenant),
            )
        }
    }
}
