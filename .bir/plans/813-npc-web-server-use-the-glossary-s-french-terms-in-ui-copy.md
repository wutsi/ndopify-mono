# Use the glossary's French terms in the UI copy — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #813 · **Epic:** none · **Blocked by:** none
**Base:** 78d5a20c993e629300d7a73c97ff35bdeba135f5
**Builds on:** none

**Goal:** Partner Central, the public site and the server's e-mails use the glossary's French terms everywhere: the Customer behind a Listing mandate is *Propriétaire* (rental or sale), a rental's buyer is *Locataire* and a sale's buyer *Acheteur*, a rental's property is *Bien*, the Agent dismisses a match with *Rejeter* and the buyer rejects a Proposal with *Refuser*, and the current standing prototypes (`docs/prototype/partner-central/v2/`, `docs/prototype/web/v2/`) carry the same approved copy — no screen, layout, state, route or data changes.

**Architecture:** Copy-only changes in three modules: Partner Central's party-word rules (`MandateRules`, `MandateLabels`) and view/template literals, the public site's view builders/templates and the listing page's canned replies in `listing.js`, and the server's welcome template and match-interest mailet; the current standing prototype pages and page scripts (`docs/prototype/partner-central/v2/`, `docs/prototype/web/v2/`) are mirrored to the same copy so the baseline does not drift. Existing templates and view builders keep their structure; sale/rental branches that become identical are collapsed, and branches that still differ stay separate; the prototypes keep their markup structure and state switches. No DTO, endpoint, migration, CSS, new component, new screen or new prototype.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Thymeleaf 3, MJML/Mustache, JavaScript (esbuild bundle), JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, Maven.

