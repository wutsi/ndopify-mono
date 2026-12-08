package com.wutsi.ndopify.npc.ui.offer

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignature
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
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
import org.springframework.web.client.HttpServerErrorException
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/offer/received.html` through [ReceivedOfferController] with a real Thymeleaf engine. */
class ReceivedOfferTemplateTest {
    private companion object {
        /** Not the buyer's hash: a page reusing the first block's hash for every block would fail. */
        const val OWNER_HASH = "3f9c2e7a1b4d8f60c5e9a2d7b1f84c0e6a3d9f2b7c1e5a8d4f0b6c3e9a2d7f51"
    }

    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val listingClient = mock<NdListingClient>()
    private val offerClient = mock<NdOfferClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var mvc: MockMvc

    private val tenantEur = TenantFixtures.TENANT.copy(currencySymbol = "EUR", monetaryFormat = "#,###,##0 EUR")
    private val formatterEur = TenantFormatter(tenantEur)

    private val listingMandate: Mandate = MANDATE.copy(
        id = 203,
        mandateType = MandateType.LISTING,
        listingType = ListingType.RENTAL,
        status = MandateStatus.APPROVED,
    )
    private val listing: Listing = OfferFixtures.RENTAL.copy(id = 3012, mandateId = 203, agentId = AGENT.id)
    private val withAgent = OfferFixtures.SIGNED_OFFER.copy(
        mandateId = 204,
        listingId = 3012,
        customerName = "Ariane Tchouta",
        status = OfferStatus.WITH_AGENT,
        forwardedAt = OfferFixtures.DECIDED,
        modifiedAt = OfferFixtures.DECIDED,
    )

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        OfferFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(listingMandate).whenever(mandateClient).get(203)
        doReturn(listing).whenever(listingClient).get(3012)
        doReturn(withAgent).whenever(offerClient).get(8002)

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
                ReceivedOfferController(
                    currentAgent,
                    mandateClient,
                    listingClient,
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

    private fun plain(element: Element?): String? = element?.text()?.replace('\u00a0', ' ')

    private fun rows(element: Element): List<Pair<String?, String?>> =
        element.select(".review__item").map {
            plain(it.selectFirst(".review__term")) to plain(it.selectFirst(".review__value"))
        }

    @Test
    fun `the page shows the buyer, the full sheet and one action, never Accepter`() {
        val page = render(get("/mandates/203/offers-received/8002"))

        assertEquals("Offre n° OFF-2026-000042 — Ndopify Partner Central", page.title())
        assertEquals("Offre n° OFF-2026-000042", page.selectFirst("h1")?.text())
        assertEquals("Location", page.selectFirst(".offer-head .status-tag--type")?.text())
        assertEquals("À transmettre", page.selectFirst(".offer-head .status-tag--warning")?.text())
        val meta = page.selectFirst(".offer-meta")!!
        assertTrue(meta.text().contains("Appartement · 2 chambres"))
        assertTrue(meta.text().contains("acheteur : Ariane Tchouta"))
        assertTrue(meta.select("a").any { it.attr("href") == "/listings/3012" })

        val panel = page.selectFirst("[data-received-state]")!!
        assertEquals("Offre à transmettre", panel.selectFirst("h2")?.text())
        assertTrue(plain(panel)!!.contains("L'envoi automatique au propriétaire n'a pas eu lieu."))
        assertTrue(plain(panel)!!.contains("a signé l'offre"))
        assertTrue(plain(panel)!!.contains("transmettez-la à votre propriétaire"))
        val transmit = panel.selectFirst("form[data-received-transmit]")!!
        assertEquals("post", transmit.attr("method"))
        assertEquals("/mandates/203/offers-received/8002/transmit", transmit.attr("action"))
        assertEquals("4", transmit.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        assertNull(panel.selectFirst("a[data-received-relay-open]"))
        assertNull(panel.selectFirst(".btn--danger"))
        assertEquals(listOf("Transmettre au propriétaire"), panel.select(".mandate-panel__actions .btn").map { it.text() })
        assertFalse(page.text().contains("Accepter"))
        assertFalse(page.selectFirst("main")!!.text().contains("Modifier"))

        val sheet = page.selectFirst("[data-received-sheet]")!!
        assertEquals(listOf("Acheteur", "Loyer mensuel", "Avance", "Caution", "Durée du bail", "Commentaire"), rows(sheet).map { it.first })
        assertTrue(plain(sheet)!!.contains("Ariane Tchouta"))
        assertTrue(plain(page)!!.contains(TenantFixtures.FORMATTER.money(235_000).replace('\u00a0', ' ') + " / mois"))
        assertTrue(plain(sheet)!!.contains("L'original est présenté en main propre."))
    }

    @Test
    fun `the refusal stays the page's last section after the hand-off copy changes`() {
        val page = render(get("/mandates/203/offers-received/8002"))

        val zone = page.selectFirst("section[data-received-danger]")!!
        assertEquals("Déclarer le refus de mon client", zone.selectFirst("h2")?.text())
        assertEquals("Mon client refuse", zone.selectFirst(".mandate-close__buttons a")?.text())
        assertNull(zone.nextElementSibling())
        assertEquals(1, page.select("section[data-received-danger]").size)
    }

    @Test
    fun `the refusal is the page's last section, in the danger zone`() {
        val page = render(get("/mandates/203/offers-received/8002"))

        val zone = page.selectFirst("section[data-received-danger]")!!
        assertTrue(zone.hasClass("mandate-close"))
        assertEquals("relay-title", zone.attr("aria-labelledby"))
        assertEquals("Déclarer le refus de mon client", zone.selectFirst("h2#relay-title")?.text())
        assertEquals(
            "Vous déclarez le refus de votre propriétaire : l'offre s'arrêtera là, sans retour possible.",
            plain(zone.selectFirst("p")),
        )
        val link = zone.selectFirst(".mandate-close__buttons a[data-received-relay-open]")!!
        assertEquals("/mandates/203/offers-received/8002?relay=1#relay-title", link.attr("href"))
        assertEquals("Mon client refuse", link.text())
        assertTrue(link.hasClass("btn--danger"))
        assertNull(zone.selectFirst("form"))
        assertNull(zone.nextElementSibling())
        assertEquals(1, page.select("#relay-title").size)
    }

    @Test
    fun `the relay form opens in the danger zone under the kept heading`() {
        val page = render(get("/mandates/203/offers-received/8002").param("relay", "1"))

        val zone = page.selectFirst("section[data-received-danger]")!!
        assertEquals("relay-title", zone.attr("aria-labelledby"))
        assertEquals("Déclarer le refus de mon client", zone.selectFirst("h2#relay-title")?.text())
        assertNull(zone.selectFirst("a[data-received-relay-open]"))
        val form = zone.selectFirst("form[data-received-relay-form]")!!
        assertEquals("/mandates/203/offers-received/8002/relay-refusal", form.attr("action"))
        assertEquals(1, page.select("#relay-title").size)
    }

    @Test
    fun `an offer B may not relay has no danger zone, even with relay=1`() {
        doReturn(withAgent.copy(status = OfferStatus.OWNER_APPROVED, transmittedAt = OfferFixtures.DECIDED))
            .whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002").param("relay", "1"))

        assertNull(page.selectFirst("section[data-received-danger]"))
        assertNull(page.selectFirst("form[data-received-relay-form]"))
        assertNull(page.selectFirst("a[data-received-relay-open]"))
    }

    @Test
    fun `an admin or observer reads both states without any action`() {
        doReturn(listingMandate.copy(agentId = 99)).whenever(mandateClient).get(203)
        doReturn(listing.copy(agentId = 99)).whenever(listingClient).get(3012)

        val toSend = render(get("/mandates/203/offers-received/8002"))
        val panel = toSend.selectFirst("[data-received-state]")!!
        assertEquals("Offre à transmettre", panel.selectFirst("h2")?.text())
        assertNull(toSend.selectFirst("form[data-received-transmit]"))
        assertNull(toSend.selectFirst("a[data-received-relay-open]"))
        assertNull(toSend.selectFirst("form[data-received-relay-form]"))
        assertNull(toSend.selectFirst("section[data-received-danger]"))

        doReturn(withAgent.copy(status = OfferStatus.WITH_OWNER, transmittedAt = OfferFixtures.DECIDED))
            .whenever(offerClient).get(8002)
        val withOwner = render(get("/mandates/203/offers-received/8002"))
        assertEquals("Chez votre propriétaire", withOwner.selectFirst("[data-received-state] h2")?.text())
        assertNull(withOwner.selectFirst("form[data-received-transmit]"))
        assertNull(withOwner.selectFirst("a[data-received-relay-open]"))
        assertNull(withOwner.selectFirst("section[data-received-danger]"))
    }

    @Test
    fun `the Signature section follows the sheet and the dates list keeps no signature`() {
        val page = render(get("/mandates/203/offers-received/8002"))

        val section = page.selectFirst("section[data-received-signatures]")!!
        assertEquals("Signature", section.selectFirst("h2")?.text())
        assertTrue(section.previousElementSibling()!!.hasAttr("data-received-sheet"))
        val block = section.selectFirst("article.signature")!!
        assertTrue(block.hasClass("card"))
        assertEquals("L'acheteur", block.selectFirst("h3")?.text())
        val link = block.selectFirst("a.signature-qr__code")!!
        assertEquals(OfferFixtures.SIGNATURE.verifyUrl, link.attr("href"))
        val img = link.selectFirst("img")!!
        assertEquals(OfferFixtures.SIGNATURE.qrCodeUrl, img.attr("src"))
        assertEquals("96", img.attr("width"))
        assertEquals("96", img.attr("height"))
        assertEquals("Vérifier la signature de Sandrine Eboa (QR code)", img.attr("alt"))
        assertNull(link.selectFirst(".signature-qr__label"))
        assertEquals(
            listOf(
                "Sandrine Eboa",
                "Signée le " + OfferViews.dateTime(OfferFixtures.DECIDED, TenantFixtures.FORMATTER),
                "Hash : ${OfferFixtures.HASH}",
            ),
            block.select(".signature-qr__lines p").map { plain(it) },
        )

        val dates = page.selectFirst("[data-received-dates]")!!
        assertNull(dates.selectFirst(".signature-qr"))
        assertNull(dates.selectFirst(".signature__name"))
        assertFalse(dates.text().contains("Signature de l'acheteur"))
    }

    private val ownerSignature = OfferFixtures.OWNER_SIGNATURE.copy(
        signatureHash = OWNER_HASH,
        qrCodeUrl = "https://cdn.ndopify.com/offer/OFF-2026-000042-abc-signature-owner.png",
        verifyUrl = "https://sign.ndopify.com/verify/offers/8002/$OWNER_HASH",
    )

    @Test
    fun `each signed signature is one block, in server order`() {
        doReturn(
            withAgent.copy(
                status = OfferStatus.OWNER_APPROVED,
                transmittedAt = OfferFixtures.DECIDED,
                signatures = listOf(OfferFixtures.SIGNATURE, ownerSignature),
            ),
        ).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))
        val blocks = page.select("[data-received-signatures] article.signature")

        assertEquals(listOf("L'acheteur", "Votre propriétaire"), blocks.map { plain(it.selectFirst("h3")) })
        assertEquals(
            listOf("Sandrine Eboa", "Rodrigue Essomba"),
            blocks.map { plain(it.selectFirst(".signature__name")) },
        )
        assertEquals(
            listOf(
                "Vérifier la signature de Sandrine Eboa (QR code)",
                "Vérifier la signature de Rodrigue Essomba (QR code)",
            ),
            blocks.map { it.selectFirst("img")?.attr("alt") },
        )
        assertEquals(
            listOf(OfferFixtures.HASH, OWNER_HASH),
            blocks.map { plain(it.selectFirst(".hash")) },
        )

        // AC-7: the dates list holds the offer's own dates only — the owner's row is a date, never a date and time.
        assertEquals(
            listOf(
                "Transmise au propriétaire" to
                    "${TenantFixtures.FORMATTER.date(OfferFixtures.DECIDED)} à " +
                    TenantFixtures.FORMATTER.time(OfferFixtures.DECIDED),
                "Accord du propriétaire" to TenantFixtures.FORMATTER.date(OfferFixtures.DECIDED),
            ),
            rows(page.selectFirst("[data-received-dates]")!!),
        )
    }

    @Test
    fun `an offer without a signed signature has no Signature section`() {
        doReturn(withAgent.copy(signatures = emptyList())).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        assertNull(page.selectFirst("[data-received-signatures]"))
        assertNull(page.selectFirst(".signature-qr"))
        assertFalse(page.text().contains("Signature de l'acheteur"))
    }

    @Test
    fun `the closed-by-acceptance keeps the buyer block without a sheet`() {
        doReturn(
            withAgent.copy(
                status = OfferStatus.CLOSED_BY_ACCEPTANCE,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.DECIDED,
                closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED,
            ),
        ).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        assertNull(page.selectFirst("[data-received-sheet]"))
        assertEquals("L'acheteur", page.selectFirst("[data-received-signatures] article.signature h3")?.text())
    }

    @Test
    fun `a signature without a QR renders its details and no link`() {
        doReturn(
            withAgent.copy(
                signatures = listOf(OfferFixtures.SIGNATURE.copy(qrCodeUrl = null, verifyUrl = null)),
            ),
        ).whenever(offerClient).get(8002)

        val block = render(get("/mandates/203/offers-received/8002"))
            .selectFirst("[data-received-signatures] article.signature")!!

        assertNull(block.selectFirst("a.signature-qr__code"))
        assertNotNull(block.selectFirst(".signature-qr__lines"))
    }

    @Test
    fun `the relay form has the four reasons and 1 000 characters`() {
        val page = render(get("/mandates/203/offers-received/8002").param("relay", "1"))
        val zone = page.selectFirst("section[data-received-danger]")!!
        val form = zone.selectFirst("form[data-received-relay-form]")!!

        assertEquals("/mandates/203/offers-received/8002/relay-refusal", form.attr("action"))
        assertEquals("4", form.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        assertEquals(
            listOf("Prix", "Conditions", "Bien indisponible", "Autre"),
            form.select("input[name=reason]").map { it.parent()!!.text() },
        )
        assertEquals("1000", form.selectFirst("textarea[name=comment]")?.attr("maxlength"))
        assertTrue(plain(form)!!.contains("Ce que votre propriétaire vous a dit"))
        val intro = form.selectFirst("p")!!
        assertEquals(
            "Vous déclarez le refus de votre propriétaire, pour son compte. " +
                "L'agent de l'acheteur en est prévenu.",
            plain(intro),
        )
        val warning = form.selectFirst(".alert.alert--warning")!!
        assertEquals(
            listOf("Sans retour possible", "L'offre s'arrêtera là."),
            warning.select("p").map { plain(it) },
        )
        assertEquals(intro, warning.previousElementSibling())
        assertTrue(warning.nextElementSibling()!!.hasClass("choices"))
        assertEquals("", warning.attr("role"))
        assertEquals("", warning.attr("tabindex"))
    }

    @Test
    fun `the amounts use the tenant's currency and the sheet has no edit`() {
        doReturn(tenantEur).whenever(tenantContext).getTenant()
        doReturn(withAgent.copy(comment = null, documents = emptyList())).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        assertTrue(plain(page)!!.contains(formatterEur.money(235_000).replace('\u00a0', ' ') + " / mois"))
        assertFalse(page.text().contains("FCFA"))
        assertFalse(page.selectFirst("main")!!.text().contains("Modifier"))
    }

    @Test
    fun `with the owner the alert keeps no action and the danger zone holds the refusal`() {
        doReturn(withAgent.copy(status = OfferStatus.WITH_OWNER, transmittedAt = OfferFixtures.DECIDED))
            .whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        val state = page.selectFirst("[data-received-state]")!!
        assertEquals("Chez votre propriétaire", state.selectFirst("h2")?.text())
        assertNull(state.selectFirst("a[data-received-relay-open]"))
        assertNull(state.selectFirst(".btn--danger"))
        assertEquals(
            "/mandates/203/offers-received/8002?relay=1#relay-title",
            page.selectFirst("section[data-received-danger] a[data-received-relay-open]")?.attr("href"),
        )
    }

    @Test
    fun `the with-owner page shows the answer deadline`() {
        doReturn(
            withAgent.copy(
                status = OfferStatus.WITH_OWNER,
                transmittedAt = OfferFixtures.DECIDED,
                ownerDeadline = OfferFixtures.DEADLINE,
            ),
        ).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        val state = page.selectFirst("[data-received-state]")!!
        assertEquals(
            listOf("Réponse attendue avant le" to TenantFixtures.FORMATTER.date(OfferFixtures.DEADLINE)),
            rows(state),
        )
    }

    @Test
    fun `the expired page says the owner did not answer and still offers the relay`() {
        doReturn(
            withAgent.copy(
                status = OfferStatus.EXPIRED,
                transmittedAt = OfferFixtures.DECIDED,
                ownerDeadline = OfferFixtures.DEADLINE,
            ),
        ).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        val state = page.selectFirst("[data-received-state]")!!
        assertTrue(state.hasClass("alert--warning"))
        assertEquals("Délai dépassé", plain(state.selectFirst("h2.alert__title")))
        assertTrue(plain(state)!!.contains("Votre propriétaire n'a pas répondu à temps."))
        // The transmission date is in the page's dates section, once, not repeated in the alert
        assertEquals(
            listOf("Délai dépassé le" to TenantFixtures.FORMATTER.date(OfferFixtures.DEADLINE)),
            rows(state),
        )
        assertNull(state.selectFirst("a[data-received-relay-open]"))
        assertNull(state.selectFirst(".btn--danger"))
        assertEquals(
            "/mandates/203/offers-received/8002?relay=1#relay-title",
            page.selectFirst("section[data-received-danger] a[data-received-relay-open]")?.attr("href"),
        )
        assertNull(page.selectFirst("form[data-received-transmit]"))
    }

    @Test
    fun `the owner's relayed refusal names the reason and the Precisions`() {
        doReturn(
            withAgent.copy(
                status = OfferStatus.OWNER_REFUSED,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.DECIDED,
                signatures = listOf(
                    OfferFixtures.SIGNATURE,
                    OfferSignature(
                        role = OfferSignatureRole.OWNER,
                        decision = OfferSignatureDecision.REFUSED,
                        legalName = "Rodrigue Essomba",
                        decidedAt = OfferFixtures.DECIDED,
                        reason = OfferRefusalReason.TERMS,
                        comment = "Je veux un bail de 2 ans minimum.",
                        relayed = true,
                        relayedBy = "Marlyse Tchana",
                    ),
                ),
            ),
        ).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        assertEquals("Votre propriétaire a refusé", page.selectFirst("[data-received-state] h2")?.text())
        val dates = page.selectFirst("[data-received-dates]")!!
        assertTrue(plain(dates)!!.contains("Refus relayé"))
        assertTrue(plain(dates)!!.contains("Conditions"))
        assertTrue(plain(dates)!!.contains("« Je veux un bail de 2 ans minimum. »"))
        assertFalse(page.text().contains("Accepter"))
        assertEquals(1, page.select("[data-received-signatures] article.signature").size)
    }

    @Test
    fun `the owner's acceptance links the listing under offer`() {
        doReturn(
            withAgent.copy(
                status = OfferStatus.OWNER_APPROVED,
                transmittedAt = OfferFixtures.DECIDED,
                signatures = listOf(
                    OfferFixtures.SIGNATURE,
                    OfferSignature(
                        role = OfferSignatureRole.OWNER,
                        decision = OfferSignatureDecision.SIGNED,
                        legalName = "Rodrigue Essomba",
                        decidedAt = OfferFixtures.DECIDED,
                        signatureHash = OfferFixtures.HASH,
                    ),
                ),
            ),
        ).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))
        val panel = page.selectFirst("[data-received-state]")!!

        assertEquals("Votre propriétaire a accepté", panel.selectFirst("h2")?.text())
        assertEquals("/listings/3012", panel.selectFirst("a")?.attr("href"))
        assertTrue(plain(panel)!!.contains("L'annonce reste visible et visitable sous offre"))
        assertEquals(
            listOf("L'acheteur", "Votre propriétaire"),
            page.select("[data-received-signatures] article.signature h3").map { it.text() },
        )
        assertNull(page.selectFirst("form[data-received-transmit]"))
        assertNull(page.selectFirst("section[data-received-danger]"))
    }

    @Test
    fun `a competing offer closed by an acceptance hides the sheet`() {
        doReturn(
            withAgent.copy(
                status = OfferStatus.CLOSED_BY_ACCEPTANCE,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.DECIDED,
                closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED,
            ),
        ).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        assertEquals("Offre fermée", page.selectFirst("[data-received-state] h2")?.text())
        assertTrue(plain(page.selectFirst("[data-received-state]"))!!.contains("Votre propriétaire a accepté une autre offre"))
        assertNull(page.selectFirst("[data-received-sheet]"))
        // The signature row went; the dates list keeps the offer's own rows.
        assertEquals(
            listOf(
                "Transmise au propriétaire" to
                    "${TenantFixtures.FORMATTER.date(OfferFixtures.DECIDED)} à " +
                    TenantFixtures.FORMATTER.time(OfferFixtures.DECIDED),
                "Fermée le" to
                    "${TenantFixtures.FORMATTER.date(OfferFixtures.DECIDED)} à " +
                    TenantFixtures.FORMATTER.time(OfferFixtures.DECIDED),
                "Motif" to "Votre propriétaire a accepté une autre offre",
            ),
            rows(page.selectFirst("[data-received-dates]")!!),
        )
        assertNull(page.selectFirst("section[data-received-danger]"))
    }

    // #520: the accepted offer closed at its price.

    @Test
    fun `a closed accepted offer says the deal is over with both dates and no action`() {
        doReturn(
            withAgent.copy(
                status = OfferStatus.OWNER_APPROVED,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.CLOSED,
                signatures = listOf(
                    OfferFixtures.SIGNATURE,
                    OfferSignature(
                        role = OfferSignatureRole.OWNER,
                        decision = OfferSignatureDecision.SIGNED,
                        legalName = "Rodrigue Essomba",
                        decidedAt = OfferFixtures.DECIDED,
                        signatureHash = OfferFixtures.HASH,
                    ),
                ),
            ),
        ).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        val tag = page.selectFirst(".offer-head [data-received-tag]")!!
        assertEquals("Acceptée", tag.text())
        assertTrue(tag.hasClass("status-tag--success"))
        val state = page.selectFirst("[data-received-state]")!!
        assertTrue(state.hasClass("alert--success"))
        assertEquals("Location conclue", state.selectFirst("h2.alert__title")?.text())
        val closedAt = "${TenantFixtures.FORMATTER.date(OfferFixtures.CLOSED)} à ${TenantFixtures.FORMATTER.time(OfferFixtures.CLOSED)}"
        assertTrue(plain(state)!!.contains("Le mandat d'annonce a été clôturé le $closedAt et l'annonce retirée du marché."))
        assertEquals(
            listOf(
                "Loyer de clôture" to TenantFixtures.FORMATTER.money(235_000).replace('\u00a0', ' ') + " / mois",
                "Accord de l'acquéreur" to TenantFixtures.FORMATTER.date(OfferFixtures.DECIDED),
                "Accord du propriétaire" to TenantFixtures.FORMATTER.date(OfferFixtures.DECIDED),
                "Clôturée le" to closedAt,
            ),
            state.select("dl.review .review__item").map {
                plain(it.selectFirst(".review__term")) to plain(it.selectFirst(".review__value"))
            },
        )
        assertNull(page.selectFirst("form[data-received-transmit]"))
        assertNull(page.selectFirst("a[data-received-relay-open]"))
        assertNull(page.selectFirst("form[data-received-relay-form]"))
        assertNull(page.selectFirst("section[data-received-danger]"))
    }

    // #519: the accepted deal fell through.

    @Test
    fun `a fall-through says the deal ended with its reason and Precisions and no action`() {
        doReturn(
            withAgent.copy(
                status = OfferStatus.OWNER_APPROVED,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.CLOSED,
                closeReason = OfferCloseReason.FALL_THROUGH,
                fallThroughReason = OfferFallThroughReason.FINANCING_DECLINED,
                fallThroughComment = "La banque a refusé le prêt.",
            ),
        ).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        val tag = page.selectFirst(".offer-head [data-received-tag]")!!
        assertEquals("Sans suite", tag.text())
        assertTrue(tag.hasClass("status-tag--neutral"))
        val state = page.selectFirst("[data-received-state]")!!
        assertTrue(state.hasClass("alert--info"))
        assertEquals("Sans suite", state.selectFirst("h2.alert__title")?.text())
        assertTrue(plain(state)!!.contains("Aucune action n'est attendue de votre part."))
        assertEquals(
            listOf(
                "Déclarée le" to
                    "${TenantFixtures.FORMATTER.date(OfferFixtures.CLOSED)} à " +
                    TenantFixtures.FORMATTER.time(OfferFixtures.CLOSED),
                "Motif" to "Financement de l'acheteur refusé",
                "Précisions" to "« La banque a refusé le prêt. »",
            ),
            rows(state),
        )
        assertNull(page.selectFirst("form[data-received-transmit]"))
        assertNull(page.selectFirst("a[data-received-relay-open]"))
        assertNull(page.selectFirst("form[data-received-relay-form]"))
        assertNull(page.selectFirst("section[data-received-danger]"))
    }

    @Test
    fun `a buyer-signed offer has no dedicated panel`() {
        doReturn(OfferFixtures.SIGNED_OFFER.copy(mandateId = 204, listingId = 3012))
            .whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        assertNull(page.selectFirst("[data-received-state] h2"))
        assertNull(page.selectFirst("form[data-received-transmit]"))
    }

    @Test
    fun `an unknown received offer reads Offre introuvable`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).get(999L)

        val page = render(get("/mandates/203/offers-received/999"))

        assertEquals("Offre introuvable", page.selectFirst("[data-received-unknown] .alert__title")?.text())
    }

    @Test
    fun `an unreadable received offer reads Offre indisponible`() {
        doThrow(HttpServerErrorException(HttpStatus.BAD_GATEWAY)).whenever(offerClient).get(999L)

        val page = render(get("/mandates/203/offers-received/999"))

        assertEquals("Offre indisponible", page.selectFirst("[data-received-unavailable] .alert__title")?.text())
    }

    @Test
    fun `the transmitted and relayed outcomes are worded`() {
        assertEquals(
            "Offre transmise à votre propriétaire.",
            plain(render(get("/mandates/203/offers-received/8002").param("outcome", "transmitted"))
                .selectFirst("[data-received-flash]")),
        )
        assertEquals(
            "Refus transmis à l'agent de l'acheteur.",
            plain(render(get("/mandates/203/offers-received/8002").param("outcome", "relayed"))
                .selectFirst("[data-received-flash]")),
        )
    }
}
