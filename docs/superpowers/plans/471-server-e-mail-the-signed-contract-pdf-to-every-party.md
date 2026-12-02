# E-mail the signed contract PDF to every party — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Once the signed PDF of a contract is generated, every party of that contract receives it as a real e-mail attachment, exactly once, with the mandate's customer copy in the agent's conversation and voice.

**Architecture:** `ndopify-server` only. `Email.attachments` becomes a byte-based `EmailAttachment`, so a mailet can attach the PDF already in memory. A new `ContractSignedMailet` + `mail/contract/signed.mjml` builds the copy, reusing the existing `AgentMailContext`, `MandateConversationService`, `agent-footer.mjml` and `whatsapp-reply.mjml`. The run of `SignedContractService.generate` that wins `setSignedContent` calls a new transactional `ContractService.sendSignedContentEmails`, which loads the parties, de-duplicates their addresses and sends one e-mail per distinct address, logging and skipping failures.

**Tech Stack:** Kotlin 2 / Spring Boot, Jakarta Mail (Angus) with `ByteArrayDataSource`, MJML (`jcputney` 1.0.5) + Mustache, Jsoup (test scope), `kotlin.test`, `mockito-kotlin`, Maven. Run from `modules/ndopify-server`.

**Spec:** story [#471](https://github.com/wutsi/ndopify-mono/issues/471) — the enriched issue body is the design document (context, decisions, acceptance criteria, assumptions). `UI: no`, `Shared code: none`.

## Global Constraints

- `modules/ndopify-server` only: no `ndopify-dto`, no `ndopify-web-core`, no version change in `pom.xml`, no Partner Central / e-signature / public-site change.
- SOC-1, SOC-3 — the mailet builds one e-mail, `ContractService` drives the send, `platform/mail` holds only the attachment transport; no concern crosses a package boundary.
- DRY-1 — the contract type labels exist once (`ContractMailLabels`), and every date goes through `TenantFormatter`; no French string or date pattern is duplicated in code.
- KISS-1, KISS-5 — one mailet shaped like `ContractSignatureMailet`, the existing fragments and pipeline reused; no new dependency, endpoint, outbox or retry.
- TDD-1, TDD-2, TDD-3 — a failing test precedes each behaviour; assertions use `kotlin.test` and `mockito-kotlin` and go through the public surface.
- YAGNI-1, YAGNI-2 — no download link, no retry, no DTO field, no admin surface, no dead or speculative code.
- DOC-3 — `modules/ndopify-server/CLAUDE.md`'s mail list and signed-PDF paragraph change in the same PR.
- BIND-1 — the existing mail pipeline, storage and conversation services are used as they are; no mechanism is invented.
- TEN-2 — the send runs on the listener / job thread with `TenantContext` already set, inside `sendSignedContentEmails`'s transaction.
- OPS-1 — no new unbounded call: the generated PDF bytes are passed to the mailer, never re-downloaded from the storage.
- PRIV-6, PRIV-9 — the PDF goes only to the contract's own parties; every party receives its own copy.
- PRIV-13 — a failure is logged with the contract and party ids, never the e-mail address, the PDF or its content.

## Review Focus

- A party with a blank or whitespace `legalEmail`: it is skipped, never sent to `""` — Task 3's `skips a party with no address`.
- Two parties sharing an address with different case: the address gets one e-mail, not two — Task 3's `one e-mail per distinct address`.
- A mandate's agent party accidentally receiving the customer conversation or the agent voice: it must get the standalone platform copy — Task 2's `the platform copy carries the attachment and the platform subject` and Task 3's `a mandate's signer joins its conversation, the agent keeps the platform copy`.
- A contract that already has a PDF, or a concurrent run that lost `setSignedContent`: no e-mail is sent — Task 3's `a run that loses the store sends nothing`, and the existing `signed content already generated` case through `assertNothingGenerated`.
- One party's SMTP failure stopping the others or losing the PDF: per-party failure is logged and the next party is sent, the PDF remains — Task 3's `a failing party doesn't stop the others`.
- The attachment not being the stored bytes, or the wrong name / content type: assert the filename, `application/pdf` and the bytes — Task 1's `send with attachment` and Task 3's `the attachment is the stored PDF`.
- A SIGNED contract whose `signedAt` / `validUntil` is null: the template renders without the line, without an NPE — Task 2's `a contract without dates still renders`.
- The e-mail leaking the public stored URL: it carries an attachment and no link to the document — Task 2's `the signed contract is attached, never linked`.

---

### Task 1: Byte-based e-mail attachments in `platform/mail`

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/EmailAttachment.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/Email.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailServiceTest.kt`

**Interfaces:**
- Consumes: nothing new.
- Produces: `EmailAttachment(name: String, content: ByteArray, contentType: String = "application/octet-stream")`; `Email.attachments: List<EmailAttachment>`. Task 2/3 attach the signed PDF with it.

- [ ] **Step 1: Write the failing attachment test**

Replace `MailServiceTest`'s `send with attachment` with this, and add the imports `jakarta.mail.Multipart`, `jakarta.mail.Part`, `kotlin.test.assertContentEquals`; remove `java.io.File`.

```kotlin
@Test
fun `send with attachment`() {
    val content = "Hello world".toByteArray()

    service.send(
        message.copy(
            attachments = listOf(
                EmailAttachment(name = "contrat-1.pdf", content = content, contentType = "application/pdf"),
            ),
        ),
    )

    val messages = smtp.receivedMessages
    assertTrue(messages.isNotEmpty())
    val multipart = messages[0].content as Multipart
    val attachment = (0 until multipart.count)
        .map { i -> multipart.getBodyPart(i) }
        .single { part -> part.disposition == Part.ATTACHMENT }
    assertEquals("contrat-1.pdf", attachment.fileName)
    assertEquals("application/pdf", attachment.contentType.substringBefore(";"))
    assertContentEquals(content, attachment.inputStream.readBytes())
}
```

- [ ] **Step 2: Run it and watch it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=MailServiceTest`
Expected: compilation failure — `EmailAttachment` is unresolved and `attachments` expects `List<File>`.

- [ ] **Step 3: Add the type and attach its bytes**

Create `EmailAttachment.kt`:

```kotlin
package com.wutsi.ndopify.platform.mail

/** An e-mail attachment held in memory: its file name, its bytes and their content type. */
data class EmailAttachment(
    val name: String,
    val content: ByteArray,
    val contentType: String = "application/octet-stream",
)
```

In `Email.kt`, change `val attachments: List<File> = emptyList(),` to `val attachments: List<EmailAttachment> = emptyList(),` and drop `import java.io.File`.

In `MailService.kt`, replace the attachment loop with:

```kotlin
message.attachments.forEach { attachment ->
    val part = MimeBodyPart()
    part.dataHandler = DataHandler(ByteArrayDataSource(attachment.content, attachment.contentType))
    part.fileName = attachment.name
    part.disposition = Part.ATTACHMENT
    parts.addBodyPart(part)
}
```

and add `import jakarta.activation.DataHandler` and `import jakarta.mail.util.ByteArrayDataSource`.

- [ ] **Step 4: Run it and see it pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=MailServiceTest`
Expected: PASS (all tests; GreenMail receives the attachment). This is a `@SpringBootTest`: it needs the local MySQL the module's Spring Boot tests use.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/EmailAttachment.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/Email.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailService.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailServiceTest.kt
git commit -m "feat(server): attach in-memory bytes to an e-mail" -m "Refs #471" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

### Task 2: `ContractSignedMailet`, the signed template and the shared type labels

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractMailLabels.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureMailet.kt`
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignedMailet.kt`
- Create: `modules/ndopify-server/src/main/resources/mail/contract/signed.mjml`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignedMailetTest.kt` (new)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignedTemplateTest.kt` (new)

**Interfaces:**
- Consumes: `EmailAttachment` (Task 1), `MandateConversationService`, `AgentMailContext`, `MailBodyResolver`, `TenantFormatter`.
- Produces: `ContractSignedMailet.send(contract: ContractEntity, contractParty: ContractPartyEntity, attachment: EmailAttachment, agent: AgentEntity? = null, mandate: MandateEntity? = null)`; `ContractMailLabels.type(type: ContractType): String`. Task 3 calls both.

- [ ] **Step 1: Verify the current contract mail tests are green**

Run: `cd modules/ndopify-server && mvn test -Dtest='ContractSignatureMailetTest,ContractSignatureTemplateTest'`
Expected: PASS. This is the regression net for the label extraction in Step 4.

- [ ] **Step 2: Write the failing mailet test**

Create `ContractSignedMailetTest`, mirroring `ContractSignatureMailetTest`:

```kotlin
package com.wutsi.ndopify.contract.server.mail

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.contract.dto.ContractType
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.domain.ContractPartyEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateConversation
import com.wutsi.ndopify.mandate.server.service.MandateConversationService
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import java.time.Instant
import java.util.Date
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ContractSignedMailetTest {
    private val tenantService = mock<TenantService>()
    private val mailService = mock<MailService>()
    private val mailBodyResolver = mock<MailBodyResolver>()
    private val conversationService = mock<MandateConversationService>()
    private val mailet = ContractSignedMailet(tenantService, mailService, mailBodyResolver, conversationService)

    private val tenant = TenantEntity(id = 1L, name = "Ndopify", logoUrl = "https://cdn.ndopify.com/logo.png")
    private val contract = ContractEntity(
        id = "c-1",
        tenantId = 1L,
        number = "MNDT-2026-000001",
        type = ContractType.LEASE_AGREEMENT,
        signedAt = Date.from(Instant.parse("2026-10-18T13:32:00Z")),
        validFrom = Date.from(Instant.parse("2026-10-18T13:32:00Z")),
        validUntil = Date.from(Instant.parse("2027-10-18T13:32:00Z")),
    )
    private val mandate = MandateEntity(id = 7L, tenantId = 1L)
    private val agent = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible", email = "kim@example.com"),
        whatsappNumber = "+237699000001",
    )
    private val party = ContractPartyEntity(
        id = "cp-1",
        contract = contract,
        legalName = "Ray Sponsible",
        legalEmail = "ray@example.com",
    )
    private val attachment = EmailAttachment(
        name = "contrat-MNDT-2026-000001.pdf",
        content = "%PDF-signed".toByteArray(),
        contentType = "application/pdf",
    )

    @BeforeTest
    fun setUp() {
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn("<html>signed</html>").whenever(mailBodyResolver).resolve(any(), any())
        doReturn(
            MandateConversation(
                subject = "Votre recherche : appartement à Yaounde · mandat 7",
                messageId = "mandate-1-7-abc@wutsi.com",
                inReplyTo = "mandate-1-7@wutsi.com",
                references = listOf("mandate-1-7@wutsi.com"),
            ),
        ).whenever(conversationService).of(7L)
    }

    @Test
    fun `the platform copy carries the attachment and the platform subject`() {
        mailet.send(contract, party, attachment)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("ray@example.com", email.firstValue.recipient.email)
        assertEquals("Ndopify: Votre contrat MNDT-2026-000001 signé", email.firstValue.subject)
        assertEquals(listOf(attachment), email.firstValue.attachments)
        assertNull(email.firstValue.messageId)
        assertNull(email.firstValue.inReplyTo)
        assertEquals(emptyList<String>(), email.firstValue.references)
        assertNull(email.firstValue.sender)
    }

    @Test
    fun `a mandate's customer copy joins its conversation in the agent's voice`() {
        mailet.send(contract, party, attachment, agent, mandate)

        val email = argumentCaptor<Email>()
        verify(mailService).send(email.capture())
        assertEquals("Votre recherche : appartement à Yaounde · mandat 7", email.firstValue.subject)
        assertEquals("mandate-1-7-abc@wutsi.com", email.firstValue.messageId)
        assertEquals("mandate-1-7@wutsi.com", email.firstValue.inReplyTo)
        assertEquals(listOf("mandate-1-7@wutsi.com"), email.firstValue.references)
        assertEquals("Kim Possible", email.firstValue.sender?.displayName)
        assertEquals(listOf(attachment), email.firstValue.attachments)
    }

    @Test
    fun `the template context carries the formatted dates and the shared type label`() {
        mailet.send(contract, party, attachment)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(eq("/mail/contract/signed.mjml"), context.capture())
        assertEquals(
            mapOf(
                "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
                "tenant_name" to "Ndopify",
                "recipient_name" to "Ray Sponsible",
                "contract_type" to "Contrat de bail",
                "contract_number" to "MNDT-2026-000001",
                "signed_at" to "18/10/2026",
                "valid_from" to "18/10/2026",
                "valid_until" to "18/10/2027",
            ),
            context.firstValue,
        )
    }

    @Test
    fun `the first conversation e-mail records the relay's id`() {
        doReturn(
            MandateConversation("Votre recherche · mandat 7", "mandate-1-7@wutsi.com", null, emptyList()),
        ).whenever(conversationService).of(7L)
        doReturn("0101-abc@email.amazonses.com").whenever(mailService).send(any())

        mailet.send(contract, party, attachment, agent, mandate)

        verify(conversationService).recordRoot(7L, "0101-abc@email.amazonses.com")
    }

    @Test
    fun `a lease never opens a conversation`() {
        mailet.send(contract, party, attachment)

        verify(conversationService, never()).of(any())
        verify(conversationService, never()).recordRoot(any(), any())
    }
}
```

- [ ] **Step 3: Run it and watch it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=ContractSignedMailetTest`
Expected: compilation failure — `ContractSignedMailet` and `ContractMailLabels` are unresolved.

