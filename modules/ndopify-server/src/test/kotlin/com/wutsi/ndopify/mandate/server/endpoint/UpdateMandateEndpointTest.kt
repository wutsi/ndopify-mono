package com.wutsi.ndopify.mandate.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.FinancingType
import com.wutsi.ndopify.mandate.dto.GetMandateResponse
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.TitleDocumentType
import com.wutsi.ndopify.mandate.dto.UpdateMandateRequest
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDate
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/UpdateMandateEndpoint.sql"])
class UpdateMandateEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    override val roles = arrayOf(RoleCode.ADMIN)

    @Autowired
    private lateinit var dao: MandateRepository

    @Autowired
    private lateinit var contractDao: ContractRepository

    @Autowired
    private lateinit var ds: DataSource

    private val request = UpdateMandateRequest(
        propertyCategory = PropertyCategory.COMMERCIAL,
        listingType = ListingType.SALE,
        cityId = 2220957L,
        neighbourhoodIds = listOf(333L),
        propertyType = PropertyType.OFFICE,
        furnitureType = FurnitureType.entries.last(),
        rooms = "4",
        parkings = "2",
        area = 300,
        waterMeter = true,
        dedicatedWaterMeter = false,
        waterTank = false,
        waterWell = false,
        electricityMeter = true,
        dedicatedElectricityMeter = true,
        generatorSet = false,
        solarPanel = false,
        roadPaved = false,
        trackAccessibleByCar = true,
        trackInaccessibleByCar = false,
        securedFenced = false,
        securityGuard = false,
        videoSurveillance = false,
        price = Money(amount = 90000000, "XAF", PeriodicityType.NONE),
        securityDeposit = null,
        advanceRent = null,
        leaseTerm = null,
        movingPeriod = MovingPeriod.AFTER_3_MONTHS,
        availableFrom = LocalDate.of(2027, 1, 15),
        noticePeriod = null,
        comments = "Ocean view",
    )

    @Test
    fun `security deposit over 24 months - 400`() {
        val response = rest.postForEntity(
            "/v1/mandates/1",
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
            "/v1/mandates/1",
            request.copy(advanceRent = 25),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals("advanceRent", response.body?.error?.parameter?.name)
    }

    @Test
    fun update() {
        val response = rest.postForEntity("/v1/mandates/1", request, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val mandate = dao.findById(1L).get()
        assertEquals(TENANT_ID, mandate.tenantId)
        assertEquals(10L, mandate.customerId)
        assertNull(mandate.agentId)
        assertEquals(MandateStatus.PENDING_ASSIGNMENT, mandate.status)
        assertEquals(request.propertyCategory, mandate.propertyCategory)
        assertEquals(request.listingType, mandate.listingType)
        assertEquals(request.cityId, mandate.cityId)
        assertEquals(request.neighbourhoodIds, neighborhoodIds(1L))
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
        assertNull(mandate.securityDeposit)
        assertNull(mandate.advanceRent)
        assertNull(mandate.leaseTerm)
        assertNull(mandate.noticePeriod)
        assertEquals(request.movingPeriod, mandate.movingPeriod)
        assertEquals(request.availableFrom, mandate.availableFrom)
        assertEquals(ContactPeriodType.entries[1], mandate.preferredContactPeriod)
        assertEquals(request.comments, mandate.comments)
    }

    @Test
    fun `update without availableFrom clears it`() {
        ds.connection.use {
            it.createStatement().executeUpdate("UPDATE T_MANDATE SET available_from = '2026-11-03' WHERE id = 1")
        }

        val response = rest.postForEntity("/v1/mandates/1", request.copy(availableFrom = null), Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertNull(dao.findById(1L).get().availableFrom)
    }

    @Test
    fun `changes the nationality`() {
        val response = rest.postForEntity("/v1/mandates/1", request.copy(nationality = " fr"), Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals("FR", dao.findById(1L).get().nationality)
    }

    @Test
    fun `keeps the nationality when the update omits it`() {
        val missing = rest.postForEntity("/v1/mandates/1", request.copy(nationality = null), Any::class.java)
        val blank = rest.postForEntity("/v1/mandates/1", request.copy(nationality = ""), Any::class.java)

        assertEquals(HttpStatus.OK, missing.statusCode)
        assertEquals(HttpStatus.OK, blank.statusCode)
        assertEquals("CM", dao.findById(1L).get().nationality)
    }

    @Test
    fun `changes only this mandate's nationality`() {
        rest.postForEntity("/v1/mandates/1", request.copy(nationality = "FR"), Any::class.java)

        assertEquals("FR", dao.findById(1L).get().nationality)
        assertEquals("CM", dao.findById(6L).get().nationality) // The same customer's other mandate
    }

    @Test
    fun `rejects an unknown nationality`() {
        listOf("XX", "FRA").forEach { code ->
            val response = rest.postForEntity("/v1/mandates/1", request.copy(nationality = code), ErrorResponse::class.java)

            assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
            assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
            assertEquals("nationality", response.body?.error?.parameter?.name)
        }

        val mandate = dao.findById(1L).get()
        assertEquals("CM", mandate.nationality)
        assertEquals(0L, mandate.version)
        assertNotEquals(request.comments, mandate.comments)
    }

    @Test
    fun `current version - saved, and the next update needs the new one`() {
        val response = rest.postForEntity("/v1/mandates/1", request.copy(version = 0), Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(request.comments, dao.findById(1L).get().comments)
        val mandate = rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate
        assertEquals(1L, mandate.version)
    }

    @Test
    fun `stale version - 409, nothing saved`() {
        val response = rest.postForEntity("/v1/mandates/1", request.copy(version = 7), ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_VERSION_CONFLICT, response.body?.error?.code)

        val mandate = dao.findById(1L).get()
        assertEquals(0L, mandate.version)
        assertNotEquals(request.comments, mandate.comments)
    }

    @Test
    fun `waiting for approval - its contract is cancelled, back to assigned`() {
        val response = rest.postForEntity("/v1/mandates/3", request, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val mandate = dao.findById(3L).get()
        assertEquals(MandateStatus.ASSIGNED, mandate.status)
        assertEquals(request.comments, mandate.comments)
        assertEquals("c-3", mandate.contractId)
        assertEquals(ContractStatus.CANCELLED, contractDao.findById("c-3").get().status)
    }

    @Test
    fun `assigned - its draft contract is kept`() {
        val response = rest.postForEntity("/v1/mandates/6", request, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(MandateStatus.ASSIGNED, dao.findById(6L).get().status)
        assertEquals(ContractStatus.DRAFT, contractDao.findById("c-6").get().status)
    }

    @Test
    fun `approved - 409, nothing saved`() {
        val response = rest.postForEntity("/v1/mandates/4", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ALREADY_APPROVED, response.body?.error?.code)
        assertEquals("Before", dao.findById(4L).get().comments)
        assertEquals(ContractStatus.SIGNED, contractDao.findById("c-4").get().status)
    }

    @Test
    fun `cancelled - 409, nothing saved`() {
        val response = rest.postForEntity("/v1/mandates/5", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ALREADY_CLOSED, response.body?.error?.code)
        assertEquals("Before", dao.findById(5L).get().comments)
    }

    @Test
    fun `mandate not found`() {
        val response = rest.postForEntity("/v1/mandates/999", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `mandate from another tenant is not found`() {
        val response = rest.postForEntity("/v1/mandates/2", request, ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `update keeps the financing and land documents of a land sale`() {
        val sale = request.copy(
            propertyType = PropertyType.LAND,
            financingType = FinancingType.CASH,
            titleDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.CERTIFICATE_OF_OWNERSHIP),
        )

        val response = rest.postForEntity("/v1/mandates/1", sale, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate
        assertEquals(FinancingType.CASH, mandate.financingType)
        assertEquals(
            listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.CERTIFICATE_OF_OWNERSHIP),
            mandate.titleDocuments,
        )
    }

    @Test
    fun `update drops the financing of a rental`() {
        val response = rest.postForEntity(
            "/v1/mandates/1",
            request.copy(listingType = ListingType.RENTAL, financingType = FinancingType.CASH),
            Any::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertNull(rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate.financingType)
    }

    @Test
    fun `update keeps the documents of a house sale`() {
        val response = rest.postForEntity(
            "/v1/mandates/1",
            request.copy(propertyType = PropertyType.HOUSE, titleDocuments = listOf(TitleDocumentType.LAND_TITLE)),
            Any::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(
            listOf(TitleDocumentType.LAND_TITLE),
            rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate.titleDocuments,
        )
    }

    @Test
    fun `update keeps a land sale with no document`() {
        val response = rest.postForEntity(
            "/v1/mandates/1",
            request.copy(propertyType = PropertyType.LAND, titleDocuments = emptyList()),
            Any::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(
            emptyList(),
            rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate.titleDocuments,
        )
    }

    @Test
    fun `update keeps the ownership documents of a land sale`() {
        val sale = request.copy(
            propertyType = PropertyType.LAND,
            ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
        )

        val response = rest.postForEntity("/v1/mandates/1", sale, Any::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate
        assertEquals(
            listOf(TitleDocumentType.LAND_TITLE, TitleDocumentType.SURVEY_PLAN),
            mandate.ownershipDocuments,
        )
    }

    @Test
    fun `update keeps the ownership documents of a house sale`() {
        val response = rest.postForEntity(
            "/v1/mandates/1",
            request.copy(propertyType = PropertyType.HOUSE, ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE)),
            Any::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(
            listOf(TitleDocumentType.LAND_TITLE),
            rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate.ownershipDocuments,
        )
    }

    @Test
    fun `update drops the ownership documents of a rental`() {
        val response = rest.postForEntity(
            "/v1/mandates/1",
            request.copy(
                listingType = ListingType.RENTAL,
                propertyType = PropertyType.LAND,
                ownershipDocuments = listOf(TitleDocumentType.LAND_TITLE),
            ),
            Any::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(
            emptyList(),
            rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate.ownershipDocuments,
        )
    }

    @Test
    fun `update keeps a land sale with no ownership document`() {
        val response = rest.postForEntity(
            "/v1/mandates/1",
            request.copy(propertyType = PropertyType.LAND, ownershipDocuments = emptyList()),
            Any::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(
            emptyList(),
            rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java).body!!.mandate.ownershipDocuments,
        )
    }

    @Test
    fun `store the levels and units of a building sale`() {
        val response = rest.postForEntity(
            "/v1/mandates/6",
            request.copy(propertyType = PropertyType.BUILDING, levels = 3, units = 12),
            Any::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/6", GetMandateResponse::class.java).body!!.mandate
        assertEquals(3, mandate.levels)
        assertEquals(12, mandate.units)
    }

    @Test
    fun `a rental building keeps no count`() {
        val response = rest.postForEntity(
            "/v1/mandates/6",
            request.copy(listingType = ListingType.RENTAL, propertyType = PropertyType.BUILDING, levels = 3, units = 12),
            Any::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val mandate = rest.getForEntity("/v1/mandates/6", GetMandateResponse::class.java).body!!.mandate
        assertNull(mandate.levels)
        assertNull(mandate.units)
    }

    @Test
    fun `a sale land update clears the stored counts`() {
        val building = request.copy(propertyType = PropertyType.BUILDING, levels = 3, units = 12)
        assertEquals(HttpStatus.OK, rest.postForEntity("/v1/mandates/6", building, Any::class.java).statusCode)

        val land = request.copy(propertyType = PropertyType.LAND, levels = 3, units = 12)
        assertEquals(HttpStatus.OK, rest.postForEntity("/v1/mandates/6", land, Any::class.java).statusCode)

        val mandate = rest.getForEntity("/v1/mandates/6", GetMandateResponse::class.java).body!!.mandate
        assertNull(mandate.levels)
        assertNull(mandate.units)
    }

    private fun neighborhoodIds(mandateId: Long): List<Long> {
        return ds.connection.use { conn ->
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
    }
}
