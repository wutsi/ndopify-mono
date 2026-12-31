# server: the TEST server no longer sleeps after an idle period and stays within its memory quota: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#1006](https://github.com/wutsi/ndopify-mono/issues/1006) (`UI: no`, bug)
**Base:** 23506b4a744f96e2d68ec9e761291ea2d6aed764
**Builds on:** none

**Stands on:** merged #1003 (PR #1004) — TEST inherits the base 15-minute Listing crons, removing the every-second job
that drove the server's memory growth; merged #996 (PR #997) and #1000 (PR #1001) — the `Health check` step and
`.github/scripts/wait-for-health.sh` in the four `*-main.yml` deploy workflows, and each module's
`TestDeployHealthCheckTest` pattern of reading its own workflow file and running a step against a stub; Heroku's dyno
plans, as documented on Heroku on 2026-12-31: Eco is 512 MB and sleeps after 30 minutes without HTTP traffic, Basic is
512 MB always on, Standard-2X is 1 GB always on, Standard-1X is 512 MB. Paths below are relative to the repository
root.

**Goal:** Each of the four TEST apps' `deploy-test` jobs puts its `web` dyno on an always-on type — `standard-2x`
(1 GB) for `ndopify-server-test`, `basic` (512 MB) for `ndopify-partner-central-test`, `ndopify-esignature-test` and
`ndopify-web-test` — so no TEST app sleeps after 30 minutes without traffic (the first request after the sleep got
Heroku's 503 during the 15–17 s boot) and the server's process stays within its dyno's memory quota (no recurring
`Error R14`). No application code, endpoint, DTO, migration, configuration key or page changes.

**Architecture:** CI configuration only. Each `deploy-test` job gains a `Set the dyno type` step between its
`Prepare Heroku Files` step (which installs the Heroku CLI and deploys) and its `Health check` step, running
`heroku ps:scale --app "$HEROKU_APP" web=1:<type>`; the existing health check then waits for the app to answer HTTP
200 after the resize. One Kotlin test per module, `TestDeployDynoTest` in each app's `config` package, reads its own
workflow file, asserts the step sits between the deployer and the health check, and runs the step's shell against a
stub `heroku` CLI printing its arguments — the `TestDeployHealthCheckTest` pattern. No structural change to
`ARCHITECTURE.md`: no module, dependency, external system, endpoint, DTO or migration is added or removed, and its
*Deployment* section stays true (Heroku is already the deployment target, and the file names no dyno type).

**Tech Stack:** GitHub Actions YAML, Bash, the Heroku CLI (`heroku ps:scale`), Kotlin, `kotlin.test`, Maven
(`-Pfast`).

