# Architecture

How Ndopify is built and why: the map to read before a change that crosses modules or domains. It describes; the rules
to follow are in [AGENTS.md](AGENTS.md) and each module's own `AGENTS.md`, the vocabulary in
[GLOSSARY.md](GLOSSARY.md), the product in [PRODUCT.md](PRODUCT.md).

> **Scope:** only what changes rarely — no endpoint, field, schedule or setting. It names classes and packages without
> linking them: search for the name. Budget: 14,000 B (`DOC-7`).

## What the system does

Ndopify is a multi-tenant platform for renting and selling property. A customer opens a **mandate**: to search for a
property, or to offer one. The platform dispatches it to an agent, and the customer signs its contract online. An offered
property becomes a **listing**; listings are **matched** to search mandates, first in the agent's own inventory, then in
other agents' (co-brokerage). A match leads to a **visit**, then an **offer** both customers sign, then the closing.

## System overview

```mermaid
flowchart TB
    agent([Agent])
    customer([Customer, contract party, visitor])
    operator([Operator])

    subgraph ndopify[Ndopify]
        npc[ndopify-partner-central<br/>agent app, public wizards]
        web[ndopify-web<br/>public site]
        esign[ndopify-esignature<br/>read and sign]
        cli[ndopify-cli<br/>investigation CLI]
        server[ndopify-server<br/>REST API, jobs, Telegram bot]
        db[(MySQL)]
    end

    s3[(Amazon S3)]
    imagekit[ImageKit]
    smtp[SMTP server]
    mailpit[Mailpit<br/>QA e-mail, TEST]
    llm[DeepSeek]
    telegram[Telegram]
    momo[MTN Mobile Money]

    agent --> npc
    agent <--> telegram
    customer --> npc
    customer --> web
    customer --> esign
    operator --> cli
    npc -->|REST| server
    web -->|REST| server
    esign -->|REST| server
    cli -->|REST| server
    server --> db
    server --> s3
    server --> smtp
    server --> mailpit
    server --> llm
    server <--> telegram
    server --> momo
    imagekit -->|origin| s3
```

- `ndopify-server` is the only process with a database, business rules and the JWT secret. The others are its clients.
- There is **no message broker**: asynchronous work is in-process events, backed up by scheduled jobs.
- Images are stored in S3 and resized by ImageKit; locally, storage is the file system.

## Modules

| Module | Kind | Role |
|---|---|---|
| `ndopify-dto` | library | The REST contracts, shared by the server and its clients |
| `ndopify-mail` | library | E-mail templates, their renderer and the sender (SMTP, or Mailpit on TEST) |
| `ndopify-web-core` | library | What the three web apps share: tenant resolution and formatting, token cookie, REST interceptors |
| `ndopify-server` | app, 8080 | The REST API |
| `ndopify-partner-central` | app, 8081 | The agents' app, plus the public mandate wizards |
| `ndopify-web` | app, 8082 | The public site: listings, match proposals, visits, mandate confirmation |
| `ndopify-esignature` | app, 8083 | Reading, signing and verifying contracts and offers |
| `ndopify-cli` | command line | The operator's investigation tool, read-only on a tenant's records |
| `ndopify-sandbox` | local app, 8090 | A mock of the server for demos; never deployed |

Build-time dependencies (an arrow reads "depends on"):

```mermaid
flowchart LR
    server[ndopify-server] --> dto[ndopify-dto]
    server --> mail[ndopify-mail]
    sandbox[ndopify-sandbox] --> dto
    sandbox --> mail
    cli[ndopify-cli] --> dto
    core[ndopify-web-core] --> dto
    npc[ndopify-partner-central] --> core
    npc --> dto
    web[ndopify-web] --> core
    web --> dto
    esign[ndopify-esignature] --> core
    esign --> dto
```

No client depends on the server at build time: they share only DTOs and meet over HTTP. The apps deploy separately, in
no set order, so the DTOs must stay wire-compatible.

## Inside ndopify-server

The code is split by business domain, `com.wutsi.ndopify.<domain>.server`, then by layer:

```
endpoint  →  service  →  dao  →  domain     HTTP → rules, locks, transactions → repositories → entities
              mapper                        entity ↔ DTO
              event, job                    after-commit reactions, scheduled work
              mail, bot, telegram           what is sent by e-mail or Telegram, chat commands
```

### Domains

| Domain | Owns |
|---|---|
| `refdata` | Tenants, locations, applications, roles; global, not per tenant |
| `security` | Global users, their membership of each tenant, sign-in (password, e-mailed code, and the TEST-only QA persona sign-in), tokens, operator API keys |
| `party` | People and their identity documents, KYC cases, payment methods |
| `agent` | The agents, their registration and Telegram link |
| `customer` | The people behind the mandates |
| `contract` | Contracts generated from templates, their signatures and signed PDF |
| `mandate` | Search and listing mandates, their documents, their dispatch to agents (`MandateDispatcher`) |
| `listing` | The property of a listing mandate: photos, checks, generated texts, publication |
| `match` | Listings scored against search mandates, proposed to customers, co-brokerage |
| `visit` | Visits of matched listings: request, schedule, check-in, feedback |
| `offer` | Offers on listings, signed by the buyer, answered by the owner |
| `onboarding` | The Telegram conversations that add a mandate and its listing |
| `stats` | Read-only figures |
| `error` | The shared exceptions and `ControllerErrorHandler` |

