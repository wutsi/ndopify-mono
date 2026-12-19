# demo: a persona's access token from the command line — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#799](https://github.com/wutsi/ndopify-mono/issues/799) · **Epic:** #766 ·
**PRD:** [PRD-005 — Demo backend](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/005-demo-backend/README.md) · **UI:** no

**Goal:** `GET /demo/access-token?persona=<key>` answers a fresh demo token of the persona as plain text, so the owner
or an agent signs in to the mock from the command line and calls its API as that persona.

**Architecture:** A second handler in `SignInEndpoints`, beside `/demo/sign-in`: both issue a persona's token with
`DemoTokenService.issue`, and they share one persona lookup and its `404` body. The route joins
`DemoAuthenticationFilter.PUBLIC_GET_PATHS`. `demo.sh` prints the command after the sign-in links; the module
`README.md` documents it.

**Tech Stack:** Kotlin, Spring Boot web MVC, JUnit 5 + `kotlin.test`, `TestRestTemplate` through `DemoTest`, bash.

**Spec:** the story body of #799 (acceptance criteria `AC1`–`AC5`, assumptions) and PRD-005 §5 (capability 4) and §7
(*Tokens*). Module rules:
[`modules/ndopify-demo/AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-demo/AGENTS.md).
The base is #767's plan, [767-demo-sign-in-to-partner-central-as-a-demo-agent.md](767-demo-sign-in-to-partner-central-as-a-demo-agent.md).

## Global Constraints

- `demo` only: no change to `ndopify-dto`, `ndopify-server` (its `routes.txt` included), a web app or `docs/prototype/`
  (`YAGNI-1`, `API-3`). The route is demo-only: `ServerRouteParityTest` already skips `/demo/`, and
  `DemoIsolationTest` keeps every other module free of it.
- **One issuing path** (`DRY-1`, `SOC-1`): the token is `DemoTokenService.issue(persona)`, unchanged; the persona
  lookup and the unknown-persona answer (`404`, `text/plain`, `Unknown persona. Use one of: <keys, comma-separated>`)
  are one private function of `SignInEndpoints` used by both handlers. `/demo/sign-in`'s behaviour does not change.
- **The answer** (`AC1`): `200`, `Content-Type: text/plain`, `Cache-Control: no-store`, body the token alone, no
  trailing newline. A missing `persona` keeps Spring's default `400`, as for `/demo/sign-in`. `GET` only.
- **Public, and only this route** (`AUTH-1`): add `Regex("/demo/access-token")` to `PUBLIC_GET_PATHS`; nothing else in
  the filter changes. The token signs with the in-memory key of the run; nothing about the key changes.
- **Never logged** (`SEC-4`): the token is in the response body only, never in a log line, a file or an exception
  message.
- Tests extend `DemoTest`, use `kotlin.test`, and each criterion's test name starts with its label (`AC2 - …`)
  (`TDD-2`, `TDD-8`).
- KDoc (`DOC-3`): `SignInEndpoints`'s class KDoc covers both routes (the browser's cookie and the command line's
  body), and `DemoAuthenticationFilter`'s list of public routes names the new one. The module `README.md` is edited
  with a targeted edit, badges kept. `AGENTS.md` changes one line at most (*What it is*: "The sign-in link
  (`/demo/sign-in`), the access-token route (`/demo/access-token`) and the demo tokens exist only here"), within its
  6,000 B budget (`DOC-7`).
- `KISS-1`: no new class, no new property, no option for the token's lifetime.

## Review Focus

- The token leaking into the output: a debug log of the response, an exception message, `demo.sh` calling the route
  itself and printing a token. `demo.sh` prints the **command**, never a token. Pinned by `AC4`'s output-capture test.
- The filter's new pattern matching more than the route (a prefix match letting `/demo/access-token/…` or a `/v1/`
  route through). `Regex.matches` is a full match; `AC1`'s test also calls a bearer-only route without a token.
- A body that is not the bare token (a JSON string with quotes, a trailing newline, a `text/plain;charset` mismatch
  that `curl` still accepts but a cookie value would not). `AC1`'s test compares the body with a verified token.
- The two handlers drifting on the unknown-persona answer. Both use the one function; `AC3`'s test asserts the same
  body as `/demo/sign-in`'s.
- The contract party's token used as Partner Central's: it is an e-signature token and Partner Central refuses it;
  the `README.md` says the token works in its persona's own portal only.

---

### Task 1: `GET /demo/access-token`

**Files:**
- Modify: `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/endpoint/SignInEndpoints.kt`
- Modify: `modules/ndopify-demo/src/main/kotlin/com/wutsi/ndopify/demo/security/DemoAuthenticationFilter.kt`
- Create: `modules/ndopify-demo/src/test/kotlin/com/wutsi/ndopify/demo/endpoint/AccessTokenEndpointTest.kt`
- Modify (one line, if worded as above): `modules/ndopify-demo/AGENTS.md`

**Interfaces:**
- Consumes: `Personas.byKey(key): Persona?`, `Personas.all()`, `DemoTokenService.issue(persona): String`,
  `DemoTokenService.verify(token): DemoPrincipal?`, `DemoTokenService.TTL`, `DemoTest.get/post/signInResponse`.
- Produces: `SignInEndpoints.accessToken(@RequestParam persona: String): ResponseEntity<String>` on
  `GET /demo/access-token`.

- [ ] **Step 1: Write the failing tests** in `AccessTokenEndpointTest : DemoTest()`, with
  `@ExtendWith(OutputCaptureExtension::class)`, a no-redirect `GET` of `/demo/access-token?persona=<key>` with no
  `Authorization` header:
  - `AC1 - a known persona's access token is the bare token, plain text and not cached`: for `Personas.BUSY_AGENT`,
    status `200`; `Content-Type` starts with `text/plain`; `Cache-Control` is `no-store`; the body has no whitespace;
    `tokens.verify(body)` has `userId == Personas.BUSY_AGENT_ID` and `application == ApplicationCode.PARTNER_CENTRAL`;
    the JWT's `exp - iat` is `DemoTokenService.TTL.seconds`. Also `GET /v1/mandates` without a token is still `401`.
  - `AC1 - the contract party's access token is for the e-signature portal`: for `Personas.CONTRACT_PARTY`,
    `tokens.verify(body)?.application == ApplicationCode.E_SIGNATURE` and `userId == Personas.CONTRACT_PARTY_ID`.
  - `AC2 - the busy agent's access token reads his user and mandates`: `GET /v1/users/1003` with the token as bearer
    is `200` with `user.id == 1003`; `GET /v1/mandates` is `200` with the same mandate ids as with `signIn(BUSY_AGENT)`'s
    token; `GET /v1/users/1001` is `404` `USER_NOT_FOUND`.
  - `AC2 - the contract party's access token reads its contract to sign`: `GET /v1/contracts/${DemoMandates.PURCHASE_MANDATOR}`
    with the token is `200`, as with `signIn(CONTRACT_PARTY)`'s token.
  - `AC3 - an unknown persona is a 404 naming every persona key, with no token`: `persona=nobody` is `404`,
    `text/plain`, its body equals `/demo/sign-in?persona=nobody`'s body and contains every `personas.all()` key.
  - `AC4 - the access token is never logged and the sign-in link still works`: after issuing a token,
    `output.out` does not contain it; `signInResponse(Personas.NEW_AGENT)` is still `302` to `http://localhost:8081/`
    with the `__npc_access_token` cookie.

- [ ] **Step 2: Run them to verify they fail**

  Run: `mvn -Pfast -pl modules/ndopify-demo -am test -Dtest='AccessTokenEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: FAIL (`401` from the filter: the route is neither public nor served).

- [ ] **Step 3: Implement** `accessToken` in `SignInEndpoints` (`@GetMapping("/demo/access-token")`), extract the
  shared lookup as `private fun unknownPersona(): ResponseEntity<String>` (or a `persona ?: return` helper that both
  handlers call), add `Regex("/demo/access-token")` to `PUBLIC_GET_PATHS`, and update both KDocs (and the `AGENTS.md`
  line) as the Global Constraints say. `Cache-Control` through `CacheControl.noStore()`.

- [ ] **Step 4: Run the tests to verify they pass**, then `SignInEndpointsTest`, `DemoAuthenticationFilterTest`,
  `ServerRouteParityTest` and `DemoIsolationTest` with the same command: PASS, unchanged.

- [ ] **Step 5: Commit**

  ```bash
  git add modules/ndopify-demo/src modules/ndopify-demo/AGENTS.md
  git commit -m "feat(demo): a persona's access token from the command line" -m "Refs #799"
  ```

### Task 2: `demo.sh` and the README

**Files:**
- Modify: `modules/ndopify-demo/demo.sh`
- Modify: `modules/ndopify-demo/README.md`

**Interfaces:**
- Consumes: Task 1's route, `GET /demo/access-token?persona=<key>`.

- [ ] **Step 1: `demo.sh`**: in the block that prints `Sign in as:`, after the persona lines, print one line:
  `Access token (command line): curl -fsS '${MOCK_URL}/demo/access-token?persona=<persona>'`. The script never calls
  the route itself. `demo.sh web` (no persona) prints nothing new. The header comment says the
  `partner-central` and `esignature` modes also print it.

- [ ] **Step 2: `README.md`**: a targeted edit adding a section *Call the API as a persona*, after *Run the
  e-signature portal*: the route, the one-liner
  `curl -H "Authorization: Bearer $(curl -fsS 'http://127.0.0.1:8090/demo/access-token?persona=busy-agent')" http://127.0.0.1:8090/v1/users/1003`,
  that any persona key of the tables works (an unknown one answers `404` with the keys), that the token is the one
  the sign-in link sets as the cookie, works in its persona's own portal only (the contract party's in the
  e-signature portal), and is valid 12 hours or until the mock restarts. Badges untouched.

