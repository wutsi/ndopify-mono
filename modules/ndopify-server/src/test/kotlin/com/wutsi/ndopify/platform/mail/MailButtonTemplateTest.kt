package com.wutsi.ndopify.platform.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import dev.jcputney.mjml.MjmlRenderer
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Every mail template takes its styles and button classes from the one shared head fragment, so a button's colours
 * cannot depend on a per-template copy.
 */
class MailButtonTemplateTest {
    // target/classes/mail: the mail.css anchor keeps the scan on the main resources, never the test ones
    private val mailDir: Path = Path.of(requireNotNull(javaClass.getResource("/mail/mail.css")).toURI()).parent

    private fun mjml(): List<Path> =
        Files.walk(mailDir).use { paths ->
            paths.filter { it.toString().endsWith(".mjml") }.sorted().toList()
        }

    private fun templates(): List<Path> = mjml().filterNot { it.startsWith(mailDir.resolve("fragments")) }

    private val resolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    private val buttonTag = Regex("<mj-button\\b[\\s\\S]*?>")

    private val context = mapOf(
        "tenant_name" to "Ndopify",
        "recipient_name" to "Ray Sponsible",
        "contract_type" to "Contrat de bail",
        "contract_number" to "BAIL-2026-000042",
        "deadline" to "01/01/2027",
        "sign_url" to "https://sign.ndopify.com/sign/cp-1",
        "agent_full_name" to "Kim Possible",
        "agent_whatsapp" to "+237 6 99 00 00 01",
        "agent_whatsapp_url" to "https://wa.me/237699000001",
        "agent_whatsapp_reply_url" to "https://wa.me/237699000001?text=Bonjour",
        "agent_customer_email" to true,
        "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
    )

    private fun style(element: Element): String = element.attr("style").replace(" ", "")

    @Test
    fun `every template includes the shared head`() {
        templates().forEach { file ->
            assertTrue(
                Files.readString(file).contains("{{> mail/fragments/styles.mjml}}"),
                "$file: the shared head fragment is missing",
            )
        }
    }

    @Test
    fun `every button names a shared class and no button carries its own colours`() {
        mjml().forEach { file ->
            buttonTag.findAll(Files.readString(file)).forEach { match ->
                val tag = match.value
                assertTrue(
                    tag.contains("mj-class=\"button-primary\"") || tag.contains("mj-class=\"button-secondary\""),
                    "$file: a button names no shared class: $tag",
                )
                assertFalse(
                    tag.contains("background-color=") || tag.contains("color=") || tag.contains("border="),
                    "$file: a button declares its own colours: $tag",
                )
            }
        }
    }

    @Test
    fun `the primary button carries its colours in the markup`() {
        val doc = Jsoup.parse(resolver.resolve("/mail/contract/signature_request.mjml", context))
        val link = assertNotNull(doc.selectFirst("a[href='https://sign.ndopify.com/sign/cp-1']"))
        val cell = assertNotNull(link.parent())

        assertEquals("#1d7edf", cell.attr("bgcolor"))
        assertTrue(style(cell).contains("background:#1d7edf"))
        assertTrue(style(cell).contains("border-radius:30px"))
        assertTrue(style(link).contains("color:#ffffff"))
        assertTrue(style(link).contains("background:#1d7edf"))
        assertFalse(style(cell).contains("!important"))
        assertFalse(style(link).contains("!important"))
        assertFalse(doc.html().contains("bgcolor=\"#414141\""))
    }

    @Test
    fun `the tenant voice keeps the same primary button`() {
        val tenantVoice = context - "agent_full_name" - "agent_whatsapp" - "agent_whatsapp_url" -
            "agent_whatsapp_reply_url" - "agent_customer_email"
        val doc = Jsoup.parse(resolver.resolve("/mail/contract/signature_request.mjml", tenantVoice))
        val cell = assertNotNull(
            assertNotNull(doc.selectFirst("a[href='https://sign.ndopify.com/sign/cp-1']")).parent(),
        )

        assertEquals("#1d7edf", cell.attr("bgcolor"))
        assertFalse(doc.html().contains("bgcolor=\"#414141\""))
    }

    @Test
    fun `the WhatsApp reply keeps its outline look`() {
        val doc = Jsoup.parse(resolver.resolve("/mail/contract/signature_request.mjml", context))
        val link = assertNotNull(doc.selectFirst("a[href^='https://wa.me/237699000001?text=']"))
        val cell = assertNotNull(link.parent())

        assertEquals("#ffffff", cell.attr("bgcolor"))
        assertTrue(style(cell).contains("border:1pxsolid#1d7edf"))
        assertTrue(style(link).contains("color:#1d7edf"))
        assertTrue(style(link).contains("background:#ffffff"))
        assertFalse(style(cell).contains("!important"))
        assertFalse(style(link).contains("!important"))
    }

    @Test
    fun `the Telegram link button is a primary button`() {
        val telegram = mapOf(
            "tenant_name" to "Ndopify",
            "recipient_name" to "Kim Possible",
            "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
            "telegram_link" to "https://t.me/ndopify_bot?start=abc",
            "ttl" to "15",
        )
        val doc = Jsoup.parse(resolver.resolve("/mail/agent/telegram_link.mjml", telegram))
        val link = assertNotNull(doc.selectFirst("a[href='https://t.me/ndopify_bot?start=abc']"))
        val cell = assertNotNull(link.parent())

        assertEquals("#1d7edf", cell.attr("bgcolor"))
        assertTrue(style(link).contains("color:#ffffff"))
    }

    @Test
    fun `the mobile full-width rule survives`() {
        val html = resolver.resolve("/mail/contract/signature_request.mjml", context)

        assertTrue(html.contains(".nd-btn a"))
        assertTrue(html.contains("width: 100% !important"))
    }
}
