# A Listing's Received Offer on Its Client's Card — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #596 · **Epic:** #513 (PRD-001) · **Blocked by:** #595, #592

**Goal:** A listing mandate whose listing is published drops its separate *Offres reçues* thread: each client's newest
received offer sits on that client's card in *Propositions et visites*, grouped by whose turn it is, with the fallback
*Ouvrir et transmettre* on the card; a closed mandate keeps a slim *Offres reçues* list.

**Architecture:** `modules/ndopify-partner-central` only. `ui/offer/ReceivedOfferViews` builds one card per received
offer, keyed by match, and the slim closed list; `ui/listing/ListingViews` joins them to the proposal rows and groups
the cards; `MandateController` passes the received read to both; `templates/mandate.html` renders the section and one
shared offer-line fragment with `ui/match`'s search card. The thread fragment survives only for a closed mandate. No
server, DTO, migration or release.

**Tech Stack:** Kotlin, Spring Boot MVC + Thymeleaf, `RestClient` + `MockRestServiceServer`, `MockMvc` standalone
setup, JUnit 5 + `kotlin.test`, mockito-kotlin, jsoup on a real Thymeleaf render, the module's esbuild bundle.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/596 — the enriched story (its *Grooming decisions*,
*Acceptance criteria*, *Assumptions*) is the design artifact. The approved prototype is the baseline to port, never to
redesign: `docs/prd/001-offer-process/prototype/mandate-listing.html` (screen 5, states `published`, `empty`,
`offers-unavailable`, `visits-unavailable`, `under-offer`, `fall-through`, `closed`, `closed-sale`, `closed-empty`,
`closed-offers-unavailable`), its `index.html` hub and its `README.md` #596 note; `docs/prd/001-offer-process/README.md`
PRD-001 §5.10, §6, §9 decision 12.

**Sequencing.** #595 and #592 are merged and deployed first (they are the story's `blockedBy`): #595 keeps an
under-offer search's accepted match readable in the listing's cards, #592 makes an offer reach B only as the fallback.
Start from `main` with both merged; if `templates/mandate.html` has no `[data-listing-proposals]`, or
`ReceivedOfferViews` has no `section`, stop and report — the baseline moved.

## Global Constraints

- **Module:** `modules/ndopify-partner-central` only. No `ndopify-server`, `ndopify-dto`, `ndopify-web-core`,
  `ndopify-esignature`, `ndopify-web`, `pom.xml` or migration change; `Shared code: none`, no release.
- **SOC-1, SOC-4:** grouping, naming and the offer-card fields stay in `ListingViews` / `ReceivedOfferViews`; the
  controller joins the reads and the template renders the view model. No rule in a template or the standing script
  beyond mirroring the view model.
