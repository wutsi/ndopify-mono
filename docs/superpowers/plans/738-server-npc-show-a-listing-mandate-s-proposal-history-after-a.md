# Show a Listing Mandate's Proposal History After Approval — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #738 · **Epic:** none · **Blocked by:** none

**Goal:** Keep a LISTING mandate's *Suivi des correspondances* after approval — every sent proposal as a card on active mandates (`APPROVED` / `UNDER_OFFER`), and read-only accepted/refused history on ended ones (`CLOSED` / `CANCELLED`) — whatever the mandate's later status and the listing's status.

**Architecture:**
- `ndopify-server`: `GET /v1/matches?listing-id=…` becomes the listing's full proposal-history read. When `listingIds` is non-empty, `MatchService.search` drops the live-search and `PUBLISHED`/closed-listing-grace predicates and keeps the requested id/status filters, ordering, pagination, access check (`ListingAccessService.ensureIsAgent`) and tenant isolation. A `mandate-id`-only request keeps today's live rule plus #731's closed-listing grace. No wire-contract change.
- `ndopify-partner-central`: `MandateController` resolves the listing of a LISTING mandate once approved (`approvedAt != null`, `CANCELLED` included) and builds the section whenever the listing exists; `listingClients` no longer requires `PUBLISHED`. Active mandates request `MatchRules.SENT` and show every sent proposal, with `REJECTED` / `EXPIRED` in a final **Terminés** group; ended mandates request only `ACCEPTED` / `REJECTED`, render read-only history without CTAs, and show a history-neutral empty sentence. The approved v2 prototype is ported, not redesigned.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, MySQL 8, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, Maven.

