# demo: the busy agent's assignments and mandates — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#768](https://github.com/wutsi/ndopify-mono/issues/768) · **Epic:** #766 ·
**PRD:** [PRD-005 — Demo backend](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/005-demo-backend/README.md) · **UI:** no

**Goal:** Add the **busy agent** to `ndopify-demo`, a verified agent who has one offer (assignment) waiting to be
accepted or declined and two approved mandates with signed contracts. Partner Central, unchanged, then shows them on
the Espace agent and on each mandate's page. This story does not add an admin persona (owner's answer, Q1).

**Architecture:** The world gets one more persona (`busy-agent`, id `1003`) and a new world component,
`DemoMandates`, which holds the customers, mandates, assignments, contracts, owner checks and co-brokerage shares, all
built from the real DTOs with fixed ids and dates relative to the start. New `@RestController`s mirror the server's
paths. The searches bind the server's own request DTOs (`SearchMandateRequest`, `SearchAssignmentRequest`) and
filter the signed-in persona's entities by them. The reads check access the way the server does (the mandate's
agent, or the agent it is offered to). Writes (accept, decline) answer success and change nothing. `/v1/assignments`,
`/v1/mandates` and `/v1/mandates/stats` move out of `HomeSearchEndpoints`, whose searches answer empty whatever the
filters. `GET /v1/customers` moves out too: it answers the persona's readable customers, so the *Mes mandats* cards
carry their customers' names as the server's do. `GET /v1/matches` and `GET /v1/offers` join `HomeSearchEndpoints` as
empty lists until #769 and #770.

**Tech Stack:** Kotlin, Spring Boot web MVC (already in the module), `ndopify-dto`, JUnit 5 + `kotlin.test`,
`TestRestTemplate` through `DemoTest`.

