# Support `--help` for the CLI and each command — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `ndopify --help` and `ndopify <command> --help` print the command reference — the commands and global options, and each command's usage, options and one example — on standard output with exit code 0, on a machine with no `NDOPIFY_SERVER_URL` and no API key.

**Architecture:** A new `Help` object beside `Main` renders the top-level help, the two family helps (`key`, `skill`) and one help per leaf command; its entity and filter reference is rendered from `Entities.ALL`, the existing registry, so it cannot drift from the code. `Main.run` checks for `--help` before it dispatches anything — before the `skill` branch and the configuration check — so help reads no environment, prompts for no password and makes no HTTP call. The README and the embedded agent skill document the flag, and a test reads both files to fail when a command, entity or filter disappears from them.

**Tech Stack:** Kotlin 2.3.10, JDK 25, Maven (Spring Boot parent), `kotlin.test`; no new dependency, no Spring context, no network.

**Spec:** [Story #634](https://github.com/wutsi/ndopify-mono/issues/634) · [PRD-002 — Operator investigation CLI](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/002-operator-cli/README.md) · [module instructions](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-cli/CLAUDE.md)

## Global Constraints

- **Scope:** `modules/ndopify-cli` only — a new `Help.kt`, its test, `Main.kt`, `MainTest.kt`, `README.md`, `src/main/resources/skills/ndopify/SKILL.md` and `CLAUDE.md`. No server, `ndopify-dto`, `install.sh`, release-archive or workflow change; no command's behaviour, flags or existing output changes (AC-8).
- **Triggers:** `--help` is the only help trigger. It wins wherever it appears in the argument list; the tokens before it select the help — empty or `--pretty` → top-level, `whoami`, `key`, `key mint|list|revoke`, `search`, `get`, `skill`, `skill install` — and an unrecognised prefix prints the top-level help. `-h`, `help`, `--version`, man pages, shell completion and per-entity help pages are not built (YAGNI-1).
- **Streams and exit code:** help is written to standard output as the command's data, standard error stays empty, the exit code is 0, there is no `ndopify: …` line, no colour, no pager, no standard-input read, and no trailing blank line (the caller's `println` adds the one newline).
- **Local:** help reads neither `NDOPIFY_SERVER_URL` nor `NDOPIFY_API_KEY`, prompts for no password and makes no HTTP call. It is decided in `Main.run` before the `skill` branch, the configuration check, `KeyCommands`, `ReadParser` and any `PasswordReader`; a test passes an empty environment and a `PasswordReader` that fails when called (AC-4).
- **Top-level copy:** names every command surface — the bare check, `whoami`, `key mint`, `key list`, `key revoke`, `search`, `get`, `skill install` — the global options `--help` and `--pretty`, and the environment variables `NDOPIFY_SERVER_URL` and `NDOPIFY_API_KEY` (AC-1).
- **Per-command copy:** each leaf help has a one-line purpose, a `Usage:` block with the exact command grammar, an `Options:` block naming every option or positional, and an `Example:` line with a runnable command (AC-2). The family helps (`ndopify key --help`, `ndopify skill --help`) list their subcommands and one example.
- **Entity reference:** `search --help` renders every searchable entity and its filters from `Entities.ALL`, marking a repeatable filter with a trailing `*`; `get --help` renders every gettable entity from `Entities.ALL` and names the non-gettable ones. The entity lists are never typed twice (DRY-1, AC-6).
- **English, plain text:** the CLI is an internal English tool (PRD-002); the help is English and uses no French surface strings.
- **No secret:** the help output never contains the value of `NDOPIFY_API_KEY`; a sentinel test pins it (SEC-4).
- **Docs in the same change:** `README.md` shows `ndopify --help` and `ndopify <command> --help` in *Usage*; the embedded `SKILL.md` tells the agent help is available without configuration; the module `CLAUDE.md` rule requires a command, flag or entity change to update the help with the README and the skill (DOC-3, DOC-7, AC-7). `modules/ndopify-cli/CLAUDE.md` is 3,778 B today and must stay under 16,000 B.
- **Tests:** `kotlin.test` assertions only, plain unit tests, synthetic fixtures, no network, no real `$HOME`, no real terminal (TDD-3, PRIV-19). Write the failing test first (TDD-1); assert through the public surface — `Help`'s renderers, `Main.run` — never a private helper (TDD-2).
- **KDoc:** `Help` and the changed `Main.run` carry KDoc saying what they are for and the non-obvious rule (`--help` decided before any configuration read, entity lists from `Entities.ALL`) (DOC-2).
- **Rule IDs this change commits to:** `SOC-1`, `SOC-2`, `DRY-1`, `KISS-1`, `KISS-2`, `YAGNI-1`, `TDD-1`, `TDD-2`, `TDD-3`, `DOC-2`, `DOC-3`, `DOC-6`, `DOC-7`, `BIND-1`, `API-1`, `API-3`, `SEC-4`, `SEC-5`, `PRIV-19`.
- **Verification:** `cd modules/ndopify-cli && mvn -s ../../settings.xml verify` (ktlint, tests, JaCoCo gate); `mvn -s ../../settings.xml package` then `env -u NDOPIFY_SERVER_URL -u NDOPIFY_API_KEY bin/ndopify --help` and `… search --help`; `python3 .github/tools/check_agents.py` (DOC-7 binding); `wc -c modules/ndopify-cli/CLAUDE.md`.

