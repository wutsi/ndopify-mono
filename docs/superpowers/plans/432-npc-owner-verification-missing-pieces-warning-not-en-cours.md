# Owner verification: missing pieces are a warning, not « en cours » — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Split the mandate page's single `PENDING` owner-verification alert into a warning block for missing pieces (*Pièces manquantes*, no action of its own) and an info block for a piece being read (*Vérification du propriétaire en cours*, *Voir les documents*), with the approved compact copy.

**Architecture:** `MandateOwnershipViews` already distinguishes the two sub-states (`missing` non-empty vs `waiting`); only its wording and its `documentsLabel` change. `fragments/mandate-ownership.html` renders two mutually exclusive `PENDING` blocks instead of one, reusing the existing `alert--warning` / `alert--info` vocabulary and the `warning` / `info` icon fragments. No controller, client, DTO or server change; every state stays server-rendered.

**Tech Stack:** Kotlin, Spring Boot BFF (`ndopify-partner-central`), Thymeleaf, jsoup `MandateTemplateTest`, `kotlin.test` + `mockito-kotlin`, ktlint, esbuild bundle (CSS unchanged in behaviour).

**Spec:** https://github.com/wutsi/ndopify-mono/issues/432 (the enriched story body) and the approved prototype (2026-11-30) in `modules/ndopify-partner-central/src/main/html/v2/`: `mandate.html` (the two `PENDING` blocks and their PROTOTYPE comment), `assets/js/mandate-ownership.js` (the class/title/icon/action switch), `assets/js/ownership-copy.js` (the compact piece sentences), `assets/css/ownership.css`, `README.md` (the review state table). That prototype is already on `main`; port it, never redesign it.

## Global Constraints

- One module: `modules/ndopify-partner-central`. No `ndopify-dto`, `ndopify-server`, `ndopify-web-core`, controller, client or endpoint change; no release.
- Both sub-states come from the same `PENDING` verdict: `missing` (non-empty `reasons`) and `waiting` (empty `reasons`). No new field, status, flag or reason code.
- UI text is French, exactly the approved prototype's words; code, comments and docs are English.
- The fragment is server-rendered and complete without JavaScript (`WEB-1`); the warning is named by its title and a warning icon, never by colour alone (`A11Y-4`); only existing alert, icon and CSS tokens are used (`DS-1`, `DS-5`), no new colour.
- The missing block has **no action of its own** — the intro's *section Documents* link and the Documents section's *Ajouter un document* are the way to fix it. The reading block's one action is *Voir les documents* to `#documents-title`.
- `VERIFIED` (including overridden), `FAILED` and unavailable states are untouched; a SEARCH, CLOSED or CANCELLED mandate still renders no section and makes no ownership call.
- Tests: `kotlin.test` assertions, `mockito-kotlin` mocks, files mirror the main package. Every new behaviour starts with a failing test (`TDD-2`, `TDD-3`).
- Documentation ships with the behaviour (`DOC-3`): the fragment's header comment, `src/main/assets/css/ownership.css`'s header and the owner-verification paragraph of `modules/ndopify-partner-central/CLAUDE.md`.
- No dead code, no refactor beyond the two framings, no extra polish (`YAGNI-1`, `KISS-1`).
- `mvn verify` in the module must pass (ktlint, tests, JaCoCo gate, asset bundle).

## Review Focus

- **A `PENDING` verdict with an unknown reason code:** the warning block still shows the generic line (*Une pièce manque pour vérifier le propriétaire : vérifiez les documents du mandat.*), never the reading sentence. Task 1.
- **A `PENDING` verdict with both pieces missing, or one:** one `<li>` per reason, in the server's order, no duplicate line. Task 1 and Task 2.
- **`documentsLabel` null while a piece is missing, but a stale action still rendered:** the template must not render *Ajouter ces pièces dans Documents* or any button in the warning block; the test asserts the block has no `.ownership__actions`. Task 1 and Task 2.
- **The two framings' markup crossing over:** the warning block never carries `data-ownership-pending`, the info block never carries `data-ownership-missing`, and neither carries a status pill. Task 2.
- **A `FAILED`, `VERIFIED` or unavailable verdict swallowed by the new `th:if` conditions:** those blocks keep their current words, classes, links and hint. Task 2.
- **Copy drift between the view and the prototype:** `MandateOwnershipViews` and the tests pin the same exact sentences as `assets/js/ownership-copy.js`. Task 1 and Task 2.

---

## File Structure

- Modify `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOwnershipViews.kt` — compact missing/reading copy, and no button while a piece is missing.
- Modify `src/main/resources/templates/fragments/mandate-ownership.html` — two `PENDING` blocks, their header comment.
- Modify `src/main/assets/css/ownership.css` — the alert-vocabulary header comment (no rule change).
- Modify `modules/ndopify-partner-central/CLAUDE.md` — the owner-verification paragraph.
- Test `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOwnershipViewsTest.kt`.
- Test `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`.

No file is created: the prototype and its README are already on `main` from the grooming commit.

---

