# Book a visit from the match card, in one compact line — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the visit detail inside a mandate's match card one compact line, let an accepted match without a visit book it from that card, and remove the *Planifier une visite* action from the customer's contact block.

**Architecture:** The approved v2 prototype is ported into the Thymeleaf templates and the module's bundled CSS. The shared `visit-detail` fragment gains a `compact` mode used only by the match card; the proposal cards keep their existing state wording. `MatchView.schedulable` (already built) drives the new no-visit box. `MandateVisitController` reads an optional `match` query parameter and preselects that accepted property, falling back to the first one.

**Tech Stack:** Kotlin, Spring Boot MVC, Thymeleaf, plain CSS in `src/main/assets/css` (bundled by `build-assets.mjs`), `kotlin.test` + `MockMvc`/Jsoup template tests.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/509 — approved prototype: `modules/ndopify-partner-central/src/main/html/v2/{mandate.html,mandate/visit.html,assets/css/visit.css,assets/css/home.css,assets/js/partner-central.js}`.

## Global Constraints

- **Scope:** only `modules/ndopify-partner-central`. No `ndopify-dto`, `ndopify-web-core` or `ndopify-server` change; `Shared code: none`.
- **Prototype is the appearance baseline** (DS-5): port it, do not redesign. Do not edit `DESIGN.md` or anything under `src/main/html/`; those files were approved and committed before this plan.
- **The 13 px row** is the approved appearance decision. Define it once as a named local custom property in `visit.css` with a comment naming #509; do not add a design-system token and do not repeat the value.
- **Dates:** use the existing `VisitCardView.whenLabel` / `VisitCardView.type`; never hard-code a date pattern or use a locale formatter (DRY-1, WEB-5).
- **No-JS baseline:** the box, its link and the preselection work from server-rendered HTML; a script only enhances (WEB-1, WEB-2).
- **French copy:** user-visible text in French; code, comments and docs in English (DOC-4).
- **Tests:** `kotlin.test` assertions and the module's existing `MockMvc`/Jsoup template tests; no new test framework (TDD-3).
- **Dead code:** remove what this change makes unused — `canScheduleVisit`, `.contact-card__actions` (YAGNI-2).
- **Verification:** `cd modules/ndopify-partner-central && mvn verify` must pass.

## Review Focus

1. **A 390 px card.** The date/time and medium must stay on one line without overflow; the CTA may drop under the information, right-aligned. A long date plus the icon is the likely break — test the requested and confirmed rows at the template level.
2. **The box condition.** *Aucune visite planifiée* must appear only for a `schedulable` match (accepted, no open visit) — never for proposed/expired matches or one whose visit is open, and never twice on the same card. Test all three cases.
3. **The `?match=` hand-edit.** An absent, unknown or foreign id must fall back to the first accepted property; a valid id must preselect that option server-side. Test both the controller model and the rendered selected option.
4. **The proposal card is not the match card.** `Propositions et visites` must keep its existing `Visite demandée · pour le …` display and its primary/outline CTA; a careless shared-fragment change would silently alter it. Keep its existing tests green.
5. **The contact block leaves no orphan.** No action row, no leftover margin/heading, no dead model attribute; `#contact-title` stays the schedule POST's return anchor. Test the absence.

---

### Task 1: Port the compact match visit row

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-detail.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html:512`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/visit.css`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardView.kt:9-12` (KDoc only)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt:1416-1465`

**Interfaces:**
- Consumes: `VisitCardView` — `whenLabel: String` (tenant date/time), `type: String` (`Sur place` / `Visite vidéo`), `status: VisitStatus`, `expiresIn: String?`, `video: Boolean`, `id: Long`, `coBrokerage`, `agent`.
- Produces: fragment `visit-detail :: detail(v, label, compact)` — the third parameter is a `Boolean`; `true` adds `visit-detail--match` and the compact row/secondary CTA. The proposal card passes `false` and renders as before.

- [ ] **Step 1: Update the two match-card visit tests to the compact row**

