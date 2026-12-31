# server: TEST server returns 503 to QA sign-in after an idle period

Investigated: 2026-12-31, at db460b59dcdf900396076cedd71a051ed62976a9
Result: root cause found

## Observed

Reported in: test

During story 959's TEST verification (2026-12-31, ~14:04 UTC), the set-up step `scripts/qa-setup.py` failed before it created anything: the QA sign-in as `busy-agent` (`python3 scripts/qa-sign-in.py busy-agent ${NDOPIFY_SERVER_URL} …`) got `HTTP 503: request refused` from the TEST ndopify-server, and the clean-up (`scripts/qa-cleanup.py`) failed with the same HTTP 503. The tester left AC3 and AC8 NOT VERIFIED.

`request refused` is the script's fallback when the 503 body has no JSON `error.code`: a Spring `ErrorResponse` always carries one, so the 503 was Heroku's "Application Error" page, meaning the dyno was not serving requests.

## Expected

The TEST server answers the QA sign-in (`GET /v1/tenants`, then `POST /v1/qa/sign-in`) promptly, so a story's `environment.test.before` set-up and its check can run.

## Reproduction

Where: TEST — the Heroku app `ndopify-server-test` (`environment.test.urls.server`), one `web` dyno, size `Eco` (512 MB), `quantity 1`.

The failure is not reproducible on demand (it happens after an idle period), but the cause is visible in the Heroku logs:

1. The dyno's JVM boots with the Heroku buildpack defaults `-XX:MaxRAM=536870912 -Xmx300m -Xss512k` (Spring Boot 4.2.1, Java 25).
2. Its process memory exceeds the 512 MB quota the whole time it is up: 526 MB (103%) right after boot, climbing to 833 MB (162%) within ~20 minutes, logging `Error R14 (Memory quota exceeded)` every ~22 s.
3. After 30 minutes without HTTP traffic the Eco dyno `Idling`s (sleeps, `State changed from up to down`). The next HTTP request `Unidling`s it (`down → starting`), and the boot takes 15–17 s; Heroku answers requests in that window with HTTP 503 "Application Error".

## Root cause

The TEST ndopify-server runs on a Heroku **Eco** dyno (`ndopify-server-test`, formation `web Eco 1`, 512 MB — the Heroku app's dyno size; the deploy workflow `.github/workflows/ndopify-server-main.yml` sets no size). The Eco plan sleeps the dyno after 30 minutes without web traffic, and the first request after sleep is answered with HTTP 503 while the Spring Boot app boots (15–17 s). The QA sign-in for story 959 hit the sleeping dyno at 14:04 and got 503, and the clean-up hit the same 503 seconds later, inside the same boot window.

A related problem: the dyno's process memory exceeds its 512 MB quota from the moment it boots (526 MB = 103%, growing to 833 MB = 162% within ~20 minutes of the scheduled jobs and requests), so the app is in a constant R14 memory-swap state while awake. This does not produce the 503 itself, but it compounds the slowness around a wake-up.

Confirmed by: the Heroku logs of `ndopify-server-test` show the full cycle — `Idling`/`Unidling`, the 15–17 s boot, `Process running mem=526M(103%)` right after boot and `mem=833M(162%)` later, and the continuous `Error R14`. The 503's "request refused" (no JSON error code) shows it is Heroku's Application Error page, not a Spring response.

## Impact

Every TEST check whose `qa-setup.py`/`qa-cleanup.py` (or any client) hits the server after 30 minutes of idle gets a 503, so verification is blocked intermittently; story 959's AC3 and AC8 were left NOT VERIFIED. The memory over-quota (103–162%) also slows the server while it is awake. The same Eco sleep applies to the other TEST apps on Eco (partner-central, esignature, web).

## Ruled out

- **A Spring/application error:** the 503 body had no JSON `error.code` (`request refused`), while every Spring `ErrorResponse` carries one; a Heroku "Application Error" page is HTML. So the 503 did not come from `ControllerErrorHandler`.
- **A deploy replacing the dyno at 14:04:** the server's releases show v357 (`Deploy f5232df7`) at 10:52 UTC and v358 at 15:59 UTC — nothing deployed the server around 14:04 (story 959 is partner-central only).
- **A memory kill (R15) crashing the dyno:** the observed max is `mem=833M(162%)` — R14 (swap), not R15 (kill); the observed "down" states are `Idling` (Eco sleep), each followed by a clean `Unidling` → 15–17 s boot.
- **A broken boot:** the app boots successfully each time (`Started ApplicationKt in 15.422–17.259 seconds`), so the 503 is the boot *window*, not a failed start.

## Evidence

- Memory over the 512 MB quota, and the Eco Idling/Unidling cycle: [heroku-memory-r14-idle.log](evidences/heroku-memory-r14-idle.log)
- The boot → growth trajectory (`mem=544M(106%)` → `mem=833M(162%)`): [heroku-memory-growth.txt](evidences/heroku-memory-growth.txt)

  ```text
  Process running mem=544M(106.4%)
  Process running mem=630M(123.1%)
  Process running mem=833M(162.9%)
  ```

- JVM settings and boot time: [heroku-jvm-boot.log](evidences/heroku-jvm-boot.log)

  ```text
  Picked up JAVA_TOOL_OPTIONS: -Dfile.encoding=UTF-8 -XX:MaxRAM=536870912 -Xmx300m -Xss512k -XX:CICompilerCount=2
  Started ApplicationKt in 15.422 seconds
  ```

- The Eco formation (512 MB, one dyno): [heroku-formation.txt](evidences/heroku-formation.txt)

  ```text
  ndopify-server-test formation: type=web, size=Eco (512 MB), quantity=1
  ```

- Server releases around the failure (no deploy at 14:04; v357 = the deployed commit then): [heroku-releases.log](evidences/heroku-releases.log) and [commit-at-1404.txt](evidences/commit-at-1404.txt)

  ```text
  357 Deploy f5232df7 2026-12-31T10:52:48Z
  358 Deploy 1e6411fe 2026-12-31T15:59:47Z
  f5232df7 = Merge pull request #988 (feat/943-npc-commissions-total-ma-performance)
  ```

- The tester's own evidence of the 503 (story 959 comment): `qa-setup: sign in as the QA agents: sign-in as busy-agent failed: sign-in failed: HTTP 503: request refused`.
