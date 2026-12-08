# A Match Card's Visit and Offer Read the Same on Both Mandates — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #630 · **Epic:** #513 (PRD-001) · **Blocked by:** none

**Goal:** Give the visit and the offer inside a match card one shared two-column layout, the same on the search
mandate's *Suivi des correspondances* and the listing mandate's client cards; make the object's title the link, the
one CTA the next action in the shipped light-blue secondary style, keep the visit scheduling action only where it can
act, and carry a group's count on its heading when more than one instead of #557's summary line.

**Architecture:** `modules/ndopify-partner-central` only, plus the design-system record in
`docs/references/design/patterns.md`. Two shared Thymeleaf fragments replace the per-side visit and offer markup:
`fragments/visit-detail.html :: detail(v, label, scheduleUrl)` renders a visit or the scheduling state, and
`fragments/match-offer-line.html :: line(offer, ctaUrl, ctaLabel)` renders a filled or empty offer. Both render
`.match-fragment` and are included from both cards in `templates/mandate.html`. View rules change only where the
layout needs them: `VisitCardView.stateTag`, `MatchView.schedulable`'s bookable gate, `ProposalRow.interested`, the
removal of `MatchSectionView.summary`. No server, DTO, web-core or release change.

**Tech Stack:** Kotlin, Spring Boot MVC, Thymeleaf, `kotlin.test` + Jsoup template tests, mockito-kotlin, the module's
esbuild asset bundle, Maven.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/630 — the enriched story is the design artifact. Approved
prototype (2026-12-08; revised the same day after the product owner's review):
https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/mandate-search.html and
.../mandate-listing.html, with its `assets/css/app.css` and `README.md` #630 note. It is the baseline to port, never
to redesign.

## Global Constraints

- **Scope:** `modules/ndopify-partner-central` and `docs/references/design/patterns.md` (plus its `DESIGN.md` index row)
  only; `Shared code: none`. No `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-esignature`,
  `ndopify-web`, `pom.xml` or migration change; no release (SOC-4, BIND-1).
- **The approved prototype is the baseline** (DS-5): port its `.match-fragment` markup, classes, order and states; do
  not redesign them. `docs/references/design/components.md` gains nothing — the CTA is the shipped `btn--secondary`.
- **One fragment per kind, both cards** (DRY-1, DRY-4, SOC-1): the visit fragment is the only visit markup of a match
  card; the offer fragment is the only offer markup; neither page copies the other's fragment.
- **The title is the link** (DS-2, A11Y-1, A11Y-2): a visit's date and hour links to `/visits/{id}`, an offer number to
  its page; no « Voir … » CTA; one CTA at most, the next action.
- **Server-rendered, no JavaScript required** (WEB-1, WEB-2): every state is in the HTML the server renders; the
  fragments' markup, links and forms work with JavaScript off; the module's page scripts only enhance.
- **Phone first** (WEB-3): below 640 px the body is row 1 and the CTA its own right-aligned row, for a filled and an
  empty fragment alike; the title and badge never wrap, a too-long title ellipsizes; no horizontal scroll at 390 px or
  200 % zoom.
- **French copy, tenant formatting** (WEB-5, TEN-2): the exact words below; dates and amounts through
  `TenantFormatter` (the views already format them); the tenant comes from `TenantContext`/`X-Tenant-ID`.
- **Privacy** (PRIV-2, PRIV-19): a fragment names the customer only as the card already does; no contact, no identity
  document, no other agent's mandate; fixtures stay synthetic.
- **Tests assert rendered HTML** (TDD-2, TDD-3, TDD-7): `MandateTemplateTest`'s real Thymeleaf render, Jsoup selectors
  and `kotlin.test`; a test name states the behaviour. The view rules get their unit tests in
  `VisitCardsTest` / `MatchViewsTest` / `ListingViewsTest`.
- **Docs ship with the code** (DOC-2, DOC-3): the template comments, the KDocs and the group/fragment docs whose rules
  the change makes false are updated in the same task; no `CLAUDE.md` edit.
- **Verification:** `cd modules/ndopify-partner-central && mvn verify` (ktlint + tests + coverage + page-script tests).

## Review Focus

1. **The offer loses its price or date on one card.** #596 pinned two rows — linked number + badge, then compact price
   + always-rendered date — on both mandates. A hand-written listing branch or a conditional date is the likely
   regression; pinned by Task 3's search and listing render tests.
2. **The visit badge leaks onto the Visites page.** Reusing `VisitCardView.tag` for the fragment gives the Visites
   page's requested card a badge it never had. The new `stateTag` keeps `tag` untouched; pinned by Task 2's
   `VisitCardsTest`.
3. **The scheduling action disappears or appears when it cannot act.** The booking page opens only on an `APPROVED`
   mandate (`MandateVisitController`). A `schedulable` left on `ACCEPTED` alone offers *Planifier une visite* under
   offer; pinned by Task 2's under-offer and non-ACCEPTED tests.
4. **An error looks empty.** A failed offers read must render no « Aucune offre », and a failed visits read no visit
   fragment; pinned by Task 3's `offersUnavailable` test and Task 2's `visitsUnavailable` test.
5. **A PROPOSED client gets a fragment.** The listing cards include `PROPOSED` (sent, unanswered) matches; only
   `ACCEPTED` is interest. The `ProposalRow.interested` gate is pinned by Task 3's proposed-client test.
6. **The counts drift from the cards.** A single-card group must read bare and a group of two or more must carry the
   rendered card count; the summary line and its dead view getter must go. Pinned by Task 4's template test and the
   removed `MatchViewsTest` assertions.
7. **The CTA or the title wraps.** At 390 px the CTA is a full-width button again or the title pushes the badge to a
   second line; pinned by Task 2/3's class assertions and the prototype's 390 px check.

---

### Task 1: Port the approved delta into the standing prototype

The standing prototype (`src/main/html/`, never served) is the design record the templates are derived from. Port the
approved PRD delta first; the production tasks then mirror it. Nothing tests this folder: the render check is the
task's verification.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/visit.css`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: the approved prototype's `.match-fragment` markup and CSS
  (https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/mandate-search.html and
  .../mandate-listing.html), its `assets/css/app.css` and `README.md`.
- Produces: the same `.match-fragment` layout in the standing `v2/mandate.html` for a search sample (`?id=201`) and a
  published listing sample (`?id=203&listing=published`), rendered by the page script from its sample data.

- [ ] **Step 1: Port the CSS declarations.** In `v2/assets/css/visit.css` and `offers.css`, copy the approved
  prototype's declarations, same names and values: `.match-fragment` (grid, one column, `--space-2` gap, `--space-3`
  padding, `--color-border` keyline, `--color-surface-alt` fill), `.match-fragment__body` (column flex, `--space-1`),
  `.match-fragment__head` (`flex-wrap: nowrap`, `--space-1`/`--space-2` gap), `.match-fragment__icon`
  (`--color-info-fg`, icon margin 0), `.match-fragment__title` (`600 var(--step-hint)/1.3`, `nowrap`, ellipsis,
  `min-width: 0`), `.match-fragment__facts` (`margin-top: 0`, `--step-hint`, line-height 1.4),
  `.match-fragment__cta` (`justify-self: end`), the `@media (min-width: 640px)` rule (two columns
  `minmax(0, 1fr) auto`, `--space-3` gap, CTA in column 2 row 1) and
  `.match-fragment--empty .match-fragment__title` (weight 400, `--step-body`, normal wrap). A `--empty` fragment has
  no two-column override: it stacks like a filled one below 640 px and follows the same media query above. Remove the
  old `.visit-detail--match` grid rules and the `.match__offer-box` / `--line` / `--none` / `--new` rules the new
  markup no longer uses; keep `.visit-detail--hosted` and `.co-visit-detail__type`.
