# CLAUDE.md

This file provides guidance to the coding agents (OpenCode, or Claude Code) when working with code in this
repository. The agent definitions in `.claude/` are shared by both; their models are set in `opencode.jsonc`.

## Project Status

`ndopify-mono` is an early-stage monorepo. The group/package is `com.wutsi.ndopify`. Six modules currently exist:

- `modules/ndopify-dto` — shared DTOs/contracts (no business logic)
- `modules/ndopify-server` — the REST API backend (Spring Boot)
- `modules/ndopify-partner-central` — agent-facing web app (Spring Boot + Thymeleaf, French UI), package
  `com.wutsi.ndopify.npc`. No database; talks to `ndopify-server` over REST. Covers sign-up, KYC, mandate offers and
  follow-up, listings, matched properties, and the public *Trouver un bien* / *Proposer un bien* wizards.
- `modules/ndopify-esignature` — signer-facing contract sign page (Spring Boot + Thymeleaf, French UI), package
  `com.wutsi.ndopify.esignature`. No database; talks to `ndopify-server` over REST.
- `modules/ndopify-web` — public marketing site (Spring Boot + Thymeleaf, French UI), package
  `com.wutsi.ndopify.web`. No database; reads the tenants and the published listings from `ndopify-server` (and, signed in with the match link's
  `public-portal` token, the customer's match, mandate and agent), and links to Partner Central's
  public wizards.
- `modules/ndopify-web-core` — library of the infrastructure shared by the web apps (`TenantContext`,
  `TenantFormatter`, REST interceptors, `NdTenantClient`, the access-token and JWT classes), package
  `com.wutsi.ndopify.web.core`. Used by all three web apps, each declaring its beans in `config/WebCoreConfiguration`.

All six are in the root `pom.xml` reactor. The Spring Boot apps are deployed to Heroku by their own GitHub
workflows; `ndopify-dto` and `ndopify-web-core` are released to GitHub Packages. There is no SDK, admin console or
tracking-server module yet (the tenant has an `adminConsoleUrl`, and `admin-console` tokens exist, but no code here).
Do not assume they exist or scaffold code that depends on them.

Each module has its own `CLAUDE.md`, loaded when working on its files: code organization, testing patterns, and
the module's rules. `modules/ndopify-server/CLAUDE.md` (domains, platform, multi-tenancy, tests, migrations, JPA
utilities), `modules/ndopify-partner-central/CLAUDE.md`, `modules/ndopify-esignature/CLAUDE.md`,
`modules/ndopify-web/CLAUDE.md`, `modules/ndopify-web-core/CLAUDE.md` and `modules/ndopify-dto/CLAUDE.md` (DTO
conventions and the release flow). Keep
module-specific guidance there, and in this file only what applies to several modules.

**Size budget** (`DOC-7`): 300 lines for this file and for each module `CLAUDE.md`. They hold conventions and
cross-cutting rules only. A feature's behaviour (an endpoint, a page, a message, a field, an error sentence) goes in
its KDoc, its tests and its plan, never here (`DOC-3`). An edit that would go over the budget replaces or prunes text
in the same PR.

## Repository Layout

- `modules/<module>/` — the six modules above.
- `pom.xml` — parent POM and reactor; `settings.xml` — the Maven settings CI uses (`-s settings.xml`) to reach
  GitHub Packages, where `ndopify-dto` is published.
- `.github/workflows/` — per module, `<module>-pr.yml` (build + tests on a pull request) and `<module>-main.yml`
  (build, coverage badge, deploy on `main`), triggered by changes under the module's path; `_pr.yml` / `_main.yml`
  build everything when the root POM or settings change. `.github/badges/` holds the generated JaCoCo badges.
- `docs/prd/<NNN>-<slug>/` — a PRD's home on `main`: `README.md` (the PRD), `prototype/` (the HTML the designer
  builds) and `images/` (screenshots and diagrams the PRD embeds); its `plans/` (the plans of the stories under its
  epic) lives on the `design` branch. `docs/prd/README.md` indexes them as `PRD-NNN`.
- `docs/superpowers/` — on `main`, only the pointer `README.md`; story plans (`plans/`) and design specs (`specs/`) live
  on the `design` branch at the same paths, never on `main`, kept after the work as the design record: a story with no
  PRD files `<id>-<title>.md` (its contract, see `.claude/project-profile.md`), a story whose epic cites a PRD files
  under that PRD's `plans/` (`plans.prd_subdir`), a change with no story — an agent or workflow change — files
  `<YYYY-MM-DD>-<topic>.md`, and the brainstorming flow commits a spec there. `docs/reviews/YYYY-MM-DD-code-review.md`
  holds the code reviews (gitignored, local only).
