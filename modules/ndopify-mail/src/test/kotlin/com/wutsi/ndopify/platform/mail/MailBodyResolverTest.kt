package com.wutsi.ndopify.platform.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import dev.jcputney.mjml.MjmlRenderer
import org.junit.jupiter.api.assertThrows
import java.io.FileNotFoundException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MailBodyResolverTest {
    private val resolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull())
    )

    @Test
    fun resolve() {
        val html = resolver.resolve("/mail/test.mjml", mapOf("name" to "Ray Sponsible"))
        assertEquals(true, html.contains("Hello Ray Sponsible"))
    }

    @Test
    fun `not found`() {
        assertThrows<FileNotFoundException> {
            resolver.resolve("/mail/not_found.mjml", mapOf("name" to "Ray Sponsible"))
        }
    }

    @Test
    fun `AC6 - the shared resolver renders the confirmation e-mail with its styles, its link and its accents`() {
        val html = MailBodyResolver.create().resolve(
            "/mail/mandate/confirmation.mjml",
            mapOf(
                "tenant_name" to "Ndopify",
                "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
                "recipient_name" to "Ray Sponsible",
                "confirm_url" to "http://localhost:8082/confirm-mandate?token=abc",
                "ttl_hours" to 72,
            ),
        )

        assertTrue("href=\"http://localhost:8082/confirm-mandate?token=abc\"" in html)
        assertTrue("#1d7edf" in html, "The shared button style is missing")
        assertTrue("enregistr&eacute;e" in html, "Accents are escaped for old mail clients")
        assertFalse("{{" in html, "A value or a partial is not resolved")
    }
}
