package com.wutsi.ndopify.npc.ui.agent

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.agent.dto.AgentStats
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.listing.dto.ImageVariant
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.AGENT
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.LISTINGS
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.LOCATIONS
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.PERFORMANCES
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.PERFORMANCES_ALL_TIME
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.SPARSE_AGENT
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.SPARSE_LISTING
import com.wutsi.ndopify.npc.ui.listing.FactView
import com.wutsi.ndopify.refdata.dto.Location
import org.springframework.web.util.UriComponentsBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentProfileViewsTest {
    private val formatter = TenantFixtures.FORMATTER
    private val page = AgentListingsPage(listings = LISTINGS, page = 1, pages = 2)
    private val images = mapOf(
        5001L to listOf(ListingImage(id = 9001L, listingId = 5001L, url = "https://cdn.ndopify.com/listing/5001/9001.jpg")),
    )

    private fun profile(
        agent: Agent = AGENT,
        listings: AgentListingsPage? = page,
        listingImages: Map<Long, List<ListingImage>> = images,
        locations: Map<Long, Location> = LOCATIONS,
        performance: List<AgentStats>? = PERFORMANCES,
        period: AgentStatsPeriod = AgentStatsPeriod.LAST_12_MONTHS,
        own: Boolean = false,
        back: String? = null,
    ): AgentProfileView = AgentProfileViews.of(
        agent,
        listings,
        listingImages,
        locations,
        performance,
        period,
        own,
        formatter,
        back,
    )

    @Test
    fun `of - the identity card`() {
        val view = profile()

        assertEquals(30L, view.id)
        assertEquals("Clarisse Mbarga", view.name)
        assertEquals("CM", view.initials)
        assertEquals("https://cdn.ndopify.com/party/300/photo/a.jpg", view.photoUrl)
        assertTrue(view.verified)
        assertEquals("Démarcheur", view.typeLabel)
        assertEquals("Douala", view.city)
        assertEquals("Membre depuis mars 2023", view.since)
        assertEquals("Douala", view.sectorCity)
        assertEquals(listOf("Bonapriso", "Akwa"), view.sectorNeighborhoods)
        assertEquals("Démarcheuse à Douala depuis 3 ans.", view.biography)
        assertEquals("https://wa.me/237699123456", view.whatsappUrl)
        assertFalse(view.listingsUnavailable)
    }

    @Test
    fun `of - the performance summary`() {
        val view = profile(
            performance = PERFORMANCES_ALL_TIME,
            period = AgentStatsPeriod.ALL_TIME,
            own = true,
            back = "/listings/501",
        )

        assertEquals("Ma performance", view.performance.heading)
        assertFalse(view.performance.unavailable)
        assertEquals(
            listOf(
                "/agent?id=30&back=/listings/501",
                "/agent?id=30&back=/listings/501&period=all",
            ),
            view.performance.periods.map { it.href },
        )
        assertEquals(listOf("87\u00A0%", "60\u00A0%", "80\u00A0%"), view.performance.types[0].rates.map { it.value })

        val unavailable = profile(performance = null)
        assertTrue(unavailable.performance.unavailable)
        assertEquals("Performance", unavailable.performance.heading)
        assertEquals(emptyList(), unavailable.performance.types)
    }

    @Test
    fun `of - the listings`() {
        val view = profile()

        val card = view.listings.first()
        assertEquals("/listings/5001?back=/agent?id%3D30%26page%3D1", card.url)
        assertEquals("Appartement, Bonapriso", card.title)
        assertEquals(", annonce n°\u00a05001", card.numberSuffix)
        assertEquals("https://cdn.ndopify.com/listing/5001/9001.jpg", card.photo?.url)
        assertEquals("Aucune photo", card.photoPlaceholder)
        assertEquals(listOf(FactView("bed", "2 chambres"), FactView("area", "80 m²")), card.facts)
        assertEquals("250K\u00a0FCFA", card.amount)
        assertEquals(" / mois", card.period)
        assertTrue(card.furnished)
        assertNull(card.tag)
        assertEquals(listOf("Appartement, Bonapriso", "Studio, Akwa", "Maison, Akwa"), view.listings.map { it.title })
    }

    @Test
    fun `of - the hero image falls back to the first, and needs a URL`() {
        val first = mapOf(
            5003L to listOf(
                ListingImage(id = 9003L, listingId = 5003L, url = "https://cdn.ndopify.com/listing/5003/9003.jpg"),
                ListingImage(id = 9004L, listingId = 5003L, url = "https://cdn.ndopify.com/listing/5003/9004.jpg"),
            ),
            5002L to listOf(ListingImage(id = 9002L, listingId = 5002L, url = " ")),
        )
        val view = profile(listingImages = first)

        assertEquals("https://cdn.ndopify.com/listing/5003/9003.jpg", view.listings[2].photo?.url)
        assertNull(view.listings[1].photo)
        assertEquals("Aucune photo", view.listings[1].photoPlaceholder)
    }

    @Test
    fun `listing cards use the 960 variant`() {
        val image = ListingImage(
            id = 9001,
            url = "https://cdn.ndopify.com/listing/5001/9001.jpg",
            variants = listOf(
                ImageVariant(240, 160, "https://ik/9001-240.jpg"),
                ImageVariant(960, 640, "https://ik/9001-960.jpg"),
            ),
        )

        val view = profile(listingImages = mapOf(5001L to listOf(image)))

        assertEquals(
            "https://ik/9001-960.jpg",
            view.listings.first { it.url.startsWith("/listings/5001") }.photo?.url,
        )
    }

    @Test
    fun `of - the pager`() {
        val view = profile()

        assertEquals(1, view.page)
        assertEquals(2, view.pages)
        assertNull(view.prevUrl)
        assertEquals("/agent?id=30&page=2", view.nextUrl)
    }

    @Test
    fun `of - the pager's second page and back`() {
        val view = profile(
            listings = AgentListingsPage(listings = emptyList(), page = 2, pages = 2),
            back = "/listings/501",
        )

        assertEquals("/agent?id=30&page=1&back=/listings/501", view.prevUrl)
        assertNull(view.nextUrl)
        assertEquals(
            "/listings/501",
            UriComponentsBuilder.fromUriString(view.prevUrl!!).build().getQueryParams().getFirst("back"),
        )
    }

    @Test
    fun `of - listings unavailable`() {
        val view = profile(listings = null, listingImages = emptyMap())

        assertTrue(view.listingsUnavailable)
        assertEquals(emptyList(), view.listings)
        assertEquals(1, view.page)
        assertEquals(1, view.pages)
        assertNull(view.prevUrl)
        assertNull(view.nextUrl)
    }

    @Test
    fun `of - a sparse agent hides its fields`() {
        val view = profile(agent = SPARSE_AGENT, listings = null, listingImages = emptyMap(), locations = emptyMap())

        assertEquals("", view.name)
        assertEquals("NP", view.initials)
        assertNull(view.photoUrl)
        assertFalse(view.verified)
        assertNull(view.typeLabel)
        assertNull(view.city)
        assertNull(view.since)
        assertNull(view.sectorCity)
        assertEquals(emptyList(), view.sectorNeighborhoods)
        assertNull(view.biography)
        assertNull(view.whatsappUrl)
    }

    @Test
    fun `of - a sparse listing`() {
        val view = profile(
            listings = AgentListingsPage(listings = listOf(SPARSE_LISTING), page = 1, pages = 1),
            listingImages = emptyMap(),
        )

        val card = view.listings.single()
        assertEquals("Bien", card.title)
        assertEquals(", annonce n°\u00a05009", card.numberSuffix)
        assertTrue(card.facts.isEmpty())
        assertNull(card.amount)
        assertNull(card.period)
        assertFalse(card.furnished)
        assertNull(card.photo)
        assertEquals("Photo indisponible", card.photoPlaceholder)
        assertEquals("/listings/5009?back=/agent?id%3D30%26page%3D1", card.url)
        assertNull(view.prevUrl)
        assertNull(view.nextUrl)
    }

    @Test
    fun `listing card - returns to the profile`() {
        val view = profile()

        assertEquals("/listings/5001?back=/agent?id%3D30%26page%3D1", view.listings.first().url)
    }
}
