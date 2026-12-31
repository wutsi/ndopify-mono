# server: the TEST set-up warms every TEST app before a check: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#1006](https://github.com/wutsi/ndopify-mono/issues/1006) (`UI: no`, bug)
**Base:** 23506b4a744f96e2d68ec9e761291ea2d6aed764
**Builds on:** none

**Stands on:** the four TEST apps' public `GET /actuator/health` — the server's `PublicEndpoints` lists `/actuator/**`
and each web app's `SecurityConfiguration` permits `/actuator/health` anonymously, and the TEST profiles expose only
the `health` actuator endpoint; the deploy `Health check` (#996, PR #997, and #1000, PR #1001) already polls that
same endpoint through `.github/scripts/wait-for-health.sh`; the profile's `environment.test.before` hook, which bir's
`tester` and `bir-verify` run once before the story's checks (`~/.bir/kit/playbooks/environment/app.md`, *Set up*),
and `QaTestEnvironmentConfigTest`'s pattern of reading `.agents/project-profile.yaml` and the QA scripts' Kotlin
tests of the local `HttpServer` stub (`QaSetUpScriptEndpointTest`) plus the `python3 -c` module-constant pattern
(`QaCommonScriptTest`). Heroku's Eco plan sleeps after 30 minutes without HTTP traffic and answers the first request
with its own HTTP 503 during the 15–17 s boot (`.bir/stories/1006/investigation.md`). Paths below are relative to the
repository root.

The user rejected this story's previous plan (pinning each app's Heroku dyno to an always-on type): a dyno type is a
cost decision the user makes, never an agent's, and the only solution retained is a warm-up of all the TEST endpoints
before the checks. The rule is recorded in `AGENTS.md` (which `CLAUDE.md` imports as `@AGENTS.md`) in this plan's
scope. No dyno type, quantity, workflow, `Procfile` or JVM flag changes.

**Goal:** Every story's TEST set-up warms the four TEST apps up before it creates any data or runs a check:
`scripts/qa-warmup.py` polls each app's `GET /actuator/health` until it answers HTTP 200, tolerating Heroku's 503
while a sleeping Eco dyno boots. The profile's `environment.test.before` runs it before `scripts/qa-setup.py`, so
`scripts/qa-sign-in.py` and the checks find every app awake. No page, endpoint, DTO, migration, application
configuration key or dyno type changes.

**Architecture:** QA tooling and the TEST environment profile only: one new standard-library Python CLI
(`scripts/qa-warmup.py`, shaped like `scripts/qa-sign-in.py`), one new first step in the profile's
`environment.test.before`, one rule in `AGENTS.md`, a short section in `modules/ndopify-server/README.md`, and the
profile test plus a new Python-invoking Kotlin test in `modules/ndopify-server`'s test suite. No structural change to
`ARCHITECTURE.md`: no module, dependency, external system, endpoint, DTO or migration is added or removed, and its
*Deployment* section stays true (Heroku is still the deployment target, on the Eco plan).

**Tech Stack:** Python 3 standard library, YAML (profile), Kotlin and `kotlin.test`, Maven (`-Pfast`).

