# Shorten Partner Central's top back links and keep the mandate toolbar inline on mobile — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #754 · **Epic:** none · **Blocked by:** none

**Goal:** Every Partner Central page's top back link lets the arrow carry the back meaning (« ← Accueil », « ← Mandat », « ← Suivi des correspondances », « ← Offres reçues », « ← Annonce », « ← Agent »), keeping each link's destination and every lower-page button and alert link unchanged, and the mandate page's « ← Accueil » and « Modifier le mandat » stay on one line and vertically aligned at every mobile width from 320 px up.

**Architecture:** A port of the approved standing prototype into `ndopify-partner-central`: static top back-link wording in the Thymeleaf templates, dynamic context labels in `AgentProfileController`, `ListingController`, `ListingView` and `ListingViews`, and the approved `.page-toolbar` rules in `home.css`. No new class, component, token, JavaScript, endpoint, DTO or server change.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, esbuild CSS bundle checked by `BundledAssetsTest`, Maven.

**Spec:** [story #754](https://github.com/wutsi/ndopify-mono/issues/754) — its enriched body, acceptance criteria AC1–AC7, assumptions and approved prototype mapping are the design artifact.

**Approved prototype (approved 2026-12-18):** [docs/prototype/partner-central/v2/](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md) (*To review #754*) — its pages ([mandate.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/mandate.html), [visit.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/visit.html), [telegram.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/telegram.html), [agent.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/agent.html), [listing.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/listing.html), `listing/*.html`, `offer/{show,new,received}.html`, `mandate/{contract,co-brokerage,document,document-new,edit,visit}.html`) and the approved [home.css](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/css/home.css) `.page-toolbar` block. Port its labels and toolbar rules; never redesign it. No PRD exists.

## File Structure

- `modules/ndopify-partner-central/src/main/resources/templates/`: shorthand wording on the top back link of `mandate.html`, `visit.html`, `telegram.html`, `offer/show.html`, `offer/form.html`, `offer/received.html`, `listing.html`, `listing/section.html`, `listing/photos.html`, `agent.html`, `mandate/contract.html`, `mandate/co-brokerage.html`, `mandate/document.html`, `mandate/document-new.html`, `mandate/edit.html`, `mandate/visit.html`; stale template comments that quote the old wording updated in the same pass.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileController.kt`: `BACK` and `BACK_TO_LISTING` constants.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingController.kt`, `ListingView.kt`, `ListingViews.kt`: dynamic listing back labels and their defaults.
- `modules/ndopify-partner-central/src/main/assets/css/home.css`: `.page-toolbar` block ported from the approved prototype.
- Tests: `MandateTemplateTest`, `VisitTemplateTest`, `TelegramTemplateTest`, `OfferTemplateTest`, `OfferFormTemplateTest`, `ReceivedOfferTemplateTest`, `ListingSectionTemplateTest`, `ListingPhotoTemplateTest`, `AgentProfileTemplateTest`, `AgentProfileControllerTest`, `ListingTemplateTest`, `ListingControllerTest`, `ListingViewsTest`, `MandateContractTemplateTest`, `MandateCoBrokerageTemplateTest`, `MandateDocumentTemplateTest`, `MandateEditTemplateTest`, `MandateVisitTemplateTest`, `BundledAssetsTest`.

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | Task 1 `AC1 - …` tests in `MandateTemplateTest`, `VisitTemplateTest`, `TelegramTemplateTest` |
| AC2 | Task 1 `AC2 - …` tests in `OfferTemplateTest`, `OfferFormTemplateTest`, `ReceivedOfferTemplateTest` |
| AC3 | Task 1 `AC3 - …` section/photos tests in `ListingSectionTemplateTest` and `ListingPhotoTemplateTest`; Task 2 `AC3 - …` tests in `ListingControllerTest` and `ListingTemplateTest` |
| AC4 | Task 2 `AC4 - …` tests in `AgentProfileControllerTest` and `AgentProfileTemplateTest` |
| AC5 | Task 1 `AC5 - …` tests in the five mandate sub-page template tests |
| AC6 | Task 1 `AC6 - …` tests in `OfferTemplateTest`, `OfferFormTemplateTest`, `ReceivedOfferTemplateTest`, `ListingTemplateTest`/`ListingPhotoTemplateTest` (existing kept assertions); Task 2 `AC6 - …` test in `AgentProfileTemplateTest` |
| AC7 | Task 3 `AC7 - …` tests in `BundledAssetsTest` and `MandateTemplateTest` |

## Global Constraints

- **Scope:** `modules/ndopify-partner-central` only; `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-web`, `ndopify-esignature`, `ndopify-cli`, `DESIGN.md` and `docs/references/design/` are untouched; `docs/prototype/partner-central/` is already approved and committed on `main` — do not edit it (SOC-1, SOC-4, BIND-1).
- **One place per concern:** static wording stays in the templates, dynamic context labels stay in the controllers and view models where they are built today, and the toolbar look stays in `home.css` under `.page-toolbar`; no new helper object, constant table or view property (SOC-1, SOC-4, DRY-1, KISS-1, YAGNI-1).
- **Reuse the shipped design:** reuse `.page-toolbar`, `.back-link`, `.btn--secondary.btn--compact` and the existing `--space-2` / `--space-3` tokens; no new token, class, component, variant, CSS file or JavaScript (DRY-1, DRY-4, DS-1, DS-2, DS-5, DS-9).
- **Port, don't redesign (DS-5):** the template wording and the `.page-toolbar` rules are the approved prototype's; lower-page buttons and alert links keep their existing wording (AC6).
- **Server-rendered, no JavaScript (WEB-1, WEB-2, WEB-3, WEB-5):** real anchors with the same destinations; the page works without JavaScript; mobile-first; all visible copy stays French.
- **Accessibility (A11Y-1, A11Y-2, A11Y-3, A11Y-4, A11Y-6):** the links remain anchors with visible text; the existing 44 px link/tap targets and contrast stay; nothing wraps or overflows at 320 px.
- **No data or tenancy change (TEN-2, PRIV-2, PRIV-19):** no view model field or read changes; fixtures stay synthetic.
- **Docs ship with the code (DOC-2, DOC-3):** update the template comments and KDoc sentences that quote the old back-link wording or describe the old generic label; no `AGENTS.md` edit.
- **Tests (TDD-1, TDD-2, TDD-4, TDD-7, TDD-8):** each criterion is pinned by a template, controller, view or bundle test named `AC<n> - …`, using `kotlin.test` assertions and mockito-kotlin; existing lower-page wording assertions stay.
- **Verification:** while editing `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`; final `mvn -pl modules/ndopify-partner-central -am verify` (ktlint + all tests including page-script tests + JaCoCo gate; no MySQL or server needed).

## Review Focus

1. **A top back link is missed or over-shortened.** Every top back link in AC1–AC5 must carry its exact new label and keep its destination, while every lower-page button (offer « Retour », form « Annuler », section « Retour à l'annonce » / « Annuler », photos « Terminé » / « Retour à l'annonce ») and alert link (« Retour à l'espace agent », « Retour au suivi des correspondances », « Revenir au mandat », « Supprimez-en un ») keeps its old wording (AC6). Pin: the `AC1`–`AC6` template tests and the kept lower-link assertions.
2. **A dynamic label drifts from its template fallback.** The listing page's four labels (match → « ← Suivi des correspondances », valid back → « ← Agent », read-only without match/back → « ← Accueil », own listing → « ← Mandat »), the two `ListingView`/`ListingViews` defaults, and the agent profile's two constants (`← Accueil`, `← Annonce`) must match the approved prototype; a missed default shows the old « ← Retour au mandat » on one lens. Pin: Task 2 `ListingControllerTest`, `ListingViewsTest`, `ListingTemplateTest`, `AgentProfileControllerTest`, `AgentProfileTemplateTest`.
3. **The offer's unknown/denied view gains a top link.** In production `offer/show.html` renders its top back link only when `offer != null`; an unknown or denied offer keeps no top back link and its alert link « Retour à l'espace agent » unchanged — the prototype's repointed top link there is prototype-only. Pin: the `AC6` offer test and the existing unknown-offer test.
4. **The toolbar change leaks to other pages or wraps at 320 px.** `.page-toolbar` becomes `flex-wrap: nowrap` with the `--space-3` bottom margin moved from `.page-toolbar .back-link` to the toolbar, and both controls `white-space: nowrap`; `.back-link` outside `.page-toolbar` keeps its own `margin-bottom: var(--space-3)`, and `.btn--compact` is unchanged. Pin: Task 3 `BundledAssetsTest` and `MandateTemplateTest` plus the manual 320 px browser check (QA AC7).
5. **A label's exact characters change.** The visible labels include the leading « ← » and the French apostrophes exactly as in the prototype; Telegram gains « ← Accueil » with the arrow. Pin: exact-text `assertEquals` in the template and controller tests.

---

### Task 1: Shorten the static top back links in the templates (AC1, AC2, AC3 sections/photos, AC5, AC6)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/visit.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/telegram.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/form.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/listing.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/listing/section.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/listing/photos.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/agent.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/contract.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/co-brokerage.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/document.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/document-new.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/edit.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/visit.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/telegram/TelegramTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingSectionTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingPhotoTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateEditTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitTemplateTest.kt`

**Interfaces:**
- Consumes: the existing template blocks and data hooks: `.back-link a` (and `[data-back-link]` on offer pages), `.connect-back a` (Telegram), `.agent-back a` (agent profile); the `section` model attribute on `listing/section.html` and `listing/photos.html`; `listing` / `listing.backLabel` on `listing.html`; `backLabel` on `agent.html`.
- Produces: the static top back-link wording of AC1, AC2, AC5 and the section/photos branch of AC3; the unchanged lower-page wording AC6.

- [ ] **Step 1: Write the failing tests for the static labels**

Add to `MandateTemplateTest` (next to `pending approval`):

```kotlin
@Test
fun `AC1 - the mandate page's top back link reads Accueil`() {
    val page = render(get("/mandates/201"))
    val back = page.selectFirst(".back-link a")!!
    assertEquals("/#mandates-title", back.attr("href"))
    assertEquals("← Accueil", back.text())
}
```

Add to `VisitTemplateTest`:

```kotlin
@Test
fun `AC1 - the visit page's top back link reads Accueil`() {
    val page = render(requested())
    val back = page.selectFirst(".back-link a")!!
    assertEquals("/#visits-title", back.attr("href"))
    assertEquals("← Accueil", back.text())
}
```

Add to `TelegramTemplateTest`:

```kotlin
@Test
fun `AC1 - the Telegram page's top back link reads Accueil with the arrow`() {
    val page = render(get("/telegram"))
    val back = page.selectFirst(".connect-back a")!!
    assertEquals("/", back.attr("href"))
    assertEquals("← Accueil", back.text())
}
```

Add to `OfferTemplateTest`:

```kotlin
@Test
fun `AC2 - the offer page's top back link reads Mandat`() {
    val page = render(get("/offers/8002"))
    val back = page.selectFirst("[data-back-link]")!!
    assertEquals("/mandates/204#matches-title", back.attr("href"))
    assertEquals("← Mandat", back.text())
}

@Test
fun `AC6 - the offer page's lower Retour buttons keep their wording`() {
    assertEquals(
        "Retour",
        render(get("/offers/8002").param("delete", "1")).selectFirst(".form__actions a.btn--outline")?.text(),
    )
    assertEquals(
        "Retour",
        render(get("/offers/8002").param("send", "1")).selectFirst(".form__actions a.btn--outline")?.text(),
    )
}
```

In `OfferFormTemplateTest`, rename `the form returns to the search's Suivi des correspondances` to `AC2 - the offer form's top back link reads Suivi des correspondances` and change its label assertion:

```kotlin
val back = page.selectFirst("[data-back-link]")!!
assertEquals("← Suivi des correspondances", back.text())
assertEquals("/mandates/204#matches-title", back.attr("href"))
```

In the same class, rename `a match not accepted is the locked view, returning to the Suivi des correspondances` to `AC6 - a match not accepted is the locked view and keeps its Retour button` (body unchanged: its button still reads `Retour au suivi des correspondances`).

Add to `ReceivedOfferTemplateTest`:

```kotlin
@Test
fun `AC2 - the received offer page's top back link reads Offres reçues`() {
    val page = render(get("/mandates/203/offers-received/8002"))
    val back = page.selectFirst("[data-back-link]")!!
    assertEquals("/mandates/203#offers-title", back.attr("href"))
    assertEquals("← Offres reçues", back.text())
}

@Test
fun `AC6 - the received offer's alert link keeps Retour à l'espace agent`() {
    val page = render(get("/mandates/203/offers-received/999"))
    assertEquals("Retour à l'espace agent", page.selectFirst("[data-received-unknown] a")?.text())
}
```

In `ListingSectionTemplateTest`: change the location test's assertion `assertEquals("← Retour à l'annonce", …)` to `assertEquals("← Annonce", …)`; in `locked()` add `assertEquals("← Accueil", page.selectFirst(".back-link a")?.text())`; write a new test:

```kotlin
@Test
fun `AC3 - a listing section's top back link reads Annonce, or Accueil without a listing`() {
    assertEquals("← Annonce", render("location").selectFirst(".back-link a")?.text())
    doReturn(LISTING.copy(agentId = 999)).whenever(listingClient).get(501)
    val locked = render(get("/listings/501/gps"))
    assertEquals("/#mandates-title", locked.selectFirst(".back-link a")?.attr("href"))
    assertEquals("← Accueil", locked.selectFirst(".back-link a")?.text())
}
```

Keep the existing lower-button assertion `Retour à l'annonce` on the read-only section (AC6).

In `ListingPhotoTemplateTest`: in `draft()` add `assertEquals("← Annonce", page.selectFirst(".back-link a")?.text())`; in `locked()` add `assertEquals("← Accueil", page.selectFirst(".back-link a")?.text())`; keep the existing `Terminé` and `Retour à l'annonce` assertions (AC6).

Add one `AC5 - …` test in each mandate sub-page template test class:

```kotlin
// MandateContractTemplateTest
@Test
fun `AC5 - the contract page's top back link reads Mandat`() {
    val page = render("/mandates/201/contract")
    val back = page.selectFirst(".back-link a")!!
    assertEquals("/mandates/201", back.attr("href"))
    assertEquals("← Mandat", back.text())
}

// MandateCoBrokerageTemplateTest
@Test
fun `AC5 - the co-brokerage page's top back link reads Mandat`() {
    val page = render(get("/mandates/201/co-brokerage"))
    val back = page.selectFirst(".back-link a")!!
    assertEquals("/mandates/201", back.attr("href"))
    assertEquals("← Mandat", back.text())
}

// MandateDocumentTemplateTest
@Test
fun `AC5 - the document pages' top back link reads Mandat`() {
    val detail = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))
    assertEquals("/mandates/301#documents-title", detail.selectFirst(".back-link a")?.attr("href"))
    assertEquals("← Mandat", detail.selectFirst(".back-link a")?.text())

    val add = render(get("/mandates/$MANDATE_ID/documents/new"))
    assertEquals("/mandates/301#documents-title", add.selectFirst(".back-link a")?.attr("href"))
    assertEquals("← Mandat", add.selectFirst(".back-link a")?.text())
}

