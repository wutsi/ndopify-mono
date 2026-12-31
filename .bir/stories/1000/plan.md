# server, npc, esignature, web: the TEST deploy health check polls a single-slash /actuator/health: implementation plan

**Story:** [#1000](https://github.com/wutsi/ndopify-mono/issues/1000) (`UI: no`, bug)
**Base:** dd4f03214ff75778a570b5744225532c212c2912
**Builds on:** none

**Stands on:** merged #996 (#997) — the `Health check` step and `.github/scripts/wait-for-health.sh` in the four
`*-main.yml` deploy workflows; Heroku CLI `apps:info --json` returning `.app.web_url` with a trailing slash (the
investigation's evidence); and each module's `TestDeployHealthCheckTest` pattern of reading its own workflow file.
Paths below are relative to the repository root.

**Goal:** the `deploy-test` job of `ndopify-server-main`, `ndopify-partner-central-main`, `ndopify-esignature-main`
and `ndopify-web-main` polls `https://<app>.herokuapp.com/actuator/health` with a single slash when Heroku's
`web_url` ends in `/`, so the `Health check` step reports HTTP 200 and the job concludes success on a healthy app
instead of failing after 300 s on Heroku's HTTP 400.

**Architecture:** CI configuration only; no application code, endpoint, DTO, migration or dependency changes, and no
structural change to `ARCHITECTURE.md` (its *Deployment* section stays true). One line added to the `Health check`
step of each of the four workflows (`url="${url%/}"` after the `url=$(...)` line), and one regression test added to
each module's `TestDeployHealthCheckTest`, which executes that workflow's `Health check` step against a stubbed
`heroku` CLI returning a trailing-slash `web_url`. No prototype: `UI:` is `no`.

**Tech Stack:** GitHub Actions YAML, Bash, Kotlin, `kotlin.test`, Maven (`-Pfast`).

**Spec:** the enriched body of story #1000 (`AC1`–`AC4`, Dependencies, risks, assumptions and out of scope) and its
investigation record `.bir/stories/1000/investigation.md`. It builds on merged #996, whose plan
(`.bir/stories/996/plan.md`) added the step and the shared script.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/TestDeployHealthCheckTest.kt` | New regression test `AC1` plus the `healthCheckUrl` helper: runs the `Health check` step of `ndopify-server-main` against a trailing-slash `web_url` and asserts the single-slash `/actuator/health` URL |
| `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/config/TestDeployHealthCheckTest.kt` | Same regression test for `ndopify-partner-central-main` (`AC2`) |
| `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/config/TestDeployHealthCheckTest.kt` | Same regression test for `ndopify-esignature-main` (`AC3`) |
| `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/config/TestDeployHealthCheckTest.kt` | Same regression test for `ndopify-web-main` (`AC4`) |
| `.github/workflows/ndopify-server-main.yml` | `Health check` step: strip a trailing slash from the resolved `web_url` (`url="${url%/}"`) before calling `wait-for-health.sh` |
| `.github/workflows/ndopify-partner-central-main.yml` | Same line in its `Health check` step |
| `.github/workflows/ndopify-esignature-main.yml` | Same line in its `Health check` step |
| `.github/workflows/ndopify-web-main.yml` | Same line in its `Health check` step |

No other file changes: `.github/scripts/wait-for-health.sh`, its `WaitForHealthScriptTest`, the apps' `/actuator/health`
exposure, `AGENTS.md`, `ARCHITECTURE.md`, the READMEs and `GLOSSARY.md` stay as they are.

## Global Constraints

- **DRY-1, KISS-1, YAGNI-1.** One normalization line per workflow and one test per module; `wait-for-health.sh` is
  not changed (the investigation ruled it out), no new action, reusable workflow or script is added.
- **TDD-2, TDD-4, TDD-8.** Each module's regression test is written first and seen red, is named after its `AC<n>`,
  and asserts the observable URL the `Health check` step passes to the script by running the step's shell.
- **SOC-1, DOC-2, DOC-3, DOC-7.** No comment narrates the fix; no edit to `AGENTS.md`, `ARCHITECTURE.md`, a README
  or `GLOSSARY.md`.
- **OPS-1, OPS-2, OPS-16.** The check still polls the app's own `GET /actuator/health`; the script's explicit curl
  timeouts and bounded, jittered retries stay unchanged.
- **BIND-1.** The repository already has the workflow step, the shared script, a stubbed-CLI test pattern
  (`WaitForHealthScriptTest` drives a real loopback server) and the modules' test suites; the plan adds no mechanism.

## Steps

### Step 1: Write the regression tests first and see them red

- **Files:** modify the four `TestDeployHealthCheckTest.kt` files in the *File Structure*.
- In each class, add the imports `java.nio.file.Files` and `kotlin.test.assertEquals`, the private helper
  `healthCheckUrl` below and one test method named after its module. The helper reads the `Health check` step's
  `run:` block from the class's already-read `deployTest` (the lines after `run: |` indented 20 spaces), then runs
  it with `bash -e -c` in a temp directory whose `PATH` starts with a stub `heroku` printing
  `{"app":{"web_url":"<webUrl>"}}` and whose `.github/scripts/wait-for-health.sh` echoes its first argument; it
  returns the polled URL and removes the temp directory in a `finally`.
- The server module's class ends with the snippet below; the other three differ only in package, module and app
  name in the URL, and the `AC<n>` label (`AC2` partner-central, `AC3` e-signature, `AC4` web):

```kotlin
    private fun healthCheckUrl(webUrl: String): String {
        val script = deployTest.substringAfter("name: Health check")
            .substringAfter("run: |\n")
            .lines()
            .takeWhile { it.isBlank() || it.startsWith("                    ") }
            .joinToString("\n") { it.trimStart() }
        val dir = Files.createTempDirectory("health-check").toFile()
        try {
            val bin = File(dir, "bin").apply { mkdirs() }
            File(bin, "heroku").apply {
                writeText("#!/usr/bin/env bash\nprintf '%s\\n' '{\"app\":{\"web_url\":\"$webUrl\"}}'\n")
                setExecutable(true)
            }
            File(dir, ".github/scripts/wait-for-health.sh").apply {
                parentFile.mkdirs()
                writeText("#!/usr/bin/env bash\nprintf '%s\\n' \"\$1\"\n")
                setExecutable(true)
            }
            val process = ProcessBuilder("bash", "-e", "-c", script)
                .directory(dir)
                .redirectErrorStream(true)
                .apply { environment()["PATH"] = "${bin.absolutePath}:${System.getenv("PATH")}" }
                .start()
            val output = process.inputStream.bufferedReader().readText()
            assertEquals(0, process.waitFor(), output)
            return output.trim()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `AC1 - the health check polls a single-slash actuator health URL when Heroku returns a trailing slash`() {
        assertEquals(
            "https://ndopify-server-test.herokuapp.com/actuator/health",
            healthCheckUrl("https://ndopify-server-test.herokuapp.com/"),
        )
    }
```

- The test names are:
  - server: `AC1 - the health check polls a single-slash actuator health URL when Heroku returns a trailing slash`
  - partner-central: `AC2 - the health check polls a single-slash actuator health URL when Heroku returns a trailing slash`
  - e-signature: `AC3 - the health check polls a single-slash actuator health URL when Heroku returns a trailing slash`
  - public site: `AC4 - the health check polls a single-slash actuator health URL when Heroku returns a trailing slash`
- **Run red (TDD-4):** from the repository root, run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TestDeployHealthCheckTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  The new test fails with `expected: <https://ndopify-server-test.herokuapp.com/actuator/health> but was:
  <https://ndopify-server-test.herokuapp.com//actuator/health>`, while the existing
  `AC1 - the TEST deploy fails when the server does not boot` test still passes. The other three modules fail the
  same way with their commands from Step 2. Quote the failure in the pull request.

### Step 2: Strip a trailing slash in each workflow's Health check step

- **Files:** modify `.github/workflows/ndopify-server-main.yml`, `.github/workflows/ndopify-partner-central-main.yml`,
  `.github/workflows/ndopify-esignature-main.yml` and `.github/workflows/ndopify-web-main.yml`.
- In each `deploy-test` job's `Health check` step, add `url="${url%/}"` right after
  `url=$(heroku apps:info --app "$HEROKU_APP" --json | jq -r '.app.web_url')`, before
  `.github/scripts/wait-for-health.sh "$url/actuator/health"`. The server's step becomes:

```yaml
            -   name: Health check
                env:
                    HEROKU_APP: ndopify-server-test
                    HEROKU_API_KEY: ${{secrets.HEROKU_API_KEY}}
                run: |
                    url=$(heroku apps:info --app "$HEROKU_APP" --json | jq -r '.app.web_url')
                    url="${url%/}"
                    .github/scripts/wait-for-health.sh "$url/actuator/health"
```

- The other three workflows get the same added line in their own `Health check` step, with their existing
  `HEROKU_APP` (`ndopify-partner-central-test`, `ndopify-esignature-test`, `ndopify-web-test`) unchanged. Keep every
  existing step, env var, secret and comment unchanged; `.github/scripts/wait-for-health.sh` is not edited.
- `url="${url%/}"` removes one trailing `/` when present and leaves a slash-less URL untouched, so
  `"$url/actuator/health"` is `https://<app>.herokuapp.com/actuator/health` for Heroku's `https://<app>.herokuapp.com/`.
- **Run green:** from the repository root:

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TestDeployHealthCheckTest' -Dsurefire.failIfNoSpecifiedTests=false
mvn -Pfast -pl modules/ndopify-partner-central -am test-compile surefire:test -Dtest='TestDeployHealthCheckTest' -Dsurefire.failIfNoSpecifiedTests=false
mvn -Pfast -pl modules/ndopify-esignature -am test -Dtest='TestDeployHealthCheckTest' -Dsurefire.failIfNoSpecifiedTests=false
mvn -Pfast -pl modules/ndopify-web -am test -Dtest='TestDeployHealthCheckTest' -Dsurefire.failIfNoSpecifiedTests=false
```

- Each run exits 0 with both tests of each module's `TestDeployHealthCheckTest` passing (partner-central pairs
  `test-compile surefire:test` to skip its unrelated page-script npm tests).

**Data repair:** none. The failed health check only polled a URL and failed; no migration, stored row or deployed
artifact was left half-written, and the next merge to `main` runs `deploy-test` again with the fixed step.

## Review Focus

- A fix inside `.github/scripts/wait-for-health.sh` (or trimming the slash after building the path): the
  investigation ruled the script out — it polls exactly the URL it is given; the normalization belongs where the
  faulty concatenation is, on the value resolved from Heroku.
- A hard-coded TEST URL instead of the resolved `web_url`, or a change to the `wait-for-health.sh
  "$url/actuator/health"` call: the existing `TestDeployHealthCheckTest` assertions must stay green.
- A regression test that only greps the workflow text for `url="${url%/}"`: it pins the implementation and passes
  for any other construct; the test must run the step's shell with a trailing-slash `web_url` and assert the polled
  URL.
- One workflow fixed and a sibling forgotten, or a copy-pasted module or `HEROKU_APP` name in a test.
- Any edit to `wait-for-health.sh`, `WaitForHealthScriptTest`, an app's `/actuator/health` exposure, `AGENTS.md`,
  `ARCHITECTURE.md`, a README or `GLOSSARY.md`.
- Domain language: no glossary term is introduced; the `Health check` step and `.github/scripts/wait-for-health.sh`
  keep the names #996 gave them.

## QA

```yaml
- ac: AC1
  type: manual
  title: "The server's TEST deploy health check polls GET /actuator/health with a single slash"
  as: "visitor"
  start: "server: GET /actuator/health"
  steps:
    - "Wait for the ndopify-server-main run triggered by this story's merge to main to finish."
    - "Open its deploy-test job and read the Health check step's log."
    - "Open GET /actuator/health on the TEST server."
  expect:
    - "The Health check step's log reports GET https://<ndopify-server-test host>/actuator/health answered HTTP 200 within the timeout, with a single slash before actuator."
    - "The deploy-test job concluded success."
    - "GET /actuator/health on the TEST server answers HTTP 200 with {\"status\":\"UP\"}."
  note: "The trailing-slash URL construction is proven by TestDeployHealthCheckTest (AC1), which runs the Health check step against a stubbed Heroku CLI returning https://ndopify-server-test.herokuapp.com/; this script proves the merged pipeline now polls the single-slash path against the live app and passes a healthy deploy."
- ac: AC2
  type: manual
  title: "Partner Central's TEST deploy health check polls GET /actuator/health with a single slash"
  as: "visitor"
  start: "partner-central: GET /actuator/health"
  steps:
    - "Wait for the ndopify-partner-central-main run triggered by this story's merge to main to finish."
    - "Open its deploy-test job and read the Health check step's log."
    - "Open GET /actuator/health on the TEST Partner Central app."
  expect:
    - "The Health check step's log reports GET https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com/actuator/health answered HTTP 200 within the timeout, with a single slash before actuator."
    - "The deploy-test job concluded success."
    - "GET /actuator/health on the TEST Partner Central app answers HTTP 200 with {\"status\":\"UP\"}."
  note: "The trailing-slash URL construction is proven by TestDeployHealthCheckTest (AC2), which runs the Health check step against a stubbed Heroku CLI returning https://ndopify-partner-central-test.herokuapp.com/; this script proves the merged pipeline now polls the single-slash path against the live app and passes a healthy deploy."
- ac: AC3
  type: manual
  title: "The e-signature portal's TEST deploy health check polls GET /actuator/health with a single slash"
  as: "visitor"
  start: "esignature: GET /actuator/health"
  steps:
    - "Wait for the ndopify-esignature-main run triggered by this story's merge to main to finish."
    - "Open its deploy-test job and read the Health check step's log."
    - "Open GET /actuator/health on the TEST e-signature portal."
  expect:
    - "The Health check step's log reports GET https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com/actuator/health answered HTTP 200 within the timeout, with a single slash before actuator."
    - "The deploy-test job concluded success."
    - "GET /actuator/health on the TEST e-signature portal answers HTTP 200 with {\"status\":\"UP\"}."
  note: "The trailing-slash URL construction is proven by TestDeployHealthCheckTest (AC3), which runs the Health check step against a stubbed Heroku CLI returning https://ndopify-esignature-test.herokuapp.com/; this script proves the merged pipeline now polls the single-slash path against the live app and passes a healthy deploy."
- ac: AC4
  type: manual
  title: "The public site's TEST deploy health check polls GET /actuator/health with a single slash"
  as: "visitor"
  start: "web: GET /actuator/health"
  steps:
    - "Wait for the ndopify-web-main run triggered by this story's merge to main to finish."
    - "Open its deploy-test job and read the Health check step's log."
    - "Open GET /actuator/health on the TEST public site."
  expect:
    - "The Health check step's log reports GET https://ndopify-web-test-97e7bcf0539c.herokuapp.com/actuator/health answered HTTP 200 within the timeout, with a single slash before actuator."
    - "The deploy-test job concluded success."
    - "GET /actuator/health on the TEST public site answers HTTP 200 with {\"status\":\"UP\"}."
  note: "The trailing-slash URL construction is proven by TestDeployHealthCheckTest (AC4), which runs the Health check step against a stubbed Heroku CLI returning https://ndopify-web-test.herokuapp.com/; this script proves the merged pipeline now polls the single-slash path against the live app and passes a healthy deploy."
```
