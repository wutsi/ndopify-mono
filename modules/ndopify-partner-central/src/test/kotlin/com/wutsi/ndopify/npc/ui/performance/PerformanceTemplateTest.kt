package com.wutsi.ndopify.npc.ui.performance

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.agent.dto.GetAgentStatsResponse
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.RENTAL_12M
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.RENTAL_ALL_TIME
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.SALE_12M
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.SALE_ALL_TIME
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.VISITS_ONLY
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.ZERO_RENTAL
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.ZERO_SALE
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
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

/** Renders `templates/performance.html` through [PerformanceController] with a real Thymeleaf engine. */
class PerformanceTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val agentClient = mock<NdAgentClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        val locationClient = mock<NdLocationClient>()
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(ProfileFixtures.AGENT).whenever(currentAgent).get()
        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(RENTAL_12M, SALE_12M)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)
        doReturn(GetAgentStatsResponse(AgentStatsPeriod.ALL_TIME, listOf(RENTAL_ALL_TIME, SALE_ALL_TIME)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.ALL_TIME)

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
            .standaloneSetup(PerformanceController(currentAgent, agentClient, tenantContext))
            .setControllerAdvice(SignedInAdvice(), HttpClientErrorHandler(mock()))
            .setViewResolvers(viewResolver)
            .build()
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    private fun render(url: String = "/performance"): Document =
        Jsoup.parse(mvc.perform(get(url)).andReturn().response.contentAsString)

    private fun countTerms(card: Element): List<String> =
        card.select("dl.review .review__item").drop(4).map { it.selectFirst(".review__term")!!.text() }

    private fun countValues(card: Element): List<String> =
        card.select("dl.review .review__item").drop(4).map { it.selectFirst(".review__value")!!.wholeText() }

    private fun countValue(card: Element, label: String): String? =
        card.select("dl.review .review__item")
            .firstOrNull { it.selectFirst(".review__term")?.text() == label }
            ?.selectFirst(".review__value")
            ?.text()

    private fun money(card: Element, label: String): String? =
        card.select("dl.review .review__item")
            .firstOrNull { it.selectFirst(".review__term")?.text() == label }
            ?.selectFirst(".review__value")
            ?.wholeText()

    @Test
    fun `AC5 - the standalone Ma performance page and the account menu keep their wording`() {
        val page = render()

        assertEquals("Ma performance — Ndopify Partner Central", page.title())
        assertEquals("Ma performance", page.selectFirst("h1")?.text())
        assertEquals(
            listOf("Ma performance", "Modifier mon profil"),
            page.selectFirst(".user-menu")!!.select("a.user-menu__item").map { it.text() },
        )
    }

    @Test
    fun `AC1 - the account menu opens Ma performance with the period links and default`() {
        val page = render()

        assertEquals("Ma performance — Ndopify Partner Central", page.title())
        assertEquals("Ma performance", page.selectFirst("h1")?.text())
        assertEquals("performance", page.body().attr("data-page"))
        val menu = page.selectFirst(".user-menu")!!
        assertEquals(
            listOf("Ma performance", "Modifier mon profil"),
            menu.select("a.user-menu__item").map { it.text() },
        )
        assertEquals(
            listOf("/performance", "/profile"),
            menu.select("a.user-menu__item").map { it.attr("href") },
        )
        assertEquals("page", menu.selectFirst(".user-menu__item[href=/performance]")?.attr("aria-current"))
        assertFalse(menu.selectFirst(".user-menu__item[href=/profile]")!!.hasAttr("aria-current"))

        val nav = page.selectFirst("nav.period-nav")!!
        assertEquals("Période", nav.attr("aria-label"))
        assertEquals(listOf("12 derniers mois", "Tout le temps"), nav.select("a").map { it.text() })
        assertEquals(listOf("/performance", "/performance?period=all"), nav.select("a").map { it.attr("href") })
        assertEquals("page", nav.select("a").first()?.attr("aria-current"))
        assertFalse(nav.select("a").last()!!.hasAttr("aria-current"))
        assertNull(page.selectFirst("[data-screen-state]"))
        assertFalse(page.html().contains("prototype.js"))
        assertFalse(page.html().contains("?state="))
    }

    @Test
    fun `all time marks Tout le temps current`() {
        val page = render("/performance?period=all")

        val nav = page.selectFirst("nav.period-nav")!!
        assertFalse(nav.select("a").first()!!.hasAttr("aria-current"))
        assertEquals("page", nav.select("a").last()?.attr("aria-current"))
        val rental = page.selectFirst("#performance-RENTAL-card")!!
        assertEquals("80\u00A0%", rental.selectFirst(".performance-value")?.wholeText())
        assertEquals("12 sur 15", rental.select(".performance-count").first()?.wholeText())
    }

    @Test
    fun `AC5 - active Location and Vente cards show rates, definitions and counts`() {
        val page = render()

        val container = page.selectFirst("div.performance-types")!!
        val cards = container.select("section.card.performance-card")
        assertEquals(2, cards.size)
        assertEquals(listOf("Location", "Vente"), cards.map { it.selectFirst("h2")!!.text() })

        val rental = cards[0]
        assertEquals("performance-RENTAL-card", rental.id())
        assertEquals("performance-RENTAL-title", rental.selectFirst("h2")?.id())
        assertEquals("performance-RENTAL-title", rental.attr("aria-labelledby"))
        val rentalRates = rental.select("dl.review.review--reference .review__item")
        assertEquals(11, rentalRates.size)
        assertEquals(
            listOf("Taux d'acceptation", "Taux de conversion", "Taux d'annulation", "Taux de visite réalisée"),
            rental.select(".review__term > span:first-child").map { it.text() },
        )
        assertEquals(
            listOf(
                "Acceptées sur attributions répondues",
                "Clôturés sur mandats pris en charge",
                "Annulés sur mandats pris en charge",
                "Visites réalisées sur visites attribuées",
            ),
            rental.select(".performance-definition").map { it.text() },
        )
        assertEquals(
            listOf("78\u00A0%", "57\u00A0%", "14\u00A0%", "73\u00A0%"),
            rental.select(".performance-value").map { it.wholeText() },
        )
        assertEquals(
            listOf("7 sur 9", "4 sur 7", "1 sur 7", "11 sur 15"),
            rental.select(".performance-count").map { it.wholeText() },
        )
        assertEquals(
            listOf(
                "Mandats pris en charge",
                "En cours",
                "Annulés",
                "Clôturés",
                "Total des locations",
                "Commissions",
                "Visites réalisées",
            ),
            rentalRates.drop(4).map { it.selectFirst(".review__term")!!.text() },
        )
        assertEquals(
            listOf("7", "2", "1", "4", "18M\u00A0FCFA", "640K\u00A0FCFA", "11"),
            rentalRates.drop(4).map { it.selectFirst(".review__value")!!.wholeText() },
        )

        val sale = cards[1]
        assertEquals("performance-SALE-card", sale.id())
        assertEquals("performance-SALE-title", sale.attr("aria-labelledby"))
        assertEquals(
            listOf("83\u00A0%", "40\u00A0%", "20\u00A0%", "67\u00A0%"),
            sale.select(".performance-value").map { it.wholeText() },
        )
        assertEquals(
            listOf("5 sur 6", "2 sur 5", "1 sur 5", "4 sur 6"),
            sale.select(".performance-count").map { it.wholeText() },
        )
        assertEquals(
            listOf("Mandats pris en charge", "En cours", "Annulés", "Clôturés", "Total des ventes", "Commissions", "Visites réalisées"),
            countTerms(sale),
        )
        assertEquals(
            listOf("5", "2", "1", "2", "125M\u00A0FCFA", "36,5M\u00A0FCFA", "4"),
            countValues(sale),
        )
    }

    @Test
    fun `AC3 - Ma performance shows the approved definition in every state that renders an active card`() {
        val default = render()
        assertEquals(
            "Acceptées sur attributions répondues",
            default.selectFirst("#performance-RENTAL-card .performance-definition")?.text(),
        )
        assertEquals(
            "Acceptées sur attributions répondues",
            default.selectFirst("#performance-SALE-card .performance-definition")?.text(),
        )
        assertFalse(default.text().contains("offres répondues"))

        val allTime = render("/performance?period=all")
        assertEquals(
            "Acceptées sur attributions répondues",
            allTime.selectFirst("#performance-RENTAL-card .performance-definition")?.text(),
        )
        assertFalse(allTime.text().contains("offres répondues"))

        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(RENTAL_12M, ZERO_SALE)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)
        val inactiveType = render()
        assertEquals(
            "Acceptées sur attributions répondues",
            inactiveType.selectFirst("#performance-RENTAL-card .performance-definition")?.text(),
        )
        assertFalse(inactiveType.text().contains("offres répondues"))

        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(VISITS_ONLY, ZERO_SALE)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)
        val zeroClosed = render()
        assertEquals(
            "Acceptées sur attributions répondues",
            zeroClosed.selectFirst("#performance-RENTAL-card .performance-definition")?.text(),
        )
        assertFalse(zeroClosed.text().contains("offres répondues"))

        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(ZERO_RENTAL, ZERO_SALE)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)
        val noActivity = render()
        assertTrue(noActivity.select(".performance-definition").isEmpty())
        assertFalse(noActivity.text().contains("offres répondues"))
    }

    @Test
    fun `AC1 - active cards show the bold tenant-formatted total after Clôturés`() {
        val page = render()

        assertEquals(4, page.select("dd.performance-total").size)
        assertEquals(
            listOf("18M\u00A0FCFA", "640K\u00A0FCFA", "125M\u00A0FCFA", "36,5M\u00A0FCFA"),
            page.select("dd.performance-total").map { it.wholeText() },
        )

        val rental = page.selectFirst("#performance-RENTAL-card")!!
        assertEquals(
            listOf(
                "Mandats pris en charge",
                "En cours",
                "Annulés",
                "Clôturés",
                "Total des locations",
                "Commissions",
                "Visites réalisées",
            ),
            countTerms(rental),
        )
        val rentalTotal = rental.selectFirst("dd.performance-total")!!
        assertEquals("Total des locations", rentalTotal.previousElementSibling()?.text())
        assertEquals("18M\u00A0FCFA", rentalTotal.wholeText())

        val sale = page.selectFirst("#performance-SALE-card")!!
        assertEquals(
            listOf(
                "Mandats pris en charge",
                "En cours",
                "Annulés",
                "Clôturés",
                "Total des ventes",
                "Commissions",
                "Visites réalisées",
            ),
            countTerms(sale),
        )
        val saleTotal = sale.selectFirst("dd.performance-total")!!
        assertEquals("Total des ventes", saleTotal.previousElementSibling()?.text())
        assertEquals("125M\u00A0FCFA", saleTotal.wholeText())
    }

    @Test
    fun `AC2 - switching to all time recomputes the totals with the closed counts`() {
        val recent = render()
        val recentRental = recent.selectFirst("#performance-RENTAL-card")!!
        val recentSale = recent.selectFirst("#performance-SALE-card")!!
        assertEquals("4", countValue(recentRental, "Clôturés"))
        assertEquals("18M\u00A0FCFA", recentRental.selectFirst("dd.performance-total")?.wholeText())
        assertEquals("2", countValue(recentSale, "Clôturés"))
        assertEquals("125M\u00A0FCFA", recentSale.selectFirst("dd.performance-total")?.wholeText())

        val all = render("/performance?period=all")
        val allRental = all.selectFirst("#performance-RENTAL-card")!!
        val allSale = all.selectFirst("#performance-SALE-card")!!
        assertEquals("6", countValue(allRental, "Clôturés"))
        assertEquals("27M\u00A0FCFA", allRental.selectFirst("dd.performance-total")?.wholeText())
        assertEquals("2", countValue(allSale, "Clôturés"))
        assertEquals("125M\u00A0FCFA", allSale.selectFirst("dd.performance-total")?.wholeText())
    }

    @Test
    fun `AC3 - zero closed shows 0 FCFA while inactive shows no total`() {
        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(VISITS_ONLY, ZERO_SALE)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)

        val page = render()
        val rental = page.selectFirst("#performance-RENTAL-card")!!
        assertEquals(listOf("—", "—", "—", "50\u00A0%"), rental.select(".performance-value").map { it.wholeText() })
        assertEquals(
            listOf("0 sur 0", "0 sur 0", "0 sur 0", "2 sur 4"),
            rental.select(".performance-count").map { it.wholeText() },
        )
        val total = rental.selectFirst("dd.performance-total")!!
        assertEquals("Total des locations", total.previousElementSibling()?.text())
        assertEquals("0\u00A0FCFA", total.wholeText())
        assertEquals("0\u00A0FCFA", money(rental, "Commissions"))

        val sale = page.selectFirst("#performance-SALE-card")!!
        val emptySale = sale.selectFirst("p")!!
        assertEquals("Aucune activité", emptySale.text())
        assertTrue(emptySale.hasClass("section-empty"))
        assertNull(sale.selectFirst("dd.performance-total"))
        assertFalse(sale.text().contains("Total des"))
    }

    @Test
    fun `AC4 - an older server omitting closedDealsValue shows no total row or false zero`() {
        doReturn(
            GetAgentStatsResponse(
                AgentStatsPeriod.LAST_12_MONTHS,
                listOf(
                    RENTAL_12M.copy(closedDealsValue = null, earnedCommissions = null),
                    SALE_12M.copy(closedDealsValue = null, earnedCommissions = null),
                ),
            ),
        ).whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)

        val page = render()

        assertTrue(page.select("dd.performance-total").isEmpty())
        assertFalse(page.text().contains("Total des"))
        assertFalse(page.text().contains("Commissions"))
        assertFalse(page.text().contains("0\u00A0FCFA"))
        val rental = page.selectFirst("#performance-RENTAL-card")!!
        assertEquals(4, rental.select(".performance-value").size)
        assertEquals(
            listOf("Mandats pris en charge", "En cours", "Annulés", "Clôturés", "Visites réalisées"),
            countTerms(rental),
        )
        assertEquals(listOf("7", "2", "1", "4", "11"), countValues(rental))
        val sale = page.selectFirst("#performance-SALE-card")!!
        assertEquals(4, sale.select(".performance-value").size)
        assertEquals(listOf("5", "2", "1", "2", "4"), countValues(sale))
    }

    @Test
    fun `AC1 - the Commissions row follows the closed-deals total with the tenant's short money`() {
        val page = render()

        val rental = page.selectFirst("#performance-RENTAL-card")!!
        assertEquals(
            listOf(
                "Mandats pris en charge",
                "En cours",
                "Annulés",
                "Clôturés",
                "Total des locations",
                "Commissions",
                "Visites réalisées",
            ),
            countTerms(rental),
        )
        assertEquals(
            listOf("7", "2", "1", "4", "18M\u00A0FCFA", "640K\u00A0FCFA", "11"),
            countValues(rental),
        )
        val commissions = rental.select("dd.performance-total")[1]
        assertEquals("Commissions", commissions.previousElementSibling()?.text())
        assertEquals("640K\u00A0FCFA", commissions.wholeText())

        val sale = page.selectFirst("#performance-SALE-card")!!
        assertEquals(
            listOf("Mandats pris en charge", "En cours", "Annulés", "Clôturés", "Total des ventes", "Commissions", "Visites réalisées"),
            countTerms(sale),
        )
        assertEquals(
            listOf("5", "2", "1", "2", "125M\u00A0FCFA", "36,5M\u00A0FCFA", "4"),
            countValues(sale),
        )
    }

    @Test
    fun `AC2 - Tout le temps recomputes the Commissions row`() {
        val all = render("/performance?period=all")

        assertEquals("1M\u00A0FCFA", money(all.selectFirst("#performance-RENTAL-card")!!, "Commissions"))
        assertEquals("40M\u00A0FCFA", money(all.selectFirst("#performance-SALE-card")!!, "Commissions"))
    }

    @Test
    fun `AC3 - an active type with no recorded commission shows 0 FCFA`() {
        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(VISITS_ONLY, ZERO_SALE)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)

        val rental = render().selectFirst("#performance-RENTAL-card")!!

        assertEquals("0\u00A0FCFA", money(rental, "Commissions"))
        assertEquals("Total des locations", rental.select("dd.performance-total")[0].previousElementSibling()?.text())
        assertEquals("Commissions", rental.select("dd.performance-total")[1].previousElementSibling()?.text())
    }

    @Test
    fun `AC4 - an older server omitting earnedCommissions shows no Commissions row`() {
        doReturn(
            GetAgentStatsResponse(
                AgentStatsPeriod.LAST_12_MONTHS,
                listOf(RENTAL_12M.copy(earnedCommissions = null), SALE_12M.copy(earnedCommissions = null)),
            ),
        ).whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)

        val page = render()
        val rental = page.selectFirst("#performance-RENTAL-card")!!

        assertEquals(
            listOf("Mandats pris en charge", "En cours", "Annulés", "Clôturés", "Total des locations", "Visites réalisées"),
            countTerms(rental),
        )
        assertFalse(page.text().contains("Commissions"))
    }

    @Test
    fun `AC5 - the default render is complete without JavaScript and carries no prototype state`() {
        val page = render()

        assertFalse(page.html().contains("prototype.js"))
        assertFalse(page.html().contains("?state="))
        assertNull(page.selectFirst("[data-screen-state]"))
        assertEquals(4, page.select("dd.performance-total").size)
        assertEquals(
            listOf("18M\u00A0FCFA", "640K\u00A0FCFA", "125M\u00A0FCFA", "36,5M\u00A0FCFA"),
            page.select("dd.performance-total").map { it.wholeText() },
        )
        assertEquals(listOf("Location", "Vente"), page.select("section.performance-card > h2").map { it.text() })
    }

    @Test
    fun `AC6 - inactive type and empty period render Aucune activité`() {
        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(RENTAL_12M, ZERO_SALE)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)

        val partial = render()
        val partialCards = partial.select("div.performance-types section.performance-card")
        assertEquals(2, partialCards.size)
        assertEquals("Location", partialCards[0].selectFirst("h2")?.text())
        assertNotNull(partialCards[0].selectFirst("dl.review"))
        assertEquals("Vente", partialCards[1].selectFirst("h2")?.text())
        val emptySale = partialCards[1].selectFirst("p")!!
        assertEquals("Aucune activité", emptySale.text())
        assertTrue(emptySale.hasClass("section-empty"))
        assertNull(partialCards[1].selectFirst("dl.review"))
        assertFalse(partialCards[1].text().contains("0\u00A0%"))
        assertNull(partial.selectFirst(".alert--info"))

        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(ZERO_RENTAL, ZERO_SALE)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)

        val empty = render()
        val alert = empty.selectFirst("div.alert.alert--info")!!
        assertEquals("Pas encore d'activité sur cette période", alert.selectFirst(".alert__title")?.text())
        assertEquals(
            "Les statistiques apparaissent après avoir accepté et clos des mandats et réalisé des visites.",
            alert.selectFirst(".alert__title + p")?.text(),
        )
        val emptyCards = empty.select("div.performance-types section.performance-card")
        assertEquals(listOf("Location", "Vente"), emptyCards.map { it.selectFirst("h2")!!.text() })
        val emptyParagraphs = emptyCards.map { it.selectFirst("p")!! }
        assertEquals(listOf("Aucune activité", "Aucune activité"), emptyParagraphs.map { it.text() })
        assertTrue(emptyParagraphs.all { it.hasClass("section-empty") })
        assertTrue(emptyCards.all { it.selectFirst("dl.review") == null && !it.text().contains("0\u00A0%") })
        val nav = empty.selectFirst("nav.period-nav")!!
        assertEquals(listOf("/performance", "/performance?period=all"), nav.select("a").map { it.attr("href") })
        assertEquals("page", nav.select("a").first()?.attr("aria-current"))
    }

    @Test
    fun `AC7 - a failed read shows the unavailable state with a retry`() {
        doThrow(ResourceAccessException("timeout contacting ndopify-server"))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)
        doThrow(ResourceAccessException("timeout contacting ndopify-server"))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.ALL_TIME)

        val default = render()
        assertEquals("Ma performance", default.selectFirst("h1")?.text())
        assertNotNull(default.selectFirst("nav.user-menu"))
        assertNull(default.selectFirst("nav.period-nav"))
        assertNull(default.selectFirst("div.performance-types"))
        val defaultAlert = default.selectFirst("div.alert.alert--warning")!!
        assertTrue(defaultAlert.text().contains("Performance indisponible pour le moment. Réessayez plus tard."))
        assertEquals("/performance", defaultAlert.selectFirst("a.btn.btn--primary")?.attr("href"))
        assertEquals("Réessayer", defaultAlert.selectFirst("a.btn.btn--primary")?.text())
        assertFalse(default.html().contains("timeout"))
        assertFalse(default.text().contains("Exception"))

        val all = render("/performance?period=all")
        val allAlert = all.selectFirst("div.alert.alert--warning")!!
        assertEquals("/performance?period=all", allAlert.selectFirst("a.btn.btn--primary")?.attr("href"))
        assertFalse(all.html().contains("timeout"))
    }

    @Test
    fun `zero denominator renders a dash with 0 sur 0`() {
        doReturn(GetAgentStatsResponse(AgentStatsPeriod.LAST_12_MONTHS, listOf(VISITS_ONLY, SALE_12M)))
            .whenever(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)

        val rental = render().selectFirst("#performance-RENTAL-card")!!

        assertEquals(listOf("—", "—", "—", "50\u00A0%"), rental.select(".performance-value").map { it.wholeText() })
        assertEquals(
            listOf("0 sur 0", "0 sur 0", "0 sur 0", "2 sur 4"),
            rental.select(".performance-count").map { it.wholeText() },
        )
        assertFalse(rental.text().contains("0\u00A0%"))
    }

    @Test
    fun `AC3 - the renamed stats response renders the Ma performance rates, counts and total`() {
        val page = render()

        assertEquals("Ma performance", page.selectFirst("h1")?.text())
        val nav = page.selectFirst("nav.period-nav")!!
        assertEquals(listOf("/performance", "/performance?period=all"), nav.select("a").map { it.attr("href") })

        val rental = page.selectFirst("#performance-RENTAL-card")!!
        assertEquals(
            listOf("78\u00A0%", "57\u00A0%", "14\u00A0%", "73\u00A0%"),
            rental.select(".performance-value").map { it.wholeText() },
        )
        assertEquals(
            listOf("7 sur 9", "4 sur 7", "1 sur 7", "11 sur 15"),
            rental.select(".performance-count").map { it.wholeText() },
        )
        assertEquals(
            listOf("7", "2", "1", "4", "18M\u00A0FCFA", "640K\u00A0FCFA", "11"),
            rental.select("dl.review .review__item").drop(4).map { it.selectFirst(".review__value")!!.wholeText() },
        )

        val sale = page.selectFirst("#performance-SALE-card")!!
        assertEquals(
            listOf("83\u00A0%", "40\u00A0%", "20\u00A0%", "67\u00A0%"),
            sale.select(".performance-value").map { it.wholeText() },
        )
        assertEquals(
            listOf("5 sur 6", "2 sur 5", "1 sur 5", "4 sur 6"),
            sale.select(".performance-count").map { it.wholeText() },
        )
        assertEquals(
            listOf("5", "2", "1", "2", "125M\u00A0FCFA", "36,5M\u00A0FCFA", "4"),
            sale.select("dl.review .review__item").drop(4).map { it.selectFirst(".review__value")!!.wholeText() },
        )
    }

    @Test
    fun `the page has one h1, both card headings in order and no hidden prototype states`() {
        val page = render()

        assertEquals(1, page.select("h1").size)
        assertEquals(listOf("Location", "Vente"), page.select("section.performance-card > h2").map { it.text() })
        assertNull(page.selectFirst("[data-screen-state]"))
        assertTrue(page.select("section.performance-card > dl.review").isNotEmpty())
        assertEquals(2, page.select("section.performance-card").size)
    }
}
