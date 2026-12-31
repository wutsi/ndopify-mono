# server, npc, esignature, web: the TEST deploy fails when an app does not boot: implementation plan

**Story:** [#996](https://github.com/wutsi/ndopify-mono/issues/996) (`UI: no`, bug)
**Base:** 1e6411fe912915e2bceebacb0ac336b0772194d5
**Builds on:** none

**Stands on:** merged #992 (the Flyway version collision that crashed the TEST server's boot), the four `*-main.yml`
deploy workflows as merged on `main`, every app's `application-test.yml` exposing `GET /actuator/health` publicly
(`management.endpoints.web.exposure.include: "health"`), Heroku CLI `apps:info --json` returning the app's `web_url`,
and the `MailpitConfigTest` pattern of reading a workflow file from a module's test. Paths below are relative to the
repository root.

**Goal:** A `deploy-test` job of any of the four deployed apps — `ndopify-server-main`,
`ndopify-partner-central-main`, `ndopify-esignature-main`, `ndopify-web-main` — fails when the app it just pushed to
Heroku TEST does not answer `GET /actuator/health` with HTTP 200 within five minutes, and still succeeds when it does.
So a deploy that leaves the app down can no longer end green and send bir's tester to a commit that is not running.

**Architecture:** CI configuration only. One shared shell script `.github/scripts/wait-for-health.sh` polls an app's
`GET /actuator/health` with bounded, jittered retries and fails when HTTP 200 never comes; each of the four
`deploy-test` jobs gains a `Health check` step after its Heroku deploy step that resolves the app's web URL from
Heroku (`heroku apps:info --app "$HEROKU_APP" --json`) and runs the script on `<url>/actuator/health`. Five plain
Kotlin tests: `TestDeployHealthCheckTest` in each app's `config` package reads its own workflow file and asserts the
step sits after the deployer and polls `/actuator/health` of the right Heroku app, and `WaitForHealthScriptTest` in
`ndopify-server` drives the script against a loopback `com.sun.net.httpserver.HttpServer`. No application code,
configuration key, endpoint, page, DTO, migration or dependency changes. No structural change to `ARCHITECTURE.md`:
no module, build dependency or external system is added (Heroku is already the deployment target), and its
*Deployment* section stays true.

**Tech Stack:** GitHub Actions YAML, Bash (`curl`, `jq`, the Heroku CLI installed by the deploy step), Kotlin,
`kotlin.test`, the JDK's `com.sun.net.httpserver.HttpServer`, Maven (`-Pfast`).

**Spec:** the enriched body of story #996 (`AC1`–`AC4`, Dependencies, risks, assumptions and out of scope) and its
investigation record `.bir/stories/996/investigation.md`. No prototype: `UI:` is `no`.

## File Structure

| File | Change |
| --- | --- |
| `.github/scripts/wait-for-health.sh` | New: the shared post-deploy health check — polls `GET <url>` until HTTP 200 or the timeout, exponential jittered backoff, explicit curl timeouts, fails with an `::error` line naming the URL and the last status |
| `.github/workflows/ndopify-server-main.yml` | `deploy-test`: new `Health check` step after `Prepare Heroku Files`, resolving `ndopify-server-test`'s web URL and calling the script at `/actuator/health` |
| `.github/workflows/ndopify-partner-central-main.yml` | Same step for `ndopify-partner-central-test` |
| `.github/workflows/ndopify-esignature-main.yml` | Same step for `ndopify-esignature-test` |
| `.github/workflows/ndopify-web-main.yml` | Same step for `ndopify-web-test` |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/TestDeployHealthCheckTest.kt` | New: `AC1` — `ndopify-server-main`'s `deploy-test` checks `ndopify-server-test`'s `/actuator/health` after the deploy |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/WaitForHealthScriptTest.kt` | New: `AC1` — the script fails on a non-200 answer and passes once the endpoint answers HTTP 200 |
| `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/config/TestDeployHealthCheckTest.kt` | New: `AC2` — same assertion for `ndopify-partner-central-main` and `ndopify-partner-central-test` |
| `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/config/TestDeployHealthCheckTest.kt` | New: `AC3` — same assertion for `ndopify-esignature-main` and `ndopify-esignature-test` |
| `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/config/TestDeployHealthCheckTest.kt` | New: `AC4` — same assertion for `ndopify-web-main` and `ndopify-web-test` |

No other file changes: the app jars, their `application-test.yml` health exposure, `AGENTS.md` (its *Verification on
TEST* bullet becomes true as it stands) and `ARCHITECTURE.md` stay as they are.

## Global Constraints

- **OPS-1.** Every health poll is a `curl` with an explicit connect timeout and a maximum total time, both inside
  the remaining wait budget.
- **OPS-2.** Only the safe `GET` is retried; attempts are capped by the deadline, the backoff grows and is jittered
  and capped, and every request's budget sits below the caller's timeout.
- **OPS-16.** The check reads the app's own `GET /actuator/health` and nothing weaker; it never treats a Heroku
  router 503 as healthy or invents a second liveness surface. Each app's health indicators stay unchanged (out of
  scope).
