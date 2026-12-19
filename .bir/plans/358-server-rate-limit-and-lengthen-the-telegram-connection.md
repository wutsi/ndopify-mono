# Rate-limit and lengthen the Telegram connection link — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the 6-digit Telegram connection code with a 256-bit single-use deep link, count wrong links per chat
and globally, lock an abusive chat, and let the agent disconnect its chat from Partner Central.

**Architecture:** `ndopify-server`'s agent domain stores only a SHA-256 digest of the token in
`T_AGENT_TELEGRAM.code`; the bot's `/start <token>` hashes the payload, resolves the agent and links the chat with one
conditional update, under two attempt counters (the chat's and a global row in the new
`T_AGENT_TELEGRAM_ATTEMPT`). The e-mailed deep link is the only carrier of the token. Partner Central ports the
approved `/telegram` prototype and calls two new server routes (request a link, disconnect).

**Tech Stack:** Kotlin, Spring Boot 4, JPA + Flyway (MySQL), Thymeleaf, JUnit 5 / `kotlin.test`, mockito-kotlin,
`TestRestTemplate` + GreenMail against MySQL, `MockMvc` + real Thymeleaf for Partner Central.

**Spec:** GitHub issue #358 — https://github.com/wutsi/ndopify-mono/issues/358 — enriched body (*Enriched analysis*,
*Acceptance criteria*, *Approved copy*, *Prototype approved 2026-11-28*). The approved prototype is the UI baseline:
`modules/ndopify-partner-central/src/main/html/v2/telegram.html`, `v2/assets/css/telegram.css`,
`v2/assets/js/telegram.js`, `v2/README.md`.

## Global Constraints

- **Token**: 32 `SecureRandom` bytes, base64url without padding (43 characters, `[A-Za-z0-9_-]{43}`), valid
  `ndopify.agent.telegram.token-ttl-minutes` (15), single use, replacing any previous one. Store only
  `DigestUtils.sha256Hex(token)` (64 lowercase hex) in `T_AGENT_TELEGRAM.code` (now `VARCHAR(64)`). The clear token
  never reaches a log, an error, a bot reply, a page or the `toString` of an event.
- **Delivery**: the token travels only in the e-mail's `https://t.me/<bot>?start=<token>` deep link. The `/telegram`
  page never displays it, a part of it, a code or the account's e-mail address.
- **Locks**: a chat is locked after `max-failed-attempts` (5) wrong well-formed tokens for `lock-duration` (1h); the
  global counter locks every chat after `global-max-failed-attempts` (50) for `global-lock-duration` (15m). A locked
  chat's attempt is refused without extending the lock; an expired lock starts a fresh streak; a successful link
  resets the chat's counter only. Both counters are read `FOR UPDATE`, the global row first.
- **Attempts**: only a payload matching `[A-Za-z0-9_-]{43}` is an attempt. A chat already linked (to any account), or
  one linked to another account, is refused without consuming the token and without counting. A malformed payload
  answers the invalid copy without a database read.
- **Bot copy** (French, verbatim): linked « Votre compte Telegram est connecté. Vous recevrez désormais vos
  notifications Ndopify ici. »; invalid « Ce lien est invalide ou expiré. Demandez un nouveau lien depuis la page
  Telegram de votre espace agent. »; locked « Trop de tentatives. Réessayez dans N minutes. » (`N` = `retryAt` minus
  now, in minutes rounded **up**, never under 1; « 1 minute » singular; « Réessayez plus tard. » when no retry time
  is readable); chat linked elsewhere « Cette conversation Telegram est déjà liée à un autre compte agent. Contactez
  le support Ndopify. »; already connected « Votre compte Telegram est déjà connecté à Ndopify. Vos notifications
  arrivent dans cette conversation. »; the welcome explains: open the Telegram page of the agent space, request the
  link, open it on the Telegram device, press *Démarrer*.
- **E-mail copy** (French, verbatim): subject « Connectez votre compte Telegram {{tenant_name}} »; body: « Bonjour
  **{{recipient_name}}**, » / « Pour recevoir vos notifications Ndopify sur Telegram, ouvrez ce lien depuis l'appareil
  où Telegram est installé : » / button *Connecter Telegram* / « Ce lien expire dans {{ttl}} minutes et ne peut servir
  qu'une fois. Si vous n'êtes pas à l'origine de cette demande, ignorez cet e-mail. » / « Cordialement, » / « L'équipe
  {{tenant_name}} ».
- **Page copy**: the approved prototype's copy is authoritative (step 1 *Demandez votre lien* / *Recevoir mon lien par
  e-mail*, step 2 *Ouvrez le lien reçu par e-mail*, step 3 *Appuyez sur Démarrer*, *Lien envoyé*, *Votre compte
  Telegram est connecté.*, *Déconnecter Telegram ?*, *Telegram déconnecté. Vos notifications arrivent de nouveau par
  e-mail.*, the two errors). Port the prototype's markup and CSS; do not redesign.
- **No DTO change**: `Agent.telegramConnected` already exists. The story adds no error code and no
  `ndopify-dto` / `ndopify-web-core` release.
- **Migration numbering**: the highest common migration on `main` is `V25_0`, and #359's plan also claims `V26_0`.
  Use the next free version when implementing (`V26_0__agent-telegram-link.sql` if #359 has not landed,
  `V27_0__agent-telegram-link.sql` otherwise). Never edit an existing migration.
- **Routing**: a message still goes to the first `TelegramCommand` that recognizes it; the old `/connect` command is
  removed, and the bot answers `OK` to it.
