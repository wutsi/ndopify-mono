# Isolate each test JVM's schema and SMTP port to drop the db lock — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #875 · **Epic:** none · **Blocked by:** none
**Base:** 4fb306a2ca4f08f4614eaebae5bb88c9f2443baf
**Builds on:** none

**Goal:** Give every `ndopify-server` test JVM its own MySQL schema (`ndopify_t_<worktree-hash>_<pid>`) and localhost
SMTP port, and remove the `db` lock from the project profile so `ship-sprint` can run server stories in parallel lanes.

**Architecture:** Test scope only. A test-scope `TestEnvironment` derives the schema name from the worktree path and
JVM PID, creates the schema through MySQL JDBC with the configured credentials, allocates one free loopback SMTP port
per JVM, and registers a shutdown hook that drops the schema unless `NDOPIFY_TEST_DB_KEEP=1`. A test-scope
`TestEnvironmentPostProcessor`, registered in the test classpath's `META-INF/spring.factories`, runs at
`Ordered.LOWEST_PRECEDENCE` only when `qa` is an active profile and pins `spring.datasource.url` and
`spring.mail.properties.mail.smtp.port` at first precedence before Flyway and the datasource read them.
`BaseEndpointIntegrationTest` and `MailServiceTest` start GreenMail on the injected port. The project profile removes
`locks.db` and the `server` component's lock.

**Tech Stack:** Kotlin, Spring Boot 4.2.1 (`EnvironmentPostProcessor`, `META-INF/spring.factories`), MySQL JDBC through
`DriverManager`, GreenMail 2.1.18 (`ServerSetup`), JUnit 5 + `kotlin.test`, SnakeYAML (already on the classpath), Maven
(ktlint + JaCoCo).

