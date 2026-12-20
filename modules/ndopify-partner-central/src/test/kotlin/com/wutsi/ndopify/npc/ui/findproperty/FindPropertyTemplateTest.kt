package com.wutsi.ndopify.npc.ui.findproperty

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.mandate.dto.FinancingType
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.TenantFixtures.TENANT
import com.wutsi.ndopify.npc.ui.ScriptFixtures
import com.wutsi.ndopify.npc.ui.layout.SlimSelectAdvice
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.web.core.service.TenantContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpSession
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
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

/**
 * Renders `templates/find-property.html` through [FindPropertyController] with a real Thymeleaf engine, to catch
 * template mistakes (expressions, conditions, pre-filled values) that [FindPropertyControllerTest] can't see.
 */
class FindPropertyTemplateTest {
    private val mandateClient = mock<NdMandateClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private val clock = Clock.fixed(Instant.parse("2026-12-12T10:00:00Z"), ZoneOffset.UTC)
    private lateinit var session: MockHttpSession
    private lateinit var mvc: MockMvc

    private val locations = listOf(
        Location(id = 2220957, name = "Yaoundé", type = LocationType.CITY, country = "CM"),
        Location(id = 1001, parentId = 2220957, name = "Bastos", type = LocationType.NEIGHBORHOOD, country = "CM"),
        Location(id = 1002, parentId = 2220957, name = "Essos", type = LocationType.NEIGHBORHOOD, country = "CM"),
    )

    private val complete = PendingMandateTest.COMPLETE

    private val buildingSale = complete.copy(
        listingType = ListingType.SALE,
        propertyCategory = PropertyCategory.COMMERCIAL,
        propertyType = "BUILDING",
        rooms = null,
        furnitureType = null,
        parkings = null,
        levels = 3,
        units = 12,
        area = 850,
        priceAmount = 250_000_000,
        financingType = FinancingType.CASH,
    )

    private val tenant = TENANT.copy(
        name = "Ndopify Cameroun",
        logoUrl = "https://cdn.ndopify.com/tenant/1/logo.png",
        publicPortalUrl = "https://www.ndopify.com",
    )

    @BeforeEach
    fun setUp() {
        doReturn(tenant).whenever(tenantContext).getTenant()
        whenever(locationClient.locations(any())).thenAnswer { invocation ->
            val ids = invocation.getArgument<List<Long>>(0)
            locations.filter { it.id in ids }.associateBy { it.id }
        }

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
        mvc = MockMvcBuilders.standaloneSetup(FindPropertyController(mandateClient, locationClient, tenantContext, clock))
            .setViewResolvers(viewResolver)
            .build()
        session = MockHttpSession()
    }

    @Test
    fun `header shows the tenant's logo and a way back to its public portal`() {
        val page = render(get("/find-property"))

        val logo = page.selectFirst(".site-header__brand img")!!
        assertEquals(tenant.logoUrl, logo.attr("src"))
        assertEquals(tenant.name, logo.attr("alt"))
        assertEquals(tenant.publicPortalUrl, page.selectFirst(".site-header__brand")?.attr("href"))
        val exit = assertNotNull(page.selectFirst("[data-exit]"))
        assertEquals("Quitter", exit.text())
        assertEquals(tenant.publicPortalUrl, exit.attr("href"))
    }

    @Test
    fun `header falls back to Ndopify for a tenant without branding`() {
        doReturn(TENANT).whenever(tenantContext).getTenant()

        val page = render(get("/find-property"))

        assertEquals("/assets/images/logo.png", page.selectFirst(".site-header__brand img")?.attr("src"))
        assertEquals("/find-property", page.selectFirst(".site-header__brand")?.attr("href"))
        assertNull(page.selectFirst("[data-exit]"))
    }

    @Test
    fun need() {
        val page = render(get("/find-property"))

        assertEquals("Trouver un bien — Ndopify", page.title())
        assertEquals("Étape 1 sur 7", page.selectFirst("[data-progress-label]")?.text())
        assertEquals("/find-property/need", form(page).attr("action"))
        assertEquals(listOf("need"), page.select("[data-step]").map { it.attr("data-step") })
        assertNull(page.selectFirst("[data-prev]")) // the first step has nowhere to go back to
        assertEquals("Suivant", page.selectFirst("[data-next]")?.text())
        assertNull(page.selectFirst("input[name=returnTo]"))
        assertTrue(page.select(".field__error").all { it.hasAttr("hidden") })
    }