- **Tests**: `kotlin.test` assertions, mockito-kotlin, one endpoint class per operation with its SQL fixture under
  `db/test/agent/` or `db/test/telegram/`, `MockMvc` + `argumentCaptor` for Partner Central. `mvn verify` green in
  both touched modules (`ndopify-server` needs local MySQL).

## Review Focus

1. **The token is never stored or logged in clear** — the entity, the event's `toString`, the bot replies, the page and
   every log line. Task 2 (hasher), Task 3 (entity + event), Task 5 (replies), Task 7 (page).
2. **A lock actually refuses, and never extends itself** — a locked chat cannot link with a valid token, its next
   attempt writes nothing, and the streak restarts once the lock expires. Tasks 1 and 4.
3. **A token is single-use under concurrency, and a linked chat never consumes one** — the conditional update, the
   chat-already-linked branch, the already-used branch. Tasks 4 and 5.
4. **The global counter is checked and seeded** — a missing global row must not crash the first connect, and a global
   lock refuses even a valid token. Task 1 and Task 4.
5. **Disconnect is self-service and complete** — only the caller's row is cleared, the page and `GET /v1/agents/me`
   report it disconnected, and the agent can link again. Task 6 and Task 7.

---

### Task 1: The attempt store and its policy (`ndopify-server`)

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V26_0__agent-telegram-link.sql`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/domain/AgentTelegramAttemptEntity.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/dao/AgentTelegramAttemptRepository.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramProperties.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramAttemptService.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml` (`ndopify.agent.telegram`)
- Modify: `modules/ndopify-server/src/test/resources/application-qa.yml` (`ndopify.agent.telegram`)
- Modify: `modules/ndopify-server/src/test/resources/db/test/clean.sql`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramAttemptServiceTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  @ConfigurationProperties("ndopify.agent.telegram")
  data class AgentTelegramProperties(
      val tokenTtlMinutes: Long = 15,
      val maxFailedAttempts: Int = 5,
      val lockDuration: Duration = Duration.ofHours(1),
      val globalMaxFailedAttempts: Int = 50,
      val globalLockDuration: Duration = Duration.ofMinutes(15),
  )

  data class AgentTelegramAttemptEntity(
      val id: Long? = null,
      val chatId: Long = 0,            // 0 is the global counter
      val failedAttempts: Int = 0,
      val lockedUntil: Date? = null,
      val lastAttemptAt: Date? = null,
      val createdAt: Date = Date(),
      val modifiedAt: Date = Date(),
  )

  interface AgentTelegramAttemptRepository : CrudRepository<AgentTelegramAttemptEntity, Long> {
      fun findByChatId(chatId: Long): AgentTelegramAttemptEntity?

      @Lock(LockModeType.PESSIMISTIC_WRITE)
      @Query("SELECT e FROM AgentTelegramAttemptEntity e WHERE e.chatId = :chatId")
      fun findByChatIdForUpdate(@Param("chatId") chatId: Long): AgentTelegramAttemptEntity?
  }

  /** One connect call's two counters, locked for the rest of its transaction. [retryAt] is set while a lock refuses. */
  data class AgentTelegramAttemptState(
      val chatId: Long,
      val now: Date,
      val global: AgentTelegramAttemptEntity,
      val chat: AgentTelegramAttemptEntity?,
      val retryAt: Date?,
  )

  @Service
  class AgentTelegramAttemptService(
      private val dao: AgentTelegramAttemptRepository,
      private val clock: Clock,
      private val properties: AgentTelegramProperties,
  ) {
      companion object { const val GLOBAL_CHAT_ID = 0L }
      fun lock(chatId: Long): AgentTelegramAttemptState
      fun recordFailure(state: AgentTelegramAttemptState)
      fun reset(state: AgentTelegramAttemptState)
  }
  ```
- `lock` reads the global row then the chat row `FOR UPDATE`, creates a missing global row (`chatId = 0`) and returns
  the later of the two `lockedUntil` values when it is in the future. `recordFailure` creates a missing chat row,
  increments both counters, resets a streak whose `lockedUntil` has passed, and sets `lockedUntil = now + duration`
  when the threshold is reached. `reset` saves the chat row at 0/null only when it has a count or a lock, and never
  touches the global row.

- [ ] **Step 1: Write the failing unit tests**

In `AgentTelegramAttemptServiceTest` (mock `AgentTelegramAttemptRepository`, fixed `Clock` at
`2026-11-15T10:00:00Z`, properties 5/1h/50/15m, the global row `AgentTelegramAttemptEntity(id = 1, chatId = 0)`):

- `the first failure counts on the chat and the global rows`: lock returns no retry; after `recordFailure`, the saved
  chat has `failedAttempts = 1`, `lockedUntil == null`, the saved global has `failedAttempts = 1`.
- `the fifth failure locks the chat for an hour`: chat row with `failedAttempts = 4` → saved chat
  `failedAttempts = 5`, `lockedUntil == Date(now + 3_600_000)`.
- `a locked chat is refused with its retry time`: chat row `lockedUntil = Date(now + 600_000)` →
  `lock(...).retryAt == Date(now + 600_000)`.
- `the global lock refuses a chat`: global row `lockedUntil = Date(now + 300_000)` → `retryAt` that date, even with
  no chat row.
- `the fiftieth failure locks globally for fifteen minutes`: global row `failedAttempts = 49` → saved global
  `failedAttempts = 50`, `lockedUntil == Date(now + 900_000)`; the chat gets its own count too.
- `an expired chat lock starts the streak over`: chat row `failedAttempts = 5`, `lockedUntil = Date(now - 1)` →
  `lock(...).retryAt == null`; after `recordFailure` the saved chat has `failedAttempts = 1`, `lockedUntil == null`.
- `a reset clears the chat only`: chat row `failedAttempts = 3`, `lockedUntil` set → saved 0/null; `verify(dao,
  never()).save(argThat { it.chatId == 0L })`.
- `a chat without a row is allowed`: no chat row → `lock(...).chat == null`, `retryAt == null`.

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=AgentTelegramAttemptServiceTest`
Expected: FAIL (classes and methods unresolved).

