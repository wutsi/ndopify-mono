# Empty states say it in one sentence — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make every reviewed Partner Central empty state one short sentence — the state, then the next action after a colon — and make `DESIGN.md`'s empty-state rule say the same, with no layout, component or token change.

**Architecture:** The approved standing prototype (`modules/ndopify-partner-central/src/main/html/v2`, committed on `main` with this groom) is ported as copy into the Thymeleaf templates and the two Kotlin label constants; the design rule is corrected in its `docs/references/design` fragment. No helper, lookup table or new component: the sentences live where they are rendered, and the existing tests pin each one.

**Tech Stack:** Kotlin, Spring Boot MVC, Thymeleaf, `kotlin.test` + Jsoup `MockMvc` template tests.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/594 — approved prototype: the standing v2 tree under `modules/ndopify-partner-central/src/main/html/v2/` (committed on `main` with this groom).

## Global Constraints

- **Scope:** `modules/ndopify-partner-central` and the `DESIGN.md › Empty states` fragment only; `Shared code: none` (SOC-4). No `ndopify-dto`, `ndopify-web-core`, `ndopify-server`, `ndopify-web` or `ndopify-esignature` change; the e-signature portal's one empty state (« Aucun document annoncé. ») is already compliant.
- **Approved prototype is the baseline** (DS-5): port its copy, do not redesign it, and do not edit the v2 tree in implementation — it is already committed on `main`. The v1 prototype (top-level `src/main/html/*.html`) and the PRD-001 prototype are historical records; leave them untouched.
- **One concern per task** (SOC-1): a task changes one page group's copy and its tests. No unrelated refactor, no copy linter, no new dependency (YAGNI-1).
- **No new abstraction** (KISS-1, DRY-1): the literal sentence stays in its template or its existing `const val`; no lookup table, formatter or message-bundle entry. `messages.properties` keeps only the server-keyed words.
- **Copy is truth, in French** (DS-4, WEB-5): use the issue's exact strings; no sentence promises anything the code does not do.
- **Empty state rule** (DS-3): a list that can be empty says why and what happens next; an error/unavailable state is not an empty list and keeps its alert wording.
- **Server-rendered** (WEB-1, WEB-2): every changed sentence is in the HTML the server renders; no JavaScript enables it.
- **Phone first** (WEB-3): the new sentences are shorter than the ones they replace; check 390 px that a colon and its clause wrap without overflow (the approved prototype check).
- **Tests assert rendered text** (TDD-2, TDD-3): the module's existing `kotlin.test` + Jsoup template tests; compare the rendered text, not an internal constant where a page is under test.
- **Docs ship with the copy** (DOC-3): `docs/references/design/patterns.md` changes in the same PR as the templates.
- **Verification:** `cd modules/ndopify-partner-central && mvn verify` passes (ktlint + tests + coverage).

## Review Focus

1. **A template without its test, or a test still expecting the old sentence** — the copy change would pass a green suite while the page keeps two sentences, or the reverse. Every task updates the assertion before the template, and Task 6 greps for the old strings.
2. **The Documents writable/read-only split** — the `th:unless` / `th:if` pair inverted would show two sentences on an active mandate or no way forward on a closed one. Task 2's two tests pin both states.
3. **The compact labels' two call sites** — `SearchStatsView.EMPTY` and `MatchRules.interest(0)` are the same copy in two places; changing one leaves « pour l'instant » on one card type. Task 4's tests cover both and every consumer.
4. **The e-signature portal** — its title names the story, so a developer may "finish the job" there. It has no two-sentence list empty state; any e-signature diff is scope creep (YAGNI-1).
5. **The `DESIGN.md` rule versus the kept bare states** — a rule that requires a colon would invalidate « Aucun document annoncé. », « Aucune offre » and the other kept strings. Task 5's wording allows the bare state where the section's action names the next step.
6. **The v1 and PRD prototypes** — the same old copy still exists there; they are historical records, and touching them is a finding (DS-5, YAGNI-1).

---

### Task 1: Home's two empty lists

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/index.html:346-349,387-390`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt:679,868`

