# demo: the contract auto-renewal stories can be tested on the demo — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#911](https://github.com/wutsi/ndopify-mono/issues/911) (`UI: no`)
**Base:** b8981e6c858a6b188c0dee052e9709a9a59a97e5
**Builds on:** none

**Goal:** The manual QA of #889, #890 and #891 can be replayed on the demo: five new mandates of the busy agent, and the
mock's contract send, renewal stop and e-mail code sign-in.

**Architecture:** Data added to the mock's world (`DemoMandates`), plus four `POST` routes that copy the server's checks
and keep nothing. No web app, `ndopify-server` or `ndopify-dto` change.

**Tech Stack:** Kotlin, Spring Boot web MVC, `ndopify-dto`, JUnit 5 + `kotlin.test`, `TestRestTemplate` through `DemoTest`.

**Spec:** the story body of #911 (`AC1`–`AC7`, *Decisions*, *Assumptions*), PRD-005 §5–§9
([PRD](../prd/005-demo-backend/README.md)), PRD-007 ([PRD](../prd/007-contract-auto-renewal/README.md)), and the module's
[`AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-demo/AGENTS.md).

Paths are relative to `modules/ndopify-demo/`. `demo/` is `src/main/kotlin/com/wutsi/ndopify/demo/`; tests mirror it under
`src/test/kotlin/com/wutsi/ndopify/demo/`.

This change was trialled on the base: it compiled, ktlint passed, the only existing tests it broke are the five Task 1
names, and the QA scripts below were walked through Partner Central and the e-signature portal with no `501`. Revised once
`ctr-3011` proved to be a state the server never produces: its contract is cancelled with its mandate. That revision was
trialled on the story's branch (`mvn verify` of the module); the QA scripts were not walked again, since neither contract page
reads the contract's status.

## File Structure

| File | Change |
|---|---|
| `demo/world/DemoMandates.kt` | Five searches, their assignments, four contracts; the builders take a status, a duration, the option and past renewals |
| `demo/endpoint/ContractAccess.kt`, `demo/endpoint/ContractEndpoints.kt` | The renewal stop |
| `demo/endpoint/MandateEndpoints.kt` | The contract send |
| `demo/endpoint/AuthEndpoints.kt`, `demo/security/DemoAuthenticationFilter.kt` | The e-mail code sign-in, public as on the server |
| `demo/world/Personas.kt` | KDoc of `CONTRACT_PARTY` only |
| `README.md`, `AGENTS.md` | The new states, the code, the exception to PRD-005 |
| Tests: `world/DemoMandatesTest.kt`, `endpoint/MandateEndpointsTest.kt`, `endpoint/ContractEndpointsTest.kt`, `endpoint/ContractAccessTest.kt`, `endpoint/AuthEndpointsTest.kt` | New tests, and the pinned lists the new mandates move |

## Global Constraints

- **YAGNI-1, SOC-4.** `ndopify-demo` only. No new persona, customer, phone number, listing or match.
- **Add, never change** (module rule). Every existing mandate, contract, assignment, customer and persona keeps its values.
  When a test pins an old list, change the assertion, never the world.
- **Append.** The new searches go right after `REQUESTING_SEARCH`, before the other agent's mandates; assignments and
  contracts go last in their lists.
- **DRY-1.** Each id, age and duration is one constant. The code `123456` is one constant.
- **States are the server's.** An `ASSIGNED` mandate has no contract. Cancelling a mandate cancels its contract, a signed one
  included (`MandateService.cancel`, `ContractService.cancel`): the contract is `CANCELLED`, with `renewalEnded` true, and
  only its status changes, so it keeps `signedAt`, `validUntil` and `autoRenewal`. A renewal anchors on the previous end date,
  in the tenant's time zone.
- **AUTH-1, AUTH-7.** `/v1/otp` and `/v1/auth` are public because they are on the server (`PublicEndpoints`); every new route
  has its refusal tests. The two other routes stay behind the demo token.
- **TRUST-5.** The code is a documented demo value, not a secret: it opens only the loopback mock, which already hands the same
  token out at `/demo/access-token`. Never log a request body, a code or a token.
- **Dates through `DemoWorld`**. **Synthetic data only** (PRIV-19). French for the mandates' remarks (DOC-4).
- **KISS-5, TDD-1, TDD-2, TDD-8, DOC-3.** Follow the module's builders and access classes; failing test first; KDoc and
  `README.md` change with the code.

## Review Focus

- **A start at a month's end.** D6 is signed 34 days before the start for one month, so whatever the month it has renewed
  exactly once and its new end date is still ahead. Pinned in Task 1 at several starts.
- **The fold of *Mes mandats*.** `3003` must stay among the five visible cards. Marc's `3010` is newer, and nothing else signed may
  be newer than `3003`. The mock's order is pinned in Task 1; the page's in AC7's QA script.
- **A mandate older than its customer.** Marc's party was created 10 days before the start; his new mandates are 9 days old.
  Pinned in Task 1.
- **A cancelled contract that was signed.** Both contract pages show `ctr-3011` because it has a `signedAt` and `renewalEnded`,
  not because of its status. Without `signedAt`, the e-signature page would read *Contrat non disponible*. Pinned in Task 1.
- **A stop by the wrong side.** The agent stops through the mandate's agent, the customer through a signing row of the
  contract: `403` comes before `409`, as on the server. Pinned in Task 3.
- **The code never widens.** Another address, another code or another application is refused. Pinned in Task 4.

---

### Task 1: The five mandates and their contracts

**Files:**
- Modify: `demo/world/DemoMandates.kt`
- Test: `world/DemoMandatesTest.kt`, `endpoint/MandateEndpointsTest.kt`, `endpoint/ContractEndpointsTest.kt`

**Interfaces:**
- Produces, in `DemoMandates`' companion: `UNSENT_SEARCH = 3008L`, `RENEWAL_PENDING_SEARCH = 3009L`,
  `RENEWABLE_SEARCH = 3010L`, `CANCELLED_SEARCH = 3011L`, `RENEWED_SEARCH = 3012L`; the matching `…_ASSIGNMENT` ids
  `4008L`–`4012L`; `RENEWAL_PENDING_CONTRACT = "ctr-3009"`, `RENEWABLE_CONTRACT = "ctr-3010"`,
  `CANCELLED_CONTRACT = "ctr-3011"`, `RENEWED_CONTRACT = "ctr-3012"`. Contract party ids follow `<contract>-mandator`.

The values:

| Story's row | Mandate | Customer | Status | Created / approved, days ago | Budget (monthly) | Remark |
|---|---|---|---|---|---|---|
| D1 | `3008` | `VISITING_CUSTOMER` (Sophie) | `ASSIGNED` | 2 / — | 200 000 | "Pour sa sœur, étudiante, dans une résidence sécurisée." |
| D2 | `3009` | `OWNER_CUSTOMER` (Claire) | `PENDING_APPROVAL` | 2 / — | 300 000 | "Pour se loger après la vente de son appartement." |
| D3 | `3010` | `TENANT_CUSTOMER` (Marc) | `APPROVED` | 9 / 7 | 220 000 | "Pour ses parents, au rez-de-chaussée ou avec ascenseur." |
| D5 | `3011` | `TENANT_CUSTOMER` (Marc) | `CANCELLED` | 9 / 7, closed 1 | 180 000 | "Pour un collègue en mission à Douala." |
| D6 | `3012` | `REQUESTING_CUSTOMER` (Alain) | `APPROVED` | 36 / 34 | 230 000 | "Pour son frère, proche de son futur bureau." |

| Contract | Status | Signed, days ago | Duration | `autoRenewal` | Past renewals | `renewalEnded` |
|---|---|---|---|---|---|---|
| none for `3008` | | | | | | |
| `ctr-3009` | `PENDING_SIGNATURE`, requested 3 hours ago | — | 6 | true | 0 | false |
| `ctr-3010` | `SIGNED` | 7 | 6 | true | 0 | false |
| `ctr-3011` | `CANCELLED`, with its mandate | 7 | 6 | true | 0 | true |
| `ctr-3012` | `SIGNED` | 34 | 1 | true | 1 | false |

All four are `ContractType.SEARCH` at `SEARCH_COMMISSION_RATE`, numbered from their mandate id. `3011` has
`cancellationCode = CHANGE_OF_PLANS` and `modifiedAt` = `closedAt`. Each mandate has an `accepted(…)` assignment, offered the
day the mandate was created.

- [ ] **Step 1: Write the failing tests**, in `world/DemoMandatesTest.kt` but for AC3's, in `endpoint/ContractEndpointsTest.kt`

  - `AC1 - one search waits for its first send and another for its signature with auto-renewal on`: `3008` is `ASSIGNED` with
    no contract; `ctr-3009` is `PENDING_SIGNATURE` with `autoRenewal` true; `ctr-3005` keeps it false.
  - `AC2 - the contracts show every renewal state`: the second table's status, duration, `autoRenewal`, history size and
    `renewalEnded` for `ctr-3010` to `ctr-3012`, each with a `signedAt`: `ctr-3011` is `CANCELLED`, the two others `SIGNED`.
    `ctr-3003` stays `SIGNED`, with `autoRenewal` false and no history.
  - `AC3 - the contract party reads each renewal state, and no other party's contract`: as the contract party, the search by
    `<contract>-mandator` finds `ctr-3010`, `ctr-3003` and `ctr-3011`, and `GET /v1/contracts/{id}` answers their status
    (`SIGNED`, `SIGNED`, `CANCELLED`), `autoRenewal` and `renewalEnded`, with a `signedAt` and a `validUntil`. The search by
    `ctr-3002-mandator` finds nothing.
  - `AC7 - the new mandates are states the server produces at any start`: build the world at each of
    `2026-03-10T09:00:00Z`, `2026-03-31T23:30:00Z`, `2026-01-31T00:10:00Z`, `2028-03-01T12:00:00Z`,
    `2026-12-25T22:00:00Z` (`Clock.fixed`), and assert, for each start:

```kotlin
val contractStatuses = mapOf(
    MandateStatus.PENDING_APPROVAL to ContractStatus.PENDING_SIGNATURE,
    MandateStatus.APPROVED to ContractStatus.SIGNED,
    MandateStatus.CANCELLED to ContractStatus.CANCELLED,
) // none for ASSIGNED: no contract yet
mandates.mandates.filter { it.agentId == Personas.BUSY_AGENT_ID }.forEach { mandate ->
    val customer = mandates.customers.single { it.id == mandate.customerId }
    assertFalse(mandate.createdAt.before(customer.createdAt), "$start ${mandate.id}")
    val contract = mandates.contracts.singleOrNull { it.id == mandate.contractId }
    assertEquals(contractStatuses[mandate.status], contract?.status, "$start ${mandate.id}")
    contract?.let { assertEquals(mandate.status == MandateStatus.CANCELLED, it.renewalEnded, "$start ${it.id}") }
}
val renewed = mandates.contracts.single { it.id == DemoMandates.RENEWED_CONTRACT }
val renewal = renewed.renewalHistory.single()
assertTrue(renewal.renewedAt.after(renewed.signedAt) && renewal.renewedAt.before(Date.from(world.startedAt)), start)
assertEquals(renewed.validUntil, renewal.validUntil, start)
assertTrue(renewed.validUntil!!.after(Date.from(world.startedAt)), start)
```

- [ ] **Step 2: Run them to see them fail**

Run: `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='DemoMandatesTest,ContractEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: compilation fails on the unknown constants.

- [ ] **Step 3: Extend the builders and add the data** in `demo/world/DemoMandates.kt`

  - `rentalSearch(…, contractId: String?, …, approvedDaysAgo: Long?, createdDaysAgo: Long = approvedDaysAgo!! + SEARCH_APPROVAL_DAYS, status: MandateStatus = MandateStatus.APPROVED)`.
    With no approval, `approvedAt` is null and `modifiedAt` is the day after the creation. The cancelled one is
    `rentalSearch(…).copy(cancellationCode = …, closedAt = …, modifiedAt = …)`.
  - `contract(…, durationMonths: Int = DURATION_MONTHS, autoRenewal: Boolean = false, renewals: Int = 0)`. The end dates are
    the signature plus the duration, `renewals + 1` times, each from the previous one in `TIME_ZONE`. `validUntil` is the
    last; `renewalHistory` pairs each with the next: `ContractRenewal(renewedAt = previous, validUntil = next)`.
    `ctr-3011` is `contract(…).copy(status = ContractStatus.CANCELLED, renewalEnded = true)`.
  - Replace `purchaseContract()` with
    `pendingContract(id: String, sequence: Long, type: ContractType, customerId: Long, commissionRate: Double, requestedAt: Date, contentUrl: String? = null, autoRenewal: Boolean = false): Contract`
    and call it for `ctr-3005` with its present values (`PURCHASE_SEQUENCE`, `SALE_SEARCH`, `SALE_COMMISSION_RATE`,
    `world.daysAgo(1)`, `CONTRACT_CONTENT_URL`), so that `ctr-3005` is unchanged, and for `ctr-3009` with no content URL.
  - Class KDoc: one line per new search saying which state it shows; `CANCELLED_SEARCH`'s says that its contract was signed, then
    cancelled with the mandate. The KDoc of `VISITING_APPROVED_DAYS_AGO` says that only one of
    the two searches is ever folded: that is no longer true, so state the present order instead (AC7).

- [ ] **Step 4: Update the five tests that pin the old lists**

| Test | Becomes |
|---|---|
| `DemoMandatesTest` *AC8 - the busy agent's dates are relative to the start* | filters on `status == ContractStatus.SIGNED`, not on the purchase contract's id |
| `DemoMandatesTest` *AC8 - each approved mandate has a signed contract and an accepted assignment* | the list ends with `RENEWABLE_SEARCH`, `RENEWED_SEARCH`; the duration is 1 for `RENEWED_SEARCH`, 6 for the others |
| `MandateEndpointsTest` *AC1 - Mes mandats holds the busy agent's mandates* | ids `3008, 3009, 3005, 3010, 3003, 3002, 3004, 3012, 3006, 3007`, with their statuses; `contractId` is null for `3008` and `ctr-<id>` for the others; the ended search answers `3011` alone; the comment on the newest mandate goes |
| `MandateEndpointsTest` *AC7 - the other agent's mandates are nobody's to read* | the same ten ids, as a set |
| `ContractEndpointsTest` *AC8 - the search is the caller's party's* | `ctr-3005, ctr-3011, ctr-3010, ctr-3003` |

*AC4 - the two new searches are signed and older than the busy agent's other mandates* stays green unchanged: `3012` is one day
younger than `3006`.

- [ ] **Step 5: Run the module's tests**

Run: `mvn -Pfast -pl modules/ndopify-demo -am test`
Expected: PASS.

- [ ] **Step 6: Commit** — `feat(demo): add the busy agent's auto-renewal contracts`

### Task 2: The contract send

**Files:**
- Modify: `demo/endpoint/MandateEndpoints.kt`
- Test: `endpoint/MandateEndpointsTest.kt`

**Interfaces:**
- Consumes: Task 1's ids; `MandateAccess.ownMandate(id)`.
- Produces: `@PostMapping("/{id}/request-approval") fun requestApproval(@PathVariable id: Long, @RequestBody(required = false) request: RequestMandateApprovalRequest?)`, an empty `200`.

- [ ] **Step 1: Write the failing tests**

  - `AC1 - sending a contract answers success and changes nothing`: for `3008`, `3009` and `3005`, with
    `RequestMandateApprovalRequest(durationMonths = 6, commissionRate = 8.33, autoRenewal = true)`: `200`, and
    `GET /v1/mandates/{id}` answers the same body before and after. `3008` with no body: `200`.
  - `AC6 - a send the server refuses is refused`:

| Mandate | Caller | Request | Answer |
|---|---|---|---|
| `3008` | no token | none | `401 AUTH_UNAUTHORIZED` |
| `3008` | busy agent | `commissionRate` 0.5, 20.5 or 8.333 | `400 HTTP_INVALID_PARAMETER` |
| `3008` | busy agent | `durationMonths` 0 or 37 | `400 HTTP_INVALID_PARAMETER` |
| `9` | busy agent | none | `404 MANDATE_NOT_FOUND` |
| `3008` | new agent | none | `403 MANDATE_ACCESS_DENIED` |
| `3010` | busy agent | none | `409 MANDATE_CANNOT_BE_APPROVED` |

- [ ] **Step 2: Run them to see them fail**

Run: `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest=MandateEndpointsTest -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL, the route answers `501`.

- [ ] **Step 3: Implement the route**, with `MandateContractService.requestApproval`'s checks in its order: the commission
  (1..20, two decimals at most, compared as `BigDecimal.valueOf(rate)` like `CommissionRates.of`), the duration (1..36), then
  `ownMandate`, then the status (`ASSIGNED` or `PENDING_APPROVAL`). Class KDoc: what it checks, that nothing is kept, and that
  the visit fee is accepted unchecked because no page sends one (#886).

- [ ] **Step 4: Run them**, same command. Expected: PASS.

- [ ] **Step 5: Commit** — `feat(demo): answer the contract send`

### Task 3: The renewal stop

**Files:**
- Modify: `demo/endpoint/ContractAccess.kt`, `demo/endpoint/ContractEndpoints.kt`
- Test: `endpoint/ContractEndpointsTest.kt`, `endpoint/ContractAccessTest.kt`

**Interfaces:**
- Consumes: Task 1's contracts.
- Produces: `ContractAccess.stopRenewal(id: String): Contract` and
  `@PostMapping("/{id}/stop-renewal") fun stopRenewal(@PathVariable id: String)`, an empty `200`.

- [ ] **Step 1: Write the failing tests**

  - `AC5 - the agent and the customer stop a renewal and nothing changes`: `ctr-3010` as the busy agent, then as the contract
    party: `200`, and `GET /v1/contracts/ctr-3010` still has `autoRenewal` true.
  - `AC6 - a stop the server refuses is refused`:

| Contract | Caller | Answer |
|---|---|---|
| `ctr-3010` | no token | `401 AUTH_UNAUTHORIZED` |
| `ctr-9` | busy agent | `404 CONTRACT_NOT_FOUND` |
| `ctr-3010` | new agent | `403 CONTRACT_ACCESS_DENIED` |
| `ctr-3012` | contract party | `403 CONTRACT_ACCESS_DENIED` |
| `ctr-3003` (off), `ctr-3005` (not signed), `ctr-3011` (cancelled with its mandate) | busy agent, then contract party | `409 CONTRACT_NOT_RENEWABLE` |
| `ctr-3009` (not signed, on) | busy agent | `409 CONTRACT_NOT_RENEWABLE` |

  - In `ContractAccessTest`, the refusals no contract of the world reaches:
    - `AC6 - a stop once the end date is reached is refused` (`ctr-3010`, the clock at its `validUntil`): `409`;
    - `AC6 - a stop from another application is refused`: `403`;
    - `AC6 - a stop of a signed contract whose mandate ended is refused`: `409`. On the server it is a closed mandate's
      contract, which stays `SIGNED`; `ctr-3011` is refused on its status first, so it does not prove this check. Use
      `ctr-3010` copied with `renewalEnded = true`, as the only contract of a mocked `DemoMandates`:

```kotlin
val ended = mandates.contracts.single { it.id == DemoMandates.RENEWABLE_CONTRACT }.copy(renewalEnded = true)
val closedWorld = mock<DemoMandates>()
doReturn(listOf(ended)).whenever(closedWorld).contracts
doReturn(mandates.mandates).whenever(closedWorld).mandates
```

- [ ] **Step 2: Run them to see them fail**

Run: `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='ContractEndpointsTest,ContractAccessTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: compilation fails on `ContractAccess.stopRenewal`; the route itself answers `501`.

- [ ] **Step 3: Implement `stopRenewal`** in the server's order: `find`, then who may stop it
  (`ContractAccessService.ensureCanStopRenewal`), then whether it can be (`ContractService.stopRenewal`).

  - From `E_SIGNATURE`: a contract party of the principal's `partyId` with `signatureRequired`.
  - From `PARTNER_CENTRAL`: the persona's agent is the agent of the mandate whose `contractId` is this contract. Being the
    contract's `AGENT` party is not the check.
  - Any other application: `403 CONTRACT_ACCESS_DENIED`.
  - `409 CONTRACT_NOT_RENEWABLE` unless the contract is `SIGNED`, has `autoRenewal` on, is not `renewalEnded`, and its
    `validUntil` is after `clock.instant()`.

  Add the stop to both classes' KDoc.

- [ ] **Step 4: Run them**, same command. Expected: PASS.

- [ ] **Step 5: Commit** — `feat(demo): answer the renewal stop`

### Task 4: The e-mail code sign-in, and the docs

**Files:**
- Modify: `demo/endpoint/AuthEndpoints.kt`, `demo/security/DemoAuthenticationFilter.kt`, `demo/world/Personas.kt` (KDoc),
  `README.md`, `AGENTS.md`
- Test: `endpoint/AuthEndpointsTest.kt`

**Interfaces:**
- Consumes: `Personas.contractParty`, `DemoTokenService.issue(persona)`.
- Produces: `AuthEndpoints.SIGN_IN_CODE = "123456"`;
  `@PostMapping("/v1/otp") fun createOtp(@RequestBody request: CreateOtpRequest)`, an empty `200`;
  `@PostMapping("/v1/auth") fun authenticate(@RequestBody request: AuthenticateRequest): AuthenticateResponse`.

- [ ] **Step 1: Write the failing tests** (`AuthType` is `com.wutsi.ndopify.refdata.dto.AuthType`)

  - `AC4 - the fixed code signs the contract party in to the e-signature portal`, with no token: `POST /v1/otp` answers `200` for
    `marc.locataire@demo.invalid` and for ` Marc.Locataire@DEMO.invalid `. `POST /v1/auth` with that address,
    `ApplicationCode.E_SIGNATURE`, `AuthType.OTP` and `123456` answers a token whose principal is user `2003` of `E_SIGNATURE`.
    With it, `GET /v1/contracts?contract-party-id=ctr-3010-mandator` finds `ctr-3010`.
  - `AC4 - another address, code or application is refused`:

| Call | Answer |
|---|---|
| `/v1/otp`, `brigitte.occupee@demo.invalid` or `inconnu@demo.invalid` | `404 USER_NOT_FOUND` |
| `/v1/auth`, the code `000000` | `409 AUTH_INVALID_CREDENTIALS` |
| `/v1/auth`, `brigitte.occupee@demo.invalid` with `123456` | `409 AUTH_INVALID_CREDENTIALS` |
| `/v1/auth`, Marc's address and code for `PARTNER_CENTRAL` | `409 AUTH_ACCESS_DENIED` |
| `/v1/auth`, `AuthType.PASSWORD` | `400 AUTH_TYPE_NOT_SUPPORTED` |
| `/v1/auth`, no `secret` | `400 AUTH_MISSING_SECRET` |

  The page shows each refusal a user can meet: "Aucun contrat pour cette adresse. Utilisez celle qui a reçu ce lien." for the
  `404`, "Code incorrect. Vérifiez les 6 chiffres reçus par e-mail." for the wrong code.

- [ ] **Step 2: Run them to see them fail**

Run: `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest=AuthEndpointsTest -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL, both routes answer `401`.

- [ ] **Step 3: Implement both routes** and add them to `DemoAuthenticationFilter.PUBLIC_POST_PATHS`. The checks run in the order type, missing secret,
  address and code, application. Compare the address trimmed and ignoring case. Neither route keeps anything: the code works
  without a request first, never expires and never locks. Class KDoc says so, and that this is a fixed code for one persona on
  one portal, an exception to PRD-005 (§5, §9 #10) approved in #911. The filter's KDoc names the two routes.

- [ ] **Step 4: Update the docs**

  - `README.md`, persona table: the busy agent has a mandate to send, two mandates awaiting their client's signature, seven signed
    ones (one with auto-renewal on, one already renewed) and a cancelled one.
  - `README.md`, the paragraph on Sophie and Alain: "Alain's search is behind *Voir l'autre mandat*" becomes: both searches are behind
    *Voir les 5 autres mandats*.
  - `README.md`, a new paragraph after it, *Contract auto-renewal*: which mandate shows which state (`3008` to send, `3009`
    reopens ticked, `3010` on, `3003` off, which is also what a stopped contract looks like, `3011` cancelled, its contract
    cancelled with it so that it will not renew, `3012` renewed once), and that a send or a stop shows its message and changes
    nothing.
  - `README.md`, *Run the e-signature portal*: the links `/contracts/ctr-3010-mandator`, `/contracts/ctr-3003-mandator` and
    `/contracts/ctr-3011-mandator`; signed out, the portal asks for `marc.locataire@demo.invalid`, then the code `123456`; no
    e-mail is sent, and no other address or portal accepts the code. The intro's "without an e-mail code" still holds for the
    sign-in links. Keep the badge lines.
  - `AGENTS.md`, *Routes*, one bullet: the e-mail code sign-in takes one fixed code, for the contract party on the e-signature
    portal only, an exception to PRD-005 §9 #10 approved in #911; never widen it to another persona or portal. The file stays
    under its 6,000 B.
  - `README.md`, the `contract-party` account, and the `Personas` KDoc of `CONTRACT_PARTY`: a mandate contract to sign, two signed
    ones, one cancelled with its mandate after its signature, and an offer to answer.

- [ ] **Step 5: Verify the module**

Run: `mvn -pl modules/ndopify-demo -am verify`
Expected: BUILD SUCCESS, with `ServerRouteParityTest` green: the four routes are already in the server's `routes.txt`.

- [ ] **Step 6: Commit** — `feat(demo): sign the contract party in with a fixed code`

## QA

The demo is never deployed: run these on a local checkout, on the story's branch before the merge or on `main` after it, with
`modules/ndopify-demo/demo.sh all`. Nothing is saved, so the scripts can run in any order and again.

```yaml
- ac: AC1
  type: manual
  title: The send page reopens on each contract's saved option, and a send succeeds
  as: busy-agent
  start: "partner-central: /mandates/3008/contract"
  steps:
    - Read the duration, the box "Renouvellement automatique" and "Ce que le client signera"
    - Tick "Renouvellement automatique" and read the clause again
    - Click "Envoyer au client"
    - Open /mandates/3009/contract, then /mandates/3005/contract
  expect:
    - Mandate 3008's page shows "6 mois" and the box unticked, with no "Il est renouvelé tacitement" sentence
    - Once ticked, the clause carries the "Il est renouvelé tacitement" sentence
    - The send returns to the mandate page with "Mandat envoyé à sophie.locataire@demo.invalid pour signature."
    - Mandate 3009's page opens with the box ticked and the renewal sentence; mandate 3005's with the box unticked and no such sentence
  note: The mock keeps nothing, so mandate 3008 stays "Assigné" after the send.
- ac: AC2
  type: manual
  title: The mandate page shows each renewal state and the history
  as: busy-agent
  start: "partner-central: /mandates/3010"
  steps:
    - Read "Termes du contrat"
    - Open /mandates/3003, /mandates/3011 and /mandates/3012 and read the same section
  expect:
    - Mandate 3010 shows "Renouvellement automatique" as "Activé" and "Valable jusqu'au" with a date about six months ahead
    - Mandate 3003 shows "Désactivé" and no "Historique des renouvellements"
    - 'Mandate 3011 is "Annulé" and shows "Désactivé" and "Le mandat est terminé : le contrat ne sera pas renouvelé."'
    - Mandate 3012 shows "Activé" and one "Historique des renouvellements" line, "Renouvelé le … jusqu'au …", whose second date is its "Valable jusqu'au"
- ac: AC3
  type: manual
  title: The customer sees the same states on the contract page, and no other contract
  as: contract-party
  start: "esignature: /contracts/ctr-3010-mandator"
  steps:
    - Read the page
    - Open /contracts/ctr-3003-mandator and /contracts/ctr-3011-mandator
    - Open /contracts/ctr-3002-mandator and /contracts/ctr-3005-mandator
  expect:
    - The first contract shows "Activé" and its end date
    - 'The second shows "Désactivé"; the third "Désactivé" and "Le mandat est terminé : le contrat ne sera pas renouvelé."'
    - The last two show "Contrat non disponible" and nothing of a contract
- ac: AC4
  type: manual
  title: A signed-out customer opens the contract with the demo's code
  as: visitor
  start: "esignature: /contracts/ctr-3010-mandator"
  steps:
    - Enter "inconnu@demo.invalid" and click "Recevoir mon code"
    - Enter "marc.locataire@demo.invalid" and click "Recevoir mon code"
    - Enter "000000" and click "Suivant"
    - Enter "123456" and click "Suivant"
  expect:
    - The first page asks for the e-mail address and shows nothing of the contract
    - The unknown address shows "Aucun contrat pour cette adresse. Utilisez celle qui a reçu ce lien."
    - The wrong code shows "Code incorrect. Vérifiez les 6 chiffres reçus par e-mail."
    - The right code opens the contract page, with "Renouvellement automatique" as "Activé"
- ac: AC5
  type: manual
  title: The agent stops a renewal and sees the success message
  as: busy-agent
  start: "partner-central: /mandates/3010"
  steps:
    - Click "Arrêter le renouvellement", then "Annuler"
    - Click "Arrêter le renouvellement" again, and confirm
    - Open /mandates/3003
  expect:
    - The confirmation names the contract's end date and says the decision cannot be undone
    - '"Annuler" goes back to the terms, still "Activé"'
    - 'Confirming shows "Le renouvellement automatique est arrêté."'
    - 'Mandate 3003, the final state, shows "Désactivé" and no "Arrêter le renouvellement"'
  note: The mock keeps nothing, so mandate 3010 still reads "Activé" after the stop. As contract-party, the same steps on /contracts/ctr-3010-mandator and /contracts/ctr-3003-mandator give the same results.
- ac: AC6
  type: covered
  title: A send or a stop the server refuses is refused with the server's code
  note: The mock's own copy of the server's checks, proven by the AC6 endpoint tests; no page offers these actions.
- ac: AC7
  type: manual
  title: Mes mandats shows the new mandates and keeps every existing one reachable
  as: busy-agent
  start: "partner-central: /"
  steps:
    - Read the cards of "Mes mandats"
    - Click "Voir les 5 autres mandats"
    - Read "Terminés"
  expect:
    - The five cards are, in order, Sophie's search "Assigné", Claire's search and Marc's purchase "En approbation", then two rental searches of Marc "Actif", at 220K and 250K FCFA
    - The five folded cards are Claire's sale, Nadine's rental, a search of Alain at 230K FCFA, then Sophie's and Alain's searches with their visits
    - '"Terminés" shows Marc''s search, "Annulé"'
  note: That the existing data is unchanged, at any start date, is proven by the AC7 world test and the existing tests.
```