**Spec:** the story body of #768 (acceptance criteria `AC1`–`AC8`, assumptions) and PRD-005 §5–§9. The module rules
are in
[`modules/ndopify-demo/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-demo/AGENTS.md),
and the base is #767's plan, [767-demo-sign-in-to-partner-central-as-a-demo-agent.md](767-demo-sign-in-to-partner-central-as-a-demo-agent.md).

## Global Constraints

- `demo` only. No change to `ndopify-dto`, `ndopify-server` (its `routes.txt` included), a web app or
  `docs/prototype/` (`YAGNI-1`, `API-3`). Payloads and search parameters are the real DTO classes: never redeclare a
  wire type or a query parameter name (`DRY-4`, `API-2`).
- **Add, never change.** The `new-agent` and `rejected-agent` personas, their ids, dates and answers stay exactly as
  they are, and #767's tests pass unchanged except `HomeSearchEndpointsTest`'s query strings (Task 2). Every new
  entity belongs to the busy agent or to its customers (`DRY-1`: one world, one owner per entity).
- **Fixed values, each in one constant** (`DRY-1`): persona key `busy-agent` and id `1003`; customer ids `2001`–`2003`;
  mandate ids `3001` (offered), `3002` (approved sale listing), `3003` (approved rental search); assignment ids
  `4001` (PENDING, on `3001`), `4002` and `4003` (ACCEPTED, on `3002` and `3003`); contract ids `ctr-3002`,
  `ctr-3003`. Dates go through `DemoWorld` (`daysAgo`, plus a new `hoursFromNow`), never a fixed date.
- **Synthetic data** (`PRIV-19`): "(démo)" last names, `@demo.invalid` e-mails, phones `+237699000003` (the busy
  agent) to `+237699000006` (its customers). French for every user-facing text. Real place names only from
  `DemoLocations`.
- **Access mirrors the server, not a new rule** (`AUTH-2`, `AUTH-3`). A mandate is readable by its agent, and by the
  agent with a `PENDING` assignment on it (server `MandateAccessService.ensureCanRead`). An assignment is readable by
  its agent (`AssignmentAccessService`). A contract is readable by the agent of the mandate that holds it. A customer
  is readable by the agent of one of its mandates (server `CustomerAccessService`: a mandate whose `agentId` is the
agent, any status, so customer `2001`, behind the unassigned offer `3001`, is not the busy agent's). Another persona gets `403` with the server's code
  (`MANDATE_ACCESS_DENIED`, `ASSIGNMENT_ACCESS_DENIED`, `CONTRACT_ACCESS_DENIED`), and an unknown id `404`
  (`MANDATE_NOT_FOUND`, `ASSIGNMENT_NOT_FOUND`, `CONTRACT_NOT_FOUND`, `CUSTOMER_NOT_FOUND`). The mock copies the
  server's answer, which is why it is a `403` and not `AUTH-4`'s not-found: changing it would show a state the server
  does not produce (PRD-005 anti-goal). Accept and decline also answer `403` to anyone but the assignment's agent.
  Every new route requires the demo token: none joins `DemoAuthenticationFilter`'s public lists (`AUTH-1`).
- **Searches are the persona's only.** `GET /v1/mandates` and `GET /v1/assignments` start from the signed-in persona's
  entities, whatever `agent-id` says (the server forces it for an agent), then apply each filter Partner Central sends:
  `id`, `status`, `mandate-id`, `offered-to`, `closed-from`, `limit`, `offset`. `GET /v1/customers` binds
  `SearchCustomerRequest` and does what the server's `CustomerAccessService.restrict` does for an agent: it starts
  from the customers of the persona's mandates, keeps the `id`s asked among them (all of them when none is asked), and
  answers an empty list, never a `403`, when none is left. A filter the mock does not apply is a
  filter Partner Central never sends: do not implement it (`YAGNI-1`).
- **No not-implemented line on the pages in scope.** Every read the Espace agent and the two approved mandates' pages
  make answers (AC6). The writes not in scope (`POST /v1/mandates/{id}/cancel`, `POST /v1/mandates/{id}/co-brokerage`,
  `POST /v1/mandates/{id}`) stay `501` (`YAGNI-1`).
- Every route the mock serves is a server route (`ServerRouteParityTest`, already in place). Every one this plan adds
  is in `modules/ndopify-server/src/test/resources/openapi/routes.txt` today.
- Tests use `kotlin.test`, extend `DemoTest`, mirror the main package and are named after the behaviour. Each
  criterion's test name starts with its label (`AC2 - …`) (`TDD-2`, `TDD-3`, `TDD-7`, `TDD-8`).
- KDoc on each new class says what it serves and its non-obvious rule (who may read, why a search ignores `agent-id`).
  `README.md` (badges kept) and `demo.sh` list the persona. `AGENTS.md` changes only if a new rule is needed, within
  its 6,000 B budget (`DOC-3`, `DOC-7`).
- `SOC-1`: one controller per server resource (assignments, mandates, contracts, customers). The world data stays in
  `world/`, and the access checks in the endpoint package, beside `CurrentPersona`.

## Review Focus

- **A leak into the empty personas.** A search that filters by `agent-id` from the query string instead of by the
  signed-in persona would show the busy agent's mandates to `new-agent` with `?agent-id=1003`. Pinned by Task 2's and
  Task 3's AC7 tests.
- **The cards' customers.** `HomeController.loadMandateCustomers` titles each *Mes mandats* card with its customer,
  through `NdCustomerClient.search` (`GET /v1/customers?id=2002&id=2003&limit=2`). An empty answer does not fail: the
  card falls back to a party-and-type title, a state the server never produces for its agent, so only Task 4's
  customer-search test shows it. Never leave that search empty for the busy agent.
- **An `offered-to` search that ignores the caller.** `GET /v1/mandates?offered-to=1003`, sent by `new-agent`, must
  answer empty: the server answers an agent's search with that agent's offers only.
- **A read the approved mandate's page makes that the mock does not serve.** The page tolerates it (`lookup`), so
  nothing fails. Only the `not-implemented` log line shows it. Pinned by Task 4's page-read test, which replays the
  page's reads (listed there) and asserts none answers `501`.
- **Binding.** `HomeSearchEndpointsTest` sends `status=ACTIVE`, which is not a `MandateStatus`. Once the mandate search
  binds `SearchMandateRequest`, that query is a `400`. The test must send real statuses, as Partner Central does
  (`MandateRules.ACTIVE`), and not have the binding loosened to fit it.
- **The offered mandate's view.** Mandate `3001` is `PENDING_ASSIGNMENT` with no agent and no nationality, as the
  server returns it to an offered agent. Do not "fix" it to `ASSIGNED` after an accept: writes are not kept (story
  assumption). After the accept redirect Partner Central therefore shows its locked view ("Mandat non accepté"), which
  is what AC3 expects: never add in-memory state, nor change Partner Central, to show the acceptance message.
- **Dates.** An expiry before the start (`daysAgo`) hides the offer: Partner Central drops expired offers. The offer
  expires `hoursFromNow(20)`.

---

### Task 1: The busy agent and its mandates in the world

**Files:**
- Modify: `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/world/DemoWorld.kt` — add
  `fun hoursFromNow(n: Long): Date`
- Modify: `.../demo/world/Personas.kt` — add `BUSY_AGENT = "busy-agent"`, `BUSY_AGENT_ID = 1003L`, and the persona.
  Give the private `persona(...)` helper a `joinedDaysAgo: Long = 2` parameter (and `experienceLevel` with the current
  default), so the two existing personas build exactly as before.
- Create: `.../demo/world/DemoMandates.kt` (a `@Component`, built from `DemoWorld`)
- Test: `.../demo/world/DemoMandatesTest.kt`, `.../demo/world/PersonasTest.kt` (create if absent)

**Interfaces:**
- Produces: `class DemoMandates(world: DemoWorld)` with the world's read-only lists and lookups:
  `customers: List<Customer>`, `mandates: List<Mandate>`, `assignments: List<Assignment>`,
  `contracts: List<Contract>`, `fun ownership(mandateId: Long): OwnershipVerification?`,
  `fun coBrokerage(mandateId: Long): CoBrokerage?`, and `fun summary(mandate: Mandate): MandateSummary` /
  `fun summary(assignment: Assignment): AssignmentSummary`. Each summary copies the same-named fields of its full DTO.
  The ids are constants on its companion (Global Constraints).
- The busy agent: "Brigitte" "Occupée (démo)", `brigitte.occupee@demo.invalid`, `+237699000003`, `VERIFIED`, KYC case
  `kyc-1003` (`VERIFIED`), Douala with neighbourhoods Akwa, Bonapriso and Bonanjo, an experience level above `NOVICE`,
  and joined 180 days ago.
- The entities (French text, synthetic):
  - customers `2001` "Paul Vendeur (démo)", `2002` "Claire Propriétaire (démo)", `2003` "Marc Locataire (démo)",
    each with an `@demo.invalid` e-mail and a `+23769900000x` WhatsApp number (4, 5, 6);
  - mandate `3001`: LISTING, SALE, house (`propertyType` a house, residential category), Douala/Bonapriso, a price in
    XAF, 4 rooms, status `PENDING_ASSIGNMENT`, `agentId = null`, no `contractId`, no `nationality`, customer `2001`,
    created 1 day ago;
  - mandate `3002`: LISTING, SALE, apartment, Douala/Akwa, a price in XAF, agent `1003`, `APPROVED`,
    `approvedAt = daysAgo(12)`, `contractId = "ctr-3002"`, customer `2002`;
  - mandate `3003`: SEARCH, RENTAL, apartment, Douala/Bonanjo, a monthly budget in XAF, agent `1003`, `APPROVED`,
    `approvedAt = daysAgo(8)`, `contractId = "ctr-3003"`, customer `2003`;
  - assignment `4001`: mandate `3001`, agent `1003`, `PENDING`, created 2 hours ago, `expiresAt = hoursFromNow(20)`;
    `4002` and `4003`: `ACCEPTED`, on `3002` and `3003`, created before their mandate's approval;
  - contracts `ctr-3002` (`SALE_LISTING`) and `ctr-3003` (`SEARCH`): `SIGNED`, a readable `number`, `durationMonths = 6`,
    a `commissionRate` within 1..20, a `visitFee` (none on the sale, a small XAF amount on the rental), `signedAt`,
    `validFrom` and `validUntil` (6 months on), and two signed parties, a `MANDATOR` (the customer) and an `AGENT`
    (the busy agent);
  - the owner check of `3002`: `VERIFIED`, no reasons, location `MATCH`. The co-brokerage share of `3002`: rate 50, and
    the `base` and `amount` the server's formula gives for its price and commission. Read the server's
    `MandateCoBrokerageService` (or the class `GET /v1/mandates/{id}/co-brokerage` calls) and copy the arithmetic's
    result as constants, not the formula.
- Field values: give every field the cards and the mandate page print (`MandateCards`, `MandateView`) a value, and
  leave the rest at the DTO defaults.

- [ ] **Step 1: Write the failing tests**
  - `DemoMandatesTest` `"AC8 - the busy agent's dates are relative to the start"`: with a fixed `Clock`,
    `assignments[4001].expiresAt` is after `startedAt` and within 24 h of it. Each contract's `signedAt` is before
    `startedAt`, and its `validUntil` after it.
  - `"AC8 - the busy agent's world is synthetic"`: every customer's last name ends with "(démo)", every e-mail ends
    with `@demo.invalid`, and every WhatsApp number matches `^\+23769900000[0-9]$`.
  - `"AC8 - every mandate's city and neighbourhoods are demo locations"` (ids in `DemoLocations.all`).
  - `"AC8 - each approved mandate has a signed contract and an accepted assignment"`, and `"AC8 - the offered mandate
    has no agent and one pending assignment to the busy agent"`.
  - `PersonasTest` `"AC8 - the existing personas are unchanged"`: `new-agent` and `rejected-agent` keep their ids,
    names, `joinedAt == daysAgo(2)` and `NOVICE`. `"AC1 - the busy agent is a verified agent"`: `byKey("busy-agent")`
    has id `1003`, `KycStatus.VERIFIED`, a `VERIFIED` KYC case, and a last name ending with "(démo)".
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='DemoMandatesTest,PersonasTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): add the busy agent and its mandates to the world`.

### Task 2: Assignments: the pending offer, accept and decline

**Files:**
- Create: `.../demo/endpoint/AssignmentEndpoints.kt` (`/v1/assignments`)
- Modify: `.../demo/endpoint/HomeSearchEndpoints.kt` — remove `GET /v1/assignments`, and update the KDoc: its searches
  answer empty for every persona until a story gives them data
- Modify: `.../demo/endpoint/HomeSearchEndpointsTest.kt` — move the assignment and mandate reads to Task 2's and Task 3's
  tests, with Partner Central's real query strings (Review Focus, *Binding*)
- Test: `.../demo/endpoint/AssignmentEndpointsTest.kt`

**Interfaces:**
- `GET /v1/assignments` binds `SearchAssignmentRequest` (no annotation: Spring binds the `@BindParam` constructor). It
  answers `SearchAssignmentResponse` with the persona's assignments filtered by `ids`, `mandateIds` and `statuses`
  (an empty filter matches all), newest first, then `offset`/`limit`.
- `GET /v1/assignments/{id}` → `GetAssignmentResponse`, with access as in the Global Constraints.
- `POST /v1/assignments/{id}/accept` and `/decline`: the read's access check, then an empty `200`.

- [ ] **Step 1: Write the failing tests**
  - `"AC2 - the busy agent's pending offer"`: as `busy-agent`, `GET /v1/assignments?agent-id=1003&status=PENDING` →
    one assignment, `4001`, mandate `3001`, `expiresAt` in the future.
  - `"AC3 - accepting answers success and changes nothing"`: `GET /v1/assignments/4001` → mandate `3001`.
    `POST /v1/assignments/4001/accept` → `200`, and the next pending search still returns `4001` as `PENDING`.
  - `"AC4 - declining answers success and changes nothing"`: the same with `/decline`.
  - `"AC6 - an approved mandate's accepted assignment"`: `GET /v1/assignments?mandate-id=3002&status=ACCEPTED` →
    `4002`.
  - `"AC7 - another persona reads none of the busy agent's assignments"`: as `new-agent`,
    `GET /v1/assignments?agent-id=1003&status=PENDING` → empty list. `GET /v1/assignments/4001` and
    `POST /v1/assignments/4001/accept` → `403` `ASSIGNMENT_ACCESS_DENIED`. `GET /v1/assignments/9` → `404`
    `ASSIGNMENT_NOT_FOUND`. Without a token → `401`.
  - `"AC7 - the empty personas still have no offer"`: as `new-agent` and `rejected-agent`, the pending search for their
    own id answers `SearchAssignmentResponse()`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='AssignmentEndpointsTest,HomeSearchEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement. Put the ownership check in one private function per controller (as `AgentEndpoints.own`),
  throwing the module's `NotFoundException` for a `404`. For the `403`, add a sibling `AccessDeniedException(code)` if
  the module has none, answered by the same advice that answers `NotFoundException`. Find where that one is handled
  and extend it, rather than adding a second advice.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): serve the busy agent's assignments`.

