# demo: the busy agent's own Customers visit its own Listing — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#907](https://github.com/wutsi/ndopify-mono/issues/907) (`UI: no`)
**Base:** 50db5fa51273ef3f58233720e13283510b4aecca
**Builds on:** none

**Goal:** The busy agent has two more Visits, both on its own published Listing `5004` and by its own Customers: `8004`,
confirmed, and `8005`, to confirm. Their cards name no other agent.

**Architecture:** Data in the mock's world, plus one count. A Match has at most one open Visit, and Marc's Match on `5004`
must stay PROPOSED, so each Visit gets a new Customer with a signed rental search and an ACCEPTED Match on `5004`. The
mock's Listing stats start to count open Visits, as the server's do: they were always zero until a Visit existed on `5004`.

**Tech Stack:** Kotlin, Spring Boot web MVC, `ndopify-dto`, JUnit 5 + `kotlin.test`, `TestRestTemplate` through `DemoTest`.

**Spec:** the story body of #907 (`AC1`–`AC6`, *Assumptions*), PRD-005 §5–§6
([PRD](../prd/005-demo-backend/README.md)), and the module's
[`AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-demo/AGENTS.md).

Paths are relative to `modules/ndopify-demo/`. `demo/` is `src/main/kotlin/com/wutsi/ndopify/demo/`; tests mirror it under
`src/test/kotlin/com/wutsi/ndopify/demo/`.

## File Structure

| File | Change |
|---|---|
| `demo/world/DemoMandates.kt` | Two Customers, their searches, assignments and contracts; class KDoc |
| `demo/world/DemoListings.kt` | Matches `6010` and `6011`; `match(…)` takes its search; class KDoc |
| `demo/world/DemoVisitsAndOffers.kt` | Visits `8004` and `8005`; the Visit builders take their search from the Match; class KDoc |
| `demo/endpoint/ListingEndpoints.kt` | The stats count the Listing's open Visits; class KDoc |
| `README.md` | The new states |
| Tests: `world/DemoMandatesTest.kt`, `world/DemoListingsTest.kt`, `world/DemoVisitsAndOffersTest.kt`, `endpoint/CustomerEndpointsTest.kt`, `endpoint/ListingEndpointsTest.kt`, `endpoint/MandateEndpointsTest.kt`, `endpoint/MatchEndpointsTest.kt`, `endpoint/VisitEndpointsTest.kt`, `endpoint/VisitOfferPageReadsTest.kt` | New tests, and the counts the new entities move |

## Global Constraints

- **YAGNI-1, SOC-4.** `ndopify-demo` only: no change to a web app, `ndopify-server`, `ndopify-dto`, `docs/prototype/` or
  `.agents/project-profile.yaml`. No new Listing, photo or route. #904 is not fixed here.
- **Add, never change** (module rule). Every existing Visit, Match, Offer, Mandate, Customer, Listing and photo keeps its
  values. When a test pins an old count or list, change the assertion, never the world.
- **Append.** New Customers, assignments, contracts, Matches and Visits go last in their lists. The two searches go right
  after `PURCHASE_SEARCH`, before the other agent's mandates.
- **DRY-1.** Each id, age, slot day and slot time is one constant. A Visit reads its fee, agent and Customer from its search.
- **States are the server's.** A REQUESTED Visit has no `scheduledAt` and no code. A slot was valid when asked for
  (`VisitSlots`: one of the 7 days from the day after, 08:00–20:00, on the half hour).
- **Dates through `DemoWorld`**, never a fixed date. **Synthetic data only** (PRIV-19), French for user-facing text (DOC-4).
- **KISS-5, TDD-1, TDD-2, TDD-8, DOC-3.** Follow the world's existing builders; failing test first; KDoc and `README.md`
  change with the code.

## Review Focus

- **The fold of *Mes mandats*.** Partner Central shows five cards, newest first within a status, and folds the rest. Both
  searches must be older than Mandate `3004` (created 30 days before the start), or `3004` or another story's card is hidden.
  Pinned in Task 1.
- **A Match older than its Listing.** `match(…)` dates a Match from its search's approval by default. These searches are
  older than the Listing, so both Matches need `createdAt` at the Listing's publication. Pinned in Task 1.
- **The Listing's activity line.** Without Task 2 it reads "2 intéressés" and no Visit, which the server never answers.
- **A start near midnight.** The slots stay valid and bookable at any start hour. Pinned in Task 1.
- **The phone range is now used up.** `+237699000000` and `+237699000009` were the last two free. No two people may share
  one. Pinned in Task 1.

The names `SELLER_CUSTOMER` and `TENANT_CUSTOMER` use words the glossary avoids; leave them, and name the new ones as below.

---

### Task 1: Two Customers visit the busy agent's Listing

**Files:**
- Modify: `demo/world/DemoMandates.kt`, `demo/world/DemoListings.kt`, `demo/world/DemoVisitsAndOffers.kt`
- Test: every test file of the table but `ListingEndpointsTest.kt`

**Interfaces:**
- Consumes: `DemoWorld.daysAgo/hoursAgo/daysFromNowAt`; the builders `customer(…)`, `accepted(…)`, `contract(…)` and
  `match(…)`; `DemoVisitsAndOffers.isUpcoming`.
- Produces:
  - `DemoMandates`: `VISITING_CUSTOMER = 2005L`, `REQUESTING_CUSTOMER = 2006L`, `VISITING_SEARCH = 3006L`,
    `REQUESTING_SEARCH = 3007L`, `OWN_LISTING_SEARCHES = listOf(VISITING_SEARCH, REQUESTING_SEARCH)`,
    `VISITING_ASSIGNMENT = 4006L`, `REQUESTING_ASSIGNMENT = 4007L`, `VISITING_CONTRACT = "ctr-3006"`,
    `REQUESTING_CONTRACT = "ctr-3007"`, `VISITING_APPROVED_DAYS_AGO = 35L`, `REQUESTING_APPROVED_DAYS_AGO = 40L`
  - `DemoListings`: `OWN_VISIT_MATCH = 6010L`, `OWN_REQUESTED_VISIT_MATCH = 6011L`, `LETTING_PUBLISHED_DAYS_AGO = 20L`
  - `DemoVisitsAndOffers`: `OWN_VISIT = 8004L`, `OWN_REQUESTED_VISIT = 8005L`, `OWN_VISIT_TIME` (15:00),
    `OWN_VISIT_IN_DAYS = 3L`, `OWN_REQUESTED_TIME` (11:00), `OWN_REQUESTED_IN_DAYS = 4L`

- [ ] **Step 1: Write the failing world tests.** In `DemoVisitsAndOffersTest`:

```kotlin
    @Test
    fun `AC6 - the own listing's visits are open and in the server's states, whatever the start's hour`() {
        listOf("2026-12-18T22:30:00Z", "2026-12-18T23:30:00Z", "2026-03-10T05:00:00Z", "2026-03-10T15:00:00Z").forEach { start ->
            val world = DemoWorld(Clock.fixed(Instant.parse(start), ZoneOffset.UTC))
            val mandates = DemoMandates(world, Personas(world))
            val listings = DemoListings(world, mandates)
            val visits = DemoVisitsAndOffers(world, mandates, listings)
            val today = world.startedAt.atZone(douala).toLocalDate()

            val confirmed = visits.visit(DemoVisitsAndOffers.OWN_VISIT)!!
            val requested = visits.visit(DemoVisitsAndOffers.OWN_REQUESTED_VISIT)!!
            assertEquals(VisitStatus.CONFIRMED, confirmed.status, start)
            assertEquals(confirmed.requestedAt, confirmed.scheduledAt, start)
            assertEquals(DemoMandates.VISITING_CUSTOMER, confirmed.customerId, start)
            assertEquals(VisitStatus.REQUESTED, requested.status, start)
            assertNull(requested.scheduledAt, start)
            assertEquals(DemoMandates.REQUESTING_CUSTOMER, requested.customerId, start)

            val slots = mapOf(
                confirmed to today.plusDays(3).atTime(15, 0),
                requested to today.plusDays(4).atTime(11, 0),
            )
            slots.forEach { (visit, slot) ->
                assertEquals(VisitType.ON_SITE, visit.type, start)
                assertEquals(slot, visit.requestedAt.toInstant().atZone(douala).toLocalDateTime(), start)
                // The server's VisitSlots when the visit was asked for: one of the 7 days from the day after
                val asked = visit.createdAt.toInstant().atZone(douala).toLocalDate()
                assertTrue(slot.toLocalDate() in asked.plusDays(1)..asked.plusDays(7), "$start: $slot asked on $asked")
                assertTrue(visits.isUpcoming(visit, world.startedAt.plus(Duration.ofHours(23))), start)

                // The busy agent on both sides: its listing, its customer's search
                val listing = listings.listing(visit.listingId)!!
                assertEquals(DemoListings.LETTING_LISTING, listing.id, start)
                assertEquals(Personas.BUSY_AGENT_ID, listing.agentId, start)
                assertEquals(Personas.BUSY_AGENT_ID, visit.agentId, start)
                val match = listings.match(visit.matchId)!!
                assertEquals(MatchStatus.ACCEPTED, match.status, start)
                assertEquals(visit.mandateId, match.mandateId, start)
                assertEquals(false, match.coBrokerage, start)
                assertTrue(!match.createdAt.before(listing.publishedAt), start)
                assertTrue(match.answeredAt!!.before(visit.createdAt), start)
            }
        }
    }
```

In `DemoMandatesTest`:

```kotlin
    @Test
    fun `AC4 - the two new searches are signed and older than the busy agent's other mandates`() {
        val searches = mandates.mandates.filter { it.id in DemoMandates.OWN_LISTING_SEARCHES }
        assertEquals(DemoMandates.OWN_LISTING_SEARCHES, searches.map { it.id })
        assertEquals(listOf(DemoMandates.VISITING_CUSTOMER, DemoMandates.REQUESTING_CUSTOMER), searches.map { it.customerId })
        // Mes mandats shows the newest first and folds after five: an older story's mandate must never be the folded one
        val others = mandates.mandates.filter { it.agentId == Personas.BUSY_AGENT_ID } - searches.toSet()
        searches.forEach { search ->
            assertEquals(MandateStatus.APPROVED, search.status)
            assertEquals(MandateType.SEARCH, search.mandateType)
            assertEquals(ListingType.RENTAL, search.listingType)
            assertTrue(others.all { it.createdAt.after(search.createdAt) }, "${search.id}")
        }
    }
```

```kotlin
    @Test
    fun `AC6 - every person of the world has a phone number of their own`() {
        val personas = Personas(world)
        val numbers = mandates.customers.map { it.whatsappNumber } +
            personas.all().mapNotNull { it.agent?.whatsappNumber } +
            DemoListings(world, mandates).otherAgent.whatsappNumber
        assertEquals(numbers.size, numbers.distinct().size, "$numbers")
    }
```

- [ ] **Step 2: Write the failing endpoint tests.** In `VisitEndpointsTest` (import `kotlin.test.assertTrue` for Step 7):

```kotlin
    @Test
    fun `AC3 - the own listing's visits`() {
        val token = signIn(Personas.BUSY_AGENT)

        // NdVisitClient's search of a published listing's visits (MandateController, a LISTING mandate)
        val visits = get("/v1/visits?agent-id=1003&listing-id=5004", token, SearchVisitResponse::class.java).body!!.visits
        assertEquals(listOf(8005L, 8004L), visits.map { it.id })
        assertEquals(listOf(2006L, 2005L), visits.map { it.customerId })
    }
```

```kotlin
    @Test
    fun `AC5 - only the busy agent reaches the own listing's visits and searches`() {
        val token = signIn(Personas.NEW_AGENT)

        listOf(8004L, 8005L).forEach { id ->
            assertError(get("/v1/visits/$id", token, ErrorResponse::class.java), 403, ErrorCode.VISIT_ACCESS_DENIED)
        }
        val request = ScheduleVisitRequest(Date(), VisitType.ON_SITE)
        assertError(post("/v1/visits/8005/schedule", token, request, ErrorResponse::class.java), 403, ErrorCode.MANDATE_ACCESS_DENIED)
        listOf(3006L, 3007L).forEach { id ->
            assertError(get("/v1/mandates/$id", token, ErrorResponse::class.java), 403, ErrorCode.MANDATE_ACCESS_DENIED)
        }
    }
```

In `MandateEndpointsTest`:

```kotlin
    @Test
    fun `AC4 - each new search counts its interested match and its visit`() {
        val token = signIn(Personas.BUSY_AGENT)

        val stats = get("/v1/mandates/stats?mandate-id=3006&mandate-id=3007", token, SearchMandateStatsResponse::class.java)
        assertEquals(
            listOf(3006L, 3007L).map { MandateStats(mandateId = it, properties = 1, interested = 1, upcomingVisits = 1) },
            stats.body!!.stats,
        )
    }
```

In `VisitOfferPageReadsTest`:

```kotlin
    @Test
    fun `AC5 - every read of the own listing's visits, searches and customers answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        val customers = listOf(3006L to 2005L, 3007L to 2006L).flatMap { (mandate, customer) ->
            listOf(
                "/v1/mandates/$mandate", // NdMandateClient.get
                "/v1/mandates/$mandate/documents", // NdMandateDocumentClient.search
                "/v1/contracts/ctr-$mandate", // NdContractClient.get, the mandate page's contract
                "/v1/customers/$customer", // NdCustomerClient.get
                "/v1/matches?mandate-id=$mandate&status=ACCEPTED&limit=100", // NdMatchClient.search
            )
        }
        val pages = listOf(
            "/v1/visits/8004", // NdVisitClient.get
            "/v1/visits/8005",
            "/v1/listings/5004", // NdListingClient.get
            "/v1/listings/5004/images", // NdListingClient.images
            "/v1/listings/stats?listing-id=5004", // NdListingClient.stats
            "/v1/visits/co-brokerage?listing-id=5004", // NdVisitClient.coBrokerageOnListing
        )
        (customers + pages).forEach { path -> assertAnswered(path, token) }
    }
```

- [ ] **Step 3: Run them.** From the repository root: `mvn -Pfast -pl modules/ndopify-demo -am test`. Expected: the test
  compilation fails on the constants above, which do not exist yet.

- [ ] **Step 4: Add the Customers and their searches** in `DemoMandates`.

| | `VISITING_*` | `REQUESTING_*` |
|---|---|---|
| Customer | Sophie "Locataire (démo)", `sophie.locataire@demo.invalid`, `+237699000009` | Alain "Locataire (démo)", `alain.locataire@demo.invalid`, `+237699000000` |
| Budget a month | 260 000 | 250 000 |
| Comments | "Pour une personne seule, proche du quartier des affaires." | "Pour un couple avec un enfant, dans un immeuble calme." |
| Approved and contract signed | `VISITING_APPROVED_DAYS_AGO` | `REQUESTING_APPROVED_DAYS_AGO` |
| Customer and Mandate created, assignment offered | two days before the approval | two days before the approval |

  Build both searches with one private
  `rentalSearch(id: Long, customerId: Long, contractId: String, budget: Long, comments: String, approvedDaysAgo: Long): Mandate`.
  Its other values are those of `APPROVED_RENTAL`, except `movingPeriod = MovingPeriod.WITHIN_3_MONTHS`. `modifiedAt` is the
  approval. Each contract is a `ContractType.SEARCH` at a commission of `10.0`, its `sequence` the search's id. The KDoc of
  the two ages says why they are older than every other Mandate of the busy agent.

- [ ] **Step 5: Add the Matches** in `DemoListings`. Give `match(…)` a last parameter `search: Mandate = this.search`, and
  publish `LETTING_LISTING` through `LETTING_PUBLISHED_DAYS_AGO` (same 20 days). Both Matches are on `LETTING_LISTING`,
  `ACCEPTED`, `score = 0.96`, `amenitiesScore = 1.0`, `createdAt = world.daysAgo(LETTING_PUBLISHED_DAYS_AGO)`:

| Match | Search | Proposed | Answered |
|---|---|---|---|
| `OWN_VISIT_MATCH` | `VISITING_SEARCH` | 5 days ago | 4 days ago |
| `OWN_REQUESTED_VISIT_MATCH` | `REQUESTING_SEARCH` | 3 days ago | 2 days ago |

- [ ] **Step 6: Add the Visits** in `DemoVisitsAndOffers`. `requestedVisit(…)` finds its search by `match.mandateId` instead
  of always using Marc's. Replace `upcomingVisit()` by
  `confirmedVisit(id: Long, match: Match, slot: Date, note: String, createdAt: Date): Visit`: the requested Visit with status
  `CONFIRMED`, `scheduledAt = slot` and `version = 1`. `UPCOMING_VISIT` is built by it with its values unchanged.

| Visit | Built by | Slot | Asked for | Note |
|---|---|---|---|---|
| `OWN_VISIT` | `confirmedVisit` | 3 days ahead, 15:00 | 2 days ago | "Je préfère l'après-midi, après 14 heures." |
| `OWN_REQUESTED_VISIT` | `requestedVisit` | 4 days ahead, 11:00 | 3 hours ago | "J'aimerais aussi voir le parking." |

- [ ] **Step 7: Move the assertions the new entities outgrow.** Change nothing else in these tests:

| Test | Now |
|---|---|
| `DemoMandatesTest`, each approved mandate has a signed contract | the list ends with `+ DemoMandates.OWN_LISTING_SEARCHES` |
| `DemoListingsTest`, one match per stage | two more `ACCEPTED`; each `match.mandateId` is a `SEARCH` mandate (no longer always `APPROVED_RENTAL`); the own Matches are `6004`, `6010`, `6011`, all on `LETTING_LISTING` |
| `DemoListingsTest`, the stats and co-brokerage shares | `LETTING_LISTING` has 2 interested |
| `DemoVisitsAndOffersTest`, nothing of #768 and #769 changed | compare `mandates.customers.take(4)` |
| `DemoVisitsAndOffersTest`, each requested visit has an accepted match | the ids are `8001`–`8005` |
| `VisitEndpointsTest`, the Espace agent's visits | `8005, 8002, 8003, 8004, 8001`; confirmed `8004, 8001`, both on site |
| `VisitEndpointsTest`, the search's visits | drop the `listing-id=5004` line (now Step 2's test); `offset=5` instead of `3` |
| `VisitEndpointsTest`, confirming or refusing a requested visit | also `8005` |
| `VisitOfferPageReadsTest`, every read of the Espace agent | 5 Visits |
| `MatchEndpointsTest`, the published listing's proposals | `6004, 6010, 6011`: `PROPOSED`, `ACCEPTED`, `ACCEPTED` |
| `MandateEndpointsTest`, Mes mandats | `3005, 3003, 3002, 3004, 3006, 3007`; `3006` and `3007` `APPROVED`, with `ctr-3006` and `ctr-3007` |
| `MandateEndpointsTest`, the other agent's mandates | `3002`–`3007` |
| `CustomerEndpointsTest`, the other agent's mandates | `2002`–`2006` |

