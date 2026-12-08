# The Mandate Page Leads with Suivi and Shows Its Listing — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #632 · **Epic:** #513 (PRD-001) · **Blocked by:** none

**Goal:** Order the active mandate page by the day's work — the tracker and its activity, *Suivi des
correspondances*, *Termes du contrat*, then a listing mandate's *L'annonce* — remove the per-status panels and the
content they duplicate, move the contract's send date and signature deadline into the terms, and give a listing
mandate a card of its own with the listing's hero photo, its linked number, its tag and, once published, its title.

**Architecture:** `modules/ndopify-partner-central` only. `templates/mandate.html` loses its three status panels
(`ASSIGNED`, `PENDING_APPROVAL`, `APPROVED`) and its `.matches__intro`, moves *Suivi des correspondances* above the
terms and gains the *L'annonce* section; `MandateController` builds the listing card, exposing it and the listing's
activity line in the model, and stops building `PendingVisit`; `ListingViews.forMandate` becomes the card's
composition, reusing `PublishedListingViews.hero` and the shipped listing title; `home.css` / `offers.css` /
`listing.css` gain the card and lose the dead rules. The v2 standing prototype is ported first, from the approved
PRD delta. No `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-esignature`, `ndopify-web`, `pom.xml` or
migration change, and no release.

**Tech Stack:** Kotlin, Spring Boot MVC, Thymeleaf, `kotlin.test` + Jsoup template tests, mockito-kotlin, the
module's esbuild asset bundle (`build-assets.mjs`), Maven.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/632 — the enriched story is the design artifact (AC-1 to
AC-10). Approved prototype (2026-12-08, on `main`):
https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/mandate-search.html and
https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/mandate-listing.html, with their
`assets/css/app.css`, `assets/js/prototype.js`, `index.html` and the `README.md` #632 note. It is the baseline to
port, never to redesign.

## Global Constraints

- **Scope:** `modules/ndopify-partner-central` only — its templates, `ui/mandate`, `ui/listing`, its CSS and the
  `src/main/html/v2` standing prototype; `Shared code: none`. No server, DTO, web-core, e-signature, public-site,
  `pom.xml` or migration change; no release (SOC-4, BIND-1).
- **Port, never redesign** (DS-5): the approved prototype's order, classes, copy and states; the pieces it reuses
  stay the shipped ones (DS-1, DS-2) — the tracker, the review lists, the status tags, `btn--secondary`,
  `.assignments__empty`. `DESIGN.md`, `components.md` and `patterns.md` gain nothing.
- **One composition for the listing card** (DRY-1, SOC-1): `ListingViews.forMandate` is its only builder; the hero
  comes from `PublishedListingViews`, the title from `ListingViews.title`; the template copies neither rule.
- **Server-rendered, no JavaScript required** (WEB-1, WEB-2): the creation control is a real `POST`, every state is
  in the server's HTML, and `mandate.js` only enhances the page as it does today.
- **Phone first** (WEB-3): one column at 390 px — the tracker's four marks and its summary, the listing card's photo
  3:2 above its body, the body beside the photo from 640 px; one readable column, no horizontal scroll at 390 px or
  200 % zoom.
- **Contrast and semantics** (A11Y-1, A11Y-2, A11Y-4): headings in document order, the number link named by its
  text, the hero's `alt` taken from the image (never a filename), every target at least `--target`; the terms note
  reads in `--color-fg` (the shipped `--color-fg-disabled` is 3.9:1 on white, below AA).
- **French copy and tenant formatting** (WEB-5, TEN-2): the strings below are the page's; no date or amount is
  formatted outside `TenantFormatter`, and no amount is new on this page.
- **Privacy** (PRIV-2, PRIV-19): the card names no customer and carries no contact, identity document, storage URL
  or path; the fixtures stay synthetic.
- **Tests assert rendered HTML** (TDD-2, TDD-3, TDD-7): `MandateTemplateTest`'s real Thymeleaf render and Jsoup
  selectors, `kotlin.test` assertions; the view rules in `ListingViewsTest`, the controller in `MandateControllerTest`,
  `MandateViewsTest` for the view fields the change removes.