In `MandateTemplateTest`, replace the row assertions in `visits - a requested visit stays in its match card`:

```kotlin
assertEquals("sam. 7 novembre 2026 à 10:30", card.selectFirst("[data-visit-when]")?.text())
assertEquals("Sur place", card.selectFirst("[data-visit-medium]")?.text())
assertNull(card.selectFirst("[data-visit-kind]"))
assertEquals("Confirmer la visite", card.selectFirst("[data-visit-link]")?.text())
assertTrue(card.selectFirst("[data-visit-link]")!!.hasClass("btn--secondary"))
assertTrue(card.selectFirst("[data-visit-link]")!!.hasClass("btn--compact"))
```

In `visits - confirmed`, replace the kind/when assertions with:

```kotlin
assertEquals("sam. 7 novembre 2026 à 10:30", card.selectFirst("[data-visit-when]")?.text())
assertEquals("Sur place", card.selectFirst("[data-visit-medium]")?.text())
assertNull(card.selectFirst("[data-visit-kind]"))
assertEquals("Voir la visite", card.selectFirst("[data-visit-link]")?.text())
assertTrue(card.selectFirst("[data-visit-link]")!!.hasClass("btn--secondary"))
assertTrue(card.selectFirst("[data-visit-link]")!!.hasClass("btn--compact"))
```

Add one video-row test below them:

```kotlin
@Test
fun `visits - a video visit names its medium on the compact row`() {
    doReturn(VisitFixtures.NOW).whenever(clock).millis()
    withVisits(
        VisitFixtures.summary(
            VisitFixtures.requested().copy(mandateId = 201, matchId = 9001, type = VisitType.VIDEO),
        ),
    )

    val card = render(APPROVED).selectFirst("[data-match-id=9001]")!!

    assertEquals("Visite vidéo", card.selectFirst("[data-visit-medium]")?.text())
}
```

Leave the proposal-card test at `MandateTemplateTest.kt:610` asserting `Visite demandée` / `pour le …` unchanged — that is the Review Focus 4 guard.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest`
Expected: FAIL — `[data-visit-medium]` is null, `[data-visit-kind]` still renders, and the CTA is still `btn--primary` / `btn--outline`.

- [ ] **Step 3: Add the `compact` mode to `fragments/visit-detail.html`**

Change the fragment signature to `detail(v, label, compact)`, append the modifier, and branch the row and CTA:

```html
<div th:fragment="detail(v, label, compact)" class="visit-detail"
     th:classappend="${compact} ? ' visit-detail--match'"
     th:attr="data-state=${v.status.name().toLowerCase()},data-urgent=${v.urgent} ? '' : null">
    <p class="visit-detail__when">
        <!-- house / video icon unchanged -->
        <span th:if="${compact}"><span data-visit-when th:text="${v.whenLabel}">sam. 7 novembre 2026 à 10:30</span> ·
            <span data-visit-medium th:text="${v.type}">Sur place</span></span>
        <span th:unless="${compact}"><strong data-visit-kind th:text="${v.kindLabel}">Visite demandée</strong> ·
            <span data-visit-when th:text="${v.whenText}">pour le sam. 7 novembre 2026 à 10:30</span></span>
    </p>
    <!-- timer unchanged -->
    <a class="btn btn--compact visit-detail__cta" th:if="${v.status.name() == 'REQUESTED'}"
       th:classappend="${compact} ? 'btn--secondary' : 'btn--primary'"
       th:href="@{/visits/{id}(id=${v.id})}"
       th:attr="aria-label=|Confirmer la visite — ${label} — ${v.whenLabel}|" data-visit-link>Confirmer la visite</a>
    <a class="btn btn--compact visit-detail__cta" th:unless="${v.status.name() == 'REQUESTED'}"
       th:classappend="${compact} ? 'btn--secondary' : 'btn--outline'"
       th:href="@{/visits/{id}(id=${v.id})}"
       th:attr="aria-label=|Voir la visite — ${label} — ${v.whenLabel}|" data-visit-link>Voir la visite</a>
    <!-- co-brokerage agent card unchanged -->