- **DRY-1, DRY-2, DRY-4:** one newest-per-match builder (`ReceivedOfferViews.byMatch`); one offer line for the search
  and the listing page (`fragments/match-offer-line.html`); one group order (`ProposalGroup`'s ordinal); the status
  sets exist once in `OfferRules` / `OfferLabels`.
- **KISS-1:** no new layer, flag, endpoint or client method; the received read, the offer-line classes and the card
  components already exist.
- **YAGNI-1, YAGNI-2:** no server change to read a closed listing's matches, no buyer name on a card before a received
  offer, no *Accepter*, no offer history, no new response field.
- **TDD-2, TDD-3, TDD-4, TDD-7:** every view rule starts from its failing test in the module's existing style
  (`kotlin.test` assertions, mockito-kotlin, the real Thymeleaf render); a test name states the behaviour; the
  template tests assert observable HTML.
- **DOC-2, DOC-3:** the KDoc and the template header comments whose rules the change makes false are updated in the
  same task; the module's `CLAUDE.md` does not narrate this behaviour.
- **WEB-1, WEB-2, WEB-3:** server-rendered, no JavaScript required; every state (empty, offers unavailable, visits
  unavailable, under offer, fall-through, closed and its empty/unavailable variants) is rendered; the page is one
  column at 390 px with no horizontal scroll.
- **A11Y-1, A11Y-4:** the section keeps its `h2` and each non-empty group an `h3` with its count; the offer link and
  the *Ouvrir et transmettre* button carry programmatic names; badges carry words.
- **DS-1, DS-2:** the approved prototype's components only — `.home-section`, `.home-offers`, `.card` / `.match-list`
  / `.match-card`, `.offer-row__*`, `.visit-detail--match`, `.match__offer*`, `.status-tag`, `.agent-card`, `.alert`,
  `.review--reference`, `.offer-list`, `.empty-state`, `.listing-stats`, `.co-brokerage-highlight`. No component,
  variant or token is added; `DESIGN.md` is untouched.
- **TEN-2:** the received, matches, customers and visits reads stay tenant-scoped by the clients' `X-Tenant-ID`
  interceptor; no hand-written tenant predicate.
- **PRIV-2, PRIV-19:** a card names the buyer only as the received offer carries him, never his contact; another
  agent's mandate is never linked nor read for a name; the fixtures and the prototype stay synthetic.
- **BIND-1, OPS-1:** no mechanism or network call the page does not already make — the same `searchByListingMandate`
  read, now also feeding the cards.
- **Invariants:** the offer line is **two rows — the linked number with its status badge, then the compact price with
  its date** — on the search page and the listing page; no state and no host page drops the price or the date; the
  thread's heading on a closed mandate is *Offres reçues*; no offer is accepted from this page.

## Review Focus

1. **The group rule's precedence drifts.** A card with an upcoming visit and an offer with the owner must be *En
   attente*, and a requested visit leads *À confirmer* even with an offer; the first-match order is requested visit →
   offer with the agent → offer with the buyer/owner → running accepted offer → upcoming or hosted visit → accepted
   client → waiting. Pinned by Task 4's precedence tests and Task 5's under-offer/fall-through renders.
2. **Two offer lines drift.** A second copy in the listing template, a conditional date, or a row that migrates into
   the other is the likely regression; the one fragment is shared, its rows are pinned (number + badge, then price +
   date), and the date is never conditional (`OfferLabels.date` always resolves). Pinned by Task 2's search tests and
   Task 5's listing test, which assert the two rows' contents on both pages.
3. **A co-brokered client is named from the wrong source.** Only the received offer's `customerName` may name him; a
   customer read or a mandate link for another agent's client is a privacy break. Pinned by Task 4's naming tests.
4. **The closed list keeps the published thread's furniture.** The intro paragraph, the *Une offre attend votre
   transmission* panel and the *next* action must be gone; the closed panel keeps naming the deal's offer. Pinned by
   Task 5's `closed` render and Task 3's admin card.
5. **A failed offers read looks empty.** The cards must stay (without offer lines) and the section must say the offers
   are unavailable — never *Aucune offre*; and a failed matches/customers read keeps today's no-section behaviour.
   Pinned by Task 5's failure tests.
6. **The action leaks.** *Ouvrir et transmettre* appears only on a `WITH_AGENT` offer and only for the listing's own
   agent (never an admin), once per card. Pinned by Task 3's `transmittable` and Task 4's group tests.

---

### Task 1: Port the approved screen into the standing prototype

The standing prototype is the design record the templates are derived from (`src/main/html/` is never served and
nothing tests it): port the approved PRD delta first; the production tasks then mirror it. The approved CLOSED heading
*Offres reçues* and the always-present offer price and date are part of the port.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/mandate.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`
  (`renderListingProposals`, `renderOffers`, `initReceivedOffer`)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: the approved prototype's screen 5 (`docs/prd/001-offer-process/prototype/mandate-listing.html`), the
  standing page's `[data-listing-proposals]` section and the proposals' `[data-proposal-template]` / `renderListingProposals`
  pipeline.
- Produces: the standing `v2/mandate.html` where a published listing mandate shows the six groups with each client's
  newest offer on its card and its *Ouvrir et transmettre* in *À faire*, no thread; a closed mandate shows the panel
  and the slim *Offres reçues* list.

- [ ] **Step 1: Port the section.** In `v2/mandate.html`, replace the proposals section (the four groups) with the
  approved six-group structure À confirmer · Visites à venir · À faire · Intéressés · En attente · Sous offre, the
  offer line in the shipped `.match__offer` box on each card — the same two-row line as the search page's: row 1 the
  decorative icon, the linked number and the badge, row 2 the compact price and the date — and the *Ouvrir et
  transmettre* link in *À faire* only. Remove the thread from a published or under-offer mandate (the page's *Offres
  reçues* section and its next panel); keep a slim *Offres reçues* list, without cards or intro, for a closed mandate.
  Delete nothing else in `src/main/html/v2/`.

- [ ] **Step 2: Mirror it in the script.** In `renderListingProposals`, group by the view model's order and render the
  two-row offer line (row 1 the linked number and the badge; row 2 the price and the date) per card and the *Ouvrir et
  transmettre* action for a `WITH_AGENT` offer; `renderOffers` renders only the closed mandate's slim list. Keep the
  samples' names and amounts.

- [ ] **Step 3: Render check.** Open `v2/mandate.html?id=203&listing=published` (published listing) and `?id=314`
  (closed listing) at 390, 768 and 1440 px, and with JavaScript off: six groups, the offer on each card, the action
  only in *À faire*, no thread on the published page; on the closed sample the panel and the *Offres reçues* list;
  one column at 390 px. Expected: the approved screen, no console error.

- [ ] **Step 4: Note it.** Add the #596 row to `v2/README.md` (what moved onto the card, the groups, the closed list,
  the removed panels), in the file's existing row style.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/html/v2
git commit -m "docs(npc): port the listing offer cards into the standing prototype" -m "Refs #596"
```

---

### Task 2: One offer line for both mandate pages

The search page's offer line becomes a fragment both pages include, laid out in **exactly two rows**: row 1 the linked
offer number followed by its status badge, row 2 the compact price followed by the event date. The date is always
rendered (it always resolves — `OfferLabels.date`), so no host state can drop the price or the date.

**Files:**
- Create: `modules/ndopify-partner-central/src/main/resources/templates/fragments/match-offer-line.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (the search card's
  `[data-match-offer]` box)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css` (the line's two rows)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `MatchOfferCardView` (`ui/offer/MatchOfferCardView.kt`: `number`, `href`, `price`, `date`, `tag`).
- Produces: `fragments/match-offer-line.html` with the fragment `line(offer)` rendering
  `<div class="match__offer-line" data-match-offer-line>` holding two rows: `div[data-match-offer-head]` with the
  decorative icon, the linked number (`[data-match-offer-link]`) and the badge (`[data-match-offer-tag]`), then
  `p[data-match-offer-facts]` with the price (`[data-match-offer-price]`) and the date (`[data-match-offer-date]`). It
  reads only `offer.number`, `offer.href`, `offer.price`, `offer.date`, `offer.tag`; any view with those five
  properties can call it. Production CSS (`offers.css`): `.match__offer-line` is a column of the two rows,
  `.match__offer-head` a wrapping flex row (icon, number, badge), `.match__offer-facts` at the hint size;
  `.match__offer-none` (the search card's empty box) stays one row.

- [ ] **Step 1: Write the guard test.** In `MandateTemplateTest`, add the case below. It passes on today's markup only
  after the two rows exist; keep its assertions exact — they pin the layout on the search page.

```kotlin
@Test
fun `a search's offer line has the number and badge above, the price and date below`() {
    withMatches(MatchFixtures.MATCH_A.copy(mandateId = 201, status = MatchStatus.ACCEPTED))
    doReturn(listOf(offerSummary(OfferStatus.DRAFT))).whenever(offerClient).search(201L)

    val line = render(APPROVED).selectFirst("[data-match-offer] [data-match-offer-line]")!!
    val head = line.selectFirst("[data-match-offer-head]")!!
    val facts = line.selectFirst("[data-match-offer-facts]")!!

    assertEquals("Offre n° OFF-2026-000042", plain(head.selectFirst("[data-match-offer-link]")))
    assertEquals("/offers/8002", head.selectFirst("[data-match-offer-link]")?.attr("href"))
    assertEquals("Brouillon", plain(head.selectFirst("[data-match-offer-tag]")))
    assertEquals("235K FCFA / mois", plain(facts.selectFirst("[data-match-offer-price]")))
    assertEquals("· modifiée le 09 déc. 2026", plain(facts.selectFirst("[data-match-offer-date]")))
    assertNull(head.selectFirst("[data-match-offer-price]"))
    assertNull(facts.selectFirst("[data-match-offer-tag]"))
}
```

- [ ] **Step 2: Run it.** `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest#a*search*s*offer*line*`
  Expected: FAIL (no `[data-match-offer-head]` / `[data-match-offer-facts]` on today's one-row line).

- [ ] **Step 3: Extract the fragment and lay it out.** Create `fragments/match-offer-line.html` with
  `th:fragment="line(offer)"` and the two rows below; render the date unconditionally (drop
  `th:if="${!#strings.isEmpty(offer.date)}"`) and the badge as today (`status-tag status-tag--${offer.tag.style}`,
  label `offer.tag.label`). Replace the block in the search card with
  `<div th:replace="~{fragments/match-offer-line :: line(${offer})}"></div>`; the card's `th:if="${offer != null}"`
  guard and the empty *Aucune offre* branch stay in `mandate.html`. Add the layout rules to `offers.css`.

```html
<div th:fragment="line(offer)" class="match__offer-line" data-match-offer-line>
    <div class="match__offer-head" data-match-offer-head>
        <span class="match__offer-icon"><svg th:replace="~{fragments/icon :: offer}"></svg></span>
        <a class="match__offer-link" data-match-offer-link th:href="@{${offer.href}}"
           th:text="|Offre n° ${offer.number}|">Offre n° OFF-2026-000042</a>
        <span th:class="|status-tag status-tag--${offer.tag.style}|" th:text="${offer.tag.label}"
              data-match-offer-tag>Brouillon</span>
    </div>
    <p class="match__offer-facts" data-match-offer-facts><strong data-match-offer-price
            th:text="${offer.price}">235K FCFA / mois</strong> <span data-match-offer-date
            th:text="|· ${offer.date}|">· modifiée le 09 déc. 2026</span></p>
</div>
```

- [ ] **Step 4: Run the page tests.** `mvn test -Dtest=MandateTemplateTest,MandateControllerTest,match/MatchTemplateTest`
  Expected: PASS, every existing search-card case included.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/fragments/match-offer-line.html \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/assets/css/offers.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "refactor(npc): one two-row offer line for the search and listing mandate pages" -m "Refs #596"
```

---

### Task 3: The received offer as a card view, and the closed list without a next action

`ReceivedOfferViews` gains one builder per received offer, keyed by match; the thread loses its *next* action
(AC-4 moves it onto the card) and its `listing`/`mayAct` inputs.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt`

**Interfaces:**
- Consumes: `OfferSummary` (`id`, `number`, `matchId`, `status`, `price`, `createdAt`, `modifiedAt`, `customerName`,
  `closedAt`, `closeReason`), `OfferLabels.price/date`, `OfferRules.ended/fallThrough/tag/receivedTag`,
  `MandateLabels.price`.
- Produces:
  - `data class ReceivedOfferCardView(offerId: Long, number: String, href: String, price: String, date: String, tag: MandateRules.Tag, status: OfferStatus, ended: Boolean, buyerName: String?, transmittable: Boolean)` in `ReceivedOfferView.kt`;
  - `fun ReceivedOfferViews.byMatch(offers: List<OfferSummary>, listingMandateId: Long, formatter: TenantFormatter, mayAct: Boolean = true): Map<Long, ReceivedOfferCardView>` — one entry per `matchId > 0`, the newest offer (created last, then the highest id); `href` is `/mandates/<listingMandateId>/offers-received/<offerId>`, `transmittable` is `mayAct && status == OfferStatus.WITH_AGENT`, `ended` is `OfferRules.ended(status, closedAt)`;
  - `fun ReceivedOfferViews.section(offers: List<OfferSummary>?, listingMandate: Mandate, formatter: TenantFormatter): ReceivedOfferSectionView` — the closed mandate's list, `next` gone, `ReceivedOfferNextView` deleted.

- [ ] **Step 1: Write the failing view tests.** In `ReceivedOfferViewsTest`, replace the three `next` tests (`a
  with-agent offer is the next action`, `a non-actor reads the rows without the next action`) with the card cases and
  drop every `section.next` assertion:

```kotlin
@Test
fun `the card carries the offer's number, price, date and B's badge`() {
    val card = ReceivedOfferViews.byMatch(listOf(summary(OfferStatus.WITH_AGENT)), 203, FORMATTER).values.single()

    assertEquals(8010L, card.offerId)
    assertEquals("OFF-2026-000042", card.number)
    assertEquals("/mandates/203/offers-received/8010", card.href)
    assertEquals("235K FCFA / mois", card.price)
    assertEquals("envoyée à l'agent du bien le ${FORMATTER.date(OfferFixtures.DECIDED)}", card.date)
    assertEquals(MandateRules.Tag("À transmettre", "warning"), card.tag)
    assertTrue(card.transmittable)
    assertEquals("Ariane Tchouta", card.buyerName)
}

@Test
fun `an admin sees the card without the transmission`() {
    val card = ReceivedOfferViews.byMatch(listOf(summary(OfferStatus.WITH_AGENT)), 203, FORMATTER, mayAct = false)
        .values.single()

    assertFalse(card.transmittable)
}

@Test
fun `a match keeps its newest offer`() {
    val older = summary(OfferStatus.OWNER_REFUSED).copy(id = 8001, createdAt = OfferFixtures.DECIDED, modifiedAt = OfferFixtures.DECIDED)
    val newer = summary(OfferStatus.WITH_OWNER).copy(id = 8020)

    val cards = ReceivedOfferViews.byMatch(listOf(newer, older), 203, FORMATTER)

    assertEquals(1, cards.size)
    assertEquals(8020L, cards.values.single().offerId)
}

@Test
fun `the closed list has no next action`() {
    val section = ReceivedOfferViews.section(listOf(summary(OfferStatus.WITH_AGENT)), mandate, FORMATTER)

    assertEquals(1, section.rows.size)
    assertFalse(section.unavailable)
    assertTrue(section.rows.single().dateLine.contains("accord de l'acheteur"))
}
```

  Both summaries share the fixture's `matchId`, so the newest is the one created last; `summary(...)`'s default
  `modifiedAt` is `OfferFixtures.DECIDED`, and the newer one keeps the fixture's `createdAt`.

- [ ] **Step 2: Run the tests.** `mvn test -Dtest=ReceivedOfferViewsTest` — Expected: FAIL (no `byMatch`, `section`
  still takes `listing`, `next` still exists).

- [ ] **Step 3: Implement the card and the slim section.** Add `ReceivedOfferCardView` and `byMatch` — reuse
  `row(...)`'s tag/fall-through logic (`tag(status, forListing = true, fallThrough = ...)`), `OfferLabels.price/date`
  and `OfferSummary.customerName.trim().ifEmpty { null }`; delete `ReceivedOfferNextView` and the `section`'s
  `next`/`listing`/`mayAct`; update the KDocs (the class doc's thread paragraph and `section`'s).

- [ ] **Step 4: Run the tests.** Expected: PASS, their existing thread cases included.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView*.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt
git commit -m "feat(npc): build the listing offer cards and the closed offers list" -m "Refs #596"
```

---

### Task 4: The client cards — groups and the co-brokered name

`ListingViews.clients` joins the offer cards to the proposal rows, groups by whose turn it is, and names a co-brokered
client by his received offer.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ProposalGroup.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt` (`ProposalRow`)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt` (`clients`,
  `group`, `compare`)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt`

**Interfaces:**
- Consumes: `ReceivedOfferCardView` (Task 3), `OfferStatus`, `MatchStatus`, `VisitStatus`.
- Produces: `ProposalGroup` = `REQUESTED("À confirmer")`, `UPCOMING("Visites à venir")`, `TO_DO("À faire")`,
  `INTERESTED("Intéressés")`, `WAITING("En attente")`, `UNDER_OFFER("Sous offre")`, in that order;
  `ProposalRow.offer: ReceivedOfferCardView? = null`; `ProposalsView.offersUnavailable: Boolean = false` (true when
  `offers` is null — the read failed); `ListingViews.clients(..., offers: Map<Long, ReceivedOfferCardView>? = emptyMap())`.

- [ ] **Step 1: Write the failing view tests.** Add cases to `ListingViewsTest`, extending its `clients(...)` helper
  with `offers: Map<Long, ReceivedOfferCardView>? = emptyMap()`:

```kotlin
@Test
fun `an offer waiting for the agent is in A faire, the fallback action on its card`() {
    val view = clients(offers = mapOf(9002L to offer(OfferStatus.WITH_AGENT))).proposals

    val row = view.rows.first { it.matchId == 9002L }
    assertEquals(ProposalGroup.TO_DO, row.group)
    assertTrue(row.offer!!.transmittable)
    assertEquals(listOf("À faire", "Intéressés", "En attente"), view.groups.map { it.label })
}

@Test
fun `an offer with the owner is waiting, ahead of an upcoming visit`() {
    val view = clients(
        visits = listOf(visit(status = VisitStatus.CONFIRMED)),
        offers = mapOf(9002L to offer(OfferStatus.WITH_OWNER)),
    ).proposals

    assertEquals(ProposalGroup.WAITING, view.rows.first { it.matchId == 9002L }.group)
    assertEquals(listOf("Intéressés", "En attente"), view.groups.map { it.label })
}

@Test
fun `a requested visit leads with its offer line`() {
    val view = clients(
        visits = listOf(visit()),
        offers = mapOf(9002L to offer(OfferStatus.WITH_OWNER)),
    ).proposals

    assertEquals(ProposalGroup.REQUESTED, view.rows.first { it.matchId == 9002L }.group)
    assertNotNull(view.rows.first { it.matchId == 9002L }.offer)
}

@Test
fun `an accepted offer is under offer, a competing closure is back among the interested`() {
    val accepted = clients(offers = mapOf(9002L to offer(OfferStatus.OWNER_APPROVED))).proposals
    val closed = clients(offers = mapOf(9002L to offer(OfferStatus.OWNER_APPROVED, ended = true))).proposals

    assertEquals(ProposalGroup.UNDER_OFFER, accepted.rows.first { it.matchId == 9002L }.group)
    assertEquals(listOf("Intéressés", "En attente", "Sous offre"), accepted.groups.map { it.label })
    assertEquals(ProposalGroup.INTERESTED, closed.rows.first { it.matchId == 9002L }.group)
    assertEquals(listOf("Intéressés", "En attente"), closed.groups.map { it.label })
}

@Test
fun `an ended offer is back among the interested`() {
    val view = clients(offers = mapOf(9002L to offer(OfferStatus.OWNER_REFUSED))).proposals

    assertEquals(ProposalGroup.INTERESTED, view.rows.first { it.matchId == 9002L }.group)
    assertEquals("Refusée", view.rows.first { it.matchId == 9002L }.offer!!.tag.label)
}

@Test
fun `a co-brokered client is named by its offer, anonymous without one`() {
    val named = clients(offers = mapOf(9003L to offer(OfferStatus.WITH_OWNER, buyer = "Georges Nkoulou"))).proposals
    val anonymous = clients().proposals

    val row = named.rows.first { it.matchId == 9003L }
    assertEquals("Georges Nkoulou", row.client)
    assertNull(row.url)
    assertTrue(row.otherAgent)
    assertEquals("Client d'un autre agent", anonymous.rows.first { it.matchId == 9003L }.client)
}

@Test
fun `a card with no received offer has no offer line`() {
    val view = clients().proposals

    assertTrue(view.rows.all { it.offer == null })
    assertFalse(view.offersUnavailable)
}

@Test
fun `an unreadable offers read flags the section`() {
    val view = clients(offers = null).proposals

    assertTrue(view.offersUnavailable)
    assertEquals(3, view.rows.size)
    assertTrue(view.rows.all { it.offer == null })
}
```

  Add the test helper: `private fun offer(status: OfferStatus, ended: Boolean = false, buyer: String = "Ariane
  Tchouta", id: Long = 8010) = ReceivedOfferCardView(id, "OFF-2026-000042", "/mandates/203/offers-received/$id",
  "235K FCFA / mois", "modifiée le 9 déc. 2026", MandateRules.Tag("Brouillon", "neutral"), status, ended, buyer,
  transmittable = status == OfferStatus.WITH_AGENT)`.

- [ ] **Step 2: Run the tests.** `mvn test -Dtest=ListingViewsTest` — Expected: FAIL (no `TO_DO`, `UNDER_OFFER`,
  `offer`).

- [ ] **Step 3: Implement the rule.** In `ProposalGroup`, insert `TO_DO("À faire")` third and `UNDER_OFFER("Sous
  offre")` last. In `ProposalRow`, add `offer`; in `ProposalsView`, `offersUnavailable = offers == null`. In
  `ListingViews.clients`, pass `offers?.get(match.id)` to each row (null on a failed read) and replace
  `group(match, visit, hosted)` with the first-match rule below; `client` becomes the offer's `buyerName` for another
  agent's client (`mandate == null`), `OTHER_AGENT` otherwise; keep `url`, `agent`, `coBrokerage`, `visit`,
  `hostedVisit`, `sent`, `tag` and the existing ordering (`compare`).

```kotlin
private fun group(match: Match, visit: VisitCardView?, hosted: Boolean, offer: ReceivedOfferCardView?): ProposalGroup =
    when {
        visit?.status == VisitStatus.REQUESTED -> ProposalGroup.REQUESTED
        offer?.status == OfferStatus.WITH_AGENT -> ProposalGroup.TO_DO
        offer?.status == OfferStatus.AWAITING_BUYER || offer?.status == OfferStatus.WITH_OWNER -> ProposalGroup.WAITING
        offer?.status == OfferStatus.OWNER_APPROVED && !offer.ended -> ProposalGroup.UNDER_OFFER
        visit != null && visit.status in setOf(VisitStatus.CONFIRMED, VisitStatus.CHECKED_IN) -> ProposalGroup.UPCOMING
        hosted -> ProposalGroup.UPCOMING
        match.status == MatchStatus.ACCEPTED -> ProposalGroup.INTERESTED
        else -> ProposalGroup.WAITING
    }
```

  A card whose offer ended (refused, expired, withdrawn, closed by acceptance, a closed or fallen-through deal) falls
  through to the visit/interest groups, so its line keeps its badge and no action.

- [ ] **Step 4: Run the tests.** Expected: PASS, the existing proposal/visit cases included.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt
git commit -m "feat(npc): group a listing's client cards by the offer's turn" -m "Refs #596"
```

---

### Task 5: The controller and the page — cards, closed list, states

`MandateController` feeds the received offers to the cards and keeps the slim section for a closed mandate only;
`mandate.html` renders the offer box on each card and the closed list; the thread fragment loses its intro, its next
panel and its published copy.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
  (`render`, `listingClients`)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (the proposals section and the
  received block)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-offers-received.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `ReceivedOfferViews.byMatch/section` (Task 3), `ListingViews.clients(offers = …)` (Task 4), the
  `fragments/match-offer-line.html :: line(offer)` fragment (Task 2).
- Produces: model attribute `receivedOfferSection` set **only** for a LISTING mandate in `CLOSED`; the received read
  still made for `APPROVED`, `UNDER_OFFER` and `CLOSED`; `listingClients(agent, listing, offers, coBrokerage)`; the
  cards' markup `[data-proposal]` with `[data-proposal-offer]` and its offer-line hooks (`data-match-offer-link`,
  `-price`, `-date`, `-tag`) and `[data-proposal-offer-send]` for *Ouvrir et transmettre*.

- [ ] **Step 1: Write the failing controller tests.** Update the #516 cases and add:

```kotlin
@Test
fun `a published listing gives its received offers to the client cards, not a thread`() {
    publishedListing()
    doReturn(listOf(receivedSummary(OfferStatus.WITH_OWNER))).whenever(offerClient).searchByListingMandate(201L)

    val result = mvc.perform(get("/mandates/201")).andReturn()

    assertNull(model(result)["receivedOfferSection"])
    val proposals = (model(result)["listingProposals"] as ListingClientsView).proposals
    assertEquals("/mandates/201/offers-received/8010", proposals.rows.first { it.matchId == 9001L }.offer?.href)
    verify(offerClient).searchByListingMandate(201L)
}

@Test
fun `a closed listing mandate keeps the slim offers list without a thread next action`() {
    doReturn(
        APPROVED.copy(
            mandateType = MandateType.LISTING,
            status = MandateStatus.CLOSED,
            closedAt = date("2026-12-22T10:00:00Z"),
        ),
    ).whenever(mandateClient).get(201)
    doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED))).whenever(offerClient).searchByListingMandate(201L)

    val result = mvc.perform(get("/mandates/201")).andReturn()

    val section = model(result)["receivedOfferSection"] as ReceivedOfferSectionView
    assertEquals(1, section.rows.size)
    assertNull(model(result)["listingProposals"])
}
```

- [ ] **Step 2: Write the failing template tests.** In `MandateTemplateTest`, replace the #516 thread cases with:

```kotlin
@Test
fun `a published listing's card carries its client's offer line, not a thread`() {
    publishedListing()
    doReturn(listOf(receivedSummary(OfferStatus.WITH_OWNER, matchId = 9002))).whenever(offerClient).searchByListingMandate(201L)

    val page = render(listingMandate())

    assertNull(page.selectFirst("[data-offers-received-section]"))
    val card = page.selectFirst("#proposal-9002")!!
    val line = card.selectFirst("[data-proposal-offer] [data-match-offer-line]")!!
    val head = line.selectFirst("[data-match-offer-head]")!!
    val facts = line.selectFirst("[data-match-offer-facts]")!!
    assertEquals("/mandates/201/offers-received/8010", head.selectFirst("[data-match-offer-link]")?.attr("href"))
    assertEquals("Attente du propriétaire", plain(head.selectFirst("[data-match-offer-tag]")))
    assertEquals("235K FCFA / mois", plain(facts.selectFirst("[data-match-offer-price]")))
    assertEquals("· modifiée le 09 déc. 2026", plain(facts.selectFirst("[data-match-offer-date]")))
    assertNull(head.selectFirst("[data-match-offer-price]"))
}

