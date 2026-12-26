# #918 Show and make an own Buyer's Offer from its Proposal card: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#918](https://github.com/wutsi/ndopify-mono/issues/918) (`UI: yes`)
**Base:** 4a414a3e5392b4ba3d45b8a99faa5789cdabf5cb
**Builds on:** none
**Prototype (approved):** [`.bir/stories/918/prototype/index.html`](../stories/918/prototype/index.html) (review index;
design note `../stories/918/prototype/readme.html` / `README.md`; sample pages under `../stories/918/prototype/partner-central/`)

**Goal:** On a Listing mandate's *Suivi des correspondances*, the signed-in Agent's own Buyers' Proposal cards show
their newest Offer in every state, read from the Buyer's Search mandate thread as the Search Match card does, offer
*Faire une offre* when the Listing and the Search mandate allow it, and return to the same card through the Offer flow.

**Architecture:** Partner Central only. `ListingViews.offerBox` builds each Proposal card's Offer line and its one
action; `MandateController.listingClients` reads the own Buyers' Search mandate threads in parallel (one secondary
read each, like the Match card); `MandateController` passes the Listing mandate's APPROVED status, the Listing's
`underOffer` flag and whether the agent may act; `mandate.html` renders the shared `match-offer-line` fragment and the
deleted-draft flash; `OfferController` and the Offer form/page templates carry a validated same-origin `back` origin
(the Proposal card) through create, edit, update, delete and the Offer page's links. No server, DTO, e-mail, schedule
field or Visit change.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/CSS; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`,
jsoup.

**Spec:** the story body of #918 (AC1–AC9, *Decisions* of 2026-12-26, *Dependencies, risks and assumptions*) and the
approved prototype `.bir/stories/918/prototype/`. Paths below are relative to `modules/ndopify-partner-central/`
unless noted; the standing prototype is `docs/prototype/partner-central/v2/` at the repository root.

## File Structure

| File | Change |
| --- | --- |
| `src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt` | `ProposalOfferLineView`, `ProposalOfferActionView`; `ProposalRow.offer` / `offerAction` |
| `src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt` | `clients` new parameters; `offerBox`, own-Buyer grouping (`ownGroup`/`listingGroup`), `compare`, copy constants |
| `src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferViews.kt` | `newest(offers)` shared selection rule |
| `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` | `listingMayAct`, `listingClients` reads the own threads and passes the new flags |
| `src/main/resources/templates/mandate.html` | Listing Proposal card's Offer box condition and dynamic CTA; `offerOutcomeText` flash in the listing section; comments |
| `src/main/resources/templates/fragments/match-offer-line.html` | Comment: own Buyer's listing card uses *Faire une offre* too |
| `src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt` | Validated `back` origin on `form`, `create`, `edit`, `update`, `delete`, `showPage` (`reofferUrl`, `origin`) |
| `src/main/resources/templates/offer/form.html` | `backLabel`, hidden `back` input, `backQuery` on conflict offer link and edit Annuler |
| `src/main/resources/templates/offer/show.html` | `origin` on outcome/blocked links; `pageQuery` on Modifier, *Ouvrir l'offre reçue*, delete form action |
| `docs/prototype/partner-central/v2/{mandate.html,assets/js/partner-central.js,offer/new.html,offer/show.html,offer/received.html,README.md}` (repository root) | Fold the approved #918 delta into the standing prototype |
| Tests | `ListingViewsTest`, `MandateControllerTest`, `MandateTemplateTest`, `OfferControllerTest`, `OfferFormTemplateTest`, `OfferTemplateTest` |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, KISS-5, YAGNI-1, API-3.** Partner Central only. No server, DTO, endpoint, configuration,
  e-mail or Visit-lifecycle change. Reuse the shared `match-offer-line` fragment, `OfferRules`, `OfferLabels`,
  `MatchOfferViews`, `ReceivedOfferViews`, `OriginRules` and `VisitCards`; add no new page, CSS, token or variant.
- **DRY-1.** The newest-Offer rule lives once in `MatchOfferViews.newest` (used by `byMatch` and `ListingViews`); the
  Offer box's line, eligibility, CTA and group live once in `ListingViews.offerBox` / `group`; origin validation
  lives in `OriginRules`; the CTA labels and hooks are passed to the shared fragment.
- **TDD-1, TDD-2, TDD-3, TDD-5, TDD-8.** Failing test first; each criterion has a test named after its `AC<n>` at its
  level; standalone `MockMvc`, `kotlin.test`, `mockito-kotlin` and jsoup as the module already does.
- **WEB-1, WEB-2, WEB-3, WEB-5.** The card, the Offer box, its CTA and the return origin are server-rendered and work
  without any script; French copy; dates and amounts through `TenantFormatter` / `OfferLabels`.
- **A11Y-2, A11Y-3, A11Y-6.** Reuse the fragment's numbered link, badge and compact CTA in reading order;
  *Ouvrir et transmettre* keeps its `aria-label` naming the Offer; the empty box exposes *Aucune offre* only with
  *Faire une offre*.
- **SEC-1, SEC-2, AUTH-2, AUTH-4, TEN-2.** `OriginRules.of` accepts only a same-origin home or `/mandates/<id>` path
  with a safe fragment and query; anything else falls back to the Buyer's Search mandate's Match cards. Another
  Agent's Buyer's Search mandate and its Offers are never read or linked; `mayAct` (mandate agent = signed-in agent,
  active mandate) hides every Offer CTA from an admin or an observer. No new endpoint; the server keeps checking
  every read and write.
- **DS-1, DS-2, DS-5.** Port the approved prototype; reuse the shipped `.match__offer.match-fragment`,
  `.match-fragment--empty`, `.match-fragment__body/__head/__icon/__title/__facts/__cta`,
  `btn btn--secondary btn--compact`, status pills and the existing mandate flash. Do not redesign; add no component.
- **PRIV-2, PRIV-19.** The card names only what it already names (Buyer, Offer number, price, date); no new customer
  field, contact or document. Prototype fixtures stay synthetic.
- **DOC-2, DOC-3.** Update the KDoc and template comments whose rule changes; no comment restates the code.
- **Exact copy:** *Aucune offre*, *Faire une offre*, *Ouvrir et transmettre*, *À transmettre*, *Chez le propriétaire*,
  *Refusée*, *Brouillon*, *En attente*, *À faire*, *Sous offre*, *Intéressés*, *Terminés*; the existing
  `OFFER_DELETED_TEXT` ("Brouillon supprimé. Le bien peut de nouveau recevoir une offre.") is unchanged.
- **Do not change:** another Agent's Buyer card, the Visit block / *Planifier une visite*, the Search mandate's Match
  cards, the Offer form/Offer page fields, validation and actions, the server, DTOs, e-mails or the glossary.

## Review Focus

- **Eligibility is one conjunction.** *Faire une offre* requires `mayAct`, not `readOnly`, the Listing mandate
  `APPROVED`, the Listing `PUBLISHED` and not under offer, the Buyer's Search mandate `APPROVED`, the Match
  `ACCEPTED`, and no Offer or a re-offerable ended one; a missing condition is a dead-end CTA (the new-Offer page
  locks it).
- **Own Buyer vs another Agent's Buyer.** An own Buyer reads the Search mandate thread and never the received map; an
  Offer waiting with the Listing's Agent (`WITH_AGENT`) keeps the listing-side *À transmettre* badge, the received
  Offer page link and *Ouvrir et transmettre* on an active mandate. Another Agent's Buyer keeps its card byte for
  byte: received Offer only, no empty box, no *Faire une offre*, its `#proposals-title` origin.
- **Read failure.** Any failed own-thread read marks the whole offers read unavailable: the section says
  *Offres indisponibles* and no card shows an Offer box, never *Aucune offre*; another Agent's Buyer's Offer is hidden
  with it.
- **Origin safety and return.** `back` on the form, create, edit, update, delete and Offer page is validated by
  `OriginRules.of`; a forged or missing origin falls back to today's Search mandate destinations. Delete follows only
  a mandate origin; the home origin keeps today's `/mandates/{id}#offers-title` (where the deletion flash renders).
- **Query separators.** `pageQuery` (`?back=…`) on URLs without a query (edit link, received Offer link, delete form
  action); `backQuery` (`&back=…`) on URLs that already have one (conflict Offer link, edit Annuler, confirmation
  links and form actions). A mixed separator fails the origin tests.
- **Draft deletion flash.** The listing *Suivi des correspondances* section renders `offerOutcomeText` (the
  `offerDeleted` flash) above its cards, as the search section does.
