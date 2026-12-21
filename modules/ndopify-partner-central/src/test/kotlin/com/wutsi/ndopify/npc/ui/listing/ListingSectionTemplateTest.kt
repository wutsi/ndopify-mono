package com.wutsi.ndopify.npc.ui.listing

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.npc.client.ndopify.NdListingClient
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.security.CurrentAgent
import com.wutsi.ndopify.npc.ui.ScriptFixtures
import com.wutsi.ndopify.npc.ui.layout.SignedInAdvice
import com.wutsi.ndopify.npc.ui.layout.SignedInAdviceTest
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.BUILDING
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.LISTING
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.MANDATE
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.SALE
import com.wutsi.ndopify.npc.ui.listing.ListingViewsTest.Companion.SENT
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AGENT
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AKWA
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.BONAPRISO
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.web.core.service.TenantContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.spring6.view.ThymeleafViewResolver
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Renders `templates/listing/section.html` through [ListingSectionController] with a real Thymeleaf engine. */
class ListingSectionTemplateTest {
    private val currentAgent = mock<CurrentAgent>()
    private val listingClient = mock<NdListingClient>()
    private val mandateClient = mock<NdMandateClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private val clock = Clock.fixed(Instant.parse("2026-10-26T10:00:00Z"), ZoneOffset.UTC)
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setUp() {
        SignedInAdviceTest.signIn()
        ProfileFixtures.mockLocations(locationClient, tenantContext)
        ListingFixtures.mockNeighborhoods(locationClient)
        doReturn(AGENT).whenever(currentAgent).get()
        doReturn(LISTING).whenever(listingClient).get(501)
        doReturn(MANDATE).whenever(mandateClient).get(203)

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
                ListingSectionController(
                    currentAgent,
                    listingClient,
                    mandateClient,
                    locationClient,
                    tenantContext,
                    clock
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

    private fun render(request: MockHttpServletRequestBuilder): Document =
        Jsoup.parse(mvc.perform(request).andReturn().response.contentAsString)

    private fun render(slug: String, listing: Listing? = null): Document {
        listing?.let { doReturn(it).whenever(listingClient).get(501) }
        return render(get("/listings/501/$slug"))
    }

    /**
     * The page as served, non-breaking spaces decoded (Jsoup's `text()` would normalise them): the copy's exact
     * characters, whichever way the template writes the space.
     */
    private fun raw(slug: String, listing: Listing? = null): String {
        listing?.let { doReturn(it).whenever(listingClient).get(501) }
        return mvc.perform(get("/listings/501/$slug")).andReturn().response.contentAsString
            .replace("&nbsp;", "\u00a0")
    }

    private fun form(page: Document) = page.selectFirst("form[data-section-form]")!!

    @Test
    fun layout() {
        val page = render("location")

        assertEquals("Emplacement · Annonce · Appartement, Bonapriso — Ndopify Partner Central", page.title())
        assertEquals("listing-section", page.body().attr("data-page"))
        assertNotNull(page.selectFirst("script[src=/assets/dist/app.min.js]"))
        assertEquals("location", page.body().attr("data-section"))
        assertEquals("Emplacement", page.selectFirst("h1")?.text())
        assertEquals(
            "Annonce · Appartement, Bonapriso · mandat n° 203",
            page.selectFirst("[data-section-meta]")?.text()
        )
        assertEquals(
            "Vérifiez le quartier, et notez ce qui aidera les locataires à trouver le bien.",
            page.selectFirst("[data-section-instruction]")?.text(),
        )
        assertEquals("/listings/501", page.selectFirst(".back-link a")?.attr("href"))
        assertEquals("← Annonce", page.selectFirst(".back-link a")?.text())
        assertNotNull(page.selectFirst("nav.user-menu"))
        assertNull(page.selectFirst("[data-section-readonly]"))

        val form = form(page)
        assertEquals("/listings/501/location", form.attr("action"))
        assertEquals("post", form.attr("method"))
        assertEquals("2", form.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        assertEquals("Enregistrer", form.selectFirst("button[type=submit][data-section-submit]")?.text())
        assertEquals("/listings/501", form.selectFirst(".form__actions a")?.attr("href"))
        assertEquals("Annuler", form.selectFirst(".form__actions a")?.text())
    }

    @Test
    fun location() {
        val form = form(render("location"))

        assertEquals("Douala", form.selectFirst("input#city")?.attr("value"))
        assertTrue(form.selectFirst("input#city")!!.hasAttr("readonly"))
        val select = form.selectFirst("select[name=neighborhoodId]")!!
        assertEquals(
            listOf("", AKWA.toString(), BONAPRISO.toString()),
            select.select("option").map { it.attr("value") })
        assertEquals(BONAPRISO.toString(), select.selectFirst("option[selected]")?.attr("value"))
        assertEquals("Derrière l'école publique", form.selectFirst("input[name=landmark]")?.attr("value"))
        assertEquals("100", form.selectFirst("input[name=landmark]")?.attr("maxlength"))
        assertNotNull(form.selectFirst("textarea[name=accessDirections][maxlength=500]"))
    }

    @Test
    fun `location - errors`() {
        val page = render(post("/listings/501/location").param("version", "2").param("landmark", " "))

        val error = page.selectFirst("#neighborhoodId-error")!!
        assertFalse(error.hasAttr("hidden"))
        assertEquals("Choisissez le quartier du bien.", error.text())
        assertEquals("true", page.selectFirst("select[name=neighborhoodId]")?.attr("aria-invalid"))
        assertEquals(
            "Indiquez un point de repère connu : école, carrefour, commerce…",
            page.selectFirst("#landmark-error")?.text(),
        )
        assertTrue(page.selectFirst("#accessDirections-error")?.hasAttr("hidden") ?: true)
    }

    @Test
    fun gps() {
        val form = form(render("gps", LISTING.copy(latitude = 4.0335, longitude = 9.6942)))

        // Without JS, the position is typed: listing.js replaces these with the button
        assertEquals("4.0335", form.selectFirst("input[name=latitude]")?.attr("value"))
        assertEquals("text", form.selectFirst("input[name=latitude]")?.attr("type"))
        assertEquals("9.6942", form.selectFirst("input[name=longitude]")?.attr("value"))
        assertNotNull(form.selectFirst("button[data-gps][hidden]"))
        // Beside the coordinates, on Google Maps
        val line = form.selectFirst("p.gps__line")!!
        assertEquals("4.0335, 9.6942", line.selectFirst("[data-gps-coords]")?.text())
        val map = line.selectFirst("a[data-gps-map]")!!
        assertEquals("https://www.google.com/maps/search/?api=1&query=4.0335,9.6942", map.attr("href"))
        assertEquals("_blank", map.attr("target"))
        assertEquals("Voir sur la carte (Google Maps, nouvel onglet)", map.text())
    }

    @Test
    fun property() {
        val form = form(render("property"))

        assertEquals("RESIDENTIAL", form.selectFirst("input[name=propertyCategory][checked]")?.attr("value"))
        assertEquals("APARTMENT", form.selectFirst("input[name=propertyType][checked]")?.attr("value"))
        // A rental is offered no plot of land, even though it is residential now.
        assertEquals(10, form.select("input[name=propertyType]").size)
        assertNull(form.selectFirst("input[name=propertyType][value=LAND]"))
        // Every count question, the script hides those of the type
        listOf("rooms", "livingRooms", "bathrooms", "kitchens", "parkings", "levels", "floorLevel", "area").forEach {
            assertNotNull(form.selectFirst("input[name=$it]"), it)
        }
        assertEquals("rooms", form.selectFirst("input[name=livingRooms]")?.parent()?.attr("data-applies"))
        assertEquals("2", form.selectFirst("input[name=rooms]")?.attr("value"))
        assertEquals("85", form.selectFirst("input[name=area]")?.attr("value"))
        val hint = form.selectFirst("[data-owner-for=rooms]")!!
        assertEquals("Indiqué par le propriétaire : 3", hint.text())
        assertFalse(hint.hasAttr("hidden"))
        assertNull(form.selectFirst("[data-owner-for=area]"))
    }

    @Test
    fun `property - a sale offers land under both usages, last in the list`() {
        val form = form(render("property", SALE))

        assertEquals(11, form.select("input[name=propertyType]").size)
        assertEquals(
            "RESIDENTIAL COMMERCIAL",
            form.selectFirst("input[name=propertyType][value=LAND]")?.parent()?.attr("data-categories"),
        )
        assertEquals(
            "LAND",
            form.select("input[name=propertyType]").last()?.attr("value"),
        )
        assertEquals(
            listOf("BUILDING", "OFFICE", "RETAIL", "INDUSTRIAL", "LAND"),
            form.select("input[name=propertyType]")
                .filter { (it.parent()?.attr("data-categories") ?: "").contains("COMMERCIAL") }
                .map { it.attr("value") },
        )
    }

    @Test
    fun `property - a legacy rental land is hidden`() {
        // #275: a rental land stored before land became sale-only is neither offered nor checked
        val form = form(
            render("property", LISTING.copy(propertyCategory = PropertyCategory.RESIDENTIAL, propertyType = PropertyType.LAND)),
        )

        assertEquals(10, form.select("input[name=propertyType]").size)
        assertNull(form.selectFirst("input[name=propertyType][value=LAND]"))
        assertNull(form.selectFirst("input[name=propertyType][checked]"))
    }

    @Test
    fun `a building sale's property asks its units and étages, no bathroom nor parking`() {
        val page = render("property", ListingViewsTest.BUILDING)
        val form = form(page)

        val levels = assertNotNull(form.selectFirst("input[name=levels]"))
        assertEquals("3", levels.attr("value"))
        assertEquals("Étages", form.selectFirst("label[for=levels]")?.text())
        assertNull(form.selectFirst("[data-applies=levels] .field__optional"))
        val units = assertNotNull(form.selectFirst("input[name=units]"))
        assertEquals("12", units.attr("value"))
        assertEquals("Unités", form.selectFirst("label[for=units]")?.text())
        assertNull(form.selectFirst("[data-applies=units] .field__optional"))
        assertNull(form.selectFirst("input[name=bathrooms]"))
        assertNull(form.selectFirst("input[name=parkings]"))
    }

    @Test
    fun `a building's counts show the landlord's answers`() {
        doReturn(
            MANDATE.copy(
                listingType = ListingType.SALE,
                propertyType = PropertyType.BUILDING,
                rooms = null,
                area = 850,
                levels = 3,
                units = 12,
            ),
        ).whenever(mandateClient).get(203)

        // The agent's listing states other counts, so both hints show under the fields.
        val form = form(render("property", BUILDING.copy(levels = 4, units = 10)))

        assertEquals("Indiqué par le propriétaire : 3", form.selectFirst("[data-owner-for=levels]")?.text())
        assertEquals("Indiqué par le propriétaire : 12", form.selectFirst("[data-owner-for=units]")?.text())
    }

    @Test
    fun `a building keeps the listing's usage`() {
        // A new sale building stores Commercial: Le bien offers it there and keeps the legacy Residential row.
        val commercial = form(render("property", BUILDING.copy(propertyCategory = PropertyCategory.COMMERCIAL)))

        assertEquals("COMMERCIAL", commercial.selectFirst("input[name=propertyCategory][checked]")?.attr("value"))
        val building = assertNotNull(commercial.selectFirst("input[name=propertyType][value=BUILDING][checked]"))
        assertEquals("RESIDENTIAL COMMERCIAL", building.parent()?.attr("data-categories"))
        assertEquals("3", commercial.selectFirst("input[name=levels]")?.attr("value"))
        assertEquals("12", commercial.selectFirst("input[name=units]")?.attr("value"))

        // A sale building stored Residential before this story stays selectable as it is.
        val legacy = form(render("property", BUILDING))

        assertEquals("RESIDENTIAL", legacy.selectFirst("input[name=propertyCategory][checked]")?.attr("value"))
        assertEquals(
            "RESIDENTIAL COMMERCIAL",
            legacy.selectFirst("input[name=propertyType][value=BUILDING][checked]")?.parent()?.attr("data-categories"),
        )

        // A rental building is offered under Residential only, as today.
        val rental = form(render("property", BUILDING.copy(listingType = ListingType.RENTAL)))

        assertEquals(
            "RESIDENTIAL",
            rental.selectFirst("input[name=propertyType][value=BUILDING]")?.parent()?.attr("data-categories"),
        )
    }

    @Test
    fun amenities() {
        val form = form(render("amenities"))

        assertEquals("roadPaved", form.selectFirst("input[name=roadAccess][checked]")?.attr("value"))
        assertNotNull(form.selectFirst("input[type=checkbox][name=waterMeter][checked]"))
        assertNotNull(form.selectFirst("input[type=checkbox][name=generatorSet][checked]"))
        assertNull(form.selectFirst("input[type=checkbox][name=solarPanel][checked]"))
        assertEquals("true", form.selectFirst("input[name=solarPanel]")?.attr("value"))
        assertEquals(11, form.select("input[type=checkbox]").size)
        assertEquals(
            "Indiqué par le propriétaire : Compteur d'eau",
            form.selectFirst("[data-owner-for=amenities]")?.text()
        )
    }

    @Test
    fun `amenities - labels`() {
        val form = form(render("amenities"))

        val groups = form.select("fieldset.choices")
        assertEquals(
            listOf("Compteur d'eau", "Compteur d'eau individuel", "Forage", "Château d'eau, citerne"),
            groups[0].select("label.choice").map { it.text() },
            groups[0].outerHtml(),
        )
        assertEquals(
            listOf("Compteur électrique", "Compteur électrique individuel", "Groupe électrogène", "Panneaux solaires"),
            groups[1].select("label.choice").map { it.text() },
        )
        assertEquals(
            listOf("Vidéosurveillance", "Gardien de sécurité", "Clôture sécurisée"),
            groups[3].select("label.choice").map { it.text().replace('\u00a0', ' ') },
        )
    }

    @Test
    fun `property - a count's error marks it invalid`() {
        val page = render(
            post("/listings/501/property")
                .param("version", "2")
                .param("propertyCategory", "RESIDENTIAL")
                .param("propertyType", "APARTMENT")
                .param("furnitureType", "UNFURNISHED")
                .param("rooms", "abc")
                .param("bathrooms", "1")
                .param("area", "85"),
        )

        assertEquals("Indiquez un nombre entier.", page.selectFirst("#rooms-error")?.text())
        assertEquals("true", page.selectFirst("input[name=rooms]")?.attr("aria-invalid"))
        assertFalse(page.selectFirst("input[name=area]")!!.hasAttr("aria-invalid"))
    }

    @Test
    fun `terms - a 2-month lease inherited from the mandate is selected`() {
        val form = form(render("terms", ListingViewsTest.LISTING.copy(leaseTerm = 2)))

        val options = form.select("select[name=leaseTerm] option")
        assertEquals(listOf("Non précisée") + (1..12).map { "$it mois" } + listOf("24 mois", "36 mois"), options.map { it.text() })
        assertEquals(listOf("2"), form.select("select[name=leaseTerm] option[selected]").map { it.attr("value") })
    }

    @Test
    fun terms() {
        val form = form(render("terms"))

        assertEquals("150 000", form.selectFirst("input[name=price]")?.attr("value"))
        assertEquals("FCFA / mois", form.selectFirst("input[name=price] + .input-unit__suffix")?.text())
        assertEquals("3", form.selectFirst("select[name=securityDeposit] option[selected]")?.attr("value"))
        assertEquals("Aucune caution", form.selectFirst("select[name=securityDeposit] option[value='']")?.text())
        assertEquals("Aucune avance", form.selectFirst("select[name=advanceRent] option[value='']")?.text())
        assertEquals(
            (1..24).map { "$it" },
            form.select("select[name=securityDeposit] option").map { it.attr("value") }.drop(1)
        )
        assertEquals(
            (1..24).map { "$it" },
            form.select("select[name=advanceRent] option").map { it.attr("value") }.drop(1)
        )
        assertEquals(
            (1..12).map { "$it" } + listOf("24", "36"),
            form.select("select[name=leaseTerm] option").map { it.attr("value") }.drop(1)
        )
        assertEquals(
            listOf("1", "2", "3"),
            form.select("select[name=noticePeriod] option").map { it.attr("value") }.drop(1)
        )
        val date = form.selectFirst("input[name=availableFrom]")!!
        assertEquals("date", date.attr("type"))
        assertEquals("2027-10-26", date.attr("max"))
        assertEquals(
            "Indiqué par le propriétaire : 2 mois",
            form.selectFirst("[data-owner-for=securityDeposit]")?.text()
        )
    }

    @Test
    fun `renders the terms sections the page-script test runs listing js on`() {
        ScriptFixtures.write("listing-terms", render("terms"))
        ScriptFixtures.write(
            "listing-terms-sent",
            render("terms", LISTING.copy(status = ListingStatus.UNDER_VERIFICATION)),
        )
    }

    @Test
    fun `a sale's terms ask for the price only`() {
        doReturn(
            ListingViewsTest.MANDATE.copy(
                listingType = ListingType.SALE,
                price = Money(45_000_000, "XAF", PeriodicityType.NONE),
            ),
        ).whenever(mandateClient).get(203)
        val page = render("terms", ListingViewsTest.SALE)
        val form = form(page)

        assertEquals("Prix et conditions", page.selectFirst("h1")?.text())
        assertEquals(
            "Indiquez le prix et les conditions convenus avec le propriétaire : ils peuvent différer du mandat.",
            page.selectFirst("[data-section-instruction]")?.text(),
        )
        assertTrue(raw("terms", ListingViewsTest.SALE).contains("propriétaire\u00a0: ils"))
        assertEquals("Prix", form.selectFirst("label[for=price]")?.text())
        assertEquals("FCFA", form.selectFirst("input[name=price] + .input-unit__suffix")?.text())
        assertNull(form.selectFirst("select[name=securityDeposit]"))
        assertNull(form.selectFirst("select[name=advanceRent]"))
        assertNull(form.selectFirst("select[name=leaseTerm]"))
        assertNull(form.selectFirst("select[name=noticePeriod]"))
        assertNotNull(form.selectFirst("input[name=availableFrom]"))
        assertFalse(page.text().contains("Loyer"))
        assertFalse(page.text().contains("Caution"))
        assertFalse(page.text().contains("Avance"))
        assertFalse(page.text().contains("Durée du bail"))
        assertFalse(page.text().contains("Préavis"))
        assertFalse(page.text().contains("/ mois"))
    }

    @Test
    fun `a sale's property asks no furniture`() {
        val form = form(render("property", ListingViewsTest.SALE))

        assertNull(form.selectFirst("input[name=furnitureType]"))
        assertNotNull(form.selectFirst("input[name=rooms]"))
    }

    @Test
    fun `a sale's hints speak of buyers`() {
        val location = render("location", ListingViewsTest.SALE)
        assertEquals(
            "Vérifiez le quartier, et notez ce qui aidera les acheteurs à trouver le bien.",
            location.selectFirst("[data-section-instruction]")?.text(),
        )
        assertFalse(location.text().contains("locataires"))

        val gps = render("gps", ListingViewsTest.SALE)
        assertEquals(
            "Les acheteurs et les visiteurs s'en serviront pour trouver le bien : vérifiez-la sur la carte avant " +
                "d'enregistrer.",
            gps.selectFirst("[data-gps-hint]")?.text(),
        )
        assertTrue(raw("gps", ListingViewsTest.SALE).contains("bien\u00a0: vérifiez-la"))
        assertFalse(gps.text().contains("locataires"))
    }

    @Test
    fun `a rental's hints are unchanged`() {
        val terms = render("terms")
        assertEquals(
            "Indiquez les conditions convenues avec le propriétaire : elles peuvent différer du mandat.",
            terms.selectFirst("[data-section-instruction]")?.text(),
        )
        assertTrue(raw("terms").contains("propriétaire\u00a0: elles"))

        val gps = render("gps")
        assertEquals(
            "Les locataires et les visiteurs s'en serviront pour trouver le bien : vérifiez-la sur la carte avant " +
                "d'enregistrer.",
            gps.selectFirst("[data-gps-hint]")?.text(),
        )
        assertTrue(raw("gps").contains("bien\u00a0: vérifiez-la"))
    }

    @Test
    fun remarks() {
        val page = render("remarks", LISTING.copy(agentRemarks = "Peinture à refaire"))
        val form = form(page)

        assertEquals(
            "Ce que le formulaire ne demande pas, et qui aide à mieux décrire le bien.",
            page.selectFirst("[data-section-instruction]")?.text(),
        )
        assertEquals(
            "Ndopify s'en sert pour rédiger le titre, le résumé et la description de l'annonce : ces remarques ne " +
                "sont pas publiées telles quelles. Par exemple : luminosité, vue, environnement, finitions, travaux " +
                "récents. N'y indiquez pas de codes d'accès, de clés ni de coordonnées.",
            form.selectFirst("#agentRemarks-hint")?.text(),
        )

        val remarks = form.selectFirst("textarea[name=agentRemarks]")!!
        assertEquals("Peinture à refaire", remarks.text())
        assertEquals("1000", remarks.attr("maxlength"))
    }

    @Test
    fun `read-only once sent`() {
        val page = render("amenities", LISTING.copy(status = ListingStatus.UNDER_VERIFICATION, modifiedAt = SENT))

        assertEquals(
            "Annonce en vérification depuis le 22 oct. 2026 : voici ce que vous avez relevé, il ne peut plus être modifié.",
            page.selectFirst("[data-section-readonly]")?.text(),
        )
        assertNull(page.selectFirst("[data-section-instruction]"))
        val form = form(page)
        assertTrue(form.hasClass("listing-readonly"))
        assertNull(form.selectFirst("[data-section-submit]"))
        assertTrue(form.select("input:not([type=hidden])").all { it.hasAttr("disabled") })
        // The groups without an answer are left out
        assertNull(form.selectFirst("input[name=solarPanel]"))
        assertNotNull(form.selectFirst("input[name=generatorSet]"))
        // As the prototype's showListingReadonly: what the landlord said stays visible
        assertEquals(
            "Indiqué par le propriétaire : Compteur d'eau",
            form.selectFirst("[data-owner-for=amenities]")?.text()
        )
        val back = form.selectFirst(".form__actions a")!!
        assertEquals("Retour à l'annonce", back.text())
        assertEquals("btn btn--primary", back.className())
    }

    @Test
    fun `read-only - fields without an answer are left out`() {
        val form = form(render("property", LISTING.copy(status = ListingStatus.PUBLISHED, publishedAt = SENT)))

        assertNotNull(form.selectFirst("input[name=rooms][disabled]"))
        assertNull(form.selectFirst("input[name=kitchens]"))
        assertNull(form.selectFirst("input[name=furnitureType]"))
        assertNull(form.selectFirst("input[name=propertyType][value=VILLA]"))
    }

    @Test
    fun `save error`() {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = ErrorCode.LISTING_VERSION_CONFLICT)) }
        doThrow(ex).whenever(listingClient).update(any(), any())
        doReturn(LISTING).doReturn(LISTING.copy(version = 3)).whenever(listingClient).get(501)

        val page = render(
            post("/listings/501/gps").param("version", "2").param("latitude", "4.0335").param("longitude", "9.6942"),
        )

        val alert = page.selectFirst("[data-section-error]")!!
        assertEquals("alert", alert.attr("role"))
        assertTrue(alert.text().startsWith("Cette annonce a été modifiée entre-temps."))
        assertEquals("3", page.selectFirst("input[name=version]")?.attr("value"))
        assertEquals("4.0335", page.selectFirst("input[name=latitude]")?.attr("value"))
    }