**Interfaces:**
- Consumes: `visits.requested` / `visits.upcoming` / `visits.unavailable` and `mandates` / `mandatesUnavailable` — the model the controller already supplies.
- Produces: `[data-visits-empty]` reads « Aucune visite prévue : les demandes de visite apparaîtront ici et vous recevrez un e-mail. »; `[data-mandates-empty]` reads « Aucun mandat en cours : acceptez-en un pour le retrouver ici. ».

- [ ] **Step 1: Update the two Home template assertions**

In `HomeTemplateTest`, in `no mandate` (around line 679) and `no visits - empty state` (around line 868), replace the expected strings:

```kotlin
assertEquals(
    "Aucun mandat en cours : acceptez-en un pour le retrouver ici.",
    empty.text(),
)
```

```kotlin
assertEquals(
    "Aucune visite prévue : les demandes de visite apparaîtront ici et vous recevrez un e-mail.",
    empty.text(),
)
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=HomeTemplateTest`
Expected: FAIL — the two assertions read the old sentences.

- [ ] **Step 3: Replace the copy in `templates/index.html`**

At lines 346-349, replace the two lines with the one sentence. At line 389, replace the line with « Aucun mandat en cours : acceptez-en un pour le retrouver ici. ». Do not change the `th:if` / `th:attr` conditions.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=HomeTemplateTest`
Expected: PASS, including `no mandate`, `no visits - empty state` and the existing home template tests.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/index.html \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt
git commit -m "fix(npc): the home empty states say it in one sentence (#594)"
```

---

### Task 2: The mandate page's proposals, matches, offers and documents

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html:466-470,702-706`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-offers-received.html:58-62`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-documents.html:74-79`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt:726-730,2021-2028,2420-2431,2983-2991`

**Interfaces:**
- Consumes: `listingProposals.rows` / `.outcomes`, `matchSection.matches` / `.outcomes`, `receivedOfferSection.rows`, and `DocumentSectionView.writable` / `.emptyHint` — all already in the model.
- Produces: `[data-proposals-empty]`, `[data-match-empty]`, `[data-offers-received-empty]` each render their one sentence; `[data-documents-empty-state]` exists only on a read-only mandate, and `[data-documents-empty-hint]` only on a writable one.

- [ ] **Step 1: Update the proposals, matches and received-offers assertions**

In `MandateTemplateTest`:

- `approved - landlord with listing published - not sent to anyone` (around line 726): after `assertNotNull(...)`, add

```kotlin
assertEquals(
    "Aucun client pour l'instant : ce bien apparaîtra dans le Suivi des biens des clients dont la recherche correspond.",
    plain(section.selectFirst("[data-proposals-empty]")),
)
```

- `matches - empty` (around line 2021): replace the `startsWith` assertion with

```kotlin
assertEquals(
    "Aucun bien correspondant : une annonce publiée qui correspondra apparaîtra ici et vous recevrez un e-mail.",
    plain(section.selectFirst("[data-match-empty]")),
)
```

- `an empty received thread says where to start` (around line 2983): replace the expected string with

```kotlin
"Aucune offre à suivre : l'offre approuvée par un acheteur apparaîtra ici, prête à transmettre au propriétaire.",
```

- [ ] **Step 2: Replace `documents - none` and add the read-only empty state**

Replace the body of `documents - none` (around line 2420) with the writable case:

```kotlin
@Test
fun `documents - none`() {
    val section = render(get("/mandates/201")).selectFirst("[data-documents]")!!

    val empty = section.selectFirst("[data-documents-empty]")!!
    assertNull(empty.selectFirst("[data-documents-empty-state]"))
    assertTrue(empty.selectFirst("[data-documents-empty-hint]")!!.text().contains("bulletin de paie"))
    assertNull(section.selectFirst("[data-documents-list]"))
    assertEquals(
        "0 document sur 5. Identité et financement du client, jamais publiés.",
        section.selectFirst(".documents__intro")?.text()?.replace("\u00a0", " "),
    )
}
```

Add after it:

```kotlin
@Test
fun `documents - none on a read-only mandate shows the state sentence only`() {
    doReturn(APPROVED.copy(status = MandateStatus.CLOSED)).whenever(mandateClient).get(201)
    doReturn(emptyList<MandateDocument>()).whenever(documentClient).search(201)

    val empty = render(get("/mandates/201")).selectFirst("[data-documents-empty]")!!

    assertEquals("Aucun document pour ce mandat.", empty.selectFirst("[data-documents-empty-state]")?.text())
    assertNull(empty.selectFirst("[data-documents-empty-hint]"))
}
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest`
Expected: FAIL — the old sentences and the two-paragraph Documents empty state.

- [ ] **Step 4: Replace the four template blocks**

In `templates/mandate.html`:

- Propositions (lines 466-470): replace with

```html
<p class="assignments__empty" th:if="${#lists.isEmpty(p.rows) && p.outcomes == null}"
   data-proposals-empty>
    Aucun client pour l'instant : ce bien apparaîtra dans le Suivi des biens des clients dont la recherche correspond.
</p>
```

- Suivi des biens (lines 702-706): replace with

```html
<p class="assignments__empty"
   th:if="${#lists.isEmpty(ms.matches) && ms.outcomes == null}" data-match-empty>
    Aucun bien correspondant : une annonce publiée qui correspondra apparaîtra ici et vous recevrez un e-mail.
</p>
```

In `templates/fragments/mandate-offers-received.html` (lines 58-62), replace the paragraph with

```html
<p>Aucune offre à suivre : l'offre approuvée par un acheteur apparaîtra ici, prête à transmettre au propriétaire.</p>
```

In `templates/fragments/mandate-documents.html` (lines 74-79), gate the state paragraph and keep the hint:

```html
<div class="assignments__empty" th:if="${!section.unavailable and #lists.isEmpty(section.rows)}"
     data-documents-empty>
    <p th:unless="${section.writable}" data-documents-empty-state>Aucun document pour ce mandat.</p>
    <p th:if="${section.writable}" th:text="${section.emptyHint}" data-documents-empty-hint>Ajoutez la pièce
        d'identité du vendeur.</p>
</div>
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest`
Expected: PASS, including the four updated tests and `documents - read-only once closed`.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
        modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-offers-received.html \
        modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-documents.html \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "fix(npc): the mandate empty states say it in one sentence (#594)"
```

---

### Task 3: The offer form, the document page and the KYC placeholders

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/form.html:337-341`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/document.html:93-98`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/kyc.html:53,94,137`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt:253-259`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentTemplateTest.kt:634-646`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/kyc/KycTemplateTest.kt:103-127`

**Interfaces:**
- Consumes: the offer form's `documents` list, the document page's `reading.noData`, and the KYC `photoUrls` map the views already supply.
- Produces: `[data-offer-no-documents]` reads the offer sentence; `[data-reading-empty]` reads the extraction sentence; each `[data-placeholder] p` on KYC reads « Aucune photo ».

- [ ] **Step 1: Update the three tests**

In `OfferFormTemplateTest` (around line 253), replace the expected string with:

```kotlin
"Aucun document dans ce mandat : vous pouvez enregistrer l'offre, votre client présentera ses justificatifs au propriétaire.",
```

In `MandateDocumentTemplateTest` (around line 634), replace the `startsWith` assertion with the exact rendered sentence, keeping the `\u00A0` normalization:

```kotlin
assertEquals(
    "Aucune donnée lue : vérifiez la pièce, qui reste consultable.",
    reading.selectFirst("[data-reading-empty]")!!.text().replace('\u00A0', ' '),
)
```

In `KycTemplateTest`, in `front` (around line 103), add:

```kotlin
assertEquals("Aucune photo", page.selectFirst("[data-placeholder] p")?.text())
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferFormTemplateTest,MandateDocumentTemplateTest,KycTemplateTest`
Expected: FAIL — the old offer and extraction sentences and « Aucune photo pour l'instant ».

- [ ] **Step 3: Replace the copy in the three templates**

`templates/offer/form.html` (lines 337-341):

```html
<div class="assignments__empty" th:if="${#lists.isEmpty(documents)}"
     data-offer-no-documents>
    <p>Aucun document dans ce mandat : vous pouvez enregistrer l'offre, votre client présentera ses justificatifs
        au propriétaire.</p>
