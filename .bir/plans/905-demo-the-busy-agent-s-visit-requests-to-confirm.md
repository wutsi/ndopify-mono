# demo: the busy agent's visit requests to confirm — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#905](https://github.com/wutsi/ndopify-mono/issues/905) (`UI: no`)
**Base:** 291a4c0a2f40735968bc7087db8bad143ea48115
**Builds on:** none

**Goal:** The busy agent has two more Visits, both still to confirm: `8002`, whose requested slot can be booked
(*Confirmer la visite*), and `8003`, whose requested slot no longer can (*Déplacer la visite*). Confirming either answers
success and changes nothing.

**Architecture:** Data plus one route in `ndopify-demo`. A Match has at most one open Visit, so each new Visit gets its
own ACCEPTED Match of the rental search `3003`, on its own published Listing of the other agent. The mock starts to serve
`POST /v1/visits/{id}/schedule`, checked as the cancel is. Partner Central runs unchanged: it already chooses the button
from the requested slot.

**Tech Stack:** Kotlin, Spring Boot web MVC, `ndopify-dto`, JUnit 5 + `kotlin.test`, `TestRestTemplate` through `DemoTest`.

**Spec:** the story body of #905 (`AC1`–`AC6`, *Assumptions*), PRD-005 §5–§6
([PRD](../prd/005-demo-backend/README.md)), and the module's rules in
[`AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-demo/AGENTS.md). This plan reverses Q2 and Q3 of #770 for the requested Visits only
([770's plan](../prd/005-demo-backend/plans/770-demo-the-busy-agent-s-visits-and-offers.md)).

Paths are relative to `modules/ndopify-demo/`. `demo/` is `src/main/kotlin/com/wutsi/ndopify/demo/`, and tests mirror it
under `src/test/kotlin/com/wutsi/ndopify/demo/`.

## File Structure

| File | Change |
|---|---|
| `demo/world/DemoMandates.kt` | Two more of the other agent's mandates, `3111` and `3112` |
| `demo/world/DemoListings.kt` | Listings `5111` and `5112`, Matches `6008` and `6009`; class KDoc |
| `demo/world/DemoVisitsAndOffers.kt` | Visits `8002` and `8003`; class KDoc |
| `demo/endpoint/VisitEndpoints.kt` | `POST /v1/visits/{id}/schedule`; class KDoc |
| `demo/endpoint/VisitOfferAccess.kt` | KDoc only: `ownVisit` now also guards the confirmation |
| `README.md` | The new states |
| `AGENTS.md` | One review rule |
| Tests: `world/DemoVisitsAndOffersTest.kt`, `world/DemoListingsTest.kt`, `endpoint/VisitEndpointsTest.kt`, `endpoint/VisitOfferPageReadsTest.kt`, `endpoint/MatchEndpointsTest.kt`, `endpoint/MandateEndpointsTest.kt`, `endpoint/DemoPublicListingEndpointsTest.kt` | New tests, and the counts the new entities move |

## Global Constraints

- **YAGNI-1, SOC-4, API-3.** `ndopify-demo` only: no change to a web app, `ndopify-server` (its `routes.txt` already
  lists the route), `ndopify-dto`, `docs/prototype/` or `.agents/project-profile.yaml`. #904 is not fixed here.
- **Add, never change** (module rule). Visit `8001`, Matches `6001`–`6007`, Offers `9001`–`9002` and every existing
  Listing, photo and Mandate keep their values. Only counts and lists grow. When a test pins an old count, change the
  assertion, never the world.
- **DRY-1.** Each id, slot day and slot time is one constant. The visit fee is read from the search mandate.
- **States are the server's.** A REQUESTED Visit has no `scheduledAt` and no code, and its slot was valid when it was
  asked for (`VisitSlots`: one of the 7 days from the day after, 08:00–20:00, on the half hour).
- **Dates through `DemoWorld`**, never a fixed date. **Synthetic data only**, French for user-facing text (**DOC-4**).
- **AUTH-1, AUTH-2, AUTH-3, AUTH-7.** The new route needs the demo token and the mandate's agent:
  `404 VISIT_NOT_FOUND`, then `403 MANDATE_ACCESS_DENIED`. It joins no public list of `DemoAuthenticationFilter`.
- **KISS-1, KISS-5.** Follow the cancel route: an empty `200` that changes nothing. Do not copy the server's
  `400 VISIT_INVALID_SLOT` or its `409`s: simulating business rules is a PRD-005 non-goal.
- **TDD-1, TDD-2, TDD-7, TDD-8.** Failing test first; tests are named after their `AC<n>`.
- **DOC-3, DOC-7.** KDoc and `README.md` change with the code. `AGENTS.md` stays within its 6,000 B.

## Review Focus

- **Photos of the existing Listings.** `publishedImages` rotates the pictures by the Listing's position in `listings`.
  `5111` and `5112` must be the **last two** entries; inserted earlier, they change other Listings' photos. Pinned in Task 1.
- **A start near midnight.** `8003` was asked for exactly 24 h before the start, so in the tenant's zone it was asked for
  on the eve of its slot at any hour. "A few hours before" would break this for a start late in the evening. Pinned in Task 1.
- **A demo that crosses midnight.** `8002`'s slot is 3 days ahead, so it stays bookable. `8003`'s never becomes bookable.
  Pinned in Task 1.
- **`8003` expires 24 h after the start** (its creation + 48 h). A mock left running for longer stops showing it, and a
  restart brings it back. The README says so; nothing refreshes it.
- **Another agent confirming.** `new-agent` posting to `/v1/visits/8002/schedule` gets the `403`. Pinned in Task 2.

---

### Task 1: The two requested Visits in the world

**Files:**
- Modify: `demo/world/DemoMandates.kt`, `demo/world/DemoListings.kt`, `demo/world/DemoVisitsAndOffers.kt`
- Test: `world/DemoVisitsAndOffersTest.kt`, `world/DemoListingsTest.kt`, `endpoint/VisitEndpointsTest.kt`,
  `endpoint/VisitOfferPageReadsTest.kt`, `endpoint/MatchEndpointsTest.kt`, `endpoint/MandateEndpointsTest.kt`,
  `endpoint/DemoPublicListingEndpointsTest.kt`

**Interfaces:**
- Consumes: `DemoWorld.daysAgo/hoursAgo/daysFromNowAt`, `DemoListings.published(…)`, `DemoListings.match(…)`,
  `DemoVisitsAndOffers.isUpcoming` (already handles REQUESTED).
- Produces: `DemoListings.REQUESTED_VISIT_LISTING = 5111L`, `UNBOOKABLE_VISIT_LISTING = 5112L`,
  `REQUESTED_VISIT_MATCH = 6008L`, `UNBOOKABLE_VISIT_MATCH = 6009L`;
  `DemoVisitsAndOffers.REQUESTED_VISIT = 8002L`, `UNBOOKABLE_VISIT = 8003L`.

- [ ] **Step 1: Write the failing world tests** in `DemoVisitsAndOffersTest`:

```kotlin
    @Test
    fun `AC6 - one request is bookable and the other no longer is, whatever the start's hour`() {
        // 22:30Z is 23:30 in Douala and 23:30Z the next day there; 05:00Z is before both slots, 15:00Z after the start day's
        listOf("2026-12-18T22:30:00Z", "2026-12-18T23:30:00Z", "2026-03-10T05:00:00Z", "2026-03-10T15:00:00Z").forEach { start ->
            val world = world(start)
            val startedAt = Instant.parse(start)
            val today = startedAt.atZone(douala).toLocalDate()

            val bookable = world.visit(DemoVisitsAndOffers.REQUESTED_VISIT)!!
            val unbookable = world.visit(DemoVisitsAndOffers.UNBOOKABLE_VISIT)!!
            listOf(bookable, unbookable).forEach { visit ->
                assertEquals(VisitStatus.REQUESTED, visit.status, start)
                assertEquals(VisitType.ON_SITE, visit.type, start)
                assertNull(visit.scheduledAt, start)
                assertNull(visit.code, start)
                assertEquals(DemoMandates.TENANT_CUSTOMER, visit.customerId, start)
                assertEquals(Personas.BUSY_AGENT_ID, visit.agentId, start)

                // The server's VisitSlots when the visit was asked for: one of the 7 days from the day after
                val asked = visit.createdAt.toInstant().atZone(douala).toLocalDate()
                val slotDay = visit.requestedAt.toInstant().atZone(douala).toLocalDate()
                assertTrue(slotDay in asked.plusDays(1)..asked.plusDays(7), "$start: $slotDay asked on $asked")
                assertTrue(visit.createdAt.toInstant().isBefore(startedAt), start)
                // Open for the 12 hours a demo token lasts, and more
                assertTrue(world.isUpcoming(visit, startedAt.plus(Duration.ofHours(23))), start)
            }

            // Bookable now and after a midnight; the other one never: the bookable days start tomorrow
            val bookableSlot = bookable.requestedAt.toInstant().atZone(douala)
            assertEquals(today.plusDays(3), bookableSlot.toLocalDate(), start)
            assertEquals(LocalTime.of(10, 30), bookableSlot.toLocalTime(), start)
            val unbookableSlot = unbookable.requestedAt.toInstant().atZone(douala)
            assertEquals(today, unbookableSlot.toLocalDate(), start)
            assertEquals(LocalTime.of(14, 30), unbookableSlot.toLocalTime(), start)
        }
    }

    @Test
    fun `AC6 - each requested visit has an accepted match of its own on a published listing`() {
        val world = DemoWorld(Clock.fixed(Instant.parse("2026-12-18T22:30:00Z"), ZoneOffset.UTC))
        val mandates = DemoMandates(world, Personas(world))
        val listings = DemoListings(world, mandates)
        val visits = DemoVisitsAndOffers(world, mandates, listings).visits

        assertEquals(listOf(8001L, 8002L, 8003L), visits.map { it.id })
        assertEquals(visits.size, visits.map { it.matchId }.distinct().size)
        visits.filter { it.status == VisitStatus.REQUESTED }.forEach { visit ->
            val match = listings.match(visit.matchId)!!
            assertEquals(MatchStatus.ACCEPTED, match.status)
            assertEquals(match.listingId, visit.listingId)
            assertEquals(match.mandateId, visit.mandateId)
            assertEquals(ListingStatus.PUBLISHED, listings.listing(match.listingId)!!.status)
            assertTrue(match.answeredAt!!.before(visit.createdAt), "${visit.id}")
        }
        // Last, so that the photos of the listings before them, rotated by position, stay as they were
        assertEquals(listOf(5111L, 5112L), listings.listings.takeLast(2).map { it.id })
    }
```

- [ ] **Step 2: Write the failing page-read test** in `VisitOfferPageReadsTest` (import `AKWA` and `BONAPRISO` from
  `DemoLocations`):

```kotlin
    @Test
    fun `AC1 AC3 AC4 - every read of the requested visits' cards and pages answers`() {
        val token = signIn(Personas.BUSY_AGENT)

        val listings = listOf("5101", "5111", "5112")
        val both = listOf(8002L to 5111L, 8003L to 5112L)
        val shared = listOf(
            "/v1/listings?" + listings.joinToString("&") { "id=$it" } + "&limit=3", // NdListingClient.searchByIds
            "/v1/listings/co-brokerage?listing-id=5111&listing-id=5112", // NdListingClient.coBrokerage, the match cards
            "/v1/customers/2003", // NdCustomerClient.get, VisitController.schedule's confirmation text
            "/v1/agents/1004", // NdAgentClient.get, the listing's agent card
            "/v1/locations?id=$DOUALA&id=$BONAPRISO&id=$AKWA", // NdLocationClient, the cards' places
        )
        val pages = both.flatMap { (visit, listing) ->
            listOf(
                "/v1/visits/$visit", // NdVisitClient.get
                "/v1/listings/$listing", // NdListingClient.get
                "/v1/listings/$listing/images", // NdListingClient.images
            )
        }
        (shared + pages).forEach { path -> assertAnswered(path, token) }
    }
```

- [ ] **Step 3: Run them.** From the repository root:
  `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='DemoVisitsAndOffersTest,VisitOfferPageReadsTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: the test compilation fails on `REQUESTED_VISIT` and `UNBOOKABLE_VISIT`.

- [ ] **Step 4: Add the mandates** in `DemoMandates`: append `3111L, 3112L` to `OTHER_MANDATES`, and
  `DemoLocations.BONAPRISO, DemoLocations.AKWA` to `OTHER_NEIGHBORHOODS`, in that order. They keep having no customer and
  no contract.

- [ ] **Step 5: Add the Listings and the Matches** in `DemoListings`. Append both Listing ids to `OTHER_LISTINGS` after
  `SENT_OFFER_LISTING`. Append the two `published(…)` calls at the **end** of `listings`, after `RENTED_LISTING`, with a
  comment saying why (the photos rotate by position). Append the two `match(…)` calls at the end of `matches`.

| `published(…)` | `REQUESTED_VISIT_LISTING` | `UNBOOKABLE_VISIT_LISTING` |
|---|---|---|
| `mandateId` / `agentId` | `3111L` / `OTHER_AGENT_ID` | `3112L` / `OTHER_AGENT_ID` |
| `neighborhoodId` / `quartier` | `DemoLocations.BONAPRISO` / `"bonapriso"` | `DemoLocations.AKWA` / `"akwa"` |
| `rooms` / `price` | `2` / `245_000L` | `2` / `235_000L` |
| `furnitureType` | `FULLY_FURNISHED` | `FULLY_FURNISHED` |
| `title` | "Appartement meublé de 2 chambres avec jardin à Bonapriso" | "Appartement meublé de 2 chambres avec terrasse à Akwa" |
| `description` | "Appartement meublé en rez-de-jardin, compteurs individuels, groupe électrogène et gardiennage." | "Appartement meublé avec terrasse, compteurs individuels, groupe électrogène et parking." |
| `publishedDaysAgo` | `25` | `28` |

| `match(…)` | `REQUESTED_VISIT_MATCH` | `UNBOOKABLE_VISIT_MATCH` |
|---|---|---|
| `listingId` | `REQUESTED_VISIT_LISTING` | `UNBOOKABLE_VISIT_LISTING` |
| `status` | `ACCEPTED` | `ACCEPTED` |
| `score` / `neighborhoodScore` / `amenitiesScore` | `0.86` / `0.5` / `1.0` | `0.88` / `0.6` / `1.0` |
| `distanceKm` | `2.1` | `1.4` |
| `proposedAt` / `answeredAt` | `daysAgo(3)` / `daysAgo(1)` | `daysAgo(4)` / `daysAgo(2)` |

  In the class KDoc, *six published rentals* becomes *eight*, and it names the two Listings of the Visits to confirm.

- [ ] **Step 6: Add the Visits** in `DemoVisitsAndOffers`, after `upcomingVisit()` in `visits`, both built by
  `private fun requestedVisit(id: Long, match: Match, slot: Date, note: String, createdAt: Date): Visit`. It sets status
  `REQUESTED`, type `ON_SITE`, the search's mandate, agent, customer and `visitFee`, the Match's Listing,
  `requestedAt = slot` and `version = 0`, and leaves `scheduledAt` and `code` null.

| | `REQUESTED_VISIT` (8002) | `UNBOOKABLE_VISIT` (8003) |
|---|---|---|
| Match | `REQUESTED_VISIT_MATCH` | `UNBOOKABLE_VISIT_MATCH` |
| slot | `daysFromNowAt(REQUESTED_IN_DAYS, REQUESTED_TIME, zone)`: `3L`, 10:30 | `daysFromNowAt(0, UNBOOKABLE_TIME, zone)`: 14:30 on the start's date |
| `createdAt` | `hoursAgo(5)` | `daysAgo(1)` |
| `note` | "Je viendrai avec ma compagne." | "Je suis libre en début d'après-midi." |

  The class KDoc gains one bullet per Visit: what makes its slot bookable or not, and that `UNBOOKABLE_VISIT` expires 24 h
  after the start. Its last sentence says that a confirmation, too, answers success and changes nothing.

- [ ] **Step 7: Move the assertions the new entities outgrow.** Change nothing else in these tests:

| Test | Was | Becomes |
|---|---|---|
| `DemoVisitsAndOffersTest`, `the summaries carry…` and `a visit is upcoming…` | `world.visits.single()` | `world.visit(DemoVisitsAndOffers.UPCOMING_VISIT)!!` |
| same, `AC9 - the sent offer awaits the buyer`, last line | `world.visits.single().id` | `world.visits.single { it.matchId == draft.matchId }.id` |
| same, `AC8 - nothing of #768 and #769 changed`; `DemoListingsTest`, `AC9 - the sent offer's listing and match` | `it.id != DemoListings.SENT_OFFER_MATCH` | `it.id < DemoListings.SENT_OFFER_MATCH` |
| `DemoListingsTest`, `AC4 - one match per stage…` | seven statuses | two more `MatchStatus.ACCEPTED` at the end |
| `DemoListingsTest`, `AC8 - each listing is in a state…` | both id lists in order | both sides `.sorted()` |
| `VisitEndpointsTest`, `AC1 - the Espace agent's visits` | `[8001]`, `visits.single()` | `[8002, 8003, 8001]`; status and type asserted on the single CONFIRMED one, `8001` |
| `VisitEndpointsTest`, `AC2 - the search's visits` | `[8001]` for `counted` and `open`; empty at `offset=1` | `counted` `[8002, 8003, 8001]`, `open` still `[8001]`; empty at `offset=3` |
| `VisitOfferPageReadsTest`, both `visits.size` | `1` | `3` |
| `MatchEndpointsTest`, `AC4 - the search's matches` | `…, 6007, 6003, …` | `…, 6007, 6009, 6008, 6003, …` |
| `MandateEndpointsTest`, `AC1 - the search's activity…` (`3003`) | `properties = 5, interested = 2, upcomingVisits = 1` | `properties = 7, interested = 4, upcomingVisits = 3` (`offers = 2` stays) |
| `DemoPublicListingEndpointsTest` | ends at `5110L` | also `5111L to "rental"`, `5112L to "rental"` |

- [ ] **Step 8: Run the module's tests.** `mvn -Pfast -pl modules/ndopify-demo -am test`. Expected: all pass.

- [ ] **Step 9: Commit.** `feat(demo): add the busy agent's two visits to confirm`

### Task 2: Confirming a requested Visit

**Files:**
- Modify: `demo/endpoint/VisitEndpoints.kt`, `demo/endpoint/VisitOfferAccess.kt` (KDoc), `README.md`, `AGENTS.md`
- Test: `endpoint/VisitEndpointsTest.kt`

**Interfaces:**
- Consumes: Visits `8002` and `8003` (Task 1); `VisitOfferAccess.ownVisit(id: Long): Visit`; `ScheduleVisitRequest`
  (`ndopify-dto`).
- Produces: `POST /v1/visits/{id}/schedule` → empty `200`.

- [ ] **Step 1: Write the failing tests** in `VisitEndpointsTest` (import `ScheduleVisitRequest` and `java.util.Date`), and
  remove `"/v1/visits/8001/schedule"` from `AC7 - a visit action out of scope is not implemented`:

```kotlin
    @Test
    fun `AC2 AC3 - confirming or refusing a requested visit answers success and changes nothing`() {
        val token = signIn(Personas.BUSY_AGENT)

        listOf(8002L, 8003L).forEach { id ->
            val before = get("/v1/visits/$id", token, GetVisitResponse::class.java).body!!
            assertEquals(VisitStatus.REQUESTED, before.visit.status)

            // NdVisitClient.schedule (VisitController.schedule)
            val slot = Date.from(Instant.now().plus(2, ChronoUnit.DAYS))
            val scheduled = post("/v1/visits/$id/schedule", token, ScheduleVisitRequest(slot, VisitType.ON_SITE), String::class.java)
            assertEquals(200, scheduled.statusCode.value(), "$id")
            // NdVisitClient.cancel, the visit page's refusal
            val refused = post("/v1/visits/$id/cancel", token, CancelVisitRequest(), String::class.java)
            assertEquals(200, refused.statusCode.value(), "$id")

            assertEquals(before, get("/v1/visits/$id", token, GetVisitResponse::class.java).body)
        }
    }

    @Test
    fun `AC5 - only the mandate's agent confirms a visit`() {
        val token = signIn(Personas.NEW_AGENT)
        val request = ScheduleVisitRequest(Date(), VisitType.ON_SITE)

        assertError(post("/v1/visits/8002/schedule", token, request, ErrorResponse::class.java), 403, ErrorCode.MANDATE_ACCESS_DENIED)
        assertError(post("/v1/visits/9/schedule", token, request, ErrorResponse::class.java), 404, ErrorCode.VISIT_NOT_FOUND)
        assertEquals(401, post("/v1/visits/8002/schedule", null, request, String::class.java).statusCode.value())
    }