## Review Focus

- **Help reading the environment or prompting.** An interception placed after the configuration check, inside `KeyCommands`, or inside `ReadParser` still prints help but fails on an unconfigured machine or asks for a password. Task 2 calls `Main.run` with `emptyMap()` and a `PasswordReader` that throws.
- **The key's value reaching the output.** A help renderer that echoes the environment, or a later refactor that prints it "for diagnostics". Task 2's sentinel case covers the top-level and a command help with a key present.
- **The entity reference drifting from the code.** A hand-typed entity or filter table in `Help.kt` passes today and goes stale with the next entity. Task 1 renders from `Entities.ALL` and pins every entity and filter against the registry.
- **`--help` swallowing a legitimate value.** `--help` is reserved wherever it appears (`ndopify search mandates --status --help` now shows help instead of filtering by the literal value). Task 1's KDoc and Task 2's "help wins" test make the choice explicit; the README says `--help` needs no configuration.
- **The docs and the code drifting apart, or the drift test reading the wrong file.** Task 1 reads `README.md` from the Maven module working directory; Task 3 adds the help lines to the README and the skill, and Task 4 runs the suite from the module so the test's relative read is the one CI uses.
- **A command surface missing from the top-level help.** The family helps and the bare check are easy to omit. Task 1's top-level test names every surface, and Task 2 asserts each one's own `--help`.

## File Structure

**Create**
- `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Help.kt` — the help renderers and the prefix dispatch.
- `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/HelpTest.kt` — the help copy, the entity rendering and the README/skill drift check.

**Modify**
- `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt` — the `--help` branch at the top of `run`, its KDoc.
- `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt` — the end-to-end help cases.
- `modules/ndopify-cli/README.md` — the *Usage* section documents both help forms.
- `modules/ndopify-cli/src/main/resources/skills/ndopify/SKILL.md` — the agent is told help exists.
- `modules/ndopify-cli/CLAUDE.md` — the drift rule covers the help.

---

### Task 1: Render the help and pin its copy

**Files:**
- Create: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Help.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/HelpTest.kt`

**Interfaces:**
- Consumes: `Entities.ALL: List<Entity>`, `Entity.name`, `Entity.searchable`, `Entity.gettable`, `Entity.filters: List<Filter>`, `Filter.name`, `Filter.repeatable`, `Entities.MAX_LIMIT` — all from `Entity.kt` on `main`; `Skill.text()` for the drift test.
- Produces: `object Help` with `fun text(prefix: List<String>): String`, `fun top(): String`, `fun whoami(): String`, `fun key(): String`, `fun keyMint(): String`, `fun keyList(): String`, `fun keyRevoke(): String`, `fun search(): String`, `fun get(): String`, `fun skill(): String`, `fun skillInstall(): String`. Every renderer returns text with no trailing newline; `text` maps the tokens written before `--help`.

- [ ] **Step 1: Write the failing tests**

```kotlin
package com.wutsi.ndopify.cli

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