- [ ] **Step 4: Extract the labels and implement the mailet and template**

Create `ContractMailLabels.kt`:

```kotlin
package com.wutsi.ndopify.contract.server.mail

import com.wutsi.ndopify.contract.dto.ContractType

/** The French label of a contract's type, shared by its e-mails. */
object ContractMailLabels {
    fun type(type: ContractType): String = when (type) {
        ContractType.SEARCH -> "Mandat de recherche"
        ContractType.LISTING -> "Mandat de mise en location"
        ContractType.SALE_SEARCH -> "Mandat de recherche (achat)"
        ContractType.SALE_LISTING -> "Mandat de vente"
        ContractType.LEASE_AGREEMENT -> "Contrat de bail"
        else -> "Contrat"
    }
}
```

In `ContractSignatureMailet`, delete the private `TYPES` map, import nothing new beyond the existing package, and replace `"contract_type" to (TYPES[contract.type] ?: "Contrat")` with `"contract_type" to ContractMailLabels.type(contract.type)`. Re-run Step 1's two tests: still green.

Create `ContractSignedMailet.kt`:

```kotlin
package com.wutsi.ndopify.contract.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.mail.AgentMailContext
import com.wutsi.ndopify.contract.server.domain.ContractEntity
import com.wutsi.ndopify.contract.server.domain.ContractPartyEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateConversationService
import com.wutsi.ndopify.platform.mail.Email
import com.wutsi.ndopify.platform.mail.EmailAttachment
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.platform.mail.Receipient
import com.wutsi.ndopify.refdata.server.service.TenantFormatter
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service

/**
 * Sends the signed PDF of a contract to one of its parties, as an attachment and never a link: the copy can be
 * archived or printed. A mandate's signing party joins the mandate's customer conversation in the agent's voice,
 * exactly like the signature request; the agent party and a lease's parties keep the platform subject and voice.
 */
@Service
class ContractSignedMailet(
    private val tenantService: TenantService,
    private val mailService: MailService,
    private val mailBodyResolver: MailBodyResolver,
    private val conversationService: MandateConversationService,
) {
    companion object {
        const val SUBJECT = "{{tenant_name}}: Votre contrat {{contract_number}} signé"
    }

    fun send(
        contract: ContractEntity,
        contractParty: ContractPartyEntity,
        attachment: EmailAttachment,
        agent: AgentEntity? = null,
        mandate: MandateEntity? = null,
    ) {
        val tenant = tenantService.findById(contract.tenantId!!)
        val formatter = TenantFormatter(tenant)
        val conversation = mandate?.let { conversationService.of(it.id!!) }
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
            conversationService.recordRoot(mandate!!.id!!, sentMessageId)
        }
    }
}
```