    @Test
    fun `gps - a typed comma is a dot in the map link`() {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = ErrorCode.LISTING_VERSION_CONFLICT)) }
        doThrow(ex).whenever(listingClient).update(any(), any())

        val page = render(
            post("/listings/501/gps").param("version", "2").param("latitude", "4,0335").param("longitude", "9,6942"),
        )

        assertEquals(
            "https://www.google.com/maps/search/?api=1&query=4.0335,9.6942",
            page.selectFirst("a[data-gps-map]")?.attr("href"),
        )
    }

    @Test
    fun locked() {
        doReturn(LISTING.copy(agentId = 999)).whenever(listingClient).get(501)

        val page = render(get("/listings/501/gps"))

        assertEquals("Annonce inaccessible", page.selectFirst("[data-section-locked] h1")?.text())
        assertEquals(
            "Une annonce se crée depuis le mandat approuvé d'un propriétaire.",
            page.selectFirst("[data-section-locked] h1")?.nextElementSibling()?.text(),
        )
        assertEquals("/#mandates-title", page.selectFirst(".back-link a")?.attr("href"))
        assertEquals("← Accueil", page.selectFirst(".back-link a")?.text())
        assertNull(page.selectFirst("form[data-section-form]"))
    }

    @Test
    fun `AC3 - a listing section's top back link reads Annonce, or Accueil without a listing`() {
        assertEquals("← Annonce", render("location").selectFirst(".back-link a")?.text())
        doReturn(LISTING.copy(agentId = 999)).whenever(listingClient).get(501)
        val locked = render(get("/listings/501/gps"))
        assertEquals("/#mandates-title", locked.selectFirst(".back-link a")?.attr("href"))
        assertEquals("← Accueil", locked.selectFirst(".back-link a")?.text())
    }

    @Test
    fun unavailable() {
        doThrow(HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE)).whenever(listingClient).get(501)

        val page = render(get("/listings/501/gps"))

        assertEquals("Annonce indisponible pour le moment", page.selectFirst("[data-section-unavailable] h1")?.text())
        assertNull(page.selectFirst("[data-section-locked]"))
    }
}
