# Server + npc: retire the deprecated closing wizard — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Remove the deprecated closure path — `POST /v1/matches/{id}/close`, `POST /v1/mandates/{id}/close`, their services, `MandateService.closeDeal`, the two request DTOs and Partner Central's closing wizard — so that the acceptance of an offer is the only way a mandate closes, while the mandates closed the old way still read and render.

**Architecture:** A pure removal in release order: `ndopify-dto` drops `CloseMatchRequest` / `CloseMandateRequest` and is released (Task 1); `ndopify-server` drops the two routes, `MatchService.close`, `MandateService.close` and the tolerant `MandateService.closeDeal`, keeping #493's `closeDealStrict` / `MatchService.closeOnDeal` (Task 2); `ndopify-partner-central` drops the wizard, the two client methods, the `?end=close` redirect and the page's script (Task 3). No migration, no new behaviour, no page change, no prototype change.

**Tech Stack:** Kotlin 2 / Spring Boot, Spring MVC, Thymeleaf, `kotlin.test`, mockito-kotlin, `TestRestTemplate` against MySQL (server), standalone `MockMvc` (npc), `maven-release-plugin` for the DTO.

**Spec:** story [#495](https://github.com/wutsi/ndopify-mono/issues/495) — the enriched body is the design artifact (AC 1–8, the risks and the grooming record). `UI: no`: the user reclassified it at grooming; the visible changes are #486 (AC 10), #487 (AC 9) and #489 (AC 3). The baseline it removes from is described by `docs/superpowers/plans/493-both-customers-approve-and-acceptance-closes-the-deal.md` (*Deprecated close* constraint, Task 1's `closeDealStrict` / `closeOnDeal`).

## Acceptance criteria → tests

| AC | Pinned by |
|---|---|
| AC-1 one closure path | Task 0's precondition checks; Task 2's `RetiredCloseRoutesEndpointTest`; Task 4's leftover grep |
| AC-2 removed, coverage gates | Tasks 1–3 deletions; Task 4's `mvn verify` |
| AC-3 legacy readable | Task 2's `GetMandateEndpointTest` `a mandate closed outside a match still reads`; Task 3's `MandateControllerTest` `a mandate closed the old way renders its deal without an offer line` |
| AC-4 no column dropped | Task 2 adds no migration; Task 4's `git diff` check on `db/migration` |
| AC-5 gone routes | Task 2's `RetiredCloseRoutesEndpointTest`; Task 3 removes `NdMatchClient.close` / `NdMandateClient.close` |
| AC-6 prototype kept | Task 4's `git diff` check on `src/main/html` |
| AC-7 stale links | Task 3's `MandateControllerTest` `end - close is ignored`; the removed controller (no route: the app's not-found page) |
| AC-8 docs | Tasks 1–3 doc steps; Task 4's leftover grep |

## Global Constraints

