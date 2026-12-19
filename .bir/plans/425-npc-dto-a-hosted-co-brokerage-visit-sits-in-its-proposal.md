# A hosted co-brokerage visit in its proposal card — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move the visit another agent hosts on a landlord's published listing into that match's *Propositions et visites*
card on the mandate page, and remove the page's *Visites d'autres agents* section, without exposing any of A's customer
data.

**Architecture:** `CoBrokerageVisitSummary` gains `matchId` (released `ndopify-dto`; `VisitMapper.toCoBrokerageSummary`
sets it). Partner Central's `MandateController.listingClients` reads the listing's hosted visits once through
`GET /v1/visits/co-brokerage?listing-id=` and passes them to `ListingViews.clients`, which attaches each to its
proposal row by `matchId` and groups it under *Visites à venir*; the page's separate co-brokerage read and section are
deleted. The approved prototype is
`modules/ndopify-partner-central/src/main/html/v2/` (`mandate.html`, `assets/js/partner-central.js`,
`assets/css/visit.css`, `README.md`) — Task 5 ports it, it does not design it again.

**Tech Stack:** Kotlin, Spring Boot MVC + Thymeleaf, `RestClient` + `MockRestServiceServer`, `MockMvc` standalone
setup, JUnit 5 + `kotlin.test`, mockito-kotlin, esbuild for the web app's CSS bundle; Spring Data JPA endpoint tests
against MySQL in `ndopify-server`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/425. The approved prototype and its design note are committed
with this plan under `modules/ndopify-partner-central/src/main/html/v2/`.

## Global Constraints

- Scope: `modules/ndopify-dto` (`CoBrokerageVisitSummary` only), `modules/ndopify-server` (the co-brokerage
  projection and its tests), `modules/ndopify-partner-central` (the landing page's view, controller, template, CSS,
  tests and module docs). No new endpoint, visit state, notification, migration or configuration key.
- `CoBrokerageVisitSummary.matchId: Long = -1` is additive (API-3); the server sets it from `VisitEntity.matchId`.
  A visit with `matchId <= 0` joins no card.
- Join by `matchId` only — never infer the match from agent + listing (ambiguous when one agent has two clients
  visiting the same listing). A hosted visit whose match has no visible proposal row is not shown anywhere on the
  mandate page (no fallback block, no warning); the home page still lists it. This is the grooming decision of
  2026-11-29.
- The hosted block is read-only: the slot (tenant `dateTimeLabel`), the type (*Sur place* / *Visite vidéo*) and the
  *En cours* tag when `CHECKED_IN`. No listing line, no second agent card (the proposal card's footer already names
  the organizer), no customer, mandate, note, code, address, report or feedback, and no `/visits/{id}` link (the
  listing agent has no visit page).
- A card carrying a hosted visit hides its header status tag, as for the agent's own client's visit; a card with
  neither keeps it.
- The co-brokerage read is one call per page, only for a `PUBLISHED` listing (`listingClients` already returns null
  otherwise), and it is secondary: a failed read renders every proposal without a hosted block. A search, a draft and
  a closed/rented/sold listing make no co-brokerage read.
- The Espace agent's (*home page*) *Visites d'autres agents* block is unchanged, `/#co-visit-{id}` included; so is
  `fragments/co-brokerage-visit.html`, which it uses.
- The visit of the agent's own client is unchanged (`fragments/visit-detail.html` and `ProposalRow.visit`).
- French UI; code, comments, logs and docs in English (DOC-4); dates and times through `TenantFormatter` /
  `VisitSlots.dateTimeLabel` (WEB-5, DRY-1). Every page works without JavaScript (WEB-1).