Create `signed.mjml`, modelled on `signature_request.mjml` (the customer copy includes the shared styles and the agent footer; the platform copy keeps the tenant logo and the tenant voice):

```html
<mjml>
    <mj-head>
        {{#agent_customer_email}}
        {{> mail/fragments/styles.mjml}}
        {{/agent_customer_email}}
        {{^agent_customer_email}}
        <mj-style inline="inline">
            {{__css__}}
        </mj-style>
        {{/agent_customer_email}}
        <mj-preview>Votre contrat {{contract_number}} signé</mj-preview>
    </mj-head>
    <mj-body css-class="body">
        <mj-wrapper background-color="#ffffff" border-radius="30px" padding="20px">
            <mj-section padding="0">
                <mj-column>
                    {{^agent_customer_email}}
                    <mj-image align="center" src="{{tenant_logo_url}}" alt="Logo" width="128" />
                    {{/agent_customer_email}}
                    <mj-divider css-class="divider"/>

                    <mj-text>
                        Bonjour <strong>{{recipient_name}}</strong>,
                    </mj-text>
                    {{#agent_full_name}}
                    <mj-text>
                        Je vous confirme que votre <strong>{{contract_type}}</strong> n°
                        <strong>{{contract_number}}</strong> est signé. Vous le trouverez en pièce jointe, pour
                        l'archiver ou l'imprimer.
                    </mj-text>
                    {{/agent_full_name}}
                    {{^agent_full_name}}
                    <mj-text>
                        Votre <strong>{{contract_type}}</strong> n° <strong>{{contract_number}}</strong> est signé.
                        Vous le trouverez en pièce jointe, pour l'archiver ou l'imprimer.
                    </mj-text>
                    {{/agent_full_name}}

                    {{#signed_at}}
                    <mj-text>
                        Signé le <span class="text-primary">{{signed_at}}</span>.
                    </mj-text>
                    {{/signed_at}}
                    {{#valid_until}}
                    <mj-text>
                        Valable du {{valid_from}} au {{valid_until}}.
                    </mj-text>
                    {{/valid_until}}

                    {{> mail/fragments/whatsapp-reply.mjml}}

                    {{#agent_customer_email}}
                    <mj-text>
                        Cordialement,
                    </mj-text>
                    {{/agent_customer_email}}
                    {{^agent_customer_email}}
                    <mj-spacer/>
                    <mj-text>
                        Cordialement,
                        <br/>
                        L'équipe {{tenant_name}}
                    </mj-text>
                    {{/agent_customer_email}}
                </mj-column>
            </mj-section>
            {{> mail/fragments/agent-footer.mjml}}
        </mj-wrapper>
    </mj-body>
</mjml>
```

