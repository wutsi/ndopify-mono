package com.wutsi.ndopify.esignature.ui.offer

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.wutsi.ndopify.esignature.service.TenantFixtures.TENANT
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.BUYER_APPROVED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.BUYER_CLOSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.BUYER_REFUSED_OWNER
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.CONTENT_HASH
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LINK_ID
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LISTING
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.LOCATIONS
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.NOW
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OFFER
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OWNER_APPROVED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OWNER_CLOSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OWNER_REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.OWNER_SIGNATURE_HASH
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.RELAYED_OWNER_REFUSED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SALE
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SIGNATURE_HASH
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.SIGNED
import com.wutsi.ndopify.esignature.ui.offer.OfferFixtures.WITH_OWNER
import com.wutsi.ndopify.esignature.ui.signin.PendingSignIn
import com.wutsi.ndopify.esignature.ui.signin.SignedOutNotice
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.web.core.service.TenantContext
import com.wutsi.ndopify.web.core.service.TenantFormatter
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
    fun `AC2 - the offer sheet is a section block inside a section list`() {
        val page = sign()
        val sheet = page.selectFirst("[data-offer-sheet]")!!
        assertTrue(sheet.hasClass("section"))
        assertTrue(sheet.hasClass("offer-sheet"))
        assertEquals("section-list", sheet.parent()?.className())
        assertTrue(page.select(".home-section").isEmpty())
    }

    @Test
    fun `AC5 - the no-documents message is a section-empty box`() {
        val page = render(views.build(SALE, LISTING.copy(listingType = ListingType.SALE), LOCATIONS, null))
        val empty = page.selectFirst("[data-offer-no-documents]")!!
        assertTrue(empty.hasClass("section-empty"))
        assertTrue(empty.text().replace(Regex("\\s+"), " ").contains("Aucun document annoncé."))
    }

    @Test
    fun `one form, two submits, the consent label and hint verbatim`() {
        val page = sign()

        val form = page.selectFirst("form[data-offer-sign-form]")
        assertNotNull(form)
        assertTrue(form.hasClass("form"))
        assertFalse(form.hasClass("sign-block"))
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
        // The same blue card as the contract page's signature section: the signer and the date, then the deadline.
        val signature = form.selectFirst("dl.signature")
        assertNotNull(signature)
        assertEquals("Votre signature", signature.attr("aria-label"))
        assertEquals(
            listOf("Signataire", "Date de signature", "À signer avant le"),
            signature.select("dt").map { it.text() },
        )
        assertEquals(listOf("Sandrine Eboa", "10 déc. 2026", "16 déc. 2026"), signature.select("dd").map { it.text() }) // The deadline is a date only
        assertEquals(
            listOf("review signature", "field", "sign-actions"),
            form.select("dl.signature, div.field, div.sign-actions").map { it.className() },
        )
        assertNull(form.selectFirst("dl.review--reference"))
        assertNull(page.selectFirst("[data-consent-summary]"))
    }

    @Test
    fun `the sign form has no heading, badge nor read-the-terms sentence`() {
        val page = sign()
        val form = page.selectFirst("form[data-offer-sign-form]")
        assertNotNull(form)

        assertNull(form.selectFirst(".section-head"))
        assertNull(page.selectFirst("#buyer-sign-title"))
        assertFalse(form.text().contains("Votre signature"))
        assertFalse(text(page).contains("Lisez les conditions ci-dessus, puis signez-les ou refusez-les."))
        assertNull(form.selectFirst(".status-tag"))
        // The removed heading's id is gone with it; the form keeps its accessible name another way.
        assertEquals("Votre signature", form.attr("aria-label"))
        assertEquals("", form.attr("aria-labelledby"))
        // The shipped #599 rule gives the top gap: .form[data-consent-scope] { margin-top: var(--space-4) }
        assertTrue(form.hasAttr("data-consent-scope"))
    }

    @Test
    fun `the sign consent errors open with their summary and no sentence`() {
        listOf("sign" to "Offre non signée", "refuse" to "Offre non refusée").forEach { (error, title) ->
            val page = sign("consentError" to error)
            val form = page.selectFirst("form[data-offer-sign-form]")
            assertNotNull(form)

            assertNull(form.selectFirst(".section-head"))
            assertFalse(form.text().contains("Lisez les conditions ci-dessus"))
            val summary = form.selectFirst("[data-consent-summary]")
            assertNotNull(summary)
            assertEquals(title, summary.selectFirst(".alert__title")?.text())
            assertEquals(0, summary.elementSiblingIndex()) // First in focus order
        }
    }

    @Test
    fun `the owner's decision form has no heading nor badge`() {
        val page = render(views.build(WITH_OWNER, LISTING, LOCATIONS, null))
        val form = page.selectFirst("form[data-offer-owner-form]")
        assertNotNull(form)

        assertNull(form.selectFirst(".section-head"))
        assertNull(page.selectFirst("#owner-review-title"))
        assertFalse(form.text().contains("Votre décision"))
        assertFalse(form.text().contains("À décider"))
        assertNull(form.selectFirst(".status-tag"))
        // The removed heading's id is gone with it; the form keeps its accessible name another way.
        assertEquals("Votre décision", form.attr("aria-label"))
        assertEquals("", form.attr("aria-labelledby"))
        // The owner's card keeps its own --space-4 top margin: .sign-block { margin-top: var(--space-4) }
        assertTrue(form.hasClass("sign-block"))
        assertTrue(form.hasAttr("data-consent-scope"))
    }

    @Test
    fun `the card has no deadline row without one`() {
        val form = render(views.build(OFFER.copy(deadline = null), LISTING, LOCATIONS, null))
            .selectFirst("form[data-offer-sign-form]")
        assertNotNull(form)

        val signature = form.selectFirst("dl.signature")
        assertNotNull(signature)
        assertEquals(listOf("Signataire", "Date de signature"), signature.select("dt").map { it.text() })
        assertEquals(listOf("Sandrine Eboa", "10 déc. 2026"), signature.select("dd").map { it.text() })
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
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form!!.children().first()?.tagName())
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        val title = form.selectFirst(".alert__title")!!
        assertEquals("Refuser cette offre ?", title.text())
        assertEquals(
            "Votre agent en sera prévenu. L'offre s'arrêtera là.",
            title.nextElementSibling()!!.text(),
        )
    }

    @Test
    fun `signed shows the QR code, then what was signed`() {
        val page = render(views.build(SIGNED, LISTING, LOCATIONS, null))

        assertNull(page.selectFirst("[data-flash]"))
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
    fun `AC7 - expired and closed pages show no action`() {
        val buyerExpired = views.build(OFFER.copy(status = OfferStatus.EXPIRED), LISTING, LOCATIONS, null)
        val ownerExpired = views.build(
            OFFER.copy(
                status = OfferStatus.EXPIRED,
                transmittedAt = OFFER.sentAt,
                callerRole = OfferSignatureRole.OWNER,
            ),
            LISTING,
            LOCATIONS,
            null,
        )
        val withdrawn = views.build(OFFER.copy(status = OfferStatus.WITHDRAWN), LISTING, LOCATIONS, null)
        val buyerRefused = views.build(REFUSED, LISTING, LOCATIONS, null)
        val buyerRefusedOwner = views.build(BUYER_REFUSED_OWNER, LISTING, LOCATIONS, null)
        val ownerRefused = views.build(OWNER_REFUSED, LISTING, LOCATIONS, null)
        val buyerClosed = views.build(BUYER_CLOSED, LISTING, LOCATIONS, null)
        val ownerClosed = views.build(OWNER_CLOSED, LISTING, LOCATIONS, null)

        listOf(
            "Délai de signature dépassé" to render(buyerExpired),
            "Cette offre a expiré" to render(ownerExpired),
            "Offre retirée" to render(withdrawn),
            "Vous avez refusé cette offre" to render(buyerRefused),
            "Le propriétaire a refusé votre offre" to render(buyerRefusedOwner),
            "Vous avez refusé cette offre" to render(ownerRefused),
            "Offre fermée" to render(buyerClosed),
            "Offre fermée" to render(ownerClosed),
        ).forEach { (title, page) ->
            assertEquals(title, page.selectFirst("h1.alert__title")?.text())
            assertNull(page.selectFirst("form[data-offer-sign-form]"))
            assertNull(page.selectFirst("[data-offer-owner-form]"))
            assertTrue(page.select("form").isEmpty())
            assertTrue(
                page.select("button").none {
                    val label = it.text().lowercase()
                    label.contains("signer") || label.contains("refuser") || label.contains("approuver")
                },
            )
        }
        listOf(
            render(buyerExpired),
            render(ownerExpired),
            render(withdrawn),
            render(buyerRefused),
            render(buyerClosed),
            render(ownerClosed),
        ).forEach { page -> assertNull(page.selectFirst("[data-offer-sheet]")) }
        listOf(render(buyerRefusedOwner), render(ownerRefused)).forEach { page ->
            assertNotNull(page.selectFirst("[data-offer-sheet]"))
        }

        val expiredText = text(render(buyerExpired))
        assertTrue(expiredText.contains("Délai de signature dépassé"))
        assertFalse(expiredText.contains("@"))
        assertFalse(expiredText.contains("+237"))
        assertFalse(expiredText.lowercase().contains("whatsapp"))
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
    fun `the owner's review shows the buyer, the full sheet, the consent and the two answers`() {
        val page = render(views.build(WITH_OWNER, LISTING, LOCATIONS, null))

        assertEquals("Offre n° OFF-2026-000042 à décider — Ndopify", page.title())
        assertEquals("Offre n° OFF-2026-000042", page.selectFirst("[data-offer-header] h1")?.text())
        assertNotNull(page.selectFirst("[data-offer-sheet]"))
        assertEquals(
            listOf("Sandrine Eboa", "235 000 FCFA / mois", "3 mois", "2 mois", "12 mois", "Le client propose 235 000 FCFA par mois."),
            page.select("[data-offer-sheet] dd").map { it.text().replace('\u00A0', ' ').replace('\u202F', ' ') },
        )

        val form = page.selectFirst("form[data-offer-owner-form]")
        assertNotNull(form)
        assertTrue(form.hasClass("sign-block")) // The owner's decision keeps its card
        assertEquals("post", form.attr("method"))
        assertEquals(action, form.attr("action"))
        assertTrue(form.hasAttr("data-consent-scope"))
        assertEquals(CONTENT_HASH, form.selectFirst("input[type=hidden][name=contentHash]")?.attr("value"))
        assertEquals("L'acheteur a approuvé ces conditions le 10 déc. 2026.", form.selectFirst("p")?.text())

        val buttons = form.select("button[type=submit][name=action]")
        assertEquals(listOf("approve", "refuse"), buttons.map { it.attr("value") })
        assertEquals(listOf("Approuver l'offre", "Refuser l'offre"), buttons.map { it.text() })
        buttons.forEach {
            assertTrue(it.hasAttr("data-consent-submit"))
            assertFalse(it.hasAttr("aria-disabled"))
        }

        val consent = form.selectFirst("input[type=checkbox][name=consent]")
        assertNotNull(consent)
        assertEquals("J'ai lu l'offre et je réponds en tant que propriétaire du bien.", consent.parent()?.text())
        assertEquals(
            "Cochez la case pour pouvoir approuver ou refuser. Nous enregistrons la date, l'heure et l'appareil utilisés.",
            form.selectFirst("#owner-consent-hint")?.text(),
        )
        assertNull(page.selectFirst("[data-offer-sign-form]"))
    }

    @Test
    fun `the owner's review shows his answer deadline`() {
        val deadline = java.util.Date.from(java.time.Instant.parse("2026-12-17T23:59:00Z"))

        val page = render(views.build(WITH_OWNER.copy(ownerDeadline = deadline), LISTING, LOCATIONS, null))

        val terms = page.select("[data-offer-owner-form] .review__item").map {
            it.selectFirst(".review__term")?.text() to it.selectFirst(".review__value")?.text()
        }
        assertTrue(terms.contains("Réponse attendue avant le" to TenantFormatter(TENANT).date(deadline)))
    }

    @Test
    fun `the owner-expired page says the delay passed, with no action nor contact`() {
        val page = render(
            views.build(
                WITH_OWNER.copy(ownerDeadline = java.util.Date.from(java.time.Instant.parse("2026-12-10T08:13:00Z"))),
                LISTING,
                LOCATIONS,
                null,
            ),
        )

        val alert = page.selectFirst(".alert--info")!!
        assertEquals("Cette offre a expiré", alert.selectFirst("h1.alert__title")?.text())
        val text = alert.text().replace('\u00A0', ' ')
        assertTrue(text.contains("Le délai est dépassé. Aucune réponse n'a été enregistrée."))
        assertTrue(text.contains("Contactez votre agent si vous souhaitez reprendre l'offre."))
        assertNull(page.selectFirst("[data-offer-owner-form]"))
        assertNull(page.selectFirst("[data-offer-sheet]"))
        assertFalse(text.contains("@"))
    }

    @Test
    fun `the owner's approval confirmation states the consequences before it records`() {
        val page = render(views.build(WITH_OWNER, LISTING, LOCATIONS, OfferSignView.STEP_OWNER_APPROVE_CONFIRM))

        assertEquals("Approuver l'offre — Ndopify", page.title())
        assertEquals("Approuver cette offre", page.selectFirst("h1")?.text())
        val form = page.selectFirst("form[data-offer-owner-approve-form]")
        assertNotNull(form)
        assertEquals("post", form.attr("method"))
        assertEquals("$action/approve", form.attr("action"))
        assertEquals("yes", form.selectFirst("input[type=hidden][name=consent]")?.attr("value"))
        assertEquals(CONTENT_HASH, form.selectFirst("input[type=hidden][name=contentHash]")?.attr("value"))
        val formText = form.text().replace('\u00A0', ' ').replace('\u202F', ' ')
        assertTrue(formText.contains("L'offre sera acceptée, les deux mandats passeront sous offre et l'annonce restera visible mais n'acceptera plus d'offres ;"))
        assertTrue(formText.contains("l'agent de l'acheteur en sera prévenu."))
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form!!.children().first()?.tagName())
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        val title = form.selectFirst(".alert__title")!!
        assertEquals("Approuver cette offre ?", title.text())
        assertEquals(
            "L'offre sera acceptée, les deux mandats passeront sous offre et l'annonce restera visible " +
                "mais n'acceptera plus d'offres ; l'agent de l'acheteur en sera prévenu. " +
                "Une fois approuvée, l'offre ne pourra plus être refusée.",
            title.nextElementSibling()!!.text().replace('\u00A0', ' '),
        )
        assertEquals(action, form.selectFirst("a.btn--outline")?.attr("href"))
        assertEquals("Approuver l'offre", form.selectFirst("button[type=submit]")?.text())
        assertNull(form.selectFirst("input[type=checkbox]")) // The review gated the consent box
        assertNull(page.selectFirst("[data-offer-sheet]"))
    }

    @Test
    fun `the owner's consent errors and the changed-offer flash`() {
        val approve = render(views.build(WITH_OWNER, LISTING, LOCATIONS, null), "consentError" to "approve")
        assertEquals("Offre non approuvée", approve.selectFirst("[data-consent-summary] .alert__title")?.text())
        assertEquals("#owner-consent", approve.selectFirst("[data-consent-summary] a")?.attr("href"))
        assertEquals("Cochez la case pour approuver l'offre.", approve.selectFirst("#owner-consent-error")?.text())

        val refuse = render(views.build(WITH_OWNER, LISTING, LOCATIONS, null), "consentError" to "refuse")
        assertEquals("Offre non refusée", refuse.selectFirst("[data-consent-summary] .alert__title")?.text())
        assertEquals("Cochez la case pour refuser l'offre.", refuse.selectFirst("#owner-consent-error")?.text())

        val changed = render(views.build(WITH_OWNER, LISTING, LOCATIONS, null), "contentChanged" to true)
        assertEquals("Offre mise à jour", changed.selectFirst("[data-flash=content-changed] .alert__title")?.text())
        assertTrue(changed.selectFirst("[data-flash=content-changed]")!!.text().contains("Rien n'a été enregistré."))
    }

    @Test
    fun `the owner's refusal form lists the four reasons and Précisions`() {
        val page = render(
            views.build(WITH_OWNER, LISTING, LOCATIONS, OfferSignView.STEP_OWNER_REFUSE_FORM),
            "reason" to "PRICE",
            "reasonError" to OfferSignController.REASON_REQUIRED,
            "comment" to "Prix trop bas",
        )

        assertNull(page.selectFirst("[data-offer-sheet]"))
        val form = page.selectFirst("form[data-offer-owner-refuse-form]")
        assertNotNull(form)
        assertEquals("post", form.attr("method"))
        assertEquals("$action/refuse", form.attr("action"))
        assertEquals("yes", form.selectFirst("input[type=hidden][name=consent]")?.attr("value"))
        assertEquals(CONTENT_HASH, form.selectFirst("input[type=hidden][name=contentHash]")?.attr("value"))

        val reasons = form.select("fieldset.choices label.choice")
        assertEquals(listOf("Prix", "Conditions", "Bien indisponible", "Autre"), reasons.map { it.text() })
        assertEquals(listOf("PRICE", "TERMS", "PROPERTY_UNAVAILABLE", "OTHER"), reasons.map { it.selectFirst("input")?.attr("value") })
        assertTrue(reasons[0].selectFirst("input")!!.hasAttr("checked"))
        assertEquals("Pour quelle raison ?", form.selectFirst("legend")?.text())
        assertTrue(form.selectFirst("[data-reason-summary]")!!.text().contains("Choisissez une raison de refus."))

        val comment = form.selectFirst("textarea[name=comment]")
        assertEquals("1000", comment?.attr("maxlength"))
        assertEquals("Prix trop bas", comment?.text())
        assertEquals("13 / 1000", form.selectFirst(".field__counter")?.text())
        assertEquals("Confirmer le refus", form.selectFirst("button[type=submit]")?.text())

        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form!!.children().first()?.tagName())
        assertNull(form.select(".alert--warning, .alert--info").firstOrNull { it !== form })
        val title = form.selectFirst(".alert__title")!!
        assertEquals("Refuser cette offre ?", title.text())
        assertEquals(
            "L'agent de l'acheteur en sera prévenu. L'offre s'arrêtera là.",
            title.nextElementSibling()!!.text(),
        )
        assertTrue(
            form.selectFirst("[data-reason-summary]")!!.elementSiblingIndex() <
                form.selectFirst("fieldset.choices")!!.elementSiblingIndex(),
        )
    }

    @Test
    fun `the owner's approval shows the QR proof then the frozen sheet`() {
        val page = render(views.build(OWNER_APPROVED, LISTING, LOCATIONS, null))

        assertNull(page.selectFirst("[data-flash]"))
        assertEquals("Vous avez approuvé cette offre", page.selectFirst("h1.alert__title")?.text())
        assertTrue(text(page).contains("les deux mandats sont sous offre"))
        val qr = page.selectFirst("[data-owner-proof] .signature-qr__code img")
        assertEquals(OWNER_APPROVED.signatures[1].qrCodeUrl, qr?.attr("src"))
        assertEquals(OWNER_APPROVED.signatures[1].verifyUrl, qr?.parent()?.attr("href"))
        assertEquals(OWNER_SIGNATURE_HASH, page.selectFirst("[data-owner-proof] .hash")?.text())
        assertTrue(page.selectFirst("[data-owner-proof]")!!.text().contains("Signée par Pierre Ngo le 10 déc. 2026 à 09:14"))
        assertNotNull(page.selectFirst("[data-offer-sheet]"))
        assertNull(page.selectFirst("form[data-offer-owner-form]"))
        assertNull(page.selectFirst("input[name=contentHash]"))
    }

    @Test
    fun `the owner's own refusal and the relayed one`() {
        val own = render(views.build(OWNER_REFUSED, LISTING, LOCATIONS, null))

        assertNull(own.selectFirst("[data-flash]"))
        assertEquals("Vous avez refusé cette offre", own.selectFirst("h1.alert__title")?.text())
        assertTrue(text(own).contains("Votre refus est enregistré : l'agent de l'acheteur en est prévenu."))
        assertNotNull(own.selectFirst("[data-offer-sheet]"))
        assertNull(own.selectFirst("form[data-offer-owner-form]"))
        assertFalse(own.text().contains("relayé"))

        val relayed = render(views.build(RELAYED_OWNER_REFUSED, LISTING, LOCATIONS, null))

        assertEquals("L'agent du bien a refusé cette offre pour vous", relayed.selectFirst("h1.alert__title")?.text())
        assertTrue(text(relayed).contains("Le refus a été relayé par Brigitte Fotso, l'agent du bien."))
        assertTrue(text(relayed).contains("Le refus est enregistré : l'agent de l'acheteur en est prévenu."))
        assertFalse(text(relayed).contains("Votre refus est enregistré"))
        assertNull(relayed.selectFirst("[data-flash=refused]"))
        assertNull(relayed.selectFirst("form[data-offer-owner-refuse-form]"))
    }

    @Test
    fun `the owner's competing offer closed by the acceptance`() {
        val page = render(views.build(OWNER_CLOSED, LISTING, LOCATIONS, null))

        assertEquals("Offre fermée", page.selectFirst("h1.alert__title")?.text())
        assertTrue(text(page).contains("Une autre offre a été acceptée : cette offre est fermée."))
        assertNull(page.selectFirst("[data-offer-sheet]"))
        assertNull(page.selectFirst("form"))
    }

    @Test
    fun `the buyer reads the owner's answer with no action and no owner identity`() {
        val approved = render(views.build(BUYER_APPROVED, LISTING, LOCATIONS, null))

        assertEquals("Le propriétaire a accepté votre offre", approved.selectFirst("h1.alert__title")?.text())
        assertTrue(text(approved).contains("Le 10 déc. 2026. Votre agent vous tiendra informé de la suite."))
        assertNotNull(approved.selectFirst("[data-offer-sheet]"))
        assertNull(approved.selectFirst("form"))
        assertFalse(approved.html().contains("Pierre Ngo")) // The owner's identity never reaches the buyer

        val refused = render(views.build(BUYER_REFUSED_OWNER, LISTING, LOCATIONS, null))
        assertEquals("Le propriétaire a refusé votre offre", refused.selectFirst("h1.alert__title")?.text())
        assertTrue(text(refused).contains("Votre agent en est informé et peut vous proposer une autre offre."))
        assertNull(refused.selectFirst("form"))
        assertFalse(refused.html().contains("Prix trop bas")) // Not the owner's words
        assertFalse(refused.html().contains("Pierre Ngo"))

        val closed = render(views.build(BUYER_CLOSED, LISTING, LOCATIONS, null))
        assertEquals("Offre fermée", closed.selectFirst("h1.alert__title")?.text())
        assertTrue(text(closed).contains("Une autre de vos offres a été acceptée : cette offre est fermée."))
        assertNull(closed.selectFirst("[data-offer-sheet]"))
        assertNull(closed.selectFirst("form"))

        // Closed by another buyer's acceptance on the same listing: not the buyer's own other offer
        val closedByOther = render(
            views.build(
                BUYER_CLOSED.copy(closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED),
                LISTING,
                LOCATIONS,
                null,
            ),
        )
        assertTrue(text(closedByOther).contains("Une autre offre a été acceptée : cette offre est fermée."))
        assertFalse(text(closedByOther).contains("de vos offres"))
    }

    @Test
    fun `the owner's page never shows a deadline, a PDF, a contact nor the buyer's identity documents`() {
        listOf(
            render(views.build(WITH_OWNER, LISTING, LOCATIONS, null)),
            render(views.build(WITH_OWNER, LISTING, LOCATIONS, OfferSignView.STEP_OWNER_APPROVE_CONFIRM)),
            render(views.build(WITH_OWNER, LISTING, LOCATIONS, OfferSignView.STEP_OWNER_REFUSE_FORM)),
            render(views.build(OWNER_APPROVED, LISTING, LOCATIONS, null)),
            render(views.build(OWNER_REFUSED, LISTING, LOCATIONS, null)),
        ).forEach { page ->
            val text = text(page).lowercase()
            listOf("pdf", "vérifié", "whatsapp", "à signer avant", "date limite", "@", "+237").forEach {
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

    @Test
    fun `signed out after signing shows only the confirmation`() {
        val page = render(views.signedOut(SignedOutNotice.SIGNED, owner = false))

        assertEquals("Votre signature est enregistrée.", page.selectFirst("#signed-out-title")?.text())
        assertTrue(text(page).contains("Votre agent en est prévenu et vous tient informé de la suite."))
        assertTrue(text(page).contains("Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page."))
        assertEquals("Offre enregistrée — Ndopify", page.title())
        assertFalse(page.html().contains("OFF-2026"))
        assertNull(page.selectFirst("[data-offer-header]"))
        assertNull(page.selectFirst("[data-offer-sheet]"))
        assertNull(page.selectFirst("form"))
        assertNull(page.selectFirst("[role=status]"))
        assertNull(page.selectFirst("[data-flash]"))
        assertFalse(page.selectFirst(".confirmation__mark")!!.hasClass("confirmation__mark--refused"))
    }

    @Test
    fun `signed out after approving shows only the confirmation`() {
        val page = render(views.signedOut(SignedOutNotice.APPROVED, owner = true))

        assertEquals("Vous avez approuvé cette offre.", page.selectFirst("#signed-out-title")?.text())
        assertTrue(text(page).contains("Votre décision est enregistrée : les deux mandats sont sous offre."))
        assertTrue(text(page).contains("Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page."))
        assertEquals("Offre enregistrée — Ndopify", page.title())
        assertFalse(page.html().contains("OFF-2026"))
        assertNull(page.selectFirst("[data-offer-header]"))
        assertNull(page.selectFirst("[data-offer-sheet]"))
        assertNull(page.selectFirst("form"))
        assertNull(page.selectFirst("[role=status]"))
        assertNull(page.selectFirst("[data-flash]"))
        assertFalse(page.selectFirst(".confirmation__mark")!!.hasClass("confirmation__mark--refused"))
    }

    @Test
    fun `signed out after the buyer refused shows only the confirmation`() {
        val page = render(views.signedOut(SignedOutNotice.REFUSED, owner = false))

        assertEquals("Vous avez refusé cette offre.", page.selectFirst("#signed-out-title")?.text())
        assertTrue(text(page).contains("Votre agent en est prévenu et peut vous proposer une nouvelle offre."))
        assertTrue(text(page).contains("Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page."))
        assertEquals("Offre enregistrée — Ndopify", page.title())
        assertFalse(page.html().contains("OFF-2026"))
        assertNull(page.selectFirst("[data-offer-header]"))
        assertNull(page.selectFirst("[data-offer-sheet]"))
        assertNull(page.selectFirst("form"))
        assertNull(page.selectFirst("[role=status]"))
        assertNull(page.selectFirst("[data-flash]"))
        assertTrue(page.selectFirst(".confirmation__mark")!!.hasClass("confirmation__mark--refused"))
    }

    @Test
    fun `signed out after the owner refused shows only the confirmation`() {
        val page = render(views.signedOut(SignedOutNotice.REFUSED, owner = true))

        assertEquals("Vous avez refusé cette offre.", page.selectFirst("#signed-out-title")?.text())
        assertTrue(text(page).contains("Votre refus est enregistré : l'agent de l'acheteur en est prévenu."))
        assertTrue(text(page).contains("Vous avez été déconnecté par sécurité. Vous pouvez fermer cette page."))
        assertEquals("Offre enregistrée — Ndopify", page.title())
        assertFalse(page.html().contains("OFF-2026"))
        assertNull(page.selectFirst("[data-offer-header]"))
        assertNull(page.selectFirst("[data-offer-sheet]"))
        assertNull(page.selectFirst("form"))
        assertNull(page.selectFirst("[role=status]"))
        assertNull(page.selectFirst("[data-flash]"))
        assertTrue(page.selectFirst(".confirmation__mark")!!.hasClass("confirmation__mark--refused"))
    }
}