- `ndopify-dto` is a released artifact: build locally against `0.0.119-SNAPSHOT` (a local, uncommitted
  `<ndopify-dto.version>` override), and end the branch with the DTO released and the root `pom.xml` pinning the
  released version, never a `-SNAPSHOT` (the developer's shared-module release procedure).
- `mvn verify` is green in every touched module (ktlint + tests + coverage); `ndopify-server` needs local MySQL.
- Rule IDs this change commits to: SOC-1, SOC-2, SOC-4, DRY-1, DRY-4, KISS-1, KISS-5, TDD-1, TDD-2, TDD-3,
  YAGNI-1, YAGNI-2, DOC-2, DOC-3, API-3, API-5, WEB-1, WEB-5, A11Y-1, A11Y-2, A11Y-4, DS-1, DS-2, DS-3, DS-5,
  PRIV-2, PRIV-6, PRIV-13.

## Review Focus

- **Two clients of the same agent visiting the same listing:** each hosted visit must land in its own match's card.
  An agent + listing join would put both in one card; the two-match test in Task 3 pins it.
- **A hosted visit with no visible proposal row** (`matchId = -1`, a refused/dismissed match, a `RENTED`/`SOLD`
  listing, or a failed matches read): nothing renders — no block, no warning, no extra section. Task 4 and Task 5
  pin the absent section and the absent read.
- **The own-client visit path:** `ProposalRow.visit` and the `visit-detail` fragment must keep their kind, timer and
  `/visits/{id}` link; the hosted block is a separate field and a separate rendering. Task 3 and Task 5.
- **Privacy across the co-brokerage boundary:** the hosted block must carry the slot, the type and *En cours* only —
  never A's customer name, mandate, note, code, address, report or feedback, and no visit-page link. Task 5 asserts
  the block's text and the absence of a link.
- **One read, only when it can render:** a `PUBLISHED` listing makes exactly one `coBrokerageOnListing` call; a
  draft, a search and a closed listing make none; the model no longer carries `coBrokerageVisits`. Task 4.
- **DTO release order:** the partner-central JSON parsing and the server projection both carry `matchId`, and the
  pushed tree pins a released `ndopify-dto` version. Tasks 1, 2 and 7.

---

### Task 1: `CoBrokerageVisitSummary.matchId` and the local DTO build

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/visit/dto/CoBrokerageVisitSummary.kt`
- Modify (local only, never committed): `pom.xml:52` (`<ndopify-dto.version>`)

**Interfaces:**
- Produces: `CoBrokerageVisitSummary.matchId: Long = -1` — the id of the match the visit belongs to; `-1` when the
  server sends none.

- [ ] **Step 1: Add the field**

In `CoBrokerageVisitSummary`, after `listingId`, add:

```kotlin
/** The match the visit belongs to (`T_VISIT.match_id`); -1 without one. */
val matchId: Long = -1,
```

Update the class KDoc to say the summary also carries the match's id so the listing's mandate page attaches it to the
proposal it was sent as.

- [ ] **Step 2: Build the DTO locally and override the version**

The module is `0.0.119-SNAPSHOT`; the root still pins the released `0.0.118`.

```bash
cd modules/ndopify-dto && mvn -q install
```

Set `<ndopify-dto.version>0.0.119-SNAPSHOT</ndopify-dto.version>` in `pom.xml` for the local build only. **Do not
commit this edit**: revert it before the push gate (`git checkout -- pom.xml`); the branch ends on the released
version (Task 7).

- [ ] **Step 3: Commit the DTO field**

```bash
git add modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/visit/dto/CoBrokerageVisitSummary.kt
git commit -m "feat(dto): carry the match id on a co-brokerage visit summary" -m "Refs #425"
```

---

### Task 2: The server projection sets `matchId`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mapper/VisitMapper.kt:83-92`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/endpoint/CoBrokerageVisitEndpointTest.kt`

**Interfaces:**
- Consumes: `CoBrokerageVisitSummary.matchId` (Task 1).
- Produces: `GET /v1/visits/co-brokerage?listing-id=` and `GET /v1/visits/co-brokerage` answer each visit's
  `matchId`; in the fixtures the three hosted visits of listing 101/102 were created on match `50`.

- [ ] **Step 1: Write the failing assertions**

In `CoBrokerageVisitEndpointTest`, in
`the listing agent sees the other agent's confirmed and checked-in visits`, after the agent ids:

```kotlin
assertEquals(listOf(50L, 50L), response.body!!.visits.map { it.matchId })
```

In `no listing id answers the caller's co-brokerage visits across its listings`:

```kotlin
assertEquals(listOf(50L, 50L, 50L), response.body!!.visits.map { it.matchId })
```

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=CoBrokerageVisitEndpointTest` (local MySQL required).
Expected: both fail — `matchId` is `-1`.

- [ ] **Step 3: Set it in the mapper**

In `VisitMapper.toCoBrokerageSummary`, after `listingId = visit.listingId`:

```kotlin
matchId = visit.matchId,
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=CoBrokerageVisitEndpointTest`
Expected: PASS, including `the answer carries no customer, note, code, address, report or feedback` (the new field
adds no such data).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mapper/VisitMapper.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/endpoint/CoBrokerageVisitEndpointTest.kt
git commit -m "feat(server): set the match id on the co-brokerage visit summary" -m "Refs #425"
```

---

### Task 3: `ListingViews.clients` attaches a hosted visit to its proposal row

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt:92-113, 202-231`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt:154-182, 410-528`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt`

**Interfaces:**
- Consumes: `CoBrokerageVisitSummary.matchId` (Task 1).
- Produces: `ProposalRow.hostedVisit: ListingVisitView? = null`; `ListingViews.clients(..., hostedVisits:
  List<CoBrokerageVisitSummary> = emptyList())` (new last parameter, so existing positional calls compile). The new
  `ListingVisitView` carries no agent and no listing title on a proposal card; `id` is the visit's id (the card does
  not render an anchor from it), `at` is `VisitSlots.dateTimeLabel(scheduledAt, tenant, formatter)`, `typeLabel` is
  `VisitRules.typeLabel(type)`, `inProgress` is `status == CHECKED_IN`, `video` is `type == VIDEO`.

- [ ] **Step 1: Write the failing tests**

In `ListingViewsTest`, add a fixture helper and tests next to the existing `clients` tests (the `clients()` helper
takes the new list):

```kotlin
private fun hosted(
    matchId: Long = 9002,
    status: VisitStatus = VisitStatus.CONFIRMED,
    type: VisitType = VisitType.ON_SITE,
    id: Long = 8001,
) = CoBrokerageVisitSummary(
    id = id,
    listingId = 501,
    matchId = matchId,
    agentId = VisitFixtures.OTHER_AGENT_ID,
    status = status,
    type = type,
    scheduledAt = date(2026, 11, 22, 10, 30),
)

private fun clients(
    visits: List<VisitSummary>? = emptyList(),
    hostedVisits: List<CoBrokerageVisitSummary> = emptyList(),
) = ListingViews.clients(
    PROPOSALS, SEARCHES, CUSTOMERS, visits, ProfileFixtures.AGENT.id, TENANT, VisitFixtures.NOW, formatter,
    hostedVisits = hostedVisits,
)

@Test
fun `a hosted visit sits in its match's card, under visits to come`() {
    val view = clients(hostedVisits = listOf(hosted())).proposals

    val row = view.rows.first { it.matchId == 9002L }
    assertEquals(ProposalGroup.UPCOMING, row.group)
    assertNull(row.visit)
    assertEquals("dim. 22 novembre 2026 à 10:30", row.hostedVisit?.at)
    assertEquals("Sur place", row.hostedVisit?.typeLabel)
    assertFalse(row.hostedVisit!!.inProgress)
    assertEquals("Envoyé le 28 oct. 2026", row.sent)
    assertEquals(listOf("Visites à venir", "Intéressés", "En attente"), view.groups.map { it.label })
}

@Test
fun `a checked-in hosted visit is in progress, a video one says so`() {
    val row = clients(hostedVisits = listOf(hosted(status = VisitStatus.CHECKED_IN, type = VisitType.VIDEO)))
        .proposals.rows.first { it.matchId == 9002L }

    assertTrue(row.hostedVisit!!.inProgress)
    assertEquals("Visite vidéo", row.hostedVisit?.typeLabel)
    assertTrue(row.hostedVisit!!.video)
}

@Test
fun `each hosted visit joins its own match`() {
    val view = clients(hostedVisits = listOf(hosted(matchId = 9002), hosted(matchId = 9001, id = 8002)))
        .proposals

    assertEquals(8001L, view.rows.first { it.matchId == 9002L }.hostedVisit?.id)
    assertEquals(8002L, view.rows.first { it.matchId == 9001L }.hostedVisit?.id)
    assertEquals(2, view.rows.count { it.hostedVisit != null })
}

@Test
fun `a hosted visit without a proposal row is ignored`() {
    val view = clients(hostedVisits = listOf(hosted(matchId = -1), hosted(matchId = 9004)))
        .proposals

    assertTrue(view.rows.all { it.hostedVisit == null })
    assertEquals(3, view.rows.size)
    assertEquals(2, view.interested)
}
```

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ListingViewsTest`
Expected: compilation failure — `hostedVisits` and `hostedVisit` are unresolved.

- [ ] **Step 3: Add the view field and the builder**

In `ListingView.kt`, add to `ProposalRow` after `visit`:

```kotlin
/** The visit another agent hosts on this listing for that client; null without one. Read-only: no action, no link. */
val hostedVisit: ListingVisitView? = null,
```

Update the class KDoc: a visit the client asked for sits in the card as [visit]; the visit another agent organizes for
its own client sits there as [hostedVisit].

Update `ListingVisitView`'s KDoc: it is the home block's card and, agent- and listing-less, the block inside a
proposal card.

In `ListingViews.kt`, extract the per-visit builder used by `visits()` and reuse it:

```kotlin
private fun visit(
    visit: CoBrokerageVisitSummary,
    agent: AgentCardView?,
    listingTitle: String?,
    tenant: Tenant,
    formatter: TenantFormatter,
): ListingVisitView =
    ListingVisitView(
        id = visit.id,
        at = visit.scheduledAt?.let { VisitSlots.dateTimeLabel(it, tenant, formatter) }.orEmpty(),
        typeLabel = VisitRules.typeLabel(visit.type),
        inProgress = visit.status == VisitStatus.CHECKED_IN,
        agent = agent,
        listingTitle = listingTitle,
        listingUrl = listingTitle?.let { "/listings/${visit.listingId}" },
        video = visit.type == VisitType.VIDEO,
    )
```

`visits()` maps each summary through `visit(v, agent, title, tenant, formatter)`; the sort and the agent card do not
change.

- [ ] **Step 4: Attach the hosted visits in `clients`**

Add `hostedVisits: List<CoBrokerageVisitSummary> = emptyList()` as the last parameter. At the top of the body:

```kotlin
val hosted = hostedVisits.filter { it.matchId > 0 }.associateBy { it.matchId }
```

For each visible match, `val hostedVisit = hosted[match.id]?.let { visit(it, null, null, tenant, formatter) }`, set
`ProposalRow(hostedVisit = hostedVisit, ...)`, and pass the hosted summary to the group and the comparator (the
summary keeps `scheduledAt`; `ListingVisitView.at` is already formatted):

```kotlin
private fun group(match: Match, visit: VisitCardView?, hosted: Boolean): ProposalGroup =
    when {
        visit?.status == VisitStatus.REQUESTED -> ProposalGroup.REQUESTED
        visit != null && visit.status in setOf(VisitStatus.CONFIRMED, VisitStatus.CHECKED_IN) ->
            ProposalGroup.UPCOMING

        hosted -> ProposalGroup.UPCOMING
        match.status == MatchStatus.ACCEPTED -> ProposalGroup.INTERESTED
        else -> ProposalGroup.WAITING
    }
```

In the comparator, a `UPCOMING` row sorts by its own visit's `at` or else its hosted visit's `scheduledAt` (epoch ms),
nulls last. The `sent` line is the match's `proposedAt` ("Envoyé le …") whenever the row carries either visit.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ListingViewsTest`
Expected: PASS, the existing own-visit and co-brokerage-home tests included.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingView.kt \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViewsTest.kt
git commit -m "feat(npc): attach a hosted visit to its proposal row" -m "Refs #425"
```

---

### Task 4: The controller reads the hosted visits once, for a published listing

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt:178, 398-407, 462-481, 824-882`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt:238-364`

**Interfaces:**
- Consumes: `ListingViews.clients(..., hostedVisits = …)` (Task 3).
- Produces: on a `PUBLISHED` listing's mandate page, `model["listingProposals"]` carries the hosted visits;
  `model["coBrokerageVisits"]` no longer exists. `listingClients` calls `NdVisitClient.coBrokerageOnListing(listing.id)`
  once, and never for a draft or a closed listing.

- [ ] **Step 1: Replace the hosted-visit controller tests**

Delete `approved landlord - published listing - hosted visits`, `approved landlord - hosted visits unavailable`,
`approved landlord - hosted visits with unreadable locations`, `approved landlord - hosted visits with unreadable
agent` and `closed listing mandate - hosted visits of its rented listing`. Keep
`approved landlord - draft listing - no hosted visits`. Add:

```kotlin
@Test
fun `approved landlord - published listing - a hosted visit joins its proposal`() {
    publishedListing()
    doReturn(VisitFixtures.OTHER_AGENT).whenever(agentClient).get(VisitFixtures.OTHER_AGENT_ID)
    doReturn(
        listOf(
            CoBrokerageVisitSummary(
                id = 8001, listingId = 501, matchId = 9002, agentId = VisitFixtures.OTHER_AGENT_ID,
                status = VisitStatus.CONFIRMED, type = VisitType.ON_SITE, scheduledAt = Date(VisitFixtures.NOW),
            ),
        ),
    ).whenever(visitClient).coBrokerageOnListing(501)

    val result = mvc.perform(get("/mandates/201")).andReturn()
    val proposals = model(result)["listingProposals"] as ProposalsView
    val row = proposals.rows.first { it.matchId == 9002L }

    assertNotNull(row.hostedVisit)
    assertNull(row.visit)
    assertNull(row.hostedVisit?.agent)
    assertEquals("Clarisse Mbarga", row.agent?.name) // the card's footer still names the organizer
    assertFalse(proposals.visitsUnavailable)
    assertNull(model(result)["coBrokerageVisits"])
    verify(visitClient).coBrokerageOnListing(501)
}

@Test
fun `approved landlord - a failed hosted read leaves every proposal`() {
    publishedListing()
    doThrow(ResourceAccessException("down")).whenever(visitClient).coBrokerageOnListing(501)

    val proposals = proposals()!!

    assertEquals(3, proposals.rows.size)
    assertTrue(proposals.rows.all { it.hostedVisit == null })
    assertFalse(proposals.visitsUnavailable)
    assertEquals("mandate", mvc.perform(get("/mandates/201")).andReturn().modelAndView?.viewName)
}

@Test
fun `closed listing mandate - no proposals and no hosted read`() {
    doReturn(APPROVED.copy(mandateType = MandateType.LISTING, status = MandateStatus.CLOSED))
        .whenever(mandateClient).get(201)
    doReturn(501L).whenever(listingClient).findIdByMandate(201, APPROVED.agentId!!)
    doReturn(ListingViewsTest.COMPLETE.copy(status = ListingStatus.RENTED)).whenever(listingClient).get(501)

    assertNull(proposals())
    verify(visitClient, never()).coBrokerageOnListing(any())
}
```

Remove the now-unused `ListingVisitView` import (only the deleted tests used it); the file already imports
`CoBrokerageVisitSummary`, `VisitStatus`, `VisitType` and `java.util.Date` — add `kotlin.test.assertNotNull`.

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateControllerTest`
Expected: failures — `model["coBrokerageVisits"]` still set, `row.hostedVisit` null, and the closed listing still calls
the endpoint.

- [ ] **Step 3: Move the read into `listingClients`, delete the second one**

In `MandateController.render`, delete the `hostedVisits` future (the `listing?.takeIf { it.status in HOSTED_STATUSES }
?.let { parallel.async { … } }` block), the `coBrokerage` computation, and `model.addAttribute("coBrokerageVisits", …)`.
Delete the `HOSTED_STATUSES` constant and the `coBrokerageVisits(mandate, listing, visits, locations)` method.

In `listingClients(agent, listing)`, after the own-visits read:

```kotlin
// Secondary: failing, every proposal still shows, without its hosted block and without a warning of its own.
val hosted = lookup("hosted visits of listing ${listing.id}") {
    visitClient.coBrokerageOnListing(listing.id)
} ?: emptyList()
```

Pass `hostedVisits = hosted` to `ListingViews.clients(...)` (named argument). The read stays after
`if (listing.status != ListingStatus.PUBLISHED) return null` and after the matches/mandates lookup, so a draft, a
closed listing or an unreadable proposals read makes no co-brokerage call.

Remove the now-unused imports (`ListingVisitView`, `CoBrokerageVisitSummary`, anything ktlint flags) and update the
`listingClients` KDoc: the hosted visits are attached to their proposal rows by match id.

- [ ] **Step 4: Run the test class to verify it passes**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateControllerTest`
Expected: PASS, the other tests of the class included (the own visits, the proposals, the profile reads).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt
git commit -m "feat(npc): read a listing's hosted visits with its proposals" -m "Refs #425"
```

---

### Task 5: Port the approved prototype into the mandate template

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html:272-341, 294-318`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/visit.css` (after `.visit-detail`, before
  `.proposal-card__meta`)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt:549-580`

**Interfaces:**
- Consumes: `ProposalRow.hostedVisit` (Task 3) and the model attribute `listingProposals` (Task 4).
- Produces: the production markup the approved prototype describes: `<div class="visit-detail visit-detail--hosted"
  data-proposal-hosted-visit>` inside the proposal card, with `[data-hosted-visit-when]`, the two type icons
  (`data-hosted-visit-type-icon="ON_SITE"` / `"VIDEO"`), `[data-hosted-visit-type]` and
  `[data-hosted-visit-progress]` ("En cours", `CHECKED_IN` only). No `[data-co-brokerage-visits]` section remains.

- [ ] **Step 1: Write the failing template tests**

In `MandateTemplateTest`, replace `approved - landlord with listing published - hosted visits block` with:

```kotlin
@Test
fun `approved - landlord with listing published - a hosted visit sits in its proposal card`() {
    doReturn(VisitFixtures.NOW).whenever(clock).millis()
    publishedListing()
    doReturn(
        listOf(
            CoBrokerageVisitSummary(
                id = 8001, listingId = 501, matchId = 9002, agentId = VisitFixtures.OTHER_AGENT_ID,
                status = VisitStatus.CHECKED_IN, type = VisitType.VIDEO,
                scheduledAt = date("2026-11-22T09:30:00Z"), // 10:30 in the tenant's Africa/Douala
            ),
        ),
    ).whenever(visitClient).coBrokerageOnListing(501)

    val page = render(APPROVED.copy(mandateType = MandateType.LISTING))
    val card = page.selectFirst("#proposal-9002")!!

    assertNull(card.selectFirst("[data-proposal-tag]"))
    assertEquals("dim. 22 novembre 2026 à 10:30", card.selectFirst("[data-hosted-visit-when]")?.text())
    assertEquals("Visite vidéo", card.selectFirst("[data-hosted-visit-type]")?.text())
    assertEquals("En cours", card.selectFirst("[data-hosted-visit-progress]")?.text())
    // Read-only and private: no visit page, no second agent card, no customer, no listing line
    assertNull(card.selectFirst("[data-visit-link]"))
    assertEquals(1, card.select("[data-agent-card]").size)
    assertFalse(card.selectFirst("[data-proposal-hosted-visit]")!!.text().contains("Sandrine Eboa"))
    assertNull(page.selectFirst("[data-co-brokerage-visits]"))
}

@Test
fun `a confirmed hosted visit has no en-cours tag and no visit page link`() {
    doReturn(VisitFixtures.NOW).whenever(clock).millis()
    publishedListing()
    doReturn(
        listOf(
            CoBrokerageVisitSummary(
                id = 8001, listingId = 501, matchId = 9002, agentId = VisitFixtures.OTHER_AGENT_ID,
                status = VisitStatus.CONFIRMED, type = VisitType.ON_SITE,
                scheduledAt = date("2026-11-22T09:30:00Z"),
            ),
        ),
    ).whenever(visitClient).coBrokerageOnListing(501)

    val card = render(APPROVED.copy(mandateType = MandateType.LISTING)).selectFirst("#proposal-9002")!!

    assertEquals("Sur place", card.selectFirst("[data-hosted-visit-type]")?.text())
    assertNull(card.selectFirst("[data-hosted-visit-progress]"))
    assertNull(card.selectFirst("[data-visit-link]"))
}

@Test
fun `a hosted visit with no proposal card renders nowhere`() {
    publishedListing()
    doReturn(
        listOf(
            CoBrokerageVisitSummary(
                id = 8001, listingId = 501, matchId = 9004, agentId = VisitFixtures.OTHER_AGENT_ID,
                status = VisitStatus.CONFIRMED, type = VisitType.ON_SITE, scheduledAt = Date(VisitFixtures.NOW),
            ),
        ),
    ).whenever(visitClient).coBrokerageOnListing(501)

    val page = render(APPROVED.copy(mandateType = MandateType.LISTING))

    assertNull(page.selectFirst("[data-proposal-hosted-visit]"))
    assertNull(page.selectFirst("[data-co-brokerage-visits]"))
    assertNull(page.selectFirst("[data-visits-unavailable]"))
}
```

`MandateTemplateTest`'s `date(...)` helper parses an ISO instant; the tenant is `Africa/Douala` (UTC+1), so
`2026-11-22T09:30:00Z` renders `dim. 22 novembre 2026 à 10:30`.

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest`
Expected: failures — no `[data-proposal-hosted-visit]`, and `[data-co-brokerage-visits]` still present.

- [ ] **Step 3: Remove the section and add the block**

In `templates/mandate.html`, delete the `<section … data-co-brokerage-visits>` block (lines 332-341) and update the
comment above *Propositions et visites* to say the hosted visit sits in its match's card, and that a hosted visit
with no proposal row is not shown here (the Espace agent still lists it).

Inside the proposal card, after the own-visit `<th:block>` and before `proposal-card__meta`, port the prototype's
block:

```html
<div class="visit-detail visit-detail--hosted" th:if="${row.hostedVisit}" th:with="v=${row.hostedVisit}"
     data-proposal-hosted-visit>
    <p class="visit-detail__when">
        <span class="visit-detail__icon" aria-hidden="true">
            <svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true" focusable="false"><rect x="3" y="5" width="18" height="16" rx="2"/><path d="M3 10h18M8 3v4M16 3v4"/></svg>
        </span>
        <span th:text="${v.at}" data-hosted-visit-when>dim. 22 novembre 2026 à 10:30</span>
    </p>
    <p class="co-visit-detail__type">
        <svg class="icon" th:unless="${v.video}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true" focusable="false"><path d="M3 10.5 12 3l9 7.5V21H3z"/><path d="M9 21v-6h6v6"/></svg>
        <svg class="icon" th:if="${v.video}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true" focusable="false"><rect x="2" y="6" width="14" height="12" rx="2"/><path d="m16 10 6-3v10l-6-3z"/></svg>
        <span th:text="${v.typeLabel}" data-hosted-visit-type>Sur place</span>
        <span class="status-tag status-tag--info" th:if="${v.inProgress}" data-hosted-visit-progress>En cours</span>
    </p>
</div>
```

Change the header tag's condition to `th:if="${row.visit == null and row.hostedVisit == null}"`, so a card carrying
either visit hides its tag.

- [ ] **Step 4: Port the block's CSS**

In `src/main/assets/css/visit.css`, after the `.visit-detail` rules and before `.proposal-card__meta`, add the
prototype's three rules (`.visit-detail--hosted .visit-detail__when`, `.co-visit-detail__type`,
`.co-visit-detail__type .status-tag`), using the existing tokens (`--space-1`, `--space-2`, `--step-hint`). No new
token and no inline colour (DS-1).

