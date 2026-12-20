package com.wutsi.ndopify.web.ui.listing

import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ImageVariant
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.web.service.TenantFixtures.TENANT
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
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/listing.html` with a real Thymeleaf engine. */
class ListingTemplateTest {
    /** Stands for [ListingController]: puts the given attributes in the model and renders `listing`. */
    @Controller
    class FakeController {
        var attributes: Map<String, Any?> = emptyMap()

        @GetMapping("/listing")
        fun page(model: Model): String {
            attributes.forEach { (key, value) -> model.addAttribute(key, value) }
            return ListingController.VIEW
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

    private val tenant = TENANT.copy(
        name = "Ndopify Cameroun",
        logoUrl = "https://cdn.ndopify.cm/logo.png",
        iconUrl = "https://cdn.ndopify.cm/icon.png",
        publicPortalUrl = "https://www.ndopify.cm",
    )

    private val listing = Listing(
        id = 123,
        listingType = ListingType.RENTAL,
        cityId = 1,
        neighborhoodId = 2,
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.FULLY_FURNISHED,
        rooms = 2,
        bathrooms = 2,
        area = 95,
        parkings = 1,
        waterWell = true,
        price = 175000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        securityDeposit = 2,
        title = "Appartement meublé 2 chambres à Bonapriso",
        summary = "Un bel appartement.",
        description = "Lumineux.\n\nCalme.",
        url = "/douala/bonapriso/listing/123/appartement",
        verifiedAt = Date.from(LocalDate.of(2026, 10, 12).atStartOfDay(ZoneId.of("Africa/Douala")).toInstant()),
        ownershipVerified = true,
    )

    private val images = (1..8).map { ListingImage(id = it.toLong(), url = "https://cdn/$it.jpg", title = "Photo $it") }

    /** A sale in Bonapriso, 250M FCFA, available on 1 December 2026. */
    private val saleListing = listing.copy(
        listingType = ListingType.SALE,
        status = ListingStatus.PUBLISHED,
        propertyType = PropertyType.VILLA,
        rooms = 5,
        price = 250_000_000,
        pricePeriodicityType = PeriodicityType.NONE,
        availableFrom = LocalDate.of(2026, 12, 1),
        title = "Villa 5 chambres à Bonapriso",
        summary = "250M FCFA. Bien audité par Ndopify.",
        url = "/douala/bonapriso/listing/123/villa",
    )

    /** The same sale, with a deposit, an advance, a lease term and a notice period saved before this story. */
    private val staleSaleListing = saleListing.copy(
        securityDeposit = 2,
        advanceRent = 3,
        leaseTerm = 12,
        noticePeriod = 1,
    )

    /** A building sold as a whole: 12 unités on 3 étages, 850 m², with rooms, parking and a water well saved before. */
    private val buildingListing = saleListing.copy(
        propertyType = PropertyType.BUILDING,
        rooms = 6,
        bathrooms = 4,
        parkings = 3,
        area = 850,
        units = 12,
        levels = 3,
        waterMeter = true,
        waterWell = true,
        title = "Immeuble 12 unités à Bonapriso",
        summary = "250M FCFA. Bien audité par Ndopify.",
        url = "/douala/bonapriso/listing/123/immeuble",
    )

    private fun page(listing: Listing = this.listing, images: List<ListingImage> = this.images) = ListingPages.of(
        listing,
        images,
        listOf(Location(id = 1, name = "Douala"), Location(id = 2, name = "Bonapriso")),
        tenant,
        FORMATTER,
        LocalDate.of(2026, 10, 30),
    )

    private fun render(
        page: ListingPage = page(),
        errors: Map<String, String> = emptyMap(),
        form: ListingInterestForm = ListingInterestForm(),
        done: Boolean = false,
        sent: Boolean = false,
        interestMaskedEmail: String? = null,
        confirmationTtlHours: Int? = 72,
    ): Document {
        controller.attributes = mapOf(
            "tenant" to tenant,
            "page" to page,
            "errors" to errors,
            "interestForm" to form,
            "done" to done,
            "sent" to sent,
            "startedAt" to "1800000000000",
            "interestMaskedEmail" to interestMaskedEmail,
            "confirmationTtlHours" to confirmationTtlHours,
        )
        return Jsoup.parse(mvc.perform(get("/listing")).andReturn().response.contentAsString)
    }

    private fun icons(doc: Document) =
        doc.select(".audit-note__list li svg use").map { it.attr("href").removePrefix("#") }

    private fun checkTicks(doc: Document) =
        doc.select(".audit-note__list li").map { it.selectFirst("svg")!!.hasClass("audit-note__check") }

    @Test
    fun `listing content`() {
        val doc = render()

        assertEquals("Appartement meublé 2 chambres à Bonapriso", doc.selectFirst("h1")?.text())
        assertEquals("Appartement meublé 2 chambres à Bonapriso | Ndopify Cameroun", doc.title())
        assertEquals("Un bel appartement.", doc.selectFirst("meta[name=description]")?.attr("content"))
        assertEquals("https://www.ndopify.cm/douala/bonapriso/listing/123/appartement", doc.selectFirst("link[rel=canonical]")?.attr("href"))
        assertEquals("175K FCFA / mois", doc.selectFirst(".price-card__price")?.text())
        // The amount alone in bold: below 640px, the bar's period goes under it
        assertEquals("175K FCFA", doc.selectFirst(".cta-bar__price strong")?.text())
        assertEquals("175K FCFA / mois", doc.selectFirst(".cta-bar__price")?.text())
        assertEquals("Bonapriso, Douala", doc.selectFirst(".listing__location")?.text())
        assertEquals(5, doc.select(".key-facts li").size)
        assertEquals("2 chambres", doc.select(".key-facts li").first()?.text())
        assertEquals(listOf("Lumineux.", "Calme."), doc.select("#description-heading ~ p").map { it.text() })
        assertEquals("Forage", doc.selectFirst(".check-list li")?.text())
        assertEquals("Caution", doc.select(".terms-table th")[1].text())
        assertTrue(doc.select(".terms-table th").none { it.text() == "Commission Ndopify" })
        assertNotNull(doc.selectFirst(".audit-note"))
        assertEquals("https://cdn.ndopify.cm/logo.png", doc.selectFirst("header img")?.attr("src"))
        val ld = doc.selectFirst("script[type=application/ld+json]")!!.data()
        assertTrue(ld.contains("\"@type\": \"Apartment\""))
        assertTrue(ld.contains("\"numberOfRooms\": 2"))
        assertTrue(ld.replace(" ", "").contains("\"floorSize\":{\"@type\":\"QuantitativeValue\",\"value\":95,\"unitCode\":\"MTK\"}"), ld)
        assertFalse(ld.contains("\"geo\""), ld)
    }

    @Test
    fun `the public listing page has no sign-out control`() {
        assertNull(render().selectFirst("header form[action='/logout']"))
    }

    @Test
    fun `the conditions note is neutral`() {
        val doc = render()

        assertTrue(doc.selectFirst(".terms-note")!!.text().contains("Les visites sont organisées par votre agent."))
        assertFalse(doc.text().contains("Pass Visite"))
    }

    @Test
    fun `closed listing`() {
        val doc = render(
            page(
                listing = listing.copy(
                    status = ListingStatus.RENTED,
                    closedAt = Date.from(LocalDate.of(2026, 10, 12).atStartOfDay(ZoneId.of("Africa/Douala")).toInstant()),
                ),
            ),
        )

        assertEquals("Loué le 12 oct. 2026", doc.selectFirst(".listing__badges .badge")?.text())
        assertTrue(doc.selectFirst(".listing__badges .badge")!!.hasClass("badge--warning"))
        assertNull(doc.selectFirst("[data-closed-notice]"))
        assertFalse(doc.body().hasClass("listing-page--closed"))
        assertFalse(doc.selectFirst(".listing__layout")!!.hasClass("listing__layout--closed"))
        assertEquals("175K FCFA / mois", doc.selectFirst(".price-card__price")?.text())
        assertEquals("175K FCFA / mois", doc.selectFirst(".cta-bar__price")?.text())
        assertNull(doc.selectFirst(".terms-table"))
        assertNull(doc.selectFirst(".modal__price"))
    }

    @Test
    fun `closed listing without a closing date`() {
        val doc = render(page(listing = listing.copy(status = ListingStatus.SOLD, closedAt = null)))

        assertEquals("Vendu", doc.selectFirst(".listing__badges .badge")?.text())
        assertNull(doc.selectFirst("[data-closed-notice]"))
        assertEquals("175K FCFA / mois", doc.selectFirst(".price-card__price")?.text())
    }

    @Test
    fun `gallery and photo viewer`() {
        val doc = render()

        assertEquals(5, doc.select(".gallery__item").size)
        assertEquals("https://cdn/1.jpg", doc.selectFirst(".gallery__item--hero")?.attr("href"))
        assertEquals("Photo 1", doc.selectFirst(".gallery__item--hero img")?.attr("alt"))
        assertEquals("Voir les 8 photos", doc.selectFirst(".gallery__all")?.text())
        assertTrue(doc.selectFirst("#listing-photos")!!.data().replace("\\/", "/").contains("https://cdn/8.jpg"))
        assertEquals("https://cdn/1.jpg", doc.selectFirst("meta[property=og:image]")?.attr("content"))
    }

    @Test
    fun `responsive gallery`() {
        val variants = listOf(
            ImageVariant(240, 160, "https://ik/1-240.jpg"),
            ImageVariant(960, 640, "https://ik/1-960.jpg"),
            ImageVariant(2048, 1365, "https://ik/1-2048.jpg"),
        )
        val images = (1..2).map { index ->
            ListingImage(
                id = index.toLong(),
                url = "https://cdn/$index.jpg",
                title = "Photo $index",
                variants = variants,
                socialUrl = "https://ik/1-og.jpg",
            )
        }
        val doc = render(page(images = images))

        val hero = doc.selectFirst(".gallery__item--hero img")!!
        assertEquals("https://ik/1-960.jpg", hero.attr("src"))
        assertEquals("https://ik/1-240.jpg 240w, https://ik/1-960.jpg 960w, https://ik/1-2048.jpg 2048w", hero.attr("srcset"))
        assertEquals("(min-width: 768px) 62vw, 88vw", hero.attr("sizes"))
        assertEquals("960", hero.attr("width"))
        assertEquals("640", hero.attr("height"))
        assertEquals("high", hero.attr("fetchpriority"))
        assertEquals("", hero.attr("loading"))
        assertEquals("https://ik/1-2048.jpg", doc.selectFirst(".gallery__item--hero")!!.attr("href"))
        assertEquals("https://ik/1-og.jpg", doc.selectFirst("meta[property=og:image]")?.attr("content"))
        assertTrue(doc.selectFirst("#listing-photos")!!.data().replace("\\/", "/").contains("https://ik/1-2048.jpg"))

        val tile = doc.select(".gallery__item")[1].selectFirst("img")!!
        assertEquals("(min-width: 768px) 31vw, 88vw", tile.attr("sizes"))
        assertEquals("lazy", tile.attr("loading"))
        assertEquals("", tile.attr("fetchpriority"))
    }

    @Test
    fun `no "see all" link with 5 photos or less`() {
        val doc = render(page(images = images.take(3)))

        assertEquals(3, doc.select(".gallery__item").size)
        assertNull(doc.selectFirst(".gallery__all"))
    }

    @Test
    fun `no gallery without photo`() {
        val doc = render(page(images = emptyList()))

        assertNull(doc.selectFirst(".gallery"))
        assertEquals("https://cdn.ndopify.cm/logo.png", doc.selectFirst("meta[property=og:image]")?.attr("content"))
    }

    @Test
    fun `sections left out when empty`() {
        val doc = render(page(listing.copy(description = null, waterWell = false, verifiedAt = null, landmark = null)))

        assertNull(doc.selectFirst("#description-heading"))
        assertNull(doc.selectFirst("#amenities-heading"))
        assertNull(doc.selectFirst(".audit-note"))
    }

    @Test
    fun `the audit note lists what was checked`() {
        val doc = render()

        assertEquals("Propriété auditée par Ndopify le 12 oct. 2026.", doc.selectFirst(".audit-note > div > p")?.text())
        assertEquals(
            listOf(
                "Un agent a visité le bien.",
                "Position GPS contrôlée sur place.",
                "Identité du propriétaire vérifiée.",
                "Titre de propriété vérifié.",
                "Ndopify ne consulte pas le registre foncier.",
            ),
            doc.select(".audit-note__list li").map { it.text() },
        )
        assertEquals(listOf("i-check", "i-check", "i-check", "i-check", "i-info"), icons(doc))
        assertEquals(listOf(true, true, true, true, false), checkTicks(doc))
    }

    @Test
    fun `an owner verified at publication is the success state`() {
        val doc = render()

        assertEquals("Propriété auditée", doc.selectFirst(".listing__badges .badge--success")?.text())
        val note = doc.selectFirst(".audit-note")!!
        assertTrue(note.classNames().contains("audit-note"))
        assertFalse(note.classNames().contains("audit-note--warning"))
    }

    @Test
    fun `an owner not verified is the warning state, in words`() {
        val doc = render(page(listing = listing.copy(ownershipVerified = false)))

        val badge = doc.selectFirst(".listing__badges .badge--warning")!!
        assertEquals("Propriété auditée, propriétaire non vérifié", badge.text())
        val note = doc.selectFirst(".audit-note")!!
        assertTrue(note.classNames().contains("audit-note--warning"))
        assertEquals(
            listOf(
                "Un agent a visité le bien.",
                "Position GPS contrôlée sur place.",
                "Identité du propriétaire non vérifiée.",
                "Titre de propriété non vérifié.",
                "Ndopify ne consulte pas le registre foncier.",
            ),
            note.select(".audit-note__list li").map { it.text() },
        )
        assertEquals(listOf("i-check", "i-check", "i-alert", "i-alert", "i-info"), icons(doc))
        assertEquals(listOf(true, true, false, false, false), checkTicks(doc))
    }

    @Test
    fun `a listing never audited has neither badge nor note`() {
        val doc = render(page(listing = listing.copy(verifiedAt = null)))

        assertTrue(doc.select(".listing__badges .badge--success, .listing__badges .badge--warning").isEmpty())
        assertTrue(doc.select(".audit-note").isEmpty())
    }

    @Test
    fun `description is escaped`() {
        val doc = render(page(listing.copy(description = "<b>x</b>")))

        assertEquals("<b>x</b>", doc.selectFirst("#description-heading ~ p")?.text())
        assertNull(doc.selectFirst("#description-heading ~ p b"))
    }

    @Test
    fun `a published listing shows the contact call to action`() {
        val doc = render()

        val card = doc.selectFirst(".price-card__cta")!!
        assertEquals("Contacter l'agent", card.text())
        assertEquals("#visit", card.attr("href"))
        assertTrue(card.hasAttr("data-modal-open"))
        assertEquals("Contacter l'agent", doc.selectFirst(".cta-bar__actions a")?.text())
        assertEquals(
            "Un agent vous contacte sous 24 h pour organiser la visite.",
            doc.selectFirst(".price-card__hint")?.text(),
        )
        assertEquals("Contacter l'agent", doc.selectFirst("#visit-title")?.text())
        val drawerLink = doc.selectFirst("#ask .chat__disclaimer a")!!
        assertEquals("Contacter l'agent", drawerLink.text())
        assertEquals("#visit", drawerLink.attr("href"))
        assertTrue(drawerLink.hasAttr("data-modal-open"))
    }

    @Test
    fun `a closed listing shows no call to action`() {
        val doc = render(page(listing = listing.copy(status = ListingStatus.SOLD)))

        assertNull(doc.selectFirst(".price-card__cta"))
        assertNull(doc.selectFirst(".cta-bar__actions"))
        assertNull(doc.selectFirst(".price-card__hint"))
    }

    @Test
    fun `under offer listing shows the state and keeps the visit action`() {
        val doc = render(page(listing = listing.copy(underOffer = true)))

        assertEquals("Sous offre", doc.selectFirst(".alert .alert__title")?.text())
        assertEquals(
            "Une offre a été acceptée par le propriétaire. L'annonce reste visible et les visites continuent ; " +
                "aucune nouvelle offre n'est acceptée.",
            doc.selectFirst(".alert p:not(.alert__title)")?.text(),
        )
        assertEquals("Sous offre", doc.selectFirst(".price-card__status .badge")?.text())
        assertEquals(
            "Une offre a été acceptée. L'annonce reste visible et visitable ; aucune nouvelle offre n'est acceptée.",
            doc.selectFirst(".price-card__note")?.text(),
        )
        assertEquals("Sous offre", doc.selectFirst(".cta-bar .badge")?.text())
        assertEquals("Appartement meublé 2 chambres à Bonapriso — Sous offre | Ndopify Cameroun", doc.title())
        assertEquals(
            "Appartement meublé 2 chambres à Bonapriso — Sous offre",
            doc.selectFirst("meta[property=og:title]")?.attr("content"),
        )
        assertEquals("175K FCFA / mois", doc.selectFirst(".price-card__price")?.text())
        assertEquals("Contacter l'agent", doc.selectFirst(".price-card__cta")?.text())
        assertNotNull(doc.selectFirst("#visit form[action='/listings/123/interest']"))
        // The alert is read before the listing's sections (document order, A11Y-1)
        assertTrue(
            doc.selectFirst(".alert")!!.elementSiblingIndex() <
                doc.selectFirst(".key-facts")!!.elementSiblingIndex(),
        )
    }

    @Test
    fun `listing not under offer has no state and no notice`() {
        val doc = render()

        assertNull(doc.selectFirst("main .alert"))
        assertNull(doc.selectFirst(".price-card__status"))
        assertNull(doc.selectFirst(".price-card__note"))
        assertNull(doc.selectFirst(".cta-bar .badge"))
        assertEquals("Appartement meublé 2 chambres à Bonapriso | Ndopify Cameroun", doc.title())
    }

    @Test
    fun `closed listing keeps its closed state and no under-offer notice`() {
        val doc = render(
            page(
                listing = listing.copy(
                    underOffer = true,
                    status = ListingStatus.RENTED,
                    closedAt = Date.from(LocalDate.of(2026, 10, 12).atStartOfDay(ZoneId.of("Africa/Douala")).toInstant()),
                ),
            ),
        )

        assertEquals("Loué le 12 oct. 2026", doc.selectFirst(".listing__badges .badge")?.text())
        assertNull(doc.selectFirst("main .alert"))
        assertNull(doc.selectFirst(".price-card__status"))
        assertNull(doc.selectFirst(".price-card__note"))
        assertNull(doc.selectFirst(".price-card__cta"))
    }

    @Test
    fun `the visit form posts to the listing interest endpoint`() {
        val doc = render()
        val form = doc.selectFirst("form[data-listing-interest-form]")!!

        assertEquals("/listings/123/interest", form.attr("action"))
        assertEquals("post", form.attr("method"))
        assertEquals(
            listOf("firstName", "lastName", "email", "whatsappNumber", "movingPeriod", "startedAt", "website"),
            form.select("input[name]").map { it.attr("name") }.distinct(),
        )
        assertEquals("hidden", form.selectFirst("input[name=startedAt]")!!.attr("type"))
        assertEquals(3, form.select("input[name=movingPeriod]").size)
        assertEquals("whatsappNumber", form.selectFirst("[data-phone-name]")?.attr("data-phone-name"))
        assertNull(form.selectFirst("[name=website]")?.attr("tabindex")?.takeIf { it != "-1" })
        // A slot can't be promised before an agent and a signed mandate: no day, time nor visit type
        assertTrue(form.select("[name=visitDate], [name=visitTime], [name=visitType]").isEmpty())
    }

    @Test
    fun `a failed post re-opens the popup with the errors`() {
        val doc = render(
            errors = mapOf("firstName" to "Indiquez votre prénom."),
            form = ListingInterestForm(firstName = "  "),
        )

        assertTrue(doc.selectFirst("#visit")!!.hasClass("is-open"))
        assertEquals("Indiquez votre prénom.", doc.selectFirst("#visit .field-error")?.text())
    }

    @Test
    fun `a refused e-mail flags the popup's e-mail field`() {
        val doc = render(errors = mapOf("email" to "Cette adresse email n'est pas valide."))

        assertTrue(doc.selectFirst("#visit")!!.hasClass("is-open"))
        val email = doc.selectFirst("#email")!!
        assertEquals("true", email.attr("aria-invalid"))
        assertEquals("email-error", email.attr("aria-describedby"))
        assertEquals("Cette adresse email n'est pas valide.", doc.selectFirst("#email-error")?.text())
        assertFalse(doc.selectFirst("#visit")!!.text().contains("Votre demande n'a pas pu être envoyée"))
    }

    @Test
    fun `the confirmation replaces the form`() {
        val doc = render(done = true, interestMaskedEmail = "ra•••@gmail.com")

        assertTrue(doc.selectFirst("form[data-listing-interest-form]")!!.hasAttr("hidden"))
        val done = doc.selectFirst("[data-listing-interest-done]")!!
        assertFalse(done.hasAttr("hidden"))
        assertTrue(done.text().contains("Merci, votre demande est enregistrée"))
        assertTrue(done.text().contains("Elle part aux agents dès que vous confirmez votre adresse"))
        val alert = assertNotNull(done.selectFirst(".alert.alert--info"))
        assertTrue(alert.text().contains("Vérifiez votre adresse e-mail"))
        assertTrue(alert.text().contains("Ouvrez l'e-mail envoyé à"))
        assertEquals("ra•••@gmail.com", alert.selectFirst("strong")?.text())
        assertTrue(alert.text().contains("72"))
        assertTrue(alert.text().contains("votre demande expire"))
    }

    @Test
    fun `the confirmation takes its window from the server response`() {
        val doc = render(done = true, interestMaskedEmail = "ra•••@gmail.com", confirmationTtlHours = 48)

        val alert = assertNotNull(doc.selectFirst("[data-listing-interest-done] .alert.alert--info"))
        assertTrue(alert.text().contains("48"))
        assertFalse(alert.text().contains("72"))
    }

    @Test
    fun `the sent-directly confirmation never mentions a confirmation e-mail`() {
        val doc = render(sent = true, interestMaskedEmail = "ra•••@gmail.com")

        val sent = doc.selectFirst("[data-listing-interest-sent]")!!
        assertFalse(sent.hasAttr("hidden"))
        assertTrue(sent.text().contains("Merci, votre demande est envoyée"))
        assertTrue(sent.text().contains("Vous n'avez rien à confirmer"))
        assertTrue(sent.text().contains("transmise aux agents"))
        assertFalse(sent.text().contains("Vérifiez votre adresse e-mail"))
        assertTrue(doc.selectFirst("[data-listing-interest-done]")!!.hasAttr("hidden"))
    }

    @Test
    fun `the confirmation has no steps`() {
        val doc = render(done = true, interestMaskedEmail = "ra•••@gmail.com")

        assertTrue(doc.select(".interest-done__steps").isEmpty())
        assertTrue(doc.selectFirst("[data-listing-interest-done]")!!.select("ol, li").isEmpty())
    }

    @Test
    fun `no link to the prototype`() {
        val doc = render()

        assertTrue(doc.select("[href$=.html], [src$=.html]").isEmpty())
    }

    @Test
    fun `a sale listing page speaks of a bien`() {
        val doc = render(page(listing = saleListing))

        assertEquals("À vendre", doc.selectFirst(".listing__badges .badge")?.text())
        assertEquals("Propriété auditée", doc.selectFirst(".listing__badges .badge--success")?.text())
        assertEquals("250M FCFA", doc.selectFirst(".price-card__price")?.text())
        assertEquals("250M FCFA", doc.selectFirst(".cta-bar__price")?.text())
        assertEquals(listOf("Disponible le 01 déc. 2026"), doc.select(".price-card__terms li").map { it.text() })
        assertEquals("Prix et conditions", doc.selectFirst("#terms-heading")?.text())
        assertEquals(listOf("Prix", "Disponible"), doc.select(".terms-table th").map { it.text() })
        assertEquals("À propos de ce bien", doc.selectFirst("#description-heading")?.text())
        assertEquals("Photos du bien", doc.selectFirst(".gallery")?.attr("aria-label"))
        assertEquals("Photos du bien", doc.selectFirst(".lightbox")?.attr("aria-label"))
        assertTrue(doc.selectFirst(".audit-note")!!.text().contains("Propriété auditée par Ndopify le "))
        assertFalse(doc.selectFirst(".audit-note")!!.text().contains("Ndopify vérifie l'agent, pas les documents du bien"))
        assertEquals("Quand souhaitez-vous acheter ?", doc.selectFirst("#moving-period-label")?.text())
                assertFalse(doc.selectFirst(".listing__content")!!.text().contains("logement"))
    }

    @Test
    fun `AC3 - a rental listing page speaks of a bien`() {
        val doc = render()
        val content = doc.selectFirst(".listing__content")!!

        assertEquals("Un agent a visité le bien.", doc.selectFirst(".audit-note__list li")?.text())
        assertEquals("À propos de ce bien", doc.selectFirst("#description-heading")?.text())
        assertEquals("Photos du bien", doc.selectFirst(".gallery")?.attr("aria-label"))
        assertEquals("Photos du bien", doc.selectFirst(".lightbox")?.attr("aria-label"))
        assertEquals("Conditions de location du bien", doc.selectFirst(".terms-table caption")?.text())
        assertEquals("Une question sur ce bien ?", doc.selectFirst("#ask-title")?.text())
        assertTrue(
            doc.selectFirst("#ask .chat__msg--bot")!!.text().contains(
                "Bonjour ! Je connais tous les détails de ce bien : loyer, conditions, équipements, quartier… " +
                    "Que voulez-vous savoir ?",
            ),
        )
        assertFalse(content.text().contains("logement"))
    }

    @Test
    fun `a sale listing with a stored rental term renders none of it`() {
        val doc = render(page(listing = staleSaleListing))

        assertEquals(listOf("Prix", "Disponible"), doc.select(".terms-table th").map { it.text() })
        assertEquals(listOf("250M FCFA", "À partir du 01 déc. 2026"), doc.select(".terms-table td").map { it.text() })
        assertEquals(listOf("Disponible le 01 déc. 2026"), doc.select(".price-card__terms li").map { it.text() })
        listOf("Loyer", "Caution", "Avance sur loyer", "Durée du bail", "Préavis").forEach { term ->
            assertFalse(doc.selectFirst(".listing__content")!!.text().contains(term), term)
            assertFalse(doc.selectFirst(".price-card")!!.text().contains(term), term)
            assertFalse(doc.selectFirst("#visit")!!.text().contains(term), term)
        }
    }

    @Test
    fun `a sale listing with a stored furniture type shows none`() {
        val sale = render(page(listing = staleSaleListing))

        assertFalse(sale.text().contains("Meublé"))
        assertFalse(sale.text().contains("Ameublement"))

        val rental = render()
        assertTrue(rental.select(".key-facts li").any { it.text() == "Meublé" })
        assertTrue(rental.select("dt").any { it.text() == "Ameublement" })
    }

    @Test
    fun `a sold sale listing offers no interest form`() {
        val doc = render(
            page(
                listing = saleListing.copy(
                    status = ListingStatus.SOLD,
                    closedAt = Date.from(LocalDate.of(2026, 10, 12).atStartOfDay(ZoneId.of("Africa/Douala")).toInstant()),
                ),
            ),
        )

        assertEquals("Vendu le 12 oct. 2026", doc.selectFirst(".listing__badges .badge")?.text())
        assertNull(doc.selectFirst("#visit"))
        assertNull(doc.selectFirst("form[data-listing-interest-form]"))
        assertNull(doc.selectFirst(".price-card__cta"))
        assertNull(doc.selectFirst(".cta-bar__actions"))
        assertNull(doc.selectFirst("#moving-period-label"))
    }

    @Test
    fun `a sold rental listing keeps the interest form markup`() {
        val doc = render(
            page(
                listing = listing.copy(
                    status = ListingStatus.RENTED,
                    closedAt = Date.from(LocalDate.of(2026, 10, 12).atStartOfDay(ZoneId.of("Africa/Douala")).toInstant()),
                ),
            ),
        )

        assertEquals("Loué le 12 oct. 2026", doc.selectFirst(".listing__badges .badge")?.text())
        assertNotNull(doc.selectFirst("#visit"))
        assertNotNull(doc.selectFirst("form[data-listing-interest-form]"))
    }

    @Test
    fun `a published sale listing keeps its interest form`() {
        val doc = render(page(listing = saleListing))

        assertNotNull(doc.selectFirst("#visit"))
        assertNotNull(doc.selectFirst("form[data-listing-interest-form]"))
        assertEquals("Quand souhaitez-vous acheter ?", doc.selectFirst("#moving-period-label")?.text())
        assertEquals("Envoyer ma demande", doc.selectFirst("form[data-listing-interest-form] button[type=submit]")?.text())
    }

    @Test
    fun `a sold building's page reads its units and its levels, without bathrooms nor amenities`() {
        val doc = render(page(listing = buildingListing))

        assertEquals(listOf("12 unités", "3 étages", "850 m²"), doc.select(".key-facts li").map { it.text() })
        assertEquals(
            listOf(
                "Type de bien" to "Immeuble",
                "Unités" to "12",
                "Étages" to "3",
                "Surface" to "850 m²",
            ),
            doc.select(".spec-list div").map { it.selectFirst("dt")!!.text() to it.selectFirst("dd")!!.text() },
        )
        assertNull(doc.selectFirst("#amenities-heading"))
        assertFalse(doc.selectFirst(".listing__content")!!.text().contains("salles de bains"))
        assertFalse(doc.selectFirst(".listing__content")!!.text().contains("parkings"))
    }

    @Test
    fun `AC7 - the listing sections are section blocks in one section list`() {
        val page = render()
        val list = page.selectFirst(".listing__content > .section-list")!!
        assertTrue(list.select("section.section").isNotEmpty())
        assertTrue(page.select(".listing__section").isEmpty())
        assertEquals("section", page.selectFirst("#description-heading")?.parent()?.className())
    }
}
