package com.wutsi.ndopify.npc.ui.visit

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdVisitClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.ScriptFixtures
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.CUSTOMER
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.LISTING
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.checkedIn
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.completed
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.confirmed
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.date
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.requested
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.window
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.visit.dto.Visit
import com.wutsi.ndopify.visit.dto.VisitNoShowReason
import com.wutsi.ndopify.visit.dto.VisitParty
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.web.core.service.TenantContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpSession
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.ResourceAccessException
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import java.net.URLDecoder
import java.time.Clock
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/visit.html` through [VisitController] with a real Thymeleaf engine. */
class VisitTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val visitClient = mock<NdVisitClient>()
    private val listingClient = mock<NdListingClient>()
    private val customerClient = mock<NdCustomerClient>()
    private val agentClient = mock<NdAgentClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private val clock = mock<Clock>()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        doReturn(requested()).whenever(visitClient).get(7001)
        doReturn(LISTING).whenever(listingClient).get(3012)
        doReturn(CUSTOMER).whenever(customerClient).get(300)
        doReturn(emptyList<ListingImage>()).whenever(listingClient).images(3012)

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
                VisitController(
                    currentAgent,
                    visitClient,
                    listingClient,
                    customerClient,
                    agentClient,
                    locationClient,
                    tenantContext,
                    clock,
                ),
            )
            .setControllerAdvice(SignedInAdvice())
            .setViewResolvers(viewResolver)
            .build()
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    private fun render(request: AbstractMockHttpServletRequestBuilder<*>): Document =
        Jsoup.parse(mvc.perform(request).andReturn().response.contentAsString)

    private fun render(visit: Visit): Document {
        doReturn(visit).whenever(visitClient).get(7001)
        return render(get("/visits/7001"))
    }

    private fun panel(page: Document, name: String) = page.selectFirst("[data-panel=$name]")

    private fun danger(page: Document) = page.selectFirst("[data-visit-cancel]")

    @Test
    fun `AC1 - the visit page's top back link reads Accueil`() {
        val page = render(requested())
        val back = page.selectFirst(".back-link a")!!
        assertEquals("/#visits-title", back.attr("href"))
        assertEquals("← Accueil", back.text())
    }

    @Test
    fun `AC8 AC9 - the requested panel chooses its day in a date field and keeps its times, type and refusal`() {
        val page = render(requested())
        val panel = panel(page, "REQUESTED")!!

        assertEquals("Visite de Sandrine Eboa", page.selectFirst(".visit-intro h1")?.text())
        assertEquals("À confirmer", page.selectFirst(".visit-intro .status-tag")?.text())
        assertEquals("post", panel.selectFirst("form[data-schedule-form]")?.attr("method"))
        assertEquals("/visits/7001/schedule", panel.selectFirst("form[data-schedule-form]")?.attr("action"))
        val day = panel.selectFirst("input[name=date]")!!
        assertEquals("date", day.attr("type"))
        assertEquals("2026-11-07", day.attr("value"))
        assertEquals("2026-11-06", day.attr("min"))
        assertEquals("2026-11-12", day.attr("max"))
        assertEquals("Jour", panel.selectFirst("label[for=visit-date]")?.text())
        assertEquals(25, panel.select("select[name=time] option").size)
        assertEquals("10:30", panel.selectFirst("select[name=time] option[selected]")?.attr("value"))
        assertEquals(listOf("ON_SITE", "VIDEO"), panel.select("input[name=type]").map { it.attr("value") })
        assertEquals("/visits/7001/cancel", panel.selectFirst("form[data-cancel-form]")?.attr("action"))
        assertTrue(panel.text().contains("Je viendrai avec mon mari."))
        assertTrue(panel.text().contains("le client sera prévenu par e-mail"))

        val close = panel.selectFirst("[data-visit-close]")!!
        assertEquals("/visits/7001?close=refuse#close-title-refuse",
            close.selectFirst("[data-close-open=refuse]")?.attr("href"))
        assertEquals("false", close.selectFirst("[data-close-open=refuse]")?.attr("aria-expanded"))
        assertFalse(close.selectFirst("[data-close-buttons]")!!.hasAttr("hidden"))
        assertTrue(close.selectFirst("[data-close-form=refuse]")!!.hasAttr("hidden"))
        assertEquals("/visits/7001/cancel", close.selectFirst("[data-close-form=refuse]")?.attr("action"))
        assertEquals("/visits/7001", close.selectFirst("[data-close-form=refuse] [data-close-back]")?.attr("href"))
    }

    @Test
    fun `AC1 - a confirmed visit shows the danger zone as the page's last section`() {
        val page = render(confirmed())
        val panel = panel(page, "CONFIRMED")!!

        assertEquals("Confirmée", page.selectFirst(".visit-intro .status-tag")?.text())
        assertTrue(panel.text().contains("Rue Njo-Njo, portail bleu, Derrière la pharmacie"))
        assertNotNull(panel.selectFirst("[data-map-link]"))
        assertNull(panel.selectFirst("form[data-cancel-form]"))
        assertNull(panel.selectFirst("[data-visit-close]"))
        assertNull(panel.selectFirst("form[data-checkin-form]"))
        assertEquals("sam. 7 novembre 2026 à 10:30", page.selectFirst(".visit-when--lead")?.text())

        val zone = danger(page)!!
        assertEquals(panel, zone.previousElementSibling())
        assertNull(zone.nextElementSibling())
        assertEquals("Annuler la visite", zone.selectFirst("h2#cancel-title")?.text())
        assertEquals(
            "La visite sera annulée ; le client est prévenu par e-mail.",
            zone.selectFirst("[data-close-lead]")!!.text().replace('\u00a0', ' '),
        )
        val link = zone.selectFirst("[data-close-open=cancel]")!!
        assertEquals("/visits/7001?close=cancel#cancel-title", link.attr("href"))
        assertEquals("Annuler la visite", link.text())
        assertEquals("btn btn--danger", link.className())
        assertTrue(zone.selectFirst("form[data-cancel-form]")!!.hasAttr("hidden"))
    }

    @Test
    fun `AC2 - a window visit keeps the danger zone and only the no-show choice`() {
        val page = render(window())
        val panel = panel(page, "WINDOW")!!

        assertEquals("À démarrer", page.selectFirst(".visit-intro .status-tag")?.text())
        val checkIn = panel.selectFirst("form[data-checkin-form]")!!
        assertEquals("/visits/7001/check-in", checkIn.attr("action"))
        assertNotNull(checkIn.selectFirst("input[name=code]"))
        assertEquals(3, checkIn.select("input[data-position-input]").size)
        assertEquals("/visits/7001/no-show", panel.selectFirst("form[data-noshow-form]")?.attr("action"))
        assertNull(panel.selectFirst("form[data-cancel-form]"))
        assertNull(panel.selectFirst("[data-close-open=cancel]"))
        assertEquals(1, panel.select(".visit-problem__choice").size)
        assertFalse(panel.text().contains("assurer cette visite"))

        val close = panel.selectFirst("[data-visit-close]")!!
        assertEquals(
            "/visits/7001?close=no-show#close-title-noshow",
            close.selectFirst("[data-close-open=no-show]")?.attr("href"),
        )
        assertNull(close.selectFirst("[data-close-form=cancel]"))
        assertTrue(close.selectFirst("[data-close-form=no-show]")!!.hasAttr("hidden"))

        val zone = danger(page)!!
        assertEquals(panel, zone.previousElementSibling())
        assertNull(zone.nextElementSibling())
        assertEquals("Annuler la visite", zone.selectFirst("h2#cancel-title")?.text())
        assertEquals(
            "/visits/7001?close=cancel#cancel-title",
            zone.selectFirst("[data-close-open=cancel]")?.attr("href"),
        )
    }

    @Test
    fun `AC4 - only a visit that can be cancelled shows the danger zone`() {
        listOf(confirmed(), window()).forEach { visit ->
            assertNotNull(danger(render(visit)), visit.status.name)
        }
        listOf(
            requested(),
            checkedIn(),
            completed(),
            confirmed().copy(status = VisitStatus.CANCELLED),
            requested().copy(status = VisitStatus.EXPIRED),
            confirmed().copy(status = VisitStatus.NO_SHOW),
        ).forEach { visit ->
            val page = render(visit)
            assertNull(danger(page), visit.status.name)
            assertNull(page.selectFirst("[data-close-open=cancel]"), visit.status.name)
            assertFalse(page.text().contains("Annuler la visite"), visit.status.name)
        }
    }

    @Test
    fun `window - before the no-show`() {
        val page = render(window().copy(scheduledAt = Date(VisitFixtures.NOW - 5 * 60_000)))
        val panel = panel(page, "WINDOW")!!

        assertNull(panel.selectFirst("[data-noshow-form]"))
        assertNull(panel.selectFirst("[data-visit-close]"))
        assertNull(panel.selectFirst("[data-problem-toggle]"))
        assertNull(panel.selectFirst("[data-close-open=no-show]"))
        assertNotNull(danger(page)?.selectFirst("[data-close-open=cancel]"))
    }

    @Test
    fun `window - code locked`() {
        doReturn(window()).whenever(visitClient).get(7001)
        val session = MockHttpSession().apply { setAttribute("npc.visit.code-locked.7001", true) }

        val panel = panel(render(get("/visits/7001").session(session)), "WINDOW")!!

        assertNull(panel.selectFirst("form[data-checkin-form]"))
        assertNotNull(panel.selectFirst("[data-code-locked]"))
        assertEquals("/visits/7001?close=no-show#close-title-noshow",
            panel.selectFirst("[data-locked-noshow]")?.attr("href"))
    }

    @Test
    fun `checked in`() {
        val page = render(checkedIn().copy(checkedInAt = Date(VisitFixtures.NOW - 5 * 60_000)))
        val panel = panel(page, "CHECKED_IN")!!

        assertEquals("En cours", page.selectFirst(".visit-intro .status-tag")?.text())
        val form = panel.selectFirst("form[data-checkout-form]")!!
        assertEquals("/visits/7001/check-out", form.attr("action"))
        assertEquals("2000", form.selectFirst("textarea[name=comment]")?.attr("maxlength"))
        assertEquals(3, form.select("input[data-position-input]").size)
        assertEquals("true", form.selectFirst("[data-checkout-submit]")?.attr("aria-disabled"))
        assertTrue(panel.text().contains("10 min après son démarrage"))
    }

    @Test
    fun `a start far from the listing says who will check it`() {
        val page = render(checkedIn().copy(checkedInAt = Date(VisitFixtures.NOW - 5 * 60_000)))
        val alert = panel(page, "CHECKED_IN")!!.selectFirst("[data-distance-far]")!!

        assertEquals("Démarrée à 820 m du bien", alert.selectFirst(".alert__title")?.text())
        assertEquals(
            "Ndopify la vérifiera. Terminez-la normalement.",
            alert.selectFirst(".alert__title")?.nextElementSibling()?.text(),
        )
    }

    @Test
    fun `completed panel`() {
        val page = render(completed())
        val panel = panel(page, "COMPLETED")!!

        assertEquals("Terminée", page.selectFirst(".visit-intro .status-tag")?.text())
        assertTrue(panel.text().contains("30 min"))
        assertTrue(panel.text().contains("Client intéressé, reviendra avec son épouse."))
        assertEquals("Pas intéressé", panel.selectFirst("[data-feedback-tag]")?.text())
        assertTrue(panel.text().contains("trop cher"))
        assertTrue(panel.text().contains("Un peu cher pour le quartier."))
        assertNull(panel.selectFirst("form"))
    }

    @Test
    fun cancelled() {
        val page = render(
            confirmed().copy(
                status = VisitStatus.CANCELLED,
                cancelledBy = VisitParty.AGENT,
                cancelledAt = date("2026-11-05T06:00:00Z"),
                cancellationReason = "Indisponible.",
            ),
        )
        val panel = panel(page, "CANCELLED")!!

        assertTrue(panel.text().contains("Visite annulée"))
        assertTrue(panel.text().contains("Par vous, le jeu. 5 novembre 2026 à 07:00."))
        assertTrue(panel.text().contains("« Indisponible. »"))
        assertTrue(panel.text().contains("Prévue le sam. 7 novembre 2026 à 10:30."))
        assertFalse(panel.text().contains("Visite prévue le"))
    }

    @Test
    fun expired() {
        val panel = panel(render(requested().copy(status = VisitStatus.EXPIRED)), "EXPIRED")!!

        assertTrue(panel.text().contains("elle a expiré le"))
    }

    @Test
    fun `no show`() {
        val page = render(
            confirmed().copy(
                status = VisitStatus.NO_SHOW,
                type = VisitType.VIDEO,
                noShowParty = VisitParty.CUSTOMER,
                noShowReason = VisitNoShowReason.CUSTOMER_ABSENT,
            ),
        )
        val panel = panel(page, "NO_SHOW")!!

        assertTrue(panel.text().contains("Le client ne répond pas"))
        assertEquals("Absence enregistrée.", panel.selectFirst("[data-panel=NO_SHOW] .alert__title")?.nextElementSibling()?.text())
        assertTrue(panel.text().contains("Visite prévue le"))
    }

    @Test
    fun `AC2 - no visit page states a fee`() {
        listOf(
            requested(),
            confirmed(),
            checkedIn(),
            completed(),
            confirmed().copy(status = VisitStatus.CANCELLED),
            requested().copy(status = VisitStatus.EXPIRED),
            confirmed().copy(status = VisitStatus.NO_SHOW),
            requested().copy(visitFee = Money()),
        ).forEach { visit ->
            val page = render(visit)
            assertNull(page.selectFirst("[data-visit-fee]"), visit.status.name)
            assertFalse(page.text().lowercase().contains("frais de visite"), visit.status.name)
        }
    }

    @Test
    fun `AC4 - the requested panel still offers its confirmation form`() {
        val form = panel(render(requested()), "REQUESTED")!!.selectFirst("form[data-schedule-form]")!!

        assertEquals("post", form.attr("method"))
        assertEquals("/visits/7001/schedule", form.attr("action"))
        assertEquals("2026-11-07", form.selectFirst("input[name=date]")?.attr("value"))
        assertEquals("10:30", form.selectFirst("select[name=time] option[selected]")?.attr("value"))
        assertEquals(listOf("ON_SITE", "VIDEO"), form.select("input[name=type]").map { it.attr("value") })
        assertEquals("Confirmer la visite", form.selectFirst("h3")?.text())
        assertEquals("Confirmer", form.selectFirst("button[type=submit]")?.text())
    }

    @Test
    fun `AC7 - the rest of the visit page is unchanged`() {
        val page = render(requested())

        assertEquals("Visite de Sandrine Eboa", page.selectFirst(".visit-intro h1")?.text())
        assertNotNull(panel(page, "REQUESTED")?.selectFirst("form[data-schedule-form]"))
        assertNotNull(panel(page, "REQUESTED")?.selectFirst("form[data-cancel-form]"))
        assertEquals("← Accueil", page.selectFirst(".back-link a")?.text())
    }

    @Test
    fun `locked - not yours`() {
        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(visitClient).get(7001)

        val page = render(get("/visits/7001"))

        assertNotNull(page.selectFirst("[data-visit-locked]"))
        assertNull(page.selectFirst("[data-panel]"))
        assertEquals("Visite indisponible", page.selectFirst("[data-visit-locked] .alert__title")?.text())
    }

    @Test
    fun `locked - unavailable`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(visitClient).get(7001)

        val page = render(get("/visits/7001"))

        assertEquals("Visite indisponible", page.selectFirst("[data-visit-locked] .alert__title")?.text())
        assertEquals(
            "Réessayez dans quelques instants.",
            page.selectFirst("[data-visit-locked] .alert__title")?.nextElementSibling()?.text(),
        )
    }

    @Test
    fun `code locked flash`() {
        val page = render(get("/visits/7001").flashAttr(VisitController.OUTCOME, VisitController.CODE_LOCKED))

        assertNotNull(page.selectFirst(".alert--warning"))
        assertNull(page.selectFirst("form[data-checkin-form]"))
    }

    @Test
    fun `no code`() {
        val page = render(requested().copy(code = "4827"))

        assertFalse(page.text().contains("4827"))
    }

    @Test
    fun `every action is a form`() {
        val requested = panel(render(requested()), "REQUESTED")!!
        assertEquals("post", requested.selectFirst("form[data-schedule-form]")?.attr("method"))
        assertEquals("post", requested.selectFirst("form[data-cancel-form]")?.attr("method"))

        val window = panel(render(window()), "WINDOW")!!
        assertEquals("post", window.selectFirst("form[data-checkin-form]")?.attr("method"))
        assertEquals("post", window.selectFirst("form[data-noshow-form]")?.attr("method"))

        doReturn(confirmed()).whenever(visitClient).get(7001)
        val zone = danger(render(get("/visits/7001?close=cancel")))!!
        assertEquals("post", zone.selectFirst("form[data-cancel-form]")?.attr("method"))

        val checkedIn = panel(render(checkedIn()), "CHECKED_IN")!!
        assertEquals("post", checkedIn.selectFirst("form[data-checkout-form]")?.attr("method"))
    }

    @Test
    fun `requested close refuse`() {
        val page = render(get("/visits/7001?close=refuse"))
        val panel = panel(page, "REQUESTED")!!
        val close = panel.selectFirst("[data-visit-close]")!!

        assertTrue(close.selectFirst("[data-close-buttons]")!!.hasAttr("hidden"))
        val form = close.selectFirst("[data-close-form=refuse]")!!
        assertFalse(form.hasAttr("hidden"))
        assertEquals("close-title-refuse", form.selectFirst("h2")?.id())
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first()?.tagName())
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--danger", form.selectFirst(".form__actions button[type=submit]")?.className())
        assertEquals("true", close.selectFirst("[data-close-open=refuse]")?.attr("aria-expanded"))
    }

    @Test
    fun `requested ignores another close`() {
        val page = render(get("/visits/7001?close=cancel"))
        val close = panel(page, "REQUESTED")!!.selectFirst("[data-visit-close]")!!

        assertFalse(close.selectFirst("[data-close-buttons]")!!.hasAttr("hidden"))
        assertTrue(close.selectFirst("[data-close-form=refuse]")!!.hasAttr("hidden"))
        assertNull(danger(page))
    }

    @Test
    fun `AC3 - the danger zone opens its confirmation without JavaScript`() {
        doReturn(confirmed()).whenever(visitClient).get(7001)

        val page = render(get("/visits/7001?close=cancel"))
        val panel = panel(page, "CONFIRMED")!!
        assertNull(panel.selectFirst("[data-visit-close]"))
        assertNull(panel.selectFirst("form[data-cancel-form]"))

        val zone = danger(page)!!
        assertEquals("Annuler la visite", zone.selectFirst("h2#cancel-title")?.text())
        assertTrue(zone.selectFirst("[data-close-lead]")!!.hasAttr("hidden"))
        assertTrue(zone.selectFirst("[data-close-buttons]")!!.hasAttr("hidden"))
        val form = zone.selectFirst("form[data-cancel-form]")!!
        assertFalse(form.hasAttr("hidden"))
        assertEquals("post", form.attr("method"))
        assertEquals("/visits/7001/cancel", form.attr("action"))
        assertEquals("cancel-title", form.attr("aria-labelledby"))
        assertNull(form.selectFirst("h2, .alert__title"))
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first()?.tagName())
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        assertEquals(
            "La visite sera annulée ; le client est prévenu par e-mail.",
            form.selectFirst("p")!!.text().replace('\u00a0', ' '),
        )
        assertNotNull(form.selectFirst("textarea#visit-cancel-reason[name=reason]"))
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("Retour", form.selectFirst(".form__actions a")?.text())
        assertEquals("/visits/7001", form.selectFirst(".form__actions a")?.attr("href"))
        assertEquals("btn btn--danger", form.selectFirst(".form__actions button[type=submit]")?.className())
        assertEquals("Annuler la visite", form.selectFirst(".form__actions button[type=submit]")?.text())
    }

    @Test
    fun `AC3 - the window's danger zone opens its confirmation without JavaScript`() {
        doReturn(window()).whenever(visitClient).get(7001)

        val page = render(get("/visits/7001?close=cancel"))
        val panel = panel(page, "WINDOW")!!
        assertNull(panel.selectFirst("form[data-cancel-form]"))
        val noShow = panel.selectFirst("[data-visit-close]")!!
        assertTrue(noShow.selectFirst("[data-close-form=no-show]")!!.hasAttr("hidden"))
        assertFalse(noShow.selectFirst("[data-close-buttons]")!!.hasAttr("hidden"))

        val zone = danger(page)!!
        assertEquals("Annuler la visite", zone.selectFirst("h2#cancel-title")?.text())
        assertTrue(zone.selectFirst("[data-close-buttons]")!!.hasAttr("hidden"))
        val form = zone.selectFirst("form[data-cancel-form]")!!
        assertFalse(form.hasAttr("hidden"))
        assertEquals("/visits/7001/cancel", form.attr("action"))
        assertEquals("cancel-title", form.attr("aria-labelledby"))
        assertNull(form.selectFirst("h2, .alert__title"))
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
    }

    @Test
    fun `AC3 - the danger zone opens in place with JavaScript`() {
        doReturn(confirmed()).whenever(visitClient).get(7001)
        val page = render(get("/visits/7001"))
        ScriptFixtures.write("visit-confirm", page)

        val zone = danger(page)!!
        val link = zone.selectFirst("[data-close-open=cancel]")!!
        assertEquals("visit-cancel-form", link.attr("aria-controls"))
        assertEquals("visit-cancel-form", zone.selectFirst("form[data-cancel-form]")?.id())
        assertTrue(zone.selectFirst("form[data-cancel-form]")!!.hasAttr("hidden"))
        assertNotNull(zone.selectFirst("[data-close-back]"))
    }

    @Test
    fun `AC5 - the danger zone keeps the origin on its link, form and way back`() {
        val back = "/mandates/204#matches-title"
        val query = "?back=/mandates/204%23matches-title"
        val backQuery = "&back=/mandates/204%23matches-title"

        doReturn(confirmed()).whenever(visitClient).get(7001)
        val confirmed = danger(render(get("/visits/7001").param("back", back)))!!
        assertEquals(
            "/visits/7001?close=cancel$backQuery#cancel-title",
            confirmed.selectFirst("[data-close-open=cancel]")?.attr("href"),
        )
        assertEquals("/visits/7001/cancel$query", confirmed.selectFirst("form[data-cancel-form]")?.attr("action"))
        assertEquals("/visits/7001$query", confirmed.selectFirst("[data-close-back]")?.attr("href"))

        doReturn(window()).whenever(visitClient).get(7001)
        val window = danger(render(get("/visits/7001").param("back", back)))!!
        assertEquals(
            "/visits/7001?close=cancel$backQuery#cancel-title",
            window.selectFirst("[data-close-open=cancel]")?.attr("href"),
        )
        assertEquals("/visits/7001/cancel$query", window.selectFirst("form[data-cancel-form]")?.attr("action"))
        assertEquals("/visits/7001$query", window.selectFirst("[data-close-back]")?.attr("href"))
    }

    @Test
    fun `window close no show`() {
        doReturn(window()).whenever(visitClient).get(7001)

        val page = render(get("/visits/7001?close=no-show"))
        val close = panel(page, "WINDOW")!!.selectFirst("[data-visit-close]")!!

        assertTrue(close.selectFirst("[data-close-buttons]")!!.hasAttr("hidden"))
        assertFalse(close.selectFirst("[data-close-form=no-show]")!!.hasAttr("hidden"))
        assertNull(close.selectFirst("[data-close-form=cancel]"))
        val form = close.selectFirst("[data-close-form=no-show]")!!
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first()?.tagName())
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        assertEquals(
            "L'absence ou le refus du code sera enregistré avec votre position. Faites la déclaration devant le bien.",
            form.selectFirst(".alert__title")?.nextElementSibling()?.text(),
        )
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--danger", form.selectFirst(".form__actions button[type=submit]")?.className())
        val zone = danger(page)!!
        assertFalse(zone.selectFirst("[data-close-buttons]")!!.hasAttr("hidden"))
        assertNotNull(zone.selectFirst("[data-close-open=cancel]"))
        assertTrue(zone.selectFirst("form[data-cancel-form]")!!.hasAttr("hidden"))
    }

    @Test
    fun `window - before the no-show ignores close no-show`() {
        doReturn(window().copy(scheduledAt = Date(VisitFixtures.NOW - 5 * 60_000)))
            .whenever(visitClient).get(7001)

        val page = render(get("/visits/7001?close=no-show"))
        val panel = panel(page, "WINDOW")!!
        assertNull(panel.selectFirst("[data-visit-close]"))
        assertNull(panel.selectFirst("[data-close-form=no-show]"))
        val zone = danger(page)!!
        assertFalse(zone.selectFirst("[data-close-buttons]")!!.hasAttr("hidden"))
        assertNotNull(zone.selectFirst("[data-close-open=cancel]"))
        assertTrue(zone.selectFirst("form[data-cancel-form]")!!.hasAttr("hidden"))
    }

    @Test
    fun `header names the client and the date`() {
        val page = render(requested())

        val lead = page.selectFirst(".visit-when--lead")!!
        assertEquals("sam. 7 novembre 2026 à 10:30", lead.text())
        val contacts = page.select(".visit-contact__person")
        assertEquals(1, contacts.size)
        assertEquals("Client", contacts[0].selectFirst(".visit-contact__role")?.text())
        assertEquals("Sandrine Eboa", contacts[0].selectFirst(".visit-contact__name")?.text())
        assertEquals("tel:+237699887766", contacts[0].selectFirst("[data-phone-link]")?.attr("href"))
        assertEquals(
            "https://wa.me/237699887766",
            contacts[0].selectFirst(".visit-contact__whatsapp")?.attr("href"),
        )
    }

    @Test
    fun `header names both people on a co-brokerage visit`() {
        doReturn(LISTING.copy(agentId = 30)).whenever(listingClient).get(3012)
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(30L)

        val page = render(get("/visits/7001"))
        val contacts = page.select(".visit-contact__person")

        assertEquals(2, contacts.size)
        assertEquals("Client", contacts[0].selectFirst(".visit-contact__role")?.text())
        assertEquals("Agent du bien", contacts[1].selectFirst(".visit-contact__role")?.text())
        assertEquals("Clarisse Mbarga", contacts[1].selectFirst(".visit-contact__name")?.text())
        assertEquals(
            "/agent?id=30&back=/visits/7001",
            contacts[1].selectFirst(".visit-contact__name a")?.attr("href"),
        )
        assertEquals("tel:+237699000002", contacts[1].selectFirst("[data-phone-link]")?.attr("href"))
        assertEquals(
            "https://wa.me/237699000002",
            contacts[1].selectFirst(".visit-contact__whatsapp")?.attr("href"),
        )
        assertEquals("+237 6 99 00 00 02", contacts[1].selectFirst(".visit-contact__phone a")?.text())
        assertNull(page.selectFirst("[data-visit-agent]"))
        assertFalse(page.text().contains("Voir sa fiche"))
    }

    @Test
    fun `own-inventory visit has no agent contact`() {
        assertEquals(1, render(get("/visits/7001")).select(".visit-contact__person").size)
    }

    @Test
    fun `requested close is a quiet link`() {
        val close = panel(render(requested()), "REQUESTED")!!.selectFirst("[data-visit-close]")!!
        val opener = close.selectFirst("[data-close-open=refuse]")!!
        assertEquals("A", opener.tagName().uppercase())
        assertEquals("/visits/7001?close=refuse#close-title-refuse", opener.attr("href"))
        assertEquals("link-button", opener.className())
    }

    @Test
    fun `AC6 - the problem chooser opens with close=problem and offers only the no-show choice`() {
        doReturn(window()).whenever(visitClient).get(7001)
        val page = render(get("/visits/7001?close=problem"))
        val close = panel(page, "WINDOW")!!.selectFirst("[data-visit-close]")!!
        val trigger = close.selectFirst("[data-problem-toggle]")!!

        assertEquals("true", trigger.attr("aria-expanded"))
        assertFalse(close.selectFirst("[data-problem-options]")!!.hasAttr("hidden"))
        assertEquals(
            "/visits/7001?close=no-show#close-title-noshow",
            close.selectFirst("[data-close-open=no-show]")?.attr("href"),
        )
        assertNull(close.selectFirst("[data-close-open=cancel]"))
        assertNull(close.selectFirst("[data-close-form=cancel]"))
        assertEquals(
            "/visits/7001?close=cancel#cancel-title",
            danger(page)?.selectFirst("[data-close-open=cancel]")?.attr("href"),
        )
    }

    @Test
    fun `AC6 - the problem chooser is absent before the no-show time`() {
        doReturn(window().copy(scheduledAt = date("2026-11-05T09:50:00Z"))).whenever(visitClient).get(7001)
        val page = render(get("/visits/7001?close=problem"))
        val panel = panel(page, "WINDOW")!!

        assertNull(panel.selectFirst("[data-visit-close]"))
        assertNull(panel.selectFirst("[data-problem-toggle]"))
        assertNull(panel.selectFirst("[data-close-open=no-show]"))
        assertTrue(panel.text().contains("15 min après l'heure prévue"))
        assertNotNull(danger(page)?.selectFirst("[data-close-open=cancel]"))
    }

    @Test
    fun `a video window hides the header whatsapp`() {
        doReturn(window().copy(type = VisitType.VIDEO)).whenever(visitClient).get(7001)
        val page = render(get("/visits/7001"))

        assertNull(page.selectFirst("[data-header-whatsapp]"))
        assertTrue(page.selectFirst("[data-panel=WINDOW]")!!.text().contains("Ouvrir WhatsApp"))
        assertEquals(3, page.select("[data-panel=WINDOW] .visit-call__steps li").size)
    }

    @Test
    fun `an on-site window keeps the header whatsapp`() {
        doReturn(window()).whenever(visitClient).get(7001)
        assertNotNull(render(get("/visits/7001")).selectFirst("[data-header-whatsapp]"))
    }

    @Test
    fun `the code field states the attempt limit`() {
        doReturn(window()).whenever(visitClient).get(7001)
        val panel = panel(render(get("/visits/7001")), "WINDOW")!!
        val code = panel.selectFirst("input[name=code]")!!

        assertEquals("", code.attr("placeholder"))
        assertTrue(code.attr("aria-describedby").contains("code-attempts"))
        assertTrue(panel.text().contains("5 essais maximum"))
    }

    @Test
    fun `the locked code offers the support and a conditional no-show`() {
        doReturn(window()).whenever(visitClient).get(7001)
        val session = MockHttpSession().apply { setAttribute("npc.visit.code-locked.7001", true) }

        val panel = panel(render(get("/visits/7001").session(session)), "WINDOW")!!

        val locked = panel.selectFirst("[data-code-locked]")!!
        assertEquals("Code bloqué", locked.selectFirst(".alert__title")?.text())
        assertEquals(
            "5 essais échoués. Contactez le support pour débloquer la visite.",
            locked.selectFirst(".alert__title")?.nextElementSibling()?.text(),
        )
        assertEquals("Contactez le support", locked.selectFirst("a[href^=mailto:contact@ndopify.com]")?.text())
        assertEquals(
            "Client absent ? Déclarez-le.",
            locked.selectFirst("p:last-child")!!.text().replace('\u00A0', ' '),
        )
        assertEquals(
            "/visits/7001?close=no-show#close-title-noshow",
            panel.selectFirst("[data-locked-noshow]")?.attr("href"),
        )
    }

    @Test
    fun `the locked code before the no-show window names when to declare it`() {
        doReturn(window().copy(scheduledAt = Date(VisitFixtures.NOW + 30 * 60_000))).whenever(visitClient).get(7001)
        val session = MockHttpSession().apply { setAttribute("npc.visit.code-locked.7001", true) }

        val locked = panel(render(get("/visits/7001").session(session)), "WINDOW")!!
            .selectFirst("[data-code-locked]")!!

        assertTrue(
            locked.selectFirst("p:last-child")!!.text().replace('\u00A0', ' ')
                .startsWith("Client absent ? Déclarable dès "),
            locked.selectFirst("p:last-child")?.text(),
        )
        assertNull(locked.selectFirst("[data-locked-noshow]"))
    }

    @Test
    fun `the no-show block states the geolocation consequence`() {
        doReturn(window()).whenever(visitClient).get(7001)
        val panel = panel(render(get("/visits/7001?close=no-show")), "WINDOW")!!
        val form = panel.selectFirst("[data-close-form=no-show]")!!
        assertEquals(
            "L'absence ou le refus du code sera enregistré avec votre position. Faites la déclaration devant le bien.",
            form.selectFirst(".alert__title")?.nextElementSibling()?.text(),
        )
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        assertNotNull(form.selectFirst("input[type=hidden][name=latitude]"))
        assertNotNull(form.selectFirst("input[type=hidden][name=longitude]"))
        assertNotNull(form.selectFirst("input[type=hidden][name=accuracyMeters]"))
    }

    @Test
    fun `a moved slot is stated in the date band`() {
        doReturn(confirmed().copy(scheduledAt = date("2026-11-07T10:00:00Z")))
            .whenever(visitClient).get(7001)

        val page = render(get("/visits/7001"))

        assertTrue(
            page.selectFirst(".visit-when__changed")!!.text()
                .startsWith("Créneau modifié : la demande portait sur le sam. 7 novembre 2026 à 10:30."),
        )
    }

    @Test
    fun `AC2 - the visit's listing is the shared Listing card`() {
        val page = render(requested())
        val card = page.selectFirst("[data-listing-card]")!!

        assertEquals(1, card.select("a").size)
        assertEquals("/listings/3012?match=9001", card.selectFirst("a[data-listing-link]")?.attr("href"))
        assertEquals("Appartement, Bonapriso", card.selectFirst("[data-listing-title]")?.text())
        assertEquals(", annonce n° 3012", card.selectFirst("[data-listing-number]")?.text()?.replace('\u00A0', ' '))
        assertEquals("240K FCFA", card.selectFirst("[data-listing-amount]")?.text()?.replace('\u00A0', ' '))
        assertEquals("/ mois", card.selectFirst("[data-listing-amount]")?.nextElementSibling()?.text())
        assertNull(page.selectFirst(".visit-listing"))
        assertNull(card.selectFirst("[data-listing-status-tag]"))
        val visible = page.clone()
        visible.select(".visually-hidden").remove()
        assertFalse(visible.text().contains("Annonce n°"))
    }

    @Test
    fun `AC11 - a furnished rental and an under-offer listing show their lines`() {
        doReturn(LISTING.copy(furnitureType = FurnitureType.FULLY_FURNISHED, underOffer = true))
            .whenever(listingClient).get(3012)

        val card = render(requested()).selectFirst("[data-listing-card]")!!

        assertEquals("Meublé", card.selectFirst("[data-listing-furnished]")?.text())
        assertEquals("Sous offre", card.selectFirst("[data-listing-status-tag]")?.text())
    }

    @Test
    fun `AC12 - unreadable images show Photo indisponible and the page still renders`() {
        doThrow(ResourceAccessException("down")).whenever(listingClient).images(3012)

        val page = render(requested())

        assertNotNull(page.selectFirst("[data-visit]"))
        assertEquals("Photo indisponible", page.selectFirst("[data-listing-hero-placeholder-text]")?.text())
    }

    @Test
    fun `AC1 - the visit page's top back link returns to its mandate origin`() {
        val mandate = render(get("/visits/7001").param("back", "/mandates/204#matches-title"))
        val mandateBack = mandate.selectFirst(".back-link a")!!
        assertEquals("/mandates/204#matches-title", mandateBack.attr("href"))
        assertEquals("← Mandat", mandateBack.text())

        val home = render(get("/visits/7001").param("back", "/#visits-title"))
        val homeBack = home.selectFirst(".back-link a")!!
        assertEquals("/#visits-title", homeBack.attr("href"))
        assertEquals("← Accueil", homeBack.text())
    }

    @Test
    fun `AC4 - the visit page's confirmations and actions keep the origin`() {
        val back = "/mandates/204#matches-title"
        val query = "?back=/mandates/204%23matches-title"
        val backQuery = "&back=/mandates/204%23matches-title"

        val requested = panel(render(get("/visits/7001").param("back", back)), "REQUESTED")!!
        val asked = requested.selectFirst("[data-visit-close]")!!
        assertEquals(
            "/visits/7001?close=refuse$backQuery#close-title-refuse",
            asked.selectFirst("[data-close-open=refuse]")?.attr("href"),
        )
        assertEquals("/visits/7001/cancel$query", asked.selectFirst("[data-close-form=refuse]")?.attr("action"))
        assertEquals("/visits/7001$query", asked.selectFirst("[data-close-back]")?.attr("href"))
        assertEquals("/visits/7001/schedule$query", requested.selectFirst("form[data-schedule-form]")?.attr("action"))

        doReturn(window()).whenever(visitClient).get(7001)
        val windowPage = render(get("/visits/7001").param("back", back))
        val window = panel(windowPage, "WINDOW")!!
        val windowClose = window.selectFirst("[data-visit-close]")!!
        assertEquals("/visits/7001/check-in$query", window.selectFirst("form[data-checkin-form]")?.attr("action"))
        assertEquals("/visits/7001/no-show$query", window.selectFirst("form[data-noshow-form]")?.attr("action"))
        assertNull(windowClose.selectFirst("[data-close-form=cancel]"))
        assertEquals(
            "/visits/7001?close=no-show$backQuery#close-title-noshow",
            windowClose.selectFirst("[data-close-open=no-show]")?.attr("href"),
        )
        assertEquals(
            "/visits/7001?close=problem$backQuery#visit-problem-options",
            windowClose.selectFirst("[data-problem-toggle]")?.attr("href"),
        )
        assertEquals(
            "/visits/7001$query",
            windowClose.selectFirst("[data-close-form=no-show] [data-close-back]")?.attr("href"),
        )
        val windowDanger = danger(windowPage)!!
        assertEquals("/visits/7001/cancel$query", windowDanger.selectFirst("form[data-cancel-form]")?.attr("action"))
        assertEquals(
            "/visits/7001?close=cancel$backQuery#cancel-title",
            windowDanger.selectFirst("[data-close-open=cancel]")?.attr("href"),
        )
        assertEquals("/visits/7001$query", windowDanger.selectFirst("[data-close-back]")?.attr("href"))
        doReturn(checkedIn().copy(checkedInAt = Date(VisitFixtures.NOW - 20 * 60_000))).whenever(visitClient).get(7001)
        val checkedIn = panel(render(get("/visits/7001").param("back", back)), "CHECKED_IN")!!
        assertEquals("/visits/7001/check-out$query", checkedIn.selectFirst("form[data-checkout-form]")?.attr("action"))

        doReturn(requested()).whenever(visitClient).get(7001)
        doReturn(LISTING.copy(agentId = 30)).whenever(listingClient).get(3012)
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(30L)
        val coBrokerage = render(get("/visits/7001").param("back", back))
        val profile = coBrokerage.select(".visit-contact__person")[1]
            .selectFirst(".visit-contact__name a")?.attr("href")!!
        assertTrue(profile.startsWith("/agent?id=30&back="), profile)
        assertEquals(
            "/visits/7001?back=/mandates/204%23matches-title",
            URLDecoder.decode(profile.substringAfter("back="), Charsets.UTF_8),
        )
    }

    @Test
    fun `AC7 - an invalid visit origin renders the home default`() {
        listOf(
            "https://evil.example/x",
            "javascript:alert(1)",
            "//evil",
            "/listings/501",
            "/mandates/abc",
        ).forEach { back ->
            val link = render(get("/visits/7001").param("back", back)).selectFirst("[data-back-link]")!!

            assertEquals("/#visits-title", link.attr("href"), back)
            assertEquals("← Accueil", link.text(), back)
            assertFalse(link.attr("href").contains("evil"), back)
            assertFalse(link.attr("href").contains("javascript"), back)
            assertFalse(link.text().contains("evil"), back)
            assertFalse(link.text().contains("javascript"), back)
        }
    }
}