@Test
fun `the card waiting for the agent offers Ouvrir et transmettre once`() {
    publishedListing()
    doReturn(listOf(receivedSummary(OfferStatus.WITH_AGENT, matchId = 9002))).whenever(offerClient).searchByListingMandate(201L)

    val page = render(listingMandate())

    val card = page.selectFirst("#proposal-9002")!!
    val action = card.selectFirst("[data-proposal-offer-send]")!!
    assertEquals("Ouvrir et transmettre", action.text())
    assertEquals("/mandates/201/offers-received/8010", action.attr("href"))
    assertEquals(1, page.select("[data-proposal-offer-send]").size)
    assertEquals("À faire (1)", page.select(".assignments__group-title").first()?.text())
}

@Test
fun `a co-brokered client is named by its offer and keeps its agent card`() {
    publishedListing()
    doReturn(listOf(receivedSummary(OfferStatus.WITH_OWNER, matchId = 9003, buyer = "Georges Nkoulou")))
        .whenever(offerClient).searchByListingMandate(201L)

    val card = render(listingMandate()).selectFirst("#proposal-9003")!!

    assertEquals("Georges Nkoulou", plain(card.selectFirst("[data-proposal-client]")))
    assertNull(card.selectFirst("[data-proposal-link]"))
    assertNotNull(card.selectFirst("[data-agent-card]"))
}

