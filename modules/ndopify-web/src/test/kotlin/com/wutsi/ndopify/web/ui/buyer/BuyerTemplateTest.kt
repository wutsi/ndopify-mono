package com.wutsi.ndopify.web.ui.buyer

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

/** Renders `templates/acheter.html` (the buyer landing page) with a real Thymeleaf engine. */
class BuyerTemplateTest {
    /** Stands for [BuyerController]: puts the given attributes in the model and renders `acheter`. */
    @Controller
    class FakeController {
        var attributes: Map<String, Any?> = emptyMap()

        @GetMapping("/acheter")
        fun page(model: Model): String {
            attributes.forEach { (key, value) -> model.addAttribute(key, value) }
            return BuyerController.VIEW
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

    private val findPropertyUrl = "https://partner.ndopify.cm/find-property?type=SALE"

    private fun render(vararg attributes: Pair<String, Any?>): Document {
        controller.attributes = mapOf(*attributes)
        return Jsoup.parse(mvc.perform(get("/acheter")).andReturn().response.contentAsString)
    }

    @Test
    fun `the page sells a verified agent to a buyer`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        assertEquals("Confiez votre projet d'achat à un agent vérifié", page.selectFirst("h1")?.text())
        assertEquals("Ndopify — Confiez votre projet d'achat à un agent vérifié", page.title())
        assertEquals(
            "Maison, appartement ou terrain : décrivez votre projet d'achat, un agent vérifié de votre secteur le " +
                "cherche pour vous, visite avec vous — sur place ou en vidéo — et vous met en relation avec le " +
                "propriétaire.",
            page.selectFirst("meta[name=description]")!!.attr("content"),
        )
        assertEquals("https://www.ndopify.cm/acheter", page.selectFirst("link[rel=canonical]")?.attr("href"))
        assertEquals("Acheter", page.selectFirst(".site-nav__list a[aria-current=page]")?.text())
        assertEquals(listOf("/louer", "/acheter"), page.select("nav.goal-switch a").map { it.attr("href") })
    }

    @Test
    fun `the proof row states the two verifications and the single agent`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        assertEquals(listOf("100 %", "100 %", "1 agent"), page.select(".proof-stats strong").map { it.text() })
        assertEquals(
            listOf("des agents vérifiés", "des propriétés vérifiées", "pour le mandat de recherche"),
            page.select(".proof-stats li").map { it.ownText() },
        )
    }

    @Test
    fun `every call to action opens the sale wizard`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

        val ctas = page.select("a.btn")
        assertEquals(4, ctas.size)
        assertTrue(ctas.all { it.text() == "Lancer ma recherche" })
        assertTrue(ctas.all { it.attr("href") == findPropertyUrl })
        assertTrue(ctas.all { it.attr("href").endsWith("/find-property?type=SALE") })
        // One primary above the fold and one at the end; the two in between are secondary (DESIGN.md).
        assertEquals(
            listOf("btn btn-primary", "btn btn-secondary", "btn btn-outline", "btn btn-primary"),
            ctas.map { it.attr("class") },
        )
    }

    @Test
    fun `the page promises only what holds`() {
        val text = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl).text()

        listOf(
            "un même agent traite les locations et les ventes",
            "chez le notaire",
            "pièce d'identité du propriétaire",
            "vérifie que le titre est à son nom",
            "ne consulte pas le registre foncier",
            "services des domaines",
        ).forEach { assertTrue(text.contains(it), it) }
        listOf(
            "affichés nulle part",
            "spécialiste",
            "off-market",
            "catalogue",
            "Ndopify vérifie l'agent, pas les documents du bien",
            // The platform does not handle the transaction: the page quotes no commission.
            "commission",
        ).forEach { assertFalse(text.contains(it), it) }
    }

    @Test
    fun `AC1 - the buyer page names the proprietaire`() {
        val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)
        val text = page.text()

        assertTrue(text.contains("Parler au propriétaire"))
        assertTrue(text.contains("avec le propriétaire ou son agent"))
        assertFalse(text.contains("vendeur"))
    }

    @Test
    fun `AC3 - the buyer page names le bien`() {
        val text = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl).text()

        assertTrue(text.contains("Des visites pour un bien déjà vendu"))
        assertFalse(text.contains("logement"))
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
