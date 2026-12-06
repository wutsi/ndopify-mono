package com.wutsi.ndopify.offer.server.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import dev.jcputney.mjml.MjmlRenderer
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The platform's e-mail of the final PDF: the answer in words, the document in attachment — no link, no figure. */
class OfferFinalTemplateTest {
    private val resolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    private fun render(context: Map<String, Any?>): String =
        resolver.resolve(OfferFinalMailet.TEMPLATE, base + context)

    private val base = mapOf<String, Any?>(
        "tenant_logo_url" to "https://cdn.example.com/logo.png",
        "tenant_name" to "Ndopify",
        "offer_number" to "OFF-2026-000042",
        "listing_title" to "Appartement meublé",
        "buyer" to false,
        "owner" to false,
        "approved" to false,
        "refused" to false,
        "relayed" to false,
    )

    @Test
    fun `the buyer's approved copy`() {
        val html = render(
            mapOf(
                "recipient_name" to "Sandrine Eboa",
                "buyer" to true,
                "approved" to true,
            ),
        )

        assertTrue(html.contains("Sandrine Eboa"))
        assertTrue(html.contains("a approuvé"))
        assertTrue(html.contains("OFF-2026-000042"))
        assertTrue(html.contains("document final"))
        assertTrue(html.contains("pièce jointe"))
        assertFalse(html.contains("Proprietaire Secret"))
        assertFalse(html.contains("owner@example.com"))
    }

    @Test
    fun `the owner's refused copy`() {
        val html = render(
            mapOf(
                "recipient_name" to "Proprietaire Secret",
                "owner" to true,
                "refused" to true,
            ),
        )

        assertTrue(html.contains("Proprietaire Secret"))
        assertTrue(html.contains("Vous avez refusé"))
        assertFalse(html.contains("Sandrine Eboa"))
        assertFalse(html.contains("buyer@example.com"))
    }

    @Test
    fun `the owner's relayed refusal`() {
        val html = render(
            mapOf(
                "recipient_name" to "Proprietaire Secret",
                "owner" to true,
                "refused" to true,
                "relayed" to true,
            ),
        )

        assertTrue(html.contains("Votre agent a déclaré le refus"))
        assertTrue(html.contains("pour votre compte"))
        assertFalse(html.contains("Kim Possible"))
    }

    @Test
    fun `no link and no figure`() {
        val html = render(
            mapOf(
                "recipient_name" to "Sandrine Eboa",
                "buyer" to true,
                "approved" to true,
            ),
        )

        // The tenant logo's src, MJML's XHTML namespace and its default font import are the only URLs:
        val withoutLogo = html.replace("https://cdn.example.com/logo.png", "")
            .replace("http://www.w3.org/1999/xhtml", "")
            .replace("https://fonts.googleapis.com/css?family=Ubuntu:300,400,500,700", "")
        assertFalse(withoutLogo.contains("http://") || withoutLogo.contains("https://"), "no link")
        assertFalse(html.contains("<a "), "no anchor")
        assertFalse(html.contains("235"), "no figure")
    }
}
