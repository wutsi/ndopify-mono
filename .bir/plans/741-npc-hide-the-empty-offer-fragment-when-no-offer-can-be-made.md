# Hide the Empty Offer Fragment When No Offer Can Be Made — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #741 · **Epic:** none · **Blocked by:** none

**Goal:** Hide the offer fragment on a *Suivi des correspondances* card when the card has no offer and the signed-in agent cannot make one — listing proposal cards, under-offer search matches and stayed matches — while keeping the filled fragment (and its CTA) on cards with an offer and the empty « Aucune offre » fragment with « Faire une offre » on an approved search's accepted match.

**Architecture:** Partner Central only, at template level. `templates/mandate.html` gates the listing proposal card's `[data-proposal-offer]` block on `row.offer != null` and the search match card's `[data-match-offer]` block on `offer != null or offerUrl != null`; the shared `fragments/match-offer-line.html` keeps its markup and is included only when the fragment should render. No controller or view-model logic, DTO, CSS or JavaScript change — only the template, two KDocs and the template tests. The approved standing prototype delta is already on `main` and is the baseline.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, Maven.

**Spec:** [story #741](https://github.com/wutsi/ndopify-mono/issues/741) — the enriched body, acceptance criteria AC1–AC4, assumptions and approved prototype mapping are the design artifact. Approved prototype (2026-12-17, on `main`): [mandate.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/mandate.html), [partner-central.js](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/js/partner-central.js), [README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md) (*#741* row and *To review #741*).

## File Structure

- `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` — listing proposal card offer fragment gated on `row.offer != null`; search match card offer fragment gated on `offer != null or offerUrl != null`; header and card comments updated.
- `modules/ndopify-partner-central/src/main/resources/templates/fragments/match-offer-line.html` — doc comment only: the empty state renders only alongside a new-offer link; a card that cannot make an offer includes no fragment at all.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt` — `ProposalRow.interested` KDoc only.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` — class KDoc only.
- Tests: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`.

## Global Constraints

- **Scope:** `ndopify-partner-central` only — the mandate template, the fragment comment, two KDocs and `MandateTemplateTest`. No controller or model logic, CSS, JS, component, token, DTO, server, web-core or other-module change (SOC-1, SOC-4, KISS-1, YAGNI-1, YAGNI-2, BIND-1).
- **One fragment, one rule (DRY-1, DRY-4):** the shared `.match__offer.match-fragment` markup and its empty state stay in `fragments/match-offer-line.html`; the two cards only decide whether to include it — a card with an offer, or with a new-offer link (an approved search's accepted match without an offer), includes it; any other card includes no offer fragment. Never add a second offer fragment or restyle its inner markup.
- **Approved prototype is the baseline (DS-5):** the standing prototype delta is already approved and on `main` (`docs/prototype/partner-central/v2/`); do not edit it — port its behavior into the template, not a new visual language. No new CSS, variant, token, component or copy; `.match-fragment--empty` styling stays untouched.
- **Server-rendered, no JavaScript (WEB-1, WEB-2):** the decision lives in the template; every state is in the server HTML; no script is added or changed.
- **Accessibility and copy (A11Y-1, A11Y-2, A11Y-4, WEB-5):** the rendered offer fragment keeps its existing semantic markup, accessible names and French wording; a hidden fragment leaves no focusable control and no empty text; no hard-coded format or currency is added.
- **Tenancy and privacy unchanged (TEN-2, PRIV-2, PRIV-19):** the views already carry tenant-formatted values; no data is added to the template; fixtures stay synthetic.
- **Docs ship with the code (DOC-2, DOC-3):** the template comments, the fragment comment and the two KDocs whose rule this change makes false are updated in the same task; no `AGENTS.md` edit and no change to `docs/references/design/patterns.md` (its *Match fragments* empty-state styling bullet stays true).
- **Tests (TDD-1, TDD-2, TDD-3, TDD-7, TDD-8):** every criterion is pinned by a template test named `AC<n> - …` in `MandateTemplateTest`, using jsoup selectors and `kotlin.test`; tests that pinned the old empty-fragment behavior are replaced, while the filled-offer, offers-unavailable, empty and non-interested tests stay.
- **Verification:** while editing `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`; final `mvn -pl modules/ndopify-partner-central -am verify` (ktlint + full suite + JaCoCo gate; no MySQL or server needed).

## Review Focus

1. **A listing card with no offer still renders an empty fragment (AC1).** The listing proposal card's `[data-proposal-offer]` block must be gated on `row.offer != null` as well as `row.interested and !p.offersUnavailable`; a port that leaves the old gate shows « Aucune offre » on every interested card without an offer. Pinned by Task 1's `AC1 - …` test.
2. **A search card without an offer or action keeps its empty fragment (AC2).** The search gate must be `offer != null or offerUrl != null` after computing `offerUrl`; an under-offer search or a stayed card with no offer has no new-offer URL and must render no offer fragment. Pinned by Task 2's two `AC2 - …` tests (under-offer and stayed).
3. **The approved search's empty fragment or its CTA disappears (AC4).** An accepted match with no offer on a non-stayed `APPROVED` search keeps `offerUrl != null` and renders the empty « Aucune offre » fragment with « Faire une offre »; a gate that tests only `offer != null` hides it or drops the CTA. Pinned by Task 2's `AC4 - …` test and the kept `no offer renders the offer icon before Aucune offre`.
4. **A filled offer fragment or its CTA is hidden (AC3).** A listing card's received offer (with *Ouvrir et transmettre* only for `WITH_AGENT`), a search card's open, closed, re-offerable or stayed offer, and its existing CTA rule must render as before. Watch Thymeleaf precedence: `th:if` runs before `th:with` on the same element, so `offerUrl` is computed in an outer `th:block` before the gated `div` reads it. Pinned by Task 2's `AC3 - …` test, the existing filled-offer tests and the #731 stayed-card tests.
5. **Offers-unavailable, non-interested and other cards drift.** A failed offers read still renders no offer fragment and keeps the *Offres indisponibles* warning; a non-accepted match and a sent, unanswered listing client keep no fragment; the visit fragment and the rest of each card stay unchanged. Pinned by the existing regression tests kept in both tasks.

---

### Task 1: Hide the offer fragment on a listing proposal card without a received offer

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (listing proposal card block and comments)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt` (`ProposalRow.interested` KDoc)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `ProposalRow.interested` and `ProposalRow.offer` (`ReceivedOfferViews.byMatch`, null without a received offer), `ProposalsView.offersUnavailable`, `fragments/match-offer-line.html :: line(offer, ctaUrl, ctaLabel, ctaHook)`.
- Produces: on a listing proposal card, `[data-proposal-offer]` renders only when `row.interested and row.offer != null and !p.offersUnavailable`; a card with a received offer keeps the shared fragment and *Ouvrir et transmettre* only when `row.offer.transmittable`.

- [ ] **Step 1: Write the failing test**

Replace `an interested listing client without an offer reads Aucune offre and has no CTA` in `MandateTemplateTest` with:

```kotlin
@Test
fun `AC1 - an interested listing client without an offer renders no offer fragment`() {
    publishedListing()
    doReturn(emptyList<OfferSummary>()).whenever(offerClient).searchByListingMandate(201L)

    val card = render(listingMandate()).selectFirst("#proposal-9002")!!

    assertNull(card.selectFirst("[data-proposal-offer]"))
    assertNull(card.selectFirst("[data-match-offer-line]"))
    assertNull(card.selectFirst("[data-match-offer-none]"))
    assertNull(card.selectFirst("[data-proposal-offer-send]"))
    assertNull(card.selectFirst("[data-match-offer-new]"))
    assertFalse(card.text().contains("Aucune offre"))
    assertEquals("Sandrine Eboa", plain(card.selectFirst("[data-proposal-client]")))
    assertNotNull(card.selectFirst("[data-proposal-summary]"))
    assertNotNull(card.selectFirst("[data-proposal-link]"))
}
```

Proposal 9002 is the interested own client in the `publishedListing()` fixture; its client, summary and link are the rest of the card that must stay unchanged.

- [ ] **Step 2: Run the test to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: `AC1 - an interested listing client without an offer renders no offer fragment` FAILS on `assertNull(card.selectFirst("[data-proposal-offer]"))` (the empty fragment renders today).

- [ ] **Step 3: Gate the listing proposal card's offer fragment**

In `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`, in the listing proposal card block (~line 370), change the wrapper's `th:if` from `${row.interested and !p.offersUnavailable}` to `${row.interested and row.offer != null and !p.offersUnavailable}`. Keep the `th:with="ctaUrl=${row.offer?.transmittable} ? @{${row.offer.href}} : null"` and the fragment include unchanged. Update the block comment above it and the `listingProposals` header comment to state: the listing's agent never makes an offer, so a client with no received offer renders no offer fragment at all (#741); a transmittable (`WITH_AGENT`) offer keeps *Ouvrir et transmettre*.

In `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt`, update `ProposalRow.interested`'s KDoc to: the other party accepted the listing; only then do the visit and (with a received offer) offer fragments render.

- [ ] **Step 4: Run the test to verify it passes**

Run: the command of Step 2.
Expected: PASS, including the existing `a published listing's card carries its client's offer line, not a thread`, `the card waiting for the agent offers Ouvrir et transmettre once`, `an unreadable offers read leaves the cards without lines and says so`, `a proposed listing client shows no visit or offer fragment` and the proposal/history tests.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): hide the offer fragment on listing cards without an offer" -m "Refs #741"
```

---

### Task 2: Hide the offer fragment on search cards that cannot make an offer; keep it where they can

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (search match card block and comments)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/match-offer-line.html` (doc comment)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` (class KDoc)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `matchOffers[match.id] -> MatchOfferCardView?`, `match.accepted`, `match.stayed`, `m.status.name() == 'APPROVED'`, `offer.reofferable`, `offer.reofferableOnClosedListing`, `MatchSectionView.offersUnavailable`, and the existing `offerUrl` expression in `templates/mandate.html`.
- Produces: on a search match card, `[data-match-offer]` renders only when `match.accepted and !ms.offersUnavailable` and (`offer != null or offerUrl != null`). `offerUrl` is the existing new-offer link (`/mandates/{id}/offers/new?match={match.id}`) for a reofferable offer (or a stayed card's refused/expired ended offer), or for no offer on a non-stayed `APPROVED` search, else null. The fragment markup is unchanged.

- [ ] **Step 1: Write the failing tests**

In `MandateTemplateTest`:

Replace `an under-offer search's accepted match with no offer shows no Faire une offre` with:

```kotlin
@Test
fun `AC2 - an under-offer search's accepted match without an offer renders no offer fragment`() {
    withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
    doReturn(APPROVED.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
    doReturn(emptyList<OfferSummary>()).whenever(offerClient).search(201L)

    val page = render(get("/mandates/201"))
    val section = page.selectFirst("[data-matches-section]")!!
    val card = section.selectFirst("#match-9001")!!

    assertNull(card.selectFirst("[data-match-offer]"))
    assertNull(card.selectFirst("[data-match-offer-line]"))
    assertNull(card.selectFirst("[data-match-offer-none]"))
    assertNull(card.selectFirst("[data-match-offer-new]"))
    assertFalse(card.text().contains("Aucune offre"))
    assertFalse(section.text().contains("Faire une offre"))
    assertNotNull(card.selectFirst("[data-match-title]"))
}

@Test
fun `AC2 - a stayed card without an offer renders no offer fragment`() {
    withStayMatches(listOf(stayedMatch), closed = listOf(closedListing()))

    val card = render(APPROVED).selectFirst("[data-match-id=9001][data-match-stayed]")!!

    assertNull(card.selectFirst("[data-match-offer]"))
    assertNull(card.selectFirst("[data-match-offer-line]"))
    assertNull(card.selectFirst("[data-match-offer-none]"))
    assertNull(card.selectFirst("[data-match-offer-new]"))
    assertFalse(card.text().contains("Aucune offre"))
}
```

Add (the existing filled-offer tests stay):

```kotlin
@Test
fun `AC3 - a card with an offer keeps its filled fragment and its CTA`() {
    withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
    doReturn(listOf(offerSummary(status = OfferStatus.BUYER_REFUSED))).whenever(offerClient).search(201L)

    val searchCard = render(APPROVED).selectFirst("[data-match-id=9001]")!!
    assertEquals("Offre n° OFF-2026-000042", plain(searchCard.selectFirst("[data-match-offer-link]")))
    assertEquals("Refusée par votre client", plain(searchCard.selectFirst("[data-match-offer-tag]")))
    assertEquals("235K FCFA / mois", plain(searchCard.selectFirst("[data-match-offer-price]")))
    assertEquals("Faire une offre", searchCard.selectFirst("[data-match-offer-new]")?.text())

    publishedListing()
    doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002)))
        .whenever(offerClient).searchByListingMandate(201L)

    val listingCard = render(listingMandate()).selectFirst("#proposal-9002")!!
    assertEquals("Offre n° OFF-2026-000042", plain(listingCard.selectFirst("[data-match-offer-link]")))
    assertEquals("À transmettre", plain(listingCard.selectFirst("[data-match-offer-tag]")))
    assertEquals("Ouvrir et transmettre", listingCard.selectFirst("[data-proposal-offer-send]")?.text())
}
```

Rename `no offer shows Aucune offre and Faire une offre` to `AC4 - an approved search's accepted match without an offer keeps the empty fragment and Faire une offre`; its body is unchanged (it asserts the `match-fragment--empty` line, « Aucune offre » and the `Faire une offre` link to `/mandates/201/offers/new?match=9001`).

