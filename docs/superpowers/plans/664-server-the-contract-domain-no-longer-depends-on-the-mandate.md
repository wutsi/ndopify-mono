# The Contract Domain No Longer Depends on the Mandate Domain Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Invert the `contract` ↔ `mandate` dependency — the contract domain declares a narrow e-mail-context port that the mandate domain implements — and move `MandateService`'s contract orchestration into its own mandate-domain service, without changing a URL, a DTO, an error code or an e-mail.

**Architecture:** `contract/server/service/MandateMailProvider` is the port: it answers, per contract, the agent whose voice a mandate contract's customer e-mail takes and the customer conversation it joins, and it records the conversation's root. `mandate/server/service/MandateContractMailProvider` implements it over `MandateRepository`, `AgentService` and `MandateConversationService`. The two contract mailets and `ContractService` consume the port and stop importing `mandate.server`. In the same story, `mandate/server/service/MandateContractService` takes `MandateService.requestApproval`'s three-transaction flow and its private helpers, plus the contract `lock`/`cancel` seams, and `MandateEndpoints` calls it directly.

**Tech Stack:** Kotlin, Spring Boot (Spring MVC, Spring Data JPA, Hibernate multi-tenancy, Spring events), Maven, `kotlin.test`, mockito-kotlin, `@Sql` endpoint fixtures, GreenMail.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/664 — the enriched story body is the design of record (AC-1 … AC-9).

## Global Constraints

- **SOC-1, SOC-2, SOC-4** — `MandateContractService` has one concern: a mandate's contract, from creation to signature request. Keep the module's `endpoint/` → `service/` → `dao/` layering; the port lives with the contract services, its implementation with the mandate services.
- **DRY-1** — the conversation subject, its threading ids and the `mandate-*@<domain>` Message-ID stay in `MandateConversationService`; the port maps them, never copies that logic.
- **KISS-1, KISS-5** — no new dependency, framework, interface or configuration key; follow the existing upstream-declares / downstream-implements pattern of `CustomerMandateLookup` (`customer/server/service`) and `MandateCustomerLookup` (`mandate/server/service`).
- **YAGNI-1, YAGNI-2** — move what the story names, delete what the move leaves unused; no DTO, endpoint, field, flag or unrelated refactor travels with it.
- **TDD-2, TDD-6** — a refactor: the existing endpoint, mailet and service tests pin the behaviour before the change and must still pass after it, and the new seams get the tests of the code they replace. Report red → green for the new `MandateContractService` tests.
- **DOC-2, DOC-3** — KDoc moves with the methods; the mailets' KDocs name the port, and `MandateService` stops documenting a request-approval it no longer serves.
- **API-3, API-5** — no `ndopify-dto` change, no wire change; the server is one module, so there is no release boundary between the port's two sides.
- **TEN-1, TEN-2** — the port's queries are `MandateRepository`'s Hibernate-tenant-filtered ones, and the mailets run on the listener thread whose `TenantContext` the `ContractEventListener` already set; no hand-written tenant predicate.
- **PRIV-13** — the port hands back only the agent and conversation the e-mails already use; no personal data reaches a log or a second store.
- **BIND-1** — every mechanism this plan uses exists in the repository; invent none.

## Review Focus

- **A port that reads instead of opens.** `MandateConversationService.of` stores the subject and the pinned root in its own `REQUIRES_NEW` transaction. A "clean" `find` that returns stored fields without calling it never stores the subject, and the customer's thread splits. Pinned by `MandateContractMailProviderTest` (delegates to `MandateConversationService.of`) and by the mailet tests' `the first mandate e-mail records the relay's id`.
- **The signed-copy split drifting.** Only a signature-required party gets the agent's voice and the conversation; the agent party and a lease keep the platform copy. Pinned by `ContractSignedMailetTest`'s two copies and `a lease keeps the platform copy`.
- **The contract-before-mandate lock order lost in the move.** `cancel`, `update` and `updateCustomer` must lock or cancel the contract before locking the mandate, or a signature on one thread and a cancellation on the other deadlock. Pinned by the moved `MandateServiceTest` ordering tests and `MandateContractServiceTest.lock`.
- **A second copy of the orchestration.** `requestApproval` and its helpers must be deleted from `MandateService`, not delegated in part; two paths drift on the next change. Pinned by the compile (duplicate constructor parameters) and the Step-9 grep.
- **The mandate import surviving in a test-blind spot.** ktlint does not fail on unused imports, and a leftover `import com.wutsi.ndopify.mandate.server...` in `contract/server` would compile green. Pinned by the grep steps in Task 2 and Task 3.
- **A lease opening a conversation.** A lookup that opens a conversation before checking the mandate would store a subject for a lease's parties. Pinned by `MandateContractMailProviderTest.a contract without mandate has no context` and `ContractSignedMailetTest.a lease never opens a conversation`.

