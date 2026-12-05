# The mandate stats count its offers — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #534 · **Epic:** #513 (PRD-001) · **Blocked by:** #516 (open)

**Goal:** The activity line of a search mandate counts every offer of the mandate, and the activity line of a
published listing counts the offers its listing mandate has received, on the *Mes mandats* cards, the mandate page
and the listing page.

**Architecture:** `MandateStats` and `ListingStats` (ndopify-dto) each gain `offers: Int = 0`. ndopify-server's
`MandateStatsService` and `ListingStatsService` fill it with one grouped count each from `OfferRepository`. Partner
Central's `SearchStatsView` and `ListingStatsView` add an offer segment last; the mandate page's search line takes
the count from the *Offres* thread it already reads, so no extra call.

**Tech Stack:** Kotlin, Spring Boot, Spring Data JPA (JPQL projections), Thymeleaf, JUnit 5 + `kotlin.test` +
mockito-kotlin, MockMvc; MySQL for the server's endpoint tests.

**Spec:** the story body of #534 (decisions, acceptance criteria, assumptions, *Prototype approved*), and the
approved prototype `docs/prd/001-offer-process/prototype/` — `mandate-search.html` (`stats`, `stats-one`,
`stats-zero`, `stats-unavailable`, `stats-offers-only`), `mandate-listing.html` (`stats`, `stats-one`, `stats-zero`,
`stats-unavailable`), `mandates.html` (`cards`, `stats-unavailable`), and that folder's `README.md` *story #534*
section.

**Prerequisite — #516.** The listing side counts the offers B has *received*: the set #516's *Offres reçues* thread
lists. That set doesn't exist until #516 merges (no offer reaches B before it). Before Task 3, read #516's merged
server code for the repository method or predicate that lists a listing mandate's received offers. Task 3 counts
exactly that set with the same condition (the same status set constant, or the same timestamp/field condition),
never a second definition. If #516 merged without one identifiable predicate, stop and ask; do not invent one.

## Global Constraints

- **API-3, API-5, DRY-4:** additive DTO fields with defaults (`offers: Int = 0`); `ndopify-dto` is released, then
  `<ndopify-dto.version>` is bumped in the root `pom.xml` before the server and Partner Central build against it
  (see *Versioning and Release* in `modules/ndopify-dto/CLAUDE.md`). Deploy order: DTO release → server → Partner
  Central.
- **DRY-1:** one definition per count. Search side: every offer of the mandate, the same set as
  `OfferRepository.countByMandateId` (no status filter). Listing side: #516's received set (see *Prerequisite*).
  The French segment words live once in each view class.
- **SOC-2, SOC-4, KISS-5:** follow the existing stats pattern — grouped JPQL count with an interface projection,
  `associate` in the service, zeros for ids without rows.
- **TEN-1, TEN-2:** counts go through `OfferEntity` (`@TenantId`), never a native query or a hand-written tenant
  predicate; the stats endpoints' access checks are unchanged (no new access, AUTH-2).
- **TDD-1, TDD-2, TDD-3:** failing test first; endpoint tests through `TestRestTemplate`; `kotlin.test` assertions.
- **YAGNI-1, YAGNI-2:** no per-state breakdown, no offer count on ndopify-web, e-signature or e-mails; no empty
  "for later" status set.
- **WEB-1, DS-1, DS-5:** the approved prototype is ported as-is: server-rendered segments, existing classes and
  tokens; the only CSS change is `.search-stats` wrapping instead of `white-space: nowrap` + ellipsis.
- **A11Y-8:** at 320 px the line wraps between segments only (each segment uses no-break spaces), no horizontal
  scroll.
- **DOC-2, DOC-3:** KDoc of `MandateStats`, `ListingStats`, both services and both views states what `offers` counts;
  the template header comments (`mandate.html`, `index.html`, `fragments/mandate-card.html`, `listing.html`) are
  updated in the same PR.

