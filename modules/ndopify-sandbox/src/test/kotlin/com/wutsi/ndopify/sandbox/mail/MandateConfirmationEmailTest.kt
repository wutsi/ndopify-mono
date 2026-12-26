package com.wutsi.ndopify.sandbox.mail

import com.icegreen.greenmail.util.GreenMail
import com.icegreen.greenmail.util.ServerSetup
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.ConfirmMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateResponse
import com.wutsi.ndopify.mandate.dto.GetMandateConfirmationResponse
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import com.wutsi.ndopify.mandate.dto.MandateConfirmationState
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.sandbox.SandboxTest
import com.wutsi.ndopify.sandbox.config.InboxConfiguration
import jakarta.mail.Message.RecipientType
import org.junit.jupiter.api.AfterAll
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.web.util.HtmlUtils
import java.io.File
import java.util.Base64
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The mandate confirmation e-mail, from the public form to the answer of its link. */
class MandateConfirmationEmailTest : SandboxTest() {
    companion object {
        private val INBOX = GreenMail(ServerSetup(0, "127.0.0.1", ServerSetup.PROTOCOL_SMTP)).apply { start() }
        private val LINK = Regex("http://localhost:8082/confirm-mandate\\?token=[^\"<\\s]+")

        @JvmStatic
        @DynamicPropertySource
        fun inbox(registry: DynamicPropertyRegistry) {
            registry.add("ndopify.sandbox.inbox.smtp-port") { INBOX.smtp.port }
        }

        @JvmStatic
        @AfterAll
        fun stop() {
            INBOX.stop()
        }
    }

    @BeforeTest
    fun setUp() {
        INBOX.purgeEmailFromAllMailboxes()
    }

    @Test
    fun `AC1 - a submitted request puts one confirmation e-mail in the inbox`() {
        submit(ConfirmationRequests.SEARCH)

        val message = INBOX.receivedMessages.single()
        assertEquals("visiteur@demo.invalid", address(message.getRecipients(RecipientType.TO).single()).address)
        assertEquals("Visiteur (démo)", address(message.getRecipients(RecipientType.TO).single()).personal)
        assertEquals("<no-reply@demo.invalid>", message.getHeader("Return-Path").single())
        assertEquals("Confirmez votre adresse e-mail — Ndopify (démo) · mandat 3999", message.subject)

        val body = body()
        assertTrue("Confirmer mon adresse e-mail" in body)
        assertTrue("72 heures" in body)
        assertEquals(1, LINK.findAll(body).map { it.value }.toSet().size, body)
    }

    @Test
    fun `AC1 - an offered property and a listing's contact form send it too`() {
        submit(ConfirmationRequests.SEARCH.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE))
        submit(ConfirmationRequests.SEARCH.copy(originListingId = 5101L))

        assertEquals(2, INBOX.receivedMessages.size)
    }

    @Test
    fun `AC2 - the link's request is still to confirm, before and after each click`() {
        submit(ConfirmationRequests.SEARCH)
        val token = token()

        repeat(2) {
            assertEquals(
                MandateConfirmation(
                    mandateId = 3999,
                    state = MandateConfirmationState.READY,
                    mandateType = MandateType.SEARCH,
                    listingType = ListingType.RENTAL,
                    cityName = "Douala",
                    neighborhoodName = "Bonanjo",
                    price = Money(250_000, "XAF", PeriodicityType.MONTHLY),
                    maskedEmail = "vi•••@demo.invalid",
                    ttlHours = 72,
                ),
                read(token),
            )
            assertEquals(204, confirm(token, Void::class.java).statusCode.value())
        }
    }

    @Test
    fun `AC2 - a request without a neighbourhood has a link too`() {
        submit(ConfirmationRequests.SEARCH.copy(neighbourhoodIds = emptyList()))

        assertNull(read(token()).neighborhoodName)
    }

    @Test
    fun `AC2 - an address holding the token's separator is kept whole`() {
        val token = ConfirmationToken.issue(ConfirmationRequests.SEARCH, "a|•••@demo.invalid")

        assertEquals("a|•••@demo.invalid", ConfirmationToken.read(token)?.maskedEmail)
    }

    @Test
    fun `AC3 - a token the sandbox did not issue is not found`() {
        val foreign = listOf(
            "",
            "***",
            encode("SEARCH|RENTAL"),
            encode("AUCUN|RENTAL|2232593||250000|XAF|MONTHLY|vi•••@demo.invalid"),
            encode("SEARCH|RENTAL|2232593||three|XAF|MONTHLY|vi•••@demo.invalid"),
        )

        foreign.forEach { token ->
            val lookup = get("/v1/mandates/confirmation?token=$token", null, ErrorResponse::class.java)
            val confirmation = confirm(token, ErrorResponse::class.java)
            listOf(lookup, confirmation).forEach { response ->
                assertEquals(404, response.statusCode.value(), token)
                assertEquals(ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND, response.body?.error?.code, token)
            }
        }
    }

    @Test
    fun `AC4 - the sandbox sends to the loopback interface only`() {
        assertEquals("127.0.0.1", InboxConfiguration.HOST)

        val senders = File("src/main/kotlin").walkTopDown()
            .filter { it.isFile && "JavaMailSenderImpl" in it.readText() }
            .map { it.name }
            .toList()
        assertEquals(listOf("InboxConfiguration.kt"), senders)
    }

    @Test
    fun `AC5 - an address no e-mail can be sent to never fails the form`() {
        listOf("", "pas une adresse", "a@b@c").forEach { submit(ConfirmationRequests.SEARCH.copy(email = it)) }
    }

    private fun submit(request: CreateMandateRequest) {
        assertEquals(200, post("/v1/mandates", null, request, CreateMandateResponse::class.java).statusCode.value())
    }

    private fun read(token: String): MandateConfirmation {
        val response = get("/v1/mandates/confirmation?token=$token", null, GetMandateConfirmationResponse::class.java)
        assertEquals(200, response.statusCode.value())
        return response.body!!.confirmation
    }

    private fun <T : Any> confirm(token: String, type: Class<T>) =
        post("/v1/mandates/confirmation", null, ConfirmMandateRequest(token), type)

    // Unescaped first: Mustache writes the link's `=` as `&#61;`
    private fun body(): String = HtmlUtils.htmlUnescape(INBOX.receivedMessages.single().content.toString())

    private fun token(): String = LINK.find(body())!!.value.substringAfter("token=")

    private fun encode(fields: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(fields.toByteArray())

    private fun address(address: jakarta.mail.Address) = address as jakarta.mail.internet.InternetAddress
}