**Spec:** [story #813](https://github.com/wutsi/ndopify-mono/issues/813) — its enriched body, acceptance criteria AC1–AC4 and its *Approved French copy* table (approved 2026-12-20) are the design artifact.

**Approved copy (approved 2026-12-20; prototype baseline synced at revision 2026-12-20):** copy-only, no new screen, layout or state; the story's *Approved French copy* table is the approval record, and the current standing prototypes `docs/prototype/partner-central/v2/` and `docs/prototype/web/v2/` are updated to the same approved copy in the same PR (Tasks 1–4, *Standing prototype copy sync* in the File Structure).

## File Structure

- **Partner Central party words and pages**
  - `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateRules.kt` — listing `PartyWords` and rental-search `PartyWords` words; sale-search words unchanged; constant names unchanged.
  - `.../ui/mandate/MandateLabels.kt` — `party()` returns `Propriétaire` for every Listing mandate; sale Search `Acheteur`, rental Search `Locataire`; KDoc updated.
  - `.../ui/offer/OfferViews.kt` — owner and owner's-agent party rows `Propriétaire` / `Agent du propriétaire` for both kinds.
  - `.../ui/document/MandateDocumentViews.kt` — four hints (rental/sale listing, rental/sale search) and the `words.of` intro.
  - `.../ui/mandate/MandateOwnershipViews.kt` — overridden intro rewritten without repeating the owner noun; `owner` local removed.
  - `.../ui/mandate/MandateController.kt` — dismissed flash `rejetée`.
  - `modules/ndopify-partner-central/src/main/resources/templates/`: `login.html`, `find-property.html`, `offer-property.html`, `offer/received.html`, `listing/section.html`, `mandate.html`, `fragments/mandate-documents.html`, `fragments/mandate-ownership.html`.
  - **Standing prototype copy sync** (`docs/prototype/partner-central/v2/`): `assets/js/partner-central.js` (party words, titles/roles, outcomes, offer parties, received-offer owner word, send label), `assets/js/find-property.js`, `assets/js/mandate-documents.js`, `assets/js/mandate-ownership.js`, `login.html`, `find-property.html`, `offer-property.html`, `listing/conditions.html`, `mandate.html` (static fallbacks, documents note, ownership intro), `mandate/edit.html` (static fallback), `mandate/document.html`, `mandate/document-new.html`, `index.html`, `mandate/close.html`, `kyc/index.html`.
- **Public site**
  - `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/`: `confirmmandate/ConfirmMandatePages.kt`, `listing/ListingPages.kt`, `match/MatchPages.kt`, `match/MatchPage.kt` (KDoc), `visit/VisitPage.kt` (KDoc).
  - `modules/ndopify-web/src/main/resources/templates/`: `acheter.html`, `louer.html`, `listing.html`, `fragments/listing-body.html`, `match.html`, `visit.html`, `error/404.html`, `confirm-mandate.html`.
  - `modules/ndopify-web/src/main/assets/js/listing.js` — the two canned question-drawer replies.
  - `docs/references/design/components.md` — Signature block example.
  - **Standing prototype copy sync** (`docs/prototype/web/v2/`): `acheter.html`, `louer.html`, `annonce.html`, `proposition.html`, `visite.html`, `confirm-mandate.html`, `assets/js/proposition.js`.
- **Server**
  - `modules/ndopify-server/src/main/resources/mail/agent/welcome.mjml` — one sentence.
  - `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestMailet.kt` — `asset` for a rental matches the sale wording.
- **Tests**
  - Partner Central: `MandateRulesTest`, `MandateLabelsTest`, `MandateViewsTest`, `MandateCardsTest`, `AssignmentViewsTest`, `HomeTemplateTest`, `MandateTemplateTest`, `MandateControllerTest`, `MandateOutcomesTest`, `MandateOwnershipViewsTest`, `MandateDocumentViewsTest`, `MandateEditTemplateTest`, `OfferViewsTest`, `ReceivedOfferViewsTest`, `ReceivedOfferTemplateTest`, `ListingSectionTemplateTest`, `LoginTemplateTest`, `page-scripts.test.mjs` (test title/comment only).
  - Web: `BuyerTemplateTest`, `LouerTemplateTest`, `ListingTemplateTest`, `ListingPagesTest`, `ConfirmMandatePagesTest`, `ConfirmMandateTemplateTest`, `Error404TemplateTest`, `BundledAssetsTest`, `MatchPagesTest`, `MatchControllerTest`, `MatchTemplateTest`, `VisitTemplateTest`.
  - Server: `WelcomeTemplateTest`, `MatchInterestMailetTest`, `MatchInterestTemplateTest`.
- **Untouched:** DTOs, endpoints, migrations, CSS, scripts' behaviour, contracts (`mandate/contract/*.mjml`), `GLOSSARY.md`, `PRODUCT.md`, e-signature, demo, the PRD-001 prototype on the `bir` branch, `docs/prototype/esignature/`, `docs/prototype/server/`, the historical prototype copies (`docs/prototype/partner-central/` root, `docs/prototype/web/mvp/`, `docs/prototype/web/v1/`), prototype README history, fixture values (`party: "bailleur"`) and sample user content.

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | Task 1 `AC1 - a listing mandate's party words name the proprietaire for a rental and a sale` (`MandateRulesTest`) and `AC1 - a sale listing's page names the proprietaire` (`MandateTemplateTest`), plus the updated listing/offer/document/login tests; Task 3 `AC1 - the buyer page names the proprietaire` (`BuyerTemplateTest`); Task 5 `AC1 - the welcome e-mail names locataires, acheteurs et proprietaires` (`WelcomeTemplateTest`) |
| AC2 | Task 1 `AC2 - a rental search's party words name the locataire and a sale's the acheteur` (`MandateRulesTest`) and `AC2 - a rental search's mandate page names the locataire` (`MandateTemplateTest`), plus the updated `MandateDocumentViewsTest`, `MandateOutcomesTest`, `MandateControllerTest`, `MandateEditTemplateTest` |
| AC3 | Task 3 `AC3 - the buyer and renter pages name le bien` (`BuyerTemplateTest`, `LouerTemplateTest`), `AC3 - a rental listing page speaks of a bien` (`ListingTemplateTest`), `AC3 - the 404 page speaks of a bien` (`Error404TemplateTest`), `AC3 - the public listing's assistant replies speak of a bien` (`BundledAssetsTest`), updated `ListingPagesTest`/`ConfirmMandate*Test`; Task 4 `AC3 - a rental proposal page speaks of a bien` (`MatchTemplateTest`), `AC3 - a rental visit page speaks of a bien` (`VisitTemplateTest`); Task 5 `AC3 - the match-interest e-mail calls a rental's property un bien and several biens` (`MatchInterestMailetTest`) |
| AC4 | Task 2 `AC4 - the agent's dismiss action reads Rejeter` (`MandateTemplateTest`) and the updated `MandateControllerTest` dismissed flash; Task 4 `AC4 - the buyer's rejection reads Refuser` (`MatchTemplateTest`) and the updated `MatchPagesTest` rejected flash |

The standing prototypes are static design records, not served by any module, so no unit test pins them; Tasks 1–4 verify their copy with the prototype sweeps, and Review Focus 7 checks the diff against the approved copy.

## Global Constraints

- **Scope (YAGNI-1, YAGNI-2, BIND-1):** the three modules' user-visible copy listed in the story's *Approved French copy* only, together with the same copy in the current standing prototypes `docs/prototype/partner-central/v2/` and `docs/prototype/web/v2/`; no DTO, endpoint, migration, error code, enum, route, CSS rule, layout, state or JavaScript behaviour changes. `GLOSSARY.md`, `PRODUCT.md`, the contracts' legal text, e-signature, the demo mock, the PRD-001 prototype on the `bir` branch, `docs/prototype/esignature/`, `docs/prototype/server/`, the historical prototype copies (`docs/prototype/partner-central/` root, `docs/prototype/web/mvp/`, `docs/prototype/web/v1/`), prototype README history, fixture values and sample user content are untouched.
- **Standing prototype baseline (DS-5, DOC-3):** fold the approved copy back into the current standing prototypes `docs/prototype/partner-central/v2/` and `docs/prototype/web/v2/` so their pages and page scripts show the approved French copy. Copy only: keep the prototype markup structure, variant hooks and script behaviour; never touch the historical prototype copies, fixture values (`party: "bailleur"`), sample user content or README history.
- **One wording per meaning (DRY-1, KISS-1):** the party words live in `MandateRules`' `PartyWords` and `MandateLabels.party()` only; templates read them where they already do. Where a sale/rental branch becomes identical, collapse it to one copy; keep the branches whose other wording still differs (a visit's `suite de votre achat` vs `suite (dossier, bail)`, the listing terms caption, `vendu ou retiré` vs `loué ou retiré`).
- **Exact copy (DS-4):** every changed string is the story's approved table, including `&nbsp;`, apostrophes and punctuation. A string not in the table keeps its current wording. Do not use a word from the glossary's *Avoid* list in the changed user-visible copy.
- **Product language and no-JavaScript baseline (WEB-1, WEB-5):** every changed page stays server-rendered and works with JavaScript disabled; all user-visible text is French; dates and amounts keep going through the module's formatter; the JS canned replies are text-only changes in `listing.js`.
- **Docs ship with the code (DOC-3):** update the KDoc/template comments directly contradicted by the change (`MandateRules.words`, `MandateLabels.party`, `MatchPages`/`MatchPage`/`VisitPage`/`ConfirmMandatePages` KDocs that say a rental keeps the old word, and `docs/references/design/components.md`'s Signature block example) in the same task. Never edit `AGENTS.md`.
- **Tests (TDD-1, TDD-2, TDD-7, TDD-8):** each criterion has a test named `AC<n> - …`; existing assertions that quote changed copy are updated in the same task; use `kotlin.test`, mockito-kotlin and the existing fixtures; assert observable rendered copy, not private internals. The static prototypes have no automated test: each task's prototype sweep is their check.
- **Verification:** while editing, `mvn -Pfast -pl modules/<module> -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false` (~20 s); before finishing, `mvn -pl modules/ndopify-partner-central -am verify`, `mvn -pl modules/ndopify-web -am verify` and `mvn -pl modules/ndopify-server -am verify` (the server's endpoint tests need the local MySQL and SMTP described in its `AGENTS.md`; the three touched tests are unit/template tests and need neither). Also sweep the two current prototype trees for user-visible avoided words (the `rg` commands in Tasks 1–4).

## Review Focus

1. **A user-visible occurrence is missed or an out-of-scope copy is swept.** After the tasks, `rg -n -i 'bailleur|vendeur|logement|écart' modules/ndopify-partner-central/src/main modules/ndopify-web/src/main modules/ndopify-server/src/main` must show only comments/KDoc, code identifiers, test fixtures that are not user copy, or the approved out-of-scope surfaces; every hit in a template, view/label string, MJML template or JS reply array is a miss. Conversely, do not change the contracts, demo fixtures, or `Acheteur` / `Agent de l'acheteur` offer-party copy outside the table. Pinned by the AC1–AC4 tests and the story's approved copy table.
2. **Collapsing a now-identical branch loses wording that still differs.** A visit's interested thank-you still says `suite (dossier, bail)` for a rental and `suite de votre achat` for a sale; the listing terms caption still says `Prix et conditions du bien` on a sale and `Conditions de location du bien` on a rental; the unavailable match still says `vendu ou retiré` on a sale and `loué ou retiré` on a rental; a sale listing's terms and a sale offer's price wording stay unchanged. Pinned by the existing sale tests and the rental AC3 tests.
3. **A dynamic party-word path is wrong.** `MandateRules.words(mandateType, listingType)` must give the rental-search words to the mandate page, edit page, match outcomes, document intro and contact block, and the listing words to both a rental and a sale listing mandate; `MandateLabels.party()` drives the cards, assignment list and mandate title. A swap shows a listing word on a search or the old word on a sale. Pinned by the four-combination AC1/AC2 tests and the existing card/mandate/home tests.
4. **A static Thymeleaf fallback or JS reply keeps the old word.** The `th:text` overrides the placeholder at runtime, but the placeholder in `mandate-documents.html`, `mandate-ownership.html`, `confirm-mandate.html`, `match.html` and the `listing.js` answers is source the next edit or test can expose; update every one in the copy table, including the lightbox/gallery `aria-label`s and the JS canned replies checked in the built bundle. Pinned by `AC3 - the public listing's assistant replies speak of a bien` and the template tests.
5. **The design system or a stale KDoc contradicts the shipped copy.** `docs/references/design/components.md`'s Signature block example still reads `*Le propriétaire* (*Le vendeur* on a sale)` until updated; the `MatchPages`, `MatchPage`, `VisitPage`, `ConfirmMandatePages`, `MandateRules` and `MandateLabels` KDocs still claim a rental keeps the old property word or a sale has its own owner word. Update each in its task (`DOC-3`). Pinned by the docs diff and the KDoc diff; no test can pin prose.
6. **The owner-intro rewrite changes meaning.** `MandateOwnershipViews`'s overridden intro becomes `Ndopify vérifie que le bien appartient bien au propriétaire.` — it must not repeat `propriétaire` twice, and the template fallback must match. Pinned by `MandateOwnershipViewsTest`.
7. **The standing prototypes drift from the approved copy.** `docs/prototype/partner-central/v2/` and `docs/prototype/web/v2/` must mirror the shipped copy in both HTML and JS-generated strings (`partyWords`, `titleOf`, contact role, `partyLabel`, `ownerWord`, `BADGES`, reject flash, static fallbacks). A naive `mandate-ownership.js` `partyOfPage()` that still reads `Vendeur`/`Bailleur` returns `""` once the contact role becomes `Propriétaire`, hiding the ownership section on listings; detect a listing from `Propriétaire` and render `le propriétaire` in the overridden sentence. The historical copies (`docs/prototype/partner-central/` root, `docs/prototype/web/mvp/`, `docs/prototype/web/v1/`), fixture values (`party: "bailleur"`, sample user comments), comments and README rows are out of scope. Pinned by each task's prototype sweep (`rg -n -i …` over the two v2 prototype trees with only allowed fixture/comment/link hits left) and the review diff.

---

### Task 1: Partner Central — owner, renter and owner-party wording (AC1, AC2)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateLabels.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOwnershipViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/login.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/find-property.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer-property.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/listing/section.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (documents note and party-word-driven contact/send copy; the dismiss block is Task 2)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-documents.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-ownership.html`
- Modify (prototype copy sync): `docs/prototype/partner-central/v2/assets/js/partner-central.js` (party words, titles/roles, outcomes, offer parties, received-offer owner word, send label)
- Modify (prototype copy sync): `docs/prototype/partner-central/v2/assets/js/find-property.js`
- Modify (prototype copy sync): `docs/prototype/partner-central/v2/assets/js/mandate-documents.js`
- Modify (prototype copy sync): `docs/prototype/partner-central/v2/assets/js/mandate-ownership.js`
- Modify (prototype copy sync): `docs/prototype/partner-central/v2/login.html`, `find-property.html`, `offer-property.html`, `listing/conditions.html`
- Modify (prototype copy sync): `docs/prototype/partner-central/v2/mandate.html` (static fallbacks, documents note, ownership intro), `mandate/edit.html`, `mandate/document.html`, `mandate/document-new.html`, `index.html`, `mandate/close.html`, `kyc/index.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateRulesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateLabelsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCardsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOutcomesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateOwnershipViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateEditTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingSectionTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/login/LoginTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/AssignmentViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`

**Interfaces:**
- Consumes: existing `MandateRules.words(mandateType, listingType): PartyWords`, `MandateLabels.party(type, listingType)`, `OfferViews.parties(...)`, the Thymeleaf model attributes already rendered.
- Produces: same signatures; `MandateRules.words()` returns the `Propriétaire` words for every `LISTING` mandate, the `Locataire` words for a rental `SEARCH` and unchanged `Acheteur` words for a sale `SEARCH`; `MandateLabels.party()` returns `Propriétaire` for every `LISTING` mandate.
- Prototype: `docs/prototype/partner-central/v2/` renders the same words and labels; no new variant, hook or script behaviour.

- [ ] **Step 1: Write the failing tests**

In `MandateRulesTest`, replace the `words` and `a sale's customer ...` expectations and add the AC tests:

```kotlin
@Test
fun `AC1 - a listing mandate's party words name the proprietaire for a rental and a sale`() {
    listOf(ListingType.RENTAL, ListingType.SALE, null).forEach { type ->
        val words = MandateRules.words(MandateType.LISTING, type)
        assertEquals("le propriétaire", words.the)
        assertEquals("Le propriétaire", words.theUpper)
        assertEquals("du propriétaire", words.of)
        assertEquals("au propriétaire", words.to)
        assertEquals("Propriétaire", words.role)
        assertEquals("son bien", words.search)
        assertEquals("Son bien", words.searchUpper)
    }
}

@Test
fun `AC2 - a rental search's party words name the locataire and a sale's the acheteur`() {
    val renter = MandateRules.words(MandateType.SEARCH, ListingType.RENTAL)
    assertEquals("le locataire", renter.the)
    assertEquals("Le locataire", renter.theUpper)
    assertEquals("du locataire", renter.of)
    assertEquals("au locataire", renter.to)
    assertEquals("Locataire", renter.role)
    assertEquals("sa recherche", renter.search)
    assertEquals("Sa recherche", renter.searchUpper)

    val buyer = MandateRules.words(MandateType.SEARCH, ListingType.SALE)
    assertEquals("Acheteur", buyer.role)
    assertEquals("l'acheteur", buyer.the)
    assertEquals("L'acheteur", buyer.theUpper)
    assertEquals("de l'acheteur", buyer.of)
    assertEquals("à l'acheteur", buyer.to)
}
```

In `MandateTemplateTest`, add:

```kotlin
@Test
fun `AC1 - a sale listing's page names the proprietaire`() {
    val page = render(APPROVED.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE))

    assertEquals("Propriétaire · Maison", page.selectFirst("[data-mandate-title]")?.text())
    assertEquals("Propriétaire", page.selectFirst("[data-contact-role]")?.text())
    assertEquals("Le propriétaire", page.selectFirst("#contact-title")?.text())
    assertFalse(page.text().contains("vendeur"))
    assertFalse(page.text().contains("bailleur"))
}