</div>
```

Update the two call sites in `mandate.html`:
- proposal card (line 384): `detail(${row.visit}, ${row.client}, false)`
- match card (line 512): `detail(${match.visit}, ${match.title + ' · annonce n° ' + match.listingId}, true)`

Update the fragment's leading comment: the proposal card keeps the state words, the match card (`compact`) shows the date/time and the medium. Update `VisitCardView`'s KDoc: on a match card the compact row uses `whenLabel` and `type`, not `kindLabel` / `whenText` (the proposal card keeps those).

- [ ] **Step 4: Add the compact layout to `src/main/assets/css/visit.css`**

Port the approved prototype's `visit-detail--match` block (after the existing `.visit-detail__cta` rule):

- a local `--visit-detail-size: 13px` on `.visit-detail--match`, with a comment naming #509 and the approved prototype;
- one column on a phone: the `when` row, then the timer, then the CTA right-aligned (`justify-self: end`);
- from `640px`: `grid-template-columns: minmax(0, 1fr) auto`, the CTA in column 2 on the first row, the timer in column 1 on the second row;
- `.visit-detail__when` at `var(--visit-detail-size)`, `min-width: 0`;
- the co-brokerage agent card spans both columns.

Do not change the base `.visit-detail` rules; the proposal card keeps them.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest`
Expected: PASS, including the unchanged proposal-card test.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-detail.html \
        modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
        modules/ndopify-partner-central/src/main/assets/css/visit.css \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardView.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(partner-central): compact the match card's visit row (#509)"
```

---

### Task 2: Move the booking action into the accepted match card

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html:133-138, ~513`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css:1199-1202`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt:458`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchView.kt:34-35` (KDoc only)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt:919-955`

**Interfaces:**
- Consumes: `MatchView.schedulable: Boolean` (true for an ACCEPTED match with no open visit), `MatchView.id`, `MatchView.title`, `MatchView.listingId`, `MandateView.id`.
- Produces: rendered `[data-match-schedule]` box with a `[data-match-schedule-link]` → `/mandates/{mandateId}/visits?match={matchId}`. No new model attribute.

- [ ] **Step 1: Replace the contact-block tests with the card-box tests**

Replace the four `contact - …` tests (919-955) with:

```kotlin
@Test
fun `match - an accepted match without a visit books it from its card`() {
    withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED, proposedAt = proposedAt))
    doReturn(emptyList<VisitSummary>()).whenever(visitClient).search(AGENT.id, VisitRules.COUNTED, 20, 201L)

    val page = render(APPROVED)

    assertNull(page.selectFirst("[data-contact-actions]"))
    assertNull(page.selectFirst("[data-contact-schedule]"))

    val card = page.selectFirst("[data-match-id=9001]")!!
    val box = card.selectFirst("[data-match-schedule]")!!
    assertEquals("Aucune visite planifiée", box.selectFirst(".visit-detail__when")?.text())
    val action = box.selectFirst("[data-match-schedule-link]")!!
    assertEquals("Planifier une visite", action.text())
    assertEquals("/mandates/201/visits?match=9001", action.attr("href"))
    assertTrue(action.hasClass("btn--secondary"))
    assertTrue(action.hasClass("btn--compact"))
}

@Test
fun `match - no visit box once the accepted match has a visit`() {
    withVisits(VisitFixtures.summary(VisitFixtures.requested().copy(mandateId = 201, matchId = 9001)))

    val page = render(APPROVED)

    val card = page.selectFirst("[data-match-id=9001]")!!
    assertNull(card.selectFirst("[data-match-schedule]"))
    assertNull(page.selectFirst("[data-contact-actions]"))
}

@Test
fun `match - no visit box for a proposed match`() {
    withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.PROPOSED, proposedAt = proposedAt))

    assertNull(render(APPROVED).selectFirst("[data-match-schedule]"))
}

@Test
fun `match - no visit box on a landlord's mandate`() {
    assertNull(render(APPROVED.copy(mandateType = MandateType.LISTING)).selectFirst("[data-match-schedule]"))
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest`
Expected: FAIL — `[data-contact-actions]` still renders and `[data-match-schedule]` is absent.

- [ ] **Step 3: Implement the card box and remove the contact action**

In `mandate.html`:
- delete the `<p class="contact-card__actions" …>` block (lines 133-138);
- after the match visit block (line 513), add:

```html
<div class="visit-detail visit-detail--match" th:if="${match.schedulable}" data-match-schedule>
    <p class="visit-detail__when">
        <span class="visit-detail__icon" aria-hidden="true">
            <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"
                 aria-hidden="true" focusable="false"><rect x="3" y="5" width="18" height="16" rx="2"/>
                <path d="M3 10h18M8 3v4M16 3v4"/></svg>
        </span>
        <span>Aucune visite planifiée</span>
    </p>
    <a class="btn btn--secondary btn--compact visit-detail__cta" data-match-schedule-link
       th:href="@{/mandates/{id}/visits(id=${m.id},match=${match.id})}"
       th:attr="aria-label=|Planifier une visite pour ${match.title} · annonce n° ${match.listingId}|">Planifier une visite</a>
