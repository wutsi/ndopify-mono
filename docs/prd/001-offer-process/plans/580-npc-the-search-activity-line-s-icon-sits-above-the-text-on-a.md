# The Card's Search Activity Line — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On the Espace agent's home, a mandate card's search activity line shows its chart icon on the middle of the
text's first row again, at 390 px and 1440 px, by restoring the `align-items: center` declaration #534's port dropped
from `.mandate-card__search-stats` — in the served CSS and in the standing prototype — without touching the line's
44 px tap target.

**Architecture:** `modules/ndopify-partner-central` only: two CSS files get one declaration each (plus the approved
prototype's comment), and `BundledAssetsTest` gains one regression test on the built bundle. No template, view,
controller, model attribute, script, DTO, server, `ndopify-web-core` or migration change. `Shared code: none`.

**Tech Stack:** CSS concatenated and minified by `build-assets.mjs` (esbuild) in `generate-resources`; JUnit 5 with
`kotlin.test` in `BundledAssetsTest`, which reads `public/assets/dist/app.min.css` from the classpath.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/580 — the enriched story (its *Measured today*, *Acceptance
criteria*, *Risks*, *Assumptions* and *Prototype* sections) is the design artifact. The approved prototype is the
baseline to port, never to redesign:

- [prototype/assets/css/app.css:2148-2153](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/assets/css/app.css) — the rule this story restores, with its comment;
- [prototype/mandates.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/mandates.html) — `?state=cards`, the card's activity line as approved;
- [docs/prd/001-offer-process/README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/README.md) — PRD-001, the product input.

There is no open story-level prerequisite: #534 (the line's wrap and offer segment, whose port dropped this
declaration) is merged, and a closed story is not a `blockedBy` link. The prototype is approved with delta: none, so
this plan ports a declaration, not a design.

The measurements below come from the story's *Measured today* table: the served CSS puts the icon 10.6 px above the
text at 390 px and 1440 px; with the declaration restored, and in the approved prototype, the gap is 0.7 px (the icon's
own `margin-top: .1em`, half-shifted by the centring).

## Global Constraints

- **Module:** `modules/ndopify-partner-central` only. Two CSS files and one test class; no template, controller, view,
  rules object, script, `pom.xml`, `docs/`, `DESIGN.md`, DTO, server, web-core, e-signature or web change, and no
  release (`Shared code: none`).
- **DS-1, DS-2:** the existing `.mandate-card__search-stats` rule and the existing flex container; no new colour, size,
  radius, spacing value, custom property, class, variant, media query or component.
- **DS-5:** the approved prototype is ported as it stands — the three declarations of its `.mandate-card__search-stats`
  rule and its comment, verbatim. Any other deviation is named in the PR and shown to the approver.
- **A11Y-6:** the link's 44 px target stays `min-height: var(--target)`; neither the declaration nor its rule is
  removed, and `.search-stats > a` is not edited.
- **A11Y-8, WEB-3:** the phone layout is unchanged — no horizontal scroll at 320 px, one column, nothing hover-only;
  the fix changes vertical alignment inside an existing 44 px row, not the row's height or the wrapping.
- **WEB-1:** the alignment comes from the served CSS alone; the page script only fills `[data-search-stats-link]`'s
  text and `href` and never sets a layout property.
- **DRY-1, SOC-1, SOC-4:** one rule holds the alignment, in each tree's own `home.css`; the declaration is not copied
  into a template, an inline `style`, `offers.css` or a second selector.
- **KISS-1, YAGNI-1:** one declaration per file, the comment, and one test method. No `!important`, no negative margin,
  no absolute positioning, no new helper, no refactor of `.search-stats`, `.icon` or `.listing-stats`.
- **TDD-2, TDD-3, TDD-4:** the regression test is written and seen red before the served CSS changes, asserts the built
  bundle's public output (not a private rule), and uses the repository's `kotlin.test` assertions in the existing
  `BundledAssetsTest`.
- **DOC-3:** the approved prototype's comment (*"The card's link is a target; its icon keeps to the middle of that first
  line."*) travels with the declaration into both files; no `CLAUDE.md`, `DESIGN.md` or `README.md` edit.

## Review Focus

1. **The declaration lands on the wrong selector.** On `.search-stats` it would centre the mandate page's activity line
   and drag `.listing-stats`' icon off its first line — pages this story excludes. Pinned by Task 2's test, whose
   assertion names `.mandate-card__search-stats`, and by the diff touching that one selector.
2. **The tap target shrinks to make the icon look aligned.** Removing `min-height: var(--target)` from
   `.search-stats > a`, or setting the anchor to `align-items: flex-start`, trades an accessibility MUST (A11Y-6) for a
   pixel. Pinned by Task 2's second assertion and by Task 2's step that forbids editing `.search-stats > a`.
3. **Production is fixed and the record is not, or the reverse.** #534's port is exactly the case of one copy written
   and the other dropped. Pinned by Task 1 (the standing prototype) plus Task 2 (the served CSS), each with its own
   check.
4. **The correction becomes an app-wide icon change.** `.icon` (`margin-top: .1em`) is shared by every line in the app;
   "fixing" it there moves every icon beside every text. Pinned by the diff touching no `.icon` rule and by AC-5's
   check of the listing cards.
5. **The v2 standing prototype is edited too.** `src/main/html/v2/` never received #534's wrap, so its one-row line is
   already centred (0.6–0.7 px) and #534's plan put `v2/` out of scope. Pinned by the diff not touching `v2/`.
6. **The test pins the selector but not the geometry.** A bundle test cannot measure alignment, so a green test plus a
   visually broken line is possible if the declaration is correct but a later rule overrides it. Pinned by Task 2's and
   Task 3's browser checks of the actual page at 390 px and 1440 px, not by the test alone.

