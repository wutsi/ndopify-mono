# Suivi des Biens, Grouped by Whose Turn It Is — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #557 · **Epic:** #513 (PRD-001) · **Blocked by:** none

**Goal:** The search mandate's match list becomes one *Suivi des biens* section: the cards are grouped by whose turn
it is (Nouveaux · Retenus, À confirmer, À faire, En attente, Sous offre), a summary line gives each group's count, the
accepted match's offer line carries its number, compact price, relevant date and badge, and the narrow *Faire une
offre* action drops under that line. The search's separate *Offres* thread is removed; the listing mandate's *Offres
reçues* is untouched.

**Architecture:** `modules/ndopify-partner-central` only. The grouping is one pure rule in `ui/match/MatchViews` fed
by the open visits and each match's newest offer; `ui/offer/MatchOfferViews` builds the offer line's number, price,
date and badge. `MandateController` reads the matches and offers for a signed search that is `APPROVED` or
`UNDER_OFFER`, passes the offers to the section, drops the search's offer thread, and keeps the draft-deletion flash.
`templates/mandate.html` ports the approved prototype with the shipped card, visit and offer components;
`assets/css/offers.css` adds the narrow action wrap. No server, DTO, endpoint, migration or release.

**Tech Stack:** Kotlin, Spring Boot MVC + Thymeleaf, `RestClient` + `MockRestServiceServer`, `MockMvc` standalone
setup, JUnit 5 + `kotlin.test`, mockito-kotlin, the module's esbuild bundle for its tests.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/557 — the enriched story (its *Context*, *Grouping*, *Acceptance
criteria* and *Prototype (approved 2026-12-06)* sections) is the design artifact. The approved prototype is the
baseline to port, never to redesign:

- `docs/prd/001-offer-process/prototype/mandate-search.html` — `tracking` (default), `under-offer`, `empty`,
  `unavailable`, `visits-unavailable`, `offers-unavailable`, `closed`, `closed-sale` and the #520 baseline states;
- `docs/prd/001-offer-process/prototype/index.html` — the hub's screen 1 and its state links;
- `docs/prd/001-offer-process/prototype/README.md` — the story #557 design note;
- `docs/prd/001-offer-process/prototype/assets/css/app.css` — the card/offer-line composition, including the
  narrow action wrap;
- `docs/prd/001-offer-process/README.md` — PRD-001, the product input.

There is no open story-level prerequisite: #514 (the offer line on an accepted match) and #516 (the listing mandate's
*Offres reçues* and the *Sous offre* mandates) are merged. #518 (expiry), #519 (fall-through) and #520 (close) are
later stories, not prerequisites. No `blockedBy` link is added.

## Global Constraints

- **Module:** `modules/ndopify-partner-central` only. No `ndopify-dto`, `ndopify-server`, `ndopify-web-core`,
  `ndopify-esignature` or `ndopify-web` change; no migration, endpoint, DTO field or release.
- **SOC-1, SOC-4:** one pure grouping rule in `MatchViews`, one offer-line builder in `MatchOfferViews` /
  `OfferLabels`; the controller orchestrates reads and the template renders the view model. No grouping logic in the
  template, the controller or the standing prototype's script beyond mirroring the view model.
- **DRY-1, DRY-4:** one status set (`MatchRules.ORDER`, `ACTIONABLE`, `TAGS`); one group order (`MatchGroup`'s
  ordinal); the summary and the headings both derive from `MatchSectionView.groups`.
- **KISS-1:** no new layer, flag, setting or endpoint. The narrow wrap is one media query on the shipped classes.
- **TDD-1, TDD-2, TDD-3:** each task starts with its failing test, then the implementation; `kotlin.test` assertions,
  mockito-kotlin, `MockRestServiceServer`; a test name states the behaviour.
- **YAGNI-1, YAGNI-5:** no *Retenir* action, no *Envoyer les N biens retenus*, no shortlist UI, no new offer action;
  a `SHORTLISTED` match is displayed and sendable, nothing more.
- **DOC-2, DOC-3:** the changed KDoc and the template's header comment ship in the same PR; the module's `CLAUDE.md`
  does not narrate this behaviour.
- **BIND-1:** no mechanism the repository lacks; the page stays server-rendered and the script does not drive it.
- **DS-1, DS-2, DS-3, DS-5:** the approved prototype is ported with the shipped `.assignment` / `.assignments`,
  `.match__offer-*`, `.status-tag`, `.btn` and tokens; the one page-level exception is `.matches__group-title`
  (the prototype's `--step-h4` group heading, named here and used five times on the page); every state (empty,
  unavailable, visits-unavailable, offers-unavailable) is rendered; no redesign.
