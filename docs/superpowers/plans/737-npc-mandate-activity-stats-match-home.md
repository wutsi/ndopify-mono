# Match the Home Card's Activity Stats on the Mandate Page and Show Them on Ended Listing Mandates — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #737 · **Epic:** none · **Blocked by:** none

**Goal:** Make the mandate page's two activity lines read the same stats read models as the Espace agent home card — the search line for an APPROVED search includes a stayed match and its ended offer (#43 reads « 1 bien · 1 intéressé · 1 offre »), and the listing line also appears on CLOSED and CANCELLED listing mandates with a listing, whatever the listing's status (#35 / listing #14 reads « 1 intéressé »).

**Architecture:** Partner Central only. `MandateController` replaces its local `searchStats` computation (loaded matches/offers/visits with #731's stayed-match filter) with one `NdMandateClient.stats(listOf(mandate.id))` read mapped by the same `SearchStatsView.of(mandate, stats)` the home card uses. Its `listingStats` becomes one `NdListingClient.stats(listOf(listingId))` read mapped by the same `ListingStatsView.of(stats)` the home card and listing page use, gated for a signed listing mandate with a PUBLISHED listing (`MandateRules.listed`) or an ended listing mandate with a listing (`MandateRules.ENDED`, any listing status); `listingId()` resolves the listing for ended listing mandates, while the proposals section keeps its existing gate (a signed mandate or a `CLOSED` mandate whose listing is `PUBLISHED`; never a `CANCELLED` mandate). Both reads are secondary (`lookup`): a failure leaves only that line out, the zero rule hides all-zero lines, and no markup, CSS, JS, token or component changes — only template comments and the `docs/references/design/components.md` *Activity line* gate wording.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, `MockMvc` with jsoup, Maven.

**Spec:** [story #737](https://github.com/wutsi/ndopify-mono/issues/737) — its enriched body, acceptance criteria AC1–AC7, assumptions and approved prototype mapping are the design artifact. Approved prototype (2026-12-17, on `main`): [mandate.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/mandate.html), [partner-central.js](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/js/partner-central.js), [README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md) (*#737* row and *To review #737*).

## File Structure

- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsView.kt` — one stats-model constructor `of(mandate, stats)` for both the home card and the mandate page; non-null counts; the mandate-page `of(mandate, matches, visits, offers)` overload is removed.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` — `searchStats` from `NdMandateClient.stats` when `MatchRules.matched`; `listingStats` from `NdListingClient.stats`; `listingId()` resolves `MandateRules.ENDED` listing mandates; the proposals section stays as today — a signed mandate or a `CLOSED` mandate with a `PUBLISHED` listing, never a `CANCELLED` mandate; `visitStats` and the stayed-match filter removed; KDoc updated.
- `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` — header and under-the-steps comments only; the `.activity-stats` markup is untouched.
- `docs/references/design/components.md` — *Activity line* *Where* bullet's gate wording includes the mandate page's ended listing mandate gate.
- Tests: `SearchStatsViewTest.kt`, `MandateControllerTest.kt`, `MandateTemplateTest.kt` (all under `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/`).

## Global Constraints

- **Scope:** `ndopify-partner-central` only (`MandateController`, `SearchStatsView`, `mandate.html` comments, `docs/references/design/components.md` wording, the mandate-page tests). No `ndopify-dto`, `ndopify-server`, other modules, home/listing-page code, or offer/listing/mandate lifecycle changes (SOC-4, YAGNI-1, YAGNI-2).
- **One source of figures:** both mandate-page activity lines come from the shared stats read models through `SearchStatsView.of(mandate, MandateStats?)` and `ListingStatsView.of(ListingStats?)` — the same constructors the home card and listing page use. No local recomputation from matches, offers, visits or received offers; remove the mandate-page `SearchStatsView.of(mandate, matches, visits, offers)` overload and its `visits: Int?` / `offers: Int?` nullability (DRY-1, KISS-1, YAGNI-2).
- **Gates and zero rule:** search line only for an `APPROVED` SEARCH mandate (`MatchRules.matched`); listing line only for a LISTING mandate that is `MandateRules.listed` (`APPROVED`/`UNDER_OFFER`) with a `PUBLISHED` listing, or `MandateRules.ENDED` (`CLOSED`/`CANCELLED`) with a listing whatever the listing's status; all-zero stats hide the line with no empty band; no *L'annonce* section, image, co-brokerage or visit read is added to an ended mandate, and its existing sections are unchanged — a `CLOSED` mandate whose listing is still `PUBLISHED` keeps its *Suivi des correspondances* proposals section, a `CANCELLED` mandate renders none (DS-3, DS-4, KISS-5, WEB-5).
- **Secondary reads degrade (OPS-4):** a failed `GET /v1/mandates/stats` or `GET /v1/listings/stats` (`RestClientException`) leaves only the affected line out; the mandate page, its other sections and its other activity line still render; no error alert, no empty band, no fallback figure; use the existing private `lookup(...)` helper (it logs only the failure cause via `LOGGER.warn`, never a response body).
- **Wire, tenancy and access unchanged:** reuse the existing `NdMandateClient.stats` and `NdListingClient.stats` calls; the tenant header, token, and server-side access checks stay as they are; no new mechanism is invented (API-3, BIND-1, AUTH-2, AUTH-3).
- **Approved prototype baseline and web rules (DS-5, WEB-1, WEB-3, WEB-5, DS-1, DS-2):** port the approved look with no markup, CSS, JS, component, variant or token change; every page stays server-rendered without JavaScript; French copy through the existing wording; no hard-coded format or currency.
- **Accessibility (A11Y-1, A11Y-2, A11Y-4, A11Y-8):** keep the existing `.activity-stats` band, `aria-hidden` chart icon, visually-hidden prefixes (*Activité de la recherche :* / *Activité de l'annonce :*), no-break spaces, wrap-between-counts and icon-on-first-line behaviour at 390/768/1440 px.
- **Docs and tests (DOC-2, DOC-3, TDD-1, TDD-2, TDD-3, TDD-7, TDD-8):** KDoc, template comments and the design-reference gate wording change in the same task; every new behaviour starts with a failing test through the controller/template public surface, named after its `AC<n>`, using `kotlin.test` and mockito-kotlin only; fixtures stay synthetic (PRIV-19).
- **Verification:** while editing `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='SearchStatsViewTest,MandateControllerTest,MandateTemplateTest,HomeControllerTest,MandateCardsTest' -Dsurefire.failIfNoSpecifiedTests=false`; before each task commit run the touched tests; final `mvn -pl modules/ndopify-partner-central -am verify` (ktlint + full suite + JaCoCo gate; no MySQL or server needed).

## Review Focus

1. **A mandate-page line still recomputes locally or keeps #731's stayed-match filter.** If `searchStats` still counts loaded matches/offers/visits, or `listingStats` still comes from `listingClients`/`received`/visits, it drifts from the home card again and #43's line disappears. Pinned by Task 1 `AC1`/`AC2` controller and template tests (stats stubbed independently of the local reads) and Task 2 `AC3` tests.
2. **Extending `listingId()` to ended listing mandates leaks sections or reads.** A closed listing mandate whose listing is still `PUBLISHED` keeps its existing *Suivi des correspondances* proposals section (AC6), while neither a closed nor a cancelled listing mandate gains *L'annonce*, images, co-brokerage or visit reads, and a cancelled listing mandate renders no proposals even when its listing is `PUBLISHED`; an ended mandate with no listing, or an active listing mandate with an unpublished listing, must make no `stats` call and show no line. Pinned by Task 2 controller and template tests with `verify(..., never())`, proposals-present on closed + published, and absent-section assertions.
3. **One line's failure or zero figures damages another line or the page.** A failed stats read must omit only that line with no alert or fallback figure; all-zero stats must render no empty band; the other line and every other section still render. Pinned by Task 1/2 `AC4`/`AC5` controller and template tests.
4. **Gates drift or unchanged pages move.** The search line must appear only on `APPROVED` searches, the listing line only on listed mandates with a `PUBLISHED` listing and on ended listing mandates with a listing; the home card, listing page, #731 stayed cards, their offer line/CTA and the match/proposal sections must stay as they are. Pinned by Task 1/2 gate tests plus existing `HomeControllerTest`, `MandateCardsTest`, and the #731 mandate tests.
5. **Dead code or markup drift left behind.** Removing the local `searchStats` path must remove `visitStats`, the `VisitStats` import, the stayed filter and the nullable `visits`/`offers` fields; no template markup, CSS, JS or design token changes beyond the comments and design-reference gate wording. Pinned by `SearchStatsViewTest`, `MandateTemplateTest` band assertions (`AC7`), and compile/ktlint.

---

### Task 1: The mandate page's search activity line reads `GET /v1/mandates/stats`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (header comment and the comment under the steps for the search line)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsViewTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `NdMandateClient.stats(mandateIds: List<Long>): Map<Long, MandateStats>`; `MandateStats(mandateId, properties, interested, upcomingVisits, completedVisits, offers)`; `MatchRules.matched(mandate): Boolean`; `MandateController.lookup(what: String, call: () -> T?): T?`.
- Produces:
  - `data class SearchStatsView(val mandateId: Long, val properties: Int, val interested: Int, val visits: Int, val offers: Int)` with `label: String?`, `shown: Boolean`, `url: String` and `companion object { fun of(mandate: Mandate, stats: MandateStats?): SearchStatsView? }` — the only constructor for DTOs; the mandate-page overload `of(mandate: Mandate, matches: List<Match>, visits: VisitStats?, offers: Int?)` is deleted.
  - `MandateController` adds model attribute `searchStats: SearchStatsView?`: non-null when `MatchRules.matched(mandate)`, `mandateClient.stats(listOf(mandate.id))[mandate.id]` succeeds and `SearchStatsView.of(...)?.shown` is true; null otherwise (not an `APPROVED` SEARCH, failed read, missing row, or all-zero figures). No `mandateClient.stats` call for any other status.

- [ ] **Step 1: Write the failing tests.**

In `SearchStatsViewTest`:
- Update direct constructor calls to non-null counts and delete the two tests that use the removed mandate-page overload or null counts: `mandate page - visits unavailable` and `the offers can't be read - no offer segment`.
- Add `AC1 - an approved search's stayed match and ended offer count` asserting `SearchStatsView.of(mandate, MandateStats(201, properties = 1, interested = 1, upcomingVisits = 0, completedVisits = 0, offers = 1))!!.label == "1\u00A0bien · 1\u00A0intéressé · 1\u00A0offre"` and `shown`.
- Keep the existing wording/zero/singular/plural/offers tests (`label - pool, interest, visits and offers`, `label drops zero segments`, `label - empty`, `shown exactly when the label exists`, `label - no pool but visits`, `stats unavailable`, `label - plural interest`, `label - singular`, `ends with the offers`, `one offer is singular`, `no offer, no segment`, `an offer alone shows the line`, `of mandate and stats copies the offers`).

In `MandateControllerTest`:
- Add a helper or inline stub `doReturn(mapOf(201L to MandateStats(...))).whenever(mandateClient).stats(listOf(201))` per test.
- Replace `AC6 - the search activity line counts live matches and their offers only` (the superseded #731 rule) with:
  - `AC1 - the search activity line shows the home card's figures, stayed match and ended offer included`: mandate `APPROVED`; a stayed `ACCEPTED` match on a `CANCELLED` listing (the existing `AC1 - a closed listing's accepted match stays with its ended offer` fixture shape: `searchOwnByIds` returns cancelled listing, `offerClient.search(201L)` returns an `EXPIRED` offer) and `mandateClient.stats(listOf(201))` returns `mapOf(201L to MandateStats(201, properties = 1, interested = 1, upcomingVisits = 0, completedVisits = 0, offers = 1))`; assert `(model(result)["searchStats"] as SearchStatsView).label == "1\u00A0bien · 1\u00A0intéressé · 1\u00A0offre"` and `verify(mandateClient).stats(listOf(201))`; the existing stayed-card assertions stay covered by the kept #731 test.
  - `AC2 - the search activity line shows the stats model's counts like the home card`: stats `MandateStats(201, properties = 2, interested = 1, upcomingVisits = 2, completedVisits = 1, offers = 2)` → label `"2\u00A0biens · 1\u00A0intéressé · 3\u00A0visites · 2\u00A0offres"`, equal to `SearchStatsView.of(APPROVED, sameStats)!!.label`.
- Update the existing search-stats tests:
  - `approved search - matches`: stub stats `MandateStats(201, properties = 2)` and keep `assertEquals("2\u00A0biens", (model(result)["searchStats"] as SearchStatsView).label)`.
  - `approved search - no match`: stub stats `MandateStats(201)` and assert `assertNull(model(result)["searchStats"])`.
  - `approved search - search stats with visits`: stub stats `MandateStats(201, properties = 2, interested = 1, upcomingVisits = 1, completedVisits = 1)` → label `"2\u00A0biens · 1\u00A0intéressé · 2\u00A0visites"`.
  - `approved search - the search stats count the offers thread`: rename/replace with a stats-model test: stub stats `MandateStats(201, properties = 2, interested = 1, upcomingVisits = 0, completedVisits = 0, offers = 2)` → label `"2\u00A0biens · 1\u00A0intéressé · 2\u00A0offres"`; remove the old offerClient-only fixture.
  - Replace `approved search - the offers can't be read - no offer segment` with `AC5 - a failed search stats read leaves the page and the matches section intact`: stub `doThrow(ResourceAccessException("down")).whenever(mandateClient).stats(any())`; matches still stubbed via `withMatches()`; assert `assertNull(model(result)["searchStats"])`, `mandate(result).id == 201L`, and `assertFalse(section(result).unavailable)`.
  - `approved search - matches unavailable`: with stats returning `MandateStats(201, properties = 2)`, the matches read failing still renders the page and the stats line `"2\u00A0biens"` (the line no longer depends on the matches read).
- Add `AC4 - a non-approved search has no search activity line and asks for no stats`: run the render for a SEARCH mandate in `ASSIGNED`, `PENDING_APPROVAL`, `UNDER_OFFER`, `CLOSED` and `CANCELLED`; for each assert `assertNull(model(result)["searchStats"])` and `verify(mandateClient, never()).stats(any())`.

In `MandateTemplateTest`:
- Update the activity-line tests to stub `mandateClient.stats(listOf(201))`:
  - `matches`: `MandateStats(201, properties = 2)` keeps `assertEquals("2 biens", searchStatsLabel(page))`.
  - `matches - activity line with completed visits`: `MandateStats(201, properties = 2, interested = 1, upcomingVisits = 1, completedVisits = 1)` keeps `assertEquals("2 biens · 1 intéressé · 2 visites", searchStatsLabel(page))` and `assertSearchStatsUnderSteps(page)`.
  - `matches - activity line with offers`: `MandateStats(201, properties = 1, interested = 1, offers = 2)` keeps `"1\u00A0bien · 1\u00A0intéressé · 2\u00A0offres"` and `assertSearchStatsUnderSteps(page)`.
  - `matches - activity line with visits but no pool`: `MandateStats(201, upcomingVisits = 1)` keeps `"1 visite"` and `assertSearchStatsUnderSteps(page)`.
  - `matches - only refused ones`, `matches - empty`, `matches - unavailable`: stub stats `MandateStats(201)` (or failing for the unavailable case) and keep `assertNull(...selectFirst("[data-search-stats]"))`.
- Add `AC1 - an approved search with a stayed match and an ended offer renders the home card's activity line`: use `withStayMatches(listOf(stayedMatch), closed = listOf(closedListing()))` and `offerSummary(matchId = 9001, status = OfferStatus.EXPIRED)`, plus `mandateClient.stats(listOf(201)) = mapOf(201L to MandateStats(201, properties = 1, interested = 1, offers = 1))`; assert `searchStatsLabel(page) == "1\u00A0bien · 1\u00A0intéressé · 1\u00A0offre"`, `assertSearchStatsUnderSteps(page)`, and the stayed card with its offer line is present.
- Add `AC7 - the search activity line keeps the shared band, prefix and no-break counts`: render `APPROVED` with stats `MandateStats(201, properties = 1, interested = 1)`; assert `[data-search-stats]` is a `p.activity-stats`, contains an `svg[aria-hidden=true]`, its visually-hidden prefix is `"Activité de la recherche :"`, and the count text contains `\u00A0`.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='SearchStatsViewTest,MandateControllerTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — `mandateClient.stats` is never called so the AC1/AC2 assertions fail, the non-approved test fails on the unexpected call check direction, and the `SearchStatsView` test changes fail to compile until the overload/nullability change lands.

- [ ] **Step 2: Implement the stats-model search line.**

`SearchStatsView.kt`:
- Change fields `visits: Int?` and `offers: Int?` to `visits: Int` and `offers: Int`; build `label` with `visits.takeIf { it > 0 }` and `offers.takeIf { it > 0 }`; delete the mandate-page `of(mandate, matches, visits, offers)` overload and the now-unused `Match`, `MatchStatus`, `VisitStats` imports.
- Update KDoc: the home card and the mandate page both build the line from the stats read model; `offers` is every offer of the mandate whatever its state; a stayed match and its ended offer are counted; null from `of(mandate, null)` when the read failed.

`MandateController.kt`:
- Remove `import com.wutsi.ndopify.npc.ui.visit.VisitStats` and the `val visitStats = if (tracked) VisitStats.of(visits, now) else null` line.
- Compute `searchStats` once in `render` (outside the `if (tracked)` block):
  ```kotlin
  val searchStats = if (matched) {
      lookup("stats of mandate ${mandate.id}") { mandateClient.stats(listOf(mandate.id))[mandate.id] }
          ?.let { SearchStatsView.of(mandate, it) }
          ?.takeIf { it.shown }
  } else {
      null
  }
  ```
  Remove `var searchStats: SearchStatsView? = null` and the old `stayed`/`SearchStatsView.of(mandate, list.filter..., visitStats, offers...)` block inside `if (tracked)`; keep `model.addAttribute("searchStats", searchStats)`.
- Replace `it.stats ?: visitStats` in the interim `listingStats` expression with `it.stats` so the file compiles; Task 2 replaces that expression with the stats-model read.
- Update the class KDoc: the search line comes from the mandate stats read model (same as the home card), counts a stayed match and its ended offer, and is null when the read fails or all counts are zero; the `VisitStats` mention is removed.

`templates/mandate.html`:
- In the header comment, update `"searchStats"` to say it is the signed APPROVED search's one-line activity from the mandate stats read model (its pool, the client's interest, its visits and its offers, a stayed match and its ended offer included), null for any other mandate, when the stats can't be read or when all counts are zero. Also update the under-the-steps comment so the search line keeps its `APPROVED` gate and matches the home card's figures.

- [ ] **Step 3: Run the tests and confirm they pass.**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='SearchStatsViewTest,MandateControllerTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 4: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsViewTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): read the mandate page search activity from the stats model" -m "Refs #737"
```

---

### Task 2: The mandate page's listing activity line reads `GET /v1/listings/stats` and shows on ended listing mandates

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (header comment and the comment under the steps for the listing line)
- Modify: `docs/references/design/components.md` (*Activity line* → *Where* bullet)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `NdListingClient.findIdByMandate(mandateId: Long, agentId: Long): Long?`; `NdListingClient.stats(listingIds: List<Long>): Map<Long, ListingStats>`; `ListingStats(listingId, interested, upcomingVisits, completedVisits, offers)`; `ListingStatsView.of(stats: ListingStats?): ListingStatsView?` (existing); `MandateRules.listed(mandate)`, `MandateRules.ENDED`, `ListingStatus.PUBLISHED`.
- Produces:
  - `MandateController.listingId(mandate: Mandate): Long?` resolves a LISTING mandate's listing id when `MandateRules.listed(mandate)` (`APPROVED`/`UNDER_OFFER`) or `mandate.status in MandateRules.ENDED` (`CLOSED`/`CANCELLED`), as today via `listingClient.findIdByMandate(mandate.id, agentId)`; null for a SEARCH mandate, `ASSIGNED`/`PENDING_APPROVAL`, missing agent or no listing.
  - `MandateController` model attribute `listingStats: ListingStatsView?`: non-null only when a LISTING mandate has a resolved listing id and either `MandateRules.listed(mandate)` with `listing?.status == ListingStatus.PUBLISHED`, or `mandate.status in MandateRules.ENDED` (whatever the listing's status or whether the full listing read succeeds); built from `listingClient.stats(listOf(listingId))[listingId]` through `ListingStatsView.of(it)`, kept only when `label != null`; null when the stats read fails, the row is missing or all figures are zero.
  - `listingClients(...)` (and the *Suivi des correspondances* proposals section) keeps its current gate: built only when the mandate is `MandateRules.listed` or `CLOSED`, the listing resolves and is `PUBLISHED`; a `CANCELLED` listing mandate makes no proposals read even if its listing is `PUBLISHED`.

- [ ] **Step 1: Write the failing tests.**

In `MandateControllerTest`:
- Add `AC3 - a cancelled listing mandate shows its listing's activity line`: mandate `APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CANCELLED)`; stub `listingClient.findIdByMandate(201, APPROVED.agentId!!) = 501L`, `listingClient.get(501)` returns a `ListingStatus.CANCELLED` listing, and `listingClient.stats(listOf(501L))` returns `mapOf(501L to ListingStats(501, interested = 1))`; assert `(model(result)["listingStats"] as ListingStatsView).label == "1\u00A0intéressé"`, `assertNull(model(result)["mandateListing"])`, `assertNull(model(result)["listingProposals"])`, `verify(listingClient).stats(listOf(501L))`, `verify(listingClient, never()).images(any())`, `verify(visitClient, never()).searchByListings(any(), any(), any(), any())`, `verify(offerClient, never()).searchByListingMandate(any())`. Also cover a `CANCELLED` listing mandate whose listing is still `PUBLISHED`: its stats line renders and `assertNull(model(result)["listingProposals"])`, with no proposals read (`verify(matchClient, never()).searchByListings(any(), any(), any())`).
- Add `AC3 - a closed listing mandate shows its listing's activity line`: mandate `APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED)`, listing `RENTED`, stats `ListingStats(501, interested = 1, upcomingVisits = 0, completedVisits = 1, offers = 1)` → label `"1\u00A0intéressé · 1\u00A0visite · 1\u00A0offre"`; assert `mandateListing` null and `listingProposals` null. Also a variant where `listingClient.get(501)` throws `ResourceAccessException` still shows the line from the stats read (the id suffices for an ended mandate).
- Add `AC6 - a closed listing mandate whose listing is still published keeps its proposals`: stub a `CLOSED` listing mandate (reusing `publishedListing()`'s listing `PUBLISHED`, proposals, mandates and customers fixtures) and `listingClient.stats(listOf(501L))` = `mapOf(501L to ListingStats(501, interested = 1))`; assert `assertNotNull(model(result)["listingProposals"] as ProposalsView?)` with its rows, `(model(result)["listingStats"] as ListingStatsView).label == "1\u00A0intéressé"`, `assertNull(model(result)["mandateListing"])`, and `verify(listingClient, never()).images(any())`.
- Add `AC4 - an ended listing mandate with no listing or all-zero stats shows no line`: (a) `findIdByMandate` returns null → `assertNull(model(result)["listingStats"])` and `verify(listingClient, never()).stats(any())`; (b) listing found, `listingClient.stats(listOf(501L))` returns `mapOf(501L to ListingStats(501))` → `assertNull(model(result)["listingStats"])`.
- Add `AC5 - a failed listing stats read leaves the page and its sections intact` (published listing): `publishedListing()` with `doThrow(ResourceAccessException("down")).whenever(listingClient).stats(any())`; assert `assertNull(model(result)["listingStats"])`, the page view is `mandate`, `assertNotNull(model(result)["listingProposals"])`, and `assertNotNull((model(result)["mandateListing"] as MandateListingView).card)`. Also an ended cancelled listing mandate with `listingClient.stats` throwing → `listingStats` null, page renders.
- Update `publishedListing()` to stub `listingClient.stats(listOf(501L))` with a default `ListingStats(501, interested = 2, upcomingVisits = 0, completedVisits = 2, offers = 0)`; then:
  - `approved landlord - published listing - clients interested` keeps `"2\u00A0intéressés · 2\u00A0visites"` from the stats stub (still asserts proposals, visit read and `currentAgent` called once).
  - `approved landlord - published listing - nothing to count - no activity line`: stub `listingClient.stats(listOf(501L))` returning `mapOf(501L to ListingStats(501))` → `assertNull(model(result)["listingStats"])`.
  - `approved landlord - published listing - the activity line counts the received offers`: stub `listingClient.stats(listOf(501L))` returning `mapOf(501L to ListingStats(501, interested = 2, upcomingVisits = 0, completedVisits = 2, offers = 2))` and assert `"2\u00A0intéressés · 2\u00A0visites · 2\u00A0offres"`; the line now comes from `listingClient.stats`, not the received-offers list.
  - Replace `approved landlord - published listing - visits unavailable, interest still shown`: stub stats `ListingStats(501, interested = 2)` while `visitClient.searchByListings` throws → the listing line still reads `"2\u00A0intéressés"` (the stats read is independent of the proposals visits read).
  - `approved landlord - published listing - interest unavailable`: with `matchClient.searchByListings` throwing and stats stubbed `ListingStats(501, interested = 2)`, assert `listingProposals` null and `listingStats` label `"2\u00A0intéressés"` (the line no longer depends on the proposals read).
  - `approved landlord - draft listing - no interest search`: additionally `verify(listingClient, never()).stats(any())`.

In `MandateTemplateTest`:
- Update the `publishedListing()` helper to stub `listingClient.stats(listOf(501L))` with `ListingStats(501, interested = 2, upcomingVisits = 1, completedVisits = 1)` so `approved - landlord with listing published - activity` keeps its `"2 intéressés · 2 visites"` label; `AC11` keeps its `assertNotNull([data-listing-stats])`; `approved - landlord with listing not published - no activity line` still finds no `[data-listing-stats]` and add `verify(listingClient, never()).stats(any())`.
- Add `AC3 - cancelled and closed listing mandates render the listing activity line`: (a) `CANCELLED` listing mandate, listing `CANCELLED`, stats `ListingStats(501, interested = 1)` → `[data-listing-stats]` is a `p.activity-stats` with `"1 intéressé"`, sits directly after the steps summary (`assertTrue(page.selectFirst("[data-step-summary]")!!.nextElementSibling() === stats)`), and the page has no `[data-listing-section]` and no `[data-listing-proposals]`; also a `CANCELLED` listing mandate whose listing is still `PUBLISHED` shows the line and still no `[data-listing-proposals]`; (b) `CLOSED` listing mandate, listing `RENTED`, stats `ListingStats(501, interested = 1, completedVisits = 1, offers = 1)` → `"1 intéressé · 1 visite · 1 offre"`.
- Add `AC4 - no line on an unpublished active listing, an ended mandate without a listing or all-zero stats` template assertions (each renders no `[data-listing-stats]`).
- Add `AC5 - a failed listing stats read leaves the mandate page intact` template test (published listing, `listingClient.stats` throws): no `[data-listing-stats]`, `[data-listing-section]` and `[data-listing-proposals]` still present, no alert.
- Add `AC6 - stayed cards and the other mandate sections are unchanged`: (a) an `APPROVED` search with `withStayMatches(listOf(liveMatch, stayedMatch), published = ..., closed = listOf(closedListing()))` and an `EXPIRED` offer keeps its *Terminés* stayed card, offer line and *Faire une offre* CTA; (b) an `APPROVED` listing mandate with a `PUBLISHED` listing still renders its *Suivi des correspondances* proposals rows and *L'annonce* card beside its stats line; (c) a `CLOSED` listing mandate whose listing is still `PUBLISHED` keeps its *Suivi des correspondances* proposals rows beside its stats line and has no `[data-listing-section]` or listing image.
- Add `AC7 - the listing activity line keeps the shared band, prefix and no-break counts` on a cancelled listing mandate: `p.activity-stats`, `svg[aria-hidden=true]`, visually-hidden prefix `"Activité de l'annonce :"`, no-break space inside `"1\u00A0intéressé"`.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateControllerTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — `listingStats` still ignores `listingClient.stats` and is null/derived locally; the cancelled/closed assertions and the `stats` verifications fail.

- [ ] **Step 2: Implement the stats-model listing line and gates.**

`MandateController.kt`:
- In `render`, replace the `clients`/`listingStats` derivation:
  ```kotlin
  val proposalsShown = MandateRules.listed(mandate) || mandate.status == MandateStatus.CLOSED
  val clients = if (proposalsShown) {
      listing?.let { listingClients(agent, it, listingOffers, coBrokerage) }
  } else {
      null
  }
  val statsListingId = listingId?.takeIf {
      (MandateRules.listed(mandate) && listing?.status == ListingStatus.PUBLISHED) ||
          mandate.status in MandateRules.ENDED
  }
  val listingStats = statsListingId?.let { id ->
      lookup("stats of listing $id") { listingClient.stats(listOf(id))[id] }
          ?.let { ListingStatsView.of(it) }
          ?.takeIf { it.label != null }
  }
  ```
  The proposal gate keeps its pre-change behaviour: `listingClients` still returns null unless `listing.status == ListingStatus.PUBLISHED`, so a `CLOSED` mandate with a still-`PUBLISHED` listing keeps its *Suivi des correspondances* (AC6) and a `CANCELLED` mandate gets none even when its listing is `PUBLISHED` (AC3). Remove the old `ListingStatsView(MatchRules.interest(it.interested), it.stats, received?.size ?: 0)` and any leftover `visitStats`/`MatchRules.interest` use for that line (keep `MatchRules` import if still used elsewhere in the controller for matches).
- In `listingId(mandate)`, change the status gate to resolve a LISTING mandate when `MandateRules.listed(mandate) || mandate.status in MandateRules.ENDED` (the rest of the method, including `mandate.mandateType != MandateType.LISTING` and the `agentId` check, stays); update its KDoc: the id of a signed or ended (`CLOSED`/`CANCELLED`) landlord mandate's listing, whatever the listing's status, null before creation, when unreadable or for another status/type.
- Update the class KDoc: the listing line comes from the listing stats read model (same as the home card and listing page) for a published listing of a signed mandate and for any listing of a `CLOSED`/`CANCELLED` listing mandate, whatever the listing's status; null when the stats read fails or all counts are zero; the `listingClients` proposals section stays for a published listing of a signed (`MandateRules.listed`) mandate or a `CLOSED` one, never a `CANCELLED` one; update the `listingClients` KDoc if it mentions the old stats derivation.

`templates/mandate.html`:
- Header comment: `"listingStats"` is the listing's activity line from the listing stats read model, shown under the steps for a signed listing mandate's PUBLISHED listing and for a CLOSED / CANCELLED listing mandate with a listing whatever its status, null when it can't be had or has nothing to count; update the under-the-steps comment so the listing line's gates match (published listing, Sous offre included, or ended listing mandate with a listing).

`docs/references/design/components.md` (*Activity line* → *Where*):
- Update the final bullet to read:
  `- **Where:** Mes mandats' cards (search, linked; listing), the mandate page under the steps (search and listing) and the listing page; each keeps its own gate: a search's \`APPROVED\` (on its card and the mandate page), a listing's \`PUBLISHED\` state on its card and the listing page, and on the mandate page its \`PUBLISHED\` listing or a \`CLOSED\` / \`CANCELLED\` listing mandate with a listing (whatever the listing's status).`

- [ ] **Step 3: Run the touched tests and the full verification.**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='SearchStatsViewTest,MandateControllerTest,MandateTemplateTest,HomeControllerTest,MandateCardsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.
Run: `mvn -pl modules/ndopify-partner-central -am verify`
Expected: PASS — ktlint clean, full suite green, JaCoCo gate met.

- [ ] **Step 4: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  docs/references/design/components.md \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): show listing activity on ended listing mandates from the stats model" -m "Refs #737"
```

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so the observable UI checks are `manual`, with the reason no runner checks them; the gates, zero rule, failed-read degradation and regression are `covered` by the repository's tests. Run the manual scripts on TEST after the deployment, with the approved prototype open for comparison, at 390, 768 and 1440 px.

```yaml
- ac: AC1
  type: manual
  title: An approved search's mandate page shows the home card's figures, stayed match and ended offer included
  expect:
    - Opening an APPROVED search mandate whose only match is a stayed ACCEPTED match on a cancelled listing and whose only offer ended (the #43 case) shows the search activity line under the steps reading "1 bien · 1 intéressé · 1 offre", identical to the Espace agent home card for the same mandate.
    - The stayed card and its ended offer line still render in the mandate's *Terminés* group; no error alert and no empty activity band appear.
  note: no runner on — the profile configures no qa.ui; needs a TEST search mandate in that state and a browser comparison with the home card.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC2
  type: manual
  title: The search activity line matches the home card for every count
  expect:
    - On any APPROVED search mandate, the mandate page's search line shows the same counts (biens, intéressés, visites, offres) in the same wording and order as the mandate's home card; zero counts are omitted; a mandate whose figures are all zero shows no line and no empty band.
  note: no runner on — the profile configures no qa.ui; needs TEST search mandates with varied counts and a browser comparison with the home card.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC3
  type: manual
  title: A cancelled or closed listing mandate shows its listing's activity line
  expect:
    - Opening a CANCELLED or CLOSED listing mandate that has a listing (for example a cancelled listing with one interested client) shows the listing activity line under the steps with the listing's figures (e.g. "1 intéressé"), with zero counts omitted; a mandate without a listing or with all counts zero shows no line.
    - No *L'annonce* section, proposal card, listing image, action or link is added to the ended mandate page.
  note: no runner on — the profile configures no qa.ui; needs TEST cancelled and closed listing mandates with and without a listing, and a browser.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC4
  type: covered
  title: The activity lines' gates and zero rule are preserved
  note: the gates (APPROVED search; published listing for an active listing mandate; any listing for an ended listing mandate; no line without a listing or with all counts zero) are partner-central controller/view logic proven by the AC4 controller and template tests; TEST data or configuration does not change them.

- ac: AC5
  type: covered
  title: A failed stats read leaves the page and its other sections intact
  note: the secondary-read failure handling (a RestClientException leaves only the affected line out, the page and its other sections still render) is controller logic proven by the AC5 controller and template tests with mocked HTTP failures; a deployed environment does not change it.

- ac: AC6
  type: covered
  title: Home cards, stayed cards and the other mandate sections are unchanged
  note: regression of unchanged home, listing-page and #731 stayed-card views is proven by the existing HomeControllerTest, MandateCardsTest and #731 mandate tests plus the AC6 controller and template tests added in Task 2; no new deployed behaviour to check.

- ac: AC7
  type: manual
  title: The activity lines stay responsive, accessible and French formatted in the new states
  expect:
    - At 390 px, 768 px and 1440 px the mandate page shows no horizontal scroll; a long activity line wraps only between counts and the chart icon stays on the first line.
    - The line keeps the light-gray band, the aria-hidden chart icon, the visually-hidden prefix "Activité de la recherche :" or "Activité de l'annonce :", no-break spaces inside counts and French wording; no new control or focus stop is added.
  note: no runner on — the profile configures no qa.ui; needs a real browser at 390/768/1440 px with long counts.
  prototype: docs/prototype/partner-central/v2/mandate.html
```
