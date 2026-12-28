# ndopify-web-core

[![main](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-web-core-main.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-web-core-main.yml)
[![pull_request](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-web-core-pr.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-web-core-pr.yml)
[![JaCoCo](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-web-core-jacoco.svg)](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-web-core-jacoco.svg)

A library (jar, no `Application`, not deployed) holding the infrastructure shared by the three web apps:
[ndopify-partner-central](../ndopify-partner-central), [ndopify-esignature](../ndopify-esignature) and
[ndopify-web](../ndopify-web). It depends only on `ndopify-dto`, never on `ndopify-server` nor on a web app.

## Contents

Package `com.wutsi.ndopify.web.core`:

| Class / package | Purpose |
|-----------------|---------|
| `service/TenantContext`, `service/TenantPortal` | Finds the tenant whose URL for a portal (`partnerCentralUrl`, `eSignaturePortalUrl`, `publicPortalUrl`) prefixes the request URL. Not a `@Service`: each app declares it with its own portal. |
| `service/TenantFormatter` | Dates, times and amounts in the tenant's formats, locale and time zone. Every date or amount shown by a web app goes through it. |
| `service/LocationCache` | In-memory cache of the cities and neighbourhoods by id, 1 hour. A `@Service` each app `@Import`s. |
| `service/FormGuard` | The public forms' anti-bot check: a honeypot field and a minimum fill time. |
| `client/ndopify/NdTenantClient` | `GET /v1/tenants`, on the app's plain `RestTemplate` bean (tenants are global reference data). |
| `client/ndopify/NdTokenClient` | `POST /v1/auth/refresh`, on the same plain `RestTemplate`: returns the renewed access token. |
| `client/Parallel` | Runs a page's independent REST calls on virtual threads, re-binding the request the interceptors read. |
| `client/LoggingClientHttpRequestInterceptor`, `client/TenantIdClientHttpRequestInterceptor`, `client/AuthorizationClientHttpRequestInterceptor` | Added by each app's `RestConfiguration` to its `RestClient.Builder`. |
| `service/security/AccessTokenService` | The access-token cookie (`HttpOnly`, `SameSite=Lax`, `Secure` over HTTPS), kept until the token's `exp`. Each app passes its own cookie name. |
| `service/security/JwtDecoder`, `JwtAuthenticationFilter`, `JwtAuthentication` | Reads the token's claims without checking the signature; each app accepts only its own `ApplicationCode`. ndopify-server checks the signature on every call. |
| `service/security/AccessTokenRenewalFilter` | Renews the cookie's token once a day through `NdTokenClient`. Opt-in: Partner Central and `ndopify-web` add it to their security chain. |

What stays in each web app: `ClockConfiguration`, `RestConfiguration`, `SecurityConfiguration`, its domain clients,
its own `CurrentParty` / `CurrentAgent` and its UI.

## Build & Test

```bash
cd modules/ndopify-web-core
mvn verify
```

Tests are plain unit tests (no Spring context, no MySQL): `MockRestServiceServer` for the clients and interceptors,
`MockHttpServletRequest` for `TenantContext`, and `TenantFixtures.TENANT` for `TenantFormatter`.

## Versioning

Not released or published, like [ndopify-dto](../ndopify-dto/README.md#versioning): the web apps build it from
source, so a change here ships in the same pull request as the code that uses it.