@Test
fun `an under-offer listing keeps its cards and puts the accepted offer in Sous offre`() {
    publishedListing()
    doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.UNDER_OFFER))
        .whenever(mandateClient).get(201)
    doReturn(
        listOf(
            receivedSummary(OfferStatus.OWNER_APPROVED, matchId = 9002),
            receivedSummary(OfferStatus.CLOSED_BY_ACCEPTANCE, matchId = 9003, id = 8011),
        ),
    ).whenever(offerClient).searchByListingMandate(201L)

    val page = render(get("/mandates/201"))

    assertEquals("Sous offre", plain(page.selectFirst("#proposal-9002 [data-match-offer-tag]")))
    assertEquals("Sous offre (1)", page.select(".assignments__group-title").last()?.text())
    assertEquals("Refusée", plain(page.selectFirst("#proposal-9003 [data-match-offer-tag]")))
}

@Test
fun `an unreadable offers read leaves the cards without lines and says so`() {
    publishedListing()
    doThrow(ResourceAccessException("down")).whenever(offerClient).searchByListingMandate(201L)

    val page = render(listingMandate())

    assertEquals(3, page.select("[data-proposal]").size)
    assertNull(page.selectFirst("[data-proposal-offer]"))
    assertTrue(
        page.selectFirst("[data-proposals-offers-unavailable]")!!.text()
            .contains("Les offres de cette annonce ne peuvent pas être lues pour le moment."),
    )
    assertFalse(page.text().contains("Aucune offre"))
}