**Spec:** the enriched body of story #1006 (`AC1`–`AC5`, its assumptions, risks and out of scope) and its
investigation record `.bir/stories/1006/investigation.md`, as revised by the user's rejection of the dyno-type plan.
No prototype: `UI:` is `no`; the story has no PRD (a QA bug whose parent is story #959).

## File Structure

| File | Change |
| --- | --- |
| `scripts/qa-warmup.py` | New: polls every given URL's `GET /actuator/health` until HTTP 200, with bounded exponential backoff and jitter, a capped attempt count and a total time budget; exits 0 only once every app answered HTTP 200, non-zero naming each app still down and its last HTTP status or error |
| `.agents/project-profile.yaml` | `environment.test.before`: a new first step running `scripts/qa-warmup.py` with the four TEST app URLs and `timeout: 360`, before the existing `scripts/qa-setup.py` step |
| `AGENTS.md` | New *Heroku dyno types* rule under *Cross-module rules* (never decide to change a service's dyno type or quantity — cost; warm the TEST apps up instead); the *Verification on TEST* rule names `scripts/qa-warmup.py`; the env-only clause is pruned so the file stays within its 15,000 B budget |
| `modules/ndopify-server/README.md` | New *QA warm-up on TEST* section: the Eco sleep and 503 boot window, what `scripts/qa-warmup.py` does and its usage |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaWarmupScriptTest.kt` | New: `AC2` — the warm-up tolerates a booting app's 503 and exits 0 only after every app answers HTTP 200; names each app and its last status or error on timeout; prints its usage with no URL |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaTestEnvironmentConfigTest.kt` | `AC1`, `AC3`, `AC4`, `AC5` — the TEST set-up's first before step is `scripts/qa-warmup.py` and its command names the four TEST apps; update the `before` assertions to two steps and the `requires.env` assertion for `HEROKU_API_KEY` (#1005) |

No other file changes: `CLAUDE.md` stays the one-line `@AGENTS.md` import; `scripts/qa-setup.py`, `scripts/qa-cleanup.py`,
`scripts/qa-sign-in.py`, `scripts/qa_common.py`; the four `*-main.yml` deploy workflows, their `Health check` step
and `.github/scripts/wait-for-health.sh`; `ARCHITECTURE.md`, `CONTRIBUTING.md`, `GLOSSARY.md`; the applications'
`application*.yml`, `Procfile` and `system.properties`; every Heroku dyno type and quantity stays as it is.
**Data repair:** none — the bug wrote no data.

## Global Constraints

- **OPS-1, OPS-2, OPS-3, OPS-6.** Every warm-up request sets its timeout (`REQUEST_TIMEOUT_SECONDS = 10`); the script
  retries only the safe idempotent `GET`, with exponential backoff and jitter, a capped attempt count
  (`MAX_ATTEMPTS = 30`) and a total budget (`TIMEOUT_SECONDS = 300`) below the profile step's `timeout: 360`; it
  makes one request at a time (no thread pool); the budget is stated here and in the module README.
- **OPS-16.** No health surface changes: the warm-up reads the existing public `GET /actuator/health`, and the deploy
  `Health check` stays as it is.
- **KISS-1, KISS-5, DRY-1, YAGNI-1.** One small standard-library script, one profile step, one test class; mirrors
  `scripts/qa-sign-in.py` (standalone stdlib CLI, `main(argv)` returning an exit code) and the existing QA script
  tests' local `HttpServer` stub; no shared helper module, flag, 503 retry in the QA scripts or keep-alive workflow.
- **SOC-1, DOC-2, DOC-3, DOC-7.** The script's docstring and the README say what it is for and the non-obvious rule
  (the Eco sleep and the 503 boot window); no comment narrates the code; the new rule is a cost convention, not
  behaviour documentation; `AGENTS.md` stays within its 15,000 B budget with text pruned in the same PR, and
  `CLAUDE.md` is untouched.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** The `AC<n>` tests are written first and seen red on the grooming tree; they
  assert observable behaviour through the script's CLI and the profile's YAML, use `kotlin.test` and name their
  `AC<n>` labels; no Spring context, MySQL or SMTP.
- **SEC-4, TRUST-5, BIND-1.** The warm-up reads only the public health endpoint and prints only app URLs, HTTP statuses
  and request errors — no secret, token, e-mail address or header — and reads no environment variable; the plan
  reuses the existing `environment.test.before` hook and the apps' existing health endpoint.

## Review Focus

- **The warm-up is not before the QA set-up:** the step appears after `scripts/qa-setup.py`, in
  `environment.sandbox.before` instead of `environment.test.before`, or without one app's URL —
  `QaTestEnvironmentConfigTest` asserts `before[0]` is `scripts/qa-warmup.py` naming the four URLs and `before[1]` is
  `scripts/qa-setup.py`, and a failed step stops the set-up before any data is created (`app.md`, *Set up*).
- **An unbounded or non-tolerant poll:** a loop with no timeout, no backoff, no attempt cap, a 503 treated as
  success, or an error path that dumps a traceback instead of naming the app and its last status or error —
  `QaWarmupScriptTest` runs a stub that answers 503 then 200, a stub stuck on 503 plus an unreachable URL under a 1 s
  budget, and the no-argument usage.
- **A dyno type, quantity or memory change slipping back in:** no `heroku ps:scale`/`ps:type`, workflow, `Procfile`,
  `system.properties` or JVM flag edit; `AGENTS.md` carries the new rule.
- **`AGENTS.md` budget and the *Verification on TEST* text:** `QaTestEnvironmentConfigTest`'s AC3 test requires
  `environment.test`, `qa-setup.py`, `qa-cleanup.py`, `visitor`, `deploy-test`, `**Environment:** sandbox`,
  `NDOPIFY_SERVER_URL`, `QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN` inside that rule and the file ≤ 15,000 B;
  `.github/scripts/check-agent-docs.sh` runs in the PR's `agent-docs-pr.yml`.
- **The base's red `QaTestEnvironmentConfigTest`:** `environment.test.requires.env` carries `HEROKU_API_KEY` since
  #1005 while its assertion still lists five entries; this plan updates that assertion in the file it already edits,
  so the class runs green.

## Steps

### Step 1: Write the failing tests first and see them red

- **Files:** modify `QaTestEnvironmentConfigTest.kt`, create `QaWarmupScriptTest.kt`.
- In `QaTestEnvironmentConfigTest`, update the existing `AC1 - the profile configures TEST with its URLs, origins, QA
  personas, data steps and viewports` test's `requires.env` assertion for `HEROKU_API_KEY` (#1005), and its `before`
  assertion for the two steps:

  ```kotlin
        assertEquals(
            listOf(
                "HEROKU_API_KEY",
                "QA_SIGN_IN_SECRET",
                "QA_EMAIL_DOMAIN",
                "MAILPIT_SERVER_URL",
                "MAILPIT_USER",
                "MAILPIT_PASSWORD",
            ),
            map(test["requires"])["env"],
        )
  ```

  ```kotlin
        val before = test["before"] as List<*>
        assertEquals(2, before.size, "the TEST set-up must warm the apps up before the QA set-up")
        val setUp = map(before[1])
        assertEquals("python3 scripts/qa-setup.py {story} \${NDOPIFY_SERVER_URL} $PARTNER_CENTRAL", setUp["run"])
        assertEquals(1800, setUp["timeout"])
        assertNull(setUp["background"])
        assertNull(setUp["ready"])
  ```

- In the same class, add this story's `AC1`, `AC3`, `AC4` and `AC5` tests and the helper, after the `AC1` test:

  ```kotlin
    @Test
    fun `AC1 - the TEST set-up warms every TEST app before the QA set-up runs`() {
        val before = test["before"] as List<*>
        assertEquals(2, before.size)
        val warmUp = map(before[0])
        val setUp = map(before[1])
        val warmUpRun = warmUp["run"].toString()
        assertTrue(warmUpRun.startsWith("python3 scripts/qa-warmup.py \${NDOPIFY_SERVER_URL} "), warmUpRun)
        assertEquals(360, warmUp["timeout"])
        assertNull(warmUp["background"])
        assertNull(warmUp["ready"])
        assertTrue(setUp["run"].toString().startsWith("python3 scripts/qa-setup.py "), setUp["run"].toString())
    }

    @Test
    fun `AC3 - the TEST set-up's warm-up names Partner Central's TEST app`() {
        assertTrue(warmUpRun().contains(PARTNER_CENTRAL), warmUpRun())
    }

    @Test
    fun `AC4 - the TEST set-up's warm-up names the E-signature portal's TEST app`() {
        assertTrue(warmUpRun().contains(E_SIGNATURE), warmUpRun())
    }

    @Test
    fun `AC5 - the TEST set-up's warm-up names the public site's TEST app`() {
        assertTrue(warmUpRun().contains(PUBLIC_SITE), warmUpRun())
    }

    private fun warmUpRun(): String = map((test["before"] as List<*>)[0])["run"].toString()
  ```

- Create `QaWarmupScriptTest.kt` in `com.wutsi.ndopify.security.server.endpoint`:

  ```kotlin
package com.wutsi.ndopify.security.server.endpoint

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The Python QA warm-up (`scripts/qa-warmup.py`) against local stub apps. */
class QaWarmupScriptTest {
    @Test
    fun `AC2 - the warm-up waits out a booting app's 503 and exits 0 only after every app answers HTTP 200`() {
        val server = StubApp(failures = 1)
        val partnerCentral = StubApp(failures = 2)
        try {
            val run = runWarmup(listOf(server.url, partnerCentral.url))

            assertEquals(0, run.exitCode, run.output)
            assertTrue(server.requests.get() >= 2, "server requests: ${server.requests.get()}")
            assertTrue(
                partnerCentral.requests.get() >= 3,
                "partner-central requests: ${partnerCentral.requests.get()}",
            )
            assertTrue(run.stdout.contains("warmed up ${server.url}"), run.stdout)
            assertTrue(run.stdout.contains("warmed up ${partnerCentral.url}"), run.stdout)
        } finally {
            server.stop()
            partnerCentral.stop()
        }
    }

    @Test
    fun `AC2 - the warm-up exits non-zero naming each app and its last status when none answers HTTP 200 in time`() {
        val down = StubApp(failures = Int.MAX_VALUE)
        try {
            val unreachable = "http://127.0.0.1:${freePort()}"
            val run = runWarmupWithinOneSecond(listOf(down.url, unreachable))

            assertNotEquals(0, run.exitCode, run.output)
            assertTrue(run.stderr.contains(down.url), run.stderr)
            assertTrue(run.stderr.contains("HTTP 503"), run.stderr)
            assertTrue(run.stderr.contains(unreachable), run.stderr)
            assertTrue(run.stderr.contains("request failed"), run.stderr)
        } finally {
            down.stop()
        }
    }

    @Test
    fun `AC2 - the warm-up without an app URL prints its usage and exits non-zero`() {
        val run = runWarmup(emptyList())

        assertNotEquals(0, run.exitCode, run.output)
        assertTrue(run.stderr.contains("usage: qa-warmup.py <url> [<url> ...]"), run.stderr)
    }

    private fun runWarmup(urls: List<String>): Run =
        run(listOf("python3", "../../scripts/qa-warmup.py") + urls)

    // The script's timeout is a module constant, patched here so the refusal test does not wait 300 s.
    private fun runWarmupWithinOneSecond(urls: List<String>): Run {
        val code = """
            import importlib.util, sys
            spec = importlib.util.spec_from_file_location("qa_warmup", "../../scripts/qa-warmup.py")
            module = importlib.util.module_from_spec(spec)
            spec.loader.exec_module(module)
            module.TIMEOUT_SECONDS = 1
            sys.exit(module.main(["qa-warmup.py"] + sys.argv[1:]))
        """.trimIndent()
        return run(listOf("python3", "-c", code) + urls)
    }

    private fun run(command: List<String>): Run {
        val process = ProcessBuilder(command).start()
        val stdout = StringBuilder()
        val stderr = StringBuilder()
        val outReader = Thread { process.inputStream.bufferedReader().use { stdout.append(it.readText()) } }
        val errReader = Thread { process.errorStream.bufferedReader().use { stderr.append(it.readText()) } }
        outReader.start()
        errReader.start()
        assertTrue(process.waitFor(60, TimeUnit.SECONDS), "the warm-up timed out")
        outReader.join(5000)
        errReader.join(5000)
        return Run(process.exitValue(), stdout.toString(), stderr.toString())
    }

    private fun freePort(): Int = ServerSocket(0).use { it.localPort }

    private data class Run(val exitCode: Int, val stdout: String, val stderr: String) {
        val output: String get() = "$stdout\n$stderr"
    }

    private class StubApp(private val failures: Int) {
        val requests = AtomicInteger()
        private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val url: String get() = "http://127.0.0.1:${server.address.port}"

        init {
            server.createContext("/actuator/health") { exchange ->
                try {
                    val status = if (requests.incrementAndGet() <= failures) 503 else 200
                    val body = if (status == 200) """{"status":"UP"}""" else "Application Error"
                    val bytes = body.toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(status, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                } finally {
                    exchange.close()
                }
            }
            server.start()
        }

        fun stop() = server.stop(0)
    }
}
  ```

- **Run red (TDD-4):** from the repository root run
  `mvn -q -Pfast -pl modules/ndopify-server -am test -Dtest='QaWarmupScriptTest,QaTestEnvironmentConfigTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  on the grooming tree the new profile tests fail (`expected: <2> but was: <1>` on the set-up's `before` steps) and
  `QaWarmupScriptTest` fails because `../../scripts/qa-warmup.py` does not exist yet. Quote both failures in the pull
  request.