- [ ] **Step 2: Port the search card.** In `v2/mandate.html`'s search section, replace the visit and offer sample
  markup with the approved fragments: the calendar icon + linked date title + `stateTag` badge, the medium-with-icon
  line and countdown, the requested-visit CTA; the calendar icon + « Aucune visite » scheduling state with
  *Planifier une visite*; the offer icon + linked number + badge, the price/date line, and the empty « Aucune offre »
  with *Faire une offre*. Keep the `data-visit-*`, `data-match-offer-*` and `data-match-schedule*` hooks the script
  fills.
- [ ] **Step 3: Port the listing card and the meta line.** In the listing section, give each interested client the
  same two fragments (visit, then the empty or filled offer), no CTA on B's empty offer, *Ouvrir et transmettre* on a
  transmittable one; put the sent/interest line directly under the card title (before the co-brokerage block and the
  fragments); leave the hosted `visit-detail--hosted` block and the agent card unchanged. Number every group heading
  with its count only when the group holds more than one card.
- [ ] **Step 4: Mirror it in the page script.** In `partner-central.js`, update `renderVisit` (around line 2946) to
  fill the calendar title (`whenLabel`), the `stateTag` badge, the medium + countdown line and the requested CTA;
  update the offer renderers in `renderListingProposals` (around 3947) and `renderMatches` (around 5352) and the match
  offer block (around 4744) to build the filled and empty `.match-fragment` markup, gate the listing's fragments on
  `match.status === "ACCEPTED"` and the search's on `match.status === "ACCEPTED"`, and place the meta line directly
  under the card title. Keep the sample data and ids.
