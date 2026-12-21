package com.wutsi.ndopify.mandate.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.ConfirmMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateResponse
import com.wutsi.ndopify.mandate.dto.GetMandateConfirmationResponse
import com.wutsi.ndopify.mandate.dto.MandateConfirmationState
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.dao.AssignmentRepository
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.platform.mail.verification.EmailAddress
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.security.server.dao.ConfirmedEmailRepository
import com.wutsi.ndopify.security.server.service.ConfirmedEmailService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/MandateConfirmationEndpointsTest.sql"])
class MandateConfirmationEndpointsTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var dao: MandateRepository

    @Autowired
    private lateinit var assignmentDao: AssignmentRepository

    @Autowired
    private lateinit var confirmedEmailRepository: ConfirmedEmailRepository

    @Autowired
    private lateinit var confirmedEmailService: ConfirmedEmailService

    private val request = CreateMandateRequest(
        propertyCategory = PropertyCategory.RESIDENTIAL,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
        cityId = 2370201L,
        neighbourhoodIds = listOf(111L),
        price = Money(250_000, "XAF", PeriodicityType.MONTHLY),
        firstName = "Awa",
        lastName = "Ndiaye",
        email = "ray.new@gmail.com",
        whatsappNumber = "+237650000001",
    )

    @Test
    fun `AC3 - a public-form mandate waits for confirmation with its e-mail, the link confirms and dispatches`() {
        val response = create(request)

        assertEquals(true, response.confirmationRequired)
        assertEquals(72, response.confirmationTtlHours)
        assertEquals("ra•••@gmail.com", response.maskedEmail)
        val mandate = dao.findById(response.mandateId).get()
        assertEquals(MandateStatus.PENDING_CONFIRMATION, mandate.status)
        assertTrue(assignmentDao.findByMandateAndStatusIn(mandate, listOf(AssignmentStatus.PENDING)).isEmpty())

        val token = tokenSentTo(request.email)
        val lookup = rest.getForEntity(
            "/v1/mandates/confirmation?token=$token",
            GetMandateConfirmationResponse::class.java,
        )
        assertEquals(HttpStatus.OK, lookup.statusCode)
        assertEquals(MandateConfirmationState.READY, lookup.body!!.confirmation.state)
        assertEquals("ra•••@gmail.com", lookup.body!!.confirmation.maskedEmail)
        assertFalse(lookup.body!!.confirmation.toString().contains("ray.new@gmail.com"))

        val confirm = rest.postForEntity(
            "/v1/mandates/confirmation",
            ConfirmMandateRequest(token),
            Void::class.java,
        )
        assertEquals(HttpStatus.NO_CONTENT, confirm.statusCode)
        awaitAsyncTasks()

        val confirmed = dao.findById(response.mandateId).get()
        assertEquals(MandateStatus.PENDING_ASSIGNMENT, confirmed.status)
        assertTrue(confirmed.confirmationConfirmedAt != null)
        assertEquals(1, assignmentDao.findByMandateAndStatusIn(confirmed, listOf(AssignmentStatus.PENDING)).size)
        assertTrue(confirmedEmailRepository.existsById(EmailAddress.hash(request.email)))
    }

    @Test
    fun `AC1 - the confirmation e-mail links to the public portal`() {
        create(request)

        val body = bodyOf(confirmationMessage(request.email))

        assertTrue(
            body.contains("https://ndopify-web-test-97e7bcf0539c.herokuapp.com/confirm-mandate?token="),
            "the confirmation e-mail links to the tenant's public portal",
        )
        assertFalse(body.contains("ndopify-partner-central-test"), "never to the Partner Central host")
    }

    @Test
    fun `AC8 - the confirmation contract keeps its lookup, confirm, replay and error mapping`() {
        val response = create(request)
        val token = tokenSentTo(request.email)
        assertEquals(true, response.confirmationRequired)

        val lookup = rest.getForEntity(
            "/v1/mandates/confirmation?token=$token",
            GetMandateConfirmationResponse::class.java,
        )
        assertEquals(HttpStatus.OK, lookup.statusCode)
        assertEquals(MandateConfirmationState.READY, lookup.body!!.confirmation.state)
        assertEquals("ra•••@gmail.com", lookup.body!!.confirmation.maskedEmail)

        assertEquals(
            HttpStatus.NO_CONTENT,
            rest.postForEntity("/v1/mandates/confirmation", ConfirmMandateRequest(token), Void::class.java).statusCode,
        )
        awaitAsyncTasks()
        val replay = rest.postForEntity(
            "/v1/mandates/confirmation",
            ConfirmMandateRequest(token),
            ErrorResponse::class.java,
        )
        assertEquals(HttpStatus.CONFLICT, replay.statusCode)
        assertEquals(ErrorCode.MANDATE_ALREADY_CONFIRMED, replay.body?.error?.code)

        val unknown = rest.getForEntity("/v1/mandates/confirmation?token=unknown", ErrorResponse::class.java)
        assertEquals(HttpStatus.NOT_FOUND, unknown.statusCode)
        assertEquals(ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND, unknown.body?.error?.code)
    }

    @Test
    fun `a used link - 409, and no second assignment`() {
        val response = create(request)
        val token = tokenSentTo(request.email)
        assertEquals(
            HttpStatus.NO_CONTENT,
            rest.postForEntity("/v1/mandates/confirmation", ConfirmMandateRequest(token), Void::class.java).statusCode,
        )
        awaitAsyncTasks()
        val assignments = assignmentDao.findByMandateAndStatusIn(
            dao.findById(response.mandateId).get(),
            listOf(AssignmentStatus.PENDING),
        ).size

        val again = rest.postForEntity(
            "/v1/mandates/confirmation",
            ConfirmMandateRequest(token),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.CONFLICT, again.statusCode)
        assertEquals(ErrorCode.MANDATE_ALREADY_CONFIRMED, again.body?.error?.code)
        assertEquals(
            assignments,
            assignmentDao.findByMandateAndStatusIn(
                dao.findById(response.mandateId).get(),
                listOf(AssignmentStatus.PENDING),
            ).size,
        )
    }

    @Test
    fun `an expired link - 409 MANDATE_CONFIRMATION_EXPIRED`() {
        val response = create(request)
        val token = tokenSentTo(request.email)
        val mandate = dao.findById(response.mandateId).get()
        dao.save(mandate.copy(confirmationExpiresAt = Date(0)))

        val expired = rest.postForEntity(
            "/v1/mandates/confirmation",
            ConfirmMandateRequest(token),
            ErrorResponse::class.java,
        )

        assertEquals(HttpStatus.CONFLICT, expired.statusCode)
        assertEquals(ErrorCode.MANDATE_CONFIRMATION_EXPIRED, expired.body?.error?.code)
        assertEquals(MandateStatus.PENDING_CONFIRMATION, dao.findById(response.mandateId).get().status)
    }

    @Test
    fun `unknown tokens - 404 on both routes`() {
        val get = rest.getForEntity(
            "/v1/mandates/confirmation?token=unknown",
            ErrorResponse::class.java,
        )
        assertEquals(HttpStatus.NOT_FOUND, get.statusCode)
        assertEquals(ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND, get.body?.error?.code)

        val post = rest.postForEntity(
            "/v1/mandates/confirmation",
            ConfirmMandateRequest("unknown"),
            ErrorResponse::class.java,
        )
        assertEquals(HttpStatus.NOT_FOUND, post.statusCode)
        assertEquals(ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND, post.body?.error?.code)
    }

    @Test
    fun `a token from another tenant - 404`() {
        create(request)
        val token = tokenSentTo(request.email)

        anonymousUser = true
        overrideTenantId = 2L
        try {
            val response = rest.getForEntity(
                "/v1/mandates/confirmation?token=$token",
                ErrorResponse::class.java,
            )
            assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
            assertEquals(ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND, response.body?.error?.code)
        } finally {
            anonymousUser = false
            overrideTenantId = null
        }
    }

    @Test
    fun `a signed-in owner of the address is dispatched directly`() {
        val response = create(request.copy(email = "Ray.Sponsible@gmail.com"))
        awaitAsyncTasks()

        assertEquals(false, response.confirmationRequired)
        assertEquals("ra•••@gmail.com", response.maskedEmail)
        val mandate = dao.findById(response.mandateId).get()
        assertEquals(MandateStatus.PENDING_ASSIGNMENT, mandate.status)
        assertEquals(1, assignmentDao.findByMandateAndStatusIn(mandate, listOf(AssignmentStatus.PENDING)).size)
        assertFalse(smtp.receivedMessages.any { bodyOf(it).contains("/confirm-mandate?token=") })
    }

    @Test
    fun `AC3 - an already-confirmed address is dispatched directly, without a confirmation e-mail`() {
        confirmedEmailService.confirm("otp.confirmed@gmail.com")

        val response = create(request.copy(email = "otp.confirmed@gmail.com"))
        awaitAsyncTasks()

        assertEquals(false, response.confirmationRequired)
        val mandate = dao.findById(response.mandateId).get()
        assertEquals(MandateStatus.PENDING_ASSIGNMENT, mandate.status)
        assertEquals(1, assignmentDao.findByMandateAndStatusIn(mandate, listOf(AssignmentStatus.PENDING)).size)
        assertFalse(
            smtp.receivedMessages.any { bodyOf(it).contains("/confirm-mandate?token=") },
            "no confirmation e-mail for an OTP-confirmed address",
        )
    }

    private fun create(request: CreateMandateRequest): CreateMandateResponse {
        val response = rest.postForEntity("/v1/mandates", request, CreateMandateResponse::class.java)
        assertEquals(HttpStatus.OK, response.statusCode)
        return response.body!!
    }

    private fun tokenSentTo(email: String): String =
        Regex("""token=([A-Za-z0-9_-]+)""").find(bodyOf(confirmationMessage(email)))!!.groupValues[1]

    private fun confirmationMessage(email: String): jakarta.mail.internet.MimeMessage {
        assertTrue(smtp.waitForIncomingEmail(5000, 1), "no confirmation e-mail received")
        return smtp.receivedMessages.single { message ->
            message.allRecipients.any { it.toString().contains(email, ignoreCase = true) }
        }
    }

    private fun bodyOf(message: jakarta.mail.internet.MimeMessage): String = message.content.toString()
}
