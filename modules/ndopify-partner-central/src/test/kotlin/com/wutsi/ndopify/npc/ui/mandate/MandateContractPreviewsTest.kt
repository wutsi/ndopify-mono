package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.NAMES
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateContractPreviewsTest {
    private val rentalSearch = MANDATE.copy(
        listingType = ListingType.RENTAL,
        mandateType = MandateType.SEARCH,
        propertyType = PropertyType.APARTMENT,
        price = Money(180_000, "XAF", PeriodicityType.MONTHLY),
        securityDeposit = 2,
        advanceRent = 3,
        leaseTerm = 12,
        noticePeriod = null,
        movingPeriod = MovingPeriod.WITHIN_1_MONTH,
    )

    private fun preview(
        mandate: Mandate,
        customerName: String? = "Jeanne Ngo",
        locations: Map<Long, Location> = NAMES,
    ) = MandateContractPreviews.of(mandate, customerName, locations, FORMATTER)

    private fun terms(mandate: Mandate) =
        preview(mandate).terms.map { it.term to it.value }

    private fun money(amount: Long) = FORMATTER.money(amount)

    @Test
    fun `a rental search previews its rent and its terms in the template's order`() {
        assertEquals(
            listOf(
                "Loyer maximum" to "${money(180_000)} / mois",
                "Caution" to "2\u00a0mois",
                "Avance sur loyer" to "3\u00a0mois",
                "Durée du bail" to "12\u00a0mois",
                "Emménagement souhaité" to "Dans moins d'1\u00a0mois",
            ),
            terms(rentalSearch),
        )
    }

    @Test
    fun `a rental listing shows its availability date, never its moving period`() {
        val listing = rentalSearch.copy(
            mandateType = MandateType.LISTING,
            noticePeriod = 1,
            availableFrom = LocalDate.of(2027, 1, 15),
        )

        assertEquals(
            listOf(
                "Loyer demandé" to "${money(180_000)} / mois",
                "Caution" to "2\u00a0mois",
                "Avance sur loyer" to "3\u00a0mois",
                "Durée du bail" to "12\u00a0mois",
                "Préavis" to "1\u00a0mois",
                "Disponible à partir du" to FORMATTER.date(LocalDate.of(2027, 1, 15)),
            ),
            terms(listing),
        )
    }

    @Test
    fun `a rental search never shows an availability date`() {
        val terms = terms(rentalSearch.copy(availableFrom = LocalDate.of(2027, 1, 15)))

        assertFalse(terms.any { it.first == "Disponible à partir du" })
        assertTrue(terms.any { it.first == "Emménagement souhaité" })
    }

    @Test
    fun `a sale search shows only its budget`() {
        val sale = rentalSearch.copy(
            listingType = ListingType.SALE,
            price = Money(45_000_000, "XAF", PeriodicityType.NONE),
        )

        assertEquals(listOf("Budget maximum" to money(45_000_000)), terms(sale))
    }

    @Test
    fun `a building sale listing shows only its asking price`() {
        val sale = rentalSearch.copy(
            listingType = ListingType.SALE,
            mandateType = MandateType.LISTING,
            propertyType = PropertyType.BUILDING,
            price = Money(300_000_000, "XAF", PeriodicityType.NONE),
            levels = 4,
            units = 8,
        )

        assertEquals(listOf("Prix de vente demandé" to money(300_000_000)), terms(sale))
    }

    @Test
    fun `a rental without a lease term says non précisée with the hint`() {
        val lease = preview(rentalSearch.copy(leaseTerm = null)).terms.single { it.term == "Durée du bail" }

        assertEquals("non précisée", lease.value)
        assertEquals(
            "Sans durée du bail, la commission ne peut pas être estimée : modifiez le mandat pour l'indiquer.",
            lease.hint,
        )
        assertEquals("non précisée", preview(rentalSearch.copy(leaseTerm = 0)).terms[3].value)
        assertNull(preview(rentalSearch).terms[3].hint)
    }

    @Test
    fun `a zero deposit, advance or notice has no row`() {
        val terms = terms(rentalSearch.copy(securityDeposit = 0, advanceRent = 0, noticePeriod = 0))

        assertEquals(
            listOf("Loyer maximum", "Durée du bail", "Emménagement souhaité"),
            terms.map { it.first },
        )
    }

    @Test
    fun `no moving period has no row`() {
        val terms = terms(rentalSearch.copy(movingPeriod = MovingPeriod.UNKNOWN))

        assertFalse(terms.any { it.first == "Emménagement souhaité" })
    }

    @Test
    fun `an UNKNOWN listing type is previewed as a rental`() {
        assertEquals("Loyer maximum", terms(rentalSearch.copy(listingType = ListingType.UNKNOWN)).first().first)
    }

    @Test
    fun `a price without a periodicity has no suffix`() {
        val rental = rentalSearch.copy(price = Money(180_000, "XAF", PeriodicityType.UNKNOWN))

        assertEquals("Loyer maximum" to money(180_000), terms(rental).first())
    }

    @Test
    fun `the identity reads type, sector and customer`() {
        assertEquals("Appartement · Douala — Bonapriso, Akwa · Jeanne Ngo", preview(rentalSearch).identity)
    }

    @Test
    fun `the identity without a property type says Tout type de bien`() {
        assertEquals(
            "Tout type de bien · Douala — Bonapriso, Akwa · Jeanne Ngo",
            preview(rentalSearch.copy(propertyType = null)).identity,
        )
    }

    @Test
    fun `the identity without neighbourhoods names the city`() {
        assertEquals("Appartement · Douala · Jeanne Ngo", preview(rentalSearch.copy(neighborhoodIds = emptyList())).identity)
    }

    @Test
    fun `the identity leaves out the sector without locations and the name without a customer`() {
        assertEquals("Appartement", preview(rentalSearch, customerName = null, locations = emptyMap()).identity)
        assertEquals("Appartement", preview(rentalSearch, customerName = " ", locations = emptyMap()).identity)
    }

    @Test
    fun `only a PENDING_APPROVAL mandate has the warning`() {
        assertFalse(preview(rentalSearch).warning)
        assertTrue(preview(rentalSearch.copy(status = MandateStatus.PENDING_APPROVAL)).warning)
    }
}
