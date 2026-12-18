# #743 One section block — spacing, headings, empty state — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** One section block contract across Partner Central, the e-signature portal and ndopify-web: `.section` has no own margin, padding or border, a `.section-list` owns the gap, h2 is one `--step-h3` label and h3 one Lora `--step-h4` sub-block title, no intro paragraph sits under a section heading by default, one `.section-empty` light box holds empty states, and ndopify-web's marketing bands become the documented `.band` exception.

**Architecture:** Port the approved prototypes (`docs/prototype/partner-central/v2/`, `docs/prototype/web/v2/`, `docs/prototype/esignature/`) into the production stylesheets and Thymeleaf templates of the three web apps. Each app keeps its own base stylesheet (`partner-central.css`, `styles.css`, `esignature.css`); page stylesheets lose their section, heading and empty-state overrides. The design-system rules are written once in `docs/references/design/components.md` and indexed from `DESIGN.md`. No Kotlin controller, DTO, server, API or JavaScript change.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, esbuild-bundled CSS/JS, JUnit 5 with `kotlin.test`, mockito-kotlin, jsoup, Maven.

**Spec:** [story #743](https://github.com/wutsi/ndopify-mono/issues/743) — the enriched body, acceptance criteria AC1–AC9, assumptions and the approved prototype note. Approved prototype (on `main`, 2026-12-18):
- [`docs/prototype/partner-central/v2/`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md) — `#743` row and `## To review #743`
- [`docs/prototype/web/v2/`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/web/v2/README.md) — `#743` row and `## To review #743`
- [`docs/prototype/esignature/`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/esignature/README.md) — `## Sections and empty state (#743)`

The approved prototype is the baseline: port its values and markup, do not redesign it. Real-browser critique was not run during grooming (no browser inventory); the visual smoke check is part of QA (AC9).

## Global Constraints

- **BIND-1:** follow [`AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and each touched module's instructions: [`ndopify-partner-central`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/AGENTS.md), [`ndopify-esignature`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/AGENTS.md), [`ndopify-web`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-web/AGENTS.md). Use `kotlin.test` assertions and mockito-kotlin; fragments are included, never copied; every page works without JavaScript.
- **DS-1 / DS-2 / DS-5:** use existing design tokens only (`--space-5`, `--space-2xl`, `--step-h3`, `--step-h4`, `--color-surface-alt` / `--surface-low`). No new hex, size, radius, spacing value, component or variant. The approved prototype is ported, never redesigned.
- **DRY-1 / SOC-1 / SOC-3 / SOC-4:** one base rule per app (`partner-central.css`, `styles.css`, `esignature.css`) owns the section contract, heading scale and empty box. Page stylesheets override none of them. The three apps do not share CSS assets; do not create shared infrastructure. The rule lives once in `docs/references/design/components.md` with one `DESIGN.md` index row per component.
- **YAGNI-1 / YAGNI-2:** no controller, DTO, endpoint, JavaScript, configuration or feature-flag change. Delete the obsolete rules and classes (`.home-section`, `.assignments__empty`, `.listing__section`, `.visit-block`, `.section--default`, `.section--secondary`, `.section__head`, the listed overrides) where this change reaches them.
- **WEB-1 / WEB-2 / WEB-3 / WEB-5 / A11Y-1 / A11Y-4:** server-rendered HTML only; no new script and no client-only state. Copy stays French and verbatim except the named removed intros. Headings keep their semantic level; empty/error/loading/denied states keep text, never colour alone. `[hidden] { display: none !important }` exists in every app.
- **TDD-1 / TDD-2 / TDD-3 / TDD-7 / TDD-8:** write each new test first and see it fail. Tests assert observable HTML/CSS (jsoup selectors, the built stylesheet, exact copy), use `kotlin.test`, and are named `AC<n> - …` after the criterion they prove. Every AC has a test except AC8 (documentation read) and AC9 (visual/no-JS manual check).
- **TEN-2 / PRIV-19:** no tenant-resolution, data or fixture change; existing fixtures stay synthetic.
- **DOC-3:** update only comments/KDoc made false by this change; put the rule in the Task 1 design docs, not in `AGENTS.md`.
- **Verification commands:**
  - Partner Central: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='BundledAssetsTest' -Dsurefire.failIfNoSpecifiedTests=false`; task tests similarly; final `mvn -pl modules/ndopify-partner-central -am verify`.
  - ndopify-web: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='BundledAssetsTest' -Dsurefire.failIfNoSpecifiedTests=false`; task tests similarly; final `mvn -pl modules/ndopify-web -am verify`.
  - e-signature: `mvn -Pfast -pl modules/ndopify-esignature -am test -Dtest='SectionStylesTest,OfferSignTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`; final `mvn -pl modules/ndopify-esignature -am verify`.

## Review Focus

1. **CSS source order and cascade.** Page stylesheets load after the base (`home.css`, `agent.css`, `listing.css`, `offers.css`, `performance.css`, `visit.css`, `document.css` after `partner-central.css`; `listing.css`, `proposal.css`, `visit.css` after `styles.css`). An override left behind, or a moved rule with lower specificity, silently defeats the reset. Pinned by the asset tests in Tasks 2, 6 and 8; check the built `app.min.css` order too.
2. **Hidden and conditional sections leaving a gap.** `.section-list` is a flex column with a gap; a section hidden with `[hidden]` or not rendered by `th:if` must leave neither gap nor separator. Watch index's conditional sections, mandate's conditional proposals/matches/terms/listing/co-brokerage/documents, listing's agent/about/details/send, and offer-show's conditional sheets/danger zones. Pinned by the template tests in Tasks 3–5 and 7.
3. **An empty state missed or its copy changed.** Every listed `.assignments__empty`, plain `<p>`, `field__hint` and own-style message becomes `.section-empty` with its verbatim words; `.match-fragment--empty` stays a fragment label. Pinned by Task 3–5 and 7–8 template tests and by the absence of `.assignments__empty` in the three stylesheet tests.
4. **Marketing band regression in ndopify-web.** The six marketing pages keep their padding, background and lead copy under `.band` / `.band--secondary` / `.band__head`; the link and 404 shell pages use the same `.band` shell so no `.section--default` survives. Check the band h2 now takes the shared `--step-h3`, and that `.section` loses its bulk padding. Pinned by Task 6's CSS test and Task 7's template tests.
5. **Shared listing content split.** `fragments/listing-body.html` is shared by `listing.html` and `match.html`; splitting `intro` / `sections` / `content` must keep one `.section-list` on each page (the match page adds *Votre agent* inside the same list) with no duplicated section markup and the existing heading/landmark order. Pinned by Task 7's `ListingTemplateTest` and `MatchTemplateTest`.

---

### Task 1: Document the section block and the marketing band (design system)

**Files:**
- Modify: `docs/references/design/components.md` (add `## Sections` and `## Band` before `## Not yet specified`)
- Modify: `DESIGN.md` (two rows in the `## Index` table after `Navigation`)

**Interfaces:**
- Consumes: the approved prototype's proposed *Sections* and *Band* entries (recorded in the designer's design note and the prototype READMEs).
- Produces: the canonical design-system rules other tasks cite as `DESIGN.md` › *Sections* and `DESIGN.md` › *Band*; anchors `#sections` and `#band`.

- [ ] **Step 1: Write the two entries in `docs/references/design/components.md`**, before `## Not yet specified`:

```markdown
## Sections

One section block across Partner Central, the e-signature portal and ndopify-web (established pattern; #743).

- **Container:** a page's sections live in a `.section-list` (`display: flex; flex-direction: column; gap: var(--space-5)`
  in Partner Central and the e-signature portal, `--space-2xl` = `calc(var(--space-xl) * 2)` in ndopify-web, both 3 rem).
  The list owns the gap; a `.section` has no margin, padding or border of its own, so a `[hidden]` section collapses
  and leaves no gap or separator. Every app keeps `[hidden] { display: none !important; }`. Nested sections (the
  listing verification checklist) use a nested `.section-list`.
- **Inside a section:** the direct-child rhythm stays (`> * + *` is `--space-3` in Partner Central and the e-signature
  portal, `--space-lg` in ndopify-web); not a flex column, which would stretch buttons and lone links to full width. In
  ndopify-web the base heading and paragraph margins are reset inside a section so it reads like Partner Central's.
- **Headings:** `h2` is a section title, a label: one size, `--step-h3`, set once in the base styles (ndopify-web
  aliases `--step-h3` to its responsive `--h3-size`). `h3` is a sub-block title: Lora at `--step-h4` in all three apps.
  No page overrides a section's h2/h3. Alert titles (`h1.alert__title`, `h2.alert__title`) keep their body-size rule;
  the e-signature contract's legal HTML (`.contract h3` / `h4`) keeps its own scale.
- **No intro paragraph:** the content starts under the h2; an explanation belongs in the empty state or a field hint.
  State panels (`.mandate-panel`, `.visit-panel`, `.visit-state`) are the exception: their paragraph is the content.
- **Empty state (`.section-empty`):** one light box — light surface fill (`--surface-low` / `--color-surface-alt`),
  `--space-4`-scale inset (`--space-xl` on ndopify-web), centred text, existing tokens. The copy rule is
  [*Empty states*](patterns.md#empty-states); a fragment's own empty label (`.match-fragment--empty`) is not a section
  empty state.
- **Where:** Partner Central's page sections (home, mandate, offer, listing, agent, login, performance, documents),
  the e-signature offer sheet, and ndopify-web's in-page listing, match (including the answer block) and visit
  sections. The visit state panels keep their own panel box and paragraph. The offer form's *Le bien* block and the
  document page's *Données lues* / *Pages* blocks are `.section` blocks in a `.section-list`, not exceptions.

## Band

The full-bleed marketing band of ndopify-web (established pattern, out of the Sections rule; #743). Partner Central
and the e-signature portal have no band.

- **Anatomy:** `<section class="band">` or `<section class="band band--secondary">`, with its content in a `.container`
  and an optional `.band__head` (`.band__head--prose` for a run of body copy) holding the band's h2 and lead paragraph.
- **Look:** `.band` keeps the marketing band padding (`clamp(3rem, 2rem + 6vw, 6rem)` block,
  `clamp(1rem, 5vw, 4rem)` inline) and the default white background; `.band--secondary` paints the pale blue
  `background-secondary`; `.band__head` keeps its spacing below the heading and its lead paragraphs' base copy and
  margins unchanged.
- **Not a section:** a band carries no `.section-list` gap and no `.section-empty`; it is not renamed `.section` so
  that `.section` / `.section-list` mean the shared section block across the three apps. Its headings follow the
  global heading scale (`h2` = `--step-h3`).
```

- [ ] **Step 2: Add the two index rows to `DESIGN.md`** in the `## Index` table, immediately after the `Navigation` row:

```markdown
| [Sections](docs/references/design/components.md#sections) | `components.md` |
| [Band](docs/references/design/components.md#band) | `components.md` |
```

- [ ] **Step 3: Verify the docs.**

Run: `grep -n '^## Sections\|^## Band' docs/references/design/components.md && grep -n 'components.md#sections\|components.md#band' DESIGN.md`
Expected: both headings and both index rows print.

- [ ] **Step 4: Commit.**

```bash
git add docs/references/design/components.md DESIGN.md
git commit -m "docs(design): document the section block and the marketing band" -m "Refs #743"
```

---

### Task 2: Partner Central shared section styles and override removal

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/css/partner-central.css` (base h2/h3, `.section`, `.section-list`, `.section-empty`, offer-form and confirm-mandate overrides)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css` (`.home-section` rules, agent-home workaround, `.assignments__empty`, group/offer titles, `.mandate-close` separator)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/agent.css` (profile section/h2 overrides; `.agent-hero` bottom margin)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/listing.css` (`.listing-publication__title`, `.listing-verification`, `.listing-sheet__block > h3`)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css` (`.offer-sheet` margins/headings, page-specific sheet margins, `.offer-form__section-title` group, `.offer-form__section-value`)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/performance.css` (`.performance-card > h2`)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/visit.css` (`.visit-group__title`, `.visit-panel__title`, `.visit-form__title`)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/document.css` (`.doc-pages-section > * + *`, `.doc-manage__title`, `.doc-reading > * + *`)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt`

**Interfaces:**
- Consumes: the approved [`docs/prototype/partner-central/v2/`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md) stylesheets.
- Produces: `.section` (no margin/padding/border), `.section-list` (`flex` column, gap `--space-5`), `.section-empty` (max-width none, padding `--space-4`, background `--color-surface-alt`, centred, child rhythm `--space-2`), base `h2 { font-size: var(--step-h3) }` and `h3 { font-size: var(--step-h4) }` in `partner-central.css`; no page override of section spacing, the heading scale or `.assignments__empty`.

- [ ] **Step 1: Write the failing asset tests in `BundledAssetsTest.kt`.** Replace the `.offer-form__section-title` assertion in `theOfferFormDeltaShipsWithItsTonesAndScopedTitles` with the scoped `.choices__legend` rule:

```kotlin
assertTrue(
    Regex("\\[data-page=[\"']?offer-form[\"']?\\][^{]*\\.choices__legend").containsMatchIn(css),
    "the offer form's fieldset legends stay scoped to the offer form",
)
assertFalse(css.contains(".offer-form__section-title"))
assertFalse(css.contains(".offer-form__section-value"))
```

Add:

```kotlin
@Test
fun `AC1 - a section has no own spacing and its section list owns the gap`() {
    val css = resource("public/assets/dist/app.min.css")
    val section = Regex("(?<![\\w.-])\\.section\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
    assertTrue(
        section.contains("margin:0") && section.contains("padding:0") && section.contains("border:0"),
        "a section has no margin, padding or border of its own: $section",
    )
    val list = Regex("(?<![\\w.-])\\.section-list\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
    assertTrue(
        list.contains("display:flex") && list.contains("flex-direction:column") && list.contains("gap:var(--space-5)"),
        "the section list owns the 3rem gap: $list",
    )
    assertTrue(css.contains(".section>*+*{margin-top:var(--space-3)}"), "the direct-child rhythm stays")
    assertFalse(css.contains(".home-section"), "no .home-section rule remains")
    assertFalse(Regex("\\[data-page=[\"']?agent-home[\"']?\\]").containsMatchIn(css), "no agent-home hidden-sibling workaround")
    assertFalse(
        Regex("\\[data-page=[\"']?agent[\"']?\\]\\s*\\.section\\s*\\{").containsMatchIn(css),
        "no per-page section spacing override",
    )
}

@Test
fun `AC3 - the section and sub-block headings share one scale`() {
    val css = resource("public/assets/dist/app.min.css")
    val h2 = Regex("(?<![\\w.-])h2\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
    val h3 = Regex("(?<![\\w.-])h3\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
    assertTrue(h2.contains("font-size:var(--step-h3)"), "h2 is the section label at --step-h3: $h2")
    assertTrue(h3.contains("font-size:var(--step-h4)"), "h3 is the sub-block title at --step-h4: $h3")
    listOf(
        "\\[data-page=[\"']?agent[\"']?\\]\\s*\\.section\\s*>\\s*h2",
        "\\[data-page=[\"']?agent-home[\"']?\\]\\s*\\.home-section\\s*>\\s*h2",
        "\\.performance-card\\s*>\\s*h2",
        "\\.listing-publication__title",
        "\\.listing-verification\\s*>\\s*section\\s*>\\s*h2",
        "\\.listing-sheet__block\\s*>\\s*h3",
        "\\.offer-sheet h2",
        "\\.offer-sheet h3",
        "\\.visit-panel__title",
        "\\.visit-form__title",
        "\\.visit-group__title",
        "\\.home-offers__title",
        "\\.matches__group-title",
        "\\.offer-form__section-title",
        "\\.doc-manage__title",
        "body\\[data-page=[\"']?confirm-mandate[\"']?\\]\\s*\\[data-confirm-state\\]\\s*>\\s*h2",
    ).forEach { selector ->
        assertFalse(Regex(selector).containsMatchIn(css), "no heading override $selector")
    }
}

@Test
fun `AC5 - one empty state box replaces assignments__empty`() {
    val css = resource("public/assets/dist/app.min.css")
    val empty = Regex("(?<![\\w.-])\\.section-empty\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
    assertTrue(
        empty.contains("padding:var(--space-4)") &&
            empty.contains("background:var(--color-surface-alt)") &&
            empty.contains("text-align:center"),
        "the empty box is the shared light box: $empty",
    )
    assertTrue(css.contains(".section-empty>*+*{margin-top:var(--space-2)}"), "its paragraphs keep a small rhythm")
    assertFalse(css.contains(".assignments__empty"), "no .assignments__empty rule remains")
}
```

- [ ] **Step 2: Run the tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='BundledAssetsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL on `AC1`, `AC3`, `AC5` and the offer-form assertions (the old rules are still bundled).

- [ ] **Step 3: Port the approved CSS.**

`partner-central.css`:
- Base `h2` becomes `font-size: var(--step-h3)` and `h3` `font-size: var(--step-h4)`, with the `DESIGN.md` › *Sections* comment.
- Replace `.section { margin-top; padding-top; border-top }` with `.section { margin: 0; padding: 0; border: 0; }`; add `.section-list { display: flex; flex-direction: column; gap: var(--space-5); }`; keep `.section > * + * { margin-top: var(--space-3); }`.
- Add `.section-empty` (`max-width: none; padding: var(--space-4); background: var(--color-surface-alt); text-align: center;`), `.section-empty > * + * { margin-top: var(--space-2); }`, `.section-empty p { margin-inline: auto; }`.
- In the `[data-page="offer-form"]` rule keep only `.choices__legend` (same font rules); delete `.offer-form__section-value`. Delete `body[data-page="confirm-mandate"] [data-confirm-state] > h2` (keep the column and h1 exception and update its comment).

`home.css`: delete `.home-section + .home-section`, `.mandate-progress + .home-section`, `.mandate-contact + .mandate-progress`, `[data-page="agent-home"] .home-section`, `[data-page="agent-home"] .home-section:not([hidden]) ~ .home-section`, `.home-section > * + *`, `[data-page="agent-home"] .home-section > h2`, `.matches__group-title` (keep `.matches__group-title + .assignments`), `.assignments__empty`, `.home-section + .mandate-close, .offer-sheet + .mandate-close`, `[data-page="agent-home"] .visit-group__title`, `.home-offers__title`.

`agent.css`: delete `[data-page="agent"] .section` and both `[data-page="agent"] .section > h2` rules; add `.agent-hero { margin-bottom: var(--space-5); }` (keep the existing `.agent-hero` grid rule and add the property to it).

`listing.css`: delete `.listing-publication__title`; change `.listing-verification > section { margin-top: var(--space-3); }` to `.listing-verification > .section-list { margin-top: var(--space-3); }`; delete `.listing-verification > section > h2`; replace `.listing-sheet__block > h3 { margin: 0 0 var(--space-3); font-size: var(--step-h4); }` with `.listing-sheet__block > * + * { margin-top: var(--space-3); }`.

`offers.css`: delete `.offer-sheet`, `.offer-sheet h2`, `.offer-sheet h3`, `[data-page="offer"] .offer-sheet, [data-page="offer-received"] .offer-sheet`; update comments that name `.home-section` as the sheet wrapper. Keep `.offer-meta ~ .offer-state`, `.offer-ending__form` and the other panel rules.

`performance.css`: delete `.performance-card > h2`.

`visit.css`: delete `.visit-group__title`, `.visit-panel__title`, `.visit-form__title`.

`document.css`: delete `.doc-pages-section > * + *`, `.doc-manage__title`, `.doc-reading > * + *`.

- [ ] **Step 4: Run the tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/assets/css/partner-central.css \
  modules/ndopify-partner-central/src/main/assets/css/home.css \
  modules/ndopify-partner-central/src/main/assets/css/agent.css \
  modules/ndopify-partner-central/src/main/assets/css/listing.css \
  modules/ndopify-partner-central/src/main/assets/css/offers.css \
  modules/ndopify-partner-central/src/main/assets/css/performance.css \
  modules/ndopify-partner-central/src/main/assets/css/visit.css \
  modules/ndopify-partner-central/src/main/assets/css/document.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt
git commit -m "feat(npc): port the shared section block styles" -m "Refs #743"
```

---

### Task 3: Partner Central home, login, agent and performance templates

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/index.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/login.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/agent.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/performance-states.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/login/LoginTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceTemplateTest.kt`

**Interfaces:**
- Consumes: Task 2's `.section`, `.section-list`, `.section-empty` styles.
- Produces: index's six sections in one `.section-list`; login's join section in a `.section-list` inside the `column stack` email step; agent profile's three sections in one `.section-list`; `performance-states :: noActivity` renders `<p class="section-empty">Aucune activité</p>`.

- [ ] **Step 1: Write the failing template tests.**

In `HomeTemplateTest`:
```kotlin
@Test
fun `AC2 - the home sections are section blocks in one section list`() {
    val page = render(get("/"))

    val sections = page.select("main .section-list > section.section")
    assertEquals(6, sections.size)
    assertTrue(page.select(".home-section").isEmpty())
    assertEquals("last", sections.last()?.attr("data-profile"))
}

@Test
fun `AC4 - the home sections have no intro paragraph under their headings`() {
    val text = render(get("/")).text().replace('\u00A0', ' ')

    listOf(
        "Mandat exclusif : acceptez ou refusez avant la fin du délai.",
        "Les négociations reçues et envoyées.",
        "Un autre agent organise ces visites de votre bien",
        "Vos mandats, de l'approbation à la fermeture.",
    ).forEach { assertFalse(text.contains(it), "intro still present: $it") }
}

@Test
fun `AC5 - the home empty states are the section-empty box`() {
    val page = render(get("/"))
    val visits = page.selectFirst("[data-visits-empty]")!!
    val mandates = page.selectFirst("[data-mandates-empty]")!!
    assertTrue(visits.hasClass("section-empty"))
    assertTrue(mandates.hasClass("section-empty"))
    assertEquals("Aucun mandat en cours : acceptez-en un pour le retrouver ici.", mandates.text())
}
```
Keep the existing empty-state fixtures in `HomeTemplateTest` (the default render already carries both empty-state paragraphs, one hidden) and the exact copy assertions. Rewrite `AC9 - Offres intro follows the configured days` and the other test that asserts `Les négociations reçues…` (around the `Offres` section test) so they assert the intro is absent instead of present: delete the old copy assertions and assert `assertFalse(section.text().contains("Les négociations"))`. Update `profile nudge follows the queue` to select `.section-list > .section` (or `.section`) instead of `.home-section`.

In `LoginTemplateTest`, add:
```kotlin
@Test
fun `AC2 - the join section is a section block inside a section list`() {
    val page = render()
    val join = page.selectFirst("#join-title")!!.parent()!!
    assertTrue(join.hasClass("section"))
    assertEquals("section-list", join.parent()?.className())
}
```
(use the test class's existing `render` helper and model; the join section is rendered on the email step).

In `AgentProfileTemplateTest`:
- Update the existing e-sibling assertions (`hero.elementSiblingIndex() < section.elementSiblingIndex()` etc.) because the sections now share a `.section-list` parent: compare rendered order in `page.html()` or compare `#performance`, `#listings`, `#about-title` document positions instead of sibling indexes.
- Add `AC2 - the agent profile sections are section blocks in one section list` asserting `page.selectFirst(".section-list")` holds `#performance`, `#listings` and the about section as direct `section.section` children, no `.home-section`, and `.agent-hero` is outside the list.
- Update `AC4 - inactive type and empty period render Aucune activité` / `AC5 - …` to assert each `Aucune activité` paragraph `hasClass("section-empty")`.

In `PerformanceTemplateTest`, in `AC6 - inactive type and empty period render Aucune activité`, assert `partialCards[1].selectFirst("p")!!.hasClass("section-empty")` and both empty-card paragraphs have the class.

- [ ] **Step 2: Run the tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeTemplateTest,LoginTemplateTest,AgentProfileTemplateTest,PerformanceTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — sections still `.home-section`, intros present, empty states lack `section-empty`.

- [ ] **Step 3: Implement the templates.**

- `index.html`: wrap the six sections from `data-assignments-section` through the profile section in `<div class="section-list">…</div>`; change every `class="home-section"` to `class="section"` (keep `listing-visits`); delete the four intro paragraphs (the paragraph under `Mandats proposés`, the `Offres` intro `th:text` paragraph, the `Visites d'autres agents` paragraph, the `Mes mandats` paragraph); change `class="assignments__empty"` on `[data-visits-empty]` and `[data-mandates-empty]` to `class="section-empty"`. Keep the `data-*` hooks and all copy of the empties.
- `login.html`: add `stack` to the email step (`<section aria-labelledby="email-title" class="column stack" data-step="email">`) and wrap the join `<section class="section">` in `<div class="section-list">…</div>`.
- `agent.html`: wrap the three `<section class="section">` blocks (`#performance`, `#listings`, about) in `<div class="section-list">…</div>` inside the `<article>` after the `</header>`.
- `fragments/performance-states.html`: `<p th:fragment="noActivity" class="section-empty">Aucune activité</p>`.
- Update the header comments in these templates where they describe the old section rhythm or h2 scale (DOC-3).

- [ ] **Step 4: Run the tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/index.html \
  modules/ndopify-partner-central/src/main/resources/templates/login.html \
  modules/ndopify-partner-central/src/main/resources/templates/agent.html \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/performance-states.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/login/LoginTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/performance/PerformanceTemplateTest.kt
git commit -m "feat(npc): use the shared section block on home, login, agent and performance" -m "Refs #743"
```

---

### Task 4: Partner Central mandate, document pages and fragments

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/document.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-documents.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-offers-received.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-ownership.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentTemplateTest.kt`

**Interfaces:**
- Consumes: Task 2's `.section`, `.section-list`, `.section-empty` styles.
- Produces: `mandate.html` wraps every section from the contact block through *Fin du mandat* in one `.section-list` inside `div.stack[data-mandate]`; the three mandate fragments root `<section>` elements are `.section` blocks; `document.html` puts *Données lues* + *Pages* in one `.section-list` and the delete danger zone in its own `.section-list`; every listed empty message is `.section-empty`.

- [ ] **Step 1: Write the failing template tests.**

In `MandateTemplateTest`, update the test that asserts `"Les visites à confirmer d'abord."` to assert the intro is gone:
```kotlin
@Test
fun `AC4 - the listing proposals section has no intro paragraph`() {
    publishedListing()
    val section = render(APPROVED.copy(mandateType = MandateType.LISTING)).selectFirst("[data-listing-proposals]")!!
    assertEquals("Suivi des correspondances", section.selectFirst("h2")?.text())
    assertFalse(section.text().contains("Les visites à confirmer d'abord."))
}
```
Add:
```kotlin
@Test
fun `AC2 - the mandate sections are section blocks in one section list`() {
    publishedListing()
    val page = render(APPROVED)

    assertTrue(page.select("[data-mandate] > .section-list > section.section").isNotEmpty())
    assertTrue(page.select(".home-section").isEmpty())
    assertTrue(page.selectFirst("section.mandate-progress")!!.hasClass("section"))
    assertTrue(page.selectFirst("[data-documents]")!!.parent()!!.hasClass("section-list"))
    assertTrue(page.selectFirst("[data-listing-section]")!!.hasClass("section"))
}

@Test
fun `AC5 - the mandate empty states are section-empty boxes`() {
    withMatches()
    doReturn(mapOf(201L to MandateStats(201))).whenever(mandateClient).stats(listOf(201))
    val page = render(APPROVED)

    val empty = page.selectFirst("[data-match-empty]")!!
    assertTrue(empty.hasClass("section-empty"))
    assertEquals(
        "Aucun bien correspondant : une annonce publiée qui correspondra apparaîtra ici et vous recevrez un e-mail.",
        plain(empty),
    )
}
```
This mirrors the existing `matches - empty` test (around line 2582); add class assertions (`hasClass("section-empty")`) to the existing tests that already assert the copies of `[data-proposals-empty]`, `[data-listing-empty]`, `[data-documents-empty]` and `[data-offers-received-empty]`.

In `MandateDocumentTemplateTest`, add:
```kotlin
@Test
fun `AC2 - the document sections are section blocks in section lists`() {
    val page = render(get("/mandates/301/documents/3103"))

    val reading = page.selectFirst("[data-document-reading]")!!
    val pages = page.selectFirst(".doc-pages-section")!!
    assertTrue(reading.hasClass("section"))
    assertTrue(pages.hasClass("section"))
    assertEquals(reading.parent(), pages.parent())
    assertTrue(reading.parent()!!.hasClass("section-list"))
    val delete = page.selectFirst("[data-document-delete-section]")!!
    assertTrue(delete.hasClass("section"))
    assertEquals("section-list", delete.parent()?.className())
    assertTrue(page.select(".home-section").isEmpty())
}
```
(use the test class's existing render helper/fixture).

- [ ] **Step 2: Run the tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateTemplateTest,MandateDocumentTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL.

- [ ] **Step 3: Implement the templates.**

- `mandate.html`: add `class="stack"` to the `data-mandate` container; open `<div class="section-list">` after the outcome flash and before the contact `<section>`; close it after the `mandate-close` section; change every `<section class="home-section …">` to `<section class="section …">`; change `<section class="mandate-progress" …>` to `<section class="section mandate-progress" …>`; delete `<p>Les visites à confirmer d'abord.</p>`; change every `<p class="assignments__empty"` to `<p class="section-empty"`.
- `mandate/document.html`: wrap `[data-document-reading]` and `.doc-pages-section` in one `<div class="section-list">`; change both to `<section class="section …">`; remove the `doc-manage__title` class from both their `h2`s; wrap the delete section in its own `<div class="section-list">` and change it to `<section class="section mandate-close" …>`. Keep `doc-manage` (Renommer) between the two lists.
- `fragments/mandate-documents.html`: root `class="home-section documents"` → `class="section documents"`; `<div class="assignments__empty" … data-documents-empty>` → `class="section-empty"`.
- `fragments/mandate-offers-received.html`: root `class="home-section offers"` → `class="section offers"`; its `assignments__empty` div → `section-empty`.
- `fragments/mandate-ownership.html`: root `class="home-section ownership"` → `class="section ownership"`.
- Update the template comments/KDoc that name the old classes or the intro.

- [ ] **Step 4: Run the tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/resources/templates/mandate/document.html \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-documents.html \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-offers-received.html \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-ownership.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentTemplateTest.kt
git commit -m "feat(npc): use the shared section block on mandate and document pages" -m "Refs #743"
```

---

### Task 5: Partner Central listing and offer pages

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/listing.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/form.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt`

**Interfaces:**
- Consumes: Task 2's styles; the fragments from Task 4 already root `.section`.
- Produces: listing's agent, published (about + details), nested verification and send sections each in `.section-list`; offer show/received sheets and danger zones in one `.section-list` inside `div.stack`; offer form's *Le bien* is a `.section` in a `.section-list`; offer documents empties are `.section-empty`.

- [ ] **Step 1: Write/update the failing template tests.**

`ListingTemplateTest` add:
```kotlin
@Test
fun `AC2 - the listing sections are section blocks in section lists`() {
    val page = render()
    assertTrue(page.select(".home-section").isEmpty())
    val send = page.selectFirst("[data-listing-send]")!!
    assertTrue(send.hasClass("section"))
    assertEquals("section-list", send.parent()?.className())
    val verification = page.selectFirst("[data-listing-verification]")!!
    assertNotNull(verification.selectFirst(".section-list > section.section"))
    val published = render(listing = ListingViewsTest.LISTING.copy(status = ListingStatus.PUBLISHED))
    assertTrue(published.selectFirst("[data-listing-about]")?.hasClass("section") == true)
    assertTrue(published.selectFirst("[data-listing-details]")?.hasClass("section") == true)
}
```
(use the existing `render()` helper and a listing fixture that renders the published lens if needed; the tests around `data-listing-verification` already build one).

`OfferTemplateTest`: update `the danger zone is the last section, named by its action` and the awaiting/withdraw assertions:
- `assertTrue(zone.hasClass("section"))` (not `home-section`)
- `assertEquals("section-list", zone.parent()?.className())`
- keep `zone.previousElementSibling()!!.hasClass("offer-sheet")` (all sheets and danger zones are now siblings in that list)
- add `AC2 - the offer sheets and danger zones are sections in one section list`:
```kotlin
@Test
fun `AC2 - the offer sheets and danger zones are sections in one section list`() {
    withOffer(OfferFixtures.SIGNED_OFFER)
    val page = render(get("/offers/8002"))
    val list = page.selectFirst("[data-offer-parties]")!!.parent()!!
    assertTrue(list.hasClass("section-list"))
    assertTrue(page.select(".home-section").isEmpty())
    assertEquals(
        listOf("Les parties", "Conditions de l'offre", "Documents", "L'annonce"),
        list.select("section.section.offer-sheet > h2").map { it.text() },
    )
}
```
- add `AC5 - the empty documents state is a section-empty box` asserting `section.selectFirst("[data-offer-no-documents]")!!.hasClass("section-empty")` and copy `"Aucun document transmis."`.

`ReceivedOfferTemplateTest` add the analogous tests: `[data-received-parties]` and `[data-received-sheet]` parent `.section-list`; no `.home-section`; `[data-received-no-documents]` has class `section-empty` with copy `"Aucun document annoncé."`.

`OfferFormTemplateTest`: replace the `h2.offer-form__section-title` / `.offer-form__section-value` assertions in both tests with:
```kotlin
val property = page.selectFirst("form[data-offer-form] .section-list > section.section")!!
assertEquals("Le bien", property.selectFirst("h2")?.text())
assertTrue(plain(property.selectFirst("p"))!!.contains("Appartement · 2 chambres"))
```
Add `AC5 - the offer form empty documents message is a section-empty box` asserting the `[data-offer-no-documents]` element has class `section-empty` and keeps its full copy.

- [ ] **Step 2: Run the tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ListingTemplateTest,OfferTemplateTest,ReceivedOfferTemplateTest,OfferFormTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL.

- [ ] **Step 3: Implement the templates.**

- `listing.html`: wrap the conditional agent section in `<div class="section-list" th:if="${l.agent != null}"><section class="section" … data-listing-agent>…</section></div>`; wrap the about + details sections in one `<div class="section-list" th:if="${l.published != null}">` (about keeps its inner description condition); inside `details.listing-verification`, wrap the checklist section in `<div class="section-list"><section class="section" aria-labelledby="checklist-title">…</section></div>`; wrap the send section in `<div class="section-list" th:if="${l.editable}"><section class="section listing-send" … data-listing-send>…</section></div>`. Change every `home-section` class to `section`; keep `data-*` hooks.
- `offer/show.html`: change the outer `<th:block th:if="${offer != null}">` to `<div class="stack" th:if="${offer != null}">` (closing `</th:block>` to `</div>`); insert `<div class="section-list">` before `<section … data-offer-parties>` and close it after the last `mandate-close` section; change every `offer-sheet` section to `class="section offer-sheet"` and every `home-section mandate-close` to `class="section mandate-close"`; change the empty `[data-offer-no-documents]` paragraph to `class="section-empty"`.
- `offer/received.html`: change the outer `<th:block th:if="${received != null}">` to `<div class="stack" th:if="${received != null}">`; wrap the three `offer-sheet` sections in `<div class="section-list">…</div>`; change them to `class="section offer-sheet"`; change `[data-received-no-documents]` to `class="section-empty"`.
- `offer/form.html`: replace the *Le bien* block with `<div class="section-list"><section class="section"><h2>Le bien</h2><p th:text="${property.label}">Appartement meublé 2 chambres · Bonapriso, Douala</p></section></div>`; change the documents empty `<div class="assignments__empty" …>` to `class="section-empty"`.
- Update template comments/KDoc that name the old section rhythm or `home-section`.

- [ ] **Step 4: Run the tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/listing.html \
  modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
  modules/ndopify-partner-central/src/main/resources/templates/offer/received.html \
  modules/ndopify-partner-central/src/main/resources/templates/offer/form.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt
git commit -m "feat(npc): use the shared section block on listing and offer pages" -m "Refs #743"
```

---

### Task 6: ndopify-web shared styles and page stylesheets

**Files:**
- Modify: `modules/ndopify-web/src/main/assets/css/styles.css`
- Modify: `modules/ndopify-web/src/main/assets/css/listing.css`
- Modify: `modules/ndopify-web/src/main/assets/css/proposal.css`
- Modify: `modules/ndopify-web/src/main/assets/css/visit.css`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/BundledAssetsTest.kt`

**Interfaces:**
- Consumes: the approved [`docs/prototype/web/v2/`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/web/v2/README.md) stylesheets.
- Produces: `--step-h3`, `--step-h4`, `--space-2xl` tokens; base h2 `--step-h3`, h3 Lora `--step-h4`; global `[hidden]`; `.band` / `.band--secondary` / `.band__head` / `.band__head--prose`; `.section` (scroll margin + child margin reset) / `.section-list` (gap `--space-2xl`) / `.section-empty` (`--space-xl` on `--surface-low`); no `.listing__section`, `.visit-block` or per-component `[hidden]` rules.

- [ ] **Step 1: Write the failing CSS pins in `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/BundledAssetsTest.kt`.**

```kotlin
@Test
fun `AC1 - a section has no own spacing and its section list owns the gap`() {
    val css = resource("public/assets/dist/app.min.css")
    val section = Regex("(?<![\\w.-])\\.section\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
    assertFalse(section.contains("padding:"), "no section padding: $section")
    assertFalse(section.contains("border"), "no section border: $section")
    val list = Regex("(?<![\\w.-])\\.section-list\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
    assertTrue(
        list.contains("display:flex") && list.contains("flex-direction:column") && list.contains("gap:var(--space-2xl)"),
        "the section list owns the 3rem gap: $list",
    )
    assertTrue(css.contains(".section>*+*{margin-top:var(--space-lg)}"), "the direct-child rhythm is space-lg")
    assertTrue(css.contains("[hidden]{display:none!important}"), "the global hidden rule ships")
    assertFalse(css.contains(".listing__section"), "no .listing__section rule remains")
    assertFalse(css.contains(".visit-block"), "no .visit-block rule remains")
}

@Test
fun `AC3 - the section and sub-block headings share one scale`() {
    val css = resource("public/assets/dist/app.min.css")
    val h2 = Regex("(?<![\\w.-])h2\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
    val h3 = Regex("(?<![\\w.-])h3\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
    assertTrue(h2.contains("font-size:var(--step-h3)"), "h2 at --step-h3: $h2")
    assertTrue(h3.contains("font-size:var(--step-h4)"), "h3 at --step-h4: $h3")
    listOf(".listing__section h2", ".listing__section h3", ".visit-state h2", ".visit-block h3").forEach {
        assertFalse(css.contains(it), "no override $it")
    }
}

@Test
fun `AC6 - the marketing bands are renamed band and keep their look`() {
    val css = resource("public/assets/dist/app.min.css")
    val band = Regex("(?<![\\w.-])\\.band\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
    assertTrue(band.contains("padding:clamp("), "the band keeps its full-bleed padding: $band")
    assertTrue(band.contains("background:var(--color-bg-default)"), "the default band stays white")
    assertTrue(css.contains(".band--secondary{background:var(--color-bg-secondary)}"))
    assertTrue(css.contains(".band__head{margin-bottom:var(--space-xl)}"))
    assertTrue(css.contains(".band__head--prose{max-width:48rem}"))
    listOf(".section--default", ".section--secondary", ".section__head").forEach {
        assertFalse(css.contains(it), "no band rule keeps the old name $it")
    }
}

@Test
fun `AC7 - the empty box and in-page section rules are ported`() {
    val css = resource("public/assets/dist/app.min.css")
    val empty = Regex("(?<![\\w.-])\\.section-empty\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
    assertTrue(
        empty.contains("padding:var(--space-xl)") &&
            empty.contains("background:var(--surface-low)") &&
            empty.contains("text-align:center"),
        "the empty box is the shared light box: $empty",
    )
    assertTrue(css.contains(".section-empty>*+*{margin-top:var(--space-md)}"))
    assertFalse(Regex("(?<![\\w.-])\\.answer\\{[^}]*border-top").containsMatchIn(css), "the answer has no border-top")
    assertTrue(css.contains(".visit-state .check-list .icon{color:var(--color-text-info)}"))
}
```

- [ ] **Step 2: Run the tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='BundledAssetsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL.

- [ ] **Step 3: Port the CSS.**

`styles.css`: add `--step-h3: var(--h3-size); --step-h4: var(--h4-size);` and `--space-2xl: calc(var(--space-xl) * 2);`; change base `h2` to `--step-h3`, `h3`/`h4`/`legend` to `--step-h4`; add `[hidden] { display: none !important; }` after the image rule; replace the `.section` / `.section--default` / `.section--secondary` / `.section__head*` block with the approved `.band` family and the `.section` / `.section-list` / `.section-empty` rules from the prototype (use `--space-2xl`, `--space-xl`, `--surface-low`, `--space-lg`, `--space-md`, `scroll-margin-top: 5rem`, `.section > * { margin-top: 0; margin-bottom: 0; }`, `.section :where(h2, h3, h4, p) { margin-top: 0; margin-bottom: 0; }`, `.section > * + * { margin-top: var(--space-lg); }`). Delete `.faq-panel[hidden]` and `fieldset.step[hidden]` (global rule replaces them).

`listing.css`: delete `.listing__section`, `.listing__section h2`, `.listing__section h3`; add `.amenities > div > * + * { margin-top: var(--space-sm); }` after the `.amenities` block; delete `.listing__share[hidden]`, `.modal__body[hidden]`, `.chat__suggestions[hidden]`, `.lightbox[hidden]`, `.lightbox__btn[hidden]`.

`proposal.css`: replace `.answer { border-top…; padding-top… }` and `.answer > p { margin… }` with the single comment that the answer is a `.section` block with no separator of its own; keep `.answer .answer__visit`, `.answer__*` and `.answer-sheet*`.

`visit.css`: delete `.visit-state h2`, `.visit-block`, `.visit-block h3`, `.visit-block p`; replace `.visit-block .check-list .icon` with `.visit-state .check-list .icon { color: var(--color-text-info); }`; keep `.visit-state` box/padding and `.visit-state > p:last-child`.

- [ ] **Step 4: Run the tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-web/src/main/assets/css/styles.css \
  modules/ndopify-web/src/main/assets/css/listing.css \
  modules/ndopify-web/src/main/assets/css/proposal.css \
  modules/ndopify-web/src/main/assets/css/visit.css \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/BundledAssetsTest.kt
git commit -m "feat(web): port the shared section block and the band exception" -m "Refs #743"
```

---

### Task 7: ndopify-web marketing bands and in-page sections

**Files:**
- Modify: `modules/ndopify-web/src/main/resources/templates/index.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/acheter.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/louer.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/owner.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/owner/sell.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/agent.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/match-link.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/visit-link.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/error/404.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/fragments/listing-body.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/match.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/visit.html`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/home/IndexTemplateTest.kt`, `LouerTemplateTest.kt`, `ui/buyer/BuyerTemplateTest.kt`, `ui/owner/OwnerTemplateTest.kt`, `ui/owner/SellTemplateTest.kt`, `ui/agent/AgentTemplateTest.kt`, `ui/listing/ListingTemplateTest.kt`, `ui/match/MatchTemplateTest.kt`, `ui/visit/VisitTemplateTest.kt`, `ui/match/MatchLinkTemplateTest.kt`, `ui/visit/VisitLinkTemplateTest.kt`, `ui/layout/Error404TemplateTest.kt`

**Interfaces:**
- Consumes: Task 6's `.band`, `.section`, `.section-list`, `.section-empty` CSS.
- Produces: marketing/link/404 bands renamed `.band` / `.band--secondary` / `.band__head` with no `.section--*` / `.section__head`; `fragments/listing-body.html` exposes `intro(listing)`, `sections(listing, agent)` and `content(listing, agent)`; listing and match pages each have one `.section-list` for the listing sections (+ *Votre agent* on match); match answers are `.section` blocks in a `.section-list`; the visit confirmed blocks are `.section` blocks in a `.section-list` inside `.visit-state`.

- [ ] **Step 1: Write the failing template tests.**

Add one AC6 test to each marketing-page template test (and the link/404 tests), using the existing `render` helpers:
```kotlin
@Test
fun `AC6 - the marketing bands are band blocks with no section band classes`() {
    val page = render() // per test class: index, louer, acheter, owner, owner/sell, agent
    assertTrue(page.selectFirst("main .band") != null)
    assertTrue(page.selectFirst("main .band--secondary") != null)
    assertTrue(page.selectFirst(".band__head") != null)
    assertTrue(page.select(".section--default, .section--secondary, .section__head").isEmpty())
}
```
For `MatchLinkTemplateTest`, `VisitLinkTemplateTest`, `Error404TemplateTest`, assert the shell is `main > .band` and no `.section--default`.

Add to `ListingTemplateTest`:
```kotlin
@Test
fun `AC7 - the listing sections are section blocks in one section list`() {
    val page = render()
    val list = page.selectFirst(".listing__content > .section-list")!!
    assertTrue(list.select("section.section").isNotEmpty())
    assertTrue(page.select(".listing__section").isEmpty())
    assertEquals("section", page.selectFirst("#description-heading")?.parent()?.className())
}
```
(use the test class's existing `render` helper and a fixture with description; the existing tests already build `page(listing)`).

Add to `MatchTemplateTest`:
```kotlin
@Test
fun `AC7 - the match sections and answers are section blocks in section lists`() {
    val page = render()
    val content = page.selectFirst(".listing__content > .section-list")!!
    assertTrue(content.select("section.section").any { it.selectFirst("#agent-heading") != null })
    assertTrue(page.select(".listing__section").isEmpty())
    val answer = page.selectFirst(".price-card .section-list > .section.answer")!!
    assertTrue(answer.parent()!!.hasClass("section-list"))
}
```
(use a match fixture in an answer state, e.g. the existing PENDING/ACCEPTED fixture, and assert the rendered answer; keep the existing UNAVAILABLE test passing, add the `.section-list` wrapper there).

Add to `VisitTemplateTest`:
```kotlin
@Test
fun `AC7 - the confirmed visit blocks are section blocks in a section list inside the visit-state panel`() {
    val page = render(of(visit(VisitStatus.CONFIRMED, VisitType.ON_SITE)))
    val panel = page.selectFirst("[data-visit-state=CONFIRMED]")!!
    assertTrue(panel.hasClass("visit-state"))
    val list = panel.select(".section-list").first()!!
    assertTrue(list.select("section.section").isNotEmpty())
    assertTrue(page.select(".visit-block").isEmpty())
}
```
(use the existing fixture/helper names in `VisitTemplateTest`).

- [ ] **Step 2: Run the tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='IndexTemplateTest,LouerTemplateTest,BuyerTemplateTest,OwnerTemplateTest,SellTemplateTest,AgentTemplateTest,ListingTemplateTest,MatchTemplateTest,VisitTemplateTest,MatchLinkTemplateTest,VisitLinkTemplateTest,Error404TemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL.

- [ ] **Step 3: Implement the templates.**

- In `index.html`, `acheter.html`, `louer.html`, `owner.html`, `owner/sell.html`, `agent.html`: replace `class="section section--default"` → `class="band"`, `class="section section--secondary"` → `class="band band--secondary"`, `class="section__head"` → `class="band__head"`, `class="section__head section__head--prose"` → `class="band__head band__head--prose"`. Change nothing else.
- In `match-link.html`, `visit-link.html`, `error/404.html`: replace the `class="section section--default"` shell with `class="band"`.
- `fragments/listing-body.html`: convert the five `<section … class="listing__section">` blocks to `class="section"`; split the fragment: `intro(listing)` renders the key-facts list and the audit note; `sections(listing, agent)` renders the five sections; `content(listing, agent)` renders `<th:block th:replace="~{:: intro(${listing})}"></th:block>` then `<div class="section-list"><th:block th:replace="~{:: sections(${listing}, ${agent})}"></th:block></div>`. Update the fragment header comment.
- `match.html`: replace the `content` include + separate agent `<section>` with `<th:block th:replace="~{fragments/listing-body :: intro(${listing})}"></th:block>` then `<div class="section-list"><th:block th:replace="~{fragments/listing-body :: sections(${listing}, ${page.agentFirstName})}"></th:block><section aria-labelledby="agent-heading" class="section">…</section></div>`; change the top-level `UNAVAILABLE` `<section class="answer">` to `class="section answer"` inside a `<div class="section-list">`; wrap the four price-card answer variants in `<div class="section-list">` and change each `class="answer"` div to `class="section answer"` (keep `data-answer` and all copy).
- `visit.html`: inside the `CONFIRMED` `.visit-state`, wrap the two `.visit-block` divs in `<div class="section-list">` and change each `class="visit-block"` to `class="section"`; keep `data-visit-type`, the `.visit-state` panel box and its paragraphs.

- [ ] **Step 4: Run the tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-web/src/main/resources/templates/index.html \
  modules/ndopify-web/src/main/resources/templates/acheter.html \
  modules/ndopify-web/src/main/resources/templates/louer.html \
  modules/ndopify-web/src/main/resources/templates/owner.html \
  modules/ndopify-web/src/main/resources/templates/owner/sell.html \
  modules/ndopify-web/src/main/resources/templates/agent.html \
  modules/ndopify-web/src/main/resources/templates/match-link.html \
  modules/ndopify-web/src/main/resources/templates/visit-link.html \
  modules/ndopify-web/src/main/resources/templates/error/404.html \
  modules/ndopify-web/src/main/resources/templates/fragments/listing-body.html \
  modules/ndopify-web/src/main/resources/templates/match.html \
  modules/ndopify-web/src/main/resources/templates/visit.html \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/home/IndexTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/home/LouerTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/buyer/BuyerTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/owner/OwnerTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/owner/SellTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/agent/AgentTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/match/MatchTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/visit/VisitTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/match/MatchLinkTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/visit/VisitLinkTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/layout/Error404TemplateTest.kt
git commit -m "feat(web): rename the marketing bands and align in-page sections" -m "Refs #743"
```

---

### Task 8: e-signature portal section block and empty state

**Files:**
- Modify: `modules/ndopify-esignature/src/main/resources/public/assets/css/esignature.css`
- Modify: `modules/ndopify-esignature/src/main/resources/templates/offer.html`
- Test: Create `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/SectionStylesTest.kt`
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt`

**Interfaces:**
- Consumes: the approved [`docs/prototype/esignature/`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/esignature/README.md) stylesheet and offer page.
- Produces: base h2 `--step-h3`, h3 `--step-h4`, `.section` reset, `.section-list` gap `--space-5` with `.column > .section-list` top step `--space-4`, `.section-empty`, no `.confirmation h2` / `.offer-sheet` margin/heading / `.sign-block__title` overrides; `offer.html` sheet inside a `.section-list` as `.section offer-sheet`, no-documents message `.section-empty`, proof `h2` without `sign-block__title`.

- [ ] **Step 1: Write the failing tests.**

Create `SectionStylesTest.kt` in package `com.wutsi.ndopify.esignature.ui`:

```kotlin
package com.wutsi.ndopify.esignature.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/** Checks the served `esignature.css`, which is not bundled (the build copies it to `public/assets/css/`). */
class SectionStylesTest {
    private fun css(): String =
        javaClass.classLoader.getResourceAsStream("public/assets/css/esignature.css")?.use { it.readBytes().decodeToString() }
            ?: fail("missing classpath resource public/assets/css/esignature.css")

    private fun block(css: String, selector: String): String =
        Regex("${Regex.escape(selector)}\\s*\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()

    @Test
    fun `AC1 - a section has no own spacing and its section list owns the gap`() {
        val css = css()
        val section = block(css, ".section")
        assertTrue(section.contains("margin: 0") && section.contains("padding: 0") && section.contains("border: 0"), section)
        val list = block(css, ".section-list")
        assertTrue(list.contains("display: flex") && list.contains("flex-direction: column") && list.contains("gap: var(--space-5)"), list)
        assertTrue(block(css, ".section > * + *").contains("margin-top: var(--space-3)"))
    }

    @Test
    fun `AC3 - the section and sub-block headings share one scale`() {
        val css = css()
        assertTrue(block(css, "h2").contains("font-size: var(--step-h3)"))
        assertTrue(block(css, "h3").contains("font-size: var(--step-h4)"))
        listOf(".confirmation h2", ".offer-sheet h2", ".offer-sheet h3", ".sign-block__title").forEach {
            assertFalse(css.contains(it), "no override $it")
        }
        assertTrue(block(css, ".contract h3").contains("font-size: var(--step-h3)"), "contract legal HTML keeps its scale")
        assertTrue(css.contains("h2.alert__title"), "alert titles keep their body-size rule")
    }

    @Test
    fun `AC5 - the empty state box is the shared section-empty`() {
        val css = css()
        val empty = block(css, ".section-empty")
        assertTrue(
            empty.contains("padding: var(--space-4)") &&
                empty.contains("background: var(--color-surface-alt)") &&
                empty.contains("text-align: center"),
            empty,
        )
        assertTrue(block(css, ".section-empty > * + *").contains("margin-top: var(--space-2)"))
    }
}
```

In `OfferSignTemplateTest`, add:

```kotlin
@Test
fun `AC2 - the offer sheet is a section block inside a section list`() {
    val page = sign()
    val sheet = page.selectFirst("[data-offer-sheet]")!!
    assertTrue(sheet.hasClass("section"))
    assertEquals("section-list", sheet.parent()?.className())
    assertTrue(page.select(".home-section").isEmpty())
}

@Test
fun `AC5 - the no-documents message is a section-empty box`() {
    val page = render(views.build(SALE, LISTING.copy(listingType = ListingType.SALE), LOCATIONS, null))
    val empty = page.selectFirst("[data-offer-no-documents]")!!
    assertTrue(empty.hasClass("section-empty"))
    assertTrue(empty.text().replace(Regex("\\s+"), " ").contains("Aucun document annoncé."))
}
```

- [ ] **Step 2: Run the tests and see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-esignature -am test -Dtest='SectionStylesTest,OfferSignTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL.

- [ ] **Step 3: Implement.**

`esignature.css`: change base `h2` to `--step-h3`, `h3` to `--step-h4`; replace `.section` with the reset (`margin: 0; padding: 0; border: 0;`), add `.section-list { display: flex; flex-direction: column; gap: var(--space-5); }`, `.column > .section-list { margin-top: var(--space-4); }`, `.section-empty` rules and its child rhythm; delete `.confirmation h2`; delete `.offer-sheet` margin, `.offer-sheet h2`, `.offer-sheet h3`; delete `.sign-block__title`; keep `.contract h3`/`h4` and `h1.alert__title`/`h2.alert__title`.

`offer.html`: wrap the offer sheet in `<div class="section-list" th:if="${showsOffer}">` and change it to `<section class="section offer-sheet" th:if="${showsOffer}" aria-labelledby="customer-terms" data-offer-sheet>`; change the no-documents `<p class="field__hint" … data-offer-no-documents>` to `class="section-empty"`; remove `sign-block__title` from the two proof `h2`s (`buyer-proof-title`, `owner-proof-title`). Update the header comment if it names the old `sign-block__title`.

- [ ] **Step 4: Run the tests and see them pass.**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-esignature/src/main/resources/public/assets/css/esignature.css \
  modules/ndopify-esignature/src/main/resources/templates/offer.html \
  modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/SectionStylesTest.kt \
  modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt
git commit -m "feat(esignature): use the shared section block and empty state" -m "Refs #743"
```

---

### Task 9: Sweep and full verification

**Files:** none expected to change; delete dead selectors/classes or fix a missed reference found by the sweep.

- [ ] **Step 1: Sweep the production code for leftovers.**

Run from the repository root:
```bash
grep -rn "home-section\|assignments__empty\|listing__section\|visit-block\|section--default\|section--secondary\|section__head\|offer-form__section-title\|offer-form__section-value\|listing-publication__title\|doc-manage__title" \
  modules/ndopify-partner-central/src modules/ndopify-web/src modules/ndopify-esignature/src
```
Expected: no matches in CSS or templates. (The prototype trees under `docs/prototype/` are historical and are not part of this sweep; `listing-publication__title` may remain only as a harmless template hook alongside `.alert__title`.)

Also verify:
```bash
grep -rn "\.confirmation h2\|\.offer-sheet h2\|\.offer-sheet h3\|\.sign-block__title" modules/ndopify-esignature/src/main
grep -rn "\.section > \* + \*\|\.section-list\|\.section-empty" modules/ndopify-partner-central/src/main/assets/css modules/ndopify-web/src/main/assets/css modules/ndopify-esignature/src/main/resources/public/assets/css
```
Expected: first grep prints only the comment/proposal if any (no CSS rule); second shows the base rules in `partner-central.css`, `styles.css`, `esignature.css`.

- [ ] **Step 2: Verify the design docs.**

Run: `grep -n '^## Sections\|^## Band' docs/references/design/components.md && grep -n 'components.md#sections\|components.md#band' DESIGN.md`
Expected: both headings and both index rows print (AC8).

- [ ] **Step 3: Run the full verification of the three modules.**

Run: `mvn -pl modules/ndopify-partner-central,modules/ndopify-web,modules/ndopify-esignature -am verify`
Expected: BUILD SUCCESS — ktlint, all unit/template/asset tests, `page-script-tests`, and the JaCoCo gate for the three web apps. No MySQL or server is needed.

- [ ] **Step 4: Commit any sweep fix-ups.**

If the sweep changed anything:
```bash
git add <changed files>
git commit -m "fix(ui): remove the last old section classes" -m "Refs #743"
```
If nothing changed, record the grep output in the final report instead of creating an empty commit.

## Acceptance coverage

| # | Criterion | Pinned by |
|---|---|---|
| AC1 | A section owns no spacing/separator; `.section-list` owns the gap; hidden section leaves none | Task 2/6/8 `BundledAssetsTest` / `SectionStylesTest` `AC1` tests; Task 2–5/7 template structure tests; Review Focus 2 |
| AC2 | Every section block across the three apps is `.section` inside `.section-list` | Task 4 `MandateTemplateTest` / `MandateDocumentTemplateTest` `AC2`, Task 5 `ListingTemplateTest`/`OfferTemplateTest`/`ReceivedOfferTemplateTest`/`OfferFormTemplateTest` `AC2`, Task 3 `HomeTemplateTest`/`LoginTemplateTest`/`AgentProfileTemplateTest` `AC2`, Task 7 `ListingTemplateTest`/`MatchTemplateTest`/`VisitTemplateTest` `AC7`, Task 8 `OfferSignTemplateTest` `AC2`; nested list in Task 5 `ListingTemplateTest` |
| AC3 | One h2/h3 scale, per-page overrides removed, alert titles and contract scale kept | Task 2/6/8 `AC3` asset/style tests; existing `alertTitlesAreBodySizeWhateverTheirHeadingLevel` |
| AC4 | No intro paragraph under a section h2; state panels keep their paragraph | Task 3 `HomeTemplateTest` `AC4`, Task 4 `MandateTemplateTest` `AC4`; existing state-panel template tests kept |
| AC5 | One shared `.section-empty` box; listed empty messages converted with unchanged copy | Task 2/6/8 `AC5` CSS tests; Task 3/4/5 template tests for home/mandate/document/offer/form/received/performance/agent; Task 8 `OfferSignTemplateTest` `AC5` |
| AC6 | ndopify-web marketing bands renamed `.band` with their look unchanged | Task 6 `BundledAssetsTest` `AC6`; Task 7 marketing/link/404 template `AC6` tests |
| AC7 | ndopify-web in-page sections and answers align on the shared model; visit panel keeps its box | Task 6 `BundledAssetsTest` `AC7`; Task 7 `ListingTemplateTest`/`MatchTemplateTest`/`VisitTemplateTest` `AC7` |
| AC8 | Design docs record *Sections* and *Band* with DESIGN.md index rows | Task 1 steps + Task 9 step 2 (manual read) |
| AC9 | Pages stay usable/accessible at 390/768/1440 px and without JavaScript | Task 9 full verify plus manual QA (no browser in the grooming environment) |

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so no runner runs on TEST. The CSS/template
criteria are proven by the modules' own asset and Thymeleaf tests: the deployed environment cannot change which
classes a template renders or which declarations a stylesheet contains, so `covered` entries add no script. The
design-doc read and the visual/no-JavaScript check at 390/768/1440 px are `manual`, with the approved prototypes as
the reference.

```yaml
- ac: AC1
  type: covered
  title: A section has no margin, padding or border and its section list owns the gap
  note: BundledAssetsTest (Partner Central and ndopify-web) and SectionStylesTest (e-signature) assert the `.section` reset, the `.section-list` gap and the `> * + *` rhythm in the built CSS; TEST cannot change the stylesheet.

- ac: AC2
  type: covered
  title: Every section block across the three apps uses .section inside .section-list
  note: The template tests of Tasks 3–5, 7 and 8 render the real templates and assert the `.section` / `.section-list` wrappers, the nested listing-verification list and the absence of `.home-section`; the same HTML is served on TEST.

- ac: AC3
  type: covered
  title: One h2 and h3 scale across the apps, with alert titles and the contract scale kept
  note: The asset/style tests assert base `h2` = `--step-h3`, `h3` = `--step-h4` and the absence of the listed overrides, while `alertTitlesAreBodySizeWhateverTheirHeadingLevel` and the e-signature contract rule stay; CSS is bundled in the deployment.

- ac: AC4
  type: covered
  title: The four home intros and the proposals intro are gone; state panels keep their paragraph
  note: HomeTemplateTest's AC4 test and MandateTemplateTest's AC4 test assert the intros are absent, and the existing state-panel tests keep their paragraphs; the deployed environment cannot change the rendered copy.

- ac: AC5
  type: covered
  title: One shared section-empty light box replaces the listed empty messages with unchanged copy
  note: The asset/style AC5 tests assert the `.section-empty` box and no `.assignments__empty` rule; the template tests of Tasks 3–5, 7 and 8 assert each converted empty state and its verbatim copy; the same HTML is served on TEST.

- ac: AC6
  type: covered
  title: ndopify-web marketing bands are .band / .band--secondary / .band__head with their look unchanged
  note: BundledAssetsTest asserts the band padding, background and head rules and no old section band selectors; the marketing-page template tests assert the renamed markup; TEST cannot change the bundled CSS or templates.

- ac: AC7
  type: covered
  title: ndopify-web in-page sections and answers align on the shared model, visit panel kept
  note: BundledAssetsTest asserts the absence of the `.listing__section`, `.visit-block` and `.answer` overrides; ListingTemplateTest, MatchTemplateTest and VisitTemplateTest assert the section-list structure and the kept visit-state panel; the same markup is served on TEST.

- ac: AC8
  type: manual
  title: components.md documents Sections and Band and DESIGN.md indexes them
  expect:
    - docs/references/design/components.md has the Sections and Band entries with their anatomy, heading, empty-state and exception rules.
    - DESIGN.md's index has a Sections row and a Band row linking to components.md#sections and components.md#band.
  note: documentation — checked by reading docs/references/design/components.md and DESIGN.md; no runner on.

- ac: AC9
  type: manual
  title: The affected pages stay usable and accessible at 390, 768 and 1440 px and without JavaScript
  expect:
    - Partner Central index, mandate, document, listing, agent, offer show/received/form and performance render their section gaps, hidden sections and section-empty boxes at 390, 768 and 1440 px with no horizontal scroll.
    - ndopify-web marketing pages keep their band padding and backgrounds; annonce/proposition/visite render section lists without horizontal scroll, and the visit-state panel keeps its box.
    - The e-signature offer page shows its offer sheet as a section block and its no-documents box, and sign/verify keep working.
    - With JavaScript disabled every listed page still renders and navigates; headings, landmarks and existing empty/error/loading/denied states keep their text.
  note: no runner on — the profile configures no qa.ui; needs a browser at the three widths and a no-JavaScript pass against the approved prototype paths docs/prototype/partner-central/v2/, docs/prototype/web/v2/ and docs/prototype/esignature/.
```
