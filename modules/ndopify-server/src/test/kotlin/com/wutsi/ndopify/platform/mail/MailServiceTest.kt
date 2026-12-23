package com.wutsi.ndopify.platform.mail

import com.icegreen.greenmail.util.GreenMail
import com.icegreen.greenmail.util.ServerSetup
import jakarta.mail.Message.RecipientType
import jakarta.mail.Multipart
import jakarta.mail.Part
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.mail.MailSendException
import org.springframework.test.context.ActiveProfiles
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("qa")
class MailServiceTest {
    @Value("\${spring.mail.username}")
    private lateinit var username: String

    @Value("\${spring.mail.password}")
    private lateinit var password: String

    @Value("\${spring.mail.properties.mail.smtp.port}")
    private var smtpPort: Int = 0

    private lateinit var smtp: GreenMail

    @Autowired
    private lateinit var service: MailService

    private val message = Email(
        sender = Receipient(email = "no-reply@tenant1.com", displayName = "Tenant1"),
        recipient = Receipient(email = "ray.sponsible@gmail.com", displayName = "Ray Sponsible"),
        subject = "Hello",
        body = "Yo man",
        language = "en",
        mimeType = "text/html",
    )

    @BeforeTest
    fun setUp() {
        smtp = GreenMail(ServerSetup(smtpPort, "127.0.0.1", ServerSetup.PROTOCOL_SMTP))
        smtp.setUser(username, password)
        try {
            smtp.start()
        } catch (e: IllegalStateException) {
            throw IllegalStateException("Could not bind GreenMail SMTP on 127.0.0.1:$smtpPort", e)
        }
    }

    @AfterTest
    fun tearDown() {
        if (smtp.isRunning) {
            smtp.stop()
        }
    }

    @Test
    fun send() {
        service.send(message)

        val messages = smtp.receivedMessages
        assertTrue(messages.isNotEmpty())
        assertEquals(message.subject, messages[0].subject)
        assertEquals(message.body, messages[0].content.toString())
        assertEquals(1, messages[0].getRecipients(RecipientType.TO).size)
        assertEquals(
            "${message.recipient.displayName} <${message.recipient.email}>",
            messages[0].getRecipients(RecipientType.TO)[0].toString()
        )
        assertEquals(
            "${message.sender?.displayName} <${message.sender?.email}>",
            messages[0].from[0].toString(),
        )

        val headers = messages[0].allHeaders
            .toList()
            .associate { header -> header.name to header.value }
        assertEquals(message.language, headers["Content-Language"])
        assertEquals(true, headers["Content-Type"]?.startsWith(message.mimeType))
        assertEquals(null, headers["Reply-To"], "a customer reply must not reach the agent")
    }

    @Test
    fun `sender without address uses the configured from`() {
        service.send(message.copy(sender = message.sender?.copy(email = "")))

        val messages = smtp.receivedMessages
        assertEquals("Tenant1 <no-reply@wutsi.com>", messages[0].from[0].toString())
    }

    @Test
    fun `sender without displayName`() {
        service.send(message.copy(sender = message.sender?.copy(displayName = null)))

        val messages = smtp.receivedMessages
        assertEquals("no-reply@tenant1.com", messages[0].from[0].toString())
    }

    @Test
    fun `display name cannot inject a header`() {
        val address = Receipient(
            email = "no-reply@tenant1.com",
            displayName = "Tenant1\r\nBcc: evil@example.com",
        ).toInternetAddress()

        assertFalse(address.personal.contains("\r"))
        assertFalse(address.personal.contains("\n"))
    }

    @Test
    fun `recipient without displayName`() {
        service.send(
            message.copy(recipient = message.recipient.copy(displayName = null))
        )

        val messages = smtp.receivedMessages
        assertEquals(
            message.recipient.email,
            messages[0].getRecipients(RecipientType.TO)[0].toString()
        )
    }

    @Test
    fun `send without language`() {
        service.send(message.copy(language = null))

        val messages = smtp.receivedMessages
        assertTrue(messages.isNotEmpty())
        val headers = messages[0].allHeaders
            .toList()
            .associate { header -> header.name to header.value }
        assertEquals(null, headers["Content-Language"])
    }

    @Test
    fun `send with attachment`() {
        val content = "Hello world".toByteArray()

        service.send(
            message.copy(
                attachments = listOf(
                    EmailAttachment(name = "contrat-1.pdf", content = content, contentType = "application/pdf"),
                ),
            ),
        )

        val messages = smtp.receivedMessages
        assertTrue(messages.isNotEmpty())
        val multipart = messages[0].content as Multipart
        val attachment = (0 until multipart.count)
            .map { i -> multipart.getBodyPart(i) }
            .single { part -> part.disposition == Part.ATTACHMENT }
        assertEquals("contrat-1.pdf", attachment.fileName)
        assertEquals("application/pdf", attachment.contentType.substringBefore(";"))
        assertContentEquals(content, attachment.inputStream.readBytes())
    }

    @Test
    fun `AC3 - a sent e-mail carries no threading headers`() {
        service.send(message)

        val headers = smtp.receivedMessages[0].allHeaders.toList().associate { it.name to it.value }
        assertNull(headers["In-Reply-To"])
        assertNull(headers["References"])
        assertNull(headers["Thread-Topic"])
        assertTrue(headers["Message-ID"].orEmpty().startsWith("<"), "JavaMail generates the Message-ID")
        assertFalse(headers["Message-ID"].orEmpty().contains("mandate-"))
        assertFalse(headers["Message-ID"].orEmpty().contains("agent-"))
    }

    @Test
    fun `AC1 - a text-calendar attachment is sent as a text-calendar part with its bytes intact`() {
        val content = "BEGIN:VCALENDAR\r\nSUMMARY:Visite à Bastos\r\nEND:VCALENDAR\r\n".toByteArray(Charsets.UTF_8)
        val attachment = EmailAttachment(
            name = "visite-1.ics",
            content = content,
            contentType = "text/calendar; charset=UTF-8; method=PUBLISH",
        )

        service.send(message.copy(attachments = listOf(attachment)))

        val multipart = smtp.receivedMessages[0].content as Multipart
        val part = (0 until multipart.count)
            .map { i -> multipart.getBodyPart(i) }
            .single { p -> p.disposition == Part.ATTACHMENT }
        assertEquals("visite-1.ics", part.fileName)
        assertEquals("text/calendar", part.contentType.substringBefore(";").trim())
        assertTrue(part.contentType.contains("method=PUBLISH"), "method parameter survives: ${part.contentType}")
        assertTrue(part.contentType.contains("charset=UTF-8"), "charset parameter survives: ${part.contentType}")
        assertContentEquals(content, part.inputStream.readBytes())
    }

    @Test
    fun error() {
        // Stop
        smtp.stop()

        assertThrows<MailSendException> { service.send(message) }
    }

    @Test
    fun `AC4 - GreenMail binds the configured SMTP port`() {
        assertEquals(smtpPort, smtp.smtp.port)
    }
}
