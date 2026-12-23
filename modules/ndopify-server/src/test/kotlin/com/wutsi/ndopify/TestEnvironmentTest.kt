package com.wutsi.ndopify

import org.springframework.boot.SpringApplication
import org.springframework.mock.env.MockEnvironment
import org.yaml.snakeyaml.Yaml
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Path
import java.sql.DriverManager
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TestEnvironmentTest {
    private val configuredUrl =
        "jdbc:mysql://localhost:3306/ndopify?serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true"
    private val username = System.getProperty("spring.datasource.username") ?: "root"
    private val password = System.getProperty("spring.datasource.password") ?: ""

    @Test
    fun `AC1 - schema names are distinct per worktree and JVM PID`() {
        val a = TestEnvironment.schemaName(Path.of("/tmp/worktree-a"), 1001)
        val b = TestEnvironment.schemaName(Path.of("/tmp/worktree-b"), 1001)
        val c = TestEnvironment.schemaName(Path.of("/tmp/worktree-a"), 1002)

        assertTrue(Regex("^ndopify_t_[0-9a-f]{8}_[0-9]+$").matches(a), a)
        assertNotEquals(a, b)
        assertNotEquals(a, c)
        assertTrue(a.length <= 64)
    }

    @Test
    fun `AC1 - a free loopback SMTP port is allocated`() {
        val port = TestEnvironment.allocateSmtpPort()

        ServerSocket(port, 0, InetAddress.getByName("127.0.0.1")).use {
            assertEquals(port, it.localPort)
        }
    }

    @Test
    fun `AC2 - the datasource URL targets the test schema and keeps its parameters`() {
        val schema = "ndopify_t_0123abcd_42"

        assertEquals(
            "jdbc:mysql://localhost:3306/$schema?serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true",
            TestEnvironment.datasourceUrl(configuredUrl, schema),
        )
        assertEquals(
            "jdbc:mysql://localhost:3306/?serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true",
            TestEnvironment.serverUrl(configuredUrl),
        )
        assertEquals(
            "jdbc:mysql://localhost:3306/$schema",
            TestEnvironment.datasourceUrl("jdbc:mysql://localhost:3306/ndopify", schema),
        )
        assertEquals(
            "jdbc:mysql://localhost:3306/",
            TestEnvironment.serverUrl("jdbc:mysql://localhost:3306/ndopify"),
        )
        assertFailsWith<IllegalStateException> {
            TestEnvironment.datasourceUrl("jdbc:postgresql://localhost/x", schema)
        }
        assertFailsWith<IllegalStateException> {
            TestEnvironment.serverUrl("not-a-mysql-url")
        }
    }

    @Test
    fun `AC2 - the post-processor leaves a non-qa context untouched`() {
        val environment = MockEnvironment()
            .withProperty("spring.datasource.url", configuredUrl)
            .withProperty("spring.mail.properties.mail.smtp.port", "1025")

        TestEnvironmentPostProcessor().postProcessEnvironment(environment, SpringApplication())

        assertEquals(configuredUrl, environment.getProperty("spring.datasource.url"))
        assertEquals("1025", environment.getProperty("spring.mail.properties.mail.smtp.port"))
    }

    @Test
    fun `AC2 - every qa context reuses the JVM's schema and SMTP port`() {
        val first = qaEnvironment()
        TestEnvironmentPostProcessor().postProcessEnvironment(first, SpringApplication())
        val second = qaEnvironment()
        TestEnvironmentPostProcessor().postProcessEnvironment(second, SpringApplication())

        val schema = TestEnvironment.schemaName(TestEnvironment.worktreeRoot(), ProcessHandle.current().pid())
        assertEquals(
            TestEnvironment.datasourceUrl(configuredUrl, schema),
            first.getProperty("spring.datasource.url"),
        )
        assertEquals(first.getProperty("spring.datasource.url"), second.getProperty("spring.datasource.url"))
        assertEquals(
            first.getProperty("spring.mail.properties.mail.smtp.port"),
            second.getProperty("spring.mail.properties.mail.smtp.port"),
        )
        assertTrue(first.getProperty("spring.mail.properties.mail.smtp.port") != "1025")
    }

    @Test
    fun `AC3 - a normal JVM exit drops the test schema and NDOPIFY_TEST_DB_KEEP=1 keeps it`() {
        val schema = "ndopify_t_${UUID.randomUUID().toString().replace("-", "").take(8)}_${System.currentTimeMillis()}"
        val serverUrl = TestEnvironment.serverUrl(configuredUrl)
        try {
            TestEnvironment.createSchema(serverUrl, username, password, schema)
            assertTrue(schemaExists(serverUrl, schema))

            TestEnvironment.cleanup(schema, serverUrl, username, password, keep = true)
            assertTrue(schemaExists(serverUrl, schema))

            TestEnvironment.cleanup(schema, serverUrl, username, password, keep = false)
            assertFalse(schemaExists(serverUrl, schema))

            assertTrue(TestEnvironment.shouldKeepSchema { if (it == "NDOPIFY_TEST_DB_KEEP") "1" else null })
            assertFalse(TestEnvironment.shouldKeepSchema { null })
            assertFalse(TestEnvironment.shouldKeepSchema { "true" })
            assertFailsWith<IllegalArgumentException> {
                TestEnvironment.createSchema(serverUrl, username, password, "ndopify; DROP SCHEMA ndopify")
            }
        } finally {
            TestEnvironment.dropSchema(serverUrl, username, password, schema)
        }
    }

    @Test
    fun `AC4 - no test hard-codes the legacy SMTP port`() {
        val self = "TestEnvironmentTest.kt"
        val root = File("../..", "modules/ndopify-server/src/test")
        root.walkTopDown()
            .filter { it.isFile && it.name != self && it.extension in setOf("kt", "yml", "yaml", "sql") }
            .forEach { file ->
                assertFalse(file.readText().contains("3025"), "${file.path} hard-codes the SMTP port")
            }
    }

    @Test
    fun `AC6 - production sources and configuration contain no test environment`() {
        val extensions = setOf("kt", "yml", "yaml", "properties", "xml", "sql", "mjml", "html", "txt")
        val main = File("../..", "modules/ndopify-server/src/main")
        main.walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in extensions }
            .forEach { file ->
                val text = file.readText()
                listOf("TestEnvironment", "NDOPIFY_TEST_DB_KEEP", "ndopify_t_").forEach { marker ->
                    assertFalse(text.contains(marker), "${file.path} contains $marker")
                }
            }
    }

    @Test
    fun `AC5 - the project profile declares no db lock or server lock`() {
        val profile = Yaml().load<Map<String, Any?>>(
            File("../..", ".agents/project-profile.yaml").readText(),
        )

        val locks = profile["locks"] as? Map<*, *>
        assertNull(locks?.get("db"))
        @Suppress("UNCHECKED_CAST")
        val components = profile["components"] as List<Map<String, Any?>>
        val server = components.single { it["name"] == "server" }
        assertNull(server["locks"])
    }

    private fun qaEnvironment(): MockEnvironment =
        MockEnvironment()
            .withProperty("spring.datasource.url", configuredUrl)
            .withProperty("spring.datasource.username", username)
            .withProperty("spring.datasource.password", password)
            .withProperty("spring.mail.properties.mail.smtp.port", "1025")
            .also { it.setActiveProfiles("qa") }

    private fun schemaExists(serverUrl: String, schema: String): Boolean =
        DriverManager.getConnection(serverUrl, username, password).use { connection ->
            connection.prepareStatement(
                "SELECT COUNT(*) FROM information_schema.schemata WHERE schema_name = ?",
            ).use { statement ->
                statement.setString(1, schema)
                statement.executeQuery().use { rs -> rs.next() && rs.getInt(1) == 1 }
            }
        }
}