- [ ] **Step 5: Record it.** Add a #630 row to `v2/README.md` in the file's existing table style: the shared fragments,
  the scheduling state's bookable gate, the empty states, the heading counts when there is more than one card, the
  meta line under the title, the hosted visit untouched.
- [ ] **Step 6: Render check.** Serve `src/main/html/v2/` with `python3 -m http.server` and open `mandate.html?id=201`,
  `mandate.html?id=203&listing=published` and `mandate.html?id=314` at 390, 768 and 1440 px, with JavaScript on and
  off. Expected: the approved layout, the CTA right-aligned under the body at 390 and beside it from 768 for filled
  and empty states alike, the counts only on groups with more than one card, the meta line under each card title, no
  console error, no horizontal scroll.
- [ ] **Step 7: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/html/v2
git commit -m "docs(npc): port the shared match fragments into the standing prototype"
```

---

### Task 2: The visit fragment and its scheduling state

One fragment for a visit and for the no-visit scheduling state, included from both cards. The visit's visible title is
its date and hour with a calendar icon; the badge is its status; the button is *Confirmer la visite* only while the
visit waits. A view-only `stateTag` gives the fragment its badge without changing the Visites page's requested card.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-detail.html`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCards.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/visit.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardsTest.kt`

**Interfaces:**
- Consumes: `VisitCardView` (`id`, `status`, `type`, `video`, `whenLabel`, `expiresIn`, `urgent`, `coBrokerage`,
  `agent`), `MatchView.schedulable`, `MandateStatus.APPROVED`.
- Produces: `VisitCardView.stateTag: VisitRules.Tag`; `fragments/visit-detail.html :: detail(v, label, scheduleUrl)`
  rendering `.match-fragment` (or nothing when `v == null` and `scheduleUrl == null`), the visit title linked to
  `/visits/{id}`, the badge `status-tag--${v.stateTag.style}`, the medium + countdown line, the requested CTA, or the
  `match-fragment--empty` scheduling state with « Aucune visite » and the *Planifier une visite* link;
  `MatchView.schedulable` false unless the mandate is `APPROVED`.

- [ ] **Step 1: Write the failing view tests.** In `VisitCardsTest`'s `requested card`, keep `assertNull(card.tag)` and
  add:

```kotlin
assertEquals("À confirmer", card.stateTag.label)
assertEquals("warning", card.stateTag.style)
```

In `upcoming - confirmed and window`, add `assertEquals("Confirmée", confirmed.stateTag.label)`. In `MatchViewsTest`,
add a case asserting `stateTag` is irrelevant there; instead, after the template test, add to `MatchViewsTest`:

```kotlin
@Test
fun `an accepted match on an under-offer mandate is not schedulable`() {
    val section = section(mandate = mandate(status = MandateStatus.UNDER_OFFER), matches = listOf(accepted()))
    assertFalse(section.matches.single().schedulable)
}
```

Use the file's existing fixtures/builders; if `mandate()` has no status parameter, add one. Keep the accepted-on-
`APPROVED` case true.
- [ ] **Step 2: Run them.** `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest='VisitCardsTest+MatchViewsTest'`
  Expected: FAIL (`stateTag` unresolved, under-offer schedulable).
- [ ] **Step 3: Add the view fields.** In `VisitCardView`, after `tag`, add the KDoc'd field
  `val stateTag: VisitRules.Tag` — the badge the match fragment shows for every status, including a requested visit
  (unlike `tag`, which the Visites page's requested card leaves null). In `VisitCards`, set
  `stateTag = VisitRules.tag(VisitRules.Panel.REQUESTED)` in the requested builder and
  `stateTag = VisitRules.tag(VisitRules.panel(visit, now))` in the upcoming one. In `MatchViews.view`, change
  `schedulable = match.status == MatchStatus.ACCEPTED && visit == null` to also require
  `mandate.status == MandateStatus.APPROVED`; update its KDoc.
- [ ] **Step 4: Rewrite the fragment.** `fragments/visit-detail.html :: detail(v, label, scheduleUrl)` renders
  `<div class="visit-detail visit-detail--match match-fragment" th:classappend="${v == null} ? 'match-fragment--empty'"
  th:if="${v != null or scheduleUrl != null}" th:attr="data-match-schedule=${v == null} ? '' : null" ...>`: body with
  `.match-fragment__head` (calendar SVG, `a.match-fragment__title` to `/visits/{id}` reading `v.whenLabel` + a visually
  hidden `— {label}, visite {v.type}`), and the badge `status-tag status-tag--${v.stateTag.style}` with
  `v.stateTag.label`; `.match-fragment__facts` with the house or camera icon and `v.type`, then, when
  `v.expiresIn != null`, ` · <span data-visit-timer>Il reste <strong>…</strong> pour confirmer</span>`; the CTA
  `Confirmer la visite` (`btn btn--secondary btn--compact match-fragment__cta`) only when
  `v.status.name() == 'REQUESTED'`, to `/visits/{id}`, with the existing aria-label; the co-brokerage agent card after
  it, wrapped in `.match-fragment__footer`. When `v == null`, the same head with the calendar icon and the unlinked
  `<span class="match-fragment__title">Aucune visite</span>`, no badge, no facts, and the CTA *Planifier une visite*
  (`data-match-schedule-link`) to `scheduleUrl`.
- [ ] **Step 5: Include it from both cards.** In `mandate.html`, the search visit block becomes a
  `th:if="${match.accepted and !ms.visitsUnavailable}"` element with
  `th:with="scheduleUrl=${match.schedulable} ? @{/mandates/{id}/visits(id=${m.id},match=${match.id})} : null"` including
  `~{fragments/visit-detail :: detail(${match.visit}, ${match.title + ' · annonce n° ' + match.listingId}, ${scheduleUrl})}`;
  remove the separate `[data-match-schedule]` block (the fragment now owns it). The listing visit include passes
  `${row.client}` and a null `scheduleUrl`, gated by `row.interested`; leave `[data-proposal-hosted-visit]` as it is.
- [ ] **Step 6: Port the CSS.** In `src/main/assets/css/visit.css`, add the `.match-fragment*` declarations named in
  Task 1 Step 1 to the production stylesheet (same names/values), plus `.match-fragment__footer { grid-column: 1 / -1; }`;
  remove the `.visit-detail--match` grid rules the compact variant used; keep `.visit-detail--hosted` and
  `.co-visit-detail__type`.
- [ ] **Step 7: Rewrite the template assertions.** In `MandateTemplateTest`, update
  `visits - a requested visit stays in its match card` to assert: `data-visit-when` text
  `sam. 7 novembre 2026 à 10:30` inside the title link, its `href` `/visits/7001`, the calendar-icon presence
  (`.match-fragment__icon svg`), `.status-tag--warning` text `À confirmer`, `data-visit-medium` `Sur place`,
  `data-visit-timer` `Il reste 47 h pour confirmer`, the CTA `Confirmer la visite` with
  `btn btn--secondary btn--compact match-fragment__cta`, and `assertNull(card.selectFirst("[data-visit-kind]"))`.
  Update `visits - confirmed` to assert the date title link and `assertNull([data-visit-link])` (no view CTA).
  Update `match - an accepted match without a visit books it from its card` to assert the scheduling state:
  `[data-match-schedule] .match-fragment__title` text `Aucune visite`, `hasClass("match-fragment--empty")`, the CTA
  `Planifier une visite` with `href /mandates/201/visits?match=9001` and `btn--secondary btn--compact`, and no
  `[data-visit-when]`. Add a case `an under-offer search shows no visit scheduling state` (mandate `UNDER_OFFER`,
  accepted match, no visit) asserting `assertNull(page.selectFirst("[data-match-schedule]"))`. Update the listing
  visit assertions in `approved - landlord with listing published - an open visit stays in its card` to the same
  title/badge/medium shape and the request CTA.
- [ ] **Step 8: Run the tests.** `mvn -Pfast test -Dtest='MandateTemplateTest+VisitCardsTest+MatchViewsTest'`
  Expected: PASS.
- [ ] **Step 9: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-detail.html \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCards.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViews.kt \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/assets/css/visit.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardsTest.kt
git commit -m "feat(npc): share one visit fragment across both match cards"
```

