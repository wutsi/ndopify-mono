# server: TEST listing crons fire every second, not every minute

Investigated: 2026-12-31, at 1e6411fe (the last `deploy-test`; same configuration on `origin/main`)
Result: root cause found

## Observed

Reported in: test

The Heroku logs of `ndopify-server-test` show the listing jobs firing every second, continuously:
`ListingJobs.verify()`, `ListingJobs.publish()` and `ListingJobs.publishing()` each start once per second
(17:02:28, 17:02:29, 17:02:30, …), instead of every 15 minutes or hourly as on other profiles. Heroku also
reports `Error R14 (Memory quota exceeded)` roughly every 20 seconds, with the web process at ~119% of its
memory quota.

## Expected

The TEST profile shortens the listing crons to every minute — not every second. The comment in
`application-test.yml` says "Every minute on TEST: a QA check's Listing is verified/published without a
15-minute wait", and the introducing commit says "TEST runs the Listing verify and publish crons every minute".

## Reproduction

Where: TEST, commit 1e6411fe (the last `deploy-test`); the same configuration is on `origin/main`.

1. `heroku logs --app ndopify-server-test`
2. Observe `ListingJobs.verify()`, `ListingJobs.publish()` and `ListingJobs.publishing()` each firing once per
   second.

## Root cause

`modules/ndopify-server/src/main/resources/application-test.yml` sets, at lines 71 and 74:

```yaml
ndopify.listing.verify.cron:  "* * * * * ?"   # Every minute on TEST
ndopify.listing.publish.cron: "* * * * * ?"   # Every minute on TEST
```

Spring's `@Scheduled(cron=…)` uses a 6-field cron — `<second> <minute> <hour> <day-of-month> <month>
<day-of-week>` — so `* * * * * ?` means **every second** (the first field, *second*, is `*`), not every
minute. The base profile's `0 */15 * * * ?` (second = `0`, minute = `*/15`) and the prod profile's hourly
crons use the same 6-field format, which is what confirms the reading. Both TEST values carry `*` in the
*seconds* field, so the two jobs fire 60× more often than the "every minute" the comment and the commit intend.

Confirmed by: `CronExpression.parse("* * * * * ?")` (spring-context 7.1.1) returns next firings 1 second apart,
while `parse("0 */15 * * * ?")` returns them 900 seconds apart.

## Ruled out

- **Multiple tenants repeating the run**: the logs all show `Tenant#1` (one active tenant), and each job logs
  one run per second — not a per-tenant loop artifact.
- **A Heroku Scheduler or a clock dyno double-firing**: the app runs only a `web` dyno (`Procfile: web: java …`);
  `@EnableScheduling` in `Application.kt` runs the jobs in-process, and no clock/worker process exists.
- **The base or prod profile leaking into TEST**: `application-test.yml` overrides both crons to `* * * * * ?`
  explicitly, and `QaTestEnvironmentConfigTest.AC8` asserts exactly that value.

## Evidence

- The jobs firing every second, and the concurrent R14: [heroku-log-listing-jobs-every-second.txt](evidences/heroku-log-listing-jobs-every-second.txt)

  ```
  17:02:28 Running ListingJobs.publish()
  17:02:28 Running ListingJobs.verify()
  17:02:28 Running ListingJobs.publishing()
  17:02:29 Running ListingJobs.verify()
  17:02:29 Running ListingJobs.publish()
  17:02:30 Running ListingJobs.verify()
  … (every second) … Process running mem=608M(118.7%) — Error R14 (Memory quota exceeded)
  ```

- The cron expression meaning: [cron-expression-check.txt](evidences/cron-expression-check.txt)

  ```
  TEST '* * * * * ?' fires at: 17:00:01, then 17:00:02, then 17:00:03   (gap 1s)
  Base  '0 */15 * * * ?' fires at: 17:15, then 17:30                     (gap 900s)
  ```

## Impact

Only TEST is affected (base keeps the 15-minute crons, prod keeps hourly). The two jobs run 86,400 times a day
each instead of 1,440, issuing constant database queries and log volume, and coincide with recurring
`R14 (Memory quota exceeded)` errors on the dyno.
