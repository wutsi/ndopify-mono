# Keep a Closed Listing's Offered Match on the Mandate for 3 Days — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #731 · **Epic:** none · **Blocked by:** none

**Goal:** Keep an `ACCEPTED` search match whose listing left `PUBLISHED` (cancelled or closed) on the mandate's *Suivi des correspondances* for 3 days after its newest ended offer's ending date, rendered in a read-only **Terminés** group with the existing offer line, the approved *Faire une offre* CTA on refused/expired outcomes, and no action assuming the listing is still on the market.

**Architecture:**
- `ndopify-server`: a match-domain port (`ClosedListingOfferGrace`) implemented by the offer domain computes, once, which candidate matches have their newest ended offer within the configured window using #724's `OfferStatuses.endedAt`. `MatchService.search` adds those `ACCEPTED` matches on `CANCELLED`/`SOLD`/`RENTED` listings to its existing `PUBLISHED` matches; the wire contract and ordering are unchanged. The window is `ndopify.match.closed-listing.days` (default 3).
- `ndopify-partner-central`: `MatchOfferViews`/`OfferLabels` carry each newest offer's ending date and refused-or-expired CTA flag; `MatchViews` groups stayed cards in `MatchGroup.ENDED` after the live groups, newest ending first, keeps readable closed listings, degrades an unreadable listing to *Annonce n° &lt;id&gt;*, and disables visit booking/resend/action affordances. `MandateController` resolves own closed listings, public closed listings, and the unreadable fallback, and excludes stayed cards from the activity line. `MandateVisitController` keeps stayed matches out of visit booking. The approved v2 prototype is ported, not redesigned.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, MySQL 8, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, `MockMvc` with jsoup, Maven.

