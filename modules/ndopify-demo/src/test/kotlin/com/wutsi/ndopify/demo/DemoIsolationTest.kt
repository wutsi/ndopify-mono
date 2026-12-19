package com.wutsi.ndopify.demo

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The demo's routes, its tenant and the module itself stay out of every other module. */
class DemoIsolationTest {
    private val modules = File("..").listFiles { file -> file.isDirectory && file.name.startsWith("ndopify-") }!!
        .filter { it.name != "ndopify-demo" }

    @Test
    fun `AC8 - no other module declares a demo route`() {
        assertTrue(modules.size >= 7)
        val offenders = modules
            .flatMap { File(it, "src/main").walkTopDown().filter { file -> file.extension == "kt" }.toList() }
            .filter { file -> file.readText().let { "\"/demo/" in it || "\"/demo\"" in it } }

        assertEquals(emptyList(), offenders)
    }

    @Test
    fun `AC8 - no module depends on ndopify-demo`() {
        val offenders = (modules.map { File(it, "pom.xml") } + File("../../pom.xml"))
            .filter { it.exists() && "<artifactId>ndopify-demo</artifactId>" in it.readText() }

        assertEquals(emptyList(), offenders)
    }

    @Test
    fun `AC7 - the demo tenant id is in no server seed`() {
        val seeds = listOf("../ndopify-server/src/main/resources/db", "../ndopify-server/src/test/resources/db")
            .flatMap { File(it).walkTopDown().filter { file -> file.extension == "sql" }.toList() }
        assertTrue(seeds.isNotEmpty())

        val tenantRow = Regex("INSERT\\s+INTO\\s+T_TENANT\\s*\\([^)]*\\)\\s*VALUES[\\s\\S]*?\\(\\s*9999\\s*,", RegexOption.IGNORE_CASE)
        val offenders = seeds.filter { tenantRow.containsMatchIn(it.readText()) }

        assertEquals(emptyList(), offenders)
    }
}
