# The Home Lists the Mandates Under Offer — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #550 · **Epic:** #513 (PRD-001) · **Blocked by:** none

**Goal:** *Mes mandats* on the Espace agent lists the agent's `UNDER_OFFER` mandates, with the *Sous offre* tag, after
every `Actif` card; a listing mandate under offer keeps its listing line and activity, a search under offer shows no
activity line.

**Architecture:** `modules/ndopify-partner-central` only. `NdMandateClient.active()` builds its `status` parameters from
`MandateRules.ACTIVE` (which includes `UNDER_OFFER`, #516), so the home's read returns the parked mandates.
`MandateCards.STATUS_RANK` ranks `UNDER_OFFER` explicitly after `APPROVED`. The existing `mandate-card` fragment
already renders the tag, the listing line and the activity; the approved PRD prototype's `under-offer` state is ported
into the standing v2 prototype. No server, DTO, endpoint, migration or release.

**Tech Stack:** Kotlin, Spring Boot MVC + Thymeleaf, `RestClient` + `MockRestServiceServer`, `MockMvc` standalone
setup, JUnit 5 + `kotlin.test`, mockito-kotlin, the esbuild bundle for the module's tests.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/550 — the enriched story (its *Enrichment* and *Prototype
(approved 2026-12-06)* sections) is the design artifact. The approved prototype is the baseline to port, never to
redesign:

- `docs/prd/001-offer-process/prototype/mandates.html` — `?state=under-offer`: two *Actif* cards, then an
  `UNDER_OFFER` SEARCH card (tag *Sous offre*, no activity line) and an `UNDER_OFFER` LISTING card (tag *Sous offre*,
  *Annonce* + *Publiée*, activity line);
- `docs/prd/001-offer-process/prototype/index.html` — the hub's **#550** state link;
- `docs/prd/001-offer-process/prototype/README.md` — the *story #550* section, state-table row and files line;
- `docs/prd/001-offer-process/README.md` — PRD-001, the product input.

The prototype's listing activity line carries #534's sample offer segment; #534 is a separate open story, not a
prerequisite — this plan pins the activity line's presence, not that segment.

There is no open story-level prerequisite: #516 (the acceptance and handoff that set `UNDER_OFFER`) is merged. #519
(fall-through) and #520 (close) are later stories, not prerequisites.

## Global Constraints

- **Module:** `modules/ndopify-partner-central` only. No `ndopify-dto`, `ndopify-server`, `ndopify-web-core`,
  `ndopify-esignature` or `ndopify-web` change; no migration, endpoint, DTO field or release.
- **DRY-1:** one status set, `MandateRules.ACTIVE` (ASSIGNED, PENDING_APPROVAL, APPROVED, UNDER_OFFER). The home's read
  builds its `status` parameters from it; no second copy in the client.
- **SOC-1, SOC-4, KISS-5:** the client reads the rules object (`MandateRules` is a pure object with no Spring or UI
  framework dependency); the display vocabulary stays in `MandateRules` and the order in `MandateCards`; no new layer,
  flag or setting.
- **TDD-1, TDD-2, TDD-3, TDD-7:** the client's URL test and the unknown-status order test are the red → green tests;
  the other tests pin the merged `MandateRules`/card behaviour. `kotlin.test` assertions, mockito-kotlin,
  `MockRestServiceServer`; a test name states the behaviour.
- **YAGNI-1, YAGNI-2:** no speculative status, field, endpoint or copy; no search activity line for a mandate under
  offer; no #534 offer segment; no new CSS, token or component.
- **DOC-2, DOC-3:** the changed KDoc and the home template's header comment ship in the same PR; the module's
  `CLAUDE.md` does not narrate this behaviour.
- **API-3, API-7:** the request adds one `status` filter value; `GET /v1/mandates` already accepts any status and its
  contract, order and 100-limit are unchanged.
- **WEB-1, WEB-5, DS-1, DS-2, DS-5, A11Y-4:** the page stays server-rendered; the approved prototype is ported with
  the existing `.mandate-card`, `.status-tag--success` and shipped tokens; the tag carries its word, never colour alone.
- **OPS-1, OPS-4:** no new network call; the existing `NdMandateClient` is bounded by `RestConfiguration`, and the read
  already degrades to `mandatesUnavailable`.
