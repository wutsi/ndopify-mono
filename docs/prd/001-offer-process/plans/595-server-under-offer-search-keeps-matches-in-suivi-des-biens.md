# An Under-Offer Deal Keeps Its Matches in Both Mandates — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #595 · **Epic:** #513 (PRD-001) · **Blocked by:** none

**Goal:** `GET /v1/matches` lists a search mandate's matches while the search mandate is `APPROVED` **or**
`UNDER_OFFER` and the listing `PUBLISHED`, so a deal parked *Sous offre* keeps its accepted client in the search's
*Suivi des biens* and in the listing mandate's *Propositions et visites* (and their interest count) instead of reading
as empty.

**Architecture:** `modules/ndopify-server` only. The single mandate-status predicate in `MatchService.search` admits
`UNDER_OFFER` alongside `APPROVED`; the one read serves the search page (`mandate-id`) and the listing mandate page
(`listing-id`), and the fixture mirrors the state `OfferAcceptanceService.accept` produces — both mandates
`UNDER_OFFER`, the listing `PUBLISHED`, the match `ACCEPTED`. The matcher, the response contract, the endpoint
signature, the data model and every other module stay untouched.

**Tech Stack:** Kotlin, Spring Boot, Spring Data JPA `Specification`, `TestRestTemplate` endpoint test against MySQL,
`kotlin.test`, Flyway-seeded `@Sql` fixtures.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/595 — the enriched story (its *Context*, *Grooming decisions*,
*Acceptance criteria* and *Out of scope*) is the design artifact. The UI already ships: #557's approved
`docs/prd/001-offer-process/prototype/mandate-search.html?state=under-offer` renders the search's *Sous offre* card,
and the listing mandate page already renders *Sous offre* and *Offres reçues* under offer (#516), with its
*Propositions et visites* section; #556 shipped the public listing's *Sous offre*. `UI: no`, so this plan ports no
prototype and changes no template.

The one read, and the two readers it must keep serving:

- the search's *Suivi des biens* — `MandateController.matches` with `MatchRules.SEARCHED`
  ([MandateController.kt](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt));
- the listing mandate's *Propositions et visites* and its `N personnes intéressées` line —
  `MandateDealCandidates.clients` with `MatchRules.SENT` and `ListingViews.clients`
  ([MandateDealCandidates.kt](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateDealCandidates.kt));
- the transition that parks both mandates and leaves the listing published —
  [OfferAcceptanceService.kt](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferAcceptanceService.kt);
- the predicate this plan changes —
  [MatchService.kt](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt).

There is no open story-level prerequisite: the npc pages (#557, #516, #556) and the public *Sous offre* listing (#517)
are merged, and #519/#520 change other states, not this read. No `blockedBy` link is added.

## Global Constraints

- **Module:** `modules/ndopify-server` only. No `ndopify-dto`, `ndopify-partner-central`, `ndopify-esignature`,
  `ndopify-web`, `ndopify-web-core` change; no migration, endpoint path, DTO field or release.
- **SOC-1, SOC-2:** the one filter stays in `MatchService.search`; `MatchEndpoints` keeps mapping HTTP and running the
  domain's read-access check, and no business rule moves to the endpoint or the Specification caller.
- **DRY-1:** the set of mandate statuses whose matches stay readable is named once
  (`MatchService.LIVE_SEARCH_STATUSES`) and used once; the listing side reuses the same read, with no second predicate
  in a mapper, an endpoint or a client.
- **KISS-1, KISS-5:** no request parameter, feature flag, new layer or new query. The existing `Specification` gains one
  `in` predicate; the module's pattern is followed.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-7:** the two regression tests are written first and fail (the mandate is filtered
  out), they assert observable behaviour through `GET /v1/matches`, and they use the repository's established
  `TestRestTemplate` endpoint pattern, `kotlin.test` assertions and `@Sql` fixtures; each test name states the
  behaviour.
- **DOC-2, DOC-3:** the `MatchService.search` KDoc is updated in the same change as the predicate; nothing is added to
  the module's `CLAUDE.md`.
- **YAGNI-1, YAGNI-2:** no matcher or job change (`matchMandate` / `matchAll` / `matchListing`, the stalled-match,
  reminder and nudge queries stay `APPROVED`-only), no per-caller flag, no dead code, and no offer row seeded for a
  read that never loads it.
- **API-1, API-3, API-7:** the response type, the ordering (`coBrokerage`, `rankingScore`, `score`, `id`), the filters
  and the `limit` are unchanged; the wider set of mandates a search returns is the intended behaviour, not a contract
  break. Error answers (400/403/404/401) are unchanged.
- **TEN-2:** the read stays inside the request's tenant context and filtered by the entities' `@TenantId`; no
  hand-written tenant predicate and no match loaded by id.
- **BIND-1:** the mechanisms exist — the `Specification`, the endpoint test base class, the MySQL `@Sql` fixtures.
- **PRIV-2:** no state, personal data or log line is read, rendered or written differently; the match DTO carries no
  customer, and the listing's agent already sees the rows of an approved search.

## Review Focus

1. **The fix is applied to the wrong path.** Widening the matcher (`matchMandate` / `matchAll`) or a job query instead
   of the read would re-score matches during a parked deal or change reminders. The predicate must change in
   `MatchService.search` only. Pinned by Task 1's two new endpoint tests and the unchanged `MatchServiceTest`.
2. **The mandate-status predicate leaks a non-live status.** A negation (`!= CLOSED`, `not APPROVED`) would admit
   `PENDING_ASSIGNMENT`, `ASSIGNED`, `CANCELLED` and the legacy statuses. Use the explicit two-value set. Pinned by the
   existing `closed search` test and Task 1's new cases.
3. **The listing side still loses its client.** The listing mandate's *Propositions et visites* and its interest count
   share this read; a change tested only through `mandate-id` would leave the listing side unproven. Pinned by Task 1's
   `an under-offer listing keeps its accepted client`.
4. **The fixture does not mirror the acceptance.** `OfferAcceptanceService.accept` parks **both** mandates
   `UNDER_OFFER` and leaves the listing `PUBLISHED`; a fixture that leaves listing 104's mandate 14 `APPROVED` would
   prove a state the product never produces. The read does not consult the listing mandate's status, so no test can
   fail on it: Task 1 Step 1's fixture (mandate 14 `UNDER_OFFER`) is the record both new tests run on, and review
   checks it.
5. **A contract or sort drift rides along.** A new request field, sort key or limit is not in this story; the existing
   `SearchMatchEndpointTest` expectations must stand unchanged except for the two added tests.
6. **The fixture makes the red tests green for the wrong reason.** The new under-offer match must be `ACCEPTED`, never
   `ACTIVE`: an `ACTIVE` row would also exercise the default-status path and hide a broken mandate-status filter.
7. **Tenancy or access is bypassed.** The widened read must not load a match by id or add a tenant predicate; the
   endpoint's per-mandate / per-listing access checks stay first (the listing read remains its agent's only).
