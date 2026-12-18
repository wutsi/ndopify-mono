package com.wutsi.ndopify.npc.ui.telegram

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.npc.client.ndopify.NdAgentClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/telegram.html` through its controller with a real Thymeleaf engine. */
class TelegramTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        doReturn(AGENT).whenever(currentAgent).get()

        val engine = SpringTemplateEngine().apply {
            setTemplateResolver(
                ClassLoaderTemplateResolver().apply {
                    prefix = "templates/"
                    suffix = ".html"
                    characterEncoding = "UTF-8"
                },
            )
        }
        val viewResolver = ThymeleafViewResolver().apply {
            templateEngine = engine
            characterEncoding = "UTF-8"
        }
        mvc = MockMvcBuilders
            .standaloneSetup(
                TelegramController(
                    currentAgent,
                    mock<NdAgentClient>(),
                    Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneOffset.UTC),
                    15,
                ),
            )
            .setControllerAdvice(SignedInAdvice())
            .setViewResolvers(viewResolver)
            .build()
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    private fun render(request: AbstractMockHttpServletRequestBuilder<*>): Document =
        Jsoup.parse(mvc.perform(request).andReturn().response.contentAsString)

    @Test
    fun `AC1 - the Telegram page's top back link reads Accueil with the arrow`() {
        val page = render(get("/telegram"))
        val back = page.selectFirst(".connect-back a")!!
        assertEquals("/", back.attr("href"))
        assertEquals("← Accueil", back.text())
    }

    @Test
    fun `not connected - step 1 posts the link request`() {
        val page = render(get("/telegram"))

        assertEquals(3, page.select(".connect-steps > li").size)
        val form = page.selectFirst(".connect-steps > li:first-child form")!!
        assertEquals("/telegram/link", form.attr("action"))
        val button = form.selectFirst("button")!!
        assertEquals("Recevoir mon lien par e-mail", button.text())
        assertTrue(button.hasClass("btn--primary"))

        assertNull(page.selectFirst("[data-telegram-open]"))
        assertNull(page.selectFirst("[data-telegram-connected]"))
    }

    @Test
    fun `a pending link demotes the request`() {
        val page = render(get("/telegram").flashAttr(TelegramRules.SENT, true))

        val button = page.selectFirst(".connect-steps > li:first-child form button")!!
        assertEquals("Recevoir un nouveau lien", button.text())
        assertTrue(button.hasClass("btn--outline"))

        val alert = page.selectFirst("[data-telegram-sent]")!!
        assertEquals("status", alert.attr("role"))
        assertEquals("Lien envoyé", alert.selectFirst(".alert__title")?.text())
        assertEquals(
            "Ouvrez-le depuis votre e-mail, sur l'appareil où Telegram est installé. Valable 15 minutes.",
            alert.selectFirst(".alert__title")?.nextElementSibling()?.text()?.replace('\u00A0', ' '),
        )
    }

    @Test
    fun `connected - the disconnect action and no steps`() {
        doReturn(AGENT.copy(telegramConnected = true)).whenever(currentAgent).get()

        val page = render(get("/telegram"))

        assertEquals(
            "Telegram connecté",
            page.selectFirst("[data-telegram-connected] .alert__title")?.text(),
        )
        assertEquals(
            "Vos notifications arrivent sur Telegram, et par e-mail si vous le déconnectez.",
            page.selectFirst("[data-telegram-connected] .alert__title")?.nextElementSibling()?.text(),
        )
        assertNull(page.selectFirst(".connect-steps"))
        assertNull(page.selectFirst("form[action='/telegram/disconnect']"))
        assertEquals("Déconnecter Telegram", page.selectFirst("[data-telegram-disconnect-action] a")?.text())
    }

    @Test
    fun `the disconnect confirmation`() {
        doReturn(AGENT.copy(telegramConnected = true)).whenever(currentAgent).get()

        val page = render(get("/telegram").param("disconnect", "1"))

        val panel = page.selectFirst("[data-telegram-disconnect-confirm]")!!
        assertEquals("Déconnecter Telegram ?", panel.selectFirst(".alert__title")?.text())
        assertEquals(
            "Vos notifications reviendront par e-mail.",
            panel.selectFirst(".alert__title")?.nextElementSibling()?.text(),
        )
        assertTrue(panel.hasClass("alert"))
        assertTrue(panel.hasClass("alert--warning"))
        assertEquals("svg", panel.children().first()?.tagName())
        assertNull(panel.select(".alert--warning, .alert--info").firstOrNull { it !== panel })
        assertEquals("/telegram/disconnect", panel.attr("action"))
        assertEquals("Annuler", panel.selectFirst(".form__actions a")?.text())
        assertEquals("/telegram", panel.selectFirst("a")?.attr("href"))
        assertNull(page.selectFirst("[data-telegram-disconnect-action] a"))
    }

    @Test
    fun `disconnected`() {
        val page = render(get("/telegram").flashAttr(TelegramRules.OUTCOME, TelegramRules.DISCONNECTED))

        val alert = page.selectFirst("[data-telegram-disconnected]")!!
        assertTrue(alert.text().contains("Telegram déconnecté. Vos notifications arrivent de nouveau par e-mail."))
        assertTrue(page.select(".connect-steps > li").isNotEmpty())
    }

    @Test
    fun `the link could not be sent`() {
        val page = render(get("/telegram").flashAttr(TelegramRules.ERROR, TelegramRules.SEND_FAILED))

        val alert = page.selectFirst("[data-telegram-error]")!!
        assertEquals("alert", alert.attr("role"))
        assertTrue(alert.text().contains(TelegramRules.SEND_FAILED))
    }

    @Test
    fun `no state renders a code or a token`() {
        val pages = listOf(
            render(get("/telegram")),
            render(get("/telegram").flashAttr(TelegramRules.SENT, true)),
            render(get("/telegram").flashAttr(TelegramRules.OUTCOME, TelegramRules.DISCONNECTED)),
            render(get("/telegram").flashAttr(TelegramRules.ERROR, TelegramRules.SEND_FAILED)),
        )

        pages.forEach { page ->
            val text = page.text()
            assertFalse(text.contains("123456"), "no code is rendered")
            assertFalse(text.contains("?start="), "no token is rendered")
            assertNull(page.selectFirst("code"), "no code block is rendered")
            assertFalse(Regex("\\b\\d{6}\\b").containsMatchIn(text), "no 6-digit value is rendered")
        }
    }
}
