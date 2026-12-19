# demo: the public site — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#772](https://github.com/wutsi/ndopify-mono/issues/772) · **Epic:** #766 ·
**PRD:** [PRD-005 — Demo backend](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/005-demo-backend/README.md) · **UI:** no

**Goal:** Run the public site (`ndopify-web`) and Partner Central's public wizards unchanged against `ndopify-demo`,
with no account. A visitor reads the world's public listings in every state the site shows: a published rental, a
published sale, under offer, sold and rented. The listing's interest form and the three wizards answer as if they
worked. One command, `demo.sh web`, starts the three processes and prints the listing URLs.

**Architecture:** The listing reads become **optional-token** routes in `DemoAuthenticationFilter`, as they are on the
server: a valid demo token sets the persona, and a missing or foreign token reads as an anonymous visitor. This is
the server's `JwtAuthenticationFilter`, which ignores a token it cannot decode, plus `PublicEndpoints.TENANT`.
`CurrentPersona` and `MandateAccess` gain an "anonymous" answer, which `ListingAccess` treats as a stranger. New
`POST /v1/mandates` and `POST /v1/agents` handlers answer the server's success body and keep nothing. `DemoMandates`
and `DemoListings` gain four mandates and listings of the other agent (`1004`), add-only. A demo-only
`GET /demo/public-listings` lists the public listings' URLs for the start script, which gains a `web` mode.

**Tech Stack:** Kotlin, Spring Boot web MVC (already in the module), `ndopify-dto`, JUnit 5 + `kotlin.test`,
`TestRestTemplate` through `DemoTest`, bash.

