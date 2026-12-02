package com.wutsi.ndopify.npc.ui.mandate

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.npc.client.ndopify.NdContractClient
import com.wutsi.ndopify.npc.client.ndopify.NdCustomerClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.ScriptFixtures
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.CONTRACT
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.CUSTOMER
import com.wutsi.ndopify.npc.ui.mandate.MandateViewsTest.Companion.PENDING
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.web.core.service.TenantContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/mandate/contract.html` through [MandateContractController] with a real Thymeleaf engine. */
class MandateContractTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val contractClient = mock<NdContractClient>()
    private val customerClient = mock<NdCustomerClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(MANDATE).whenever(mandateClient).get(201)
        doReturn(CUSTOMER).whenever(customerClient).get(CUSTOMER.id!!)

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
                MandateContractController(
                    currentAgent,
                    mandateClient,
                    contractClient,
                    customerClient,
                    locationClient,
                    tenantContext,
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

    private fun render(url: String): Document = render(get(url))

    private fun text(element: org.jsoup.nodes.Element?): String? = element?.text()?.replace('\u00a0', ' ')

    private fun withContract() {
        doReturn(PENDING).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(durationMonths = 3, visitFee = Money(5000, "XAF"))).whenever(contractClient).get("c-201")
    }

    @Test
    fun `the page loads the mandate script`() {
        withContract()

        val page = render("/mandates/201/contract")

        assertNotNull(page.selectFirst("script[src=/assets/dist/app.min.js]"))
        assertEquals("mandate-contract", page.body().attr("data-page"))
    }

    @Test
    fun `the terms are pre-filled and the send says sent`() {
        val page = render("/mandates/201/contract")

        assertEquals("Envoyer le mandat au client", page.selectFirst("h1")?.text())
        assertEquals("Durée du mandat", page.selectFirst("label[for=contractDuration]")?.text())
        assertEquals("/mandates/201/contract", page.selectFirst("form[data-contract-form]")?.attr("action"))
        assertEquals(12, page.select("select[name=durationMonths] option").size)
        assertEquals("6", page.selectFirst("select[name=durationMonths] option[selected]")?.attr("value"))
        assertEquals("0", page.selectFirst("input[name=visitFee]")?.attr("value"))
        assertEquals("FCFA", page.select(".input-unit__suffix").last()?.text())
        assertEquals("Envoyer au client", page.selectFirst("button[data-contract-submit]")?.text())
        assertEquals("/mandates/201", page.selectFirst(".back-link a")?.attr("href"))
    }

    @Test
    fun `a sent mandate pre-fills its contract and says resend`() {
        withContract()

        val page = render("/mandates/201/contract")

        assertEquals("3", page.selectFirst("select[name=durationMonths] option[selected]")?.attr("value"))
        assertEquals("5000", page.selectFirst("input[name=visitFee]")?.attr("value"))
        assertEquals("Renvoyer", page.selectFirst("button[data-contract-submit]")?.text())
        assertTrue(text(page.selectFirst(".hint"))!!.contains("ray@gmail.com"))
        assertTrue(text(page.selectFirst(".hint"))!!.contains("7 jours"))
        assertTrue(text(page.selectFirst(".hint"))!!.contains("Ndopify ne perçoit aucun paiement."))
    }

    @Test
    fun `an API-set duration is offered as is`() {
        doReturn(PENDING).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(durationMonths = 24)).whenever(contractClient).get("c-201")

        val page = render("/mandates/201/contract")

        assertEquals("24", page.selectFirst("select[name=durationMonths] option[selected]")?.attr("value"))
        assertEquals(13, page.select("select[name=durationMonths] option").size)
    }

    @Test
    fun `a first send has no signature deadline yet`() {
        val page = render("/mandates/201/contract")

        assertTrue(text(page.selectFirst(".hint"))!!.contains("Ndopify ne perçoit aucun paiement."))
        assertTrue(!text(page.selectFirst(".hint"))!!.contains("jours"))
        assertNull(page.selectFirst("[data-duration-error]"))
    }

    @Test
    fun `the errors show under their fields`() {
        withContract()

        val page = render(post("/mandates/201/contract").param("durationMonths", "13").param("visitFee", "abc"))

        assertEquals("Choisissez une durée de 1 à 12 mois.", text(page.selectFirst("[data-duration-error]")))
        assertEquals(
            "Indiquez un montant en chiffres, ou 0 pour aucun frais de visite.",
            text(page.selectFirst("[data-visit-fee-error]")),
        )
        // The agent's answers are kept
        assertEquals("abc", page.selectFirst("input[name=visitFee]")?.attr("value"))
    }

    @Test
    fun `a sale asks for its commission`() {
        doReturn(MANDATE.copy(listingType = ListingType.SALE)).whenever(mandateClient).get(201)

        val page = render("/mandates/201/contract")

        val input = page.selectFirst("input[name=commissionRate]")!!
        assertEquals("5", input.attr("value"))
        assertTrue(input.hasAttr("required"))
        assertFalse(input.hasAttr("disabled"))
        assertEquals("Commission", page.selectFirst("label[for=commissionRate]")?.text())
        assertEquals("% du prix", text(page.selectFirst(".input-unit--percent .input-unit__suffix")))
        assertEquals(
            "Du prix de vente final, due seulement si la vente se conclut.",
            text(page.selectFirst("#commissionRate-hint")),
        )
    }

    @Test
    fun `a sale re-opens on its contract's rate`() {
        doReturn(PENDING.copy(listingType = ListingType.SALE)).whenever(mandateClient).get(201)
        doReturn(CONTRACT.copy(durationMonths = 6, commissionRate = 7.0)).whenever(contractClient).get("c-201")

        val page = render("/mandates/201/contract")

        assertEquals("7", page.selectFirst("input[name=commissionRate]")?.attr("value"))
    }

    @Test
    fun `a rental asks for its commission`() {
        doReturn(MANDATE.copy(listingType = ListingType.RENTAL)).whenever(mandateClient).get(201)

        val page = render("/mandates/201/contract")

        val input = page.selectFirst("input[name=commissionRate]")!!
        assertEquals("8,33", input.attr("value"))
        assertTrue(input.hasAttr("required"))
        assertFalse(input.hasAttr("disabled"))
        assertEquals("Commission", page.selectFirst("label[for=commissionRate]")?.text())
        assertEquals("% du loyer total", text(page.selectFirst(".input-unit--percent .input-unit__suffix")))
        assertEquals("Du loyer total sur la durée du bail signé.", text(page.selectFirst("#commissionRate-hint")))
    }

    @Test
    fun `a sale's commission error shows under its field`() {
        doReturn(MANDATE.copy(listingType = ListingType.SALE)).whenever(mandateClient).get(201)

        val page = render(
            post("/mandates/201/contract")
                .param("durationMonths", "6")
                .param("visitFee", "0")
                .param("commissionRate", "21"),
        )

        assertEquals(
            "Indiquez un pourcentage de 1 à 20, avec deux décimales au plus.",
            text(page.selectFirst("[data-commission-error]")),
        )
        assertEquals("21", page.selectFirst("input[name=commissionRate]")?.attr("value"))
    }

    @Test
    fun `a rental's commission error shows under its field`() {
        doReturn(MANDATE.copy(listingType = ListingType.RENTAL)).whenever(mandateClient).get(201)

        val page = render(
            post("/mandates/201/contract")
                .param("durationMonths", "6")
                .param("visitFee", "0")
                .param("commissionRate", "8,333"),
        )

        assertEquals(
            "Indiquez un pourcentage de 1 à 20, avec deux décimales au plus.",
            text(page.selectFirst("[data-commission-error]")),
        )
        assertEquals("8,333", page.selectFirst("input[name=commissionRate]")?.attr("value"))
    }

    @Test
    fun `a sale shows its commission in money`() {
        doReturn(MANDATE.copy(listingType = ListingType.SALE, price = Money(250_000_000, "XAF")))
            .whenever(mandateClient).get(201)

        val page = render("/mandates/201/contract")

        val estimate = page.selectFirst("[data-commission-estimate]")!!
        assertFalse(estimate.hasAttr("hidden"))
        assertEquals("250000000", estimate.attr("data-commission-base"))
        assertEquals("Soit environ 12,5M FCFA (sur 250M FCFA).", text(estimate))
        assertEquals("FCFA", page.body().attr("data-currency"))
        assertEquals(",", page.body().attr("data-decimal-separator"))
    }

    @Test
    fun `a rental's commission is on its rent over the lease term`() {
        doReturn(MANDATE.copy(listingType = ListingType.RENTAL, price = Money(120_000, "XAF"), leaseTerm = 12))
            .whenever(mandateClient).get(201)

        val page = render("/mandates/201/contract")

        assertEquals("Soit environ 120K FCFA (sur 1,44M FCFA).", text(page.selectFirst("[data-commission-estimate]")))
    }

    @Test
    fun `no commission in money without a base`() {
        doReturn(MANDATE.copy(listingType = ListingType.RENTAL, leaseTerm = null)).whenever(mandateClient).get(201)

        val page = render("/mandates/201/contract")

        assertNull(page.selectFirst("[data-commission-estimate]"))
    }

    @Test
    fun `an invalid rate hides the commission in money`() {
        doReturn(MANDATE.copy(listingType = ListingType.SALE, price = Money(250_000_000, "XAF")))
            .whenever(mandateClient).get(201)

        val page = render(
            post("/mandates/201/contract")
                .param("durationMonths", "6")
                .param("visitFee", "0")
                .param("commissionRate", "21"),
        )

        val estimate = page.selectFirst("[data-commission-estimate]")!!
        assertTrue(estimate.hasAttr("hidden"))
        assertEquals("250000000", estimate.attr("data-commission-base"))
    }

    @Test
    fun `the preview sits above the form`() {
        val html = mvc.perform(get("/mandates/201/contract")).andReturn().response.contentAsString
        val page = Jsoup.parse(html)

        val preview = page.selectFirst("section.contract-preview")!!
        assertEquals("Ce que le client signera", preview.selectFirst("h2#contract-preview-title")?.text())
        assertEquals("contract-preview-title", preview.attr("aria-labelledby"))
        assertEquals(
            "Maison · Douala — Bonapriso, Akwa · Ray Sponsible",
            text(preview.selectFirst(".contract-preview__identity")),
        )
        assertEquals(
            listOf("Loyer maximum", "Durée du bail", "Emménagement souhaité"),
            preview.select(".review__item .review__term").map { it.text() },
        )
        assertEquals("250 000 FCFA / mois", text(preview.selectFirst(".review__item .review__value")))
        assertTrue(html.indexOf("Ce que le client signera") in 0 until html.indexOf("data-contract-form"))
    }

    @Test
    fun `the preview links to the edit page`() {
        val link = render("/mandates/201/contract").selectFirst(".contract-preview a.review__edit")!!

        assertEquals("/mandates/201/edit", link.attr("href"))
        assertEquals("Modifier le mandat", link.text())
    }

    @Test
    fun `a PENDING_APPROVAL mandate warns that editing cancels the sent contract`() {
        withContract()

        val page = render("/mandates/201/contract")

        val warning = page.selectFirst(".contract-preview__warning#contract-preview-warning")!!
        assertEquals("Modifier le mandat annule le contrat envoyé : vous devrez le renvoyer.", text(warning))
        assertNotNull(warning.selectFirst("svg.icon"))
        assertEquals("contract-preview-warning", page.selectFirst(".contract-preview a.review__edit")?.attr("aria-describedby"))
        ScriptFixtures.write("mandate-contract-pending", page)
    }

    @Test
    fun `an ASSIGNED mandate has no warning`() {
        val page = render("/mandates/201/contract")

        assertNull(page.selectFirst(".contract-preview__warning"))
        assertFalse(page.selectFirst(".contract-preview a.review__edit")!!.hasAttr("aria-describedby"))
    }

    @Test
    fun `a rental without a lease term shows non précisée and its hint, and no commission estimate`() {
        doReturn(MANDATE.copy(listingType = ListingType.RENTAL, leaseTerm = null)).whenever(mandateClient).get(201)

        val page = render("/mandates/201/contract")

        val lease = page.select(".contract-preview .review__item").single { it.selectFirst("dt")?.text() == "Durée du bail" }
        assertEquals("non précisée", lease.selectFirst("dd")?.ownText()?.trim())
        assertEquals(
            "Sans durée du bail, la commission ne peut pas être estimée : modifiez le mandat pour l'indiquer.",
            text(lease.selectFirst("dd p.contract-preview__hint")),
        )
        assertNull(page.selectFirst("[data-commission-estimate]"))
    }

    @Test
    fun `a rental with a lease term shows it without a hint`() {
        doReturn(MANDATE.copy(listingType = ListingType.RENTAL, leaseTerm = 12)).whenever(mandateClient).get(201)

        val page = render("/mandates/201/contract")

        val lease = page.select(".contract-preview .review__item").single { it.selectFirst("dt")?.text() == "Durée du bail" }
        assertEquals("12\u00a0mois", lease.selectFirst("dd")?.wholeText()?.trim())
        assertNull(lease.selectFirst(".contract-preview__hint"))
    }

    @Test
    fun `a field error still renders below the preview`() {
        val html = mvc.perform(post("/mandates/201/contract").param("durationMonths", "13").param("visitFee", "0"))
            .andReturn().response.contentAsString

        assertTrue(html.indexOf("Ce que le client signera") in 0 until html.indexOf("data-duration-error"))
    }

    @Test
    fun `the sent flash is a status at the top of the page`() {
        withContract()

        val response = mvc.perform(
            get("/mandates/201/contract").flashAttr(MandateController.OUTCOME, MandateController.SENT),
        ).andReturn().response.contentAsString
        val page = Jsoup.parse(response)

        val flash = page.selectFirst("[data-contract-flash]")!!
        assertEquals("status", flash.attr("role"))
        assertTrue(flash.hasClass("alert--success"))
        assertEquals("Mandat envoyé à ray@gmail.com pour signature.", text(flash.selectFirst("p")))
        assertTrue(response.indexOf("data-contract-flash") in 0 until response.indexOf("Ce que le client signera"))
        assertEquals("Renvoyer", page.selectFirst("button[data-contract-submit]")?.text())
        ScriptFixtures.write("mandate-contract-sent", page)
    }

    @Test
    fun `an error flash is an alert`() {
        val page = render(get("/mandates/201/contract").flashAttr(MandateController.OUTCOME, MandateController.FAILED))

        val flash = page.selectFirst("[data-contract-flash]")!!
        assertEquals("alert", flash.attr("role"))
        assertTrue(flash.hasClass("alert--error"))
        assertEquals("Action impossible pour le moment. Réessayez dans quelques instants.", text(flash.selectFirst("p")))
    }

    @Test
    fun `no flash without an outcome`() {
        assertNull(render("/mandates/201/contract").selectFirst("[data-contract-flash]"))
    }

    @Test
    fun `the page is the fixture of the page-script test`() {
        doReturn(MANDATE.copy(listingType = ListingType.SALE, price = Money(250_000_000, "XAF")))
            .whenever(mandateClient).get(201)

        ScriptFixtures.write("mandate-contract", render("/mandates/201/contract"))
    }
}