- **DRY-1, KISS-1, YAGNI-1.** One shared script for the four workflows, one step per workflow; no new action,
  reusable workflow, notification, rollback or report. Each module keeps its own small test mirroring
  `MailpitConfigTest`, because a module's PR workflow only runs that module's tests.
- **TDD-2, TDD-4, TDD-8.** The regression tests come first and red; the script's failure and retry paths are proved
  through a real loopback HTTP server; assertions use `kotlin.test`, no JUnit assertions.
- **DOC-3, DOC-7.** No `AGENTS.md`, README or project document is edited; the job's `Health check` step and the
  script's comment state the rule where the change lives.
- **BIND-1.** The repository already has GitHub Actions, the Heroku CLI (`curl … install.sh`), `jq`, `curl`, `bash`
  and the modules' test suites; the plan invents no new mechanism.

## Steps

### Step 1: Write the regression tests first and see them red

- **Files:** create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/TestDeployHealthCheckTest.kt`,
  `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/WaitForHealthScriptTest.kt`,
  `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/config/TestDeployHealthCheckTest.kt`,
  `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/config/TestDeployHealthCheckTest.kt`
  and `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/config/TestDeployHealthCheckTest.kt`.
- Each app's `TestDeployHealthCheckTest` is a plain `kotlin.test` class (no Spring context) in that module's `config`
  package. It reads its own workflow as `File("../..", ".github/workflows/ndopify-<module>-main.yml").readText()`
  (tests run from the module directory, as `MailpitConfigTest` does), takes the text after `"\n    deploy-test:"`,
  and asserts, with one test method named below:
  - `heroku-jvm-application-deployer-4.0.14.jar` is present, and `wait-for-health.sh` appears after it (the job
    checks the app after the deploy, not before);
  - the job carries its own app name: `HEROKU_APP: ndopify-server-test` (AC1), `ndopify-partner-central-test` (AC2),
    `ndopify-esignature-test` (AC3), `ndopify-web-test` (AC4);
  - the app URL is resolved from Heroku (`heroku apps:info --app "$HEROKU_APP" --json`), never hard-coded;
  - the URL polled is `.../actuator/health`;
  - `File("../..", ".github/scripts/wait-for-health.sh").isFile`.
- The test names are:
  - server: `AC1 - the TEST deploy fails when the server does not boot`
  - partner-central: `AC2 - the TEST deploy fails when Partner Central does not boot`
  - esignature: `AC3 - the TEST deploy fails when the e-signature portal does not boot`
  - web: `AC4 - the TEST deploy fails when the public site does not boot`
- `WaitForHealthScriptTest` in `com.wutsi.ndopify.config` (server module) starts a loopback
  `com.sun.net.httpserver.HttpServer` on an ephemeral port with a context `/actuator/health` answering the given
  status sequence, and runs the script with `ProcessBuilder("bash", ".github/scripts/wait-for-health.sh", url,
  timeout).directory(File("../..")).redirectErrorStream(true)`. Two tests:
  - `AC1 - the wait script fails when the endpoint never answers HTTP 200` — the server answers 503 only, the
    timeout argument is `0`; expect exit code 1 and output naming the URL and `503`;
  - `AC1 - the wait script passes once the endpoint answers HTTP 200` — the server answers 503 then 200, the
    timeout argument is `30`; expect exit code 0, output containing `HTTP 200`, and at least two requests, proving
    the retry path.
- **Run red (TDD-4):** from the repository root, run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TestDeployHealthCheckTest,WaitForHealthScriptTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  It fails: the workflow has no `wait-for-health.sh` step and the script is missing. Quote that failure in the pull
  request. The web modules' tests fail the same way with their commands from Step 3.

### Step 2: Add the shared post-deploy health check script

- **Files:** create `.github/scripts/wait-for-health.sh` and make it executable (`chmod +x`).
- Write the script exactly as follows:

```bash
#!/usr/bin/env bash
# Waits for an app's health endpoint to answer HTTP 200 after its Heroku deploy, and fails when it does not within
# the timeout. Usage: wait-for-health.sh <url> [timeout-seconds]  (default 300)
set -euo pipefail

url="${1:?usage: wait-for-health.sh <url> [timeout-seconds]}"
timeout="${2:-300}"
deadline=$(( $(date +%s) + timeout ))
attempt=0

