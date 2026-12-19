# Refine the agent profile's WhatsApp contact and section headings — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #803 · **Epic:** none · **Blocked by:** none

**Goal:** On Partner Central's agent profile (`GET /agent?id=<id>`, peer and own profile alike), the WhatsApp contact action reads exactly « WhatsApp » and sits in the profile header's identity column below the sector chips — full width of that column below 640 px and left-aligned at its natural width from 640 px; the performance and listings section headings are fixed French copy « Performance » and « Annonces », with a 12 px gap between « Annonces » and the first listing card; the standalone *Ma performance* page and the account-menu entry keep « Ma performance » and every other page is unchanged.

**Architecture:** A port of the approved standing prototype `docs/prototype/partner-central/v2/` delta into `ndopify-partner-central`: `templates/agent.html` (short label, two static headings) and `assets/css/agent.css` (identity-column action with its 640 px width/alignment switch, `.agent-listings` top margin). The dynamic performance heading and the `own` flag are then removed from `AgentProfileController`, `AgentProfileViews`, `AgentStatsSummaryViews` and `AgentStatsSummaryView`, and the now-unused heading constants leave `PerformanceCopy`. No new class, component, token, JavaScript, endpoint, DTO or server change; no PRD.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, esbuild CSS bundle checked by `BundledAssetsTest`, Maven.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/803 — its enriched body, acceptance criteria AC1–AC5, assumptions and approved prototype mapping are the design artifact.