@Test
fun `AC2 - a rental search's mandate page names the locataire`() {
    val page = render(PENDING)

    assertEquals("Locataire · Maison", page.selectFirst("[data-mandate-title]")?.text())
    assertEquals("Locataire", page.selectFirst("[data-contact-role]")?.text())
    assertEquals("Le locataire", page.selectFirst("#contact-title")?.text())
    assertFalse(page.text().contains("au client"))
}
```

Update the existing expectations that quote the changed copy (the exact target strings are in the story's *Approved French copy*):
- `MandateRulesTest` `words`, `a sale's customer ...`; `MandateLabelsTest` `party` / `a sale's parties ...` (`Propriétaire`, `Propriétaire · Terrain`); `MandateViewsTest` `wording` / `a sale listing's page ...`; `MandateCardsTest` sale card title; `AssignmentViewsTest` sale title; `HomeTemplateTest` sale card title.
- `MandateTemplateTest`: rental-listing contact `Le propriétaire` / `Propriétaire`; sale-listing contact `Le propriétaire` / `Propriétaire` / `Propriétaire · Maison`; rental-search contact `Le locataire` / `Locataire`; the sale-listing documents note; the rental-search document intros (`financement du locataire`), the send button's hidden `au locataire`, and the default `approved`/`pending` tests whose `#contact-title` or `[data-contact-role]` was the old word.
- `MandateControllerTest`: `match outcome - proposed/resent without contact` (`au locataire`), `outcome - accepted` (`Le locataire`), `outcome - accepted names the mandate's party` (`Le propriétaire` for both listing kinds, `L'acheteur` for a sale search), `outcome - email conflict` and `outcome - saved while pending approval` (`du locataire` for the default rental search). Keep generic messages (`Un lien vient d'être envoyé au client.`) unchanged.
- `MandateOutcomesTest`: sent/resent (`au locataire`), email-conflict (`du locataire`, `du propriétaire`).
- `MandateEditTemplateTest`: pending-approval notice (`du locataire` for the default rental search).
- `MandateDocumentViewsTest`: sale listing hint/intro (`du propriétaire`), rental listing hint/intro (`du propriétaire`), rental search hint/intro (`du locataire`), sale search unchanged.
- `MandateOwnershipViewsTest`: all three overridden intro expectations → `Ndopify vérifie que le bien appartient bien au propriétaire.`
- `OfferViewsTest` sale parties (`Propriétaire`, `Agent du propriétaire`, `Acheteur`) and `ReceivedOfferViewsTest` sale parties (`Propriétaire`, `Acheteur`, `Agent de l'acheteur`) and `ReceivedOfferTemplateTest` ended-sale copy (all *vendeur* strings → the matching *propriétaire* strings; rename the `AC2 - an ended sale's copy says vendeur` test to `AC2 - an ended sale's copy says proprietaire`).
- `ListingSectionTemplateTest` sale terms hint (`propriétaire`) and `LoginTemplateTest` contacts hint (`propriétaires`).

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateRulesTest,MandateLabelsTest,MandateTemplateTest,MandateViewsTest,MandateCardsTest,MandateControllerTest,MandateOutcomesTest,MandateOwnershipViewsTest,MandateEditTemplateTest,MandateDocumentViewsTest,OfferViewsTest,ReceivedOfferViewsTest,ReceivedOfferTemplateTest,ListingSectionTemplateTest,LoginTemplateTest,AssignmentViewsTest,HomeTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the party words still read the old owner/renter words and the sale owner word.