---

### Task 3: The offer fragment, filled and empty, on both cards

One offer fragment renders the linked number, badge, price and date, or « Aucune offre » with an optional CTA. The
listing's client card gains it (B never gets a *Faire une offre*), gated by the new `ProposalRow.interested`.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/match-offer-line.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt`

**Interfaces:**
- Consumes: `MatchOfferCardView` (`number`, `href`, `price`, `date`, `tag`, `reofferable`),
  `ReceivedOfferCardView` (`number`, `href`, `price`, `date`, `tag`, `transmittable`), `ProposalRow`.
- Produces: `fragments/match-offer-line.html :: line(offer, ctaUrl, ctaLabel, ctaHook)` rendering
  `.match__offer.match-fragment` — filled: icon, `a.match-fragment__title` « Offre n° … » to `offer.href`, badge
  `status-tag--${offer.tag.style}`, `.match-fragment__facts` with `<strong>price</strong>` and ` · date`; empty:
  `.match-fragment--empty`, the same icon and a non-bold « Aucune offre »; the CTA only when `ctaUrl != null` (A:
  *Faire une offre*, B: *Ouvrir et transmettre*), `btn btn--secondary btn--compact match-fragment__cta`, carrying
  `data-match-offer-new` when `ctaHook == 'offer-new'` and `data-proposal-offer-send` when `ctaHook == 'offer-send'`.
  The hooks `data-match-offer-line`, `-head`, `-link`, `-tag`, `-price`, `-date`, `-facts`, `-none` stay.
  `ProposalRow.interested: Boolean` (the match is `ACCEPTED`).