8. **The change sweeps past the read.** `MatchRepository`'s `findStalled`, `findVisitReminderDue`,
   `findAgentVisitNudgeDue` and `findCoBrokerageToNotify` filter the mandate status too and must stay `APPROVED`-only;
   the diff touches the three files below and no other query.

---

### Task 1: The match search admits an under-offer search

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt`
  (`search`'s predicate and KDoc; one companion constant)
- Modify: `modules/ndopify-server/src/test/resources/db/test/match/SearchMatchEndpoint.sql`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/SearchMatchEndpointTest.kt`

**Interfaces:**
- Consumes: `MatchService.search(request: SearchMatchRequest): List<MatchEntity>`; `MandateStatus.APPROVED`,
  `MandateStatus.UNDER_OFFER`; `MatchStatus.ACCEPTED`.
- Produces: `MatchService.LIVE_SEARCH_STATUSES: Set<MandateStatus>` =
  `setOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER)` (companion, read by `search` only).

- [ ] **Step 1: Mirror the accepted-offer state in the fixture.** In `SearchMatchEndpoint.sql`, change listing 104's
  mandate `14` from `APPROVED` to `UNDER_OFFER` in the first `T_MANDATE` insert (and its block comment), then append a
  search `7` (agent `20`) in `UNDER_OFFER` and its `ACCEPTED` match `13` on the existing `PUBLISHED` listing `104`.
  Listing 104 and its mandate 14 are the agent `20`'s, so the caller may read both sides; match `13` is `ACCEPTED`
  because the acceptance leaves it so:

```sql
-- #595: the accepted-offer state OfferAcceptanceService.accept produces: search 7 and listing 104's mandate 14 are
-- both UNDER_OFFER, the listing stays PUBLISHED and the accepted match ACCEPTED.
INSERT INTO T_MANDATE(
    id, tenant_id, customer_id, agent_id, status, mandate_type, listing_type, property_category, city_id,
    property_type, rooms, price, price_periodicity_type, currency_code
) VALUES
    (7, 1, 10, 20, 'UNDER_OFFER', 'SEARCH', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF');

INSERT INTO T_MATCH(
    id, tenant_id, mandate_id, listing_id, agent_id, status, score, ranking_score, listing_price, co_brokerage
) VALUES
    (13, 1, 7, 104, 20, 'ACCEPTED', 0.5, 0.5, 150000, FALSE);
```

  The row for mandate `14` becomes:

```sql
    (14, 1, 11, 20, 'UNDER_OFFER', 'LISTING', 'RENTAL', 'RESIDENTIAL', 2370201, 'APARTMENT', '2', 150000, 'MONTHLY', 'XAF'),
```

- [ ] **Step 2: Write the failing tests.** Add these two cases to `SearchMatchEndpointTest` (the `MatchStatus` import
  is already present): one per reader of the shared read, on the same under-offer deal.

```kotlin
@Test
fun `an under-offer search keeps its accepted match`() {
    val matches = rest.getForEntity("/v1/matches?mandate-id=7&status=ACCEPTED", SearchMatchResponse::class.java)
        .body!!.matches

    assertEquals(listOf(13L), matches.map { it.id })
    assertEquals(listOf(7L), matches.map { it.mandateId })
    assertEquals(listOf(104L), matches.map { it.listingId })
    assertEquals(listOf(MatchStatus.ACCEPTED), matches.map { it.status })
}

@Test
fun `an under-offer listing keeps its accepted client`() {
    val matches = rest.getForEntity("/v1/matches?listing-id=104&status=ACCEPTED", SearchMatchResponse::class.java)
        .body!!.matches

    assertEquals(listOf(13L), matches.map { it.id })
    assertEquals(listOf(7L), matches.map { it.mandateId })
    assertEquals(listOf(104L), matches.map { it.listingId })
}
```

- [ ] **Step 3: Run the tests and verify they fail.** From `modules/ndopify-server`, run
  `mvn test -Dtest=SearchMatchEndpointTest` (needs the local MySQL of *Environment Setup*). Expected: both new tests
  FAIL with an empty `matches` list — the under-offer search is still filtered on `APPROVED`.

- [ ] **Step 4: Implement the predicate and the KDoc.** In `MatchService`, add the companion constant, then replace
  the mandate-status predicate in `search`:

```kotlin
// A search whose matches stay readable: active, or parked under offer while its accepted offer is settled
val LIVE_SEARCH_STATUSES = setOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER)
```

```kotlin
// before
cb.equal(mandate.get<MandateStatus>("status"), MandateStatus.APPROVED),
// after
mandate.get<MandateStatus>("status").`in`(LIVE_SEARCH_STATUSES),
```

  Reword `search`'s KDoc to: *"Only while the search mandate is APPROVED or UNDER_OFFER and the listing PUBLISHED: a
  closed search, or a listing off the market, keeps its rows but isn't listed. An accepted offer parks the search
  mandate and the listing's own mandate UNDER_OFFER, so the search's Suivi des biens and the listing's Propositions et
  visites keep their accepted client; the matcher still runs for APPROVED searches only."*

- [ ] **Step 5: Run the tests and verify they pass.** `mvn test -Dtest=SearchMatchEndpointTest` — the two new cases
  PASS, and every pre-existing case (including `closed search`, `by listing`, `by listing, accepted`, `by mandate and
  listing`, `own inventory first, then co-brokerage`) stays green. Both new cases run on the Step 1 fixture: search 7
  and listing 104's mandate 14 are `UNDER_OFFER`, listing 104 `PUBLISHED`, match 13 `ACCEPTED`.

- [ ] **Step 6: Prove the matcher and the jobs are untouched.** `mvn test -Dtest=MatchServiceTest` — green, with no
  change to `matchMandate` / `matchAll` / `matchListing`. Then `git diff --name-only` shows exactly the three files
  above: no `MatchRepository` query, no npc file, no DTO.

- [ ] **Step 7: Run the module's gate.** `cd modules/ndopify-server && mvn verify` (ktlint, tests, JaCoCo gate; needs
  local MySQL). Expected: BUILD SUCCESS.

- [ ] **Step 8: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/SearchMatchEndpointTest.kt \
  modules/ndopify-server/src/test/resources/db/test/match/SearchMatchEndpoint.sql
git commit -m "fix(server): an under-offer deal keeps its matches" -m "Refs #595"
```