- **WEB-1, WEB-2, WEB-3, WEB-5:** the no-JS page carries every group, count, offer line and action; the phone layout
  is the design; the tenant formatter renders every date and amount; no hard-coded pattern or currency.
- **A11Y-1, A11Y-2, A11Y-4, A11Y-6:** the section keeps its `h2`, and each non-empty group is an `h3` under it
  (the prototype's heading, at `--step-h4`); the offer link and button have programmatic names, badges carry words,
  and the action keeps the target size.
- **TEN-2:** the matches, visits, listings and offers reads stay tenant-scoped by the clients' `X-Tenant-ID`
  interceptor; no hand-written tenant predicate.
- **OPS-1:** no new network call; the offers read already exists for a search and is bounded by `RestConfiguration`.
- **PRIV-2:** no new personal data is read, rendered or logged.

## Review Focus

1. **The under-offer search loses its section.** `MatchRules.matched` must stay `APPROVED`-only for offer creation
   and the home; the page's new predicate must include `UNDER_OFFER`, or the *Sous offre* group never renders. Pinned
   by Task 1's `tracked - a signed search` and Task 2's `an under-offer search shows its match section`.
2. **The group rule is duplicated.** A second group order or status map in the controller, the template or the v2
   script is the likely drift; the one source is `MatchViews.group` / `MatchGroup`. Pinned by Task 1's grouping tests
   and Task 3's summary test.
3. **An under-offer search creates an offer.** Widening `MatchRules.matched` instead of adding `tracked` would let
   the offer form and `OfferController` accept an under-offer search; the existing `OfferController` tests must stay
   green. Pinned by Task 1's `matched stays for the offer flow`.
4. **The offer line's date or price is invented.** A hard-coded pattern, the listing's price instead of the offer's,
   or the wrong step's date hides in `MatchOfferViews`; every value goes through `TenantFormatter` and
   `OfferLabels`. Pinned by Task 1's offer-line tests and Task 3's template test.
5. **The draft-deletion flash is orphaned.** Removing the *Offres* thread removes its only host; the flash must
   render in the *Suivi des biens* section. Pinned by Task 3's `the deleted flash sits in the Suivi des biens
   section`.
6. **The summary and the headings disagree.** A count computed twice (once in `MatchSectionView`, once in the
   template) drifts; both use `groups`. Pinned by Task 1's summary test and Task 3's template test.
7. **The listing mandate's received offers are touched.** The *Offres reçues* fragment, read and tests must stay.
   Pinned by Task 2's `a listing mandate keeps its Offres reçues` and Task 3's unchanged template test.
8. **The narrow wrap is missing or the action is not right-aligned.** The media query must cover both the filled
   line and the empty box; the approved prototype is the look. Pinned by the prototype review and Task 3's markup
   test, plus the manual 390/640 px pass.

---

### Task 1: The grouping and offer-line view model

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchGroup.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferCardView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferViews.kt`
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferLabels.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRulesTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferLabelsTest.kt`

**Interfaces:**
- Consumes: the existing `Match`, `MatchStatus`, `OfferSummary`, `OfferStatus`, `VisitCardView`, `TenantFormatter`.
- Produces:
  - `enum class MatchGroup(val label: String) { NEW("Nouveaux · Retenus"), REQUESTED("À confirmer"), TO_DO("À faire"), WAITING("En attente"), UNDER_OFFER("Sous offre") }`
  - `MatchRules.tracked(mandate: Mandate): Boolean` = SEARCH && status in (APPROVED, UNDER_OFFER)
  - `MatchRules.ORDER` = `ACCEPTED, ACTIVE, SHORTLISTED, PROPOSED, EXPIRED`; `Actionable` adds `SHORTLISTED`;
    `TAGS` adds `SHORTLISTED -> Tag("Retenu", "success")`
  - `MatchOfferCardView(offerId, number, href, tag, status: OfferStatus, price: String, date: String, open, reofferable)`
  - `MatchOfferViews.byMatch(offers: List<OfferSummary>, formatter: TenantFormatter, reoffer: Boolean = true): Map<Long, MatchOfferCardView>`
  - `OfferLabels.price(offer, formatter): String`; `OfferLabels.date(offer, formatter): String`
  - `MatchSectionView.offersUnavailable: Boolean = false`; `MatchSectionView.summary: String`
  - `MatchViews.section(..., offers: Map<Long, MatchOfferCardView> = emptyMap()): MatchSectionView`

- [ ] **Step 1: Read the approved prototype's offer line and groups.** Open
  `docs/prd/001-offer-process/prototype/mandate-search.html` (`?state=tracking` and `?state=under-offer`) and
  `README.md`'s story #557 section. The line is the offer number (linked), the compact price with ` / mois` on a
  rental, the relevant date, then the badge; the groups are the five labels in order.

- [ ] **Step 2: Write the failing `MatchRulesTest` cases.**

```kotlin
@Test
fun `tracked - a signed search`() {
    assertTrue(MatchRules.tracked(MANDATE))
    assertTrue(MatchRules.tracked(MANDATE.copy(status = MandateStatus.UNDER_OFFER)))
    assertFalse(MatchRules.tracked(MANDATE.copy(status = MandateStatus.ASSIGNED)))
    assertFalse(MatchRules.tracked(MANDATE.copy(mandateType = MandateType.LISTING)))
}

@Test
fun `matched stays for the offer flow`() {
    assertTrue(MatchRules.matched(MANDATE))
    assertFalse(MatchRules.matched(MANDATE.copy(status = MandateStatus.UNDER_OFFER)))
}

@Test
fun `order and actionable include a kept match`() {
    assertTrue(MatchStatus.SHORTLISTED in MatchRules.ORDER)
    assertTrue(MatchStatus.SHORTLISTED in MatchRules.ACTIONABLE)
    assertTrue(MatchStatus.SHORTLISTED in MatchRules.COUNTED)
    assertTrue(MatchStatus.SHORTLISTED in MatchRules.SEARCHED)
    assertEquals(MandateRules.Tag("Retenu", "success"), MatchRules.tag(MATCH_A.copy(status = MatchStatus.SHORTLISTED)))
}
```

- [ ] **Step 3: Run `MatchRulesTest`; it fails.** `cd modules/ndopify-partner-central && mvn test -Dtest=MatchRulesTest`.

- [ ] **Step 4: Implement `MatchRules.tracked`, add `SHORTLISTED` to `ORDER`/`ACTIONABLE` and its tag.** KDoc
  `tracked` as "the page follows a signed search while it is active or under offer"; leave `matched`'s KDoc and value
  untouched. Keep `SENT` unchanged.

- [ ] **Step 5: Write the failing `MatchViewsTest` grouping table and summary.**

```kotlin
@Test
fun `new and kept share the first group`() {
    val section = section(listOf(MATCH_A, MATCH_A.copy(id = 9004, status = MatchStatus.SHORTLISTED)))

    assertEquals(listOf("Nouveaux · Retenus"), section.groups.map { it.label })
    assertEquals(listOf(MatchStatus.ACTIVE, MatchStatus.SHORTLISTED), section.matches.map { it.status })
    assertEquals(MatchGroup.NEW, section.matches.last().group)
    assertEquals(MandateRules.Tag("Retenu", "success"), section.matches.last().tag)
}

@Test
fun `a requested visit leads a waiting offer`() {
    val section = section(
        listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED)),
        visits = mapOf(9001L to visitCard(status = VisitStatus.REQUESTED)),
        offers = mapOf(9001L to offerCard(status = OfferStatus.WITH_OWNER)),
    )

    assertEquals(MatchGroup.REQUESTED, section.matches.single().group)
    assertEquals(listOf("À confirmer"), section.groups.map { it.label })
}

