# ndopify-server

> **Scope:** conventions and rules only — a line stays only if it is a rule an agent could break and no test or KDoc
> enforces (`DOC-3`). Budget: 16,000 B (`DOC-7`).

Guidance for `modules/ndopify-server` (the REST API, port 8080, Swagger UI at `/api.html`). Build, test, environment
and shared rules: the root `AGENTS.md`.

## Code Organization

Under `src/main/kotlin/com/wutsi/ndopify/`: `<domain>/server/` — one package per business domain, its DTOs in
`ndopify-dto` under `com.wutsi.ndopify.<domain>.dto`, never here; `platform/` — shared infrastructure with no business
logic (see *Platform rules*); `config/` — Spring configuration (security, tenancy, OpenAPI, `Clock`), with
`config/platform/` wiring the `platform` beans; `util/jpa/` — JPA converters and naming strategy (see *Custom JPA
Utilities*). `src/main/resources/`: Flyway, contract and offer templates, PDF fonts, refdata CSVs,
`messages.properties`.

Each `<domain>/server/` follows the same layering: `endpoint/` (`*Endpoints.kt`), `service/` (`*Service.kt`), `dao/`
(`*Repository.kt`), `domain/` (`*Entity.kt`), `mapper/` (`*Mapper.kt`), `io/` (refdata import/export only), `event/`
(events and listeners), `mail/` (`*Mailet.kt`, never in service/), `bot/` (`*Botlet.kt`, `*CallbackHandler.kt`),
`telegram/` (chat commands), `job/` (`*Jobs.kt`).

Conventions in every domain:

- An endpoint only maps HTTP to the service and mapper and runs the domain's read access check (`*AccessService`);
  business rules and locks are in the service.
- Errors are `WutsiException` subclasses carrying an `ErrorCode` from `ndopify-dto`; `ControllerErrorHandler` turns
  them into an `ErrorResponse`; a new code goes in `ErrorCode.kt`. The service KDoc lists the codes in check order
  (the reference).
- Errors usually run 401 → 404 → 403 → 409: an unknown id is a 404 before the access check, so a 403 never confirms
  existence in another tenant (request-shape 400s first).
- A search takes a `Search<Entity>Request` bound with `@ModelAttribute` and kebab-case query parameters
  (`@param:BindParam`), repeated list parameters, `limit` capped through `OffsetLimitPageRequest.limit`; it returns
  `<Entity>Summary`s, get returns the full `<Entity>`.
- Writes are `POST` (`/v1/<entities>/{id}` updates, `/{id}/<action>` transitions); `DELETE` only removes a child.
- A non-admin's search is forced to its own scope (party, agent or mandates) whatever filter it passes; naming
  another's id is a 403, never a silent widening.
- **Mailets**: build the `Email` and hand it to `ndopify-mail`'s `MailService`; type-specific wording lives in its
  template (there, `resources/mail/<domain>/`), not the mailet; listing images go through `MailImages`, never the
  original URL.
- **Botlets**: the Telegram counterpart of a mailet — a `@Service` building one French message for
  `platform/telegram`'s `TelegramClient` (no template, no shared interface). A `*Notifier` picks the channel: Telegram
  when the agent's chat is linked, e-mail otherwise **and** as the fallback of a failed send. Amounts are compact, no
  currency; a phone number is never in the text, only a `wa.me` button; a missing `partnerCentralUrl` omits it.
- **Jobs**: loop over the active tenants, setting `TenantContext` each; each item in its own transaction, so one
  failure or `@Version` conflict skips that item, never the run; crons and batch sizes are `ndopify.<domain>.*`.
- **Formatting**: the root's *Formatting* rule covers Telegram messages too.
- **Domain dependencies point one way**: `party` never depends on `agent`, `mandate` never on `listing`, `mandate` /
  `listing` never on `match`, `visit` or `offer`, and `contract` never on `mandate`. An upstream domain needing a
  downstream fact declares a port the downstream implements; never the reverse import.

## Cross-cutting rules

### Signing and answering is the party's own act

