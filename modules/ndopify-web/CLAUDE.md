# ndopify-web

The public marketing site (port 8082, French UI): a Spring Boot + Thymeleaf app with no database, deployed to Heroku
(`Procfile`, `ndopify-web-main.yml`). It reads from ndopify-server, without a token: `GET /v1/tenants` to find the
tenant, and a PUBLISHED, SOLD or RENTED listing's `/v1/listings/{id}`, its `/images` and its `/v1/locations`; its calls to action link
to Partner Central's public wizards. Its infrastructure (`TenantContext`, `TenantFormatter`, the logging and
`X-Tenant-ID` interceptors, `NdTenantClient`) comes from `ndopify-web-core` (package `com.wutsi.ndopify.web.core`),
minus everything about sign-in, except one: a `public-portal` token (`?token=`, see `MatchController` and
`VisitController`) is kept in the `__nweb_access_token` cookie (`AccessTokenService`, `JwtAuthenticationFilter`) and sent
to ndopify-server as the bearer token (to read the match, its mandate, its agent and its listing, the customer and the
visit, and post the answer, the visit request or the cancellation); any other token is signed out. The token is sent on
every ndopify-server call while the cookie is present (a 401 clears it: `HttpClientErrorHandler`). It also goes
through `AccessTokenRenewalFilter` (registered by `SecurityConfiguration`). A customer link issued with the server's
`nonRenewable` claim lives 30 days: refresh answers 409, which the filter ignores, and the visitor keeps the current
token until its own `exp`. A legacy link without that claim keeps its original `exp` when renewed.

## Code Organization

Package `com.wutsi.ndopify.web`:

- `ui/home/` (`/`, `templates/index.html`, people looking for a rental → `{partnerCentralUrl}/find-property?type=RENTAL`),
  `ui/owner/` (`/owner`, `owner.html`, property owners → `/offer-property?type=RENTAL`), `ui/agent/` (`/agent`, `agent.html`,
  agents → `/join`). Each controller only builds its link with `ui/layout/PartnerCentralUrls.of(tenant, path)`,
  null (the call to action is left out) when the tenant has no `partnerCentralUrl`.