- **TEN-2:** the read stays tenant-scoped by the `X-Tenant-ID` interceptor; no hand-written tenant predicate.
- **PRIV-2, PRIV-13:** no new personal data, and no log line is added or changed.

## Review Focus

1. **The client keeps a second status list.** `active()` still spells the four statuses out, or a copy appears in
   `HomeController`; the one set must be `MandateRules.ACTIVE`. Pinned by Task 2's URL test.
2. **The order ties the parked card with a status the home doesn't load.** Without the explicit `UNDER_OFFER` rank,
   `PENDING_ASSIGNMENT` ties it at the fallback rank and the newer card wins. Pinned by Task 3's
   `order - under offer before a status the home does not load`.
3. **The listing under offer loses its line or activity.** `MandateRules.listed` already includes `UNDER_OFFER`; the
   card must keep both. Pinned by Task 3's `an under-offer listing keeps its listing line and activity` and Task 4's
   template test.
4. **The search under offer shows a match activity line.** `MatchRules.matched` stays `APPROVED` only; an under-offer
   search must render no `[data-search-stats]`. Pinned by Task 3's `an under-offer search has no activity line` and
   Task 4's template test.
5. **The read failure or the fold changes.** A failed `/v1/mandates` still shows `mandatesUnavailable`; the under-offer
   card joins the existing five-card fold and 100-limit. Pinned by the existing `HomeControllerTest`/`HomeTemplateTest`
   cases, unchanged.
6. **The prototype drifts from the approved state.** The v2 sample shows a different tag tone, order or activity line,
   or the approved card is redesigned. Pinned by Task 1 against `mandates.html?state=under-offer`.
7. **The card claims an action or a search activity.** An under-offer card has no next step and no search line; the
   mandate page is where the offer lives (#516). Pinned by Tasks 3–4.

---

### Task 1: Port the approved prototype into the standing v2 prototype

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/index.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/mandates.html?state=under-offer`; the v2 home's
  `MANDATES`, `initMandates`, `RANK`, `STATUS_TAGS` and `ACTIVE_STATUSES`.
- Produces: `v2/index.html?mandates=under-offer&listing=published` — the two existing samples (204 search, 203 listing)
  in `UNDER_OFFER`, after the `Actif` cards; the default `v2/index.html` unchanged. `v2/README.md` gains the #550
  record. No production markup changes (the `mandate-card` fragment already renders the tag, line and activity).

- [ ] **Step 1: Read the approved state.** Open
  `docs/prd/001-offer-process/prototype/mandates.html?state=under-offer` and its README *story #550* section. The two
  under-offer cards come after every `Actif` card; the search has no `[data-search-stats]`; the listing keeps
  `[data-listing-line]` (*Annonce* + *Publiée*) and `[data-listing-stats]`.
- [ ] **Step 2: Add the prototype-only state switch.** In `v2/assets/js/partner-central.js`'s `initMandates`, next to
  the `?mandates=empty` branch, add:
  ```js
  if (new URLSearchParams(window.location.search).get("mandates") === "under-offer") {
      ["203", "204"].forEach(function (id) {
          var state = stateOf(id);
          state.status = "UNDER_OFFER";
          saveState(id, state);
      });
  }
  ```
  203 is the listing sample, 204 the search one; the default page keeps their `Actif` status.
- [ ] **Step 3: Hide the search line under offer.** In `render`, the search activity line becomes
  `var search = hasMatches(id) && state.status !== "UNDER_OFFER";` so the v2 card mirrors production's
  `MatchRules.matched` (APPROVED only).
- [ ] **Step 4: Rank it explicitly.** Add `UNDER_OFFER: 3` to `initMandates`'s `RANK` map (the `99` fallback already
  puts it after `Actif`; the explicit entry mirrors production's `STATUS_RANK`).
- [ ] **Step 5: Update the page comment.** In `v2/index.html`'s *Section Mandates* header comment, add *Sous offre* to
  the status list (it reads *Assigné, En approbation, Actif*) and name the
  `?mandates=under-offer&listing=published` sample.
- [ ] **Step 6: Record it.** Add the #550 row to `v2/README.md`, following the existing rows: the `v2/index.html` and
  `partner-central.js` files, the `?mandates=under-offer&listing=published` state, the two card behaviours, and that
  no new component, token or CSS was added.
- [ ] **Step 7: Verify.** Open `v2/index.html?mandates=under-offer&listing=published` at 390, 768 and 1440 px and with
  JavaScript off: the two under-offer cards come after the `Actif` ones, the listing shows *Annonce* + *Publiée* and
  its activity, the search shows no activity line; `v2/index.html` (no query) is unchanged. No horizontal scroll.
- [ ] **Step 8: Commit.**
  ```bash
  git add modules/ndopify-partner-central/src/main/html/v2/index.html \
    modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js \
    modules/ndopify-partner-central/src/main/html/v2/README.md
  git commit -m "docs(npc): port the #550 under-offer mandate cards" -m "Refs #550"
  ```

### Task 2: The home's mandate read uses `MandateRules.ACTIVE`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt` (KDoc only)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/index.html` (header comment only)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClientTest.kt`

**Interfaces:**
- Consumes: `MandateRules.ACTIVE: Set<MandateStatus>` — ASSIGNED, PENDING_APPROVAL, APPROVED, UNDER_OFFER.
- Produces: `active(agentId: Long): List<MandateSummary>` unchanged; the request carries one `status` parameter per
  `MandateRules.ACTIVE` element, in that order, then `limit=100`.

- [ ] **Step 1: Write the failing client test.** In `NdMandateClientTest.active`, change the expected URL to
  `http://localhost:8080/v1/mandates?agent-id=20&status=ASSIGNED&status=PENDING_APPROVAL&status=APPROVED&status=UNDER_OFFER&limit=100`,
  add a `MandateSummary(id = 103, status = MandateStatus.UNDER_OFFER)` to the response, and assert:
  ```kotlin
  assertEquals(listOf(101L, 102L, 103L), mandates.map { it.id })
  assertEquals(MandateStatus.UNDER_OFFER, mandates[2].status)
  ```
- [ ] **Step 2: Run the test to verify it fails.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest=NdMandateClientTest#active`
  Expected: FAIL — the old request has no `status=UNDER_OFFER`.
- [ ] **Step 3: Implement the read.** Import `com.wutsi.ndopify.npc.ui.mandate.MandateRules` (a pure rules object; no
  Spring or UI framework dependency) and build the URI from the one set:
  ```kotlin
  fun active(agentId: Long): List<MandateSummary> =
      rest.get()
          .uri { uri ->
              uri.path("/v1/mandates").queryParam("agent-id", agentId)
              MandateRules.ACTIVE.forEach { uri.queryParam("status", it) }
              uri.queryParam("limit", ACTIVE_LIMIT).build()
          }
          .retrieve()
          .body<SearchMandateResponse>()
          ?.mandates
          ?: emptyList()
  ```
  Update its KDoc: "The agent's mandates in progress ([MandateRules.ACTIVE]: assigned, waiting for the customer's
  signature, signed, or parked under offer), one `status` parameter each."
