# server: TEST listing crons fire every second: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#998](https://github.com/wutsi/ndopify-mono/issues/998) (`UI: no`, bug)
**Base:** 0ea38aa25b909bfa223ccdeb42c60b8e1d3d038a
**Builds on:** none

**Goal:** On TEST, `ListingJobs.verify()` and `ListingJobs.publish()` fire every 15 minutes on the base profile's
schedule (`0 */15 * * * ?`) instead of every second, removing the every-second cron firing behind the constant
database queries and the recurring `Error R14 (Memory quota exceeded)` on `ndopify-server-test`. `application-test.yml`
stops overriding `ndopify.listing.verify.cron` and `ndopify.listing.publish.cron`, so the `test` profile inherits
`application.yml`; PROD keeps its hourly crons, the `qa` test profile keeps them off, and TEST keeps its raised
`ndopify.mandate.max-new-searches-per-day: 200`. No production code, API, schema or data changes.

**Architecture:** Configuration only. `application-test.yml` overrides two keys that were added in #971 (`8fe0a04a1`,
PR #972); removing them falls back to the base profile's `0 */15 * * * ?` for both Listing jobs, the way PROD's keys
already layer over `application.yml`. One test replaces the stale `AC8` test of `QaTestEnvironmentConfigTest`, and the
server README's QA data section follows. No structural change to `ARCHITECTURE.md`: no module, dependency, external
system, endpoint, DTO or migration is added or removed.

**Tech Stack:** YAML (Spring Boot profile files), Kotlin, `kotlin.test`, SnakeYAML (`Yaml().load`), Maven with ktlint
and JaCoCo.

**Spec:** the enriched body of story #998 (`AC1`–`AC2`, the decisions recorded in its `## QA` checklist, dependencies,
risks, assumptions and out of scope) and its investigation record `.bir/stories/998/investigation.md`. No prototype:
`UI:` is `no`; the story has no PRD (no parent epic).

## File Structure

Paths under `.../` shorten `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/`.

| File | Change |
| --- | --- |
| `modules/ndopify-server/src/main/resources/application-test.yml` | Remove the `ndopify.listing.verify` block (its only key, `cron: "* * * * * ?"`) and `ndopify.listing.publish.cron`; keep `publish.require-owner-verification: false` and `mandate.max-new-searches-per-day: 200` |
| `.../security/server/service/QaTestEnvironmentConfigTest.kt` | Replace `AC8 - only TEST shortens the Listing crons and raises the new-search cap` with `AC1` (TEST inherits base's 15-minute Listing crons) and `AC2` (base, PROD and `qa` schedules and the new-search caps unchanged) |
| `modules/ndopify-server/README.md` | QA data section: the Listing verify/publish crons run every 15 minutes, inherited from `application.yml`, `application-test.yml` overriding neither |

No other file changes: `ListingJobs.kt`, `application.yml`, `application-prod.yml`, `application-qa.yml`,
`.agents/project-profile.yaml`, `scripts/qa-setup.py`, `scripts/qa_common.py`, `AGENTS.md` and `GLOSSARY.md` stay as
they are. No migration: **Data repair:** none. The bug wrote no row or file; it only logged and drove memory.

## Global Constraints

- **DRY-1, KISS-1, YAGNI-1.** The base profile stays the one place the schedule is defined: TEST stops overriding
  instead of repeating `0 */15 * * * ?`. No new property, flag, job or test framework.
- **OPS-10, OPS-19.** The schedule stays external and per environment — `application.yml` for base, `application-prod.yml`
  for PROD, `application-qa.yml` off in the test suite, and TEST inherits base; `ListingJobs` keeps its owner, cadence
  and catch-up.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** The `AC1` test is written first and seen red; both criteria have a
  `kotlin.test` test in `QaTestEnvironmentConfigTest` reading the profile YAML with SnakeYAML; no Spring context, no
  JUnit assertions.
- **DOC-2, DOC-3, DOC-4, DOC-7.** The README line follows the configuration in the same pull request; a comment says
  only why; `AGENTS.md` is untouched (its 15,000-byte budget unchanged).
- **BIND-1.** The repository already has the profile YAML files, Spring Boot's profile layering and this YAML-reading
  test class; the plan invents no mechanism.

## Steps

### Step 1: Write the regression tests first and see them red

- **Files:** modify `.../security/server/service/QaTestEnvironmentConfigTest.kt`.
- Delete the `AC8 - only TEST shortens the Listing crons and raises the new-search cap` test of #971 and add the two
  tests below in its place, using the file's existing `yaml(name)` and `value(map, ...)` helpers and its `kotlin.test`
  imports (`assertEquals`, `assertNull` are already imported):

```kotlin
    @Test
    fun `AC1 - TEST runs the Listing verify and publish crons on the base profile's 15-minute schedule`() {
        val base = yaml("application.yml")
        val test = yaml("application-test.yml")

        assertEquals("0 */15 * * * ?", value(base, "ndopify", "listing", "verify", "cron"))
        assertEquals("0 */15 * * * ?", value(base, "ndopify", "listing", "publish", "cron"))
        assertNull(value(test, "ndopify", "listing", "verify", "cron"), "TEST overrides the verify cron")
        assertNull(value(test, "ndopify", "listing", "publish", "cron"), "TEST overrides the publish cron")
    }

    @Test
    fun `AC2 - base, PROD and the test profile keep their Listing crons and the new-search cap`() {
        val base = yaml("application.yml")
        val test = yaml("application-test.yml")
        val prod = yaml("application-prod.yml")
        val qa = yaml("application-qa.yml")

        assertEquals("0 */15 * * * ?", value(base, "ndopify", "listing", "verify", "cron"))
        assertEquals("0 */15 * * * ?", value(base, "ndopify", "listing", "publish", "cron"))
        assertEquals(3, value(base, "ndopify", "mandate", "max-new-searches-per-day"))

        assertEquals(200, value(test, "ndopify", "mandate", "max-new-searches-per-day"))

        assertEquals("0 15 */1 * * ?", value(prod, "ndopify", "listing", "verify", "cron"))
        assertEquals("0 0 */1 * * ?", value(prod, "ndopify", "listing", "publish", "cron"))
        assertNull(value(prod, "ndopify", "mandate", "max-new-searches-per-day"))

        assertEquals("-", value(qa, "ndopify", "listing", "verify", "cron"))
        assertEquals("-", value(qa, "ndopify", "listing", "publish", "cron"))
        assertNull(value(qa, "ndopify", "mandate", "max-new-searches-per-day"))
    }