- [ ] **Step 1: Write the failing view test.** In `ListingViewsTest`, add a case over the existing `clients(...)`
  fixture:

```kotlin
@Test
fun `a proposed client is not interested and an accepted one is`() {
    val clients = clients(matches = listOf(proposed(matchId = 9002), accepted(matchId = 9003)))
    assertEquals(false, clients.proposals.rows.single { it.matchId == 9002L }.interested)
    assertEquals(true, clients.proposals.rows.single { it.matchId == 9003L }.interested)
}
```

Use the file's `listingClients`/fixture builders; if an `accepted()` builder is absent, copy the test's existing
`MatchFixtures` call with `MatchStatus.ACCEPTED`.
- [ ] **Step 2: Run it.** `mvn -Pfast test -Dtest=ListingViewsTest` — Expected: FAIL (`interested` unresolved).
- [ ] **Step 3: Add the flag.** In `ProposalRow`, add `val interested: Boolean = false` with a KDoc ("the other party
  accepted the listing; only then do the visit and offer fragments render"). In `ListingViews.clients`, set
  `interested = match.status == MatchStatus.ACCEPTED` in the `ProposalRow(...)`.
- [ ] **Step 4: Rewrite the fragment.** `fragments/match-offer-line.html` becomes
  `line(offer, ctaUrl, ctaLabel, ctaHook)` with `th:classappend="${offer == null} ? 'match-fragment--empty'"`: the
  filled head (`data-match-offer-head`) holds the offer icon, the linked number (`data-match-offer-link`) and the
  badge (`data-match-offer-tag`); the facts (`data-match-offer-facts`) hold `<strong data-match-offer-price>` and
  `<span data-match-offer-date>· …</span>`; the empty head (`data-match-offer-none`) holds the icon and
  `<span class="match-fragment__title">Aucune offre</span>`; the CTA, rendered only when `ctaUrl != null`, is the
  shared button with `th:attr="data-match-offer-new=${ctaHook == 'offer-new'} ? '' : null,
  data-proposal-offer-send=${ctaHook == 'offer-send'} ? '' : null"`. Do not render the facts line when `offer == null`.
- [ ] **Step 5: Wire both cards.** In `mandate.html`'s search card, replace the `[data-match-offer]` box with a
  `th:if="${match.accepted and !ms.offersUnavailable}"` wrapper `th:with` computing
  `offerUrl = ${offer != null ? (offer.reofferable ? @{/mandates/{id}/offers/new(id=${m.id},match=${match.id})} : null) : (m.status.name() == 'APPROVED' ? @{/mandates/{id}/offers/new(id=${m.id},match=${match.id})} : null)}`,
  then include `line(${offer}, ${offerUrl}, 'Faire une offre', 'offer-new')`; keep the `data-match-offer` hook on the
  wrapper. In the listing card, replace the inline offer block with a `[data-proposal-offer]` wrapper gated by
  `${row.interested and !p.offersUnavailable}` including
  `line(${row.offer}, ${row.offer?.transmittable} ? @{${row.offer.href}} : null, 'Ouvrir et transmettre', 'offer-send')`;
  remove the separate `match__offer-send` anchor (the fragment's CTA replaces it and keeps
  `data-proposal-offer-send`).
- [ ] **Step 6: Port the CSS.** Move the offer layout into the shared `.match-fragment*` declarations of
  `src/main/assets/css/offers.css` (same values as Task 1); remove `.match__offer-box`, `.match__offer-line`,
  `.match__offer-none`, `.match__offer-new`, `.match__offer-head`, `.match__offer-facts`, `.match__offer-icon`,
  `.match__offer-link` and their container queries; keep `.match__offer` only as the fragment's outer class if the
  template still uses it.
- [ ] **Step 7: Rewrite the template assertions.** In `MandateTemplateTest`: update
  `a search's offer line has the number and badge above, the price and date below` to the new classes/hooks (the root
  still `[data-match-offer-line]`, head/facts unchanged as selectors); `an accepted offer's line carries its number,
  price, date and badge` unchanged in values; `the offer line starts with a decorative offer icon, before the link`
  now selects `.match-fragment__icon`; `no offer shows Aucune offre and Faire une offre` asserts
  `[data-match-offer]` `hasClass("match-fragment--empty")`, `[data-match-offer-none]` text `Aucune offre`, the CTA
  `data-match-offer-new` with `btn--secondary btn--compact`; add
  `a proposed listing client shows no visit or offer fragment` (`#proposal-<proposed id>` has neither
  `[data-proposal-offer]` nor `[data-proposal-visit]`), and add
  `an interested listing client without an offer reads Aucune offre and has no CTA` (accepted match, no offer:
  `[data-proposal-offer]` holds `Aucune offre`, no `[data-proposal-offer-send]`). Keep
  `a published listing's card carries its client's offer line, not a thread` and `the card waiting for the agent
  offers Ouvrir et transmettre once` green by updating their selectors to the new CTA hook.
  `an unreadable offers read leaves the cards without lines and says so` must add
  `assertNull(page.selectFirst("[data-proposal-offer]"))` and keep `assertFalse(page.text().contains("Aucune offre"))`.
- [ ] **Step 8: Run the tests.** `mvn -Pfast test -Dtest='MandateTemplateTest+ListingViewsTest'` — Expected: PASS.
- [ ] **Step 9: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/fragments/match-offer-line.html \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt \
  modules/ndopify-partner-central/src/main/assets/css/offers.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt
git commit -m "feat(npc): share one offer fragment across both match cards"
```

---

### Task 4: The group counts on the headings, only when more than one, no summary line

The search section drops #557's summary line; every group heading carries the count of the cards it holds only when
that count is greater than one, on both mandates. The view getter and the stylesheet rule that only served the line go
with it.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchGroup.kt`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViewsTest.kt`

**Interfaces:**
- Consumes: `MatchSectionView.groups: List<MatchGroupView>` (`label`, `matches`).
- Produces: each `<h3 class="matches__group-title">` reads
  `|${group.label}${#lists.size(group.matches) > 1 ? ' (' + #lists.size(group.matches) + ')' : ''}|`; no
  `[data-matches-summary]` element; `MatchSectionView.summary` removed.

- [ ] **Step 1: Write the failing template test.** In `MandateTemplateTest`, replace the summary assertion (around
  line 1854) with:

```kotlin
assertNull(section.selectFirst("[data-matches-summary]"))
assertEquals(
    listOf("À faire", "En attente (2)"),
    section.select(".matches__group-title").map { it.text() },
)
```

keeping the state's actual group labels/counts from the fixture: a single-card group reads bare, a group of two or
more keeps its round-bracket count. Add the listing side's expectation to its existing test: « À confirmer » (one
card) and « À faire (2) ».
- [ ] **Step 2: Run it.** `mvn -Pfast test -Dtest=MandateTemplateTest` — Expected: FAIL (the summary line still
  renders; the headings have no count).
- [ ] **Step 3: Move the counts.** Delete the `p.matches__intro[data-matches-summary]` block from `mandate.html`; change
  the group heading's `th:text="${group.label}"` to
  `|${group.label}${#lists.size(group.matches) > 1 ? ' (' + #lists.size(group.matches) + ')' : ''}|`; update the
  section comment that describes the summary line. In `MatchSectionView`, delete the `summary` getter; in
  `MatchGroup.kt`, update the KDoc ("the label, then its card count when more than one; the section has no summary
  line"). Remove `.matches__intro` from `offers.css` if no other template uses it.
- [ ] **Step 4: Delete the dead assertions.** In `MatchViewsTest`, remove the five `section.summary` assertions
  (around lines 91, 316, 374, 389, 402) and any test that exists only for the summary; keep its group/count coverage
  through `section.groups` where the test still asserts something else.
- [ ] **Step 5: Run the tests.** `mvn -Pfast test -Dtest='MandateTemplateTest+MatchViewsTest'` — Expected: PASS.
- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchGroup.kt \
  modules/ndopify-partner-central/src/main/assets/css/offers.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViewsTest.kt
git commit -m "feat(npc): count a match group on its heading when more than one"
```

---

### Task 5: The meta line directly under the card title

The card's sent/interest line moves directly under the card title (the header), before the co-brokerage block, the
facts/context lines and the fragments, on both mandates; its wording is unchanged.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `MatchView`'s `sent`/`answer` line (`[data-match-status]`, with its resend action) and
  `ProposalRow.sent` (`.proposal-card__meta`).
- Produces: on both mandates the meta line is the first element after the card header, before the co-brokerage
  block, the facts/context lines, the visit and the offer.

- [ ] **Step 1: Write the failing test.** In `MandateTemplateTest`, add:

```kotlin
@Test
fun `a card reads its sent line directly under the title, above its facts and fragments`() {
    publishedListing()
    // the fixture that renders proposal-9002 with a visit and an offer
    val listingCard = render(listingMandate()).selectFirst("#proposal-9002")!!
    val listingChildren = listingCard.children()
    val listingMeta = listingChildren.indexOfFirst { it.hasClass("proposal-card__meta") }
    val listingVisit = listingChildren.indexOfFirst { it.hasClass("match-fragment") }
    assertTrue(listingMeta == 1 && listingMeta < listingVisit)
}
```

Add the search counterpart on the state that renders `[data-match-status]` and `[data-match-facts]`:

```kotlin
val searchCard = render(APPROVED).selectFirst("[data-match-id=9001]")!!
val searchChildren = searchCard.children()
assertTrue(
    searchChildren.indexOfFirst { it.hasAttr("data-match-status") } <
        searchChildren.indexOfFirst { it.hasAttr("data-match-facts") },
)
```

Use the existing fixture that already renders a visit and a received offer on `#proposal-9002` (the `WITH_OWNER`
sample).
- [ ] **Step 2: Run it.** `mvn -Pfast test -Dtest=MandateTemplateTest` — Expected: FAIL (the meta line sits after the
  co-brokerage block/facts and above the fragments, not directly under the header).
- [ ] **Step 3: Move it.** In the listing card of `mandate.html`, move the `p.proposal-card__meta` block above the
  co-brokerage block and the visit/offer fragments, directly after the header. In the search card, move the
  `[data-match-status]` block above the co-brokerage highlight and the `[data-match-facts]` list, directly after the
  header. Do not change their text or conditions.
- [ ] **Step 4: Run the tests.** `mvn -Pfast test -Dtest=MandateTemplateTest` — Expected: PASS.
- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): read a card's sent line under its title"
```

---

### Task 6: DESIGN.md names the match fragments

The layout is a page-level composition, not a new variant: `patterns.md` records it once, and `DESIGN.md`'s index
points at it. `components.md` is untouched.

**Files:**
- Modify: `docs/references/design/patterns.md`
- Modify: `DESIGN.md` (the Index table)

- [ ] **Step 1: Write the pattern.** Add a `## Match fragments (visit and offer)` section to `patterns.md`, after
  *State actions*, stating: one `.match-fragment` layout for the visit and the offer inside a match card on either
  mandate; column 1 line 1 the decorative icon, the linked title (bold, hint size) and the status badge, line 2 the
  hint; column 2 at most one CTA in the shipped compact `btn--secondary`; the title is the link and there is no view
  CTA; the empty states (« Aucune visite », « Aucune offre ») read at body weight 400; below 640 px the body is row 1
  and the CTA its own right-aligned row, for a filled and an empty fragment alike; the visit scheduling CTA only when
  the agent can book; no new variant, token or component.
