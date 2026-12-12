package com.wutsi.ndopify.npc.ui.offerproperty

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.service.TenantFixtures.TENANT
import com.wutsi.ndopify.npc.ui.ScriptFixtures
import com.wutsi.ndopify.npc.ui.findproperty.SubmittedMandate
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.web.core.service.TenantContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpSession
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

/**
 * Renders `templates/offer-property.html` through [OfferPropertyController] with a real Thymeleaf engine, to catch
 * template mistakes (expressions, conditions, pre-filled values) that [OfferPropertyControllerTest] can't see.
 */
class OfferPropertyTemplateTest {
    private val mandateClient = mock<NdMandateClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private lateinit var session: MockHttpSession
    private lateinit var mvc: MockMvc

    private val clock = Clock.fixed(Instant.parse("2026-10-21T10:00:00Z"), ZoneOffset.UTC)

    private val locations = listOf(
        Location(id = 2220957, name = "Yaoundé", type = LocationType.CITY, country = "CM"),
        Location(id = 1001, parentId = 2220957, name = "Bastos", type = LocationType.NEIGHBORHOOD, country = "CM"),
    )

    private val complete = PendingListingTest.COMPLETE

    private val sale = complete.copy(
        listingType = ListingType.SALE,
        propertyCategory = PropertyCategory.RESIDENTIAL,
        propertyType = "LAND",
        area = 800,
        priceAmount = 45_000_000L,
        advanceRent = null,
        securityDeposit = null,
        rooms = null,
        furnitureType = null,
        parkings = null,
    )

    private val buildingSale = complete.copy(
        listingType = ListingType.SALE,
        propertyCategory = PropertyCategory.COMMERCIAL,
        propertyType = "BUILDING",
        area = 850,
        priceAmount = 250_000_000L,
        advanceRent = null,
        securityDeposit = null,
        rooms = null,
        furnitureType = null,
        parkings = null,
        levels = 3,
        units = 12,
        roadAccess = null,
    )

    private val tenant = TENANT.copy(
        name = "Ndopify Cameroun",
        logoUrl = "https://cdn.ndopify.com/tenant/1/logo.png",
        publicPortalUrl = "https://www.ndopify.com",
    )