- **Docs ship with the code** (DOC-2, DOC-3): the template's comments, the KDocs and the v2 `README.md` record whose
  rules the change makes false are updated in the same task; no `CLAUDE.md` edit.
- **Remove what the change kills** (YAGNI-1, KISS-1): `PendingVisit`, the panel blocks, `nextStepHint`,
  `.mandate-pending*`, `.matches__intro` and the `.mandate-listing*` rules go with the markup that used them.
- **Verification:** `cd modules/ndopify-partner-central && mvn verify` (ktlint, tests, the coverage gate and the
  page-script tests). While editing, `mvn -Pfast test -Dtest='MandateTemplateTest'` and the other touched classes.

## Review Focus

1. **A panel's content disappears with no home.** Five things lived only in the panels: the send date and signature
   deadline, the signed date and validity, the search activity, the pending-visit shortcut and *Et ensuite ?*. The
   first two move into the terms, the activity moves under the steps, the last two are dropped on purpose. A row
   rendered for the wrong status (the deadline on an approved mandate) or a term lost is the likely regression;
   pinned by Task 3's per-status tests and Task 4's removal test.
2. **The section blocks keep their order and their flashes.** The terms move below two large sections; the closed
   mandate's *Offres reçues* must stay after the terms, and each section's flash must travel with it. Pinned by
   Task 5's order test and the closed tests.
3. **The activity line reports numbers that no longer exist.** A search under offer had no line and keeps none; a
   draft or absent listing has no line either; an unreadable read leaves the line out, never "0 bien". Pinned by
   Task 2's and Task 4's visibility tests.
4. **L'annonce shows the wrong state.** A published title on a draft, *Modifier* on a listing the app keeps
   read-only, a broken image or an empty number on a failed listing read, or a section on a search mandate. Pinned by
   Task 2's card tests (draft, sent, published, unavailable) and its search test.
5. **The new images read breaks the page.** A failed `listingClient.images` must leave the placeholder and the rest
   of the page, and the read must not run for a search or a closed mandate. Pinned by Task 2's controller test.
6. **The interaction target or the layout slips on a phone.** The number link keeps `--target`, the card stacks under
   640 px, and the tracker keeps its summary under 640 px; pinned by Task 2's class assertions and the v2 render check.

---

### Task 1: Port the approved delta into the standing prototype

The standing prototype (`src/main/html/v2`, never served) is the design record the templates derive from. Port the
approved PRD delta first; the production tasks then mirror it. Nothing tests this folder: the render check is the
task's verification.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/home.css`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: the approved prototype (URLs in the header) — its markup, `assets/css/app.css`, `assets/js/prototype.js`
  and the `README.md` #632 record; the v2 sample data already in `partner-central.js` (`MANDATES`, `listingOf`,
  `cardListingOf`, `stateOf`, `renderTerms`, `renderListing`, `renderMandateStats`).
- Produces: `v2/mandate.html` rendering the final order for a search sample (`?id=201`) and a listing sample
  (`?id=203&listing=published`), with the same class names as the approved prototype.

- [ ] **Step 1: Port the CSS.** In `v2/assets/css/home.css`, copy the approved prototype's declarations with the same
  names and values: `.listing-summary` (grid, padding 0, `1px solid var(--color-border)`, `var(--color-surface)`,
  `overflow: hidden` — the shipped `.assignment` box, as there is no `.card`), `.listing-summary__media`
  (`display: grid; place-items: center; aspect-ratio: 3 / 2; background: var(--color-surface-alt)`),
  `.listing-summary__media img` (`display: block; width: 100%; height: 100%; object-fit: cover`),
  `.listing-summary__placeholder` (centred grid, `--space-2` gap, `--space-4` padding, `--step-hint`),
  `.listing-summary__placeholder .icon` (2rem, margin 0), `.listing-summary__body` (grid, `--space-1` gap,
  `--space-4` padding), `.listing-summary__number` (flex-wrap, `--space-2` gap, `--step-hint`),
  `.listing-summary__number a` (inline-flex, `min-height: var(--target)`, weight 600),
  `.listing-summary__title` (`600 var(--step-h4) / 1.3 var(--font-body)`) and the `@media (min-width: 640px)` rule
  (`grid-template-columns: 14rem minmax(0, 1fr)`, `align-items: start`; the media `align-self: stretch`,
  `aspect-ratio: auto`). Change `.section-note`'s colour to `var(--color-fg)`. Remove `.mandate-pending`,
  `.mandate-pending:hover`, `.mandate-pending .icon` and `.mandate-pending__arrow` from `home.css`, and
  `.matches__intro` from `offers.css`.