- [ ] **Step 3: Implement the Partner Central copy**

- `MandateRules.kt`: change `OWNER` and `SELLER` to the same `PartyWords("le propriétaire", "Le propriétaire", "du propriétaire", "son bien", "Son bien", "au propriétaire", "Propriétaire")`; change `CLIENT` to `PartyWords("le locataire", "Le locataire", "du locataire", "sa recherche", "Sa recherche", "au locataire", "Locataire")`; leave `BUYER` unchanged. Keep the constant names; update the KDoc that describes the old words. `SELLER` may reference `OWNER` to avoid duplicating the same words.
- `MandateLabels.kt`: `party()` returns `Propriétaire` for every `MandateType.LISTING` (before the sale branch), `Acheteur` for a sale `SEARCH`, `Locataire` otherwise; update its KDoc example to `Propriétaire · Terrain`.
- `OfferViews.kt`: the owner role row is always `Propriétaire`, the owner's-agent row always `Agent du propriétaire`; the buyer row and `Agent de l'acheteur` stay as they are.
- `MandateDocumentViews.kt`: set the four hints and the intro exactly as in the story table (`RENTAL_HINT` / `SALE_HINT` use `du propriétaire`, `RENTAL_SEARCH_HINT` uses `du locataire`, `SALE_SEARCH_HINT` unchanged).
- `MandateOwnershipViews.kt`: `val intro = if (overridden) "Ndopify vérifie que le bien appartient bien au propriétaire." else null`; remove the now-unused `owner` local.
- Templates (exact strings in the story's *Approved French copy*):
  - `login.html`, `find-property.html`, `offer-property.html` (both blocks), `listing/section.html`: replace the owner words only.
  - `offer/received.html`: replace the six sale/rental owner strings; where the sale and rental paragraphs become identical (the six spots listed), keep one `<p>`/`<h2>` with no sale conditional; leave the relayed-refusal and non-readOnly branches unchanged.
  - `mandate.html`: the sale-listing documents note uses `propriétaire`; the contact heading/role/coordinates use `m.words`; change the `data-match-send` button's visually-hidden suffix from the hard-coded `au client` to `m.words.to` (` au propriétaire` / ` au locataire` / ` à l'acheteur`, with the matching static fallback); leave the dismiss strings for Task 2.
  - `fragments/mandate-documents.html` and `fragments/mandate-ownership.html`: update their static fallbacks exactly as in the story table.
- **Prototype copy sync (`docs/prototype/partner-central/v2/`):** mirror the same approved copy in the HTML and JS-generated copy, keeping the prototype's markup, variant hooks and script behaviour; leave `party: "bailleur"` fixture keys, sample user comments/reasons, comments and README rows alone.
  - `assets/js/partner-central.js`: `partyWords()` returns `le propriétaire` / `Le propriétaire` / `du propriétaire` for every listing mandate (rental and sale), `le locataire` / `Le locataire` / `du locataire` for a rental search, and keeps `l'acheteur` / `L'acheteur` / `de l'acheteur` for a sale search; `titleOf()` and the `[data-contact-role]` setter read `Propriétaire` for every listing, `Locataire` for a rental search and `Acheteur` for a sale search; the sent/accepted/e-mail-conflict outcomes continue to derive from `partyWords` and now read the approved words; the `data-match-send` button's visually-hidden suffix follows the party (` au propriétaire` / ` au locataire` / ` à l'acheteur`, static fallback `au propriétaire` in `mandate.html`) while the resend link keeps its generic `au client`; offer party rows and the received-offer `ownerWord` use `Propriétaire` and `Agent du propriétaire` on both sale and rental (buyer `Locataire`/`Acheteur`, `Agent de l'acheteur` unchanged), and the pending-owner badges and closed-mandate copy read `propriétaire`.
  - `assets/js/mandate-documents.js`: `partyLabel()` returns `Propriétaire` for every listing, `Acheteur` for a sale search and `Locataire` for a rental search; the intro's `whose` reads `du propriétaire` / `du locataire` / `de l'acheteur`; the four empty hints use the story's approved strings. `mandate/document.html` and `mandate/document-new.html` static meta read `Mandat n° 301 · Propriétaire : Rodrigue Essomba`.
  - `assets/js/mandate-ownership.js`: `partyOfPage()` detects a listing from the contact role `Propriétaire` (a search renders `Locataire` or `Acheteur`, so it still hides the section); the overridden intro and `mandate.html` static markup read `Ndopify vérifie que le bien appartient bien au propriétaire.` with no inner party span to update.
  - `find-property.js` and `find-property.html`: hints `avec le propriétaire`; `login.html`: `Les contacts des propriétaires restent masqués`; `offer-property.html`: both blocks `identité du propriétaire`; `listing/conditions.html`: the sale `data-sale-text` reads `avec le propriétaire`; `mandate.html` static fallbacks (contact title/role `Le propriétaire`/`Propriétaire`, documents intro `Identité et propriété du propriétaire, jamais publiés.`, full approved empty hint, documents note `Les biens à vendre dont le propriétaire…`, ownership intro); `mandate/edit.html` static fallback `du propriétaire`; `index.html` static card `Propriétaire · Villa` and assignment hint `le propriétaire`; `mandate/close.html` and the close copy in `partner-central.js` use `Propriétaire` / `Locataire` for the owner and rental buyer (generic `Client` copy stays); `kyc/index.html` `les locataires et les propriétaires`.
- Do not change any class, template structure, CSS, JavaScript behaviour or `Acheteur`/`Agent de l'acheteur` copy outside the table.