- [ ] **Step 5: Run the template tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateTemplateTest`
Expected: PASS, the own-visit test (`an open visit stays in its card`) included — the `visit-detail` fragment is
untouched.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
        modules/ndopify-partner-central/src/main/assets/css/visit.css \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): show a hosted visit in its proposal card" -m "Refs #425"
```

---

### Task 6: Update the module docs

**Files:**
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (the *Propositions* paragraph and the listing page's
  co-brokerage note)
- Modify: `modules/ndopify-server/CLAUDE.md` (the visit domain's co-brokerage paragraph)

**Interfaces:**
- None: documentation only, in the same branch as the behaviour (DOC-3).

- [ ] **Step 1: Partner Central**

In the mandate-page paragraph: the page no longer renders *Visites d'autres agents*; `listingClients` reads
`GET /v1/visits/co-brokerage?listing-id=` once (a secondary read) and attaches each hosted visit to its proposal row
by `matchId`, under *Visites à venir*, as the read-only slot/type/*En cours* block (no listing line, no second agent
card, no visit page, never A's customer); a hosted visit with no proposal row (a `RENTED`/`SOLD` listing, a lingering
check-in, a failed matches read) is not shown. In the listing page's paragraph, change "that block stays on the Espace
agent and the mandate page" to "that block stays on the Espace agent".

- [ ] **Step 2: Server**

In the visit domain's co-brokerage paragraph, state that `CoBrokerageVisitSummary` carries the visit's `matchId`
(never A's customer, note, code, address, report or feedback), which Partner Central uses to attach it to the
proposal it was sent as.

- [ ] **Step 3: Commit**

```bash
git add modules/ndopify-partner-central/CLAUDE.md modules/ndopify-server/CLAUDE.md
git commit -m "docs(npc, server): document the hosted visit in its proposal card" -m "Refs #425"
```

---

### Task 7: Release `ndopify-dto`, pin it, and verify

**Files:**
- Modify: `pom.xml` (a `fix dependencies: ndopify-dto <version>` commit, only after the release)
- No source file.

**Interfaces:**
- Consumes: Tasks 1–6.
- Produces: `ndopify-dto` `<version>` released and tagged by `ndopify-dto-main.yml`; the root
  `<ndopify-dto.version>` pins it; the branch has no `-SNAPSHOT` in the pushed tree.

- [ ] **Step 1: Follow the developer's shared-module release procedure**

For `ndopify-dto` (the profile's `shared_modules`, first in order): cherry-pick the Task 1 commit onto a fresh
throwaway worktree of `origin/main`, push it, and wait for `ndopify-dto-main.yml` to release and tag
`ndopify-dto-<version>`. A red run or a cherry-pick that does not apply cleanly: stop and report.

- [ ] **Step 2: Pin the released version**

Revert the local `<ndopify-dto.version>0.0.119-SNAPSHOT</ndopify-dto.version>` override, then commit the released
version in the root `pom.xml`:

```bash
git checkout -- pom.xml
git fetch origin && git rebase origin/main
# set <ndopify-dto.version> to the version the release workflow produced, e.g. 0.0.119
git add pom.xml
git commit -m "fix dependencies: ndopify-dto 0.0.119"
```

- [ ] **Step 3: Verify every touched module**

Run, on the tree being pushed, from the repository root:

```bash
(cd modules/ndopify-dto && mvn verify)
(cd modules/ndopify-server && mvn verify)        # needs local MySQL
(cd modules/ndopify-partner-central && mvn verify)
```

Expected: ktlint, tests and the JaCoCo gate green in each. Fix a red build before pushing (never push a red build).

- [ ] **Step 4: Confirm the pushed diff**

```bash
git status --porcelain                              # clean
git diff --stat origin/main                          # only the DTO, server visit projection, partner-central files and pom.xml
git diff origin/main -- pom.xml                      # no -SNAPSHOT
```

The branch is then ready for the PR: the DTO release commit is upstream, the `fix dependencies` commit and the
story's implementation commits are on it.