@Test
fun `the groups follow whose turn it is`() {
    val accepted = MATCH_A.copy(status = MatchStatus.ACCEPTED)
    val cards = listOf(
        accepted to offerCard(status = OfferStatus.DRAFT),                         // TO_DO
        accepted.copy(id = 9002) to offerCard(status = OfferStatus.AWAITING_BUYER), // WAITING
        accepted.copy(id = 9003) to offerCard(status = OfferStatus.OWNER_APPROVED), // UNDER_OFFER
        accepted.copy(id = 9004) to null,                                           // no visit, no offer -> TO_DO
        accepted.copy(id = 9005) to offerCard(status = OfferStatus.BUYER_REFUSED),   // TO_DO
        accepted.copy(id = 9006) to offerCard(status = OfferStatus.CLOSED_BY_ACCEPTANCE), // WAITING
    )
    val section = section(cards.map { it.first }, offers = cards.mapNotNull { (m, o) -> o?.let { m.id to it } }.toMap())
    assertEquals(listOf("À faire", "En attente", "Sous offre"), section.groups.map { it.label })
    assertEquals("À faire (3) · En attente (2) · Sous offre (1)", section.summary)
}

@Test
fun `a confirmed visit with no offer waits`() {
    val section = section(
        listOf(MATCH_A.copy(status = MatchStatus.ACCEPTED)),
        visits = mapOf(9001L to visitCard(status = VisitStatus.CONFIRMED)),
    )
    assertEquals(MatchGroup.WAITING, section.matches.single().group)
}

@Test
fun `an expired match can be sent again`() {
    assertEquals(MatchGroup.TO_DO, section(listOf(MATCH_A.copy(status = MatchStatus.EXPIRED))).matches.single().group)
}