- [ ] **Step 4: Run the tests to verify they pass**

Run the same `mvn -Pfast ...` command as Step 2. Expected: PASS. Then check the Partner Central prototype tree:

```bash
rg -n -i 'bailleur|vendeur|logement|écart|ecart' docs/prototype/partner-central/v2 --glob '*.html' --glob '*.js' --glob '!**/README.md'
```

Expected: every remaining hit is a fixture/code value (`party: "bailleur"`), sample user content, a comment, or an approved out-of-scope string; no user-visible copy in the changed surfaces keeps an avoided word.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main modules/ndopify-partner-central/src/test docs/prototype/partner-central/v2
git commit -m "feat(npc): use proprietaire and locataire in the UI copy" -m "Refs #813"
```

---

### Task 2: Partner Central — dismiss a match with *Rejeter* (AC4)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (the match actions, confirmation, dismissed count)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` (dismiss flash)
- Modify (prototype copy sync): `docs/prototype/partner-central/v2/mandate.html` (dismiss block), `docs/prototype/partner-central/v2/assets/js/partner-central.js` (dismiss flash and dismissed count)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs` (test title/comment only; no script behaviour)

**Interfaces:**
- Consumes: existing `[data-match-dismiss]`, `[data-match-confirm]`, `[data-match-dismissed]` hooks and `MatchController.DISMISSED`; no selector, attribute, route or model change.
- Produces: the exact French action `Rejeter`, confirmation `Rejeter ce bien ?`, counts `1 bien rejeté …` / `n biens rejetés …` and flash `Annonce n° <id> rejetée …`.
- Prototype: `docs/prototype/partner-central/v2/` renders the same action, confirmation, count and flash with its existing `[data-match-*]` hooks.

- [ ] **Step 1: Write the failing tests**

In `MandateTemplateTest`, update the existing dismiss expectations and add:

```kotlin
@Test
fun `AC4 - the agent's dismiss action reads Rejeter`() {
    withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201))
    val card = render(APPROVED).selectFirst("[data-match]")!!
    assertEquals("Rejeter", card.selectFirst("a[data-match-dismiss]")?.text())

    val confirm = render(APPROVED, "/mandates/201?dismiss=9001").selectFirst("[data-match-confirm]")!!
    assertEquals("Rejeter ce bien ?", confirm.selectFirst(".alert__title")?.text())

    val empty = render(APPROVED).selectFirst("[data-matches-section]")!!
    assertNull(empty.selectFirst("[data-match-dismissed]"))

    withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.DISMISSED))
    assertEquals(
        "1 bien rejeté : il ne vous sera plus proposé pour ce mandat.",
        render(APPROVED).selectFirst("[data-match-dismissed]")?.text(),
    )
}
```

In `MandateControllerTest`, the dismissed outcome asserts `Annonce n° 3012 rejetée : elle ne vous sera plus proposée pour ce mandat.` In `page-scripts.test.mjs`, rename the test/comment's *Écarter* to *Rejeter* (the script clicks `[data-match-dismiss]` and does not read the label).

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateTemplateTest,MandateControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the action and flash still render the old word.

- [ ] **Step 3: Implement the dismiss copy**

In `templates/mandate.html`: the dismiss link text `Rejeter`; the confirmation title `Rejeter ce bien&nbsp;?`; the dismissed count `1 bien rejeté : il ne vous sera plus proposé pour ce mandat.` / `<n> biens rejetés : ils ne vous seront plus proposés pour ce mandat.` (both the `th:text` expression and its static fallback). In `MandateController.kt`: `MatchController.DISMISSED -> "$listing rejetée : elle ne vous sera plus proposée pour ce mandat."` (keep the `"Annonce n° $listing"` prefix exactly). Do not change `mandate.js` or any selector.

Prototype copy sync: in `docs/prototype/partner-central/v2/mandate.html`, change the dismiss link to `Rejeter` and the confirmation title to `Rejeter ce bien&nbsp;?`; in `assets/js/partner-central.js`, change the dismissed flash to `Annonce n° … rejetée : elle ne vous sera plus proposée pour ce mandat.` and the dismissed count to `1 bien rejeté …` / `n biens rejetés …` (keep the `[data-match-*]` hooks and script behaviour; no selector change).

- [ ] **Step 4: Run the tests to verify they pass**

Run the same `mvn -Pfast ...` command as Step 2, then `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false` (the template test writes the fixture the JS test reads). Expected: PASS. If Maven runs the page-script suite in this module, it passes unchanged.

Then verify the prototype tree has no user-visible `écart` left:

```bash
rg -n -i 'écart|ecart' docs/prototype/partner-central/v2 --glob '*.html' --glob '*.js' --glob '!**/README.md'
```

Expected: only comments (for example the prototype's description of the dismiss flow); no rendered copy.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/test docs/prototype/partner-central/v2
git commit -m "feat(npc): say Rejeter when the agent dismisses a match" -m "Refs #813"
```

---

### Task 3: Public site — owner and property wording on the static pages and listing bundle (AC1, AC3)

**Module:** `modules/ndopify-web` (plus the design-system example)

**Files:**
- Modify: `modules/ndopify-web/src/main/resources/templates/acheter.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/louer.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/listing.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/fragments/listing-body.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/error/404.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/confirm-mandate.html`
- Modify: `modules/ndopify-web/src/main/assets/js/listing.js`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandatePages.kt`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPages.kt`
- Modify: `docs/references/design/components.md`
- Modify (prototype copy sync): `docs/prototype/web/v2/acheter.html`, `docs/prototype/web/v2/louer.html`, `docs/prototype/web/v2/annonce.html`, `docs/prototype/web/v2/confirm-mandate.html`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/buyer/BuyerTemplateTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/home/LouerTemplateTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingTemplateTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPagesTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandatePagesTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateTemplateTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/layout/Error404TemplateTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/BundledAssetsTest.kt`

**Interfaces:**
- Consumes: existing public templates and their models; `ConfirmMandatePages.requestLabel(confirmation: MandateConfirmation): String`, `ListingPages.of(listing, ...): ListingPage` unchanged.
- Produces: the exact copy in the story table on `/acheter`, `/louer`, the listing page and its body, the 404 page, the confirmation page and the listing assistant replies; `ConfirmMandatePages.requestLabel` returns `Recherche d'un bien à louer` for a rental search; `ListingPages`' fallback type is `Bien`.
- Prototype: `docs/prototype/web/v2/` shows the same copy on `acheter.html`, `louer.html`, `annonce.html` and `confirm-mandate.html`; no markup structure, state switch or script behaviour change.

