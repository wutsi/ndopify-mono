package com.wutsi.ndopify.platform.mail

import com.icegreen.greenmail.util.GreenMail
import com.icegreen.greenmail.util.ServerSetup
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.sun.net.httpserver.HttpServer
import jakarta.mail.Message.RecipientType
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.mail.javamail.JavaMailSenderImpl
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MailServiceRoutingTest {
    private lateinit var smtp: GreenMail
    private lateinit var server: HttpServer
    private val requests = AtomicInteger()

    private val message = Email(
        sender = Receipient(email = "no-reply@tenant1.com", displayName = "Tenant1"),
        recipient = Receipient(email = "qa-1@qa.invalid", displayName = "QA One"),
        subject = "Hello",
        body = "<p>Yo man</p>",
        language = "fr",
        mimeType = "text/html",
    )

    @BeforeTest
    fun setUp() {
        smtp = GreenMail(ServerSetup(0, "127.0.0.1", ServerSetup.PROTOCOL_SMTP))
        smtp.start()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requests.incrementAndGet()
            exchange.requestBody.readBytes()
            val bytes = """{"ID":"1"}""".toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @AfterTest
    fun tearDown() {
        server.stop(0)
        if (smtp.isRunning) {
            smtp.stop()
        }
    }

    private fun smtpSender() = JavaMailSenderImpl().apply {
        host = "127.0.0.1"
        port = smtp.smtp.port
        defaultEncoding = "UTF-8"
    }

    private fun mailpit() = MailpitSender(
        "http://127.0.0.1:${server.address.port}/",
        "mailpit-user",
        "mailpit-secret",
        "qa.invalid",
    )

    @Test
    fun `AC1 - MailService routes a QA-domain recipient to Mailpit and never touches SMTP`() {
        val mail = mock<JavaMailSender>()

        MailService(mail, "no-reply@wutsi.com", mailpit()).send(message)

        assertEquals(1, requests.get())
        assertTrue(smtp.receivedMessages.isEmpty())
        verify(mail, never()).createMimeMessage()
    }

    @Test
    fun `AC1 - MailService routes a recipient at another domain over SMTP when Mailpit is configured`() {
        val service = MailService(smtpSender(), "no-reply@wutsi.com", mailpit())

        service.send(message.copy(recipient = Receipient(email = "ray.sponsible@gmail.com", displayName = "Ray")))

        assertEquals(0, requests.get())
        val messages = smtp.receivedMessages
        assertEquals(1, messages.size)
        assertEquals(
            "Ray <ray.sponsible@gmail.com>",
            messages[0].getRecipients(RecipientType.TO)[0].toString(),
        )
    }

    @Test
    fun `AC3 - MailService without a MailpitSender sends every recipient over SMTP`() {
        val service = MailService(smtpSender(), "no-reply@wutsi.com")

        service.send(message)

        assertEquals(0, requests.get())
        assertEquals(1, smtp.receivedMessages.size)
    }

    @Test
    fun `AC5 - a non-QA recipient still takes SMTP when Mailpit is configured`() {
        val service = MailService(smtpSender(), "no-reply@wutsi.com", mailpit())

        service.send(message.copy(recipient = Receipient(email = "customer@example.com")))

        assertEquals(0, requests.get())
        assertEquals(1, smtp.receivedMessages.size)
    }
}
