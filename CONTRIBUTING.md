# Contributing to ndopify-mono

This guide gets a local development environment running: the toolchain, the MySQL database, and the external
services `ndopify-server` talks to — an SMTP server for email (Mailpit), the DeepSeek LLM API (used by both AI
clients today), the Telegram Bot API, and, only when exercising real calls, the MTN Mobile Money API.

## Prerequisites

| Tool    | Version | Notes                                                              |
|---------|---------|--------------------------------------------------------------------|
| JDK     | 25      |                                                                    |
| Maven   | 3.9+    |                                                                    |
| MySQL   | 8+      | `root` user with **no password** (matches `application.yml`)       |
| Mailpit | latest  | Local SMTP server that catches outgoing email (see [Email](#email-mailpit)) |

On macOS:

```bash
brew install openjdk@25 maven mysql mailpit
brew services start mysql
```

Create the database (Flyway creates the tables on first start):

```bash
mysql -u root -e "CREATE DATABASE IF NOT EXISTS ndopify"
```

## Environment variables

`ndopify-server`'s tests run without any secret, but the app needs `TELEGRAM_TOKEN` and `TELEGRAM_BOT_USERNAME`: they
have no default, and it doesn't start without them. `DEEPSEEK_API_KEY` is optional: set it to exercise the
AI features (document extraction, generated listing text); without it those endpoints fail when called. The deployed
profiles (`test`, `prod`) require it and refuse to start without it.

| Variable           | Used for                                               | How to get it                        |
|--------------------|--------------------------------------------------------|--------------------------------------|
| `TELEGRAM_TOKEN` (required) | The Telegram bot, polled locally | [Telegram bot](#telegram-bot) |
| `TELEGRAM_BOT_USERNAME` (required) | The `t.me` link of the Telegram connection e-mail | [Telegram bot](#telegram-bot) |
| `DEEPSEEK_API_KEY` | Both AI clients: document extraction and generated text | [DeepSeek API](#deepseek-api)         |

Put it in your shell profile (e.g. `~/.zshrc`) so every terminal and your IDE's run configurations see it:

```bash
export TELEGRAM_TOKEN=<your-dev-bot-token>
export TELEGRAM_BOT_USERNAME=<your-dev-bot-username>
export DEEPSEEK_API_KEY=<your-deepseek-api-key>
```

The agent workflow reads `DEEPSEEK_API_KEY` too (see [Agent runtime](#agent-runtime)). Never commit real keys.

## Agent runtime

To drive the story workflow you also need the agent runtime, not only the app:

1. Install [OpenCode](https://opencode.ai), then add the
   [`superpowers`](https://github.com/obra/superpowers) plugin to `~/.config/opencode/opencode.json`:

   ```json
   { "plugins": ["superpowers@git+https://github.com/obra/superpowers.git"] }
   ```

2. Sign in to GitHub with an account that can read this repository and edit the `ndopify` project board:
   `gh auth login`. The agents create branches, pull requests and board updates through `gh`.
3. Export the key the agents use:
   - `DEEPSEEK_API_KEY` (above) for every agent — `bir` and its nine subagents — on `deepseek-flash` and
     `deepseek-v4-pro`; the application only needs it for its AI features.
4. Install the design skills the `designer` agent loads, under `~/.config/opencode/skills/` (or `~/.claude/skills/`):
   [`ux-journey-architect`](https://github.com/Cornjebus/neo-user-journey),
   [`power-design`](https://github.com/ItsssssJack/power-design) and
   [`impeccable`](https://github.com/pbakaus/impeccable).
5. Check the rest with `python3 ~/.bir/tools/bir.py doctor .`, once the kit is installed (below): the `product` agent
   also needs the [`grilling`](https://github.com/mattpocock/skills) skill, the `designer`, `tester`, `investigator`
   and `presenter` need `playwright-cli` and a browser, and the `presenter` records its demo videos with `ffmpeg`
   (installed by `bir update` when missing; without it the video is WebM).
6. For the `tester`'s checks and the deployer's rollback on TEST, export the variables the profile's
   `environment.test` requires (`requires.env` and the `${NDOPIFY_SERVER_URL}` it stamps in); `bir doctor .` reports
   any missing or empty one:
   - `HEROKU_API_KEY`: the Heroku API key each component's `rollback` command (`scripts/heroku-rollback.py
     <component>`) uses to roll back its `-test` app after a red deployment run (never put it in the profile or a
     command line);
   - `NDOPIFY_SERVER_URL`: the TEST server base URL (the same variable the three web apps' `test` profile reads);
   - `QA_SIGN_IN_SECRET`: the TEST QA sign-in secret (the `ndopify-server-test` Heroku config var);
   - `QA_EMAIL_DOMAIN`: the owner-controlled e-mail domain of the QA persona addresses;
   - `MAILPIT_SERVER_URL`: the TEST Mailpit base URL, whose hosted inbox holds the QA-domain TEST e-mail;
   - `MAILPIT_USER`, `MAILPIT_PASSWORD`: the inbox's basic-auth credentials (the `ndopify-server-test` config vars).
   The QA scripts read them from the environment only; they never appear in the profile, a command line, output or
   evidence.

The agents, skills and rule sets are the [bir](https://github.com/wutsi/bir) kit, installed once per machine —
`git clone https://github.com/wutsi/bir.git ~/.bir && python3 ~/.bir/tools/bir.py install` — into the user agents and
skills directories of OpenCode and Claude Code, and updated with `python3 ~/.bir/tools/bir.py update`. Nothing of it
is copied into this repository: change it in bir. The instructions are
`AGENTS.md`; Claude Code reads them through `CLAUDE.md`, a one-line `@AGENTS.md` import. Models are set in
[`opencode.jsonc`](opencode.jsonc) under `agents` for OpenCode; on Claude Code every agent runs on the session's
model (the profile sets no `agent_models.claude`). See
[bir's `WORKFLOW.md`](https://github.com/wutsi/bir/blob/main/kit/WORKFLOW.md) for the workflow and [docs/agentic-workflow.md](docs/agentic-workflow.md)
for this repository's board and models.

## External services

### Email (Mailpit)

`ndopify-server` sends email (e.g. one-time sign-in codes) over SMTP to `localhost:1025`. Locally, Mailpit plays
that server: it accepts every message and shows it in a web inbox instead of delivering it.

The default `spring.mail` config in `modules/ndopify-server/src/main/resources/application.yml` sends to
`localhost:1025` with SMTP auth and STARTTLS both off, which is exactly what Mailpit accepts by default:

```bash
mailpit
```

```bash
cd modules/ndopify-server
mvn spring-boot:run
```

- SMTP: `localhost:1025`
- Inbox: http://localhost:8025 — every email the server sends shows up here

The sandbox (`modules/ndopify-sandbox/sandbox.sh`) needs `mailpit` installed too, but starts its own, separate from
this one: SMTP `1026`, inbox http://localhost:8026.

Tests don't need Mailpit: each test JVM starts an embedded GreenMail server on a free localhost port it allocates
(`spring.mail.properties.mail.smtp.port`) and creates its own MySQL schema, `ndopify_t_<worktree-hash>_<pid>`,
dropping it when the JVM exits. Set `NDOPIFY_TEST_DB_KEEP=1` to keep the schema after the run for inspection. A hard
kill can leave stale schemas behind; with no server test JVM running, list and drop them with:

```bash
mysql -u root -Nse "SELECT schema_name FROM information_schema.schemata WHERE schema_name LIKE 'ndopify\\_t\\_%'" |
  while read -r db; do mysql -u root -e "DROP DATABASE \`$db\`"; done
```

### Telegram bot

The server polls Telegram for the bot's updates (`ndopify.telegram.transport: polling`), so use your own **dev bot**,
never the deployed one: polling would take its updates.

1. In Telegram, create a bot with [@BotFather](https://t.me/BotFather) (`/newbot`).
2. Put its token in `TELEGRAM_TOKEN` and its username, without the `@`, in `TELEGRAM_BOT_USERNAME`.

### MTN Mobile Money API

The `party` domain uses MTN's **Collection** product to check that an agent's mobile-money number belongs to the
name they declared (KYC). Locally the server runs against MTN's **sandbox**
(`ndopify.mobile-money.mtn.environment: sandbox`), which uses test data and moves no real money.

1. Create an account on the [MTN MoMo Developer Portal](https://momodeveloper.mtn.com).
2. Under **Products**, subscribe to **Collections**.
3. In your profile, copy the subscription's **Primary key** and start the server with it as
   `NDOPIFY_MOBILEMONEY_MTN_COLLECTION_SUBSCRIPTIONKEY`, which overrides
   `ndopify.mobile-money.mtn.collection.subscription-key` (`MTN_COLLECTION_SUBSCRIPTION_KEY` is only read by the
   `test` and `prod` profiles).

That's all the sandbox needs: on first use, the server creates its own sandbox API user and API key with that
subscription key (`MtnUserProviderSandbox`). `ndopify.mobile-money.mtn.collection.user-id` and `api-key` default to
dummy placeholders; leave them as they are locally. They are only set in production, where MTN issues the API user
and key. The server boots without any MTN setting, so this section is only needed for real MTN calls.

### DeepSeek API

`ndopify-server` uses two Spring AI `ChatClient`s (`ChatClients.VISION` and `ChatClients.TEXT`): the vision client
extracts information from photos of identity documents and listing pictures, the text client generates listing
titles, summaries and descriptions. Both currently point at DeepSeek:

- `spring.ai.openai` (vision, OpenAI-compatible): `https://api.deepseek.com`, model `deepseek-flash`
- `spring.ai.deepseek` (text): `https://api.deepseek.com`, model `deepseek-flash`

1. Create an account on the [DeepSeek platform](https://platform.deepseek.com).
2. Add credit to the account (API calls are billed per token).
3. Create an API key and put it in `DEEPSEEK_API_KEY`.

## Running locally

Start the services first (MySQL, Mailpit), then the apps:

| App                       | Command                                                  | URL                                    |
|---------------------------|----------------------------------------------------------|----------------------------------------|
| `ndopify-server`          | `cd modules/ndopify-server && mvn spring-boot:run`       | http://localhost:8080 — Swagger UI at `/api.html` |
| `ndopify-partner-central` | `cd modules/ndopify-partner-central && mvn spring-boot:run` | http://localhost:8081                  |
| `ndopify-web`             | `cd modules/ndopify-web && mvn spring-boot:run`            | http://localhost:8082                  |
| `ndopify-esignature`      | `cd modules/ndopify-esignature && mvn spring-boot:run`     | http://localhost:8083                  |

All three web apps call `ndopify-server` at `http://localhost:8080` (`ndopify.server.api.base-url`), so start the
server first. Each also needs a tenant whose `partnerCentralUrl` / `publicPortalUrl` / `eSignaturePortalUrl` matches
the URL you browse to (the local seed data uses the ports above).

First-time setup: import the reference data for at least one country (ISO country code, e.g. `CM`):

```bash
curl "http://localhost:8080/v1/locations/import?country=CM"
```

## Build, test and code quality

```bash
mvn install -Dheadless=true          # whole monorepo
cd modules/<module> && mvn test      # one module (endpoint tests need MySQL running)
mvn test -Dtest=ClassName#method     # one test
mvn antrun:run@ktlint-format         # auto-format Kotlin
mvn verify                           # tests + JaCoCo coverage gate

# While iterating: only the touched tests, ktlint/JaCoCo/build metadata off (~20 s, not the whole module suite)
mvn -Pfast test -Dtest='FooTest,BarTest'
mvn -Pfast test-compile                # compile check only
mvn -Pfast -T 1C install -DskipTests   # whole reactor, modules in parallel
```

For the shortest command startup, run the same goals through the Maven Daemon (`sdk install mvnd`, then `mvnd -Pfast
test …`): it keeps the JVM and the plugin classloaders warm. Don't use it in CI, whose runners start cold.

The coverage thresholds are enforced by the build: see `jacoco.threshold.*` in the root `pom.xml` and any
per-module override.

## Conventions

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for how the system is built, and [`AGENTS.md`](AGENTS.md) for multi-tenancy,
testing and migration conventions. In short:

- Assertions use `kotlin.test` (`assertEquals`, `assertFailsWith`…), not JUnit's `Assertions`.
- Never edit an existing Flyway migration; add a new `V{version}__{description}.sql`.
- Keep the CI badges at the top of each module's `README.md` when editing it.