- `.claude/agents/`, `.claude/skills/` — the workflow's agents and skills; `.claude/references/engineering/` — the
  project-agnostic rule sets they read (coding, security & tenancy, API & data, web & UX, operations, privacy);
  `docs/agentic-workflow.md` is the human-facing page for the board, the agents and the review loop.
- `MEMORY.md` — the lessons with no other home (see *Memory* under *Cross-module rules* below).

## Build & Test Commands

### Full Build

```bash
# Build entire monorepo
mvn install -Dheadless=true

# Build a single module
cd modules/<module-name>
mvn package
```

### Testing

```bash
# Run all tests for a module
cd modules/ndopify-server
mvn test

# Run a single test class
mvn test -Dtest=ClassName

# Run a single test method
mvn test -Dtest=ClassName#methodName
```

`ndopify-server` endpoint tests use `TestRestTemplate` against a real MySQL database (Flyway-migrated), so a local
MySQL instance must be running (see Environment Setup below). `ndopify-partner-central`, `ndopify-esignature`,
`ndopify-web` and `ndopify-web-core` tests are plain unit tests / standalone `MockMvc` and need neither MySQL nor a
running server. `ndopify-dto` has no tests.

### Code Quality

```bash
# ktlint runs automatically during the validate phase
mvn validate

# Auto-format code with ktlint
mvn antrun:run@ktlint-format

# Check test coverage (JaCoCo), enforced as a build-breaking gate
mvn verify
```

Coverage thresholds are set per-module and can override the parent POM's defaults — see `jacoco.threshold.line` /
`jacoco.threshold.class` in the root `pom.xml` and any per-module override (e.g. `modules/ndopify-server/pom.xml`)
for the current values; they change over time so are not duplicated here.

### Running the Server

```bash
cd modules/ndopify-server
mvn spring-boot:run          # starts on port 8080, Swagger UI at /api.html

cd modules/ndopify-partner-central
mvn spring-boot:run          # starts on port 8081, calls ndopify-server at ndopify.server.api.base-url

cd modules/ndopify-web
mvn spring-boot:run          # starts on port 8082, reads tenants, listings and matches from ndopify-server

cd modules/ndopify-esignature
mvn spring-boot:run          # starts on port 8083, calls ndopify-server like partner-central
```

The web apps find their tenant by matching the request URL against the tenant's `partnerCentralUrl` /
`publicPortalUrl` / `eSignaturePortalUrl` (`T_TENANT`), so locally these must be set to the `http://localhost:<port>`
URLs, as the local seed data (`db/migration/local/`) does.

First-time local setup requires importing reference data (see `LocationEndpoints` / `ApplicationEndpoints`):

```bash
curl "http://localhost:8080/v1/locations/import?country=<ISO-country-code>"
```

## Environment Setup

Required for local development (see `application.yml` and the module POMs):

- JDK 25, Maven 3.9+
- MySQL 8+, with the `root` user having **no password** (matches the default `application.yml` datasource)

- An SMTP server on `localhost:1025` (e.g. Mailpit) to receive e-mails sent by `ndopify-server` (agent welcome,
  OTP codes) — see `spring.mail` in `application.yml`.
- No JWT secret to set: `application.yml` has a dummy `ndopify.security.jwt.secret` (deployed servers use
  `JWT_SECRET`, see *Token signing* in `modules/ndopify-server/CLAUDE.md`).
- `DEEPSEEK_API_KEY` for the LLMs of `ndopify-server` (Spring AI): the vision client (`spring.ai.openai`,
  OpenAI-compatible) reads the KYC documents and listing pictures; the text client (`spring.ai.deepseek`) is for
  text-only prompts. Both currently point at DeepSeek (`deepseek-flash`) and read the same key. Optional locally —
  `application.yml` defaults it to a dummy, so the app and its tests boot without it; the `test` and `prod` profiles
  require it. See `AIConfiguration` / `ChatClients`. OpenCode's agents read the same key, `reviewer` included, so a
  machine that runs the story workflow needs it too. Agent models are set in `opencode.jsonc`, never in
  `.claude/agents/*.md` (those files are shared with Claude Code).
- `TELEGRAM_TOKEN` for the Telegram bot of `ndopify-server` (`ndopify.telegram.token`), with no default: the app
  doesn't start without it. Locally it's a separate **dev bot** token, so that local long polling never takes the
  `Telegram` bot's updates from TEST. Deployed environments have no default either: they read `TELEGRAM_TOKEN`, and
  (webhook mode) `SERVER_URL` and `TELEGRAM_WEBHOOK_SECRET` — the app registers `${SERVER_URL}/telegram/webhook` with
  that secret at startup. See *Telegram* in `modules/ndopify-server/CLAUDE.md`.
