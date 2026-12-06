# The Offer and Contract E-mails' Copyable Link — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Below the *Lire l'offre* and *Lire et signer le contrat* buttons, the offer and contract e-mails show the same
address as readable, copyable text, from one shared fragment, so a customer whose client blocks the button's new
window can still open the page.

**Architecture:** One Mustache partial, `mail/fragments/link-fallback.mjml`, renders a French line and the URL as an
anchor whenever its `link_url` context key is set; `OfferSentMailet` and `ContractSignatureMailet` pass the same URL
they already give their button, and `mail.css` gives the anchor the muted grey and a `word-break`. The offer and
contract templates include the fragment inside their existing `{{#offer_url}}` / `{{#sign_url}}` sections, so a tenant
without a portal renders neither the button nor the fallback.

**Tech Stack:** Kotlin 2 / Spring Boot, MJML (jcputney) + Mustache partials, `mail.css` inlined through
`mail/fragments/styles.mjml`, Jsoup, `kotlin.test`, Maven. Run from `modules/ndopify-server`.

**Spec:** story [#551](https://github.com/wutsi/ndopify-mono/issues/551) — the enriched issue body is the design
document (context, AC-1..AC-6, assumptions). `UI: no`, `Shared code: none`: no page, no PRD prototype delta, no
`ndopify-dto` change. PRD-001's prototype draws the offer pages, not e-mails.

## Acceptance criteria → tests

| AC | Pinned by |
|---|---|
| AC-1 | Task 1 `OfferSentTemplateTest` (`the link is under the button as copyable text`); Task 1 `OfferSentMailetTest` (`the button and its fallback point to the offer's page on the portal`) |
| AC-2 | Task 2 `ContractSignatureTemplateTest` (`the link is under the button as copyable text, in both voices`); Task 2 `ContractSignatureMailetTest` (`send signature request to the party` expected context) |
| AC-3 | Task 1 / Task 2 `no url - no fallback` and `no sign url - no fallback, in both voices`; the mailet tests with a null portal |
| AC-4 | Task 1 creates the one fragment; Task 2 includes it; both template tests assert the same copy |
| AC-5 | Task 1 `the long address wraps` and the two `mail.css` rules |
| AC-6 | Tasks 1–2 |

## Global Constraints

- SOC-1, SOC-2 — the fallback's sentence and markup have one home, the fragment; a mailet supplies the URL only,
  never markup.
- DRY-1 — the sentence, the URL markup and the muted style exist once; each mailet computes its URL once and maps it
  to both context keys.
- KISS-1, KISS-5 — a Mustache partial takes no argument: one context key is the simplest sharing, following
  `whatsapp-reply.mjml`'s partial + `mail.css` pattern. No resolver change, no dependency.
- TDD-2, TDD-3 — assert the rendered HTML with Jsoup and `kotlin.test`, as `ContractSignatureTemplateTest` and
  `AgentFooterLayoutTest` already do.
- TDD-4 — this is a bug fix: write the failing regression test before each template change.
- YAGNI-1 — only the offer and contract signature e-mails; every other button e-mail stays byte-identical.
- DOC-2, DOC-3 — `OfferSentMailet`'s KDoc names the fallback in the same change; no agent instructions change (the
  behaviour lives in the KDoc, the tests and this plan).
- DS-1 — the muted grey `#64748b` and 13px already exist in the module's mails (the agent footer's *Envoyé via*
  line); no new colour, size or spacing is introduced.
- WEB-3, WEB-5, A11Y-4 — French copy; the long URL wraps inside the card on a phone instead of widening it;
  `#64748b` on white measures 4.76:1 and the address stays real selectable text, not colour-only.

## Review Focus

