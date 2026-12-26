package com.wutsi.ndopify.sandbox

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The sandbox's routes, its tenant and the module itself stay out of every other module. */
class SandboxIsolationTest {
    private val modules = File("..").listFiles { file -> file.isDirectory && file.name.startsWith("ndopify-") }!!
        .filter { it.name != "ndopify-sandbox" }

    @Test
    fun `AC8 - no other module declares a sandbox route`() {
        assertTrue(modules.size >= 7)
        val offenders = modules
            .flatMap { File(it, "src/main").walkTopDown().filter { file -> file.extension == "kt" }.toList() }
            .filter { file -> file.readText().let { "\"/sandbox/" in it || "\"/sandbox\"" in it } }

        assertEquals(emptyList(), offenders)
    }

    @Test
    fun `AC8 - no module depends on ndopify-sandbox`() {
        val offenders = (modules.map { File(it, "pom.xml") } + File("../../pom.xml"))
            .filter { it.exists() && "<artifactId>ndopify-sandbox</artifactId>" in it.readText() }

        assertEquals(emptyList(), offenders)
    }

    @Test
    fun `AC7 - the sandbox tenant id is in no server seed`() {
        val seeds = listOf("../ndopify-server/src/main/resources/db", "../ndopify-server/src/test/resources/db")
            .flatMap { File(it).walkTopDown().filter { file -> file.extension == "sql" }.toList() }
        assertTrue(seeds.isNotEmpty())

        val tenantRow = Regex("INSERT\\s+INTO\\s+T_TENANT\\s*\\([^)]*\\)\\s*VALUES[\\s\\S]*?\\(\\s*9999\\s*,", RegexOption.IGNORE_CASE)
        val offenders = seeds.filter { tenantRow.containsMatchIn(it.readText()) }

        assertEquals(emptyList(), offenders)
    }

    @Test
    fun `AC3 - every module the profile, the build, the workflows and the agent instructions name exists`() {
        val root = File("../..")
        val files = listOf(".agents/project-profile.yaml", "pom.xml", "AGENTS.md").map { File(root, it) } +
            File(root, ".github/workflows").listFiles { file -> file.extension == "yml" }!!
        val named = files.flatMap { file -> MODULE_PATH.findAll(file.readText()).map { it.value } }.toSet()
        assertTrue("modules/ndopify-sandbox" in named, "The check must see this module: $named")

        assertEquals(emptyList(), named.filterNot { File(root, "$it/pom.xml").isFile })
    }

    @Test
    fun `AC6 - the sandbox takes its templates from ndopify-mail, never from the server nor a copy`() {
        val inRepo = IN_REPO_DEPENDENCY.findAll(File("pom.xml").readText().substringAfter("<dependencies>"))
            .map { it.groupValues[1] }
            .toList()
        assertEquals(listOf("ndopify-dto", "ndopify-mail"), inRepo)

        val copies = File("..").walkTopDown()
            .onEnter { it.name != "target" }
            .filter { it.invariantSeparatorsPath.endsWith("mail/mandate/confirmation.mjml") }
            .toList()
        assertEquals(1, copies.size, "$copies")
    }

    @Test
    fun `AC6 - a change to ndopify-mail runs the server's and the sandbox's workflows, and never reuses an older server jar`() {
        val workflows = listOf("server", "sandbox")
            .flatMap { module -> listOf("pr", "main").map { File("../../.github/workflows/ndopify-$module-$it.yml") } }
        assertEquals(emptyList(), workflows.filterNot { "- 'modules/ndopify-mail/**'" in it.readText() })

        val keys = workflows.flatMap { it.readLines() }.filter { "KEY=$(for p in" in it }
        assertEquals(2, keys.size)
        assertEquals(emptyList(), keys.filterNot { " modules/ndopify-mail " in it })
    }

    @Test
    fun `AC4 - the inbox listens on the loopback interface and inherits no Mailpit setting`() {
        val command = File("sandbox.sh").readText().substringAfter("start \"The sandbox inbox\"").substringBefore("\nstart ")

        assertTrue("env -i PATH=\"\$PATH\" HOME=\"\$HOME\" mailpit " in command, command)
        assertTrue("--smtp \"127.0.0.1:\${INBOX_SMTP_PORT}\"" in command)
        assertTrue("--listen \"127.0.0.1:\${INBOX_PORT}\"" in command)
        assertTrue("relay" !in command && "forward" !in command && "database" !in command)
    }

    private companion object {
        val IN_REPO_DEPENDENCY =
            Regex("<groupId>com\\.wutsi\\.ndopify</groupId>\\s*<artifactId>([^<]+)</artifactId>")
        val MODULE_PATH = Regex("modules/ndopify-[a-z-]*[a-z]")
    }
}
