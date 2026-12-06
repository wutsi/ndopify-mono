# ndopify-server

> **Scope:** conventions and cross-cutting rules only — max 300 lines. A feature's behaviour is documented in its KDoc, its tests and its plan, never here (DOC-3).

Guidance for `modules/ndopify-server` (the REST API, port 8080, Swagger UI at `/api.html`). Build, test and
environment setup, and the rules shared by all modules, are in the root `CLAUDE.md`.

## Code Organization

Under `src/main/kotlin/com/wutsi/ndopify/`:

- `<domain>/server/` — one package per business domain (see *Domains*). A domain's DTOs live in `ndopify-dto` under
  `com.wutsi.ndopify.<domain>.dto`, never here.
- `platform/` — shared infrastructure with no business logic (see *platform*).
- `config/` — Spring configuration (security, tenancy, OpenAPI, `Clock`, test-database reset); `config/platform/`
  wires the `platform` beans.
- `util/jpa/` — JPA converters and naming strategy (see *Custom JPA Utilities*).

Under `src/main/resources/`: config, Flyway (`db/migration/`), MJML (`mail/<domain>/`), contract templates
(`mandate/`), signed-PDF assets (`contract/`), refdata seeds (`refdata/`), `messages.properties`.

Each domain follows the same layering:

```
<domain>/server/
    endpoint/   - @RestController classes (*Endpoints.kt)
    service/    - business logic (*Service.kt)
    dao/        - Spring Data JPA repositories (*Repository.kt)
    domain/     - JPA entities (*Entity.kt)
    mapper/     - Entity ↔ DTO mapping (*Mapper.kt)
    io/         - import/export (refdata only)
    event/      - application events + their listeners
    mail/       - the domain's e-mails (*Mailet.kt) — never in service/
    bot/        - Telegram messages (*Botlet.kt) and button callbacks (*CallbackHandler.kt)
    job/        - scheduled jobs (*Jobs.kt)
```

Conventions in every domain:

- An endpoint only maps HTTP to the service and mapper, and runs the domain's read access check (`*AccessService`);
  business rules and locks are in the service.
- Errors are `WutsiException` subclasses (`NotFoundException`, `ConflictException`...) carrying an `ErrorCode` from
  `ndopify-dto` (`<ENTITY>_NOT_FOUND`, `<ENTITY>_VERSION_CONFLICT`, `<ENTITY>_NOT_<STATUS>`...);
  `ControllerErrorHandler` turns them into an `ErrorResponse`. A new code goes in `ErrorCode.kt`. The service
  method's KDoc lists its error codes in the order they're checked — that KDoc, not this file, is the reference.
- Errors usually run 401 → 404 → 403 → 409: an unknown id is a 404 before the access check, so a 403 never confirms
  that something exists in another tenant (request-shape 400s may come first; the KDoc gives the exact order).
- A search takes a `Search<Entity>Request` bound with `@ModelAttribute`, kebab-case query parameters
  (`@param:BindParam("agent-id")`), repeated list parameters (`status=A&status=B`), `limit` capped through
  `OffsetLimitPageRequest.limit`. It returns `<Entity>Summary`s; get returns the full `<Entity>`.
- Writes are `POST` (`POST /v1/<entities>/{id}` updates, `POST /v1/<entities>/{id}/<action>` for a transition);
  `DELETE` only to remove a child.
- A non-admin's search is forced to the caller's own scope (its party, agent or mandates) whatever filter it passes;
  naming another's id is a 403, never a silent widening.
- **Mailets**: build the `Email` and hand it to `platform/mail`'s `MailService`; template under
  `resources/mail/<domain>/`; type-specific wording goes in the template (ex: `<name>_listing.mjml`), not the mailet.
  E-mail listing images always go through `MailImages`, never the original URL.
