# ndopify-mono

Maven monorepo for Ndopify — a multi-tenant platform for renting and selling property: agents and their KYC
verification, mandates (customers searching for a property or offering one, for rent or for sale) dispatched to agents,
the listings those mandates produce, the matching of listings to searches (an agent's own inventory first, then the
other agents' published listings: co-brokerage), customer visits, offers and contracts signed online, and mobile-money
integrations across Africa.

[![main](https://github.com/wutsi/ndopify-mono/actions/workflows/_main.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/_main.yml)
[![pr](https://github.com/wutsi/ndopify-mono/actions/workflows/_pr.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/_pr.yml)

## Project Status

Early-stage. Nine modules exist today — there is no SDK, admin console or tracking-server module (yet).

## Modules

| Module                                                     | Description                                                                                                                                                                                                                                                                                                                                                                        |
|------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| [ndopify-dto](modules/ndopify-dto)                         | Shared request/response DTOs and contracts — no business logic                                                                                                                                                                                                                                                                                                                     |
| [ndopify-mail](modules/ndopify-mail)                       | Library of the e-mail templates, their renderer and the SMTP sender, shared by the server and the sandbox                                                                                                                                                                                                                                                                          |
| [ndopify-server](modules/ndopify-server)                   | REST API backend (Spring Boot): agents and KYC, mandates and dispatch, contracts and e-signature, listings, matching, visits, offers, the Telegram bot and mobile money                                                                                                                                                                                                                                      |
| [ndopify-partner-central](modules/ndopify-partner-central) | Agent-facing web app (Spring Boot + Thymeleaf, French): sign-up, e-mail OTP sign-in, KYC, mandate offers and follow-up, listings, matched properties (co-brokerage ones open the other agent's listing read-only), their visits (confirm, check in/out, no-show), the other agents' visits of their own listings, offers up to the closing, *Ma performance*, the Telegram connection, plus the public *Trouver un bien* and *Proposer un bien* wizards |
| [ndopify-esignature](modules/ndopify-esignature)           | Signer-facing contract and offer pages (Spring Boot + Thymeleaf, French): e-mail OTP sign-in, read and sign a contract, sign, approve or refuse an offer, plus the public verify pages of the signatures' QR codes                                                                                                                                                                                                             |
| [ndopify-web](modules/ndopify-web)                         | Public marketing site (Spring Boot + Thymeleaf, French): tenant pages, a published listing's public page, the match-proposal page and its answer, the customer's visit page, the mandate's e-mail confirmation page, plus links to Partner Central's public wizards                                                                                                                                                                                   |
| [ndopify-web-core](modules/ndopify-web-core)               | Library of the infrastructure shared by the three web apps: tenant resolution and formatting, access-token cookie and JWT decoding, REST interceptors and the tenant client                                                                                                                                                                                                        |
| [ndopify-cli](modules/ndopify-cli)                         | Operator investigation CLI (Kotlin, no Spring): configuration check, `whoami`, operator keys (`key`), read-only `search` and `get` of a tenant's records; installed with one command, packaged as an executable jar                                                                                                                                                                                      |
| [ndopify-sandbox](modules/ndopify-sandbox)                 | Local, never-deployed mock of the server for demos and acceptance checks: the web apps run against it unchanged, with sandbox personas and a local inbox                                                                                                                                                                                                                           |

## Technologies

- **Language**: Kotlin, JDK 25
- **Framework**: Spring Boot (Web, Data JPA, Security, Cache, Validation, Actuator), Thymeleaf (partner central,
  e-signature, web)
- **AI**: Spring AI, with two `ChatClient`s: a vision client (OpenAI-compatible, for the KYC documents and listing
  pictures) and a text client (DeepSeek, for text-only prompts). Both currently point at DeepSeek's API
  (`deepseek-flash`) and read `DEEPSEEK_API_KEY`
- **Database**: MySQL, with Flyway for versioned schema migrations
- **API docs**: SpringDoc OpenAPI / Swagger UI
- **Build**: Maven
- **Code quality**: ktlint (formatting), JaCoCo (coverage gate)

## Architecture

[ARCHITECTURE.md](ARCHITECTURE.md) describes how the system is built: the modules and their dependencies, the server's
domains, the key flows (tenancy, sign-in, signing, notifications) and the deployment. The rules for changing it are in
[AGENTS.md](AGENTS.md).

## Getting Started

Requirements: JDK 25, Maven 3.9+, MySQL 8+ (local `root` user with no password). For OTP sign-in e-mails, a local
SMTP catcher such as [Mailpit](https://mailpit.axllent.org/) on `localhost:1025`. For the LLM calls, an optional
`DEEPSEEK_API_KEY` (both clients currently use DeepSeek); the app boots without it and the AI features fail when
called. `TELEGRAM_TOKEN` and `TELEGRAM_BOT_USERNAME` are **required**: the server doesn't start without them (see
[CONTRIBUTING.md](CONTRIBUTING.md#environment-variables)).

```bash
# Build the whole monorepo
mvn install -Dheadless=true

# Run the server (starts on port 8080, Swagger UI at /api.html)
cd modules/ndopify-server
mvn spring-boot:run
```

First-time local setup requires importing reference data:

```bash
curl "http://localhost:8080/v1/locations/import?country=<ISO-country-code>"
```

Run the partner central (starts on port 8081, expects `ndopify-server` on `http://localhost:8080`):

```bash
cd modules/ndopify-partner-central
mvn spring-boot:run
```

Run the e-signature portal (starts on port 8083, also expects `ndopify-server` on `http://localhost:8080`):

```bash
cd modules/ndopify-esignature
mvn spring-boot:run
```

Run the public website (starts on port 8082, also expects `ndopify-server` on `http://localhost:8080`):

```bash
cd modules/ndopify-web
mvn spring-boot:run
```

Each web app resolves its tenant from the URL you browse to: the tenant's `partnerCentralUrl` /
`publicPortalUrl` / `eSignaturePortalUrl` must match it (e.g. `http://localhost:8081` / `http://localhost:8082` /
`http://localhost:8083`), as the local seed data does.

Full local setup — database, Mailpit, the agent runtime and API keys — is in [CONTRIBUTING.md](CONTRIBUTING.md).

## How we build

Every change is a story on the project board, taken from its PRD to Done by nine agents. You talk to `bir`,
which dispatches `product`, `designer`, `analyst`, `developer`, `reviewer`, `deployer`, `tester` and `investigator`; the
`bir-*` skills run the same steps from a plain session. Their definitions are the
[bir](https://github.com/wutsi/bir) kit, installed per machine, and their models in [`opencode.jsonc`](opencode.jsonc) and the profile.

The `designer` builds prototypes with three design skills — journey, visual language, critique — installed in the AI
environment and not vendored here; [CONTRIBUTING.md](CONTRIBUTING.md#agent-runtime) has the install.

See [docs/agentic-workflow.md](docs/agentic-workflow.md) for the board and the agents' models, and
[bir's `WORKFLOW.md`](https://github.com/wutsi/bir/blob/main/kit/WORKFLOW.md) for the review loop.

## License

This project is licensed under the MIT License - see the [LICENSE.md](LICENSE.md) file for details.
