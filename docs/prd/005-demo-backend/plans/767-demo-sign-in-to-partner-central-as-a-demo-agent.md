# demo: sign in to Partner Central as a demo agent — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#767](https://github.com/wutsi/ndopify-mono/issues/767) · **Epic:** #766 ·
**PRD:** [PRD-005 — Demo backend](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/005-demo-backend/README.md) · **UI:** no

**Goal:** Lay the base of `ndopify-demo`, a never-deployed, loopback-only mock of `ndopify-server` that Partner Central
calls unchanged. It has one demo tenant, a sign-in link per persona that needs no e-mail code, writes that answer but
are not kept, an explicit `501` for the routes it does not serve, and drift checks against the DTOs and the server's
OpenAPI. Its first two personas are a verified agent with nothing (`new-agent`) and an agent whose identity check was
rejected (`rejected-agent`).

**Architecture:** A Spring Boot (web MVC) Kotlin module depending on `ndopify-dto` only. `@RestController`s mirror the
server's paths and answer from an in-code `DemoWorld`, built at start from the real DTO classes with dates relative to
the start instant. A `DemoTokenService` signs HS256 tokens with 32 random bytes made at each start and held only in
memory. A `DemoAuthenticationFilter` verifies them on every non-public route. `GET /demo/sign-in` sets Partner Central's
access-token cookie and redirects to its home: a browser's `localhost` cookies are shared across ports. A new
`ndopify-server` **test** pins the server's routes in a committed list, which the demo's route test reads.

**Tech Stack:** Kotlin, Spring Boot (the reactor's version), `com.auth0:java-jwt` (already a dependency of
`ndopify-dto`), JUnit 5 + `kotlin.test` + `mockito-kotlin`, `TestRestTemplate`, bash for the start script.

**Spec:** the story body of #767 (acceptance criteria `AC1`–`AC9`, assumptions) and PRD-005 §4–§9.

## Global Constraints

- `ndopify-demo` depends on `ndopify-dto` at `${project.version}` and on nothing else of the repository. No module
  depends on it. Payloads are the real DTO classes; the mock never redeclares a wire type (`DRY-4`, `API-2`). No
  `ndopify-dto` change in this story (`API-3`, `API-5`).