- **Botlets**: the Telegram counterpart of a mailet — a `@Service` that builds one French message for
  `platform/telegram`'s `TelegramClient` (no template, no shared interface). A `*Notifier` picks the channel: Telegram
  when the agent's chat is linked (`AgentTelegramService.chatId`), e-mail otherwise **and** as the fallback of a
  failed send. Amounts in Telegram are compact and without currency; a phone number is never in the text, only a
  `wa.me` button (`PhoneNumberUtils.toWhatsappUrl`); a button whose URL is missing (no `partnerCentralUrl`) is
  omitted.
- **Jobs**: loop over the active tenants, setting `TenantContext` for each; each item in its own transaction, so one
  failure or `@Version` conflict skips that item, never the run. Crons and batch sizes are `ndopify.<domain>.*`.
- **Formatting**: dates and amounts in e-mails, Telegram messages and generated contracts go through
  `TenantFormatter` (`refdata/server/service/`), never a hard-coded pattern or currency.
- **Domain dependencies point one way**: `party` never depends on `agent`, `mandate` never on `listing`, `mandate` /
  `listing` never on `match`. When an upstream domain needs a downstream fact, it declares an interface the downstream
  domain implements (ex: `OriginListingResolver`, `MandateListingPublication`). Never add the reverse import.

## Domains

One line each; the behaviour is in the services' KDoc and the plans under `docs/superpowers/plans/` and
`docs/prd/*/plans/`.