@Test
fun `a closed listing mandate keeps the Offres recues list and no cards`() {
    doReturn(
        APPROVED.copy(
            mandateType = MandateType.LISTING,
            status = MandateStatus.CLOSED,
            closedAt = date("2026-12-22T10:00:00Z"),
            finalPrice = 235000,
        ),
    ).whenever(mandateClient).get(201)
    doReturn(listOf(receivedSummary(OfferStatus.OWNER_APPROVED))).whenever(offerClient).searchByListingMandate(201L)

    val page = render(get("/mandates/201"))

    assertNull(page.selectFirst("[data-listing-proposals]"))
    val section = page.selectFirst("[data-offers-received-section]")!!
    assertEquals("Offres reçues", section.selectFirst("h2")?.text())
    assertNotNull(section.selectFirst("[data-offers-received-list] .offer-row"))
    assertNull(page.selectFirst("[data-received-next]"))
    assertNull(page.selectFirst("[data-received-next-panel]"))
}
```

  Extend both test files' `receivedSummary(...)` helper with `matchId: Long = 9002` and
  `buyer: String = "Ariane Tchouta"` (passing `matchId` to `offerSummary`, `customerName = buyer`). Import
  `ListingClientsView` and `ReceivedOfferSectionView` in the controller test (or keep the existing fully-qualified
  form). Update the other #516 cases that used the thread: an approved mandate now has no thread, so their assertions
  move to the cards or are deleted.

- [ ] **Step 3: Run the tests.** `mvn test -Dtest=MandateControllerTest,MandateTemplateTest` — Expected: FAIL (no
  `data-proposal-offer`, thread still rendered, `section` still takes four arguments).

- [ ] **Step 4: Implement the controller.** In `render`, after the `received` read, compute
  `val listingOffers = received?.let { ReceivedOfferViews.byMatch(it, mandate.id, formatter(), mayAct = mandate.agentId != null && mandate.agentId == agent.id) }`
  — **null** on a failed read, so the section can flag it, never an empty map; pass it to `listingClients(...)` as its
  new third argument and down to `ListingViews.clients(offers = …)`. Set `receivedOfferSection` only when
  `mandate.mandateType == MandateType.LISTING && mandate.status == MandateStatus.CLOSED`, calling
  `ReceivedOfferViews.section(received, mandate, formatter())`. Update the `render` KDoc's thread/offer paragraph and
  `listingClients`'s KDoc/signature.

- [ ] **Step 5: Implement the template.** In the proposals card, after the summary line and before the agent card,
  render the box when `row.offer != null`:

```html
<div class="match__offer" th:if="${row.offer != null}" data-proposal-offer>
    <div class="match__offer-box">
        <div th:replace="~{fragments/match-offer-line :: line(${row.offer})}"></div>
        <a class="btn btn--secondary btn--compact match__offer-new" th:if="${row.offer.transmittable}"
           data-proposal-offer-send th:href="@{${row.offer.href}}"
           th:attr="aria-label=|Ouvrir et transmettre l'offre n° ${row.offer.number}|">Ouvrir et transmettre</a>
    </div>