- A long offer URL on a 320px screen: it must wrap inside the white card — Task 1 `the long address wraps`.
- The contract's tenant voice (`agent_customer_email` absent): the fallback must render there too — Task 2 `the link
  is under the button as copyable text, in both voices`.
- A tenant without `eSignaturePortalUrl`: no button and no orphaned sentence — Task 1 / Task 2 `no url - no
  fallback` and the mailet tests.
- The mailet passing a different URL to the fallback than to the button: the text would name another address — each
  mailet test asserts `link_url` equals the button's URL.
- A class-only style the client ignores: `word-break` must be inlined in the rendered anchor — Task 1's style
  assertion reads the `style` attribute.

---

### Task 1: The offer e-mail's copyable link

**Files:**
- Create: `modules/ndopify-server/src/main/resources/mail/fragments/link-fallback.mjml`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferSentTemplateTest.kt`
- Modify: `modules/ndopify-server/src/main/resources/mail/mail.css` (append the two rules)
- Modify: `modules/ndopify-server/src/main/resources/mail/offer/sent.mjml` (the `{{#offer_url}}` block)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferSentMailet.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferSentMailetTest.kt`

**Interfaces:**
- Consumes: `MailBodyResolver.resolve(path: String, context: Map<String, Any?>): String`;
  `OfferSentMailet.send(offer: OfferEntity, customer: CustomerEntity, agent: AgentEntity)`.
- Produces: the mail context key `link_url: String?` — the same value as `offer_url`; the partial
  `/mail/fragments/link-fallback.mjml`, which renders nothing without `link_url` and otherwise emits a
  `div.link-fallback`-bearing note holding an `a.link-fallback-url` whose `href` and text are `link_url`; the
  `mail.css` rule `.link-fallback-url` (`color: #64748b`, `word-break: break-all`). Task 2 consumes all three.

- [ ] **Step 1: Write the failing offer template test**

Create `OfferSentTemplateTest`, mirroring `ContractSignatureTemplateTest`'s resolver:

```kotlin
package com.wutsi.ndopify.offer.server.mail

import com.github.mustachejava.DefaultMustacheFactory
import com.github.mustachejava.resolver.ClasspathResolver
import com.wutsi.ndopify.platform.mail.MailBodyResolver
import com.wutsi.ndopify.platform.mail.filter.MailFilterNull
import dev.jcputney.mjml.MjmlRenderer
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Renders the buyer's offer e-mail, which [OfferSentMailetTest] doesn't (its resolver is a mock). */
class OfferSentTemplateTest {
    private val resolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    private val offerUrl = "https://sign.ndopify.com/offers/5c4f3e2d-1b0a-4f9e-8d7c-6b5a4f3e2d1c"

    private val context = mapOf(
        "tenant_name" to "Ndopify",
        "recipient_name" to "Ray Sponsible",
        "listing_title" to "Synthetic apartment",
        "offer_number" to "OFF-2026-000100",
        "deadline" to "12/12/2026",
        "offer_url" to offerUrl,
        "link_url" to offerUrl,
        "agent_full_name" to "Kim Possible",
        "agent_whatsapp" to "+237 6 99 00 00 01",
        "agent_whatsapp_url" to "https://wa.me/237699000001",
        "agent_whatsapp_reply_url" to "https://wa.me/237699000001?text=Bonjour",
        "agent_customer_email" to true,
        "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
    )

    private fun render(context: Map<String, Any?> = this.context): Document =
        Jsoup.parse(resolver.resolve("/mail/offer/sent.mjml", context))

    @Test
    fun `the link is under the button as copyable text`() {
        val links = render().select("a[href='$offerUrl']")

        assertEquals(2, links.size, "the button and the fallback link")
        assertTrue(links.first().text().contains("Lire l'offre"), "the button comes first")
        assertEquals(offerUrl, links.last().text(), "the fallback shows the address itself")
        val note = assertNotNull(links.last().closest(".link-fallback"), "the fallback line is missing")
        assertTrue(note.text().contains("Copiez ce lien dans votre navigateur"))
    }

    @Test
    fun `the long address wraps`() {
        val fallback = assertNotNull(render().selectFirst("a.link-fallback-url"), "the fallback link is missing")

        assertTrue(
            fallback.attr("style").replace(" ", "").contains("word-break:break-all"),
            "the address cannot wrap",
        )
    }

    @Test
    fun `no url - no fallback`() {
        val doc = render(context - "offer_url" - "link_url")

        assertEquals(0, doc.select("a[href='$offerUrl']").size)
        assertTrue(doc.select("a.link-fallback-url").isEmpty())
        assertFalse(doc.text().contains("Copiez ce lien"))
    }
}
```

