package com.wutsi.ndopify.config.platform

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Configuration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MailpitPropertiesTest {
    private val runner = ApplicationContextRunner()
        .withUserConfiguration(MailpitConfiguration::class.java)

    @Configuration
    @EnableConfigurationProperties(MailpitProperties::class)
    class MailpitConfiguration

    @Test
    fun `the defaults are disabled with blank settings`() {
        runner.run { context ->
            assertNull(context.startupFailure)
            val properties = context.getBean(MailpitProperties::class.java)
            assertFalse(properties.enabled)
            assertEquals("", properties.qaDomain)
            assertEquals("", properties.url)
            assertEquals("", properties.user)
            assertEquals("", properties.password)
        }
    }

    @Test
    fun `AC4 - enabled without a QA domain fails the startup naming the setting`() {
        runner.withPropertyValues(
            "ndopify.mail.mailpit.enabled=true",
            "ndopify.mail.mailpit.url=http://127.0.0.1:8025/",
            "ndopify.mail.mailpit.user=mailpit-user",
            "ndopify.mail.mailpit.password=mailpit-secret",
        ).run { context ->
            val failure = requireNotNull(context.startupFailure) { "the context started without a QA domain" }
            assertTrue(
                failureMessages(failure).contains("ndopify.mail.mailpit.qa-domain"),
                failureMessages(failure),
            )
        }
    }

    @Test
    fun `AC4 - enabled without a Mailpit url fails the startup naming the setting`() {
        runner.withPropertyValues(
            "ndopify.mail.mailpit.enabled=true",
            "ndopify.mail.mailpit.qa-domain=qa.invalid",
            "ndopify.mail.mailpit.user=mailpit-user",
            "ndopify.mail.mailpit.password=mailpit-secret",
        ).run { context ->
            val failure = requireNotNull(context.startupFailure) { "the context started without a Mailpit url" }
            assertTrue(
                failureMessages(failure).contains("ndopify.mail.mailpit.url"),
                failureMessages(failure),
            )
        }
    }

    @Test
    fun `AC4 - enabled without a Mailpit user fails the startup naming the setting`() {
        runner.withPropertyValues(
            "ndopify.mail.mailpit.enabled=true",
            "ndopify.mail.mailpit.qa-domain=qa.invalid",
            "ndopify.mail.mailpit.url=http://127.0.0.1:8025/",
            "ndopify.mail.mailpit.password=mailpit-secret",
        ).run { context ->
            val failure = requireNotNull(context.startupFailure) { "the context started without a Mailpit user" }
            assertTrue(
                failureMessages(failure).contains("ndopify.mail.mailpit.user"),
                failureMessages(failure),
            )
        }
    }

    @Test
    fun `AC4 - enabled without a Mailpit password fails the startup naming the setting`() {
        runner.withPropertyValues(
            "ndopify.mail.mailpit.enabled=true",
            "ndopify.mail.mailpit.qa-domain=qa.invalid",
            "ndopify.mail.mailpit.url=http://127.0.0.1:8025/",
            "ndopify.mail.mailpit.user=mailpit-user",
        ).run { context ->
            val failure = requireNotNull(context.startupFailure) { "the context started without a Mailpit password" }
            assertTrue(
                failureMessages(failure).contains("ndopify.mail.mailpit.password"),
                failureMessages(failure),
            )
        }
    }

    @Test
    fun `AC3 - enabled with the QA domain and the three Mailpit values is valid`() {
        runner.withPropertyValues(
            "ndopify.mail.mailpit.enabled=true",
            "ndopify.mail.mailpit.qa-domain=qa.invalid",
            "ndopify.mail.mailpit.url=http://127.0.0.1:8025/",
            "ndopify.mail.mailpit.user=mailpit-user",
            "ndopify.mail.mailpit.password=mailpit-secret",
        ).run { context ->
            assertNull(context.startupFailure)
            val properties = context.getBean(MailpitProperties::class.java)
            assertTrue(properties.enabled)
            assertEquals("qa.invalid", properties.qaDomain)
            assertEquals("http://127.0.0.1:8025/", properties.url)
            assertEquals("mailpit-user", properties.user)
            assertEquals("mailpit-secret", properties.password)
        }
    }

    private fun failureMessages(failure: Throwable): String =
        generateSequence(failure) { it.cause }.mapNotNull { it.message }.joinToString("\n")
}