- [ ] **Step 1: Write the failing tests**

In `BuyerTemplateTest`, add:

```kotlin
@Test
fun `AC1 - the buyer page names the proprietaire`() {
    val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)
    val text = page.text()

    assertTrue(text.contains("Parler au propriétaire"))
    assertTrue(text.contains("avec le propriétaire ou son agent"))
    assertFalse(text.contains("vendeur"))
}

@Test
fun `AC3 - the buyer page names le bien`() {
    val text = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl).text()

    assertTrue(text.contains("Des visites pour un bien déjà vendu"))
    assertFalse(text.contains("logement"))
}
```

In `LouerTemplateTest`, update the existing renter-page expectations and add the AC3 test:

```kotlin
@Test
fun `AC3 - the renter page names le bien`() {
    val page = render("tenant" to tenant, "findPropertyUrl" to findPropertyUrl)

    assertEquals("Confiez votre recherche d'un bien à un agent vérifié", page.selectFirst("h1")?.text())
    assertEquals("Ndopify — Confiez votre recherche d'un bien à un agent vérifié", page.title())
    assertTrue(page.text().contains("pour un autre bien"))
    assertFalse(page.text().contains("logement"))
}
```

In `ListingTemplateTest`, update the rental audit-note expectations and add:

```kotlin
@Test
fun `AC3 - a rental listing page speaks of a bien`() {
    val doc = render()
    val content = doc.selectFirst(".listing__content")!!

    assertEquals("Un agent a visité le bien.", doc.selectFirst(".audit-note__list li")?.text())
    assertEquals("À propos de ce bien", doc.selectFirst("#description-heading")?.text())
    assertEquals("Photos du bien", doc.selectFirst(".gallery")?.attr("aria-label"))
    assertEquals("Photos du bien", doc.selectFirst(".lightbox")?.attr("aria-label"))
    assertEquals("Conditions de location du bien", doc.selectFirst(".terms-table caption")?.text())
    assertFalse(content.text().contains("logement"))
}
```

In `BuyerTemplateTest`, `ListingPagesTest` (`Bien à vendre à Douala`), `ConfirmMandatePagesTest` / `ConfirmMandateTemplateTest` (`Recherche d'un bien à louer · Bonapriso, Douala`) update the existing expected strings. In `Error404TemplateTest` (add the `kotlin.test.assertFalse` import), add:

```kotlin
@Test
fun `AC3 - the 404 page speaks of a bien`() {
    val page = render()

    assertTrue(page.selectFirst(".hero__sub")!!.text().contains("Ce bien n'est plus en ligne, ou l'adresse est erronée."))
    assertFalse(page.text().contains("logement"))
}
```

In `BundledAssetsTest`, add:

```kotlin
@Test
fun `AC3 - the public listing's assistant replies speak of a bien`() {
    val js = resource("public/assets/dist/app.min.js")

    assertTrue(js.contains("Le bien a ses propres compteurs"))
    assertTrue(js.contains("Le bien est disponible"))
    assertFalse(js.contains("Le logement a ses propres compteurs"))
    assertFalse(js.contains("Le logement est disponible"))
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='BuyerTemplateTest,LouerTemplateTest,ListingTemplateTest,ListingPagesTest,ConfirmMandatePagesTest,ConfirmMandateTemplateTest,Error404TemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the old owner/property words render; the built bundle is not checked until the asset build in the module's `generate-resources` (run `BundledAssetsTest` after Step 3 or with `mvn -pl modules/ndopify-web -am test -Dtest=BundledAssetsTest` once the bundle exists).

- [ ] **Step 3: Implement the public-site copy**

- Apply the exact strings from the story's *Approved French copy* to `acheter.html`, `louer.html`, `listing.html`, `fragments/listing-body.html`, `error/404.html`, `confirm-mandate.html`, `listing.js` (the two reply strings inside `ANSWERS`), `ConfirmMandatePages.kt` (`else -> "Recherche d'un bien à louer"`, update the KDoc that quotes the old label) and `ListingPages.kt` (`?: "Bien"`).
- In `listing-body.html` and `listing.html`, change the sale/rental ternary labels to the single `Photos du bien` / `À propos de ce bien` / `Un agent a visité le bien.` where the table says they become identical; keep the terms caption ternary (`Prix et conditions du bien` vs `Conditions de location du bien`).
- In `acheter.html`, `louer.html` and `listing.html`, keep the existing markup, attributes, links and conditions unchanged; only the user-visible strings change.
- In `docs/references/design/components.md`, change the Signature block sentence to `… on the search mandate's agent's page (A), *Votre client* for the buyer and *Le propriétaire* for the owner; on the listing mandate's agent's page (B), *L'acheteur* and *Votre propriétaire*.`
- **Prototype copy sync (`docs/prototype/web/v2/`):** mirror the same approved copy in the prototype pages, keeping their markup, state switches and links (the nav links to `bailleur.html` are file names and stay); no prototype page exists for `error/404.html` or the listing question-drawer replies in the v2 baseline, so nothing else is added.
  - `acheter.html`: apply the approved owner and Property copy (`Parler au propriétaire`, `avec le propriétaire ou son agent`, `un bien déjà vendu`, the FAQ and meta text); `louer.html`: title, `og:title`, `h1`, `un autre bien` and the rest of the approved renter-page copy.
  - `annonce.html` (the listing page and its shared body in the v2 rental, sale and building variants): `Photos du bien` on the gallery and lightbox `aria-label`, `Un agent a visité le bien.`, `À propos de ce bien`, `Conditions de location du bien`, `Bien audité par Ndopify` in the meta descriptions, and `propriétaire` instead of `vendeur` in the sale/building descriptions; keep `Prix et conditions du bien` on the sale/building captions.
  - `confirm-mandate.html`: `Recherche d'un bien à louer · Bonapriso, Douala`.

- [ ] **Step 4: Run the tests to verify they pass**

