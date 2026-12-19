# Thread the Agent's Mandate E-mails Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give every agent e-mail about a mandate one conversation per (agent, mandate): a fixed subject stored on first use, a root `Message-ID` (the SES-assigned id when captured, the pinned `agent-<tenant>-<agent>-<mandate>@<domain>` otherwise), and `In-Reply-To` / `References` on every later e-mail — leaving the customer conversation (#323/#341), the digests and the account e-mails untouched.

**Architecture:** `ndopify-server` only. A new `T_AGENT_CONVERSATION` row and `AgentConversationService` mirror #323/#341's customer conversation; each in-scope mailet opens or continues it right before sending its agent copy and records the SES id after the first send. The notifiers and botlets are untouched, so a Telegram-only event opens nothing.

**Tech Stack:** Kotlin, Spring Boot 4, Spring Data JPA / Hibernate with `@TenantId` multi-tenancy, JavaMail (GreenMail in tests), Flyway (MySQL), MJML/Mustache (untouched), `kotlin.test`, `mockito-kotlin`, Maven.

**Spec:** GitHub issue #422 — its enriched body is the design artifact (product-owner decisions of 2026-11-29, including the recorded PRIV-13 deviation for the customer name in the subject).

## Global Constraints

- `modules/ndopify-server` only: no `ndopify-dto`, `ndopify-web-core`, web-app or prototype change, no `pom.xml` version bump.
- New Flyway script after the latest applied one (`V27_0`): `V28_0`. Never edit an applied script.
- `@TenantId` filters every query, bulk updates included; no hand-written tenant predicate.
- The conversation is opened in the mailet (the send path), never in a notifier, botlet or service that might not send an e-mail: a Telegram-connected agent gets no e-mail and no conversation row.
- Only the **agent copy** of a shared mailet takes the new conversation; the customer copy keeps `MandateConversationService` (#323/#341) exactly as it is, subject and headers included.
- The subject is built once at the first send and never rebuilt: a later customer rename or mandate edit must not split the thread.
- Exact French copy, with the requester's separators: `"<tenant_name>: Votre mandat de recherche - <customer_name> - Mandat <id>"` for a SEARCH mandate; `"<tenant_name>: Votre mandat de vente - …"` for a SALE LISTING and `"<tenant_name>: Votre mandat de location - …"` for every other LISTING, using `MandateMailLabels.listingType`. No `Reply-To`.
- The root is the pinned `agent-<tenant>-<agent>-<mandate>@<domain>` until the relay-assigned `Message-ID` is captured from the SMTP `250` reply; `recordRoot` writes it once (CAS bulk update) in its own `REQUIRES_NEW` transaction.
- Untouched: the customer copies (they keep #323/#341's conversation), the lease's contract-signature request, the two digests (`MatchNotificationMailet`, `CoBrokerageMatchMailet`) and the account e-mails (welcome, KYC, OTP, Telegram link). The digests and account e-mails stay standalone.
- **PRIV-13 — recorded deviation.** The subject names the mandate's customer, by product-owner decision of 2026-11-29: the recipient is the mandate's own agent, and every existing agent subject already names the customer. The pull request description carries:
  `Deviation: PRIV-13 — the agent conversation's subject names the customer, by product-owner decision of 2026-11-29; the recipient is the mandate's agent and every existing agent subject does the same.`
- Rules this change commits to: SOC-1, SOC-2, DRY-1, DRY-4, KISS-1, KISS-5, TDD-1, TDD-2, TDD-3, YAGNI-1, YAGNI-2, DOC-2, DOC-3, DATA-1, DATA-2, DATA-3, DATA-4, DATA-5, TEN-1, TEN-2, TEN-3, TEN-6, SEC-4, PRIV-1, PRIV-2, PRIV-19.
- Assertions use `kotlin.test`, mocks use `mockito-kotlin`, tests mirror the main package. The new table goes in `modules/ndopify-server/src/test/resources/db/test/clean.sql`, children before parents.
- Run every command from the repository root; the `Files` paths and the `git add` paths are root-relative. The test commands `cd modules/ndopify-server` themselves.
- Verification: `cd modules/ndopify-server && mvn verify` (ktlint at `validate`, tests, coverage gate). Endpoint and repository tests need the local MySQL the module already requires.

## Review Focus

1. **A shared mailet's agent copy taking the customer conversation.** `VisitConfirmedMailet`, `VisitReminderMailet`, `VisitExpiredMailet`, `VisitNoShowMailet` and `VisitCancelledMailet` send two copies: the customer keeps #323's subject and headers, the agent gets the new conversation. Every test pins both.
2. **A conversation opened without an e-mail.** The service must be called only where the mailet is about to send: a Telegram-connected event opens nothing, and `VisitNoShowMailet` must not open the agent conversation when it sends no agent copy.
3. **The subject rebuilt from current criteria.** A row stored with a subject must be returned as is; a mandate edited after the first send must not split the conversation.
4. **The two first e-mails racing.** The mandate row's write lock serializes the first-message creation for one mandate, so the second caller sees the first's row and continues; the unique `(agent_id, mandate_id)` key is the data-integrity backstop. Neither opens a second thread.
5. **The co-brokerage visit keyed on the wrong mandate or customer.** It goes to the listing's agent, threads on the listing's mandate, and names the owner (that mandate's customer), never the visiting customer.
6. **The pinned `Message-ID` silently replaced by JavaMail.** Tests read the header GreenMail received (`smtp.receivedMessages[0].getHeader("Message-ID")`), never the `MimeMessage` built in memory.
7. **A digest or an account e-mail gaining a header.** The new-matches digest, the co-brokerage digest, welcome, KYC, OTP and Telegram link keep today's subject and no thread header.
8. **The customer conversation regressing.** #323/#341's subject, `Message-ID`, `In-Reply-To`, `References` and `From:` are unchanged; the customer copy of every shared mailet is asserted.
9. **`recordRoot` called by a continuation or by the agent copy of a shared mailet.** Only the first message of a conversation records; a continuation writes nothing.
10. **The tenant boundary on the new table.** A lookup or bulk update under tenant A never reads or writes tenant B's row; the repository test runs as both tenants.
11. **The PRIV-13 deviation staying explicit.** The customer name appears only in this conversation's subject, and the PR carries the `Deviation:` line; no new personal data is added to any other subject or log.

## File Structure

- `modules/ndopify-server/src/main/resources/db/migration/common/V28_0__agent-conversation.sql` — the table, its unique key and foreign keys.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/AgentConversationEntity.kt` — the row: tenant, agent, mandate, subject, root id.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AgentConversationRepository.kt` — find by (agent, mandate), CAS write of the root id.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AgentConversationService.kt` — `AgentConversation` and the open/continue/record logic, beside `MandateConversationService`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateMailLabels.kt` — the subject wording, beside `conversationSubject`.
- The mailets listed in Tasks 3–10 — each takes `AgentConversationService` as its last constructor parameter and sets the agent `Email`'s subject and three thread fields.
- `modules/ndopify-server/src/test/resources/db/test/clean.sql` — the new table's delete, before `T_MANDATE` and `T_AGENT`.
- `modules/ndopify-server/CLAUDE.md` — the mechanism's documentation (Task 12).

---

### Task 1: The table, entity and repository

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V28_0__agent-conversation.sql`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/AgentConversationEntity.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AgentConversationRepository.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/clean.sql`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/dao/AgentConversationRepositoryTest.kt` (new)

**Interfaces:**
- Produces: `AgentConversationEntity(id: Long?, tenantId: Long?, agentId: Long, mandateId: Long, subject: String, messageId: String?, createdAt: Date, modifiedAt: Date)`;
  `AgentConversationRepository.findByAgentIdAndMandateId(agentId: Long, mandateId: Long): AgentConversationEntity?`;
  `AgentConversationRepository.markMessageId(agentId: Long, mandateId: Long, messageId: String): Int` (0 when the root was already recorded).

- [ ] **Step 1: Write the failing repository tests**

New `AgentConversationRepositoryTest`, mirroring `MandateRepositoryTest`'s tenant setup. The fixture `AcceptAssignmentEndpoint.sql` seeds agent 20/mandate 1 in tenant 1 and agent 90/mandate 9 in tenant 2:

```kotlin
package com.wutsi.ndopify.mandate.server.dao

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.mandate.server.domain.AgentConversationEntity
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.test.context.jdbc.Sql
import org.springframework.transaction.support.TransactionTemplate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@Sql(scripts = ["/db/test/clean.sql", "/db/test/mandate/AcceptAssignmentEndpoint.sql"])
class AgentConversationRepositoryTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var dao: AgentConversationRepository

    @Autowired
    private lateinit var transactionTemplate: TransactionTemplate

    @AfterTest
    fun cleanup() {
        TenantContext.remove()
    }

    @Test
    fun `the pair is found by agent and mandate`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(AgentConversationEntity(agentId = 20, mandateId = 1, subject = "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1"))
        }

        val row = transactionTemplate.execute { dao.findByAgentIdAndMandateId(20, 1) }

        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", row?.subject)
    }

    @Test
    fun `the root id is written once`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(AgentConversationEntity(agentId = 20, mandateId = 1, subject = "s"))
        }

        val written = transactionTemplate.execute { dao.markMessageId(20, 1, "0101-abc@email.amazonses.com") }
        val again = transactionTemplate.execute { dao.markMessageId(20, 1, "0101-def@email.amazonses.com") }

        assertEquals(1, written)
        assertEquals(0, again)
        assertEquals(
            "0101-abc@email.amazonses.com",
            transactionTemplate.execute { dao.findByAgentIdAndMandateId(20, 1)?.messageId },
        )
    }

    @Test
    fun `another tenant's conversation is never read nor written`() {
        TenantContext.set(2L)
        transactionTemplate.execute {
            dao.save(AgentConversationEntity(agentId = 90, mandateId = 9, subject = "s"))
        }

        TenantContext.set(TENANT_ID)

        assertNull(transactionTemplate.execute { dao.findByAgentIdAndMandateId(90, 9) })
        assertEquals(0, transactionTemplate.execute { dao.markMessageId(90, 9, "0101-abc@email.amazonses.com") })
    }

    @Test
    fun `one row per agent and mandate`() {
        TenantContext.set(TENANT_ID)
        transactionTemplate.execute {
            dao.save(AgentConversationEntity(agentId = 20, mandateId = 1, subject = "s"))
        }

        assertFailsWith<DataIntegrityViolationException> {
            transactionTemplate.execute {
                dao.save(AgentConversationEntity(agentId = 20, mandateId = 1, subject = "other"))
            }
        }
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=AgentConversationRepositoryTest`
Expected: compilation failure — the entity, the repository and `V28_0` do not exist.

- [ ] **Step 3: Add the migration, the entity and the repository**

`V28_0__agent-conversation.sql`:

```sql
CREATE TABLE T_AGENT_CONVERSATION(
  id                BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id         BIGINT NOT NULL,
  agent_id          BIGINT NOT NULL,
  mandate_id        BIGINT NOT NULL,
  subject           VARCHAR(255) NOT NULL,
  message_id        VARCHAR(255) DEFAULT NULL,
  created_at        DATETIME NOT NULL DEFAULT NOW(),
  modified_at       DATETIME NOT NULL DEFAULT NOW() ON UPDATE NOW(),

  -- One conversation per agent and mandate: two agents offered the same mandate have one row each
  UNIQUE (agent_id, mandate_id),

  CONSTRAINT FK_AGENT_CONVERSATION_agent FOREIGN KEY(agent_id) REFERENCES T_AGENT(id),
  CONSTRAINT FK_AGENT_CONVERSATION_mandate FOREIGN KEY(mandate_id) REFERENCES T_MANDATE(id),
  CONSTRAINT FK_AGENT_CONVERSATION_tenant FOREIGN KEY(tenant_id) REFERENCES T_TENANT(id),
  PRIMARY KEY(id)
) ENGINE = InnoDB;
```

`AgentConversationEntity`, in `mandate/server/domain`, modelled on `MandateEntity`'s conversation fields and `AgentTelegramEntity`'s row:

```kotlin
@Entity
@Table(name = "T_AGENT_CONVERSATION")
data class AgentConversationEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current tenant
    @TenantId
    val tenantId: Long? = null,

    val agentId: Long = -1,
    val mandateId: Long = -1,

    /** The subject of the agent's e-mail conversation about the mandate, built at the first send and kept. */
    val subject: String = "",

    /**
     * The Message-ID the relay assigned the conversation's first message, captured from its 250 reply and kept:
     * every later e-mail references it. Null when the relay named none (Mailpit / GreenMail) or until the first send
     * is recorded; the pinned `agent-<tenant>-<agent>-<mandate>@<domain>` is then the fallback.
     */
    val messageId: String? = null,

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
)
```

`AgentConversationRepository`, in `mandate/server/dao`:

```kotlin
interface AgentConversationRepository : CrudRepository<AgentConversationEntity, Long> {
    fun findByAgentIdAndMandateId(agentId: Long, mandateId: Long): AgentConversationEntity?