- [ ] **Step 8: Update the class KDocs** of the three world files: the new entities and why each Visit has its own search.

- [ ] **Step 9: Run the module's tests.** `mvn -Pfast -pl modules/ndopify-demo -am test`. Expected: all pass.

- [ ] **Step 10: Commit.** `feat(demo): add two customers visiting the busy agent's own listing`

### Task 2: The Listing's activity counts its Visits

**Files:**
- Modify: `demo/endpoint/ListingEndpoints.kt`, `demo/world/DemoListings.kt` (KDoc of `stats`), `README.md`
- Test: `endpoint/ListingEndpointsTest.kt`

**Interfaces:**
- Consumes: `DemoVisitsAndOffers.visits`, `DemoVisitsAndOffers.isUpcoming(visit: Visit, now: Instant)`,
  `DemoListings.stats(listingId: Long): ListingStats`, the `Clock` bean.
- Produces: `GET /v1/listings/stats` answers `upcomingVisits`.

- [ ] **Step 1: Write the failing test** in `ListingEndpointsTest` (import `ListingStats`):

```kotlin
    @Test
    fun `AC3 - the own listing's activity counts its interested customers and their visits`() {
        val token = signIn(Personas.BUSY_AGENT)

        val stats = get("/v1/listings/stats?listing-id=5004", token, SearchListingStatsResponse::class.java).body!!.stats
        assertEquals(listOf(ListingStats(listingId = 5004, interested = 2, upcomingVisits = 2)), stats)
    }
