# The Agent Home Lists Its Live Offers — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #555 · **Epic:** #513 (PRD-001) · **Blocked by:** none

**Goal:** The *Espace agent* shows one **Offres** section between *Mandats proposés* and *Visites*: the live offers
another agent's buyer made on the agent's listings (*Reçues*), then the agent's own live offers (*Envoyées*), each a
bordered card that opens its offer page. An ended offer stays on its mandate; the section is absent when nothing runs
and shows an error when the read fails.

**Architecture:**
- `ndopify-dto` adds one response type, `SearchAgentOffersResponse`, carrying the two summary lists. It is additive and
  released before the server and the web app build against it.
- `ndopify-server` adds `GET /v1/offers/home?agent-id=`, the agent's own read. `OfferStatuses` gains the home's live
  sets, `OfferRepository` two newest-first queries, `OfferService.home` maps the summaries (buyer name, signatures,
  the current/late status), and `OfferAccessService` forces the caller's own agent id (admin reads any). The read is
  tenant-scoped and carries no terms, documents, paths or contact details.
- `ndopify-partner-central` adds `NdOfferClient.home`, a pure `HomeOfferViews` model (order, badge, date line,
  buyer · property, link), the `HomeController` read and model attributes, and the `templates/index.html` section with
  the triage count. The approved prototype is ported into the standing `src/main/html/v2/` prototype first, then into
  the production template and CSS.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, MySQL 8, Thymeleaf 3, JUnit 5 with `kotlin.test`,
mockito-kotlin, `MockRestServiceServer`, `MockMvc` with jsoup, esbuild for the module's CSS bundle.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/555 — the enriched story (its *Enrichment*, *Acceptance
criteria*, *Assumptions*) is the design artifact. Product input: `docs/prd/001-offer-process/README.md` §6. The
approved prototype (2026-12-06, committed with this plan) is the baseline to port, never to redesign:
`docs/prd/001-offer-process/prototype/agent-home.html` and its `README.md` #555 record.

**Prerequisite — #516.** #514, #515 and #516 are merged: the offer statuses, the handoff and the owner's answer are the
contract this plan reads. #517, #518, #519, #550 and #552 are not prerequisites: the home reads offer statuses
directly, and an `AWAITING_BUYER` past its deadline is filtered here rather than by the expiry job.

**Prerequisite — shared-code release.** Task 2's `SearchAgentOffersResponse` must be merged into `main` and released
by `ndopify-dto-main.yml`, then `<ndopify-dto.version>` bumped, before the server and the web app build against it
(`modules/ndopify-dto/CLAUDE.md` › *Versioning and Release*). A shared-code release is not a `blockedBy` story link.

## File Structure

- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/SearchAgentOffersResponse.kt` — new: the home's
  two summary lists. No other DTO change.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/`:
  - `domain/OfferStatuses.kt` — the live search-side and received-side sets;
  - `dao/OfferRepository.kt` — the two newest-first queries;
  - `service/OfferAccessService.kt` — the home read's caller check;
  - `service/OfferService.kt` — `home(agentId)`;
  - `endpoint/OfferEndpoints.kt` — `GET /home`;
  - `modules/ndopify-server/CLAUDE.md` — the offer domain line names the home read (DOC-3).
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/`:
  - `client/ndopify/NdOfferClient.kt` — `home(agentId)`;
  - `ui/offer/OfferRules.kt` — the B-side badge for `WITH_AGENT` / `WITH_OWNER`;
  - `ui/offer/HomeOfferView.kt`, `ui/offer/HomeOfferViews.kt` — new: the pure home card model and its order, copy and
    link rules;
  - `ui/offer/ReceivedOfferViews.kt` — its badge delegates to the shared B-side rule;
  - `ui/home/HomeController.kt` — the read, the listings/location join and the model attributes;
  - `modules/ndopify-partner-central/CLAUDE.md` — the `/` page row names the offers section.
- `modules/ndopify-partner-central/src/main/resources/templates/index.html` — the section and the triage count.
- `modules/ndopify-partner-central/src/main/assets/css/home.css` — the home offer group rhythm and card inset.
- `modules/ndopify-partner-central/src/main/html/v2/index.html`, `assets/css/home.css`,
  `assets/js/partner-central.js`, `README.md` — the standing prototype gets the approved screen.
- Tests: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/HomeOfferEndpointTest.kt`
  (new); `modules/ndopify-server/src/test/resources/db/test/offer/OfferEndpoint.sql` and
  `OfferReceivedEndpoint.sql` (fixtures only if a status/edge is missing);
  `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClientTest.kt`,
  `ui/offer/HomeOfferViewsTest.kt` (new), `ui/offer/ReceivedOfferViewsTest.kt`, `ui/home/HomeControllerTest.kt`,
  `ui/home/HomeTemplateTest.kt`.

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC-1, AC-2 | Task 5 `HomeOfferViewsTest` (title, badge, date line, context, links); Task 7 `HomeTemplateTest` (section after *Mandats proposés* and before *Visites*, groups, card anatomy) |
| AC-3, AC-4 | Task 3 `HomeOfferEndpointTest` (`sent` and `received` sets, own inventory excluded, newest first); Task 5 `HomeOfferViewsTest` (the rank order within each group) |
| AC-5 | Task 3 `HomeOfferEndpointTest` (`excludes an ended offer`, `excludes an offer past its deadline`); Task 5 `HomeOfferViewsTest` (only live rows rendered) |
| AC-6 | Task 6 `HomeControllerTest` (`liveOfferCount`, `0` on failure); Task 7 `HomeTemplateTest` (the count's link and singular/plural) |
| AC-7 | Task 6 `HomeControllerTest` (empty read); Task 7 `HomeTemplateTest` (no section, no count) |
| AC-8 | Task 6 `HomeControllerTest` (failed read → unavailable); Task 7 `HomeTemplateTest` (the alert, no group) |
| AC-9 | Task 3 `HomeOfferEndpointTest` (`requires agent-id`, `refuses another agent`, `refuses an anonymous caller`, `another tenant`, `never carries the terms`) |
| AC-10 | Task 5 `HomeOfferViewsTest` (a missing listing keeps the card, drops the property); Task 6 `HomeControllerTest` (a failed listings read still renders the offers) |
| AC-11 | Task 7 `HomeTemplateTest` (semantic headings, link, pill word); Task 8 manual walk at 390/768/1440 px, JS off |
| AC-12 | Task 5 `HomeOfferViewsTest` (`TenantFormatter` dates and compact money); Task 7 `HomeTemplateTest` (French copy, no hard-coded `FCFA`) |

## Global Constraints

- **Modules:** `modules/ndopify-dto` (new response type, released first), `modules/ndopify-server`,
  `modules/ndopify-partner-central`. `ndopify-esignature`, `ndopify-web` and `ndopify-web-core` are untouched;
  `DESIGN.md` is untouched.
- **SOC-1, SOC-2, SOC-4:** the live sets stay in the server's `OfferStatuses`; the session's friendlier sets are
  derived from the returned lists, never re-declared; the view rules live in `ui/offer/`; `HomeController` only joins
  reads. No new layer, service or controller.
- **DRY-1, DRY-4, DRY-5:** one status → badge mapping (extend `OfferRules`, delegate the received thread to it); one
  compact-money path (`MandateLabels.price` / `TenantFormatter`); one date path (`TenantFormatter`); the shared
  response type lives in `ndopify-dto`, never copied.
- **KISS-1, KISS-5, YAGNI-1, YAGNI-2:** one new endpoint, one new DTO type, one pure view; no new status, field,
  configuration key, job, notification or client; no folding or pagination UI; the home reads at most 100 per group.
- **TDD-1, TDD-2, TDD-3, TDD-7:** each new behaviour starts with a failing test through the public surface (the
  endpoint, the client's URL, the pure view, `MockMvc`, the rendered template). `kotlin.test` assertions;
  mockito-kotlin; `MockRestServiceServer`; a test name states the behaviour.
- **DOC-2, DOC-3:** the new endpoint, service, repository queries and view carry KDoc (error order, live sets, why a
  late offer is left out); `modules/ndopify-server/CLAUDE.md` and `modules/ndopify-partner-central/CLAUDE.md` change
  in the same PR, within their 300-line budgets.
- **BIND-1, API-1, API-3, API-4, API-5, API-7:** the change is additive — one new response type and one new endpoint;
  existing request/response types are untouched. Error codes keep their identifiers and checked order
  (`400 HTTP_MISSING_PARAMETER` on `agent-id`, `401 AUTH_UNAUTHORIZED`, `403 MANDATE_ACCESS_DENIED`). The shared type
  is released before use; the read is bounded at 100 per group.
- **AUTH-1, AUTH-2, AUTH-3, AUTH-4, AUTH-7:** the endpoint is authenticated by default; only the caller's own agent
  id may be read (an admin may read any), another agent is refused without confirming the agent's existence; the
  refusal is tested.
- **TEN-1, TEN-2, TEN-6:** the offer and its mandate/listing are tenant-scoped `@TenantId` rows; the read runs inside
  the request's tenant context; the endpoint test runs a second tenant and proves it sees only its own offers.
- **SEC-1, SEC-4, SEC-5:** `agent-id` is validated as present and numeric; the summaries carry no term, document id,
  path, URL, contact detail, signature IP, user agent or salt; logs name the agent id and the failure, never the
  offers' content. A refusal writes nothing (this is a read).
- **WEB-1, WEB-2, WEB-3, WEB-5:** the section is server-rendered; the script only enhances; the phone layout is the
  design; every date is the tenant's and every amount is the tenant's compact money; the UI is French.
- **A11Y-1, A11Y-2, A11Y-4, A11Y-6:** a section heading, group headings, a real link carrying the offer number and
  price, the status pill carrying its word (never colour alone), the 44 px target, no heading level skipped.
- **DS-1, DS-2, DS-3, DS-5:** the approved prototype is ported, not redesigned; the card reuses the visit card's
  border/surface/padding and the shipped `.offer-row` anatomy; empty, error and partial states are designed; no new
  token, hex, size or component.
- **OPS-1, OPS-4, OPS-5:** the endpoint is a bounded read with the existing `RestClient` timeouts; the home keeps its
  virtual-thread waves; a failed offer read degrades only the section, a failed listings read only the property line.
- **PRIV-2, PRIV-6, PRIV-7, PRIV-13, PRIV-19:** the rows show the buyer's name, the property type/place, the offer
  number, the short price, the status and one date — no contact detail, document or evidence; fixtures are synthetic.

## Review Focus

1. **Two live sets drift.** The server's `LIVE_SENT` / `LIVE_RECEIVED` and the view's rank/date rules must agree on
   which offers the home may show; an ended offer must never reappear as a card. Pinned by Task 3's endpoint tests and
   Task 5's rank tests.
2. **The own-inventory offer doubles.** An offer where the agent is both A and B appears once, in *Envoyées*, never in
   *Reçues*. The server query excludes it from the received list; the view does not re-add it. Pinned by Task 3's
   `an own-inventory offer is sent only`.
3. **A late offer.** An `AWAITING_BUYER` past its deadline reads `EXPIRED` before the expiry job writes it; the home
   must leave it out, not show an expired card. Pinned by Task 3's `excludes an offer past its deadline`.
4. **Another agent's pipeline.** A hand-edited `agent-id` must not read another agent's offers; the server forces the
   caller's agent id (an admin may read any). Pinned by Task 3's `refuses another agent` and `another tenant`.
5. **The count collides with the mandates count.** The existing home `offerCount` is the mandates-proposed count; the
   new *offres à suivre* count is `liveOfferCount`, hidden when zero. Pinned by Task 6 and Task 7.
6. **A failed read becomes an empty list.** The failed offer read must render the section's error, not an empty
   section; the failed listings read must keep every card and drop only the property line. Pinned by Task 6's
   `offers unavailable` / `listings unavailable` and Task 7's template test.
7. **The prototype is redesigned.** The port must keep the approved card anatomy, order, labels and count; a new
   component, token or one-off styling is a deviation to raise, not a design decision. Pinned by Task 1 and Task 7.
8. **The contract moves in the wrong order.** The DTO type is released before the server and the web app build against
   it; the root version is bumped after the release. Pinned by Task 2's release gate.
9. **A read storm.** The home adds one offers read and one listings read, bounded at 100; both join the existing
   parallel waves and stay on the request thread for the model. Pinned by Task 6 and the existing home tests.

---

### Task 1: Port the approved screen into the standing v2 prototype

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/index.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/home.css`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/agent-home.html` (the eight sample cards, the count,
  the copy) and its README #555 record.
- Produces: `v2/index.html?offers=empty` and `v2/index.html?offers=unavailable` (one parameter, two values, the
  page's existing query-parameter convention): the default shows the section after *Mandats proposés* and before
  *Visites* with *Reçues* and *Envoyées*, the count *8 offres à suivre*, and the same card anatomy as the approved
  screen. `v2/README.md` records #555. No production markup yet.

- [ ] **Step 1: Read the approved screen.** Open `docs/prd/001-offer-process/prototype/agent-home.html` at `default`,
  `received`, `sent`, `empty` and `unavailable`, and its README #555 record. Note the approved card order, labels,
  date lines, context line and the count.
- [ ] **Step 2: Add the section to `v2/index.html`.** After the *Mandats proposés* `</section>` and before the
  *Visites* section, add the *Offres* section with the approved heading, intro, error alert, `Reçues` and `Envoyées`
  groups and eight sample cards (3 received, 5 sent). Add a `data-home-count="deals"` item to the triage header,
  linking `#home-offers-title`, with the singular/plural copy. Keep the approved sample numbers, prices, names,
  dates, status labels and tones exactly.
- [ ] **Step 3: Add the prototype switch.** In `v2/assets/js/partner-central.js`, follow the page's existing
  `?assignments=` / `?mandates=` pattern: `?offers=empty` removes the section and the count; `?offers=unavailable`
  shows the section's error alert and no group, with the count hidden. The default renders the full section without
  JavaScript; the switch only reveals an alternate state.
- [ ] **Step 4: Add the CSS.** In `v2/assets/css/home.css`, add the approved `.home-offers__title`, the group rhythm
  (`> * + *`), the home `.offer-row` inset and the count/label rules the approved screen uses; reuse the existing
  `home-intro__counts` and the shipped `.offer-row` card. No new token, colour or size.
- [ ] **Step 5: Record it.** Add the #555 row to `v2/README.md`: the section, the two groups, the live-only rule, the
  count, the empty/unavailable states, the ported source, and that no new component or token was added.
- [ ] **Step 6: Verify.** Open `v2/index.html` (default) and each `?offers=` state at 390, 768 and 1440 px, with and
  without JavaScript: the section sits between *Mandats proposés* and *Visites*, the cards keep the approved look,
  the count is right, the empty state has no section, the error state has no group, and no horizontal scroll. The
  other v2 home sections are unchanged.
- [ ] **Step 7: Commit.**
  ```bash
  git add modules/ndopify-partner-central/src/main/html/v2/index.html \
    modules/ndopify-partner-central/src/main/html/v2/assets/css/home.css \
    modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js \
    modules/ndopify-partner-central/src/main/html/v2/README.md
  git commit -m "docs(npc): port the #555 live offers home section" -m "Refs #555"
  ```

### Task 2: Add and release the home response type

**Files:**
- Create: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/SearchAgentOffersResponse.kt`
- Modify: `modules/ndopify-dto/pom.xml` / root `pom.xml` only through the release flow (no hand edit of the released
  version before the tag exists)

**Interfaces:**
- Produces:
  ```kotlin
  data class SearchAgentOffersResponse(
      val received: List<OfferSummary> = emptyList(),
      val sent: List<OfferSummary> = emptyList(),
  )
  ```
  `received` is the offers another agent's buyer made on the agent's listings, `sent` the agent's own; each newest
  first, summaries only.

- [ ] **Step 1: Write the type.** Add the data class with a KDoc that says what the two lists are, that they are
  live-only and newest first, and that an ended offer stays on its mandate. Follow the DTO conventions (defaults,
  no business logic, no entity, no path).
- [ ] **Step 2: Build it locally.** Run `mvn -pl modules/ndopify-dto install` (or the full reactor build) with
  `<ndopify-dto.version>` at the module's current `-SNAPSHOT`.
- [ ] **Step 3: Release gate.** Merge the DTO change into `main`; `ndopify-dto-main.yml` releases it
  (`ndopify-dto-<version>` tag). Then set `<ndopify-dto.version>` in the root `pom.xml` to the released version (a
  "fix dependencies" commit) before Tasks 3–7 build. The implementation PR must not merge against an unresolved
  `-SNAPSHOT`.
- [ ] **Step 4: Commit.** The DTO commit carries only the new type; the version bump is its own commit after the
  release:
  ```bash
  git add modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/SearchAgentOffersResponse.kt
  git commit -m "feat(dto): add the agent home offers response" -m "Refs #555"
  ```

### Task 3: The server's home read and its live sets

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferStatuses.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/dao/OfferRepository.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferAccessService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/endpoint/OfferEndpoints.kt`
- Modify: `modules/ndopify-server/CLAUDE.md`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/HomeOfferEndpointTest.kt`;

**Interfaces:**
- Consumes: `OfferRepository`, `OfferSignatureRepository`, `CustomerService`, `OfferMapper`, `OfferAccessService`,
  `Clock`, `CallerService`.
- Produces:
  - `OfferStatuses.LIVE_SENT` = DRAFT, AWAITING_BUYER, BUYER_SIGNED, WITH_AGENT, WITH_OWNER, OWNER_APPROVED;
  - `OfferStatuses.LIVE_RECEIVED` = WITH_AGENT, WITH_OWNER, OWNER_APPROVED;
  - `OfferService.home(agentId: Long): SearchAgentOffersResponse`;
  - `GET /v1/offers/home?agent-id=` returning `SearchAgentOffersResponse`.

- [ ] **Step 1: Write the failing endpoint tests.** Add `HomeOfferEndpointTest` over the existing
  `OfferEndpoint.sql` + `OfferReceivedEndpoint.sql` fixtures. Cover:
  - `requires agent-id` — `GET /v1/offers/home` → 400 `HTTP_MISSING_PARAMETER`, parameter `agent-id`;
  - `lists the agent's sent offers newest first` — user 11 / agent 20: the sent ids are the live own offers
    (5001, 5002, 7001, 7002, 7003, 7004), newest first; the received list is empty;
  - `lists the offers received on the agent's listings` — user 12 / agent 30: received is the one live received
    offer (7002, `WITH_AGENT`), sent is the live own offer (5003); each row names its buyer;
  - `an own-inventory offer is sent only` — agent 20's 5001/5002 (its own listing and search) never appear in
    `received`;
  - `excludes an ended offer` — set 7002 to `EXPIRED`, the received list is empty;
  - `excludes an offer past its deadline` — set 7004's deadline to 2020, it is absent from `sent` (and reads
    `EXPIRED` nowhere);
  - `never carries the terms or documents` — the JSON has no `advanceRent`, `securityDeposit`, `leaseTerm`,
    `comment`, `documentIds` and no customer e-mail;
  - `refuses another agent` — user 11 asking `agent-id=30` → 403 `MANDATE_ACCESS_DENIED`;
  - `refuses an anonymous caller` → 401 `AUTH_UNAUTHORIZED`;
  - `another tenant` — user 21 / tenant 2 / agent 90 sees only 5004, and asking `agent-id=20` is refused;
  - `an admin reads another agent` — admin role, `agent-id=30` → 200.
  Use `kotlin.test` assertions and the existing `AuthorizationAwareEndpointIntegrationTest` helpers.
- [ ] **Step 2: Run the test to verify it fails.**
  Run: `cd modules/ndopify-server && mvn test -Dtest=HomeOfferEndpointTest`
  Expected: FAIL — `/v1/offers/home` does not exist (and the DTO type is not on the classpath until Task 2).
- [ ] **Step 3: Add the live sets.** In `OfferStatuses`, add `LIVE_SENT` and `LIVE_RECEIVED` with KDoc naming the two
  sides and saying a late `AWAITING_BUYER` is filtered by `isLate`, not by the set.
- [ ] **Step 4: Add the repository queries.** In `OfferRepository`:
  ```kotlin
  fun findByMandateAgentIdAndStatusInOrderByIdDesc(
      agentId: Long,
      statuses: Collection<OfferStatus>,
      page: Pageable,
  ): List<OfferEntity>

  @Query(
      """
      SELECT o FROM OfferEntity o
      WHERE o.listing.agent.id = :agentId
        AND o.mandate.agentId <> :agentId
        AND o.status IN :statuses
      ORDER BY o.id DESC
      """
  )
  fun findReceivedByListingAgentId(
      agentId: Long,
      statuses: Collection<OfferStatus>,
      page: Pageable,
  ): List<OfferEntity>
  ```
  KDoc each: the search side's own offers, the listing side's received offers from another agent's buyer, newest
  first; the received query excludes own inventory.
- [ ] **Step 5: Add the caller check.** In `OfferAccessService`, add:
  ```kotlin
  fun ensureIsHomeAgent(agentId: Long) {
      val principal = callerService.getPrincipal()
      if (callerService.isAdmin(principal)) return
      val callerAgentId = findAgentId(principal) ?: throw mandateAccessDenied()
      if (callerAgentId != agentId) throw mandateAccessDenied()
  }
  ```
  KDoc: 401 without a token, 403 `MANDATE_ACCESS_DENIED` for another agent; an admin may read any, and never writes.
- [ ] **Step 6: Add the service.** In `OfferService`:
  ```kotlin
  @Transactional
  fun home(agentId: Long): SearchAgentOffersResponse {
      offerAccess.ensureIsHomeAgent(agentId)
      val now = Date(clock.millis())
      val page = OffsetLimitPageRequest(0, HOME_LIMIT)
      val sent = dao.findByMandateAgentIdAndStatusInOrderByIdDesc(agentId, OfferStatuses.LIVE_SENT, page)
          .filterNot { OfferStatuses.isLate(it, now) }
      val received = dao.findReceivedByListingAgentId(agentId, OfferStatuses.LIVE_RECEIVED, page)
      return SearchAgentOffersResponse(
          received = summaries(received),
          sent = summaries(sent),
      )
  }
  ```
  `HOME_LIMIT = 100` (a companion constant). `summaries` loads the page's signatures in one query and the distinct
  buyers' names in one lookup, then maps each `OfferSummary`; it is private and shared by both lists. Keep the
  existing `search` / `searchByListingMandate` behaviour unchanged.
- [ ] **Step 7: Add the endpoint.** In `OfferEndpoints`:
  ```kotlin
  /**
   * The signed-in agent's live offers, received and sent: the offers another agent's buyer made on its listings
   * ([SearchAgentOffersResponse.received]) and its own ([SearchAgentOffersResponse.sent]), each newest first. 400
   * [ErrorCode.HTTP_MISSING_PARAMETER] on `agent-id`; 401 [ErrorCode.AUTH_UNAUTHORIZED]; 403
   * [ErrorCode.MANDATE_ACCESS_DENIED] for another agent's id. An admin reads any; the read carries no terms,
   * documents, paths or contact details.
   */
  @GetMapping("/home")
  fun home(@RequestParam(name = "agent-id", required = false) agentId: Long?): SearchAgentOffersResponse =
      service.home(agentId ?: throw missing("agent-id"))
  ```
  The literal `/home` wins over `/{id}`; confirm with the endpoint test.
- [ ] **Step 8: Update the module doc.** In `modules/ndopify-server/CLAUDE.md`'s offer domain line, name the home read
  (`GET /v1/offers/home`: the agent's live received and sent offers, summaries only) without narrating the page.
- [ ] **Step 9: Run the tests to verify they pass.**
  Run: `cd modules/ndopify-server && mvn test -Dtest=HomeOfferEndpointTest,SearchOfferEndpointTest,OfferRepositoryTest`
  Expected: PASS. The existing search tests stay green (the read is additive).
- [ ] **Step 10: Commit.**
  ```bash
  git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server \
    modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/HomeOfferEndpointTest.kt \
    modules/ndopify-server/CLAUDE.md
  git commit -m "feat(server): read the agent home's live offers" -m "Refs #555"
  ```

### Task 4: The Partner Central client

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClient.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClientTest.kt`

**Interfaces:**
- Consumes: `SearchAgentOffersResponse`, `RestClient`.
- Produces: `NdOfferClient.home(agentId: Long): SearchAgentOffersResponse` — `GET /v1/offers/home?agent-id=`.

- [ ] **Step 1: Write the failing client test.** In `NdOfferClientTest`, add `home`:
  - expect `GET http://localhost:8080/v1/offers/home?agent-id=20`;
  - respond with one received and one sent `OfferSummary` (different numbers/prices);
  - assert both lists parse and keep their order;
  - a second case asserts an empty body maps to an empty `SearchAgentOffersResponse` (not null).
- [ ] **Step 2: Run the test to verify it fails.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest=NdOfferClientTest#home`
  Expected: FAIL — `home` does not exist.
- [ ] **Step 3: Implement the client.** Add:
  ```kotlin
  /** The signed-in agent's live offers, received and sent, each newest first; 403 for another agent's id. */
  fun home(agentId: Long): SearchAgentOffersResponse =
      rest.get()
          .uri { uri -> uri.path("/v1/offers/home").queryParam("agent-id", agentId).build() }
          .retrieve()
          .body<SearchAgentOffersResponse>()
          ?: SearchAgentOffersResponse()
  ```
  Update the class KDoc: the home read is the agent's own triage read; it is not a mandate thread.
- [ ] **Step 4: Run the test to verify it passes.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest=NdOfferClientTest`
  Expected: PASS.
- [ ] **Step 5: Commit.**
  ```bash
  git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClient.kt \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdOfferClientTest.kt
  git commit -m "feat(npc): read the agent home's live offers" -m "Refs #555"
  ```

### Task 5: The home card model and its shared badge

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferView.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt`

**Interfaces:**
- Consumes: `SearchAgentOffersResponse`, `OfferSummary`, `ListingSummary`, `Location`, `TenantFormatter`,
  `MandateLabels`, `OfferRules`, `MandateRules.Tag`.
- Produces:
  ```kotlin
  data class HomeOfferView(
      val id: Long,
      val href: String,
      val title: String,
      val tag: MandateRules.Tag,
      val facts: String,
      val context: String,
  )

  data class HomeOffersView(
      val received: List<HomeOfferView>,
      val sent: List<HomeOfferView>,
      val unavailable: Boolean = false,
  ) {
      val count: Int get() = received.size + sent.size
      val empty: Boolean get() = !unavailable && count == 0
  }
  ```
  `HomeOfferViews.of(response, listings, locations, agentId, formatter): HomeOffersView`; `OfferRules.receivedTag`.

- [ ] **Step 1: Write the failing pure tests.** `HomeOfferViewsTest` covers:
  - the sent rank (DRAFT, own-inventory BUYER_SIGNED, OWNER_APPROVED, then the rest, most recent first) and the
    received rank (WITH_AGENT, WITH_OWNER, OWNER_APPROVED, most recent first);
  - the title `Offre n° <number> · <compact price>` and the monthly suffix for a rental;
  - the B-side badges: received WITH_AGENT *À transmettre* warning, received WITH_OWNER *Attente du propriétaire*
    info, received OWNER_APPROVED *Acceptée* success; sent WITH_AGENT *Chez l'agent du bien* info;
  - the date lines for every live status on both sides, including an owner-approved *sous offre* line;
  - the context `buyer · type · neighbourhood`, with a missing listing leaving the property out and keeping the
    buyer; a blank buyer becomes *Votre client* / *Un acheteur*;
  - the received href uses the listing's mandate id (`/mandates/{id}/offers-received/{offerId}`), the sent href
    `/offers/{id}`, and a missing listing falls back to `/offers/{id}`;
  - `empty` and `count`.
  `ReceivedOfferViewsTest` gets one updated expectation: a received `WITH_OWNER` badge is *Attente du propriétaire*
  (the approved v2 label), not *Chez le propriétaire*.
- [ ] **Step 2: Run the tests to verify they fail.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest=HomeOfferViewsTest,ReceivedOfferViewsTest`
  Expected: FAIL — the new types do not exist and the received badge is still *Chez le propriétaire*.
- [ ] **Step 3: Add the shared B-side badge.** In `OfferRules`:
  ```kotlin
  /** B's badge on the Espace agent: a forwarded offer is B's next move, one with the owner is his answer to wait for. */
  fun receivedTag(status: OfferStatus): MandateRules.Tag = when (status) {
      OfferStatus.WITH_AGENT -> MandateRules.Tag("À transmettre", "warning")
      OfferStatus.WITH_OWNER -> MandateRules.Tag("Attente du propriétaire", "info")
      else -> tag(status, forListing = true)
  }
  ```
  In `ReceivedOfferViews`, replace its private `tag` body with `OfferRules.receivedTag(status)`; keep its KDoc and
  the rest of the page unchanged.
- [ ] **Step 4: Add the view model.** Create `HomeOfferView.kt` and `HomeOfferViews.kt`. The view:
  - sorts each list by the rank above, then `modifiedAt`/`id` descending;
  - builds `href`, `title` (`MandateLabels.price`), `tag`, `facts`, `context`;
  - uses `TenantFormatter.date` for every date and `MandateLabels.propertyType` / the `locations` map for the
    property; the buyer comes from `OfferSummary.customerName`;
  - never reads a term, a document or a contact field.
  Keep the `facts` copy identical to the approved prototype (the date line per status/side). A sent `BUYER_SIGNED`
  that is not the agent's own listing says *accord de l'acheteur le … · à envoyer à l'agent du bien*; an
  own-inventory one says *accord de l'acheteur le …*.
- [ ] **Step 5: Run the tests to verify they pass.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest=HomeOfferViewsTest,ReceivedOfferViewsTest`
  Expected: PASS.
- [ ] **Step 6: Commit.**
  ```bash
  git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViewsTest.kt \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt
  git commit -m "feat(npc): model the home's live offer cards" -m "Refs #555"
  ```

### Task 6: The home's read and model attributes

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt`
- Modify: `modules/ndopify-partner-central/CLAUDE.md`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeControllerTest.kt`

**Interfaces:**
- Consumes: `NdOfferClient.home`, `NdListingClient.searchByIds`, `HomeOfferViews.of`, the existing names lookup.
- Produces: the model's `offers` (`HomeOffersView`, null for an agent who is not verified) and `liveOfferCount`
  (`Int`, 0 when absent or failed). A failed offer read sets `offers.unavailable`; a failed listings read leaves
  `offers` without the property line.

- [ ] **Step 1: Write the failing controller tests.** In `HomeControllerTest`, add the `NdOfferClient` mock and stub
  `home(any())` to an empty response in `setUp`. Add:
  - `live offers` — a response with one received and one sent offer; assert the model's `offers` lists and
    `liveOfferCount == 2`; assert the offers' listings and names are read;
  - `no live offers` — empty response; `offers.empty` is true and `liveOfferCount == 0`;
  - `offers unavailable` — `home` throws `ResourceAccessException`; `offers.unavailable` is true,
    `liveOfferCount == 0`, and the rest of the page still renders;
  - `listings unavailable` — the offers read succeeds, `searchByIds` throws; the cards stay and their property line
    is gone;
  - `not verified` — the KYC branch never calls `home`.
- [ ] **Step 2: Run the tests to verify they fail.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest=HomeControllerTest`
  Expected: FAIL — the controller has no offers client or attributes.
- [ ] **Step 3: Wire the read.** Inject `NdOfferClient` in `HomeController`. In the verified branch:
  - Wave 1: `val homeOffersCall = parallel.async { loadHomeOffers(agent) }`;
  - Wave 2 (after the response): `val offerListingsCall = parallel.async { homeOffers?.let { loadOfferListings(it) } }`;
  - add the offer listings' `cityId` / `neighborhoodId` to the existing `names(...)` input;
  - build `HomeOfferViews.of(...)` on the request thread and set `offers` / `liveOfferCount`.
  `loadHomeOffers` catches `RestClientException`, logs the agent id and failure, and returns null;
  `loadOfferListings` reads `listingClient.searchByIds(distinct ids)` and catches to an empty map.
- [ ] **Step 4: Keep the degradation local.** The offers failure nulls only the section (the view is
  `unavailable = true`); the listings failure only drops the property line. No other home read changes.
- [ ] **Step 5: Update the module doc.** In `modules/ndopify-partner-central/CLAUDE.md`'s `/` page row, add the live
  offers section; no behaviour narrative.
- [ ] **Step 6: Run the tests to verify they pass.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest=HomeControllerTest`
  Expected: PASS.
- [ ] **Step 7: Commit.**
  ```bash
  git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt \
    modules/ndopify-partner-central/CLAUDE.md \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeControllerTest.kt
  git commit -m "feat(npc): load the home's live offers" -m "Refs #555"
  ```

### Task 7: The production template, the triage count and the CSS

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/index.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`

**Interfaces:**
- Consumes: the model's `offers` / `liveOfferCount`; the approved `agent-home.html` markup and the ported v2 markup.
- Produces: the server-rendered *Offres* section between *Mandats proposés* and *Visites*, the `home-offers` CSS
  rules and the header count. No script is needed.

- [ ] **Step 1: Write the failing template tests.** In `HomeTemplateTest`, add the `NdOfferClient` mock and an empty
  stub. Add:
  - `live offers section` — two received + one sent card; assert the section follows the assignments section and
    precedes the visits section in document order; assert the group headings, the card titles (number + compact
    price), the pill words, one facts line and the context line; assert the count link `#home-offers-title` and the
    plural label;
  - `one live offer` — the singular *offre à suivre*;
  - `no live offer` — no `[data-home-offers-section]` and no count item;
  - `offers unavailable` — the section and the error alert, no group and no count item;
  - `received only` / `sent only` — the other group is not rendered.
  Render through the real Thymeleaf engine, as the class already does; parse with jsoup.
- [ ] **Step 2: Run the tests to verify they fail.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest=HomeTemplateTest`
  Expected: FAIL — the template has no offers section.
- [ ] **Step 3: Add the header count.** In `index.html`'s `home-intro__counts`, add after the mandates-proposed item:
  ```html
  <li th:if="${liveOfferCount > 0}">
      <a th:href="@{/#home-offers-title}">
          <strong th:text="${liveOfferCount}">8</strong>
          <span th:if="${liveOfferCount > 1}">offres à suivre</span>
          <span th:unless="${liveOfferCount > 1}">offre à suivre</span>
      </a>
  </li>
  ```
  Add `liveOfferCount > 0` to the `<ul>`'s `th:if`. Keep the existing item classes/behaviour.
- [ ] **Step 4: Add the section.** After the assignments `</section>` and before the visits section, render:
  - the section only when `offers != null and (offers.unavailable or !offers.empty)`;
  - the `h2#home-offers-title` *Offres*, the approved intro, and the error alert when `offers.unavailable`;
  - `Reçues` when `offers.received` is not empty and `Envoyées` when `offers.sent` is not empty;
  - each card as the approved `.offer-row` with the linked title (`o.title`), the pill
    (`o.tag.label` + `o.tag.tone`), `o.facts` and `o.context`.
  No `th:each` over an absent group; no empty card.
- [ ] **Step 5: Add the CSS.** In `src/main/assets/css/home.css`, add the `.home-offers__title` rule, the
  `.home-offers > * + *` rhythm and the home `.offer-row` inset (the visit card's `--space-3`), using existing
  tokens. The shipped `.offer-row` card, `.status-tag` tones and `.alert--error` are reused; no new token, hex,
  radius or size.
- [ ] **Step 6: Update the template's header comment.** The `index.html` comment names the offers section, its
  model (`offers`, `liveOfferCount`), the two groups and the empty/unavailable behaviour.
- [ ] **Step 7: Run the tests to verify they pass.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest=HomeTemplateTest,HomeControllerTest`
  Expected: PASS.
- [ ] **Step 8: Commit.**
  ```bash
  git add modules/ndopify-partner-central/src/main/resources/templates/index.html \
    modules/ndopify-partner-central/src/main/assets/css/home.css \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt
  git commit -m "feat(npc): show the home's live offers" -m "Refs #555"
  ```

### Task 8: Verify the whole change

**Files:** none (verification only).

- [ ] **Step 1: Run the server tests.** `cd modules/ndopify-server && mvn verify` (local MySQL required). The new
  endpoint test and the existing offer tests pass; ktlint and the coverage gate pass.
- [ ] **Step 2: Run the Partner Central tests.** `cd modules/ndopify-partner-central && mvn verify`. The bundle
  builds, the new view/controller/template/client tests pass, and the page-script test still passes.
- [ ] **Step 3: Walk the page with JavaScript off.** As a verified agent with both groups, open `/` at 390, 768 and
  1440 px: *Offres* sits between *Mandats proposés* and *Visites*; *Reçues* then *Envoyées*; each card opens its
  offer page; the count links to the section; a phone has no horizontal scroll. Sign in as an agent with no live
  offer: no section and no count. Simulate a failed offer read: the section shows the alert, no group.
- [ ] **Step 4: Walk the own-inventory and missing-listing cases.** An own-inventory offer appears only in
  *Envoyées*; when its listing cannot be read, the card keeps its number, price, badge and date and drops the
  property.
- [ ] **Step 5: Confirm the records.** The PRD's #555 prototype record, the standing v2 prototype and the
  production page all agree on the section, the groups, the cards, the count and the empty/error states.
- [ ] **Step 6: Commit only if a fix was needed** (with the same attribution and `Refs #555`); otherwise no commit.