- `ui/listing/` — a listing's public page at its `Listing.url` (`/<city>/<neighborhood>/listing/<id>/<slug>`,
  `listing.html` from `annonce.html`): `ListingController` (another path to the same id → 301 to the url),
  `ListingPages` builds the `ListingPage` view (every text formatted, never `agentRemarks`); its body (head, gallery,
  content sections) is `templates/fragments/listing-body.html`, shared with `match.html`. A SOLD or RENTED listing keeps
  its public page, marked "Vendu"/"Loué": its price card and bottom bar show its last published listing price, never a
  closing price, its conditions are left out, and it has no call to action. While `page.underOffer` (#517) it says
  *Sous offre* beside the price, with the short note and the info alert, keeping its visit action; a SOLD/RENTED
  listing never shows it. Its head badge « Propriété auditée »
  (`fragments/listing-body.html`, shared with `match.html`) is green when the owner's identity and title were verified
  at publication (`ListingPage.ownershipVerified`) and yellow when only the agent's audit exists, with a
  visually-hidden « propriétaire non vérifié » so the state never rests on colour; a listing with no audit date renders
  neither the badge nor the note. The note is the audit date followed by a list — the agent's visit, the GPS check, the
  owner's identity, the title, and the quiet « Ndopify ne consulte pas le registre foncier. » — one column below
  640px, two equal columns above it. Its *Conditions de location* note is
  `ListingPage.termsNote`: on the public page the neutral *Les visites sont organisées par votre agent.* (never the
  Pass Visite promise), which the match page replaces with the fee. A building sold as a whole shows its unités and
  étages as its key facts and specs (no bedroom, bathroom nor parking), no *Équipements vérifiés* block, and its
  interest search copies the two counts from the listing.
  "Contacter l'agent" (price card, bottom bar and the drawer's link) opens the `#visit` popup: the
  `ListingInterestForm` posts to `POST /listings/{id}/interest` the visitor's contact, its moving period and the
  `website` honeypot (`ListingInterestRules` validates them in French), and `NdMandateClient.create` creates a SEARCH
  mandate seeded from the listing (`originListingId`: the server reads every criterion and the budget from it) — when
  the visitor's e-mail already has a SEARCH of that city and type, ndopify-server records the interest on that search:
  an ACCEPTED match when the request carries that customer's own `public-portal` token (the web app forwards the
  cookie), a PROPOSED one the customer answers otherwise (no client change, the confirmation is the same in every
  case). Success, a filled honeypot and a 409 `MANDATE_RATE_LIMITED` all redirect to the
  same server-rendered confirmation (`{url}?interest=done#visit`: `Un agent vous contacte sous 24 h par WhatsApp ou par
  e-mail pour organiser la visite.`, no steps list); an invalid form or a 400 re-renders the page with the popup open
  (`is-open`), the French messages and the typed values. A 400 `EMAIL_ADDRESS_INVALID` flags the
  popup's e-mail field with « Cette adresse email n'est pas valide. » (`aria-invalid`); any other 400 keeps the global
  *Votre demande n'a pas pu être envoyée.* line. No slot picker: the visit is organised with the agent. The "Poser une question" drawer is still the prototype's (no
  trigger, canned answers); ndopify-server supports the visits themselves from the match page, not here.
- `ui/match/` — `MatchController`, the link of the proposition e-mail (`/match/{id}?token=`): without a live session,
  the token goes to the cookie and is stripped from the address (302). With one, any incoming token — even malformed —
  is dropped instead and the cleaned address renders with the existing session, so a forwarded link never swaps the
  customer. Signed out or a 401 from ndopify-server (cookie cleared) → `match-link.html` with `reason = expired`, a
  403 → `not-yours`, a 404 → the app's 404 (an agent that's gone → "votre agent"), a `token` that isn't JWT-shaped →
  `expired`, never set as a cookie — the same for the page and its three answers.
  Signed in → `match.html` (from `proposition.html`), the `MatchPage` that `MatchPages` builds from the match, its
  mandate (the search summary), its agent and its listing (the listing body is `ListingPages`'s, never
  `agentRemarks`); "Pourquoi ce logement ?" lists the criteria fully met that the mandate sets (a rental's lease
  term last, *Bail de 12 mois, comme demandé*, only when the listing's own term is the searched one, #446), and the
  missing amenities (a building sale's proposition words its unités and étages instead, and summarizes the search as
  *immeuble de 12 unités sur 3 étages*). One answer block per `AnswerState`: PENDING (match PROPOSED) → "Ça m'intéresse" (`POST /match/{id}/accept`)
  and "Pas pour moi" (`#reject` popup, `RejectForm`: `POST /match/{id}/reject`, missing reason → `OTHER`, blank comment
  → none); ACCEPTED / REJECTED → the answer, no form (answers are final: no "change my mind", unlike the prototype);
  EXPIRED (not answered within ndopify-server's `ndopify.match.expire.days`) → the listing, "Cette proposition a
  expiré", no form, contact the agent;
  UNAVAILABLE (listing 403/404 or not PUBLISHED, whatever the answer) → no listing, no form, the agent's WhatsApp.
  An answer redirects to `/match/{id}?answer=accepted|rejected` (the flash, shown only in that state, and the page says
  the agent was told of the answer: ndopify-server notifies it, `MatchAnsweredNotifier`); a second answer
  (409 `MATCH_NOT_PROPOSED`) to `/match/{id}`.
  Once ACCEPTED, the visit block: the match's open visit (REQUESTED / CONFIRMED / CHECKED_IN, `NdVisitClient.openForMatch`)
  with its slot and "Voir ma visite" (`/visits/{id}`); without one, and when the mandate is APPROVED, "Demander une
  visite" (`#visit` popup, `VisitRequestForm`): ON_SITE or VIDEO, one of `VisitSlots`'s next 7 days and times, an
  optional note (≤ 500), and a contact line from `NdCustomerClient` (video only with a WhatsApp number) →
  `POST /match/{id}/visit`, then `?visit=requested|invalid-slot|conflict` for the flash (a 400: the slot is gone; a
  409: already requested). An ACCEPTED match whose listing went away still shows its open visit; with no form and no
  open visit, the page only gives the agent's contact. The contract's per-visit fee (`Mandate.visitFee`, formatted by
  `TenantFormatter` into `MatchPage.visitFee`) is stated in the *Conditions de location* note
  (*Frais de visite : 5K FCFA par visite, réglés directement à lui.*, or *Aucun frais de visite.*), and, once
  ACCEPTED with no open visit, in the price card's hint and the `#visit` popup (*Ndopify ne perçoit aucun paiement*).
- `ui/visit/` — `VisitController`, the link of the "visite" e-mail (`/visits/{id}?token=`): the same token handling as
  the match link (cookie and 302 only without a live session, an incoming token never replacing one, `visit-link.html`
  with `reason = expired` / `not-yours`, a bad-shaped token never set),
  then `visit.html`, the `VisitPage` that `VisitPages` builds from the visit: the listing (linked to `/match/{id}`),
  the agent, the customer's contact when readable, and one block for the visit's status — REQUESTED, CONFIRMED,
  CHECKED_IN, COMPLETED, CANCELLED, EXPIRED, NO_SHOW. The customer's code is shown on a CONFIRMED visit; the exact
  address and map never are, only the city, neighbourhood and landmark; a changed slot is called out on a CONFIRMED
  visit. The summary states the visit fee to pay (`VisitPage.visitFee`, from `Visit.visitFee`, formatted by
  `TenantFormatter`; *Aucun frais de visite.* when 0) only while REQUESTED, CONFIRMED or CHECKED_IN, never once ended.
  "Annuler
  ma demande" / "Annuler la visite" (`#cancel` popup, `CancelVisitForm`, optional reason ≤ 500) posts
  `POST /visits/{id}/cancel` while REQUESTED or CONFIRMED, before the check-in; `?cancel=done|conflict` drives the
  flash. The COMPLETED block is the feedback: "Le bien vous intéresse ?" (Oui / Non), the match reply's six reasons
  (CSS `:has`, no JS, never required, a missing one is `OTHER`) and an optional comment (≤ 1000) unless `interest` is
  already set — then the prototype's "Merci pour votre réponse" (the agent's WhatsApp when it has a number), never the
  form again. `POST /visits/{id}/feedback` redirects to `/visits/{id}` (a 409, already answered or no longer COMPLETED,
  too, showing the answer the page has), and a missing or unknown interest goes to `/visits/{id}?feedback=invalid`
  without calling the server ("Répondez par oui ou par non."). No check-in UI. A listing, agent or customer that
  ndopify-server no longer serves is not an error: the listing card is omitted, a gone agent's card shows "votre agent",
  and a gone customer just hides their contact.
- `ui/logout/` — `LogoutController`, `POST /logout`: clears the access-token cookie and the HTTP session, then redirects
  to `/`. The match and visit headers carry its `Déconnexion` form button; the public and link-failure pages do not.
- `ui/layout/HttpClientErrorHandler` — a 403/404 from ndopify-server (ex: a listing no longer published) is answered
  with the same status (`templates/error/404.html`); a 401 (it rejected the cookie's token) clears the cookie and
  redirects to the same page (a 404 when the request had no cookie, so it can't loop).
- `ui/layout/TenantAdvice` — puts the tenant in every page's model as `tenant`. Controllers read it from the model
  (`model.getAttribute("tenant")`), never as a `@ModelAttribute` parameter, which request parameters could bind. It is
  restricted to `ui/`: `/actuator/health` must answer without a tenant lookup.
- `TenantContext` (web-core) — the tenant whose `publicPortalUrl` prefixes the request URL (from web-core's
  `NdTenantClient`, a plain `RestTemplate`); `TenantFormatter` (web-core) — dates and amounts.
- `client/ndopify/NdListingClient`, `NdLocationClient`, `NdMatchClient` (get/accept/reject), `NdMandateClient`,
  `NdAgentClient`, `NdVisitClient` (create/get/cancel/feedback, and `openForMatch`), `NdCustomerClient` (get) — `RestClient`s
  that get `RestConfiguration`'s interceptors (web-core's logging and `X-Tenant-ID`). `ui/visit/VisitSlots` holds the
  offered slots (the next 7 days, 08:00–20:00 every 30 min), the tenant-local instant and the slot label, shared by the
  match popup and the visit page.
- `config/` — `SecurityConfiguration` permits only `/`, `/agent`, `/owner`, GET of the listing paths
  (`/*/listing/*`, `/*/*/listing/*/*`…), `POST /listings/*/interest`, `GET /match/*`,
  `POST /match/*/accept|reject|visit`, `GET /visits/*`,
  `POST /visits/*/cancel`, `POST /visits/*/feedback`, `POST /logout`, `/assets/**`, `/sw.js`, `/offline.html`, `/manifest.json`,
  `/actuator/health` and `/error` (everything else is denied: a new page must be added there), `RestConfiguration`,
  `ClockConfiguration`,
  `AssetCacheConfiguration` and `WebCoreConfiguration` (`TenantContext` on `TenantPortal.PUBLIC_PORTAL`,
  `@Import(NdTenantClient)`).

**Static assets and the bundle.** The CSS sources live in `src/main/assets/css/` (`styles`, `listing`, `proposal`,
`visit`, merged in that order) and the JS sources in `src/main/assets/js/` (`main`, `listing`, `proposal`, `visit`, in
that order); `frontend-maven-plugin` + `build-assets.mjs` concatenate and minify them into
`public/assets/dist/app.min.css` / `app.min.js` at build time, and every page loads those two through
`fragments/head.html` (one `<link>`, one deferred `<script>`), so the orders preserve every "loaded after" pair. Images
stay in `src/main/resources/public/assets/images/`. The listing page's `listing.js` / `listing.css` are copied from the
prototype's `annonce.*`; the match page's `proposal.css` from `proposition.css`, now with the visit request and
open-visit rules, and `proposal.js`, which only moves the focus into its popups and visually disables the "Demander une
visite" submit (`aria-disabled`) until a slot is chosen (the form still posts): `listing.js` opens and closes them and
shows the photos, `proposition.js`'s faked answers are not ported; the visit page's `visit.css` / `visit.js`, which only
moves the focus into `#cancel` — `listing.js` opens and closes it — and `visit.css` also carries the feedback form's
styles (the reasons shown on "Non" through `:has`; no JS change). `listing.js`'s interest form is guarded on the
prototype's markers (`data-listing-interest-form`, `data-listing-interest-done`, `data-phone-name`): the match page
reuses `#visit` for its own request popup, which is not the listing's lead popup and is left alone. Served files have
English names; scripts only enhance.

**PWA.** `/manifest.json` is `ManifestController`, a public controller rendering the tenant's name (`Ndopify` when
blank) and, all-or-nothing, the icons the tenant actually has: its `icon192Url` / `icon512Url` / `maskableIconUrl`
variants, else its `iconUrl` alone with `sizes` omitted, else Ndopify's bundled `icon-192.png` / `icon-512.png` /
`icon-maskable-512.png` — never mixed, or Chrome could pick Ndopify's 512 and mis-brand the install. `head.html`'s
`apple-touch-icon` is `appleTouchIconUrl`, else `iconUrl`, else the bundled `apple-touch-icon.png` (180x180), and
`apple-mobile-web-app-title` is the tenant's name, else `Ndopify`. `sw.js` is generated by `build-assets.mjs` (its
`VERSION` hashes `offline.html` + the logo): it handles navigations (network-first → `/offline.html`) and the two
precached URLs only, and on activate deletes only caches prefixed `nweb-offline-`. `/offline.html` is a self-contained
static page (inline CSS/JS/SVG, system fonts, tenant-neutral). **HTML and API responses are never cached** — match and
visit pages hold a customer's token and personal data. `AssetCacheFilter` sets `Cache-Control`: `/assets/dist/**`
immutable for a year (the Spring content-version strategy appends `-<hash>` to the `@{}` URLs), other `/assets/**` for
a day, everything else `no-cache, must-revalidate`.