```

- [ ] **Step 2: Run them.**
  `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest=VisitEndpointsTest -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: both new tests fail, the route answering `501`.

- [ ] **Step 3: Serve the route** in `VisitEndpoints`, before `cancel`:
  `@PostMapping("/{id}/schedule") fun schedule(@PathVariable id: Long, @RequestBody request: ScheduleVisitRequest)`, whose
  body is `access.ownVisit(id)`. In the class KDoc, the paragraph on the cancel covers the confirmation too: the mandate's
  agent only, an empty `200` that changes nothing, neither the server's `400 VISIT_INVALID_SLOT` nor its `409`s copied. In
  `VisitOfferAccess`, the class KDoc's *a cancel* bullet and `ownVisit`'s KDoc name both actions.

- [ ] **Step 4: Update `README.md`** with targeted edits; keep the badges.
  - `busy-agent` row: after *an upcoming visit*, add *two visits to confirm*.
  - The paragraph on the busy agent's matches: two more interested matches each carry a Visit to confirm, one whose slot can
    still be booked (*Confirmer la visite*) and one whose slot no longer can (*Déplacer la visite*). Confirming or refusing
    one shows the success message and leaves it to confirm. The second expires 24 hours after the start: restart the demo
    to see it again.

- [ ] **Step 5: Update `AGENTS.md`.** Add to *Review rule: business-rule drift*:

  > A PR that changes how a page shows a state adds that state to the world if it is missing.

  Then `wc -c modules/ndopify-demo/AGENTS.md` prints less than 6000.

