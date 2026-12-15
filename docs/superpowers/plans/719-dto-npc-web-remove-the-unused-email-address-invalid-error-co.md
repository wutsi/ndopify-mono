# Remove the unused EMAIL_ADDRESS_INVALID error code — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#719](https://github.com/wutsi/ndopify-mono/issues/719) — `UI: no`. Blocked by
[#717](https://github.com/wutsi/ndopify-mono/issues/717) (its plan: [717-…](717-server-npc-web-stop-the-mandate-s-amazon-ses-e-mail-verifica.md)).

**Goal:** Once #717 is live in PROD on `ndopify-server`, `ndopify-web` and `ndopify-partner-central`, nothing sends or
reads `400 EMAIL_ADDRESS_INVALID`. Delete the constant from `ndopify-dto` and the three rollout tests #717 left behind.

**Architecture:** Pure removal. `ndopify-dto` loses one constant; the web apps lose one test each (web) / two (npc).
No main code changes outside `ErrorCode.kt`: #717 already removed every reader and writer.

**Tech Stack:** Kotlin, JUnit + `kotlin.test`, mockito-kotlin, Maven reactor.

**Spec:** the story body of #719 (acceptance criteria 1–4, assumptions).

## Global Constraints

- **Precondition.** Start only when #717 is merged (closed). The merge of this story's PR waits for the human's
  confirmation that #717 runs in PROD on the three apps: PROD promotion is manual and not visible from CI.
- **API-3 / DATA-3** (AGENTS.md *DTO changes*): this is the "later PR" of #717's wire-compatible rollout; the removal
  is legal only because no deployed server returns the code any more.
- **YAGNI-1 / KISS-1.** Remove only. No replacement code, no new test for the generic 400 path: the existing
  `another 400 keeps the global message` / `another refusal keeps the review error` tests already pin it.
- **DOC-3.** The constant's KDoc goes with it. No other doc mentions the code after #717.
- **Prototypes.** Never edit anything under `docs/prototype/`; its `#380` notes stay stale (AGENTS.md *Prototypes*).
- **Unused imports.** ktlint does not report them here (MEMORY #520): after each deletion, grep the file's imports.
  `ErrorCode` stays imported in all three test files (`HTTP_INVALID_PARAMETER`, `MANDATE_RATE_LIMITED` still use it).

## Review Focus

- **Rollout timing.** The PR must not merge before #717 is confirmed in PROD; the PR body says so.
- **Leftover references.** `git grep -n "EMAIL_ADDRESS_INVALID\|email-address:invalid" -- modules` prints nothing —
  including KDoc, `AGENTS.md` and resources, not only `*.kt`.
- **Plan vs. #717 as shipped.** If #717's implementation kept a reference its plan said it removes (a KDoc, the
  `ndopify-web/AGENTS.md` line, a template test), the grep finds it: remove it here, in the module's task.
- **Over-deletion.** Only the tests that stub `EMAIL_ADDRESS_INVALID` go; the sibling generic-400 tests and the
  `badRequest(...)` helpers stay.

---

### Task 1: dto — delete the constant

**Files:**
- Modify: [`modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt)
  (~61-65: the KDoc `SES Email Validation rated…` and `val EMAIL_ADDRESS_INVALID`)

- [ ] **Step 1: Confirm the precondition** — `gh api repos/wutsi/ndopify-mono/issues/717 --jq .state` → `closed`.
  If open, stop and report.
- [ ] **Step 2: Delete** the KDoc block and the constant; keep one blank line between `CUSTOMER_NOT_FOUND` and
  `HTTP_MISSING_PARAMETER`.
- [ ] **Step 3: See what breaks** — `mvn -Pfast install -pl modules/ndopify-dto -q` then
  `git grep -n EMAIL_ADDRESS_INVALID -- modules`. Expected: only the three rollout tests of Tasks 2 and 3. Anything
  else is a #717 leftover (Review Focus): remove it in its module's task.

  Do not commit yet: the reactor does not compile until Tasks 2 and 3 are done. Commit Tasks 1–3 together or in order
  without pushing in between.

### Task 2: web — delete the interest popup's rollout test

**Files:**
- Modify: [`modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingControllerTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingControllerTest.kt)
  (the test #717 named `a 400 EMAIL_ADDRESS_INVALID from a server not yet deployed keeps the global message`, ~476-494)

- [ ] **Step 1: Delete** that `@Test` function, whole. Keep `another 400 keeps the global message` and `badRequest`.
- [ ] **Step 2: Verify** — `mvn -pl modules/ndopify-web -am verify` → BUILD SUCCESS (ktlint, tests, JaCoCo gate).
- [ ] **Step 3: Commit** Task 1 + Task 2:
  `refactor(dto): remove the unused EMAIL_ADDRESS_INVALID error code` — `ErrorCode.kt` and `ListingControllerTest.kt`,
  with `Refs #719`.

### Task 3: npc — delete the two mandate forms' rollout tests

**Files:**
- Modify: [`…/test/kotlin/com/wutsi/ndopify/npc/ui/findproperty/FindPropertyControllerTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/findproperty/FindPropertyControllerTest.kt)
  (~1361-1377)
- Modify: [`…/test/kotlin/com/wutsi/ndopify/npc/ui/offerproperty/OfferPropertyControllerTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offerproperty/OfferPropertyControllerTest.kt)
  (~1366-1382)

Both tests are the ones #717 named `a 400 EMAIL_ADDRESS_INVALID from a server not yet deployed keeps the review error`.
#717 already deleted the `*TemplateTest` counterparts.

- [ ] **Step 1: Delete** both `@Test` functions, whole. Keep `another refusal keeps the review error`, the
  `MANDATE_RATE_LIMITED` tests and `badRequest`.
- [ ] **Step 2: Verify** — `mvn -pl modules/ndopify-partner-central -am verify` → BUILD SUCCESS.
- [ ] **Step 3: Commit** `test(npc): drop the EMAIL_ADDRESS_INVALID rollout tests` with `Refs #719`.

### Task 4: whole-repo check

- [ ] **Step 1: Grep** — `git grep -n "EMAIL_ADDRESS_INVALID\|email-address:invalid" -- modules` → no output (AC 1, 2).
- [ ] **Step 2: Compile the other DTO consumers** —
  `mvn -Pfast -pl modules/ndopify-server,modules/ndopify-esignature,modules/ndopify-cli -am test-compile` → BUILD
  SUCCESS (AC 4; no server test run is needed: no server file changes).
- [ ] **Step 3: `ndopify-dto`** — `mvn -pl modules/ndopify-dto verify` → BUILD SUCCESS.
- [ ] **Step 4: PR body** states "Merge only after #717 is live in PROD on ndopify-server, ndopify-web and
  ndopify-partner-central."

## Acceptance coverage

| AC | Task / check |
|----|--------------|
| 1 | Task 4 Step 1 grep (`EMAIL_ADDRESS_INVALID`) |
| 2 | Task 4 Step 1 grep (`email-address:invalid`) |
| 3 | Unchanged `another 400 keeps the global message` (web) and `another refusal keeps the review error` (npc, ×2), green under Tasks 2–3 `verify` |
| 4 | `verify` in Tasks 2, 3 and Task 4 Step 3; `test-compile` in Task 4 Step 2 |

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), and every criterion is a repository-level check the
deployed environment cannot change: AC1, AC2 and AC4 are proved by the plan's greps and Maven gates, AC3 by the
existing controller tests. All four are `covered`; nothing is run on TEST.

```yaml
- ac: AC1
  type: covered
  title: No EMAIL_ADDRESS_INVALID reference remains under modules
  note: source tree — Task 4 Step 1's grep proves it; TEST cannot alter a merged tree, so a check there adds nothing.

- ac: AC2
  type: covered
  title: No "email-address:invalid" literal remains under modules
  note: source tree — Task 4 Step 1's grep proves no string literal survives the constant; TEST cannot alter a merged tree, so a check there adds nothing.

- ac: AC3
  type: covered
  title: The generic 400 messages of the web and npc forms are unchanged
  note: controller logic — the existing `another 400 keeps the global message` and `another refusal keeps the review error` tests pin it; the deployed environment cannot send the old server's EMAIL_ADDRESS_INVALID answer, so a check there adds nothing.

- ac: AC4
  type: covered
  title: mvn verify passes for dto, web and partner-central, and server and esignature compile
  note: build gate — the three modules' mvn verify runs and the two test-compile runs decide it; a check on TEST adds nothing.
```
