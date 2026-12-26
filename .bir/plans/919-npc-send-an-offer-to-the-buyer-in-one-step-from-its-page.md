# #919 Send an Offer to the Buyer in one step from its page: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#919](https://github.com/wutsi/ndopify-mono/issues/919) (`UI: yes`)
**Base:** 4a414a3e5392b4ba3d45b8a99faa5789cdabf5cb
**Builds on:** #918 ([its plan](918-npc-show-and-make-an-own-buyer-s-offer-from-its-proposal-car.md))
**Prototype (approved):** [`.bir/stories/919/prototype/offer/show.html`](../stories/919/prototype/offer/show.html) (baseline `docs/prototype/partner-central/v2/`; the delta touches `offer/show.html` and `assets/js/partner-central.js`)

**Stands on:** #918 (in Ready, its plan merged first), whose validated `back` origin `OfferController.showPage` computes (`origin`, `linked`) and whose `templates/offer/show.html` puts `${pageQuery}` on *Modifier* and on the delete form action. This plan plans none of #918's steps; it assumes them merged and only touches the draft's panel and its model attributes. #515 (merged) added the send confirmation and #628 (merged) gave every confirmation the warning block; #919 removes the confirmation for this one action.

**Goal:** On a draft Offer's page, the Agent sends the Offer to the Buyer in one step: the draft's panel is the yellow warning block, states before the click what the confirmation says today (the Buyer's name receiving it by e-mail, the date to sign it by, the frozen terms), and carries *Modifier* beside a submit *Envoyer au client* posting the version the page was read with. `?send=1` and the confirmation form are gone; a draft that cannot be sent (blocked) or a reader who is not the Offer's Agent keeps the neutral panel with no action; every other confirmation and state panel is unchanged.

**Architecture:** Partner Central only. `OfferController.showPage` drops the `send` parameter and the `sending` flag, and computes `sendDeadline` and `offerVersion` whenever `view.sendable && blocked == null`. `templates/offer/show.html` renders the draft state as either the yellow `alert alert--warning offer-state` panel with a `POST /offers/{id}/send` form (hidden version, *Modifier* link, submit) or the existing neutral `mandate-panel`; the danger zone drops its `!sending` guard. `assets/css/offers.css` gains the prototype's `.alert > .offer-state__icons { flex: none; }` rule. `docs/references/design/patterns.md` *Confirmations* documents the warning block as a one-step next action's panel. The approved delta is folded into `docs/prototype/partner-central/v2/`. No server, DTO, endpoint, e-mail, sandbox, migration or script change.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, plain HTML/CSS; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup; Maven.

**Spec:** the story body of #919 (AC1–AC6, *Dependencies, risks and assumptions*, *Out of scope*) and the approved prototype `.bir/stories/919/prototype/`. Paths below are relative to `modules/ndopify-partner-central/` unless stated; `ui/` is `src/main/kotlin/com/wutsi/ndopify/npc/ui/`, `templates/` is `src/main/resources/templates/`, the standing prototype is `docs/prototype/partner-central/v2/` at the repository root.

## File Structure

| File | Change |
| --- | --- |
| `ui/offer/OfferController.kt` | Drop `send` and `sending`; compute `sendDeadline` and `offerVersion` when `view.sendable && blocked == null`; KDoc |
| `templates/offer/show.html` | Draft panel: yellow `alert alert--warning offer-state` next action with the one-step send form for a sendable unblocked draft, neutral `mandate-panel` otherwise; remove the `?send=1` confirmation form; danger zone `th:if="${offer.deletable}"`; header comments |
| `src/main/assets/css/offers.css` | Add `.alert > .offer-state__icons { flex: none; }` (the approved prototype's rule) |
| `ui/offer/OfferOutcomes.kt` | KDoc only: the blocked view cites the 2026-12-26 prototype |
| `docs/references/design/patterns.md` (repository root) | *Confirmations*: document the yellow block as a one-step next action's panel |
| `docs/prototype/partner-central/v2/{offer/show.html,assets/js/partner-central.js,README.md}` (repository root) | Fold only #919's approved delta into the standing prototype and its README |
| `src/test/kotlin/.../ui/offer/OfferControllerTest.kt` | AC1–AC5 controller tests; drop the `sending` assertions |
| `src/test/kotlin/.../ui/offer/OfferTemplateTest.kt` | AC1–AC6 template tests; update the draft panel, deletion, *Retour* and origin tests |
| `.bir/stories/919/prototype/` | Approved record only: read on the `bir` branch; never edited |

## Global Constraints

- **SOC-1, SOC-4, KISS-1, KISS-5, YAGNI-1, API-3.** Partner Central only. No server, DTO, endpoint, configuration, e-mail or sandbox change. No new page, component, variant or token; the shipped `.alert.alert--warning`, `.offer-state*`, `.mandate-panel*`, `.btn` and the `fragments/icon` warning svg are reused.
- **DRY-1, DS-1, DS-2, DS-5.** Port the approved prototype's draft panel and its one added CSS rule; do not redesign it. The confirmations, other state panels and the Offer form are untouched. The warning block is the design system's; the doc rule in Task 2 records the new use.
- **DS-6 (SHOULD, reason stated).** The story and its approved prototype replace the send's confirmation with one click, the consequence stated in the panel before it: the product owner chose one-step sending for a draft whose terms the page already shows. The button keeps its name (*Envoyer au client*) and the outcome flash announces the result.
- **WEB-1, WEB-2, WEB-3, WEB-5.** The panel and its send are server-rendered and work without any script (a `POST` form); French copy; the deadline is a date through `TenantFormatter`.
- **A11Y-1, A11Y-2, A11Y-3, A11Y-4, A11Y-6.** The warning icon is the shared decorative svg (`aria-hidden`); the section keeps its heading label (`aria-labelledby="draft-title"`); *Modifier* and the submit sit in reading order; colour is not the only signal (the title names the state).
- **SEC-1, SEC-2, AUTH-2, AUTH-4, TEN-2.** No new input or endpoint. The send still posts the version the page was read with to the existing `POST /offers/{id}/send` (ndopify-server keeps checking ownership and the draft state); `?send=1` is ignored; the existing `back` origin handling (#918) stays on the send form's action.
- **PRIV-2.** No new customer field or contact: the panel shows only the Buyer's name already on the page.
- **TDD-1, TDD-2, TDD-3, TDD-8.** Failing test first; each criterion AC1–AC6 has a test named after its label at its level; `kotlin.test`, `mockito-kotlin`, standalone `MockMvc`, jsoup as the module already does.
- **DOC-2, DOC-3.** Update the KDoc, template comments and the design rule whose statements this change makes true or false; no comment restates the code. No `AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md` or module `AGENTS.md` edit.
- **Exact approved copy:** *Offre à envoyer* (panel title), *« <Buyer> la recevra par e-mail, à signer avant le <date>. »*, *Une fois envoyée, l'offre ne pourra plus être modifiée.*, *Modifier*, *Envoyer au client*, *Brouillon*, *Ce brouillon n'est pas encore parti chez votre client.*, the three blocked reasons, *Supprimer le brouillon*, *Offre non envoyée*, *Offre envoyée à votre client.*; *Votre client* when the Buyer's name is unknown.
- **Do not change:** `POST /offers/{id}/send` and its outcomes; the forward (`?forward=1`), withdraw (`?withdraw=1`), delete (`?delete=1`), close (`?close=1`) and fall-through (`?fall-through=1`) confirmations and their forms; the panels of every other state; the Offer form; #918's origin handling on links and actions.

## Review Focus

- **Yellow only while the draft can be sent.** The yellow panel renders only for `offer.sendable and blocked == null` (the Agent's own draft): class `alert alert--warning offer-state`, the warning icon in `.offer-state__icons`, the `h2.mandate-panel__title#draft-title` reading *Offre à envoyer*, the two paragraphs, and `form[data-offer-send-form]` posting `/offers/{id}/send${pageQuery}` with the hidden `version` and `.mandate-panel__actions` (*Modifier* `btn--outline` then the `button[type=submit].btn.btn--primary` *Envoyer au client*). A blocked draft and a non-agent reader render the neutral `mandate-panel` with *Brouillon*, the reason sentence and no action; no `.alert` nests inside the panel.
- **No confirmation left anywhere for the send.** `?send=1` renders the same page as no parameter; no `#send-title`, no *Envoyer au client ?*, no `sending` model attribute, no *Retour* of that form; the send form's action carries `pageQuery` (`?back=…` when an origin is present) and the hidden `version` is the one read.
- **The model attributes follow the yellow panel.** `sendDeadline` and `offerVersion` are added exactly when the draft can be sent (`view.sendable && blocked == null`); `offerVersion` is still added for the forward, close and fall-through confirmations. A blocked draft, a sent offer and an admin get neither `sendDeadline` nor a send `offerVersion`.
- **The danger zone keeps its place.** `th:if="${offer.deletable}"`: *Supprimer le brouillon* stays on a sendable draft's page (and its confirmation opens in the danger zone, the yellow panel still above it); it is gone for a non-agent reader.
- **Other panels byte for byte.** The awaiting, signed, with-agent, with-owner, accepted, *Sans suite*, refused, expired, withdrawn and closed panels and the forward/withdraw/delete/close/fall-through confirmations keep their markup; the forward form still uses `.offer-ending__form alert alert--warning`.
- **Warning block CSS.** `.alert > .offer-state__icons { flex: none; }` keeps the icon block at its content's size inside the alert (the shared `.alert > div` stretches children); no other CSS changes.
- **Standing prototype fold.** Fold only #919's delta into `docs/prototype/partner-central/v2/` (the story prototype predates #918's fold): keep #918's `offer/show.html` script query bump (`?v=20261226a`) and bump it again to `?v=20261226b`, and keep #918's README row and `## To review #918` section; never copy the story prototype file wholesale over v2.
- **Design rule.** `docs/references/design/patterns.md` *Confirmations* now states the warning block's one-step next-action use in the same place the confirmations are documented; no new heading (the DESIGN.md index links `#confirmations`).

---

### Task 1: Send the draft in one step from its yellow panel (AC1, AC2, AC3, AC4, AC5)

**Files:**
- Modify `ui/offer/OfferController.kt`
- Modify `templates/offer/show.html`
- Modify `src/main/assets/css/offers.css`
- Modify `ui/offer/OfferOutcomes.kt` (KDoc only)
- Test: `src/test/kotlin/.../ui/offer/OfferControllerTest.kt`, `src/test/kotlin/.../ui/offer/OfferTemplateTest.kt`

**Interfaces:**
- Consumes #918's `showPage` (`origin`, `linked`, `pageQuery` on *Modifier*) and `templates/offer/show.html` as its plan leaves them.
- Produces: `GET /offers/{id}` with no `send` request parameter and no `sending` model attribute; `sendDeadline` and `offerVersion` in the model when `view.sendable && blocked == null`; `showPage` without the `send` argument; the draft panel `section[data-offer-panel].alert.alert--warning.offer-state` with `form[data-offer-send-form]` (hidden `version`, `a[data-offer-edit]`, `button[type=submit][data-offer-send]`) for a sendable unblocked draft, `section[data-offer-panel].mandate-panel` otherwise; no `#send-title` confirmation.

- [ ] **Step 1: Failing controller tests in `OfferControllerTest`.**

Replace `a draft is sendable and send=1 opens the confirmation with the deadline date` with:

```kotlin
    @Test
    fun `AC1 - a sendable draft's page carries the signing deadline date and the version its send posts`() {
        val deadline = TenantFixtures.FORMATTER.date(Date(OfferFixtures.NOW.time + 7 * 86_400_000L))

        val page = mvc.perform(get("/offers/8002")).andReturn()
        assertTrue((model(page)["offer"] as OfferView).sendable)
        assertEquals(deadline, model(page)["sendDeadline"])
        assertEquals(4L, model(page)["offerVersion"])
        assertNull(model(page)["sending"])

        val withSend = mvc.perform(get("/offers/8002").param("send", "1")).andReturn()
        assertEquals("offer/show", withSend.modelAndView?.viewName)
        assertEquals(deadline, model(withSend)["sendDeadline"])
        assertEquals(4L, model(withSend)["offerVersion"])
        assertNull(model(withSend)["sending"])
    }
```

Replace `send=1 is ignored once the offer is sent` with:

```kotlin
    @Test
    fun `AC3 - send=1 is ignored on a sent offer and on a blocked draft`() {
        withOffer(OfferFixtures.AWAITING_OFFER)
        val sent = mvc.perform(get("/offers/8002").param("send", "1")).andReturn()
        assertEquals("offer/show", sent.modelAndView?.viewName)
        assertNull(model(sent)["sendDeadline"])
        assertNull(model(sent)["offerVersion"])
        assertNull(model(sent)["sending"])

        withOffer(OfferFixtures.RENTAL_OFFER)
        val blocked = mvc.perform(
            get("/offers/8002").param("outcome", "send-unpublished").param("send", "1"),
        ).andReturn()
        assertEquals("offer/show", blocked.modelAndView?.viewName)
        assertEquals("send-unpublished", model(blocked)["blocked"])
        assertNull(model(blocked)["sendDeadline"])
        assertNull(model(blocked)["offerVersion"])
        assertNull(model(blocked)["sending"])
    }
```

Rename `send posts the version and comes back with sent` to `AC2 - send posts the version and comes back with sent`, and `each refused send comes back with its reason` to `AC5 - each refused send comes back with its reason` (bodies unchanged).

In `an admin reading another agent's mandate sees no action`, replace the draft block with:

```kotlin
        val draft = mvc.perform(get("/offers/8002")).andReturn()
        val view = model(draft)["offer"] as OfferView
        assertFalse(view.editable)
        assertFalse(view.deletable)
        assertFalse(view.sendable)
        assertNull(model(draft)["sendDeadline"])
        assertNull(model(draft)["offerVersion"])
```

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferControllerTest' -Dsurefire.failIfNoSpecifiedTests=false` (from the repository root).
  Expected: FAIL — the unsupported `send` parameter fails the GETs, `sendDeadline` and `offerVersion` are absent on the draft page, and the `sending` attribute still exists.
  A filtered `-Dtest=` run still runs the module's `page-script-tests` step, which fails on the `target/script-fixtures/*` files only the other template tests write; read `modules/ndopify-partner-central/target/surefire-reports/` for the named classes' result, and the full `verify` in Task 3 Step 3 gates the whole suite.

- [ ] **Step 3: Implement `ui/offer/OfferController.kt`.**
  1. In the class KDoc, replace the paragraph:
     ```
      * `GET /offers/{id}` is the offer's page, with `?delete=1` opening the draft's deletion confirmation, `?send=1` its send
      * confirmation (in the panel, naming the buyer and the deadline) and `?withdraw=1` the withdrawal confirmation of an
      * offer awaiting the buyer, signed by him or forwarded; each is ignored when the offer can't take that action. A 404 /
      * 403 is the unknown / denied view. Only the mandate's agent gets an action: an admin reads, never writes (AC-18).
     ```
     with:
     ```
      * `GET /offers/{id}` is the offer's page, with `?delete=1` opening the draft's deletion confirmation and `?withdraw=1`
      * the withdrawal confirmation of an offer awaiting the buyer, signed by him or forwarded; each is ignored when the
      * offer can't take that action. `?send=1` is ignored: #919 sends a sendable draft in one step from its yellow panel, a
      * POST to `POST /offers/{id}/send` carrying the version the page was read with. A 404 / 403 is the unknown / denied
      * view. Only the mandate's agent gets an action: an admin reads, never writes (AC-18).
     ```
  2. On `buyerTtlDays`, change its KDoc to `/** Mirrors ndopify-server's \`ndopify.offer.buyer.ttl-days\`, for the draft panel's signing deadline only. */`.
  3. `show(...)`: delete `@RequestParam(required = false) send: String?,` and call
     `showPage(id, delete, withdraw, forward, outcome, model, close, fallThrough, back = back)`.
  4. `showPage(...)`: delete the `send: String?,` parameter. In `fallThrough`, update both `showPage(id, null, null, null, null, null, model, fallThrough = "1", …)` calls to pass five `null`s (`id, delete, withdraw, forward, outcome`).
  5. In `showPage`, replace `val sending = send == "1" && view.sendable && blocked == null` with `val sendable = view.sendable && blocked == null`. Delete `model.addAttribute("sending", sending)`. Replace the version guard `if (sending || forwarding || closing || declaring)` with `if (sendable || forwarding || closing || declaring)`, and the deadline block `if (sending) { model.addAttribute("sendDeadline", …) }` with `if (sendable) { model.addAttribute("sendDeadline", …) }`.

- [ ] **Step 4: Run** the Step 2 command. Expected: PASS.
  A filtered `-Dtest=` run still runs the module's `page-script-tests` step, which fails on the `target/script-fixtures/*` files only the other template tests write; read `modules/ndopify-partner-central/target/surefire-reports/` for the named classes' result, and the full `verify` in Task 3 Step 3 gates the whole suite.

- [ ] **Step 5: Failing template tests in `OfferTemplateTest`.**

1. Replace `the draft panel says it in one sentence and has Modifier and Envoyer au client` with:

```kotlin
    @Test
    fun `AC1 - the sendable draft's panel is the yellow next action with Modifier and Envoyer au client`() {
        val page = render(get("/offers/8002"))

        assertEquals("Offre n° OFF-2026-000042 — Ndopify Partner Central", page.title())
        assertEquals("Offre n° OFF-2026-000042", page.selectFirst("h1")?.text())
        assertEquals("Location", page.selectFirst(".offer-head .status-tag--type")?.text())
        assertEquals("Brouillon", page.selectFirst(".offer-head .status-tag--neutral")?.text())

        val meta = page.selectFirst(".offer-meta")!!
        assertTrue(meta.text().contains("Appartement · 2 chambres"))
        assertTrue(meta.text().contains("Bonapriso, Douala"))
        assertEquals("/listings/3012", meta.selectFirst("a")?.attr("href"))

        val panel = page.selectFirst("[data-offer-panel]")!!
        assertEquals("alert alert--warning offer-state", panel.className())
        assertEquals("Offre à envoyer", panel.selectFirst(".mandate-panel__title")?.text())
        assertEquals("svg", panel.selectFirst(".offer-state__icons")?.children()?.first()?.tagName())
        val deadline = TenantFixtures.FORMATTER.date(Date(OfferFixtures.NOW.time + 7 * 86_400_000L))
        assertEquals(
            listOf(
                norm("Ray Sponsible la recevra par e-mail, à signer avant le $deadline."),
                "Une fois envoyée, l'offre ne pourra plus être modifiée.",
            ),
            panel.select(".offer-state__body p").map { plain(it) },
        )
        val form = panel.selectFirst("form[data-offer-send-form]")!!
        assertEquals("post", form.attr("method"))
        assertEquals("/offers/8002/send", form.attr("action"))
        assertEquals("4", form.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        assertEquals(
            listOf("Modifier", "Envoyer au client"),
            form.select(".mandate-panel__actions .btn").map { it.text() },
        )
        assertEquals("/mandates/204/offers/8002/edit", form.selectFirst("[data-offer-edit]")?.attr("href"))
        val send = form.selectFirst("button[data-offer-send]")!!
        assertEquals("submit", send.attr("type"))
        assertTrue(send.hasClass("btn--primary"))
        assertNull(panel.selectFirst("a[data-offer-send]"))
        assertNull(panel.select(".alert").firstOrNull { it !== panel })
        assertNull(panel.selectFirst(".btn--danger"))
        assertEquals(TenantFixtures.FORMATTER.date(OfferFixtures.CREATED), plain(panel.selectFirst(".signature-list dd")))
        assertNull(page.selectFirst("[data-offer-signatures]"))

        assertEquals(
            "/mandates/204#matches-title",
            page.selectFirst(".back-link a")?.attr("href"),
        )
    }
```

2. Replace `AC6 - the offer page's lower Retour buttons keep their wording` with:

```kotlin
    @Test
    fun `AC6 - the offer page's lower Retour buttons keep their wording`() {
        assertEquals(
            "Retour",
            render(get("/offers/8002").param("delete", "1")).selectFirst(".form__actions a.btn--outline")?.text(),
        )
        otherListingAgent()
        withOffer(OfferFixtures.SIGNED_OFFER)
        assertEquals(
            "Retour",
            render(get("/offers/8002").param("forward", "1")).selectFirst(".form__actions a.btn--outline")?.text(),
        )
    }
```

3. In `the deletion confirmation opens in the danger zone and keeps the page`, replace `assertNull(page.selectFirst("form[data-offer-send-form]"))` with:

```kotlin
        assertEquals("/offers/8002/send", page.selectFirst("form[data-offer-send-form]")?.attr("action"))
        assertNull(page.selectFirst("h3#send-title"))
```

4. Delete `the send confirmation opens in the draft's panel as a POST form` and add:

```kotlin
    @Test
    fun `AC2 - the draft sends in one step from its panel and lands on the awaiting page`() {
        val draft = render(get("/offers/8002"))

        assertFalse(draft.text().contains("Envoyer au client ?"))
        assertNull(draft.selectFirst("#send-title"))
        val form = draft.selectFirst("[data-offer-panel] form[data-offer-send-form]")!!
        assertEquals("post", form.attr("method"))
        assertEquals("/offers/8002/send", form.attr("action"))
        assertEquals("4", form.selectFirst("input[type=hidden][name=version]")?.attr("value"))
        val submit = form.selectFirst("button[type=submit][data-offer-send]")!!
        assertEquals("Envoyer au client", submit.text())
        assertTrue(submit.hasClass("btn--primary"))

        withOffer(OfferFixtures.AWAITING_OFFER)
        val sent = render(get("/offers/8002").param("outcome", "sent"))
        val flash = sent.selectFirst("[data-offer-flash]")!!
        assertTrue(flash.hasClass("alert--success"))
        assertEquals("Offre envoyée à votre client.", plain(flash))
        assertEquals("Envoyée à votre client", sent.selectFirst("[data-offer-panel] h2")?.text())
    }

    @Test
    fun `AC3 - send=1 renders the same draft page as no parameter`() {
        val page = render(get("/offers/8002"))
        val withSend = render(get("/offers/8002").param("send", "1"))

        assertEquals(
            page.selectFirst("[data-offer-panel]")?.outerHtml(),
            withSend.selectFirst("[data-offer-panel]")?.outerHtml(),
        )
        assertEquals("alert alert--warning offer-state", withSend.selectFirst("[data-offer-panel]")?.className())
        assertEquals("/offers/8002/send", withSend.selectFirst("form[data-offer-send-form]")?.attr("action"))
        assertFalse(withSend.text().contains("Envoyer au client ?"))
        assertNotNull(withSend.selectFirst("a[data-offer-edit]"))
        assertNotNull(withSend.selectFirst("a[data-offer-delete]"))
    }
```

5. In `a refused send says why, and leaves only the deletion`, rename it `AC4 - a refused send says why and leaves only the deletion` and add after `val panel = page.selectFirst("[data-offer-panel]")!!`:

```kotlin
            assertEquals("mandate-panel", panel.className(), outcome)
            assertNull(panel.selectFirst("[data-offer-edit]"), outcome)
            assertNull(panel.selectFirst("[data-offer-send]"), outcome)
            assertNull(panel.selectFirst("form[data-offer-send-form]"), outcome)
```

6. Add, after that test:

```kotlin
    @Test
    fun `AC4 - a non-agent reader of a draft sees the neutral panel with no send`() {
        doReturn(mandate.copy(agentId = 99)).whenever(mandateClient).get(204)

        val page = render(get("/offers/8002"))

        val panel = page.selectFirst("[data-offer-panel]")!!
        assertEquals("mandate-panel", panel.className())
        assertEquals("Brouillon", panel.selectFirst(".mandate-panel__title")?.text())
        assertEquals(
            listOf("Ce brouillon n'est pas encore parti chez votre client."),
            panel.select("p").map { plain(it) },
        )
        assertNull(panel.selectFirst("[data-offer-edit]"))
        assertNull(panel.selectFirst("[data-offer-send]"))
        assertNull(panel.selectFirst("form[data-offer-send-form]"))
        assertNull(page.selectFirst("[data-offer-danger]"))
        assertFalse(page.text().contains("Envoyer au client"))
    }
```

7. In `AC5 - the offer page's confirmations, links and forms keep the origin` (after #918 merged), replace the `[data-offer-send]` href assertion and the `send=1` block with:

```kotlin
        val sendForm = draft.selectFirst("form[data-offer-send-form]")!!
        assertEquals("/offers/8002/send?$query", sendForm.attr("action"))
        assertNull(sendForm.selectFirst(".form__actions a.btn--outline"))
```

- [ ] **Step 6: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: FAIL on AC1 (neutral panel, no deadline, no submit), AC2 (confirmation still present), AC3 (`?send=1` swaps the panel), AC4 (blocked panel and admin page) and AC5 (the send form action has no origin).
  A filtered `-Dtest=` run still runs the module's `page-script-tests` step, which fails on the `target/script-fixtures/*` files only the other template tests write; read `modules/ndopify-partner-central/target/surefire-reports/` for the named classes' result, and the full `verify` in Task 3 Step 3 gates the whole suite.

- [ ] **Step 7: Implement the template, the CSS and the KDoc.**
  1. `templates/offer/show.html` — replace the whole draft `<section class="mandate-panel" aria-labelledby="draft-title" th:if="${offer.state == 'draft'}" data-offer-panel>…</section>` block (from the comment above it through its closing `</section>`, including the `?send=1` confirmation form) with:

     ```html
                    <!--/*
                        #919: the draft's panel. While the draft can be sent it is the yellow next-action block: its title
                        names the state, it states the consequence before the click (who receives the offer by e-mail, the
                        deadline to sign it, and that the terms freeze) and "Modifier" + "Envoyer au client" post the send
                        in one step (POST /offers/{id}/send with the version read). A draft that cannot leave (blocked) or a
                        reader who is not the offer's agent keeps the neutral panel with its reason and no action.
                    */-->
                    <section class="alert alert--warning offer-state" aria-labelledby="draft-title"
                             th:if="${offer.sendable and blocked == null}" data-offer-panel>
                        <div class="offer-state__icons"><svg th:replace="~{fragments/icon :: warning}"></svg></div>
                        <div class="offer-state__content">
                            <h2 class="mandate-panel__title" id="draft-title">Offre à envoyer</h2>
                            <div class="offer-state__body">
                                <p><span th:text="${offer.customerName} ?: 'Votre client'">Sandrine Eboa</span> la recevra
                                    par e-mail, à signer avant le <span th:text="${sendDeadline}">16 déc. 2026</span>.</p>
                                <p>Une fois envoyée, l'offre ne pourra plus être modifiée.</p>
                            </div>
                            <form method="post" novalidate data-offer-send-form
                                  th:action="@{|/offers/${offer.id}/send${pageQuery}|}">
                                <input type="hidden" name="version" th:value="${offerVersion}">
                                <div class="mandate-panel__actions">
                                    <a class="btn btn--outline" data-offer-edit
                                       th:href="@{|/mandates/${offer.mandateId}/offers/${offer.id}/edit${pageQuery}|}">Modifier</a>
                                    <button type="submit" class="btn btn--primary" data-offer-send>Envoyer au client</button>
                                </div>
                            </form>
                            <dl class="review review--reference signature-list">
                                <div class="review__item">
                                    <dt class="review__term">Créée le</dt>
                                    <dd class="review__value" th:text="${offer.createdAt}">9 déc. 2026</dd>
                                </div>
                            </dl>
                        </div>
                    </section>

                    <section class="mandate-panel" aria-labelledby="draft-title"
                             th:if="${offer.state == 'draft' and !(offer.sendable and blocked == null)}"
                             data-offer-panel>
                        <h2 class="mandate-panel__title" id="draft-title">Brouillon</h2>
                        <p th:if="${blocked == null}">Ce brouillon n'est pas encore parti chez votre client.</p>
                        <p th:if="${blocked == 'send-unpublished'}">L'annonce n'étant plus publiée, ce brouillon ne peut
                            plus partir.</p>
                        <p th:if="${blocked == 'send-match'}">Votre client n'ayant plus accepté ce bien, ce brouillon ne
                            peut plus partir.</p>
                        <p th:if="${blocked == 'send-mandate'}">Le mandat n'étant plus actif, ce brouillon ne peut plus
                            partir.</p>
                        <dl class="review review--reference signature-list">
                            <div class="review__item">
                                <dt class="review__term">Créée le</dt>
                                <dd class="review__value" th:text="${offer.createdAt}">9 déc. 2026</dd>
                            </div>
                        </dl>
                    </section>
     ```
  2. `templates/offer/show.html` — the delete danger zone: change `th:if="${offer.deletable and !sending}"` to `th:if="${offer.deletable}"`; in the danger-zone comment, drop the sentence "None while the send confirmation is open."
  3. `templates/offer/show.html` — the header comment: replace the `- a draft: …` bullet with:
     ```
         - a draft the agent can send: the yellow next-action panel ("Offre à envoyer") naming the buyer, the deadline date
           and the frozen terms, with "Modifier" and a one-step "Envoyer au client" POST form (the version read hidden); no
           "?send=1" confirmation. A draft that cannot leave ("blocked") or another reader keeps the neutral panel, and a
           refused send is a warning flash with the reason and the way back;
     ```
     and in the model-attribute list replace the `"deleting" / "sending" /` … `"withdrawing" true when that confirmation is open, "sendDeadline" / "offerVersion" the send's deadline date and the version it posts` lines with:

     ```
         "deleting" / "withdrawing" /
         "forwarding" true when that confirmation is open, "sendDeadline" / "offerVersion" the draft panel's signing
         deadline date and the version its send posts, "blocked" the refused
     ```
     (keeping the rest of the sentence and #918's sentence about `origin`).
  4. `src/main/assets/css/offers.css`: after `.offer-state__icons { display: flex; flex: none; }` add:

     ```css
     /* #919: the yellow draft panel is an .alert whose icon block must keep its content's size (the shared .alert > div
        stretches its children). */
     .alert > .offer-state__icons {
         flex: none;
     }
     ```
  5. `ui/offer/OfferOutcomes.kt`: in the class KDoc, change `as the approved 2026-12-05 prototype does` to `as the approved 2026-12-26 prototype does`.

- [ ] **Step 8: Run** the Step 6 command, then `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferControllerTest,OfferTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS.
  A filtered `-Dtest=` run still runs the module's `page-script-tests` step, which fails on the `target/script-fixtures/*` files only the other template tests write; read `modules/ndopify-partner-central/target/surefire-reports/` for the named classes' result, and the full `verify` in Task 3 Step 3 gates the whole suite.

- [ ] **Step 9: Commit.**

  ```bash
  git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt \
    modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferOutcomes.kt \
    modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
    modules/ndopify-partner-central/src/main/assets/css/offers.css \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt \
    modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt
  git commit -m "feat(npc): send the draft offer in one step from its yellow panel"
  ```

### Task 2: Document the warning block as a one-step next action (AC1, AC6)

**Files:**
- Modify `docs/references/design/patterns.md` (repository root)

- [ ] **Step 1: Add the rule to *Confirmations*.** Right after the `## Confirmations` bullet list, before `## Alerts and outcome flashes`, add:

  ```markdown
  A panel that is the page's **next action** and takes it in one step — no confirmation — is the same
  `alert alert--warning` block:

  - the `<section>` itself carries `alert alert--warning`, its warning icon first, then its content: the title naming
    the state (`.mandate-panel__title`, a noun phrase, never a question), the consequence, and the actions
    (`.mandate-panel__actions`);
  - the consequence states before the click what a confirmation would have said — who receives what, how, the date by
    when, and what freezes;
  - the primary action is a `POST` form's submit (`btn--primary`), the version the page was read with in a hidden field,
    beside the panel's non-destructive action (`btn--outline` first), so the step works without scripts;
  - a panel that cannot take the action is the neutral `.mandate-panel` with its reason, never the warning block.
  ```

- [ ] **Step 2: Verify.** `git diff docs/references/design/` shows only that addition under `## Confirmations` (no new heading: `DESIGN.md`'s index links `#confirmations`); no `DESIGN.md`, `PRODUCT.md` or `GLOSSARY.md` change.

- [ ] **Step 3: Commit.**

  ```bash
  git add docs/references/design/patterns.md
  git commit -m "docs(design): the warning block is also a one-step next action's panel"
  ```

### Task 3: Fold the approved delta into the standing prototype and verify (AC1–AC6)

**Files:**
- Modify `docs/prototype/partner-central/v2/offer/show.html`, `docs/prototype/partner-central/v2/assets/js/partner-central.js`, `docs/prototype/partner-central/v2/README.md` (repository root)
- Reference only: `.bir/stories/919/prototype/` (approved record; never edited)

- [ ] **Step 1: Fold only #919's delta over the #918-folded baseline.**
  1. `git fetch origin bir`; read the approved record with `git show origin/bir:.bir/stories/919/prototype/offer/show.html` and `…/assets/js/partner-central.js`. The record was copied from the v2 baseline before #918's fold: never copy either file wholesale over `docs/prototype/partner-central/v2/`.
  2. `docs/prototype/partner-central/v2/offer/show.html`: delete the `data-offer-send-form` confirmation form; move the draft's actions into the static `<form method="post" novalidate hidden data-offer-draft-actions><input type="hidden" name="version" value="4"><div class="mandate-panel__actions"><a class="btn btn--outline" href="new.html?offer=8002" data-offer-edit>Modifier</a><button type="submit" class="btn btn--primary" data-offer-send>Envoyer au client</button></div></form>` after `data-offer-state-actions`, exactly as the approved record has it. Keep #918's folded copy of this page (e.g. its script query string): bump that query string from `?v=20261226a` (or `?v=20261205c` if #918's fold changed it otherwise) to `?v=20261226b` so browsers reload the changed script.
  3. `docs/prototype/partner-central/v2/assets/js/partner-central.js`: apply the approved record's delta only — `offerReader` accepts `"admin"`; the `!reader.a && !reader.b && !reader.admin` lock guard; `defaultBack` for `reader.admin`; the flash and state icon `hidden` toggles by attribute; `sending` and the `?send=1` confirmation removed; `stateContent()` for `DRAFT`: blocked draft keeps the reason, `reader.a` gets `tone = "warning"`, title `Offre à envoyer` and the two paragraphs (`buyer + " la recevra par e-mail, à signer avant le " + tightDate(formatShortDate(Date.now() + OFFER_BUYER_TTL_DAYS * DAY_MS)) + "."` and `"Une fois envoyée, l'offre ne pourra plus être modifiée."`), any other draft reader keeps *Ce brouillon n'est pas encore parti chez votre client.*; `renderState` renders the state actions without `content.draft`, calls `syncDraftActions(content.draft)` (the `data-offer-draft-actions` form, its *Modifier* href) and submits the send directly; `canEnd()` drops the `sending` guard; `partiesList` keeps both agents for `reader.admin`. Keep every #918 addition in the file (own-Buyer Offer box, origin, fixtures, grouping).
  4. `docs/prototype/partner-central/v2/README.md`: add one row after the last row of the `## Changes from the current prototype` table (after #918's row) describing #919's delta (the yellow draft panel *Offre à envoyer* with the two paragraphs, *Modifier* and the one-step *Envoyer au client* POST form; `?send=1` and the confirmation form gone; blocked drafts and the non-agent reader neutral; `?as=admin`; icons toggling `hidden` on the flash and state alerts), and add a `## To review #919` section after `## To review #918` and before `## Out of scope, never promised here` with these URLs:

     | URL | State |
     | --- | --- |
     | `offer/show.html?id=8002` | Sendable draft of A: yellow `alert alert--warning offer-state` panel titled *Offre à envoyer*, the Buyer and the date to sign it by, *Une fois envoyée, l'offre ne pourra plus être modifiée.*, *Modifier* and the *Envoyer au client* submit in a POST form (hidden version 4); danger zone *Supprimer le brouillon*; status badge *Brouillon*. |
     | `offer/show.html?id=8002&send=1` | Same page as no parameter: no *Envoyer au client ?* confirmation, no *Retour*. |
     | `offer/show.html?id=8002` then *Envoyer au client* | One click lands on 8002 awaiting-buyer with the success flash *Offre envoyée à votre client.* |
     | `offer/show.html?id=8002&outcome=send-unpublished` (also `send-match`, `send-mandate`) | Refused send: warning flash *Offre non envoyée* with its link; neutral *Brouillon* panel with the reason, no *Modifier* nor *Envoyer au client*; only *Supprimer le brouillon*. |
     | `offer/show.html?id=8002&as=admin` | Non-agent reader: neutral *Brouillon* panel with *Ce brouillon n'est pas encore parti chez votre client.*, no action, no danger zone (the page's other states unchanged). |

- [ ] **Step 2: Check in a browser** at 390, 768 and 1440 px that `offer/show.html?id=8002` renders the yellow panel as `.bir/stories/919/prototype/offer/show.html` does, `?send=1` and `?as=admin` and the three `?outcome=send-*` blocked states render as described, and the other offer states and confirmations (forward, withdraw, delete, close, *Sans suite*) are unchanged.

- [ ] **Step 3: Run** `mvn -pl modules/ndopify-partner-central -am verify`. Expected: `BUILD SUCCESS` (ktlint, all tests, the page scripts, the coverage gate).

- [ ] **Step 4: Commit.**

  ```bash
  git add docs/prototype/partner-central/v2/offer/show.html \
    docs/prototype/partner-central/v2/assets/js/partner-central.js \
    docs/prototype/partner-central/v2/README.md
  git commit -m "docs(prototype): send an offer in one step from its yellow panel"
  ```

## QA

```yaml
- ac: AC1
  type: manual
  title: The draft Offer's panel is the yellow next action
  as: busy-agent
  start: "partner-central: /offers/9001"
  steps:
    - Sign in as the busy agent and open the draft Offer's page at /offers/9001
    - Read the Offer's state panel under the property line
    - Compare it with the approved prototype's draft sample
  expect:
    - The panel has the yellow warning background with the warning icon and the title "Offre à envoyer"
    - The panel reads "Marc Locataire la recevra par e-mail, à signer avant le <today + 7 days>." then "Une fois envoyée, l'offre ne pourra plus être modifiée."
    - "Modifier" and "Envoyer au client" sit in that panel, "Modifier" first
    - The status badge at the top still reads "Brouillon"
  prototype: .bir/stories/919/prototype/offer/show.html
  note: The sandbox serves draft Offer 9001 to the busy agent; the prototype's draft sample is offer/show.html?id=8002 (its date is seven days from the day shown).
- ac: AC2
  type: manual
  title: Envoyer au client sends the Offer in one step
  as: busy-agent
  start: "partner-central: /offers/9001"
  steps:
    - On the draft Offer's page, click "Envoyer au client"
  expect:
    - The browser goes straight to the Offer's page with the success flash "Offre envoyée à votre client." in one click
    - No "Envoyer au client ?" confirmation nor its "Retour" appears at any point
  prototype: .bir/stories/919/prototype/offer/show.html
  note: The sandbox answers the send and leaves Offer 9001 a draft, so the awaiting-buyer panel on TEST is not shown here; OfferTemplateTest AC2 and OfferControllerTest AC2 pin it. Reloading /offers/9001 restores the draft.
- ac: AC3
  type: covered
  title: send=1 opens nothing
  note: OfferTemplateTest AC3 compares the ?send=1 page's draft panel with the plain page's and asserts no "Envoyer au client ?" confirmation; OfferControllerTest AC3 pins ?send=1 ignored on a sent offer and on a blocked draft.
- ac: AC4
  type: manual
  title: A draft that can no longer be sent is not yellow and keeps no send action
  as: busy-agent
  start: "partner-central: /offers/9001?outcome=send-unpublished"
  steps:
    - Open the draft Offer's page with outcome=send-unpublished in the URL
    - Read the top flash and the state panel
    - Repeat with outcome=send-match and outcome=send-mandate
  expect:
    - The warning flash reads "Offre non envoyée" and names the reason, with its "Voir les biens du mandat" or "Voir le mandat" link
    - The panel is the neutral grey one, not yellow, titled "Brouillon", and says why the draft can no longer leave
    - The panel has no "Modifier" nor "Envoyer au client", and "Supprimer le brouillon" stays at the bottom of the page
  prototype: .bir/stories/919/prototype/offer/show.html
  note: The non-agent reader's neutral panel has no sandbox persona; OfferTemplateTest AC4 and OfferControllerTest AC4 pin it.
- ac: AC5
  type: covered
  title: Every refused send still reports its outcome
  note: OfferControllerTest AC5 pins the refused sends' outcomes (send-changed, already-sent, the three blocked reasons, error, 403/404) and the origin kept on the redirect; OfferTemplateTest pins the warning flashes and the blocked draft views.
- ac: AC6
  type: covered
  title: The other confirmations, panels and the Offer form are unchanged
  note: The existing OfferTemplateTest, OfferControllerTest and OfferFormTemplateTest cases for forward, withdraw, delete, close, Sans suite, the other state panels, the danger zone and the Offer form stay green; the draft's danger zone keeps Supprimer le brouillon.
```
