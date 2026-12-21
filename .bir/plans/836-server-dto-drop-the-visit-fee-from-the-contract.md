# #836 Drop the visit fee from the contract: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#836](https://github.com/wutsi/ndopify-mono/issues/836) (`UI: no`)
**Base:** c8a20ca8f7e07d58317d27b2a80254619d6cc8fc
**Builds on:** none

**Goal:** The contract no longer carries a visit fee anywhere: `T_CONTRACT` loses `visit_fee_amount` and
`visit_fee_currency`, and `ndopify-dto` loses `Contract.visitFee` and `CreateContractRequest.visitFee`.

**Architecture:** The contract half of the DATA-3 pair #835 opened, now merged. #835 leaves the two columns in
`T_CONTRACT` unmapped (`ContractEntity` has no fee fields, `ContractMapper` answers `visitFee = Money()`,
`ContractService` ignores the request's fee, `MandateContractService` writes the approval request's fee to the
mandate) and both DTO fields deprecated and unused. This story removes the two DTO fields, every remaining reference to
them in the server and the demo and their tests, the leftover contract-fee template keys in `SearchSaleTemplateTest`,
and adds one forward migration that drops the two columns.

**Tech Stack:** Kotlin, Spring Boot, Flyway on MySQL; tests use `kotlin.test`, `mockito-kotlin`, `TestRestTemplate`
(server, real MySQL) and standalone `MockMvc` (Partner Central).

**Spec:** the story body of #836 (AC1–AC3, *Dependencies*, *Risks*, *Assumptions*).

## Global Constraints

