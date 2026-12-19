# demo: the e-signature portal as a contract party — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#771](https://github.com/wutsi/ndopify-mono/issues/771) · **Epic:** #766 ·
**PRD:** [PRD-005 — Demo backend](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/005-demo-backend/README.md) · **UI:** no

**Goal:** Let the owner sign in to the e-signature portal (`8083`) as `contract-party`, the busy agent's tenant customer
Marc Locataire (démo) (`2003`), with no e-mail code. The portal, unchanged, then shows a mandate contract to sign
(`ctr-3005`), an already signed one (`ctr-3003`) and an offer to answer (`9002`). Signing and answering succeed and
change nothing.

**Architecture:** `Persona` grows from "an agent" to "an account of one application". It keeps its user and party, and
its agent and KYC case become optional. It also names the token's `application`: `PARTNER_CENTRAL` for the three
agents, `E_SIGNATURE` for the new `contract-party`. `DemoTokenService` signs that application. `/demo/sign-in` sets the
cookie of the persona's application (`__npc_access_token` or `__nes_access_token`) and redirects to its portal. The
world adds, as `val`s, mandate `3005` and its assignment and contract (in `DemoMandates`), listing `5106` and its
mandate `3106` and match `6007` (in `DemoListings`), and offer `9002` with its link (in #770's `DemoVisitsAndOffers`).
New controllers mirror the server's contract search and sign and the offer link read, sign and refuse. Their checks
copy `ContractAccessService`, `ContractService.sign`, `OfferAccessService.ensureIsBuyer` and
`OfferAnswerService.findByLink`. `demo.sh` takes `esignature`.

**Tech Stack:** Kotlin, Spring Boot web MVC (already in the module), `ndopify-dto`, auth0 `java-jwt` (already in the
module), JUnit 5 + `kotlin.test`, `TestRestTemplate` through `DemoTest`, bash for `demo.sh`.

**Spec:** the story body of #771 (acceptance criteria `AC1`–`AC9`, the owner's answers Q1–Q6, assumptions) and PRD-005
§5–§9. The module rules are in
[`modules/ndopify-demo/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-demo/AGENTS.md); the
portal's behaviour is in
[`modules/ndopify-esignature/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/AGENTS.md).
The base is #770's plan, [770-demo-the-busy-agent-s-visits-and-offers.md](770-demo-the-busy-agent-s-visits-and-offers.md),
and its merged code (`DemoVisitsAndOffers`, `OfferEndpoints`, `VisitOfferAccess`). **Start only once #770 is merged.**

## Global Constraints

- `demo` only. Do not change `ndopify-dto`, `ndopify-server` (its `routes.txt` included), a web app or
  `docs/prototype/` (`YAGNI-1`, `API-3`). Payloads and parameters are the real DTO classes: `Contract`,
  `ContractSummary`, `SearchContractRequest`, `SearchContractResponse`, `SignContractRequest`, `Offer`,
  `GetOfferResponse`, `SignOfferRequest`, `RefuseOfferRequest`. Never redeclare a wire type (`DRY-4`).
- **Add, never change.** Every entity of #767–#770 keeps its id, fields and dates. Their tests pass unchanged, except
  the assertions that pinned a count this story grows: the busy agent's mandate list, `3003`'s matches (6 → 7 with
  `6007`; five cards → six), its stats (`interested` +1, `offers` 1 → 2), the home's sent offers, and the other agent's
  listings (`OTHER_LISTINGS` +`5106`, `OTHER_MANDATES` +`3106`). Change those assertions, never the world (`DRY-1`).
- **The persona's party is customer `2003`'s.** `DemoMandates.customers` builds `2003` from the same `Party` value as
  the `contract-party` persona: one source, so they can never differ. Its fields stay exactly #768's: "Marc", "Locataire
  (démo)", `marc.locataire@demo.invalid`, created 10 days before the start. The persona's user is `User(id = 2003,
  email = that e-mail, party = that party)`. It has no agent and no KYC case.
- **Fixed values, each in one constant** (`DRY-1`):
  - mandate `3005`: customer `2003`, agent `1003`, `PENDING_APPROVAL`, `SEARCH`, `SALE`, `RESIDENTIAL`, `APARTMENT`,
    Douala/Akwa, 3 rooms, `price` `Money(60_000_000, "XAF", NONE)`, `contractId` `ctr-3005`, `visitFee`
    `Money(0, "XAF")`, a French `comments`, created 3 days before the start and modified 1 day before it. No
    `approvedAt`, no matches.
  - assignment `4005`: `ACCEPTED` on `3005`, offered 3 days before the start (`accepted(...)`, as #768's).
  - contract `ctr-3005`: `SALE_SEARCH`, `PENDING_SIGNATURE`, number `MNDT-<year of the request>-000005`,
    `durationMonths` 6, `commissionRate` 5.0, `visitFee` `Money(0, "XAF")`, `signatureRequestedAt` 1 day before the
    start, `signatureDeadline` 6 days after it, `contentUrl` `http://127.0.0.1:8090/demo/contracts/ctr-3005.html`, no
    `validFrom`, `validUntil` or `signedAt`. Parties `ctr-3005-mandator` (`MANDATOR`, party `2003`, legal name "Marc
    Locataire (démo)", `signatureRequired` true, unsigned) and `ctr-3005-agent` (`AGENT`, party `1003`,
    `signatureRequired` **false**, unsigned), as `MandateContractService` builds them.
  - the content: a committed file, `src/main/resources/static/demo/contracts/ctr-3005.html`. It is a short, synthetic,
    French "Mandat de recherche (achat)" between Marc Locataire (démo) and Brigitte Occupée (démo), with no script.
    It states the mandate's terms (purchase search in Akwa, budget, 6 months, 5 % commission). Its hash is the SHA-256
    of the file's bytes, computed once at start and held in the world, never a literal.
  - mandate `3106`: the other agent's approved rental listing mandate in Bonanjo, built by #769's `otherMandate`.
  - listing `5106`: the other agent's, on `3106`, `PUBLISHED`, `RENTAL`, a fully furnished 2-room apartment in
    Bonanjo, rent `Money(230_000, "XAF", MONTHLY)`, a French title and description, verified photos from the committed
    `IMAGE_FILES` (no new picture).
  - match `6007`: `3003` × `5106`, `ACCEPTED`, created 6 days before the start and accepted 4 days before it, a score
    inside #769's range.
  - offer `9002`: mandate `3003`, match `6007`, listing `5106`, `AWAITING_BUYER`, `RENTAL`, `price` = `5106`'s rent
    (read from `DemoListings`), `leaseTerm` 12, `advanceRent` 3, `securityDeposit` 2, `earnestMoney` null, a short
    French `comment`, no documents, `customerName` "Marc Locataire (démo)", `sellerName` a synthetic "(démo)" name on
    the offer only, `sellerAgentId` 1004, `buyerAgentId` 1003, `number` `OFF-<start year>-000002`, `createdAt` 2 days
    before the start, `sentAt` and `modifiedAt` 1 day before it, `deadline` = `sentAt` + 7 days (the server's
    `ndopify.offer.buyer.ttl-days`), version 2, no signature. Link id `00000000-0000-4000-8000-000000009002`. Content
    hash: the SHA-256 hex of a fixed string of its terms, computed at start.
