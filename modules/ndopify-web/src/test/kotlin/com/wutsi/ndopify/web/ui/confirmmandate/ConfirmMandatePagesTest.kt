package com.wutsi.ndopify.web.ui.confirmmandate

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.service.TenantFixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class ConfirmMandatePagesTest {
    private val formatter = TenantFixtures.FORMATTER
    private val tenant = TenantFixtures.TENANT.copy(partnerCentralUrl = "https://partner.ndopify.cm/")

    private fun confirmation(
        mandateType: MandateType,
        listingType: ListingType,
        cityName: String? = "Douala",
        neighborhoodName: String? = "Bonapriso",
        price: Money = Money(250_000, "XAF", PeriodicityType.MONTHLY),
    ): MandateConfirmation = MandateConfirmation(
        mandateType = mandateType,
        listingType = listingType,
        cityName = cityName,
        neighborhoodName = neighborhoodName,
        price = price,
        maskedEmail = "ra•••@gmail.com",
        ttlHours = 72,
    )

    @Test
    fun `AC4 - the request label names every type and place`() {
        assertEquals(
            "Recherche d'un logement à louer · Bonapriso, Douala",
            ConfirmMandatePages.requestLabel(confirmation(MandateType.SEARCH, ListingType.RENTAL)),
        )
        assertEquals(
            "Recherche d'un bien à acheter · Bonapriso, Douala",
            ConfirmMandatePages.requestLabel(confirmation(MandateType.SEARCH, ListingType.SALE)),
        )
        assertEquals(
            "Bien à louer · Bonapriso, Douala",
            ConfirmMandatePages.requestLabel(confirmation(MandateType.LISTING, ListingType.RENTAL)),
        )
        assertEquals(
            "Bien à vendre · Bonapriso, Douala",
            ConfirmMandatePages.requestLabel(confirmation(MandateType.LISTING, ListingType.SALE)),
        )
        val noPlace = ConfirmMandatePages.requestLabel(
            confirmation(MandateType.SEARCH, ListingType.RENTAL, cityName = " ", neighborhoodName = ""),
        )
        assertFalse(noPlace.contains(" · "))
    }

    @Test
    fun `AC4 - the amount term is Budget, Loyer or Prix`() {
        assertEquals("Budget", ConfirmMandatePages.amountTerm(confirmation(MandateType.SEARCH, ListingType.RENTAL)))
        assertEquals("Budget", ConfirmMandatePages.amountTerm(confirmation(MandateType.SEARCH, ListingType.SALE)))
        assertEquals("Loyer", ConfirmMandatePages.amountTerm(confirmation(MandateType.LISTING, ListingType.RENTAL)))
        assertEquals("Prix", ConfirmMandatePages.amountTerm(confirmation(MandateType.LISTING, ListingType.SALE)))
    }

    @Test
    fun `AC4 - the amount is compact, with Jusqu'à on a search and mois only when monthly`() {
        assertEquals(
            "Jusqu'à 250K\u00a0FCFA / mois",
            ConfirmMandatePages.amount(
                confirmation(
                    MandateType.SEARCH,
                    ListingType.RENTAL,
                    price = Money(250_000, "XAF", PeriodicityType.MONTHLY),
                ),
                formatter,
            ),
        )
        assertEquals(
            "25M\u00a0FCFA",
            ConfirmMandatePages.amount(
                confirmation(
                    MandateType.LISTING,
                    ListingType.SALE,
                    price = Money(25_000_000, "XAF", PeriodicityType.NONE),
                ),
                formatter,
            ),
        )
    }

    @Test
    fun `AC5 - a listing lookup links offer-property, a search or unknown type find-property`() {
        val listing = confirmation(MandateType.LISTING, ListingType.SALE)
        val search = confirmation(MandateType.SEARCH, ListingType.RENTAL)
        val unknown = confirmation(MandateType.UNKNOWN, ListingType.UNKNOWN)

        assertEquals("https://partner.ndopify.cm/offer-property", ConfirmMandatePages.rebookUrl(tenant, listing))
        assertEquals("https://partner.ndopify.cm/find-property", ConfirmMandatePages.rebookUrl(tenant, search))
        assertEquals("https://partner.ndopify.cm/find-property", ConfirmMandatePages.rebookUrl(tenant, unknown))
        assertEquals("https://partner.ndopify.cm/find-property", ConfirmMandatePages.rebookUrl(tenant, null))
    }

    @Test
    fun `AC5 - a missing partnerCentralUrl omits the redo link`() {
        val listing = confirmation(MandateType.LISTING, ListingType.SALE)

        assertNull(ConfirmMandatePages.rebookUrl(TenantFixtures.TENANT, listing))
    }
}