    @Test
    fun `the need step asks to rent or buy`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, PendingMandate(listingType = ListingType.SALE))

        val page = render(get("/find-property?step=need"))

        assertEquals(
            listOf("RENTAL", "SALE"),
            page.select("input[name=listingType]").map { it.attr("value") },
        )
        assertTrue(page.selectFirst("input[name=listingType][value=SALE]")!!.hasAttr("checked"))
        assertFalse(page.selectFirst("input[name=listingType][value=RENTAL]")!!.hasAttr("checked"))
        val fieldset = page.selectFirst("[data-group=listingType]")!!.text()
        assertTrue(fieldset.contains("Louer"))
        assertTrue(fieldset.contains("Acheter"))
        assertTrue(fieldset.contains("Maison, appartement, terrain"))
        assertNotNull(page.selectFirst("#listingType-error"))
    }

    @Test
    fun needPrefilled() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property?step=need"))

        assertTrue(page.selectFirst("input[name=listingType][value=RENTAL]")!!.hasAttr("checked"))
        assertTrue(page.selectFirst("input[name=propertyCategory][value=RESIDENTIAL]")!!.hasAttr("checked"))
        assertFalse(page.selectFirst("input[name=propertyCategory][value=COMMERCIAL]")!!.hasAttr("checked"))
    }

    @Test
    fun `starting again shows an empty need step`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property"))

        assertEquals("Étape 1 sur 7", page.selectFirst("[data-progress-label]")?.text())
        assertTrue(page.select("input[name=listingType][checked]").isEmpty())
        assertTrue(page.select("input[name=propertyCategory][checked]").isEmpty())
    }

    @Test
    fun needError() {
        val page = render(post("/find-property/need"))

        val error = page.selectFirst("#propertyCategory-error")!!
        assertFalse(error.hasAttr("hidden"))
        assertEquals("Indiquez si le bien est pour y habiter ou pour une activité.", error.text())
        assertEquals("true", page.selectFirst("[data-group=propertyCategory]")?.attr("aria-invalid"))
    }

    @Test
    fun areaShowsChosenCity() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property?step=area"))

        assertEquals("/find-property/area", form(page).attr("action"))
        assertEquals("/locations", form(page).attr("data-locations-url"))
        assertEquals("Yaoundé", page.selectFirst("#cityId option[selected]")?.text())
        assertEquals("5", page.selectFirst("#neighborhoodIds")?.attr("size"), "the native path is a five-row list box (#406)")
        assertEquals(listOf("Bastos", "Essos"), page.select("#neighborhoodIds option[selected]").map { it.text() })
        assertEquals("2 sur 3 sélectionnés", page.selectFirst("[data-neighborhood-counter]")?.text())
        assertEquals("/find-property?step=need", page.selectFirst("[data-prev]")?.attr("href"))
    }

    @Test
    fun propertyShowsOnlyCategoryTypes() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(propertyCategory = PropertyCategory.COMMERCIAL, propertyType = null, rooms = null),
        )

        val page = render(get("/find-property?step=property"))

        val types = page.select("input[name=propertyType]").map { it.attr("value") }
        assertEquals(listOf("RETAIL", "OFFICE", "INDUSTRIAL", "ANY"), types)
        assertNull(page.selectFirst("[data-group=rooms]"))
        assertNull(page.selectFirst("[data-group=furnitureType]"))
        assertNotNull(page.selectFirst("[data-group=parkings]"))
        assertEquals("Bureau", page.selectFirst("input[value=OFFICE]")!!.parent()!!.text())
    }

    @Test
    fun propertyPrefilled() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(area = 1200))

        val page = render(get("/find-property?step=property"))

        assertTrue(page.selectFirst("input[name=propertyType][value=APARTMENT]")!!.hasAttr("checked"))
        assertTrue(page.selectFirst("input[name=rooms][value=3]")!!.hasAttr("checked"))
        assertTrue(page.selectFirst("input[name=furnitureType][value=ANY]")!!.hasAttr("checked"))
        assertTrue(page.selectFirst("input[name=parkings][value=1]")!!.hasAttr("checked"))
        assertEquals("1 200", page.selectFirst("#area")?.attr("value"))
        // Without JS every follow-up question is visible; find-property.js hides those that don't apply.
        assertFalse(page.selectFirst("[data-group=rooms]")!!.hasAttr("hidden"))
    }

    @Test
    fun `a sale property step offers land, and asks its rooms and its furniture`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(listingType = ListingType.SALE, propertyType = null, rooms = null),
        )

        val page = render(get("/find-property?step=property"))

        assertEquals(
            listOf("STUDIO", "APARTMENT", "HOUSE", "VILLA", "DUPLEX", "LAND", "ANY"),
            page.select("input[name=propertyType]").map { it.attr("value") },
        )
        assertNotNull(page.selectFirst("[data-group=rooms]"))
        assertFalse(page.selectFirst("[data-group=furnitureType]")!!.hasAttr("hidden"))
    }

    @Test
    fun `a commercial purchase property step offers land under both usages`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.COMMERCIAL,
                propertyType = null,
                rooms = null,
            ),
        )

        val page = render(get("/find-property?step=property"))

        assertEquals(
            listOf("RETAIL", "OFFICE", "INDUSTRIAL", "LAND", "BUILDING", "ANY"),
            page.select("input[name=propertyType]").map { it.attr("value") },
        )
    }

    @Test
    fun `a land purchase asks its documents and a required surface`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = "LAND",
                rooms = null,
                furnitureType = null,
                area = null,
            ),
        )

        val page = render(get("/find-property?step=property"))

        val documents = assertNotNull(page.selectFirst("[data-group=titleDocuments]"))
        assertFalse(documents.hasAttr("hidden"))
        assertEquals(
            listOf("LAND_TITLE", "SURVEY_PLAN", "CERTIFICATE_OF_OWNERSHIP"),
            documents.select("input[name=titleDocuments]").map { it.attr("value") },
        )
        assertEquals("Surface du terrain", page.selectFirst("[data-area-label]")?.text())
        assertNull(page.selectFirst("[data-group=area] .field__optional"))
    }

    @Test
    fun `a rental is asked no document`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.RENTAL,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = "LAND",
                rooms = null,
                furnitureType = null,
                area = null,
            ),
        )

        val page = render(get("/find-property?step=property"))

        assertTrue(page.selectFirst("[data-group=titleDocuments]")!!.hasAttr("hidden"))
        assertEquals("Surface du terrain minimale", page.selectFirst("[data-area-label]")?.text())
    }

    @Test
    fun `a purchase asks its documents whatever its type`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = "HOUSE",
                furnitureType = "UNFURNISHED",
                financingType = FinancingType.CASH,
            ),
        )

        val page = render(get("/find-property?step=property"))

        assertNotNull(page.selectFirst("[data-group=titleDocuments]:not([hidden])"))
        assertNotNull(page.selectFirst("input[name=titleDocuments][value=LAND_TITLE]"))
    }

    @Test
    fun `a residential purchase asks furniture and no surface, a commercial type asks its surface`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = "HOUSE",
                furnitureType = "UNFURNISHED",
                financingType = FinancingType.CASH,
            ),
        )

        val house = render(get("/find-property?step=property"))

        assertFalse(house.selectFirst("[data-group=furnitureType]")!!.hasAttr("hidden"))
        assertTrue(house.selectFirst("[data-group=area]")!!.hasAttr("hidden"))

        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.COMMERCIAL,
                propertyType = "OFFICE",
                rooms = null,
                furnitureType = null,
                financingType = FinancingType.CASH,
            ),
        )

        val office = render(get("/find-property?step=property"))

        assertNull(office.selectFirst("[data-group=furnitureType]"))
        assertFalse(office.selectFirst("[data-group=area]")!!.hasAttr("hidden"))
    }

    @Test
    fun `a rental office asks no parkings`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.RENTAL,
                propertyCategory = PropertyCategory.COMMERCIAL,
                propertyType = "OFFICE",
                rooms = null,
                furnitureType = null,
            ),
        )

        val page = render(get("/find-property?step=property"))

        assertTrue(page.select("[data-group=parkings]").attr("hidden").isNotEmpty())
    }

    @Test
    fun `a land purchase shows its saved documents ticked`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = "LAND",
                rooms = null,
                furnitureType = null,
                parkings = null,
                area = 400,
                financingType = FinancingType.CASH,
                titleDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
            ),
        )

        val page = render(get("/find-property?step=property"))

        assertTrue(page.selectFirst("input[name=titleDocuments][value=LAND_TITLE]")!!.hasAttr("checked"))
        assertTrue(page.selectFirst("input[name=titleDocuments][value=SURVEY_PLAN]")!!.hasAttr("checked"))
        assertFalse(page.selectFirst("input[name=titleDocuments][value=CERTIFICATE_OF_OWNERSHIP]")!!.hasAttr("checked"))
    }

    @Test
    fun `a building sale's property step asks its counts and no parking`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, buildingSale)

        val page = render(get("/find-property?step=property"))

        val counts = assertNotNull(page.selectFirst("[data-building-counts]"))
        assertFalse(counts.hasAttr("hidden"))
        assertEquals(
            "Nombre d'étages (1 à 30)",
            page.selectFirst("label[for=levels]")?.text()?.replace('\u00a0', ' '),
        )
        assertEquals(
            "Nombre d'unités (1 à 500)",
            page.selectFirst("label[for=units]")?.text()?.replace('\u00a0', ' '),
        )
        assertEquals("3", page.selectFirst("#levels")?.attr("value"))
        assertEquals("12", page.selectFirst("#units")?.attr("value"))
        assertEquals(2, page.select("input[name=levelsAny], input[name=unitsAny]").size)
        assertEquals("checkbox", page.selectFirst("input[name=levelsAny]")?.attr("type"))
        assertEquals("checkbox", page.selectFirst("input[name=unitsAny]")?.attr("type"))
        assertTrue(page.selectFirst("[data-group=parkings]")!!.hasAttr("hidden"))
    }

    @Test
    fun `a rental is asked no building counts`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                propertyCategory = PropertyCategory.COMMERCIAL,
                propertyType = "OFFICE",
                rooms = null,
                furnitureType = null,
            ),
        )

        val page = render(get("/find-property?step=property"))

        assertTrue(page.selectFirst("[data-building-counts]")!!.hasAttr("hidden"))
    }

    @Test
    fun `a building sale's review reads its counts once and no amenity row`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, buildingSale)

        val page = render(get("/find-property?step=review"))

        val terms = page.select(".review__term").map { it.text() }
        assertFalse(terms.contains("Étages"))
        assertFalse(terms.contains("Unités"))
        assertFalse(terms.contains("Indispensable"))
        assertEquals("Immeuble · 3 étages · 12 unités · 850 m² minimum", value(page, "property"))
    }

    @Test
    fun `a building's review reads its counts once, with the budget's price per unit`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, buildingSale)

        val page = render(get("/find-property?step=review"))

        assertEquals(
            "Immeuble · 3 étages · 12 unités · 850 m² minimum",
            page.selectFirst("[data-review-value=property]")!!.text(),
        )
        assertNull(page.selectFirst("[data-review-value=levels]"))
        assertTrue(
            page.select("[data-review-value=price]").text().contains("≈ 20,83M FCFA/unité pour 12 unités"),
        )
    }

    @Test
    fun `a building sale indifferent counts read Indifferent on the review`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            buildingSale.copy(levels = null, levelsAny = true, units = null, unitsAny = true),
        )

        val page = render(get("/find-property?step=review"))

        assertEquals(
            "Immeuble · étages indifférents · unités indifférentes · 850 m² minimum",
            value(page, "property"),
        )
        assertFalse(page.select("[data-review-value=price]").text().contains("/unité"))
    }

    @Test
    fun `the progress follows the building sale's six steps`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, buildingSale)

        val page = render(get("/find-property?step=budget"))

        assertEquals("budget", page.selectFirst("[data-step]")?.attr("data-step"))
        assertEquals("Étape 4 sur 6", page.selectFirst("[data-progress-label]")?.text())
        assertEquals("6", page.selectFirst("[data-progress]")?.attr("aria-valuemax"))
        assertEquals("Étape 4 sur 6 : votre budget et votre date d'emménagement", page.selectFirst("[data-step] legend")?.text())
    }

    @Test
    fun `a building sale's previous links follow its six steps`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, buildingSale)

        // Budget skips the amenities step the branch doesn't have; contact still goes back to budget.
        assertEquals(
            "/find-property?step=property",
            render(get("/find-property?step=budget")).selectFirst("[data-prev]")?.attr("href"),
        )
        assertEquals(
            "/find-property?step=budget",
            render(get("/find-property?step=contact")).selectFirst("[data-prev]")?.attr("href"),
        )
    }

    @Test
    fun `every other branch keeps the seven steps`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property?step=budget"))

        assertEquals("Étape 5 sur 7", page.selectFirst("[data-progress-label]")?.text())
    }

    @Test
    fun amenitiesPrefilled() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property?step=amenities"))

        assertEquals(14, page.select("input[name=amenities]").size)
        assertTrue(page.selectFirst("input[name=amenities][value=waterMeter]")!!.hasAttr("checked"))
        assertFalse(page.selectFirst("input[name=amenities][value=solarPanel]")!!.hasAttr("checked"))
        assertEquals("Compteur d'eau", page.selectFirst("input[value=waterMeter]")!!.parent()!!.text())
    }

    @Test
    fun budgetFormatted() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property?step=budget"))

        assertEquals("150 000", page.selectFirst("#priceAmount")?.attr("value"))
        assertTrue(page.selectFirst("input[name=movingPeriod][value=WITHIN_1_MONTH]")!!.hasAttr("checked"))
        assertEquals("Date d'emménagement souhaitée", page.selectFirst("[data-move-in-label]")?.text())
    }

    @Test
    fun `a rental budget step asks the lease term, nothing preselected`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(leaseTerm = null))

        val page = render(get("/find-property?step=budget"))

        val select = assertNotNull(page.selectFirst("select#leaseTerm[name=leaseTerm][required]"))
        assertEquals("Durée du bail souhaitée", page.selectFirst("label[for=leaseTerm]")?.text())
        val options = select.select("option")
        assertEquals(listOf("Choisissez une durée") + (1..12).map { "$it mois" }, options.map { it.text() })
        assertEquals("", options.first()!!.attr("value"))
        assertEquals(listOf(""), select.select("option[selected]").map { it.attr("value") })
        // After the moving period, before the hint.
        val fields = page.select("[data-group=movingPeriod], [data-group=leaseTerm]").map { it.attr("data-group") }
        assertEquals(listOf("movingPeriod", "leaseTerm"), fields)
    }

    @Test
    fun `a rental budget step keeps the chosen lease term`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(leaseTerm = 2))

        val page = render(get("/find-property?step=budget"))

        assertEquals(listOf("2"), page.select("#leaseTerm option[selected]").map { it.attr("value") })
    }

    @Test
    fun `a purchase budget step has no lease term`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(listingType = ListingType.SALE, priceAmount = 10_000_000, financingType = FinancingType.CASH),
        )

        assertNull(render(get("/find-property?step=budget")).selectFirst("#leaseTerm"))
    }

    @Test
    fun `a missing lease term is flagged on the field`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(leaseTerm = null))

        val page = render(
            post("/find-property/budget")
                .param("priceAmount", "150 000")
                .param("movingPeriod", "WITHIN_1_MONTH"),
        )

        assertEquals("true", page.selectFirst("#leaseTerm")?.attr("aria-invalid"))
        val error = assertNotNull(page.selectFirst("#leaseTerm-error"))
        assertFalse(error.hasAttr("hidden"))
        assertEquals("Indiquez la durée du bail.", error.text())
    }

    @Test
    fun budgetForCommercial() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(propertyCategory = PropertyCategory.COMMERCIAL, propertyType = "OFFICE", rooms = null),
        )

        val page = render(get("/find-property?step=budget"))

        assertEquals("Date d'installation souhaitée", page.selectFirst("[data-move-in-label]")?.text())
    }

    @Test
    fun `a sale budget step words a purchase and asks its financing`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                priceAmount = 10_000_000,
                movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
                financingType = FinancingType.CASH,
            ),
        )

        val page = render(get("/find-property?step=budget"))

        assertEquals("10 000 000", page.selectFirst("#priceAmount")?.attr("value"))
        assertEquals("Budget total", page.selectFirst("[data-price-label]")?.text())
        assertEquals("FCFA", page.selectFirst("[data-price-suffix]")?.text())
        assertEquals("Le prix maximal que vous êtes prêt à payer, et quand vous pensez acheter.", page.selectFirst("[data-budget-intro]")?.text())
        assertEquals(
            "Quand souhaitez-vous acheter ?",
            page.selectFirst("[data-move-in-label]")?.text()?.replace('\u00a0', ' '),
        )
        val financing = assertNotNull(page.selectFirst("[data-group=financingType]"))
        assertFalse(financing.hasAttr("hidden"))
        assertEquals(
            listOf("CASH", "BANK_LOAN", "TRANSFER_FROM_ABROAD", "UNDECIDED"),
            financing.select("input[name=financingType]").map { it.attr("value") },
        )
        assertTrue(page.selectFirst("input[name=financingType][value=CASH]")!!.hasAttr("checked"))
        assertTrue(page.selectFirst("input[name=financingType][value=CASH]")!!.hasAttr("required"))
        val perSqm = assertNotNull(page.selectFirst("[data-price-per-sqm]"))
        assertTrue(perSqm.hasAttr("hidden"))
        assertEquals("", perSqm.text())
    }

    @Test
    fun `AC1 - the budget and contact hints name the proprietaire`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                priceAmount = 10_000_000,
                movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
                financingType = FinancingType.CASH,
            ),
        )
        val sale = render(get("/find-property?step=budget")).selectFirst("[data-price-hint]")!!
        assertEquals(
            "Votre agent ne vous propose que des biens dans ce budget. Le prix se négocie ensuite avec le propriétaire.",
            sale.text(),
        )
        assertFalse(sale.text().contains("vendeur"))

        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        val rental = render(get("/find-property?step=budget")).selectFirst("[data-price-hint]")!!
        assertEquals(
            "Votre agent ne vous propose que des biens dans ce budget. La caution et les mois d'avance se " +
                "discutent avec le propriétaire, lors de la visite.",
            rental.text(),
        )
        assertFalse(rental.text().contains("bailleur"))

        val hint = render(get("/find-property?step=contact")).selectFirst("#contact-hint")!!
            .text().replace('\u00a0', ' ')
        assertEquals(
            "Votre agent vous écrit sur WhatsApp. Votre email sert à vous envoyer le suivi de votre demande ; " +
                "il n'est jamais communiqué aux propriétaires.",
            hint,
        )
        assertFalse(hint.contains("bailleur"))
    }

    @Test
    fun `the forms carry the listing type for the script`() {
        val rental = render(get("/find-property"))
        assertEquals("RENTAL", form(rental).attr("data-listing-type"))

        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            PendingMandate(listingType = ListingType.SALE),
        )

        val sale = render(get("/find-property?step=need"))

        assertEquals("SALE", form(sale).attr("data-listing-type"))
    }

    @Test
    fun `the sale budget step has the price per square metre hook`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = "LAND",
                area = 400,
                priceAmount = 10_000_000,
                financingType = FinancingType.CASH,
            ),
        )

        val page = render(get("/find-property?step=budget"))

        val perSqm = assertNotNull(page.selectFirst("[data-price-per-sqm]"))
        assertTrue(perSqm.hasAttr("hidden"))
        assertEquals("", perSqm.text())
        assertEquals("400", form(page).attr("data-area"))
        assertEquals("LAND", form(page).attr("data-property-type"))
        assertEquals("FCFA", form(page).attr("data-currency"))
        assertEquals(",", form(page).attr("data-decimal-separator"))
    }

    @Test
    fun `a rental budget step is today's and asks no financing`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property?step=budget"))

        assertEquals("Budget mensuel", page.selectFirst("[data-price-label]")?.text())
        assertEquals("FCFA / mois", page.selectFirst("[data-price-suffix]")?.text())
        assertEquals("Date d'emménagement souhaitée", page.selectFirst("[data-move-in-label]")?.text())
        assertNull(page.selectFirst("[data-group=financingType]"))
        assertNotNull(page.selectFirst("[data-price-per-sqm]"))
    }

    @Test
    fun budgetError() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(post("/find-property/budget").param("priceAmount", "100"))

        assertEquals("100", page.selectFirst("#priceAmount")?.attr("value"))
        assertEquals(
            "Indiquez un loyer d'au moins 5K FCFA par mois.",
            page.selectFirst("#priceAmount-error")?.text()
        )
        assertEquals("true", page.selectFirst("#priceAmount")?.attr("aria-invalid"))
    }

    @Test
    fun contactPrefilledAndEscaped() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(comments = "<script>alert(1)</script>"))

        val page = render(get("/find-property?step=contact"))

        assertEquals("Ray", page.selectFirst("#firstName")?.attr("value"))
        assertEquals("+237670000001", page.selectFirst("#whatsappNumber")?.attr("value"))
        assertTrue(page.selectFirst("input[name=preferredContactPeriod][value=EVENING]")!!.hasAttr("checked"))
        assertEquals("<script>alert(1)</script>", page.selectFirst("#comments")?.text())
        assertNull(page.selectFirst("#comments script"))
    }

    @Test
    fun `contact step asks the nationality`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(nationality = null))

        val page = render(get("/find-property?step=contact"))

        val select = assertNotNull(page.selectFirst("select#nationality[name=nationality][required][autocomplete=country]"))
        assertEquals("Nationalité", page.selectFirst("label[for=nationality]")?.text())
        val options = select.select("option")
        assertEquals("", options.first()!!.attr("value"))
        assertEquals("Choisissez un pays", options.first()!!.text())
        assertEquals("CM", options[1].attr("value"))
        assertEquals("Cameroun", options[1].text())
        assertTrue(select.select("option[selected]").isEmpty())
        assertTrue(select.attr("aria-describedby").split(" ").contains("nationality-hint"))
        assertEquals(
            "Votre nationalité aide votre agent à adapter son accompagnement. Seul l'agent chargé de votre demande la voit.",
            page.selectFirst("#nationality-hint")?.text(),
        )
        assertTrue(page.selectFirst("#nationality-error")!!.hasAttr("hidden"))
        assertNull(page.selectFirst("[data-error-summary]"))
    }

    @Test
    fun `contact without a nationality shows its error next to the field and in the summary`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(nationality = null))

        val page = render(
            post("/find-property/contact")
                .param("firstName", "Ray")
                .param("lastName", "Sponsible")
                .param("email", "ray@gmail.com")
                .param("whatsappNumber", "+237670000001")
                .param("preferredContactPeriod", "MORNING"),
        )

        val error = assertNotNull(page.selectFirst("#nationality-error"))
        assertFalse(error.hasAttr("hidden"))
        assertEquals("Indiquez votre nationalité.", error.text())
        assertEquals("true", page.selectFirst("#nationality")?.attr("aria-invalid"))
        val summary = assertNotNull(page.selectFirst("[data-step=contact] > [data-error-summary]"))
        assertEquals("-1", summary.attr("tabindex"))
        assertEquals("Une réponse à corriger", summary.selectFirst(".alert__title")?.text())
        val link = summary.select(".error-summary__list a").single()
        assertEquals("#nationality", link.attr("href"))
        assertEquals("Indiquez votre nationalité.", link.text())
        assertEquals("Ray", page.selectFirst("#firstName")?.attr("value"))
        assertEquals("ray@gmail.com", page.selectFirst("#email")?.attr("value"))
        assertTrue(page.selectFirst("input[name=preferredContactPeriod][value=MORNING]")!!.hasAttr("checked"))
        ScriptFixtures.write("find-contact-errors", page)
    }

    @Test
    fun `the contact summary lists every error in the step's order`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(nationality = null))

        val page = render(post("/find-property/contact").param("email", "ray@gmail.com"))

        val summary = page.selectFirst("[data-error-summary]")!!
        assertEquals("5 réponses à corriger", summary.selectFirst(".alert__title")?.text())
        assertEquals(
            listOf("#firstName", "#lastName", "#nationality", "#whatsappNumber", "#preferredContactPeriod-error"),
            summary.select(".error-summary__list a").map { it.attr("href") },
        )
    }

    @Test
    fun `an unknown nationality comes back unselected`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(
            post("/find-property/contact")
                .param("firstName", "Ray")
                .param("lastName", "Sponsible")
                .param("nationality", "XX")
                .param("email", "ray@gmail.com")
                .param("whatsappNumber", "+237670000001")
                .param("preferredContactPeriod", "MORNING"),
        )

        assertEquals("Indiquez votre nationalité.", page.selectFirst("#nationality-error")?.text())
        assertTrue(page.select("#nationality option[selected]").isEmpty())
    }

    @Test
    fun `the review lists the nationality and Modifier keeps it selected`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(nationality = "FR"))

        val review = render(get("/find-property?step=review"))
        assertTrue(value(review, "contact").contains("Nationalité\u00a0: France"))

        val contact = render(get("/find-property?step=contact&returnTo=review"))
        assertEquals(listOf("FR"), contact.select("#nationality option[selected]").map { it.attr("value") })
    }

    @Test
    fun returningShowsBackToReview() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property?step=budget&returnTo=review"))

        assertEquals("Revenir à la revue", page.selectFirst("[data-next]")?.text())
        assertEquals("review", page.selectFirst("input[name=returnTo]")?.attr("value"))
        assertEquals("/find-property?step=review", page.selectFirst("[data-prev]")?.attr("href"))
    }

    @Test
    fun reviewRendersLabels() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property?step=review"))

        assertEquals("/find-property/review", form(page).attr("action"))
        assertEquals("Location, usage résidentiel", value(page, "project"))
        assertEquals("Yaoundé — Bastos, Essos", value(page, "sector"))
        assertEquals(
            "Appartement · 3 chambres · Meublé ou non · 1 place de parking",
            value(page, "property"),
        )
        assertEquals("Compteur d'eau, Gardien de sécurité", value(page, "amenities"))
        assertEquals("150K\u00a0FCFA par mois\nBail de 12 mois", value(page, "price"))
        assertEquals("Dans moins d'1\u00a0mois", value(page, "movingPeriod"))
        assertTrue(value(page, "contact").contains("Ray Sponsible"))
        assertTrue(value(page, "contact").contains("ray@gmail.com"))
        assertTrue(value(page, "contact").contains("Contact le soir"))
        assertEquals("Près d'une école", value(page, "comments"))
        assertNull(page.selectFirst("[data-submit-error]"))
    }

    @Test
    fun `the review form carries an unreachable honeypot`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property?step=review"))

        val input = assertNotNull(page.selectFirst("div[aria-hidden=true].visually-hidden input[name=website]"))
        assertEquals("-1", input.attr("tabindex"))
        assertEquals("off", input.attr("autocomplete"))
    }

    @Test
    fun reviewWithoutOptionalAnswers() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(amenities = emptySet(), comments = ""))

        val page = render(get("/find-property?step=review"))

        assertEquals("Aucun critère", value(page, "amenities"))
        assertEquals("Aucune", value(page, "comments"))
    }

    @Test
    fun reviewEditLinks() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property?step=review"))

        val links = page.select("a.review__edit").map { it.attr("href") }.distinct()
        assertEquals(
            listOf("need", "area", "property", "amenities", "budget", "contact")
                .map { "/find-property?step=$it&returnTo=review" },
            links,
        )
    }

    @Test
    fun reviewServerError() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(mandateClient).create(any())

        val page = render(post("/find-property/review"))

        val alert = assertNotNull(page.selectFirst("[data-submit-error]"))
        assertTrue(alert.text().contains("Envoi impossible pour le moment"))
    }

    @Test
    fun reviewServerDown() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        doThrow(ResourceAccessException("Connection refused")).whenever(mandateClient).create(any())
        doThrow(ResourceAccessException("Connection refused")).whenever(locationClient).locations(any())

        val page = render(post("/find-property/review"))

        assertTrue(page.selectFirst("[data-submit-error]")!!.text().contains("Envoi impossible pour le moment"))
        assertEquals("Secteur choisi", value(page, "sector"))
    }

    @Test
    fun `sale review words a purchase and its answers`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = "LAND",
                rooms = null,
                furnitureType = null,
                parkings = null,
                area = 400,
                priceAmount = 10_000_000,
                financingType = FinancingType.CASH,
                titleDocuments = emptyList(),
            ),
        )

        val page = render(get("/find-property?step=review"))

        assertEquals("Achat, usage résidentiel", value(page, "project"))
        assertEquals("Terrain · 400 m² minimum", value(page, "property"))
        assertTrue(value(page, "price").contains("10M\u00a0FCFA"))
        assertTrue(value(page, "price").contains("≈ 25K\u00a0FCFA/m² pour 400 m²"))
        assertEquals("Achat prévu", page.selectFirst("[data-review-move-in-term]")?.text())
        assertEquals("Comptant", value(page, "financing"))
        assertEquals("Aucun document exigé", value(page, "titleDocuments"))
        assertTrue(page.select("dt").any { it.text() == "Budget total" })
    }

    @Test
    fun `a rental review has no purchase rows`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property?step=review"))

        assertEquals("Location, usage résidentiel", value(page, "project"))
        assertTrue(page.select("dt").any { it.text() == "Budget mensuel" })
        assertNull(page.selectFirst("[data-review-value=financing]"))
        assertNull(page.selectFirst("[data-review-value=titleDocuments]"))
    }

    @Test
    fun `waiting confirmation shows the inbox callout ahead of the steps`() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate(
                "ray@gmail.com",
                "+237670000001",
                ContactPeriodType.EVENING,
                ListingType.SALE,
                confirmationRequired = true,
                confirmationTtlHours = 72,
                maskedEmail = "ra•••@gmail.com",
            ),
        )

        val page = render(get("/find-property?step=confirmation"))

        val text = page.text()
        assertEquals("Demande enregistrée — Ndopify", page.title())
        assertEquals("Demande enregistrée", page.selectFirst("#confirmation-title")?.text())
        assertTrue(text.contains("Elle part chez les agents dès que votre adresse est confirmée"))
        val alert = assertNotNull(page.selectFirst(".alert.alert--info"))
        assertTrue(alert.text().contains("Vérifiez votre adresse e-mail"))
        assertTrue(alert.text().contains("Ouvrez l'e-mail envoyé à"))
        assertEquals("ra•••@gmail.com", alert.selectFirst("[data-done-email]")?.text())
        assertTrue(alert.text().contains("72"))
        assertTrue(alert.text().contains("votre demande expire"))
        assertEquals("ol", alert.nextElementSibling()?.tagName())
        assertFalse(text.contains("Un agent vous est attribué"))
    }

    @Test
    fun `a refused confirmation omits the window line`() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate(
                "ray@gmail.com",
                "+237670000001",
                ContactPeriodType.EVENING,
                confirmationRequired = true,
                confirmationTtlHours = 0,
                maskedEmail = "",
            ),
        )

        val text = render(get("/find-property?step=confirmation")).text()

        assertTrue(text.contains("Ouvrez l'e-mail envoyé à"))
        assertFalse(text.contains("Sans confirmation sous"))
    }

    @Test
    fun `a waiting confirmation keeps the server's window`() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate(
                "ray@gmail.com",
                "+237670000001",
                ContactPeriodType.EVENING,
                confirmationRequired = true,
                confirmationTtlHours = 72,
                maskedEmail = "",
            ),
        )

        val text = render(get("/find-property?step=confirmation")).text()

        assertTrue(text.contains("Sans confirmation sous 72"))
    }

    @Test
    fun `a sent-directly confirmation never mentions a confirmation e-mail`() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate(
                "ray@gmail.com",
                "+237670000001",
                ContactPeriodType.EVENING,
                ListingType.SALE,
                confirmationRequired = false,
                maskedEmail = "ra•••@gmail.com",
            ),
        )

        val page = render(get("/find-property?step=confirmation"))

        val text = page.text()
        assertEquals("Demande envoyée", page.selectFirst("#confirmation-sent-title")?.text())
        assertTrue(text.contains("Vous n'avez rien à confirmer"))
        assertTrue(text.contains("envoyée aux agents"))
        assertFalse(text.contains("Vérifiez votre adresse e-mail"))
    }

    @Test
    fun `sale confirmation names the sales agent`() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate("ray@gmail.com", "+237670000001", ContactPeriodType.EVENING, ListingType.SALE),
        )

        val page = render(get("/find-property?step=confirmation"))

        val text = page.text()
        assertTrue(text.contains("Un agent vente vous est attribué"))
        assertTrue(text.contains("qui traite les ventes"))
        assertTrue(text.contains("Vous visitez des biens à acheter"))
        assertTrue(text.contains("signature de la vente"))
        assertFalse(text.contains("Un agent vous est attribué"))
    }

    @Test
    fun `a sale waiting confirmation words a purchase, never a rental`() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate(
                "ray@gmail.com",
                "+237670000001",
                ContactPeriodType.EVENING,
                ListingType.SALE,
                confirmationRequired = true,
                confirmationTtlHours = 72,
                maskedEmail = "ra•••@gmail.com",
            ),
        )

        val text = render(get("/find-property?step=confirmation")).text()

        assertTrue(text.contains("Vous visitez des biens à acheter"))
        assertTrue(text.contains("signature de la vente"))
        assertFalse(text.contains("Vous visitez des biens vérifiés"))
    }

    @Test
    fun confirmation() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate("ray@gmail.com", "+237670000001", ContactPeriodType.EVENING),
        )

        val page = render(get("/find-property?step=confirmation"))

        assertEquals("Demande envoyée — Ndopify", page.title())
        assertEquals("Demande envoyée", page.selectFirst("#confirmation-sent-title")?.text())
        assertEquals("ra•••@gmail.com", page.selectFirst("[data-done-email]")?.text())
        assertEquals("+237670000001", page.selectFirst("[data-done-whatsapp]")?.text())
        assertEquals("le soir", page.selectFirst("[data-done-period]")?.text())
        assertNull(page.selectFirst("[data-progress-block]"))
        assertNull(page.selectFirst("form"))
        assertEquals(tenant.publicPortalUrl, page.selectFirst(".cta-row a")?.attr("href"))
    }

    @Test
    fun `every step after the first shows the project pill`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(listingType = ListingType.SALE))

        val page = render(get("/find-property?step=area"))

        val pill = assertNotNull(page.selectFirst(".progress__head .project-tag"))
        assertEquals("Achat", pill.selectFirst("[data-project-label]")?.text())
        assertEquals("p", pill.tagName())
        assertEquals("", pill.attr("role"))
        assertEquals("", pill.attr("tabindex"))
        assertNull(pill.selectFirst("a, button"))
    }

    @Test
    fun `a rental step reads Location`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val page = render(get("/find-property?step=area"))

        assertEquals("Location", page.selectFirst(".progress__head [data-project-label]")?.text())
    }

    @Test
    fun `step 1 shows no project pill`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, PendingMandate(listingType = ListingType.SALE))

        assertNull(render(get("/find-property?step=need")).selectFirst(".project-tag"))
    }

    @Test
    fun `the confirmation never shows the project pill`() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate("ray@gmail.com", "+237670000001", ContactPeriodType.EVENING, ListingType.SALE),
        )

        val page = render(get("/find-property?step=confirmation"))

        assertNull(page.selectFirst(".confirmation__head [data-project-label]"))
        assertEquals("Demande envoyée", page.selectFirst("#confirmation-sent-title")?.text())
    }

    @Test
    fun `renders the steps the page-script test runs find-property js on`() {
        val residentialSale = complete.copy(listingType = ListingType.SALE, propertyType = null, furnitureType = null)
        val steps = mapOf(
            "find-property-residential-sale" to ("property" to residentialSale),
            "find-budget-building-sale" to ("budget" to buildingSale),
        )
        for ((name, step) in steps) {
            session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, step.second)
            ScriptFixtures.write(name, render(get("/find-property?step=${step.first}")))
        }
    }

    @Test
    fun `renders the area step the page-script test runs find-property js on`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        ScriptFixtures.write("find-area", render(get("/find-property?step=area"), SlimSelectAdvice(true)))
    }

    private fun render(request: MockHttpServletRequestBuilder): Document {
        val response = mvc.perform(request.session(session)).andReturn().response
        assertEquals(200, response.status)
        return Jsoup.parse(response.getContentAsString(Charsets.UTF_8))
    }

    /* Renders with the deployment's slim-select switch (#406) registered, as the app's own advice is. */
    private fun render(request: MockHttpServletRequestBuilder, advice: SlimSelectAdvice): Document {
        // A Thymeleaf engine binds to one application context: the advised render needs its own.
        val engine = SpringTemplateEngine().apply {
            setTemplateResolver(
                ClassLoaderTemplateResolver().apply {
                    prefix = "templates/"
                    suffix = ".html"
                    characterEncoding = "UTF-8"
                },
            )
        }
        val advised = MockMvcBuilders.standaloneSetup(FindPropertyController(mandateClient, locationClient, tenantContext, clock))
            .setControllerAdvice(advice)
            .setViewResolvers(
                ThymeleafViewResolver().apply {
                    templateEngine = engine
                    characterEncoding = "UTF-8"
                },
            )
            .build()
        val response = advised.perform(request.session(session)).andReturn().response
        assertEquals(200, response.status)
        return Jsoup.parse(response.getContentAsString(Charsets.UTF_8))
    }

    private fun form(page: Document) = page.select("form[data-find-form]").single()

    private fun value(page: Document, key: String): String =
        page.selectFirst("[data-review-value=$key]")!!.wholeText().trim()

    @Test
    fun `the phone check says it can't verify the number`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, buildingSale)

        val block = render(get("/find-property?step=contact")).selectFirst("[data-phone-unavailable]")!!

        assertEquals("Vérification du numéro impossible", block.selectFirst(".alert__title")?.text())
        assertEquals(
            "Vérifiez votre connexion, puis rechargez la page.",
            block.selectFirst(".alert__title")?.nextElementSibling()?.text(),
        )
    }
}
