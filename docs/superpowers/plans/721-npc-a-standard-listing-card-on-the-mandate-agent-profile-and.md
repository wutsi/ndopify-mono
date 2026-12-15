# #721 A standard listing card on the mandate, agent profile and visit pages — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Partner Central renders a listing as one shared *Listing card* (`fragments/listing-card.html`, `.listing-card`) on the mandate page (*L'annonce*), the agent profile (*Ses annonces*) and the visit page. Each card is one link with a photo, a title, facts, a price, *Meublé* and a badge for any status except *Publiée*.

**Architecture:** One view model (`ListingCardView`) built by one `object ListingCards` in `ui/listing/`, from a `Listing` (mandate and visit pages) or a `ListingSummary` (agent profile). One Thymeleaf fragment renders it, and one CSS block styles it. It is ported from the approved prototype. The three pages drop their own card markup, view classes and CSS. `ListingSummary` gains an optional `underOffer` field so the agent profile can show *Sous offre*.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, esbuild-bundled CSS, JUnit + `kotlin.test` + mockito-kotlin, MockMvc/standalone and real-Thymeleaf template tests.

**Spec:** story [#721](https://github.com/wutsi/ndopify-mono/issues/721) (enriched body, acceptance criteria 1–15, assumptions). Approved prototype, revision 2 (on `main`):
- [`v2/mandate.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/mandate.html), [`v2/agent.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/agent.html), [`v2/visit.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/visit.html)
- [`v2/assets/css/partner-central.css`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/css/partner-central.css) (the `Listing card (#721)` block)
- the rule: [`components.md#listing-card`](https://github.com/wutsi/ndopify-mono/blob/main/docs/references/design/components.md#listing-card)

The design docs (`components.md`, `DESIGN.md` index row) are already on `main`, so this plan does not edit them.

## Global Constraints

- **BIND-1:** follow [`AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/AGENTS.md) and the [partner-central `AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/AGENTS.md). Fragments are included, never copied. Every page works without JavaScript. Amounts go through `TenantFormatter` (`compactMoney`), never "FCFA" hard-coded. Tests use `kotlin.test` assertions and mockito-kotlin.
- **DRY-1 / DRY-4:** one view model, one builder, one fragment and one CSS block for the three pages. The title rule lives once in `ListingCards.title` (the short type, then the neighbourhood else the city, joined by ", "); the listing page's `ListingViews.title` keeps its *Annonce ·* prefix by delegating to it. The facts are the `FactView` icons of `fragments/listing-facts`.
- **SOC-1:** labels, tones and the badge rule live in `ListingRules` / `ListingCards`, never in a template (DESIGN.md › Status badges).
- **API-3 / DATA-3:** `ListingSummary.underOffer: Boolean = false` is added and optional, and is wire-compatible (AGENTS.md › DTO changes). Nothing is removed from a DTO.
- **WEB-1 / A11Y-4:** one link per card, with the visually hidden `, annonce n° <id>` suffix inside it. The photo is decorative (`alt=""`). The focus ring is on the card (`:has()`), and the link keeps its own ring without `:has()`.
- **TDD-2:** each task's test is written first and fails before its code.
- **YAGNI-1:** no `ndopify-web` change, no match-card change, no *Mes mandats* line change.
- **KISS-1:** the visit page's images read is a plain secondary `lookup`, the same as its listing read.
- **TEN-2:** no new tenant handling. The new images read goes through `NdListingClient`, which already carries the `X-Tenant-ID` / `Authorization` interceptors.
- **DOC-3:** KDoc on `ListingCardView` / `ListingCards` states the badge, *Meublé* and unavailable rules. Update the template header comments in `mandate.html`, `agent.html` and `visit.html` that describe the old card.
- **Copy (French, verbatim):** `Aucune photo`, `Photo indisponible`, `Annonce` (unavailable title), `Meublé`, ` / mois`, `, annonce n° <id>` (the `n°` followed by a non-breaking space), `Modifier l'annonce`.

## Review Focus

1. **A sale listing that is `FULLY_FURNISHED`** (a legacy row) must not show *Meublé*. Pinned in Task 2 (`furnished is false for a sale`).
2. **A published listing whose mandate is under offer, seen through a `ListingSummary`.** Before this change the summary did not carry the flag, so the agent profile could silently show no badge. Pinned in Task 1 (mapper + endpoint) and Task 5 (template).
3. **The visit page when the listing read succeeds but the images read fails.** The page must render the card with *Photo indisponible*, never fail it and never show a broken `<img>`. Pinned in Task 6.
4. **CSS source order.** The card block sits in `partner-central.css`, which bundles before `listing.css`, so `.listing-card .listing-facts{…border:0…}` must out-specify `.listing-facts`. Pinned in BundledAssetsTest (Task 3), the same way as the #580 lesson.
5. **Dead leftovers.** No `.listing-summary`, `.agent-listing` or `.visit-listing` rule, class or `data-listing-number` / `data-listing-action` "Voir l'annonce" assertion may survive, and no unused import either (MEMORY #520, #629). Task 2 replaces `PublishedListingViews.hero(listing, images)` with `hero(heroImageId, images)` instead of overloading it, and Task 4 deletes `ListingViews.summaryTitle` and `PublishedListingViews.cardFacts` once `forMandate` stops calling them (YAGNI-2). Task 7 greps for them.

---

### Task 1: `ListingSummary.underOffer` (dto + server)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/listing/dto/ListingSummary.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/mapper/ListingMapper.kt` (`toListingSummary`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/mapper/ListingMapperTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/SearchListingEndpointTest.kt`

**Interfaces:**
- Produces: `ListingSummary.underOffer: Boolean = false`. It is true when the listing's mandate is `MandateStatus.UNDER_OFFER`, which is the rule `toListing` already applies.

- [ ] **Step 1: Write the failing tests.**
  - `ListingMapperTest`: add ``fun `toListingSummary maps the mandate's under-offer state`()``, mirroring the existing `toListing` test. A mandate in `UNDER_OFFER` gives `assertTrue(summary.underOffer)`; `APPROVED` gives `assertFalse(summary.underOffer)`.
  - `SearchListingEndpointTest`: in a search returning a PUBLISHED listing whose mandate is `UNDER_OFFER` (add or reuse a fixture row in the test's SQL), assert `underOffer == true` on that row and `false` on another.
- [ ] **Step 2: Run the tests and see them fail.** Run `cd modules/ndopify-server && mvn -Pfast test -Dtest='ListingMapperTest,SearchListingEndpointTest'`. Expected: compile failure, because `underOffer` is unknown.
- [ ] **Step 3: Implement.** Add the field to the DTO, after `status`, with KDoc: `/** The listing's mandate is under offer (#721): a PUBLISHED listing then reads *Sous offre*. */`. Map it in `toListingSummary` as `entity.mandate.status == MandateStatus.UNDER_OFFER`. The `@OneToOne` mandate is already loaded for `leaseTerm`, so there is no extra query.
- [ ] **Step 4: Run the tests and see them pass** (same command).
- [ ] **Step 5: Commit** with `feat(listing): carry the under-offer state on the listing summary` and `Refs #721`.

### Task 2: `ListingCardView` and `ListingCards` (npc)

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingCardView.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingCards.kt`
- Modify: `.../npc/ui/listing/ListingRules.kt` (add `cardTag`)
- Modify: `.../npc/ui/listing/PublishedListingViews.kt` (replace `hero(listing, images)` with `hero(heroImageId, images)`, updating its one caller in `forMandate`; remove `cardFacts` once Task 4 stops using it)
- Modify: `.../npc/ui/listing/ListingViews.kt` (`title` delegates to `ListingCards.title`; `summaryTitle` is left for Task 4 to delete)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingCardsTest.kt` (create)

**Interfaces:**
- Consumes: `ListingSummary.underOffer` (Task 1).
- Produces:

```kotlin
/** One listing as the shared Listing card (#721, DESIGN.md › Listing card): the fragment `fragments/listing-card`. */
data class ListingCardView(
    val url: String,
    /** The generated title, "Appartement, Bonapriso"; "Annonce" when the listing couldn't be read. */
    val title: String,
    /** The link's visually hidden suffix: ", annonce n° 501" (non-breaking space after n°). */
    val numberSuffix: String,
    /** Null: no photo, or the images/listing couldn't be read; [photoPlaceholder] then says which. */
    val photo: GalleryPhotoView?,
    val photoPlaceholder: String,
    /** Rooms, bathrooms, area, as stated; never furnishing or parking. */
    val facts: List<FactView> = emptyList(),
    /** "235K FCFA", the compact amount; null without a price or when unavailable. */
    val amount: String? = null,
    /** " / mois" on a monthly rental, else null. */
    val period: String? = null,
    val furnished: Boolean = false,
    /** Null for a PUBLISHED listing (not under offer) and when unavailable. */
    val tag: ListingRules.Tag? = null,
)

object ListingCards {
    fun of(listing: Listing, url: String, place: String?, images: List<ListingImage>?, formatter: TenantFormatter): ListingCardView
    fun of(summary: ListingSummary, url: String, place: String?, images: List<ListingImage>?, formatter: TenantFormatter): ListingCardView
    fun unavailable(listingId: Long, url: String): ListingCardView
    /** "Appartement, Bonapriso": the short type (else "Bien"), then [place]. */
    fun title(type: PropertyType?, place: String?): String
}

// ListingRules
fun cardTag(listing: Listing): Tag?          // tag(listing, underOffer = listing.underOffer), null when it is PUBLISHED_TAG
fun cardTag(summary: ListingSummary): Tag?   // UNDER_OFFER_TAG when PUBLISHED && underOffer, else tag(status); null for PUBLISHED_TAG

// PublishedListingViews
fun hero(heroImageId: Long?, images: List<ListingImage>?): GalleryPhotoView?  // replaces the listing overload; forMandate passes listing.heroImageId until Task 4
```

- [ ] **Step 1: Write the failing tests in `ListingCardsTest`.** Use `ListingFixtures` and the formatter `ListingViewsTest` builds.
  - `title is the short type and the place`: `assertEquals("Appartement, Bonapriso", ListingCards.title(PropertyType.APARTMENT, "Bonapriso"))`. Also `assertEquals("Bien", ListingCards.title(null, null))`.
  - `a draft has its generated title and the Brouillon badge`: a DRAFT `Listing` gives `title == "Appartement, Bonapriso"` and `tag?.label == "Brouillon"`.
  - `a published listing has no badge`: PUBLISHED with `underOffer=false` gives `assertNull(card.tag)`.
  - `a published listing under offer reads Sous offre`: for both the `Listing` and the `ListingSummary` overload, `tag?.label == "Sous offre"` and `tag?.style == "success"`.
  - `every other status keeps its badge`: `SENT` gives "En vérification", `VERIFIED` "Vérifiée", `RENTED` "Fermée", and a DRAFT with a rejection errorCode "À corriger".
  - `rental price is compact with the period`: price 235000 XAF MONTHLY gives `amount == formatter.compactMoney(235000, "XAF")` and `period == " / mois"`.
  - `sale price has no period`: periodicity NONE gives `assertNull(card.period)`.
  - `furnished only for a furnished rental`: `FULLY_FURNISHED` RENTAL is true, `UNFURNISHED` is false, and `furnished is false for a sale` (SALE + `FULLY_FURNISHED`).
  - `facts are rooms, bathrooms and area only`: rooms 2, bathrooms 1, area 80, parkings 1, `FULLY_FURNISHED` gives icons `listOf("bed", "bath", "area")`.
  - `number suffix`: `assertEquals(", annonce n°\u00A0501", card.numberSuffix)`.
  - `photo placeholder`: images `null` gives `photo == null` and "Photo indisponible"; images empty gives "Aucune photo"; an image with id == heroImageId gives `photo?.url` equal to its 960 variant.
  - `unavailable`: `ListingCards.unavailable(501, "/listings/501")` gives `title == "Annonce"`, "Photo indisponible", empty facts, null amount/tag and `furnished == false`.
- [ ] **Step 2: Run the tests and see them fail.** Run `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest='ListingCardsTest'`. Expected: compilation failure.
- [ ] **Step 3: Implement** the signatures above.
  - Amount and period: build them from `formatter.compactMoney(price, currency)`, with `" / mois"` only for `PeriodicityType.MONTHLY`. Never split `MandateLabels.price`'s string.
  - Facts: share one private builder over `(rooms, bathrooms, area)` with the wording of `PublishedListingViews.facts` (`plural`, `formatter.count(area) + " m²"`).
  - Furnished: `furnitureType == FULLY_FURNISHED && listingType != SALE`.
  - Make `ListingViews.title` use `TITLE_PREFIX + ListingCards.title(listing.propertyType, place)` so the listing page and the card cannot drift. Leave `ListingViews.summaryTitle` delegating through `title` for now; its only caller is `forMandate`, which Task 4 replaces, so Task 4 deletes it.
  - Replace `PublishedListingViews.hero(listing, images)` with `hero(heroImageId, images)` — delete the listing overload rather than keeping one — and point its only caller, `ListingViews.forMandate`, at `hero(it.heroImageId, images)` until Task 4 replaces that function.
- [ ] **Step 4: Run the tests and see them pass.** Then run `-Dtest='ListingViewsTest,PublishedListingViewsTest'` to see no regression.
- [ ] **Step 5: Commit** with `feat(listing): add the shared listing card view` and `Refs #721`.

### Task 3: The fragment and the CSS port (npc)

**Files:**
- Create: `modules/ndopify-partner-central/src/main/resources/templates/fragments/listing-card.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/partner-central.css` (append the block)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css` (remove `.listing-summary*`), `agent.css` (remove `.agent-listing*`; keep `.agent-listings` only if the list still needs its spacing), `visit.css` (remove `.visit-listing*`). Mirror what the prototype's [home.css](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/css/home.css), [agent.css](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/css/agent.css) and [visit.css](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/css/visit.css) removed.
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt`

**Interfaces:**
- Consumes: `ListingCardView` (Task 2).
- Produces: `th:replace="~{fragments/listing-card :: card(${card}, ${heading})}"`. `heading` set to true renders the title as `<h3 class="listing-card__title">` (the mandate page and agent profile, under an `h2`); false renders a `<p>` (the visit page).
  Hooks: `data-listing-card`, `data-listing-link`, `data-listing-title`, `data-listing-number`, `data-listing-hero`, `data-listing-hero-placeholder`, `data-listing-hero-placeholder-text`, `data-listing-facts` (from `fragments/listing-facts`), `data-listing-aside`, `data-listing-amount`, `data-listing-furnished`, `data-listing-status-tag`.

- [ ] **Step 1: Write the failing BundledAssetsTest pins.** Name each non-obvious declaration the port must copy (MEMORY #580), in a new ``fun `the listing card is ported from the approved prototype`()``. Against the minified `app.min.css`:
  - `.listing-card{position:relative;display:grid;` with `padding:0` and `overflow:hidden` in the same rule.
  - `.listing-card__link:after{content:"";position:absolute;inset:0}` (match the minifier's output, as the other pins do).
  - `.listing-card:has(.listing-card__link:focus-visible){outline:2px solid`
  - `.listing-card__media{` contains `aspect-ratio:3/2`
  - `.listing-card__media img{` contains `object-fit:cover`
  - `.listing-card .listing-facts{` contains `border:0`
  - `.listing-card__price{white-space:nowrap}`
  - inside `@media (min-width:640px)`: `grid-template-columns:14rem minmax(0,1fr)` and `min-height:calc(14rem*2/3)`
  - `assertFalse` for `.listing-summary`, `.agent-listing{` and `.visit-listing`. Replace the existing `.listing-summary .listing-facts` assertion (line ~67) with the `.listing-card` one.
- [ ] **Step 2: Run it and see it fail.** Run `mvn -Pfast test -Dtest='BundledAssetsTest'` (the asset build runs in `generate-resources`).
- [ ] **Step 3: Port.**
  - Copy the prototype's whole `/* ---------- Listing card (#721 …) */` block verbatim to the end of `partner-central.css`, and remove the old rules listed above.
  - Write the fragment from the prototype's `mandate.html` card markup (the `<article class="listing-card">` with `__media`, `__body`, `__aside`):
    - the `<img>` with `th:src`, `th:srcset`, `sizes="(min-width: 640px) 14rem, 100vw"`, width/height and `alt=""`;
    - the placeholder with the house icon and `card.photoPlaceholder`;
    - the title link holding `<span data-listing-title>` and `<span class="visually-hidden" data-listing-number>`;
    - `<th:block th:replace="~{fragments/listing-facts :: facts(${card.facts})}">`;
    - the aside rendered only when `card.amount != null or card.furnished or card.tag != null`: a price `<p>` holding `<strong data-listing-amount>` and `card.period`, the *Meublé* `<p>` with the sofa (`furnished`) icon from `listing-facts.html`, and the `.status-tag status-tag--${tag.style}`.
  - Put a Thymeleaf `<!--/* */-->` header comment in the fragment naming its users and DESIGN.md › Listing card.
  - Update `fragments/listing-facts.html`'s header comment to name the card.
- [ ] **Step 4: Run it and see it pass** (same command).
- [ ] **Step 5: Commit** with `feat(npc): add the listing card fragment and styles` and `Refs #721`.

### Task 4: The mandate page's *L'annonce* (npc)

**Files:**
- Modify: `.../npc/ui/listing/ListingView.kt` (`MandateListingView`; delete `MandateListingCardView`)
- Modify: `.../npc/ui/listing/ListingViews.kt` (`forMandate`; delete the now-unused `summaryTitle`)
- Modify: `.../npc/ui/listing/PublishedListingViews.kt` (delete the now-unused `cardFacts`)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (the *L'annonce* section and the header comment, lines ~42–45 and ~664–715)
- Test: `.../npc/ui/listing/ListingViewsTest.kt` (the `mandate - …` tests, ~729–840), `.../npc/ui/listing/PublishedListingViewsTest.kt` (drop the `cardFacts` cases), `.../npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `ListingCards.of(listing, url, place, images, formatter)`, `ListingCards.unavailable`, and the fragment (Tasks 2–3).
- Produces: `data class MandateListingView(val createUrl: String, val card: ListingCardView? = null, val editUrl: String? = null)`. `editUrl` is `"/listings/$listingId"` only when `listing != null && ListingRules.editable(listing)` (a draft, *À corriger* included), else null.

- [ ] **Step 1: Write the failing tests.**
  - Rewrite the `ListingViewsTest` `mandate - …` cases against the new view:
    - draft: `card.title == "Appartement, Bonapriso"`, `card.tag?.label == "Brouillon"`, `editUrl == "/listings/501"`;
    - sent: `editUrl == null`, tag "En vérification";
    - published: `tag == null`, `editUrl == null`;
    - published under offer: "Sous offre";
    - listing unavailable: `card == ListingCards.unavailable(501, "/listings/501")`;
    - images unavailable: "Photo indisponible";
    - furnished: `card.furnished` true and no "furnished" icon in `card.facts`.
  - In `MandateTemplateTest`, replace the old-card assertions (`data-listing-number`, `data-listing-action` "Voir l'annonce", `.listing-summary`) with:
    - `[data-listing-card] a` has `size == 1` and `href == "/listings/501"`;
    - `[data-listing-number]` text is `", annonce n° 501"` and sits inside `.visually-hidden`;
    - the page text does not contain `"Annonce n°"` as visible text: `assertNull(doc.selectFirst(":not(.visually-hidden) > :containsOwn(Annonce n°)"))` or the equivalent own-text check;
    - draft: `[data-listing-action]` text is "Modifier l'annonce";
    - published: `assertNull(doc.selectFirst("[data-listing-action]"))`;
    - published: `assertNull(doc.selectFirst("[data-listing-status-tag]"))`;
    - under offer: badge "Sous offre";
    - `[data-listing-amount]` is the formatter's compact amount.
- [ ] **Step 2: Run the tests and see them fail.** Run `mvn -Pfast test -Dtest='ListingViewsTest,MandateTemplateTest,PublishedListingViewsTest'`.
- [ ] **Step 3: Implement.**
  - `forMandate` builds `ListingCards.of(listing, "/listings/$listingId", place(listing, locations), images, formatter)`, or `unavailable` when `listing == null`.
  - In the template, the section head keeps the create form and renders `<a … data-listing-action>Modifier l'annonce</a>` only when `ml.editUrl != null`. The card becomes `th:replace="~{fragments/listing-card :: card(${ml.card}, true)}"`.
  - Delete `MandateListingCardView`, `ListingViews.summaryTitle` (its only caller was `forMandate`), and `PublishedListingViews.cardFacts` (its only caller was `forMandate`), plus the `cardFacts` cases in `PublishedListingViewsTest`.
  - Update the KDoc on `MandateListingView`, on `forMandate` (it names `summaryTitle` and `PublishedListingViews.hero`), and the template comments.
- [ ] **Step 4: Run the tests and see them pass** (same command, then `-Dtest='Mandate*'`).
- [ ] **Step 5: Commit** with `feat(npc): the mandate's L'annonce is the listing card` and `Refs #721`.

### Task 5: The agent profile's *Ses annonces* (npc)

**Files:**
- Modify: `.../npc/ui/agent/AgentProfileView.kt` (`listings: List<ListingCardView>`), `AgentProfileViews.kt` (`card`), `AgentProfileRules.kt` (remove `listingTitle`, `listingPlace`, `listingFacts`, `listingPrice` if they have no other caller; keep `listingPlace` only if it is reused as the card's place, which it should not be, see Step 3)
- Delete: `.../npc/ui/agent/AgentListingCardView.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/agent.html`
- Test: `.../npc/ui/agent/AgentProfileRulesTest.kt` (drop the removed rules' cases), `AgentProfileViewsTest.kt`, `AgentProfileTemplateTest.kt`

**Interfaces:**
- Consumes: `ListingCards.of(summary, url, place, images, formatter)` (Task 2), the fragment (Task 3), `ListingSummary.underOffer` (Task 1).

- [ ] **Step 1: Write the failing tests.** In `AgentProfileTemplateTest`:
  - each `.agent-listings li` holds exactly one `[data-listing-card]` with exactly one `a`, whose `href` is `ListingRules.url(id, back)`;
  - the title is `"Appartement, Bonapriso"` (the neighbourhood; no separate place line);
  - a summary with `underOffer = true` shows `[data-listing-status-tag]` "Sous offre";
  - a plain published one shows no badge;
  - a furnished rental shows `[data-listing-furnished]`, and an unfurnished one or a sale does not;
  - a summary whose images are empty shows "Aucune photo";
  - `assertNull(doc.selectFirst(".agent-listing"))`.
- [ ] **Step 2: Run the tests and see them fail.** Run `mvn -Pfast test -Dtest='AgentProfile*'`.
- [ ] **Step 3: Implement.**
  - `card(...)` becomes `ListingCards.of(summary, ListingRules.url(summary.id, back), place, images[summary.id], formatter)`, where `place` is the neighbourhood's name, else the city's: the mandate card's rule, not `listingPlace`'s "Bonapriso, Douala".
  - The controller's `images()` returns `emptyList()` on failure, so a failed read shows "Aucune photo". That is accepted: the profile's existing behaviour stays.
  - In the template, render `<li th:each="card : ${profile.listings}"><th:block th:replace="~{fragments/listing-card :: card(${card}, true)}"/></li>`.
- [ ] **Step 4: Run the tests and see them pass** (same command).
- [ ] **Step 5: Commit** with `feat(npc): the agent profile's listings are listing cards` and `Refs #721`.

### Task 6: The visit page's listing (npc)

**Files:**
- Modify: `.../npc/ui/visit/VisitController.kt` (add the images read), `VisitViews.kt` (`of`: add the `images` parameter; remove `title` / `meta` if unused), `VisitPage.kt` (replace `listingTitle`, `listingMeta` and `listingUrl` with `listing: ListingCardView`; keep `listingId`)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/visit.html` (lines ~92–98 and the header comment)
- Test: `.../npc/ui/visit/VisitViewsTest.kt`, `VisitControllerTest.kt`, `VisitTemplateTest.kt`

**Interfaces:**
- Consumes: `ListingCards.of(listing, …)` and `ListingCards.unavailable` (Task 2), the fragment (Task 3), `NdListingClient.images(listingId): List<ListingImage>`.
- Produces: `VisitViews.of(visit, customer, listing, images: List<ListingImage>?, locations, now, tenant, formatter, listingAgent)`. Here `images` is null when the read failed or the listing is null.

- [ ] **Step 1: Write the failing tests.**
  - `VisitViewsTest` (replace the two `listingMeta` / `listingTitle` assertions):
    - `page.listing.url == "/listings/${visit.listingId}?match=${visit.matchId}"`;
    - the title is `"Appartement, Bonapriso"`;
    - `amount` is compact;
    - `listing == null` gives `page.listing == ListingCards.unavailable(visit.listingId, url)`.
  - `VisitControllerTest`: with `listingClient.images(id)` throwing `HttpServerErrorException`, the model's page has `listing.photoPlaceholder == "Photo indisponible"` and the view is `"visit"`. With the listing read failing, `images` is never called: `verify(listingClient, never()).images(any())`.
  - `VisitTemplateTest`:
    - `[data-listing-card]` has one `a`;
    - there is no `.visit-listing`;
    - the text has no visible "Annonce n°";
    - a PUBLISHED listing shows no `[data-listing-status-tag]`;
    - a furnished rental shows `[data-listing-furnished]`.
- [ ] **Step 2: Run the tests and see them fail.** Run `mvn -Pfast test -Dtest='Visit*'`.
- [ ] **Step 3: Implement.**
  - In the controller, after the listing read: `val images = listing?.let { lookup("images of listing ${visit.listingId} of visit $visitId") { listingClient.images(visit.listingId) } }`. Pass it to `VisitViews.of`.
  - Build the card with the place from the `locations` already looked up (the neighbourhood, else the city).
  - The template renders `th:replace="~{fragments/listing-card :: card(${p.listing}, false)}"` where `.visit-listing` was, always, because the card is never null.
  - Check `VisitTemplateTest`'s fixture through `ScriptFixtures.write`. If the visit page's script fixture covers this block, regenerate it via `mvn test` so `page-scripts.test.mjs` runs the new markup.
- [ ] **Step 4: Run the tests and see them pass** (same command).
- [ ] **Step 5: Commit** with `feat(npc): the visit page's listing is the listing card` and `Refs #721`.

### Task 7: Sweep and full verification

- [ ] **Step 1: Grep for leftovers.** From the repository root, `grep -rn "listing-summary\|agent-listing\b\|agent-listing__\|visit-listing\|MandateListingCardView\|AgentListingCardView\|listingMeta\|summaryTitle\|fun hero(listing\|Voir l'annonce" modules/ndopify-partner-central/src` must print nothing. Then check each touched Kotlin file's imports for unused ones (ktlint does not report them, MEMORY #520).
- [ ] **Step 2: Run the full verification.** Run `mvn -pl modules/ndopify-dto,modules/ndopify-server,modules/ndopify-partner-central -am verify`. Expected: BUILD SUCCESS, including ktlint, JaCoCo and `page-script-tests`. The server's endpoint tests need the local MySQL and the SMTP server on `localhost:1025`.
- [ ] **Step 3: Check it in the browser.** Run partner-central (8081) against a local server, and open a mandate with a draft listing, an agent profile and a visit at 390 and 1440 px. Compare each with the prototype: stacked below 640 px, two columns from 640 px, the photo flush with the edges, one link, the focus ring on the card. Then turn JavaScript off and check that the three cards still render.
- [ ] **Step 4: Commit any fix-ups** with `Refs #721`.

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so no runner runs on TEST: every criterion is
manual, with the reason no runner checks it. Run these checks after deployment with an agent signed in to Partner
Central; the approved prototype paths are given for the screen checks.

```yaml
- ac: AC1
  type: manual
  title: components.md documents the Listing card and DESIGN.md indexes it
  expect:
    - docs/references/design/components.md has the Listing card section with its anatomy and order, status-badge and Meublé rules, layout and Interactive card behaviour.
    - DESIGN.md's component index has a Listing card row linking to docs/references/design/components.md#listing-card.
  note: documentation — checked by reading the design docs on the default branch; no runner on.

- ac: AC2
  type: manual
  title: The three pages render one shared listing card and clicking anywhere opens the listing
  expect:
    - On the mandate page, the agent profile and the visit page, the listing renders as the same card: photo or placeholder, title link, facts, price, Meublé when furnished and status badge.
    - Clicking the photo or placeholder, title, facts and price row of each card opens the listing; the visit card keeps its ?match= link target.
    - No old own card layout survives: no "Voir l'annonce" link in the mandate section head, and no separate agent-listing or visit-listing markup.
  note: no runner on — the profile configures no qa.ui; needs a signed-in browser on all three pages and a click on each area of the card.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC3
  type: manual
  title: Each card has exactly one link and no visible Annonce n° text
  expect:
    - Each card on the mandate page, agent profile and visit page has exactly one link, and it is the title.
    - No "Annonce n°" text is visible on any page, and the visit page no longer shows "Annonce n° 3012 · 240K FCFA / mois"; the listing number appears only in the link's visually hidden name.
    - The mandate section head carries no second link to the listing ("Voir l'annonce" is gone).
  note: no runner on — the profile configures no qa.ui; needs a signed-in browser on the three pages with a listing in each.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC4
  type: manual
  title: The price is tenant-formatted and Meublé shows only for a furnished listing
  expect:
    - Each card shows the listing's short price formatted by the tenant's TenantFormatter (for example 235K FCFA with a non-breaking space), with " / mois" only on a rental.
    - Meublé appears only on a furnished rental; it never shows as Non meublé, never on an unfurnished or sale listing, and furnishing is not repeated in the facts.
    - The facts line shows rooms, bathrooms and area only.
  note: no runner on — the profile configures no qa.ui; needs furnished and unfurnished rentals and a sale listing.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC5
  type: manual
  title: A Publiée listing shows no badge and every other status shows its badge
  expect:
    - A published listing not under offer shows no status badge on any of the three pages.
    - A draft shows Brouillon on the mandate page; each other status shows its badge (À corriger, En vérification, Vérifiée, Sous offre, Fermée, En attente), and Sous offre is shown for a published listing whose mandate is under offer.
  note: no runner on — the profile configures no qa.ui; needs listings in each status, including an under-offer published listing, on the applicable pages.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC6
  type: manual
  title: The mandate page shows Modifier l'annonce on a draft only
  expect:
    - On the mandate page with a draft listing, the L'annonce section head shows "Modifier l'annonce".
    - On a sent, verified, published, under-offer or closed listing, the section head shows no button; "Voir l'annonce" is gone on every status.
  note: no runner on — the profile configures no qa.ui; needs mandate pages with a draft and a non-draft listing.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC7
  type: manual
  title: The card works without JavaScript and follows the Interactive card hover and focus rules
  expect:
    - With JavaScript disabled, the three pages render the listing card server-side with photo or placeholder, title link, facts, price, Meublé and badge, and clicking anywhere on the card opens the listing.
    - Hovering the card turns the keyline to ink and underlines the title; keyboard Tab focuses the ring on the card (and the link keeps its own ring where :has() is unsupported); there is no fill change and no lift.
  note: no runner on — the profile configures no qa.ui; needs a browser with JavaScript disabled plus hover and keyboard checks on the three pages.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC8
  type: manual
  title: A draft mandate's card title is the generated title, never Annonce n°
  expect:
    - On the mandate page with a draft listing (no published title), the card's title link reads the generated title (short type then neighbourhood else city, for example Appartement, Bonapriso), never Annonce n° 501.
    - The same generated title rule applies to every status on the mandate page, agent profile and visit page; no "Annonce n°" text is visible.
  note: no runner on — the profile configures no qa.ui; needs a draft listing on a mandate page and a listing on the other two pages.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC9
  type: manual
  title: An unreadable listing still renders the card with Photo indisponible and the fallback title
  expect:
    - When the listing cannot be loaded on the mandate page or the visit page, the card still renders as one link to the listing with the Photo indisponible placeholder and the fallback title Annonce.
    - The card shows no facts, price, Meublé or status badge, and the rest of the page still renders.
    - The visit card keeps its ?match= link target.
  note: no runner on — the profile configures no qa.ui; needs the listing read forced to fail on a mandate and a visit page.
  prototype: docs/prototype/partner-central/v2/visit.html

- ac: AC10
  type: manual
  title: A sale listing has no " / mois" and never shows Meublé
  expect:
    - A sale listing's card shows the tenant-formatted sale price (for example 45M FCFA) with no " / mois".
    - No Meublé line shows on a sale listing, even a legacy furnished one, and furnishing is not shown in the facts.
    - The sale card keeps the same title, facts and badge rules as a rental.
  note: no runner on — the profile configures no qa.ui; needs a sale listing on the mandate page, agent profile or visit page, including a legacy furnished sale.
  prototype: docs/prototype/partner-central/v2/agent.html

- ac: AC11
  type: manual
  title: An under-offer published listing shows the Sous offre badge on all three pages
  expect:
    - On the agent profile, a published listing whose mandate is under offer shows the Sous offre badge, while a plain published listing shows no badge.
    - The mandate page and the visit page show the Sous offre badge on the card of a published listing whose mandate is under offer.
  note: no runner on — the profile configures no qa.ui; needs an under-offer mandate's published listing on the agent profile, mandate page and visit page.
  prototype: docs/prototype/partner-central/v2/agent.html

- ac: AC12
  type: manual
  title: An unreadable visit images read shows Photo indisponible and the page still renders
  expect:
    - On the visit page, when the listing's images cannot be read, the card shows the Photo indisponible placeholder (house icon and words) and no broken image.
    - The card keeps one link to the listing and the rest of the visit page (facts, price, Meublé, badge and other sections) still renders.
  note: no runner on — the profile configures no qa.ui; needs the images read forced to fail on a visit page.
  prototype: docs/prototype/partner-central/v2/visit.html

- ac: AC13
  type: manual
  title: Below 640 px the card is stacked with the photo on top at full width
  expect:
    - At a viewport under 640 px (390 px), the photo or placeholder is on top at the full card width, 3/2, flush with the card's edges, with the details below.
    - No details sit beside the photo and no horizontal scroll appears.
  note: no runner on — the profile configures no qa.ui; needs the three pages at a 390 px viewport.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC14
  type: manual
  title: From 640 px the card has two columns with a 14rem photo column
  expect:
    - At 640 px and above (768 and 1440 px), the card has two columns: the photo fills a 14rem column edge to edge, top to bottom (at least its 3/2 height, cropped), and the details sit beside it.
    - The photo is flush with the card's edges and the details carry the card inset.
  note: no runner on — the profile configures no qa.ui; needs the three pages at 640, 768 and 1440 px.
  prototype: docs/prototype/partner-central/v2/mandate.html

- ac: AC15
  type: manual
  title: The details keep title, facts, then one wrapping price, Meublé and badge row
  expect:
    - At every width the details are the title, then the facts (rooms, bathrooms, area), then one row holding the price with the amount bold, Meublé when furnished and the status badge.
    - The row wraps as one row without overflow; below 640 px the photo is never beside the text, and above 640 px there is no third column.
  note: no runner on — the profile configures no qa.ui; needs the three pages at 390, 640, 768 and 1440 px.
  prototype: docs/prototype/partner-central/v2/mandate.html
```