**Spec:** [story #738](https://github.com/wutsi/ndopify-mono/issues/738) — its enriched body, AC1–AC8 and approved prototype mapping are the design artifact; the approved design baseline is [2026-12-17-listing-proposal-history-design.md](../specs/2026-12-17-listing-proposal-history-design.md). Approved prototype (2026-12-17, on `main`): [mandate.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/mandate.html), [partner-central.js](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/js/partner-central.js), [README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md) (row `#738` and *To review #738*; fixtures 319/320, offers 8050/8051 alongside #737's 316/317).

## File Structure

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt` — `search` widens `listing-id` reads to the listing's full proposal history; `mandate-id`-only reads stay live-only.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/endpoint/MatchEndpoints.kt` — endpoint KDoc only (access check unchanged).
- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/match/dto/SearchMatchRequest.kt` — KDoc/comments only; no field/type change.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/SearchListingProposalHistoryEndpointTest.kt` — AC1/AC2 endpoint tests.
- `modules/ndopify-server/src/test/resources/db/test/match/SearchListingProposalHistory.sql` — synthetic fixture for the new endpoint test.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRules.kt` — `REJECTED` tag (`Refusé`, `neutral`) and `Refusé le …` answer line.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ProposalGroup.kt` — adds `ENDED("Terminés")` last.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt` — `ProposalsView` drops `outcomes` and carries `readOnly`; KDocs updated.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt` — `PROPOSAL_ROWS` covers `MatchRules.SENT`; `clients` keeps every given match, groups `REJECTED` / `EXPIRED` in `ENDED`, carries `readOnly`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` — listing resolution from approval, `CANCELLED` received offers, requested statuses per mandate state, `mayAct = false` on ended, active section on draft/ended listings, unchanged activity-line gate.
- `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` — listing section: outcomes line removed, read-only CTAs/links plumbing, history-neutral empty sentence, updated comments.
- `modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-detail.html` — optional `readOnly` parameter omits the confirm CTA and countdown on ended mandates while keeping the title link and tag.
- Tests: `MatchRulesTest`, `ListingViewsTest`, `MandateControllerTest`, `MandateTemplateTest`; existing listings/search/visit tests stay green.

## Global Constraints

- **Modules and scope:** `ndopify-server`, `ndopify-partner-central`, plus the comment-only `SearchMatchRequest` KDoc in `ndopify-dto`. No new endpoint, DTO field, offer/visit read API change, home/listing/public page change, or lifecycle change (YAGNI-1, YAGNI-2, API-3, API-5).
- **Approved prototype is the baseline** (DS-5): active mandates show all `MatchRules.SENT` cards with `REJECTED` / `EXPIRED` in a final **Terminés** group, outcomes line removed; ended mandates show only accepted/refused cards read-only with the exact history-neutral sentence « Ce mandat s'est terminé sans proposition acceptée ou refusée. » and no *Confirmer la visite* / countdown / *Ouvrir et transmettre* / scheduling CTA. Reuse the shipped `.assignment` / `.proposal-card`, `.status-tag` tones (`Refusé` neutral, `Expirée` warning), `.match-fragment`, `.agent-card` and alerts; no new component, variant, token or CSS (DS-1, DS-2).
- **Server read contract** (API-1, API-3, API-7, TEN-1, TEN-2, TEN-6, AUTH-2, AUTH-3, AUTH-4): `listing-id` reads return requested statuses regardless of search-mandate/listing status, keeping shape, order, `limit`/`offset`, 100-match cap, tenant isolation and `ListingAccessService` checks; `mandate-id`-only reads keep today's live rule plus #731's closed-listing grace. Errors and their check order `400`/`401`/`403`/`404` are unchanged.
- **NPC state rules** (SOC-1, DRY-1, KISS-1, YAGNI-1): one source for labels/tags (`MatchRules`), one grouping (`ProposalGroup`/`ListingViews.group`); section visible for a LISTING mandate with `approvedAt != null` and a listing; no section without a listing or cancelled before approval; `PROPOSED`/`EXPIRED` omitted on ended mandates and no listing outcomes line (`MatchRules.outcomes` stays search-only). The listing activity line keeps its current gate and figures (#737 owns changes there).
- **Web baseline, accessibility, formatting, privacy** (WEB-1, WEB-2, WEB-3, WEB-5, DS-3, DS-4, A11Y-1, A11Y-2, A11Y-4, A11Y-6, A11Y-8, DRY-1, PRIV-19): server-rendered without JavaScript; French copy; dates/amounts through `TenantFormatter`; status badges carry their word; semantic headings/links; visible focus; no horizontal scroll at 390/768/1440 px; synthetic fixture data only; no new log line carries personal data (PRIV-13).
- **Docs and tests** (DOC-2, DOC-3, TDD-1, TDD-2, TDD-3, TDD-7, TDD-8): KDocs/template comments updated with the rules; every new behaviour starts with a failing test named after its `AC<n>` through the public surface, using `kotlin.test`, mockito-kotlin and existing fixtures.
- **Verification:** during editing `mvn -Pfast -pl modules/<module> -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`; final `mvn -pl modules/ndopify-server -am verify` (needs local MySQL and SMTP on localhost:1025) and `mvn -pl modules/ndopify-partner-central -am verify`.

## Review Focus

1. **The widening leaks to `mandate-id`-only reads or visit booking.** `listingIds` non-empty drops the live-search, `PUBLISHED` and closed-listing-grace predicates; `listingIds` empty must keep every existing filter, including #731's grace. Pinned by Task 1 `SearchListingProposalHistoryEndpointTest`, existing `SearchMatchEndpointTest`, and `MandateVisitControllerTest`.
2. **Access and tenant isolation loosen on the listing read.** The widened query must stay behind `ListingAccessService.ensureCanRead` + `ensureIsAgent` and Hibernate `@TenantId`: customer/other agent `403`, unreadable/unknown/foreign-tenant listing `404`, `400`/`401` unchanged. Pinned by Task 1 `AC2` tests.
3. **The section appears where it must not, or disappears where it must stay.** Gating is `LISTING` + `approvedAt != null` + listing found; draft/rented/sold/cancelled/expired listings keep it, no listing or cancelled-before-approval keeps no section, failed primary reads leave it out, failed visits/offers reads keep cards and warnings. Pinned by Task 3 controller/template tests and Task 2 grouping tests.
4. **Read-only CTAs leak or links vanish.** On `CLOSED` / `CANCELLED`: no *Confirmer la visite* (nor countdown), no *Ouvrir et transmettre*, no scheduling CTA; the visit title link, offer link and own search-mandate link stay; shared `visit-detail` changes must not alter search-card or active-listing CTAs. Pinned by Task 3 template tests and Task 2 read-only tests.
5. **Statuses, tags, order, outcomes or empty copy drift.** Active mandates show all four sent statuses, `REJECTED`/`EXPIRED` in last **Terminés** newest answer first, `Refusé` neutral / `Refusé le …`, `Expirée` warning / `Envoyé le …, sans réponse`; ended mandates omit/count nothing for `PROPOSED`/`EXPIRED`; the listing outcomes line is gone while the search side keeps its own; empty sentence differs active vs ended. Pinned by Task 2 `MatchRulesTest`/`ListingViewsTest` and Task 3 `MandateTemplateTest`.
6. **Other mandate sections or the activity line change as a side effect.** Resolving the listing for ended mandates must not render *L'annonce*, images, ownership or an activity line there; the search section, list card, co-brokerage and visit-booking flow stay unchanged. Pinned by Task 3 controller/template tests and existing search/listing tests.

---

### Task 1: Server listing proposal-history read (AC1, AC2)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/endpoint/MatchEndpoints.kt` (KDoc)
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/match/dto/SearchMatchRequest.kt` (comments only)
- Create: `modules/ndopify-server/src/test/resources/db/test/match/SearchListingProposalHistory.sql`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/SearchListingProposalHistoryEndpointTest.kt`

**Interfaces:**
- Consumes: `MatchService.search(request: SearchMatchRequest): List<MatchEntity>`, `MatchRepository.findAll(Specification, Pageable)`, `ClosedListingOfferGrace.keptMatchIds(matchIds, now)`.
- Produces: unchanged `MatchService.search` signature; when `request.listingIds.isNotEmpty()` the query has only the requested status predicate, `mandate-id` predicate when given, `listing-id` predicate when given (no live-search, listing-status or grace predicate); when `listingIds.isEmpty()` it behaves exactly as today.

- [ ] **Step 1: Write the failing endpoint tests and fixture.**

Create `SearchListingProposalHistory.sql` with tenant 1/tenant 2, caller agent 20 (user 11) and other agent 30, and synthetic rows:
- listing **201** (`CANCELLED`, mandate `1201`, agent 20) carrying matches **301** `PROPOSED` on an `APPROVED` search (mandate 1), **302** `ACCEPTED` on an `UNDER_OFFER` search (2), **303** `REJECTED` on a `CLOSED` search (3), **304** `EXPIRED` on a `CANCELLED` search (4), **305** `ACCEPTED` on agent 30's `APPROVED` search (5);
- listing **202** (`RENTED`, mandate `1202`, agent 20) with match **311** `ACCEPTED` on search 1;
- listing **203** (`PUBLISHED`, mandate `1203`, agent 20) with match **321** `ACTIVE` on search 1 and **322** `REJECTED` on `CLOSED` search 3;
- listing **205** (`PUBLISHED`, mandate `1205`, agent 30) with a match, and listing **204** (`CANCELLED`, mandate `1204`, agent 30) with a match, for access refusals; listing **901** (tenant 2) for tenant isolation. All searches/listings/matches are synthetic; no offers are needed. Match **307** is `ACCEPTED` on search 1 (`APPROVED`) and listing 201 (`CANCELLED`) with no offer: `mandate-id=1&status=ACCEPTED` must hide it (no #731 grace without an ended offer) while `listing-id=201&status=ACCEPTED` returns it.

Create `SearchListingProposalHistoryEndpointTest` extending `AuthorizationAwareEndpointIntegrationTest`, `@Sql(value = ["/db/test/clean.sql", "/db/test/match/SearchListingProposalHistory.sql"])`:
- `AC1 - a cancelled listing returns its matches across search-mandate and listing statuses` — `GET /v1/matches?listing-id=201&status=PROPOSED&status=ACCEPTED&status=REJECTED&status=EXPIRED` answers `200` with ids `301, 302, 303, 304, 305, 307`, each with its own status/mandate/listing and the existing response shape; `listing-id=202` returns its accepted match; statuses, ranking order, `limit`/`offset` and the 100-match cap follow today's `SearchMatchRequest`/`OffsetLimitPageRequest` rules.
- `AC1 - listing status filter and pagination stay contract` — `listing-id=201&status=ACCEPTED` returns only accepted matches; `limit=1&offset=1` returns the second page in best-rank order.
- `AC2 - a mandate-id-only read stays live-only` — `mandate-id=4` (cancelled search) returns empty; `mandate-id=3` (closed search) returns empty even though listing 203 is published; `mandate-id=1&status=ACCEPTED` hides the accepted match on cancelled listing 201 with no ended offer; existing `SearchMatchEndpointTest` stays green.
- `AC2 - a listing read stays restricted to the listing's agent or an admin` — `listing-id=205` (published, other agent) returns `403` `HTTP_ACCESS_DENIED`; `listing-id=204` (cancelled, other agent) and `listing-id=901` (other tenant) return `404` `LISTING_NOT_FOUND`; `listing-id=999` returns `404`; missing ids return `400` `HTTP_MISSING_PARAMETER` naming `mandate-id`; anonymous returns `401` `AUTH_UNAUTHORIZED`.

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='SearchListingProposalHistoryEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — listing 201 returns no closed/cancelled-search matches and the narrowed read hides them.

- [ ] **Step 2: Implement the widened listing read.**

In `MatchService.search`, build the base predicates (mandate status in `LIVE_SEARCH_STATUSES` only when `listingIds.isEmpty()`, root status in requested `statuses`, optional mandate id predicate, optional listing id predicate). Keep #731's grace calculation only for `listingIds.isEmpty()` (for a `listing-id` read it is neither needed nor applied); for `listingIds.isEmpty()` keep the existing `PUBLISHED` or #731 closed-listing-grace predicate on the listing. For `listingIds.isNotEmpty()` add no listing-status predicate. Keep the sort (`coBrokerage`, `rankingScore` desc, `score` desc, `id` asc) and `OffsetLimitPageRequest(request.offset, request.limit, sort)` unchanged. Update the `MatchService.search`, `MatchEndpoints.search` and `SearchMatchRequest` KDoc/comments to state the listing-side history rule and the mandate-only live rule.

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='SearchListingProposalHistoryEndpointTest,SearchMatchEndpointTest,SearchClosedListingMatchEndpointTest,SearchClosedListingMatchWindowEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 3: Run the server module verification.**

Run: `mvn -pl modules/ndopify-server -am verify` (needs local MySQL root with no password and SMTP on localhost:1025)
Expected: PASS — ktlint, all endpoint/unit tests and the coverage gate.

- [ ] **Step 4: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/endpoint/MatchEndpoints.kt \
  modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/match/dto/SearchMatchRequest.kt \
  modules/ndopify-server/src/test/resources/db/test/match/SearchListingProposalHistory.sql \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/SearchListingProposalHistoryEndpointTest.kt
git commit -m "feat(server): read a listing's full proposal history" -m "Refs #738"
```

### Task 2: NPC proposal rules, groups and views (AC4, AC5, AC6)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ProposalGroup.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRulesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt`

**Interfaces:**
- `MatchRules.tag(match)` returns `MandateRules.Tag("Refusé", "neutral")` for `REJECTED`; `MatchRules.answer(match, formatter)` returns `Refusé le <answeredAt>` for `REJECTED`, else `Envoyé le <proposedAt>`.
- `ProposalGroup` adds `ENDED("Terminés")` after `UNDER_OFFER`.
- `ProposalsView(rows, readOnly: Boolean = false, visitsUnavailable: Boolean = false, offersUnavailable: Boolean = false)` — `outcomes` removed.
- `ListingViews.PROPOSAL_ROWS: Set<MatchStatus> = MatchRules.SENT.toSet()`.
- `ListingViews.clients(..., readOnly: Boolean = false): ListingClientsView` — keeps every match given, groups `REJECTED` / `EXPIRED` in `ProposalGroup.ENDED` (ordered newest `answeredAt ?: proposedAt` first), propagates `readOnly` to `ProposalsView`.

- [ ] **Step 1: Write the failing unit tests.**

In `MatchRulesTest`:
- extend `tag()` with `assertEquals(MandateRules.Tag("Refusé", "neutral"), MatchRules.tag(MATCH_A.copy(status = MatchStatus.REJECTED)))`;
- extend `answer()` with `"Refusé le 29 oct. 2026"` for rejected with `answeredAt = answeredAt`, and `"Envoyé le 28 oct. 2026"` for rejected without `answeredAt`.

In `ListingViewsTest`, update the shared `PROPOSALS` expectations now that the refused match is a card (4 rows; order `9003, 9002, 9001, 9004`; clients `Client d'un autre agent, Sandrine Eboa, Carine Ndongo, Sandrine Eboa`; groups `Intéressés, En attente, Terminés`; tags `Intéressé, Intéressé, En attente, Refusé`; sent lines including `Refusé le 26 oct. 2026`), remove `outcomes` assertions, and add:
- `AC4 - every sent status is a card, refused and expired in Terminés` — `ListingViews.clients(PROPOSALS + Match(id=9005, mandateId=204, listingId=501, agentId=AGENT.id, status=MatchStatus.EXPIRED, proposedAt=day(24)), ...)`: 5 rows, `Expirée` warning tag, `Envoyé le 24 oct. 2026, sans réponse`, final group `Terminés` with ids `[9004, 9005]` (newest answer first), other-agent card metadata preserved.
- `AC5 - only the matches given are shown and readOnly is carried` — with only accepted/rejected matches and `readOnly = true`, rows contain exactly those matches and `proposals.readOnly` is true; default is false.
- `AC6 - read-only keeps the visit and offer data on the row` — a requested visit and a `WITH_AGENT` offer are still on the row when `readOnly = true`; no CTA is decided in the view (controller/template tests pin the CTAs).

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MatchRulesTest,ListingViewsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — `REJECTED` tag/line missing, refused client absent, no `ENDED` group/readOnly field.

- [ ] **Step 2: Implement rules, group and views.**

Update `MatchRules` (`TAGS`, `answer`, KDoc), `ProposalGroup` (`ENDED("Terminés")`), `ListingView.kt` (`ProposalsView`, KDocs), and `ListingViews.clients`/`group`:
- `PROPOSAL_ROWS = MatchRules.SENT.toSet()`;
- `visible = matches` (every given match keeps a row);
- `group()` puts `MatchStatus.REJECTED` and `MatchStatus.EXPIRED` in `ProposalGroup.ENDED` before any visit/offer branch; active groups stay as today;
- `clients` accepts `readOnly: Boolean = false` and builds `ProposalsView(rows = rows, readOnly = readOnly, visitsUnavailable = ..., offersUnavailable = ...)`;
- remove `outcomes` from `ProposalsView`; keep `MatchRules.outcomes` unchanged for the search section.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MatchRulesTest,ListingViewsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 3: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRules.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ProposalGroup.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRulesTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt
git commit -m "feat(npc): group sent proposals and ended history" -m "Refs #738"
```

### Task 3: NPC mandate page — approved history, read-only mode and actions (AC3, AC4, AC5, AC6, AC7, AC8)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-detail.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `ListingViews.clients(..., readOnly = readOnly): ListingClientsView`, `ProposalsView.readOnly`, `MatchRules.SENT`, `ReceivedOfferViews.byMatch(..., mayAct = !readOnly && ...)`.
- Produces: `MandateController.listingId(mandate)` resolves the listing of a LISTING mandate when `approvedAt != null` (any status, `CANCELLED` included); `listingClients(agent, listing, offers, coBrokerage, statuses, readOnly)` builds for any listing status; `received` is read on `CANCELLED` approved mandates; `fragments/visit-detail :: detail(v, label, scheduleUrl, readOnly)` omits the confirm CTA, countdown and scheduling CTA when `readOnly` is true.

- [ ] **Step 1: Write the failing controller and template tests.**

In `MandateControllerTest`, add/adjust:
- `AC3 - a cancelled listing mandate with a cancelled listing shows its proposals` — `CANCELLED` mandate with `approvedAt != null`, listing `CANCELLED`; stub `matchClient.searchByListings(listOf(501), listOf(ACCEPTED, REJECTED))`; assert `listingProposals` is non-null, `readOnly = true`, rows only accepted/rejected, `offerClient.searchByListingMandate(201)` is read, and `listingStats`/`mandateListing` are null.
- `AC3 - a mandate cancelled before approval has no section` — `CANCELLED` with `approvedAt = null`; `listingProposals` null, listing lookup not attempted.
- `AC3 - an approved listing mandate with no listing yet has no section` and `AC3 - an approved pre-publication draft listing shows the active section` — stub `findIdByMandate` null vs listing `DRAFT`; the latter returns an empty `ProposalsView` with `readOnly = false` and requests `MatchRules.SENT`.
- `AC3 - failed matches or mandates reads leave the section out` (cancelled and active) and existing visits/offers-unavailable tests stay green.
- `AC4 - an active listing mandate requests every sent status` — `verify(matchClient).searchByListings(listOf(501), MatchRules.SENT)`; rows include proposed/refused/expired from the fixture.
- `AC5 - an ended listing mandate requests accepted and rejected only` — `CLOSED`/`CANCELLED` with listing `RENTED`/`CANCELLED`; `verify(matchClient).searchByListings(listOf(501), listOf(ACCEPTED, REJECTED))`; no `PROPOSED`/`EXPIRED` request; `readOnly = true`.
- `AC5 - a cancelled listing mandate reads received offers with no action` — stub `offerClient.searchByListingMandate` returning a `WITH_AGENT` summary; row's `offer?.transmittable` is false while its `offer?.href` remains; `approved` mandate keeps `transmittable = true`.
- `AC7 - an ended listing mandate gains no listing card or activity line` — assert `model["mandateListing"]` and `model["listingStats"]` are null on the cancelled/closed fixture; existing search-side tests remain unchanged.
- Update tests currently pinning *no section on a closed listing*, `outcomes == "1 refusé"`, three listing rows and `refused only counted` to the new rule (4 rows, rejected in *Terminés*, no `outcomes`).

In `MandateTemplateTest`, add/adjust:
- `AC4 - an active listing mandate renders refused and expired cards in Terminés` — fixture includes rejected + expired matches; assert `[data-proposal]` count, `#proposal-9004 [data-proposal-tag]` `Refusé` / `status-tag--neutral`, `#proposal-9004 [data-proposal-summary]` `Refusé le 26 oct. 2026`, expired tag `Expirée` / `status-tag--warning` and `Envoyé le …, sans réponse`, final `h3.assignments__group-title` `Terminés`, no `[data-proposal-outcomes]`.
- `AC5 - an ended listing mandate renders only answered proposals with history-neutral empty copy` — cancelled/closed mandate rendering accepted+rejected cards, no proposed/expired cards, no outcomes; empty result renders exactly « Ce mandat s'est terminé sans proposition acceptée ou refusée. » while an approved draft listing with no proposal keeps the active sentence; cancelled-before-approval renders no `[data-listing-proposals]`; closed mandate keeps `[data-offers-received-section]` unchanged.
- `AC6 - an ended mandate hides CTAs and keeps links; an active one keeps actions` — cancelled fixture with a requested visit and a `WITH_AGENT` offer: `[data-proposal-visit]` title link `/visits/{id}` and *À confirmer* tag stay, `[data-visit-link]`/`[data-visit-timer]`/`[data-proposal-offer-send]`/`[data-match-schedule-link]` are absent, offer link and own search-mandate link remain, other-agent card keeps `.agent-card`; active `mandate.html?id=…` fixture keeps `Confirmer la visite`, countdown, `Ouvrir et transmettre` and the scheduling CTA unchanged.
- `AC7 - the search side and other listing sections are unchanged` — existing search outcomes and #731 stayed-card assertions stay green; ended listing page has no `[data-listing-section]`, no `[data-listing-stats]`, no image/ownership section added.
- `AC8 - the listing proposal history is French, formatted and labelled` — rendered dates use the tenant format (`Refusé le 26 oct. 2026`), every status badge has its text, headings are `h2`/`h3`, links have accessible names, and no hard-coded currency/date pattern appears.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateControllerTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — old closed-listing/no-section, outcomes, rows and CTA assertions fail against the new rule.

- [ ] **Step 2: Implement the controller and templates.**

In `MandateController`:
- `listingId(mandate)`: return null unless `mandateType == LISTING && approvedAt != null`; then `findIdByMandate` as today (no status list check).
- `received` read: keep `APPROVED`/`UNDER_OFFER`/`CLOSED`, and add `CANCELLED` when `approvedAt != null`; `listingOffers = ReceivedOfferViews.byMatch(..., mayAct = !readOnly && mandate.agentId != null && mandate.agentId == agent.id)` with `readOnly = mandate.status in setOf(CLOSED, CANCELLED)`.
- `listingClients(agent, listing, offers, coBrokerage, statuses, readOnly)`: drop the `PUBLISHED` early return; call `dealCandidates.clients(listing.id, statuses, agentId)`; pass `readOnly` to `ListingViews.clients`; use widened `ListingViews.PROPOSAL_ROWS` for `otherAgents`.
- In `render`, compute `statuses = if (readOnly) listOf(ACCEPTED, REJECTED) else MatchRules.SENT`, pass to `listingClients`; pass `clients?.proposals`; keep `listingStats` only when the listing is `PUBLISHED` as today (`if (listing?.status == ListingStatus.PUBLISHED) clients?.let { ListingStatsView(...) }?.takeIf { it.label != null } else null`); keep `mandateListing`, images, ownership gated by `MandateRules.listed(mandate)`.
- Update the class/method KDocs to the approved section rules.

In `templates/fragments/visit-detail.html`: add `readOnly` parameter; render the countdown only when `v.expiresIn != null and !readOnly`; render *Confirmer la visite* only when `v != null and v.status.name() == 'REQUESTED' and !readOnly`; render *Planifier une visite* only when `v == null and !readOnly`; keep the title link and tag always. Update both call sites in `mandate.html`: listing section passes `${p.readOnly}`, search card passes `${false}`.

In `templates/mandate.html` listing section:
- remove the outcomes paragraph;
- render the visit fragment with `${p.readOnly}`;
- set the offer CTA URL only when `!p.readOnly and row.offer?.transmittable` (the controller also builds `mayAct = false` on ended);
- render the empty sentence when `#lists.isEmpty(p.rows)` with `p.readOnly ? 'Ce mandat s\'est terminé sans proposition acceptée ou refusée.' : 'Aucun client pour l\'instant : ce bien apparaîtra dans le Suivi des correspondances des clients dont la recherche correspond.'` (use Thymeleaf-safe literal expression / two `th:if` paragraphs as needed);
- update template comments to describe active cards, *Terminés*, ended read-only history and removed outcomes line; leave the search section untouched.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateControllerTest,MandateTemplateTest,ListingViewsTest,MatchRulesTest,MandateVisitControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 3: Run page-script tests and the full partner-central verification.**

Run: `mvn -pl modules/ndopify-partner-central -am verify`
Expected: PASS — ktlint, all unit/template tests, page-script tests and the coverage gate.

- [ ] **Step 4: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-detail.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): show a listing mandate's proposal history after approval" -m "Refs #738"
```

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so no runner runs on TEST: the browser checks are `manual` with that reason, and the logic pinned by the repository's tests is `covered`. Run the manual checks on TEST after deployment, signed in as the listing's agent, with the approved v2 prototype open for comparison; use synthetic data covering an active listing mandate, a closed one, a cancelled mandate with a cancelled listing (the #35 / listing #14 shape), an approved pre-publication listing, and a mandate cancelled before approval.

```yaml
- ac: AC1
  type: covered
  title: The listing proposal-history read returns every requested proposal status regardless of mandate and listing status
  note: SearchListingProposalHistoryEndpointTest runs through GET /v1/matches against MySQL and pins every search-mandate and listing status, status filters, ordering and pagination; no TEST configuration changes the query.

- ac: AC2
  type: covered
  title: mandate-id-only reads and listing read access stay unchanged
  note: SearchListingProposalHistoryEndpointTest and SearchMatchEndpointTest pin live-only mandate reads, the 100-match contract, tenant isolation and the 400/401/403/404 refusal codes; no TEST configuration changes them.

- ac: AC3
  type: manual
  title: An approved listing mandate shows its proposal history whatever the later mandate and listing status
  expect:
    - An APPROVED, UNDER_OFFER, CLOSED or CANCELLED LISTING mandate with a listing shows Suivi des correspondances on its page, whatever the listing status (published, draft, rented, sold, cancelled, expired), including a cancelled mandate with a cancelled listing.
    - An approved pre-publication draft listing shows the section with the existing active empty sentence; a mandate with no listing yet or cancelled before approval shows no section.
    - A failed matches/mandates read leaves the section out; a failed visits or offers read keeps the cards and shows the existing warning, never an empty list.
  note: no runner on — the profile configures no qa.ui; needs a signed-in agent with LISTING mandates in each mandate and listing status plus a browser.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC4
  type: manual
  title: An active listing mandate shows every sent proposal as a card with refused and expired in Terminés
  expect:
    - On an APPROVED or UNDER_OFFER listing mandate, PROPOSED (En attente), ACCEPTED (Intéressé), REJECTED (Refusé, neutral) and EXPIRED (Expirée, warning) proposals each have a card; the outcomes line is gone.
    - REJECTED and EXPIRED cards sit in a final Terminés group after the live groups, newest answer first; a refused card reads Refusé le <date> (else Envoyé le <date>) and an expired one Envoyé le <date>, sans réponse.
    - Other agents' clients keep their agent card for every shown sent status, stay unlinked and are named only by a received offer's buyer or Client d'un autre agent.
  note: no runner on — the profile configures no qa.ui; needs a listing mandate with all four sent proposal statuses and a browser.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC5
  type: manual
  title: An ended listing mandate shows only answered proposals as history with history-neutral empty copy
  expect:
    - A CLOSED or CANCELLED listing mandate shows only ACCEPTED and REJECTED cards; PROPOSED and EXPIRED are omitted and not counted anywhere in the section (no outcomes line).
    - A cancelled mandate's cards still show their offer box; a closed mandate keeps its existing Offres reçues list unchanged.
    - With no accepted or refused proposal the section reads « Ce mandat s'est terminé sans proposition acceptée ou refusée. »; an approved pre-publication listing keeps the active empty sentence until a proposal is sent.
  note: no runner on — the profile configures no qa.ui; needs a closed and a cancelled listing mandate with ended histories, including one with no answered proposal.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC6
  type: manual
  title: Ended mandates are consult-only, active mandates keep their actions, and links remain
  expect:
    - On a CLOSED or CANCELLED listing mandate no Confirmer la visite, no visit countdown, no Ouvrir et transmettre and no scheduling CTA appears on any card.
    - The visit title link, the offer link and the agent's own search-mandate link (for own clients) remain; on an APPROVED or UNDER_OFFER mandate a requested visit still confirms, a WITH_AGENT offer still opens and transmits, and the scheduling CTA is unchanged.
  note: no runner on — the profile configures no qa.ui; needs ended and active listing mandates carrying a requested visit and a WITH_AGENT offer.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC7
  type: covered
  title: Other mandate sections, callers and read contracts stay unchanged
  note: MandateControllerTest and MandateTemplateTest pin the search-side section and outcomes line, no ended-mandate L'annonce/activity line and section gating; MandateVisitControllerTest and existing offer/search tests stay green.

- ac: AC8
  type: manual
  title: The listing proposal history stays mobile, keyboard-accessible, contrasted and French-formatted
  expect:
    - At 390, 768 and 1440 px there is no horizontal scroll; headings and cards follow document order; links and badges are keyboard reachable with visible focus.
    - Status badges carry their word and not colour alone; all dates and amounts use the tenant format and currency; the UI copy is French with no hard-coded date pattern or currency symbol.
  note: no runner on — the profile configures no qa.ui; needs the listing proposal history in active and read-only states in a browser at three viewports.
  prototype: docs/prototype/partner-central/v2/mandate.html
```