while true; do
    attempt=$((attempt + 1))
    status=$(curl -sS -o /dev/null -w '%{http_code}' --connect-timeout 5 --max-time 10 "$url" 2>/dev/null || true)
    if [[ "$status" == "200" ]]; then
        echo "GET $url answered HTTP 200 after $attempt attempt(s)"
        exit 0
    fi
    remaining=$(( deadline - $(date +%s) ))
    if (( remaining <= 0 )); then
        echo "::error::GET $url did not answer HTTP 200 within ${timeout}s (last status: ${status:-none})" >&2
        exit 1
    fi
    delay=$(( (1 << (attempt < 4 ? attempt - 1 : 3)) + RANDOM % 2 ))
    (( delay > remaining )) && delay=$remaining
    sleep "$delay"
done
```

- `curl` prints `000` when nothing answers, so a down dyno (Heroku's router answers 503) and a refused connection
  both keep polling until the deadline; any answer other than HTTP 200 is retried.
- **Run green:** `bash -n .github/scripts/wait-for-health.sh` and, from the repository root,
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='WaitForHealthScriptTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  `TestDeployHealthCheckTest` stays red until Step 3.

### Step 3: Call the health check from each app's TEST deploy

- **Files:** modify `.github/workflows/ndopify-server-main.yml`, `.github/workflows/ndopify-partner-central-main.yml`,
  `.github/workflows/ndopify-esignature-main.yml` and `.github/workflows/ndopify-web-main.yml`.
- In each `deploy-test` job, add a `Health check` step right after the `Prepare Heroku Files` step (the job ends
  there today). The server's step reads:

```yaml
            -   name: Health check
                env:
                    HEROKU_APP: ndopify-server-test
                    HEROKU_API_KEY: ${{secrets.HEROKU_API_KEY}}
                run: |
                    url=$(heroku apps:info --app "$HEROKU_APP" --json | jq -r '.app.web_url')
                    .github/scripts/wait-for-health.sh "$url/actuator/health"
```

- The other three workflows get the same step with their own `HEROKU_APP`: `ndopify-partner-central-test`,
  `ndopify-esignature-test`, `ndopify-web-test`. Keep every existing step, env var and secret unchanged; the
  `HEROKU_API_KEY` the new step needs is the existing secret. The Heroku CLI is on the runner's PATH from the
  preceding step's install, and `jq` and `curl` ship with `ubuntu-latest`.
- **Run green:** from the repository root (partner-central's `test-compile surefire:test` pair runs only the surefire
  test, avoiding its page-script npm tests, which are unrelated to this change):

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TestDeployHealthCheckTest,WaitForHealthScriptTest' -Dsurefire.failIfNoSpecifiedTests=false
mvn -Pfast -pl modules/ndopify-partner-central -am test-compile surefire:test -Dtest='TestDeployHealthCheckTest' -Dsurefire.failIfNoSpecifiedTests=false
mvn -Pfast -pl modules/ndopify-esignature -am test -Dtest='TestDeployHealthCheckTest' -Dsurefire.failIfNoSpecifiedTests=false
mvn -Pfast -pl modules/ndopify-web -am test -Dtest='TestDeployHealthCheckTest' -Dsurefire.failIfNoSpecifiedTests=false
```

- Each run exits 0 with one passing `TestDeployHealthCheckTest` per app (and both `WaitForHealthScriptTest` methods
  in the server).

**Data repair:** none. The story changes CI workflows and adds a script and tests; no database, migration or stored
row changes. The sprint's boot crash left no partial data (Flyway stopped before executing), and its cause (#992) is
already merged on `main`.

## Review Focus

- The `Health check` step placed before the deployer, or in another job: it must follow `Prepare Heroku Files` in
  `deploy-test`, or it checks the previous release.
- A hard-coded TEST URL or the wrong `HEROKU_APP`: the URL is resolved from Heroku with the job's own app name; a
  copy-pasted app name would check a sibling's health.
- A check that accepts any HTTP answer (for example any status under 600, or only a connection): a Heroku router
  503 would pass; only HTTP 200 passes.
- An unbounded loop or a `curl` without `--connect-timeout`/`--max-time`: an unresponsive app could hang the job
  (OPS-1, OPS-2); the deadline and the backoff cap it.
- Changing an app's `/actuator/health` exposure or splitting liveness from readiness: out of scope; the server's
  aggregate includes optional dependencies and that behaviour is the recorded decision, not a bug to fix here.
- Duplicate waiting logic in the four YAML files instead of the shared script (`DRY-1`), or one module's test
  asserting another module's workflow (each PR workflow runs only its own module's tests).
- No edit to `AGENTS.md`, `ARCHITECTURE.md`, READMEs or `GLOSSARY.md`; no new glossary term is introduced.

