# server: the TEST deploy reports success while the app fails to boot

Investigated: 2026-12-31, at 1e6411fe912915e2bceebacb0ac336b0772194d5
Result: root cause found

## Observed

Reported in: test

The TEST server (`ndopify-server-test`) answered HTTP 503 (Heroku Application Error) to every request for the whole sprint `2026-12-30-commissions-and-offers`, yet every deploy that sprint reported success. The PR #986 merge (story #941) run of `ndopify-server-main` finished its `deploy-test` job `success` at 2026-12-31 04:46:37Z; about nine minutes later the tester logged "TEST server returned HTTP 503 … about nine minutes after release v355", and each later story's tester logged the same 503 while its own deploy also reported success.

## Expected

A deploy to TEST must not report success when the app fails to boot. bir's tester verifies a story against "the commit of the last successful `<module>-main.yml` `deploy-test` run on `main`" (AGENTS.md, *Verification on TEST*), so a `deploy-test` run that ends green while the app answers 503 leaves the tester a commit that is not actually running — exactly the sprint's outcome, where five of six stories shipped 0 pass / 0 fail.

## Reproduction

Where: read-only, in the repository's CI definitions and history (the defect is an absence in the pipeline, so there is nothing to run locally).

1. Read `.github/workflows/ndopify-server-main.yml`, the `deploy-test` job (lines 168–237). Its last substantive step ends with `java -jar heroku-jvm-application-deployer-4.0.14.jar --app=${HEROKU_APP} ndopify-server.jar` (line 237); no later step checks the app.
2. Open the PR #986 merge run (id 52903434824): the `deploy-test` job concluded `success` at 04:46:37Z.
3. Compare with the sprint events log, which records the tester's 503 on every later story.

Result: a deploy whose app fails to boot reports a green run.

## Root cause

The `deploy-test` job in [`.github/workflows/ndopify-server-main.yml`](https://github.com/wutsi/ndopify-mono/blob/1e6411fe912915e2bceebacb0ac336b0772194d5/.github/workflows/ndopify-server-main.yml) has no post-deploy health check. Its final step runs the `heroku-jvm-application-deployer`, which returns success once Heroku accepts the deploy — before the dyno boots — and nothing afterwards polls the app's health endpoint. The server exposes `GET /actuator/health` (public on TEST, [`application-test.yml`](https://github.com/wutsi/ndopify-mono/blob/1e6411fe912915e2bceebacb0ac336b0772194d5/modules/ndopify-server/src/main/resources/application-test.yml#L6-L8)), but the workflow never calls it. On the sprint's deploy the app crashed at boot (the Flyway 65.0 collision recorded in #992) and the workflow still ended green.

Confirmed by: the `deploy-test` job's step list — steps 1–5, no health-check step — and the run's `success` conclusion while the events log records 503 across the sprint.

## Impact

A deploy that leaves the server down still ends green, so the tester proceeds and finds 503 instead of verifying anything: five of six stories in the sprint shipped 0 pass / 0 fail. The same missing check exists in the other three deployable apps' `deploy-test` jobs ([`ndopify-partner-central-main.yml:177`](https://github.com/wutsi/ndopify-mono/blob/1e6411fe912915e2bceebacb0ac336b0772194d5/.github/workflows/ndopify-partner-central-main.yml#L177), [`ndopify-esignature-main.yml:175`](https://github.com/wutsi/ndopify-mono/blob/1e6411fe912915e2bceebacb0ac336b0772194d5/.github/workflows/ndopify-esignature-main.yml#L175), [`ndopify-web-main.yml:175`](https://github.com/wutsi/ndopify-mono/blob/1e6411fe912915e2bceebacb0ac336b0772194d5/.github/workflows/ndopify-web-main.yml#L175)), so the same false green can recur there.

## Ruled out

- **The deployer itself waits for the app to boot and would fail on a boot crash.** Ruled out by the run: the `deploy-test` job concluded `success` at 04:46:37Z while the app answered 503 nine minutes later, so the deployer returned before the crash.
- **Some other mechanism (a separate workflow, a monitor, the profile) checks the deploy health.** Ruled out by `grep` over `.github/` (no health/actuator reference in any workflow) and by `deployment.workflows: []` in the project profile; the tester's only signal is the `deploy-test` run's status.
- **The 503 was an isolated, one-off deploy.** Ruled out by the sprint events log: the tester logged 503 for stories #941, #943, #958, #959 and #977, and every deploy that sprint reported success.

## Evidence

- The `deploy-test` job concluded success with no health-check step: [deploy-test-job-steps.json](evidences/deploy-test-job-steps.json)

  ```json
  {"conclusion":"success","job":"deploy-test","completed_at":"2026-12-31T04:46:37Z",
   "steps":[{"name":"Set up job"},{"name":"Run actions/checkout@v7"},{"name":"JDK"},
   {"name":"Get artifact"},{"name":"Prepare Heroku Files"},
   {"name":"Post JDK"},{"name":"Post Run actions/checkout@v7"},{"name":"Complete job"}]}
  ```

- The PR #986 merge run reported success: [run-52903434824.json](evidences/run-52903434824.json)

- The tester logged 503 across the whole sprint: [events-503.txt](evidences/events-503.txt)

  ```
  2026-12-31T04:55:37Z … story="941" agent="tester" … text="TEST server returned HTTP 503 Application Error to every request about nine minutes after release v355"
  2026-12-31T11:26:08Z … story="943" agent="tester" … text="test server returned HTTP 503 Application Error after the f5232df7 deploy, …"
  ```

- The same no-check pattern in the other three apps' workflows: [other-app-deploy-jobs.txt](evidences/other-app-deploy-jobs.txt)
