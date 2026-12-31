package com.wutsi.ndopify.mandate.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.GetMandateResponse
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.refdata.dto.RoleCode
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/GetMandateEndpoint.sql"])
class GetMandateEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    // Admin, but for the customers (users 13 and 14), who have no role
    override val roles: Array<String>
        get() = if (userId == USER_ID) arrayOf(RoleCode.ADMIN) else arrayOf("ROLE_USER")

    @Test
    fun get() {
        val response = rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)

        val mandate = response.body!!.mandate
        assertEquals(1L, mandate.id)
        assertEquals(10L, mandate.customerId)
        assertNull(mandate.agentId)
        assertEquals(PropertyCategory.RESIDENTIAL, mandate.propertyCategory)
        assertEquals(MandateStatus.PENDING_ASSIGNMENT, mandate.status)
        assertEquals(MandateType.SEARCH, mandate.mandateType)
        assertEquals(ListingType.RENTAL, mandate.listingType)
        assertNull(mandate.financingType)
        assertEquals(emptyList(), mandate.titleDocuments)
        assertEquals(emptyList(), mandate.ownershipDocuments)
        assertEquals(2370201L, mandate.cityId)
        assertEquals(listOf(111L, 222L), mandate.neighborhoodIds.sorted())
        assertEquals(PropertyType.APARTMENT, mandate.propertyType)
        assertEquals(FurnitureType.entries[1], mandate.furnitureType)
        assertEquals("2", mandate.rooms)
        assertEquals("1", mandate.parkings)
        assertEquals(75, mandate.area)
        assertTrue(mandate.waterMeter)
        assertTrue(mandate.dedicatedWaterMeter)
        assertTrue(mandate.waterTank)
        assertTrue(mandate.waterWell)
        assertTrue(mandate.electricityMeter)
        assertFalse(mandate.dedicatedElectricityMeter)
        assertTrue(mandate.generatorSet)
        assertTrue(mandate.solarPanel)
        assertFalse(mandate.roadPaved)
        assertTrue(mandate.trackAccessibleByCar)
        assertFalse(mandate.trackInaccessibleByCar)
        assertTrue(mandate.securedFenced)
        assertTrue(mandate.securityGuard)
        assertTrue(mandate.videoSurveillance)
        assertEquals(150000L, mandate.price.amount)
        assertEquals("XAF", mandate.price.currency)
        assertEquals(PeriodicityType.MONTHLY, mandate.price.periodicity)
        assertEquals(2, mandate.securityDeposit)
        assertEquals(3, mandate.advanceRent)
        assertEquals(12, mandate.leaseTerm)
        assertEquals(1, mandate.noticePeriod)
        assertEquals(MovingPeriod.WITHIN_3_MONTHS, mandate.movingPeriod)
        assertEquals(LocalDate.of(2026, 11, 3), mandate.availableFrom)
        assertEquals(ContactPeriodType.entries[1], mandate.preferredContactPeriod)
        assertEquals("Close to the market", mandate.comments)
        assertEquals(Money(5000, "XAF"), mandate.visitFee)
        assertNull(mandate.dealMatchId)
        assertFalse(mandate.dealOutside)
        assertNull(mandate.nationality) // Created before the nationality was asked
        assertFalse(mandate.expat)
    }

    @Test
    fun `AC8 - the mandate answers its own fee, not its contract's`() {
        val response = rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(Money(5000, "XAF"), response.body!!.mandate.visitFee)
    }

    @Test
    fun `returns the nationality and expat`() {
        userId = 15L // Agent 20, the mandate's

        val expat = get(3)
        assertEquals("FR", expat.nationality)
        assertTrue(expat.expat)

        val local = get(4)
        assertEquals("CM", local.nationality)
        assertFalse(local.expat)
    }

    @Test
    fun `hides the nationality from the pending assignment's agent`() {
        userId = 16L // Agent 30, only pending assignment on mandate 3

        val mandate = get(3)

        assertNull(mandate.nationality)
        assertTrue(mandate.expat)
    }

    @Test
    fun `returns the nationality to the customer and to an admin`() {
        userId = 13L
        assertEquals("FR", get(3).nationality)

        userId = USER_ID
        assertEquals("FR", get(3).nationality)
    }

    @Test
    fun `a closed mandate carries its deal offer`() {
        userId = 15L // Agent 20, mandate 5's

        val mandate = get(5)

        assertEquals(MandateStatus.CLOSED, mandate.status)
        assertEquals(8007L, mandate.dealOfferId)
        assertEquals(245000L, mandate.finalPrice)
        assertNull(mandate.dealMatchId)
    }

    @Test
    fun `AC4 - a closed mandate's agent reads its recorded Earned commission`() {
        userId = 15L // Agent 20, mandate 5's

        val recorded = get(5).earnedCommission!!

        assertEquals(8.33, recorded.rate)
        assertEquals(Money(245_000, "XAF"), recorded.commission)
        assertEquals(Money(2_940_000, "XAF"), recorded.base)
        assertEquals(12, recorded.leaseTerm)
        assertEquals(50, recorded.coBrokerageRate)
        assertEquals(Money(123_000, "XAF"), recorded.coBrokerageShare)
        assertEquals(Money(368_000, "XAF"), recorded.earned)
    }

    @Test
    fun `AC4 - the mandate's customer reads no recorded commission`() {
        userId = 13L // Customer 10, mandate 5's customer

        val mandate = get(5)

        assertEquals(MandateStatus.CLOSED, mandate.status)
        assertNull(mandate.earnedCommission)
    }

    @Test
    fun `AC4 - an open mandate has no recorded commission`() {
        userId = 15L

        assertNull(get(3).earnedCommission)
    }

    @Test
    fun `mandate not found`() {
        val response = rest.getForEntity("/v1/mandates/999", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun `mandate from another tenant is not found`() {
        val response = rest.getForEntity("/v1/mandates/2", ErrorResponse::class.java)

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
    }

    @Test
    fun customer() {
        userId = 13L

        val response = rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(1L, response.body!!.mandate.id)
    }

    @Test
    fun otherCustomer() {
        userId = 14L

        val response = rest.getForEntity("/v1/mandates/1", ErrorResponse::class.java)

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, response.body?.error?.code)
    }

    private fun get(id: Long) =
        rest.getForEntity("/v1/mandates/$id", GetMandateResponse::class.java).body!!.mandate
}