    /**
     * Stores the id the relay assigned the conversation's first message once. A bulk update on purpose: it skips any
     * version check and is atomic; 0 when another e-mail recorded one first, which is then the root to use.
     */
    @Transactional
    @Modifying
    @Query(
        "UPDATE AgentConversationEntity c SET c.messageId = :messageId " +
            "WHERE c.agentId = :agentId AND c.mandateId = :mandateId AND c.messageId IS NULL",
    )
    fun markMessageId(agentId: Long, mandateId: Long, messageId: String): Int
}
```

Add to `clean.sql`, after `DELETE FROM T_ASSIGNMENT;` and before `DELETE FROM T_MANDATE_DOCUMENT_PAGE;`:

```sql
DELETE FROM T_AGENT_CONVERSATION;
```

(`T_AGENT` is deleted later, after `T_MANDATE`; the new table references both.)

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=AgentConversationRepositoryTest`
Expected: PASS. If `another tenant's conversation is never read nor written` fails, stop and report: Hibernate must apply the `@TenantId` filter to the bulk update — do not add a hand-written tenant predicate.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/resources/db/migration/common/V28_0__agent-conversation.sql \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/domain/AgentConversationEntity.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/dao/AgentConversationRepository.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/dao/AgentConversationRepositoryTest.kt \
        modules/ndopify-server/src/test/resources/db/test/clean.sql