---

## File Structure

Created:

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/MandateMailProvider.kt` — the port's interface and its two data types.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractMailProvider.kt` — the mandate-side implementation.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractService.kt` — the mandate's contract orchestration.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractMailProviderTest.kt`
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractServiceTest.kt`

Modified:

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureMailet.kt`
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignedMailet.kt`
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt`
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt`
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureMailetTest.kt`
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignedMailetTest.kt`
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/ContractServiceTest.kt`
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt`

---

### Task 1: Declare the port and implement it in the mandate domain

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/MandateMailProvider.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractMailProvider.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractMailProviderTest.kt`

**Interfaces:**
- Consumes: `MandateRepository.findByContractId(contractId: String): MandateEntity?`, `MandateRepository.findIdByContractId(contractId: String): Long?`, `AgentService.findByIdOrNull(id: Long): AgentEntity?`, `MandateConversationService.of(mandateId: Long): MandateConversation`, `MandateConversationService.recordRoot(mandateId: Long, messageId: String?)`.
- Produces:
  - `interface MandateMailProvider { fun of(contractId: String): MandateMail?; fun recordRoot(contractId: String, messageId: String?) }`
  - `data class MandateMail(val agent: AgentEntity?, val conversation: ContractConversation)`
  - `data class ContractConversation(val subject: String, val messageId: String, val inReplyTo: String?, val references: List<String>)`
  - `@Service class MandateContractMailProvider(dao: MandateRepository, agentService: AgentService, conversationService: MandateConversationService) : MandateMailProvider`

- [ ] **Step 1: Write the failing test**

Create `MandateContractMailProviderTest.kt`:

```kotlin
package com.wutsi.ndopify.mandate.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The mandate side of the contract's e-mail port: the agent and the conversation of a mandate contract, or none. */
class MandateContractMailProviderTest {
    private val dao = mock<MandateRepository>()
    private val agentService = mock<AgentService>()
    private val conversationService = mock<MandateConversationService>()
    private val provider = MandateContractMailProvider(dao, agentService, conversationService)

    private val conversation = MandateConversation(
        subject = "Votre recherche : appartement à Yaounde · mandat 7",
        messageId = "mandate-1-7-abc@wutsi.com",
        inReplyTo = "mandate-1-7@wutsi.com",
        references = listOf("mandate-1-7@wutsi.com"),
    )

    @Test
    fun `a contract without mandate has no context`() {
        doReturn(null).whenever(dao).findByContractId("c-1")

        assertNull(provider.of("c-1"))
        verify(conversationService, never()).of(any())
    }

    @Test
    fun `a mandate contract carries its agent and conversation`() {
        val agent = AgentEntity(
            id = 20L,
            party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible"),
        )
        doReturn(MandateEntity(id = 7L, tenantId = 1L, agentId = 20L)).whenever(dao).findByContractId("c-1")
        doReturn(conversation).whenever(conversationService).of(7L)
        doReturn(agent).whenever(agentService).findByIdOrNull(20L)

        val mail = provider.of("c-1")

        assertEquals(agent, mail?.agent)
        assertEquals("Votre recherche : appartement à Yaounde · mandat 7", mail?.conversation?.subject)
        assertEquals("mandate-1-7-abc@wutsi.com", mail?.conversation?.messageId)
        assertEquals("mandate-1-7@wutsi.com", mail?.conversation?.inReplyTo)
        assertEquals(listOf("mandate-1-7@wutsi.com"), mail?.conversation?.references)
    }

    @Test
    fun `a mandate without agent keeps its conversation`() {
        doReturn(MandateEntity(id = 7L, tenantId = 1L)).whenever(dao).findByContractId("c-1")
        doReturn(conversation).whenever(conversationService).of(7L)

        val mail = provider.of("c-1")

        assertNull(mail?.agent)
        assertEquals("mandate-1-7-abc@wutsi.com", mail?.conversation?.messageId)
        verify(agentService, never()).findByIdOrNull(any())
    }

    @Test
    fun `the root is recorded on the mandate of the contract`() {
        doReturn(7L).whenever(dao).findIdByContractId("c-1")

        provider.recordRoot("c-1", "0101-abc@email.amazonses.com")

        verify(conversationService).recordRoot(7L, "0101-abc@email.amazonses.com")
    }

    @Test
    fun `a send the relay named no id records nothing`() {
        provider.recordRoot("c-1", null)

        verify(dao, never()).findIdByContractId(any())
        verify(conversationService, never()).recordRoot(any(), anyOrNull())
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateContractMailProviderTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD FAILURE` with `Unresolved reference: MandateContractMailProvider` (and the port's types) — the test is red before its types exist.

- [ ] **Step 3: Create the port**

`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/MandateMailProvider.kt`:

```kotlin
package com.wutsi.ndopify.contract.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity

/**
 * What a contract's e-mails need from the mandate that owns it. Declared by the contract domain and implemented by the
 * mandate one ([com.wutsi.ndopify.mandate.server.service.MandateContractMailProvider]), so that the contract never
 * depends on the mandate. A contract with no mandate — a lease agreement — has no context.
 */
interface MandateMailProvider {
    /**
     * The e-mail context of [contractId]'s mandate, or null when no mandate is linked to the contract. A mandate's
     * answer opens (or continues) its customer conversation, as [com.wutsi.ndopify.mandate.server.service.MandateConversationService]
     * does: the first answer stores its subject.
     */
    fun of(contractId: String): MandateMail?

    /** Records the id the relay assigned to the conversation's first message; null (none assigned) records nothing. */
    fun recordRoot(contractId: String, messageId: String?)
}

/** The agent whose voice a mandate contract's customer e-mail takes, and the conversation it joins. */
data class MandateMail(
    val agent: AgentEntity?,
    val conversation: ContractConversation,
)

/** A customer conversation's fixed subject and this message's threading ids (without angle brackets). */
data class ContractConversation(
    val subject: String,
    val messageId: String,
    /** Null on the conversation's first message. */
    val inReplyTo: String?,
    /** Empty on the conversation's first message. */
    val references: List<String>,
)
```

- [ ] **Step 4: Create the implementation**

`modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractMailProvider.kt`:

```kotlin
package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.contract.server.service.ContractConversation
import com.wutsi.ndopify.contract.server.service.MandateMail
import com.wutsi.ndopify.contract.server.service.MandateMailProvider
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import org.springframework.stereotype.Service

/**
 * The mandate domain's [MandateMailProvider]: the agent in whose voice a mandate contract's customer e-mails are written,
 * and the mandate's customer conversation they join. The conversation itself is opened by [MandateConversationService],
 * never rebuilt here, so a later e-mail of the mandate keeps its subject and its thread.
 */
@Service
class MandateContractMailProvider(
    private val dao: MandateRepository,
    private val agentService: AgentService,
    private val conversationService: MandateConversationService,
) : MandateMailProvider {
    override fun of(contractId: String): MandateMail? {
        val mandate = dao.findByContractId(contractId) ?: return null
        val conversation = conversationService.of(mandate.id!!)
        return MandateMail(
            agent = mandate.agentId?.let { agentService.findByIdOrNull(it) },
            conversation = ContractConversation(
                subject = conversation.subject,
                messageId = conversation.messageId,
                inReplyTo = conversation.inReplyTo,
                references = conversation.references,
            ),
        )
    }

    override fun recordRoot(contractId: String, messageId: String?) {
        if (messageId == null) return
        dao.findIdByContractId(contractId)?.let { conversationService.recordRoot(it, messageId) }
    }
}
```

- [ ] **Step 5: Run the test to verify it passes**

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateContractMailProviderTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`, 5 tests passing.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/MandateMailProvider.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractMailProvider.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractMailProviderTest.kt
git commit -m "refactor(server): declare the mandate mail port for contract e-mails" -m "Refs #664"
```

---

### Task 2: Point the contract e-mails at the port

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignedMailet.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureMailetTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignedMailetTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/ContractServiceTest.kt`

**Interfaces:**
- Consumes: `MandateMailProvider`, `MandateMail`, `ContractConversation` from Task 1.
- Produces: `ContractSignatureMailet(tenantService, mailService, mailBodyResolver, mailProvider)` with `send(contract: ContractEntity, contractParty: ContractPartyEntity)`; `ContractSignedMailet(tenantService, mailService, mailBodyResolver, mailProvider)` with `send(contract: ContractEntity, contractParty: ContractPartyEntity, attachment: EmailAttachment)`; `ContractService` without `MandateRepository` or `AgentService` dependencies.

- [ ] **Step 1: Replace the signature mailet's mandate imports and context**

In `ContractSignatureMailet.kt`: delete the `MandateEntity` and `MandateConversationService` imports and the `AgentEntity` import; add `com.wutsi.ndopify.contract.server.service.MandateMailProvider`. Trade the constructor parameter for `private val mailProvider: MandateMailProvider`, and replace the whole `send` with:

```kotlin
    fun send(contract: ContractEntity, contractParty: ContractPartyEntity) {
        val tenant = tenantService.findById(contract.tenantId!!)
        val contractId = contract.id!!
        val mail = mailProvider.of(contractId)
        val conversation = mail?.conversation
        val agent = mail?.agent
        val agentContext = agent?.let {
            AgentMailContext.customer(it, TenantFormatter(tenant)) +
                mapOf("agent_whatsapp_reply_url" to AgentMailContext.replyUrl(it, "de votre contrat ${contract.number}"))
        } ?: emptyMap()
        val signUrl = tenant.eSignaturePortalUrl?.let { url -> "$url/sign/${contractParty.id}" }
        val sentMessageId = mailService.send(
            Email(
                sender = agent?.let { AgentMailContext.from(it) },
                recipient = Receipient(email = contractParty.legalEmail, displayName = contractParty.legalName),
                subject = conversation?.subject
                    ?: SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{contract_number}}", contract.number),
                messageId = conversation?.messageId,
                inReplyTo = conversation?.inReplyTo,
                references = conversation?.references ?: emptyList(),
                body = mailBodyResolver.resolve(
                    path = "/mail/contract/signature_request.mjml",
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to contractParty.legalName,
                        "contract_type" to ContractMailLabels.type(contract.type),
                        "contract_number" to contract.number,
                        // The party reads it in its local time
                        "deadline" to contract.signatureDeadline?.let { TenantFormatter(tenant).date(it) },
                        // Shows the contract and signs it: the e-mail never links the document itself
                        "sign_url" to signUrl,
                        "link_url" to signUrl,
                    ) + agentContext,
                ),
            )
        )
        if (conversation != null && conversation.inReplyTo == null) {
            mailProvider.recordRoot(contractId, sentMessageId)
        }
    }