### Step 2: Add the warm-up script

- **Files:** create `scripts/qa-warmup.py`.
- The script is the snippet below, exactly:

  ```python
#!/usr/bin/env python3
"""Warm the TEST apps up before a story's check, so a sleeping Heroku dyno has answered HTTP 200.

Usage: qa-warmup.py <url> [<url> ...]

The four TEST apps run on Heroku Eco dynos that sleep after 30 minutes without HTTP traffic; the first request
after the sleep unidles the dyno and Heroku answers HTTP 503 while it boots (15-17 s). This command polls
`GET <url>/actuator/health` of every URL until each answers HTTP 200, tolerating the 503 of a booting app. It
exits 0 once every app answered HTTP 200, and non-zero naming each app still down and its last status or error
when one does not answer within the timeout. Python 3 standard library only.
"""

from __future__ import annotations

import random
import sys
import time
import urllib.error
import urllib.request

REQUEST_TIMEOUT_SECONDS = 10
TIMEOUT_SECONDS = 300
BACKOFF_INITIAL_SECONDS = 1
BACKOFF_MAX_SECONDS = 8
MAX_ATTEMPTS = 30


def health(url: str) -> tuple[int, str]:
    """GETs `<url>/actuator/health`; returns `(200, "")` or the status or error detail."""
    request = urllib.request.Request(url.rstrip("/") + "/actuator/health", method="GET")
    try:
        with urllib.request.urlopen(request, timeout=REQUEST_TIMEOUT_SECONDS) as response:
            response.read()
            return response.status, ""
    except urllib.error.HTTPError as error:
        return error.code, ""
    except (urllib.error.URLError, TimeoutError, OSError) as error:
        return 0, f"request failed: {error}"


def still_down(pending: dict[str, tuple[int, str]]) -> str:
    return ", ".join(f"{url} (last: {last})" for url, (_, last) in pending.items())


def warm_up(urls: list[str]) -> None:
    """Polls every URL's health endpoint until each answers HTTP 200, within `TIMEOUT_SECONDS`."""
    deadline = time.monotonic() + TIMEOUT_SECONDS
    pending = {url.rstrip("/"): (0, "") for url in urls}
    attempt = 0
    while pending:
        attempt += 1
        for url in list(pending):
            status, detail = health(url)
            if status == 200:
                print(f"warmed up {url}: GET {url}/actuator/health answered HTTP 200")
                del pending[url]
            else:
                count, _ = pending[url]
                pending[url] = (count + 1, f"HTTP {status}" if status else detail)
        if not pending:
            return
        exceeded = {url: state for url, state in pending.items() if state[0] >= MAX_ATTEMPTS}
        if exceeded:
            raise TimeoutError(f"no HTTP 200 after {MAX_ATTEMPTS} attempts: {still_down(exceeded)}")
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            raise TimeoutError(f"no HTTP 200 within {TIMEOUT_SECONDS} s: {still_down(pending)}")
        delay = min(BACKOFF_MAX_SECONDS, BACKOFF_INITIAL_SECONDS * 2 ** (attempt - 1)) + random.uniform(0, 1)
        time.sleep(min(delay, remaining))


def main(argv: list[str]) -> int:
    urls = [url.strip() for url in argv[1:] if url.strip()]
    if not urls:
        print("usage: qa-warmup.py <url> [<url> ...]", file=sys.stderr)
        return 1
    try:
        warm_up(urls)
    except TimeoutError as error:
        print(f"qa-warmup: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
  ```

