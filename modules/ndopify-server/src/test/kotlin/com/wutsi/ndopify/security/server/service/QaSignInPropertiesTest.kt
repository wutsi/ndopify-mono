package com.wutsi.ndopify.security.server.service

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Configuration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QaSignInPropertiesTest {
    private val runner = ApplicationContextRunner()
        .withUserConfiguration(QaSignInConfiguration::class.java)

    @Configuration
    @EnableConfigurationProperties(QaSignInProperties::class)
    class QaSignInConfiguration

    @Test
    fun `the defaults are disabled with a blank secret and domain`() {
        runner.run { context ->
            assertNull(context.startupFailure)
            val properties = context.getBean(QaSignInProperties::class.java)
            assertFalse(properties.enabled)
            assertEquals("", properties.secret)
            assertEquals("", properties.emailDomain)
        }
    }

    @Test
    fun `AC5 - enabled without a secret fails the startup naming the setting`() {
        runner.withPropertyValues(
            "ndopify.qa.sign-in.enabled=true",
            "ndopify.qa.sign-in.email-domain=qa.invalid",
        ).run { context ->
            val failure = requireNotNull(context.startupFailure) { "the context started without a secret" }
            assertTrue(
                failureMessages(failure).contains("ndopify.qa.sign-in.secret"),
                failureMessages(failure),
            )
        }
    }

    @Test
    fun `AC5 - enabled without an e-mail domain fails the startup naming the setting`() {
        runner.withPropertyValues(
            "ndopify.qa.sign-in.enabled=true",
            "ndopify.qa.sign-in.secret=qa-secret",
        ).run { context ->
            val failure = requireNotNull(context.startupFailure) { "the context started without a domain" }
            assertTrue(
                failureMessages(failure).contains("ndopify.qa.sign-in.email-domain"),
                failureMessages(failure),
            )
        }
    }

    @Test
    fun `enabled with a secret and an e-mail domain is valid`() {
        runner.withPropertyValues(
            "ndopify.qa.sign-in.enabled=true",
            "ndopify.qa.sign-in.secret=qa-secret",
            "ndopify.qa.sign-in.email-domain=qa.invalid",
        ).run { context ->
            assertNull(context.startupFailure)
            val properties = context.getBean(QaSignInProperties::class.java)
            assertTrue(properties.enabled)
            assertEquals("qa-secret", properties.secret)
            assertEquals("qa.invalid", properties.emailDomain)
        }
    }

    private fun failureMessages(failure: Throwable): String =
        generateSequence(failure) { it.cause }.mapNotNull { it.message }.joinToString("\n")
}