```

Update the class KDoc's `[MandateConversationService]` link to `[MandateMailProvider]`; the sentence about a lease stays true.

- [ ] **Step 2: Replace the signed mailet's mandate imports and context**

In `ContractSignedMailet.kt`: same import swap (`MandateMailProvider` in, the two mandate imports and `AgentEntity` out), the same `mailProvider` constructor parameter, and a `send` that resolves the context only for a signing party:

```kotlin
    fun send(
        contract: ContractEntity,
        contractParty: ContractPartyEntity,
        attachment: EmailAttachment,
    ) {
        val tenant = tenantService.findById(contract.tenantId!!)
        val contractId = contract.id!!
        // A mandate's signing parties join its customer conversation; the agent party, and a lease, keep the platform copy
        val mail = if (contractParty.signatureRequired) mailProvider.of(contractId) else null
        val conversation = mail?.conversation
        val agent = mail?.agent
        val formatter = TenantFormatter(tenant)
        val agentContext = agent?.let {
            AgentMailContext.customer(it, formatter) +
                mapOf("agent_whatsapp_reply_url" to AgentMailContext.replyUrl(it, "de votre contrat ${contract.number}"))
        } ?: emptyMap()
        val sentMessageId = mailService.send(
            Email(
                sender = agent?.let { AgentMailContext.from(it) },
                recipient = Receipient(email = contractParty.legalEmail, displayName = contractParty.legalName),
                subject = conversation?.subject
                    ?: SUBJECT.replace("{{tenant_name}}", tenant.name).replace("{{contract_number}}", contract.number),
                messageId = conversation?.messageId,
                inReplyTo = conversation?.inReplyTo,
                references = conversation?.references ?: emptyList(),
                attachments = listOf(attachment),
                body = mailBodyResolver.resolve(
                    path = "/mail/contract/signed.mjml",
                    context = mapOf(
                        "tenant_logo_url" to tenant.logoUrl,
                        "tenant_name" to tenant.name,
                        "recipient_name" to contractParty.legalName,
                        "contract_type" to ContractMailLabels.type(contract.type),
                        "contract_number" to contract.number,
                        "signed_at" to contract.signedAt?.let { formatter.date(it) },
                        "valid_from" to contract.validFrom?.let { formatter.date(it) },
                        "valid_until" to contract.validUntil?.let { formatter.date(it) },
                    ) + agentContext,
                ),
            )
        )
        if (conversation != null && conversation.inReplyTo == null) {
            mailProvider.recordRoot(contractId, sentMessageId)
        }
    }