### Task 1: Word the two `PENDING` sub-states, and drop the missing-piece action

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOwnershipViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOwnershipViewsTest.kt`

**Interfaces:**
- Consumes: `OwnershipVerification(PENDING, reasons)`; the existing `missing` / `waiting` derivation in `MandateOwnershipViews.section(mandate, verification, listingId)`.
- Produces: `OwnershipSectionView.missing` (compact lines), `OwnershipSectionView.waiting` (new sentence) and `OwnershipSectionView.documentsLabel` (`null` when a piece is missing, `"Voir les documents"` when reading). No signature change.

- [ ] **Step 1: Update the failing tests**

In `MandateOwnershipViewsTest`, in `pending names the missing pieces`, assert the compact copy and the absence of an action:

```kotlin
assertEquals(
    listOf(
        "Pièce d'identité : carte nationale d'identité (recto et verso) ou passeport, " +
            "au nom du propriétaire.",
        "Document de propriété : titre foncier ou certificat de propriété, à son nom.",
    ),
    view.missing,
)
assertNull(view.documentsLabel)
```

In `pending with no reason is in flight`, assert the new reading sentence:

```kotlin
assertEquals(
    "La lecture des pièces est en cours. La vérification suivra automatiquement.",
    view.waiting,
)
assertEquals("Voir les documents", view.documentsLabel)
```

Leave the `VERIFIED`, overridden, `FAILED` and unavailable tests untouched: their behaviour must not change.

- [ ] **Step 2: Run them to make sure they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateOwnershipViewsTest`
Expected: FAIL — the old two-sentence copy and `"Ajouter ces pièces dans Documents"`.

- [ ] **Step 3: Change the copy and the action**

In `MandateOwnershipViews`, replace the four private constants with the approved strings:

```kotlin
private const val MISSING_ID =
    "Pièce d'identité : carte nationale d'identité (recto et verso) ou passeport, au nom du propriétaire."
private const val MISSING_DOCUMENT =
    "Document de propriété : titre foncier ou certificat de propriété, à son nom."
private const val MISSING_OTHER =
    "Une pièce manque pour vérifier le propriétaire : vérifiez les documents du mandat."
private const val WAITING =
    "La lecture des pièces est en cours. La vérification suivra automatiquement."
private const val SEE_DOCUMENTS = "Voir les documents"
```

and set `documentsLabel = if (waiting) SEE_DOCUMENTS else null` (the missing framing has no action of its own). Keep the KDoc line that says `PENDING` has no status pill — its block already says whether pieces are missing or being read.

- [ ] **Step 4: Run the tests, then ktlint**

Run: `mvn test -Dtest=MandateOwnershipViewsTest` — Expected: PASS.
Run: `mvn validate` — Expected: BUILD SUCCESS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOwnershipViews.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOwnershipViewsTest.kt
git commit -m "feat(npc): word a pending owner verification by what is missing or being read" -m "Refs #432"
```

---

### Task 2: Render both `PENDING` framings on the mandate page

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-ownership.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/ownership.css` (header comment only)
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (owner-verification paragraph)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1's `OwnershipSectionView` fields and `fragments/icon.html`'s `warning` and `info` fragments, already used by the section.
- Produces: a warning block marked `data-ownership-missing` (title *Pièces manquantes*, no `.ownership__actions`) and an info block marked `data-ownership-pending` (title *Vérification du propriétaire en cours*, *Voir les documents*), mutually exclusive.

- [ ] **Step 1: Update the failing template test**

In `MandateTemplateTest`, replace the `PENDING` part of `the owner verification renders its states` with the two framings (the `verificationSection()` and `reason(...)` helpers already exist):

```kotlin
doReturn(OwnershipVerification(OwnershipVerificationStatus.PENDING, listOf(reason("OWNERSHIP_ID_MISSING"))))
    .whenever(mandateClient).ownership(201)
val missing = verificationSection()

assertTrue(missing.text().contains("Vérification du propriétaire"))
val missingBlock = missing.selectFirst("[data-ownership-missing]")!!
assertTrue(missingBlock.hasClass("alert--warning"))
assertFalse(missingBlock.hasClass("alert--info"))
assertTrue(missingBlock.text().contains("Pièces manquantes"))
assertFalse(missingBlock.text().contains("Vérification du propriétaire en cours"))
assertTrue(missingBlock.text().contains("Pièce d'identité : carte nationale d'identité"))
assertNull(missingBlock.selectFirst(".ownership__actions"))
assertEquals("#documents-title", missing.selectFirst("a[href='#documents-title']")!!.attr("href"))
assertNull(missing.selectFirst("[data-ownership-pending]"))
assertNull(missing.selectFirst(".ownership__head .status-tag"))

doReturn(OwnershipVerification(OwnershipVerificationStatus.PENDING)).whenever(mandateClient).ownership(201)
val reading = verificationSection()

val readingBlock = reading.selectFirst("[data-ownership-pending]")!!
assertTrue(readingBlock.hasClass("alert--info"))
assertFalse(readingBlock.hasClass("alert--warning"))
assertTrue(readingBlock.text().contains("Vérification du propriétaire en cours"))
assertFalse(readingBlock.text().contains("Pièces manquantes"))
assertTrue(readingBlock.text().contains("La lecture des pièces est en cours"))
assertEquals("Voir les documents", readingBlock.selectFirst(".ownership__actions a")!!.text())
assertNull(reading.selectFirst("[data-ownership-missing]"))
assertNull(reading.selectFirst(".ownership__head .status-tag"))
```

