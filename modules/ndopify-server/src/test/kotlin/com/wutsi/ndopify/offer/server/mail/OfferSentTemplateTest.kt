package com.wutsi.ndopify.offer.server.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import dev.jcputney.mjml.MjmlRenderer
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Renders the buyer's offer e-mail, which [OfferSentMailetTest] doesn't (its resolver is a mock). */
class OfferSentTemplateTest {
    private val resolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    private val offerUrl = "https://sign.ndopify.com/offers/5c4f3e2d-1b0a-4f9e-8d7c-6b5a4f3e2d1c"

    private val context = mapOf(
        "tenant_name" to "Ndopify",
        "recipient_name" to "Ray Sponsible",
        "listing_title" to "Synthetic apartment",
        "offer_number" to "OFF-2026-000100",
        "deadline" to "12/12/2026",
        "offer_url" to offerUrl,
        "link_url" to offerUrl,
        "agent_full_name" to "Kim Possible",
        "agent_whatsapp" to "+237 6 99 00 00 01",
        "agent_whatsapp_url" to "https://wa.me/237699000001",
        "agent_whatsapp_reply_url" to "https://wa.me/237699000001?text=Bonjour",
        "agent_customer_email" to true,
        "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
    )

    private fun render(context: Map<String, Any?> = this.context): Document =
        Jsoup.parse(resolver.resolve("/mail/offer/sent.mjml", context))

    @Test
    fun `the link is under the button as copyable text`() {
        val links = render().select("a[href='$offerUrl']")

        assertEquals(2, links.size, "the button and the fallback link")
        val button = assertNotNull(links.first(), "the button link is missing")
        val fallback = assertNotNull(links.last(), "the fallback link is missing")
        assertTrue(button.text().contains("Lire l'offre"), "the button comes first")
        assertEquals(offerUrl, fallback.text(), "the fallback shows the address itself")
        val note = assertNotNull(fallback.closest(".link-fallback"), "the fallback line is missing")
        assertTrue(note.text().contains("Copiez ce lien dans votre navigateur"))
    }

    @Test
    fun `the long address wraps`() {
        val fallback = assertNotNull(render().selectFirst("a.link-fallback-url"), "the fallback link is missing")

        assertTrue(
            fallback.attr("style").replace(" ", "").contains("word-break:break-all"),
            "the address cannot wrap",
        )
    }

    @Test
    fun `no url - no fallback`() {
        val doc = render(context - "offer_url" - "link_url")

        assertEquals(0, doc.select("a[href='$offerUrl']").size)
        assertTrue(doc.select("a.link-fallback-url").isEmpty())
        assertFalse(doc.text().contains("Copiez ce lien"))
    }
}
