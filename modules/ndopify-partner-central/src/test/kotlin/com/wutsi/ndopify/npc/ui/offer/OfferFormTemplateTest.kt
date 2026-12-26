package com.wutsi.ndopify.npc.ui.offer

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.DocumentField
import com.wutsi.ndopify.mandate.dto.DocumentStatus
import com.wutsi.ndopify.mandate.dto.DocumentType
import com.wutsi.ndopify.mandate.dto.MandateDocument
import com.wutsi.ndopify.match.dto.MatchStatus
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
import com.wutsi.ndopify.npc.ui.ScriptFixtures
import com.wutsi.ndopify.npc.ui.layout.HttpClientErrorHandler
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.CUSTOMER
import com.wutsi.ndopify.npc.ui.match.MatchFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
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
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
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

/** Renders `templates/offer/form.html` through [OfferController] with a real Thymeleaf engine. */
class OfferFormTemplateTest {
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
    private val match = MatchFixtures.MATCH_A.copy(
        id = 9008,
        mandateId = 204,
        listingId = 3012,
        status = MatchStatus.ACCEPTED,
    )
    private val offer = OfferFixtures.RENTAL_OFFER.copy(mandateId = 204, matchId = 9008, listingId = 3012)
    private val documents = listOf(
        document(1, DocumentType.PAY_SLIP, DocumentStatus.EXTRACTED, "Bulletin de paie — octobre 2026"),
        document(2, DocumentType.NATIONAL_ID, DocumentStatus.EXTRACTED, "Carte nationale d'identité"),
        document(4, DocumentType.BANK_PRE_APPROVAL, DocumentStatus.EXTRACTED, "Accord de principe — 18 novembre 2026"),
        document(5, DocumentType.PASSPORT, DocumentStatus.EXTRACTED, "Passeport"),
        document(3, DocumentType.PROOF_OF_FUNDS, DocumentStatus.UPLOADED, "Justificatif de fonds"),
        document(6, DocumentType.OTHER, DocumentStatus.FAILED, "Document"),
    )

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        OfferFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(mandate).whenever(mandateClient).get(204)
        doReturn(match).whenever(matchClient).get(9008)
        doReturn(OfferFixtures.RENTAL).whenever(listingClient).get(3012)
        doReturn(documents).whenever(documentClient).search(204)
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
                    agentClient,
                    offerClient,
                    locationClient,
                    tenantContext,
                    java.time.Clock.systemUTC(),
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

    private fun perform(request: MockHttpServletRequestBuilder): MvcResult = mvc.perform(request).andReturn()

    private fun plain(element: org.jsoup.nodes.Element?): String? = element?.text()?.let { norm(it) }

    private fun norm(text: String): String = text.replace('\u00a0', ' ')

