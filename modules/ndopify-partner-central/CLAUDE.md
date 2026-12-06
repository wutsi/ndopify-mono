# ndopify-partner-central

> **Scope:** conventions and cross-cutting rules only — max 300 lines. A feature's behaviour is documented in its KDoc, its tests and its plan, never here (DOC-3).

The agent-facing web app (port 8081, French UI): a Spring Boot + Thymeleaf BFF with no database, which talks to
`ndopify-server` over REST (`ndopify.server.api.base-url`). It depends on `ndopify-dto` and `ndopify-web-core` only.
Its infrastructure (`TenantContext`, `TenantFormatter`, the REST interceptors, `NdTenantClient`, the access-token and
JWT classes, `JwtAuthenticationFilter`, `AccessTokenRenewalFilter`) comes from `ndopify-web-core`
(package `com.wutsi.ndopify.web.core`).

## Code Organization

Package `com.wutsi.ndopify.npc`:

- `ui/<feature>/` — one package per page or wizard (`login`, `join`, `kyc`, `home`, `profile`, `agent`, `mandate`,
  `document`, `assignment`, `listing`, `match`, `visit`, `offer`, `telegram`, `findproperty`, `offerproperty`,
  `location`, `logout`); shared page infrastructure in `ui/layout/` (`SignedInAdvice`, `SlimSelectAdvice`,
  `HttpClientErrorHandler`) and `ui/common/`. A feature package holds:
  - `<Feature>Controller` — renders one template, reads/writes the session, calls the clients, and redirects
    (post-redirect-get, with a flash attribute for the outcome).
  - `<Feature>Rules` — an `object` of pure validation and display rules, unit tested.
  - `<Feature>Form(s)` — the `data class`es a `POST` binds to (Strings, so a hand-edited value is a field error).
  - `Pending<Thing>` — a wizard's answers in the HTTP session under a `SESSION_ATTRIBUTE` constant (`npc.<thing>`),
    with `isComplete(step)` / `firstIncompleteStep()`; `Submitted<Thing>` for its confirmation.
  - `<Feature>Views` → `<Feature>View` — the template's view model built from the DTOs (labels, formatted values).
- `client/ndopify/Nd<Entity>Client` — one `@Service` per ndopify-server resource, built on Spring's
  `RestClient.Builder` so web-core's logging, `Authorization` and `X-Tenant-ID` interceptors (added by
  `config/RestConfiguration`) apply. `NdTenantClient` is the exception: plain `RestTemplate`, tenants are global.
- `service/security/` — the signed-in user (`CurrentParty`, `CurrentAgent`) and `SignInRequiredException`.
- `config/` — `SecurityConfiguration` (which paths are public), REST clients, `Clock`, `Parallel`, and
  `WebCoreConfiguration`: the web-core beans (`TenantContext` on `TenantPortal.PARTNER_CENTRAL`, `AccessTokenService`
  on the `__npc_access_token` session cookie, `JwtDecoder` accepting only `ApplicationCode.PARTNER_CENTRAL`) and
  `@Import(NdTenantClient, NdTokenClient)`. `AccessTokenRenewalFilter` is built inside the security chain, after
  `JwtAuthenticationFilter` — never as a `@Bean`, or Spring Boot would also register it and run it twice.

### Templates and fragments

- One Thymeleaf template per page in `src/main/resources/templates/`; sub-pages in a folder named after the feature
  (`profile/edit.html`, `mandate/contract.html`, `listing/section.html`…); `error/403.html` / `404.html`.
- Shared pieces live in `templates/fragments/` — **include them, never copy their markup**:
  - `head.html` — the only place that links the CSS/JS bundles, the manifest, the favicons and the slim-select meta.
  - `user-menu.html` — the header's account menu on every signed-in page
    (`<nav th:replace="~{fragments/user-menu :: menu}"></nav>`). Its `th:if="${signedIn}"` guard (set by
    `SignedInAdvice`) lives in the fragment.
  - `agent-card.html` — the one card that names another agent (`ui/agent/AgentCardViews`): photo or initials, name
    linked to `/agent?id=&back=…`, WhatsApp link, never a phone number; a null view renders "un autre agent".
  - `review.html` — the label/value info list (`List<ReviewRowView>`); the page owns the `<dl class="review
    review--{variant}">`, see `DESIGN.md` *Info lists*.
  - `icon.html`, `mandate-kind.html`, `visit-card.html`, `visit-detail.html`, `mandate-*.html`, `listing-*.html`.
- `src/main/resources/messages.properties` is the only message bundle and holds only the words keyed by data
  ndopify-server sends (`document.field.<key>`, `document.problem.<code>`, with `.unknown` fallbacks): a new server
  key needs one line there and no Kotlin change. Fixed page wording stays in the templates and views.

### Assets