**Copy (exact, French):** search segment « 1 offre » / « N offres »; listing segment « 1 offre » / « N offres » (no
« reçues » — the user's call at prototype approval); zero → no segment; never « 0 offre ». Segments are joined by
« · » and come last: « 12 biens · 1 intéressé · 3 visites · 2 offres »,
« 2 personnes intéressées · 3 visites · 3 offres ». Within a segment the number and the word are separated by a
no-break space (U+00A0), as the prototype's `&nbsp;`.

## Review Focus

1. **The listing count leaks A's side.** An offer that is a draft, awaiting the buyer, buyer-signed but not handed
   over, refused by the buyer, or withdrawn before the handoff must not count for B. Pinned by Task 3's
   `an offer still on the buyer's side is not counted`.
2. **The mandate page shows « 0 offre » or drops the line when the offers read fails.** The line keeps its other
   segments and the `shown` rule ignores the missing count. Pinned by Task 4's
   `the offers can't be read: no offer segment`.
3. **An offers-only search line disappears.** A mandate whose pool and visits are zero but has an offer still shows
   « 1 offre » (prototype `stats-offers-only`). Pinned by Task 4's `an offer alone shows the line`.
4. **Another tenant's offers are counted.** Pinned by Task 2's and Task 3's `another tenant's offers are not counted`.
5. **The narrow phone cuts the offer figure.** The `.search-stats` rule wraps; checked in Task 5's manual 320 px
   check and the template test that the segment text renders with no-break spaces.

---

### Task 1: DTO — `offers` on both stats (release gate)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/MandateStats.kt`
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/listing/dto/ListingStats.kt`
- Modify: `modules/ndopify-dto/pom.xml` (version), root `pom.xml` (`<ndopify-dto.version>` after the release)

**Interfaces:**
- Produces: `MandateStats.offers: Int = 0` — every offer of the search mandate, any state;
  `ListingStats.offers: Int = 0` — the offers the listing's mandate has received (#516's set).

- [ ] **Step 1:** Add the two fields last, with KDoc on each saying what it counts.
- [ ] **Step 2:** `cd modules/ndopify-dto && mvn install` — BUILD SUCCESS (the module has no tests).
- [ ] **Step 3:** Commit, release `ndopify-dto` through its flow (`ndopify-dto-main.yml`, tag
  `ndopify-dto-<version>`), then bump `<ndopify-dto.version>` in the root `pom.xml` in its own commit. Tasks 2–5
  build against the released version.

### Task 2: Server — the search mandate's offers in `MandateStats`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateStatsService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateStatsEndpointTest.kt`
  (+ its SQL fixture under `src/test/resources/db/test/`, following the test's existing fixture)

**Interfaces:**
- Consumes: Task 1's `MandateStats.offers`.
- Produces: `OfferRepository.countByMandateIds(mandateIds: Collection<Long>): List<MandateOfferCount>`, with
  `interface MandateOfferCount { val mandateId: Long; val total: Long }` declared in `OfferRepository.kt`, JPQL
  `SELECT o.mandate.id AS mandateId, COUNT(o) AS total FROM OfferEntity o WHERE o.mandate.id IN :mandateIds GROUP BY o.mandate.id`.

- [ ] **Step 1: Failing tests** in `MandateStatsEndpointTest` (fixture: one search mandate with 3 offers — a `DRAFT`
  and, as far as the enum on main has them, the other states, e.g. `WITHDRAWN`, `BUYER_REFUSED`; one with none; one
  offer of another tenant on a mandate id in the request):
  - `counts every offer whatever its state` — `assertEquals(3, stats.first { it.mandateId == M1 }.offers)`.
  - `a mandate without offer counts zero` — `assertEquals(0, ….offers)`.
  - `another tenant's offers are not counted` — the other tenant's offer is not in any row's `offers`.
- [ ] **Step 2:** `cd modules/ndopify-server && mvn test -Dtest=MandateStatsEndpointTest` — the new tests FAIL
  (`offers` is 0).
- [ ] **Step 3:** Add `countByMandateIds` and the projection; in `MandateStatsService.search`, inject
  `OfferRepository`, `associate` the rows and set `offers = offers[id]?.toInt() ?: 0`. Update the KDoc ("zeros when
  the mandate has no match, visit nor offer").
- [ ] **Step 4:** Same command — PASS, and the existing tests of the class still pass.
- [ ] **Step 5:** Commit `feat(server): the mandate stats count its offers`.

### Task 3: Server — the listing's received offers in `ListingStats`

**Files:**
- Modify: `OfferRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingStatsService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingStatsEndpointTest.kt`
  (+ its SQL fixture)

**Interfaces:**
- Consumes: Task 1's `ListingStats.offers`; #516's received-offer condition (see *Prerequisite*).
- Produces: `OfferRepository.countReceivedByListingIds(listingIds: Collection<Long>): List<ListingOfferCount>`, with
  `interface ListingOfferCount { val listingId: Long; val total: Long }`, grouped by `o.listing.id` and filtered by
  #516's condition — passed in as the same constant (`… AND o.status IN :statuses`, called with #516's set) if the
  condition is a status set.

- [ ] **Step 1: Failing tests** in `ListingStatsEndpointTest` (fixture on one published listing: 2 offers in #516's
  received states, plus one each in `DRAFT`, `AWAITING_BUYER`, `BUYER_SIGNED`, `BUYER_REFUSED` and a withdrawn
  one that never reached B; another tenant's received offer):
  - `counts the offers the listing received` — `assertEquals(2, ….offers)`.
  - `an offer still on the buyer's side is not counted` — the five A-side offers above leave the count at 2.
  - `a listing without received offer counts zero`.
  - `another tenant's offers are not counted`.
- [ ] **Step 2:** `mvn test -Dtest=ListingStatsEndpointTest` — FAIL.
- [ ] **Step 3:** Add the query and fill `offers` in `ListingStatsService.search` as in Task 2; KDoc names #516's set.
- [ ] **Step 4:** Same command — PASS.
- [ ] **Step 5:** Commit `feat(server): the listing stats count its received offers`.

### Task 4: Partner Central — the offer segment in both views

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
  (the `SearchStatsView.of(mandate, matches, visitStats)` call, ~line 459)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingStatsView.kt`
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsViewTest.kt`,
  `src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingStatsViewTest.kt`, `MandateCardsTest.kt`, and the
  `MandateController` test that covers the search line

**Interfaces:**
- Consumes: Task 1's fields (through the released DTO).
- Produces: `SearchStatsView(mandateId, properties, interested, visits: Int?, offers: Int?)` — `offers` null when
  unknown; `SearchStatsView.of(mandate: Mandate, stats: MandateStats?)` sets `offers = it.offers`;
  `SearchStatsView.of(mandate: Mandate, matches: List<Match>, visits: VisitStats?, offers: Int?)`, the controller
  passing `offers?.total?.toInt()` from the *Offres* thread read it already makes (null when that read failed);
  `ListingStatsView(interest, visits, offers: Int)`, `of(stats)` setting `offers = it.offers`.

- [ ] **Step 1: Failing tests:**
  - `SearchStatsViewTest`: `ends with the offers` — `SearchStatsView(1, 12, 1, 3, 2).label ==
    "12 biens · 1 intéressé · 3 visites · 2 offres"` (no-break spaces inside segments, see *Copy*);
    `one offer is singular` — `… · 1 offre`; `no offer, no segment`; `the offers can't be read: no offer segment`
    (`offers = null` → label without it, `shown` unchanged); `an offer alone shows the line` —
    `SearchStatsView(1, 0, 0, 0, 1)` → `shown` true, label `"1 offre"`; `of(mandate, stats)` copies `stats.offers`.
  - `ListingStatsViewTest`: `ends with the offers` — label `"2 personnes intéressées · 3 visites · 3 offres"`;
    `one offer is singular`; `no offer, no segment`.
  - `MandateCardsTest`: a search card and a listing card carry the segment from `MandateStats` / `ListingStats`.
  - The mandate page controller test: the search line uses the *Offres* thread's `total`; with the offers read
    failing, the line renders without the segment.
- [ ] **Step 2:** `cd modules/ndopify-partner-central && mvn test -Dtest='SearchStatsViewTest,ListingStatsViewTest,MandateCardsTest'`
  (+ the controller test) — FAIL.
- [ ] **Step 3:** Implement: `shown = properties > 0 || (visits ?: 0) > 0 || (offers ?: 0) > 0`; offer segment
  last via the class's `plural(…, "offre", "offres")`; switch every segment's separator between number and word to
  U+00A0 in both views (the existing tests' expected strings follow). The listing segment reuses the same words.
- [ ] **Step 4:** Same command — PASS.
- [ ] **Step 5:** Commit `feat(npc): the activity lines show the offers`.

### Task 5: Partner Central — port the approved prototype

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css` (`.search-stats`, ~line 614)
- Modify (header comments and sample text only): `src/main/resources/templates/mandate.html`, `index.html`,
  `fragments/mandate-card.html`, `listing.html`
- Modify: the standing prototype `modules/ndopify-partner-central/src/main/html/index.html`, `mandate.html` and
  `assets/css/home.css` (the same line samples and the wrap), from the PRD prototype's `mandates.html`,
  `mandate-search.html` and `mandate-listing.html`. Update only those spots; never delete anything there. The
  `v2/` copy is out of scope.
- Test: the real-Thymeleaf template tests of the mandate page and the home cards (per the module's `CLAUDE.md`)

- [ ] **Step 1: Failing template tests:** the mandate page renders `[data-search-stats]` with text ending
  « 2 offres »; a home listing card renders `[data-listing-stats]` ending « 3 offres »; the stats-unavailable card
  renders no `[data-search-stats]` / `[data-listing-stats]`.
- [ ] **Step 2:** Run them — FAIL until Task 4's views are wired; PASS once they render.
- [ ] **Step 3:** CSS: in `.search-stats`, drop `white-space: nowrap` and the ellipsis on the label span, add
  `flex-wrap: wrap` and `align-items: flex-start`, as the prototype's `app.css` *#534* block. Update the template
  header comments and Thymeleaf sample text to the new labels.
- [ ] **Step 4:** `mvn verify` in the module — BUILD SUCCESS (ktlint, tests, coverage). Manual check: at 320 px the
  search line wraps between segments, no horizontal scroll.
- [ ] **Step 5:** Commit `feat(npc): port the #534 activity-line prototype`.

### Task 6: Pull request

- [ ] **Step 1:** `mvn verify` in `ndopify-server` (MySQL) and `ndopify-partner-central` — BUILD SUCCESS.
- [ ] **Step 2:** The PR description states the deploy order (DTO release, server, Partner Central), the red → green
  sequence per task (TDD-1), and `Refs #534`.
