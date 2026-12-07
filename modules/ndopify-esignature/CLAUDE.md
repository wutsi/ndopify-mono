# ndopify-esignature

Package `com.wutsi.ndopify.esignature` (port 8083, French UI): the contract sign page and the offer page, a Spring Boot + Thymeleaf BFF with
no database that talks to `ndopify-server` over REST. Its infrastructure (`TenantContext`, `TenantFormatter`, the REST
interceptors, `NdTenantClient`, the access-token and JWT classes) comes from `ndopify-web-core` (package
`com.wutsi.ndopify.web.core`); it depends on `ndopify-dto` and `ndopify-web-core` only, never on partner-central.

## Code Organization

Same layout as Partner Central (see `modules/ndopify-partner-central/CLAUDE.md`), with four pages:

- `ui/signin/` — `SignInSteps`, the e-mail → code steps shared by the contract and the offer pages, their forms
  (`OtpForm`, `VerifyForm`), `OtpLockMessage` and the session's `PendingSignIn` (`nes.pending-sign-in`: a `linkKey`,
  the e-mail, the expiry). `ui/sign/` — `SignController`, `SignForm`, and `SignViews` → `SignView` (picks the step and
  formats the dates). `ui/offer/` — `OfferSignController`, its forms (`OfferSignForm`, `OfferRefuseForm`),
  `OfferSignViews` → `OfferSignView`, and `OfferLabels` (Partner Central's offer words, kept here). `ui/verify/` —
  `VerifyController` / `VerifyView` and `VerifyOfferController` / `VerifyOfferView`. `ui/layout/` — `TenantAdvice`,
  `HttpClientErrorHandler`, `ServerErrors` (an error's code, the status-and-code warn log).
- `client/ndopify/` — `NdOtpClient`, `NdAuthClient`, `NdContractClient`, `NdOfferClient`, `NdListingClient`,
  `NdLocationClient`; `client/` — `ContractContentClient`
  (+ `ContractContent`), which downloads a contract's content.
- `config/` — security (the only public paths), REST clients, `Clock`, and `WebCoreConfiguration`: the web-core beans
  (`TenantContext` on `TenantPortal.E_SIGNATURE`, `AccessTokenService` on `__nes_access_token` for 1 hour, `JwtDecoder`
  accepting only `ApplicationCode.E_SIGNATURE`) and `@Import(NdTenantClient)`.

Templates: `templates/sign.html`, `templates/offer.html`, `templates/verify.html`, `templates/verify-offer.html`,
`templates/error/`; one script,
`public/assets/js/esignature.js`, which only enhances.

## Testing Patterns

As Partner Central's: plain unit tests (no MySQL, no server), `MockMvc` standalone controller tests
(`SignControllerTest`, `OfferSignControllerTest`, `VerifyControllerTest`, `VerifyOfferControllerTest`), real-Thymeleaf
template tests (`SignTemplateTest`, `OfferSignTemplateTest`, `VerifyTemplateTest`, `VerifyOfferTemplateTest`,
`ErrorTemplateTest`), view-model tests (`SignViewsTest`, `OfferSignViewsTest`), `SignInStepsTest`, and
`MockRestServiceServer` client tests (`Nd*ClientTest`, `ContractContentClientTest`). Fixtures: `TenantFixtures`,
`SignFixtures`, `OfferFixtures`. A change to what the sign, offer or verify pages may show (see the rules below) needs
a template test asserting it isn't rendered.

## Pages

- Tenant is resolved by `TenantContext` (web-core) matching the request URL against each active tenant's
  `eSignaturePortalUrl` (not `partnerCentralUrl`). `ui/layout/TenantAdvice` puts it in every page's model as `tenant`
  (error pages included), for the header's logo (`logoUrl`, falling back to Ndopify's `logo.png`); null when it can't
  be resolved, so that an error page still renders.
- The JWT is kept in the HTTP-only `__nes_access_token` cookie (`AccessTokenService`, `Path=/`, 1 hour like the token's
  TTL) and decoded by `JwtAuthenticationFilter`, like Partner Central's.
- `SecurityConfiguration` permits only `/assets/**`, `/sign/**`, `/offers/**`, `/verify/**`, `/actuator/health` and `/error`; every
  other path is denied (nothing else is served). The 403 / 404 pages (`templates/error/`) show the logo only, no
  account menu. `TenantAdvice` is restricted to `ui/`: the health probe must answer without a tenant lookup.
- `client/ndopify/` holds the ndopify-server clients: `NdOtpClient` / `NdAuthClient` (as Partner Central's),
  `NdContractClient` (get, search incl. `contract-party-id`, `sign`, `getSignature`), `NdOfferClient` (`getByLink`, null
  on a 404; `sign`, `refuse`, `approve`, `refuseByOwner`; `getSignature`, null only on 404 `OFFER_SIGNATURE_NOT_FOUND`),
  `NdListingClient` / `NdLocationClient` (the offer page's property line only); the global `NdTenantClient` is web-core's.
  `client/ContractContentClient` downloads the contract's `contentUrl`: HTML only, sanitized with Jsoup
  `Safelist.relaxed()` (the page renders it with `th:utext`), null on any failure (the page then can't sign), through
  the plain `contentRestClient` bean (`RestClient.create()`, not the Spring builder) so that the `Authorization` /
  `X-Tenant-ID` interceptors never reach a storage URL.
- The sign page is `SignController` (`ui/sign/`), one page (`templates/sign.html`, view model `SignView` in `view`,
  plus `contractPartyId`), all under `/sign/{contractPartyId}`, built like Partner Central's login. Signed out,
  nothing about the contract is shown: the intro asks for the e-mail the link was sent to, `POST /otp` (trimmed,
  lowercased; `resend=true` reuses the pending one) sends a code and records a `PendingSignIn` (this link's key, its
  `contractPartyId`, e-mail, expiry) in the session (`SignInSteps`, shared with the offer page), and `?step=code` only shows while it's there for **this** link;
  `POST /verify` reads the e-mail from it (never the form) and authenticates with `ApplicationCode.E_SIGNATURE`.
  A 404 `USER_NOT_FOUND` (OTP) or 409 `AUTH_ACCESS_DENIED` (auth) is "Aucun contrat pour cette adresse".
  Both `/otp` and `/verify` answer a locked account's 409 `AUTH_ACCOUNT_LOCKED` with the wait
  (`OtpLockMessage.locked`, from `error.data.lockedUntil`), and a wrong code with the attempts it leaves
  (`OtpLockMessage.invalid`, from `error.data.remainingAttempts`). The intro step answers a refused code request
  (429 `AUTH_RATE_LIMITED`) with `OtpLockMessage.throttled`, from `error.data.retryAt`: « Trop de demandes de code.
  Réessayez dans N minutes. », or the vager sentence without a readable `retryAt` — never the lock's wording, since
  the account is not blocked.
  Signed in (a `JwtAuthentication`), the contract is found by `search(contract-party-id)`, which ndopify-server
  restricts to the caller's party: none is the `not-yours` blocked view, with no contract data. `SignViews.build` then
  picks the step: done (signed, `?step=done`), blocked (`signed`, `not-required`, `cancelled`, `expired` incl. a
  deadline already past, `unavailable`), else `sign`, the only one that fetches the content (`ContractContentClient`),
  and signable (`canSign`) only with it. `POST /` rebuilds the sign view (fetching the content again) and signs only
  if it's still the `sign` step (else `?step=done`, without signing), `canSign`, and the form's hidden `contentUrl`
  (`SignView.contentUrl`, the version shown; only compared, never used to find anything) is still the contract's: else
  the sign step again, with the new content, and "Le contrat a été modifié depuis son affichage…". Then it needs
  `consent=yes`, signs as the URL's contract party with the
  `remoteAddr` (the client's behind a proxy: `server.forward-headers-strategy: native`, never the raw `X-Forwarded-For`), the `User-Agent` and the `contentHash` of the content fetched
  (`ContractContentClient.fetch` returns a `ContractContent`: the sanitized HTML plus the SHA-256 of the raw bytes
  downloaded, never of the sanitized HTML), and goes to `?step=done`, also on a 403 / 404 / 409 (but a 409
  `CONTRACT_CONTENT_MISMATCH`, shown as "Le contrat a été modifié…" on the sign step; a `*:version-conflict` one, nothing
  signed (written meanwhile, or a lock not acquired), shown on the sign step to retry; a double tap's `CONTRACT_PARTY_ALREADY_SIGNED`: the done or blocked view says which). `POST /logout` ("Utiliser une
  autre adresse") clears the cookie and the session. Its warn logs carry ndopify-server's status and error code only,
  never the response body (which can name the e-mail).
- `templates/sign.html` renders only the current step (`th:if` on `view.step`), "Étape N sur 3" included, one
  `<form method="post">` per action (intro `/otp`, code `/verify`, resend `/otp` with `resend=true`, sign `/`, logout
  `/logout`; the resend button sits in the code form with `form="resend-form"`, since forms can't nest), so every step
  posts without JS. `view` dates are already formatted by `TenantFormatter`: print them as-is. Nothing of the contract
  in the intro / code steps; the contract's HTML goes through `th:utext` from `view.contentHtml` only (sanitized by
  `ContractContentClient`). No WhatsApp number, no signed-copy promise, no "Précédent" on the intro.
  `public/assets/js/esignature.js` only enhances (digit sync + "Suivant", consent enabling, busy state against double
  submit, focus on the code field / confirmation heading); it keeps no state. `SignTemplateTest` renders the template
  with a real Thymeleaf engine.
- The verify page is `VerifyController` (`ui/verify/`, `templates/verify.html`, view model `VerifyView` in `view`),
  `GET /verify/{contractId}/{signatureHash}`: the page the signed PDF's QR code opens. **Public**: no session, sets no cookie of its own
  (`JwtAuthenticationFilter` still clears an expired token's; a signed-in visitor's valid token is forwarded on the
  `getSignature` call, harmless: the tenant comes from the host), no JS (no `<script>`), `noindex` and `no-referrer`, HTTP 200 for both states. The hash is normalized
  (`trim().lowercase()`); one that isn't 64 hex characters is invalid without calling ndopify-server. Otherwise
  `NdContractClient.getSignature` (`GET /v1/contracts/{id}/signatures/{hash}`): only ndopify-server's 404 `CONTRACT_SIGNATURE_NOT_FOUND` (null) is the invalid view, any
  other error (5xx, any other 404 such as an unknown route or a proxy's, other 4xx, I/O) is thrown to Spring Boot's error page, **never** shown as "not valid". Valid
  whatever the contract's status (the server decides), and the hash printed is the URL's, only once the server matched
  it. It shows only the contract number, the signer's legal name, the date and time (`TenantFormatter`) and the hash:
  never add more, and no link to the signed PDF (whoever has a QR code, ex: a photo of one page, would get the whole
  contract).
- The offer page is `OfferSignController` (`ui/offer/`), one page (`templates/offer.html`, view model
  `OfferSignView` in `view`, plus `linkId`), all under `/offers/{linkId}` (the offer's random link id, never its
  number). Signed out, nothing of the offer: the same e-mail → code steps as the contract page (`SignInSteps`, link key
  `offer:{linkId}`, so a sign-in started from a contract link never opens an offer's code step, nor the other way
  round), worded for an offer ("Aucune offre pour cette adresse…"). Signed in, `NdOfferClient.getByLink`, which
  ndopify-server answers to the offer's buyer, or to its owner from the transmit on: its 403 is the `not-yours` view
  (no offer data, *Se déconnecter*),
  its 404 the 404 page. `OfferSignViews.build` picks the step from the status: `AWAITING_BUYER` → `sign` (or the
  refusal form), `expired` once its deadline is past even if the job hasn't run; `BUYER_SIGNED` → `signed` (the proof:
  date and time, hash, the server's QR image linking to `verifyUrl`, then the conditions signed); `BUYER_REFUSED`,
  `WITHDRAWN`, `EXPIRED` → their closed alert, nothing of the offer. The sign step shows the offer number, type, the
  property (listing type, rooms and place, read from the public listing; "Annonce n° …" when it can't be read), the
  buyer, the frozen terms and documents' figures in full amounts, the negotiation-document sentence, the signer, the
  date, the deadline (**a date only**), and one POST form with the consent box (label « J'ai lu l'offre et j'accepte
  d'y répondre électroniquement. », hint « Cochez la case pour pouvoir signer ou refuser. Nous enregistrons la date,
  l'heure et l'appareil utilisés. », verbatim), the hidden `contentHash` and two submits, `action=sign|refuse`.
  `POST /` rebuilds the view and answers only from the sign step (else `?step=done`); without `consent=yes` it renders
  the sign step with the box's error ("Offre non signée" / "Offre non refusée"), nothing sent. `sign` →
  `NdOfferClient.sign` (hidden hash, `remoteAddr`, `User-Agent`) → `?step=done` with the `signed` flash; `refuse` →
  the refusal's confirmation (no call), whose `POST /refuse` (consent, hash, *Précisions* ≤ 500) → `NdOfferClient.refuse`
  → `?step=done` with the `refused` flash. A 409 `OFFER_CONTENT_MISMATCH` (or no hash posted) is the sign step again
  with « Offre mise à jour », any other 403 / 404 / 409 `?step=done` (the page shows the actual state), anything else
  the step again with the retry sentence. Never a contact detail or the identity of the listing's agent or owner,
  never "vérifié", never a final-PDF promise (#521). `esignature.js` keeps *Signer l'offre* and *Refuser l'offre*
  `aria-disabled` until the box is ticked (`data-consent-scope` / `data-consent` / `data-consent-submit`); without it,
  the server's consent error is the fallback. A 401 on `/offers/{linkId}/…` signs out back to the link's intro. The
  owner's steps (#516, picked from `offer.callerRole`), his deadline and the shared expired state (#518), and the
  buyer's read of the owner's answer are in `OfferSignView` / `OfferSignViews`; no PDF promise (#521) reaches the page.
- The offer verify page is `VerifyOfferController` (`templates/verify-offer.html`, `VerifyOfferView`),
  `GET /verify/offers/{offerId}/{signatureHash}`: the page the QR code beside an offer signature opens. The contract
  verify page's rules, for an offer: public, no session, no `<script>`, `noindex`, `no-referrer`, HTTP 200 for both
  states; a hash that isn't 64 hex characters (or an id that isn't a number) is invalid without a call; only
  `OFFER_SIGNATURE_NOT_FOUND` is "not valid", any other error is thrown to the error page. It shows only the offer
  number, the signer, the date and time and the hash: never the terms, the documents, nor a link to the offer.
- `src/main/html/` (`sign.html`, `offer.html`, `verify.html`, `verify-offer.html` + assets) is the prototype: never
  serve it, and never delete or "clean up" anything in it; the served pages are the `templates/`. `offer.html` and
  `verify-offer.html` are the #515 port of the approved PRD-001 prototype (`docs/prd/001-offer-process/prototype/`);
  its `esignature.js` switches their states with `?state=` (and `?flash=`).