Dependencies follow the life of a mandate, from the foundations down to its outcome:

```
refdata, security, party  ←  agent  ←  customer, contract  ←  mandate  ←  listing  ←  match  ←  visit, offer
```

`onboarding` and `stats` sit on top and nothing depends on them. `error` is the exception: every domain uses it, and its
`ControllerErrorHandler` knows their entities, to turn a version conflict into the right error code.

Two mechanisms let an upstream domain work with a downstream one without importing it:

- **Ports**: the upstream domain declares an interface, the downstream one implements it. `contract` asks for a
  mandate's status through `MandateStatusProvider`; `mandate` publishes a listing through `MandateListingPublication`.
- **Events**: the downstream domain listens. `mandate` reacts to `ContractSignedEvent`, `match` to
  `MandateApprovedEvent` and `ListingPublishedEvent`, `listing` and `visit` to `MandateClosedEvent`.

### Platform

`platform` holds the infrastructure, with no business logic; `config` wires it. External services sit behind an
interface or a client there: `storage` (S3 or local files), `image` (ImageKit), `ai` (two Spring AI chat clients, vision
and text), `telegram`, `momo` (MTN; Orange numbers are recognised, with no API call), `mail` (address checks, image
sizes). The LLM reads identity and mandate documents, checks listing photos and writes listing texts.

## Inside the web apps

The three apps have the same shape: Spring Boot and Thymeleaf, rendered on the server, no database.

```
ui/<page>  →  service (where needed)  →  client/ndopify/Nd*Client  →  REST  →  ndopify-server
```

The interceptors of `ndopify-web-core` add the tenant and the user's token to each call. A page that needs several
answers calls the server in parallel (`Parallel`). Every page works without JavaScript; scripts only enhance.

## Key flows

### Tenant resolution

```mermaid
sequenceDiagram
    participant B as Browser
    participant W as Web app
    participant S as ndopify-server
    participant D as MySQL
    B->>W: GET https://tenant-url/page
    W->>W: TenantContext: URL → tenant
    W->>S: REST, X-Tenant-ID + token if signed in
    S->>S: TenantContextFilter: tenant from the token
    S->>D: Query, filtered by @TenantId
```

The token's tenant wins: the header only counts on a public endpoint called without a token. Hibernate adds the tenant
filter to every query on a `@TenantId` entity, and with no tenant set it matches nothing, so forgetting it exposes no
data. Jobs and event listeners have no request, so they set the tenant themselves.

### Sign-in and token trust

The server checks the credential, then issues a JWT it alone can verify. The web app keeps it in a cookie and reads its
claims **without checking the signature**, only to choose what to ask; the server verifies the token on every call. Each
token is issued for one application. The CLI exchanges an operator API key for a token the same way.

### From mandate to closing

1. The customer enters a mandate in a wizard and confirms their e-mail; `MandateDispatcher` offers it to an agent, and to
   the next one if it goes unanswered.
2. The agent follows it up; the customer signs the contract in the e-signature portal, which approves the mandate.
3. A listing mandate's property is checked on site, verified asynchronously, then published.
4. An approved search mandate or a newly published listing triggers matching; the customer accepts or rejects proposals.
5. Visits follow, then an offer signed by the buyer and answered by the owner. An accepted offer puts both mandates under
   offer until the closing or a fall-through.

A listing mandate added from Telegram (`onboarding`) skips the wizard and the signature.

### Signing

The signer is shown a document and sends back its hash with the signature, so what is signed is exactly what was read.
Only the party itself can sign: there is no admin path. The final PDF carries a QR code per signature that opens a public
verification page.

### Notifications

```mermaid
sequenceDiagram
    participant S as Service
    participant L as Listener (@Async)
    participant N as Mailet or notifier
    participant J as Job
    S->>S: Commit the transaction
    S-->>L: Event: ids + tenantId
    L->>L: Set the tenant
    L->>N: E-mail, or Telegram when linked
    J->>S: Later: pick up what was missed
```

Listeners run after the commit, so nothing is sent for a rolled-back change. A failed send never fails the request.
Since events live in memory, a restart can lose one: scheduled jobs usually catch up. A few listeners are synchronous on
purpose, when both changes must commit together (a signed contract approving its mandate).

## Deployment

Each app is an executable jar on its own Heroku app. A merge to `main` deploys to **TEST** only the apps whose sources,
or whose libraries' sources, changed, reusing the jar the pull request tested. The server has a `prod` profile, but no
workflow deploys it. `ndopify-cli` ships as a GitHub release; `ndopify-sandbox` never leaves the developer's machine.

Flyway migrates the database when the server starts, so a migration must work with the data already there.

## Invariants

What the code will not tell you, because it is an absence. The rules themselves are in the `AGENTS.md` files.

- No client reads the database or holds the JWT secret.
- No web app depends on another one, nor on the server's code.
- No query filters on the tenant by hand.
- Nobody signs, or answers an offer or a match, for someone else.
- No upstream domain imports a downstream one (`error` aside).
- No lock is held during a call to storage or to the LLM.
- No customer learns the other agent's identity in a co-brokerage, and that agent never learns the customer's.
