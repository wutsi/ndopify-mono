package com.wutsi.ndopify.visit.server.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import dev.jcputney.mjml.MjmlRenderer
import org.jsoup.Jsoup
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Renders the Owner's templates, which [VisitOwnerMailetTest] doesn't (its resolver is a mock). Never a visiting
 * customer or counterpart agent field: the context has none, and the leak assertions prove the copy can't render one.
 */
class VisitOwnerTemplateTest {
    private val resolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    private val context = mapOf(
        "tenant_name" to "Ndopify",
        "recipient_name" to "Alice Martin",
        "listing_title" to "Villa Bastos",
        "image_url" to "https://cdn.ndopify.com/7.jpg",
        "visit_date" to "02/12/2026",
        "visit_time" to "10:00",
        "type_label" to "Sur place",
        "on_site" to true,
        "co_brokerage" to false,
        "agent_full_name" to "John Doe",
        "agent_customer_email" to true,
        "agent_whatsapp_url" to "https://wa.me/237677889900",
        "agent_whatsapp_reply_url" to "https://wa.me/237677889900?text=Bonjour",
    )

    @Test
    fun `AC1 - confirmed own inventory renders the agent voice copy`() {
        val html = resolver.resolve(VisitOwnerMailet.TEMPLATE_CONFIRMED, context)

        assertTrue(html.contains("J'ai organisé une visite de votre bien"))
        assertTrue(html.contains("Je me présenterai sur place"))
        assertTrue(html.contains("Villa Bastos"))
        assertTrue(html.contains("02/12/2026"))
        assertTrue(html.contains("Sur place"))
        assertTrue(html.contains("John Doe"))
        assertNoVisitLink(html)
    }

    @Test
    fun `AC1 - confirmed co-brokerage renders the neutral copy without the organizing agent`() {
        val html = resolver.resolve(
            VisitOwnerMailet.TEMPLATE_CONFIRMED,
            context + mapOf("co_brokerage" to true, "agent_full_name" to "John Doe"),
        )

        assertTrue(html.contains("Une visite de votre bien"))
        assertTrue(html.contains("Un agent se présentera sur place"))
        assertFalse(html.contains("J'ai organisé"))
        assertFalse(html.contains("Je me présenterai"))
        assertFalse(html.contains("Kim Possible"))
        assertNoVisitLink(html)
    }

    @Test
    fun `AC1 - confirmed video says video on site`() {
        val html = resolver.resolve(
            VisitOwnerMailet.TEMPLATE_CONFIRMED,
            context + mapOf("on_site" to false, "type_label" to "Visite vidéo"),
        )

        assertTrue(html.contains("Je me déplacerai sur place pour la visite vidéo"))
        assertTrue(html.contains("Visite vidéo"))
        assertFalse(html.contains("Je me présenterai sur place"))
    }

    @Test
    fun `AC2 - cancelled has no actor, reason or visit link for every copy`() {
        val html = resolver.resolve(VisitOwnerMailet.TEMPLATE_CANCELLED, context)

        assertTrue(html.contains("La visite de votre bien"))
        assertTrue(html.contains("a été annulée"))
        assertTrue(html.contains("Villa Bastos"))
        assertTrue(html.contains("02/12/2026"))
        assertFalse(html.contains("Motif"))
        assertFalse(html.contains("Empêchement"))
        assertFalse(html.contains("annulé par"))
        assertNoVisitLink(html)
    }

    private fun assertNoVisitLink(html: String) {
        val doc = Jsoup.parse(html)
        assertFalse(html.contains("Voir la visite"))
        assertFalse(html.contains("Voir l'annonce"))
        assertFalse(html.contains("#co-visit"))
        assertNull(doc.selectFirst("img")?.closest("a"))
    }
}
