# ndopify-esignature

Package `com.wutsi.ndopify.esignature` (port 8083, French UI): the contract sign page and the offer page, a Spring Boot
+ Thymeleaf BFF with no database that talks to `ndopify-server` over REST. Its infrastructure (`TenantContext`,
`TenantFormatter`, REST interceptors, `NdTenantClient`, access-token and JWT classes) comes from `ndopify-web-core`;
it depends on `ndopify-dto` and `ndopify-web-core` only, never on partner-central. The build and assets are Partner
Central's *Assets*.

> **Scope:** conventions and rules only — a line stays only if it is a rule an agent could break and no test or KDoc
> enforces (`DOC-3`). Budget: 16,000 B (`DOC-7`).

## Code Organization

Same layout as Partner Central's, with four pages:

- `ui/signin/` — `SignInSteps`, the e-mail → code steps shared by the contract and offer pages, their forms
  (`OtpForm`, `VerifyForm`), `OtpLockMessage` and the session's `PendingSignIn` (a `linkKey`, the e-mail, the expiry).
  `ui/sign/` — `SignController`, `SignForm`, `SignViews` → `SignView`. `ui/offer/` — `OfferSignController`, its forms
  (`OfferSignForm`, `OfferRefuseForm`), `OfferSignViews` → `OfferSignView`, and `OfferLabels`. `ui/verify/` —
  `VerifyController` / `VerifyView` and `VerifyOfferController` / `VerifyOfferView`. `ui/layout/` — `TenantAdvice`,
  `HttpClientErrorHandler`, `ServerErrors` (an error's code and the status-and-code warn log).
- `client/ndopify/` — `NdOtpClient`, `NdAuthClient`, `NdContractClient`, `NdOfferClient`, `NdListingClient`,
  `NdLocationClient`; `client/` — `ContractContentClient` (+ `ContractContent`), which downloads a contract's content.
- `config/` — security (the only public paths), REST clients, `Clock`, and `WebCoreConfiguration`: the web-core beans
  (`TenantContext` on `TenantPortal.E_SIGNATURE`, `AccessTokenService` on `__nes_access_token` for 1 hour, `JwtDecoder`
  accepting only `ApplicationCode.E_SIGNATURE`) and `@Import(NdTenantClient)`.

Templates: `templates/sign.html`, `templates/offer.html`, `templates/verify.html`, `templates/verify-offer.html`,
`templates/error/`; one script, `public/assets/js/esignature.js`, which only enhances.

## Testing Patterns

As Partner Central's: plain unit tests (no MySQL, no server), `MockMvc` standalone controller tests, real-Thymeleaf
template tests, view-model tests, `SignInStepsTest`, and `MockRestServiceServer` client tests. Fixtures:
`TenantFixtures`, `SignFixtures`, `OfferFixtures`.
A change to what the sign, offer or verify pages may show needs a template test asserting it isn't rendered.

## Pages

- The tenant is resolved by `TenantContext` matching the request URL against each active tenant's
  `eSignaturePortalUrl` (not `partnerCentralUrl`). `ui/layout/TenantAdvice` puts it in every page's model as `tenant`
  (error pages included), for the header's logo (falling back to Ndopify's `logo.png`); null when it can't be
  resolved, so an error page still renders.
- The JWT is kept in the HTTP-only `__nes_access_token` cookie (`Path=/`, 1 hour) and decoded by
  `JwtAuthenticationFilter`, like Partner Central's.
- `SecurityConfiguration` permits only `/assets/**`, `/sign/**`, `/offers/**`, `/verify/**`, `/actuator/health` and
  `/error`; every other path is denied (nothing else is served). The 403 / 404 pages (`templates/error/`) show the
  logo only, no account menu. `TenantAdvice` is restricted to `ui/`: the health probe must answer without a lookup.
- `NdContractClient` gets, searches (incl. `contract-party-id`), signs and reads a signature; `NdOfferClient` has
  `getByLink` (null on a 404), `sign`, `refuse`, `approve`, `refuseByOwner` and `getSignature` (null only on 404
  `OFFER_SIGNATURE_NOT_FOUND`); `NdListingClient` / `NdLocationClient` feed the offer page's property line.
  `ContractContentClient` downloads the contract's `contentUrl`: HTML only, sanitized with Jsoup `Safelist.relaxed()`
  (the page renders it with `th:utext`), null on any failure (the page then can't sign), through the plain
  `contentRestClient` bean (`RestClient.create()`, not the Spring builder) so the `Authorization` / `X-Tenant-ID`
  interceptors never reach a storage URL.
- Signed out, a page shows nothing of the contract or the offer: the intro asks for the e-mail the link went to,
  `POST /otp` records a `PendingSignIn` in the session, and `?step=code` shows only while that pending sign-in is for
  **this** link. The e-mail is read from the session, never the form; both pages share `SignInSteps`, keyed per link
  (`offer:{linkId}`), so a sign-in started from a contract never opens an offer's code step, nor the other way round.
  A locked account, a wrong code and a throttled request answer with the wait, the remaining attempts and the retry
  delay from the error's data, never the lock's wording for a throttle.
- Signed in, the contract is found by a `contract-party-id` search that ndopify-server restricts to the caller's
  party, and the offer by its link id (`NdOfferClient.getByLink`), never its number: another party's is the blocked
  view with no data, and an unknown one is the 404 page.
- The contract's HTML is downloaded, sanitized with Jsoup `Safelist.relaxed()` and rendered with `th:utext` from the
  view only; its `contentHash` is the SHA-256 of the raw bytes downloaded, never of the sanitized HTML. A sign request
  carries the hash of what the signer was shown: a 409 `*_CONTENT_MISMATCH` re-renders the step with the new content
  and "Le contrat a été modifié depuis son affichage…", and nothing is signed.
- A signature is the party's own act: the URL's contract party, the consumer's `remoteAddr` (from
  `server.forward-headers-strategy: native`, never the raw `X-Forwarded-For`) and `User-Agent`, and a required
  consent. No consent sends nothing.
- The verify pages (`/verify/{contractId}/{signatureHash}` and `/verify/offers/{offerId}/{signatureHash}`) are public:
  no session, no cookie of their own, no `<script>`, `noindex` and `no-referrer`, HTTP 200 for both states. The hash
  is normalized and must be 64 hex characters (a numeric id for an offer), else invalid without a call. Only the
  server's `*_SIGNATURE_NOT_FOUND` is the invalid view; any other error (5xx, another 404, I/O) is thrown to the error
  page, **never** shown as "not valid". Each shows only the number, the signer's legal name, the date and time and the
  hash — never the terms, the documents or a link to the contract or the offer.
- The offer page shows no contact detail and no identity of the listing's agent or owner, never "vérifié", and never a
  final-PDF promise. *Signer l'offre* / *Refuser l'offre* stay `aria-disabled` until the consent box is ticked
  (`data-consent`), the server's consent error being the no-JS fallback.
- One template per page, rendering only the current step, one `<form method="post">` per action so every step posts
  without JavaScript (a resend button with `form="resend-form"`, since forms cannot nest). Dates and amounts are already
  formatted by `TenantFormatter`: print them as-is. `esignature.js` only enhances and keeps no state.
- Prototype baseline: `docs/prototype/esignature/` (root *Prototypes*), never served; a UI story ports its PRD's
  `.bir/prd/<NNN>-<slug>/prototype/` into `templates/`, the only served pages, and folds it back into the baseline.