- No production change to `ndopify-server` or to any web app. The only server change is one test and its committed
  resource (owner's decision, Q2) (`YAGNI-1`).
- Fixed values, each in one constant (`DRY-1`): mock port `8090`; bind address `127.0.0.1`; demo tenant id `9999`;
  token TTL `12h`; issuer `Ndopify`; Partner Central cookie `__npc_access_token`; error code
  `DEMO_NOT_IMPLEMENTED`; persona keys `new-agent`, `rejected-agent`; tenant URLs `http://localhost:8081`
  (Partner Central), `http://localhost:8082` (public), `http://localhost:8083` (e-signature).
- Tokens: HS256, a key of 32 bytes from `SecureRandom` per start, never a property, a file or a log line
  (`TRUST-1`, `TRUST-3`, `TRUST-5`, `SEC-4`). Every route requires a valid demo token except the declared public
  ones: `GET /demo/sign-in`, `GET /v1/tenants`, `GET /v1/locations`, `GET /v1/locations/{id}` and
  `POST /v1/auth/refresh`, which checks its own bearer token (`AUTH-1`).
- An unserved route or method answers `501` with `ErrorResponse(Error(code = "DEMO_NOT_IMPLEMENTED"))` and logs the
  method and path only, never the query string or a body (`SEC-5`, `PRIV-13`, `OPS-18`).
- World data is synthetic and visibly fictitious: French text, e-mails at `@demo.invalid`, phone numbers
  `+23769900000x`. City and neighbourhood names are real reference data (`PRIV-19`, `DS-4`). Dates are relative to
  the start instant, from the injected `Clock`.
- Tests use `kotlin.test` and `mockito-kotlin`, mirror the main package, and are named after the behaviour; each
  criterion's test name starts with its label (`AC2 - …`) (`TDD-2`, `TDD-3`, `TDD-7`, `TDD-8`).
- Documentation ships in the same PR: the module's `AGENTS.md` (budget 6,000 B) and `README.md` (badges first), the
  root `AGENTS.md` (12,000 B, already at 11,806 B, so the module line replaces or prunes text in the same edit), and the
  profile (`DOC-3`, `DOC-7`).
- KISS/YAGNI: no persistence, no business rules, no route that no persona page calls, and no `app` parameter on the
  sign-in link (#771 adds the e-signature portal) (`KISS-1`, `YAGNI-2`, `YAGNI-3`).

## Review Focus

- **The demo checks never run on a contract change.** The demo workflows must trigger on `modules/ndopify-dto/**`
  and on `modules/ndopify-server/src/test/resources/openapi/routes.txt`, or a contract PR stays green while the mock
  breaks (Task 6).
- **A token or the key in a log line**, on sign-in, refresh or a `401`. Pinned by Task 2's output-capture test.
- **Route comparison by parameter name.** `/v1/agents/{id}` and `/v1/agents/{agentId}` are the same route, and a query
  string is not part of a route. Pinned by Task 5's normalisation tests.
- **The cookie the browser drops.** `Secure` over `http://localhost`, a path other than `/`, or a name other than
  `__npc_access_token`, and Partner Central never sees the sign-in. Pinned by Task 2's `Set-Cookie` assertions.
- **The ungrouped routes.** `/v1/offers` sits in no `springdoc.group-configs` group, so a list built from the groups
  alone misses it. Pinned by Task 5's server test asserting `GET /v1/offers/home` is in the list.

---

### Task 1: The module, the demo tenant and the not-implemented answer

**Files:**
- Create: `modules/ndopify-demo/pom.xml` (parent `ndopify-mono`; dependencies `ndopify-dto`,
  `spring-boot-starter-web`; test `spring-boot-starter-test`, `mockito-kotlin`; `spring-boot-maven-plugin` like
  `modules/ndopify-partner-central/pom.xml`)
- Modify: `pom.xml` — add `<module>modules/ndopify-demo</module>` to the reactor
- Create: `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/DemoApplication.kt`
- Create: `modules/ndopify-demo/src/main/resources/application.yml` — `server.port: 8090`,
  `server.address: 127.0.0.1`, `spring.web.resources.add-mappings: false`, and the server's `spring.jackson` block
  copied verbatim from `modules/ndopify-server/src/main/resources/application.yml`
- Create: `.../demo/world/DemoWorld.kt`, `.../demo/world/DemoTenant.kt`, `.../demo/config/ClockConfiguration.kt`
- Create: `.../demo/endpoint/TenantEndpoints.kt`, `.../demo/endpoint/LocationEndpoints.kt`
- Create: `.../demo/endpoint/NotImplementedAdvice.kt`
- Test: `.../demo/endpoint/TenantEndpointsTest.kt`, `.../demo/endpoint/NotImplementedAdviceTest.kt`,
  `.../demo/DemoApplicationTest.kt`

**Interfaces:**
- Produces: `object DemoTenant { const val ID = 9999L; fun tenant(): Tenant }`, built with the local seed's formats
  (`modules/ndopify-server/src/main/resources/db/migration/local/V1_2_1__refdata-tenant.sql`) and the Global
  Constraints' URLs.
- Produces: `class DemoWorld(clock: Clock)` (a `@Component`), with `val startedAt: Instant` and `fun daysAgo(n: Long): Date`.
- Produces: `NotImplementedAdvice.CODE = "DEMO_NOT_IMPLEMENTED"`.
- `LocationEndpoints` serves `GET /v1/locations` (the `SearchLocationRequest` query parameters Partner Central sends)
  and `GET /v1/locations/{id}`. The data is the reference set Partner Central needs: Douala and Yaoundé, each with
  three neighbourhoods, fixed ids.

- [ ] **Step 1: Write the failing tests**
  - `TenantEndpointsTest` (`@SpringBootTest(webEnvironment = RANDOM_PORT)`) `"AC7 - serves one tenant, the demo tenant 9999, with the local portal URLs"`:
    `GET /v1/tenants` returns exactly one tenant, `id == 9999`, `partnerCentralUrl == "http://localhost:8081"`,
    `publicPortalUrl == "http://localhost:8082"`, `eSignaturePortalUrl == "http://localhost:8083"`.
  - `NotImplementedAdviceTest` `"AC5 - answers 501 DEMO_NOT_IMPLEMENTED for a route the mock does not serve"`:
    `GET /v1/contracts?x=secret@demo.invalid` → `501`, body `error.code == "DEMO_NOT_IMPLEMENTED"`. With
    `OutputCaptureExtension`, the output holds `GET /v1/contracts` and not `secret@demo.invalid`.
  - `NotImplementedAdviceTest` `"AC5 - answers 501 for a method the mock does not serve on a known path"`:
    `DELETE /v1/tenants` → `501`, the same code.
  - `DemoApplicationTest` `"AC6 - listens on the loopback interface only"`: the running server's
    `server.address` is `127.0.0.1`. A connect to the local port on the first non-loopback address of
    `NetworkInterface.getNetworkInterfaces()` fails with `ConnectException`; skip that half when the machine has none
    (`assumeTrue`).
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test` — FAIL (no application).
- [ ] **Step 3:** Implement the classes above. `NotImplementedAdvice` is a `@RestControllerAdvice` handling
  `NoHandlerFoundException`, `NoResourceFoundException` and `HttpRequestMethodNotSupportedException`. It logs
  `WARN not-implemented method=<METHOD> path=<path>`.
- [ ] **Step 4:** Run the same command — PASS.
- [ ] **Step 5:** Commit: `feat(demo): add the ndopify-demo module with its demo tenant` with `Refs #767`.

### Task 2: Demo tokens and the sign-in link

**Files:**
- Create: `.../demo/security/DemoTokenService.kt`, `.../demo/security/DemoAuthenticationFilter.kt`,
  `.../demo/security/DemoPrincipal.kt`, `.../demo/config/SecurityConfiguration.kt` (a `FilterRegistrationBean`,
  no Spring Security dependency)
- Create: `.../demo/world/Persona.kt`, `.../demo/world/Personas.kt`
- Create: `.../demo/endpoint/SignInEndpoints.kt`, `.../demo/endpoint/AuthEndpoints.kt`
- Test: `.../demo/security/DemoTokenServiceTest.kt`, `.../demo/endpoint/SignInEndpointsTest.kt`,
  `.../demo/endpoint/AuthEndpointsTest.kt`

**Interfaces:**
- Produces: `data class Persona(val key: String, val user: User, val agent: Agent, val kycCase: KycCase?)` and
  `class Personas(world: DemoWorld)` (a `@Component`) with `fun all(): List<Persona>`, `fun byKey(key: String): Persona?`
  and `fun byUserId(id: Long): Persona?`. This task's personas are placeholders with only ids, names and e-mails;
  Task 3 completes them.
- Produces: `class DemoTokenService(clock: Clock)` with `fun issue(persona: Persona): String` and
  `fun verify(token: String): DemoPrincipal?`. `verify` returns null for a bad signature, algorithm, issuer or
  expiry (`TRUST-3`).
- Produces: `data class DemoPrincipal(val userId: Long, val partyId: Long?)`, which the filter sets as a request
  attribute `DemoAuthenticationFilter.PRINCIPAL`; endpoints read it through
  `fun DemoAuthenticationFilter.Companion.principal(request: HttpServletRequest): DemoPrincipal`.
- Token claims: the `JwtPrincipal` constants from `ndopify-dto`, `userId`, `partyId`, `tenantId = 9999`,
  `application = ApplicationCode.PARTNER_CENTRAL`, and `role` with the roles the server's
  `security/server/service/AccessTokenService.kt` gives an agent. Also `iss = "Ndopify"`, `sub = userId`, `iat`, and
  `exp = iat + 12h`.

- [ ] **Step 1: Write the failing tests**
  - `DemoTokenServiceTest` `"AC7 - a token carries the persona, the demo tenant and Partner Central"`: decode an issued
    token (`JWT.decode`): the claims above, `exp - iat == 12h`.
  - `"AC7 - refuses a token signed by another instance"`: `DemoTokenService(clock).verify(other.issue(p))` is null.
    This is the earlier-run case, since each start makes a new instance and a new key.
  - `"AC7 - refuses an expired token"` (a fixed `Clock` moved 12h + 1s), `"AC7 - refuses an alg=none token"`.
  - `SignInEndpointsTest` `"AC2 - the sign-in link sets the Partner Central cookie and redirects to its home"`:
    `GET /demo/sign-in?persona=new-agent` (no redirect following) → `302`, `Location: http://localhost:8081/`. Its
    `Set-Cookie` has the name `__npc_access_token`, `Path=/`, `HttpOnly`, `SameSite=Lax`, no `Secure`, and `Max-Age=43200`.
    The value verifies with the running `DemoTokenService` as the `new-agent` user. With `OutputCaptureExtension`, the
    output does not contain the cookie value.
  - `"AC2 - an unknown persona is a 404 naming the persona keys"`: `?persona=nobody` → `404`, `text/plain` body
    containing `new-agent` and `rejected-agent`.
  - `"AC7 - a persona route without a valid demo token is refused"`: `GET /v1/agents/me` with no header, with a
    garbage bearer and with a token from another `DemoTokenService` → `401` each, an `ErrorResponse` body. (Task 3
    adds the route; until then this test fails on `501`, which is expected.)
  - `AuthEndpointsTest` `"AC7 - refresh returns a new token for the same persona"`: `POST /v1/auth/refresh` with the
    bearer from sign-in → `200`, an `AuthenticateResponse` whose `accessToken` verifies as the same user. A refresh
    with a foreign token → `401`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='DemoTokenServiceTest,SignInEndpointsTest,AuthEndpointsTest'` — FAIL.
- [ ] **Step 3:** Implement. The key comes from `ByteArray(32).also(SecureRandom()::nextBytes)` in the constructor.
  The filter skips the public routes of the Global Constraints and answers `401` with
  `ErrorResponse(Error(code = ErrorCode.AUTH_UNAUTHORIZED))`, the server's constant from `ndopify-dto`. The cookie
  is written with `ResponseCookie`.
- [ ] **Step 4:** Run the same command — PASS (except the `/v1/agents/me` case, which waits for Task 3).
- [ ] **Step 5:** Commit: `feat(demo): sign in as a persona with a demo token`.

### Task 3: The two personas' world and the pages they open

**Files:**
- Modify: `.../demo/world/Personas.kt` — complete the two personas
- Create: `.../demo/endpoint/AgentEndpoints.kt`, `UserEndpoints.kt`, `KycEndpoints.kt`, `PartyEndpoints.kt`,
  `HomeSearchEndpoints.kt` (the empty searches)
- Test: `.../demo/endpoint/AgentEndpointsTest.kt`, `KycEndpointsTest.kt`, `HomeSearchEndpointsTest.kt`

**Interfaces:**
- Consumes: `Personas`, `DemoAuthenticationFilter.principal(request)`, `DemoWorld.daysAgo`.
- Personas (fixed, readable ids):
  - `new-agent`: user, party and agent `1001`, "Nadine Nouvelle (démo)", `nadine.nouvelle@demo.invalid`,
    `party.kycStatus = VERIFIED`, city Douala and one neighbourhood, WhatsApp `+237699000001`, `telegramConnected = false`,
    `joinedAt = daysAgo(2)`, no biography or photo, and a KYC case `VERIFIED`.
  - `rejected-agent`: ids `1002`, "Rémi Refusé (démo)", `remi.refuse@demo.invalid`, `party.kycStatus = REJECTED`,
    and a KYC case `"kyc-1002"` with status `REJECTED` and `errorCode = KycErrorCode.IDENTIFICATION_REJECTED`,
    `updatedAt = daysAgo(1)`.
- Routes, each answering the signed-in persona only. Another persona's id is a `404` `ErrorResponse`, the server's
  not-found answer. Take each response type from the matching Partner Central client:
  - `GET /v1/agents/me`, `GET /v1/agents/{id}`, `GET /v1/agents/{id}/stats` (`GetAgentStatsResponse` with empty
    `performances`), `POST /v1/agents/{id}`, `POST /v1/agents/me/telegram/link`, `DELETE /v1/agents/me/telegram`
  - `GET /v1/users/{id}`, `POST /v1/parties/{id}/photo` (multipart, accepted and dropped)
  - `GET /v1/kyc/cases?partyId&limit`, `GET /v1/kyc/cases/{id}`, `POST /v1/kyc/cases` (answers a new id
    `kyc-<partyId>-new` and stores nothing), `POST /v1/kyc/cases/{id}/images/upload`, `POST /v1/kyc/cases/{id}/submit`
  - empty lists for the home's reads: `GET /v1/assignments`, `GET /v1/mandates`, `GET /v1/mandates/stats`,
    `GET /v1/listings`, `GET /v1/listings/stats`, `GET /v1/visits`, `GET /v1/visits/co-brokerage`,
    `GET /v1/offers/home`, `GET /v1/customers`
  - presign and attach are **not** served: their `501` makes `direct-upload.js` fall back to the multipart post.
- Writes answer what the server answers on success (`200` with the response DTO, or an empty body). The world is a
  set of `val`s, so a write has nothing it could change (`KISS-1`).

- [ ] **Step 1: Write the failing tests** (`@SpringBootTest(RANDOM_PORT)`, signed in through `/demo/sign-in`)
  - `AgentEndpointsTest` `"AC2 - the new agent is verified and owns nothing"`: `GET /v1/agents/me` is agent `1001`,
    `party.kycStatus == VERIFIED`; `GET /v1/agents/1001/stats?period=…` has empty `performances`.
  - `"AC4 - a profile save answers success and the next read is unchanged"`: `POST /v1/agents/1001` with an
    `UpdateAgentRequest` changing the biography → `2xx`; `GET /v1/agents/me` still has a null biography.
  - `"AC7 - another persona's agent is not found"`: as `new-agent`, `GET /v1/agents/1002` → `404`.
  - `HomeSearchEndpointsTest` `"AC2 - every home read is empty for the new agent"`: each read above, with the query
    parameters Partner Central's client sends, answers `200` and an empty list (or an empty response object).
  - `KycEndpointsTest` `"AC3 - the rejected agent's current case is rejected with its reason"`: as `rejected-agent`,
    `GET /v1/kyc/cases?partyId=1002&limit=1` holds `kyc-1002`. `GET /v1/kyc/cases/kyc-1002` has status `REJECTED` and
    `errorCode == KycErrorCode.IDENTIFICATION_REJECTED`.
  - `"AC4 - restarting a rejected case answers a new id and the current case stays rejected"`.
- [ ] **Step 2:** Run `mvn -Pfast -pl modules/ndopify-demo -am test` — FAIL.
- [ ] **Step 3:** Implement the routes in the server's path shapes; read Partner Central's
  `client/ndopify/Nd*Client.kt` for the query parameters and the response types.
- [ ] **Step 4:** Run `mvn -pl modules/ndopify-demo -am verify` — PASS, Task 2's `/v1/agents/me` case included.
- [ ] **Step 5: Walk the pages.** Start the mock (`mvn -pl modules/ndopify-demo spring-boot:run`) and Partner Central
  with `--ndopify.server.api.base-url=http://127.0.0.1:8090`. Open both sign-in links, then `/`, `/performance`,
  `/profile`, `/telegram`, `/kyc` and `/agent?id=<own>`. Expected: no error page, and no `not-implemented` line in the
  mock's log except a presign. A missing route is added here, in the same shape. This is the developer's own check,
  not QA (PRD-005 §9 #12).
- [ ] **Step 6:** Commit: `feat(demo): serve the new and the rejected agent's pages`.

### Task 4: The start script

**Files:**
- Create: `modules/ndopify-demo/demo.sh` (executable, `set -euo pipefail`)

**Interfaces:**
- Usage: `modules/ndopify-demo/demo.sh partner-central`, run from any directory (it `cd`s to the repository root).
  Any other or missing argument prints `Usage: demo.sh partner-central` and exits `2`.
- Order: check that ports 8090 and 8081 are free (`lsof -nP -iTCP:<port> -sTCP:LISTEN`). If one is taken, print
  `Port <port> is in use: stop the process using it, then run demo.sh again.` and exit `1`. Then build:
  `mvn -q -Pfast -DskipTests -pl modules/ndopify-demo,modules/ndopify-partner-central -am install`; on failure print
  `Build failed: see the Maven output above.` and exit `1`. Then start the mock, wait until
  `curl -sf http://127.0.0.1:8090/v1/tenants` answers (60 s, then a message and exit `1`), and start Partner Central
  with `--ndopify.server.api.base-url=http://127.0.0.1:8090`. A `trap` on `EXIT INT TERM` stops both.
- Once both are up, print:

```text
Partner Central: http://localhost:8081
Sign in as:
  new-agent       http://localhost:8090/demo/sign-in?persona=new-agent
  rejected-agent  http://localhost:8090/demo/sign-in?persona=rejected-agent
Stop: Ctrl-C
```

- [ ] **Step 1:** Write the script.
- [ ] **Step 2:** Verify by hand: `bash -n modules/ndopify-demo/demo.sh`; with port 8081 taken (`nc -l 8081`), exit `1`
  and the port message; a normal run prints the block above and both sign-in links open Partner Central signed in. No
  repository test runs a shell script that launches two applications, so `AC1` stays a manual check (see `## QA`).
- [ ] **Step 3:** Commit: `feat(demo): add the start script`.

### Task 5: Drift checks

**Files:**
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/OpenApiRoutesTest.kt`
- Create: `modules/ndopify-server/src/test/resources/openapi/routes.txt` (generated by the test, committed)
- Create: `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/ServerRouteParityTest.kt`
- Create: `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/DemoIsolationTest.kt`
- Create: `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/Routes.kt` (test helper:
  `fun normalise(method: String, path: String): String`)

**Interfaces:**
- `routes.txt`: one `METHOD /path` line per server operation under `/v1/`, sorted and unique, with path variables
  kept as the server names them. Built from the union of the default `/v3/api-docs` and every group document listed in
  `/v3/api-docs/swagger-config` (`urls[].url`).
- `normalise` uppercases the method, drops a query string and replaces every `{name}` with `{}`.

- [ ] **Step 1: Write the failing tests**
  - `OpenApiRoutesTest` (extends `BaseEndpointIntegrationTest`, `qa` profile) `"AC8 - the server's routes match the committed list"`:
    the live list equals `routes.txt`. On a difference, the message lists the added and removed lines and says
    `Run with -Dopenapi.routes.write=true to rewrite routes.txt`. With that property set, the test writes the file
    instead of comparing.
  - `"AC8 - the list includes the routes of no springdoc group"`: the live list contains `GET /v1/offers/home`.
  - `ServerRouteParityTest` (`@SpringBootTest`) `"AC8 - every route the mock serves is a server route"`: every
    `RequestMappingHandlerMapping` mapping of the mock, `/demo/**` excepted, normalised, is in the normalised
    `../ndopify-server/src/test/resources/openapi/routes.txt`. The message names each orphan route.
  - `"AC8 - routes differing only by parameter name or query are the same route"`: `normalise("get",
    "/v1/agents/{agentId}?period=X") == normalise("GET", "/v1/agents/{id}")`.
  - `DemoIsolationTest` `"AC8 - no other module declares a demo route"`: no `.kt` file under `../ndopify-*/src/main`
    other than `ndopify-demo`'s contains `"/demo/` or `"/demo"`.
  - `"AC8 - no module depends on ndopify-demo"`: no `../ndopify-*/pom.xml` other than its own names
    `<artifactId>ndopify-demo</artifactId>`.
  - `"AC7 - the demo tenant id is in no server seed"`: no file under `../ndopify-server/src/main/resources/db` or
    `../ndopify-server/src/test/resources/db` inserts a `T_TENANT` row with id `9999`.
- [ ] **Step 2:** Run the demo tests — FAIL (no `routes.txt`). Run
  `mvn -pl modules/ndopify-server -am test -Dtest=OpenApiRoutesTest -Dopenapi.routes.write=true -Dsurefire.failIfNoSpecifiedTests=false`
  (MySQL and SMTP up), review the generated file, then run it without the property — PASS.
- [ ] **Step 3:** Run `mvn -pl modules/ndopify-demo -am verify` — PASS. When a route the mock serves is in no
  OpenAPI document, stop and report it as `GATE: plan`: never edit the list by hand or change the server's springdoc
  configuration (`BIND-1`).
- [ ] **Step 4:** Commit: `test(server,demo): pin the server's routes and check the mock against them`.

### Task 6: Register the module

**Files:**
- Create: `.github/workflows/ndopify-demo-pr.yml`, `.github/workflows/ndopify-demo-main.yml`. Model them on the
  `ndopify-web-core-*.yml` pair: build the parent and `ndopify-dto`, then `verify` the module, with the JaCoCo report
  and, on `main`, the `ndopify-demo-jacoco.svg` badge. No deploy step. Trigger paths: `modules/ndopify-demo/**`,
  `modules/ndopify-dto/**`, `modules/ndopify-server/src/test/resources/openapi/routes.txt` and the workflow file,
  minus `*.md`.
- Modify: `.github/workflows/_pr.yml` / `_main.yml` only if they list the modules one by one.
- Create: `modules/ndopify-demo/AGENTS.md` (≤ 6,000 B, a `CLAUDE.md` of `@AGENTS.md`) holding:
  - what the module is and is not: never deployed, loopback only, `ndopify-dto` only;
  - the world rules: add, never change an entity; attach it to the persona it fits; a new persona only for a wholly
    different account; synthetic data only; dates through `DemoWorld`;
  - the **review rule**: a PR that changes what the server returns for a state, or which states exist, updates the
    world in the same PR, and the reviewer checks that the world shows no state the server no longer produces;
  - the couplings: the Partner Central cookie name and the tenant URLs mirror the apps' settings;
  - how to refresh `routes.txt`.
- Create: `modules/ndopify-demo/README.md` — the badge block first (`main`, `pull_request`, JaCoCo), then how to run
  `demo.sh`.
- Modify: `AGENTS.md` (root) — *Project Status* says eight modules and adds the `ndopify-demo` line. *Module
  Dependency* adds `ndopify-dto → ndopify-demo` (never a dependency of another module). Prune the same number of bytes
  elsewhere: the file must stay ≤ 12,000 B (`wc -c AGENTS.md`).
- Modify: `.agents/project-profile.yaml` — under `components`, after `cli`:

```yaml
  - name: demo
    path: modules/ndopify-demo
    kind: service              # never deployed: a local mock of the server
    title_prefix: demo
    depends_on: [dto]
```

- [ ] **Step 1:** Write the files above.
- [ ] **Step 2:** Verify: `wc -c AGENTS.md modules/ndopify-demo/AGENTS.md` is within the budgets; `mvn install
  -Dheadless=true` builds the reactor with the new module; the PR's `ndopify-demo-pr` run is green.
- [ ] **Step 3:** Commit: `docs(demo): register the ndopify-demo module`.

## QA

The demo is never deployed: these checks run on a local checkout, the story's branch before the merge (PRD-005 §9 #12)
or `main` after it, with `modules/ndopify-demo/demo.sh partner-central`.

```yaml
- ac: AC1
  type: manual
  title: One command starts the mock and Partner Central and prints the sign-in links
  as: the product owner on their own laptop (no account needed)
  start: "demo: modules/ndopify-demo/demo.sh partner-central, from a checkout with nothing on ports 8081 and 8090"
  steps:
    - Run modules/ndopify-demo/demo.sh partner-central
    - Wait for the script to print its sign-in block
    - Press Ctrl-C
    - In another terminal run nc -l 8081, then run modules/ndopify-demo/demo.sh partner-central again
    - Stop nc
  expect:
    - The first run prints "Partner Central: http://localhost:8081" and one line each for new-agent and rejected-agent, with a http://localhost:8090/demo/sign-in?persona=… link
    - http://localhost:8081 opens Partner Central's sign-in page while the script runs
    - After Ctrl-C, http://localhost:8081 and http://localhost:8090/v1/tenants no longer answer
    - The second run prints "Port 8081 is in use" and starts nothing
  note: Nothing in the repository's tests runs a shell script that launches two applications, so AC1 has no AC1 test.

- ac: AC2
  type: manual
  title: The new agent's link signs in without a code and every page shows its empty state
  as: the new-agent persona
  start: "web: the new-agent link the script printed"
  steps:
    - Open the new-agent sign-in link in a private window
    - Open the account menu, then Performance, then Profil
    - Open http://localhost:8081/telegram
  expect:
    - The Espace agent opens with no sign-in page and no code asked, showing "Nadine Nouvelle (démo)"
    - No identity banner is shown, and each home section shows its empty state
    - Performance, Profil and the Telegram page open without an error page
    - The script's terminal shows no "not-implemented" line
  note: The AC2 tests prove what the mock answers; this check proves the browser carries the cookie from port 8090 to 8081 and that Partner Central renders it.

- ac: AC3
  type: manual
  title: The rejected agent's link opens the rejected identity banner and its reason
  as: the rejected-agent persona
  start: "web: the rejected-agent link the script printed"
  steps:
    - Open the rejected-agent sign-in link in a private window
    - Follow the identity banner's link to /kyc
  expect:
    - The Espace agent shows "Rémi Refusé (démo)" and the identity check's rejected banner
    - /kyc shows the rejection with the reason "votre pièce d'identité n'a pas pu être validée."

- ac: AC4
  type: manual
  title: A save answers success, a reload shows the original value, a restart the same world
  as: the new-agent persona
  start: "web: http://localhost:8081/profile, signed in as new-agent"
  steps:
    - Change the biography to "Essai démo" and save
    - Reload /profile
    - Stop the script with Ctrl-C, run it again and sign in as new-agent
    - Open /profile
  expect:
    - The save shows Partner Central's success message
    - After the reload, the biography is empty again
    - After the restart, the profile is the same as before the save

- ac: AC5
  type: manual
  title: A page whose route the mock does not serve shows its normal error state and the mock logs the route
  as: the new-agent persona
  start: "web: http://localhost:8081/mandates/1/contract, signed in as new-agent"
  steps:
    - Open http://localhost:8081/mandates/1/contract
  expect:
    - Partner Central shows its usual error or unavailable page, not a blank page or a stack trace
    - The script's terminal shows a "not-implemented method=GET path=/v1/mandates/1" line (or the first route the page calls)
  note: The AC5 tests prove the 501 answer and its log line; this check proves what Partner Central shows for it.

- ac: AC6
  type: covered
  title: The mock accepts connections on the loopback interface only
  note: Decided by the module's own server.address, which its AC6 test asserts on the running server; nothing on a laptop changes it.

- ac: AC7
  type: covered
  title: Demo tokens are short-lived, carry the demo tenant and verify only in the run that signed them
  note: Token claims, the per-start key, expiry, refusal and the absent seed id are logic of the module, proven by the AC7 tests; the real server's own signature check is its existing tested behaviour.

- ac: AC8
  type: covered
  title: A contract change breaks the demo's compile or its route checks
  note: The compile and the AC8 tests in ndopify-server and ndopify-demo are the check, and the demo workflows run them on every DTO or route-list change.

- ac: AC9
  type: manual
  title: The module is in the reactor, the profile, the agent instructions and its own workflows
  as: the product owner reading the pull request
  start: "repo: the story's pull request"
  steps:
    - Open the pull request's checks, then its files
  expect:
    - An ndopify-demo-pr check ran and is green
    - .agents/project-profile.yaml lists a component named demo at modules/ndopify-demo
    - modules/ndopify-demo/AGENTS.md states the world rules and the review rule for business-rule drift
    - No workflow deploys ndopify-demo
  note: Registration is files and CI configuration that no repository test reads, so AC9 has no AC9 test.
```