- [ ] **Step 3: Verify**: `bash -n modules/ndopify-demo/demo.sh` passes; `mvn -pl modules/ndopify-demo -am verify`
  passes (ktlint, tests, coverage gate); run `modules/ndopify-demo/demo.sh partner-central`, copy the printed
  command, replace `<persona>` with `busy-agent`, and check it prints a token.

- [ ] **Step 4: Commit**

  ```bash
  git add modules/ndopify-demo/demo.sh modules/ndopify-demo/README.md
  git commit -m "docs(demo): document the command-line access token" -m "Refs #799"
  ```

## QA

The demo is never deployed: these checks run on a local checkout, on the story's branch before the merge (PRD-005
§9 #12) or on `main` after it. Every script starts the demo itself, so a restart resets the world and no script
depends on another's run.

```yaml
- ac: AC1
  type: covered
  title: A known persona's access token is answered as plain text, not cached, valid 12 hours
  note: The mock's route decides it alone; Task 1's AC1 tests verify the body, headers, persona, application and lifetime.

- ac: AC2
  type: manual
  title: The documented curl one-liner reads the busy agent's account from a shell
  as: the product owner, on a local checkout with ports 8090 and 8081 free
  start: "shell: modules/ndopify-demo/demo.sh partner-central"
  steps:
    - Wait for the script to print its sign-in links
    - In another terminal, run curl -fsS -H "Authorization: Bearer $(curl -fsS 'http://127.0.0.1:8090/demo/access-token?persona=busy-agent')" http://127.0.0.1:8090/v1/users/1003
    - Run the same command with http://127.0.0.1:8090/v1/users/1001 as the last URL
  expect:
    - The first command prints a JSON user whose id is 1003
    - The second command fails with HTTP 404 (curl reports "The requested URL returned error: 404")
    - The script's terminal shows no "not-implemented" line and no token
  note: Task 1's AC2 tests pin the persona's access through the bearer; this script checks the one-liner from a real shell.

- ac: AC3
  type: covered
  title: An unknown persona is a 404 naming every persona key
  note: The mock's route decides it alone; Task 1's AC3 test compares it with the sign-in link's answer.

- ac: AC4
  type: covered
  title: The token is never logged and the sign-in link is unchanged
  note: Task 1's AC4 test captures the mock's output and replays the sign-in link; the unchanged SignInEndpointsTest pins the rest.

- ac: AC5
  type: manual
  title: demo.sh prints the access-token command and the README documents it
  as: the product owner, on a local checkout with ports 8090 and 8083 free
  start: "shell: modules/ndopify-demo/demo.sh esignature"
  steps:
    - Wait for the script to print its links
    - Copy the printed access-token command, replace <persona> with contract-party, and run it in another terminal
    - Open modules/ndopify-demo/README.md and read its section on calling the API as a persona
  expect:
    - After the sign-in link, the script prints one "Access token (command line):" line with a curl command on http://127.0.0.1:8090/demo/access-token
    - The command prints one token and nothing else
    - The README shows the curl one-liner, says an unknown persona answers 404 with the keys, and that the token lasts 12 hours or until the mock restarts
  note: No repository test runs demo.sh or reads the README; this check is the only one for them.
```