- [ ] **Step 5: Run the mailet test and see it pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=ContractSignedMailetTest`
Expected: PASS (5 tests).

- [ ] **Step 6: Write the template test**

Create `ContractSignedTemplateTest`, modelled on `ContractSignatureTemplateTest`:

```kotlin
package com.wutsi.ndopify.contract.server.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import dev.jcputney.mjml.MjmlRenderer
import org.jsoup.Jsoup
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Renders the template, which [ContractSignedMailetTest] doesn't (its resolver is a mock). */
class ContractSignedTemplateTest {
    private val resolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    private val context = mapOf(
        "tenant_name" to "Ndopify",
        "recipient_name" to "Ray Sponsible",
        "contract_type" to "Contrat de bail",
        "contract_number" to "MNDT-2026-000001",
        "signed_at" to "18/10/2026",
        "valid_from" to "18/10/2026",
        "valid_until" to "18/10/2027",
        "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
        "agent_full_name" to "Kim Possible",
        "agent_whatsapp" to "+237 6 99 00 00 01",
        "agent_whatsapp_url" to "https://wa.me/237699000001",
        "agent_whatsapp_reply_url" to "https://wa.me/237699000001?text=Bonjour",
        "agent_customer_email" to true,
    )

    @Test
    fun `the signed contract is attached, never linked`() {
        val html = resolver.resolve("/mail/contract/signed.mjml", context - "agent_full_name" - "agent_whatsapp" -
            "agent_whatsapp_url" - "agent_whatsapp_reply_url" - "agent_customer_email")
        val text = Jsoup.parse(html).text()

        assertTrue(text.contains("est signé"))
        assertTrue(text.contains("pièce jointe"))
        assertTrue(text.contains("Signé le 18/10/2026"))
        assertTrue(text.contains("Valable du 18/10/2026 au 18/10/2027"))
        assertFalse(text.contains("Télécharger"))
        assertFalse(text.contains("https://s.com"))
    }