- A contract is signed only as the root's *Contract signing* says; likewise an offer is answered and a match accepted or
  rejected only by the mandate's customer — no admin bypass, nobody acts on another's behalf; never add one.
- Signature evidence (`signatureHash`, salt, IP, user agent) is stored only, never in a DTO nor a log; each signature
  has a random salt because its hash is on a public PDF / QR code.
- What is signed is pinned by `contentHash`: a sign request must carry the hash of what the signer was shown, else 409
  `*_CONTENT_MISMATCH`; changing the input order of the hasher breaks every stored hash.
- Memberships are created only by registration, a signature request / offer send and a match proposal — never on
  sign-in.

### Privacy in outputs

- Never log, put in an error, or send by e-mail/Telegram: extracted document values, nationality, signature evidence,
  tokens, the Telegram link token, OTP codes, a visit's check-in code or exact address. Logs carry ids, statuses,
  counts.
- Private files (KYC images, mandate documents) are never handed out by URL: KYC through presigned GETs, mandate
  document pages through the watermarked preview. Uploaded types are sniffed from the bytes, never the client's
  `Content-Type`; `ndopify.image.max-pixels` is checked from the header before decoding.
- Anti-sautage (co-brokerage): a customer never learns the counterpart agent's identity, and a counterpart (listing)
  agent never learns the search agent's customer; co-brokerage DTOs carry no customer.
- `signedContentUrl` is on `Contract` only, never `ContractSummary`; the raw `DocumentData` never leaves the server.

### Listings have no REJECTED status

A listing that fails verification goes back to `DRAFT` with `errorCodes`; that *is* the sent-back state. Don't add a
rejected status.

### Asynchronous e-mails and notifications

- The service publishes an event from its transaction, carrying ids plus the `tenantId` — never entities.
- Its listener is `@Async @TransactionalEventListener(AFTER_COMMIT)`, so nothing is sent for a rolled-back
  transaction; an event published outside one needs `fallbackExecution = true`.
- The executor thread has no request: the listener sets `TenantContext` and a `DefaultKVLogger` in
  `KVLoggerThreadLocal`, calls `logger.log()` in `finally`, and removes both; the service method is entered **after**
  `TenantContext` is set.
- The work runs in a `@Transactional` service method — except a fan-out (one per mandate, concurrently), which reads
  and delegates without a transaction, never holding a pooled connection while the mailet opens its own `REQUIRES_NEW`
  one.
- Failures are logged, never rethrown; a job usually backs up a lost run.
- Synchronous `@EventListener`s that must commit or roll back with the trigger are deliberate: don't make them async.

### E-mail subjects and voice

- A mandate's customer e-mails come from its agent, in the agent's voice, with no Reply-To.
- Every e-mail is standalone: no threading headers (`In-Reply-To`, `References`, `Thread-Topic`) and no stored
  conversation subject or pinned `Message-ID`. Each mailet builds its own event-specific French subject; a mandate
  e-mail ends with ` · mandat <id>` (a digest ` · mandats <ids>`), and a recurring event adds its visit date, listing
  title or offer number so two sends of one mandate never share a subject.
- Account e-mails, contracts and the already-numbered standalone e-mails keep their own subjects.

### Locking

- **Lock order**: a write locking both a mandate and its contract locks the **contract first**; the reverse
  deadlocks. `ControllerErrorHandler` turns a `PessimisticLockingFailureException` into 409 `HTTP_VERSION_CONFLICT`.
- Take the lock **before** loading the entity (read ids through projections first): Hibernate doesn't refresh an entity
  it already holds when `findByIdForUpdate` locks it.
- Every transition re-checks status (and deadline) under its lock.
- Never hold a lock during storage or LLM I/O: split into transactions (lock, I/O outside, lock and re-check the
  version).