- **Prototype fold.** Bring only the #918 delta into `docs/prototype/partner-central/v2/`; compare each file against
  the baseline before overwriting it. The story prototype's `index.html`, `readme.html`, `README.md` and its
  `partner-central/` layout are records on `bir`, never copied to the baseline.

---

### Task 1: Fold the approved prototype and build the own-Buyer Offer box on the Listing Proposal card

**Files:** Modify `docs/prototype/partner-central/v2/{mandate.html,assets/js/partner-central.js,offer/new.html,offer/show.html,offer/received.html,README.md}` (repository root), `src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt`, `src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt`, `src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferViews.kt`, `src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`, `src/main/resources/templates/mandate.html`, `src/main/resources/templates/fragments/match-offer-line.html`.
**Test:** `ListingViewsTest`, `MandateTemplateTest`, `MandateControllerTest`.

**Interfaces:**
- Produces `ProposalOfferLineView(offerId, number, href, tag, price, date, status, ended = false, reofferable = false)`
  and `ProposalOfferActionView(url, label, hook)`; `ProposalRow.offer: ProposalOfferLineView?`,
  `ProposalRow.offerAction: ProposalOfferActionView?`.
- Produces `MatchOfferViews.newest(offers: Collection<OfferSummary>): OfferSummary?`.
- Produces the new `ListingViews.clients(...)` parameters:
  `ownOffers: List<OfferSummary>? = emptyList()`, `listingMandateApproved: Boolean = false`,
  `listingUnderOffer: Boolean = false`, `mayAct: Boolean = true`.

- [ ] **Step 1: Fold #918 into the standing prototype.** In the repository root, `git fetch origin bir`. For each of
  `mandate.html`, `assets/js/partner-central.js`, `offer/new.html`, `offer/show.html`, `offer/received.html`, the
  story copy under `.bir/stories/918/prototype/partner-central/` differs from `docs/prototype/partner-central/v2/`
  only by #918: read it with `git show origin/bir:.bir/stories/918/prototype/partner-central/<file>`, diff it against
  the baseline file, and copy it over the baseline file. In `docs/prototype/partner-central/v2/README.md`, add one row
  at the end of the *Changes from the current prototype* table (the story README's `## Delta — Partner Central`, one
  paragraph) and a `## To review #918` section at the end with the story README's *Review URLs* table turned into
  baseline-relative paths (`mandate.html?id=203&listing=published` — drop the `partner-central/` prefix and the
  `index.html` row). Never copy the story prototype's `index.html`, `readme.html` or `README.md` to the baseline.
  Commit `docs(prototype): show and make an own Buyer's Offer from its Proposal card (#918)`.

