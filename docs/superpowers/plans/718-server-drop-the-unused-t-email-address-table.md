# Drop the unused T_EMAIL_ADDRESS table — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#718](https://github.com/wutsi/ndopify-mono/issues/718), `UI: no`. Blocked by
[#717](https://github.com/wutsi/ndopify-mono/issues/717). Its plan is
[717-…](717-server-npc-web-stop-the-mandate-s-amazon-ses-e-mail-verifica.md).

**Goal:** Once #717 runs in PROD, nothing reads or writes `T_EMAIL_ADDRESS`. Drop the table with a new Flyway
migration and remove the last two non-migration mentions of it.

**Architecture:** This is the contract step of #717's expand/contract rollout. The change is one forward-only
`common/` migration, one test-fixture line and one doc line, all in `ndopify-server`. There are no Kotlin main-code
changes, because #717 already deleted `email/server/`.

**Tech Stack:** Flyway on MySQL 8, Spring Boot test (`TenantAwareEndpointIntegrationTest`), JDBC, `kotlin.test`.

**Spec:** the story body of #718: acceptance criteria 1–5, assumptions, risks, out of scope.

## Global Constraints

- **Precondition.** Start only when #717 is merged (closed). The merge of this story's PR waits for the user to
  confirm that #717 runs in PROD on `ndopify-server`. PROD promotion is manual and CI cannot see it. The PR body
  says so, as its first line.
- **DATA-3 / DATA-6.** This story is the separate, destructive contract step. It holds nothing except the drop and
  its two cleanups.
- **DATA-1 / DATA-2** (server `AGENTS.md` *Database Migrations*). Add one new script in `db/migration/common/`. Never
  edit V21 or V42, including V42's comment that names the table.
- **DATA-7.** Run the script on an empty schema (the test suite's clean-and-migrate) and on a populated one (the
  local database, where V21 already ran).
- **YAGNI-1 / KISS-1.** Add no backup, export, prune job or feature flag. The rows are hashes that no code reads.
- **DOC-3.** The server `AGENTS.md` line that lists the cache changes in the same commit as the drop.
- **TDD-2.** The test asserts through the database schema (`information_schema`), not through Flyway internals.
- **Testing conventions.** Use `kotlin.test` assertions (AGENTS.md *Testing Conventions*).
- **Prototypes.** Never edit anything under `docs/prototype/`.

## Review Focus

- **Rollout timing.** The PR must not merge before the user confirms #717 in PROD. A drop that boots beside a
  pre-#717 dyno breaks its `ses` mandate creation. The PR body also states the rollback floor: after this release,
  never roll back past #717's release.
- **Version collision.** Another story merged in the meantime may have taken `V44_0`. Re-list `db/migration/common/`
  just before the push and take the next free major. Two scripts with one version fail Flyway validation at boot.
- **Over-deletion in `clean.sql`.** The comment `-- Global (no tenant): its rows outlive a tenant-scoped test` also
  heads `DELETE FROM T_CONFIRMED_EMAIL;`. Keep it, and keep that line.
- **Leftovers from #717 as shipped.** If #717's implementation kept a reference that its plan said it removes, the
  grep in Task 1 Step 5 finds it. Examples: an `UPDATE T_EMAIL_ADDRESS` in a test, a KDoc naming the cache. Remove
  it in this task. If it is main code that still uses the table, stop and report instead: #717 is then not done.
- **`IF EXISTS`.** The script must succeed on a database where the table is already gone, for example a TEST database
  someone cleaned by hand.

---

### Task 1: server — drop `T_EMAIL_ADDRESS`

**Files:**
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/EmailAddressTableDropTest.kt`
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V44_0__drop-email-address.sql` (or the next
  free version, see Review Focus)
- Modify: [`modules/ndopify-server/src/test/resources/db/test/clean.sql`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/resources/db/test/clean.sql)
  (line 8, `DELETE FROM T_EMAIL_ADDRESS;`, only)
- Modify: [`modules/ndopify-server/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/AGENTS.md)
  (~158-159, *Global (no `tenantId`)*)

**Interfaces:** none. Nothing consumes or produces code.

- [ ] **Step 1: Confirm the precondition.** Run `gh api repos/wutsi/ndopify-mono/issues/717 --jq .state` and expect
  `closed`. Then run `git grep -n "T_EMAIL_ADDRESS\|EmailAddressEntity\|EmailAddressRepository" -- modules/ndopify-server/src/main`
  and expect only `V21_0__email-address.sql` and `V42_0__mandate-email-confirmation.sql`. If either check fails,
  stop and report.

- [ ] **Step 2: Write the failing test.** Make `EmailAddressTableDropTest` a subclass of
  `TenantAwareEndpointIntegrationTest`, with an `@Autowired` `JdbcTemplate`, following `VisitRepositoryTest`'s index
  test. Give its KDoc one line: the #718 migration has dropped the e-mail verification cache.

  ```kotlin
  @Test
  fun `the e-mail verification cache table is dropped`() {
      val count = jdbc.queryForObject(
          "SELECT COUNT(*) FROM information_schema.tables " +
              "WHERE table_schema = DATABASE() AND table_name = 'T_EMAIL_ADDRESS'",
          Int::class.java,
      )

      assertEquals(0, count)
  }
  ```

- [ ] **Step 3: Run it and check that it fails.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='EmailAddressTableDropTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: FAIL, `expected: <0> but was: <1>`.

- [ ] **Step 4: Implement.**
  - The migration starts with a two-line `--` comment: "#718: the mandate's SES verdict cache (V21). Nothing has read
    or written it since #717." The script is a single statement, `DROP TABLE IF EXISTS T_EMAIL_ADDRESS;`. The index
    `I_EMAIL_ADDRESS_expires_at` and the constraint `UK_EMAIL_ADDRESS_hash` go with the table, so add no separate
    `DROP INDEX`.
  - In `clean.sql`, delete line 8 only.
  - In `AGENTS.md`, change the list to: "Global (no `tenantId`): the refdata entities, `UserEntity`,
    `AuthFactorEntity`, `AgentTelegramEntity`. A user is looked up by e-mail before its membership of the tenant is
    checked." Do not touch any other line. The 12,000 B budget only shrinks.

- [ ] **Step 5: Verify.**
  - Run the Step 3 command again. Expected: PASS.
  - Run `git grep -n T_EMAIL_ADDRESS -- modules`. Expected: V21, V42 (its comment) and the new script only (AC 3).
  - Run `git grep -n "verification cache" -- modules/ndopify-server/AGENTS.md`. Expected: no output (AC 4).
  - DATA-7, populated schema. Run `cd modules/ndopify-server && mvn spring-boot:run` once against the local database,
    where V21 has already run. Expected: the log shows the new version applied, and the app starts. Stop it.
  - Run `mvn -pl modules/ndopify-server -am verify`. Expected: BUILD SUCCESS. This covers ktlint, the whole suite on a
    clean-and-migrated empty schema (AC 1, 2 and 5) and the JaCoCo gate. It needs a local MySQL and SMTP on 1025.

- [ ] **Step 6: Commit.** Use the subject `feat(server): drop the unused T_EMAIL_ADDRESS table` and the body
  `Refs #718`. Put three lines at the top of the PR body: "Merge only after #717 is confirmed live in PROD", "rollback
  floor: #717's release", and "DATA-7: run on an empty and a populated schema".

## Acceptance coverage

| AC | Task 1 step / test |
|----|--------------------|
| 1 | Step 2 `the e-mail verification cache table is dropped`; Step 5 local run on the populated schema |
| 2 | Step 4 `IF EXISTS`; Step 5 `verify` (the clean schema migrates once per run) |
| 3 | Step 5 grep |
| 4 | Step 5 `AGENTS.md` grep |
| 5 | Step 5 `mvn -pl modules/ndopify-server -am verify` |