</div>
```

`templates/mandate/document.html` (lines 94-98), keeping the non-breaking space before the colon as the current
template does:

```html
<p>Aucune donnée lue&nbsp;: vérifiez la pièce, qui reste consultable.</p>
```

`templates/kyc.html`: replace each of the three `<p>Aucune photo pour l'instant</p>` with `<p>Aucune photo</p>`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferFormTemplateTest,MandateDocumentTemplateTest,KycTemplateTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/form.html \
        modules/ndopify-partner-central/src/main/resources/templates/mandate/document.html \
        modules/ndopify-partner-central/src/main/resources/templates/kyc.html \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentTemplateTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/kyc/KycTemplateTest.kt
git commit -m "fix(npc): the offer, document and KYC empty states say it in one sentence (#594)"
```

---

### Task 4: The compact activity labels

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsView.kt:43`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRules.kt:143`
- Test: `.../ui/mandate/SearchStatsViewTest.kt:46,74`
- Test: `.../ui/match/MatchRulesTest.kt:462`
- Test: `.../ui/listing/ListingStatsViewTest.kt:15`
- Test: `.../ui/home/HomeControllerTest.kt:550,656`
- Test: `.../ui/home/HomeTemplateTest.kt:618`
- Test: `.../ui/mandate/MandateCardsTest.kt:189,281`
- Test: `.../ui/mandate/MandateTemplateTest.kt:510`

**Interfaces:**
- Consumes: `SearchStatsView.EMPTY` and `MatchRules.interest(accepted)` — the two producers of the compact labels.
- Produces: `SearchStatsView.EMPTY == "Aucun bien correspondant"`; `MatchRules.interest(0) == "Aucune personne intéressée"`; every consumer's line is « Aucune personne intéressée · Aucune visite ».

- [ ] **Step 1: Update every assertion that carries « pour l'instant »**

Replace `"Aucun bien correspondant pour l'instant"` with `"Aucun bien correspondant"` in `SearchStatsViewTest` (2),
`HomeControllerTest:550`, `HomeTemplateTest:618` and `MandateCardsTest:281`. Replace every
`"Aucune personne intéressée pour l'instant · Aucune visite"` with `"Aucune personne intéressée · Aucune visite"` in
`ListingStatsViewTest:15`, `HomeControllerTest:656`, `MandateCardsTest:189` and `MandateTemplateTest:510`; in
`MatchRulesTest:462`, replace the standalone `"Aucune personne intéressée pour l'instant"` with
`"Aucune personne intéressée"`.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=SearchStatsViewTest,MatchRulesTest,ListingStatsViewTest,HomeControllerTest,HomeTemplateTest,MandateCardsTest,MandateTemplateTest`
Expected: FAIL on the five « pour l'instant » assertions.

- [ ] **Step 3: Change the two constants**

`SearchStatsView.kt`: `const val EMPTY = "Aucun bien correspondant"`.
`MatchRules.kt`: `0 -> "Aucune personne intéressée"`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=SearchStatsViewTest,MatchRulesTest,ListingStatsViewTest,HomeControllerTest,HomeTemplateTest,MandateCardsTest,MandateTemplateTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsView.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRules.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/SearchStatsViewTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRulesTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingStatsViewTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeControllerTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCardsTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "fix(npc): the activity labels drop the filler (#594)"
```

---

### Task 5: The `DESIGN.md` empty-state rule

**Files:**
- Modify: `docs/references/design/patterns.md:106-112`
- Verify: `DESIGN.md:197` (the index row `Empty states` → `patterns.md#empty-states` still resolves; no edit)

**Interfaces:**
- Consumes: the two shipped sentences from Tasks 1 and 2.
- Produces: the *Empty states* fragment's new prose, with those two sentences as its examples.

- [ ] **Step 1: Replace the Empty states section**

In `docs/references/design/patterns.md`, replace lines 106-112 with:

```markdown
## Empty states

A list that can be empty says it in one short sentence: the state, then what happens or what to do next after a
colon — "Aucune visite prévue : les demandes de visite apparaîtront ici et vous recevrez un e-mail."; "Aucun bien
correspondant : une annonce publiée qui correspondra apparaîtra ici et vous recevrez un e-mail." No second
explanatory sentence and no filler. Where the section's own action already names the next step, the bare state is
enough ("Aucune offre", "Aucune visite planifiée"); a placeholder label stays a label ("Aucune photo"). Never
"Aucun résultat" alone. When the section couldn't be read (the server failed), it says so instead ("indisponible
pour le moment") — an error is not an empty list.
```

- [ ] **Step 2: Check the examples against the shipped copy**

Run:

```bash
rg -n "Aucune visite prévue :|Aucun bien correspondant :" \
  modules/ndopify-partner-central/src/main/resources/templates/index.html \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html
```

Expected: the template lines match the two sentences in the new rule, word for word.

- [ ] **Step 3: Commit**

```bash
git add docs/references/design/patterns.md
git commit -m "docs(design): empty states say it in one sentence (#594)"
```

---

### Task 6: Verify the module and the scope

**Files:**
- Verify only; no edit.

- [ ] **Step 1: Run the module's verification**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: BUILD SUCCESS — ktlint, every test and the coverage gate.

- [ ] **Step 2: Confirm no old copy remains in the served code**

Run:

```bash
rg -n "Aucune visite prévue\. |Vous n'avez aucun mandat en cours|Ce bien n'a encore été envoyé|Aucun de vos biens ne correspond|Aucune offre à suivre\. |Aucune offre à suivre pour ce mandat|Aucun document dans ce mandat\. |Aucune donnée n'a été lue|Aucun bien correspondant pour l'instant|Aucune personne intéressée pour l'instant|Aucune photo pour l'instant" \
  modules/ndopify-partner-central/src/main/resources/templates \
  modules/ndopify-partner-central/src/main/kotlin \
  modules/ndopify-partner-central/src/test \
  modules/ndopify-partner-central/src/main/html/v2
```

Expected: no output. (The v1 `src/main/html/*.html` and the PRD-001 prototype are historical and may still contain the
old copy; they are not in this path list.)

- [ ] **Step 3: Confirm the scope**

Run: `git diff --stat origin/main...HEAD`
Expected: only the templates, the two Kotlin files, the listed tests and `docs/references/design/patterns.md`. No
`modules/ndopify-esignature`, `modules/ndopify-web`, `modules/ndopify-server`, `modules/ndopify-dto`,
`modules/ndopify-web-core`, v1 prototype or PRD-001 prototype path.

- [ ] **Step 4: Report**

No commit. If a check fails, fix it in the task that owns the file and re-run its test before returning to this task.

---

## Self-Review

- **Spec coverage:** AC-1 → Task 1; AC-2 → Task 2 Steps 1 and 4; AC-3 → Task 2 Steps 1 and 4; AC-4 → Task 2 Steps 2 and 4; AC-5 → Task 3; AC-6 → Task 3; AC-7 → Task 3 (KYC) and Task 4 (activity labels); AC-8 → Task 5; AC-9 → Task 6 Step 3 (no e-signature diff); AC-10 → the prototype is committed on `main` with this groom and Task 6 Step 3 confirms it is not edited again; AC-11 → the unchanged error tests still run in each task; AC-12 → every task's test run and Task 6 Step 1.
- **Step scan:** each step names one file group and one check; the test steps carry the exact strings; the template steps carry the exact markup; the doc step carries the exact prose; no step says "handle the edge cases" or "add tests".
- **Type consistency:** `SearchStatsView.EMPTY`, `MatchRules.interest`, `DocumentSectionView.writable` / `.emptyHint`, the `[data-*]` hooks and the test method names match the shipped code.
- **Review Focus:** 1 → every task's test run and Task 6 Step 2; 2 → Task 2 Step 2; 3 → Task 4 Steps 1–4; 4 → Task 6 Step 3; 5 → Task 5 Step 2; 6 → Task 6 Step 3.
- **Proportion:** four copy tasks, one rule task and one verification task for a ten-string change; no task is larger than the page group it owns.

## Dependencies

None. No open story's merged work is a prerequisite, no parent epic and no PRD; no `blockedBy` link.