**Spec:** [story #875](https://github.com/wutsi/ndopify-mono/issues/875), `UI: no`. Its enriched body is the design
artifact: Context, AC1–AC6, Dependencies, Risks, Assumptions and Out of scope.

## Global Constraints

- **Scope (BIND-1, YAGNI-1, KISS-1).** Test scope, docs and the project profile only. No production source or
  production configuration change (`AC6`), no DTO, endpoint, Flyway migration, other module or new Maven dependency.
  No renames or refactors beyond the plan.
- **Schema identity (DRY-1, SOC-1).** `ndopify_t_<worktree-hash>_<pid>` is defined once in `TestEnvironment`: the hash
  is the first 8 lowercase hex characters of SHA-256 of the canonical absolute worktree path, the pid is the JVM PID,
  and the worktree root is found by walking up from the JVM working directory to `.git` (falling back to that
  directory). The name stays within MySQL's 64-character limit and is validated before SQL interpolation.
- **Per-JVM isolation (KISS-2, DEEP-2).** `TestEnvironment.prepare` computes the schema and SMTP port once per JVM and
  reuses them for every later `qa` Spring context. Only the database name in the configured JDBC URL is replaced;
  host, port and connection parameters stay as configured. `NDOPIFY_TEST_DB_KEEP=1` is the only value that keeps the
  schema; a drop failure in the shutdown hook prints a warning and never fails the JVM.
- **Post-processor (BIND-1, KISS-1).** Implements `Ordered` with `Ordered.LOWEST_PRECEDENCE`, acts only when `qa` is an
  active profile, returns before any JDBC work otherwise, and is registered only in
  `modules/ndopify-server/src/test/resources/META-INF/spring.factories`.
- **smtp fixture (DRY-1, SEC-4).** No test or test resource hard-codes port 3025. `spring.mail.properties.mail.smtp.port`
  is the configured value for every `qa` context; GreenMail binds `127.0.0.1` on it. `spring.mail.host` stays
  `localhost`. No credential is logged.
- **Project profile (BIND-1).** `.agents/project-profile.yaml` keeps `locks: {}` and the `server` component declares no
  `locks`; no other profile value changes.
- **Tests (TDD-1, TDD-2, TDD-8, TDD-3).** Each `AC<n>` has a `kotlin.test` test named after its label; existing test
  classes keep their assertions. Every assertion is against observable behaviour (schema exists, `DATABASE()`, bound
  port, profile contents) rather than private internals.
- **Docs (DOC-3, DOC-7).** Update `CONTRIBUTING.md` (the stale port sentence and the stale-schema sweep) and
  `modules/ndopify-server/README.md` (a pointer). Never edit `AGENTS.md`, `GLOSSARY.md`, `docs/prototype/` or a PRD.

## Review Focus

1. **When the post-processor sees `qa`.** Spring Boot 4.2.1 applies `@ActiveProfiles("qa")` through
   `SpringBootContextLoader`'s `PrepareEnvironmentListener` (order `Integer.MIN_VALUE`), before
   `EnvironmentPostProcessorApplicationListener` (order `-2147483638`); with `LOWEST_PRECEDENCE` the ConfigData
   post-processor has loaded `application.yml`/`application-qa.yml` and activated `qa`. A missing active `qa` profile
   must return before touching MySQL (Task 1, `TestEnvironmentTest`).
2. **One schema per JVM, not per context.** The suite creates several Spring contexts; `TestEnvironment` must hold the
   prepared schema and SMTP port in one per-JVM holder, and every `qa` context must get the same values. Flyway,
   `@Sql("/db/test/clean.sql")`, fixtures and `information_schema ... DATABASE()` tests all follow
   `spring.datasource.url` (Task 1, `TestEnvironmentIntegrationTest` and `TestEnvironmentTest`).
3. **Schema name and JDBC URL parsing.** The regex validates `ndopify_t_[0-9a-f]{8}_[0-9]+` before SQL; the URL parser
   preserves the configured host, port and query parameters and handles a URL without a query string; an unsupported
   URL fails with a clear error rather than connecting to the default schema (Task 1, `TestEnvironmentTest`).
4. **Keep flag and cleanup.** Normal JVM exit drops the schema; `NDOPIFY_TEST_DB_KEEP=1` keeps it; other values drop
   it; a hard kill leaves a stale schema and the documented sweep removes every `ndopify_t_%` schema. The sweep is run
   only when no server test JVM is running (Task 1 Step 6 and Task 2).
5. **SMTP binding and failure.** Each JVM allocates one free loopback port; GreenMail binds `127.0.0.1` on the injected
   value; a bind failure names `127.0.0.1:<port>`; no other test or resource mentions 3025 (Task 1, `AC4` tests).
6. **Production untouched.** `git diff --name-only <base>..HEAD -- modules/ndopify-server/src/main` must print nothing,
   and the `AC6` scan must find no test-environment marker in `modules/ndopify-server/src/main` (Task 2).

## File Structure

`<test>` is `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify`.

- Create: `<test>/TestEnvironment.kt` — per-JVM schema, schema lifecycle, SMTP port, keep flag
- Create: `<test>/TestEnvironmentPostProcessor.kt` — `qa`-only `EnvironmentPostProcessor`
- Create: `<test>/TestEnvironmentTest.kt` — unit and JDBC assertions for AC1–AC6
- Create: `<test>/TestEnvironmentIntegrationTest.kt` — `qa` Spring context on the JVM schema (AC2)
- Create: `modules/ndopify-server/src/test/resources/META-INF/spring.factories` — registers the post-processor
- Modify:
  [`BaseEndpointIntegrationTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/BaseEndpointIntegrationTest.kt)
  (inject the SMTP port; `ServerSetup` on `127.0.0.1`)
- Modify:
  [`MailServiceTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailServiceTest.kt)
  (same; `AC4` bound-port test)
- Modify:
  [`application-qa.yml`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/resources/application-qa.yml)
  (remove the fixed `port: 3025`)
- Modify:
  [`CONTRIBUTING.md`](https://github.com/wutsi/ndopify-mono/blob/main/CONTRIBUTING.md)
  (dynamic port, per-JVM schema, `NDOPIFY_TEST_DB_KEEP`, stale-schema sweep)
- Modify:
  [`modules/ndopify-server/README.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/README.md)
  (pointer to the test-schema section)
- Modify:
  [`.agents/project-profile.yaml`](https://github.com/wutsi/ndopify-mono/blob/main/.agents/project-profile.yaml)
  (no `locks.db`; `server` takes no lock)
- **Unchanged:** every `modules/ndopify-server/src/main` file; `modules/ndopify-server/AGENTS.md`; every other module;
  `GLOSSARY.md`; `docs/prototype/`; `pom.xml`.

---

### Task 1: server — give every test JVM its own schema and SMTP port

**Files:**
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/TestEnvironment.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/TestEnvironmentPostProcessor.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/TestEnvironmentTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/TestEnvironmentIntegrationTest.kt`
- Create: `modules/ndopify-server/src/test/resources/META-INF/spring.factories`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/BaseEndpointIntegrationTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailServiceTest.kt`
- Modify: `modules/ndopify-server/src/test/resources/application-qa.yml`
- Modify: `CONTRIBUTING.md`, `modules/ndopify-server/README.md`

**Interfaces:**
- Produces: `TestEnvironment.prepare(environment: ConfigurableEnvironment)`, which pins `spring.datasource.url` and
  `spring.mail.properties.mail.smtp.port` in `environment` and prepares the JVM's schema and port once;
  `TestEnvironmentPostProcessor`, an `EnvironmentPostProcessor` ordered `LOWEST_PRECEDENCE`; the
  `NDOPIFY_TEST_DB_KEEP` environment variable; and the internal helpers `worktreeRoot()`, `schemaName(Path, Long)`,
  `allocateSmtpPort()`, `serverUrl(String)`, `datasourceUrl(String, String)`, `createSchema(...)`, `dropSchema(...)`,
  `cleanup(...)`, `shouldKeepSchema(...)` used by the tests.

- [ ] **Step 1: Write the failing tests.** Create `TestEnvironmentTest` and `TestEnvironmentIntegrationTest` in the root
  test package. They fail to compile until `TestEnvironment` and `TestEnvironmentPostProcessor` exist.

  ```kotlin
  package com.wutsi.ndopify

  import org.springframework.boot.SpringApplication
  import org.springframework.mock.env.MockEnvironment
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
  ```

  ```kotlin
  package com.wutsi.ndopify

  import org.springframework.beans.factory.annotation.Autowired
  import org.springframework.boot.test.context.SpringBootTest
  import org.springframework.core.env.Environment
  import org.springframework.jdbc.core.JdbcTemplate
  import org.springframework.test.context.ActiveProfiles
  import kotlin.test.Test
  import kotlin.test.assertEquals
  import kotlin.test.assertTrue

  @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
  @ActiveProfiles("qa")
  class TestEnvironmentIntegrationTest {
      @Autowired
      private lateinit var jdbc: JdbcTemplate

      @Autowired
      private lateinit var environment: Environment

      @Test
      fun `AC2 - the qa Spring context runs on the JVM's own test schema`() {
          val schema = TestEnvironment.schemaName(TestEnvironment.worktreeRoot(), ProcessHandle.current().pid())

          assertEquals(schema, jdbc.queryForObject("SELECT DATABASE()", String::class.java))
          assertTrue(environment.getProperty("spring.datasource.url").orEmpty().contains("/$schema?"))
          val applied = jdbc.queryForObject(
              "SELECT COUNT(*) FROM information_schema.tables " +
                  "WHERE table_schema = DATABASE() AND table_name = 'flyway_schema_history'",
              Int::class.java,
          )
          assertEquals(1, applied)
      }
  }
  ```

  In `MailServiceTest`, add the `AC4` bound-port test (the existing suite plus `TestEnvironmentTest`'s `3025` scan
  fails until the SMTP changes below):

  ```kotlin
      @Test
      fun `AC4 - GreenMail binds the configured SMTP port`() {
          assertEquals(smtpPort, smtp.smtp.port)
      }
  ```

- [ ] **Step 2: Run them and check that they fail.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TestEnvironmentTest,TestEnvironmentIntegrationTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: test compilation fails because `TestEnvironment`, `TestEnvironmentPostProcessor` and `smtpPort` do not exist,
  and the `TestEnvironmentTest` scan would also find the legacy port before Step 4.

- [ ] **Step 3: Implement `TestEnvironment` and the post-processor.** Create the two test-scope Kotlin files and the
  `META-INF/spring.factories` registration.

  ```kotlin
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
  ```

  ```kotlin
  package com.wutsi.ndopify

  import org.springframework.boot.EnvironmentPostProcessor
  import org.springframework.boot.SpringApplication
  import org.springframework.core.Ordered
  import org.springframework.core.env.ConfigurableEnvironment

  /**
   * Pins the per-JVM test schema and SMTP port in every `qa` Spring context, before the datasource and Flyway read
   * them. Registered in `META-INF/spring.factories`.
   */
  class TestEnvironmentPostProcessor : EnvironmentPostProcessor, Ordered {
      override fun getOrder(): Int = Ordered.LOWEST_PRECEDENCE

      override fun postProcessEnvironment(environment: ConfigurableEnvironment, application: SpringApplication) {
          if (!environment.activeProfiles.contains("qa")) {
              return
          }
          TestEnvironment.prepare(environment)
      }
  }
  ```

  ```properties
  org.springframework.boot.EnvironmentPostProcessor=\
  com.wutsi.ndopify.TestEnvironmentPostProcessor
  ```

- [ ] **Step 4: Bind GreenMail to the configured port.** In `BaseEndpointIntegrationTest` and `MailServiceTest`:
  replace the `ServerSetupTest.SMTP` import with `com.icegreen.greenmail.util.ServerSetup`; add the port field beside
  the existing `@Value` fields; and start GreenMail on `ServerSetup(smtpPort, "127.0.0.1", ServerSetup.PROTOCOL_SMTP)`
  with the bind error naming host and port.

  ```kotlin
      @Value("\${spring.mail.properties.mail.smtp.port}")
      private var smtpPort: Int = 0
  ```

  ```kotlin
          smtp = GreenMail(ServerSetup(smtpPort, "127.0.0.1", ServerSetup.PROTOCOL_SMTP))
          smtp.setUser(username, password)
          try {
              smtp.start()
          } catch (e: IllegalStateException) {
              throw IllegalStateException("Could not bind GreenMail SMTP on 127.0.0.1:$smtpPort", e)
          }
  ```

  In `modules/ndopify-server/src/test/resources/application-qa.yml`, remove only the `port: 3025` line under
  `spring.mail.properties.mail.smtp`; keep `from`, `auth` and `starttls`. The post-processor now supplies the port.

- [ ] **Step 5: Run the tests and expect green.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TestEnvironmentTest,TestEnvironmentIntegrationTest,MailServiceTest,ResetDBTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: PASS. Then run `mvn -Pfast -pl modules/ndopify-server -am test-compile`. Expected: BUILD SUCCESS.

- [ ] **Step 6: Document the test environment and stale-schema sweep.** In `CONTRIBUTING.md`, replace the sentence
  ``Tests don't need Mailpit: they use an embedded GreenMail server on port 3025 (`src/test/resources/application-qa.yml`).``
  with:

  ````markdown
  Tests don't need Mailpit: each test JVM starts an embedded GreenMail server on a free localhost port it allocates
  (`spring.mail.properties.mail.smtp.port`) and creates its own MySQL schema, `ndopify_t_<worktree-hash>_<pid>`,
  dropping it when the JVM exits. Set `NDOPIFY_TEST_DB_KEEP=1` to keep the schema after the run for inspection. A hard
  kill can leave stale schemas behind; with no server test JVM running, list and drop them with:

  ```bash
  mysql -u root -Nse "SELECT schema_name FROM information_schema.schemata WHERE schema_name LIKE 'ndopify\\_t\\_%'" |
    while read -r db; do mysql -u root -e "DROP DATABASE \`$db\`"; done
  ```
  ````

  In `modules/ndopify-server/README.md`, under **Build & Test** after the command block, add:

  ```markdown
  Each test JVM creates its own `ndopify_t_<worktree-hash>_<pid>` MySQL schema and localhost SMTP port and drops the
  schema on exit unless `NDOPIFY_TEST_DB_KEEP=1`. See
  [CONTRIBUTING.md](../../CONTRIBUTING.md#build-test-and-code-quality) for the stale-schema sweep.
  ```

  Check the shell sweep with a throwaway schema: create `ndopify_t_deadbeef_1234567890`, run the two commands above,
  and verify `SHOW DATABASES LIKE 'ndopify\\_t\\_%'` no longer lists it.

- [ ] **Step 7: Commit.**

  ```bash
  git add modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/TestEnvironment.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/TestEnvironmentPostProcessor.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/TestEnvironmentTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/TestEnvironmentIntegrationTest.kt \
    modules/ndopify-server/src/test/resources/META-INF/spring.factories \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/BaseEndpointIntegrationTest.kt \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailServiceTest.kt \
    modules/ndopify-server/src/test/resources/application-qa.yml \
    CONTRIBUTING.md modules/ndopify-server/README.md
  git commit -m "test(server): isolate each test JVM's schema and SMTP port" -m "Refs #875"
  ```

### Task 2: profile — drop the db lock and verify the parallel run

**Files:**
- Modify: `.agents/project-profile.yaml`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/TestEnvironmentTest.kt` (add `AC5` test)

**Interfaces:** none. Consumes Task 1's `TestEnvironmentTest`.

- [ ] **Step 1: Add the failing `AC5` test.** Add `import org.yaml.snakeyaml.Yaml` to `TestEnvironmentTest` and this
  test method:

  ```kotlin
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
  ```

  Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TestEnvironmentTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: FAIL on `locks.db` and on the `server` component's `[db]` lock.

- [ ] **Step 2: Edit the project profile.** In `.agents/project-profile.yaml`:
  - Under `components`, remove the `server` component's `locks: [ db ]` line and nothing else.
  - Replace the `locks:` block with an empty map, keeping its reason comment:

  ```yaml
  # A resource two verifications cannot use at once; `ship-sprint` runs one story per lock.
  locks: {}
  ```

  Leave every other profile value and comment untouched.

- [ ] **Step 3: Run the profile test and expect green.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TestEnvironmentTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: PASS. Then run
  `git diff -- .agents/project-profile.yaml` and check only the `server` lock line and the `locks:` block changed.

- [ ] **Step 4: Verify the two concurrent verifications (AC1).** With the task commits on the story branch, add a
  second throwaway worktree at the same commit and start both full verifications at the same time:

  ```bash
  git worktree add --detach /tmp/ndopify-875-verify HEAD
  (mvn -pl modules/ndopify-server -am verify > /tmp/ndopify-875-verify-a.log 2>&1) &
  (cd /tmp/ndopify-875-verify && mvn -pl modules/ndopify-server -am verify > /tmp/ndopify-875-verify-b.log 2>&1) &
  wait
  tail -5 /tmp/ndopify-875-verify-a.log /tmp/ndopify-875-verify-b.log
  git worktree remove /tmp/ndopify-875-verify
  ```

  Expected: both logs end in `BUILD SUCCESS`, and neither run collides on the `ndopify` schema or port 3025. If either
  fails on a schema/port collision, stop and fix the isolation; do not continue. If a run fails only with MySQL
  `Too many connections`, raise the local `max_connections` (for example `SET GLOBAL max_connections = 500`, as the
  server CI workflow does), rerun, and note it in the PR; the production configuration stays untouched.

- [ ] **Step 5: Verify the diff scope and the full suite.** Run
  `git diff --name-only 4fb306a2ca4f08f4614eaebae5bb88c9f2443baf..HEAD -- modules/ndopify-server/src/main` and expect no
  output. Run `mvn -pl modules/ndopify-server -am verify` once more; expect `BUILD SUCCESS`. Run `git status --porcelain`
  and expect no output.

- [ ] **Step 6: Commit.**

  ```bash
  git add .agents/project-profile.yaml modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/TestEnvironmentTest.kt
  git commit -m "chore(agents): drop the db lock from the project profile" -m "Refs #875"
  ```

## QA

The profile configures no `qa` block, so no runner checks TEST. This story changes only test-scope infrastructure, the
project profile and developer documentation; every criterion is `covered` by the plan's tests and verification, and a
check on TEST adds nothing.

```yaml
- ac: AC1
  type: covered
  title: Two concurrent server verifications use distinct schemas and SMTP ports
  note: test-scope only — TestEnvironmentTest pins distinct per-worktree and per-PID schema names and a free loopback port, and Task 2 Step 4 runs two full server verifications concurrently from two worktrees; TEST has no test JVM or profile.
- ac: AC2
  type: covered
  title: Every qa Spring context runs on the JVM's own test schema
  note: test-scope only — TestEnvironmentIntegrationTest asserts SELECT DATABASE(), the datasource URL and Flyway history in the derived schema, and TestEnvironmentTest pins the URL rewrite and post-processor profile/reuse; deployed TEST has no qa profile.
- ac: AC3
  type: covered
  title: A normal exit drops the schema, NDOPIFY_TEST_DB_KEEP=1 keeps it, and the sweep is documented
  note: test-scope only — TestEnvironmentTest creates, keeps and drops a throwaway schema against MySQL and checks shouldKeepSchema; CONTRIBUTING.md documents the sweep; nothing runs on TEST.
- ac: AC4
  type: covered
  title: GreenMail binds the configured SMTP port and no test hard-codes 3025
  note: test-scope only — MailServiceTest asserts GreenMail's bound port equals the injected property, TestEnvironmentTest scans test sources and resources for the legacy port, and the server suite delivers mail on the dynamic port.
- ac: AC5
  type: covered
  title: The profile has no db lock and the server component takes no lock
  note: repository configuration — TestEnvironmentTest parses .agents/project-profile.yaml for the absent locks.db and server lock; ship-sprint reads that profile at run time, and the concurrent verification in Task 2 Step 4 proves the isolation the lock no longer needs.
- ac: AC6
  type: covered
  title: No production source or configuration changes and the server suite passes
  note: source tree and build gate — TestEnvironmentTest scans src/main for test-environment markers, Task 2 Step 5 checks the diff scope and runs mvn -pl modules/ndopify-server -am verify, and the ndopify-server CI workflow runs the same gate.
```