- **refdata** — `Tenant`, `Location` (GeoNames import), `Application`, `Role`. Global, not tenant-scoped.
- **security** — `User` (global, e-mail unique), `Membership` (a user's party and roles in a tenant),
  `UserApplication`, `AuthFactor` (global), JWT issuance (`AccessTokenService`), `Authenticator` strategies (password,
  Google One Tap, OTP), lockout and OTP rate limit.
- **party** — `Party`, `Identification`, `KycCase` / `KycVerification`, `PaymentMethod`; KYC by pluggable
  `KycVerifier`s and vision-LLM extractors.
- **agent** — `AgentEntity` (the brokers), registration, the Telegram link (`AgentTelegramEntity`, global row).
- **customer** — `CustomerEntity`, the people behind the mandates, linked to a `Party`.
- **email** — the deliverability policy of the public forms (`EmailVerificationService`) on the global hashed
  `T_EMAIL_ADDRESS` cache. Not tenant-scoped.
- **mandate** — SEARCH / LISTING mandates (`MandateEntity`), their offers to agents (`AssignmentEntity`, dispatch by
  `MandateDispatcher`), private documents (`MandateDocumentEntity` + pages, LLM extraction), the ownership verdict,
  co-brokerage share, contract generation. The only close is the accepted offer's: both mandates end together at its price, recorded by `dealOfferId` (`T_MANDATE.deal_offer_id`); the legacy `dealMatchId` / `dealOutside` are read for old rows only.
- **contract** — `ContractEntity` + `ContractPartyEntity` (UUID ids), signature, signed PDF.
- **listing** — `ListingEntity` (one per LISTING mandate), photos and checklist, verification and publication jobs. The public listing read carries `underOffer`, derived from the listing's mandate (`UNDER_OFFER`; a SOLD/RENTED listing is never under offer #517).
- **match** — `MatchEntity`, one row per (search mandate, listing): scoring (`Matcher`), proposal to the customer,
  auto-proposal, reminders, co-brokerage.
- **offer** — `OfferEntity`, an offer on an ACCEPTED match: buyer signs, the listing's agent relays, the owner answers;
  an acceptance puts both mandates *Sous offre*, and `OfferCloseService` (`POST /v1/offers/{id}/close`) closes the deal at the offer's price; the offer stays `OWNER_APPROVED`, its `closedAt` + `DEAL_CLOSED` reason are the closed record.
- **visit** — `VisitEntity`, a customer's visit of a matched listing, check-in code, no-show, feedback.
- **error** — `WutsiException` subclasses and `ControllerErrorHandler`.

## Cross-cutting rules

These are the invariants a reader of a single class would miss. Breaking one is a security, tenancy or integrity bug.

### Signing and answering is the party's own act

- A contract is signed only by its party, from the e-signature portal: the JWT's application is `e-signature` and its
  party is the contract party's. An offer is answered only by the mandate's customer, the same way
  (`OfferAccessService`). A match is accepted / rejected only by the mandate's customer
  (`MandateAccessService.ensureIsCustomer`). **No admin bypass, nobody acts on another's behalf** — never add one.
- Signature evidence (`signatureHash`, salt, IP, user agent) is stored only, never in a DTO nor a log. Each signature
  has a random salt (`ContractHasher.newSalt`) because its hash is printed on a public PDF / QR code.
- What is signed is pinned by `contentHash`: a sign request must carry the hash of what the signer was shown, else
  409 `*_CONTENT_MISMATCH`. Changing the input order of `ContractHasher` / `OfferHasher` breaks every stored hash.
- Memberships are created only by registration (`AgentService.create`), a signature request / offer send
  (`ContractSignerService`, `e-signature` access) and a match proposal (`MatchLinkTokenService`, `public-portal`
  access) — never on sign-in nor by `CustomerService`.

### Privacy in outputs

- Never log, put in an error message, or send by e-mail/Telegram: extracted document values, nationality, signature
  evidence, tokens, the Telegram link token, OTP codes, a visit's check-in code or exact address. Logs carry ids,
  statuses, counts.
- Private files (KYC images, mandate documents) are never handed out by URL: KYC through presigned GETs, mandate
  document pages through the watermarked preview endpoint. Uploaded types are sniffed from the bytes, never the
  client's `Content-Type` (`DirectUploadService`, `ndopify.image.max-pixels` checked from the header before decoding).
- Anti-sautage (co-brokerage): a customer never learns the counterpart agent's identity, and a counterpart (listing)
  agent never learns the search agent's customer. Co-brokerage DTOs (`CoBrokerageVisitSummary`...) carry no customer.
- `signedContentUrl` is on `Contract` only, never `ContractSummary`; the raw `DocumentData` never leaves the server.

### Listings have no REJECTED status

A listing that fails verification goes back to `DRAFT` with `errorCodes`; that *is* the sent-back state. Don't add a
rejected status.

### Asynchronous e-mails and notifications

- The service publishes an event from its transaction, carrying ids plus the `tenantId` — never entities.
- Its listener is `@Async @TransactionalEventListener(AFTER_COMMIT)`, so nothing is sent for a rolled-back
  transaction. An event published outside a transaction needs `fallbackExecution = true`.
- The executor thread has no request: the listener sets `TenantContext` and a `DefaultKVLogger` in
  `KVLoggerThreadLocal`, calls `logger.log()` in `finally`, and removes both (threads are reused). The service method
  it calls is entered **after** `TenantContext` is set, since Hibernate resolves the tenant when the session opens.
- The work runs in a `@Transactional` service method — except a fan-out (one per mandate, concurrently), which reads
  and delegates without a transaction: holding a pooled connection while the mailet opens its own `REQUIRES_NEW` one
  starves the pool.
- Failures are logged, never rethrown. A job usually backs up a lost run (ex: `ContractJobs.generateSignedContent`,
  `MatchJobs.autoPropose`, `VisitJobs.cancelEndedMandates`).
- Synchronous `@EventListener`s that must commit or roll back with the trigger (ex: mandate approval on the last
  signature, listing closed with its mandate) are deliberate: don't make them async.

### E-mail conversations and voice

- A mandate's customer e-mails come from its agent, in the agent's voice, with no Reply-To (the customer replies on
  WhatsApp). They share the mandate's conversation (`MandateConversationService`); an agent's e-mails about a mandate
  share one conversation per (agent, mandate) (`AgentConversationService`).
- A conversation is opened by the mailet that actually sends, never by a notifier or botlet, and its subject is never
  rebuilt. Account e-mails (welcome, KYC, OTP, Telegram link) and digests stay standalone.

### Locking

- **Lock order**: a write that locks both a mandate and its contract locks the **contract first** (the order of a
  signature). The reverse deadlocks with a last signature. `ControllerErrorHandler` turns a
  `PessimisticLockingFailureException` into 409 `HTTP_VERSION_CONFLICT`.
- Take the lock **before** loading the entity in the transaction (read ids through projections first): Hibernate
  doesn't refresh an entity it already holds when `findByIdForUpdate` locks it, so checks would run on stale values.
- Every transition re-checks status (and deadline) under its lock, so concurrent requests end in one outcome.
- Never hold a lock during storage or LLM I/O: split the work in transactions (lock, then I/O outside, then lock and
  re-check the version), as `request-approval` and the KYC/document uploads do.
- Gapless per-tenant sequences (`ContractNumberGenerator`, `OfferNumberGenerator`) increment **last** in the create
  transaction, so the row lock is held as briefly as possible.
- **Optimistic locking**: the mutable aggregates (`MandateEntity`, `AgentEntity`, `ContractEntity`, `ListingEntity`,
  `MatchEntity`, `VisitEntity`, `OfferEntity`...) are `@Version`-ed. Hibernate checks it on flush, so it only catches
  concurrent transactions; across requests the update DTO carries `version` and the service compares it before
  saving. `ControllerErrorHandler` maps the `ObjectOptimisticLockingFailureException` to the entity's
  `*_VERSION_CONFLICT`. With `@Version`, Spring Data treats a null version as new: update with `copy()` of a loaded
  entity, never by building one with an existing id. Any write bumps the version, the server's own included.
- A bulk update (ex: `MatchRepository.markNotified`) skips `@Version` on purpose; don't use one where a concurrent
  user change must win.

### Ops endpoints

`@OpsEndpoint` (`platform/endpoint`) marks an operational method (manual dispatch, re-runs, overrides).
`OpsEndpointHandlerMapping` doesn't map it unless `ndopify.endpoints.ops` is `true` (`false` in prod and when
missing: the route is a 404). It's admin-only (`admin-console` token with the `admin` role,
`CallerService.isAdmin`). Mark with it any endpoint that mustn't be open in prod. `GET /v1/locations/import` is
**not** an ops endpoint: first-time setup of every environment needs it.

