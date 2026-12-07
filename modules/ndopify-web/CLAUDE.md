# ndopify-web

The public marketing site (port 8082, French UI): a Spring Boot + Thymeleaf app with no database, deployed to Heroku
(`Procfile`, `ndopify-web-main.yml`). It reads from ndopify-server without a token: `GET /v1/tenants` to find the
tenant, a PUBLISHED, SOLD or RENTED listing's `GET /v1/listings/{id}`, its `/images` and `/v1/locations`; its calls to
action link to Partner Central's public wizards. Its infrastructure (`TenantContext`, `TenantFormatter`, logging and
`X-Tenant-ID` interceptors, `NdTenantClient`) comes from `ndopify-web-core`, minus sign-in, except one: a
`public-portal` token (`?token=`, see `MatchController` and `VisitController`) is kept in the `__nweb_access_token`
cookie and sent as the bearer token to read the match, its mandate, its agent and its listing, the customer and the
visit, and to post the answer, the visit request or the cancellation; any other token is signed out. A 401 clears it
(`HttpClientErrorHandler`), and `AccessTokenRenewalFilter` renews it. A `nonRenewable` customer link lives 30 days:
refresh answers 409, which the filter ignores, and the visitor keeps the token until its own `exp`; a legacy link
without that claim keeps its `exp` when renewed.

> **Scope:** conventions and rules only — a line stays only if it is a rule an agent could break and no test or KDoc
> enforces (`DOC-3`). Budget: 16,000 B, enforced by `.github/tools/check_agents.py` (`DOC-7`).

## Code Organization

Package `com.wutsi.ndopify.web`:

- `ui/home/` (`/`), `ui/owner/` (`/owner`) and `ui/agent/` (`/agent`) are one package per page; each builds its call
  to action with `ui/layout/PartnerCentralUrls.of(tenant, path)`, left out when the tenant has no `partnerCentralUrl`.
- `ui/listing/` — a listing's public page at its `Listing.url` (`/<city>/<neighborhood>/listing/<id>/<slug>`):
  `ListingController` (another path to the same id → 301), `ListingPages` builds the `ListingPage` view (every text
  formatted, never `agentRemarks`); its body is `fragments/listing-body.html`, shared with the match page.
- `ui/match/` — `MatchController`, the link of the proposition e-mail (`/match/{id}?token=`).
- `ui/visit/` — `VisitController`, the link of the *visite* e-mail (`/visits/{id}?token=`).
- `ui/logout/` — `LogoutController`, `POST /logout`: clears the cookie and the HTTP session, then redirects to `/`.
  The match and visit headers carry its form button; the public and link-failure pages do not.