// MandateEditTemplateTest
@Test
fun `AC5 - the edit page's top back link reads Mandat`() {
    val page = render(MANDATE.copy(version = 3))
    val back = page.selectFirst(".back-link a")!!
    assertEquals("/mandates/201", back.attr("href"))
    assertEquals("← Mandat", back.text())
}

// MandateVisitTemplateTest
@Test
fun `AC5 - the plan-visit page's top back link reads Mandat`() {
    val page = render(get("/mandates/201/visits"))
    val back = page.selectFirst(".back-link a")!!
    assertEquals("/mandates/201", back.attr("href"))
    assertEquals("← Mandat", back.text())
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateTemplateTest,VisitTemplateTest,TelegramTemplateTest,OfferTemplateTest,OfferFormTemplateTest,ReceivedOfferTemplateTest,ListingSectionTemplateTest,ListingPhotoTemplateTest,MandateContractTemplateTest,MandateCoBrokerageTemplateTest,MandateDocumentTemplateTest,MandateEditTemplateTest,MandateVisitTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`

Expected: the new `AC1`, `AC2`, `AC3` (section/photos) and `AC5` tests FAIL on the old labels; the `AC6` tests and the kept lower-link assertions PASS (they pin unchanged behaviour).

- [ ] **Step 3: Change the static top back-link labels in the templates**

Replace the exact top back-link wording in each template (leave every other link alone):

- `mandate.html`: `<p class="back-link"><a th:href="@{/#mandates-title}">← Retour à l'espace agent</a></p>` → `…>← Accueil</a></p>`
- `visit.html`: `<p class="back-link"><a th:href="@{/#visits-title}">← Retour à l'espace agent</a></p>` → `…>← Accueil</a></p>`
- `telegram.html`: `<p class="connect-back"><a th:href="@{/}">Retour à l'espace agent</a></p>` → `…>← Accueil</a></p>`
- `offer/show.html`: `<a th:href="${back}" data-back-link>← Retour au mandat</a>` → `…>← Mandat</a>` (keep `th:if="${offer != null}"` and the alert links below unchanged)
- `offer/form.html`: `<a th:href="${back}" data-back-link>← Retour au suivi des correspondances</a>` → `…>← Suivi des correspondances</a>`
- `offer/received.html`: `<a th:href="${back}" data-back-link>← Retour aux offres reçues</a>` → `…>← Offres reçues</a>`
- `listing.html`: the anchor's fallback `th:text="${listing} ? ${listing.backLabel} : '← Retour à l\'espace agent'"` → `th:text="${listing} ? ${listing.backLabel} : '← Accueil'"` and its static content `← Retour au mandat` → `← Mandat`
- `listing/section.html` and `listing/photos.html`: `th:text="${section} ? '← Retour à l\'annonce' : '← Retour à l\'espace agent'">← Retour à l'annonce</a>` → `th:text="${section} ? '← Annonce' : '← Accueil'">← Annonce</a>`
- `agent.html`: the top anchor's fallback text `← Retour à l'espace agent` → `← Accueil`
- `mandate/contract.html`, `mandate/co-brokerage.html`, `mandate/document.html`, `mandate/edit.html`, `mandate/visit.html`: `← Retour au mandat` → `← Mandat` on the top back link only
- `mandate/document-new.html`: the top back link's wrapped `← Retour\n                au mandat` → `← Mandat`
- `mandate/contract.html`: the template comment quoting `the "← Retour au mandat" link above` → `the "← Mandat" link above`; grep the templates for other comments quoting the old top-back wording and update only those.

Do not touch the lower-page buttons, the alert links (`Retour à l'espace agent`, `Retour au suivi des correspondances`, `Revenir au mandat`, `Supprimez-en un`), the static `Retour`/`Retour à l'annonce`/`Annuler`/`Terminé` button labels, or the `th:if="${offer != null}"` guard on the offer top link.

- [ ] **Step 4: Run the tests to verify they pass**

Run the command of Step 2. Expected: all PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/resources/templates/visit.html \
  modules/ndopify-partner-central/src/main/resources/templates/telegram.html \
  modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
  modules/ndopify-partner-central/src/main/resources/templates/offer/form.html \
  modules/ndopify-partner-central/src/main/resources/templates/offer/received.html \
  modules/ndopify-partner-central/src/main/resources/templates/listing.html \
  modules/ndopify-partner-central/src/main/resources/templates/listing/section.html \
  modules/ndopify-partner-central/src/main/resources/templates/listing/photos.html \
  modules/ndopify-partner-central/src/main/resources/templates/agent.html \
  modules/ndopify-partner-central/src/main/resources/templates/mandate/contract.html \
  modules/ndopify-partner-central/src/main/resources/templates/mandate/co-brokerage.html \
  modules/ndopify-partner-central/src/main/resources/templates/mandate/document.html \
  modules/ndopify-partner-central/src/main/resources/templates/mandate/document-new.html \
  modules/ndopify-partner-central/src/main/resources/templates/mandate/edit.html \
  modules/ndopify-partner-central/src/main/resources/templates/mandate/visit.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/telegram/TelegramTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferFormTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingSectionTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingPhotoTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateContractTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCoBrokerageTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateEditTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateVisitTemplateTest.kt
git commit -m "feat(npc): shorten the static top back links" -m "Refs #754"
```

---

### Task 2: Shorten the dynamic listing and agent-profile back labels (AC3, AC4, AC6)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt`

**Interfaces:**
- Consumes: the `back` request parameter of `AgentProfileController.show` (`AgentProfileRules.back`), `ListingController.show` (`match`, `back`, `readOnly`), `ListingViews.of(..., backLabel = "← Retour au mandat")` and `ListingView.backLabel` default; the templates already read `backLabel` / `listing.backLabel`.
- Produces: `AgentProfileController.BACK = "← Accueil"`, `BACK_TO_LISTING = "← Annonce"`; `ListingController.backLabel` branches `"← Suivi des correspondances"`, `"← Agent"`, `"← Accueil"`, `"← Mandat"`; `ListingViews.of` and `ListingView` default `backLabel = "← Mandat"`.

- [ ] **Step 1: Update the tests to the new labels and add the `AC3` / `AC4` / `AC6` tests**

In `AgentProfileControllerTest`:

```kotlin
@Test
fun `AC4 - the agent profile's top back link reads Accueil without a back path and Annonce with one`() {
    assertEquals("← Accueil", model(mvc.perform(get("/agent?id=30")).andReturn())["backLabel"])
    assertEquals("← Annonce", model(mvc.perform(get("/agent?id=30").param("back", "/listings/501")).andReturn())["backLabel"])
}
```

Update `unsafe back is ignored` to expect `"← Accueil"`, and `valid back is kept` to expect `"← Annonce"`.

In `AgentProfileTemplateTest`: update `profile - the page's chrome` to expect `"← Accueil"` on `.agent-back a`; update `missing with a back - the panel returns to the Espace agent` to expect `"← Annonce"` on `.agent-back a` and `"Retour à l'espace agent"` on `.alert a` (the alert stays, AC6); add:

```kotlin
@Test
fun `AC4 - the agent profile's top back link reads Accueil without a back path and Annonce with one`() {
    assertEquals("← Accueil", render().selectFirst(".agent-back a")?.text())
    doReturn(ProfileFixtures.AGENT).whenever(agentClient).get(30)
    val page = Jsoup.parse(
        mvc.perform(get("/agent?id=30&back=/listings/501")).andReturn().response.contentAsString,
    )
    assertEquals("← Annonce", page.selectFirst(".agent-back a")?.text())
}
```

In `ListingControllerTest`: rename and update the five dynamic-label tests:

```kotlin
// `show - another agent's published listing is read-only without a match`
//   -> `AC3 - another agent's published listing without a match reads Accueil`
assertEquals("← Accueil", view.backLabel)

// `show - a valid back returns there with a generic label`
//   -> `AC3 - a valid back returns there with the Agent label`
assertEquals("← Agent", view.backLabel)

// `show - an own listing keeps its mandate whatever the hints`
//   -> `AC3 - an own listing reads Mandat whatever the hints`
assertEquals("← Mandat", view.backLabel)

// `show - an off-origin back is ignored` -> `AC3 - an off-origin back falls back to Accueil`
assertEquals("← Accueil", view.backLabel)

// `show - a valid match wins over back` -> `AC3 - a valid match reads Suivi des correspondances`
assertEquals("← Suivi des correspondances", view.backLabel)
```

In `ListingTemplateTest`: update `draft()` to `assertEquals("← Mandat", …)`; update the match test (`co-broker - no owner-only block, agent card instead`) to `assertEquals("← Suivi des correspondances", …)`; update `another agent's published listing - read-only, back to the Espace agent` to `assertEquals("← Accueil", …)`; update `opened from the agent profile - back to the profile` to `assertEquals("← Agent", …)`; in `locked()` and `unavailable()` add `assertEquals("← Accueil", page.selectFirst(".back-link a")?.text())`. Rename the match test to `AC3 - a listing opened from a match reads Suivi des correspondances`, the read-only test to `AC3 - another agent's listing without a match or back reads Accueil`, and the profile test to `AC3 - a listing opened from an agent profile reads Agent`.

In `ListingViewsTest`: update the custom `backLabel = "← Retour au suivi des correspondances"` at the `published co-broker` test to the new value (and its expected assertion) or keep the custom label test but assert the default:

```kotlin
@Test
fun `AC3 - the listing view defaults to the Mandat back label`() {
    assertEquals("← Mandat", ListingViews.of(COMPLETE, IMAGES, locations, formatter).backLabel)
}
```

Update the existing `published co-broker` test's custom `backLabel` and expected text to `"← Suivi des correspondances"`.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='AgentProfileControllerTest,AgentProfileTemplateTest,ListingControllerTest,ListingTemplateTest,ListingViewsTest' -Dsurefire.failIfNoSpecifiedTests=false`