class HelpTest {
    private val readme = Files.readString(Path.of("README.md"))
    private val skill = Skill.text()

    @Test
    fun `the top-level help names every command surface, option and environment variable`() {
        val text = Help.top()

        listOf(
            "ndopify whoami",
            "ndopify key mint",
            "ndopify key list",
            "ndopify key revoke",
            "ndopify search",
            "ndopify get",
            "ndopify skill install",
            "--help",
            "--pretty",
            "NDOPIFY_SERVER_URL",
            "NDOPIFY_API_KEY",
        ).forEach { assertTrue(text.contains(it), "top-level help misses: $it") }
    }

    @Test
    fun `each command help carries a usage, every option and one example`() {
        val commands = listOf(
            Help.whoami() to listOf("ndopify whoami [--pretty]", "--pretty"),
            Help.keyMint() to listOf("--tenant", "--email", "--label", "--pretty"),
            Help.keyList() to listOf("--tenant", "--email", "--pretty"),
            Help.keyRevoke() to listOf("<key-id>", "--tenant", "--email", "--pretty"),
            Help.search() to listOf("--limit", "--offset", "--pretty"),
            Help.get() to listOf("<entity>", "<id>", "--pretty"),
            Help.skillInstall() to listOf("--dir", "--pretty"),
        )

        commands.forEach { (text, tokens) ->
            assertTrue(text.contains("Usage:"), "missing usage")
            assertTrue(text.contains("Options:"), "missing options")
            assertTrue(text.contains("Example:"), "missing example")
            tokens.forEach { assertTrue(text.contains(it), "help misses: $it") }
        }
    }

    @Test
    fun `the family helps name their subcommands`() {
        assertTrue(Help.key().contains("ndopify key mint"))
        assertTrue(Help.key().contains("ndopify key revoke"))
        assertTrue(Help.skill().contains("ndopify skill install"))
    }

    @Test
    fun `the search help renders every searchable entity and filter from the registry`() {
        val text = Help.search()

        Entities.ALL.filter { it.searchable }.forEach { entity ->
            assertTrue(text.contains(entity.name), "missing entity: ${entity.name}")
            entity.filters.forEach { filter ->
                val flag = "--${filter.name}" + if (filter.repeatable) "*" else ""
                assertTrue(text.contains(flag), "missing filter: $flag")
            }
        }
    }

    @Test
    fun `the get help renders every entity the API reads by id and names the others`() {
        val text = Help.get()

        Entities.ALL.filter { it.gettable }.forEach { entity ->
            assertTrue(text.contains(entity.name), "missing entity: ${entity.name}")
        }
        Entities.ALL.filterNot { it.gettable }.forEach { entity ->
            assertTrue(text.contains(entity.name), "missing refusal: ${entity.name}")
        }
        assertTrue(text.contains("cannot be read by id"))
    }

    @Test
    fun `the prefix selects the help, an unknown one falling back to the top level`() {
        assertTrue(Help.text(emptyList()) == Help.top())
        assertTrue(Help.text(listOf("--pretty")) == Help.top())
        assertTrue(Help.text(listOf("whoami")) == Help.whoami())
        assertTrue(Help.text(listOf("key", "mint")) == Help.keyMint())
        assertTrue(Help.text(listOf("key")) == Help.key())
        assertTrue(Help.text(listOf("search", "mandates")) == Help.search())
        assertTrue(Help.text(listOf("skill", "install")) == Help.skillInstall())
        assertTrue(Help.text(listOf("bogus")) == Help.top())
    }

