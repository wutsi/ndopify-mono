# Keep the e-mail buttons blue in every client — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every `ndopify-server` e-mail button carries its brand colours in the message itself — through the shared MJML button classes — so a client that ignores inline `!important` still paints the primary blue and the secondary white.

**Architecture:** The button tokens move once into `<mj-attributes>` in `mail/fragments/styles.mjml`, the head fragment every template includes; each `mj-button` names `button-primary` or `button-secondary` with `mj-class`, and `mail.css` stops colouring buttons. `MailButtonTemplateTest` renders the contract and Telegram e-mails and walks every template on the classpath, so a class-less button or a broken fragment include fails the build.

**Tech Stack:** Kotlin 2 / Spring Boot, MJML via `mjml-java` 1.0.5, Mustache partials, Jsoup, `kotlin.test`, Maven.

**Spec:** story [#470](https://github.com/wutsi/ndopify-mono/issues/470) (enriched body; the issue is the design document).

## Global Constraints

- SOC-1, SOC-2 — the button tokens live in the mail head fragment; a template only names a button class and never computes or re-declares a colour.
- DRY-1 — the seven button values (`background-color`, `color`, `border`, `border-radius`, `inner-padding`, `font-size`, `font-weight`) exist once, in `mail/fragments/styles.mjml`; no template, CSS rule or production code repeats them; the tests only assert the rendered result.
- KISS-1, KISS-5 — one fragment included by every template, built from the module's existing Mustache-partial + MJML `mj-attributes` pattern; no renderer config, script or dependency.
- TDD-1, TDD-2, TDD-3, TDD-4 — the template tests come first and assert the rendered HTML, with `kotlin.test` and Jsoup as the module already does.
- YAGNI-2 — delete the four dead `mail.css` button blocks and the inert `btn-primary` / `btn-secondary` `css-class` values; nothing else.
- DOC-3 — `modules/ndopify-server/CLAUDE.md`'s `platform/mail` bullet states the convention in the same PR as the behaviour.
- DS-1 — `#1d7edf` is `DESIGN.md`'s `colors.primary`; the radius (30px), padding (12px 24px) and type (15px, bold) are today's values. No new hex, size or spacing is introduced.
- WEB-5 — the French copy and every preview are unchanged; no date nor amount is touched.
- A11Y-4 — the button keeps the design system's colours; white on `#1d7edf` measures 4.12:1, which `DESIGN.md` ("Contrast notes") records and forbids changing silently. This change neither fixes nor worsens it.

## Review Focus

- A client that drops inline `!important` (classic Outlook / Word engine): the button's `bgcolor` and the anchor's `background`/`color` must already hold the brand values — Task 2's `the primary button carries its colours in the markup` and `the WhatsApp reply keeps its outline look` pin it.
- The tenant-voice variant of the four conditional templates (`contract/signature_request`, `visit/cancelled`, `visit/expired`, `visit/no_show`): its head must include the fragment too, or its primary button renders `#414141` — Task 1's include test and Task 2's tenant-voice render pin it.
- A new template's `<mj-button>` with no class (how the Telegram button was missed): the guard fails and names the file — Task 2's `every button names a shared class`.
- A template copied with its own `<mj-style>` head: the include test fails — Task 1's `every template includes the shared head`.
- A phone-width `nd-btn` button: the CSS cleanup could take the media query with it and clip the label — Task 2's `the mobile full-width rule survives`.

---

### Task 1: One shared head in every mail template

**Files:**
- Modify: `modules/ndopify-server/src/main/resources/mail/fragments/styles.mjml`
- Modify: the `<mj-head>` of every template under `modules/ndopify-server/src/main/resources/mail/` except the three files in `fragments/` — 25 of them inline `{{__css__}}` today and do not include the fragment; the 11 that already include it are left alone
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailButtonTemplateTest.kt` (create)

**Interfaces:**
- Consumes: `MailBodyResolver.resolve(path: String, context: Map<String, Any?>): String`.
- Produces: `MailButtonTemplateTest.mjml(): List<Path>` — every `/mail/**/*.mjml` on the test classpath, fragments included — and `templates(): List<Path>` — the same minus `fragments/`. The fragment defines the `mj-class` names `button-primary` and `button-secondary` used by Task 2.

- [ ] **Step 1: Write the failing shared-head test**

```kotlin
package com.wutsi.ndopify.platform.mail

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Every mail template takes its styles and button classes from the one shared head fragment, so a button's colours
 * cannot depend on a per-template copy.
 */
class MailButtonTemplateTest {
    // target/classes/mail: the mail.css anchor keeps the scan on the main resources, never the test ones
    private val mailDir: Path = Path.of(requireNotNull(javaClass.getResource("/mail/mail.css")).toURI()).parent

    private fun mjml(): List<Path> =
        Files.walk(mailDir).use { paths ->
            paths.filter { it.toString().endsWith(".mjml") }.sorted().toList()
        }

    private fun templates(): List<Path> = mjml().filterNot { it.startsWith(mailDir.resolve("fragments")) }

    @Test
    fun `every template includes the shared head`() {
        templates().forEach { file ->
            assertTrue(
                Files.readString(file).contains("{{> mail/fragments/styles.mjml}}"),
                "$file: the shared head fragment is missing",
            )
        }
    }
}
```

- [ ] **Step 2: Run it and watch it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=MailButtonTemplateTest`
Expected: FAIL on the first template that inlines `{{__css__}}`, e.g. `.../mail/agent/telegram_link.mjml: the shared head fragment is missing`; 25 templates are reported.

- [ ] **Step 3: Define the button classes in the shared fragment**

Prepend this block to `modules/ndopify-server/src/main/resources/mail/fragments/styles.mjml`, above its existing `<mj-style inline="inline">{{__css__}}</mj-style>`:

```xml
<!--
  The button tokens: the only place a mail button's colours, radius, padding and type live. A button names one of
  them with mj-class; css-class is for client CSS only (nd-btn makes it full width on a phone).
-->
<mj-attributes>
    <mj-class name="button-primary" background-color="#1d7edf" color="#ffffff" border-radius="30px"
              inner-padding="12px 24px" font-size="15px" font-weight="bold"/>
    <mj-class name="button-secondary" background-color="#ffffff" color="#1d7edf" border="1px solid #1d7edf"
              border-radius="30px" inner-padding="12px 24px" font-size="15px" font-weight="bold"/>
</mj-attributes>
```

- [ ] **Step 4: Give every template that one head include**

In the 25 templates that still inline the CSS (every `*.mjml` under `mail/` except the three in `mail/fragments/` and except those already including the fragment), replace

```xml
    <mj-head>
        <mj-style inline="inline">
            {{__css__}}
        </mj-style>
    </mj-head>
```

with

```xml
    <mj-head>
        {{> mail/fragments/styles.mjml}}
    </mj-head>
```

The four templates whose head branches on `agent_customer_email` keep their preview inside the branch and hoist the include out of it — replace the whole `<mj-head>` block with:

```xml
    <mj-head>
        {{> mail/fragments/styles.mjml}}
        {{#agent_customer_email}}
        <mj-preview>À signer avant le {{deadline}}</mj-preview>
        {{/agent_customer_email}}
    </mj-head>
```

using each template's own preview text:

- `mail/contract/signature_request.mjml` — `À signer avant le {{deadline}}`
- `mail/visit/cancelled.mjml` — `{{#visit_date}}{{visit_date}} à {{visit_time}} · {{/visit_date}}{{listing_title}}`
- `mail/visit/expired.mjml` — `Demande du {{requested_date}} · {{listing_title}}`
- `mail/visit/no_show.mjml` — `{{visit_date}} · {{listing_title}}`

- [ ] **Step 5: Run the test and see it pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=MailButtonTemplateTest`
Expected: PASS. Then confirm no template was missed:

```bash
grep -rL 'mail/fragments/styles.mjml' modules/ndopify-server/src/main/resources/mail --include='*.mjml' | grep -v '/fragments/'
```

Expected: no output.

- [ ] **Step 6: Run the existing mail tests**

Run: `cd modules/ndopify-server && mvn test -Dtest='*TemplateTest,AgentFooterLayoutTest,AgentSignatureTest'`
Expected: PASS — this task changes no rendered output, only where the head comes from.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/main/resources/mail \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailButtonTemplateTest.kt
git commit -m "refactor(server): take the mail head from one shared fragment" -m "Refs #470" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 2: Colour the buttons through their shared class

**Files:**
- Modify: every `<mj-button>` in `modules/ndopify-server/src/main/resources/mail/**/*.mjml` (37 in templates) and the one in `modules/ndopify-server/src/main/resources/mail/fragments/whatsapp-reply.mjml`
- Modify: `modules/ndopify-server/src/main/resources/mail/mail.css:20-50` (the four `.btn-primary` / `.btn-secondary` blocks)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailButtonTemplateTest.kt`

**Interfaces:**
- Consumes: the `mj-class` names `button-primary` and `button-secondary` from Task 1; `MailBodyResolver.resolve`.
- Produces: every rendered button's container `td` carries the class's `bgcolor`, `border`, `border-radius` and padding; its anchor carries the class's `background`, `color`, font size and weight. No `!important` on a button element.

- [ ] **Step 1: Extend the test with the colour and guard cases**

Add the resolver field and its imports (`com.github.mustachejava.DefaultMustacheFactory`, `com.github.mustachejava.resolver.ClasspathResolver`, `com.wutsi.ndopify.platform.mail.filter.MailFilterNull`, `dev.jcputney.mjml.MjmlRenderer`, `org.jsoup.Jsoup`, `org.jsoup.nodes.Element`, `kotlin.test.assertEquals`, `kotlin.test.assertFalse`, `kotlin.test.assertNotNull`, `kotlin.test.assertTrue`), then:

```kotlin
    private val resolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    private val buttonTag = Regex("<mj-button\\b[\\s\\S]*?>")

    private val context = mapOf(
        "tenant_name" to "Ndopify",
        "recipient_name" to "Ray Sponsible",
        "contract_type" to "Contrat de bail",
        "contract_number" to "BAIL-2026-000042",
        "deadline" to "01/01/2027",
        "sign_url" to "https://sign.ndopify.com/sign/cp-1",
        "agent_full_name" to "Kim Possible",
        "agent_whatsapp" to "+237 6 99 00 00 01",
        "agent_whatsapp_url" to "https://wa.me/237699000001",
        "agent_whatsapp_reply_url" to "https://wa.me/237699000001?text=Bonjour",
        "agent_customer_email" to true,
        "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
    )

    private fun style(element: Element): String = element.attr("style").replace(" ", "")

    @Test
    fun `every button names a shared class and no button carries its own colours`() {
        mjml().forEach { file ->
            buttonTag.findAll(Files.readString(file)).forEach { match ->
                val tag = match.value
                assertTrue(
                    tag.contains("mj-class=\"button-primary\"") || tag.contains("mj-class=\"button-secondary\""),
                    "$file: a button names no shared class: $tag",
                )
                assertFalse(
                    tag.contains("background-color=") || tag.contains("color=") || tag.contains("border="),
                    "$file: a button declares its own colours: $tag",
                )
            }
        }
    }

    @Test
    fun `the primary button carries its colours in the markup`() {
        val doc = Jsoup.parse(resolver.resolve("/mail/contract/signature_request.mjml", context))
        val link = assertNotNull(doc.selectFirst("a[href='https://sign.ndopify.com/sign/cp-1']"))
        val cell = assertNotNull(link.parent())

        assertEquals("#1d7edf", cell.attr("bgcolor"))
        assertTrue(style(cell).contains("background:#1d7edf"))
        assertTrue(style(cell).contains("border-radius:30px"))
        assertTrue(style(link).contains("color:#ffffff"))
        assertTrue(style(link).contains("background:#1d7edf"))
        assertFalse(style(cell).contains("!important"))
        assertFalse(style(link).contains("!important"))
        assertFalse(doc.html().contains("bgcolor=\"#414141\""))
    }

    @Test
    fun `the tenant voice keeps the same primary button`() {
        val tenantVoice = context - "agent_full_name" - "agent_whatsapp" - "agent_whatsapp_url" -
            "agent_whatsapp_reply_url" - "agent_customer_email"
        val doc = Jsoup.parse(resolver.resolve("/mail/contract/signature_request.mjml", tenantVoice))
        val cell = assertNotNull(
            assertNotNull(doc.selectFirst("a[href='https://sign.ndopify.com/sign/cp-1']")).parent(),
        )

        assertEquals("#1d7edf", cell.attr("bgcolor"))
        assertFalse(doc.html().contains("bgcolor=\"#414141\""))
    }

    @Test
    fun `the WhatsApp reply keeps its outline look`() {
        val doc = Jsoup.parse(resolver.resolve("/mail/contract/signature_request.mjml", context))
        val link = assertNotNull(doc.selectFirst("a[href^='https://wa.me/237699000001?text=']"))
        val cell = assertNotNull(link.parent())

        assertEquals("#ffffff", cell.attr("bgcolor"))
        assertTrue(style(cell).contains("border:1pxsolid#1d7edf"))
        assertTrue(style(link).contains("color:#1d7edf"))
        assertTrue(style(link).contains("background:#ffffff"))
        assertFalse(style(cell).contains("!important"))
        assertFalse(style(link).contains("!important"))
    }

    @Test
    fun `the Telegram link button is a primary button`() {
        val telegram = mapOf(
            "tenant_name" to "Ndopify",
            "recipient_name" to "Kim Possible",
            "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
            "telegram_link" to "https://t.me/ndopify_bot?start=abc",
            "ttl" to "15",
        )
        val doc = Jsoup.parse(resolver.resolve("/mail/agent/telegram_link.mjml", telegram))
        val link = assertNotNull(doc.selectFirst("a[href='https://t.me/ndopify_bot?start=abc']"))
        val cell = assertNotNull(link.parent())

        assertEquals("#1d7edf", cell.attr("bgcolor"))
        assertTrue(style(link).contains("color:#ffffff"))
    }

    @Test
    fun `the mobile full-width rule survives`() {
        val html = resolver.resolve("/mail/contract/signature_request.mjml", context)

        assertTrue(html.contains(".nd-btn a"))
        assertTrue(html.contains("width: 100% !important"))
    }
```

- [ ] **Step 2: Run the tests and watch them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=MailButtonTemplateTest`
Expected: FAIL — `every button names a shared class…` on the first tag without `mj-class`; the colour tests report `expected:<#1d7edf> but was:<#414141>`.

- [ ] **Step 3: Name the class on every button**

In every `<mj-button …>` under `mail/`:

- add `mj-class="button-primary"`, and
- replace a leftover `css-class="btn-primary nd-btn"` with `css-class="nd-btn"`, `css-class="btn-primary"` with nothing, and the same for `btn-secondary`.

The only secondary is `mail/fragments/whatsapp-reply.mjml`: it gets `mj-class="button-secondary" css-class="nd-btn"`. `mail/agent/telegram_link.mjml`'s *Connecter Telegram* gains `mj-class="button-primary"` (it has no `css-class` today). `align="center"` and every other attribute stay.

- [ ] **Step 4: Delete the CSS button overrides**

In `mail/mail.css`, delete these four rules and nothing else (the `.nd-btn` media query stays in `fragments/styles.mjml`):

```css
.btn-primary td {
  background-color: white !important;
}

.btn-primary a {
    display: inline-block !important;
    background-color: #1d7edf !important;
    color: #ffffff !important;
    font-size: 15px !important;
    font-weight: bold !important;
    border-radius: 30px !important;
    padding: 12px 24px !important;
    text-decoration: none !important;
}

.btn-secondary td {
    background-color: #ffffff !important;
}

.btn-secondary a {
    display: inline-block !important;
    background-color: #ffffff !important;
    color: #1d7edf !important;
    border: 1px solid #1d7edf !important;
    font-size: 15px !important;
    font-weight: bold !important;
    border-radius: 30px !important;
    padding: 12px 24px !important;
    text-decoration: none !important;
}
```

- [ ] **Step 5: Run the tests and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=MailButtonTemplateTest`
Expected: PASS (all seven tests).

- [ ] **Step 6: Run the whole mail suite**

Run: `cd modules/ndopify-server && mvn test -Dtest='*TemplateTest,*MailetTest,AgentFooterLayoutTest,AgentSignatureTest'`
Expected: PASS — the French copy, previews, agent footer and the other `mail.css` rules are untouched.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/main/resources/mail \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailButtonTemplateTest.kt
git commit -m "fix(server): colour the e-mail buttons through their MJML class" -m "Refs #470" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```

---

### Task 3: Document the convention and verify the module

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md` (the `platform/mail` bullet, under *Domains in `ndopify-server`*)

- [ ] **Step 1: State the convention in the module instructions**

In the `platform/mail` bullet, after the sentence about the templates under `src/main/resources/mail/`, add:

> Every template's `<mj-head>` includes `fragments/styles.mjml`, which holds the inline `mail.css` and the mail button tokens as `mj-class` `button-primary` / `button-secondary`; every `mj-button` names one of them, and `mail.css` never colours a button (a client that drops inline `!important` would render MJML's grey default). `css-class="nd-btn"` alone carries the phone full-width rule.

- [ ] **Step 2: Run the module's verification**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS, including ktlint, the tests and the coverage gate (needs the local MySQL the module's endpoint tests use).

- [ ] **Step 3: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md
git commit -m "docs(server): state the mail button convention" -m "Refs #470" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```
