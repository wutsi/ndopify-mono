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
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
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
import org.springframework.web.client.ResourceAccessException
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
    private val agentClient = mock<NdAgentClient>()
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
        // #629: B (20) is the seller's agent, the buyer's agent is 30.
        sellerAgentId = 20,
        buyerAgentId = 30,
    )

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        OfferFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(listingMandate).whenever(mandateClient).get(203)
        doReturn(listing).whenever(listingClient).get(3012)
        doReturn(withAgent).whenever(offerClient).get(8002)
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
                ReceivedOfferController(
                    currentAgent,
                    mandateClient,
                    listingClient,
                    agentClient,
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
        assertEquals(listOf("Loyer mensuel", "Avance", "Caution", "Durée du bail", "Commentaire"), rows(sheet).map { it.first })
        assertTrue(plain(page.selectFirst("[data-received-parties]"))!!.contains("Ariane Tchouta"))
        assertTrue(plain(page)!!.contains(TenantFixtures.FORMATTER.money(235_000).replace('\u00a0', ' ') + " / mois"))
        assertTrue(plain(sheet)!!.contains("L'original est présenté en main propre."))
    }

    @Test
    fun `AC5 - the received offer page's default back link returns to the listing mandate's Suivi des correspondances`() {
        val page = render(get("/mandates/203/offers-received/8002"))
        val back = page.selectFirst("[data-back-link]")!!
        assertEquals("/mandates/203#proposals-title", back.attr("href"))
        assertEquals("← Offres reçues", back.text())
    }

    private fun ended() {
        doReturn(listingMandate.copy(status = MandateStatus.CLOSED, approvedAt = OfferFixtures.DECIDED))
            .whenever(mandateClient).get(203)
    }

    private fun ownerApproval() = OfferSignature(
        role = OfferSignatureRole.OWNER,
        decision = OfferSignatureDecision.SIGNED,
        legalName = "Rodrigue Essomba",
        decidedAt = OfferFixtures.DECIDED,
        signatureHash = OWNER_HASH,
    )

    private fun ownerRefusal(relayed: Boolean = false) = OfferSignature(
        role = OfferSignatureRole.OWNER,
        decision = OfferSignatureDecision.REFUSED,
        legalName = "Rodrigue Essomba",
        decidedAt = OfferFixtures.DECIDED,
        reason = OfferRefusalReason.TERMS,
        comment = "Je veux un bail de 2 ans minimum.",
        relayed = relayed,
        relayedBy = if (relayed) "Marlyse Tchana" else null,
    )

    @Test
    fun `AC2 - a closed listing mandate renders the ended read-only copy in every offer state`() {
        ended()

        // WITH_AGENT (default): tag Non transmise neutral; alert--info; Offre non transmise; no action
        val toSend = render(get("/mandates/203/offers-received/8002"))
        assertEquals("Non transmise", toSend.selectFirst("[data-received-tag]")?.text())
        assertTrue(toSend.selectFirst("[data-received-tag]")!!.hasClass("status-tag--neutral"))
        val toSendPanel = toSend.selectFirst("[data-received-state]")!!
        assertTrue(toSendPanel.hasClass("alert--info"))
        assertEquals("Offre non transmise", toSendPanel.selectFirst("h2.alert__title")?.text())
        assertTrue(
            plain(toSendPanel)!!
                .contains("Le mandat d'annonce s'est terminé avant la transmission de l'offre à votre propriétaire."),
        )
        assertNull(toSendPanel.selectFirst("form[data-received-transmit]"))
        assertNull(toSendPanel.selectFirst("[data-received-transmit]"))

        // WITH_OWNER (deadline set): tag Transmise info; Offre transmise; Échéance de réponse row
        doReturn(
            withAgent.copy(
                status = OfferStatus.WITH_OWNER,
                transmittedAt = OfferFixtures.DECIDED,
                ownerDeadline = OfferFixtures.DEADLINE,
            ),
        ).whenever(offerClient).get(8002)
        val withOwner = render(get("/mandates/203/offers-received/8002"))
        assertEquals("Transmise", withOwner.selectFirst("[data-received-tag]")?.text())
        assertTrue(withOwner.selectFirst("[data-received-tag]")!!.hasClass("status-tag--info"))
        val withOwnerPanel = withOwner.selectFirst("[data-received-state]")!!
        assertTrue(withOwnerPanel.hasClass("alert--info"))
        assertEquals("Offre transmise", withOwnerPanel.selectFirst("h2.alert__title")?.text())
        assertTrue(
            plain(withOwnerPanel)!!.contains("Le mandat s'est terminé avant la réponse de votre propriétaire."),
        )
        assertEquals(
            listOf("Échéance de réponse" to TenantFixtures.FORMATTER.date(OfferFixtures.DEADLINE)),
            rows(withOwnerPanel),
        )
        assertNull(withOwnerPanel.selectFirst("form[data-received-transmit]"))
        assertNull(withOwnerPanel.selectFirst("form[data-received-resend-form]"))

        // EXPIRED: Délai dépassé; Votre propriétaire n'a pas répondu avant la fin du délai.
        doReturn(
            withAgent.copy(
                status = OfferStatus.EXPIRED,
                transmittedAt = OfferFixtures.DECIDED,
                ownerDeadline = OfferFixtures.DEADLINE,
            ),
        ).whenever(offerClient).get(8002)
        val expired = render(get("/mandates/203/offers-received/8002"))
        assertEquals("Expirée", expired.selectFirst("[data-received-tag]")?.text())
        assertTrue(expired.selectFirst("[data-received-tag]")!!.hasClass("status-tag--warning"))
        val expiredPanel = expired.selectFirst("[data-received-state]")!!
        assertEquals("Délai dépassé", plain(expiredPanel.selectFirst("h2.alert__title")))
        assertTrue(plain(expiredPanel)!!.contains("Votre propriétaire n'a pas répondu avant la fin du délai."))
        assertEquals(
            listOf("Délai dépassé le" to TenantFixtures.FORMATTER.date(OfferFixtures.DEADLINE)),
            rows(expiredPanel),
        )

        // OWNER_APPROVED: Offre acceptée; Le mandat s'est terminé après l'acceptation du propriétaire.; Voir l'annonce
        doReturn(
            withAgent.copy(
                status = OfferStatus.OWNER_APPROVED,
                transmittedAt = OfferFixtures.DECIDED,
                signatures = listOf(OfferFixtures.SIGNATURE, ownerApproval()),
            ),
        ).whenever(offerClient).get(8002)
        val approved = render(get("/mandates/203/offers-received/8002"))
        assertEquals("Acceptée", approved.selectFirst("[data-received-tag]")?.text())
        assertTrue(approved.selectFirst("[data-received-tag]")!!.hasClass("status-tag--success"))
        val approvedPanel = approved.selectFirst("[data-received-state]")!!
        assertEquals("Offre acceptée", approvedPanel.selectFirst("h2.alert__title")?.text())
        assertTrue(plain(approvedPanel)!!.contains("Le mandat s'est terminé après l'acceptation du propriétaire."))
        assertEquals("Voir l'annonce", approvedPanel.selectFirst("a")?.text())
        assertFalse(plain(approvedPanel)!!.contains("Voir l'annonce sous offre"))

        // OWNER_REFUSED: Refus du propriétaire; L'agent de l'acheteur a été prévenu de ce refus.
        doReturn(
            withAgent.copy(
                status = OfferStatus.OWNER_REFUSED,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.DECIDED,
                signatures = listOf(OfferFixtures.SIGNATURE, ownerRefusal()),
            ),
        ).whenever(offerClient).get(8002)
        val refused = render(get("/mandates/203/offers-received/8002"))
        assertEquals("Refusée", refused.selectFirst("[data-received-tag]")?.text())
        val refusedPanel = refused.selectFirst("[data-received-state]")!!
        assertTrue(refusedPanel.hasClass("alert--info"))
        assertEquals("Refus du propriétaire", refusedPanel.selectFirst("h2.alert__title")?.text())
        assertTrue(plain(refusedPanel)!!.contains("L'agent de l'acheteur a été prévenu de ce refus."))

        // OWNER_REFUSED relayed: Refus relayé; the past relayed body.
        doReturn(
            withAgent.copy(
                status = OfferStatus.OWNER_REFUSED,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.DECIDED,
                signatures = listOf(OfferFixtures.SIGNATURE, ownerRefusal(relayed = true)),
            ),
        ).whenever(offerClient).get(8002)
        val relayed = render(get("/mandates/203/offers-received/8002"))
        val relayedPanel = relayed.selectFirst("[data-received-state]")!!
        assertEquals("Refus relayé", relayedPanel.selectFirst("h2.alert__title")?.text())
        assertTrue(
            plain(relayedPanel)!!
                .contains("Vous avez relayé ce refus, pour son compte : l'agent de l'acheteur en a été prévenu."),
        )

        // CLOSED_BY_ACCEPTANCE: Offre fermée; Votre propriétaire avait accepté une autre offre...
        doReturn(
            withAgent.copy(
                status = OfferStatus.CLOSED_BY_ACCEPTANCE,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.DECIDED,
                closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED,
            ),
        ).whenever(offerClient).get(8002)
        val closedByAcceptance = render(get("/mandates/203/offers-received/8002"))
        assertEquals("Refusée", closedByAcceptance.selectFirst("[data-received-tag]")?.text())
        val closedByAcceptancePanel = closedByAcceptance.selectFirst("[data-received-state]")!!
        assertEquals("Offre fermée", closedByAcceptancePanel.selectFirst("h2.alert__title")?.text())
        assertTrue(
            plain(closedByAcceptancePanel)!!
                .contains("Votre propriétaire avait accepté une autre offre : cette offre a été fermée par cette acceptation."),
        )

        // SANS-SUITE: Sans suite; L'agent de l'acheteur avait mis fin au projet, puis le mandat d'annonce s'est terminé.
        doReturn(
            withAgent.copy(
                status = OfferStatus.OWNER_APPROVED,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.CLOSED,
                closeReason = OfferCloseReason.FALL_THROUGH,
                fallThroughReason = OfferFallThroughReason.FINANCING_DECLINED,
                fallThroughComment = "La banque a refusé le prêt.",
                signatures = listOf(OfferFixtures.SIGNATURE, ownerApproval()),
            ),
        ).whenever(offerClient).get(8002)
        val sansSuite = render(get("/mandates/203/offers-received/8002"))
        assertEquals("Annulée", sansSuite.selectFirst("[data-received-tag]")?.text())
        val sansSuitePanel = sansSuite.selectFirst("[data-received-state]")!!
        assertEquals("Sans suite", sansSuitePanel.selectFirst("h2.alert__title")?.text())
        assertTrue(
            plain(sansSuitePanel)!!
                .contains("L'agent de l'acheteur avait mis fin au projet, puis le mandat d'annonce s'est terminé."),
        )

        // CLOSED: Location conclue and the unchanged close sentence
        doReturn(
            withAgent.copy(
                status = OfferStatus.OWNER_APPROVED,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.CLOSED,
                signatures = listOf(OfferFixtures.SIGNATURE, ownerApproval()),
            ),
        ).whenever(offerClient).get(8002)
        val closed = render(get("/mandates/203/offers-received/8002"))
        assertEquals("Clôturée", closed.selectFirst("[data-received-tag]")?.text())
        val closedPanel = closed.selectFirst("[data-received-state]")!!
        assertEquals("Location conclue", closedPanel.selectFirst("h2.alert__title")?.text())
        val closedAt = "${TenantFixtures.FORMATTER.date(OfferFixtures.CLOSED)} à " +
            TenantFixtures.FORMATTER.time(OfferFixtures.CLOSED)
        assertTrue(
            plain(closedPanel)!!.contains("Le mandat d'annonce a été clôturé le $closedAt et l'annonce retirée du marché."),
        )
        assertNull(closed.selectFirst("form[data-received-transmit]"))
    }

    @Test
    fun `AC2 - an ended sale's copy says proprietaire`() {
        ended()
        doReturn(OfferFixtures.SALE.copy(id = 3012, mandateId = 203, agentId = AGENT.id))
            .whenever(listingClient).get(3012)
        val sale = withAgent.copy(listingType = ListingType.SALE, sellerName = "M. Etoundi")
        doReturn(sale).whenever(offerClient).get(8002)

        val toSend = render(get("/mandates/203/offers-received/8002"))
        val toSendPanel = toSend.selectFirst("[data-received-state]")!!
        assertTrue(
            plain(toSendPanel)!!
                .contains("Le mandat d'annonce s'est terminé avant la transmission de l'offre à votre propriétaire."),
        )

        doReturn(
            sale.copy(
                status = OfferStatus.WITH_OWNER,
                transmittedAt = OfferFixtures.DECIDED,
                ownerDeadline = OfferFixtures.DEADLINE,
            ),
        ).whenever(offerClient).get(8002)
        val withOwner = render(get("/mandates/203/offers-received/8002"))
        val withOwnerPanel = withOwner.selectFirst("[data-received-state]")!!
        assertTrue(
            plain(withOwnerPanel)!!.contains("Le mandat s'est terminé avant la réponse de votre propriétaire."),
        )
        assertEquals(
            listOf("Échéance de réponse" to TenantFixtures.FORMATTER.date(OfferFixtures.DEADLINE)),
            rows(withOwnerPanel),
        )

        doReturn(
            sale.copy(
                status = OfferStatus.EXPIRED,
                transmittedAt = OfferFixtures.DECIDED,
                ownerDeadline = OfferFixtures.DEADLINE,
            ),
        ).whenever(offerClient).get(8002)
        val expired = render(get("/mandates/203/offers-received/8002"))
        assertTrue(
            plain(expired.selectFirst("[data-received-state]"))!!
                .contains("Votre propriétaire n'a pas répondu avant la fin du délai."),
        )

        doReturn(
            sale.copy(
                status = OfferStatus.OWNER_APPROVED,
                transmittedAt = OfferFixtures.DECIDED,
                signatures = listOf(OfferFixtures.SIGNATURE, ownerApproval()),
            ),
        ).whenever(offerClient).get(8002)
        val approved = render(get("/mandates/203/offers-received/8002"))
        val approvedPanel = approved.selectFirst("[data-received-state]")!!
        assertEquals("Offre acceptée", approvedPanel.selectFirst("h2.alert__title")?.text())
        assertTrue(
            plain(approvedPanel)!!.contains("Le mandat s'est terminé après l'acceptation du propriétaire."),
        )
        assertEquals("Voir l'annonce", approvedPanel.selectFirst("a")?.text())

        doReturn(
            sale.copy(
                status = OfferStatus.OWNER_REFUSED,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.DECIDED,
                signatures = listOf(OfferFixtures.SIGNATURE, ownerRefusal()),
            ),
        ).whenever(offerClient).get(8002)
        val refused = render(get("/mandates/203/offers-received/8002"))
        assertEquals("Refus du propriétaire", refused.selectFirst("[data-received-state] h2")?.text())

        doReturn(
            sale.copy(
                status = OfferStatus.CLOSED_BY_ACCEPTANCE,
                transmittedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.DECIDED,
                closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED,
            ),
        ).whenever(offerClient).get(8002)
        val closedByAcceptance = render(get("/mandates/203/offers-received/8002"))
        assertTrue(
            plain(closedByAcceptance.selectFirst("[data-received-state]"))!!
                .contains("Votre propriétaire avait accepté une autre offre : cette offre a été fermée par cette acceptation."),
        )
    }

    @Test
    fun `AC2 - the active received-offer page keeps its copy and its transmit action`() {
        val page = render(get("/mandates/203/offers-received/8002"))
        val panel = page.selectFirst("[data-received-state]")!!
        assertEquals("Offre à transmettre", panel.selectFirst("h2")?.text())
        assertTrue(plain(panel)!!.contains("transmettez-la à votre propriétaire"))
        assertNotNull(panel.selectFirst("form[data-received-transmit]"))
    }

    @Test
    fun `AC6 - the received offer's alert link keeps Retour à l'espace agent`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).get(999L)
        val page = render(get("/mandates/203/offers-received/999"))
        assertEquals("Retour à l'espace agent", page.selectFirst("[data-received-unknown] a")?.text())
    }

    @Test
    fun `no relay danger zone, even with relay=1`() {
        val page = render(get("/mandates/203/offers-received/8002").param("relay", "1"))

        assertNull(page.selectFirst("section[data-received-danger]"))
        assertNull(page.selectFirst("form[data-received-relay-form]"))
        assertNull(page.selectFirst("a[data-received-relay-open]"))
        assertFalse(page.text().contains("Mon client refuse"))
        assertFalse(page.text().contains("Déclarer le refus de mon client"))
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
        assertNull(withOwner.selectFirst("form[data-received-resend-form]"))
        assertNull(withOwner.selectFirst("a[data-received-relay-open]"))
        assertNull(withOwner.selectFirst("section[data-received-danger]"))
    }

    @Test
    fun `the parties list the seller and the buyer's agent, B omitted`() {
        val page = render(get("/mandates/203/offers-received/8002"))

        val parties = page.selectFirst("[data-received-parties]")!!
        assertEquals("Les parties", parties.selectFirst("h2")?.text())
        assertEquals(
            listOf("Propriétaire", "Locataire", "Agent de l'acheteur"),
            parties.select(".review__item").map { it.selectFirst(".review__term")?.text() },
        )
        assertTrue(plain(parties)!!.contains("Mme Ngo Bassong"))
        assertTrue(plain(parties)!!.contains("Ariane Tchouta"))
        assertTrue(plain(parties)!!.contains("Marlyse Tchana"))
        val whatsapp = parties.selectFirst("a.btn--secondary.btn--compact")!!
        assertEquals("WhatsApp", whatsapp.text())
        assertEquals("https://wa.me/237677123456", whatsapp.attr("href"))
        assertEquals("WhatsApp — Marlyse Tchana", whatsapp.attr("aria-label"))
        assertNull(parties.selectFirst(".agent-card"))
        assertEquals(parties, page.selectFirst("[data-received-sheet]")!!.previousElementSibling())
    }

    @Test
    fun `the terms carry no buyer row`() {
        val sheet = render(get("/mandates/203/offers-received/8002")).selectFirst("[data-received-sheet]")!!

        assertFalse(rows(sheet).any { it.first == "Acheteur" })
    }

    @Test
    fun `the page carries L'annonce`() {
        val section = render(get("/mandates/203/offers-received/8002")).selectFirst("section[data-received-listing]")!!

        assertEquals("L'annonce", section.selectFirst("h2")?.text())
        assertEquals("2 chambres", section.selectFirst("[data-listing-facts] li")?.text())
        assertEquals("Loyer demandé", section.selectFirst("dl.review--specs dt")?.text())
        assertEquals("/listings/3012", section.selectFirst("a[data-received-listing-link]")?.attr("href"))
    }

    @Test
    fun `a failed listing read keeps L'annonce and says it is unavailable`() {
        doThrow(ResourceAccessException("down")).whenever(listingClient).get(3012)

        val page = render(get("/mandates/203/offers-received/8002"))

        val section = page.selectFirst("section[data-received-listing]")!!
        assertEquals("L'annonce n'est pas disponible pour le moment.", plain(section.selectFirst("[data-received-listing-unavailable]")))
        assertNull(section.selectFirst("a[data-received-listing-link]"))
        assertNotNull(page.selectFirst("[data-received-parties]"))
    }

    private val ownerSignature = OfferFixtures.OWNER_SIGNATURE.copy(
        signatureHash = OWNER_HASH,
        qrCodeUrl = "https://cdn.ndopify.com/offer/OFF-2026-000042-abc-signature-owner.png",
        verifyUrl = "https://sign.ndopify.com/verify/offers/8002/$OWNER_HASH",
    )

    @Test
    fun `no Signature section on an approved offer, and the dates list keeps its dates`() {
        doReturn(
            withAgent.copy(
                status = OfferStatus.OWNER_APPROVED,
                transmittedAt = OfferFixtures.DECIDED,
                signatures = listOf(OfferFixtures.SIGNATURE, ownerSignature),
            ),
        ).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        assertNull(page.selectFirst("[data-received-signatures]"))
        assertFalse(page.text().contains("Hash"))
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
    fun `the amounts use the tenant's currency and the sheet has no edit`() {
        doReturn(tenantEur).whenever(tenantContext).getTenant()
        doReturn(withAgent.copy(comment = null, documents = emptyList())).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        assertTrue(plain(page)!!.contains(formatterEur.money(235_000).replace('\u00a0', ' ') + " / mois"))
        assertFalse(page.text().contains("FCFA"))
        assertFalse(page.selectFirst("main")!!.text().contains("Modifier"))
    }

    @Test
    fun `with the owner the alert keeps no relay and no danger zone`() {
        doReturn(withAgent.copy(status = OfferStatus.WITH_OWNER, transmittedAt = OfferFixtures.DECIDED))
            .whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        val state = page.selectFirst("[data-received-state]")!!
        assertEquals("Chez votre propriétaire", state.selectFirst("h2")?.text())
        assertNull(state.selectFirst("a[data-received-relay-open]"))
        assertNull(state.selectFirst(".btn--danger"))
        assertNull(page.selectFirst("section[data-received-danger]"))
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
            listOf("Réponse attendue avant" to TenantFixtures.FORMATTER.date(OfferFixtures.DEADLINE)),
            rows(state),
        )
    }

    @Test
    fun `the expired page says the owner did not answer and offers no relay`() {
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
        assertNull(page.selectFirst("section[data-received-danger]"))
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
        assertNull(page.selectFirst("[data-received-signatures]"))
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
        assertNull(page.selectFirst("[data-received-signatures]"))
        assertNull(page.selectFirst("form[data-received-transmit]"))
        assertNull(page.selectFirst("section[data-received-danger]"))
    }

    @Test
    fun `a competing offer closed by an acceptance shows L'annonce`() {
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
        assertNotNull(page.selectFirst("[data-received-parties]"))
        assertNotNull(page.selectFirst("section[data-received-listing]"))
        // The dates list keeps the offer's own rows.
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
        assertEquals("Clôturée", tag.text())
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
        assertEquals("Annulée", tag.text())
        assertTrue(tag.hasClass("status-tag--error"))
        val state = page.selectFirst("[data-received-state]")!!
        assertTrue(state.hasClass("alert--error"))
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
    fun `AC2 - the received offer sheets are sections in one section list`() {
        val page = render(get("/mandates/203/offers-received/8002"))

        val parties = page.selectFirst("[data-received-parties]")!!
        val sheet = page.selectFirst("[data-received-sheet]")!!
        val listing = page.selectFirst("section[data-received-listing]")!!
        assertTrue(parties.hasClass("section"))
        assertTrue(sheet.hasClass("section"))
        assertTrue(listing.hasClass("section"))
        val list = parties.parent()!!
        assertTrue(list.hasClass("section-list"))
        assertEquals(list, sheet.parent())
        assertEquals(list, listing.parent())
        assertEquals(
            listOf("Les parties", "Conditions de l'offre", "L'annonce"),
            list.select("section.section.offer-sheet > h2").map { it.text() },
        )
        assertTrue(page.select(".home-section").isEmpty())
    }

    @Test
    fun `AC5 - the empty documents state is a section-empty box`() {
        doReturn(withAgent.copy(documents = emptyList())).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))

        val empty = page.selectFirst("[data-received-no-documents]")!!
        assertTrue(empty.hasClass("section-empty"))
        assertEquals("Aucun document annoncé.", plain(empty))
    }

    // #765: the received-offer page returns to its origin and keeps it while transmitting

    @Test
    fun `AC3 - the received-offer page's top back link returns to its origin`() {
        val home = render(get("/mandates/203/offers-received/8002").param("back", "/#home-offers-title"))
        val homeLink = home.selectFirst("[data-back-link]")!!
        assertEquals("/#home-offers-title", homeLink.attr("href"))
        assertEquals("← Accueil", homeLink.text())

        val mandate = render(get("/mandates/203/offers-received/8002").param("back", "/mandates/203#proposals-title"))
        val mandateLink = mandate.selectFirst("[data-back-link]")!!
        assertEquals("/mandates/203#proposals-title", mandateLink.attr("href"))
        assertEquals("← Offres reçues", mandateLink.text())
    }

    @Test
    fun `AC6 - the received-offer transmit form keeps the origin`() {
        val page = render(get("/mandates/203/offers-received/8002").param("back", "/#home-offers-title"))

        assertEquals(
            "/mandates/203/offers-received/8002/transmit?back=/%23home-offers-title",
            page.selectFirst("[data-received-transmit]")?.attr("action"),
        )
        val back = page.selectFirst("[data-back-link]")!!
        assertEquals("/#home-offers-title", back.attr("href"))
        assertEquals("← Accueil", back.text())

        val transmitted = render(
            get("/mandates/203/offers-received/8002")
                .param("outcome", "transmitted")
                .param("back", "/#home-offers-title"),
        )
        val transmittedBack = transmitted.selectFirst("[data-back-link]")!!
        assertEquals("/#home-offers-title", transmittedBack.attr("href"))
        assertEquals("← Accueil", transmittedBack.text())
    }

    @Test
    fun `AC5 - an invalid received-offer origin renders the listing mandate's Suivi des correspondances`() {
        listOf("https://evil.example/x", "javascript:alert(1)", "//evil", "/listings/501", "/mandates/abc")
            .forEach { back ->
                val page = render(get("/mandates/203/offers-received/8002").param("back", back))

                val link = page.selectFirst("[data-back-link]")!!
                assertEquals("/mandates/203#proposals-title", link.attr("href"), back)
                assertEquals("← Offres reçues", link.text(), back)
                assertFalse(page.html().contains(back), back)
            }

        doReturn(listingMandate.copy(mandateType = MandateType.SEARCH)).whenever(mandateClient).get(203)
        val denied = render(get("/mandates/203/offers-received/8002").param("back", "/#home-offers-title"))
        assertNotNull(denied.selectFirst("[data-received-denied]"))
        assertNull(denied.selectFirst("[data-back-link]"))

        doReturn(listingMandate).whenever(mandateClient).get(203)
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(offerClient).get(999L)
        val unknown = render(get("/mandates/203/offers-received/999").param("back", "/#home-offers-title"))
        assertNotNull(unknown.selectFirst("[data-received-unknown]"))
        assertNull(unknown.selectFirst("[data-back-link]"))

        doThrow(HttpServerErrorException(HttpStatus.BAD_GATEWAY)).whenever(offerClient).get(999L)
        val unavailable = render(get("/mandates/203/offers-received/999").param("back", "/#home-offers-title"))
        assertNotNull(unavailable.selectFirst("[data-received-unavailable]"))
        assertNull(unavailable.selectFirst("[data-back-link]"))
    }

    @Test
    fun `the transmitted outcome is worded`() {
        assertEquals(
            "Offre transmise à votre propriétaire.",
            plain(render(get("/mandates/203/offers-received/8002").param("outcome", "transmitted"))
                .selectFirst("[data-received-flash]")),
        )
        assertNull(
            render(get("/mandates/203/offers-received/8002").param("outcome", "relayed"))
                .selectFirst("[data-received-flash]"),
        )
    }

    // #920: the owner's awaiting offer can have its e-mail sent again from the with-owner alert.

    @Test
    fun `AC2 - the with-owner alert offers Renvoyer l'e-mail as a POST form`() {
        doReturn(
            withAgent.copy(
                status = OfferStatus.WITH_OWNER,
                transmittedAt = OfferFixtures.DECIDED,
                ownerDeadline = OfferFixtures.DEADLINE,
            ),
        ).whenever(offerClient).get(8002)

        val page = render(get("/mandates/203/offers-received/8002"))
        val form = page.selectFirst("[data-received-state] form[data-received-resend-form]")!!
        assertEquals("post", form.attr("method"))
        assertEquals("/mandates/203/offers-received/8002/resend-email", form.attr("action"))
        val button = form.selectFirst("button[data-received-resend]")!!
        assertEquals("Renvoyer l'e-mail", button.text())
        assertTrue(button.hasClass("btn--outline"))
        assertEquals("submit", button.attr("type"))

        val withBack = render(get("/mandates/203/offers-received/8002").param("back", "/#home-offers-title"))
        assertEquals(
            "/mandates/203/offers-received/8002/resend-email?back=/%23home-offers-title",
            withBack.selectFirst("form[data-received-resend-form]")?.attr("action"),
        )
    }

    @Test
    fun `AC3 - no resend action on a read-only mandate or in the other states`() {
        doReturn(
            withAgent.copy(
                status = OfferStatus.WITH_OWNER,
                transmittedAt = OfferFixtures.DECIDED,
                ownerDeadline = OfferFixtures.DEADLINE,
            ),
        ).whenever(offerClient).get(8002)
        ended()

        val readOnly = render(get("/mandates/203/offers-received/8002"))
        assertNull(readOnly.selectFirst("form[data-received-resend-form]"))
        assertNull(readOnly.selectFirst("button[data-received-resend]"))

        doReturn(listingMandate).whenever(mandateClient).get(203)
        listOf(
            withAgent,
            withAgent.copy(
                status = OfferStatus.EXPIRED,
                transmittedAt = OfferFixtures.DECIDED,
                ownerDeadline = OfferFixtures.DEADLINE,
            ),
            withAgent.copy(
                status = OfferStatus.OWNER_APPROVED,
                transmittedAt = OfferFixtures.DECIDED,
                signatures = listOf(OfferFixtures.SIGNATURE, ownerApproval()),
            ),
        ).forEach { offer ->
            doReturn(offer).whenever(offerClient).get(8002)
            val page = render(get("/mandates/203/offers-received/8002"))
            assertNull(page.selectFirst("form[data-received-resend-form]"), offer.status.name)
            assertNull(page.selectFirst("button[data-received-resend]"), offer.status.name)
        }
    }

    @Test
    fun `AC2 - AC4 - the resend outcomes are worded without a title`() {
        val resent = render(get("/mandates/203/offers-received/8002").param("outcome", "resent"))
            .selectFirst("[data-received-flash]")!!
        assertTrue(resent.hasClass("alert--success"))
        assertEquals("status", resent.attr("role"))
        assertNull(resent.selectFirst(".alert__title"))
        assertEquals("Un e-mail a été renvoyé au client.", plain(resent))

        val throttled = render(get("/mandates/203/offers-received/8002").param("outcome", "rate-limited"))
            .selectFirst("[data-received-flash]")!!
        assertTrue(throttled.hasClass("alert--warning"))
        assertEquals("status", throttled.attr("role"))
        assertNull(throttled.selectFirst(".alert__title"))
        assertEquals(
            "Un e-mail vient d'être envoyé au client. Réessayez dans quelques minutes.",
            plain(throttled),
        )

        val changed = render(get("/mandates/203/offers-received/8002").param("outcome", "resend-changed"))
            .selectFirst("[data-received-flash]")!!
        assertTrue(changed.hasClass("alert--warning"))
        assertEquals("status", changed.attr("role"))
        assertNull(changed.selectFirst(".alert__title"))
        assertEquals("Cette offre a changé entre-temps : vérifiez-la avant de recommencer.", plain(changed))

        val error = render(get("/mandates/203/offers-received/8002").param("outcome", "resend-error"))
            .selectFirst("[data-received-flash]")!!
        assertTrue(error.hasClass("alert--error"))
        assertEquals("alert", error.attr("role"))
        assertNull(error.selectFirst(".alert__title"))
        assertEquals("Action impossible pour le moment. Réessayez dans quelques instants.", plain(error))
    }
}
