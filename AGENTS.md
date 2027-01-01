# AGENTS.md

Guidance for every coding agent working in this repository. Claude Code reads it through `CLAUDE.md`, a one-line
`@AGENTS.md` import, as each module does. The agent kit is [bir](https://github.com/wutsi/bir), installed per machine at `~/.bir`.

**Scope and budget** (`DOC-3`, `DOC-7`): this file holds only conventions and cross-cutting rules.
A line stays only if it is a rule an agent could break and no test or KDoc enforces; a feature's behaviour goes in its
KDoc, its tests and its plan, never here. Budget: 15,000 B; an edit that would
exceed it replaces or prunes text in the same PR.

## Project Status

`ndopify-mono` is an early-stage monorepo (`com.wutsi.ndopify`); all nine modules are in the root `pom.xml` reactor:

- `ndopify-dto` — shared DTOs/contracts, `com.wutsi.ndopify.<domain>.dto`, no business logic.
- `ndopify-mail` — the e-mail templates, their renderer and the SMTP sender, shared by the server and the sandbox,
  `com.wutsi.ndopify.platform.mail`.
- `ndopify-server` — the REST API (Spring Boot), port 8080.
- `ndopify-partner-central` — agent web app (Thymeleaf, French UI), `com.wutsi.ndopify.npc`, port 8081.
- `ndopify-esignature` — signer-facing contract and offer pages (Thymeleaf, French UI), `com.wutsi.ndopify.esignature`,
  port 8083.
- `ndopify-web` — public marketing site (Thymeleaf, French UI), `com.wutsi.ndopify.web`, port 8082.
- `ndopify-web-core` — the infrastructure the three web apps share (`TenantContext`, `TenantFormatter`, REST
  interceptors, `NdTenantClient`, access-token and JWT classes), `com.wutsi.ndopify.web.core`; each app declares its
  beans in `config/WebCoreConfiguration`.
- `ndopify-cli` — the operator's investigation CLI, read-only on a tenant's records (Kotlin, no Spring), `com.wutsi.ndopify.cli`, packaged
  as an executable jar.
- `ndopify-sandbox` — a local, never-deployed mock of `ndopify-server` for demos (loopback only, `ndopify-dto` and
  `ndopify-mail` only; `sandbox.sh`), `com.wutsi.ndopify.sandbox`, port 8090. No module depends on it and no other
  declares a `/sandbox/` route.

The web apps have no database and call `ndopify-server` over REST; every Spring Boot app except `ndopify-sandbox` deploys
to Heroku, and each module has its own `AGENTS.md`. No SDK, admin console or tracking-server exists yet; do not scaffold one.

## Repository Layout

- `pom.xml` — parent POM and reactor; `settings.xml` — the Maven settings CI uses (`-s settings.xml`).
- `.github/workflows/` — per module `<module>-pr.yml` (build + tests on a pull request) and `<module>-main.yml` (build,
  coverage badge, deploy on `main`); `_pr.yml` / `_main.yml` build everything when the root POM or settings change;
  `.github/badges/` holds the JaCoCo badges; `agent-docs-pr.yml` runs `.github/scripts/check-agent-docs.sh`
  (`ARCHITECTURE.md` and each `AGENTS.md` within its stated byte budget).
- `.bir/` (gitignored) — bir's records, on the orphan `bir` branch only, never on `main`: PRDs and their index
  (`.bir/prd/<NNN>-<slug>/`: `README.md`, `prototype/`, `images/`, `plans/`), plans (`.bir/plans/`: a story with no PRD
  files `<id>-<title>.md`, an agent change `<YYYY-MM-DD>-<topic>.md`), a story's own prototype
  (`.bir/stories/<id>/prototype/`), specs (`.bir/specs/`) and sprints (`.bir/sprints/`); only
  `~/.bir/kit/scripts/record.py` writes it. `docs/reviews/` holds the code reviews (gitignored).
- `.agents/project-profile.yaml` — this repository's values for the bir agents; `docs/agentic-workflow.md` — the
  board, the agents and their models (the review loop is bir's `WORKFLOW.md`).

## Build & Test Commands

```bash
mvn install -Dheadless=true             # whole reactor
cd modules/<module-name> && mvn package # one module, against the libraries in ~/.m2 (or -pl <module> -am)
mvn test                                # one: -Dtest=Class[#method]
mvn compile                             # + ktlint (bound to validate); antrun:run@ktlint-format fixes most
mvn verify                              # ktlint + tests + the JaCoCo coverage gate
```

While editing, run only the touched tests with `-Pfast` (no ktlint, JaCoCo or build metadata):
`mvn -Pfast test -Dtest='FooTest'` (~20 s); `mvn verify` runs the whole suite and the coverage gate before the push.

`ndopify-server` endpoint tests use `TestRestTemplate` against a real, Flyway-migrated MySQL (*Environment Setup*); the
three web apps, `ndopify-web-core` and `ndopify-mail` are plain unit / standalone `MockMvc` tests needing neither MySQL
nor a server, and `ndopify-dto` has no tests.

## Running the Server

```bash
cd modules/ndopify-server          && mvn spring-boot:run # 8080, Swagger UI at /api.html
cd modules/ndopify-partner-central && mvn spring-boot:run # 8081
cd modules/ndopify-web             && mvn spring-boot:run # 8082
cd modules/ndopify-esignature      && mvn spring-boot:run # 8083
```

The web apps resolve their tenant from the request URL (`partnerCentralUrl` / `publicPortalUrl` /
`eSignaturePortalUrl`, `T_TENANT`), so locally those are the `http://localhost:<port>` URLs of the local seed
(`db/migration/local/`). First-time setup imports the locations (`LocationEndpoints`):
`curl "http://localhost:8080/v1/locations/import?country=<ISO-country-code>"`.

## Environment Setup

- JDK 25, Maven 3.9+; MySQL 8+ with the `root` user having **no password** (the default `application.yml`).
- An SMTP server on `localhost:1025` for `ndopify-server`'s e-mails.
- No JWT secret to set: a dummy in `application.yml`; deployed servers use `JWT_SECRET`, at least 32 bytes (see
  *Token signing* in the server file).
- `DEEPSEEK_API_KEY` for `ndopify-server`'s two Spring AI clients (`spring.ai.openai`, `spring.ai.deepseek`, both
  DeepSeek `deepseek-flash`): optional locally (a dummy, so the app and its tests boot), required by `test` and
  `prod`; OpenCode's agents read it too. Agent models live in `opencode.jsonc`, never in bir's agent sources.
- `TELEGRAM_TOKEN` (`ndopify.telegram.token`), with **no default**: the app doesn't start without it. Locally a separate
  **dev bot** token, so polling never takes the `Telegram` bot's updates from TEST; deployed it also reads
  `SERVER_URL` and `TELEGRAM_WEBHOOK_SECRET` in webhook mode. See *Telegram* in the server file.
- `TELEGRAM_BOT_USERNAME` (`ndopify.telegram.username`), with **no default**: builds the Telegram connection e-mail's
  `https://t.me/<bot>?start=<token>` deep link.

No RabbitMQ or messaging broker is wired in `ndopify-server` — don't assume one. MTN Mobile Money credentials
(`ndopify.mobile-money.mtn.*`) default to dummy sandbox placeholders.

## Architecture Overview

Read [ARCHITECTURE.md](ARCHITECTURE.md) (module graph, server domains, key flows, deployment) before a change that
crosses modules or server domains; a PR that changes what it describes updates it.

### Module Dependency

`ndopify-dto` holds the contracts shared by the server and its clients. It must never depend on another module of the
repo, and the three web apps must not depend on `ndopify-server` nor each other at build time — only call the server
over HTTP. `ndopify-dto`, `ndopify-mail` and `ndopify-web-core` are never released: modules depend on them at
`${project.version}`, built from source, so a library change ships with its consumers. Shared web code lives in
web-core, never in an app.

### Cross-module rules

- **Tenancy**: Hibernate multi-tenancy (`@TenantId`, `TenantContext`) in ndopify-server, never hand-written
  predicates. The tenant comes from the JWT; `X-Tenant-ID` only counts on a public endpoint without a token. Web apps
  resolve it from the URL and send it as `X-Tenant-ID`.
- **Token trust**: only ndopify-server has the JWT secret and checks signatures. A web app's `JwtDecoder` reads claims
  **without checking the signature**; it never acts on a claim alone, only picks what to ask the server, which checks
  the token on each call (a 401 from it clears the cookie).
- **Contract signing**: only the contract party itself signs, from the e-signature portal (`e-signature` JWT whose
  party is the contract party's) — no admin bypass, nobody signs on another's behalf; never add one. On TEST only,
  bir's tester signs as the `contract-party` QA persona (PRD-010 §9 #4), that account alone, with every signing check
  unchanged.
- **TEST checks**: a story's check on TEST creates its own invented data through the product as the QA personas — never a
  migration or a database write, and never data it finds (PRD-010). Its set-up labels the data with the story and
  removes earlier leftovers; its clean-up ends it. Public evidence shows QA data only, never the secret or a token.
- **Verification on TEST**: bir's `tester` checks a deployed story on TEST — the profile's `environment.test` runs
  `scripts/qa-warmup.py`, then `scripts/qa-setup.py` once before the checks, and `scripts/qa-cleanup.py` once after
  them, and signs in as the QA persona each criterion names (`visitor` needs no account). TEST runs the commit of
  the last successful `<module>-main.yml` `deploy-test` run on `main`; the checking machine exports
  `NDOPIFY_SERVER_URL`, `QA_SIGN_IN_SECRET`, `QA_EMAIL_DOMAIN`, `MAILPIT_SERVER_URL`, `MAILPIT_USER` and
  `MAILPIT_PASSWORD`. The sandbox stays for checks before the merge and for a story whose QA names it
  (`**Environment:** sandbox`).
- **Heroku dyno types**: never decide to change a service's dyno type or quantity — they cost money and only the user
  decides. Warm the TEST apps up before a check instead (`scripts/qa-warmup.py`).
- **Formatting**: user-facing dates and amounts (pages, e-mails, contracts) go through the module's `TenantFormatter`
  (tenant's formats, locale, time zone, currency), never a hard-coded pattern or "FCFA".
- **Visit fee: off for now** (#886): no page of Partner Central or the public site shows, edits or mentions a visit
  fee, not even "Aucun frais de visite", until the payment module brings it back. There is no flag: the UI is removed,
  while the API, DTOs, stored fees and the sandbox keep `visitFee` on purpose, so neither render it nor delete it as unused.
  The prototype baseline still shows it: leave it out when porting. Contract commissions are unaffected.
- **Domain language**: `GLOSSARY.md` (root) is the vocabulary: use its terms, English in code and docs, French in
  UI copy, never a word it lists under *Avoid*; a missing or wrong term is proposed to the user, who
  owns the file: no agent edits it unasked, and bir's agents never do (its reviewer blocks a PR that touches it).
- **Design system**: `DESIGN.md` (root) is the entry point; the rules live in `docs/references/design/` — the tokens
  DS-1 binds to. A shared UI rule goes there, not in a module `AGENTS.md`.
- **Prototypes**: `docs/prototype/<component>/` on `main` (`web`, `partner-central`, `esignature`, `server`) is the
  baseline (in its `v2/` folder for `web` and `partner-central`): a PRD's or story's prototype starts from a copy of its component's pages and assets, so it shows the change
  against today's UI, never a blank page. The change is built on the `bir` branch, in the PRD's
  `.bir/prd/<NNN>-<slug>/prototype/`, or in the story's own `.bir/stories/<id>/prototype/` when it has no PRD or needs
  more than its PRD's shows (it then starts from the PRD's), then ported into the templates (what ships);
  the PR porting it folds the approved change back into the baseline. Never delete the baseline, never serve it.
  Every page works without JavaScript; scripts only enhance.
- **DTO changes**: the server and the web apps deploy separately, in no set order, so a `ndopify-dto` change stays
  wire-compatible: fields are added and optional, readers ignore unknown ones, a removal waits for a later PR.

## Network & Environment Hygiene (Hard Rules)

These override the task, even to reproduce or test a bug. If a network, DNS or TLS command fails, stop and report the exact
command and error output; ask before any workaround touching system/user config or network routing.

- Never create, run or leave behind a local proxy, CONNECT forwarder, MITM shim, DNS workaround or detached listener
  (e.g. under `~/.cache/` or on loopback `127.0.0.1:8888`), nor spawn background daemons or `launchd` agents.
- Never modify shell startup/config files (`~/.zshenv`, `~/.zshrc`, `~/.zprofile`, `~/.bashrc`, `~/.curlrc`, `/etc/hosts`)
  to set `HTTP_PROXY`, `HTTPS_PROXY`, `ALL_PROXY`, `NO_PROXY`, `SSL_CERT_FILE`, `GIT_SSL_CAINFO` or `GODEBUG`, nor change
  proxy, DNS, firewall or keychain settings.
- Never modify sensitive files: `.env*`, credentials, tokens, private keys, CI secrets, `settings.xml`, `~/.ssh`, `~/.aws`.

## Testing Conventions

**Assertions:** use `kotlin.test` (`assertEquals`, `assertTrue`, `assertNull`, `assertFailsWith`, etc.), never
`org.junit.jupiter.api.Assertions.*` or `...assertThrows`; `@Test` from JUnit or `kotlin.test` is fine. No build gate
enforces it (ktlint doesn't check semantics); review does.

**Mocks:** `mockito-kotlin` (`com.nhaarman.mockitokotlin2`: `mock`, `doReturn(...).whenever(...)`, `argumentCaptor`,
`verify`) in every module. Tests mirror the main package (`<package>/<Class>Test.kt`); each module's `AGENTS.md` has
its patterns.

## Code Style

- Kotlin, formatted by ktlint (every build fails on a violation; `mvn antrun:run@ktlint-format` fixes most).
- KDoc on a public class or method says what it is for and the non-obvious rules (error codes in check order, why
  something is deliberately not checked); never a comment that restates the code.
- UI text, e-mails and contracts are French; code, comments, logs and docs English.
- A template comment is Thymeleaf's `<!--/* … */-->`, removed at render; a plain `<!-- -->` ships to users.

### Engineering principles

bir's rule sets (`~/.bir/kit/references/engineering/`) are what the agents enforce: the `analyst` commits a plan to
them, the `developer` and `reviewer` cite them in code and review, and the `designer` reads the web and privacy sets.
They name no repository, module or framework. Which agent reads which set is fixed in bir
(`~/.bir/kit/references/README.md`, *Rules per agent*), not a profile setting.

The named bindings resolve to *Cross-module rules*, *Testing Conventions* and *Code Style* above, which outrank the
rule sets; a convention changes there, in one place, never both.

## README.md Files

Every module README has CI-managed badges as the first lines, right after the `# <module-name>` heading: `main` and
`pull_request` workflow-status badges (all modules) pointing at `.github/workflows/<module>-main.yml` /
`<module>-pr.yml`, and a JaCoCo coverage badge (all modules except `ndopify-dto`) pointing at
`.github/badges/<module>-jacoco.svg`.

Preserve these badges whenever a README is edited: edit it with a targeted edit (not a full rewrite) so the badge
block isn't clobbered, and if a rewrite is unavoidable carry the badge lines over verbatim.