@Test
fun `a proposed match waits`() {
    assertEquals(MatchGroup.WAITING, section(listOf(MATCH_A.copy(status = MatchStatus.PROPOSED))).matches.single().group)
}
```

  Add helpers to the test (or reuse `OfferFixtures`): `offerCard(status)` returns
  `MatchOfferViews.byMatch(listOf(OfferFixtures.RENTAL_SUMMARY.copy(status = status)), FORMATTER)[9008L]!!`.
  `section(matches, visits = …, offers = …)` extends the existing helper with the `offers` map.

- [ ] **Step 6: Run `MatchViewsTest`; it fails.** Expected: `MatchGroup.NEW`/`TO_DO`/`UNDER_OFFER`, `summary` and
  `offers` do not exist.

- [ ] **Step 7: Implement the `MatchGroup` labels and `MatchViews` grouping.** Replace the six old labels with the
  five in `Interfaces`. Add `offers` to `section` and `view`, pass `offers[match.id]` to `group`, and implement:

```kotlin
private fun group(match: Match, visit: VisitCardView?, offer: MatchOfferCardView?): MatchGroup =
    when {
        match.status == MatchStatus.ACTIVE || match.status == MatchStatus.SHORTLISTED -> MatchGroup.NEW
        visit?.status == VisitStatus.REQUESTED -> MatchGroup.REQUESTED
        offer?.status == OfferStatus.DRAFT || offer?.status == OfferStatus.BUYER_SIGNED -> MatchGroup.TO_DO
        offer?.status in REOPENING -> MatchGroup.TO_DO
        offer?.status == OfferStatus.OWNER_APPROVED -> MatchGroup.UNDER_OFFER
        offer?.status in setOf(
            OfferStatus.AWAITING_BUYER, OfferStatus.WITH_AGENT, OfferStatus.WITH_OWNER, OfferStatus.CLOSED_BY_ACCEPTANCE,
        ) -> MatchGroup.WAITING
        match.status == MatchStatus.ACCEPTED && visit == null -> MatchGroup.TO_DO
        match.status == MatchStatus.ACCEPTED -> MatchGroup.WAITING
        match.status == MatchStatus.EXPIRED -> MatchGroup.TO_DO
        else -> MatchGroup.WAITING
    }
```

  `REOPENING = setOf(BUYER_REFUSED, EXPIRED, WITHDRAWN, OWNER_REFUSED)`, shared with `MatchOfferViews` or defined once
  in `OfferLabels`/`MatchOfferViews` and referenced (DRY-1). Keep the sort: requested visits by `expiresAt`, a
  confirmed/checked-in visit before the other waiting cards and by `at`, the rest by score.

- [ ] **Step 8: Write the failing `MatchOfferViewsTest` and `OfferLabelsTest` for the line.**

```kotlin
@Test
fun `the card carries the number, compact price, relevant date and badge`() {
    val card = MatchOfferViews.byMatch(
        listOf(
            OfferFixtures.RENTAL_SUMMARY.copy(
                status = OfferStatus.OWNER_APPROVED,
                ownerDecidedAt = OfferFixtures.DECIDED,
            ),
        ),
        FORMATTER,
    )[9008L]!!

    assertEquals("OFF-2026-000042", card.number)
    assertEquals("/offers/8002", card.href)
    assertEquals("235K FCFA / mois", card.price)
    assertEquals("accord du propriétaire le 10 déc. 2026", card.date)
    assertEquals(OfferStatus.OWNER_APPROVED, card.status)
    assertFalse(card.open)
    assertFalse(card.reofferable)
}

@Test
fun `each status words its date`() {
    val dates = mapOf(
        OfferStatus.DRAFT to "modifiée le 09 déc. 2026",
        OfferStatus.AWAITING_BUYER to "à signer avant le 16 déc. 2026",
        OfferStatus.BUYER_SIGNED to "signée le 09 déc. 2026",
        OfferStatus.BUYER_REFUSED to "refusée le 09 déc. 2026",
        OfferStatus.WITHDRAWN to "retirée le 09 déc. 2026",
        OfferStatus.EXPIRED to "non signée avant le 16 déc. 2026",
        OfferStatus.WITH_AGENT to "envoyée à l'agent du bien le 09 déc. 2026",
        OfferStatus.WITH_OWNER to "modifiée le 09 déc. 2026",
        OfferStatus.OWNER_APPROVED to "accord du propriétaire le 10 déc. 2026",
        OfferStatus.OWNER_REFUSED to "refusée le 10 déc. 2026",
        OfferStatus.CLOSED_BY_ACCEPTANCE to "fermée le 10 déc. 2026",
    )
    dates.forEach { (status, expected) ->
        val offer = OfferFixtures.RENTAL_SUMMARY.copy(
            status = status,
            deadline = OfferFixtures.DEADLINE,
            ownerDecidedAt = OfferFixtures.DECIDED,
            closedAt = OfferFixtures.DECIDED,
        )
        assertEquals(expected, OfferLabels.date(offer, FORMATTER), status.name)
    }
}