- [ ] **Step 2: Reorder the page.** In `v2/mandate.html`, the DOM order becomes: page intro, contact, the under-offer
  alert, the progress section (tracker, summary, the activity line under them, then the `CLOSED` and `CANCELLED`
  alerts), the search *Suivi des correspondances* section, the listing *Suivi des correspondances* section, the terms
  section, the new *L'annonce* section, *Offres reçues* (`data-offers`, closed listing only), co-brokerage,
  ownership, documents, *Sa recherche* / *Son bien*, the end section. Delete the `data-panel="ASSIGNED"`,
  `data-panel="PENDING_APPROVAL"` and `data-panel="APPROVED"` blocks with their `mandate-pending` link and *Et
  ensuite ?* detail; move `[data-mandate-search-stats]` out of the panel to directly after `[data-step-summary]`;
  keep the `CLOSED` / `CANCELLED` alerts and their `data-panel` attributes.
- [ ] **Step 3: Add the terms rows and L'annonce.** In the terms section, add before the *Signé le* row:
  `<div class="review__item" hidden data-terms-requested><dt class="review__term">Envoyé le</dt>
  <dd class="review__value"><span data-requested-at></span></dd></div>` and
  `<div class="review__item" hidden data-terms-deadline><dt class="review__term">À signer avant le</dt>
  <dd class="review__value"><strong data-signature-deadline></strong></dd></div>`. Add the *L'annonce* section with the
  approved prototype's markup: heading `L'annonce` (`id="listing-title"`), one `btn btn--secondary btn--compact`
  action `[data-listing-action]`, the creation `[data-listing-create-form]` with `[data-listing-create]`
  (*Créer l'annonce*), the `[data-listing-empty]` sentence (*Aucune annonce : créez-la pour proposer le bien aux
  clients.*), and the card `[data-listing-card]`: `[data-listing-hero]` (an `<img>`) and
  `[data-listing-hero-placeholder]` (*Aucune photo*), `[data-listing-number]` (a link), `[data-listing-status-tag]`
  and `[data-listing-title]`.
- [ ] **Step 4: Mirror it in the page script.** In `partner-central.js`: delete `renderPendingVisit()` and its call;
  in `renderMandate` keep the `CLOSED` / `CANCELLED` alerts but remove the `[data-panel]` toggle for the three
  removed statuses (iterate only the two alerts, or drop the loop and toggle the two blocks directly);
  `renderMandateStats` now fills the line under the steps (same gate: a search with matches and a pool); extend
  `renderTerms` so `[data-terms-requested]` and `[data-terms-deadline]` show only for `PENDING_APPROVAL`, filled from
  `state.requestedAt` and `signatureDeadline(state)` with the `(dépassé)` suffix when past; rewrite `renderListing` to
  fill the card from `cardListingOf(id)` — the hero `listing.photos[0].src` (placeholder when the listing has none or
  can't be read), `Annonce n° <id>` linked to `listing.html?id=`, the tag from `listingTag(listing)`, the title
  (`listingOf(id).title` without its `Annonce · ` prefix) only for `PUBLISHED`, and the action *Modifier l'annonce*
  for `DRAFT`, *Voir l'annonce* otherwise; the create control shows only with no listing. Fill the activity line under
  the steps from `statsSummary(id, true)`.
- [ ] **Step 5: Record it.** Add a #632 row to `v2/README.md` in its table style: the order, the two activity lines,
  the removed panels, the terms' dates, *L'annonce*'s states, the `.section-note` ink fix, the #630 baseline kept.
- [ ] **Step 6: Render check.** Serve `src/main/html/v2/` with `python3 -m http.server` and open
  `mandate.html?id=201`, `mandate.html?id=203&listing=published`, `mandate.html?id=203` (no listing) and a draft
  listing at 390, 768 and 1440 px, with JavaScript on and off; the order, the lines, the terms rows and the card
  match the approved prototype, and the page has no horizontal scroll.

---

### Task 2: L'annonce — the view, the controller read, the section and its CSS

A signed listing mandate gets its own section under *Termes du contrat*: the creation control and one sentence
before a listing exists, then one card with its hero, its number, its tag and, once published, its title. The listing's
activity line moves out of the old block to directly under the steps. The old listing block is removed from the
approved panel; the other panels stay until Task 4.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt`
  (the `MandateListingView` declaration)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/PublishedListingViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `Listing` (`heroImageId`, `status`, `underOffer`, `propertyType`, `neighborhoodId`, `cityId`),
  `List<ListingImage>?` (null = the read failed), `Map<Long, Location>` from the controller's `locations(...)`,
  `ListingRules.listed`, `ListingRules.editable`, `ListingRules.tag(listing, underOffer)`,
  `PublishedListingViews.photos`, `ListingViews.title(listing, place)`.
