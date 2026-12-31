package com.wutsi.ndopify.npc.ui.agent

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.agent.dto.AgentType
import com.wutsi.ndopify.agent.dto.GetAgentStatsResponse
import com.wutsi.ndopify.listing.dto.ImageVariant
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.SearchListingResponse
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.LISTINGS
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.core.client.Parallel
import com.wutsi.ndopify.web.core.service.TenantContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.ResourceAccessException
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/agent.html` through [AgentProfileController] with a real Thymeleaf engine. */
class AgentProfileTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val agentClient = mock<NdAgentClient>()
    private val listingClient = mock<NdListingClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var parallel: Parallel
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(ProfileFixtures.AGENT).whenever(currentAgent).get()
        doReturn(AgentProfileFixtures.AGENT).whenever(agentClient).get(30)
        doReturn(SearchListingResponse(listings = LISTINGS, total = 6)).whenever(listingClient).searchByAgent(any(), any(), any())
        doReturn(emptyList<ListingImage>()).whenever(listingClient).images(any())
        doReturn(
            GetAgentStatsResponse(
                period = AgentStatsPeriod.LAST_12_MONTHS,
                performances = AgentProfileFixtures.PERFORMANCES,
            ),
        ).whenever(agentClient).stats(any(), any())
        parallel = Parallel()

        val engine = SpringTemplateEngine().apply {
            setTemplateResolver(
                ClassLoaderTemplateResolver().apply {
                    prefix = "templates/"
                    suffix = ".html"
                    characterEncoding = "UTF-8"
                },
            )
        }
        val viewResolver = ThymeleafViewResolver().apply {
            templateEngine = engine
            characterEncoding = "UTF-8"
        }
        mvc = MockMvcBuilders
            .standaloneSetup(
                AgentProfileController(
                    currentAgent,
                    agentClient,
                    listingClient,
                    locationClient,
                    tenantContext,
                    parallel,
                ),
            )
            .setControllerAdvice(SignedInAdvice())
            .setViewResolvers(viewResolver)
            .build()
    }

    @AfterEach
    fun tearDown() {
        parallel.close()
        SecurityContextHolder.clearContext()
    }

    private fun render(id: String = "30", page: Int? = null, period: String? = null): Document {
        val request = get("/agent?id=$id")
        page?.let { request.param("page", it.toString()) }
        period?.let { request.param("period", it) }
        return Jsoup.parse(mvc.perform(request).andReturn().response.contentAsString)
    }

    private fun values(card: Element): List<String> = card.select(".review__value strong").map { it.wholeText() }

    private fun terms(card: Element): List<String> = card.select(".review__term").map { it.text() }

    @Test
    fun profile() {
        val page = render()

        assertEquals("Clarisse Mbarga — Ndopify Partner Central", page.title())
        assertEquals("Clarisse Mbarga", page.selectFirst("h1")?.text())
        assertEquals("Vérifié", page.selectFirst(".agent-badge")?.text())
        assertEquals("Démarcheur · Douala", page.selectFirst(".agent-hero__meta")?.text())
        assertEquals("Membre depuis mars 2023", page.selectFirst(".agent-hero__since")?.text())
        assertEquals(
            listOf("Bonapriso", "Akwa"),
            page.select(".agent-sectors__chip").map { it.text() },
        )
        assertEquals("https://wa.me/237699123456", page.selectFirst(".agent-hero__contact")?.attr("href"))
        assertEquals(
            listOf("Appartement, Bonapriso", "Studio, Akwa", "Maison, Akwa"),
            page.select(".agent-listings [data-listing-title]").map { it.text() },
        )
        assertEquals(
            "/listings/5001?back=/agent?id%3D30%26page%3D1",
            page.selectFirst(".agent-listings [data-listing-link]")?.attr("href"),
        )
        assertEquals("Page 1 sur 2", page.selectFirst(".agent-pagination__page")?.text())
        assertEquals("/agent?id=30&page=2", page.selectFirst("[data-listings-next]")?.attr("href"))
        assertNotNull(page.selectFirst("button.agent-pagination__button[disabled]"))
    }

    @Test
    fun `profile - real estate agent`() {
        doReturn(AgentProfileFixtures.AGENT.copy(agentType = AgentType.REAL_ESTATE_AGENT)).whenever(agentClient).get(30)

        val page = render()

        assertEquals("Agent immobilier · Douala", page.selectFirst(".agent-hero__meta")?.text())
    }

    @Test
    fun `AC3 - each listing card has one link and no visible listing number`() {
        val page = render()

        val items = page.select(".agent-listings > li")
        assertEquals(3, items.size)
        items.forEach { item ->
            assertEquals(1, item.select("[data-listing-card]").size)
            assertEquals(1, item.select("a").size)
        }
        val first = items.first()!!
        assertEquals("/listings/5001?back=/agent?id%3D30%26page%3D1", first.selectFirst("a")?.attr("href"))
        assertEquals("Appartement, Bonapriso", first.selectFirst("[data-listing-title]")?.text())
        assertEquals(1, first.select("[data-listing-card]").size)
        assertNull(page.selectFirst(".agent-listing"))
        assertNull(page.selectFirst("[data-listing-status-tag]"))
        assertEquals("Aucune photo", first.selectFirst("[data-listing-hero-placeholder-text]")?.text())
        val visible = page.clone()
        visible.select(".visually-hidden").remove()
        assertFalse(visible.text().contains("Annonce n°"), visible.text())
    }

    @Test
    fun `AC11 - a published listing under offer shows the Sous offre badge`() {
        doReturn(
            SearchListingResponse(
                listings = LISTINGS.map { if (it.id == 5001L) it.copy(underOffer = true) else it },
                total = 3,
            ),
        ).whenever(listingClient).searchByAgent(any(), any(), any())

        val page = render()

        val cards = page.select(".agent-listings > li")
        assertEquals("Sous offre", cards[0].selectFirst("[data-listing-status-tag]")?.text())
        assertEquals("status-tag status-tag--success", cards[0].selectFirst("[data-listing-status-tag]")?.className())
        assertNull(cards[1].selectFirst("[data-listing-status-tag]"))
    }

    @Test
    fun `AC4 - a furnished rental shows Meuble, an unfurnished one or a sale does not`() {
        val cards = render().select(".agent-listings > li")
        assertEquals("Meublé", cards[0].selectFirst("[data-listing-furnished]")?.text())
        assertNull(cards[1].selectFirst("[data-listing-furnished]"))

        doReturn(
            SearchListingResponse(
                listings = listOf(
                    AgentProfileFixtures.LISTING_APARTMENT.copy(
                        listingType = ListingType.SALE,
                        pricePeriodicityType = PeriodicityType.NONE,
                    ),
                ),
                total = 1,
            ),
        ).whenever(listingClient).searchByAgent(any(), any(), any())

        val sale = render().selectFirst(".agent-listings li")!!
        assertNull(sale.selectFirst("[data-listing-furnished]"))
    }

    @Test
    fun `listing cards use the 960 variant`() {
        doReturn(
            listOf(
                ListingImage(
                    id = 9001,
                    listingId = 5001,
                    url = "https://cdn.ndopify.com/listing/5001/9001.jpg",
                    variants = listOf(
                        ImageVariant(240, 160, "https://ik/9001-240.jpg"),
                        ImageVariant(960, 640, "https://ik/9001-960.jpg"),
                    ),
                ),
            ),
        ).whenever(listingClient).images(5001)

        val page = render()

        assertEquals("https://ik/9001-960.jpg", page.selectFirst(".listing-card img[data-listing-hero]")?.attr("src"))
    }

    @Test
    fun `profile - the page's chrome`() {
        val page = render()

        assertEquals("agent", page.body().attr("data-page"))
        assertEquals("/assets/dist/app.min.css", page.selectFirst("link[href=/assets/dist/app.min.css]")?.attr("href"))
        assertNotNull(page.selectFirst("script[src=/assets/dist/app.min.js]"))
        assertEquals("/manifest.json", page.selectFirst("link[rel=manifest]")?.attr("href"))
        assertEquals(
            listOf("/favicon.ico", "/assets/images/favicon-32.png", "/assets/images/favicon-16.png"),
            page.select("link[rel=icon]").map { it.attr("href") },
        )
        assertEquals(listOf("any", "32x32", "16x16"), page.select("link[rel=icon]").map { it.attr("sizes") })
        assertEquals(
            "/assets/images/apple-touch-icon.png",
            page.selectFirst("link[rel=apple-touch-icon]")?.attr("href"),
        )
        assertNotNull(page.selectFirst("meta[name=apple-mobile-web-app-title]"))
        assertNotNull(page.selectFirst("meta[name=apple-mobile-web-app-capable]"))
        assertNotNull(page.selectFirst("meta[name=mobile-web-app-capable]"))
        assertNotNull(page.selectFirst("nav.user-menu"))
        assertEquals("/", page.selectFirst(".agent-back a")?.attr("href"))
        assertEquals("← Accueil", page.selectFirst(".agent-back a")?.text())
    }

    @Test
    fun `AC6 - a missing agent renders Agent introuvable with no Performance section`() {
        doReturn(null).whenever(agentClient).get(99)

        val page = render("99")

        assertEquals("Agent introuvable — Ndopify Partner Central", page.title())
        assertEquals("Agent introuvable", page.selectFirst(".alert__title")?.text())
        assertNull(page.selectFirst("article[data-agent]"))
        assertNull(page.selectFirst("#performance"))
        assertEquals("/", page.selectFirst(".alert a")?.attr("href"))
    }

    @Test
    fun `AC4 - the agent profile's top back link reads Accueil without a back path and Annonce with one`() {
        assertEquals("← Accueil", render().selectFirst(".agent-back a")?.text())
        val page = Jsoup.parse(
            mvc.perform(get("/agent?id=30&back=/listings/501")).andReturn().response.contentAsString,
        )
        assertEquals("← Annonce", page.selectFirst(".agent-back a")?.text())
    }

    @Test
    fun `missing with a back - the panel returns to the Espace agent`() {
        doReturn(null).whenever(agentClient).get(99)

        val page = Jsoup.parse(
            mvc.perform(get("/agent?id=99&back=/listings/501")).andReturn().response.contentAsString,
        )

        assertEquals("/listings/501", page.selectFirst(".agent-back a")?.attr("href"))
        assertEquals("← Annonce", page.selectFirst(".agent-back a")?.text())
        assertEquals("/", page.selectFirst(".alert a")?.attr("href"))
        assertEquals("Retour à l'espace agent", page.selectFirst(".alert a")?.text())
    }

    @Test
    fun `no listings - no section nor pager`() {
        doReturn(SearchListingResponse()).whenever(listingClient).searchByAgent(any(), any(), any())

        val page = render()

        assertNull(page.selectFirst("#listings"))
        assertNull(page.selectFirst(".agent-pagination"))
    }

    @Test
    fun `listings unavailable - the hint, no cards`() {
        doThrow(ResourceAccessException("down")).whenever(listingClient).searchByAgent(any(), any(), any())

        val page = render()

        assertNotNull(page.selectFirst("#listings"))
        assertEquals("Annonces indisponibles pour le moment. Réessayez plus tard.", page.selectFirst("#listings .alert")?.text())
        assertNull(page.selectFirst(".agent-listing"))
        assertNull(page.selectFirst(".listing-card"))
        assertNull(page.selectFirst(".agent-pagination"))
    }

    @Test
    fun `page 2 - its cards and pager`() {
        val second = LISTINGS.mapIndexed { index, listing -> listing.copy(id = 5004L + index) }
        doReturn(SearchListingResponse(listings = second, total = 6)).whenever(listingClient).searchByAgent(30, 3, 3)

        val page = render(page = 2)

        assertEquals(
            "/listings/5004?back=/agent?id%3D30%26page%3D2",
            page.selectFirst(".agent-listings [data-listing-link]")?.attr("href"),
        )
        assertEquals("Page 2 sur 2", page.selectFirst(".agent-pagination__page")?.text())
        assertEquals("/agent?id=30&page=1", page.selectFirst("[data-listings-prev]")?.attr("href"))
        assertNull(page.selectFirst("[data-listings-next]"))
        assertNotNull(page.selectFirst("button.agent-pagination__button[disabled]"))
    }

    @Test
    fun `AC1 - the WhatsApp action reads WhatsApp, keeps its link and is absent without a number`() {
        val page = render()
        val contact = page.selectFirst(".agent-hero__contact")!!
        assertEquals("WhatsApp", contact.text())
        assertEquals("https://wa.me/237699123456", contact.attr("href"))
        assertEquals("_blank", contact.attr("target"))
        assertEquals("noopener", contact.attr("rel"))
        assertNotNull(contact.selectFirst("svg"))
        assertFalse(contact.text().contains("Contacter sur WhatsApp"))

        doReturn(AgentProfileFixtures.AGENT.copy(whatsappNumber = null)).whenever(agentClient).get(30)
        assertNull(render().selectFirst(".agent-hero__contact"))
    }

    @Test
    fun `AC2 - the WhatsApp action sits in the profile header after the sectors`() {
        val page = render()
        val hero = page.selectFirst("header.agent-hero")!!
        val sectors = hero.selectFirst(".agent-hero__sectors")!!
        val contact = hero.selectFirst(".agent-hero__contact")!!
        assertEquals(hero, contact.parent())
        assertTrue(hero.children().indexOf(sectors) < hero.children().indexOf(contact))
        assertTrue(contact.hasClass("agent-hero__contact"))
    }

    @Test
    fun `AC3 - the own profile heading reads Performance`() {
        doReturn(ProfileFixtures.AGENT).whenever(agentClient).get(20)

        val page = render("20")

        assertEquals("Performance", page.selectFirst("#performance h2")?.text())
        assertEquals("Serge Ngono", page.selectFirst("h1")?.text())
    }

    @Test
    fun `AC3 - the performance heading reads Performance when unavailable`() {
        doThrow(ResourceAccessException("timeout contacting ndopify-server"))
            .whenever(agentClient).stats(any(), any())

        assertEquals("Performance", render().selectFirst("#performance h2")?.text())
    }

    @Test
    fun `AC4 - the listings heading reads Annonces when present or unavailable, and the section stays absent when empty`() {
        val page = render()
        assertEquals("Annonces", page.selectFirst("#listings h2")?.text())
        assertFalse(page.selectFirst("#listings")!!.text().contains("Ses annonces"))

        doThrow(ResourceAccessException("down")).whenever(listingClient).searchByAgent(any(), any(), any())
        assertEquals("Annonces", render().selectFirst("#listings h2")?.text())

        doReturn(SearchListingResponse()).whenever(listingClient).searchByAgent(any(), any(), any())
        assertNull(render().selectFirst("#listings"))
    }

    @Test
    fun `AC5 - the account menu still reads Ma performance while the profile heading reads Performance`() {
        val page = render()

        assertEquals("Performance", page.selectFirst("#performance h2")?.text())
        assertEquals(
            listOf("Ma performance", "Modifier mon profil"),
            page.selectFirst("nav.user-menu")!!.select("a.user-menu__item").map { it.text() },
        )
    }

    @Test
    fun `the peer profile shows the Performance section before Annonces with the default period links`() {
        val page = render()

        val section = page.selectFirst("#performance")!!
        assertEquals("Performance", section.selectFirst("h2")?.text())
        assertEquals("Annonces", page.selectFirst("#listings h2")?.text())
        assertEquals("performance-title", section.selectFirst("h2")?.id())
        assertEquals("performance-title", section.attr("aria-labelledby"))
        val nav = section.selectFirst("nav.period-nav")!!
        assertEquals("Période", nav.attr("aria-label"))
        assertEquals(listOf("12 derniers mois", "Tout le temps"), nav.select("a").map { it.text() })
        assertEquals(listOf("/agent?id=30", "/agent?id=30&period=all"), nav.select("a").map { it.attr("href") })
        assertEquals("page", nav.select("a").first()?.attr("aria-current"))
        assertFalse(nav.select("a").last()!!.hasAttr("aria-current"))
        val html = page.html()
        assertTrue(html.indexOf("id=\"performance\"") < html.indexOf("id=\"listings\""))
        assertTrue(page.selectFirst("main .column")!!.hasClass("column--wide"))
        assertNull(page.selectFirst("[data-screen-state]"))
        assertFalse(page.html().contains("prototype.js"))
        assertFalse(page.html().contains("?state="))
        assertNull(page.selectFirst("#performance [hidden]"))
    }

    @Test
    fun `AC1 - the all-time period marks Tout le temps current`() {
        val page = render(period = "all")

        val links = page.select("#performance .period-nav a")
        assertEquals("12 derniers mois", links[0].text())
        assertFalse(links[0].hasAttr("aria-current"))
        assertEquals("Tout le temps", links[1].text())
        assertEquals("/agent?id=30&period=all", links[1].attr("href"))
        assertEquals("page", links[1].attr("aria-current"))
    }

    @Test
    fun `AC3 - the renamed stats response renders the compact profile section unchanged`() {
        val page = render()

        val section = page.selectFirst("#performance")!!
        val html = page.html()
        assertTrue(html.indexOf("header class=\"agent-hero\"") < html.indexOf("id=\"performance\""))
        assertTrue(html.indexOf("id=\"performance\"") < html.indexOf("id=\"listings\""))
        assertEquals("Performance", section.selectFirst("h2")?.text())
        val nav = section.selectFirst("nav.period-nav")!!
        assertEquals(listOf("12 derniers mois", "Tout le temps"), nav.select("a").map { it.text() })
        assertEquals(listOf("/agent?id=30", "/agent?id=30&period=all"), nav.select("a").map { it.attr("href") })

        val cards = section.select(".performance-types section.card.performance-card")
        assertEquals(2, cards.size)
        val labels = listOf(
            "Taux d'acceptation",
            "Taux de conversion",
            "Taux de visite réalisée",
            "Mandats clôturés",
            "Visites réalisées",
        )
        assertEquals(labels, terms(cards[0]))
        assertEquals(listOf("85\u00A0%", "73\u00A0%", "82\u00A0%", "8", "18"), values(cards[0]))
        assertEquals(labels, terms(cards[1]))
        assertEquals(listOf("80\u00A0%", "50\u00A0%", "63\u00A0%", "2", "5"), values(cards[1]))
    }

    @Test
    fun `AC5 - the compact Performance section shows no total value`() {
        doReturn(
            GetAgentStatsResponse(
                AgentStatsPeriod.LAST_12_MONTHS,
                listOf(
                    AgentProfileFixtures.RENTAL_12M.copy(
                        closedDealsValue = 18_000_000L,
                        earnedCommissions = 640_000L,
                    ),
                    AgentProfileFixtures.SALE_12M.copy(
                        closedDealsValue = 125_000_000L,
                        earnedCommissions = 36_500_000L,
                    ),
                ),
            ),
        ).whenever(agentClient).stats(any(), any())

        val page = render()
        val section = page.selectFirst("#performance")!!

        val labels = listOf(
            "Taux d'acceptation",
            "Taux de conversion",
            "Taux de visite réalisée",
            "Mandats clôturés",
            "Visites réalisées",
        )
        val cards = section.select(".performance-types section.card.performance-card")
        assertEquals(2, cards.size)
        assertEquals(labels, terms(cards[0]))
        assertEquals(labels, terms(cards[1]))
        assertTrue(section.select(".performance-total").isEmpty())
        assertFalse(section.text().contains("Total des"))
        assertFalse(section.text().contains("Commissions"))
    }

    @Test
    fun `AC2 - active Location and Vente cards show the three rates and the two counts`() {
        val page = render()

        val cards = page.select("#performance .performance-types section.card.performance-card")
        assertEquals(2, cards.size)
        assertEquals(listOf("Location", "Vente"), cards.map { it.selectFirst("h2")!!.text() })
        val labels = listOf(
            "Taux d'acceptation",
            "Taux de conversion",
            "Taux de visite réalisée",
            "Mandats clôturés",
            "Visites réalisées",
        )
        assertEquals("performance-RENTAL-card", cards[0].id())
        assertEquals("performance-RENTAL-title", cards[0].attr("aria-labelledby"))
        assertEquals(labels, terms(cards[0]))
        assertEquals(listOf("85\u00A0%", "73\u00A0%", "82\u00A0%", "8", "18"), values(cards[0]))
        assertEquals("performance-SALE-card", cards[1].id())
        assertEquals("performance-SALE-title", cards[1].attr("aria-labelledby"))
        assertEquals(labels, terms(cards[1]))
        assertEquals(listOf("80\u00A0%", "50\u00A0%", "63\u00A0%", "2", "5"), values(cards[1]))

        assertTrue(page.select(".performance-definition").isEmpty())
        assertTrue(page.select(".performance-count").isEmpty())
        val sectionText = page.selectFirst("#performance")!!.text()
        for (forbidden in listOf("Taux d'annulation", "Mandats pris en charge", "En cours", "Annulés", "Clôturés", "Commissions")) {
            assertFalse(sectionText.contains(forbidden), forbidden)
        }
        assertFalse(Regex("(?i)\\b(rang|rank|score|classement)\\b").containsMatchIn(sectionText))
        assertTrue(page.select("[data-rank], .rank, .score").isEmpty())
    }

    @Test
    fun `AC2 - a zero-denominator rate shows an em dash`() {
        doReturn(
            GetAgentStatsResponse(
                AgentStatsPeriod.LAST_12_MONTHS,
                listOf(
                    AgentProfileFixtures.RENTAL_12M.copy(assignedVisits = 0, completedVisits = 0),
                    AgentProfileFixtures.SALE_12M,
                ),
            ),
        ).whenever(agentClient).stats(any(), any())

        val page = render()

        assertEquals(
            listOf("85\u00A0%", "73\u00A0%", "—", "8", "0"),
            values(page.selectFirst("#performance-RENTAL-card")!!),
        )
    }

    @Test
    fun `AC3 - the all-time figures render when ?period=all`() {
        doReturn(
            GetAgentStatsResponse(
                AgentStatsPeriod.ALL_TIME,
                AgentProfileFixtures.PERFORMANCES_ALL_TIME,
            ),
        ).whenever(agentClient).stats(30L, AgentStatsPeriod.ALL_TIME)

        val page = render(period = "all")

        val cards = page.select("#performance .performance-types section.card.performance-card")
        assertEquals(listOf("87\u00A0%", "60\u00A0%", "80\u00A0%", "12", "24"), values(cards[0]))
        assertEquals(listOf("80\u00A0%", "50\u00A0%", "75\u00A0%", "4", "9"), values(cards[1]))
        assertEquals("Clarisse Mbarga", page.selectFirst("h1")?.text())
        assertEquals(
            listOf("Appartement, Bonapriso", "Studio, Akwa", "Maison, Akwa"),
            page.select(".agent-listings [data-listing-title]").map { it.text() },
        )
        assertEquals("À propos", page.selectFirst("#about-title")?.text())
    }

    @Test
    fun `AC4 - inactive type and empty period render Aucune activité`() {
        doReturn(
            GetAgentStatsResponse(
                AgentStatsPeriod.LAST_12_MONTHS,
                listOf(AgentProfileFixtures.RENTAL_12M, AgentProfileFixtures.ZERO_SALE),
            ),
        ).whenever(agentClient).stats(any(), any())

        val partial = render()
        val partialCards = partial.select("#performance .performance-types section.card.performance-card")
        assertEquals(listOf("Location", "Vente"), partialCards.map { it.selectFirst("h2")!!.text() })
        assertEquals(5, partialCards[0].select(".review__item").size)
        val emptySale = partialCards[1].selectFirst("p")!!
        assertEquals("Aucune activité", emptySale.text())
        assertTrue(emptySale.hasClass("section-empty"))
        assertTrue(partialCards[1].select(".review__item").isEmpty())
        assertFalse(partialCards[1].text().contains("0\u00A0%"))

        doReturn(
            GetAgentStatsResponse(
                AgentStatsPeriod.LAST_12_MONTHS,
                listOf(AgentProfileFixtures.ZERO_RENTAL, AgentProfileFixtures.ZERO_SALE),
            ),
        ).whenever(agentClient).stats(any(), any())

        val empty = render()
        val alert = empty.selectFirst("#performance .alert--info")!!
        assertEquals(
            listOf("Pas encore d'activité sur cette période"),
            alert.select("p").map { it.text() },
        )
        val emptyCards = empty.select("#performance .performance-types section.card.performance-card")
        assertEquals(listOf("Location", "Vente"), emptyCards.map { it.selectFirst("h2")!!.text() })
        val emptyParagraphs = emptyCards.map { it.selectFirst("p")!! }
        assertEquals(listOf("Aucune activité", "Aucune activité"), emptyParagraphs.map { it.text() })
        assertTrue(emptyParagraphs.all { it.hasClass("section-empty") })
        assertTrue(emptyCards.all { it.select(".review__item").isEmpty() })
        assertFalse(empty.selectFirst("#performance")!!.text().contains("0\u00A0%"))
        val nav = empty.selectFirst("#performance .period-nav")!!
        assertEquals("/agent?id=30", nav.select("a").first()?.attr("href"))
        assertEquals("page", nav.select("a").first()?.attr("aria-current"))
        assertFalse(nav.select("a").last()!!.hasAttr("aria-current"))
    }

    @Test
    fun `AC2 - the agent profile sections are section blocks in one section list`() {
        val page = render()

        val list = page.selectFirst(".section-list")!!
        val sections = list.select("> section.section")
        assertEquals(3, sections.size)
        assertEquals("performance", sections[0].id())
        assertEquals("listings", sections[1].id())
        assertEquals("about-title", sections[2].selectFirst("h2")?.id())
        assertTrue(page.select(".home-section").isEmpty())
        assertNull(list.selectFirst(".agent-hero"))
        assertNotNull(page.selectFirst("article[data-agent] > header.agent-hero"))
    }

    @Test
    fun `AC5 - an unavailable performance read keeps the rest of the profile`() {
        doThrow(ResourceAccessException("timeout contacting ndopify-server"))
            .whenever(agentClient).stats(any(), any())

        val result = mvc.perform(get("/agent?id=30")).andReturn()
        val page = Jsoup.parse(result.response.contentAsString)

        assertEquals(200, result.response.status)
        assertEquals("Clarisse Mbarga", page.selectFirst("h1")?.text())
        assertNotNull(page.selectFirst("nav.user-menu"))
        assertEquals(
            listOf("Appartement, Bonapriso", "Studio, Akwa", "Maison, Akwa"),
            page.select(".agent-listings [data-listing-title]").map { it.text() },
        )
        assertEquals("À propos", page.selectFirst("#about-title")?.text())
        val alert = page.selectFirst("#performance .alert--warning")!!
        assertEquals("Performance indisponible pour le moment. Réessayez plus tard.", alert.text())
        assertNull(alert.selectFirst(".btn"))
        assertNull(page.selectFirst("#performance nav.period-nav"))
        assertNull(page.selectFirst("#performance .performance-types"))
        assertFalse(page.html().contains("timeout contacting ndopify-server"))
        assertFalse(page.html().contains("ResourceAccessException"))
        assertFalse(page.text().contains("Exception"))
    }
}