- [ ] **Step 2: Index it.** Add `| [Match fragments (visit and offer)](docs/references/design/patterns.md#match-fragments-visit-and-offer) | patterns.md |` to `DESIGN.md`'s Index table, after *State actions*.
- [ ] **Step 3: Verify the docs check.** `mvn validate -N` or the repository's docs check that reads `DESIGN.md` (if
  any); otherwise confirm the links resolve to the new heading. No code test.
- [ ] **Step 4: Commit.**

```bash
git add docs/references/design/patterns.md DESIGN.md
git commit -m "docs(design): name the shared match fragments"
```

---

### Task 7: Whole-change verification

- [ ] **Step 1: Run the full module verification.**
  `cd modules/ndopify-partner-central && mvn verify`
  Expected: BUILD SUCCESS — ktlint, every unit and template test, the JaCoCo gate, and the page-script tests.
- [ ] **Step 2: Confirm the acceptance criteria on the rendered pages.** Re-read AC-1 to AC-10 against the tests added
  in Tasks 2–5: the shared classes on both cards, the calendar title, the scheduling gate, the empty offer on B, the
  PROPOSED card with no fragment, a count only on a group of more than one card, the meta line directly under the
  card title.
- [ ] **Step 3: Commit any remaining formatting.** If ktlint reformatted, commit it with the touched files; otherwise
  nothing to commit.

The story is implemented on its branch; open the pull request for review. Do not merge it.