Expected: FAIL on the updated/new label assertions (old constants and defaults still render « ← Retour … »).

- [ ] **Step 3: Change the dynamic labels**

In `AgentProfileController.kt`:

```kotlin
private const val BACK = "← Accueil"
private const val BACK_TO_LISTING = "← Annonce"
```

In `ListingController.kt` (`view = ListingViews.of(...)`, `backLabel = when { ... }`):

```kotlin
backLabel = when {
    match != null -> "← Suivi des correspondances"
    backPath != null -> "← Agent"
    readOnly -> "← Accueil"
    else -> "← Mandat"
},
```

In `ListingViews.kt`: change both `backLabel: String = "← Retour au mandat"` defaults (the `of` parameter and the `ListingView` construction in `ListingViews.of`) to `"← Mandat"`. In `ListingView.kt`: change `val backLabel: String = "← Retour au mandat"` to `"← Mandat"`. Update any KDoc that still names the old generic label (the `ListingView.kt` `backLabel` / `ListingController` KDocs) to the new wording.

- [ ] **Step 4: Run the tests to verify they pass**

Run the command of Step 2. Expected: all PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileController.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingController.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/agent/AgentProfileTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt
git commit -m "feat(npc): shorten the dynamic listing and agent back labels" -m "Refs #754"
```

---

### Task 3: Port the approved inline mandate toolbar CSS (AC7)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css` (the `.page-toolbar` block around line 1420)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: the mandate page's `.page-toolbar` markup (`<p class="back-link">` + `<a class="btn btn--secondary btn--compact" … data-edit-link>Modifier le mandat</a>`), the existing `.back-link`, `.btn--compact`, `--space-2`, `--space-3` tokens.
- Produces: the approved `.page-toolbar` rules: `flex-wrap: nowrap; align-items: center; justify-content: space-between; gap: var(--space-2) var(--space-3); margin-bottom: var(--space-3)`, `.page-toolbar .back-link { margin-bottom: 0 }`, `.page-toolbar .back-link a { white-space: nowrap }`, `.page-toolbar .btn { white-space: nowrap }`.