- [ ] **Step 2: Failing view tests in `ListingViewsTest`.** Add `OfferCloseReason` and `OfferSummary` imports, extend
  the `clients(...)` helper with the new parameters and an own-offer summary helper:

  ```kotlin
  private fun clients(
      visits: List<VisitSummary>? = emptyList(),
      hostedVisits: List<CoBrokerageVisitSummary> = emptyList(),
      coBrokerage: CoBrokerage? = null,
      offers: Map<Long, ReceivedOfferCardView>? = emptyMap(),
      ownOffers: List<OfferSummary>? = emptyList(),
      matches: List<Match> = PROPOSALS,
      mandates: Collection<MandateSummary> = SEARCHES,
      listingPublished: Boolean = false,
      listingMandateId: Long? = null,
      listingMandateApproved: Boolean = false,
      listingUnderOffer: Boolean = false,
      mayAct: Boolean = true,
      readOnly: Boolean = false,
  ) = ListingViews.clients(
      matches, mandates, CUSTOMERS, visits, ProfileFixtures.AGENT.id, TENANT, VisitFixtures.NOW, formatter,
      hostedVisits = hostedVisits,
      coBrokerage = coBrokerage,
      offers = offers,
      ownOffers = ownOffers,
      readOnly = readOnly,
      listingPublished = listingPublished,
      listingMandateId = listingMandateId,
      listingMandateApproved = listingMandateApproved,
      listingUnderOffer = listingUnderOffer,
      mayAct = mayAct,
  )

  /** An own Buyer's Offer from their Search mandate thread, as `NdOfferClient.search` returns it. */
  private fun ownOffer(
      status: OfferStatus,
      matchId: Long = 9002,
      id: Long = 8020,
      mandateId: Long = 204,
      modifiedAt: String = "2026-12-09T09:00:00Z",
      closedAt: Date? = null,
      closeReason: OfferCloseReason = OfferCloseReason.UNKNOWN,
      ownerDecidedAt: Date? = null,
  ) = OfferSummary(
      id = id,
      number = "OFF-2026-000042",
      mandateId = mandateId,
      matchId = matchId,
      listingId = 501,
      status = status,
      listingType = ListingType.RENTAL,
      price = Money(235_000, "XAF", PeriodicityType.MONTHLY),
      createdAt = Date.from(Instant.parse("2026-12-09T09:00:00Z")),
      modifiedAt = Date.from(Instant.parse(modifiedAt)),
      closedAt = closedAt,
      closeReason = closeReason,
      ownerDecidedAt = ownerDecidedAt,
  )
  ```

  Adapt the existing tests that put a received offer on an own Buyer's Match (9002, mandate 204):

  - `AC6 - read-only keeps the visit and offer data on the row`: feed `ownOffers = listOf(ownOffer(OfferStatus.WITH_AGENT))`
    with `listingMandateId = 203`, `readOnly = true`; assert `OfferStatus.WITH_AGENT`, `OfferRules.receivedTag(WITH_AGENT)`
    and `assertNull(row.offerAction)`.
  - `an offer waiting for the agent is in A faire, the fallback action on its card`: use another Agent's Match 9003
    (`offers = mapOf(9003L to offer(OfferStatus.WITH_AGENT))`); assert
    `ProposalOfferActionView("/mandates/203/offers-received/8010", "Ouvrir et transmettre", "offer-send")` and the
    groups `["À faire", "Intéressés", "En attente", "Terminés"]`.
  - `an offer with the owner is waiting, ahead of an upcoming visit`, `a requested visit leads with its offer line`,
    `an accepted offer is under offer, a competing closure is back among the interested`: pass
    `ownOffers = listOf(ownOffer(...))` for 9002; the closed accepted offer uses
    `ownOffer(OfferStatus.OWNER_APPROVED, closedAt = Date.from(Instant.parse("2026-12-20T10:00:00Z")))` and stays
    `ProposalGroup.INTERESTED`.
  - `an ended offer is back among the interested` → rename to `an ended received offer is back among the interested`
    and use another Agent's Match 9003 (`offers = mapOf(9003L to offer(OfferStatus.OWNER_REFUSED))`).

  Add the new tests (fixtures: `approvedSearches = SEARCHES.map { it.copy(status = MandateStatus.APPROVED) }`):

  ```kotlin
  @Test
  fun `AC1 - an own Buyer's newest Offer shows on the Proposal card as on the Match card`() {
      val offers = listOf(
          ownOffer(OfferStatus.OWNER_REFUSED, id = 8020, modifiedAt = "2026-12-09T09:00:00Z"),
          ownOffer(OfferStatus.BUYER_REFUSED, id = 8021, modifiedAt = "2026-12-10T09:00:00Z"),
      )
      val view = clients(
          ownOffers = offers,
          mandates = approvedSearches,
          listingMandateId = 203L,
          listingPublished = true,
          listingMandateApproved = true,
      ).proposals

      val row = view.rows.first { it.matchId == 9002L }
      assertEquals(8021L, row.offer?.offerId)
      assertEquals("/offers/8021?back=/mandates/203%23proposal-9002-title", row.offer?.href)
      assertEquals(OfferRules.tag(OfferStatus.BUYER_REFUSED), row.offer?.tag)
      assertEquals("235K\u00A0FCFA / mois", row.offer?.price)
      assertEquals("refusée le 10 déc. 2026", row.offer?.date)
      assertEquals(OfferStatus.BUYER_REFUSED, row.offer?.status)
      assertTrue(row.offer!!.reofferable)
      assertEquals(
          ProposalOfferActionView(
              "/mandates/204/offers/new?match=9002&back=/mandates/203%23proposal-9002-title",
              "Faire une offre",
              "offer-new",
          ),
          row.offerAction,
      )
  }

  @Test
  fun `AC2 - an own Offer with the Listing's Agent keeps the listing side's presentation`() {
      val active = clients(
          ownOffers = listOf(ownOffer(OfferStatus.WITH_AGENT, id = 8021)),
          mandates = approvedSearches,
          listingMandateId = 203L,
          listingPublished = true,
          listingMandateApproved = true,
      ).proposals.rows.first { it.matchId == 9002L }
      assertEquals(
          "/mandates/203/offers-received/8021?back=/mandates/203%23proposal-9002-title",
          active.offer?.href,
      )
      assertEquals(OfferRules.receivedTag(OfferStatus.WITH_AGENT), active.offer?.tag)
      assertEquals(
          ProposalOfferActionView(
              "/mandates/203/offers-received/8021?back=/mandates/203%23proposal-9002-title",
              "Ouvrir et transmettre",
              "offer-send",
          ),
          active.offerAction,
      )

      val ended = clients(
          ownOffers = listOf(ownOffer(OfferStatus.WITH_AGENT, id = 8021)),
          mandates = approvedSearches,
          listingMandateId = 203L,
          listingPublished = true,
          listingMandateApproved = true,
          readOnly = true,
      ).proposals.rows.first { it.matchId == 9002L }
      assertEquals(
          "/mandates/203/offers-received/8021?back=/mandates/203%23proposal-9002-title",
          ended.offer?.href,
      )
      assertNull(ended.offerAction)
  }

  @Test
  fun `AC3 - an eligible own Buyer without an Offer offers Faire une offre`() {
      val row = clients(
          ownOffers = emptyList(),
          mandates = approvedSearches,
          listingMandateId = 203L,
          listingPublished = true,
          listingMandateApproved = true,
      ).proposals.rows.first { it.matchId == 9002L }

      assertNull(row.offer)
      assertEquals(
          ProposalOfferActionView(
              "/mandates/204/offers/new?match=9002&back=/mandates/203%23proposal-9002-title",
              "Faire une offre",
              "offer-new",
          ),
          row.offerAction,
      )
  }

  @Test
  fun `AC3 - a re-offerable ended Offer offers Faire une offre again, an open or closed one does not`() {
      listOf(
          OfferStatus.BUYER_REFUSED,
          OfferStatus.OWNER_REFUSED,
          OfferStatus.EXPIRED,
          OfferStatus.WITHDRAWN,
          OfferStatus.OWNER_APPROVED,
      ).forEach { status ->
          val row = clients(
              ownOffers = listOf(
                  ownOffer(
                      status,
                      closedAt = if (status == OfferStatus.OWNER_APPROVED) Date() else null,
                      closeReason = if (status == OfferStatus.OWNER_APPROVED) OfferCloseReason.FALL_THROUGH else OfferCloseReason.UNKNOWN,
                  ),
              ),
              mandates = approvedSearches,
              listingMandateId = 203L,
              listingPublished = true,
              listingMandateApproved = true,
          ).proposals.rows.first { it.matchId == 9002L }
          assertNotNull(row.offer, status.name)
          assertEquals("Faire une offre", row.offerAction?.label, status.name)
      }
      listOf(
          OfferStatus.DRAFT,
          OfferStatus.AWAITING_BUYER,
          OfferStatus.BUYER_SIGNED,
          OfferStatus.WITH_OWNER,
          OfferStatus.CLOSED_BY_ACCEPTANCE,
          OfferStatus.OWNER_APPROVED,
      ).forEach { status ->
          val row = clients(
              ownOffers = listOf(
                  ownOffer(
                      status,
                      closedAt = if (status == OfferStatus.OWNER_APPROVED) Date() else null,
                  ),
              ),
              mandates = approvedSearches,
              listingMandateId = 203L,
              listingPublished = true,
              listingMandateApproved = true,
          ).proposals.rows.first { it.matchId == 9002L }
          assertNotNull(row.offer, status.name)
          assertNull(row.offerAction, status.name)
      }
  }

  @Test
  fun `AC5 - an own Buyer's card is grouped by its Offer's state as on the Match card`() {
      listOf(
          OfferStatus.DRAFT,
          OfferStatus.BUYER_SIGNED,
          OfferStatus.BUYER_REFUSED,
          OfferStatus.OWNER_REFUSED,
          OfferStatus.EXPIRED,
          OfferStatus.WITHDRAWN,
          OfferStatus.OWNER_APPROVED,
      ).forEach { status ->
          val group = clients(
              ownOffers = listOf(
                  ownOffer(
                      status,
                      closedAt = if (status == OfferStatus.OWNER_APPROVED) Date() else null,
                      closeReason = if (status == OfferStatus.OWNER_APPROVED) OfferCloseReason.FALL_THROUGH else OfferCloseReason.UNKNOWN,
                  ),
              ),
          ).proposals.rows.first { it.matchId == 9002L }.group
          assertEquals(ProposalGroup.TO_DO, group, status.name)
      }
      listOf(
          OfferStatus.AWAITING_BUYER,
          OfferStatus.WITH_AGENT,
          OfferStatus.WITH_OWNER,
          OfferStatus.CLOSED_BY_ACCEPTANCE,
      ).forEach { status ->
          val group = clients(ownOffers = listOf(ownOffer(status))).proposals
              .rows.first { it.matchId == 9002L }.group
          assertEquals(ProposalGroup.WAITING, group, status.name)
      }
      assertEquals(
          ProposalGroup.UNDER_OFFER,
          clients(ownOffers = listOf(ownOffer(OfferStatus.OWNER_APPROVED))).proposals
              .rows.first { it.matchId == 9002L }.group,
      )
      assertEquals(
          ProposalGroup.INTERESTED,
          clients(
              ownOffers = listOf(
                  ownOffer(OfferStatus.OWNER_APPROVED, closedAt = Date.from(Instant.parse("2026-12-20T10:00:00Z"))),
              ),
          ).proposals.rows.first { it.matchId == 9002L }.group,
      )
      assertEquals(
          ProposalGroup.REQUESTED,
          clients(
              visits = listOf(visit()),
              ownOffers = listOf(ownOffer(OfferStatus.DRAFT)),
          ).proposals.rows.first { it.matchId == 9002L }.group,
      )
      assertEquals(
          ProposalGroup.INTERESTED,
          clients(
              ownOffers = emptyList(),
              mandates = approvedSearches,
              listingMandateId = 203L,
              listingPublished = true,
              listingMandateApproved = true,
          ).proposals.rows.first { it.matchId == 9002L }.group,
      )
  }

  @Test
  fun `AC6 - another agent's Buyer keeps its card, no empty box and no Faire une offre`() {
      val view = clients(
          ownOffers = emptyList(),
          mandates = approvedSearches,
          listingMandateId = 203L,
          listingPublished = true,
          listingMandateApproved = true,
      ).proposals

      val other = view.rows.first { it.matchId == 9003L }
      assertTrue(other.otherAgent)
      assertNull(other.offer)
      assertNull(other.offerAction)
      assertEquals(ProposalGroup.INTERESTED, other.group)
  }

  @Test
  fun `AC7 - no Faire une offre on an ineligible own Buyer's card, and an unreadable read flags the section`() {
      fun row(
          ownOffers: List<OfferSummary> = emptyList(),
          mandates: Collection<MandateSummary> = approvedSearches,
          matches: List<Match> = PROPOSALS,
          listingPublished: Boolean = true,
          listingMandateApproved: Boolean = true,
          listingUnderOffer: Boolean = false,
          mayAct: Boolean = true,
          readOnly: Boolean = false,
      ) = clients(
          matches = matches,
          mandates = mandates,
          ownOffers = ownOffers,
          listingMandateId = 203L,
          listingPublished = listingPublished,
          listingMandateApproved = listingMandateApproved,
          listingUnderOffer = listingUnderOffer,
          mayAct = mayAct,
          readOnly = readOnly,
      ).proposals.rows.firstOrNull { it.matchId == 9002L }

      assertEquals("Faire une offre", row()?.offerAction?.label)
      assertNull(row(listingMandateApproved = false)?.offerAction)
      assertNull(row(listingPublished = false)?.offerAction)
      assertNull(row(listingUnderOffer = true)?.offerAction)
      assertNull(row(mayAct = false)?.offerAction)
      assertNull(row(mandates = SEARCHES.map { it.copy(status = MandateStatus.ASSIGNED) })?.offerAction)
      assertNull(
          row(matches = PROPOSALS.map { if (it.id == 9002L) it.copy(status = MatchStatus.PROPOSED) else it })?.offerAction,
      )
      val refused = row(ownOffers = listOf(ownOffer(OfferStatus.OWNER_REFUSED)), listingMandateApproved = false)
      assertNotNull(refused?.offer)
      assertNull(refused?.offerAction)

      val unavailable = clients(ownOffers = null).proposals
      assertTrue(unavailable.offersUnavailable)
      assertTrue(unavailable.rows.all { it.offer == null && it.offerAction == null })
  }

  @Test
  fun `AC8 - an ended Listing mandate shows the own Buyer's Offer read-only`() {
      val row = clients(
          ownOffers = listOf(ownOffer(OfferStatus.OWNER_REFUSED, id = 8021)),
          mandates = approvedSearches,
          listingMandateId = 203L,
          listingPublished = true,
          listingMandateApproved = true,
          readOnly = true,
      ).proposals.rows.first { it.matchId == 9002L }

      assertEquals("/offers/8021?back=/mandates/203%23proposal-9002-title", row.offer?.href)
      assertEquals("Refusée", row.offer?.tag?.label)
      assertNull(row.offerAction)
      assertEquals(ProposalGroup.TO_DO, row.group)
  }
  ```

- [ ] **Step 3: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ListingViewsTest' -Dsurefire.failIfNoSpecifiedTests=false` (repository root). Expected: compile errors on `ProposalOfferLineView`, `ProposalOfferActionView` and the new `clients` parameters.