## platform

- `platform/momo` — mobile-money gateways (`MoMoGateway`, picked by `MoMoGatewayProvider` from `MoMoGatewayType`).
- `platform/storage` — `StorageService` (`local` / `s3`, `ndopify.storage.default-type`); `upload/DirectUploadService`
  presigns and verifies browser uploads (S3 only: `{url: null}` on local, the multipart endpoint is the fallback). The
  local file servlet and its public route exist only on `local`.
- `platform/image` — ImageKit resizing (`ImageService`), the watermarked preview (`ImagePreviewService`), the vision
  copy for the LLM (`ImageResizer`), `ImagePixelLimit`, `PdfRasterizer`. Memory-bounded on purpose (header-read
  dimensions, subsampled decode, capped concurrency): the dyno has `-Xmx300m`.
- `platform/mail` — `MailService`, MJML pipeline, `MailImages`; `mail/verification` is the provider-neutral
  `EmailVerifier` port (`none` by default, `ses` in TEST/PROD via `ndopify.mail.verification.provider`).
- `platform/logger` — `KVLogger`, `KVLoggerFilter`; `platform/tenant` — tenant resolution (see *Multi-Tenancy*).
- `platform/ai` — `ChatClients.VISION` / `ChatClients.TEXT`; `platform/qrcode` — `QrCodes` (signed PDF, offers).
- `platform/util` — `PhoneNumberUtils`, `MimeUtils`, `UrlUtils`, `KycUtils`, `http/Http`, `ClientIp`. There is no
  per-IP limit worth trusting: behind Heroku's router the client address is a client-supplied `X-Forwarded-For`.
