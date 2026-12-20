package com.wutsi.ndopify.mandate.server.mail

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.FinancingType
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.AgentConversation
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.LocationEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.LocationService
import com.wutsi.ndopify.refdata.server.service.TenantService
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MandateOfferMailetTest {
    private val tenantService = mock<TenantService>()
    private val locationService = mock<LocationService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val conversationService = mock<AgentConversationService>()
    private val mailet =
        MandateOfferMailet(tenantService, locationService, mailService, mailBodyResolver, conversationService)

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        logoUrl = "https://cdn.ndopify.com/logo.png",
        partnerCentralUrl = "https://partner.ndopify.com",
        timeZone = "Africa/Douala",
    )
    private val mandate = MandateEntity(
        id = 1L,
        tenantId = 1L,
        cityId = 2370201L,
        neighborhoodIds = listOf(111L, 222L),
        listingType = ListingType.RENTAL,
        propertyType = PropertyType.APARTMENT,
        rooms = "2",
        price = 1500000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val assignment = AssignmentEntity(
        id = 99L,
        mandate = mandate,
        agentId = 20L,
        // 13:00 in Douala
        expiresAt = Date.from(LocalDateTime.parse("2026-10-15T13:00").atZone(ZoneId.of("Africa/Douala")).toInstant()),
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim.possible@gmail.com"),
    )

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn(LocationEntity(id = 2370201L, name = "Yaounde")).whenever(locationService).findByIdOrNull(2370201L)
        doReturn(LocationEntity(id = 111L, name = "Bastos")).whenever(locationService).findByIdOrNull(111L)
        doReturn(LocationEntity(id = 222L, name = "Mvan")).whenever(locationService).findByIdOrNull(222L)
        doReturn("<html>offer</html>").whenever(mailBodyResolver).resolve(any(), any())
        doReturn(
            AgentConversation(
                "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
                "agent-1-20-1@wutsi.com",
                null,
                emptyList(),
            ),
        ).whenever(conversationService).of(any(), any())
        doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())
    }

    private fun context(
        assignment: AssignmentEntity = this.assignment,
        template: String = "/mail/mandate/offer.mjml",
    ): Map<String, Any?> {
        mailet.send(assignment, agent)
        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq(template), context.capture())
        return context.firstValue
    }

    @Test
    fun `send the assignment to the agent`() {
        assertEquals(
            mapOf(
                "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
                "tenant_name" to "Ndopify",
                "recipient_name" to "Kim Possible",
                "listing_type" to "Location",
                "property_type" to "Appartement",
                "rooms" to "2",
                "levels" to null,
                "units" to null,
                "city" to "Yaounde",
                "neighbourhoods" to "Bastos, Mvan",
                "budget" to "1 500 000 XAF / mois",
                "sale" to false,
                "financing_type" to null,
                "title_documents" to null,
                "deadline_date" to "15/10/2026",
                "deadline_time" to "13:00",
                "offer_url" to "https://partner.ndopify.com",
            ),
            context(),
        )

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("kim.possible@gmail.com", email.firstValue.recipient.email)
        assertEquals("Kim Possible", email.firstValue.recipient.displayName)
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", email.firstValue.subject)
        assertEquals("<html>offer</html>", email.firstValue.body)
    }

    @Test
    fun `no neighbourhoods - the city in the subject`() {
        mailet.send(assignment.copy(mandate = mandate.copy(neighborhoodIds = emptyList())), agent)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", email.firstValue.subject)
    }

    @Test
    fun `the assignment opens the agent's conversation`() {
        mailet.send(assignment, agent)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", email.firstValue.subject)
        assertEquals("agent-1-20-1@wutsi.com", email.firstValue.messageId)
        assertNull(email.firstValue.inReplyTo)
        assertEquals(emptyList(), email.firstValue.references)
        verify(conversationService).recordRoot(20L, 1L, "0101-abc@email.amazonses.com")
    }

    @Test
    fun `a later assignment e-mail continues the conversation`() {
        doReturn(
            AgentConversation(
                "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
                "agent-1-20-1-6f0f@wutsi.com",
                "0101-abc@email.amazonses.com",
                listOf("0101-abc@email.amazonses.com"),
            ),
        ).whenever(conversationService).of(20L, 1L)

        mailet.send(assignment, agent)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("agent-1-20-1-6f0f@wutsi.com", email.firstValue.messageId)
        assertEquals("0101-abc@email.amazonses.com", email.firstValue.inReplyTo)
        assertEquals(listOf("0101-abc@email.amazonses.com"), email.firstValue.references)
        verify(conversationService, never()).recordRoot(any(), any(), any())
    }

    @Test
    fun `the deadline is in the tenant's time zone`() {
        doReturn(tenant.copy(timeZone = "America/Toronto")).whenever(tenantService).findById(1L)

        val context = context()
        assertEquals("15/10/2026", context["deadline_date"])
        assertEquals("08:00", context["deadline_time"])
    }

    @Test
    fun `the tenant's formats`() {
        doReturn(
            tenant.copy(
                locales = listOf("fr-CM"),
                currencyCode = "XAF",
                monetaryFormat = "#,###,##0 FCFA",
                dateFormat = "dd MMM yyyy",
                timeFormat = "HH'h'mm",
            )
        ).whenever(tenantService).findById(1L)

        val context = context()

        assertEquals("1 500 000 FCFA / mois", context["budget"])
        assertEquals("15 oct. 2026", context["deadline_date"])
        assertEquals("13h00", context["deadline_time"])
    }

    @Test
    fun `a sale - no periodicity`() {
        val sale = mandate.copy(listingType = ListingType.SALE, pricePeriodicityType = PeriodicityType.NONE)

        val context = context(assignment.copy(mandate = sale))

        assertEquals("Achat", context["listing_type"])
        assertEquals("1 500 000 XAF", context["budget"])
    }

    @Test
    fun `a sale search is flagged at sale`() {
        val sale = mandate.copy(listingType = ListingType.SALE, pricePeriodicityType = PeriodicityType.NONE)

        assertEquals(true, context(assignment.copy(mandate = sale))["sale"])
    }

    @Test
    fun `a sale listing is flagged at sale`() {
        val sale = mandate.copy(
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            pricePeriodicityType = PeriodicityType.NONE,
        )

        val context = context(assignment.copy(mandate = sale), "/mail/mandate/offer_listing.mjml")

        assertEquals(true, context["sale"])
    }

    @Test
    fun `a rental is not flagged at sale`() {
        assertEquals(false, context()["sale"])
    }

    @Test
    fun `offer the financing and the land documents of a sale search`() {
        val sale = mandate.copy(
            listingType = ListingType.SALE,
            propertyType = PropertyType.LAND,
            pricePeriodicityType = PeriodicityType.NONE,
            financingType = FinancingType.CASH,
            titleDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
        )

        val context = context(assignment.copy(mandate = sale))

        assertEquals("Comptant", context["financing_type"])
        assertEquals("Titre foncier · Plan de bornage", context["title_documents"])
    }

    @Test
    fun `say no purchase answer for a rental search`() {
        val context = context()

        assertEquals(null, context["financing_type"])
        assertEquals(null, context["title_documents"])
    }

    @Test
    fun `a listing - its template, with its rent, area and availability`() {
        val listing = mandate.copy(
            mandateType = MandateType.LISTING,
            price = 150000,
            area = 85,
            availableFrom = LocalDate.parse("2026-11-01"),
        )

        val context = context(assignment.copy(mandate = listing), "/mail/mandate/offer_listing.mjml")

        assertEquals(
            mapOf(
                "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
                "tenant_name" to "Ndopify",
                "recipient_name" to "Kim Possible",
                "listing_type" to "Location",
                "property_type" to "Appartement",
                "rooms" to "2",
                "levels" to null,
                "units" to null,
                "city" to "Yaounde",
                "neighbourhoods" to "Bastos, Mvan",
                "deadline_date" to "15/10/2026",
                "deadline_time" to "13:00",
                "offer_url" to "https://partner.ndopify.com",
                "price_label" to "Loyer",
                "price" to "150 000 XAF / mois",
                "sale" to false,
                "area" to 85,
                "available_from" to "01/11/2026",
                "ownership_documents" to null,
            ),
            context,
        )
    }

    @Test
    fun `a building sale offers its levels and its units, never the rooms it stores`() {
        val building = mandate.copy(
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            propertyType = PropertyType.BUILDING,
            rooms = "2",
            levels = 3,
            units = 12,
            pricePeriodicityType = PeriodicityType.NONE,
        )

        val context = context(assignment.copy(mandate = building), "/mail/mandate/offer_listing.mjml")

        assertEquals(3, context["levels"])
        assertEquals(12, context["units"])
        assertEquals(null, context["rooms"])
    }

    @Test
    fun `a building sale search offers its levels and its units, never the rooms it stores`() {
        val building = mandate.copy(
            listingType = ListingType.SALE,
            propertyType = PropertyType.BUILDING,
            rooms = "2",
            levels = 3,
            units = 12,
            pricePeriodicityType = PeriodicityType.NONE,
        )

        val context = context(assignment.copy(mandate = building))

        assertEquals(3, context["levels"])
        assertEquals(12, context["units"])
        assertEquals(null, context["rooms"])
    }

    @Test
    fun `a listing for sale - sold, at its price`() {
        val listing = mandate.copy(
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            pricePeriodicityType = PeriodicityType.NONE,
        )

        val context = context(assignment.copy(mandate = listing), "/mail/mandate/offer_listing.mjml")

        assertEquals("Vente", context["listing_type"])
        assertEquals("Prix", context["price_label"])
        assertEquals("1 500 000 XAF", context["price"])
    }

    @Test
    fun `offer the ownership documents of a land sale`() {
        val listing = mandate.copy(
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            propertyType = PropertyType.LAND,
            pricePeriodicityType = PeriodicityType.NONE,
            ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
        )

        val context = context(assignment.copy(mandate = listing), "/mail/mandate/offer_listing.mjml")

        assertEquals("Titre foncier · Plan de bornage", context["ownership_documents"])
    }

    @Test
    fun `offer the ownership documents of a sale of any type`() {
        val listing = mandate.copy(
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            propertyType = PropertyType.VILLA,
            pricePeriodicityType = PeriodicityType.NONE,
            ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE),
        )

        val context = context(assignment.copy(mandate = listing), "/mail/mandate/offer_listing.mjml")

        assertEquals("Titre foncier", context["ownership_documents"])
    }

    @Test
    fun `a sale without ownership documents has no document line`() {
        val listing = mandate.copy(
            mandateType = MandateType.LISTING,
            listingType = ListingType.SALE,
            propertyType = PropertyType.VILLA,
            pricePeriodicityType = PeriodicityType.NONE,
            ownershipDocuments = emptyList(),
        )

        val context = context(assignment.copy(mandate = listing), "/mail/mandate/offer_listing.mjml")

        assertEquals(null, context["ownership_documents"])
    }

    @Test
    fun `a rental never offers ownership documents`() {
        val rental = mandate.copy(
            mandateType = MandateType.LISTING,
            ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE),
        )

        val context = context(assignment.copy(mandate = rental), "/mail/mandate/offer_listing.mjml")

        assertEquals(null, context["ownership_documents"])
    }

    @Test
    fun `a listing without area nor availability`() {
        val listing = mandate.copy(mandateType = MandateType.LISTING)

        val context = context(assignment.copy(mandate = listing), "/mail/mandate/offer_listing.mjml")

        assertEquals(null, context["area"])
        assertEquals(null, context["available_from"])
    }

    @Test
    fun `optional details left out`() {
        val bare = mandate.copy(neighborhoodIds = emptyList(), propertyType = null, rooms = null)

        val context = context(assignment.copy(mandate = bare))

        assertEquals(null, context["neighbourhoods"])
        assertEquals(null, context["property_type"])
        assertEquals(null, context["rooms"])
    }

    @Test
    fun `no partner central - no link`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(1L)

        assertEquals(null, context()["offer_url"])
    }
}
