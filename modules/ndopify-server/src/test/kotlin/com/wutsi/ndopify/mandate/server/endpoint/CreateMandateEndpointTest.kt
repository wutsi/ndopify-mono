package com.wutsi.ndopify.mandate.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.customer.server.dao.CustomerRepository
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateResponse
import com.wutsi.ndopify.mandate.dto.FinancingType
import com.wutsi.ndopify.mandate.dto.GetMandateResponse
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.SearchAssignmentResponse
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.party.server.service.PartyService
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.server.service.ConfirmedEmailService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDate
import java.util.Date
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/CreateMandateEndpoint.sql"])
class CreateMandateEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    override val roles = arrayOf(RoleCode.ADMIN)

    @Autowired
    private lateinit var dao: MandateRepository

    @Autowired
    private lateinit var customerDao: CustomerRepository

    @Autowired
    private lateinit var partyService: PartyService

    @Autowired
    private lateinit var ds: DataSource

    @Autowired
    private lateinit var confirmedEmailService: ConfirmedEmailService

    private val request = CreateMandateRequest(
        propertyCategory = PropertyCategory.RESIDENTIAL,
        mandateType = MandateType.LISTING,
        listingType = ListingType.RENTAL,
        cityId = 2370201L,
        neighbourhoodIds = listOf(111L, 222L),
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.FULLY_FURNISHED,
        rooms = "2",
        parkings = "1",
        area = 75,
        waterMeter = true,
        dedicatedWaterMeter = true,
        waterTank = true,
        waterWell = true,
        electricityMeter = true,
        dedicatedElectricityMeter = false,
        generatorSet = true,
        solarPanel = true,
        roadPaved = true,
        trackAccessibleByCar = false,
        trackInaccessibleByCar = false,
        securedFenced = true,
        securityGuard = true,
        videoSurveillance = true,
        price = Money(amount = 150000, "XAF", PeriodicityType.MONTHLY),
        securityDeposit = 2,
        advanceRent = 3,
        leaseTerm = 12,
        movingPeriod = MovingPeriod.WITHIN_1_MONTH,
        availableFrom = LocalDate.of(2026, 11, 3),
        noticePeriod = 1,
        firstName = "Ray",
        lastName = "Sponsible",
        email = "Ray.Sponsible@gmail.com",
        whatsappNumber = "+237671234567",
        preferredContactPeriod = ContactPeriodType.MORNING,
        comments = "Close to the market",
    )

    @Test
    fun `security deposit over 24 months - 400`() {
        val response = rest.postForEntity(
            "/v1/mandates",
            request.copy(securityDeposit = 25),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals("securityDeposit", response.body?.error?.parameter?.name)
    }

    @Test
    fun `advance rent over 24 months - 400`() {
        val response = rest.postForEntity(
            "/v1/mandates",
            request.copy(advanceRent = 25),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals("advanceRent", response.body?.error?.parameter?.name)
    }

    @Test
    fun create() {
        val response = rest.postForEntity("/v1/mandates", request, CreateMandateResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val mandate = dao.findById(response.body!!.mandateId).get()
        assertEquals(TENANT_ID, mandate.tenantId)
        assertEquals(MandateStatus.PENDING_CONFIRMATION, mandate.status)
        assertNull(mandate.agentId)
        assertEquals(request.propertyCategory, mandate.propertyCategory)
        assertEquals(request.mandateType, mandate.mandateType)
        assertEquals(request.listingType, mandate.listingType)
        assertEquals(request.cityId, mandate.cityId)
        assertNeighborhoods(mandate.id!!, request.neighbourhoodIds)
        assertEquals(request.propertyType, mandate.propertyType)
        assertEquals(request.furnitureType, mandate.furnitureType)
        assertEquals(request.rooms, mandate.rooms)
        assertEquals(request.parkings, mandate.parkings)
        assertEquals(request.area, mandate.area)
        assertEquals(request.waterMeter, mandate.waterMeter)
        assertEquals(request.dedicatedWaterMeter, mandate.dedicatedWaterMeter)
        assertEquals(request.waterTank, mandate.waterTank)
        assertEquals(request.waterWell, mandate.waterWell)
        assertEquals(request.electricityMeter, mandate.electricityMeter)
        assertEquals(request.dedicatedElectricityMeter, mandate.dedicatedElectricityMeter)
        assertEquals(request.generatorSet, mandate.generatorSet)
        assertEquals(request.solarPanel, mandate.solarPanel)
        assertEquals(request.roadPaved, mandate.roadPaved)
        assertEquals(request.trackAccessibleByCar, mandate.trackAccessibleByCar)
        assertEquals(request.trackInaccessibleByCar, mandate.trackInaccessibleByCar)
        assertEquals(request.securedFenced, mandate.securedFenced)
        assertEquals(request.securityGuard, mandate.securityGuard)
        assertEquals(request.videoSurveillance, mandate.videoSurveillance)
        assertEquals(request.price.amount, mandate.price)
        assertEquals(request.price.currency, mandate.currencyCode)
        assertEquals(request.price.periodicity, mandate.pricePeriodicityType)
        assertEquals(request.securityDeposit, mandate.securityDeposit)
        assertEquals(request.advanceRent, mandate.advanceRent)
        assertEquals(request.leaseTerm, mandate.leaseTerm)
        assertEquals(request.noticePeriod, mandate.noticePeriod)
        assertEquals(request.movingPeriod, mandate.movingPeriod)
        assertEquals(request.availableFrom, mandate.availableFrom)
        assertEquals(request.preferredContactPeriod, mandate.preferredContactPeriod)
        assertEquals(request.comments, mandate.comments)

        val party = partyService.findByEmailOrNull(request.email)!!
        assertEquals(TENANT_ID, party.tenantId)
        assertEquals(request.firstName, party.firstName)
        assertEquals(request.lastName, party.lastName)
        assertEquals(request.email.lowercase(), party.email)

        val customer = customerDao.findById(mandate.customerId).get()
        assertEquals(TENANT_ID, customer.tenantId)
        assertEquals(party.id, customer.party.id)
    }

    @Test
    @Sql(
        scripts = ["/db/test/clean.sql", "/db/test/mandate/CreateMandateEndpoint.sql"],
        statements = [
            "INSERT INTO T_PARTY(id, tenant_id, email, first_name, last_name, kyc_status) VALUES " +
                "(200, 1, 'kim.possible@gmail.com', 'Kim', 'Possible', 'VERIFIED')",
            "INSERT INTO T_AGENT(id, tenant_id, party_id, city_id) VALUES (20, 1, 200, 2370201)",
        ],
    )
    fun `the new mandate is offered to an agent`() {
        confirmedEmailService.confirm(request.email) // AC7: an already-confirmed address dispatches directly
        val response = rest.postForEntity("/v1/mandates", request, CreateMandateResponse::class.java)
        awaitAsyncTasks() // Dispatched after commit

        val mandateId = response.body!!.mandateId
        val assignments =
            rest.getForEntity("/v1/assignments?mandate-id=$mandateId", SearchAssignmentResponse::class.java)
                .body!!.assignments
        assertEquals(20L, assignments.single().agentId)
        assertEquals(AssignmentStatus.PENDING, assignments.single().status)
    }

    @Test
    fun `create for existing party`() {
        val response = rest.postForEntity(
            "/v1/mandates",
            request.copy(email = "007@gmail.com", whatsappNumber = "+237650000001"),
            CreateMandateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)

        val mandate = dao.findById(response.body!!.mandateId).get()
        val customer = customerDao.findById(mandate.customerId).get()
        assertEquals(100L, customer.party.id)
    }

    @Test
    fun `create for existing customer`() {
        val response = rest.postForEntity(
            "/v1/mandates",
            request.copy(email = "omam.mbiyick@gmail.com", whatsappNumber = "+237650000044"),
            CreateMandateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)

        val mandate = dao.findById(response.body!!.mandateId).get()
        assertEquals(101L, mandate.customerId)
    }

    @Test
    fun `no first name`() {
        val response = rest.postForEntity("/v1/mandates", request.copy(firstName = ""), ErrorResponse::class.java)
        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
    }

    @Test
    fun `no last name`() {
        val response = rest.postForEntity("/v1/mandates", request.copy(lastName = ""), ErrorResponse::class.java)
        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
    }

    @Test
    fun `no email`() {
        val response = rest.postForEntity("/v1/mandates", request.copy(email = ""), ErrorResponse::class.java)
        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
    }

    @Test
    fun `no mobile money number`() {
        val response = rest.postForEntity(
            "/v1/mandates",
            request.copy(whatsappNumber = ""),
            ErrorResponse::class.java,
        )
        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
    }

    @Test
    fun `stores the nationality`() {
        val response = rest.postForEntity("/v1/mandates", request.copy(nationality = "FR"), CreateMandateResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals("FR", dao.findById(response.body!!.mandateId).get().nationality)
    }

    @Test
    fun `normalizes the nationality`() {
        val response = rest.postForEntity("/v1/mandates", request.copy(nationality = " fr"), CreateMandateResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals("FR", dao.findById(response.body!!.mandateId).get().nationality)
    }

    @Test
    fun `stores no nationality when blank or missing`() {
        val blank = rest.postForEntity("/v1/mandates", request.copy(nationality = ""), CreateMandateResponse::class.java)
        val missing = rest.postForEntity(
            "/v1/mandates",
            request.copy(email = "other.visitor@gmail.com", nationality = null),
            CreateMandateResponse::class.java,
        )

        assertNull(dao.findById(blank.body!!.mandateId).get().nationality)
        assertNull(dao.findById(missing.body!!.mandateId).get().nationality)
    }

    @Test
    fun `rejects an unknown nationality`() {
        val before = dao.count()
        listOf("XX", "FRA").forEach { code ->
            val response = rest.postForEntity("/v1/mandates", request.copy(nationality = code), ErrorResponse::class.java)

            assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
            assertEquals("nationality", response.body?.error?.parameter?.name)
        }
        assertEquals(before, dao.count())
    }

    @Test
    fun `takes the nationality from the request on an origin listing`() {
        val response = rest.postForEntity("/v1/mandates", visitor.copy(nationality = "NG"), CreateMandateResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals("NG", dao.findById(response.body!!.mandateId).get().nationality)
    }

    // What the public listing page posts: the contact, the moving period and the origin listing, no criterion
    private val visitor = CreateMandateRequest(
        propertyCategory = PropertyCategory.COMMERCIAL, // tampered
        mandateType = MandateType.SEARCH,
        listingType = ListingType.SALE, // tampered
        cityId = 2220957L, // tampered
        neighbourhoodIds = listOf(222L), // tampered
        rooms = "9", // tampered
        price = Money(amount = 1, currency = "EUR", periodicity = PeriodicityType.YEARLY), // tampered
        movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
        firstName = "Awa",
        lastName = "Ndiaye",
        email = "awa.ndiaye@gmail.com",
        whatsappNumber = "+237650000002",
        originListingId = 500L,
    )

    @Test
    fun `a mandate created from a listing takes the listing's criteria`() {
        val response = rest.postForEntity("/v1/mandates", visitor, CreateMandateResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val mandate = dao.findById(response.body!!.mandateId).get()
        assertEquals(PropertyCategory.RESIDENTIAL, mandate.propertyCategory)
        assertEquals(MandateType.SEARCH, mandate.mandateType)
        assertEquals(ListingType.RENTAL, mandate.listingType)
        assertEquals(2370201L, mandate.cityId)
        assertNeighborhoods(mandate.id!!, listOf(111L))
        assertEquals("2", mandate.rooms)
        assertEquals("1", mandate.parkings)
        assertEquals(75, mandate.area)
        assertTrue(mandate.waterTank)
        assertEquals(175000L, mandate.price)
        assertEquals("XAF", mandate.currencyCode)
        assertEquals(PeriodicityType.MONTHLY, mandate.pricePeriodicityType)
        assertEquals(MovingPeriod.WITHIN_3_MONTHS, mandate.movingPeriod) // the visitor's
        assertEquals(500L, mandate.originListingId)
    }

    @Test
    fun `a sold listing seeds the criteria without origin`() {
        val response = rest.postForEntity(
            "/v1/mandates",
            visitor.copy(originListingId = 501L),
            CreateMandateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)

        val mandate = dao.findById(response.body!!.mandateId).get()
        assertNull(mandate.originListingId)
        assertEquals(2370201L, mandate.cityId)
        assertEquals(175000L, mandate.price)
    }

    @Test
    fun `an unknown listing is 404`() {
        val response = rest.postForEntity(
            "/v1/mandates",
            visitor.copy(originListingId = 999L),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.LISTING_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `a second request for the same search creates no second mandate`() {
        val first = rest.postForEntity("/v1/mandates", visitor, CreateMandateResponse::class.java)
        val second = rest.postForEntity("/v1/mandates", visitor, CreateMandateResponse::class.java)
        awaitAsyncTasks()

        assertEquals(HttpStatus.OK, second.statusCode)
        assertEquals(first.body!!.mandateId, second.body!!.mandateId) // the same search, not a duplicate
        assertEquals(1, countSearches(visitor.email))
    }

    @Test
    fun `an anonymous request proposes the listing on the customer's existing search`() {
        val response = rest.postForEntity(
            "/v1/mandates",
            visitor.copy(email = "existing.search@gmail.com"),
            CreateMandateResponse::class.java,
        )
        awaitAsyncTasks()

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(402L, response.body!!.mandateId) // the search it already has
        assertEquals(1, countSearches("existing.search@gmail.com"))
        assertEquals(1, countMatches(402L, 500L))
        assertEquals("PROPOSED", matchStatus(402L, 500L))

        // The customer is e-mailed the proposal, the agent is told nothing yet
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "email not received")
        val recipients = smtp.receivedMessages.map { it.allRecipients.single().toString() }
        assertEquals(1, recipients.size, recipients.toString())
        assertTrue(recipients.single().contains("existing.search@gmail.com"), recipients.toString())
        assertTrue(smtp.receivedMessages.single().content.toString().contains("/match/"))
    }

    @Test
    fun `AC1 - the customer's own request accepts the listing on its existing search, e-mailing only the customer`() {
        userId = 12L
        val token = createAccessToken(application = ApplicationCode.PUBLIC_PORTAL, roles = emptyArray())

        val response = `as`(token) {
            rest.postForEntity(
                "/v1/mandates",
                visitor.copy(email = "existing.search@gmail.com"),
                CreateMandateResponse::class.java,
            )
        }
        awaitAsyncTasks()

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals("ACCEPTED", matchStatus(402L, 500L))

        // No agent message about the like: only the customer gets its booking link
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "email not received")
        assertFalse(smtp.waitForIncomingEmail(1000, 2), "the agent must not be notified about a like")
        val recipients = smtp.receivedMessages.map { it.allRecipients.single().toString() }
        assertEquals(1, recipients.size, recipients.toString())
        assertTrue(recipients.single().contains("existing.search@gmail.com"), recipients.toString())
        assertTrue(smtp.receivedMessages.single().content.toString().contains("/match/"))
    }

    @Test
    fun `the customer accepting its proposal tells its agent`() {
        rest.postForEntity(
            "/v1/mandates",
            visitor.copy(email = "existing.search@gmail.com"),
            CreateMandateResponse::class.java,
        )
        awaitAsyncTasks()
        val matchId = matchId(402L, 500L)

        userId = 12L
        val token = createAccessToken(application = ApplicationCode.PUBLIC_PORTAL, roles = emptyArray())
        val accepted = `as`(token) { rest.postForEntity("/v1/matches/$matchId/accept", null, Void::class.java) }
        awaitAsyncTasks()

        assertEquals(HttpStatus.OK, accepted.statusCode)
        assertEquals("ACCEPTED", matchStatus(402L, 500L))
        assertTrue(
            smtp.receivedMessages.any { it.allRecipients.single().toString().contains("listing.agent@gmail.com") },
            smtp.receivedMessages.map { it.allRecipients.single().toString() }.toString(),
        )
    }

    // The price per m² is never stored: only the budget and the surface travel.

    @Test
    fun `create a sale search with its financing and land documents`() {
        val sale = request.copy(
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.COMMERCIAL,
            propertyType = PropertyType.LAND,
            rooms = null,
            furnitureType = null,
            parkings = null,
            area = 400,
            price = Money(amount = 10_000_000, currency = "XAF", periodicity = PeriodicityType.NONE),
            financingType = FinancingType.CASH,
            titleDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
        )

        val created = rest.postForEntity("/v1/mandates", sale, CreateMandateResponse::class.java)

        assertEquals(HttpStatus.OK, created.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/${created.body!!.mandateId}", GetMandateResponse::class.java)
            .body!!.mandate
        assertEquals(ListingType.SALE, mandate.listingType)
        assertEquals(FinancingType.CASH, mandate.financingType)
        assertEquals(listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN), mandate.titleDocuments)
        assertEquals(PeriodicityType.NONE, mandate.price.periodicity)
        assertNull(mandate.rooms)
        assertNull(mandate.furnitureType)
    }

    @Test
    fun `drop the financing of a rental`() {
        val created = rest.postForEntity(
            "/v1/mandates",
            request.copy(listingType = ListingType.RENTAL, financingType = FinancingType.CASH),
            CreateMandateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, created.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/${created.body!!.mandateId}", GetMandateResponse::class.java)
            .body!!.mandate
        assertNull(mandate.financingType)
    }

    @Test
    fun `keep the documents of a house sale`() {
        val created = rest.postForEntity(
            "/v1/mandates",
            request.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = PropertyType.HOUSE,
                titleDocuments = listOf(TitleDocumentType.LAND_TITLE),
            ),
            CreateMandateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, created.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/${created.body!!.mandateId}", GetMandateResponse::class.java)
            .body!!.mandate
        assertEquals(listOf(TitleDocumentType.LAND_TITLE), mandate.titleDocuments)
    }

    @Test
    fun `keep a land sale with no document`() {
        val created = rest.postForEntity(
            "/v1/mandates",
            request.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.COMMERCIAL,
                propertyType = PropertyType.LAND,
                titleDocuments = emptyList(),
            ),
            CreateMandateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, created.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/${created.body!!.mandateId}", GetMandateResponse::class.java)
            .body!!.mandate
        assertEquals(emptyList(), mandate.titleDocuments)
    }

    @Test
    fun `create a land sale with its ownership documents`() {
        val sale = request.copy(
            listingType = ListingType.SALE,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.LAND,
            rooms = null,
            furnitureType = null,
            parkings = null,
            area = 800,
            price = Money(amount = 45_000_000, currency = "XAF", periodicity = PeriodicityType.NONE),
            ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
        )

        val created = rest.postForEntity("/v1/mandates", sale, CreateMandateResponse::class.java)

        assertEquals(HttpStatus.OK, created.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/${created.body!!.mandateId}", GetMandateResponse::class.java)
            .body!!.mandate
        assertEquals(ListingType.SALE, mandate.listingType)
        assertEquals(
            listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
            mandate.ownershipDocuments,
        )
        assertEquals(PeriodicityType.NONE, mandate.price.periodicity)
    }

    @Test
    fun `keep the ownership documents of a house sale`() {
        val created = rest.postForEntity(
            "/v1/mandates",
            request.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = PropertyType.HOUSE,
                ownershipDocuments = listOf(TitleDocumentType.SURVEY_PLAN),
            ),
            CreateMandateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, created.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/${created.body!!.mandateId}", GetMandateResponse::class.java)
            .body!!.mandate
        assertEquals(listOf(TitleDocumentType.SURVEY_PLAN), mandate.ownershipDocuments)
    }

    @Test
    fun `store the levels and units of a building sale`() {
        val created = rest.postForEntity(
            "/v1/mandates",
            request.copy(
                propertyCategory = PropertyCategory.COMMERCIAL,
                listingType = ListingType.SALE,
                propertyType = PropertyType.BUILDING,
                levels = 3,
                units = 12,
            ),
            CreateMandateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, created.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/${created.body!!.mandateId}", GetMandateResponse::class.java)
            .body!!.mandate
        assertEquals(3, mandate.levels)
        assertEquals(12, mandate.units)
    }

    @Test
    fun `a rental building keeps no count`() {
        val created = rest.postForEntity(
            "/v1/mandates",
            request.copy(
                propertyCategory = PropertyCategory.COMMERCIAL,
                listingType = ListingType.RENTAL,
                propertyType = PropertyType.BUILDING,
                levels = 3,
                units = 12,
            ),
            CreateMandateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, created.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/${created.body!!.mandateId}", GetMandateResponse::class.java)
            .body!!.mandate
        assertNull(mandate.levels)
        assertNull(mandate.units)
    }

    @Test
    fun `a sale land keeps no count`() {
        val created = rest.postForEntity(
            "/v1/mandates",
            request.copy(
                propertyCategory = PropertyCategory.COMMERCIAL,
                listingType = ListingType.SALE,
                propertyType = PropertyType.LAND,
                levels = 3,
                units = 12,
            ),
            CreateMandateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, created.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/${created.body!!.mandateId}", GetMandateResponse::class.java)
            .body!!.mandate
        assertNull(mandate.levels)
        assertNull(mandate.units)
    }

    @Test
    fun `drop the ownership documents of a rental`() {
        val created = rest.postForEntity(
            "/v1/mandates",
            request.copy(
                listingType = ListingType.RENTAL,
                propertyType = PropertyType.LAND,
                ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE),
            ),
            CreateMandateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, created.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/${created.body!!.mandateId}", GetMandateResponse::class.java)
            .body!!.mandate
        assertEquals(emptyList(), mandate.ownershipDocuments)
    }

    @Test
    fun `keep a land sale with no ownership document`() {
        val created = rest.postForEntity(
            "/v1/mandates",
            request.copy(
                listingType = ListingType.SALE,
                propertyCategory = PropertyCategory.RESIDENTIAL,
                propertyType = PropertyType.LAND,
                ownershipDocuments = emptyList(),
            ),
            CreateMandateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, created.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/${created.body!!.mandateId}", GetMandateResponse::class.java)
            .body!!.mandate
        assertEquals(emptyList(), mandate.ownershipDocuments)
    }

    private fun countSearches(email: String): Int = ds.connection.use { conn ->
        conn.prepareStatement(
            "SELECT COUNT(*) FROM T_MANDATE m JOIN T_CUSTOMER c ON c.id = m.customer_id " +
                "JOIN T_PARTY p ON p.id = c.party_id WHERE p.email = ? AND m.mandate_type = 'SEARCH'",
        ).use { stmt ->
            stmt.setString(1, email)
            stmt.executeQuery().use { rs ->
                rs.next()
                rs.getInt(1)
            }
        }
    }

    private fun countMatches(mandateId: Long, listingId: Long): Int = ds.connection.use { conn ->
        conn.prepareStatement("SELECT COUNT(*) FROM T_MATCH WHERE mandate_id = ? AND listing_id = ?").use { stmt ->
            stmt.setLong(1, mandateId)
            stmt.setLong(2, listingId)
            stmt.executeQuery().use { rs ->
                rs.next()
                rs.getInt(1)
            }
        }
    }

    @Test
    fun `a fourth new search is rate limited`() {
        val search = request.copy(
            mandateType = MandateType.SEARCH,
            email = "capped.visitor@gmail.com",
            whatsappNumber = "+237650000003",
        )

        val response = rest.postForEntity("/v1/mandates", search, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_RATE_LIMITED, response.body?.error?.code)
        // The fixture's three searches are still the only ones for this customer: the fourth was not saved.
        assertEquals(
            3L,
            dao.countByCustomerIdAndMandateTypeAndCreatedAtAfter(
                103,
                MandateType.SEARCH,
                Date(System.currentTimeMillis() - 86_400_000L),
            ),
        )
    }

    private fun matchId(mandateId: Long, listingId: Long): Long = ds.connection.use { conn ->
        conn.prepareStatement("SELECT id FROM T_MATCH WHERE mandate_id = ? AND listing_id = ?").use { stmt ->
            stmt.setLong(1, mandateId)
            stmt.setLong(2, listingId)
            stmt.executeQuery().use { rs ->
                assertTrue(rs.next(), "match not found")
                rs.getLong(1)
            }
        }
    }

    private fun matchStatus(mandateId: Long, listingId: Long): String? = ds.connection.use { conn ->
        conn.prepareStatement("SELECT status FROM T_MATCH WHERE mandate_id = ? AND listing_id = ?").use { stmt ->
            stmt.setLong(1, mandateId)
            stmt.setLong(2, listingId)
            stmt.executeQuery().use { rs ->
                if (rs.next()) rs.getString(1) else null
            }
        }
    }

    private fun assertNeighborhoods(mandateId: Long, expectedNeighborhoodIds: List<Long>) {
        val actualNeighborhoodIds = ds.connection.use { conn ->
            conn.prepareStatement("SELECT neighborhood_id FROM T_MANDATE_NEIGHBORHOOD WHERE mandate_id = ?")
                .use { stmt ->
                    stmt.setLong(1, mandateId)
                    stmt.executeQuery().use { rs ->
                        val ids = mutableListOf<Long>()
                        while (rs.next()) {
                            ids.add(rs.getLong("neighborhood_id"))
                        }
                        ids
                    }
                }
        }
        assertEquals(expectedNeighborhoodIds.sorted(), actualNeighborhoodIds.sorted())
    }
}