git commit -m "feat(server): store an agent's conversation about a mandate" -m "Refs #422"
```

### Task 2: The subject's wording and the conversation service

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateMailLabels.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AgentConversationService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AgentConversationServiceTest.kt` (new)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AgentConversationServiceCommitTest.kt` (new)

**Interfaces:**
- Consumes: `AgentConversationRepository.findByAgentIdAndMandateId` / `markMessageId` (Task 1), `MandateRepository.findByIdForUpdate(id: Long): MandateEntity?`, `CustomerService.findByIdOrNull(id: Long): CustomerEntity?`, `TenantService.findByIdOrNull(id: Long): TenantEntity?`, `MailService.fromDomain`.
- Produces: `data class AgentConversation(subject: String, messageId: String, inReplyTo: String?, references: List<String>)` (ids without angle brackets);
  `AgentConversationService.of(agentId: Long, mandateId: Long): AgentConversation` (opens or continues, in its own `REQUIRES_NEW` transaction);
  `AgentConversationService.recordRoot(agentId: Long, mandateId: Long, messageId: String?)` (writes once, its own `REQUIRES_NEW` transaction);
  `MandateMailLabels.agentConversationSubject(mandate: MandateEntity, customerName: String, tenantName: String): String`.

- [ ] **Step 1: Write the failing service tests**

New `AgentConversationServiceTest`:

```kotlin
package com.wutsi.ndopify.mandate.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.server.dao.AgentConversationRepository
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.AgentConversationEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentConversationServiceTest {
    private val dao = mock<AgentConversationRepository>()
    private val mandateDao = mock<MandateRepository>()
    private val customerService = mock<CustomerService>()
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val service = AgentConversationService(dao, mandateDao, customerService, tenantService, mailService)

    private val mandate = MandateEntity(
        id = 12L,
        tenantId = 1L,
        customerId = 10L,
        mandateType = MandateType.SEARCH,
        listingType = ListingType.RENTAL,
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(firstName = "Ray", lastName = "Sponsible"),
    )

    @BeforeTest
    fun setUp() {
        doReturn(mandate).whenever(mandateDao).findByIdForUpdate(12L)
        doReturn(customer).whenever(customerService).findByIdOrNull(10L)
        doReturn(TenantEntity(id = 1L, name = "Ndopify")).whenever(tenantService).findByIdOrNull(1L)
        doReturn("wutsi.com").whenever(mailService).fromDomain
        doAnswer { invocation ->
            val row = invocation.arguments[0] as AgentConversationEntity
            row.copy(id = 1L, tenantId = 1L)
        }.whenever(dao).save(any())
    }

    @Test
    fun `the first e-mail carries the root id and the built subject`() {
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        val conversation = service.of(20L, 12L)

        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 12", conversation.subject)
        assertEquals("agent-1-20-12@wutsi.com", conversation.messageId)
        assertNull(conversation.inReplyTo)
        assertEquals(emptyList(), conversation.references)
    }

    @Test
    fun `a stored subject is never rebuilt`() {
        doReturn(
            AgentConversationEntity(
                id = 1L,
                tenantId = 1L,
                agentId = 20L,
                mandateId = 12L,
                subject = "Ndopify: Votre mandat de location - Alice Martin - Mandat 12",
            ),
        ).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        // The mandate's customer, type and place changed since the first e-mail: the stored subject wins
        val conversation = service.of(20L, 12L)

        assertEquals("Ndopify: Votre mandat de location - Alice Martin - Mandat 12", conversation.subject)
        assertEquals("agent-1-20-12@wutsi.com", conversation.inReplyTo)
        assertEquals(listOf("agent-1-20-12@wutsi.com"), conversation.references)
        assertTrue(conversation.messageId.startsWith("agent-1-20-12-"))
        assertTrue(conversation.messageId.endsWith("@wutsi.com"))
        verify(dao, never()).save(any())
    }

    @Test
    fun `a captured SES id is the continuation's root`() {
        doReturn(
            AgentConversationEntity(
                id = 1L,
                tenantId = 1L,
                agentId = 20L,
                mandateId = 12L,
                subject = "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 12",
                messageId = "0101-abc@email.amazonses.com",
            ),
        ).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        val conversation = service.of(20L, 12L)

        assertEquals("0101-abc@email.amazonses.com", conversation.inReplyTo)
        assertEquals(listOf("0101-abc@email.amazonses.com"), conversation.references)
    }

    @Test
    fun `a second call follows the stored row`() {
        doReturn(
            null,
            AgentConversationEntity(
                id = 1L,
                tenantId = 1L,
                agentId = 20L,
                mandateId = 12L,
                subject = "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 12",
            ),
        ).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        val first = service.of(20L, 12L)
        val second = service.of(20L, 12L)

        assertEquals("agent-1-20-12@wutsi.com", first.messageId)
        assertNull(first.inReplyTo)
        assertEquals("agent-1-20-12@wutsi.com", second.inReplyTo)
    }

    @Test
    fun `a listing mandate names the sale`() {
        doReturn(mandate.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE))
            .whenever(mandateDao).findByIdForUpdate(12L)
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        service.of(20L, 12L)

        val row = argumentCaptor<AgentConversationEntity>()
        verify(dao).save(row.capture())
        assertEquals("Ndopify: Votre mandat de vente - Ray Sponsible - Mandat 12", row.firstValue.subject)
    }

    @Test
    fun `a listing mandate names the rental`() {
        doReturn(mandate.copy(mandateType = MandateType.LISTING, listingType = ListingType.RENTAL))
            .whenever(mandateDao).findByIdForUpdate(12L)
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 12L)

        service.of(20L, 12L)

        val row = argumentCaptor<AgentConversationEntity>()
        verify(dao).save(row.capture())
        assertEquals("Ndopify: Votre mandat de location - Ray Sponsible - Mandat 12", row.firstValue.subject)
    }

    @Test
    fun `two agents offered one mandate have two roots`() {
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(any(), any())

        val first = service.of(20L, 12L)
        val second = service.of(30L, 12L)

        // The wording is the mandate's, so both texts match; the rows and the roots are distinct
        assertEquals(first.subject, second.subject)
        assertEquals("agent-1-20-12@wutsi.com", first.messageId)
        assertEquals("agent-1-30-12@wutsi.com", second.messageId)
        verify(dao, times(2)).save(any())
    }

    @Test
    fun `two mandates of one agent have two subjects`() {
        val other = mandate.copy(id = 13L)
        doReturn(mandate).whenever(mandateDao).findByIdForUpdate(12L)
        doReturn(other).whenever(mandateDao).findByIdForUpdate(13L)
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 12L)
        doReturn(null).whenever(dao).findByAgentIdAndMandateId(20L, 13L)

        val first = service.of(20L, 12L)
        val second = service.of(20L, 13L)

        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 12", first.subject)
        assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 13", second.subject)
    }

    @Test
    fun `the server id is recorded once, and never for a null id`() {
        service.recordRoot(20L, 12L, "0101-abc@email.amazonses.com")
        service.recordRoot(20L, 12L, null)

        verify(dao).markMessageId(20L, 12L, "0101-abc@email.amazonses.com")
        verify(dao, times(1)).markMessageId(any(), any(), any())
    }
}
```

New `AgentConversationServiceCommitTest`, mirroring `MandateConversationServiceCommitTest` and using the same fixture:

```kotlin
package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.TenantAwareEndpointIntegrationTest
import com.wutsi.ndopify.mandate.server.dao.AgentConversationRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.jdbc.Sql
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW
import org.springframework.transaction.support.TransactionTemplate
import kotlin.test.Test
import kotlin.test.assertEquals

