package com.wutsi.ndopify.config

import org.springframework.boot.env.YamlPropertySourceLoader
import org.springframework.core.io.ClassPathResource
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The TEST-only QA-domain routing to Mailpit: off in the base configuration and absent from PROD and the test-suite
 * profile, enabled only by TEST, which reads the QA domain and the Mailpit values from the environment without a
 * default. The TEST deployment sets the Mailpit secrets and keeps the QA domain and its SMTP settings; both READMEs
 * document the feature.
 */
class MailpitConfigTest {
    private val loader = YamlPropertySourceLoader()

    private fun source(file: String) = loader.load(file, ClassPathResource(file)).single()

    private val workflow = File("../..", ".github/workflows/ndopify-server-main.yml").readText()

    @Test
    fun `AC3 - routing stays off by default and only the TEST profile enables it`() {
        val base = source("application.yml")
        assertEquals("false", base.getProperty("ndopify.mail.mailpit.enabled")?.toString())

        val prodSource = source("application-prod.yml").source as Map<*, *>
        assertTrue(
            prodSource.keys.none { it.toString().startsWith("ndopify.mail.mailpit") },
            "application-prod.yml overrides ndopify.mail.mailpit",
        )

        val qaSource = source("application-qa.yml").source as Map<*, *>
        assertTrue(
            qaSource.keys.none { it.toString().startsWith("ndopify.mail.mailpit") },
            "application-qa.yml overrides ndopify.mail.mailpit",
        )

        val test = source("application-test.yml")
        assertEquals("true", test.getProperty("ndopify.mail.mailpit.enabled")?.toString())
    }

    @Test
    fun `AC4 - the TEST profile reads the QA domain and the Mailpit url, user and password from the environment`() {
        val test = source("application-test.yml")
        assertEquals("\${QA_EMAIL_DOMAIN}", test.getProperty("ndopify.mail.mailpit.qa-domain"))
        assertEquals("\${MAILPIT_SERVER_URL}", test.getProperty("ndopify.mail.mailpit.url"))
        assertEquals("\${MAILPIT_USER}", test.getProperty("ndopify.mail.mailpit.user"))
        assertEquals("\${MAILPIT_PASSWORD}", test.getProperty("ndopify.mail.mailpit.password"))
    }

    @Test
    fun `AC4 - the TEST deploy sets the Mailpit secrets and keeps the QA domain`() {
        listOf("MAILPIT_SERVER_URL", "MAILPIT_USER", "MAILPIT_PASSWORD").forEach { name ->
            assertTrue(workflow.contains("$name: \${{secrets.$name}}"), "workflow env misses $name")
            assertTrue(
                workflow.contains("heroku config:set --app \"\$HEROKU_APP\" $name=\"\$$name\""),
                "workflow deploy misses $name",
            )
        }
        assertTrue(workflow.contains("QA_EMAIL_DOMAIN: \${{secrets.QA_EMAIL_DOMAIN}}"))
    }

    @Test
    fun `AC4 - TEST keeps its SMTP settings, SMTP secrets and the SMTP health check`() {
        val test = source("application-test.yml")
        assertEquals("\${SMTP_HOST}", test.getProperty("spring.mail.host"))
        assertEquals("\${SMTP_USER}", test.getProperty("spring.mail.username"))
        assertEquals("\${SMTP_PASSWORD}", test.getProperty("spring.mail.password"))
        assertEquals("\${SMTP_PORT}", test.getProperty("spring.mail.properties.mail.smtp.port"))
        val testSource = test.source as Map<*, *>
        assertTrue(
            testSource.keys.none { it.toString() == "management.health.mail.enabled" },
            "application-test.yml disables the SMTP health check",
        )

        listOf("SMTP_HOST", "SMTP_PORT", "SMTP_USER", "SMTP_PASSWORD").forEach { name ->
            assertTrue(workflow.contains("$name: \${{secrets.$name}}"), "workflow env misses $name")
            assertTrue(
                workflow.contains("heroku config:set --app \"\$HEROKU_APP\" $name=\"\$$name\""),
                "workflow deploy misses $name",
            )
        }
    }

    @Test
    fun `AC6 - the server README documents the TEST QA-domain routing and the mail README lists MailpitSender`() {
        val readme = File("README.md").readText()
        listOf(
            "QA_EMAIL_DOMAIN",
            "MAILPIT_SERVER_URL",
            "MAILPIT_USER",
            "MAILPIT_PASSWORD",
            "ndopify.mail.mailpit.enabled",
            "/api/v1/send",
            "E-mail delivery on TEST",
        ).forEach { text ->
            assertTrue(readme.contains(text), "the server README misses $text")
        }

        val mailReadme = File("../ndopify-mail/README.md").readText()
        assertTrue(mailReadme.contains("MailpitSender"), "the mail README misses MailpitSender")
    }
}
