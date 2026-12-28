# AGENTS.md — ndopify-sandbox

Rules for the sandbox backend (PRD-005). The root `AGENTS.md` holds the cross-module rules; this file only what is
specific here. Budget: 6,000 B (`DOC-3`, `DOC-7`).

## What it is

- A local mock of `ndopify-server` that the web apps call unchanged, for demos and acceptance checks on a branch.
  **Never deployed**: no deploy workflow, no Heroku app, no profile for a deployed environment.
- **Loopback only**: `server.address: 127.0.0.1`, port `8090`. Never bind it to another interface.
- Depends on `ndopify-dto` and `ndopify-mail` only, and no module depends on it (`SandboxIsolationTest`). Payloads are the real DTO
  classes; never redeclare a wire type here, so a DTO change it does not follow stops its compile.
- No other module declares a `/sandbox/` route. The sign-in link (`/sandbox/sign-in`), the access-token route
  (`/sandbox/access-token`) and the sandbox tokens exist only here.
- **E-mails** go through `InboxConfiguration` to the local inbox `sandbox.sh` starts, and nowhere else: a visitor may type
  a real address, so never make the host configurable. An e-mail uses the server's template (`ndopify-mail`) with the
  subject and the values of the server's own mailet; never log its address nor its link.
- Sandbox tokens are signed with a key made at each start, held in memory only: never a property, a file or a log line.

## The world

The world is in code (`world/`), built at start from the DTOs. A write answers what the server answers on success
and changes nothing; a restart rebuilds the same world.

- **Add, never change**: a story adds the entities it needs; it never changes an existing persona's state, which
  another story's demo relies on. Attach a new entity to the persona it fits.
- **One persona per whole account**: a new persona only for a wholly different account (a busy agent, an admin), never
  for one more state of an existing one.
- **Synthetic data only**: names marked "(démo)", e-mails at `@demo.invalid`, phones `+23769900000x`. Place names are
  reference data and stay real. French for every user-facing text.
- **Dates through `SandboxWorld`** (`daysAgo`), relative to the start: never a fixed date.
- Fixed, readable ids (`1001`, `kyc-1002`); the sandbox tenant `9999` exists in no seed (`SandboxIsolationTest`).

## Routes

- Serve only a route a persona's page calls, in the server's path shape, from the matching client of the web app that
  calls it (`client/ndopify/Nd*Client.kt`) for its query parameters and response type. Everything else answers `501`
  `SANDBOX_NOT_IMPLEMENTED` (`NotImplementedAdvice`), which logs the method and path only. One exception: the visit-fee
  write stays although no page calls it (root *Visit fee*).
- Every route the mock serves must be a server route: `ServerRouteParityTest` compares them with
  `modules/ndopify-server/src/test/resources/openapi/routes.txt`. Never edit that list by hand; when the server's
  routes change, refresh it with
  `mvn -pl modules/ndopify-server -am test -Dtest=OpenApiRoutesTest -Dopenapi.routes.write=true -Dsurefire.failIfNoSpecifiedTests=false`
  and commit it in the same PR.
- A route skips the sandbox token only through `SandboxAuthenticationFilter`'s public lists, and only when it is public on
  the server. A public route a signed-in page also calls goes in its optional-token lists instead: a valid token
  keeps the persona, none or a foreign one reads as an anonymous visitor.
- The e-mail code sign-in (`/v1/otp`, `/v1/auth`) takes one fixed code, for the contract party on the e-signature
  portal only: an exception to PRD-005 §9 #10 approved in #911. Never widen it to another persona or portal.

## Couplings

- The sign-in cookie mirrors Partner Central's (`WebCoreConfiguration.ACCESS_TOKEN_COOKIE`, `__npc_access_token`), and
  the tenant's portal URLs the apps' local ports (`8081`, `8082`, `8083`). Change both sides together.
- The e-signature persona's cookie mirrors the portal's (`__nes_access_token`), and its token's `application` the one
  its `JwtDecoder` accepts (`e-signature`).
- The token claims mirror the server's `AccessTokenService`: change them when it changes.

- `sandbox.sh all` and the persona sign-in links are the set-up of bir's sandbox checks (`environment.sandbox` in
  `.agents/project-profile.yaml`): a change to the script's modes, ports or personas, or to stopping cleanly on
  `SIGTERM`, updates that block in the same PR.

## Review rule: business-rule drift

A PR that changes what the server returns for a state, or which states exist (a status, an error code, a rule that
decides what a page shows), updates the world in the same PR. The reviewer checks that the world shows no state the
server no longer produces.

A PR that changes how a page shows a state adds that state to the world if it is missing.

## Tests

`@SpringBootTest(RANDOM_PORT)` through `SandboxTest` (sign-in, bearer calls); no MySQL, GreenMail for the inbox. Each acceptance test
starts with its label (`AC2 - …`).
