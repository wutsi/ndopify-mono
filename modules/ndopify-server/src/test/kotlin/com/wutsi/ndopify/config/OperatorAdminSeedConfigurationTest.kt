package com.wutsi.ndopify.config

import org.springframework.boot.env.YamlPropertySourceLoader
import org.springframework.core.io.ClassPathResource
import kotlin.test.Test
import kotlin.test.assertEquals

/** #623 loads the operator admin seed in LOCAL and TEST only: PROD never loads the seed location. */
class OperatorAdminSeedConfigurationTest {
    private val loader = YamlPropertySourceLoader()

    private fun locations(file: String): String =
        loader.load(file, ClassPathResource(file)).single()
            .getProperty("spring.flyway.locations")
            .toString()

    @Test
    fun `LOCAL loads common, local and the shared seed`() = assertEquals(
        "classpath:db/migration/common,classpath:db/migration/local,classpath:db/migration/seed",
        locations("application.yml"),
    )

    @Test
    fun `TEST loads common, test and the shared seed`() = assertEquals(
        "classpath:db/migration/common,classpath:db/migration/test,classpath:db/migration/seed",
        locations("application-test.yml"),
    )

    @Test
    fun `PROD loads common and local, never the shared seed`() = assertEquals(
        "classpath:db/migration/common,classpath:db/migration/local",
        locations("application-prod.yml"),
    )
}