- **Dates through `DemoWorld`** (`daysAgo`, `hoursFromNow`, or a `daysFromNow(n)` added beside them), never a fixed
  date. The number's year is the year of the date it is built from, in the tenant's time zone (`DemoTenant`).
- **Synthetic data** (`PRIV-2`): "(démo)" names, `@demo.invalid` e-mails, French text. The contract HTML names no real
  person, address or identity number.
- **Tokens** (`TRUST-1`, `TRUST-3`, `TRUST-5`). One key per start, held in memory, as today. The token's `application`
  claim is the persona's, so the portal's `JwtDecoder` (which accepts only `ApplicationCode.E_SIGNATURE`) accepts the
  `contract-party` token and Partner Central's refuses it, and the other way round. `DemoPrincipal` gains
  `application: String`. `/v1/auth/refresh` re-issues the persona's own application. The token is never logged.
- **Sign-in** (`AUTH-1`). `GET /demo/sign-in?persona=contract-party` sets `__nes_access_token` (the portal's
  `WebCoreConfiguration.ACCESS_TOKEN_COOKIE`) with the same attributes as today's cookie (`Path=/`, `HttpOnly`,
  `SameSite=Lax`, not `Secure`, `Max-Age` = the token's TTL). It redirects `302` to
  `${DemoTenant.E_SIGNATURE_PORTAL_URL}/sign/ctr-3005-mandator`. The agent personas keep `__npc_access_token` and
  Partner Central's home. The cookie name and landing URL are properties of the application, not one `if` per persona.
