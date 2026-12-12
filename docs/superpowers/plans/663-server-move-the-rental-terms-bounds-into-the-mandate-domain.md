# Move the Rental Terms Bounds into the Mandate Domain Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move the shared `RentalTerms` policy object from the listing domain's service layer to the mandate domain's, so `mandate` no longer imports `listing` — without changing a bound, an error code, a DTO or an endpoint.

**Architecture:** `RentalTerms` is a ten-line policy object (`MAX_MONTHS = 24`, `isValid(Int?)`) used by `MandateService` and `ListingService` to validate the same two request fields. It moves verbatim to `com.wutsi.ndopify.mandate.server.service`; `MandateService`, which lands in the same package, drops its import, and `ListingService` adds one from the mandate package (the listing domain already depends on mandate in eleven files). Nothing else changes.

**Tech Stack:** Kotlin, Spring Boot, Maven, `kotlin.test`, `@Sql` endpoint fixtures.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/663 — the enriched story body is the design of record.

## Global Constraints

- **SOC-1, SOC-4** — the move is one concern, confined to one policy object and its two callers; no other file in either domain changes.
- **DRY-1** — the bounds exist in exactly one place after the move: the mandate's `RentalTerms`. No copy is left in `listing/server/service`.
- **KISS-1, KISS-5** — no new abstraction, interface or configuration; keep the existing `object` and its package-local placement beside `MandateNationality`.
- **YAGNI-1, YAGNI-2** — no new test, field, endpoint or refactor rides along; the file the move leaves behind is deleted, not commented out.
- **TDD-2, TDD-6** — a pure move: the existing endpoint tests that pin the bounds must pass before and after, unchanged; no behavioural test is added or rewritten.
- **DOC-2, DOC-3** — the moved object's KDoc travels with it and stays accurate; no agent-instruction line changes (the server `AGENTS.md` already states *"`mandate` never on `listing`"*).
- **API-3** — same request fields, response fields, statuses and error codes; no wire change and no `ndopify-dto` change.
- **TEN-1, TEN-2** — no tenant-scoped query or hand-written tenant predicate is involved; validation is in-memory.
- **BIND-1** — every mechanism this plan uses exists in the repository; invent none.

## Review Focus

- **A copy instead of a move.** The highest risk is a new `mandate` copy while the old `listing` file stays: the forbidden import survives and the bounds are duplicated. Pinned by the `grep "object RentalTerms"` and the file-absence checks in Step 8.
- **The reverse import left in `mandate`.** ktlint does not fail on an unused import in this repository, so leaving the old import compiles clean; only the import grep in Step 7 proves it is gone.
- **The bounds drift while retyping the object.** A changed range (`0..24`) or lost null branch changes the API without a wire change; pinned by the four endpoint tests in Step 6, including `terms - deposit over 24 months - 400` and `terms - advance over 24 months - 400`.
- **The listing side loses its validation.** If `ListingService`'s new import is missed, the build fails (compile); if `optionalMonths` is bypassed, `UpdateListingEndpointTest`'s two over-24 tests catch it.
- **The BFF object is touched.** `ndopify-partner-central`'s own `ui/listing/RentalTerms` is a different object; Step 9 proves every changed path is under `modules/ndopify-server/`.
- **Only the mandate side is re-pointed.** Moving the object without updating the KDoc cross-references that describe it as living in `listing` leaves a stale doc; the file's own KDoc moves verbatim.

---

### Task 1: Move `RentalTerms` to the mandate domain and rewire its two callers