```

- **Run red (TDD-4):** from the repository root:

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaTestEnvironmentConfigTest' -Dsurefire.failIfNoSpecifiedTests=false
```

It fails in `AC1 - TEST runs the Listing verify and publish crons on the base profile's 15-minute schedule` with
`TEST overrides the verify cron` (an `AssertionError` from `assertNull`), because `application-test.yml` still sets
`cron: "* * * * * ?"`; `AC2` passes, pinning the values that must not change. Quote that failure in the pull request.

### Step 2: Remove the TEST Listing cron overrides

- **Files:** modify `modules/ndopify-server/src/main/resources/application-test.yml`.
- Delete the `ndopify.listing.verify` block (its only key, `cron: "* * * * * ?"`) and the `cron` line of
  `ndopify.listing.publish`. Keep `require-owner-verification: false` and its comment, and
  `mandate.max-new-searches-per-day: 200`, unchanged. The `listing` section then reads exactly:

```yaml
    listing:
        publish:
            require-owner-verification: false  # Same as PROD: publish a PENDING or unusable verdict, never a contradicted one; the fact is still frozen
```

- **Run green:** the same command as Step 1 exits 0 with both `AC1` and `AC2` passing.

### Step 3: Update the server README line that promises the every-minute crons

- **Files:** modify `modules/ndopify-server/README.md` (QA data section, the story 936 bullet; targeted edit, so the
  badge block at the head is untouched).
- Replace:

