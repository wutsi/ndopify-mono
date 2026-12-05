package com.wutsi.ndopify.esignature.ui.verify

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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/verify-offer.html` with a real Thymeleaf engine. */
class VerifyOfferTemplateTest {
    @Controller
    class FakeController {
        var attributes: Map<String, Any?> = emptyMap()

        @GetMapping("/verify/offers/{id}/{hash}")
        fun page(model: Model): String {
            attributes.forEach { (key, value) -> model.addAttribute(key, value) }
            return VerifyOfferController.VIEW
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

    private val hash = "7d06aef8c977154cf1957c1fc783fddc9f9bc787642a9c2a1e28644acb2182dd"
    private val valid = VerifyOfferView(
        valid = true,
        offerNumber = "OFF-2026-000042",
        signerName = "Sandrine Eboa",
        signedAt = "10 décembre 2026 à 09:14",
        signatureHash = hash,
    )

    private fun render(view: VerifyOfferView): Document {
        controller.attributes = mapOf("view" to view)
        return Jsoup.parse(mvc.perform(get("/verify/offers/42/abc")).andReturn().response.contentAsString)
    }

    @Test
    fun valid() {
        val page = render(valid)

        assertEquals("Cette signature est valide.", page.selectFirst("#valid-title")?.text())
        assertEquals(
            listOf("Numéro de l'offre", "Signataire", "Date et heure de la signature", "Hash de la signature"),
            page.select("dl.review dt").map { it.text() },
        )
        assertEquals(
            listOf("OFF-2026-000042", "Sandrine Eboa", "10 décembre 2026 à 09:14", hash),
            page.select("dl.review dd").map { it.text() },
        )
        assertNull(page.selectFirst("#invalid-title"))
    }

    @Test
    fun `never the terms nor a link to the offer`() {
        val page = render(valid)

        assertTrue(page.select("main a").isEmpty())
        assertNull(page.selectFirst("a[download]"))
        listOf("Loyer", "Prix", "FCFA", "Commentaire", "Documents", "Conditions").forEach {
            assertFalse(page.select("main").text().contains(it), it)
        }
    }

    @Test
    fun invalid() {
        val page = render(VerifyOfferView(valid = false))

        assertEquals("Signature non valide", page.selectFirst("#invalid-title")?.text())
        assertNull(page.selectFirst("dl.review"))
        assertNull(page.selectFirst("#valid-title"))
    }

    @Test
    fun `no script, noindex, no referrer`() {
        listOf(valid, VerifyOfferView(valid = false)).forEach { view ->
            val page = render(view)

            assertTrue(page.select("script").isEmpty())
            assertEquals("noindex, nofollow", page.selectFirst("meta[name=robots]")?.attr("content"))
            assertEquals("no-referrer", page.selectFirst("meta[name=referrer]")?.attr("content"))
        }
    }
}
