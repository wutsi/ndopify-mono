# Let a coding agent investigate a tenant with the operator CLI — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `ndopify skill install` writes the CLI's embedded `SKILL.md` into the coding-agent skill roots it finds, or into an explicit `--dir` root, so an operator's agent discovers the read-only CLI, its commands and its safety rules — with no network call and no access to the key.

**Architecture:** `ndopify-cli` carries `src/main/resources/skills/ndopify/SKILL.md` inside the shaded jar. `Skill.text()` loads it; `SkillInstall` resolves the roots (an explicit `--dir`, or the existing `~/.claude/skills` and `${XDG_CONFIG_HOME:-$HOME/.config}/opencode/skills`), writes `<root>/ndopify/SKILL.md`, and renders the written paths as JSON or one human line each. `Main.run` gains a `skill install` branch before the configuration check, so the command is local and offline. Tests inject the home directory and the environment and use temporary directories.

**Tech Stack:** Kotlin 2.3.10, JDK 25, Maven (Spring Boot parent), Jackson `ObjectMapper` (inherited from the root POM), `kotlin.test`; no new dependency, no Spring context, no database.

**Spec:** [Story #618](https://github.com/wutsi/ndopify-mono/issues/618) · [PRD-002](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/002-operator-cli/README.md) · [skill-install design](../../../superpowers/specs/2026-12-07-ndopify-cli-skill-install-design.md) · [the key slice plan](611-server-cli-mint-a-revocable-read-only-key-and-verify-it.md) · [the CLI slice plan](610-cli-install-the-operator-cli-and-check-its-configuration.md)

## Global Constraints

- **Scope:** `modules/ndopify-cli` only, plus the PRD-002 note in `docs/prd/002-operator-cli/README.md`. No server, dto, database, workflow, `install.sh` or release-archive change: the skill rides in the existing shaded jar (AC-10).
- **The command:** `ndopify skill install [--dir <path>] [--pretty]`. Without `--dir`, detect the known roots that already exist — `~/.claude/skills` and `${XDG_CONFIG_HOME:-$HOME/.config}/opencode/skills` — and write `<root>/ndopify/SKILL.md` into each. `--dir <path>` is a **skills root**: write `<path>/ndopify/SKILL.md` there only, creating `<path>` and its parents when absent, and do not inspect the known roots. Never create a detected root that does not exist.
- **No harness:** one line on stderr, `ndopify: no coding agent found: pass --dir <skills directory>`, empty stdout, exit 1.
- **Overwrite:** an existing `SKILL.md` is replaced without a prompt; it is a generated artifact owned by the CLI, and a stale one must not survive an upgrade (AC-4).
- **The resource:** `modules/ndopify-cli/src/main/resources/skills/ndopify/SKILL.md`, loaded as the classpath resource `/skills/ndopify/SKILL.md`. English, like the CLI. `Skill.text()` throws `CliException("the ndopify skill is missing from this build: reinstall ndopify")` when the resource is absent, so the CLI still prints one line and never a stack trace.
- **The skill's contract:** frontmatter `name: ndopify` and a `description` that says when to use the CLI; the command reference (`whoami`, `key mint|list|revoke`, `search`, `get`) copied from the merged CLI README, with its entity names, filters, `--limit`, `--offset` and `--pretty`; the investigation loop (prove the key with `whoami`, search narrowly, follow ids with `get`, answer with records and ids); the output contract; and the safety rules — never read, echo, log or paste `NDOPIFY_API_KEY`; never list or page the whole tenant; one tenant per key; no identity documents or signature evidence; no writes; no key command during an investigation (AC-6).
- **Local and offline:** `skill install` neither reads nor validates `NDOPIFY_SERVER_URL`/`NDOPIFY_API_KEY` and makes no network call. Bare `ndopify` and `--pretty` keep the configuration check exactly as it is (AC-7, AC-11).
- **Output contract:** on success, stdout is one compact JSON object `{"installed":["<absolute path>", …]}` in detection order, or with `--pretty` one `installed: <path>` line per path; stderr is empty; exit 0. A usage or I/O error writes exactly one `ndopify: …` line to stderr, leaves stdout empty, prints no stack trace and exits 1 (API-1, API-3, SEC-5).
- **Messages (copy verbatim):** `no coding agent found: pass --dir <skills directory>`; `missing command: skill install`; `unknown command: <args joined by a space>`; `missing --dir: the harness skills directory`; `duplicate option: --dir`; `duplicate option: --pretty`; `unknown option: <arg>`; `could not install the skill in <path>: <reason>`.
- **Secret handling:** the install output and errors carry paths only; a sentinel `NDOPIFY_API_KEY` must never reach stdout or stderr, and the skill never teaches a command that reads or prints the key (SEC-4, TRUST-5, PRIV-13).
- **Test seam:** `Main.run` takes `home: Path = Path.of(System.getProperty("user.home"))` as its last parameter and `SkillInstall.roots(explicitDir, home, environment)` takes both, so every test uses a temporary directory and a supplied environment. No test touches the real `$HOME` or a real harness root.
- **Tests:** `kotlin.test` assertions, plain unit tests, `kotlin.test.assertFailsWith` for failures, synthetic fixtures only, no network (TDD-1, TDD-2, TDD-3, PRIV-19).
- **Docs:** the module README documents the command and the `--dir` root shape; the module `CLAUDE.md` gains the rule that a command change updates the skill and stays within its 16,000-byte budget; the root `CLAUDE.md` is untouched; PRD-002 carries the agent-access note (AC-12). `python3 .github/tools/check_agents.py` is the gate (DOC-3, DOC-7).
- **Rule IDs this change commits to:** `SOC-1`, `SOC-2`, `KISS-1`, `KISS-5`, `YAGNI-1`, `TDD-1`, `TDD-2`, `TDD-3`, `DOC-2`, `DOC-3`, `DOC-7`, `BIND-1`, `API-1`, `API-3`, `SEC-4`, `SEC-5`, `TRUST-5`, `PRIV-2`, `PRIV-13`, `PRIV-19`.
- **Verification:** `cd modules/ndopify-cli && mvn -s ../../settings.xml verify`; `python3 .github/tools/check_agents.py`; `wc -c modules/ndopify-cli/CLAUDE.md`; the packaging and run-from-jar checks in Task 4.

## Review Focus

- **The key's value reaching a stream.** The command prints paths, never the environment; a later refactor could print
  the home or an error's cause. Task 3's sentinel test covers the success, no-harness and I/O-failure paths, and the
  skill's safety text is pinned by Task 1.
- **The skill inviting bulk extraction.** A skill that lists entities without a limit invites a whole-tenant dump.
  Task 1 pins the small-limit, narrow-filter, never-page-the-whole-tenant sentences.
- **The skill drifting from the merged command grammar.** #611 and #612 fix the command set before this plan runs.
  Task 1 copies the command reference from the merged README and pins the top-level commands; Task 4's module rule
  requires the skill to change with a command.
- **Detection writing outside a known root, or creating one.** Without `--dir`, only existing directories are used.
  Task 2 pins the two-root detection, the XDG fallback and the no-root error; every test uses a temporary home.
- **`--dir` treated as the skill's own directory instead of a skills root.** That would write
  `<dir>/ndopify/SKILL.md` when the operator meant `<dir>/SKILL.md`, or the reverse. The plan fixes the root semantics;
  Task 2 and Task 3 pin the resulting path.
- **`skill install` requiring configuration or making a network call.** It must work with the environment empty.
  Task 3 calls it with `emptyMap()` and the module README says it is local.
- **An existing skill surviving an upgrade or a write failure printing a stack trace.** Task 2 overwrites and pins the
  one-line I/O error; Task 3 pins the exit code and the empty stdout.
- **The resource missing from the shaded jar.** Task 4 unzips the built jar and runs the command from it; a resource
  that only exists on the test classpath would pass the unit tests and fail an operator.
- **The output contract drifting.** Task 2 pins the exact JSON key and the exact `installed: <path>` line; Task 3 pins
  one path per detected root and stdout empty on every failure.
- **The documentation budget and the PRD note.** Task 4 measures the module `CLAUDE.md`, runs `check_agents.py`, and
  greps the PRD note; a stale "the one flag" sentence in the Layout rule is corrected there, not extended.

## File Structure

**Create**
- `modules/ndopify-cli/src/main/resources/skills/ndopify/SKILL.md` — the embedded skill.
- `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Skill.kt` — `Skill.text()`, the resource loader.
- `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/SkillInstall.kt` — root resolution, writing and rendering.
- `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/SkillTest.kt` — the resource contract.
- `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/SkillInstallTest.kt` — roots, writes and output.

**Modify**
- `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt` — the `skill` dispatch and the `home` parameter.
- `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt` — the command's end-to-end cases.
- `modules/ndopify-cli/README.md` — the *Agent skill* section.
- `modules/ndopify-cli/CLAUDE.md` — the drift rule and the corrected Layout sentence.
- `docs/prd/002-operator-cli/README.md` — the agent-access note in §3, §5 and §9 decision 3.

---

### Task 1: Embed the skill and pin its contract (ndopify-cli)

**Files:**
- Create: `modules/ndopify-cli/src/main/resources/skills/ndopify/SKILL.md`
- Create: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Skill.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/SkillTest.kt`

**Interfaces:**
- Consumes: `CliException` from #611 (the CLI's one-line error type, defined beside `ApiClient`).
- Produces: `object Skill { fun text(): String }`, loading the classpath resource `/skills/ndopify/SKILL.md`; the
  absent-resource message is `the ndopify skill is missing from this build: reinstall ndopify`.

- [ ] **Step 1: Write the failing resource test**

```kotlin
package com.wutsi.ndopify.cli

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SkillTest {
    private val text = Skill.text()

    @Test
    fun `the skill names itself and when to use it`() {
        assertTrue(text.startsWith("---\n"))
        assertTrue(text.contains("\nname: ndopify\n"))
        assertTrue(text.contains("\ndescription: "))
        assertTrue(text.contains("ndopify"))
    }

    @Test
    fun `the command reference names every command the CLI offers`() {
        listOf("ndopify whoami", "ndopify search", "ndopify get", "ndopify key").forEach {
            assertTrue(text.contains(it), "missing command: $it")
        }
        listOf("--limit", "--offset", "--pretty").forEach {
            assertTrue(text.contains(it), "missing flag: $it")
        }
    }

    @Test
    fun `the investigation loop proves the key, searches narrowly, follows ids and answers with ids`() {
        listOf("whoami", "search", "get", "ids", "narrow").forEach {
            assertTrue(text.contains(it), "missing loop step: $it")
        }
    }

    @Test
    fun `the safety rules forbid the key, bulk extraction, identity and writes`() {
        assertTrue(text.contains("Never read, echo, log or paste"))
        assertTrue(text.contains("whole tenant"))
        assertTrue(text.contains("one tenant per key", ignoreCase = true))
        assertTrue(text.contains("identity documents"))
        assertTrue(text.contains("signature evidence"))
        assertTrue(text.contains("read-only"))
        assertTrue(text.contains("no write command"))
        assertFalse(text.contains("echo \$NDOPIFY_API_KEY"))
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml test -Dtest=SkillTest`
Expected: FAIL — `Skill` is unresolved.

- [ ] **Step 3: Write the embedded skill**

Write `modules/ndopify-cli/src/main/resources/skills/ndopify/SKILL.md`. The command reference must match the **merged**
#611/#612 `modules/ndopify-cli/README.md`: copy its `whoami`, `key`, `search` and `get` command lines, its entity names,
its filters and its flags into the corresponding sections below, keeping every heading, the frontmatter and the safety
sentences verbatim (the test in Step 1 pins them; the entity names and filters are not pinned, because #612 owns
them).

```markdown
---
name: ndopify
description: Answer questions about a tenant's ndopify data (mandates, offers, listings, matches, visits, contracts, parties, customers, agents, users, assignments) with the read-only ndopify CLI. Use when the operator asks what a tenant's records say and the CLI is installed.
---

# Investigate a tenant with the ndopify CLI

`ndopify` is the read-only CLI for the ndopify API. It prints JSON on standard output and has no write command.

## Configuration

The operator sets two environment variables:

- `NDOPIFY_SERVER_URL` — the API base URL.
- `NDOPIFY_API_KEY` — the key, shaped `ndk_<tenantId>.<secret>`.

The key selects one tenant. Never read, echo, log or paste its value: the CLI reads it from the environment, so no
command line needs it.

## Prove the key first

Run `ndopify whoami` before anything else. It prints the key's user, tenant, scope and expiry. Stop and tell the
operator when the key is expired, revoked, scoped to another tenant, or its user is no longer an admin.

## Search and read

- `ndopify search <entity> --limit <n> --offset <n> [filters]` finds records. Pass a small `--limit` (10–20) and the
  narrowest filters that answer the question; never list or page the whole tenant.
- `ndopify get <entity> <id>` reads one record by id.
- `--pretty` prints a human form; the default compact JSON is the one to parse.
- Entities: agents, parties, customers, users, mandates, assignments, listings, matches, visits, offers, contracts;
  each entity's `search` filters are the ones the installed CLI documents. Use those names, not a guess.

## Answer

Follow ids: search, then `get` each record you cite. Answer with the records and their ids, quoting only the fields the
question needs; do not paste a whole record when one field answers it.

## Safety

- Read-only: never attempt a write; there is no write command.
- One tenant per key: never try to read another tenant.
- Never list or page the whole tenant; narrow filters and small limits are the rule, not a suggestion.
- Never read, echo, log or paste `NDOPIFY_API_KEY`. It is already in the environment.
- No identity documents, signature evidence, payment methods or document contents: they are out of scope; stop and tell
  the operator when the question needs them.
- Do not mint, list or revoke keys during an investigation. `ndopify key …` is an operator action, not part of
  answering a question; ask the operator to run it.

## Output and errors

Standard output is one compact JSON object by default. A failure writes exactly one `ndopify: …` line to standard error
and exits 1. There is no prompt, pager or colour; parse the JSON or print it.
```

- [ ] **Step 4: Implement `Skill.kt`**

```kotlin
package com.wutsi.ndopify.cli

import java.nio.charset.StandardCharsets

/**
 * The agent skill embedded in the CLI jar.
 *
 * The shaded jar carries `/skills/ndopify/SKILL.md`; [text] returns it so `skill install` writes the same instructions
 * the installed CLI was built with. A missing resource is a broken build, reported as one line like any other
 * [CliException], never a stack trace.
 */
object Skill {
    private const val RESOURCE = "/skills/ndopify/SKILL.md"

    /** The embedded `SKILL.md`, or [CliException] when the jar was built without it. */
    fun text(): String = Skill::class.java.getResourceAsStream(RESOURCE)
        ?.bufferedReader(StandardCharsets.UTF_8)
        ?.use { it.readText() }
        ?: throw CliException("the ndopify skill is missing from this build: reinstall ndopify")
}
```

- [ ] **Step 5: Run the test to verify it passes**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml test -Dtest=SkillTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-cli/src/main/resources/skills/ndopify/SKILL.md \
  modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Skill.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/SkillTest.kt
git commit -m "feat(cli): embed the operator agent skill" -m "Refs #618"
```

---

### Task 2: Resolve the roots and write the skill (ndopify-cli)

**Files:**
- Create: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/SkillInstall.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/SkillInstallTest.kt`

**Interfaces:**
- Consumes: `CliException` from #611.
- Produces:
  - `object SkillInstall` with
    `fun roots(explicitDir: String?, home: java.nio.file.Path, environment: Map<String, String>): List<java.nio.file.Path>`,
    `fun write(roots: List<java.nio.file.Path>, text: String): List<java.nio.file.Path>`,
    `fun json(paths: List<java.nio.file.Path>): String`,
    `fun pretty(paths: List<java.nio.file.Path>): String`.
  - `roots` returns the explicit path alone when `explicitDir != null`; otherwise the known roots that are
    directories, in the order `home/.claude/skills`, then the OpenCode root; throws
    `CliException("no coding agent found: pass --dir <skills directory>")` when none exists.
  - `write` creates `<root>/ndopify/`, overwrites `<root>/ndopify/SKILL.md`, and returns the absolute normalised
    paths in input order; an `IOException` becomes
    `CliException("could not install the skill in <path>: <reason>")`.
  - `json` returns `{"installed":["<path>", …]}`; `pretty` returns one `installed: <path>` line per path, no trailing
    newline.

- [ ] **Step 1: Write the failing installer tests**

```kotlin
package com.wutsi.ndopify.cli

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SkillInstallTest {
    private val home: Path = Files.createTempDirectory("ndopify-home")

    @Test
    fun `roots - only the known roots that exist`() {
        Files.createDirectories(home.resolve(".claude/skills"))

        assertEquals(listOf(home.resolve(".claude/skills")), SkillInstall.roots(null, home, emptyMap()))
    }

    @Test
    fun `roots - two existing roots keep their order`() {
        Files.createDirectories(home.resolve(".claude/skills"))
        Files.createDirectories(home.resolve(".config/opencode/skills"))

        assertEquals(
            listOf(home.resolve(".claude/skills"), home.resolve(".config/opencode/skills")),
            SkillInstall.roots(null, home, emptyMap()),
        )
    }

    @Test
    fun `roots - an absolute XDG config home replaces the default config path`() {
        val xdg = Files.createTempDirectory("ndopify-xdg")
        Files.createDirectories(xdg.resolve("opencode/skills"))

        assertEquals(
            listOf(xdg.resolve("opencode/skills")),
            SkillInstall.roots(null, home, mapOf("XDG_CONFIG_HOME" to xdg.toString())),
        )
    }

    @Test
    fun `roots - a blank or relative XDG config home falls back to home`() {
        Files.createDirectories(home.resolve(".config/opencode/skills"))

        assertEquals(
            listOf(home.resolve(".config/opencode/skills")),
            SkillInstall.roots(null, home, mapOf("XDG_CONFIG_HOME" to "relative/path")),
        )
        assertEquals(
            listOf(home.resolve(".config/opencode/skills")),
            SkillInstall.roots(null, home, mapOf("XDG_CONFIG_HOME" to " ")),
        )
    }

    @Test
    fun `roots - no known root names --dir`() {
        val ex = assertFailsWith<CliException> { SkillInstall.roots(null, home, emptyMap()) }

        assertEquals("no coding agent found: pass --dir <skills directory>", ex.message)
    }

    @Test
    fun `roots - an explicit directory is the only root`() {
        Files.createDirectories(home.resolve(".claude/skills"))
        val explicit = home.resolve("custom/skills")

        assertEquals(listOf(explicit), SkillInstall.roots(explicit.toString(), home, emptyMap()))
    }

    @Test
    fun `write - creates the skill directory, overwrites and returns absolute paths`() {
        val root = home.resolve("skills")

        val first = SkillInstall.write(listOf(root), "one")
        val second = SkillInstall.write(listOf(root), "two")

        assertEquals(first, second)
        assertEquals("two", Files.readString(root.resolve("ndopify/SKILL.md")))
        assertTrue(second.single().isAbsolute)
        assertEquals(root.resolve("ndopify/SKILL.md").toAbsolutePath(), second.single())
    }

    @Test
    fun `write - every root gets the file in order`() {
        val first = home.resolve("a")
        val second = home.resolve("b")

        val paths = SkillInstall.write(listOf(first, second), "skill")

        assertEquals(
            listOf(
                first.resolve("ndopify/SKILL.md").toAbsolutePath(),
                second.resolve("ndopify/SKILL.md").toAbsolutePath(),
            ),
            paths,
        )
        assertEquals("skill", Files.readString(paths[1]))
    }

    @Test
    fun `write - an impossible target is one message naming the path`() {
        val blocked = Files.writeString(home.resolve("blocked"), "file")
        val expected = blocked.resolve("ndopify/SKILL.md").toAbsolutePath()

        val ex = assertFailsWith<CliException> { SkillInstall.write(listOf(blocked), "x") }

        assertTrue(ex.message!!.startsWith("could not install the skill in $expected: "))
    }

    @Test
    fun `json and pretty - the contract`() {
        val paths = listOf(
            home.resolve("a/SKILL.md").toAbsolutePath(),
            home.resolve("b/SKILL.md").toAbsolutePath(),
        )

        assertEquals("""{"installed":["${paths[0]}","${paths[1]}"]}""", SkillInstall.json(paths))
        assertEquals("installed: ${paths[0]}\ninstalled: ${paths[1]}", SkillInstall.pretty(paths))
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml test -Dtest=SkillInstallTest`
Expected: FAIL — `SkillInstall` is unresolved.

- [ ] **Step 3: Implement `SkillInstall.kt`**

```kotlin
package com.wutsi.ndopify.cli

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption

/**
 * Installs the embedded agent skill into coding-agent skill roots.
 *
 * A root is a skills directory such as `~/.claude/skills`; each installed file is `<root>/ndopify/SKILL.md`. Without
 * an explicit root only the known roots that already exist are used, so installing never creates a harness directory
 * the operator does not have. An explicit root is created, because the operator chose it.
 */
object SkillInstall {
    private const val SKILL_DIRECTORY = "ndopify"
    private const val FILE = "SKILL.md"
    private const val XDG_CONFIG_HOME = "XDG_CONFIG_HOME"
    private val mapper = jacksonObjectMapper()

    /** The explicit root alone, or the known roots that exist; [CliException] names `--dir` when none exists. */
    fun roots(explicitDir: String?, home: Path, environment: Map<String, String>): List<Path> {
        if (explicitDir != null) {
            return listOf(Path.of(explicitDir))
        }
        val configHome = environment[XDG_CONFIG_HOME]
            ?.takeIf { it.isNotBlank() }
            ?.let { Path.of(it) }
            ?.takeIf { it.isAbsolute }
            ?: home.resolve(".config")
        return listOf(home.resolve(".claude/skills"), configHome.resolve("opencode/skills"))
            .filter { Files.isDirectory(it) }
            .ifEmpty { throw CliException("no coding agent found: pass --dir <skills directory>") }
    }

    /** Writes [text] as `<root>/ndopify/SKILL.md` for each root and returns the written paths. */
    fun write(roots: List<Path>, text: String): List<Path> = roots.map { root ->
        val path = root.resolve(SKILL_DIRECTORY).resolve(FILE).toAbsolutePath().normalize()
        try {
            Files.createDirectories(path.parent)
            Files.writeString(
                path,
                text,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
            )
        } catch (ex: IOException) {
            throw CliException("could not install the skill in $path: ${ex.message ?: ex::class.simpleName}")
        }
        path
    }

    /** The compact JSON form: one object whose `installed` array lists the written paths in order. */
    fun json(paths: List<Path>): String =
        mapper.writeValueAsString(linkedMapOf("installed" to paths.map { it.toString() }))

    /** The human form: one `installed: <path>` line per path, no trailing newline. */
    fun pretty(paths: List<Path>): String = paths.joinToString("\n") { "installed: $it" }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml test -Dtest=SkillInstallTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/SkillInstall.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/SkillInstallTest.kt
git commit -m "feat(cli): install the embedded skill into agent roots" -m "Refs #618"
```

---

### Task 3: Dispatch `ndopify skill install` (ndopify-cli)

**Files:**
- Modify: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt`

**Interfaces:**
- Consumes: `Skill.text()`, `SkillInstall.roots/write/json/pretty`.
- Produces: `Main.run` with `home: Path = Path.of(System.getProperty("user.home"))` as its **last** parameter, after
  `version` and every parameter #611 introduced; it dispatches `skill install` before the configuration check and
  returns 0 or 1. The `skill` branch never reads `NDOPIFY_SERVER_URL` or `NDOPIFY_API_KEY`.

- [ ] **Step 1: Extend the test helper and write the failing command cases**

In `MainTest`, add `home: Path = Files.createTempDirectory("ndopify-home")` to the private `run` helper and pass it as
`Main.run`'s last argument. Keep every existing case unchanged. Add:

```kotlin
@Test
fun `skill install - detection writes the skill and prints the installed path`() {
    val home = Files.createTempDirectory("ndopify-home")
    Files.createDirectories(home.resolve(".claude/skills"))
    val path = home.resolve(".claude/skills/ndopify/SKILL.md").toAbsolutePath()

    val (code, out, err) = run(args = arrayOf("skill", "install"), environment = emptyMap(), home = home)

    assertEquals(0, code)
    assertEquals("""{"installed":["$path"]}""" + "\n", out)
    assertEquals("", err)
    assertEquals(Skill.text(), Files.readString(path))
}

@Test
fun `skill install - --dir creates the root and --pretty prints one line per path`() {
    val home = Files.createTempDirectory("ndopify-home")
    val root = home.resolve("agent/skills")
    val path = root.resolve("ndopify/SKILL.md").toAbsolutePath()

    val (code, out, err) = run(
        args = arrayOf("skill", "install", "--dir", root.toString(), "--pretty"),
        environment = emptyMap(),
        home = home,
    )

    assertEquals(0, code)
    assertEquals("installed: $path\n", out)
    assertEquals("", err)
    assertEquals(Skill.text(), Files.readString(path))
}

@Test
fun `skill install - no harness is one line naming --dir`() {
    val home = Files.createTempDirectory("ndopify-home")
    val secret = "ndk_1.${"A".repeat(43)}"

    val (code, out, err) = run(
        args = arrayOf("skill", "install"),
        environment = mapOf("NDOPIFY_API_KEY" to secret),
        home = home,
    )

    assertEquals(1, code)
    assertEquals("", out)
    assertEquals("ndopify: no coding agent found: pass --dir <skills directory>\n", err)
    assertFalse(err.contains(secret))
}

@Test
fun `skill install - usage errors are one line on stderr`() {
    val home = Files.createTempDirectory("ndopify-home")
    val cases = listOf(
        arrayOf("skill") to "missing command: skill install",
        arrayOf("skill", "remove") to "unknown command: skill remove",
        arrayOf("skill", "install", "--dir") to "missing --dir: the harness skills directory",
        arrayOf("skill", "install", "--nope") to "unknown option: --nope",
        arrayOf("skill", "install", "--dir", "a", "--dir", "b") to "duplicate option: --dir",
        arrayOf("skill", "install", "--pretty", "--pretty") to "duplicate option: --pretty",
    )

    cases.forEach { (args, message) ->
        val (code, out, err) = run(args = args, environment = emptyMap(), home = home)
        assertEquals(1, code, args.joinToString(" "))
        assertEquals("", out)
        assertEquals("ndopify: $message\n", err)
    }
}

@Test
fun `skill install - a sentinel key never reaches the output`() {
    val home = Files.createTempDirectory("ndopify-home")
    Files.createDirectories(home.resolve(".claude/skills"))
    val secret = "ndk_1.${"A".repeat(43)}"

    val (code, out, err) = run(
        args = arrayOf("skill", "install", "--pretty"),
        environment = mapOf("NDOPIFY_API_KEY" to secret),
        home = home,
    )

    assertEquals(0, code)
    assertFalse(out.contains(secret))
    assertFalse(err.contains(secret))
}

@Test
fun `skill install - an I/O failure is one line and no stdout`() {
    val home = Files.createTempDirectory("ndopify-home")
    val blocked = Files.writeString(home.resolve("blocked"), "file")
    val secret = "ndk_1.${"A".repeat(43)}"

    val (code, out, err) = run(
        args = arrayOf("skill", "install", "--dir", blocked.toString()),
        environment = mapOf("NDOPIFY_API_KEY" to secret),
        home = home,
    )

    assertEquals(1, code)
    assertEquals("", out)
    assertTrue(err.startsWith("ndopify: could not install the skill in "))
    assertFalse(err.contains("Exception"))
    assertFalse(err.contains(secret))
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml test -Dtest=MainTest`
Expected: FAIL — `skill` is an unknown option / `Main.run` has no `home` parameter.

- [ ] **Step 3: Implement the dispatch**

In `Main.run`, add `home: Path = Path.of(System.getProperty("user.home"))` as the **last** parameter, after `version`
and every parameter #611 introduced, and before the existing flag parsing:

```kotlin
if (args.firstOrNull() == "skill") {
    return installSkill(args, environment, out, err, home)
}
```

Add the private branch:

```kotlin
private fun installSkill(
    args: Array<String>,
    environment: Map<String, String>,
    out: PrintStream,
    err: PrintStream,
    home: Path,
): Int = try {
    if (args.size < 2) {
        throw CliException("missing command: skill install")
    }
    if (args[1] != "install") {
        throw CliException("unknown command: ${args.joinToString(" ")}")
    }
    var pretty = false
    var dir: String? = null
    var index = 2
    while (index < args.size) {
        when (args[index]) {
            "--pretty" -> {
                if (pretty) throw CliException("duplicate option: --pretty")
                pretty = true
            }
            "--dir" -> {
                if (dir != null) throw CliException("duplicate option: --dir")
                dir = args.getOrNull(++index)?.takeIf { it.isNotBlank() }
                    ?: throw CliException("missing --dir: the harness skills directory")
            }
            else -> throw CliException("unknown option: ${args[index]}")
        }
        index++
    }
    val paths = SkillInstall.write(SkillInstall.roots(dir, home, environment), Skill.text())
    out.println(if (pretty) SkillInstall.pretty(paths) else SkillInstall.json(paths))
    0
} catch (ex: CliException) {
    err.println("ndopify: ${ex.message}")
    1
}
```

Update `Main`'s KDoc: bare `ndopify` prints the JSON check, `--pretty` the three lines, `skill install` writes the
embedded skill, and the other commands are #611's/#612's.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml test -Dtest=MainTest,SkillTest,SkillInstallTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt \
  modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt
git commit -m "feat(cli): dispatch skill install" -m "Refs #618"
```

---

### Task 4: Document the command, record the PRD note, verify packaging (ndopify-cli, docs)

**Files:**
- Modify: `modules/ndopify-cli/README.md`
- Modify: `modules/ndopify-cli/CLAUDE.md`
- Modify: `docs/prd/002-operator-cli/README.md`

**Interfaces:**
- Consumes: the command, output and root semantics from Tasks 2–3.
- Produces: the operator-facing documentation, the module drift rule and the PRD's agent-access note.

- [ ] **Step 1: Add the *Agent skill* section to the module README**

After the existing *Output* section, add:

```markdown
## Agent skill

`ndopify skill install` writes the CLI's `SKILL.md` into the coding-agent skill roots it finds:

- `~/.claude/skills` (Claude Code)
- `${XDG_CONFIG_HOME:-$HOME/.config}/opencode/skills` (OpenCode)

Each existing root gets `<root>/ndopify/SKILL.md`; an existing file is replaced, because the skill is a generated
artifact owned by the CLI. `--dir <skills-directory>` installs under that root only, creating it when needed, and skips
detection. When no root is found, the command writes one `ndopify: …` line to standard error naming `--dir` and exits 1.

```bash
ndopify skill install
ndopify skill install --pretty
ndopify skill install --dir ~/.config/other-agent/skills
```

The default output is `{"installed":["<absolute path>", …]}`; `--pretty` prints `installed: <path>` per path. The
command is local: it needs no `NDOPIFY_SERVER_URL` and makes no network call. The skill teaches an agent the read-only
commands and the safety rules, and never reads or prints the key.
```

Keep the three CI badges and the *Install* section untouched.

- [ ] **Step 2: Add the module rule and correct the Layout sentence**

In `modules/ndopify-cli/CLAUDE.md`, add under *Rules*:

```markdown
- **The agent skill:** `skill install` writes the embedded `src/main/resources/skills/ndopify/SKILL.md`; a change to a
  command, its flags or its entity names updates that file in the same change. The skill is English and states the
  read-only, one-tenant, no-bulk-extraction and no-key rules.
```

If the merged *Layout* rule still says `Main.run` parses the one flag, replace that clause with the command line it now
parses (the check, `whoami`, `key`, `search`, `get`, `skill`). Keep the file within its 16,000-byte budget.

- [ ] **Step 3: Record the agent-access note in PRD-002**

In `docs/prd/002-operator-cli/README.md`:

- After the §3 *Non-goals* paragraph, add:

  ```markdown
  > **Agent access (2026-12-07):** the operator's own coding agent may drive the read-only CLI (data flow (a), story
  > #618); the product's AI assistant remains a non-goal.
  ```

- In §5 *Out of scope*, change `agent access (the AI assistant)` to
  `agent access for the product's AI assistant (the operator's own coding agent is covered by the note in §3)`.
- In §9 decision 3, append to the *Why* cell: `the product's AI assistant is deferred; the operator's own coding agent
  is covered by the §3 note (story #618)`.

- [ ] **Step 4: Verify the full module and the packaged jar**

```bash
cd modules/ndopify-cli
mvn -s ../../settings.xml verify
unzip -l target/ndopify.jar | grep -F 'skills/ndopify/SKILL.md'
tmp=$(mktemp -d)
env -u NDOPIFY_SERVER_URL -u NDOPIFY_API_KEY java -jar target/ndopify.jar skill install --dir "$tmp/skills"
test -f "$tmp/skills/ndopify/SKILL.md"
cd ../..
python3 .github/tools/check_agents.py
wc -c modules/ndopify-cli/CLAUDE.md
grep -n 'Agent access (2026-12-07)' docs/prd/002-operator-cli/README.md
```

Expected: `mvn verify` passes; the jar lists `skills/ndopify/SKILL.md`; the run prints
`{"installed":["<tmp>/skills/ndopify/SKILL.md"]}` with no configuration set; the file exists; `check_agents.py`
prints no finding; the module `CLAUDE.md` is at most 16,000 bytes; the PRD grep finds the note.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/README.md modules/ndopify-cli/CLAUDE.md docs/prd/002-operator-cli/README.md
git commit -m "docs(cli): document the agent skill install" -m "Refs #618"
```

---

## Self-review

- **Spec coverage:** the command, its detection and `--dir` roots, the no-root error, the overwrite, the JSON and
  pretty outputs, the usage errors, the embedded resource and its frontmatter/safety content, the no-config/no-network
  rule, the packaging, the module drift rule and the PRD note each map to a task (Tasks 1–4).
- **AC coverage:** AC-1/2 → Task 2's `roots` tests and Task 3's command cases; AC-3/4/5 → Task 2's writes and Task 3's
  `--dir` case; AC-6 → Task 1; AC-7 → Task 3's `emptyMap()` cases; AC-8 → Task 3's sentinel case; AC-9 → Task 3's
  usage cases; AC-10 → Task 4's jar check; AC-11 → the untouched `MainTest` cases; AC-12 → Task 4's PRD note.
- **Type consistency:** `Skill.text()`, `SkillInstall.roots/write/json/pretty` and `CliException` are used with the
  same signatures in Tasks 1–3; `Main.run`'s `home` is the last parameter, so #611's positional calls keep compiling.
- **Review Focus:** each line has a task — the sentinel (Task 3), the bulk-extraction text (Task 1), the drift rule
  (Tasks 1 and 4), detection (Task 2), `--dir` (Tasks 2–3), no config (Task 3), overwrite/I/O (Tasks 2–3), the jar
  (Task 4), the output contract (Tasks 2–3) and the docs budget (Task 4).
- **Proportion:** the plan names the interfaces, the exact messages, the outputs and the tests; the skill's final
  command reference is the merged #611/#612 README's, as the design record leaves to the builder.
