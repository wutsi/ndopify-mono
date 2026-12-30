package com.wutsi.ndopify.config.platform

import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.sun.net.httpserver.HttpServer
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.mail.javamail.JavaMailSender
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.services.sesv2.SesV2Client
import java.net.InetSocketAddress
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicReference
import java.util.function.Supplier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MailConfigurationTest {
    private val clock = Clock.fixed(Instant.ofEpochMilli(1_700_000_000_000L), ZoneOffset.UTC)
    private val mail = mock<JavaMailSender>()

    private val runner = ApplicationContextRunner()
        .withUserConfiguration(MailConfiguration::class.java)
        .withBean(JavaMailSender::class.java, Supplier { mail })
        .withBean(Clock::class.java, Supplier { clock })
        .withPropertyValues(
            "ndopify.mail.verification.ses.region=us-east-1",
            "ndopify.mail.verification.ses.access-key=",
            "ndopify.mail.verification.ses.secret-key=",
            "ndopify.mail.verification.timeout-seconds=2",
            "ndopify.mail.verification.health.up-ttl-minutes=1",
            "ndopify.mail.verification.health.down-ttl-seconds=15",
        )

    @Test
    fun `the SES client uses the configured static credentials`() {
        val client = configuration("AKIATEST", "secret").sesV2Client()

        assertEquals("AKIATEST", client.credentials().resolveCredentials().accessKeyId())
    }

    @Test
    fun `without both values the SES client keeps the SDK default chain`() {
        assertFalse(configuration("", "").sesV2Client().credentials() is StaticCredentialsProvider)
    }

    @Test
    fun `a half-configured pair keeps the SDK default chain`() {
        assertFalse(configuration("AKIATEST", "").sesV2Client().credentials() is StaticCredentialsProvider)
        assertFalse(configuration("", "secret").sesV2Client().credentials() is StaticCredentialsProvider)
    }

    @Test
    fun `AC3 - smtp is the default and starts without any Mailpit setting`() {
        runner.run { context ->
            assertNull(context.startupFailure)
            assertNotNull(context.getBean(MailService::class.java))
        }
    }

    @Test
    fun `AC1 - the enabled Mailpit routing posts a QA-domain message to Mailpit and never builds an SMTP message`() {
        val body = AtomicReference<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/send") { exchange ->
            body.set(exchange.requestBody.readBytes().toString(Charsets.UTF_8))
            val bytes = """{"ID":"1"}""".toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            runner.withPropertyValues(
                "ndopify.mail.mailpit.enabled=true",
                "ndopify.mail.mailpit.qa-domain=qa.invalid",
                "ndopify.mail.mailpit.url=http://127.0.0.1:${server.address.port}/",
                "ndopify.mail.mailpit.user=mailpit-user",
                "ndopify.mail.mailpit.password=mailpit-secret",
            ).run { context ->
                assertNull(context.startupFailure)
                context.getBean(MailService::class.java).send(
                    Email(
                        sender = Receipient(email = "no-reply@tenant1.com", displayName = "Tenant1"),
                        recipient = Receipient(email = "qa-1@qa.invalid"),
                        subject = "Hello",
                        body = "<p>Yo man</p>",
                    ),
                )
            }
            assertTrue(body.get().contains("\"Subject\":\"Hello\""), body.get())
            assertTrue(body.get().contains("\"HTML\":\"<p>Yo man</p>\""), body.get())
            verify(mail, never()).createMimeMessage()
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `AC4 - the enabled Mailpit routing fails the startup when its url, user, password or QA domain is missing`() {
        val full = mapOf(
            "ndopify.mail.mailpit.enabled" to "true",
            "ndopify.mail.mailpit.qa-domain" to "qa.invalid",
            "ndopify.mail.mailpit.url" to "http://127.0.0.1:8025/",
            "ndopify.mail.mailpit.user" to "mailpit-user",
            "ndopify.mail.mailpit.password" to "mailpit-secret",
        )
        val keys = listOf(
            "ndopify.mail.mailpit.qa-domain",
            "ndopify.mail.mailpit.url",
            "ndopify.mail.mailpit.user",
            "ndopify.mail.mailpit.password",
        )

        keys.forEach { missing ->
            val properties = full.filterKeys { it != missing }
                .map { (key, value) -> "$key=$value" }
                .toTypedArray()
            runner.withPropertyValues(*properties).run { context ->
                val failure = requireNotNull(context.startupFailure) { "the context started without $missing" }
                assertTrue(
                    failureMessages(failure).contains(missing),
                    "$missing not in ${failureMessages(failure)}",
                )
            }
        }
    }

    @Test
    fun `AC4 - a non-boolean Mailpit routing switch fails the startup`() {
        runner.withPropertyValues("ndopify.mail.mailpit.enabled=maybe").run { context ->
            assertNotNull(context.startupFailure)
        }
    }

    private fun configuration(accessKey: String, secretKey: String) =
        MailConfiguration(
            mock<JavaMailSender>(),
            "us-east-1",
            accessKey,
            secretKey,
            2,
            1,
            15,
            clock,
            MailpitProperties(),
        )

    private fun failureMessages(failure: Throwable): String =
        generateSequence(failure) { it.cause }.mapNotNull { it.message }.joinToString("\n")

    @Suppress("UNCHECKED_CAST")
    private fun SesV2Client.credentials() =
        serviceClientConfiguration().credentialsProvider() as AwsCredentialsProvider
}
