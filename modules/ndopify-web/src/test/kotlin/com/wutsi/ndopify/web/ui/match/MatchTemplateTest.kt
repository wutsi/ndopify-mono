package com.wutsi.ndopify.web.ui.match

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.party.dto.Party
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitSummary
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.web.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.web.service.TenantFixtures.TENANT
import com.wutsi.ndopify.web.ui.visit.VisitSlots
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/match.html` with a real Thymeleaf engine. */
class MatchTemplateTest {
    /** Stands for [MatchController]: puts the given attributes in the model and renders `match`. */
    @Controller
    class FakeController {
        var attributes: Map<String, Any?> = emptyMap()

        @GetMapping("/match")
        fun page(model: Model): String {
            attributes.forEach { (key, value) -> model.addAttribute(key, value) }
            return MatchController.VIEW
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

    private val tenant = TENANT.copy(name = "Ndopify Cameroun", logoUrl = "https://cdn.ndopify.cm/logo.png")

    private val match = Match(
        id = 12,
        mandateId = 7,
        listingId = 123,
        status = MatchStatus.PROPOSED,
        priceScore = 1.0,
        distanceKm = 0.0,
        missingAmenities = listOf("generatorSet"),
    )
    private val mandate = Mandate(
        id = 7,
        cityId = 1,
        neighborhoodIds = listOf(5),
        propertyType = PropertyType.APARTMENT,
        rooms = "3",
        generatorSet = true,
        price = Money(250000, "XAF", PeriodicityType.MONTHLY),
    )
    private val agent = Agent(id = 3, party = Party(firstName = "Serge", lastName = "Ngono"), whatsappNumber = "+237677000111")
    private val listing = Listing(
        id = 123,
        status = ListingStatus.PUBLISHED,
        cityId = 1,
        neighborhoodId = 5,
        propertyType = PropertyType.APARTMENT,
        rooms = 3,
        price = 240000,
        currencyCode = "XAF",
        pricePeriodicityType = PeriodicityType.MONTHLY,
        securityDeposit = 2,
        title = "Appartement 3 chambres à Bonapriso",
        description = "Lumineux.",
        agentRemarks = "Propriétaire pressé de louer",
    )
    private val images = (1..3).map { ListingImage(id = it.toLong(), url = "https://cdn/$it.jpg", title = "Photo $it") }

    /** A SALE SEARCH: a villa for a buyer, 250M FCFA, no periodicity. */
    private val saleMandate = mandate.copy(
        listingType = ListingType.SALE,
        propertyType = PropertyType.VILLA,
        rooms = "4",
        price = Money(250_000_000, "XAF", PeriodicityType.NONE),
        movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
    )

    /** The villa proposed to that buyer. */
    private val saleListing = listing.copy(
        listingType = ListingType.SALE,
        propertyType = PropertyType.VILLA,
        rooms = 4,
        price = 240_000_000,
        pricePeriodicityType = PeriodicityType.NONE,
        availableFrom = LocalDate.of(2026, 12, 1),
        title = "Villa 4 chambres à Bonapriso",
    )

    /** A building SALE SEARCH: 12 unités on 3 étages, no rooms. */
    private val buildingMandate = saleMandate.copy(
        propertyType = PropertyType.BUILDING,
        rooms = null,
        units = 12,
        levels = 3,
    )

    /** The building proposed to that buyer. */
    private val buildingListing = saleListing.copy(
        propertyType = PropertyType.BUILDING,
        rooms = null,
        bathrooms = 4,
        parkings = 3,
        area = 850,
        units = 12,
        levels = 3,
        availableFrom = null,
        waterWell = true,
        title = "Immeuble 12 unités à Bonapriso",
    )

    private fun page(
        status: MatchStatus = MatchStatus.PROPOSED,
        listing: Listing? = this.listing,
        agent: Agent = this.agent,
        mandate: Mandate = this.mandate,
        scores: Match = this.match,
        answer: String? = null,
        visitPanel: VisitPanel? = null,
        visitFlash: String? = null,
        fresh: Boolean = false,
    ): MatchPage {
        // `fresh`: right after accepting (the confirmation popup, no flash); otherwise an open visit stands in, so the
        // accepted answer keeps its flash
        val standIn = if (fresh) null else VisitSummary(id = 99, status = VisitStatus.REQUESTED, type = VisitType.ON_SITE)
        val built = MatchPages.of(
            scores.copy(status = status),
            mandate,
            agent,
            listing,
            images,
            listOf(Location(id = 1, name = "Douala"), Location(id = 5, name = "Bonapriso")),
            tenant,
            FORMATTER,
            LocalDate.of(2026, 10, 31),
            answer,
            openVisit = standIn,
        )
        return built.copy(visit = visitPanel, visitFlash = visitFlash)
    }

    private fun html(page: MatchPage = page()): String {
        controller.attributes = mapOf("tenant" to tenant, "page" to page)
        return mvc.perform(get("/match")).andReturn().response.contentAsString
    }

    private fun render(page: MatchPage = page()): Document = Jsoup.parse(html(page))

    @Test
    fun `the header offers a sign-out form`() {
        val form = assertNotNull(render().selectFirst("header form[action='/logout']"))

        assertEquals("post", form.attr("method"))
        assertEquals("Déconnexion", form.selectFirst("button")?.text())
    }

    private fun answers(doc: Document) =
        doc.select("[data-answer], [data-bar-answer]").map { it.attr("data-answer").ifEmpty { it.attr("data-bar-answer") } }.distinct()

    @Test
    fun proposal() {
        val doc = render()

        assertEquals("Serge vous propose ce bien", doc.selectFirst("#proposal-title")?.text())
        assertEquals(
            "Pour votre recherche : appartement 3 chambres à Bonapriso, jusqu'à 250K FCFA / mois.",
            doc.selectFirst(".proposal__subtitle")?.text(),
        )
        assertEquals("SN", doc.selectFirst(".proposal__avatar")?.text())
        assertEquals(
            listOf("À Bonapriso, le quartier que vous cherchez", "240K FCFA / mois, dans votre budget"),
            doc.select(".proposal__fit li").map { it.text() },
        )
        assertEquals("Serge vous propose ce bien | Ndopify Cameroun", doc.title())
        assertEquals("noindex, nofollow", doc.selectFirst("meta[name=robots]")?.attr("content"))
        assertEquals("no-referrer", doc.selectFirst("meta[name=referrer]")?.attr("content"))
        assertEquals("https://cdn.ndopify.cm/logo.png", doc.selectFirst("header img")?.attr("src"))
    }

    @Test
    fun `amenities in the why section separate matched and missing`() {
        val doc = render(page(mandate = mandate.copy(waterTank = true, securedFenced = true)))

        assertEquals("Équipements recherchés", doc.selectFirst(".proposal__amenities-title")?.text())
        val items = doc.select(".proposal__why .criteria-list li")
        assertEquals(
            listOf("Réservoir d'eau, présent", "Groupe électrogène absent", "Clôturé et sécurisé, présent"),
            items.map { it.text() },
        )
        assertEquals("#i-check", items[0].selectFirst("use")?.attr("href"))
        assertEquals("#i-close", items[1].selectFirst("use")?.attr("href"))
        assertEquals("#i-check", items[2].selectFirst("use")?.attr("href"))
        assertNull(doc.selectFirst(".proposal__criteria"))
    }

    @Test
    fun listing() {
        val doc = render()

        assertEquals("Appartement 3 chambres à Bonapriso", doc.selectFirst("h1")?.text())
        assertEquals("Bonapriso, Douala", doc.selectFirst(".listing__location")?.text())
        assertEquals(3, doc.select(".gallery__item").size)
        assertEquals("240K FCFA / mois", doc.selectFirst(".price-card__price")?.text())
        assertEquals("240K FCFA / mois", doc.selectFirst(".cta-bar__price")?.text())
        assertEquals("Lumineux.", doc.selectFirst("#description-heading ~ p")?.text())
        assertEquals("Serge Ngono", doc.selectFirst(".agent-card__name")?.text())
        assertEquals("https://wa.me/237677000111", doc.selectFirst(".agent-card a")?.attr("href"))
        assertTrue(doc.selectFirst("#listing-photos")!!.data().replace("\\/", "/").contains("https://cdn/3.jpg"))
    }

    @Test
    fun `AC4 AC5 - a fee-carrying mandate states no fee on the match page, the visit form or the popup`() {
        val form = VisitPanel(
            open = null,
            form = VisitForm(
                days = VisitSlots.days(LocalDate.of(2026, 10, 31), FORMATTER),
                times = VisitSlots.times(),
                contact = "Sandrine",
                video = false,
            ),
        )
        val noFee = mandate.copy(status = MandateStatus.APPROVED, visitFee = Money(5000, "XAF"))
        val accepted = render(page(MatchStatus.ACCEPTED, mandate = noFee, visitPanel = form))

        assertEquals("Les visites sont organisées par votre agent.", accepted.selectFirst(".terms-note")!!.text())
        assertEquals(
            "Serge vous confirme la date par e-mail.",
            accepted.selectFirst(".answer[data-answer=ACCEPTED] .price-card__hint")!!.text(),
        )
        assertNull(accepted.selectFirst("#visit .visit-request__fee"))
        assertFalse(accepted.text().lowercase().contains("frais de visite"))
        assertFalse(accepted.text().contains("Pass Visite"))

        val fresh = render(page(MatchStatus.ACCEPTED, answer = "accepted", fresh = true, mandate = noFee))
        val popup = fresh.selectFirst("#accepted")!!
        assertNull(popup.selectFirst(".visit-request__fee"))
        assertFalse(popup.text().lowercase().contains("frais de visite"))
        assertEquals("C'est noté, Serge est prévenu", popup.selectFirst("#accepted-title")?.text())
        assertEquals("Planifier une visite", popup.selectFirst("a[data-modal-open]")?.text())
        assertEquals("Fermer", popup.select("a[data-modal-close]").last()?.text())
    }

    @Test
    fun `AC7 - the rest of the match page is unchanged without JavaScript`() {
        val form = VisitForm(VisitSlots.days(LocalDate.of(2026, 10, 31), FORMATTER), VisitSlots.times(), "Sandrine", false)
        val doc = render(page(MatchStatus.ACCEPTED, visitPanel = VisitPanel(null, form)))

        assertEquals("Serge vous propose ce bien", doc.selectFirst("#proposal-title")?.text())
        assertNotNull(doc.selectFirst("#visit form[action='/match/12/visit']"))
        assertEquals("Envoyer la demande", doc.selectFirst("#visit button[type=submit]")?.text())
        assertEquals("Demander une visite", doc.selectFirst(".answer[data-answer=ACCEPTED] a[data-modal-open]")?.text())
    }

    @Test
    fun pending() {
        val doc = render()

        assertEquals(listOf("PENDING"), answers(doc))
        assertEquals("post", doc.selectFirst("form[action=/match/12/accept]")?.attr("method"))
        val reject = doc.selectFirst("#reject form[action=/match/12/reject]")
        assertNotNull(reject)
        assertEquals("post", reject.attr("method"))
        assertEquals(
            listOf("PRICE", "LOCATION", "SIZE", "AMENITIES", "AVAILABILITY", "OTHER"),
            reject.select("input[name=reason]").map { it.attr("value") },
        )
        assertTrue(reject.select("input[name=reason]").all { it.hasAttr("required") })
        assertEquals("500", reject.selectFirst("textarea[name=comment]")?.attr("maxlength"))
        // The price card's two answers, and the #answer popup's below 1024px
        assertEquals(2, doc.select("form[action=/match/12/accept]").size)
        assertEquals("#answer", doc.selectFirst(".cta-bar__actions a")?.attr("href"))
        assertNotNull(doc.selectFirst("#answer"))
        assertEquals(2, doc.select("a[href=#reject]").size)
        assertNull(doc.selectFirst("[data-state-badge]"))
        assertNull(doc.selectFirst(".proposal-flash"))
        assertNull(doc.selectFirst("[data-share]"))
    }

    @Test
    fun `says the agent got the answer`() {
        val rejected = render(page(MatchStatus.REJECTED, answer = "rejected"))
        assertEquals("C'est noté : vous avez refusé ce bien, votre agent est prévenu.", rejected.selectFirst(".proposal-flash")?.text())
        assertEquals(
            "Serge est prévenu et continue de chercher pour vous : il vous enverra d'autres biens.",
            rejected.select("[data-answer=REJECTED] p")[1].text(),
        )
        val accepted = render(page(MatchStatus.ACCEPTED, answer = "accepted"))
        assertEquals("C'est noté : ce bien vous intéresse, votre agent est prévenu.", accepted.selectFirst(".proposal-flash")?.text())
    }

    @Test
    fun accepted() {
        val doc = render(page(MatchStatus.ACCEPTED, answer = "accepted"))

        assertEquals(listOf("ACCEPTED"), answers(doc))
        assertTrue(doc.select("main form").isEmpty())
        assertNull(doc.selectFirst("#answer"))
        assertNull(doc.selectFirst("#reject"))
        assertEquals("Vous intéresse", doc.selectFirst("[data-state-badge]")?.text())
        assertEquals("C'est noté : ce bien vous intéresse, votre agent est prévenu.", doc.selectFirst(".proposal-flash")?.text())
        assertEquals("Contacter Serge sur WhatsApp", doc.selectFirst("[data-next-step] a")?.text())
    }

    @Test
    fun `accepted - next step asks for a visit`() {
        val doc = render(
            page(
                MatchStatus.ACCEPTED,
                answer = "accepted",
                visitPanel = VisitPanel(
                    open = null,
                    form = VisitForm(
                        days = VisitSlots.days(LocalDate.of(2026, 10, 31), FORMATTER),
                        times = VisitSlots.times(),
                        contact = "Sandrine",
                        video = false,
                    ),
                ),
            ),
        )

        assertEquals("C'est noté : ce bien vous intéresse, votre agent est prévenu.", doc.selectFirst(".proposal-flash")?.text())
        val next = doc.selectFirst(".proposal [data-next-step]")
        assertNotNull(next)
        assertEquals("#visit", next.selectFirst("a[data-modal-open]")?.attr("href"))
        assertEquals("Demander une visite", next.selectFirst("a[data-modal-open]")?.text())
    }

    @Test
    fun `accepted - next step persists without the flash`() {
        val doc = render(
            page(
                MatchStatus.ACCEPTED,
                visitPanel = VisitPanel(
                    open = null,
                    form = VisitForm(
                        days = VisitSlots.days(LocalDate.of(2026, 10, 31), FORMATTER),
                        times = VisitSlots.times(),
                        contact = "Sandrine",
                        video = false,
                    ),
                ),
            ),
        )

        assertNull(doc.selectFirst(".proposal-flash"))
        assertEquals("#visit", doc.selectFirst("[data-next-step] a[data-modal-open]")?.attr("href"))
    }

    @Test
    fun `accepted - next step opens the visit`() {
        val doc = render(
            page(
                MatchStatus.ACCEPTED,
                visitPanel = VisitPanel(
                    open = OpenVisit(9, "Sur place", "Sur place · samedi 7 novembre 2026 à 10:30", VisitStatus.REQUESTED),
                    form = null,
                ),
            ),
        )

        val next = doc.selectFirst("[data-next-step]")!!
        assertEquals("/visits/9", next.selectFirst("a")?.attr("href"))
        assertEquals("Voir ma visite", next.selectFirst("a")?.text())
    }

    @Test
    fun `accepted - visit request popup`() {
        val doc = render(page(MatchStatus.ACCEPTED, visitPanel = VisitPanel(open = null, form = VisitForm(
            days = VisitSlots.days(LocalDate.of(2026, 10, 31), FORMATTER),
            times = VisitSlots.times(),
            contact = "Sandrine Eboa · WhatsApp +237699887766",
            video = true,
        ))))

        assertEquals("post", doc.selectFirst("#visit form")?.attr("method"))
        assertEquals("/match/12/visit", doc.selectFirst("#visit form")?.attr("action"))
        assertEquals(7, doc.select("#visit input[name=visitDate]").size)
        assertEquals("2026-11-01", doc.selectFirst("#visit input[name=visitDate]")?.attr("value"))
        assertEquals(25, doc.select("#visit-time option[value~=.+]").size)
        assertEquals(listOf("ON_SITE", "VIDEO"), doc.select("#visit input[name=type]").map { it.attr("value") })
        assertEquals("Sandrine Eboa · WhatsApp +237699887766", doc.selectFirst(".visit-request__contact")?.text())
        assertEquals("visit-note", doc.selectFirst("#visit textarea")?.attr("id"))
        assertEquals("Demander une visite", doc.selectFirst(".answer[data-answer=ACCEPTED] .btn")?.text())
    }

    @Test
    fun `accepted - no video without whatsapp`() {
        val doc = render(page(MatchStatus.ACCEPTED, visitPanel = VisitPanel(
            open = null,
            form = VisitForm(
                days = VisitSlots.days(LocalDate.of(2026, 10, 31), FORMATTER),
                times = VisitSlots.times(),
                contact = "Sandrine",
                video = false,
            ),
        )))

        assertEquals(listOf("ON_SITE"), doc.select("#visit input[name=type]").map { it.attr("value") })
    }

    @Test
    fun `accepted - open visit`() {
        val doc = render(page(MatchStatus.ACCEPTED, visitPanel = VisitPanel(
            open = OpenVisit(9, "Sur place", "Sur place · samedi 7 novembre 2026 à 10:30", VisitStatus.REQUESTED),
            form = null,
        )))

        assertEquals("Voir ma visite", doc.selectFirst(".answer__visit a")?.text())
        assertEquals("/visits/9", doc.selectFirst(".answer__visit a")?.attr("href"))
        assertEquals("Visite demandée : Sur place · samedi 7 novembre 2026 à 10:30.", doc.selectFirst(".answer__visit__slot")?.text())
        assertEquals("/visits/9", doc.selectFirst(".cta-bar__actions a[href=/visits/9]")?.attr("href"))
        assertNull(doc.selectFirst("#visit"))
        assertNull(doc.selectFirst(".answer[data-answer=ACCEPTED] a[data-modal-open]"))
    }

    @Test
    fun `unavailable - open visit keeps the link`() {
        val doc = render(page(MatchStatus.ACCEPTED, listing = null, visitPanel = VisitPanel(
            open = OpenVisit(9, "Sur place", "Sur place · samedi 7 novembre 2026 à 10:30", VisitStatus.REQUESTED),
            form = null,
        )))

        assertEquals("/visits/9", doc.selectFirst("[data-answer=UNAVAILABLE] a[href=/visits/9]")?.attr("href"))
        assertNull(doc.selectFirst("#visit"))
    }

    @Test
    fun `open visit - the top block says the slot and links the visit, no booking button`() {
        val open = { status: VisitStatus ->
            render(
                page(
                    MatchStatus.ACCEPTED,
                    visitPanel = VisitPanel(OpenVisit(9, "Sur place", "Sur place · samedi 7 novembre 2026 à 10:30", status), null),
                ),
            )
        }

        val requested = open(VisitStatus.REQUESTED)
        val next = requested.selectFirst(".proposal-next")!!
        assertEquals(
            "Visite demandée : Sur place · samedi 7 novembre 2026 à 10:30 — l'agent vous confirme la date.",
            next.selectFirst(".proposal-next__visit")?.text(),
        )
        assertEquals("Sur place · samedi 7 novembre 2026 à 10:30", next.selectFirst(".proposal-next__visit strong")?.text())
        assertTrue(next.selectFirst(".proposal-next__visit")!!.html().contains("Visite demandée&nbsp;: <strong>"))
        assertEquals("/visits/9", next.selectFirst("a")?.attr("href"))
        assertEquals("Voir ma visite", next.selectFirst("a")?.text())
        assertFalse(requested.text().contains("Demander une visite"))

        assertEquals(
            "Visite confirmée : Sur place · samedi 7 novembre 2026 à 10:30.",
            open(VisitStatus.CONFIRMED).selectFirst(".proposal-next__visit")?.text(),
        )
        assertEquals(
            "Visite en cours : Sur place · samedi 7 novembre 2026 à 10:30.",
            open(VisitStatus.CHECKED_IN).selectFirst(".proposal-next__visit")?.text(),
        )
    }

    @Test
    fun `accepted with the form - the booking button, no confirmation popup`() {
        val doc = render(page(MatchStatus.ACCEPTED, visitPanel = VisitPanel(null, VisitForm(VisitSlots.days(LocalDate.of(2026, 10, 31), FORMATTER), VisitSlots.times(), null, false))))

        assertTrue(doc.text().contains("Demander une visite"))
        assertNull(doc.selectFirst("#accepted"))
        assertNull(doc.selectFirst(".proposal-next__visit"))
    }

    @Test
    fun `confirmation popup - mandate approved plans a visit`() {
        val doc = render(page(MatchStatus.ACCEPTED, answer = "accepted", fresh = true, mandate = mandate.copy(status = MandateStatus.APPROVED, visitFee = Money(5000, "XAF"))))

        val popup = doc.selectFirst("#accepted")!!
        assertEquals("C'est noté, Serge est prévenu", popup.selectFirst("#accepted-title")?.text())
        assertNull(popup.selectFirst(".visit-request__fee"))
        assertFalse(popup.text().lowercase().contains("frais de visite"))
        val plan = popup.selectFirst("a[data-modal-open]")!!
        assertEquals("#visit", plan.attr("href"))
        assertEquals("Planifier une visite", plan.text())
        assertNull(popup.selectFirst("a[href^=https://wa.me]"))
        assertEquals("Fermer", popup.select("a[data-modal-close]").last()?.text())
        assertNull(doc.selectFirst(".proposal-flash"))
    }

    @Test
    fun `confirmation popup - mandate not approved contacts the agent on WhatsApp`() {
        val doc = render(page(MatchStatus.ACCEPTED, answer = "accepted", fresh = true))

        val popup = doc.selectFirst("#accepted")!!
        val whatsapp = popup.selectFirst("a[href=https://wa.me/237677000111]")!!
        assertEquals("Contacter Serge sur WhatsApp", whatsapp.text())
        assertEquals("Serge sur WhatsApp", whatsapp.selectFirst(".visually-hidden")?.text())
        assertFalse(popup.text().contains("Planifier"))
    }

    @Test
    fun `confirmation popup - no WhatsApp number only closes`() {
        val doc = render(page(MatchStatus.ACCEPTED, answer = "accepted", fresh = true, agent = agent.copy(whatsappNumber = null)))

        val popup = doc.selectFirst("#accepted")!!
        assertEquals(listOf("Fermer"), popup.select(".answer-sheet a.btn").map { it.text() })
    }

    @Test
    fun `no confirmation popup on a pending or later visit`() {
        assertNull(render(page(MatchStatus.PROPOSED)).selectFirst("#accepted"))
        assertNull(render(page(MatchStatus.ACCEPTED, answer = null, fresh = true)).selectFirst("#accepted"))
    }

    @Test
    fun rejected() {
        val doc = render(page(MatchStatus.REJECTED))

        assertEquals(listOf("REJECTED"), answers(doc))
        assertTrue(doc.select("main form").isEmpty())
        assertNull(doc.selectFirst("#reject"))
        assertEquals("Refusé", doc.selectFirst("[data-state-badge]")?.text())
        assertNull(doc.selectFirst(".proposal-flash"))
    }

    @Test
    fun expired() {
        val doc = render(page(MatchStatus.EXPIRED))

        assertEquals(listOf("EXPIRED"), answers(doc))
        assertTrue(doc.select("main form").isEmpty())
        assertNull(doc.selectFirst("#reject"))
        assertNotNull(doc.selectFirst(".price-card"))
        assertEquals("Cette proposition a expiré.", doc.selectFirst("[data-answer=EXPIRED] .answer__status")?.text())
        assertEquals("Proposition expirée", doc.selectFirst("[data-bar-answer=EXPIRED]")?.text())
    }

    @Test
    fun unavailable() {
        val doc = render(page(listing = null))

        assertEquals(listOf("UNAVAILABLE"), answers(doc))
        assertTrue(doc.select("main form").isEmpty())
        assertNull(doc.selectFirst(".gallery"))
        assertNull(doc.selectFirst("#listing-photos"))
        assertNull(doc.selectFirst(".price-card"))
        assertNull(doc.selectFirst(".proposal__why"))
        assertEquals("Ce bien n'est plus disponible.", doc.selectFirst("[data-answer=UNAVAILABLE] .answer__status")?.text())
        assertEquals("https://wa.me/237677000111", doc.selectFirst("[data-answer=UNAVAILABLE] a")?.attr("href"))
        assertTrue(doc.selectFirst("[data-answer=UNAVAILABLE]")!!.parent()!!.hasClass("section-list"))
    }

    @Test
    fun `agent photo`() {
        val photo = "https://cdn.ndopify.com/agents/3.jpg"
        val doc = render(page(agent = agent.copy(party = agent.party.copy(photoUrl = photo))))

        assertEquals(2, doc.select("img.proposal__avatar[src='$photo']").size)
        assertTrue(doc.select("span.proposal__avatar").isEmpty())
    }

    @Test
    fun `agent initials without photo`() {
        val doc = render()

        assertTrue(doc.select("img.proposal__avatar").isEmpty())
        assertEquals(listOf("SN", "SN"), doc.select("span.proposal__avatar").map { it.text() })
    }

    @Test
    fun `no WhatsApp link without number`() {
        val doc = render(page(listing = null, agent = agent.copy(whatsappNumber = null)))

        assertTrue(doc.select("a[href^=https://wa.me]").isEmpty())
        assertFalse(render(page(agent = agent.copy(whatsappNumber = null))).html().contains("wa.me"))
    }

    @Test
    fun `no visit request`() {
        val doc = render(page(MatchStatus.ACCEPTED))

        assertEquals(
            "Serge est prévenu. Pour organiser une visite, contactez-le : vous pourrez la demander ici dès que votre mandat de recherche sera signé.",
            doc.selectFirst("[data-answer=ACCEPTED] p:not(.answer__status)")?.text(),
        )
        assertNull(doc.selectFirst("#visit"))
        assertNull(doc.selectFirst("#ask"))
        assertTrue(doc.select("a[href=#visit], a[href=#ask]").isEmpty())
    }

    @Test
    fun `never the agent's remarks`() {
        MatchStatus.entries.forEach { status ->
            assertFalse(html(page(status)).contains("Propriétaire pressé"), status.name)
        }
    }

    @Test
    fun `a sale proposal's page speaks of a bien`() {
        val doc = render(page(listing = saleListing, mandate = saleMandate, scores = match.copy(availabilityScore = 1.0)))

        assertEquals("Serge vous propose ce bien", doc.selectFirst("#proposal-title")?.text())
        assertEquals(
            "Pour votre recherche : villa 4 chambres à Bonapriso, jusqu'à 250M FCFA.",
            doc.selectFirst(".proposal__subtitle")?.text(),
        )
        assertEquals("Pourquoi ce bien ?", doc.selectFirst(".proposal__why summary")?.text())
        assertTrue(
            doc.select(".proposal__fit li").map { it.text() }
                .contains("Disponible le 01 déc. 2026, avant votre achat"),
        )
        assertEquals("Ce bien vous intéresse ?", doc.selectFirst("[data-answer=PENDING] .answer__question")?.text())
        assertEquals("Ce bien vous intéresse ?", doc.selectFirst("#answer-title")?.text())
        assertEquals("Pourquoi pas ce bien ?", doc.selectFirst("#reject-title")?.text())
        assertEquals("Photos du bien", doc.selectFirst(".lightbox")?.attr("aria-label"))
        assertEquals("240M FCFA", doc.selectFirst(".price-card__price")?.text())
        assertEquals("240M FCFA", doc.selectFirst(".cta-bar__price")?.text())
        assertFalse(doc.selectFirst("main")!!.text().contains("logement"))
        assertFalse(doc.selectFirst("main")!!.text().contains("/ mois"))
    }

    @Test
    fun `a sale proposal's states speak of a bien`() {
        val accepted = render(page(MatchStatus.ACCEPTED, listing = saleListing, mandate = saleMandate))
        assertEquals("Ce bien vous intéresse", accepted.selectFirst(".answer[data-answer=ACCEPTED] .answer__status")?.text())

        val rejected = render(page(MatchStatus.REJECTED, listing = saleListing, mandate = saleMandate))
        assertEquals("Vous avez refusé ce bien.", rejected.select("[data-answer=REJECTED] p")[0].text())
        assertEquals(
            "Serge est prévenu et continue de chercher pour vous : il vous enverra d'autres biens.",
            rejected.select("[data-answer=REJECTED] p")[1].text(),
        )
        assertEquals("Bien refusé", rejected.selectFirst("[data-bar-answer=REJECTED]")?.text())

        val expired = render(page(MatchStatus.EXPIRED, listing = saleListing, mandate = saleMandate))
        assertEquals(
            "Ce bien vous intéresse toujours ? Contactez Serge.",
            expired.selectFirst("[data-answer=EXPIRED] p:not(.answer__status)")?.text(),
        )

        val unavailable = render(page(listing = null, mandate = saleMandate))
        assertEquals("Ce bien n'est plus disponible.", unavailable.selectFirst("[data-answer=UNAVAILABLE] .answer__status")?.text())
        assertTrue(unavailable.selectFirst("[data-answer=UNAVAILABLE]")!!.text().contains("Il a été vendu ou retiré."))

        listOf(accepted, rejected, expired, unavailable).forEach { doc ->
            assertFalse(doc.selectFirst("main")!!.text().contains("logement"))
        }
    }

    @Test
    fun `a sale proposal's visit hints speak of the bien`() {
        val doc = render(
            page(
                MatchStatus.ACCEPTED,
                listing = saleListing,
                mandate = saleMandate,
                visitPanel = VisitPanel(
                    open = null,
                    form = VisitForm(
                        days = VisitSlots.days(LocalDate.of(2026, 10, 31), FORMATTER),
                        times = VisitSlots.times(),
                        contact = "Sandrine",
                        video = true,
                    ),
                ),
            ),
        )

        assertEquals(
            "Serge vous fait visiter le bien sur place.",
            doc.selectFirst(".visit-type__hint--on-site")?.text(),
        )
        assertEquals(
            "Serge vous fait visiter le bien en direct, par appel vidéo WhatsApp.",
            doc.selectFirst(".visit-type__hint--video")?.text(),
        )
    }

    @Test
    fun `a rental proposal speaks of a bien`() {
        val doc = render()

        assertEquals("Pourquoi ce bien ?", doc.selectFirst(".proposal__why summary")?.text())
        assertEquals("Ce bien vous intéresse ?", doc.selectFirst("[data-answer=PENDING] .answer__question")?.text())
        assertEquals("Photos du bien", doc.selectFirst(".lightbox")?.attr("aria-label"))
    }

    @Test
    fun `AC3 - a rental proposal page speaks of a bien`() {
        val doc = render(page(listing = listing.copy(verifiedAt = java.util.Date())))

        assertEquals("Serge vous propose ce bien", doc.selectFirst("#proposal-title")?.text())
        assertEquals("Pourquoi ce bien ?", doc.selectFirst(".proposal__why summary")?.text())
        assertEquals("Ce bien vous intéresse ?", doc.selectFirst("[data-answer=PENDING] .answer__question")?.text())
        assertEquals("Ce bien vous intéresse ?", doc.selectFirst("#answer-title")?.text())
        assertEquals("Pourquoi pas ce bien ?", doc.selectFirst("#reject-title")?.text())
        assertEquals("Photos du bien", doc.selectFirst(".lightbox")?.attr("aria-label"))
        assertEquals("Serge a visité le bien.", doc.selectFirst(".audit-note__list li")?.text())
        assertFalse(doc.selectFirst("main")!!.text().contains("logement"))
        assertFalse(doc.selectFirst("main")!!.text().contains("écart"))
    }

    @Test
    fun `AC4 - the buyer's rejection reads Refuser`() {
        val rejected = render(page(MatchStatus.REJECTED, answer = "rejected"))

        assertEquals("Refusé", rejected.selectFirst("[data-state-badge]")?.text())
        assertEquals("Vous avez refusé ce bien.", rejected.select("[data-answer=REJECTED] p")[0].text())
        assertEquals("Bien refusé", rejected.selectFirst("[data-bar-answer=REJECTED]")?.text())
        assertEquals(
            "C'est noté : vous avez refusé ce bien, votre agent est prévenu.",
            rejected.selectFirst(".proposal-flash")?.text(),
        )
        val sale = render(page(MatchStatus.REJECTED, listing = saleListing, mandate = saleMandate, answer = "rejected"))
        assertEquals("Refusé", sale.selectFirst("[data-state-badge]")?.text())
        assertEquals("Vous avez refusé ce bien.", sale.select("[data-answer=REJECTED] p")[0].text())
        assertEquals("Bien refusé", sale.selectFirst("[data-bar-answer=REJECTED]")?.text())
    }

    @Test
    fun `a rental proposal lists the lease term searched`() {
        val doc = render(
            page(
                mandate = mandate.copy(listingType = ListingType.RENTAL, leaseTerm = 12),
                listing = listing.copy(listingType = ListingType.RENTAL, leaseTerm = 12),
            ),
        )

        assertEquals(
            listOf(
                "À Bonapriso, le quartier que vous cherchez",
                "240K FCFA / mois, dans votre budget",
                "Bail de 12 mois, comme demandé",
            ),
            doc.select(".proposal__fit li").map { it.text() },
        )
    }

    @Test
    fun `a building proposal reads its units and its étages`() {
        val doc = render(
            page(listing = buildingListing, mandate = buildingMandate, scores = match.copy(availabilityScore = 1.0)),
        )

        assertEquals(
            "Pour votre recherche : immeuble de 12 unités sur 3 étages à Bonapriso, jusqu'à 250M FCFA.",
            doc.selectFirst(".proposal__subtitle")?.text(),
        )
        assertEquals(
            listOf(
                "À Bonapriso, le quartier que vous cherchez",
                "240M FCFA, dans votre budget",
                "12 unités, comme demandé",
                "3 étages, comme demandé",
                "Disponible avant votre achat",
            ),
            doc.select(".proposal__fit li").map { it.text() },
        )
        assertNull(doc.selectFirst(".proposal__amenities"))
        assertEquals(listOf("12 unités", "3 étages", "850 m²"), doc.select(".key-facts li").map { it.text() })
        assertFalse(doc.selectFirst(".proposal")!!.text().contains("chambre"))
        assertNull(doc.selectFirst("#amenities-heading"))
    }

    @Test
    fun `the match page keeps its audited badge and note, without the ownership suffix`() {
        val doc = render(page(listing = listing.copy(verifiedAt = java.util.Date(), ownershipVerified = true)))

        assertEquals("Propriété auditée", doc.selectFirst(".listing__badges .badge--success")?.text())
        assertTrue(doc.selectFirst(".audit-note__list")!!.text().contains("Identité du propriétaire vérifiée."))
        assertEquals("Serge a visité le bien.", doc.selectFirst(".audit-note__list li")?.text())
        assertEquals(
            listOf(true, true, true, true, false),
            doc.selectFirst(".audit-note")!!.select(".audit-note__list li")
                .map { it.selectFirst("svg")!!.hasClass("audit-note__check") },
        )
    }

    @Test
    fun `AC7 - the match sections and answers are section blocks in section lists`() {
        val page = render()
        val content = page.selectFirst(".listing__content > .section-list")!!
        assertTrue(content.select("section.section").any { it.selectFirst("#agent-heading") != null })
        assertTrue(page.select(".listing__section").isEmpty())
        val answer = page.selectFirst(".price-card .section-list > .section.answer")!!
        assertTrue(answer.parent()!!.hasClass("section-list"))
    }
}