    @Test
    fun `the platform copy keeps the tenant logo and voice`() {
        val html = resolver.resolve("/mail/contract/signed.mjml", context - "agent_full_name" - "agent_whatsapp" -
            "agent_whatsapp_url" - "agent_whatsapp_reply_url" - "agent_customer_email")
        val text = Jsoup.parse(html).text()

        assertTrue(html.contains("alt=\"Logo\""))
        assertTrue(text.contains("Cordialement, L'équipe Ndopify"))
        assertFalse(text.contains("Kim Possible"))
        assertFalse(html.contains("Me répondre sur WhatsApp"))
    }

    @Test
    fun `the customer copy carries the agent voice and the reply`() {
        val html = resolver.resolve("/mail/contract/signed.mjml", context)
        val text = Jsoup.parse(html).text()

        assertTrue(text.contains("Je vous confirme que votre Contrat de bail"))
        assertTrue(html.contains("Me répondre sur WhatsApp"))
        assertTrue(html.contains("Envoyé via Ndopify"))
        assertFalse(html.contains("alt=\"Logo\""))
    }

    @Test
    fun `a contract without dates still renders`() {
        val text = Jsoup.parse(
            resolver.resolve("/mail/contract/signed.mjml", context - "signed_at" - "valid_from" - "valid_until"),
        ).text()

        assertTrue(text.contains("est signé"))
        assertFalse(text.contains("Signé le"))
        assertFalse(text.contains("Valable du"))
    }

