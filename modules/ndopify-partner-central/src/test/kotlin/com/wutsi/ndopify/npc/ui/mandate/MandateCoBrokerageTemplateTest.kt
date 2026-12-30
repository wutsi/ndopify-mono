package com.wutsi.ndopify.npc.ui.mandate

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.ScriptFixtures
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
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

/** Renders `templates/mandate/co-brokerage.html` through [MandateCoBrokerageController] with a real Thymeleaf engine. */
class MandateCoBrokerageTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val listingClient = mock<NdListingClient>()
    private val tenantContext = mock<TenantContext>()

    // The form only exists for a LISTING mandate (#525); MANDATE itself is a SEARCH one.
    private val listingMandate = MANDATE.copy(mandateType = MandateType.LISTING)
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(listingMandate).whenever(mandateClient).get(201)
        doReturn(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")))
            .whenever(mandateClient).coBrokerage(201)
        doReturn(TenantFixtures.TENANT).whenever(tenantContext).getTenant()
        doReturn(null).whenever(listingClient).findIdByMandate(any(), any())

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
            .standaloneSetup(MandateCoBrokerageController(currentAgent, mandateClient, ListingPublicationLookup(listingClient), tenantContext))
            .setControllerAdvice(SignedInAdvice())
            .setViewResolvers(viewResolver)
            .build()
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    private fun render(request: org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<*>): Document =
        Jsoup.parse(mvc.perform(request).andReturn().response.contentAsString)

    @Test
    fun `AC5 - the co-brokerage page's top back link reads Mandat`() {
        val page = render(get("/mandates/201/co-brokerage"))
        val back = page.selectFirst(".back-link a")!!
        assertEquals("/mandates/201", back.attr("href"))
        assertEquals("← Mandat", back.text())
    }

    @Test
    fun `the form shows one whole-share field, pre-filled, and posts without JavaScript`() {
        val page = render(get("/mandates/201/co-brokerage"))

        assertEquals("Modifier le co-courtage — Ndopify Partner Central", page.title())
        val form = page.selectFirst("form[data-co-brokerage-form]")!!
        assertEquals("/mandates/201/co-brokerage", form.attr("action"))
        val field = form.selectFirst("input[name=rate]")!!
        assertEquals("50", field.attr("value"))
        assertNotNull(page.selectFirst("label[for=${field.id()}]"))
        assertNull(page.selectFirst(".field__error"))
    }

    @Test
    fun `an invalid share shows one French error under the field and keeps the answer`() {
        val page = render(post("/mandates/201/co-brokerage").param("rate", "51"))

        assertEquals("51", page.selectFirst("input[name=rate]")?.attr("value"))
        assertEquals("true", page.selectFirst("input[name=rate]")?.attr("aria-invalid"))
        assertEquals("Indiquez un nombre entier de 0 à 50.", page.selectFirst(".field__error")?.text())
    }

    @Test
    fun `a rental's page words the location, a sale's the sale`() {
        doReturn(listingMandate.copy(listingType = ListingType.SALE))
            .whenever(mandateClient).get(201)

        val page = render(get("/mandates/201/co-brokerage"))

        assertEquals(
            "La part de votre commission que reçoit l'agent qui conclut la vente avec vous.",
            page.selectFirst(".page-intro p")?.text(),
        )
    }

    @Test
    fun `the page repeats the current offer and names the sale's basis`() {
        doReturn(listingMandate.copy(listingType = ListingType.SALE)).whenever(mandateClient).get(201)

        val page = render(get("/mandates/201/co-brokerage"))
        val panel = page.selectFirst("[data-co-brokerage-current]")!!

        assertEquals("Votre co-courtage actuel", panel.selectFirst(".co-brokerage-current__label")?.text())
        assertEquals(
            "50 % — 6,25M FCFA (sur 250M FCFA)",
            panel.selectFirst(".co-brokerage-current__value")?.text()?.replace('\u00A0', ' '),
        )
        assertEquals(
            "Votre part s'applique au prix final de la transaction.",
            panel.selectFirst(".co-brokerage-current__basis")?.text(),
        )
        assertTrue(page.selectFirst("[data-co-brokerage-preview]")!!.hasAttr("hidden"))
        assertEquals("FCFA", page.body().attr("data-currency"))
        assertEquals(",", page.body().attr("data-decimal-separator"))
    }

    @Test
    fun `a rental's page names the total rent over the rental's duration`() {
        val panel = render(get("/mandates/201/co-brokerage")).selectFirst("[data-co-brokerage-current]")!!

        assertEquals(
            "Votre part s'applique au total des loyers sur la durée de la location.",
            panel.selectFirst(".co-brokerage-current__basis")?.text(),
        )
    }

    @Test
    fun `AC3 - the current offer carries the rounded estimate and the unrounded base`() {
        doReturn(CoBrokerage(50, Money(123_000, "XAF"), Money(2_940_000, "XAF")))
            .whenever(mandateClient).coBrokerage(201)

        val panel = render(get("/mandates/201/co-brokerage")).selectFirst("[data-co-brokerage-current]")!!

        assertEquals(
            "50 % — 123K FCFA (sur 2,94M FCFA)",
            panel.selectFirst(".co-brokerage-current__value")?.text()?.replace('\u00A0', ' '),
        )
    }

    @Test
    fun `the rounding page is the fixture of the page-script test`() {
        doReturn(CoBrokerage(50, Money(123_000, "XAF"), Money(2_940_000, "XAF")))
            .whenever(mandateClient).coBrokerage(201)

        ScriptFixtures.write("mandate-co-brokerage-rounding", render(get("/mandates/201/co-brokerage")))
    }

    @Test
    fun `without an estimate the current offer reads the share alone`() {
        doReturn(CoBrokerage(50)).whenever(mandateClient).coBrokerage(201)

        val panel = render(get("/mandates/201/co-brokerage")).selectFirst("[data-co-brokerage-current]")!!

        assertEquals("50 %", panel.selectFirst(".co-brokerage-current__share")?.text())
        assertNull(panel.selectFirst("[data-current-amount]"))
        assertNull(panel.selectFirst("[data-current-base]"))
        assertFalse(panel.text().contains("0 FCFA"))
    }

    @Test
    fun `the page is the fixture of the page-script test`() {
        ScriptFixtures.write("mandate-co-brokerage", render(get("/mandates/201/co-brokerage")))
    }
}