Run the same `mvn -Pfast ...` command as Step 2, then build the assets and run `BundledAssetsTest`:
`mvn -Pfast -pl modules/ndopify-web -am test -Dtest='BundledAssetsTest' -Dsurefire.failIfNoSpecifiedTests=false` (the module's `generate-resources` runs `npm ci` and `npm run build`; a clean build needs network as its `AGENTS.md` says).
Expected: PASS. Then check the four prototype pages:

```bash
rg -n -i 'bailleur|vendeur|logement|écart|ecart' docs/prototype/web/v2/acheter.html docs/prototype/web/v2/louer.html docs/prototype/web/v2/annonce.html docs/prototype/web/v2/confirm-mandate.html
```

Expected: only the `bailleur.html` navigation links (file names); no user-visible avoided word.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-web/src/main docs/references/design/components.md modules/ndopify-web/src/test docs/prototype/web/v2
git commit -m "feat(web): use proprietaire and bien in the public UI copy" -m "Refs #813"
```

---

### Task 4: Public site — proposal and visit pages (AC3, AC4)

**Module:** `modules/ndopify-web`

**Files:**
- Modify: `modules/ndopify-web/src/main/resources/templates/match.html`
- Modify: `modules/ndopify-web/src/main/resources/templates/visit.html`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/match/MatchPages.kt`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/match/MatchPage.kt` (KDoc only)
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/visit/VisitPage.kt` (KDoc only)
- Modify (prototype copy sync): `docs/prototype/web/v2/proposition.html`, `docs/prototype/web/v2/visite.html`, `docs/prototype/web/v2/assets/js/proposition.js`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/match/MatchTemplateTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/match/MatchPagesTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/match/MatchControllerTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/visit/VisitTemplateTest.kt`

**Interfaces:**
- Consumes: `MatchPages.of(...)`, `VisitPage` fields and the existing templates; no new field, parameter or route.
- Produces: `MatchPage.title`, `searchSummary`, `flash` and the rendered match/visit copy per the story table, including the buyer's rejection wording `Refuser`.
- Prototype: `docs/prototype/web/v2/proposition.html`, `visite.html` and `assets/js/proposition.js` show the same `Bien` and `Refuser` copy in their existing states; no markup structure, state switch or script behaviour change.

- [ ] **Step 1: Write the failing tests**

In `MatchTemplateTest`, add:

```kotlin
@Test
fun `AC3 - a rental proposal page speaks of a bien`() {
    val doc = render(page(listing = listing.copy(verifiedAt = java.util.Date())))

    assertEquals("Serge vous propose ce bien", doc.selectFirst("#proposal-title")?.text())
    assertEquals("Pourquoi ce bien ?", doc.selectFirst(".proposal__why summary")?.text())
    assertEquals("Ce bien vous intéresse ?", doc.selectFirst("[data-answer=PENDING] .answer__question")?.text())
    assertEquals("Ce bien vous intéresse ?", doc.selectFirst("#answer-title")?.text())
    assertEquals("Pourquoi pas ce bien ?", doc.selectFirst("#reject-title")?.text())
    assertEquals("Photos du bien", doc.selectFirst(".lightbox")?.attr("aria-label"))
    assertEquals("Serge a visité le bien.", doc.selectFirst(".audit-note__list li")?.text())
    assertFalse(doc.selectFirst("main")!!.text().contains("logement"))
    assertFalse(doc.selectFirst("main")!!.text().contains("écart"))
}

@Test
fun `AC4 - the buyer's rejection reads Refuser`() {
    val rejected = render(page(MatchStatus.REJECTED, answer = "rejected"))

    assertEquals("Refusé", rejected.selectFirst("[data-state-badge]")?.text())
    assertEquals("Vous avez refusé ce bien.", rejected.select("[data-answer=REJECTED] p")[0].text())
    assertEquals("Bien refusé", rejected.selectFirst("[data-bar-answer=REJECTED]")?.text())
    assertEquals(
        "C'est noté : vous avez refusé ce bien, votre agent est prévenu.",
        rejected.selectFirst(".proposal-flash")?.text(),
    )
    val sale = render(page(MatchStatus.REJECTED, listing = saleListing, mandate = saleMandate, answer = "rejected"))
    assertEquals("Refusé", sale.selectFirst("[data-state-badge]")?.text())
    assertEquals("Vous avez refusé ce bien.", sale.select("[data-answer=REJECTED] p")[0].text())
    assertEquals("Bien refusé", sale.selectFirst("[data-bar-answer=REJECTED]")?.text())
}
```

In `VisitTemplateTest`, add:

```kotlin
@Test
fun `AC3 - a rental visit page speaks of a bien`() {
    val interested = render(of(visit(VisitStatus.COMPLETED, VisitType.ON_SITE).copy(interest = VisitInterest.INTERESTED)))
    assertTrue(interested.text().contains("Le bien vous intéresse : Serge Ngono vous recontacte pour la suite (dossier, bail)."))
    assertFalse(interested.text().contains("logement"))

    val notInterested = render(of(visit(VisitStatus.COMPLETED, VisitType.ON_SITE).copy(interest = VisitInterest.NOT_INTERESTED)))
    assertTrue(notInterested.text().contains("Il vous enverra d'autres biens."))
    assertFalse(notInterested.text().contains("logement"))

    val video = render(of(visit(VisitStatus.CONFIRMED, VisitType.VIDEO)))
    assertEquals("Le bien", video.selectFirst("[data-visit-type=VIDEO] h3")?.text())

    listOf(VisitStatus.CANCELLED, VisitStatus.EXPIRED, VisitStatus.NO_SHOW).forEach { status ->
        val doc = render(of(visit(status, VisitType.ON_SITE)))
        assertTrue(doc.text().contains("Le bien vous intéresse toujours"), status.name)
        assertFalse(doc.text().contains("logement"), status.name)
    }
}
```

Update the existing expectations that quote the changed copy: in `MatchTemplateTest` the rental title/why/question/expired/unavailable/lightbox/audit-note/flash/rejected assertions and the sale rejection assertions; in `MatchPagesTest` the title, accepted/rejected flash, missing-type search summary (`bien 1 chambre …`) and sale rejection flash (`… vous avez refusé ce bien …`); in `MatchControllerTest` the two `Serge/Votre agent vous propose ce logement` titles; in `VisitTemplateTest` the interested/not-interested/checked-in/video/cancelled/expired/no-show rental expectations.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='MatchTemplateTest,MatchPagesTest,MatchControllerTest,VisitTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the pages render the old property and rejection words.

- [ ] **Step 3: Implement the proposal and visit copy**

- `MatchPages.kt`: title `$firstName vous propose ce bien` (trim/uppercase logic unchanged); accepted flash `C'est noté : ce bien vous intéresse, votre agent est prévenu.`; rejected flash `C'est noté : vous avez refusé ce bien, votre agent est prévenu.`; search-summary fallback type `bien`. Update the KDoc sentence that says a rental search keeps the old property word (both kinds now use `bien`; only the moving-in wording differs).
- `templates/match.html`: apply the exact strings from the story table. Collapse the sale/rental branches that become identical: `Pourquoi ce bien ?`, `Ce bien n'est plus disponible.`, `Ce bien vous intéresse ?`, `Ce bien vous intéresse`, `Ce bien vous intéresse toujours ? Contactez <agent>.`, `Vous avez refusé ce bien.`, `il vous enverra d'autres biens.`, `Bien refusé`, `Pourquoi pas ce bien ?`, `le bien sur place` / `le bien en direct`, `Photos du bien`. Keep the sale-only `Il a été vendu ou retiré.` / rental-only `Il a été loué ou retiré.` branches; keep the rejected badge value `Refusé`.
- `templates/visit.html`: apply the exact strings; collapse the sale/rental branches that become identical (the video heading, the checked-in end sentence, the not-interested thanks sentence and the three `Le bien vous intéresse toujours ?` sentences); keep the interested thank-you's `suite de votre achat` (sale) vs `suite (dossier, bail)` (rental) branches.
- `MatchPage.kt` / `VisitPage.kt`: update the KDoc sentences that say a rental keeps the old property word; no field, signature or behavior change.
- No `MatchPage`/`VisitPage` field additions, no CSS or JavaScript change.
- **Prototype copy sync (`docs/prototype/web/v2/`):** mirror the same approved copy in the prototype's existing states, keeping the `data-rental-only` / `data-sale-only` / `data-*` hooks and all state switches (`?state=`, `?sale=1`, `?building=1`, `&type=video`, `&fee=none`); do not redesign.
  - `proposition.html`: the title, subtitle, `Pourquoi ce bien ?`, property copy and `Photos du bien` labels; the pending/accepted/expired/unavailable/questions and popups read `Ce bien…` and collapse to one wording where rental and sale become identical; the rejected state reads `Vous avez refusé ce bien.`, `d'autres biens.` and the bottom-bar note `Bien refusé`; `propriétaire` replaces `vendeur` in the sale/building descriptions. Keep the sale-only `Il a été vendu ou retiré.` and rental-only `Il a été loué ou retiré.` branches.
  - `proposition.js`: change the rejected badge from `Écarté` to `Refusé` and the rejection flash to `C'est noté : vous avez refusé ce bien, votre agent est prévenu.`; leave the rest of the script alone.
  - `visite.html`: rental property copy becomes `Le bien` (video heading, completed/interest/cancelled/expired/no-show sentences), the interested thank-you reads `Le bien vous intéresse : Serge vous recontacte pour la suite (dossier, bail).`, the not-interested thanks reads `d'autres biens.`; keep the sale `suite de votre achat` branch.

- [ ] **Step 4: Run the tests to verify they pass**

Run the same `mvn -Pfast ...` command as Step 2. Expected: PASS. Then check the prototype files:

```bash
rg -n -i 'logement|écart|ecart|vendeur|bailleur' docs/prototype/web/v2/proposition.html docs/prototype/web/v2/visite.html docs/prototype/web/v2/assets/js/proposition.js
```

Expected: only comments; no user-visible avoided word.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-web/src/main modules/ndopify-web/src/test docs/prototype/web/v2
git commit -m "feat(web): use bien and Refuser on the proposal and visit pages" -m "Refs #813"
```

---

### Task 5: Server — welcome and match-interest e-mails (AC1, AC3)

**Module:** `modules/ndopify-server`

**Files:**
- Modify: `modules/ndopify-server/src/main/resources/mail/agent/welcome.mjml`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestMailet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/mail/WelcomeTemplateTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestMailetTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestTemplateTest.kt`

**Interfaces:**
- Consumes: `MailBodyResolver.resolve(...)`'s existing `asset` context value and `MatchInterestMailet.send(...)`; no template variable added or removed.
- Produces: the welcome sentence `Renforcer la confiance des locataires, acheteurs et propriétaires envers vos offres.` and the match-interest `asset` values `un bien` / `plusieurs biens` for rental and sale alike.

- [ ] **Step 1: Write the failing tests**

In `WelcomeTemplateTest` (add the `kotlin.test.assertFalse` import), replace the existing assertion and add/rename:

```kotlin
@Test
fun `AC1 - the welcome e-mail names locataires, acheteurs et proprietaires`() {
    val html = resolver.resolve("/mail/agent/welcome.mjml", context)

    assertTrue(html.contains("Renforcer la confiance des locataires, acheteurs et propriétaires envers vos offres."))
    assertFalse(html.contains("bailleur"))
    assertFalse(html.contains("vendeur"))
    assertTrue(html.contains("John Doe"))
    assertTrue(html.contains("https://partner.ndopify.com/kyc"))
}
```

In `MatchInterestMailetTest`, update the existing `asset` expectations (`un bien`, `plusieurs biens`, sale unchanged) and add:

```kotlin
@Test
fun `AC3 - the match-interest e-mail calls a rental's property un bien and several biens`() {
    mailet.send(listOf(match), customer, agent)
    assertEquals("un bien", context()["asset"])

    val studio = listing.copy(id = 102L, title = "Studio", price = 75_000)
    mailet.send(listOf(match, match.copy(id = 2L, listing = studio)), customer, agent)
    assertEquals("plusieurs biens", context()["asset"])
}
```

In `MatchInterestTemplateTest`, change the context `asset` to `un bien`, assert `intéresse à un bien.`, and change the several-listings case to `plusieurs biens` / `s'intéresse à plusieurs biens`. Keep the sale case unchanged.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='WelcomeTemplateTest,MatchInterestMailetTest,MatchInterestTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the welcome template still reads the old list and the rental mailet still builds the old `asset`.