```text
  `listing-photo-5.jpg` uploaded to `POST /v1/listings/{id}/images/upload`, then `verify` and `publish` while the
  TEST-only Listing verify and publish crons run (`ndopify.listing.verify.cron` and `ndopify.listing.publish.cron`
  every minute in `application-test.yml` only); a SEARCH mandate of `buyer` from `scripts/qa-templates/search-mandate.json`
```

  with (the two leading spaces are the list item's continuation indent):

```text
  `listing-photo-5.jpg` uploaded to `POST /v1/listings/{id}/images/upload`, then `verify` and `publish` while the
  Listing verify and publish crons run (`ndopify.listing.verify.cron` and `ndopify.listing.publish.cron` every 15
  minutes, inherited from `application.yml`); a SEARCH mandate of `buyer` from `scripts/qa-templates/search-mandate.json`
```

- **Run green:** from the repository root:

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaTestEnvironmentConfigTest,QaTestDataInstructionsTest' -Dsurefire.failIfNoSpecifiedTests=false
```

  Both classes pass: the README phrases `QaTestDataInstructionsTest` asserts (`buyer`, `awaiting-mandate`,
  `cancelled-lease`, `ended offer`, `Mailpit`, `max-new-searches-per-day`, `scripts/qa-fixtures/`) are untouched.

## Review Focus

- **A TEST override left behind, in any spelling.** The `AC1` test fails on any `ndopify.listing.verify.cron` or
  `ndopify.listing.publish.cron` under `application-test.yml`, not only on `* * * * * ?`; a `* * * * * ?` value
  elsewhere in the profile would be every second again.
- **Collateral removal in `application-test.yml`.** `publish.require-owner-verification: false` and
  `mandate.max-new-searches-per-day: 200` belong to other behaviour (the owner-verification gate, #971's QA cap) and
  stay; an empty `verify:` key left in the YAML is noise and is removed with its block.
- **The schedule itself.** TEST must be the base profile's `0 */15 * * * ?` — the user's decision — not every minute,
  and not `* * * * * ?`; `AC2` pins base, PROD (`0 15 */1 * * ?`, `0 0 */1 * * ?`) and `qa` (`-`) so no other
  profile's schedule or cap moves.
- **Profile layering assumed, not re-implemented.** `application-test.yml` is the `test` profile's document over
  `application.yml`; the resolved value comes from Spring Boot's merge, as PROD's overrides do today. No
  `CronExpression` parser, no new property or Spring context enters the test.
- **README fidelity.** A full rewrite of the README would clobber the CI-managed badges at its head; the edit is
  targeted to the one bullet, and the sentence no longer claims an `application-test.yml` override.
- **No ripple into QA tooling.** `scripts/qa-setup.py`, `scripts/qa_common.py` and
  `.agents/project-profile.yaml`'s `environment.test.before` timeout stay as they are; the "TEST publish cron" note
  in `scripts/qa_common.py` remains true (the cron still exists, now every 15 minutes).

## QA

The story is checked on TEST (the TEST deployment's Heroku logs carry the schedule), never in the sandbox mock — no
`**Environment:** sandbox` line.

```yaml
- ac: AC1
  type: manual
  title: "TEST fires the Listing verify and publish jobs every 15 minutes at second 0, not every second"
  as: an operator with the Heroku CLI signed in to the ndopify-server-test app
  start: "server: heroku logs --app ndopify-server-test"
  steps:
    - "Wait for this story's deploy-test run to be live on ndopify-server-test: heroku releases --app ndopify-server-test shows it as the current version."
    - "Run heroku logs --app ndopify-server-test --num 1500 and read the time stamps of the 'Running ListingJobs.verify()' and 'Running ListingJobs.publish()' lines."
    - "Watch heroku logs --app ndopify-server-test --tail for fifteen minutes after a fresh verify or publish line."
  expect:
    - "Every 'Running ListingJobs.verify()' and 'Running ListingJobs.publish()' line carries a time stamp at second 0 (hh:mm:00)."
    - "No two consecutive lines of either job are less than 15 minutes apart; none appears at second 1, 2 or 30."
    - "The 'Running ListingJobs.verify()', 'Running ListingJobs.publish()' and 'Running ListingJobs.publishing()' lines no longer repeat every second, and the recurring 'Error R14 (Memory quota exceeded)' lines are gone from the same window."
  note: "Reads the TEST app's Heroku logs only; no product account, secret or token is needed or written in a report. If no Listing is pending, the jobs log only their tenant start lines every 15 minutes."
- ac: AC2
  type: covered
  title: "Base, PROD and the qa profile keep their Listing cron schedules, and TEST keeps its raised new-search cap"
  note: "QaTestEnvironmentConfigTest pins base's 0 */15 * * * ? Listing crons and cap 3, TEST's cap 200 and no Listing cron override, PROD's 0 15 */1 * * ? and 0 0 */1 * * ? crons with no cap override, and the qa profile's '-' crons; the profile YAML files deploy as written, so no check on TEST adds anything."
```