- [ ] **Step 2: Run it to see it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferSentTemplateTest`
Expected: FAIL — `the link is under the button as copyable text` finds 1 anchor, not 2.

- [ ] **Step 3: Create the shared fragment**

`mail/fragments/link-fallback.mjml`:

```mjml
{{#link_url}}
<!-- The button opens a new window, which Outlook on the web may block: the address stays readable and copyable. -->
<mj-text css-class="link-fallback" font-size="13px" color="#64748b" align="center">
    Le bouton ne s'ouvre pas&#160;? Copiez ce lien dans votre navigateur&#160;:
    <a class="link-fallback-url" href="{{link_url}}">{{link_url}}</a>
</mj-text>
{{/link_url}}
```

Append to `mail/mail.css`, after `.text-primary`:

```css
.link-fallback {
    color: #64748b !important;
    font-size: 13px !important;
    line-height: 1.5 !important;
}

.link-fallback-url {
    color: #64748b !important;
    word-break: break-all !important;
}
```

`#64748b` is the muted grey the agent footer already uses; nothing new is introduced.

- [ ] **Step 4: Include it under the offer button**

In `mail/offer/sent.mjml`, inside the existing `{{#offer_url}}` block, put the include between the button and the
spacer:

```mjml
                    {{#offer_url}}
                    <mj-button mj-class="button-primary" href="{{offer_url}}" css-class="nd-btn" align="center">
                        Lire l'offre
                    </mj-button>
                    {{> mail/fragments/link-fallback.mjml}}
                    <mj-spacer/>
                    {{/offer_url}}
```

- [ ] **Step 5: Run the template test to see it pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferSentTemplateTest`
Expected: PASS (3 tests).

- [ ] **Step 6: Pin the fallback's URL in the mailet test**

In `OfferSentMailetTest`, replace the `one button to the offer's page on the portal` and `no portal - no button` tests
with:

```kotlin
    @Test
    fun `the button and its fallback point to the offer's page on the portal`() {
        mailet.send(offer, customer, agent)

        assertEquals("https://sign.ndopify.com/offers/5c4f3e2d-1b0a-4f9e-8d7c-6b5a4f3e2d1c", context()["offer_url"])
        assertEquals(context()["offer_url"], context()["link_url"])
    }

    @Test
    fun `no portal - no button nor fallback`() {
        doReturn(tenant.copy(eSignaturePortalUrl = null)).whenever(tenantService).findById(1L)

        mailet.send(offer, customer, agent)

        assertNull(context()["offer_url"])
        assertNull(context()["link_url"])
    }
```

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferSentMailetTest`
Expected: FAIL — `link_url` is null while `offer_url` is set.

- [ ] **Step 7: Pass the URL once to both keys**

In `OfferSentMailet.send`, compute the URL before the `Email(...)` and use it for both keys:

```kotlin
        val offerUrl = tenant.eSignaturePortalUrl?.let { url ->
            url.removeSuffix("/") + "/offers/" + offer.linkId
        }
```

then in the context replace the `"offer_url" to tenant.eSignaturePortalUrl?.let { ... }` expression with:

```kotlin
                        "offer_url" to offerUrl,
                        "link_url" to offerUrl,
```

Update the KDoc's sentence to name the fallback: *“…with one button to the offer's page on the e-signature portal,
`{eSignaturePortalUrl}/offers/{linkId}` (none without the tenant's portal URL), and the same address below it as
copyable text, so a client that blocks the button's new window still has the link.”*

- [ ] **Step 8: Run both offer test classes to see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferSentMailetTest,OfferSentTemplateTest`
Expected: PASS.

- [ ] **Step 9: Commit**

```bash
git add modules/ndopify-server/src/main/resources/mail/fragments/link-fallback.mjml \
  modules/ndopify-server/src/main/resources/mail/mail.css \
  modules/ndopify-server/src/main/resources/mail/offer/sent.mjml \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mail/OfferSentMailet.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferSentTemplateTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/mail/OfferSentMailetTest.kt
git commit -m "fix(server): show the offer e-mail's link as text"
```

---

### Task 2: The contract e-mail's copyable link, in both voices

**Files:**
- Modify: `modules/ndopify-server/src/main/resources/mail/contract/signature_request.mjml` (the `{{#sign_url}}`
  block)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureMailet.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureTemplateTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureMailetTest.kt`

**Interfaces:**
- Consumes: Task 1's partial, `.link-fallback-url` rule and `link_url` key.
- Produces: `ContractSignatureMailet` sets `link_url` to the same `sign_url` value it already computes; the contract
  template renders the fallback in both `agent_customer_email` variants.

- [ ] **Step 1: Add the failing contract template tests**

In `ContractSignatureTemplateTest`, add `"link_url" to "https://sign.ndopify.com/sign/cp-1"` to `context`, then add:

```kotlin
    @Test
    fun `the link is under the button as copyable text, in both voices`() {
        val voices = listOf(context, context - "agent_full_name" - "agent_whatsapp" - "agent_whatsapp_url" -
            "agent_whatsapp_reply_url" - "agent_customer_email")

        voices.forEach { voice ->
            val links = Jsoup.parse(resolver.resolve("/mail/contract/signature_request.mjml", voice))
                .select("a[href='https://sign.ndopify.com/sign/cp-1']")

            assertEquals(2, links.size, "the button and the fallback link")
            assertTrue(links.first().text().contains("Lire et signer le contrat"), "the button comes first")
            assertEquals("https://sign.ndopify.com/sign/cp-1", links.last().text(), "the address itself")
            val note = assertNotNull(links.last().closest(".link-fallback"), "the fallback line is missing")
            assertTrue(note.text().contains("Copiez ce lien dans votre navigateur"))
        }
    }

    @Test
    fun `no sign url - no fallback, in both voices`() {
        val voices = listOf(context, context - "agent_full_name" - "agent_whatsapp" - "agent_whatsapp_url" -
            "agent_whatsapp_reply_url" - "agent_customer_email")

        voices.forEach { voice ->
            val doc = Jsoup.parse(
                resolver.resolve("/mail/contract/signature_request.mjml", voice - "sign_url" - "link_url"),
            )

            assertEquals(0, doc.select("a[href='https://sign.ndopify.com/sign/cp-1']").size)
            assertTrue(doc.select("a.link-fallback-url").isEmpty())
            assertFalse(doc.text().contains("Copiez ce lien"))
        }
    }
```

Run: `cd modules/ndopify-server && mvn test -Dtest=ContractSignatureTemplateTest`
Expected: FAIL — one anchor, not two, in both voices.

- [ ] **Step 2: Include the fragment in both variants**

In `mail/contract/signature_request.mjml`, put the include after the variant if/else, still inside `{{#sign_url}}`:

```mjml
                    {{#sign_url}}
                    {{#agent_customer_email}}
                    <!-- Button with class for CSS injection -->
                    <mj-button mj-class="button-primary" href="{{sign_url}}" css-class="nd-btn" align="center">
                        Lire et signer le contrat
                    </mj-button>
                    {{/agent_customer_email}}
                    {{^agent_customer_email}}
                    <mj-spacer/>
                    <mj-button mj-class="button-primary" href="{{sign_url}}" align="center">
                        Lire et signer le contrat
                    </mj-button>
                    <mj-spacer/>
                    {{/agent_customer_email}}
                    {{> mail/fragments/link-fallback.mjml}}
                    {{/sign_url}}
```

Run: `cd modules/ndopify-server && mvn test -Dtest=ContractSignatureTemplateTest`
Expected: PASS.

- [ ] **Step 3: Pin the fallback's URL in the mailet test**

In `ContractSignatureMailetTest`, add `"link_url" to "https://sign.ndopify.com/sign/cp-1",` to the expected map of
`send signature request to the party`, and replace `no sign button without eSignature portal` with:

```kotlin
    @Test
    fun `no sign button nor fallback without the eSignature portal`() {
        doReturn(tenant.copy(eSignaturePortalUrl = null)).whenever(tenantService).findById(1L)

        mailet.send(contract, party)

        val context = argumentCaptor<Map<String, Any?>>()
        verify(mailBodyResolver).resolve(any(), context.capture())
        assertNull(context.firstValue["sign_url"])
        assertNull(context.firstValue["link_url"])
    }
```

Run: `cd modules/ndopify-server && mvn test -Dtest=ContractSignatureMailetTest`
Expected: FAIL — the expected context has no `link_url`.

- [ ] **Step 4: Pass the URL once to both keys**

In `ContractSignatureMailet.send`, compute the URL before the `Email(...)`:

```kotlin
        val signUrl = tenant.eSignaturePortalUrl?.let { url -> "$url/sign/${contractParty.id}" }
```

and in the context replace `"sign_url" to tenant.eSignaturePortalUrl?.let { ... }` with:

```kotlin
                        "sign_url" to signUrl,
                        "link_url" to signUrl,
```

- [ ] **Step 5: Run all four test classes to see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=OfferSentTemplateTest,OfferSentMailetTest,ContractSignatureTemplateTest,ContractSignatureMailetTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/resources/mail/contract/signature_request.mjml \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureMailet.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureTemplateTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/mail/ContractSignatureMailetTest.kt
git commit -m "fix(server): show the contract e-mail's link as text"
```

---

## Verification

- `cd modules/ndopify-server && mvn test -Dtest=OfferSentTemplateTest,OfferSentMailetTest,ContractSignatureTemplateTest,ContractSignatureMailetTest`
- `cd modules/ndopify-server && mvn validate` (ktlint).
- A rendered check: the offer body has exactly two anchors on the offer URL — the *Lire l'offre* button, then the
  address as text; the contract body does the same in both voices; neither renders anything with the tenant's portal
  URL unset.