**Approved prototype (approved 2026-12-19, on `main`):** [docs/prototype/partner-central/v2/](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md) (*To review #803*) — its pages [agent.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/agent.html), [agent-own.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/agent-own.html) and its approved [agent.css](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/css/agent.css). Port its labels, CSS rules and 12 px heading-to-list gap; never redesign it.

## File Structure

- `modules/ndopify-partner-central/src/main/resources/templates/agent.html` — WhatsApp action label « WhatsApp »; static `<h2>Performance</h2>` and `<h2>Annonces</h2>`; stale comments updated.
- `modules/ndopify-partner-central/src/main/assets/css/agent.css` — identity-column action (row 5, below sectors), full width below 640 px, left-aligned auto width from 640 px; `.agent-listings` top margin; chip/since wrap guard; comments updated.
- `modules/ndopify-partner-central/src/main/assets/css/partner-central.css` — stale *Ses annonces* comment only.
- `modules/ndopify-partner-central/src/main/resources/templates/fragments/listing-card.html` — stale *Ses annonces* comment only.
- `docs/references/design/components.md` — Listing card *Where* bullet updated from *Ses annonces* to *Annonces*.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileController.kt` — stop passing `viewer.id == agent.id` as `own`; KDoc updated.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileViews.kt` — drop `own`; update call and KDoc.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViews.kt` — drop `own` and `heading`; update KDoc.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryView.kt` — drop `heading`; update KDoc.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileView.kt` — stale *Ses annonces* KDoc updated to *Annonces*.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceCopy.kt` — remove the unused `OWN_HEADING` / `PEER_HEADING` constants; KDoc updated.
- Tests: `AgentProfileTemplateTest.kt`, `PerformanceTemplateTest.kt`, `BundledAssetsTest.kt` (Task 1); `AgentStatsSummaryViewsTest.kt`, `AgentProfileViewsTest.kt`, `AgentProfileControllerTest.kt` (Task 2).
- Untouched: `docs/prototype/partner-central/` (the approved prototype is already published on `main`), `modules/ndopify-server`, `ndopify-dto`, `ndopify-web-core`, the other web apps, `templates/performance.html`, `templates/fragments/user-menu.html`, `templates/fragments/agent-card.html`, endpoints, DTOs and messages.

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | Task 1 `AC1 - the WhatsApp action reads WhatsApp, keeps its link and is absent without a number` in `AgentProfileTemplateTest` |
| AC2 | Task 1 `AC2 - the WhatsApp action sits in the profile header after the sectors` in `AgentProfileTemplateTest`, `AC2 - the WhatsApp action is ported from the approved prototype` in `BundledAssetsTest`, and the manual TEST check at 1440/768/390/320 px (`## QA`) |
| AC3 | Task 1 `AC3 - the own profile heading reads Performance` and `AC3 - the performance heading reads Performance when unavailable` in `AgentProfileTemplateTest`, the peer-heading assertions kept in `AgentProfileTemplateTest`; Task 2 `AC3 - the summary carries the period links for the default and all-time periods` in `AgentStatsSummaryViewsTest` and `AC3 - an own profile builds its performance summary from the viewed agent` in `AgentProfileControllerTest` |
| AC4 | Task 1 `AC4 - the listings heading reads Annonces when present or unavailable, and the section stays absent when empty` in `AgentProfileTemplateTest`, `AC4 - the listings list keeps the section heading gap` in `BundledAssetsTest`, and the manual TEST check for the visible gap (`## QA`) |
| AC5 | Task 1 `AC5 - the account menu still reads Ma performance while the profile heading reads Performance` in `AgentProfileTemplateTest` and `AC5 - the standalone Ma performance page and the account menu keep their wording` in `PerformanceTemplateTest`; existing agent-card, home, listing, visit and offer tests stay green |

## Global Constraints

- **Scope:** `modules/ndopify-partner-central` plus the docs note in `docs/references/design/components.md` only; `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, the other apps and `docs/prototype/partner-central/` are untouched (SOC-1, SOC-4, BIND-1).
- **Port, don't redesign (DS-5):** the template wording, the `.agent-hero` rules and the `.agent-listings` margin are the approved prototype's exact delta; no new component, variant, CSS file, token, JavaScript or design change (DS-1, DS-2, DS-5, YAGNI-1).
- **Exact copy and values:** label exactly `WhatsApp` (never « Contacter sur WhatsApp »); section headings exactly `Performance` (peer and own, unavailable included) and `Annonces` (present or unavailable; section absent after a successful empty read); the WhatsApp action is grid column 2, row 5, below the sectors, `width: 100%` / `justify-self: stretch` below 640 px, and `justify-self: start` / `width: auto` at `@media (min-width: 640px)`; `.agent-listings` has `margin: var(--space-3) 0 0` (12 px gap); the 44 px target and the existing `.btn.btn--primary` link attributes (`target="_blank"`, `rel="noopener"`, `https://wa.me/<digits>`) are kept (DRY-1, WEB-5, A11Y-2, A11Y-4, A11Y-6).
- **Reuse existing structure:** keep the existing `.agent-hero` two-column grid, existing spacing/step tokens, `.alert.alert--warning`, `.listing-card`; no new abstraction, constant table or view property (SOC-1, KISS-1, KISS-5, YAGNI-1).
- **Server-rendered, no JavaScript (WEB-1, WEB-3, WEB-5):** both headings and the label render server-side; the page works without JavaScript; French copy; no horizontal scroll at 320, 390, 639, 640, 641, 768 and 1440 px.
- **Accessibility (A11Y-1, A11Y-2, A11Y-3, A11Y-4, A11Y-8):** the action stays a real anchor with visible text and a decorative `aria-hidden` icon, the 46 px target (>= 44 px), heading order `h1` then `h2`s unchanged, no overlap or truncation of name/meta/since/sectors.
- **No data or tenancy change (TEN-2, PRIV-2, PRIV-13, PRIV-19):** no view-model read changes beyond removing the dead heading/own flag; fixtures stay synthetic.
- **Docs ship with the code (DOC-2, DOC-3):** update template/CSS comments, KDoc sentences and the Listing card *Where* bullet that quote the old heading, label or layout; no `AGENTS.md` edit.
- **Tests (TDD-1, TDD-2, TDD-7, TDD-8):** each criterion is pinned by a template, view, controller or bundle test named `AC<n> - …`, using `kotlin.test` assertions, mockito-kotlin and the repository's fixtures; existing assertions that pin untouched wording stay.
- **Verification:** while editing `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`; final `mvn -pl modules/ndopify-partner-central -am verify` (ktlint, all tests including page-script tests, JaCoCo gate; no MySQL or server needed).

## Review Focus

1. **Another page's wording or layout moves.** The profile shares `fragments/listing-card.html`, `fragments/user-menu.html` and `PerformanceCopy` with other pages; the standalone `performance.html` `h1`/title and the account menu entry stay « Ma performance », the agent card's WhatsApp action keeps its existing label and `aria-label`, and `docs/references/design/components.md` lists the profile under *Annonces*. Pin: `PerformanceTemplateTest` `AC5`, `AgentProfileTemplateTest` `AC5`, and the untouched card/home/listing/visit/offer tests.
2. **The dynamic heading or `own` flag survives.** `AgentStatsSummaryView.heading`, the `own` parameter of `AgentProfileViews.of` / `AgentStatsSummaryViews.of`, the controller's `viewer.id == agent.id`, and `PerformanceCopy.OWN_HEADING` / `PEER_HEADING` are dead after the template renders fixed copy; leaving one creates an own/peer branch that can drift again (DRY-1, YAGNI-2). Pin: Task 2 updated view/controller tests and compilation (no `heading` / `own` reference remains).
3. **The CSS port drifts from the approved prototype or leaks to another section.** `.agent-hero__contact` must be `grid-column: 2; grid-row: 5`, stretch full width on phones and switch to `justify-self: start; width: auto` only inside `@media (min-width: 640px)`, never a third right-hand column; `.agent-listings` fixes its own top margin (`var(--space-3) 0 0`) instead of editing the shared `.section > * + *` rhythm, so the pager and alert spacing stay unchanged (DRY-1, DS-1, DS-2, DS-5). Pin: Task 1 `BundledAssetsTest` `AC2`/`AC4` and existing section/listing-card tests.
4. **A WhatsApp link attribute or the no-number absence regresses.** The label change must keep the icon, `href="https://wa.me/<digits>"`, `target="_blank"` and `rel="noopener"`, and the action must still be absent when `profile.whatsappUrl == null` (AC1). Pin: `AgentProfileTemplateTest` `AC1` and the existing `profile()`/`of - a sparse agent hides its fields` tests.
5. **Stale wording remains in comments, KDoc or the design doc.** `templates/agent.html`, `assets/css/agent.css`, `assets/css/partner-central.css`, `templates/fragments/listing-card.html`, `AgentProfileView.kt`, `AgentProfileViews.kt`, `AgentProfileController.kt`, `AgentStatsSummaryViews.kt`, `AgentStatsSummaryView.kt` and `docs/references/design/components.md` are checked for *Ses annonces*, *Ma performance* on the profile heading, *Contacter sur WhatsApp* and the old full-width/left-below layout (DOC-3).
6. **The heading-to-listing margin is fixed by changing global section spacing.** The first card is flush against « Annonces » only because `.agent-listings { margin: 0 }` overrides `.section > * + *`; the fix is the list's own top margin, leaving every other section and the unavailable alert/pager rhythm untouched (KISS-1, YAGNI-1). Pin: `BundledAssetsTest` `AC4` and the existing `listings unavailable` / `page 2 - its cards and pager` template tests.

---

### Task 1: Port the approved template, CSS and docs delta (AC1, AC2, AC3 heading, AC4, AC5)

**Module:** `modules/ndopify-partner-central` (plus the docs note)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/agent.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/agent.css`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/partner-central.css` (comment only)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/listing-card.html` (comment only)
- Modify: `docs/references/design/components.md` (*Where* bullet only)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt`

**Interfaces:**
- Consumes: the existing template model (`profile.whatsappUrl`, `profile.listings`, `profile.listingsUnavailable`, `profile.performance.*` period/types/unavailable), the existing CSS classes `.agent-hero`, `.agent-hero__avatar`, `.agent-hero__heading`, `.agent-hero__meta`, `.agent-hero__since`, `.agent-hero__sectors`, `.agent-hero__contact`, `.agent-sectors__chip`, `.agent-listings`, and the shared `.section > * + *` rhythm.
- Produces: the rendered page behaviour of AC1, AC2 (markup + CSS), AC3's fixed « Performance » heading in the template, AC4's « Annonces » heading and 12 px gap, and the untouched AC5 surfaces; the CSS bundle rules the completion of Task 2 will render around.

- [ ] **Step 1: Write the failing template and bundle tests**

In `AgentProfileTemplateTest`, update the two tests that quote the old copy and add the AC tests:

```kotlin
@Test
fun `AC1 - the WhatsApp action reads WhatsApp, keeps its link and is absent without a number`() {
    val page = render()
    val contact = page.selectFirst(".agent-hero__contact")!!
    assertEquals("WhatsApp", contact.text())
    assertEquals("https://wa.me/237699123456", contact.attr("href"))
    assertEquals("_blank", contact.attr("target"))
    assertEquals("noopener", contact.attr("rel"))
    assertNotNull(contact.selectFirst("svg"))
    assertFalse(contact.text().contains("Contacter sur WhatsApp"))

    doReturn(AgentProfileFixtures.AGENT.copy(whatsappNumber = null)).whenever(agentClient).get(30)
    assertNull(render().selectFirst(".agent-hero__contact"))
}

@Test
fun `AC2 - the WhatsApp action sits in the profile header after the sectors`() {
    val page = render()
    val hero = page.selectFirst("header.agent-hero")!!
    val sectors = hero.selectFirst(".agent-hero__sectors")!!
    val contact = hero.selectFirst(".agent-hero__contact")!!
    assertEquals(hero, contact.parent())
    assertTrue(hero.children().indexOf(sectors) < hero.children().indexOf(contact))
    assertEquals("agent-hero__contact", contact.className())
}

@Test
fun `AC3 - the own profile heading reads Performance`() {
    doReturn(ProfileFixtures.AGENT).whenever(agentClient).get(20)

    val page = render("20")

    assertEquals("Performance", page.selectFirst("#performance h2")?.text())
    assertEquals("Serge Ngono", page.selectFirst("h1")?.text())
}

@Test
fun `AC3 - the performance heading reads Performance when unavailable`() {
    doThrow(ResourceAccessException("timeout contacting ndopify-server"))
        .whenever(agentClient).stats(any(), any())

    assertEquals("Performance", render().selectFirst("#performance h2")?.text())
}

@Test
fun `AC4 - the listings heading reads Annonces when present or unavailable, and the section stays absent when empty`() {
    val page = render()
    assertEquals("Annonces", page.selectFirst("#listings h2")?.text())
    assertFalse(page.selectFirst("#listings")!!.text().contains("Ses annonces"))

    doThrow(ResourceAccessException("down")).whenever(listingClient).searchByAgent(any(), any(), any())
    assertEquals("Annonces", render().selectFirst("#listings h2")?.text())

    doReturn(SearchListingResponse()).whenever(listingClient).searchByAgent(any(), any(), any())
    assertNull(render().selectFirst("#listings"))
}

@Test
fun `AC5 - the account menu still reads Ma performance while the profile heading reads Performance`() {
    val page = render()

    assertEquals("Performance", page.selectFirst("#performance h2")?.text())
    assertEquals(
        listOf("Ma performance", "Modifier mon profil"),
        page.selectFirst("nav.user-menu")!!.select("a.user-menu__item").map { it.text() },
    )
}
```

In the same class, rename `AC1 - the own profile heading reads Ma performance` to `AC3 - the own profile heading reads Performance` and assert `assertEquals("Performance", page.selectFirst("#performance h2")?.text())` (its body above supersedes it), and rename `AC1 - a peer profile shows the Performance section before Ses annonces with the default period links` to `the peer profile shows the Performance section before Annonces with the default period links`, adding `assertEquals("Annonces", page.selectFirst("#listings h2")?.text())`.

In `PerformanceTemplateTest`, add:

```kotlin
@Test
fun `AC5 - the standalone Ma performance page and the account menu keep their wording`() {
    val page = render()

    assertEquals("Ma performance — Ndopify Partner Central", page.title())
    assertEquals("Ma performance", page.selectFirst("h1")?.text())
    assertEquals(
        listOf("Ma performance", "Modifier mon profil"),
        page.selectFirst(".user-menu")!!.select("a.user-menu__item").map { it.text() },
    )
}
```

In `BundledAssetsTest`, add:

```kotlin
@Test
fun `AC2 - the WhatsApp action is ported from the approved prototype`() {
    val css = resource("public/assets/dist/app.min.css")
    val rules = Regex("\\.agent-hero__contact\\{([^}]*)\\}").findAll(css).map { it.groupValues[1] }.toList()
    assertTrue(
        rules.any {
            it.contains("grid-column:2") && it.contains("grid-row:5") &&
                it.contains("width:100%") && it.contains("white-space:nowrap")
        },
        "the WhatsApp action is the identity column's row 5, full width on phones",
    )
    assertTrue(
        rules.any { it.contains("justify-self:start") && it.contains("width:auto") },
        "from 640px the action is left-aligned at its natural width",
    )
}

@Test
fun `AC4 - the listings list keeps the section heading gap`() {
    val css = resource("public/assets/dist/app.min.css")
    val listings = Regex("(?<![\\w.-])\\.agent-listings\\{([^}]*)\\}").find(css)?.groupValues?.get(1)
    assertTrue(
        listings != null && listings.contains("margin:var(--space-3) 0 0"),
        "the Annonces heading keeps the --space-3 gap before the first listing card",
    )
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='AgentProfileTemplateTest,PerformanceTemplateTest,BundledAssetsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — `AgentProfileTemplateTest` reads « Contacter sur WhatsApp »/« Ma performance »/« Ses annonces »; `BundledAssetsTest` finds no `grid-column:2` / media `width:auto` / `.agent-listings` top margin.

- [ ] **Step 3: Port the template, CSS and docs changes**

In `templates/agent.html`:
- replace the text node `Contacter sur WhatsApp` inside `<a class="btn btn--primary agent-hero__contact" ...>` with `WhatsApp` (keep the icon, `th:if`, `th:href`, `target="_blank"` and `rel="noopener"`);
- replace `<h2 id="performance-title" th:text="${profile.performance.heading}">Performance</h2>` with `<h2 id="performance-title">Performance</h2>`;
- replace `<h2 id="listings-title">Ses annonces</h2>` with `<h2 id="listings-title">Annonces</h2>`;
- update the template's header comment: the performance heading is fixed « Performance » (peer and own, unavailable included), the listings section is *Annonces* (shared Listing card, #721), and the WhatsApp action is the short « WhatsApp » label in the identity column below the sectors (full width on mobile, left-aligned from 640 px); no comment quotes *Ma performance*, *Ses annonces* or *Contacter sur WhatsApp* for this page.

In `assets/css/agent.css`, port the approved prototype delta (same declarations, same tokens):
```css
/* A compact identity card: avatar left, name/meta/since/sectors in the identity column (column 2). The WhatsApp
   action sits in that same identity column, below the sectors: full width of the column on mobile, left-aligned at
   its natural width from 640 px (#803). minmax(0, 1fr) lets a long name, meta or sector chip wrap instead of
   pushing the action or the page sideways. */
.agent-hero { /* existing grid stays: grid-template-columns: 4.5rem minmax(0, 1fr); ... */ }

.agent-hero__since { grid-row: 3; overflow-wrap: anywhere; }

.agent-hero__contact {
    grid-column: 2;
    grid-row: 5;
    justify-self: stretch;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: var(--space-2);
    width: 100%;
    margin-top: var(--space-2);
    white-space: nowrap;
}

.agent-hero__contact .icon { margin-top: 0; }

@media (min-width: 640px) {
    .agent-hero__contact {
        justify-self: start;
        width: auto;
    }
}

.agent-sectors__chip { /* existing inline-flex, padding, radius, background, font-size */ max-width: 100%; overflow-wrap: anywhere; }

/* #803: the list keeps the section's heading-to-content rhythm (--space-3, as .section > * + *); margin: 0 here
   used to suppress it and leave the first card flush against the heading. */
.agent-listings {
    display: grid;
    gap: var(--space-3);
    margin: var(--space-3) 0 0;
    padding: 0;
    list-style: none;
}
```
Keep the existing `.agent-hero` base declarations (grid columns `4.5rem minmax(0, 1fr)`, row/column gap, alignment), remove `max-width: 22rem` and `justify-self: start` from `.agent-hero__contact`, and update the top comments of `.agent-hero`, `.agent-hero__contact`, `.agent-listings` so they describe the new identity-column placement and gap (no *Ses annonces*, no old layout).

In `assets/css/partner-central.css`, change the comment `(Ses annonces)` at the Listing card block to `(Annonces)` (no rule change). In `templates/fragments/listing-card.html`, change the comment `the agent profile's Ses annonces` to `the agent profile's Annonces`. In `docs/references/design/components.md`, change the Listing card *Where* bullet `the agent profile's *Ses annonces*` to `the agent profile's *Annonces*`.

Do not edit anything under `docs/prototype/partner-central/` (already approved and on `main`) and do not touch `templates/performance.html`, `templates/fragments/user-menu.html` or `templates/fragments/agent-card.html`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='AgentProfileTemplateTest,PerformanceTemplateTest,BundledAssetsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS. Then run the module compile/ktlint check: `mvn -Pfast -pl modules/ndopify-partner-central -am test-compile`.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/agent.html \
  modules/ndopify-partner-central/src/main/assets/css/agent.css \
  modules/ndopify-partner-central/src/main/assets/css/partner-central.css \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/listing-card.html \
  docs/references/design/components.md \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt
git commit -m "feat(npc): port the agent profile's WhatsApp action and fixed headings" -m "Refs #803"
```

### Task 2: Drop the dynamic performance heading and `own` flag from the profile view models (AC3)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceCopy.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileControllerTest.kt`

**Interfaces:**
- Consumes: the template from Task 1 now renders the « Performance » heading itself; `PerformanceRules` and the remaining `PerformanceCopy` labels build the period links and metric rows.
- Produces (interface change, stated for callers):
  - `AgentStatsSummaryView` loses `heading: String` (the template owns the fixed « Performance » heading, like *Annonces* and *À propos*).
  - `AgentStatsSummaryViews.of(agentId: Long, page: Int, back: String?, period: AgentStatsPeriod, performances: List<AgentStats>?, formatter: TenantFormatter): AgentStatsSummaryView` — no `own` parameter.
  - `AgentProfileViews.of(agent: Agent, listings: AgentListingsPage?, images: Map<Long, List<ListingImage>>, locations: Map<Long, Location>, performance: List<AgentStats>?, period: AgentStatsPeriod, formatter: TenantFormatter, back: String?): AgentProfileView` — no `own` parameter.
  - `PerformanceCopy.OWN_HEADING` / `PEER_HEADING` removed.
  - Dependency kind behind these seams: in-process pure functions (no remote adapter); tests cross the same public `of(...)` functions the controller calls, with no fake (`DEEP-5`). Design weighed against keeping a fixed `heading` property on the view: the template already holds the other fixed headings (*Annonces*, *À propos*) and a constant heading plus the `own` branch is dead code after AC3 (chosen: drop both; `DEEP-7`).

- [ ] **Step 1: Update the failing view/controller tests**

In `AgentStatsSummaryViewsTest`:
- change the helper to
```kotlin
private fun summary(
    period: AgentStatsPeriod = AgentStatsPeriod.LAST_12_MONTHS,
    performances: List<AgentStats>? = PERFORMANCES,
    page: Int = 1,
    back: String? = null,
) = AgentStatsSummaryViews.of(30, page, back, period, performances, formatter)
```
- replace the first test with
```kotlin
@Test
fun `AC3 - the summary carries the period links for the default and all-time periods`() {
    val peer = summary()

    assertEquals(
        listOf(
            PerformancePeriodLinkView("12 derniers mois", "/agent?id=30", true),
            PerformancePeriodLinkView("Tout le temps", "/agent?id=30&period=all", false),
        ),
        peer.periods,
    )

    val allTime = summary(period = AgentStatsPeriod.ALL_TIME, page = 2, back = "/listings/501")
    assertEquals(
        listOf(
            PerformancePeriodLinkView("12 derniers mois", "/agent?id=30&page=2&back=/listings/501", false),
            PerformancePeriodLinkView(
                "Tout le temps",
                "/agent?id=30&page=2&back=/listings/501&period=all",
                true,
            ),
        ),
        allTime.periods,
    )
}
```
- replace the last test's name and body with
```kotlin
@Test
fun `AC5 - null performances produce the unavailable view with no periods or cards`() {
    val view = summary(performances = null)

    assertTrue(view.unavailable)
    assertEquals(emptyList(), view.periods)
    assertEquals(emptyList(), view.types)
    assertFalse(view.emptyPeriod)
}
```
- delete every `own` argument and `heading` assertion from the file.

In `AgentProfileViewsTest`:
- remove `own: Boolean = false` from the `profile(...)` helper and its `own` argument in `AgentProfileViews.of(...)`;
- in `of - the performance summary`, remove `own = true,` and the `heading` assertions (`"Ma performance"`, `"Performance"`), keeping the period-links, rate and unavailable assertions (the AC3 heading is pinned by the template tests of Task 1).

In `AgentProfileControllerTest`:
- remove `assertEquals("Performance", defaultView.performance.heading)` from `AC1 - the default period reads the trailing 12 months while ?period=all reads all time`;
- replace `AC1 - the own profile is marked own while a peer profile is not` with
```kotlin
@Test
fun `AC3 - an own profile builds its performance summary from the viewed agent`() {
    doReturn(ProfileFixtures.AGENT).whenever(agentClient).get(20)

    val own = model(mvc.perform(get("/agent?id=20")).andReturn())["profile"] as AgentProfileView

    assertEquals(20L, own.id)
    verify(agentClient).stats(20L, AgentStatsPeriod.LAST_12_MONTHS)
    assertFalse(own.performance.unavailable)
}
```
and add `import kotlin.test.assertFalse`;
- remove `assertEquals("Performance", view.performance.heading)` from `AC5 - a failed performance read leaves the profile rendered` and from `AC6 - another agent of the tenant is readable by the signed-in agent`.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='AgentStatsSummaryViewsTest,AgentProfileViewsTest,AgentProfileControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the tests call `of(...)` without `own` and reference no `heading`, while `AgentStatsSummaryViews.of` / `AgentProfileViews.of` still require `own` and `AgentStatsSummaryView` still carries `heading`.

- [ ] **Step 3: Remove the dynamic heading and `own` flag**

- `AgentStatsSummaryView.kt`: drop `val heading: String,` from the data class; update its KDoc to: "The compact *Performance* section on the agent profile. When [unavailable] is true the section renders only the warning (no periods nor cards). Otherwise [periods] are the two period anchors, [types] are Location then Vente, and [emptyPeriod] is true when neither type is active." (no `[heading]`, no *Ma performance*).
- `AgentStatsSummaryViews.kt`: change the signature to
```kotlin
fun of(
    agentId: Long,
    page: Int,
    back: String?,
    period: AgentStatsPeriod,
    performances: List<AgentStats>?,
    formatter: TenantFormatter,
): AgentStatsSummaryView
```
delete `val heading = if (own) PerformanceCopy.OWN_HEADING else PerformanceCopy.PEER_HEADING` and both `heading = heading,` constructor arguments; update the KDoc: "Builds the compact *Performance* section of the agent profile from the server's raw counts, reusing [PerformanceRules] and the shared [PerformanceCopy] labels." and keep: "`null` performances mean the performance read failed: the unavailable view, with no period links nor cards. Otherwise [AgentProfileRules.periodUrl] keeps the viewed agent's id, page (above 1) and valid back link in both period anchors."; delete the `/** [own] is true ... */` line.
- `AgentProfileViews.kt`: drop `own: Boolean,` from `of(...)`, drop `own,` from the `AgentStatsSummaryViews.of(...)` call, update the KDoc to drop the `[own]` sentence ("[performance] null is the unavailable performance state."); the rest unchanged.
- `AgentProfileController.kt`: remove `viewer.id == agent.id,` from the `AgentProfileViews.of(...)` call; update the class KDoc: "The viewed agent comes only from the `id` parameter; the viewer only from [CurrentAgent] for the page header and never selects the viewed agent." (drop "it marks the profile's own *Ma performance* heading"); keep `ProfileRules.header(viewer, model)` and `val viewer = currentAgent.get() ?: throw SignInRequiredException()`.
- `AgentProfileView.kt`: change the KDoc `*Ses annonces*` to `*Annonces*`.
- `PerformanceCopy.kt`: delete `const val OWN_HEADING = "Ma performance"` and `const val PEER_HEADING = "Performance"`; update the object KDoc to "The French copy shared by *Ma performance* and the agent profile's compact *Performance* section: period labels, metric labels and definitions, and type labels. Status messages live only in `templates/fragments/performance-states.html`." (no `headings`).

- [ ] **Step 4: Run the tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='AgentStatsSummaryViewsTest,AgentProfileViewsTest,AgentProfileControllerTest,AgentProfileTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS. Then run the module's full verification: `mvn -pl modules/ndopify-partner-central -am verify` (ktlint, all tests including page-script tests and `BundledAssetsTest`, JaCoCo coverage gate; expected BUILD SUCCESS).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceCopy.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentStatsSummaryViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileControllerTest.kt
git commit -m "refactor(npc): drop the agent profile's dynamic performance heading" -m "Refs #803"
```

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so the observable layout checks are `manual` with the reason no runner checks them; the label, link attributes, heading text, absence states and unchanged pages are `covered` by the module's template, view, controller and bundle tests. Run the manual scripts on TEST after the deployment, with the approved prototype open for comparison, at 1440, 768, 390 and 320 px.

```yaml
- ac: AC1
  type: covered
  title: The WhatsApp action reads « WhatsApp » and keeps its link
  note: AgentProfileTemplateTest renders the profile through its controller and asserts the exact label « WhatsApp » (never « Contacter sur WhatsApp »), the WhatsApp icon, the https://wa.me/<digits> href, target="_blank", rel="noopener" and the action's absence when the agent has no WhatsApp number; the template decides this markup and TEST configuration cannot change it.

- ac: AC2
  type: manual
  title: The WhatsApp action sits in the identity column below the sectors
  as: a signed-in agent
  start: "partner-central: /agent?id=<a peer agent with a WhatsApp number>"
  steps:
    - Open Partner Central on TEST and sign in.
    - Open another agent's profile whose agent has a WhatsApp number (or your own profile from the account menu).
    - Look at the profile header at desktop width (1440 px), then at 768, 390 and 320 px (narrow the browser window).
    - Compare with the approved prototype page docs/prototype/partner-central/v2/agent.html (own profile: docs/prototype/partner-central/v2/agent-own.html).
  expect:
    - The WhatsApp action sits in the same column as the agent's name, below the sector chips.
    - At 390 and 320 px the action spans the full width of the identity column.
    - At 768 and 1440 px the action is left-aligned with the name at its natural width.
    - The action is visible and clickable, does not overlap or truncate the name, meta, since line or sector chips, and the page has no horizontal scroll at 320, 390, 768 or 1440 px.
  prototype: docs/prototype/partner-central/v2/agent.html
  note: no runner on — the profile configures no qa.ui; the layout depends on the real CSS bundle and names/sector chips, so it is checked in a browser. The same checks apply on your own profile from the account menu.

- ac: AC3
  type: covered
  title: The performance section heading reads « Performance » on every agent profile
  note: AgentProfileTemplateTest asserts the heading is exactly « Performance » on a peer profile, on the signed-in agent's own profile and in the unavailable performance state, never « Ma performance »; the heading is fixed French copy in templates/agent.html and TEST data or configuration cannot change it.

- ac: AC4
  type: manual
  title: The listings section heading reads « Annonces » on every agent profile
  as: a signed-in agent
  start: "partner-central: /agent?id=<a peer agent with listings>"
  steps:
    - Open Partner Central on TEST and sign in.
    - Open an agent profile whose agent has at least one published listing.
    - Look at the listings section below Performance at 390 px and at 1440 px.
    - Compare with the approved prototype page docs/prototype/partner-central/v2/agent.html.
  expect:
    - The listings section heading reads « Annonces », never « Ses annonces ».
    - A visible gap separates the « Annonces » heading from the first listing card at 390 px and 1440 px.
  prototype: docs/prototype/partner-central/v2/agent.html
  note: no runner on — the profile configures no qa.ui; the heading text, the unavailable state and the section's absence after a successful empty read are pinned by AgentProfileTemplateTest and the CSS margin by BundledAssetsTest, while the rendered gap is visible only in a browser with real listing cards.

- ac: AC5
  type: covered
  title: The standalone *Ma performance* page and the account menu stay unchanged
  note: PerformanceTemplateTest pins the standalone page's title and h1 « Ma performance » and the account-menu entry « Ma performance »; AgentProfileTemplateTest pins the account menu on the profile page; the agent-card, home, listing, visit and offer templates are untouched and their existing tests stay green.
```