- [ ] **Step 4: Implement the view models.**
  - In `ListingView.kt`, replace the `ReceivedOfferCardView` import with `com.wutsi.ndopify.offer.dto.OfferStatus`, add the
    two data classes and change `ProposalRow.offer`:

  ```kotlin
  data class ProposalOfferLineView(
      val offerId: Long,
      val number: String,
      val href: String,
      val tag: MandateRules.Tag,
      val price: String,
      val date: String,
      val status: OfferStatus,
      val ended: Boolean = false,
      val reofferable: Boolean = false,
  )

  data class ProposalOfferActionView(
      val url: String,
      val label: String,
      val hook: String,
  )
  ```

  ```kotlin
      val offer: ProposalOfferLineView? = null,
      /** The Offer box's one action (#918): *Faire une offre* or *Ouvrir et transmettre*; null when none can be taken. */
      val offerAction: ProposalOfferActionView? = null,
  ```

  - In `MatchOfferViews.kt`, add `newest` and use it in `byMatch`:

  ```kotlin
  /**
   * A Match's newest Offer: created last, then the highest id, so a closed Offer followed by a new one shows the
   * new one. Shared with the listing Proposal card's own-Buyer Offer (#918).
   */
  fun newest(offers: Collection<OfferSummary>): OfferSummary? =
      offers.maxWithOrNull(compareBy<OfferSummary> { it.createdAt.time }.thenBy { it.id })
  ```

  and `val offer = newest(ofMatch)!!` in `byMatch`.

  - In `ListingViews.kt`, import `MatchOfferViews`, `OfferLabels`, `OfferRules`, `OfferSummary`; add constants
    `NEW_OFFER = "Faire une offre"`, `OPEN_RECEIVED = "Ouvrir et transmettre"`. Add the parameters
    `ownOffers: List<OfferSummary>? = emptyList()`, `listingMandateApproved: Boolean = false`,
    `listingUnderOffer: Boolean = false`, `mayAct: Boolean = true` to `clients`. In `clients`:

  ```kotlin
          val offersUnavailable = offers == null || ownOffers == null
          val canOffer = mayAct && !readOnly && listingMandateApproved && listingPublished && !listingUnderOffer
          ...
          val boxes = visible.associate { match ->
              match.id to offerBox(
                  match,
                  own[match.mandateId],
                  offers?.get(match.id),
                  ownOffers,
                  offersUnavailable,
                  canOffer,
                  listingMandateId,
                  formatter,
                  readOnly,
                  mayAct,
              )
          }
  ```

  sort by `group(it, byMatch[it.id], hosted[it.id] != null, own[it.mandateId] != null, boxes[it.id]?.first).ordinal`
  then `compare(a, b, byMatch, hosted, own, boxes)`; build each row's `client` from `received = offers?.get(match.id)`,
  and set `offer = box?.first`, `offerAction = box?.second`,
  `group = group(match, visit, hostedVisit != null, mandate != null, box?.first)`; set
  `offersUnavailable = offersUnavailable` on `ProposalsView`. Add `offerBox`, `group`, `ownGroup`, `listingGroup` and
  the new `compare`:

  ```kotlin
  private fun offerBox(
      match: Match,
      mandate: MandateSummary?,
      received: ReceivedOfferCardView?,
      ownOffers: List<OfferSummary>?,
      offersUnavailable: Boolean,
      canOffer: Boolean,
      listingMandateId: Long?,
      formatter: TenantFormatter,
      readOnly: Boolean,
      mayAct: Boolean,
  ): Pair<ProposalOfferLineView?, ProposalOfferActionView?> {
      if (offersUnavailable) return null to null
      val origin = listingMandateId?.let { OriginRules.mandate(it, "proposal-${match.id}-title") }
      if (mandate == null) {
          val line = received?.let {
              ProposalOfferLineView(it.offerId, it.number, it.href, it.tag, it.price, it.date, it.status, it.ended)
          }
          val action = received?.takeIf { it.transmittable && !readOnly }?.let {
              ProposalOfferActionView(it.href, OPEN_RECEIVED, "offer-send")
          }
          return line to action
      }
      val newest = MatchOfferViews.newest(ownOffers.orEmpty().filter { it.matchId == match.id })
      val fellThrough = newest != null && OfferRules.fellThrough(newest.status, newest.closedAt, newest.closeReason)
      val reofferable = newest != null && (newest.status in OfferLabels.REOPENING || fellThrough)
      val listingSide = newest?.status == OfferStatus.WITH_AGENT
      val line = newest?.let {
          val closed = OfferRules.ended(it.status, it.closedAt) && !fellThrough
          ProposalOfferLineView(
              offerId = it.id,
              number = it.number,
              href = if (listingSide) {
                  OriginRules.withBack("/mandates/${listingMandateId}/offers-received/${it.id}", origin)
              } else {
                  OriginRules.withBack("/offers/${it.id}", origin)
              },
              tag = if (listingSide) {
                  OfferRules.receivedTag(it.status)
              } else {
                  OfferRules.tag(it.status, closed = closed, fallThrough = fellThrough)
              },
              price = OfferLabels.price(it, formatter),
              date = OfferLabels.date(it, formatter),
              status = it.status,
              ended = OfferRules.ended(it.status, it.closedAt),
              reofferable = reofferable,
          )
      }
      val canMakeOffer = canOffer && mandate.status == MandateStatus.APPROVED && match.status == MatchStatus.ACCEPTED &&
          (newest == null || reofferable)
      val action = when {
          listingSide -> line?.takeIf { mayAct && !readOnly }?.let {
              ProposalOfferActionView(it.href, OPEN_RECEIVED, "offer-send")
          }
          canMakeOffer -> ProposalOfferActionView(
              OriginRules.withBack("/mandates/${mandate.id}/offers/new?match=${match.id}", origin),
              NEW_OFFER,
              "offer-new",
          )
          else -> null
      }
      return line to action
  }

  private fun group(
      match: Match,
      visit: VisitCardView?,
      hosted: Boolean,
      ownBuyer: Boolean,
      offer: ProposalOfferLineView?,
  ): ProposalGroup =
      when {
          match.status == MatchStatus.REJECTED || match.status == MatchStatus.EXPIRED -> ProposalGroup.ENDED
          visit?.status == VisitStatus.REQUESTED -> ProposalGroup.REQUESTED
          ownBuyer && offer != null -> ownGroup(offer) ?: listingGroup(match, visit, hosted, offer)
          else -> listingGroup(match, visit, hosted, offer)
      }

  private fun ownGroup(offer: ProposalOfferLineView): ProposalGroup? = when (offer.status) {
      OfferStatus.DRAFT, OfferStatus.BUYER_SIGNED, OfferStatus.BUYER_REFUSED, OfferStatus.OWNER_REFUSED,
      OfferStatus.EXPIRED, OfferStatus.WITHDRAWN -> ProposalGroup.TO_DO
      OfferStatus.OWNER_APPROVED -> when {
          offer.ended && offer.reofferable -> ProposalGroup.TO_DO
          !offer.ended -> ProposalGroup.UNDER_OFFER
          else -> null
      }
      OfferStatus.AWAITING_BUYER, OfferStatus.WITH_AGENT, OfferStatus.WITH_OWNER,
      OfferStatus.CLOSED_BY_ACCEPTANCE -> ProposalGroup.WAITING
      else -> null
  }

  private fun listingGroup(
      match: Match,
      visit: VisitCardView?,
      hosted: Boolean,
      offer: ProposalOfferLineView?,
  ): ProposalGroup =
      when {
          offer?.status == OfferStatus.WITH_AGENT -> ProposalGroup.TO_DO
          offer?.status == OfferStatus.AWAITING_BUYER || offer?.status == OfferStatus.WITH_OWNER -> ProposalGroup.WAITING
          offer?.status == OfferStatus.OWNER_APPROVED && !offer.ended -> ProposalGroup.UNDER_OFFER
          visit != null && visit.status in setOf(VisitStatus.CONFIRMED, VisitStatus.CHECKED_IN) -> ProposalGroup.UPCOMING
          hosted -> ProposalGroup.UPCOMING
          match.status == MatchStatus.ACCEPTED -> ProposalGroup.INTERESTED
          else -> ProposalGroup.WAITING
      }

  private fun compare(
      a: Match,
      b: Match,
      visits: Map<Long, VisitCardView>,
      hosted: Map<Long, CoBrokerageVisitSummary>,
      own: Map<Long, MandateSummary>,
      boxes: Map<Long, Pair<ProposalOfferLineView?, ProposalOfferActionView?>?>,
  ): Int =
      when (group(a, visits[a.id], hosted[a.id] != null, own[a.mandateId] != null, boxes[a.id]?.first)) {
          ProposalGroup.REQUESTED -> compareNullable(visits[a.id]?.expiresAt, visits[b.id]?.expiresAt)
          ProposalGroup.UPCOMING -> compareNullable(upcomingAt(a.id, visits, hosted), upcomingAt(b.id, visits, hosted))
          else -> compareDescending(a.answeredAt?.time ?: a.proposedAt?.time, b.answeredAt?.time ?: b.proposedAt?.time)
      }
  ```

  Update the `clients` KDoc for the new parameters and the grouping rule.

