# Faster dev loop — design

**Date:** 2026-12-07
**Scope:** agent workflow instructions and the Maven build. No product change, no story.
**Commits:** `chore(build): add the fast Maven profile for the inner loop`, `chore(agents): run only the touched tests
while iterating`.

## Intent

A coding agent's iteration on `ndopify-server` waited on the module's whole test suite after every edit, with ktlint
and JaCoCo in front of it. The edit itself is cheap: recompiling after one file is ~5 s, and one endpoint test class
is ~20 s including the Spring Boot boot.

Goals:

- the inner loop runs only the touched test classes, without ktlint, JaCoCo or the build metadata;
- the push gate is unchanged: `mvn verify` still runs the whole suite and the coverage gate before a PR;
- one flag (`-Pfast`) instead of two properties repeated in every document.

Non-goals (deliberately left out):

- the test-suite rework (dropping `@DirtiesContext`, a unit/integration tag split). It measured green at 4:02 for the
  whole server suite, but it changes test isolation and is a separate change.
- installing the Maven Daemon: documented as an optional local accelerator, never in CI.

## Approaches considered

1. Keep the two `-D` flags in the docs. Simple, but every command repeats them and the skip set drifts.
2. A `fast` Maven profile in the root POM, referenced as `-Pfast` (chosen). One place for the skip set, inherited by
   every module; CI never passes the profile, so it is untouched.
3. A wrapper script (`./fast.sh`). Another entry point to maintain; the profile covers it.

## What changed

- `pom.xml`: a `fast` profile setting `jacoco.skip`, `maven.antrun.skip` (ktlint), `maven.gitcommitid.skip`,
  `spring-boot.build-info.skip` and `spring-boot.repackage.skip`. Every property name was checked against the
  plugin's descriptor in the local repository, not assumed.
- `CLAUDE.md` (Build & Test Commands), `CONTRIBUTING.md` and `.claude/agents/developer.md` §2: the inner loop
  (`mvn -Pfast test -Dtest='FooTest'`, `mvn -Pfast test-compile`), `-T 1C` for reactor builds, and the Maven Daemon as
  an optional local accelerator. The whole suite and the coverage gate stay in `developer.md` §3 before the push.
- `CLAUDE.md` pruned to stay inside its 12,000 B budget (`DOC-7`): the `modules/<module>` filler bullet, the
  duplicated coverage-threshold sentence and a `.claude/references` aside.

## Evidence

Measured on this machine, offline, warm `~/.m2`:

| command | time |
|---|---|
| recompile after one changed file | 4.7 s |
| cold `test-compile` of the whole server module | 9.9 s |
| `-Pfast test -Dtest=<one unit class>` (end to end) | 10.8 s |
| `-Pfast test -Dtest=GetOfferEndpointTest` (25 tests) | 8.4 s test time |
| reactor `install -DskipTests -T 1C` | 21.5 s |
| reactor `install -DskipTests -T 1C -Pfast` | 12.0 s |
| whole server suite with the suite rework (4,300 tests) | 4:02 min |

## Verification

- `mvn -Pfast validate` prints `Skipping Antrun execution`; `mvn validate` without the profile still runs ktlint.
- `mvn -Pfast test` prints `Skipping JaCoCo execution because property jacoco.skip is set`.
- `-Pfast test -Dtest=TestProfileConfigurationTest` and `-Dtest=GetOfferEndpointTest` are green.
- `python3 .github/tools/check_agents.py` passes (CLAUDE.md inside 12,000 B).

## Follow-ups

- **Suite rework:** drop `@DirtiesContext(BEFORE_CLASS)` and remove the test instance from `TestRestTemplate`'s
  interceptor list in `tearDown`. It measured 4:02 for the whole suite, but needs two green runs before it is
  trusted, and it should be its own change.
- **Outliers:** `GetAgentMeEndpointTest.me` (51 s) and `CancelEndedMandateVisitsJobTest` (31 s) were seen on a
  contended run — a second JVM sharing the local MySQL database and GreenMail's fixed port 3025 — and should be
  re-measured on a clean one.