@Test
fun `a sale's price has no monthly suffix`() {
    assertEquals(
        "240M FCFA",
        MatchOfferViews.byMatch(listOf(OfferFixtures.SALE_SUMMARY), FORMATTER)[9007L]!!.price,
    )
}
```

- [ ] **Step 9: Run both tests; they fail.** Expected: `price`, `date`, `status`, `formatter` do not exist.

- [ ] **Step 10: Implement `OfferLabels`, `MatchOfferCardView` and `MatchOfferViews.byMatch`.** Add the fields and
  the formatter parameter; `price` calls `MandateLabels.price(offer.price, formatter)`; `date` uses the table above
  with `formatter.date(...)`. Add `status` to the card for the group. KDoc: "the status is the card's group input,
  never displayed; price and date are the card's one line, the tenant's compact amount and date."

- [ ] **Step 11: Add `summary` and `offersUnavailable` to `MatchSectionView`.** `summary` joins
  `groups` with `" · "` as `"${label} (${matches.size})"`; `offersUnavailable` defaults to `false` and is set by the
  controller. Add a test in `MatchViewsTest` for `summary` (the grouping test above covers it).

- [ ] **Step 12: Run the module's affected unit tests; they pass.**
  `cd modules/ndopify-partner-central && mvn test -Dtest='MatchRulesTest,MatchViewsTest,MatchOfferViewsTest,OfferLabelsTest'`.

- [ ] **Step 13: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer
git commit -m "feat(npc): group the search's matches by whose turn it is" -m "Refs #557"
```

---

### Task 2: The controller's reads, the section gate and the flash

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt` (KDoc only)
- Delete: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MandateOfferViews.kt`
- Delete: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MandateOfferView.kt`
- Delete: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-offers.html`
- Delete: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/MandateOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`

**Interfaces:**
- Consumes: `MatchRules.tracked`, `MatchOfferViews.byMatch(offers, formatter, reoffer)`, `MatchSectionView.summary`,
  `MatchSectionView.offersUnavailable`.
- Produces: the model's `matchSection` for an `APPROVED` or `UNDER_OFFER` search; `matchOffers` keyed by match;
  no `offerSection` attribute; the `offerDeleted` flash still set as `offerOutcomeText` / `offerOutcomeStyle`;
  `MatchSectionView.offersUnavailable = (offers == null)`.

- [ ] **Step 1: Write the failing `MandateControllerTest` cases.** Keep the existing listing-side offer tests.

```kotlin
@Test
fun `an under-offer search shows its match section`() {
    withMatches()
    doReturn(APPROVED.copy(status = MandateStatus.UNDER_OFFER)).whenever(mandateClient).get(201)
    doReturn(listOf(matchA.copy(status = MatchStatus.ACCEPTED))).whenever(matchClient).search(any(), any(), any())
    doReturn(listOf(offerSummary(status = OfferStatus.OWNER_APPROVED))).whenever(offerClient).search(201L)

    val section = model(render("/mandates/201"))["matchSection"] as MatchSectionView

    assertEquals(MatchGroup.UNDER_OFFER, section.matches.single().group)
}

@Test
fun `an offers read failure keeps the section and marks offers unavailable`() {
    withMatches()
    doThrow(ResourceAccessException("down")).whenever(offerClient).search(201L)

    val section = model(render("/mandates/201"))["matchSection"] as MatchSectionView

    assertTrue(section.offersUnavailable)
    assertEquals(listOf(9001L, 9003L), section.matches.map { it.id })
}

