package com.wutsi.ndopify.npc.ui.offer

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.ResourceAccessException
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import java.time.Clock
import java.time.ZoneOffset
import java.util.Date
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
    private val agentClient = mock<NdAgentClient>()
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
        doReturn(OfferFixtures.RENTAL.copy(agentId = OfferFixtures.OTHER_AGENT.id))
            .whenever(listingClient).get(3012)
        doReturn(CUSTOMER).whenever(customerClient).get(300)
        doReturn(offer).whenever(offerClient).get(8002)
        doReturn(OfferFixtures.OTHER_AGENT).whenever(agentClient).get(30)
        doReturn(AGENT).whenever(agentClient).get(20)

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
                    agentClient,
                    offerClient,
                    locationClient,
                    tenantContext,
                    Clock.fixed(OfferFixtures.NOW.toInstant(), ZoneOffset.UTC),
                    7,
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
    fun `AC1 - the sendable draft's panel is the yellow next action with Modifier and Envoyer au client`() {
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
        assertEquals("alert alert--warning offer-state", panel.className())
        assertEquals("Offre à envoyer", panel.selectFirst(".mandate-panel__title")?.text())
        assertEquals("svg", panel.selectFirst(".offer-state__icons")?.children()?.first()?.tagName())
        val deadline = TenantFixtures.FORMATTER.date(Date(OfferFixtures.NOW.time + 7 * 86_400_000L))
        assertEquals(
            listOf(
                norm("Ray Sponsible la recevra par e-mail, à signer avant le $deadline."),
                "Une fois envoyée, l'offre ne pourra plus être modifiée.",
            ),
            panel.select(".offer-state__body p").map { plain(it) },
        )
        val form = panel.selectFirst("form[data-offer-send-form]")!!
        assertEquals("post", form.attr("method"))
        assertEquals("/offers/8002/send", form.attr("action"))
        assertEquals("4", form.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        assertEquals(
            listOf("Modifier", "Envoyer au client"),
            form.select(".mandate-panel__actions .btn").map { it.text() },
        )
        assertEquals("/mandates/204/offers/8002/edit", form.selectFirst("[data-offer-edit]")?.attr("href"))
        val send = form.selectFirst("button[data-offer-send]")!!
        assertEquals("submit", send.attr("type"))
        assertTrue(send.hasClass("btn--primary"))
        assertNull(panel.selectFirst("a[data-offer-send]"))
        assertNull(panel.select(".alert").firstOrNull { it !== panel })
        assertNull(panel.selectFirst(".btn--danger"))
        assertEquals(TenantFixtures.FORMATTER.date(OfferFixtures.CREATED), plain(panel.selectFirst(".signature-list dd")))
        assertNull(page.selectFirst("[data-offer-signatures]"))

        assertEquals(
            "/mandates/204#matches-title",
            page.selectFirst(".back-link a")?.attr("href"),
        )
    }

    @Test
    fun `AC2 - the offer page's top back link reads Mandat`() {
        val page = render(get("/offers/8002"))
        val back = page.selectFirst("[data-back-link]")!!
        assertEquals("/mandates/204#matches-title", back.attr("href"))
        assertEquals("← Mandat", back.text())
    }

    @Test
    fun `AC6 - the offer page's lower Retour buttons keep their wording`() {
        assertEquals(
            "Retour",
            render(get("/offers/8002").param("delete", "1")).selectFirst(".form__actions a.btn--outline")?.text(),
        )
        otherListingAgent()
        withOffer(OfferFixtures.SIGNED_OFFER)
        assertEquals(
            "Retour",
            render(get("/offers/8002").param("forward", "1")).selectFirst(".form__actions a.btn--outline")?.text(),
        )
    }

    @Test
    fun `the sheet shows the full terms and the announced documents' figures`() {
        val page = render(get("/offers/8002"))

        val sheet = page.selectFirst("[data-offer-sheet]")!!
        assertEquals("Conditions de l'offre", sheet.selectFirst("h2")?.text())
        val terms = sheet.select("dl.review .review__item").map { it.selectFirst(".review__term")?.text() }
        assertEquals(listOf("Loyer mensuel", "Avance", "Caution", "Durée du bail", "Commentaire"), terms)
        assertTrue(plain(sheet)!!.contains(norm(TenantFixtures.FORMATTER.money(235_000) + " / mois")))
        assertTrue(plain(page.selectFirst("[data-offer-parties]"))!!.contains("Ray Sponsible"))
        val documentsSection = page.selectFirst("[data-offer-documents-section]")!!
        assertEquals("Documents", documentsSection.selectFirst("h2")?.text())
        assertNull(documentsSection.selectFirst("[data-offer-no-documents]"))
        val document = documentsSection.selectFirst("[data-offer-documents] li")!!
        assertEquals("Bulletin de paie", document.selectFirst(".offer-documents__type")?.text())
        assertTrue(plain(document)!!.contains("Mois de paie : Octobre 2026"))
        assertTrue(plain(document)!!.contains("Salaire net"))
    }

    @Test
    fun `the sheet with no document`() {
        doReturn(offer.copy(documents = emptyList(), documentIds = emptyList())).whenever(offerClient).get(8002)

        val page = render(get("/offers/8002"))

        val section = page.selectFirst("[data-offer-documents-section]")!!
        assertEquals("Documents", section.selectFirst("h2")?.text())
        assertEquals("Aucun document transmis.", plain(section.selectFirst("[data-offer-no-documents]")))
        assertNull(section.selectFirst("[data-offer-documents]"))
    }

    @Test
    fun `AC2 - the offer sheets and danger zones are sections in one section list`() {
        withOffer(OfferFixtures.SIGNED_OFFER)
        val page = render(get("/offers/8002"))
        val list = page.selectFirst("[data-offer-parties]")!!.parent()!!
        assertTrue(list.hasClass("section-list"))
        assertTrue(page.select(".home-section").isEmpty())
        assertEquals(
            listOf("Les parties", "Conditions de l'offre", "Documents", "L'annonce"),
            list.select("section.section.offer-sheet > h2").map { it.text() },
        )
    }

    @Test
    fun `AC5 - the empty documents state is a section-empty box`() {
        doReturn(offer.copy(documents = emptyList(), documentIds = emptyList())).whenever(offerClient).get(8002)

        val page = render(get("/offers/8002"))

        val section = page.selectFirst("[data-offer-documents-section]")!!
        val empty = section.selectFirst("[data-offer-no-documents]")!!
        assertTrue(empty.hasClass("section-empty"))
        assertEquals("Aucun document transmis.", plain(empty))
    }

    @Test
    fun `the offer page renders conditions, documents and the listing`() {
        val page = render(get("/offers/8002"))

        val sections = page.select("section.offer-sheet")
        assertEquals(
            listOf("Les parties", "Conditions de l'offre", "Documents", "L'annonce"),
            sections.map { it.selectFirst("h2")?.text() },
        )
        assertNotNull(sections[2].selectFirst("[data-offer-documents] li"))
        assertEquals("2 chambres", sections[3].selectFirst("[data-listing-facts] li")?.text())
        assertEquals("Loyer demandé", sections[3].selectFirst("dl.review--specs dt")?.text())
        assertEquals("/listings/3012", sections[3].selectFirst("a[data-offer-listing-link]")?.attr("href"))
    }

    @Test
    fun `a failed listing read keeps L'annonce and says it is unavailable`() {
        doThrow(ResourceAccessException("down")).whenever(listingClient).get(3012)

        val page = render(get("/offers/8002"))

        assertEquals(
            listOf("Les parties", "Conditions de l'offre", "Documents", "L'annonce"),
            page.select("section.offer-sheet h2").map { it.text() },
        )
        assertTrue(page.text().contains("Annonce n° 3012"))
        val listing = page.selectFirst("section[data-offer-listing]")!!
        assertEquals("L'annonce n'est pas disponible pour le moment.", plain(listing.selectFirst("[data-offer-listing-unavailable]")))
        assertNull(listing.selectFirst("a[data-offer-listing-link]"))
        assertNotNull(page.selectFirst("[data-offer-parties]"))
    }

    @Test
    fun `the danger zone is the last section, named by its action`() {
        val page = render(get("/offers/8002"))

        val zone = page.selectFirst("section[data-offer-danger]")!!
        assertTrue(zone.hasClass("section"))
        assertTrue(zone.hasClass("mandate-close"))
        assertEquals("section-list", zone.parent()?.className())
        assertEquals("delete-title", zone.attr("aria-labelledby"))
        assertEquals("Supprimer le brouillon", zone.selectFirst("h2#delete-title")?.text())
        assertEquals("Le brouillon et ses conditions seront supprimés, sans retour possible.", plain(zone.selectFirst("p")))
        val link = zone.selectFirst(".mandate-close__buttons a[data-offer-delete]")!!
        assertEquals("/offers/8002?delete=1#delete-title", link.attr("href"))
        assertEquals("Supprimer le brouillon", link.text())
        assertTrue(link.hasClass("btn--danger"))
        assertTrue(zone.previousElementSibling()!!.hasClass("offer-sheet"))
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
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first()?.tagName())
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        assertNull(form.selectFirst(".alert__title"))
        assertEquals("delete-title", form.attr("aria-labelledby"))
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--danger", form.selectFirst(".form__actions button[type=submit]")?.className())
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
        assertEquals("/offers/8002/send", page.selectFirst("form[data-offer-send-form]")?.attr("action"))
        assertNull(page.selectFirst("h3#send-title"))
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
        assertEquals("Offre introuvable", unknown.selectFirst("[data-offer-unknown] .alert__title")?.text())
        assertEquals("/", unknown.selectFirst("[data-offer-unknown] a")?.attr("href"))

        doThrow(HttpClientErrorException(HttpStatus.FORBIDDEN)).whenever(offerClient).get(8002)
        val denied = render(get("/offers/8002"))
        assertEquals("Cette offre n'est pas disponible", denied.selectFirst("[data-offer-denied] .alert__title")?.text())
        assertTrue(plain(denied)!!.contains("Elle concerne le mandat d'un autre agent."))
    }

    // #515: the send, the sent states and the withdrawal

    private fun withOffer(value: com.wutsi.ndopify.offer.dto.Offer) {
        doReturn(value.copy(mandateId = 204, matchId = 9008, listingId = 3012)).whenever(offerClient).get(8002)
    }

    private fun stubListingMandate(status: MandateStatus) {
        doReturn(mandate.copy(id = 301, mandateType = MandateType.LISTING, status = status))
            .whenever(mandateClient).get(301)
    }

    private fun dateTime(date: Date): String =
        norm("${TenantFixtures.FORMATTER.date(date)} à ${TenantFixtures.FORMATTER.time(date)}")

    private fun rows(element: org.jsoup.nodes.Element): List<Pair<String?, String?>> =
        element.select(".signature-list .review__item").map {
            plain(it.selectFirst(".review__term")) to plain(it.selectFirst(".review__value"))
        }

    @Test
    fun `AC2 - the draft sends in one step from its panel and lands on the awaiting page`() {
        val draft = render(get("/offers/8002"))

        assertFalse(draft.text().contains("Envoyer au client ?"))
        assertNull(draft.selectFirst("#send-title"))
        val form = draft.selectFirst("[data-offer-panel] form[data-offer-send-form]")!!
        assertEquals("post", form.attr("method"))
        assertEquals("/offers/8002/send", form.attr("action"))
        assertEquals("4", form.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        val submit = form.selectFirst("button[type=submit][data-offer-send]")!!
        assertEquals("Envoyer au client", submit.text())
        assertTrue(submit.hasClass("btn--primary"))

        withOffer(OfferFixtures.AWAITING_OFFER)
        val sent = render(get("/offers/8002").param("outcome", "sent"))
        val flash = sent.selectFirst("[data-offer-flash]")!!
        assertTrue(flash.hasClass("alert--success"))
        assertEquals("Offre envoyée à votre client.", plain(flash))
        assertEquals("Envoyée à votre client", sent.selectFirst("[data-offer-panel] h2")?.text())
    }

    @Test
    fun `AC3 - send=1 renders the same draft page as no parameter`() {
        val page = render(get("/offers/8002"))
        val withSend = render(get("/offers/8002").param("send", "1"))

        assertEquals(
            page.selectFirst("[data-offer-panel]")?.outerHtml(),
            withSend.selectFirst("[data-offer-panel]")?.outerHtml(),
        )
        assertEquals("alert alert--warning offer-state", withSend.selectFirst("[data-offer-panel]")?.className())
        assertEquals("/offers/8002/send", withSend.selectFirst("form[data-offer-send-form]")?.attr("action"))
        assertFalse(withSend.text().contains("Envoyer au client ?"))
        assertNotNull(withSend.selectFirst("a[data-offer-edit]"))
        assertNotNull(withSend.selectFirst("a[data-offer-delete]"))
    }

    @Test
    fun `an awaiting offer is frozen and can only be withdrawn`() {
        withOffer(OfferFixtures.AWAITING_OFFER)

        val page = render(get("/offers/8002"))

        val tag = page.selectFirst(".offer-head [data-offer-status]")!!
        assertEquals("Attente client", tag.text())
        assertTrue(tag.hasClass("status-tag--neutral"))
        val panel = page.selectFirst("[data-offer-panel]")!!
        assertEquals("Envoyée à votre client", panel.selectFirst("h2")?.text())
        assertEquals("Sandrine Eboa la signe ou la refuse depuis le lien reçu par e-mail.", plain(panel.selectFirst("p")))
        assertEquals(
            listOf(
                "Envoyée au client" to dateTime(OfferFixtures.SENT),
                "À signer avant le" to norm(TenantFixtures.FORMATTER.date(OfferFixtures.DEADLINE)),
            ),
            rows(panel),
        )
        assertNull(page.selectFirst("[data-offer-edit]"))
        assertNull(page.selectFirst("[data-offer-send]"))
        assertNull(page.selectFirst("[data-offer-delete]"))
        assertFalse(page.selectFirst("main")!!.text().contains("Modifier"))
        assertFalse(page.text().contains("Envoyer au client"))

        val zone = page.selectFirst("section[data-offer-danger]")!!
        assertTrue(zone.hasClass("section"))
        assertEquals("section-list", zone.parent()?.className())
        assertTrue(zone.previousElementSibling()!!.hasClass("offer-sheet"))
        assertEquals("withdraw-title", zone.attr("aria-labelledby"))
        assertEquals("Retirer l'offre", zone.selectFirst("h2#withdraw-title")?.text())
        assertEquals(
            "L'offre s'arrêtera ici, sans retour possible : d'autres conditions demanderont une nouvelle offre.",
            plain(zone.selectFirst("p")),
        )
        val link = zone.selectFirst("a[data-offer-withdraw]")!!
        assertEquals("/offers/8002?withdraw=1#withdraw-title", link.attr("href"))
        assertTrue(link.hasClass("btn--danger"))
        assertEquals(1, page.select(".btn--danger").size)
    }

    @Test
    fun `the withdrawal confirmation is a POST form in the danger zone`() {
        withOffer(OfferFixtures.AWAITING_OFFER)

        val page = render(get("/offers/8002").param("withdraw", "1"))

        val zone = page.selectFirst("section[data-offer-danger]")!!
        assertTrue(zone.hasClass("section"))
        assertEquals("section-list", zone.parent()?.className())
        assertEquals("Retirer l'offre", zone.selectFirst("h2#withdraw-title")?.text())
        assertNull(zone.selectFirst("a[data-offer-withdraw]"))
        val form = zone.selectFirst("form[data-offer-withdraw-form]")!!
        assertTrue(form.hasClass("mandate-close__form"))
        assertEquals("post", form.attr("method"))
        assertEquals("/offers/8002/withdraw", form.attr("action"))
        assertEquals("withdraw-title", form.attr("aria-labelledby"))
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first()?.tagName())
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        assertNull(form.selectFirst(".alert__title"))
        assertEquals("withdraw-title", form.attr("aria-labelledby"))
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--danger", form.selectFirst(".form__actions button[type=submit]")?.className())
        assertEquals(
            "Le lien de votre client ne permettra plus de la signer, et d'autres conditions demanderont une " +
                "nouvelle offre. Définitif.",
            plain(form.selectFirst("p")),
        )
        assertEquals("/offers/8002", form.selectFirst(".form__actions a.btn--outline")?.attr("href"))
        val submit = form.selectFirst("button[type=submit]")!!
        assertEquals("Retirer l'offre", submit.text())
        assertTrue(submit.hasClass("btn--danger"))
    }

    @Test
    fun `the parties list the seller, the seller's agent and the buyer, A omitted`() {
        withOffer(OfferFixtures.SIGNED_OFFER)

        val page = render(get("/offers/8002"))

        val parties = page.selectFirst("[data-offer-parties]")!!
        assertEquals("Les parties", parties.selectFirst("h2")?.text())
        assertEquals(
            listOf("Propriétaire", "Agent du propriétaire", "Locataire"),
            parties.select(".review__item").map { it.selectFirst(".review__term")?.text() },
        )
        assertTrue(plain(parties)!!.contains("Mme Ngo Bassong"))
        assertTrue(plain(parties)!!.contains("Marlyse Tchana"))
        assertTrue(plain(parties)!!.contains("Sandrine Eboa"))
        val whatsapp = parties.selectFirst("a.btn--secondary.btn--compact")!!
        assertEquals("WhatsApp", whatsapp.text())
        assertEquals("https://wa.me/237677123456", whatsapp.attr("href"))
        assertEquals("WhatsApp — Marlyse Tchana", whatsapp.attr("aria-label"))
        assertNull(parties.selectFirst(".agent-card"))
        // Les parties sits directly above Conditions de l'offre
        assertEquals(parties, page.selectFirst("[data-offer-sheet]")!!.previousElementSibling())
    }

    @Test
    fun `no Signature section on a signed offer, and the panel keeps its dates`() {
        withOffer(OfferFixtures.SIGNED_OFFER)

        val page = render(get("/offers/8002"))

        assertNull(page.selectFirst("[data-offer-signatures]"))
        assertFalse(page.text().contains("Hash"))
        val panel = page.selectFirst("[data-offer-panel]")!!
        assertEquals(listOf("Envoyée au client"), rows(panel).map { it.first })

        val form = render(get("/offers/8002").param("withdraw", "1")).selectFirst("form[data-offer-withdraw-form]")!!
        assertEquals(
            "La signature de votre client tombera avec l'offre, et d'autres conditions demanderont une nouvelle " +
                "offre. Définitif.",
            plain(form.selectFirst("p")),
        )
    }

    @Test
    fun `a refused offer is closed with the Precisions and a new offer`() {
        withOffer(OfferFixtures.REFUSED_OFFER)

        val page = render(get("/offers/8002"))

        val tag = page.selectFirst(".offer-head [data-offer-status]")!!
        assertEquals("Refusée par votre client", tag.text())
        assertTrue(tag.hasClass("status-tag--warning"))
        assertNull(page.selectFirst("[data-offer-panel]"))
        val closed = page.selectFirst("[data-offer-closed]")!!
        assertTrue(closed.hasClass("alert--warning"))
        assertEquals("Offre refusée par votre client", closed.selectFirst("h2.alert__title")?.text())
        assertEquals(
            "Elle est close : faites une nouvelle offre si votre client le souhaite.",
            plain(closed.selectFirst("h2 + p")),
        )
        val again = closed.selectFirst("a[data-offer-reoffer]")!!
        assertEquals("Faire une nouvelle offre", again.text())
        assertEquals("/mandates/204/offers/new?match=9008", again.attr("href"))
        assertTrue(again.hasClass("btn--primary"))
        assertEquals(
            listOf(
                "Envoyée au client" to dateTime(OfferFixtures.SENT),
                "Refusée le" to dateTime(OfferFixtures.DECIDED),
                "Précisions" to "« Le loyer dépasse mon budget, je peux aller jusqu'à 220 000 FCFA. »",
            ),
            rows(closed),
        )
        assertNull(page.selectFirst("[data-offer-danger]"))
        assertNotNull(page.selectFirst("[data-offer-sheet]"))
    }

    @Test
    fun `an expired offer says the buyer did not answer in time`() {
        withOffer(OfferFixtures.EXPIRED_OFFER)

        val page = render(get("/offers/8002"))

        assertEquals("Expirée", page.selectFirst(".offer-head [data-offer-status]")?.text())
        val closed = page.selectFirst("[data-offer-closed]")!!
        assertTrue(closed.hasClass("alert--warning"))
        assertEquals("Offre expirée", closed.selectFirst("h2.alert__title")?.text())
        assertEquals(
            "Votre client ne l'a pas signée à temps : faites une nouvelle offre si besoin.",
            plain(closed.selectFirst("h2 + p")),
        )
        assertEquals(
            listOf(
                "Envoyée au client" to dateTime(OfferFixtures.SENT),
                "Délai dépassé le" to norm(TenantFixtures.FORMATTER.date(OfferFixtures.DEADLINE)),
            ),
            rows(closed),
        )
        assertNotNull(closed.selectFirst("a[data-offer-reoffer]"))
        assertNull(page.selectFirst("[data-offer-danger]"))
    }

    @Test
    fun `the owner's expired offer says the owner did not answer, with his deadline`() {
        withOffer(
            OfferFixtures.EXPIRED_OFFER.copy(
                transmittedAt = OfferFixtures.DECIDED,
                ownerDeadline = OfferFixtures.DEADLINE,
            ),
        )

        val page = render(get("/offers/8002"))

        val closed = page.selectFirst("[data-offer-closed]")!!
        assertTrue(closed.hasClass("alert--warning"))
        assertEquals("Le propriétaire n'a pas répondu à temps.", plain(closed.selectFirst("h2 + p")))
        assertEquals(
            listOf(
                "Envoyée au client" to dateTime(OfferFixtures.SENT),
                "Transmise au propriétaire" to dateTime(OfferFixtures.DECIDED),
                "Délai dépassé le" to norm(TenantFixtures.FORMATTER.date(OfferFixtures.DEADLINE)),
            ),
            rows(closed),
        )
        assertNotNull(closed.selectFirst("a[data-offer-reoffer]"))
    }

    @Test
    fun `the owner's panel shows the answer deadline`() {
        withOffer(
            OfferFixtures.RENTAL_OFFER.copy(
                status = OfferStatus.WITH_OWNER,
                forwardedAt = OfferFixtures.DECIDED,
                transmittedAt = OfferFixtures.DECIDED,
                ownerDeadline = OfferFixtures.DEADLINE,
            ),
        )

        val page = render(get("/offers/8002"))

        val panel = page.selectFirst("[data-offer-panel]")!!
        assertEquals(
            listOf(
                "Transmise au propriétaire" to dateTime(OfferFixtures.DECIDED),
                "Réponse attendue avant" to norm(TenantFixtures.FORMATTER.date(OfferFixtures.DEADLINE)),
            ),
            rows(panel),
        )
    }

    @Test
    fun `a withdrawn offer says so with its date`() {
        withOffer(OfferFixtures.WITHDRAWN_OFFER)

        val page = render(get("/offers/8002"))

        val tag = page.selectFirst(".offer-head [data-offer-status]")!!
        assertEquals("Retirée", tag.text())
        assertTrue(tag.hasClass("status-tag--neutral"))
        val closed = page.selectFirst("[data-offer-closed]")!!
        assertTrue(closed.hasClass("alert--info"))
        assertEquals("Offre retirée", closed.selectFirst("h2.alert__title")?.text())
        assertEquals("Vous l'avez retirée : plus personne n'a à y répondre.", plain(closed.selectFirst("h2 + p")))
        assertEquals(
            listOf(
                "Envoyée au client" to dateTime(OfferFixtures.SENT),
                "Retirée le" to dateTime(OfferFixtures.WITHDRAWN),
            ),
            rows(closed),
        )
        assertNotNull(closed.selectFirst("a[data-offer-reoffer]"))
        assertNull(page.selectFirst("[data-offer-danger]"))
    }

    @Test
    fun `the send and withdrawal outcomes are worded as approved`() {
        assertEquals(
            "Offre envoyée à votre client.",
            plain(render(get("/offers/8002").param("outcome", "sent")).selectFirst("[data-offer-flash]")),
        )
        assertEquals(
            "Offre retirée.",
            plain(render(get("/offers/8002").param("outcome", "withdrawn")).selectFirst("[data-offer-flash]")),
        )

        val changed = render(get("/offers/8002").param("outcome", "send-changed")).selectFirst("[data-offer-flash]")!!
        assertTrue(changed.hasClass("alert--warning"))
        assertEquals("Offre non envoyée", plain(changed.selectFirst(".alert__title")))
        assertTrue(plain(changed)!!.contains("Le brouillon a changé entre-temps. Relisez-le, puis envoyez-le."))

        withOffer(OfferFixtures.AWAITING_OFFER)
        val already = render(get("/offers/8002").param("outcome", "already-sent")).selectFirst("[data-offer-flash]")!!
        assertEquals("Offre déjà envoyée", plain(already.selectFirst(".alert__title")))
        assertTrue(plain(already)!!.contains("Elle attend la signature de votre client."))
    }

    @Test
    fun `AC4 - a refused send says why and leaves only the deletion`() {
        mapOf(
            "send-unpublished" to Triple(
                "L'annonce n° 3012 n'est plus publiée. Voir les biens du mandat",
                "/mandates/204#matches-title",
                "L'annonce n'étant plus publiée, ce brouillon ne peut plus partir.",
            ),
            "send-match" to Triple(
                "Votre client n'a plus accepté ce bien. Voir les biens du mandat",
                "/mandates/204#matches-title",
                "Votre client n'ayant plus accepté ce bien, ce brouillon ne peut plus partir.",
            ),
            "send-mandate" to Triple(
                "Le mandat n° 204 n'est plus actif. Voir le mandat",
                "/mandates/204",
                "Le mandat n'étant plus actif, ce brouillon ne peut plus partir.",
            ),
        ).forEach { (outcome, expected) ->
            val page = render(get("/offers/8002").param("outcome", outcome))

            val flash = page.selectFirst("[data-offer-blocked]")!!
            assertTrue(flash.hasClass("alert--warning"), outcome)
            assertEquals("Offre non envoyée", plain(flash.selectFirst(".alert__title")), outcome)
            assertEquals(norm(expected.first), plain(flash.selectFirst(".alert__title + p")), outcome)
            assertEquals(expected.second, flash.selectFirst("a")?.attr("href"), outcome)
            val panel = page.selectFirst("[data-offer-panel]")!!
            assertEquals("mandate-panel", panel.className(), outcome)
            assertNull(panel.selectFirst("[data-offer-edit]"), outcome)
            assertNull(panel.selectFirst("[data-offer-send]"), outcome)
            assertNull(panel.selectFirst("form[data-offer-send-form]"), outcome)
            assertEquals(expected.third, plain(panel.selectFirst("p")), outcome)
            assertNull(panel.selectFirst(".mandate-panel__actions"), outcome)
            assertNotNull(page.selectFirst("a[data-offer-delete]"), outcome)
        }
    }

    @Test
    fun `AC4 - a non-agent reader of a draft sees the neutral panel with no send`() {
        doReturn(mandate.copy(agentId = 99)).whenever(mandateClient).get(204)

        val page = render(get("/offers/8002"))

        val panel = page.selectFirst("[data-offer-panel]")!!
        assertEquals("mandate-panel", panel.className())
        assertEquals("Brouillon", panel.selectFirst(".mandate-panel__title")?.text())
        assertEquals(
            listOf("Ce brouillon n'est pas encore parti chez votre client."),
            panel.select("p").map { plain(it) },
        )
        assertNull(panel.selectFirst("[data-offer-edit]"))
        assertNull(panel.selectFirst("[data-offer-send]"))
        assertNull(panel.selectFirst("form[data-offer-send-form]"))
        assertNull(page.selectFirst("[data-offer-danger]"))
        assertFalse(page.text().contains("Envoyer au client"))
    }

    @Test
    fun `a sent offer's sheet keeps the full amounts in the tenant's currency`() {
        doReturn(tenantEur).whenever(tenantContext).getTenant()
        withOffer(OfferFixtures.SIGNED_OFFER.copy(comment = null, documents = emptyList()))

        val page = render(get("/offers/8002"))

        assertTrue(plain(page.selectFirst("[data-offer-sheet]"))!!.contains(norm(formatterEur.money(235_000) + " / mois")))
        assertFalse(page.text().contains("FCFA"))
    }

    @Test
    fun `an admin reads a sent offer without any action`() {
        doReturn(mandate.copy(agentId = 99)).whenever(mandateClient).get(204)
        withOffer(OfferFixtures.SIGNED_OFFER)

        val page = render(get("/offers/8002").param("withdraw", "1"))

        assertNull(page.selectFirst("[data-offer-signatures]"))
        assertNull(page.selectFirst("[data-offer-danger]"))
        assertTrue(page.select(".btn--danger, .btn--primary, form[method=post]").none { it.closest("nav") == null })

        withOffer(OfferFixtures.REFUSED_OFFER)
        assertNull(render(get("/offers/8002")).selectFirst("a[data-offer-reoffer]"))
    }

    @Test
    fun `the owner's approval reads its name and date, with no Signature section`() {
        withOffer(OfferFixtures.OWNER_APPROVED_OFFER)

        val page = render(get("/offers/8002"))

        assertNull(page.selectFirst("[data-offer-signatures]"))
        assertFalse(page.text().contains("Hash"))
        val accepted = page.selectFirst("[data-offer-owner-approved]")!!
        assertTrue(plain(accepted)!!.contains("Rodrigue Essomba"))
        assertTrue(plain(accepted)!!.contains(dateTime(OfferFixtures.DECIDED)))
    }

    // #516: the handoff, the own-inventory transmission, the owner's answer and a competing closure.

    private val ownerApproved = com.wutsi.ndopify.offer.dto.OfferSignature(
        role = com.wutsi.ndopify.offer.dto.OfferSignatureRole.OWNER,
        decision = com.wutsi.ndopify.offer.dto.OfferSignatureDecision.SIGNED,
        legalName = "Rodrigue Essomba",
        decidedAt = OfferFixtures.DECIDED,
        signatureHash = OfferFixtures.HASH,
    )
    private val ownerRefused = com.wutsi.ndopify.offer.dto.OfferSignature(
        role = com.wutsi.ndopify.offer.dto.OfferSignatureRole.OWNER,
        decision = com.wutsi.ndopify.offer.dto.OfferSignatureDecision.REFUSED,
        legalName = "Rodrigue Essomba",
        decidedAt = OfferFixtures.DECIDED,
        reason = com.wutsi.ndopify.offer.dto.OfferRefusalReason.TERMS,
        comment = "Le propriétaire veut un bail de 2 ans minimum.",
    )

    private fun otherListingAgent() {
        doReturn(OfferFixtures.RENTAL.copy(agentId = 30)).whenever(listingClient).get(3012)
    }

    @Test
    fun `signed on A's side offers Envoyer a l'agent du bien, never Accepter`() {
        otherListingAgent()
        withOffer(OfferFixtures.SIGNED_OFFER)

        val page = render(get("/offers/8002"))
        val panel = page.selectFirst("[data-offer-panel]")!!

        assertEquals("Signée par votre client", panel.selectFirst("h2")?.text())
        val forward = panel.selectFirst("a[data-offer-forward]")!!
        assertEquals("Envoyer à l'agent du bien", forward.text())
        assertEquals("/offers/8002?forward=1#forward-title", forward.attr("href"))
        assertNull(panel.selectFirst("[data-offer-transmit]"))
        assertFalse(page.text().contains("Accepter"))
        assertFalse(page.text().contains("Transmettre au propriétaire"))
    }

    @Test
    fun `the forward confirmation is a POST form with the version`() {
        otherListingAgent()
        withOffer(OfferFixtures.SIGNED_OFFER)

        val form = render(get("/offers/8002").param("forward", "1")).selectFirst("form[data-offer-forward-form]")!!

        assertEquals("post", form.attr("method"))
        assertEquals("/offers/8002/forward", form.attr("action"))
        assertEquals("4", form.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        assertEquals(form, form.selectFirst("input[type=hidden][name=version]")?.parent())
        assertEquals("Envoyer à l'agent du bien", form.selectFirst("button[type=submit]")?.text())
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first()?.tagName())
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--primary", form.selectFirst(".form__actions button[type=submit]")?.className())
        assertEquals("forward-title", form.selectFirst(".alert__title")?.id())
        assertEquals(
            norm("L'agent du bien la transmettra au propriétaire, qui répond depuis le lien reçu par e-mail. Ses conditions ne pourront plus être modifiées."),
            plain(form.selectFirst(".alert__title")?.nextElementSibling()),
        )
    }

    @Test
    fun `the fallback names the failed check and offers Envoyer a l'agent du bien`() {
        withOffer(OfferFixtures.SIGNED_OFFER)
        doReturn(mandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(204)
        stubListingMandate(MandateStatus.APPROVED)

        val panel = render(get("/offers/8002")).selectFirst("[data-offer-panel]")!!

        assertTrue(
            plain(panel)!!.contains(
                "L'envoi automatique n'a pas eu lieu : le mandat de recherche n'est plus actif.",
            ),
        )
        assertEquals("/offers/8002?forward=1#forward-title", panel.selectFirst("a[data-offer-forward]")?.attr("href"))
        assertNull(panel.selectFirst("[data-offer-transmit]"))
    }

    @Test
    fun `a pre-existing signed offer whose checks pass reads the generic sentence`() {
        withOffer(OfferFixtures.SIGNED_OFFER)
        stubListingMandate(MandateStatus.APPROVED)

        val panel = render(get("/offers/8002")).selectFirst("[data-offer-panel]")!!

        assertTrue(plain(panel)!!.contains("L'envoi automatique n'a pas eu lieu."))
        assertFalse(plain(panel)!!.contains("n'est plus actif"))
    }

    @Test
    fun `a with-agent offer keeps Retirer l'offre in the danger zone`() {
        otherListingAgent()
        withOffer(OfferFixtures.SIGNED_OFFER.copy(status = OfferStatus.WITH_AGENT, forwardedAt = OfferFixtures.DECIDED))

        val page = render(get("/offers/8002"))

        val zone = page.selectFirst("section[data-offer-danger]")!!
        assertTrue(zone.hasClass("section"))
        assertEquals("section-list", zone.parent()?.className())
        assertEquals("Retirer l'offre", zone.selectFirst("h2#withdraw-title")?.text())
        assertEquals("/offers/8002?withdraw=1#withdraw-title", zone.selectFirst("a[data-offer-withdraw]")?.attr("href"))
        assertTrue(plain(page.selectFirst("[data-offer-panel]"))!!.contains("Vous pouvez encore la retirer"))

        val form = render(get("/offers/8002").param("withdraw", "1"))
            .selectFirst("form[data-offer-withdraw-form]")!!
        assertEquals(
            "L'agent du bien ne pourra plus la transmettre au propriétaire, et d'autres conditions demanderont une " +
                "nouvelle offre. Définitif.",
            plain(form.selectFirst("p")),
        )
    }

    @Test
    fun `a with-owner offer has no danger zone`() {
        otherListingAgent()
        withOffer(
            OfferFixtures.SIGNED_OFFER.copy(
                status = OfferStatus.WITH_OWNER,
                forwardedAt = OfferFixtures.DECIDED,
                transmittedAt = OfferFixtures.DECIDED,
            ),
        )

        assertNull(render(get("/offers/8002")).selectFirst("[data-offer-danger]"))
    }

    @Test
    fun `the owner's refusal names its reason and Precisions, with a new offer on A's side`() {
        otherListingAgent()
        withOffer(
            OfferFixtures.SIGNED_OFFER.copy(
                status = OfferStatus.OWNER_REFUSED,
                forwardedAt = OfferFixtures.DECIDED,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.DECIDED,
                signatures = listOf(OfferFixtures.SIGNATURE, ownerRefused),
            ),
        )

        val page = render(get("/offers/8002"))

        val tag = page.selectFirst(".offer-head [data-offer-status]")!!
        assertEquals("Refusée", tag.text())
        assertTrue(tag.hasClass("status-tag--warning"))
        val closed = page.selectFirst("[data-offer-owner-refused]")!!
        assertTrue(plain(closed)!!.contains("Refusée le"))
        assertTrue(plain(closed)!!.contains("Conditions"))
        assertTrue(plain(closed)!!.contains("« Le propriétaire veut un bail de 2 ans minimum. »"))
        assertEquals("/mandates/204/offers/new?match=9008", closed.selectFirst("a[data-offer-reoffer]")?.attr("href"))
    }

    @Test
    fun `the owner's acceptance reads Acceptee with no action`() {
        otherListingAgent()
        withOffer(
            OfferFixtures.SIGNED_OFFER.copy(
                status = OfferStatus.OWNER_APPROVED,
                forwardedAt = OfferFixtures.DECIDED,
                transmittedAt = OfferFixtures.DECIDED,
                signatures = listOf(OfferFixtures.SIGNATURE, ownerApproved),
            ),
        )

        val page = render(get("/offers/8002"))
        val tag = page.selectFirst(".offer-head [data-offer-status]")!!
        assertEquals("Acceptée", tag.text())
        assertTrue(tag.hasClass("status-tag--success"))
        val accepted = page.selectFirst("[data-offer-owner-approved]")!!
        assertTrue(plain(accepted)!!.contains("Rodrigue Essomba"))
        assertTrue(plain(accepted)!!.contains("Les deux mandats sont sous offre"))
        assertNull(accepted.selectFirst("a[data-offer-reoffer]"))
        assertNull(page.selectFirst("[data-offer-danger]"))
    }

    @Test
    fun `closed by the buyer's other acceptance keeps its parties and L'annonce, the terms being out`() {
        otherListingAgent()
        withOffer(
            OfferFixtures.SIGNED_OFFER.copy(
                status = OfferStatus.CLOSED_BY_ACCEPTANCE,
                closeReason = com.wutsi.ndopify.offer.dto.OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER,
                closedAt = OfferFixtures.DECIDED,
                forwardedAt = OfferFixtures.DECIDED,
                transmittedAt = OfferFixtures.DECIDED,
            ),
        )

        val page = render(get("/offers/8002"))

        val closed = page.selectFirst("[data-offer-closed-by-acceptance]")!!
        assertTrue(plain(closed)!!.contains("Votre client a accepté une autre offre"))
        assertNull(page.selectFirst("[data-offer-sheet]"))
        assertNotNull(page.selectFirst("[data-offer-parties]"))
        assertNotNull(page.selectFirst("section[data-offer-listing]"))
        assertNull(closed.selectFirst("a[data-offer-reoffer]"))
        assertFalse(page.text().contains("Accepter"))
    }

    @Test
    fun `no relay action on the own inventory, even with relay=1`() {
        withOffer(
            OfferFixtures.SIGNED_OFFER.copy(
                status = OfferStatus.WITH_OWNER,
                forwardedAt = OfferFixtures.DECIDED,
                transmittedAt = OfferFixtures.DECIDED,
            ),
        )

        val page = render(get("/offers/8002").param("relay", "1"))

        assertNull(page.selectFirst("[data-offer-relay]"))
        assertNull(page.selectFirst("form[data-offer-relay-form]"))
        assertFalse(page.text().contains("Mon client refuse"))
        assertFalse(page.text().contains("Accepter"))
    }

    // #520: A closes the accepted offer at its price.

    private fun accepted() {
        doReturn(mandate.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(204)
        withOffer(OfferFixtures.OWNER_APPROVED_OFFER)
    }

    private fun closeRows(element: org.jsoup.nodes.Element): List<Pair<String?, String?>> =
        element.select("dl.review .review__item").map {
            plain(it.selectFirst(".review__term")) to plain(it.selectFirst(".review__value"))
        }

    @Test
    fun `an accepted offer offers the close, and close=1 opens the server-rendered confirmation`() {
        accepted()

        val page = render(get("/offers/8002"))
        val zone = page.selectFirst("section[data-offer-close]")!!
        assertEquals("Fin de l'offre", zone.selectFirst("h2#close-title")?.text())
        val link = zone.selectFirst("a[data-offer-close-open]")!!
        assertEquals("Clôturer la location", link.text())
        assertEquals("/offers/8002?close=1#close-title", link.attr("href"))
        assertTrue(link.hasClass("btn--outline"))
        assertNull(zone.selectFirst("form"))
        assertNull(page.selectFirst("form[data-offer-close-form]"))

        val confirm = render(get("/offers/8002").param("close", "1")).selectFirst("section[data-offer-close]")!!
        assertNull(confirm.selectFirst("a[data-offer-close-open]"))
        val form = confirm.selectFirst("form[data-offer-close-form]")!!
        assertEquals("post", form.attr("method"))
        assertEquals("/offers/8002/close", form.attr("action"))
        assertEquals(form, form.selectFirst("input[type=hidden][name=version]")?.parent())
        assertEquals("close-title", form.attr("aria-labelledby"))
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first()?.tagName())
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        assertNull(form.selectFirst(".alert__title"))
        assertEquals("close-title", form.attr("aria-labelledby"))
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--primary", form.selectFirst(".form__actions button[type=submit]")?.className())
        assertEquals("4", form.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        val price = norm(TenantFixtures.FORMATTER.money(235_000) + " / mois")
        assertEquals(
            norm(
                "Clôturer la location ? Les deux mandats se fermeront au loyer de $price, l'annonce n° 3012 sera " +
                    "retirée du marché et ses visites en cours annulées.",
            ),
            plain(form.selectFirst("p")),
        )
        assertEquals(
            listOf("Offre" to "N° OFF-2026-000042", "Loyer de clôture" to price, "Annonce" to "N° 3012"),
            closeRows(form),
        )
        assertEquals("Le prix est celui de l'offre acceptée ; il n'est pas modifiable.", plain(form.selectFirst(".field__hint")))
        assertEquals("/offers/8002", form.selectFirst(".form__actions a.btn--outline")?.attr("href"))
        val submit = form.selectFirst("button[type=submit]")!!
        assertEquals("Confirmer la clôture", submit.text())
        assertTrue(submit.hasClass("btn--primary"))
        assertNotNull(page.selectFirst("[data-offer-sheet]"))
    }

    @Test
    fun `a closed accepted offer states only its closure date`() {
        doReturn(mandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(204)
        withOffer(OfferFixtures.CLOSED_OFFER)

        val page = render(get("/offers/8002"))

        val tag = page.selectFirst(".offer-head [data-offer-status]")!!
        assertEquals("Clôturée", tag.text())
        assertTrue(tag.hasClass("status-tag--success"))
        val closed = page.selectFirst("[data-offer-closed-deal]")!!
        assertTrue(closed.hasClass("alert--success"))
        assertEquals("Location conclue", closed.selectFirst("h2.alert__title")?.text())
        assertEquals(
            "Clôturée le ${TenantFixtures.FORMATTER.date(OfferFixtures.CLOSED)}.",
            plain(closed.selectFirst("h2 + p")),
        )
        assertNull(closed.selectFirst("dl"))
        val actions = closed.select(".mandate-panel__actions .btn")
        assertEquals(listOf("Voir le mandat fermé"), actions.map { it.text() })
        assertEquals("/mandates/204", actions.single().attr("href"))
        assertTrue(actions.single().hasClass("btn--outline"))
        assertNotNull(page.selectFirst("[data-offer-sheet]"))
        assertNull(page.selectFirst("[data-offer-signatures]"))
        assertNull(page.selectFirst("[data-offer-close]"))
        assertNull(page.selectFirst("[data-offer-danger]"))
        assertNull(page.selectFirst("form[data-offer-close-form]"))
    }

    @Test
    fun `a closed accepted sale offer reads Vente conclue`() {
        doReturn(mandate.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(204)
        withOffer(
            OfferFixtures.SALE_OFFER.copy(
                status = OfferStatus.OWNER_APPROVED,
                signatures = listOf(OfferFixtures.SIGNATURE, OfferFixtures.OWNER_SIGNATURE),
                closedAt = OfferFixtures.CLOSED,
            ),
        )

        val page = render(get("/offers/8002"))

        assertEquals("Vente", page.selectFirst(".offer-head .status-tag--type")?.text())
        val closed = page.selectFirst("[data-offer-closed-deal]")!!
        assertEquals("Vente conclue", closed.selectFirst("h2.alert__title")?.text())
        assertEquals(
            "Clôturée le ${TenantFixtures.FORMATTER.date(OfferFixtures.CLOSED)}.",
            plain(closed.selectFirst("h2 + p")),
        )
    }

    @Test
    fun `the close outcomes are worded, with their links`() {
        accepted()

        assertEquals(
            "Location clôturée.",
            plain(render(get("/offers/8002").param("outcome", "closed")).selectFirst("[data-offer-flash]")),
        )

        val changed = render(get("/offers/8002").param("outcome", "close-changed")).selectFirst("[data-offer-flash]")!!
        assertTrue(changed.hasClass("alert--warning"))
        assertEquals("Clôture non enregistrée", plain(changed.selectFirst(".alert__title")))
        assertTrue(plain(changed)!!.contains("L'offre a changé entre-temps. Vérifiez ses conditions, puis confirmez de nouveau."))

        val notAccepted = render(get("/offers/8002").param("outcome", "close-not-accepted"))
            .selectFirst("[data-offer-flash]")!!
        assertEquals("Clôture impossible", plain(notAccepted.selectFirst(".alert__title")))
        assertTrue(plain(notAccepted)!!.contains("L'offre n'est plus acceptée : elle ne peut pas être clôturée."))
        assertEquals("/mandates/204", notAccepted.selectFirst("a")?.attr("href"))

        val notUnderOffer = render(get("/offers/8002").param("outcome", "close-not-under-offer"))
            .selectFirst("[data-offer-flash]")!!
        assertEquals("Clôture impossible", plain(notUnderOffer.selectFirst(".alert__title")))
        assertTrue(plain(notUnderOffer)!!.contains("Un des deux mandats n'est plus sous offre."))
        assertEquals("/mandates/204", notUnderOffer.selectFirst("a")?.attr("href"))
    }

    // #519: A declares the accepted deal sans suite.

    @Test
    fun `an accepted offer offers the fall-through, and fall-through=1 opens the server-rendered confirmation`() {
        accepted()
        doReturn(OfferFixtures.RENTAL.copy(agentId = 9999)).whenever(listingClient).get(3012)

        val zone = render(get("/offers/8002")).selectFirst("section[data-offer-close]")!!
        assertEquals("Fin de l'offre", zone.selectFirst("h2#close-title")?.text())
        val link = zone.selectFirst("a[data-offer-fall-through-open]")!!
        assertEquals("Déclarer Sans suite", norm(link.text()))
        assertEquals("/offers/8002?fall-through=1#fall-through-title", link.attr("href"))
        assertTrue(link.hasClass("btn--danger"))
        assertNull(zone.selectFirst("form[data-offer-fall-through-form]"))

        val confirm = render(get("/offers/8002").param("fall-through", "1"))
            .selectFirst("form[data-offer-fall-through-form]")!!
        assertEquals("post", confirm.attr("method"))
        assertEquals("/offers/8002/fall-through", confirm.attr("action"))
        assertEquals("fall-through-title", confirm.attr("aria-labelledby"))
        assertTrue(confirm.hasClass("alert"))
        assertTrue(confirm.hasClass("alert--warning"))
        assertEquals("svg", confirm.children().first()?.tagName())
        assertNull(confirm.select(".alert--warning, .alert--info").firstOrNull { it !== confirm })
        assertEquals("fall-through-title", confirm.selectFirst(".alert__title")?.id())
        assertEquals("btn btn--outline", confirm.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--danger", confirm.selectFirst(".form__actions button[type=submit]")?.className())
        assertEquals("4", confirm.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        assertEquals(
            listOf("FINANCING_DECLINED", "BUYER_WITHDRAWS", "PROPERTY_UNAVAILABLE", "OTHER"),
            confirm.select("input[type=radio][name=reason]").map { it.attr("value") },
        )
        assertEquals("1000", confirm.selectFirst("textarea[name=comment]")?.attr("maxlength"))
        assertEquals("/offers/8002", confirm.selectFirst(".form__actions a.btn--outline")?.attr("href"))
        val submit = confirm.selectFirst("button[type=submit]")!!
        assertEquals("Déclarer Sans suite", norm(submit.text()))
        assertTrue(submit.hasClass("btn--danger"))
    }

    @Test
    fun `a refused declaration keeps the answers and shows the errors`() {
        accepted()
        doReturn(OfferFixtures.RENTAL.copy(agentId = 9999)).whenever(listingClient).get(3012)

        val page = render(
            post("/offers/8002/fall-through")
                .param("version", "4")
                .param("reason", "")
                .param("comment", "Le client hésite."),
        )

        val summary = page.selectFirst("form[data-offer-fall-through-form] .alert--error")!!
        val form = page.selectFirst("form[data-offer-fall-through-form]")!!
        assertEquals("alert alert--error", form.selectFirst(".alert--error")?.className())
        assertEquals(form.selectFirst(".alert--error"), form.selectFirst("div")?.children()?.first())
        assertEquals("Corrigez ces champs", plain(summary.selectFirst(".alert__title")))
        assertEquals("#fall-through-reason", summary.selectFirst("a")?.attr("href"))
        assertEquals("true", page.selectFirst("#fall-through-reason")?.attr("aria-invalid"))
        assertEquals(
            "Indiquez la raison de la fin de l'offre.",
            plain(page.selectFirst("#fall-through-reason-error")),
        )
        assertEquals("Le client hésite.", page.selectFirst("textarea[name=comment]")?.text())
    }

    @Test
    fun `a fallen-through accepted offer reads Sans suite with its reason and Precisions and offers a new offer`() {
        withOffer(OfferFixtures.FALLEN_THROUGH_OFFER)
        doReturn(OfferFixtures.RENTAL.copy(agentId = 9999)).whenever(listingClient).get(3012)

        val page = render(get("/offers/8002"))

        val tag = page.selectFirst(".offer-head [data-offer-status]")!!
        assertEquals("Annulée", tag.text())
        assertTrue(tag.hasClass("status-tag--error"))
        val alert = page.selectFirst("[data-offer-sans-suite]")!!
        assertTrue(alert.hasClass("alert--error"))
        assertEquals("Sans suite", alert.selectFirst("h2.alert__title")?.text())
        assertTrue(plain(alert)!!.contains("Les deux mandats sont de nouveau actifs et l'annonce accepte les offres."))
        assertEquals(
            listOf(
                "Déclarée le" to dateTime(OfferFixtures.CLOSED),
                "Motif" to "Le bien n'est plus disponible",
                "Précisions" to "« Le bien a été vendu »",
            ),
            rows(alert),
        )
        val reoffer = alert.selectFirst("a[data-offer-reoffer]")!!
        assertEquals("/mandates/204/offers/new?match=9008", reoffer.attr("href"))
        assertNull(page.selectFirst("[data-offer-close]"))
        assertNull(page.selectFirst("[data-offer-danger]"))
    }

    @Test
    fun `the sans-suite outcome is worded`() {
        accepted()

        val flash = render(get("/offers/8002").param("outcome", "sans-suite")).selectFirst("[data-offer-flash]")!!

        assertTrue(flash.hasClass("alert--success"))
        assertTrue(plain(flash)!!.contains("Sans suite enregistré."))
    }

    // #765: the offer page returns to its origin and keeps it while acting

    @Test
    fun `AC2 - the offer page's top back link returns to its origin`() {
        val home = render(get("/offers/8002").param("back", "/#home-offers-title"))
            .selectFirst("[data-back-link]")!!
        assertEquals("/#home-offers-title", home.attr("href"))
        assertEquals("← Accueil", home.text())

        val mandate = render(get("/offers/8002").param("back", "/mandates/204#matches-title"))
            .selectFirst("[data-back-link]")!!
        assertEquals("/mandates/204#matches-title", mandate.attr("href"))
        assertEquals("← Mandat", mandate.text())
    }

    @Test
    fun `AC5 - the offer page's confirmations, links and forms keep the origin`() {
        val back = "/#home-offers-title"
        val query = "back=/%23home-offers-title"

        val draft = render(get("/offers/8002").param("back", back))
        assertEquals(back, draft.selectFirst("[data-back-link]")?.attr("href"))
        assertEquals("← Accueil", draft.selectFirst("[data-back-link]")?.text())
        val sendForm = draft.selectFirst("form[data-offer-send-form]")!!
        assertEquals("/offers/8002/send?$query", sendForm.attr("action"))
        assertNull(sendForm.selectFirst(".form__actions a.btn--outline"))
        assertEquals(
            "/offers/8002?delete=1&$query#delete-title",
            draft.selectFirst("[data-offer-delete]")?.attr("href"),
        )

        val deleting = render(get("/offers/8002").param("delete", "1").param("back", back))
        val deleteForm = deleting.selectFirst("form[data-offer-delete-form]")!!
        assertEquals("/offers/8002/delete?$query", deleteForm.attr("action"))
        assertEquals("/offers/8002?$query", deleteForm.selectFirst(".form__actions a.btn--outline")?.attr("href"))

        otherListingAgent()
        withOffer(OfferFixtures.SIGNED_OFFER)
        val signed = render(get("/offers/8002").param("back", back))
        assertEquals(
            "/offers/8002?forward=1&$query#forward-title",
            signed.selectFirst("[data-offer-forward]")?.attr("href"),
        )
        val forwardForm = render(get("/offers/8002").param("forward", "1").param("back", back))
            .selectFirst("form[data-offer-forward-form]")!!
        assertEquals("/offers/8002/forward?$query", forwardForm.attr("action"))
        assertEquals("/offers/8002?$query", forwardForm.selectFirst(".form__actions a.btn--outline")?.attr("href"))

        withOffer(OfferFixtures.AWAITING_OFFER)
        val awaiting = render(get("/offers/8002").param("back", back))
        assertEquals(
            "/offers/8002?withdraw=1&$query#withdraw-title",
            awaiting.selectFirst("[data-offer-withdraw]")?.attr("href"),
        )
        val withdrawForm = render(get("/offers/8002").param("withdraw", "1").param("back", back))
            .selectFirst("form[data-offer-withdraw-form]")!!
        assertEquals("/offers/8002/withdraw?$query", withdrawForm.attr("action"))
        assertEquals("/offers/8002?$query", withdrawForm.selectFirst(".form__actions a.btn--outline")?.attr("href"))

        accepted()
        doReturn(OfferFixtures.RENTAL.copy(agentId = 9999)).whenever(listingClient).get(3012)
        val acceptedPage = render(get("/offers/8002").param("back", back))
        assertEquals(
            "/offers/8002?close=1&$query#close-title",
            acceptedPage.selectFirst("[data-offer-close-open]")?.attr("href"),
        )
        assertEquals(
            "/offers/8002?fall-through=1&$query#fall-through-title",
            acceptedPage.selectFirst("[data-offer-fall-through-open]")?.attr("href"),
        )
        val closeForm = render(get("/offers/8002").param("close", "1").param("back", back))
            .selectFirst("form[data-offer-close-form]")!!
        assertEquals("/offers/8002/close?$query", closeForm.attr("action"))
        assertEquals("/offers/8002?$query", closeForm.selectFirst(".form__actions a.btn--outline")?.attr("href"))
        val fallThroughForm = render(get("/offers/8002").param("fall-through", "1").param("back", back))
            .selectFirst("form[data-offer-fall-through-form]")!!
        assertEquals("/offers/8002/fall-through?$query", fallThroughForm.attr("action"))
        assertEquals(
            "/offers/8002?$query",
            fallThroughForm.selectFirst(".form__actions a.btn--outline")?.attr("href"),
        )
    }

    @Test
    fun `AC4 - the Offer page keeps the Listing Proposal card origin on its links`() {
        val back = "/mandates/203#proposal-2061-title"
        val query = "back=/mandates/203%23proposal-2061-title"

        val draft = render(get("/offers/8002").param("back", back))
        assertEquals(back, draft.selectFirst("[data-back-link]")?.attr("href"))
        assertEquals(
            "/mandates/204/offers/8002/edit?$query",
            draft.selectFirst("a[href^=/mandates/204/offers/8002/edit]")?.attr("href"),
        )
        val deleteForm = render(get("/offers/8002").param("delete", "1").param("back", back))
            .selectFirst("form[data-offer-delete-form]")!!
        assertEquals("/offers/8002/delete?$query", deleteForm.attr("action"))
        val outcome = render(get("/offers/8002").param("outcome", "close-not-accepted").param("back", back))
        assertEquals(back, outcome.selectFirst("[data-offer-flash] a")?.attr("href"))
        val blocked = render(get("/offers/8002").param("outcome", "send-unpublished").param("back", back))
        assertEquals(back, blocked.selectFirst("[data-offer-blocked] a")?.attr("href"))

        withOffer(OfferFixtures.REFUSED_OFFER)
        val refused = render(get("/offers/8002").param("back", back))
        assertEquals(back, refused.selectFirst("[data-back-link]")?.attr("href"))
        assertEquals(
            "/mandates/204/offers/new?match=9008&$query",
            refused.selectFirst("[data-offer-reoffer]")?.attr("href"),
        )

        doReturn(OfferFixtures.RENTAL.copy(agentId = AGENT.id)).whenever(listingClient).get(3012)
        doReturn(
            MatchFixtures.MANDATE.copy(
                id = 301,
                agentId = 30,
                mandateType = MandateType.LISTING,
                status = MandateStatus.APPROVED,
            ),
        ).whenever(mandateClient).get(301)
        withOffer(
            OfferFixtures.SIGNED_OFFER.copy(status = OfferStatus.WITH_AGENT, forwardedAt = OfferFixtures.DECIDED),
        )
        val received = render(get("/offers/8002").param("back", back))
        assertEquals(
            "/offers/8002/transmit?$query",
            received.selectFirst("[data-offer-listing-side] form[action*=transmit]")?.attr("action"),
        )
    }

    @Test
    fun `AC5 - the same Agent on both sides gets the Cote annonce block and posts the transmit from this page`() {
        doReturn(OfferFixtures.RENTAL.copy(agentId = AGENT.id)).whenever(listingClient).get(3012)
        doReturn(
            MatchFixtures.MANDATE.copy(
                id = 301,
                agentId = 30,
                mandateType = MandateType.LISTING,
                status = MandateStatus.APPROVED,
            ),
        ).whenever(mandateClient).get(301)
        doReturn(OfferFixtures.RENTAL_OFFER.copy(status = OfferStatus.WITH_AGENT, mandateId = 204))
            .whenever(offerClient).get(8002)

        val page = render(get("/offers/8002"))

        val block = page.selectFirst("[data-offer-listing-side]")!!
        assertEquals("Côté annonce", block.selectFirst("h2")?.text())
        val form = block.selectFirst("form[action*=transmit]")!!
        assertEquals("/offers/8002/transmit", form.attr("action"))
        assertEquals("Transmettre au propriétaire", form.selectFirst("button")?.text())
        assertEquals("← Suivi des correspondances", page.selectFirst("[data-back-link]")?.text())
        assertNull(page.selectFirst("[data-offer-received]"))
        assertFalse(page.text().contains("Ouvrir l'offre reçue"))
    }

    @Test
    fun `AC4 - the same Agent's Cote annonce block is absent when the listing mandate is ended`() {
        doReturn(OfferFixtures.RENTAL.copy(agentId = AGENT.id)).whenever(listingClient).get(3012)
        doReturn(
            MatchFixtures.MANDATE.copy(
                id = 301,
                agentId = 30,
                mandateType = MandateType.LISTING,
                status = MandateStatus.CLOSED,
            ),
        ).whenever(mandateClient).get(301)
        doReturn(OfferFixtures.RENTAL_OFFER.copy(status = OfferStatus.WITH_AGENT, mandateId = 204))
            .whenever(offerClient).get(8002)

        val page = render(get("/offers/8002"))

        assertNull(page.selectFirst("[data-offer-listing-side]"))
        assertNotNull(page.selectFirst("[data-offer-panel]"))
        assertNotNull(page.selectFirst("[data-offer-danger]"))
    }

    @Test
    fun `AC6 - an Admin reads the Buyer's Agent's wording with no action`() {
        doReturn(mandate.copy(agentId = 99)).whenever(mandateClient).get(204)

        val page = render(get("/offers/8002"))

        assertNull(page.selectFirst("form[action*=delete]"))
        assertNull(page.selectFirst("form[action*=send]"))
        assertNull(page.selectFirst("[data-offer-listing-side]"))
        assertEquals("← Mandat", page.selectFirst("[data-back-link]")?.text())
    }

    @Test
    fun `AC4 - a failed Offer read shows the unavailable view`() {
        doThrow(ResourceAccessException("down")).whenever(offerClient).get(8002)

        val page = render(get("/offers/8002"))

        assertEquals("Offre indisponible", page.selectFirst("h1")?.text())
        assertNotNull(page.selectFirst("[data-offer-unavailable]"))
    }

    @Test
    fun `AC5 - a fall-through validation re-render keeps the origin`() {
        accepted()
        doReturn(OfferFixtures.RENTAL.copy(agentId = 9999)).whenever(listingClient).get(3012)

        val page = render(
            post("/offers/8002/fall-through")
                .param("version", "4")
                .param("reason", "")
                .param("comment", "Le client hésite.")
                .param("back", "/#home-offers-title"),
        )

        assertEquals("/#home-offers-title", page.selectFirst("[data-back-link]")?.attr("href"))
        assertEquals("← Accueil", page.selectFirst("[data-back-link]")?.text())
        assertEquals(
            "/offers/8002/fall-through?back=/%23home-offers-title",
            page.selectFirst("form[data-offer-fall-through-form]")?.attr("action"),
        )
        assertEquals(
            "/offers/8002?back=/%23home-offers-title",
            page.selectFirst("form[data-offer-fall-through-form] .form__actions a.btn--outline")?.attr("href"),
        )
    }

    @Test
    fun `AC7 - an invalid offer origin renders the mandate default`() {
        listOf(
            "https://evil.example/x",
            "javascript:alert(1)",
            "//evil",
            "/listings/501",
            "/mandates/abc",
        ).forEach { back ->
            val link = render(get("/offers/8002").param("back", back)).selectFirst("[data-back-link]")!!

            assertEquals("/mandates/204#matches-title", link.attr("href"), back)
            assertEquals("← Mandat", link.text(), back)
            assertFalse(link.attr("href").contains("evil"), back)
            assertFalse(link.attr("href").contains("javascript"), back)
        }
    }

    // #920: the agent sends the waiting customer the offer's e-mail again.

    @Test
    fun `AC1 - an awaiting offer offers Renvoyer l'e-mail as a POST form`() {
        withOffer(OfferFixtures.AWAITING_OFFER)

        val page = render(get("/offers/8002"))
        val form = page.selectFirst("[data-offer-panel] form[data-offer-resend-form]")!!
        assertEquals("post", form.attr("method"))
        assertEquals("/offers/8002/resend-email", form.attr("action"))
        val button = form.selectFirst("button[data-offer-resend]")!!
        assertEquals("Renvoyer l'e-mail", button.text())
        assertTrue(button.hasClass("btn--outline"))
        assertEquals("submit", button.attr("type"))

        val withBack = render(get("/offers/8002").param("back", "/#home-offers-title"))
        assertEquals(
            "/offers/8002/resend-email?back=/%23home-offers-title",
            withBack.selectFirst("form[data-offer-resend-form]")?.attr("action"),
        )
    }

    @Test
    fun `AC3 - no resend action in the other states, past the deadline or for an admin`() {
        listOf(
            OfferFixtures.RENTAL_OFFER,
            OfferFixtures.SIGNED_OFFER,
            OfferFixtures.AWAITING_OFFER.copy(status = OfferStatus.WITH_OWNER),
            OfferFixtures.AWAITING_OFFER.copy(deadline = Date(OfferFixtures.NOW.time - 1)),
            OfferFixtures.EXPIRED_OFFER,
            OfferFixtures.WITHDRAWN_OFFER,
        ).forEach { offer ->
            withOffer(offer)
            val page = render(get("/offers/8002"))
            assertNull(page.selectFirst("form[data-offer-resend-form]"), offer.status.name)
            assertNull(page.selectFirst("button[data-offer-resend]"), offer.status.name)
        }

        withOffer(OfferFixtures.AWAITING_OFFER)
        doReturn(mandate.copy(agentId = 99)).whenever(mandateClient).get(204)
        val admin = render(get("/offers/8002"))
        assertNull(admin.selectFirst("form[data-offer-resend-form]"))
        assertNull(admin.selectFirst("button[data-offer-resend]"))
    }

    @Test
    fun `AC1 - AC4 - the resend outcomes are worded as approved`() {
        withOffer(OfferFixtures.AWAITING_OFFER)

        val resent = render(get("/offers/8002").param("outcome", "resent")).selectFirst("[data-offer-flash]")!!
        assertTrue(resent.hasClass("alert--success"))
        assertEquals("status", resent.attr("role"))
        assertNull(resent.selectFirst(".alert__title"))
        assertEquals("Un e-mail a été renvoyé au client.", plain(resent))

        val throttled = render(get("/offers/8002").param("outcome", "rate-limited")).selectFirst("[data-offer-flash]")!!
        assertTrue(throttled.hasClass("alert--warning"))
        assertEquals("status", throttled.attr("role"))
        assertNull(throttled.selectFirst(".alert__title"))
        assertEquals(
            "Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes.",
            plain(throttled),
        )
    }
}
