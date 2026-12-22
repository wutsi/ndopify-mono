# Drop the legacy e-mail conversation schema — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #865 · **Epic:** none · **Blocked by:** none
**Base:** c54e6afb209781187b1ebb88d4666ce77962d4d5
**Builds on:** none

**Goal:** Remove the legacy e-mail conversation schema that #856 left unused: drop `T_AGENT_CONVERSATION` and the two
`T_MANDATE` conversation columns with one new forward Flyway migration, and update the two test references so the
`ndopify-server` suite passes against the dropped schema.

**Architecture:** The contract step of #856's expand/contract rollout. The [story #856 plan](856-server-remove-e-mail-threading-and-give-every-e-mail-its-own.md)
deleted every reader and writer of the schema, so this change is one forward-only migration in `db/migration/common/`,
one schema integration test, and two test cleanups: a fixture line and an obsolete assertion test. There are no Kotlin
main-code changes.

**Tech Stack:** Flyway on MySQL 8, Spring Boot 4 integration test (`TenantAwareEndpointIntegrationTest`), `JdbcTemplate`,
`kotlin.test`, Maven (ktlint + JaCoCo).

**Spec:** [story #865](https://github.com/wutsi/ndopify-mono/issues/865), `UI: no`. Its enriched body is the design
artifact: the Context, AC1–AC3, Dependencies, Risks, Assumptions and Out of scope.

## Global Constraints

- **Merge gate.** Merge only after the user confirms that #856 is live in PROD on `ndopify-server`. The PR body's first
  line says so. Why: Flyway runs at boot while the previous dyno can still serve, so dropping the schema before #856's
  release is live breaks it (`DATA-3`, `DATA-6`).
- **Rollback floor.** After this release, rollback goes no further back than #856's release. Put it in the PR body
  (`OPS-20`).
- **DATA-1 / DATA-2 / DATA-6.** This story is the separate destructive contract step. Add one new script in
  `db/migration/common/`; never edit `V18_4`, `V19_1`, `V28_0` or any applied migration. It holds only the drop and its
  two test cleanups: no backup, export, prune job or feature flag (`YAGNI-1`, `KISS-1`).
- **DATA-7.** Run the migration against an empty schema (the test suite's clean-and-migrate) and a populated one (the
  local database, where V18_4, V19_1 and V28_0 already ran).
- **MySQL 8 syntax.** `DROP TABLE IF EXISTS` handles an absent table; MySQL 8 has no `DROP COLUMN IF EXISTS`, so the
  two columns are dropped with plain `DROP COLUMN` and must exist when the script runs (V18_4 and V19_1 applied).
- **TDD-2 / TDD-8.** The schema test asserts through `information_schema`, not Flyway internals, and is named after
  `AC1` (`AGENTS.md` *Testing Conventions*).
- **PRIV-1 / PRIV-3.** The dropped rows and column values are message-id strings no feature reads; removing the unused
  schema ends their retention.
- **DOC-3.** No `AGENTS.md` change: no line names the dropped table or columns, and the *E-mail subjects and voice* rule
  stays true.
- **Prototypes.** Never edit anything under `docs/prototype/`; `UI: no`.

## Review Focus

- **Rollout timing.** A PR merged before #856 runs in PROD breaks the live #856 release as soon as Flyway migrates. The
  PR body states the merge gate and the rollback floor; the developer checks #856 is closed before starting, and merges
  only on the user's PROD confirmation.
- **Version collision.** Another story merged in the meantime may take `V59_0`. Re-list `db/migration/common/` just
  before the push and take the next free version with the naming rule `V<n>_0__drop-agent-conversation.sql`. Two
  scripts with one version fail Flyway validation at boot.
- **Over-deletion in `clean.sql`.** Remove only `DELETE FROM T_AGENT_CONVERSATION;` (line 17). The comment at line 7,
  the `T_CONFIRMED_EMAIL` lines and the `T_MANDATE` cleanup stay in place.
- **Over-deletion in `AcceptAssignmentEndpointTest`.** Remove only the `AC4 - accepting an assignment stores no
  conversation state` test, the `jdbc` property and the `Autowired`/`JdbcTemplate` imports. Keep `assertNull` (it still
  asserts the e-mail headers in `accept`) and every other test.
- **Wrong columns or related legacy schema.** Drop exactly `T_MANDATE.conversation_subject` and
  `T_MANDATE.conversation_message_id`. Leave `T_USER.tenant_id`, `T_USER.party_id` and `T_USER_APPLICATION.user_id`,
  and the `AGENTS.md` line naming them, untouched: out of scope.
- **Leftover references.** A fixture or test still naming the dropped schema fails at runtime or compile; the Task 1
  Step 5 grep and full verify catch it. If main code still uses the schema, stop and report instead: #856 is then not
  done.

## File Structure

- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V59_0__drop-agent-conversation.sql` (or the next
  free version, see Review Focus)
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AgentConversationSchemaDropTest.kt`
- Modify:
  [`modules/ndopify-server/src/test/resources/db/test/clean.sql`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/resources/db/test/clean.sql)
  (line 17, `DELETE FROM T_AGENT_CONVERSATION;`, only)
- Modify:
  [`modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AcceptAssignmentEndpointTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AcceptAssignmentEndpointTest.kt)
  (the obsolete `AC4` test, its `jdbc` property and two imports)
- **Unchanged:** every existing migration; `modules/ndopify-server/AGENTS.md`; every Kotlin main source; all other
  modules; `GLOSSARY.md`; `docs/prototype/`.

---

### Task 1: server — drop the legacy e-mail conversation schema

**Files:**
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/AgentConversationSchemaDropTest.kt`
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V59_0__drop-agent-conversation.sql` (or the next
  free version, see Review Focus)
- Modify: `modules/ndopify-server/src/test/resources/db/test/clean.sql` (line 17)
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/AcceptAssignmentEndpointTest.kt`
  (the `AC4` test, the `jdbc` property and the `Autowired`/`JdbcTemplate` imports)

**Interfaces:** none. Nothing consumes or produces code.

- [ ] **Step 1: Confirm the precondition.** Run
  `gh api repos/wutsi/ndopify-mono/issues/856 --jq .state` and expect `closed`. Then run
  `git grep -n -E 'T_AGENT_CONVERSATION|conversation_subject|conversation_message_id' -- modules` and expect only
  `V18_4__mandate-conversation-subject.sql`, `V19_1__mandate-conversation-message-id.sql`,
  `V28_0__agent-conversation.sql`, `clean.sql` (line 17) and `AcceptAssignmentEndpointTest.kt` (lines 69–72). If #856
  is open, or any main source or other file names the schema, stop and report.

- [ ] **Step 2: Write the failing test.** Create `AgentConversationSchemaDropTest` in the root test package, following
  `EmailAddressTableDropTest` (#718). Give its KDoc one line: the #865 migration has dropped the legacy e-mail
  conversation schema.

  ```kotlin
  package com.wutsi.ndopify

  import org.springframework.beans.factory.annotation.Autowired
  import org.springframework.jdbc.core.JdbcTemplate
  import kotlin.test.Test
  import kotlin.test.assertEquals

  /**
   * The #865 migration has dropped the legacy e-mail conversation schema.
   */
  class AgentConversationSchemaDropTest : TenantAwareEndpointIntegrationTest() {
      @Autowired
      private lateinit var jdbc: JdbcTemplate

      @Test
      fun `AC1 - the legacy e-mail conversation schema is dropped`() {
          val tables = jdbc.queryForObject(
              "SELECT COUNT(*) FROM information_schema.tables " +
                  "WHERE table_schema = DATABASE() AND table_name = 'T_AGENT_CONVERSATION'",
              Int::class.java,
          )
          val columns = jdbc.queryForObject(
              "SELECT COUNT(*) FROM information_schema.columns " +
                  "WHERE table_schema = DATABASE() AND table_name = 'T_MANDATE' " +
                  "AND column_name IN ('conversation_subject', 'conversation_message_id')",
              Int::class.java,
          )

          assertEquals(0, tables)
          assertEquals(0, columns)
      }
  }
  ```

- [ ] **Step 3: Run it and check that it fails.** Run
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='AgentConversationSchemaDropTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: FAIL, `expected: <0> but was: <1>`.

- [ ] **Step 4: Implement.**
  - The migration starts with a two-line `--` comment: "#865: the legacy e-mail conversation schema (V18_4, V19_1 and
    V28_0). #856 removed every reader and writer; nothing has read or written it since." Then two statements: first
    `DROP TABLE IF EXISTS T_AGENT_CONVERSATION;`, then
    `ALTER TABLE T_MANDATE DROP COLUMN conversation_subject, DROP COLUMN conversation_message_id;` (formatted on
    three lines like `V57_0__contract-drop-visit-fee.sql`). No `DROP FOREIGN KEY` or `DROP INDEX`: the table's
    constraints and unique key go with the table.
  - In `clean.sql`, delete line 17 (`DELETE FROM T_AGENT_CONVERSATION;`) and nothing else.
  - In `AcceptAssignmentEndpointTest.kt`, delete the `AC4 - accepting an assignment stores no conversation state` test
    (its `@Test` through its closing brace and the blank line after it), the `jdbc` property with its `@Autowired`, and
    the `org.springframework.beans.factory.annotation.Autowired` and `org.springframework.jdbc.core.JdbcTemplate`
    imports. Keep `kotlin.test.assertNull` and every other line.
  - Change nothing else: no `AGENTS.md` edit, no main Kotlin edit, no edit to V18_4, V19_1 or V28_0.

- [ ] **Step 5: Verify.**
  - Run the Step 3 command again. Expected: PASS.
  - Run `git grep -n -E 'T_AGENT_CONVERSATION|conversation_subject|conversation_message_id' -- modules`. Expected: only
    `V18_4__mandate-conversation-subject.sql`, `V19_1__mandate-conversation-message-id.sql`,
    `V28_0__agent-conversation.sql`, the new drop script and `AgentConversationSchemaDropTest.kt` (AC2).
  - Run
    `git diff --exit-code origin/main -- modules/ndopify-server/src/main/resources/db/migration/common/V18_4__mandate-conversation-subject.sql modules/ndopify-server/src/main/resources/db/migration/common/V19_1__mandate-conversation-message-id.sql modules/ndopify-server/src/main/resources/db/migration/common/V28_0__agent-conversation.sql`.
    Expected: no output and exit code 0.
  - DATA-7, populated schema. Run `cd modules/ndopify-server && mvn spring-boot:run` once against the local database,
    where V18_4, V19_1 and V28_0 have already run. Expected: the log shows the new version applied, and the app starts.
    Stop it.
  - Run `mvn -pl modules/ndopify-server -am verify`. Expected: BUILD SUCCESS. This covers ktlint, the whole suite on a
    clean-and-migrated empty schema (AC1 and AC3) and the JaCoCo coverage gate. It needs a local MySQL and SMTP on 1025.

- [ ] **Step 6: Commit.** Commit the four files with the subject
  `feat(server): drop the legacy e-mail conversation schema` and the body `Refs #865`. Put three lines at the top of
  the PR body: "Merge only after #856 is confirmed live in PROD", "rollback floor: #856's release", and
  "DATA-7: run on an empty and a populated schema".

## QA

The profile configures no `qa` block, so no runner checks TEST. The criterion the deployed environment can change is
`manual`; AC2 and AC3 are repository checks and are `covered` by the plan's own verification and the build gate. Run
the manual check on TEST after the deployment.

```yaml
- ac: AC1
  type: manual
  title: T_AGENT_CONVERSATION and the two T_MANDATE conversation columns are gone after Flyway migrates, and the server starts
  as: an operator with access to the TEST database
  start: server: GET /actuator/health
  steps:
    - After the deployment, open GET <TEST server URL>/actuator/health.
    - In the TEST database, query information_schema.tables for T_AGENT_CONVERSATION in DATABASE().
    - In the TEST database, query information_schema.columns for T_MANDATE's conversation_subject and conversation_message_id columns.
    - Read flyway_schema_history for the new drop script.
  expect:
    - The health response is HTTP 200 with status UP.
    - information_schema.tables has no T_AGENT_CONVERSATION row for DATABASE().
    - information_schema.columns has no conversation_subject or conversation_message_id row for T_MANDATE.
    - flyway_schema_history records the new drop script as applied with success 1.
  note: no runner on — the profile configures no qa block; the migration runs at boot on the deployed TEST database, while AgentConversationSchemaDropTest pins the schema's absence on the clean-migrated test schema and Task 1 Step 5 boots the app on a populated schema.

- ac: AC2
  type: covered
  title: Legacy schema names remain only in the immutable migrations, the drop script and the schema drop test
  note: source tree — the plan's Task 1 Step 5 grep proves which files still name the schema; the deployed environment cannot alter a merged tree or the immutable V18_4, V19_1 and V28_0 scripts.

- ac: AC3
  type: covered
  title: mvn -pl modules/ndopify-server -am verify passes
  note: build gate — Task 1 Step 5 and CI run ktlint, the whole server suite on a clean-and-migrated schema including AcceptAssignmentEndpointTest, and the JaCoCo coverage gate; a check on TEST adds nothing.
```