</div>
```

  No empty *Aucune offre* box and no *Faire une offre* on this page. At the top of the proposals section, after the
  `h2` and before the visits alert, render the offers' failure:

```html
<div class="alert alert--warning" th:if="${p.offersUnavailable}" data-proposals-offers-unavailable>
    <svg th:replace="~{fragments/icon :: warning}"></svg>
    <div>
        <p class="alert__title">Offres indisponibles</p>
        <p>Les offres de cette annonce ne peuvent pas être lues pour le moment.</p>
        <p><a th:href="@{/mandates/{id}(id=${m.id})}">Recharger</a></p>
    </div>
</div>
```

  In `fragments/mandate-offers-received.html`, remove the intro paragraph and the `offer-ending` next panel; keep the
  unavailable alert, the list and the empty state, and reword the empty state to *Aucune offre reçue : ce mandat a été
  clôturé sans offre.* Update the fragment's header comment and the template's proposals/received comments.

- [ ] **Step 6: Run the tests.** `mvn test -Dtest=MandateControllerTest,MandateTemplateTest,ReceivedOfferViewsTest`
  Expected: PASS.

- [ ] **Step 7: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/mandate-offers-received.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): put a listing's received offer on its client's card" -m "Refs #596"
```

---

### Task 6: The module gate

- [ ] **Step 1: Run the module gate.** `cd modules/ndopify-partner-central && mvn verify` (ktlint, tests, coverage,
  the page-script tests; no MySQL, no server). Expected: `BUILD SUCCESS`.

- [ ] **Step 2: Walk the page states by hand.** With the app on port 8081 and a listing mandate under a published
  listing: the cards carry their offer lines, *Ouvrir et transmettre* only in *À faire*, no *Offres reçues* thread; at
  390 px one column; with JavaScript off the same. On a closed mandate: the panel names the deal's offer and *Offres
  reçues* lists the mandate's offers. Expected: the approved prototype.

- [ ] **Step 3: Commit any formatting fix.** `mvn antrun:run@ktlint-format` on a violation, then commit with the same
  message and `-m "Refs #596"`.
