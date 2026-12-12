# Enforce the Domain Dependency Rule with an Architecture Test Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Turn `ndopify-server`'s *Domain dependencies point one way* rule from prose into a build failure: an ArchUnit
test on the production classes that fails on each forbidden import between the `.server` packages, plus the rule line
that names the same edges.

**Architecture:** One plain JUnit test, `com.wutsi.ndopify.DomainDependencyTest`, imports the production classes under
`com.wutsi.ndopify` once (test classes excluded) and applies four `noClasses().that().resideInAPackage(…)…` rules — one
per forbidden edge of the story. A fifth test asserts every domain a rule names has a class, so a renamed package cannot
leave a rule matching nothing. The ArchUnit core artifact is a test-scoped dependency of `ndopify-server`; no JUnit
integration, engine or annotation is added. The *Domain dependencies point one way* line in
`modules/ndopify-server/AGENTS.md` — the module's `CLAUDE.md` is its `@AGENTS.md` import — gains `visit`, `offer` and
`contract` so the prose and the four rules list the same edges; the file is 15,994 B against a 16,000 B budget
(`DOC-7`), so the same change prunes redundant wording.

**Tech Stack:** Kotlin, Maven, JUnit (`kotlin.test.Test`), ArchUnit 1.5.1 core, JDK 25.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/665 — the enriched story body is the design of record (AC-1 …
AC-10).

## Global Constraints

- **SOC-1** — the test has one concern, the dependency rule; the POM change carries only the dependency, and no other
  server rule, package or test is touched.
- **DRY-1** — the four edges are declared once in the test (a single `assertNoDependency(domain, vararg forbidden)`
  helper), and the AGENTS.md line lists the same edges, one per direction — never a second copy inside the test file.
- **KISS-1, KISS-5** — one test class, four rule tests and one guard, following the module's plain JUnit + `kotlin.test`
  style (`ResetDBTest`, the unit tests): no `@AnalyzeClasses`, no `archunit-junit6`, no fixture class, no rule registry.
- **YAGNI-1, YAGNI-2** — exactly the four edges the story names; no probe fixture committed, no extra domain rule, no
  "enforced by" sentence in AGENTS.md, no dead helper.
- **TDD-1, TDD-2** — a compliant tree cannot make a new enforcement test fail first, so the red → green comes from a
  temporary violating class (Task 2, Step 4), reported in the PR with its output; each test asserts the observable
  dependency, not a private access or a text pattern.
- **TDD-3** — `kotlin.test` assertions and `@Test` as the module uses them; ArchUnit is the story's required analysis
  library, not a second test framework (no JUnit-integration artifact).
- **TDD-7** — each test name states the edge it pins: `party never depends on agent`, …
- **DOC-2, DOC-3, DOC-7** — the rule line names the rule and its four edges, no implementation detail; the module
  instruction file stays inside the 16,000 B budget that `.github/tools/check_agents.py` enforces.
- **API-3** — no `ndopify-dto` type, endpoint, error code, URL, migration or configuration key changes; the only
  production-visible change is documentation.
- **BIND-1** — every mechanism this plan uses exists in the repository; invent none.

## Review Focus

- **A rule that matches nothing.** `resideInAPackage` with a typoed domain (`com.wutsi.ndopify.mandate.server` vs
  `.servers`) passes silently, and the build enforces nothing. Pinned by `every domain the rules name is on the
  classpath` (Task 2, Step 2) and the temporary probe (Task 2, Step 4), which must fail naming the probe class.
- **Test sources leaking into the rule.** `party/endpoint/VerifyKycCaseEndpointTest` imports
  `agent.server.dao.AgentRepository`, and `stats` tests import every domain; importing test classes would fail the
  build on legitimate tests. Pinned by `ImportOption.Predefined.DO_NOT_INCLUDE_TESTS` and the green run (Tests run: 5).
- **The probe left behind.** The negative-control class in Task 2, Step 4 is deleted, not kept; pinned by the
  `git status --porcelain` step and by Task 4's changed-files check.
- **The instruction budget overrun.** The new clause costs 45 B on a file with 6 B of headroom; pinned by
  `python3 .github/tools/check_agents.py` exiting 0 and `wc -c` reporting 15,993 B.
- **Prose drifting from the test.** AGENTS.md must name the same four edges as the test; a reviewer reads the line and
  the four test names side by side.
- **A library that cannot read JDK 25 class files.** ArchUnit 1.5.x supports class-file major version 69 and above
  (1.5.0 supports Java 27 class files); pinned by the test running green on the local JDK 25.0.2.

---

## File Structure

Created:

- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/DomainDependencyTest.kt` — the four rules and the
  imported-domain guard, at the test root like `ResetDBTest`.

Modified:

- `pom.xml` — the `archunit.version` property, beside the other managed library versions.
- `modules/ndopify-server/pom.xml` — the test-scoped `com.tngtech.archunit:archunit` dependency.
- `modules/ndopify-server/AGENTS.md` — the *Domain dependencies point one way* line, plus two wording prunes that keep
  the file inside its 16,000 B budget.

No main-source file, Spring configuration, DTO or migration changes.

---

### Task 1: Add ArchUnit to the server's test classpath

**Files:**

- Modify: [`pom.xml`](https://github.com/wutsi/ndopify-mono/blob/main/pom.xml)
- Modify: [`modules/ndopify-server/pom.xml`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/pom.xml)

**Interfaces:**

- Consumes: nothing.
- Produces: `com.tngtech.archunit:archunit:1.5.1` on `ndopify-server`'s test classpath, versioned by `${archunit.version}`.

- [ ] **Step 1: Declare the version in the root POM**

In `pom.xml`, add the property between `amqp-client.version` and `aws.version` (the block is alphabetical):

```xml
        <amqp-client.version>5.28.0</amqp-client.version>
        <archunit.version>1.5.1</archunit.version>
        <aws.version>1.12.797</aws.version>
```

- [ ] **Step 2: Add the test-scoped dependency to the server POM**

In `modules/ndopify-server/pom.xml`, add the dependency immediately before the `com.icegreen:greenmail` dependency (the
two third-party test libraries stay together):

```xml
        <dependency>
            <groupId>com.tngtech.archunit</groupId>
            <artifactId>archunit</artifactId>
            <version>${archunit.version}</version>
            <scope>test</scope>
        </dependency>

        <dependency>
            <groupId>com.icegreen</groupId>
            <artifactId>greenmail</artifactId>
```

ArchUnit core pulls only `slf4j-api` (already on the server classpath through Spring Boot); it brings no test engine.

- [ ] **Step 3: Compile the module so the dependency resolves**

```bash
mvn -Pfast -pl modules/ndopify-server -am test-compile
```

Expected: `BUILD SUCCESS`. The version resolves from Maven Central; an unresolvable artifact fails here, before any test
code exists.

- [ ] **Step 4: Commit**

```bash
git add pom.xml modules/ndopify-server/pom.xml
git commit -m "build(server): add ArchUnit for the architecture test" -m "Refs #665"
```

---

### Task 2: Write the domain dependency test

**Files:**

- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/DomainDependencyTest.kt`

**Interfaces:**

- Consumes: the production classes of `com.wutsi.ndopify.*.server` (including the `stats` domain, which no rule
  restricts) and the `ndopify-dto` classes on the server's test classpath.
- Produces: `DomainDependencyTest`, five `@Test`s: one per forbidden edge and one guard over the imported domains.

- [ ] **Step 1: Create the test**

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/DomainDependencyTest.kt`:

```kotlin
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

    /** A renamed domain package would leave a rule matching nothing: every domain the rules name must be imported. */
    @Test
    fun `every domain the rules name is on the classpath`() {
        listOf("party", "agent", "mandate", "listing", "match", "visit", "offer", "contract").forEach { domain ->
            val prefix = "com.wutsi.ndopify.$domain.server"
            assertTrue(classes.any { it.packageName.startsWith(prefix) }, "$prefix has no class")
        }
    }

    private fun assertNoDependency(domain: String, vararg forbidden: String) {
        noClasses()
            .that().resideInAPackage("com.wutsi.ndopify.$domain.server..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(*forbidden.map { "com.wutsi.ndopify.$it.server.." }.toTypedArray())
            .check(classes)
    }

    private companion object {
        private val classes = ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.wutsi.ndopify")
    }
}
```

- [ ] **Step 2: Run the test on the current tree**

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='DomainDependencyTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`, `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0` in about two seconds. The five classes run
without MySQL, an SMTP server or a Spring context. Two results prove the two scope choices at once: the `mandate` rule
passes although `mandate.server` imports `listing.dto` enums (AC-6), and the `party` rule passes although
`party/endpoint/VerifyKycCaseEndpointTest` imports `agent.server` (AC-7).

- [ ] **Step 3: Check the formatting**

```bash
mvn -pl modules/ndopify-server -am test-compile
```

Expected: `BUILD SUCCESS`. This run does not carry `-Pfast`, so ktlint's check runs at `validate`; a style violation fails
here. `mvn -pl modules/ndopify-server antrun:run@ktlint-format` fixes what it reports.

- [ ] **Step 4: Prove the rule bites (the red → green)**

A compliant tree cannot make an enforcement rule fail, so the red comes from a temporary class. Add
`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/ViolationProbe.kt`:

```kotlin
package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.listing.server.service.ListingService

internal class ViolationProbe(private val listing: ListingService)
```

Run the same command as Step 2. Expected: `BUILD FAILURE` with `Tests run: 5, Failures: 1`, the failing test being
`mandate never depends on listing, match, visit or offer`, and the violation naming both the probe and the forbidden
type:

