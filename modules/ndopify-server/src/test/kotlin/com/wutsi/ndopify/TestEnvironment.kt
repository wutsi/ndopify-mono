package com.wutsi.ndopify

import org.springframework.core.env.ConfigurableEnvironment
import org.springframework.core.env.MapPropertySource
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.sql.DriverManager
import java.util.concurrent.atomic.AtomicReference

/**
 * The per-JVM test environment of ndopify-server: its own MySQL schema and SMTP port. [prepare] creates the schema
 * once per JVM and pins the properties every `qa` Spring context reads; a shutdown hook drops the schema unless
 * `NDOPIFY_TEST_DB_KEEP=1`.
 */
object TestEnvironment {
    const val KEEP_ENV = "NDOPIFY_TEST_DB_KEEP"
    private val SCHEMA_PATTERN = Regex("^ndopify_t_[0-9a-f]{8}_[0-9]+$")
    private val MYSQL_URL = Regex("""^(jdbc:mysql://[^/?]+)(?:/[^?]*)?(?:\?(.*))?$""")
    private val instance = AtomicReference<Prepared?>()

    private data class Prepared(val datasourceUrl: String, val smtpPort: Int)

    fun prepare(environment: ConfigurableEnvironment) {
        val prepared = instance.get() ?: synchronized(this) {
            instance.get() ?: create(environment).also { instance.set(it) }
        }
        environment.propertySources.addFirst(
            MapPropertySource(
                "ndopifyTestEnvironment",
                mapOf(
                    "spring.datasource.url" to prepared.datasourceUrl,
                    "spring.mail.properties.mail.smtp.port" to prepared.smtpPort,
                ),
            ),
        )
    }

    private fun create(environment: ConfigurableEnvironment): Prepared {
        val configuredUrl = environment.getProperty("spring.datasource.url")
            ?: error("spring.datasource.url is not configured")
        val username = environment.getProperty("spring.datasource.username") ?: "root"
        val password = environment.getProperty("spring.datasource.password") ?: ""
        val schema = schemaName(worktreeRoot(), ProcessHandle.current().pid())
        val serverUrl = serverUrl(configuredUrl)
        createSchema(serverUrl, username, password, schema)
        Runtime.getRuntime().addShutdownHook(
            Thread {
                cleanup(schema, serverUrl, username, password, shouldKeepSchema())
            },
        )
        return Prepared(datasourceUrl(configuredUrl, schema), allocateSmtpPort())
    }

    internal fun worktreeRoot(): Path {
        val start = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize()
        var dir: Path? = start
        while (dir != null) {
            if (Files.exists(dir.resolve(".git"))) {
                return dir
            }
            dir = dir.parent
        }
        return start
    }

    internal fun schemaName(worktree: Path, pid: Long): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(worktree.toAbsolutePath().normalize().toString().toByteArray(Charsets.UTF_8))
        val hash = (0 until 4).joinToString("") { i -> "%02x".format(digest[i].toInt() and 0xff) }
        return "ndopify_t_${hash}_$pid"
    }

    internal fun allocateSmtpPort(): Int =
        ServerSocket(0, 0, InetAddress.getByName("127.0.0.1")).use { it.localPort }

    internal fun serverUrl(configuredUrl: String): String {
        val match = MYSQL_URL.matchEntire(configuredUrl)
            ?: error("Unsupported datasource URL: $configuredUrl")
        val base = match.groupValues[1]
        val query = match.groupValues[2]
        return if (query.isEmpty()) "$base/" else "$base/?$query"
    }

    internal fun datasourceUrl(configuredUrl: String, schema: String): String {
        val match = MYSQL_URL.matchEntire(configuredUrl)
            ?: error("Unsupported datasource URL: $configuredUrl")
        val base = match.groupValues[1]
        val query = match.groupValues[2]
        return if (query.isEmpty()) "$base/$schema" else "$base/$schema?$query"
    }

    internal fun createSchema(serverUrl: String, username: String, password: String, schema: String) {
        require(SCHEMA_PATTERN.matches(schema)) { "Invalid test schema: $schema" }
        execute(serverUrl, username, password, "CREATE SCHEMA IF NOT EXISTS `$schema`")
    }

    internal fun dropSchema(serverUrl: String, username: String, password: String, schema: String) {
        require(SCHEMA_PATTERN.matches(schema)) { "Invalid test schema: $schema" }
        execute(serverUrl, username, password, "DROP SCHEMA IF EXISTS `$schema`")
    }

    internal fun cleanup(
        schema: String,
        serverUrl: String,
        username: String,
        password: String,
        keep: Boolean,
    ) {
        if (keep) {
            return
        }
        try {
            dropSchema(serverUrl, username, password, schema)
        } catch (e: Exception) {
            System.err.println("Could not drop test schema $schema: ${e.message}")
        }
    }

    internal fun shouldKeepSchema(getenv: (String) -> String? = System::getenv): Boolean =
        getenv(KEEP_ENV) == "1"

    private fun execute(serverUrl: String, username: String, password: String, sql: String) {
        DriverManager.getConnection(serverUrl, username, password).use { connection ->
            connection.createStatement().use { statement -> statement.executeUpdate(sql) }
        }
    }
}