```

Update the class KDoc's `[MandateConversationService]` reference, if any, to `[MandateMailProvider]`.

- [ ] **Step 3: Drop the mandate lookups from `ContractService`**

In `ContractService.kt`:

- Delete the `import com.wutsi.ndopify.agent.server.service.AgentService` and `import com.wutsi.ndopify.mandate.server.dao.MandateRepository` lines.
- Delete the `mandateDao: MandateRepository` and `agentService: AgentService` constructor parameters.
- In `sendSignatureRequestEmails`, delete the comment block and the `val mandate = mandateDao.findByContractId(id)` /
  `val agent = mandate?.agentId?.let { agentService.findByIdOrNull(it) }` lines, then send `signatureMailet.send(contract, party)`.
- In `sendSignedContentEmails`, delete the `val mandate`, `val agent` and `val customerCopy` lines, the comment above `customerCopy`, and call:

```kotlin
                    signedMailet.send(contract = contract, contractParty = party, attachment = attachment)
```

- [ ] **Step 4: Update the two mailet tests**

In `ContractSignatureMailetTest.kt`:

- Replace the `MandateConversationService` mock with `private val mailProvider = mock<MandateMailProvider>()`, and build `ContractSignatureMailet(tenantService, mailService, mailBodyResolver, mailProvider)`.
- Delete the mandate imports; import `MandateMail` and `ContractConversation` from `com.wutsi.ndopify.contract.server.service`.
- In `setUp`, drop the `conversationService.of(7L)` stub (the default `of` answer is null, a lease).
- `the agent signs the e-mail`: stub `doReturn(MandateMail(agent, CONVERSATION)).whenever(mailProvider).of("c-1")`; call `mailet.send(contract, party)`; keep every assertion.
- `a mandate's contract joins its conversation`: stub `of("c-1")` with `MandateMail(null, CONVERSATION)`; call `mailet.send(contract, party)`; replace `verify(conversationService).of(7L)` with `verify(mailProvider).of("c-1")`; replace `verify(conversationService, never()).recordRoot(any(), any())` with `verify(mailProvider, never()).recordRoot(any(), anyOrNull())`.
- `the first mandate e-mail records the relay's id`: stub `of("c-1")` with the first-message `ContractConversation`, stub `mailService.send`, and assert `verify(mailProvider).recordRoot("c-1", "0101-abc@email.amazonses.com")`.
- Declare the shared conversation once:

```kotlin
    private val CONVERSATION = ContractConversation(
        subject = "Votre recherche : appartement à Yaounde · mandat 7",
        messageId = "mandate-1-7-abc@wutsi.com",
        inReplyTo = "mandate-1-7@wutsi.com",
        references = listOf("mandate-1-7@wutsi.com"),
    )
```

- Delete the `mandate` field (or keep it only where a test still uses it — after this step no test does).

In `ContractSignedMailetTest.kt`: the same mock/import swap and constructor, plus:

- `a mandate's customer copy joins its conversation in the agent's voice`: stub `of("c-1")` with `MandateMail(agent, CONVERSATION)` and call `mailet.send(contract, party, attachment)` (the party already has `signatureRequired = true` by default).
- `the first conversation e-mail records the relay's id`: stub the first-message `ContractConversation`, send, and assert `verify(mailProvider).recordRoot("c-1", "0101-abc@email.amazonses.com")`.
- `a lease never opens a conversation`: no `of` stub (default null), send, then `verify(mailProvider, never()).recordRoot(any(), anyOrNull())` and assert the platform subject; drop the `never().of(any())` assertion, since asking the port whether a mandate exists is now how the mailet learns there is none.
- In `the platform copy carries the attachment and the platform subject` and the template test, no `of` stub is needed: the default null keeps the platform copy.

- [ ] **Step 5: Update `ContractServiceTest`**

- Delete the `MandateRepository`/`MandateEntity`/`AgentService` imports, the `mandateDao` and `agentService` mocks, and their two constructor arguments.
- Delete `sendSignedContentEmails - a mandate's signer joins its conversation, the agent keeps the platform copy`: the split is now the mailet's, pinned by `ContractSignedMailetTest`.
- In the remaining `sendSignedContentEmails` tests, a `signedMailet.send` call takes three arguments: `send(any(), any(), any())`; drop the `anyOrNull()` arguments and the now-unused `anyOrNull` import if nothing else uses it.

- [ ] **Step 6: Prove the contract's main sources no longer import the mandate domain**

```bash
grep -rn "import com.wutsi.ndopify.mandate" \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/
```

Expected: no output.

- [ ] **Step 7: Run the contract tests**

`ndopify-server` endpoint tests need the local MySQL (root, no password) and SMTP on `localhost:1025`.

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='ContractSignatureMailetTest,ContractSignedMailetTest,ContractSignatureTemplateTest,ContractSignedTemplateTest,ContractServiceTest,ContractEventListenerTest,RequestContractSignatureEndpointTest,SignContractEndpointTest,GenerateSignedContentEndpointTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`. The mailet tests pin AC-1 … AC-4; the endpoint tests pin the e-mails, the signed PDF and the mandate approval triggered by `ContractSignedEvent`.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server
git commit -m "refactor(server): contract e-mails read the mandate through a port" -m "Refs #664"
```

---

### Task 3: Move the contract orchestration out of `MandateService`

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateContractServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service/MandateServiceTest.kt`

**Interfaces:**
- Consumes: `ContractService.create`, `setTerms`, `setContent`, `requestSignature`, `cancel`, `findById`, `findByIdForUpdate`; `MandateContractGenerator.generate(mandate, contract)`; `MandateAccessService.ensureCanUpdate`; `MandateRepository.findById/findByIdForUpdate`; `StorageServiceProvider.get`.
- Produces:
  - `@Service class MandateContractService(dao, contractService, contractGenerator, customerService, agentService, storageProvider, access, tx, clock, contractDurationMonths, saleCommissionRate, rentalCommissionRate)`
  - `fun requestApproval(id: Long, request: RequestMandateApprovalRequest?): MandateEntity`
  - `fun lock(contractId: String)`
  - `fun cancel(contractId: String): ContractEntity`

- [ ] **Step 1: Write the failing test for the new seams**

Create `MandateContractServiceTest.kt`:

```kotlin
package com.wutsi.ndopify.mandate.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import kotlin.test.Test
import kotlin.test.assertEquals

/** The contract seams `MandateService` keeps its lock order through: locking and cancelling a mandate's contract. */
class MandateContractServiceTest {
    private val dao = mock<MandateRepository>()
    private val contractService = mock<ContractService>()
    private val service = MandateContractService(
        dao = dao,
        contractService = contractService,
        contractGenerator = mock(),
        customerService = mock(),
        agentService = mock(),
        storageProvider = mock(),
        access = mock(),
        tx = mock(),
        clock = mock(),
        contractDurationMonths = 6,
        saleCommissionRate = 5.0,
        rentalCommissionRate = 8.33,
    )

    @Test
    fun `lock - locks the contract the caller read from the mandate`() {
        service.lock("c-1")

        verify(contractService).findByIdForUpdate("c-1")
    }

    @Test
    fun `cancel - cancels the contract`() {
        val contract = ContractEntity(id = "c-1", status = ContractStatus.PENDING_SIGNATURE)
        doReturn(contract).whenever(contractService).cancel("c-1")

        assertEquals(contract, service.cancel("c-1"))

        verify(contractService).cancel("c-1")
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateContractServiceTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD FAILURE` with `Unresolved reference: MandateContractService`.