@Sql(scripts = ["/db/test/clean.sql", "/db/test/mandate/AcceptAssignmentEndpoint.sql"])
class AgentConversationServiceCommitTest : TenantAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var service: AgentConversationService

    @Autowired
    private lateinit var dao: AgentConversationRepository

    @Autowired
    private lateinit var transactionManager: PlatformTransactionManager

    @Test
    fun `the conversation is committed before the e-mail is sent`() {
        val outer = TransactionTemplate(transactionManager)
        val other = TransactionTemplate(transactionManager).apply { propagationBehavior = PROPAGATION_REQUIRES_NEW }

        outer.executeWithoutResult {
            val conversation = service.of(20L, 1L)

            assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", conversation.subject)
            // The caller's transaction is still open: only a row committed by of() is readable from another one
            assertEquals(
                "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
                other.execute { dao.findByAgentIdAndMandateId(20L, 1L)?.subject },
            )
        }
    }

    @Test
    fun `the captured root is committed independently of the caller`() {
        service.of(20L, 1L)
        val outer = TransactionTemplate(transactionManager)
        val other = TransactionTemplate(transactionManager).apply { propagationBehavior = PROPAGATION_REQUIRES_NEW }

        outer.executeWithoutResult {
            service.recordRoot(20L, 1L, "0101-abc@email.amazonses.com")

            assertEquals(
                "0101-abc@email.amazonses.com",
                other.execute { dao.findByAgentIdAndMandateId(20L, 1L)?.messageId },
            )
        }
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='AgentConversationServiceTest,AgentConversationServiceCommitTest'`
Expected: compilation failure — the service, `AgentConversation` and `agentConversationSubject` do not exist.

- [ ] **Step 3: Write the subject wording**

In `MandateMailLabels`, next to `conversationSubject`:

```kotlin
// The subject of an agent's conversation about a mandate, fixed at the first e-mail and stored: the customer the
// mandate serves, the tenant's name and the mandate number. The product owner approved the customer's name here
// (PRIV-13 deviation, 2026-11-29): the recipient is the mandate's own agent.
// Ex: "Ndopify: Votre mandat de recherche - Kim Possible - Mandat 12", "Ndopify: Votre mandat de location - …"
fun agentConversationSubject(mandate: MandateEntity, customerName: String, tenantName: String): String {
    val kind = if (mandate.mandateType == MandateType.LISTING) listingType(mandate).lowercase() else "recherche"
    return "$tenantName: Votre mandat de $kind - $customerName - Mandat ${mandate.id}"
}
```

`listingType(mandate)` is already "Vente" for a SALE LISTING and "Location" for every other LISTING, so the LISTING variants come from it without a second mapping.

- [ ] **Step 4: Write the service**

`AgentConversationService`, in `mandate/server/service`, beside `MandateConversationService`:

```kotlin
/** One agent's conversation about one mandate: its fixed subject and this message's threading ids (no angle brackets). */
data class AgentConversation(
    val subject: String,
    val messageId: String,
    /** Null on the conversation's first message. */
    val inReplyTo: String?,
    /** Empty on the conversation's first message. */
    val references: List<String>,
)

/**
 * Opens (or continues) an agent's e-mail conversation about a mandate. The first e-mail actually sent stores the
 * conversation's subject (`T_AGENT_CONVERSATION`) and carries the pinned root id `agent-<tenant>-<agent>-<mandate>@<domain>`;
 * every later one keeps that subject and answers the recorded `Message-ID` (the id the relay assigned the first
 * message) or the pinned root when none was captured. One row per (agent, mandate): two agents offered the same
 * mandate have two conversations, and one agent following two customers has two.
 *
 * `of` locks the mandate row: it is the only first-message creation point, and the lock serializes two e-mails racing
 * for the same mandate; the unique (agent_id, mandate_id) key is the backstop. The mail itself is sent by the caller
 * after `of` returns, so no SMTP call is made under the lock. Runs in its own transaction so the subject is committed
 * before the message reaches an inbox.
 */
@Service
class AgentConversationService(
    private val dao: AgentConversationRepository,
    private val mandateDao: MandateRepository,
    private val customerService: CustomerService,
    private val tenantService: TenantService,
    private val mailService: MailService,
) {
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun of(agentId: Long, mandateId: Long): AgentConversation {
        val mandate = mandateDao.findByIdForUpdate(mandateId)
            ?: throw IllegalStateException("Mandate#$mandateId not found")
        dao.findByAgentIdAndMandateId(agentId, mandateId)?.let { return continueFrom(it) }

        val customer = customerService.findByIdOrNull(mandate.customerId)
            ?: throw IllegalStateException("Customer#${mandate.customerId} not found")
        val tenant = tenantService.findByIdOrNull(mandate.tenantId!!)
            ?: throw IllegalStateException("Tenant#${mandate.tenantId} not found")
        val subject = MandateMailLabels.agentConversationSubject(mandate, customer.party.fullName(), tenant.name)
        val saved = dao.save(
            AgentConversationEntity(
                agentId = agentId,
                mandateId = mandateId,
                subject = subject,
            ),
        )
        return root(saved, mandate.tenantId!!)
    }

    /**
     * Stores the id the relay assigned the conversation's first message, once. `null` (a relay that named none) writes
     * nothing. Runs in its own transaction on purpose: the message may already be in the agent's inbox, so the caller's
     * later rollback must not erase the root the next messages will reference. A lost race leaves the first recorded id
     * in place (CAS).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun recordRoot(agentId: Long, mandateId: Long, messageId: String?) {
        if (messageId == null) return
        dao.markMessageId(agentId, mandateId, messageId)
    }

    private fun root(row: AgentConversationEntity, tenantId: Long) = AgentConversation(
        subject = row.subject,
        messageId = pinned(tenantId, row.agentId, row.mandateId),
        inReplyTo = null,
        references = emptyList(),
    )

    private fun continueFrom(row: AgentConversationEntity): AgentConversation {
        val tenantId = row.tenantId ?: throw IllegalStateException("AgentConversation#${row.id} has no tenant")
        val root = row.messageId ?: pinned(tenantId, row.agentId, row.mandateId)
        return AgentConversation(
            subject = row.subject,
            messageId = "agent-$tenantId-${row.agentId}-${row.mandateId}-${UUID.randomUUID()}@${mailService.fromDomain}",
            inReplyTo = root,
            references = listOf(root),
        )
    }

    private fun pinned(tenantId: Long, agentId: Long, mandateId: Long) =
        "agent-$tenantId-$agentId-$mandateId@${mailService.fromDomain}"
}
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='AgentConversationServiceTest,AgentConversationServiceCommitTest'`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateMailLabels.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/AgentConversationService.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AgentConversationServiceTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/AgentConversationServiceCommitTest.kt
git commit -m "feat(server): open an agent's conversation about a mandate" -m "Refs #422"
```

### Task 3: The mandate offer and approval e-mails

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateApprovedMailet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailetTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateApprovedMailetTest.kt`

**Interfaces:**
- Consumes: `AgentConversationService.of(agentId, mandateId)` and `recordRoot` (Task 2).
- Produces: both mailets take `conversationService: AgentConversationService` as their **last** constructor parameter; the agent `Email` carries `conversation.subject` / `messageId` / `inReplyTo` / `references`; both remove their `SUBJECT` constant and its `{{tenant_name}}` / `{{place}}` / `{{city}}` replacement. `MandateOfferMailet` keys on `agent.id!!` and `assignment.mandate.id!!`; `MandateApprovedMailet` on `agent.id!!` and `mandate.id!!`.

- [ ] **Step 1: Write the failing tests**

In both test classes, add the mocked `conversationService`, pass it as the last constructor argument, and stub a **default** conversation for `of(any(), any())` in `@BeforeTest` so every existing test keeps its body assertions (some build their own assignment/mandate). Then override the exact key in the two new tests and assert the captured `Email`:

```kotlin
private val conversationService = mock<AgentConversationService>()

// in @BeforeTest: the default for the existing body/context tests
doReturn(
    AgentConversation(
        "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
        "agent-1-20-1@wutsi.com",
        null,
        emptyList(),
    ),
).whenever(conversationService).of(any(), any())
doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())

// in the first-message test, override the exact key of its own fixture
doReturn(AgentConversation("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", "agent-1-20-1@wutsi.com", null, emptyList()))
    .whenever(conversationService).of(20L, 1L)

@Test
fun `the offer opens the agent's conversation`() {
    mailet.send(assignment, agent)

    val email = argumentCaptor<Email>()
    verify(mailService).send(email.capture())
    assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", email.firstValue.subject)
    assertEquals("agent-1-20-1@wutsi.com", email.firstValue.messageId)
    assertNull(email.firstValue.inReplyTo)
    assertEquals(emptyList(), email.firstValue.references)
    verify(conversationService).recordRoot(20L, 1L, "0101-abc@email.amazonses.com")
}

@Test
fun `a later offer e-mail continues the conversation`() {
    doReturn(
        AgentConversation(
            "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
            "agent-1-20-1-6f0f@wutsi.com",
            "0101-abc@email.amazonses.com",
            listOf("0101-abc@email.amazonses.com"),
        ),
    ).whenever(conversationService).of(20L, 1L)

    mailet.send(assignment, agent)

    val email = argumentCaptor<Email>()
    verify(mailService).send(email.capture())
    assertEquals("agent-1-20-1-6f0f@wutsi.com", email.firstValue.messageId)
    assertEquals("0101-abc@email.amazonses.com", email.firstValue.inReplyTo)
    assertEquals(listOf("0101-abc@email.amazonses.com"), email.firstValue.references)
    verify(conversationService, never()).recordRoot(any(), any(), any())
}
```

For `MandateApprovedMailetTest` the second test uses the same shape with its own invocation (`mailet.send(mandate, contract, customer, agent)`); the stubbed subject is the same mandate's. Delete the old subject assertions (`Ndopify: Un nouveau mandat vous est proposé à …, Ndopify: Votre mandat à … est approuvé`) and keep every template-context assertion; the body's context is unchanged.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='MandateOfferMailetTest,MandateApprovedMailetTest'`
Expected: compilation failure — no `conversationService` parameter.

- [ ] **Step 3: Use the conversation**

`MandateOfferMailet.send`, after `val mandate = assignment.mandate` and `val tenant`:

```kotlin
val conversation = conversationService.of(agent.id!!, mandate.id!!)
val sentMessageId = mailService.send(
    Email(
        recipient = Receipient(email = party.email, displayName = fullName),
        subject = conversation.subject,
        messageId = conversation.messageId,
        inReplyTo = conversation.inReplyTo,
        references = conversation.references,
        body = mailBodyResolver.resolve(/* unchanged */),
    ),
)
if (conversation.inReplyTo == null) {
    conversationService.recordRoot(agent.id!!, mandate.id!!, sentMessageId)
}
```

Remove `SUBJECT` and its replacement chain. Apply the same shape to `MandateApprovedMailet.send(mandate, contract, customer, agent)`, keying on `agent.id!!` / `mandate.id!!`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='MandateOfferMailetTest,MandateApprovedMailetTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailet.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateApprovedMailet.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateOfferMailetTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateApprovedMailetTest.kt
git commit -m "feat(server): thread the mandate offer and approval e-mails" -m "Refs #422"
```