- [ ] **Step 5: Run** the Step 3 command. Expected: PASS.

- [ ] **Step 6: Wire the controller.** In `MandateController.render`, replace the `listingReadOnly`/`listingOffers`
  block and the `listingClients(...)` call:

  ```kotlin
          val listingReadOnly = mandate.status in MandateRules.ENDED
          val listingMayAct = !listingReadOnly && mandate.agentId != null && mandate.agentId == agent.id
          val listingOffers = received?.let {
              ReceivedOfferViews.byMatch(it, mandate.id, formatter(), mayAct = listingMayAct)
          }
  ```

  and pass `agent, mandate, it, listingOffers, coBrokerage, statuses, listingReadOnly, listingMayAct` to
  `listingClients`. In `listingClients`, add `mandate: Mandate` and `mayAct: Boolean`, read the own threads after the
  `own` set and pass the new `ListingViews.clients` arguments:

  ```kotlin
          val own = candidates.mapNotNull { it.mandate }.filter { it.agentId == agentId }.map { it.id }.toSet()
          // #918: the own Buyers' Offers, read from their Search mandate threads, one parallel read each.
          val ownOffers = if (own.isEmpty()) emptyList() else ownOffers(own.toList())
  ```

  ```kotlin
              ownOffers = ownOffers,
              readOnly = readOnly,
              listingPublished = listing.status == ListingStatus.PUBLISHED,
              listingMandateId = listing.mandateId,
              listingMandateApproved = mandate.status == MandateStatus.APPROVED,
              listingUnderOffer = listing.underOffer,
              mayAct = mayAct,
  ```

  ```kotlin
  private fun ownOffers(ids: List<Long>): List<OfferSummary>? {
      val reads = ids.map { id -> parallel.async { lookup("offers of search mandate $id") { offerClient.search(id) } } }
      val lists = reads.map { it.join() }
      return if (lists.any { it == null }) null else lists.filterNotNull().flatten()
  }
  ```

  Update the `listingClients` KDoc.

- [ ] **Step 7: Port the template.** In `templates/mandate.html`:
  - add the deleted-draft flash in the listing *Suivi des correspondances* section, right after the
    `[data-proposals-offers-unavailable]` alert and before `[data-visits-unavailable]`:

  ```html
                      <div th:if="${offerOutcomeText}" th:class="|alert alert--${offerOutcomeStyle}|" tabindex="-1"
                           th:attr="role=${offerOutcomeStyle == 'error'} ? 'alert' : 'status'" data-offer-flash>
                          <th:block th:if="${offerOutcomeStyle == 'success'}"><svg th:replace="~{fragments/icon :: check('icon')}"></svg></th:block>
                          <th:block th:if="${offerOutcomeStyle == 'warning'}"><svg th:replace="~{fragments/icon :: warning}"></svg></th:block>
                          <th:block th:if="${offerOutcomeStyle == 'error'}"><svg th:replace="~{fragments/icon :: close}"></svg></th:block>
                          <p th:text="${offerOutcomeText}" data-offer-flash-text>Brouillon supprimé. Le bien peut de nouveau recevoir une offre.</p>
                      </div>
  ```

  - replace the listing Proposal card's Offer box with:

  ```html
                                          <div th:if="${row.interested and !p.offersUnavailable and (row.offer != null or row.offerAction != null)}"
                                               data-proposal-offer>
                                              <div th:replace="~{fragments/match-offer-line :: line(${row.offer}, ${row.offerAction?.url}, ${row.offerAction?.label}, ${row.offerAction?.hook})}"></div>
                                          </div>
  ```

  - update the section comment and the template header comment for the new own-Buyer Offer box, *Faire une offre*
    and the deletion flash; in `templates/fragments/match-offer-line.html`, note that an own Buyer's listing proposal
    card also uses *Faire une offre*.

