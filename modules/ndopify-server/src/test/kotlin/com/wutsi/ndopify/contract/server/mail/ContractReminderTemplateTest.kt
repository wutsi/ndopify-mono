package com.wutsi.ndopify.contract.server.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import dev.jcputney.mjml.MjmlRenderer
import org.jsoup.Jsoup
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Renders the reminder templates, which [ContractReminderMailetTest] doesn't (its resolver is a mock). */
class ContractReminderTemplateTest {
    private val resolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    private val context = mapOf(
        "tenant_name" to "Ndopify",
        "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
        "recipient_name" to "Carine Mbarga",
        "contract_type" to "Mandat de recherche",
        "contract_number" to "MNDT-2026-000001",
        "duration" to "6 mois",
        "valid_until" to "28 mars 2027",
        "contract_url" to "https://sign.ndopify.com/contracts/cp-1",
        "agent_full_name" to "Kim Possible",
        "agent_whatsapp" to "+237 6 99 00 00 01",
        "agent_whatsapp_url" to "https://wa.me/237699000001",
        "agent_whatsapp_reply_url" to "https://wa.me/237699000001?text=Bonjour",
        "agent_customer_email" to true,
    )

    @Test
    fun `AC5 - the customer copy carries the end date, the renewal and the stop path`() {
        val html = resolver.resolve("/mail/contract/reminder_customer.mjml", context)
        val text = Jsoup.parse(html).text()

        assertTrue(text.contains("Votre Mandat de recherche n° MNDT-2026-000001 arrive à échéance le 28 mars 2027."))
        assertTrue(
            text.contains(
                "Il sera renouvelé automatiquement pour 6 mois, sauf si vous arrêtez le renouvellement avant cette date.",
            ),
        )
        assertTrue(
            text.contains(
                "Pour arrêter le renouvellement, ouvrez votre contrat avec le bouton ci-dessous, connectez-vous " +
                    "avec cette adresse e-mail, puis cliquez sur Arrêter le renouvellement.",
            ),
        )
        assertTrue(html.contains("href=\"https://sign.ndopify.com/contracts/cp-1\""))
        assertTrue(text.contains("Gérer mon contrat"))
        assertTrue(html.contains("Me répondre sur WhatsApp"))
        assertTrue(html.contains("Envoyé via Ndopify"))
        assertFalse(html.contains("alt=\"Logo\""), "the agent copy keeps the divider, never the tenant logo")
    }

    @Test
    fun `AC5 - the customer copy without an agent keeps the platform voice`() {
        val html = resolver.resolve(
            "/mail/contract/reminder_customer.mjml",
            context - "agent_full_name" - "agent_whatsapp" - "agent_whatsapp_url" - "agent_whatsapp_reply_url" -
                "agent_customer_email",
        )
        val text = Jsoup.parse(html).text()

        assertTrue(text.contains("Cordialement, L'équipe Ndopify"))
        assertTrue(html.contains("alt=\"Logo\""))
        assertFalse(html.contains("Me répondre sur WhatsApp"))
        assertTrue(text.contains("Gérer mon contrat"))
    }

    @Test
    fun `AC5 - the customer copy without a link shows no button`() {
        val html = resolver.resolve("/mail/contract/reminder_customer.mjml", context - "contract_url")

        assertFalse(html.contains("Gérer mon contrat"))
    }

    @Test
    fun `AC5 - the agent copy carries the customer, the renewal and the mandate stop path`() {
        val html = resolver.resolve(
            "/mail/contract/reminder_agent.mjml",
            mapOf(
                "tenant_name" to "Ndopify",
                "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
                "recipient_name" to "Serge Ngono",
                "customer_name" to "Ray Sponsible",
                "contract_type" to "Mandat de recherche",
                "contract_number" to "MNDT-2026-000001",
                "duration" to "6 mois",
                "valid_until" to "28 mars 2027",
                "mandate_url" to "https://app.ndopify.com/mandates/7#terms-title",
            ),
        )
        val text = Jsoup.parse(html).text()

        assertTrue(
            text.contains(
                "Le Mandat de recherche n° MNDT-2026-000001 de votre client Ray Sponsible arrive à échéance le " +
                    "28 mars 2027.",
            ),
        )
        assertTrue(
            text.contains(
                "Il sera renouvelé automatiquement pour 6 mois, sauf si vous arrêtez le renouvellement avant cette date.",
            ),
        )
        assertTrue(
            text.contains(
                "Pour arrêter le renouvellement, ouvrez le mandat avec le bouton ci-dessous, puis cliquez sur " +
                    "Arrêter le renouvellement.",
            ),
        )
        assertTrue(html.contains("href=\"https://app.ndopify.com/mandates/7#terms-title\""))
        assertTrue(text.contains("Voir le mandat"))
        assertTrue(html.contains("alt=\"Logo\""))
        assertTrue(text.contains("Cordialement, L'équipe Ndopify"))
    }

    @Test
    fun `AC5 - the agent copy without a customer names only the contract`() {
        val html = resolver.resolve(
            "/mail/contract/reminder_agent.mjml",
            mapOf(
                "tenant_name" to "Ndopify",
                "recipient_name" to "Serge Ngono",
                "contract_type" to "Mandat de recherche",
                "contract_number" to "MNDT-2026-000001",
                "duration" to "6 mois",
                "valid_until" to "28 mars 2027",
                "mandate_url" to null,
            ),
        )
        val text = Jsoup.parse(html).text()

        assertTrue(
            text.contains("Le Mandat de recherche n° MNDT-2026-000001 arrive à échéance le 28 mars 2027."),
        )
        assertFalse(text.contains("de votre client"))
    }

    @Test
    fun `AC5 - the agent copy without a link shows no button`() {
        val html = resolver.resolve(
            "/mail/contract/reminder_agent.mjml",
            mapOf(
                "tenant_name" to "Ndopify",
                "recipient_name" to "Serge Ngono",
                "contract_type" to "Mandat de recherche",
                "contract_number" to "MNDT-2026-000001",
                "duration" to "6 mois",
                "valid_until" to "28 mars 2027",
                "mandate_url" to null,
            ),
        )

        assertFalse(html.contains("Voir le mandat"))
    }
}