### Task 4: The match interest, answer and visit nudge e-mails

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/MatchAnsweredMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/MatchVisitAgentNudgeMailet.kt`
- Test: the three matching `*MailetTest.kt` in `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail/`

**Interfaces:**
- Consumes: `AgentConversationService` (Task 2).
- Produces: all three take `conversationService` as their **last** constructor parameter and set the agent `Email`'s subject and three thread fields; they remove `MatchInterestMailet.SUBJECT`, `MatchAnsweredMailet.SUBJECT_ACCEPTED` / `SUBJECT_REJECTED` and `MatchVisitAgentNudgeMailet.SUBJECT`. `MatchInterestMailet` keys on `agent.id!!` / `mandate.id!!`; the other two on `agent.id!!` / `match.mandate.id!!`.

- [ ] **Step 1: Write the failing tests**

Add the mocked service with the default `of(any(), any())` stub from Task 3 to each `@BeforeTest`, then the same two tests, with the class's own invocation and mandate key (`MatchInterestMailetTest`: `mailet.send(agent, customer, mandate, listing)`, key `20L, 1L`; `MatchAnsweredMailetTest`: `mailet.send(match, customer, agent)`, key `20L, 1L`; `MatchVisitAgentNudgeMailetTest`: `mailet.send(match, customer, agent)`, key `20L, 1L`). Stub `AgentConversation("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", "agent-1-20-1@wutsi.com", null, emptyList())`; assert the subject/headers and `recordRoot(20L, 1L, "0101-abc@email.amazonses.com")`; the continuation test asserts `never()` on `recordRoot`.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='MatchInterestMailetTest,MatchAnsweredMailetTest,MatchVisitAgentNudgeMailetTest'`
Expected: compilation failure — no `conversationService` parameter.

- [ ] **Step 3: Use the conversation**

