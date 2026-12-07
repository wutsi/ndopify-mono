# The Offer Confirmations Lead with What Cannot Be Undone — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Each of the six offer confirmations — A's send, A's own-listing relayed refusal, B's relayed refusal, the buyer's refusal, the owner's approval and the owner's refusal — leads with the consequence its action makes irreversible, as a warning alert inside its card, while the card and its one action button stay unchanged.

**Architecture:** `modules/ndopify-partner-central` and `modules/ndopify-esignature` only: three Thymeleaf templates get the approved prototype's static warning block and a shorter introduction, their two standing-prototype trees (`src/main/html/v2/offer/` and `src/main/html/`) are updated to the same copy, and the existing template tests are extended. `docs/references/design/patterns.md` records the pattern once and `DESIGN.md` indexes it. No controller, view, model, script, CSS, DTO, server, `ndopify-web-core` or migration change. `Shared code: none`.

**Tech Stack:** Spring Boot + Thymeleaf server-rendered templates; Jsoup `Document` assertions in the modules' real-Thymeleaf `*TemplateTest`s, with `kotlin.test` and the existing `OfferFixtures` fixtures.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/589 — the enriched story (its *Context*, *Acceptance criteria*, *Risks*, *Assumptions* and *Prototype* sections) is the design artifact. The approved prototype is the baseline to port, never to redesign:

- [PRD-001 — Offers on a mandate](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/README.md) — the product input (§6 *Offer page — A / B / customer*, §9 decisions 2, 3 and 11);
- [prototype/offer-a.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-a.html) — `send-confirm`, `send-confirm-sale` (the send warning) and `relay-form-own` (A's own-listing relay warning);
- [prototype/offer-b.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-b.html) — `relay-form`, `relay-form-sale` (B's relay warning);
- [prototype/offer-customer.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-customer.html) — `buyer-refuse-form`, `owner-approve-confirm`, `owner-refuse-form` (the customer warnings);
- commit [`f9b66377`](https://github.com/wutsi/ndopify-mono/commit/f9b66377) — the approved delta, approved by the product owner.

There is no open story-level prerequisite: #515, #516, #519, #520 and #552 are merged, and a closed story is not a `blockedBy` link. The prototype's delta covers every acceptance criterion, so this plan ports the six states and does not design.

## Global Constraints

- **Modules:** `modules/ndopify-partner-central` and `modules/ndopify-esignature` only, plus `docs/references/design/patterns.md` and the `DESIGN.md` index. No `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-web`, controller, view, rules object, script, CSS, `pom.xml` or migration change, and no release (`Shared code: none`).
- **DS-1, DS-2, DS-5:** the warning is the shipped `alert alert--warning` block (warning icon, title, sentence) already styled in both apps; no new colour, size, radius, spacing value, custom property, class, variant, media query or component. The approved prototype is ported as it stands; any deviation is named in the PR and shown to the approver.
- **DS-6:** an irreversible action asks once and names the consequence. The confirmation keeps its single action button — `btn--primary` for a send or an approval, `btn--danger` for a refusal — and its non-danger way back; no second accent is added.
- **WEB-1:** every warning is server-rendered HTML in the template. No script reads, shows or words it, and it renders with JavaScript disabled.
- **WEB-3, A11Y-8:** at 390 px and 200 % zoom the confirmation stays one column with no horizontal overflow; the warning wraps its title and sentence inside the card.
- **A11Y-1, A11Y-2, A11Y-4:** the warning is an ordinary page region inside the form (a `div` with a `p.alert__title` and one `p`), the icon is decorative (`aria-hidden="true"`, `focusable="false"`, as the shared icon fragment already is), the warning colours are DESIGN.md's tokens, and the sentence carries the meaning without colour.
- **A11Y-7:** no animation, flashing or autoplay; the warning is static page content.
- **DRY-3, KISS-1, YAGNI-1:** the three consequence pairs are distinct knowledge (*freeze*, *refusal*, *approval*); the relay pair appears twice per app, so it is tolerated (rule of three) and no fragment, helper, parameter or layout abstraction is created. Fixed French wording stays inline in the templates, per the module convention.
- **TDD-2, TDD-3, TDD-4:** each template change is driven by an assertion in the page's existing real-Thymeleaf `*TemplateTest`, written and seen red first, with `kotlin.test` and the existing fixtures; the assertion checks the rendered HTML, not a template expression.
- **DOC-3, SOC-1:** the new shared pattern is documented once, in the design system's pattern fragment and its index; no `CLAUDE.md`, `README.md`, KDoc or PRD narrative is added, and each template keeps its one concern.

## Review Focus

1. **A warning appears on a reversible action.** A's failed-forward confirmation (`?forward=1`), B's direct *Transmettre au propriétaire*, and the withdrawal / close / fall-through / draft-deletion confirmations all leave a way back (PRD-001 §9 decision 11), so *cannot be undone* would be false there. Pinned by AC-9 and by Tasks 2–4 touching only the six forms; the diff must not edit the forward form, the danger zones or the `received.html` transmit form.
2. **The introduction keeps the consequence, or loses a fact.** The moved clause must leave the introduction true — *Ray Sponsible la recevra par e-mail, à signer avant le …* still names the buyer and the deadline; B's still says the buyer's agent is told. Pinned by the exact `plain()` assertions in Tasks 2–4, including the sale relay case.
3. **The warning is treated as an outcome flash.** It is static content shown before the action: no `role="status"`, no `tabindex`, no focus move, no `aria-live`. Pinned by the `assertNull` assertions on the warning's `role` and `tabindex` in Task 2.
4. **The alert breaks the confirmation card's rhythm.** `.alert` carries `margin-block: var(--space-4)` while `.offer-ending__form > * + *` adds `var(--space-3)`; the port adds no CSS, so the rendered send, relay and refusal forms are checked at 390 px and 1440 px and must not overflow or push the action out of the card. Pinned by Tasks 1 and 6's browser check, not by the template tests.
5. **B's sale relay copy drifts.** The approved sale sample says *votre vendeur*; the production page's label is *votre propriétaire* in every state, so the port keeps the page's label and names the deviation (Task 3). Pinned by Task 3's exact copy assertion and the named deviation in the PR.
6. **The record and the served pages drift.** Partner Central's `src/main/html/v2/offer/` and the e-signature portal's `src/main/html/offer.html` are the standing prototypes; each changed state must reach both trees. Pinned by Task 1 and Tasks 2–4 both carrying the same block.

---

### Task 1: Update both standing prototypes to the approved warning

The standing prototype is the design record the templates are derived from, so it is corrected first. `src/main/html/` is never served and nothing tests it; the verification is a render check, not a test.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html` (the `data-offer-send-form` and `data-offer-decline` forms)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/received.html` (the `received-relay` form)
- Modify: `modules/ndopify-esignature/src/main/html/offer.html` (`buyer-refuse-form`, `owner-approve-confirm`, `owner-refuse-form`)

**Interfaces:**
- Produces: the exact warning block later tasks port into the served templates:
  `<div class="alert alert--warning">` + the warning icon + `<div><p class="alert__title">…</p><p>…</p></div>`, placed immediately after the introduction paragraph; the introduction text is shortened to the approved copy.

- [ ] **Step 1: Update A's send and own-listing relay forms in the v2 standing prototype**

In `show.html`, in the `data-offer-send-form`, replace the paragraph *« …Ses conditions ne pourront plus être modifiées. »* with the introduction ending at the deadline, then the warning:

```html
<p><span data-offer-send-buyer>Sandrine Eboa</span> la recevra par e-mail, à signer avant
    le <span data-offer-send-deadline>16 déc. 2026</span>.</p>
<div class="alert alert--warning">
    <svg class="icon" viewBox="0 0 20 20" aria-hidden="true" focusable="false"><path d="M10 2.5 18.5 17h-17z" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linejoin="round"/><path d="M10 8v4" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round"/><circle cx="10" cy="14.5" r="1" fill="currentColor"/></svg>
    <div>
        <p class="alert__title">Conditions figées</p>
        <p>Une fois envoyée, l'offre ne pourra plus être modifiée.</p>
    </div>
</div>
```

In the same file, in `data-offer-decline`, replace *« Vous déclarez le refus de votre propriétaire, pour son compte : l'agent de l'acheteur en est prévenu et l'offre s'arrête là. »* with *« Vous déclarez le refus de votre propriétaire, pour son compte. »* followed by the warning block with the title *Sans retour possible* and the sentence *L'offre s'arrêtera là.* Change nothing else.

- [ ] **Step 2: Update B's relay form in the v2 standing prototype**

In `received.html`, in the `received-relay` form, replace the same sentence with *« Vous déclarez le refus de votre propriétaire, pour son compte. L'agent de l'acheteur en est prévenu. »* followed by the same warning block (*Sans retour possible* / *L'offre s'arrêtera là.*).

- [ ] **Step 3: Update the e-signature standing prototype**

In `modules/ndopify-esignature/src/main/html/offer.html`:

- `buyer-refuse-form`: intro *« Votre agent en sera prévenu. »* + warning (*Sans retour possible* / *L'offre s'arrêtera là.*) before the *Précisions* field;
- `owner-approve-confirm`: keep both consequence sentences, then the warning (*Décision définitive* / *Une fois approuvée, l'offre ne pourra plus être refusée.*) directly above the actions;
- `owner-refuse-form`: intro *« L'agent de l'acheteur en sera prévenu. »* + warning (*Sans retour possible* / *L'offre s'arrêtera là.*) before the reason choices.

This file is the static mock, so copy the inline warning `<svg class="icon" …>` the page's other alert blocks already use into each `alert alert--warning` block (this tree has no Thymeleaf fragments).

- [ ] **Step 4: Render-check the three prototype pages at 390 px and 1440 px**

Open each page in a browser, select the changed states (`show.html`'s send and own-listing relay, `received.html`'s relay, `offer.html`'s buyer refusal, owner approval and owner refusal), and check: the warning sits after the introduction and before the fields/action, the action stays the card's single primary or danger button, and nothing overflows at 390 px or 200 % zoom.

Expected: the warning wraps inside the card; no horizontal scroll; the `alert--warning` colours and icon are the shipped ones.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/html/v2/offer/show.html \
        modules/ndopify-partner-central/src/main/html/v2/offer/received.html \
        modules/ndopify-esignature/src/main/html/offer.html
git commit -m "docs(npc, esignature): the offer confirmations lead with what cannot be undone" -m "Refs #589"
```

### Task 2: A's send and own-listing relay confirmations in Partner Central

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html` (the `data-offer-send-form` and `data-offer-relay-form` forms; the page comment above them)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1's warning block and approved copy.
- Produces: the served send and relay forms with `<p>` introduction, then `.alert.alert--warning` carrying `p.alert__title` and one `p`, then the `fieldset.choices` / `.form__actions`; the two test methods assert that order.

- [ ] **Step 1: Write the failing assertions in `OfferTemplateTest`**

In `the send confirmation opens in the draft's panel as a POST form`, replace the existing expected-sentence `assertEquals` (the one ending in *Ses conditions ne pourront plus être modifiées.*) with the shortened introduction and the warning assertions, keeping the `val deadline` line above it:

```kotlin
        val intro = form.selectFirst("p")!!
        assertEquals(
            norm("Ray Sponsible la recevra par e-mail, à signer avant le $deadline."),
            plain(intro),
        )
        val warning = form.selectFirst(".alert.alert--warning")!!
        assertEquals(
            listOf("Conditions figées", "Une fois envoyée, l'offre ne pourra plus être modifiée."),
            warning.select("p").map { plain(it) },
        )
        assertEquals(intro, warning.previousElementSibling())
        assertTrue(warning.nextElementSibling()!!.hasClass("form__actions"))
        assertNull(warning.attr("role"))
        assertNull(warning.attr("tabindex"))
```

In `the own inventory relays the owner's refusal with the four reasons and no Accepter`, add after the form's checks:

```kotlin
        val intro = form.selectFirst("p")!!
        assertEquals(norm("Vous déclarez le refus de votre propriétaire, pour son compte."), plain(intro))
        val warning = form.selectFirst(".alert.alert--warning")!!
        assertEquals(
            listOf("Sans retour possible", "L'offre s'arrêtera là."),
            warning.select("p").map { plain(it) },
        )
        assertEquals(intro, warning.previousElementSibling())
        assertTrue(warning.nextElementSibling()!!.hasClass("choices"))
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferTemplateTest`

Expected: FAIL — the send test's first `p` still carries *Ses conditions ne pourront plus être modifiées.*, and no `.alert.alert--warning` exists in either form.

- [ ] **Step 3: Port the block into the served template**

In `templates/offer/show.html`:

- in the send form (`data-offer-send-form`), remove *« Ses conditions ne pourront plus être modifiées. »* from the introduction and insert the warning block after it, with `<svg th:replace="~{fragments/icon :: warning}"></svg>`, the title *Conditions figées* and the sentence *Une fois envoyée, l'offre ne pourra plus être modifiée.*;
- in the relay form (`data-offer-relay-form`), replace *« Vous déclarez le refus de votre propriétaire, pour son compte : l'agent de l'acheteur en est prévenu et l'offre s'arrête là. »* with *« Vous déclarez le refus de votre propriétaire, pour son compte. »* and insert the warning (*Sans retour possible* / *L'offre s'arrêtera là.*) before the `fieldset.choices`;
- add one clause to the page's comment saying the confirmation leads with its irreversible consequence in a warning alert.

Change nothing else: the buttons, the hidden `version`, the form actions, the danger zones and the forward form stay byte-identical.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=OfferTemplateTest`

Expected: PASS, all methods green.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt
git commit -m "feat(npc): A's offer confirmations lead with what cannot be undone" -m "Refs #589"
```

### Task 3: B's relayed-refusal confirmation in Partner Central

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html` (the `data-received-relay-form`; the page comment above it)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1's warning block and approved copy.
- Produces: the served relay form with the introduction, then `.alert.alert--warning`, then the `fieldset.choices`; the relay test asserts that order.

- [ ] **Step 1: Write the failing assertions in `ReceivedOfferTemplateTest`**

In `the relay form has the four reasons and 1 000 characters`, add after the existing checks:

```kotlin
        val intro = form.selectFirst("p")!!
        assertEquals(
            "Vous déclarez le refus de votre propriétaire, pour son compte. " +
                "L'agent de l'acheteur en est prévenu.",
            plain(intro),
        )
        val warning = form.selectFirst(".alert.alert--warning")!!
        assertEquals(
            listOf("Sans retour possible", "L'offre s'arrêtera là."),
            warning.select("p").map { plain(it) },
        )
        assertEquals(intro, warning.previousElementSibling())
        assertTrue(warning.nextElementSibling()!!.hasClass("choices"))
        assertNull(warning.attr("role"))
        assertNull(warning.attr("tabindex"))
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ReceivedOfferTemplateTest`

Expected: FAIL — the introduction still carries *… et l'offre s'arrête là.*, and no `.alert.alert--warning` exists in the form.

- [ ] **Step 3: Port the block into the served template**

In `templates/offer/received.html`'s `data-received-relay-form`, replace *« Vous déclarez le refus de votre propriétaire, pour son compte : l'agent de l'acheteur en est prévenu et l'offre s'arrête là. »* with *« Vous déclarez le refus de votre propriétaire, pour son compte. L'agent de l'acheteur en est prévenu. »* and insert the warning (*Sans retour possible* / *L'offre s'arrêtera là.*) with `<svg th:replace="~{fragments/icon :: warning}"></svg>` before the `fieldset.choices`. Add one clause to the page comment. Leave the transmit form, the states, the dates and the actions untouched.

Note the named deviation: the sale relay sample of the approved prototype says *votre vendeur*, while this page labels the owner *Votre propriétaire* in every state; this story keeps the page's label for both offer types and does not split the template by type.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ReceivedOfferTemplateTest`

Expected: PASS, all methods green.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/received.html \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt
git commit -m "feat(npc): B's relayed refusal leads with what cannot be undone" -m "Refs #589"
```

### Task 4: The buyer's and owner's confirmations on the e-signature portal

**Files:**
- Modify: `modules/ndopify-esignature/src/main/resources/templates/offer.html` (`refuse`, `owner-approve-confirm`, `owner-refuse-form`; the page comment above them)
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1's warning block and approved copy.
- Produces: the three served forms with the introduction, then `.alert.alert--warning`, then their fields/actions; the tests assert that order and the copy.

- [ ] **Step 1: Write the failing assertions in `OfferSignTemplateTest`**

In `the refusal form`, add:

```kotlin
        val intro = form.selectFirst("p")!!
        assertEquals("Votre agent en sera prévenu.", intro.text())
        val warning = form.selectFirst(".alert.alert--warning")!!
        assertEquals(
            listOf("Sans retour possible", "L'offre s'arrêtera là."),
            warning.select("p").map { it.text() },
        )
        assertEquals(intro, warning.previousElementSibling())
        assertTrue(warning.elementSiblingIndex() < form.selectFirst("div.field")!!.elementSiblingIndex())
```

In `the owner's approval confirmation states the consequences before it records`, add after the existing text assertions:

```kotlin
        val warning = form.selectFirst(".alert.alert--warning")!!
        assertEquals(
            listOf("Décision définitive", "Une fois approuvée, l'offre ne pourra plus être refusée."),
            warning.select("p").map { it.text() },
        )
        assertEquals("L'agent de l'acheteur en sera prévenu.", warning.previousElementSibling()?.text())
        assertTrue(warning.elementSiblingIndex() < form.selectFirst(".form__actions")!!.elementSiblingIndex())
```

In `the owner's refusal form lists the four reasons and Précisions`, add:

```kotlin
        val intro = form.selectFirst("p")!!
        assertEquals("L'agent de l'acheteur en sera prévenu.", intro.text())
        val warning = form.selectFirst(".alert.alert--warning")!!
        assertEquals(
            listOf("Sans retour possible", "L'offre s'arrêtera là."),
            warning.select("p").map { it.text() },
        )
        assertEquals(intro, warning.previousElementSibling())
        assertTrue(warning.elementSiblingIndex() < form.selectFirst("fieldset.choices")!!.elementSiblingIndex())
        assertNull(warning.attr("role"))
        assertNull(warning.attr("tabindex"))
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-esignature && mvn test -Dtest=OfferSignTemplateTest`

Expected: FAIL — the three introductions still carry the irreversible clause and none has an `.alert.alert--warning`.

- [ ] **Step 3: Port the blocks into the served template**

In `templates/offer.html`:

- `refuse`: intro *« Votre agent en sera prévenu. »* + warning (*Sans retour possible* / *L'offre s'arrêtera là.*) before the *Précisions* `div.field`;
- `owner-approve-confirm`: keep *« L'offre sera acceptée… »* and *« L'agent de l'acheteur en sera prévenu. »*, then the warning (*Décision définitive* / *Une fois approuvée, l'offre ne pourra plus être refusée.*) before the hidden inputs and the `.form__actions`;
- `owner-refuse-form`: intro *« L'agent de l'acheteur en sera prévenu. »* + warning (*Sans retour possible* / *L'offre s'arrêtera là.*) before the `data-reason-summary` error alert and the `fieldset.choices`.

Use the page's local `~{::warning-icon}` fragment in the `alert alert--warning` block. Add one clause to the page comment. Leave the hidden `consent` / `contentHash`, the submits and the other steps untouched.

- [ ] **Step 4: Run the test to verify it passes**

Run: `cd modules/ndopify-esignature && mvn test -Dtest=OfferSignTemplateTest`

Expected: PASS, all methods green.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-esignature/src/main/resources/templates/offer.html \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt
git commit -m "feat(esignature): the offer confirmations lead with what cannot be undone" -m "Refs #589"
```

### Task 5: Record the pattern in the design system

**Files:**
- Modify: `docs/references/design/patterns.md` (a new `## Consequential confirmations` section between `## Destructive actions` and `## Alerts and outcome flashes`)
- Modify: `DESIGN.md` (the Index table)

**Interfaces:**
- Consumes: the copy and placement Tasks 1–4 port.
- Produces: the one design rule later confirmations cite, indexed from `DESIGN.md`.

- [ ] **Step 1: Add the rule to `patterns.md`**

Insert between the two sections:

```markdown
## Consequential confirmations

A confirmation that leads to an irreversible action — sending an offer freezes its terms; an approval or a refusal
ends the negotiation — asks once, in its own form, and **leads with the consequence**:

- an `alert alert--warning` inside the form, immediately after the introduction, before the fields and the action;
- a short title naming the consequence (*Conditions figées*, *Sans retour possible*, *Décision définitive*) and one
  sentence saying what cannot be undone;
- the introduction says who is told or what happens next, never the irreversible consequence;
- the confirmation keeps its card and its single action button unchanged; the warning adds no new component, token,
  colour or accent.

An action that leaves a way back — a handoff another step can withdraw, a reversible state change — takes no such
warning: *cannot be undone* must be true.
```

- [ ] **Step 2: Index it in `DESIGN.md`**

Add the row after the *Danger zone (placement)* row:

```markdown
| [Consequential confirmations](docs/references/design/patterns.md#consequential-confirmations) | `patterns.md` |
```

- [ ] **Step 3: Commit**

```bash
git add docs/references/design/patterns.md DESIGN.md
git commit -m "docs(design): record the confirmations that lead with what cannot be undone" -m "Refs #589"
```

### Task 6: Verify both modules end to end

**Files:** none.

- [ ] **Step 1: Run both web apps' full builds**

Run: `cd modules/ndopify-partner-central && mvn verify` then `cd modules/ndopify-esignature && mvn verify`

Expected: ktlint green, every test green, the JaCoCo gate green. Neither module needs MySQL nor a running server.

- [ ] **Step 2: Walk the six confirmations in a browser at 390 px**

Start both apps (`mvn spring-boot:run` in each) and open A's draft (`?send=1`), A's own-listing relay (`?relay=1`), B's received relay (`?relay=1`), and the portal's buyer refusal, owner approval and owner refusal. Check each: the warning follows the introduction, precedes the fields/action, the action is the card's only primary/danger button, nothing overflows at 390 px or 200 % zoom, and the page reads the same with JavaScript disabled.

Expected: six confirmations, one warning each, no other confirmation changed.

- [ ] **Step 3: Confirm the exclusion guard**

`git diff --stat` must show only the eleven files of Tasks 1–5. The forward confirmation, the danger zones, the `received.html` transmit form and every other page must be absent from the diff.

- [ ] **Step 4: Commit any correction the walk found**

If a browser check forces a copy or spacing fix, change the template (and the standing prototype) and re-run the module's tests; else nothing to commit.

---

## Self-Review

**Spec coverage.** AC-1 → Task 2 (send); AC-2 → Task 2 (relay-own); AC-3 → Task 3; AC-4 → Task 4 (refusal); AC-5 → Task 4 (approval); AC-6 → Task 4 (owner refusal); AC-7 → the shared block in Tasks 1–4 plus Task 5's rule; AC-8 → the server-rendered templates and the no-JS browser walk (Tasks 2–4, Task 6); AC-9 → the exclusion guard (Task 6) and the untouched forms; AC-10 → Task 1 and Task 5. Every criterion has a task.

**Step scan.** Each step names one file set, one command or one exact copy block; no step says *handle the edge cases* or leaves a value open. The test code carries the exact strings and placement assertions.

**Type consistency.** The block is the same in Tasks 1–4 (`div.alert.alert--warning` → icon + `div` → `p.alert__title` + `p`); the test selectors (`form[data-offer-send-form]`, `form[data-offer-relay-form]`, `form[data-received-relay-form]`, `form[data-offer-refuse-form]`, `form[data-offer-owner-approve-form]`, `form[data-offer-owner-refuse-form]`) are the ones the existing tests already use.

**Review Focus coverage.** #1 is Task 6's diff guard; #2 is the exact `plain()` assertions; #3 is the `role`/`tabindex` assertions; #4 is the browser walks in Tasks 1 and 6; #5 is Task 3's note and assertion; #6 is Task 1 plus Tasks 2–4.

**Proportion.** The plan is longer than the diff it describes because it carries the six exact copy blocks and their assertions; no controller, view or model body is written, and no step transcribes a template's existing markup.