- Make it executable like its siblings (`chmod +x scripts/qa-warmup.py`) and check its syntax:
  `python3 -m py_compile scripts/qa-warmup.py` exits 0.

### Step 3: Configure the TEST set-up, document the rule and the warm-up

- **Files:** modify `.agents/project-profile.yaml`, `AGENTS.md`, `modules/ndopify-server/README.md`.
- In `.agents/project-profile.yaml`, `environment.test.before` becomes:

  ```yaml
    before: # once per story before its checks: warms the TEST apps, ends earlier QA leftovers, guards the reserved cities and QA addresses, then creates the story's starting states
      - run: python3 scripts/qa-warmup.py ${NDOPIFY_SERVER_URL} https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com https://ndopify-web-test-97e7bcf0539c.herokuapp.com
        timeout: 360                    # Four Eco dynos unidle in parallel (15-17 s each); the script's own budget is 300 s
      - run: python3 scripts/qa-setup.py {story} ${NDOPIFY_SERVER_URL} https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com
        timeout: 1800                   # Second: the story-936 set-up waits on the Listing verification and publication models
  ```

- In `AGENTS.md`, under *Cross-module rules*, replace the *Verification on TEST* bullet with the two bullets below (the
  new rule + the warm-up named in the TEST rule), and prune the env-only clause — it is stated in `CONTRIBUTING.md`
  and `modules/ndopify-server/README.md` already — so the file stays within its 15,000 B budget:

  ```markdown
- **Verification on TEST**: bir's `tester` checks a deployed story on TEST — the profile's `environment.test` runs
  `scripts/qa-warmup.py`, then `scripts/qa-setup.py` once before the checks, and `scripts/qa-cleanup.py` once after
  them, and signs in as the QA persona each criterion names (`visitor` needs no account). TEST runs the commit of
  the last successful `<module>-main.yml` `deploy-test` run on `main`; the checking machine exports
  `NDOPIFY_SERVER_URL`, `QA_SIGN_IN_SECRET`, `QA_EMAIL_DOMAIN`, `MAILPIT_SERVER_URL`, `MAILPIT_USER` and
  `MAILPIT_PASSWORD`. The sandbox stays for checks before the merge and for a story whose QA names it
  (`**Environment:** sandbox`).
- **Heroku dyno types**: never decide to change a service's dyno type or quantity — they cost money and only the user
  decides. Warm the TEST apps up before a check instead (`scripts/qa-warmup.py`).
  ```

  Check the budget and the agent docs:
  `bash .github/scripts/check-agent-docs.sh` prints `ok   AGENTS.md: 14967 / 15000 B` (all other files unchanged).