In each `send`, before the `Email`, compute `val conversation = conversationService.of(agent.id!!, <mandate>.id!!)`, set `subject = conversation.subject` and the three header fields, capture `val sentMessageId = mailService.send(Email(…))`, and `if (conversation.inReplyTo == null) conversationService.recordRoot(agent.id!!, <mandate>.id!!, sentMessageId)`. Delete the removed subject constants and their replacements; the template contexts are unchanged.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='MatchInterestMailetTest,MatchAnsweredMailetTest,MatchVisitAgentNudgeMailetTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/MatchInterestMailet.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/MatchAnsweredMailet.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mail/MatchVisitAgentNudgeMailet.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/mail
git commit -m "feat(server): thread the match interest, answer and nudge e-mails" -m "Refs #422"
```

### Task 5: The visit request and feedback e-mails

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitRequestedMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitFeedbackMailet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitRequestedMailetTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitFeedbackMailetTest.kt`

**Interfaces:**
- Consumes: `AgentConversationService` (Task 2); the visit carries `visit.mandateId`, the recipient is `agent.id`.
- Produces: both take `conversationService` as their **last** constructor parameter and set the agent `Email`'s subject and three thread fields; both remove their `SUBJECT` constant. Key: `agent.id!!` / `visit.mandateId`.

- [ ] **Step 1: Write the failing tests**

Add the mocked service with the default `of(any(), any())` stub to each `@BeforeTest`, then the Task 3 pair, using `visit.mandateId` (the existing fixture's value) and `agent.id`. Assert the conversation subject/headers and `recordRoot(agent.id, visit.mandateId, "0101-abc@email.amazonses.com")`; the continuation test asserts `never()` on `recordRoot`. Delete the old subject assertions.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='VisitRequestedMailetTest,VisitFeedbackMailetTest'`
Expected: compilation failure — no `conversationService` parameter.

- [ ] **Step 3: Use the conversation**

As in Task 4, keying on `agent.id!!` and `visit.mandateId`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='VisitRequestedMailetTest,VisitFeedbackMailetTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitRequestedMailet.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitFeedbackMailet.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitRequestedMailetTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitFeedbackMailetTest.kt
git commit -m "feat(server): thread the visit request and feedback e-mails" -m "Refs #422"
```

### Task 6: The visit confirmation and reminder, agent copies only

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitConfirmedMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitReminderMailet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitConfirmedMailetTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitReminderMailetTest.kt`

**Interfaces:**
- Consumes: `MandateConversationService` (already injected, customer copy) and `AgentConversationService` (Task 2).
- Produces: both take `agentConversationService` as their **last** constructor parameter. The customer copy keeps `conversationService.of(visit.mandateId)` and its headers; the agent copy uses `agentConversationService.of(agent.id!!, visit.mandateId)` and records its root after the agent send. `SUBJECT_AGENT` is removed from both.

- [ ] **Step 1: Write the failing tests**

Add the mocked `agentConversationService` with the default `of(any(), any())` stub from Task 3 to each `@BeforeTest`; the existing customer-copy test then stays unchanged (same `MandateConversation` stub and assertions). Add one agent-copy test per class:

```kotlin
@Test
fun `the agent's copy opens its own conversation`() {
    doReturn(
        AgentConversation(
            "Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1",
            "agent-1-20-1@wutsi.com",
            null,
            emptyList(),
        ),
    ).whenever(agentConversationService).of(20L, 1L)
    doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())

    mailet.send(visit, customer, agent, listing) // sendCustomer(…) / sendAgent(…) in VisitReminderMailetTest

    val agentEmail = argumentCaptor<Email>()
    verify(mailService, times(2)).send(agentEmail.capture())
    val email = agentEmail.secondValue // the agent's copy; the first is the customer's
    assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", email.subject)
    assertEquals("agent-1-20-1@wutsi.com", email.messageId)
    assertNull(email.inReplyTo)
    assertEquals(emptyList(), email.references)
    verify(agentConversationService).recordRoot(20L, 1L, "0101-abc@email.amazonses.com")
}
```

Adapt the captor selection to the existing test's order (`VisitConfirmedMailet` sends customer then agent; `VisitReminderMailet` has `sendCustomer` and `sendAgent` as separate entry points, so call `sendAgent` and capture the single send). Add a continuation case (`inReplyTo = "0101-abc@email.amazonses.com"`) asserting `never()` on `recordRoot`. Keep every customer-copy assertion, including `conversationService`'s subject and headers.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='VisitConfirmedMailetTest,VisitReminderMailetTest'`
Expected: compilation failure — no `agentConversationService` parameter.

- [ ] **Step 3: Use the agent conversation on the agent copy only**

`VisitConfirmedMailet.send`: after the customer send and its `recordRoot`, compute `val agentConversation = agentConversationService.of(agent.id!!, visit.mandateId)`, use it on the agent `Email` (`subject`, `messageId`, `inReplyTo`, `references`), capture the agent send's return, and `if (agentConversation.inReplyTo == null) agentConversationService.recordRoot(agent.id!!, visit.mandateId, sentMessageId)`. `VisitReminderMailet.sendAgent` does the same; `sendCustomer` is untouched.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='VisitConfirmedMailetTest,VisitReminderMailetTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitConfirmedMailet.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitReminderMailet.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitConfirmedMailetTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitReminderMailetTest.kt
git commit -m "feat(server): thread the visit confirmation and reminder for the agent" -m "Refs #422"
```

### Task 7: The expired and no-show visits, agent copies only

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitExpiredMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitNoShowMailet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitExpiredMailetTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitNoShowMailetTest.kt`

**Interfaces:**
- Consumes: `MandateConversationService` (customer copy) and `AgentConversationService` (Task 2).
- Produces: both take `agentConversationService` last; the customer copy keeps #323's conversation; the agent copy uses `agentConversationService.of(agent.id!!, visit.mandateId)`. `VisitNoShowMailet` opens the agent conversation **only inside** the `if (visit.noShowParty == VisitParty.AGENT)` block, so a customer-caused no-show opens nothing. Both remove `SUBJECT_AGENT`.

- [ ] **Step 1: Write the failing tests**

As Task 6: add the mocked `agentConversationService` with the default `of(any(), any())` stub to `@BeforeTest`, keep the customer-copy assertions, and add an agent-copy test for `VisitExpiredMailet` (both copies sent) and for `VisitNoShowMailet`'s `noShowParty = AGENT` case. Add a `noShowParty = CUSTOMER` test asserting `verify(agentConversationService, never()).of(any(), any())` and no agent e-mail. Add the continuation case asserting `never()` on `recordRoot`.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='VisitExpiredMailetTest,VisitNoShowMailetTest'`
Expected: compilation failure — no `agentConversationService` parameter.

- [ ] **Step 3: Use the agent conversation on the agent copy only**

`VisitExpiredMailet`: after the customer send, compute the agent conversation, set the agent `Email`'s fields, record the root when first. `VisitNoShowMailet`: compute it only just before the agent `Email` inside the `AGENT` branch, then record. The customer copies are untouched.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='VisitExpiredMailetTest,VisitNoShowMailetTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitExpiredMailet.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitNoShowMailet.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitExpiredMailetTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitNoShowMailetTest.kt
git commit -m "feat(server): thread the expired and no-show visits for the agent" -m "Refs #422"
```

### Task 8: The cancelled visit, agent copy only

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCancelledMailet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCancelledMailetTest.kt`

