package com.wutsi.ndopify.esignature.ui.contract

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.springframework.stereotype.Controller
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/contract.html` with a real Thymeleaf engine, to catch template mistakes the controller tests can't see. */
class ContractTemplateTest {
    /** Stands for [ContractController]: puts the given attributes in the model and renders `contract`. */
    @Controller
    class FakeController {
        var attributes: Map<String, Any?> = emptyMap()

        @GetMapping("/contracts/{id}")
        fun page(model: Model): String {
            attributes.forEach { (key, value) -> model.addAttribute(key, value) }
            return ContractController.VIEW
        }
    }

    private val controller = FakeController()
    private val mvc: MockMvc = MockMvcBuilders
        .standaloneSetup(controller)
        .setViewResolvers(
            ThymeleafViewResolver().apply {
                templateEngine = SpringTemplateEngine().apply {
                    setTemplateResolver(
                        ClassLoaderTemplateResolver().apply {
                            prefix = "templates/"
                            suffix = ".html"
                            characterEncoding = "UTF-8"
                        },
                    )
                }
                characterEncoding = "UTF-8"
            },
        )
        .build()

    private fun render(view: ContractView, vararg extra: Pair<String, Any?>): Document {
        controller.attributes = mapOf("view" to view, "contractPartyId" to "cp-1") + extra
        return Jsoup.parse(mvc.perform(get("/contracts/cp-1")).andReturn().response.contentAsString)
    }

    private val contract = ContractView(
        step = ContractView.STEP_CONTRACT,
        contractType = "Mandat de recherche",
        contractNumber = "MNDT-2026-000042",
        signedAt = "24 septembre 2026",
        renewalActive = true,
        renewalEnded = false,
        validUntil = "24 mars 2027",
        renewalHistory = "Renouvelé le 24 septembre 2026 jusqu'au 24 mars 2027\n" +
            "Renouvelé le 24 mars 2027 jusqu'au 24 septembre 2027",
    )

    @Test
    fun `intro asks for email and shows no contract`() {
        val page = render(ContractView(step = ContractView.STEP_INTRO), "email" to "ray@example.com")

        val email = page.selectFirst("form[action=/contracts/cp-1/otp] input[type=email]")
        assertNotNull(email)
        assertEquals("email", email.attr("autocomplete"))
        assertTrue(email.hasAttr("required"))
        assertEquals("ray@example.com", email.attr("value"))
        assertEquals("Adresse e-mail", page.selectFirst("label[for=${email.id()}]")?.text())
        assertEquals("Retrouver mon contrat", page.selectFirst("h3")?.text())
        assertEquals("Recevoir mon code", page.selectFirst("button[type=submit]")?.text())
        assertEquals("Étape 1 sur 2", page.selectFirst("[data-progress-label]")?.text())
        assertFalse(page.html().contains("MNDT-"))
        assertNull(page.selectFirst("dl.review"))
        assertNull(page.selectFirst("[data-step=code]"))
        assertTrue(page.text().contains("Pour accéder à votre contrat, saisissez l'adresse e-mail"))
    }

    @Test
    fun `intro shows the error`() {
        val page = render(ContractView(step = ContractView.STEP_INTRO), "error" to "Oups")

        assertEquals("Oups", page.selectFirst("[role=alert]")?.text())
        assertEquals("true", page.selectFirst("input[type=email]")?.attr("aria-invalid"))
    }

    @Test
    fun `code step posts to verify and shows the masked address and the error`() {
        val page = render(
            ContractView(step = ContractView.STEP_CODE, maskedEmail = "ra•••@gmail.com", codeExpiresAt = "14 h 35"),
            "error" to "Code incorrect.",
            "code" to "123456",
        )

        val code = page.selectFirst("form[action=/contracts/cp-1/verify] input[name=code]")
        assertNotNull(code)
        assertEquals("one-time-code", code.attr("autocomplete"))
        assertEquals("numeric", code.attr("inputmode"))
        assertEquals("123456", code.attr("value"))
        assertEquals("true", code.attr("aria-invalid"))
        assertEquals("Code incorrect.", page.selectFirst("#code-error[role=alert]")?.text())
        assertTrue(page.text().contains("ra•••@gmail.com"))
        assertTrue(page.text().contains("14 h 35"))
        assertTrue(page.text().contains("Valable 5 minutes"))
        assertEquals("Étape 2 sur 2", page.selectFirst("[data-progress-label]")?.text())
        assertEquals("/contracts/cp-1", page.selectFirst("a[data-previous]")?.attr("href"))
        assertNull(page.selectFirst("input[type=email]"))
        val resend = page.selectFirst("form[action=/contracts/cp-1/otp]")
        assertNotNull(resend)
        assertEquals("true", resend.selectFirst("input[name=resend]")?.attr("value"))
    }

    @Test
    fun `AC6 - the signed contract shows its rows, renewal state and history`() {
        val page = render(contract)

        assertEquals("Gérer mon contrat", page.selectFirst("h1")?.text())
        val review = page.selectFirst("dl.review.review--reference")!!
        val terms = review.select(".review__term").map { it.text() }
        assertEquals(
            listOf(
                "Contrat",
                "Référence",
                "Signé le",
                "Renouvellement automatique",
                "Valable jusqu'au",
                "Historique des renouvellements",
            ),
            terms,
        )
        assertTrue(review.text().contains("Mandat de recherche"))
        assertTrue(review.text().contains("MNDT-2026-000042"))
        assertTrue(review.text().contains("24 septembre 2026"))
        assertTrue(review.text().contains("24 mars 2027"))

        val badge = review.selectFirst("[data-renewal-badge]")!!
        assertEquals("Activé", badge.text())
        assertTrue(badge.hasClass("status-tag"))
        assertTrue(badge.hasClass("status-tag--success"))
        assertEquals(
            "Renouvelé le 24 septembre 2026 jusqu'au 24 mars 2027 Renouvelé le 24 mars 2027 jusqu'au 24 septembre 2027",
            review.selectFirst("[data-renewal-history-lines]")?.text(),
        )
        assertNull(page.selectFirst("[data-renewal-ended-note]"))
    }

    @Test
    fun `AC6 - auto-renewal off and the ended state`() {
        val page = render(contract.copy(renewalActive = false, renewalEnded = true, renewalHistory = null))

        val badge = page.selectFirst("[data-renewal-badge]")!!
        assertEquals("Désactivé", badge.text())
        assertFalse(badge.hasClass("status-tag--success"))
        assertNull(page.selectFirst("[data-renewal-history]"))
        assertEquals(
            "Le mandat est terminé : le contrat ne sera pas renouvelé.",
            page.selectFirst("[data-renewal-ended-note]")?.text(),
        )
    }

    @Test
    fun `AC6 - an unavailable contract shows no contract data`() {
        val page = render(ContractView(step = ContractView.STEP_UNAVAILABLE))

        assertEquals("Gérer mon contrat", page.selectFirst("h1")?.text())
        assertEquals("Contrat non disponible", page.selectFirst(".alert__title")?.text())
        assertTrue(page.text().contains("Utilisez le lien reçu par e-mail pour ouvrir votre contrat."))
        assertNull(page.selectFirst("dl.review"))
        assertNull(page.selectFirst("[data-contract-number]"))
        assertNull(page.selectFirst("input[type=email]"))
        assertFalse(page.html().contains("MNDT-"))
    }
}
