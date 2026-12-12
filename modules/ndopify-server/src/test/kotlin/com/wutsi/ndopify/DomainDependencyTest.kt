package com.wutsi.ndopify

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Enforces *Domain dependencies point one way* (`modules/ndopify-server/AGENTS.md`) on the production classes: the
 * forbidden imports between the `.server` packages. The shared `ndopify-dto` enums are not restricted.
 */
class DomainDependencyTest {
    @Test
    fun `party never depends on agent`() = assertNoDependency("party", "agent")

    @Test
    fun `mandate never depends on listing, match, visit or offer`() =
        assertNoDependency("mandate", "listing", "match", "visit", "offer")

    @Test
    fun `listing never depends on match, visit or offer`() =
        assertNoDependency("listing", "match", "visit", "offer")

    @Test
    fun `contract never depends on mandate`() = assertNoDependency("contract", "mandate")

    /** A renamed or typoed domain package would leave a rule matching nothing: every domain the rules name is checked. */
    @Test
    fun `every domain the rules name is on the classpath`() {
        listOf("party", "agent", "mandate", "listing", "match", "visit", "offer", "contract")
            .forEach { assertDomainExists(it) }
    }

    private fun assertNoDependency(domain: String, vararg forbidden: String) {
        (listOf(domain) + forbidden).forEach { assertDomainExists(it) }
        noClasses()
            .that().resideInAPackage("com.wutsi.ndopify.$domain.server..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(*forbidden.map { "com.wutsi.ndopify.$it.server.." }.toTypedArray())
            .check(classes)
    }

    /** A package pattern that matches no imported class would let a rule pass vacuously: fail naming it. */
    private fun assertDomainExists(domain: String) {
        val prefix = "com.wutsi.ndopify.$domain.server"
        assertTrue(classes.any { it.packageName.startsWith(prefix) }, "$prefix has no class")
    }

    private companion object {
        private val classes = ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.wutsi.ndopify")
    }
}