- Gapless per-tenant sequences increment **last** in the create transaction.
- **Optimistic locking**: the mutable aggregates are `@Version`-ed. Hibernate checks it on flush, so it only catches
  concurrent transactions; across requests the update DTO carries `version` and the service compares it before
  saving. `ControllerErrorHandler` maps `ObjectOptimisticLockingFailureException` to `*_VERSION_CONFLICT`
  (`ASSIGNMENT_NOT_PENDING` for an assignment, `MATCH_NOT_ACTIVE` for a match). With
  `@Version`, Spring Data treats a null version as new: update with `copy()` of a loaded entity, never by building one
  with an existing id. Any write bumps the version.
- A bulk update skips `@Version` on purpose; don't use one where a concurrent user change must win.

### Ops endpoints

`@OpsEndpoint` (`platform/endpoint`) marks an operational method; `OpsEndpointHandlerMapping` doesn't map it unless
`ndopify.endpoints.ops` is `true` (`false` in prod and when missing: the route is a 404). It's admin-only
(`admin-console` token with the `admin` role). Mark any endpoint that mustn't be open in prod;
`GET /v1/locations/import` is **not** one — first-time setup needs it.

## Platform rules

- A direct upload presigns and verifies the browser's upload (`platform/storage`, S3 only: `{url: null}` on local,
  where the multipart endpoint is the fallback); the local file servlet and its public route exist **only** on
  `local`.
- Image work is memory-bounded on purpose (header-read dimensions, subsampled decode, capped concurrency): the dyno
  runs `-Xmx300m`.
- There is no per-IP limit worth trusting: behind Heroku's router the client address is a client-supplied
  `X-Forwarded-For`.
- Telegram runs **one** transport, picked by `ndopify.telegram.transport`: long polling locally (it clears the webhook
  first) or the webhook in TEST/PROD, which registers `${SERVER_URL}/telegram/webhook`. The webhook is public and
  protected only by the `X-Telegram-Bot-Api-Secret-Token` header. An update carries no JWT and no tenant: the chat's
  global `T_AGENT_TELEGRAM` row names the tenant and agent, and `TenantSessionScope.reopen()` replaces the session
  opened before the tenant was known.

## Multi-Tenancy

Tenancy is **Hibernate's multi-tenancy**, never hand-written predicates:

- `TenantContext` is a `ThreadLocal<Long?>`; `TenantIdentifierResolver` resolves from it and fails closed to
  `NO_TENANT = -1L` when unset.
- `TenantContextFilter` sets it per request from the JWT's tenant claim. An `X-Tenant-ID` header naming another tenant
  is a 403. Only without a token, and only on a `PublicEndpoints.TENANT` endpoint, does the tenant come from the
  header; anywhere else it's a 401. A token that doesn't decode is a 401 even on a public endpoint — never a fallback
  to the header.
- An entity with `@TenantId` is filtered on every query. Leave the field `null` on construction: Hibernate fills it on
  insert, and a non-null value is treated as caller-assigned and throws if it doesn't match. New tenant-scoped data
  gets `@TenantId` — never a manual predicate.
- Child entities only reached through an already-filtered parent may omit `@TenantId`; never load such a child by its
  own id.
- Global (no `tenantId`): the refdata entities, `UserEntity`, `AuthFactorEntity`, `ConfirmedEmailEntity`,
  `AgentTelegramEntity`, `AgentTelegramAttemptEntity`. A user is looked up by e-mail before its
  membership of the tenant is checked.
- `T_USER_APPLICATION.user_id` is legacy, unmapped, still to be dropped.

**Authentication**: `SecurityConfiguration` denies by default — every endpoint needs a token except `PublicRoutes.open`
(`PublicEndpoints.GLOBAL`: refdata, Swagger, actuator, `/error`, the Telegram webhook; plus the local storage route) and
`PublicEndpoints.TENANT` (the endpoints called before sign-in): a new one must be added there.
Authentication only: who may do what is each domain's `*AccessService`. A sign-in error never says whether the e-mail
exists: unknown e-mail, non-member and wrong secret all answer 409 `AUTH_INVALID_CREDENTIALS`; `AUTH_ACCESS_DENIED`
comes only after a valid credential.