- `ui/layout/HttpClientErrorHandler` — a 403/404 from ndopify-server is answered with the same status (`error/404.html`);
  a 401 (it rejected the cookie's token) clears the cookie and redirects to the same page (a 404 when the request had
  no cookie, so it can't loop).
- `ui/layout/TenantAdvice` — puts the tenant in every page's model as `tenant`; controllers read it from the model
  (`model.getAttribute("tenant")`), never as a `@ModelAttribute` parameter, which request parameters could bind. It is
  restricted to `ui/`, so `/actuator/health` answers without a tenant lookup.
- `client/ndopify/` — `NdListingClient`, `NdLocationClient`, `NdMatchClient` (get/accept/reject), `NdMandateClient`,
  `NdAgentClient`, `NdVisitClient` (create/get/cancel/feedback, `openForMatch`), `NdCustomerClient` (get), all on
  `RestConfiguration`'s interceptors. `ui/visit/VisitSlots` holds the next 7 days of slots (08:00–20:00 every 30 min),
  the tenant-local instant and the slot label, shared by the match popup and the visit page.
- `config/` — `SecurityConfiguration` permits only the public pages, a listing path and the listing GETs,
  `POST /listings/*/interest`, the match and visit paths, `POST /logout`, `/assets/**`, `/sw.js`, `/offline.html`,
  `/manifest.json`, `/actuator/health` and `/error` (everything else is denied: a new page must be added there);
  `RestConfiguration`, `ClockConfiguration`, `AssetCacheConfiguration` and `WebCoreConfiguration` (`TenantContext` on
  `TenantPortal.PUBLIC_PORTAL`, `@Import(NdTenantClient)`).

## Cross-cutting rules

- The public listing page and the match page share `fragments/listing-body.html` (`ListingPages`); the match page adds
  the visit fee to the conditions note. A SOLD or RENTED listing keeps its public page, marked *Vendu* / *Loué*,
  showing its last published price — never a closing price — with its conditions left out and no call to action, and
  it never shows *Sous offre*. While `page.underOffer` a live listing says *Sous offre* beside the price, keeping its
  visit action. The « Propriété auditée » badge is green when the owner's identity and title were verified at
  publication and yellow when only the agent's audit exists, with a visually-hidden « propriétaire non vérifié » so
  the state never rests on colour; a listing with no audit date renders neither badge nor note. The *Conditions de
  location* note is `ListingPage.termsNote`: the public page says the neutral *Les visites sont organisées par votre
  agent.* (never the Pass Visite promise), which the match page replaces with the fee. A building sold as a whole
  shows its unités and étages as key facts, no bedroom, bathroom or parking, no *Équipements vérifiés*, and its
  interest search copies the two counts.
- "Contacter l'agent" opens the `#visit` popup: `ListingInterestForm` posts the visitor's contact, moving period and
  the `website` honeypot to `POST /listings/{id}/interest` (`ListingInterestRules` validates them in French), and
  `NdMandateClient.create` creates a SEARCH mandate seeded from the listing (`originListingId`). When the visitor's
  e-mail already has a SEARCH of that city and type, ndopify-server records the interest on it — an ACCEPTED match
  when the request carries that customer's own `public-portal` token, a PROPOSED one otherwise (same confirmation).
  Success, a filled honeypot and a 409 `MANDATE_RATE_LIMITED` all redirect to `{url}?interest=done#visit`; an invalid
  form or a 400 re-renders the page with the popup open, the French messages and the typed values, a 400
  `EMAIL_ADDRESS_INVALID` flagging the e-mail field and any other 400 keeping the global error line. No slot picker:
  the visit is organised with the agent.
- A match link's `?token=` goes into the cookie and is stripped from the address only without a live session; with
  one, any incoming token is dropped instead and an incoming token never replaces a live session, so a forwarded link
  never swaps the customer. Signed out or a 401 → `match-link.html` with `reason = expired`, a 403 → `not-yours`, a
  404 → the app's 404 (an agent that's gone → "votre agent"), a `token` that isn't JWT-shaped → `expired`, never set
  as a cookie. Signed in → `match.html`, the `MatchPage` built from the match, its mandate, its agent and its listing
  (the body is `ListingPages`'s, never `agentRemarks`). "Pourquoi ce logement ?" lists the criteria fully met (a
  rental's lease term last, only when the listing's own term is the searched one) and the missing amenities; a
  building sale words its unités and étages instead and summarizes the search. One answer block per `AnswerState`:
  PENDING → accept / reject (a missing reason is `OTHER`, a blank comment none); ACCEPTED / REJECTED → the answer, no
  form (answers are final); EXPIRED → the listing, "Cette proposition a expiré", no form, the agent's contact;
  UNAVAILABLE → no listing, no form, the agent's WhatsApp. An answer redirects to `/match/{id}?answer=accepted|rejected`
  (the flash, shown only in that state); a second answer (409 `MATCH_NOT_PROPOSED`) to `/match/{id}`. Once ACCEPTED,
  the open visit (REQUESTED / CONFIRMED / CHECKED_IN) with its slot and "Voir ma visite" (`/visits/{id}`); without
  one and with the mandate APPROVED, "Demander une visite": ON_SITE or VIDEO, one of `VisitSlots`'s next 7 days and
  times, an optional note, and a contact line from `NdCustomerClient` (video only with a WhatsApp number) →
  `POST /match/{id}/visit`, then `?visit=requested|invalid-slot|conflict`. An ACCEPTED match whose listing went away
  still shows its open visit; with no form and no open visit it only gives the agent's contact. The contract's
  per-visit fee is stated in the conditions note and, once ACCEPTED with no open visit, in the price card's hint and
  the popup.
