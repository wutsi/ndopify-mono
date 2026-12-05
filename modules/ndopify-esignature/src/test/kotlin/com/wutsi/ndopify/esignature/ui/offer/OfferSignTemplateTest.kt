package com.wutsi.ndopify.esignature.ui.offer

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.wutsi.ndopify.esignature.service.TenantFixtures.TENANT
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.CONTENT_HASH
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LINK_ID
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LISTING
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LOCATIONS
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.NOW
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OFFER
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SALE
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SIGNATURE_HASH
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SIGNED
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.web.core.service.TenantContext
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
import java.time.Clock
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/offer.html` with a real Thymeleaf engine, from views built by [OfferSignViews]. */
class OfferSignTemplateTest {
    /** Stands for [OfferSignController]: puts the given attributes in the model and renders `offer`. */
    @Controller
    class FakeController {
        var attributes: Map<String, Any?> = emptyMap()

        @GetMapping("/offers/{id}")
        fun page(model: Model): String {
            attributes.forEach { (key, value) -> model.addAttribute(key, value) }
            return OfferSignController.VIEW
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

    private val tenantContext = mock<TenantContext> {
        on { getTenant() } doReturn TENANT
    }
    private val views = OfferSignViews(Clock.fixed(NOW, ZoneOffset.UTC), tenantContext)
    private val action = "/offers/$LINK_ID"

    private fun render(view: OfferSignView, vararg extra: Pair<String, Any?>): Document {
        controller.attributes = mapOf("view" to view, "linkId" to LINK_ID) + extra
        return Jsoup.parse(mvc.perform(get(action)).andReturn().response.contentAsString)
    }

    private fun sign(vararg extra: Pair<String, Any?>) = render(views.build(OFFER, LISTING, LOCATIONS, null), *extra)

    private fun text(page: Document): String = page.select("main").text().replace(' ', ' ').replace(' ', ' ')

    @Test
    fun `signed out shows nothing of the offer`() {
        listOf(
            render(views.intro(), "email" to "sandrine@exemple.com"),
            render(views.code(PendingSignIn("offer:$LINK_ID", "sandrine@exemple.com", NOW.toEpochMilli() + 300_000))),
        ).forEach { page ->
            assertFalse(page.html().contains("OFF-2026"))
            assertNull(page.selectFirst("[data-offer-sheet]"))
            assertNull(page.selectFirst("[data-offer-header]"))
            assertEquals("Votre offre à signer", page.selectFirst("h1")?.text())
        }
    }

    @Test
    fun `the intro asks for the e-mail`() {
        val page = render(views.intro(), "email" to "sandrine@exemple.com", "error" to "Oups")

        val email = page.selectFirst("form[action=$action/otp] input[type=email]")
        assertNotNull(email)
        assertEquals("sandrine@exemple.com", email.attr("value"))
        assertEquals("true", email.attr("aria-invalid"))
        assertEquals("Oups", page.selectFirst("#email-error")?.text())
        assertEquals("S'authentifier", page.selectFirst("form[action=$action/otp] button[type=submit]")?.text())
        assertEquals("Étape 1 sur 3", page.selectFirst("[data-progress-label]")?.text())
        assertNull(page.selectFirst("[data-previous]"))
        assertTrue(text(page).contains("seule la personne à qui cette offre est destinée peut l'ouvrir"))
    }

    @Test
    fun `the code step`() {
        val page = render(
            views.code(PendingSignIn("offer:$LINK_ID", "sandrine@exemple.com", NOW.toEpochMilli() + 300_000)),
            "error" to "Code incorrect.",
            "code" to "12345",
        )

        val code = page.selectFirst("form[action=$action/verify] input[name=code]")
        assertNotNull(code)
        assertEquals("one-time-code", code.attr("autocomplete"))
        assertEquals("12345", code.attr("value"))
        assertEquals("Code incorrect.", page.selectFirst("#code-error")?.text())
        assertTrue(page.text().contains("sa•••@exemple.com"))
        assertEquals("true", page.selectFirst("form#resend-form[action=$action/otp] input[name=resend]")?.attr("value"))
        assertEquals(action, page.selectFirst("[data-previous]")?.attr("href"))
    }

    @Test
    fun `the offer to sign, its property, terms and frozen figures`() {
        val page = sign()

        assertEquals("Offre n° OFF-2026-000042", page.selectFirst("[data-offer-header] h1")?.text())
        assertEquals("Location", page.selectFirst("[data-offer-header] .status-tag--type")?.text())
        assertEquals(
            "Appartement · 2 chambres · Bonapriso, Douala · acheteur : Sandrine Eboa",
            page.selectFirst(".offer-meta")?.text(),
        )
        val terms = page.select("[data-offer-sheet] dd").map { it.text().replace(' ', ' ').replace(' ', ' ') }
        assertEquals(
            listOf("Sandrine Eboa", "235 000 FCFA / mois", "3 mois", "2 mois", "12 mois", "Le client propose 235 000 FCFA par mois."),
            terms,
        )
        assertTrue(page.selectFirst("[data-offer-sheet] dd.review__multiline") != null)
        val document = page.selectFirst("[data-offer-documents] li")?.text()?.replace(' ', ' ')?.replace(' ', ' ')
        assertEquals("Bulletin de paie — octobre 2026 · Salaire net : 450 000 FCFA · Mois de paie : Octobre 2026", document)
        assertTrue(text(page).contains("Données lues sur les documents du mandat. L'original est présenté en main propre."))
        assertTrue(text(page).contains("Cette offre est un document de négociation, pas un contrat de bail."))
        assertEquals("Étape 3 sur 3", page.selectFirst("[data-progress-label]")?.text())
    }

    @Test
    fun `a sale is not a lease`() {
        val page = render(views.build(SALE, LISTING.copy(listingType = ListingType.SALE), LOCATIONS, null))

        assertEquals("Vente", page.selectFirst("[data-offer-header] .status-tag--type")?.text())
        assertTrue(text(page).contains("Cette offre est un document de négociation, pas un contrat de vente."))
        assertNotNull(page.selectFirst("[data-offer-no-documents]"))
    }

    @Test
    fun `one form, two submits, the consent label and hint verbatim`() {
        val page = sign()

        val form = page.selectFirst("form[data-offer-sign-form]")
        assertNotNull(form)
        assertEquals("post", form.attr("method"))
        assertEquals(action, form.attr("action"))
        assertTrue(form.hasAttr("data-consent-scope"))
        assertEquals(CONTENT_HASH, form.selectFirst("input[type=hidden][name=contentHash]")?.attr("value"))

        val buttons = form.select("button[type=submit][name=action]")
        assertEquals(listOf("sign", "refuse"), buttons.map { it.attr("value") })
        assertEquals(listOf("Signer l'offre", "Refuser l'offre"), buttons.map { it.text() })
        buttons.forEach {
            assertTrue(it.hasAttr("data-consent-submit"))
            assertFalse(it.hasAttr("aria-disabled")) // Active without JavaScript
            assertEquals("consent-hint", it.attr("aria-describedby"))
        }

        val consent = form.selectFirst("input[type=checkbox][name=consent]")
        assertNotNull(consent)
        assertEquals("yes", consent.attr("value"))
        assertTrue(consent.hasAttr("data-consent"))
        assertEquals("J'ai lu l'offre et j'accepte d'y répondre électroniquement.", consent.parent()?.text())
        assertEquals(
            "Cochez la case pour pouvoir signer ou refuser. Nous enregistrons la date, l'heure et l'appareil utilisés.",
            form.selectFirst("#consent-hint")?.text(),
        )
        val values = form.select("dl.review dd").map { it.text() }
        assertEquals(listOf("Sandrine Eboa", "10 déc. 2026", "16 déc. 2026"), values) // The deadline is a date only
        assertNull(page.selectFirst("[data-consent-summary]"))
    }

    @Test
    fun `the consent errors`() {
        val signError = sign("consentError" to "sign")
        assertEquals("Offre non signée", signError.selectFirst("[data-consent-summary] .alert__title")?.text())
        assertEquals("#consent", signError.selectFirst("[data-consent-summary] a")?.attr("href"))
        assertEquals("Cochez la case pour signer l'offre.", signError.selectFirst("#consent-error")?.text())
        assertEquals("true", signError.selectFirst("#consent")?.attr("aria-invalid"))

        val refuseError = sign("consentError" to "refuse")
        assertEquals("Offre non refusée", refuseError.selectFirst("[data-consent-summary] .alert__title")?.text())
        assertEquals("Cochez la case pour refuser l'offre.", refuseError.selectFirst("#consent-error")?.text())
    }

    @Test
    fun `the content changed flash`() {
        val page = sign("contentChanged" to true)

        assertEquals("Offre mise à jour", page.selectFirst("[data-flash=content-changed] .alert__title")?.text())
        assertTrue(page.selectFirst("[data-flash=content-changed]")!!.text().contains("Rien n'a été signé."))
        assertNull(sign().selectFirst("[data-flash=content-changed]"))
    }

    @Test
    fun `the refusal form`() {
        val page = render(views.build(OFFER, LISTING, LOCATIONS, OfferSignView.STEP_REFUSE), "comment" to "Trop cher")

        val form = page.selectFirst("form[action=$action/refuse]")
        assertNotNull(form)
        assertEquals("post", form.attr("method"))
        assertEquals("yes", form.selectFirst("input[type=hidden][name=consent]")?.attr("value"))
        assertEquals(CONTENT_HASH, form.selectFirst("input[type=hidden][name=contentHash]")?.attr("value"))
        val comment = form.selectFirst("textarea[name=comment]")
        assertEquals("500", comment?.attr("maxlength"))
        assertEquals("Trop cher", comment?.text())
        assertEquals("9 / 500", form.selectFirst(".field__counter")?.text())
        assertEquals("Refuser l'offre", form.selectFirst("button[type=submit]")?.text())
        assertEquals(action, form.selectFirst("a.btn--outline")?.attr("href"))
        assertNull(page.selectFirst("[data-offer-sheet]"))
        assertNull(page.selectFirst("[data-offer-sign-form]"))
    }

    @Test
    fun `signed shows the QR code, then what was signed`() {
        val page = render(views.build(SIGNED, LISTING, LOCATIONS, null), "outcome" to "signed")

        assertEquals("Offre signée.", page.selectFirst("[data-flash=signed]")?.text())
        assertEquals("Votre signature est enregistrée", page.selectFirst("h1.alert__title")?.text())
        val qr = page.selectFirst("[data-signature-proof] .signature-qr__code img")
        assertEquals(SIGNED.signatures[0].qrCodeUrl, qr?.attr("src"))
        assertEquals("Vérifier la signature (QR code)", qr?.attr("alt"))
        assertEquals(SIGNED.signatures[0].verifyUrl, qr?.parent()?.attr("href"))
        assertEquals(SIGNATURE_HASH, page.selectFirst("[data-signature-proof] .hash")?.text())
        assertTrue(page.selectFirst("[data-signature-proof]")!!.text().contains("Signée par Sandrine Eboa le 10 déc. 2026 à 09:14"))
        assertNotNull(page.selectFirst("[data-offer-sheet]"))
        assertNull(page.selectFirst("form[data-offer-sign-form]"))
        assertNull(page.selectFirst("input[name=contentHash]"))
    }

    @Test
    fun `the closed states and not-yours show no offer data`() {
        mapOf(
            OfferSignView(step = OfferSignView.STEP_REFUSED) to "Vous avez refusé cette offre",
            OfferSignView(step = OfferSignView.STEP_WITHDRAWN) to "Offre retirée",
            OfferSignView(step = OfferSignView.STEP_EXPIRED) to "Délai de signature dépassé",
            OfferSignView(step = OfferSignView.STEP_NOT_YOURS) to "Offre non disponible",
        ).forEach { (view, title) ->
            val page = render(view)

            assertEquals(title, page.selectFirst("h1.alert__title")?.text(), view.step)
            assertFalse(page.html().contains("OFF-2026"), view.step)
            assertNull(page.selectFirst("[data-offer-sheet]"), view.step)
            assertNull(page.selectFirst("form[data-offer-sign-form]"), view.step)
        }
        val notYours = render(views.notYours())
        assertEquals("Se déconnecter", notYours.selectFirst("form[method=post][action=$action/logout] button")?.text())
    }

    @Test
    fun `the refused flash`() {
        val view = views.build(OFFER.copy(status = OfferStatus.BUYER_REFUSED), LISTING, LOCATIONS, null)

        assertEquals("Offre refusée.", render(view, "outcome" to "refused").selectFirst("[data-flash=refused]")?.text())
        assertNull(render(view).selectFirst("[data-flash=refused]"))
    }

    @Test
    fun `never a PDF promise, a contact, the other side's identity, nor 'vérifié'`() {
        listOf(
            sign(),
            render(views.build(SIGNED, LISTING, LOCATIONS, null)),
            render(views.build(OFFER, LISTING, LOCATIONS, OfferSignView.STEP_REFUSE)),
            render(OfferSignView(step = OfferSignView.STEP_EXPIRED)),
            render(OfferSignView(step = OfferSignView.STEP_WITHDRAWN)),
        ).forEach { page ->
            val text = text(page).lowercase()
            listOf("pdf", "vérifié", "whatsapp", "propriétaire", "agent du bien", "@", "+237").forEach {
                assertFalse(text.contains(it), it)
            }
            assertTrue(page.select("a[href^=tel:], a[href^=mailto:], a[href*=wa.me]").isEmpty())
        }
    }

    @Test
    fun `the tenant logo`() {
        controller.attributes = mapOf("view" to views.intro(), "linkId" to LINK_ID, "tenant" to TENANT.copy(logoUrl = "https://cdn.ndopify.cm/logo.png"))
        val page = Jsoup.parse(mvc.perform(get(action)).andReturn().response.contentAsString)

        assertEquals("https://cdn.ndopify.cm/logo.png", page.selectFirst("header img")?.attr("src"))
        assertEquals("/assets/images/logo.png", render(views.intro()).selectFirst("header img")?.attr("src"))
    }

    @Test
    fun `the page title`() {
        assertEquals("Offre n° OFF-2026-000042 à signer — Ndopify", sign().title())
        assertEquals("Offre signée — Ndopify", render(views.build(SIGNED, LISTING, LOCATIONS, null)).title())
        assertEquals("Votre offre à signer — Ndopify", render(views.intro()).title())
    }
}
