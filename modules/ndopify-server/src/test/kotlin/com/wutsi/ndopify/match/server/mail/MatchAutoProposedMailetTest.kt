package com.wutsi.ndopify.match.server.mail

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.AgentConversation
import com.wutsi.ndopify.mandate.server.service.AgentConversationService
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MatchAutoProposedMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val conversationService = mock<AgentConversationService>()
    private val mailet = MatchAutoProposedMailet(tenantService, mailService, mailBodyResolver, conversationService)

    private val tenant = TenantEntity(
        id = 1L,
        name = "Ndopify",
        logoUrl = "https://cdn.ndopify.com/logo.png",
        partnerCentralUrl = "https://partner.ndopify.com",
        currencyCode = "XAF",
        monetaryFormat = "#,###,##0 FCFA",
    )
    private val mandate = MandateEntity(
        id = 1L,
        tenantId = 1L,
        customerId = 10L,
        agentId = 20L,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
        price = 150000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val listing = ListingEntity(
        id = 101L,
        title = "Apartment A",
        price = 150000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
    )
    private val matches = listOf(
        match(id = 2L, listing = listing),
        match(id = 3L, listing = listing.copy(id = 102L, title = "Apartment B")),
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible", email = "ray.sponsible@gmail.com"),
    )
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim.possible@gmail.com"),
    )

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn("<html>auto proposed</html>").whenever(mailBodyResolver).resolve(any(), any())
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

    @Test
    fun `the notice names the customer and every proposed property, in the agent's conversation`() {
        mailet.send(matches, customer, agent)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("kim.possible@gmail.com", email.firstValue.recipient.email)
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", email.firstValue.subject)
        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/match/auto_proposed.mjml"), context.capture())
        assertEquals("Ray Sponsible", context.firstValue["customer_name"])
        assertEquals(
            listOf(
                mapOf("title" to "Apartment A", "price" to "150 000 FCFA / mois"),
                mapOf("title" to "Apartment B", "price" to "150 000 FCFA / mois"),
            ),
            context.firstValue["listings"],
        )
        assertEquals("https://partner.ndopify.com/mandates/1", context.firstValue["mandate_url"])
        verify(conversationService).recordRoot(20L, 1L, "0101-abc@email.amazonses.com")
    }

    @Test
    fun `no Partner Central - no link`() {
        doReturn(tenant.copy(partnerCentralUrl = null)).whenever(tenantService).findById(1L)

        mailet.send(matches, customer, agent)

        assertNull(context()["mandate_url"])
    }

    @Test
    fun `a blank Partner Central - no link`() {
        doReturn(tenant.copy(partnerCentralUrl = "  ")).whenever(tenantService).findById(1L)

        mailet.send(matches, customer, agent)

        assertNull(context()["mandate_url"])
    }

    @Test
    fun `a listing without a title`() {
        mailet.send(listOf(matches.first().copy(listing = listing.copy(id = 102L, title = null))), customer, agent)

        assertEquals("Bien n° 102", (context()["listings"] as List<*>).first().let { (it as Map<*, *>)["title"] })
    }

    private fun context(): Map<String, Any?> {
        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq(MatchAutoProposedMailet.TEMPLATE), context.capture())
        return context.firstValue
    }

    private fun match(id: Long, listing: ListingEntity) = MatchEntity(
        id = id,
        tenantId = 1L,
        mandate = mandate,
        listing = listing,
        agentId = 20L,
    )
}