- Sources in `src/main/assets/{css,js}` (not served). `build-assets.mjs` (esbuild) concatenates and minifies them into
  `public/assets/dist/app.min.css` / `app.min.js` under `target/classes` (never committed); `frontend-maven-plugin`
  runs it in `generate-resources` (a clean run needs network for `npm ci`). The file order in `build-assets.mjs` is
  deliberate (a later CSS rule wins): append a new file where its dependencies allow, don't reorder.
- One page script per page (`<page>.js`), an IIFE gated on the body's `data-page`, plus `util.js`,
  `partner-central.js` and `direct-upload.js`. Images stay in `public/assets/images`.
- `direct-upload.js` (`NdDirectUpload.upload`) is the browser half of a direct upload: presign → PUT → attach against
  `<action>/presign` and `<action>/attach`, resolving false on any failure so the page falls back to its multipart
  form post. Only a caller whose attach **replaces** an object (KYC, profile photo) passes `{attachTimeout: true}`:
  for an attach that **adds** (listing photos, documents), a timed-out-but-landed attach followed by the fallback
  would create a duplicate.
- Slim-select is an operations lever for a whole deployment (`ndopify.partner-central.slim-select.enabled`, env
  `SLIM_SELECT_ENABLED`), never per tenant or user; off, the location fields stay native selects
  (`window.NdUtil.locations` takes the native path).
- **Caching** (`AssetCacheFilter`): `/assets/dist/**` immutable for a year (content-hashed URLs), other `/assets/**`
  a day, everything else — pages, `/sw.js`, `/offline.html`, `/manifest.json` — `no-cache, must-revalidate`. **HTML
  and API responses are never cached**: they are authenticated, per tenant, and phones are shared.
- PWA: `public/manifest.json` (`.json`, Tomcat has no `.webmanifest` mapping), `sw.js` generated by
  `build-assets.mjs` (its `VERSION` hashes `offline.html` + the logo), handling navigations (network first,
  `/offline.html` offline) and its two precached URLs only. `/offline.html` is self-contained (inline CSS/JS/SVG).

## Cross-cutting rules

### Authentication and identity

- Sign-in is e-mail + one-time code (`LoginController`, `/v1/otp` then `/v1/auth` with `AuthType.OTP` and
  `ApplicationCode.PARTNER_CENTRAL`); the code step reads the e-mail from the session's `PendingLogin`, never the
  form. Sign-in changes the session id.
- The JWT lives in the HTTP-only `__npc_access_token` cookie. `JwtDecoder` reads the claims **without verifying the
  signature**: it only picks what to ask ndopify-server, which checks the token on every call. A token that doesn't
  decode is cleared and marked `ACCESS_TOKEN_REJECTED` so the interceptor doesn't forward it.
  `AccessTokenRenewalFilter` renews it on the first page view of a day; a failed renewal keeps the current token.
- A 401 from ndopify-server, or a `SignInRequiredException` (no `CurrentAgent` / `CurrentParty`), clears the cookie and
  session and goes to sign-in (`HttpClientErrorHandler`).
- Logout is `POST /logout` from a form in the account menu — **never a link** (a GET could be forced by another site).
- Public paths are declared in `SecurityConfiguration` (login, join, the public wizards, `/locations`, assets, PWA
  files, `/favicon.ico`, `/error`); everything else requires authentication. Keep `/favicon.ico` out of
  `SignInTarget` so it can never become the post-sign-in redirect.
- **Agent and party ids always come from the token** (`CurrentAgent` → `GET /v1/agents/me`, `CurrentParty`), never
  from a form or URL: ndopify-server doesn't check who updates an agent.
- Logs carry ndopify-server's status and error code only, **never its response body** (it can name an e-mail or a
  customer). Never log form values with personal data.

### Tenancy and formatting

- The tenant is resolved by `TenantContext` matching the request URL against each active tenant's
  `partnerCentralUrl` (from `GET /v1/tenants`), and sent as `X-Tenant-ID`.
- Dates, times and amounts shown to users go through web-core's `TenantFormatter` (tenant `dateFormat`,
  `monetaryFormat`, `numberFormat`, locale, `timeZone`, `currency()`), never a hard-coded pattern or "FCFA". Scripts
  read the currency from the body's `data-currency`. "Today" is `TenantFormatter.today` with the injected `Clock`.
- Short amounts (`compactMoney`) on cards and summaries; full amounts (`money`) wherever the contract's terms are
  restated. See `DESIGN.md` for the display rules.

### Customer data and other agents

- Before an agent accepts an offered mandate, its views carry **no customer data** (no id, contact, comments or
  nationality); the *Expat* badge from `MandateSummary.expat` is the one exception.
- Another agent's mandate is protected: only the signed-in agent's own mandates (`NdMandateClient.searchByIds` with
  `agent-id`, re-checked on `agentId`) and their customers are looked up. Another agent's client is "Client d'un autre
  agent", never named nor linked, and its customer is never requested from ndopify-server.