- [ ] **Step 3: Create `MandateContractService`**

Create the file with this class declaration and constructor (the KDoc of each moved member travels with it):

```kotlin
package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.dto.CreateContractParty
import com.wutsi.ndopify.contract.dto.CreateContractRequest
import com.wutsi.ndopify.contract.dto.SetContractRequest
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.service.CommissionRates
import com.wutsi.ndopify.contract.server.service.ContractHasher
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.mandate.dto.RequestMandateApprovalRequest
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.time.Clock
import java.util.Date
import java.util.UUID

/**
 * A mandate's contract, from creation to signature request: creates it (or reuses the one it may still sign), sets its
 * terms and content, sends it to the customer for signature and cancels it. Asking for the signature is also what moves
 * the mandate to PENDING_APPROVAL, in the same transaction, so the contract the customer can sign and that status never
 * disagree (SOC-1). Must run with `TenantContext` set.
 */
@Service
class MandateContractService(
    private val dao: MandateRepository,
    private val contractService: ContractService,
    private val contractGenerator: MandateContractGenerator,
    private val customerService: CustomerService,
    private val agentService: AgentService,
    private val storageProvider: StorageServiceProvider,
    private val access: MandateAccessService,
    private val tx: TransactionTemplate,
    private val clock: Clock,

    @param:Value("\${ndopify.mandate.contract.duration-months}") private val contractDurationMonths: Int,

    // The rate a contract gets when the request omits it, like the duration's default
    @param:Value("\${ndopify.mandate.contract.sale-commission-rate}") private val saleCommissionRate: Double,
    @param:Value("\${ndopify.mandate.contract.rental-commission-rate}") private val rentalCommissionRate: Double,
) {
```

Then move, verbatim from `MandateService`, in this order: `requestApproval`, `createContract`, `prepareApproval`,
`commissionRate`, `defaultCommission`, the private `ContractEntity.withTerms` extension, `storeContent`,
`completeApproval` and `ensureCanBeApproved`. Their only change is the two lookups and the 400 helper: replace their
calls to `MandateService.findById` / `findByIdForUpdate` with these private members of the new class:

```kotlin
    private fun findById(id: Long): MandateEntity {
        return dao.findById(id).orElse(null)
            ?: throw NotFoundException(error = Error(code = ErrorCode.MANDATE_NOT_FOUND))
    }

    private fun findByIdForUpdate(id: Long): MandateEntity {
        return dao.findByIdForUpdate(id)
            ?: throw NotFoundException(error = Error(code = ErrorCode.MANDATE_NOT_FOUND))
    }

    // The module's per-service 400 helper (OfferService, ListingService, MandateDocumentService have their own)
    private fun invalid(name: String) = BadRequestException(
        Error(
            code = ErrorCode.HTTP_INVALID_PARAMETER,
            parameter = Parameter(name = name, type = ParameterType.PARAMETER_TYPE_PAYLOAD),
        ),
    )
```

`requestApproval`'s `if (durationMonths !in 1..36) throw invalid("durationMonths")` then resolves to this copy, with the
same 400 body.

Add the two contract seams the rest of `MandateService` keeps its lock order through:

```kotlin
    /**
     * Locks a mandate's contract before the mandate is locked — the order of a signature, so that a contract write and a
     * mandate write can't deadlock. Called by the mandate writes that may cancel it.
     */
    fun lock(contractId: String) {
        contractService.findByIdForUpdate(contractId)
    }

    /** Cancels a mandate's contract so its customer can no longer sign it: a closed contract is returned unchanged. */
    fun cancel(contractId: String): ContractEntity = contractService.cancel(contractId)
```

Do not change a validation, a transaction boundary, a lock, an error code, a stored path or a KDoc value.

- [ ] **Step 4: Remove the moved code and rewire `MandateService`**

In `MandateService.kt`:

- Constructor: delete `contractGenerator`, `storageProvider`, `tx`, `contractDurationMonths`, `saleCommissionRate` and `rentalCommissionRate`; add `private val mandateContractService: MandateContractService`.
- Delete the moved methods listed in Step 3.
- `cancel`, `update` and `updateCustomer`: keep `val contractId = dao.findContractIdById(id)` and the lock order, but call the new service — `contractId?.let { mandateContractService.cancel(it) }` in `cancel`, `contractId?.let { mandateContractService.lock(it) }` in `update` and `updateCustomer`, and `mandate.contractId?.let { mandateContractService.cancel(it) }` where the linked-meanwhile contract is cancelled.
- Prune the imports the move left unused: every `com.wutsi.ndopify.contract.dto.*` and `contract.server.domain.ContractEntity`, `CommissionRates`, `ContractHasher`, `platform.storage.StorageServiceProvider`, `TransactionTemplate`, `ByteArrayInputStream`, `BigDecimal`, `UUID`. Keep `ContractService` (the visit fee, the co-brokerage estimate and the approval notification still read a contract) and `java.util.Date`.

- [ ] **Step 5: Point `MandateEndpoints` at the new service**

Add `private val mandateContractService: MandateContractService` to the constructor and make `requestApproval` call
`mandateContractService.requestApproval(id, request)`. In the class KDoc, change "and by [MandateService] for the changes"
to "and by [MandateService] and [MandateContractService] for the changes".

- [ ] **Step 6: Update `MandateServiceTest`**

- Add `private val mandateContractService = mock<MandateContractService>()` and pass it to the `MandateService(...)` constructor; delete the `contractGenerator`, `storageProvider`, `tx` and the three value arguments.
- `cancel - cancels its contract before locking the mandate`: `inOrder(mandateContractService, dao)`, verify `mandateContractService.cancel("c-1")` then `dao.findByIdForUpdate(1L)`, then `verify(mandateContractService, times(1)).cancel(any())`.
- Every test that verified `contractService.cancel` / `never()).cancel` now verifies `mandateContractService.cancel`.
- `update - locks the contract, then the mandate`: `inOrder(mandateContractService, dao)`, verify `mandateContractService.lock("c-1")` then `dao.findByIdForUpdate(1L)`.
- `update - without contract`: `verify(mandateContractService, never()).lock(any())`.
- Leave `givenMandate`'s `dao.findContractIdById` stub: the id read stays in `MandateService`.

- [ ] **Step 7: Run the new tests to verify they pass**

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateContractServiceTest,MandateServiceTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`, including the three `MandateContractServiceTest` tests and the moved ordering tests.

- [ ] **Step 8: Run the request-approval and mandate-write endpoint suites**

`ndopify-server` endpoint tests need the local MySQL (root, no password) and SMTP on `localhost:1025`.

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='RequestMandateApprovalEndpointTest,CancelMandateEndpointTest,UpdateMandateEndpointTest,UpdateMandateCustomerEndpointTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`, with all 22 `RequestMandateApprovalEndpointTest` cases unchanged: contract type, terms, stored content and hash, signature request, status, and the 400 / 404 / 409 cases.

- [ ] **Step 9: Prove the orchestration moved out of `MandateService`**

```bash
grep -rn "requestApproval\|prepareApproval\|completeApproval\|createContract\|requestSignature" \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/
```

Expected: the only `requestApproval` match is `MandateContractService` (its declaration) and `MandateEndpoints` (the call). No `createContract`, `prepareApproval`, `completeApproval` or `requestSignature` remains in `MandateService.kt`.

- [ ] **Step 10: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/service
git commit -m "refactor(server): move the mandate's contract orchestration into its own service" -m "Refs #664"
```

---

### Task 4: Verify the whole change

**Files:** none.

- [ ] **Step 1: Prove the contract domain imports no mandate server package**

```bash
grep -rn "import com.wutsi.ndopify.mandate" \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/
```

Expected: no output. (AC-5. The contract's tests may still assert across domains; see the story's assumption.)

- [ ] **Step 2: Run the server's full verification**

`ndopify-server` endpoint tests need the local MySQL (root, no password) and SMTP on `localhost:1025`.

```bash
mvn -pl modules/ndopify-server -am verify
```

Expected: `BUILD SUCCESS` — ktlint, the tests and the JaCoCo coverage gate.

- [ ] **Step 3: Report the diff scope**

```bash
git diff --stat origin/main
git status --porcelain
```

Expected: only `modules/ndopify-server/` files, no DTO, resource, migration, configuration or web-app change (AC-9), and a clean tree.