    companion object {
        const val OWNER = "https://www.ndopify.com/owner"
        const val OWNER_SELL = "https://www.ndopify.com/owner/sell"
        const val STEPS = "property,address,terms,features,amenities,contact,review"
    }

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
        mvc = MockMvcBuilders
            .standaloneSetup(OfferPropertyController(mandateClient, locationClient, tenantContext, clock))
            .setViewResolvers(viewResolver)
            .build()
        session = MockHttpSession()
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, complete)
    }

    @ParameterizedTest
    @ValueSource(strings = ["property", "address", "terms", "features", "amenities", "contact", "review"])
    fun `every step has a Quitter button to the owner page`(step: String) {
        val page = render(get("/offer-property?step=$step"))

        val exit = assertNotNull(page.selectFirst("a[data-exit]"))
        assertEquals("Quitter", exit.text())
        assertEquals(OWNER, exit.attr("href"))
    }

    @ParameterizedTest
    @ValueSource(strings = ["property", "address", "terms", "features", "amenities", "contact", "review"])
    fun `every step posts to its own action`(step: String) {
        val page = render(get("/offer-property?step=$step"))

        val form = page.select("form[data-offer-form]").single()
        assertEquals("post", form.attr("method"))
        assertEquals("/offer-property/$step", form.attr("action"))
        assertEquals(1, page.select("form[action=/offer-property/$step]").size)
        assertEquals(listOf(step), page.select("[data-step]").map { it.attr("data-step") })
        assertEquals("Étape ${STEPS.split(",").indexOf(step) + 1} sur 7", page.selectFirst("[data-progress-label]")?.text())
    }

    @Test
    fun `confirmation CTA goes to the owner page`() {
        val page = confirmation()

        assertEquals("Quitter", page.selectFirst("a[data-exit]")?.text())
        assertEquals(OWNER, page.selectFirst("a[data-exit]")?.attr("href"))
        val cta = assertNotNull(page.selectFirst(".cta-row a.btn--primary"))
        assertEquals("Retour à l'accueil", cta.text())
        assertEquals(OWNER, cta.attr("href"))
    }

    @Test
    fun `no Quitter nor CTA without public portal`() {
        doReturn(TENANT).whenever(tenantContext).getTenant()

        assertNull(render(get("/offer-property?step=property")).selectFirst("a[data-exit]"))
        val page = confirmation()
        assertNull(page.selectFirst("a[data-exit]"))
        assertNull(page.selectFirst(".cta-row a"))
        assertEquals("/assets/images/logo.png", page.selectFirst(".site-header__brand img")?.attr("src"))
    }

    @Test
    fun `header shows the tenant's logo`() {
        val logo = render(get("/offer-property?step=property")).selectFirst(".site-header__brand img")!!

        assertEquals(tenant.logoUrl, logo.attr("src"))
        assertEquals(tenant.name, logo.attr("alt"))
    }

    @Test
    fun `property step has no previous button`() {
        session.removeAttribute(PendingListing.SESSION_ATTRIBUTE)

        val page = render(get("/offer-property"))

        assertEquals("Proposer un bien — Ndopify", page.title())
        assertNull(page.selectFirst("[data-prev]"))
        assertEquals("Suivant", page.selectFirst("[data-next]")?.text())
        assertEquals(listOf("RESIDENTIAL", "COMMERCIAL"), page.select("input[name=propertyCategory]").map { it.attr("value") })
        assertTrue(page.select("input[name=propertyCategory][checked]").isEmpty())
    }

    @Test
    fun `the first step asks to rent or sell`() {
        val page = render(get("/offer-property"))

        assertEquals("Quel est votre projet ?", page.selectFirst("h3")?.text())
        assertEquals(
            listOf("RENTAL", "SALE"),
            page.select("input[name=listingType]").map { it.attr("value") },
        )
        assertEquals("Mettre en location", page.selectFirst("input[name=listingType][value=RENTAL]")!!.parent()!!.text().substringBefore(" Votre"))
        assertTrue(page.selectFirst("input[name=listingType][value=SALE]")!!.parent()!!.text().startsWith("Vendre"))
        assertFalse(page.text().contains("Loyer"))
    }

    @Test
    fun `a sale session ticks Vendre and words the project`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, PendingListing(listingType = ListingType.SALE))

        val page = render(get("/offer-property?step=property"))

        assertTrue(page.selectFirst("input[name=listingType][value=SALE]")!!.hasAttr("checked"))
        assertFalse(page.selectFirst("input[name=listingType][value=RENTAL]")!!.hasAttr("checked"))
        assertTrue(page.text().contains("présente votre bien aux acheteurs"))
        assertEquals("SALE", page.selectFirst("form[data-offer-form]")?.attr("data-listing-type"))
    }

    @Test
    fun `starting again shows an empty property step`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, complete)

        val page = render(get("/offer-property"))

        assertEquals("Étape 1 sur 7", page.selectFirst("[data-progress-label]")?.text())
        assertTrue(page.select("input[name=listingType][checked]").isEmpty())
        assertTrue(page.select("input[name=propertyCategory][checked]").isEmpty())
    }

    @Test
    fun `a sale terms step asks the sale price without the rental terms`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, sale)

        val page = render(get("/offer-property?step=terms"))

        assertEquals("Prix de vente souhaité", page.selectFirst("label[for=priceAmount]")?.text())
        assertEquals("FCFA", page.selectFirst(".input-unit__suffix")?.text())
        assertNull(page.selectFirst("select[name=advanceRent]"))
        assertNull(page.selectFirst("select[name=securityDeposit]"))
        assertNull(page.selectFirst("#leaseTerm"))
        assertNotNull(page.selectFirst("input[name=availableFrom]"))
    }

    @Test
    fun `a rental terms step keeps the monthly rent and its terms`() {
        val page = render(get("/offer-property?step=terms"))

        assertEquals("Loyer mensuel souhaité", page.selectFirst("label[for=priceAmount]")?.text())
        assertEquals("FCFA / mois", page.selectFirst(".input-unit__suffix")?.text())
        assertNotNull(page.selectFirst("select[name=advanceRent]"))
        assertNotNull(page.selectFirst("select[name=securityDeposit]"))
    }

    @Test
    fun `a rental terms step asks the lease term after the deposit`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, complete.copy(leaseTerm = null))

        val page = render(get("/offer-property?step=terms"))

        val select = assertNotNull(page.selectFirst("select#leaseTerm[name=leaseTerm][required]"))
        assertEquals("Durée du bail", page.selectFirst("label[for=leaseTerm]")?.text())
        assertEquals(listOf("Choisissez une durée") + (1..12).map { "$it mois" }, select.select("option").map { it.text() })
        assertEquals(listOf(""), select.select("option[selected]").map { it.attr("value") })
        assertEquals(
            listOf("securityDeposit", "leaseTerm", "availableFrom"),
            page.select("#securityDeposit, #leaseTerm, #availableFrom").map { it.id() },
        )
    }

    @Test
    fun `a rental terms step keeps the chosen lease term`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, complete.copy(leaseTerm = 12))

        val page = render(get("/offer-property?step=terms"))

        assertEquals(listOf("12"), page.select("#leaseTerm option[selected]").map { it.attr("value") })
    }

    @Test
    fun `other steps link to the previous one`() {
        assertEquals(
            "/offer-property?step=property",
            render(get("/offer-property?step=address")).selectFirst("a[data-prev]")?.attr("href"),
        )
        assertEquals(
            "/offer-property?step=terms",
            render(get("/offer-property?step=features")).selectFirst("a[data-prev]")?.attr("href"),
        )
        assertEquals(
            "/offer-property?step=contact",
            render(get("/offer-property?step=review")).selectFirst("a[data-prev]")?.attr("href"),
        )
    }

    @Test
    fun `address step pre-fills the city and neighbourhood`() {
        val page = render(get("/offer-property?step=address"))

        assertEquals("/locations", page.selectFirst("form[data-offer-form]")?.attr("data-locations-url"))
        val city = page.select("select#cityId option").filter { it.attr("value").isNotEmpty() }.single()
        assertEquals("2220957", city.attr("value"))
        assertEquals("Yaoundé", city.text())
        assertTrue(city.hasAttr("selected"))
        val neighborhood = page.select("select#neighborhoodId option").filter { it.attr("value").isNotEmpty() }.single()
        assertEquals("1001", neighborhood.attr("value"))
        assertEquals("Bastos", neighborhood.text())
        assertNull(page.selectFirst("[data-group=neighborhoodId]")?.attr("hidden")?.takeIf { it.isNotEmpty() })
        assertNull(page.selectFirst("input[name=address], input[name=precision], textarea"))
    }

    @Test
    fun `address step without answers shows the placeholders only`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, PendingListing(listingType = ListingType.RENTAL, propertyCategory = PropertyCategory.RESIDENTIAL))

        val page = render(get("/offer-property?step=address"))

        assertEquals(1, page.select("select#cityId option").size)
        assertTrue(page.selectFirst("[data-group=neighborhoodId]")!!.hasAttr("hidden"))
        assertFalse(page.selectFirst("[data-neighborhoods-empty]")!!.hasAttr("hidden"))
    }

    @Test
    fun `terms step shows the tenant currency and date bounds`() {
        val page = render(get("/offer-property?step=terms"))

        val today = FORMATTER.today(clock)
        assertEquals("${FORMATTER.currency()} / mois", page.selectFirst(".input-unit__suffix")?.text())
        val date = page.selectFirst("input[name=availableFrom]")!!
        assertEquals("date", date.attr("type"))
        assertEquals(today.toString(), date.attr("min"))
        assertEquals(today.plusDays(365).toString(), date.attr("max"))
        assertEquals(complete.availableFrom.toString(), date.attr("value"))
        assertEquals("150${' '}000".replace(' ', ' '), page.selectFirst("input[name=priceAmount]")?.attr("value")?.replace(' ', ' '))
        assertEquals("3", page.selectFirst("select[name=advanceRent] option[selected]")?.attr("value"))
        assertEquals("2", page.selectFirst("select[name=securityDeposit] option[selected]")?.attr("value"))
        assertEquals("Aucune avance", page.selectFirst("select[name=advanceRent] option[value='']")?.text())
        assertEquals("Aucune caution", page.selectFirst("select[name=securityDeposit] option[value='']")?.text())
        assertEquals(
            (1..24).map { "$it" },
            page.select("select[name=advanceRent] option").map { it.attr("value") }.drop(1)
        )
        assertEquals(
            (1..24).map { "$it" },
            page.select("select[name=securityDeposit] option").map { it.attr("value") }.drop(1)
        )
        assertFalse(page.selectFirst("select[name=securityDeposit]")!!.hasAttr("required"))
    }

    @Test
    fun `terms step shows the errors`() {
        val page = render(
            post("/offer-property/terms")
                .param("priceAmount", "10")
                .param("securityDeposit", "25")
                .param("availableFrom", "2020-01-01"),
        )

        val date = page.selectFirst("input[name=availableFrom]")!!
        assertEquals("true", date.attr("aria-invalid"))
        val error = page.selectFirst("#availableFrom-error")!!
        assertFalse(error.hasAttr("hidden"))
        assertTrue(error.selectFirst("[data-error-text]")!!.text().isNotBlank())
        assertEquals("true", page.selectFirst("input[name=priceAmount]")?.attr("aria-invalid"))
        assertTrue(page.select("#securityDeposit-error").first()!!.hasAttr("hidden").not())
        assertEquals("true", page.selectFirst("#leaseTerm")?.attr("aria-invalid"))
        assertEquals("Indiquez la durée du bail.", page.selectFirst("#leaseTerm-error")?.text())
        assertFalse(page.selectFirst("#leaseTerm-error")!!.hasAttr("hidden"))
    }

    @Test
    fun `features step shows the missing parking answer under its own question`() {
        val page = render(
            post("/offer-property/features")
                .param("propertyType", "APARTMENT").param("furnitureType", "UNFURNISHED").param("rooms", "2"),
        )

        val error = page.selectFirst("#hasParking-error")!!
        assertFalse(error.hasAttr("hidden"))
        assertEquals("Indiquez si le bien a un parking ou un garage.", error.selectFirst("[data-error-text]")!!.text())
        assertEquals("true", page.selectFirst("[data-group=hasParking]")!!.attr("aria-invalid"))
        assertTrue(page.selectFirst("#parkings-error")!!.hasAttr("hidden"))
        assertFalse(page.selectFirst("[data-group=parkings]")!!.hasAttr("aria-invalid"))
    }

    @Test
    fun `features step keeps Oui checked and asks for the places`() {
        val page = render(
            post("/offer-property/features").param("propertyType", "APARTMENT").param("furnitureType", "UNFURNISHED")
                .param("rooms", "2").param("hasParking", "YES"),
        )

        assertTrue(page.selectFirst("input[name=hasParking][value=YES]")!!.hasAttr("checked"))
        assertFalse(page.selectFirst("input[name=hasParking][value=NO]")!!.hasAttr("checked"))
        val error = page.selectFirst("#parkings-error")!!
        assertFalse(error.hasAttr("hidden"))
        assertEquals("Indiquez le nombre de places.", error.selectFirst("[data-error-text]")!!.text())
        assertEquals("true", page.selectFirst("[data-group=parkings]")!!.attr("aria-invalid"))
        assertTrue(page.selectFirst("#hasParking-error")!!.hasAttr("hidden"))
        assertFalse(page.selectFirst("[data-group=hasParking]")!!.hasAttr("aria-invalid"))
    }

    @Test
    fun `features step without JS shows every residential question`() {
        val page = render(get("/offer-property?step=features"))

        assertEquals(
            // #304: a rental offers neither land nor a building.
            listOf("APARTMENT", "HOUSE", "ROOM", "STUDIO", "DUPLEX"),
            page.select("input[name=propertyType]").map { it.attr("value") },
        )
        assertEquals("Villa, maison", page.select("input[name=propertyType][value=HOUSE]").first()!!.parent()!!.text())
        assertTrue(page.select("input[name=propertyType][value=APARTMENT]").first()!!.hasAttr("checked"))
        assertTrue(page.select("input[name=furnitureType][value=UNFURNISHED]").first()!!.hasAttr("checked"))
        assertTrue(page.select("input[name=rooms][value=3]").first()!!.hasAttr("checked"))
        assertTrue(page.select("input[name=hasParking][value=NO]").first()!!.hasAttr("checked"))
        assertEquals(listOf("1", "2", "3+"), page.select("input[name=parkings]").map { it.attr("value") })
        assertTrue(page.selectFirst("[data-group=area]")!!.hasAttr("hidden"))
        assertEquals(listOf("1", "2", "3", "4", "5+"), page.select("input[name=rooms]").map { it.attr("value") })
    }

    @Test
    fun `a sale residential step offers residential land and no room`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, sale.copy(propertyType = null))

        val page = render(get("/offer-property?step=features"))

        assertEquals(
            listOf("APARTMENT", "HOUSE", "STUDIO", "DUPLEX", "LAND"),
            page.select("input[name=propertyType]").map { it.attr("value") },
        )
        // Before a type, without JS, the usage's questions are rendered, none required (#304 AC 2): the furniture too.
        assertFalse(page.selectFirst("[data-group=furnitureType]")!!.hasAttr("hidden"))
        assertTrue(page.select("input[name=furnitureType]").none { it.hasAttr("required") })
        assertEquals("Terrain", page.selectFirst("input[name=propertyType][value=LAND]")!!.parent()!!.text())
        assertEquals("SALE", page.selectFirst("form[data-offer-form]")?.attr("data-listing-type"))
    }

    @Test
    fun `a sale commercial step offers land under both usages`() {
        session.setAttribute(
            PendingListing.SESSION_ATTRIBUTE,
            sale.copy(propertyCategory = PropertyCategory.COMMERCIAL, propertyType = "LAND"),
        )

        val page = render(get("/offer-property?step=features"))

        assertEquals(
            // A building is appended after the land it no longer shares (#304).
            listOf("OFFICE", "RETAIL", "INDUSTRIAL", "LAND", "BUILDING"),
            page.select("input[name=propertyType]").map { it.attr("value") },
        )
        assertTrue(page.selectFirst("input[name=propertyType][value=LAND]")!!.hasAttr("checked"))
        assertEquals("Terrain", page.selectFirst("input[name=propertyType][value=LAND]")!!.parent()!!.text())
    }

    @Test
    fun `a land sale asks its documents and the plot surface`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, sale)

        val page = render(get("/offer-property?step=features"))

        assertEquals("Surface du terrain estimée", page.selectFirst("[data-area-label]")?.text())
        assertFalse(page.selectFirst("[data-group=area]")!!.hasAttr("hidden"))
        assertTrue(page.select("input[name=area]").all { it.hasAttr("required") })
        assertFalse(page.selectFirst("[data-group=ownershipDocuments]")!!.hasAttr("hidden"))
        assertEquals(
            listOf("LAND_TITLE", "SURVEY_PLAN", "CERTIFICATE_OF_OWNERSHIP"),
            page.select("input[name=ownershipDocuments]").map { it.attr("value") },
        )
        assertTrue(page.text().contains("vous pouvez cocher plusieurs documents, ou aucun"))
        assertFalse(page.select("input[name=ownershipDocuments]").first()!!.hasAttr("required"))
    }

    @Test
    fun `a villa sale keeps its documents`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, sale.copy(propertyType = "HOUSE", area = null))

        val page = render(get("/offer-property?step=features"))

        assertFalse(page.selectFirst("[data-group=ownershipDocuments]")!!.hasAttr("hidden"))
        assertEquals("Surface estimée", page.selectFirst("[data-area-label]")?.text())
        assertTrue(page.selectFirst("[data-group=area]")!!.hasAttr("hidden"))
    }

    @Test
    fun `a sale renders every question of its usage, none required, before its type is chosen`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, sale.copy(propertyType = null))

        val page = render(get("/offer-property?step=features"))

        // Without JS the visitor must see what the type it picks will ask (#304 AC 2); offer-property.js hides them
        // until a type is chosen. The server checks them once the type is posted.
        for (group in listOf("furnitureType", "rooms", "hasParking", "parkings", "area")) {
            assertFalse(page.selectFirst("[data-group=$group]")!!.hasAttr("hidden"), group)
        }
        assertTrue(page.selectFirst("[data-building-counts]")!!.hasAttr("hidden"))
        assertTrue(page.select("input[name=furnitureType]").none { it.hasAttr("required") })
        assertTrue(page.select("input[name=rooms]").none { it.hasAttr("required") })
        assertTrue(page.select("input[name=hasParking]").none { it.hasAttr("required") })
        assertTrue(page.select("input[name=parkings]").none { it.hasAttr("required") })
        assertTrue(page.select("input[name=area]").none { it.hasAttr("required") })
        assertNotNull(page.selectFirst("[data-group=ownershipDocuments]:not([hidden])"))
    }

    @Test
    fun `a commercial sale renders its surface and a building's counts before its type is chosen`() {
        session.setAttribute(
            PendingListing.SESSION_ATTRIBUTE,
            sale.copy(propertyCategory = PropertyCategory.COMMERCIAL, propertyType = null),
        )

        val page = render(get("/offer-property?step=features"))

        assertFalse(page.selectFirst("[data-group=area]")!!.hasAttr("hidden"))
        assertTrue(page.select("input[name=area]").none { it.hasAttr("required") })
        assertFalse(page.selectFirst("[data-building-counts]")!!.hasAttr("hidden"))
        assertNotNull(page.selectFirst("[data-group=ownershipDocuments]:not([hidden])"))
    }

    @Test
    fun `a sold villa asks its furniture, its rooms and shows its documents`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, sale.copy(propertyType = null))

        mvc.perform(
            post("/offer-property/features").session(session)
                .param("propertyType", "HOUSE")
                .param("furnitureType", "UNFURNISHED")
                .param("rooms", "3")
                .param("hasParking", "NO"),
        ).andReturn()
        val page = render(get("/offer-property?step=features"))

        assertTrue(page.select("[data-group=furnitureType]").attr("hidden").isEmpty())
        assertTrue(page.select("[data-group=rooms]").attr("hidden").isEmpty())
        // A residential non-land type has no surface (#304).
        assertTrue(page.select("[data-group=area]").attr("hidden").isNotEmpty())
        assertFalse(page.selectFirst("[data-group=ownershipDocuments]")!!.hasAttr("hidden"))
        assertNotNull(page.selectFirst("input[name=ownershipDocuments][value=LAND_TITLE]"))
    }

    @Test
    fun `a land sale asks no rooms nor parking`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, sale)

        val page = render(get("/offer-property?step=features"))

        assertTrue(page.selectFirst("[data-group=rooms]")!!.hasAttr("hidden"))
        assertTrue(page.selectFirst("[data-group=hasParking]")!!.hasAttr("hidden"))
        assertTrue(page.selectFirst("[data-group=parkings]")!!.hasAttr("hidden"))
        assertTrue(page.select("input[name=rooms]").isNotEmpty())
        assertTrue(page.select("input[name=rooms]").none { it.hasAttr("required") })
        assertTrue(page.select("input[name=hasParking]").none { it.hasAttr("required") })
        assertTrue(page.select("input[name=parkings]").none { it.hasAttr("required") })
        assertFalse(page.selectFirst("[data-group=ownershipDocuments]")!!.hasAttr("hidden"))
    }

    @Test
    fun `a house sale requires its rooms and parking and keeps its documents`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, sale.copy(propertyType = "HOUSE", area = null))

        val page = render(get("/offer-property?step=features"))

        assertTrue(page.select("input[name=rooms]").isNotEmpty())
        assertTrue(page.select("input[name=hasParking]").isNotEmpty())
        assertTrue(page.select("input[name=parkings]").isNotEmpty())
        assertTrue(page.select("input[name=rooms]").all { it.hasAttr("required") })
        assertTrue(page.select("input[name=hasParking]").all { it.hasAttr("required") })
        assertTrue(page.select("input[name=parkings]").all { it.hasAttr("required") })
        assertFalse(page.selectFirst("[data-group=ownershipDocuments]")!!.hasAttr("hidden"))
    }

    @Test
    fun `a rental requires its questions and shows no documents`() {
        val page = render(get("/offer-property?step=features"))

        assertTrue(page.select("input[name=rooms]").all { it.hasAttr("required") })
        assertTrue(page.select("input[name=hasParking]").all { it.hasAttr("required") })
        assertTrue(page.select("input[name=parkings]").all { it.hasAttr("required") })
        assertTrue(page.selectFirst("[data-group=ownershipDocuments]")!!.hasAttr("hidden"))
    }

    @Test
    fun `a rental asks no documents`() {
        val page = render(get("/offer-property?step=features"))

        assertTrue(page.selectFirst("[data-group=ownershipDocuments]")!!.hasAttr("hidden"))
        assertEquals("RENTAL", page.selectFirst("form[data-offer-form]")?.attr("data-listing-type"))
    }

    @Test
    fun `the sale features step has the price per square metre hook`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, sale)

        val page = render(get("/offer-property?step=features"))

        val hook = assertNotNull(page.selectFirst("[data-price-per-sqm]"))
        assertTrue(hook.text().isBlank())
        assertEquals(",", page.selectFirst("form[data-offer-form]")?.attr("data-decimal-separator"))
    }

    @Test
    fun `a building sale is offered under commercial only, with Immeuble entier`() {
        session.setAttribute(
            PendingListing.SESSION_ATTRIBUTE,
            buildingSale.copy(propertyType = null, area = null),
        )

        val commercial = render(get("/offer-property?step=features"))

        assertEquals(
            listOf("OFFICE", "RETAIL", "INDUSTRIAL", "LAND", "BUILDING"),
            commercial.select("input[name=propertyType]").map { it.attr("value") },
        )
        assertEquals(
            "Immeuble entier",
            commercial.selectFirst("input[name=propertyType][value=BUILDING]")?.parent()?.text()?.replace('\u00a0', ' '),
        )

        session.setAttribute(
            PendingListing.SESSION_ATTRIBUTE,
            buildingSale.copy(
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = null,
                area = null,
            ),
        )

        val residential = render(get("/offer-property?step=features"))

        assertEquals(
            listOf("APARTMENT", "HOUSE", "STUDIO", "DUPLEX", "LAND"),
            residential.select("input[name=propertyType]").map { it.attr("value") },
        )
    }

    @Test
    fun `a building sale's features step requires its counts and asks no parking`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, buildingSale)

        val page = render(get("/offer-property?step=features"))

        val counts = assertNotNull(page.selectFirst("[data-building-counts]"))
        assertFalse(counts.hasAttr("hidden"))
        assertEquals(
            "Étages (1 à 30)",
            page.selectFirst("label[for=levels]")?.text()?.replace('\u00a0', ' '),
        )
        assertEquals(
            "Unités (1 à 500)",
            page.selectFirst("label[for=units]")?.text()?.replace('\u00a0', ' '),
        )
        assertEquals("3", page.selectFirst("#levels")?.attr("value"))
        assertEquals("12", page.selectFirst("#units")?.attr("value"))
        assertTrue(page.select("input[name=levels]").all { it.hasAttr("required") })
        assertTrue(page.select("input[name=units]").all { it.hasAttr("required") })
        assertNull(page.selectFirst("input[name=levelsAny], input[name=unitsAny]"))
        assertNull(page.selectFirst("[data-group=hasParking]"))
        assertNull(page.selectFirst("[data-group=parkings]"))
        assertNull(page.selectFirst("input[name=rooms]"))
    }

    @Test
    fun `a rental building is asked no counts`() {
        session.setAttribute(
            PendingListing.SESSION_ATTRIBUTE,
            complete.copy(
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = "BUILDING",
                rooms = null,
                furnitureType = null,
                parkings = null,
            ),
        )

        val page = render(get("/offer-property?step=features"))

        assertTrue(page.selectFirst("[data-building-counts]")!!.hasAttr("hidden"))
        assertNotNull(page.selectFirst("input[name=hasParking]"))
    }

    @Test
    fun `a building sale's review reads its counts once`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, buildingSale)

        val page = render(get("/offer-property?step=review"))

        // "Immeuble entier" comes from the labels map even though #304 dropped the type from CATEGORIES_BY_TYPE.
        assertEquals("Immeuble entier · 3 étages · 12 unités · 850 m²", value(page, "property"))
        assertNull(page.selectFirst("[data-review-value=levels]"))
        assertNull(page.selectFirst("[data-review-value=units]"))
        assertFalse(page.select(".review__term").map { it.text() }.contains("Équipements"))
        assertTrue(
            value(page, "terms")
                .contains("≈ " + FORMATTER.compactMoney(20_833_300) + "/unité pour 12 unités"),
        )
    }

    @Test
    fun `the progress follows the building sale's six steps`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, buildingSale)

        val features = render(get("/offer-property?step=features"))
        assertEquals("Étape 4 sur 6", features.selectFirst("[data-progress-label]")?.text())

        val review = render(get("/offer-property?step=review"))
        assertEquals("Étape 6 sur 6", review.selectFirst("[data-progress-label]")?.text())
    }

    @Test
    fun `a building sale's previous links skip the amenities step`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, buildingSale)

        // Contact goes back to the features step, not to the amenities step the branch doesn't have.
        assertEquals(
            "/offer-property?step=features",
            render(get("/offer-property?step=contact")).selectFirst("a[data-prev]")?.attr("href"),
        )
        assertEquals(
            "/offer-property?step=terms",
            render(get("/offer-property?step=features")).selectFirst("a[data-prev]")?.attr("href"),
        )
    }

    @Test
    fun `features step for commercial shows only the area`() {
        session.setAttribute(
            PendingListing.SESSION_ATTRIBUTE,
            complete.copy(propertyCategory = PropertyCategory.COMMERCIAL, propertyType = "OFFICE", area = 45),
        )

        val page = render(get("/offer-property?step=features"))

        assertEquals(
            listOf("OFFICE", "RETAIL", "INDUSTRIAL"),
            page.select("input[name=propertyType]").map { it.attr("value") },
        )
        assertNull(page.selectFirst("input[name=rooms]"))
        assertNull(page.selectFirst("input[name=furnitureType]"))
        assertNull(page.selectFirst("input[name=hasParking]"))
        assertNull(page.selectFirst("input[name=parkings]"))
        assertEquals("45", page.selectFirst("input[name=area]")?.attr("value"))
    }

    @Test
    fun `only the residential sale description names land`() {
        val rental = render(get("/offer-property?step=property"))
        assertNotNull(rental.selectFirst("[data-category-detail]"))
        val commercialRental = rental.selectFirst("input[value=COMMERCIAL]")!!.parent()!!
        assertFalse(commercialRental.text().contains("terrain"), commercialRental.text())
        // Both descriptions follow the rent / sell choice: the script rewrites each through its own hook.
        assertNotNull(commercialRental.selectFirst("[data-category-commercial-detail]"))

        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, complete.copy(listingType = ListingType.SALE))
        val salePage = render(get("/offer-property?step=property"))
        val commercialSale = salePage.selectFirst("input[value=COMMERCIAL]")!!.parent()!!
        assertFalse(commercialSale.text().contains("terrain"), commercialSale.text())
        assertNotNull(commercialSale.selectFirst("[data-category-commercial-detail]"))
        val residentialSale = salePage.selectFirst("input[value=RESIDENTIAL]")!!.parent()!!
        assertTrue(residentialSale.text().contains("terrain"), residentialSale.text())
    }

    @Test
    fun `amenities step pre-checks the saved answers`() {
        session.setAttribute(
            PendingListing.SESSION_ATTRIBUTE,
            complete.copy(roadAccess = "trackAccessibleByCar", amenities = setOf("waterMeter", "securityGuard")),
        )

        val page = render(get("/offer-property?step=amenities"))

        assertEquals(
            listOf("waterMeter", "securityGuard"),
            page.select("input[name=amenities][checked]").map { it.attr("value") },
        )
        assertEquals(11, page.select("input[name=amenities]").size)
        assertEquals(
            listOf("trackAccessibleByCar"),
            page.select("input[name=roadAccess][checked]").map { it.attr("value") },
        )
        assertEquals(3, page.select("input[name=roadAccess]").size)
    }

    // emptySet() is Kotlin's EmptySet, whose contains(String) SpEL can't call: the first visit has no amenity yet.
    @Test
    fun `amenities step renders without any amenity`() {
        session.setAttribute(
            PendingListing.SESSION_ATTRIBUTE,
            complete.copy(roadAccess = null, amenities = emptySet()),
        )

        val page = render(get("/offer-property?step=amenities"))

        assertEquals(11, page.select("input[name=amenities]").size)
        assertTrue(page.select("input[name=amenities][checked]").isEmpty())
    }

    @Test
    fun `contact step pre-fills the answers`() {
        val page = render(get("/offer-property?step=contact"))

        assertEquals("Ray", page.selectFirst("input[name=firstName]")?.attr("value"))
        assertEquals("Sponsible", page.selectFirst("input[name=lastName]")?.attr("value"))
        assertEquals("ray@gmail.com", page.selectFirst("input[name=email]")?.attr("value"))
        assertEquals("+237670000001", page.selectFirst("input[name=whatsappNumber]")?.attr("value"))
        assertEquals("MORNING", page.selectFirst("input[name=preferredContactPeriod][checked]")?.attr("value"))
    }

    @Test
    fun `contact step asks the nationality`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, complete.copy(nationality = null))

        val page = render(get("/offer-property?step=contact"))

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
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, complete.copy(nationality = null))

        val page = render(
            post("/offer-property/contact")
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
        assertEquals("MORNING", page.selectFirst("input[name=preferredContactPeriod][checked]")?.attr("value"))
        ScriptFixtures.write("offer-contact-errors", page)
    }

    @Test
    fun `the review lists the nationality and Modifier keeps it selected`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, complete.copy(nationality = "FR"))

        val review = render(get("/offer-property?step=review"))
        assertTrue(value(review, "contact").contains("Nationalité\u00a0: France"))

        val contact = render(get("/offer-property?step=contact&returnTo=review"))
        assertEquals(listOf("FR"), contact.select("#nationality option[selected]").map { it.attr("value") })
    }

    @Test
    fun `review shows every section and the edit links`() {
        val page = render(get("/offer-property?step=review"))

        assertEquals("Bien", page.select(".review__term").first()?.text())
        assertEquals("Location, usage résidentiel", value(page, "category"))
        assertEquals("Bastos, Yaoundé", value(page, "location"))
        assertTrue(value(page, "terms").contains("par mois"))
        assertTrue(value(page, "terms").contains("Caution de 2 mois"))
        val lines = value(page, "terms").lines().map { it.trim() }.filter { it.isNotEmpty() }
        val deposit = lines.indexOf("Caution de 2 mois")
        assertEquals("Bail de 12 mois", lines[deposit + 1])
        assertTrue(lines[deposit + 2].startsWith("Disponible dès"))
        assertFalse(value(page, "terms").contains("FCFA/m²"))
        assertTrue(value(page, "property").startsWith("Appartement"))
        assertEquals("Route bitumée, Compteur d'eau", value(page, "amenities"))
        assertTrue(value(page, "contact").contains("ray@gmail.com"))
        // Only the WhatsApp line is formatted by offer-property.js.
        assertEquals(
            listOf("+237670000001"),
            page.select("[data-review-value=contact] [data-phone]").map { it.text() },
        )
        assertEquals(
            listOf("property", "address", "terms", "features", "amenities", "contact")
                .map { "/offer-property?step=$it&returnTo=review" },
            page.select("a.review__edit").map { it.attr("href") },
        )
        assertEquals("Enregistrer mon bien", page.selectFirst("[data-submit]")?.text())
        assertNull(page.selectFirst("[data-submit-error]"))
    }

    @Test
    fun `the review form carries an unreachable honeypot`() {
        val page = render(get("/offer-property?step=review"))

        val input = assertNotNull(page.selectFirst("div[aria-hidden=true].visually-hidden input[name=website]"))
        assertEquals("-1", input.attr("tabindex"))
        assertEquals("off", input.attr("autocomplete"))
    }

    @Test
    fun `a sale review words the sale and its documents`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, sale.copy(ownershipDocuments = emptyList()))

        val page = render(get("/offer-property?step=review"))

        assertEquals("Vente, usage résidentiel", value(page, "category"))
        assertFalse(value(page, "terms").contains("par mois"))
        assertFalse(value(page, "terms").contains("Avance"))
        assertFalse(value(page, "terms").contains("Caution"))
        assertTrue(
            value(page, "terms")
                .contains("≈ " + FORMATTER.compactMoney(56_300) + "/m² pour " + MandateLabels.formatNumber(800) + " m²"),
        )
        assertFalse(value(page, "terms").contains("56300"))
        assertEquals("Document de propriété", page.selectFirst("[data-review-ownershipDocuments] .review__term")?.text())
        assertEquals("Aucun document déclaré", value(page, "ownershipDocuments"))
        assertTrue(page.text().contains("Aucun document déclaré"))
    }

    @Test
    fun `a villa sale review has no rate line`() {
        session.setAttribute(
            PendingListing.SESSION_ATTRIBUTE,
            sale.copy(
                propertyType = "HOUSE",
                area = null,
                rooms = "3",
                parkings = "0",
                furnitureType = "UNFURNISHED",
            ),
        )

        val page = render(get("/offer-property?step=review"))

        assertFalse(value(page, "terms").contains("FCFA/m²"))
        assertFalse(value(page, "terms").contains("/unité"))
    }

    @Test
    fun `a sold villa's review lists its documents, or none`() {
        val villa = sale.copy(
            propertyType = "HOUSE",
            area = null,
            rooms = "3",
            parkings = "0",
            furnitureType = "UNFURNISHED",
        )
        session.setAttribute(
            PendingListing.SESSION_ATTRIBUTE,
            villa.copy(
                ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
            ),
        )

        assertEquals("Titre foncier · Plan de bornage", value(render(get("/offer-property?step=review")), "ownershipDocuments"))

        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, villa.copy(ownershipDocuments = emptyList()))

        val none = render(get("/offer-property?step=review"))
        assertEquals("Aucun document déclaré", value(none, "ownershipDocuments"))
        assertEquals("Document de propriété", none.selectFirst("[data-review-ownershipDocuments] .review__term")?.text())
    }

    @Test
    fun `waiting confirmation shows the inbox callout ahead of the steps`() {
        session.setAttribute(
            OfferPropertyController.SUBMITTED_ATTRIBUTE,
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

        val page = render(get("/offer-property?step=confirmation"))

        val text = page.text()
        assertEquals("Bien enregistré", page.selectFirst("#confirmation-title")?.text())
        assertTrue(text.contains("Il est proposé aux agents dès que votre adresse est confirmée"))
        val alert = assertNotNull(page.selectFirst(".alert.alert--info"))
        assertTrue(alert.text().contains("Vérifiez votre adresse e-mail"))
        assertTrue(alert.text().contains("Ouvrez l'e-mail envoyé à"))
        assertEquals("ra•••@gmail.com", alert.selectFirst("[data-done-email]")?.text())
        assertTrue(alert.text().contains("72"))
        assertTrue(alert.text().contains("votre bien n'est pas proposé aux agents"))
        assertEquals("ol", alert.nextElementSibling()?.tagName())
        assertFalse(text.contains("Un agent vous est attribué"))
    }

    @Test
    fun `a refused confirmation omits the window line`() {
        session.setAttribute(
            OfferPropertyController.SUBMITTED_ATTRIBUTE,
            SubmittedMandate(
                "ray@gmail.com",
                "+237670000001",
                ContactPeriodType.EVENING,
                confirmationRequired = true,
                confirmationTtlHours = 0,
                maskedEmail = "",
            ),
        )

        val text = render(get("/offer-property?step=confirmation")).text()

        assertTrue(text.contains("Ouvrez l'e-mail envoyé à"))
        assertFalse(text.contains("Sans confirmation sous"))
    }

    @Test
    fun `a waiting confirmation keeps the server's window`() {
        session.setAttribute(
            OfferPropertyController.SUBMITTED_ATTRIBUTE,
            SubmittedMandate(
                "ray@gmail.com",
                "+237670000001",
                ContactPeriodType.EVENING,
                confirmationRequired = true,
                confirmationTtlHours = 72,
                maskedEmail = "",
            ),
        )

        val text = render(get("/offer-property?step=confirmation")).text()

        assertTrue(text.contains("Sans confirmation sous 72"))
    }

    @Test
    fun `a sale waiting confirmation words the seller's next steps, never a lease`() {
        session.setAttribute(
            OfferPropertyController.SUBMITTED_ATTRIBUTE,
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

        val text = render(get("/offer-property?step=confirmation")).text()

        assertTrue(text.contains("Votre agent la présente aux acheteurs"))
        assertTrue(text.contains("commission de votre agent"))
        assertFalse(text.contains("locataires vérifiés"))
        assertFalse(text.contains("signature du bail"))
    }

    @Test
    fun `a sale sent confirmation words the seller's next steps, never a lease`() {
        session.setAttribute(
            OfferPropertyController.SUBMITTED_ATTRIBUTE,
            SubmittedMandate(
                "ray@gmail.com",
                "+237670000001",
                ContactPeriodType.EVENING,
                ListingType.SALE,
                confirmationRequired = false,
                maskedEmail = "ra•••@gmail.com",
            ),
        )

        val text = render(get("/offer-property?step=confirmation")).text()

        assertTrue(text.contains("Votre agent la présente aux acheteurs"))
        assertTrue(text.contains("commission de votre agent"))
        assertFalse(text.contains("locataires vérifiés"))
        assertFalse(text.contains("signature du bail"))
    }

    @Test
    fun `a rental confirmation keeps the lease wording`() {
        session.setAttribute(
            OfferPropertyController.SUBMITTED_ATTRIBUTE,
            SubmittedMandate("ray@gmail.com", "+237670000001", ContactPeriodType.EVENING, ListingType.RENTAL),
        )

        val text = render(get("/offer-property?step=confirmation")).text()

        assertTrue(text.contains("locataires vérifiés"))
        assertTrue(text.contains("signature du bail"))
        assertFalse(text.contains("Votre agent la présente aux acheteurs"))
    }

    @Test
    fun `a sent-directly confirmation never mentions a confirmation e-mail`() {
        session.setAttribute(
            OfferPropertyController.SUBMITTED_ATTRIBUTE,
            SubmittedMandate(
                "ray@gmail.com",
                "+237670000001",
                ContactPeriodType.EVENING,
                ListingType.SALE,
                confirmationRequired = false,
                maskedEmail = "ra•••@gmail.com",
            ),
        )

        val page = render(get("/offer-property?step=confirmation"))

        val text = page.text()
        assertEquals("Bien proposé", page.selectFirst("#confirmation-sent-title")?.text())
        assertTrue(text.contains("Vous n'avez rien à confirmer"))
        assertTrue(text.contains("proposé aux agents"))
        assertFalse(text.contains("Vérifiez votre adresse e-mail"))
    }

    @Test
    fun `review shows the submit error`() {
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(mandateClient).create(any())

        val page = render(post("/offer-property/review"))

        val alert = assertNotNull(page.selectFirst("[data-submit-error]"))
        assertTrue(alert.text().contains("Envoi impossible pour le moment"))
    }

    @Test
    fun `confirmation shows the masked e-mail`() {
        val page = confirmation()

        assertEquals("Bien proposé", page.selectFirst("#confirmation-sent-title")?.text())
        assertEquals("ra•••@gmail.com", page.selectFirst("[data-done-email]")?.text())
        assertEquals("+237670000001", page.selectFirst("[data-done-whatsapp]")?.text())
        assertEquals("le soir", page.selectFirst("[data-done-period]")?.text())
        assertNull(page.selectFirst("[data-progress-block]"))
        assertNull(page.selectFirst("form"))
    }

    @Test
    fun `every step after the first shows the project pill`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, sale)

        val page = render(get("/offer-property?step=features"))

        val pill = assertNotNull(page.selectFirst(".progress__head .project-tag"))
        assertEquals("Vente", pill.selectFirst("[data-project-label]")?.text())
        assertEquals("p", pill.tagName())
        assertEquals("", pill.attr("role"))
        assertEquals("", pill.attr("tabindex"))
        assertNull(pill.selectFirst("a, button"))
    }

    @Test
    fun `a rental step reads Location`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, complete)

        val page = render(get("/offer-property?step=features"))

        assertEquals("Location", page.selectFirst(".progress__head [data-project-label]")?.text())
    }

    @Test
    fun `step 1 shows no project pill`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, PendingListing(listingType = ListingType.SALE))

        assertNull(render(get("/offer-property?step=property")).selectFirst(".project-tag"))
    }

    @Test
    fun `the confirmation never shows the project pill`() {
        session.setAttribute(
            OfferPropertyController.SUBMITTED_ATTRIBUTE,
            SubmittedMandate("ray@gmail.com", "+237670000001", ContactPeriodType.EVENING, ListingType.SALE),
        )

        val page = render(get("/offer-property?step=confirmation"))

        assertNull(page.selectFirst(".confirmation__head [data-project-label]"))
        assertEquals("Bien proposé", page.selectFirst("#confirmation-sent-title")?.text())
    }

    private fun confirmation(): Document {
        session.setAttribute(
            OfferPropertyController.SUBMITTED_ATTRIBUTE,
            SubmittedMandate("ray@gmail.com", "+237670000001", ContactPeriodType.EVENING),
        )
        return render(get("/offer-property?step=confirmation"))
    }

    @Test
    fun `renders the steps the page-script test runs offer-property js on`() {
        val noType = sale.copy(propertyType = null, area = null)
        val steps = mapOf(
            "offer-property" to complete,
            "offer-terms-sale" to sale,
            "offer-features-residential-sale" to noType,
            "offer-features-commercial-sale" to noType.copy(propertyCategory = PropertyCategory.COMMERCIAL),
            "offer-features-residential-rental" to
                complete.copy(propertyType = null, furnitureType = null, rooms = null, parkings = null),
        )
        for ((name, answers) in steps) {
            session.setAttribute(PendingListing.SESSION_ATTRIBUTE, answers)
            val step = name.removePrefix("offer-").substringBefore('-')
            ScriptFixtures.write(name, render(get("/offer-property?step=$step")))
        }
    }

    @Test
    fun `renders the address step the page-script test runs offer-property js on`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, complete)

        ScriptFixtures.write("offer-address", render(get("/offer-property?step=address")))
    }

    @Test
    fun `a refused e-mail comes back to the contact step with its error`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, complete)
        doThrow(badRequest(ErrorCode.EMAIL_ADDRESS_INVALID)).whenever(mandateClient).create(any())

        val page = render(post("/offer-property/review"))

        assertEquals("contact", page.selectFirst("[data-step]")?.attr("data-step"))
        val error = assertNotNull(page.selectFirst("#email-error"))
        assertFalse(error.hasAttr("hidden"))
        assertEquals("Cette adresse email n'est pas valide.", error.text())
        assertEquals("true", page.selectFirst("#email")?.attr("aria-invalid"))
        assertEquals("Revenir à la revue", page.selectFirst("[data-next]")?.text())
        assertNull(page.selectFirst("[data-submit-error]"))
    }

    private fun badRequest(code: String): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.BAD_REQUEST)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = code)) }
        return ex
    }

    private fun render(request: MockHttpServletRequestBuilder): Document {
        val response = mvc.perform(request.session(session)).andReturn().response
        assertEquals(200, response.status)
        return Jsoup.parse(response.getContentAsString(Charsets.UTF_8))
    }

    private fun value(page: Document, key: String): String =
        page.selectFirst("[data-review-value=$key]")!!.wholeText().trim()

    @Test
    fun `the phone check says it can't verify the number`() {
        val block = render(get("/offer-property?step=contact")).selectFirst("[data-phone-unavailable]")!!

        assertEquals("Vérification du numéro impossible", block.selectFirst(".alert__title")?.text())
        assertEquals(
            "Vérifiez votre connexion, puis rechargez la page.",
            block.selectFirst(".alert__title")?.nextElementSibling()?.text(),
        )
    }
}
