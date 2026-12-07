# Install the operator CLI and check its configuration — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add `ndopify-cli`, a plain Kotlin/JVM operator CLI packaged as `target/ndopify.jar`, published as a rolling release asset and installed with one command, whose bare invocation reports the CLI version, the configured `ndopify-server` URL and whether an API key is present — as JSON on stdout, or as three human lines with `--pretty` — and stops a bad configuration with one line on stderr and exit 1.

**Architecture:** A new application module, `modules/ndopify-cli`, with no Spring context and no database. `ConfigReader` validates the two environment values into a `CliConfig` that carries only the server URL and a key-presence boolean. `Check` renders that value as compact JSON or three human lines. `Main.run` parses the one `--pretty` flag, dispatches the check and maps failures to one stderr line and exit 1; a thin `main` exits with its code. The parent-managed shade plugin packages the module as `target/ndopify.jar` with `Main-Class` and `Implementation-Version`; `bin/ndopify` launches that jar. `install.sh` downloads the rolling release archive and installs the jar and launcher under `~/.local`, and the module README shows the single `curl … | sh` command that runs it.

**Tech Stack:** Kotlin 2.3.10, JDK 25, Maven (Spring Boot parent), Jackson `ObjectMapper` (inherited from the root POM), `kotlin.test`; no Spring context, no MySQL, no new runtime dependency.