- `platform/telegram` — `TelegramClient`, `TelegramUpdateHandler` (routes callbacks and commands), two transports:
  `TelegramPollingTransport` locally (long polling, clears the webhook first) and `TelegramWebhookTransport` in
  TEST/PROD (registers `${SERVER_URL}/telegram/webhook`); `ndopify.telegram.transport` picks one, never both. The
  webhook is public (`PublicEndpoints.GLOBAL`), protected only by the `X-Telegram-Bot-Api-Secret-Token` header. An
  update has no JWT nor tenant: the chat's global link row (`T_AGENT_TELEGRAM`) names the tenant and agent, and
  `TenantSessionScope.reopen()` replaces the session opened before the tenant was known. The token is never logged.

## Multi-Tenancy

Tenancy is enforced by **Hibernate's multi-tenancy**, never hand-written predicates:

- `TenantContext` (`platform/tenant`) is a `ThreadLocal<Long?>`; `TenantIdentifierResolver` resolves from it and fails
  closed to `NO_TENANT = -1L` when unset.
- `TenantContextFilter` sets it per request from the decoded JWT's tenant claim. An `X-Tenant-ID` header naming
  another tenant is a 403. Only without a token, and only on a `PublicEndpoints.TENANT` endpoint, does the tenant come
  from the header; anywhere else it's a 401, so the header never opens a tenant's data. A token that doesn't decode is
  a 401 even on a public endpoint — never a fallback to the header.
- An entity with `org.hibernate.annotations.@TenantId` is filtered on every query. Leave the field `null` on
  construction: Hibernate fills it on insert, and a non-null value you set is treated as caller-assigned and throws
  if it doesn't match. New tenant-scoped data gets `@TenantId` — never a manual predicate.
- Child entities only reached through an already-filtered parent may omit `@TenantId` (`KycVerificationEntity`,
  `UserApplicationEntity`); never load such a child by its own id.
- Global (no `tenantId`): the refdata entities, `UserEntity`, `AuthFactorEntity`, `AgentTelegramEntity`, the e-mail
  verification cache. A user is looked up by e-mail before its membership of the tenant is checked.
- `T_USER.tenant_id`, `T_USER.party_id`, `T_USER_APPLICATION.user_id` are legacy, unmapped, still to be dropped.

**Authentication**: `SecurityConfiguration` denies by default — every endpoint needs a token except
`PublicRoutes.open` (the one list shared with `TenantContextFilter`): `PublicEndpoints.GLOBAL` (refdata, Swagger,
actuator, `/error`, the Telegram webhook) and `PublicEndpoints.TENANT` (called before the caller has a token: OTP,
auth, agent registration, mandate creation, public listing reads, signature verification). A new endpoint called
before sign-in must be added to `PublicEndpoints.TENANT`. Authentication only: who may do what is each domain's
`*AccessService`. A sign-in error never says whether the e-mail exists: unknown e-mail, non-member and wrong secret
all answer 409 `AUTH_INVALID_CREDENTIALS`; `AUTH_ACCESS_DENIED` comes only after a valid credential.