    @Test
    fun `the README and the skill name every command, entity and filter`() {
        listOf(
            "ndopify whoami", "ndopify key mint", "ndopify key list", "ndopify key revoke",
            "ndopify search", "ndopify get", "ndopify skill install",
        ).forEach { assertTrue(readme.contains(it), "README misses: $it") }
        listOf("ndopify whoami", "ndopify search", "ndopify get", "ndopify key").forEach {
            assertTrue(skill.contains(it), "SKILL misses: $it")
        }
        Entities.ALL.forEach { entity ->
            assertTrue(readme.contains(entity.name), "README misses entity: ${entity.name}")
            assertTrue(skill.contains(entity.name), "SKILL misses entity: ${entity.name}")
            entity.filters.forEach { filter ->
                assertTrue(readme.contains(filter.name), "README misses filter: ${filter.name}")
            }
        }
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-cli && mvn -Pfast test -Dtest='HelpTest'`
Expected: FAIL to compile — `Unresolved reference: Help`.

- [ ] **Step 3: Implement `Help` in `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Help.kt`**

KDoc: what the object renders, that the entity reference comes from `Entities.ALL`, and that `Main.run` calls it before any configuration read. Build every renderer with `buildString`/`appendLine` and no trailing newline (a `trimIndent` multiline template breaks on an interpolated list whose lines start with spaces).

`text(prefix)`:

```kotlin
fun text(prefix: List<String>): String = when (prefix.firstOrNull()) {
    null, "--pretty" -> top()
    "whoami" -> whoami()
    "key" -> when (prefix.getOrNull(1)) {
        "mint" -> keyMint()
        "list" -> keyList()
        "revoke" -> keyRevoke()
        else -> key()
    }
    "search" -> search()
    "get" -> get()
    "skill" -> if (prefix.getOrNull(1) == "install") skillInstall() else skill()
    else -> top()
}
```

The copy, verbatim (each block is the renderer's text; `…` is the U+2026 ellipsis):

**`top()`**

```text
ndopify — the read-only investigation CLI for the ndopify API

Usage:
  ndopify [--pretty]                     check the configuration
  ndopify whoami [--pretty]              show the API key's user, tenant, scope and expiry
  ndopify key mint …                     mint a read-only API key
  ndopify key list …                     list the signed-in admin's API keys
  ndopify key revoke …                   revoke one API key
  ndopify search <entity> …              search one page of a business entity
  ndopify get <entity> <id> …            read one record
  ndopify skill install …                install the embedded agent skill
  ndopify --help                         show this help

Global options:
  --help    show the CLI's or a command's help; needs no configuration
  --pretty  the human output form; the default is compact JSON

Environment:
  NDOPIFY_SERVER_URL  required by every command except help and skill install
  NDOPIFY_API_KEY     optional; whoami proves it, search and get read with it

Run `ndopify <command> --help` for a command's usage, options and an example.
```

**`whoami()`**

```text
ndopify whoami — prove the API key's identity

Usage:
  ndopify whoami [--pretty]

Options:
  --pretty  print four human lines instead of one JSON object

Example:
  ndopify whoami --pretty

Requires NDOPIFY_SERVER_URL and NDOPIFY_API_KEY.
```

**`key()`**

```text
ndopify key — mint, list or revoke the signed-in admin's API keys

Usage:
  ndopify key mint --tenant <id|domain> --email <admin> --label <name> [--pretty]
  ndopify key list --tenant <id|domain> --email <admin> [--pretty]
  ndopify key revoke <key-id> --tenant <id|domain> --email <admin> [--pretty]

Each command signs in once with the admin's e-mail and a password read from the terminal, or one piped line.

Example:
  ndopify key list --tenant ndopify.com

Run `ndopify key <command> --help` for a command's options and an example.
```

**`keyMint()`**

```text
ndopify key mint — mint a read-only API key for one tenant

Usage:
  ndopify key mint --tenant <id|domain> --email <admin> --label <name> [--pretty]

Options:
  --tenant <id|domain>  the tenant id, or a domain resolved through GET /v1/tenants
  --email <address>     the admin signing in
  --label <name>        the key's label
  --pretty              print five human lines; the apiKey is printed once either way

Example:
  ndopify key mint --tenant 1 --email admin@example.com --label laptop
```

**`keyList()`**

```text
ndopify key list — list the signed-in admin's API keys

Usage:
  ndopify key list --tenant <id|domain> --email <admin> [--pretty]

Options:
  --tenant <id|domain>  the tenant id, or a domain resolved through GET /v1/tenants
  --email <address>     the admin signing in
  --pretty              print one line per key instead of one JSON object

Example:
  ndopify key list --tenant ndopify.com
```

**`keyRevoke()`**

```text
ndopify key revoke — revoke one API key of the signed-in admin

Usage:
  ndopify key revoke <key-id> --tenant <id|domain> --email <admin> [--pretty]

Options:
  <key-id>              the key's numeric id, from `ndopify key list`
  --tenant <id|domain>  the tenant id, or a domain resolved through GET /v1/tenants
  --email <address>     the admin signing in
  --pretty              print three human lines instead of one JSON object

Example:
  ndopify key revoke 4 --tenant 1 --email admin@example.com
```

**`search()`** — the `--<filter>` and entity lines are rendered from `Entities.ALL`:

```text
ndopify search — search one page of a business entity

Usage:
  ndopify search <entity> --limit <n> [--offset <n>] [--<filter> <value>]… [--pretty]

Options:
  --limit <n>         required; 1..100
  --offset <n>        the page's offset; defaults to 0
  --<filter> <value>  one of the filters below; a filter marked * repeats (--id 1 --id 2)
  --pretty            indent the same JSON by two spaces

Entities and their search filters (a * filter repeats):
  <one line per searchable entity: name padded to 14 columns, then its flags joined by one space>

Example:
  ndopify search mandates --status APPROVED --limit 20
```

The entity line is exactly:

```kotlin
"  " + entity.name.padEnd(14) + entity.filters.joinToString(" ") { filter ->
    "--${filter.name}" + if (filter.repeatable) "*" else ""
}
```

`--limit`'s `1..100` comes from `Entities.MAX_LIMIT`, not a literal.

**`get()`** — the two entity lines are rendered from `Entities.ALL`:

```text
ndopify get — read one business record by id

Usage:
  ndopify get <entity> <id> [--pretty]

Options:
  <entity>  one of the entities below
  <id>      the record's id; numeric, except a contract's string id
  --pretty  indent the same JSON by two spaces

Entities readable by id:
  <the gettable names joined by ", ">

<the non-gettable names joined by ", "> cannot be read by id; use search.

Example:
  ndopify get mandates 42 --pretty
```

**`skill()`**

```text
ndopify skill — install the CLI's embedded agent skill locally

Usage:
  ndopify skill install [--dir <skills-directory>] [--pretty]

The skill is written for a coding agent; the command is local and needs no configuration.

Example:
  ndopify skill install

Run `ndopify skill install --help` for its options and an example.
```

**`skillInstall()`** — escape the `${XDG_CONFIG_HOME:-$HOME/.config}` as `\${XDG_CONFIG_HOME:-\$HOME/.config}` in the Kotlin string:

```text
ndopify skill install — write the embedded agent skill into the coding-agent skill roots

Usage:
  ndopify skill install [--dir <skills-directory>] [--pretty]

Options:
  --dir <skills-directory>  install under this skills root only, creating it; without it every existing
                            ~/.claude/skills and ${XDG_CONFIG_HOME:-$HOME/.config}/opencode/skills is used
  --pretty                  print one `installed: <path>` line per written path

Local: reads no configuration and makes no network call.

Example:
  ndopify skill install --dir ~/.config/other-agent/skills
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-cli && mvn -Pfast test -Dtest='HelpTest'`
Expected: PASS — 7 tests, including the README/skill drift check.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Help.kt \
        modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/HelpTest.kt
git commit -m "feat(cli): render the command help"
```

---

### Task 2: Dispatch `--help` before anything else

**Files:**
- Modify: `modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt`

**Interfaces:**
- Consumes: `Help.text(prefix: List<String>): String` from Task 1; `Main.run(args, environment, out, err, version, transport, passwords, home)` as it stands.
- Produces: no new signature; `Main.run` returns 0 for every help form.

- [ ] **Step 1: Write the failing tests**

Append to `MainTest`:

```kotlin
    // ---- help ----

    @Test
    fun `help - --help prints the top-level help on an unconfigured machine`() {
        val (code, out, err) = run(args = arrayOf("--help"), environment = emptyMap())

        assertEquals(0, code)
        assertTrue(out.startsWith("ndopify"))
        assertTrue(out.contains("ndopify search"))
        assertEquals("", err)
    }

    @Test
    fun `help - each command's --help prints its own help, never an error and never a prompt`() {
        val commands = listOf(
            arrayOf("whoami", "--help"),
            arrayOf("key", "mint", "--help"),
            arrayOf("key", "list", "--help"),
            arrayOf("key", "revoke", "--help"),
            arrayOf("search", "--help"),
            arrayOf("get", "--help"),
            arrayOf("skill", "install", "--help"),
            arrayOf("key", "--help"),
            arrayOf("skill", "--help"),
        )

        commands.forEach { args ->
            val (code, out, err) = run(
                args = args,
                environment = emptyMap(),
                passwords = PasswordReader { error("help must not prompt for a password") },
            )

            assertEquals(0, code, "exit code for ${args.toList()}")
            assertTrue(out.contains("Usage:"), "usage for ${args.toList()}")
            assertTrue(out.contains("Example:"), "example for ${args.toList()}")
            assertEquals("", err, "stderr for ${args.toList()}")
        }
    }