- [ ] **Step 3: Add the migration, the entity, the repository and the properties**

The migration (KDoc comment in SQL) widens the code column, creates the attempt table and seeds the global row:

```sql
-- #358: the connection code becomes a hashed single-use link token, and failed attempts are counted.
ALTER TABLE T_AGENT_TELEGRAM MODIFY code VARCHAR(64) DEFAULT NULL;

CREATE TABLE T_AGENT_TELEGRAM_ATTEMPT(
  id                BIGINT NOT NULL AUTO_INCREMENT,
  chat_id           BIGINT NOT NULL,
  failed_attempts   INT NOT NULL DEFAULT 0,
  locked_until      DATETIME DEFAULT NULL,
  last_attempt_at   DATETIME DEFAULT NULL,
  created_at        DATETIME NOT NULL DEFAULT NOW(),
  modified_at       DATETIME NOT NULL DEFAULT NOW() ON UPDATE NOW(),

  -- chat_id = 0 is the global counter: every chat's failures also count there.
  UNIQUE (chat_id),
  PRIMARY KEY(id)
);
INSERT INTO T_AGENT_TELEGRAM_ATTEMPT(chat_id) VALUES (0);
```

`AgentTelegramAttemptEntity` is `@Entity @Table(name = "T_AGENT_TELEGRAM_ATTEMPT")`, deliberately not
`@TenantId`-annotated, like `T_AGENT_TELEGRAM`: the bot's webhook has no tenant. Add the KDoc. The package
`agent.server.domain` is already scanned, so no `@EntityScan` change is needed. Add
`@EnableConfigurationProperties(AgentTelegramProperties::class)` on `AgentTelegramAttemptService`.

Update `application.yml` under `ndopify.agent.telegram` (replace `code-ttl-minutes`):

```yaml
    agent:
        telegram:
            token-ttl-minutes: 15            # How long the connection link stays valid
            max-failed-attempts: 5           # Wrong links after which a chat is locked
            lock-duration: 1h                # How long the chat stays locked
            global-max-failed-attempts: 50   # Wrong links across all chats that lock every chat
            global-lock-duration: 15m        # How long the global lock lasts
```

`application-qa.yml` keeps `token-ttl-minutes: 15` and the defaults. `clean.sql` adds
`DELETE FROM T_AGENT_TELEGRAM_ATTEMPT;` immediately before `DELETE FROM T_AGENT_TELEGRAM;`.

- [ ] **Step 4: Implement `AgentTelegramAttemptService`**

`lock` uses `clock.millis()`, resolves `Date`, reads `GLOBAL_CHAT_ID` first (create and save it if the seed is absent),
then the chat row; the retry time is the latest future `lockedUntil`. `recordFailure` uses the state's entities (save
the chat first, then the global — both are already locked). `reset` saves only an existing chat row with a count or a
lock. KDoc on the class: both counters are global, the global row is chat 0, and the lock is policy, not an invariant.

- [ ] **Step 5: Run the tests and the migration**

Run: `cd modules/ndopify-server && mvn test -Dtest=AgentTelegramAttemptServiceTest`
Expected: PASS.

Run: `cd modules/ndopify-server && mvn test -Dtest=ResetDBTest`
Expected: PASS (Flyway applies `V26_0` and the seed).

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/resources/db/migration/common/V26_0__agent-telegram-link.sql \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/domain/AgentTelegramAttemptEntity.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/dao/AgentTelegramAttemptRepository.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramProperties.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramAttemptService.kt \
        modules/ndopify-server/src/main/resources/application.yml \
        modules/ndopify-server/src/test/resources/application-qa.yml \
        modules/ndopify-server/src/test/resources/db/test/clean.sql \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramAttemptServiceTest.kt
git commit -m "feat(server): count and lock Telegram connection attempts"
```

---

### Task 2: The token generator and its hash (`ndopify-server`)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/TelegramTokenGenerator.kt`
- Delete: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/TelegramCodeGenerator.kt`
- Delete: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/service/TelegramCodeGeneratorTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/service/TelegramTokenGeneratorTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  @Service
  class TelegramTokenGenerator {
      fun generate(): String                 // 32 SecureRandom bytes, base64url without padding
      fun hash(token: String): String        // DigestUtils.sha256Hex, 64 lowercase hex
      fun isToken(value: String): Boolean    // matches ^[A-Za-z0-9_-]{43}$
  }
  ```

- [ ] **Step 1: Write the failing tests**

- `the token is 43 url-safe characters`: `assertTrue(Regex("[A-Za-z0-9_-]{43}").matches(generator.generate()))`.
- `every token differs`: 100 generated values in a `mutableSetOf`, `assertEquals(100, size)`.
- `the hash is a stable 64-character lowercase hex`: `val token = generator.generate()`,
  `assertEquals(generator.hash(token), generator.hash(token))`, and it matches `[0-9a-f]{64}`.
