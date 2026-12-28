# ndopify-esignature

Package `com.wutsi.ndopify.esignature` (port 8083, French UI): the sign, signed-contract, offer and verify pages, a
Spring Boot + Thymeleaf BFF with no database that talks to `ndopify-server` over REST. Its infrastructure (`TenantContext`,
`TenantFormatter`, REST interceptors, `NdTenantClient`, access-token and JWT classes) comes from `ndopify-web-core`;
it depends on `ndopify-dto` and `ndopify-web-core` only, never on partner-central. It has no asset build (no
`frontend-maven-plugin`, no `src/main/assets/`): `public/assets/js/esignature.js` and `public/assets/css/esignature.css`
are served as written.

> **Scope:** conventions and rules only — a line stays only if it is a rule an agent could break and no test or KDoc
> enforces (`DOC-3`). Budget: 16,000 B (`DOC-7`).

## Code Organization

Same layout as Partner Central's, with five pages:

- `ui/signin/` — `SignInSteps`, the e-mail → code steps shared by the sign, contract and offer pages, their
  forms (`OtpForm`, `VerifyForm`), `OtpLockMessage`, and the session's `PendingSignIn` (a `linkKey`, the e-mail, the
  expiry) and `SignedOutNotice` (a completed answer's outcome, shown once after it signs the party out).
  `ui/sign/` — `SignController`, `SignForm`, `SignViews` → `SignView`. `ui/contract/` —
  `ContractController` (`/contracts/{contractPartyId}`, the signed contract and its renewal), `ContractViews` →
  `ContractView`. `ui/offer/` — `OfferSignController`, its forms
  (`OfferSignForm`, `OfferRefuseForm`), `OfferSignViews` → `OfferSignView`, and `OfferLabels`. `ui/verify/` —
  `VerifyController` / `VerifyView` and `VerifyOfferController` / `VerifyOfferView`. `ui/layout/` — `TenantAdvice`,
  `HttpClientErrorHandler`, `ServerErrors` (an error's code and the status-and-code warn log).
- `client/ndopify/` — `NdOtpClient`, `NdAuthClient`, `NdContractClient`, `NdOfferClient`, `NdListingClient`,
  `NdLocationClient`; `client/` — `ContractContentClient` (+ `ContractContent`), which downloads a contract's content.
- `config/` — security (the only public paths), REST clients, `Clock`, `NoStoreFilter` (`no-store` on `/sign/` and
  `/offers/`), and `WebCoreConfiguration`: the web-core beans
  (`TenantContext` on `TenantPortal.E_SIGNATURE`, `AccessTokenService` on `__nes_access_token`, `JwtDecoder`
  accepting only `ApplicationCode.E_SIGNATURE`) and `@Import(NdTenantClient, LocationCache)`.

Templates: `templates/sign.html`, `templates/contract.html`, `templates/offer.html`, `templates/verify.html`,
`templates/verify-offer.html`, `templates/error/`; one script, `public/assets/js/esignature.js`, which only enhances.

## Testing Patterns

As Partner Central's: plain unit tests (no MySQL, no server), `MockMvc` standalone controller tests, real-Thymeleaf
template tests, view-model tests, `SignInStepsTest`, and `MockRestServiceServer` client tests. Fixtures:
`TenantFixtures`, `SignFixtures`, `OfferFixtures`.
The one `@SpringBootTest` is `SecurityConfigurationTest`.
A change to what the sign, contract, offer or verify pages may show needs a template test asserting it isn't rendered.

## Pages

- The tenant is resolved by `TenantContext` matching the request URL against each active tenant's
  `eSignaturePortalUrl` (not `partnerCentralUrl`). `ui/layout/TenantAdvice` puts it in the model of this
  app's controllers as `tenant`, for the header's logo. The error pages, rendered by Spring Boot's own controller, don't
  get it: they must render without a tenant, with Ndopify's `logo.png`.
- The JWT is kept in the HTTP-only `__nes_access_token` cookie (`Path=/`, for as long as the token: 1 hour,
  ndopify-server's `e-signature` TTL) and decoded by
  `JwtAuthenticationFilter`, like Partner Central's.
- `SecurityConfiguration` permits only `/assets/**`, `/sign/**`, `/contracts/**`, `/offers/**`, `/verify/**`,
  `/actuator/health` and `/error`; every other path is denied (nothing else is served). The 403 / 404 pages (`templates/error/`) show the
  logo only, no account menu. `TenantAdvice` is restricted to `ui/`: the health probe must answer without a lookup.
- `ContractContentClient` downloads the contract's `contentUrl` (HTML only; null on any failure, and the page then
  can't sign) through the plain `contentRestClient` bean (a hand-built `RestClient`, not the Spring builder), so the
  `Authorization` / `X-Tenant-ID` interceptors never reach a storage URL.
- Signed out, a page shows nothing of the contract or the offer: the intro asks for the e-mail the link went to,
  `POST /otp` records a `PendingSignIn` in the session, and `?step=code` shows only while that pending sign-in is for
  **this** link. The e-mail is read from the session, never the form; the three pages share `SignInSteps`, keyed per
  link (`{contractPartyId}`, `contract:{contractPartyId}`, `offer:{linkId}`), so a sign-in
  started from a contract never opens an offer's code step, nor the other way round.
  A locked account, a wrong code and a throttled request answer with the wait, the remaining attempts and the retry
  delay from the error's data, never the lock's wording for a throttle.
- Signed in, the contract is found by a `contract-party-id` search that ndopify-server restricts to the caller's
  party, and the offer by its link id (`NdOfferClient.getByLink`), never its number: another party's is the blocked
  view with no data, and an unknown offer is the 404 page (an unknown contract party reads as
  another party's).
- The contract's HTML is downloaded, sanitized with Jsoup `Safelist.relaxed()` (plus the MJML layout attributes) and
  rendered with `th:utext` from the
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