**Token signing**: `AccessTokenService` signs and verifies the JWTs with HS256 (`ndopify.security.jwt.secret`, ≥ 32
bytes, else the server doesn't start): a dummy in `application.yml` / `application-qa.yml`, the `JWT_SECRET` env var
(no default) in `application-test.yml` / `application-prod.yml`. A token not signed with it (`alg: none` included) is
a 401. Only ndopify-server has the secret; the web apps read claims without checking the signature and rely on this
server checking it on each call. Changing `JWT_SECRET` signs everyone out. TTLs are per application
(`ndopify.security.access-token.ttl.<ApplicationCode>`); `AuthenticationService.refresh` re-issues up to
`max-lifetime` (90d) from the session start, and a `nonRenewable` token (customer links) is never refreshed.

## Testing Patterns

Tests mirror the main package (`<domain>/server/<layer>/<Class>Test.kt`):

- **Endpoint tests** (`<domain>/server/endpoint/`): one class per endpoint operation (`GetListingEndpointTest`...),
  calling the real server through `rest` (`TestRestTemplate`) against MySQL, with
  `@Sql(value = ["/db/test/clean.sql", "/db/test/<domain>/<Name>Endpoint.sql"])`. Cover the happy path, then each
  error code (status + `ErrorResponse.error.code`), then reload the entity through the repository to check what was
  saved. They also cover the wiring (events, listeners, access). E-mails arrive on the GreenMail `smtp` server
  (`smtp.waitForIncomingEmail`); `BaseEndpointIntegrationTest.tearDown` waits for the async tasks, so a test's mail
  can't reach the next one.
- **Unit tests** (services, dispatcher, mailets, botlets, listeners, jobs, renderers, `platform`): plain classes with
  mocked collaborators (`mockito-kotlin`), no Spring context. Pure algorithms (`MandateDispatcher`, `Matcher`,
  `DispatchHours`, `ContractHasher`, the contract templates) are tested case by case — keep `MandateDispatcherTest`
  and `MatcherTest` covering every case when changing them.

All `@SpringBootTest` tests run with the `qa` profile (`src/test/resources/application-qa.yml`). Mock Spring beans
with `@MockitoBean`, not the removed `@MockBean`.

Base classes (`src/test/kotlin/com/wutsi/ndopify/`):

- `BaseEndpointIntegrationTest` (`RANDOM_PORT`, `X-Device-ID`) → `TenantAwareEndpointIntegrationTest` (adds
  `X-Tenant-ID: 1`, `ignoreTenantIdHeader` to omit; without a token only public endpoints answer).
- `AuthorizationAwareEndpointIntegrationTest` — adds a JWT (user `11`, tenant `1`, `admin-console` by default):
  `anonymousUser`, `userId`, `roles`, `overrideTenantId` to vary it. The header is `set`, not added, because every
  test instance registers an interceptor on the shared `TestRestTemplate` and earlier instances' still run.

Fixture gotchas:

- SQL fixtures live under `src/test/resources/db/test/<domain>/`, named after the test (`FooEndpointTest.kt` →
  `FooEndpoint.sql`), writing enum **names**. `clean.sql` empties the tables first: a new table goes there too,
  children before parents.
- The `qa` dispatch has no night and no cron, so fixtures date mandates `NOW()` and deadlines in 2099 / 2020. A
  fixture that must be minutes from now uses `UTC_TIMESTAMP()`: the datasource reads dates as UTC, so `NOW()` is off
  by the MySQL server's offset.
- Mocking the `Clock` bean (only `clock.millis()` is used) also changes the test JWT's expiry, which is still checked
  against real time.

## Database Migrations

Flyway, two classpath locations composed in `application.yml` (`db.migration.common` + `db.migration.local`):

- `src/main/resources/db/migration/common/` — schema, `V{version}__{description}.sql`.
- `db/migration/local/` (default profile) and `db/migration/test/` (`application-test.yml`) — environment seed data.
- The test environment's database is deployed: **never modify an existing migration** (the checksum would fail),
  always add a new one after the highest. Prefer expand-only changes (add, backfill, read with a fallback); drop the
  old column in its own later story.

## Custom JPA Utilities (`util/jpa`)

- `CustomPhysicalNamingStrategy` (naming); `StringListConverter` / `LongListConverter` (a list in one column).
- `EnumConverter` / `EnumConverters` — every entity enum is stored by **name** in a nullable `VARCHAR(30)`, never by
  ordinal, through an `@Converter(autoApply = true)` subclass in `EnumConverters.kt` (a new enum needs one there). A
  NULL or unknown name reads as the converter's default (`UNKNOWN`, or `null` for an optional enum). Inserting or
  reordering values is safe; renaming one needs a migration. Native SQL binds `.name`.
- `EnumListConverter` / `EnumListConverters` — a `List` of enums as comma-separated names, one line per enum.
- `JsonHelper` (a `@JdbcTypeCode(SqlTypes.JSON)` column stays a `String`); `OffsetLimitPageRequest` (searches).