    @Test
    fun `the preview names the contract`() {
        val doc = Jsoup.parse(resolver.resolve("/mail/contract/signed.mjml", context))
        val preview = assertNotNull(doc.selectFirst("div[style*='display: none']"))

        kotlin.test.assertEquals("Votre contrat MNDT-2026-000001 signé", preview.text())
    }
}
```

- [ ] **Step 7: Run the template test and see it pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=ContractSignedTemplateTest`
Expected: PASS (5 tests).

- [ ] **Step 8: Run every contract mail test**

Run: `cd modules/ndopify-server && mvn test -Dtest='ContractSignature*Test,ContractSigned*Test'`
Expected: PASS — the label extraction changed no rendered word.

- [ ] **Step 9: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mail \
        modules/ndopify-server/src/main/resources/mail/contract/signed.mjml \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignedMailetTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignedTemplateTest.kt
git commit -m "feat(server): e-mail the signed contract to its parties" -m "Refs #471" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

### Task 3: Send from the run that stores the PDF, and document it

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractService.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/ContractServiceTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractServiceTest.kt`
- Modify: `modules/ndopify-server/CLAUDE.md`

**Interfaces:**
- Consumes: `ContractSignedMailet.send(...)` and `ContractMailLabels.type(...)` (Task 2), `EmailAttachment` (Task 1).
- Produces: `ContractService.sendSignedContentEmails(id: String, pdf: ByteArray): Int` — the number of e-mails sent; it never throws for a single party.

- [ ] **Step 1: Write the failing service tests**

In `ContractServiceTest`, promote `partyDao`, `mandateDao` and `agentService` to fields and add the new mailet mock, so the constructor becomes:

```kotlin
private val dao = mock<ContractRepository>()
private val partyDao = mock<ContractPartyRepository>()
private val mandateDao = mock<MandateRepository>()
private val agentService = mock<AgentService>()
private val signedMailet = mock<ContractSignedMailet>()
private val service = ContractService(
    dao = dao,
    partyDao = partyDao,
    mandateDao = mandateDao,
    agentService = agentService,
    partyService = partyService,
    signerService = mock<ContractSignerService>(),
    tenantService = tenantService,
    numberGenerator = numberGenerator,
    signatureMailet = mock<ContractSignatureMailet>(),
    signedMailet = signedMailet,
    eventPublisher = mock<ApplicationEventPublisher>(),
    clock = mock<Clock>(),
    tx = mock<TransactionTemplate>(),
    signatureTtlDays = 7,
)
```

Add the fixtures and tests (imports: `com.nhaarman.mockitokotlin2.argumentCaptor`, `com.nhaarman.mockitokotlin2.eq`, `com.nhaarman.mockitokotlin2.times`, `com.nhaarman.mockitokotlin2.isNull`, `com.nhaarman.mockitokotlin2.doThrow`, `com.wutsi.ndopify.contract.server.mail.ContractSignedMailet`, `com.wutsi.ndopify.platform.mail.EmailAttachment`, `kotlin.test.assertContentEquals`, `java.util.Optional`). `ContractRepository.findById` returns an `Optional` (it extends `CrudRepository`), so stub it as `Optional.of(contract)`:

```kotlin
private val pdf = "%PDF-signed".toByteArray()
private val signedContract = ContractEntity(
    id = "c-1",
    number = "MNDT-2026-000001",
    status = ContractStatus.SIGNED,
    signedContentUrl = "https://s.com/c-1.pdf",
)
private val mandator = ContractPartyEntity(
    id = "cp-1",
    contract = signedContract,
    role = ContractPartyRole.MANDATOR,
    legalName = "Ray Sponsible",
    legalEmail = "ray@example.com",
    signatureRequired = true,
)
private val agentParty = ContractPartyEntity(
    id = "cp-2",
    contract = signedContract,
    role = ContractPartyRole.AGENT,
    legalName = "Kim Possible",
    legalEmail = "kim@example.com",
    signatureRequired = false,
)

@Test
fun `sendSignedContentEmails - one e-mail per distinct address`() {
    doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
    doReturn(listOf(mandator, agentParty, mandator.copy(id = "cp-3", legalEmail = "RAY@example.com")))
        .whenever(partyDao).findByContract(signedContract)

    assertEquals(2, service.sendSignedContentEmails("c-1", pdf))

    val parties = argumentCaptor<ContractPartyEntity>()
    verify(signedMailet, times(2)).send(any(), parties.capture(), any(), any(), any())
    assertEquals(listOf("cp-1", "cp-2"), parties.allValues.map { party -> party.id })
}