- [ ] **Step 4: Update the documentation.** In `HomeController.mandates()`, name the set: "The agent's mandates in
  progress ([MandateRules.ACTIVE]), in the search's order; null when they can't be had." In `templates/index.html`'s
  header comment, change `MandateCardView: Assigné, En approbation, Actif` to `MandateCardView: Assigné, En
  approbation, Actif, Sous offre`.
- [ ] **Step 5: Run the test to verify it passes.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest=NdMandateClientTest`
  Expected: PASS — the request's statuses match `MandateRules.ACTIVE`.
- [ ] **Step 6: Commit.**
  ```bash
  git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt \
    modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt \
    modules/ndopify-partner-central/src/main/resources/templates/index.html \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClientTest.kt
  git commit -m "feat(npc): the home reads the mandates under offer" -m "Refs #550"
  ```

### Task 3: The under-offer card ranks after `APPROVED` and keeps its lines

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCards.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCardsTest.kt`

**Interfaces:**
- Consumes: `MandateRules.listed` (includes `UNDER_OFFER`) and `MatchRules.matched` (`APPROVED` only), both already on
  the default branch; `ListingStats` (its current fields).
- Produces: `order(...)` with `UNDER_OFFER` ranked 3, after `APPROVED` (2) and before a status the home doesn't load
  (fallback 4); `of(...)` unchanged — the tag is `MandateRules.tag(UNDER_OFFER)` (*Sous offre*, `success`), the
  listing line and activity come from `MandateRules.listed`, the search line stays null.

