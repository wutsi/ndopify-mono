package com.wutsi.ndopify.match.server.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import dev.jcputney.mjml.MjmlRenderer
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Renders the template, which [MatchAutoProposedMailetTest] doesn't (its resolver is a mock). */
class MatchAutoProposedTemplateTest {
    private val resolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    private val context = mapOf(
        "tenant_name" to "Ndopify",
        "recipient_name" to "Kim Possible",
        "customer_name" to "Ray Sponsible",
        "listings" to listOf(
            mapOf("title" to "Apartment A", "price" to "150 000 FCFA / mois"),
            mapOf("title" to "Apartment B", "price" to "160 000 FCFA / mois"),
        ),
        "mandate_url" to "https://partner.ndopify.com/mandates/1",
    )

    @Test
    fun `the notice names the customer and every proposed property`() {
        val html = resolver.resolve(MatchAutoProposedMailet.TEMPLATE, context)

        assertTrue(html.contains("Ray Sponsible"))
        assertTrue(html.contains("Apartment A"))
        assertTrue(html.contains("150 000 FCFA / mois"))
        assertTrue(html.contains("Apartment B"))
        assertTrue(html.contains("160 000 FCFA / mois"))
        assertTrue(html.contains("Voir le mandat"))
        assertTrue(html.contains("https://partner.ndopify.com/mandates/1"))
    }

    @Test
    fun `no mandate link - no button`() {
        val html = resolver.resolve(MatchAutoProposedMailet.TEMPLATE, context - "mandate_url")

        assertFalse(html.contains("Voir le mandat"))
        assertFalse(html.contains("href=\"\""))
    }
}