- `another token has another hash`: `assertNotEquals(generator.hash(generator.generate()), generator.hash(generator.generate()))`.
- `isToken accepts a generated token and refuses the old codes and malformed values`:
  true for `generator.generate()`; false for `"123456"`, a 42-character token, a 44-character token,
  `"0123456789abcdefghijklmnopqrstuvwxyzABCDEFG="` (padding) and `"0123456789abcdefghijklmnopqrstuvwxyzABCDEF+"`.

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=TelegramTokenGeneratorTest`
Expected: FAIL (class unresolved).

- [ ] **Step 3: Implement the generator and delete the code generator**

Use `Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also { SecureRandom().nextBytes(it) })` and
`org.apache.commons.codec.digest.DigestUtils.sha256Hex` (already on the classpath, as `PasswordEncryptor` shows). The
KDoc says the token carries 256 bits, only the hash is stored, and the clear value lives only in the e-mail. Delete
`TelegramCodeGenerator` and its test; no caller remains after Task 3.

- [ ] **Step 4: Run the test**

Run: `cd modules/ndopify-server && mvn test -Dtest=TelegramTokenGeneratorTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/TelegramTokenGenerator.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/TelegramCodeGenerator.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/service/TelegramTokenGeneratorTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/service/TelegramCodeGeneratorTest.kt
git commit -m "feat(server): generate a 256-bit single-use Telegram link token"
```

---

### Task 3: Request a link, store its hash and e-mail the deep link (`ndopify-server`)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/endpoint/AgentTelegramEndpoints.kt`
  (the `/code` route still exists; it calls `requestLink` until Task 6 renames it)
- Rename: `agent/server/event/AgentTelegramCodeCreatedEvent.kt` → `AgentTelegramLinkCreatedEvent.kt`
- Rename: `agent/server/event/AgentTelegramCodeEventListener.kt` → `AgentTelegramLinkEventListener.kt`
- Rename: `agent/server/mail/AgentTelegramCodeMailet.kt` → `AgentTelegramLinkMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentService.kt`
- Rename: `modules/ndopify-server/src/main/resources/mail/agent/telegram_code.mjml` → `telegram_link.mjml`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/domain/AgentTelegramEntity.kt` (KDoc)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/dao/AgentTelegramRepository.kt` (KDoc)
- Test: `agent/server/service/AgentTelegramServiceTest.kt`, `agent/server/event/AgentTelegramCodeCreatedEventTest.kt`
  (rename), `agent/server/event/AgentTelegramCodeEventListenerTest.kt` (rename),
  `agent/server/mail/AgentTelegramCodeMailetTest.kt` (rename),
  `agent/server/endpoint/RequestTelegramCodeEndpointTest.kt`

**Interfaces:**
- Consumes: `TelegramTokenGenerator` (Task 2) and `AgentTelegramProperties` (Task 1).
- Produces:
  ```kotlin
  // AgentTelegramService — @EnableConfigurationProperties(AgentTelegramProperties::class)
  class AgentTelegramService(
      private val dao: AgentTelegramRepository,
      private val generator: TelegramTokenGenerator,
      private val eventPublisher: ApplicationEventPublisher,
      private val clock: Clock,
      private val membershipService: MembershipService,
      private val properties: AgentTelegramProperties,
  ) {
      fun requestLink(agent: AgentEntity)          // replaces requestCode
      fun isConnected(agentId: Long): Boolean      // unchanged
      fun chatId(agentId: Long): Long?             // unchanged
      fun findByChatId(chatId: Long): AgentTelegramEntity?
      fun isLinked(chatId: Long): Boolean
  }

  data class AgentTelegramLinkCreatedEvent(
      val tenantId: Long, val agentId: Long, val token: String, val ttlMinutes: Long,
  ) // toString masks the token as ******

  // AgentService
  fun sendTelegramLink(agentId: Long, token: String, ttlMinutes: Long)   // replaces sendTelegramCode

  // AgentTelegramLinkMailet
  class AgentTelegramLinkMailet(..., @Value("\${ndopify.telegram.username}") private val botUsername: String) {
      companion object { const val SUBJECT = "Connectez votre compte Telegram {{tenant_name}}" }
      fun send(agent: AgentEntity, token: String, ttlMinutes: Long)
  }
  ```
- `requestLink` keeps the 409 `AGENT_TELEGRAM_ALREADY_CONNECTED` when `chatId != null`, stores
  `code = generator.hash(token)`, `codeExpiresAt = now + tokenTtlMinutes`, and publishes the event with the **clear**
  token. The mailet's template context is `tenant_logo_url`, `tenant_name`, `recipient_name`, `ttl` and
  `telegram_link = "https://t.me/$botUsername?start=$token"`; no `telegram_code`, no `bot_url`.

- [ ] **Step 1: Write the failing tests**

`AgentTelegramServiceTest` (add `generator.hash("T") -> "hash"`, properties with `tokenTtlMinutes = 15`):
- `request stores the token's hash valid 15 minutes and publishes the token`: saved `code == "hash"`,
  `codeExpiresAt == Date(now + 900_000)`, event `AgentTelegramLinkCreatedEvent(1, 10, "T", 15)`.
- `a new request replaces the previous hash`: the existing row keeps its id and gets the new hash.
- `an already connected agent is refused`: unchanged 409, no save, no event.

`AgentTelegramLinkCreatedEventTest`: `toString` contains `agentId=10` and does not contain the token.