## QA

```yaml
- ac: AC1
  type: manual
  title: "The server's TEST deploy fails unless GET /actuator/health answers HTTP 200"
  as: "visitor"
  start: "server: GET /actuator/health"
  steps:
    - "Wait for the ndopify-server-main run triggered by this story's merge of main to finish."
    - "Open its deploy-test job and find the Health check step after the Prepare Heroku Files step."
    - "Read the Health check step's log, then open GET /actuator/health on the TEST server."
  expect:
    - "The deploy-test job has a Health check step after the Heroku deploy, polling GET <app web URL>/actuator/health for up to five minutes and failing the job when it does not answer HTTP 200."
    - "The Health check step's log reports GET .../actuator/health answered HTTP 200 within the timeout, and the run's deploy-test job concluded success."
    - "GET /actuator/health on the TEST server answers HTTP 200 with {\"status\":\"UP\"}."
  note: "The boot-failure branch cannot be triggered on TEST without breaking the deploy: WaitForHealthScriptTest proves the script's failure and retry paths and TestDeployHealthCheckTest (AC1) the step wiring; this script proves the merged pipeline runs the check against the live app and still passes a healthy deploy."
- ac: AC2
  type: manual
  title: "Partner Central's TEST deploy fails unless GET /actuator/health answers HTTP 200"
  as: "visitor"
  start: "partner-central: GET /actuator/health"
  steps:
    - "Wait for the ndopify-partner-central-main run triggered by this story's merge of main to finish."
    - "Open its deploy-test job and find the Health check step after the Prepare Heroku Files step."
    - "Read the Health check step's log, then open GET /actuator/health on the TEST Partner Central app."
  expect:
    - "The deploy-test job has a Health check step after the Heroku deploy, polling GET <app web URL>/actuator/health for up to five minutes and failing the job when it does not answer HTTP 200."
    - "The Health check step's log reports GET .../actuator/health answered HTTP 200 within the timeout, and the run's deploy-test job concluded success."
    - "GET /actuator/health on the TEST Partner Central app answers HTTP 200 with {\"status\":\"UP\"}."
  note: "The boot-failure branch cannot be triggered on TEST without breaking the deploy: WaitForHealthScriptTest proves the script's failure and retry paths and TestDeployHealthCheckTest (AC2) the step wiring; this script proves the merged pipeline runs the check against the live app and still passes a healthy deploy."
- ac: AC3
  type: manual
  title: "The e-signature portal's TEST deploy fails unless GET /actuator/health answers HTTP 200"
  as: "visitor"
  start: "esignature: GET /actuator/health"
  steps:
    - "Wait for the ndopify-esignature-main run triggered by this story's merge of main to finish."
    - "Open its deploy-test job and find the Health check step after the Prepare Heroku Files step."
    - "Read the Health check step's log, then open GET /actuator/health on the TEST e-signature portal."
  expect:
    - "The deploy-test job has a Health check step after the Heroku deploy, polling GET <app web URL>/actuator/health for up to five minutes and failing the job when it does not answer HTTP 200."
    - "The Health check step's log reports GET .../actuator/health answered HTTP 200 within the timeout, and the run's deploy-test job concluded success."
    - "GET /actuator/health on the TEST e-signature portal answers HTTP 200 with {\"status\":\"UP\"}."
  note: "The boot-failure branch cannot be triggered on TEST without breaking the deploy: WaitForHealthScriptTest proves the script's failure and retry paths and TestDeployHealthCheckTest (AC3) the step wiring; this script proves the merged pipeline runs the check against the live app and still passes a healthy deploy."
- ac: AC4
  type: manual
  title: "The public site's TEST deploy fails unless GET /actuator/health answers HTTP 200"
  as: "visitor"
  start: "web: GET /actuator/health"
  steps:
    - "Wait for the ndopify-web-main run triggered by this story's merge of main to finish."
    - "Open its deploy-test job and find the Health check step after the Prepare Heroku Files step."
    - "Read the Health check step's log, then open GET /actuator/health on the TEST public site."
  expect:
    - "The deploy-test job has a Health check step after the Heroku deploy, polling GET <app web URL>/actuator/health for up to five minutes and failing the job when it does not answer HTTP 200."
    - "The Health check step's log reports GET .../actuator/health answered HTTP 200 within the timeout, and the run's deploy-test job concluded success."
    - "GET /actuator/health on the TEST public site answers HTTP 200 with {\"status\":\"UP\"}."
  note: "The boot-failure branch cannot be triggered on TEST without breaking the deploy: WaitForHealthScriptTest proves the script's failure and retry paths and TestDeployHealthCheckTest (AC4) the step wiring; this script proves the merged pipeline runs the check against the live app and still passes a healthy deploy."
```