- **Access mirrors the server** (`AUTH-2`, `AUTH-3`, `AUTH-6`). No persona is an admin, so no admin bypass is copied:
  - `GET /v1/contracts` binds `SearchContractRequest`. A `party-id` other than the caller's party → `403
    CONTRACT_ACCESS_DENIED`. The search is then restricted to contracts the caller's party is a party of, and filters
    on `id`, `status` and `contract-party-id`. Newest first, then `offset`/`limit`. Answers `ContractSummary`s.
  - `GET /v1/contracts/{id}`: `404 CONTRACT_NOT_FOUND`, then a party only (`403 CONTRACT_ACCESS_DENIED`). Generalize
    `MandateAccess.readContract` to the persona's party (it reads `agent.party` today).
  - `POST /v1/contracts/{id}/sign` (binds `SignContractRequest`): an empty `contentHash` → `400
    HTTP_INVALID_PARAMETER`; `404 CONTRACT_NOT_FOUND`. Then `ensureCanSign`: a token whose application is not
    `e-signature` → `403 CONTRACT_ACCESS_DENIED`, and a party of the contract that is not the caller's → `403
    CONTRACT_ACCESS_DENIED`. Then, in `ContractService.sign`'s order: not `PENDING_SIGNATURE` → `409
    CONTRACT_NOT_PENDING`, party unknown → `404 CONTRACT_PARTY_NOT_FOUND`, not required → `409
    CONTRACT_PARTY_SIGNATURE_NOT_REQUIRED`, already signed → `409 CONTRACT_PARTY_ALREADY_SIGNED`, hash ≠ the content's
    (trimmed, case-insensitive) → `409 CONTRACT_CONTENT_MISMATCH`. Otherwise an empty `200`. Nothing changes. These
    checks read the world's fixed state, unlike the 409s #770 skipped, so they are copied.
  - `GET /v1/offers/links/{linkId}`: unknown link, or a DRAFT → `404 OFFER_NOT_FOUND`. Then `ensureIsParty`: a token
    whose application is not `e-signature`, or whose party is not the search mandate's customer, → `403
    OFFER_ACCESS_DENIED`. No owner is a persona (Q4), so the owner branch is not copied. The answer is the offer with
    `callerRole` `BUYER` and its `contentHash`. It carries no `sellerName`, `sellerAgentId`, `buyerAgentId` or
    `documentIds`, and only the buyer's signatures (none).
  - `POST /v1/offers/links/{linkId}/sign` (`SignOfferRequest`) and `/refuse` (`RefuseOfferRequest`): an empty
    `contentHash` → `400 HTTP_INVALID_PARAMETER`; `404 OFFER_NOT_FOUND`; `ensureIsBuyer` → `403 OFFER_ACCESS_DENIED`;
    not `AWAITING_BUYER` → `409 OFFER_NOT_AWAITING_BUYER`; hash ≠ the offer's → `409 OFFER_CONTENT_MISMATCH`.
    Otherwise an empty `200`. Nothing changes.
  - **The agent routes refuse a non-agent persona.** `CurrentPersona` gets `fun agent(): Agent`, which throws `403
    HTTP_ACCESS_DENIED` for a persona with no agent. Every existing `current.get().agent` call site uses it, so the
    `contract-party` token gets a `403` on Partner Central routes, never a `500`.
  - `GET /v1/listings/{id}` and `/images`, for a persona with no agent: a PUBLISHED listing is readable, without its
    exact location, as for any non-agent caller (`ListingAccess.isAgent` is false with no agent).
  - Still `501`: `POST /v1/offers/links/{linkId}/approve` and `/refuse-owner` (Q4), `GET /v1/contracts/{id}/signatures/
    {hash}` and `/v1/offers/{id}/signatures/{hash}` (Q5), `POST /v1/otp` and `POST /v1/auth` (the code sign-in is
    never demoed), and in Partner Central every action on `3005` and on the sent offer `9002` (`/withdraw`, as #770).
  - The public lists of `DemoAuthenticationFilter` gain only `GET /demo/contracts/ctr-3005.html`, by its committed
    file name, as the photos are. The portal downloads the content without a token, through its plain
    `contentRestClient`. No `/v1/` route joins the lists.
- **Partner Central's computed views follow the world.** `GET /v1/mandates` (the busy agent's list) includes `3005`;
  its page reads (mandate, contract, customer `2003`, assignment, stats, documents) answer. `3003`'s match reads
  include `6007`; its stats count it (`interested` 2, `offers` 2, `upcomingVisits` 1). `GET /v1/offers?mandate-id=3003`
  lists `9002` and `9001`, newest first. `/v1/offers/home` sends `9002` and `9001` (`AWAITING_BUYER` is in
  `OfferStatuses.HOME_SENT`). `GET /v1/offers/9002` is the agent-side read (no `contentHash`, no `callerRole`). Compute
  each from the world, never as literals.
- Every route the mock serves under `/v1/` is a server route (`ServerRouteParityTest`). Every one this plan adds is in
  `modules/ndopify-server/src/test/resources/openapi/routes.txt` today.
- Tests use `kotlin.test`, extend `DemoTest`, mirror the main package and are named after the behaviour. Each
  criterion's test name starts with its label (`AC5 - …`) (`TDD-2`, `TDD-8`). Every new route has its test without a
  token and with the wrong persona (`AUTH-7`).
- `SOC-1`: one controller per server resource. Contract routes go in `ContractEndpoints`; the link routes in an
  `OfferLinkEndpoints` beside #770's `OfferEndpoints`. The checks go in `ContractAccess` (beside `MandateAccess`) and in
  `VisitOfferAccess` (`readLink`, `answerLink`). World data stays in `world/`. KDoc on each new class says what it
  serves and its non-obvious rule (why the agent party need not sign, why the link read has no seller). `README.md`
  (badges kept, targeted edit) gains the persona and `demo.sh esignature`. `AGENTS.md` gains one line under
  *Couplings*: the e-signature cookie mirrors `__nes_access_token` (`DOC-3`, `DOC-7`, `KISS-1`).

## Review Focus

- **The persona's party drifting from customer `2003`.** If the persona and the customer are built separately, a
  later edit to one breaks the buyer check (`OfferAccessService` compares the customer's party with the token's) in the
  mock only. Task 1 pins that `customers` `2003`'s `party` is the persona's `party` instance and equals #768's values.
- **An agent token signing.** `busy-agent` is a party of `ctr-3005` (its `AGENT` party). Its Partner Central token
  must get `403 CONTRACT_ACCESS_DENIED` on `POST /v1/contracts/ctr-3005/sign`, with either party id, because its
  application is not `e-signature`, before any 409. Pinned in Task 3.
- **A contract search trusting `contract-party-id`.** As `busy-agent` (Partner Central token), `GET
  /v1/contracts?contract-party-id=ctr-3005-mandator` may find `ctr-3005`, since the agent is a party, as on the server.
  But as `contract-party`, `contract-party-id=ctr-3004-mandator` (Nadine's contract) must find nothing:
  the restriction is on the caller's party, not on the id asked. Pinned in Task 3.
- **The link read leaking the other side.** `GET /v1/offers/links/<9002's link>` must carry an empty `sellerName`, a
  `sellerAgentId` and `buyerAgentId` of `-1` and no `documentIds`, though the world's offer holds them. Pinned in
  Task 4.
