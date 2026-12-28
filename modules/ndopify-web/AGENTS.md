# ndopify-web

The public marketing site (port 8082, French UI): a Spring Boot + Thymeleaf app with no database, deployed to Heroku
(`Procfile`, `ndopify-web-main.yml`). It reads the tenant (`GET /v1/tenants`), a PUBLISHED, SOLD or RENTED listing with
its images and `/v1/locations`, all without a token, and its calls to action link to Partner Central's public wizards.
Its infrastructure (`TenantContext`, `TenantFormatter`, logging and `X-Tenant-ID` interceptors, `NdTenantClient`) comes
from `ndopify-web-core`, minus sign-in, except one: a `public-portal` token (`?token=`, see `MatchController` and
`VisitController`) is kept in the `__nweb_access_token` cookie and sent as the bearer token to read and answer the
match or to request or cancel the visit; any other token is signed out. A 401 clears it
(`HttpClientErrorHandler`), and `AccessTokenRenewalFilter` renews it. A `nonRenewable` customer link lives 30 days:
refresh answers 409, which the filter ignores, and the visitor keeps the token until its own `exp`; a legacy link
without that claim keeps its `exp` when renewed.

> **Scope:** conventions and rules only — a line stays only if it is a rule an agent could break and no test or KDoc
> enforces (`DOC-3`). Budget: 16,000 B (`DOC-7`).

## Code Organization

Package `com.wutsi.ndopify.web`:

- `ui/home/` (`/`, the goal picker, and `/louer`), `ui/buyer/` (`/acheter`), `ui/owner/` (`/owner`, `/owner/sell`) and
  `ui/agent/` (`/agent`); each landing page builds its call to action with
  `ui/layout/PartnerCentralUrls.of(tenant, path)`, left out when the tenant has no `partnerCentralUrl`.
- `ui/listing/` — a listing's public page at its `Listing.url` (`/<city>/<neighborhood>/listing/<id>/<slug>`):
  `ListingController` (another path to the same id → 301), `ListingPages` builds the `ListingPage` view (every text
  formatted, never `agentRemarks`); its body is `fragments/listing-body.html`, shared with the match page.
- `ui/match/` — `MatchController`, the link of the proposition e-mail (`/match/{id}?token=`).
- `ui/visit/` — `VisitController`, the link of the *visite* e-mail (`/visits/{id}?token=`).
- `ui/confirmmandate/` — `ConfirmMandateController`, the link of a mandate's confirmation e-mail
  (`/confirm-mandate?token=`): that token is the link's own, never kept in the cookie.
- `ui/pwa/` — `ManifestController` (see *Assets and PWA*).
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
  `POST /listings/*/interest`, the match and visit paths, `/confirm-mandate`, `POST /logout`, `/assets/**`,
  `/sw.js`, `/offline.html`,
  `/manifest.json`, `/actuator/health` and `/error` (everything else is denied: a new page must be added there);
  `RestConfiguration`, `ClockConfiguration`, `ParallelConfiguration`, `AssetCacheConfiguration` and
  `WebCoreConfiguration` (`TenantContext` on `TenantPortal.PUBLIC_PORTAL`, `@Import` of `NdTenantClient`,
  `NdTokenClient` and `LocationCache`).

## Cross-cutting rules

Each page's states, redirects and flashes are in its controller's and `*Pages`' KDoc and tests; these are the rules
they must keep.

- **What a page may show**: the listing, match and visit pages build the listing from `ListingPages` only, so never its
  `agentRemarks`. A visit page never shows the exact address or map (city, neighbourhood and landmark only), and
  the customer's check-in code only on a CONFIRMED visit. No page states a visit fee (root *Visit fee*).
  A SOLD or RENTED listing keeps its page, marked *Vendu* / *Loué*, at its last published price — never a closing price,
  never *Sous offre* — with no call to action. No page promises the Pass Visite: visits are organised by the agent.
- **The interest form never tells a visitor more than its outcome**: a filled `website` honeypot and a 409
  `MANDATE_RATE_LIMITED` show the same waiting screen as a success, and an e-mail that already has a SEARCH gets the
  same confirmation as a new one. `ListingInterestRules` is the validation (French messages).
- **Link tokens**: a match or visit link's `?token=` always replaces the cookie (the newest link wins; login CSRF is
  the accepted risk, the link being the customer's credential) and is stripped from the address; a value that isn't
  JWT-shaped is never set as a cookie and keeps the existing one. Signed out or a 401 is the link's *expired* page, a
  403 *not-yours*, a 404 the app's 404.
- **Answers are final**: a match answered (ACCEPTED / REJECTED) or a visit's feedback given never shows its form again;
  a second answer's 409 just reloads the page. Visit feedback is never required (a missing reason is `OTHER`) and
  works without JavaScript. There is no check-in UI.
- **A gone object is not an error**: a listing, agent or customer that ndopify-server no longer serves leaves its card
  out (a gone agent is "votre agent"); the rest of the page renders.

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
- `sw.js` is generated, handles navigations network-first to `/offline.html`, precaches only that page and `logo.png`, and on
  activate deletes only its own `nweb-offline-` caches. `/offline.html` is self-contained.
- HTML and API responses are never cached: they carry a customer's token and personal data.

## Prototype

Baseline: `docs/prototype/web/` (root *Prototypes*), never served. A UI story ports its PRD's
`.bir/prd/<NNN>-<slug>/prototype/` (on the `bir` branch) into the templates and folds it back into the baseline.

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
