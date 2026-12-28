package com.wutsi.ndopify

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pins the removal of the deprecated agent-stats offer counts: no module's main source names them any more.
 * Sources are not deployed, so nothing on TEST can check the names.
 */
class AgentStatsLegacyFieldTest {
    @Test
    fun `AC4 - the deprecated offer count names are gone from every module's main sources`() {
        val modules = File("../..", "modules")
        assertTrue(modules.isDirectory, "modules directory not found from ${File(".").absolutePath}")
        val oldNames = listOf("answeredOffers", "acceptedOffers")
        val extensions = setOf("kt", "html", "js", "css", "sql", "yml", "yaml", "properties", "txt", "xml", "mjml")
        val files = modules.listFiles().orEmpty()
            .filter { it.isDirectory }
            .flatMap { module ->
                File(module, "src/main").walkTopDown()
                    .filter { it.isFile && it.extension.lowercase() in extensions }
                    .toList()
            }
        assertTrue(files.any { it.name == "AgentStats.kt" }, "AgentStats.kt was not among the scanned sources")
        files.forEach { file ->
            val text = file.readText()
            oldNames.forEach { name ->
                assertFalse(text.contains(name), "${file.path} still names: $name")
            }
        }
    }
}
