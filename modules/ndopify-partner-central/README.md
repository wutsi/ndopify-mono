# ndopify-partner-central

[![main](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-partner-central-main.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-partner-central-main.yml)
[![pull_request](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-partner-central-pr.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-partner-central-pr.yml)
[![JaCoCo](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-partner-central-jacoco.svg)](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-partner-central-jacoco.svg)

Partner Central — the web app where Ndopify agents (démarcheurs) sign up, sign in, verify their identity (KYC), and
handle the mandates of people looking for a rental: accept the ones offered to them, follow them up to the contract's
signature, then close them. For a signed listing mandate they complete the property's checklist, send it for
verification and follow its publication; for a signed search mandate they propose matching listings to their client.
It also hosts the public *Trouver un bien* and *Proposer un bien* wizards.
Server-side rendered with Kotlin + Spring Boot + Thymeleaf, UI in French.

It has no database: every read/write goes to [ndopify-server](../ndopify-server) over REST, using the shared
contracts from [ndopify-dto](../ndopify-dto) and the infrastructure from
[ndopify-web-core](../ndopify-web-core).

## Features

Public pages:

- **Sign-up wizard, *Rejoindre Ndopify*** (`ui/join/JoinController`) — linked from the login page. One page,
  `templates/join.html`, five steps, `identity` → `experience` → `area` → `payment` → `review`, then a confirmation.
    - `GET /join?step=…` shows a step; `POST /join/{step}` validates it (`JoinRules`, French messages) into a
      `PendingJoin` in the HTTP session, then redirects to the next step — or back to the review with
      `returnTo=review`. An invalid step is shown again with its errors.
    - A step only opens once every step before it is complete, whatever the URL says. The area step checks that the
      city is one of the tenant's and that the neighbourhoods (1 to 3) belong to it (`SectorValidator`).
    - `POST /join/review` creates the agent (`POST /v1/agents`) from the session's answers, never from the page. An
      e-mail that already has an agent account (409 `AGENT_ALREADY_EXISTS`) is reported on the review.
- **Property search wizard, *Trouver un bien*** (`ui/findproperty/FindPropertyController`) — for people looking for
  a rental. One page, `templates/find-property.html`, built like *Rejoindre Ndopify*: seven steps, `need` → `area` →
  `property` → `amenities` → `budget` → `contact` → `review`, then a confirmation. The review creates a `SEARCH`
  rental mandate (`POST /v1/mandates`), which ndopify-server then offers to an agent. These rules
  (`FindPropertyRules`) are the only validation a mandate gets, since ndopify-server doesn't validate mandates yet.
- **Property offer wizard, *Proposer un bien*** (`ui/offerproperty/OfferPropertyController`) — for owners offering a
  property for rent. One page, `templates/offer-property.html`, seven steps, `property` → `address` → `terms` →
  `features` → `amenities` → `contact` → `review`, then a confirmation. The review creates a `LISTING` rental
  mandate (`POST /v1/mandates`), with a monthly price and an `availableFrom` in the next 365 days.
- **Location search for dropdowns** (`ui/location/LocationController`) — `GET /locations`, a JSON proxy to
  ndopify-server's location search for the wizards' city and neighbourhood dropdowns: only cities and
  neighbourhoods, always in the tenant's country, with a capped page size.
- **E-mail OTP sign-in** (`ui/login/LoginController`) — one page, `templates/login.html`: `POST /login` has
  ndopify-server e-mail a 6-digit code (5-minute TTL) and keeps a `PendingLogin` in the session (`resend=true` sends
  a new one); `POST /login/verify` exchanges the code for an access token (`AuthType.OTP`, application
  `partner-central`), reading the e-mail from the session, never from the page, and redirects to `/`.
- **Sign-out** — `POST /logout` (the account menu's form) drops the access-token cookie and the HTTP session. ndopify-server has no revocation
  endpoint, so the token stays valid until it expires.

Signed-in pages:

- ***Espace agent*** (`ui/home/HomeController`, `templates/index.html`) — the home page, whatever the KYC status: a
  banner linking to `/kyc` for an agent who isn't verified yet, the agent's profile summary and, once verified:
    - ***Mandats proposés*** — the mandates offered to the agent and their deadline. `POST /assignments/{id}/accept`
      or `/decline` (`ui/assignment/AssignmentController`); no customer data is shown before acceptance.
    - ***Mes mandats*** — the agent's mandates in progress (assigned, waiting for the customer's signature, approved),
      a signed search showing its one-line activity (`12 biens · 1 intéressé · 3 visites`).
- **KYC wizard** (`ui/kyc/KycController`, `templates/kyc.html`) — `front` → `back` → `selfie` → `review`: each step
  uploads its photo straight to the agent's pending KYC case (sniffed with Tika, 5 Mo max), and the review submits
  it. Afterwards the page shows the case's status; a rejected case can be restarted.
- **Profile** (`ui/profile/ProfileController`) — `GET|POST /profile` edits the agent's profile (not the name) and
  `GET|POST /profile/photo` its photo.
- **Mandate page** (`ui/mandate/MandateController`, `templates/mandate.html`) — `GET /mandates/{id}`: the mandate's
  steps, its customer's contact, its criteria and the actions of its status, all post-redirect-get:
  `POST /mandates/{id}/request-approval` (generates the contract and e-mails the customer a link to sign it on
  [ndopify-esignature](../ndopify-esignature)), `/close` and `/cancel`. `GET|POST /mandates/{id}/edit` edits an
  assigned or pending-approval mandate, with optimistic locking (the version it was loaded with).
  Another agent's mandate is shown as locked.
- **Listing checklist** (`ui/listing/`) — a signed LISTING mandate's property: `GET /listings/{id}` shows one row per
  section (`location`, `gps`, `property`, `amenities`, `terms`, `remarks`, plus photos), each with its
  `GET|POST /listings/{id}/{section}` page prefilled from the landlord's answers; `POST /listings/{id}/verify` sends
  the listing for verification once every required section is done. `POST /mandates/{id}/listing` creates it from the
  mandate. `GET|POST /listings/{id}/photos` uploads sniffed photos (5 MB, 20 max) and deletes one.
- **Matched properties** (`ui/match/`) — an APPROVED SEARCH mandate's page lists the PUBLISHED listings ndopify-server
  matched to it (`GET /v1/matches`), best score first, with the client's answer and a short explanation; the
  *Biens correspondants* header carries the same one-line activity as the home card. The agent
  proposes a match (`POST /mandates/{mandateId}/matches/{matchId}/propose`) or sets it aside
  (`.../dismiss`). Another agent's mandate a match belongs to is never named nor linked.
- **Installable app (PWA)** — `public/manifest.json` and the generated service worker (`/sw.js`) let a phone install
  the app; a failed navigation shows the self-contained French `/offline.html`. The manifest ships `any` and
  `maskable` icons at 192 and 512 px (`assets/images/icon-*.png`) cut from `assets/images/icon.png`, the 500 px
  master of Partner Central's own house/N mark: the `any` icons are the artwork as supplied (white corners), the
  `maskable` ones a full-bleed `#1d7edf` tile with the mark inside the maskable safe circle;
  `assets/images/apple-touch-icon.png` (180 px) is the iOS install icon. The tab carries its own **transparent**
  favicon — the blue disc with the black chevron, the white square of the supplied illustration cut away — delivered
  as `favicon.ico` (16/32/48) plus `favicon-16.png` / `favicon-32.png` cut from the 500 px master
  `assets/images/favicon.png`; it is deliberately not the house/N install identity of `icon*.png` /
  `apple-touch-icon.png`, which do not change. `/favicon.ico` stays public (and excluded from the sign-in target) and
  now answers 200. HTML and API responses are never cached, only the versioned assets.

Every form posts without JavaScript; the scripts in `src/main/assets/js/` (`join.js`, `find-property.js`,
`offer-property.js`, `kyc.js`, `home.js`, `mandate.js`, `listing.js`) only enhance (dropdowns, intl-tel-input, photo
resizing, in-page camera, countdowns, in-place confirmations). They ship in one minified bundle
(`/assets/dist/app.min.js`), each still gated on the body's `data-page` — see *Build & Test*.

## How it works

- **Shared infrastructure** — `TenantContext`, `TenantFormatter`, the REST interceptors, `NdTenantClient`,
  `AccessTokenService`, `JwtDecoder` and `JwtAuthenticationFilter` come from
  [`ndopify-web-core`](../ndopify-web-core/README.md), declared by `config/WebCoreConfiguration`.
- **Authentication** — the access token is stored in the `__npc_access_token` HTTP-only cookie
  (`AccessTokenService`). `JwtAuthenticationFilter` decodes it on each request and clears it once it no longer
  decodes (expired); everything except `/assets/**`, `/sw.js`, `/offline.html`, `/manifest.json`, `/favicon.ico`,
  `/login/**`, `/error`, `/join/**`, `/find-property/**`, `/offer-property/**` and `/locations/**` requires
  authentication, and
  unauthenticated requests are redirected to `/login`. `/favicon.ico` is public so the browser's automatic request
  answers the icon, signed out or not, and it stays out of the sign-in target.
  The web app's `JwtDecoder` reads the claims without checking the signature (only ndopify-server has the secret and
  checks it on each call); it is never trusted on its own.
- **The signed-in agent** — `CurrentAgent` calls `GET /v1/agents/me`, which ndopify-server resolves from the access
  token (never from a form); null when the caller isn't an agent, which signs it out. ndopify-server checks that an
  agent only reads and changes its own mandates and offers.
- **Tenant resolution** — `TenantContext` loads the active tenants from ndopify-server and picks the one whose
  `partnerCentralUrl` is a prefix of the incoming request URL. Dates and amounts go through `TenantFormatter` (the
  tenant's formats, currency, locale and time zone).
- **REST clients** (`client/ndopify/`: `NdAgentClient`, `NdAssignmentClient`, `NdAuthClient`, `NdContractClient`,
  `NdCustomerClient`, `NdKycClient`, `NdListingClient`, `NdLocationClient`, `NdMandateClient`, `NdMatchClient`,
  `NdOtpClient`, `NdPartyClient`, `NdTenantClient`, `NdUserClient`) — every `RestClient` built by Spring gets three interceptors
  (`config/RestConfiguration`): request logging, `Authorization` (from the cookie) and `X-Tenant-ID` (from
  `TenantContext`). `NdTenantClient` opts out, since tenants are global reference data. For the endpoints these
  clients call, see ndopify-server's Swagger UI ([API Documentation](../ndopify-server/README.md#api-documentation)).
- **Errors** — a 403 / 404 from ndopify-server that no page catches is answered with the same status
  (`ui/layout/HttpClientErrorHandler`), rendered by `templates/error/403.html` / `404.html`.

## Directory structure

```
src/main/kotlin/com/wutsi/ndopify/npc/
    client/      REST clients for ndopify-server
    config/      Spring configuration (security, REST, clock, ndopify-web-core beans)
    service/     security/ (the signed-in agent: CurrentParty, CurrentAgent)
    ui/          MVC controllers: home, assignment, mandate, listing, match, kyc, profile, join, findproperty,
                 offerproperty, location, login, logout, layout (advices, error handler)
src/main/assets/
    css/         CSS sources, concatenated and minified into public/assets/dist/app.min.css
    js/          JS sources (one IIFE per page, gated on data-page), into public/assets/dist/app.min.js
    sw.js        Service-worker template, versioned and written to public/sw.js by build-assets.mjs
src/main/resources/
    templates/   Thymeleaf pages served by the app
    public/      Images, manifest.json and offline.html, served at the root (/assets/images/…)
ux/journeys/     User-journey maps kept from the prototype work
```

The prototype the templates are derived from (static HTML pages + assets) lives outside the module, in
[`docs/prototype/partner-central/`](../../docs/prototype/partner-central/), updated through a UI story's analyst → designer pass. It is not
served — and kept as is: never delete or "clean up" anything in it.

## Environment Setup

- JDK 25, Maven 3.9+
- A running [ndopify-server](../ndopify-server) — by default on `http://localhost:8080`
  (`ndopify.server.api.base-url` in `application.yml`)
- A tenant whose `partnerCentralUrl` matches the URL you browse to (e.g. `http://localhost:8081`), otherwise tenant
  resolution fails
- To receive OTP codes locally, an SMTP catcher (e.g. Mailpit) for ndopify-server — see its README

## Running

```bash
mvn spring-boot:run          # starts on port 8081
```

In deployment, the `Procfile` runs the jar with `--spring.profiles.active=$APP_PROFILE`.

This release requires an ndopify-server that exposes `GET /v1/agents/me`: deploy ndopify-server before Partner Central, because an older server answers 400 for that path and every signed-in page would fail.

## Build & Test

```bash
mvn package
mvn test
mvn test -Dtest=ClassName#methodName
```

Tests are unit/MockMvc-level and don't need ndopify-server or a database. The `*TemplateTest`s (ex: `JoinTemplateTest`)
render the templates through their controller with a real Thymeleaf engine (checked with jsoup), so template mistakes
fail the build.

`generate-resources` installs Node and runs `npm ci` and `build-assets.mjs`, which writes `public/assets/dist/` and
`public/sw.js` into `target/classes`; a clean build therefore needs network, and the bundles are never committed.

## Code Quality

```bash
mvn validate                          # ktlint check (runs automatically on build)
mvn antrun:run@ktlint-format          # auto-format
mvn verify                            # JaCoCo coverage gate (build-breaking)
```

Coverage thresholds are the parent POM's defaults (`jacoco.threshold.line` / `jacoco.threshold.class` in the root
`pom.xml`).
