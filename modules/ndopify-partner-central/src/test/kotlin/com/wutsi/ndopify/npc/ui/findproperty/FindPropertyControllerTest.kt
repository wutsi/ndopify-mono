package com.wutsi.ndopify.npc.ui.findproperty

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateResponse
import com.wutsi.ndopify.mandate.dto.FinancingType
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.npc.client.ndopify.NdLocationClient
import com.wutsi.ndopify.npc.client.ndopify.NdMandateClient
import com.wutsi.ndopify.npc.service.TenantFixtures.TENANT
import com.wutsi.ndopify.npc.ui.mandate.Nationalities
import com.wutsi.ndopify.npc.ui.offerproperty.PendingListing
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.LocationType
import com.wutsi.ndopify.web.core.service.TenantContext
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpSession
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.servlet.view.InternalResourceViewResolver
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FindPropertyControllerTest {
    companion object {
        const val YAOUNDE = 2220957L
        const val DOUALA = 2232593L
        const val MONTREAL = 6077243L
    }

    private val mandateClient = mock<NdMandateClient>()
    private val locationClient = mock<NdLocationClient>()
    private val tenantContext = mock<TenantContext>()
    private val clock = Clock.fixed(Instant.parse("2026-12-12T10:00:00Z"), ZoneOffset.UTC)
    private lateinit var session: MockHttpSession
    private lateinit var mvc: MockMvc

    private val locations = listOf(
        Location(id = YAOUNDE, name = "Yaoundé", type = LocationType.CITY, country = "CM"),
        Location(id = DOUALA, name = "Douala", type = LocationType.CITY, country = "CM"),
        Location(id = MONTREAL, name = "Montréal", type = LocationType.CITY, country = "CA"),
        Location(id = 1001, parentId = YAOUNDE, name = "Bastos", type = LocationType.NEIGHBORHOOD, country = "CM"),
        Location(id = 1002, parentId = YAOUNDE, name = "Essos", type = LocationType.NEIGHBORHOOD, country = "CM"),
        Location(id = 1003, parentId = YAOUNDE, name = "Mendong", type = LocationType.NEIGHBORHOOD, country = "CM"),
        Location(id = 1004, parentId = YAOUNDE, name = "Odza", type = LocationType.NEIGHBORHOOD, country = "CM"),
        Location(id = 2001, parentId = DOUALA, name = "Akwa", type = LocationType.NEIGHBORHOOD, country = "CM"),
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

    @BeforeEach
    fun setUp() {
        doReturn(TENANT).whenever(tenantContext).getTenant()
        whenever(locationClient.locations(any())).thenAnswer { invocation ->
            val ids = invocation.getArgument<List<Long>>(0)
            locations.filter { it.id in ids }.associateBy { it.id }
        }

        val controller = FindPropertyController(mandateClient, locationClient, tenantContext, clock)
        // The view is named after its URL ("find-property" at /find-property); the default resolver would loop.
        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setViewResolvers(InternalResourceViewResolver("/templates/", ".html"))
            .build()
        session = MockHttpSession()
    }

    // GET /find-property

    @Test
    fun show() {
        val result = mvc.perform(get("/find-property").session(session)).andReturn()

        assertEquals("find-property", result.modelAndView?.viewName)
        assertEquals("need", model(result)["step"])
        assertEquals(1, model(result)["stepNumber"])
        assertEquals(7, model(result)["stepCount"])
        assertEquals(PendingMandate(), model(result)["answers"])
        assertEquals(emptyMap<String, String>(), model(result)["errors"])
        assertEquals(false, model(result)["returning"])
    }

    @Test
    fun showNeverSkipsAnIncompleteStep() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(priceAmount = null))

        val result = mvc.perform(get("/find-property?step=contact").session(session)).andReturn()

        assertEquals("budget", model(result)["step"])
    }

    @Test
    fun showUnknownStep() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(get("/find-property?step=nimportequoi").session(session)).andReturn()

        assertEquals("need", model(result)["step"])
    }

    @Test
    fun showArea() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(get("/find-property?step=area").session(session)).andReturn()

        assertEquals("area", model(result)["step"])
        assertEquals("Yaoundé", (model(result)["city"] as Location).name)
        assertEquals(listOf("Bastos", "Essos"), names(model(result)["neighborhoods"]))
    }

    @Test
    fun propertyTypesFilteredByCategory() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(propertyCategory = PropertyCategory.COMMERCIAL)
        )

        val result = mvc.perform(get("/find-property?step=property").session(session)).andReturn()

        assertEquals("property", model(result)["step"])
        assertEquals(
            listOf(
                PropertyType.RETAIL,
                PropertyType.OFFICE,
                PropertyType.INDUSTRIAL
            ),
            model(result)["propertyTypes"],
        )
    }

    @Test
    fun returningOnlyOnceEverythingIsAnswered() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(get("/find-property?step=budget&returnTo=review").session(session)).andReturn()

        assertEquals(true, model(result)["returning"])
    }

    @Test
    fun reviewLabels() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(get("/find-property?step=review").session(session)).andReturn()

        assertEquals("review", model(result)["step"])
        assertEquals("Location, usage résidentiel", model(result)["categoryLabel"])
        assertEquals(
            "Appartement · 3 chambres · Meublé ou non · 1 place de parking",
            model(result)["propertyLabel"],
        )
        assertEquals("150K\u00a0FCFA par mois\nBail de 12 mois", model(result)["priceLabel"])
        assertEquals("Dans moins d'1\u00a0mois", model(result)["movingPeriodLabel"])
        assertEquals("le soir", model(result)["contactPeriodLabel"])
        assertEquals(listOf("Compteur d'eau", "Gardien de sécurité"), model(result)["amenityLabels"])
        assertEquals(listOf("Bastos", "Essos"), names(model(result)["neighborhoods"]))
    }

    @Test
    fun `sale review labels`() {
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

        val result = mvc.perform(get("/find-property?step=review").session(session)).andReturn()

        assertEquals("Achat, usage résidentiel", model(result)["categoryLabel"])
        assertEquals("Terrain · 400 m² minimum", model(result)["propertyLabel"])
        assertEquals("10M\u00a0FCFA\n≈ 25K\u00a0FCFA/m² pour 400 m²", model(result)["priceLabel"])
        assertEquals("Achat prévu", model(result)["moveInTerm"])
        assertEquals("Comptant", model(result)["financingLabel"])
        assertEquals("Aucun document exigé", model(result)["titleDocumentsLabel"])
    }

    @Test
    fun `a rental review hides a leftover financing`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(listingType = ListingType.RENTAL, financingType = FinancingType.CASH),
        )

        val result = mvc.perform(get("/find-property?step=review").session(session)).andReturn()

        assertEquals("review", model(result)["step"])
        assertNull(model(result)["financingLabel"])
        assertEquals("Budget mensuel", model(result)["priceTerm"])
    }

    @Test
    fun reviewLabelForAnyType() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                propertyType = "ANY",
                rooms = "2",
                parkings = null,
                area = null,
                furnitureType = "UNFURNISHED"
            ),
        )

        val result = mvc.perform(get("/find-property?step=review").session(session)).andReturn()

        assertEquals("Tout type de bien · 2 chambres · Non meublé", model(result)["propertyLabel"])
    }

    @Test
    fun `the need step stores the project`() {
        val result = mvc.perform(
            post("/find-property/need").session(session)
                .param("listingType", "SALE")
                .param("propertyCategory", "RESIDENTIAL"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=area", result.modelAndView?.viewName)
        assertEquals(ListingType.SALE, pending()?.listingType)
        assertEquals(PropertyCategory.RESIDENTIAL, pending()?.propertyCategory)
    }

    @Test
    fun `the need step requires the project`() {
        val result = mvc.perform(post("/find-property/need").session(session)).andReturn()

        assertEquals("need", model(result)["step"])
        assertEquals("Indiquez si vous souhaitez louer ou acheter.", errors(result)["listingType"])
        assertEquals("Indiquez si le bien est pour y habiter ou pour une activité.", errors(result)["propertyCategory"])
        assertNull(pending())
    }

    @Test
    fun `the type parameter preselects the project`() {
        val result = mvc.perform(get("/find-property").param("type", "SALE").session(session)).andReturn()

        assertEquals(ListingType.SALE, (model(result)["answers"] as PendingMandate).listingType)
        assertNull(pending())
    }

    @Test
    fun `starting a new run drops the answers of the previous one`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(get("/find-property").session(session)).andReturn()

        assertEquals("need", model(result)["step"])
        assertEquals(PendingMandate(), model(result)["answers"])
        assertNull(pending())
    }

    @Test
    fun `starting a new run drops the previous confirmation`() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate("ray@gmail.com", "+237670000001", ContactPeriodType.EVENING),
        )

        val result = mvc.perform(get("/find-property").session(session)).andReturn()

        assertEquals("need", model(result)["step"])
        assertNull(session.getAttribute(SubmittedMandate.SESSION_ATTRIBUTE))
    }

    @Test
    fun `the type parameter of a new run wins over the previous project`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, PendingMandate(listingType = ListingType.RENTAL))

        val result = mvc.perform(get("/find-property").param("type", "SALE").session(session)).andReturn()

        assertEquals(ListingType.SALE, (model(result)["answers"] as PendingMandate).listingType)
        assertNull(pending())
    }

    @Test
    fun `an in-run URL ignores the type parameter`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, PendingMandate(listingType = ListingType.RENTAL))

        val result = mvc.perform(get("/find-property?step=need&type=SALE").session(session)).andReturn()

        assertEquals("need", model(result)["step"])
        assertEquals(ListingType.RENTAL, (model(result)["answers"] as PendingMandate).listingType)
        assertEquals(PendingMandate(listingType = ListingType.RENTAL), pending())
    }

    @Test
    fun `going back to the need step keeps the answers of the current run`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(get("/find-property?step=need").session(session)).andReturn()

        assertEquals("need", model(result)["step"])
        assertEquals(complete, model(result)["answers"])
        assertEquals(complete, pending())
    }

    @Test
    fun `a step posted with its errors leaves the run untouched`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(
            post("/find-property/budget").session(session).param("priceAmount", "1"),
        ).andReturn()

        assertEquals("budget", model(result)["step"])
        assertTrue(errors(result).containsKey("priceAmount"))
        assertEquals(complete, pending())
    }

    @Test
    fun `starting a run keeps the other wizard's answers`() {
        session.setAttribute(PendingListing.SESSION_ATTRIBUTE, PendingListing())

        mvc.perform(get("/find-property").session(session)).andReturn()

        assertEquals(PendingListing(), session.getAttribute(PendingListing.SESSION_ATTRIBUTE))
    }

    @Test
    fun `an unknown type parameter is ignored`() {
        val result = mvc.perform(get("/find-property").param("type", "ANY").session(session)).andReturn()

        assertNull((model(result)["answers"] as PendingMandate).listingType)
    }

    // POST /find-property/need

    @Test
    fun need() {
        val result = mvc.perform(
            post("/find-property/need").session(session)
                .param("listingType", "RENTAL")
                .param("propertyCategory", "RESIDENTIAL"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=area", result.modelAndView?.viewName)
        assertEquals(ListingType.RENTAL, pending()?.listingType)
        assertEquals(PropertyCategory.RESIDENTIAL, pending()?.propertyCategory)
    }

    @Test
    fun needMissing() {
        val result = mvc.perform(post("/find-property/need").session(session).param("listingType", "RENTAL")).andReturn()

        assertEquals("need", model(result)["step"])
        assertEquals("Indiquez si le bien est pour y habiter ou pour une activité.", errors(result)["propertyCategory"])
        assertNull(pending())
    }

    @Test
    fun needClearsAnOldConfirmation() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate("ray@gmail.com", "+237670000001", null)
        )

        mvc.perform(
            post("/find-property/need").session(session)
                .param("listingType", "RENTAL")
                .param("propertyCategory", "COMMERCIAL"),
        ).andReturn()

        assertNull(session.getAttribute(SubmittedMandate.SESSION_ATTRIBUTE))
    }

    // POST /find-property/area

    @Test
    fun area() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            PendingMandate(listingType = ListingType.RENTAL, propertyCategory = PropertyCategory.RESIDENTIAL)
        )

        val result = mvc.perform(
            post("/find-property/area").session(session)
                .param("cityId", "$YAOUNDE")
                .param("neighborhoodIds", "1001", "1002", "1001"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=property", result.modelAndView?.viewName)
        assertEquals(YAOUNDE, pending()?.cityId)
        assertEquals(listOf(1001L, 1002L), pending()?.neighborhoodIds)
    }

    @Test
    fun areaWithoutNeighborhoods() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            PendingMandate(listingType = ListingType.RENTAL, propertyCategory = PropertyCategory.RESIDENTIAL)
        )

        val result = mvc.perform(post("/find-property/area").session(session).param("cityId", "$YAOUNDE")).andReturn()

        assertEquals("redirect:/find-property?step=property", result.modelAndView?.viewName)
        assertEquals(YAOUNDE, pending()?.cityId)
        assertEquals(emptyList(), pending()?.neighborhoodIds)
    }

    @Test
    fun areaBeforeNeedRedirects() {
        val result = mvc.perform(
            post("/find-property/area").session(session).param("cityId", "$YAOUNDE").param("neighborhoodIds", "1001"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=need", result.modelAndView?.viewName)
        assertNull(pending())
    }

    @Test
    fun areaRejectsForeignCity() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            PendingMandate(listingType = ListingType.RENTAL, propertyCategory = PropertyCategory.RESIDENTIAL)
        )

        val result = mvc.perform(
            post("/find-property/area").session(session).param("cityId", "$MONTREAL").param("neighborhoodIds", "1001"),
        ).andReturn()

        assertEquals("area", model(result)["step"])
        assertEquals("Cette ville n'est pas proposée. Choisissez-en une dans la liste.", errors(result)["cityId"])
        assertNull(pending()?.cityId)
    }

    @Test
    fun areaRejectsNeighbourhoodOfOtherCity() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            PendingMandate(listingType = ListingType.RENTAL, propertyCategory = PropertyCategory.RESIDENTIAL)
        )

        val result = mvc.perform(
            post("/find-property/area").session(session).param("cityId", "$YAOUNDE")
                .param("neighborhoodIds", "1001", "2001"),
        ).andReturn()

        assertEquals("Choisissez des quartiers de la ville sélectionnée.", errors(result)["neighborhoodIds"])
    }

    @Test
    fun areaRejectsTooManyNeighbourhoods() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            PendingMandate(listingType = ListingType.RENTAL, propertyCategory = PropertyCategory.RESIDENTIAL)
        )

        val result = mvc.perform(
            post("/find-property/area").session(session)
                .param("cityId", "$YAOUNDE")
                .param("neighborhoodIds", "1001", "1002", "1003", "1004"),
        ).andReturn()

        assertEquals("Choisissez au plus 3 quartiers.", errors(result)["neighborhoodIds"])
        assertEquals(3, (model(result)["neighborhoods"] as List<*>).size)
    }

    @Test
    fun areaMissingCity() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            PendingMandate(listingType = ListingType.RENTAL, propertyCategory = PropertyCategory.RESIDENTIAL)
        )

        val result = mvc.perform(post("/find-property/area").session(session)).andReturn()

        assertEquals("Choisissez la ville.", errors(result)["cityId"])
        assertNull(errors(result)["neighborhoodIds"])
    }

    // POST /find-property/property

    @Test
    fun property() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(propertyType = null, rooms = null))

        val result = mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "HOUSE")
                .param("rooms", "4")
                .param("furnitureType", "UNFURNISHED")
                .param("parkings", "2")
                .param("area", ""),
        ).andReturn()

        assertEquals("redirect:/find-property?step=amenities", result.modelAndView?.viewName)
        assertEquals("HOUSE", pending()?.propertyType)
        assertEquals("4", pending()?.rooms)
        assertEquals("UNFURNISHED", pending()?.furnitureType)
        assertEquals("2", pending()?.parkings)
        assertNull(pending()?.area)
    }

    @Test
    fun `a land purchase requires its surface`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(listingType = ListingType.SALE, propertyType = null, rooms = null),
        )

        val result = mvc.perform(
            post("/find-property/property").session(session).param("propertyType", "LAND"),
        ).andReturn()

        assertEquals("property", model(result)["step"])
        assertEquals("Indiquez la surface du terrain.", errors(result)["area"])
        assertNull(pending()?.propertyType)
    }

    @Test
    fun `a land purchase keeps any number of documents`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = null,
                rooms = null,
                furnitureType = null,
                area = null,
            ),
        )

        val result = mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "LAND")
                .param("area", "400")
                .param("titleDocuments", "LAND_TITLE", "SURVEY_PLAN"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=amenities", result.modelAndView?.viewName)
        assertEquals(
            listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
            pending()?.titleDocuments,
        )
    }

    @Test
    fun `a villa purchase keeps its documents`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(listingType = ListingType.SALE, propertyType = null, rooms = null),
        )

        mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "VILLA")
                .param("rooms", "3")
                .param("furnitureType", "ANY")
                .param("titleDocuments", "LAND_TITLE"),
        ).andReturn()

        assertEquals(listOf(TitleDocumentType.LAND_TITLE), pending()?.titleDocuments)
    }

    @Test
    fun `a residential purchase drops a surface it no longer asks`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(listingType = ListingType.SALE, propertyType = null, rooms = null, area = null),
        )

        mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "VILLA")
                .param("rooms", "3")
                .param("furnitureType", "ANY")
                .param("area", "400"),
        ).andReturn()

        assertNull(pending()?.area)
    }

    @Test
    fun `a house purchase sends its documents and a rental none`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                propertyType = null,
                rooms = null,
                furnitureType = null,
                priceAmount = 10_000_000,
                financingType = FinancingType.CASH,
            ),
        )

        mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "HOUSE")
                .param("rooms", "3")
                .param("furnitureType", "ANY")
                .param("titleDocuments", "LAND_TITLE"),
        ).andReturn()
        doReturn(CreateMandateResponse(mandateId = 42)).whenever(mandateClient).create(any())
        mvc.perform(post("/find-property/review").session(session)).andReturn()

        val request = argumentCaptor<CreateMandateRequest>()
        verify(mandateClient).create(request.capture())
        assertEquals(listOf(TitleDocumentType.LAND_TITLE), request.firstValue.titleDocuments)

        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(propertyType = null, rooms = null))
        mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "HOUSE")
                .param("rooms", "3")
                .param("furnitureType", "ANY")
                .param("titleDocuments", "LAND_TITLE"),
        ).andReturn()

        assertEquals(emptyList(), pending()?.titleDocuments)
    }

    @Test
    fun `a rental refuses land`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.RENTAL,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = null,
                rooms = null,
                furnitureType = null,
                area = null,
            ),
        )

        val result = mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "LAND")
                .param("titleDocuments", "LAND_TITLE"),
        ).andReturn()

        assertEquals("find-property", result.modelAndView?.viewName)
        assertEquals("property", model(result)["step"])
        assertEquals("Choisissez un type de bien proposé.", errors(result)["propertyType"])
        assertNull(pending()?.propertyType)
    }

    @Test
    fun propertyRejectsTypeOfOtherCategory() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(propertyType = null, rooms = null))

        val result = mvc.perform(
            post("/find-property/property").session(session).param("propertyType", "OFFICE")
                .param("furnitureType", "ANY"),
        ).andReturn()

        assertEquals("find-property", result.modelAndView?.viewName)
        assertEquals("property", model(result)["step"])
        assertEquals("Choisissez un type de bien proposé.", errors(result)["propertyType"])
        assertNull(pending()?.propertyType)
    }

    @Test
    fun propertyRejectsUnknownRooms() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(propertyType = null, rooms = null))

        val result = mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "APARTMENT")
                .param("rooms", "7")
                .param("furnitureType", "ANY"),
        ).andReturn()

        assertEquals("Indiquez le nombre de chambres.", errors(result)["rooms"])
    }

    @Test
    fun propertyStudioIgnoresRooms() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(propertyType = null, rooms = null))

        val result = mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "STUDIO")
                .param("rooms", "3")
                .param("furnitureType", "ANY"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=amenities", result.modelAndView?.viewName)
        assertNull(pending()?.rooms)
    }

    @Test
    fun `a land purchase ignores furniture and parkings`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = null,
                rooms = null,
                furnitureType = null,
                area = null,
            ),
        )

        mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "LAND")
                .param("area", "400")
                .param("furnitureType", "FULLY_FURNISHED")
                .param("parkings", "2"),
        ).andReturn()

        assertEquals("LAND", pending()?.propertyType)
        assertNull(pending()?.furnitureType)
        assertNull(pending()?.parkings)
    }

    @Test
    fun propertyMissingFurniture() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(propertyType = null, rooms = null))

        val result = mvc.perform(post("/find-property/property").session(session)).andReturn()

        assertEquals("Indiquez si le bien doit être meublé.", errors(result)["furnitureType"])
        assertEquals("Indiquez le nombre de chambres.", errors(result)["rooms"])
        assertNull(errors(result)["propertyType"])
    }

    @Test
    fun propertyAreaWithSeparators() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(propertyCategory = PropertyCategory.COMMERCIAL, propertyType = null, rooms = null),
        )

        mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "OFFICE")
                .param("area", "1 200"),
        ).andReturn()

        assertEquals(1200, pending()?.area)
    }

    @Test
    fun propertyAreaNotANumber() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(propertyCategory = PropertyCategory.COMMERCIAL, propertyType = null, rooms = null),
        )

        val result = mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "OFFICE")
                .param("area", "abc"),
        ).andReturn()

        assertEquals("Indiquez une surface d'au moins 5 m², ou laissez ce champ vide.", errors(result)["area"])
    }

    @Test
    fun propertyAreaTooLarge() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(propertyCategory = PropertyCategory.COMMERCIAL, propertyType = null, rooms = null),
        )

        val result = mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "OFFICE")
                .param("area", "99999999999"),
        ).andReturn()

        assertEquals("Indiquez une surface d'au moins 5 m², ou laissez ce champ vide.", errors(result)["area"])
    }

    @Test
    fun propertyRejectsUnknownParkings() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(propertyType = null, rooms = null))

        val result = mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "STUDIO")
                .param("furnitureType", "ANY")
                .param("parkings", "9"),
        ).andReturn()

        assertEquals("Choisissez un nombre de places proposé.", errors(result)["parkings"])
    }

    // POST /find-property/amenities

    @Test
    fun amenitiesDropsUnknownNames() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(
            post("/find-property/amenities").session(session).param("amenities", "waterMeter", "pool"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=budget", result.modelAndView?.viewName)
        assertEquals(setOf("waterMeter"), pending()?.amenities)
    }

    @Test
    fun amenitiesNoneChecked() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(priceAmount = null))

        val result = mvc.perform(post("/find-property/amenities").session(session)).andReturn()

        assertEquals("redirect:/find-property?step=budget", result.modelAndView?.viewName)
        assertEquals(emptySet(), pending()?.amenities)
    }

    @Test
    fun amenitiesBeforePropertyRedirects() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(furnitureType = null))

        val result = mvc.perform(post("/find-property/amenities").session(session)).andReturn()

        assertEquals("redirect:/find-property?step=property", result.modelAndView?.viewName)
    }

    // The building branch (#274)

    @Test
    fun `a building sale has no amenities step`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, buildingSale.copy(priceAmount = null))

        val result = mvc.perform(get("/find-property?step=amenities").session(session)).andReturn()

        assertEquals("redirect:/find-property?step=budget", result.modelAndView?.viewName)
        assertEquals(302, result.response.status)
    }

    @Test
    fun `the property step keeps a building's counts`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            buildingSale.copy(propertyType = null, levels = null, units = null),
        )

        val result = mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "BUILDING")
                .param("levels", "3")
                .param("units", "12")
                .param("area", "850"),
        ).andReturn()

        // The amenities step leaves a building sale's wizard.
        assertEquals("redirect:/find-property?step=budget", result.modelAndView?.viewName)
        assertEquals(3, pending()?.levels)
        assertEquals(12, pending()?.units)
    }

    @Test
    fun `the property step stores an indifferent count as null`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            buildingSale.copy(propertyType = null, levels = null, units = null),
        )

        val result = mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "BUILDING")
                .param("levelsAny", "on")
                .param("unitsAny", "on")
                .param("area", "850"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=budget", result.modelAndView?.viewName)
        assertNull(pending()?.levels)
        assertNull(pending()?.units)
    }

    @Test
    fun `the property step requires a building's counts`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            buildingSale.copy(propertyType = null, levels = null, units = null),
        )

        val result = mvc.perform(
            post("/find-property/property").session(session).param("propertyType", "BUILDING"),
        ).andReturn()

        assertEquals("property", model(result)["step"])
        assertEquals(
            "Indiquez le nombre d'étages, ou cochez Indifférent.",
            errors(result)["levels"],
        )
        assertEquals(
            "Indiquez le nombre d'unités, ou cochez Indifférent.",
            errors(result)["units"],
        )
        assertNull(pending()?.levels)
    }

    @Test
    fun `a rental office asks no counts`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(
                propertyCategory = PropertyCategory.COMMERCIAL,
                propertyType = "OFFICE",
                rooms = null,
                furnitureType = null,
            ),
        )

        val result = mvc.perform(
            post("/find-property/property").session(session)
                .param("propertyType", "OFFICE")
                .param("levels", "3")
                .param("units", "12")
                .param("area", "80"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=amenities", result.modelAndView?.viewName)
        assertNull(pending()?.levels)
        assertNull(pending()?.units)
    }

    // POST /find-property/budget

    @Test
    fun budget() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(priceAmount = null, movingPeriod = null))

        val result = mvc.perform(
            post("/find-property/budget").session(session)
                .param("priceAmount", "150 000")
                .param("movingPeriod", "WITHIN_3_MONTHS")
                .param("leaseTerm", "2"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=contact", result.modelAndView?.viewName)
        assertEquals(150_000L, pending()?.priceAmount)
        assertEquals(MovingPeriod.WITHIN_3_MONTHS, pending()?.movingPeriod)
        assertEquals(2, pending()?.leaseTerm)
    }

    @Test
    fun `a rental requires its lease term, 1 to 12 months`() {
        val before = complete.copy(priceAmount = null, movingPeriod = null, leaseTerm = null)
        listOf(null, "", "abc", "0", "13").forEach { leaseTerm ->
            session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, before)
            val request = post("/find-property/budget").session(session)
                .param("priceAmount", "150 000")
                .param("movingPeriod", "WITHIN_3_MONTHS")
            leaseTerm?.let { request.param("leaseTerm", it) }

            val result = mvc.perform(request).andReturn()

            assertEquals("budget", model(result)["step"], "leaseTerm=$leaseTerm")
            assertEquals("Indiquez la durée du bail.", errors(result)["leaseTerm"], "leaseTerm=$leaseTerm")
            val answers = model(result)["answers"] as PendingMandate
            assertEquals(150_000L, answers.priceAmount)
            assertEquals(MovingPeriod.WITHIN_3_MONTHS, answers.movingPeriod)
            assertEquals(before, pending())
        }
    }

    @Test
    fun `a purchase is never asked its lease term`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(listingType = ListingType.SALE, priceAmount = null, movingPeriod = null, financingType = null),
        )

        val result = mvc.perform(
            post("/find-property/budget").session(session)
                .param("priceAmount", "10 000 000")
                .param("movingPeriod", "WITHIN_3_MONTHS")
                .param("financingType", "CASH")
                .param("leaseTerm", "6"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=contact", result.modelAndView?.viewName)
        assertNull(pending()?.leaseTerm)
    }

    @Test
    fun `a purchase requires its financing`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(listingType = ListingType.SALE, priceAmount = null, movingPeriod = null, financingType = null),
        )

        val result = mvc.perform(
            post("/find-property/budget").session(session)
                .param("priceAmount", "10 000 000")
                .param("movingPeriod", "WITHIN_3_MONTHS"),
        ).andReturn()

        assertEquals("budget", model(result)["step"])
        assertEquals("Indiquez comment vous financerez votre achat.", errors(result)["financingType"])
        assertNull(pending()?.priceAmount)
    }

    @Test
    fun `a purchase at the floor is accepted`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(listingType = ListingType.SALE, priceAmount = null, movingPeriod = null, financingType = null),
        )

        val result = mvc.perform(
            post("/find-property/budget").session(session)
                .param("priceAmount", "1 000 000")
                .param("movingPeriod", "WITHIN_3_MONTHS")
                .param("financingType", "CASH"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=contact", result.modelAndView?.viewName)
        assertEquals(1_000_000L, pending()?.priceAmount)
        assertEquals(FinancingType.CASH, pending()?.financingType)
    }

    @Test
    fun `a rental refuses a rent below the floor and needs no financing`() {
        session.setAttribute(
            PendingMandate.SESSION_ATTRIBUTE,
            complete.copy(listingType = ListingType.RENTAL, priceAmount = null, financingType = null),
        )

        val low = mvc.perform(
            post("/find-property/budget").session(session)
                .param("priceAmount", "4 000")
                .param("movingPeriod", "WITHIN_1_MONTH"),
        ).andReturn()
        assertEquals("Indiquez un loyer d'au moins 5K\u00a0FCFA par mois.", errors(low)["priceAmount"])

        val result = mvc.perform(
            post("/find-property/budget").session(session)
                .param("priceAmount", "150 000")
                .param("movingPeriod", "WITHIN_1_MONTH")
                .param("leaseTerm", "12"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=contact", result.modelAndView?.viewName)
        assertEquals(150_000L, pending()?.priceAmount)
        assertNull(pending()?.financingType)
    }

    @Test
    fun budgetBelowMinimum() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(priceAmount = null))

        val result = mvc.perform(
            post("/find-property/budget").session(session)
                .param("priceAmount", "4 999")
                .param("movingPeriod", "WITHIN_1_MONTH"),
        ).andReturn()

        assertEquals("Indiquez un loyer d'au moins 5K\u00a0FCFA par mois.", errors(result)["priceAmount"])
        assertNull(pending()?.priceAmount)
    }

    @Test
    fun budgetMissingMovingPeriod() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(movingPeriod = null))

        val result =
            mvc.perform(post("/find-property/budget").session(session).param("priceAmount", "50000")).andReturn()

        assertEquals("Indiquez quand vous souhaitez emménager.", errors(result)["movingPeriod"])
    }

    // POST /find-property/contact

    @Test
    fun contact() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(firstName = null))

        val result = mvc.perform(
            post("/find-property/contact").session(session)
                .param("firstName", " Ray ")
                .param("lastName", "Sponsible")
                .param("nationality", "CM")
                .param("email", "Ray@Gmail.com ")
                .param("whatsappNumber", "00237 670 00 00 01")
                .param("preferredContactPeriod", "MORNING")
                .param("comments", "  Près du marché  "),
        ).andReturn()

        assertEquals("redirect:/find-property?step=review", result.modelAndView?.viewName)
        assertEquals("Ray", pending()?.firstName)
        assertEquals("ray@gmail.com", pending()?.email)
        assertEquals("+237670000001", pending()?.whatsappNumber)
        assertEquals(ContactPeriodType.MORNING, pending()?.preferredContactPeriod)
        assertEquals("Près du marché", pending()?.comments)
    }

    @Test
    fun contactErrors() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(firstName = null))

        val result = mvc.perform(
            post("/find-property/contact").session(session).param("email", "ray@").param("whatsappNumber", "123"),
        ).andReturn()

        assertEquals("contact", model(result)["step"])
        assertEquals("Saisissez votre prénom.", errors(result)["firstName"])
        assertEquals("Saisissez votre nom.", errors(result)["lastName"])
        assertEquals("Cette adresse email semble incomplète. Exemple : nom@exemple.com", errors(result)["email"])
        assertEquals(
            "Ce numéro n'est pas un numéro mobile valide. Exemple : 6 77 12 34 56",
            errors(result)["whatsappNumber"]
        )
        assertEquals("Indiquez quand votre agent peut vous contacter.", errors(result)["preferredContactPeriod"])
    }

    @Test
    fun `contact without a nationality comes back with its error`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(nationality = null))

        val result = mvc.perform(
            post("/find-property/contact").session(session)
                .param("firstName", "Ray")
                .param("lastName", "Sponsible")
                .param("email", "ray@gmail.com")
                .param("whatsappNumber", "+237670000001")
                .param("preferredContactPeriod", "MORNING"),
        ).andReturn()

        assertEquals("find-property", result.modelAndView?.viewName)
        assertEquals("contact", model(result)["step"])
        assertEquals(mapOf("nationality" to "Indiquez votre nationalité."), errors(result))
        val answers = model(result)["answers"] as PendingMandate
        assertEquals("Ray", answers.firstName)
        assertEquals("ray@gmail.com", answers.email)
        assertNull(pending()?.nationality)
    }

    @Test
    fun `contact with an unknown nationality comes back with its error`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(
            post("/find-property/contact").session(session)
                .param("firstName", "Ray")
                .param("lastName", "Sponsible")
                .param("nationality", "XX")
                .param("email", "ray@gmail.com")
                .param("whatsappNumber", "+237670000001")
                .param("preferredContactPeriod", "MORNING"),
        ).andReturn()

        assertEquals("contact", model(result)["step"])
        assertEquals("Indiquez votre nationalité.", errors(result)["nationality"])
        assertEquals("CM", pending()?.nationality)
    }

    @Test
    fun `contact stores the normalized nationality`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(nationality = null))

        mvc.perform(
            post("/find-property/contact").session(session)
                .param("firstName", "Ray")
                .param("lastName", "Sponsible")
                .param("nationality", " fr")
                .param("email", "ray@gmail.com")
                .param("whatsappNumber", "+237670000001")
                .param("preferredContactPeriod", "MORNING"),
        ).andReturn()

        assertEquals("FR", pending()?.nationality)
    }

    @Test
    fun `the contact step lists the nationalities, the tenant's country first`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(get("/find-property?step=contact").session(session)).andReturn()

        @Suppress("UNCHECKED_CAST")
        val options = model(result)["nationalities"] as List<Nationalities.Option>
        assertEquals("CM", options.first().code)
    }

    @Test
    fun contactCommentsTooLong() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(
            post("/find-property/contact").session(session)
                .param("firstName", "Ray")
                .param("lastName", "Sponsible")
                .param("email", "ray@gmail.com")
                .param("whatsappNumber", "+237670000001")
                .param("preferredContactPeriod", "MORNING")
                .param("comments", "a".repeat(501)),
        ).andReturn()

        assertEquals("Votre message ne doit pas dépasser 500 caractères.", errors(result)["comments"])
    }

    @Test
    fun returnToReview() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(
            post("/find-property/budget").session(session)
                .param("returnTo", "review")
                .param("priceAmount", "200000")
                .param("movingPeriod", "AFTER_3_MONTHS")
                .param("leaseTerm", "12"),
        ).andReturn()

        assertEquals("redirect:/find-property?step=review", result.modelAndView?.viewName)
    }

    // POST /find-property/review

    @Test
    fun submit() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        doReturn(
            CreateMandateResponse(
                mandateId = 42,
                confirmationRequired = true,
                confirmationTtlHours = 72,
                maskedEmail = "ra•••@gmail.com",
            ),
        ).whenever(mandateClient).create(any())

        val result = mvc.perform(post("/find-property/review").session(session)).andReturn()

        assertEquals("redirect:/find-property?step=confirmation", result.modelAndView?.viewName)
        val request = argumentCaptor<CreateMandateRequest>()
        verify(mandateClient).create(request.capture())
        assertEquals(MandateType.SEARCH, request.firstValue.mandateType)
        assertEquals("XAF", request.firstValue.price.currency)
        assertEquals(listOf(1001L, 1002L), request.firstValue.neighbourhoodIds)
        assertEquals("CM", request.firstValue.nationality)
        assertNull(pending())
        val submitted = session.getAttribute(SubmittedMandate.SESSION_ATTRIBUTE) as SubmittedMandate
        assertEquals("ray@gmail.com", submitted.email)
        assertEquals("+237670000001", submitted.whatsappNumber)
        assertEquals(ContactPeriodType.EVENING, submitted.preferredContactPeriod)
        assertEquals(ListingType.RENTAL, submitted.listingType)
        assertEquals(true, submitted.confirmationRequired)
        assertEquals(72, submitted.confirmationTtlHours)
        assertEquals("ra•••@gmail.com", submitted.maskedEmail)

        val confirmation = mvc.perform(get("/find-property?step=confirmation").session(session)).andReturn()
        assertEquals(true, model(confirmation)["confirmationRequired"])
        assertEquals(72, model(confirmation)["confirmationTtlHours"])
        assertEquals("ra•••@gmail.com", model(confirmation)["maskedEmail"])
    }

    @Test
    fun `a rental is submitted with its lease term, a purchase without`() {
        doReturn(CreateMandateResponse(mandateId = 42)).whenever(mandateClient).create(any())
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(leaseTerm = 2))
        mvc.perform(post("/find-property/review").session(session)).andReturn()

        // A purchase still holding a stale rental answer.
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, buildingSale.copy(leaseTerm = 6))
        mvc.perform(post("/find-property/review").session(session)).andReturn()

        val request = argumentCaptor<CreateMandateRequest>()
        verify(mandateClient, times(2)).create(request.capture())
        assertEquals(2, request.firstValue.leaseTerm)
        assertNull(request.secondValue.leaseTerm)
    }

    @Test
    fun `a rental session without a lease term goes back to the budget step`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(leaseTerm = null))

        val result = mvc.perform(post("/find-property/review").session(session)).andReturn()

        assertEquals("redirect:/find-property?step=budget", result.modelAndView?.viewName)
        verify(mandateClient, never()).create(any())
    }

    @Test
    fun `review submits the nationality`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(nationality = "FR"))
        doReturn(CreateMandateResponse(mandateId = 42)).whenever(mandateClient).create(any())

        mvc.perform(post("/find-property/review").session(session)).andReturn()

        val request = argumentCaptor<CreateMandateRequest>()
        verify(mandateClient).create(request.capture())
        assertEquals("FR", request.firstValue.nationality)
    }

    @Test
    fun submitIncompleteRedirects() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(email = null))

        val result = mvc.perform(post("/find-property/review").session(session)).andReturn()

        assertEquals("redirect:/find-property?step=contact", result.modelAndView?.viewName)
        verify(mandateClient, never()).create(any())
    }

    @Test
    fun submitServerError() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(mandateClient).create(any())

        val result = mvc.perform(post("/find-property/review").session(session)).andReturn()

        assertEquals("review", model(result)["step"])
        assertEquals("Envoi impossible pour le moment. Réessayez dans quelques instants.", model(result)["error"])
        assertEquals(complete, pending())
        assertNull(session.getAttribute(SubmittedMandate.SESSION_ATTRIBUTE))
    }

    @Test
    fun `a refused e-mail comes back to the contact step`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        doThrow(badRequest(ErrorCode.EMAIL_ADDRESS_INVALID)).whenever(mandateClient).create(any())

        val result = mvc.perform(post("/find-property/review").session(session)).andReturn()

        assertEquals("find-property", result.modelAndView?.viewName)
        assertEquals("contact", model(result)["step"])
        assertEquals(true, model(result)["returning"])
        assertEquals("review", model(result)["previous"])
        assertEquals(mapOf("email" to "Cette adresse email n'est pas valide."), model(result)["errors"])
        assertNull(model(result)["error"])
        assertEquals(complete, pending())
        assertNull(session.getAttribute(SubmittedMandate.SESSION_ATTRIBUTE))
    }

    @Test
    fun `another refusal keeps the review error`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        doThrow(badRequest(ErrorCode.HTTP_INVALID_PARAMETER)).whenever(mandateClient).create(any())

        val result = mvc.perform(post("/find-property/review").session(session)).andReturn()

        assertEquals("review", model(result)["step"])
        assertEquals("Envoi impossible pour le moment. Réessayez dans quelques instants.", model(result)["error"])
        assertTrue(errors(result).isEmpty())
        assertEquals(complete, pending())
    }

    @Test
    fun submitServerUnreachable() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        doThrow(ResourceAccessException("Connection refused")).whenever(mandateClient).create(any())

        val result = mvc.perform(post("/find-property/review").session(session)).andReturn()

        assertEquals("Envoi impossible pour le moment. Réessayez dans quelques instants.", model(result)["error"])
        assertEquals(complete, pending())
    }

    @Test
    fun submitServerDown() {
        // ndopify-server is down: the location names of the review can't be loaded either.
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        doThrow(ResourceAccessException("Connection refused")).whenever(mandateClient).create(any())
        doThrow(ResourceAccessException("Connection refused")).whenever(locationClient).locations(any())

        val result = mvc.perform(post("/find-property/review").session(session)).andReturn()

        assertEquals("review", model(result)["step"])
        assertEquals("Envoi impossible pour le moment. Réessayez dans quelques instants.", model(result)["error"])
        assertNull(model(result)["city"])
        assertEquals(emptyList<Location>(), model(result)["neighborhoods"])
        assertEquals(complete, pending())
    }

    @Test
    fun submitTwiceCreatesOneMandate() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        doReturn(CreateMandateResponse(mandateId = 42)).whenever(mandateClient).create(any())

        mvc.perform(post("/find-property/review").session(session)).andReturn()
        val result = mvc.perform(post("/find-property/review").session(session)).andReturn()

        assertEquals("redirect:/find-property?step=need", result.modelAndView?.viewName)
        verify(mandateClient, times(1)).create(any())
    }

    @Test
    fun `a filled honeypot shows the confirmation without creating anything`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)

        val result = mvc.perform(post("/find-property/review").param("website", "spam").session(session)).andReturn()

        assertEquals("redirect:/find-property?step=confirmation", result.modelAndView?.viewName)
        verify(mandateClient, never()).create(any())
        assertNull(pending())
        val submitted = session.getAttribute(SubmittedMandate.SESSION_ATTRIBUTE) as SubmittedMandate
        assertEquals(true, submitted.confirmationRequired)
        assertEquals(0, submitted.confirmationTtlHours)
    }

    @Test
    fun `a submission before the minimum fill time is suspected`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        session.setAttribute(FindPropertyController.START_ATTRIBUTE, clock.millis() - 1_000)

        val result = mvc.perform(post("/find-property/review").session(session)).andReturn()

        assertEquals("redirect:/find-property?step=confirmation", result.modelAndView?.viewName)
        verify(mandateClient, never()).create(any())
        assertNull(pending())
    }

    @Test
    fun `a capped search shows the confirmation`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        doThrow(conflict(ErrorCode.MANDATE_RATE_LIMITED)).whenever(mandateClient).create(any())

        val result = mvc.perform(post("/find-property/review").session(session)).andReturn()

        assertEquals("redirect:/find-property?step=confirmation", result.modelAndView?.viewName)
        assertNull(pending())
    }

    // GET /find-property?step=confirmation

    @Test
    fun confirmation() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate("ray@gmail.com", "+237670000001", ContactPeriodType.EVENING),
        )

        val result = mvc.perform(get("/find-property?step=confirmation").session(session)).andReturn()

        assertEquals("confirmation", model(result)["step"])
        assertEquals("ra•••@gmail.com", model(result)["maskedEmail"])
        assertEquals("+237670000001", model(result)["whatsappNumber"])
        assertEquals("le soir", model(result)["contactPeriodLabel"])
    }

    @Test
    fun `confirmation of a sale`() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate("ray@gmail.com", "+237670000001", ContactPeriodType.EVENING, ListingType.SALE),
        )

        val result = mvc.perform(get("/find-property?step=confirmation").session(session)).andReturn()

        assertEquals(ListingType.SALE, model(result)["listingType"])
    }

    @Test
    fun confirmationWithoutSubmissionShowsWizard() {
        val result = mvc.perform(get("/find-property?step=confirmation").session(session)).andReturn()

        assertEquals("need", model(result)["step"])
    }

    @Test
    fun `the project label follows the saved project`() {
        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete.copy(listingType = ListingType.SALE))
        val saleStep = mvc.perform(get("/find-property?step=area").session(session)).andReturn()
        assertEquals("Achat", model(saleStep)["projectLabel"])

        session.setAttribute(PendingMandate.SESSION_ATTRIBUTE, complete)
        val rentalStep = mvc.perform(get("/find-property?step=area").session(session)).andReturn()
        assertEquals("Location", model(rentalStep)["projectLabel"])
    }

    @Test
    fun `the confirmation carries the submitted project label`() {
        session.setAttribute(
            SubmittedMandate.SESSION_ATTRIBUTE,
            SubmittedMandate("ray@gmail.com", "+237670000001", ContactPeriodType.EVENING, ListingType.SALE),
        )
        val result = mvc.perform(get("/find-property?step=confirmation").session(session)).andReturn()
        assertEquals("Achat", model(result)["projectLabel"])
    }

    private fun badRequest(code: String): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.BAD_REQUEST)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = code)) }
        return ex
    }

    private fun conflict(code: String): HttpClientErrorException {
        val ex = HttpClientErrorException(HttpStatus.CONFLICT)
        ex.setBodyConvertFunction { ErrorResponse(Error(code = code)) }
        return ex
    }

    private fun pending(): PendingMandate? = session.getAttribute(PendingMandate.SESSION_ATTRIBUTE) as PendingMandate?

    @Suppress("UNCHECKED_CAST")
    private fun errors(result: MvcResult): Map<String, String> = model(result)["errors"] as Map<String, String>

    @Suppress("UNCHECKED_CAST")
    private fun names(locations: Any?): List<String> = (locations as List<Location>).map { it.name }

    private fun model(result: MvcResult): Map<String, Any?> = result.modelAndView!!.model.also {
        assertTrue(result.response.status < 400, "HTTP ${result.response.status}")
    }
}
