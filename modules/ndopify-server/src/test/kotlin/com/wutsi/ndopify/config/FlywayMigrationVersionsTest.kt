package com.wutsi.ndopify.config

import org.flywaydb.core.api.MigrationVersion
import org.springframework.boot.env.YamlPropertySourceLoader
import org.springframework.core.io.ClassPathResource
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A profile's Flyway locations share one version space: two migrations with the same version fail the server at
 * startup (#992). Reads each profile's configured locations as [OperatorAdminSeedConfigurationTest] does and checks
 * that every version is held by one migration.
 */
class FlywayMigrationVersionsTest {
    private val loader = YamlPropertySourceLoader()

    private fun locations(file: String): List<String> =
        loader.load(file, ClassPathResource(file)).single()
            .getProperty("spring.flyway.locations")
            .toString()
            .split(",")
            .map { it.removePrefix("classpath:") }

    private fun migrations(location: String): List<String> {
        val dir = requireNotNull(javaClass.classLoader.getResource(location)) {
            "Flyway location $location not found on the classpath"
        }
        return File(dir.toURI()).listFiles { file -> MIGRATION.matches(file.name) }
            .orEmpty()
            .map { "$location/${it.name}" }
    }

    private fun version(file: String): MigrationVersion {
        val name = file.substringAfterLast('/').removePrefix("V").substringBefore("__")
        return MigrationVersion.fromVersion(name)
    }

    @Test
    fun `AC1 - every profile's Flyway locations hold one migration per version`() {
        for ((profile, file) in PROFILES) {
            val files = locations(file).flatMap { migrations(it) }
            assertTrue(files.isNotEmpty(), "$profile loads no migration")
            val duplicates = files.groupBy { version(it) }.filterValues { it.size > 1 }
            assertEquals(
                emptyMap(),
                duplicates,
                "$profile holds more than one migration with the same Flyway version",
            )
        }
    }

    companion object {
        private val PROFILES = listOf(
            "LOCAL" to "application.yml",
            "TEST" to "application-test.yml",
            "PROD" to "application-prod.yml",
        )
        private val MIGRATION = Regex("""V[0-9._]+__.+\.sql""")
    }
}