`src/main/html/mvp/` is the MVP prototype, the one to build from (the three pillars: agent subscription,
matching tenants/owners with an agent, visit management; its `README.md` lists the scope, the changes from v1 and
what isn't built yet); `src/main/html/v1/` is a backup of the pre-MVP prototype. `src/main/html/` (root) is that
original
prototype (`index.html`, `louer.html`, `bailleur.html`, `agent.html`, `rechercher.html`, `joindre.html`, `proposition.html` (the match proposal), `annonce.html` — a listing's public page, with a photo viewer, a "Demander une visite" popup (day + time) and a "Poser une question" AI-assistant chat drawer — and `visite.html` for the visit flow + assets),
the prototype the templates were derived from, updated through a UI story's analyst → designer pass: never serve it,
and never delete or "clean up" anything in it.

## Testing Patterns

As Partner Central's (see `modules/ndopify-partner-central/CLAUDE.md`): plain unit tests, no server. A
`<Page>ControllerTest` (`MockMvc` standalone) and a `<Page>TemplateTest` (real Thymeleaf engine) per page, with and
without a `partnerCentralUrl`; `ListingPagesTest` / `MatchPagesTest` / `VisitPagesTest` for the listing, match and
visit views; `VisitSlotsTest`; `PartnerCentralUrlsTest`, `Nd*ClientTest` (`MockRestServiceServer`); `ManifestControllerTest`
for the three icon branches; `BundledAssetsTest` / `PwaAssetsTest` for the built bundle, the worker and the offline page.
The one `@SpringBootTest` is `config/SecurityFilterChainTest`: it checks that `AccessTokenRenewalFilter` runs before
`JwtAuthenticationFilter` in the chain; everything else stays a plain unit test.

## Build

`npm`, Node v26.13.1 and esbuild 0.28.2 are installed by `frontend-maven-plugin` during `generate-resources`; a clean
build needs network for `npm ci`. `public/assets/dist/*` and `public/sw.js` are build output, never committed. Run
`mvn verify` for ktlint, the tests and the coverage gate; `mvn spring-boot:run` needs a local ndopify-server and MySQL.