- **Precondition (Task 0).** No code change before #835 is closed (In Testing or Done) and its `AC8` QA item is
  ticked: the backfill has been checked on TEST. The PR body says that its release reaches PROD only after #835's
  release has run there (the story's *Dependencies*).
- **DATA-1, DATA-2, DATA-3.** One new forward migration in
  [`db/migration/common/`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/resources/db/migration/common),
  versioned **the next free `V<n>_0__` when implemented** (one above the highest version on `main` then; `V55_0` is
  the highest at this base, from #835), named `contract-drop-visit-fee`. It is the contract step of #835's expand:
  nothing else is dropped, renamed or constrained.
  - `V13_0__contract-visit-fee.sql` and #835's `V54_0__mandate-visit-fee.sql` and
    `V55_0__mandate-visit-fee-backfill.sql` are never edited or deleted. A fresh database runs them in version order
    (add, copy, drop), so the backfill still finds its columns.
- **API-1, API-3.** Removing the two fields stays wire-compatible in both deploy orders. Every reader ignores unknown
  fields (`FAIL_ON_UNKNOWN_PROPERTIES: false` in the server, the three web apps, the demo; the CLI's `ApiClient`), so:
  - a newer server answers no `visitFee`, and an older web app reads its default;
  - an older client that still sends `visitFee` to `POST /v1/contracts` is accepted, the field ignored.
  `RequestMandateApprovalRequest.visitFee` stays: since #835 it writes the mandate's fee.
- **YAGNI-1, KISS-1.** No catch-up copy in the drop script and no replacement field: the fee already lives on the
  mandate and the visit (#835).
- **YAGNI-2.** The removal is complete: after it, `grep -rn "visit_fee" modules/ndopify-server/src/main` finds
  `visit_fee` columns only in `db/migration/` (V13, V54, V55 and this drop), and no `Contract` or
  `CreateContractRequest` is built or read with a `visitFee` in any module.
- **TDD-2, TDD-8.** Each criterion has a test named `AC<n> - <intent>`: an endpoint or schema test in the server, the
  existing Partner Central, demo and consumer suites for AC3.
- **DOC-3.** The migration's header comment says it is #835's contract step and that the fee lives on the mandate and
  the visit. The deprecated KDoc and annotations on the two removed fields go with them; no other KDoc mentions a
  contract's fee at this base. No `AGENTS.md` or `GLOSSARY.md` change.

## Review Focus

- **Unused imports.** ktlint passes with them in this repository (MEMORY). `Contract.kt`, `CreateContractRequest.kt`
  and `ContractMapper.kt` import `Money` only for the removed fields; `GetContractEndpointTest` and
  `CreateContractEndpointTest` import it only for the replaced visit-fee test. `ContractServiceTest` also carries an
  unused `Money` import left by #835. Grep each touched file.
- **Fixtures.** No `src/test/resources/db/test/**.sql` may still insert `T_CONTRACT.visit_fee_amount` or
  `visit_fee_currency`: the column is gone, so that fixture fails at run time, not at compile time. #835 already moved
  the fee of `GetContractEndpoint.sql`, `GetMandateEndpoint.sql`, `GetVisitEndpoint.sql` and
  `RequestMandateApprovalEndpoint.sql` to `T_MANDATE` / `T_VISIT`; the only fixture that still names `T_CONTRACT`'s fee
  columns is #835's `db/test/mandate/MandateVisitFeeBackfill.sql`, deleted with its test. Re-grep.
- **#835's backfill test.** `MandateVisitFeeBackfillTest` (and its fixture `db/test/mandate/MandateVisitFeeBackfill.sql`)
  executes the applied backfill script against the migrated schema; it fails once the columns are gone. It is deleted,
  not adapted; the script itself stays.
- **The mandate's and the visit's fee are untouched.** `MandateEntity.visitFee*`, `VisitEntity.visitFee*`,
  `Mandate.visitFee`, `Visit.visitFee`, `MandateService.visitFee`, `MandateService.updateVisitFee`, `VisitFees`,
  `MandateContractService`'s handling of `RequestMandateApprovalRequest.visitFee` and every web app's `visitFee` view
  field stay as they are. Only the contract's go. The contract generator and templates already render no fee since
  #835; the only leftovers are the two unused `has_visit_fee` / `visit_fee` keys in `SearchSaleTemplateTest`'s
  optional-criteria map, dropped in Task 1.
- **Glossary drift.** The code says `visitFee`, the term #835 proposed to the user; this story adds no name and edits
  no glossary.

---

## File Structure

**dto** (`modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/contract/dto/`)
- `Contract.kt`: remove `visitFee` (and the `Money` import).
- `CreateContractRequest.kt`: remove `visitFee` (and the `Money` import).

**server** (`modules/ndopify-server/src/`)
- `main/resources/db/migration/common/V<n>_0__contract-drop-visit-fee.sql` (new).
- `main/kotlin/.../contract/server/mapper/ContractMapper.kt`: the `visitFee = Money()` #835 left goes (with the `Money`
  import if unused).
- `main/kotlin/.../contract/server/service/ContractService.kt`, `.../mandate/server/service/MandateContractService.kt`:
  no change expected: #835 already removed the contract's fee code and its KDoc, and the approval path's `visitFee`
  writes the mandate.
- `test/kotlin/.../contract/server/ContractVisitFeeColumnsDropTest.kt` (new).
- `test/kotlin/.../contract/server/endpoint/GetContractEndpointTest.kt`, `CreateContractEndpointTest.kt`: the AC2 tests.
- `test/kotlin/.../mandate/server/endpoint/RequestMandateApprovalEndpointTest.kt`: drop the assertion that the
  contract request carries no fee (`assertNull(captured.firstValue.visitFee)`) and the stale comment above `captured`;
  the mandate-fee assertions stay.
- `test/kotlin/.../mandate/server/service/SearchSaleTemplateTest.kt`: drop the two unused `has_visit_fee` / `visit_fee`
  map keys.
- `test/kotlin/.../contract/server/service/ContractServiceTest.kt`: no contract-fee reference remains; drop its unused
  `Money` import (already unused on this base).
- Delete: `test/kotlin/.../mandate/server/migration/MandateVisitFeeBackfillTest.kt` and
  `test/resources/db/test/mandate/MandateVisitFeeBackfill.sql` (#835's).

**partner-central** (`modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/`)
- No change expected on this base: #835 already moved the mandate's fee to `mandate.visitFee` and the contract form
  sends none; no test builds a `Contract` with a `visitFee`. If the compiler names one, drop the fee argument or
  assertion.

**demo** (`modules/ndopify-demo/src/`)
- `main/kotlin/com/wutsi/ndopify/demo/world/DemoMandates.kt`: no change expected: the `contract(...)` and
  `purchaseContract()` builders already carry no `visitFee` since #835; the mandates and visits keep theirs.
- `test/kotlin/com/wutsi/ndopify/demo/world/DemoMandatesTest.kt`: drop the two `assertEquals(Money(), contract.visitFee)`
  assertions (the approved-mandate and purchase-contract tests); the mandate and visit fee assertions stay.

**esignature, web, cli:** no change; they read neither field (checked on the base). They rebuild against the new
`ndopify-dto`.

---

### Task 0: Check the precondition

- [ ] **Step 1:** `gh api repos/wutsi/ndopify-mono/issues/835 --jq '.state, (.body | split("\n")[] | select(test("^- \\[.\\] AC8")))'`
  Expected: `closed`, then the line `- [x] AC8 — …` (#835's issue is closed and its AC8 QA item is ticked).
- [ ] **Step 2:** If either is not so, stop with `OUTCOME: blocked`, naming what is missing. Change nothing.

### Task 1: Remove the two DTO fields and every reference (dto, server, demo)

Covers AC2 and AC3.

**Files:** the dto, server and demo files of *File Structure*.

**Interfaces:**
- Consumes (#835, merged at this base): `ContractEntity` without fee fields; `ContractService.setTerms(id,
  durationMonths, commissionRate)`; `MandateService.visitFee(mandate)` reading the mandate;
  `MandateView.visitFee: VisitFeeView` from `mandate.visitFee`; `MandateContractService.completeApproval` writing
  `RequestMandateApprovalRequest.visitFee` to the mandate.
- Produces: `Contract` and `CreateContractRequest` without `visitFee`. Callers must know the two fields no longer
  exist on the wire from either side, and that every reader ignores unknown fields; the dependency behind the seam is
  the in-process `ndopify-dto` module built from source in this reactor. The endpoint tests (`GetContractEndpointTest`,
  `CreateContractEndpointTest`) cross the seam through HTTP and the consumer modules' existing suites compile against
  the new DTO. Alternative weighed: keeping `visitFee` as a deprecated no-op field (the #835 state) — rejected because
  the story's point is to finish the deprecation pair and remove the contract's fee; keeping it would preserve dead
  code (YAGNI-2).

- [ ] **Step 1: Write the failing tests** (server)
  - `GetContractEndpointTest`: `AC2 - a contract answers no visitFee`. `rest.getForEntity("/v1/contracts/c-1",
    String::class.java)`; assert `200` and that the body does not contain `"visitFee"`. It replaces #835's
    `AC7 - a contract answers no visit fee` (which reads `contract.visitFee`).
  - `CreateContractEndpointTest`: `AC2 - a visitFee sent by an older client is ignored`. Post the test's `request`
    serialized as a JSON object with an extra `"visitFee"` entry (`mapOf("amount" to 5000, "currency" to "XAF")`),
    since the DTO no longer has it (for example convert `request` to a mutable map with Jackson and add the entry);
    assert `200`, and that the stored contract has the type and duration `request` creates and that
    `GET /v1/contracts/{id}` answers a body without `"visitFee"`. It replaces #835's
    `create - ignores the visit fee whatever the request carries`.
  - The new AC2 tests read raw JSON and post a JSON map, so they compile on the base and fail until Step 2. Run
    `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='GetContractEndpointTest,CreateContractEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
    and expect only those two tests to FAIL (the response still carries `visitFee`).

- [ ] **Step 2: Remove the fields and run the compiler.** Delete `visitFee` (and the `Money` import) from `Contract.kt`
  and `CreateContractRequest.kt`. Run
  `mvn -Pfast -fn -pl modules/ndopify-server,modules/ndopify-partner-central,modules/ndopify-demo,modules/ndopify-esignature,modules/ndopify-web,modules/ndopify-cli -am test-compile`.
  Expected: compile errors listing every remaining reference (`ContractMapper`, the server's contract and approval
  endpoint tests, and `DemoMandatesTest`); partner-central, esignature, web and cli compile.

- [ ] **Step 3: Remove every reference the compiler lists**
  - `ContractMapper`: drop `visitFee = Money()` and the `Money` import if unused.
  - `RequestMandateApprovalEndpointTest`: drop `assertNull(captured.firstValue.visitFee)` and the stale comment above
    `captured` (`// The contract no longer carries a fee, even when the older client sends one`), keeping `captured`
    for the duration assertion; the mandate fee assertions (`visitFeeAmount`, `visitFeeCurrency`) stay.
  - `DemoMandatesTest`: drop `assertEquals(Money(), contract.visitFee)` in `AC8 - each approved mandate has a signed
    contract and an accepted assignment` and in `AC9 - the purchase search awaits Marc's signature`; the mandate's
    `visitFee` assertions stay. `DemoMandates` needs no change.
  - `SearchSaleTemplateTest`: drop `"has_visit_fee" to true,` and `"visit_fee" to "5 000 XAF",` from the
    optional-criteria map (the contract templates stopped reading them in #835 and the test asserts neither).
  - `GetContractEndpointTest`: drop the `Money` import with the replaced test. `CreateContractEndpointTest`: drop the
    `Money` import if the replaced test was its only use, and add the imports the new test needs.
  - Partner Central: no change expected; if the compiler names a `Contract(... visitFee = …)`, drop that argument
    (the page assertions that no fee is shown stay).
  - KDoc: nothing else to edit; `RequestMandateApprovalRequest.visitFee`'s KDoc already says it writes the mandate.
  - Then check: `grep -rn "visit_fee" modules/ndopify-server/src/main` matches only files under
    `db/migration/common/`; `grep -rn "visitFee" modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/contract modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract`
    prints nothing; and `grep -rn "visitFee" modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract` prints
    only the two new AC2 tests' names and JSON literals.

- [ ] **Step 4: Run the tests**
  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='GetContractEndpointTest,CreateContractEndpointTest,RequestMandateApprovalEndpointTest,ContractServiceTest,MandateServiceTest,MandateContractGeneratorTest,SearchSaleTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`,
  `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='Mandate*Test' -Dsurefire.failIfNoSpecifiedTests=false`,
  and `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='DemoMandatesTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: PASS.

- [ ] **Step 5: Commit**: `refactor(dto): remove the contract's visit fee fields`

### Task 2: Drop the two contract columns (server)

Covers AC1.

**Files:**
- Create: `db/migration/common/V<n>_0__contract-drop-visit-fee.sql` (the next free version when implemented);
  `test/kotlin/com/wutsi/ndopify/contract/server/ContractVisitFeeColumnsDropTest.kt`
- Delete: `MandateVisitFeeBackfillTest.kt`, `db/test/mandate/MandateVisitFeeBackfill.sql`
- Check: every `src/test/resources/db/test/**/*.sql`

- [ ] **Step 1: Write the failing test**, after `EmailAddressTableDropTest`:

  ```kotlin
  package com.wutsi.ndopify.contract.server

  import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
  import org.springframework.beans.factory.annotation.Autowired
  import org.springframework.jdbc.core.JdbcTemplate
  import kotlin.test.Test
  import kotlin.test.assertEquals
  import kotlin.test.assertTrue

  /**
   * The #836 migration has dropped the contract's visit fee: it lives on the mandate and the visit since #835.
   */
  class ContractVisitFeeColumnsDropTest : TenantAwareEndpointIntegrationTest() {
      @Autowired
      private lateinit var jdbc: JdbcTemplate

      @Test
      fun `AC1 - the contract table has no visit-fee column`() {
          assertTrue(columns("%") > 0, "T_CONTRACT should exist")
          assertEquals(0, columns("visit\\_fee%"))
      }

      private fun columns(pattern: String): Int = jdbc.queryForObject(
          "SELECT COUNT(*) FROM information_schema.columns " +
              "WHERE table_schema = DATABASE() AND UPPER(table_name) = 'T_CONTRACT' AND column_name LIKE ?",
          Int::class.java,
          pattern,
      )!!
  }
  ```

- [ ] **Step 2: Run it to see it fail**
  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ContractVisitFeeColumnsDropTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: FAIL on the second assertion, `expected: <0> but was: <2>` (checked on the base).

- [ ] **Step 3: Write the migration**

  ```sql
  -- #836: the contract half of #835's move. The visit fee lives on the mandate (T_MANDATE) and on each visit
  -- (T_VISIT) since #835, whose backfill copied every contract's fee; nothing reads or writes these columns any more.
  ALTER TABLE T_CONTRACT
      DROP COLUMN visit_fee_amount,
      DROP COLUMN visit_fee_currency;
  ```

- [ ] **Step 4: Delete #835's backfill test and fixture**, and check the fixtures:
  `grep -rln "visit_fee" modules/ndopify-server/src/test/resources` lists only fixtures whose `visit_fee` columns are
  in a `T_MANDATE` or `T_VISIT` insert or update. Fix any `T_CONTRACT` one.

- [ ] **Step 5: Run the whole server suite** (the drop can break any fixture that inserts a contract):
  `mvn -pl modules/ndopify-server -am verify`. Expected: PASS, coverage gate included.

- [ ] **Step 6: Commit**: `feat(server): drop the contract's visit fee columns`

### Task 3: Verify every consumer

Covers AC3.

- [ ] **Step 1:** `mvn install -Dheadless=true` from the root (the whole reactor: every module against the new
  `ndopify-dto`, ktlint, tests, coverage gates). Expected: PASS, `ServerRouteParityTest` included (no route changes).
- [ ] **Step 2:** The PR body names the release order: this release reaches PROD only after #835's has run there.

---

## QA

```yaml
- ac: AC1
  type: manual
  title: After the deployment, the contract has no visit-fee column and every mandate keeps its fee
  as: an operator with read access to TEST's database, then busy-agent in Partner Central
  start: "server: TEST database, read-only session"
  steps:
    - Run SHOW COLUMNS FROM T_CONTRACT LIKE 'visit\_fee%';
    - Run SELECT success FROM flyway_schema_history WHERE description = 'contract-drop-visit-fee';
    - "In Partner Central (partner-central: /mandates/<one of your mandates whose visit fee is set>), look at the \"Frais de visite\" and \"Termes du contrat\" sections"
    - "Open a visit of that mandate that is not ended (partner-central: /visits/<its id>)"
  expect:
    - The first query lists no row
    - The second query answers 1
    - The "Frais de visite" section shows the mandate's fee, as before the deployment
    - "\"Termes du contrat\" shows the duration and the commission, and no \"Frais de visite\" row"
    - The visit page shows the same visit fee as before the deployment
  note: TEST's real schema and data are what the migration runs on; the schema check is also the AC1 test. Read-only, so it can be run again. Pick the mandate before the deployment to compare its fee.
- ac: AC2
  type: covered
  title: A contract answers no visit fee, and an older client's fee is ignored
  note: Decided by the DTO and the server's Jackson settings; endpoint tests named AC2 in GetContractEndpointTest and CreateContractEndpointTest.
- ac: AC3
  type: covered
  title: Every web app, the CLI and the demo work without the contract's fee fields
  note: A compile-time removal; the reactor build and each module's existing suite prove it, and no field read on TEST can differ.
```