</div>
```

In `MandateController.kt`, delete the now-unused line `model.addAttribute("canScheduleVisit", section.matches.any { it.schedulable })` (458).

In `src/main/assets/css/home.css`, delete `.contact-card__actions { … }` and its comment (1199-1202). No production script changes: the contact link was server-rendered and `mandate.js` never handled it.

Update `MatchView.schedulable`'s KDoc: the match card books it, not the client's contact block.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest,MandateControllerTest`
Expected: PASS. The schedule POST's `#contact-title` anchor still exists.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
        modules/ndopify-partner-central/src/main/assets/css/home.css \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchView.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(partner-central): book an accepted match's visit from its card (#509)"
```

---

### Task 3: Preselect the accepted property on the schedule page

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitController.kt:76-89, 135-157`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitControllerTest.kt:121-135`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitTemplateTest.kt:117-151`

**Interfaces:**
- Consumes: `GET /mandates/{id}/visits?match={matchId}`; `Match.id`, `schedulable(agent, mandate)`.
- Produces: `show(id: String, match: String?, model: Model)` renders `MandateVisitForm(matchId = <selected>)`, where the value is the requested match's id when it is in the schedulable list, else `matches.first().id.toString()`.

- [ ] **Step 1: Update and add the controller tests**

In `MandateVisitControllerTest`:
- change the existing `show - the accepted matches …` expectation to `assertEquals(MandateVisitForm(matchId = "9001"), model(result)["form"])` (this covers the absent parameter);
- add a second accepted match fixture and the two tests:

```kotlin
private val second = MatchFixtures.MATCH_C.copy(id = 9002, mandateId = 201, status = MatchStatus.ACCEPTED)

@Test
fun `show - match preselects that accepted property`() {
    doReturn(listOf(match, second)).whenever(matchClient).search(listOf(201), listOf(MatchStatus.ACCEPTED))
    doReturn(emptyList<VisitSummary>())
        .whenever(visitClient).searchByMatches(AGENT.id, VisitRules.OPEN, listOf(9001L, 9002L))
    doReturn(
        listOf(
            MatchFixtures.LISTING_A.copy(title = "Nice apartment"),
            MatchFixtures.LISTING_C.copy(title = "Small apartment"),
        ),
    ).whenever(listingClient).searchByIds(any())

    val result = mvc.perform(get("/mandates/201/visits?match=9002")).andReturn()

    assertEquals(MandateVisitForm(matchId = "9002"), model(result)["form"])
}

@Test
fun `show - an unknown match falls back to the first accepted property`() {
    val result = mvc.perform(get("/mandates/201/visits?match=9999")).andReturn()

    assertEquals(MandateVisitForm(matchId = "9001"), model(result)["form"])
}
```

In `MandateVisitTemplateTest`, change the existing `assert 0 options selected` to:

```kotlin
assertEquals("9001", property.selectFirst("option[selected]")?.attr("value"))
```

and add:

```kotlin
@Test
fun `the match parameter preselects that property`() {
    val page = render(get("/mandates/201/visits?match=9002"))

    assertEquals("9002", page.selectFirst("select#matchId option[selected]")?.attr("value"))
}

@Test
fun `an unknown match falls back to the first accepted property`() {
    val page = render(get("/mandates/201/visits?match=9999"))

    assertEquals("9001", page.selectFirst("select#matchId option[selected]")?.attr("value"))
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateVisitControllerTest,MandateVisitTemplateTest`
Expected: FAIL — the form still has `matchId = null`, so no option is selected and `model(result)["form"]` is `MandateVisitForm()`.

- [ ] **Step 3: Implement the parameter and the fallback**

In `MandateVisitController.show`, add `@RequestParam(name = "match", required = false) match: String?` after the path variable, and render the form with the selected id:

```kotlin
val matches = schedulable(agent, mandate)
if (matches.isEmpty()) {
    return "redirect:/mandates/${mandate.id}"
}
return render(agent, mandate, matches, MandateVisitForm(matchId = preselected(match, matches)), emptyMap(), model)
```

Add the private helper:

```kotlin
/** The property the card that opened the page named, or the first accepted one: a hand-edited id never leaves the picker empty. */
private fun preselected(match: String?, matches: List<Match>): String =
    match?.trim()?.toLongOrNull()
        ?.takeIf { id -> matches.any { it.id == id } }
        ?.toString()
        ?: matches.first().id.toString()
```

Update the class KDoc to say the page is reached from an accepted match's card, and that `?match=` preselects it (falling back to the first accepted property). Import `org.springframework.web.bind.annotation.RequestParam`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateVisitControllerTest,MandateVisitTemplateTest`
Expected: PASS — valid id selected, unknown/absent id falls back to 9001, the form still posts without JS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitController.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitControllerTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitTemplateTest.kt
git commit -m "feat(partner-central): preselect the match on the visit page (#509)"
```

---

### Task 4: Update the module documentation and verify the module

**Files:**
- Modify: `modules/ndopify-partner-central/CLAUDE.md:440-449`

**Interfaces:**
- Consumes: the behaviour delivered by Tasks 1-3.
- Produces: the module's page documentation matching the code (DOC-3).

- [ ] **Step 1: Rewrite the mandate page's visit and schedule sentences**

In the mandate-page bullet (the sentence that starts "When a signed search has an ACCEPTED match without an open visit …"), replace the contact-block action with the card action and describe the compact row:

- an accepted match's visit is one compact row: the tenant-formatted date/time (`whenLabel`), then the medium (`type`: *Sur place* / *Visite vidéo*), 13 px, the timer under it, and the secondary compact CTA (*Confirmer la visite* / *Voir la visite*);
- an accepted match without an open visit shows the same grey box in its card with *Aucune visite planifiée* and *Planifier une visite* → `GET /mandates/{id}/visits?match={matchId}`;
- the contact block no longer carries the action; the schedule page preselects the named match and falls back to the first accepted property when the parameter is absent or unknown.

Keep the existing `#contact-title` return-anchor sentence and the `visitOutcome` flash description; only the entry point and the row change.

- [ ] **Step 2: Run the module's full verification**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: `BUILD SUCCESS` — ktlint, the template/controller tests, the page-script tests, and the coverage gate.

- [ ] **Step 3: Commit**

```bash
git add modules/ndopify-partner-central/CLAUDE.md
git commit -m "docs(partner-central): document the match card's visit action (#509)"
```

---

## Out of scope

- The proposal cards of a listing's mandate (`Propositions et visites`): they keep their current visit wording and CTA.
- Any data or rule change to `MatchView`, `VisitCardView`, `VisitCards` or `MandateVisitRules`: the data already exists. Only the KDoc updates named in Tasks 1-3 are in scope.
- The v2 prototype files: they are approved and committed with this plan's publication; implementation does not touch them.
