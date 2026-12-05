# ndopify-partner-central

The agent-facing web app (port 8081, French UI): a Spring Boot + Thymeleaf BFF with no database, which talks to
`ndopify-server` over REST (`ndopify.server.api.base-url`). It depends on `ndopify-dto` and `ndopify-web-core` only.
Its infrastructure (`TenantContext`, `TenantFormatter`, the REST interceptors, `NdTenantClient`, the access-token and
JWT classes) comes from `ndopify-web-core` (package `com.wutsi.ndopify.web.core`).

## Code Organization

Package `com.wutsi.ndopify.npc`:

- `ui/<feature>/` — one package per page or wizard (`login`, `join`, `kyc`, `home`, `profile`, `mandate`,
  `document`, `assignment`, `listing`, `match`, `visit`, `offer`, `findproperty`, `offerproperty`, `location`, `logout`), shared page infrastructure in `ui/layout/`
  (`SignedInAdvice`, `HttpClientErrorHandler`). A feature package holds:
  - `<Feature>Controller` — the MVC controller. It renders one template, reads and writes the session, calls the
    clients, and redirects (post-redirect-get, with a flash attribute for the outcome).
  - `<Feature>Rules` — an `object` with the page's validation and display rules, pure functions, unit tested.
  - `<Feature>Form(s)` — the `data class`es a step's `POST` binds to.
  - `Pending<Thing>` — a wizard's answers, kept in the HTTP session under a `SESSION_ATTRIBUTE` constant
    (`npc.<thing>`), with `isComplete(step)` / `firstIncompleteStep()`; `Submitted<Thing>` for its confirmation.
  - `<Feature>Views` → `<Feature>View` — build the template's view model from the DTOs (labels, formatted dates).
- `client/ndopify/Nd<Entity>Client` — one `@Service` per ndopify-server resource, built on the Spring
  `RestClient.Builder` (so web-core's logging, `Authorization` and `X-Tenant-ID` interceptors, added by
  `config/RestConfiguration`, apply); web-core's `NdTenantClient` is the exception (plain `RestTemplate`, tenants
  are global).
- `service/security/` — the signed-in user (`CurrentParty`, `CurrentAgent`) and `SignInRequiredException`.
- `config/` — security (which paths are public), REST clients, `Clock`, and `WebCoreConfiguration`: the web-core
  beans (`TenantContext` on `TenantPortal.PARTNER_CENTRAL`, `AccessTokenService` on `__npc_access_token` as a session
  cookie, `JwtDecoder` accepting only `ApplicationCode.PARTNER_CENTRAL`) and `@Import(NdTenantClient, NdTokenClient)`.
  `SecurityConfiguration` builds `AccessTokenRenewalFilter` in the chain (not as a `@Bean`, or Spring Boot would run it
  twice), after `JwtAuthenticationFilter`.