- [ ] **Step 1: Write the failing bundle and template tests**

Add to `BundledAssetsTest`:

```kotlin
@Test
fun `AC7 - the mandate toolbar keeps its two controls inline and vertically aligned`() {
    val css = resource("public/assets/dist/app.min.css")
    val toolbar = Regex("(?<![\\w.-])\\.page-toolbar\\{([^}]*)\\}").find(css)?.groupValues?.get(1).orEmpty()
    assertTrue(toolbar.contains("flex-wrap:nowrap"), "the toolbar never wraps its two controls")
    assertTrue(toolbar.contains("align-items:center"), "the controls share one vertical centre")
    assertTrue(
        toolbar.contains("justify-content:space-between") &&
            toolbar.contains("gap:var(--space-2) var(--space-3)") &&
            toolbar.contains("margin-bottom:var(--space-3)"),
        "the back link's bottom margin moves to the toolbar",
    )
    assertTrue(Regex("\\.page-toolbar \\.back-link\\{margin-bottom:0\\}").containsMatchIn(css))
    assertTrue(Regex("\\.page-toolbar \\.back-link a\\{white-space:nowrap\\}").containsMatchIn(css))
    assertTrue(Regex("\\.page-toolbar \\.btn\\{white-space:nowrap\\}").containsMatchIn(css))
    assertFalse(css.contains(".page-toolbar .back-link, .btn"), "no unscoped rule")
    assertTrue(Regex("(?<![\\w.-])\\.back-link\\{margin-bottom:var\\(--space-3\\)\\}").containsMatchIn(css), "other pages keep the back link's own margin")
}
```