- **Precondition — the offer flow is merged.** The branch must contain #485 (`Mandate.dealOfferId`, `T_MANDATE.deal_offer_id`), #493 (`MandateService.closeDealStrict`, `MatchService.closeOnDeal`), #486/#487 (no *Fermer le mandat* link in `templates/mandate.html`) and #489 (the closed-deal offer line). Task 0 checks it; if any is missing, stop and report — never recreate them here. The user also confirms the offer flow is **in use** before this story ships; the `blockedBy` links only prove it merged.
- **Modules:** `ndopify-dto` (Task 1, release gate), `ndopify-server` (Task 2), `ndopify-partner-central` (Task 3). No `ndopify-web`, `ndopify-esignature` or `ndopify-web-core` change: none of them calls the two routes.
- **API-1, API-3, API-5, YAGNI-4:** removing the two routes and the two requests is the deliberate, story-approved break of API-3's additive default; release order dto → server → npc (OPS-20); no compatibility shim, no deprecation period, no route kept "just in case".
- **API-4:** no `ErrorCode` is removed or renamed: `MATCH_NOT_ACCEPTED`, `LISTING_NOT_PUBLISHED`, `MANDATE_NOT_APPROVED`, `MANDATE_ALREADY_CLOSED` keep their meaning and are still raised by `closeDealStrict` / `closeOnDeal`.
- **DATA-1, DATA-2, DATA-3:** no migration. `deal_match_id`, `deal_outside`, `deal_offer_id` and `Mandate.dealMatchId` / `dealOutside` / `dealOfferId` stay as they are; nothing backfills.
- **DRY-4:** the DTO removal is released through the shared-module procedure, never worked around with a local copy.
- **YAGNI-2, OPS-22:** delete the dead code outright — no commented-out code, no `@Deprecated` stub, no redirect for `/mandates/{id}/close`; the `?end=close` redirect is the compatibility shim whose rollout ends here. DS-7's "a route that moves keeps a redirect" does not apply: the route is retired, not moved (the user's decision).
- **SOC-2, KISS-1:** remove, do not restructure. `MandateService.ensureNotClosed`, `age`, `findByIdForUpdate` and `MandateAccessService.ensureCanUpdate` stay (still used by `cancel` / `closeDealStrict`). No new class.
- **TDD-2, TDD-3, TDD-5:** the one new server test drives HTTP and asserts the status; the legacy-read tests assert observable reads; `kotlin.test` and mockito-kotlin only; delete the tests of removed code rather than keeping them compiling, and never add a test only to hold coverage — if a gate drops, report it.
- **DOC-2, DOC-3:** the docs change with the code: `modules/ndopify-server/CLAUDE.md`, `modules/ndopify-partner-central/CLAUDE.md` and `README.md`, `modules/ndopify-dto/CLAUDE.md` and `README.md`; KDoc that names a removed class (`MandateController`'s class KDoc) is rewritten.
- **Prototypes (cross-module rule):** nothing under `modules/*/src/main/html/` changes — not `mandate/close.html`, not the prototype's own `assets/js/partner-central.js` that mentions the wizard.
- **BIND-1:** if a precondition symbol has another name on the branch, report it rather than guessing a mapping.

## Review Focus

- **Behaviour lost with the deleted tests.** `CloseMandateEndpointTest` also pinned that a close takes a published listing off the market (sold / rented / left as is), through `ListingMandateEventListener`. Task 2 Step 1 confirms each case stays pinned elsewhere (#493's owner-approve tests, `CancelMandateEndpointTest`, the listing listener's tests) before deleting; a case pinned nowhere moves into the surviving test file whose route still closes a mandate.
- **A tolerant `closeDeal` caller left behind.** #493's `closeOnDeal` must call `closeDealStrict`, never `closeDeal`; Task 2 removes `closeDeal` and the build proves no caller remains. If a caller other than `MatchService.close` exists, stop and report.
- **The wrong half of `MandateServiceCloseDealTest` deleted.** It holds the tolerant tests (`locks the mandates in ascending id order`, `both sides closed is a conflict`, …) and #493's `strict close …` tests. Only the tolerant ones go; every `strict close …` test stays.
- **A legacy mandate that fails to render.** A row with `deal_outside = 1`, `deal_match_id` / `deal_offer_id` null and a `final_price` must read through the API and render its closed panel with price and dates and no offer line (no `NdOfferClient` call). Task 2's and Task 3's legacy tests.
- **A gone route answering 500.** `ControllerErrorHandler` maps `NoResourceFoundException` to 404 and `HttpRequestMethodNotSupportedException` to 405; `RetiredCloseRoutesEndpointTest` accepts exactly those two. Anything else is a finding, not something to fix by adding a handler.

---

### Task 0: Check the precondition

**Files:** none (read-only).

- [ ] **Step 1: Check the offer flow is on the branch**

Run from the story worktree, on the latest `origin/main`:

```bash
git grep -n "fun closeDealStrict" -- modules/ndopify-server/src/main
git grep -n "fun closeOnDeal" -- modules/ndopify-server/src/main
git grep -n "dealOfferId" -- modules/ndopify-dto/src/main
git grep -n "deal_offer_id" -- modules/ndopify-server/src/main/resources/db/migration
git grep -n "mandates/{id}/close" -- modules/ndopify-partner-central/src/main/resources/templates/mandate.html
```

Expected: the first four print a line each; the last prints nothing (#486/#487 removed the link). Also confirm #489's offer line is in the mandate page's closed panel (`git grep -n "dealOfferId" -- modules/ndopify-partner-central/src/main`). Any other result: stop and report which prerequisite is missing.

---

### Task 1: DTO — remove the two close requests (release gate)

**Files:**
- Delete: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/match/dto/CloseMatchRequest.kt`
- Delete: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/CloseMandateRequest.kt`
- Modify: `modules/ndopify-dto/CLAUDE.md` (the naming example `CloseMandateRequest` → `CancelMandateRequest`)
- Modify: `modules/ndopify-dto/README.md` (the `mandate` row: "create/update/search/close/cancel requests" → "create/update/search/cancel requests"; the `match` row if it lists the close request)

**Interfaces:**
- Produces: an `ndopify-dto` release without `CloseMatchRequest` / `CloseMandateRequest`. Tasks 2–3 build against it.

- [ ] **Step 1: Delete the two files and update the two docs**

- [ ] **Step 2: Build the DTO**

Run: `cd modules/ndopify-dto && mvn install`
Expected: BUILD SUCCESS.

- [ ] **Step 3: Commit and release (gate)**

```bash
git add -A modules/ndopify-dto
git commit -m "feat(dto): remove the deprecated close requests" -m "Refs #495"
```

Release it through the shared-module procedure (`developer` §4 *Libraries*): cherry-pick the commit onto a fresh worktree from `origin/main`, push, wait for `ndopify-dto-main.yml` to release and tag `ndopify-dto-<version>`. `main` keeps building: its modules pin the previous `<ndopify-dto.version>`. Then, on the story branch from the latest `origin/main`, bump `<ndopify-dto.version>` in the root `pom.xml` to the released version and commit `fix dependencies: ndopify-dto <version>`. While Tasks 2–3 are developed before the release, build against the DTO's `-SNAPSHOT` with a **local, uncommitted** override after `mvn install`; never commit the snapshot.

---

### Task 2: Server — remove the two close routes and the tolerant close

**Files:**
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/RetiredCloseRoutesEndpointTest.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt` (remove `close` and the `CloseMandateRequest` import)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt` (remove `close(id, CloseMandateRequest)` and `closeDeal(...)`, the import; fix any KDoc that names them, e.g. `closeDealStrict`'s "unlike [closeDeal]")
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/endpoint/MatchEndpoints.kt` (remove `close` and the import)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt` (remove `close(matchId, CloseMatchRequest)` and the import; `closeOnDeal` stays)
- Delete: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CloseMandateEndpointTest.kt`, `modules/ndopify-server/src/test/resources/db/test/mandate/CloseMandateEndpoint.sql`
- Delete: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/CloseMatchEndpointTest.kt`, `modules/ndopify-server/src/test/resources/db/test/match/CloseMatchEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt` (remove the `close - …` tests and the import)
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceCloseDealTest.kt` (remove the tolerant `closeDeal` tests; keep every `strict close …` test)
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateAccessEndpointTest.kt` (remove `agent can't close the mandate of another agent` and the import)
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchServiceTest.kt` (remove any `close` case; keep `closeOnDeal`'s)
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/GetMandateEndpointTest.kt` and `modules/ndopify-server/src/test/resources/db/test/mandate/GetMandateEndpoint.sql` (the legacy row)
- Modify: `modules/ndopify-server/CLAUDE.md` (the mandate section's `POST /{id}/close` sentence; the match section's close of an accepted match, if described; "Both lock the mandate…" now names `cancel` and the offer close)

**Interfaces:**
- Consumes: Task 1's DTO release; #493's `MandateService.closeDealStrict(searchMandateId, counterpartMandateId, matchId, finalPrice, offerId)` and `MatchService.closeOnDeal(matchId, offerId, finalPrice)`, untouched.
- Produces: no route closes a mandate but the offer flow's.

- [ ] **Step 1: Inventory what the deleted tests pin**

For each test in `CloseMandateEndpointTest` and `CloseMatchEndpointTest`, note the behaviour it asserts beyond the route itself. The listing outcome (`the published listing of a sale is sold`, `… of a rental is rented`, `a listing not published is left as is`) and the `MandateClosedEvent` side effects must stay pinned by a surviving test (#493's `OwnerApproveOfferEndpointTest`, `CancelMandateEndpointTest`, the listing listener's tests). A case pinned nowhere: add it to the surviving endpoint test of the route that still closes a mandate (#493's owner approval), same fixture style — not a new file.

- [ ] **Step 2: Write the failing tests**

`RetiredCloseRoutesEndpointTest` extends `AuthorizationAwareEndpointIntegrationTest`, `@Sql(["/db/test/clean.sql", "/db/test/mandate/GetMandateEndpoint.sql"])`, signed in as the mandate's agent (the fixture's agent user), and posts `mapOf("finalPrice" to mapOf("amount" to 140000, "currency" to "XAF"))`:

```kotlin
@Test
fun `the outside close is gone`() {
    val response = rest.postForEntity("/v1/mandates/1/close", body, ErrorResponse::class.java)
    assertTrue(response.statusCode in listOf(HttpStatus.NOT_FOUND, HttpStatus.METHOD_NOT_ALLOWED))
    // and mandate 1 is unchanged: GET /v1/mandates/1 still has its fixture status
}

@Test
fun `the match close is gone`() {
    val response = rest.postForEntity("/v1/matches/1/close", body, ErrorResponse::class.java)
    assertTrue(response.statusCode in listOf(HttpStatus.NOT_FOUND, HttpStatus.METHOD_NOT_ALLOWED))
}
```

Use a mandate id / match id the fixture has (add an `ACCEPTED` match row to the SQL only if none exists). In `GetMandateEndpointTest`, add a fixture row: a `CLOSED` mandate of the same agent with `deal_outside = 1`, `deal_match_id = NULL`, `deal_offer_id = NULL`, `final_price = 140000`, `closed_at` and `age` set, and:

```kotlin
@Test
fun `a mandate closed outside a match still reads`() {
    val mandate = get(<legacy id>)
    assertEquals(MandateStatus.CLOSED, mandate.status)
    assertTrue(mandate.dealOutside)
    assertNull(mandate.dealMatchId)
    assertNull(mandate.dealOfferId)
    assertEquals(140000L, mandate.finalPrice)
    assertNotNull(mandate.closedAt)
}
```

- [ ] **Step 3: Run them**

Run: `cd modules/ndopify-server && mvn test -Dtest='RetiredCloseRoutesEndpointTest,GetMandateEndpointTest'`
Expected: `RetiredCloseRoutesEndpointTest` FAILS (the routes answer 200/409); `GetMandateEndpointTest` passes (it characterizes the legacy read the removal must keep).

- [ ] **Step 4: Remove the code and its tests**

Delete and modify the files listed above. Do not touch `closeDealStrict`, `closeOnDeal`, `cancel`, `ensureNotClosed`, `age`, the entity's `deal*` fields or the mapper.

- [ ] **Step 5: Verify**

Run: `cd modules/ndopify-server && mvn verify`
Expected: BUILD SUCCESS, `RetiredCloseRoutesEndpointTest` green, coverage gates met. `git grep -n -E "closeDeal\(|CloseM(atch|andate)Request|fun close\(id: Long, request" -- modules/ndopify-server` prints nothing.

- [ ] **Step 6: Update the docs and commit**

```bash
git add modules/ndopify-server
git commit -m "feat(server): retire the deprecated close routes" -m "Refs #495"
```

---

### Task 3: npc — remove the closing wizard

**Files:**
- Delete: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCloseController.kt`, `MandateCloseForm.kt`, `MandateCloseRules.kt`, `MandateCloseViews.kt`, `PendingMandateClose.kt`
- Delete: `modules/ndopify-partner-central/src/main/resources/templates/mandate/close.html`
- Delete: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCloseControllerTest.kt`, `MandateCloseFormTest.kt`, `MandateCloseRulesTest.kt`, `MandateCloseTemplateTest.kt`, `MandateCloseViewsTest.kt`, `PendingMandateCloseTest.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt` and `NdMatchClient.kt` (remove `close` and the imports), with `NdMandateClientTest.kt` / `NdMatchClientTest.kt` (remove `close()`)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` (remove `END_CLOSE`, the redirect line and its comment; rewrite the class KDoc sentence about `MandateCloseController` / `?end=close`: a mandate closes when the owner accepts an offer)
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Modify: `modules/ndopify-partner-central/src/main/assets/js/mandate.js` (remove the `mandate/close.html` section, `initMandateClose`, its `page === "mandate-close"` dispatch, and the header comment's mention of the closing wizard; the contract page's comment "like the closing page's rent" loses its reference)
- Modify, only if no reader is left after #486/#487: `MandateView.closable` and its assignment in `MandateViews` (with its test assertions). `git grep -n closable -- modules/ndopify-partner-central/src` decides.
- Modify: `modules/ndopify-partner-central/CLAUDE.md` ("The close action has its own page (see below)" and the closing-wizard description) and `README.md` (the `/close` route in the mandate routes line)
- Untouched: everything under `modules/ndopify-partner-central/src/main/html/`.

**Interfaces:**
- Consumes: Task 1's DTO release; #489's closed panel (`NdOfferClient.get` by `dealOfferId`).
- Produces: no Partner Central code calls `/v1/mandates/{id}/close` or `/v1/matches/{id}/close`.

- [ ] **Step 1: Write the failing tests**

In `MandateControllerTest`, replace `end - close redirects to the closing page` with:

```kotlin
@Test
fun `end - close is ignored`() {
    val result = mvc.perform(get("/mandates/201?end=close")).andReturn()

    assertEquals("mandate", result.modelAndView?.viewName)
    assertNull(model(result)["end"])
}
```

and, unless #489 already has the same case (then keep #489's and add nothing), add:

```kotlin
@Test
fun `a mandate closed the old way renders its deal without an offer line`() {
    doReturn(
        APPROVED.copy(
            status = MandateStatus.CLOSED,
            finalPrice = 140000L,
            closedAt = <fixture date>,
            dealOutside = true,
            dealMatchId = null,
            dealOfferId = null,
        )
    ).whenever(mandateClient).get(201)

    val result = mvc.perform(get("/mandates/201")).andReturn()

    assertEquals("mandate", result.modelAndView?.viewName)
    // the closed panel's price and date are in the model, #489's offer line is absent
    verify(offerClient, never()).get(any()) // #489's NdOfferClient mock
}
```

Use the view name and model keys `MandateControllerTest` already asserts for a closed mandate (`a closed sale congratulates the sale` is the neighbour to copy).

- [ ] **Step 2: Run them**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateControllerTest`
Expected: `end - close is ignored` FAILS (`redirect:/mandates/201/close`); the legacy case passes (characterization).

- [ ] **Step 3: Remove the wizard**

Delete and modify the files listed above.

- [ ] **Step 4: Verify**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: BUILD SUCCESS, coverage gates met. `git grep -n -E "MandateClose|PendingMandateClose|END_CLOSE|initMandateClose|mandate-close|CloseM(atch|andate)Request|/close\"" -- modules/ndopify-partner-central ':!modules/ndopify-partner-central/src/main/html'` prints nothing about the wizard (`VisitController.CLOSE`, `Parallel.close` and dialog `"close"` events are unrelated).

- [ ] **Step 5: Update the docs and commit**

```bash
git add modules/ndopify-partner-central
git commit -m "feat(npc): retire the closing wizard" -m "Refs #495"
```

---

### Task 4: Whole-branch check

**Files:** none.

- [ ] **Step 1: Build everything**

Run: `mvn install -Dheadless=true`
Expected: BUILD SUCCESS.

- [ ] **Step 2: Check what must not change**

```bash
git diff --stat origin/main -- 'modules/*/src/main/html/'                 # empty (AC-6)
git diff --stat origin/main -- modules/ndopify-server/src/main/resources/db/migration   # empty (AC-4)
git grep -n -E "CloseMatchRequest|CloseMandateRequest|closeDeal\(|v1/(matches|mandates)/\{id\}/close" -- modules ':!modules/*/src/main/html' docs/agentic-workflow.md
```

Expected: the two diffs are empty; the grep prints nothing (plans under `docs/superpowers/plans/` are design records and keep their history).