**Interfaces:**
- Consumes: `MandateConversationService` (customer copy) and `AgentConversationService` (Task 2).
- Produces: `VisitCancelledMailet` takes `agentConversationService` last. Its private `send` gains `agentConversation: AgentConversation? = null`, returns `String?` (the sent id), and uses `conversation?.subject ?: agentConversation?.subject` + the matching header values; `sendToCustomer` records the customer root, `sendToAgent` records the agent root. `SUBJECT_AGENT` is removed.

- [ ] **Step 1: Write the failing tests**

Add the mocked `agentConversationService` with the default `of(any(), any())` stub to `@BeforeTest`; keep the existing customer/agent cases. Add:
- `the agent's copy opens its own conversation`: `sendToAgent(...)` with `agentConversationService.of(20L, 1L)` stubbed as a first message; assert the agent `Email`'s subject/headers and `recordRoot(20L, 1L, "0101-…")`.
- `a later agent cancellation continues the conversation`: stub a continuation; assert the subject/headers and `never()` on `recordRoot`.
- `the customer's copy keeps its conversation`: the existing customer case asserts `conversationService`'s subject/headers and the customer `recordRoot`, with `agentConversationService` never called.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=VisitCancelledMailetTest`
Expected: compilation failure — no `agentConversationService` parameter.

- [ ] **Step 3: Refactor the private send and thread the agent copy**

Change the private `send` signature to `private fun send(..., conversation: MandateConversation?, agentConversation: AgentConversation? = null): String?`; use `conversation?.subject ?: agentConversation?.subject ?: error("no conversation")` (both paths always pass one), the matching `messageId` / `inReplyTo` / `references`, and `return mailService.send(Email(…))`. `sendToCustomer` keeps passing `conversation = conversationService.of(visit.mandateId)` and records the customer root after the send; `sendToAgent` passes `agentConversation = agentConversationService.of(agent.id!!, visit.mandateId)` and records the agent root. Remove `SUBJECT_AGENT`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=VisitCancelledMailetTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCancelledMailet.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/VisitCancelledMailetTest.kt
git commit -m "feat(server): thread the cancelled visit for the agent" -m "Refs #422"
```

### Task 9: The co-brokerage visit, on the listing's mandate

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/CoBrokerageVisitMailet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/CoBrokerageVisitMailetTest.kt`

**Interfaces:**
- Consumes: `AgentConversationService` (Task 2).
- Produces: `CoBrokerageVisitMailet` takes `conversationService` last; the four entry points (`sendConfirmed` / `sendReminder` / `sendCancelled` / `sendNoShow`) use `conversationService.of(listing.agent.id!!, listing.mandate.id!!)` — the **recipient** B and the **listing's** mandate, never the visiting agent or the search mandate. All four `SUBJECT_*` constants are removed.

- [ ] **Step 1: Write the failing tests**

Add the mocked service with the default `of(any(), any())` stub to `@BeforeTest`. In the test, set the listing's mandate to a LISTING mandate (e.g. `mandate = MandateEntity(id = 11L, customerId = 11L, mandateType = MandateType.LISTING, listingType = ListingType.RENTAL)`). Add one test per entry point:

```kotlin
@Test
fun `the listing agent's copy opens its own conversation`() {
    doReturn(
        AgentConversation(
            "Ndopify: Votre mandat de location - Alice Martin - Mandat 11",
            "agent-1-30-11@wutsi.com",
            null,
            emptyList(),
        ),
    ).whenever(conversationService).of(30L, 11L)
    doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())

    mailet.sendConfirmed(visit, listing, searchAgent)

    val email = email("john.doe@gmail.com")
    assertEquals("Ndopify: Votre mandat de location - Alice Martin - Mandat 11", email.subject)
    assertEquals("agent-1-30-11@wutsi.com", email.messageId)
    assertNull(email.inReplyTo)
    assertEquals(emptyList(), email.references)
    verify(conversationService).recordRoot(30L, 11L, "0101-abc@email.amazonses.com")
}
```

Repeat for `sendReminder`, `sendCancelled` and `sendNoShow` (one test each is enough; the key is the same), and add one continuation case asserting `never()` on `recordRoot`. Keep every existing recipient/sender/body/context assertion; replace the four old subject assertions.

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-server && mvn test -Dtest=CoBrokerageVisitMailetTest`
Expected: compilation failure — no `conversationService` parameter.

- [ ] **Step 3: Use the listing agent's conversation**

In the private `send`, compute `val conversation = conversationService.of(listing.agent.id!!, listing.mandate.id!!)`; set `subject = conversation.subject` and the three header fields on the `Email`; capture the send's return and `if (conversation.inReplyTo == null) conversationService.recordRoot(listing.agent.id!!, listing.mandate.id!!, sentMessageId)`. Remove the four subject constants. The recipient, sender and body stay exactly as they are.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-server && mvn test -Dtest=CoBrokerageVisitMailetTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/visit/server/mail/CoBrokerageVisitMailet.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/mail/CoBrokerageVisitMailetTest.kt
git commit -m "feat(server): thread the co-brokerage visit on the listing's mandate" -m "Refs #422"
```

### Task 10: The listing published and sent-back e-mails

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/mail/ListingPublishedMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/mail/ListingSentBackMailet.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/mail/ListingPublishedMailetTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/mail/ListingSentBackMailetTest.kt`

**Interfaces:**
- Consumes: `AgentConversationService` (Task 2).
- Produces: both take `conversationService` as their **last** constructor parameter, key on `agent.id!!` / `listing.mandate.id!!`, and set the agent `Email`'s subject and three thread fields; both remove `SUBJECT_AGENT`. `ListingPublishedMailet.SUBJECT_CUSTOMER` / `TEMPLATE_CUSTOMER` are kept (the customer copy is still not sent).

- [ ] **Step 1: Write the failing tests**

Add the mocked service with the default `of(any(), any())` stub to each `@BeforeTest`. In both tests, set the listing's mandate (e.g. `mandate = MandateEntity(id = 11L, customerId = 10L, mandateType = MandateType.LISTING, listingType = ListingType.RENTAL)`). Add the Task 3 pair: a first message (`subject = "Ndopify: Votre mandat de location - Ray Sponsible - Mandat 11"`, root `agent-1-20-11@wutsi.com`, `recordRoot(20L, 11L, "0101-…")`) and a continuation (`never()` on `recordRoot`). Replace the old `SUBJECT_AGENT` assertions.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='ListingPublishedMailetTest,ListingSentBackMailetTest'`
Expected: compilation failure — no `conversationService` parameter.

- [ ] **Step 3: Use the conversation**