Keep unchanged the existing regression tests: `no offer renders the offer icon before Aucune offre`, `an offers read failure keeps the cards and says the offers are unavailable`, `a non-accepted match has no action`, `an open offer keeps the card without Faire une offre`, `a closed offer keeps its number and badge and offers Faire une offre again`, `a search under offer offers no Faire une offre anywhere`, `a published listing's card carries its client's offer line, not a thread`, `a proposed listing client shows no visit or offer fragment`, and the #731 stayed tests (`AC1 - a stayed match renders in Terminés after the live groups with its offer line and CTA`, `AC1 - refused stayed offers keep Faire une offre`, `AC1 - withdrawn and closed-by-acceptance stayed offers keep no CTA`).

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — both `AC2 - …` tests fail because the empty fragment still renders; `AC3` and `AC4` pass (they pin the baseline).

- [ ] **Step 2: Gate the search match card's offer fragment on having an offer or a new-offer link**

In `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`, in the search match card block (~lines 520–545), replace the outer `div` with nested `th:block`s so `offerUrl` is computed before the gate:

```html
<th:block th:if="${match.accepted and !ms.offersUnavailable}"
          th:with="offer=${matchOffers[match.id]}">
    <!--/* #731: on a stayed card the existing CTA returns only for a refused
         (buyer or owner) or expired ended offer; withdrawn and
         closed-by-acceptance keep none. Its link is the existing new-offer
         page, which locks a no-longer-published listing. */-->
    <th:block th:with="offerUrl=${((offer != null and (match.stayed ? offer.reofferableOnClosedListing : offer.reofferable)) or (offer == null and !match.stayed and m.status.name() == 'APPROVED'))} ? @{/mandates/{id}/offers/new(id=${m.id},match=${match.id})} : null">
        <div th:if="${offer != null or offerUrl != null}" data-match-offer>
            <div th:replace="~{fragments/match-offer-line :: line(${offer}, ${offerUrl}, 'Faire une offre', 'offer-new')}"></div>
        </div>
    </th:block>
</th:block>
```

