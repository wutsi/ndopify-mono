package com.wutsi.ndopify.npc.ui.home

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.customer.dto.CustomerSummary
import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.AssignmentSummary
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateSummary
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdAssignmentClient
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdKycClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.client.ndopify.NdVisitClient
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.ScriptFixtures
import com.wutsi.ndopify.npc.ui.assignment.AssignmentController
import com.wutsi.ndopify.npc.ui.home.AssignmentViewsTest.Companion.ASSIGNMENT
import com.wutsi.ndopify.npc.ui.home.AssignmentViewsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateSummariesTest
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.npc.ui.visit.VisitController
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures
import com.wutsi.ndopify.npc.ui.visit.VisitRules
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.party.dto.Party
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.visit.dto.CoBrokerageVisitSummary
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitSummary
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.web.core.client.Parallel
import com.wutsi.ndopify.web.core.service.TenantContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.ResourceAccessException
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import java.time.Clock
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Renders the *Mandats proposés* section of `templates/index.html` through [HomeController] with a real Thymeleaf
 * engine. The profile section is covered by `ProfileTemplateTest`.
 */
class HomeTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val kycClient = mock<NdKycClient>()
    private val assignmentClient = mock<NdAssignmentClient>()
    private val mandateClient = mock<NdMandateClient>()
    private val listingClient = mock<NdListingClient>()
    private val visitClient = mock<NdVisitClient>()
    private val customerClient = mock<NdCustomerClient>()
    private val agentClient = mock<NdAgentClient>()
    private val offerClient = mock<NdOfferClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private val clock = mock<Clock>()
    private val parallel = Parallel()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(AssignmentViewsTest.NOW).whenever(clock).millis()
        doReturn(listOf(ASSIGNMENT)).whenever(assignmentClient).pending(AGENT.id)
        doReturn(listOf(MandateSummariesTest.summary(MANDATE))).whenever(mandateClient).offered(AGENT.id)
        doReturn(
            listOf(
                MandateSummariesTest.summary(MandateCardsTest.MANDATE),
                MandateSummariesTest.summary(
                    MandateCardsTest.MANDATE.copy(id = 202, status = MandateStatus.PENDING_APPROVAL, contractId = "c-202"),
                ),
            ),
        ).whenever(mandateClient).active(AGENT.id)
        doReturn(emptyList<MandateSummary>()).whenever(mandateClient).ended(any(), any())
        stubVisits(emptyList(), now = AssignmentViewsTest.NOW)
        doReturn(emptyList<CustomerSummary>()).whenever(customerClient).search(any())
        doReturn(SearchAgentOffersResponse()).whenever(offerClient).home(any())

        mvc = newMvc(newController())
    }

    private fun newController(endedDays: Long = 7L): HomeController = HomeController(
        currentAgent,
        kycClient,
        assignmentClient,
        mandateClient,
        listingClient,
        visitClient,
        customerClient,
        agentClient,
        offerClient,
        locationClient,
        tenantContext,
        clock,
        parallel,
        endedDays,
    )

    private fun newMvc(controller: HomeController): MockMvc {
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
        return MockMvcBuilders
            .standaloneSetup(controller, AssignmentController(assignmentClient))
            .setControllerAdvice(SignedInAdvice())
            .setViewResolvers(viewResolver)
            .build()
    }

    @AfterEach
    fun tearDown() {
        parallel.close()
        SecurityContextHolder.clearContext()
    }

    private fun render(request: AbstractMockHttpServletRequestBuilder<*>): Document = render(mvc, request)

    private fun render(mockMvc: MockMvc, request: AbstractMockHttpServletRequestBuilder<*>): Document =
        Jsoup.parse(mockMvc.perform(request).andReturn().response.contentAsString)

    private fun stubCoBrokerageVisit() {
        doReturn(
            listOf(
                CoBrokerageVisitSummary(
                    id = 8001,
                    listingId = 501,
                    agentId = VisitFixtures.OTHER_AGENT_ID,
                    status = VisitStatus.CONFIRMED,
                    type = VisitType.ON_SITE,
                    scheduledAt = Date(VisitFixtures.NOW),
                ),
            ),
        ).whenever(visitClient).coBrokerage()
        doReturn(listOf(VisitFixtures.listingSummary().copy(id = 501)))
            .whenever(listingClient).searchOwnByIds(listOf(501L), AGENT.id)
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)
    }

    private fun stubVisits(visits: List<VisitSummary>, now: Long = VisitFixtures.NOW) {
        doReturn(visits).whenever(visitClient).search(
            AGENT.id,
            VisitRules.HOME,
            HomeController.VISITS_LIMIT,
            null,
            HomeGrace.from(now, 7),
        )
    }

    @Test
    fun `the account menu names the signed-in agent and opens its agent page`() {
        val page = render(get("/"))

        val account = page.selectFirst(".user-menu__list > li")!!.selectFirst("a.user-menu__account")!!
        assertEquals("/agent?id=20", account.attr("href"))
        assertEquals("Serge Ngono", account.selectFirst(".user-menu__account-name")?.text())
        assertEquals("serge@gmail.com", account.selectFirst(".user-menu__account-email")?.text())
        assertEquals(AGENT.party.photoUrl, account.selectFirst(".user-menu__account-photo img")?.attr("src"))
        assertEquals(
            listOf("Ma performance", "Modifier mon profil"),
            page.select("a.user-menu__item").map { it.text() },
        )
        assertEquals(listOf("/performance", "/profile"), page.select("a.user-menu__item").map { it.attr("href") })
        assertNull(page.selectFirst(".user-menu__item[aria-current]"))
    }

    @Test
    fun `an agent without a photo shows its initials in the account block`() {
        doReturn(AGENT.copy(party = AGENT.party.copy(photoUrl = null))).whenever(currentAgent).get()

        val account = render(get("/")).selectFirst("a.user-menu__account")!!

        assertEquals("SN", account.selectFirst(".user-menu__account-photo span")?.text())
        assertNull(account.selectFirst(".user-menu__account-photo img"))
    }

    @Test
    fun `the telegram banner links to the connect page`() {
        val page = render(get("/"))

        val banner = page.select("[data-telegram-banner]")
        assertEquals(1, banner.size)
        assertEquals("/telegram", banner.first()?.selectFirst("a")?.attr("href"))
        assertEquals("Connecter Telegram", banner.first()?.selectFirst("a")?.text())
    }

    @Test
    fun `a connected agent gets no telegram banner`() {
        doReturn(AGENT.copy(telegramConnected = true)).whenever(currentAgent).get()

        val page = render(get("/"))

        assertNull(page.selectFirst("[data-telegram-banner]"))
    }

    @Test
    fun assignment() {
        val page = render(get("/"))

        val card = page.selectFirst("[data-assignment]")!!
        assertEquals("assignment-7", card.id())
        assertEquals("7", card.attr("data-assignment-id"))
        assertEquals((AssignmentViewsTest.NOW + 52 * 60_000L).toString(), card.attr("data-expires-at"))
        assertEquals("Locataire", card.selectFirst("h3 [data-deal-tag]")?.previousElementSibling()?.text())
        assertEquals("Location", card.selectFirst("h3 [data-deal-tag]")?.text())
        assertEquals("search", card.selectFirst("h3 [data-mandate-kind]")?.attr("data-mandate-kind"))
        assertEquals("true", card.selectFirst("h3 [data-mandate-kind] svg")?.attr("aria-hidden"))
        assertEquals("52 min", card.selectFirst("[data-timer-value]")?.text())
        assertEquals("Secteurs", card.selectFirst("[data-fact=sector]")?.previousElementSibling()?.text())
        assertEquals("Bonapriso, Akwa", card.selectFirst("[data-fact=sector]")?.text())
        assertEquals("150K\u00a0FCFA / mois", card.selectFirst("[data-fact=price]")?.wholeText())
        assertEquals("Dans moins d'1 mois", card.selectFirst("[data-fact=moving]")?.text())
        assertEquals("/assignments/7/accept", card.selectFirst("form[data-accept-form]")?.attr("action"))
        assertEquals("post", card.selectFirst("form[data-accept-form]")?.attr("method"))
        assertEquals("/?decline=7#assignment-7", card.selectFirst("a[data-decline]")?.attr("href"))
        assertFalse(card.selectFirst("[data-actions]")!!.hasAttr("hidden"))
        assertTrue(card.selectFirst("[data-decline-confirm]")!!.hasAttr("hidden"))
        assertEquals(8, card.select(".review__item").size)
        assertEquals("Gardien de sécurité", card.select(".review__item").last()?.selectFirst(".review__value")?.text())
        assertFalse(page.text().contains("677")) // the mandate's comments
        assertNull(page.selectFirst("[data-assignments-section] > p:not(.visually-hidden)"))
        assertNull(page.selectFirst("[data-assignments-unavailable]"))
        assertNull(page.selectFirst("[data-assignment-outcome]"))
    }

    @Test
    fun `assignment card shows only the Expat badge`() {
        doReturn(listOf(MandateSummariesTest.summary(MANDATE.copy(expat = true)))).whenever(mandateClient).offered(AGENT.id)

        val card = render(get("/")).selectFirst("[data-assignment]")!!

        val badge = card.select(".status-tag--profile").single()
        assertEquals("Expat", badge.text())
        assertEquals("Profil du client : Expat", badge.parent()!!.text().replace('\u00a0', ' '))
        val text = card.text()
        assertFalse(text.contains("France"))
        assertFalse(text.contains("Cameroun"))
        assertFalse(text.contains("677"))
        assertFalse(text.contains("@"))
    }

    @Test
    fun `Expat badge sits in the CTA row`() {
        doReturn(listOf(MandateSummariesTest.summary(MANDATE.copy(expat = true)))).whenever(mandateClient).offered(AGENT.id)

        val card = render(get("/")).selectFirst("[data-assignment]")!!

        val cta = card.select(".assignment__cta").single()
        val children = cta.children()
        assertEquals(2, children.size)
        assertTrue(children[0].`is`("p.assignment__profile"))
        assertNotNull(children[0].selectFirst(".status-tag--profile"))
        assertTrue(children[1].`is`("div.assignment__actions[data-actions]"))
        assertNotNull(children[1].selectFirst("[data-accept]"))
        assertNotNull(children[1].selectFirst("[data-decline]"))
        assertNull(card.selectFirst("[data-actions] .status-tag--profile"))
        assertNull(card.selectFirst(".assignment__head .status-tag--profile"))
    }

    @Test
    fun `Expat badge stays while confirming a decline`() {
        doReturn(listOf(MandateSummariesTest.summary(MANDATE.copy(expat = true)))).whenever(mandateClient).offered(AGENT.id)

        val card = render(get("/?decline=7")).selectFirst("[data-assignment]")!!

        assertTrue(card.selectFirst("[data-actions]")!!.hasAttr("hidden"))
        val badge = assertNotNull(card.selectFirst(".assignment__cta .status-tag--profile"))
        assertFalse(badge.hasAttr("hidden"))
        assertFalse(card.selectFirst(".assignment__profile")!!.hasAttr("hidden"))
    }

    @Test
    fun `assignment card has no badge for a non-expat`() {
        val card = render(get("/")).selectFirst("[data-assignment]")!!

        assertNull(card.selectFirst(".status-tag--profile"))
        assertNull(card.selectFirst(".assignment__profile"))
        assertNotNull(card.selectFirst(".assignment__cta > [data-actions]"))
    }

    @Test
    fun `triage header shows the day and the work waiting`() {
        val page = render(get("/"))

        assertEquals("Espace agent", page.selectFirst("h1.home-intro__title")?.text())
        assertNotNull(page.selectFirst(".home-intro__date"))
        val counts = page.selectFirst(".home-intro__counts")!!.text()
        assertTrue(counts.contains("1 mandat à traiter"))
    }

    @Test
    fun `urgent assignment is marked and counted`() {
        doReturn(listOf(ASSIGNMENT.copy(expiresAt = Date(AssignmentViewsTest.NOW + 9 * 60_000L))))
            .whenever(assignmentClient).pending(AGENT.id)

        val page = render(get("/"))

        assertTrue(page.selectFirst("[data-assignment]")!!.hasAttr("data-urgent"))
        assertTrue(page.selectFirst(".home-intro__counts")!!.text().contains("1 expire bientôt"))
    }

    @Test
    fun `assignments are ordered by expiry`() {
        val later = ASSIGNMENT.copy(id = 8, mandateId = 102, expiresAt = Date(AssignmentViewsTest.NOW + 52 * 60_000L))
        val sooner = ASSIGNMENT.copy(id = 9, mandateId = 103, expiresAt = Date(AssignmentViewsTest.NOW + 9 * 60_000L))
        doReturn(listOf(later, sooner)).whenever(assignmentClient).pending(AGENT.id)
        doReturn(
            listOf(
                MandateSummariesTest.summary(MANDATE),
                MandateSummariesTest.summary(MANDATE.copy(id = 102)),
                MandateSummariesTest.summary(MANDATE.copy(id = 103)),
            ),
        ).whenever(mandateClient).offered(AGENT.id)

        val page = render(get("/"))

        assertEquals(listOf("9", "8"), page.select("[data-assignment]").map { it.attr("data-assignment-id") })
    }

    @Test
    fun `only the first accept is a primary button`() {
        val later = ASSIGNMENT.copy(id = 8, mandateId = 102, expiresAt = Date(AssignmentViewsTest.NOW + 52 * 60_000L))
        doReturn(listOf(ASSIGNMENT, later)).whenever(assignmentClient).pending(AGENT.id)
        doReturn(
            listOf(
                MandateSummariesTest.summary(MANDATE),
                MandateSummariesTest.summary(MANDATE.copy(id = 102)),
            ),
        ).whenever(mandateClient).offered(AGENT.id)

        val buttons = render(get("/")).select("[data-accept]")

        assertEquals("btn btn--primary", buttons[0].className())
        assertEquals("btn btn--secondary", buttons[1].className())
    }

    @Test
    fun `decline confirmation without JS`() {
        val card = render(get("/?decline=7")).selectFirst("[data-assignment]")!!

        assertFalse(card.selectFirst("[data-decline-confirm]")!!.hasAttr("hidden"))
        assertEquals(
            "Il passera à un autre agent, définitivement.",
            card.selectFirst("[data-decline-confirm] .alert__title")?.nextElementSibling()?.text(),
        )
        assertTrue(card.selectFirst("[data-actions]")!!.hasAttr("hidden"))
        val confirm = card.selectFirst("[data-decline-confirm]")!!
        assertTrue(confirm.hasClass("alert"))
        assertTrue(confirm.hasClass("alert--warning"))
        assertEquals("svg", confirm.children().first()?.tagName())
        assertNull(confirm.select(".alert--warning, .alert--info").firstOrNull { it !== confirm })
        assertEquals("/assignments/7/decline", confirm.attr("action"))
        assertEquals("/#assignment-7", card.selectFirst("[data-decline-cancel]")?.attr("href"))
    }

    @Test
    fun `no assignment`() {
        doReturn(emptyList<AssignmentSummary>()).whenever(assignmentClient).pending(AGENT.id)

        val page = render(get("/"))

        assertNull(page.selectFirst("[data-assignments-section]")) // No section at all
        assertNotNull(page.selectFirst("#mandates-title"))
    }

    @Test
    fun `no assignment left - the outcome only`() {
        doReturn(emptyList<AssignmentSummary>()).whenever(assignmentClient).pending(AGENT.id)

        val section = render(get("/").flashAttr("assignment", "declined")).selectFirst("[data-assignments-section]")!!

        assertEquals("Mandat refusé", section.selectFirst("[data-assignment-outcome] .alert__title")?.text())
        assertNull(section.selectFirst("[data-assignments]"))
        assertEquals(listOf("visually-hidden"), section.select("> p").map { it.className() }) // no intro
    }

    @Test
    fun `assignments unavailable`() {
        doThrow(ResourceAccessException("timeout")).whenever(assignmentClient).pending(any())

        val page = render(get("/"))

        assertNotNull(page.selectFirst("[data-assignments-section] [data-assignments-unavailable]"))
    }

    @Test
    fun `not verified - no section`() {
        doReturn(AGENT.copy(party = AGENT.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION))).whenever(currentAgent)
            .get()
        doThrow(ResourceAccessException("no case")).whenever(kycClient).current(any())

        val page = render(get("/"))

        assertNull(page.selectFirst("#assignments-title"))
        assertNotNull(page.selectFirst("[data-kyc-banner]"))
    }

    @ParameterizedTest
    @CsvSource(
        "declined, Mandat refusé",
        "closed, Ce mandat n'est plus disponible",
        "error, Action impossible pour le moment",
    )
    fun outcome(outcome: String, title: String) {
        val page = render(get("/").flashAttr("assignment", outcome))

        assertEquals(title, page.selectFirst("[data-assignment-outcome] .alert__title")?.text())
    }

    @Test
    fun `an accepted outcome renders nothing on the assignments`() {
        val page = render(get("/").flashAttr("assignment", "accepted"))

        assertNull(page.selectFirst("[data-assignment-outcome]"))
    }

    // Mes mandats

    @Test
    fun mandates() {
        val page = render(get("/"))

        assertEquals("Mes mandats", page.selectFirst("#mandates-title")?.text())
        val cards = page.select("[data-mandate-card]")
        assertEquals(listOf("201", "202"), cards.map { it.attr("data-mandate-id") })
        val card = cards[0]
        val link = card.selectFirst("h3 a.mandate-card__link")!!
        assertEquals("Locataire · Maison", link.text())
        assertEquals("/mandates/201", link.attr("href"))
        assertEquals("search", card.selectFirst("h3 [data-mandate-kind]")?.attr("data-mandate-kind"))
        assertEquals("mandate-201-title", card.selectFirst("h3")?.id())
        assertEquals("mandate-201-title", card.selectFirst("article")?.attr("aria-labelledby"))
        assertEquals("status-tag status-tag--info", card.selectFirst(".status-tag:not(.status-tag--type)")?.className())
        assertEquals("Assigné", card.selectFirst(".status-tag:not(.status-tag--type)")?.text())
        assertEquals(
            listOf("Secteurs", "Budget", "Emménagement"),
            card.select(".assignment__facts dt").map { it.text() })
        assertEquals("Bonapriso, Akwa", card.selectFirst(".assignment__facts dd")?.text())
        assertEquals("status-tag status-tag--warning", cards[1].selectFirst(".status-tag:not(.status-tag--type)")?.className())
        assertTrue(page.selectFirst("[data-mandates-empty]")!!.hasAttr("hidden"))
        assertNull(page.selectFirst("[data-mandates-unavailable]"))
    }

    @Test
    fun `sale cards carry the Vente type badge`() {
        doReturn(listOf(ASSIGNMENT.copy(id = 104, mandateId = 104))).whenever(assignmentClient).pending(AGENT.id)
        doReturn(listOf(MandateSummariesTest.summary(MANDATE.copy(id = 104, listingType = ListingType.SALE))))
            .whenever(mandateClient).offered(AGENT.id)
        doReturn(
            listOf(
                MandateSummariesTest.summary(
                    MandateCardsTest.MANDATE.copy(id = 301, mandateType = MandateType.LISTING, listingType = ListingType.SALE),
                ),
            ),
        ).whenever(mandateClient).active(AGENT.id)

        val page = render(get("/"))

        val offer = page.selectFirst("[data-assignment-id=104]")!!
        assertEquals("Acheteur", offer.selectFirst("[data-deal-tag]")?.previousElementSibling()?.text())
        assertEquals("Vente", offer.selectFirst("[data-deal-tag]")?.text())
        assertEquals("status-tag status-tag--type", offer.selectFirst("[data-deal-tag]")?.className())

        val card = page.selectFirst("[data-mandate-id=301]")!!
        assertEquals("Propriétaire · Maison", card.selectFirst("a.mandate-card__link")?.text())
        assertEquals("Vente", card.selectFirst("[data-deal-tag]")?.text())
        assertEquals("status-tag status-tag--type", card.selectFirst("[data-deal-tag]")?.className())
    }

    @Test
    fun `a rental card carries the Location type badge`() {
        val page = render(get("/"))

        val offer = page.selectFirst("[data-assignment] [data-deal-tag]")
        assertEquals("Location", offer?.text())
        assertEquals("status-tag status-tag--type", offer?.className())

        val card = page.selectFirst("[data-mandate-card] [data-deal-tag]")
        assertEquals("Location", card?.text())
        assertEquals("status-tag status-tag--type", card?.className())
    }

    @Test
    fun `mandate card titled with the client name`() {
        doReturn(listOf(CustomerSummary(id = 555, party = Party(firstName = "Sandrine", lastName = "Eboa"))))
            .whenever(customerClient).search(listOf(555L))

        val card = render(get("/")).selectFirst("[data-mandate-card]")!!

        assertEquals("Sandrine Eboa", card.selectFirst("a.mandate-card__link")?.text())
        assertEquals("Locataire · Maison", card.selectFirst(".mandate-card__kind")?.text())
    }

    @Test
    fun `mandates - five cards, the rest folded`() {
        doReturn((201L..207L).map { MandateSummariesTest.summary(MandateCardsTest.MANDATE.copy(id = it)) })
            .whenever(mandateClient).active(AGENT.id)

        val page = render(get("/"))

        assertEquals(
            listOf("207", "206", "205", "204", "203"),
            page.select("[data-mandates] [data-mandate-card]").map { it.attr("data-mandate-id") },
        )
        val fold = page.selectFirst("[data-mandate-more]")!!
        assertEquals("Voir les 2 autres mandats", fold.selectFirst("summary")?.text())
        assertEquals(
            listOf("202", "201"),
            fold.select("[data-mandate-card]").map { it.attr("data-mandate-id") },
        )
    }

    @Test
    fun `one folded mandate - singular label`() {
        doReturn((201L..206L).map { MandateSummariesTest.summary(MandateCardsTest.MANDATE.copy(id = it)) })
            .whenever(mandateClient).active(AGENT.id)

        val fold = render(get("/")).selectFirst("[data-mandate-more]")!!

        assertEquals("Voir l'autre mandat", fold.selectFirst("summary")?.text())
    }

    @Test
    fun `landlord's signed mandate - listing line`() {
        val landlord = MandateCardsTest.MANDATE.copy(id = 203, status = MandateStatus.APPROVED, mandateType = MandateType.LISTING)
        doReturn(listOf(MandateSummariesTest.summary(landlord), MandateSummariesTest.summary(landlord.copy(id = 205))))
            .whenever(mandateClient).active(AGENT.id)
        doReturn(listOf(ListingSummary(id = 501, mandateId = 203, status = ListingStatus.DRAFT)))
            .whenever(listingClient).searchByMandates(any(), any())

        val page = render(get("/"))
        val draft = page.selectFirst("[data-mandate-id='203']")!!
        val missing = page.selectFirst("[data-mandate-id='205']")!!

        assertEquals("listing", draft.selectFirst("h3 [data-mandate-kind]")?.attr("data-mandate-kind"))
        val line = draft.selectFirst("[data-listing-line]")!!
        assertEquals("/listings/501", line.selectFirst("a[data-listing-number]")?.attr("href"))
        assertEquals("Annonce", line.selectFirst("a[data-listing-number]")?.text()) // No number: one line on a phone
        assertEquals("status-tag status-tag--info", line.selectFirst("[data-listing-status-tag]")?.className())
        assertEquals("Brouillon", line.selectFirst("[data-listing-status-tag]")?.text())
        assertEquals("/mandates/205", missing.selectFirst("a[data-listing-number]")?.attr("href"))
        assertEquals("À créer", missing.selectFirst("[data-listing-status-tag]")?.text())
    }

    @Test
    fun `published listing - activity line`() {
        val landlord = MandateCardsTest.MANDATE.copy(id = 203, status = MandateStatus.APPROVED, mandateType = MandateType.LISTING)
        doReturn(listOf(MandateSummariesTest.summary(landlord))).whenever(mandateClient).active(AGENT.id)
        doReturn(listOf(ListingSummary(id = 501, mandateId = 203, status = ListingStatus.PUBLISHED)))
            .whenever(listingClient).searchByMandates(any(), any())
        doReturn(mapOf(501L to ListingStats(501, 2, 1, 2, 3))).whenever(listingClient).stats(listOf(501L))

        val card = render(get("/")).selectFirst("[data-mandate-card]")!!

        val stats = card.selectFirst("[data-listing-stats]")!!
        assertEquals("p", stats.tagName())
        assertEquals("activity-stats", stats.className())
        assertEquals("2\u00A0intéressés · 3\u00A0visites · 3\u00A0offres", card.selectFirst("[data-listing-stats] > span > span:last-child")?.wholeText())
    }

    @Test
    fun `published listing without stats - no activity line`() {
        val landlord = MandateCardsTest.MANDATE.copy(id = 203, status = MandateStatus.APPROVED, mandateType = MandateType.LISTING)
        doReturn(listOf(MandateSummariesTest.summary(landlord))).whenever(mandateClient).active(AGENT.id)
        doReturn(listOf(ListingSummary(id = 501, mandateId = 203, status = ListingStatus.PUBLISHED)))
            .whenever(listingClient).searchByMandates(any(), any())
        doReturn(null).whenever(listingClient).stats(listOf(501L))

        val card = render(get("/")).selectFirst("[data-mandate-card]")!!

        assertNull(card.selectFirst("[data-listing-stats]"))
    }

    @Test
    fun `signed search - activity line`() {
        val search = MandateCardsTest.MANDATE.copy(id = 203, status = MandateStatus.APPROVED)
        doReturn(listOf(MandateSummariesTest.summary(search))).whenever(mandateClient).active(AGENT.id)
        doReturn(mapOf(203L to MandateStats(203, 3, 1, 1, 2, offers = 2))).whenever(mandateClient).stats(any())

        val card = render(get("/")).selectFirst("[data-mandate-card]")!!

        val stats = card.selectFirst("[data-search-stats]")!!
        assertEquals("p", stats.tagName())
        assertEquals("activity-stats activity-stats--link mandate-card__activity-stats", stats.className())
        val link = stats.selectFirst("[data-search-stats-link]")!!
        assertEquals("/mandates/203#matches-title", link.attr("href"))
        assertEquals("3\u00A0biens · 1\u00A0intéressé · 3\u00A0visites · 2\u00A0offres", link.wholeText())
        assertNull(card.selectFirst("[data-matches]"))
        assertNull(card.selectFirst("[data-proposals]"))
        assertNull(card.selectFirst(".mandate-card__next"))
    }

    @Test
    fun `signed search without stats - no activity line`() {
        val search = MandateCardsTest.MANDATE.copy(id = 203, status = MandateStatus.APPROVED)
        doReturn(listOf(MandateSummariesTest.summary(search))).whenever(mandateClient).active(AGENT.id)
        doReturn(null).whenever(mandateClient).stats(any())

        val card = render(get("/")).selectFirst("[data-mandate-card]")!!

        assertNull(card.selectFirst("[data-search-stats]"))
    }

    @Test
    fun `signed search without match - no activity line`() {
        val search = MandateCardsTest.MANDATE.copy(id = 203, status = MandateStatus.APPROVED)
        doReturn(listOf(MandateSummariesTest.summary(search))).whenever(mandateClient).active(AGENT.id)
        doReturn(mapOf(203L to MandateStats(203))).whenever(mandateClient).stats(any())

        val card = render(get("/")).selectFirst("[data-mandate-card]")!!

        assertNull(card.selectFirst("[data-search-stats]"))
        assertNull(card.selectFirst("[data-search-stats-link]"))
        assertFalse(card.text().contains("Aucun bien correspondant"))
    }

    @Test
    fun `under offer - Sous offre tag`() {
        val search = MandateCardsTest.MANDATE.copy(id = 204, status = MandateStatus.UNDER_OFFER)
        doReturn(listOf(MandateSummariesTest.summary(search))).whenever(mandateClient).active(AGENT.id)

        val tag = render(get("/")).selectFirst("[data-mandate-card] .status-tag:not(.status-tag--type)")!!

        assertEquals("Sous offre", tag.text())
        assertTrue(tag.hasClass("status-tag--success"))
    }

    @Test
    fun `under-offer listing - listing line and activity`() {
        val landlord = MandateCardsTest.MANDATE.copy(
            id = 203,
            status = MandateStatus.UNDER_OFFER,
            mandateType = MandateType.LISTING,
        )
        doReturn(listOf(MandateSummariesTest.summary(landlord))).whenever(mandateClient).active(AGENT.id)
        doReturn(listOf(ListingSummary(id = 501, mandateId = 203, status = ListingStatus.PUBLISHED)))
            .whenever(listingClient).searchByMandates(any(), any())
        doReturn(mapOf(501L to ListingStats(501, 2, 1, 2))).whenever(listingClient).stats(listOf(501L))

        val card = render(get("/")).selectFirst("[data-mandate-card]")!!

        assertNotNull(card.selectFirst("[data-listing-line]"))
        assertEquals(
            "2\u00A0intéressés · 3\u00A0visites",
            card.selectFirst("[data-listing-stats] > span > span:last-child")?.wholeText(),
        )
    }

    @Test
    fun `under-offer search - no activity line`() {
        val search = MandateCardsTest.MANDATE.copy(id = 204, status = MandateStatus.UNDER_OFFER)
        doReturn(listOf(MandateSummariesTest.summary(search))).whenever(mandateClient).active(AGENT.id)

        val card = render(get("/")).selectFirst("[data-mandate-card]")!!

        assertNull(card.selectFirst("[data-search-stats]"))
        verify(mandateClient, never()).stats(any())
    }

    @Test
    fun `search - no listing line`() {
        assertNull(render(get("/")).selectFirst("[data-listing-line]"))
    }

    // Terminés (#732)

    private val endedClosedAt = Date(AssignmentViewsTest.NOW - 86_400_000L)

    private fun closedMandate(
        id: Long,
        status: MandateStatus = MandateStatus.CLOSED,
        closedAt: Date? = endedClosedAt,
    ): Mandate = MandateCardsTest.MANDATE.copy(id = id, status = status, closedAt = closedAt)

    private fun ended(vararg mandates: Mandate) {
        doReturn(mandates.map { MandateSummariesTest.summary(it) })
            .whenever(mandateClient).ended(AGENT.id, HomeGrace.from(AssignmentViewsTest.NOW, 7))
    }

    @Test
    fun `AC1 - closed mandate renders read-only in Termines`() {
        ended(closedMandate(313))
        doReturn(listOf(CustomerSummary(id = 555, party = Party(firstName = "Béatrice", lastName = "Ngo"))))
            .whenever(customerClient).search(listOf(555L))

        val page = render(get("/"))
        val group = page.selectFirst("[data-mandate-group=ended]")!!
        assertEquals("Terminés", group.selectFirst("h3.visit-group__title")?.text())
        val card = group.selectFirst("[data-mandate-card]")!!
        assertEquals("313", card.attr("data-mandate-id"))
        assertEquals("h4", card.selectFirst(".mandate-title")?.tagName())
        assertEquals("mandate-313-title", card.selectFirst("h4")?.id())
        assertEquals("mandate-313-title", card.selectFirst("article")?.attr("aria-labelledby"))
        val links = card.select("a")
        assertEquals(1, links.size)
        assertEquals("/mandates/313", links.single().attr("href"))
        assertEquals("Béatrice Ngo", links.single().text())
        assertEquals("Locataire · Maison", card.selectFirst(".mandate-card__kind")?.text())
        assertEquals("Location", card.selectFirst("[data-deal-tag]")?.text())
        val tag = card.selectFirst(".status-tag:not(.status-tag--type)")!!
        assertEquals("Clôturé", tag.text())
        assertEquals("status-tag status-tag--neutral", tag.className())
        val closedOn = card.selectFirst("[data-mandate-closed-on]")!!
        assertEquals("Clôturé le " + TenantFixtures.FORMATTER.date(endedClosedAt), closedOn.text())
        assertEquals("visit-card__when", closedOn.parent()?.className())
        assertTrue(card.select("form, button, [data-listing-line], [data-listing-stats], [data-search-stats]").isEmpty())
    }

    @Test
    fun `AC2 - cancelled mandate renders read-only in Termines`() {
        val closedAt = Date(AssignmentViewsTest.NOW - 2 * 86_400_000L)
        ended(closedMandate(311, MandateStatus.CANCELLED, closedAt))

        val page = render(get("/"))
        val card = page.selectFirst("[data-mandate-group=ended] [data-mandate-card]")!!

        assertEquals("311", card.attr("data-mandate-id"))
        val tag = card.selectFirst(".status-tag:not(.status-tag--type)")!!
        assertEquals("Annulé", tag.text())
        assertEquals("status-tag status-tag--neutral", tag.className())
        assertEquals(
            "Annulé le " + TenantFixtures.FORMATTER.date(closedAt),
            card.selectFirst("[data-mandate-closed-on]")?.text(),
        )
        assertEquals(1, card.select("a").size)
        assertEquals("/mandates/311", card.selectFirst("a")?.attr("href"))
        assertTrue(card.select("form, button, [data-listing-line], [data-listing-stats], [data-search-stats]").isEmpty())
    }

    @Test
    fun `AC4 - Termines follows the active mandates and their fold`() {
        doReturn((201L..207L).map { MandateSummariesTest.summary(MandateCardsTest.MANDATE.copy(id = it)) })
            .whenever(mandateClient).active(AGENT.id)
        ended(closedMandate(313))

        val page = render(get("/"))
        val children = page.select("[data-mandates-section] > *")
        val more = page.selectFirst("[data-mandate-more]")!!
        val group = page.selectFirst("[data-mandate-group=ended]")!!
        assertTrue(children.indexOf(group) > children.indexOf(more))

        doReturn(listOf(MandateSummariesTest.summary(MandateCardsTest.MANDATE))).whenever(mandateClient).active(AGENT.id)
        val flat = render(get("/"))
        val flatChildren = flat.select("[data-mandates-section] > *")
        val flatGroup = flat.selectFirst("[data-mandate-group=ended]")!!
        val list = flat.selectFirst("[data-mandates]")!!
        assertTrue(flatChildren.indexOf(flatGroup) > flatChildren.indexOf(list))
    }

    @Test
    fun `AC4 - Termines omitted when empty`() {
        val page = render(get("/"))

        assertNull(page.selectFirst("[data-mandate-group=ended]"))
        assertEquals(listOf("201", "202"), page.select("[data-mandates] [data-mandate-card]").map { it.attr("data-mandate-id") })
    }

    @Test
    fun `AC4 - empty state only without any card`() {
        doReturn(emptyList<MandateSummary>()).whenever(mandateClient).active(AGENT.id)
        ended(closedMandate(313))

        val endedOnly = render(get("/"))
        assertNull(endedOnly.selectFirst("[data-mandates]"))
        assertNotNull(endedOnly.selectFirst("[data-mandate-group=ended]"))
        assertTrue(endedOnly.selectFirst("[data-mandates-empty]")!!.hasAttr("hidden"))

        doReturn(emptyList<MandateSummary>()).whenever(mandateClient).ended(any(), any())
        val empty = render(get("/"))
        val emptyState = empty.selectFirst("[data-mandates-empty]")!!
        assertFalse(emptyState.hasAttr("hidden"))
        assertEquals("Aucun mandat en cours : acceptez-en un pour le retrouver ici.", emptyState.text())
    }

    @Test
    fun `AC5 - triage counts ignore ended mandates`() {
        val counts = render(get("/")).selectFirst(".home-intro__counts")?.text()
        assertTrue(counts!!.contains("1 mandat à traiter"))

        ended(closedMandate(313), closedMandate(311, MandateStatus.CANCELLED, Date(AssignmentViewsTest.NOW - 2 * 86_400_000L)))
        val page = render(get("/"))

        assertEquals(counts, page.selectFirst(".home-intro__counts")?.text())
        assertNotNull(page.selectFirst("[data-mandate-group=ended]"))
        assertNull(page.selectFirst("[data-mandate-more]"))
    }

    @Test
    fun `AC9 - Offres section has no intro copy`() {
        stubHomeOffers(SearchAgentOffersResponse(sent = listOf(liveOffer(8101, OfferStatus.DRAFT, 3013, "Sandrine Eboa"))))

        val section = render(get("/")).selectFirst("[data-home-offers-section]")!!

        assertFalse(section.text().contains("Les négociations"))
        val fiveDaySection = render(newMvc(newController(5L)), get("/")).selectFirst("[data-home-offers-section]")!!
        assertFalse(fiveDaySection.text().contains("Les négociations"))
    }

    @Test
    fun `AC10 - no banner without ended mandates`() {
        doThrow(ResourceAccessException("timeout")).whenever(mandateClient).ended(any(), any())

        val page = render(get("/"))

        assertNull(page.selectFirst("[data-mandates-unavailable]"))
        assertNull(page.selectFirst("[data-mandate-group=ended]"))
        assertEquals(listOf("201", "202"), page.select("[data-mandates] [data-mandate-card]").map { it.attr("data-mandate-id") })
    }

    @Test
    fun `AC10 - failed active read keeps Termines under the warning`() {
        doThrow(ResourceAccessException("timeout")).whenever(mandateClient).active(any())
        ended(closedMandate(313))

        val page = render(get("/"))

        assertNotNull(page.selectFirst("[data-mandates-unavailable]"))
        val group = page.selectFirst("[data-mandate-group=ended]")!!
        assertEquals("313", group.selectFirst("[data-mandate-card]")?.attr("data-mandate-id"))
        assertNull(page.selectFirst("[data-mandates]"))
        assertTrue(page.selectFirst("[data-mandates-empty]")!!.hasAttr("hidden"))
    }

    @Test
    fun `no mandate`() {
        doReturn(emptyList<MandateSummary>()).whenever(mandateClient).active(AGENT.id)

        val page = render(get("/"))

        assertNull(page.selectFirst("[data-mandate-card]"))
        val empty = page.selectFirst("[data-mandates-empty]")!!
        assertFalse(empty.hasAttr("hidden"))
        assertEquals(
            "Aucun mandat en cours : acceptez-en un pour le retrouver ici.",
            empty.text(),
        )
    }

    @Test
    fun `mandates unavailable`() {
        doThrow(ResourceAccessException("timeout")).whenever(mandateClient).active(any())

        val page = render(get("/"))

        assertNotNull(page.selectFirst("[data-mandates-unavailable]"))
        assertTrue(page.selectFirst("[data-mandates-empty]")!!.hasAttr("hidden"))
    }

    @Test
    fun `not verified - no mandates section`() {
        doReturn(AGENT.copy(party = AGENT.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION))).whenever(currentAgent)
            .get()
        doThrow(ResourceAccessException("no case")).whenever(kycClient).current(any())

        assertNull(render(get("/")).selectFirst("#mandates-title"))
    }

    // Visites

    @Test
    fun visits() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(
            listOf(
                VisitFixtures.summary(VisitFixtures.requested()),
                VisitFixtures.summary(VisitFixtures.confirmed()),
            ),
        )
        doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(listOf(3012L))
        doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(listOf(300L))

        val page = render(get("/"))

        assertEquals("Visites", page.selectFirst("#visits-title")?.text())
        val requested = page.selectFirst("[data-visit-group=requested]")!!
        assertEquals(1, requested.select("[data-visit-card]").size)
        val card = requested.selectFirst("[data-visit-card]")!!
        assertEquals("/visits/7001?back=/%23visits-title", card.selectFirst("[data-visit-link]")?.attr("href"))
        assertEquals("Sandrine Eboa", card.selectFirst("[data-visit-link]")?.text())
        assertEquals("sam. 7 novembre 2026 à 10:30", card.selectFirst("[data-visit-when]")?.text())
        assertEquals("Sur place · Appartement 3 chambres · Bonapriso", card.selectFirst("[data-visit-listing]")?.text())
        assertEquals("47 h", card.selectFirst("[data-visit-left]")?.text())
        assertNull(card.selectFirst("[data-visit-next]"))

        val upcoming = page.selectFirst("[data-visit-group=upcoming]")!!
        assertEquals(1, upcoming.select("[data-visit-card]").size)
        assertNull(upcoming.selectFirst("[data-visit-timer]"))
        assertNull(upcoming.selectFirst(".visit-card__body"))
    }

    @Test
    fun `AC6 - the home requested visit card keeps its button and inline form`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(emptyList<AssignmentSummary>()).whenever(assignmentClient).pending(AGENT.id)
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))

        val card = render(get("/")).selectFirst("[data-visit-group=requested] [data-visit-card]")!!
        val button = card.selectFirst("[data-visit-schedule]")!!
        assertEquals("Confirmer la visite", button.ownText().trim())
        assertTrue(button.attr("href").isNotEmpty())
        val form = card.selectFirst("[data-visit-schedule-form]")!!
        assertTrue(form.hasAttr("hidden"))
        assertEquals("/visits/7001/schedule?back=/%23visits-title", form.attr("action"))
    }

    @Test
    fun `a co-brokerage visit names the listing agent`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.confirmed())))
        doReturn(listOf(VisitFixtures.listingSummary().copy(agentId = VisitFixtures.OTHER_AGENT_ID)))
            .whenever(listingClient).searchByIds(listOf(3012L))
        doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(listOf(300L))
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val page = render(get("/"))
        val card = page.selectFirst("[data-visit-group=upcoming] [data-visit-card]")!!

        val footer = card.selectFirst("[data-agent-card]")!!
        assertEquals("Clarisse Mbarga", footer.selectFirst(".agent-card__name")?.text())
        assertEquals("/agent?id=30&back=/%23visits-title", footer.selectFirst("a.agent-card__name")?.attr("href"))
        assertEquals("https://wa.me/237699000002", footer.selectFirst("a.agent-card__whatsapp")?.attr("href"))
        assertFalse(card.text().contains("Avec"))
        assertFalse(footer.text().contains("237699000002")) // a link, never the number
    }

    @Test
    fun `an own-inventory visit has no agent footer`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.confirmed())))
        doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(listOf(3012L))
        doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(listOf(300L))

        assertNull(render(get("/")).selectFirst("[data-visit-card] [data-agent-card]"))
    }

    @Test
    fun `a hosted co-brokerage visit is on the home block`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(
            listOf(
                CoBrokerageVisitSummary(
                    id = 8001,
                    listingId = 501,
                    agentId = VisitFixtures.OTHER_AGENT_ID,
                    status = VisitStatus.CONFIRMED,
                    type = VisitType.ON_SITE,
                    scheduledAt = Date(VisitFixtures.NOW),
                ),
            ),
        ).whenever(visitClient).coBrokerage()
        doReturn(listOf(VisitFixtures.listingSummary().copy(id = 501)))
            .whenever(listingClient).searchOwnByIds(listOf(501L), AGENT.id)
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val page = render(get("/"))
        val card = page.selectFirst("[data-co-brokerage-visits] .co-visit-card")!!

        assertEquals("Visites d'autres agents", page.selectFirst("#co-brokerage-visits-title")?.text())
        assertEquals(
            "/#co-brokerage-visits-title",
            page.selectFirst(".home-intro__counts li:last-child a")?.attr("href"),
        )
        val footer = card.selectFirst(".agent-card")!!
        assertEquals("https://cdn.ndopify.com/clarisse.jpg", footer.selectFirst(".agent-card__avatar img")?.attr("src"))
        assertEquals("Clarisse Mbarga", footer.selectFirst(".agent-card__name")?.text())
        assertEquals("/agent?id=30&back=/%23co-brokerage-visits-title", footer.selectFirst("a.agent-card__name")?.attr("href"))
        assertEquals("https://wa.me/237699000002", footer.selectFirst("a.agent-card__whatsapp")?.attr("href"))
        assertEquals("co-visit-8001", card.id())
        assertEquals("/listings/501", card.selectFirst(".co-visit-card__listing a")?.attr("href"))
        assertFalse(card.text().contains("Avec"))
        assertFalse(card.text().contains("Sandrine Eboa"))
        assertFalse(card.text().contains("sandrine@gmail.com"))
        assertFalse(card.text().contains("1234"))
    }

    @Test
    fun `a hosted visit in progress shows the tag and the person icon when the agent cannot be read`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(
            listOf(
                CoBrokerageVisitSummary(
                    id = 8003,
                    listingId = 501,
                    agentId = VisitFixtures.OTHER_AGENT_ID,
                    status = VisitStatus.CHECKED_IN,
                    type = VisitType.ON_SITE,
                    scheduledAt = Date(VisitFixtures.NOW),
                ),
            ),
        ).whenever(visitClient).coBrokerage()
        doReturn(listOf(VisitFixtures.listingSummary().copy(id = 501)))
            .whenever(listingClient).searchOwnByIds(listOf(501L), AGENT.id)
        doThrow(ResourceAccessException("down")).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val card = render(get("/")).selectFirst("[data-co-brokerage-visits] .co-visit-card")!!

        assertEquals("En cours", card.selectFirst(".status-tag")?.text())
        val footer = card.selectFirst(".agent-card")!!
        assertEquals("un autre agent", footer.selectFirst(".agent-card__name")?.text())
        assertNull(footer.selectFirst("a.agent-card__name"))
        assertNull(footer.selectFirst("a.agent-card__whatsapp"))
        assertTrue(footer.selectFirst(".agent-card__avatar")!!.text().isBlank())
        assertNotNull(footer.selectFirst(".agent-card__avatar svg"))
    }

    @Test
    fun `a hosted video visit shows the video icon`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(
            listOf(
                CoBrokerageVisitSummary(
                    id = 8002,
                    listingId = 501,
                    agentId = VisitFixtures.OTHER_AGENT_ID,
                    status = VisitStatus.CHECKED_IN,
                    type = VisitType.VIDEO,
                    scheduledAt = Date(VisitFixtures.NOW),
                ),
            ),
        ).whenever(visitClient).coBrokerage()
        doReturn(listOf(VisitFixtures.listingSummary().copy(id = 501)))
            .whenever(listingClient).searchOwnByIds(listOf(501L), AGENT.id)
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val card = render(get("/")).selectFirst("[data-co-brokerage-visits] .co-visit-card")!!

        assertNotNull(card.selectFirst("[data-co-brokerage-type-icon=VIDEO]"))
        assertNull(card.selectFirst("[data-co-brokerage-type-icon=ON_SITE]"))
    }

    @Test
    fun `no visits - empty state`() {
        val page = render(get("/"))

        val empty = page.selectFirst("[data-visits-empty]")!!
        assertEquals(
            "Aucune visite prévue : les demandes de visite apparaîtront ici et vous recevrez un e-mail.",
            empty.text(),
        )
        assertNull(page.selectFirst("[data-visits-unavailable]"))
    }

    @Test
    fun `visits unavailable`() {
        doThrow(ResourceAccessException("timeout"))
            .whenever(visitClient).search(any(), any(), any(), anyOrNull(), anyOrNull())

        val page = render(get("/"))

        assertNotNull(page.selectFirst("[data-visits-unavailable]"))
        assertNull(page.selectFirst("[data-visits-empty]"))
    }

    @Test
    fun `not verified - no visit section`() {
        doReturn(AGENT.copy(party = AGENT.party.copy(kycStatus = KycStatus.PENDING_VERIFICATION))).whenever(currentAgent)
            .get()
        doThrow(ResourceAccessException("no case")).whenever(kycClient).current(any())

        assertNull(render(get("/")).selectFirst("#visits-title"))
        verify(visitClient, never()).search(any(), any(), any(), anyOrNull(), anyOrNull())
    }

    @Test
    fun upcoming() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()

        fun card(visit: com.wutsi.ndopify.visit.dto.Visit): Element {
            stubVisits(listOf(VisitFixtures.summary(visit)))
            return render(get("/")).selectFirst("[data-visit-card]")!!
        }

        val confirmed = card(VisitFixtures.confirmed())
        assertEquals("Confirmée", confirmed.selectFirst("[data-visit-tag]")?.text())
        assertEquals("sam. 7 novembre 2026 à 10:30", confirmed.selectFirst("[data-visit-when]")?.text())
        assertNull(confirmed.selectFirst("[data-visit-timer]"))

        val window = card(VisitFixtures.window())
        assertEquals("À démarrer", window.selectFirst("[data-visit-tag]")?.text())
        assertEquals("Aujourd'hui · 10:30", window.selectFirst("[data-visit-when]")?.text())

        val checkedIn = card(VisitFixtures.checkedIn())
        assertEquals("En cours", checkedIn.selectFirst("[data-visit-tag]")?.text())
        assertEquals("En cours depuis 10:05", checkedIn.selectFirst("[data-visit-when]")?.text())
    }

    @Test
    fun `AC1 AC2 AC4 AC7 - the requested card opens its prefilled form without JavaScript`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))
        doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(listOf(3012L))
        doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(listOf(300L))

        val page = render(get("/?visit=7001"))
        val card = page.selectFirst("[data-visit-group=requested] [data-visit-card]")!!

        val body = card.selectFirst(".visit-card__body")!!
        assertNotNull(body.selectFirst("[data-visit-link]"))
        assertNotNull(body.selectFirst("[data-visit-when]"))
        assertNotNull(body.selectFirst("[data-visit-listing]"))
        assertNotNull(body.selectFirst("[data-visit-timer]"))
        assertNull(card.selectFirst("details.visit-card__change"))
        assertNull(card.selectFirst(".visit-card__confirm-hint"))
        assertFalse(card.text().contains("Le client reçoit la date"))

        val button = card.selectFirst("[data-visit-schedule]")!!
        assertEquals("Confirmer la visite", button.ownText().trim())
        assertTrue(button.hasClass("btn--secondary"))
        assertTrue(button.hasAttr("hidden"))
        assertFalse(button.hasAttr("href"))
        assertFalse(button.hasAttr("role"))
        assertFalse(button.hasAttr("aria-disabled"))
        assertEquals("true", button.attr("data-visit-schedule-hide"))

        val form = card.selectFirst("[data-visit-schedule-form]")!!
        assertFalse(form.hasAttr("hidden"))
        assertEquals("/visits/7001/schedule?back=/%23visits-title", form.attr("action"))
        val date = form.selectFirst("input[name=date]")!!
        assertEquals("date", date.attr("type"))
        assertEquals("2026-11-07", date.attr("value"))
        assertEquals("2026-11-06", date.attr("min"))
        assertEquals("2026-11-12", date.attr("max"))
        assertEquals("Jour — Sandrine Eboa", date.attr("aria-label"))
        val time = form.selectFirst("select[name=time]")!!
        assertEquals(25, time.select("option").size)
        assertEquals("10:30", time.selectFirst("option[selected]")?.attr("value"))
        assertEquals("ON_SITE", form.selectFirst("input[name=type]")?.attr("value"))
        assertEquals("home", form.selectFirst("input[name=from]")?.attr("value"))
        assertEquals("/#visit-7001-title", form.selectFirst("[data-visit-schedule-back]")?.attr("href"))
        assertEquals("Confirmer la visite", form.selectFirst("button[type=submit]")?.ownText()?.trim())
    }

    @Test
    fun `AC1 AC2 - a closed requested card has one button and no old picker`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(emptyList<AssignmentSummary>()).whenever(assignmentClient).pending(AGENT.id)
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))

        val page = render(get("/"))
        val card = page.selectFirst("[data-visit-group=requested] [data-visit-card]")!!

        val button = card.selectFirst("[data-visit-schedule]")!!
        assertEquals("Confirmer la visite", button.ownText().trim())
        assertFalse(button.hasAttr("hidden"))
        assertEquals("/?visit=7001#visit-7001-title", button.attr("href"))
        assertEquals(1, card.select("[data-visit-schedule]").size)
        assertNull(card.selectFirst("details"))
        assertTrue(card.selectFirst("[data-visit-schedule-form]")!!.hasAttr("hidden"))
        assertNull(card.selectFirst("select[name=date]"))
        assertEquals(
            "Confirmer la visite",
            card.selectFirst("[data-visit-schedule-form] button[type=submit]")?.ownText()?.trim(),
        )

        ScriptFixtures.write("home-visit", page)
    }

    @Test
    fun `AC1 - the actions of a requested card whose slot can be booked hold its one button`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))

        val actions = render(get("/")).selectFirst("[data-visit-group=requested] [data-visit-actions]")!!

        assertEquals(listOf("a"), actions.children().map { it.tagName() })
        assertEquals("Confirmer la visite", actions.child(0).ownText().trim())
    }

    @Test
    fun `AC2 - the actions of a requested card whose slot can no longer be booked hold its one button`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(requestedAt = VisitFixtures.date("2026-11-20T09:30:00Z")),
                ),
            ),
        )

        val actions = render(get("/")).selectFirst("[data-visit-group=requested] [data-visit-actions]")!!

        assertEquals(listOf("a"), actions.children().map { it.tagName() })
        assertEquals("Déplacer la visite", actions.child(0).ownText().trim())
    }

    @Test
    fun `AC3 - an open requested card has one submit, in its form`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))

        val card = render(get("/?visit=7001")).selectFirst("[data-visit-group=requested] [data-visit-card]")!!

        assertTrue(card.selectFirst("[data-visit-schedule]")!!.hasAttr("hidden"))
        val submit = card.select("button").single()
        assertNotNull(submit.closest("[data-visit-schedule-form]"))
        assertEquals("Confirmer la visite", submit.ownText().trim())
    }

    @Test
    fun `AC3 - a slot that can no longer be booked reads Deplacer la visite and keeps the requested hour`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(requestedAt = VisitFixtures.date("2026-11-20T09:30:00Z")),
                ),
            ),
        )

        val page = render(get("/?visit=7001"))
        val card = page.selectFirst("[data-visit-group=requested] [data-visit-card]")!!
        val button = card.selectFirst("[data-visit-schedule]")!!

        assertTrue(button.text().startsWith("Déplacer la visite"))
        assertTrue(button.hasAttr("hidden"))
        val form = card.selectFirst("[data-visit-schedule-form]")!!
        assertEquals("2026-11-06", form.selectFirst("input[name=date]")?.attr("value"))
        assertEquals("10:30", form.selectFirst("select[name=time] option[selected]")?.attr("value"))
        assertEquals("Confirmer la visite", form.selectFirst("button[type=submit]")?.ownText()?.trim())
    }

    @Test
    fun `AC3 - a requested hour outside the list falls back to the first bookable hour`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(requestedAt = VisitFixtures.date("2026-11-20T22:15:00Z")),
                ),
            ),
        )

        val form = render(get("/?visit=7001")).selectFirst("[data-visit-schedule-form]")!!

        assertEquals("2026-11-06", form.selectFirst("input[name=date]")?.attr("value"))
        assertEquals("08:00", form.selectFirst("select[name=time] option[selected]")?.attr("value"))
    }

    @Test
    fun `an unknown or malformed visit parameter opens no form`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.requested())))

        for (query in listOf("visit=7999", "visit=abc", "visit=")) {
            val page = render(get("/?$query"))
            assertTrue(page.selectFirst("[data-visit-schedule-form]")!!.hasAttr("hidden"))
            assertEquals("/?visit=7001#visit-7001-title", page.selectFirst("[data-visit-schedule]")?.attr("href"))
            assertFalse(page.selectFirst("[data-visit-schedule]")!!.hasAttr("hidden"))
        }
    }

    @Test
    fun `upcoming visits are grouped and folded`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        val visits = (1..6).map { day ->
            VisitFixtures.summary(
                VisitFixtures.confirmed().copy(
                    id = 7000L + day,
                    scheduledAt = VisitFixtures.date("2026-11-${(5 + day).toString().padStart(2, '0')}T12:00:00Z"),
                ),
            )
        }
        stubVisits(visits)

        val page = render(get("/"))

        assertEquals(
            4,
            page.select("[data-visits-section] > .visit-group[data-visit-group=upcoming] [data-visit-card]").size,
        )
        val more = page.selectFirst("[data-visit-more]")!!
        assertEquals("Voir les 2 autres visites", more.selectFirst("summary")?.text()?.trim())
        assertEquals(2, more.select("[data-visit-card]").size)
    }

    @Test
    fun `checked-in visits have their own group`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.checkedIn())))

        val page = render(get("/"))

        assertEquals(1, page.select("[data-visit-group=ongoing] [data-visit-card]").size)
        assertNull(page.selectFirst("[data-visit-group=upcoming]"))
    }

    @Test
    fun `AC1 - expired visit renders read-only in Expirees`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(
            listOf(
                VisitFixtures.summary(VisitFixtures.requested().copy(id = 7001)),
                VisitFixtures.summary(VisitFixtures.confirmed().copy(id = 7005)),
                VisitFixtures.summary(VisitFixtures.expired().copy(id = 7002)),
                VisitFixtures.summary(VisitFixtures.completed().copy(id = 7003)),
            ),
        )
        doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(any())
        doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(any())

        val page = render(get("/"))

        assertEquals(
            listOf("requested", "upcoming", "expired", "completed"),
            page.select("[data-visits-section] > .visit-group").map { it.attr("data-visit-group") },
        )
        assertEquals("Expirées", page.selectFirst("[data-visit-group=expired] .visit-group__title")?.text())
        val card = page.selectFirst("[data-visit-group=expired] [data-visit-card]")!!
        assertEquals("7002", card.attr("data-visit-id"))
        assertEquals("/visits/7002?back=/%23visits-title", card.selectFirst("[data-visit-link]")?.attr("href"))
        assertEquals("Sandrine Eboa", card.selectFirst("[data-visit-link]")?.text())
        assertEquals("Expirée", card.selectFirst("[data-visit-tag]")?.text())
        assertEquals("status-tag status-tag--neutral", card.selectFirst("[data-visit-tag]")?.className())
        assertEquals("mar. 3 novembre 2026 à 10:30", card.selectFirst("[data-visit-when]")?.text())
        assertEquals("Sur place · Appartement 3 chambres · Bonapriso", card.selectFirst("[data-visit-listing]")?.text())
        assertNull(card.selectFirst("[data-visit-timer]"))
        assertNull(card.selectFirst("[data-visit-actions]"))
        assertNull(card.selectFirst("form"))
    }

    @Test
    fun `AC2 - completed visit renders read-only in Terminees`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.completed().copy(id = 7003))))
        doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(any())
        doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(any())

        val page = render(get("/"))
        assertEquals("Terminées", page.selectFirst("[data-visit-group=completed] .visit-group__title")?.text())
        val card = page.selectFirst("[data-visit-group=completed] [data-visit-card]")!!
        assertEquals("/visits/7003?back=/%23visits-title", card.selectFirst("[data-visit-link]")?.attr("href"))
        assertEquals("Terminée", card.selectFirst("[data-visit-tag]")?.text())
        assertEquals("status-tag status-tag--success", card.selectFirst("[data-visit-tag]")?.className())
        assertEquals("Aujourd'hui · 10:30", card.selectFirst("[data-visit-when]")?.text())
        assertNull(card.selectFirst("[data-visit-timer]"))
        assertNull(card.selectFirst("[data-visit-actions]"))
        assertNull(card.selectFirst("form"))
    }

    @Test
    fun `AC4 - grace groups follow the open visits and omit empty ones`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.expired().copy(id = 7002))))
        doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(any())
        doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(any())

        val page = render(get("/"))
        assertNotNull(page.selectFirst("[data-visit-group=expired]"))
        assertNull(page.selectFirst("[data-visit-group=completed]"))
        assertNull(page.selectFirst("[data-visits-empty]"))

        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        val old = VisitFixtures.expired().copy(
            id = 7009,
            createdAt = VisitFixtures.date("2026-10-20T10:00:00Z"),
            requestedAt = VisitFixtures.date("2026-10-22T09:00:00Z"),
        )
        stubVisits(listOf(VisitFixtures.summary(old)))
        val empty = render(get("/"))
        assertNull(empty.selectFirst("[data-visit-group=expired]"))
        assertNull(empty.selectFirst("[data-visit-group=completed]"))
        assertNotNull(empty.selectFirst("[data-visits-empty]"))
    }

    @Test
    fun `AC4 - grace groups come after the upcoming fold`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        val visits = (1..6).map { day ->
            VisitFixtures.summary(
                VisitFixtures.confirmed().copy(
                    id = 7000L + day,
                    scheduledAt = VisitFixtures.date("2026-11-${(5 + day).toString().padStart(2, '0')}T12:00:00Z"),
                ),
            )
        } + VisitFixtures.summary(VisitFixtures.expired().copy(id = 7009))
        stubVisits(visits)
        doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(any())
        doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(any())

        val page = render(get("/"))
        val more = page.selectFirst("[data-visits-section] > [data-visit-more]")
        assertNotNull(more)
        val expired = page.selectFirst("[data-visits-section] > [data-visit-group=expired]")
        assertNotNull(expired)
        assertEquals("7009", expired!!.selectFirst("[data-visit-card]")?.attr("data-visit-id"))
        val children = page.select("[data-visits-section] > *")
        assertTrue(children.indexOf(expired) > children.indexOf(more!!))
    }

    @Test
    fun `AC4 - triage counts stay on open visits`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(emptyList<AssignmentSummary>()).whenever(assignmentClient).pending(AGENT.id)
        stubVisits(
            listOf(
                VisitFixtures.summary(VisitFixtures.expired().copy(id = 7002)),
                VisitFixtures.summary(VisitFixtures.completed().copy(id = 7003)),
            ),
        )
        doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(any())
        doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(any())

        val page = render(get("/"))
        assertNull(page.selectFirst(".home-intro__counts"))
        assertNotNull(page.selectFirst("[data-visit-group=expired]"))
        assertNotNull(page.selectFirst("[data-visit-group=completed]"))
    }

    @Test
    fun `AC5 - grace cards keep customer and listing fallbacks`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(
            listOf(
                VisitFixtures.summary(VisitFixtures.expired().copy(id = 7002)),
                VisitFixtures.summary(VisitFixtures.completed().copy(id = 7003)),
            ),
        )
        doReturn(emptyList<ListingSummary>()).whenever(listingClient).searchByIds(any())
        doThrow(ResourceAccessException("timeout")).whenever(customerClient).search(any())

        val page = render(get("/"))
        val card = page.selectFirst("[data-visit-group=expired] [data-visit-card]")!!
        assertEquals("Client", card.selectFirst("[data-visit-link]")?.text())
        assertEquals("Sur place · Annonce n° 3012", card.selectFirst("[data-visit-listing]")?.text())
        assertNull(page.selectFirst("[data-visits-unavailable]"))
    }

    @Test
    fun `AC7 - grace cards are one real link with no scripted control`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        stubVisits(listOf(VisitFixtures.summary(VisitFixtures.expired().copy(id = 7002))))
        doReturn(listOf(VisitFixtures.listingSummary())).whenever(listingClient).searchByIds(any())
        doReturn(listOf(VisitFixtures.customerSummary())).whenever(customerClient).search(any())

        val card = render(get("/")).selectFirst("[data-visit-group=expired] [data-visit-card]")!!
        assertEquals(1, card.select("a").size)
        assertEquals("/visits/7002?back=/%23visits-title", card.selectFirst("a")?.attr("href"))
        assertTrue(card.select("button, form, details, select").isEmpty())
        assertEquals("Expirée", card.selectFirst("[data-visit-tag]")?.text())
    }

    @Test
    fun `visit confirmation flash`() {
        val text = "Sandrine Eboa, sam. 7 novembre 2026 à 10:30. Date, adresse et code envoyés au client."
        val page = render(
            get("/").flashAttr(VisitController.OUTCOME, VisitController.CONFIRMED)
                .flashAttr(VisitController.OUTCOME_TEXT, text),
        )

        assertEquals("Visite confirmée", page.selectFirst("[data-visit-outcome] .alert__title")?.text())
        assertEquals(text, page.selectFirst("[data-visit-outcome] p:not(.alert__title)")?.text())
    }

    @Test
    fun `AC5 AC8 - the WhatsApp failure outcome links to the visit page`() {
        val text = "Le client n'a pas de numéro WhatsApp : choisissez une visite sur place."
        val page = render(
            get("/")
                .flashAttr(VisitController.OUTCOME, VisitController.WHATSAPP_MISSING)
                .flashAttr(VisitController.OUTCOME_VISIT_URL, "/visits/7001?back=/%23visits-title"),
        )

        val alert = page.selectFirst("[data-visit-outcome]")!!
        assertEquals("Visite vidéo impossible", alert.selectFirst(".alert__title")?.text())
        assertEquals(text, alert.selectFirst("p:not(.alert__title)")?.text())
        val link = alert.selectFirst("[data-visit-outcome-link]")!!
        assertEquals("Changer le type de visite", link.text())
        assertEquals("/visits/7001?back=/%23visits-title", link.attr("href"))
        assertEquals("-1", alert.attr("tabindex"))
    }

    @Test
    fun `visit confirmation flash without text`() {
        val page = render(get("/").flashAttr(VisitController.OUTCOME, VisitController.CONFIRMED))

        assertEquals(
            "Date, adresse et code envoyés au client.",
            page.selectFirst("[data-visit-outcome] p:not(.alert__title)")?.text(),
        )
    }

    // Offres (live offers)

    private fun liveOffer(id: Long, status: OfferStatus, listingId: Long, buyer: String): OfferSummary =
        OfferSummary(
            id = id,
            number = "OFF-2026-%06d".format(id),
            listingType = ListingType.RENTAL,
            price = Money(235_000, "XAF", PeriodicityType.MONTHLY),
            mandateId = 204,
            listingId = listingId,
            status = status,
            customerName = buyer,
            modifiedAt = Date(AssignmentViewsTest.NOW),
            buyerSignedAt = Date(AssignmentViewsTest.NOW),
            ownerDecidedAt = Date(AssignmentViewsTest.NOW),
            ownerDeadline = Date(AssignmentViewsTest.NOW + 7 * 86_400_000L),
        )

    private fun endedOffer(
        id: Long,
        status: OfferStatus,
        listingId: Long,
        buyer: String,
        modifiedAt: Date = Date(AssignmentViewsTest.NOW),
        ownerDecidedAt: Date? = Date(AssignmentViewsTest.NOW),
        ownerDeadline: Date? = Date(AssignmentViewsTest.NOW + 7 * 86_400_000L),
        deadline: Date? = null,
        closedAt: Date? = null,
        closeReason: OfferCloseReason = OfferCloseReason.UNKNOWN,
        fallThroughReason: OfferFallThroughReason = OfferFallThroughReason.UNKNOWN,
    ): OfferSummary = OfferSummary(
        id = id,
        number = "OFF-2026-%06d".format(id),
        listingType = ListingType.RENTAL,
        price = Money(235_000, "XAF", PeriodicityType.MONTHLY),
        mandateId = 204,
        listingId = listingId,
        status = status,
        customerName = buyer,
        modifiedAt = modifiedAt,
        buyerSignedAt = Date(AssignmentViewsTest.NOW),
        ownerDecidedAt = ownerDecidedAt,
        ownerDeadline = ownerDeadline,
        deadline = deadline,
        closedAt = closedAt,
        closeReason = closeReason,
        fallThroughReason = fallThroughReason,
    )

    private fun offerTitle(id: Long): String =
        (
            "Offre n° OFF-2026-%06d · ".format(id) +
                MandateLabels.price(Money(235_000, "XAF", PeriodicityType.MONTHLY), TenantFixtures.FORMATTER)
            ).replace('\u00A0', ' ').replace('\u202F', ' ')

    private fun cardIn(cards: List<Element>, id: Long): Element =
        cards.first { it.selectFirst(".offer-row__title a")!!.attr("href").substringBefore("?").endsWith("/$id") }

    private fun offerListing(id: Long, mandateId: Long): ListingSummary = ListingSummary(
        id = id,
        mandateId = mandateId,
        agentId = 30,
        propertyType = PropertyType.APARTMENT,
        cityId = ProfileFixtures.DOUALA,
        neighborhoodId = ProfileFixtures.BONAPRISO,
    )

    private fun stubHomeOffers(response: SearchAgentOffersResponse) {
        doReturn(response).whenever(offerClient).home(any())
        doReturn(listOf(offerListing(3012, 301), offerListing(3013, 302)))
            .whenever(listingClient).searchByIds(any())
    }

    private fun stubThreeLiveOffers() {
        stubHomeOffers(
            SearchAgentOffersResponse(
                received = listOf(
                    liveOffer(8100, OfferStatus.WITH_AGENT, 3012, "Léa Mballa"),
                    liveOffer(8102, OfferStatus.WITH_OWNER, 3012, "Georges Nkoulou"),
                ),
                sent = listOf(liveOffer(8101, OfferStatus.DRAFT, 3013, "Sandrine Eboa")),
            ),
        )
    }

    @Test
    fun `AC5 - the Offres section has no intro copy and the triage count counts live and ended cards`() {
        val ownerDeadline = Date(AssignmentViewsTest.NOW + 2 * 86_400_000L)
        val closedAt = Date(AssignmentViewsTest.NOW - 86_400_000L)
        stubHomeOffers(
            SearchAgentOffersResponse(
                received = listOf(
                    liveOffer(8200, OfferStatus.WITH_AGENT, 3012, "Léa Mballa"),
                    endedOffer(8210, OfferStatus.EXPIRED, 3012, "Ariane Tchouta", ownerDeadline = ownerDeadline),
                    endedOffer(8211, OfferStatus.OWNER_REFUSED, 3012, "Georges Nkoulou"),
                ),
                sent = listOf(
                    liveOffer(8201, OfferStatus.DRAFT, 3013, "Sandrine Eboa"),
                    endedOffer(
                        8220,
                        OfferStatus.OWNER_APPROVED,
                        3013,
                        "Sandrine Eboa",
                        closedAt = closedAt,
                        closeReason = OfferCloseReason.DEAL_CLOSED,
                    ),
                ),
            ),
        )

        val page = render(get("/"))
        val html = page.html()
        val section = page.selectFirst("[data-home-offers-section]")!!

        // After Mandats proposés, before Visites
        assertTrue(html.indexOf("data-assignments-section") < html.indexOf("data-home-offers-section"))
        assertTrue(html.indexOf("data-home-offers-section") < html.indexOf("data-visits-section"))
        assertEquals("Offres", section.selectFirst("h2")!!.text())
        val text = section.text().replace('\u00A0', ' ')
        assertFalse(text.contains("Les négociations"))
        assertFalse(text.contains("Les offres terminées restent sur la fiche de leur mandat."))
        assertEquals(
            listOf("Reçues", "Envoyées"),
            section.select(".home-offers__title").map { it.text() },
        )

        val cards = section.select(".offer-row")
        assertEquals(5, cards.size)
        val count = page.selectFirst("a[href*='home-offers-title']")!!
        assertEquals("5", count.selectFirst("strong")!!.text())
        assertEquals("offres à suivre", count.selectFirst("span")!!.text())
    }

    @Test
    fun `AC1 - ended offer cards render after live cards with their link, pill and date`() {
        val ownerDeadline = Date(AssignmentViewsTest.NOW + 2 * 86_400_000L)
        val ownerDecided = Date(AssignmentViewsTest.NOW - 86_400_000L)
        val closedAt = Date(AssignmentViewsTest.NOW - 2 * 86_400_000L)
        val buyerDeadline = Date(AssignmentViewsTest.NOW - 86_400_000L)
        stubHomeOffers(
            SearchAgentOffersResponse(
                received = listOf(
                    liveOffer(8300, OfferStatus.WITH_AGENT, 3012, "Léa Mballa"),
                    endedOffer(8310, OfferStatus.EXPIRED, 3012, "Ariane Tchouta", ownerDeadline = ownerDeadline),
                    endedOffer(
                        8311,
                        OfferStatus.OWNER_REFUSED,
                        3012,
                        "Georges Nkoulou",
                        ownerDecidedAt = ownerDecided,
                        modifiedAt = ownerDecided,
                    ),
                    endedOffer(
                        8312,
                        OfferStatus.CLOSED_BY_ACCEPTANCE,
                        3012,
                        "Léa Mballa",
                        closedAt = closedAt,
                        closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED,
                    ),
                    endedOffer(
                        8313,
                        OfferStatus.OWNER_APPROVED,
                        3012,
                        "Carine Ndongo",
                        closedAt = closedAt,
                        closeReason = OfferCloseReason.DEAL_CLOSED,
                    ),
                    endedOffer(
                        8314,
                        OfferStatus.OWNER_APPROVED,
                        3012,
                        "Yannick Mballa",
                        closedAt = closedAt,
                        closeReason = OfferCloseReason.FALL_THROUGH,
                        fallThroughReason = OfferFallThroughReason.PROPERTY_UNAVAILABLE,
                    ),
                ),
                sent = listOf(
                    liveOffer(8301, OfferStatus.DRAFT, 3013, "Sandrine Eboa"),
                    endedOffer(8320, OfferStatus.BUYER_REFUSED, 3013, "Sandrine Eboa", modifiedAt = ownerDecided),
                    endedOffer(
                        8321,
                        OfferStatus.EXPIRED,
                        3013,
                        "Sandrine Eboa",
                        ownerDeadline = null,
                        deadline = buyerDeadline,
                        modifiedAt = ownerDecided,
                    ),
                    endedOffer(8322, OfferStatus.WITHDRAWN, 3013, "Sandrine Eboa", modifiedAt = ownerDecided),
                    endedOffer(
                        8323,
                        OfferStatus.OWNER_REFUSED,
                        3013,
                        "Sandrine Eboa",
                        ownerDecidedAt = ownerDecided,
                        modifiedAt = ownerDecided,
                    ),
                    endedOffer(
                        8324,
                        OfferStatus.CLOSED_BY_ACCEPTANCE,
                        3013,
                        "Sandrine Eboa",
                        closedAt = closedAt,
                    ),
                    endedOffer(
                        8325,
                        OfferStatus.OWNER_APPROVED,
                        3013,
                        "Sandrine Eboa",
                        closedAt = closedAt,
                        closeReason = OfferCloseReason.DEAL_CLOSED,
                    ),
                    endedOffer(
                        8326,
                        OfferStatus.OWNER_APPROVED,
                        3013,
                        "Sandrine Eboa",
                        closedAt = closedAt,
                        closeReason = OfferCloseReason.FALL_THROUGH,
                        fallThroughReason = OfferFallThroughReason.PROPERTY_UNAVAILABLE,
                    ),
                ),
            ),
        )

        val section = render(get("/")).selectFirst("[data-home-offers-section]")!!
        assertFalse(section.text().contains("Les offres terminées restent sur la fiche de leur mandat."))

        val receivedCards = section.select("[data-home-offers-group=received] .offer-row")
        val sentCards = section.select("[data-home-offers-group=sent] .offer-row")
        assertEquals(6, receivedCards.size)
        assertEquals(8, sentCards.size)

        // Every live card precedes every ended card in its group.
        assertEquals(
            "/mandates/301/offers-received/8300?back=/%23home-offers-title",
            receivedCards.first()!!.selectFirst("a")!!.attr("href"),
        )
        assertEquals("/offers/8301?back=/%23home-offers-title", sentCards.first()!!.selectFirst("a")!!.attr("href"))
        val receivedHrefs = receivedCards.map { it.selectFirst("a")!!.attr("href") }
        assertEquals(0, receivedHrefs.indexOf("/mandates/301/offers-received/8300?back=/%23home-offers-title"))
        val sentHrefs = sentCards.map { it.selectFirst("a")!!.attr("href") }
        assertEquals(0, sentHrefs.indexOf("/offers/8301?back=/%23home-offers-title"))

        val receivedExpired = cardIn(receivedCards, 8310)
        assertEquals(
            offerTitle(8310),
            receivedExpired.selectFirst(".offer-row__title a")!!.text().replace('\u00A0', ' ').replace('\u202F', ' '),
        )
        assertEquals(
            "/mandates/301/offers-received/8310?back=/%23home-offers-title",
            receivedExpired.selectFirst(".offer-row__title a")!!.attr("href"),
        )
        assertEquals("Expirée", receivedExpired.selectFirst(".status-tag")!!.text())
        assertEquals("status-tag status-tag--warning", receivedExpired.selectFirst(".status-tag")!!.className())
        assertEquals(
            "expirée le " + TenantFixtures.FORMATTER.date(ownerDeadline),
            receivedExpired.selectFirst(".offer-row__facts")!!.text(),
        )
        assertEquals(
            "Ariane Tchouta · Appartement · Bonapriso",
            receivedExpired.selectFirst(".offer-row__context")!!.text(),
        )

        val receivedOwnerRefused = cardIn(receivedCards, 8311)
        assertEquals("Refusée", receivedOwnerRefused.selectFirst(".status-tag")!!.text())
        assertEquals("status-tag status-tag--neutral", receivedOwnerRefused.selectFirst(".status-tag")!!.className())
        assertEquals(
            "refus le " + TenantFixtures.FORMATTER.date(ownerDecided),
            receivedOwnerRefused.selectFirst(".offer-row__facts")!!.text(),
        )

        val receivedClosed = cardIn(receivedCards, 8312)
        assertEquals("Refusée", receivedClosed.selectFirst(".status-tag")!!.text())
        assertEquals("status-tag status-tag--neutral", receivedClosed.selectFirst(".status-tag")!!.className())
        assertEquals(
            "fermée par l'acceptation d'une autre offre · fermée le " +
                TenantFixtures.FORMATTER.date(closedAt),
            receivedClosed.selectFirst(".offer-row__facts")!!.text(),
        )

        val receivedDealClosed = cardIn(receivedCards, 8313)
        assertEquals("Clôturée", receivedDealClosed.selectFirst(".status-tag")!!.text())
        assertEquals("status-tag status-tag--success", receivedDealClosed.selectFirst(".status-tag")!!.className())
        assertEquals(
            "clôturée le " + TenantFixtures.FORMATTER.date(closedAt),
            receivedDealClosed.selectFirst(".offer-row__facts")!!.text(),
        )

        val receivedFallenThrough = cardIn(receivedCards, 8314)
        assertEquals("Annulée", receivedFallenThrough.selectFirst(".status-tag")!!.text())
        assertEquals("status-tag status-tag--error", receivedFallenThrough.selectFirst(".status-tag")!!.className())
        assertEquals(
            "sans suite le " + TenantFixtures.FORMATTER.date(closedAt) + " · Le bien n'est plus disponible",
            receivedFallenThrough.selectFirst(".offer-row__facts")!!.text(),
        )

        val sentBuyerRefused = cardIn(sentCards, 8320)
        assertEquals(
            offerTitle(8320),
            sentBuyerRefused.selectFirst(".offer-row__title a")!!.text().replace('\u00A0', ' ').replace('\u202F', ' '),
        )
        assertEquals("/offers/8320?back=/%23home-offers-title", sentBuyerRefused.selectFirst(".offer-row__title a")!!.attr("href"))
        assertEquals("Refusée par votre client", sentBuyerRefused.selectFirst(".status-tag")!!.text())
        assertEquals("status-tag status-tag--warning", sentBuyerRefused.selectFirst(".status-tag")!!.className())
        assertEquals(
            "refusée le " + TenantFixtures.FORMATTER.date(ownerDecided),
            sentBuyerRefused.selectFirst(".offer-row__facts")!!.text(),
        )
        assertEquals(
            "Sandrine Eboa · Appartement · Bonapriso",
            sentBuyerRefused.selectFirst(".offer-row__context")!!.text(),
        )

        assertEquals(
            "expirée le " + TenantFixtures.FORMATTER.date(buyerDeadline),
            cardIn(sentCards, 8321).selectFirst(".offer-row__facts")!!.text(),
        )
        assertEquals(
            "Retirée",
            cardIn(sentCards, 8322).selectFirst(".status-tag")!!.text(),
        )
        assertEquals(
            "retirée le " + TenantFixtures.FORMATTER.date(ownerDecided),
            cardIn(sentCards, 8322).selectFirst(".offer-row__facts")!!.text(),
        )
        val sentOwnerRefused = cardIn(sentCards, 8323)
        assertEquals("Refusée", sentOwnerRefused.selectFirst(".status-tag")!!.text())
        assertEquals("status-tag status-tag--warning", sentOwnerRefused.selectFirst(".status-tag")!!.className())
        assertEquals(
            "refusée le " + TenantFixtures.FORMATTER.date(ownerDecided),
            sentOwnerRefused.selectFirst(".offer-row__facts")!!.text(),
        )
        val sentClosed = cardIn(sentCards, 8324)
        assertEquals("Refusée", sentClosed.selectFirst(".status-tag")!!.text())
        assertEquals("status-tag status-tag--neutral", sentClosed.selectFirst(".status-tag")!!.className())
        assertEquals(
            "fermée le " + TenantFixtures.FORMATTER.date(closedAt),
            sentClosed.selectFirst(".offer-row__facts")!!.text(),
        )
        val sentDealClosed = cardIn(sentCards, 8325)
        assertEquals("Clôturée", sentDealClosed.selectFirst(".status-tag")!!.text())
        assertEquals("status-tag status-tag--success", sentDealClosed.selectFirst(".status-tag")!!.className())
        assertEquals(
            "clôturée le " + TenantFixtures.FORMATTER.date(closedAt),
            sentDealClosed.selectFirst(".offer-row__facts")!!.text(),
        )
        val sentFallen = cardIn(sentCards, 8326)
        assertEquals("Annulée", sentFallen.selectFirst(".status-tag")!!.text())
        assertEquals("status-tag status-tag--error", sentFallen.selectFirst(".status-tag")!!.className())
        assertEquals(
            "Sans suite le " + TenantFixtures.FORMATTER.date(closedAt),
            sentFallen.selectFirst(".offer-row__facts")!!.text(),
        )
    }

    @Test
    fun `AC3 - live-only state keeps its existing wording and ended-only keeps the section and count`() {
        stubThreeLiveOffers()
        val livePage = render(get("/"))
        val liveSection = livePage.selectFirst("[data-home-offers-section]")!!
        assertEquals(3, liveSection.select(".offer-row").size)
        val first = liveSection.select(".offer-row").first()!!
        assertEquals(
            "Offre n° OFF-2026-008100 · 235K FCFA / mois",
            first.selectFirst(".offer-row__title a")!!.text().replace('\u00A0', ' '),
        )
        assertEquals("À transmettre", first.selectFirst(".status-tag")!!.text())
        assertEquals(
            "accord de l'acheteur le " + TenantFixtures.FORMATTER.date(Date(AssignmentViewsTest.NOW)),
            first.selectFirst(".offer-row__facts")!!.text(),
        )
        assertEquals("Léa Mballa · Appartement · Bonapriso", first.selectFirst(".offer-row__context")!!.text())
        assertEquals("3", livePage.selectFirst("a[href*='home-offers-title'] strong")!!.text())

        stubHomeOffers(
            SearchAgentOffersResponse(
                received = listOf(
                    endedOffer(8410, OfferStatus.EXPIRED, 3012, "Ariane Tchouta"),
                ),
                sent = listOf(
                    endedOffer(8420, OfferStatus.BUYER_REFUSED, 3013, "Sandrine Eboa"),
                ),
            ),
        )
        val endedOnly = render(get("/"))
        val endedSection = endedOnly.selectFirst("[data-home-offers-section]")!!
        assertEquals("Offres", endedSection.selectFirst("h2")!!.text())
        assertEquals(listOf("Reçues", "Envoyées"), endedSection.select(".home-offers__title").map { it.text() })
        assertEquals(2, endedSection.select(".offer-row").size)
        val endedCount = endedOnly.selectFirst("a[href*='home-offers-title']")!!
        assertEquals("2", endedCount.selectFirst("strong")!!.text())
        assertEquals("offres à suivre", endedCount.selectFirst("span")!!.text())

        stubHomeOffers(SearchAgentOffersResponse())
        val emptyPage = render(get("/"))
        assertNull(emptyPage.selectFirst("[data-home-offers-section]"))
        assertNull(emptyPage.selectFirst("a[href*='home-offers-title']"))
    }

    @Test
    fun `AC8 - ended cards are semantic, named and carrier-word statuses`() {
        val ownerDeadline = Date(AssignmentViewsTest.NOW + 2 * 86_400_000L)
        stubHomeOffers(
            SearchAgentOffersResponse(
                received = listOf(
                    endedOffer(8510, OfferStatus.EXPIRED, 3012, "Ariane Tchouta", ownerDeadline = ownerDeadline),
                ),
                sent = listOf(
                    endedOffer(8520, OfferStatus.BUYER_REFUSED, 3013, "Sandrine Eboa"),
                ),
            ),
        )

        val section = render(get("/")).selectFirst("[data-home-offers-section]")!!
        assertEquals(listOf("Reçues", "Envoyées"), section.select(".home-offers__title").map { it.text() })
        assertTrue(section.select(".home-offers__title").all { it.tagName() == "h3" })

        val cards = section.select(".offer-row")
        assertEquals(2, cards.size)
        cards.forEach { card ->
            val link = card.selectFirst(".offer-row__title a")
            assertNotNull(link)
            assertTrue(link.text().startsWith("Offre n° "))
            val pill = card.selectFirst(".status-tag")
            assertNotNull(pill)
            assertTrue(pill.text().isNotBlank())
        }
        val expired = cardIn(cards, 8510)
        assertEquals(
            "expirée le " + TenantFixtures.FORMATTER.date(ownerDeadline),
            expired.selectFirst(".offer-row__facts")!!.text(),
        )
        val refused = cardIn(cards, 8520)
        assertEquals(
            "refusée le " + TenantFixtures.FORMATTER.date(Date(AssignmentViewsTest.NOW)),
            refused.selectFirst(".offer-row__facts")!!.text(),
        )
    }

    @Test
    fun `AC1 - each home offer card is one interactive card opening its offer`() {
        stubThreeLiveOffers()
        val section = render(get("/")).selectFirst("[data-home-offers-section]")!!
        val cards = section.select("[data-home-offers-group] .offer-row")

        assertEquals(3, cards.size)
        assertEquals(
            listOf("received", "received", "sent"),
            cards.map { it.closest("[data-home-offers-group]")!!.attr("data-home-offers-group") },
        )
        cards.forEach { card ->
            assertTrue(card.hasClass("offer-row") && card.hasClass("mandate-card"), card.className())
            assertTrue(card.selectFirst(".offer-row__title a")!!.hasClass("mandate-card__link"))
        }
        assertEquals(
            "/mandates/301/offers-received/8100?back=/%23home-offers-title",
            cards[0].selectFirst("a.mandate-card__link")!!.attr("href"),
        )
        assertEquals(
            "/offers/8101?back=/%23home-offers-title",
            cards[2].selectFirst("a.mandate-card__link")!!.attr("href"),
        )
    }

    @Test
    fun `AC2 and AC3 - the home offer cards return to the home Offres section`() {
        stubThreeLiveOffers()
        val section = render(get("/")).selectFirst("[data-home-offers-section]")!!

        val received = section.select("[data-home-offers-group=received] .offer-row a.mandate-card__link")
        val sent = section.select("[data-home-offers-group=sent] .offer-row a.mandate-card__link")

        assertEquals(
            listOf(
                "/mandates/301/offers-received/8100?back=/%23home-offers-title",
                "/mandates/301/offers-received/8102?back=/%23home-offers-title",
            ),
            received.map { it.attr("href") },
        )
        assertEquals(listOf("/offers/8101?back=/%23home-offers-title"), sent.map { it.attr("href") })
    }

    @Test
    fun `AC4 - each home offer card has one link whose accessible name is the offer title`() {
        stubThreeLiveOffers()
        val cards = render(get("/")).select("[data-home-offers-group] .offer-row")

        assertEquals(3, cards.size)
        cards.forEach { card ->
            val links = card.select("a")
            assertEquals(1, links.size)
            val link = links.first()!!
            assertTrue(link.hasClass("mandate-card__link"))
            assertEquals(link, card.selectFirst(".offer-row__title a"))
            assertTrue(link.text().startsWith("Offre n° "))
        }
    }

    @Test
    fun `AC7 - the home offer card opens its offer without any script`() {
        stubThreeLiveOffers()
        val cards = render(get("/")).select("[data-home-offers-group] .offer-row")

        assertEquals(3, cards.size)
        cards.forEach { card ->
            assertNull(card.selectFirst("script"))
            assertNull(card.selectFirst("[onclick]"))
            val link = assertNotNull(card.selectFirst("a.mandate-card__link"))
            assertTrue(link.attr("href").startsWith("/"))
        }
    }

    @Test
    fun `one live offer`() {
        stubHomeOffers(SearchAgentOffersResponse(sent = listOf(liveOffer(8101, OfferStatus.DRAFT, 3013, "Sandrine Eboa"))))

        val page = render(get("/"))
        val count = page.selectFirst("a[href*='home-offers-title']")!!

        assertEquals("1", count.selectFirst("strong")!!.text())
        assertEquals("offre à suivre", count.selectFirst("span")!!.text())
        assertEquals(1, page.select("[data-home-offers-group=sent]").size)
        assertEquals(0, page.select("[data-home-offers-group=received]").size)
    }

    @Test
    fun `no live offer`() {
        val page = render(get("/"))

        assertNull(page.selectFirst("[data-home-offers-section]"))
        assertNull(page.selectFirst("a[href*='home-offers-title']"))
    }

    @Test
    fun `home offers unavailable`() {
        whenever(offerClient.home(any())).thenThrow(ResourceAccessException("timeout"))

        val page = render(get("/"))
        val section = page.selectFirst("[data-home-offers-section]")!!

        assertEquals(
            "Les offres sont indisponibles pour le moment. Rechargez la page.",
            section.selectFirst("[data-home-offers-unavailable]")!!.text(),
        )
        assertEquals(0, page.select("[data-home-offers-group]").size)
        assertNull(page.selectFirst("a[href*='home-offers-title']"))
    }

    @Test
    fun `received only`() {
        stubHomeOffers(
            SearchAgentOffersResponse(
                received = listOf(liveOffer(8100, OfferStatus.WITH_AGENT, 3012, "Léa Mballa")),
            ),
        )

        val page = render(get("/"))

        assertEquals(1, page.select("[data-home-offers-group=received]").size)
        assertEquals(0, page.select("[data-home-offers-group=sent]").size)
        assertTrue(page.selectFirst("[data-home-offers-section]")!!.text().contains("Reçues"))
    }

    @Test
    fun `profile nudge follows the queue`() {
        doReturn(AGENT.copy(party = AGENT.party.copy(photoUrl = null), biography = null))
            .whenever(currentAgent).get()

        val sections = render(get("/")).select(".section-list > .section")

        assertTrue(sections.last()!!.hasAttr("data-profile"))
    }

    @Test
    fun `AC2 - the home sections are section blocks in one section list`() {
        doReturn(AGENT.copy(party = AGENT.party.copy(photoUrl = null), biography = null))
            .whenever(currentAgent).get()
        stubThreeLiveOffers()
        stubCoBrokerageVisit()

        val page = render(get("/"))
        val sections = page.select("main .section-list > section.section")

        assertEquals(6, sections.size)
        assertTrue(page.select(".home-section").isEmpty())
        assertTrue(sections.last()!!.hasAttr("data-profile"))
    }

    @Test
    fun `AC4 - the home sections have no intro paragraph under their headings`() {
        stubCoBrokerageVisit()

        val page = render(get("/"))
        assertNotNull(page.selectFirst("[data-co-brokerage-visits]"))
        val text = page.text().replace('\u00A0', ' ')

        listOf(
            "Mandat exclusif : acceptez ou refusez avant la fin du délai.",
            "Les négociations reçues et envoyées.",
            "Un autre agent organise ces visites de votre bien",
            "Vos mandats, de l'approbation à la fermeture.",
        ).forEach { assertFalse(text.contains(it), "intro still present: $it") }
    }

    @Test
    fun `AC5 - the home empty states are the section-empty box`() {
        val page = render(get("/"))
        val visits = page.selectFirst("[data-visits-empty]")!!
        val mandates = page.selectFirst("[data-mandates-empty]")!!
        assertTrue(visits.hasClass("section-empty"))
        assertTrue(mandates.hasClass("section-empty"))
        assertEquals("Aucun mandat en cours : acceptez-en un pour le retrouver ici.", mandates.text())
    }
}