**Files:**
- Move: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/RentalTerms.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/RentalTerms.kt) → `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/RentalTerms.kt`
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt) (drop the import; the object is now in this package)
- Modify: [`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingService.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingService.kt) (import it from the mandate package)

**Interfaces:**
- Consumes: `RentalTerms.isValid(value: Int?): Boolean` and `RentalTerms.MAX_MONTHS: Int` — signatures, values and semantics unchanged (`null` or `0..24`).
- Produces: `com.wutsi.ndopify.mandate.server.service.RentalTerms`, the object `MandateService.validateRentalTerms(Int?, Int?)` and `ListingService.optionalMonths(String, Int?)` already call.
- `mandate/server` no longer imports `com.wutsi.ndopify.listing.server.*`; `listing/server` keeps importing `com.wutsi.ndopify.mandate.server.*` as it already does elsewhere.

- [ ] **Step 1: Move the file**

From the repository root:

```bash
git mv modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/RentalTerms.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/RentalTerms.kt
```

- [ ] **Step 2: Change the moved file's package declaration**

In `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/RentalTerms.kt`, replace the first line:

```kotlin
package com.wutsi.ndopify.mandate.server.service
```

Keep the KDoc and the body exactly as they were:

```kotlin
/**
 * The caution and advance bounds the API accepts, like the BFF's `RentalTerms`: null (none), or a legacy 0 to 24.
 */
object RentalTerms {
    const val MAX_MONTHS = 24

    fun isValid(value: Int?): Boolean = value == null || value in 0..MAX_MONTHS
}
```

- [ ] **Step 3: Drop the now-redundant import in `MandateService`**

In `MandateService.kt`, delete the line:

```kotlin
import com.wutsi.ndopify.listing.server.service.RentalTerms
```

Nothing replaces it: `MandateService` and `RentalTerms` are now both in `com.wutsi.ndopify.mandate.server.service`. Change nothing else in the file — `validateRentalTerms`, its call sites in `create` and `update`, and its trailing comment stay as they are.

- [ ] **Step 4: Import the moved object in `ListingService`**

In `ListingService.kt`, add among the imports (alphabetically, after the `com.wutsi.ndopify.mandate.server.service.*` block it already has):

```kotlin
import com.wutsi.ndopify.mandate.server.service.RentalTerms
```

The `optionalMonths` helper and its two `TERMS` call sites are unchanged.

- [ ] **Step 5: Compile**

```bash
mvn -Pfast -pl modules/ndopify-server -am test-compile
```

Expected: `BUILD SUCCESS`. A missed import on either side fails here.

- [ ] **Step 6: Run the four endpoint tests that pin the bounds**

`ndopify-server` endpoint tests need the local MySQL (root, no password) and SMTP on `localhost:1025`.

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='CreateMandateEndpointTest,UpdateMandateEndpointTest,CreateListingEndpointTest,UpdateListingEndpointTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`, with `security deposit over 24 months - 400`, `advance rent over 24 months - 400`, `terms - deposit over 24 months - 400` and `terms - advance over 24 months - 400` all passing. This proves both domains still accept exactly `null` or `0..24`.

- [ ] **Step 7: Prove `mandate` no longer imports the `listing` server package**

```bash
grep -rn "^import com\.wutsi\.ndopify\.listing\.server" \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server
```

Expected: no output (exit code 1). The KDoc cross-references to `listing.server.service.*` in `OriginListingResolver` and `MandateListingPublication` are prose, not imports, and do not match this pattern — leave them.

- [ ] **Step 8: Prove the object moved and the listing domain reaches it through mandate**

```bash
grep -rn "object RentalTerms" modules/ndopify-server/src/main/kotlin
test ! -e modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/RentalTerms.kt
grep -n "^import com\.wutsi\.ndopify\.mandate\.server\.service\.RentalTerms" \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingService.kt
```

Expected: the first prints only `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/RentalTerms.kt`; `test` exits 0; the last prints one line. No copy, no stale file, no forbidden edge.

- [ ] **Step 9: Prove only the server module changed**

```bash
git status --porcelain
```

Expected: every path starts with `modules/ndopify-server/` — the moved file, `MandateService.kt` and `ListingService.kt`. No `modules/ndopify-dto/`, `modules/ndopify-partner-central/`, `modules/ndopify-esignature/` or `modules/ndopify-web/` path appears.

- [ ] **Step 10: Run the full server verification**

```bash
mvn -pl modules/ndopify-server -am verify
```

Expected: `BUILD SUCCESS` — ktlint, every server test (including the four classes above and the remaining `MandateService` / `ListingService` suites) and the JaCoCo gate pass.

- [ ] **Step 11: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/RentalTerms.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/RentalTerms.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingService.kt
git commit -m "refactor(server): move the rental terms bounds into the mandate domain" -m "Refs #663"
```
