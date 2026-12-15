package com.wutsi.ndopify.mandate.server.endpoint

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.listing.dto.ContactPeriodType
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateResponse
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.platform.mail.verification.EmailVerifier
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Mandate creation never calls the e-mail verifier (#717): even with an `EmailVerifier` configured, the mandate's
 * confirmation e-mail is what proves the address, so no SES call is made.
 */
@TestPropertySource(
    properties = [
        "ndopify.mail.verification.provider=ses",
        "ndopify.mail.verification.throttle.per-ip-per-hour=1000",
        "ndopify.mail.verification.throttle.daily-cap=1000",
    ],
)
@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/CreateMandateEndpoint.sql"])
class CreateMandateEmailEndpointTest : TenantAwareEndpointIntegrationTest() {
    @MockitoBean
    private lateinit var verifier: EmailVerifier

    @Autowired
    private lateinit var mandateDao: MandateRepository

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
    fun `AC2 - creating a mandate never calls the e-mail verifier`() {
        val mandates = mandateDao.count()

        val response = rest.postForEntity("/v1/mandates", request, CreateMandateResponse::class.java)

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(mandates + 1, mandateDao.count())
        verify(verifier, never()).verify(any())
    }
}
