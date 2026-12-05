package com.wutsi.ndopify.npc.ui.offer

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateDocumentClient
import com.wutsi.ndopify.npc.client.ndopify.NdMatchClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.CUSTOMER
import com.wutsi.ndopify.npc.ui.match.MatchFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/offer/show.html` through [OfferController] with a real Thymeleaf engine. */
class OfferTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val matchClient = mock<NdMatchClient>()
    private val listingClient = mock<NdListingClient>()
    private val documentClient = mock<NdMandateDocumentClient>()
    private val customerClient = mock<NdCustomerClient>()
    private val offerClient = mock<NdOfferClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var mvc: MockMvc

    private val tenantEur = TenantFixtures.TENANT.copy(currencySymbol = "EUR", monetaryFormat = "#,###,##0 EUR")
    private val formatterEur = TenantFormatter(tenantEur)

    private val mandate = MatchFixtures.MANDATE
    private val offer = OfferFixtures.RENTAL_OFFER.copy(mandateId = 204, matchId = 9008, listingId = 3012)

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        OfferFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(mandate).whenever(mandateClient).get(204)
        doReturn(OfferFixtures.RENTAL).whenever(listingClient).get(3012)
        doReturn(CUSTOMER).whenever(customerClient).get(300)
        doReturn(offer).whenever(offerClient).get(8002)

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
                OfferController(
                    currentAgent,
                    mandateClient,
                    matchClient,
                    listingClient,
                    documentClient,
                    customerClient,
                    offerClient,
                    locationClient,
                    tenantContext,
                ),
            )
            .setControllerAdvice(SignedInAdvice(), HttpClientErrorHandler(mock()))
            .setViewResolvers(viewResolver)
            .build()
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    private fun render(request: AbstractMockHttpServletRequestBuilder<*>): Document =
        Jsoup.parse(mvc.perform(request).andReturn().response.contentAsString)

    private fun plain(element: org.jsoup.nodes.Element?): String? = element?.text()?.let { norm(it) }

    private fun norm(text: String): String = text.replace('\u00a0', ' ')

    @Test
    fun `the draft panel says it in one sentence and keeps only Modifier`() {
        val page = render(get("/offers/8002"))

        assertEquals("Offre n° OFF-2026-000042 — Ndopify Partner Central", page.title())
        assertEquals("Offre n° OFF-2026-000042", page.selectFirst("h1")?.text())
        assertEquals("Location", page.selectFirst(".offer-head .status-tag--type")?.text())
        assertEquals("Brouillon", page.selectFirst(".offer-head .status-tag--neutral")?.text())

        val meta = page.selectFirst(".offer-meta")!!
        assertTrue(meta.text().contains("Appartement · 2 chambres"))
        assertTrue(meta.text().contains("Bonapriso, Douala"))
        assertEquals("/listings/3012", meta.selectFirst("a")?.attr("href"))

        val panel = page.selectFirst("[data-offer-panel]")!!
        assertEquals("Brouillon", panel.selectFirst(".mandate-panel__title")?.text())
        assertEquals(listOf("Ce brouillon n'est pas encore parti chez votre client."), panel.select("p").map { plain(it) })
        assertEquals("/mandates/204/offers/8002/edit", panel.selectFirst("[data-offer-edit]")?.attr("href"))
        assertEquals(listOf("Modifier"), panel.select(".mandate-panel__actions .btn").map { it.text() })
        assertNull(panel.selectFirst(".btn--danger"))
        assertNull(panel.selectFirst("[data-offer-delete]"))
        assertEquals(TenantFixtures.FORMATTER.date(OfferFixtures.CREATED), plain(panel.selectFirst(".signature-list dd")))
        assertFalse(page.text().contains("Envoyer"))

        assertEquals(
            "/mandates/204#matches-title",
            page.selectFirst(".back-link a")?.attr("href"),
        )
    }

    @Test
    fun `the sheet shows the full terms and the announced documents' figures`() {
        val page = render(get("/offers/8002"))

        val sheet = page.selectFirst("[data-offer-sheet]")!!
        assertEquals("Conditions de l'offre", sheet.selectFirst("h2")?.text())
        val terms = sheet.select("dl.review .review__item").map { it.selectFirst(".review__term")?.text() }
        assertEquals(listOf("Votre client", "Loyer mensuel", "Avance", "Caution", "Durée du bail", "Commentaire"), terms)
        assertTrue(plain(sheet)!!.contains(norm(TenantFixtures.FORMATTER.money(235_000) + " / mois")))
        assertTrue(plain(sheet)!!.contains("Ray Sponsible"))
        assertEquals("Documents", sheet.selectFirst("h3")?.text())
        assertNull(sheet.selectFirst("h3 + .field__hint"))
        assertTrue(sheet.selectFirst("h3")!!.nextElementSibling()!!.hasAttr("data-offer-documents"))
        val document = sheet.selectFirst("[data-offer-documents] li")!!
        assertEquals("Bulletin de paie", document.selectFirst(".offer-documents__type")?.text())
        assertTrue(plain(document)!!.contains("Mois de paie : Octobre 2026"))
        assertTrue(plain(document)!!.contains("Salaire net"))
    }

    @Test
    fun `the sheet with no document`() {
        doReturn(offer.copy(documents = emptyList(), documentIds = emptyList())).whenever(offerClient).get(8002)

        val page = render(get("/offers/8002"))

        val sheet = page.selectFirst("[data-offer-sheet]")!!
        assertEquals("Documents", sheet.selectFirst("h3")?.text())
        val next = sheet.selectFirst("h3")!!.nextElementSibling()!!
        assertTrue(next.hasAttr("data-offer-no-documents"))
        assertEquals("Aucun document annoncé.", plain(next))
        assertNull(sheet.selectFirst("[data-offer-documents]"))
    }

    @Test
    fun `the danger zone is the last section, named by its action`() {
        val page = render(get("/offers/8002"))

        val zone = page.selectFirst("section[data-offer-danger]")!!
        assertTrue(zone.hasClass("home-section"))
        assertTrue(zone.hasClass("mandate-close"))
        assertEquals("delete-title", zone.attr("aria-labelledby"))
        assertEquals("Supprimer le brouillon", zone.selectFirst("h2#delete-title")?.text())
        assertEquals("Le brouillon et ses conditions seront supprimés, sans retour possible.", plain(zone.selectFirst("p")))
        val link = zone.selectFirst(".mandate-close__buttons a[data-offer-delete]")!!
        assertEquals("/offers/8002?delete=1#delete-title", link.attr("href"))
        assertEquals("Supprimer le brouillon", link.text())
        assertTrue(link.hasClass("btn--danger"))
        assertTrue(zone.previousElementSibling()!!.hasAttr("data-offer-sheet"))
        assertNull(zone.nextElementSibling())
        assertNull(zone.selectFirst("form"))
        assertEquals(1, page.select("#delete-title").size)
        assertEquals(1, page.select(".btn--danger").size)
    }

    @Test
    fun `the deletion confirmation opens in the danger zone and keeps the page`() {
        val page = render(get("/offers/8002").param("delete", "1"))

        val zone = page.selectFirst("section[data-offer-danger]")!!
        assertEquals("Supprimer le brouillon", zone.selectFirst("h2#delete-title")?.text())
        assertNull(zone.selectFirst("[data-offer-delete]"))
        assertNull(zone.selectFirst(".mandate-close__buttons"))
        val form = zone.selectFirst("form[data-offer-delete-form]")!!
        assertTrue(form.hasClass("mandate-close__form"))
        assertEquals("post", form.attr("method"))
        assertEquals("/offers/8002/delete", form.attr("action"))
        assertEquals("delete-title", form.attr("aria-labelledby"))
        assertEquals(
            "Le brouillon OFF-2026-000042 sera supprimé et le bien pourra recevoir une autre offre. Définitif.",
            plain(form.selectFirst("p")),
        )
        val back = form.selectFirst(".form__actions a.btn--outline")!!
        assertEquals("Retour", back.text())
        assertEquals("/offers/8002", back.attr("href"))
        val submit = form.selectFirst("button[type=submit]")!!
        assertEquals("Supprimer le brouillon", submit.text())
        assertTrue(submit.hasClass("btn--danger"))
        assertNotNull(page.selectFirst("[data-offer-panel] [data-offer-edit]"))
        assertNotNull(page.selectFirst("[data-offer-sheet]"))
        assertEquals(1, page.select("#delete-title").size)
        assertFalse(page.text().contains("Envoyer"))
    }

    @Test
    fun `an offer that can't be deleted has no danger zone, even with delete=1`() {
        doReturn(offer.copy(status = OfferStatus.UNKNOWN)).whenever(offerClient).get(8002)

        listOf(get("/offers/8002"), get("/offers/8002").param("delete", "1")).forEach { request ->
            val page = render(request)
            assertNull(page.selectFirst("[data-offer-danger]"))
            assertNull(page.selectFirst("form[data-offer-delete-form]"))
            assertTrue(page.select(".btn--danger").isEmpty())
            assertNotNull(page.selectFirst("[data-offer-sheet]"))
        }
    }

    @Test
    fun `the outcome flash words the saved and updated drafts`() {
        assertEquals(
            "Brouillon enregistré.",
            plain(render(get("/offers/8002").param("outcome", "created")).selectFirst("[data-offer-flash]")),
        )
        assertEquals(
            "Modifications enregistrées.",
            plain(render(get("/offers/8002").param("outcome", "updated")).selectFirst("[data-offer-flash]")),
        )
    }

    @Test
    fun `the amounts use the tenant's currency, never a hard-coded FCFA`() {
        doReturn(tenantEur).whenever(tenantContext).getTenant()
        doReturn(offer.copy(comment = null, documents = emptyList())).whenever(offerClient).get(8002)

        val page = render(get("/offers/8002"))

        assertTrue(plain(page)!!.contains(norm(formatterEur.money(235_000) + " / mois")))
        assertFalse(page.text().contains("FCFA"))
    }

    @Test
    fun `an unknown offer and another agent's offer have their own view`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).get(999L)
        val unknown = render(get("/offers/999"))
        assertEquals(
            "Cette offre n'existe pas, ou elle a été supprimée.",
            unknown.selectFirst("[data-offer-unknown] .alert__title")?.text(),
        )
        assertEquals("/", unknown.selectFirst("[data-offer-unknown] a")?.attr("href"))

        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).get(8002)
        val denied = render(get("/offers/8002"))
        assertEquals("Cette offre n'est pas disponible", denied.selectFirst("[data-offer-denied] .alert__title")?.text())
        assertTrue(plain(denied)!!.contains("Elle concerne le mandat d'un autre agent."))
    }
}