**Spec:** the story body of #772 (acceptance criteria `AC1`–`AC10`, the owner's answers Q1–Q3, assumptions) and
PRD-005 §5–§9. The module rules are in
[`modules/ndopify-demo/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-demo/AGENTS.md).
The base is #769's plan,
[769-demo-the-busy-agent-s-listings-and-matches.md](769-demo-the-busy-agent-s-listings-and-matches.md).

## Global Constraints

- `demo` only. No change to `ndopify-dto`, `ndopify-server` (its `routes.txt` included), a web app or
  `docs/prototype/` (`YAGNI-1`, `API-3`). Payloads are the real DTO classes (`CreateMandateRequest`,
  `CreateMandateResponse`, `CreateAgentRequest`, `CreateAgentResponse`, `GetListingResponse`,
  `SearchListingImageResponse`). Never redeclare a wire type (`DRY-4`, `API-2`).
- **Add, never change** (`DRY-1`). Every entity of #767–#770 keeps its id, fields and dates. Existing tests pass
  unchanged, the page-read tests (`MandatePageReadsTest`, `ListingPageReadsTest`, `VisitOfferPageReadsTest`)
  included. A new mandate does not join `DemoMandates.OTHER_MANDATES` or any other list that a busy-agent read
  iterates: give the four their own constant.
- **Fixed values, each in one constant** (`DRY-1`):
  - other agent's mandates (agent `1004`, no customer, no contract, no match): `3106` LISTING/SALE `APPROVED`
    (Bonapriso, house), `3107` LISTING/SALE `UNDER_OFFER` (Akwa, apartment), `3108` LISTING/SALE `CLOSED`
    (Bonapriso, house), `3109` LISTING/RENTAL `CLOSED` (Bonanjo, apartment);
  - their listings: `5106` PUBLISHED sale, `5107` PUBLISHED sale whose `underOffer = true` (the server's
    `ListingMapper`: `mandate.status == UNDER_OFFER`), `5108` SOLD with `closedAt`, `5109` RENTED with `closedAt`
    (`ListingService.onMandateClosed`). Each has five VERIFIED photos, at the next free image ids, reusing the
    committed `logement-*.jpg` files;
  - the answers' ids: `CreateMandateResponse.mandateId` and `CreateAgentResponse.agentId`, one constant each, used by
    no world entity (for example `3999`, `1999`);
  - the confirmation window: `72` hours, the server's default (`MandateConfirmationService.ttlHours`; check the
    property and copy its default).
- Dates go through `DemoWorld` (`daysAgo`), never a fixed date. A published listing's `publishedAt`, and a closed
  one's `closedAt` (after its `publishedAt`), are before the start.
- **Synthetic data** (`PRIV-19`): French text, place names only from `DemoLocations`, no real person. A sale's price
  has `pricePeriodicityType = NONE` and no lease fields, as `5002` does.
- **Access mirrors the server** (`AUTH-2`, `AUTH-3`, `TEN-2`):
  - `GET /v1/listings/{id}` and `/{id}/images` are optional-token routes (`PublicEndpoints.TENANT`). A valid demo
    token: as today. No token, or one `DemoTokenService.verify` rejects: the anonymous view. That is a PUBLISHED,
    SOLD or RENTED listing without `accessDirections`, `latitude` and `longitude`, with VERIFIED photos only. Any
    other status, or an unknown id, gets `404 LISTING_NOT_FOUND`.
  - `POST /v1/mandates` and `POST /v1/agents` are optional-token routes too (public on the server). They answer the
    server's success status and body, whatever the caller.
  - Every other `/v1/` route stays bearer-only (`401 AUTH_UNAUTHORIZED`). `GET /v1/listings` (search) is public on
    the server but no page calls it without a token: leave it bearer-only (`YAGNI-1`, the module's "serve only a
    route a page calls").
  - The token itself is never logged, and an anonymous request is not logged either (`OPS-1`, `PRIV-2`).
- **Writes keep nothing** (PRD-005 §5.5). `POST /v1/mandates` answers `CreateMandateResponse(mandateId = <constant>,
  confirmationRequired = true, confirmationTtlHours = 72, maskedEmail = <the request's e-mail, masked>)`. The mask is
  the server's `EmailAddress.mask`, copied with its KDoc's rule (two visible characters at most, `•••`, the domain).
  `POST /v1/agents` answers `CreateAgentResponse(agentId = <constant>)`. Neither validates beyond what Spring's
  binding does. The forms validate on the web side, and the server's rules are not simulated (PRD-005 non-goals).
  Never log the request body: it holds a visitor's contact.
- `GET /demo/public-listings` is a demo-only route (skipped by `ServerRouteParityTest`'s `/demo/` filter), public,
  `text/plain`. It has one line per PUBLISHED, SOLD or RENTED listing of the world, in id order:
  `<state> <publicPortalUrl><url>`, where `<state>` is one of `rental`, `sale`, `under-offer`, `sold` or `rented`.
  It is built from `DemoListings` and `DemoTenant.PUBLIC_PORTAL_URL`, never a literal list (`DRY-1`).
- `demo.sh partner-central` behaves exactly as today. `demo.sh web` checks ports 8090, 8081 and 8082, builds
  `ndopify-demo`, `ndopify-partner-central` and `ndopify-web` in one Maven call, and starts the mock, Partner Central
  and the public site, each with `--ndopify.server.api.base-url=<mock URL>`. It waits for each one, then prints the
  public site's URL, Partner Central's and the listing lines. `Ctrl-C` stops all three. A failure says which part
  failed, as the existing messages do. No duplicated block: factor the start-and-wait into one shell function used
  by both modes (`DRY-1`, `KISS-1`).
- Tests use `kotlin.test` and extend `DemoTest` (add a no-token `get`/`post` helper there if `get(path, null, …)`
  does not already send none). Each criterion's test name starts with its label (`AC9 - …`)
  (`TDD-2`, `TDD-8`).
- KDoc says what each new piece serves and its non-obvious rule: why a foreign token reads as anonymous, why the
  forms always answer "confirmation required", why the four listings are the other agent's. The module `README.md`
  (badges kept, targeted edit) gains a *Run the public site* section. `demo.sh`'s header comment covers both modes.
  `AGENTS.md` changes only if a rule changes. A line on optional-token routes under *Routes* fits its 6,000 B budget
  (`DOC-3`, `DOC-7`).
- `SOC-1`: the optional-token rule lives in the filter, the anonymous view in `ListingAccess`, the world in `world/`,
  and one handler per server resource (mandates in `MandateEndpoints`, agents in `AgentEndpoints`).

## Review Focus

- **The busy agent's draft through an optional route.** Partner Central sends its bearer on `GET /v1/listings/5002`.
  If the filter skips optional routes outright (`shouldNotFilter`), the principal is never set and the busy agent
  gets a `404`. The filter must still verify a token that is present. Pinned by Task 1's AC9 tests.
- **A stranger's view leaking.** Anonymous `GET /v1/listings/5002` must be a `404`, not a `401` or `403`. Anonymous
  `/5002/images` too. Anonymous `/5101` must have no `latitude`, `longitude` or `accessDirections`. Anonymous
  `/5004/images` must carry no non-VERIFIED photo.
- **A crash on anonymous.** `CurrentPersona.get()` uses `!!` on the principal. Any code path an anonymous request
  reaches must use the new nullable form, never `get()`. Search the callers of `MandateAccess.agentId()` from
  `ListingAccess`.
- **A foreign token.** A token signed by another key (a TEST token in a stale cookie) reads as anonymous on optional
  routes and still answers `401` on the others. It is never logged.
- **New listings leaking into Partner Central.** No busy-agent read (mandate search and stats, matches, co-brokerage,
  agent stats, home) may answer `3106`–`3109` or `5106`–`5109`. The unchanged page-read tests are the guard: do not
  edit them to pass.
- **States the server produces.** `5107`'s mandate is `UNDER_OFFER` and its listing stays PUBLISHED.
  `5108`/`5109`'s mandates are `CLOSED`, and their listings are SOLD/RENTED with `closedAt`, never CANCELLED.
- **The mask.** `maskedEmail` never returns the address whole, including for a two-character local part.
- **Script regressions.** `demo.sh partner-central` still checks only 8090/8081, builds only its two modules and
  prints the sign-in links. An unknown mode prints the usage with both modes.

---

### Task 1: Optional-token routes and the anonymous listing view

**Files:**
- Modify: `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/security/DemoAuthenticationFilter.kt`: add
  `OPTIONAL_GET_PATHS` (`/v1/listings/[^/]+`, `/v1/listings/[^/]+/images`) and `OPTIONAL_POST_PATHS` (`/v1/mandates`,
  `/v1/agents`). On those, a verified bearer sets the principal, and anything else continues without one. Add a
  `principalOrNull(request)`. Update the KDoc, which says why: the server's `PublicEndpoints.TENANT` and
  `JwtAuthenticationFilter`.
- Modify: `.../demo/endpoint/CurrentPersona.kt`: `getOrNull(): Persona?`. `get()` keeps its contract for
  bearer-only routes.
- Modify: `.../demo/endpoint/MandateAccess.kt`: `agentId()` becomes nullable-aware for the listing checks only, or
  `ListingAccess` asks `CurrentPersona.getOrNull()` itself. Pick the smaller change and keep every mandate check
  as it is.
- Modify: `.../demo/endpoint/ListingAccess.kt`: `isAgent` is false for an anonymous caller. Update the KDoc.
- Test: `.../demo/security/DemoAuthenticationFilterTest.kt` (new) or `.../endpoint/ListingEndpointsTest.kt`

- [ ] **Step 1: Write the failing tests**
  - `AC9 - a published listing is read without a token, without its exact location`: `GET /v1/listings/5101`, no
    token → `200`, `accessDirections`, `latitude` and `longitude` null.
  - `AC9 - a draft is a 404 without a token`: `GET /v1/listings/5002` and `/5002/images`, no token →
    `404 LISTING_NOT_FOUND`.
  - `AC9 - only verified photos without a token`: `GET /v1/listings/5004/images`, no token → every photo `VERIFIED`.
  - `AC9 - a foreign token reads as a visitor`: a bearer `"not-a-demo-token"` → `/5101` `200`, `/5002` `404`.
  - `AC9 - the busy agent still reads his draft through the optional route`: signed in as `busy-agent` →
    `/5002` `200`, `/5002/images` includes the REJECTED photo.
  - `AC9 - other routes still need a token`: `GET /v1/listings` and `GET /v1/mandates`, no token → `401`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='ListingEndpointsTest,DemoAuthenticationFilterTest' -Dsurefire.failIfNoSpecifiedTests=false`. It fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the same command, then the whole module (`mvn -Pfast -pl modules/ndopify-demo -am test`). It passes, with every existing test unchanged.
- [ ] **Step 5:** Commit: `feat(demo): read public listings without a token`.

### Task 2: The public site's four listings

**Files:**
- Modify: `.../demo/world/DemoMandates.kt`: the mandates `3106`–`3109` (see *Global Constraints*), in their own
  constant list, with the KDoc line.
- Modify: `.../demo/world/DemoListings.kt`: `5106`–`5109` and their photos. Generalize `published(...)` only by
  adding parameters with defaults that keep every existing call's values (`listingType`, `propertyType`, `price`
  periodicity, `status`, `closedAt`), or add a sibling `sale(...)`, whichever leaves the existing listings
  byte-identical. Follow the server for a sale's fields (`5002`'s shape) and for a closed listing (`closedAt`,
  `modifiedAt`). Update the class KDoc.
- Create: `.../demo/endpoint/DemoPublicListingEndpoints.kt`: `GET /demo/public-listings` (see *Global
  Constraints*), and add it to the filter's public GET list.
- Test: `.../demo/world/DemoListingsTest.kt`, `.../demo/endpoint/DemoPublicListingEndpointsTest.kt`,
  `.../demo/endpoint/ListingEndpointsTest.kt`

- [ ] **Step 1: Write the failing tests**
  - `AC10 - the public site's listings are the other agent's, in the server's states`: `5106` PUBLISHED SALE,
    `underOffer` false. `5107` PUBLISHED, `underOffer` true, its mandate `UNDER_OFFER`. `5108` SOLD and `5109`
    RENTED, each with `closedAt` after `publishedAt` and before the start, and their mandates `CLOSED`. All agent
    `1004`, each with five VERIFIED photos and a `url` under `/douala/<quartier>/listing/<id>/`.
  - `AC10 - the new listings reach no busy-agent read`: `GET /v1/listings?agent-id=1003`, `GET /v1/mandates` and
    `GET /v1/matches?mandate-id=3003` as `busy-agent` answer none of `3106`–`3109` or `5106`–`5109`.
  - `AC10 - existing listings are unchanged`: keep the existing `DemoListingsTest` assertions as they are.
  - `AC3`/`AC4`/`AC5 - the sale, under-offer, sold and rented listings are read without a token`:
    `GET /v1/listings/510[6-9]` and their images, no token → `200`.
  - `AC1 - the public listings route lists every public listing's URL`: `GET /demo/public-listings`, no token →
    `200 text/plain`, ten lines (`5004`, `5101`–`5109`), each `<state> http://localhost:8082/douala/...`, with
    `5107` `under-offer`, `5108` `sold`, `5109` `rented`, `5106` `sale` and the others `rental`. Never `5002`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='DemoListingsTest,DemoPublicListingEndpointsTest,ListingEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`. It fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the same command, then the whole module. It passes, with the page-read tests unchanged.
- [ ] **Step 5:** Commit: `feat(demo): add the public site's sale, under-offer, sold and rented listings`.

### Task 3: The public forms' answers

**Files:**
- Modify: `.../demo/endpoint/MandateEndpoints.kt`: `POST /v1/mandates` (`@RequestBody CreateMandateRequest`) →
  `CreateMandateResponse` (see *Global Constraints*), with the server's status code (read the server's
  `MandateEndpoints.create`).
- Modify: `.../demo/endpoint/AgentEndpoints.kt`: `POST /v1/agents` (`@RequestBody CreateAgentRequest`) →
  `CreateAgentResponse`, with the server's status code.
- Create: `.../demo/world/DemoEmails.kt` (or a private function beside the handler, if nothing else needs it): the
  server's `EmailAddress.mask`, copied.
- Test: `.../demo/endpoint/MandateEndpointsTest.kt`, `.../demo/endpoint/AgentEndpointsTest.kt`

- [ ] **Step 1: Write the failing tests**
  - `AC6 - the interest form's mandate is answered as waiting for its confirmation`: `POST /v1/mandates`, no token,
    a SEARCH request with `originListingId = 5101` and `email = "visiteur@demo.invalid"` → `confirmationRequired`
    true, `confirmationTtlHours` 72, `maskedEmail` `"vi•••@demo.invalid"`, the constant `mandateId`.
  - `AC7 - a wizard's mandate is answered the same way`: a LISTING/SALE request and a SEARCH/RENTAL request, no token
    → the same shape. A two-character local part (`ab@demo.invalid`) → `"a•••@demo.invalid"`.
  - `AC6 - nothing is kept`: after the POST, `GET /v1/mandates` as `busy-agent` answers what it answered before.
  - `AC8 - the join wizard's agent is answered`: `POST /v1/agents`, no token → the server's status, `agentId` the
    constant. Then `GET /demo/sign-in?persona=…` still lists only the existing personas.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='MandateEndpointsTest,AgentEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`. It fails.
- [ ] **Step 3:** Implement. `ServerRouteParityTest` must still pass: both routes are in the server's `routes.txt`.
- [ ] **Step 4:** Run the same command, then the whole module. It passes.
- [ ] **Step 5:** Commit: `feat(demo): answer the public forms' mandate and agent creations`.

### Task 4: Every read of the public pages answers

**Files:**
- Create: `.../demo/endpoint/PublicSitePageReadsTest.kt`. Replay, without a token and with the `X-Tenant-ID` the
  site sends, every server call the pages of AC2–AC8 make. Take them from the clients, never from memory:
  - `ndopify-web`: `GET /v1/tenants` with the public portal URL filter (`NdTenantClient`). For each public listing,
    `GET /v1/listings/{id}`, `/{id}/images` and `GET /v1/locations?id=…&limit=…` (`ListingController`,
    `NdLocationClient`). Then `POST /v1/mandates` (`ListingInterestForm.toRequest`).
  - Partner Central's `/find-property`, `/offer-property` and `/join`: the location reads their sector steps make
    (`SectorValidator`, `NdLocationClient`), `POST /v1/mandates` and `POST /v1/agents`.

- [ ] **Step 1: Write the tests**: `AC2`–`AC8 - every read of <page> answers`, asserting each call's status is not
  `401`, `404` (except where the page expects one) or `501`.
- [ ] **Step 2:** Run them. Any failure is a route or a filter path missing from Tasks 1–3: fix it there, never by
  loosening the test.
- [ ] **Step 3:** Commit: `test(demo): replay the public site's reads`.

### Task 5: The start script, the README, and a run in the browser

**Files:**
- Modify: `modules/ndopify-demo/demo.sh`: the `web` mode (see *Global Constraints*). Usage: `demo.sh partner-central|web`.
- Modify: `modules/ndopify-demo/README.md` (targeted edit, badges kept): *Run the public site*. It covers the command,
  the three URLs, the printed listing lines and what each state shows, that the forms answer "check your e-mail"
  and keep nothing, and that the match and visit link pages and the e-mail confirmation are not in the demo.
- Modify: `modules/ndopify-demo/AGENTS.md`, only for the optional-token line under *Routes* (budget 6,000 B).

- [ ] **Step 1:** Run `bash -n modules/ndopify-demo/demo.sh`, and `shellcheck` if installed.
- [ ] **Step 2:** Run `modules/ndopify-demo/demo.sh web`. Open the site, every printed listing URL, the interest form
  and the three wizards, as the `## QA` scripts below do. The terminal must show no `not-implemented` line. Stop it,
  run `demo.sh partner-central`, and sign in as `busy-agent` once to check nothing regressed. This run is the
  developer's own check, not QA (PRD-005 §9 #12).
- [ ] **Step 3:** Run `mvn -pl modules/ndopify-demo -am verify` (ktlint, tests, coverage gate).
- [ ] **Step 4:** Commit: `feat(demo): start the public site's demo` and `docs(demo): describe the public site's demo`.

## QA

The demo is never deployed: these checks run on a local checkout, on the story's branch before the merge (PRD-005
§9 #12) or on `main` after it, with `modules/ndopify-demo/demo.sh web`. Every script starts the demo itself, so a
restart resets the world and no script depends on another's run. Use a private window, so no Partner Central or
site cookie from another session is sent.

```yaml
- ac: AC1
  type: manual
  title: demo.sh web starts the mock, Partner Central and the public site and prints the listing URLs
  as: the product owner, on a local checkout with ports 8090, 8081 and 8082 free
  start: "shell: modules/ndopify-demo/demo.sh web"
  steps:
    - Wait for the script to print its URLs
    - Open the printed public site URL
    - Stop the script with Ctrl-C, start any process on port 8082 (for example "python3 -m http.server 8082"), run the script again, then stop that process
  expect:
    - The script prints the public site at http://localhost:8082 and Partner Central at http://localhost:8081
    - It prints ten listing lines, each a state ("rental", "sale", "under-offer", "sold", "rented") and an http://localhost:8082/douala/... URL
    - The site's goal picker "Quel est votre projet immobilier ?" shows its four cards
    - With port 8082 taken, the script says port 8082 is in use and stops

- ac: AC2
  type: manual
  title: A published rental's public page shows its rent, photos and "Contacter l'agent" with no account
  as: a visitor with no account
  start: "web: the first printed 'rental' URL of Jean Collègue's (a /douala/bonanjo/listing/5101/... URL), through a fresh demo.sh web run"
  steps:
    - Read the page
    - Scroll through the photos
  expect:
    - The page shows the listing's title and a monthly rent ending in "FCFA"
    - Five photos are shown, none a placeholder
    - The neighbourhood (Bonanjo) and landmark are shown, the access directions are not
    - The rental conditions are shown, with "Les visites sont organisées par votre agent."
    - A "Contacter l'agent" button is shown
    - The script's terminal shows no "not-implemented" line

- ac: AC3
  type: manual
  title: A published sale's page shows its sale price and "Contacter l'agent"
  as: a visitor with no account
  start: "web: the printed 'sale' URL, through a fresh demo.sh web run"
  steps:
    - Read the page
  expect:
    - The page shows a sale price ending in "FCFA", with no monthly period
    - Its photos are shown
    - A "Contacter l'agent" button is shown
    - The script's terminal shows no "not-implemented" line

- ac: AC4
  type: manual
  title: The under-offer listing says "Sous offre" and keeps "Contacter l'agent"
  as: a visitor with no account
  start: "web: the printed 'under-offer' URL, through a fresh demo.sh web run"
  steps:
    - Read the page
  expect:
    - "Sous offre" is shown beside the price
    - A "Contacter l'agent" button is still shown

- ac: AC5
  type: manual
  title: The sold and rented listings are marked "Vendu" and "Loué", with no conditions or call to action
  as: a visitor with no account
  start: "web: the printed 'sold' URL, through a fresh demo.sh web run"
  steps:
    - Read the page
    - Open the printed 'rented' URL and read it
  expect:
    - The sold listing's page is marked "Vendu" and shows a price
    - The rented listing's page is marked "Loué" and shows a price
    - Neither page shows its conditions, "Contacter l'agent" or "Sous offre"

- ac: AC6
  type: manual
  title: The listing's interest form ends on its waiting confirmation and keeps nothing
  as: a visitor with no account
  start: "web: the first printed 'rental' URL, through a fresh demo.sh web run"
  steps:
    - Click "Contacter l'agent"
    - Wait a few seconds, then fill in a name, the e-mail "visiteur@demo.invalid", a WhatsApp number and a moving period
    - Send the form
    - Reload the listing's URL without its "?interest=" part
  expect:
    - The popup shows the waiting confirmation, naming "vi•••@demo.invalid" and a 72-hour window
    - After the reload the page shows the listing as before, with the form empty
    - The script's terminal shows no "not-implemented" line
  note: Filling the form in under a few seconds also shows the waiting confirmation (the site's minimum fill time), without calling the mock. The e-mail and its confirmation link are checked on TEST.

- ac: AC7
  type: manual
  title: The site's Louer, Acheter, Mettre en location and Vendre buttons open wizards that end on "Vérifiez votre adresse e-mail"
  as: a visitor with no account
  start: "web: http://localhost:8082/, through a fresh demo.sh web run"
  steps:
    - Click the "Louer" card, then its call to action
    - Complete "Trouver un bien" choosing Douala and Bonanjo, with the e-mail "visiteur@demo.invalid", and send it
    - Back on http://localhost:8082/, click the "Vendre" card, then its call to action
    - Complete "Proposer un bien" choosing Douala and Akwa, with the same e-mail, and send it
  expect:
    - Each call to action opens a Partner Central page on http://localhost:8081
    - The sector steps list Douala and its neighbourhoods Akwa, Bonanjo and Bonapriso
    - Each wizard ends on its confirmation, asking to check the e-mail address, naming "vi•••@demo.invalid" and a 72-hour window
    - The script's terminal shows no "not-implemented" line
  note: "Acheter" and "Mettre en location" open the same two wizards in their other branch. Run them the same way if the story under check touches them.

- ac: AC8
  type: manual
  title: The site's agent page opens "Rejoindre Ndopify", which ends on its confirmation
  as: a visitor with no account
  start: "web: http://localhost:8082/agent, through a fresh demo.sh web run"
  steps:
    - Click the page's call to action
    - Complete "Rejoindre Ndopify" with the e-mail "nouvel.agent@demo.invalid", choosing Douala, and send it
  expect:
    - The call to action opens http://localhost:8081/join
    - The wizard ends on its confirmation, naming the submitted e-mail
    - The script's terminal shows no "not-implemented" line
  note: The e-mail, the sign-in that follows and the "account already exists" error are checked on TEST.

- ac: AC9
  type: covered
  title: Without an account, only public listings and verified photos are read, and a demo token still reads as its persona
  note: The mock's access rule decides it alone; Task 1's AC9 tests pin the anonymous, foreign-token and busy-agent reads and the 401 elsewhere.

- ac: AC10
  type: covered
  title: The four new listings are the other agent's, in the server's states, and reach no busy-agent page
  note: The world's content and isolation are code; Task 2's AC10 tests and the unchanged page-read tests pin them.
```