```
Architecture Violation [Priority: MEDIUM] - Rule 'no classes that reside in a package
'com.wutsi.ndopify.mandate.server..' should depend on classes that reside in any package
['com.wutsi.ndopify.listing.server..', 'com.wutsi.ndopify.match.server..', ...]' was violated (2 times):
Constructor <com.wutsi.ndopify.mandate.server.service.ViolationProbe.<init>(...ListingService)> has parameter of type ...
Field <com.wutsi.ndopify.mandate.server.service.ViolationProbe.listing> has type ...
```

Delete the probe, then re-run the Step 2 command and confirm `Tests run: 5, Failures: 0`. Report that red → green
output in the PR (TDD-1). The probe is never committed.

- [ ] **Step 5: Commit**

```bash
git status --porcelain
git add modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/DomainDependencyTest.kt
git commit -m "test(server): enforce the domain dependency rule" -m "Refs #665"
```

`git status --porcelain` before the `add` prints only the new test file and the staged POM changes from Task 1 — never
`ViolationProbe.kt`.

---

### Task 3: Make the rule line and the test agree

**Files:**

- Modify: `modules/ndopify-server/AGENTS.md`

**Interfaces:**

- Consumes: nothing.
- Produces: the *Domain dependencies point one way* line naming the same four edges as `DomainDependencyTest`; the file
  stays within its 16,000 B budget.

- [ ] **Step 1: Widen the rule line**

Replace, under *Conventions in every domain*:

```markdown
- **Domain dependencies point one way**: `party` never depends on `agent`, `mandate` never on `listing`, `mandate` /
  `listing` never on `match`. An upstream domain needing a downstream fact declares an interface the downstream
  implements; never add the reverse import.
```

with the same line covering `visit`, `offer` and `contract`, and naming the port the module now uses:

```markdown
- **Domain dependencies point one way**: `party` never depends on `agent`, `mandate` never on `listing`, `mandate` /
  `listing` never on `match`, `visit` or `offer`, and `contract` never on `mandate`. An upstream domain needing a
  downstream fact declares a port the downstream implements; never the reverse import.
```

The four edges of that sentence are exactly the four tests of `DomainDependencyTest`, in the same order.

- [ ] **Step 2: Prune the budget the clause costs**

The file is 15,994 B of a 16,000 B budget (`DOC-7`), and Step 1 adds 45 B. Prune two redundant wordings in the same
change.

In the opening paragraph, replace:

```markdown
Guidance for `modules/ndopify-server` (the REST API, port 8080, Swagger UI at `/api.html`). Build, test, environment
and the rules shared by all modules are in the root `AGENTS.md`.
```

with:

```markdown
Guidance for `modules/ndopify-server` (the REST API, port 8080, Swagger UI at `/api.html`). Build, test, environment
and shared rules: the root `AGENTS.md`.
```

Under *Ops endpoints*, replace:

```markdown
`GET /v1/locations/import` is **not** one — first-time setup of every environment needs it.
```

with:

```markdown
`GET /v1/locations/import` is **not** one — first-time setup needs it.
```

- [ ] **Step 3: Check the instruction budget**

```bash
python3 .github/tools/check_agents.py
wc -c modules/ndopify-server/AGENTS.md
```

Expected: exit code `0` and `15993 modules/ndopify-server/AGENTS.md`. A file over the budget makes `check_agents.py`
print `exceeds its 16,000 B budget (DOC-7)` and exit non-zero.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-server/AGENTS.md
git commit -m "docs(server): name every one-way domain edge" -m "Refs #665"
```

---

### Task 4: Verify the story and its non-change

**Files:**

- No file changes; verification only.

- [ ] **Step 1: Prove no production code changed**

```bash
git diff --stat origin/main
git diff --name-only origin/main -- 'modules/ndopify-server/src/main/**'
```

Expected: four changed files — the two POMs, `DomainDependencyTest.kt` and `modules/ndopify-server/AGENTS.md` — and the
second command prints nothing: no file under `src/main` changed, so no endpoint, service, DTO, migration or
configuration did either (AC-10).

- [ ] **Step 2: Run the module's full verification**

The server's `verify` runs ktlint, the full unit and endpoint suites and the JaCoCo gate; the endpoint tests need the
local MySQL (root, no password) and SMTP on `localhost:1025`.

```bash
mvn -pl modules/ndopify-server -am verify
```

Expected: `BUILD SUCCESS`, with `DomainDependencyTest` in the surefire report and no coverage drop — the test adds no
production line.

- [ ] **Step 3: Report**

The PR describes: the four edges enforced, the red → green output of the probe, the two scope choices (DTO allowed, test
sources excluded) and the AGENTS.md byte count after the edit.
