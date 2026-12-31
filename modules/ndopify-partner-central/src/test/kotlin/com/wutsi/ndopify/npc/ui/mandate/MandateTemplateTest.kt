package com.wutsi.ndopify.npc.ui.mandate

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.contract.dto.ContractParty
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractRenewal
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.AssignmentSummary
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.dto.EarnedCommission
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateCancellationCode
import com.wutsi.ndopify.mandate.dto.MandateDocument
import com.wutsi.ndopify.mandate.dto.MandateDocumentPage
import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.OwnershipLocation
import com.wutsi.ndopify.mandate.dto.OwnershipLocationStatus
import com.wutsi.ndopify.mandate.dto.OwnershipVerification
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationReason
import com.wutsi.ndopify.mandate.dto.OwnershipVerificationStatus
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.client.ndopify.NdAssignmentClient
import com.wutsi.ndopify.npc.client.ndopify.NdContractClient
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdLeaseAgreementClient
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateDocumentClient
import com.wutsi.ndopify.npc.client.ndopify.NdMatchClient
import com.wutsi.ndopify.npc.client.ndopify.NdOfferClient
import com.wutsi.ndopify.npc.client.ndopify.NdVisitClient
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.ScriptFixtures
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.CONTRACT
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.NOW
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.ACCEPTED
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.APPROVED
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.CUSTOMER
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.LAND_SALE
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.PENDING
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.date
import com.wutsi.ndopify.npc.ui.match.MatchFixtures
import com.wutsi.ndopify.npc.ui.match.MatchRules
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.BONAPRISO
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.DOUALA
import com.wutsi.ndopify.npc.ui.visit.VisitController
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures
import com.wutsi.ndopify.npc.ui.visit.VisitRules
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferSignature
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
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
import org.mockito.ArgumentMatchers.anyLong
import org.springframework.http.HttpStatus
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClientException
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.Date
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/mandate.html` through [MandateController] with a real Thymeleaf engine. */
class MandateTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val contractClient = mock<NdContractClient>()
    private val customerClient = mock<NdCustomerClient>()
    private val assignmentClient = mock<NdAssignmentClient>()
    private val listingClient = mock<NdListingClient>()
    private val agentClient = mock<NdAgentClient>()
    private val matchClient = mock<NdMatchClient>()
    private val visitClient = mock<NdVisitClient>()
    private val documentClient = mock<NdMandateDocumentClient>()
    private val offerClient = mock<NdOfferClient>()
    private val leaseClient = mock<NdLeaseAgreementClient>()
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
        // A Long? method of a mock answers 0, not null: no listing unless a test says so
        doReturn(null).whenever(listingClient).findIdByMandate(any(), any())
        doReturn(NOW).whenever(clock).millis()
        doReturn(PENDING).whenever(mandateClient).get(201)
        doReturn(CONTRACT).whenever(contractClient).get("c-201")
        doReturn(CUSTOMER).whenever(customerClient).get(555)
        doReturn(ACCEPTED).whenever(assignmentClient).accepted(201)
        doReturn(emptyList<OfferSummary>()).whenever(offerClient).search(anyLong())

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
                MandateController(
                    currentAgent,
                    mandateClient,
                    contractClient,
                    customerClient,
                    assignmentClient,
                    listingClient,
                    agentClient,
                    matchClient,
                    visitClient,
                    documentClient,
                    offerClient,
                    leaseClient,
                    locationClient,
                    tenantContext,
                    clock,
                    MandateDealCandidates(matchClient, mandateClient, customerClient, listingClient),
                    parallel,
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

    private fun render(mandate: Mandate, url: String = "/mandates/201"): Document {
        doReturn(mandate).whenever(mandateClient).get(201)
        return render(get(url))
    }

    @Test
    fun `template comment markers are not rendered`() {
        val content = mvc.perform(get("/mandates/201")).andReturn().response.contentAsString

        assertFalse(content.contains("*/-->"))
    }

    @Test
    fun `AC1 - the mandate page's top back link reads Accueil`() {
        val page = render(get("/mandates/201"))
        val back = page.selectFirst(".back-link a")!!
        assertEquals("/#mandates-title", back.attr("href"))
        assertEquals("← Accueil", back.text())
    }

    @Test
    fun `AC7 - the mandate toolbar carries the back link and the compact edit action`() {
        val page = render(get("/mandates/201"))
        val toolbar = page.selectFirst(".page-toolbar")!!
        val back = toolbar.selectFirst(".back-link a")!!
        assertEquals("← Accueil", back.text())
        assertEquals("/#mandates-title", back.attr("href"))
        val edit = toolbar.selectFirst("a[data-edit-link]")!!
        assertEquals("Modifier le mandat", edit.text())
        assertEquals("btn btn--secondary btn--compact", edit.className())
        assertTrue(toolbar.select(".back-link a, a[data-edit-link]").size == 2)
    }

    @Test
    fun `pending approval`() {
        val page = render(get("/mandates/201"))

        assertEquals("Locataire · Maison — Ndopify Partner Central", page.title())
        assertEquals("Locataire · Maison", page.selectFirst("h1")?.text())
        assertEquals("search", page.selectFirst("h1 [data-mandate-kind]")?.attr("data-mandate-kind"))
        // The type and the status are two pills of the same class, side by side outside the heading.
        val tags = page.selectFirst(".mandate-intro__tags")!!
        assertEquals(listOf("Location", "En approbation"), tags.select(".status-tag").map { it.text() })
        assertEquals("status-tag status-tag--type", tags.selectFirst("[data-deal-tag]")?.className())
        assertEquals(
            "status-tag status-tag--warning",
            tags.selectFirst(".status-tag:not(.status-tag--type)")?.className(),
        )
        assertNull(page.selectFirst("h1 [data-deal-tag]"))
        assertEquals("Mandat n° 201 · accepté le 10 oct. 2026", page.selectFirst(".mandate__meta")?.text())
        assertEquals("/#mandates-title", page.selectFirst(".back-link a")?.attr("href"))
        assertNotNull(page.selectFirst("nav.user-menu"))

        val steps = page.select("[data-mandate-steps] li")
        assertEquals(listOf("ASSIGNED", "PENDING_APPROVAL", "APPROVED", "CLOSED"), steps.map { it.attr("data-step") })
        assertEquals(listOf("done", "current", "todo", "todo"), steps.map { it.attr("data-state") })
        assertTrue(steps.none { it.hasClass("mandate-steps__step--cancelled") })
        assertEquals(listOf("", "step", "", ""), steps.map { it.attr("aria-current") })
        assertNull(steps[0].selectFirst(".tracker__mark svg"))
        assertEquals("Terminé", steps[0].selectFirst(".tracker__mark .visually-hidden")?.text())
        assertNull(steps[1].selectFirst(".tracker__mark svg"))
        assertNull(steps[1].selectFirst(".tracker__mark .visually-hidden"))
        assertEquals("15 oct. 2026", steps[1].selectFirst("[data-step-date]")?.text())
        assertEquals("Étape 2 sur 4 · En approbation, le 15 oct. 2026", page.selectFirst("[data-step-summary]")?.text())

        // #632: no status panel follows the steps; the terms carry the dates instead.
        assertTrue(page.select("[data-panel]").none { it.attr("data-panel") in setOf("ASSIGNED", "PENDING_APPROVAL", "APPROVED") })
        assertNull(page.selectFirst("[data-search-stats]"))
        assertNull(page.selectFirst("[data-mandate-pending-visit]"))
        val section = page.selectFirst("[data-terms-section]")!!
        val resend = section.selectFirst("a[data-send-link]")!!
        assertEquals("/mandates/201/contract", resend.attr("href"))
        assertEquals("btn btn--secondary btn--compact", resend.className())
        assertEquals("Renvoyer", resend.text())
        assertEquals("/mandates/201/edit", page.selectFirst("a[data-edit-link]")?.attr("href"))
        assertEquals("Envoyé le", section.selectFirst("[data-terms-requested-at]")?.previousElementSibling()?.text())
        assertEquals("15 oct. 2026", section.selectFirst("[data-terms-requested-at]")?.text())
        assertEquals("À signer avant le", section.selectFirst("[data-signature-deadline]")?.closest(".review__item")?.selectFirst(".review__term")?.text())
        assertEquals("22 oct. 2026", section.selectFirst("[data-signature-deadline]")?.text())
        assertFalse(page.text().contains("Simuler"))
    }

    @Test
    fun `pending approval - deadline passed`() {
        doReturn(date("2026-10-23T10:00:00Z").time).whenever(clock).millis()

        val page = render(get("/mandates/201"))

        assertEquals("22 oct. 2026 (dépassé)", page.selectFirst("[data-terms-section] [data-signature-deadline]")?.text())
    }

    @Test
    fun `contract terms - duration and commission`() {
        doReturn(CONTRACT.copy(durationMonths = 6)).whenever(contractClient).get("c-201")

        val page = render(get("/mandates/201"))

        val section = page.selectFirst("[data-terms-section]")!!
        assertTrue(section.text().contains("Termes du contrat"))
        assertTrue(section.text().contains("Durée"))
        assertTrue(section.text().contains("6 mois"))
        assertFalse(section.text().contains("Frais de visite"))
        assertFalse(section.text().contains("Signé le"))
        assertFalse(section.text().contains("Valable jusqu'au"))
    }

    @Test
    fun `AC7 - Termes du contrat no longer lists Frais de visite`() {
        val page = render(APPROVED)

        val section = page.selectFirst("[data-terms-section]")!!
        assertFalse(section.text().contains("Frais de visite"))
        assertFalse(section.select(".review__term").any { it.text() == "Frais de visite" })
    }

    @Test
    fun `contract terms - the dates once signed`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(durationMonths = 3)).whenever(contractClient).get("c-201")

        val page = render(get("/mandates/201"))

        val section = page.selectFirst("[data-terms-section]")!!
        assertEquals("3 mois", section.select(".review__value")[0].text())
        assertTrue(section.text().contains("Signé le"))
        assertTrue(section.text().contains("20 oct. 2026"))
        assertTrue(section.text().contains("Valable jusqu'au"))
        assertTrue(section.text().contains("28 mars 2027"))
        assertFalse(section.text().contains("Envoyé le"))
        assertFalse(section.text().contains("À signer avant le"))
    }

    @Test
    fun `AC1 - no mandate page shows a visit-fee section or wording`() {
        listOf(
            APPROVED.copy(visitFee = Money(5000, "XAF")),
            APPROVED.copy(visitFee = Money(0, "XAF")),
            MANDATE.copy(status = MandateStatus.CLOSED, visitFee = Money(5000, "XAF")),
        ).forEach { mandate ->
            val page = render(mandate)
            assertNull(page.selectFirst("[data-visit-fee]"), mandate.status.name)
            assertTrue(page.select("a[href\$='/visit-fee']").isEmpty(), mandate.status.name)
            assertFalse(page.text().lowercase().contains("frais de visite"), mandate.status.name)
        }
    }

    @Test
    fun `AC7 - the rest of the mandate page is unchanged without JavaScript`() {
        val page = render(APPROVED.copy(visitFee = Money(5000, "XAF")))

        val terms = page.selectFirst("[data-terms-section]")!!
        assertTrue(terms.text().contains("Termes du contrat"))
        assertNotNull(page.selectFirst("#search-title"))
        assertNotNull(page.selectFirst("nav.user-menu"))
        assertEquals("← Accueil", page.selectFirst(".back-link a")?.text())
    }

    @Test
    fun `assigned - the terms preview the send page's defaults`() {
        val page = render(MANDATE)

        val section = page.selectFirst("[data-terms-section]")!!
        assertEquals(
            listOf("Durée", "Commission", "Renouvellement automatique"),
            section.select(".review__term").map { it.text() },
        )
        assertEquals("6 mois", section.select(".review__value")[0].text())
        assertTrue(section.text().contains("Valeurs par défaut"))
        assertFalse(section.text().contains("Envoyé le"))
        assertFalse(section.text().contains("À signer avant le"))
        assertNull(section.selectFirst("[data-terms-commission-hint]"))
    }

    @Test
    fun `AC5 - a signed contract shows its renewal state and end date`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(autoRenewal = true, validUntil = date("2027-03-28T10:00:00Z")))
            .whenever(contractClient).get("c-201")

        val page = render(get("/mandates/201"))
        val section = page.selectFirst("[data-terms-section]")!!

        assertEquals("Renouvellement automatique", section.selectFirst("[data-renewal-state] dt")?.text())
        val badge = section.selectFirst("[data-renewal-badge]")!!
        assertEquals("Activé", badge.text())
        assertTrue(badge.hasClass("status-tag--success"))
        assertTrue(section.text().contains(FORMATTER.date(date("2027-03-28T10:00:00Z"))))
        assertNull(section.selectFirst("[data-renewal-history]"))
        assertNull(section.selectFirst("[data-renewal-ended-note]"))
    }

    @Test
    fun `AC5 - a renewed contract shows its history oldest first`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(
            CONTRACT.copy(
                autoRenewal = true,
                renewalHistory = listOf(
                    ContractRenewal(date("2026-05-29T10:00:00Z"), date("2026-11-29T10:00:00Z")),
                    ContractRenewal(date("2026-11-29T10:00:00Z"), date("2027-05-29T10:00:00Z")),
                ),
            ),
        ).whenever(contractClient).get("c-201")

        val page = render(get("/mandates/201"))
        val section = page.selectFirst("[data-terms-section]")!!

        val history = section.selectFirst("[data-renewal-history]")!!
        assertEquals("Historique des renouvellements", history.selectFirst("dt")?.text())
        val first = "Renouvelé le ${FORMATTER.date(date("2026-05-29T10:00:00Z"))} jusqu'au " +
            "${FORMATTER.date(date("2026-11-29T10:00:00Z"))}"
        val second = "Renouvelé le ${FORMATTER.date(date("2026-11-29T10:00:00Z"))} jusqu'au " +
            "${FORMATTER.date(date("2027-05-29T10:00:00Z"))}"
        assertEquals("$first $second", history.selectFirst("[data-renewal-history-lines]")?.text())
    }

    @Test
    fun `AC5 - a closed mandate shows Disabled and the ended note`() {
        doReturn(APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-12-22T10:00:00Z")))
            .whenever(mandateClient).get(201)
        doReturn(
            CONTRACT.copy(
                signedAt = date("2026-10-20T10:00:00Z"),
                autoRenewal = true,
                renewalEnded = true,
            ),
        ).whenever(contractClient).get("c-201")

        val page = render(get("/mandates/201"))
        val section = page.selectFirst("[data-terms-section]")!!

        val badge = section.selectFirst("[data-renewal-badge]")!!
        assertEquals("Désactivé", badge.text())
        assertFalse(badge.hasClass("status-tag--success"))
        assertEquals(
            "Le mandat est terminé : le contrat ne sera pas renouvelé.",
            section.selectFirst("[data-renewal-ended-note]")?.text(),
        )
    }

    @Test
    fun `AC5 - a closed attested mandate without a signed contract shows no ended note`() {
        val page = render(
            MANDATE.copy(
                status = MandateStatus.CLOSED,
                approvedAt = date("2026-10-20T10:00:00Z"),
                closedAt = date("2026-12-22T10:00:00Z"),
            ),
        )
        val section = page.selectFirst("[data-terms-section]")!!

        assertTrue(section.text().contains("Le contrat n'a pas été envoyé."))
        assertNull(section.selectFirst("[data-renewal-ended-note]"))
    }

    @Test
    fun `AC5 - the terms preview shows auto-renewal off`() {
        val page = render(MANDATE)
        val section = page.selectFirst("[data-terms-section]")!!

        assertEquals("Désactivé", section.selectFirst("[data-renewal-badge]")?.text())
        assertNull(section.selectFirst("[data-renewal-ended-note]"))
    }

    @Test
    fun `a cancelled mandate without a contract says it was never sent`() {
        val page = render(MANDATE.copy(status = MandateStatus.CANCELLED))

        val section = page.selectFirst("[data-terms-section]")!!
        assertTrue(section.text().contains("Le contrat n'a pas été envoyé."))
        assertNull(section.selectFirst(".review"))
        assertNull(section.selectFirst("a[data-send-link]"))
        assertNull(page.selectFirst("a[data-edit-link]"))
    }

    @Test
    fun `a contract that cannot be read shows the unavailable line and keeps the action`() {
        doThrow(ResourceAccessException("down")).whenever(contractClient).get("c-201")

        val page = render(get("/mandates/201"))

        val section = page.selectFirst("[data-terms-section]")!!
        assertTrue(section.text().contains("Les termes du contrat ne peuvent pas être affichés pour le moment."))
        assertNull(section.selectFirst(".review"))
        assertEquals("Renvoyer", section.selectFirst("a[data-send-link]")?.text())
        assertNotNull(page.selectFirst("a[data-edit-link]"))
    }

    @Test
    fun `assigned - a sale's defaults use the sale commission`() {
        val page = render(
            MANDATE.copy(
                listingType = ListingType.SALE,
                price = Money(250_000_000, "XAF", PeriodicityType.NONE),
            ),
        )

        val section = page.selectFirst("[data-terms-section]")!!
        assertTrue(section.text().replace('\u00a0', ' ').contains("5 %"), section.text())
    }

    @Test
    fun `a sale's terms show its commission`() {
        doReturn(
            APPROVED.copy(listingType = ListingType.SALE, price = Money(250_000_000, "XAF", PeriodicityType.NONE)),
        ).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(durationMonths = 6, commissionRate = 7.0)).whenever(contractClient).get("c-201")

        val page = render(get("/mandates/201"))

        val section = page.selectFirst("[data-terms-section]")!!
        assertTrue(section.text().contains("Commission"))
        val commission = "7 % — " + FORMATTER.compactMoney(17_500_000, "XAF")
        assertTrue(section.text().replace('\u00a0', ' ').contains(commission.replace('\u00a0', ' ')), section.text())
        // After the duration
        assertEquals(
            listOf("Durée", "Commission"),
            section.select(".review__term").map { it.text() }.take(2),
        )
    }

    @Test
    fun `a rental's terms show its commission`() {
        doReturn(APPROVED.copy(listingType = ListingType.RENTAL, price = Money(245_000, "XAF"), leaseTerm = 12))
            .whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(durationMonths = 6, commissionRate = 8.33)).whenever(contractClient).get("c-201")

        val page = render(get("/mandates/201"))

        val section = page.selectFirst("[data-terms-section]")!!
        assertTrue(section.text().contains("Commission"))
        // 8,33 % of 12 × 245 000 = 244 902 → 245 000: the row reads 245K FCFA, not 244,9K FCFA
        val commission = "8,33 % — " + FORMATTER.compactMoney(245_000, "XAF")
        assertTrue(section.text().replace('\u00a0', ' ').contains(commission.replace('\u00a0', ' ')), section.text())
        // Its note, the blue hint block, inside the commission row under the amount
        val hint = section.selectFirst("[data-terms-commission-hint]")!!
        assertTrue(hint.hasClass("hint"))
        assertEquals("Commission", hint.closest(".review__item")?.selectFirst(".review__term")?.text())
        assertEquals(
            "Estimée sur 12 mois de loyer ; le montant définitif dépend du bail signé.",
            hint.text().replace('\u00a0', ' '),
        )
        assertEquals(
            listOf("Durée", "Commission"),
            section.select(".review__term").map { it.text() }.take(2),
        )
    }

    @Test
    fun `AC1 - a closed mandate's Commission row reads its recorded Commission`() {
        doReturn(
            APPROVED.copy(
                status = MandateStatus.CLOSED,
                closedAt = date("2026-12-22T10:00:00Z"),
                listingType = ListingType.RENTAL,
                leaseTerm = 12,
                earnedCommission = EarnedCommission(
                    rate = 8.33,
                    commission = Money(245_000, "XAF"),
                    base = Money(2_940_000, "XAF"),
                    leaseTerm = 12,
                ),
            ),
        ).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(commissionRate = 8.33)).whenever(contractClient).get("c-201")

        val section = render(get("/mandates/201")).selectFirst("[data-terms-section]")!!

        assertEquals(
            ("8,33 %\u00A0—\u00A0" + FORMATTER.compactMoney(245_000, "XAF")).replace('\u00A0', ' '),
            section.selectFirst("[data-terms-commission]")?.text(),
        )
        val hint = section.selectFirst("[data-terms-commission-hint]")!!
        assertTrue(hint.hasClass("hint"))
        assertEquals("Commission", hint.closest(".review__item")?.selectFirst(".review__term")?.text())
        assertEquals("Calculée sur 12 mois du loyer convenu.", hint.text().replace('\u00A0', ' '))
    }

    @Test
    fun `AC3 - a closed mandate with no record keeps its rate alone without a hint`() {
        doReturn(APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-12-22T10:00:00Z")))
            .whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(commissionRate = 8.33)).whenever(contractClient).get("c-201")

        val section = render(get("/mandates/201")).selectFirst("[data-terms-section]")!!

        assertEquals("8,33 % du loyer total sur la durée du bail signé", section.selectFirst("[data-terms-commission]")?.text())
        assertNull(section.selectFirst("[data-terms-commission-hint]"))
    }

    @Test
    fun `AC3 - a closed chat-onboarded listing has no Commission row`() {
        doReturn(
            MANDATE.copy(
                status = MandateStatus.CLOSED,
                closedAt = date("2026-12-22T10:00:00Z"),
                mandateType = MandateType.LISTING,
                listingType = ListingType.RENTAL,
                contractId = null,
            ),
        ).whenever(mandateClient).get(201)

        val section = render(get("/mandates/201")).selectFirst("[data-terms-section]")!!

        assertTrue(section.text().contains("Le contrat n'a pas été envoyé."))
        assertNull(section.selectFirst("[data-terms-commission]"))
        assertFalse(section.select(".review__term").any { it.text() == "Commission" })
    }

    @Test
    fun assigned() {
        val page = render(MANDATE)

        assertTrue(page.select("[data-panel]").none { it.attr("data-panel") == "ASSIGNED" })
        val section = page.selectFirst("[data-terms-section]")!!
        val send = section.selectFirst("a[data-send-link]")!!
        assertEquals("Envoyer au client", send.text())
        assertEquals("btn btn--secondary btn--compact", send.className())
        assertEquals("/mandates/201/contract", send.attr("href"))
        assertEquals("/mandates/201/edit", page.selectFirst("a[data-edit-link]")?.attr("href"))
        // Cancel only: closing needs the approval.
        assertNull(page.selectFirst("a[data-end-open=close]"))
        assertNull(page.selectFirst("a[data-close-link]"))
        assertEquals("/mandates/201?end=cancel#end-title", page.selectFirst("a[data-end-open=cancel]")?.attr("href"))
        // Present for mandate.js, hidden without ?end=.
        assertEquals(listOf("cancel"), page.select("form[data-end-form]").map { it.attr("data-end-form") })
        assertTrue(page.selectFirst("form[data-end-form]")!!.hasAttr("hidden"))
        assertFalse(page.selectFirst("[data-end-buttons]")!!.hasAttr("hidden"))
    }

    @Test
    fun approved() {
        val page = render(APPROVED)

        assertTrue(page.select("[data-panel]").none { it.attr("data-panel") == "APPROVED" })
        assertFalse(page.text().contains("Et ensuite"))
        assertNull(page.selectFirst("[data-mandate-pending-visit]"))
        val terms = page.selectFirst("[data-terms-section]")!!
        assertTrue(terms.text().contains("Signé le"))
        assertTrue(terms.text().contains("20 oct. 2026"))
        assertTrue(terms.text().contains("Valable jusqu'au"))
        assertTrue(terms.text().contains("28 mars 2027"))
        assertNull(page.selectFirst("a[data-edit-link]"))
        assertNull(page.selectFirst("[data-terms-section] a[data-send-link]"))
        assertNull(page.selectFirst("a[data-close-link]"))
        assertEquals("btn btn--danger", page.selectFirst("a[data-end-open=cancel]")?.className())
    }

    @Test
    fun `approved - landlord`() {
        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        assertEquals("listing", page.selectFirst("h1 [data-mandate-kind]")?.attr("data-mandate-kind"))
        assertEquals("Le propriétaire", page.selectFirst("#contact-title")?.text())
        assertEquals("Propriétaire", page.selectFirst("[data-contact-role]")?.text())
        assertNull(page.selectFirst("[data-contact-edit]"))
        assertEquals("Son bien", page.selectFirst("#search-title")?.text())
    }

    @Test
    fun `approved - landlord without listing`() {
        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        val section = page.selectFirst("[data-listing-section]")!!
        assertEquals("L'annonce", section.selectFirst("#listing-title")?.text())
        assertEquals(
            "Aucune annonce : créez-la pour proposer le bien aux clients.",
            section.selectFirst("[data-listing-empty]")?.text(),
        )
        assertTrue(section.selectFirst("[data-listing-empty]")!!.hasClass("section-empty"))
        val form = section.selectFirst("form[data-listing-create-form]")!!
        assertEquals("/mandates/201/listing", form.attr("action"))
        assertEquals("post", form.attr("method"))
        assertEquals("Créer l'annonce", form.selectFirst("button[data-listing-create]")?.text())
        assertEquals("btn btn--secondary btn--compact", form.selectFirst("button[data-listing-create]")?.className())
        assertNull(section.selectFirst("[data-listing-card]"))
        assertNull(section.selectFirst("[data-listing-action]"))
    }

    @Test
    fun `AC2 - the mandate's listing is the shared listing card`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.LISTING).whenever(listingClient).get(501)
        doReturn(emptyList<ListingImage>()).whenever(listingClient).images(501)

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        val section = page.selectFirst("[data-listing-section]")!!
        val card = section.selectFirst("[data-listing-card]")!!
        assertEquals(1, card.select("a").size)
        val link = card.selectFirst("a[data-listing-link]")!!
        assertEquals("/listings/501", link.attr("href"))
        assertEquals("Appartement, Bonapriso", card.selectFirst("[data-listing-title]")?.text())
        val number = card.selectFirst("[data-listing-number]")!!
        assertEquals(", annonce n° 501", number.text().replace('\u00A0', ' '))
        assertEquals("visually-hidden", number.className())
        assertVisibleTextHasNoListingNumber(page)
        assertEquals("status-tag status-tag--info", card.selectFirst("[data-listing-status-tag]")?.className())
        assertEquals("Brouillon", card.selectFirst("[data-listing-status-tag]")?.text())
        val action = section.selectFirst("[data-listing-action]")!!
        assertEquals("Modifier l'annonce", action.text())
        assertEquals("/listings/501", action.attr("href"))
        assertEquals("btn btn--secondary btn--compact", action.className())
        assertEquals("Aucune photo", card.selectFirst("[data-listing-hero-placeholder-text]")?.text())
        assertNull(section.selectFirst("form[data-listing-create-form]"))
        assertNull(section.selectFirst("[data-listing-empty]"))
    }

    @Test
    fun `approved - landlord with listing published - the card`() {
        publishedListing()
        doReturn(ListingViewsTest.IMAGES).whenever(listingClient).images(501)

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        val section = page.selectFirst("[data-listing-section]")!!
        val card = section.selectFirst("[data-listing-card]")!!
        assertEquals(1, card.select("a").size)
        assertEquals("/listings/501", card.selectFirst("a[data-listing-link]")?.attr("href"))
        val number = card.selectFirst("[data-listing-number]")!!
        assertEquals(", annonce n° 501", number.text().replace('\u00A0', ' '))
        assertEquals("visually-hidden", number.className())
        assertVisibleTextHasNoListingNumber(page)
        assertNull(card.selectFirst("[data-listing-status-tag]"))
        assertEquals("Appartement, Bonapriso", card.selectFirst("[data-listing-title]")?.text())
        assertEquals("https://cdn/1.jpg", card.selectFirst("img[data-listing-hero]")?.attr("src"))
        assertEquals(
            FORMATTER.compactMoney(150_000, "XAF").replace('\u00A0', ' '),
            card.selectFirst("[data-listing-amount]")?.text()?.replace('\u00A0', ' '),
        )
        assertNull(section.selectFirst("[data-listing-action]"))
        assertNull(page.selectFirst("[data-listing-text]"))
        assertNull(page.selectFirst("[data-mandate-visit-stats]")) // no duplicate visits line
    }

    @Test
    fun `AC6 - only a draft shows Modifier l'annonce in the section head`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.LISTING).whenever(listingClient).get(501)
        doReturn(emptyList<ListingImage>()).whenever(listingClient).images(501)

        val draft = render(APPROVED.copy(mandateType = MandateType.LISTING))
        assertEquals("Modifier l'annonce", draft.selectFirst("[data-listing-action]")?.text())
        assertEquals("/listings/501", draft.selectFirst("[data-listing-action]")?.attr("href"))

        publishedListing()
        doReturn(ListingViewsTest.IMAGES).whenever(listingClient).images(501)
        val published = render(APPROVED.copy(mandateType = MandateType.LISTING))
        assertNull(published.selectFirst("[data-listing-action]"))
    }

    @Test
    fun `AC15 - the card states its facts under its title and the price row in the aside`() {
        publishedListing()
        val stated = ListingViewsTest.COMPLETE.copy(
            status = ListingStatus.PUBLISHED,
            publishedAt = ListingViewsTest.SENT,
            rooms = 3,
            bathrooms = 2,
            area = 120,
            parkings = 1,
            furnitureType = FurnitureType.FULLY_FURNISHED,
        )
        doReturn(stated).whenever(listingClient).get(501)

        val card = render(APPROVED.copy(mandateType = MandateType.LISTING)).selectFirst("[data-listing-card]")!!

        assertEquals(
            listOf("3 chambres", "2 salles de bains", "120 m²"),
            card.select("[data-listing-facts] li").map { it.text() },
        )
        assertEquals("Meublé", card.selectFirst("[data-listing-furnished]")?.text())
        assertTrue(card.selectFirst(".listing-card__title")!!.nextElementSibling()!!.hasAttr("data-listing-facts"))
        assertEquals(
            listOf("listing-card__media", "listing-card__body", "listing-card__aside"),
            card.children().map { it.className() },
        )
        assertEquals(
            listOf("listing-card__price", "listing-card__furnished"),
            card.selectFirst(".listing-card__aside")!!.children().map { it.className() },
        )

        // A draft states its facts too
        doReturn(stated.copy(status = ListingStatus.DRAFT, publishedAt = null)).whenever(listingClient).get(501)
        val draft = render(APPROVED.copy(mandateType = MandateType.LISTING)).selectFirst("[data-listing-card]")!!
        assertEquals(3, draft.select("[data-listing-facts] li").size)
    }

    @Test
    fun `approved - landlord with listing - a listing stating no fact shows no facts row`() {
        publishedListing()
        doReturn(
            ListingViewsTest.COMPLETE.copy(
                status = ListingStatus.PUBLISHED,
                publishedAt = ListingViewsTest.SENT,
                rooms = null,
                area = null,
            ),
        ).whenever(listingClient).get(501)

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        assertNotNull(page.selectFirst("[data-listing-card]"))
        assertNull(page.selectFirst("[data-listing-card] [data-listing-facts]"))
    }

    @Test
    fun `approved - landlord with listing published - activity`() {
        publishedListing()
        doReturn(listOf(VisitFixtures.summary(VisitFixtures.confirmed()), VisitFixtures.summary(VisitFixtures.completed())))
            .whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        assertEquals(
            "2 intéressés · 2 visites",
            page.selectFirst("[data-listing-stats] > span > span:last-child")?.text(),
        )
        // Directly under the steps and their summary, outside any panel
        val stats = page.selectFirst("[data-listing-stats]")!!
        assertEquals("p", stats.tagName())
        assertEquals("activity-stats", stats.className())
        assertTrue(page.selectFirst("[data-step-summary]")!!.nextElementSibling() === stats)
        assertNull(page.selectFirst("[data-panel=APPROVED] [data-listing-stats]"))
    }

    private fun publishedListing() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = ListingViewsTest.SENT))
            .whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, interested = 2, upcomingVisits = 1, completedVisits = 1)))
            .whenever(listingClient).stats(listOf(501L))
        doReturn(ListingViewsTest.PROPOSALS).whenever(matchClient).searchByListings(listOf(501), MatchRules.SENT)
        doReturn(ListingViewsTest.SEARCHES).whenever(mandateClient).searchByIds(listOf(207L, 204L, 305L), AGENT.id)
        doReturn(ListingViewsTest.CUSTOMERS).whenever(customerClient).search(listOf(14L, 17L))
        doReturn(emptyList<VisitSummary>())
            .whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)
    }

    private fun publishedListingWithApprovedSearches() {
        publishedListing()
        doReturn(ListingViewsTest.SEARCHES.map { it.copy(status = MandateStatus.APPROVED) })
            .whenever(mandateClient).searchByIds(listOf(207L, 204L, 305L), AGENT.id)
    }

    @Test
    fun `AC1 AC2 - a Listing Proposal card schedules its own Buyer's Visit`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        publishedListingWithApprovedSearches()

        val page = render(listingMandate())
        val box = page.selectFirst("#proposal-9002 [data-proposal-visit]")!!

        assertTrue(box.selectFirst(".match-fragment")!!.hasClass("match-fragment--empty"))
        assertEquals("Aucune visite", box.selectFirst(".match-fragment__title")?.text())
        assertNull(box.selectFirst("[data-visit-when]"))
        val action = box.selectFirst("[data-match-schedule-link]")!!
        assertEquals("Planifier une visite", action.text())
        assertEquals(
            "/mandates/204/visits?match=9002&back=/mandates/203%23proposal-9002-title",
            action.attr("href"),
        )
        assertTrue(action.hasClass("btn--secondary"))
        assertTrue(action.hasClass("btn--compact"))
    }

    @Test
    fun `AC3 - a booked Visit replaces the scheduling state on the Proposal card`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        publishedListingWithApprovedSearches()
        doReturn(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.confirmed().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
                ),
            ),
        ).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)

        doReturn(listingMandate()).whenever(mandateClient).get(201)
        val page = render(
            get("/mandates/201").flashAttr(MandateController.VISIT_OUTCOME, MandateController.VISIT_SCHEDULED),
        )
        val card = page.selectFirst("#proposal-9002")!!

        assertEquals(
            "Visite planifiée : le client a reçu par e-mail la date, l'adresse et son code.",
            page.selectFirst("[data-mandate-flash-text]")?.text(),
        )
        assertNotNull(card.selectFirst("[data-proposal-visit] [data-visit-title]"))
        assertNull(card.selectFirst("[data-match-schedule-link]"))
    }

    @Test
    fun `AC5 - another agent's Buyer keeps its Proposal card unchanged`() {
        publishedListingWithApprovedSearches()

        val card = render(listingMandate()).selectFirst("#proposal-9003")!!

        assertNull(card.selectFirst("[data-proposal-visit]"))
        assertNull(card.selectFirst("[data-match-schedule-link]"))
        assertNull(card.selectFirst("[data-proposal-link]"))
        assertNotNull(card.selectFirst("[data-proposal-protected]"))
    }

    @Test
    fun `AC6 - ineligible Listing Proposal cards show no scheduling state`() {
        publishedListingWithApprovedSearches()
        val proposed = render(listingMandate()).selectFirst("#proposal-9001")!!
        assertNull(proposed.selectFirst("[data-proposal-visit]"))
        assertNull(proposed.selectFirst("[data-match-schedule-link]"))

        publishedListing()
        assertNull(render(listingMandate()).selectFirst("[data-listing-proposals] [data-match-schedule-link]"))

        publishedListingWithApprovedSearches()
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.DRAFT)).whenever(listingClient).get(501)
        assertNull(render(listingMandate()).selectFirst("[data-listing-proposals] [data-match-schedule-link]"))

        publishedListingWithApprovedSearches()
        doReturn(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
                ),
            ),
        ).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)
        val open = render(listingMandate()).selectFirst("#proposal-9002")!!
        assertNotNull(open.selectFirst("[data-proposal-visit]"))
        assertNull(open.selectFirst("[data-match-schedule-link]"))

        doThrow(ResourceAccessException("down")).whenever(visitClient).searchByListings(any(), any(), any(), any())
        val unavailable = render(listingMandate())
        assertEquals(4, unavailable.select("[data-proposal]").size)
        assertNull(unavailable.selectFirst("[data-listing-proposals] [data-match-schedule-link]"))
    }

    @Test
    fun `AC7 - an ended Listing mandate keeps its Proposal cards read-only`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        endedListing(MandateStatus.CLOSED, ListingStatus.RENTED, answered)

        val page = render(get("/mandates/201"))

        assertNotNull(page.selectFirst("[data-listing-proposals] [data-proposal]"))
        assertNull(page.selectFirst("[data-listing-proposals] [data-proposal-visit]"))
        assertNull(page.selectFirst("[data-listing-proposals] [data-match-schedule-link]"))
    }

    @Test
    fun `AC3 - cancelled and closed listing mandates render the listing activity line`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.CANCELLED)).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, interested = 1))).whenever(listingClient).stats(listOf(501L))

        val cancelled = render(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
        val stats = cancelled.selectFirst("[data-listing-stats]")!!
        assertEquals("p", stats.tagName())
        assertEquals("activity-stats", stats.className())
        assertEquals("1 intéressé", cancelled.selectFirst("[data-listing-stats] > span > span:last-child")?.text())
        assertTrue(cancelled.selectFirst("[data-step-summary]")!!.nextElementSibling() === stats)
        assertNull(cancelled.selectFirst("[data-listing-section]"))
        assertNotNull(cancelled.selectFirst("[data-listing-proposals]"))

        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.RENTED)).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, interested = 1, completedVisits = 1, offers = 1)))
            .whenever(listingClient).stats(listOf(501L))

        val closed = render(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED))

        assertEquals(
            "1 intéressé · 1 visite · 1 offre",
            closed.selectFirst("[data-listing-stats] > span > span:last-child")?.text(),
        )

        // A CANCELLED listing mandate whose listing is still published shows its line and its read-only history
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = ListingViewsTest.SENT))
            .whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, interested = 1))).whenever(listingClient).stats(listOf(501L))

        val cancelledPublished =
            render(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))

        assertEquals(
            "1 intéressé",
            cancelledPublished.selectFirst("[data-listing-stats] > span > span:last-child")?.text(),
        )
        assertNotNull(cancelledPublished.selectFirst("[data-listing-proposals]"))
        assertNull(cancelledPublished.selectFirst("[data-listing-section]"))
    }

    @Test
    fun `AC4 - no line on an unpublished active listing, an ended mandate without a listing or all-zero stats`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.LISTING).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, interested = 2, completedVisits = 1)))
            .whenever(listingClient).stats(listOf(501L))

        val draft = render(APPROVED.copy(mandateType = MandateType.LISTING))
        assertNull(draft.selectFirst("[data-listing-stats]"))
        verify(listingClient, never()).stats(any())

        doReturn(null).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        val noListing = render(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
        assertNull(noListing.selectFirst("[data-listing-stats]"))
        verify(listingClient, never()).stats(any())

        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.CANCELLED)).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501))).whenever(listingClient).stats(listOf(501L))

        val zero = render(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))

        assertNull(zero.selectFirst("[data-listing-stats]"))
    }

    @Test
    fun `AC5 - a failed listing stats read leaves the mandate page intact`() {
        publishedListing()
        doReturn(ListingViewsTest.IMAGES).whenever(listingClient).images(501)
        doThrow(ResourceAccessException("down")).whenever(listingClient).stats(any())

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        assertNull(page.selectFirst("[data-listing-stats]"))
        assertNotNull(page.selectFirst("[data-listing-section]"))
        assertNotNull(page.selectFirst("[data-listing-proposals]"))
        assertNull(page.selectFirst("[data-mandate-flash]"))
        assertTrue(page.select("[data-listing-section] .alert, [data-listing-proposals] .alert").isEmpty())
    }

    @Test
    fun `AC6 - stayed cards and the other mandate sections are unchanged`() {
        withStayMatches(
            listOf(liveMatch, stayedMatch),
            published = listOf(MatchFixtures.LISTING_B.copy(cityId = DOUALA, neighborhoodId = BONAPRISO)),
            closed = listOf(closedListing()),
        )
        doReturn(
            listOf(offerSummary(id = 8010, number = "OFF-2026-000701", matchId = 9001, status = OfferStatus.EXPIRED)),
        ).whenever(offerClient).search(201L)

        val search = render(APPROVED)
        val section = search.selectFirst("section[data-matches-section]")!!
        assertEquals(listOf("Nouveaux · Retenus", "Terminés"), section.select(".matches__group-title").map { it.text() })
        val card = section.selectFirst("[data-match-id=9001][data-match-stayed]")!!
        assertNotNull(card.selectFirst("[data-match-offer-line]"))
        assertEquals("Faire une offre", card.selectFirst("[data-match-offer-new]")?.text())

        publishedListing()
        doReturn(ListingViewsTest.IMAGES).whenever(listingClient).images(501)

        val listing = render(APPROVED.copy(mandateType = MandateType.LISTING))

        assertNotNull(listing.selectFirst("[data-listing-proposals] [data-proposal]"))
        assertNotNull(listing.selectFirst("[data-listing-section] [data-listing-card]"))
        assertNotNull(listing.selectFirst("[data-listing-stats]"))

        doReturn(mapOf(501L to ListingStats(501, interested = 1))).whenever(listingClient).stats(listOf(501L))
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        doReturn(answered)
            .whenever(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))
        doReturn(ListingViewsTest.SEARCHES).whenever(mandateClient).searchByIds(any(), any())
        doReturn(ListingViewsTest.CUSTOMERS).whenever(customerClient).search(any())

        val closed = render(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED))

        assertNotNull(closed.selectFirst("[data-listing-proposals] [data-proposal]"))
        assertEquals(
            "1 intéressé",
            closed.selectFirst("[data-listing-stats] > span > span:last-child")?.text(),
        )
        assertNull(closed.selectFirst("[data-listing-section]"))
        assertTrue(closed.select("[data-listing-section] img, [data-listing-card] img").isEmpty())
    }

    @Test
    fun `AC7 - the listing activity line keeps the shared band, prefix and no-break counts`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.CANCELLED)).whenever(listingClient).get(501)
        doReturn(mapOf(501L to ListingStats(501, interested = 1))).whenever(listingClient).stats(listOf(501L))

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
        val stats = page.selectFirst("[data-listing-stats]")!!

        assertEquals("p", stats.tagName())
        assertEquals("activity-stats", stats.className())
        assertNotNull(stats.selectFirst("svg[aria-hidden=true]"))
        assertEquals("Activité de l'annonce :", stats.selectFirst(".visually-hidden")?.text())
        assertTrue(stats.selectFirst("span > span:last-child")!!.wholeText().contains("1\u00A0intéressé"))
    }

    @Test
    fun `approved - landlord with listing published - another agent's client names that agent`() {
        publishedListing()
        doReturn(
            ProfileFixtures.AGENT.copy(
                id = 30,
                party = ProfileFixtures.AGENT.party.copy(id = 130, firstName = "Clarisse", lastName = "Mbarga"),
            ),
        ).whenever(agentClient).get(30)

        val card = render(APPROVED.copy(mandateType = MandateType.LISTING))
            .selectFirst("[data-listing-proposals] [data-proposal-protected]")!!.parents().first { it.hasAttr("data-proposal") }

        val footer = card.selectFirst("[data-agent-card]")!!
        assertEquals("Clarisse Mbarga", footer.selectFirst(".agent-card__name")?.text())
        assertEquals(
            "/agent?id=30&back=/mandates/203%23proposals-title",
            footer.selectFirst("a.agent-card__name")?.attr("href"),
        )
        assertEquals("https://wa.me/237670000001", footer.selectFirst("a.agent-card__whatsapp")?.attr("href"))
        // At the bottom of the card, not under its title.
        assertEquals("agent-card", card.selectFirst("article")!!.children().last()!!.className())
    }

    @Test
    fun `approved - landlord with listing published - proposals`() {
        publishedListing()

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        val section = page.selectFirst("[data-listing-proposals]")!!
        assertEquals("Suivi des correspondances", section.selectFirst("h2")?.text())
        assertEquals(
            listOf("Client d'un autre agent", "Sandrine Eboa", "Carine Ndongo", "Sandrine Eboa"),
            section.select("[data-proposal-client]").map { it.text() },
        )
        // Another agent's client: not a link
        assertEquals("span", section.selectFirst("[data-proposal-protected]")?.tagName())
        // ...and its agent unknown here: the footer's generic wording
        assertEquals("un autre agent", section.selectFirst("[data-proposal] [data-agent-card] .agent-card__name")?.text())
        assertEquals(
            listOf(
                "/mandates/204#matches-title",
                "/mandates/207#matches-title",
                "/mandates/204#matches-title",
            ),
            section.select("a[data-proposal-link]").map { it.attr("href") },
        )
        assertEquals("status-tag status-tag--success", section.selectFirst("[data-proposal-tag]")?.className())
        assertEquals("Intéressé le 29 oct. 2026", section.select("[data-proposal-summary]")[1].text())
        assertEquals(
            listOf("Intéressés (2)", "En attente", "Terminés"),
            section.select("h3.assignments__group-title").map { it.text() },
        )
        assertNull(section.selectFirst("[data-proposals-empty]"))
        assertNull(section.selectFirst("[data-visits-unavailable]"))
        assertNull(page.selectFirst("[data-listing-visits]"))
        assertNull(page.selectFirst("[data-proposals-in-visit]"))
        // #632: after the progress, before the search's Suivi and the terms
        val above = section.previousElementSiblings().first { it.tagName() == "section" }
        assertEquals("section mandate-progress", above.className(), above.outerHtml())
    }

    @Test
    fun `AC4 - the listing proposals section has no intro paragraph`() {
        publishedListing()
        val section = render(APPROVED.copy(mandateType = MandateType.LISTING))
            .selectFirst("[data-listing-proposals]")!!
        assertEquals("Suivi des correspondances", section.selectFirst("h2")?.text())
        assertFalse(section.text().contains("Les visites à confirmer d'abord."))
    }

    @Test
    fun `AC2 - the mandate sections are section blocks in one section list`() {
        publishedListing()
        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        assertTrue(page.select("[data-mandate] > .section-list > section.section").isNotEmpty())
        assertTrue(page.select(".home-section").isEmpty())
        assertTrue(page.selectFirst("section.mandate-progress")!!.hasClass("section"))
        assertTrue(page.selectFirst("[data-documents]")!!.parent()!!.hasClass("section-list"))
        assertTrue(page.selectFirst("[data-listing-section]")!!.hasClass("section"))
    }

    @Test
    fun `AC5 - the mandate empty states are section-empty boxes`() {
        withMatches()
        doReturn(mapOf(201L to MandateStats(201))).whenever(mandateClient).stats(listOf(201))
        val page = render(APPROVED)

        val empty = page.selectFirst("[data-match-empty]")!!
        assertTrue(empty.hasClass("section-empty"))
        assertEquals(
            "Aucun bien correspondant : une annonce publiée qui correspondra apparaîtra ici et vous recevrez un e-mail.",
            plain(empty),
        )
    }

    @Test
    fun `approved - landlord with listing published - an open visit stays in its card`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        publishedListing()
        doReturn(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
                ),
            ),
        ).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        val card = page.selectFirst("[data-proposal][id^=proposal-]")!!
        assertEquals("proposal-9002", card.id())
        assertNotNull(card.selectFirst("[data-proposal-visit]"))
        assertNull(card.selectFirst("[data-proposal-tag]"))
        assertEquals("sam. 7 novembre 2026 à 10:30", card.selectFirst("a.match-fragment__title [data-visit-when]")?.text())
        assertEquals("/visits/7001?back=/mandates/203%23proposals-title", card.selectFirst("a.match-fragment__title")?.attr("href"))
        assertNotNull(card.selectFirst(".match-fragment__head .match-fragment__icon svg"))
        assertEquals("À confirmer", card.selectFirst(".match-fragment .status-tag--warning")?.text())
        assertEquals("Sur place", card.selectFirst("[data-visit-medium]")?.text())
        assertNull(card.selectFirst("[data-visit-kind]"))
        assertEquals("Il reste 47 h pour confirmer", card.selectFirst("[data-visit-timer]")?.text())
        assertNull(card.selectFirst("[data-visit-schedule]"))
        assertNull(card.selectFirst("[data-visit-schedule-form]"))
        assertEquals("Envoyé le 28 oct. 2026", card.selectFirst("[data-proposal-summary]")?.text())
        assertNull(page.selectFirst("[data-proposal-outcomes]"))
        assertNull(page.selectFirst("section[data-listing-visits]"))
        assertNull(page.selectFirst("[data-proposals-in-visit]"))
    }

    @Test
    fun `approved - landlord with listing published - a hosted visit sits in its proposal card`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        publishedListing()
        doReturn(
            listOf(
                CoBrokerageVisitSummary(
                    id = 8001, listingId = 501, matchId = 9003, agentId = VisitFixtures.OTHER_AGENT_ID,
                    status = VisitStatus.CHECKED_IN, type = VisitType.VIDEO,
                    scheduledAt = date("2026-11-22T09:30:00Z"), // 10:30 in the tenant's Africa/Douala
                ),
            ),
        ).whenever(visitClient).coBrokerageOnListing(501)

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))
        val card = page.selectFirst("#proposal-9003")!!

        assertNull(card.selectFirst("[data-proposal-tag]"))
        assertEquals("dim. 22 novembre 2026 à 10:30", card.selectFirst("[data-hosted-visit-when]")?.text())
        assertEquals("Visite vidéo", card.selectFirst("[data-hosted-visit-type]")?.text())
        assertEquals("En cours", card.selectFirst("[data-hosted-visit-progress]")?.text())
        // Read-only and private: no visit page, no second agent card, no customer, no listing line
        assertNull(card.selectFirst("[data-visit-schedule]"))
        assertEquals(1, card.select("[data-agent-card]").size)
        assertFalse(card.selectFirst("[data-proposal-hosted-visit]")!!.text().contains("Sandrine Eboa"))
        assertNull(page.selectFirst("[data-co-brokerage-visits]"))
    }

    @Test
    fun `a confirmed hosted visit has no en-cours tag and no visit page link`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        publishedListing()
        doReturn(
            listOf(
                CoBrokerageVisitSummary(
                    id = 8001, listingId = 501, matchId = 9003, agentId = VisitFixtures.OTHER_AGENT_ID,
                    status = VisitStatus.CONFIRMED, type = VisitType.ON_SITE,
                    scheduledAt = date("2026-11-22T09:30:00Z"),
                ),
            ),
        ).whenever(visitClient).coBrokerageOnListing(501)

        val card = render(APPROVED.copy(mandateType = MandateType.LISTING)).selectFirst("#proposal-9003")!!

        assertEquals("Sur place", card.selectFirst("[data-hosted-visit-type]")?.text())
        assertNull(card.selectFirst("[data-hosted-visit-progress]"))
        assertNull(card.selectFirst("[data-visit-schedule]"))
    }

    @Test
    fun `a hosted visit with no proposal card renders nowhere`() {
        publishedListing()
        doReturn(
            listOf(
                CoBrokerageVisitSummary(
                    id = 8001, listingId = 501, matchId = 9999, agentId = VisitFixtures.OTHER_AGENT_ID,
                    status = VisitStatus.CONFIRMED, type = VisitType.ON_SITE, scheduledAt = Date(VisitFixtures.NOW),
                ),
            ),
        ).whenever(visitClient).coBrokerageOnListing(501)

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        assertNull(page.selectFirst("[data-proposal-hosted-visit]"))
        assertNull(page.selectFirst("[data-co-brokerage-visits]"))
        assertNull(page.selectFirst("[data-visits-unavailable]"))
    }

    @Test
    fun `approved - landlord with listing published - visits unavailable`() {
        publishedListing()
        doThrow(ResourceAccessException("down")).whenever(visitClient).searchByListings(any(), any(), any(), any())

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        val section = page.selectFirst("[data-listing-proposals]")!!
        assertEquals(
            "Les visites de ce bien ne peuvent pas être affichées pour le moment.",
            section.selectFirst("[data-visits-unavailable]")?.text(),
        )
        assertEquals(4, page.select("[data-proposals-list] li").size)
    }

    @Test
    fun `approved - landlord with listing published - not sent to anyone`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.PUBLISHED, publishedAt = ListingViewsTest.SENT))
            .whenever(listingClient).get(501)
        doReturn(emptyList<Any>()).whenever(matchClient).searchByListings(listOf(501), MatchRules.SENT)

        val section = render(APPROVED.copy(mandateType = MandateType.LISTING)).selectFirst("[data-listing-proposals]")!!

        assertNotNull(section.selectFirst("[data-proposals-empty]"))
        assertTrue(section.selectFirst("[data-proposals-empty]")!!.hasClass("section-empty"))
        assertEquals(
            "Aucun client pour l'instant : ce bien apparaîtra dans le Suivi des correspondances des clients dont la recherche correspond.",
            plain(section.selectFirst("[data-proposals-empty]")),
        )
        assertNull(section.selectFirst("[data-proposals-list]"))
    }

    @Test
    fun `approved - landlord with listing not published - active empty proposals`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.LISTING).whenever(listingClient).get(501)
        doReturn(emptyList<com.wutsi.ndopify.match.dto.Match>())
            .whenever(matchClient).searchByListings(listOf(501), MatchRules.SENT)

        val section = render(APPROVED.copy(mandateType = MandateType.LISTING))
            .selectFirst("[data-listing-proposals]")!!

        assertTrue(section.selectFirst("[data-proposals-empty]")!!.hasClass("section-empty"))
        assertEquals(
            "Aucun client pour l'instant : ce bien apparaîtra dans le Suivi des correspondances des clients dont la recherche correspond.",
            plain(section.selectFirst("[data-proposals-empty]")),
        )
        assertNull(section.selectFirst("[data-proposals-list]"))
    }

    @Test
    fun `approved - landlord with listing not published - no activity line`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.LISTING).whenever(listingClient).get(501)

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        assertNull(page.selectFirst("[data-listing-stats]"))
        verify(listingClient, never()).stats(any())
    }

    @Test
    fun `AC11 - a published listing under offer shows Sous offre on the mandate page`() {
        publishedListing()
        doReturn(
            ListingViewsTest.COMPLETE.copy(
                status = ListingStatus.PUBLISHED,
                publishedAt = ListingViewsTest.SENT,
                underOffer = true,
            ),
        ).whenever(listingClient).get(501)

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.UNDER_OFFER))

        assertNotNull(page.selectFirst("[data-listing-stats]"))
        assertEquals("Sous offre", page.selectFirst("[data-listing-card] [data-listing-status-tag]")?.text())
        assertNull(page.selectFirst("[data-listing-action]"))
    }

    @Test
    fun `approved - search has no listing`() {
        assertNull(render(APPROVED).selectFirst("[data-listing-section]"))
    }

    @Test
    fun `approved - landlord with listing - images unavailable - the placeholder, the section kept`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.LISTING).whenever(listingClient).get(501)
        doThrow(ResourceAccessException("down")).whenever(listingClient).images(501)

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        val section = page.selectFirst("[data-listing-section]")!!
        val card = section.selectFirst("[data-listing-card]")!!
        assertEquals("Photo indisponible", card.selectFirst("[data-listing-hero-placeholder-text]")?.text())
        assertNull(card.selectFirst("img[data-listing-hero]"))
        assertEquals(", annonce n° 501", card.selectFirst("[data-listing-number]")?.text()?.replace('\u00A0', ' '))
    }

    private fun assertVisibleTextHasNoListingNumber(page: Document) {
        val visible = page.clone()
        visible.select(".visually-hidden").remove()
        assertFalse(visible.text().contains("Annonce n°"), visible.text())
    }

    @Test
    fun closed() {
        val page = render(
            APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z")),
        )

        assertNull(page.selectFirst("[data-end]"))
        assertEquals(listOf("done", "done", "done", "done"), page.select("[data-mandate-steps] li").map { it.attr("data-state") })
        // A legacy close: no Offer to show, no *Location conclue* alert.
        assertNull(page.selectFirst("[data-main-offer]"))
        assertNull(page.selectFirst("[data-panel=CLOSED]"))
        assertNull(page.selectFirst("[data-closed-deal]"))
        assertFalse(page.text().contains("Location conclue"))
    }

    @Test
    fun `AC3 - a closed mandate renders no Location conclue or Vente conclue alert`() {
        val closed = APPROVED.copy(status = MandateStatus.CLOSED, dealOfferId = 8007, closedAt = date("2026-12-22T10:00:00Z"))
        doReturn(dealOffer()).whenever(offerClient).get(8007)

        listOf(closed, closed.copy(listingType = ListingType.SALE)).forEach { mandate ->
            val page = render(mandate)

            assertNull(page.selectFirst("[data-panel=CLOSED]"))
            assertNull(page.selectFirst("[data-closed-deal]"))
            assertNull(page.selectFirst("[data-closed-offer-link]"))
            assertTrue(page.select(".alert__title").none { it.text() == "Location conclue" || it.text() == "Vente conclue" })
        }
    }

    @Test
    fun `AC2 - a closed rental shows its deal Offer above the contact card`() {
        val closed = APPROVED.copy(
            status = MandateStatus.CLOSED,
            dealOfferId = 8007,
            closedAt = date("2026-12-22T10:00:00Z"),
        )
        doReturn(dealOffer()).whenever(offerClient).get(8007)

        val page = render(closed)
        val line = page.selectFirst("[data-main-offer] .match-fragment")!!

        assertTrue(line.hasClass("match__offer"))
        assertTrue(line.hasClass("match-fragment"))
        assertFalse(line.hasClass("match-fragment--empty"))
        assertTrue(page.body().html().indexOf("data-main-offer") < page.body().html().indexOf("contact-card"))
        assertEquals("Offre n° OFF-2026-000042", plain(line.selectFirst("[data-match-offer-link]")))
        assertEquals("/offers/8007?back=/mandates/201", line.selectFirst("[data-match-offer-link]")?.attr("href"))
        assertEquals("Clôturée", plain(line.selectFirst("[data-match-offer-tag]")))
        assertTrue(line.selectFirst("[data-match-offer-tag]")!!.hasClass("status-tag--success"))
        assertEquals("235K FCFA / mois", plain(line.selectFirst("[data-match-offer-price]")))
        assertEquals("· clôturée le 22 déc. 2026", plain(line.selectFirst("[data-match-offer-date]")))
        assertNull(line.selectFirst("[data-match-offer-new]"))
        assertNull(line.selectFirst("[data-proposal-offer-send]"))
        assertFalse(page.text().contains("Location conclue"))
    }

    @Test
    fun `AC2 - a closed sale shows its deal Offer without a month`() {
        val closed = APPROVED.copy(
            status = MandateStatus.CLOSED,
            listingType = ListingType.SALE,
            dealOfferId = 8020,
            closedAt = date("2026-12-22T10:00:00Z"),
        )
        doReturn(dealOffer(id = 8020, number = "OFF-2026-000041", price = 240000000, periodicity = PeriodicityType.NONE))
            .whenever(offerClient).get(8020)

        val page = render(closed)
        val line = page.selectFirst("[data-main-offer] .match-fragment")!!

        assertEquals("240M FCFA", plain(line.selectFirst("[data-match-offer-price]")))
        assertEquals("Clôturée", plain(line.selectFirst("[data-match-offer-tag]")))
        assertFalse(page.text().contains("Vente conclue"))
    }

    @Test
    fun `AC2 - a closed listing mandate links its received offer page`() {
        val closed = APPROVED.copy(
            status = MandateStatus.CLOSED,
            mandateType = MandateType.LISTING,
            dealOfferId = 8007,
            closedAt = date("2026-12-22T10:00:00Z"),
        )
        doReturn(dealOffer()).whenever(offerClient).get(8007)

        val page = render(closed)

        assertEquals(
            "/offers/8007?back=/mandates/201",
            page.selectFirst("[data-main-offer] [data-match-offer-link]")?.attr("href"),
        )
    }

    @Test
    fun `AC2 - closed deal Offer links return to the mandate`() {
        val closed = APPROVED.copy(
            status = MandateStatus.CLOSED,
            dealOfferId = 8007,
            closedAt = date("2026-12-22T10:00:00Z"),
        )
        doReturn(dealOffer()).whenever(offerClient).get(8007)

        val search = render(closed).selectFirst("[data-main-offer] [data-match-offer-link]")
        val listing = render(closed.copy(mandateType = MandateType.LISTING))
            .selectFirst("[data-main-offer] [data-match-offer-link]")

        assertEquals("/offers/8007?back=/mandates/201", search?.attr("href"))
        assertEquals("/offers/8007?back=/mandates/201", listing?.attr("href"))
    }

    @Test
    fun `AC4 - a failed deal Offer read shows it unavailable and no main Offer`() {
        val closed = APPROVED.copy(status = MandateStatus.CLOSED, dealOfferId = 8007)
        doThrow(ResourceAccessException("down")).whenever(offerClient).get(8007)

        val page = render(closed)

        assertEquals("Offre indisponible", page.selectFirst("[data-closed-offer-unavailable] .alert__title")?.text())
        assertNull(page.selectFirst("[data-main-offer]"))
        assertFalse(page.text().contains("Location conclue"))
    }

    @Test
    fun `an unknown listing type reads Location`() {
        val page = render(APPROVED.copy(listingType = ListingType.UNKNOWN))

        assertEquals("Location", page.selectFirst(".mandate-intro__tags [data-deal-tag]")?.text())
        assertNull(page.selectFirst("h1 [data-deal-tag]"))
    }

    @Test
    fun `a sale search's page words the buyer`() {
        val page = render(APPROVED.copy(listingType = ListingType.SALE))

        assertEquals("Acheteur · Maison", page.selectFirst("[data-mandate-title]")?.text())
        val tags = page.selectFirst(".mandate-intro__tags")!!
        assertEquals(listOf("Vente", "Actif"), tags.select(".status-tag").map { it.text() })
        assertEquals("status-tag status-tag--type", tags.selectFirst("[data-deal-tag]")?.className())
        assertNull(page.selectFirst("h1 [data-deal-tag]"))
        assertEquals("Acheteur", page.selectFirst("[data-contact-role]")?.text())
        assertEquals("L'acheteur", page.selectFirst("#contact-title")?.text())
        assertNull(page.selectFirst("[data-contact-edit]"))
        assertFalse(page.text().contains("Proposez des biens"))
        assertFalse(page.text().contains("au loyer de"))
        assertFalse(page.text().contains("locataire"))
    }

    @Test
    fun `a sale listing's page words the owner`() {
        val page = render(APPROVED.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE))

        assertEquals("Propriétaire · Maison", page.selectFirst("[data-mandate-title]")?.text())
        assertEquals("Vente", page.selectFirst(".mandate-intro__tags [data-deal-tag]")?.text())
        assertEquals("Propriétaire", page.selectFirst("[data-contact-role]")?.text())
        assertEquals("Le propriétaire", page.selectFirst("#contact-title")?.text())
        assertNull(page.selectFirst("[data-contact-edit]"))
        assertFalse(page.text().contains("Présentez le bien"))
        assertFalse(page.text().contains("vendeur"))
        assertFalse(page.text().contains("bailleur"))
    }

    @Test
    fun `AC1 - a sale listing's page names the proprietaire`() {
        val page = render(APPROVED.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE))

        assertEquals("Propriétaire · Maison", page.selectFirst("[data-mandate-title]")?.text())
        assertEquals("Propriétaire", page.selectFirst("[data-contact-role]")?.text())
        assertEquals("Le propriétaire", page.selectFirst("#contact-title")?.text())
        assertFalse(page.text().contains("vendeur"))
        assertFalse(page.text().contains("bailleur"))
    }

    @Test
    fun `AC2 - a rental search's mandate page names the locataire`() {
        val page = render(PENDING)

        assertEquals("Locataire · Maison", page.selectFirst("[data-mandate-title]")?.text())
        assertEquals("Locataire", page.selectFirst("[data-contact-role]")?.text())
        assertEquals("Le locataire", page.selectFirst("#contact-title")?.text())
        assertFalse(page.text().contains("au client"))
    }

    private fun dealOffer(
        id: Long = 8007,
        number: String = "OFF-2026-000042",
        price: Long = 235000,
        periodicity: PeriodicityType = PeriodicityType.MONTHLY,
    ) = Offer(
        id = id,
        number = number,
        status = OfferStatus.OWNER_APPROVED,
        price = Money(price, "XAF", periodicity),
        closedAt = date("2026-12-22T10:00:00Z"),
        closeReason = com.wutsi.ndopify.offer.dto.OfferCloseReason.DEAL_CLOSED,
        signatures = listOf(
            OfferSignature(
                role = OfferSignatureRole.BUYER,
                decision = OfferSignatureDecision.SIGNED,
                decidedAt = date("2026-12-10T08:14:00Z"),
            ),
            OfferSignature(
                role = OfferSignatureRole.OWNER,
                decision = OfferSignatureDecision.SIGNED,
                decidedAt = date("2026-12-13T15:00:00Z"),
            ),
        ),
    )

    @Test
    fun `no close link on an approved mandate`() {
        val page = render(APPROVED)

        assertNull(page.selectFirst("a[data-close-link]"))
        assertFalse(page.text().contains("Fermer le mandat"))
    }

    @Test
    fun cancelled() {
        val page = render(
            PENDING.copy(
                status = MandateStatus.CANCELLED,
                closedAt = date("2026-10-19T10:00:00Z"),
                cancellationCode = MandateCancellationCode.CHANGE_OF_PLANS,
                cancellationReason = "Il reste chez lui",
            ),
        )

        val panel = page.selectFirst("[data-panel=CANCELLED]")!!
        assertEquals("Le 19 oct. 2026 : changement de projet.", panel.select("p")[1].text())
        assertEquals("Il reste chez lui", panel.selectFirst("[data-cancellation-reason]")?.text())
        assertEquals("Annulé", page.selectFirst("[data-step=CLOSED] .mandate-steps__label")?.text())
        assertNull(page.selectFirst("[data-end]"))

        val steps = page.select("[data-mandate-steps] li")
        assertEquals(listOf("done", "done", "todo", "done"), steps.map { it.attr("data-state") })
        assertNull(steps[2].selectFirst(".tracker__mark svg"))
        assertEquals(listOf(false, false, false, true), steps.map { it.hasClass("mandate-steps__step--cancelled") })
        assertNull(steps[2].selectFirst(".tracker__mark .visually-hidden"))
    }

    @Test
    fun `match - an accepted match without a visit books it from its card`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED, proposedAt = proposedAt))
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

        val page = render(APPROVED)

        assertNull(page.selectFirst("[data-contact-actions]"))
        assertNull(page.selectFirst("[data-contact-schedule]"))

        val card = page.selectFirst("[data-match-id=9001]")!!
        val box = card.selectFirst("[data-match-schedule]")!!
        assertTrue(box.hasClass("match-fragment--empty"))
        assertEquals("Aucune visite", box.selectFirst(".match-fragment__title")?.text())
        assertNull(box.selectFirst("[data-visit-when]"))
        val action = box.selectFirst("[data-match-schedule-link]")!!
        assertEquals("Planifier une visite", action.text())
        assertEquals("/mandates/201/visits?match=9001", action.attr("href"))
        assertTrue(action.hasClass("btn--secondary"))
        assertTrue(action.hasClass("btn--compact"))
        assertTrue(action.hasClass("match-fragment__cta"))
    }

    @Test
    fun `an under-offer search shows no visit scheduling state`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

        val page = render(APPROVED.copy(status = MandateStatus.UNDER_OFFER))

        assertNull(page.selectFirst("[data-match-schedule]"))
    }

    @Test
    fun `match - no visit box once the accepted match has a visit`() {
        withVisits(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001)))

        val page = render(APPROVED)

        val card = page.selectFirst("[data-match-id=9001]")!!
        assertNull(card.selectFirst("[data-match-schedule]"))
        assertNull(page.selectFirst("[data-contact-actions]"))
    }

    @Test
    fun `match - no visit box for a proposed match`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.PROPOSED, proposedAt = proposedAt))

        assertNull(render(APPROVED).selectFirst("[data-match-schedule]"))
    }

    @Test
    fun `match - no visit box on a landlord's mandate`() {
        assertNull(render(APPROVED.copy(mandateType = MandateType.LISTING)).selectFirst("[data-match-schedule]"))
    }

    @Test
    fun `contact - a scheduled visit is confirmed at the top`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED, proposedAt = proposedAt))
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

        val page = render(get("/mandates/201").flashAttr(MandateController.VISIT_OUTCOME, MandateController.VISIT_SCHEDULED))

        assertEquals(
            "Visite planifiée : le client a reçu par e-mail la date, l'adresse et son code.",
            page.selectFirst("[data-mandate-flash-text]")?.text(),
        )
        assertEquals("alert alert--success", page.selectFirst("[data-mandate-flash]")?.className())
    }

    @Test
    fun `AC2 - a visit confirmed from the visit page shows its success flash`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED, proposedAt = proposedAt))
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

        val page = render(get("/mandates/201").flashAttr("visitOutcome", "confirmed"))

        assertEquals(
            "Visite confirmée : le client a reçu date, adresse et code par e-mail.",
            page.selectFirst("[data-mandate-flash-text]")?.text(),
        )
        assertEquals("alert alert--success", page.selectFirst("[data-mandate-flash]")?.className())
        assertEquals("status", page.selectFirst("[data-mandate-flash]")?.attr("role"))
        assertEquals("-1", page.selectFirst("[data-mandate-flash]")?.attr("tabindex"))
        assertNull(render(get("/mandates/201")).selectFirst("[data-mandate-flash]"))
    }

    @Test
    fun `contact - a refused slot warns`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED, proposedAt = proposedAt))
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

        val page = render(get("/mandates/201").flashAttr(MandateController.VISIT_OUTCOME, MandateController.VISIT_INVALID_SLOT))

        assertEquals(
            "Ce créneau n'est plus disponible. Choisissez-en un autre.",
            page.selectFirst("[data-mandate-flash-text]")?.text(),
        )
        assertEquals("alert alert--warning", page.selectFirst("[data-mandate-flash]")?.className())
    }

    @Test
    fun contact() {
        val page = render(PENDING.copy(preferredContactPeriod = com.wutsi.ndopify.listing.dto.ContactPeriodType.MORNING))

        val card = page.selectFirst(".contact-card")!!
        assertEquals("Le locataire", page.selectFirst("#contact-title")?.text())
        assertEquals("visually-hidden", page.selectFirst("#contact-title")?.className()) // For screen readers only
        // Right under the title, above the progress
        val contact = page.selectFirst("section[aria-labelledby=contact-title]")!!
        assertEquals(
            "section mandate-progress",
            contact.nextElementSiblings().first { it.tagName() == "section" }.className(),
        )
        assertNull(page.selectFirst(".contact-person"))
        assertEquals("Locataire", card.selectFirst("[data-contact-role]")?.text())
        assertEquals("Ray Sponsible", card.selectFirst("[data-contact=name]")?.text())
        assertEquals("à appeler le matin", card.selectFirst("[data-contact-period]")?.text())
        // The number is a tel: link, with a compact WhatsApp button beside it
        assertEquals("tel:+237699123456", card.selectFirst("a[data-contact=phone]")?.attr("href"))
        assertEquals("+237 6 99 12 34 56", card.selectFirst("[data-contact-number]")?.text())
        assertEquals("Appeler Ray Sponsible au +237 6 99 12 34 56", card.selectFirst("a[data-contact=phone]")?.attr("aria-label"))
        assertEquals("https://wa.me/237699123456", card.selectFirst("a[data-contact=whatsapp]")?.attr("href"))
        assertEquals("Écrire à Ray Sponsible sur WhatsApp", card.selectFirst("a[data-contact=whatsapp]")?.attr("aria-label"))
        assertTrue(card.selectFirst("a[data-contact=whatsapp]")!!.hasClass("btn"))
        assertFalse(card.selectFirst("a[data-contact=whatsapp]")!!.hasClass("btn--primary"))
        // The e-mail
        assertEquals("mailto:ray@gmail.com", card.selectFirst("a[data-contact=email]")?.attr("href"))
        assertNull(card.selectFirst(".listing-agent__photo"))
    }

    @Test
    fun `contact - the nationality of the tenant's country has no badge`() {
        val card = render(PENDING.copy(nationality = "CM", expat = false)).selectFirst(".contact-card")!!

        assertEquals("Nationalité : Cameroun", card.selectFirst(".contact-card__nationality")?.text()?.replace('\u00a0', ' '))
        assertNull(card.selectFirst(".status-tag--profile"))
    }

    @Test
    fun `contact - an expat's nationality carries the Expat badge, in the card only`() {
        val page = render(PENDING.copy(nationality = "FR", expat = true))

        val line = page.selectFirst(".contact-card .contact-card__nationality")!!
        assertEquals("France", line.selectFirst("[data-contact=nationality]")?.text())
        assertEquals("Expat", line.select(".status-tag--profile").single().text())
        assertEquals(1, page.select(".status-tag--profile").size)
        assertNull(page.selectFirst(".mandate-intro .status-tag--profile"))
    }

    @Test
    fun `contact - a mandate without a nationality reads Non renseignée`() {
        val card = render(PENDING.copy(nationality = null, expat = false)).selectFirst(".contact-card")!!

        assertEquals("Nationalité : Non renseignée", card.selectFirst(".contact-card__nationality")?.text()?.replace('\u00a0', ' '))
        assertNull(card.selectFirst(".status-tag--profile"))
    }

    @Test
    fun `contact - no Modifier on the card, the mandate's own Modifier le mandat edits the nationality`() {
        for (status in listOf(MandateStatus.ASSIGNED, MandateStatus.PENDING_APPROVAL)) {
            val page = render(PENDING.copy(status = status))
            assertNull(page.selectFirst(".contact-card [data-contact-edit]"), "for $status")
            assertNull(page.selectFirst(".contact-card [data-contact-actions]"), "for $status")
            assertNotNull(page.selectFirst("[data-edit-link]"), "for $status")
        }
    }

    @Test
    fun `contact - closed, no action row`() {
        val page = render(APPROVED.copy(status = MandateStatus.CLOSED))

        assertNull(page.selectFirst("[data-contact-edit]"))
        assertNull(page.selectFirst("[data-contact-actions]"))
        assertNotNull(page.selectFirst("[data-contact=phone]"))
    }

    @Test
    fun `contact - no phone`() {
        doReturn(CUSTOMER.copy(whatsappNumber = "")).whenever(customerClient).get(555)

        val page = render(get("/mandates/201"))
        val card = page.selectFirst(".contact-card")!!

        assertNull(card.selectFirst("[data-contact=whatsapp]"))
        assertNull(card.selectFirst("[data-contact=phone]"))
        assertEquals("mailto:ray@gmail.com", card.selectFirst("a[data-contact=email]")?.attr("href"))
    }

    @Test
    fun `contact - no email`() {
        doReturn(CUSTOMER.copy(party = CUSTOMER.party.copy(email = ""))).whenever(customerClient).get(555)

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst("[data-contact=email]"))
        assertNotNull(page.selectFirst("[data-contact=phone]"))
    }

    @Test
    fun `contact - no period`() {
        val page = render(MANDATE)

        assertNull(page.selectFirst("[data-contact-period]"))
        assertFalse(page.selectFirst(".contact-card")!!.text().contains("à appeler"))
    }

    @Test
    fun `contact unavailable`() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(customerClient).get(any())

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst(".contact-card"))
        assertNotNull(page.selectFirst("[data-contact-unavailable]"))
        assertNull(page.selectFirst("[data-contact-edit]"))
        assertNotNull(page.selectFirst("[data-terms-section]"))
    }

    @Test
    fun criteria() {
        val page = render(get("/mandates/201"))

        assertEquals("Sa recherche", page.selectFirst("#search-title")?.text())
        assertEquals("review review--reference", page.selectFirst("[data-mandate-key-criteria]")?.attr("class"))
        val key = page.select("[data-mandate-key-criteria] .review__item")
        assertEquals(
            listOf("Secteurs", "Budget", "Emménagement", "Type de bien", "Autres précisions"),
            key.map { it.selectFirst("dt")?.text() },
        )
        // The fragment keeps the criteria's line breaks (`review__multiline` = `white-space: pre-line`).
        assertTrue(key.all { it.selectFirst("dd")!!.hasClass("review__multiline") })
        assertEquals("Maison, 3 chambres", key[3].selectFirst("dd")?.text())
        assertEquals("Voir tous les critères (3)", page.selectFirst("[data-mandate-more] summary")?.text())
        assertEquals("review review--reference", page.selectFirst("[data-mandate-criteria]")?.attr("class"))
        assertEquals(3, page.select("[data-mandate-criteria] .review__item").size)
    }

    @Test
    fun `documents note for a land purchase`() {
        val page = render(LAND_SALE)

        val key = page.select("[data-mandate-key-criteria] .review__item")
        val documents = key.last()!!
        assertEquals("Documents exigés", documents.selectFirst("dt")?.text())
        assertEquals("Titre foncier · Plan de bornage", documents.selectFirst("dd")?.text())
        assertEquals(
            "Les biens à vendre dont le propriétaire n'a déclaré aucun de ces documents ne vous sont pas proposés. " +
                "Un seul de ces documents déclaré suffit.",
            page.selectFirst("[data-mandate-documents-note]")?.text(),
        )
    }

    @Test
    fun `no documents note without a requirement`() {
        val page = render(LAND_SALE.copy(titleDocuments = emptyList()))

        assertNull(page.selectFirst("[data-mandate-documents-note]"))
        assertTrue(
            page.select("[data-mandate-key-criteria] .review__item")
                .any { it.selectFirst("dt")?.text() == "Documents exigés" && it.selectFirst("dd")?.text() == "Aucun document exigé" },
        )
    }

    @Test
    fun `no documents note for a rental`() {
        assertNull(render(APPROVED).selectFirst("[data-mandate-documents-note]"))
    }

    @Test
    fun `a non-land sale shows its documents and the note`() {
        val page = render(LAND_SALE.copy(propertyType = PropertyType.HOUSE))

        assertEquals(
            "Les biens à vendre dont le propriétaire n'a déclaré aucun de ces documents ne vous sont pas proposés. " +
                "Un seul de ces documents déclaré suffit.",
            page.selectFirst("[data-mandate-documents-note]")?.text(),
        )
        assertTrue(
            (page.select("[data-mandate-key-criteria] .review__item") + page.select("[data-mandate-criteria] .review__item"))
                .any {
                    it.selectFirst("dt")?.text() == "Documents exigés" &&
                        it.selectFirst("dd")?.text() == "Titre foncier · Plan de bornage"
                },
        )
    }

    @Test
    fun locked() {
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(mandateClient).get(201)

        val page = render(get("/mandates/201"))

        assertEquals("Mandat non accepté", page.selectFirst("[data-mandate-locked] h1")?.text())
        val body = page.selectFirst("[data-mandate-locked] p")!!
        assertEquals("Acceptez-le depuis votre espace agent pour voir le détail et le client.", body.text())
        assertEquals("Acceptez-le depuis votre espace agent", body.selectFirst("a")?.text())
        assertEquals("/#mandates-title", body.selectFirst("a")?.attr("href"))
        assertNull(page.selectFirst("[data-mandate]"))
        assertEquals("/#mandates-title", page.selectFirst(".back-link a")?.attr("href"))
        assertNull(page.selectFirst("a[data-edit-link]"))
    }

    @Test
    fun `signed out - no user menu`() {
        SecurityContextHolder.clearContext()

        assertNull(render(get("/mandates/201")).selectFirst("nav.user-menu"))
    }

    // Send for approval, close, cancel

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = [
            "sent | success | Mandat envoyé à ray@gmail.com pour signature.",
            "resent | success | Mandat renvoyé à ray@gmail.com pour signature.",
            "closed | success | Mandat fermé : félicitations pour ce bail !",
            "cancelled | success | Mandat annulé. Il ne figure plus dans vos mandats en cours.",
            "saved | success | Mandat modifié.",
            "saved-unsent | success | Mandat modifié. L'ancienne version ne peut plus être signée : envoyez-le à nouveau pour que le locataire signe la nouvelle.",
            "changed | warning | Ce mandat a changé entre-temps : vérifiez son état avant de recommencer.",
            "error | error | Action impossible pour le moment. Réessayez dans quelques instants.",
        ],
    )
    fun outcome(outcome: String, style: String, text: String) {
        val flash = render(get("/mandates/201").flashAttr("outcome", outcome)).selectFirst("[data-mandate-flash]")!!

        assertEquals("alert alert--$style", flash.className())
        assertEquals("-1", flash.attr("tabindex"))
        assertEquals(text, flash.text())
    }

    @Test
    fun `saved - assigned`() {
        doReturn(MANDATE).whenever(mandateClient).get(201)

        assertEquals("Mandat modifié.", render(get("/mandates/201").flashAttr("outcome", "saved")).selectFirst("[data-mandate-flash]")?.text())
    }

    @Test
    fun `no outcome`() {
        assertNull(render(get("/mandates/201")).selectFirst("[data-mandate-flash]"))
    }

    @Test
    fun `end close renders the page, not a wizard`() {
        // The closing wizard is retired (#520): ?end=close is not a known form and changes nothing.
        val page = render(get("/mandates/201?end=close"))

        assertNull(page.selectFirst("form[data-end-form=close]"))
        assertNull(page.selectFirst("[data-close-link]"))
    }

    @Test
    fun `cancel form`() {
        val page = render(get("/mandates/201?end=cancel"))

        assertNull(page.selectFirst("form[data-end-form=close]"))
        val form = page.selectFirst("form[data-end-form=cancel]")!!
        assertFalse(form.hasAttr("hidden"))
        assertEquals("/mandates/201/cancel", form.attr("action"))
        assertEquals("Annuler le mandat", form.selectFirst("h2")?.text())
        assertEquals("Le mandat s'arrêtera sans bail. Définitif.", form.selectFirst("h2")?.nextElementSibling()?.text())
        assertEquals("Confirmer l'annulation", form.selectFirst("button[type=submit]")?.text())
        assertEquals("btn btn--danger", form.selectFirst("button[type=submit]")?.className())
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first()?.tagName())
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        assertNull(form.selectFirst(".alert__title"))
        assertEquals("end-title", form.selectFirst("h2")?.id())
        assertEquals("Confirmer l'annulation", form.selectFirst(".form__actions button[type=submit]")?.text())
        assertEquals("Retour", form.selectFirst(".form__actions a")?.text())
        assertEquals(
            listOf("FOUND_INDEPENDENTLY", "FOUND_VIA_OTHER_AGENT", "CHANGE_OF_PLANS", "UNREALISTIC_CRITERIA", "UNSATISFACTORY_SERVICE", "OTHER"),
            form.select("input[name=cancellationCode]").map { it.attr("value") },
        )
        assertNull(form.selectFirst("input[name=finalPrice]"))
    }

    @Test
    fun `cancel form - a sale says sans vente`() {
        doReturn(APPROVED.copy(listingType = ListingType.SALE)).whenever(mandateClient).get(201)

        val form = render(get("/mandates/201?end=cancel")).selectFirst("form[data-end-form=cancel]")!!

        assertEquals(
            "Le mandat s'arrêtera sans vente. Définitif.",
            form.selectFirst("h2")?.nextElementSibling()?.text(),
        )
    }

    @Test
    fun `cancel form - no code`() {
        val page = render(post("/mandates/201/cancel").param("cancellationReason", "Pourquoi pas"))

        val form = page.selectFirst("form[data-end-form=cancel]")!!
        assertEquals("Choisissez la raison de l'annulation.", form.selectFirst("#cancellationCode-error")?.text())
        assertFalse(form.selectFirst("#cancellationCode-error")!!.hasAttr("hidden"))
        assertEquals("Pourquoi pas", form.selectFirst("textarea[name=cancellationReason]")?.text())
    }

    @Test
    fun `cancel form - code kept`() {
        val page = render(post("/mandates/201/cancel").param("cancellationCode", "OTHER").param("cancellationReason", "x".repeat(501)))

        assertTrue(page.selectFirst("input[name=cancellationCode][value=OTHER]")!!.hasAttr("checked"))
        assertFalse(page.selectFirst("#cancellationReason-error")!!.hasAttr("hidden"))
    }

    // Suivi des correspondances

    private val proposedAt = date("2026-10-28T10:00:00Z")

    @Test
    fun `a sale search's match cards read the price and a purchase`() {
        doReturn(listOf(MatchFixtures.MATCH_A.copy(mandateId = 201))).whenever(matchClient).search(any(), any(), any())
        doReturn(
            listOf(
                MatchFixtures.LISTING_A.copy(
                    cityId = DOUALA,
                    neighborhoodId = BONAPRISO,
                    listingType = ListingType.SALE,
                    price = 240_000_000,
                    pricePeriodicityType = PeriodicityType.NONE,
                ),
            ),
        ).whenever(listingClient).searchByIds(any())

        val page = render(APPROVED.copy(listingType = ListingType.SALE))

        val card = page.selectFirst("[data-match-id=9001]")!!
        assertEquals(
            listOf("Correspondance", "Quartier", "Prix", "Disponibilité"),
            card.select("[data-match-facts] dt").map { it.text() },
        )
        val values = card.select("[data-match-facts] dd")
        assertEquals("240M FCFA", values[2].text().replace('\u00a0', ' '))
        assertTrue(values[2].hasClass("match__rent"))
        assertEquals("Dès le 01 déc. 2026", values[3].text())
        assertTrue(card.select("[data-match-fit] li").any { it.text().contains("Disponible avant votre achat") })

        val section = page.selectFirst("[data-matches-section]")!!
        assertFalse(section.text().contains("Loyer"))
        assertFalse(section.text().contains("/ mois"))
    }

    @Test
    fun `a rental search's match cards are unchanged`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201))

        val card = render(APPROVED).selectFirst("[data-match-id=9001]")!!

        assertEquals(
            listOf("Correspondance", "Quartier", "Loyer", "Disponibilité"),
            card.select("[data-match-facts] dt").map { it.text() },
        )
        assertTrue(card.select("[data-match-fit] li").any { it.text().contains("Disponible avant la date d'emménagement") })
    }

    private fun withMatches(vararg matches: com.wutsi.ndopify.match.dto.Match) {
        doReturn(matches.toList()).whenever(matchClient).search(any(), any(), any())
        doReturn(
            listOf(MatchFixtures.LISTING_A, MatchFixtures.LISTING_B, MatchFixtures.LISTING_C)
                .map { it.copy(cityId = DOUALA, neighborhoodId = BONAPRISO) },
        ).whenever(listingClient).searchByIds(any())
    }

    private fun withStayMatches(
        matches: List<com.wutsi.ndopify.match.dto.Match>,
        published: List<ListingSummary> = emptyList(),
        closed: List<ListingSummary> = emptyList(),
    ) {
        doReturn(matches).whenever(matchClient).search(any(), any(), any())
        doReturn(published).whenever(listingClient).searchByIds(any())
        doReturn(closed).whenever(listingClient).searchOwnByIds(any(), any())
    }

    private fun closedListing() =
        MatchFixtures.LISTING_A.copy(status = ListingStatus.CANCELLED, cityId = DOUALA, neighborhoodId = BONAPRISO)

    private val stayedMatch: com.wutsi.ndopify.match.dto.Match =
        MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED)

    private val liveMatch: com.wutsi.ndopify.match.dto.Match =
        MatchFixtures.MATCH_B.copy(id = 9003, mandateId = 201, status = MatchStatus.ACTIVE)

    @Test
    fun `AC1 - a stayed match renders in Terminés after the live groups with its offer line and CTA`() {
        withStayMatches(
            listOf(liveMatch, stayedMatch),
            published = listOf(MatchFixtures.LISTING_B.copy(cityId = DOUALA, neighborhoodId = BONAPRISO)),
            closed = listOf(closedListing()),
        )
        doReturn(
            listOf(
                offerSummary(
                    id = 8010,
                    number = "OFF-2026-000701",
                    matchId = 9001,
                    status = OfferStatus.EXPIRED,
                ),
            ),
        ).whenever(offerClient).search(201L)

        val page = render(APPROVED)

        val section = page.selectFirst("section[data-matches-section]")!!
        assertEquals(
            listOf("Nouveaux · Retenus", "Terminés"),
            section.select(".matches__group-title").map { it.text() },
        )
        val card = section.selectFirst("[data-match-id=9001][data-match-stayed]")!!
        val line = card.selectFirst("[data-match-offer-line]")!!
        assertNotNull(line)
        assertEquals("Offre n° OFF-2026-000701", plain(line.selectFirst("[data-match-offer-link]")))
        assertEquals("Expirée", plain(line.selectFirst("[data-match-offer-tag]")))
        assertTrue(line.selectFirst("[data-match-offer-tag]")!!.hasClass("status-tag--warning"))
        assertEquals("235K FCFA / mois", plain(line.selectFirst("[data-match-offer-price]")))
        assertEquals("· non signée avant le 16 déc. 2026", plain(line.selectFirst("[data-match-offer-date]")))
        assertEquals(
            listOf("Correspondance", "Quartier", "Loyer"),
            card.select("[data-match-facts] dt").map { it.text() },
        )
        assertNull(card.selectFirst("[data-match-schedule-link]"))
        assertNull(card.selectFirst("[data-match-resend]"))
        assertNull(card.selectFirst("[data-match-send]"))
        assertNull(card.selectFirst("[data-match-dismiss]"))
        val cta = card.selectFirst("[data-match-offer-new]")!!
        assertEquals("Faire une offre", cta.text())
        assertEquals("/mandates/201/offers/new?match=9001", cta.attr("href"))
        assertNull(page.selectFirst("[data-match-id=9003][data-match-stayed]"))
    }

    @Test
    fun `AC1 - refused stayed offers keep Faire une offre`() {
        listOf(OfferStatus.BUYER_REFUSED, OfferStatus.OWNER_REFUSED).forEach { status ->
            withStayMatches(listOf(stayedMatch), closed = listOf(closedListing()))
            doReturn(listOf(offerSummary(matchId = 9001, status = status))).whenever(offerClient).search(201L)

            val card = render(APPROVED).selectFirst("[data-match-id=9001]")!!
            val cta = card.selectFirst("[data-match-offer-new]")

            assertNotNull(cta, status.name)
            assertEquals("/mandates/201/offers/new?match=9001", cta.attr("href"), status.name)
            assertEquals("Faire une offre", cta.text(), status.name)
        }
    }

    @Test
    fun `AC1 - withdrawn and closed-by-acceptance stayed offers keep no CTA`() {
        listOf(OfferStatus.WITHDRAWN, OfferStatus.CLOSED_BY_ACCEPTANCE).forEach { status ->
            withStayMatches(listOf(stayedMatch), closed = listOf(closedListing()))
            doReturn(listOf(offerSummary(matchId = 9001, status = status))).whenever(offerClient).search(201L)

            val card = render(APPROVED).selectFirst("[data-match-id=9001]")!!

            assertNull(card.selectFirst("[data-match-offer-new]"), status.name)
            assertNull(card.selectFirst("[data-match-schedule-link]"), status.name)
            assertNull(card.selectFirst("[data-match-resend]"), status.name)
            assertNull(card.selectFirst("[data-match-send]"), status.name)
            assertNull(card.selectFirst("[data-match-dismiss]"), status.name)
        }
    }

    @Test
    fun `AC2 - stayed cards render each outcome's existing badge and date wording`() {
        val outcomes = listOf(
            offerSummary(
                matchId = 9001,
                status = OfferStatus.EXPIRED,
            ) to ("Expirée" to "status-tag--warning" to "· non signée avant le 16 déc. 2026"),
            offerSummary(
                matchId = 9001,
                status = OfferStatus.EXPIRED,
                ownerDeadline = date("2026-12-16T09:00:00Z"),
            ) to ("Expirée" to "status-tag--warning" to "· modifiée le 09 déc. 2026"),
            offerSummary(
                matchId = 9001,
                status = OfferStatus.BUYER_REFUSED,
            ) to ("Refusée par votre client" to "status-tag--warning" to "· refusée le 09 déc. 2026"),
            offerSummary(
                matchId = 9001,
                status = OfferStatus.OWNER_REFUSED,
                ownerDecidedAt = date("2026-12-10T08:14:00Z"),
            ) to ("Refusée" to "status-tag--warning" to "· refusée le 10 déc. 2026"),
            offerSummary(
                matchId = 9001,
                status = OfferStatus.WITHDRAWN,
            ) to ("Retirée" to "status-tag--neutral" to "· retirée le 09 déc. 2026"),
            offerSummary(
                matchId = 9001,
                status = OfferStatus.CLOSED_BY_ACCEPTANCE,
                closedAt = date("2026-12-10T08:14:00Z"),
            ) to ("Refusée" to "status-tag--neutral" to "· fermée le 10 déc. 2026"),
        )
        outcomes.forEach { (offer, expected) ->
            withStayMatches(listOf(stayedMatch), closed = listOf(closedListing()))
            doReturn(listOf(offer)).whenever(offerClient).search(201L)

            val line = render(APPROVED).selectFirst("[data-match-id=9001] [data-match-offer-line]")!!
            val tag = line.selectFirst("[data-match-offer-tag]")!!

            assertEquals(expected.first.first, plain(tag), offer.status.name)
            assertTrue(tag.hasClass(expected.first.second), offer.status.name)
            assertEquals(expected.second, plain(line.selectFirst("[data-match-offer-date]")), offer.status.name)
        }
    }

    @Test
    fun `AC7 - an unreadable listing renders the fallback identity and keeps the offer CTA`() {
        withStayMatches(listOf(stayedMatch.copy(coBrokerage = true)))
        doThrow(HttpClientErrorException(HttpStatus.NOT_FOUND)).whenever(listingClient).get(3012L)
        doReturn(listOf(offerSummary(matchId = 9001, status = OfferStatus.EXPIRED)))
            .whenever(offerClient).search(201L)

        val page = render(APPROVED)
        val card = page.selectFirst("[data-match-id=9001][data-match-stayed][data-listing-unreadable]")!!

        assertEquals("Annonce n° 3012", plain(card.selectFirst("[data-match-title]")))
        assertNull(card.selectFirst("a[data-match-link]"))
        assertNull(card.selectFirst("[data-match-facts]"))
        assertNull(card.selectFirst("[data-match-fit]"))
        assertNull(card.selectFirst(".assignment__details"))
        assertNotNull(card.selectFirst("[data-match-offer-line]"))
        val cta = card.selectFirst("[data-match-offer-new]")!!
        assertEquals("/mandates/201/offers/new?match=9001", cta.attr("href"))
        assertNull(card.selectFirst("[data-match-schedule-link]"))
        assertNull(card.selectFirst("[data-match-resend]"))
        assertNull(card.selectFirst("[data-match-send]"))
        assertNull(card.selectFirst("[data-match-dismiss]"))
        assertEquals("un autre agent", card.selectFirst("[data-agent-card] .agent-card__name")?.text())
    }

    @Test
    fun `AC6 - offers unavailable keeps the stayed card without its offer line`() {
        withStayMatches(listOf(stayedMatch), closed = listOf(closedListing()))
        doThrow(ResourceAccessException("down")).whenever(offerClient).search(201L)

        val page = render(APPROVED)
        val card = page.selectFirst("[data-match-id=9001][data-match-stayed]")!!

        assertNotNull(card)
        assertNotNull(page.selectFirst("[data-matches-section] [data-offers-unavailable]"))
        assertNull(card.selectFirst("[data-match-offer]"))
        assertNull(card.selectFirst("[data-match-offer-line]"))
        assertNull(card.selectFirst("[data-match-offer-new]"))
    }

    @Test
    fun `AC8 - stayed card badges carry words and tenant formatting`() {
        withStayMatches(listOf(stayedMatch), closed = listOf(closedListing()))
        doReturn(listOf(offerSummary(matchId = 9001, status = OfferStatus.EXPIRED)))
            .whenever(offerClient).search(201L)

        val page = render(APPROVED)
        val card = page.selectFirst("[data-match-id=9001]")!!
        val matchTag = card.selectFirst("[data-match-tag]")!!
        val offerTag = card.selectFirst("[data-match-offer-tag]")!!

        assertEquals("Intéressé", matchTag.text())
        assertEquals("Expirée", offerTag.text())
        assertTrue(matchTag.text().isNotBlank())
        assertTrue(offerTag.text().isNotBlank())
        assertEquals(
            "· non signée avant le " + FORMATTER.date(date("2026-12-16T09:00:00Z")),
            plain(card.selectFirst("[data-match-offer-date]")),
        )
        assertEquals("235K FCFA / mois", plain(card.selectFirst("[data-match-offer-price]")))
        assertFalse(Regex("\\d{2}/\\d{2}/\\d{4}").containsMatchIn(card.text()))
    }

    /**
     * A signed search with a requested visit on its ACCEPTED match (9001), a proposal awaiting an answer (9003), and
     * one refused and one unanswered match (to fill the outcomes line).
     */
    private fun withVisits(vararg visits: VisitSummary, coBrokerage: Boolean = false) {
        withMatches(
            MatchFixtures.MATCH_B.copy(mandateId = 201, status = MatchStatus.PROPOSED, proposedAt = proposedAt),
            MatchFixtures.MATCH_A.copy(
                mandateId = 201,
                status = MatchStatus.ACCEPTED,
                proposedAt = proposedAt,
                coBrokerage = coBrokerage,
            ),
            MatchFixtures.MATCH_C.copy(mandateId = 201, status = MatchStatus.REJECTED),
            MatchFixtures.MATCH_C.copy(id = 9005, mandateId = 201, status = MatchStatus.EXPIRED, proposedAt = proposedAt),
            MatchFixtures.MATCH_C.copy(id = 9006, mandateId = 201, status = MatchStatus.DISMISSED),
        )
        doReturn(visits.toList()).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)
    }

    @Test
    fun `a building search's cards read its units and its étages`() {
        val search = APPROVED.copy(
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.BUILDING,
            rooms = null,
            levels = 10,
            units = 10,
            price = Money(250_000_000, "XAF", PeriodicityType.NONE),
        )
        doReturn(listOf(MatchFixtures.MATCH_A.copy(mandateId = 201))).whenever(matchClient).search(any(), any(), any())
        doReturn(
            listOf(
                ListingSummary(
                    id = 3012,
                    listingType = ListingType.SALE,
                    propertyCategory = PropertyCategory.COMMERCIAL,
                    propertyType = PropertyType.BUILDING,
                    cityId = DOUALA,
                    neighborhoodId = BONAPRISO,
                    units = 12,
                    levels = 3,
                    price = 240_000_000,
                    currencyCode = "XAF",
                    pricePeriodicityType = PeriodicityType.NONE,
                ),
            ),
        ).whenever(listingClient).searchByIds(any())

        val page = render(search)

        val card = page.selectFirst("[data-match-id=9001]")!!
        assertEquals("Immeuble · 12 unités · 3 étages", card.selectFirst("[data-match-title]")?.text())
        assertEquals(
            listOf(
                "Oui : Dans le secteur recherché",
                "Oui : Dans le budget",
                "Oui : 12 unités, comme demandé",
                "Oui : 3 étages, comme demandé",
                "Oui : Disponible avant votre achat",
            ),
            card.select("[data-match-fit] li").map { it.text() },
        )
        assertFalse(card.text().contains("chambre"))
        assertFalse(card.text().contains("équipement"))

        val rows = page.select("[data-mandate-key-criteria] .review__item") +
            page.select("[data-mandate-criteria] .review__item")
        assertTrue(rows.any { it.selectFirst("dt")?.text() == "Étages" && it.selectFirst("dd")?.text() == "10" })
        assertTrue(rows.any { it.selectFirst("dt")?.text() == "Unités" && it.selectFirst("dd")?.text() == "10" })
        assertFalse(rows.any { it.selectFirst("dt")?.text() == "Accès à l'eau" })
    }

    @Test
    fun `AC1 - a mandate visit link returns to its mandate`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        publishedListing()
        doReturn(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
                ),
            ),
        ).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)

        val page = render(listingMandate())

        val card = page.selectFirst("#proposal-9002")!!
        assertEquals(
            "/visits/7001?back=/mandates/203%23proposals-title",
            card.selectFirst("[data-proposal-visit] a.match-fragment__title")?.attr("href"),
        )
    }

    @Test
    fun `visits - a requested visit stays in its match card`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        withVisits(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001)))

        val page = render(APPROVED)

        val card = page.selectFirst("[data-match-id=9001]")!!
        assertNull(card.selectFirst("[data-match-tag]"))
        assertEquals("sam. 7 novembre 2026 à 10:30", card.selectFirst("a.match-fragment__title [data-visit-when]")?.text())
        assertEquals("/visits/7001?back=/mandates/201%23matches-title", card.selectFirst("a.match-fragment__title")?.attr("href"))
        assertNotNull(card.selectFirst(".match-fragment__head .match-fragment__icon svg"))
        assertEquals("À confirmer", card.selectFirst(".match-fragment .status-tag--warning")?.text())
        assertEquals("Sur place", card.selectFirst("[data-visit-medium]")?.text())
        assertNull(card.selectFirst("[data-visit-kind]"))
        assertEquals("Il reste 47 h pour confirmer", card.selectFirst("[data-visit-timer]")?.text())
        assertNull(card.selectFirst("[data-visit-schedule]"))
        assertNull(card.selectFirst("[data-visit-schedule-form]"))
        assertEquals("Envoyé le 28 oct. 2026", card.selectFirst("[data-match-answer]")?.text())

        // The only actionable card's send button is secondary while a visit waits for an answer.
        val send = page.selectFirst("[data-matches-section] [data-match-send]")!!
        assertEquals("btn btn--secondary", send.className())

        assertEquals("À confirmer", page.selectFirst("[data-matches-section] .matches__group-title")?.text())
        assertTrue(page.select("[data-matches-section] .matches__group-title").all { !it.text().contains("(") })
        assertEquals("1 refusé · 1 sans réponse", page.selectFirst("[data-match-outcomes]")?.text())
        assertNull(page.selectFirst("section[data-mandate-visits]"))
        assertNull(page.selectFirst("[data-match-in-visit]"))
        assertNull(page.selectFirst("[data-listing-visits]"))
        assertNull(page.selectFirst("[data-mandate-visit-stats]"))
        assertFalse(page.selectFirst("[data-contact=phone]")!!.hasClass("btn")) // The number is a plain link
        assertTrue(page.selectFirst("[data-contact=whatsapp]")!!.hasClass("btn"))
    }

    @Test
    fun `AC1 - a search mandate's requested visit card has no confirmation and links to the visit page`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        withVisits(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001)))

        listOf(render(APPROVED), render(APPROVED, "/mandates/201?visit=7001")).forEach { page ->
            val card = page.selectFirst("[data-match-id=9001]")!!
            assertEquals(
                "/visits/7001?back=/mandates/201%23matches-title",
                card.selectFirst("a.match-fragment__title")?.attr("href"),
            )
            assertEquals("sam. 7 novembre 2026 à 10:30", card.selectFirst("[data-visit-when]")?.text())
            assertEquals("À confirmer", card.selectFirst(".match-fragment .status-tag--warning")?.text())
            assertEquals("Sur place", card.selectFirst("[data-visit-medium]")?.text())
            assertEquals("Il reste 47 h pour confirmer", card.selectFirst("[data-visit-timer]")?.text())
            assertNull(card.selectFirst("[data-visit-schedule]"))
            assertNull(card.selectFirst("[data-visit-schedule-form]"))
        }
    }

    @Test
    fun `AC2 - a listing mandate's requested visit card has no confirmation and links to the visit page`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        publishedListing()
        doReturn(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
                ),
            ),
        ).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)
        val listing = APPROVED.copy(mandateType = MandateType.LISTING)

        listOf(render(listing), render(listing, "/mandates/201?visit=7001")).forEach { page ->
            val card = page.selectFirst("#proposal-9002")!!
            assertEquals(
                "/visits/7001?back=/mandates/203%23proposals-title",
                card.selectFirst("a.match-fragment__title")?.attr("href"),
            )
            assertEquals(
                "sam. 7 novembre 2026 à 10:30",
                card.selectFirst("a.match-fragment__title [data-visit-when]")?.text(),
            )
            assertEquals("À confirmer", card.selectFirst(".match-fragment .status-tag--warning")?.text())
            assertEquals("Sur place", card.selectFirst("[data-visit-medium]")?.text())
            assertEquals("Il reste 47 h pour confirmer", card.selectFirst("[data-visit-timer]")?.text())
            assertNull(card.selectFirst("[data-visit-schedule]"))
            assertNull(card.selectFirst("[data-visit-schedule-form]"))
        }
    }

    @Test
    fun `AC3 - the Planifier une visite state stays on a search match and a listing Proposal`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED, proposedAt = proposedAt))
        doReturn(emptyList<VisitSummary>()).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)
        val search = render(APPROVED).selectFirst("[data-match-id=9001]")!!
        val searchAction = search.selectFirst("[data-match-schedule-link]")!!
        assertEquals("Planifier une visite", searchAction.text())
        assertEquals("/mandates/201/visits?match=9001", searchAction.attr("href"))

        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        publishedListingWithApprovedSearches()
        val listing = render(listingMandate()).selectFirst("#proposal-9002 [data-proposal-visit]")!!
        val action = listing.selectFirst("[data-match-schedule-link]")!!
        assertEquals("Planifier une visite", action.text())
        assertEquals(
            "/mandates/204/visits?match=9002&back=/mandates/203%23proposal-9002-title",
            action.attr("href"),
        )
    }

    @Test
    fun `AC5 - a visit confirmed from the visit page shows the top flash and no in-card outcome`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        withVisits(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001)))
        doReturn(APPROVED).whenever(mandateClient).get(201)

        val page = render(
            get("/mandates/201")
                .flashAttr(VisitController.OUTCOME, VisitController.CONFIRMED)
                .flashAttr(VisitController.OUTCOME_VISIT_URL, "/visits/7001?back=/mandates/201%23matches-title"),
        )

        assertEquals(
            "Visite confirmée : le client a reçu date, adresse et code par e-mail.",
            page.selectFirst("[data-mandate-flash-text]")?.text(),
        )
        assertEquals("alert alert--success", page.selectFirst("[data-mandate-flash]")?.className())
        assertNull(page.selectFirst("[data-visit-outcome]"))
    }

    @Test
    fun `AC10 - an ended mandate's requested visit has no button and no form`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        endedListing(
            MandateStatus.CANCELLED,
            ListingStatus.CANCELLED,
            answered,
            visits = listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
                ),
            ),
        )

        val card = render(get("/mandates/201").param("visit", "7001")).selectFirst("#proposal-9002")!!

        assertNull(card.selectFirst("[data-visit-schedule]"))
        assertNull(card.selectFirst("[data-visit-schedule-form]"))
    }

    @Test
    fun `visits - confirmed`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        withVisits(VisitFixtures.summary(VisitFixtures.confirmed().copy(mandateId = 201, matchId = 9001)))

        val page = render(APPROVED)

        val card = page.selectFirst("[data-match-id=9001]")!!
        assertEquals("sam. 7 novembre 2026 à 10:30", card.selectFirst("a.match-fragment__title [data-visit-when]")?.text())
        assertEquals("/visits/7001?back=/mandates/201%23matches-title", card.selectFirst("a.match-fragment__title")?.attr("href"))
        assertEquals("Confirmée", card.selectFirst(".match-fragment .status-tag--success")?.text())
        assertEquals("Sur place", card.selectFirst("[data-visit-medium]")?.text())
        assertNull(card.selectFirst("[data-visit-kind]"))
        assertNull(card.selectFirst("[data-visit-timer]"))
        assertNull(card.selectFirst("[data-visit-schedule]"))
        // The confirmed visit fragment has no CTA; the card's offer fragment below may carry its own (#630).
        assertNull(card.selectFirst(".visit-detail--match")!!.selectFirst(".match-fragment__cta"))
        // The confirmed visit waits in En attente (after the expired match's À faire).
        assertEquals(
            listOf("À faire", "En attente (2)"),
            page.select("[data-matches-section] .matches__group-title").map { it.text() },
        )
    }

    @Test
    fun `visits - a video visit names its medium on the compact row`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        withVisits(
            VisitFixtures.summary(
                VisitFixtures.requested().copy(mandateId = 201, matchId = 9001, type = VisitType.VIDEO),
            ),
        )

        val card = render(APPROVED).selectFirst("[data-match-id=9001]")!!

        assertEquals("Visite vidéo", card.selectFirst("[data-visit-medium]")?.text())
    }

    @Test
    fun `visits - a co-brokerage visit names the listing agent`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        withVisits(
            VisitFixtures.summary(VisitFixtures.confirmed().copy(mandateId = 201, matchId = 9001)),
            coBrokerage = true,
        )
        doReturn(
            listOf(
                MatchFixtures.LISTING_A.copy(agentId = VisitFixtures.OTHER_AGENT_ID),
                MatchFixtures.LISTING_B,
                MatchFixtures.LISTING_C,
            ),
        ).whenever(listingClient).searchByIds(any())
        doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)

        val page = render(APPROVED)

        val card = page.selectFirst("[data-match-id=9001]")!!
        assertNull(card.selectFirst(".visit-detail [data-agent-card]"))
        val footer = card.selectFirst("article > .agent-card")!!
        assertEquals("Clarisse Mbarga", footer.selectFirst(".agent-card__name")?.text())
        assertEquals(
            "/agent?id=30&back=/mandates/201%23matches-title",
            footer.selectFirst("a.agent-card__name")?.attr("href"),
        )
        assertEquals("https://wa.me/237699000002", footer.selectFirst("a.agent-card__whatsapp")?.attr("href"))
        assertFalse(footer.text().contains("Avec"))
        assertFalse(footer.text().contains("237699000002"))
    }

    @Test
    fun `visits unavailable`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doThrow(ResourceAccessException("timeout")).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

        val page = render(APPROVED)

        val section = page.selectFirst("section[data-matches-section]")!!
        assertEquals(
            "Les visites de ce mandat ne peuvent pas être affichées pour le moment.",
            section.selectFirst("[data-visits-unavailable]")?.text(),
        )
        // Without the visits, no match block is shown.
        assertEquals(listOf("9001"), page.select("[data-match]").map { it.attr("data-match-id") })
        assertNull(page.selectFirst("[data-visit-kind]"))
    }

    @Test
    fun `matches and visits both unavailable - only the matches warning`() {
        doThrow(ResourceAccessException("down")).whenever(matchClient).search(any(), any(), any())
        doThrow(ResourceAccessException("timeout")).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

        val page = render(APPROVED)
        val section = page.selectFirst("section[data-matches-section]")!!

        assertEquals(
            "Les biens correspondants ne peuvent pas être affichés pour le moment.",
            section.selectFirst("[data-match-unavailable]")?.text(),
        )
        assertNull(section.selectFirst("[data-visits-unavailable]"))
    }

    @Test
    fun `no pending visit shortcut anywhere`() {
        withVisits(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001)))

        val search = render(APPROVED)
        assertNull(search.selectFirst("[data-mandate-pending-visit]"))
        // The visit sits in its card, under À confirmer, and links to the visit page.
        assertNotNull(search.selectFirst("[data-match-id=9001] [data-visit-title]"))
        assertNull(search.selectFirst("[data-visit-schedule]"))

        val listing = render(APPROVED.copy(mandateType = MandateType.LISTING))
        assertNull(listing.selectFirst("[data-mandate-pending-visit]"))
    }

    @Test
    fun `resend - on a sent match without an open visit`() {
        withMatches(
            MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.PROPOSED, proposedAt = proposedAt),
            MatchFixtures.MATCH_B.copy(
                mandateId = 201,
                status = MatchStatus.ACCEPTED,
                proposedAt = proposedAt,
                answeredAt = proposedAt,
            ),
            MatchFixtures.MATCH_C.copy(mandateId = 201),
        )

        val page = render(APPROVED)

        // PROPOSED: waiting for the answer, the link inline on the sent line
        val proposed = page.selectFirst("[data-match-id=9001]")!!
        val statusLine = proposed.selectFirst("[data-match-status]")!!
        val form = statusLine.selectFirst("[data-match-resend-actions] form")!!
        assertEquals("/mandates/201/matches/9001/resend", form.attr("action"))
        assertEquals("post", form.attr("method"))
        assertEquals("Renvoyer le lien au client", form.selectFirst("button")?.text())
        assertEquals("submit", form.selectFirst("button")?.attr("type"))
        assertEquals("link-button link-button--inline", form.selectFirst("button")?.className())
        // Inline on the line, not its own actions row: no outline button, no height of its own
        assertFalse(statusLine.selectFirst("[data-match-resend-actions]")!!.hasClass("match__actions"))
        assertNull(proposed.selectFirst(".btn.btn--outline"))
        assertTrue(statusLine.selectFirst("[data-match-answer]")!!.text().startsWith("Envoyé le"))

        // ACCEPTED: interested, no visit yet: only the latest step, the link on the same line
        assertTrue(
            page.selectFirst("[data-match-id=9003] [data-match-status] [data-match-answer]")!!
                .text().startsWith("Intéressé le"),
        )
        assertEquals(
            "/mandates/201/matches/9003/resend",
            page.selectFirst("[data-match-id=9003] [data-match-resend-actions] form")?.attr("action"),
        )
        // ACTIVE: nothing sent yet, no status line at all
        assertNull(page.selectFirst("[data-match-id=9002] [data-match-status]"))
    }

    @Test
    fun `resend - not once a visit is open`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        withVisits(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001)))

        val page = render(APPROVED)

        assertNull(page.selectFirst("[data-match-id=9001] [data-match-resend]"))
        assertNotNull(page.selectFirst("[data-match-id=9003] [data-match-resend]"))
    }

    @Test
    fun `co-brokerage match links to the listing with its match id`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, coBrokerage = true))

        val page = render(APPROVED)

        assertEquals(
            "/listings/3012?match=9001",
            page.selectFirst("[data-match-id=9001] [data-match-link]")?.attr("href"),
        )
    }

    @Test
    fun `co-brokerage match - the listing agent's name`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, coBrokerage = true))
        doReturn(listOf(MatchFixtures.LISTING_A.copy(agentId = 30))).whenever(listingClient).searchByIds(any())
        doReturn(
            ProfileFixtures.AGENT.copy(
                id = 30,
                party = ProfileFixtures.AGENT.party.copy(id = 130, firstName = "Clarisse", lastName = "Mbarga"),
            ),
        ).whenever(agentClient).get(30)

        val page = render(APPROVED)
        val card = page.selectFirst("[data-match-id=9001]")!!

        val footer = card.selectFirst("[data-agent-card]")!!
        assertEquals("Clarisse Mbarga", footer.selectFirst(".agent-card__name")?.text())
        assertEquals(
            "/agent?id=30&back=/mandates/201%23matches-title",
            footer.selectFirst("a.agent-card__name")?.attr("href"),
        )
        assertEquals("https://wa.me/237670000001", footer.selectFirst("a.agent-card__whatsapp")?.attr("href"))
        assertEquals("agent-card", card.selectFirst("article")!!.children().last()!!.className())
    }

    @Test
    fun `co-brokerage match - generic label when the agent can't be read`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, coBrokerage = true))
        doReturn(listOf(MatchFixtures.LISTING_A.copy(agentId = 30))).whenever(listingClient).searchByIds(any())

        val page = render(APPROVED)

        val footer = page.selectFirst("[data-match-id=9001] [data-agent-card]")!!
        assertEquals("un autre agent", footer.selectFirst(".agent-card__name")?.text())
        assertNull(footer.selectFirst("a.agent-card__name"))
        assertNull(footer.selectFirst("a.agent-card__whatsapp"))
    }

    @Test
    fun `own-inventory match - no origin line`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201))

        val page = render(APPROVED)

        assertNull(page.selectFirst("[data-match-id=9001] [data-agent-card]"))
        verify(agentClient, never()).get(anyLong())
    }

    @Test
    fun `co-brokerage agents are read in parallel`() {
        withMatches(
            MatchFixtures.MATCH_A.copy(mandateId = 201, coBrokerage = true),
            MatchFixtures.MATCH_C.copy(mandateId = 201, coBrokerage = true),
        )
        doReturn(
            listOf(
                MatchFixtures.LISTING_A.copy(agentId = 30),
                MatchFixtures.LISTING_C.copy(agentId = 31),
            ),
        ).whenever(listingClient).searchByIds(any())
        val barrier = CyclicBarrier(2)
        doAnswer { invocation ->
            barrier.await(2, TimeUnit.SECONDS)
            ProfileFixtures.AGENT.copy(id = invocation.getArgument(0))
        }.whenever(agentClient).get(anyLong())

        val page = render(APPROVED)

        assertEquals(
            "Serge Ngono",
            page.selectFirst("[data-match-id=9001] [data-agent-card] .agent-card__name")?.text(),
        )
    }

    @Test
    fun `co-brokerage match with a visit names the agent once`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        withMatches(
            MatchFixtures.MATCH_A.copy(
                mandateId = 201,
                status = MatchStatus.ACCEPTED,
                coBrokerage = true,
                proposedAt = proposedAt,
            ),
        )
        doReturn(listOf(MatchFixtures.LISTING_A.copy(agentId = 30))).whenever(listingClient).searchByIds(any())
        doReturn(
            ProfileFixtures.AGENT.copy(
                id = 30,
                party = ProfileFixtures.AGENT.party.copy(id = 130, firstName = "Clarisse", lastName = "Mbarga"),
            ),
        ).whenever(agentClient).get(30)
        doReturn(listOf(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001))))
            .whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

        val page = render(APPROVED)
        val card = page.selectFirst("[data-match-id=9001]")!!

        assertNull(card.selectFirst("[data-match-tag]"))
        // The listing agent appears once: in the card's own footer, not inside the visit block.
        assertNull(card.selectFirst(".visit-detail [data-agent-card]"))
        assertEquals("Clarisse Mbarga", card.selectFirst("article > .agent-card .agent-card__name")?.text())
    }

    @Test
    fun `co-brokerage line stays when visits are unavailable`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, coBrokerage = true))
        doReturn(listOf(MatchFixtures.LISTING_A.copy(agentId = 30))).whenever(listingClient).searchByIds(any())
        doThrow(ResourceAccessException("timeout")).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

        val page = render(APPROVED)

        assertEquals(
            "un autre agent",
            page.selectFirst("[data-match-id=9001] [data-agent-card] .agent-card__name")?.text(),
        )
    }

    @Test
    fun `the section is Suivi des correspondances without an intro paragraph`() {
        withMatches(
            MatchFixtures.MATCH_A.copy(mandateId = 201),
            MatchFixtures.MATCH_C.copy(mandateId = 201),
        )

        val page = render(APPROVED)

        val section = page.selectFirst("[data-matches-section]")!!
        assertEquals("Suivi des correspondances", section.selectFirst("#matches-title")?.text())
        assertNull(section.selectFirst("[data-matches-summary]"))
        assertNull(section.selectFirst(".matches__intro"))
        // The group heading carries its count (more than one card); the outcomes line below counts the rest.
        assertEquals(
            listOf("Nouveaux · Retenus (2)"),
            section.select(".matches__group-title").map { it.text() },
        )
    }

    @Test
    fun `Suivi des correspondances comes before the terms`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201))

        val page = render(APPROVED)

        assertEquals(
            listOf("matches-title", "terms-title"),
            page.select("#matches-title, #terms-title").map { it.id() },
        )
    }

    @Test
    fun `a listing's Suivi sits between its activity and its terms`() {
        publishedListing()

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

        assertEquals(
            listOf("proposals-title", "terms-title", "listing-title"),
            page.select("#proposals-title, #terms-title, #listing-title").map { it.id() },
        )
    }

    @Test
    fun matches() {
        withMatches(
            MatchFixtures.MATCH_B.copy(mandateId = 201, status = MatchStatus.PROPOSED, proposedAt = proposedAt),
            MatchFixtures.MATCH_A.copy(mandateId = 201),
            MatchFixtures.MATCH_C.copy(mandateId = 201, status = MatchStatus.DISMISSED),
        )
        doReturn(mapOf(201L to MandateStats(201, properties = 2))).whenever(mandateClient).stats(listOf(201))
        val search = APPROVED.copy(
            generatorSet = true,
            securedFenced = true,
            waterTank = true,
            furnitureType = MatchFixtures.MANDATE.furnitureType,
        )

        val page = render(search)

        val section = page.selectFirst("section[data-matches-section]")!!
        assertEquals("matches-title", section.attr("aria-labelledby"))
        assertEquals("Suivi des correspondances", section.selectFirst("#matches-title")?.text())
        val cards = section.select("[data-match]")
        assertEquals(listOf("9001", "9003"), cards.map { it.attr("data-match-id") })

        val card = cards[0]
        assertEquals("match-9001", card.id())
        assertEquals("match-9001-title", card.selectFirst("article")?.attr("aria-labelledby"))
        assertEquals("Appartement · 3 chambres", card.selectFirst("[data-match-title]")?.text())
        assertEquals("status-tag status-tag--info", card.selectFirst("[data-match-tag]")?.className())
        assertEquals("Nouveau", card.selectFirst("[data-match-tag]")?.text())
        val link = card.selectFirst("#match-9001-title a[data-match-link]")!!
        assertEquals("/listings/3012", link.attr("href"))
        assertEquals("_blank", link.attr("target"))
        assertEquals("3012", link.selectFirst("[data-match-ref]")?.text())
        assertEquals(
            listOf("Correspondance", "Quartier", "Loyer", "Disponibilité"),
            card.select("[data-match-facts] dt.visually-hidden").map { it.text() },
        )
        assertEquals(
            listOf("95\u00a0%", "Bonapriso", "240K\u00a0FCFA / mois"),
            card.select("[data-match-facts] dd").take(3).map { it.wholeText() },
        )
        // The rent, in bold: what the agent looks at first
        assertEquals("match__rent", card.select("[data-match-facts] dd")[2].className())
        val fit = card.select("[data-match-fit] li")
        assertEquals(7, fit.size)
        assertEquals("match__fit-item match__fit-item--full", fit[0].className())
        assertEquals("Oui : Dans le secteur recherché", fit[0].text())
        assertEquals("match__fit-item match__fit-item--full", fit[3].className())
        assertEquals("Oui : Appartement, comme demandé", fit[3].text())
        assertEquals("match__fit-item", fit[4].className())
        assertEquals("En partie : 2 équipements sur 3", fit[4].text())
        assertNull(card.selectFirst("[data-match-answer]"))

        val send = card.selectFirst("form[data-match-send-form]")!!
        assertEquals("/mandates/201/matches/9001/propose", send.attr("action"))
        assertEquals("post", send.attr("method"))
        assertEquals("Envoyer au locataire", send.selectFirst("button")?.text())
        assertEquals("btn btn--primary", send.selectFirst("button")?.className())
        assertEquals("au locataire", send.selectFirst("button .visually-hidden")?.text())
        assertEquals("/mandates/201?dismiss=9001#match-9001-title", card.selectFirst("a[data-match-dismiss]")?.attr("href"))
        assertFalse(card.selectFirst("[data-match-actions]")!!.hasAttr("hidden"))
        assertTrue(card.selectFirst("[data-match-confirm]")!!.hasAttr("hidden"))

        val proposed = cards[1]
        assertEquals("En attente", proposed.selectFirst("[data-match-tag]")?.text())
        assertEquals("Envoyé le 28 oct. 2026", proposed.selectFirst("[data-match-answer]")?.text())
        assertNull(proposed.selectFirst("[data-match-actions]"))
        assertNull(proposed.selectFirst("[data-match-confirm]"))

        assertEquals(
            "1 bien rejeté : il ne vous sera plus proposé pour ce mandat.",
            section.selectFirst("[data-match-dismissed]")?.text(),
        )
        assertEquals("2 biens", searchStatsLabel(page))
        assertNull(section.selectFirst("[data-match-empty]"))
        assertNull(section.selectFirst("[data-match-unavailable]"))
    }

    @Test
    fun `matches - activity line with completed visits`() {
        withMatches(
            MatchFixtures.MATCH_B.copy(mandateId = 201, status = MatchStatus.PROPOSED, proposedAt = proposedAt),
            MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED),
        )
        doReturn(
            mapOf(
                201L to MandateStats(201, properties = 2, interested = 1, upcomingVisits = 1, completedVisits = 1),
            ),
        ).whenever(mandateClient).stats(listOf(201))

        val page = render(APPROVED)

        assertEquals("2 biens · 1 intéressé · 2 visites", searchStatsLabel(page))
        assertSearchStatsUnderSteps(page)
    }

    @Test
    fun `matches - activity line with offers`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(mapOf(201L to MandateStats(201, properties = 1, interested = 1, offers = 2)))
            .whenever(mandateClient).stats(listOf(201))

        val page = render(APPROVED)
        val label = page.selectFirst("[data-search-stats] > span > span:last-child")!!
        assertEquals("1\u00A0bien · 1\u00A0intéressé · 2\u00A0offres", label.wholeText())
        assertSearchStatsUnderSteps(page)
    }

    @Test
    fun `matches - activity line with visits but no pool`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.REJECTED))
        doReturn(mapOf(201L to MandateStats(201, upcomingVisits = 1))).whenever(mandateClient).stats(listOf(201))

        val page = render(APPROVED)
        val section = page.selectFirst("section[data-matches-section]")!!

        assertEquals("1 visite", searchStatsLabel(section))
        assertSearchStatsUnderSteps(page)
    }

    @Test
    fun `AC1 - an approved search with a stayed match and an ended offer renders the home card's activity line`() {
        withStayMatches(listOf(stayedMatch), closed = listOf(closedListing()))
        doReturn(listOf(offerSummary(matchId = 9001, status = OfferStatus.EXPIRED)))
            .whenever(offerClient).search(201L)
        doReturn(mapOf(201L to MandateStats(201, properties = 1, interested = 1, offers = 1)))
            .whenever(mandateClient).stats(listOf(201))

        val page = render(APPROVED)

        assertEquals(
            "1\u00A0bien · 1\u00A0intéressé · 1\u00A0offre",
            page.selectFirst("[data-search-stats] > span > span:last-child")!!.wholeText(),
        )
        assertSearchStatsUnderSteps(page)
        val card = page.selectFirst("[data-match-id=9001][data-match-stayed]")!!
        assertNotNull(card.selectFirst("[data-match-offer-line]"))
    }

    @Test
    fun `AC7 - the search activity line keeps the shared band, prefix and no-break counts`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201))
        doReturn(mapOf(201L to MandateStats(201, properties = 1, interested = 1)))
            .whenever(mandateClient).stats(listOf(201))

        val page = render(APPROVED)
        val stats = page.selectFirst("[data-search-stats]")!!

        assertEquals("p", stats.tagName())
        assertEquals("activity-stats", stats.className())
        assertNotNull(stats.selectFirst("svg[aria-hidden=true]"))
        assertEquals("Activité de la recherche :", stats.selectFirst(".visually-hidden")?.text())
        assertTrue(stats.selectFirst("span > span:last-child")!!.wholeText().contains('\u00A0'))
    }

    @Test
    fun `matches - dismiss confirmation open`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201))

        val card = render(APPROVED, "/mandates/201?dismiss=9001").selectFirst("[data-match]")!!

        assertTrue(card.selectFirst("[data-match-actions]")!!.hasAttr("hidden"))
        val confirm = card.selectFirst("[data-match-confirm]")!!
        assertFalse(confirm.hasAttr("hidden"))
        assertEquals("Rejeter ce bien ?", confirm.selectFirst(".alert__title")?.text())
        assertTrue(confirm.hasClass("alert"))
        assertTrue(confirm.hasClass("alert--warning"))
        assertEquals("svg", confirm.children().first()?.tagName())
        assertNull(confirm.select(".alert--warning, .alert--info").firstOrNull { it !== confirm })
        assertEquals("/mandates/201/matches/9001/dismiss", confirm.attr("action"))
        assertEquals("post", confirm.attr("method"))
        assertEquals("/mandates/201#match-9001-title", confirm.selectFirst("a[data-match-dismiss-cancel]")?.attr("href"))
    }

    @Test
    fun `matches - two dismissable matches for the page script`() {
        withMatches(
            MatchFixtures.MATCH_A.copy(mandateId = 201),
            MatchFixtures.MATCH_C.copy(mandateId = 201),
        )

        val page = render(APPROVED)
        ScriptFixtures.write("mandate", page)

        // The fixture the page-script test loads: two matches whose Rejeter opens the confirmation in place,
        // the confirmation itself being the form the script guards (#628 F1).
        val cards = page.select("[data-matches-section] [data-match]")
        assertEquals(2, cards.size)
        cards.forEach { card ->
            assertFalse(card.selectFirst("[data-match-actions]")!!.hasAttr("hidden"))
            val confirm = card.selectFirst("form[data-match-confirm]")!!
            assertTrue(confirm.hasAttr("hidden"))
            assertNotNull(card.selectFirst("[data-match-dismiss]"))
            assertNotNull(confirm.selectFirst("[data-match-dismiss-cancel]"))
            assertEquals("Confirmer", confirm.selectFirst("[data-match-dismiss-confirmed]")?.text()?.trim())
        }
    }

    @Test
    fun `matches - several dismissed`() {
        withMatches(
            MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.DISMISSED),
            MatchFixtures.MATCH_B.copy(mandateId = 201, status = MatchStatus.DISMISSED),
        )

        val section = render(APPROVED).selectFirst("[data-matches-section]")!!

        assertEquals(
            "2 biens rejetés : ils ne vous seront plus proposés pour ce mandat.",
            section.selectFirst("[data-match-dismissed]")?.text(),
        )
        assertNotNull(section.selectFirst("[data-match-empty]"))
    }

    @Test
    fun `AC4 - the agent's dismiss action reads Rejeter`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201))
        val card = render(APPROVED).selectFirst("[data-match]")!!
        assertEquals("Rejeter", card.selectFirst("a[data-match-dismiss]")?.text())

        val confirm = render(APPROVED, "/mandates/201?dismiss=9001").selectFirst("[data-match-confirm]")!!
        assertEquals("Rejeter ce bien ?", confirm.selectFirst(".alert__title")?.text())

        val empty = render(APPROVED).selectFirst("[data-matches-section]")!!
        assertNull(empty.selectFirst("[data-match-dismissed]"))

        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.DISMISSED))
        assertEquals(
            "1 bien rejeté : il ne vous sera plus proposé pour ce mandat.",
            render(APPROVED).selectFirst("[data-match-dismissed]")?.text(),
        )
    }

    @Test
    fun `matches - only refused ones`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.REJECTED))
        doReturn(mapOf(201L to MandateStats(201))).whenever(mandateClient).stats(listOf(201))

        val page = render(APPROVED)
        val section = page.selectFirst("[data-matches-section]")!!

        assertNull(section.selectFirst("[data-match-list]"))
        assertNull(section.selectFirst("[data-match-empty]"))
        assertEquals("1 refusé", section.selectFirst("[data-match-outcomes]")?.text())
        assertNull(section.ownerDocument()!!.selectFirst("[data-search-stats]"))
    }

    @Test
    fun `matches - empty`() {
        withMatches()
        doReturn(mapOf(201L to MandateStats(201))).whenever(mandateClient).stats(listOf(201))

        val page = render(APPROVED)
        val section = page.selectFirst("[data-matches-section]")!!

        assertEquals(
            "Aucun bien correspondant : une annonce publiée qui correspondra apparaîtra ici et vous recevrez un e-mail.",
            plain(section.selectFirst("[data-match-empty]")),
        )
        assertNull(section.selectFirst("[data-match-list]"))
        assertNull(section.selectFirst("[data-match-dismissed]"))
        assertNull(section.ownerDocument()!!.selectFirst("[data-search-stats]"))
    }

    @Test
    fun `matches - unavailable`() {
        doReturn(mapOf(201L to MandateStats(201))).whenever(mandateClient).stats(listOf(201))
        doThrow(ResourceAccessException("down")).whenever(matchClient).search(any(), any(), any())

        val page = render(APPROVED)

        val section = page.selectFirst("[data-matches-section]")!!
        assertEquals(
            "Les biens correspondants ne peuvent pas être affichés pour le moment.",
            section.selectFirst("[data-match-unavailable]")?.text(),
        )
        assertNull(section.selectFirst("[data-match-empty]"))
        assertNotNull(page.selectFirst("#contact-title"))
        assertNull(section.ownerDocument()!!.selectFirst("[data-search-stats]"))
    }

    @Test
    fun `matches - outcome`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201))
        doReturn(APPROVED).whenever(mandateClient).get(201)

        val page = render(get("/mandates/201").flashAttr("match", "proposed").flashAttr("matchListing", 3012L))

        val flash = page.selectFirst("[data-matches-section] [data-match-flash]")!!
        assertEquals("alert alert--success", flash.className())
        assertEquals("status", flash.attr("role"))
        assertEquals("Annonce n° 3012 envoyée à ray@gmail.com.", flash.text())
        assertNull(page.selectFirst("[data-mandate-flash]"))
    }

    @Test
    fun `no matches section before signature`() {
        assertNull(render(get("/mandates/201")).selectFirst("[data-matches-section]"))
    }

    // The Offres thread and the accepted match's offer box (#514)

    private fun offerSummary(
        id: Long = 8002,
        number: String = "OFF-2026-000042",
        matchId: Long = 9001,
        listingId: Long = 3012,
        createdAt: Date = date("2026-12-09T09:00:00Z"),
        status: OfferStatus = OfferStatus.DRAFT,
        modifiedAt: Date = createdAt,
        deadline: Date? = date("2026-12-16T09:00:00Z"),
        ownerDeadline: Date? = null,
        ownerDecidedAt: Date? = null,
        closedAt: Date? = null,
    ) = OfferSummary(
        id = id,
        number = number,
        mandateId = 201,
        matchId = matchId,
        listingId = listingId,
        status = status,
        listingType = ListingType.RENTAL,
        price = Money(235_000, "XAF", PeriodicityType.MONTHLY),
        deadline = deadline,
        ownerDeadline = ownerDeadline,
        ownerDecidedAt = ownerDecidedAt,
        closedAt = closedAt,
        createdAt = createdAt,
        modifiedAt = modifiedAt,
    )

    private fun plain(element: Element?): String? = element?.text()?.replace('\u00a0', ' ')

    @Test
    fun `an approved search has no Offres section, only Suivi des correspondances`() {
        val page = render(APPROVED)

        assertNull(page.selectFirst("[data-offers-section]"))
        assertEquals("Suivi des correspondances", page.selectFirst("[data-matches-section] #matches-title")?.text())
        assertNull(render(APPROVED.copy(mandateType = MandateType.LISTING)).selectFirst("[data-offers-section]"))
        assertNull(render(MANDATE).selectFirst("[data-offers-section]"))
    }

    @Test
    fun `a search's offer line has the number and badge above, the price and date below`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(listOf(offerSummary(status = OfferStatus.DRAFT))).whenever(offerClient).search(201L)

        val line = render(APPROVED).selectFirst("[data-match-offer] [data-match-offer-line]")!!
        val head = line.selectFirst("[data-match-offer-head]")!!
        val facts = line.selectFirst("[data-match-offer-facts]")!!

        assertTrue(line.hasClass("match__offer"))
        assertTrue(line.hasClass("match-fragment"))
        assertFalse(line.hasClass("match-fragment--empty"))
        assertTrue(head.hasClass("match-fragment__head"))
        assertTrue(facts.hasClass("match-fragment__facts"))
        assertEquals("Offre n° OFF-2026-000042", plain(head.selectFirst("[data-match-offer-link]")))
        assertEquals(
            "/offers/8002?back=/mandates/201%23matches-title",
            head.selectFirst("[data-match-offer-link]")?.attr("href"),
        )
        assertEquals("Brouillon", plain(head.selectFirst("[data-match-offer-tag]")))
        assertEquals("235K FCFA / mois", plain(facts.selectFirst("[data-match-offer-price]")))
        assertEquals("· modifiée le 09 déc. 2026", plain(facts.selectFirst("[data-match-offer-date]")))
        assertNull(head.selectFirst("[data-match-offer-price]"))
        assertNull(facts.selectFirst("[data-match-offer-tag]"))
    }

    @Test
    fun `an accepted offer's line carries its number, price, date and badge`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(listOf(offerSummary(status = OfferStatus.WITH_OWNER))).whenever(offerClient).search(201L)

        val line = render(APPROVED).selectFirst("[data-match-offer-line]")!!
        assertEquals("Offre n° OFF-2026-000042", plain(line.selectFirst("[data-match-offer-link]")))
        assertEquals("235K FCFA / mois", plain(line.selectFirst("[data-match-offer-price]")))
        assertEquals("· modifiée le 09 déc. 2026", plain(line.selectFirst("[data-match-offer-date]")))
        assertEquals("Chez le propriétaire", plain(line.selectFirst("[data-match-offer-tag]")))
    }

    @Test
    fun `AC2 - a mandate offer link returns to the mandate`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(listOf(offerSummary(status = OfferStatus.DRAFT))).whenever(offerClient).search(201L)

        val link = render(APPROVED).selectFirst("[data-match-id=9001] [data-match-offer-link]")

        assertEquals("/offers/8002?back=/mandates/201%23matches-title", link?.attr("href"))
    }

    @Test
    fun `AC3 - a listing's received-offer link returns to the mandate`() {
        publishedListing()
        doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9003)))
            .whenever(offerClient).searchByListingMandate(201L)

        val card = render(listingMandate()).selectFirst("#proposal-9003")!!

        assertEquals(
            "/offers/8010?back=/mandates/201%23proposals-title",
            card.selectFirst("[data-match-offer-link]")?.attr("href"),
        )
        assertEquals(
            "/offers/8010?back=/mandates/201%23proposals-title",
            card.selectFirst("[data-proposal-offer-send]")?.attr("href"),
        )
    }

    @Test
    fun `the offer line starts with a decorative offer icon, before the link`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(listOf(offerSummary())).whenever(offerClient).search(201L)

        val line = render(APPROVED).selectFirst("[data-match-offer-line]")!!
        // Two rows (#596, #630): the fragment's body holds the head and the facts; the head carries the icon, the
        // link and the badge, the facts the price and the date. A draft has no CTA, so the body is the only child.
        assertEquals(listOf("match-fragment__body"), line.children().map { it.className() })
        val body = line.selectFirst(".match-fragment__body")!!
        assertEquals(listOf("match-fragment__head", "match-fragment__facts"), body.children().map { it.className() })
        val children = line.selectFirst("[data-match-offer-head]")!!.children()

        assertEquals(3, children.size)
        val icon = children[0]
        assertEquals("span", icon.tagName())
        assertTrue(icon.hasClass("match-fragment__icon"))
        assertEquals(1, icon.select("svg").size)
        val svg = icon.selectFirst("svg")!!
        assertTrue(svg.hasClass("icon"))
        assertEquals("true", svg.attr("aria-hidden"))
        assertEquals("false", svg.attr("focusable"))

        val link = children[1]
        assertEquals("a", link.tagName())
        assertTrue(link.hasClass("match-fragment__title"))
        assertTrue(link.hasAttr("data-match-offer-link"))
        assertEquals("Offre n° OFF-2026-000042", plain(link))
        assertNull(link.selectFirst("svg"))
        assertEquals("235K FCFA / mois", plain(line.selectFirst("[data-match-offer-price]")))
        assertEquals("· modifiée le 09 déc. 2026", plain(line.selectFirst("[data-match-offer-date]")))
        assertEquals("Brouillon", plain(children[2]))
        assertTrue(children[2].hasAttr("data-match-offer-tag"))
    }

    @Test
    fun `no offer renders the offer icon before Aucune offre`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))

        val box = render(APPROVED).selectFirst("[data-match-id=9001] [data-match-offer]")!!
        val none = box.selectFirst("[data-match-offer-none]")!!

        assertTrue(box.selectFirst("[data-match-offer-line]")!!.hasClass("match-fragment--empty"))
        val icon = none.children()[0]
        assertEquals("span", icon.tagName())
        assertTrue(icon.hasClass("match-fragment__icon"))
        val svg = icon.selectFirst("svg")!!
        assertTrue(svg.hasClass("icon"))
        assertEquals("true", svg.attr("aria-hidden"))
        assertEquals("false", svg.attr("focusable"))
        assertEquals("Aucune offre", plain(none))
        assertNotNull(box.selectFirst("[data-match-offer-new]"))
    }

    @Test
    fun `an offers read failure keeps the cards and says the offers are unavailable`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doThrow(ResourceAccessException("down")).whenever(offerClient).search(201L)

        val page = render(APPROVED)

        assertNotNull(page.selectFirst("[data-matches-section] [data-match]"))
        val warning = page.selectFirst("[data-matches-section] [data-offers-unavailable]")!!
        assertEquals("Offres indisponibles", plain(warning.selectFirst(".alert__title")))
        assertTrue(warning.text().contains("Les offres de ce mandat ne peuvent pas être lues pour le moment."))
        assertTrue(warning.text().contains("Recharger"))
        assertNull(page.selectFirst("[data-match-offer-line]"))
        assertNull(page.selectFirst("[data-match-offer]"))
    }

    @Test
    fun `no match shows no Faire une offre`() {
        val page = render(APPROVED)

        val section = page.selectFirst("[data-matches-section]")!!
        assertNotNull(section.selectFirst("[data-match-empty]"))
        assertFalse(section.text().contains("Faire une offre"))
        assertNull(section.selectFirst("a[href*='/offers/new']"))
    }

    @Test
    fun `accepted match carries the offer box`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(listOf(offerSummary())).whenever(offerClient).search(201L)

        val box = render(APPROVED).selectFirst("[data-match-id=9001] [data-match-offer]")!!

        assertEquals(
            "/offers/8002?back=/mandates/201%23matches-title",
            box.selectFirst("[data-match-offer-link]")?.attr("href"),
        )
    }

    @Test
    fun `AC4 - an approved search's accepted match without an offer keeps the empty fragment and Faire une offre`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))

        val card = render(APPROVED).selectFirst("[data-match-id=9001]")!!

        assertTrue(card.selectFirst("[data-match-offer-line]")!!.hasClass("match-fragment--empty"))
        assertEquals("Aucune offre", plain(card.selectFirst("[data-match-offer-none]")))
        val link = card.selectFirst("[data-match-offer-new]")!!
        assertEquals("Faire une offre", link.text())
        assertEquals("/mandates/201/offers/new?match=9001", link.attr("href"))
        assertTrue(link.hasClass("btn--secondary"))
        assertTrue(link.hasClass("btn--compact"))
        assertTrue(link.hasClass("match-fragment__cta"))
        assertFalse(link.hasAttr("aria-label"))
    }

    @Test
    fun `draft shows the linked number and Brouillon`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(listOf(offerSummary())).whenever(offerClient).search(201L)

        val card = render(APPROVED).selectFirst("[data-match-id=9001]")!!

        assertEquals("Offre n° OFF-2026-000042", plain(card.selectFirst("[data-match-offer-link]")))
        assertEquals("Brouillon", plain(card.selectFirst("[data-match-offer-tag]")))
        assertTrue(card.selectFirst("[data-match-offer-tag]")!!.hasClass("status-tag--neutral"))
        assertNull(card.selectFirst("[data-match-offer-new]"))
    }

    @Test
    fun `a non-accepted match has no action`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACTIVE))

        val card = render(APPROVED).selectFirst("[data-match-id=9001]")!!

        assertNull(card.selectFirst("[data-match-offer]"))
        assertFalse(card.text().contains("Faire une offre"))
        assertFalse(card.text().contains("Aucune offre"))
    }

    @Test
    fun `an open offer keeps the card without Faire une offre`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        listOf(
            OfferStatus.AWAITING_BUYER to ("Attente client" to "status-tag--neutral"),
            OfferStatus.BUYER_SIGNED to ("À transmettre" to "status-tag--warning"),
        ).forEach { (status, tag) ->
            doReturn(listOf(offerSummary(status = status))).whenever(offerClient).search(201L)

            val card = render(APPROVED).selectFirst("[data-match-id=9001]")!!

            assertEquals("Offre n° OFF-2026-000042", plain(card.selectFirst("[data-match-offer-link]")), status.name)
            assertEquals(tag.first, plain(card.selectFirst("[data-match-offer-tag]")), status.name)
            assertTrue(card.selectFirst("[data-match-offer-tag]")!!.hasClass(tag.second), status.name)
            assertNull(card.selectFirst("[data-match-offer-new]"), status.name)
            assertNull(card.selectFirst("[data-match-offer-none]"), status.name)
        }
    }

    @Test
    fun `a closed offer keeps its number and badge and offers Faire une offre again`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        listOf(
            OfferStatus.BUYER_REFUSED to ("Refusée par votre client" to "status-tag--warning"),
            OfferStatus.EXPIRED to ("Expirée" to "status-tag--warning"),
            OfferStatus.WITHDRAWN to ("Retirée" to "status-tag--neutral"),
        ).forEach { (status, tag) ->
            doReturn(listOf(offerSummary(status = status))).whenever(offerClient).search(201L)

            val card = render(APPROVED).selectFirst("[data-match-id=9001]")!!

            assertEquals("Offre n° OFF-2026-000042", plain(card.selectFirst("[data-match-offer-link]")), status.name)
            assertEquals(tag.first, plain(card.selectFirst("[data-match-offer-tag]")), status.name)
            assertTrue(card.selectFirst("[data-match-offer-tag]")!!.hasClass(tag.second), status.name)
            assertNull(card.selectFirst("[data-match-offer-none]"), status.name)
            val again = card.selectFirst("[data-match-offer-new]")!!
            assertEquals("Faire une offre", again.text(), status.name)
            assertEquals("/mandates/201/offers/new?match=9001", again.attr("href"), status.name)
        }
    }

    @Test
    fun `an awaiting offer's line carries its badge and a date-only deadline`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(listOf(offerSummary(status = OfferStatus.AWAITING_BUYER))).whenever(offerClient).search(201L)

        val line = render(APPROVED).selectFirst("[data-match-offer-line]")!!

        assertEquals("Attente client", plain(line.selectFirst("[data-match-offer-tag]")))
        assertTrue(line.selectFirst("[data-match-offer-tag]")!!.hasClass("status-tag--neutral"))
        assertEquals(
            "· à signer avant le 16 déc. 2026",
            plain(line.selectFirst("[data-match-offer-date]")),
        )
    }

    @Test
    fun `the deleted flash sits in the Suivi des correspondances section`() {
        doReturn(APPROVED).whenever(mandateClient).get(201)

        val page = render(get("/mandates/201").flashAttr(MandateController.OFFER_DELETED, 8002L))

        val flash = page.selectFirst("[data-matches-section] [data-offer-flash]")!!
        assertEquals(
            "Brouillon supprimé. Le bien peut de nouveau recevoir une offre.",
            plain(flash.selectFirst("[data-offer-flash-text]")),
        )
        assertEquals("alert alert--success", flash.className())
        assertEquals("status", flash.attr("role"))
        assertEquals("-1", flash.attr("tabindex"))
    }

    /** The activity line of [element]'s page, directly under the steps. */
    private fun searchStatsLabel(element: Element): String? =
        element.ownerDocument()!!.selectFirst("[data-search-stats] .visually-hidden")
            ?.nextElementSibling()?.text()

    /** [data-search-stats] sits with the steps in [data-mandate], outside any panel, right after their summary. */
    private fun assertSearchStatsUnderSteps(page: Document) {
        val stats = page.selectFirst("[data-search-stats]")!!
        assertEquals("p", stats.tagName())
        assertEquals("activity-stats", stats.className())
        val steps = page.selectFirst("[data-mandate-steps]")!!
        assertEquals(steps.parent(), stats.parent())
        assertTrue(page.selectFirst("[data-step-summary]")!!.nextElementSibling() === stats)
        assertTrue(stats.parents().none { it.hasAttr("data-panel") })
    }

    // mandate.js

    @Test
    fun `script and hooks`() {
        val page = render(APPROVED)

        val script = page.selectFirst("script[src=/assets/dist/app.min.js]")!!
        assertTrue(script.hasAttr("defer"))
        assertEquals("mandate", page.body().attr("data-page"))
        assertEquals(listOf("cancel"), page.select("[data-end-open]").map { it.attr("data-end-open") })
        assertEquals(listOf("cancel"), page.select("form[data-end-form]").map { it.attr("data-end-form") })
        assertEquals("end-form-cancel", page.selectFirst("[data-end-open=cancel]")?.attr("aria-controls"))
        assertEquals("end-form-cancel", page.selectFirst("form[data-end-form=cancel]")?.id())
        assertEquals(1, page.select("[data-end-back]").size)
    }

    // The mandate's documents (#329)

    private fun documents(): List<MandateDocument> = listOf(
        MandateDocument(
            id = 3102,
            mandateId = 201,
            type = DocumentType.NATIONAL_ID,
            title = "Carte nationale d'identité",
            status = DocumentStatus.UPLOADED,
            pages = listOf(MandateDocumentPage(id = 2001), MandateDocumentPage(id = 2002)),
            createdAt = date("2026-11-25T10:00:00Z"),
        ),
        MandateDocument(
            id = 3103,
            mandateId = 201,
            type = DocumentType.LAND_TITLE,
            title = "Titre foncier n° 4521",
            status = DocumentStatus.EXTRACTED,
            pages = listOf(MandateDocumentPage(id = 2003)),
            createdAt = date("2026-11-20T10:00:00Z"),
        ),
    )

    @Test
    fun `documents - newest first, with their type, title, status and date`() {
        doReturn(documents()).whenever(documentClient).search(201)

        val section = render(get("/mandates/201")).selectFirst("[data-documents]")!!

        assertEquals("Documents", section.selectFirst("h2")?.text())
        val add = section.selectFirst("[data-documents-add]")!!
        assertEquals("Ajouter un document", add.text())
        assertEquals("btn btn--secondary btn--compact", add.className())
        assertEquals("/mandates/201/documents/new", add.attr("href"))
        assertEquals(
            "2 documents sur 5. Identité et financement du locataire, jamais publiés.",
            section.selectFirst(".documents__intro")?.text()?.replace("\u00a0", " "),
        )

        val rows = section.select(".doc-row")
        assertEquals(listOf("Carte nationale d'identité", "Titre foncier"), rows.map { it.selectFirst("[data-doc-type]")?.text() })
        assertEquals("/mandates/201/documents/3102", rows[0].attr("href"))
        // The title only when it differs from the type's name
        assertNull(rows[0].selectFirst("[data-doc-title]"))
        assertEquals("Titre foncier n° 4521", rows[1].selectFirst("[data-doc-title]")?.text())
        assertEquals(
            listOf("Reçu", "Analysé"),
            rows.map { it.selectFirst("[data-doc-status]")?.text()?.replace("Statut : ", "") },
        )
        assertEquals(
            listOf("status-tag", "status-tag status-tag--success"),
            rows.map { it.selectFirst("[data-doc-status]")?.className() },
        )
        assertEquals("Ajouté le 25 nov. 2026 · 2 pages", rows[0].selectFirst("[data-doc-meta]")?.text())
        assertEquals("Ajouté le 20 nov. 2026 · 1 page", rows[1].selectFirst("[data-doc-meta]")?.text())
        assertNull(section.selectFirst("[data-documents-empty]"))
        assertNull(section.selectFirst("[data-documents-unavailable]"))
    }

    @Test
    fun `documents - the count against the cap`() {
        doReturn(List(5) { index -> documents()[1].copy(id = 4000L + index) }).whenever(documentClient).search(201)

        val section = render(get("/mandates/201")).selectFirst("[data-documents]")!!

        assertEquals(
            "Un mandat peut avoir 5 documents au plus.",
            section.selectFirst(".documents__limit")?.text(),
        )
        assertNull(section.selectFirst("[data-documents-add]"))
        assertNull(section.selectFirst(".documents__count"))
        assertEquals(
            "Identité et financement du locataire, jamais publiés.",
            section.selectFirst(".documents__intro")?.text()?.replace("\u00a0", " "),
        )
    }

    @Test
    fun `documents - below the cap shows the count and the action`() {
        doReturn(documents()).whenever(documentClient).search(201)

        val section = render(get("/mandates/201")).selectFirst("[data-documents]")!!

        assertNull(section.selectFirst(".documents__count"))
        assertEquals(
            "2 documents sur 5. Identité et financement du locataire, jamais publiés.",
            section.selectFirst(".documents__intro")?.text()?.replace("\u00a0", " "),
        )
        assertNotNull(section.selectFirst("[data-documents-add]"))
        assertNull(section.selectFirst(".documents__limit"))
    }

    @Test
    fun `documents - none`() {
        val section = render(get("/mandates/201")).selectFirst("[data-documents]")!!

        val empty = section.selectFirst("[data-documents-empty]")!!
        assertTrue(empty.hasClass("section-empty"))
        assertNull(empty.selectFirst("[data-documents-empty-state]"))
        assertTrue(empty.selectFirst("[data-documents-empty-hint]")!!.text().contains("bulletin de paie"))
        assertNull(section.selectFirst("[data-documents-list]"))
        assertEquals(
            "0 document sur 5. Identité et financement du locataire, jamais publiés.",
            section.selectFirst(".documents__intro")?.text()?.replace("\u00a0", " "),
        )
    }

    @Test
    fun `documents - none on a read-only mandate shows the state sentence only`() {
        doReturn(APPROVED.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)
        doReturn(emptyList<MandateDocument>()).whenever(documentClient).search(201)

        val empty = render(get("/mandates/201")).selectFirst("[data-documents-empty]")!!
        assertTrue(empty.hasClass("section-empty"))

        assertEquals("Aucun document pour ce mandat.", empty.selectFirst("[data-documents-empty-state]")?.text())
        assertNull(empty.selectFirst("[data-documents-empty-hint]"))
    }

    @Test
    fun `documents - unavailable, the rest of the page still renders`() {
        doThrow(ResourceAccessException("down")).whenever(documentClient).search(201)

        val page = render(get("/mandates/201"))
        val section = page.selectFirst("[data-documents]")!!

        assertEquals("Documents indisponibles", section.selectFirst("[data-documents-unavailable] h1, [data-documents-unavailable] .alert__title")?.text())
        assertEquals(
            "Rechargez la page dans quelques instants.",
            section.selectFirst("[data-documents-unavailable] .alert__title")?.nextElementSibling()?.text(),
        )
        assertNull(section.selectFirst("[data-documents-list]"))
        assertNull(section.selectFirst(".documents__count"))
        assertEquals(
            "Identité et financement du locataire, jamais publiés.",
            section.selectFirst(".documents__intro")?.text()?.replace("\u00a0", " "),
        )
        // The mandate itself is there
        assertEquals("Locataire · Maison", page.selectFirst("[data-mandate-title]")?.text())
    }

    @Test
    fun `documents - read-only once closed`() {
        doReturn(APPROVED.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)

        val section = render(get("/mandates/201")).selectFirst("[data-documents]")!!

        assertNull(section.selectFirst("[data-documents-add]"))
        assertNotNull(section.selectFirst("[data-documents-readonly]"))
    }

    @Test
    fun `documents - the outcome of an add`() {
        val section = render(
            get("/mandates/201").flashAttr("documentOutcome", "added").flashAttr("documentTitle", "Titre foncier lot 12"),
        ).selectFirst("[data-documents]")!!

        val flash = section.selectFirst("[data-documents-flash]")!!
        assertEquals("Document « Titre foncier lot 12 » ajouté.", flash.text())
        assertEquals("alert alert--success", flash.className())
    }

    @Test
    fun `documents - an expired document carries the Expirée marker`() {
        doReturn(
            listOf(
                MandateDocument(
                    id = 3104,
                    mandateId = 201,
                    type = DocumentType.NATIONAL_ID,
                    title = "Carte nationale d'identité",
                    status = DocumentStatus.EXTRACTED,
                    expiresAt = LocalDate.of(2025, 1, 12),
                    pages = listOf(MandateDocumentPage(id = 2004)),
                    createdAt = date("2026-11-26T10:00:00Z"),
                ),
                documents()[1],
            ),
        ).whenever(documentClient).search(201)

        val rows = render(get("/mandates/201")).select(".doc-row")

        assertEquals(listOf("Expirée"), rows[0].select(".doc-row__tags .status-tag--error").map { it.text() })
        assertEquals("Analysé", rows[0].selectFirst("[data-doc-status]")?.text()?.replace("Statut : ", ""))
        assertTrue(rows[1].select(".doc-row__tags .status-tag--error").isEmpty())
    }

    @Test
    fun `documents - deleted and changed`() {
        val deleted = render(get("/mandates/201").flashAttr("documentOutcome", "deleted"))
            .selectFirst("[data-documents-flash]")!!
        assertEquals("Document supprimé.", deleted.text())

        val changed = render(get("/mandates/201").flashAttr("documentOutcome", "changed"))
            .selectFirst("[data-documents-flash]")!!
        assertEquals("Ce document a changé ou n'existe plus.", changed.text())
        assertEquals("alert alert--warning", changed.className())
    }

    @Test
    fun `documents - not read on a locked mandate`() {
        doThrow(HttpClientErrorException.NotFound::class).whenever(mandateClient).get(201)

        render(get("/mandates/201"))

        verify(documentClient, never()).search(any())
    }

    // A LISTING mandate in flight (LAND_SALE's sale, approved): the owner verification only renders on those.
    private val listingMandate = LAND_SALE.copy(mandateType = MandateType.LISTING)

    @Test
    fun `an unresolved comparison renders the neutral hint`() {
        doReturn(
            OwnershipVerification(
                OwnershipVerificationStatus.VERIFIED,
                location = OwnershipLocation("Douala", "Bonabéri", OwnershipLocationStatus.UNRESOLVED),
            ),
        ).whenever(mandateClient).ownership(201)

        val hint = verificationSection().selectFirst("[data-ownership-location]")!!

        assertTrue(hint.text().contains("Ville du mandat"))
        assertTrue(hint.text().contains("Localité du titre"))
        assertTrue(hint.text().contains("Douala"))
        assertTrue(hint.text().contains("Bonabéri"))
        assertEquals(
            "Localité du titre inconnue : vérifiez que le titre et le mandat désignent le même bien.",
            hint.selectFirst("p")?.text(),
        )
        assertEquals("#documents-title", hint.selectFirst("a[href='#documents-title']")!!.attr("href"))
        assertEquals("Vérifié", verificationSection().selectFirst(".status-tag")!!.text())
    }

    @Test
    fun `a blank place reads non precisée and both blanks hide the hint`() {
        doReturn(
            OwnershipVerification(
                OwnershipVerificationStatus.VERIFIED,
                location = OwnershipLocation("", "Bonabéri", OwnershipLocationStatus.UNRESOLVED),
            ),
        ).whenever(mandateClient).ownership(201)
        assertTrue(verificationSection().selectFirst("[data-ownership-location]")!!.text().contains("non précisée"))

        doReturn(
            OwnershipVerification(
                OwnershipVerificationStatus.VERIFIED,
                location = OwnershipLocation("", "", OwnershipLocationStatus.UNRESOLVED),
            ),
        ).whenever(mandateClient).ownership(201)
        assertNull(verificationSection().selectFirst("[data-ownership-location]"))
    }

    @Test
    fun `a property mismatch renders its places, not a hint`() {
        doReturn(
            OwnershipVerification(
                OwnershipVerificationStatus.FAILED,
                listOf(reason("OWNERSHIP_PROPERTY_MISMATCH")),
                location = OwnershipLocation("Douala", "Yaoundé", OwnershipLocationStatus.MISMATCH),
            ),
        ).whenever(mandateClient).ownership(201)

        val section = verificationSection()

        assertTrue(section.text().contains("Le titre désigne un bien à Yaoundé, le mandat à Douala."))
        assertNull(section.selectFirst("[data-reason-places]"))
        assertNull(section.selectFirst("[data-ownership-location]"))
    }

    @Test
    fun `a match renders no hint`() {
        doReturn(
            OwnershipVerification(
                OwnershipVerificationStatus.VERIFIED,
                location = OwnershipLocation("Douala", "Douala", OwnershipLocationStatus.MATCH),
            ),
        ).whenever(mandateClient).ownership(201)

        assertNull(verificationSection().selectFirst("[data-ownership-location]"))
    }

    private fun reason(code: String, details: List<String> = emptyList()) = OwnershipVerificationReason(code, details)

    private fun location(mandateCity: String, documentLocality: String, status: OwnershipLocationStatus) =
        OwnershipLocation(mandateCity, documentLocality, status)

    // The rendered owner verification of a LISTING mandate, any state stubbed before.
    private fun verificationSection(mandate: Mandate = listingMandate): Element =
        render(mandate).selectFirst("section.ownership")!!

    @Test
    fun `the owner verification renders its states`() {
        doReturn(OwnershipVerification(OwnershipVerificationStatus.PENDING, listOf(reason("OWNERSHIP_ID_MISSING"))))
            .whenever(mandateClient).ownership(201)
        val missing = verificationSection()

        assertTrue(missing.text().contains("Vérification du propriétaire"))
        val missingBlock = missing.selectFirst("[data-ownership-missing]")!!
        assertTrue(missingBlock.hasClass("alert--warning"))
        assertFalse(missingBlock.hasClass("alert--info"))
        assertTrue(missingBlock.text().contains("Pièces manquantes"))
        assertFalse(missingBlock.text().contains("Vérification en cours"))
        assertTrue(missingBlock.text().contains("Pièce d'identité : carte nationale d'identité"))
        assertNull(missingBlock.selectFirst(".ownership__actions"))
        assertEquals("#documents-title", missing.selectFirst("a[href='#documents-title']")!!.attr("href"))
        assertNull(missing.selectFirst("[data-ownership-pending]"))
        assertNull(missing.selectFirst(".ownership__head .status-tag"))

        doReturn(OwnershipVerification(OwnershipVerificationStatus.PENDING)).whenever(mandateClient).ownership(201)
        val reading = verificationSection()

        val readingBlock = reading.selectFirst("[data-ownership-pending]")!!
        assertTrue(readingBlock.hasClass("alert--info"))
        assertFalse(readingBlock.hasClass("alert--warning"))
        assertTrue(readingBlock.text().contains("Vérification en cours"))
        assertFalse(readingBlock.text().contains("Pièces manquantes"))
        assertTrue(readingBlock.text().contains("La lecture des pièces est en cours"))
        assertEquals("Voir les documents", readingBlock.selectFirst(".ownership__actions a")!!.text())
        assertEquals("#documents-title", readingBlock.selectFirst(".ownership__actions a")!!.attr("href"))
        assertNull(reading.selectFirst("[data-ownership-missing]"))
        assertNull(reading.selectFirst(".ownership__head .status-tag"))

        doReturn(OwnershipVerification(OwnershipVerificationStatus.VERIFIED)).whenever(mandateClient).ownership(201)
        val verified = verificationSection()
        assertTrue(verified.text().contains("Propriétaire vérifié"))
        assertTrue(verified.text().contains("Un propriétaire vérifié est ce qui permet de publier l'annonce."))
        // No date, and no document of the Documents rows named here.
        assertFalse(Regex("\\d{2}/\\d{2}/\\d{4}").containsMatchIn(verified.text()))
        // The non-overridden intro is the link sentence.
        assertTrue(verified.text().contains("À partir des pièces de la section Documents."))
        assertEquals("section Documents", verified.selectFirst("a[href='#documents-title']")!!.text())

        doReturn(
            OwnershipVerification(
                OwnershipVerificationStatus.FAILED,
                listOf(reason("OWNERSHIP_ID_UNUSABLE")),
            ),
        ).whenever(mandateClient).ownership(201)
        val failed = verificationSection()
        assertTrue(failed.text().contains("Propriétaire non vérifié"))
        assertTrue(failed.text().contains("La pièce d'identité n'a pas pu être vérifiée."))
        assertFalse(failed.text().contains("Le document n'a pas pu être lu."))
        assertNull(failed.selectFirst("[data-ownership-failed] .ownership__actions"))
    }

    @Test
    fun `the owner verification is absent on a search mandate`() {
        val page = render(APPROVED)

        assertNull(page.selectFirst("section.ownership"))
    }

    @Test
    fun `the owner verification sits immediately before the Documents section`() {
        doReturn(OwnershipVerification(OwnershipVerificationStatus.VERIFIED)).whenever(mandateClient).ownership(201)

        val page = render(listingMandate)
        val ownership = page.selectFirst("section.ownership")!!

        assertEquals(page.selectFirst("section.documents"), ownership.nextElementSibling())
    }

    @Test
    fun `a verified owner links the mandate's listing`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(OwnershipVerification(OwnershipVerificationStatus.VERIFIED)).whenever(mandateClient).ownership(201)

        val verified = verificationSection()

        assertEquals("/listings/501", verified.selectFirst("a[href='/listings/501']")!!.attr("href"))
    }

    @Test
    fun `a verified owner without a listing has no dead link`() {
        doReturn(OwnershipVerification(OwnershipVerificationStatus.VERIFIED)).whenever(mandateClient).ownership(201)

        val verified = verificationSection()

        assertTrue(verified.select("a[href^='/listings']").isEmpty())
    }

    @Test
    fun `an overridden owner verification has its own state`() {
        doReturn(OwnershipVerification(OwnershipVerificationStatus.VERIFIED, overridden = true))
            .whenever(mandateClient).ownership(201)

        val section = verificationSection()

        assertEquals("Vérifiée par Ndopify", section.selectFirst(".status-tag")!!.text())
        assertTrue(section.text().contains("Propriétaire vérifié"))
        assertEquals(
            "Par Ndopify, après examen : l'annonce peut être publiée.",
            section.selectFirst("[data-ownership-overridden]")?.text(),
        )
        assertFalse(section.text().contains("Un propriétaire vérifié est ce qui permet de publier l'annonce."))
        assertFalse(section.text().contains("à partir des pièces de la section Documents"))
        assertFalse(Regex("\\d{2}/\\d{2}/\\d{4}").containsMatchIn(section.text()))
        assertTrue(section.select("a[href^='/listings']").isEmpty())
    }

    @Test
    fun `an overridden verified owner links the mandate's listing`() {
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(OwnershipVerification(OwnershipVerificationStatus.VERIFIED, overridden = true))
            .whenever(mandateClient).ownership(201)

        val section = verificationSection()

        assertEquals("Vérifiée par Ndopify", section.selectFirst(".status-tag")!!.text())
        assertEquals("/listings/501", section.selectFirst("a[href='/listings/501']")!!.attr("href"))
    }

    @Test
    fun `the owner verification says when it is unavailable`() {
        doThrow(RestClientException("down")).whenever(mandateClient).ownership(201)

        val section = verificationSection()

        assertTrue(section.text().contains("Vérification indisponible"))
        assertEquals(
            "Rechargez la page dans quelques instants.",
            section.selectFirst("[data-ownership-unavailable] .alert__title")?.nextElementSibling()?.text(),
        )
        assertNull(section.selectFirst(".status-tag"))
    }

    @Test
    fun `a sale's co-brokerage section reads the share, the estimate and the base`() {
        doReturn(MANDATE.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE))
            .whenever(mandateClient).get(201)
        doReturn(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")))
            .whenever(mandateClient).coBrokerage(201)

        val section = coBrokerageSection()
        val row = section.selectFirst(".co-brokerage__value")!!

        assertEquals("Co-courtage", section.selectFirst("h2")?.text())
        assertEquals("50 % — 6,25M FCFA (sur 250M FCFA)", row.text().replace('\u00a0', ' '))
        assertEquals("50 %", row.selectFirst(".co-brokerage__share")?.text())
        assertEquals("6,25M FCFA", row.selectFirst("strong")?.text()?.replace('\u00a0', ' '))
        assertEquals("250M FCFA", row.selectFirst("[data-co-brokerage-base-value]")?.text()?.replace('\u00a0', ' '))
        assertEquals("/mandates/201/co-brokerage", section.selectFirst("a[data-co-brokerage-edit]")?.attr("href"))
        assertEquals(
            "btn btn--secondary btn--compact",
            section.selectFirst("a[data-co-brokerage-edit]")?.className(),
        )
    }

    @Test
    fun `the contract terms section sits above the co-brokerage`() {
        doReturn(MANDATE.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
        doReturn(CoBrokerage(50)).whenever(mandateClient).coBrokerage(201)

        val page = render(get("/mandates/201"))
        val next = page.selectFirst("[data-terms-section]")?.nextElementSibling()

        assertNotNull(next)
        assertTrue(next.hasClass("co-brokerage"), next.outerHtml())
    }

    @Test
    fun `a closed mandate's co-brokerage has no modifier`() {
        doReturn(MANDATE.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED))
            .whenever(mandateClient).get(201)
        doReturn(CoBrokerage(50)).whenever(mandateClient).coBrokerage(201)

        val section = coBrokerageSection()
        val row = section.selectFirst(".co-brokerage__value")!!

        assertEquals("50 %", row.text().replace('\u00a0', ' '))
        assertEquals("50 %", row.selectFirst(".co-brokerage__share")?.text())
        assertNull(row.selectFirst("strong"))
        assertNull(row.selectFirst("[data-co-brokerage-base]"))
        assertNull(section.selectFirst("a[data-co-brokerage-edit]"))
    }

    @Test
    fun `a published listing's co-brokerage has no modifier`() {
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE))
            .whenever(mandateClient).get(201)
        publishedListing()
        doReturn(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")))
            .whenever(mandateClient).coBrokerage(201)

        val section = coBrokerageSection()

        assertNull(section.selectFirst("a[data-co-brokerage-edit]"))
    }

    @Test
    fun `a listing mandate without a readable offer renders no section`() {
        doReturn(MANDATE.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst("[data-co-brokerage]"))
    }

    @Test
    fun `a search mandate renders no section and reads no offer`() {
        // MANDATE is a SEARCH one: its share is never consumed (#525), even when an offer could be read
        doReturn(MANDATE).whenever(mandateClient).get(201)
        doReturn(CoBrokerage(50)).whenever(mandateClient).coBrokerage(201)

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst("[data-co-brokerage]"))
        verify(mandateClient, never()).coBrokerage(201)
    }

    private fun coBrokerageSection() = render(get("/mandates/201")).selectFirst("[data-co-brokerage]")
        ?: error("no co-brokerage section")

    @Test
    fun `a co-brokerage match card shows the co-brokerage line under its title`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, coBrokerage = true))
        doReturn(mapOf(3012L to CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF"))))
            .whenever(listingClient).coBrokerage(listOf(3012L))

        val card = render(APPROVED).selectFirst("[data-match]")!!

        val block = card.selectFirst(".co-brokerage-highlight")!!
        assertEquals("Co-courtage :", block.selectFirst(".co-brokerage-highlight__label")?.text())
        // Only the figure is bold: the rate, a dash and the amount
        assertEquals("strong", block.selectFirst(".co-brokerage-highlight__value")?.tagName())
        assertEquals("50 % - 150K FCFA", block.selectFirst(".co-brokerage-highlight__value")?.text()?.replace('\u00a0', ' '))
        // Under the card's title, above its facts and its visit
        assertEquals("assignment__head", block.previousElementSibling()?.className())
        assertEquals("match__facts", block.nextElementSibling()?.className())
    }

    @Test
    fun `an own-inventory match card has no co-brokerage block`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201))
        doReturn(mapOf(3012L to CoBrokerage(50))).whenever(listingClient).coBrokerage(listOf(3012L))

        assertNull(render(APPROVED).selectFirst("[data-match] [data-match-co-brokerage]"))
    }

    @Test
    fun `a co-brokerage match without an estimate shows the share alone`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, coBrokerage = true))
        doReturn(mapOf(3012L to CoBrokerage(40))).whenever(listingClient).coBrokerage(listOf(3012L))

        val block = render(APPROVED).selectFirst("[data-match-co-brokerage]")!!

        assertEquals("40 %", block.selectFirst(".co-brokerage-highlight__value")?.text())
    }

    @Test
    fun `a listing proposal card shows your co-brokerage, an own-client card none`() {
        publishedListing()
        doReturn(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")))
            .whenever(mandateClient).coBrokerage(201)

        val page = render(APPROVED.copy(mandateType = MandateType.LISTING))
        val other = page.selectFirst("li[data-proposal]:has([data-proposal-protected])")!!
        val own = page.select("[data-proposal]").first { it.selectFirst("[data-proposal-link]") != null }

        val block = other.selectFirst("[data-proposal-co-brokerage]")!!
        assertEquals("Votre co-courtage :", block.selectFirst(".co-brokerage-highlight__label")?.text())
        assertEquals("50 % - 6,25M FCFA", block.selectFirst(".co-brokerage-highlight__value")?.text()?.replace('\u00a0', ' '))
        // Directly under the card's sent line, itself directly under the title (#630)
        assertEquals("proposal-card__meta", block.previousElementSibling()?.className())
        assertEquals("assignment__head", block.previousElementSibling()?.previousElementSibling()?.className())
        assertNull(own.selectFirst("[data-proposal-co-brokerage]"))
    }

    @Test
    fun `a card reads its sent line directly under the title, above its facts and fragments`() {
        // Listing: #proposal-9002 carries a requested visit and a received (WITH_OWNER) offer; #proposal-9003 the
        // co-brokerage block. On both, the sent line (.proposal-card__meta) is the first element after the header.
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        publishedListing()
        doReturn(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")))
            .whenever(mandateClient).coBrokerage(201)
        doReturn(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
                ),
            ),
        ).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)
        doReturn(listOf(receivedSummary(OfferStatus.WITH_OWNER, matchId = 9002))).whenever(offerClient)
            .search(204L)

        val listingPage = render(listingMandate())

        val listingCard = listingPage.selectFirst("#proposal-9002 article")!!
        assertNotNull(listingCard.selectFirst("[data-proposal-visit] .match-fragment"))
        assertNotNull(listingCard.selectFirst("[data-proposal-offer] .match-fragment"))
        val listingChildren = listingCard.children()
        val listingMeta = listingChildren.indexOfFirst { it.hasClass("proposal-card__meta") }
        assertTrue(listingMeta == 1, "listing meta index $listingMeta in ${listingChildren.map { it.className() }}")
        assertTrue(listingMeta < listingChildren.indexOfFirst { it.hasAttr("data-proposal-visit") })
        assertTrue(listingMeta < listingChildren.indexOfFirst { it.hasAttr("data-proposal-offer") })

        val otherCard = listingPage.selectFirst("#proposal-9003 article")!!
        val otherChildren = otherCard.children()
        val otherMeta = otherChildren.indexOfFirst { it.hasClass("proposal-card__meta") }
        assertTrue(otherMeta == 1, "other-agent meta index $otherMeta in ${otherChildren.map { it.className() }}")
        assertTrue(otherMeta < otherChildren.indexOfFirst { it.hasAttr("data-proposal-co-brokerage") })

        // Search: a proposed, co-brokered match carries its status line, its co-brokerage and its facts.
        withMatches(
            MatchFixtures.MATCH_A.copy(
                mandateId = 201,
                status = MatchStatus.PROPOSED,
                proposedAt = proposedAt,
                coBrokerage = true,
            ),
        )
        doReturn(mapOf(3012L to CoBrokerage(50, Money(150_000, "XAF"), Money(1_500_000, "XAF"))))
            .whenever(listingClient).coBrokerage(listOf(3012L))

        val searchCard = render(APPROVED).selectFirst("[data-match-id=9001] article")!!
        val searchChildren = searchCard.children()
        val searchStatus = searchChildren.indexOfFirst { it.hasAttr("data-match-status") }
        assertTrue(searchStatus == 1, "search status index $searchStatus in ${searchChildren.map { it.className() }}")
        assertTrue(searchStatus < searchChildren.indexOfFirst { it.hasAttr("data-match-co-brokerage") })
        assertTrue(searchStatus < searchChildren.indexOfFirst { it.hasAttr("data-match-facts") })
    }

    @Test
    fun `the co-brokerage outcome is worded on the page`() {
        val saved = render(get("/mandates/201").flashAttr(MandateController.CO_BROKERAGE_OUTCOME, MandateController.CO_BROKERAGE_SAVED))
            .selectFirst("[data-mandate-flash]")!!
        assertEquals("Co-courtage enregistré.", saved.selectFirst("[data-mandate-flash-text]")?.text())
        assertEquals("alert alert--success", saved.className())

        val failed = render(get("/mandates/201").flashAttr(MandateController.CO_BROKERAGE_OUTCOME, MandateController.FAILED))
            .selectFirst("[data-mandate-flash]")!!
        assertEquals("Le co-courtage n'a pas pu être modifié.", failed.selectFirst("[data-mandate-flash-text]")?.text())
        assertEquals("alert alert--error", failed.className())

        val changed = render(get("/mandates/201").flashAttr(MandateController.CO_BROKERAGE_OUTCOME, MandateController.CHANGED))
            .selectFirst("[data-mandate-flash]")!!
        assertEquals(
            "Ce mandat a changé entre-temps : vérifiez son état avant de recommencer.",
            changed.selectFirst("[data-mandate-flash-text]")?.text(),
        )
        assertEquals("alert alert--warning", changed.className())
    }

    // #516: the listing mandate's Offres reçues and both mandates under offer.

    private fun receivedSummary(
        status: OfferStatus,
        id: Long = 8010,
        matchId: Long = 9002,
        buyer: String = "Ariane Tchouta",
        closeReason: com.wutsi.ndopify.offer.dto.OfferCloseReason = com.wutsi.ndopify.offer.dto.OfferCloseReason.UNKNOWN,
    ) = offerSummary(id = id, matchId = matchId, listingId = 501, status = status).copy(
        customerName = buyer,
        buyerSignedAt = date("2026-12-10T09:14:00Z"),
        ownerDecision = when (status) {
            OfferStatus.OWNER_APPROVED -> com.wutsi.ndopify.offer.dto.OfferSignatureDecision.SIGNED
            OfferStatus.OWNER_REFUSED -> com.wutsi.ndopify.offer.dto.OfferSignatureDecision.REFUSED
            else -> com.wutsi.ndopify.offer.dto.OfferSignatureDecision.UNKNOWN
        },
        ownerDecidedAt = if (status == OfferStatus.OWNER_APPROVED || status == OfferStatus.OWNER_REFUSED) {
            date("2026-12-11T10:00:00Z")
        } else {
            null
        },
        closeReason = closeReason,
    )

    private fun listingMandate() = APPROVED.copy(mandateType = MandateType.LISTING)

    /** A Chat-onboarded Listing mandate: born APPROVED on the Agent's Attestation, no Assignment and no Contract. */
    private fun chatOnboarded(status: MandateStatus, closedAt: Date? = null) = APPROVED.copy(
        mandateType = MandateType.LISTING,
        contractId = null,
        status = status,
        closedAt = closedAt,
    )

    @Test
    fun `AC1 - a closed Chat-onboarded mandate shows Assignment and Approval as skipped`() {
        doReturn(null as AssignmentSummary?).whenever(assignmentClient).accepted(201)
        val page = render(chatOnboarded(MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z")))

        val steps = page.select("[data-mandate-steps] li")
        assertEquals(listOf("ASSIGNED", "PENDING_APPROVAL", "APPROVED", "CLOSED"), steps.map { it.attr("data-step") })
        assertEquals(listOf("skipped", "skipped", "done", "done"), steps.map { it.attr("data-state") })
        assertEquals(
            listOf("Sans objet", "Sans objet", "Terminé", "Terminé"),
            steps.map { it.selectFirst(".tracker__mark .visually-hidden")?.text() },
        )
        assertEquals(listOf("", "", "20 oct. 2026", "01 nov. 2026"), steps.map { it.selectFirst("[data-step-date]")?.text() })
        assertEquals(listOf("", "", "", "step"), steps.map { it.attr("aria-current") })
        assertEquals("Étape 4 sur 4 · Clôturé, le 01 nov. 2026", page.selectFirst("[data-step-summary]")?.text())
        assertEquals("Mandat n° 201", page.selectFirst(".mandate__meta")?.text())
    }

    @Test
    fun `AC2 - a cancelled Chat-onboarded mandate shows Assignment and Approval as skipped`() {
        doReturn(null as AssignmentSummary?).whenever(assignmentClient).accepted(201)
        val page = render(
            chatOnboarded(MandateStatus.CANCELLED, closedAt = date("2026-10-19T10:00:00Z")).copy(
                cancellationCode = MandateCancellationCode.CHANGE_OF_PLANS,
            ),
        )

        val steps = page.select("[data-mandate-steps] li")
        assertEquals(listOf("skipped", "skipped", "done", "done"), steps.map { it.attr("data-state") })
        assertEquals(
            listOf("Sans objet", "Sans objet", "Terminé", "Terminé"),
            steps.map { it.selectFirst(".tracker__mark .visually-hidden")?.text() },
        )
        assertEquals(listOf("", "", "20 oct. 2026", "19 oct. 2026"), steps.map { it.selectFirst("[data-step-date]")?.text() })
        assertEquals("Annulé", page.selectFirst("[data-step=CLOSED] .mandate-steps__label")?.text())
        assertEquals(listOf(false, false, false, true), steps.map { it.hasClass("mandate-steps__step--cancelled") })
        assertEquals("Étape 4 sur 4 · Annulé, le 19 oct. 2026", page.selectFirst("[data-step-summary]")?.text())
    }

    @Test
    fun `AC3 - an active Chat-onboarded mandate shows Assignment and Approval as skipped`() {
        doReturn(null as AssignmentSummary?).whenever(assignmentClient).accepted(201)

        listOf(
            MandateStatus.APPROVED to "Étape 3 sur 4 · Actif, le 20 oct. 2026",
            MandateStatus.UNDER_OFFER to "Étape 3 sur 4 · Sous offre, le 20 oct. 2026",
        ).forEach { (status, summary) ->
            val page = render(chatOnboarded(status))

            val steps = page.select("[data-mandate-steps] li")
            assertEquals(listOf("skipped", "skipped", "current", "todo"), steps.map { it.attr("data-state") })
            assertEquals(
                listOf("Sans objet", "Sans objet", null, null),
                steps.map { it.selectFirst(".tracker__mark .visually-hidden")?.text() },
            )
            assertEquals(listOf("", "", "20 oct. 2026", ""), steps.map { it.selectFirst("[data-step-date]")?.text() })
            assertEquals(listOf("", "", "step", ""), steps.map { it.attr("aria-current") })
            assertEquals(summary, page.selectFirst("[data-step-summary]")?.text())
        }
    }

    @Test
    fun `AC6 - a mandate approved through its contract never marks a step skipped`() {
        val closed = render(APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z")))
        assertEquals(listOf("done", "done", "done", "done"), closed.select("[data-mandate-steps] li").map { it.attr("data-state") })

        val approved = render(APPROVED)
        assertEquals(listOf("done", "done", "current", "todo"), approved.select("[data-mandate-steps] li").map { it.attr("data-state") })
        assertEquals(
            listOf("Terminé", "Terminé", null, null),
            approved.select("[data-mandate-steps] li").map { it.selectFirst(".tracker__mark .visually-hidden")?.text() },
        )
    }

    @Test
    fun `AC7 - a failed contract read never marks a step skipped`() {
        doThrow(ResourceAccessException("down")).whenever(contractClient).get("c-201")

        val page = render(APPROVED.copy(status = MandateStatus.CLOSED, closedAt = date("2026-11-01T10:00:00Z")))

        val steps = page.select("[data-mandate-steps] li")
        assertEquals(listOf("done", "todo", "done", "done"), steps.map { it.attr("data-state") })
        assertEquals(
            listOf("Terminé", null, "Terminé", "Terminé"),
            steps.map { it.selectFirst(".tracker__mark .visually-hidden")?.text() },
        )
    }

    private fun endedListing(
        mandateStatus: MandateStatus,
        listingStatus: ListingStatus,
        matches: List<Match>,
        offers: List<OfferSummary> = emptyList(),
        visits: List<VisitSummary> = emptyList(),
    ) {
        doReturn(
            APPROVED.copy(
                mandateType = MandateType.LISTING,
                status = mandateStatus,
                closedAt = date("2026-12-22T10:00:00Z"),
            ),
        ).whenever(mandateClient).get(201)
        doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
        doReturn(ListingViewsTest.COMPLETE.copy(status = listingStatus)).whenever(listingClient).get(501)
        doReturn(matches).whenever(matchClient)
            .searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))
        doReturn(ListingViewsTest.SEARCHES).whenever(mandateClient).searchByIds(any(), any())
        doReturn(ListingViewsTest.CUSTOMERS).whenever(customerClient).search(any())
        doReturn(visits).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)
        doReturn(offers).whenever(offerClient).searchByListingMandate(201L)
    }

    @Test
    fun `a published listing's card carries its client's offer line, not a thread`() {
        publishedListing()
        doReturn(listOf(receivedSummary(OfferStatus.WITH_OWNER, matchId = 9002))).whenever(offerClient)
            .search(204L)

        val page = render(listingMandate())

        assertNull(page.selectFirst("[data-offers-received-section]"))
        val card = page.selectFirst("#proposal-9002")!!
        val line = card.selectFirst("[data-proposal-offer] [data-match-offer-line]")!!
        val head = line.selectFirst("[data-match-offer-head]")!!
        val facts = line.selectFirst("[data-match-offer-facts]")!!
        assertTrue(line.hasClass("match__offer"))
        assertTrue(line.hasClass("match-fragment"))
        assertFalse(line.hasClass("match-fragment--empty"))
        assertEquals(
            "/offers/8010?back=/mandates/203%23proposal-9002-title",
            head.selectFirst("[data-match-offer-link]")?.attr("href"),
        )
        assertEquals("Chez le propriétaire", plain(head.selectFirst("[data-match-offer-tag]")))
        assertEquals("235K FCFA / mois", plain(facts.selectFirst("[data-match-offer-price]")))
        assertEquals("· modifiée le 09 déc. 2026", plain(facts.selectFirst("[data-match-offer-date]")))
        assertNull(head.selectFirst("[data-match-offer-price]"))
    }

    @Test
    fun `the card waiting for the agent offers Ouvrir et transmettre once`() {
        publishedListing()
        doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002))).whenever(offerClient)
            .search(204L)

        val page = render(listingMandate())

        val card = page.selectFirst("#proposal-9002")!!
        val action = card.selectFirst("[data-proposal-offer-send]")!!
        assertEquals("Ouvrir et transmettre", action.text())
        assertEquals(
            "/offers/8010?back=/mandates/203%23proposal-9002-title",
            action.attr("href"),
        )
        assertEquals("Ouvrir et transmettre l'offre n° OFF-2026-000042", action.attr("aria-label"))
        assertTrue(action.hasClass("btn--secondary"))
        assertTrue(action.hasClass("btn--compact"))
        assertTrue(action.hasClass("match-fragment__cta"))
        assertEquals(1, page.select("[data-proposal-offer-send]").size)
        assertEquals(
            listOf("Intéressés", "En attente (2)", "Terminés"),
            page.select(".assignments__group-title").map { it.text() },
        )
    }

    @Test
    fun `a co-brokered client is named by its offer and keeps its agent card`() {
        publishedListing()
        doReturn(listOf(receivedSummary(OfferStatus.WITH_OWNER, matchId = 9003, buyer = "Georges Nkoulou")))
            .whenever(offerClient).searchByListingMandate(201L)

        val card = render(listingMandate()).selectFirst("#proposal-9003")!!

        assertEquals("Georges Nkoulou", plain(card.selectFirst("[data-proposal-client]")))
        assertNull(card.selectFirst("[data-proposal-link]"))
        assertNotNull(card.selectFirst("[data-agent-card]"))
    }

    @Test
    fun `an under-offer listing keeps its cards and puts the accepted offer in Sous offre`() {
        publishedListing()
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.UNDER_OFFER))
            .whenever(mandateClient).get(201)
        doReturn(
            listOf(
                receivedSummary(OfferStatus.OWNER_APPROVED, matchId = 9002),
                receivedSummary(OfferStatus.CLOSED_BY_ACCEPTANCE, matchId = 9003, id = 8011),
            ),
        ).whenever(offerClient).searchByListingMandate(201L)
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED, matchId = 9002))).whenever(offerClient)
            .search(204L)

        val page = render(get("/mandates/201"))

        assertEquals("Acceptée", plain(page.selectFirst("#proposal-9002 [data-match-offer-tag]")))
        assertTrue(page.select(".assignments__group-title").any { it.text() == "Sous offre" })
        assertEquals("Terminés", page.select(".assignments__group-title").last()?.text())
        assertEquals("Refusée", plain(page.selectFirst("#proposal-9003 [data-match-offer-tag]")))
        assertEquals(
            "/offers/8010?back=/mandates/201%23proposals-title",
            page.selectFirst("[data-main-offer] [data-match-offer-link]")?.attr("href"),
        )
    }

    @Test
    fun `an unreadable offers read leaves the cards without lines and says so`() {
        publishedListing()
        doThrow(ResourceAccessException("down")).whenever(offerClient).searchByListingMandate(201L)

        val page = render(listingMandate())

        assertEquals(4, page.select("[data-proposal]").size)
        assertNull(page.selectFirst("[data-proposal-offer]"))
        assertNull(page.selectFirst("[data-match-offer-line]"))
        assertTrue(
            page.selectFirst("[data-proposals-offers-unavailable]")!!.text()
                .contains("Les offres de cette annonce ne peuvent pas être lues pour le moment."),
        )
        assertFalse(page.text().contains("Aucune offre"))
    }

    @Test
    fun `a proposed listing client shows no visit or offer fragment`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        publishedListing()
        doReturn(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(matchId = 9001, mandateId = 207, listingId = 501, customerId = 17),
                ),
            ),
        ).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)

        val page = render(listingMandate())
        val card = page.selectFirst("#proposal-9001")!!

        assertEquals(
            listOf("À confirmer", "Intéressés (2)", "Terminés"),
            page.select("[data-listing-proposals] .assignments__group-title").map { it.text() },
        )
        assertNull(card.selectFirst("[data-proposal-offer]"))
        assertNull(card.selectFirst("[data-proposal-visit]"))
        assertNull(card.selectFirst(".match-fragment"))
    }

    @Test
    fun `AC1 - an interested listing client without an offer renders no offer fragment`() {
        publishedListing()
        doReturn(emptyList<OfferSummary>()).whenever(offerClient).searchByListingMandate(201L)

        val card = render(listingMandate()).selectFirst("#proposal-9002")!!

        assertNull(card.selectFirst("[data-proposal-offer]"))
        assertNull(card.selectFirst("[data-match-offer-line]"))
        assertNull(card.selectFirst("[data-match-offer-none]"))
        assertNull(card.selectFirst("[data-proposal-offer-send]"))
        assertNull(card.selectFirst("[data-match-offer-new]"))
        assertFalse(card.text().contains("Aucune offre"))
        assertEquals("Sandrine Eboa", plain(card.selectFirst("[data-proposal-client]")))
        assertNotNull(card.selectFirst("[data-proposal-summary]"))
        assertNotNull(card.selectFirst("[data-proposal-link]"))
    }

    @Test
    fun `AC1 - a closed listing mandate has no Offres recues section and keeps its cards`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        endedListing(
            MandateStatus.CLOSED,
            ListingStatus.RENTED,
            answered,
            offers = listOf(receivedSummary(OfferStatus.OWNER_APPROVED)),
        )
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED))).whenever(offerClient).search(204L)

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst("[data-offers-received-section]"))
        assertNull(page.selectFirst("#offers-title"))
        assertFalse(page.text().contains("Offres reçues"))
        val proposals = page.selectFirst("[data-listing-proposals]")!!
        assertEquals(3, proposals.select("[data-proposal]").size)
        assertEquals(
            listOf("Intéressés", "Sous offre", "Terminés"),
            proposals.select("h3.assignments__group-title").map { it.text() },
        )
        assertEquals("Acceptée", plain(page.selectFirst("#proposal-9002 [data-match-offer-tag]")))
        assertNull(proposals.selectFirst("[data-proposal-offer-send]"))
        assertNull(page.selectFirst("[data-listing-section]"))
    }

    @Test
    fun `AC2 - a closed listing mandate's cards carry each Match's newest Offer and no matchless Offer`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        val older = receivedSummary(OfferStatus.OWNER_REFUSED, id = 8010, matchId = 9003)
            .copy(modifiedAt = date("2026-12-10T09:14:00Z"))
        val newer = receivedSummary(OfferStatus.OWNER_APPROVED, id = 8011, matchId = 9003)
            .copy(modifiedAt = date("2026-12-11T10:00:00Z"))
        val matchless = receivedSummary(OfferStatus.OWNER_REFUSED, id = 8012, matchId = 0)
        endedListing(
            MandateStatus.CLOSED,
            ListingStatus.RENTED,
            answered,
            offers = listOf(older, newer, matchless),
        )

        val page = render(get("/mandates/201"))
        val card = page.selectFirst("#proposal-9003")!!

        assertNull(page.selectFirst("[data-offers-received-section]"))
        assertNull(page.selectFirst("a[href*='/offers/8010']"))
        assertNull(page.selectFirst("a[href*='/offers/8012']"))
        assertEquals(
            "/offers/8011?back=/mandates/201%23proposals-title",
            card.selectFirst("[data-proposal-offer] [data-match-offer-link]")?.attr("href"),
        )
        assertEquals("Acceptée", plain(card.selectFirst("[data-match-offer-tag]")))
        assertNull(card.selectFirst("[data-proposal-offer-send]"))
    }

    @Test
    fun `AC3 - a closed listing mandate shows no list-only sentence and keeps the ended empty sentence`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        endedListing(
            MandateStatus.CLOSED,
            ListingStatus.RENTED,
            answered,
            offers = listOf(receivedSummary(OfferStatus.CLOSED_BY_ACCEPTANCE, id = 8011, matchId = 9003)),
        )

        val closed = render(get("/mandates/201"))

        assertFalse(closed.text().contains("Offre fermée par l'acceptation d'une autre offre."))
        assertFalse(closed.text().contains("Aucune offre reçue"))

        endedListing(MandateStatus.CLOSED, ListingStatus.RENTED, emptyList())
        val empty = render(get("/mandates/201"))

        assertNull(empty.selectFirst("[data-offers-received-section]"))
        assertEquals(
            "Ce mandat s'est terminé sans proposition acceptée ou refusée.",
            plain(empty.selectFirst("[data-proposals-empty]")),
        )
    }

    @Test
    fun `AC4 - a failed received-offers read on a closed listing mandate shows the warning and no section`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        endedListing(MandateStatus.CLOSED, ListingStatus.RENTED, answered)
        doThrow(ResourceAccessException("down")).whenever(offerClient).searchByListingMandate(201L)

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst("[data-offers-received-section]"))
        assertNull(page.selectFirst("[data-proposal-offer]"))
        val warning = page.selectFirst("[data-proposals-offers-unavailable]")!!
        assertTrue(warning.text().contains("Offres indisponibles"))
        assertTrue(warning.text().contains("Les offres de cette annonce ne peuvent pas être lues pour le moment."))
        assertEquals(3, page.select("[data-proposal]").size)
    }

    @Test
    fun `an admin reads the cards' offers without Ouvrir et transmettre`() {
        publishedListing()
        doReturn(501L).whenever(listingClient).findIdByMandate(201, 99)
        doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT))).whenever(offerClient)
            .search(204L)

        val page = render(listingMandate().copy(agentId = 99))

        assertNotNull(page.selectFirst("#proposal-9002 [data-proposal-offer] [data-match-offer-link]"))
        assertNull(page.selectFirst("[data-proposal-offer-send]"))
        assertNull(page.selectFirst("[data-offers-received-section]"))
    }

    @Test
    fun `AC1 - an under-offer mandate shows its accepted Offer above the contact card`() {
        doReturn(APPROVED.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED, matchId = 9001))).whenever(offerClient).search(201L)

        val page = render(get("/mandates/201"))
        val line = page.selectFirst("[data-main-offer] .match-fragment")!!

        assertEquals("Sous offre", page.selectFirst(".mandate-intro__tags .status-tag--success")?.text())
        assertNull(page.selectFirst("[data-under-offer]"))
        assertNull(page.selectFirst("[data-panel=CLOSED]"))
        assertTrue(page.select(".alert__title").none { it.text() == "Sous offre" })
        assertTrue(page.body().html().indexOf("data-main-offer") < page.body().html().indexOf("contact-card"))
        assertTrue(line.hasClass("match__offer"))
        assertTrue(line.hasClass("match-fragment"))
        assertFalse(line.hasClass("match-fragment--empty"))
        assertEquals("Offre n° OFF-2026-000042", plain(line.selectFirst("[data-match-offer-link]")))
        assertEquals(
            "/offers/8010?back=/mandates/201%23matches-title",
            line.selectFirst("[data-match-offer-link]")?.attr("href"),
        )
        assertEquals("Acceptée", plain(line.selectFirst("[data-match-offer-tag]")))
        assertTrue(line.selectFirst("[data-match-offer-tag]")!!.hasClass("status-tag--success"))
        assertEquals("235K FCFA / mois", plain(line.selectFirst("[data-match-offer-price]")))
        assertEquals("· accord du propriétaire le 11 déc. 2026", plain(line.selectFirst("[data-match-offer-date]")))
        assertNull(line.selectFirst("[data-match-offer-new]"))
        assertNull(line.selectFirst("[data-proposal-offer-send]"))
    }

    @Test
    fun `AC4 - an under-offer mandate whose Offers read fails shows no main Offer and keeps the section warning`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(APPROVED.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
        doThrow(ResourceAccessException("down")).whenever(offerClient).search(201L)

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst("[data-main-offer]"))
        assertNull(page.selectFirst("[data-under-offer]"))
        assertNotNull(page.selectFirst("[data-offers-unavailable]"))
    }

    @Test
    fun `AC4 - an under-offer mandate without an accepted Offer shows no main Offer`() {
        doReturn(APPROVED.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_REFUSED, matchId = 9001))).whenever(offerClient).search(201L)

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst("[data-main-offer]"))
        assertNull(page.selectFirst("[data-under-offer]"))
        assertNull(page.selectFirst("[data-panel=CLOSED]"))
    }

    @Test
    fun `AC4 - an under-offer listing whose received read fails shows no main Offer and keeps the section warning`() {
        publishedListing()
        doReturn(listingMandate.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
        doThrow(ResourceAccessException("down")).whenever(offerClient).searchByListingMandate(201L)

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst("[data-main-offer]"))
        assertNull(page.selectFirst("[data-under-offer]"))
        assertNotNull(page.selectFirst("[data-proposals-offers-unavailable]"))
    }

    @Test
    fun `AC5 - an approved or cancelled mandate renders no main Offer`() {
        assertNull(render(APPROVED).selectFirst("[data-main-offer]"))

        val page = render(
            APPROVED.copy(status = MandateStatus.CANCELLED, closedAt = date("2026-10-19T10:00:00Z")),
        )

        assertNull(page.selectFirst("[data-main-offer]"))
        assertEquals("Mandat annulé", page.selectFirst("[data-panel=CANCELLED] .alert__title")?.text())
    }

    @Test
    fun `a search under offer offers no Faire une offre anywhere`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(APPROVED.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_REFUSED, matchId = 9001))).whenever(offerClient).search(201L)

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst("[data-search-stats]"))
        // #557: the Suivi des correspondances section is shown, but no card offers a new offer.
        val section = page.selectFirst("[data-matches-section]")!!
        assertEquals("À faire", section.select(".matches__group-title").single().text())
        assertFalse(section.text().contains("Faire une offre"))
        assertFalse(page.text().contains("Faire une nouvelle offre"))
    }

    @Test
    fun `AC2 - an under-offer search's accepted match without an offer renders no offer fragment`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(APPROVED.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
        doReturn(emptyList<OfferSummary>()).whenever(offerClient).search(201L)

        val page = render(get("/mandates/201"))
        val section = page.selectFirst("[data-matches-section]")!!
        val card = section.selectFirst("#match-9001")!!

        assertNull(card.selectFirst("[data-match-offer]"))
        assertNull(card.selectFirst("[data-match-offer-line]"))
        assertNull(card.selectFirst("[data-match-offer-none]"))
        assertNull(card.selectFirst("[data-match-offer-new]"))
        assertFalse(card.text().contains("Aucune offre"))
        assertFalse(section.text().contains("Faire une offre"))
        assertNotNull(card.selectFirst("[data-match-title]"))
    }

    @Test
    fun `AC2 - a stayed card without an offer renders no offer fragment`() {
        withStayMatches(listOf(stayedMatch), closed = listOf(closedListing()))

        val card = render(APPROVED).selectFirst("[data-match-id=9001][data-match-stayed]")!!

        assertNull(card.selectFirst("[data-match-offer]"))
        assertNull(card.selectFirst("[data-match-offer-line]"))
        assertNull(card.selectFirst("[data-match-offer-none]"))
        assertNull(card.selectFirst("[data-match-offer-new]"))
        assertFalse(card.text().contains("Aucune offre"))
    }

    @Test
    fun `AC3 - a card with an offer keeps its filled fragment and its CTA`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(listOf(offerSummary(status = OfferStatus.BUYER_REFUSED))).whenever(offerClient).search(201L)

        val searchCard = render(APPROVED).selectFirst("[data-match-id=9001]")!!
        assertEquals("Offre n° OFF-2026-000042", plain(searchCard.selectFirst("[data-match-offer-link]")))
        assertEquals("Refusée par votre client", plain(searchCard.selectFirst("[data-match-offer-tag]")))
        assertEquals("235K FCFA / mois", plain(searchCard.selectFirst("[data-match-offer-price]")))
        assertEquals("Faire une offre", searchCard.selectFirst("[data-match-offer-new]")?.text())

        publishedListing()
        doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002)))
            .whenever(offerClient).search(204L)

        val listingCard = render(listingMandate()).selectFirst("#proposal-9002")!!
        assertEquals("Offre n° OFF-2026-000042", plain(listingCard.selectFirst("[data-match-offer-link]")))
        assertEquals("À transmettre", plain(listingCard.selectFirst("[data-match-offer-tag]")))
        assertEquals("Ouvrir et transmettre", listingCard.selectFirst("[data-proposal-offer-send]")?.text())
    }

    // #519: a fall-through returns both mandates to approved, so the search is active again.
    @Test
    fun `a search reopened after a fall-through has no Sous offre banner and its match cards are back`() {
        withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
        doReturn(APPROVED).whenever(mandateClient).get(201)
        doReturn(
            listOf(
                receivedSummary(
                    OfferStatus.OWNER_APPROVED,
                    matchId = 9001,
                    closeReason = com.wutsi.ndopify.offer.dto.OfferCloseReason.FALL_THROUGH,
                ).copy(closedAt = date("2026-12-20T10:00:00Z")),
            ),
        ).whenever(offerClient).search(201L)

        val page = render(get("/mandates/201"))

        assertNull(page.selectFirst("[data-under-offer]"))
        assertNull(page.selectFirst("[data-main-offer]"))
        assertFalse(page.selectFirst(".mandate-intro__tags")!!.text().contains("Sous offre"))
        assertNotNull(page.selectFirst("[data-matches-section]"))
        assertTrue(page.text().contains("Faire une offre"))
    }

    // #738: a listing mandate's proposal history after approval.

    @Test
    fun `AC4 - an active listing mandate renders refused and expired cards in Terminés`() {
        publishedListing()
        val expired = Match(
            id = 9005,
            mandateId = 204,
            listingId = 501,
            agentId = AGENT.id,
            status = MatchStatus.EXPIRED,
            proposedAt = date("2026-10-24T10:00:00Z"),
        )
        doReturn(ListingViewsTest.PROPOSALS + expired)
            .whenever(matchClient).searchByListings(listOf(501), MatchRules.SENT)

        val page = render(listingMandate())
        val section = page.selectFirst("[data-listing-proposals]")!!

        assertEquals(5, section.select("[data-proposal]").size)
        val refused = section.selectFirst("#proposal-9004")!!
        assertEquals("Refusé", refused.selectFirst("[data-proposal-tag]")?.text())
        assertEquals("status-tag status-tag--neutral", refused.selectFirst("[data-proposal-tag]")?.className())
        assertEquals("Refusé le 26 oct. 2026", refused.selectFirst("[data-proposal-summary]")?.text())
        val expiredCard = section.selectFirst("#proposal-9005")!!
        assertEquals("Expirée", expiredCard.selectFirst("[data-proposal-tag]")?.text())
        assertEquals("status-tag status-tag--warning", expiredCard.selectFirst("[data-proposal-tag]")?.className())
        assertEquals("Envoyé le 24 oct. 2026, sans réponse", expiredCard.selectFirst("[data-proposal-summary]")?.text())
        assertEquals(
            listOf("Intéressés (2)", "En attente", "Terminés (2)"),
            section.select("h3.assignments__group-title").map { it.text() },
        )
        assertNull(page.selectFirst("[data-proposal-outcomes]"))
        assertNotNull(section.selectFirst("#proposal-9003 [data-agent-card]"))
        verify(matchClient).searchByListings(listOf(501), MatchRules.SENT)
    }

    @Test
    fun `AC5 - an ended listing mandate renders only answered proposals with history-neutral empty copy`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        endedListing(
            MandateStatus.CANCELLED,
            ListingStatus.CANCELLED,
            answered,
            offers = listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002)),
        )
        doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002))).whenever(offerClient)
            .search(204L)

        val page = render(get("/mandates/201"))
        val section = page.selectFirst("[data-listing-proposals]")!!

        assertEquals(
            listOf("Intéressés", "En attente", "Terminés"),
            section.select("h3.assignments__group-title").map { it.text() },
        )
        assertEquals(3, section.select("[data-proposal]").size)
        assertFalse(section.text().contains("À faire"))
        assertFalse(section.text().contains("Expirée"))
        assertNull(page.selectFirst("[data-proposal-outcomes]"))
        val card = section.selectFirst("#proposal-9002")!!
        assertEquals(
            "/offers/8010?back=/mandates/203%23proposal-9002-title",
            card.selectFirst("[data-proposal-offer] [data-match-offer-link]")?.attr("href"),
        )
        assertNull(card.selectFirst("[data-proposal-offer-send]"))
        verify(matchClient).searchByListings(listOf(501), listOf(MatchStatus.ACCEPTED, MatchStatus.REJECTED))

        endedListing(MandateStatus.CLOSED, ListingStatus.RENTED, emptyList())
        val empty = render(get("/mandates/201")).selectFirst("[data-listing-proposals]")!!
        assertTrue(empty.selectFirst("[data-proposals-empty]")!!.hasClass("section-empty"))
        assertEquals(
            "Ce mandat s'est terminé sans proposition acceptée ou refusée.",
            plain(empty.selectFirst("[data-proposals-empty]")),
        )
        assertNull(empty.selectFirst("[data-proposals-list]"))

        endedListing(
            MandateStatus.CLOSED,
            ListingStatus.RENTED,
            answered,
            offers = listOf(receivedSummary(OfferStatus.OWNER_APPROVED)),
        )
        val closed = render(get("/mandates/201"))
        assertNotNull(closed.selectFirst("[data-listing-proposals]"))
        assertNull(closed.selectFirst("[data-offers-received-section]"))

        doReturn(PENDING.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED))
            .whenever(mandateClient).get(201)
        assertNull(render(get("/mandates/201")).selectFirst("[data-listing-proposals]"))
    }

    @Test
    fun `AC6 - an ended mandate hides CTAs and keeps links, an active one keeps actions`() {
        doReturn(VisitFixtures.NOW).whenever(clock).millis()
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        endedListing(
            MandateStatus.CANCELLED,
            ListingStatus.CANCELLED,
            answered,
            offers = listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002)),
            visits = listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
                ),
            ),
        )
        doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002))).whenever(offerClient)
            .search(204L)

        val page = render(get("/mandates/201"))
        val card = page.selectFirst("#proposal-9002")!!

        assertEquals(
            "/visits/7001?back=/mandates/203%23proposals-title",
            card.selectFirst("[data-proposal-visit] a.match-fragment__title")?.attr("href"),
        )
        assertEquals("À confirmer", card.selectFirst("[data-proposal-visit] [data-visit-tag]")?.text())
        assertNull(card.selectFirst("[data-visit-schedule]"))
        assertNull(card.selectFirst("[data-visit-timer]"))
        assertEquals(
            "/offers/8010?back=/mandates/203%23proposal-9002-title",
            card.selectFirst("[data-proposal-offer] [data-match-offer-link]")?.attr("href"),
        )
        assertNull(card.selectFirst("[data-proposal-offer-send]"))
        assertEquals("/mandates/204#matches-title", card.selectFirst("a[data-proposal-link]")?.attr("href"))
        assertNotNull(page.selectFirst("#proposal-9003 .agent-card"))
        assertNull(page.selectFirst("[data-listing-proposals] [data-match-schedule-link]"))

        publishedListing()
        doReturn(
            listOf(
                VisitFixtures.summary(
                    VisitFixtures.requested().copy(matchId = 9002, mandateId = 204, listingId = 501, customerId = 14),
                ),
            ),
        ).whenever(visitClient).searchByListings(AGENT.id, VisitRules.COUNTED, listOf(501L), 100)
        doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002)))
            .whenever(offerClient).search(204L)

        val active = render(listingMandate()).selectFirst("#proposal-9002")!!
        assertNull(active.selectFirst("[data-visit-schedule]"))
        assertEquals("Il reste 47 h pour confirmer", active.selectFirst("[data-visit-timer]")?.text())
        assertEquals("Ouvrir et transmettre", active.selectFirst("[data-proposal-offer-send]")?.text())
    }

    @Test
    fun `AC1 - an own Buyer's newest Offer shows with its Offer page link, badge, price and date`() {
        publishedListingWithApprovedSearches()
        doReturn(
            listOf(
                receivedSummary(OfferStatus.BUYER_REFUSED, id = 8067, matchId = 9002, buyer = "Sandrine Eboa")
                    .copy(createdAt = date("2026-12-08T09:00:00Z"), modifiedAt = date("2026-12-08T09:00:00Z")),
                receivedSummary(OfferStatus.OWNER_REFUSED, id = 8066, matchId = 9002, buyer = "Sandrine Eboa"),
            ),
        ).whenever(offerClient).search(204L)

        val card = render(listingMandate()).selectFirst("#proposal-9002")!!

        assertEquals("Offre n° OFF-2026-000042", plain(card.selectFirst("[data-match-offer-link]")))
        assertEquals(
            "/offers/8066?back=/mandates/203%23proposal-9002-title",
            card.selectFirst("[data-match-offer-link]")?.attr("href"),
        )
        assertEquals("Refusée", plain(card.selectFirst("[data-match-offer-tag]")))
        assertEquals("235K FCFA / mois", plain(card.selectFirst("[data-match-offer-price]")))
        assertEquals("· refusée le 11 déc. 2026", plain(card.selectFirst("[data-match-offer-date]")))
        val action = card.selectFirst("[data-match-offer-new]")!!
        assertEquals("Faire une offre", action.text())
        assertEquals(
            "/mandates/204/offers/new?match=9002&back=/mandates/203%23proposal-9002-title",
            action.attr("href"),
        )
        assertNull(card.selectFirst("[data-proposal-offer-send]"))
    }

    @Test
    fun `AC3 - an eligible own Buyer with no Offer shows Aucune offre and Faire une offre`() {
        publishedListingWithApprovedSearches()
        doReturn(emptyList<OfferSummary>()).whenever(offerClient).search(204L)

        val card = render(listingMandate()).selectFirst("#proposal-9002")!!

        val line = card.selectFirst("[data-proposal-offer] [data-match-offer-line]")!!
        assertTrue(line.hasClass("match-fragment--empty"))
        assertEquals("Aucune offre", plain(line.selectFirst("[data-match-offer-none] .match-fragment__title")))
        val action = card.selectFirst("[data-match-offer-new]")!!
        assertEquals("Faire une offre", action.text())
        assertEquals(
            "/mandates/204/offers/new?match=9002&back=/mandates/203%23proposal-9002-title",
            action.attr("href"),
        )
    }

    @Test
    fun `AC3 AC7 - no Faire une offre when the Listing mandate is not approved or the offers read fails`() {
        publishedListingWithApprovedSearches()
        doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.UNDER_OFFER))
            .whenever(mandateClient).get(201)

        val card = render(get("/mandates/201")).selectFirst("#proposal-9002")!!
        assertNull(card.selectFirst("[data-proposal-offer]"))
        assertNull(card.selectFirst("[data-match-offer-new]"))

        publishedListingWithApprovedSearches()
        doThrow(ResourceAccessException("down")).whenever(offerClient).search(204L)

        val page = render(listingMandate())
        assertNotNull(page.selectFirst("[data-proposals-offers-unavailable]"))
        assertTrue(page.select("[data-proposal-offer]").isEmpty())
        assertFalse(page.text().contains("Aucune offre"))
    }

    @Test
    fun `AC5 - an own Buyer's card is grouped by its Offer's state`() {
        publishedListingWithApprovedSearches()
        doReturn(listOf(receivedSummary(OfferStatus.DRAFT, id = 8041, matchId = 9002, buyer = "Sandrine Eboa")))
            .whenever(offerClient).search(204L)

        val page = render(listingMandate())

        val headings = page.select("[data-listing-proposals] h3.assignments__group-title")
        assertEquals(listOf("À faire", "Intéressés", "En attente", "Terminés"), headings.map { it.text() })
        assertNotNull(headings.first { it.text() == "À faire" }.nextElementSibling()?.selectFirst("#proposal-9002"))
        assertEquals("Brouillon", plain(page.selectFirst("#proposal-9002 [data-match-offer-tag]")))
        assertNull(page.selectFirst("#proposal-9002 [data-match-offer-new]"))
    }

    @Test
    fun `AC8 - an ended Listing mandate shows the own Buyer's newest Offer read-only`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        endedListing(MandateStatus.CANCELLED, ListingStatus.CANCELLED, answered)
        doReturn(listOf(receivedSummary(OfferStatus.OWNER_REFUSED, id = 8066, matchId = 9002, buyer = "Sandrine Eboa")))
            .whenever(offerClient).search(204L)

        val card = render(get("/mandates/201")).selectFirst("#proposal-9002")!!

        assertEquals(
            "/offers/8066?back=/mandates/203%23proposal-9002-title",
            card.selectFirst("[data-match-offer-link]")?.attr("href"),
        )
        assertEquals("Refusée", plain(card.selectFirst("[data-match-offer-tag]")))
        assertNull(card.selectFirst("[data-match-offer-new]"))
        assertNull(card.selectFirst("[data-proposal-offer-send]"))
    }

    @Test
    fun `a deleted draft returns to the listing Proposal card with its flash`() {
        publishedListing()
        doReturn(listingMandate()).whenever(mandateClient).get(201)

        val page = render(get("/mandates/201").flashAttr(MandateController.OFFER_DELETED, 8010L))

        val flash = page.selectFirst("[data-listing-proposals] [data-offer-flash]")!!
        assertTrue(flash.hasClass("alert--success"))
        assertEquals(
            "Brouillon supprimé. Le bien peut de nouveau recevoir une offre.",
            plain(flash.selectFirst("[data-offer-flash-text]")),
        )
    }

    @Test
    fun `AC7 - the search side and other listing sections are unchanged`() {
        val answered = ListingViewsTest.PROPOSALS.filter {
            it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
        }
        endedListing(
            MandateStatus.CLOSED,
            ListingStatus.RENTED,
            answered,
            offers = listOf(receivedSummary(OfferStatus.OWNER_APPROVED)),
        )

        val page = render(get("/mandates/201"))

        assertNotNull(page.selectFirst("[data-listing-proposals]"))
        assertNull(page.selectFirst("[data-listing-section]"))
        assertNull(page.selectFirst("[data-ownership-verified]"))
        assertNull(page.selectFirst("[data-ownership-pending]"))
        assertNull(page.selectFirst("[data-ownership-missing]"))
        assertNull(page.selectFirst("[data-ownership-failed]"))
        assertNull(page.selectFirst("[data-ownership-unavailable]"))
        verify(listingClient, never()).images(any())
        assertNull(page.selectFirst("[data-offers-received-section]"))
    }

    @Test
    fun `AC8 - the listing proposal history is French, formatted and labelled`() {
        publishedListing()
        val expired = Match(
            id = 9005,
            mandateId = 204,
            listingId = 501,
            agentId = AGENT.id,
            status = MatchStatus.EXPIRED,
            proposedAt = date("2026-10-24T10:00:00Z"),
        )
        doReturn(ListingViewsTest.PROPOSALS + expired)
            .whenever(matchClient).searchByListings(listOf(501), MatchRules.SENT)

        val page = render(listingMandate())
        val section = page.selectFirst("[data-listing-proposals]")!!

        assertEquals("h2", section.selectFirst("#proposals-title")?.tagName())
        assertEquals("Suivi des correspondances", section.selectFirst("#proposals-title")?.text())
        assertTrue(section.select("h3.assignments__group-title").all { it.text().isNotBlank() })
        assertTrue(section.select("[data-proposal-tag]").all { it.text().isNotBlank() })
        assertTrue(section.select("a[data-proposal-link]").all { it.text().isNotBlank() })
        assertEquals("Refusé le 26 oct. 2026", section.selectFirst("#proposal-9004 [data-proposal-summary]")?.text())
        assertEquals(
            "Envoyé le 24 oct. 2026, sans réponse",
            section.selectFirst("#proposal-9005 [data-proposal-summary]")?.text(),
        )
        assertFalse(section.text().contains("FCFA"))
        assertFalse(Regex("\\d{2}/\\d{2}/\\d{4}").containsMatchIn(section.text()))
    }

    @Test
    fun `AC1 - a signed auto-renewal contract before its end date shows the stop action`() {
        doReturn(CONTRACT.copy(autoRenewal = true)).whenever(contractClient).get("c-201")

        val page = render(APPROVED, "/mandates/201")

        val link = page.selectFirst("[data-renewal-stop-link]")!!
        assertEquals("/mandates/201?stop=1#stop-title", link.attr("href"))
        assertEquals("Arrêter le renouvellement", link.text())
        assertNull(page.selectFirst("[data-renewal-stop-form]"))
    }

    @Test
    fun `AC1 - stop=1 shows the confirmation naming the end date and the finality`() {
        doReturn(CONTRACT.copy(autoRenewal = true)).whenever(contractClient).get("c-201")

        val page = render(APPROVED, "/mandates/201?stop=1")

        assertNull(page.selectFirst("[data-renewal-stop-link]"))
        val form = page.selectFirst("[data-renewal-stop-form]")!!
        assertEquals("/mandates/201/stop-renewal", form.attr("action"))
        assertEquals("post", form.attr("method"))
        val text = plain(form)
        val end = FORMATTER.date(date("2027-03-28T10:00:00Z"))
        assertTrue(
            text!!.contains(
                "Le renouvellement automatique sera arrêté. Le contrat prendra fin le $end et ne sera pas renouvelé. " +
                    "Cette décision ne peut pas être annulée.",
            ),
            text,
        )
        assertEquals("Annuler", form.selectFirst("[data-renewal-stop-cancel]")?.text())
        assertEquals("Arrêter le renouvellement", form.selectFirst("[data-renewal-stop-submit]")?.text())
    }

    @Test
    fun `AC3 - an off, closed or past contract shows no stop action`() {
        doReturn(CONTRACT.copy(autoRenewal = false)).whenever(contractClient).get("c-201")
        assertNull(render(APPROVED, "/mandates/201").selectFirst("[data-renewal-stop]"))
        assertNull(render(APPROVED, "/mandates/201?stop=1").selectFirst("[data-renewal-stop-form]"))

        doReturn(CONTRACT.copy(autoRenewal = true, renewalEnded = true)).whenever(contractClient).get("c-201")
        assertNull(render(APPROVED.copy(status = MandateStatus.CLOSED), "/mandates/201").selectFirst("[data-renewal-stop]"))
    }

    // #934: the Contrat de bail section

    private fun rentalUnderOffer() =
        APPROVED.copy(mandateType = MandateType.LISTING, listingType = ListingType.RENTAL, status = MandateStatus.UNDER_OFFER)

    @Test
    fun `AC1 - the empty Contrat de bail section offers the creation action`() {
        doReturn(LeaseAgreementViewsTest.EMPTY).whenever(leaseClient).getForMandate(201)

        val page = render(rentalUnderOffer())
        val section = page.selectFirst("[data-lease-section]")!!

        assertEquals("Contrat de bail", section.selectFirst("h2")?.text())
        assertEquals("Contrat de bail", section.selectFirst("#lease-title")?.text())
        val empty = section.selectFirst("[data-lease-empty]")!!
        assertTrue(empty.hasClass("section-empty"))
        val copy = plain(empty)!!
        assertTrue(copy.contains("Aucun contrat de bail."), copy)
        assertTrue(copy.contains("Créez le contrat de bail pour le faire signer au propriétaire et au locataire."), copy)
        val create = section.selectFirst("[data-lease-create]")!!
        assertEquals("/mandates/201/lease-agreement/new", create.attr("href"))
        assertEquals("Créer le contrat de bail", create.text())
        assertEquals("btn btn--secondary btn--compact", create.className())
        assertNull(section.selectFirst("[data-lease-open]"))
        assertNull(section.selectFirst("[data-lease-tag]"))
        assertNull(section.selectFirst("[data-lease-details]"))
        verify(leaseClient).getForMandate(201)
    }

    @Test
    fun `AC1 - the draft Contrat de bail section shows its number, Brouillon and both unsent parties`() {
        doReturn(LeaseAgreementViewsTest.DRAFT).whenever(leaseClient).getForMandate(201)

        val page = render(rentalUnderOffer())
        val section = page.selectFirst("[data-lease-section]")!!

        val tag = section.selectFirst("[data-lease-tag]")!!
        assertEquals("Brouillon", tag.text())
        assertTrue(tag.hasClass("status-tag--info"))
        assertEquals(
            listOf("Contrat", "Propriétaire", "Locataire"),
            section.select(".review__term").map { it.text() },
        )
        val values = section.select(".review__value").map { plain(it)!! }
        assertEquals("BAIL-2026-000001", values[0])
        assertTrue(values[1].contains("Emmanuel Tchoua"), values[1])
        assertTrue(values[1].contains("Non envoyé"), values[1])
        assertTrue(values[2].contains("Ariane Tchouta"), values[2])
        assertTrue(values[2].contains("Non envoyé"), values[2])
        assertFalse(section.text().contains("Contrat de bail n°"))
        val open = section.selectFirst("[data-lease-open]")!!
        assertEquals("/mandates/201/lease-agreement/ctr-lease-3014", open.attr("href"))
        assertEquals("Ouvrir le contrat de bail", open.text())
        assertEquals("btn btn--secondary btn--compact", open.className())
        assertNull(section.selectFirst("[data-lease-create]"))
        assertNull(section.selectFirst("[data-lease-empty]"))
    }

    @Test
    fun `AC1 - the section sits after the progress and before Suivi des correspondances`() {
        publishedListing()
        doReturn(LeaseAgreementViewsTest.EMPTY).whenever(leaseClient).getForMandate(201)

        val page = render(rentalUnderOffer())
        val progress = page.selectFirst(".mandate-progress")!!
        val lease = page.selectFirst("[data-lease-section]")!!
        val proposals = page.selectFirst("[data-listing-proposals]")!!

        assertTrue(progress.elementSiblingIndex() < lease.elementSiblingIndex())
        assertTrue(lease.elementSiblingIndex() < proposals.elementSiblingIndex())
    }

    @Test
    fun `AC1 - no Contrat de bail section on a sale, a search or another status`() {
        val rental = APPROVED.copy(mandateType = MandateType.LISTING, listingType = ListingType.RENTAL)
        val cases = listOf(
            rental.copy(listingType = ListingType.SALE, status = MandateStatus.UNDER_OFFER),
            rental.copy(status = MandateStatus.APPROVED),
            rental.copy(status = MandateStatus.CLOSED, closedAt = date("2026-12-22T10:00:00Z")),
            rental.copy(status = MandateStatus.CANCELLED, closedAt = date("2026-12-22T10:00:00Z")),
            APPROVED.copy(mandateType = MandateType.SEARCH, listingType = ListingType.RENTAL, status = MandateStatus.UNDER_OFFER),
        )
        for (mandate in cases) {
            val page = render(mandate)
            assertNull(page.selectFirst("[data-lease-section]"), mandate.toString())
        }
        verify(leaseClient, never()).getForMandate(anyLong())
    }

    @Test
    fun `AC1 - a failed lease agreement read leaves the section out and the rest of the page unchanged`() {
        for (failure in listOf(ResourceAccessException("down"), HttpServerErrorException(HttpStatus.BAD_GATEWAY))) {
            doThrow(failure).whenever(leaseClient).getForMandate(201)

            val page = render(rentalUnderOffer())

            assertNull(page.selectFirst("[data-lease-section]"))
            assertNotNull(page.selectFirst("[data-mandate]"))
            assertNotNull(page.selectFirst("#terms-title"))
            assertNotNull(page.selectFirst("nav.user-menu"))
            assertEquals("← Accueil", page.selectFirst(".page-toolbar .back-link a")?.text())
        }
    }

    private fun leaseContract(
        status: ContractStatus,
        ownerSigned: Boolean = false,
        renterSigned: Boolean = false,
        signedAt: String? = null,
        validUntil: String? = null,
    ): Contract = LeaseAgreementViewsTest.CONTRACT.copy(
        status = status,
        signedAt = signedAt?.let { Date.from(Instant.parse(it)) },
        validUntil = validUntil?.let { Date.from(Instant.parse(it)) },
        parties = listOf(
            ContractParty(
                id = "cp-owner",
                role = ContractPartyRole.OWNER,
                legalName = "Emmanuel Tchoua",
                legalEmail = "emmanuel@demo.invalid",
                signatureRequired = true,
                signed = ownerSigned,
                signedAt = if (ownerSigned) Date.from(Instant.parse("2026-12-20T10:00:00Z")) else null,
            ),
            ContractParty(
                id = "cp-renter",
                role = ContractPartyRole.RENTER,
                legalName = "Ariane Tchouta",
                legalEmail = "ariane@demo.invalid",
                signatureRequired = true,
                signed = renterSigned,
                signedAt = if (renterSigned) Date.from(Instant.parse("2026-12-22T10:00:00Z")) else null,
            ),
            ContractParty(
                id = "cp-agent",
                role = ContractPartyRole.AGENT,
                legalName = "Serge Ngono",
                legalEmail = "serge@demo.invalid",
                signatureRequired = false,
            ),
        ),
    )

    private fun stubLease(contract: Contract) {
        doReturn(LeaseAgreementViewsTest.DRAFT.copy(contract = contract)).whenever(leaseClient).getForMandate(201)
    }

    @Test
    fun `AC2 - the awaiting Contrat de bail section tags both parties and offers no create action`() {
        stubLease(leaseContract(ContractStatus.PENDING_SIGNATURE))

        val section = render(rentalUnderOffer()).selectFirst("[data-lease-section]")!!

        val tag = section.selectFirst("[data-lease-tag]")!!
        assertEquals("En attente de signature", tag.text())
        assertTrue(tag.hasClass("status-tag--info"))
        val values = section.select(".review__value").map { plain(it)!! }
        assertTrue(values[1].contains("En attente de signature"), values[1])
        assertTrue(values[2].contains("En attente de signature"), values[2])
        assertNotNull(section.selectFirst("[data-lease-open]"))
        assertNull(section.selectFirst("[data-lease-create]"))
        assertNull(section.selectFirst("[data-lease-signed-only]"))
        assertFalse(section.text().contains("Signé le"))
    }

    @Test
    fun `AC4 - the one-signed Contrat de bail section shows one signed party and no create action`() {
        stubLease(leaseContract(ContractStatus.PENDING_SIGNATURE, ownerSigned = true))

        val section = render(rentalUnderOffer()).selectFirst("[data-lease-section]")!!

        assertEquals("En attente de signature", section.selectFirst("[data-lease-tag]")?.text())
        val values = section.select(".review__value").map { plain(it)!! }
        assertTrue(values[1].contains("Signé le ${FORMATTER.date(Date.from(Instant.parse("2026-12-20T10:00:00Z")))}"), values[1])
        assertTrue(section.select(".review__item")[1].selectFirst(".status-tag")!!.hasClass("status-tag--success"))
        assertTrue(values[2].contains("En attente de signature"), values[2])
        assertTrue(section.select(".review__item")[2].selectFirst(".status-tag")!!.hasClass("status-tag--info"))
        assertNotNull(section.selectFirst("[data-lease-open]"))
        assertNull(section.selectFirst("[data-lease-create]"))
    }

    @Test
    fun `AC5 - the signed Contrat de bail section shows Signé, the signed dates and no create action`() {
        stubLease(
            leaseContract(
                ContractStatus.SIGNED,
                ownerSigned = true,
                renterSigned = true,
                signedAt = "2026-12-22T10:00:00Z",
                validUntil = "2027-12-22T10:00:00Z",
            ),
        )

        val section = render(rentalUnderOffer()).selectFirst("[data-lease-section]")!!

        val tag = section.selectFirst("[data-lease-tag]")!!
        assertEquals("Signé", tag.text())
        assertTrue(tag.hasClass("status-tag--success"))
        assertEquals(
            listOf("Contrat", "Propriétaire", "Locataire", "Signé le", "Valable jusqu'au"),
            section.select(".review__term").map { it.text() },
        )
        val values = section.select(".review__value").map { plain(it)!! }
        assertTrue(values[1].contains("Signé le ${FORMATTER.date(Date.from(Instant.parse("2026-12-20T10:00:00Z")))}"), values[1])
        assertTrue(values[2].contains("Signé le ${FORMATTER.date(Date.from(Instant.parse("2026-12-22T10:00:00Z")))}"), values[2])
        assertEquals(FORMATTER.date(Date.from(Instant.parse("2026-12-22T10:00:00Z"))), values[3])
        assertEquals(FORMATTER.date(Date.from(Instant.parse("2027-12-22T10:00:00Z"))), values[4])
        assertNotNull(section.selectFirst("[data-lease-open]"))
        assertNull(section.selectFirst("[data-lease-create]"))
    }

    @Test
    fun `AC7 - the expired Contrat de bail section shows Expiré, Non signé and both actions`() {
        stubLease(leaseContract(ContractStatus.EXPIRED))

        val section = render(rentalUnderOffer()).selectFirst("[data-lease-section]")!!

        val tag = section.selectFirst("[data-lease-tag]")!!
        assertEquals("Expiré", tag.text())
        assertTrue(tag.hasClass("status-tag--neutral"))
        val values = section.select(".review__value").map { plain(it)!! }
        assertTrue(values[1].contains("Non signé"), values[1])
        assertTrue(values[2].contains("Non signé"), values[2])
        val terms = section.select(".review__term").map { it.text() }
        assertFalse(terms.contains("Signé le"))
        assertEquals("/mandates/201/lease-agreement/new", section.selectFirst("[data-lease-create]")?.attr("href"))
        assertEquals(
            "/mandates/201/lease-agreement/ctr-lease-3014",
            section.selectFirst("[data-lease-open]")?.attr("href"),
        )
    }

    @Test
    fun `AC3 - a cancelled agreement shows Annulé, Non signé and both actions on the Contrat de bail section`() {
        stubLease(leaseContract(ContractStatus.CANCELLED))

        val section = render(rentalUnderOffer()).selectFirst("[data-lease-section]")!!

        val tag = section.selectFirst("[data-lease-tag]")!!
        assertEquals("Annulé", tag.text())
        assertTrue(tag.hasClass("status-tag--neutral"))
        val terms = section.select(".review__term").map { it.text() }
        assertEquals(listOf("Contrat", "Propriétaire", "Locataire"), terms)
        val values = section.select(".review__value").map { plain(it)!! }
        assertEquals("BAIL-2026-000001", values[0])
        assertTrue(values[1].contains("Non signé"), values[1])
        assertTrue(values[2].contains("Non signé"), values[2])
        assertTrue(section.select(".review__item")[1].selectFirst(".status-tag")!!.hasClass("status-tag--neutral"))
        assertTrue(section.select(".review__item")[2].selectFirst(".status-tag")!!.hasClass("status-tag--neutral"))
        assertFalse(section.text().contains("Signé le"))
        assertFalse(section.text().contains("Contrat de bail n°"))
        assertEquals("/mandates/201/lease-agreement/new", section.selectFirst("[data-lease-create]")?.attr("href"))
        assertEquals(
            "/mandates/201/lease-agreement/ctr-lease-3014",
            section.selectFirst("[data-lease-open]")?.attr("href"),
        )
        assertNull(section.selectFirst("[data-lease-cancel]"))
        assertNull(section.selectFirst(".btn--danger"))
    }

    @Test
    fun `AC4 - a rental listing mandate that left Under offer by a fall-through shows no Contrat de bail section`() {
        stubLease(leaseContract(ContractStatus.CANCELLED))

        val page = render(rentalUnderOffer().copy(status = MandateStatus.APPROVED))

        assertNull(page.selectFirst("[data-lease-section]"))
    }
}