Keep the shared fragment include unchanged. Update the offer block comment above it: the fragment renders only when there is an offer or a new-offer link (#741) — an approved, non-stayed search with no offer keeps the empty « Aucune offre » fragment and *Faire une offre*; an under-offer search or a stayed card with no offer renders no offer fragment at all; a card with an offer keeps its filled fragment and the CTA rules above; a failed offers read still shows none, never « Aucune offre ».

Update `fragments/match-offer-line.html`'s doc comment: the empty state (« Aucune offre ») renders only alongside a new-offer link (an approved search's accepted match); a card that cannot make an offer includes no fragment at all (#741) — remove the sentence saying a listing client with no offer reads « Aucune offre » with no CTA.

In `MandateController.kt`'s class KDoc (the offers paragraph), add one sentence: a card with no offer renders the offer fragment only when a new offer can be made (an approved search); listing proposal cards, under-offer searches and stayed cards with no offer render none (#741).

- [ ] **Step 3: Run the tests to verify they pass**

Run: the command of Step 1.
Expected: PASS — including the existing filled-offer tests, the approved-search empty fragment tests, the offers-unavailable tests, the stayed tests and the listing tests.

- [ ] **Step 4: Full verification**

Run: `mvn -pl modules/ndopify-partner-central -am verify`
Expected: BUILD SUCCESS (ktlint, all tests including page-script tests, JaCoCo gate).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/match-offer-line.html \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): hide the offer fragment when no offer can be made" -m "Refs #741"
```

## Acceptance coverage

| # | Criterion | Pinned by |
|---|---|---|
| AC1 | A listing proposal card without a received offer renders no offer fragment | Task 1 `AC1 - …` template test, plus the kept filled-offer, offers-unavailable and non-interested listing tests |
| AC2 | An under-offer search or stayed card without an offer renders no offer fragment | Task 2's two `AC2 - …` template tests (under offer and stayed), plus the kept offers-unavailable test |
| AC3 | A card with an offer keeps its filled fragment and CTA | Task 2 `AC3 - …` template test, the existing search offer-line tests and the #731 stayed tests |
| AC4 | An approved search match without an offer keeps the empty fragment and « Faire une offre » | Task 2 `AC4 - …` template test and the kept `no offer renders the offer icon before Aucune offre` |

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off). Each criterion is server-rendered template logic
proven by the module's Thymeleaf template tests, which render the real template through the controller; the deployed
environment cannot change which fragment the template includes, so no script check on TEST would add anything.

```yaml
- ac: AC1
  type: covered
  title: A listing proposal card without an offer renders no offer fragment
  note: MandateTemplateTest's AC1 test renders the listing proposal card through the real Thymeleaf engine and asserts no offer fragment and no « Aucune offre »; TEST data cannot change which fragment the template includes.

- ac: AC2
  type: covered
  title: An under-offer search or stayed card without an offer renders no offer fragment
  note: MandateTemplateTest's two AC2 tests render an under-offer search and a stayed card with no offer and assert no offer fragment; the gate is template logic, so TEST configuration cannot change it.

- ac: AC3
  type: covered
  title: A card with an offer keeps its filled fragment and CTA
  note: MandateTemplateTest's AC3 test and the existing search offer-line and stayed-card tests pin the filled fragment, its price/date/badge and each CTA; the template is the same on TEST.

- ac: AC4
  type: covered
  title: An approved search match without an offer keeps the empty fragment and Faire une offre
  note: MandateTemplateTest's AC4 test and the offer-icon test pin the empty « Aucune offre » fragment and the « Faire une offre » link to /mandates/201/offers/new?match=9001; TEST configuration cannot change the rendered HTML.
```
