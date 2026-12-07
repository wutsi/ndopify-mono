# Both Mandates Read Suivi des Correspondances — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #597 · **Epic:** #513 (PRD-001) · **Blocked by:** #594

**Goal:** Give the search mandate's *Suivi des biens* and the listing mandate's *Propositions et visites* one name,
« Suivi des correspondances », in the two headings, the listing's empty sentence and every return link that leads back
to the section, and follow the rename through the module's comments, KDoc, test names, the PRD's screen row and the
standing prototype.

**Architecture:** `modules/ndopify-partner-central` only, copy-only: the two `<h2>` labels, one empty sentence
(rewritten by #594), five back links in `offer/form.html` and the one label built by `ListingController`. No view model,
DTO, endpoint or component changes; the section markup, its groups, cards and anchors stay. The PRD's screen row and
the standing v2 prototype are updated as the design record; the v1 prototype stays historical.

**Tech Stack:** Kotlin, Spring Boot MVC, Thymeleaf, `kotlin.test` + Jsoup `MockMvc` template tests, Maven.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/597 — the enriched story is the design artifact. Approved
prototype: `docs/prd/001-offer-process/prototype/` (the #597 delta; the product owner approved it on 2026-12-07).

## Global Constraints

- **Scope:** `modules/ndopify-partner-central` and the PRD-001 screen row only; `Shared code: none` (SOC-4, DRY-4).
  No `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-esignature` or `ndopify-web` change; no release.
- **Approved prototype is the baseline** (DS-5): port its copy; do not redesign the section, its cards, groups, visit
  or offer lines. The listing's client-cards section already ships in production (`templates/mandate.html`); the PRD
  prototype's renamed `mandate-listing.html` section (#596's approved section) is the design record, not new
  production markup.
- **One concern per task** (SOC-1): a task moves one group of names — visible headings and the empty sentence, return
  links, comments/KDoc/test names, the PRD row, the standing prototype. No unrelated refactor (YAGNI-1).
- **No new abstraction** (KISS-1, DRY-1): the heading literal stays in `mandate.html`, the return label in
  `ListingController` and `offer/form.html`; no constant, message-bundle entry or copy table. The heading is a label,
  not data.
- **Copy is truth, in French** (DS-4, WEB-5): use the exact strings below; no sentence gains a claim, a section or an
  action it does not have.
- **Server-rendered, no JavaScript required** (WEB-1, WEB-2): every changed string is in the HTML the server renders;
  no script enables it.
- **Phone first** (WEB-3): « Suivi des correspondances » is longer than « Suivi des biens »; the heading wraps inside
  the column at 390 px and never widens the page (the approved prototype check).
- **Headings and anchors stay** (A11Y-1, DS-7): both headings remain `<h2>` and keep `#matches-title` /
  `#proposals-title`; the `data-matches-section` and `data-listing-proposals` hooks stay.
- **Tests assert rendered text** (TDD-1, TDD-2, TDD-3, TDD-7): the module's `kotlin.test` + Jsoup template tests,
  comparing the rendered text; each new or changed test name states the behaviour.
- **Docs ship with the copy** (DOC-3): comments, KDoc and test names that name these sections are updated in the same
  PR. No `CLAUDE.md` or `DESIGN.md` change — no rule moves.
- **Verification:** `cd modules/ndopify-partner-central && mvn verify` passes (ktlint + tests + coverage).

## Review Focus

1. **The #594 baseline.** The listing's empty sentence only exists as one sentence once #594 is merged. If the
   developer finds the old two-sentence copy (« Ce bien n'a encore été envoyé à aucun client. Quand il correspond… »),
   the blocker is not merged: stop and report, never rewrite that copy (Task 1 checks it first).
2. **A missed occurrence.** The old name lives in two headings, one empty sentence, two return-link sources, eleven
   KDoc files, four asset comments and four test names; a partial rename leaves two names in one app (Task 3's grep
   and Task 5's grep pin it).
3. **The two return-link sources.** `offer/form.html` hard-codes five labels and `ListingController` builds the sixth;
   changing one leaves the other page with the old name (Task 2's tests cover both surfaces).
4. **The anchors.** Changing `#matches-title` or `#proposals-title` breaks the proposal cards' links, the form's
   `back` (`OfferController.BACK`) and an agent card's `back=/mandates/{id}#matches-title`; the ids stay (Task 1
   asserts both).
5. **The standing prototype's script-built labels.** `v2/assets/js/partner-central.js` builds the locked forms' return
   labels and the read-only listing's back link; editing only the static HTML leaves the dynamic pages old (Task 5's
   grep).

---

### Task 1: The two headings and the listing's empty sentence

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (the `[data-listing-proposals]`
  heading `#proposals-title`, the `[data-matches-section]` heading `#matches-title`, the `[data-proposals-empty]`
  sentence)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `listingProposals` (`ProposalsView`) and `matchSection` (`MatchSectionView`), already in the model.
- Produces: `#proposals-title` and `#matches-title` read « Suivi des correspondances »; `[data-proposals-empty]` reads
  « Aucun client pour l'instant : ce bien apparaîtra dans le Suivi des correspondances des clients dont la recherche
  correspond. ».

- [ ] **Step 1: Update the failing assertions and the test names**

In `MandateTemplateTest`:

- `approved - landlord with listing published - proposals` (around line 572): change the heading assertion to

```kotlin
assertEquals("Suivi des correspondances", section.selectFirst("h2")?.text())
```

- `the section is Suivi des biens without an intro paragraph` (around line 1840): rename it
  `the section is Suivi des correspondances without an intro paragraph` and change its assertion to

```kotlin
assertEquals("Suivi des correspondances", section.selectFirst("#matches-title")?.text())
```

- `matches` (around line 1873): change the assertion to

```kotlin
assertEquals("Suivi des correspondances", section.selectFirst("#matches-title")?.text())
```

- `an approved search has no Offres section, only Suivi des biens` (around line 2093): rename it
  `an approved search has no Offres section, only Suivi des correspondances` and change its assertion to

```kotlin
assertEquals("Suivi des correspondances", page.selectFirst("[data-matches-section] #matches-title")?.text())
```

- `the deleted flash sits in the Suivi des biens section` (around line 2291): rename it
  `the deleted flash sits in the Suivi des correspondances section`.

- `approved - landlord with listing published - not sent to anyone` (around line 726): #594 added the empty-state
  assertion; change its expected string to

```kotlin
assertEquals(
    "Aucun client pour l'instant : ce bien apparaîtra dans le Suivi des correspondances des clients dont la recherche correspond.",
    plain(section.selectFirst("[data-proposals-empty]")),
)
```

If that assertion is absent and the template still reads « Ce bien n'a encore été envoyé à aucun client. », stop and
report that #594 is not merged.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest`

Expected: FAIL on the four heading assertions (the templates still read « Suivi des biens » / « Propositions et
visites ») and on the empty sentence.

- [ ] **Step 3: Replace the copy in `templates/mandate.html`**

- `<h2 id="proposals-title">Propositions et visites</h2>` → `<h2 id="proposals-title">Suivi des correspondances</h2>`
- `<h2 id="matches-title">Suivi des biens</h2>` → `<h2 id="matches-title">Suivi des correspondances</h2>`
- The `[data-proposals-empty]` paragraph: « Aucun client pour l'instant : ce bien apparaîtra dans le Suivi des biens
  des clients dont la recherche correspond. » → « Aucun client pour l'instant : ce bien apparaîtra dans le Suivi des
  correspondances des clients dont la recherche correspond. »

Keep both `id`s, `aria-labelledby`, `data-listing-proposals` and `data-matches-section` unchanged. Do not touch
« Les biens correspondants ne peuvent pas être affichés pour le moment. » (it describes the matches, not the section).

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest`

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): read Suivi des correspondances on both mandates"
```

---

### Task 2: The return links to the section

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/form.html` (the top back link and the four
  locked views' return buttons)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingController.kt`
  (`backLabel`, around line 168)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingControllerTest.kt`,
  `ListingTemplateTest.kt`, `ListingViewsTest.kt`, `OfferFormTemplateTest.kt`

**Interfaces:**
- Consumes: `ListingController.show`'s `match` parameter (a match id), and `offer/form.html`'s existing `back` model
  attribute (`OfferController.BACK = "/mandates/%d#matches-title"`).
- Produces: the offer form's back link reads « ← Retour au suivi des correspondances » (its secondary returns « Retour
  au suivi des correspondances »); a listing page opened from a match reads « ← Retour au suivi des correspondances ».

- [ ] **Step 1: Write the failing assertions and the form test**

- `ListingControllerTest`, test `show - a valid match wins over back` (around line 408):

```kotlin
assertEquals("← Retour au suivi des correspondances", view.backLabel)
```

- `ListingTemplateTest`, the match-return test (around line 524):

```kotlin
assertEquals("← Retour au suivi des correspondances", page.selectFirst(".back-link a")?.text())
```

- `ListingViewsTest`, the co-broker sample (around lines 1129 and 1143): change both literals to
  `"← Retour au suivi des correspondances"`.

- Add to `OfferFormTemplateTest`:

```kotlin
@Test
fun `the form returns to the search's Suivi des correspondances`() {
    val page = render(get("/mandates/204/offers/new").param("match", "9008"))

    val back = page.selectFirst("[data-back-link]")!!
    assertEquals("← Retour au suivi des correspondances", back.text())
    assertEquals("/mandates/204#matches-title", back.attr("href"))
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ListingControllerTest,ListingTemplateTest,ListingViewsTest,OfferFormTemplateTest`

Expected: FAIL — the two listing surfaces still read « ← Retour aux biens correspondants », the form test fails on the
link text.

- [ ] **Step 3: Replace the labels**

- In `templates/offer/form.html`: `← Retour aux biens correspondants` → `← Retour au suivi des correspondances`; each
  `Retour aux biens correspondants` button label → `Retour au suivi des correspondances`.
- In `ListingController.kt`, the `match != null` branch of `backLabel`: `"← Retour aux biens correspondants"` →
  `"← Retour au suivi des correspondances"`. Leave the other branches (`← Retour`, `← Retour à l'espace agent`,
  `← Retour au mandat`) unchanged.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ListingControllerTest,ListingTemplateTest,ListingViewsTest,OfferFormTemplateTest`

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/form.html \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingController.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt
git commit -m "feat(npc): return to Suivi des correspondances"
```

---

### Task 3: The comments, KDoc and test names

**Files:**
- Modify (comments only): `templates/mandate.html`, `templates/fragments/visit-detail.html`,
  `templates/listing.html`
- Modify (KDoc only): `ui/offer/OfferController.kt`, `ui/match/MatchView.kt`, `ui/match/MatchGroup.kt`,
  `ui/match/MatchViews.kt`, `ui/match/MatchRules.kt`, `ui/match/MatchController.kt`, `ui/mandate/MandateController.kt`,
  `ui/listing/ProposalGroup.kt`, `ui/listing/ListingViews.kt`, `ui/listing/ListingView.kt`,
  `ui/listing/ListingRules.kt` (all under `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/`)
- Modify (comments only): `src/main/assets/css/home.css`, `src/main/assets/css/offers.css`,
  `src/main/assets/css/visit.css`, `src/main/assets/js/mandate.js`
- Test comments: `MandateTemplateTest.kt`, `MandateControllerTest.kt`, `ListingRulesTest.kt`

**Interfaces:**
- No code changes; every replacement names the same section, so the section's contract is unchanged.

- [ ] **Step 1: Replace the section names in comments**

Use these replacements (each is a comment or KDoc, no rendered text):

| File | Old | New |
| --- | --- | --- |
| `templates/mandate.html` | `tracked signed search's Suivi des biens` | `tracked signed search's Suivi des correspondances` |
| `templates/mandate.html` | `published listing's Propositions et visites` | `published listing's Suivi des correspondances` |
| `templates/mandate.html` | `where a search has its Biens correspondants` | `where a search has its Suivi des correspondances` |
| `templates/mandate.html` | `Suivi des biens (#557): a tracked signed search's matches` | `Suivi des correspondances (#557, renamed by #597): a tracked signed search's matches` |
| `templates/fragments/visit-detail.html` | `a card of Biens correspondants or of Propositions et visites` | `a card of Suivi des correspondances on either mandate` |
| `templates/listing.html` | `a *Biens correspondants* card` | `a *Suivi des correspondances* card` |
| `ui/offer/OfferController.kt` | `the mandate's *Suivi des biens* section` | `the mandate's *Suivi des correspondances* section` |
| `ui/match/MatchView.kt` | `a card of *Suivi des biens*` / `The *Suivi des biens* section` | `a card of *Suivi des correspondances*` / `The *Suivi des correspondances* section` |
| `ui/match/MatchGroup.kt` | `The card groups of *Suivi des biens*` | `The card groups of *Suivi des correspondances*` |
| `ui/match/MatchViews.kt` | `the mandate page's *Suivi des biens*` | `the mandate page's *Suivi des correspondances*` |
| `ui/match/MatchRules.kt` | `its *Suivi des biens*` | `its *Suivi des correspondances*` |
| `ui/match/MatchController.kt` | `the mandate page's *Biens correspondants*` | `the mandate page's *Suivi des correspondances*` |
| `ui/mandate/MandateController.kt` | `*Suivi des biens*` (lines 102, 113) | `*Suivi des correspondances*` |
| `ui/mandate/MandateController.kt` | `its *Propositions et visites*` (lines 98, 889) | `its *Suivi des correspondances*` |
| `ui/listing/ProposalGroup.kt` | `published listing's *Propositions et visites*` | `published listing's *Suivi des correspondances*` |
| `ui/listing/ListingViews.kt` | `*Propositions et visites*` (lines 63, 429) | `*Suivi des correspondances*` |
| `ui/listing/ListingView.kt` | `*Propositions et visites*` (lines 76, 87) | `*Suivi des correspondances*` |
| `ui/listing/ListingView.kt` | `the search's *Biens correspondants*` (lines 62, 109) | `the search's *Suivi des correspondances*` |
| `ui/listing/ListingRules.kt` | `*Suivi des biens*` | `*Suivi des correspondances*` |
| `src/main/assets/css/home.css` | `mandate.html › Biens correspondants` / `Biens correspondants / Propositions et visites` | `mandate.html › Suivi des correspondances` / `Suivi des correspondances (both mandates)` |
| `src/main/assets/css/offers.css` | `the Offres and Biens correspondants intros` | `the Offres and Suivi des correspondances intros` |
| `src/main/assets/css/visit.css` | `Biens correspondants, Propositions et visites` | `Suivi des correspondances (both mandates)` |
| `src/main/assets/js/mandate.js` | `*Biens correspondants*` (lines 10, 162) | `*Suivi des correspondances*` |
| `MandateControllerTest.kt` | `cards of Suivi des biens` / `keeps its Suivi des biens` | `cards of Suivi des correspondances` / `keeps its Suivi des correspondances` |
| `MandateTemplateTest.kt` | `// Biens correspondants` / `where a search has its Biens correspondants` / `the Suivi des biens section` | `// Suivi des correspondances` / `where a search has its Suivi des correspondances` / `the Suivi des correspondances section` |
| `ListingRulesTest.kt` | `Mes mandats, Suivi des biens` | `Mes mandats, Suivi des correspondances` |

- [ ] **Step 2: Prove no section-name occurrence remains**

Run:

```bash
cd modules/ndopify-partner-central
rg -n "Suivi des biens|Propositions et visites|Biens correspondants|Retour aux biens" \
  src/main/kotlin src/main/resources src/main/assets src/test --glob '!src/main/html/**'
```

Expected: no output. (« Les biens correspondants ne peuvent pas être affichés… » in `templates/mandate.html` is
lowercase and describes the matches, not the section; it stays and does not match the capitalised patterns above.)

- [ ] **Step 3: Run the affected tests**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest,MandateControllerTest,ListingRulesTest`

Expected: PASS (comments and test names only; the assertions were updated in Tasks 1–2).

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-partner-central/src/main
git add modules/ndopify-partner-central/src/test
git commit -m "docs(npc): name the two sections Suivi des correspondances"
```

---

### Task 4: The PRD's screen name

**Files:**
- Modify: `docs/prd/001-offer-process/README.md` (the §6 *Screens* table, the search mandate row)

**Interfaces:**
- No code; the PRD is the product truth the story cites.

- [ ] **Step 1: Change the row**

In §6 *Screens*, the row

```markdown
| Search mandate — *Suivi des biens* | Mandate page | …
```

becomes

```markdown
| Search mandate — *Suivi des correspondances* | Mandate page | …
```

Leave the *Offres reçues* rows, decision 12 and the rest of the PRD unchanged.

- [ ] **Step 2: Verify**

Run: `rg -n "Suivi des biens|Propositions et visites" docs/prd/001-offer-process/README.md`

Expected: no output.

- [ ] **Step 3: Commit**

```bash
git add docs/prd/001-offer-process/README.md
git commit -m "docs(prd): name the search mandate's Suivi des correspondances"
```

---

### Task 5: The standing prototype

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/mandate.html` (both headings, the listing's empty
  sentence, the page comments)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/listing.html`, `v2/index.html` (comments)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/new.html` (the form's back link)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js` (the locked forms' return
  labels at lines 7230, 7236, 7243 and the read-only listing's back label at 8749; the comments naming the section)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/visit.js` (comment)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/home.css`, `offers.css`, `visit.css` (comments)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md` (a `#597` row in the per-story table)

**Interfaces:**
- Consumes: the approved PRD prototype's copy (`docs/prd/001-offer-process/prototype/`).
- Produces: the standing v2 prototype shows « Suivi des correspondances » on both mandates and « ← Retour au suivi des
  correspondances » on the form and the read-only listing; its README records the port.

- [ ] **Step 1: Rename the visible copy in the standing prototype**

- `v2/mandate.html`: `<h2 id="proposals-title">Propositions et visites</h2>` and
  `<h2 id="matches-title">Suivi des biens</h2>` → both « Suivi des correspondances »; the proposals empty sentence
  « …dans le Suivi des biens des clients… » → « …dans le Suivi des correspondances des clients… »; update the page
  comments that name the sections (`Biens correspondants`, `Propositions et visites`, `Suivi des biens`).
- `v2/offer/new.html`: `← Retour au mandat` → `← Retour au suivi des correspondances` (its `href` already points at
  `../mandate.html?id=204#matches-title`).
- `v2/assets/js/partner-central.js`: the three `"Retour aux biens correspondants"` labels (lines 7230, 7236, 7243) and
  `"← Retour aux biens correspondants"` (line 8749) → « Retour au suivi des correspondances » / « ← Retour au suivi
  des correspondances »; update the comments that name the sections.
- `v2/listing.html`, `v2/index.html`, `v2/assets/js/visit.js`, `v2/assets/css/{home,offers,visit}.css`: the comments
  that name the sections → « Suivi des correspondances ».

- [ ] **Step 2: Record the port**

Add one row to `v2/README.md`'s per-story table, in its style:

```markdown
| `mandate.html`, `offer/new.html`, `listing.html`, `assets/js/partner-central.js` (#597) | Both mandates' match sections read **Suivi des correspondances** (port of the approved `docs/prd/001-offer-process/prototype/` #597 delta; no component, token or CSS added). The search's `#matches-title` and the listing's `#proposals-title` carry the same title, the listing's empty sentence names it, and the offer form and a read-only listing opened from a match return with « ← Retour au suivi des correspondances ». The earlier rows keep the names their slices shipped under. |
```

- [ ] **Step 3: Verify the standing prototype**

Run:

```bash
cd modules/ndopify-partner-central
rg -n "Suivi des biens|Propositions et visites|Biens correspondants|Retour aux biens" \
  src/main/html/v2 --glob '!README.md' --glob '!mandate/close.html'
```

Expected: no output (the README's earlier rows and `v2/mandate/close.html` — the retired closing wizard's record —
are historical and keep their names). Then serve the tree and open
`mandate.html?id=204`, `mandate.html?id=301&listing=published` and `offer/new.html?mandate=204&match=9008` at 390 px:
the headings and return links read the new name, without horizontal scroll.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-partner-central/src/main/html/v2
git commit -m "docs(npc): port the Suivi des correspondances name to the standing prototype"
```

---

### Task 6: Final verification

**Files:**
- No new file; the task is the gate.

- [ ] **Step 1: Run the module's full build**

Run: `cd modules/ndopify-partner-central && mvn verify`

Expected: PASS — ktlint, every test, the coverage gate.

- [ ] **Step 2: Re-run the two greps**

Run the Task 3 and Task 5 greps again; expected: no output.

- [ ] **Step 3: Check the story's scope**

Confirm `git diff --stat origin/main...HEAD` names only `modules/ndopify-partner-central/**` and
`docs/prd/001-offer-process/README.md`; no server, DTO, web-core, e-signature or public-site file.

---

## Self-review

- **Spec coverage:** AC-1 and AC-2 → Tasks 1 and 5; AC-3 → Task 1; AC-4 → Tasks 2 and 5; AC-5 → Task 3; AC-6 → Task 4;
  AC-7 → Task 5 (the PRD prototype itself was committed with the plan); AC-8 → Task 6.
- **Ordering:** #594 is the only prerequisite; Task 1 stops if its one-sentence empty state is not in the tree.
- **Types and names:** no type, field or endpoint changes; the anchors and hooks are named exactly as they ship.
- **Left alone:** #596's listing cards, groups, offer lines and states, the *Offres reçues* thread and its empty
  state, the cards' titles, the compact labels (« Aucun bien correspondant »), « Les biens correspondants ne peuvent
  pas être affichés », `N personnes intéressées`, the v1 prototype, the retired `v2/mandate/close.html`, the v2
  README's earlier rows, and the design branch's earlier plans.
