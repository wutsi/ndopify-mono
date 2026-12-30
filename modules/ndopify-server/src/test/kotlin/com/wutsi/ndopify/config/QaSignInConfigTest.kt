package com.wutsi.ndopify.config

import org.springframework.boot.env.YamlPropertySourceLoader
import org.springframework.core.io.ClassPathResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The TEST-only QA persona sign-in: off in the base and PROD configurations, and only the TEST profile reads the
 * environment to enable it and to feed the persona addresses and the Flyway seed.
 */
class QaSignInConfigTest {
    private val loader = YamlPropertySourceLoader()

    private fun source(file: String) = loader.load(file, ClassPathResource(file)).single()

    @Test
    fun `AC5 - the base and production configs keep the QA sign-in off and only TEST reads the environment`() {
        val base = source("application.yml")
        assertEquals("false", base.getProperty("ndopify.qa.sign-in.enabled")?.toString())

        val prod = source("application-prod.yml")
        val prodSource = prod.source as Map<*, *>
        assertTrue(
            prodSource.keys.none { it.toString().startsWith("ndopify.qa.sign-in") },
            "application-prod.yml enables the QA sign-in",
        )

        val test = source("application-test.yml")
        assertEquals("\${QA_SIGN_IN_ENABLED:false}", test.getProperty("ndopify.qa.sign-in.enabled"))
        assertEquals("\${QA_SIGN_IN_SECRET:}", test.getProperty("ndopify.qa.sign-in.secret"))
        assertEquals("\${QA_EMAIL_DOMAIN:}", test.getProperty("ndopify.qa.sign-in.email-domain"))
        assertEquals("\${QA_EMAIL_DOMAIN}", test.getProperty("spring.flyway.placeholders.qaEmailDomain"))
    }
}
