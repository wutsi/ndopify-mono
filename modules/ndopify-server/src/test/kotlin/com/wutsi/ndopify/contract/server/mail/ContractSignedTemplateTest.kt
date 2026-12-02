package com.wutsi.ndopify.contract.server.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import dev.jcputney.mjml.MjmlRenderer
import org.jsoup.Jsoup
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Renders the template, which [ContractSignedMailetTest] doesn't (its resolver is a mock). */
class ContractSignedTemplateTest {
    private val resolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    private val context = mapOf(
        "tenant_name" to "Ndopify",
        "recipient_name" to "Ray Sponsible",
        "contract_type" to "Contrat de bail",
        "contract_number" to "MNDT-2026-000001",
        "signed_at" to "18/10/2026",
        "valid_from" to "18/10/2026",
        "valid_until" to "18/10/2027",
        "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
        "agent_full_name" to "Kim Possible",
        "agent_whatsapp" to "+237 6 99 00 00 01",
        "agent_whatsapp_url" to "https://wa.me/237699000001",
        "agent_whatsapp_reply_url" to "https://wa.me/237699000001?text=Bonjour",
        "agent_customer_email" to true,
    )

    @Test
    fun `the signed contract is attached, never linked`() {
        val html = resolver.resolve("/mail/contract/signed.mjml", context - "agent_full_name" - "agent_whatsapp" -
            "agent_whatsapp_url" - "agent_whatsapp_reply_url" - "agent_customer_email")
        val text = Jsoup.parse(html).text()

        assertTrue(text.contains("est signé"))
        assertTrue(text.contains("pièce jointe"))
        assertTrue(text.contains("Signé le 18/10/2026"))
        assertTrue(text.contains("Valable du 18/10/2026 au 18/10/2027"))
        assertFalse(text.contains("Télécharger"))
        assertFalse(text.contains("https://s.com"))
    }

    @Test
    fun `the platform copy keeps the tenant logo and voice`() {
        val html = resolver.resolve("/mail/contract/signed.mjml", context - "agent_full_name" - "agent_whatsapp" -
            "agent_whatsapp_url" - "agent_whatsapp_reply_url" - "agent_customer_email")
        val text = Jsoup.parse(html).text()

        assertTrue(html.contains("alt=\"Logo\""))
        assertTrue(text.contains("Cordialement, L'équipe Ndopify"))
        assertFalse(text.contains("Kim Possible"))
        assertFalse(html.contains("Me répondre sur WhatsApp"))
    }

    @Test
    fun `the customer copy carries the agent voice and the reply`() {
        val html = resolver.resolve("/mail/contract/signed.mjml", context)
        val text = Jsoup.parse(html).text()

        assertTrue(text.contains("Je vous confirme que votre Contrat de bail"))
        assertTrue(html.contains("Me répondre sur WhatsApp"))
        assertTrue(html.contains("Envoyé via Ndopify"))
        assertFalse(html.contains("alt=\"Logo\""))
    }

    @Test
    fun `a contract without dates still renders`() {
        val text = Jsoup.parse(
            resolver.resolve("/mail/contract/signed.mjml", context - "signed_at" - "valid_from" - "valid_until"),
        ).text()

        assertTrue(text.contains("est signé"))
        assertFalse(text.contains("Signé le"))
        assertFalse(text.contains("Valable du"))
    }

    @Test
    fun `the preview names the contract`() {
        val doc = Jsoup.parse(resolver.resolve("/mail/contract/signed.mjml", context))
        val preview = assertNotNull(doc.selectFirst("div[style*='display: none']"))

        kotlin.test.assertEquals("Votre contrat MNDT-2026-000001 signé", preview.text())
    }
}
