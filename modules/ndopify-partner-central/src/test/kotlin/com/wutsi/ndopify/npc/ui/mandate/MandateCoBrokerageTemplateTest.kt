package com.wutsi.ndopify.npc.ui.mandate

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.refdata.dto.Money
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

/** Renders `templates/mandate/co-brokerage.html` through [MandateCoBrokerageController] with a real Thymeleaf engine. */
class MandateCoBrokerageTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val mandateClient = mock<NdMandateClient>()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(MANDATE).whenever(mandateClient).get(201)
        doReturn(CoBrokerage(50, Money(6_250_000, "XAF"), Money(250_000_000, "XAF")))
            .whenever(mandateClient).coBrokerage(201)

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
            .standaloneSetup(MandateCoBrokerageController(currentAgent, mandateClient))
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
        doReturn(MANDATE.copy(listingType = com.wutsi.ndopify.listing.dto.ListingType.SALE))
            .whenever(mandateClient).get(201)

        val page = render(get("/mandates/201/co-brokerage"))

        assertEquals(
            "La part de votre commission que reçoit l'agent qui conclut la vente avec vous.",
            page.selectFirst(".page-intro p")?.text(),
        )
    }
}