- [ ] **Step 6: Verify.** `mvn -pl modules/ndopify-demo -am verify` from the repository root: ktlint, every test
  (`ServerRouteParityTest` included) and the coverage gate pass.

- [ ] **Step 7: Commit.** `feat(demo): answer the confirmation of a requested visit`

## QA

The demo is never deployed: run these on a local checkout, on the story's branch before the merge or on `main` after it,
with `modules/ndopify-demo/demo.sh partner-central`. Start the demo afresh for the run. Nothing is saved, so the scripts can
run in any order and again. The closed cards may show #904's empty button until it is fixed: that is not a failure here.

```yaml
- ac: AC1
  type: manual
  title: The Espace agent home shows two Visits to confirm, one bookable and one to move
  as: busy-agent
  start: "partner-central: /"
  steps:
    - Read the summary at the top of the page
    - Read the cards under "Visites" > "À confirmer"
    - Read the rest of "Visites"
  expect:
    - The summary counts 2 "visites à confirmer"
    - The first card is for "Marc Locataire (démo)", today at 14:30, "Sur place · Appartement 2 chambres · Akwa", with the time left to confirm and the button "Déplacer la visite"
    - The second card is for "Marc Locataire (démo)", three days ahead at 10:30, "Sur place · Appartement 2 chambres · Bonapriso", with the time left to confirm and the button "Confirmer la visite"
    - Each card names the listing's agent "Jean Collègue (démo)"
    - The Visit in Bonanjo is still "Confirmée", two days ahead at 10:00
- ac: AC2
  type: manual
  title: Confirming either Visit from its home card shows the success message and saves nothing
  as: busy-agent
  start: "partner-central: /"
  steps:
    - On the Bonapriso card, click "Confirmer la visite"
    - Without changing the day or the time, click the form's "Confirmer la visite"
    - On the Akwa card, click "Déplacer la visite"
    - Without changing the day or the time, click the form's "Confirmer la visite"
  expect:
    - The Bonapriso form opens with the requested day and 10h30 chosen
    - The message "Visite confirmée" names "Marc Locataire (démo)", the requested date and 10:30
    - The Akwa form opens with tomorrow and 14h30 chosen
    - The message "Visite confirmée" names "Marc Locataire (démo)", tomorrow's date and 14:30
    - After each confirmation, both cards are still under "À confirmer"
  note: A check that expects "Confirmée" on the card after a confirmation still needs TEST.
- ac: AC3
  type: manual
  title: A requested Visit's page can be confirmed or refused, and stays to confirm
  as: busy-agent
  start: "partner-central: /visits/8002"
  steps:
    - Read the page
    - Click "Confirmer"
    - Open /visits/8002 again, click "Refuser la demande…", then "Refuser la demande"
  expect:
    - The page reads "À confirmer", "Sur place", the date three days ahead at 10:30 and the message "Je viendrai avec ma compagne."
    - Confirming opens the rental search's page with "Visite confirmée"
    - Refusing shows "Demande refusée"
    - The Visit's page still reads "À confirmer"
- ac: AC4
  type: manual
  title: The rental search shows both Visits to confirm and its grown counts
  as: busy-agent
  start: "partner-central: /mandates/3003"
  steps:
    - Read the activity line
    - Read "Suivi des correspondances"
  expect:
    - The activity line reads "7 biens · 4 intéressés · 3 visites · 2 offres"
    - The group "À confirmer" counts 2 cards, the one in Akwa then the one in Bonapriso
    - The card in Bonanjo with the draft offer still shows its confirmed Visit
- ac: AC5
  type: covered
  title: Only the mandate's agent confirms a Visit, and no page of these Visits hits an unknown route
  note: The mock's own access rule and routes, proven by the AC5 endpoint test and the AC1 AC3 AC4 page-read test.
- ac: AC6
  type: covered
  title: The new Visits are in states the server produces at any start hour, and the existing world is unchanged
  note: The world's construction, proven by the AC6 world tests at several start hours; a person cannot choose the hour.
```