    private fun badRequest(parameter: String): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.BAD_REQUEST)
        ex.setBodyConvertFunction {
            ErrorResponse(Error(code = ErrorCode.HTTP_INVALID_PARAMETER, parameter = com.wutsi.ndopify.error.dto.Parameter(name = parameter)))
        }
        return ex
    }

    private fun conflict(code: String, offerId: Long? = null): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction {
            ErrorResponse(Error(code = code, data = offerId?.let { mapOf("offerId" to it) } ?: emptyMap()))
        }
        return ex
    }

    private fun form(vararg params: Pair<String, String>): MockHttpServletRequestBuilder {
        val builder = post("/mandates/204/offers").param("match", "9008")
        params.forEach { (name, value) -> builder.param(name, value) }
        return builder
    }

    @Test
    fun `AC2 - the offer form's top back link reads Suivi des correspondances`() {
        val page = render(get("/mandates/204/offers/new").param("match", "9008"))

        val back = page.selectFirst("[data-back-link]")!!
        assertEquals("← Suivi des correspondances", back.text())
        assertEquals("/mandates/204#matches-title", back.attr("href"))
    }

    @Test
    fun `the rental form has a real label per control and the listing's terms`() {
        val page = render(get("/mandates/204/offers/new").param("match", "9008"))

        assertEquals("Faire une offre — Ndopify Partner Central", page.title())
        assertEquals("Faire une offre", page.selectFirst("h1")?.text())
        val form = page.selectFirst("form[data-offer-form]")!!
        assertEquals("/mandates/204/offers", form.attr("action"))
        assertEquals("9008", form.selectFirst("input[name=match]")?.attr("value"))

        mapOf(
            "rent" to "Loyer mensuel",
            "advanceRent" to "Avance sur loyer",
            "securityDeposit" to "Caution",
            "leaseTerm" to "Durée du bail",
        ).forEach { (id, label) ->
            assertEquals(label, page.selectFirst("label[for=$id]")?.text(), id)
        }
        assertTrue(page.selectFirst("label[for=comment]")!!.text().startsWith("Commentaire"))
        assertEquals("Conditions de la location", page.selectFirst("fieldset legend")?.text())

        assertEquals(MandateLabels.formatNumber(300_000), page.selectFirst("input#rent")?.attr("value"))
        assertEquals("3", page.selectFirst("select#advanceRent option[selected]")?.attr("value"))
        assertEquals("2", page.selectFirst("select#securityDeposit option[selected]")?.attr("value"))
        assertEquals("12", page.selectFirst("select#leaseTerm option[selected]")?.attr("value"))
        assertEquals("FCFA / mois", plain(page.selectFirst(".input-unit__suffix")))

        val property = page.selectFirst("form[data-offer-form] .section-list > section.section")!!
        assertEquals("Le bien", property.selectFirst("h2")?.text())
        assertTrue(plain(property.selectFirst("p"))!!.contains("Appartement · 2 chambres"))
        assertNull(page.selectFirst("[data-offer-reference]"))
        assertNull(page.selectFirst("[data-offer-fixed]"))
        assertNull(page.selectFirst("select#matchId"))
    }

    @Test
    fun `the sale form asks the price and the arrhes`() {
        val saleMandate = mandate.copy(listingType = ListingType.SALE)
        val saleMatch = match.copy(id = 9007, listingId = 601)
        doReturn(saleMandate).whenever(mandateClient).get(204)
        doReturn(saleMatch).whenever(matchClient).get(9007)
        doReturn(OfferFixtures.SALE).whenever(listingClient).get(601)

        val page = render(get("/mandates/204/offers/new").param("match", "9007"))

        assertEquals("Conditions de la vente", page.selectFirst("fieldset legend")?.text())
        assertEquals("Prix", page.selectFirst("label[for=price]")?.text())
        assertTrue(page.selectFirst("label[for=earnestMoney]")!!.text().startsWith("Arrhes"))
        assertEquals(MandateLabels.formatNumber(250_000_000), page.selectFirst("input#price")?.attr("value"))
        assertNull(page.selectFirst("#rent"))
        assertEquals("FCFA", plain(page.selectFirst("input#price + .input-unit__suffix")))
        assertEquals("Demandé : 250 000 000 FCFA", plain(page.selectFirst("#priceSale-ask")))
        assertNull(page.selectFirst("#advanceRent-ask"))
        assertNull(page.selectFirst("#rent-ask"))
        assertTrue(page.selectFirst("#priceSale-delta")!!.hasAttr("hidden"))
        ScriptFixtures.write("offer-form-sale", page)
    }

    @Test
    fun `the form titles its sections and shows each ask`() {
        val page = render(get("/mandates/204/offers/new").param("match", "9008"))

        val property = page.selectFirst("form[data-offer-form] .section-list > section.section")!!
        assertEquals("Le bien", property.selectFirst("h2")?.text())
        assertTrue(plain(property.selectFirst("p"))!!.contains("Appartement · 2 chambres"))
        assertEquals("Conditions de la location", page.selectFirst("fieldset legend")?.text())
        assertEquals("Documents", page.selectFirst("#offer-documents legend")?.text())
        assertEquals("Demandé : 300 000 FCFA / mois", plain(page.selectFirst("#rent-ask")))
        assertEquals("Demandé : 3 mois", plain(page.selectFirst("#advanceRent-ask")))
        assertEquals("Demandé : 2 mois", plain(page.selectFirst("#securityDeposit-ask")))
        assertEquals("Demandé : 12 mois", plain(page.selectFirst("#leaseTerm-ask")))
        assertNull(page.selectFirst("[data-offer-reference]"))
        assertFalse(page.text().contains("Un brouillon garde ces conditions"))
        assertEquals("300000", page.selectFirst("input#rent")?.attr("data-price-ask"))
        assertEquals(" / mois", page.selectFirst("input#rent")?.attr("data-price-period"))
        assertTrue(page.selectFirst("#rent-delta")!!.hasAttr("hidden"))
    }

    @Test
    fun `the form's delta is below the asking rent on an edit`() {
        val page = render(get("/mandates/204/offers/8002/edit"))

        val delta = page.selectFirst("#rent-delta")!!
        assertFalse(delta.hasAttr("hidden"))
        assertEquals("-65K FCFA / mois", plain(delta))
        assertTrue(delta.hasClass("field__delta--below"))
    }

    @Test
    fun `the documents are the eligible ids, never an identity piece`() {
        val page = render(get("/mandates/204/offers/new").param("match", "9008"))

        val boxes = page.select("input[name=documentIds]")
        assertEquals(listOf("1", "4"), boxes.map { it.attr("value") })
        val text = page.selectFirst("[data-offer-documents]")!!.text()
        assertFalse(text.contains("NATIONAL_ID"))
        assertFalse(text.contains("PASSPORT"))
        assertFalse(text.contains("Carte nationale"))
        assertFalse(text.contains("Passeport"))
        assertTrue(text.contains("Bulletin de paie — octobre 2026"))
        assertTrue(text.contains("Accord de principe — 18 novembre 2026"))
        assertTrue(text.contains("Salaire net"))
        assertEquals("Documents", page.selectFirst("#offer-documents legend")?.text())
        assertNull(page.selectFirst("#offer-documents-hint"))
        assertEquals("Cinq documents au plus peuvent être annoncés.", plain(page.selectFirst("#offer-documents-cap")))
    }

    @Test
    fun `the no documents state`() {
        doReturn(emptyList<MandateDocument>()).whenever(documentClient).search(204)

        val page = render(get("/mandates/204/offers/new").param("match", "9008"))

        assertEquals(
            "Aucun document dans ce mandat : vous pouvez enregistrer l'offre, votre client présentera ses justificatifs au propriétaire.",
            plain(page.selectFirst("[data-offer-no-documents]")),
        )
        assertEquals(0, page.select("input[name=documentIds]").size)
        assertEquals("Documents", page.selectFirst("#offer-documents legend")?.text())
        assertFalse(page.selectFirst("#offer-documents")!!.hasAttr("aria-describedby"))
    }

    @Test
    fun `AC5 - the offer form empty documents message is a section-empty box`() {
        doReturn(emptyList<MandateDocument>()).whenever(documentClient).search(204)

        val page = render(get("/mandates/204/offers/new").param("match", "9008"))

        val empty = page.selectFirst("[data-offer-no-documents]")!!
        assertTrue(empty.hasClass("section-empty"))
        assertEquals(
            "Aucun document dans ce mandat : vous pouvez enregistrer l'offre, votre client présentera ses justificatifs au propriétaire.",
            plain(empty),
        )
    }

    @Test
    fun `the documents fieldset describes itself only with ids on the page`() {
        val withDocuments = render(get("/mandates/204/offers/new").param("match", "9008"))
        assertDescribedBy(withDocuments, "offer-documents-cap")

        val withDocumentsAndError = Jsoup.parse(perform(form("rent" to "0", "documentIds" to "99")).response.contentAsString)
        assertDescribedBy(withDocumentsAndError, "offer-documents-cap documentIds-error")

        doReturn(emptyList<MandateDocument>()).whenever(documentClient).search(204)

        val withoutDocuments = render(get("/mandates/204/offers/new").param("match", "9008"))
        assertDescribedBy(withoutDocuments, null)

        val withoutDocumentsAndError = Jsoup.parse(perform(form("rent" to "0", "documentIds" to "99")).response.contentAsString)
        assertDescribedBy(withoutDocumentsAndError, "documentIds-error")
    }

    private fun assertDescribedBy(page: Document, expected: String?) {
        val fieldset = page.selectFirst("#offer-documents")!!
        if (expected == null) {
            assertFalse(fieldset.hasAttr("aria-describedby"))
            return
        }
        val value = fieldset.attr("aria-describedby")
        assertEquals(expected, value)
        value.split(" ").forEach { id -> assertNotNull(page.getElementById(id), id) }
    }

    @Test
    fun `the error summary links to the fields`() {
        val result = perform(
            form(
                "rent" to "0",
                "advanceRent" to "25",
                "securityDeposit" to "25",
                "leaseTerm" to "",
                "comment" to "x".repeat(1001),
                "documentIds" to "99",
            ),
        )
        val page = Jsoup.parse(result.response.contentAsString)

        assertEquals("offer/form", result.modelAndView?.viewName)
        val links = page.select("[data-offer-errors] a").map { it.attr("href") }.toSet()
        assertEquals(
            setOf("#rent", "#advanceRent", "#securityDeposit", "#leaseTerm", "#comment", "#offer-documents"),
            links,
        )
        assertEquals(OfferRules.RENT_REQUIRED, plain(page.selectFirst("#rent-error")))
        assertEquals(OfferRules.ADVANCE_TOO_LONG, plain(page.selectFirst("#advanceRent-error")))
        assertEquals(OfferRules.DEPOSIT_TOO_LONG, plain(page.selectFirst("#securityDeposit-error")))
        assertEquals(OfferRules.LEASE_TERM_REQUIRED, plain(page.selectFirst("#leaseTerm-error")))
        assertEquals(OfferRules.COMMENT_TOO_LONG, plain(page.selectFirst("#comment-error")))
        assertEquals(OfferRules.DOCUMENT_NOT_ELIGIBLE, plain(page.selectFirst("#documentIds-error")))
        assertEquals("Les documents", plain(page.selectFirst("[data-offer-errors] a[href=#offer-documents]")))
        assertEquals("0", page.selectFirst("input#rent")?.attr("value"))
        assertEquals("25", page.selectFirst("select#advanceRent option[selected]")?.attr("value"))
        assertEquals("25", page.selectFirst("select#securityDeposit option[selected]")?.attr("value"))
        assertEquals("Corriger et enregistrer", page.selectFirst("button[data-offer-submit]")?.text())
    }

    @Test
    fun `a server refusal shows its field error under the rent`() {
        doThrow(badRequest("price")).whenever(offerClient).create(any())

        val result = perform(
            form("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
        )
        val page = Jsoup.parse(result.response.contentAsString)

        assertEquals(OfferRules.RENT_REQUIRED, plain(page.selectFirst("#rent-error")))
        assertEquals("300 000", page.selectFirst("input#rent")?.attr("value"))
    }

    @Test
    fun `an under-offer listing is the locked view`() {
        doReturn(OfferFixtures.RENTAL.copy(underOffer = true)).whenever(listingClient).get(3012)

        val page = render(get("/mandates/204/offers/new").param("match", "9008"))

        val locked = page.selectFirst("[data-offer-locked-under-offer]")!!
        assertEquals("Ce bien est sous offre", locked.selectFirst(".alert__title")?.text())
        assertEquals(
            "L'annonce reste visible et visitable, mais n'accepte plus d'offres.",
            plain(locked.selectFirst("p")),
        )
        assertEquals("/mandates/204#matches-title", locked.selectFirst("a.btn")?.attr("href"))
        assertEquals("Retour au suivi des correspondances", locked.selectFirst("a.btn")?.text())
        assertNull(page.selectFirst("form[data-offer-form]"))
    }

    @Test
    fun `AC6 - a match not accepted is the locked view and keeps its Retour button`() {
        doReturn(match.copy(status = MatchStatus.PROPOSED)).whenever(matchClient).get(9008)

        val page = render(get("/mandates/204/offers/new").param("match", "9008"))

        val locked = page.selectFirst("[data-offer-locked-match]")!!
        assertEquals("Ce bien n'est pas accepté", locked.selectFirst(".alert__title")?.text())
        assertEquals("/mandates/204#matches-title", locked.selectFirst("a.btn")?.attr("href"))
        assertEquals("Retour au suivi des correspondances", locked.selectFirst("a.btn")?.text())
        assertNull(page.selectFirst("form[data-offer-form]"))
    }

    @Test
    fun `a listing no longer published is the locked view, returning to the Suivi des correspondances`() {
        doReturn(OfferFixtures.RENTAL.copy(status = ListingStatus.DRAFT)).whenever(listingClient).get(3012)

        val page = render(get("/mandates/204/offers/new").param("match", "9008"))

        val locked = page.selectFirst("[data-offer-locked-listing]")!!
        assertEquals("Ce bien n'est plus publié", locked.selectFirst(".alert__title")?.text())
        assertEquals("/mandates/204#matches-title", locked.selectFirst("a.btn")?.attr("href"))
        assertEquals("Retour au suivi des correspondances", locked.selectFirst("a.btn")?.text())
        assertNull(page.selectFirst("form[data-offer-form]"))
    }

    @Test
    fun `a refused create on an under-offer listing explains it, never the generic failure`() {
        doThrow(conflict(ErrorCode.LISTING_UNDER_OFFER)).whenever(offerClient).create(any())

        val page = render(form("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"))

        assertNotNull(page.selectFirst("[data-offer-locked-under-offer]"))
        assertNull(page.selectFirst("[data-offer-error]"))
    }

    @Test
    fun `the edit form is prefilled, keeps the property and hides the version`() {
        val page = render(get("/mandates/204/offers/8002/edit"))

        assertEquals("Modifier l'offre n° OFF-2026-000042 — Ndopify Partner Central", page.title())
        assertEquals("Modifier l'offre n° OFF-2026-000042", page.selectFirst("h1")?.text())
        assertEquals("4", page.selectFirst("input[name=version]")?.attr("value"))
        assertNull(page.selectFirst("[data-offer-reference]"))
        assertNull(page.selectFirst("[data-offer-fixed]"))
        assertNull(page.selectFirst("select#matchId"))
        assertEquals(MandateLabels.formatNumber(235_000), page.selectFirst("input#rent")?.attr("value"))
        assertTrue(page.selectFirst("input[name=documentIds][value=1]")!!.hasAttr("checked"))
        assertEquals("/mandates/204/offers/8002", page.selectFirst("form[data-offer-form]")?.attr("action"))
    }

    @Test
    fun `an offer already open on the match reads Offre deja faite`() {
        doThrow(conflict(ErrorCode.OFFER_ALREADY_EXISTS, 8002)).whenever(offerClient).create(any())

        val result = perform(
            form("rent" to "300 000", "advanceRent" to "0", "securityDeposit" to "0", "leaseTerm" to "12"),
        )
        val page = Jsoup.parse(result.response.contentAsString)

        assertEquals("Offre déjà faite", page.selectFirst("[data-offer-conflict] .alert__title")?.text())
        assertEquals("/offers/8002", page.selectFirst("[data-conflict-offer]")?.attr("href"))
        assertEquals(
            "Retour au suivi des correspondances",
            page.selectFirst("[data-offer-conflict] a.btn--outline")?.text(),
        )
    }

    @Test
    fun `a stale version keeps the answers and shows the changed message`() {
        doThrow(conflict(ErrorCode.OFFER_VERSION_CONFLICT)).whenever(offerClient).update(eq(8002L), any())
        doReturn(offer.copy(version = 5)).whenever(offerClient).get(8002)

        val result = perform(
            post("/mandates/204/offers/8002")
                .param("version", "4")
                .param("rent", "235 000")
                .param("advanceRent", "3")
                .param("securityDeposit", "2")
                .param("leaseTerm", "12")
                .param("comment", "Le client propose 235 000 FCFA par mois."),
        )
        val page = Jsoup.parse(result.response.contentAsString)

        assertEquals("offer/form", result.modelAndView?.viewName)
        assertEquals("Cette offre a changé", page.selectFirst("[data-offer-changed] .alert__title")?.text())
        assertTrue(
            plain(page.selectFirst("[data-offer-changed]"))!!
                .contains("Une autre modification a été enregistrée entre-temps."),
        )
        assertEquals("5", page.selectFirst("input[name=version]")?.attr("value"))
        assertEquals("235 000", page.selectFirst("input#rent")?.attr("value"))
        assertNull(page.selectFirst("[data-offer-fixed]"))
    }

    @Test
    fun `the amounts use the tenant's currency, never a hard-coded FCFA`() {
        doReturn(tenantEur).whenever(tenantContext).getTenant()

        val page = render(get("/mandates/204/offers/new").param("match", "9008"))

        assertEquals("EUR / mois", plain(page.selectFirst(".input-unit__suffix")))
        assertTrue(plain(page.selectFirst("#rent-ask"))!!.contains(norm(formatterEur.money(300_000) + " / mois")))
        assertFalse(page.text().contains("FCFA"))
        assertEquals("EUR", page.body().attr("data-currency"))
        assertEquals(",", page.body().attr("data-decimal-separator"))
    }

    // #918: the Listing Proposal card as the Offer flow's return origin

    @Test
    fun `AC4 - the form keeps the Listing Proposal card origin on its links, save and locked views`() {
        val back = "/mandates/203#proposal-2061-title"
        val query = "back=/mandates/203%23proposal-2061-title"

        val page = render(get("/mandates/204/offers/new").param("match", "9008").param("back", back))
        val link = page.selectFirst("[data-back-link]")!!
        assertEquals("← Suivi des correspondances", link.text())
        assertEquals(back, link.attr("href"))
        assertEquals(back, page.selectFirst("input[name=back]")?.attr("value"))
        assertEquals(back, page.selectFirst("form[data-offer-form] .form__actions a.btn--outline")?.attr("href"))

        doThrow(conflict(ErrorCode.OFFER_ALREADY_EXISTS, offerId = 8002L)).whenever(offerClient).create(any())
        val conflictPage = render(
            form(
                "rent" to "235 000",
                "advanceRent" to "3",
                "securityDeposit" to "2",
                "leaseTerm" to "12",
                "back" to back,
            ),
        )
        assertEquals("/offers/8002?$query", conflictPage.selectFirst("[data-conflict-offer]")?.attr("href"))

        doReturn(match.copy(status = MatchStatus.PROPOSED)).whenever(matchClient).get(9008)
        val locked = render(get("/mandates/204/offers/new").param("match", "9008").param("back", back))
        assertEquals(back, locked.selectFirst("[data-back-link]")?.attr("href"))
    }

    @Test
    fun `AC4 - a foreign origin is ignored on the form and the save carries none`() {
        val page = render(
            get("/mandates/204/offers/new").param("match", "9008").param("back", "https://evil.example/x"),
        )

        assertEquals("/mandates/204#matches-title", page.selectFirst("[data-back-link]")?.attr("href"))
        assertEquals("← Suivi des correspondances", page.selectFirst("[data-back-link]")?.text())
        assertNull(page.selectFirst("input[name=back]"))
    }

    @Test
    fun `AC4 - the edit form keeps the origin on Annuler and the hidden save field`() {
        val back = "/mandates/203#proposal-2061-title"
        val page = render(get("/mandates/204/offers/8002/edit").param("back", back))

        assertEquals(back, page.selectFirst("input[name=back]")?.attr("value"))
        assertEquals(
            "/offers/8002?back=/mandates/203%23proposal-2061-title",
            page.selectFirst("form[data-offer-form] .form__actions a.btn--outline")?.attr("href"),
        )
    }

    @Test
    fun `the rental form is a script fixture`() {
        val page = render(get("/mandates/204/offers/new").param("match", "9008"))

        ScriptFixtures.write("offer-form", page)
        assertNotNull(page.selectFirst("script[src=/assets/dist/app.min.js]"))
    }

    private fun document(id: Long, type: DocumentType, status: DocumentStatus, title: String) = MandateDocument(
        id = id,
        mandateId = 204,
        type = type,
        title = title,
        status = status,
        fields = listOf(DocumentField("netSalary", "450000"), DocumentField("currency", "XAF")),
    )
}
