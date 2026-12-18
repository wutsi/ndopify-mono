package com.wutsi.ndopify.npc.ui.listing

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.ImageVariant
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingSectionStatus
import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdMatchClient
import com.wutsi.ndopify.npc.service.TenantFixtures.TENANT
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.COMPLETE
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.IMAGES
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.LISTING
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.SENT
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.web.core.service.TenantContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyLong
import org.springframework.http.HttpStatus
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/listing.html` through [ListingController] with a real Thymeleaf engine. */
class ListingTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val listingClient = mock<NdListingClient>()
    private val mandateClient = mock<NdMandateClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private val matchClient = mock<NdMatchClient>()
    private val agentClient = mock<NdAgentClient>()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(LISTING).whenever(listingClient).get(501)
        doReturn(IMAGES).whenever(listingClient).images(501)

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
                ListingController(
                    currentAgent,
                    listingClient,
                    mandateClient,
                    locationClient,
                    tenantContext,
                    matchClient,
                    agentClient,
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

    private fun render(
        listing: Listing? = null,
        outcome: String? = null,
        match: String? = null,
        back: String? = null,
    ): Document {
        listing?.let { doReturn(it).whenever(listingClient).get(501) }
        val request = get("/listings/501")
        outcome?.let { request.flashAttr(ListingController.OUTCOME, it) }
        match?.let { request.param("match", it) }
        back?.let { request.param("back", it) }
        return Jsoup.parse(mvc.perform(request).andReturn().response.contentAsString)
    }

    @Test
    fun draft() {
        val page = render()

        assertEquals("Annonce · Appartement, Bonapriso — Ndopify Partner Central", page.title())
        assertEquals("Annonce · Appartement, Bonapriso", page.selectFirst("h1")?.text())
        assertEquals("status-tag status-tag--info", page.selectFirst(".mandate-intro .status-tag")?.className())
        assertEquals("Brouillon", page.selectFirst(".mandate-intro .status-tag")?.text())
        assertEquals("Mandat n° 203 · créée le 20 oct. 2026", page.selectFirst(".mandate__meta")?.text())
        assertEquals("/mandates/203", page.selectFirst(".back-link a")?.attr("href"))
        assertEquals("← Mandat", page.selectFirst(".back-link a")?.text())
        assertNotNull(page.selectFirst("nav.user-menu"))
        assertNull(page.selectFirst("[data-listing-locked]"))
        assertNull(page.selectFirst("[data-listing-flash]"))
        assertEquals(listOf("DRAFT"), page.select("[data-listing-panel]").map { it.attr("data-listing-panel") })
        assertEquals("listing", page.body().attr("data-page"))
        assertNotNull(page.selectFirst("script[src=/assets/dist/app.min.js]"))
        assertNull(page.selectFirst("[data-listing-stats]"))
        assertNull(page.selectFirst("[data-listing-share]"))
    }

    @Test
    fun checklist() {
        val page = render()

        assertEquals("1 sections sur 6 vérifiées", page.selectFirst("[data-checklist-progress]")?.text())
        val rows = page.select("[data-checklist] > li")
        assertEquals(7, rows.size)
        assertEquals(
            listOf("location", "gps", "property", "amenities", "terms", "photos", "remarks").map { "/listings/501/$it" },
            rows.map { it.selectFirst("a.checklist__row")?.attr("href") },
        )
        val location = rows[0]
        assertEquals("Emplacement", location.selectFirst("[data-section-title]")?.text())
        assertEquals("Vérifié", location.selectFirst("[data-section-state]")?.text())
        assertEquals("status-tag status-tag--success", location.selectFirst("[data-section-state]")?.className())
        assertEquals("Bonapriso · Derrière l'école publique", location.selectFirst("[data-section-summary]")?.text())
        assertEquals("À compléter", rows[5].selectFirst("[data-section-state]")?.text())
    }

    @Test
    fun `a building sale's checklist has no amenities row`() {
        val building = ListingViewsTest.BUILDING.copy(
            sections = ListingViewsTest.BUILDING.sections.map { it.copy(status = ListingSectionStatus.TO_VERIFY) },
        )

        val page = render(building)

        val rows = page.select("[data-checklist] > li")
        assertEquals(6, rows.size)
        assertEquals(
            listOf("location", "gps", "property", "terms", "photos", "remarks").map { "/listings/501/$it" },
            rows.map { it.selectFirst("a.checklist__row")?.attr("href") },
        )
        assertEquals("0 sections sur 5 vérifiées", page.selectFirst("[data-checklist-progress]")?.text())
        assertEquals("Immeuble · 3 étages · 12 unités · 850 m²", rows[2].selectFirst("[data-section-summary]")?.text())
    }

    @Test
    fun `send - incomplete`() {
        val page = render()

        val form = page.selectFirst("form[data-listing-send-form]")!!
        assertEquals("/listings/501/verify", form.attr("action"))
        assertEquals("post", form.attr("method"))
        val submit = form.selectFirst("button[data-listing-submit]")!!
        assertEquals("Envoyer pour vérification", submit.text())
        assertEquals("true", submit.attr("aria-disabled"))
        assertEquals("listing-missing", submit.attr("aria-describedby"))
        assertEquals(
            "Encore à faire : Position GPS, Le bien, Eau, électricité, accès, Loyer et conditions, " +
                "la photo refusée, 3 photos.",
            page.selectFirst("#listing-missing")?.text(),
        )
    }

    @Test
    fun `send - complete`() {
        val page = render(COMPLETE)

        val submit = page.selectFirst("button[data-listing-submit]")!!
        assertTrue(!submit.hasAttr("aria-disabled"))
        assertEquals("Tout est vérifié : vous pouvez envoyer l'annonce.", page.selectFirst("#listing-missing")?.text())
    }

    @Test
    fun sent() {
        val page = render(COMPLETE.copy(status = ListingStatus.UNDER_VERIFICATION, modifiedAt = SENT))

        assertEquals("En vérification", page.selectFirst(".mandate-intro .status-tag")?.text())
        assertEquals(listOf("SENT"), page.select("[data-listing-panel]").map { it.attr("data-listing-panel") })
        assertEquals(
            "Envoyée le 22 oct. 2026. Nous vérifions l'annonce, puis rédigeons son titre et sa description.",
            page.selectFirst("[data-listing-panel=SENT] .alert__title")?.nextElementSibling()?.text(),
        )
        assertNull(page.selectFirst("[data-listing-send]"))
        assertEquals(7, page.select("a.checklist__row").size)
    }

    @Test
    fun `a verified listing not yet published shows neutral publication in progress`() {
        val page = render(COMPLETE.copy(status = ListingStatus.VERIFIED, modifiedAt = SENT))

        val tag = page.selectFirst(".mandate-intro .status-tag")!!
        val block = page.selectFirst("[data-listing-publication]")!!

        assertEquals("Vérifiée — publication en cours", tag.text())
        assertTrue(tag.hasClass("status-tag--warning"))
        assertTrue(tag.hasClass("status-tag--hold"))
        assertEquals("Publication en cours", block.selectFirst("h2")!!.text())
        assertEquals(
            "Quelques minutes. Si l'annonce n'apparaît pas, vérifiez les documents du mandat.",
            block.selectFirst(".listing-publication__intro")!!.text(),
        )
        assertEquals("/mandates/203#documents-title", block.selectFirst("a")!!.attr("href"))
        assertEquals("Voir les documents du mandat", block.selectFirst("a")!!.text())
        assertTrue(page.select("[data-listing-panel=SENT]").isEmpty())
        assertFalse(page.html().contains("Propriétaire non vérifié"))
        assertFalse(page.html().contains("Vérification du propriétaire"))
        assertFalse(page.html().contains("ownership-title"))
        verify(mandateClient, never()).ownership(anyLong())
    }

    @Test
    fun `every other status and read-only lens show no publication block`() {
        listOf(
            ListingStatus.DRAFT,
            ListingStatus.PENDING_VERIFICATION,
            ListingStatus.UNDER_VERIFICATION,
            ListingStatus.PUBLISHING,
            ListingStatus.PUBLISHED,
            ListingStatus.RENTED,
            ListingStatus.SOLD,
            ListingStatus.EXPIRED,
            ListingStatus.CANCELLED,
        ).forEach { status ->
            val page = render(COMPLETE.copy(status = status, publishedAt = SENT))

            assertNull(page.selectFirst("[data-listing-publication]"), status.name)
            verify(mandateClient, never()).ownership(anyLong())
        }

        val readOnly = render(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999, publishedAt = SENT))
        assertNull(readOnly.selectFirst("[data-listing-publication]"))
        assertTrue(readOnly.select("[data-listing-panel]").isEmpty())
        verify(mandateClient, never()).ownership(anyLong())
    }

    @Test
    fun published() {
        val page = render(
            COMPLETE.copy(
                status = ListingStatus.PUBLISHED,
                publishedAt = SENT,
                title = "Appartement 2 chambres à louer à Bonapriso",
                summary = "Appartement de 85 m² à Bonapriso.",
                url = "/douala/bonapriso/listing/501/appartement",
            ),
        )

        assertTrue(page.select("[data-listing-panel]").isEmpty())
        assertEquals("Publiée le 22 oct. 2026", page.selectFirst("[data-listing-tag]")?.text())
        assertNull(page.selectFirst("[data-generated-title]"))
        assertNull(page.selectFirst("[data-listing-public-url]"))
        assertNull(page.selectFirst("[data-listing-share]"))
        assertNull(page.selectFirst("[data-listing-send]"))
        assertNull(page.selectFirst("[data-listing-stats]"))
    }

    @Test
    fun `an under-offer published listing reads Sous offre, owner lens`() {
        val page = render(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT, underOffer = true))

        val tag = page.selectFirst("[data-listing-tag]")!!
        assertEquals("Sous offre", tag.text())
        assertEquals("status-tag status-tag--success", tag.className())
        assertNull(page.selectFirst("[data-listing-under-offer]"))
    }

    @Test
    fun `another agent's under-offer listing adds the sentence`() {
        doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

        val page = render(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999, publishedAt = SENT, underOffer = true))

        assertEquals("Sous offre", page.selectFirst("[data-listing-tag]")?.text())
        assertEquals(
            "L'annonce reste visible et visitable, mais n'accepte plus d'offres.",
            page.selectFirst("[data-listing-under-offer]")?.text(),
        )
        assertFalse(page.selectFirst("[data-listing-under-offer]")!!.text().contains("Mandat n°"))
    }

    @Test
    fun `a closed listing under offer keeps Fermée`() {
        for (status in listOf(ListingStatus.SOLD, ListingStatus.RENTED)) {
            val page = render(COMPLETE.copy(status = status, publishedAt = SENT, underOffer = true))

            assertEquals("Fermée", page.selectFirst("[data-listing-tag]")?.text())
            assertNull(page.selectFirst("[data-listing-under-offer]"))
        }
    }

    @Test
    fun `published - gallery, about and sheet`() {
        val page = render(
            COMPLETE.copy(
                status = ListingStatus.PUBLISHED,
                publishedAt = SENT,
                heroImageId = 2,
                description = "Un appartement lumineux.\n\nLibre en novembre.",
            ),
        )

        val gallery = page.selectFirst("[data-listing-gallery]")!!
        assertEquals("https://cdn/2.jpg", gallery.selectFirst("[data-photo-link] img")?.attr("src"))
        assertEquals("Voir les 2 photos", gallery.selectFirst("[data-photo-open]")?.text())
        assertEquals("https://cdn/2.jpg", gallery.selectFirst("[data-photo-open]")?.attr("href"))
        assertNotNull(page.selectFirst("[data-listing-about]"))
        assertEquals(
            "Un appartement lumineux.\n\nLibre en novembre.",
            page.selectFirst("[data-listing-about] .listing-description")?.wholeText(),
        )
        assertNotNull(page.selectFirst("[data-listing-details]"))
        assertNotNull(page.selectFirst("[data-listing-sheet]"))
        assertEquals("2 chambres", page.selectFirst("[data-listing-facts] li")?.text())
    }

    @Test
    fun `published sale - the sheet reads the price and conditions`() {
        val page = render(
            ListingViewsTest.SALE.copy(
                status = ListingStatus.PUBLISHED,
                publishedAt = SENT,
                heroImageId = 2,
                sections = ListingViewsTest.SALE.sections.map { it.copy(status = ListingSectionStatus.VERIFIED) },
            ),
        )

        val blocks = page.select("[data-listing-sheet] .listing-sheet__block").map { it.selectFirst("h3")?.text() }
        assertTrue(blocks.contains("Prix et conditions"), blocks.toString())
        assertFalse(blocks.contains("Loyer et conditions"))
        val terms = page.select("[data-listing-sheet] .listing-sheet__block")
            .first { it.selectFirst("h3")?.text() == "Prix et conditions" }
        assertEquals(listOf("Prix", "Disponible"), terms.select("dt").map { it.text() })
        assertFalse(terms.text().contains("Loyer"))
        assertFalse(terms.text().contains("Caution"))
    }

    @Test
    fun `a sale's terms are saved`() {
        val flash = render(ListingViewsTest.SALE, outcome = "saved-terms").selectFirst("[data-listing-flash]")!!

        assertEquals("Prix et conditions enregistrés.", flash.selectFirst("[data-listing-flash-text]")?.text())
    }

    @Test
    fun `a rental's terms are saved`() {
        val flash = render(outcome = "saved-terms").selectFirst("[data-listing-flash]")!!

        assertEquals("Loyer et conditions enregistrés.", flash.selectFirst("[data-listing-flash-text]")?.text())
    }

    @Test
    fun `published - the gallery carries the renditions`() {
        val image = ListingImage(
            id = 2,
            url = "https://cdn/2.jpg",
            status = ImageStatus.VERIFIED,
            variants = listOf(
                ImageVariant(240, 160, "https://ik/2-240.jpg"),
                ImageVariant(960, 640, "https://ik/2-960.jpg"),
                ImageVariant(2048, 1365, "https://ik/2-2048.jpg"),
            ),
        )
        doReturn(listOf(image)).whenever(listingClient).images(501)
        val page = render(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT))

        val gallery = page.selectFirst("[data-listing-gallery]")!!
        val rendered = gallery.selectFirst("[data-photo-link] img")!!
        assertEquals("https://ik/2-960.jpg", rendered.attr("src"))
        assertEquals("https://ik/2-240.jpg 240w, https://ik/2-960.jpg 960w, https://ik/2-2048.jpg 2048w", rendered.attr("srcset"))
        assertEquals("(min-width: 640px) 62vw, 88vw", rendered.attr("sizes"))
        assertEquals("https://ik/2-2048.jpg", gallery.selectFirst("[data-photo-open]")?.attr("href"))
    }

    @Test
    fun `published - more than five photos are in the viewer, five in the grid`() {
        val images = (1L..7L).map { ListingImage(id = it, url = "https://cdn/$it.jpg", status = ImageStatus.VERIFIED) }
        doReturn(images).whenever(listingClient).images(501)
        val page = render(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT))

        assertEquals(7, page.select("[data-photo-link]").size)
        assertEquals(2, page.select("[data-photo-link].listing-gallery__item--extra").size)
        assertEquals("Voir les 7 photos", page.selectFirst("[data-photo-open]")?.text())
    }

    @Test
    fun `published - images unavailable leaves the sheet, without a gallery`() {
        doThrow(ResourceAccessException("down")).whenever(listingClient).images(501)
        val page = render(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT))

        assertNull(page.selectFirst("[data-listing-gallery]"))
        assertNotNull(page.selectFirst("[data-listing-details]"))
    }

    @Test
    fun `published owner - no gps, no access, no private block`() {
        val page = render(
            COMPLETE.copy(
                status = ListingStatus.PUBLISHED,
                publishedAt = SENT,
                latitude = null,
                longitude = null,
                accessDirections = null,
            ),
        )

        assertNull(page.selectFirst(".listing-private"))
        assertNull(page.selectFirst(".listing-place__note"))
    }

    @Test
    fun `published - owner keeps the public link, share, stats and private location`() {
        doReturn(TENANT.copy(publicPortalUrl = "https://ndopify.com")).whenever(tenantContext).getTenant()
        doReturn(mapOf(501L to ListingStats(501, 2, 1, 2))).whenever(listingClient).stats(listOf(501L))
        val page = render(
            COMPLETE.copy(
                status = ListingStatus.PUBLISHED,
                publishedAt = SENT,
                url = "/douala/bonapriso/listing/501/appartement",
                accessDirections = "Porte de droite",
            ),
        )

        assertNotNull(page.selectFirst("[data-listing-public-url]"))
        assertNotNull(page.selectFirst("[data-listing-share]"))
        assertEquals(
            "2 intéressés · 3 visites",
            page.selectFirst("[data-listing-stats] > span > span:last-child")?.text(),
        )
        assertNotNull(page.selectFirst(".listing-private"))
        assertTrue(page.selectFirst(".listing-private")!!.text().contains("4.03350, 9.69420"))
        assertTrue(page.selectFirst(".listing-private")!!.text().contains("Porte de droite"))
    }

    @Test
    fun `published - verification is collapsed`() {
        val page = render(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT))

        val details = page.selectFirst("[data-listing-verification]")!!
        assertFalse(details.hasAttr("open"))
        assertEquals("published", details.attr("data-mode"))
        assertEquals("Vérification de l'annonce", details.selectFirst("summary")?.text())
        assertEquals("Sections vérifiées", details.selectFirst("h2")?.text())
    }

    @Test
    fun `draft - verification stays open and the checklist is the page`() {
        val details = render().selectFirst("[data-listing-verification]")!!

        assertTrue(details.hasAttr("open"))
        assertEquals("edit", details.attr("data-mode"))
        assertEquals(7, render().select("a.checklist__row").size)
        assertNull(render().selectFirst("[data-listing-gallery]"))
    }

    @Test
    fun `AC3 - a listing opened from a match reads Suivi des correspondances`() {
        doReturn(
            COMPLETE.copy(
                status = ListingStatus.PUBLISHED,
                agentId = 999,
                publishedAt = SENT,
                description = "Public",
                url = "/douala/bonapriso/listing/501/appartement",
            ),
        ).whenever(listingClient).get(501)
        doReturn(Match(id = 9009, mandateId = 204, listingId = 501, coBrokerage = true, status = MatchStatus.ACTIVE))
            .whenever(matchClient).get(9009)
        doReturn(Mandate(id = 204, agentId = AGENT.id, mandateType = MandateType.SEARCH, status = MandateStatus.APPROVED))
            .whenever(mandateClient).get(204)
        doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

        val page = render(match = "9009")

        assertNull(page.selectFirst("[data-listing-public-url]"))
        assertNull(page.selectFirst("[data-listing-share]"))
        assertNull(page.selectFirst("[data-listing-stats]"))
        assertNull(page.selectFirst("[data-listing-verification]"))
        assertNull(page.selectFirst(".listing-private"))
        assertEquals("/mandates/204#matches-title", page.selectFirst(".back-link a")?.attr("href"))
        assertEquals("← Suivi des correspondances", page.selectFirst(".back-link a")?.text())
        assertNotNull(page.selectFirst("[data-listing-agent]"))
        val agent = page.selectFirst("[data-listing-agent] .agent-card--standalone")!!
        assertEquals("Serge Ngono", agent.selectFirst(".agent-card__name")?.text())
        assertEquals("/agent?id=999&back=/listings/501?match%3D9009", agent.selectFirst("a.agent-card__name")?.attr("href"))
        assertEquals("https://wa.me/237670000001", agent.selectFirst("a.agent-card__whatsapp")?.attr("href"))
        assertFalse(agent.text().contains("Publié par"))
        assertFalse(agent.text().contains("237670000001"))
        assertNotNull(page.selectFirst("[data-listing-origin]"))
        assertNull(page.selectFirst("[data-listing-meta]"))
        assertNotNull(page.selectFirst("[data-listing-gallery]"))
        assertNotNull(page.selectFirst("[data-listing-details]"))
    }

    @Test
    fun `AC3 - another agent's listing without a match or back reads Accueil`() {
        doReturn(
            COMPLETE.copy(
                status = ListingStatus.PUBLISHED,
                agentId = 999,
                publishedAt = SENT,
                description = "Texte public",
                accessDirections = "Porte de droite",
            ),
        ).whenever(listingClient).get(501)
        doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

        val page = render()

        assertEquals("/", page.selectFirst(".back-link a")?.attr("href"))
        assertEquals("← Accueil", page.selectFirst(".back-link a")?.text())
        assertNotNull(page.selectFirst("[data-listing-gallery]"))
        assertNotNull(page.selectFirst("[data-listing-sheet]"))
        assertEquals(
            "L'adresse exacte et l'itinéraire sont communiqués par l'agent avant la visite.",
            page.selectFirst(".listing-place__note span")?.text(),
        )
        assertNotNull(page.selectFirst("[data-listing-agent]"))
        assertTrue(page.selectFirst("[data-listing-origin]")!!.text().contains("Bien d'un autre agent"))
        assertNull(page.selectFirst("[data-listing-meta]"))
        assertNull(page.selectFirst("[data-listing-public-url]"))
        assertNull(page.selectFirst("[data-listing-share]"))
        assertNull(page.selectFirst("[data-listing-stats]"))
        assertNull(page.selectFirst("[data-listing-verification]"))
        assertNull(page.selectFirst(".listing-private"))
        assertNull(page.selectFirst("[data-listing-visits]"))
        assertNull(page.selectFirst("[data-listing-send]"))
        assertFalse(page.text().contains("Mandat n°"))
        assertFalse(page.text().contains("Porte de droite"))
        assertFalse(page.text().contains("4.03350"))
    }

    @Test
    fun `another agent's rented and sold listings - read-only`() {
        doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

        for (status in listOf(ListingStatus.RENTED, ListingStatus.SOLD)) {
            val page = render(COMPLETE.copy(status = status, agentId = 999, publishedAt = SENT))

            assertNotNull(page.selectFirst("[data-listing-sheet]"))
            assertNull(page.selectFirst("[data-listing-public-url]"))
            assertNotNull(page.selectFirst("[data-listing-agent]"))
        }
    }

    @Test
    fun `AC3 - a listing opened from an agent profile reads Agent`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999, publishedAt = SENT))
            .whenever(listingClient).get(501)
        doReturn(ProfileFixtures.AGENT.copy(id = 999)).whenever(agentClient).get(999)

        val page = render(back = "/agent?id=30&page=1")

        assertEquals("/agent?id=30&page=1", page.selectFirst(".back-link a")?.attr("href"))
        assertEquals("← Agent", page.selectFirst(".back-link a")?.text())
    }

    @Test
    fun `another agent's draft - locked, no sheet`() {
        doReturn(COMPLETE.copy(status = ListingStatus.DRAFT, agentId = 999)).whenever(listingClient).get(501)

        val page = render()

        assertNotNull(page.selectFirst("[data-listing-locked]"))
        assertNull(page.selectFirst("[data-listing-sheet]"))
        assertNull(page.selectFirst("[data-listing-agent]"))
    }

    @Test
    fun `owner of a published listing has no hosted visits block`() {
        val published = COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT, description = "Public")
        doReturn(published).whenever(listingClient).get(501)

        val page = render(published)

        assertNull(page.selectFirst("[data-listing-visits]"))
        assertFalse(page.text().contains("Visites d'autres agents"))
        verify(agentClient, never()).get(any())
    }

    @Test
    fun `published - activity line`() {
        doReturn(mapOf(501L to ListingStats(501, 2, 1, 2))).whenever(listingClient).stats(listOf(501L))

        val page = render(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT))

        val stats = page.selectFirst("[data-listing-stats]")!!
        assertEquals("p", stats.tagName())
        assertEquals("activity-stats", stats.className())
        assertEquals(
            "2 intéressés · 3 visites",
            page.selectFirst("[data-listing-stats] > span > span:last-child")?.text(),
        )
    }

    @Test
    fun `published - no proposals (they are on the mandate page)`() {
        assertNull(render(COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT)).selectFirst("[data-listing-proposals]"))
    }

    @Test
    fun `draft - no proposals`() {
        assertNull(render().selectFirst("[data-listing-proposals]"))
    }

    @Test
    fun `published - public url`() {
        doReturn(TENANT.copy(publicPortalUrl = "https://ndopify.com")).whenever(tenantContext).getTenant()

        val page = render(
            COMPLETE.copy(
                status = ListingStatus.PUBLISHED,
                publishedAt = SENT,
                url = "/douala/bonapriso/listing/501/appartement",
            ),
        )

        assertEquals(
            "https://ndopify.com/douala/bonapriso/listing/501/appartement",
            page.selectFirst("[data-listing-public-url]")?.attr("href"),
        )
    }

    @Test
    fun `published - share button`() {
        doReturn(TENANT.copy(publicPortalUrl = "https://ndopify.com")).whenever(tenantContext).getTenant()

        val page = render(
            COMPLETE.copy(
                status = ListingStatus.PUBLISHED,
                publishedAt = SENT,
                url = "/douala/bonapriso/listing/501/appartement",
            ),
        )

        val button = page.selectFirst("[data-listing-share]")!!
        assertEquals("https://ndopify.com/douala/bonapriso/listing/501/appartement", button.attr("data-share-url"))
        assertEquals("Annonce · Appartement, Bonapriso", button.attr("data-share-title"))
        assertEquals("Partager", button.text())
        assertTrue(button.hasAttr("hidden"))
        assertNotNull(page.selectFirst("[data-share-status]"))
    }

    @Test
    fun `closed - public url`() {
        doReturn(TENANT.copy(publicPortalUrl = "https://ndopify.com")).whenever(tenantContext).getTenant()

        listOf(ListingStatus.RENTED, ListingStatus.SOLD).forEach { status ->
            val page = render(
                COMPLETE.copy(
                    status = status,
                    url = "/douala/bonapriso/listing/501/appartement",
                ),
            )

            assertEquals(
                "https://ndopify.com/douala/bonapriso/listing/501/appartement",
                page.selectFirst("[data-listing-public-url]")?.attr("href"),
            )
            assertEquals(
                "https://ndopify.com/douala/bonapriso/listing/501/appartement",
                page.selectFirst("[data-listing-share]")?.attr("data-share-url"),
            )
        }
    }

    @Test
    fun `sent back - to fix`() {
        val page = render(
            COMPLETE.copy(
                status = ListingStatus.DRAFT,
                errorCodes = listOf(ErrorCode.LISTING_OUTSIDE_NEIGHBORHOOD),
                verifiedAt = SENT,
            ),
        )

        assertEquals("À corriger", page.selectFirst(".mandate-intro .status-tag")?.text())
        assertEquals(listOf("TO_FIX"), page.select("[data-listing-panel]").map { it.attr("data-listing-panel") })
        assertEquals("Annonce à corriger", page.selectFirst("[data-listing-panel=TO_FIX] .alert__title")?.text())
        assertEquals(
            listOf("La position GPS relevée n'est pas dans le quartier indiqué."),
            page.select("[data-rejection-reasons] li").map { it.text() },
        )
        assertEquals(
            "À corriger",
            page.select("a.checklist__row").first { it.attr("href") == "/listings/501/gps" }
                .selectFirst("[data-section-state]")?.text(),
        )
        assertNotNull(page.selectFirst("form[data-listing-send-form]"))
    }

    @Test
    fun outcome() {
        val page = render(outcome = ListingController.SENT)

        assertEquals(1, page.select("[data-listing-flash]").size)
        val flash = page.selectFirst("[data-listing] > [data-listing-flash]")!!
        assertEquals("page-intro mandate-intro", flash.previousElementSibling()?.className())
        assertEquals("alert alert--success", flash.className())
        assertEquals("status", flash.attr("role"))
        assertEquals("Annonce envoyée. Nous vous préviendrons dès sa publication.", flash.text())
    }

    @Test
    fun `outcome - error`() {
        val flash = render(outcome = ListingController.FAILED).selectFirst("[data-listing-flash]")!!

        assertEquals("alert alert--error", flash.className())
        assertEquals("alert", flash.attr("role"))
    }

    @Test
    fun `locked - with outcome`() {
        doReturn(LISTING.copy(agentId = 999)).whenever(listingClient).get(501)

        val page = render(outcome = ListingController.CHANGED)

        assertNotNull(page.selectFirst("[data-listing-locked]"))
        assertEquals(
            "Cette annonce a changé entre-temps : vérifiez son état avant de recommencer.",
            page.selectFirst("[data-listing-flash]")?.text(),
        )
    }

    @Test
    fun unavailable() {
        doThrow(HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE)).whenever(listingClient).get(501)

        val page = render()

        assertNull(page.selectFirst("[data-listing-locked]"))
        assertEquals(
            "Annonce indisponible pour le moment Réessayez dans quelques instants.",
            page.selectFirst("[data-listing-unavailable]")?.text(),
        )
        assertEquals("/#mandates-title", page.selectFirst(".back-link a")?.attr("href"))
        assertEquals("← Accueil", page.selectFirst(".back-link a")?.text())
    }

    @Test
    fun pending() {
        val page = render(COMPLETE.copy(status = ListingStatus.PENDING))

        assertEquals("En attente", page.selectFirst(".mandate-intro .status-tag")?.text())
        assertTrue(page.select("[data-listing-panel]").isEmpty())
    }

    @Test
    fun locked() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(listingClient).get(501)

        val page = render()

        assertEquals("Annonce — Ndopify Partner Central", page.title())
        assertEquals("Annonce inaccessible", page.selectFirst("[data-listing-locked] h1")?.text())
        assertEquals(
            "Une annonce se crée depuis le mandat approuvé d'un propriétaire.",
            page.selectFirst("[data-listing-locked] h1")?.nextElementSibling()?.text(),
        )
        assertEquals("/#mandates-title", page.selectFirst(".back-link a")?.attr("href"))
        assertEquals("← Accueil", page.selectFirst(".back-link a")?.text())
        assertNull(page.selectFirst("[data-listing]"))
    }

    @Test
    fun `another agent's listing shows the quiet co-brokerage line`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999, publishedAt = SENT))
            .whenever(listingClient).get(501)
        doReturn(mapOf(501L to CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF"))))
            .whenever(listingClient).coBrokerage(listOf(501L))

        val page = render()

        val line = page.selectFirst("[data-listing-co-brokerage]")!!
        assertEquals(
            "Co-courtage : 50 % - 150K FCFA",
            line.text().replace('\u00a0', ' '),
        )
        assertEquals("Co-courtage :", line.selectFirst("span")?.text())
        // Only the figure is bold
        assertEquals("50 % - 150K FCFA", line.selectFirst("strong")?.text()?.replace('\u00a0', ' '))
        // A quiet note in the other agent's block, never the card's highlighted block
        assertNull(page.selectFirst(".co-brokerage-highlight"))
    }

    @Test
    fun `another agent's listing without an estimate shows the share alone`() {
        doReturn(COMPLETE.copy(status = ListingStatus.PUBLISHED, agentId = 999, publishedAt = SENT))
            .whenever(listingClient).get(501)
        doReturn(mapOf(501L to CoBrokerage(40))).whenever(listingClient).coBrokerage(listOf(501L))

        val line = render().selectFirst("[data-listing-co-brokerage]")!!

        assertEquals("Co-courtage : 40 %", line.text().replace('\u00a0', ' '))
        assertEquals("40 %", line.selectFirst("strong")?.text())
    }

    @Test
    fun `the owner's listing shows no co-brokerage line`() {
        assertNull(render().selectFirst("[data-listing-co-brokerage]"))
    }

    @Test
    fun `AC2 - the listing sections are section blocks in section lists`() {
        val page = render()
        assertTrue(page.select(".home-section").isEmpty())
        val send = page.selectFirst("[data-listing-send]")!!
        assertTrue(send.hasClass("section"))
        assertEquals("section-list", send.parent()?.className())
        val verification = page.selectFirst("[data-listing-verification]")!!
        assertNotNull(verification.selectFirst(".section-list > section.section"))
        val published = render(
            listing = LISTING.copy(
                status = ListingStatus.PUBLISHED,
                publishedAt = SENT,
                description = "Texte public",
            ),
        )
        val about = published.selectFirst("[data-listing-about]")!!
        val details = published.selectFirst("[data-listing-details]")!!
        assertTrue(about.hasClass("section"))
        assertTrue(details.hasClass("section"))
        assertEquals(about.parent(), details.parent())
        assertTrue(about.parent()!!.hasClass("section-list"))
    }
}