- **The content hash.** The portal signs with the SHA-256 of the bytes it downloaded. The mock must compare against
  the hash of the same served bytes, else every demo signature reads "Le contrat a été modifié". Task 3 downloads the
  served file in the test and signs with its hash; a different hash gets the 409.

---

### Task 1: The `contract-party` persona and its token

**Files:**
- Modify: `.../demo/world/Persona.kt` — `party: Party`, `agent: Agent?`, `kycCase: KycCase?`,
  `application: String` (an `ApplicationCode` constant)
- Modify: `.../demo/world/Personas.kt` — `CONTRACT_PARTY = "contract-party"`, `CONTRACT_PARTY_ID = 2003L`, and the
  persona, its `Party` built once
- Modify: `.../demo/world/DemoMandates.kt` — customer `2003` uses the persona's party
- Modify: `.../demo/security/DemoTokenService.kt`, `DemoPrincipal.kt` — the persona's application and party
- Modify: `.../demo/endpoint/SignInEndpoints.kt` — the cookie and landing per application
- Modify: `.../demo/endpoint/CurrentPersona.kt` — `fun agent(): Agent` (403 `HTTP_ACCESS_DENIED` without one); every
  `current.get().agent` call site (`AgentEndpoints`, `KycEndpoints`, `PartyEndpoints`, `MandateAccess`, and #770's)
  uses it; `ListingAccess.isAgent` is false for no agent
- Test: `PersonasTest`, `DemoTokenServiceTest`, `SignInEndpointsTest`, `AuthEndpointsTest`, `AgentEndpointsTest`

**Interfaces:**
- Produces: `Persona(key, user, party, agent: Agent?, kycCase: KycCase?, application: String)`;
  `Personas.CONTRACT_PARTY`, `Personas.CONTRACT_PARTY_ID`; `DemoPrincipal(userId, partyId, application)`;
  `CurrentPersona.agent(): Agent`; `SignInEndpoints.E_SIGNATURE_COOKIE = "__nes_access_token"`.

- [ ] **Step 1: Write the failing tests**
  - `PersonasTest` `"AC9 - the contract party is customer 2003's party, with no agent"`: `byKey("contract-party")` has
    user and party id `2003`, `agent == null`, `kycCase == null`, application `E_SIGNATURE`. `DemoMandates.customers`
    `2003`'s `party` is the same instance. Its fields are "Marc", "Locataire (démo)", `marc.locataire@demo.invalid`,
    created 10 days before the start. The three agents keep their #767 values, with application `PARTNER_CENTRAL`.
  - `DemoTokenServiceTest` `"a persona's token carries its application and party"`: the `contract-party` token decodes
    to `app == e-signature`, party `2003`, tenant `9999`; `verify` returns `DemoPrincipal(2003, 2003, E_SIGNATURE)`.
  - `SignInEndpointsTest` `"AC1 - the contract party's link sets the e-signature cookie"`: `GET
    /demo/sign-in?persona=contract-party` → `302` to `http://localhost:8083/sign/ctr-3005-mandator`, `Set-Cookie:
    __nes_access_token=…; Path=/; HttpOnly; SameSite=Lax`, no `Secure`, no `__npc_access_token`. `busy-agent`'s link is
    unchanged.
  - `AuthEndpointsTest` `"the refresh keeps the persona's application"`: refreshing a `contract-party` token gives an
    `e-signature` token.
  - `AgentEndpointsTest` `"AC8 - the contract party reads no agent route"`: with the `contract-party` token, `GET
    /v1/agents/me` → `403 HTTP_ACCESS_DENIED`, never `500`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='PersonasTest,DemoTokenServiceTest,SignInEndpointsTest,AuthEndpointsTest,AgentEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement. `DemoTest` gains a helper to sign in as `contract-party` if its sign-in helper reads the
  Partner Central cookie by name.
- [ ] **Step 4:** Run the same command, then the whole module's tests (`-Dtest='*Test'`) — PASS.
- [ ] **Step 5:** Commit: `feat(demo): sign in to the e-signature portal as the contract party`.

### Task 2: The contract to sign, the listing, the match and the sent offer in the world

**Files:**
- Modify: `.../demo/world/DemoWorld.kt` — `daysFromNow(n: Long): Date` if absent
- Modify: `.../demo/world/DemoMandates.kt` — `PURCHASE_SEARCH = 3005L`, `PURCHASE_ASSIGNMENT = 4005L`,
  `PURCHASE_CONTRACT = "ctr-3005"`, `CONTRACT_CONTENT_URL`, `contractContentHash: String`; the agent party's
  `signatureRequired` is a parameter of the contract builder (`ctr-3002`–`ctr-3004` keep theirs)
- Create: `modules/ndopify-demo/src/main/resources/static/demo/contracts/ctr-3005.html`
- Modify: `.../demo/world/DemoListings.kt` — `5106` in `OTHER_LISTINGS`, `3106` in `DemoMandates.OTHER_MANDATES`
  (Bonanjo), `SENT_OFFER_MATCH = 6007L`
- Modify: `.../demo/world/DemoVisitsAndOffers.kt` — `SENT_OFFER = 9002L`, `SENT_OFFER_LINK`, `fun byLink(linkId:
  String): Offer?`, `fun contentHash(offer: Offer): String`
- Test: `DemoMandatesTest`, `DemoListingsTest`, `DemoVisitsAndOffersTest`

**Interfaces:**
- Consumes: Task 1's `Personas.CONTRACT_PARTY_ID`; #770's `DemoVisitsAndOffers`.
- Produces: the constants above; `DemoMandates.contractContentHash` (SHA-256 hex of the classpath file
  `static/demo/contracts/ctr-3005.html`); `DemoVisitsAndOffers.byLink`.

- [ ] **Step 1: Write the failing tests**
  - `DemoMandatesTest` `"AC9 - the purchase search awaits Marc's signature"`: `3005` and `ctr-3005` hold the Global
    Constraints' values. The mandator party must sign and is unsigned. The agent party need not sign. The deadline is
    after the start and the request before it. The number matches `^MNDT-\d{4}-000005$`. `4005` is `ACCEPTED` on
    `3005`. `contractContentHash` equals the SHA-256 of the classpath file. The file has no `<script`, contains "Marc
    Locataire (démo)" and "Mandat de recherche".
  - `"AC9 - #768's contracts are unchanged"`: `ctr-3002`–`ctr-3004` are still `SIGNED`, with both parties signed, as
    before this story.
  - `DemoListingsTest` `"AC9 - the sent offer's listing and match"`: `5106` is `PUBLISHED`, `RENTAL`, Bonanjo, 2 rooms,
    230 000 XAF, the other agent's, on `3106`; its images are among `IMAGE_FILES`. `6007` is `ACCEPTED`, `3003` ×
    `5106`. `6001`–`6006` keep their #769 statuses and listings.
  - `DemoVisitsAndOffersTest` `"AC9 - the sent offer awaits the buyer"`: `9002` holds the Global Constraints' values.
    `deadline` is `sentAt` + 7 days and after the start. `byLink(SENT_OFFER_LINK)` is `9002`. `byLink` of `9001` (a
    draft has no link) and of an unknown id are null. `contentHash(9002)` is 64 hex characters, stable across two
    calls. `8001` and `9001` are unchanged.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='DemoMandatesTest,DemoListingsTest,DemoVisitsAndOffersTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement with the Global Constraints' values.
- [ ] **Step 4:** Run the same command, then the whole module's tests. Update only the count assertions the Global
  Constraints list — PASS.
- [ ] **Step 5:** Commit: `feat(demo): add Marc's contract to sign and his sent offer`.

### Task 3: The contract routes for the e-signature portal

**Files:**
- Create: `.../demo/endpoint/ContractAccess.kt`
- Modify: `.../demo/endpoint/ContractEndpoints.kt` — `GET /v1/contracts`, `POST /v1/contracts/{id}/sign`; `GET
  /{id}` through `ContractAccess`
- Modify: `.../demo/endpoint/MandateAccess.kt` — `readContract` moves to `ContractAccess`, without copying it
- Modify: `.../demo/security/DemoAuthenticationFilter.kt` — `GET /demo/contracts/ctr-3005.html` public
- Test: `.../demo/endpoint/ContractEndpointsTest.kt`

**Interfaces:**
- Consumes: Task 1's `CurrentPersona`, `DemoPrincipal.application`; Task 2's `DemoMandates.contracts`,
  `contractContentHash`.
- Produces: `class ContractAccess(current, request, world: DemoMandates)` with `fun read(id: String): Contract`, `fun
  restrict(request: SearchContractRequest): SearchContractRequest`, `fun ensureCanSign(contract: Contract,
  contractPartyId: String)`.

- [ ] **Step 1: Write the failing tests** (query strings copied from the portal's `NdContractClient`, the client method
  named in a comment)
  - `"AC2 - the contract party finds and reads the contract to sign"`: as `contract-party`, `GET
    /v1/contracts?contract-party-id=ctr-3005-mandator&limit=1&offset=0` → `[ctr-3005]`. `GET /v1/contracts/ctr-3005`
    → `PENDING_SIGNATURE` with its two parties. `GET /demo/contracts/ctr-3005.html` without a token → `200 text/html`.
  - `"AC3 - signing answers success and changes nothing"`: download the content and sign with its SHA-256 (as
    `ContractContentClient` hashes it) → `200`. `ctr-3005` is still `PENDING_SIGNATURE` and its mandator unsigned.
  - `"AC4 - the signed contract is found"`: `contract-party-id=ctr-3003-mandator` → `[ctr-3003]`, `SIGNED`.
  - `"AC8 - the search is the caller's party's"`: as `contract-party`, `party-id=1003` → `403 CONTRACT_ACCESS_DENIED`;
    `contract-party-id=ctr-3004-mandator` → empty; `GET /v1/contracts/ctr-3004` → `403 CONTRACT_ACCESS_DENIED`; `GET
    /v1/contracts/ctr-9` → `404 CONTRACT_NOT_FOUND`. As `new-agent`, `GET /v1/contracts` → empty.
  - `"AC8 - only the contract party signs, from the e-signature portal"`: as `busy-agent`, signing `ctr-3005` as
    `ctr-3005-mandator` or `ctr-3005-agent` → `403 CONTRACT_ACCESS_DENIED`. As `contract-party`: as
    `ctr-3005-agent` → `403 CONTRACT_ACCESS_DENIED`; as `ctr-9` → `404 CONTRACT_PARTY_NOT_FOUND`; `ctr-3003` as
    `ctr-3003-mandator` → `409 CONTRACT_NOT_PENDING`; a wrong hash → `409 CONTRACT_CONTENT_MISMATCH`; an empty hash →
    `400 HTTP_INVALID_PARAMETER`; `ctr-9` → `404 CONTRACT_NOT_FOUND`. Without a token → `401`. `GET
    /v1/contracts/ctr-3005/signatures/abc` → `401` without a token (Q5: not served).
  - `"AC8 - the agent's contract reads are unchanged"`: as `busy-agent`, `GET /v1/contracts/ctr-3003` → `200`
    (#768's case, now through `ContractAccess`).
  - `"AC8 - a party that need not sign"`: unit-test `ContractAccess`/the sign check with the agent party's role on an
    `e-signature` principal of party `1003` → `409 CONTRACT_PARTY_SIGNATURE_NOT_REQUIRED`. No persona can reach it
    over HTTP.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='ContractEndpointsTest,MandateEndpointsTest,MandatePageReadsTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): serve the contract party's contracts and signature`.

### Task 4: The offer link routes

**Files:**
- Modify: `.../demo/endpoint/VisitOfferAccess.kt` — `fun readLink(linkId: String): Offer`, `fun answerLink(linkId:
  String, contentHash: String)`
- Create: `.../demo/endpoint/OfferLinkEndpoints.kt` (`/v1/offers/links/{linkId}`, `GET`, `POST /sign`, `POST
  /refuse`)
- Test: `.../demo/endpoint/OfferLinkEndpointsTest.kt`, #770's `OfferEndpointsTest`

**Interfaces:**
- Consumes: Task 2's `DemoVisitsAndOffers.byLink`, `contentHash`; `DemoMandates.customers`; Task 1's principal.
- Produces: `GET` → `GetOfferResponse`; `POST /sign`, `/refuse` → empty `200`.

- [ ] **Step 1: Write the failing tests** (paths copied from the portal's `NdOfferClient`)
  - `"AC5 - the buyer reads the sent offer"`: as `contract-party`, `GET /v1/offers/links/<SENT_OFFER_LINK>` →
    `AWAITING_BUYER`, `callerRole` `BUYER`, `contentHash` = `contentHash(9002)`, 230 000 XAF, 12/3/2, its comment,
    `customerName` "Marc Locataire (démo)", a deadline after the start; `sellerName` empty, `sellerAgentId` and
    `buyerAgentId` `-1`, `documentIds` empty.
  - `"AC6 - signing and refusing answer success and change nothing"`: `POST …/sign` with `SignOfferRequest(contentHash
    = the read's hash, ipAddress = "127.0.0.1", userAgent = "test")` → `200`; `POST …/refuse` with a
    `RefuseOfferRequest` (with and without `comment`) → `200`. The read is still `AWAITING_BUYER` after both.
  - `"AC8 - only the buyer reads or answers the link"`: as `busy-agent`, read, sign and refuse → `403
    OFFER_ACCESS_DENIED`. An unknown link → `404 OFFER_NOT_FOUND`. A wrong hash → `409 OFFER_CONTENT_MISMATCH`. An
    empty hash → `400 HTTP_INVALID_PARAMETER`. Without a token → `401`. `POST …/approve` and `…/refuse-owner` → `501`
    (Q4).
  - `"AC8 - a link for another buyer is refused"`: unit-test `VisitOfferAccess.readLink` with an `e-signature`
    principal of party `2001` → `403 OFFER_ACCESS_DENIED`.
  - `OfferEndpointsTest` `"AC7 - the busy agent's offers include the sent one"`: `GET /v1/offers?mandate-id=3003` →
    `[9002, 9001]`; `/home?agent-id=1003` `sent` → both; `GET /v1/offers/9002` → the agent read, `contentHash` null,
    `callerRole` `UNKNOWN`; as `contract-party`, `GET /v1/offers/9002` → `403`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='OfferLinkEndpointsTest,OfferEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false` — FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): serve the contract party's offer link`.

### Task 5: Every read of the pages answers

**Files:**
- Create: `.../demo/endpoint/ESignaturePageReadsTest.kt`
- Modify: `.../demo/endpoint/MandatePageReadsTest.kt`, #770's `VisitOfferPageReadsTest` (and the Espace agent reads
  test)

- [ ] **Step 1: Write the tests.** Copy each query from its client and name the client and controller method in a
  comment.
  - `"AC7 - every read of the contract pages answers"`: as `contract-party`, `GET /v1/tenants`, then
    `SignController.findContract`'s two reads for `ctr-3005-mandator` and `ctr-3003-mandator`, and the content download
    → none `501`, none `401`.
  - `"AC7 - every read of the offer page answers"`: `OfferSignController.find`'s reads: the link read,
    `NdListingClient.get(5106)`, `NdLocationClient.search` of its neighbourhood and city → none `501`, and the listing
    has no `latitude`/`longitude`.
  - `"AC7 - Partner Central's pages showing the new entities answer"`: as `busy-agent`, the mandate list's reads (with
    `3005`), `MandateController`'s reads for `3005` (mandate, `ctr-3005`, customer `2003`, assignment, stats,
    documents) and for `3003` (matches with `6007`, `listingClient.searchByIds` with `5106`, offers), the Espace agent's
    reads and `OfferController.show`'s reads for `9002` → none `501`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='ESignaturePageReadsTest,MandatePageReadsTest,VisitOfferPageReadsTest' -Dsurefire.failIfNoSpecifiedTests=false`.
  Fix any `501` by serving the read in its controller, never by loosening the test.
- [ ] **Step 3:** Commit: `test(demo): replay the e-signature pages' reads`.

### Task 6: `demo.sh esignature`, the README, and a run in the browser

**Files:**
- Modify: `modules/ndopify-demo/demo.sh` — `demo.sh partner-central|esignature`
- Modify: `modules/ndopify-demo/README.md` (targeted edit, badge lines kept), `modules/ndopify-demo/AGENTS.md` (one
  *Couplings* line)

- [ ] **Step 1:** `demo.sh` takes `partner-central` or `esignature`; anything else prints the usage and exits `2`. For
  `esignature` it checks ports `8090` and `8083`, builds `ndopify-demo,ndopify-esignature`, starts the mock, then
  `modules/ndopify-esignature/target/ndopify-esignature.jar --ndopify.server.api.base-url=http://127.0.0.1:8090`. It
  waits for `http://localhost:8083/actuator/health` and reports ports in use, a failed build and a slow start with
  today's messages. It prints `E-signature portal: http://localhost:8083`, the `contract-party` sign-in link and
  `Offer: http://localhost:8083/offers/00000000-0000-4000-8000-000000009002`. The app's jar, port, health URL and
  personas are one table in the script, not a copy of the `partner-central` branch (`DRY-1`). `partner-central`
  prints its three agent personas as today, never `contract-party`.
- [ ] **Step 2:** README: the persona table gains `contract-party` ("The busy agent's tenant customer, Marc Locataire
  (démo), in the e-signature portal: a mandate contract to sign, a signed one and an offer to answer"). A
  `demo.sh esignature` paragraph describes the portal run. The `busy-agent` row adds "a mandate awaiting its client's
  signature and a sent offer".
- [ ] **Step 3:** Run `bash -n modules/ndopify-demo/demo.sh` and `mvn -pl modules/ndopify-demo -am verify`: ktlint,
  every test (`ServerRouteParityTest` and `DemoIsolationTest` included) and the coverage gate — PASS.
- [ ] **Step 4:** Run `modules/ndopify-demo/demo.sh esignature` and open the `contract-party` link. Sign `ctr-3005`,
  sign in again, open `/sign/ctr-3003-mandator`, then open the offer and sign it, then refuse it after signing in
  again. Then run `demo.sh partner-central` as `busy-agent` and open *Mes mandats*, `3005`, `3003` and `/offers/9002`.
  Neither terminal may show a `not-implemented` line. This is the developer's own check, not QA (PRD-005 §9 #12).
- [ ] **Step 5:** Commit: `feat(demo): start the e-signature portal on the demo`.

---

## QA

The demo is never deployed. These checks run on a local checkout: on the story's branch before the merge (PRD-005
§9 #12), or on `main` after it. Every script starts the demo itself, so a restart resets the world and no script
depends on another's run. A private browser window keeps the demo's cookies apart from your own.

```yaml
- ac: AC1
  type: manual
  title: demo.sh esignature starts the portal and signs the contract party in without a code
  as: the contract-party persona
  start: "web: a terminal at the repository root, nothing on ports 8090 and 8083"
  steps:
    - Run modules/ndopify-demo/demo.sh esignature
    - Open the printed contract-party sign-in link
  expect:
    - The script prints "E-signature portal: http://localhost:8083", a contract-party sign-in link and an offer link
    - The browser lands on http://localhost:8083/sign/ctr-3005-mandator
    - The page shows the contract to sign, for "Marc Locataire (démo)", with no e-mail or code step
    - The script's terminal shows no "not-implemented" line
  note: Run demo.sh esignature again while it runs: it must report that a port is in use.

- ac: AC2
  type: manual
  title: The contract to sign shows its type, sender, deadline, text and signer
  as: the contract-party persona
  start: "web: http://localhost:8083/sign/ctr-3005-mandator, signed in as contract-party through a fresh demo.sh esignature run"
  steps:
    - Read the page
  expect:
    - It reads "Mandat de recherche (achat)" with a number starting "MNDT-"
    - It names the sender "Brigitte Occupée (démo)"
    - It shows the signature deadline in the tenant's date format
    - It shows the contract's text in French
    - It names the signer "Marc Locataire (démo)" and shows the consent box
    - The script's terminal shows no "not-implemented" line

- ac: AC3
  type: manual
  title: Signing the contract answers as if it worked and changes nothing
  as: the contract-party persona
  start: "web: http://localhost:8083/sign/ctr-3005-mandator, signed in as contract-party through a fresh demo.sh esignature run"
  steps:
    - Tick the consent box
    - Click the sign button
    - Open the contract-party sign-in link again
  expect:
    - After signing, the portal shows its signed confirmation and no longer shows the contract
    - After signing in again, the contract is still to sign, with the consent box
    - The script's terminal shows no "not-implemented" line
  note: The signature's real effect (signed PDF, e-mails, mandate approved) is not demoed; it is checked on TEST.

- ac: AC4
  type: manual
  title: The already signed contract shows nothing to sign
  as: the contract-party persona
  start: "web: http://localhost:8083/sign/ctr-3003-mandator, signed in as contract-party through a fresh demo.sh esignature run"
  steps:
    - Read the page
  expect:
    - It shows the portal's "already signed" state for a "Mandat de recherche"
    - It shows no consent box and no sign button
    - The script's terminal shows no "not-implemented" line

- ac: AC5
  type: manual
  title: The offer link shows the sent rental offer to sign
  as: the contract-party persona
  start: "web: the offer link demo.sh esignature printed, signed in as contract-party through a fresh run"
  steps:
    - Read the page
  expect:
    - It shows the offer's number starting "OFF-" and "Location"
    - It shows a 2-room apartment in Bonanjo, Douala
    - It shows the monthly rent 230 000 ending in "FCFA", "12 mois", 3 months' advance and 2 months' deposit, and a comment
    - It names the buyer "Marc Locataire (démo)" and shows a deadline in the tenant's date format
    - It shows no phone, e-mail or name of the listing's agent or owner
    - The sign and refuse buttons stay disabled until the consent box is ticked
    - The script's terminal shows no "not-implemented" line

- ac: AC6
  type: manual
  title: Signing or refusing the offer answers as if it worked and changes nothing
  as: the contract-party persona
  start: "web: the offer link demo.sh esignature printed, signed in as contract-party through a fresh run"
  steps:
    - Tick the consent box and click "Signer l'offre"
    - Open the contract-party sign-in link again, then the offer link
    - Tick the consent box, click "Refuser l'offre", type a short "Précisions" and confirm
    - Open the contract-party sign-in link again, then the offer link
  expect:
    - After signing, the portal shows its signed confirmation and signs the persona out
    - After refusing, the portal shows its refusal confirmation and signs the persona out
    - Each time, after signing in again, the offer is still to sign
    - The script's terminal shows no "not-implemented" line
  note: The real effect (transmission to the owner, e-mails) is checked on TEST.

- ac: AC7
  type: covered
  title: No page of the e-signature journey, nor Partner Central's pages of the new entities, hits an unknown route
  note: The mock's own routes, proven by the AC7 page-read replay tests; each manual script above also checks the terminal.

- ac: AC8
  type: covered
  title: Each persona reads and signs only the contracts and offers the server would let it
  note: The mock's own access rules, proven by the AC8 endpoint tests; the portal cannot change what the mock answers.

- ac: AC9
  type: covered
  title: The persona and the new entities are synthetic, fixed, dated from the start, and #767–#770's entities are unchanged
  note: The world's construction, proven by the AC9 world tests.
```
