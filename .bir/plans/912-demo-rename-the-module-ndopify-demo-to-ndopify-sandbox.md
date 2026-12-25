# demo: rename the module ndopify-demo to ndopify-sandbox — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#912](https://github.com/wutsi/ndopify-mono/issues/912) (`UI: no`)
**Base:** 52700aacdad0984cee55b9f7370e4c641e8d854c
**Builds on:** none

**Goal:** The local mock of the server has one name, *sandbox*, in its module, package, script, CI, profile, routes,
classes and error code. It behaves as before.

**Architecture:** One scripted rename (`git mv`, then ordered substitutions), written as rules over the whole module, so it
covers what #911 added. Three tests and a leftover search prove it.

**Tech Stack:** Git, Perl, Maven, GitHub Actions, Kotlin, Spring Boot web MVC, JUnit 5 + `kotlin.test`.

**Spec:** the story body of #912 (`AC1`–`AC4`, *Decisions*) and the module's
[`AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-demo/AGENTS.md).

This change was trialled on the base, which holds #911: 207 tests passed (204 existing, 3 new) with ktlint
and the coverage gate, `sandbox.sh all` started the mock and the three web apps, every persona signed in, and `SIGTERM` stopped
them all.

## Before starting

- **#911 is merged** (PR #913) and is in the base. Cut the story's branch from a `main` that holds it.
- **Not required: PR #910.** It edits comments of `.agents/project-profile.yaml` this story also touches. If it is still open,
  go on; whichever merges second resolves a small conflict by keeping both changes, with the mock named `ndopify-sandbox`.

## File Structure

| Path | Change |
|---|---|
| `modules/ndopify-demo/` → `modules/ndopify-sandbox/` | The whole module: package, `Demo*` files, `demo.sh`, `static/demo/`, `pom.xml`, docs |
| `.github/workflows/ndopify-demo-{main,pr}.yml`, `.github/badges/ndopify-demo-jacoco.svg` | Renamed to `ndopify-sandbox-…`, with their content |
| `pom.xml`, `AGENTS.md`, `modules/ndopify-server/…/config/OpenApiRoutesTest.kt` (KDoc) | The names |
| `.agents/project-profile.yaml` | The component's name, path and title prefix; the start command; four sign-in links |
| `PRODUCT.md` | One word of line 180 (Task 2) |
| Tests: `DemoIsolationTest`, `SignInEndpointsTest` (renamed with the module) | `AC2`, `AC3`, `AC4` |

## Global Constraints

- **YAGNI-1, YAGNI-4.** A rename only: no alias, no redirect, no old route, no other change to the module.
- **World data stays.** Names marked "(démo)", every `@demo.invalid` address in any case, the contract's "démo" and
  "démonstration" text, and test inputs such as "Essai démo".
- **"demo" the event stays.** The word stays where it means a showing or bir's `story demo <id>` ("for demos", "during a demo",
  "another story's demo"). It becomes "sandbox" where it names the module or what belongs to it ("the demo", "a demo token").
- **TDD-6.** An existing assertion changes only by a renamed identifier, route or code. Anything else means the behaviour moved.
- **DOC-3, DOC-7.** The docs change in this PR; each `AGENTS.md` keeps its budget.
- **History is not rewritten:** PRD-005, the plans on the `bir` branch, closed issues.
- **`PRODUCT.md`: authorized by the user.** Asked while this story was groomed, the user chose to include the file in this PR,
  as an exception to the rule that no agent edits it. The exception covers the `ndopify-demo` mention on line 180 and nothing
  else in that file. The developer and the reviewer do not raise it as a gate or a finding.
- Test source sets hold no `/demo/` path but the one of `AC2`'s test.

## Review Focus

- **World data renamed by mistake.** The existing *the busy agent's world is synthetic* and *the listings are synthetic* tests
  pin the marks; their literals must be unchanged in the diff.
- **`"\"/demo\""` in `DemoIsolationTest`.** The escaped quote follows `/demo`: a pattern that expects only `/` or `"` misses it,
  and the check would silently guard the old route. The script's pattern includes the backslash.
- **Stale classes in the renamed module.** `git mv` moves the whole folder, the ignored `target/` included, and Maven would then
  run the old `com.wutsi.ndopify.demo` classes beside the new ones. The script deletes that build output first.
- **Two modules after the merge.** An untracked `modules/ndopify-demo/target/` can stay in a checkout. It has no `pom.xml` and
  builds nothing. A leftover `modules/ndopify-sandbox/` before the script makes `git mv` nest the folder: the script refuses.
- **The other "sandbox".** The server's MTN Mobile Money sandbox (`MtnUserProviderSandbox`) is unrelated and unchanged.
- **CI that never runs.** A workflow's `paths` must name the new folder and its own new file name, or no check runs. `AC3`'s
  test covers the folder; read the file name in the diff, and check that `ndopify-sandbox-pr` ran on the PR.

---

### Task 1: The rename

**Files:** every path of *File Structure* but `PRODUCT.md`.

**Interfaces:**
- Produces: `modules/ndopify-sandbox`, package `com.wutsi.ndopify.sandbox`, `sandbox.sh partner-central|esignature|web|all`,
  the routes `/sandbox/{sign-in,access-token,public-listings,images/…,contracts/…}`, the classes `Sandbox*`, the code
  `SANDBOX_NOT_IMPLEMENTED`, and the profile's component `sandbox`.

- [ ] **Step 1: Write two tests, still in `modules/ndopify-demo`.** First run
  `mvn -Pfast -pl modules/ndopify-demo -am test` and note its number of tests (204 on the base).

  In `DemoIsolationTest`, red until the rename:

```kotlin
    @Test
    fun `AC3 - every module the profile, the build, the workflows and the agent instructions name exists`() {
        val root = File("../..")
        val files = listOf(".agents/project-profile.yaml", "pom.xml", "AGENTS.md").map { File(root, it) } +
            File(root, ".github/workflows").listFiles { file -> file.extension == "yml" }!!
        val named = files.flatMap { file -> MODULE_PATH.findAll(file.readText()).map { it.value } }.toSet()
        assertTrue("modules/ndopify-sandbox" in named, "The check must see this module: $named")

        assertEquals(emptyList(), named.filterNot { File(root, "$it/pom.xml").isFile })
    }

    private companion object {
        val MODULE_PATH = Regex("modules/ndopify-[a-z-]*[a-z]")
    }
```

  In `SignInEndpointsTest`, green before and after, because the behaviour does not change:

```kotlin
    @Test
    fun `AC4 - each persona's sign-in link opens its portal's landing page`() {
        val landings = mapOf(
            Personas.NEW_AGENT to "http://localhost:8081/",
            Personas.REJECTED_AGENT to "http://localhost:8081/",
            Personas.BUSY_AGENT to "http://localhost:8081/",
            Personas.CONTRACT_PARTY to "http://localhost:8083/sign/ctr-3005-mandator",
        )

        assertEquals(landings, landings.mapValues { signInResponse(it.key).headers().firstValue(HttpHeaders.LOCATION).get() })
    }
```

- [ ] **Step 2: Run them**

Run: `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='DemoIsolationTest,SignInEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: only `AC3` fails, with "The check must see this module".

- [ ] **Step 3: Run the rename from the repository root**, saved outside the repository and run with `bash`. The order of the
  substitutions matters. Do not commit the script.

```bash
set -euo pipefail
test ! -e modules/ndopify-sandbox
rm -rf modules/ndopify-demo/target
git mv modules/ndopify-demo modules/ndopify-sandbox
M=modules/ndopify-sandbox
for r in main test; do git mv $M/src/$r/kotlin/com/wutsi/ndopify/demo $M/src/$r/kotlin/com/wutsi/ndopify/sandbox; done
git mv $M/src/main/resources/static/demo $M/src/main/resources/static/sandbox
git mv $M/demo.sh $M/sandbox.sh
git ls-files $M | grep '/Demo[^/]*\.kt$' | while read -r f; do git mv "$f" "$(dirname "$f")/$(basename "$f" | sed 's/^Demo/Sandbox/')"; done
for k in main pr; do git mv .github/workflows/ndopify-demo-$k.yml .github/workflows/ndopify-sandbox-$k.yml; done
git mv .github/badges/ndopify-demo-jacoco.svg .github/badges/ndopify-sandbox-jacoco.svg
FILES=$(git ls-files $M | grep -vE '\.(jpg|png)$'; ls .github/workflows/ndopify-sandbox-*.yml
  echo pom.xml AGENTS.md modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/OpenApiRoutesTest.kt)
names='s/ndopify-demo/ndopify-sandbox/g; s/ndopify\.demo\b/ndopify.sandbox/g; s/\bdemo\.sh/sandbox.sh/g; s/DEMO_/SANDBOX_/g;
  s/\bDemo(?=[A-Z])/Sandbox/g; s/\bdemo(?=[A-Z])/sandbox/g; s{/demo(?=[/"\\])}{/sandbox}g'
prose='s/`demo\.(before|origins)`/`environment.sandbox.$1`/g; s/, demo\.before\)/, environment.sandbox.before)/;
  s/\(`demo` in$/(`environment.sandbox` in/; s/`demo` block/`environment.sandbox` block/;
  s/\b([Tt]he) demo\b/$1 sandbox/g; s/(?<!@)\bdemo(?=\x27s| (?:tokens?|persona|account|photo|route|locations|comments|test names|value)\b|-token)/sandbox/g;
  s/\bDemo(?= tokens|-only)/Sandbox/g'
echo $FILES | xargs perl -pi -e "$names; $prose"
perl -pi -e "$names; s/^(  - name|    title_prefix): demo\$/\$1: sandbox/" .agents/project-profile.yaml
```

- [ ] **Step 4: Format**: `python3 ~/.bir/kit/scripts/verify.py format sandbox`. The new package sorts differently, so
  many imports move.

- [ ] **Step 5: Add the refusal test** to `SignInEndpointsTest`. It comes after the script, which would rewrite its path.

```kotlin
    @Test
    fun `AC2 - the old demo routes are no longer served`() {
        val path = "/demo/sign-in?persona=${Personas.NEW_AGENT}"

        assertEquals(401, get(path, null, ErrorResponse::class.java).statusCode.value())
        val response = get(path, signIn(Personas.NEW_AGENT), ErrorResponse::class.java)
        assertEquals(501, response.statusCode.value())
        assertEquals("SANDBOX_NOT_IMPLEMENTED", response.body!!.error.code)
    }
```

- [ ] **Step 6: Search for leftovers**

```bash
git add -A
git grep -nP 'ndopify-demo|ndopify[./]demo|demo\.sh|\b[Dd]emo[A-Z]|DEMO_|/demo[/"\\]|: demo$|\b[Tt]he demo\b|\bdemo (token|value)\b' -- . ':!docs'
git ls-files | grep -E 'ndopify-demo|/demo|/Demo'
```

  Keep `-P`: with `-E`, macOS's `git grep` matches no `\b` and the search finds nothing. Expected: the first search prints four
  lines, and the second nothing:
  - `PRODUCT.md:180` (Task 2) and the path of `AC2`'s test;
  - two comments of `.agents/project-profile.yaml`, "The demo reads only `sandbox`" and "ship posts the demo": they mean bir's
    `story demo` and stay.

  Then read `git grep -niw demo -- modules/ndopify-sandbox` once and fix by hand any phrase where "demo" names the module. On
  the base there is none: what is left is world data, a showing, or `AC2`'s test.

- [ ] **Step 7: Verify**

Run: `python3 ~/.bir/kit/scripts/verify.py full sandbox`, then `bash .github/scripts/check-agent-docs.sh`
Expected: both succeed. The number of tests is Step 1's plus three.

Run: `modules/ndopify-sandbox/sandbox.sh all`, with ports 8090, 8081, 8082 and 8083 free
Expected: it prints four `/sandbox/sign-in` links, the offer link and the public listings. Open the `busy-agent` link: the home
page of Partner Central shows. Stop it with `Ctrl-C`: the four ports are free again.

- [ ] **Step 8: Commit** — `refactor(sandbox): rename ndopify-demo to ndopify-sandbox`

### Task 2: The mention in PRODUCT.md

**Files:** Modify: `PRODUCT.md:180`

- [ ] **Step 1:** On the line that ends "a local, never-deployed mock of the server for demos (`ndopify-demo`).", change
  `ndopify-demo` to `ndopify-sandbox`. Change nothing else (*Global Constraints*: the user's authorization).

- [ ] **Step 2: Check**

Run: `git diff --numstat origin/main -- PRODUCT.md`
Expected: `1	1	PRODUCT.md`

- [ ] **Step 3: Commit** — `docs(product): name the module ndopify-sandbox`. The PR body says that the user authorized this one-line change
  while #912 was groomed.

## QA

The sandbox is never deployed: run this on a local checkout, on the story's branch before the merge or on `main` after it.
After this story, #911's QA scripts start with `modules/ndopify-sandbox/sandbox.sh all` instead of the command they name.

```yaml
- ac: AC1
  type: manual
  title: One command starts the sandbox under its new name, and its links open the apps
  as: busy-agent
  start: "partner-central: /"
  steps:
    - Run "modules/ndopify-sandbox/sandbox.sh all" from the repository root and wait for "Stop: Ctrl-C"
    - Open the "busy-agent" sign-in link it prints
  expect:
    - The printed sign-in links start with "http://localhost:8090/sandbox/sign-in"
    - Partner Central opens signed in, with the list "Mes mandats"
    - The customers' names still end with "(démo)"
  note: No test runs the script. The profile's sandbox start command is the one of step 1.
- ac: AC2
  type: covered
  title: The sandbox's routes answer under /sandbox/, and the old ones are gone
  note: The mock's own routing decides it, and the endpoint tests call it over HTTP; it is never deployed.
- ac: AC3
  type: covered
  title: The build, the CI, the profile and the agent instructions name the module that exists
  note: A test reads those files; TEST runs none of them.
- ac: AC4
  type: covered
  title: The personas, the data and the answers are the same as before
  note: The module's existing tests pin them, and the rename changes only names in those tests.
```
