package com.wutsi.ndopify.offer.server.mail

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.EarnedCommissionEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MandateClosureMailetTest {
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val mailet = MandateClosureMailet(tenantService, locationService, mailService, mailBodyResolver)

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        partnerCentralUrl = "https://partner.ndopify.com",
        currencyCode = "XAF",
        monetaryFormat = "#,###,##0 FCFA",
        dateFormat = "dd/MM/yyyy",
        locales = listOf("fr-CM"),
        timeZone = "Africa/Douala",
    )

    private fun date(local: String): Date =
        Date.from(LocalDateTime.parse(local).atZone(ZoneId.of("Africa/Douala")).toInstant())

    private val closedAt = date("2026-12-28T10:00")

    private val searchMandate = MandateEntity(
        id = 1L,
        tenantId = 1L,
        agentId = 20L,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
        cityId = 2370201L,
        closedAt = closedAt,
    )
    private val listingMandate = MandateEntity(
        id = 20L,
        tenantId = 1L,
        agentId = 30L,
        mandateType = MandateType.LISTING,
        listingType = ListingType.RENTAL,
        cityId = 2370201L,
        coBrokerageRate = 50,
        closedAt = closedAt,
    )
    private val agent20 = AgentEntity(
        id = 20L,
        tenantId = 1L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim.possible@example.com"),
    )
    private val agent30 = AgentEntity(
        id = 30L,
        tenantId = 1L,
        party = PartyEntity(id = 300L, firstName = "John", lastName = "Doe", email = "john.doe@example.com"),
    )
    private val listing = ListingEntity(
        id = 20L,
        tenantId = 1L,
        mandate = listingMandate,
        agent = agent30,
        listingType = ListingType.RENTAL,
        title = "Appartement 3 pièces",
    )
    private val rentalOffer = OfferEntity(
        id = 6300L,
        tenantId = 1L,
        mandate = searchMandate,
        listing = listing,
        price = 245_000L,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        leaseTerm = 12,
    )
    private val rentalCommission = EarnedCommissionEntity(
        mandateId = 1L,
        agentId = 20L,
        listingType = ListingType.RENTAL,
        closedAt = closedAt,
        commissionRate = BigDecimal("8.33"),
        base = 2_940_000L,
        leaseTerm = 12,
        currencyCode = "XAF",
        commissionAmount = 245_000L,
        coBrokerageRate = 50,
        coBrokerageShare = 123_000L,
        earnedAmount = 368_000L,
    )

    private val saleListingMandate = listingMandate.copy(id = 20L, listingType = ListingType.SALE)
    private val saleListing = ListingEntity(
        id = 20L,
        tenantId = 1L,
        mandate = saleListingMandate,
        agent = agent30,
        listingType = ListingType.SALE,
        title = "",
    )
    private val saleSearchMandate = searchMandate.copy(id = 304L, listingType = ListingType.SALE)
    private val saleOffer = OfferEntity(
        id = 6301L,
        tenantId = 1L,
        mandate = saleSearchMandate,
        listing = saleListing,
        price = 500_000_000L,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.NONE,
        leaseTerm = null,
    )
    private val saleSearchCommission = EarnedCommissionEntity(
        mandateId = 304L,
        agentId = 20L,
        listingType = ListingType.SALE,
        closedAt = closedAt,
        commissionRate = BigDecimal("5"),
        base = 500_000_000L,
        leaseTerm = null,
        currencyCode = "XAF",
        commissionAmount = 25_000_000L,
        coBrokerageRate = 50,
        coBrokerageShare = 12_500_000L,
        earnedAmount = 37_500_000L,
    )

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(LocationEntity(id = 2370201L, name = "Douala")).whenever(locationService).findByIdOrNull(2370201L)
        doReturn("no-reply@wutsi.com").whenever(mailService).from
        doReturn("<html>closure</html>").whenever(mailBodyResolver).resolve(any(), any())
    }

    private fun context(): Map<String, Any?> {
        val captor = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/mandate/closure.mjml"), captor.capture())
        return captor.firstValue
    }

    private fun email(): Email {
        val captor = argumentCaptor<Email>()
        verify(mailService).send(captor.capture())
        return captor.firstValue
    }

    @Test
    fun `AC3 - the buyer's agent sale e-mail carries their own figures and the mandate subject`() {
        mailet.send(
            mandate = saleSearchMandate,
            agent = agent20,
            listing = saleListing,
            offer = saleOffer,
            commission = saleSearchCommission,
        )

        val email = email()
        assertEquals("kim.possible@example.com", email.recipient.email)
        assertEquals("Kim Possible", email.recipient.displayName)
        assertEquals("Ndopify : Votre mandat à Douala est clôturé · mandat 304", email.subject)
        assertEquals("<html>closure</html>", email.body)

        val context = context()
        assertEquals("Kim Possible", context["recipient_name"])
        assertEquals("no-reply@wutsi.com", context["sender_email"])
        assertEquals(304L, context["mandate_id"])
        assertEquals(true, context["search"])
        assertEquals(true, context["sale"])
        assertEquals("Bien n° 20", context["listing_title"]) // blank title -> fallback
        assertEquals("500 000 000 FCFA", context["price"])
        assertNull(context["lease_term"])
        assertEquals("28/12/2026", context["closed_at"])
        assertEquals(true, context["has_commission"])
        assertEquals("5 %", context["commission_rate"])
        assertEquals("25 000 000 FCFA", context["commission_amount"])
        assertEquals(true, context["co_brokered"])
        assertEquals("50 %", context["co_brokerage_rate"])
        assertEquals("Part de co-courtage reçue", context["share_label"])
        assertEquals("12 500 000 FCFA", context["share_amount"])
        assertEquals("37 500 000 FCFA", context["net_amount"])
        assertEquals("https://partner.ndopify.com/mandates/304", context["mandate_url"])
    }

    @Test
    fun `AC3 - the listing agent rental e-mail names the rent, the lease term and the share due`() {
        val listingCommission = rentalCommission.copy(
            mandateId = 20L,
            agentId = 30L,
            commissionAmount = 245_000L,
            coBrokerageShare = 123_000L,
            earnedAmount = 122_000L,
        )

        mailet.send(
            mandate = listingMandate,
            agent = agent30,
            listing = listing,
            offer = rentalOffer,
            commission = listingCommission,
        )

        val email = email()
        assertEquals("john.doe@example.com", email.recipient.email)
        assertEquals("John Doe", email.recipient.displayName)
        assertEquals("Ndopify : Votre mandat à Douala est clôturé · mandat 20", email.subject)

        val context = context()
        assertEquals(false, context["search"])
        assertEquals(false, context["sale"])
        assertEquals("Appartement 3 pièces", context["listing_title"])
        assertEquals("245 000 FCFA / mois", context["price"])
        assertEquals("12 mois", context["lease_term"])
        assertEquals("28/12/2026", context["closed_at"])
        assertEquals("8,33 %", context["commission_rate"])
        assertEquals("245 000 FCFA", context["commission_amount"])
        assertEquals("Part de co-courtage due", context["share_label"])
        assertEquals("123 000 FCFA", context["share_amount"])
        assertEquals("122 000 FCFA", context["net_amount"])
        assertEquals("https://partner.ndopify.com/mandates/20", context["mandate_url"])
    }

    @Test
    fun `AC4 - a same-agent close sends no co-brokerage context`() {
        val sameListingMandate = listingMandate.copy(agentId = 20L)
        val sameListing = listing.copy(mandate = sameListingMandate, agent = agent20)
        val sameOffer = rentalOffer.copy(listing = sameListing)
        val sameCommission = EarnedCommissionEntity(
            mandateId = 20L,
            agentId = 20L,
            listingType = ListingType.RENTAL,
            closedAt = closedAt,
            commissionRate = BigDecimal("8.33"),
            base = 2_940_000L,
            leaseTerm = 12,
            currencyCode = "XAF",
            commissionAmount = 245_000L,
            coBrokerageRate = null,
            coBrokerageShare = null,
            earnedAmount = 245_000L,
        )

        mailet.send(sameListingMandate, agent20, sameListing, sameOffer, sameCommission)

        val context = context()
        assertEquals(false, context["co_brokered"])
        assertNull(context["co_brokerage_rate"])
        assertEquals("Part de co-courtage due", context["share_label"])
        assertNull(context["share_amount"])
        assertNull(context["net_amount"])
    }

    @Test
    fun `AC4 - a no-rate mandate sends the no-rate context`() {
        mailet.send(
            mandate = listingMandate,
            agent = agent30,
            listing = listing,
            offer = rentalOffer,
            commission = null,
        )

        val context = context()
        assertEquals(false, context["has_commission"])
        assertNull(context["commission_rate"])
        assertNull(context["commission_amount"])
        assertEquals(true, context["co_brokered"])
        assertEquals("50 %", context["co_brokerage_rate"])
        assertNull(context["share_amount"])
        assertNull(context["net_amount"])
    }

    @Test
    fun `a sale's price is the offer's money without periodicity`() {
        val saleListingWithTitle = saleListing.copy(title = "Villa 5 chambres")
        val saleOfferWithTitle = saleOffer.copy(listing = saleListingWithTitle)

        mailet.send(saleSearchMandate, agent20, saleListingWithTitle, saleOfferWithTitle, saleSearchCommission)

        val context = context()
        assertEquals("Villa 5 chambres", context["listing_title"])
        assertEquals("500 000 000 FCFA", context["price"])
    }
}