    @Test
    fun `help - --help wins over a usage error`() {
        listOf(
            arrayOf("search", "--help"),
            arrayOf("search", "mandates", "--help"),
            arrayOf("get", "--help"),
            arrayOf("key", "mint", "--help"),
            arrayOf("--pretty", "--help"),
        ).forEach { args ->
            val (code, out, err) = run(args = args, environment = emptyMap())

            assertEquals(0, code, "exit code for ${args.toList()}")
            assertTrue(out.contains("Usage:"), "usage for ${args.toList()}")
            assertEquals("", err, "stderr for ${args.toList()}")
        }
    }

    @Test
    fun `help - an unknown command with --help prints the top-level help`() {
        val (code, out, err) = run(args = arrayOf("bogus", "--help"), environment = emptyMap())

        assertEquals(0, code)
        assertTrue(out.contains("ndopify whoami"))
        assertEquals("", err)
    }

    @Test
    fun `help - never prints the key's value`() {
        val secret = "super-secret"
        listOf(arrayOf("--help"), arrayOf("search", "--help")).forEach { args ->
            val (code, out, err) = run(
                args = args,
                environment = mapOf("NDOPIFY_SERVER_URL" to serverUrl, "NDOPIFY_API_KEY" to secret),
            )

            assertEquals(0, code)
            assertFalse(out.contains(secret))
            assertEquals("", err)
        }
    }
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-cli && mvn -Pfast test -Dtest='MainTest'`
Expected: FAIL — the new cases get `ndopify: unknown option: --help` on stderr and exit 1 (or a missing-argument error).

- [ ] **Step 3: Add the branch at the top of `Main.run`**

Before `if (args.firstOrNull() == "skill")`:

```kotlin
val helpAt = args.indexOf("--help")
if (helpAt >= 0) {
    out.println(Help.text(args.take(helpAt)))
    return 0
}
```

Update `run`'s KDoc: help is decided first and reads no configuration; `--help` anywhere in the arguments prints the help of the tokens before it and an unrecognised prefix prints the top-level help.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-cli && mvn -Pfast test -Dtest='MainTest'`
Expected: PASS — the existing cases and the five new help cases.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/src/main/kotlin/com/wutsi/ndopify/cli/Main.kt \
        modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/MainTest.kt
git commit -m "feat(cli): answer --help without a configuration"
```

---

### Task 3: Document help in the README, the embedded skill and the module rule

**Files:**
- Modify: `modules/ndopify-cli/README.md`
- Modify: `modules/ndopify-cli/src/main/resources/skills/ndopify/SKILL.md`
- Modify: `modules/ndopify-cli/CLAUDE.md`
- Test: `modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/HelpTest.kt`

**Interfaces:**
- Consumes: `HelpTest.readme` and `HelpTest.skill` from Task 1.
- Produces: nothing the code consumes; the drift test gains two assertions.

- [ ] **Step 1: Write the failing test**

Append to `HelpTest`:

```kotlin
    @Test
    fun `the README and the skill document --help`() {
        assertTrue(readme.contains("ndopify --help"))
        assertTrue(readme.contains("ndopify <command> --help"))
        assertTrue(skill.contains("--help"))
    }
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-cli && mvn -Pfast test -Dtest='HelpTest'`
Expected: FAIL — `the README and the skill document --help`.

- [ ] **Step 3: Update the three documents**

`README.md`, *Usage* section — add two lines to the existing code block and one sentence after it:

```bash
ndopify --help        # the commands, the global options and the environment
ndopify search --help # one command's usage, options and an example
```

> `ndopify --help` and `ndopify <command> --help` print the command reference to standard output and exit 0; they
> need no configuration and no API key.

`src/main/resources/skills/ndopify/SKILL.md`, *Search and read* — after the entity table's `--limit` sentence:

```markdown
`ndopify --help` and `ndopify <command> --help` print the command reference; neither needs `NDOPIFY_SERVER_URL` or a
key.
```

`CLAUDE.md` — extend the *The agent skill* rule's last sentence to name the help:

```markdown
- **The agent skill:** `skill install` writes the embedded `src/main/resources/skills/ndopify/SKILL.md`; a change to a
  command, its flags or its entity names updates that file, the `--help` text and the README in the same change. ...
```

Keep the rest of the bullet and the file under 16,000 B.

- [ ] **Step 4: Run the tests and the doc checks**

Run: `cd modules/ndopify-cli && mvn -Pfast test -Dtest='HelpTest,SkillTest'`
Expected: PASS.
Run: `python3 .github/tools/check_agents.py` from the repository root and `wc -c modules/ndopify-cli/CLAUDE.md`
Expected: the check passes; the budget stays under 16,000 B.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-cli/README.md \
        modules/ndopify-cli/src/main/resources/skills/ndopify/SKILL.md \
        modules/ndopify-cli/CLAUDE.md \
        modules/ndopify-cli/src/test/kotlin/com/wutsi/ndopify/cli/HelpTest.kt
git commit -m "docs(cli): document the help command"
```

---

### Task 4: Verify the packaged CLI

**Files:** none.

- [ ] **Step 1: Run the module gate**

Run: `cd modules/ndopify-cli && mvn -s ../../settings.xml verify`
Expected: ktlint, every test and the JaCoCo gate pass.

- [ ] **Step 2: Run help from the packaged jar with no configuration**

```bash
cd modules/ndopify-cli
mvn -s ../../settings.xml package -DskipTests
env -u NDOPIFY_SERVER_URL -u NDOPIFY_API_KEY bin/ndopify --help
env -u NDOPIFY_SERVER_URL -u NDOPIFY_API_KEY bin/ndopify key mint --help
```

Expected: each prints its help on standard output, prints nothing on standard error, and exits 0 (check `echo $?`).

- [ ] **Step 3: Confirm the existing surfaces still answer**

```bash
env -u NDOPIFY_SERVER_URL -u NDOPIFY_API_KEY bin/ndopify
ndopify: missing NDOPIFY_SERVER_URL: set it to the ndopify-server base URL
echo $?
1
```

Expected: the check still reports the missing variable and exits 1, so only `--help` skipped the configuration read.

- [ ] **Step 4: Commit** — only if a verification step forced a correction; otherwise nothing to commit.

---

## Self-Review

- **Spec coverage:** AC-1 → Task 1's top-level test; AC-2 → Task 1's per-command test and Task 2's dispatch; AC-3 → Task 2's "help wins" test; AC-4 → Task 2's empty environment and throwing `PasswordReader`; AC-5 → Task 2's family and unknown-command cases; AC-6 → Task 1's registry renderers; AC-7 → Task 1's drift test and Task 3's docs; AC-8 → Task 4's full gate and the existing suite.
- **Step scan:** every step names the file, the test and the exact values; the copy blocks are the product surface the implementer cannot choose.
- **Type consistency:** `Help.text(List<String>): String` and the ten renderers are used unchanged across Tasks 1 and 2; the tests call `Help.whoami()` etc., never internals.
- **Review Focus:** each line names the input or failure mode and the task whose test pins it (Tasks 1, 2 and 3).
- **Proportion:** the copy is the deliverable; the Kotlin is left to the implementer except the prefix mapping and the two rendering lines.