```

- [ ] **Step 2: Run it.** `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest=ListingEndpointsTest -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: it fails with `upcomingVisits=0`.

- [ ] **Step 3: Count the Visits** in `ListingEndpoints`: inject `DemoVisitsAndOffers` and `Clock`, and add a private
  `stats(listingId: Long): ListingStats` that copies `world.stats(listingId)` with `upcomingVisits`, the Visits of that Listing
  that `isUpcoming` accepts now. It mirrors `MandateEndpoints.stats`. It stays in the endpoint because `DemoVisitsAndOffers`
  already depends on `DemoListings`. The class KDoc names the server's `ListingStatsService`; the KDoc of
  `DemoListings.stats` now says it counts the interested Customers only.

- [ ] **Step 4: Update `README.md`** with targeted edits; keep the badges.
  - In the `busy-agent` row: "three signed mandates" becomes "five signed mandates", and "a draft offer and a sent offer" gains
    ", and two more customers visiting its own listing".
  - Before "The listing photos", a new paragraph: Sophie and Alain visit the busy agent's own published listing, so their cards
    name no other agent; Sophie's Visit is confirmed, three days after the start at 15:00; Alain's is to confirm, four days after
    it at 11:00, and can still be booked; Alain's search is behind *Voir l'autre mandat*.

