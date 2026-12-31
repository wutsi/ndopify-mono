package com.wutsi.ndopify.offer.server.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import dev.jcputney.mjml.MjmlRenderer
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Renders the closure e-mail template, whose mailet test mocks the resolver (PRD-009 §6, story #941). */
class MandateClosureTemplateTest {
    private val resolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    private val base = mapOf(
        "tenant_name" to "Ndopify",
        "recipient_name" to "Paul Etame",
        "sender_email" to "no-reply@wutsi.com",
        "city" to "Douala",
        "mandate_url" to "https://partner.ndopify.com/mandates/304",
    )

    private val saleBuyer = base + mapOf(
        "mandate_id" to 304L,
        "search" to true,
        "sale" to true,
        "listing_title" to "Villa 5 chambres, Bonapriso, Douala",
        "price" to "500 000 000 FCFA",
        "closed_at" to "28/12/2026",
        "has_commission" to true,
        "commission_rate" to "5 %",
        "commission_amount" to "25 000 000 FCFA",
        "co_brokered" to true,
        "co_brokerage_rate" to "50 %",
        "share_label" to "Part de co-courtage reçue",
        "share_amount" to "12 500 000 FCFA",
        "net_amount" to "37 500 000 FCFA",
    )

    private fun render(context: Map<String, Any?>): Document = Jsoup.parse(resolver.resolve("/mail/mandate/closure.mjml", context))

    private fun style(element: Element): String = element.attr("style").replace(" ", "")

    @Test
    fun `AC3 - a co-brokered sale buyer's agent e-mail renders the prototype copy and the bold primary values`() {
        val doc = render(saleBuyer)
        val text = doc.text()

        assertTrue(text.contains("Bonjour Paul Etame,"))
        assertTrue(text.contains("Votre mandat de recherche n° 304 est clôturé."))
        assertTrue(text.contains("Bien : Villa 5 chambres, Bonapriso, Douala"))
        assertTrue(text.contains("Prix : 500 000 000 FCFA"))
        assertTrue(text.contains("Clôturé le : 28/12/2026"))
        assertTrue(text.contains("Commission : 5 % — 25 000 000 FCFA"))
        assertTrue(text.contains("Co-courtage : 50 %"))
        assertTrue(text.contains("Part de co-courtage reçue : 12 500 000 FCFA"))
        assertTrue(text.contains("Commission nette : 37 500 000 FCFA"))
        assertTrue(text.contains("Envoyé via Ndopify · no-reply@wutsi.com"))

        val link = assertNotNull(doc.selectFirst("a[href='https://partner.ndopify.com/mandates/304']"))
        assertTrue(link.text().contains("Voir le mandat"))

        val values = listOf("25 000 000 FCFA", "12 500 000 FCFA", "37 500 000 FCFA").map { value ->
            assertNotNull(doc.select("strong").firstOrNull { it.text().contains(value) }, "the value $value is missing")
        }
        values.forEach { strong ->
            assertTrue(style(strong).contains("color:#1d7edf"), "colour")
            assertTrue(style(strong).contains("font-size:20px"), "font size")
            assertTrue(style(strong).contains("line-height:1.4"), "line-height")
            assertTrue(style(strong).contains("font-weight:bold"), "bold")
        }
        assertTrue(doc.select("img").isEmpty(), "no logo")
        assertFalse(text.contains("frais de service"))
    }

    @Test
    fun `AC3 - a co-brokered rental listing e-mail renders Loyer, Durée du bail and the share due`() {
        val doc = render(
            saleBuyer + mapOf(
                "mandate_id" to 325L,
                "mandate_url" to "https://partner.ndopify.com/mandates/325",
                "search" to false,
                "sale" to false,
                "listing_title" to "Appartement 3 pièces, Bonapriso, Douala",
                "price" to "300 000 FCFA / mois",
                "lease_term" to "12 mois",
                "share_label" to "Part de co-courtage due",
                "share_amount" to "150 000 FCFA",
                "net_amount" to "150 000 FCFA",
            ),
        )
        val text = doc.text()

        assertTrue(text.contains("Votre mandat de mise en location n° 325 est clôturé."))
        assertTrue(text.contains("Loyer : 300 000 FCFA / mois"))
        assertTrue(text.contains("Durée du bail : 12 mois"))
        assertTrue(text.contains("Co-courtage : 50 %"))
        assertTrue(text.contains("Part de co-courtage due : 150 000 FCFA"))
        assertTrue(text.contains("Commission nette : 150 000 FCFA"))
        assertFalse(text.contains("Prix :"))
    }

    @Test
    fun `AC3 - a sale listing e-mail opens with the sale wording`() {
        val doc = render(
            saleBuyer + mapOf(
                "mandate_id" to 322L,
                "mandate_url" to "https://partner.ndopify.com/mandates/322",
                "search" to false,
                "sale" to true,
            ),
        )
        val text = doc.text()

        assertTrue(text.contains("Votre mandat de vente n° 322 est clôturé."))
        assertTrue(text.contains("Prix : 500 000 000 FCFA"))
        assertFalse(text.contains("Loyer"))
    }

    @Test
    fun `AC4 - a same-agent e-mail renders no co-brokered line`() {
        val doc = render(
            saleBuyer + mapOf(
                "commission_rate" to "5 %",
                "commission_amount" to "12 000 000 FCFA",
                "co_brokered" to false,
                "co_brokerage_rate" to null,
                "share_amount" to null,
                "net_amount" to null,
            ),
        )
        val text = doc.text()

        assertTrue(text.contains("Commission : 5 % — 12 000 000 FCFA"))
        assertFalse(text.contains("Co-courtage"))
        assertFalse(text.contains("Part de co-courtage"))
        assertFalse(text.contains("Commission nette"))
    }

    @Test
    fun `AC4 - a no-rate co-brokered e-mail renders the percentage then the no-rate line`() {
        val doc = render(
            saleBuyer + mapOf(
                "mandate_id" to 326L,
                "mandate_url" to "https://partner.ndopify.com/mandates/326",
                "has_commission" to false,
                "commission_rate" to null,
                "commission_amount" to null,
                "co_brokered" to true,
                "co_brokerage_rate" to "50 %",
                "share_amount" to null,
                "net_amount" to null,
            ),
        )
        val text = doc.text()

        assertTrue(text.contains("Co-courtage : 50 %"))
        assertTrue(text.contains("Aucune commission n'est stipulée sur ce mandat."))
        assertFalse(text.contains("Commission :"))
        assertFalse(text.contains("Commission nette"))
        assertFalse(text.contains("Part de co-courtage"))
    }

    @Test
    fun `the preview names the city only`() {
        val preview = assertNotNull(render(saleBuyer).selectFirst("div[style*='display: none']"))

        assertEquals("Votre mandat à Douala est clôturé.", preview.text())
    }
}