`ListingPublishedMailet.send`: compute `val conversation = conversationService.of(agent.id!!, listing.mandate.id!!)` before the private send; pass it to the private `send`, which sets the subject/headers and records the root when first (return the sent id or record inside). `ListingSentBackMailet.send`: the same, around its `mailService.send`. The customer copy and templates are untouched.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='ListingPublishedMailetTest,ListingSentBackMailetTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/mail/ListingPublishedMailet.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/mail/ListingSentBackMailet.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/mail/ListingPublishedMailetTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/mail/ListingSentBackMailetTest.kt
git commit -m "feat(server): thread the listing published and sent-back e-mails" -m "Refs #422"
```

### Task 11: Pin the end-to-end flow and update every expectation

**Files:**
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/DispatchMandateEndpointTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/visit/server/endpoint/ScheduleVisitEndpointTest.kt`
- Modify (agent-subject expectations only): the in-scope endpoint and job tests under `src/test/kotlin/com/wutsi/ndopify/` — `contract/server/endpoint/SignContractEndpointTest.kt`, `listing/server/job/PublishListingsJobTest.kt`, `listing/server/job/SentBackListingsJobTest.kt`, `mandate/server/endpoint/CancelMandateVisitsEndpointTest.kt`, `match/server/job/NudgeAcceptedMatchesJobTest.kt`, `visit/server/endpoint/CreateVisitEndpointTest.kt`
- Test: the same classes (their endpoint tests are the proof).

**Interfaces:**
- Consumes: everything above, through the real services, async listeners and GreenMail.
- Produces: the proof that `V28_0` applies, the first agent e-mail is a root with the stored subject, the agent conversation row is stored, and every existing in-scope expectation matches the new subject.

- [ ] **Step 1: Pin the offer end to end**

In `DispatchMandateEndpointTest`'s `the agent is e-mailed the offer` (mandate 3, agent 30 John Doe, customer 10 Ray Sponsible, tenant Ndopify):

```kotlin
assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 3", messages[0].subject)
assertEquals("<agent-1-30-3@wutsi.com>", messages[0].getHeader("Message-ID")?.first())
assertNull(messages[0].getHeader("In-Reply-To")?.first(), "the offer opens the conversation")
assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 3", messages[0].getHeader("Thread-Topic")?.first())
```

Autowire `AgentConversationRepository` and assert its row for `(30, 3)` has that subject and a null `messageId` (GreenMail names no id). Add the same root assertions to `ScheduleVisitEndpointTest.schedule`'s agent message (mandate 1, agent 20, Ray Sponsible):

```kotlin
assertEquals("Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1", agentMessage.subject)
assertEquals("<agent-1-20-1@wutsi.com>", agentMessage.getHeader("Message-ID")?.first())
assertNull(agentMessage.getHeader("In-Reply-To")?.first())
```

- [ ] **Step 2: Run the two end-to-end tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='DispatchMandateEndpointTest,ScheduleVisitEndpointTest'`
Expected: FAIL on the old subject / missing row.

- [ ] **Step 3: Update every in-scope agent-subject expectation**

Replace each old agent subject with the conversation subject derived from that test's fixture (the service's wording is pinned in Task 2; read the fixture's mandate, customer and type — do not guess). The known values:

| Test | Mandate | Agent | Fixture customer | Subject |
|---|---|---|---|---|
| `DispatchMandateEndpointTest` | 3 | 30 | Ray Sponsible | `Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 3` |
| `ScheduleVisitEndpointTest` | 1 | 20 | Ray Sponsible | `Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1` |
| `CreateVisitEndpointTest` | 1 | 20 | Ray Sponsible | `Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1` |
| `NudgeAcceptedMatchesJobTest` | 1 | 20 | Ray Sponsible | `Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1` |
| `SignContractEndpointTest` | 1 | 20 | Ray Sponsible | `Ndopify: Votre mandat de recherche - Ray Sponsible - Mandat 1` |
| `PublishListingsJobTest` | 1 | 20 | Ray Sponsible | `Ndopify: Votre mandat de location - Ray Sponsible - Mandat 1` |
| `SentBackListingsJobTest` | 1, 2 | 20 | Ray Sponsible | `Ndopify: Votre mandat de location - Ray Sponsible - Mandat 1` / `Mandat 2` |
| `CancelMandateVisitsEndpointTest` | 11 (listing) | 30 | Secret Owner | `Ndopify: Votre mandat de location - Secret Owner - Mandat 11` |

`CreateMatchVisitEndpointTest`, `NoShowVisitEndpointTest`, `VisitJobsTest` and `RemindVisitsJobTest` assert only the *customer* subject (or no subject): they need no change — `Votre recherche : … · mandat 1` stays. If a fixture's customer is named differently, use that fixture's name.

- [ ] **Step 4: Confirm the untouched copies**

Run: `cd modules/ndopify-server && mvn test -Dtest='MailServiceTest,KycMailetTest,WelcomeMailetTest,OtpMailetTest,AgentTelegramLinkMailetTest,MatchNotificationMailetTest,CoBrokerageMatchMailetTest,ContractSignatureMailetTest,AssignmentOfferNotifierTest'`
Expected: PASS — none of these sends an agent conversation e-mail, and no builder was changed; `AssignmentOfferNotifierTest` still proves a linked agent gets Telegram and no mailet (therefore no conversation).

- [ ] **Step 5: Run the whole module**

Run: `cd modules/ndopify-server && mvn verify`
Expected: BUILD SUCCESS. If an endpoint/job test still asserts an old agent subject, update it to the conversation subject of its fixture (the service's wording is fixed); do not weaken the assertion.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify
git commit -m "test(server): pin the agent conversation end to end" -m "Refs #422"
```

### Task 12: Document the mechanism in the module instructions

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md`

**Interfaces:** none (documentation).

- [ ] **Step 1: Write the paragraph**

After the *Asynchronous e-mails* paragraph in `modules/ndopify-server/CLAUDE.md`, add:

```markdown
**E-mail conversations.** A mandate's customer e-mails share the mandate's conversation (`T_MANDATE.conversation_subject` /
`conversation_message_id`, `MandateConversationService`, #323/#341). An agent's e-mails about a mandate share one
conversation per (agent, mandate) (`T_AGENT_CONVERSATION`, `AgentConversationService`): the subject is stored at the
first e-mail actually sent — `<tenant>: Votre mandat de recherche|vente|location - <customer> - Mandat <id>` — and the
root is the `Message-ID` the relay assigned that first message, or the pinned
`agent-<tenant>-<agent>-<mandate>@<domain>` until it is captured. Both conversations are opened by the mailet that
sends the e-mail, never by a notifier or botlet, so a Telegram-only event opens nothing; the subject is never rebuilt.
The new-matches and co-brokerage match digests and the account e-mails (welcome, KYC, OTP, Telegram link) stay
standalone. The customer name in the agent subject is a product-owner-approved PRIV-13 deviation (2026-11-29).
```

- [ ] **Step 2: Verify the documentation and the module**

Run: `cd modules/ndopify-server && mvn verify`
Expected: BUILD SUCCESS (the docs change does not affect the build; this confirms the whole task set is green).

- [ ] **Step 3: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md
git commit -m "docs(server): document the agent's e-mail conversations" -m "Refs #422"
```

---

The story's last acceptance criterion (one conversation in Gmail, Outlook and Apple Mail) is not the implementer's: once deployed on TEST, a human sends an agent's mandate e-mails and confirms one conversation per (agent, mandate) in all three clients.