- [ ] **Step 5: Verify.** `mvn -pl modules/ndopify-demo -am verify` from the repository root: ktlint, every test and the
  coverage gate pass.

- [ ] **Step 6: Commit.** `feat(demo): count a listing's visits in its activity`

## QA

The demo is never deployed: run these on a local checkout, on the story's branch before the merge or on `main` after it,
with `modules/ndopify-demo/demo.sh partner-central`. Start the demo afresh for the run. Nothing is saved, so the scripts can
run in any order and again. A closed card may show #904's empty button until it is fixed: that is not a failure here.

```yaml
- ac: AC1
  type: manual
  title: The Espace agent home shows the two Visits of the agent's own Listing, naming no other agent
  as: busy-agent
  start: "partner-central: /"
  steps:
    - Read the summary at the top of the page
    - Read the cards under "Visites" > "À confirmer"
    - Read the rest of "Visites"
  expect:
    - The summary counts 3 "visites à confirmer"
    - The third card to confirm is for "Alain Locataire (démo)", four days ahead at 11:00, "Sur place · Appartement 2 chambres · Bonanjo", with the time left to confirm and the button "Confirmer la visite"
    - A "Confirmée" card is for "Sophie Locataire (démo)", three days ahead at 15:00, "Sur place · Appartement 2 chambres · Bonanjo"
    - Neither card names another agent
    - The three cards of "Marc Locataire (démo)" still name "Jean Collègue (démo)"
- ac: AC2
  type: manual
  title: Confirming the Visit of the agent's own Listing shows the success message and saves nothing
  as: busy-agent
  start: "partner-central: /"
  steps:
    - On the card of "Alain Locataire (démo)", click "Confirmer la visite"
    - Without changing the day or the time, click the form's "Confirmer la visite"
  expect:
    - The form opens with the requested day and 11h00 chosen
    - The message "Visite confirmée" is shown
    - The card of "Alain Locataire (démo)" is still under "À confirmer"
- ac: AC3
  type: manual
  title: The Listing's mandate page shows its two interested Customers and their Visits
  as: busy-agent
  start: "partner-central: /mandates/3004"
  steps:
    - Read the activity line
    - Read "Suivi des correspondances"
  expect:
    - The activity line reads "2 intéressés · 2 visites"
    - '"À confirmer" shows "Alain Locataire (démo)", four days ahead at 11:00'
    - '"Visites à venir" shows "Sophie Locataire (démo)", three days ahead at 15:00, "Confirmée"'
    - '"En attente" still shows "Marc Locataire (démo)"'
- ac: AC4
  type: manual
  title: Mes mandats keeps today's four mandates first and folds only a new search
  as: busy-agent
  start: "partner-central: /"
  steps:
    - Read the cards of "Mes mandats"
    - Click "Voir l'autre mandat"
    - Open the mandate of "Alain Locataire (démo)"
  expect:
    - The first four cards are Marc's purchase, Marc's rental, Claire's sale and Nadine's rental, in that order
    - The fifth card is for "Sophie Locataire (démo)" and reads "1 bien · 1 intéressé · 1 visite"
    - The folded card is for "Alain Locataire (démo)" and reads "1 bien · 1 intéressé · 1 visite"
    - Alain's mandate page is "Actif" and shows his Visit under "À confirmer"
- ac: AC5
  type: covered
  title: Only the busy agent reaches the new Visits and searches, and none of their pages hits an unknown route
  note: The mock's own access rule and routes, proven by the AC5 endpoint and page-read tests.
- ac: AC6
  type: covered
  title: The new entities are in states the server produces at any start hour, and the existing world is unchanged
  note: The world's construction, proven by the AC6 world tests at several start hours; a person cannot choose the hour.
```
