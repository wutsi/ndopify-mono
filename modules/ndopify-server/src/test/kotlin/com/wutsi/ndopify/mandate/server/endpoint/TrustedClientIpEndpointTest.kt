package com.wutsi.ndopify.mandate.server.endpoint

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.common.dto.HttpHeader
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateResponse
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.platform.mail.verification.EmailVerification
import com.wutsi.ndopify.platform.mail.verification.EmailVerifier
import com.wutsi.ndopify.platform.mail.verification.VerificationReason
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

@TestPropertySource(
    properties = [
        "ndopify.mail.verification.provider=ses",
        "ndopify.mail.verification.throttle.per-ip-per-hour=1",
        "ndopify.mail.verification.throttle.daily-cap=1000",
        "ndopify.forwarded-client-ip.secret=test-secret",
    ],
)
@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/CreateMandateEndpoint.sql"])
class TrustedClientIpEndpointTest : TenantAwareEndpointIntegrationTest() {
    @MockitoBean
    private lateinit var verifier: EmailVerifier

    private val request = CreateMandateRequest(
        propertyCategory = PropertyCategory.RESIDENTIAL,
        mandateType = MandateType.LISTING,
        listingType = ListingType.RENTAL,
        cityId = 2370201L,
        neighbourhoodIds = listOf(111L),
        propertyType = PropertyType.APARTMENT,
        furnitureType = FurnitureType.FULLY_FURNISHED,
        rooms = "2",
        area = 75,
        price = Money(amount = 150000, "XAF", PeriodicityType.MONTHLY),
        securityDeposit = 2,
        advanceRent = 3,
        leaseTerm = 12,
        movingPeriod = MovingPeriod.WITHIN_1_MONTH,
        availableFrom = LocalDate.of(2026, 11, 3),
        firstName = "Visitor",
        lastName = "Test",
        email = "visitor@example.com",
        whatsappNumber = "+237671234567",
    )

    private fun post(email: String, ip: String?, secret: String?) {
        val headers = HttpHeaders()
        if (ip != null) headers.set(HttpHeader.FORWARDED_CLIENT_IP, ip)
        if (secret != null) headers.set(HttpHeader.FORWARDED_CLIENT_IP_SECRET, secret)
        val response = rest.exchange(
            "/v1/mandates",
            HttpMethod.POST,
            HttpEntity(request.copy(email = email), headers),
            CreateMandateResponse::class.java,
        )
        assertEquals(HttpStatus.OK, response.statusCode)
    }

    @Test
    fun `the trusted visitor address is the per-IP bucket`() {
        doReturn(EmailVerification(1.0, VerificationReason.NONE)).whenever(verifier).verify(any())

        post("a@example.com", "203.0.113.7", "test-secret") // first visitor, first call: verified
        post("b@example.com", "203.0.113.7", "test-secret") // same bucket is spent: skipped
        post("c@example.com", "198.51.100.9", "test-secret") // second visitor: its own bucket, verified
        post("d@example.com", "192.0.2.1", "wrong") // untrusted: remoteAddr bucket, first call, verified
        post("e@example.com", "192.0.2.2", "wrong") // same remoteAddr bucket is spent: skipped

        verify(verifier, times(1)).verify("a@example.com")
        verify(verifier, never()).verify("b@example.com")
        verify(verifier, times(1)).verify("c@example.com")
        verify(verifier, times(1)).verify("d@example.com")
        verify(verifier, never()).verify("e@example.com")
    }
}