### Task 3: Mandates: Mes mandats, the offered mandate, and each mandate's secondary reads

**Files:**
- Create: `.../demo/endpoint/MandateEndpoints.kt` (`/v1/mandates`)
- Modify: `.../demo/endpoint/HomeSearchEndpoints.kt` — remove `GET /v1/mandates` and `GET /v1/mandates/stats`
- Test: `.../demo/endpoint/MandateEndpointsTest.kt`

**Interfaces:**
- `GET /v1/mandates` binds `SearchMandateRequest` and answers `SearchMandateResponse` of `MandateSummary`. Without
  `offeredTo`, it searches the persona's own mandates (`agentId == persona.agent.id`) and filters them by `ids`,
  `statuses` and `closedFrom` (`closedAt >= closedFrom`). With `offeredTo`, it answers the mandates on which the
  persona has a `PENDING` assignment, and only when `offeredTo` is the persona's agent id: any other value answers
  empty. Then `offset`/`limit`.
- `GET /v1/mandates/{id}` → `GetMandateResponse`, readable by its agent or the offered agent.
- `GET /v1/mandates/stats` binds `SearchMandateStatsRequest`: one zero-count `MandateStats` per readable mandate id
  asked (#769/#770 add counts).
- `GET /v1/mandates/{id}/ownership` → `GetOwnershipVerificationResponse` from `DemoMandates.ownership`. For a SEARCH
  mandate, answer what the server answers: check `MandateEndpoints` or its service for the status and code, and copy
  them.
- `GET /v1/mandates/{id}/co-brokerage` → `GetMandateCoBrokerageResponse`, LISTING only, with the same rule for a SEARCH.
- `GET /v1/mandates/{id}/documents` → `SearchMandateDocumentResponse()` (empty), readable by the mandate's agent.

- [ ] **Step 1: Write the failing tests**
  - `"AC5 - Mes mandats holds the two approved mandates"`: as `busy-agent`, the query `NdMandateClient.active` sends
    (`/v1/mandates?agent-id=1003&status=ASSIGNED&status=PENDING_APPROVAL&status=APPROVED&status=UNDER_OFFER&limit=100`)
    → `3002` and `3003`, both `APPROVED`, each with its `contractId`. The `ended` query (`status=CLOSED&status=CANCELLED`
    with `closed-from`) → empty.
  - `"AC2 - the offered mandate"`: `/v1/mandates?offered-to=1003` → `3001` only, `PENDING_ASSIGNMENT`.
    `GET /v1/mandates/3001` → `agentId == null`, `nationality == null`.
  - `"AC6 - an approved mandate and its secondary reads"`: `GET /v1/mandates/3002` → `APPROVED`, customer `2002`.
    Ownership → `VERIFIED`. Co-brokerage → rate 50. Documents → empty. Stats for `3003` → one zero record.
  - `"AC7 - another persona reads none of the busy agent's mandates"`: as `new-agent`, `?agent-id=1003&status=APPROVED`
    and `?offered-to=1003` → empty. `GET /v1/mandates/3002`, `/3002/ownership`, `/3002/co-brokerage` and
    `/3002/documents` → `403` `MANDATE_ACCESS_DENIED`. `GET /v1/mandates/9` → `404` `MANDATE_NOT_FOUND`.
  - `"AC7 - the empty personas still have no mandate"`: the `active` query for `1001`, and for `1002` as
    `rejected-agent` → `SearchMandateResponse()`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='MandateEndpointsTest,HomeSearchEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): serve the busy agent's mandates`.

### Task 4: Contracts, customers, and the mandate page's empty sections

**Files:**
- Create: `.../demo/endpoint/ContractEndpoints.kt` (`GET /v1/contracts/{id}`)
- Create: `.../demo/endpoint/CustomerEndpoints.kt` (`GET /v1/customers` and `GET /v1/customers/{id}`)
- Modify: `.../demo/endpoint/HomeSearchEndpoints.kt` — remove `GET /v1/customers`; add `GET /v1/matches`
  (`SearchMatchResponse()`) and `GET /v1/offers` (`SearchOfferResponse()`)
- Test: `.../demo/endpoint/ContractEndpointsTest.kt`, `.../demo/endpoint/CustomerEndpointsTest.kt`,
  `.../demo/endpoint/MandatePageReadsTest.kt`

**Interfaces:**
- `GET /v1/contracts/{id}` → `GetContractResponse`, readable by the agent of the mandate whose `contractId` it is.
- `GET /v1/customers` binds `SearchCustomerRequest` and answers `SearchCustomerResponse` of `CustomerSummary` (the
  same-named fields of each `Customer`): the persona's readable customers filtered by `ids`, as in the Global
  Constraints, then `offset`/`limit`. For `new-agent` and `rejected-agent`, whose mandates are none, it answers
  `SearchCustomerResponse()`, as #767's search did.
- `GET /v1/customers/{id}` → `GetCustomerResponse`, readable by the agent of one of the customer's mandates.
  Otherwise `404` `CUSTOMER_NOT_FOUND`: check the server's customer endpoint for its denied answer and copy it, or
  record in the KDoc why it differs.
- Check the response type names against `ndopify-dto` before writing: `GetContractResponse`, `GetCustomerResponse`,
  `SearchMatchResponse`, `SearchOfferResponse`. Use whatever `NdContractClient`, `NdCustomerClient`, `NdMatchClient`
  and `NdOfferClient` read.

- [ ] **Step 1: Write the failing tests**
  - `ContractEndpointsTest` `"AC6 - the approved mandates' signed contracts"`: `ctr-3002` and `ctr-3003` → `SIGNED`,
    `durationMonths == 6`, a `commissionRate`, `signedAt` set, two parties with `signed == true`.
    `"AC7 - another persona cannot read them"`: as `new-agent` → `403` `CONTRACT_ACCESS_DENIED`. `ctr-9` → `404`
    `CONTRACT_NOT_FOUND`.
  - `CustomerEndpointsTest` `"AC6 - an approved mandate's customer"`: `2002` → "Claire" / "Propriétaire (démo)".
    `"AC7 - another persona cannot read it"`.
  - `CustomerEndpointsTest` `"AC5 - Mes mandats titles its cards with their customers"`: as `busy-agent`, the query
    `HomeController.loadMandateCustomers` sends through `NdCustomerClient.search` for the two approved mandates
    (`/v1/customers?id=2002&id=2003&limit=2`; name the client method in a comment beside it) → `2002`
    "Claire Propriétaire (démo)" and `2003` "Marc Locataire (démo)".
  - `CustomerEndpointsTest` `"AC7 - a customer search answers only the persona's customers"`: as `busy-agent`,
    `?id=2001&id=2002` → `2002` only, and `?id=2001` → empty (the unassigned offer's customer). As `new-agent` and
    `rejected-agent`, `?id=2002&id=2003&limit=2` → `SearchCustomerResponse()`, not a `403`.
  - `MandatePageReadsTest` `"AC6 - every read of an approved mandate's page answers"`: as `busy-agent`, for `3002`
    and `3003`, replay the reads `MandateController.render` makes for an `APPROVED` mandate. These are the mandate, its
    documents, ownership (LISTING), stats (SEARCH), matches (`NdMatchClient.search`'s query), visits
    (`NdVisitClient.find`'s query for the mandate), offers (`NdOfferClient.search` and `searchByListingMandate`),
    listing id (`NdListingClient.findIdByMandate`), co-brokerage (LISTING), the contract, the customer and the
    accepted assignment. No status is `501`. Copy each query string from its Partner Central client, and name the
    client method in a comment beside it so that a client change is easy to follow.
  - The same test for the Espace agent: as `busy-agent`, every query `HomeController.show` sends (its clients'
    queries for agent `1003`, the customer search included) → none `501`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='ContractEndpointsTest,CustomerEndpointsTest,MandatePageReadsTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): serve the busy agent's contracts and customers`.

### Task 5: The start script, the README, and a run in the browser

**Files:**
- Modify: `modules/ndopify-demo/demo.sh` — `PERSONAS=(new-agent rejected-agent busy-agent)`
- Modify: `modules/ndopify-demo/README.md` — a `busy-agent` row in the persona table ("A verified agent with an offer
  to answer and two signed mandates; the sales-demo persona"). Use a targeted edit, so the badge lines stay.
- Modify: `modules/ndopify-demo/AGENTS.md` — only if a rule came up that the KDoc cannot hold (6,000 B budget)

- [ ] **Step 1:** Run `mvn -pl modules/ndopify-demo -am verify`: ktlint, every test (#767's included, and
  `ServerRouteParityTest`), and the coverage gate — PASS.
- [ ] **Step 2:** Run `modules/ndopify-demo/demo.sh partner-central` and open the `busy-agent` link. Walk through the
  Espace agent, accept and decline the offer, and open both approved mandates. The terminal must show no
  `not-implemented` line. This is the developer's own check, not QA (PRD-005 §9 #12). Fix what it shows before the
  PR.
- [ ] **Step 3:** Commit: `docs(demo): list the busy agent persona`.

---

## QA

The demo is never deployed: these checks run on a local checkout, on the story's branch before the merge (PRD-005
§9 #12) or on `main` after it, with `modules/ndopify-demo/demo.sh partner-central`. Every script starts the demo
itself, so a restart resets the world and no script depends on another's run.

```yaml
- ac: AC1
  type: manual
  title: The busy agent's link signs in without a code as a verified agent
  as: the busy-agent persona
  start: "demo: modules/ndopify-demo/demo.sh partner-central, from a checkout with nothing on ports 8081 and 8090"
  steps:
    - Run modules/ndopify-demo/demo.sh partner-central and wait for its sign-in block
    - Open the busy-agent sign-in link in a private window
  expect:
    - The sign-in block has a busy-agent line with a http://localhost:8090/demo/sign-in?persona=busy-agent link
    - The Espace agent opens with no sign-in page and no code asked, showing "Brigitte Occupée (démo)"
    - No identity banner is shown
  note: The AC1 tests prove the persona the mock signs in; this check proves the script prints it and Partner Central renders it.

- ac: AC2
  type: manual
  title: The Espace agent shows one pending offer to accept or decline
  as: the busy-agent persona
  start: "web: http://localhost:8081/, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Scroll to the offered mandates section
  expect:
    - One offered mandate is shown, a house for sale in Bonapriso, Douala
    - Its price is in the tenant's format, ending in "FCFA"
    - It shows a time left before it expires, not "expired"
    - It has an "Accepter" and a "Décliner" button
    - The script's terminal shows no "not-implemented" line

- ac: AC3
  type: manual
  title: Accepting the offer lands on the offered mandate's locked page and changes nothing
  as: the busy-agent persona
  start: "web: http://localhost:8081/, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Click "Accepter" on the offered mandate
    - Note the page you land on
    - Open http://localhost:8081/
  expect:
    - The landing page's URL is http://localhost:8081/mandates/3001 and it shows the locked view "Mandat non accepté", with no error page
    - Back on the Espace agent, the same offered mandate is still shown with its "Accepter" and "Décliner" buttons
  note: The mandate page shows mandate 3001 as the world holds it, still waiting for an agent, because writes are not kept (PRD-005 §5.5), so Partner Central shows its locked view, not its acceptance message. The acceptance message and an accepted mandate that stays assigned are checked on TEST.

- ac: AC4
  type: manual
  title: Declining the offer answers as if it worked and changes nothing
  as: the busy-agent persona
  start: "web: http://localhost:8081/, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Click "Décliner" on the offered mandate and confirm if asked
    - Reload http://localhost:8081/
  expect:
    - Partner Central shows its "declined" message above the offered mandates
    - After the reload, the same offered mandate is shown again

- ac: AC5
  type: manual
  title: Mes mandats shows the two approved mandates, each opening its page
  as: the busy-agent persona
  start: "web: http://localhost:8081/, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Scroll to "Mes mandats"
    - Open each of its two cards, then go back
  expect:
    - "Mes mandats" shows exactly two mandates, an apartment for sale in Akwa and an apartment to rent in Bonanjo
    - Both read as signed (approved), with their price in the tenant's format
    - Each card opens http://localhost:8081/mandates/3002 or http://localhost:8081/mandates/3003

- ac: AC6
  type: manual
  title: Each approved mandate's page shows its signed contract and its empty sections without an error
  as: the busy-agent persona
  start: "web: http://localhost:8081/mandates/3002, signed in as busy-agent through a fresh demo.sh run"
  steps:
    - Read the page of mandate 3002
    - Open http://localhost:8081/mandates/3003 and read it
  expect:
    - Each page shows the mandate as signed, its customer's name ending in "(démo)", and the contract's duration "6 mois", its commission and its visit fee
    - The 3002 page shows the owner check as verified
    - No section of either page says it is unavailable; the listing, matches, visits, offers and documents sections show their empty state
    - The script's terminal shows no "not-implemented" line while the two pages load
  note: The AC6 tests replay every read the page makes; this check proves Partner Central renders the answers as a signed mandate.

- ac: AC7
  type: covered
  title: A persona reads only its own mandates, offers, contracts and customers, and the empty personas stay empty
  note: The mock's own access rule, proven by the AC7 endpoint tests; Partner Central cannot change what the mock answers.

- ac: AC8
  type: covered
  title: The busy agent's entities are synthetic, fixed, dated from the start, and the existing personas are unchanged
  note: The world's construction, proven by the AC8 world tests; the persona's line in demo.sh is checked by AC1's script.
```
