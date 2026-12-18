package com.wutsi.ndopify.web.ui.home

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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Renders `templates/index.html` (the goal picker) with a real Thymeleaf engine. */
class IndexTemplateTest {
    /** Stands for [HomeController]: puts the given attributes in the model and renders `index`. */
    @Controller
    class FakeController {
        var attributes: Map<String, Any?> = emptyMap()

        @GetMapping("/")
        fun page(model: Model): String {
            attributes.forEach { (key, value) -> model.addAttribute(key, value) }
            return HomeController.VIEW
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
        return Jsoup.parse(mvc.perform(get("/")).andReturn().response.contentAsString)
    }

    @Test
    fun `the goal picker asks what the visitor's project is`() {
        val page = render("tenant" to tenant)

        assertEquals("Quel est votre projet immobilier ?", page.selectFirst("h1")!!.text())
        assertEquals(
            listOf("/louer", "/acheter", "/owner", "/owner/sell"),
            page.select("a.goal-card").map { it.attr("href") },
        )
        assertEquals(
            listOf("Je cherche un bien", "J'ai un bien"),
            page.select(".goal-group h2").map { it.text() },
        )
        assertEquals(
            listOf("Louer", "Acheter", "Mettre en location", "Vendre"),
            page.select(".goal-card__title").map { it.text() },
        )
        // Nothing to browse: the cards are the only way in
        assertTrue(page.select("article, [data-listing]").isEmpty())
    }

    @Test
    fun `the shell nav links to the four landing pages`() {
        val page = render("tenant" to tenant)

        assertEquals(
            listOf("Louer", "Acheter", "Propriétaires", "Agents"),
            page.select(".site-nav__list a").map { it.text() },
        )
        assertEquals(
            listOf("/louer", "/acheter", "/owner", "/agent"),
            page.select(".site-nav__list a").map { it.attr("href") },
        )
        assertTrue(page.select(".site-nav__list a[aria-current=page]").isEmpty())
        assertEquals(
            listOf("/louer", "/acheter", "/owner", "/agent"),
            page.select(".site-footer nav a").map { it.attr("href") },
        )
    }

    @Test
    fun `tenant logo and icon`() {
        val page = render("tenant" to tenant)

        assertEquals("https://cdn.ndopify.cm/logo.png", page.selectFirst("header img")?.attr("src"))
        assertEquals("Ndopify Cameroun", page.selectFirst("header img")?.attr("alt"))
        assertEquals("https://cdn.ndopify.cm/icon.png", page.selectFirst("footer img")?.attr("src"))
        assertEquals("https://cdn.ndopify.cm/icon.png", page.selectFirst("link[rel=icon]")?.attr("href"))
        assertEquals("https://cdn.ndopify.cm/icon.png", page.selectFirst("link[rel=apple-touch-icon]")?.attr("href"))
        assertEquals("https://cdn.ndopify.cm/logo.png", page.selectFirst("meta[property=og:image]")?.attr("content"))
        assertEquals("https://www.ndopify.cm", page.selectFirst("link[rel=canonical]")?.attr("href"))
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
    fun `no pre-MVP promise`() {
        val text = render("tenant" to tenant).text()

        listOf("Pass Visite", "sous 24 h", "visites sont-elles payantes", "vidéos", "GPS").forEach {
            assertFalse(text.contains(it), it)
        }
        assertTrue(text.contains("Des agents vérifiés, à votre service."))
    }

    @Test
    fun `the apple icon follows the tenant's icons`() {
        val withTouch = render("tenant" to tenant.copy(appleTouchIconUrl = "https://cdn.ndopify.cm/apple-touch-icon.png"))
        assertEquals(
            "https://cdn.ndopify.cm/apple-touch-icon.png",
            withTouch.selectFirst("link[rel=apple-touch-icon]")?.attr("href"),
        )
        assertEquals("Ndopify Cameroun", withTouch.selectFirst("meta[name=apple-mobile-web-app-title]")?.attr("content"))
        assertEquals("/manifest.json", withTouch.selectFirst("link[rel=manifest]")?.attr("href"))

        val iconOnly = render("tenant" to tenant.copy(appleTouchIconUrl = null))
        assertEquals("https://cdn.ndopify.cm/icon.png", iconOnly.selectFirst("link[rel=apple-touch-icon]")?.attr("href"))

        val none = render("tenant" to tenant.copy(name = "", iconUrl = null, appleTouchIconUrl = null))
        assertEquals("/assets/images/apple-touch-icon.png", none.selectFirst("link[rel=apple-touch-icon]")?.attr("href"))
        assertEquals("Ndopify", none.selectFirst("meta[name=apple-mobile-web-app-title]")?.attr("content"))
    }

    @Test
    fun `the head loads the one bundle`() {
        val page = render("tenant" to tenant)

        assertEquals("/assets/dist/app.min.css", page.selectFirst("link[rel=stylesheet]")?.attr("href"))
        assertEquals(1, page.select("link[rel=stylesheet]").size)
        val script = page.selectFirst("script[src=/assets/dist/app.min.js]")
        assertNotNull(script)
        assertTrue(script.hasAttr("defer"))
        assertEquals(1, page.select("script[src^=/assets/]").size)
    }

    @Test
    fun `no link to the prototype`() {
        val page = render("tenant" to tenant)

        assertTrue(page.select("[href$=.html], [src$=.html]").isEmpty())
    }

    @Test
    fun `AC6 - the marketing bands are band blocks with no section band classes`() {
        val page = render("tenant" to tenant)
        assertTrue(page.selectFirst("main .band") != null)
        assertTrue(page.selectFirst("main .band--secondary") != null)
        assertTrue(page.selectFirst(".band__head") != null)
        assertTrue(page.select(".section--default, .section--secondary, .section__head").isEmpty())
    }
}