Resources: one Thymeleaf template per page in `src/main/resources/templates/` (sub-pages in a folder named after
the feature, ex: `profile/edit.html`; `error/403.html` / `404.html`; fragments shared by several pages in
`fragments/`, ex: `fragments/mandate-kind.html`, the icon before a mandate's title — magnifying glass for a search,
key for a landlord's listing, from the views' `owner`; `fragments/agent-card.html`, the one standard card that names
another agent — photo or initials, name linked to `/agent?id=&back=…`, WhatsApp text link, no phone number — built by
`ui/agent/AgentCardViews.of`, used as a card footer on the visit, proposal and match cards and boxed (`standalone`) on
the visit and the read-only listing pages; a null `AgentCardView` renders "un autre agent";
`fragments/review.html`, the label/value info list — `items(rows)` renders a `List<ReviewRowView>`
(`ui/common/ReviewRowView`) inside the page's own `<dl class="review review--{variant}">`, whose variants, anatomy
and inline-rich-row rule are in `DESIGN.md` (*Info lists*); the page keeps the `<dl>`, its variant class and its
`data-*` hooks, never a `.review` layout rule), and page scripts in
`src/main/assets/js/`, one per page (`<page>.js`, picked by the body's `data-page`) plus `partner-central.js` /
`util.js`. `src/main/resources/messages.properties` is the module's only message bundle (Spring Boot's default
`MessageSource`, basename `messages`): the words keyed by data ndopify-server sends — `document.field.<key>` and
`document.problem.<code>`, with `document.field.unknown` / `document.problem.unknown` as the fallbacks
(`DocumentFieldLabels`) —, never the fixed page wording, which stays in the templates and views. `direct-upload.js` is the
shared browser half of a direct upload: `NdDirectUpload.upload(action, file, options)` runs presign → PUT → attach
against `<action>/presign` and `<action>/attach` and resolves false on any failure, for the page to fall back to its
form post (the KYC and profile photo stories reuse it). Only a caller whose attach replaces an object (KYC, profile
photo) passes `{attachTimeout: true}`: the listing photos are added, so an attach that times out but lands must not
be followed by the multipart fallback, which would add a second photo. Every page works without
JS: a script only enhances it, and the rules it mirrors are always re-checked server-side by `<Feature>Rules`.
**CSS and JS ship as one bundle.** The sources are in `src/main/assets/{css,js}`, not served; `build-assets.mjs`
concatenates and minifies them with esbuild into `public/assets/dist/app.min.css` and `app.min.js` (build output
under `target/classes`, never committed), and `templates/fragments/head.html` is the only place that links them.
`fragments/head.html` also renders `<meta name="slim-select" content="true|false">` from `SlimSelectAdvice`
(`ui/layout/`) and loads the two slim-select CDN assets only when `ndopify.partner-central.slim-select.enabled`
(env `SLIM_SELECT_ENABLED`, default `true`) is on: an operations lever for a whole deployment, never per tenant nor
user (#406). A missing meta means on, which every template test renders; off, the city and neighbourhood fields stay
native selects and `window.NdUtil.locations` (`util.js`) takes the native path.
`frontend-maven-plugin` runs that build in `generate-resources` (Node is installed by Maven; a clean run needs network
for `npm ci`), so the bundles are ready before the tests read them. The order is fixed and deliberate — CSS
`partner-central`, `join`, `find-property`, `offer-property`, `home`, `listing`, `visit`, `profile`, `agent`, `telegram`, `document`, `offers`;
JS `util`, `direct-upload`, `partner-central`, `home`, `join`, `kyc`, `listing`, `mandate`, `mandate-document`,
`visit`, `find-property`, `offer-property` — and it preserves every "loaded after" pair the per-page head used to give (a rule later in the CSS
wins). A page script is still an IIFE gated on `data-page`; it only ships in the shared bundle now. Images stay in
`public/assets/images`.
`src/main/html/` is the prototype (see below).

## Testing Patterns

Plain unit tests, no Spring context, no server: `mvn test` needs neither MySQL nor ndopify-server. Tests mirror the
main package, with `mockito-kotlin` (`com.nhaarman.mockitokotlin2`) mocks and `kotlin.test` assertions. The one
`@SpringBootTest` is `config/SecurityConfigurationTest`: it checks that `AccessTokenRenewalFilter` runs before
`JwtAuthenticationFilter` in the chain; everything else stays a plain unit test.

- `<Feature>ControllerTest` — `MockMvcBuilders.standaloneSetup(controller)` with the mocked clients and an
  `InternalResourceViewResolver`: asserts the view name, the model (`result.modelAndView!!.model`), the redirect and
  the flash attributes, and what was sent to the clients (`argumentCaptor`). ndopify-server errors are simulated with
  `HttpClientErrorException` whose body converts to an `ErrorResponse` (`setBodyConvertFunction`).
- `<Feature>TemplateTest` — the same controllers through a real Thymeleaf engine (`SpringTemplateEngine` +
  `ClassLoaderTemplateResolver` on `templates/`), asserting on the rendered HTML: catches template mistakes the
  controller tests can't see. Each page has one (login excepted, so far).
- `<Feature>RulesTest`, `Pending<Thing>Test`, `<Feature>ViewsTest` — the pure rules, case by case.
- `Nd<Entity>ClientTest` — `MockRestServiceServer.bindTo(RestClient.builder())`, asserting the URL, method and JSON
  body of each call and the parsing of the response.
- Shared fixtures are `object`s next to the tests (`TenantFixtures`, `ProfileFixtures`); `SignedInAdviceTest.signIn()`
  sets a signed-in user for a template test.
- **Page scripts** — `src/test/js/page-scripts.test.mjs` (`node:test` + jsdom, `npm test`) runs the built
  `app.min.js` on pages the template tests rendered: a template test saves them with `ScriptFixtures.write` (to
  `target/script-fixtures/`, never committed), and the script test fails on any error a page script raises while
  the page loads, and on the questions a type reveals, the grouped numbers and the rate lines of the two wizards. Maven
  runs it in the `test` phase after surefire (`page-script-tests`, skipped with `-DskipTests`); run alone, it needs a
  `mvn test` first. Added after #304, when `offer-property.js` threw on every step but the first and no test saw it.

## Pages

- Sign-in is e-mail + one-time code on a single page, `templates/login.html` (`LoginController`: `/login` →
  `/login?step=code` → `/login/verify`). The code step is only shown while a `PendingLogin` (e-mail + expiry) is in
  the HTTP session, and verify reads the e-mail from there, not from the form. It calls
  `/v1/otp` then `/v1/auth` with `AuthType.OTP` and `ApplicationCode.PARTNER_CENTRAL`. A wrong code shows the attempts
  the account lock leaves (`error.data.remainingAttempts`, `OtpLockMessage.invalid`), and a locked account the wait
  (`error.data.lockedUntil`, `OtpLockMessage.locked`) on both steps: `/v1/auth` and `/v1/otp` answer 409
  `AUTH_ACCOUNT_LOCKED`, so the e-mail step says it too. A refused code request (429 `AUTH_RATE_LIMITED`) says when to
  retry from `error.data.retryAt` (`OtpLockMessage.throttled`: « Trop de demandes de code. Réessayez dans N minutes. »,
  the vager sentence without a readable `retryAt`) — a distinct sentence from the lock's, since the account is not
  blocked; the e-mail step keeps the typed address. The login log carries ndopify-server's status and error code
  only, never its body, which can name the address. The JWT is kept in the
  HTTP-only `__npc_access_token` cookie (`AccessTokenService`) and decoded by `JwtAuthenticationFilter`, which clears
  the cookie of a token that doesn't decode (expired) and marks the request `ACCESS_TOKEN_REJECTED`, so that
  `AuthorizationClientHttpRequestInterceptor` doesn't forward it (ndopify-server would answer 401). `AccessTokenRenewalFilter`
  renews it on the first page view of each day (once it is a day old, or when it expires within a day): an agent who
  opens the app at least once in 30 days never signs in again, 90 days after the first sign-in at most, and a failed
  renewal only leaves them with the current token; everything
  except `/assets/**`, `/sw.js`, `/offline.html`, `/manifest.json`, `/favicon.ico`, `/login/**`, `/error`, `/locations/**`, `/join/**`, `/find-property/**`, `/offer-property/**` requires authentication
  (`/favicon.ico` is public, because the browser's automatic request must answer the icon, signed out or not, and it
  stays out of `SignInTarget` so it can never become the sign-in target). `POST /logout` (a form in the account menu, never a link: a GET could be forced by another site) clears the cookie
  and session, and so does a 401 from ndopify-server or a `SignInRequiredException` (`HttpClientErrorHandler`), which
  a page throws when the caller isn't an agent (`CurrentAgent`) or has no party (`CurrentParty`). Sign-in changes the
  session id.
  The header's account menu is the one fragment `fragments/user-menu.html` on every signed-in page
  (`<nav th:replace="~{fragments/user-menu :: menu}"></nav>`): the signed-in agent's identity block — photo or
  initials, full name, e-mail, opening `/agent?id=<its id>` — then a divider and *Modifier mon profil* (`/profile`)
  and *Déconnexion* (`POST /logout`). `ProfileRules.header` fills its model attributes; the profile edit page also
  sets `accountCurrent = "profile"` for its `aria-current="page"`. Its `th:if="${signedIn}"` guard (a model attribute
  `SignedInAdvice` in `ui/layout/` sets on every page) lives in the fragment: include it, don't copy it.
- Tenant is resolved by `TenantContext` (web-core) matching the request URL against each active tenant's
  `partnerCentralUrl` (from `GET /v1/tenants`). Dates and amounts shown to users go through `TenantFormatter` (web-core, built from the
  `Tenant`, like ndopify-server's): the tenant's `dateFormat` / `monetaryFormat` / `numberFormat`, first locale and
  `timeZone`, with no-break spaces; a field's unit or a message names the currency with `currency()` (the
  `currencySymbol`), never a hard-coded "FCFA". `mandate.js` reads it from the body's `data-currency`.
- `RestConfiguration` adds logging, `Authorization` and `X-Tenant-ID` interceptors to every Spring-built
  `RestClient`. `NdTenantClient` uses a plain `RestTemplate` instead, since tenants are global.
- **PWA**: the app is installable from the browser menu (Android) or Share → *Sur l'écran d'accueil* (iOS).
  `public/manifest.json` (named `.json`, not `.webmanifest`: embedded Tomcat 11 has no MIME mapping for the latter) is
  linked from `fragments/head.html`. `/assets/images/icon.png` (500×500) is the NPC master — the black house/N mark
  on a transparent `#1d7edf` disc; `icon-192.png`/`icon-512.png` are it resized (`any`, transparent), while
  `icon-maskable-192.png`/`icon-maskable-512.png` and `apple-touch-icon.png` (180) are a full-bleed `#1d7edf` tile
  (opaque) with the master at 85 % of the side, so the mark stays inside the maskable 80 % safe circle. The heads declare the **tab favicon**,
  the same artwork as the install icon: `assets/images/favicon.png` is the 500 px master (a copy of `icon.png`, no
  white fringe: every visible pixel off the mark is `#1d7edf`), `favicon-16.png` / `favicon-32.png` are it resized,
  and `public/favicon.ico` carries 16/32/48 as PNG layers. `fragments/head.html` and `public/offline.html` link all
  three (`sizes="any"`, `32x32`, `16x16`); `/favicon.ico` is public and answers 200. `sw.js` is generated by `build-assets.mjs` from `src/main/assets/sw.js`: its `VERSION` is the first 12
  hex chars of `sha256(offline.html + logo.png)`, so an edited offline page or logo ships a new cache. The worker
  handles navigations (network first, `/offline.html` when offline) and the two precached URLs (`/offline.html`, the
  logo) only. `/offline.html` is a self-contained static page (inline CSS/JS/SVG, no webfont, no bundle), served for a
  failed navigation, with a retry link and one auto-reload once back online. **HTML and API responses are never
  cached**: authenticated, per-tenant, shared phones. `AssetCacheFilter` sets the headers — `/assets/dist/**` is
  `public, max-age=31536000, immutable`, the other `/assets/**` a day, everything else (pages, `/sw.js`,
  `/offline.html`, `/manifest.json`) `no-cache, must-revalidate`; Spring's content-version strategy appends `-<hash>`
  to the `@{…}` asset URLs, so a deploy reaches every browser instead of pinning a stale bundle.
- Sign-up is the *Rejoindre Ndopify* wizard (`JoinController`, `ui/join/`), built like the login: one page
  (`join`), five steps (`identity` → `experience` → `area` → `payment` → `review`), `GET /join?step=…`
  shows a step and `POST /join/{step}` validates it (`JoinRules`) into the session's `PendingJoin`. A step only
  opens once all earlier ones are complete; the review submits the session (`POST /v1/agents`), never the page. The
  `templates/join.html` renders only the current step (each its own `<form>`), pre-filled from `answers`, with
  `errors` per field; `JoinTemplateTest` renders it with a real Thymeleaf engine. `src/main/assets/js/join.js`
  only enhances fields (the city and neighbourhoods through `window.NdUtil.locations` — a slim-select type-ahead
  over `/locations`, or the native selects when slim-select is off or unavailable, the city list being the tenant's
  200 most populated cities and a city change reloading that city's neighbourhoods; intl-tel-input posting
  E.164 through a hidden input, "same as WhatsApp"); every step still posts without it. `src/main/html/` (pages and
  assets, incl. the client-side wizard `rejoindre.js`) is the prototype: never serve it, and never delete or "clean
  up" anything in it. The login page links to `/join`. the payment step shows the accepted operators (*Comptes acceptés :*, MTN Mobile Money and Orange Money logos in `public/assets/images/`, decorative images with the names as text, static), above the field (#454).
- `LocationController` (`GET /locations`) is a public JSON proxy to `GET /v1/locations` for the city/neighbourhood
  dropdowns: same query parameters, but only `CITY`/`NEIGHBORHOOD`, country forced to the tenant's, `limit` capped
  at 50. The page scripts fetch it 50 at a time (`window.NdUtil.locations`, `util.js`): a city's neighbourhoods in
  up to 4 pages, the tenant's cities over up to 20 pages, keeping the 200 most populated.
- *Trouver un bien* is `FindPropertyController` (`ui/findproperty/`), a **public** wizard for people looking for a
  property to rent or to buy, built like the join wizard: one page (`templates/find-property.html`), seven steps
  (`need` → `area` → `property` → `amenities` → `budget` → `contact` → `review`), `POST /find-property/{step}`
  validates (`FindPropertyRules`) into the session's `PendingMandate`, and the review submits the session as a
  SEARCH mandate (`NdMandateClient` → `POST /v1/mandates`, price in the tenant's currency) whose `listingType` is
  `SALE` or `RENTAL`, then shows the confirmation while a `SubmittedMandate` is in the session. The need step asks
  *Louer / Acheter*; `?type=SALE|RENTAL` preselects it. `GET /find-property` without a `step` is the entry point
  and starts a new run: it drops the session's `PendingMandate` and `SubmittedMandate`, so a previous run's answers
  are never shown (every in-run URL, *Précédent* included, carries its `step`).
  The contact step asks the required *Nationalité* (#448) after *Nom*: a native select (no slim-select) from
  `ui/mandate/Nationalities` — the tenant's country first, then every `Locale.getISOCountries()` code by its French
  name in French collation, nothing preselected — with the hint « Votre nationalité aide votre agent à adapter son
  accompagnement. Seul l'agent chargé de votre demande la voit. »; a missing or hand-edited unknown code is « Indiquez
  votre nationalité. » under the field and in the step's error summary (`[data-error-summary]`, a one-off of the
  contact step of both wizards, not a DESIGN.md component: one link per error to its field, in the step's order,
  rendered only when the step has errors, focused by the page script), every other answer kept. The session keeps the
  normalized code, the review lists *Nationalité : France* and the request sends it (`CreateMandateRequest.nationality`).
  A 400 `EMAIL_ADDRESS_INVALID` at the review comes back to the contact step, the e-mail field flagged with « Cette
  adresse email n'est pas valide. » and every answer kept; any other refusal keeps *Envoi impossible pour le moment.*
  A purchase drops the *Chambre* type, offers *Terrain* under both usages (residential and commercial) with a required
  surface, asks the furniture of a residential type, reads *Budget total* (floor 1 000 000 FCFA, `PeriodicityType.NONE`),
  the buying horizon and a required financing answer, asks the title documents (*Titre foncier*, *Plan de bornage*,
  *Certificat de propriété*) for every type, optional, and shows the implied price per m² for a *Terrain* (per unit for
  an *Immeuble*) as the budget is typed — display only, never sent nor stored. A rental's budget step asks *Durée du
  bail souhaitée*, required, 1 to 12 months (`RentalTerms.LEASE_MONTHS` / `leaseTerm`, no *Indifférent*), sent as
  `leaseTerm`; a purchase never asks it and sends `null`, and a rental session without one goes back to the budget
  step (#445). The session
  keeps `financingType` and `titleDocuments`; ndopify-server normalizes them on create/update (no financing for a
  rental, documents for every sale, `UNKNOWN` dropped, an empty list is a valid answer), and the matcher's document veto
  covers every sale type. Since
  ndopify-server doesn't validate mandates yet, these rules and the city/neighbourhood checks are the only
  validation a mandate gets. "Indifférent" (`ANY`) is a UI-only answer, sent as `null`. Without JS the property step
  shows every follow-up question of the category and the server ignores those that don't apply to the type;
  `src/main/assets/js/find-property.js` hides them and computes the price per m². Its *area* step's city and
  neighbourhoods go through `window.NdUtil.locations` like the join wizard's: slim-select, or the native selects
  when it is off or unavailable (#406). No rental offers *Immeuble*; a
  building bought as a whole keeps six steps: its property step asks *Nombre d'étages* and *Nombre d'unités* (both
  required, each with *Indifférent* stored as `null`) and no rooms nor parkings, the amenities step leaves, and
  *Précédent* follows that branch (the budget step goes back to the property step, not to the skipped amenities one).
  Prototype: `src/main/html/v2/find-property.html` (approved 2026-11-22).
- *Proposer un bien* is `OfferPropertyController` (`ui/offerproperty/`), a **public** wizard for owners offering a
  property to rent or sell, built like *Trouver un bien*: one page (`templates/offer-property.html`), seven steps
  (`property` → `address` → `terms` → `features` → `amenities` → `contact` → `review`), `POST /offer-property/{step}`
  validates (`OfferPropertyRules`, the only validation a listing gets) into the session's `PendingListing`, and the
  review submits it as a LISTING mandate for the chosen project (`listingType`, required on the first step and
  preselected from `?type=SALE|RENTAL`) in the tenant's currency (`NdMandateClient` → `POST /v1/mandates`), then
  shows the confirmation while a `SubmittedMandate` is in the session. Its contact step asks the same required
  *Nationalité*, hint and error summary as *Trouver un bien*'s (#448), and the review's contact lines list it after the
  name. A 400 `EMAIL_ADDRESS_INVALID` at the review
  comes back to the contact step, the e-mail field flagged with « Cette adresse email n'est pas valide. » and every
  answer kept; any other refusal keeps *Envoi impossible pour le moment.* `GET /offer-property` without a `step` is the
  entry point and starts a new run, dropping the session's `PendingListing` and `SubmittedMandate` like *Trouver un
  bien*. A rental's terms step asks *Durée du bail* after the deposit, required, 1 to 12 months (`RentalTerms`, the
  same rule and error as *Trouver un bien*), sent as `leaseTerm` (#445). A sale has a one-off price
  (`PeriodicityType.NONE`, at least 1 000 000 FCFA), no advance nor deposit nor lease term (`null`),
  *Terrain* offered under both usages and no *Chambre*; a sold *Terrain* requires its surface, and a sale offers the
  optional *Document de propriété* (*Titre foncier*, *Plan de bornage*, *Certificat de propriété*, several or none)
  whatever its type; a residential sale asks its furniture. The seller shows its implied price per m² for a *Terrain*
  (per unit for an *Immeuble*) as the surface / unités are typed — display only, never sent
  nor stored. `availableFrom` must be between today and 365 days later, in the tenant's time zone (`Clock`, so a
  saved date can expire). The header's *Quitter* and the confirmation's CTA go to `{publicPortalUrl}/owner` for a
  rental, `{publicPortalUrl}/owner/sell` for a sale (none without a `publicPortalUrl`). Without JS every step posts;
  `src/main/assets/js/offer-property.js` only enhances (city / neighbourhood over `/locations` — slim-select, or
  the native selects when it is off or unavailable (#406), one single neighbourhood select on the native path;
  "150 000", the project's texts, questions of the type and of the project, the documents, the price per m², E.164
  WhatsApp), mirroring `OfferPropertyRules`. A building sold as a whole keeps six steps too: *Immeuble* is offered
  under *Commercial* on a sale only (never for rent), its features step requires its *Étages* and *Unités* and asks no
  parking, the amenities step leaves, and *Précédent* follows that branch. Prototype:
  `src/main/html/v2/offer-property.html` (approved 2026-11-22).
- KYC is `KycController` (`ui/kyc/`), one page (`templates/kyc.html`), reached from the Espace agent's banner. Wizard steps `front` →
  `back` → `selfie` → `review`: `GET /kyc?step=…` shows a step (never past the first photo the case lacks) and
  `POST /kyc/{step}` uploads that photo straight to the agent's PENDING_VERIFICATION case (`NdKycClient`), so the case is the
  state and the session holds no photos; `POST /kyc/review` submits it. The party is found by looking up the
  signed-in user (`CurrentParty` → `GET /v1/users/{id}`) and taking its newest case (`GET /v1/kyc/cases`, newest
  first). Once the case is no longer PENDING_VERIFICATION the page is a status view (`?step=confirmation` right after
  submitting); `POST /kyc/restart` opens a new case after a rejection. A user with no party is signed out (`SignInRequiredException`).
  Photos are sniffed with Tika (`tika-core`) and capped at 5 Mo (`KycUploadErrorHandler` catches the multipart
  limit). `src/main/assets/js/kyc.js` only enhances (shrinks photos, in-page selfie camera); every step posts without it.
  **Direct upload** (#205): `kyc.html` loads `direct-upload.js` before `kyc.js`; on *Suivant*, `kyc.js` sends the shrunk
  photo (or the selfie) through `POST /kyc/{step}/presign` → PUT → `POST /kyc/{step}/attach` (JSON proxies to
  ndopify-server, 502 when it fails; like the form post, they open a case when the agent has none or a cancelled
  one, and answer 409 once it is submitted or when the step is ahead of the first missing photo; *Suivant* stays
  inactive meanwhile and the photo can't be changed; `direct-upload.js` aborts a stalled call, which falls back), clears the input and
  submits the form, which moves on as for a photo the case already has. Any failure (local storage: no url, a failed
  PUT or attach) posts the photo with the form: the multipart upload above stays the fallback, and the path without JS.
- Login redirects to `/`, the *Espace agent* (`HomeController`, `ui/home/`, `templates/index.html`), whatever the
  KYC status: an agent who isn't `VERIFIED` gets a banner linking to `/kyc`, worded after its newest case (documents
  to send, under review, rejected), since the party's status only changes on verification. Its profile section only
  invites the agent to add its photo or biography while one is missing (`photoMissing` / `biographyMissing`), or
  confirms a save: the agent doesn't need to see its own profile on each visit. The signed-in agent is `CurrentAgent`
  (`GET /v1/agents/me`: the server resolves the agent from the token): agent and party ids always come from the token,
  never from a form, since ndopify-server doesn't check who updates an agent. The profile pages (`ProfileController`,
  `ui/profile/`) are open whatever the KYC
  status: `GET|POST /profile` (`templates/profile/edit.html`, `POST /v1/agents/{id}`; the name isn't editable, the party's e-mail is shown read-only until changing it checks ownership of both addresses) and
  `GET|POST /profile/photo` (`templates/profile/photo.html`, sniffed with Tika, 5 Mo, sent to `POST
  /v1/parties/{id}/photo`). Both go back to `/` with a `saved` flash attribute. With JS, the photo goes straight to
  the storage: `POST /profile/photo/presign` → PUT → `POST /profile/photo/attach` (JSON proxies, the party taken from
  `CurrentAgent`, ndopify-server's status and, for attach, its error body; a 401 — never the sign-out redirect, which
  `fetch` would follow to a 200 — without a signed-in agent; `direct-upload.js` also takes a redirected answer, ex: the
  login redirect of an expired session, for a failure), then `GET /profile/photo/saved` sets the
  same flash and redirects to `/`; the multipart post stays the no-JS / local storage / failure path.
  `join.js` and `kyc.js` enhance them (`data-page` `profile-edit` / `profile-photo`); on `profile-edit` the sector is
  the join wizard's (`window.NdUtil.locations`: slim-select, or the native multiple select when it is off or
  unavailable, #406); on `profile-photo` only,
  `kyc.js` first centre-crops the photo and shrinks it to a 400 px square (`PROFILE_SIDE`, white-filled, never
  enlarged), then its `initDirectUpload` submit handler sends it through `direct-upload.js` (loaded by
  `profile/photo.html`) and posts the form when it resolves false; the KYC wizard uploads directly too, through its own
  `initKycDirectUpload`, and its steps keep their shape capped at 2000 px (`MAX_SIDE`). `SectorValidator`
  (`ui/location/`) is the city/neighbourhood check shared with the join wizard.
  A VERIFIED agent's Espace agent also lists the mandates offered to it (*Mandats proposés*): `HomeController` reads
  its PENDING assignments (`NdAssignmentClient` → `GET /v1/assignments?agent-id=&status=PENDING`, leaving out those
  past `expiresAt`), their mandates in one search (`GET /v1/mandates?offered-to=`, skipped without offer; an offer
  whose mandate isn't returned is left out, a failure is the section's "unavailable"), turned into `Mandate`s by
  `ui/mandate/MandateSummaries` for the labels, and the location names in one lookup, into `AssignmentView`s (`AssignmentViews`): no customer
  data (no id, no comments, never the nationality) before acceptance; the one customer attribute is the *Expat* badge
  (#448, `AssignmentView.expat` from `MandateSummary.expat`), on the left of the card's CTA row (`.assignment__cta`,
  outside `[data-actions]`, so it stays while the decline confirmation is open). `AssignmentController` posts `POST /assignments/{id}/accept|decline`:
  accepting reads `GET /v1/assignments/{id}` for its `mandateId`, accepts, and redirects to `/mandates/{mandateId}`
  with the mandate page's `outcome=accepted`; a failed read (403/404/409 → `closed`, else `error`) or a missing
  mandate id does not accept the offer. Declining goes back to `/#assignments-title` with `assignment=declined`; the
  `assignment` vocabulary is `declined`, `closed` (403/404/409) and `error`. ndopify-server checks the caller is the
  offer's agent. Without any offer (nor an outcome or "unavailable"
  to show) the section isn't rendered at all. Without JS, "Refuser" opens the confirmation via
  `GET /?decline={id}`; `src/main/assets/js/home.js` does it in place and counts the deadline down. The mandate labels
  are shared with the find-property review in `ui/mandate/MandateLabels`. The page opens with the triage header
  (`todayLabel`, `offerCount`, `urgentOfferCount`, `requestedCount`, `todayCount`, `todayHref`): the visible *Espace
  agent* title, the agent's day and links to the sections; `todayCount` includes the hosted visits, and `todayHref`
  points at their block when none of the agent's own visits is today. Offers are sorted by `expiresAt`;
  `AssignmentView.urgent` marks the under-15-minute ones, and only the first Accept is a primary button.
- The Telegram connection page is `TelegramController` (`ui/telegram/`, `templates/telegram.html`): `GET /telegram`
  explains the three steps and shows whether the agent's chat is linked. The connection link is **e-mailed only** — the
  page never shows the token, a code nor the account's e-mail address: `POST /telegram/link` asks ndopify-server for a
  link (`NdAgentClient.requestTelegramLink`), confirms *Lien envoyé* and demotes step 1 to *Recevoir un nouveau lien*
  for the token's TTL (`ndopify.telegram.token-ttl-minutes`, kept in the session behind the flash); a 409
  `AGENT_TELEGRAM_ALREADY_CONNECTED` says so, every other failure *L'envoi du lien a échoué…*. A connected agent sees
  the link and *Déconnecter Telegram*; `GET /telegram?disconnect=1` opens the confirmation without changing anything
  (ignored when not connected), and `POST /telegram/disconnect` removes the link (`NdAgentClient.disconnectTelegram`,
  `DELETE /v1/agents/me/telegram`), coming back with *Telegram déconnecté…* or the generic failure. Both actions are
  post-redirect-get back to `/telegram`; the page works without JavaScript. Prototype: `src/main/html/v2/telegram.html`
  (approved 2026-11-28).
- A VERIFIED agent's Espace agent also lists its mandates in progress (*Mes mandats*): `HomeController` reads
  `GET /v1/mandates?agent-id=&status=ASSIGNED&status=PENDING_APPROVAL&status=APPROVED` (search order, capped at 20),
  one call for every card, then the approved searches' activity in one
  `GET /v1/mandates/stats?mandate-id=&mandate-id=` (`NdMandateClient.stats`, skipped without such a card; a failure
  leaves the line out); the location names of offers and mandates come in one lookup. A landlord's signed mandate
  (`MandateRules.listed`) also gets its listing's line (`ListingViews.line` → `ListingLineView`: "Annonce" linking to
  the listing and its tag ("Publiée le …" in the tenant's `dateFormat`), or "À créer" linking to the mandate; no
  number, so that it fits one line on a phone): their listings come in one
  `GET /v1/listings?mandate-id=&mandate-id=&agent-id=` (`NdListingClient.searchByMandates`, skipped without such a
  mandate; a failure leaves the line out). A published listing's card also shows its activity ("2 personnes
  intéressées · 3 visites", `ListingStatsView`): how many clients accepted it and its visits, in one
  `GET /v1/listings/stats?listing-id=&listing-id=` (`NdListingClient.stats`, skipped without a published listing; a
  failure leaves the line out; zeros included). The
  summaries have no `errorCodes`, so a listing sent back to fix is "Brouillon" on the
  card, "À corriger" on the mandate page. Cards are `MandateCards` → `MandateCardView`; statuses, tags, party
  wording ("le client" / "le bailleur", after `mandateType`) and dates are `ui/mandate/MandateRules`; the card has no
  next step. Each card opens the mandate page, `MandateController` (`ui/mandate/`,
  `templates/mandate.html`): `GET /mandates/{id}` (`MandateViews` → `MandateView`: steps, panel of the status,
  contact from `GET /v1/customers/{id}`, criteria, "accepté le" from the ACCEPTED assignment); only the mandate
  itself is required (contract, customer, offer or names failing just leave their lines out), and a status outside
  `MandateRules.SHOWN` or a 404 is the locked view. The cancel action is post-redirect-get back to the page with an
  `outcome` flash attribute (`cancelled`, `changed` for a 404/409 or a mandate that moved on, `error`), worded by the
  controller: `POST /mandates/{id}/cancel`. Accepting an offer on the Espace agent also lands here with `accepted`, the
  confirmation that the agent calls the customer, naming the party through `MandateRules.PartyWords` (never a
  hard-coded *Le client*). The close action has its own page (see below); the cancel form opens
  without JS via `GET /mandates/{id}?end=cancel` (ignored when the button wouldn't show) and comes back with its
  errors. Sending the contract has its own page too (`GET|POST /mandates/{id}/contract`,
  `MandateContractController`, `templates/mandate/contract.html`, `MandateContractForm` / `MandateContractRules`),
  reached from the mandate page's *Termes du contrat* heading, *Envoyer au client* (ASSIGNED) / *Renvoyer*
  (PENDING_APPROVAL): the agent confirms *Durée du mandat* (1–12,
  default 6; a contract set through the API outside that range keeps its own value as an extra option), a *Commission*
  on every mandate (1–20 % with two decimals, in % of the sale price or of the total rent of the lease actually signed,
  default 5 for a sale and 8,33 for a rental, suffix `% du prix` / `% du loyer total` and hint per type) and *Frais de
  visite* (0 = none, in the tenant's currency), pre-filled from the current contract — never the defaults when the
  contract exists but can't be read — then submits `RequestMandateApprovalRequest`; its outcomes are `sent` /
  `resent`, `changed` (403/404/409), `email-conflict` for the 409 `CONTRACT_PARTY_MEMBERSHIP_CONFLICT` (the customer's
  e-mail is another account's) and `error`. Every outcome lands on the mandate page, worded by `MandateOutcomes`
  (`sent` / `resent` success, `email-conflict` and `error`, `changed` for a 403 / 404 / 409 or a form posted on a
  mandate gone or no longer sendable); the contract page shows no flash of its own, and a mandate that isn't ASSIGNED /
  PENDING_APPROVAL redirects to its page.
  It works without JS. #447: above the form, the read-only *Ce que le client signera* (`MandateContractPreviews` →
  `ContractPreviewView`, the model's `preview`) restates what the contract prints of the mandate: an identity line
  (property type · city — neighbourhoods · the customer's name, each part left out when it can't be read), then the
  terms with the labels, order and full amounts (web-core's `TenantFormatter.money`, never `compactMoney`) of
  ndopify-server's four templates (`mandate/contract/search.mjml`, `listing.mjml`, `search_sale.mjml`,
  `listing_sale.mjml`, values from `MandateContractGenerator`) — a sale its price alone, a rental (any listing type
  but SALE) its rent and periodicity, *Caution*, *Avance sur loyer*, *Durée du bail*, *Préavis*, then *Emménagement
  souhaité* (search) or *Disponible à partir du* (listing); an unset term has no row, except a rental's missing lease
  term (*non précisée* and the hint that the commission can't be estimated). **A change to those templates or to the
  generator must change `MandateContractPreviews` too.** Its *Modifier le mandat* opens the unchanged edit page, with
  on PENDING_APPROVAL the one-line warning that saving cancels the sent contract. Under the commission, *Soit environ 12,5M FCFA (sur 250M FCFA).*: the rate in money on the
  base `MandateContractRules.base` mirrors from ndopify-server's `CoBrokerageEstimates.base` (a sale's price, a
  rental's rent × its lease term), rendered with the form's rate (`MandateContractRules.estimate`, compact amounts),
  not rendered without a base, hidden for an invalid rate, and updated by `mandate.js` as the rate is typed (display
  only, never sent). The mandate page's *Termes du contrat* section is always visible: on an ASSIGNED mandate with no
  contract it previews `MandateContractRules.prefill`'s defaults (6 mois, 5 % on a sale / 8,33 % on a rental of the
  mandate's base, aucun frais de visite) with the note *Valeurs par défaut : vous pourrez les ajuster juste avant
  l'envoi.*; once a contract exists it shows the duration, a
  commission row in the co-brokerage's format, the rate then its compact amount on `MandateContractRules.base`
  (`7 % — 17,5M FCFA`; without a base, worded for the type: `7 % du prix de vente`, or `8,33 % du loyer total sur la
  durée du bail signé` on a rental; no row when there is no rate), with an amount its note under it in the
  co-brokerage hint's blue `.hint` block (`MandateView.commissionHint`: *Estimée sur le prix du mandat ; le montant
  définitif dépend de la vente.* / *Estimée sur 12 mois de loyer ; le montant définitif dépend du bail signé.*, then
  *Calculée sur …* once the mandate has a final price) and the fee (`Aucun frais de visite` when 0), then *Signé le* /
  *Valable jusqu'au* once signed. Its one action, *Envoyer au client* / *Renvoyer* (`<a data-send-link>`), sits on the
  heading's line as a `btn--secondary btn--compact` link to the contract page; *Modifier le mandat* is a
  `.page-toolbar` action opposite *Retour à l'espace agent* (editable statuses only); the *Co-courtage* *Modifier*
  uses the same light-blue compact style. An ended mandate with no contract says *Le contrat n'a pas été envoyé.*;
  a contract that can't be read says *Les termes du contrat ne peuvent pas être affichés pour le moment.* and never
  the defaults. "Envoyé le" is the
  contract's `signatureRequestedAt` (`MandateRules.requestedAt`), and the
  days given to sign are its deadline less that date (`MandateRules.signatureTtlDays`): partner-central has no TTL
  setting of its own, so it can't drift from ndopify-server's `ndopify.contract.signature.ttl-days`.
  **Co-courtage** (#427, #525) is its own section, on a **LISTING mandate only**, right after the customer's contact
  card and above the progress: the mandate's share of its own commission a co-broking agent earns
  (`GET /v1/mandates/{id}/co-brokerage`, `MandateController`'s secondary read — failing, no section), the row's parts — the share, the estimate and the base
  it was computed on (`CoBrokerageLabels.parts`: compact amounts, the base in parentheses — `50 % — 6,25M FCFA
  (sur 250M FCFA)`), the share alone without an estimate — each emphasised as the prototype does
  (`CoBrokerageView.parts`). The section carries no hint of its own: *Termes du contrat*'s commission hint already
  words what the estimate is computed on. #440: once the mandate's listing is published (`Listing.publishedAt`, so
  PUBLISHED, SOLD and RENTED alike), the section is frozen — no *Modifier* link, the share and its estimate still read
  (a CLOSED / CANCELLED mandate keeps its existing read-only state). #525: a SEARCH mandate has no co-brokerage share
  to set (its share is never consumed): its page renders no section and no *Modifier*, and `MandateController` makes
  no `GET /v1/mandates/{id}/co-brokerage` call for it (the server would answer 400 `MANDATE_NOT_LISTING`); a direct
  `GET|POST /mandates/{id}/co-brokerage` on a SEARCH mandate redirects to its mandate page with no form, no write and
  no flash. The form page itself is unchanged for a LISTING mandate. The
  *Modifier* link only while the mandate is ACTIVE and its listing unpublished (`CoBrokerageView.editable`), to
  `GET|POST /mandates/{id}/co-brokerage` (`MandateCoBrokerageController`, `templates/mandate/co-brokerage.html`,
  `MandateCoBrokerageForm` /
  `MandateCoBrokerageRules`): one whole-share field (0..50, 50 by default, one French error, every answer kept, no
  script), posted to ndopify-server's own co-brokerage action — never the mandate's update, which would cancel a
  contract out for signature — then back to the mandate page with the `coBrokerage` flash (`saved` → « Co-courtage
  enregistré. », `changed` / `error`). #440: above the field the page repeats the current offer (the share, the compact
  amount and the base in parentheses, `CoBrokerageLabels.parts`) and one sentence naming where the share applies — a
  sale's final transaction price, or a rental's total rent over the rental's duration; the share alone without an
  estimate. A direct URL on a frozen mandate (or a failed listing read) goes back to the mandate page. As the agent
  types a whole 0..50, the page previews the new estimate (`current amount × typed share ÷ current share`, from the
  server's current offer, never a recomputed commission rate): the saved line never changes, it is hidden for an empty
  or invalid value, and it shows the typed share alone with a 0 share or no amount — `mandate.js`'s enhancement, so
  the no-script page still reads the saved offer. A closed or
  cancelled mandate keeps the section read-only. The share is never
  part of the contract's terms nor of the send page. The edit page (`GET|POST /mandates/{id}/edit`, `templates/mandate/edit.html`,
  `MandateEditForm` / `MandateEditRules`) is only for `MandateRules.EDITABLE` statuses (ASSIGNED, PENDING_APPROVAL),
  re-checked on POST (ndopify-server's update also refuses a signed or closed mandate: 409 `MANDATE_ALREADY_APPROVED` /
  `MANDATE_ALREADY_CLOSED`, shown as `changed`). Saving a PENDING_APPROVAL mandate cancels its contract and puts it back
  to ASSIGNED (server side): the outcome is `saved-unsent`, the agent sends it again. It posts the mandate's `version` it was
  loaded with (hidden field), and a 409 `MANDATE_VERSION_CONFLICT` shows the form again with the agent's answers, now
  based on the new version (the profile page does the same with `AGENT_VERSION_CONFLICT`); the city can't change, the
  neighbourhoods are checked by `SectorValidator`, and the rest by `FindPropertyRules` (the only validation a mandate
  gets). A building sale's edit page asks its *Étages* and *Unités* (both rendered so a type change to *Immeuble*
  reveals them, hidden otherwise) and drops its rooms, parkings and amenities group. The page asks the one rule set's
  questions (`FindPropertyRules`), shows a sale's *Document de propriété* / *Documents exigés* (pre-filled, optional)
  and the sale's rate under the price (per m² for a *Terrain*, per unit for an *Immeuble*); a question it doesn't show
  keeps the mandate's stored answer, and a stored rental land or building keeps its type and answers while it stays
  checked. A rental's budget group (search or listing) also asks its *Durée du bail*, required, 1 to 12 months
  (`RentalTerms`, #445): a rental mandate created without one can't be saved until the agent picks it, and the error
  opens the group; a sale never shows it and sends its stored value. The other rental terms (deposit, advance,
  availability, notice) travel unchanged. The mandate page lists a rental's *Durée du bail* among its visible criteria,
  right after the date. The edit page's last folded group is *Nationalité* (#448, `id="nationality-group"`): the
  wizards' list (`Nationalities`), preselected, with *Non renseignée* as an option only while the mandate has none
  (kept, it sends null, which ndopify-server reads as "keep"; a nationality is corrected, never cleared), the hint « La
  correction ne vaut que pour ce mandat. », and a hand-edited unknown code as the group's error; it changes this mandate
  only, never the customer's other mandates. The customer's contact block (`.contact-card`) is unboxed: role ("Client" /
  "Bailleur"), full name, "à appeler" when the mandate has a call window, the number as a `tel:` link with a compact
  WhatsApp button beside it, the e-mail as a `mailto:` link, then *Nationalité : Cameroun* (`MandateView.nationality`,
  *Non renseignée* without one) with the *Expat* badge (`status-tag--profile`) when ndopify-server's `Mandate.expat`
  says so — never recomputed here, never in the mandate header; the line hides with the card. The card has no
  *Modifier* link: the nationality is corrected through the page's *Modifier le mandat* (the edit page's *Nationalité*
  group; `mandate.js` still opens it on `#nationality-group`); the customer's names, e-mail and number still
  change only through the customer (`POST /v1/mandates/{id}/customer`), so an agent who spots a typo can only ask it.
  `src/main/assets/js/mandate.js` only enhances the mandate and its edit page (`data-page` `mandate` / `mandate-edit`):
  the edit page's neighbourhoods are a native multiple select (`size="5"`, at most 3, the read-only city fixed by
  `data-city-id`) enhanced by slim-select unless it is off or unavailable (#406, `window.NdUtil.locations`).
  A match's visit is one compact row (`fragments/visit-detail.html`'s compact mode, the proposal cards keeping their
  state wording): the tenant-formatted date/time (`whenLabel`), then the medium (`type`: *Sur place* / *Visite vidéo*)
  at 13 px, the requested visit's timer under it, and the action at the right (*Confirmer la visite* while
  `REQUESTED`, *Voir la visite* after) in the light blue secondary style.
  When a signed search has an ACCEPTED match without an open visit
  (`MatchView.schedulable`), that match's card shows the same grey box — *Aucune visite planifiée* and a light blue
  *Planifier une visite* — opening the schedule page (`GET /mandates/{id}/visits?match={matchId}`,
  `MandateVisitController`, `mandate/visit.html`) with that property preselected; the contact block carries no action,
  and the page falls back to the first accepted property when the parameter is absent or unknown. The page asks the day
  and the time (the same `VisitSlots` as the visit page) and the type (`Sur place` / `Visite vidéo`).
  `POST /mandates/{id}/visits` validates (`MandateVisitRules`) and books through
  `NdVisitClient.createForMatch`, then returns to `/mandates/{id}#contact-title` with the `visitOutcome` flash:
  `scheduled`, `invalid-slot` (400 `VISIT_INVALID_SLOT`), `whatsapp-missing` (409 `VISIT_WHATSAPP_MISSING`), `changed`
  (403/404/409) or `error`. The page has no script and works without JS; the match's card then only carries the
  resulting visit, and the contact block's WhatsApp button is unchanged. ndopify-server
  checks ownership (see the mandate domain in `modules/ndopify-server/CLAUDE.md`): another agent's mandate is a 403, which the page shows as the locked view
  (and an action as `changed`, like a 404/409). A 403 / 404 from ndopify-server that no page catches goes to
  `HttpClientErrorHandler` (`ui/layout/`), which answers the same status so that Spring Boot renders
  `templates/error/403.html` / `404.html` (also used for unknown URLs). These pages have no account menu: the signed-in
  agent isn't known in Spring Boot's error controller.
- A LISTING mandate's **owner verification** (#298) is the page's *Vérification du propriétaire* section
  (`fragments/mandate-ownership.html`, `ownershipSection` from `MandateOwnershipViews.section`), immediately before the
  Documents section: the verdict `GET /v1/mandates/{id}/ownership` (#297) worded, never re-derived from the documents.
  `NdMandateClient.ownership` reads it with the page's other reads (parallel, joined at the end) only on a LISTING
  mandate in `MandateRules.ACTIVE`; a SEARCH mandate and a CLOSED / CANCELLED one make no call and render no section.
  The status pill reads *Vérifié* (`VERIFIED`) or *Non vérifié* (`FAILED`), never *En cours*: `PENDING` has none. `PENDING`
  with a missing piece is a warning block, *Pièces manquantes*, one line per missing piece (`OWNERSHIP_ID_MISSING` /
  `OWNERSHIP_DOCUMENT_MISSING`, the generic line for another code), with no action of its own (the intro's Documents
  link and the Documents section's *Ajouter un document* are the way to fix it); with no reason it is an info block,
  *Vérification du propriétaire en cours*, with the reading-in-progress sentence and *Voir les documents*. Both link to
  `#documents-title`. `VERIFIED` states that a verified
  owner is what allows publication (#299) and links `/listings/{id}` when the mandate's listing exists (no dead link
  otherwise); `FAILED` shows one sentence per reason — the piece in bold (*La pièce d'identité* for `OWNERSHIP_ID_*`,
  *Le document de propriété* for `OWNERSHIP_DOCUMENT_*`, *Le titre* for a city mismatch, *Un document* for an unknown
  code) and its cause — a `*_MISSING` code reads *n'a pas encore été ajouté(e)*, never *n'a pas pu être vérifié(e)*,
  which named a piece the agent never uploaded — with no per-reason action, instruction list or button: the intro sentence *À partir des pièces
  de la section Documents.* (the link) is the section's one way to the fix. The verdict carries no date and no document, so the section shows neither a date nor a document's id,
  type, title, page, path or storage URL. #376 adds the verdict's city comparison — `UNRESOLVED` is a neutral `.hint`
  under the state's block (whatever the status) with *Ville du mandat* / *Localité du titre*, *Localité du titre
  inconnue : vérifiez que le titre et le mandat désignent le même bien.* and
  *Vérifier le titre dans Documents* (to `#documents-title`); a blank place reads *non précisée*, both blank hide it;
  `MISMATCH` is the `OWNERSHIP_PROPERTY_MISMATCH` reason with the two places inside *Le titre désigne un bien à …*;
  `MATCH` and `UNKNOWN` show nothing. Those two places are the section's only property data: no document id, type,
  title, page, path, URL or other extracted value. A failed read (5xx, network, 403/404) or an `UNKNOWN` status only
  makes the section say *Vérification indisponible*; every other section renders as before. No script: every state is
  server-rendered. #377 adds the overridden `VERIFIED` state: the pill reads *Vérifiée par Ndopify* (success), the
  intro drops its *à partir des pièces de la section Documents* clause, and the success block reads *Par Ndopify,
  après examen : l'annonce peut être publiée.* in place of the publication hint — never that the documents passed; the
  listing link is unchanged, and it shows no reason, date, admin identity nor admin reason
  (the verdict carries `overridden` only). The non-overridden state reads as today.
  `src/main/assets/css/ownership.css` (after `document.css` in `build-assets.mjs`) lays it out.
  Prototype: `src/main/html/v2/mandate.html` (approved 2026-11-27).
- An offer is a draft A makes from an **ACCEPTED match** of an APPROVED SEARCH mandate (PRD-001 decision 13). The
  mandate page's *Offres* section (`fragments/mandate-offers.html`, `offerSection` from `MandateOfferViews.section`)
  sits before *Biens correspondants*, only for `MatchRules.matched`: every offer newest first, its number and short
  price linked to `/offers/{id}`, its badge (*Brouillon*, `neutral`), its date and the property's label, place and
  listing link; its own empty state and its *Offres indisponibles* state. It has no *Faire une offre* of its own. The
  accepted match's card carries the property's offer box from `MatchOffers` (`MatchOfferViews.byMatch`, keyed by the
  offer's `matchId`): each offer line starts with the decorative offer icon (`fragments/icon :: offer`), the filled
  one then its linked number and badge, or *Aucune offre* and *Faire une offre* to
  `/mandates/{id}/offers/new?match={matchId}`; a non-ACCEPTED match has no box. The offers are one secondary read:
  failing, the section says it is unavailable and the match cards are not rendered at all (an error is not *Aucune
  offre*), while the rest of the page stays usable. `OfferController` (`ui/offer/`, `templates/offer/form.html` and
  `show.html`) serves `GET|POST /mandates/{id}/offers`, `GET /offers/{id}` (+ `?delete=1`), `GET|POST
  /mandates/{id}/offers/{offerId}` and `POST /offers/{id}/delete`. The form is opened from the accepted match and its
  property is that match's listing, fixed (no picker, no hint: DESIGN.md *Field hints*); the terms are prefilled from
  the listing through `OfferRules.forListing`, the *Documents* fieldset lists the mandate's `EXTRACTED` non-identity
  ones (`MandateDocumentRules.IDENTITY`), and the form's field errors are `OfferRules.errors`, with the server's 400 mapped
  back by `OfferRules.serverError`. The three locked views are *Ce bien n'est pas accepté*, *Le mandat n'est pas
  actif* and *Ce bien n'est plus publié*; a second offer on the mandate × listing opens the conflict view pointing at
  the existing draft. A draft page shows its number, *Brouillon*, the fixed property, its terms and document figures,
  its panel saying the state in one sentence with *Modifier* and *Envoyer au client*; *Supprimer le brouillon* is
  the page's last section (DESIGN.md *Danger zone (placement)*, reusing `home.css`'s `.mandate-close`), where
  `?delete=1` opens the server-rendered POST confirmation with a `btn--danger` submit, then back to the mandate with the `offerDeleted` flash (worded by
  `MandateController.OFFER_DELETED`). `src/main/assets/css/offers.css` (after `document` in `build-assets.mjs`) holds
  the thread, the offer box's wrapping at 390 px and the form/document rules, all tokens; `mandate.js`'s
  `offer-form` page script counts the comment and stops a double submit, and every page posts without it. Prototypes:
  `src/main/html/v2/mandate.html`, `offer/new.html`, `offer/show.html` (approved 2026-12-05).
- #515 sends and withdraws an offer. `?send=1` opens the in-panel confirmation (its deadline is now plus
  `ndopify.offer.buyer.ttl-days`, a mirror of the server's key, date only) posting `POST /offers/{id}/send` with the
  draft's `version`: `sent`, or the 409 codes mapped by `OfferController.SEND_OUTCOMES` (`send-changed`,
  `already-sent`, and the three blocked views `send-unpublished` / `send-match` / `send-mandate` that replace the
  draft's actions under *Offre non envoyée*); 403/404 go back to the page, anything else is `error`. `?withdraw=1`
  opens the danger zone's POST `/offers/{id}/withdraw` (`withdrawn`, a 409 is `changed`), offered only for
  `BUYER_SIGNED` or an `AWAITING_BUYER` offer before its deadline (`OfferViews.of`, with an injected `Clock`). Tags
  (`OfferRules.tag`): *Attente client* / *Retirée* `neutral`, *À transmettre* / *Refusée par votre client* /
  *Expirée* `warning`. Only the mandate's own agent acts (`actor`): an admin reads the page with no button.
  `OfferRules.open` (DRAFT, AWAITING_BUYER, BUYER_SIGNED) drives the match card: `MatchOfferViews.byMatch` keeps the
  newest offer per match, and a closed one gets *Faire une offre* back (the closed page's *Faire une nouvelle offre*
  goes to the same form). The thread's date lines use the summary's `modifiedAt` (it has no sent or decision date).
- A mandate's **documents** (`MandateDocumentController`, `ui/document/`, `templates/mandate/document-new.html` and
  `templates/mandate/document.html`) are the *Documents* section of the mandate page and a document's own page, on a
  LISTING and a SEARCH mandate alike, for every `MandateRules.SHOWN` status. The section (`fragments/mandate-documents.html`,
  `documentSection` from `MandateDocumentViews.section`) sits after *Biens correspondants* and before the criteria:
  its documents newest first, each row a link to its page — the type, the agent's title under it only when it differs
  from the type's name, the status pill (*Reçu* `UPLOADED`, *En cours d'analyse* `EXTRACTING`, *Analysé* `EXTRACTED`,
  *À corriger* `FAILED`) and *Ajouté le 25 nov. 2026 · 2 pages* (tenant `dateFormat` through `TenantFormatter`); an
  `expiresAt` before the tenant's today adds the *Expirée* pill beside the status, since the status doesn't say it
  (`MandateDocumentViews.section` takes the page's `today`); the number of documents opens the intro — *2 documents sur
  5. Identité et propriété du vendeur, jamais publiés.* (the singular *1 document sur 5.*, the empty state *0 document
  sur 5.*) — and at 5 the section hides *Ajouter un document* and shows *Un mandat peut avoir 5 documents au plus.*
  instead, the intro dropping its count lead; an unavailable list also drops the lead (the count isn't known); with
  none, its hint says what to add for a landlord's listing or a client's search; failing to load, only the section says
  so. *Ajouter un document* (`btn btn--secondary btn--compact`) opens `/mandates/{id}/documents/new`
  (`GET|POST /mandates/{id}/documents`, multipart `type`, `title`, `files`): the type picker is a native select whose
  first optgroup is the mandate's suggested types (*MandateDocumentLabels.suggested*, LISTING identity and ownership,
  SEARCH identity and financing) then *Autres types* (*others*, `OTHER` last), the title is optional (blank: the type's
  French name, a server rule, 100 characters at most) and the pages are JPEG, PNG, WEBP or PDF, 5 Mo per file, 10 files
  at most — a PDF is never presigned: ndopify-server renders each of its pages to a JPEG at the PDF's place in the
  order and keeps no PDF (see ndopify-server's *Documents*), so an add holding one posts the whole multipart form.
  `spring.servlet.multipart` keeps 10 MB per file and goes to 55 MB per request, and `KycUploadErrorHandler` sends a
  request over them back to `?error=too-large`. A document's page is `/mandates/{id}/documents/{documentId}`: **no
  image** of a page on that page (no gallery, thumbnail nor size, never a page `path` nor a storage URL), its type,
  title, status and one *Ajouté le …*, then its pages in order (*Page 1*…), each with a *Voir* link to the page's
  viewer (`/mandates/{id}/documents/{documentId}/pages/{pageId}`, same tab,
  `templates/mandate/document-preview.html`): a one-line bar whose whole left side links back to the document page at
  `#pages-title` — the arrow and the document's title, a visually hidden *— retour au document* completing the link's
  name — and the rank *Page N sur M* at its right, the image below; no header, no account menu, no JavaScript. The
  viewer's image is this app's preview route
  (`/mandates/{id}/documents/{documentId}/pages/{pageId}/preview`): the signed-in agent's route forwards the
  token to ndopify-server and streams the watermarked JPEG (`image/jpeg`, `Content-Disposition: inline;
  filename="mandat-<id>-page-<n>.jpg"`, `Cache-Control: private, max-age=300`, `X-Content-Type-Options: nosniff`); a
  copied URL opens nothing without the agent's session (sign-in redirect), ndopify-server's 403/404 keep their status,
  and its 5xx or an unreachable server is a 502. Above the pages, *Données lues* (`reading`, built by
  `MandateDocumentReadingViews.of` and rendered by the server) shows what the AI read (#331): one row per `fields`
  value in the server's order, its French label from `messages.properties` by key (`document.field.<key>`; an unknown
  key reads *Autre donnée*, so a new server field needs one line there and no Kotlin change) and its value by kind
  (`DocumentFieldValues`: dates in the tenant's `dateFormat`, `payMonth` as "Octobre 2026", amounts short with the
  document's currency — `currency` is the amounts' unit, never a row —, `•••• 0123`, "1 200 m²", `Solde` / `Attesté`);
  a value it can't parse reads as sent, a null or blank one has no row, and no confidence nor JSON is shown. An
  `UPLOADED` / `EXTRACTING` document shows a hint that the reading happens on its own, an `EXTRACTED` one without a
  field says no data was read, and a `FAILED` one shows one instruction per `problemCodes` code in the server's order
  (`document.problem.<code>`, an unknown code the generic one) under the one neutral heading *Ce document n'a pas pu être
  vérifié* (true for every code: `DOCUMENT_INVALID` joins the instructions, `DOCUMENT_UNREADABLE` keeps its reading
  wording). An `expiresAt` before the tenant's today (computed on
  every read with `TenantFormatter.today`; a piece expiring today is still valid) adds the notice *Pièce expirée le …*
  and its way out — replace its pages, or delete it — the same whether the piece was already expired when the AI read it
  (`DOCUMENT_EXPIRED` is that warning, never an instruction) or has expired since, and none on a
  CLOSED / CANCELLED mandate, which keeps the whole section readable. No re-analysis and no field correction: replacing
  a page is what sends the document back through the reading. Then a folded *Remplacer* form (multipart `file`,
  `?replaceError=size&page={pageId}` after a multipart
  limit), then *Renommer* (the posted `version`; a 409 `MANDATE_DOCUMENT_VERSION_CONFLICT` shows the current title and
  the "changed" panel) and *Supprimer le document* (`?delete=1` opens the confirmation without JS, in place with it).
  Writes only while `MandateRules.ACTIVE`; a CLOSED / CANCELLED mandate keeps the documents and their pages read-only
  (*Voir* only). Everything else ndopify-server refuses because the page was stale (403, 404, 409) goes back to the
  mandate page with the `documentOutcome=changed` flash; the add and the delete flash `added` / `deleted` (+
  `documentTitle`) there, the rename and the replacement `outcome=renamed|replaced` on the document's page
  (`MandateController` words the mandate page's one). With JS, `mandate-document.js` lists the chosen files by name and
  size (read in the browser, no thumbnail; a PDF is a *PDF* row, the browser can't count its pages), shrinks the images
  to 2000 px as KYC, sends each straight to the storage (`POST …/documents/presign` → PUT → `POST …/documents/create`,
  then `GET …/documents/saved?documentId=`; a file that can't be stored posts the whole multipart form, so a document
  is never half-created), replaces an image page through `POST …/pages/{pageId}/presign` → PUT →
  `POST …/pages/{pageId}/attach` (then `GET …/pages/{pageId}/saved`) and opens the delete confirmation in place. A PDF
  is never presigned nor attached: an add holding one shrinks its images then posts the form, a PDF replacement posts
  its form, and `MandateDocumentRules`'s checks mirror the server's three PDF codes as this page's French field errors
  (*Un PDF est protégé : retirez le mot de passe…*, *… est vide ou endommagé…*, *Un PDF dépasse 10 pages…* on an add,
  *Ce PDF fait plusieurs pages…* on a replacement). #369: the add page opened at the cap (a stale tab, a bookmark) shows *5
  documents au plus* and the way back instead of the form (nothing posted); its hint names the
  caps (*5 documents par mandat, 10 pages au plus, soit des photos soit un PDF*); a mixed selection (photos + a PDF, or
  two PDFs) is refused before sending, as is a 6th document on a stale tab. A document's page carries the kind pill
  (*PDF* / *Photos* / *Photos ou PDF* for a grandfathered one) and its folded *Remplacer* takes only that kind (a
  one-page PDF for a PDF document, a photo for an image one, either for an `UNKNOWN`); the server's new codes word the
  approved French errors (`MANDATE_DOCUMENT_LIMIT_REACHED`, `MANDATE_DOCUMENT_MIXED_SOURCES`, the page cap), and
  without JS the same 400 renders them on the form. The JSON proxies answer 401 without a signed-in agent (never the sign-in
  redirect, which `fetch` would follow), 404 for an unknown or another agent's mandate, 409 once it isn't ACTIVE,
  ndopify-server's status and error body when it refuses, 502 when it can't be reached; `NdDirectUpload.store` is
  `direct-upload.js`'s presign + PUT only. Prototype: `src/main/html/v2/mandate.html` (Documents),
  `v2/mandate/document*.html` (approved 2026-11-25, PDF 2026-11-26).
- A landlord's signed mandate (APPROVED, LISTING) has a listing: the mandate page's *Actif* panel shows its line
  (`ListingViews.forMandate` → `MandateListingView`, the listing found by `MandateController` with
  `NdListingClient.findIdByMandate`, `GET /v1/listings?mandate-id=&agent-id=`, the agent's own id or its DRAFT isn't
  returned; a failure to load it leaves only the link), starting with the same `ListingLineView` as the card (its
  number a link to the listing; once PUBLISHED, that line only: no text, no button): "Créer l'annonce" posts `POST /mandates/{id}/listing`
  (`ListingController.create` → `NdListingClient` → `POST /v1/listings`, a DRAFT pre-filled from the landlord's
  answers; on 409 `LISTING_ALREADY_EXISTS`, ex: from another tab, the existing one is opened instead), then where it stands and "Continuer / Voir l'annonce"; once published, its activity line, like the card
  (`ListingStatsView`, from its ACCEPTED matches and its one `GET /v1/visits?listing-id=&agent-id=&status=…`; a failure leaves the line out), and its *Propositions*
  (`MandateController.listingClients`, `ListingViews.clients` → `ListingClientsView`, models `listingVisits` and
  `listingProposals`), after the progress, where a search has its *Biens correspondants*: the listing's matches sent to a client
  (`GET /v1/matches?listing-id=&status=PROPOSED|ACCEPTED|REJECTED`, `MatchRules.SENT`), the answers' line
  (`MatchRules.proposals`), and one row per client who didn't refuse it (interested first), linking to the search's
  `/mandates/{id}#matches-title`. A client with an open visit is in the listing's *Visites* section above (the same
  `VisitCards` as the Espace agent: the client, the visit's type, tag and date, linking to `/visits/{id}`), and leaves
  *Propositions* while it is open; the summary leads with "1 visite". The visits are read in one
  `GET /v1/visits?listing-id=&agent-id=&status=REQUESTED|CONFIRMED|CHECKED_IN|COMPLETED` by the listing's id; that read
  failing shows the section's "unavailable" and leaves every proposal, and a stale visit or one of another agent's is
  ignored. The page no longer renders *Visites d'autres agents*: `listingClients` reads
  `GET /v1/visits/co-brokerage?listing-id=` once, as a secondary read for a `PUBLISHED` listing, and attaches each
  hosted visit to its proposal row by `matchId`, under *Visites à venir*, as the read-only slot/type/*En cours* block
  (no listing line, no second agent card, no visit page, never A's customer); a hosted visit with no proposal row (a
  `RENTED`/`SOLD` listing, a lingering check-in, a failed matches read) is not shown. A `CLOSED` listing mandate also
  resolves its listing (RENTED / SOLD), but its *Propositions et visites* section is not built (only a `PUBLISHED`
  listing has one), so it shows no hosted visit; its *Actif* panel stays absent. The activity line replaces the WIP
  `visitStats` line when it is shown. **Another agent's mandate is protected**: only the agent's own mandates among the
  matches' are looked up (`NdMandateClient.searchByIds`, `id=&agent-id=`, checked again on `agentId`), and only their
  customers (`NdCustomerClient.search`); any other match is "Client d'un autre agent", never named nor linked, its
  customer never asked of ndopify-server; only that agent (`Match.agentId`, the search's agent) is named, in the standard
  `agent-card` at the bottom of the row (`ProposalRow.otherAgent` / `agent`, linked to
  `/agent?id=&back=/mandates/{id}#proposals-title`), read in parallel; an agent that can't be read renders the card's
  "un autre agent" wording. The matches or mandates failing leave the section out (rather than mislabel
  a client); the customers failing show the mandate's number instead of the name. The listing
  page, `GET /listings/{id}` (`templates/listing.html`, `ListingViews` → `ListingView`), is the checklist of the visit:
  one row per `ListingSection` (`ListingRules.SECTIONS`, linking to its page),
  each section done once ndopify-server's checklist says so (`Listing.sections`, `ListingRules.done`), which also
  says which sections are required (`ListingSectionSummary.required`, `ListingRules.required`), the photos' counts
  from `GET /v1/listings/{id}/images`. "Envoyer pour vérification" (`POST /listings/{id}/verify`) is inactive
  (`aria-disabled`) until every required section is done, and re-checked on POST (`incomplete` outcome, also for
  ndopify-server's 409 `LISTING_INCOMPLETE`) since the button still posts without JS; sent, the listing is read-only
  (PENDING_VERIFICATION, UNDER_VERIFICATION, PUBLISHING: "En vérification", "Envoyée le" its `modifiedAt`, the server
  having no sent date). A `VERIFIED` listing of its own agent is verified but not yet published: its tag reads
  "Vérifiée — publication en cours" (warning) and the *En vérification* panel gives way to one neutral *Publication en
  cours* block above the checklist (`fragments/listing-publication.html`, `ListingView.publicationHold`): the exact
  body says the publication takes a few minutes and points to the mandate's documents if the listing doesn't appear,
  with one action, *Voir les documents du mandat*, to `/mandates/{id}#documents-title`. No ownership is read
  (`GET /v1/mandates/{id}/ownership` is never called for this page), no owner verification is claimed and no reason is
  listed; the wording holds whether the publication gate is on or off, and every other status and the read-only lens
  render as today. Then PUBLISHED, with no panel: its date in the
  tag ("Publiée le …"), its hero image (`Listing.heroImageId`, when its photo can be loaded) and "Voir l'annonce en
  ligne" under the title, `{publicPortalUrl}{Listing.url}` for PUBLISHED, RENTED and SOLD (none without either a URL or the
  tenant's portal). Its
  *Propositions* are on its mandate's page, not here. ndopify-server has no rejected status: a failed
  verification sends the listing back to DRAFT with its `errorCodes`, which this page shows "À corriger" (tag, panel
  `TO_FIX` listing the reasons, `ListingRules.rejections`, an unknown code or `INTERNAL_ERROR` as a generic one, and
  their sections marked "À corriger"), editable and sent again like any DRAFT; the mandate's line says "Corriger
  l'annonce". ndopify-server checks listing access itself (PUBLISHED, SOLD and RENTED are public reads; only an admin
  or the listing's agent may read or change the others). The BFF's `PublishedListingAccess` admits the listing's own
  agent (the owner lens) or **any** agent on a `PUBLISHED`, `RENTED` or `SOLD` listing (the read-only lens), and locks
  the other statuses; create requires the mandate's agent.
  A listing ndopify-server can't return (5xx, network) is the `unavailable` view, not the locked one. Outcomes (flash
  `outcome`, shown on the locked and unavailable views too): `sent`, `incomplete`, `changed` (403/404/409 or moved
  on), `error`, `saved-<section>` ("Emplacement enregistré."…); a hand-edited id on a POST goes back to `/`. The
  ownership check of the write pages is `ListingAccess` (found / locked / unavailable), shared by the three listing
  controllers; `PublishedListingAccess` is the read gate of the listing page itself.
  Each section is `ListingSectionController` (`GET|POST /listings/{id}/{slug}`, slug = the `ListingSection` in lower
  case: `location`, `gps`, `property`, `amenities`, `terms`, `remarks`; not `{section}`, which Spring would expose to
  the view over the `section` model attribute), one template for the six, `templates/listing/section.html`: the form
  (`ListingSectionForm`, all Strings so a hand-edited value is a field error) is pre-filled from the listing and posts
  its `version`; `ListingRules.errors` / `request` are the rules (the prototype's `LISTING_RULES`: only the section's
  fields are sent, a question of *Le bien* that doesn't apply to the type, `ListingRules.applies`, shown anyway
  without JS, as null), and the neighbourhood is checked against the listing's city (`SectorValidator`). A 409
  `LISTING_VERSION_CONFLICT` shows the form again with the agent's answers, now on the new version;
  `LISTING_NOT_DRAFT`, another agent's listing or one sent meanwhile go back to the checklist (`changed`). A sold
  building's checklist has six sections (no *Eau, électricité, accès*) and its *Le bien* section asks its *Étages*
  and *Unités* (both required, no bathrooms nor parking). *Loyer et conditions*' optional *Durée du bail* offers 1 to
  12, 24 and 36 months (`RentalTerms.LISTING_LEASE_TERMS`), so the term a listing inherits from its mandate stays a
  choice (#445). Under each
  field the agent changed, the landlord's answer from the mandate (`ListingViews.ownerHints`, server-side only;
  the two counts included). Once
  sent, a section is read-only: its answers only, disabled. GPS without JS is typed (latitude / longitude, "4,0335"
  accepted); `listing.js` takes the phone's position instead. Photos are `ListingPhotoController`
  (`GET|POST /listings/{id}/photos`, `POST /listings/{id}/photos/presign`, `POST /listings/{id}/photos/attach`,
  `POST /listings/{id}/photos/{imageId}/delete`, `templates/listing/photos.html`):
  the multipart post sends them straight to ndopify-server (`POST /v1/listings/{id}/images/upload`), sniffed with
  Tika, 5 Mo and 20 photos at
  most, the first problem as the `photoError` flash attribute; only one of the listing's own images is deleted
  (`DELETE /v1/listings/images/{id}`, which ndopify-server checks against the listing's agent and DRAFT status).
  With JS, `listing.js` first sends each shrunk photo straight to the storage via `direct-upload.js`
  (`POST /listings/{id}/photos/presign` → PUT → `POST /listings/{id}/photos/attach`), and falls back to the
  multipart post for that photo and the rest when presign has no URL (local storage) or any step fails; the
  multipart path is the no-JS path. Meanwhile the page shows the progress (`data-photo-progress`: "Préparation des photos…"
  while they're shrunk, then "Envoi de la photo 2 sur 5…" over a bar, no count on the multipart fallback), a dimmed
  tile per photo and the two buttons inactive (`aria-disabled`, clicks blocked — never `disabled`, which would drop the
  files from the fallback post). The two proxies answer JSON: 404 for an unknown or another agent's listing, 409
  once it isn't a DRAFT, else ndopify-server's answer (its error body for attach).
  `KycUploadErrorHandler` sends an upload over the multipart limit
  back with `?error=too-large`. `src/main/assets/js/listing.js` only enhances the three pages (`data-page` `listing`,
  `listing-section`, `listing-photos`): the types and questions of the type, geolocation, photos shrunk and sent as
  soon as chosen, no double post. Prototype: `src/main/html/listing.html`, `listing/*.html`; its "Simuler" buttons
  have no server support, and its `REJECTED` panel is the `TO_FIX` one here.
  Another agent's `PUBLISHED`, `RENTED` or `SOLD` listing opens read-only (`PublishedListingAccess.ReadOnly`, the
  `readOnly` lens): no mandate number, no customer, no public link or share, no stats, no exact position or access
  directions, no verification trail or section links and no send/upload/delete action. It keeps the public place
  (neighbourhood, city, landmark), the note that the agent shares the exact address before the visit, and the
  publishing agent's boxed standard `agent-card` (`ListingView.agent`, no "Publié par", no phone number; unreadable:
  no card), whose profile link returns to the same listing URL, and that agent's co-brokerage share and estimate
  (#427), as a line of the *Bien d'un autre agent* block (`ListingView.coBrokerage`, `CoBrokerageLabels.other`): *Co-courtage :*
  then the figure in bold, the rate and the compact amount after a dash — *50 % - 150K FCFA* — (the share alone without
  one); not the match cards' `.co-brokerage-highlight` markup.
  It is read only on the read-only lens (`NdListingClient.coBrokerage(listOf(id))`, a failed read leaving the line out)
  and shows whether or not the page came from a `?match=`. A `?match=` is only a context hint: a visible
  co-brokerage match of one of the agent's searches sets the return link to `/mandates/{id}#matches-title`; a stale or
  bogus one (another listing's, dismissed, another agent's, a non-search mandate, or a failed read) is ignored. Else a
  valid same-origin `?back=` (the agent profile's card) returns there with "← Retour", else the Espace agent with
  "← Retour à l'espace agent"; own listings still return to their mandate. The listing page has no
  *Visites d'autres agents* block any more (neither does it read `GET /v1/visits/co-brokerage?listing-id=`): that block
  stays on the Espace agent. A visit page's listing link still carries `?match={matchId}` so a
  co-brokerage listing opens with that context.
- A signed search (APPROVED, SEARCH: `MatchRules.matched`) has *Biens correspondants* on its mandate page: the
  PUBLISHED listings of the agent's inventory ndopify-server matched to it (`ui/match/`, see
  `docs/superpowers/plans/2026-10-31-partner-central-matches.md`). `MandateController` reads its matches in one
  `GET /v1/matches?mandate-id=&status=…` (`NdMatchClient`, ACCEPTED / ACTIVE / PROPOSED / EXPIRED, and REJECTED / DISMISSED, only
  counted: a refused one isn't shown, the section's one-liner "1 intéressé · 1 refusé · 1 en attente",
  `MatchRules.proposals` like the cards', counts it), then their listings in one `GET /v1/listings?id=&id=` (`NdListingClient.searchByIds`; a match whose listing
  isn't returned, unpublished meanwhile, is left out), and the location names with the mandate's. Either search failing
  is the section's "unavailable": the mandate is still shown. The cards are compact for phones: the title links to the
  listing, then one line of facts (score, neighbourhood, the rent in bold and in short: "245K FCFA / mois",
  availability) and, once sent, "Envoyé le …" (tag "En attente" / "Intéressé"; "Expirée" and "Envoyé le …, sans réponse" for a
  proposal ndopify-server expired unanswered, counted "1 sans réponse"). `MatchViews` → `MatchView` (cards in `MatchRules.ORDER`,
  best score first within each status) and `MatchRules`: tags, the client's answer ("Envoyé le …" or, interested,
  "Intéressé le …": the latest step only), and "Pourquoi ce bien ?", the partial scores of ndopify-server's `Matcher` in words (neighbourhood, price,
  rooms, amenities when some were asked, availability, furniture when asked, and last a rental's lease term when the
  search states one — *Bail de 12 mois, comme demandé*, *Bail de 6 mois au lieu de 12*, or *Durée du bail non précisée*
  when the listing (nor its mandate: `ListingSummary.leaseTerm`) states none, #446; a building sale's card words its
  *unités* and *étages* instead, and its title is *Immeuble · 12 unités · 3 étages*). An ACTIVE or EXPIRED card (`MatchRules.ACTIONABLE`) is sent to the client
  (again, for an expired one) or set aside by `MatchController`, `POST /mandates/{mandateId}/matches/{matchId}/propose|dismiss`, which reads the match
  first: one of another mandate than the URL's or no longer ACTIVE / EXPIRED is `changed` without any call (no second e-mail on
  a double post), so is a 403 / 404 / 409; then back to `/mandates/{id}#matches-title` with the `match` flash attribute
  (`proposed`, `dismissed`, `changed`, `error`) and `matchListing`, worded by `MandateController` (it has the contact's
  e-mail). A PROPOSED or ACCEPTED card without an open visit (`MatchRules.RESENDABLE`, `MatchView.resendable`) also has
  "Renvoyer le lien" (`POST …/resend`, `NdMatchClient.resend`) inline on that sent-status line, in a
  `.match__status` row with a `.link-button--inline` submit button (no button row, no 44px target: the card keeps its
  height): ndopify-server e-mails the customer a fresh link without changing the status (`resent`), and its 409
  `MATCH_RATE_LIMITED` is read from the body as `rate-limited` ("Un lien
  vient d'être envoyé au client. Réessayez dans quelques minutes.", warning), never as the stale page's `changed`. Without JS, "Écarter" opens the confirmation with `GET /mandates/{id}?dismiss={matchId}` (only an ACTIVE or EXPIRED match
  shown on the page); `mandate.js` does it in place. *Mes mandats* cards of signed searches get the one-line activity
  (`MandateCards`, `SearchStatsView`, from one `GET /v1/mandates/stats` for all of them, skipped without such a
  card, a failure leaves the line out): "12 biens · 1 intéressé · 3 visites", zero segments left out, linking to the
  section; the mandate page derives the same line from its loaded matches and visits (`SearchStatsView.of`), with no
  extra call. Not built, though the
  prototype and ndopify-server have them: *Retenir* (SHORTLISTED, never shown here) and sending several at once, the
  coded rejection reasons, the distance and the missing amenities' names. The mandate page's *Visites* section lists
  the client's open visits above *Biens correspondants*, from one `GET /v1/visits?mandate-id=&agent-id=&status=…`
  (`NdVisitClient.search`, the same `VisitCards` as the Espace agent; past visits aren't shown). A listing whose
  client has an open visit leaves *Biens correspondants*, so it isn't shown twice, and comes back once the visit
  closes (cancelled, missed, expired or completed); if only such visits remain, the section says where they went.
  A co-brokerage match's listing agent is named once, in the standard `agent-card` at the bottom of the card
  (`MatchView.agent`, back to `/mandates/{id}#matches-title`); its visit block never repeats it
  (`MatchViews` clears the visit's card), and an unreadable agent renders "un autre agent". Its title link carries
  `?back=/mandates/{searchMandateId}#matches-title`; an agent-profile listing card carries `?back=` to its profile page.
  Its card also carries the listing agent's own co-brokerage share and estimate (#427), as a plain line under the
  card's title and above its facts and its visit (`MatchView.coBrokerage`, from the page's one
  `NdListingClient.coBrokerage(listingIds)` read of its co-brokerage matches; failing, no line): *Co-courtage :* then
  the figure (`CoBrokerageCallout.figure`, `.co-brokerage-highlight__value`) — the rate and the compact amount in
  after a dash, *50 % - 150K FCFA*, the only bold part, left-aligned beside the label, no box nor tint (2026-12-01) — the
  share alone when it can't be computed. The listing side's *Propositions et visites* card of another agent's client
  carries the same line, reading *Votre co-courtage :* from the mandate's own offer (`ProposalRow.coBrokerage`); an
  own-client card has none. An own-inventory match shows no block.
- The Espace agent's *Visites* section (`HomeController`, `ui/visit/`) lists the agent's open visits:
  `GET /v1/visits?agent-id=&status=REQUESTED&status=CONFIRMED&status=CHECKED_IN` (`NdVisitClient.search`,
  `VisitRules.OPEN`), their listings in one `GET /v1/listings?id=` and their customers in one `GET /v1/customers?id=`,
  into `VisitCards` → `VisitCardsView`: requested by expiry (soonest first, a request past
  `max(createdAt + 48 h, requestedAt)` dropped) and
  upcoming by scheduled time (a confirmed visit past its `+ 4 h` window dropped). The search failing is the section's
  "unavailable"; a missing listing or customer only leaves its line out. The home page confirms a requested visit
  inline: `VisitCardView` carries the slot lists and the requested slot, `POST /visits/{id}/schedule` with
  `VisitScheduleForm.from=home` comes back to `/#visits-title` with the `visitOutcome` flash, and
  `templates/fragments/visit-card.html` renders the one-tap form (or the slot picker when the requested slot is
  outside the list). The upcoming visits are grouped by day and capped at four
  (`VisitCardsView.ongoing/upcomingGroups/upcomingPreviewGroups/upcomingMoreGroups`); the rest is folded. A
  co-brokerage visit's card ends with the standard `agent-card` footer (`VisitCardView.coBrokerage` / `agent`, back to
  `/#visits-title`); an own-inventory visit has none. The page also lists the visits other agents organize on the agent's live
  listings (*Visites d'autres agents* from `GET /v1/visits/co-brokerage`, no `listing-id`, the shared `co-visit-card`):
  they count in `todayCount` (which links to their block when no own visit is today), not `requestedCount`, never
  show A's customer, and the block is left out when the read fails. Each card carries `id="co-visit-{id}"` — the
  co-brokerage Telegram message and e-mail open `/#co-visit-{id}` — and its listing line links to `/listings/{id}`,
  never the dead `#visits-title` anchor. `GET /visits/{id}` (`VisitController`,
  `templates/visit.html`, `VisitViews` → `VisitPage`, `VisitRules`, `VisitSlots`) is the prototype's page: one panel per
  status (REQUESTED, CONFIRMED, WINDOW in the check-in window, CHECKED_IN, COMPLETED, CANCELLED, EXPIRED, NO_SHOW) and
  its forms: schedule (`POST /visits/{id}/schedule`), refuse / cancel (`/cancel`), check-in with the customer's code and
  an optional position (`/check-in`), no-show (`/no-show`), check-out with the private report (`/check-out`). Its header
  states the fee to collect (`VisitPage.visitFee`, from `Visit.visitFee`, formatted by `TenantFormatter`;
  *Aucun frais de visite.* when 0) while REQUESTED, CONFIRMED (the check-in window included) or CHECKED_IN, and hides it
  once done or called off. The visit
  is required (another agent's visit, a 403, or a 404 is the locked view); the listing and customer are secondary. The
  listing's agent, when the visit is on another agent's listing, is a third secondary read (`NdAgentClient`): a boxed
  standard `agent-card` (`agent-card--standalone`, no "Visite organisée avec", no phone number) from `VisitPage.agent`;
  an unreadable agent leaves it out. The
  address comes from the listing (`landmark` + `accessDirections`), never `Visit.address`; the agent never receives the
  code, and the API exposes neither the code attempts nor the no-show position, so `VISIT_CODE_LOCKED` is kept in the
  session (`npc.visit.code-locked.<id>`) to hide the check-in form for this agent. Slots are the 7 days starting
  tomorrow, 08:00–20:00 every 30 min in the tenant's time zone (`VisitSlots`), and the server's windows are mirrored
  (check-in `scheduledAt − 1 h` → `+ 4 h`, no-show from `+ 15 min`, check-out from `+ 10 min`, expiry at
  `max(createdAt + 48 h, requestedAt)`). Actions
  are post-redirect-get back to `/visits/{id}` with the `visitOutcome` flash, worded by the controller; 403/404/409 and
  an action whose visit moved on are `changed` without a call. The page is behind the default authentication rule (no
  security matcher). `src/main/assets/js/visit.js` only enhances (flash focus, digits-only code, type hint, comment
  counter, position, the closure box); `GET /visits/{id}?close=refuse|cancel|no-show` opens the chosen closure
  form without JS (ignored when the panel doesn't offer it); `home.js` is unchanged (the cards are server-rendered,
  and a reload shows the next time-bound panel). `HomeController` loads the
  sections' independent reads together on virtual threads (`config/Parallel`), so the page waits on four round trips
  instead of up to eleven; each section still degrades on its own, every `Model` write stays on the request thread,
  and each task re-binds the request attributes the `Authorization` / `X-Tenant-ID` interceptors read. The same open visits,
  filtered by mandate, are on a signed search's mandate page (see above); it reuses `VisitCards` and hides no match
  when the visits can't be read.
- `src/main/html/` holds the static mockups the templates were derived from, updated through a UI story's
  analyst → designer pass; the served pages are the Thymeleaf templates. `application-test.yml` / `application-prod.yml` hold the deployed settings
  (`NDOPIFY_SERVER_URL`, secure session cookies, only `/actuator/health` (the rest of `/actuator/**` is denied), no
  health details), not copied config.