- [ ] **Step 8: Template and controller tests.**
  - In `MandateTemplateTest`, adapt the tests that put a received Offer on own Buyer 9002 (204) to stub
    `offerClient.search(204L)` and the card-anchor href `/mandates/203/offers-received/<id>?back=/mandates/203%23proposal-9002-title`
    (or `/offers/<id>?back=…` for an own Offer page returned by `search(204L)`):
    - `a published listing's card carries its client's offer line, not a thread`: own WITH_OWNER Offer → Offer page
      link `/offers/8010?back=/mandates/203%23proposal-9002-title`, badge *Chez le propriétaire*.
    - `the card waiting for the agent offers Ouvrir et transmettre once`: own WITH_AGENT Offer → received link with
      the card anchor, *Ouvrir et transmettre* once, groups `["Intéressés", "En attente (2)", "Terminés"]`.
    - `an under-offer listing keeps its cards and puts the accepted offer in Sous offre`: stub `search(204L)` with the
      accepted Offer; the Under-offer banner link stays as it is.
    - `a card reads its sent line directly under the title, above its facts and fragments`: stub `search(204L)`.
    - `a closed listing mandate shows its read-only history beside the slim Offres recues list`: stub `search(204L)`
      with the accepted Offer.
    - `an admin reads the cards' offers without Ouvrir et transmettre`: stub `search(204L)` with the WITH_AGENT Offer;
      the line shows, no `[data-proposal-offer-send]`.
    - `AC3 - a listing's received-offer link returns to the mandate`: use another Agent's Match 9003
      (`/mandates/201/offers-received/8010?back=/mandates/201%23proposals-title`).
    - `AC3 - a card with an offer keeps its filled fragment and its CTA`: stub `search(204L)` with the WITH_AGENT
      Offer.
    - `AC5 - an ended listing mandate renders only answered proposals with history-neutral empty copy`: stub
      `search(204L)`; groups `["Intéressés", "En attente", "Terminés"]`, `assertFalse(contains("À faire"))`, card
      link `/mandates/203/offers-received/8010?back=/mandates/203%23proposal-9002-title`.
    - `AC6 - an ended mandate hides CTAs and keeps links, an active one keeps actions`: stub `search(204L)` with the
      WITH_AGENT Offer on both reads; ended link with card anchor, no CTA; active keeps *Ouvrir et transmettre*.

    Add the new template tests (fixtures `publishedListingWithApprovedSearches()`, `receivedSummary(...)`):

  ```kotlin
  @Test
  fun `AC1 - an own Buyer's newest Offer shows with its Offer page link, badge, price and date`() {
      publishedListingWithApprovedSearches()
      doReturn(
          listOf(
              receivedSummary(OfferStatus.BUYER_REFUSED, id = 8067, matchId = 9002, buyer = "Sandrine Eboa")
                  .copy(createdAt = date("2026-12-08T09:00:00Z"), modifiedAt = date("2026-12-08T09:00:00Z")),
              receivedSummary(OfferStatus.OWNER_REFUSED, id = 8066, matchId = 9002, buyer = "Sandrine Eboa"),
          ),
      ).whenever(offerClient).search(204L)

      val card = render(listingMandate()).selectFirst("#proposal-9002")!!

      assertEquals("Offre n° OFF-2026-000042", plain(card.selectFirst("[data-match-offer-link]")))
      assertEquals(
          "/offers/8066?back=/mandates/203%23proposal-9002-title",
          card.selectFirst("[data-match-offer-link]")?.attr("href"),
      )
      assertEquals("Refusée", plain(card.selectFirst("[data-match-offer-tag]")))
      assertEquals("235K FCFA / mois", plain(card.selectFirst("[data-match-offer-price]")))
      assertEquals("· refusée le 11 déc. 2026", plain(card.selectFirst("[data-match-offer-date]")))
      val action = card.selectFirst("[data-match-offer-new]")!!
      assertEquals("Faire une offre", action.text())
      assertEquals(
          "/mandates/204/offers/new?match=9002&back=/mandates/203%23proposal-9002-title",
          action.attr("href"),
      )
      assertNull(card.selectFirst("[data-proposal-offer-send]"))
  }

  @Test
  fun `AC3 - an eligible own Buyer with no Offer shows Aucune offre and Faire une offre`() {
      publishedListingWithApprovedSearches()
      doReturn(emptyList<OfferSummary>()).whenever(offerClient).search(204L)

      val card = render(listingMandate()).selectFirst("#proposal-9002")!!

      val line = card.selectFirst("[data-proposal-offer] [data-match-offer-line]")!!
      assertTrue(line.hasClass("match-fragment--empty"))
      assertEquals("Aucune offre", plain(line.selectFirst("[data-match-offer-none] .match-fragment__title")))
      val action = card.selectFirst("[data-match-offer-new]")!!
      assertEquals("Faire une offre", action.text())
      assertEquals(
          "/mandates/204/offers/new?match=9002&back=/mandates/203%23proposal-9002-title",
          action.attr("href"),
      )
  }

  @Test
  fun `AC3 AC7 - no Faire une offre when the Listing mandate is not approved or the offers read fails`() {
      publishedListingWithApprovedSearches()
      doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.UNDER_OFFER))
          .whenever(mandateClient).get(201)

      val card = render(get("/mandates/201")).selectFirst("#proposal-9002")!!
      assertNull(card.selectFirst("[data-proposal-offer]"))
      assertNull(card.selectFirst("[data-match-offer-new]"))

      publishedListingWithApprovedSearches()
      doThrow(ResourceAccessException("down")).whenever(offerClient).search(204L)

      val page = render(listingMandate())
      assertNotNull(page.selectFirst("[data-proposals-offers-unavailable]"))
      assertTrue(page.select("[data-proposal-offer]").isEmpty())
      assertFalse(page.text().contains("Aucune offre"))
  }

  @Test
  fun `AC5 - an own Buyer's card is grouped by its Offer's state`() {
      publishedListingWithApprovedSearches()
      doReturn(listOf(receivedSummary(OfferStatus.DRAFT, id = 8041, matchId = 9002, buyer = "Sandrine Eboa")))
          .whenever(offerClient).search(204L)

      val page = render(listingMandate())

      val headings = page.select("[data-listing-proposals] h3.assignments__group-title")
      assertEquals(listOf("À faire", "Intéressés", "En attente", "Terminés"), headings.map { it.text() })
      assertNotNull(headings.first { it.text() == "À faire" }.nextElementSibling()?.selectFirst("#proposal-9002"))
      assertEquals("Brouillon", plain(page.selectFirst("#proposal-9002 [data-match-offer-tag]")))
      assertNull(page.selectFirst("#proposal-9002 [data-match-offer-new]"))
  }

  @Test
  fun `AC8 - an ended Listing mandate shows the own Buyer's newest Offer read-only`() {
      val answered = ListingViewsTest.PROPOSALS.filter {
          it.status == MatchStatus.ACCEPTED || it.status == MatchStatus.REJECTED
      }
      endedListing(MandateStatus.CANCELLED, ListingStatus.CANCELLED, answered)
      doReturn(listOf(receivedSummary(OfferStatus.OWNER_REFUSED, id = 8066, matchId = 9002, buyer = "Sandrine Eboa")))
          .whenever(offerClient).search(204L)

      val card = render(get("/mandates/201")).selectFirst("#proposal-9002")!!

      assertEquals(
          "/offers/8066?back=/mandates/203%23proposal-9002-title",
          card.selectFirst("[data-match-offer-link]")?.attr("href"),
      )
      assertEquals("Refusée", plain(card.selectFirst("[data-match-offer-tag]")))
      assertNull(card.selectFirst("[data-match-offer-new]"))
      assertNull(card.selectFirst("[data-proposal-offer-send]"))
  }

  @Test
  fun `a deleted draft returns to the listing Proposal card with its flash`() {
      publishedListing()
      doReturn(listingMandate()).whenever(mandateClient).get(201)

      val page = render(get("/mandates/201").flashAttr(MandateController.OFFER_DELETED, 8010L))

      val flash = page.selectFirst("[data-listing-proposals] [data-offer-flash]")!!
      assertTrue(flash.hasClass("alert--success"))
      assertEquals(
          "Brouillon supprimé. Le bien peut de nouveau recevoir une offre.",
          plain(flash.selectFirst("[data-offer-flash-text]")),
      )
  }
  ```

  - In `MandateControllerTest`, adapt the own-Buyer tests to `offerClient.search(204L)` and the `/mandates/203/...`
    card origin (the fixture's listing 501 has `mandateId = 203`, as #862's schedule tests already expect):
    `AC5 - a cancelled listing mandate reads received offers with no action` (expects the card-anchor href and
    `assertNull(row.offerAction)`; active part expects `offerAction?.label == "Ouvrir et transmettre"`),
    `AC1 - a cancelled listing mandate keeps its proposal-history offer link without a CTA` (card anchor, no action),
    `a published listing gives its received offers to the client cards, not a thread` (use another Agent's Match 9003
    for the received card, verify `search(204L)` and `search(207L)` are read),
    `a closed listing mandate shows its read-only history beside the slim offers list` (stub `search(204L)` with the
    accepted Offer).

- [ ] **Step 9: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ListingViewsTest,MandateTemplateTest,MandateControllerTest,MatchOfferViewsTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS. Run the full module tests
  `mvn -pl modules/ndopify-partner-central -am test`. Commit `feat(npc): show an own Buyer's Offer on the Listing Proposal card`.

### Task 2: Carry the Listing Proposal card as the Offer flow's return origin

**Files:** Modify `src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`,
`src/main/resources/templates/offer/form.html`, `src/main/resources/templates/offer/show.html`.
**Test:** `OfferControllerTest`, `OfferFormTemplateTest`, `OfferTemplateTest`.

**Interfaces:**
- Consumes `OriginRules.of`, `OriginRules.withBack`, `OriginRules.suffix` and `OfferController`'s existing `offerUrl(offerId, outcome, back)`.
- Produces `OfferController.BACK_LABEL = "← Suivi des correspondances"`; the new-Offer form, create, edit, update and
  Offer page accept `back` (`@RequestParam(required = false) back: String?`); delete accepts `back`.