- [ ] **Step 3: Implement the server copy**

- `welcome.mjml`: replace the sentence with `Renforcer la confiance des locataires, acheteurs et propriétaires envers vos offres.`
- `MatchInterestMailet.kt`: replace the `asset` `when` with `val asset = if (matches.size > 1) "plusieurs biens" else "un bien"`; keep the rest of the mailet unchanged. (The mailet's KDoc describes the behaviour, not the wording; no change needed.)
- Do not touch any other mail template, the Telegram botlets, the PDF labels, or the contract templates. The server prototype baseline (`docs/prototype/server/mail/`) only mocks the mandate-confirmation and visit-confirmation e-mails, not these two, so no prototype copy changes here.

- [ ] **Step 4: Run the tests to verify they pass**

Run the same `mvn -Pfast ...` command as Step 2. Expected: PASS. Then run the three modules' verifications:
`mvn -pl modules/ndopify-partner-central -am verify && mvn -pl modules/ndopify-web -am verify && mvn -pl modules/ndopify-server -am verify`
Expected: PASS (the server's endpoint tests need the local MySQL and SMTP described in `modules/ndopify-server/AGENTS.md`).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main modules/ndopify-server/src/test
git commit -m "feat(server): use proprietaire and bien in the e-mail copy" -m "Refs #813"
```

---

## QA

```yaml
- ac: AC1
  type: covered
  title: the owner reads Propriétaire in every surface of the story
  note: exact rendered copy is pinned by the Partner Central, public-site and server template/view tests; the standing prototypes are static design records not deployed to TEST, their copy is checked by the plan's prototype sweep; no TEST environment setting changes a string.
- ac: AC2
  type: covered
  title: a rental's buyer reads Locataire and a sale's buyer Acheteur
  note: party words and rendered mandate pages are pinned by the Partner Central view and template tests; the standing prototypes are static and not deployed to TEST, their copy is checked by the plan's prototype sweep; no TEST environment setting changes a string.
- ac: AC3
  type: covered
  title: a rental's property reads Bien on the public site and in the match-interest e-mail
  note: templates, view builders, the built bundle's canned replies and the mailet are pinned by the web and server tests; the standing prototypes are static and not deployed to TEST, their copy is checked by the plan's prototype sweep; no TEST environment setting changes a string.
- ac: AC4
  type: covered
  title: the agent dismisses with Rejeter and the buyer rejects with Refuser
  note: the rendered match action, flash and buyer-rejection states are pinned by the Partner Central and web template/controller tests; the standing prototypes are static and not deployed to TEST, their copy is checked by the plan's prototype sweep; no TEST environment setting changes a string.
```