`AgentTelegramLinkEventListenerTest`: the listener calls `sendTelegramLink(10, "T", 15)` and sets the tenant
(the existing test's shape).

`AgentTelegramLinkMailetTest`: subject `Connectez votre compte Telegram Ndopify`; context exactly
`tenant_logo_url`, `tenant_name`, `recipient_name`, `ttl = 15L`, `telegram_link = "https://t.me/ndopify_bot?start=T"`.

`RequestTelegramCodeEndpointTest` (renamed `RequestTelegramLinkEndpointTest` in Task 6; keep the path `/code` here):
`assertTrue(link.code!!.matches(Regex("[0-9a-f]{64}")))`, `assertNull(link.chatId)`, `awaitAsyncTasks()` and
`smtp.waitForIncomingEmail(5000, 1)`.

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='AgentTelegramServiceTest,AgentTelegramLinkCreatedEventTest,AgentTelegramLinkEventListenerTest,AgentTelegramLinkMailetTest,RequestTelegramCodeEndpointTest'`
Expected: FAIL (renamed classes unresolved, `requestLink` missing).

- [ ] **Step 3: Implement the request flow, the event, the listener, the mailet and the template**

`AgentTelegramService.requestLink`:

```kotlin
@Transactional(rollbackOn = [Exception::class])
fun requestLink(agent: AgentEntity) {
    val existing = dao.findByAgentId(agent.id!!)
    if (existing?.chatId != null) throw ConflictException(Error(ErrorCode.AGENT_TELEGRAM_ALREADY_CONNECTED))

    val now = clock.millis()
    val token = generator.generate()
    val link = (existing ?: AgentTelegramEntity(tenantId = membershipService.currentTenantId(), agentId = agent.id!!))
        .copy(code = generator.hash(token), codeExpiresAt = Date(now + properties.tokenTtlMinutes * 60_000), modifiedAt = Date(now))
    dao.save(link)
    eventPublisher.publishEvent(
        AgentTelegramLinkCreatedEvent(membershipService.currentTenantId(), agent.id!!, token, properties.tokenTtlMinutes),
    )
}
```

Move the code, the listener and the mailet with `git mv`; update every reference (`AgentService`'s constructor field
and method, the KDoc). Replace the template's code block with the approved body and the `{{telegram_link}}` button.
The KDoc on `AgentTelegramEntity` and `AgentTelegramRepository.link` now says "SHA-256 digest of the pending token".

- [ ] **Step 4: Run the tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='AgentTelegramServiceTest,AgentTelegramLinkCreatedEventTest,AgentTelegramLinkEventListenerTest,AgentTelegramLinkMailetTest,RequestTelegramCodeEndpointTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git mv modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/event/AgentTelegramCodeCreatedEvent.kt \
       modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/event/AgentTelegramLinkCreatedEvent.kt
# ... the same for the listener, the mailet, the test classes and the template, before editing them
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramService.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentService.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/endpoint/AgentTelegramEndpoints.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/event \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/mail \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/domain/AgentTelegramEntity.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/dao/AgentTelegramRepository.kt \
        modules/ndopify-server/src/main/resources/mail/agent \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent
git commit -m "feat(server): e-mail a single-use Telegram link instead of a code"
```

(Do not use `git add -A`; stage only these paths, with `git mv` for each rename so history follows.)

---

### Task 4: Link the chat through the token and the locks (`ndopify-server`)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramLinkResult.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramServiceTest.kt`

**Interfaces:**
- Consumes: `AgentTelegramAttemptService` (Task 1), `TelegramTokenGenerator.hash` (Task 2).
- Produces:
  ```kotlin
  sealed interface AgentTelegramLinkResult {
      data object CONNECTED : AgentTelegramLinkResult
      data object INVALID_LINK : AgentTelegramLinkResult
      data object CHAT_ALREADY_LINKED : AgentTelegramLinkResult
      data class LOCKED(val retryAt: Date) : AgentTelegramLinkResult
  }

  // AgentTelegramService gains `private val attempts: AgentTelegramAttemptService`
  @Transactional(rollbackOn = [Exception::class])
  fun connect(token: String, chatId: Long): AgentTelegramLinkResult
  ```
- Order: chat already linked → `CHAT_ALREADY_LINKED`; `attempts.lock(chatId)` → `LOCKED(retryAt)`; hash the token and
  look it up; wrong/expired/used → `attempts.recordFailure(state)` then `INVALID_LINK`; conditional
  `dao.link(hash, chatId, now) == 1` → `attempts.reset(state)` then `CONNECTED`, else record a failure and
  `INVALID_LINK`.

- [ ] **Step 1: Write the failing tests**

In `AgentTelegramServiceTest` (mock `AgentTelegramAttemptService`, fixed clock, generator hash `"T" -> "hash"`):
- `a valid link links the chat and resets the chat's failures`: `lock(777)` returns a state with `retryAt = null`,
  `dao.link("hash", 777, Date(now))` returns 1 → `CONNECTED`, `verify(attempts).reset(state)`.
- `an unknown link is invalid and counts`: `findByCode("hash")` null → `INVALID_LINK`, `verify(attempts).recordFailure(state)`.
- `an expired link is invalid and counts`: row `codeExpiresAt = Date(now - 1)` → `INVALID_LINK` + failure.
- `a link used meanwhile is invalid and counts`: valid row, `dao.link(...)` returns 0 → `INVALID_LINK` + failure.
- `a locked chat is refused without a lookup`: state `retryAt = Date(now + 60_000)` → `LOCKED(Date(now + 60_000))`,
  `verify(dao, never()).findByCode(any())`, `verify(attempts, never()).recordFailure(any())`.
- `a chat already linked is refused without a lock`: `dao.findByChatId(777)` non-null → `CHAT_ALREADY_LINKED`,
  `verify(attempts, never()).lock(any())`, no lookup.
- `the token is looked up by its hash`: `verify(dao).findByCode("hash")`, never the clear token.

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=AgentTelegramServiceTest`
Expected: FAIL (`LOCKED`, `INVALID_LINK`, the attempt service unresolved).

- [ ] **Step 3: Implement `connect` and the sealed result**

Replace the enum with the sealed interface (the KDoc says which French reply each outcome maps to). Implement the order
above; `now` is `Date(clock.millis())`. Keep the existing `dao.link` conditional update unchanged (it is the
single-use guarantee). Update `AgentTelegramEntity`/`AgentTelegramRepository` KDoc to say the stored value is the
hash.

- [ ] **Step 4: Run the tests**

Run: `cd modules/ndopify-server && mvn test -Dtest=AgentTelegramServiceTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramService.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramLinkResult.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramServiceTest.kt
git commit -m "feat(server): link a Telegram chat through a locked single-use token"
```

---

### Task 5: The bot's `/start <token>` (`ndopify-server`)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/telegram/AgentTelegramStartCommand.kt`
- Delete: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/telegram/AgentTelegramCommand.kt`
- Delete: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/telegram/AgentTelegramCommandTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/telegram/AgentTelegramStartCommandTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/endpoint/AgentTelegramWebhookEndpointTest.kt`
- Test fixture: `modules/ndopify-server/src/test/resources/db/test/telegram/AgentTelegramWebhookEndpoint.sql` (or the
  class's `@Sql` statements, as today)

**Interfaces:**
- Consumes: `AgentTelegramService.connect/isLinked` (Task 4), `TelegramTokenGenerator.isToken` (Task 2).
- Produces:
  ```kotlin
  class AgentTelegramStartCommand(
      private val service: AgentTelegramService,
      private val generator: TelegramTokenGenerator,
      private val clock: Clock,
  ) : TelegramCommand {
      companion object {
          val WELCOME: String
          const val ALREADY_CONNECTED = "Votre compte Telegram est déjà connecté à Ndopify. Vos notifications arrivent dans cette conversation."
          const val CONNECTED = "Votre compte Telegram est connecté. Vous recevrez désormais vos notifications Ndopify ici."
          const val INVALID = "Ce lien est invalide ou expiré. Demandez un nouveau lien depuis la page Telegram de votre espace agent."
          const val CHAT_LINKED = "Cette conversation Telegram est déjà liée à un autre compte agent. Contactez le support Ndopify."
          const val LOCKED_LATER = "Trop de tentatives. Réessayez plus tard."
          fun locked(retryAt: Date, now: Date): String   // "Trop de tentatives. Réessayez dans N minutes."
      }
  }
  ```

- [ ] **Step 1: Write the failing tests**

`AgentTelegramStartCommandTest` (mock service and generator; fixed clock; `isToken` returns true for
`"0123456789abcdefghijklmnopqrstuvwxyzABCDEFG"`):
- `start without a payload welcomes an unlinked chat`: `isLinked(777) = false` → `WELCOME`.
- `start without a payload tells a linked chat it is connected`: `isLinked(777) = true` → `ALREADY_CONNECTED`.
- `start with a token links the chat`: `connect(token, 777) = CONNECTED` → `CONNECTED`; the group form
  `/start@ndopify_bot <token>` does the same.
- `a linked chat never consumes the token`: `isLinked(777) = true` and a valid payload →
  `ALREADY_CONNECTED`, `verify(service, never()).connect(any(), any())`.
- `a malformed payload is refused without a lookup`: `/start 123456`, a 42-character payload and a payload with `+`
  → `INVALID`, `verify(service, never()).connect(any(), any())` (the `isLinked` check still happens).
- `an invalid link says so`: `connect(...) = INVALID_LINK` → `INVALID`.
- `a chat linked elsewhere is refused`: `connect(...) = CHAT_ALREADY_LINKED` → `CHAT_LINKED`.
- `a locked chat is told when to retry`: `connect(...) = LOCKED(Date(now + 61_000))` →
  « Trop de tentatives. Réessayez dans 2 minutes. »; `LOCKED(Date(now + 30_000))` → « … dans 1 minute. » (singular);
  `LOCKED(Date(now - 1))` → `LOCKED_LATER`.
- `another message is not its command`: `"bonjour"` and a null text → `null`, no service call.

`AgentTelegramWebhookEndpointTest`: insert the fixture row with
`code = '834b6e67aab8d76ccef4846478052cf0737a3107973ec19c7b7ec9dd1b1cf304'` (the SHA-256 of
`0123456789abcdefghijklmnopqrstuvwxyzABCDEFG`), `code_expires_at` 10 minutes ahead. Post
`/start 0123456789abcdefghijklmnopqrstuvwxyzABCDEFG` and assert the chat is linked, `code`/`codeExpiresAt` are null and
`client.sendMessage(777, AgentTelegramStartCommand.CONNECTED)`. An unknown 43-character token
`AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA` gets `INVALID` and writes nothing. A `/connect 123456` message now gets
`OK` (no command recognizes it).

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='AgentTelegramStartCommandTest,AgentTelegramWebhookEndpointTest'`
Expected: FAIL (the old command still handles `/connect`, `/start` ignores the payload).

- [ ] **Step 3: Implement the start command and delete the connect command**

Parse the head as today (`/start` or `/start@<bot>`, case-insensitive). The rest, trimmed, is the payload. Without a
payload, answer `isLinked(chatId)` ? `ALREADY_CONNECTED` : `WELCOME`. With a payload that `generator.isToken`
declines, answer `INVALID` without calling `connect`. Otherwise check `isLinked` first (already connected, no token
consumed) then map `connect`. `locked` uses `Duration.between(now.toInstant(), retryAt.toInstant()).toMinutes()`
rounded up (`(millis + 59_999) / 60_000`), min 1, and the singular for 1. Delete `AgentTelegramCommand` and its test;
update the webhook fixture and body as above. The welcome copy is the story's (the four lines).

- [ ] **Step 4: Run the tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='AgentTelegramStartCommandTest,AgentTelegramWebhookEndpointTest,TelegramWebhookEndpointTest,TelegramUpdateHandlerTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/telegram \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/telegram \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/endpoint/AgentTelegramWebhookEndpointTest.kt
git commit -m "feat(server): connect a Telegram chat from a start-link token"
```

---

### Task 6: The request and disconnect endpoints (`ndopify-server`)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/endpoint/AgentTelegramEndpoints.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramService.kt`
- Rename: `src/test/kotlin/.../agent/server/endpoint/RequestTelegramCodeEndpointTest.kt` →
  `RequestTelegramLinkEndpointTest.kt`
- Create: `src/test/kotlin/com/wutsi/ndopify/agent/server/endpoint/DisconnectTelegramEndpointTest.kt`
- Create: `src/test/resources/db/test/agent/DisconnectTelegramEndpoint.sql`

**Interfaces:**
- Produces:
  ```kotlin
  // AgentTelegramService
  @Transactional(rollbackOn = [Exception::class])
  fun disconnect(agent: AgentEntity)

  // AgentTelegramEndpoints — @RequestMapping("/v1/agents/me/telegram")
  @PostMapping("/link") fun requestLink()
  @DeleteMapping @ResponseStatus(HttpStatus.NO_CONTENT) fun disconnect()
  ```
- `disconnect` loads the agent's row; with no row it returns; otherwise it saves a copy with `chatId = null`,
  `linkedAt = null`, `code = null`, `codeExpiresAt = null`, `modifiedAt = now`. Both endpoints resolve the agent from
  the caller (`CallerService.findPartyIdOrNull` → `AgentService.findByPartyIdOrNull`), 404 `AGENT_NOT_FOUND` when
  either is missing. No request body, no agent id.

- [ ] **Step 1: Write the failing tests**

`RequestTelegramLinkEndpointTest` (renamed from `RequestTelegramCodeEndpointTest`, `POST /v1/agents/me/telegram/link`):
the four existing cases (request, already connected, not an agent, anonymous) and the hash assertion from Task 3.

`DisconnectTelegramEndpointTest` (fixture: `GetAgentEndpoint.sql` plus an agent 1 row with `chat_id = 555`,
`linked_at = NOW()`, `code = '<64 hex>'`, `code_expires_at` in the future):
- `disconnect removes the link`: `DELETE /v1/agents/me/telegram` → 204; reload the row: `chatId`, `linkedAt`, `code`,
  `codeExpiresAt` all null; `GET /v1/agents/me` has `telegramConnected == false`.
- `disconnect when not connected is a no-op`: delete the fixture row first → 204.
- `not an agent`: user 12 → 404 `AGENT_NOT_FOUND`.
- `anonymous`: no token → 401.

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='RequestTelegramLinkEndpointTest,DisconnectTelegramEndpointTest'`
Expected: FAIL (404 on `/link` and `DELETE`).

- [ ] **Step 3: Implement the endpoints and `disconnect`**

Keep the KDoc of `requestLink` (same 404/409) and add the disconnect's (204 idempotent, self-service). The endpoint
class's `@RequestMapping` stays; the old `/code` path is gone.

- [ ] **Step 4: Run the tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='RequestTelegramLinkEndpointTest,DisconnectTelegramEndpointTest,GetAgentEndpointTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/endpoint/AgentTelegramEndpoints.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/service/AgentTelegramService.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/endpoint \
        modules/ndopify-server/src/test/resources/db/test/agent/DisconnectTelegramEndpoint.sql
git commit -m "feat(server): request a Telegram link and disconnect it"
```

---

### Task 7: Port the prototype and wire the Partner Central page (`ndopify-partner-central`)

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/telegram.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/telegram.css`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/telegram/TelegramController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/telegram/TelegramRules.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAgentClient.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/application.yml`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/telegram/TelegramControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/telegram/TelegramTemplateTest.kt`

**Interfaces:**
- Consumes: the server routes from Task 6.
- Produces:
  ```kotlin
  // NdAgentClient
  fun requestTelegramLink()      // POST /v1/agents/me/telegram/link
  fun disconnectTelegram()       // DELETE /v1/agents/me/telegram

  // TelegramRules
  const val SENT = "telegramLinkSent"
  const val SENT_UNTIL = "npc.telegram-link-sent-until"
  const val ERROR = "telegramError"
  const val DISCONNECT = "telegramDisconnect"
  const val OUTCOME = "telegramOutcome"
  const val DISCONNECTED = "disconnected"
  const val ALREADY_CONNECTED = "Votre compte Telegram est déjà connecté."
  const val SEND_FAILED = "L'envoi du lien a échoué. Réessayez dans quelques instants."
  const val DISCONNECT_FAILED = "La déconnexion a échoué. Réessayez dans quelques instants."

  // TelegramController(currentAgent, agentClient, clock, tokenTtlMinutes) — botUsername removed
  @GetMapping fun show(model, session, @RequestParam(name = "disconnect", required = false) disconnect: Boolean?): String
  @PostMapping("/link") fun requestLink(redirect, session): String
  @PostMapping("/disconnect") fun disconnect(redirect): String
  ```
- The model carries `telegramConnected`, `telegramLinkPending`, `telegramDisconnect` (= connected && `disconnect`),
  `telegramLinkSent`, `telegramError` (the flash), `telegramOutcome`.
- `requestLink` keeps the 409 `AGENT_TELEGRAM_ALREADY_CONNECTED` → `ALREADY_CONNECTED` mapping and every other
  `HttpClientErrorException`/`RestClientException` → `SEND_FAILED`. `disconnect` maps any failure →
  `DISCONNECT_FAILED`; success flashes `OUTCOME = DISCONNECTED`; both `redirect:/telegram`.
- `application.yml`: `ndopify.telegram.token-ttl-minutes: 15` (the `username` key is removed; the page no longer
  links to the bot).

- [ ] **Step 1: Port the approved prototype**

Copy the prototype's page body into `templates/telegram.html`, replacing the static markup with the template's
`th:*` attributes (`th:if`/`th:unless`, `th:action="@{/telegram/link}"`, `th:action="@{/telegram/disconnect}"`,
`th:href="@{/telegram}"`, `th:text`). Copy the prototype's `.connect-steps__note`, `.connect-connected`,
`.connect-confirm*` rules from `v2/assets/css/telegram.css` into `src/main/assets/css/telegram.css`, removing the old
`code` and disabled-link rules. Do not change the head fragments or the header.

- [ ] **Step 2: Write the failing controller tests**

`TelegramControllerTest` (constructor without `botUsername`):
- `the page shows the three steps and the link action`: model `telegramConnected == false`,
  `telegramLinkPending == false`, `telegramDisconnect == false`; the template test pins the markup.
- `a successful request remembers the link for its ttl`: `POST /telegram/link` →
  `SENT_UNTIL == now + 15 * 60_000`, flash `SENT`, `verify(agentClient).requestTelegramLink()`.
- `a pending link keeps the request demoted after a refresh`: session `SENT_UNTIL = now + 60_000` →
  `telegramLinkPending == true`; an expired one → false and the attribute removed.
- `a connected agent sees the connected state`: `AGENT.copy(telegramConnected = true)` → true.
- `disconnect asks for confirmation without changing anything`: `GET /telegram?disconnect=1` with a connected agent →
  `telegramDisconnect == true`, `verify(agentClient, never()).disconnectTelegram()`.
- `a disconnected agent's confirmation flag is ignored`: not connected + `?disconnect=1` → false.
- `disconnect calls the server and comes back`: `POST /telegram/disconnect` → `/telegram`, flash
  `OUTCOME = DISCONNECTED`, `verify(agentClient).disconnectTelegram()`.
- `a failed disconnect is reported`: throw `ResourceAccessException` → `ERROR = DISCONNECT_FAILED`, no outcome.
- the existing already-connected and server-failure cases, on `/telegram/link`.

- [ ] **Step 3: Run them to see them fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='TelegramControllerTest,TelegramTemplateTest'`
Expected: FAIL (old constructor and routes).

- [ ] **Step 4: Implement the controller, rules and client**

Do not redesign the page: the template and CSS now match the approved prototype; the controller only renders the
flags and flashes. Remove `TelegramRules.botUrl`/`DEFAULT_BOT_USERNAME` and the `botUsername` constructor parameter.
`show` sets `telegramDisconnect = agent.telegramConnected && disconnect == true`. `requestLink` and `disconnect` keep
the existing error-code reading (`ErrorResponse.error.code`).

- [ ] **Step 5: Write the failing template tests**

`TelegramTemplateTest` (real Thymeleaf) after the port:
- `not connected - step 1 posts the link request`: three steps; the first form's `action == "/telegram/link"`, the
  button reads *Recevoir mon lien par e-mail* and is `btn--primary`; no `[data-telegram-open]`, no code token, no
  `123456`.
- `a pending link demotes the request`: flash `SENT` → *Recevoir un nouveau lien*, `btn--outline`; the *Lien envoyé*
  alert carries `role="status"`.
- `connected - the disconnect action and no steps`: connected agent → the connected alert, the
  `form[action="/telegram/disconnect"]` inside `?disconnect`'s panel only when the model says so, and the steps hidden.
- `the disconnect confirmation`: model `telegramDisconnect = true` → the panel, *Déconnecter Telegram ?*, *Annuler*
  linking `/telegram`.
- `disconnected`: model `telegramOutcome = "disconnected"` → the success sentence.
- `the link could not be sent`: flash `ERROR = SEND_FAILED` → the error alert with the sentence.
- no rendered state contains a 6-digit value, `123456`, or a `?start=` token.

- [ ] **Step 6: Run the tests**

Run: `cd modules/ndopify-partner-central && mvn test`
Expected: PASS.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/telegram.html \
        modules/ndopify-partner-central/src/main/assets/css/telegram.css \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/telegram \
        modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAgentClient.kt \
        modules/ndopify-partner-central/src/main/resources/application.yml \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/telegram
git commit -m "feat(npc): connect Telegram with an e-mailed link and disconnect it"
```

---

### Task 8: Update the module guidance and verify both modules

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md` (the agent domain's *Telegram* paragraph)
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (one line naming the `/telegram` page and its two actions, if
  the page isn't described there; keep the existing badges and wording)

- [ ] **Step 1: Update the server's Telegram paragraph**

Replace the code/code-TTL/`/connect` sentences with: the token's 256 bits, 15 minutes, hash-only storage, the deep
link from `mail/agent/telegram_link.mjml`, the `/start <token>` command, the per-chat and global locks
(`ndopify.agent.telegram.*`, `T_AGENT_TELEGRAM_ATTEMPT`, chat 0 = global), and `DELETE /v1/agents/me/telegram` (the
agent can disconnect and reconnect; notifications fall back to e-mail). Mention that the clear token is never logged.

- [ ] **Step 2: Update Partner Central's guidance**

Add the page to its page list: `GET /telegram`, `POST /telegram/link`, `POST /telegram/disconnect` and
`GET /telegram?disconnect=1`, the e-mailed-link-only delivery, and the approved prototype path. Keep the module
README badges untouched (this is `CLAUDE.md`).

- [ ] **Step 3: Run the full verification**

Run: `cd modules/ndopify-server && mvn verify` (local MySQL required)
Expected: BUILD SUCCESS, ktlint/coverage gates green.

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: BUILD SUCCESS.

- [ ] **Step 4: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md modules/ndopify-partner-central/CLAUDE.md
git commit -m "docs: record the Telegram link and disconnect behaviour"
```