- Produces:
  - `MandateListingView(createUrl: String, card: MandateListingCardView? = null)`.
  - `MandateListingCardView(url: String, number: String, tag: ListingRules.Tag?, title: String?, photo:
    GalleryPhotoView?, photoPlaceholder: String, action: String)`.
  - `ListingViews.forMandate(mandate: Mandate, listingId: Long?, listing: Listing?, locations: Map<Long, Location>,
    images: List<ListingImage>?): MandateListingView?` (null unless `MandateRules.listed(mandate)`).
  - `ListingViews.summaryTitle(listing: Listing, place: String?): String` — the shipped title without `Annonce · `.
  - `PublishedListingViews.hero(listing: Listing, images: List<ListingImage>?): GalleryPhotoView?`.
  - Model attributes `mandateListing` (the view) and `listingStats` (`ListingStatsView?`, the line under the steps).

- [ ] **Step 1: Write the failing `ListingViewsTest` cases.** Replace the `mandate - …` tests with the new view:
  `mandate - no listing yet` (`createUrl = "/mandates/203/listing"`, `card == null`); `mandate - draft` (card
  `url = "/listings/501"`, `number = "Annonce n° 501"`, `tag = ListingRules.Tag("Brouillon", "info")`, `title == null`,
  `photo == null`, `photoPlaceholder = "Aucune photo"`, `action = "Modifier l'annonce"`); `mandate - sent`
  (tag *En vérification*, `action = "Voir l'annonce"`); `mandate - published` (title `"Appartement, Bonapriso"`,
  `photo?.url` the first image's, `action = "Voir l'annonce"`); `mandate - published under offer`
  (`tag.label == "Sous offre"`); `mandate - listing unavailable` (listing null: `tag == null`, title null,
  `photoPlaceholder = "Photo indisponible"`, `action = "Voir l'annonce"`); `mandate - images unavailable` (listing
  loaded, `images = null`: `photo == null`, `photoPlaceholder = "Photo indisponible"`);
  `mandate - none for a search or before approval` (unchanged assertions). Keep `line - card of a landlord's signed
  mandate` as it is. Use `ProfileFixtures.BONAPRISO`/`DOUALA` through a locations map for the title's place.
- [ ] **Step 2: Run them and watch them fail.** `cd modules/ndopify-partner-central && mvn -Pfast test
  -Dtest='ListingViewsTest'` — fail on the old `MandateListingView` shape.
- [ ] **Step 3: Implement the view and the composition.** In `ListingView.kt` replace `MandateListingView` with the
  two data classes of the Interfaces block, with KDocs. In `ListingViews.kt`: extract
  `private fun place(listing: Listing?, locations: Map<Long, Location>): String?` (neighbourhood name, else the city's)
  and use it in `of()`'s `title(listing, place)`; add `fun summaryTitle(listing, place)` =
  `title(listing, place).removePrefix(TITLE_PREFIX)`; rewrite `forMandate` with the new signature: `listingId == null`
  → `MandateListingView(createUrl)`; else a card with `url = "/listings/$listingId"`,
  `number = "Annonce n° $listingId"`, `tag = listing?.let { ListingRules.tag(it, underOffer = it.underOffer) }`,
  `title = listing?.takeIf { it.status == ListingStatus.PUBLISHED }?.let { summaryTitle(it, place(it, locations)) }`,
  `photo = listing?.let { PublishedListingViews.hero(it, images) }`,
  `photoPlaceholder = if (listing == null || images == null) "Photo indisponible" else "Aucune photo"`,
  `action = if (listing != null && ListingRules.editable(listing)) "Modifier l'annonce" else "Voir l'annonce"`.
  In `PublishedListingViews.kt` add `fun hero(listing, images)` = `photos(listing, images).firstOrNull()` and state
  in its KDoc that the listing page and the mandate card share the hero rule.
- [ ] **Step 4: Run the view tests.** `mvn -Pfast test -Dtest='ListingViewsTest'` — PASS.
- [ ] **Step 5: Write the failing controller and template tests.** In `MandateControllerTest`: `approved landlord -
  listing` asserts `card.action == "Modifier l'annonce"` and `card.url == "/listings/501"`; the three `view.stats`
  assertions become `(model(result)["listingStats"] as ListingStatsView).label` (null for `interest unavailable`),
  and `ListingStatsView` gains its import; add `approved landlord - the
  listing's images are read` (`verify(listingClient).images(501)`) and `approved landlord - a failed images read keeps
  the card` (`doThrow(ResourceAccessException("down")).whenever(listingClient).images(501)`, then
  `card.photoPlaceholder == "Photo indisponible"`); `a search mandate never reads the images`
  (`verify(listingClient, never()).images(any())`). In `MandateTemplateTest`, rewrite the listing tests to the new
  section: `approved - landlord without listing` (`[data-listing-section]`, `[data-listing-empty]` text, the create
  form's action/method/button, no `[data-listing-card]`); `approved - landlord with listing`
  (`[data-listing-card]`, number text and href, tag class/text, `[data-listing-action]` *Modifier l'annonce* with
  `btn btn--secondary btn--compact`, no `[data-listing-title]`, placeholder *Aucune photo*); `… published - the card`
  (title `Appartement, Bonapriso`, tag *Publiée*, action *Voir l'annonce*); `… published - activity`
  (`[data-listing-stats]` directly after `[data-step-summary]`, outside `[data-panel]`); `… not published - no
  activity line`; `approved - search has no listing` (no `[data-listing-section]`); add `… images unavailable - the
  placeholder, the section kept`.
- [ ] **Step 6: Run them and watch them fail** — `mvn -Pfast test -Dtest='MandateControllerTest,MandateTemplateTest'`.
- [ ] **Step 7: Implement the controller and the template.** In `MandateController`, after `listing` is loaded:
  `val listingImages = if (listing != null && MandateRules.listed(mandate)) lookup("images of listing ${listing.id}")
  { listingClient.images(listing.id) } else null`; pass `locations` and `listingImages` to `forMandate`, drop its
  `stats` argument, and add `model.addAttribute("listingStats", listingStats)`. In `templates/mandate.html`: delete the
  old `div.mandate-listing` block from the approved panel; add the activity line
  `<p class="listing-stats" th:if="${listingStats != null}" data-listing-stats>` with the chart icon, its visually
  hidden *Activité de l'annonce :* label and `<span th:text="${listingStats.label}">`, placed after
  `[data-step-summary]`; add the *L'annonce* section after the terms section exactly as the approved prototype draws
  it — `th:if="${mandateListing != null}"`, heading `L'annonce`, the create form or the `btn--secondary btn--compact`
  action with `th:text="${ml.card.action}"`, the `.assignments__empty` sentence when `card == null`, and the card with
  the hero `<img th:src>`/`th:srcset`/`th:width`/`th:height`/`th:alt` from the photo or the placeholder (the inline
  house icon, the text from `photoPlaceholder`), the linked number and the tag (`status-tag--${tag.style}`), and the
  title only when non-null. Add the `.listing-summary*` rules and the `.section-note` ink colour to `home.css` from the
  approved prototype (Step 1 of Task 1 lists the declarations), and remove the now-dead `.mandate-listing` /
  `.mandate-listing__status` selectors from `home.css` and `.mandate-listing > * + *` from `listing.css`, keeping the
  shared `.mandate-card__listing` rules.
- [ ] **Step 8: Run the tests.** `mvn -Pfast test -Dtest='ListingViewsTest,MandateControllerTest,MandateTemplateTest'`
  — PASS.
- [ ] **Step 9: Commit.**

```bash
git add modules/ndopify-partner-central
git commit -m "feat(npc): give a listing mandate its own L'annonce section" -m "Refs #632"
```

---

### Task 3: The contract's dates in Termes du contrat

While `PENDING_APPROVAL`, the terms carry *Envoyé le* and *À signer avant le* (with the *dépassé* marker); the signed
date and validity stay where they are.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `MandateView.status`, `.requestedAt`, `.signatureDeadline`, `.deadlinePassed`, all already built by
  `MandateViews` (`MandateRules.requestedAt`, `signatureDeadline`).
- Produces: two `.review__item` rows inside `[data-terms-section]`'s `dl.review--reference`, rendered only when
  `m.status.name() == 'PENDING_APPROVAL'` and the date is non-null, the deadline in a `<strong
  data-signature-deadline>` reading `<date>` or `<date> (dépassé)`.

- [ ] **Step 1: Write the failing tests.** In `MandateTemplateTest`: `pending approval` asserts the terms section
  contains `Envoyé le` with `15 oct. 2026` and `À signer avant le` with `22 oct. 2026` (the panel stays until
  Task 4, so it still carries them too);
  `pending approval - deadline passed` asserts `[data-terms-section] [data-signature-deadline]` reads
  `22 oct. 2026 (dépassé)`; `contract terms - duration and no fee` asserts no `Envoyé le` / `À signer avant le` on a
  non-pending contract; `approved` asserts the terms carry `Signé le` / `Valable jusqu'au` and no `Envoyé le`;
  `assigned - the terms preview the send page's defaults` asserts neither row.
- [ ] **Step 2: Run them and watch them fail.** `mvn -Pfast test -Dtest='MandateTemplateTest'`.
- [ ] **Step 3: Add the rows.** In `templates/mandate.html`'s terms `dl`, after the *Frais de visite* row and before
  *Signé le*:
  `<div class="review__item" th:if="${m.status.name() == 'PENDING_APPROVAL' and m.requestedAt != null}">
  <dt class="review__term">Envoyé le</dt><dd class="review__value" data-terms-requested-at
  th:text="${m.requestedAt}">15 oct. 2026</dd></div>` and
  `<div class="review__item" th:if="${m.status.name() == 'PENDING_APPROVAL' and m.signatureDeadline != null}">
  <dt class="review__term">À signer avant le</dt><dd class="review__value"><strong data-signature-deadline
  th:text="${m.deadlinePassed} ? |${m.signatureDeadline} (dépassé)| : ${m.signatureDeadline}">22 oct. 2026</strong>
  </dd></div>`. Update the terms block comment.
- [ ] **Step 4: Run the tests.** `mvn -Pfast test -Dtest='MandateTemplateTest'` — PASS.
- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central
git commit -m "feat(npc): move the contract's dates into the mandate's terms" -m "Refs #632"
```

---

### Task 4: The status panels go — the search activity moves under the steps

No `.mandate-panel[data-panel]` remains for an active status; the search's activity line takes the place the listing's
took under the steps; the pending-visit shortcut and *Et ensuite ?* are gone, and the controller stops building
`PendingVisit`. The *Sous offre*, closed and cancelled alerts stay.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt`
- Delete: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/PendingVisit.kt`
- Delete: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/PendingVisitTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt`

**Interfaces:**
- Consumes: `MandateView.status`, `searchStats` (`SearchStatsView.shown`), the `visits`/`offers` reads already in
  `MandateController.render`, `VisitCards` (unchanged).
- Produces: `MandateView.nextStepHint` and `PendingVisit`/`PendingVisitView` are gone; the model no longer has
  `pendingVisit`; `.search-stats` renders after `.mandate-steps__summary` with
  `th:if="${searchStats != null and searchStats.shown}"`.

- [ ] **Step 1: Write the failing template tests.** In `MandateTemplateTest`: `pending approval` drops the
  `[data-panel]` block and asserts instead that `page.select("[data-panel]")` holds no `ASSIGNED`, `PENDING_APPROVAL`
  or `APPROVED`, that `[data-search-stats]` is absent (not signed) and that `[data-mandate-pending-visit]` is absent;
  `assigned` asserts no panel and keeps the terms and the send link; `approved` asserts no panel, no *Et ensuite ?*
  (`assertFalse(page.text().contains("Et ensuite"))`), the terms' *Signé le* / *Valable jusqu'au* and no
  `[data-mandate-pending-visit]`; every other `[data-mandate-pending-visit]` assertion (`visits - a requested visit
  stays in its match card`, `visits - confirmed`, the listing tests) goes; delete `pending approval - no request date`
  and the two next-hint tests (`a sale's
  next hint …`, `a rental's next hint …`); `no requested visit - no pending callout` and `not a search - no pending
  visit` become one test `no pending visit shortcut anywhere` asserting `assertNull(page.selectFirst(
  "[data-mandate-pending-visit]"))` for a search with a requested visit and for a listing; `matches - activity line with
  completed visits`, `… with offers` and `… with visits but no pool` assert `[data-search-stats]` is a sibling of
  `[data-mandate-steps]` in `[data-mandate]` (not inside a panel) and keep the label assertions; the test at the old
  `[data-panel=APPROVED] [data-search-stats]` query is rewritten to `[data-search-stats]`; `a search under offer has
  no activity line` (`APPROVED.copy(status = UNDER_OFFER)`) and `matches - empty` assert
  `page.selectFirst("[data-search-stats]")` is null.
- [ ] **Step 2: Run them and watch them fail.** `mvn -Pfast test -Dtest='MandateTemplateTest'`.
- [ ] **Step 3: Remove the panels and the pending visit.** In `templates/mandate.html`, delete the three
  `.mandate-panel[data-panel]` blocks (`ASSIGNED`, `PENDING_APPROVAL`, `APPROVED`) with their details, the
  `.mandate-pending` link and the *Et ensuite ?* block; keep the `CLOSED` / `CANCELLED` alerts and the under-offer
  alert. Move the `.search-stats` paragraph to directly after `.mandate-steps__summary` (before the alerts). In
  `MandateController.render`, delete the `pendingVisit` declarations, both `PendingVisit.of` blocks, the
  `model.addAttribute("pendingVisit", …)` and the three `PendingVisit*` imports; delete `PendingVisit.kt` and
  `PendingVisitTest.kt`. In `MandateView.kt` delete `nextStepHint`; in `MandateViews.kt` delete its `when` block's
  assignment; update the controller's and the template's KDocs/comments that name the approved panel or the pending
  callout.
- [ ] **Step 4: Update the controller and view tests.** `MandateControllerTest`: delete every `pendingVisit`
  assertion and the import; `a requested visit …` (line 412) keeps its visit assertions only. `MandateViewsTest`:
  delete the four `nextStepHint` assertions.
- [ ] **Step 5: Run the tests.** `mvn -Pfast test -Dtest='MandateTemplateTest,MandateControllerTest,MandateViewsTest,MandateVisitTemplateTest'`
  — PASS.
- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-partner-central
git commit -m "feat(npc): drop the mandate page's status panels" -m "Refs #632"
```

---

### Task 5: Suivi des correspondances above the terms, no matches intro

The section order becomes the approved one: the two *Suivi des correspondances* sections before *Termes du contrat*,
the closed listing's *Offres reçues* still after the terms, and the search section has no `.matches__intro`.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchView.kt` (only if
  `MatchSectionView.summary` still exists, see Step 3)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViewsTest.kt` (only
  if Step 3 applies)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css` (only if Step 3 applies)

**Interfaces:**
- Consumes: `matchSection` (`MatchSectionView.matches`, `.groups`, `.outcomes`), `listingProposals`
  (`ProposalsView.rows`, `.groups`, `.outcomes`), `receivedOfferSection` (CLOSED listing), all unchanged.
- Produces: the rendered order `#matches-title` / `#proposals-title` → `#terms-title` → `#listing-title` →
  *Offres reçues* → co-brokerage → ownership → documents → criteria → end; no `[data-matches-summary]` paragraph.

- [ ] **Step 1: Write the failing order test.** In `MandateTemplateTest` add `Suivi des correspondances comes before
  the terms`: with `withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201))` and `APPROVED`,
  `page.select("#matches-title, #terms-title").map { it.id() }` equals
  `listOf("matches-title", "terms-title")`; and `a listing's Suivi sits between its activity and its terms`:
  `publishedListing()` then `page.select("#proposals-title, #terms-title, #listing-title").map { it.id() }` equals
  `listOf("proposals-title", "terms-title", "listing-title")`. Rewrite `the section is Suivi des correspondances
  without an intro paragraph`: assert `#matches-title` is *Suivi des correspondances*, `section.selectFirst(
  "[data-matches-summary]")` is null, and the group heading carries its count.
- [ ] **Step 2: Run them and watch them fail.** `mvn -Pfast test -Dtest='MandateTemplateTest'`.
- [ ] **Step 3: Move the blocks.** In `templates/mandate.html`, move the `data-matches-section` block and the
  `data-listing-proposals` block above the terms section, and keep `receivedOfferSection` after the terms (the DOM
  becomes proposals, matches, terms, *L'annonce*, `receivedOfferSection`, co-brokerage, ownership, documents,
  criteria, end — so the closed listing still reads terms, *Offres reçues*, co-brokerage). Delete the
  `.matches__intro` paragraph. `MatchSectionView.summary` and the `.matches__intro` rule in `offers.css` belong to
  #630's plan (Ready): if they are still present when this task runs, delete the getter with its `MatchViewsTest`
  assertions and the CSS rule, and note it in the commit; if #630 already landed, leave them out.
- [ ] **Step 4: Run the tests.** `mvn -Pfast test -Dtest='MandateTemplateTest,MatchViewsTest'` — PASS.
- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central
git commit -m "feat(npc): lead the mandate page with Suivi des correspondances" -m "Refs #632"
```

---

### Task 6: Dead rules, documentation and the full verification

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/listing.css`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (comments)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
  (KDoc)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt` (KDoc)

**Interfaces:**
- Consumes: everything the previous tasks produced.
- Produces: no rule or declaration without a caller; the module builds and its coverage gate passes.

- [ ] **Step 1: Grep the dead names.** `grep -rn "mandate-pending\|matches__intro\|mandate-listing\|nextStepHint\|
  pendingVisit\|PendingVisit" modules/ndopify-partner-central/src` prints nothing outside the v2 prototype and this
  plan's history; remove what it finds (the CSS rules named in Task 2's Step 7 are already gone — verify).
- [ ] **Step 2: Update the documentation.** The template's header comment (the page's order, the panels gone, the
  listing card, the terms' dates) and `MandateController`'s class KDoc (no pending callout, the listing card and its
  images read, the activity lines) say what is true after the change; `ListingViews.forMandate`'s KDoc names the card
  and the hero rule. No `CLAUDE.md` edit.
- [ ] **Step 3: Run the module's full verification.** `cd modules/ndopify-partner-central && mvn verify` — ktlint,
  every test, the JaCoCo gate and `page-script-tests` pass. Fix a failure before committing; never lower the gate.
- [ ] **Step 4: Commit.**

```bash
git add modules/ndopify-partner-central
git commit -m "chore(npc): prune the mandate page's dead rules and docs" -m "Refs #632"
```

---

## Self-review

- **Spec coverage:** AC-1 → Task 5; AC-2 → Task 2 (listing line) and Task 4 (search line); AC-3 → Task 4; AC-4 →
  Task 5; AC-5, AC-6, AC-7, AC-8 → Task 2; AC-9 → Task 3; AC-10 → Task 1, every task's tests and Task 6's `mvn
  verify`. The `.section-note` ink fix is Task 2's Step 7 and Task 1's Step 1.
- **Interfaces:** `forMandate`'s new signature is consumed by Task 2's controller step only; `summaryTitle` and
  `hero` are named once and used once; the template's data hooks match Task 2's tests.
- **Overlap with #630:** the summary line and `MatchSectionView.summary` are #630's plan; Task 5 removes them only if
  still present, so whichever story lands second finds its part done and keeps its own test green.
- **Proportion:** the plan names the decisions (signatures, copy, selectors, test names) and leaves the bodies to the
  implementer; the v2 task points at the approved markup instead of transcribing it.