**Spec:** the enriched body of story #1006 (`AC1`–`AC5`, the decisions in its `## QA` checklist, dependencies, risks,
assumptions and out of scope) and its investigation record `.bir/stories/1006/investigation.md`. No prototype:
`UI:` is `no`; the story has no PRD (a QA bug whose parent is story #959).

## File Structure

| File | Change |
| --- | --- |
| `.github/workflows/ndopify-server-main.yml` | `deploy-test`: new `Set the dyno type` step after `Prepare Heroku Files` and before `Health check`, scaling `ndopify-server-test` to `web=1:standard-2x` |
| `.github/workflows/ndopify-partner-central-main.yml` | Same step for `ndopify-partner-central-test` with `web=1:basic` |
| `.github/workflows/ndopify-esignature-main.yml` | Same step for `ndopify-esignature-test` with `web=1:basic` |
| `.github/workflows/ndopify-web-main.yml` | Same step for `ndopify-web-test` with `web=1:basic` |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/TestDeployDynoTest.kt` | New: `AC1` — `ndopify-server-main`'s `deploy-test` scales `ndopify-server-test` to `web=1:standard-2x` after the deploy and before the health check |
| `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/config/TestDeployDynoTest.kt` | New: `AC3` — same assertion for `ndopify-partner-central-main` and `web=1:basic` |
| `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/config/TestDeployDynoTest.kt` | New: `AC4` — same assertion for `ndopify-esignature-main` and `web=1:basic` |
| `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/config/TestDeployDynoTest.kt` | New: `AC5` — same assertion for `ndopify-web-main` and `web=1:basic` |

No other file changes: the app jars, their `application-test.yml`, `Procfile`, `system.properties`, `scripts/qa-*.py`,
`.agents/project-profile.yaml`, the workflows' `Health check` step and `wait-for-health.sh`, `AGENTS.md`,
`ARCHITECTURE.md`, the READMEs and `GLOSSARY.md` stay as they are. The deploy workflow sets the dyno type, not a
manual change on the Heroku app, so every deploy keeps it — the way the workflows already set the TEST apps' config
vars. **Data repair:** none — the bug wrote no data.

## Global Constraints

- **OPS-19.** The dyno type is configuration of the TEST environment only: each `deploy-test` job sets it for its own
  `-test` Heroku app; no PROD app is named (the server has no PROD workflow).
- **OPS-23.** The capacity is stated: the server's process reached 544 MB right after boot and up to 833 MB under the
  old every-second crons (`## Root cause` evidence), so the server takes the 1 GB `standard-2x` type; the three web
  apps have no memory overrun evidence and take the smallest always-on tier (`basic`, 512 MB).
- **OPS-1, OPS-2, OPS-16.** No new network call, retry or health surface is added: the `Set the dyno type` step runs
  one `heroku ps:scale` CLI call, and `Health check` keeps polling the app's own `GET /actuator/health`.
- **KISS-1, KISS-5, DRY-1, YAGNI-1.** One step per workflow and one small test per module, mirroring
  `TestDeployHealthCheckTest`; no shared script, new action or reusable workflow; no 503 retry in the QA scripts
  (that would hide the sleep instead of removing its cause) and no keep-alive ping (Eco's shared 1,000-hour pool
  cannot keep four apps awake).
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** Each module's `AC<n>` test is written first and seen red on the grooming
  tree; it asserts the observable command the step runs by executing the step's shell against a stub `heroku` CLI,
  uses `kotlin.test` and names its `AC<n>` label; no Spring context.
- **SOC-1, DOC-2, DOC-3, DOC-7.** No comment narrates the fix; the comment on the `ps:scale` line says only why that
  type; no edit to `AGENTS.md`, `ARCHITECTURE.md`, a README or `GLOSSARY.md`.
- **BIND-1.** The repository already has the four `deploy-test` jobs, the Heroku CLI installed by `Prepare Heroku
  Files`, the `TestDeployHealthCheckTest` pattern and the modules' test suites; the plan invents no mechanism.

## Review Focus

- **A workflow left on the wrong type or app:** a `Set the dyno type` step present but targeting the wrong app or
  type, or ordered before the CLI is installed or after the health check — each module's test asserts the exact
  `ps:scale --app <app> web=1:<type>` arguments and the step order.
- **The server's memory quota:** `standard-2x` is 1 GB; picking `basic` (512 MB) would leave the observed 544 MB boot
  memory over quota (`Error R14`) — the server's `AC1` test pins `web=1:standard-2x`, and the story's `AC2` QA script
  reads the live logs.
- **A retry slipped into the QA scripts:** `scripts/qa-sign-in.py` and `scripts/qa_common.py` stay untouched and keep
  failing on a 503; the fix is the dyno type, not a retry.
- **The quantity:** `ps:scale web=1:<type>` sets the quantity to 1 and the type in one call; a type-only change
  (`ps:type`) could leave another quantity. The tests assert `web=1:<type>`.

## Steps

### Step 1: Write the regression tests first and see them red

- **Files:** create the four `TestDeployDynoTest.kt` in the *File Structure*.
- Each class is the snippet below for its module. The four differ only in package, workflow file, app name, type,
  `AC<n>` label, the test name's subject (`the server`, `Partner Central`, `the E-signature portal`, `the public
  site`) and the KDoc's second line: the server's KDoc is the snippet's, while the three web apps' KDoc says `...
  must put the TEST Partner Central app's / the TEST E-signature portal app's / the TEST public site app's web dyno
  on an always-on type, so it no longer sleeps after 30 minutes idle (the next request then gets Heroku's 503 during
  the 15-17 s boot).` — no memory sentence.

| Module | Package | Workflow | App | Type | `AC<n>` | Test name's subject |
| --- | --- | --- | --- | --- | --- | --- |
| `ndopify-server` | `com.wutsi.ndopify.config` | `ndopify-server-main.yml` | `ndopify-server-test` | `standard-2x` | `AC1` | `the server` |
| `ndopify-partner-central` | `com.wutsi.ndopify.npc.config` | `ndopify-partner-central-main.yml` | `ndopify-partner-central-test` | `basic` | `AC3` | `Partner Central` |
| `ndopify-esignature` | `com.wutsi.ndopify.esignature.config` | `ndopify-esignature-main.yml` | `ndopify-esignature-test` | `basic` | `AC4` | `the E-signature portal` |
| `ndopify-web` | `com.wutsi.ndopify.web.config` | `ndopify-web-main.yml` | `ndopify-web-test` | `basic` | `AC5` | `the public site` |

The test name is `<AC<n>> - the TEST deploy puts <subject> on an always-on web dyno
(`AC3 - the TEST deploy puts Partner Central on an always-on web dyno`, and so on).

```kotlin
package com.wutsi.ndopify.config

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `ndopify-server-main.yml`'s `deploy-test` job must put the TEST server's web dyno on an always-on 1 GB type, so it no
 * longer sleeps after 30 minutes idle (the next request then gets Heroku's 503 during the 15-17 s boot) and its
 * process stays within its memory quota (`Error R14` on the 512 MB tiers).
 */
class TestDeployDynoTest {
    private val deployTest = File("../..", ".github/workflows/ndopify-server-main.yml")
        .readText()
        .substringAfter("\n    deploy-test:")

    @Test
    fun `AC1 - the TEST deploy puts the server on an always-on web dyno`() {
        val deployer = deployTest.indexOf("heroku-jvm-application-deployer-4.0.14.jar")
        val dyno = deployTest.indexOf("name: Set the dyno type")
        val check = deployTest.indexOf("wait-for-health.sh")
        assertTrue(deployer >= 0, "the deploy-test job does not run the Heroku deployer")
        assertTrue(dyno > deployer, "the dyno type is not set after the Heroku CLI is installed")
        assertTrue(check > dyno, "the dyno type is not set before the health check")

        assertEquals("ps:scale --app ndopify-server-test web=1:standard-2x", dynoScaleArgs())
    }

    private fun dynoScaleArgs(): String {
        val step = deployTest.substringAfter("name: Set the dyno type")
        val script = step.substringAfter("run: |\n")
            .lines()
            .takeWhile { it.isBlank() || it.startsWith("                    ") }
            .joinToString("\n") { it.trimStart() }
        val app = Regex("HEROKU_APP:\\s*(\\S+)").find(step)?.groupValues?.get(1)
            ?: error("the Set the dyno type step sets no HEROKU_APP")
        val dir = Files.createTempDirectory("dyno-type").toFile()
        try {
            val bin = File(dir, "bin").apply { mkdirs() }
            File(bin, "heroku").apply {
                writeText("#!/usr/bin/env bash\nprintf '%s\\n' \"\$*\"\n")
                setExecutable(true)
            }
            val process = ProcessBuilder("bash", "-e", "-c", script)
                .directory(dir)
                .redirectErrorStream(true)
                .apply {
                    environment()["PATH"] = "${bin.absolutePath}:${System.getenv("PATH")}"
                    environment()["HEROKU_APP"] = app
                }
                .start()
            val output = process.inputStream.bufferedReader().readText()
            assertEquals(0, process.waitFor(), output)
            return output.trim()
        } finally {
            dir.deleteRecursively()
        }
    }
}
```

- **Run red (TDD-4):** from each module run `mvn -Pfast test -Dtest=TestDeployDynoTest`; on the grooming tree each
  fails with `the dyno type is not set after the Heroku CLI is installed` (the workflow has no `Set the dyno type`
  step yet). Quote that failure in the pull request. In `ndopify-partner-central`, `-Pfast` also runs the module's
  npm page-script tests in the `test` phase.

### Step 2: Set the dyno type in the four TEST deploy workflows

- **Files:** modify the four `*-main.yml` in the *File Structure*.
- In each `deploy-test` job, insert a `Set the dyno type` step between its `Prepare Heroku Files` step and its
  `Health check` step: the snippet below for the server, and for the three web apps the same step with the app name
  of the *File Structure*, the comment `# Always on: an Eco dyno sleeps after 30 min without traffic and answers the
  next request 503 during the boot.` and the last line
  `heroku ps:scale --app "$HEROKU_APP" web=1:basic`.

```yaml
            -   name: Set the dyno type
                env:
                    HEROKU_APP: ndopify-server-test
                    HEROKU_API_KEY: ${{secrets.HEROKU_API_KEY}}
                run: |
                    # Always on, 1 GB: an Eco dyno sleeps after 30 min without traffic (503 during the boot), and the process exceeds 512 MB (R14).
                    heroku ps:scale --app "$HEROKU_APP" web=1:standard-2x
```

- The `Health check` step stays after it: scaling restarts the dyno when the type changes, and `wait-for-health.sh`
  waits for `GET /actuator/health` to answer HTTP 200 for up to five minutes.

### Step 3: Run the tests and see them green

- From each module run `mvn -Pfast test -Dtest=TestDeployDynoTest`: each passes.
- From each module run `mvn -Pfast test -Dtest=TestDeployHealthCheckTest`: each still passes (the `Health check` step
  follows the deploy).

## QA

```yaml
- ac: AC1
  type: manual
  title: The TEST server answers the QA sign-in after an idle period
  as: busy-agent
  start: "server: GET /v1/tenants, then POST /v1/qa/sign-in"
  steps:
    - "Once this story's deploy-test run is the current release on ndopify-server-test (heroku releases --app ndopify-server-test), leave the app without any HTTP request for at least 30 minutes."
    - "Run the QA sign-in as busy-agent against the TEST server: python3 scripts/qa-sign-in.py busy-agent \"$NDOPIFY_SERVER_URL\" https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com /tmp/qa-state.json"
    - "Read the Heroku logs of ndopify-server-test around the request: heroku logs --app ndopify-server-test --num 500."
  expect:
    - "The sign-in prints Signed in as busy-agent for ndopify-partner-central-test-1c1ff4528350.herokuapp.com without HTTP 503, and answers at once, with no 15-17 s dyno boot."
    - "The Heroku logs show no Idling, Unidling or State changed from down to starting around the request."
    - "heroku ps --app ndopify-server-test lists web.1 on standard-2x (always on)."
  note: "was #959 AC3 and AC8 — the before-1 set-up step failed before either ran; TestDeployDynoTest (AC1) pins the workflow to web=1:standard-2x, and Heroku's 30-minute idle behaviour can only be observed on TEST. Needs QA_SIGN_IN_SECRET in the environment; the script never prints it."
- ac: AC2
  type: manual
  title: The TEST server's process stays within its dyno's memory quota
  as: a Heroku CLI session signed in to the ndopify-server-test app
  start: "server: heroku logs --app ndopify-server-test"
  steps:
    - "Once this story's deploy-test run is the current release on ndopify-server-test (heroku releases --app ndopify-server-test), run heroku logs --app ndopify-server-test --num 1500 and read its Process running mem= lines and any Error R14 lines."
    - "Run heroku ps --app ndopify-server-test and read web.1's dyno type."
    - "Watch heroku logs --app ndopify-server-test --tail for twenty minutes while the scheduled jobs and a QA check run."
  expect:
    - "heroku ps lists web.1 on standard-2x (1 GB)."
    - "No Error R14 (Memory quota exceeded) line appears in the window."
    - "Every Process running mem= line stays under the 1 GB quota (under 1024M, under 100%)."
  note: "No repository test can observe a live dyno's process memory; TestDeployDynoTest (AC1) pins the 1 GB standard-2x type whose quota covers the observed 526-833 MB. The growth came from the every-second Listing crons that #1003 removed, so the window must include a fresh Listing and a QA check."
- ac: AC3
  type: manual
  title: Partner Central's TEST app answers after an idle period without a 503
  as: a Heroku CLI session signed in to the ndopify-partner-central-test app
  start: "partner-central: GET /actuator/health"
  steps:
    - "Once this story's deploy-test run is the current release on ndopify-partner-central-test (heroku releases --app ndopify-partner-central-test), leave the app without any HTTP request for at least 30 minutes."
    - "Open GET https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com/actuator/health."
    - "Read the Heroku logs around the request: heroku logs --app ndopify-partner-central-test --num 500."
  expect:
    - "GET /actuator/health answers HTTP 200 with {\"status\":\"UP\"} at once, with no Heroku 503 during a boot window."
    - "The Heroku logs show no Idling, Unidling or State changed from down to starting around the request."
    - "heroku ps --app ndopify-partner-central-test lists web.1 on basic (always on)."
  note: "TestDeployDynoTest (AC3) pins the workflow to web=1:basic; Heroku's 30-minute idle behaviour can only be observed on TEST."
- ac: AC4
  type: manual
  title: The E-signature portal's TEST app answers after an idle period without a 503
  as: a Heroku CLI session signed in to the ndopify-esignature-test app
  start: "esignature: GET /actuator/health"
  steps:
    - "Once this story's deploy-test run is the current release on ndopify-esignature-test (heroku releases --app ndopify-esignature-test), leave the app without any HTTP request for at least 30 minutes."
    - "Open GET https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com/actuator/health."
    - "Read the Heroku logs around the request: heroku logs --app ndopify-esignature-test --num 500."
  expect:
    - "GET /actuator/health answers HTTP 200 with {\"status\":\"UP\"} at once, with no Heroku 503 during a boot window."
    - "The Heroku logs show no Idling, Unidling or State changed from down to starting around the request."
    - "heroku ps --app ndopify-esignature-test lists web.1 on basic (always on)."
  note: "TestDeployDynoTest (AC4) pins the workflow to web=1:basic; Heroku's 30-minute idle behaviour can only be observed on TEST."
- ac: AC5
  type: manual
  title: The public site's TEST app answers after an idle period without a 503
  as: a Heroku CLI session signed in to the ndopify-web-test app
  start: "web: GET /actuator/health"
  steps:
    - "Once this story's deploy-test run is the current release on ndopify-web-test (heroku releases --app ndopify-web-test), leave the app without any HTTP request for at least 30 minutes."
    - "Open GET https://ndopify-web-test-97e7bcf0539c.herokuapp.com/actuator/health."
    - "Read the Heroku logs around the request: heroku logs --app ndopify-web-test --num 500."
  expect:
    - "GET /actuator/health answers HTTP 200 with {\"status\":\"UP\"} at once, with no Heroku 503 during a boot window."
    - "The Heroku logs show no Idling, Unidling or State changed from down to starting around the request."
    - "heroku ps --app ndopify-web-test lists web.1 on basic (always on)."
  note: "TestDeployDynoTest (AC5) pins the workflow to web=1:basic; Heroku's 30-minute idle behaviour can only be observed on TEST."
```