@Test
fun `sendSignedContentEmails - skips a party with no address`() {
    doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
    doReturn(listOf(mandator, agentParty.copy(legalEmail = " "))).whenever(partyDao).findByContract(signedContract)

    assertEquals(1, service.sendSignedContentEmails("c-1", pdf))

    verify(signedMailet, times(1)).send(any(), any(), any(), any(), any())
}

@Test
fun `sendSignedContentEmails - a mandate's signer joins its conversation, the agent keeps the platform copy`() {
    val mandate = MandateEntity(id = 7L, tenantId = 1L, agentId = 20L)
    val agent = AgentEntity(id = 20L, party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible"))
    doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
    doReturn(listOf(mandator, agentParty)).whenever(partyDao).findByContract(signedContract)
    doReturn(mandate).whenever(mandateDao).findByContractId("c-1")
    doReturn(agent).whenever(agentService).findByIdOrNull(20L)

    service.sendSignedContentEmails("c-1", pdf)

    verify(signedMailet).send(eq(signedContract), eq(mandator), any(), eq(agent), eq(mandate))
    verify(signedMailet).send(eq(signedContract), eq(agentParty), any(), isNull(), isNull())
}

@Test
fun `sendSignedContentEmails - a failing party doesn't stop the others`() {
    doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
    doReturn(listOf(mandator, agentParty)).whenever(partyDao).findByContract(signedContract)
    doThrow(IllegalStateException("smtp down")).whenever(signedMailet)
        .send(any(), eq(mandator), any(), any(), any())

    assertEquals(1, service.sendSignedContentEmails("c-1", pdf))

    verify(signedMailet).send(any(), eq(agentParty), any(), any(), any())
}

@Test
fun `sendSignedContentEmails - a contract that is no longer signed sends nothing`() {
    doReturn(Optional.of(signedContract.copy(status = ContractStatus.CANCELLED))).whenever(dao).findById("c-1")

    assertEquals(0, service.sendSignedContentEmails("c-1", pdf))

    verify(signedMailet, never()).send(any(), any(), any(), any(), any())
}

@Test
fun `sendSignedContentEmails - the attachment is the stored PDF`() {
    doReturn(Optional.of(signedContract)).whenever(dao).findById("c-1")
    doReturn(listOf(mandator)).whenever(partyDao).findByContract(signedContract)

    service.sendSignedContentEmails("c-1", pdf)

    val attachment = argumentCaptor<EmailAttachment>()
    verify(signedMailet).send(any(), any(), attachment.capture(), any(), any())
    assertEquals("contrat-MNDT-2026-000001.pdf", attachment.firstValue.name)
    assertEquals("application/pdf", attachment.firstValue.contentType)
    assertContentEquals(pdf, attachment.firstValue.content)
}
```

In `SignedContractServiceTest`, add:

```kotlin
@Test
fun `the run that stores the PDF sends it`() {
    service.generate("c1")

    val sent = argumentCaptor<ByteArray>()
    verify(contractService).sendSignedContentEmails(eq("c1"), sent.capture())
    assertContentEquals(pdf, sent.firstValue)
}

@Test
fun `a run that loses the store sends nothing`() {
    doAnswer { invocation ->
        contract.copy(signedContentUrl = "https://s.com/other.pdf")
    }.whenever(contractService).setSignedContent(any(), any(), any())

    service.generate("c1")

    verify(contractService, never()).sendSignedContentEmails(any(), any())
}

@Test
fun `a failing e-mail keeps the PDF`() {
    doThrow(IllegalStateException("smtp down")).whenever(contractService).sendSignedContentEmails(any(), any())

    val url = service.generate("c1")

    assertNotNull(url)
    assertContentEquals(pdf, storage.files.getValue(url.removePrefix("https://s.com/")))
}

@Test
fun `generateMissing sends when it generates`() {
    doReturn(now).whenever(clock).millis()
    doReturn(listOf("c1")).whenever(contractService).findIdsWithoutSignedContent(any(), any())

    service.generateMissing()

    verify(contractService).sendSignedContentEmails(eq("c1"), any())
}
```

Add `import com.nhaarman.mockitokotlin2.doThrow`, `com.nhaarman.mockitokotlin2.times` if needed, and `kotlin.test.assertNotNull`. In the existing `assertNothingGenerated` helper, add `verify(contractService, never()).sendSignedContentEmails(any(), any())`, so the cases that generate nothing — including `signed content already generated` — also prove no e-mail is sent.

- [ ] **Step 2: Run them and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='ContractServiceTest,SignedContractServiceTest'`
Expected: compilation failure — `sendSignedContentEmails` and the `signedMailet` constructor parameter are unresolved.

- [ ] **Step 3: Implement `sendSignedContentEmails` and wire `generate`**

In `ContractService`, add `private val signedMailet: ContractSignedMailet,` after `signatureMailet`, import `ContractSignedMailet` and `EmailAttachment`, and add:

```kotlin
/**
 * E-mails the signed PDF of a SIGNED contract to each distinct party address that has one: the run that stored the
 * PDF calls it, so a contract is never sent twice. Returns how many e-mails were sent. One party's failure is
 * logged and doesn't stop the others. Called with `TenantContext` set.
 */
@Transactional
fun sendSignedContentEmails(id: String, pdf: ByteArray): Int {
    val contract = findById(id)
    if (contract.status != ContractStatus.SIGNED || contract.signedContentUrl == null) {
        return 0
    }
    val mandate = mandateDao.findByContractId(id)
    val agent = mandate?.agentId?.let { agentService.findByIdOrNull(it) }
    val attachment = EmailAttachment(
        name = "contrat-${contract.number}.pdf",
        content = pdf,
        contentType = "application/pdf",
    )
    return partyDao.findByContract(contract)
        .filter { party -> party.legalEmail.isNotBlank() }
        .distinctBy { party -> party.legalEmail.lowercase() }
        .count { party ->
            try {
                // A mandate's signing parties join its customer conversation; the agent party, and a lease, keep the platform copy
                val customerCopy = mandate != null && party.signatureRequired
                signedMailet.send(
                    contract = contract,
                    contractParty = party,
                    attachment = attachment,
                    agent = if (customerCopy) agent else null,
                    mandate = if (customerCopy) mandate else null,
                )
                true
            } catch (ex: Exception) {
                LOGGER.warn("Contract#$id - Unable to send the signed PDF to party#${party.id}", ex)
                false
            }
        }
}
```

In `SignedContractService.generate`, replace the final line with:

```kotlin
val url = storage.publicUrl(pdfPath).toString()
val signed = contractService.setSignedContent(id, url, ContractHasher.contentHash(pdf))
if (signed.signedContentUrl == url) {
    // This run stored the PDF: the only one that e-mails it, so a concurrent run can't duplicate the copies
    try {
        contractService.sendSignedContentEmails(id, pdf)
    } catch (ex: Exception) {
        LOGGER.warn("Contract#$id - Unable to e-mail the signed content", ex)
    }
}
return signed.signedContentUrl
```

- [ ] **Step 4: Run the tests and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest='ContractServiceTest,SignedContractServiceTest,ContractEventListenerTest,ContractJobsTest'`
Expected: PASS.

- [ ] **Step 5: Update the module instructions**

In `modules/ndopify-server/CLAUDE.md`:

1. In the contract **Signed PDF** paragraph, after the sentence ending "under the lock, first one wins." (the `setSignedContent` sentence), add:

> The run that wins also e-mails the PDF to every party whose `legalEmail` is set, once per distinct address
> (case-insensitive), through `ContractSignedMailet` / `mail/contract/signed.mjml` and
> `ContractService.sendSignedContentEmails`; a mandate's signing party joins its customer conversation in the agent's
> voice, the agent party and a lease keep the platform copy. Only the run whose URL was stored sends — a losing
> concurrent run sends nothing — and one party's failure is logged without stopping the others. A contract that
> already has its PDF is not regenerated nor re-sent.

2. In **Asynchronous e-mails**, add "the signed contract PDF" to the list of messages, add
`ContractService.sendSignedContentEmails` after `ContractService.sendSignatureRequestEmails`, and change "the signed PDF (`ContractSignedEvent` → `SignedContractService.generate`, not an e-mail, not transactional)" to "the signed PDF (`ContractSignedEvent` → `SignedContractService.generate`, which also e-mails it, not transactional)".

- [ ] **Step 6: Run the module's verification**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS, including ktlint, the tests and the coverage gate (needs the local MySQL the endpoint tests use).

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/ContractService.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractService.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/ContractServiceTest.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractServiceTest.kt \
        modules/ndopify-server/CLAUDE.md
git commit -m "feat(server): send the signed PDF from the run that stores it" -m "Refs #471" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```