- `TELEGRAM_BOT_USERNAME` for the bot's public username (`ndopify.telegram.username`, e.g. `ndopify_bot`), with no
  default: it builds the `https://t.me/<bot>?start=<token>` deep link of the Telegram connection e-mail.

No RabbitMQ or messaging broker is wired up in `ndopify-server` today — don't assume one exists. MTN Mobile Money
credentials (`ndopify.mobile-money.mtn.*` in `application.yml`) default to dummy sandbox placeholders and don't need
to be set for local dev unless you're exercising real MTN calls.

## Architecture Overview

### Module Dependency

```
ndopify-dto  →  ndopify-server
ndopify-dto  →  ndopify-web-core
ndopify-dto, ndopify-web-core  →  ndopify-partner-central  ──(REST, runtime)──▶  ndopify-server
ndopify-dto, ndopify-web-core  →  ndopify-esignature       ──(REST, runtime)──▶  ndopify-server
ndopify-dto, ndopify-web-core  →  ndopify-web              ──(REST, runtime)──▶  ndopify-server
```

DTOs live in `ndopify-dto` and are the request/response contracts shared by the server and its clients. `ndopify-dto`
must never depend on another module of the repo, and the web apps (`ndopify-partner-central`, `ndopify-esignature`,
`ndopify-web`) must not depend on `ndopify-server` nor on each other at build time — only call the server over HTTP.
They may depend on `ndopify-web-core` (a released version, like `ndopify-dto`: `ndopify-web-core.version` in the root
`pom.xml`).
Infrastructure shared by the web apps (`TenantContext`, `TenantFormatter`, the REST interceptors, `NdTenantClient`, the
access-token and JWT classes) lives in `ndopify-web-core`, never copied into a web app: a fix there needs a web-core
release, then a bump of `ndopify-web-core.version`.

### Cross-module rules

The detail is in each module's `CLAUDE.md`; these hold across modules:

- **Tenancy**: ndopify-server enforces it with Hibernate multi-tenancy (`@TenantId` entities, `TenantContext`), never
  hand-written predicates. The tenant comes from the JWT; the `X-Tenant-ID` header only counts on a public endpoint
  without a token. The web apps resolve the tenant from the request URL (`partnerCentralUrl` / `eSignaturePortalUrl`
  / `publicPortalUrl`); Partner Central, the e-signature portal and the public web app send it as `X-Tenant-ID`.