Add to `MandateTemplateTest`:

```kotlin
@Test
fun `AC7 - the mandate toolbar carries the back link and the compact edit action`() {
    val page = render(get("/mandates/201"))
    val toolbar = page.selectFirst(".page-toolbar")!!
    val back = toolbar.selectFirst(".back-link a")!!
    assertEquals("← Accueil", back.text())
    assertEquals("/#mandates-title", back.attr("href"))
    val edit = toolbar.selectFirst("a[data-edit-link]")!!
    assertEquals("Modifier le mandat", edit.text())
    assertEquals("btn btn--secondary btn--compact", edit.className())
    assertTrue(toolbar.select(".back-link a, a[data-edit-link]").size == 2)
}
```

Adjust only the whitespace/quoting in the regexes to what esbuild actually emits (inspect `target/classes/public/assets/dist/app.min.css` after a build); keep every asserted fact.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='BundledAssetsTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`

Expected: `AC7 - the mandate toolbar keeps its two controls inline and vertically aligned` FAILS on `flex-wrap:nowrap` / the toolbar rules (the shipped `.page-toolbar` still wraps and has no bottom margin); the template test passes (the markup hooks exist) and pins them.

- [ ] **Step 3: Port the approved `.page-toolbar` block into `home.css`**

Replace the production `.page-toolbar` block in `modules/ndopify-partner-central/src/main/assets/css/home.css` with the approved prototype's block verbatim:

```css
/* The page's top line: the way back and the mandate-level action (Modifier le mandat), apart from the title.
   #754: "← Accueil" and "Modifier le mandat" stay on one line from 320 px up and share the same vertical
   centre: the back link's own bottom margin moves to the toolbar so both items are the same 44 px tall. */
.page-toolbar {
    display: flex;
    flex-wrap: nowrap;
    align-items: center;
    justify-content: space-between;
    gap: var(--space-2) var(--space-3);
    margin-bottom: var(--space-3);
}

.page-toolbar .back-link {
    margin-bottom: 0;
}

.page-toolbar .back-link a {
    white-space: nowrap;
}

.page-toolbar .btn {
    white-space: nowrap;
}
```

Nothing else in `home.css` changes: `.back-link` keeps its own `margin-bottom: var(--space-3)` for the other pages, and `.btn--compact` is untouched.

- [ ] **Step 4: Run the tests to verify they pass**

Run the command of Step 2. Expected: all PASS.

- [ ] **Step 5: Full verification and commit**

Run: `mvn -pl modules/ndopify-partner-central -am verify`
Expected: BUILD SUCCESS (ktlint, all tests including `page-scripts.test.mjs`, JaCoCo gate).

```bash
git add modules/ndopify-partner-central/src/main/assets/css/home.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): keep the mandate toolbar inline on mobile" -m "Refs #754"
```

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so the browser check is `manual` with the reason no
runner checks it; AC1–AC6 are pinned by the module's template, controller, view and bundle tests. Run the manual check
on TEST after the deployment, with the approved prototype open for comparison at 320 px.