**Spec:** [story #731](https://github.com/wutsi/ndopify-mono/issues/731) — its enriched body, acceptance criteria AC1–AC8, assumptions and approved prototype mapping are the design artifact. Approved prototype (2026-12-17, on `main`): [mandate.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/mandate.html), [partner-central.js](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/js/partner-central.js), [README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md) (*#731* row and *To review #731*).

## File Structure

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/ClosedListingOfferGrace.kt` — the match-domain port: kept match ids for a candidate set.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/ClosedListingOfferGraceService.kt` — the offer-domain implementation using `OfferStatuses.endedAt`, newest offer per match, inclusive window and `ndopify.match.closed-listing.days`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt` — `findByMatchIdIn` (one read for the candidate matches' offers).
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt` — `search` includes the kept closed-listing accepted matches while filtering statuses and applying ordering/pagination in one query.
- `modules/ndopify-server/src/main/resources/application.yml` — `ndopify.match.closed-listing.days: 3`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchGroup.kt` — adds `ENDED("Terminés")` last.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferLabels.kt` — `endedAt(OfferSummary)` mirroring #724's `OfferStatuses.endedAt` and `reofferableOnClosedListing(OfferStatus)` (refused or expired only).
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferCardView.kt` / `MatchOfferViews.kt` — carries `endedAt` and `reofferableOnClosedListing`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRules.kt` — `CLOSED_LISTING` set (`CANCELLED`, `SOLD`, `RENTED`) and `isStayed` helper.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchView.kt` / `MatchViews.kt` — `stayed`/`listingUnreadable`/nullable `listingUrl`, the `ENDED` group and newest-ending sort, readable/unreadable stayed views, omitting *Disponibilité*, disabling visit/resend/actions.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingSummaries.kt` — maps a `GET /v1/listings/{id}` `Listing` to the `ListingSummary` fields the match views read.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` — resolves own closed/public closed/unreadable listings, limits co-brokerage reads to readable listings, excludes stayed matches and offers from `SearchStatsView`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitController.kt` — filters `schedulable` matches to listings the public search returns as `PUBLISHED`.
- `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` — stays card rendering (plain fallback title, no facts/fit on unreadable, offer CTA rules, no actions/schedule/resend), comment blocks.
- Tests: server `ClosedListingOfferGraceServiceTest`, `ClosedListingOfferGraceTest` support none, `SearchClosedListingMatchEndpointTest`, `SearchClosedListingMatchWindowEndpointTest`, fixture `db/test/match/SearchClosedListingMatch.sql`, `MatchServiceTest` constructor update; NPC `OfferLabelsTest`, `MatchOfferViewsTest`, `MatchViewsTest`, `ListingSummariesTest`, `MandateControllerTest`, `MandateTemplateTest`, `MandateVisitControllerTest`.

## Global Constraints

- **Modules and scope:** `modules/ndopify-server` and `modules/ndopify-partner-central` only. No `ndopify-dto`, `ndopify-web`, `ndopify-web-core`, `ndopify-esignature`, `ndopify-cli`, home page, offer/listing lifecycle, or CSS/JS/template redesign (SOC-4, YAGNI-1).
- **Approved prototype is the baseline** (DS-5): read-only **Terminés** group after the live groups, newest ending first; readable closed listing title link, facts score · quartier · prix (no *Disponibilité*) and *Pourquoi ce bien ?*; unreadable listing plain *Annonce n° &lt;id&gt;* with no facts/fit and *un autre agent* footer; existing offer line; *Faire une offre* only for buyer-refused, owner-refused or expired newest offers; no *Planifier une visite*, *Renvoyer le lien*, *Envoyer* or *Écarter*. Reuse existing fragments/components/tokens; no new component, variant, token or CSS (DS-1, DS-2).
- **Server owns the window and ending date** (SOC-1, DRY-1): ending dates come only from `OfferStatuses.endedAt`; the inclusive boundary is `endingDate >= now - N days`, configured by `ndopify.match.closed-listing.days` default 3 (OPS-19); Partner Central mirrors the date only for ordering and CTA badge; no window is recomputed from `modifiedAt` alone.
- **No silent widening of the wire contract** (API-1, API-3, API-5, API-7): `Match`, `SearchMatchRequest`/`SearchMatchResponse`, error codes and check order stay unchanged; `status` filters, ordering (`coBrokerage`, `rankingScore`, `score`, `id`), `limit`/`offset`, `400`/`401`/`403`/`404` stay as today.
- **Newest offer decides** (DRY-2, KISS-1): both the server grace and the card use the match's newest offer (created last, then highest id); an accepted match with no offer or whose newest offer is still open is not kept; another match status never earns the stay.
- **Listings, tenancy, privacy** (AUTH-2, AUTH-3, AUTH-4, TEN-1, TEN-2, TEN-6, PRIV-2, PRIV-13, PRIV-19): match and offer reads stay behind the existing access services and Hibernate `@TenantId`; an unreadable listing (another agent's cancelled listing) degrades to the approved fallback, never an unauthorized listing read; fixtures are synthetic; no new log line carries personal data.
- **Callers preserved** (KISS-5, YAGNI-2): the listing-side *Suivi des correspondances*, `MandateDealCandidates`, and the visit-booking flow keep their existing behaviour; stay cards must not be offered for visit booking; the activity line counts live matches and their offers only.
- **Web baseline and accessibility** (WEB-1, WEB-2, WEB-3, WEB-5, DS-3, DS-4, A11Y-1, A11Y-2, A11Y-4, A11Y-6, A11Y-8): server-rendered without JavaScript, French copy, tenant `TenantFormatter` for dates/amounts, no hard-coded currency/date pattern, status badge carries its word, semantic headings/links, visible focus, no horizontal scroll at 390/768/1440 px; the CTA's destination is the existing new-offer page whose locked *Ce bien n'est plus publié* view is the existing behaviour (DS-4 truth).
- **Docs and tests** (DOC-2, DOC-3, TDD-1, TDD-2, TDD-3, TDD-7, TDD-8): KDoc/template comments describe the changed rules in the same change; every new behaviour starts with a failing test through its public surface, named after its `AC<n>`, using `kotlin.test`, mockito-kotlin and existing fixtures; no new test library.
- **Verification:** during editing `mvn -Pfast -pl modules/<module> -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`; before each task commit run the touched module's tests; final `mvn -pl modules/ndopify-server -am verify` (needs local MySQL and SMTP) and `mvn -pl modules/ndopify-partner-central -am verify`.

## Review Focus

1. **A no-offer, still-open-offer or non-`ACCEPTED` match leaks onto the mandate.** The stay requires `ACCEPTED`, a no-longer-published listing (`CANCELLED`/`SOLD`/`RENTED` or unreadable), and the newest offer ended within the inclusive window; an older ended offer beside a newer open one must not keep the match. Pinned by Task 1 `ClosedListingOfferGraceServiceTest`, Task 2 `SearchClosedListingMatchEndpointTest` (excluded fixture ids), Task 3 `MatchViewsTest` (published vs closed grouping).
2. **Ending date or window drifts from #724.** Every outcome measures from its own ending date, a late offer maps to its passed deadline, the window is inclusive and configured separately from `ndopify.offer.home.ended-days`; neither the server nor Partner Central re-derives a window from `modifiedAt` alone. Pinned by Task 1 unit tests and Task 2 window endpoint test.
3. **Another caller of `GET /v1/matches` changes behaviour.** The visit-booking picker must not offer a stayed match; the listing-side section and `MandateDealCandidates` must keep today's results; status filtering, ordering, pagination, access and tenant guarantees must stay exact. Pinned by Task 2 `SearchClosedListingMatchEndpointTest` and existing `SearchMatchEndpointTest`; Task 5 `MandateVisitControllerTest`.
4. **An unreadable listing drops the stayed card or leaves a dead link.** Another agent's cancelled listing must render *Annonce n° &lt;id&gt;* plainly with no facts/fit and no listing link; a readable closed listing keeps its title link, facts (without *Disponibilité*) and fit; the card is never dropped when the listing map lacks it. Pinned by Task 3 `MatchViewsTest`, Task 4 `MandateControllerTest` / `MandateTemplateTest`.
5. **The CTA or actions drift from the approved prototype.** *Faire une offre* appears only on refused (buyer/owner) or expired newest offers, respects `UNDER_OFFER` (no CTA), links to `/mandates/{id}/offers/new?match={id}`, and is absent for withdrawn/closed-by-acceptance; no *Planifier une visite*, *Renvoyer le lien*, *Envoyer* or *Écarter*. Pinned by Task 3 `OfferLabelsTest` / `MatchOfferViewsTest` and Task 4 `MandateTemplateTest`.
6. **The activity line, groups or order drift.** Stayed cards sit in **Terminés** after every live group, newest ending first, and do not inflate *biens* / *intéressés* / *offres*; offers-unavailable keeps the stayed cards without their offer line; empty/unavailable states unchanged. Pinned by Task 3 `MatchViewsTest`, Task 4 `MandateControllerTest` / `MandateTemplateTest`.
7. **Deploy order breaks a reader or a view.** No DTO change: an old NPC with the new server drops absent-listing matches safely (current filter); a new NPC with an old server sees the existing published matches only, and an unreadable listing still degrades; response shape and error codes are unchanged. Pinned by Task 2 endpoint contract assertions and Task 4 mapping tests.

---

### Task 1: The closed-listing offer grace port and service (server)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/ClosedListingOfferGrace.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/ClosedListingOfferGraceService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/ClosedListingOfferGraceServiceTest.kt`

**Interfaces:**
- Consumes: `OfferEntity` (`id`, `match`, `status`, `createdAt`, `deadline`, `ownerDeadline`, `closedAt`, `withdrawnAt`, `modifiedAt`), `OfferRepository`, `OfferStatuses.endedAt(offer: OfferEntity, now: Date): Date?`.
- Produces:
  - `fun interface ClosedListingOfferGrace { fun keptMatchIds(matchIds: Collection<Long>, now: Date): Set<Long> }` in `match.server.service`.
  - `@Service class ClosedListingOfferGraceService(private val dao: OfferRepository, @param:Value("\${ndopify.match.closed-listing.days}") private val days: Long) : ClosedListingOfferGrace` in `offer.server.service`.
  - `OfferRepository.findByMatchIdIn(matchIds: Collection<Long>): List<OfferEntity>`.

- [ ] **Step 1: Write the failing unit test.**

Create `ClosedListingOfferGraceServiceTest` with a mocked `OfferRepository`, fixed `now = Date.from(Instant.parse("2026-12-15T12:00:00Z"))`, and helpers to build `OfferEntity(id, match = MatchEntity(id = matchId), status, createdAt, deadline, ownerDeadline, closedAt, withdrawnAt, modifiedAt)`. Tests named:
  - `AC2 - every ended outcome measures from its own ending date` — for each outcome (`EXPIRED` owner-stage `ownerDeadline` 2 days ago; `EXPIRED` buyer-stage `deadline` 2 days ago; `BUYER_REFUSED` `modifiedAt` 2 days ago; `OWNER_REFUSED` `closedAt` 2 days ago; `CLOSED_BY_ACCEPTANCE` `closedAt` 2 days ago; `WITHDRAWN` `withdrawnAt` 2 days ago; `OWNER_APPROVED` with `closedAt` 2 days ago) assert the match id is kept; the same ending 4 days ago is not kept; a live status (`WITH_OWNER`, `AWAITING_BUYER`) is not kept.
  - `AC4 - the window is inclusive and configured` — ending exactly `now - 3 days` kept, 1 ms before not; with `days = 5` an ending 4 days ago is kept and 6 days ago is not.
  - `AC4 - a late offer is ended at its passed deadline` — `AWAITING_BUYER` with `deadline` 1 day ago kept, 4 days ago not; `WITH_OWNER` with `ownerDeadline` 1 day ago kept, 4 days ago not.
  - `AC3 - only the newest offer of a match decides` — one match with an older `EXPIRED` offer 1 day ago and a newer `WITH_OWNER` offer (later `createdAt`) is not kept; one with an older `WITHDRAWN` 1 day ago and a newer `EXPIRED` 2 days ago is kept; offers of two matches are filtered independently.

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ClosedListingOfferGraceServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the interface, service and repository method do not exist.

- [ ] **Step 2: Implement the port, repository read, service and setting.**

`ClosedListingOfferGrace.kt`:
```kotlin
package com.wutsi.ndopify.match.server.service

import java.util.Date

/** Whether an ended offer keeps its ACCEPTED match on the mandate page once the listing left the market (#731). */
fun interface ClosedListingOfferGrace {
    /** The ids of [matchIds] whose newest offer ended within the configured window at [now], inclusive. */
    fun keptMatchIds(matchIds: Collection<Long>, now: Date): Set<Long>
}
```

`OfferRepository` add:
```kotlin
/** The offers of [matchIds], any status: the closed-listing grace reads each match's newest offer. */
fun findByMatchIdIn(matchIds: Collection<Long>): List<OfferEntity>
```

`ClosedListingOfferGraceService.kt`:
```kotlin
package com.wutsi.ndopify.offer.server.service

import com.wutsi.ndopify.match.server.service.ClosedListingOfferGrace
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.domain.OfferStatuses
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.Duration
import java.util.Date

/**
 * The closed-listing grace (#731): an ACCEPTED match stays on its search mandate's *Suivi des correspondances* for
 * the configured days after its newest offer ended, using #724's ending-date rules ([OfferStatuses.endedAt]). The
 * boundary is inclusive (`endingDate >= now - days`); the match's newest offer is the one created last, then the
 * highest id, as the match card displays it.
 */
@Service
class ClosedListingOfferGraceService(
    private val dao: OfferRepository,
    @param:Value("\${ndopify.match.closed-listing.days}") private val days: Long,
) : ClosedListingOfferGrace {
    override fun keptMatchIds(matchIds: Collection<Long>, now: Date): Set<Long> {
        if (matchIds.isEmpty()) return emptySet()
        val since = Date(now.time - Duration.ofDays(days).toMillis())
        return dao.findByMatchIdIn(matchIds)
            .groupBy { offer -> offer.match.id ?: -1L }
            .mapValues { (_, offers) ->
                offers.maxWith(compareBy<OfferEntity> { offer -> offer.createdAt.time }.thenBy { offer -> offer.id })
            }
            .filterValues { offer ->
                val ending = OfferStatuses.endedAt(offer, now)
                ending != null && !ending.before(since)
            }
            .keys
    }
}
```
Add under `ndopify.match` in `application.yml`:
```yaml
        closed-listing:
            days: 3                     # An ACCEPTED match's ended offer stays on the mandate page this many days after its ending date (#731)
```
Keep `ndopify.offer.home.ended-days` untouched (7 days, home only).

- [ ] **Step 3: Run the unit test and verify it passes.**
Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ClosedListingOfferGraceServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 4: Commit.**
```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/ClosedListingOfferGrace.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/ClosedListingOfferGraceService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt \
  modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/service/ClosedListingOfferGraceServiceTest.kt
git commit -m "feat(server): add the closed-listing offer grace window" -m "Refs #731"
```

### Task 2: The server match read returns stayed closed-listing matches

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchServiceTest.kt` (constructor update)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/SearchClosedListingMatchEndpointTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/SearchClosedListingMatchWindowEndpointTest.kt`
- Create: `modules/ndopify-server/src/test/resources/db/test/match/SearchClosedListingMatch.sql`

**Interfaces:**
- Consumes: `ClosedListingOfferGrace.keptMatchIds(Collection<Long>, Date)`; `ListingStatus.CANCELLED`, `SOLD`, `RENTED`, `PUBLISHED`; `MatchStatus.ACCEPTED`.
- Produces: `MatchService.search(SearchMatchRequest): List<MatchEntity>` unchanged signature; constructor gains `private val closedListingOfferGrace: ClosedListingOfferGrace` after `mandateService`.

- [ ] **Step 1: Write failing endpoint tests and fixture.**

Create `SearchClosedListingMatch.sql` modelled on `SearchMatchEndpoint.sql` (same tenant/customer/agent skeleton; add offers with `UTC_TIMESTAMP()` relative dates and distinct `OFF-2026-0007xx` numbers). For agent 20's search mandate 1, cover:
  - returned: match 101 (`ACCEPTED`, listing 201 `CANCELLED`, offer 1001 `EXPIRED` owner `owner_deadline` 1 day ago), 102 (`ACCEPTED`, listing 202 `RENTED`, offer 1002 `BUYER_REFUSED` `modified_at` 2 days ago), 103 (`ACCEPTED`, listing 203 `SOLD`, offer 1003 `OWNER_REFUSED` `closed_at` 1 day ago), 104 (`ACCEPTED`, listing 204 `CANCELLED`, offer 1004 `WITHDRAWN` `withdrawn_at`/`modified_at` 2 days ago), 105 (`ACCEPTED`, listing 205 `RENTED`, offer 1005 `CLOSED_BY_ACCEPTANCE` `closed_at` 2 days ago), 106 (`ACCEPTED`, listing 206 `CANCELLED`, offer 1006 `EXPIRED` buyer `deadline` 1 day ago, no `owner_deadline`), 114 (`ACCEPTED`, listing 214 `CANCELLED` of agent 30, co-brokerage, offer 1014 `EXPIRED` 1 day ago), 113 (`ACCEPTED`, listing 213 `PUBLISHED`, no offer needed — existing read keeps it);
  - excluded: 108 (`ACCEPTED`, listing 208 `CANCELLED`, offer 1008 `EXPIRED` 4 days ago), 109 (`ACCEPTED`, listing 209 `CANCELLED`, no offer), 110 (`ACCEPTED`, listing 210 `CANCELLED`, newer offer 1010 `WITH_OWNER` with future `owner_deadline` plus older offer 1011 `EXPIRED` 1 day ago), 111 (`ACTIVE`, listing 211 `CANCELLED`, offer 1011-equivalent `EXPIRED` 1 day ago), 112 (`PROPOSED`, listing 212 `CANCELLED`).
  Give each match a distinct `ranking_score` to assert order is unchanged; set `created_at` on offers so the newest comparator is tested. Fixtures synthetic only.

`SearchClosedListingMatchEndpointTest : AuthorizationAwareEndpointIntegrationTest` with `@Sql(value = ["/db/test/clean.sql", "/db/test/match/SearchClosedListingMatch.sql"])`; tests:
  - `AC1 - an accepted match on a closed listing with a recent ended offer is returned` — `GET /v1/matches?mandate-id=1&status=ACCEPTED` includes 101–106, 113, 114 with their statuses and listing ids; response shape `Match` unchanged.
  - `AC2 - every ended outcome earns the window, older endings do not` — all of 101–106 present; 108 absent.
  - `AC3 - accepted with no offer, an open newest offer or another status is excluded` — 109, 110, 111, 112 absent; with `status=ACTIVE`, 111 is absent and no closed listing appears.
  - `AC5 - status filter, ordering and pagination are unchanged` — `status=ACCEPTED` returns 113/114 plus 101–106 ordered by `ranking_score`; `limit=...&offset=...` pages that same order; requesting `status=ACTIVE` excludes every closed-listing accepted match; another agent's mandate is `403 MANDATE_ACCESS_DENIED` and another tenant's/unknown id keeps the existing refusals (assert status/error code).

Create `SearchClosedListingMatchWindowEndpointTest` with `@Sql(... same fixture ...)` and `@TestPropertySource(properties = ["ndopify.match.closed-listing.days=5"])`; test `AC4 - the configured window changes the boundary` asserts 108 (ended 4 days ago) is returned under the 5-day setting.

In `MatchServiceTest`, add `mock()` for the new `closedListingOfferGrace` constructor argument in both `MatchService(...)` constructions.

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='SearchClosedListingMatchEndpointTest,SearchClosedListingMatchWindowEndpointTest,SearchMatchEndpointTest,MatchServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the new tests do not see closed-listing matches and the constructor is missing the port.

- [ ] **Step 2: Implement `MatchService.search`.**

Inject `ClosedListingOfferGrace`. Build a shared base predicate function over `(root, cb)` for mandate `LIVE_SEARCH_STATUSES`, `root.status IN statuses`, optional `mandateIds`, optional `listingIds`.
- Published specification: base predicates + `listing.status = PUBLISHED`.
- When `MatchStatus.ACCEPTED in statuses`: candidate specification = base predicates + `listing.status IN [CANCELLED, SOLD, RENTED]` + `root.status = ACCEPTED`; call `dao.findAll(candidates)` (unpaged) and `closedListingOfferGrace.keptMatchIds(ids, Date(clock.millis()))`.
- Final specification: base predicates + (`listing.status = PUBLISHED` OR (`listing.status IN CLOSED_LISTING_STATUSES` AND `root.status = ACCEPTED` AND `root.id IN keptIds`)); when `keptIds` is empty keep the published-only predicate.
- Keep the existing `Sort.by(asc("coBrokerage"), desc("rankingScore"), desc("score"), asc("id"))` and `OffsetLimitPageRequest(request.offset, request.limit, sort)`; return `dao.findAll(spec, page).content`.

Update the method KDoc: besides matches of `PUBLISHED` listings, an `ACCEPTED` match whose listing is `CANCELLED`/`SOLD`/`RENTED` is listed while its newest offer ended within `ndopify.match.closed-listing.days` (inclusive, #724's ending-date rules); no other status or listing is widened.

- [ ] **Step 3: Run the tests and verify they pass.**
Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='SearchClosedListingMatchEndpointTest,SearchClosedListingMatchWindowEndpointTest,SearchMatchEndpointTest,MatchServiceTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 4: Commit.**
```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatchServiceTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/SearchClosedListingMatchEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/SearchClosedListingMatchWindowEndpointTest.kt \
  modules/ndopify-server/src/test/resources/db/test/match/SearchClosedListingMatch.sql
git commit -m "feat(server): return closed-listing offered matches on the search read" -m "Refs #731"
```

### Task 3: Partner Central offer and match view model for stayed cards

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchGroup.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferLabels.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferCardView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferLabelsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViewsTest.kt`

**Interfaces:**
- Produces:
  - `MatchGroup.ENDED("Terminés")` last (after `UNDER_OFFER`).
  - `MatchRules.CLOSED_LISTING: Set<ListingStatus> = setOf(CANCELLED, SOLD, RENTED)`; `MatchRules.stayed(match: Match, listing: ListingSummary?): Boolean = match.status == MatchStatus.ACCEPTED && (listing == null || listing.status in CLOSED_LISTING)`.
  - `OfferLabels.endedAt(offer: OfferSummary): Long?` — mirror of #724 `OfferStatuses.endedAt` for summaries: `EXPIRED -> (ownerDeadline ?: deadline ?: modifiedAt).time`; `BUYER_REFUSED`/`WITHDRAWN -> modifiedAt.time`; `OWNER_REFUSED`/`CLOSED_BY_ACCEPTANCE -> (closedAt ?: modifiedAt).time`; `OWNER_APPROVED -> closedAt?.time`; else `null`.
  - `OfferLabels.reofferableOnClosedListing(status: OfferStatus): Boolean = status in setOf(BUYER_REFUSED, OWNER_REFUSED, EXPIRED)`.
  - `MatchOfferCardView` adds `endedAt: Long? = null`, `reofferableOnClosedListing: Boolean = false`; `MatchOfferViews.byMatch` fills `endedAt = OfferLabels.endedAt(offer)` and `reofferableOnClosedListing = reoffer && OfferLabels.reofferableOnClosedListing(offer.status)`.
  - `MatchView` adds `stayed: Boolean = false`, `listingUnreadable: Boolean = false`; `listingUrl` becomes `String?`.
  - `MatchViews.section` accepts the existing parameters; stayed cards get `MatchGroup.ENDED`, readable/unreadable views as below.

- [ ] **Step 1: Write failing view tests.**

In `OfferLabelsTest`: `AC2 - endedAt returns each ended outcome's ending date` (owner-expired `ownerDeadline`, buyer-expired `deadline`, buyer-refused `modifiedAt`, withdrawn `modifiedAt`, owner-refused/closed `closedAt`, ended accepted `closedAt`; live returns null) and `AC1 - reofferableOnClosedListing is refused or expired only` (`BUYER_REFUSED`, `OWNER_REFUSED`, `EXPIRED` true; `WITHDRAWN`, `CLOSED_BY_ACCEPTANCE`, `OWNER_APPROVED`, open false).

In `MatchOfferViewsTest`: `AC1 - a stayed offer carries its ended date and closed-listing CTA flag` — a refused and an expired summary get `endedAt != null`, `reofferableOnClosedListing = true`; withdrawn/closed-by-acceptance get `false`; `reoffer = false` (under offer) makes it false for all.

In `MatchViewsTest` add helper parameter `listings: Map<Long, ListingSummary>? = LISTINGS` to `section(...)` and tests:
  - `AC1 - an accepted match on a closed listing is in Terminés after live groups` — listing A `CANCELLED`, match A `ACCEPTED`, offer card `EXPIRED`; assert `group == MatchGroup.ENDED`, group labels list has `Terminés` last, `title` intact, `facts` are `Correspondance`, `Quartier`, `Loyer` (no `Disponibilité`), `listingUrl == "/listings/3012"`, `fit` non-empty, `resendable`/`schedulable`/`actionable` false, `stayed` true.
  - `AC2 - stayed cards order newest ending first` — two stayed matches with offer cards whose `endedAt` differs; assert descending ending order, ties by score.
  - `AC7 - an unreadable listing keeps the fallback card` — pass `listings = emptyMap()` with accepted match A; assert card present, title `"Annonce n° 3012"`, `listingUrl == null`, `facts`/`fit` empty, `listingUnreadable` true, `stayed` true, `group == ENDED`, `schedulable`/`resendable` false; with `coBrokerage = true` and no agents assert `agent == null`.
  - `AC3 - accepted matches on a published listing keep their existing groups` — existing tests remain green; add an assertion that published accepted with expired offer stays in `À faire` (existing behavior).

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferLabelsTest,MatchOfferViewsTest,MatchViewsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — fields, `MatchGroup.ENDED`, `endedAt`, and fallback view do not exist.

- [ ] **Step 2: Implement the view model.**

Update `MatchGroup` with `ENDED("Terminés")` last. Add the rules in `MatchRules`, functions in `OfferLabels`, fields/fill in `MatchOfferCardView`/`MatchOfferViews`, and fields in `MatchView`.

In `MatchViews`:
- Add `stayed(match, listing)` using `MatchRules.stayed`; in `section`, drop only non-`ACCEPTED` matches whose listing is absent, and build an unreadable stayed view for an `ACCEPTED` match with no listing: title `"Annonce n° ${match.listingId}"`, `listingUrl = null`, `facts = emptyList()`, `fit = emptyList()`, `coBrokerageMatch = match.coBrokerage`, `coBrokerage = null`, `agent = null`, `answer = MatchRules.answer(match, formatter)`, `sent = match.proposedAt?.let { ... }`, `visit = null`, `actionable = false`, `resendable = false`, `schedulable = false`, `accepted = true`, `listingUnreadable = true`, `stayed = true`, `group = MatchGroup.ENDED`.
- For a readable listing with `stayed = true`: pass `stayed` into `view`; omit the `"Disponibilité"` fact; set `schedulable = false`, `resendable = false`, `visit = null`, `listingUnreadable = false`, `listingUrl` as today, fit as today, `group = ENDED`.
- `group(match, visit, offer, stayed)`: first branch `if (stayed) return MatchGroup.ENDED`; otherwise existing logic unchanged.
- `compare`: add `MatchGroup.ENDED -> compare endedAt descending (null last) then score descending` using `offers[id]?.endedAt`.

- [ ] **Step 3: Run the tests and verify they pass.**
Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferLabelsTest,MatchOfferViewsTest,MatchViewsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 4: Commit.**
```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchGroup.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRules.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferLabels.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferCardView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferViews.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViews.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferLabelsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViewsTest.kt
git commit -m "feat(npc): model the stayed match group and ended-offer dates" -m "Refs #731"
```

### Task 4: Render stayed cards on the mandate page and keep the activity line live

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingSummaries.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingSummariesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `MatchViews` output from Task 3; `NdListingClient.searchByIds`, `searchOwnByIds`, `get`; `NdListingClient.coBrokerage`; `SearchStatsView.of(mandate, matches, visits, offers)`.
- Produces: `ListingSummaries.of(listing: Listing): ListingSummary`; `MandateController.listings(agent, mandate, matches)` loads own listings (`searchOwnByIds`), published listings (`searchByIds`), then readable closed listings for missing accepted-match ids via `get(id)` mapped by `ListingSummaries.of`, catching 404/network per id as unreadable; co-brokerage read restricted to readable listing ids; `searchStats` excludes stayed match ids and their offers.

- [ ] **Step 1: Write failing controller and template tests.**

`ListingSummariesTest`: `AC7 - a readable closed listing maps to the summary the card reads` — construct a `Listing` with id, mandateId, agentId, status `RENTED`, listingType, propertyCategory, propertyType, rooms, levels, units, cityId, neighborhoodId, price, currencyCode, pricePeriodicityType, availableFrom, leaseTerm, title, closedAt; assert the mapped `ListingSummary` carries each field.

`MandateControllerTest` (reuse `withMatches` style; mock `listingClient.searchOwnByIds`, `searchByIds`, `get`):
  - `AC1 - a closed listing's accepted match stays with its ended offer` — matchClient returns accepted match 9001 (`listingId=3012`, `coBrokerage=false`); `searchOwnByIds` returns `LISTING_A.copy(status = CANCELLED)`; offers returns `offerSummary(status = EXPIRED)`; assert `matchSection.matches.single().group == MatchGroup.ENDED`, `stayed`, offer card `reofferableOnClosedListing == true`; assert `listingClient.searchOwnByIds(listOf(3012), AGENT.id)` was called.
  - `AC7 - an unreadable listing falls back instead of dropping the card` — `searchOwnByIds`/`searchByIds` return empty, `listingClient.get(3012)` throws `HttpClientErrorException(HttpStatus.NOT_FOUND)`; assert one card remains with `listingUnreadable == true`, title `"Annonce n° 3012"`, `listingUrl == null`, facts/fit empty; offers read still returns the ended offer.
  - `AC7 - a publicly readable closed listing is read by id` — `searchByIds`/`searchOwnByIds` empty, `listingClient.get(3012)` returns `Listing(status = RENTED, ...)`; assert card readable with title and facts.
  - `AC6 - the search activity line counts live matches and their offers only` — one live active/proposed match on published listing + one stayed accepted match on closed listing with an ended offer; assert `SearchStatsView` counts only the live match and its offers (e.g. `1 bien`, not `2 biens`, and only the live match's offer).

`MandateTemplateTest` (use existing render helpers; stub `searchOwnByIds`/`searchByIds`/`get` and `offerClient.search`):
  - `AC1 - a stayed match renders in Terminés after the live groups with its offer line and CTA` — one live active match + one stayed accepted match on a `CANCELLED` listing with `EXPIRED` (and another with `BUYER_REFUSED`/`OWNER_REFUSED`) offer; assert group headings order ends with `Terminés`, `[data-match-stayed]` card has `[data-match-offer-line]`, linked number, badge, compact price, date, fact labels without `Disponibilité`, no `[data-match-schedule-link]`, no `[data-match-resend]`, no `[data-match-send]`/`[data-match-dismiss]`, and `[data-match-offer-new]` with `href="/mandates/201/offers/new?match=9001"` and text `Faire une offre`; separately assert `WITHDRAWN` and `CLOSED_BY_ACCEPTANCE` offers render no `[data-match-offer-new]`.
  - `AC2 - stayed cards render each outcome's existing badge and date wording` — for the five outcomes assert the badge word/tone and date line from `offerSummary` (using `OfferLabels`/`TenantFormatter` expectations, no hard-coded date pattern).
  - `AC7 - an unreadable listing renders the fallback identity and keeps the offer CTA` — missing listing + closed match + expired offer; assert plain title *Annonce n° 3012* (no `a[data-match-link]`), no `[data-match-facts]` rows and no `[data-match-fit]` items, `[data-match-offer-line]` present, CTA present for expired, no action controls.
  - `AC6 - offers unavailable keeps the stayed card without its offer line` — `offerClient.search` throws; assert `[data-match-stayed]` card present, `[data-offers-unavailable]` shown, no offer block, no `Faire une offre`.
  - `AC8 - stayed card badges carry words and tenant formatting` — assert status badges are text (not colour only), dates/amounts come from `TenantFormatter`, no `FCFA` literal in template output beyond formatter result.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ListingSummariesTest,MandateControllerTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — closed match is dropped, fallback and stayed rendering are absent, activity line still counts them.

- [ ] **Step 2: Implement the listing resolution, controller stats and template port.**

`ListingSummaries.kt` maps `Listing` fields used by `MatchViews`/`MatchRules` to `ListingSummary` (id, mandateId, agentId, heroImageId, propertyCategory, listingType, status, underOffer, cityId, neighborhoodId, propertyType, furnitureType, rooms, bathrooms, area, levels, units, price, currencyCode, pricePeriodicityType, availableFrom, leaseTerm, title, summary, url, createdAt, modifiedAt, publishedAt, closedAt).

`MandateController.listings(agent, mandate, matches)`: for ids of matches in `MatchRules.ORDER`, call `listingClient.searchOwnByIds(ids, agent.id)` and `listingClient.searchByIds(ids)` inside the existing `lookup` (a failure keeps the section's existing unavailable state); for ids still missing that belong to `ACCEPTED` matches, call `listingClient.get(id)` and map with `ListingSummaries.of`, catching `HttpClientErrorException`/`RestClientException` per id and leaving it unreadable; return the merged map. Pass `agent` from `show`/`render`. Restrict `coBrokerageOffers` ids to `listings?.keys` so one unreadable listing cannot drop the block of live cards. After building `matchSection`, compute stayed ids from `section.matches.filter { it.group == MatchGroup.ENDED }.map { it.id }` and pass `matches.filter { it.id !in stayed }` and `offers?.count { it.matchId !in stayed }` to `SearchStatsView.of` (only when `matched`).

Template `mandate.html`:
- Title block: when `match.listingUrl == null` render the title as a plain `<span>` (`data-match-title`, text `Annonce n° &lt;id&gt;`) inside the same `h3`; otherwise keep the existing anchor (`data-match-link`, `data-match-ref` hidden suffix).
- Render the facts `<dl>` only when `match.facts` is non-empty; render the *Pourquoi ce bien ?* `<details>` only when `match.fit` is non-empty.
- Visit block: render only when `match.accepted and !match.stayed and !ms.visitsUnavailable`.
- Offer CTA condition: `offerUrl = ((offer != null and (match.stayed ? offer.reofferableOnClosedListing : offer.reofferable)) or (offer == null and !match.stayed and m.status.name() == 'APPROVED')) ? @{/mandates/{id}/offers/new(id=${m.id},match=${match.id})} : null`; keep the existing `fragments/match-offer-line :: line(...)` include; the `match.stayed` card has `resendable = false`, `schedulable = false`, `actionable = false` from Task 3 so no other actions render. Update template comments (`<!--/* … */-->`) for the stayed card, the fallback and the CTA.

- [ ] **Step 3: Run the tests and verify they pass.**
Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ListingSummariesTest,MandateControllerTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS; existing mandate tests remain green (update only fixtures/mocks mandated by the new listing reads).

- [ ] **Step 4: Commit.**
```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingSummaries.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingSummariesTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): render closed-listing offered matches in Terminés" -m "Refs #731"
```

### Task 5: Keep stayed matches out of visit booking and verify both modules

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitControllerTest.kt`

**Interfaces:**
- Consumes: `NdListingClient.searchByIds(ids)` (returns only `PUBLISHED` listings the public search exposes); `MatchClient.search(..., listOf(MatchStatus.ACCEPTED))`.
- Produces: `MandateVisitController.schedulable` keeps only accepted matches whose `listingId` is in the published set returned by `searchByIds`; if that secondary read fails it preserves today's behaviour (keeps the matches).

- [ ] **Step 1: Write the failing test.**
In `MandateVisitControllerTest`: `AC6 - a closed listing's accepted match is not offered for a visit` — `matchClient.search` returns two accepted matches (9001 listing 3012, 9002 listing 3041); `listingClient.searchByIds(any())` returns only `LISTING_A`; perform `GET /mandates/201/visits`; assert model `properties` and form only reference 9001, and 9002 is absent; also with only a closed-listing match assert the response is `redirect:/mandates/201`.

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateVisitControllerTest,MandateVisitTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the closed listing match is offered.

- [ ] **Step 2: Implement the filter.**
In `schedulable`, after removing matches with an open visit, call `lookup("published listings of the accepted matches of mandate ${mandate.id}") { listingClient.searchByIds(open.map { it.listingId }.distinct()).map { it.id }.toSet() }`; when the set is non-null return `open.filter { it.listingId in published }`; when null return `open` (secondary read failure keeps the current fallback). Update the method KDoc.

- [ ] **Step 3: Run the tests and verify they pass.**
Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateVisitControllerTest,MandateVisitTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 4: Run the full verification of both touched modules.**
Run: `mvn -pl modules/ndopify-server -am verify` (needs local MySQL and SMTP on localhost:1025) and `mvn -pl modules/ndopify-partner-central -am verify` (ktlint, tests, coverage gate, page-script tests).
Expected: PASS.

- [ ] **Step 5: Commit.**
```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitController.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitControllerTest.kt
git commit -m "feat(npc): keep closed-listing matches out of visit booking" -m "Refs #731"
```

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so no runner runs on TEST: the browser checks are `manual` with that reason, the rest is pinned by the repository's tests (`covered`). Run the manual checks on TEST after the deployment, signed in as a verified agent, with the approved prototype open for comparison; use a search mandate with an accepted match on a listing you can cancel/close and an ended offer, with synthetic data.

```yaml
- ac: AC1
  type: manual
  title: A closed listing's accepted match stays in Terminés with its ended offer and the approved CTA
  expect:
    - On the search mandate page, Suivi des correspondances shows the live groups first, then a read-only Terminés group (after every live group) with the accepted match whose listing is cancelled or closed and whose newest offer ended within 3 days.
    - The card shows the existing offer line with the linked number, status badge, compact price and date; it offers Faire une offre only when the offer was refused or expired, and no Faire une offre when it was withdrawn or closed by acceptance.
    - The card shows no Planifier une visite, Renvoyer le lien, Envoyer or Écarter.
  note: no runner on — the profile configures no qa.ui; needs a signed-in agent with a closed-listing match and a browser.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC2
  type: manual
  title: Every ended offer outcome renders its existing badge and date wording
  expect:
    - Each stayed card shows its outcome's existing badge word and tone and date line (expired, buyer-refused, owner-refused, withdrawn, closed by acceptance).
    - A match whose newest offer ended before the 3-day window is not shown in Terminés.
  note: no runner on — the profile configures no qa.ui; needs real ended offers of several outcomes and a browser.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC3
  type: covered
  title: Only an accepted match with an ended newest offer is kept
  note: ClosedListingOfferGraceServiceTest and SearchClosedListingMatchEndpointTest pin accepted with no offer, a still-open newest offer, an older ending and every non-ACCEPTED status; nothing on TEST changes the selection.

- ac: AC4
  type: manual
  title: The match grace window defaults to 3 days and follows TEST's configured value
  expect:
    - A stayed card with an offer ended 1 to 2 days ago shows; one ended more than 3 days ago does not show.
    - Changing the server's ndopify.match.closed-listing.days moves the boundary without a code change.
  note: no runner on — the profile configures no qa.ui/qa.api; the window is TEST's configuration, which only the deployed environment shows; the repository's tests pin the 3-day default and a 5-day override.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC5
  type: covered
  title: GET /v1/matches keeps its contract while returning in-window closed-listing matches
  note: SearchClosedListingMatchEndpointTest and SearchMatchEndpointTest exercise the endpoint against MySQL for statuses, ordering, pagination, access, tenant and refusal codes; no TEST configuration changes them.

- ac: AC6
  type: covered
  title: Visit booking, the listing side and the activity line ignore stayed matches
  note: MandateVisitControllerTest pins the published-only visit picker, MandateControllerTest pins the activity line and listing reads, and listing-side tests stay green; nothing on TEST changes the filter.

- ac: AC7
  type: manual
  title: A stayed card handles a readable or unreadable listing without dead links or unintended actions
  expect:
    - A readable closed listing keeps its title link, facts (Correspondance, Quartier, Loyer/Prix; no Disponibilité) and Pourquoi ce bien ?.
    - Another agent's cancelled listing still renders as plain Annonce n° <id> (no listing link, no facts, no fit, un autre agent footer), with the offer line and the approved CTA only for refused/expired outcomes.
    - The Faire une offre destination is the existing new-offer page showing its locked Ce bien n'est plus publié view.
  note: no runner on — the profile configures no qa.ui; needs both a readable closed listing and another agent's cancelled listing.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC8
  type: manual
  title: A stayed card stays mobile, keyboard, contrast and French formatted
  expect:
    - At 390, 768 and 1440 px there is no horizontal scroll; headings and cards follow document order; links and badges are keyboard reachable with visible focus.
    - Status badges carry their word and not colour alone; all dates and amounts use the tenant format and currency; UI copy is French with no hard-coded date pattern or currency symbol.
  note: no runner on — the profile configures no qa.ui; needs the mandate page with a stayed card in a browser.
  prototype: docs/prototype/partner-central/v2/mandate.html
```
