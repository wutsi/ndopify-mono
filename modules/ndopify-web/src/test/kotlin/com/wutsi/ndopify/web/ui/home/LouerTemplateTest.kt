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
import kotlin.test.assertTrue

/** Renders `templates/louer.html` (today's renter page, moved to `/louer`) with a real Thymeleaf engine. */
class LouerTemplateTest {
    /** Stands for [HomeController]: puts the given attributes in the model and renders `louer`. */
    @Controller
    class FakeController {
        var attributes: Map<String, Any?> = emptyMap()

        @GetMapping("/louer")
        fun page(model: Model): String {
            attributes.forEach { (key, value) -> model.addAttribute(key, value) }
            return HomeController.RENTER_VIEW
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

    private val findPropertyUrl = "https://partner.ndopify.cm/find-property?type=RENTAL"

    private fun render(vararg attributes: Pair<String, Any?>): Document {
        controller.attributes = mapOf(*attributes)
        return Jsoup.parse(mvc.perform(get("/louer")).andReturn().response.contentAsString)
    }

    @Test
    fun `the renter page keeps its rental wording`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        assertEquals("Confiez votre recherche d'un bien à un agent vérifié", page.selectFirst("h1")?.text())
        assertEquals(
            "Ndopify — Confiez votre recherche d'un bien à un agent vérifié",
            page.title(),
        )
        assertEquals("https://www.ndopify.cm/louer", page.selectFirst("link[rel=canonical]")?.attr("href"))
        val text = page.text()
        assertTrue(text.contains("recherche d'un bien"), text)
        assertTrue(text.contains("votre avis"), text)
        assertTrue(text.contains("Lancer ma recherche"))
    }

    @Test
    fun `AC3 - the renter page names le bien`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        assertEquals("Confiez votre recherche d'un bien à un agent vérifié", page.selectFirst("h1")?.text())
        assertEquals("Ndopify — Confiez votre recherche d'un bien à un agent vérifié", page.title())
        assertTrue(page.text().contains("pour un autre bien"))
        assertFalse(page.text().contains("logement"))
    }

    @Test
    fun `the page quotes no commission because the platform does not handle the transaction`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        val text = page.text().lowercase()
        assertFalse(text.contains("commission"), text)
        assertFalse(text.contains("1 mois"), text)
    }

    @Test
    fun `the page names what happens today before the solution`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        val headings = page.select("main h2").map { it.text() }
        val today = headings.indexOf("Ce qui se passe aujourd'hui")
        assertTrue(today >= 0, headings.toString())
        assertTrue(today < headings.indexOf("De votre demande à la signature du bail"), headings.toString())
        assertTrue(page.text().contains("Votre demande se perd entre deux messages"), page.text())
    }

    @Test
    fun `the chain runs to the closing of the mandate, through the three channels`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        val steps = page.select("ol.steps > li")
        assertEquals(5, steps.size)
        val titles = steps.map { it.selectFirst("h3")?.text() }
        assertEquals("Vous visitez, puis le mandat se ferme", titles.last())
        val text = page.text()
        listOf("annonce publique partageable", "autres agents", "propositions").forEach {
            assertTrue(text.contains(it), it)
        }
        assertTrue(text.contains("le mandat se ferme"), text)
    }

    @Test
    fun `the comparison table states today against Ndopify for each step`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        val table = page.selectFirst("table.compare")
        assertTrue(table != null)
        assertEquals(listOf("Aujourd'hui", "Avec Ndopify"), table!!.select("thead th").map { it.text() }.drop(1))
        assertEquals(5, table.select("tbody tr").size)
        assertTrue(table.select("tbody th[scope=row]").isNotEmpty())
        val first = table.select("tbody tr").first()!!
        assertEquals(
            listOf("Aujourd'hui", "Avec Ndopify"),
            first.select("td").map { it.attr("data-label") },
        )
    }

    @Test
    fun `the proof row states the two verifications and the single agent`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        assertEquals(
            listOf("100 %", "100 %", "1 agent"),
            page.select(".proof-stats strong").map { it.text() },
        )
        assertEquals(
            listOf("des agents vérifiés", "des propriétés vérifiées", "pour le mandat de recherche"),
            page.select(".proof-stats li").map { it.ownText() },
        )
    }

    @Test
    fun `the questions are the visitor's, not the mechanism's`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        val questions = page.select(".faq-trigger").map { it.text().removeSuffix("▾").trim() }
        assertEquals(
            listOf(
                "Est-ce que je vais recevoir vingt appels ?",
                "Comment Ndopify choisit-il l'agent qui prend ma recherche ?",
                "Faut-il installer une application ?",
                "Pourquoi signer un mandat de recherche ?",
                "Comment savoir si le bien existe vraiment ?",
                "Une proposition ne me convient pas : que se passe-t-il ?",
                "Comment se passe une visite ?",
            ),
            questions,
        )
        assertEquals(questions.size, page.select(".faq-panel").size)
        assertEquals(questions.size, page.select(".faq-panel[id]").map { it.id() }.distinct().size)
    }

    @Test
    fun `every call to action opens find-property, and only two are primary`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        val ctas = page.select("a.btn")
        assertEquals(4, ctas.size, ctas.size.toString())
        assertTrue(ctas.all { it.text() == "Lancer ma recherche" })
        assertTrue(ctas.all { it.attr("href") == findPropertyUrl })

        // One primary above the fold and one at the end; the two in between are secondary, on the variant that
        // reads on their band. No viewport shows two accent buttons (DESIGN.md: primary is for one call per screen).
        assertEquals(
            listOf("btn btn-primary", "btn btn-secondary", "btn btn-outline", "btn btn-primary"),
            ctas.map { it.attr("class") },
        )
        assertEquals(2, page.select("a.btn-primary").size)
    }

    @Test
    fun `the switch offers the buyer page`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        assertEquals(listOf("/louer", "/acheter"), page.select("nav.goal-switch a").map { it.attr("href") })
        assertEquals("Louer", page.selectFirst("nav.goal-switch a[aria-current=page]")?.text())
        assertEquals("Louer", page.selectFirst(".site-nav__list a[aria-current=page]")?.text())
    }

    @Test
    fun `no call to action without find-property URL`() {
        val page = render("tenant" to tenant)

        assertTrue(page.select(".cta-row").isEmpty())
        assertFalse(page.text().contains("Lancer ma recherche"))
    }

    @Test
    fun `no link to the prototype`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        assertTrue(page.select("[href$=.html], [src$=.html]").isEmpty())
    }

    @Test
    fun `AC6 - the marketing bands are band blocks with no section band classes`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)
        assertTrue(page.selectFirst("main .band") != null)
        assertTrue(page.selectFirst("main .band--secondary") != null)
        assertTrue(page.selectFirst(".band__head") != null)
        assertTrue(page.select(".section--default, .section--secondary, .section__head").isEmpty())
    }
}