**Token signing**: `AccessTokenService` signs and verifies JWTs with HS256 (`ndopify.security.jwt.secret`, ≥ 32 bytes,
else the server doesn't start): a dummy in `application.yml` / `application-qa.yml`, the `JWT_SECRET` env var (no
default) in `application-test.yml` / `application-prod.yml`. A token not signed with it (`alg: none` included) is a 401.
The web apps' side is the root's *Token trust*. Changing `JWT_SECRET` signs everyone out. TTLs are per application;
refresh re-issues up to `max-lifetime` (90d) from the session start, and a `nonRenewable` token (customer links) is
never refreshed.

## Testing Patterns

Tests mirror the main package (`<domain>/server/<layer>/<Class>Test.kt`):

- **Endpoint tests** (`<domain>/server/endpoint/`): one class per operation, calling the real server through `rest`
  (`TestRestTemplate`) against MySQL, with `@Sql` fixtures (`clean.sql` first). Cover the happy path, each error code
  (status + `ErrorResponse.error.code`), then reload the entity to check what was saved; they also cover the wiring.
  E-mails arrive on the GreenMail `smtp` server; `BaseEndpointIntegrationTest.tearDown` waits for async tasks.
- **Unit tests**: plain classes with mocked collaborators (`mockito-kotlin`), no Spring context. Pure algorithms are
  tested case by case — keep `MandateDispatcherTest` and `MatcherTest` covering every case.

Spring tests use `@ServerIntegrationTest` (`qa` profile), never `@SpringBootTest`. Each new `@MockitoBean` or property
set boots another context: reuse a base class's or `@AlternateConfiguration`.

Base classes:

- `BaseEndpointIntegrationTest` (`RANDOM_PORT`, `X-Device-ID`) → `TenantAwareEndpointIntegrationTest` (adds
  `X-Tenant-ID: 1`, `ignoreTenantIdHeader` to omit; without a token only public endpoints answer).
- `AuthorizationAwareEndpointIntegrationTest` — adds a JWT (user `11`, tenant `1`, `admin-console` default):
  `anonymousUser`, `userId`, `roles`, `overrideTenantId` to vary it; the header is `set`, not added.

Fixture gotchas:

- SQL fixtures live under `src/test/resources/db/test/<domain>/`, named after the test, writing enum **names**.
  `clean.sql` empties the tables first: a new table goes there too, children before parents.
- The `qa` dispatch has no night and no cron, so fixtures date mandates `NOW()` and deadlines in 2099 / 2020; a
  fixture minutes from now uses `UTC_TIMESTAMP()` (the datasource reads dates as UTC).
- Mocking the `Clock` bean also changes the test JWT's expiry, still checked against real time.

## Database Migrations

Flyway, locations per profile YAML:

- `src/main/resources/db/migration/common/` — schema, `V{version}__{description}.sql`.
- `db/migration/local/` (default profile), `db/migration/test/` (`application-test.yml`) and `db/migration/seed/`
  (LOCAL and TEST) — seed data; `application-prod.yml` loads `common/`+`local/` only.
- The test environment's database is deployed: **never modify an existing migration**; always add a new one later.
  Prefer expand-only changes (add, backfill, read with a fallback); drop the old column later.

## Custom JPA Utilities (`util/jpa`)

- `CustomPhysicalNamingStrategy` (naming); `StringListConverter` / `LongListConverter` (a list in one column).
- `EnumConverter` / `EnumConverters` — every entity enum is stored by **name** in a nullable `VARCHAR(30)`, never by
  ordinal, through an `@Converter(autoApply = true)` subclass in `EnumConverters.kt` (a new enum needs one there). A
  NULL or unknown name reads as the converter's default (`UNKNOWN`, or `null` for an optional enum). Inserting or
  reordering values is safe; renaming one needs a migration. Native SQL binds `.name`.
- `EnumListConverter` / `EnumListConverters` — a `List` of enums as comma-separated names, one line per enum.
- `JsonHelper` (a `@JdbcTypeCode(SqlTypes.JSON)` column stays a `String`); `OffsetLimitPageRequest` (searches).