@Test
fun `an approved search has no offers thread`() {
    withMatches()
    assertNull(model(render("/mandates/201"))["offerSection"])
}
```

- [ ] **Step 2: Run the controller tests; they fail.** Expected: `offerSection` still exists, the under-offer page has
  no `matchSection`, and a failed offers read hides the section.

- [ ] **Step 3: Implement `tracked` in `MandateController`.** `val tracked = MatchRules.tracked(mandate)`; use it for
  `matches`, `visits`, `visitStats`, `listings`, `visitListings`, `visitAgents`, `matchAgents`, `matchSection`,
  `dismissing` and `pendingVisit`. Keep `matched` for `searchStats` (the page's activity line stays off an
  under-offer search; the home's line is unchanged).

- [ ] **Step 4: Build the offer card map once and pass it to the section.** Replace the `offerSection` model
  attribute with:

```kotlin
val matchOffers = MatchOfferViews.byMatch(offers.orEmpty(), formatter(), reoffer = mandate.status == MandateStatus.APPROVED)
model.addAttribute("matchOffers", matchOffers)
```

  In the section block, after `MatchViews.section(...)`:

```kotlin
).copy(visitsUnavailable = cards.unavailable, offersUnavailable = offers == null)
```

  and pass `offers = matchOffers` to `MatchViews.section`. `offers` is read for a search in `APPROVED` and
  `UNDER_OFFER` (`searchThread`), so `offers == null` means the read failed, never a listing mandate.

- [ ] **Step 5: Remove the search's offer thread.** Delete the `offerSection` model attribute, the
  `MandateOfferViews` import and the `fragments/mandate-offers.html` include from `mandate.html` (the template's
  visual port is Task 3). Delete `MandateOfferViews`, `MandateOfferView`, `fragments/mandate-offers.html` and
  `MandateOfferViewsTest`. Keep `receivedOfferSection` and `fragments/mandate-offers-received.html` untouched.

- [ ] **Step 6: Move the draft-deletion flash's home in the controller.** Keep `OFFER_DELETED`, the text and the
  `offerOutcomeText` / `offerOutcomeStyle` attributes; the template renders them in the *Suivi des biens* section
  (Task 3). Update `MandateController`'s class KDoc and the `OfferController` line that says "returns to the
  mandate's *Offres* thread" to "*Suivi des biens* section".

- [ ] **Step 7: Run the controller tests; they pass.**
  `mvn test -Dtest=MandateControllerTest` from the module. Also run `OfferControllerTest` to prove `matched` still
  gates offer creation: `mvn test -Dtest=OfferControllerTest`.

- [ ] **Step 8: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-offers.html \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MandateOfferViews.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MandateOfferView.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/MandateOfferViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt
git commit -m "feat(npc): follow a search's matches under offer" -m "Refs #557"
```

---

### Task 3: Port the approved prototype into the production template and CSS

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `matchSection.summary`, `matchSection.offersUnavailable`, `matchOffers[match.id]` (number, href, price,
  date, tag, reofferable), `offerOutcomeText` / `offerOutcomeStyle`.
- Produces: the `data-matches-section` with the *Suivi des biens* heading, one `data-matches-summary` line, the five
  group labels without counts, the offer flash, one `data-match-offer-line` per accepted match with
  `data-match-offer-price` and `data-match-offer-date`, and the narrow action wrap.

- [ ] **Step 1: Write the failing template tests.** Replace the *Offres* thread tests; keep the listing-side tests.

```kotlin
@Test
fun `the section is Suivi des biens without an intro paragraph`() {
    withMatches(MatchFixtures.MATCH_A)
    val page = render(APPROVED)

    val section = page.selectFirst("[data-matches-section]")!!
    assertEquals("Suivi des biens", section.selectFirst("#matches-title")?.text())
    assertNull(section.selectFirst("[data-matches-intro]"))
    assertEquals(
        "Nouveaux · Retenus (1)",
        section.selectFirst("[data-matches-summary]")?.text()?.replace('\u00a0', ' '),
    )
    assertTrue(section.select(".matches__group-title").all { !it.text().contains("(") })
}

@Test
fun `an accepted offer's line carries its number, price, date and badge`() {
    withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
    doReturn(listOf(offerSummary(status = OfferStatus.WITH_OWNER))).whenever(offerClient).search(201L)

    val line = render(APPROVED).selectFirst("[data-match-offer-line]")!!
    assertEquals("Offre n° OFF-2026-000042", plain(line.selectFirst("[data-match-offer-link]")))
    assertEquals("235K FCFA / mois", plain(line.selectFirst("[data-match-offer-price]")))
    assertEquals("· modifiée le 09 déc. 2026", plain(line.selectFirst("[data-match-offer-date]")))
    assertEquals("Chez le propriétaire", plain(line.selectFirst("[data-match-offer-tag]")))
}

@Test
fun `the deleted flash sits in the Suivi des biens section`() {
    val page = render(get("/mandates/201").flashAttr(MandateController.OFFER_DELETED, 8002L))

    val flash = page.selectFirst("[data-matches-section] [data-offer-flash]")!!
    assertEquals("Brouillon supprimé. Le bien peut de nouveau recevoir une offre.", plain(flash.selectFirst("[data-offer-flash-text]")))
}