- A visit link's `?token=` follows the same rules as a match link (`visit-link.html` with `reason = expired` /
  `not-yours`, a bad-shaped token never set). Signed in → `visit.html`, the `VisitPage` built from the visit: the
  listing (linked to `/match/{id}`), the agent, the customer's contact when readable, and one block for its status
  (REQUESTED, CONFIRMED, CHECKED_IN, COMPLETED, CANCELLED, EXPIRED, NO_SHOW). The customer's check-in code shows only
  on a CONFIRMED visit; the exact address and map never do, only the city, neighbourhood and landmark; a changed slot
  is called out on a CONFIRMED visit. The visit fee is stated only while REQUESTED, CONFIRMED or CHECKED_IN, never
  once ended. "Annuler ma demande" / "Annuler la visite" posts `POST /visits/{id}/cancel` while REQUESTED or CONFIRMED,
  before check-in, and `?cancel=done|conflict` drives the flash. COMPLETED is the feedback: interest yes / no, the six
  reasons (CSS `:has`, no JS, never required, a missing one is `OTHER`) and an optional comment unless `interest` is
  already set — then thanks, never the form again. `POST /visits/{id}/feedback` redirects to `/visits/{id}`, a 409
  too; a missing or unknown interest goes to `?feedback=invalid` without calling the server. No check-in UI. A
  listing, agent or customer that ndopify-server no longer serves is not an error: its card is omitted, a gone
  agent's card says "votre agent", and a gone customer just hides their contact.

## Assets and PWA

The build (`src/main/assets`, `build-assets.mjs`, the dist never committed), the `AssetCacheFilter` policy and the
offline-page rules are Partner Central's *Assets*; what follows is only where this app differs.

- The CSS and JS sources merge in a fixed order and every page loads the two bundles through `fragments/head.html`;
  the file order is deliberate (append where dependencies allow, never reorder); one page script per page gated on
  the body's `data-page`; served files have English names; scripts only enhance.
- `/manifest.json` is a controller (`ManifestController`, `.json` because Tomcat has no `.webmanifest` mapping)
  rendering the tenant's icons **all-or-nothing**: its 192/512/maskable variants, else its `iconUrl` alone with
  `sizes` omitted, else Ndopify's bundled icons — never mixed, or Chrome could pick Ndopify's 512 and mis-brand the
  install. `apple-touch-icon` and the web-app title follow the same fallback.
- `sw.js` is generated, handles navigations network-first to `/offline.html`, precaches those two URLs only, and on
  activate deletes only its own `nweb-offline-` caches. `/offline.html` is self-contained.
- HTML and API responses are never cached: they carry a customer's token and personal data.

## Prototype

`src/main/html/mvp/` is the MVP prototype, the one to build from; `src/main/html/v1/` is a backup of the pre-MVP
prototype; `src/main/html/` (root) is that original prototype, updated through a UI story's analyst → designer pass:
never serve it, and never delete or "clean up" anything in it.

## Testing Patterns

As Partner Central's: plain unit tests, no server. A `<Page>ControllerTest` (`MockMvc` standalone) and a
`<Page>TemplateTest` (real Thymeleaf engine) per page, with and without a `partnerCentralUrl`; `ListingPagesTest` /
`MatchPagesTest` / `VisitPagesTest`; `VisitSlotsTest`; `PartnerCentralUrlsTest`, `Nd*ClientTest`
(`MockRestServiceServer`); `ManifestControllerTest` for the three icon branches; `BundledAssetsTest` / `PwaAssetsTest`.
The one `@SpringBootTest` is `SecurityFilterChainTest`: it checks that `AccessTokenRenewalFilter` runs before
`JwtAuthenticationFilter`; everything else stays a plain unit test.

## Build

`npm`, Node v26.13.1 and esbuild 0.28.2 are installed by `frontend-maven-plugin` during `generate-resources`; a clean
build needs network for `npm ci`. `public/assets/dist/*` and `public/sw.js` are build output, never committed. Run
`mvn verify` for ktlint, tests and the coverage gate; `mvn spring-boot:run` needs a local ndopify-server and MySQL.
