# Keep Ended Offers on the Home for 3 Days — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #724 · **Epic:** none · **Blocked by:** none

**Goal:** The Espace agent home keeps every ended offer — expired, buyer-refused, owner-refused, withdrawn, closed by another acceptance, and ended accepted deals (closed *Clôturée* or fallen through *Annulée*) — visible for 3 days by default (configurable) after its ending date, ranked after live cards in *Reçues* and *Envoyées*, with the existing status pills and date lines; live offers, the section's place, its empty/unavailable states and the e-signature link are unchanged.

**Architecture:**
- `ndopify-server` widens `GET /v1/offers/home?agent-id=` from live-only to live + in-window ended offers. `OfferStatuses` owns the ending date for each outcome and the inclusive grace calculation, configured by `ndopify.offer.home.ended-days` (default 3); `OfferRepository` returns the candidate live/ended statuses (expired received only when transmitted to the owner); `OfferService.home` filters the window and still maps summaries only.
- `ndopify-partner-central` renders every status returned by that read: `HomeOfferViews` adds an ended rank after all live ranks in both groups, reuses the existing tags (`OfferRules`) and date wording (`OfferLabels` / the received thread's wording), maps each ended outcome's pill and date line, and keeps links/context unchanged. `HomeController` already joins the read and counts the cards; `templates/index.html` gets the approved intro copy and comment. The approved v2 prototype is the baseline to port, never to redesign.
- `ndopify-esignature` production code is untouched; an AC7 regression test pins the existing expired/closed states with no action.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, MySQL 8, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, `JdbcTemplate` fixtures, Maven.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/724 — the enriched story, its acceptance criteria AC1–AC8 and its assumptions are the design artifact. Approved prototype (2026-12-15, on `main`): https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/index.html and https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md. The mandate page is untouched by this story.

## File Structure

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferStatuses.kt` — home status sets, ending-date rules, inclusive grace-window helper.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt` — home received query admits owner-stage `EXPIRED` only (`transmittedAt IS NOT NULL`); doc updates.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt` — injects `ndopify.offer.home.ended-days`; `home` returns live + in-window ended offers.
- `modules/ndopify-server/src/main/resources/application.yml` — `ndopify.offer.home.ended-days: 3`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferView.kt` — docs for live and ended cards.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViews.kt` — ended ranks, tags, date lines.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferLabels.kt` — shared competing-closure wording (`closeReasonText`) reused by the home and the received thread.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt` — delegates its closure wording to `OfferLabels`.
- `modules/ndopify-partner-central/src/main/resources/templates/index.html` — approved intro copy and comment.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt` — KDoc/comment only (the count already counts every card).
- Tests: server `HomeEndedOfferEndpointTest.kt` (new), `HomeEndedOfferWindowEndpointTest.kt` (new), `HomeOfferEndpointTest.kt` (update), `OfferStatusesTest.kt` (new), fixture `HomeEndedOffer.sql` (new); partner-central `HomeOfferViewsTest.kt`, `HomeTemplateTest.kt`, `HomeControllerTest.kt`; esignature `OfferSignViewsTest.kt` / `OfferSignTemplateTest.kt` (AC7 regression).

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1, AC2 | Task 1 `HomeEndedOfferEndpointTest` (every ended outcome returned within window, buyer-side outcomes never in received); Task 2 `HomeOfferViewsTest` (ended rank after live, exact pill/tone/date line per outcome, side-restricted received outcomes); Task 3 `HomeTemplateTest` (cards rendered after live cards with pills, dates, links) |
| AC3 | Task 2 `HomeOfferViewsTest` (live ranks and wording unchanged ahead of ended cards); Task 3 `HomeTemplateTest` (live cards still first, existing empty/unavailable states unchanged) |
| AC4 | Task 1 `OfferStatusesTest` (ending date per outcome, inclusive boundary, 7-day default replaced by configured value); `HomeEndedOfferEndpointTest` (2-day ending included, 4-day excluded under default 3); `HomeEndedOfferWindowEndpointTest` (`ndopify.offer.home.ended-days=5` includes a 4-day ending) |
| AC5 | Task 3 `HomeTemplateTest` (approved intro copy, section between mandates and visits, groups only with cards, count includes live + ended, ended-only renders section/count, empty hides, unavailable shows alert and no group) |
| AC6 | Task 1 `HomeEndedOfferEndpointTest` (`AC6 - home read keeps access, tenant and summary guarantees`); existing `HomeOfferEndpointTest` access/tenant/boundary tests |
| AC7 | Task 4 `OfferSignViewsTest` + `OfferSignTemplateTest` (`AC7 - expired and closed links keep their states with no action`) |
| AC8 | Task 3 `HomeTemplateTest` (semantic headings, link names, status words, no hard-coded currency, tenant-formatted dates/amounts); Task 2 `HomeOfferViewsTest` (TenantFormatter formatting) |

## Global Constraints

- **Scope:** `modules/ndopify-server`, `modules/ndopify-partner-central`, plus test-only AC7 proof in `modules/ndopify-esignature`. No `ndopify-dto`, `ndopify-web`, `ndopify-web-core` or mandate-page change; no shared-code release; `Shared code: none` (SOC-4, BIND-1).
- **The approved prototype is the baseline** (DS-5): port its ended cards after live cards, exact pill/tone/date wording, intro copy *Les négociations reçues et envoyées. Les offres terminées restent visibles 3 jours après leur fin.*, triage count over every shown card, and `?offers=ended-only` as the prototype states; do not redesign the look. Reuse existing components/tokens; no new component, variant, token or CSS (DS-1, DS-2).
- **Server owns the window status** (SOC-1, DRY-1): ending-date computation and the grace window live once in `OfferStatuses`; the NPC only maps the status/date the server returns and never computes a window from `modifiedAt`.
- **The 3-day default is configuration** (OPS-19): `ndopify.offer.home.ended-days: 3` in `application.yml`, read through `@Value("\${ndopify.offer.home.ended-days}")`; no production-unsafe default.
- **No new wire contract** (API-1, API-3, API-4, API-5): `SearchAgentOffersResponse` / `OfferSummary` already carry every status and date; add no field, endpoint parameter, error code or query ordering change. Keep `400` `HTTP_MISSING_PARAMETER` on `agent-id`, `401 AUTH_UNAUTHORIZED`, `403 MANDATE_ACCESS_DENIED` (admin reads any) and summary-only payloads.
- **Auth, tenancy and privacy** (AUTH-1, AUTH-2, AUTH-3, AUTH-4, AUTH-7, TEN-1, TEN-2, TEN-6, PRIV-2, PRIV-13, PRIV-19): the home read stays authenticated by default, forces the caller's agent id (admin may read any), runs in the request tenant context and never returns terms, documents, paths, contact details or signature evidence; fixtures are synthetic.
- **Received-side privacy** (the anti-sautage rule): a buyer-stage refusal, withdrawal or expiry never reaches the listing's agent — the home received query admits `EXPIRED` only with `transmittedAt IS NOT NULL` and never admits `BUYER_REFUSED` or `WITHDRAWN`; own-inventory offers appear only in `Envoyées`.
- **Web baseline and copy** (WEB-1, WEB-2, WEB-3, WEB-5, DS-3, DS-4): server-rendered without JavaScript, no empty card or group, French copy, every date/amount through `TenantFormatter` (`MandateLabels.price`), no hard-coded pattern or currency, status words always present.
- **Accessibility** (A11Y-1, A11Y-2, A11Y-4, A11Y-6, A11Y-8): heading order, real links, keyboard reach and visible focus preserved, 44 px targets, status carried by its word and not colour alone, no horizontal scroll at 390/768/1440 px.
- **Docs and tests** (DOC-2, DOC-3, TDD-1, TDD-2, TDD-3, TDD-7, TDD-8): KDoc/template comments/README reflect the changed rule in the same change; every new behaviour starts with a failing test through the public surface, named after its `AC<n>`, with `kotlin.test`, mockito-kotlin and the repository's fixtures; no new test library.
- **Bounded read and degradation** (OPS-1, OPS-4, KISS-1, KISS-5, YAGNI-1, YAGNI-2): keep `HOME_LIMIT = 100` and the existing parallel home waves; a failed offer read is the existing section error, a failed listing read only drops the property line; remove no other behaviour and add no flag, endpoint or dependency.
- **Verification:** `cd modules/ndopify-server && mvn verify` (endpoint tests need the local MySQL and SMTP), `cd modules/ndopify-partner-central && mvn verify` (ktlint, tests, coverage, page-script tests), `cd modules/ndopify-esignature && mvn verify`. While editing, run the touched tests with `mvn -Pfast test -Dtest='…'`.

## Review Focus

1. **A buyer-side ending leaks into *Reçues*.** Expanding the received query's statuses must not return a `BUYER_REFUSED`, `WITHDRAWN` or buyer-stage `EXPIRED` offer to the listing's agent; only `EXPIRED` with `transmittedAt` is received, and own-inventory offers stay sent only. Pinned by Task 1's `AC2` and `AC6` endpoint tests and Task 2's received-rank test.
2. **An ending outside the window reappears.** The grace calculation uses each outcome's ending date (expiry deadline, refusal, withdrawal, closure), not `modifiedAt` alone, and its boundary is inclusive. Pinned by Task 1's `OfferStatusesTest` and the 3-day/5-day endpoint tests.
3. **A late offer is still counted as live.** An `AWAITING_BUYER` or `WITH_OWNER` past its deadline maps to effective `EXPIRED`; it must be in-window only when its passed deadline is within the window, and must read `EXPIRED` in the summary. Pinned by Task 1's late-offer tests.
4. **Ended cards lose their wording.** Each ended outcome keeps its existing pill label/tone and date line side by side (`Expirée`/`expirée le`, `Refusée par votre client`/`refusée le`, `Refusée` warning vs neutral/`refusée le` vs `refus le`, `Retirée`/`retirée le`, `Refusée`/`fermée le` or `fermée par l'acceptation d'une autre offre · fermée le`, `Clôturée`/`clôturée le`, `Annulée`/`Sans suite le` or `sans suite le … · reason`). Pinned by Task 2's per-outcome assertions and Task 3's template test.
5. **Ended cards rank ahead of live ones.** Live cards keep their existing ranks and wording; every ended card comes after them in its group, most recent change first; an ended-only read still shows the section and count. Pinned by Task 2's ordering tests and Task 3's template tests.
6. **The intro copy or count drifts.** The old *Les offres terminées restent sur la fiche de leur mandat.* is gone in favour of the approved 3-day copy; the *N offres à suivre* count includes both live and ended cards shown; empty and unavailable states stay as they were. Pinned by Task 3's template tests and controller tests.
7. **An older client or server deploys first.** The wire contract is unchanged; a new server with an older NPC omits ended cards (old filter) and a new NPC with an old server shows only live cards. No DTO release is needed. Pinned by no contract change and Task 2's view tests given either list.
8. **The e-signature link gains an action or loses its state.** No e-signature production code changes; the expired/closed views stay actionless. Pinned by Task 4's AC7 regression tests.

---

### Task 1: Server home read keeps live and in-window ended offers

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferStatuses.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/domain/OfferStatusesTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/HomeEndedOfferEndpointTest.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/HomeEndedOfferWindowEndpointTest.kt`
- Create: `modules/ndopify-server/src/test/resources/db/test/offer/HomeEndedOffer.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/HomeOfferEndpointTest.kt`

**Interfaces:**
- Consumes: `OfferEntity` fields (`status`, `deadline`, `ownerDeadline`, `expiredAt`, `withdrawnAt`, `closedAt`, `modifiedAt`, `transmittedAt`), `OfferRepository`, `OfferMapper.toSummary`, `Clock`.
- Produces:
  - `OfferStatuses.HOME_SENT: Set<OfferStatus>` = DRAFT, AWAITING_BUYER, BUYER_SIGNED, WITH_AGENT, WITH_OWNER, OWNER_APPROVED, BUYER_REFUSED, WITHDRAWN, EXPIRED, OWNER_REFUSED, CLOSED_BY_ACCEPTANCE.
  - `OfferStatuses.HOME_RECEIVED: Set<OfferStatus>` = WITH_AGENT, WITH_OWNER, OWNER_APPROVED, OWNER_REFUSED, CLOSED_BY_ACCEPTANCE (EXPIRED is admitted separately only with `transmittedAt != null`).
  - `OfferStatuses.endedAt(offer: OfferEntity, now: Date): Date?` — the ending date for an ended offer, null while live.
  - `OfferStatuses.shownOnHome(offer: OfferEntity, now: Date, endedDays: Long): Boolean` — true for live offers and for ended offers with `endedAt >= now - endedDays` (inclusive); false otherwise.
  - `OfferRepository.findReceivedByListingAgentId(agentId: Long, statuses: Collection<OfferStatus>, expired: OfferStatus, page: Pageable): List<OfferEntity>` — adds the `(o.status = :expired AND o.transmittedAt IS NOT NULL)` branch.
  - `OfferService.home(agentId: Long): SearchAgentOffersResponse` with `homeEndedDays` from `@param:Value("\${ndopify.offer.home.ended-days}")`.

- [ ] **Step 1: Add the failing server tests.** Create `OfferStatusesTest` with a fixed clock (`Date.from(Instant.parse("2026-12-15T12:00:00Z"))`) and describe offers directly; assert:
  - `AC4 - ending dates come from each outcome` — expired owner-stage uses `ownerDeadline`, buyer-stage uses `deadline`, buyer-refused uses `modifiedAt`, owner-refused and competing closure use `closedAt`, withdrawn uses `withdrawnAt`, ended `OWNER_APPROVED` uses `closedAt`; a live offer returns `null`.
  - `AC4 - the ended window is inclusive and N days` — an ending exactly at `now - 3 days` is shown, one millisecond before is hidden, and a 5-day window includes an ending 4 days ago that the 3-day window hides.
  - `AC4 - a late offer is ended at its passed deadline` — `AWAITING_BUYER`/`WITH_OWNER` past their deadline read `EXPIRED` through `status` and are shown only when the passed deadline is in window.
  Create `HomeEndedOfferEndpointTest` extending `AuthorizationAwareEndpointIntegrationTest` with `@Sql(value = ["/db/test/clean.sql", "/db/test/offer/OfferEndpoint.sql", "/db/test/offer/OfferReceivedEndpoint.sql", "/db/test/offer/HomeEndedOffer.sql"])`, `@Autowired JdbcTemplate`; tests named:
  - `AC2 - every ended outcome is returned in the home reads, and buyer-side endings never reach Reçues` — agent 20 `/v1/offers/home?agent-id=20` returns its sent live + ended offers (assert ended ids for expired buyer/owner stage, buyer refusal, owner refusal, withdrawal, competing closure, ended accepted closed and fall-through), and agent 30's received list (user 12) contains only the received ended offers (owner-stage expired, owner refusal, competing closure, ended accepted closed/fall-through), never 7206 (buyer refusal), 7207 (withdrawn), 7208 (buyer-stage expired), never an own-inventory offer.
  - `AC2 - an ended offer outside the default window is excluded` — ids ending 4 days ago are absent from both lists.
  - `AC4 - the default 3-day window includes recent endings and excludes older ones` — endings 1–2 days ago present, 4 days ago absent.
  - `AC6 - the home read keeps its access, tenant and summary guarantees` — missing/blank `agent-id` 400 `HTTP_MISSING_PARAMETER` named `agent-id`, anonymous 401 `AUTH_UNAUTHORIZED`, another agent 403 `MANDATE_ACCESS_DENIED`, admin 200, tenant 2 sees only tenant 2 offers and asking another agent is 403; the JSON carries no `advanceRent`, `securityDeposit`, `leaseTerm`, `comment`, `documentIds` nor customer e-mail.
  Create `HomeEndedOfferWindowEndpointTest` with the same `@Sql` plus `@TestPropertySource(properties = ["ndopify.offer.home.ended-days=5"])`; test `AC4 - the configured window changes the boundary` asserts a 4-day-old ending is returned for agent 20 and agent 30 when the setting is 5.
  Create `HomeEndedOffer.sql` on top of the existing fixtures using synthetic rows: keep existing mandates 6/7 (agent 20 search) and listing 130 (agent 30), add ended offers with `UTC_TIMESTAMP()`-relative dates — for agent 20 (sent): 7101 `BUYER_REFUSED` (modified 1 day ago), 7102 `WITHDRAWN` (withdrawn/modified 2 days ago), 7103 `OWNER_REFUSED` (closed 1 day ago), 7104 `CLOSED_BY_ACCEPTANCE` (closed 2 days ago, `OTHER_OFFER_ACCEPTED`), 7105 `OWNER_APPROVED` + closed 2 days ago + `DEAL_CLOSED`, 7106 `OWNER_APPROVED` + closed 1 day ago + `FALL_THROUGH` + `PROPERTY_UNAVAILABLE`, 7107 `EXPIRED` buyer-stage (deadline 1 day ago, no transmittedAt), 7108 `EXPIRED` owner-stage (transmitted 3 days ago, owner deadline 1 day ago), 7109 `BUYER_REFUSED` modified 4 days ago (excluded), 7110 own-inventory `EXPIRED` on listing 108/mandate 1 (sent only, excluded from received); for agent 30 (received on listing 130): 7201 `EXPIRED` transmitted + owner deadline 1 day ago, 7202 `OWNER_REFUSED` transmitted + closed 1 day ago, 7203 `CLOSED_BY_ACCEPTANCE` transmitted + closed 2 days ago, 7204 `OWNER_APPROVED` closed 2 days ago + `DEAL_CLOSED`, 7205 `OWNER_APPROVED` closed 1 day ago + `FALL_THROUGH`, 7206 `EXPIRED` buyer-stage with no transmittedAt (must not be received), 7207 `BUYER_REFUSED` (must not be received), 7208 `WITHDRAWN` (must not be received). Use distinct numbers `OFF-2026-0007xx` and synthetic prices; no identity, contact or document of a real person.
  In the existing `HomeOfferEndpointTest`, rename the old exclusion cases to say they are older than the grace window (keeping their old-date fixtures) and add one `AC4 - an ended accepted deal in the window is shown` case setting `closed_at = UTC_TIMESTAMP() - INTERVAL 2 DAY` on 7002 with `OWNER_APPROVED` and asserting it appears in received.

- [ ] **Step 2: Run the tests and verify they fail.**
  Run: `cd modules/ndopify-server && mvn -Pfast test -Dtest='OfferStatusesTest,HomeEndedOfferEndpointTest,HomeEndedOfferWindowEndpointTest,HomeOfferEndpointTest'`
  Expected: FAIL — the new test classes' helpers/methods do not exist and the home read still excludes ended offers (new fixture rows are hidden).

- [ ] **Step 3: Implement the ending-date and window helper in `OfferStatuses`.** Replace the old `LIVE_SENT` / `LIVE_RECEIVED` sets (only the home read uses them) with `HOME_SENT` / `HOME_RECEIVED` and add the helpers (private helper for a status's ending date if useful):
  ```kotlin
  fun endedAt(offer: OfferEntity, now: Date): Date? {
      val status = status(offer, now)
      return when {
          status == OfferStatus.EXPIRED -> offer.ownerDeadline ?: offer.deadline ?: offer.expiredAt ?: offer.modifiedAt
          status == OfferStatus.BUYER_REFUSED -> offer.modifiedAt
          status == OfferStatus.WITHDRAWN -> offer.withdrawnAt ?: offer.modifiedAt
          status == OfferStatus.OWNER_REFUSED -> offer.closedAt ?: offer.modifiedAt
          status == OfferStatus.CLOSED_BY_ACCEPTANCE -> offer.closedAt ?: offer.modifiedAt
          status == OfferStatus.OWNER_APPROVED && offer.closedAt != null -> offer.closedAt
          else -> null
      }
  }

  fun shownOnHome(offer: OfferEntity, now: Date, endedDays: Long): Boolean {
      val ending = endedAt(offer, now) ?: return true
      val since = Date(now.time - Duration.ofDays(endedDays).toMillis())
      return !ending.before(since)
  }
  ```
  KDoc: `endedAt` names each outcome's ending date (owner deadline for an owner-stage expiry, buyer deadline for a buyer-stage one, refusal/withdrawal/closure date, `closedAt` for an ended accepted deal) and `shownOnHome` is inclusive; live statuses and late offers map through `status`.

- [ ] **Step 4: Widen the repository read.** In `OfferRepository`, replace `findReceivedByListingAgentId` with:
  ```kotlin
  @Query(
      """
      SELECT o FROM OfferEntity o
      WHERE o.listing.agent.id = :agentId
        AND o.mandate.agentId <> :agentId
        AND (o.status IN :statuses OR (o.status = :expired AND o.transmittedAt IS NOT NULL))
      ORDER BY o.id DESC
      """
  )
  fun findReceivedByListingAgentId(
      agentId: Long,
      statuses: Collection<OfferStatus>,
      expired: OfferStatus,
      page: Pageable,
  ): List<OfferEntity>
  ```
  KDoc: the home's received list from another agent's buyer, newest first; an expired offer is received only once it reached the owner (`transmittedAt`), a buyer-stage expiry is never the listing agent's to see.

- [ ] **Step 5: Add the setting and wire `OfferService.home`.** In `application.yml` under `ndopify.offer` add:
  ```yaml
          home:
              ended-days: 3                  # Ended offers stay on the agent home this many days after their ending date
  ```
  In `OfferService` constructor add `@param:Value("\${ndopify.offer.home.ended-days}") private val homeEndedDays: Long` (import `org.springframework.beans.factory.annotation.Value`). Replace `home` body with:
  ```kotlin
  @Transactional
  fun home(agentId: Long): SearchAgentOffersResponse {
      offerAccess.ensureIsHomeAgent(agentId)
      val now = Date(clock.millis())
      val page = OffsetLimitPageRequest(0, HOME_LIMIT)
      val sent = dao.findByMandateAgentIdAndStatusInOrderByIdDesc(agentId, OfferStatuses.HOME_SENT, page)
          .filter { OfferStatuses.shownOnHome(it, now, homeEndedDays) }
      val received = dao.findReceivedByListingAgentId(
          agentId,
          OfferStatuses.HOME_RECEIVED,
          OfferStatus.EXPIRED,
          page,
      ).filter { OfferStatuses.shownOnHome(it, now, homeEndedDays) }
      return SearchAgentOffersResponse(received = summaries(received), sent = summaries(sent))
  }
  ```
  Update `home` KDoc: it returns the caller's live offers and every ended outcome whose ending date is within the configured window (default 3 days), summaries only, newest first; expired received only when transmitted; own-inventory sent only; the read keeps its 400/401/403/tenant guarantees. Update `OfferService`'s class/companion comments that call `LIVE_SENT` / `LIVE_RECEIVED` if any.

- [ ] **Step 6: Run the tests and verify they pass.**
  Run: `cd modules/ndopify-server && mvn -Pfast test -Dtest='OfferStatusesTest,HomeEndedOfferEndpointTest,HomeEndedOfferWindowEndpointTest,HomeOfferEndpointTest,OfferRepositoryTest,SearchOfferEndpointTest,GetOfferLinkEndpointTest'`
  Expected: PASS. Then `cd modules/ndopify-server && mvn test-compile` for ktlint; run `mvn verify` before the task commit if MySQL/SMTP are available.

- [ ] **Step 7: Commit.**
  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server \
    modules/ndopify-server/src/main/resources/application.yml \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server \
    modules/ndopify-server/src/test/resources/db/test/offer/HomeEndedOffer.sql
  git commit -m "feat(server): keep ended offers on the home for the grace window" -m "Refs #724"
  ```

### Task 2: Partner Central view maps every ended outcome after live cards

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferLabels.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeControllerTest.kt`

**Interfaces:**
- Consumes: `SearchAgentOffersResponse`, `OfferSummary` (`status`, `closedAt`, `closeReason`, `fallThroughReason`, `deadline`, `ownerDeadline`, `ownerDecidedAt`, `modifiedAt`), `OfferRules.tag`, `OfferRules.receivedTag`, `OfferRules.ended`, `OfferRules.fellThrough`, `OfferRules.fallThroughLabel`, `MandateLabels.price`, `TenantFormatter`.
- Produces:
  - `OfferLabels.closeReasonText(reason: OfferCloseReason): String` — `BUYER_ACCEPTED_OTHER_OFFER` → `votre client a accepté une autre offre`, else `fermée par l'acceptation d'une autre offre`; `ReceivedOfferViews` delegates to it (delete its private copy).
  - `HomeOfferViews.of(...)` rendering every live and ended `OfferSummary` returned by the server: live cards first in their existing rank order, then ended cards, with `tag` and `facts` per outcome; received ended cards only for `EXPIRED`, `OWNER_REFUSED`, `CLOSED_BY_ACCEPTANCE` and ended `OWNER_APPROVED` (anything else received is ignored).

- [ ] **Step 1: Write the failing view tests.** In `HomeOfferViewsTest`, replace `only live rows are rendered` with AC-named cases and add the outcome table:
  - `AC1 - ended offers follow live cards in their group` — a sent list with a live `DRAFT` and ended `EXPIRED`/`BUYER_REFUSED`/`OWNER_REFUSED`/`WITHDRAWN`/`CLOSED_BY_ACCEPTANCE`/closed `OWNER_APPROVED`/fallen-through `OWNER_APPROVED`; assert live draft first, all ended after it, ordered most recent first among ended, each keeping its link (`/offers/{id}`; received `/mandates/{listingMandateId}/offers-received/{id}` with missing-listing fallback `/offers/{id}`), title and context.
  - `AC2 - every ended outcome keeps its existing pill and date line on Envoyées` — assert each sent outcome's `tag` equals `OfferRules.tag(status)` (with `closed`/`fallThrough` flags on ended `OWNER_APPROVED`) and `facts`:
    `BUYER_REFUSED` → `refusée le <date>`; `EXPIRED` buyer-stage → `expirée le <deadline>`; `OWNER_REFUSED` → `refusée le <ownerDecidedAt ?: modifiedAt>`; `WITHDRAWN` → `retirée le <modifiedAt>`; `CLOSED_BY_ACCEPTANCE` → `fermée le <closedAt ?: modifiedAt>`; ended closed `OWNER_APPROVED` → `clôturée le <closedAt>` with `Clôturée`/`success`; fallen-through `OWNER_APPROVED` → `Sans suite le <closedAt>` with `Annulée`/`error`.
  - `AC2 - every ended outcome keeps its existing pill and date line on Reçues` — assert each received outcome: `EXPIRED` owner-stage → `Expirée`/`warning` and `expirée le <ownerDeadline>`; `OWNER_REFUSED` → `Refusée`/`neutral` and `refus le <ownerDecidedAt ?: modifiedAt>`; `CLOSED_BY_ACCEPTANCE` → `Refusée`/`neutral` and `<closeReasonText> · fermée le <closedAt ?: modifiedAt>` (both reasons); ended closed `OWNER_APPROVED` → `Clôturée`/`success` and `clôturée le <closedAt>`; fallen-through `OWNER_APPROVED` → `Annulée`/`error` and `sans suite le <closedAt> · <fallThroughLabel>`. Assert a received `BUYER_REFUSED`, `WITHDRAWN` or buyer-stage `EXPIRED` is ignored (empty cards).
  - `AC3 - live cards keep their existing order ahead of ended cards` — keep the two existing rank/date tests green (live ranks unchanged) and add a mixed case asserting all live ranks (received `WITH_AGENT`, `WITH_OWNER`, `OWNER_APPROVED` live; sent `DRAFT`, `OWNER_APPROVED` live, own `BUYER_SIGNED`, other `BUYER_SIGNED`, `AWAITING_BUYER`, `WITH_AGENT`, `WITH_OWNER`) precede every ended card.
  - `AC8 - the ended date lines use the tenant formatter` — compare a date/amount against `TenantFormatter.date(...)` and `MandateLabels.price(...)` (no hard-coded pattern or `FCFA` in the test's source expectation? use the formatter in expectations, as the existing tests do).
  In `ReceivedOfferViewsTest`, add a test delegating closure wording: a `CLOSED_BY_ACCEPTANCE` row still reads `fermée par l'acceptation d'une autre offre · fermée le …` / `votre client a accepté une autre offre · fermée le …` from `OfferLabels.closeReasonText`.
  In `HomeControllerTest`, update the KDoc/test name of the offers group to "Offres (live and ended offers)" and add `ended offers count toward the home count` returning a response with a live sent card and an ended received card; assert `offers.count == 2`, `liveOfferCount == 2`, both rendered and the listing read covers both listing ids.

- [ ] **Step 2: Run the tests and verify they fail.**
  Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest='HomeOfferViewsTest,ReceivedOfferViewsTest,HomeControllerTest'`
  Expected: FAIL — ended offers are filtered out and `OfferLabels.closeReasonText` does not exist.

- [ ] **Step 3: Add the shared closure wording.** In `OfferLabels` add KDoc'd `closeReasonText(reason: OfferCloseReason): String` with the two exact strings; in `ReceivedOfferViews` replace its private `closeReasonText` with calls to `OfferLabels.closeReasonText` and remove the duplicate.

- [ ] **Step 4: Extend the home view.** In `HomeOfferViews`:
  - Add `ENDED_RANK = 4`; keep live ranks unchanged (`received`: 0 `WITH_AGENT`, 1 `WITH_OWNER`, 2 `OWNER_APPROVED`; `sent`: 0 `DRAFT`, 1 own-inventory `BUYER_SIGNED`, 2 `OWNER_APPROVED`, 3 `BUYER_SIGNED` other / `AWAITING_BUYER` / `WITH_AGENT` / `WITH_OWNER`).
  - Treat `BUYER_REFUSED`, `OWNER_REFUSED`, `WITHDRAWN`, `EXPIRED`, `CLOSED_BY_ACCEPTANCE` and `OWNER_APPROVED` with `closedAt != null` as ended; `receivedRank` returns `ENDED_RANK` only for `EXPIRED`, `OWNER_REFUSED`, `CLOSED_BY_ACCEPTANCE` and ended `OWNER_APPROVED`; `sentRank` returns `ENDED_RANK` for every ended status. Keep `rankOrder` (`rank`, then `modifiedAt` desc, then `id` desc) so live cards precede ended cards.
  - Build `tag` via `OfferRules.tag` with `forListing = received`, `closed` for ended accepted deals and `fallThrough` for fallen-through deals (so received owner refusal is neutral and sent owner refusal warning; ended accepted closed *Clôturée* success, fallen-through *Annulée* error; other statuses keep `OfferRules.tag`/`receivedTag`).
  - Build `receivedFacts` for ended outcomes: `expirée le ${date(ownerDeadline ?: deadline ?: modifiedAt)}`; `refus le ${date(ownerDecidedAt ?: modifiedAt)}`; `${OfferLabels.closeReasonText(closeReason)} · fermée le ${date(closedAt ?: modifiedAt)}`; ended accepted closed `clôturée le ${date(closedAt ?: modifiedAt)}`; fallen through `sans suite le ${date(closedAt ?: modifiedAt)} · ${OfferRules.fallThroughLabel(fallThroughReason)}`; keep the live branches unchanged for live statuses (including live `OWNER_APPROVED` `acceptée le … · sous offre`).
  - Build `sentFacts` for ended outcomes: `BUYER_REFUSED` `refusée le ${date(modifiedAt)}`; `EXPIRED` `expirée le ${date(ownerDeadline ?: deadline ?: modifiedAt)}`; `WITHDRAWN` `retirée le ${date(modifiedAt)}`; `OWNER_REFUSED` `refusée le ${date(ownerDecidedAt ?: modifiedAt)}`; `CLOSED_BY_ACCEPTANCE` `fermée le ${date(closedAt ?: modifiedAt)}`; ended accepted closed `clôturée le ${date(closedAt ?: modifiedAt)}`; fallen through `Sans suite le ${date(closedAt ?: modifiedAt)}`; keep existing live branches unchanged and check ended accepted before the live `OWNER_APPROVED` branch.
  - Update KDoc of `HomeOfferView`, `HomeOffersView` and `HomeController` from "live offers" to offers shown (live and ended). No controller logic change: `HomeOffersView.count` already counts every card and `liveOfferCount` carries it unchanged.

- [ ] **Step 5: Run the tests and verify they pass.**
  Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest='HomeOfferViewsTest,ReceivedOfferViewsTest,HomeControllerTest'`
  Expected: PASS.

- [ ] **Step 6: Commit.**
  ```bash
  git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferView.kt \
    modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViews.kt \
    modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferLabels.kt \
    modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt \
    modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViewsTest.kt \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeControllerTest.kt
  git commit -m "feat(npc): render ended offer cards on the home" -m "Refs #724"
  ```

### Task 3: Home template, approved copy and template/accessibility tests

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/index.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`

**Interfaces:**
- Consumes: `HomeOffersView` from Task 2 (received/sent lists include ended cards), `liveOfferCount`, existing `[data-home-offers-*]` hooks and `.offer-row` markup.
- Produces: the server-rendered *Offres* section with the approved intro copy *Les négociations reçues et envoyées. Les offres terminées restent visibles 3 jours après leur fin.* and every card from `offers.received` / `offers.sent` rendered after the template's live order (the view already orders them).

- [ ] **Step 1: Write the failing template tests.** In `HomeTemplateTest` add:
  - `AC1 - ended offer cards render after live cards with their link, pill and date` — stub a response with a live received and a live sent card plus ended cards on both sides (`EXPIRED`, `OWNER_REFUSED`, `CLOSED_BY_ACCEPTANCE`, closed and fallen-through `OWNER_APPROVED` received; `BUYER_REFUSED`, `EXPIRED`, `WITHDRAWN`, `OWNER_REFUSED`, `CLOSED_BY_ACCEPTANCE`, closed and fallen-through `OWNER_APPROVED` sent). Assert the groups' cards in document order: every live card before every ended card; assert the ended card's linked `Offre n° …` title and href (`/mandates/301/offers-received/…` vs `/offers/…`), `.status-tag` text/class, `.offer-row__facts` text and `.offer-row__context` text for representative outcomes from AC2; assert the old intro sentence is absent.
  - `AC5 - the intro copy names the 3-day grace and the triage count counts live and ended cards` — existing `the live offers section` updated: assert the section text contains `Les négociations reçues et envoyées. Les offres terminées restent visibles 3 jours après leur fin.` (normalizing the non-breaking space) and the count link reads the total number of cards (e.g. 2 live + 3 ended = `5` `offres à suivre`, singular when 1); assert section order after mandates and before visits.
  - `AC3 - live-only state keeps its existing wording and ended-only keeps the section and count` — with only ended cards in both groups, assert the section, both groups and the count render; with empty response, assert no section and no count; keep `home offers unavailable` asserting the error alert and no group/count.
  - `AC8 - ended cards are semantic, named and carrier-word statuses` — assert group headings are `h3`, each card has a real `.offer-row__title a` with visible title text and no colour-only status (the pill contains its word), and the rendered facts/dates use `TenantFixtures.FORMATTER` output with no hard-coded `FCFA` pattern in the assertions where a tenant format is expected.

- [ ] **Step 2: Run the tests and verify they fail.**
  Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest='HomeTemplateTest'`
  Expected: FAIL — the template still reads the old *Les négociations en cours…* copy and the old assertions miss ended cards.

- [ ] **Step 3: Update the template.** In `templates/index.html`: replace the *Offres* intro paragraph with
  ```html
  <p>Les négociations reçues et envoyées. Les offres terminées restent visibles 3 jours après leur&nbsp;fin.</p>
  ```
  update the section comment (currently says an ended offer never appears) to say every ended outcome within the configured default 3-day grace stays after live cards with its existing pill/date, *Reçues* carries only received endings, own inventory appears only in *Envoyées*, and `N offre(s) à suivre` counts every card shown. Keep the existing group/card markup and classes unchanged so the CSS matches the approved prototype; no new CSS, component or token.

- [ ] **Step 4: Run the tests and verify they pass.**
  Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest='HomeTemplateTest,HomeControllerTest,HomeOfferViewsTest,BundledAssetsTest'`
  Expected: PASS.

- [ ] **Step 5: Commit.**
  ```bash
  git add modules/ndopify-partner-central/src/main/resources/templates/index.html \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt
  git commit -m "feat(npc): state the 3-day ended-offer grace on the home" -m "Refs #724"
  ```

### Task 4: Pin the untouched e-signature expired/closed states (AC7)

**Files:**
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignViewsTest.kt`
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt`

**Interfaces:**
- Consumes: `OfferSignViews.build(...)`, `OfferStatus.EXPIRED`, `OfferStatus.WITHDRAWN`, refused and closed fixtures, existing `OfferSignView.step` constants (`STEP_EXPIRED`, `STEP_OWNER_EXPIRED`, `STEP_WITHDRAWN`, `STEP_REFUSED`, `STEP_OWNER_CLOSED`, `STEP_BUYER_CLOSED`).
- Produces: no production change; AC7 regression tests.

- [ ] **Step 1: Add the failing/pinning tests.** In `OfferSignViewsTest` add `AC7 - expired and closed links keep their states with no action`: assert `OfferStatus.EXPIRED` (buyer and owner-stage, both roles) maps to `STEP_EXPIRED` / `STEP_OWNER_EXPIRED`, `WITHDRAWN` to `STEP_WITHDRAWN`, `OWNER_REFUSED`/`BUYER_REFUSED` to the refused steps, and `CLOSED_BY_ACCEPTANCE` to `STEP_BUYER_CLOSED` / `STEP_OWNER_CLOSED`, with no `contentHash`/`term` data on those views (`view.terms`/`view.contentHash` null as the existing fixtures assert). In `OfferSignTemplateTest` add `AC7 - expired and closed pages show no action` rendering the expired and closed views (both buyer and owner) and asserting each has its state title, no `[data-offer-sheet]`, no `form[data-offer-sign-form]`, no `[data-offer-owner-form]`, and no sign/refuse/approve button; render the expired view and assert `Délai de signature dépassé` or the owner-expired sentence and no `@`/phone/contact.

- [ ] **Step 2: Run the tests and verify they pass on the unchanged production code.**
  Run: `cd modules/ndopify-esignature && mvn -Pfast test -Dtest='OfferSignViewsTest,OfferSignTemplateTest'`
  Expected: PASS (they pin the existing states; if any fails, stop and report the regression rather than changing esignature).

- [ ] **Step 3: Commit.**
  ```bash
  git add modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignViewsTest.kt \
    modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt
  git commit -m "test(esignature): pin the expired and closed offer links" -m "Refs #724"
  ```

### Task 5: Verify the whole change

**Files:** none (verification only).

- [ ] **Step 1: Run the server suite.** `cd modules/ndopify-server && mvn verify` (local MySQL + SMTP required). The new endpoint/unit tests pass and existing offer/mandate tests stay green; ktlint and the coverage gate pass.
- [ ] **Step 2: Run the Partner Central suite.** `cd modules/ndopify-partner-central && mvn verify`. The view/controller/template/client tests pass, ktlint/coverage pass, and the page-script tests stay green.
- [ ] **Step 3: Run the e-signature suite.** `cd modules/ndopify-esignature && mvn verify`.
- [ ] **Step 4: Walk the home with JavaScript off.** Signed in as an agent with live and ended offers of each outcome, open `/` at 390, 768 and 1440 px: *Offres* sits between *Mandats proposés* and *Visites*; live cards come first, ended cards after them in *Reçues* / *Envoyées* with the pills and dates of AC2; the intro copy names the 3-day grace; the triage count equals the number of cards shown; an ended-only home shows the section and count; an empty read hides both; a failed read shows the alert and no group; no horizontal scroll. Confirm the e-signature expired/closed link stays actionless.
- [ ] **Step 5: Confirm the records.** The approved prototype at `https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/index.html`, the story's AC1–AC8 and the rendered page agree; no mandate-page file changed.

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so the checks are `manual` with the reason no runner runs them, except AC7 which the existing e-signature tests pin. Run these on TEST after deployment with a signed-in verified agent and a browser (and a curl call for AC4/AC6); the approved prototype path is given for the screen checks.

```yaml
- ac: AC1
  type: manual
  title: Ended offers within the 3-day window appear after live cards on the home
  expect:
    - On the Espace agent home, *Reçues* and *Envoyées* show every live card first, then the ended cards within the 3-day window, each with its existing pill, date line, linked number and compact price, buyer-property context, and link to its offer page.
    - A sent ended offer links to /offers/{id}; a received ended offer links to /mandates/{listingMandateId}/offers-received/{id} (or /offers/{id} when its listing cannot be read).
  note: no runner on — the profile configures no qa.ui; needs a signed-in verified agent with live and ended offers and a browser at 390/768/1440 px with JavaScript disabled.
  prototype: docs/prototype/partner-central/v2/index.html

- ac: AC2
  type: manual
  title: Every ended outcome gets the window with its existing pill and date wording
  expect:
    - Expired shows Expirée warning and expirée le <date>; buyer-refused shows Refusée par votre client warning and refusée le <date>; owner-refused shows Refusée warning (Envoyées) or neutral (Reçues) with refusée le / refus le <date>; withdrawn shows Retirée neutral and retirée le <date>; closed by another acceptance shows Refusée neutral and fermée le <date> (Envoyées) or fermée par l'acceptation d'une autre offre · fermée le <date> (Reçues); closed accepted deal shows Clôturée success and clôturée le <date>; fallen-through shows Annulée error and Sans suite le <date> (Envoyées) or sans suite le <date> · <reason> (Reçues).
    - Reçues never shows a buyer refusal, a withdrawal or a buyer-stage expiry; an own-inventory offer shows once only in Envoyées; an ending older than 3 days is absent.
  note: no runner on — the profile configures no qa.ui; needs offers in every ended state on both sides in TEST and a browser check.
  prototype: docs/prototype/partner-central/v2/index.html

- ac: AC3
  type: manual
  title: Live offers keep their existing order and wording ahead of ended cards
  expect:
    - With both live and ended offers in a group, live cards keep their existing order, pills, date lines and links, followed by the in-window ended cards (most recent first); the empty and unavailable states are unchanged.
  note: no runner on — the profile configures no qa.ui; needs both live and ended offers in the same group and a browser check.
  prototype: docs/prototype/partner-central/v2/index.html

- ac: AC4
  type: manual
  title: The grace window defaults to 3 days and is configurable
  expect:
    - GET /v1/offers/home?agent-id=<id> returns ended offers whose ending date is 1-2 days ago and omits one 4 days ago; an ending exactly 3 days ago is included.
    - With ndopify.offer.home.ended-days set to another value on TEST, the boundary follows that value; an expired offer uses its deadline, a refused/withdrawn/closed one its refusal/withdrawal/closure date.
  note: no runner on — the profile configures no qa.api; the 3-day default, ending-date rules and inclusive boundary are also covered by OfferStatusesTest and the endpoint tests. Needs a curl call and a TEST config override.

- ac: AC5
  type: manual
  title: The home section copy and triage count include the ended grace
  expect:
    - The Offres section stays between Mandats proposés and Visites, renders only the groups with cards, and its intro reads Les négociations reçues et envoyées. Les offres terminées restent visibles 3 jours après leur fin.
    - The triage header shows N offre(s) à suivre counting every card shown (live + ended), linking to #home-offers-title; an ended-only home still shows the section and count; a successful empty hides both; a failed read shows the error alert with no group and no count.
  note: no runner on — the profile configures no qa.ui; needs a browser with closed/empty/failed-read conditions.
  prototype: docs/prototype/partner-central/v2/index.html

- ac: AC6
  type: manual
  title: The server home read keeps its access, tenant and summary guarantees
  expect:
    - GET /v1/offers/home without agent-id or with a blank agent-id returns 400 HTTP_MISSING_PARAMETER named agent-id; without a token it returns 401 AUTH_UNAUTHORIZED; another agent's id returns 403 MANDATE_ACCESS_DENIED; an admin may read any.
    - Another tenant sees only its own offers; the JSON carries no terms, document ids/paths/URLs, contact details or signature evidence; expired received offers are only those that reached the owner.
  note: no runner on — the profile configures no qa.api; needs curl with valid/anonymous/other-agent tokens and a tenant-2 account, also pinned by HomeEndedOfferEndpointTest and HomeOfferEndpointTest.

- ac: AC7
  type: covered
  title: The e-signature link keeps its expired and closed states with no action
  note: OfferSignViewsTest and OfferSignTemplateTest pin the expired/refused/withdrawn/closed views with no form, sheet or action; this story changes no e-signature production code or server status, so the deployed environment cannot change the state mapping.

- ac: AC8
  type: manual
  title: Ended offer cards stay mobile, keyboard, contrast and French formatted
  expect:
    - At 390, 768 and 1440 px the home has no horizontal scroll, headings and groups follow document order, card links and pills are keyboard reachable with visible focus, and each status pill carries its word.
    - Every date and amount shown on ended cards comes from the tenant formatter (short money, tenant date format), the UI is French, and no currency symbol or date pattern is hard-coded.
  note: no runner on — the profile configures no qa.ui; needs a browser at the three widths with keyboard walking, also pinned by HomeTemplateTest and HomeOfferViewsTest.
  prototype: docs/prototype/partner-central/v2/index.html
```