**Spec:** [Story #610](https://github.com/wutsi/ndopify-mono/issues/610) · [PRD-002](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/002-operator-cli/README.md)

## Global Constraints

- **Module identity:** `modules/ndopify-cli`, artifact `ndopify-cli`, package `com.wutsi.ndopify.cli`, version `1.0.0-SNAPSHOT`. A plain Kotlin/JVM application: no Spring context, no database, no build dependency on `ndopify-server`. It never calls a server in this slice.
- **Configuration contract:** `NDOPIFY_SERVER_URL` is required, trimmed, and must be an absolute `http` or `https` URL with a host; `NDOPIFY_API_KEY` is optional, and unset or blank means not configured. The key's value is read only to decide presence and is never retained in `CliConfig`, printed, logged or put in an error (AC-3, AC-5).
- **Output contract:** default stdout is one compact JSON object with exactly the keys `version`, `serverUrl`, `apiKeyConfigured`, in that order. `--pretty` stdout is exactly three lines: `ndopify <version>`, `server: <url>`, `api key: configured|not configured`. No ANSI colour in either form.
- **Errors and exit codes:** a configuration or usage error writes exactly one line to stderr, prefixed `ndopify: `, leaves stdout empty, prints no stack trace, and exits 1. Success exits 0. No prompt, no pager, no stdin read (AC-5, AC-6).
- **Messages (copy verbatim):** `missing NDOPIFY_SERVER_URL: set it to the ndopify-server base URL`; `invalid NDOPIFY_SERVER_URL: expected an absolute http(s) URL`; `unknown option: <args joined by a space>`; the launcher's `ndopify.jar not found next to this script, in ../lib/ndopify or in ../target`; the installer's `curl is required`, `tar is required`, `could not download <url>`, `could not unpack the CLI archive`, `add <dir> to PATH`, and `installed in <dir>`.
- **Version:** read from the jar manifest's `Implementation-Version`; a classpath run reports `dev` (AC-2).
- **No new abstraction or dependency:** hand-parse the one flag; no CLI framework, subcommand registry, config file, `--help`, shell completion or colour support (KISS-1, YAGNI-1).
- **Packaging:** the parent-managed shade plugin produces `target/ndopify.jar` with `Main-Class: com.wutsi.ndopify.cli.MainKt` and the Maven version in `Implementation-Version`; `createDependencyReducedPom` is false; `bin/ndopify` finds the jar beside itself, in `../lib/ndopify` or in `../target`. The main workflow packages `target/ndopify-cli.tar.gz` with `ndopify.jar` and `ndopify` at its root (AC-1).
- **One-line install:** `ndopify-cli-main.yml` publishes a rolling prerelease tagged `ndopify-cli-latest` with `ndopify-cli.tar.gz`. `modules/ndopify-cli/install.sh` downloads it with `curl --connect-timeout 10 --max-time 300`, extracts it to a temporary directory, installs the jar to `${NDOPIFY_PREFIX:-$HOME/.local}/lib/ndopify/ndopify.jar` and the launcher to `${NDOPIFY_PREFIX:-$HOME/.local}/bin/ndopify`, and prints one line when the bin directory is not on `PATH`. The README's *Install* section is exactly `curl -fsSL https://raw.githubusercontent.com/wutsi/ndopify-mono/main/modules/ndopify-cli/install.sh | sh` (AC-9).
- **Installer test seam:** `NDOPIFY_CLI_URL` overrides the archive URL and `NDOPIFY_PREFIX` the install root, for tests; the operator path uses the fixed GitHub release URL and `$HOME/.local`. Both are environment values, never flags.
- **CI:** `ndopify-cli-pr.yml` builds and verifies the module, reports JaCoCo and runs the installer against a locally built `target/ndopify-cli.tar.gz`; `ndopify-cli-main.yml` builds it, packages the archive, creates or updates the `ndopify-cli-latest` prerelease with it, and commits `.github/badges/ndopify-cli-jacoco.svg`. No deployment job (AC-7).
- **Docs:** the root README and `CLAUDE.md` list the module; root `CLAUDE.md` stays at or below 12,000 bytes; `.claude/project-profile.md` maps `ndopify-cli` to the `cli` story-title prefix; the module has a README and a `CLAUDE.md`, and the README's *Install* section is the single command above. `PRODUCT.md` is untouched: #609 defers the operator persona (PRD-002 §9 OQ1) (AC-8, DOC-3, DOC-7).
- **Tests:** `kotlin.test` assertions, plain unit tests with no Spring context, synthetic fixtures only (TDD-3, PRIV-19). Assert through `ConfigReader.read`, `Check.json`/`Check.pretty` and `Main.run`; the installer test is a shell check against a local `file://` archive, with no network.
- **Rule IDs this change commits to:** `SOC-1`, `SOC-2`, `DRY-1`, `KISS-1`, `KISS-5`, `TDD-1`, `TDD-2`, `TDD-3`, `YAGNI-1`, `YAGNI-2`, `DOC-2`, `DOC-3`, `DOC-7`, `BIND-1`, `API-1`, `API-3`, `SEC-4`, `SEC-5`, `SEC-6`, `TRUST-5`, `OPS-1`, `OPS-19`, `PRIV-2`, `PRIV-19`.
- **Verification:** `mvn -q -s settings.xml --non-recursive install` at the root, then `cd modules/ndopify-cli && mvn -s ../../settings.xml verify`; the installer test in Task 5; `python3 .github/tools/check_agents.py` at the root.

## Review Focus

- **The key's value leaking.** The configuration object carries only a boolean, but a later refactor could add the key string or print it in an error. The sentinel test in Task 3 must keep `super-secret` out of stdout and stderr; the config test in Task 1 pins that `CliConfig` exposes only presence.
- **stdout polluted on failure or a zero exit on a bad configuration.** Shells will pipe stdout into `jq`. A stray `println` or a swallowed `run` result breaks that. Task 3 asserts stdout is empty, stderr is one line and the exit is 1 for both a bad configuration and an unknown option.
- **A bad base URL accepted.** `java.net.URI` accepts relative strings, `ftp:` and host-less values. Task 1 covers missing, blank, relative, non-http and host-less inputs; the check order is missing first, then malformed.
- **The packaged jar losing its entry point or version.** A shade configuration that misses `${start-class}`, or a manifest transformer that drops `Implementation-Version`, runs the wrong class or reports `dev`. Task 4 runs the built jar and greps its manifest.
- **The launcher's jar path.** `bin/ndopify` must work from the checkout, from a direct install and from the installer's `~/.local/bin` + `~/.local/lib/ndopify` shape, and its missing-jar path must be one line and exit 1. Tasks 4 and 5 exercise both paths.
- **The one-line install pointing at the wrong artifact.** The README command must fetch `install.sh` from `main`, and the script must fetch the `ndopify-cli-latest` release's `ndopify-cli.tar.gz`, not a workflow artifact or a source checkout. Task 6 publishes exactly that asset; Task 7 writes exactly that command.
- **The installer failing partway or writing outside its prefix.** It downloads to a `mktemp` directory, installs only under `${NDOPIFY_PREFIX:-$HOME/.local}`, prints one line on a download/extraction failure, and never edits a shell profile. Task 5 tests it with `NDOPIFY_CLI_URL=file://…` and a temporary `NDOPIFY_PREFIX`.
- **The README still requiring a build.** A README install section that says "build, then copy" is not the one-line install AC-9 requires. Task 7 shows one command block and nothing to build.
- **Scope creep.** Subcommands, `--help`, colour, a config file, a CLI framework, key validation, server reachability, any read and package managers/checksums belong to #611/#612 or later; a diff that adds them is out of this slice.
- **The root document budget.** The module line in `CLAUDE.md` would exceed 12,000 bytes unless the same edit prunes the module paragraph; `check_agents.py` is the gate.
- **CI path filters, the release asset and the badge filename.** The workflows must trigger on `modules/ndopify-cli/**` and their own file, the main workflow must publish `ndopify-cli.tar.gz` to `ndopify-cli-latest`, and the badge name must be exactly `ndopify-cli-jacoco.svg` for the README link.

## File Structure

**Create**
- `modules/ndopify-cli/pom.xml` — module coordinates, packaging, shade and JaCoCo configuration.
- `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Config.kt` — `CliConfig`, `ConfigResult`, `ConfigReader`.
- `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Check.kt` — JSON and human renderings.
- `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Version.kt` — the manifest version.
- `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt` — the flag parser, dispatch and `main`.
- `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/ConfigTest.kt`
- `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/CheckTest.kt`
- `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/VersionTest.kt`
- `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt`
- `modules/ndopify-cli/bin/ndopify` — the POSIX launcher (executable).
- `modules/ndopify-cli/install.sh` — the one-command installer (executable).
- `modules/ndopify-cli/README.md` — purpose, the one-line install, configuration, output and build/test.
- `modules/ndopify-cli/CLAUDE.md` — the module's conventions and rules.
- `.github/workflows/ndopify-cli-pr.yml`
- `.github/workflows/ndopify-cli-main.yml`

**Modify**
- `pom.xml` — add `modules/ndopify-cli` to the reactor.
- `README.md` — the module count, the module table row and its link.
- `CLAUDE.md` — the module count and the module list, within the 12,000-byte budget.
- `.claude/project-profile.md` — the `ndopify-cli: cli` story-title prefix.

---

### Task 1: Scaffold the module and read the configuration

**Files:**
- Create: `modules/ndopify-cli/pom.xml`
- Modify: `pom.xml` (the `<modules>` block)
- Create: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Config.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/ConfigTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `data class CliConfig(val serverUrl: String, val apiKeyConfigured: Boolean)`; `sealed interface ConfigResult` with `data class Valid(val config: CliConfig)` and `data class Invalid(val message: String)`; `object ConfigReader` with `fun read(environment: Map<String, String>): ConfigResult` and two private constants holding the environment names.

- [ ] **Step 1: Add the module to the reactor and create its POM**

Create `modules/ndopify-cli/pom.xml` with the parent block used by the other modules (`artifactId` `ndopify-mono`, `groupId` `com.wutsi.ndopify`, `version` `1.0.0`, `relativePath` `../../pom.xml`), `artifactId` `ndopify-cli`, `version` `1.0.0-SNAPSHOT`, `packaging` `jar`. Leave the build section for Task 4.

In the root `pom.xml`, add `<module>modules/ndopify-cli</module>` immediately after `modules/ndopify-dto`.

- [ ] **Step 2: Write the failing configuration tests**

```kotlin
package com.wutsi.ndopify.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ConfigTest {
    @Test
    fun `read - a missing server URL is a configuration error`() {
        val result = ConfigReader.read(emptyMap())

        assertEquals(
            "missing NDOPIFY_SERVER_URL: set it to the ndopify-server base URL",
            assertIs<ConfigResult.Invalid>(result).message,
        )
    }

    @Test
    fun `read - a blank server URL is a configuration error`() {
        assertIs<ConfigResult.Invalid>(ConfigReader.read(mapOf("NDOPIFY_SERVER_URL" to "  ")))
    }

    @Test
    fun `read - a relative server URL is a configuration error`() {
        val result = ConfigReader.read(mapOf("NDOPIFY_SERVER_URL" to "localhost:8080"))

        assertEquals(
            "invalid NDOPIFY_SERVER_URL: expected an absolute http(s) URL",
            assertIs<ConfigResult.Invalid>(result).message,
        )
    }

    @Test
    fun `read - a non-http scheme is a configuration error`() {
        assertIs<ConfigResult.Invalid>(ConfigReader.read(mapOf("NDOPIFY_SERVER_URL" to "ftp://api.example.com")))
    }

    @Test
    fun `read - a URL without a host is a configuration error`() {
        assertIs<ConfigResult.Invalid>(ConfigReader.read(mapOf("NDOPIFY_SERVER_URL" to "https://")))
    }

    @Test
    fun `read - a URL and no key are valid, with the key absent`() {
        val config = assertIs<ConfigResult.Valid>(
            ConfigReader.read(mapOf("NDOPIFY_SERVER_URL" to " https://api.example.com ")),
        ).config

        assertEquals("https://api.example.com", config.serverUrl)
        assertFalse(config.apiKeyConfigured)
    }

    @Test
    fun `read - a key is reported configured and a blank key is not`() {
        assertTrue(
            assertIs<ConfigResult.Valid>(
                ConfigReader.read(
                    mapOf(
                        "NDOPIFY_SERVER_URL" to "https://api.example.com",
                        "NDOPIFY_API_KEY" to "super-secret",
                    ),
                ),
            ).config.apiKeyConfigured,
        )
        assertFalse(
            assertIs<ConfigResult.Valid>(
                ConfigReader.read(
                    mapOf(
                        "NDOPIFY_SERVER_URL" to "https://api.example.com",
                        "NDOPIFY_API_KEY" to " ",
                    ),
                ),
            ).config.apiKeyConfigured,
        )
    }
}
```

- [ ] **Step 3: Run the test to verify it fails**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml test -Dtest=ConfigTest`
Expected: FAIL — `ConfigReader` and `ConfigResult` are unresolved.

- [ ] **Step 4: Implement `Config.kt`**

Checks in this order: trim `NDOPIFY_SERVER_URL`; blank or absent returns `Invalid` with the missing message; parse with `java.net.URI`; a parse failure, a scheme whose lowercase is neither `http` nor `https`, or a null/blank `host` returns `Invalid` with the invalid message; otherwise return `Valid(CliConfig(serverUrl, !environment["NDOPIFY_API_KEY"].isNullOrBlank()))`. Do not store the key value. Keep the two environment names in private constants used by the messages. Give the data types and reader the KDoc the repository requires.

- [ ] **Step 5: Run the test to verify it passes**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml test -Dtest=ConfigTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add pom.xml modules/ndopify-cli/pom.xml \
  modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Config.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/ConfigTest.kt
git commit -m "feat(cli): read and validate the CLI configuration" -m "Refs #610"
```

---

### Task 2: Render the configuration check

**Files:**
- Create: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Check.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/CheckTest.kt`

**Interfaces:**
- Consumes: `CliConfig` from Task 1.
- Produces: `object Check` with `fun json(config: CliConfig, version: String): String` and `fun pretty(config: CliConfig, version: String): String`; neither adds a trailing newline.

- [ ] **Step 1: Write the failing renderer tests**

```kotlin
package com.wutsi.ndopify.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class CheckTest {
    @Test
    fun `json - the stable keys in order`() {
        assertEquals(
            """{"version":"1.2.3","serverUrl":"https://api.example.com","apiKeyConfigured":false}""",
            Check.json(CliConfig("https://api.example.com", false), "1.2.3"),
        )
        assertEquals(
            """{"version":"1.2.3","serverUrl":"https://api.example.com","apiKeyConfigured":true}""",
            Check.json(CliConfig("https://api.example.com", true), "1.2.3"),
        )
    }

    @Test
    fun `pretty - the version, server and key presence as lines`() {
        assertEquals(
            "ndopify 1.2.3\nserver: https://api.example.com\napi key: not configured",
            Check.pretty(CliConfig("https://api.example.com", false), "1.2.3"),
        )
        assertEquals(
            "ndopify 1.2.3\nserver: https://api.example.com\napi key: configured",
            Check.pretty(CliConfig("https://api.example.com", true), "1.2.3"),
        )
    }

    @Test
    fun `check - no output carries a terminal colour`() {
        assertFalse(Check.json(CliConfig("https://api.example.com", true), "1.2.3").contains("\u001B"))
        assertFalse(Check.pretty(CliConfig("https://api.example.com", true), "1.2.3").contains("\u001B"))
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml test -Dtest=CheckTest`
Expected: FAIL — `Check` is unresolved.

- [ ] **Step 3: Implement `Check.kt`**

Use a private `val mapper = com.fasterxml.jackson.module.kotlin.jacksonObjectMapper()` (the root POM's direct Jackson Kotlin dependency). `json` serializes a `linkedMapOf("version" to version, "serverUrl" to config.serverUrl, "apiKeyConfigured" to config.apiKeyConfigured)` so the key order is fixed. `pretty` builds the three lines with `buildString`, ending at the key line with no trailing newline. KDoc states that the JSON names and order are the contract.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml test -Dtest=CheckTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Check.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/CheckTest.kt
git commit -m "feat(cli): render the configuration check" -m "Refs #610"
```

---

### Task 3: Dispatch the command line and report the version

**Files:**
- Create: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Version.kt`
- Create: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/VersionTest.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt`

**Interfaces:**
- Consumes: `ConfigReader.read`, `Check.json`, `Check.pretty` and `CliConfig`.
- Produces: `object Version { fun current(): String }` and `object Main { fun run(args: Array<String>, environment: Map<String, String>, out: java.io.PrintStream, err: java.io.PrintStream, version: String = Version.current()): Int }`, plus a top-level `fun main(args: Array<String>)` that exits with `run`'s code only when it is non-zero.

- [ ] **Step 1: Write the failing entry-point tests**

```kotlin
package com.wutsi.ndopify.cli

import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MainTest {
    private fun run(
        args: Array<String> = emptyArray(),
        environment: Map<String, String> = mapOf("NDOPIFY_SERVER_URL" to "https://api.example.com"),
        version: String = "1.2.3",
    ): Triple<Int, String, String> {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = Main.run(args, environment, PrintStream(out, true), PrintStream(err, true), version)
        return Triple(code, out.toString(), err.toString())
    }

    @Test
    fun `run - JSON on stdout by default`() {
        val (code, out, err) = run()

        assertEquals(0, code)
        assertEquals(
            """{"version":"1.2.3","serverUrl":"https://api.example.com","apiKeyConfigured":false}""" + "\n",
            out,
        )
        assertEquals("", err)
    }

    @Test
    fun `run - --pretty renders the human form`() {
        val (code, out, err) = run(args = arrayOf("--pretty"))

        assertEquals(0, code)
        assertEquals("ndopify 1.2.3\nserver: https://api.example.com\napi key: not configured\n", out)
        assertEquals("", err)
    }

    @Test
    fun `run - a bad configuration is one line on stderr, no stdout, exit 1`() {
        val (code, out, err) = run(environment = emptyMap())

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: missing NDOPIFY_SERVER_URL: set it to the ndopify-server base URL\n", err)
    }

    @Test
    fun `run - an unknown option is one line on stderr, exit 1`() {
        val (code, out, err) = run(args = arrayOf("--nope"))

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: unknown option: --nope\n", err)
    }

    @Test
    fun `run - the key's value is reported but never printed`() {
        val secret = "super-secret"
        val (code, out, err) = run(
            environment = mapOf(
                "NDOPIFY_SERVER_URL" to "https://api.example.com",
                "NDOPIFY_API_KEY" to secret,
            ),
        )

        assertEquals(0, code)
        assertTrue(out.contains("\"apiKeyConfigured\":true"))
        assertFalse(out.contains(secret))
        assertFalse(err.contains(secret))
    }

    @Test
    fun `run - the default version is the classpath version`() {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = Main.run(
            emptyArray(),
            mapOf("NDOPIFY_SERVER_URL" to "https://api.example.com"),
            PrintStream(out, true),
            PrintStream(err, true),
        )

        assertEquals(0, code)
        assertTrue(out.toString().contains("\"version\":\"dev\""))
        assertEquals("", err.toString())
    }
}
```

```kotlin
package com.wutsi.ndopify.cli

import kotlin.test.Test
import kotlin.test.assertEquals

class VersionTest {
    @Test
    fun `current - a classpath run reports dev`() {
        assertEquals("dev", Version.current())
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml test -Dtest=MainTest,VersionTest`
Expected: FAIL — `Main` and `Version` are unresolved.

- [ ] **Step 3: Implement `Version.kt`**

`current()` returns `Version::class.java.getPackage()?.implementationVersion ?: "dev"`. KDoc states that the packaged jar's manifest supplies `${project.version}`, and a test or IDE classpath reports `dev`.

- [ ] **Step 4: Implement `Main.kt`**

Parse first: empty args means pretty `false`; exactly `["--pretty"]` means `true`; anything else writes `ndopify: unknown option: <args joined by one space>` to stderr and returns 1. Then call `ConfigReader.read`. On `Invalid`, write `ndopify: <message>` to stderr and return 1. On `Valid`, write `Check.pretty` when pretty is true, else `Check.json`, with `println` (one trailing newline), and return 0. The top-level `main` calls `run(args, System.getenv(), System.out, System.err)` and calls `kotlin.system.exitProcess(code)` only when `code != 0`.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml test -Dtest=MainTest,VersionTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Version.kt \
  modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/VersionTest.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt
git commit -m "feat(cli): dispatch the configuration check" -m "Refs #610"
```

---

### Task 4: Package the executable jar and its launcher

**Files:**
- Modify: `modules/ndopify-cli/pom.xml`
- Create: `modules/ndopify-cli/bin/ndopify` (mode 755)

**Interfaces:**
- Consumes: `com.wutsi.ndopify.cli.MainKt` from Task 3.
- Produces: `modules/ndopify-cli/target/ndopify.jar` with `Main-Class: com.wutsi.ndopify.cli.MainKt` and `Implementation-Version: 1.0.0-SNAPSHOT`; `bin/ndopify [--pretty]` runs that jar.

- [ ] **Step 1: Add the packaging configuration**

In `modules/ndopify-cli/pom.xml` add `<properties><start-class>com.wutsi.ndopify.cli.MainKt</start-class></properties>` and a `<build>` with `<finalName>ndopify</finalName>` and two plugins:

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-shade-plugin</artifactId>
    <configuration>
        <finalName>ndopify</finalName>
        <createDependencyReducedPom>false</createDependencyReducedPom>
    </configuration>
</plugin>
<plugin>
    <groupId>org.jacoco</groupId>
    <artifactId>jacoco-maven-plugin</artifactId>
    <configuration>
        <excludes>
            <exclude>/com/wutsi/ndopify/cli/MainKt.*</exclude>
        </excludes>
    </configuration>
</plugin>
```

The Spring Boot parent supplies the shade plugin version, execution, transformers and filters; this module only overrides the final name and the dependency-reduced POM. The JaCoCo exclusion keeps the thin `main` out of the coverage gate; `Main.run` remains tested. If the packaging check below finds no `Implementation-Version` in the shaded manifest, add `<manifestEntries><Implementation-Version>${project.version}</Implementation-Version></manifestEntries>` to this module's shade transformer configuration; do not edit the parent POM.

- [ ] **Step 2: Create the launcher**

`modules/ndopify-cli/bin/ndopify`:

```sh
#!/usr/bin/env sh
set -eu

here=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
jar="$here/ndopify.jar"
if [ ! -f "$jar" ]; then
    jar="$here/../lib/ndopify/ndopify.jar"
fi
if [ ! -f "$jar" ]; then
    jar="$here/../target/ndopify.jar"
fi
if [ ! -f "$jar" ]; then
    echo "ndopify: ndopify.jar not found next to this script, in ../lib/ndopify or in ../target" >&2
    exit 1
fi
exec java -jar "$jar" "$@"
```

Run `chmod 755 modules/ndopify-cli/bin/ndopify`.

- [ ] **Step 3: Build and verify the jar's manifest and contents**

Run:
```bash
cd modules/ndopify-cli
mvn -s ../../settings.xml verify
test -f target/ndopify.jar
unzip -p target/ndopify.jar META-INF/MANIFEST.MF | grep -E 'Main-Class: com.wutsi.ndopify.cli.MainKt|Implementation-Version: 1.0.0-SNAPSHOT'
! unzip -l target/ndopify.jar | grep -q 'org/springframework/boot'
```
Expected: `BUILD SUCCESS`, the jar exists, both manifest lines match, and the jar contains no Spring Boot class.

- [ ] **Step 4: Verify the default JSON from the jar, with stdin closed and stdout piped**

Run:
```bash
cd modules/ndopify-cli
NDOPIFY_SERVER_URL=https://api.example.com java -jar target/ndopify.jar </dev/null | cat
```
Expected: exactly
`{"version":"1.0.0-SNAPSHOT","serverUrl":"https://api.example.com","apiKeyConfigured":false}`

- [ ] **Step 5: Verify the pretty form and the launcher**

Run:
```bash
cd modules/ndopify-cli
bin/ndopify --pretty
```
Expected:
```
ndopify 1.0.0-SNAPSHOT
server: https://api.example.com
api key: not configured
```

- [ ] **Step 6: Verify the configuration error and the missing-jar error**

Run:
```bash
cd modules/ndopify-cli
if NDOPIFY_SERVER_URL= java -jar target/ndopify.jar >/tmp/ndopify-out 2>/tmp/ndopify-err; then
  echo "expected a non-zero exit" >&2
  exit 1
fi
test ! -s /tmp/ndopify-out
grep -qx 'ndopify: missing NDOPIFY_SERVER_URL: set it to the ndopify-server base URL' /tmp/ndopify-err
```
Expected: no output, both checks pass. Then copy `bin/ndopify` to an empty temporary directory and run it; expect the one-line `ndopify: ndopify.jar not found next to this script, in ../lib/ndopify or in ../target` error and exit 1. Finally, under a `mktemp -d` prefix create `bin` and `lib/ndopify`, copy `target/ndopify.jar` to `lib/ndopify/ndopify.jar`, copy `bin/ndopify` to `bin/ndopify`, and run `bin/ndopify`; expect the JSON check. This is the shape the installer in Task 5 writes, without touching `$HOME`.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-cli/pom.xml modules/ndopify-cli/bin/ndopify
git commit -m "build(cli): package the CLI as an executable jar" -m "Refs #610"
```

---

### Task 5: Install the CLI with one command

**Files:**
- Create: `modules/ndopify-cli/install.sh` (mode 755)
- Test: a local archive built from Task 4's `target/ndopify.jar` and `bin/ndopify`

**Interfaces:**
- Consumes: `target/ndopify.jar` and `bin/ndopify` from Task 4.
- Produces: `install.sh` with `NDOPIFY_CLI_URL` (default the `ndopify-cli-latest` release asset) and `NDOPIFY_PREFIX` (default `$HOME/.local`); it installs `$prefix/lib/ndopify/ndopify.jar` and `$prefix/bin/ndopify`.

- [ ] **Step 1: Create the installer**

`modules/ndopify-cli/install.sh`:

```sh
#!/usr/bin/env sh
set -eu

url="${NDOPIFY_CLI_URL:-https://github.com/wutsi/ndopify-mono/releases/download/ndopify-cli-latest/ndopify-cli.tar.gz}"
prefix="${NDOPIFY_PREFIX:-$HOME/.local}"
lib="$prefix/lib/ndopify"
bin="$prefix/bin"

command -v curl >/dev/null 2>&1 || { echo "ndopify: curl is required" >&2; exit 1; }
command -v tar >/dev/null 2>&1 || { echo "ndopify: tar is required" >&2; exit 1; }

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

if ! curl -fsSL --connect-timeout 10 --max-time 300 "$url" -o "$tmp/ndopify-cli.tar.gz"; then
    echo "ndopify: could not download $url" >&2
    exit 1
fi
if ! tar -xzf "$tmp/ndopify-cli.tar.gz" -C "$tmp"; then
    echo "ndopify: could not unpack the CLI archive" >&2
    exit 1
fi

install -d "$lib" "$bin"
install -m 644 "$tmp/ndopify.jar" "$lib/ndopify.jar"
install -m 755 "$tmp/ndopify" "$bin/ndopify"

case ":$PATH:" in
    *":$bin:"*) ;;
    *) echo "ndopify: add $bin to PATH" >&2 ;;
esac
echo "ndopify: installed in $bin"
```

Run `chmod 755 modules/ndopify-cli/install.sh`.

- [ ] **Step 2: Run the installer against a local archive**

```bash
cd modules/ndopify-cli
mvn -q -s ../../settings.xml package
mkdir -p target/dist
cp target/ndopify.jar target/dist/ndopify.jar
cp bin/ndopify target/dist/ndopify
tar -czf target/ndopify-cli.tar.gz -C target/dist ndopify.jar ndopify

prefix=$(mktemp -d)
NDOPIFY_CLI_URL="file://$PWD/target/ndopify-cli.tar.gz" NDOPIFY_PREFIX="$prefix" sh install.sh
NDOPIFY_SERVER_URL=https://api.example.com "$prefix/bin/ndopify"
```
Expected: `ndopify: installed in <prefix>/bin` (plus the `add <prefix>/bin to PATH` warning, since a `mktemp` directory is not on `PATH`) and the JSON check.

- [ ] **Step 3: Verify the installer's failure path**

```bash
cd modules/ndopify-cli
prefix=$(mktemp -d)
if NDOPIFY_CLI_URL=file:///does/not/exist NDOPIFY_PREFIX="$prefix" sh install.sh >/tmp/ndopify-install-out 2>/tmp/ndopify-install-err; then
  echo "expected a non-zero exit" >&2
  exit 1
fi
grep -q '^ndopify: could not download ' /tmp/ndopify-install-err
test ! -e "$prefix/bin/ndopify"
```
Expected: one line on stderr, no launcher installed.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-cli/install.sh
git commit -m "feat(cli): install the CLI with one command" -m "Refs #610"
```

---

### Task 6: Add the CI workflows

**Files:**
- Create: `.github/workflows/ndopify-cli-pr.yml`
- Create: `.github/workflows/ndopify-cli-main.yml`

**Interfaces:**
- Consumes: the module build from Task 4 and the installer from Task 5.
- Produces: a pull-request check that runs `mvn verify`, reports JaCoCo and runs the installer against a local archive; a `main` workflow that packages `target/ndopify-cli.tar.gz`, publishes or updates the `ndopify-cli-latest` prerelease with it, and commits `.github/badges/ndopify-cli-jacoco.svg`.

- [ ] **Step 1: Create the pull-request workflow**

Use the structure of `.github/workflows/ndopify-dto-pr.yml` and `.github/workflows/ndopify-web-pr.yml`:

```yaml
name: ndopify-cli-pr

on:
    pull_request:
        paths:
            - 'modules/ndopify-cli/**'
            - '.github/workflows/ndopify-cli-pr.yml'
            - '!modules/ndopify-cli/*.md'

jobs:
    build:
        runs-on: ubuntu-latest
        steps:
            -   uses: actions/checkout@v7
            -   name: JDK
                uses: actions/setup-java@v6
                with:
                    distribution: 'zulu'
                    java-version: 25
            -   name: Build
                env:
                    GITHUB_TOKEN: ${{secrets.GITHUB_TOKEN}}
                run: |
                    mvn -q -s settings.xml --non-recursive install
                    cd modules/ndopify-cli
                    mvn -q -s ../../settings.xml verify
            -   name: Test the installer
                run: |
                    cd modules/ndopify-cli
                    mkdir -p target/dist
                    cp target/ndopify.jar target/dist/ndopify.jar
                    cp bin/ndopify target/dist/ndopify
                    tar -czf target/ndopify-cli.tar.gz -C target/dist ndopify.jar ndopify
                    prefix="$RUNNER_TEMP/ndopify-cli"
                    NDOPIFY_CLI_URL="file://$PWD/target/ndopify-cli.tar.gz" NDOPIFY_PREFIX="$prefix" sh install.sh
                    NDOPIFY_SERVER_URL=https://api.example.com "$prefix/bin/ndopify" | grep -q '"apiKeyConfigured":false'
            -   name: Add coverage to PR
                id: jacoco
                uses: madrapps/jacoco-report@v1.8.0
                with:
                    paths: |
                        ${{ github.workspace }}/modules/ndopify-cli/target/site/jacoco/jacoco.xml
                    token: ${{ secrets.GITHUB_TOKEN }}
                    min-coverage-overall: 90
                    min-coverage-changed-files: 90
            -   name: Upload JaCoCo Report
                uses: actions/upload-artifact@v7
                with:
                    name: jacoco-report
                    path: modules/ndopify-cli/target/site/jacoco/**/*
```

- [ ] **Step 2: Create the `main` workflow**

Use the structure of `.github/workflows/ndopify-web-main.yml` minus the deploy job:

```yaml
name: ndopify-cli-main

on:
    push:
        branches:
            - main
        paths:
            - 'modules/ndopify-cli/**'
            - '.github/workflows/ndopify-cli-main.yml'
            - '!modules/ndopify-cli/*.md'

permissions:
    contents: write

jobs:
    build:
        runs-on: ubuntu-latest
        steps:
            -   uses: actions/checkout@v7
            -   name: JDK
                uses: actions/setup-java@v6
                with:
                    distribution: 'zulu'
                    java-version: 25
            -   name: Build
                env:
                    GITHUB_TOKEN: ${{secrets.GITHUB_TOKEN}}
                run: |
                    mvn -q -s settings.xml --non-recursive install
                    cd modules/ndopify-cli
                    mvn -q -s ../../settings.xml verify
            -   name: Package the install archive
                run: |
                    cd modules/ndopify-cli
                    mkdir -p target/dist
                    cp target/ndopify.jar target/dist/ndopify.jar
                    cp bin/ndopify target/dist/ndopify
                    tar -czf target/ndopify-cli.tar.gz -C target/dist ndopify.jar ndopify
            -   name: Upload the CLI
                uses: actions/upload-artifact@v7
                with:
                    name: ndopify-cli
                    path: modules/ndopify-cli/target/ndopify-cli.tar.gz
            -   name: Publish the rolling release
                env:
                    GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}
                run: |
                    if ! gh release view ndopify-cli-latest >/dev/null 2>&1; then
                      gh release create ndopify-cli-latest --prerelease --title "Operator CLI (latest)" \
                        --notes "Rolling build of the operator CLI from main." || \
                        gh release view ndopify-cli-latest >/dev/null 2>&1
                    fi
                    gh release upload ndopify-cli-latest modules/ndopify-cli/target/ndopify-cli.tar.gz --clobber
            -   name: Upload JaCoCo Report
                uses: actions/upload-artifact@v7
                with:
                    name: jacoco
                    path: modules/ndopify-cli/target/site/jacoco/**/*
            -   name: Generate JaCoCo Badge
                uses: cicirello/jacoco-badge-generator@v2
                with:
                    generate-branches-badge: false
                    jacoco-csv-file: modules/ndopify-cli/target/site/jacoco/jacoco.csv
                    coverage-badge-filename: ndopify-cli-jacoco.svg
            -   name: Commit the badge (if it changed)
                continue-on-error: true
                run: |
                    if [[ `git status --porcelain` ]]; then
                      git config user.email "actions@github.com"
                      git config user.name "GitHub Actions"
                      git add -A
                      git commit -m "Autogenerated JaCoCo coverage badge"
                      git push
                    fi
```

The `|| gh release view` fallback lets two concurrent `main` builds converge on the same rolling release; the
upload always replaces the asset with the current build.

- [ ] **Step 3: Validate the YAML locally**

Run:
```bash
ruby -ryaml -e 'ARGV.each { |path| YAML.load_file(path); puts "ok #{path}" }' \
  .github/workflows/ndopify-cli-pr.yml .github/workflows/ndopify-cli-main.yml
```
Expected: `ok` for both files. If Ruby is unavailable, `python3 -c "import yaml, sys; [yaml.safe_load(open(p)) for p in sys.argv[1:]]" ...` is the fallback. Also grep the pull-request workflow for `install.sh`, both files for `modules/ndopify-cli/**` and `ndopify-cli-jacoco.svg`, the main workflow for `ndopify-cli-latest` and `ndopify-cli.tar.gz`, and confirm the main workflow has no `deploy` job.

- [ ] **Step 4: Commit**

```bash
git add .github/workflows/ndopify-cli-pr.yml .github/workflows/ndopify-cli-main.yml
git commit -m "ci(cli): publish the one-line install" -m "Refs #610"
```

---

### Task 7: Document the module and keep the root docs within budget

**Files:**
- Create: `modules/ndopify-cli/README.md`
- Create: `modules/ndopify-cli/CLAUDE.md`
- Modify: `README.md`
- Modify: `CLAUDE.md`
- Modify: `.claude/project-profile.md`

**Interfaces:**
- Consumes: the build, output and install contract from Tasks 1–6.
- Produces: the install/configuration/output documentation and the repository module index.

- [ ] **Step 1: Write the module README**

Include the three CI badges (main, pull_request, JaCoCo at `.github/badges/ndopify-cli-jacoco.svg`), a one-paragraph purpose (operator investigation CLI, no Spring, no database, no tenant reads in this slice), and:

- **Install:** one command block and nothing to build:
  ```bash
  curl -fsSL https://raw.githubusercontent.com/wutsi/ndopify-mono/main/modules/ndopify-cli/install.sh | sh
  ```
  Explain that it installs `ndopify` to `~/.local/bin` and its jar to `~/.local/lib/ndopify`, needs `curl` and `tar`, and that `~/.local/bin` must be on `PATH`.
- **Configuration:** `NDOPIFY_SERVER_URL` (required; absolute http(s) URL) and `NDOPIFY_API_KEY` (optional; presence only in this slice).
- **Usage:** `ndopify` (compact JSON) and `ndopify --pretty` (three lines); a bad configuration writes one line to stderr and exits 1; no prompt, pager or colour.
- **Output:** the JSON keys `version`, `serverUrl`, `apiKeyConfigured`; the pretty lines `ndopify <version>`, `server: <url>`, `api key: configured|not configured`.
- **Build & test (contributors):** `cd modules/ndopify-cli && mvn -s ../../settings.xml verify`; `mvn package` writes `target/ndopify.jar`.

- [ ] **Step 2: Write the module `CLAUDE.md`**

State the module's conventions only, under the 16,000-byte module budget:

- Plain Kotlin/JVM: no Spring context, no database, no build dependency on `ndopify-server`.
- Configuration comes from `NDOPIFY_SERVER_URL` and `NDOPIFY_API_KEY` only; never a file, a flag or a default that hides a missing server URL.
- Never retain, print, log or put the key's value in an error; report presence only.
- stdout carries the command's data, stderr one-line errors, exit 0 on success and 1 on failure; no prompt, pager or colour.
- The README's *Install* section is one command; `install.sh` reads the `ndopify-cli-latest` release's `ndopify-cli.tar.gz`, installs under `${NDOPIFY_PREFIX:-$HOME/.local}`, and never edits a shell profile. Keep `install.sh`, the main workflow's archive name and the README command in sync.
- `mvn verify` is the gate; `mvn package` writes `target/ndopify.jar`; tests are plain unit tests with `kotlin.test`.

- [ ] **Step 3: Update the root README**

Change `Early-stage. Six modules exist today` to `Early-stage. Seven modules exist today` and add to the module table:

```markdown
| [ndopify-cli](modules/ndopify-cli)                         | Operator investigation CLI (Kotlin, no Spring): a local configuration check today, read-only searches and reads in the next slices; installed with one command, packaged as an executable jar |
```

- [ ] **Step 4: Update the root `CLAUDE.md` within its budget**

Replace the block from `` `ndopify-mono` is an early-stage monorepo `` through `` Each module has its own `CLAUDE.md`. `` with:

```markdown
`ndopify-mono` is an early-stage monorepo (`com.wutsi.ndopify`); all seven modules are in the root `pom.xml` reactor:

- `ndopify-dto` — shared DTOs/contracts, `com.wutsi.ndopify.<domain>.dto`, no business logic.
- `ndopify-server` — the REST API (Spring Boot), port 8080.
- `ndopify-partner-central` — agent web app (Thymeleaf, French UI), `com.wutsi.ndopify.npc`, port 8081.
- `ndopify-esignature` — signer-facing contract and offer pages (Thymeleaf, French UI), `com.wutsi.ndopify.esignature`,
  port 8083.
- `ndopify-web` — public marketing site (Thymeleaf, French UI), `com.wutsi.ndopify.web`, port 8082.
- `ndopify-web-core` — the infrastructure the three web apps share (`TenantContext`, `TenantFormatter`, REST
  interceptors, `NdTenantClient`, access-token and JWT classes), `com.wutsi.ndopify.web.core`; each app declares its
  beans in `config/WebCoreConfiguration`.
- `ndopify-cli` — the operator's read-only investigation CLI (Kotlin, no Spring), `com.wutsi.ndopify.cli`, packaged
  as an executable jar.

The web apps have no database and call `ndopify-server` over REST; the Spring Boot apps deploy to Heroku, `ndopify-dto`
and `ndopify-web-core` release to GitHub Packages, and each module has its own `CLAUDE.md`. No SDK, admin console or
tracking-server exists yet; do not scaffold one.
```

Also, in the file's *Repository Layout* section, change `- modules/<module>/ — the six modules above.` to
`- modules/<module>/ — the seven modules above.` The two changes together leave the file at 11,991 bytes.

- [ ] **Step 5: Update the project profile**

Under `tracker.story_title.prefixes`, add:

```yaml
      ndopify-cli: cli
```

- [ ] **Step 6: Verify the documentation**

Run:
```bash
wc -c CLAUDE.md
python3 .github/tools/check_agents.py
grep -n 'ndopify-cli' README.md CLAUDE.md .claude/project-profile.md modules/ndopify-cli/README.md modules/ndopify-cli/CLAUDE.md
grep -q 'raw.githubusercontent.com/wutsi/ndopify-mono/main/modules/ndopify-cli/install.sh' modules/ndopify-cli/README.md
grep -q 'releases/download/ndopify-cli-latest/ndopify-cli.tar.gz' modules/ndopify-cli/install.sh
```
Expected: `CLAUDE.md` is at most 12,000 bytes, `check_agents.py` prints no findings, each file names the module, the README's install section contains the single `raw.githubusercontent.com` command, and `install.sh` contains the `ndopify-cli-latest` archive URL. Also run `cd modules/ndopify-cli && mvn -s ../../settings.xml verify` once more.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-cli/README.md modules/ndopify-cli/CLAUDE.md README.md CLAUDE.md .claude/project-profile.md
git commit -m "docs(cli): document the one-line install" -m "Refs #610"
```