@Test
fun `an offers read failure keeps the cards and says the offers are unavailable`() {
    withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
    doThrow(ResourceAccessException("down")).whenever(offerClient).search(201L)

    val page = render(APPROVED)
    assertNotNull(page.selectFirst("[data-matches-section] [data-match]"))
    assertNotNull(page.selectFirst("[data-matches-section] [data-offers-unavailable]"))
    assertNull(page.selectFirst("[data-match-offer-line]"))
}
```

- [ ] **Step 2: Run the template tests; they fail.** Expected: the heading is *Biens correspondants*, the summary
  line is absent, the offer line has no price/date, and the offers failure hides the section.

- [ ] **Step 3: Port the section's shell.** In `templates/mandate.html`:
  - drop the `th:if="${offerSection == null or !offerSection.unavailable}"` from the match section's gate; it is now
    `th:if="${matchSection != null}"`;
  - rename the heading to `Suivi des biens` and keep `id="matches-title"`;
  - add the offers-unavailable warning under the heading, as the approved `offers-unavailable` state does:
    `<div class="alert alert--warning" th:if="${ms.offersUnavailable}" data-offers-unavailable>` with the title
    *Offres indisponibles*, the sentence *Les offres de ce mandat ne peuvent pas être lues pour le moment.* and a
    *Recharger* link to the same page;
  - gate the offer box on the read: `th:if="${match.accepted and !ms.offersUnavailable}"`, so a failed offers read
    leaves the cards without a misleading *Aucune offre* / *Faire une offre*;
  - replace the `<p class="matches__intro">…</p>` paragraph with
    `<p class="matches__intro" data-matches-summary th:if="${!#strings.isEmpty(ms.summary)}" th:text="${ms.summary}">Nouveaux · Retenus (2) · À confirmer (1) · À faire (3) · En attente (1) · Sous offre (1)</p>`;
  - render each non-empty group as `<h3 class="matches__group-title" th:text="${group.label}">Nouveaux · Retenus</h3>`
    (no `(count)`); add its CSS in Step 5;
  - render `offerOutcomeText` / `offerOutcomeStyle` as a `data-offer-flash` alert above the match flash, the same
    `alert alert--success` markup the removed thread used.

- [ ] **Step 4: Port the offer line.** In the match's `data-match-offer-box`, keep the icon, the linked number and
  the badge, and add the price and date between the link and the badge:

```html
<span><strong data-match-offer-price th:text="${offer.price}">235K FCFA / mois</strong><span
    data-match-offer-date th:if="${!#strings.isEmpty(offer.date)}" th:text="| · ${offer.date}|"> · modifiée le 09 déc. 2026</span></span>
```

  Keep the empty box's `Aucune offre` and the `data-match-offer-new` action unchanged. Update the fragment's header
  comment and the `mandate.html` header comment: no search *Offres* thread, the offer line is the card's.

- [ ] **Step 5: Add the group heading and the narrow action wrap.** In `assets/css/home.css`, next to
  `.assignments__group-title` (the listing's proposal groups keep that hint-size paragraph):

```css
/* #557: the match groups are headings, at the approved prototype's h4 group title. */
.matches__group-title {
    font: 600 var(--step-h4) / 1.4 var(--font-body);
}

.matches__group-title + .assignments {
    margin-top: var(--space-2);
}
```

  In `assets/css/offers.css`, under the `.match__offer-new` rule:

```css
/* #557: on a phone the action drops under the offer line, right-aligned; from 640 px it shares the line. The
   .match__offer-box already wraps; the line takes the full width and the auto start margin pushes the button right. */
@media (max-width: 639.98px) {
    .match__offer-line,
    .match__offer-none {
        flex: 1 1 100%;
    }
}
```

  Do not add a new component or token. The prototype's container-query version is replaced by the repository's
  established `640px` breakpoint; the look at 390/768 is the approved one.

- [ ] **Step 6: Run the template tests; they pass.** `mvn test -Dtest=MandateTemplateTest`. Then walk the page at
  390, 640 and 768 px with JavaScript off: the five headings, the summary counts, the offer lines and the wrapped
  action match `docs/prd/001-offer-process/prototype/mandate-search.html?state=tracking`.

- [ ] **Step 7: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/assets/css/home.css \
  modules/ndopify-partner-central/src/main/assets/css/offers.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): show the search's Suivi des biens" -m "Refs #557"
```

---

