# The signed contract PDF prints on white — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The signed contract PDF prints the contract on a white page, without the e-mail's blue page background, rounded white card or card padding.

**Architecture:** `ndopify-server` only. `SignedContractRenderer` already builds a print document from the contract HTML; `render` strips the mail pipeline's `.body` and `.main-content` inline chrome from the parsed document (a PDF stylesheet cannot override inline `!important`), then renders the body and the signatures as before. A rasterizing regression test renders the real mandate template long enough for several pages and asserts no `#dbeafe` pixel on any page.

**Tech Stack:** Kotlin 2 / Spring Boot, Flying Saucer 9.x (OpenPDF), MJML (`jcputney`) + Mustache, Jsoup, Apache PDFBox (test scope), `kotlin.test`, Maven. Run from `modules/ndopify-server`.

**Spec:** story [#482](https://github.com/wutsi/ndopify-mono/issues/482) — the enriched issue body is the design document (context, decisions, acceptance criteria, assumptions). `UI: no`, `Shared code: none`.

## Global Constraints

- `modules/ndopify-server` only: no `ndopify-dto`, no `ndopify-web-core`, no `pom.xml` version change, no web app, no endpoint, no new dependency.
- SOC-1, SOC-4 — the PDF's print presentation stays in `contract/server/service`; `mail/mail.css` and the mail templates are untouched, so one package changes.
- DRY-1 — the mail chrome (its colours and paddings) stays owned by `mail/mail.css`; the renderer removes it from its input rather than copying those values into a second stylesheet.
- KISS-1, KISS-5 — the existing Jsoup parse step in `render` and the existing PDFBox test dependency are reused; no new resource, template, configuration flag or renderer.
- TDD-1, TDD-2, TDD-4 — the regression test is written first and fails on the blue; it asserts the rendered PDF (observable behaviour) through `kotlin.test` and PDFBox, as `SignedContractRendererTest` already does.
- YAGNI-1, YAGNI-2 — no backfill, no config key, no e-mail / e-signature / stored-content change, no dead code.
- DOC-3 — `modules/ndopify-server/CLAUDE.md`'s *Signed PDF* paragraph states the print behaviour in the same PR.
- BIND-1 — the existing mail pipeline, `SignedContractRenderer` and PDFBox are used as they are; no new mechanism.
- DS-1 — the page uses the design system's Background token (`#ffffff`); the reset introduces no new colour.
- The contract's French copy, formatted dates and amounts, fonts, signature block and QR codes are unchanged.

## Review Focus

- The mail CSS is inlined on `.body` / `.main-content` with `!important`: a rule added to the renderer's `CSS` constant does not remove the blue (that is today's bug). The fix must remove the chrome from the parsed DOM — Task 1's `render prints every contract page on a white page` fails while the inline styles stay.
- A contract spanning several pages: the chrome is painted on every page it covers, not only the first — Task 1's test renders a long comment (`repeat(300)`) and checks every page.
- The contract body after its wrapper style is removed: headings, divider, lists, DejaVu text and the signature blocks must still render — the existing `render keeps the body and drops the head`, `render adds one block per signature`, `renders the mandate contract template` and `renders non-latin1 characters`.
- A content without `.body` / `.main-content` (a legacy or `POST /v1/contracts/{id}/content` document): the strip must be inert, not blank the document — the existing `render keeps the body and drops the head`.
- The e-mail templates: they keep the blue page and the rounded white card, so `mail.css` and the templates must not change — the module's template tests in Task 1's verification step.

---

### Task 1: Strip the mail page chrome from the signed PDF

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRenderer.kt` (the `render` method)
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRendererTest.kt`
- Modify: `modules/ndopify-server/CLAUDE.md` (*Signed PDF*, under the `contract` domain)

**Interfaces:**
- Consumes: `MailBodyResolver.resolve(path: String, context: Map<String, Any?>): String`; `SignedContractRenderer.render(contentHtml: String, signatures: List<SignatureBlock>): ByteArray` (unchanged signature); PDFBox `Loader.loadPDF` and `PDFRenderer`.
- Produces: no API change. Every page of the rendered PDF has a white printable area; the content's `.body` / `.main-content` elements are left without a `style` attribute.

- [ ] **Step 1: Share the contract template fixture and write the failing test**

In `SignedContractRendererTest`, add the import `org.apache.pdfbox.rendering.PDFRenderer`, add the resolver and a `mandateContract` helper, and replace the inline template resolution of the existing `renders the mandate contract template` test with it:

```kotlin
    private val contractResolver = MailBodyResolver(
        renderer = MjmlRenderer.create(),
        mustache = DefaultMustacheFactory(ClasspathResolver()),
        filters = listOf(MailFilterNull()),
    )

    // The real mandate template with the mail pipeline's CSS inlined: the signed PDF's actual input
    private fun mandateContract(comments: String? = null): String =
        contractResolver.resolve(
            "/mandate/contract/search.mjml",
            mapOf(
                "contract_number" to "MNDT-2026-000001",
                "contract_date" to "17/10/2026",
                "duration_months" to "6",
                "client_name" to "Ray Sponsible",
                "tenant_name" to "Ndopify",
                "property_type" to "Appartement",
                "city" to "Yaoundé",
                "budget" to "150 000 XAF / mois",
                "has_contact" to (comments != null),
                "comments" to comments,
            ),
        )

    @Test
    fun `render prints every contract page on a white page`() {
        // A long contact comment makes the contract span several pages
        val pdf = renderer.render(
            mandateContract("Le mandant souhaite un bien calme et lumineux. ".repeat(300)),
            listOf(block("Ray Sponsible", 'a')),
        )

        Loader.loadPDF(pdf).use { doc ->
            assertTrue(doc.numberOfPages > 1)
            val pdfRenderer = PDFRenderer(doc)
            (0 until doc.numberOfPages).forEach { page ->
                val image = pdfRenderer.renderImageWithDPI(page, 72)
                val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
                assertEquals(
                    0,
                    pixels.count { rgb -> (rgb and 0xFFFFFF) == 0xDBEAFE },
                    "page ${page + 1} still carries the mail's blue background",
                )
            }
        }
    }
```

In the existing `renders the mandate contract template` test, change the opening to:

```kotlin
    @Test
    fun `renders the mandate contract template`() {
        val html = mandateContract()
```

and delete its inline `MailBodyResolver(...).resolve(...)` block; the rest of the test is unchanged.

- [ ] **Step 2: Run the test and watch it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=SignedContractRendererTest`
Expected: FAIL on `render prints every contract page on a white page` with `page 1 still carries the mail's blue background: expected:<0> but was:<...>`; every other test in the class passes.

- [ ] **Step 3: Strip the chrome from the parsed contract**

In `SignedContractRenderer.render`, after `removeComments(source.body())` and before the `// A document of our own` block, insert:

```kotlin
        // The mail pipeline's page chrome is inline (!important): a PDF rule cannot override it. Drop the blue .body
        // page and the rounded white .main-content card with their paddings, so the contract prints on the page's white.
        source.select(".body, .main-content").forEach { element -> element.removeAttr("style") }
```

Do not change the `CSS` constant: a rule there loses to the inline `!important` declarations.

- [ ] **Step 4: Run the tests and see them pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=SignedContractRendererTest`
Expected: PASS, all tests in the class, including the multi-page white-page test.

- [ ] **Step 5: State the print behaviour in the module instructions**

In `modules/ndopify-server/CLAUDE.md`, in the *Signed PDF* paragraph of the `contract` domain, replace

```text
`SignedContractRenderer` renders its `<body>` (head
  dropped) plus one signature block per party that signed
```

with

```text
`SignedContractRenderer` renders its `<body>` (head
  dropped, and the mail pipeline's page chrome — the blue `.body` page and the rounded white `.main-content` card —
  stripped) plus one signature block per party that signed
```

Keep the paragraph's line wrapping and the rest of its text.

- [ ] **Step 6: Run the renderer and mail-template suites**

Run: `cd modules/ndopify-server && mvn test -Dtest='SignedContractRendererTest,*TemplateTest'`
Expected: PASS — the mail templates still render their blue page and white card (`mail.css` untouched), and the contract renderer's content and signature tests are unchanged.

- [ ] **Step 7: Run the module's verification**

Run: `cd modules/ndopify-server && mvn verify`
Expected: PASS, including ktlint, the tests and the coverage gate. The endpoint tests need the local MySQL the module's tests use.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRenderer.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/service/SignedContractRendererTest.kt \
  modules/ndopify-server/CLAUDE.md
git commit -m "fix(server): print the signed contract PDF on white" -m "Refs #482" \
  -m $'Co-authored-by: OpenCode <noreply@opencode.ai>\nAI-Agent: developer\nAI-Model: <provider/model>'
```