- [ ] **Step 1: Write the failing and pinning tests** in `MandateCardsTest` (add `import kotlin.test.assertNotNull`):
  ```kotlin
  @Test
  fun `order - under offer after approved`() {
      val mandates = listOf(
          MANDATE.copy(id = 1, status = MandateStatus.APPROVED, createdAt = Date(1000)),
          MANDATE.copy(id = 2, status = MandateStatus.UNDER_OFFER, createdAt = Date(2000)),
      )

      assertEquals(listOf(1L, 2L), MandateCards.order(mandates).map { it.id })
  }

  @Test
  fun `order - under offer before a status the home does not load`() {
      val mandates = listOf(
          MANDATE.copy(id = 1, status = MandateStatus.UNDER_OFFER, createdAt = Date(1000)),
          MANDATE.copy(id = 2, status = MandateStatus.PENDING_ASSIGNMENT, createdAt = Date(2000)),
      )

      assertEquals(listOf(1L, 2L), MandateCards.order(mandates).map { it.id })
  }

  @Test
  fun `under offer - the Sous offre tag`() {
      assertEquals(
          MandateRules.Tag("Sous offre", "success"),
          card(mandate = MANDATE.copy(status = MandateStatus.UNDER_OFFER)).tag,
      )
  }

  @Test
  fun `an under-offer listing keeps its listing line and activity`() {
      val card = card(
          mandate = MANDATE.copy(id = 203, status = MandateStatus.UNDER_OFFER, mandateType = MandateType.LISTING),
          listings = mapOf(203L to ListingSummary(id = 501, mandateId = 203, status = ListingStatus.PUBLISHED)),
          stats = mapOf(501L to ListingStats(501, 2, 0, 3)),
      )

      assertNotNull(card.listing)
      assertEquals("2 personnes intéressées · 3 visites", card.stats)
  }

  @Test
  fun `an under-offer search has no activity line`() {
      val card = card(
          mandate = MANDATE.copy(status = MandateStatus.UNDER_OFFER),
          mandateStats = mapOf(201L to MandateStats(201, 3, 1, 1, 2)),
      )

      assertNull(card.searchStats)
  }
  ```
- [ ] **Step 2: Run the tests to verify the red one fails.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateCardsTest`
  Expected: `order - under offer before a status the home does not load` FAILS — both statuses fall back to rank 3 and
  `PENDING_ASSIGNMENT` is newer. The other four pass (they pin the merged `MandateRules`/card behaviour).
- [ ] **Step 3: Implement the explicit rank.** In `MandateCards`, add `MandateStatus.UNDER_OFFER to 3` to `STATUS_RANK`
  and update its comment: "What the agent must act on first: Assigné (to send), En approbation (waiting for the
  client), then Actif, then Sous offre (parked; nothing to act on)."
- [ ] **Step 4: Run the tests to verify they pass.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateCardsTest`
  Expected: PASS.
- [ ] **Step 5: Commit.**
  ```bash
  git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCards.kt \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCardsTest.kt
  git commit -m "feat(npc): rank the mandates under offer after the active ones" -m "Refs #550"
  ```

### Task 4: The home renders the under-offer card