### Task 4: Update the standing `v2` prototype

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/home.css`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/css/offers.css`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/mandate-search.html` and the production template's
  markup from Task 3.
- Produces: `v2/mandate.html?id=204` (and `?id=201`) with *Suivi des biens*, the five groups, the summary line, the
  offer line and the wrapped action; no *Offres* thread on a search; the listing mandate's *Offres reçues* stays.

- [ ] **Step 1: Port the markup and the script.** In `v2/mandate.html`, rename the section, remove/hide the
  `data-offers` section on a search, add `data-matches-summary`, and make the match card's offer line carry
  `[data-match-offer-price]` and `[data-match-offer-date]`. In `partner-central.js`:
  - `renderMatches`: replace the old `rank`/`groupOf`/`GROUP_LABELS` with the five groups and the precedence in the
    plan's *Grouping* section; read `offerOf(match)` for the offer status; sort requested visits by expiry, confirmed
    visits by date, the rest by score; render the summary line from the groups; keep the refused/dismissed counts.
  - `matchItem`'s offer line: the linked number, the compact price, the date and the badge.
  - `renderOffers`: run only for a listing mandate; leave the search page without the thread.
  - Remove/hide the *Retenir* and *Envoyer les N biens retenus* controls from this page (the approved prototype has
    no such action); keep *Envoyer* and *Écarter* on a new/kept card.
  - The narrow wrap uses the same `@media (max-width: 639.98px)` rule in `v2/assets/css/offers.css`.
- [ ] **Step 2: Update the `v2/README.md`.** Add the #557 record: the five groups, the summary, the offer line, the
  removed search thread, the states, and the approved prototype reference. Keep the file's existing structure.
- [ ] **Step 3: Verify the standing prototype.** Open `v2/mandate.html?id=204` at 390/640/768/1440; the search shows
  *Suivi des biens* (no *Offres*), the five groups and the wrapped action; `?id=203` (a listing mandate) still shows
  *Offres reçues*. The standing prototype is the scripted mock; the no-JS render is the production template checked in
  Task 3. Commit with the Task 3 change or its own commit:

```bash
git add modules/ndopify-partner-central/src/main/html/v2
git commit -m "docs(npc): update the standing mandate prototype for Suivi des biens" -m "Refs #557"
```

---

### Task 5: Documentation and final verification

**Files:**
- Modify: `docs/prd/001-offer-process/README.md`
- Modify: `MEMORY.md` only when the workflow produced a lesson (see the note below)

- [ ] **Step 1: Update PRD-001's screen table.** In §6, replace the *Search mandate — Offres* row with *Search
  mandate — Suivi des biens*: entry point the mandate page; purpose "follow each property by whose turn it is, start
  or follow its offer"; data "property, visit, offer (number, price, date, state), group"; actions "Faire une offre;
  open the offer; confirm/send a visit; dismiss"; roles A; states "new/kept, to confirm, to do, waiting, under offer,
  empty, unavailable, visits/offers unavailable, closed names the offer". Do not change §5.10 (the offers are still
  numbered and listed on the mandate, now on the match cards).

- [ ] **Step 2: Run the module's full verification.**
  `cd modules/ndopify-partner-central && mvn verify`. Expected: ktlint, every unit/MockMvc test and the coverage gate
  pass. The change touches no server test, so MySQL is not needed.

- [ ] **Step 3: Check the diff is only what the story asked.** `git diff --stat` should name the view-model, controller,
  template, CSS, v2 prototype, tests and the PRD row; no `ndopify-dto`, `ndopify-server`, `ndopify-web-core`,
  `ndopify-esignature` or `ndopify-web` file; no unrelated change.

- [ ] **Step 4: Commit the documentation.**

```bash
git add docs/prd/001-offer-process/README.md
git commit -m "docs(prd): name the search mandate's Suivi des biens" -m "Refs #557"
```

- [ ] **Step 5: Record the workflow lesson (only if it still applies).** If the plan's review confirms it, add one
  line to `MEMORY.md` under `## Lessons`: removing a page section orphans the outcome flash it hosts; grep for the
  section's flashes before planning. Then commit it with the publish commit, not a separate one.

---

## Self-Review

**Spec coverage:** AC-1 (Task 3), AC-2 (Task 1 groups + Task 3 headings), AC-3 (Task 1 table), AC-4 (Task 1 summary +
Task 3 line), AC-5 (Task 1 offer line + Task 3 markup), AC-6 (Task 1 `reofferable` + Task 3 action), AC-7 (Task 3
CSS), AC-8 (Task 1 `tracked` + Task 2 under-offer read + Task 3 section), AC-9 (server-rendered template, Task 3),
AC-10 (Task 1 `offersUnavailable`, Task 2 copy, Task 3 warning + visits), AC-11 (Task 2 flash + Task 3 host), AC-12
(Task 1 `outcomes`/dismissed unchanged), AC-13 (Task 2/5 scope check). Every AC has a task.

**Step scan:** Every step names the file, the test or the command and its expected result; the grouping table,
offer-line dates, prices and copy are fixed; no step decides nothing.

**Type consistency:** `MatchGroup` labels and constants, `MatchOfferCardView.status/price/date`,
`MatchOfferViews.byMatch(offers, formatter, reoffer)`, `MatchSectionView.summary/offersUnavailable`,
`MatchViews.section(..., offers)` are used with the same names and types in Tasks 1–3. The `offerCard` test helper
uses `MatchOfferViews.byMatch` with `FORMATTER`.

**Review Focus:** each of the eight lines names the task whose tests pin it; the manual 390/640 pass and the
prototype review cover the visual wrap.