- [ ] **Step 2: Run it to make sure it fails**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest`
Expected: FAIL — no `[data-ownership-missing]`; the single info block still carries the missing list.

- [ ] **Step 3: Port the prototype's two blocks**

In `fragments/mandate-ownership.html`, replace the single `<div class="alert alert--info" th:if="${section.status.name() == 'PENDING'}">` block with:

```html
<div class="alert alert--warning"
     th:if="${section.status.name() == 'PENDING' and not #lists.isEmpty(section.missing)}"
     data-ownership-missing>
    <svg th:replace="~{fragments/icon :: warning}"></svg>
    <div>
        <p class="alert__title">Pièces manquantes</p>
        <ul class="ownership__pieces">
            <li th:each="piece : ${section.missing}" th:text="${piece}">Pièce d'identité : carte nationale
                d'identité (recto et verso) ou passeport, au nom du propriétaire.</li>
        </ul>
    </div>
</div>

<div class="alert alert--info"
     th:if="${section.status.name() == 'PENDING' and #lists.isEmpty(section.missing)}"
     data-ownership-pending>
    <svg th:replace="~{fragments/icon :: info}"></svg>
    <div>
        <p class="alert__title">Vérification du propriétaire en cours</p>
        <p th:if="${section.waiting}" th:text="${section.waiting}">La lecture des pièces est en cours.</p>
        <p class="ownership__actions" th:if="${section.documentsLabel}">
            <a class="btn btn--outline btn--compact" href="#documents-title"
               th:text="${section.documentsLabel}">Voir les documents</a>
        </p>
    </div>
</div>
```

The server always sets `waiting` when the list is empty on `PENDING`, so the info block's `th:if` needs no extra condition. The blocks' order is the prototype's: unavailable, missing, reading, failed, verified, location hint.

- [ ] **Step 4: Update the fragment's header comment**

Rewrite the `PENDING` paragraph of the fragment's `<!--/* … */-->` comment to stated two framings: with a piece missing it is a warning block titled *Pièces manquantes*, one line per missing piece, with no action of its own (the intro's Documents link and the Documents section's *Ajouter un document* are the way to fix it); with no reason it is an info block titled *Vérification du propriétaire en cours*, the reading sentence and *Voir les documents*; neither carries a status pill. Keep the other states' paragraphs as they are.

- [ ] **Step 5: Run the template tests**

Run: `mvn test -Dtest=MandateTemplateTest` — Expected: PASS.

- [ ] **Step 6: Update the stylesheet header and the module docs**

In `src/main/assets/css/ownership.css`, change only the header comment's second paragraph to: the verdict is one block per state in the app's existing alert vocabulary — warning when a piece is missing or the check failed / can't be read, info only while a piece is being read, success once the owner is verified. No rule changes; the production fragment's classes are the same.

In `modules/ndopify-partner-central/CLAUDE.md`, in the *owner verification* paragraph of *Pages*, replace the `PENDING` sentence with: `PENDING` with a missing piece is a warning block, *Pièces manquantes*, one line per missing piece (`OWNERSHIP_ID_MISSING` / `OWNERSHIP_DOCUMENT_MISSING`, the generic line for another code), with no action of its own (the intro's Documents link and the Documents section's *Ajouter un document* are the way to fix it); with no reason it is an info block, *Vérification du propriétaire en cours*, with the reading-in-progress sentence and *Voir les documents*. Both link to `#documents-title`. Preserve the rest of the paragraph (the pill rule, `VERIFIED`, `FAILED`, #376 and #377 wording).

- [ ] **Step 7: Verify the module**

Run: `cd modules/ndopify-partner-central && mvn verify` — Expected: BUILD SUCCESS (ktlint, all tests, JaCoCo gate, asset bundle). Then open the built mandate page at 390 px with JavaScript off once: the missing block shows warning styling, its pieces and no button; the reading block shows the info styling and *Voir les documents*; neither scrolls sideways.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-ownership.html \
        modules/ndopify-partner-central/src/main/assets/css/ownership.css \
        modules/ndopify-partner-central/CLAUDE.md \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): render missing owner pieces as a warning, not a running check" -m "Refs #432"
```

---

## Verification of done

- `mvn verify` in `modules/ndopify-partner-central` passes.
- `MandateOwnershipViewsTest` pins the compact copy and the missing framings' absent action; `MandateTemplateTest` pins the two blocks' classes, titles, links and mutual exclusion.
- The prototype in `src/main/html/v2/` is unchanged by the implementation (it is the approved reference, not served).
- No server, DTO, controller or client file appears in the diff.
