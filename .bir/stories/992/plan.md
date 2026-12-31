# The TEST server starts again with one migration per Flyway version: implementation plan

**Story:** [#992](https://github.com/wutsi/ndopify-mono/issues/992) (`UI: no`, bug)
**Base:** a3909709508ccd1779a1290e1e43c91c0bdefc24
**Builds on:** none

**Stands on:** merged #941 (`db/migration/common/V65_0__earned-commission.sql`, `T_EARNED_COMMISSION`) and #952
(`db/migration/test/V65_0__qa-personas.sql`, the QA persona seed), whose versions collide in TEST's shared Flyway
version space; the merged tests `OperatorAdminSeedConfigurationTest` (reading a profile's `spring.flyway.locations`
from its YAML) and `TestProfileConfigurationTest`; Flyway 10.18.0's `MigrationVersion` in `flyway-core`; and the
profile's `conflicts.ordered` sequence. Paths below are relative to the repository root.

**Goal:** The TEST profile no longer loads two migrations with Flyway version `65.0`: the `T_EARNED_COMMISSION`
migration takes the next free version when implemented, and the QA persona migration — which TEST may already have
applied — keeps its version. `ndopify-server-test` boots again and applies its pending migration, and the server's
tests fail whenever any profile's configured Flyway locations hold two migrations with the same version, so no deploy
of `main` can reintroduce the clash.

**Architecture:** `ndopify-server` only. Rename `db/migration/common/V65_0__earned-commission.sql` to the next free
`V<N>_0` across every migration location of every profile (the profile's `conflicts.ordered` sequence), keeping the
SQL and its comment unchanged; `db/migration/test/V65_0__qa-personas.sql` keeps its name and version because TEST may
already have applied it. A new plain unit test `FlywayMigrationVersionsTest` in `com.wutsi.ndopify.config` — the
package of the other configuration tests, with no Spring context — reads `spring.flyway.locations` from
`application.yml`, `application-test.yml` and `application-prod.yml` with `YamlPropertySourceLoader`, scans each
location's classpath directory for `V<version>__*.sql`, parses the version with `MigrationVersion.fromVersion`, and
asserts one migration per version in each profile. No API, DTO, endpoint, table, configuration key, page or workflow
changes; `FlywayConfiguration` in the tests and every existing seed test stay as they are.

**Tech Stack:** Kotlin, Spring Boot configuration YAML, Flyway 10.18.0 (`MigrationVersion`), `kotlin.test`, Maven
(ktlint, JaCoCo).

**Spec:** the enriched body of story #992 (AC1, Dependencies, risks, assumptions and out of scope) and the
investigation record `.bir/stories/992/investigation.md`. No prototype: `UI:` is `no`.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-server/src/main/resources/db/migration/common/V<next>_0__earned-commission.sql` | Renamed from `V65_0__earned-commission.sql` (`<next>` is the next free `V<N>_0` across all migration locations of every profile when implemented — today `V69_0`, after `test/V68_0`; profile `conflicts.ordered`): SQL and comment unchanged |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/FlywayMigrationVersionsTest.kt` | New: AC1 regression guard — every profile's configured Flyway locations hold one migration per version (fails on TEST version `65.0` before the rename) |

No other file changes: `modules/ndopify-server/README.md` names only the four `test/` QA persona migrations, which
keep their names; `clean.sql` already cleans `T_EARNED_COMMISSION`; no code references the common migration's old
path.

## Global Constraints

- **DATA-1, DATA-2, DATA-3.** The migration stays a versioned file under `db/migration/common/`; its content is not
  edited and its version only moves to a free one, so the schema and SQL stay as merged; the migration TEST may
  already have applied (`test/V65_0__qa-personas.sql`) is neither renamed nor edited.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-7, TDD-8.** The regression test comes first and fails on the grooming tree with
  TEST's version `65.0`; it asserts the configured files' observable properties through Flyway's own
  `MigrationVersion`, uses `kotlin.test` and the existing `YamlPropertySourceLoader` pattern, and carries the `AC1`
  label in its name.
- **KISS-1, KISS-5, YAGNI-1, DRY-1, DOC-3, DOC-6.** One rename and one test; no new dependency, profile key, CI job,
  helper abstraction or documentation line repeating the rule (the test name states it).
- **OPS-20.** The renamed migration runs on the TEST server's next boot, before the code that depends on
  `T_EARNED_COMMISSION` is used (#941 already merged); no migration runs out of band.
- **BIND-1.** The repository already has the `conflicts.ordered` sequence and the server test suite; the plan invents
  no new mechanism.

## Steps

### Step 1: Write the failing migration-version guard

- **Files:** create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/FlywayMigrationVersionsTest.kt`.
- A plain `kotlin.test` class `FlywayMigrationVersionsTest` in package `com.wutsi.ndopify.config` (no Spring context).
  It loads the three profile files by name — `application.yml` (LOCAL), `application-test.yml` (TEST),
  `application-prod.yml` (PROD) — with `YamlPropertySourceLoader`, the same call `OperatorAdminSeedConfigurationTest`
  uses, and reads `spring.flyway.locations`.
- For each profile, split the value on `,`, strip the `classpath:` prefix, resolve each directory from the test
  classloader (`javaClass.classLoader.getResource(...)`, as the `Qa*SeedTest` classes do), take the files whose names
  match `V<version>__<description>.sql`, read the version part between the leading `V` and the first `__`, and parse
  it with `org.flywaydb.core.api.MigrationVersion.fromVersion(...)` (`65_0` parses to `65.0`, `1_2_1` to `1.2.1`).
- Group the files of each profile by parsed version across every location that profile loads, and assert that each
  version is held by exactly one file; a failure names the profile, the version and every file of that version. One
  test method, `AC1 - every profile's Flyway locations hold one migration per version`, covers the three profiles.
- **Run red (TDD-4):** from `modules/ndopify-server`, run `mvn -Pfast test -Dtest=FlywayMigrationVersionsTest`. It
  fails on TEST with version `65.0` held by both `db/migration/common/V65_0__earned-commission.sql` and
  `db/migration/test/V65_0__qa-personas.sql`; quote that failure in the pull request.

### Step 2: Rename the common Earned commission migration to the next free version

- **Files:** rename `modules/ndopify-server/src/main/resources/db/migration/common/V65_0__earned-commission.sql` to
  `modules/ndopify-server/src/main/resources/db/migration/common/V<next>_0__earned-commission.sql`.
- `<next>` is the next free `V<N>_0` across every migration location of every profile when implemented: find the
  highest `V<N>_*` under `modules/ndopify-server/src/main/resources/db/migration/{common,local,seed,test}` and take
  the next major at `.0` — on the base tree the highest is `V68_0` in `test/`, so `V69_0`
  (`V69_0__earned-commission.sql`). Never reuse a version present in any of the four folders, even one only another
  profile loads (profile `conflicts.ordered`).
- Keep the file's SQL and comment byte-for-byte; only the file name changes (`git mv`). Do not rename, edit or
  renumber `test/V65_0__qa-personas.sql` or any other migration; no test edits are needed, since
  `QaPersonasSeedTest` names the `test/` file, not `common/`.
- **Run green:** from `modules/ndopify-server`, run
  `mvn -Pfast test -Dtest='FlywayMigrationVersionsTest,OperatorAdminSeedConfigurationTest,TestProfileConfigurationTest'`.
- Confirm no reference to the old path remains: from the repository root,
  `grep -rn "V65_0__earned-commission" modules` prints nothing. The `test/V65_0__qa-personas.sql` references in
  `modules/ndopify-server/README.md` and `QaPersonasSeedTest.kt` stay as they are.
- The repository's `mvn verify` gate runs the server suite, whose Spring contexts clean and migrate MySQL through the
  default profile locations; that proves the renamed migration still applies. No suite context boots the TEST
  profile's locations, which is why AC1's TEST check is manual.

**Data repair:** none. Flyway failed while resolving migrations, before executing any, so TEST's schema holds no
partial change; the renamed `T_EARNED_COMMISSION` migration creates its table on the server's next boot. Version
`65.0` already recorded on TEST from `db/migration/test/V65_0__qa-personas.sql` stays valid because that file keeps
its name, version and checksum. A local developer database that applied the old common `V65_0` is reset by hand (drop
and recreate the local schema); PROD is not deployed and loads no `test/` location.

## Review Focus

- `test/V65_0__qa-personas.sql` renamed or the common migration's SQL edited: that breaks the applied TEST history or
  changes the schema; the fix is a version move of the common file only.
- A fixed version number copied from the plan into a later story: `<next>` is chosen when implemented and
  `conflicts.ordered` renumbers a later migration.
- The guard hard-coding the three location lists instead of reading `spring.flyway.locations` from the YAML files: a
  profile change would then drift from the test; read the profile files like `OperatorAdminSeedConfigurationTest`.
- The guard comparing version strings instead of `MigrationVersion`: `65_0` and `65.0` would not compare equal; use
  Flyway's parser.
- A guard that boots Spring or MySQL: it is a plain unit test; the existing `QaPersonasSeedTest` and
  `QaSecondAgentSeedTest` keep asserting `test/`'s file names untouched.
- No edit to `README.md` or any `AGENTS.md`: the QA persona migration names stay unchanged and the guard test makes
  the rule executable (DOC-3, DOC-7).

## QA

```yaml
- ac: AC1
  type: manual
  title: the TEST server starts and applies its migrations
  as: visitor
  start: server: GET /actuator/health
  steps:
    - Wait for the deploy of main carrying this fix to TEST to finish.
    - Open GET /actuator/health on the TEST server.
    - Open GET /actuator/health again.
  expect:
    - The first response is HTTP 200 with {"status":"UP"}.
    - The second response is HTTP 200 with {"status":"UP"}.
  note: TEST may already record version 65.0 from db/migration/test/V65_0__qa-personas.sql; this check proves the renumbered common migration validates against that history and the flywayInitializer no longer fails. Before the fix every request on TEST answered HTTP 503 (Heroku application error).
```