- [ ] **Step 1: Failing controller tests in `OfferControllerTest`.** Add after `delete - a refused or failed deletion comes back safely`:

  ```kotlin
  // #918: the Listing Proposal card as the Offer flow's return origin

  @Test
  fun `form keeps a validated Listing Proposal card origin`() {
      val back = "/mandates/203#proposal-2061-title"
      val result = mvc.perform(get("/mandates/204/offers/new").param("match", "9008").param("back", back)).andReturn()

      assertEquals(back, model(result)["back"])
      assertEquals("← Suivi des correspondances", model(result)["backLabel"])
      assertEquals(back, model(result)["backOrigin"])
  }

  @Test
  fun `form ignores a foreign origin and keeps the search matches default`() {
      val result = mvc.perform(
          get("/mandates/204/offers/new").param("match", "9008").param("back", "https://evil.example/x"),
      ).andReturn()

      assertEquals("/mandates/204#matches-title", model(result)["back"])
      assertNull(model(result)["backOrigin"])
  }

  @Test
  fun `form on the home origin reads Accueil`() {
      val result = mvc.perform(
          get("/mandates/204/offers/new").param("match", "9008").param("back", "/#home-offers-title"),
      ).andReturn()

      assertEquals("/#home-offers-title", model(result)["back"])
      assertEquals("← Accueil", model(result)["backLabel"])
  }

  @Test
  fun `create keeps the Listing Proposal card origin on the new draft's page`() {
      doReturn(8002L).whenever(offerClient).create(any())

      val result = mvc.perform(
          renderForm(
              "rent" to "235 000",
              "advanceRent" to "3",
              "securityDeposit" to "2",
              "leaseTerm" to "12",
              "back" to "/mandates/203#proposal-2061-title",
          ),
      ).andReturn()

      assertEquals(
          "redirect:/offers/8002?outcome=created&back=/mandates/203%23proposal-2061-title",
          result.modelAndView?.viewName,
      )
  }

  @Test
  fun `create refused on a server error keeps the origin on the form`() {
      doThrow(badRequest("price")).whenever(offerClient).create(any())

      val result = mvc.perform(
          renderForm(
              "rent" to "300 000",
              "advanceRent" to "0",
              "securityDeposit" to "0",
              "leaseTerm" to "12",
              "back" to "/mandates/203#proposal-2061-title",
          ),
      ).andReturn()

      assertEquals("offer/form", result.modelAndView?.viewName)
      assertEquals("/mandates/203#proposal-2061-title", model(result)["back"])
      assertEquals("/mandates/203#proposal-2061-title", model(result)["backOrigin"])
  }

  @Test
  fun `edit and update keep the origin`() {
      val back = "/mandates/203#proposal-2061-title"
      val edit = mvc.perform(get("/mandates/204/offers/8002/edit").param("back", back)).andReturn()
      assertEquals("offer/form", edit.modelAndView?.viewName)
      assertEquals(back, model(edit)["back"])
      assertEquals(back, model(edit)["backOrigin"])

      val update = mvc.perform(
          updateForm(
              "version" to "4",
              "rent" to "235 000",
              "advanceRent" to "3",
              "securityDeposit" to "2",
              "leaseTerm" to "12",
              "back" to back,
          ),
      ).andReturn()
      assertEquals(
          "redirect:/offers/8002?outcome=updated&back=/mandates/203%23proposal-2061-title",
          update.modelAndView?.viewName,
      )
  }

  @Test
  fun `update on a moved-on mandate returns to the origin with changed`() {
      doThrow(conflict(ErrorCode.OFFER_VERSION_CONFLICT)).whenever(offerClient).update(eq(8002L), any())
      doReturn(null).whenever(offerClient).get(8002L)

      val result = mvc.perform(
          updateForm(
              "version" to "4",
              "rent" to "235 000",
              "advanceRent" to "3",
              "securityDeposit" to "2",
              "leaseTerm" to "12",
              "back" to "/mandates/203#proposal-2061-title",
          ),
      ).andReturn()

      assertEquals("redirect:/mandates/203#proposal-2061-title", result.modelAndView?.viewName)
      assertEquals(MandateController.CHANGED, result.flashMap[MandateController.OUTCOME])
  }

  @Test
  fun `delete returns to a validated mandate origin with the deleted draft flash`() {
      val result = mvc.perform(
          post("/offers/8002/delete").param("back", "/mandates/203#proposal-2061-title"),
      ).andReturn()

      verify(offerClient).delete(8002L)
      assertEquals("redirect:/mandates/203#proposal-2061-title", result.modelAndView?.viewName)
      assertEquals(8002L, result.flashMap[MandateController.OFFER_DELETED])
  }

  @Test
  fun `delete ignores a home or foreign origin and keeps today's destination`() {
      listOf("/#home-offers-title", "https://evil.example/mandates/203").forEach { back ->
          val result = mvc.perform(post("/offers/8002/delete").param("back", back)).andReturn()

          assertEquals("redirect:/mandates/204#offers-title", result.modelAndView?.viewName, back)
      }
  }
  ```

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferControllerTest' -Dsurefire.failIfNoSpecifiedTests=false` (repository root). Expected: failures/errors on the new origin assertions (unsupported parameters or missing model attributes).