- Another agent's `PUBLISHED` / `RENTED` / `SOLD` listing opens on the read-only lens (`PublishedListingAccess`): no
  mandate, customer, exact position, access directions, stats or actions. `ListingAccess` gates the write pages.
- The agent never receives a visit's code; the address comes from the listing, never `Visit.address`.
- A mandate document's page never shows an image, path or storage URL; a page image is streamed through this app's
  preview route with the agent's token (`Cache-Control: private`, `nosniff`).
- Nationality is shown only to the mandate's agent and corrected per mandate, never cleared.

### Pages, forms and outcomes

- **Every page works without JavaScript.** A script only enhances, and every rule it mirrors is re-checked
  server-side by `<Feature>Rules`. In-place confirmations have a no-JS route (`?delete=1`, `?decline={id}`,
  `?close=…`) that the controller ignores when the action isn't offered.
- Writes are post-redirect-get with a flash attribute (`outcome`, `visitOutcome`, `match`…) worded by the
  controller. The shared vocabulary: `changed` for a 403 / 404 / 409 or an object that moved on (no call is made when
  the page is already stale), `error` for anything else.
- A page's **required** read failing with 403/404 is the locked view; with 5xx/network the `unavailable` view.
  A **secondary** read failing only leaves its section or line out (or says "indisponible"); the rest of the page
  renders. Uncaught 403/404 go through `HttpClientErrorHandler` to `error/403.html` / `404.html`.
- Edit forms post the loaded `version` (hidden field); a 409 `*_VERSION_CONFLICT` re-renders the form with the
  agent's answers on the new version.
- JSON proxies (presign/attach, `/locations`) answer **401, never the sign-in redirect** (which `fetch` would follow to
  a 200), 404 for another agent's object, ndopify-server's status otherwise, 502 when it can't be reached.
- Uploads are sniffed with Tika and size-capped; `KycUploadErrorHandler` sends a request over the multipart limit back
  with `?error=too-large`. Buttons blocked during an upload use `aria-disabled`, never `disabled` (which would drop the
  files from the fallback post).
- Wizards (*Rejoindre*, *Trouver un bien*, *Proposer un bien*, KYC): one page, `GET /<wizard>?step=…` shows a step,
  `POST /<wizard>/{step}` validates into the session's `Pending<Thing>`; a step opens only once the earlier ones are
  complete; the review submits the session, never the page. `GET /<wizard>` without `step` starts a new run and drops
  the session's answers, so every in-run URL carries its `step`. Step 1 has no *Précédent*.
- The public wizards' `Rules` are the only validation a mandate or listing gets (ndopify-server doesn't validate
  them yet). "Indifférent" (`ANY`) is UI-only and sent as `null`.

### Couplings with ndopify-server

Keep these in step with the server; a change on one side needs the other in the same story.

- `MandateContractPreviews` restates what the contract templates (`mandate/contract/*.mjml`) and
  `MandateContractGenerator` print; `MandateContractRules.base` mirrors `CoBrokerageEstimates.base`.
- The co-brokerage share is saved through ndopify-server's own co-brokerage action, **never the mandate update**
  (which would cancel a contract out for signature). Only a LISTING mandate has one.
- Mirrored settings and windows: `ndopify.offer.buyer.ttl-days` (application.yml), `VisitSlots` and `VisitRules`
  (check-in, no-show, check-out and expiry windows). Contract signature TTL is derived from the contract's own dates,
  never configured here.
- `VISIT_CODE_LOCKED` is remembered in the session (`npc.visit.code-locked.<id>`), since the API doesn't expose the
  attempts.

### Parallel reads

`HomeController` and the mandate page load independent reads together on virtual threads (`config/Parallel`). Each
task re-binds the request attributes the `Authorization` / `X-Tenant-ID` interceptors read; every `Model` write stays
on the request thread; each section still degrades on its own.

### Prototype

`src/main/html/` holds the static mockups the templates were derived from: **never serve it, never delete or
"clean up" anything in it**. A UI story ports its approved prototype (`docs/prd/<NNN>-<slug>/prototype/` or
`src/main/html/v2/`) into the templates. `mandate/close.html` (and `v2/mandate/close.html`) are historical: the closing
wizard retired with #520, no route or link reaches them, and they stay as the record.

## Pages

One line per area; the behaviour is in the controller's KDoc, its tests and the story's plan.

