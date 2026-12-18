package com.wutsi.ndopify.web.ui.agent

import com.wutsi.ndopify.refdata.dto.Tenant
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.springframework.stereotype.Controller
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Renders `templates/agent.html` with a real Thymeleaf engine. */
class AgentTemplateTest {
    /** Stands for [AgentController]: puts the given attributes in the model and renders `agent`. */
    @Controller
    class FakeController {
        var attributes: Map<String, Any?> = emptyMap()

        @GetMapping("/agent")
        fun page(model: Model): String {
            attributes.forEach { (key, value) -> model.addAttribute(key, value) }
            return AgentController.VIEW
        }
    }

    private val controller = FakeController()
    private val mvc: MockMvc = MockMvcBuilders
        .standaloneSetup(controller)
        .setViewResolvers(
            ThymeleafViewResolver().apply {
                templateEngine = SpringTemplateEngine().apply {
                    setTemplateResolver(
                        ClassLoaderTemplateResolver().apply {
                            prefix = "templates/"
                            suffix = ".html"
                            characterEncoding = "UTF-8"
                        },
                    )
                }
                characterEncoding = "UTF-8"
            },
        )
        .build()

    private val tenant = Tenant(
        id = 1,
        name = "Ndopify Cameroun",
        logoUrl = "https://cdn.ndopify.cm/logo.png",
        iconUrl = "https://cdn.ndopify.cm/icon.png",
        partnerCentralUrl = "https://partner.ndopify.cm",
        publicPortalUrl = "https://www.ndopify.cm",
    )

    private fun render(vararg attributes: Pair<String, Any?>): Document {
        controller.attributes = mapOf(*attributes)
        return Jsoup.parse(mvc.perform(get("/agent")).andReturn().response.contentAsString)
    }

    @Test
    fun `tenant logo and icon`() {
        val page = render("tenant" to tenant, "joinUrl" to "https://partner.ndopify.cm/join")

        assertEquals("https://cdn.ndopify.cm/logo.png", page.selectFirst("header img")?.attr("src"))
        assertEquals("Ndopify Cameroun", page.selectFirst("header img")?.attr("alt"))
        assertEquals("https://cdn.ndopify.cm/icon.png", page.selectFirst("footer img")?.attr("src"))
        assertEquals("https://cdn.ndopify.cm/icon.png", page.selectFirst("link[rel=icon]")?.attr("href"))
        assertEquals("https://cdn.ndopify.cm/icon.png", page.selectFirst("link[rel=apple-touch-icon]")?.attr("href"))
        assertEquals("https://cdn.ndopify.cm/logo.png", page.selectFirst("meta[property=og:image]")?.attr("content"))
        assertEquals("https://www.ndopify.cm/agent", page.selectFirst("link[rel=canonical]")?.attr("href"))
        // Thymeleaf's JavaScript inlining escapes "/" as "\/", which is still the same JSON string
        val ld = page.selectFirst("script[type=application/ld+json]")!!.data().replace("\\/", "/")
        assertTrue(ld.contains("\"logo\": \"https://cdn.ndopify.cm/logo.png\""))
        assertTrue(ld.contains("\"name\": \"Ndopify Cameroun\""))
    }

    @Test
    fun `Ndopify's logo and icon when the tenant has none`() {
        val page = render("tenant" to tenant.copy(logoUrl = null, iconUrl = ""))

        assertEquals("/assets/images/logo.png", page.selectFirst("header img")?.attr("src"))
        assertEquals("/assets/images/icon.png", page.selectFirst("footer img")?.attr("src"))
        assertEquals("/assets/images/icon.png", page.selectFirst("link[rel=icon]")?.attr("href"))
    }

    @Test
    fun `every call to action opens join, and only two are primary`() {
        val page = render("tenant" to tenant, "joinUrl" to "https://partner.ndopify.cm/join")

        val ctas = page.select(".cta-row a")
        assertEquals(4, ctas.size)
        assertTrue(ctas.all { it.attr("href") == "https://partner.ndopify.cm/join" })
        // One primary above the fold and one at the end; the two in between are secondary, each on the variant
        // that reads on its band — outline on the pale-blue one, filled on the white one (DESIGN.md).
        assertEquals(
            listOf("btn btn-primary", "btn btn-outline", "btn btn-secondary", "btn btn-primary"),
            ctas.map { it.attr("class") },
        )
    }

    @Test
    fun `the proof row states the three promises made to an agent`() {
        val page = render("tenant" to tenant, "joinUrl" to "https://partner.ndopify.cm/join")

        assertEquals(
            listOf("Sans démarchage", "1 h", "Vos quartiers"),
            page.select(".proof-stats strong").map { it.text() },
        )
        assertEquals(
            listOf("les mandats viennent à vous", "pour accepter ou refuser un mandat", "vous choisissez où vous travaillez"),
            page.select(".proof-stats li").map { it.ownText() },
        )
    }

    @Test
    fun `the section keeps four cards, and the chain runs to the closing`() {
        val page = render("tenant" to tenant, "joinUrl" to "https://partner.ndopify.cm/join")

        assertEquals(4, page.select(".card-grid > li.card").size)
        assertEquals(5, page.select("ol.steps--chain > li").size)
        assertEquals("Vous fermez la transaction", page.select("ol.steps--chain > li h3").last()?.text())
    }

    @Test
    fun `no call to action without join URL`() {
        val page = render("tenant" to tenant)

        assertTrue(page.select(".cta-row").isEmpty())
    }

    @Test
    fun `no pre-MVP promise`() {
        val text = render("tenant" to tenant, "joinUrl" to "https://partner.ndopify.cm/join").text()

        listOf("NIU", "indemnité", "sous 24 h", "anti-sautage").forEach {
            assertFalse(text.contains(it), it)
        }
        assertTrue(text.contains("Rejoindre le réseau"))
    }

    @Test
    fun `no link to the prototype`() {
        val page = render("tenant" to tenant, "joinUrl" to "https://partner.ndopify.cm/join")

        assertTrue(page.select("[href$=.html], [src$=.html]").isEmpty())
    }

    @Test
    fun `AC6 - the marketing bands are band blocks with no section band classes`() {
        val page = render("tenant" to tenant, "joinUrl" to "https://partner.ndopify.cm/join")
        assertTrue(page.selectFirst("main .band") != null)
        assertTrue(page.selectFirst("main .band--secondary") != null)
        assertTrue(page.selectFirst(".band__head") != null)
        assertTrue(page.select(".section--default, .section--secondary, .section__head").isEmpty())
    }
}
