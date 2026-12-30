package com.wutsi.ndopify.platform.mail

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.sun.net.httpserver.HttpServer
import org.springframework.mail.MailSendException
import org.springframework.mail.javamail.JavaMailSender
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MailpitSenderTest {
    private lateinit var server: HttpServer

    private val method = AtomicReference<String>()
    private val path = AtomicReference<String>()
    private val authorization = AtomicReference<String>()
    private val contentType = AtomicReference<String>()
    private val body = AtomicReference<String>()
    private val attempts = AtomicInteger()
    private val status = AtomicInteger(200)
    private val responseBody = AtomicReference("""{"ID":"1"}""")

    private val mapper = jacksonObjectMapper()

    @BeforeTest
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            method.set(exchange.requestMethod)
            path.set(exchange.requestURI.path)
            authorization.set(exchange.requestHeaders.getFirst("Authorization"))
            contentType.set(exchange.requestHeaders.getFirst("Content-Type"))
            body.set(exchange.requestBody.readBytes().toString(Charsets.UTF_8))
            attempts.incrementAndGet()
            val bytes = responseBody.get().toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(status.get(), bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @AfterTest
    fun tearDown() {
        server.stop(0)
    }

    private fun sender(url: String = "http://127.0.0.1:${server.address.port}/") =
        MailpitSender(url, "mailpit-user", "mailpit-secret", "qa.invalid")

    private fun message(
        sender: Receipient? = Receipient(email = "no-reply@tenant1.com", displayName = "Tenant1"),
        recipient: Receipient = Receipient(email = "qa-1@qa.invalid", displayName = "QA One"),
        subject: String = "Hello",
        body: String = "<p>Yo man</p>",
        language: String? = "fr",
        attachments: List<EmailAttachment> = emptyList(),
        calendar: EmailCalendar? = null,
    ) = Email(
        sender = sender,
        recipient = recipient,
        subject = subject,
        body = body,
        language = language,
        mimeType = "text/html",
        attachments = attachments,
        calendar = calendar,
    )

    @Test
    fun `AC2 - the sender display name, recipient, subject, language header and HTML body reach Mailpit`() {
        sender().send(message(), "no-reply@wutsi.com")

        assertEquals("POST", method.get())
        assertEquals("/api/v1/send", path.get())
        assertEquals(
            "Basic " + Base64.getEncoder().encodeToString("mailpit-user:mailpit-secret".toByteArray()),
            authorization.get(),
        )
        assertEquals("application/json", contentType.get())
        val json = mapper.readTree(body.get())
        assertEquals("no-reply@tenant1.com", json.path("From").path("Email").asText())
        assertEquals("Tenant1", json.path("From").path("Name").asText())
        assertEquals("qa-1@qa.invalid", json.path("To")[0].path("Email").asText())
        assertEquals("QA One", json.path("To")[0].path("Name").asText())
        assertEquals("Hello", json.path("Subject").asText())
        assertEquals("<p>Yo man</p>", json.path("HTML").asText())
        assertEquals("fr", json.path("Headers").path("Content-Language").asText())
        assertFalse(json.has("ReplyTo"))
        assertFalse(json.has("Text"))
    }

    @Test
    fun `AC2 - a blank sender address falls back to the configured from address and nameless addresses are omitted`() {
        sender().send(
            message(
                sender = Receipient(email = "", displayName = ""),
                recipient = Receipient(email = "qa-1@qa.invalid", displayName = ""),
            ),
            "no-reply@wutsi.com",
        )

        val json = mapper.readTree(body.get())
        assertEquals("no-reply@wutsi.com", json.path("From").path("Email").asText())
        assertFalse(json.path("From").has("Name"))
        assertEquals("qa-1@qa.invalid", json.path("To")[0].path("Email").asText())
        assertFalse(json.path("To")[0].has("Name"))
    }

    @Test
    fun `AC2 - a message with no sender uses the configured from address`() {
        sender().send(
            message(sender = null, recipient = Receipient(email = "qa-1@qa.invalid")),
            "no-reply@wutsi.com",
        )

        val json = mapper.readTree(body.get())
        assertEquals("no-reply@wutsi.com", json.path("From").path("Email").asText())
        assertFalse(json.path("From").has("Name"))
    }

    @Test
    fun `AC2 - a sender without display name and a message without language omit their keys`() {
        sender().send(
            message(
                sender = Receipient(email = "no-reply@tenant1.com"),
                recipient = Receipient(email = "qa-1@qa.invalid"),
                language = null,
            ),
            "no-reply@wutsi.com",
        )

        val json = mapper.readTree(body.get())
        assertFalse(json.path("From").has("Name"))
        assertFalse(json.has("Headers"))
        assertFalse(json.has("Attachments"))
    }

    @Test
    fun `AC2 - a display name cannot inject a Mailpit address key`() {
        sender().send(
            message(
                sender = Receipient(
                    email = "no-reply@tenant1.com",
                    displayName = "Tenant1\r\nBcc: evil@example.com",
                ),
            ),
            "no-reply@wutsi.com",
        )

        val json = mapper.readTree(body.get())
        val name = json.path("From").path("Name").asText()
        assertFalse(name.contains('\r'))
        assertFalse(name.contains('\n'))
    }

    @Test
    fun `AC2 - attachments keep their name, content type and bytes`() {
        val content = "Hello world".toByteArray()

        sender().send(
            message(
                attachments = listOf(
                    EmailAttachment(name = "contrat-1.pdf", content = content, contentType = "application/pdf"),
                ),
            ),
            "no-reply@wutsi.com",
        )

        val json = mapper.readTree(body.get())
        val attachment = json.path("Attachments")[0]
        assertEquals("contrat-1.pdf", attachment.path("Filename").asText())
        assertEquals("application/pdf", attachment.path("ContentType").asText())
        assertContentEquals(content, Base64.getDecoder().decode(attachment.path("Content").asText()))
    }

    @Test
    fun `AC2 - a visit e-mail's calendar part is omitted and its HTML body and attachments are sent`() {
        val calendar = EmailCalendar(
            content = "BEGIN:VCALENDAR\r\nMETHOD:REQUEST\r\nEND:VCALENDAR\r\n".toByteArray(Charsets.UTF_8),
            method = "REQUEST",
        )
        val attachment = EmailAttachment(
            name = "contrat-1.pdf",
            content = "Hello".toByteArray(Charsets.UTF_8),
            contentType = "application/pdf",
        )

        sender().send(
            message(
                subject = "Visite",
                body = "<p>Visite</p>",
                attachments = listOf(attachment),
                calendar = calendar,
            ),
            "no-reply@wutsi.com",
        )

        val raw = body.get()
        assertFalse(raw.contains("VCALENDAR"))
        assertFalse(raw.contains("METHOD:REQUEST"))
        val json = mapper.readTree(raw)
        assertEquals("<p>Visite</p>", json.path("HTML").asText())
        assertEquals("contrat-1.pdf", json.path("Attachments")[0].path("Filename").asText())
    }

    @Test
    fun `AC1 - handles matches the QA domain case-insensitively by the address domain part only`() {
        val mailpit = sender()

        assertTrue(mailpit.handles(Receipient(email = "qa-1@qa.invalid")))
        assertTrue(mailpit.handles(Receipient(email = "qa-1@QA.INVALID")))
        assertFalse(mailpit.handles(Receipient(email = "qa-1@sub.qa.invalid")))
        assertFalse(mailpit.handles(Receipient(email = "qa-1@qa.invalid.com")))
        assertFalse(mailpit.handles(Receipient(email = "qa-1@other.invalid")))
        assertFalse(mailpit.handles(Receipient(email = "qa-1")))
    }

    @Test
    fun `AC5 - a Mailpit error answer throws MailSendException once, with no retry or SMTP fallback`() {
        status.set(500)
        responseBody.set("boom")
        val mail = mock<JavaMailSender>()
        val service = MailService(mail, "no-reply@wutsi.com", sender())

        val exception = assertFailsWith<MailSendException> {
            service.send(
                message(
                    sender = Receipient(email = "no-reply@tenant1.com"),
                    recipient = Receipient(email = "qa-1@qa.invalid"),
                ),
            )
        }

        assertEquals(1, attempts.get())
        assertTrue(exception.message.orEmpty().contains("500"))
        assertFalse(exception.message.orEmpty().contains("mailpit-secret"))
        verify(mail, never()).createMimeMessage()
    }

    @Test
    fun `AC5 - an unreachable Mailpit throws MailSendException without leaking its credentials`() {
        val port = ServerSocket(0).use { it.localPort }

        val exception = assertFailsWith<MailSendException> {
            sender("http://127.0.0.1:$port/").send(
                message(recipient = Receipient(email = "qa-1@qa.invalid")),
                "no-reply@wutsi.com",
            )
        }

        val messages = generateSequence<Throwable>(exception) { it.cause }
            .mapNotNull { it.message }
            .joinToString("\n")
        assertFalse(messages.contains("mailpit-secret"))
        assertFalse(messages.contains("mailpit-user"))
    }

    @Test
    fun `AC5 - an interrupted Mailpit call restores the interrupt flag and throws MailSendException`() {
        val client = mock<HttpClient>()
        doThrow(InterruptedException("interrupted")).whenever(client).send(
            any<HttpRequest>(),
            any<HttpResponse.BodyHandler<String>>(),
        )
        val mailpit = MailpitSender(
            "http://127.0.0.1:1/",
            "mailpit-user",
            "mailpit-secret",
            "qa.invalid",
            client,
        )

        assertFailsWith<MailSendException> {
            mailpit.send(
                message(recipient = Receipient(email = "qa-1@qa.invalid")),
                "no-reply@wutsi.com",
            )
        }

        assertTrue(Thread.interrupted())
    }

    @Test
    fun `AC4 - MailpitSender refuses a blank url, user, password or qa domain naming the setting`() {
        val cases: List<Pair<String, () -> MailpitSender>> = listOf(
            "ndopify.mail.mailpit.qa-domain" to {
                MailpitSender("http://127.0.0.1:8025/", "mailpit-user", "mailpit-secret", "")
            },
            "ndopify.mail.mailpit.url" to {
                MailpitSender("", "mailpit-user", "mailpit-secret", "qa.invalid")
            },
            "ndopify.mail.mailpit.user" to {
                MailpitSender("http://127.0.0.1:8025/", "", "mailpit-secret", "qa.invalid")
            },
            "ndopify.mail.mailpit.password" to {
                MailpitSender("http://127.0.0.1:8025/", "mailpit-user", "", "qa.invalid")
            },
        )

        cases.forEach { (key, build) ->
            val message = assertFailsWith<IllegalArgumentException> { build() }.message.orEmpty()
            assertTrue(message.contains(key), "$key not in: $message")
        }
    }
}