- In `modules/ndopify-server/README.md`, add a section just before `## QA data on TEST` (a targeted edit that keeps the
  README's badge block intact):

  ```markdown
## QA warm-up on TEST

The four TEST apps run on Heroku Eco dynos that sleep after 30 minutes without HTTP traffic; the first request after
the sleep gets Heroku's HTTP 503 while the dyno boots (15–17 s). Before a story's checks the profile's
`environment.test.before` runs `scripts/qa-warmup.py <server-url> <partner-central-url> <esignature-url> <web-url>`,
which polls each app's `GET /actuator/health` until it answers HTTP 200 — tolerating a booting app's 503 with bounded
backoff — and exits 0 only when all four answered HTTP 200; when one does not answer within its timeout (300 s) it
exits non-zero naming the app and its last HTTP status or error. Python 3 standard library only; the public health
endpoint is the only request it makes.
  ```

### Step 4: Run the tests and see them green

- From the repository root run
  `mvn -q -Pfast -pl modules/ndopify-server -am test -Dtest='QaWarmupScriptTest,QaTestEnvironmentConfigTest' -Dsurefire.failIfNoSpecifiedTests=false`:
  all 12 tests pass (3 in `QaWarmupScriptTest`, 9 in `QaTestEnvironmentConfigTest`).
- Run the module's `verify` before the push as usual (ktlint, the whole test suite and the JaCoCo gate).

## QA

```yaml
- ac: AC1
  type: manual
  title: The TEST set-up warms every TEST app before the QA sign-in
  as: busy-agent
  start: "server: GET /v1/tenants, then POST /v1/qa/sign-in"
  steps:
    - "Once this story's merge is the current release on the four TEST apps (heroku releases --app ndopify-server-test), leave the four TEST apps without any HTTP request for at least 30 minutes."
    - "Run the warm-up step of the set-up: python3 scripts/qa-warmup.py \"$NDOPIFY_SERVER_URL\" https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com https://ndopify-web-test-97e7bcf0539c.herokuapp.com"
    - "Sign in as busy-agent against the TEST server: python3 scripts/qa-sign-in.py busy-agent \"$NDOPIFY_SERVER_URL\" https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com /tmp/qa-state.json"
    - "Read the Heroku logs of ndopify-server-test around the requests: heroku logs --app ndopify-server-test --num 500."
  expect:
    - "The warm-up prints one warmed up line per app and exits 0, naming ndopify-server-test among them."
    - "The sign-in prints Signed in as busy-agent for ndopify-partner-central-test-1c1ff4528350.herokuapp.com without HTTP 503, and answers at once, with no 15-17 s dyno boot."
    - "The Heroku logs show the warm-up's request unidling the server and no Idling or Unidling around the sign-in."
  note: "was #959 AC3 and AC8 — the before-1 set-up step failed before either ran; the profile's environment.test.before runs qa-warmup.py before qa-setup.py and QaTestEnvironmentConfigTest (AC1) pins that order. Needs QA_SIGN_IN_SECRET in the environment; the script never prints it."
- ac: AC2
  type: covered
  title: The warm-up tolerates a booting app's 503 and fails loudly when one stays down
  note: "QaWarmupScriptTest (AC2) proves the bounded polling, the 503 tolerance, exit 0 only once every app answers HTTP 200, the non-zero timeout naming each app and its last status or error, and the no-argument usage against local stubs; a check on TEST adds nothing."
- ac: AC3
  type: manual
  title: Partner Central's TEST app answers its health check after the warm-up
  as: a Heroku CLI session signed in to the ndopify-partner-central-test app
  start: "partner-central: GET /actuator/health"
  steps:
    - "Once this story's merge is the current release on ndopify-partner-central-test (heroku releases --app ndopify-partner-central-test), leave the app without any HTTP request for at least 30 minutes."
    - "Run the warm-up step of the set-up: python3 scripts/qa-warmup.py \"$NDOPIFY_SERVER_URL\" https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com https://ndopify-web-test-97e7bcf0539c.herokuapp.com"
    - "Open GET https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com/actuator/health."
    - "Read the Heroku logs around the requests: heroku logs --app ndopify-partner-central-test --num 500."
  expect:
    - "GET /actuator/health answers HTTP 200 with {\"status\":\"UP\"} at once, with no HTTP 503."
    - "The Heroku logs show the warm-up's request unidling the app and no Idling or Unidling around the health request."
  note: "QaTestEnvironmentConfigTest (AC3) asserts the set-up's warm-up names ndopify-partner-central-test's URL; Heroku's 30-minute idle behaviour can only be observed on TEST."
- ac: AC4
  type: manual
  title: The E-signature portal's TEST app answers its health check after the warm-up
  as: a Heroku CLI session signed in to the ndopify-esignature-test app
  start: "esignature: GET /actuator/health"
  steps:
    - "Once this story's merge is the current release on ndopify-esignature-test (heroku releases --app ndopify-esignature-test), leave the app without any HTTP request for at least 30 minutes."
    - "Run the warm-up step of the set-up: python3 scripts/qa-warmup.py \"$NDOPIFY_SERVER_URL\" https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com https://ndopify-web-test-97e7bcf0539c.herokuapp.com"
    - "Open GET https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com/actuator/health."
    - "Read the Heroku logs around the requests: heroku logs --app ndopify-esignature-test --num 500."
  expect:
    - "GET /actuator/health answers HTTP 200 with {\"status\":\"UP\"} at once, with no HTTP 503."
    - "The Heroku logs show the warm-up's request unidling the app and no Idling or Unidling around the health request."
  note: "QaTestEnvironmentConfigTest (AC4) asserts the set-up's warm-up names ndopify-esignature-test's URL; Heroku's 30-minute idle behaviour can only be observed on TEST."
- ac: AC5
  type: manual
  title: The public site's TEST app answers its health check after the warm-up
  as: a Heroku CLI session signed in to the ndopify-web-test app
  start: "web: GET /actuator/health"
  steps:
    - "Once this story's merge is the current release on ndopify-web-test (heroku releases --app ndopify-web-test), leave the app without any HTTP request for at least 30 minutes."
    - "Run the warm-up step of the set-up: python3 scripts/qa-warmup.py \"$NDOPIFY_SERVER_URL\" https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com https://ndopify-esignature-test-5e4fb3a7b0eb.herokuapp.com https://ndopify-web-test-97e7bcf0539c.herokuapp.com"
    - "Open GET https://ndopify-web-test-97e7bcf0539c.herokuapp.com/actuator/health."
    - "Read the Heroku logs around the requests: heroku logs --app ndopify-web-test --num 500."
  expect:
    - "GET /actuator/health answers HTTP 200 with {\"status\":\"UP\"} at once, with no HTTP 503."
    - "The Heroku logs show the warm-up's request unidling the app and no Idling or Unidling around the health request."
  note: "QaTestEnvironmentConfigTest (AC5) asserts the set-up's warm-up names ndopify-web-test's URL; Heroku's 30-minute idle behaviour can only be observed on TEST."
```