| Route | Controller | Purpose |
|---|---|---|
| `/login` | `LoginController` | E-mail + one-time code sign-in |
| `POST /logout` | `LogoutController` | Sign out |
| `/join` | `JoinController` | *Rejoindre Ndopify* sign-up wizard (public) |
| `/find-property` | `FindPropertyController` | *Trouver un bien*: a SEARCH mandate (public) |
| `/offer-property` | `OfferPropertyController` | *Proposer un bien*: a LISTING mandate (public) |
| `/locations` | `LocationController` | Public JSON proxy to `/v1/locations` (cities/neighbourhoods, tenant's country, ≤ 50) |
| `/kyc` | `KycController` | KYC wizard (front, back, selfie) and its status |
| `/` | `HomeController` | *Espace agent*: KYC banner, offered mandates, *Mes mandats*, visits, co-brokerage visits |
| `/assignments/{id}/accept\|decline` | `AssignmentController` | Answer an offered mandate |
| `/profile`, `/profile/photo` | `ProfileController` | Edit the agent's profile and photo |
| `/agent?id=` | `AgentProfileController` | Another agent's profile and listings |
| `/telegram` | `TelegramController` | Connect / disconnect the Telegram bot (link e-mailed only) |
| `/mandates/{id}` | `MandateController` | Mandate page: status, contact, contract terms, co-brokerage, ownership, offers, matches, visits, documents, listing |
| `/mandates/{id}/edit` | `MandateController` | Edit a mandate (`MandateRules.EDITABLE` only) |
| `/mandates/{id}/contract` | `MandateContractController` | Send / resend the contract |
| `/mandates/{id}/co-brokerage` | `MandateCoBrokerageController` | Set a LISTING mandate's co-brokerage share |
| `/mandates/{id}/visits` | `MandateVisitController` | Schedule a visit of an accepted match |
| `/mandates/{id}/documents/**` | `MandateDocumentController` | Mandate documents, their pages and preview |
| `/mandates/{id}/matches/{matchId}/*` | `MatchController` | Propose, resend or dismiss a match |
| `/mandates/{id}/offers/**`, `/offers/{id}` | `OfferController` | Draft, send, forward, transmit, relay, withdraw, close or delete an offer; a signed offer's proof is its *Signature* section after *Conditions de l'offre* and before the danger zone (`OfferViews.signatures`, `DESIGN.md` *Signature block*) |
| `/mandates/{id}/offers-received/{offerId}` | `ReceivedOfferController` | A listing mandate's received offer: transmit to the owner, relay his refusal |
| `POST /mandates/{id}/listing`, `/listings/{id}` | `ListingController` | Create a listing; its checklist and verification |
| `/listings/{id}/{section}` | `ListingSectionController` | One checklist section (`location`, `gps`, `property`, `amenities`, `terms`, `remarks`) |
| `/listings/{id}/photos` | `ListingPhotoController` | Listing photos |
| `/visits/{id}` | `VisitController` | A visit's page and its actions (schedule, cancel, check-in, no-show, check-out) |

## Testing Patterns

Plain unit tests, no Spring context, no server: `mvn test` needs neither MySQL nor ndopify-server. Tests mirror the
main package, with `mockito-kotlin` mocks and `kotlin.test` assertions. The one `@SpringBootTest` is
`config/SecurityConfigurationTest` (it checks the filter order in the chain).

- `<Feature>ControllerTest` — `MockMvcBuilders.standaloneSetup(controller)` with the mocked clients and an
  `InternalResourceViewResolver`: asserts the view name, the model, the redirect, the flash attributes and what was
  sent to the clients (`argumentCaptor`). ndopify-server errors are `HttpClientErrorException` whose body converts to
  an `ErrorResponse` (`setBodyConvertFunction`).
- `<Feature>TemplateTest` — the controllers through a real Thymeleaf engine (`SpringTemplateEngine` +
  `ClassLoaderTemplateResolver` on `templates/`), asserting on the rendered HTML. Every page has one.
- `SignInTargetTest` / `SignInTargetFlowTest` — where sign-in returns the agent (never a public asset).
- `<Feature>RulesTest`, `Pending<Thing>Test`, `<Feature>ViewsTest` — the pure rules, case by case.
- `Nd<Entity>ClientTest` — `MockRestServiceServer.bindTo(RestClient.builder())`: URL, method, JSON body and parsing.
- Shared fixtures are `object`s next to the tests (`TenantFixtures`, `ProfileFixtures`); `SignedInAdviceTest.signIn()`
  signs a user in for a template test.
- **Page scripts** — `src/test/js/page-scripts.test.mjs` (`node:test` + jsdom) runs the built `app.min.js` on pages the
  template tests saved with `ScriptFixtures.write` (to `target/script-fixtures/`), and fails on any error a page
  script raises. Maven runs it in `test` after surefire (`page-script-tests`); run alone, it needs `mvn test` first.
  A new page script gets a fixture from its template test.

## Configuration

`application-test.yml` / `application-prod.yml` hold the deployed settings (`NDOPIFY_SERVER_URL`, secure session
cookies, only `/actuator/health` exposed, no health details).