- **Token trust**: only ndopify-server has the JWT secret and checks signatures. Partner Central's, the e-signature
  portal's and the public web app's `JwtDecoder` read the claims **without checking the signature**: a web app never acts on a claim alone,
  only uses it to pick what to ask ndopify-server, which checks the token on each call (a 401 from it clears the
  web app's cookie).
- **Contract signing**: only the contract party itself signs, from the e-signature portal (`e-signature` JWT whose
  party is the contract party's). No admin bypass, nobody signs on another's behalf — never add one.
- **Formatting**: dates and amounts shown to users (pages, e-mails, contracts) go through the module's
  `TenantFormatter` (tenant's formats, locale, time zone, currency symbol), never a hard-coded pattern or "FCFA".
- **Design system**: `DESIGN.md` (root) is the entry point — frontmatter, *Overview* and index — and the rules live
  in `docs/references/design/` (foundations, components, patterns, forms, values, do's and don'ts); those are the
  tokens DS-1 binds to. A UI rule shared by several web apps goes there, not in a module's `CLAUDE.md`. Not to be
  confused with `.claude/references/` (the project-agnostic rule sets).
- **Prototypes**: `src/main/html/` in partner-central, esignature and web is the standing prototype: never serve it,
  and never delete or "clean up" anything in it. The `product-manager` has a feature's prototype built and approved in
  `docs/prd/<NNN>-<slug>/prototype/`; the implementation ports the approved pages into the module's `src/main/html/`.
  Every page works without JavaScript; scripts only enhance.
- **DTO changes**: a change to `ndopify-dto` needs a DTO release before the modules using it can be deployed (see
  *Versioning and Release* in `modules/ndopify-dto/CLAUDE.md`).
- **Memory**: `MEMORY.md` holds the lessons that (1) recur, (2) are true of this repository for every agent and (3)
  have no home yet — a tooling trap, a step a workflow forgets, a cross-module coupling nobody wrote down. Not a
  module fact (its `CLAUDE.md`), a general principle (a rule ID), a one-off (its plan or review), nor anything a test
  can enforce — write the test instead. One line each:
  `- YYYY-MM-DD · [agent] <the lesson> — <the cost it caused>. (#<source>)`, 100 lines at most; two lanes that each
  append a lesson conflict at the end — keep both, in either order, and never rebase one away. The fixer of a review
  pass (the analyst, for a plan defect) writes and commits it in its own commit, never the deployer; the human prunes
  at `Done`, promoting an entry that generalises and deleting the stale one. It ranks **below** this file, the module
  `CLAUDE.md`s and the rule sets — an entry that contradicts them is deleted, never followed. No entry without a
  source.

## Testing Conventions

**Assertions:** use `kotlin.test` (`assertEquals`, `assertTrue`, `assertNull`, `assertFailsWith`, etc.), never
`org.junit.jupiter.api.Assertions.*` or `org.junit.jupiter.api.assertThrows`. `@Test` from either JUnit or
`kotlin.test` is fine — this convention is only about the assertion calls. Not currently enforced by a build gate
(ktlint doesn't check semantics); enforce via code review.

**Mocks:** `mockito-kotlin` (`com.nhaarman.mockitokotlin2`: `mock`, `doReturn(...).whenever(...)`, `argumentCaptor`,
`verify`) in every module. Tests mirror the main package (`<package>/<Class>Test.kt`). Each module's `CLAUDE.md` has
its own patterns: endpoint integration tests against MySQL in `ndopify-server`, `MockMvc` controller tests and
real-Thymeleaf template tests in the web apps.

## Code Style

- Kotlin, formatted by ktlint (`mvn validate` fails on a violation; `mvn antrun:run@ktlint-format` fixes most).
- KDoc on a class or public method says what it's for and the non-obvious rules (error codes in the order they're
  checked, why something is or isn't checked); no comment that restates the code.
- UI text, e-mails and contracts are in French; code, comments, logs and docs in English.

### Engineering principles

`.claude/references/engineering/` holds the rule sets the `analyst`, `developer` and `reviewer` agents enforce, each
naming rules by ID (the `analyst` commits a plan to them, the `developer` and `reviewer` cite them in code and review);
the `designer` and the `product-manager` read the web and privacy sets. They are project-agnostic and name no
repository, module or framework,
and each is registered in `.claude/project-profile.md` under `references` — an unregistered file is read by nobody:

- `coding-principles.md` — SOC, DOC, DRY, KISS, TDD, YAGNI
- `security-principles.md` — AUTH, TRUST, TEN, SEC
- `api-and-data-principles.md` — API, DATA
- `web-principles.md` — WEB, A11Y, DS
- `operations-principles.md` — OPS
- `privacy-principles.md` — PRIV

Where a rule says "the module's formatter", "the tenant resolver" or "the repository's assertion library", it binds to
what *Cross-module rules*, *Testing Conventions* and *Code Style* above designate, and those sections outrank it.
Change a convention there and the principles follow — never restate a convention in both places.

## Key Configuration Files

- `pom.xml` (root) — parent POM: shared dependencies, JaCoCo/ktlint plugin config, coverage thresholds
- `modules/*/pom.xml` — module-specific dependencies and overrides (e.g. `ndopify-server`'s coverage thresholds)
- `modules/ndopify-server/src/main/resources/application.yml` — default config (MySQL, Flyway locations, Jackson,
  mail, Spring AI, storage, SpringDoc/Swagger groups)
- `modules/ndopify-partner-central/src/main/resources/application.yml` — port 8081, `ndopify.server.api.base-url`
  (the same in `ndopify-web`, port 8082, and `ndopify-esignature`, port 8083)
- `application-test.yml` / `application-prod.yml` — profile overrides (`test` is the deployed test environment, set
  by the `*-main.yml` workflows; `qa` is ndopify-server's profile for its own tests)

## README.md Files

Every module README (`modules/<module>/README.md`) has CI-managed badges as the first lines, right after the
`# <module-name>` heading:

- `main` and `pull_request` GitHub Actions workflow-status badges (all modules), pointing at
  `.github/workflows/<module>-main.yml` / `<module>-pr.yml`.
- A JaCoCo coverage badge (`ndopify-server`, `ndopify-partner-central`, `ndopify-esignature`, `ndopify-web` and
  `ndopify-web-core`), pointing at the auto-generated SVG in `.github/badges/<module>-jacoco.svg`.

These badges must be preserved whenever a README is edited. Edit module READMEs with a targeted edit (not a
full-file rewrite) so the badge block isn't clobbered — and if a full rewrite is unavoidable, read the existing
file first and carry the badge lines over verbatim.
