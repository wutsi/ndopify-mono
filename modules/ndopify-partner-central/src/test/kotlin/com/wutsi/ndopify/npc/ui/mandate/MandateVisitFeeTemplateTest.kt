package com.wutsi.ndopify.npc.ui.mandate

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.mandate.dto.MandateStatus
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Renders `templates/mandate/visit-fee.html` through [MandateVisitFeeController] with a real Thymeleaf engine. */
class MandateVisitFeeTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private val listingClient = mock<NdListingClient>()
    private val tenantContext = mock<TenantContext>()

    private val mandate = MANDATE.copy(
        status = MandateStatus.APPROVED,
        visitFee = Money(5000, "XAF"),
        version = 7,
    )
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(mandate).whenever(mandateClient).get(201)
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
            .standaloneSetup(
                MandateVisitFeeController(
                    currentAgent,
                    mandateClient,
                    ListingPublicationLookup(listingClient),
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

    private fun render(request: org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<*>): Document =
        Jsoup.parse(mvc.perform(request).andReturn().response.contentAsString)

    @Test
    fun `AC1 - the page shows the approved title, field, unit, hint and actions`() {
        val page = render(get("/mandates/201/visit-fee"))

        assertEquals("Modifier les frais de visite — Ndopify Partner Central", page.title())
        assertEquals("Modifier les frais de visite", page.selectFirst("h1")?.text())
        val back = page.selectFirst(".back-link a")!!
        assertEquals("/mandates/201", back.attr("href"))
        assertEquals("← Mandat", back.text())
        val form = page.selectFirst("form[data-visit-fee-form]")!!
        assertEquals("/mandates/201/visit-fee", form.attr("action"))
        assertEquals("7", form.selectFirst("input[name=version]")?.attr("value"))
        val field = form.selectFirst("input[name=visitFee]")!!
        assertEquals("5\u00A0000", field.attr("value"))
        assertEquals("numeric", field.attr("inputmode"))
        assertNotNull(page.selectFirst("label[for=${field.id()}]"))
        assertEquals("Frais de visite", page.selectFirst("label[for=visitFee]")?.text())
        assertEquals("FCFA", form.selectFirst(".input-unit__suffix")?.text())
        assertEquals("0 = aucun frais", form.selectFirst("#visitFee-hint")?.text())
        assertEquals("Annuler", form.selectFirst("a.btn--outline")?.text())
        assertEquals("/mandates/201", form.selectFirst("a.btn--outline")?.attr("href"))
        assertEquals("Enregistrer", form.selectFirst("button[data-visit-fee-submit]")?.text())
        assertNull(page.selectFirst(".hint"))
        ScriptFixtures.write("mandate-visit-fee", page)
    }

    @Test
    fun `AC5 - the error shows next to the field with aria-invalid`() {
        val page = render(post("/mandates/201/visit-fee").param("visitFee", "-500").param("version", "7"))

        val field = page.selectFirst("input[name=visitFee]")!!
        assertEquals("true", field.attr("aria-invalid"))
        assertEquals("-500", field.attr("value"))
        assertEquals("visitFee-hint visitFee-error", field.attr("aria-describedby"))
        val error = page.selectFirst("[data-visit-fee-error]")!!
        assertEquals(
            "Indiquez un montant en chiffres, ou 0 pour aucun frais de visite.",
            error.text(),
        )
        assertNotNull(error.selectFirst("svg.icon"))
        ScriptFixtures.write("mandate-visit-fee-error", page)
    }

    @Test
    fun `writes the invalid value fixtures the page-script test runs`() {
        val page = render(post("/mandates/201/visit-fee").param("visitFee", "abc").param("version", "7"))

        assertEquals("abc", page.selectFirst("input[name=visitFee]")?.attr("value"))
        ScriptFixtures.write("mandate-visit-fee-error-abc", page)
    }
}