- [ ] **Step 3: Implement the origin in `OfferController.kt`.**
  - Add `const val BACK_LABEL = "← Suivi des correspondances"` next to `BACK`.
  - `form` and `create`: add `@RequestParam(required = false) back: String?`, compute `val origin = OriginRules.of(back)`,
    pass `origin` to every `renderLocked(...)` and `renderForm(...)`, and make `create`'s success
    `offerUrl(offerId, OfferOutcomes.CREATED, origin?.url)`.
  - `renderLocked(mandate, match, locked, listingId, model, origin: OriginRules.Origin? = null)`: set
    `back = origin?.url ?: BACK.format(mandate.id)` and
    `backLabel = if (origin?.kind == OriginRules.Kind.HOME) OriginRules.ACCUEIL else BACK_LABEL`.
  - `renderForm(..., origin: OriginRules.Origin? = null)`: set `back = origin?.url ?: BACK.format(mandate.id)`,
    `backLabel` as above, `backOrigin = origin?.url` and `backQuery = OriginRules.suffix(origin?.url, '?')`.
  - `createFailed(..., origin: OriginRules.Origin? = null)`: pass `origin` to every `renderForm`/`renderLocked`.
  - `edit(id, offerId, back, model)`: validate `origin`, keep it on the fallback redirects
    (`"redirect:" + OriginRules.withBack("/offers/$offerId", origin?.url)` etc.) and pass `origin` to `renderForm`.
  - `update(id, offerId, form, back, model, redirect)`: validate `origin`, pass it to `changed(...)` and every
    `renderForm`, and return `offerUrl(offer.id, OfferOutcomes.UPDATED, origin?.url)` on success.
  - `updateFailed(..., origin: OriginRules.Origin? = null)`: pass `origin` to `changed` and `renderForm`.
  - `changed(id, redirect, origin: OriginRules.Origin? = null)`: when `origin != null`, add the `CHANGED` flash and
    `return "redirect:" + origin.url` before today's `/mandates/$id` fallback.
  - `showPage`: compute `val origin = OriginRules.of(back)` right after `OfferViews.of(...)`, build
    `val linked = page.copy(reofferUrl = page.reofferUrl?.let { OriginRules.withBack(it, origin?.url) })` and use
    `linked` for `closing`/`declaring`/`view`; add `model.addAttribute("origin", origin?.url)` (the existing `back`,
    `backLabel`, `pageQuery`, `backQuery` stay).
  - `delete(id, back, redirect)`: `val origin = OriginRules.of(back)?.takeIf { it.kind == OriginRules.Kind.MANDATE }`,
    `val destination = origin?.url ?: "/mandates/${offer.mandateId}#offers-title"`; every success and non-403/404
    failure redirects to `"redirect:$destination"`; a 403/404 still goes to `"/"`.
  - Update the class KDoc for the carried origin (#918).

- [ ] **Step 4: Run** the Step 2 command. Expected: PASS.

- [ ] **Step 5: Failing template tests.**
  - In `OfferFormTemplateTest`, add:

  ```kotlin
  @Test
  fun `AC4 - the form keeps the Listing Proposal card origin on its links, save and locked views`() {
      val back = "/mandates/203#proposal-2061-title"
      val query = "back=/mandates/203%23proposal-2061-title"

      val page = render(get("/mandates/204/offers/new").param("match", "9008").param("back", back))
      val link = page.selectFirst("[data-back-link]")!!
      assertEquals("← Suivi des correspondances", link.text())
      assertEquals(back, link.attr("href"))
      assertEquals(back, page.selectFirst("input[name=back]")?.attr("value"))
      assertEquals(back, page.selectFirst("form[data-offer-form] .form__actions a.btn--outline")?.attr("href"))

      doThrow(conflict(ErrorCode.OFFER_ALREADY_EXISTS, offerId = 8002L)).whenever(offerClient).create(any())
      val conflictPage = render(
          form(
              "rent" to "235 000",
              "advanceRent" to "3",
              "securityDeposit" to "2",
              "leaseTerm" to "12",
              "back" to back,
          ),
      )
      assertEquals("/offers/8002?$query", conflictPage.selectFirst("[data-conflict-offer]")?.attr("href"))

      doReturn(match.copy(status = MatchStatus.PROPOSED)).whenever(matchClient).get(9008)
      val locked = render(get("/mandates/204/offers/new").param("match", "9008").param("back", back))
      assertEquals(back, locked.selectFirst("[data-back-link]")?.attr("href"))
  }

  @Test
  fun `AC4 - a foreign origin is ignored on the form and the save carries none`() {
      val page = render(
          get("/mandates/204/offers/new").param("match", "9008").param("back", "https://evil.example/x"),
      )

      assertEquals("/mandates/204#matches-title", page.selectFirst("[data-back-link]")?.attr("href"))
      assertEquals("← Suivi des correspondances", page.selectFirst("[data-back-link]")?.text())
      assertNull(page.selectFirst("input[name=back]"))
  }

  @Test
  fun `AC4 - the edit form keeps the origin on Annuler and the hidden save field`() {
      val back = "/mandates/203#proposal-2061-title"
      val page = render(get("/mandates/204/offers/8002/edit").param("back", back))

      assertEquals(back, page.selectFirst("input[name=back]")?.attr("value"))
      assertEquals(
          "/offers/8002?back=/mandates/203%23proposal-2061-title",
          page.selectFirst("form[data-offer-form] .form__actions a.btn--outline")?.attr("href"),
      )
  }
  ```

  - In `OfferTemplateTest`, change the existing `AC5 - the offer page's confirmations, links and forms keep the origin`
    assertion for the delete form action to `/offers/8002/delete?$query`, and add:

  ```kotlin
  @Test
  fun `AC4 - the Offer page keeps the Listing Proposal card origin on its links`() {
      val back = "/mandates/203#proposal-2061-title"
      val query = "back=/mandates/203%23proposal-2061-title"

      val draft = render(get("/offers/8002").param("back", back))
      assertEquals(back, draft.selectFirst("[data-back-link]")?.attr("href"))
      assertEquals(
          "/mandates/204/offers/8002/edit?$query",
          draft.selectFirst("a[href^=/mandates/204/offers/8002/edit]")?.attr("href"),
      )
      val deleteForm = render(get("/offers/8002").param("delete", "1").param("back", back))
          .selectFirst("form[data-offer-delete-form]")!!
      assertEquals("/offers/8002/delete?$query", deleteForm.attr("action"))
      val outcome = render(get("/offers/8002").param("outcome", "close-not-accepted").param("back", back))
      assertEquals(back, outcome.selectFirst("[data-offer-flash] a")?.attr("href"))
      val blocked = render(get("/offers/8002").param("outcome", "send-unpublished").param("back", back))
      assertEquals(back, blocked.selectFirst("[data-offer-blocked] a")?.attr("href"))

      withOffer(OfferFixtures.REFUSED_OFFER)
      val refused = render(get("/offers/8002").param("back", back))
      assertEquals(back, refused.selectFirst("[data-back-link]")?.attr("href"))
      assertEquals(
          "/mandates/204/offers/new?match=9008&$query",
          refused.selectFirst("[data-offer-reoffer]")?.attr("href"),
      )

      withOffer(
          OfferFixtures.SIGNED_OFFER.copy(status = OfferStatus.WITH_AGENT, forwardedAt = OfferFixtures.DECIDED),
      )
      val received = render(get("/offers/8002").param("back", back))
      assertEquals(
          "/mandates/301/offers-received/8002?$query",
          received.selectFirst("[data-offer-received]")?.attr("href"),
      )
  }
  ```

- [ ] **Step 6: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferFormTemplateTest,OfferTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: failures on the origin assertions.

- [ ] **Step 7: Implement the templates.**
  - `templates/offer/form.html`: the back link reads `th:text="${backLabel}"`; the conflict Offer link is
    `th:href="@{|/offers/${conflictOfferId}${backQuery}|}"`; add
    `<input type="hidden" name="back" th:if="${backOrigin != null}" th:value="${backOrigin}">` after the version
    hidden input; the edit *Annuler* link is `th:href="@{|/offers/${offerId}${backQuery}|}"`. Update the template
    comment.
  - `templates/offer/show.html`: the two `close-not-accepted` / `close-not-under-offer` outcome links use
    `th:href="${origin != null ? origin : '/mandates/' + offer.mandateId}"`; the two blocked `send-unpublished` /
    `send-match` links and the `send-mandate` link use the origin when present (else today's
    `/mandates/${offer.mandateId}#matches-title` or `/mandates/${offer.mandateId}`); *Modifier* carries
    `${pageQuery}`; *Ouvrir l'offre reçue* carries `${pageQuery}` **not** `${backQuery}` (its URL has no query yet);
    the delete form action is `th:action="@{|/offers/${offer.id}/delete${pageQuery}|}"`. Update the comment.

- [ ] **Step 8: Run** the Step 6 command. Expected: PASS.

- [ ] **Step 9: Full verification.** Run `mvn -pl modules/ndopify-partner-central -am verify` (ktlint, all tests, page
  scripts, coverage gate). Expected: `BUILD SUCCESS`. Commit any formatter changes if ktlint requires them (none should
  be needed). Commit `feat(npc): return the offer flow to a listing proposal card`.

## QA

```yaml
- ac: AC1
  type: covered
  title: The own Buyer's newest Offer shows on the Proposal card in every state
  note: ListingViewsTest and MandateTemplateTest pin the Offer line, badge, price, date and Offer-page link with the card origin for every state, read from the Search mandate thread.
- ac: AC2
  type: covered
  title: An Offer with the Listing's Agent shows the listing side's action
  note: ListingViewsTest and MandateTemplateTest pin the received-page link with the card origin and Ouvrir et transmettre on an active mandate, and no action on an ended one.
- ac: AC3
  type: covered
  title: Aucune offre and Faire une offre on an eligible own Buyer's Proposal card
  note: ListingViewsTest and MandateTemplateTest cover the empty box, the re-offerable CTA and the absence of CTA on open, closed-by-acceptance and accepted-and-closed Offers.
- ac: AC4
  type: manual
  title: Faire une offre opens the Buyer's Search mandate's Offer form and the flow returns to the Proposal card
  as: busy-agent
  start: "partner-central: /mandates/<an active Listing mandate you hold, its Listing PUBLISHED, whose Suivi des correspondances has an accepted Buyer who is your own client and has no Offer>"
  steps:
    - On the own Buyer's Proposal card, click "Faire une offre"
    - On the new-Offer form, click "← Suivi des correspondances"
    - On the Proposal card, click "Faire une offre" again, fill the required terms and click "Enregistrer le brouillon"
    - On the Offer page, click "← Mandat"
    - On the Proposal card, open the Offer again, click "Supprimer le brouillon" and confirm
  expect:
    - The new-Offer form opens for the Buyer's Search mandate with that Property prefilled
    - "← Suivi des correspondances" returns to the Listing mandate at that Proposal card
    - Saving the draft opens the Offer page, whose "← Mandat" returns to the same Proposal card
    - Deleting the draft returns to the Listing mandate at that Proposal card with "Brouillon supprimé. Le bien peut de nouveau recevoir une offre."
    - The Proposal card shows "Aucune offre" and "Faire une offre" again
  prototype: .bir/stories/918/prototype/partner-central/mandate.html
  note: Each run needs an own Buyer with an accepted Match and no Offer; deleting the draft restores that state so the script can be run again.
- ac: AC5
  type: covered
  title: The own Buyer's Proposal card is grouped by its Offer's state as on the Match card
  note: ListingViewsTest and MandateTemplateTest pin each Offer state's group, the requested Visit first, the accepted-and-closed fallback and another agent's Buyer's grouping.
- ac: AC6
  type: covered
  title: Another Agent's Buyer's card is unchanged
  note: ListingViewsTest and MandateTemplateTest pin its received Offer box, Ouvrir et transmettre where it had it and no empty box nor Faire une offre.
- ac: AC7
  type: covered
  title: Ineligible cards and an unavailable Offers read
  note: ListingViewsTest and MandateTemplateTest cover each ineligibility condition and a failed own-thread read showing Offres indisponibles with no Offer box, never Aucune offre.
- ac: AC8
  type: covered
  title: An ended Listing mandate shows the Offer read-only
  note: ListingViewsTest and MandateTemplateTest pin the newest Offer link with no Faire une offre nor Ouvrir et transmettre on a closed or cancelled mandate.
- ac: AC9
  type: covered
  title: No JavaScript required and the existing page is unchanged
  note: The template and controller tests render and post without any script; the Visit block, Planifier une visite, the Search Match cards, the offer form and page and the rest of the Listing mandate page stay unchanged.
```