**Files:**
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`

**Interfaces:**
- Consumes: Task 2's read (the controller is mocked in these tests), Task 3's tag/order; the existing
  `MandateSummariesTest.summary`, `listings`/`stats` mocks and the `mandate-card` fragment.
- Produces: a home controller test and three home template tests that pin AC-1, AC-3, AC-4 and AC-5 at the page level.

- [ ] **Step 1: Write the controller tests.** In `HomeControllerTest`, add
  `private val underOffer = assigned.copy(id = 204, status = MandateStatus.UNDER_OFFER, contractId = "c-204")` and:
  ```kotlin
  @Test
  fun `mandates - under offer listed`() {
      active(approved, underOffer)

      val result = mvc.perform(get("/")).andReturn()

      val card = mandates(result).first { it.id == 204L }
      assertEquals(MandateRules.Tag("Sous offre", "success"), card.tag)
  }

  @Test
  fun `mandates - under offer after approved`() {
      active(underOffer, approved)

      val result = mvc.perform(get("/")).andReturn()

      assertEquals(listOf(203L, 204L), mandates(result).map { it.id })
  }
  ```
  Add the `MandateRules` import if the file lacks it.
- [ ] **Step 2: Write the template tests.** In `HomeTemplateTest` (add `assertNotNull` if the file lacks it), using the
  existing `active`/`render` helpers:
  ```kotlin
  @Test
  fun `under offer - Sous offre tag`() {
      val search = MandateCardsTest.MANDATE.copy(id = 204, status = MandateStatus.UNDER_OFFER)
      doReturn(listOf(MandateSummariesTest.summary(search))).whenever(mandateClient).active(AGENT.id)

      val tag = render(get("/")).selectFirst("[data-mandate-card] [data-status-tag]")!!

      assertEquals("Sous offre", tag.text())
      assertTrue(tag.hasClass("status-tag--success"))
  }

  @Test
  fun `under-offer listing - listing line and activity`() {
      val landlord = MandateCardsTest.MANDATE.copy(
          id = 203,
          status = MandateStatus.UNDER_OFFER,
          mandateType = MandateType.LISTING,
      )
      doReturn(listOf(MandateSummariesTest.summary(landlord))).whenever(mandateClient).active(AGENT.id)
      doReturn(listOf(ListingSummary(id = 501, mandateId = 203, status = ListingStatus.PUBLISHED)))
          .whenever(listingClient).searchByMandates(any(), any())
      doReturn(mapOf(501L to ListingStats(501, 2, 1, 2))).whenever(listingClient).stats(listOf(501L))

      val card = render(get("/")).selectFirst("[data-mandate-card]")!!

      assertNotNull(card.selectFirst("[data-listing-line]"))
      assertEquals(
          "2 personnes intéressées · 3 visites",
          card.selectFirst("[data-listing-stats] > span > span:last-child")?.text(),
      )
  }

  @Test
  fun `under-offer search - no activity line`() {
      val search = MandateCardsTest.MANDATE.copy(id = 204, status = MandateStatus.UNDER_OFFER)
      doReturn(listOf(MandateSummariesTest.summary(search))).whenever(mandateClient).active(AGENT.id)

      val card = render(get("/")).selectFirst("[data-mandate-card]")!!

      assertNull(card.selectFirst("[data-search-stats]"))
      verify(mandateClient, never()).stats(any())
  }
  ```
  The `verify`/`never` imports are mockito-kotlin's, already used by the file; add them if missing.
- [ ] **Step 3: Run the tests.**
  Run: `cd modules/ndopify-partner-central && mvn test -Dtest='HomeControllerTest,HomeTemplateTest'`
  Expected: PASS. These tests pin the page-level behaviour; the red → green for the new read and the rank is Tasks 2–3.
- [ ] **Step 4: Commit.**
  ```bash
  git add modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeControllerTest.kt \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt
  git commit -m "test(npc): the home lists the mandates under offer" -m "Refs #550"
  ```

### Task 5: Verify and open the pull request

- [ ] **Step 1: Run the module's full verification.**
  Run: `cd modules/ndopify-partner-central && mvn verify`
  Expected: PASS — ktlint, the client/card/home tests, the jsdom page-script tests and the JaCoCo gate. No MySQL.
- [ ] **Step 2: Check the diff.**
  Run: `git diff --stat origin/main...HEAD`
  Expected: only the plan, the v2 prototype files/README, `NdMandateClient`, `HomeController` (KDoc), the home template
  comment, `MandateCards` and the four test files. No `ndopify-server`, `ndopify-dto`, `ndopify-web-core`,
  `ndopify-esignature` or `ndopify-web` change, no migration, no release.
- [ ] **Step 3: Open the pull request** with `Refs #550`, `UI: yes`, `Shared code: none`, the approved prototype paths,
  each task's red → green sequence (TDD-1) and the deploy order: Partner Central only.

## Definition of Done

- [ ] AC-1, AC-4, AC-5: the card and home template tests render *Sous offre* for a search and a listing, the listing's
  line and activity, and no search line (Tasks 3–4).
- [ ] AC-2: `NdMandateClientTest.active` asserts the request carries `status=UNDER_OFFER` from `MandateRules.ACTIVE`
  (Task 2).
- [ ] AC-3: the order tests put `UNDER_OFFER` after every `APPROVED` and before a status the home doesn't load
  (Task 3).
- [ ] AC-6: no `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-esignature` or `ndopify-web` change, and no
  migration (Task 5).
- [ ] AC-7: the named tests exist and pass (Tasks 2–4).
- [ ] `mvn verify` passes; the approved prototype is ported into the v2 standing prototype; no #534 offer segment; no
  production file outside the list.