```yaml
- ac: AC1
  type: covered
  title: The mandate, visit and Telegram top back links read « ← Accueil »
  note: MandateTemplateTest, VisitTemplateTest and TelegramTemplateTest render the real templates through their controllers and assert the exact text and destination; the deployed environment cannot change the rendered HTML.

- ac: AC2
  type: covered
  title: The offer pages' top back links read « ← Mandat », « ← Suivi des correspondances » and « ← Offres reçues »
  note: OfferTemplateTest, OfferFormTemplateTest and ReceivedOfferTemplateTest render the offer, form and received pages and assert the exact label and destination; the rendered wording is template logic one module decides.

- ac: AC3
  type: covered
  title: The listing page, its sections and its photos show their context's short back label
  note: ListingControllerTest, ListingTemplateTest, ListingViewsTest, ListingSectionTemplateTest and ListingPhotoTemplateTest assert the own, read-only, match, back and fallback labels and destinations through the controller and real templates; TEST data cannot change them.

- ac: AC4
  type: covered
  title: The agent profile's top back link reads « ← Accueil » without a back path and « ← Annonce » with one
  note: AgentProfileControllerTest and AgentProfileTemplateTest render the profile through its controller with and without a back path and assert the exact labels; the label is decided in one controller constant.

- ac: AC5
  type: covered
  title: The mandate sub-pages' top back links read « ← Mandat »
  note: The five mandate sub-page template tests render the contract, co-brokerage, document, add-document, edit and plan-visit pages and assert the exact label and destination; the template wording is the same on TEST.

- ac: AC6
  type: covered
  title: Lower-page buttons and alert links keep their existing wording
  note: The kept assertions in the offer, offer-form, received-offer, listing section/photos and agent-profile template tests pin « Retour », « Retour à l'annonce », « Retour au suivi des correspondances », « Retour à l'espace agent », « Annuler » and « Terminé »; the deployed environment cannot change that markup.

- ac: AC7
  type: manual
  title: On a mobile width the mandate toolbar keeps « ← Accueil » and « Modifier le mandat » on one line and vertically aligned
  expect:
    - At 320 px, 360 px and 390 px (and at 768 px and 1440 px), on a mandate in Assigné or En approbation, the « ← Accueil » back link and the « Modifier le mandat » button sit on the same line and share the same vertical centre, with no horizontal scroll (`document.documentElement.scrollWidth` equals the viewport width).
    - At 320 px, « ← Accueil » + gap + « Modifier le mandat » fit inside the 288 px content width in the real Montserrat 600 typography with the compact button, and neither label wraps.
    - On a mandate where « Modifier le mandat » is not offered (e.g. Actif or the locked view), the toolbar shows « ← Accueil » alone and the lower buttons/alert links keep their wording.
    - Every other page (visit, Telegram, offer, listing, section, photos, agent profile, mandate sub-pages) shows its shortened top back link and its lower-page links unchanged.
  note: no runner on — the profile configures no qa.ui; real typography, wrapping and pixel alignment at 320 px are observable only in a browser.
  prototype: docs/prototype/partner-central/v2/mandate.html
```
