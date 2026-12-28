# ndopify-esignature

[![main](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-esignature-main.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-esignature-main.yml)
[![pull_request](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-esignature-pr.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-esignature-pr.yml)
[![JaCoCo](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-esignature-jacoco.svg)](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-esignature-jacoco.svg)

E-signature portal — the pages where a contract's parties (customers, landlords…) read and sign the contract they
were asked to sign and follow its renewal, and where the buyer and the owner answer an offer.
Server-side rendered with Kotlin + Spring Boot + Thymeleaf, UI in French.

It has no database: every read/write goes to [ndopify-server](../ndopify-server) over REST, using the shared
contracts from [ndopify-dto](../ndopify-dto) and the infrastructure from
[ndopify-web-core](../ndopify-web-core). It never depends on
[ndopify-partner-central](../ndopify-partner-central); both are built on `ndopify-web-core`, minus the agent and
sign-up parts here.

## Features

- **Sign page** (`ui/sign/SignController`) — one page, `templates/sign.html`, all under `/sign/{contractPartyId}`: the
  link e-mailed by ndopify-server when a contract's signature is requested (`{eSignaturePortalUrl}/sign/{contractPartyId}`).
    1. **E-mail** — signed out, nothing about the contract is shown. `POST /sign/{id}/otp` has ndopify-server e-mail a
       code to the address the link was sent to, and keeps a `PendingSignIn` (this link, e-mail, expiry) in the
       HTTP session; `resend=true` sends a new one.
    2. **Code** — `?step=code`, shown only while a sign-in is pending for **this** link. `POST /sign/{id}/verify`
       exchanges the code for an access token (`AuthType.OTP`, application `e-signature`), reading the e-mail from
       the session, never from the page.
    3. **Sign** — the contract's content (HTML, sanitized with Jsoup) with a consent checkbox. `POST /sign/{id}` signs
       as the link's contract party, with the signer's IP and user agent, then signs them out and shows a confirmation
       with nothing of the contract (`?step=done`).
       It refuses to sign a version other than the one shown ("Le contrat a été modifié depuis son affichage…").
- **Blocked views** — instead of the sign step: already signed, signature not required, cancelled, expired,
  content unavailable, and `not-yours` (the signed-in person isn't this link's party, shown without any contract data).
- **Contract page** (`ui/contract/ContractController`, `templates/contract.html`, `/contracts/{contractPartyId}`) — the
  *Gérer mon contrat* link of the renewal e-mails: after the same e-mail and code steps, the signed contract's end date and
  renewal history. `POST /contracts/{id}/stop-renewal`, after a confirmation (`?stop=1`), stops the next renewal.
- **Offer page** (`ui/offer/OfferSignController`, `templates/offer.html`, `/offers/{linkId}`) — the link of the offer
  e-mails, for both sides, after the same e-mail and code steps. The buyer signs (`POST /offers/{linkId}`) or refuses the
  offer (`POST …/refuse`); once it is transmitted to the owner, the owner approves (`POST …/approve`) or refuses it.
- **Sign-out** — `POST /sign/{id}/logout` ("Utiliser une autre adresse") and `POST /offers/{linkId}/logout` drop the
  access-token cookie and the session.
- **Verify page** (`ui/verify/VerifyController`, `templates/verify.html`) — public, no session, at
  `/verify/{contractId}/{signatureHash}`: the URL the QR code printed next to a signature in the signed PDF opens. It
  shows the contract number, the signer's name, the date and time of the signature, and the hash (no download of the signed PDF: the page is public), from
  ndopify-server's `GET /v1/contracts/{id}/signatures/{hash}`. A malformed hash is reported invalid without calling
  ndopify-server; ndopify-server's 404 `CONTRACT_SIGNATURE_NOT_FOUND` is invalid too, and both are HTTP 200. Any other error, incl. any other 404 (unknown route, proxy), shows an error page, never "invalid".
- **Offer verify page** (`ui/verify/VerifyOfferController`, `templates/verify-offer.html`) — the same for an offer's
  signature, at `/verify/offers/{offerId}/{signatureHash}`, from `GET /v1/offers/{id}/signatures/{hash}`.

Every step posts without JavaScript; `public/assets/js/esignature.js` only enhances (code digits, consent, busy
state against double submit, focus).

## How it works

- **Authentication** — the access token is stored in the `__nes_access_token` HTTP-only cookie (`AccessTokenService`,
  for the token's life, 1 hour) and decoded by `JwtAuthenticationFilter`; only `e-signature` tokens are accepted. `SecurityConfiguration`
  permits `/assets/**`, `/sign/**`, `/contracts/**`, `/offers/**`, `/verify/**`, `/actuator/health` and `/error`, and
  denies everything else.
  The web app's `JwtDecoder` reads the claims without checking the signature (only ndopify-server has the secret and
  checks it on each call); it is never trusted on its own.
- **Membership** — a party can sign in only once ndopify-server has given it a membership with `e-signature` access,
  which a request for signature does. An e-mail with no contract is told "Aucun contrat pour cette adresse.
  Utilisez celle qui a reçu ce lien."
- **Access** — the contract is found with `GET /v1/contracts?contract-party-id=…`, which ndopify-server restricts to
  the caller's own party. Only the party itself can sign: there's no admin bypass. An
  offer is found by its link (`GET /v1/offers/links/{linkId}`), which ndopify-server gives only to its buyer or owner.
- **Tenant resolution** — `TenantContext` picks the active tenant whose `eSignaturePortalUrl` is a prefix of the
  request URL. `ui/layout/TenantAdvice` puts it in the app's pages' model, for the header's logo (falling
  back to Ndopify's, as the error pages always do). Dates go through `TenantFormatter` (the tenant's formats, locale and time zone).
- **REST clients** (`client/ndopify/`: `NdAuthClient`, `NdContractClient`, `NdListingClient`, `NdLocationClient`,
  `NdOfferClient`, `NdOtpClient`) — like Partner Central's: every Spring-built `RestClient` gets logging,
  `Authorization` and `X-Tenant-ID` interceptors; web-core's `NdTenantClient` uses the plain `RestTemplate`.
  `client/ContractContentClient` downloads the contract's `contentUrl` through a plain `RestClient`, so that those
  headers never reach the storage.
- **Errors** — a 403 / 404 from ndopify-server that the page doesn't catch is answered with the same status
  (`ui/layout/HttpClientErrorHandler`), rendered by `templates/error/403.html` / `404.html`.

## Directory structure

```
src/main/kotlin/com/wutsi/ndopify/esignature/
    client/      REST clients for ndopify-server, the contract-content client
    config/      Spring configuration (security, REST, clock, ndopify-web-core beans)
    ui/          MVC: signin (the shared e-mail and code steps), sign, contract, offer, verify (the signature
                 verification pages), layout (tenant advice, error handler)
src/main/resources/
    templates/   Thymeleaf pages served by the app (sign.html, contract.html, offer.html, verify.html,
                 verify-offer.html, error/)
    public/      Static assets (CSS, JS, images) served under /assets
ux/journeys/     User-journey maps for the sign page
```

The prototype baseline is `docs/prototype/esignature/`, never served: a UI story's approved prototype is its PRD's
`.bir/prd/<NNN>-<slug>/prototype/`, on the `bir` branch, ported into the templates and folded back into the baseline
(see *Prototypes* in the root `AGENTS.md`).

## Environment Setup

- JDK 25, Maven 3.9+
- A running [ndopify-server](../ndopify-server) — by default on `http://localhost:8080`
  (`ndopify.server.api.base-url` in `application.yml`; the `test` and `prod` profiles read `NDOPIFY_SERVER_URL`)
- A tenant whose `eSignaturePortalUrl` matches the URL you browse to (e.g. `http://localhost:8083`), otherwise tenant
  resolution fails
- To receive OTP codes and signature requests locally, an SMTP catcher (e.g. Mailpit) for ndopify-server — see its
  README

## Running

```bash
mvn spring-boot:run          # starts on port 8083
```

In deployment, the `Procfile` runs the jar on `$PORT` (with `$JAVA_OPTS`), and the `SPRING_PROFILES_ACTIVE` config var
picks the profile.

## Build & Test

```bash
mvn package
mvn test
mvn test -Dtest=ClassName#methodName
```

Tests are unit / standalone-MockMvc level (only `SecurityConfigurationTest` starts a Spring context) and need neither
ndopify-server nor a database. The `*TemplateTest`s (ex: `SignTemplateTest`, `ErrorTemplateTest`) render the templates
with a real Thymeleaf engine (checked with jsoup), so template mistakes fail the build.

## Code Quality

```bash
mvn validate                          # ktlint check (runs automatically on build)
mvn antrun:run@ktlint-format          # auto-format
mvn verify                            # JaCoCo coverage gate (build-breaking)
```

Coverage thresholds are the parent POM's defaults (`jacoco.threshold.line` / `jacoco.threshold.class` in the root
`pom.xml`).