---

## Task 1: Restore the approved rule in the standing prototype

The standing prototype is the design record the production templates were derived from, so the record is corrected
first; `src/main/html/` is never served and nothing tests it, which is why this task's verification is a measurement,
not a test.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/assets/css/home.css:515-518`
  (`.mandate-card__search-stats`)

**Interfaces:**
- Produces: `.mandate-card__search-stats { position: relative; z-index: 1; align-items: center; }` under the approved
  prototype's comment, in the v1 prototype tree — the record Task 2's served CSS must match.

- [ ] **Step 1: Add the comment and the declaration**

Replace the block at `home.css:515-518` with the approved prototype's rule, comment included (it sits above the
selector, as in `app.css:2148`):

```css
/* The card's link is a target; its icon keeps to the middle of that first line. */
.mandate-card__search-stats {
    position: relative;
    z-index: 1;
    align-items: center;
}
```

Change nothing else in the file: `.search-stats`, `.search-stats > a` and `.listing-stats` above it stay byte-identical.

- [ ] **Step 2: Measure the prototype at 390 px and 1440 px**

Open `modules/ndopify-partner-central/src/main/html/index.html` in a browser, set the viewport to 390 px, then 1440 px.
On the *Active* search card whose activity line is filled at load (mandate 204, *6 biens · 3 intéressés · 3 visites · 2
offres*), inspect the `<svg class="icon">` and the `<a>`'s text `<span>`: each box's vertical centre (`top + height/2`)
must be within 1 px of the other. Expected: 0.7 px, the same as `docs/prd/001-offer-process/prototype/mandates.html?state=cards`
measures. Before this edit the same measurement is 10.6 px.

- [ ] **Step 3: Commit**

```bash
git add modules/ndopify-partner-central/src/main/html/assets/css/home.css
git commit -m "docs(npc): centre the card activity line's icon in the standing prototype" -m "Refs #580"
```

## Task 2: Restore the rule in the served CSS, pinned by a bundle test

**Files:**
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css:643-646` (`.mandate-card__search-stats`)

**Interfaces:**
- Consumes: Task 1's declaration text, so the two trees agree.
- Produces: the bundle rule `.mandate-card__search-stats{position:relative;z-index:1;align-items:center}` that the new
  test asserts, and that Task 3's browser check measures.

- [ ] **Step 1: Write the failing test**

Add one method to `BundledAssetsTest`, beside `alertTitlesAreBodySizeWhateverTheirHeadingLevel`:

```kotlin
    @Test
    fun theMandateCardActivityLineCentresItsIconOnTheText() {
        val css = resource("public/assets/dist/app.min.css")
        assertTrue(
            Regex("\\.mandate-card__search-stats[^{}]*\\{[^}]*align-items:center").containsMatchIn(css),
            "the card's activity line centres its icon on its text",
        )
        assertTrue(
            Regex("\\.search-stats>a[^{}]*\\{[^}]*min-height:var\\(--target\\)").containsMatchIn(css),
            "the activity line's link keeps its 44px tap target",
        )
    }
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=BundledAssetsTest`

Expected: FAIL — `the card's activity line centres its icon on its text`; the first regex does not match the built
bundle, while the second already passes. (`generate-resources` builds `app.min.css` from `src/main/assets/css`, so the
run needs `npm ci`'s network once, as the existing bundle test does.)

- [ ] **Step 3: Add the comment and the declaration to the served CSS**

Replace `src/main/assets/css/home.css:643-646` with the same block as Task 1's — comment, `position`, `z-index`,
`align-items: center` — matching the approved prototype and the v1 record. `.search-stats`,
`.search-stats > a`, `.search-stats > a > span` and `.listing-stats` stay untouched; no `!important`, no inline style,
no template edit.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=BundledAssetsTest`

Expected: PASS, all methods green.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/assets/css/home.css \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt
git commit -m "fix(npc): align the card's search activity icon with its text" -m "Refs #580"
```

## Task 3: Verify the page and the excluded surfaces

**Files:**
- No edit. Reads `modules/ndopify-partner-central/src/main/assets/css/home.css` and the running home page.

**Interfaces:**
- Consumes: Task 2's bundle and Task 1's record.
- Produces: the PR's verification evidence — the red → green sequence, the 390/1440 px measurement and the untouched
  surfaces.

- [ ] **Step 1: The module's build**

Run: `cd modules/ndopify-partner-central && mvn verify`

Expected: BUILD SUCCESS (ktlint, the full test suite, the page-script tests and the coverage gate).

- [ ] **Step 2: Measure the served page at 390 px and 1440 px**

Open `/` on a running Partner Central (`mvn spring-boot:run`, signed in, mandate 204's card) at 390 px and 1440 px. The
activity line's icon centre and its text's centre differ by at most 1 px (expected 0.7 px). If no local server is
available, measure the same three declarations on the built bundle's rule and record in the PR that the visual check
was done on the prototype and the bundle.

- [ ] **Step 3: Check the surfaces the story excludes**

At 390 px, on the same run:
- a **listing** card's `.listing-stats` line keeps its icon on the first line, unchanged;
- the **mandate page**'s activity line (`/mandates/{id}` of a search, a `.search-stats` with no `<a>`) is unchanged in
  alignment and size;
- the card's activity link still measures 44 px tall, its text the only visible part;
- with JavaScript disabled, the line is still aligned (it is the server's markup and CSS).

- [ ] **Step 4: Pull request**

Open the PR on the story's branch with `Refs #580`; its description states the red → green sequence (TDD-1), the
390/1440 px measurement before (10.6 px) and after (0.7 px), and that the change is the approved prototype's rule
with no deviation (DS-5). No release, no deploy order.
