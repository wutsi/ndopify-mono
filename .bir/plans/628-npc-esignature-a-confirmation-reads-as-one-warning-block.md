# A Confirmation Reads as One Warning Block — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every server-rendered step 2 confirmation on Partner Central and the e-signature portal is the `alert alert--warning` form itself — warning icon, one content `<div>`, title (except in a danger zone), consequence, fields, error and `.form__actions` — with no warning or info alert nested inside it.

**Architecture:** `modules/ndopify-partner-central` and `modules/ndopify-esignature` only. The approved prototype is the standing prototype tree (no PRD): `src/main/html/v2/` in Partner Central and `src/main/html/` in e-signature. The port adds one `form.alert--warning` rule to each served stylesheet, restructures eight Partner Central pages and the e-signature offer page, moves the document deletion into the document page's danger zone (with the page script's delete selectors following it), and records the pattern in `docs/references/design/patterns.md`, `DESIGN.md` and `do-and-donts.md`. No controller, view model, rules, route, field, version, flash, DTO, server, `ndopify-web-core` or migration change. `Shared code: none`.

**Tech Stack:** Spring Boot + Thymeleaf server-rendered templates; CSS in Partner Central's esbuild bundle and e-signature's served stylesheet; JUnit 5 with `kotlin.test` and Jsoup `Document` assertions in the modules' real-Thymeleaf `*TemplateTest`s; `node:test` + jsdom page-script tests in Partner Central.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/628 — the enriched story (its *Context*, *Grooming scope*, *Acceptance criteria*, *Risks*, *Assumptions* and *Prototype approved* sections) is the design artifact. The approved prototype is the baseline to port, never to redesign:

- [Partner Central `telegram.html`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/telegram.html), [`index.html`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/index.html), [`mandate.html`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/mandate.html), [`mandate/document.html`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/mandate/document.html), [`visit.html`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/visit.html), [`offer/show.html`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/offer/show.html), [`offer/received.html`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/offer/received.html);
- [Partner Central `partner-central.css`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/assets/css/partner-central.css), [`documents.css`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/assets/css/documents.css), [`partner-central.js`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js), [`mandate-documents.js`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/assets/js/mandate-documents.js), [README](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/html/v2/README.md);
- [e-signature `offer.html`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/html/offer.html), [`esignature.css`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/html/assets/css/esignature.css), [README](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/html/README.md).

There is no open story-level prerequisite: the pages and the CSS these confirmations live in are merged, and no shared contract or library release is involved. The user's prototype review moved *Supprimer le document* into the danger zone; the prototype and the story's AC-3 reflect it.

## Global Constraints

- **Modules:** `modules/ndopify-partner-central`, `modules/ndopify-esignature`, `docs/references/design/patterns.md`, `DESIGN.md` and `docs/references/design/do-and-donts.md`. No `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-web`, controller, view model, rules object, route, field name, version, flash, `pom.xml` or migration change. `Shared code: none`, so there is no release.
- **The block:** the step 2 `<form>` itself carries `alert alert--warning` (plus its page-specific hook). Its first child is the warning icon (`fragments/icon :: warning`, or e-signature's `::warning-icon`), its second child is one content `<div>`, and that div holds the title, the consequence, the fields, the outcome error and the `.form__actions`. No `role="status"`, `tabindex`, `aria-live` or focus move on the block: it is static content shown before the action (**DS-6, WEB-1, A11Y-1**).
- **The title:** a non-danger-zone confirmation's existing question/title becomes `.alert__title` inside the content div. The danger-zone confirmations — *Supprimer le document*, *Annuler le mandat*, *Supprimer le brouillon*, *Retirer l'offre*, *Déclarer le refus de mon client* — keep their section heading (with its `id`) and the step-1 link's anchor, and have no `.alert__title` of their own. The *Fin de l'offre* close confirmation has no title beyond its kept `close-title` heading; the fall-through keeps `Déclarer Sans suite ?` as `h3.alert__title#fall-through-title`.
- **The consequence:** one paragraph, one or two sentences. The old nested warning title/sentence is folded into it: *Envoyer au client* → "… à signer avant le {date}. Une fois envoyée, l'offre ne pourra plus être modifiée."; *Envoyer à l'agent du bien* → "… Ses conditions ne pourront plus être modifiées."; A's relay → "Vous déclarez le refus de votre propriétaire, pour son compte. L'offre s'arrêtera là."; B's relay → "Vous déclarez le refus de votre propriétaire, pour son compte. L'agent de l'acheteur en est prévenu. L'offre s'arrêtera là."; e-signature buyer refusal → "Votre agent en sera prévenu. L'offre s'arrêtera là."; owner refusal → "L'agent de l'acheteur en sera prévenu. L'offre s'arrêtera là."; owner approval → "L'offre sera acceptée, les deux mandats passeront sous offre et l'annonce restera visible mais n'acceptera plus d'offres ; l'agent de l'acheteur en sera prévenu. Une fois approuvée, l'offre ne pourra plus être refusée."; *Déclarer l'absence* → "L'absence ou le refus du code sera enregistré avec votre position. Faites la déclaration devant le bien." Everything else keeps its current approved copy; the prototype is the source when in doubt.
- **The outcome error:** a refused submit's `alert alert--error` summary is the only nested alert, first inside the content div (the fall-through form); no other `.alert--warning` or `.alert--info` is nested. Field errors stay `.field__error` (**A11Y-5**).
- **The actions:** a `.form__actions` block inside the content div; the way back (`btn--outline`) first, the submit last, its label and style unchanged (`btn--danger` destructive, `btn--primary` consequential). Below 640 px the actions are full width and the submit is on top, as `.form__actions` already does (**DS-6, WEB-3, A11Y-6**).
- **The CSS:** one rule per served stylesheet, ported verbatim from the approved prototype's `form.alert--warning` rule. It must set the warning surface (`--color-warning-bg` / `-fg` / `-border`) and out-specify the page-specific `.offer-ending__form`, `.mandate-close__form`, `.visit-close__form` and `.connect-confirm` classes that paint a white card; its content div takes `flex: 1; min-width: 0; margin-top: 0`; its direct children keep `--space-3` spacing. No new token, colour, font, radius, spacing value, component or variant (**DS-1, DS-2, DS-5**).
- **The danger-zone move:** *Supprimer le document* leaves `doc-manage__box` and becomes the document page's last section (`home-section mandate-close`) with the kept `h2#delete-title`, the step-1 lead and `btn--danger` link, and the step-2 form in place. The production page script's delete selectors follow: it hides the step-1 lead and buttons instead of the link, and focuses `#delete-title` instead of the removed `.alert__title`. No other script behaviour changes (**WEB-1, DS-6**).
- **The no-show block:** the *Déclaration géolocalisée* nested alert is removed; its instruction joins the consequence. The hidden latitude/longitude/accuracy inputs, the `visit-position` status and the existing no-show submit are untouched; no new location is collected, logged or exposed (**PRIV-2, PRIV-4**).
- **Accessibility and mobile:** headings stay in document order, every `aria-labelledby` resolves, a danger zone's anchor lands on its kept heading, the block wraps inside one column with no horizontal overflow at 390 px and 200 % zoom (**A11Y-1, A11Y-2, A11Y-3, A11Y-4, A11Y-8, WEB-3**).
- **Tests:** TDD first — each template change is driven by an assertion in the page's existing real-Thymeleaf `*TemplateTest`, written and seen red, with `kotlin.test`, Jsoup and the existing fixtures; the assertions check the rendered HTML, not a template expression (**TDD-1, TDD-2, TDD-3, TDD-4**). The page-script tests still pass after the document page move.
- **Documentation:** the design-system rule lives once in `patterns.md`, indexed by `DESIGN.md`, with the audit line in `do-and-donts.md`; no `CLAUDE.md`, page narrative or new prose elsewhere (**DOC-3, SOC-1**).
- **No collateral:** no new fragment, helper, parameter, model attribute, script or CSS selector; fixed French wording stays inline in the templates, per the module convention (**DRY-1, KISS-1, YAGNI-1, YAGNI-2**).

## Review Focus

1. **The page-specific form class wins and the block renders white.** `.offer-ending__form`, `.mandate-close__form`, `.visit-close__form` and `.connect-confirm` each set their own background and border, and `.form > * + *` adds a top margin to the content div. The new `form.alert--warning` rule must out-specify them, set the warning surface, zero the content div's top margin and space its children. Pinned by the CSS diff in Task 1 and the 390/1440 render check in every template task; no template test can see a computed style.
2. **A nested alert survives.** The old nested warning in send, forward, A's relay, e-signature buyer/owner refuse and owner approve, the no-show *Déclaration géolocalisée*, and the document delete title are the likely leftovers. Pinned by `assertNull(form.selectFirst(".alert--warning, .alert--info"))` in every confirmation test; a refused submit's `alert--error` summary is the only allowed nested alert (the fall-through and the e-signature owner refusal) and comes first.
3. **A danger zone loses its heading or anchor, or gains a title.** Document delete, mandate cancel, offer delete/withdraw and received relay must keep their kept heading's `id`, the step-1 href's fragment and no `.alert__title`. Pinned by Tasks 3, 4, 7 and 8's assertions on the heading id, the anchor and the absent title.
4. **The actions change order or style.** Every confirmation's way back stays `btn--outline` and the submit stays last in `.form__actions`; the labels and styles do not change. Pinned by the `.form__actions` children assertions in every task.
5. **A no-JS URL or JS toggle breaks.** The form is now the element the page script toggles; the `hidden` attribute and `data-*` hooks must stay on it, and the no-JS URL must still open it. Pinned by the no-JS tests and by `src/test/js/page-scripts.test.mjs`.
6. **The document page script hides the wrong element or focuses a removed title.** It must hide the step-1 lead and the buttons wrapper, and focus `#delete-title`. Pinned by Task 4's updated page-script assertion on `document.activeElement.id`.
7. **The e-signature consent or `contentHash` drifts.** The confirmation carries the hidden `consent` and `contentHash` fields unchanged; the owner approval keeps no consent checkbox. Pinned by `OfferSignTemplateTest`'s existing field assertions.
8. **The design-system record stays stale.** *Consequential confirmations* must be gone from `patterns.md`, `DESIGN.md` and `do-and-donts.md`; the new section is *Confirmations* and the index link points at `#confirmations`. Pinned by Task 9's grep.

---

### Task 1: The warning-block rule and the e-signature offer's three confirmations

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/css/partner-central.css` (add the `form.alert--warning` rule, inserted after the `.alert--error` rule)
- Modify: `modules/ndopify-esignature/src/main/resources/public/assets/css/esignature.css` (add the same rule after `.alert--error`)
- Modify: `modules/ndopify-esignature/src/main/resources/templates/offer.html` (`data-offer-refuse-form`, `data-offer-owner-refuse-form`, `data-offer-owner-approve-form`)
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt`

**Interfaces:**
- Consumes: the approved e-signature prototype `src/main/html/offer.html` and `src/main/html/assets/css/esignature.css`; the approved Partner Central prototype's `form.alert--warning` rule.
- Produces: the served `form.alert--warning` rule in both stylesheets; the three e-signature forms with classes `form offer-ending__form alert alert--warning`, icon first, one content div, `h2.alert__title`, the folded consequence, the existing fields and `.form__actions`.

- [ ] **Step 1: Write the failing assertions in `OfferSignTemplateTest`**

In all three tests, delete the old `val intro = ...` / `val warning = form.selectFirst(".alert.alert--warning")!!` assertions, including every `warning.previousElementSibling()` and `warning.elementSiblingIndex()` line; the title/next-sibling assertions below replace them.

In `the refusal form`, replace the nested-warning block with:

```kotlin
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        val title = form.selectFirst(".alert__title")!!
        assertEquals("Refuser cette offre ?", title.text())
        assertEquals(
            "Votre agent en sera prévenu. L'offre s'arrêtera là.",
            title.nextElementSibling()!!.text(),
        )
```

In `the owner's approval confirmation states the consequences before it records`, replace the `warning` assertions with:

```kotlin
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        val title = form.selectFirst(".alert__title")!!
        assertEquals("Approuver cette offre ?", title.text())
        assertEquals(
            "L'offre sera acceptée, les deux mandats passeront sous offre et l'annonce restera visible " +
                "mais n'acceptera plus d'offres ; l'agent de l'acheteur en sera prévenu. " +
                "Une fois approuvée, l'offre ne pourra plus être refusée.",
            title.nextElementSibling()!!.text().replace('\u00A0', ' '),
        )
```

In `the owner's refusal form lists the four reasons and Précisions`, replace the `warning` assertions with:

```kotlin
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        val title = form.selectFirst(".alert__title")!!
        assertEquals("Refuser cette offre ?", title.text())
        assertEquals(
            "L'agent de l'acheteur en sera prévenu. L'offre s'arrêtera là.",
            title.nextElementSibling()!!.text(),
        )
        assertTrue(
            form.selectFirst("[data-reason-summary]")!!.elementSiblingIndex() <
                form.selectFirst("fieldset.choices")!!.elementSiblingIndex(),
        )
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-esignature && mvn -Pfast test -Dtest=OfferSignTemplateTest`

Expected: FAIL — each form still has no `alert` class, its first child is the `h2`, and a nested `.alert.alert--warning` exists.

- [ ] **Step 3: Add the rule to both stylesheets and port the three e-signature forms**

Insert this exact rule in both stylesheets, after `.alert--error` and before the next section:

```css
/*
 * DESIGN.md › Confirmations: the step 2 form is itself the warning block. Its page-specific form class
 * (.offer-ending__form) may paint a white card; the warning surface wins, the content div fills the block, and the
 * title, consequence, fields, error and actions keep the block's rhythm.
 */
form.alert--warning {
    background: var(--color-warning-bg);
    color: var(--color-warning-fg);
    border-color: var(--color-warning-border);
}

form.alert--warning > div {
    flex: 1;
    min-width: 0;
    margin-top: 0;
}

form.alert--warning > div > * + * {
    margin-top: var(--space-3);
}
```

In `templates/offer.html`, port each of the three forms from the approved prototype:

- add `alert alert--warning` to the form's class list, keeping `form offer-ending__form`;
- make the warning icon the form's first child with `<th:block th:replace="~{::warning-icon}"></th:block>`;
- wrap the title, consequence, fields and actions in one `<div>`;
- turn the title into `h2.alert__title` with its existing `id` (`buyer-refuse-title`, `owner-approve-title`, `owner-refuse-title`);
- replace the nested warning with the folded consequence paragraph from the *Global Constraints*;
- move `.form__actions` inside the content div, keeping `Retour` (`btn--outline`) first and the submit last; keep the hidden `consent` and `contentHash` inputs unchanged.

Change nothing else: the `data-offer-refuse-form` / `data-offer-owner-refuse-form` / `data-offer-owner-approve-form` hooks, the fields, the reasons, the counters and the page header comment stay.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-esignature && mvn -Pfast test -Dtest=OfferSignTemplateTest`

Expected: PASS, all methods green.

- [ ] **Step 5: Render-check the three states at 390 px and 1440 px**

Open `src/main/html/offer.html?state=buyer-refuse-form`, `?state=owner-refuse-form` and `?state=owner-approve-confirm` (or the served templates if the app is running). Check: the form is the warning block, the icon is first, the title/question is inside it, the consequence is one paragraph, the actions are full width below 640 px and last-right above it, and nothing overflows.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/assets/css/partner-central.css \
        modules/ndopify-esignature/src/main/resources/public/assets/css/esignature.css \
        modules/ndopify-esignature/src/main/resources/templates/offer.html \
        modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignTemplateTest.kt
git commit -m "feat(npc, esignature): add the warning-block rule and port the e-signature confirmations" -m "Refs #628"
```

### Task 2: Partner Central — Telegram disconnect and home decline

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/telegram.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/index.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/telegram.css` (remove the dead `.connect-confirm__actions` rules)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/telegram/TelegramTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1's `form.alert--warning` rule and the generic block shape.
- Produces: `form#disconnect-confirm[data-telegram-disconnect-confirm]` and `form[data-decline-confirm]` as the warning blocks; the page scripts keep their existing `hidden` toggles.

- [ ] **Step 1: Write the failing assertions**

In `TelegramTemplateTest.the disconnect confirmation`, replace `panel.selectFirst("form")` with the panel's own attributes and add the block assertions:

```kotlin
        assertTrue(panel.hasClass("alert"))
        assertTrue(panel.hasClass("alert--warning"))
        assertEquals("svg", panel.children().first().tagName())
        assertNull(panel.selectFirst(".alert--warning, .alert--info"))
        assertEquals("/telegram/disconnect", panel.attr("action"))
        assertEquals("Annuler", panel.selectFirst(".form__actions a")?.text())
```

In `HomeTemplateTest.decline confirmation without JS`, take the confirm element once and replace `card.selectFirst("[data-decline-confirm] form")` with its own attributes:

```kotlin
        val confirm = card.selectFirst("[data-decline-confirm]")!!
        assertTrue(confirm.hasClass("alert"))
        assertTrue(confirm.hasClass("alert--warning"))
        assertEquals("svg", confirm.children().first().tagName())
        assertNull(confirm.selectFirst(".alert--warning, .alert--info"))
        assertEquals("/assignments/7/decline", confirm.attr("action"))
```

Keep the existing title/next-sibling, cancel-href and hidden assertions (they can read from `confirm`).

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=TelegramTemplateTest,HomeTemplateTest`

Expected: FAIL — the panel/confirm is still a `div` and its `<form>` is nested.

- [ ] **Step 3: Port the two confirmations**

`telegram.html`: replace the outer `<div id="disconnect-confirm" class="alert alert--warning connect-confirm" … th:if="${telegramDisconnect}">` and its nested `<form>` with one `<form id="disconnect-confirm" class="alert alert--warning connect-confirm" method="post" th:action="@{/telegram/disconnect}" th:if="${telegramDisconnect}" data-telegram-disconnect-confirm>`; the icon is first, one `<div>` holds `p.alert__title` (*Déconnecter Telegram ?*), the sentence (*Vos notifications reviendront par e-mail.*) and `.form__actions` (`Annuler` `btn--outline`, then the `btn--danger` submit).

`index.html`: replace the `<div class="alert alert--warning assignment__confirm" data-decline-confirm …>` and its nested `<form>` with one `<form class="alert alert--warning assignment__confirm" method="post" th:action="@{/assignments/{id}/decline(id=${a.id})}" data-decline-confirm th:attr="hidden=${confirming} ? null : 'hidden'">`; the icon is first, one `<div>` holds `p.alert__title` (*Refuser ce mandat ?*), the sentence (*Il passera à un autre agent, définitivement.*) and `.form__actions` (`Annuler` `btn--outline`, then `Confirmer le refus` `btn--primary`). Keep `data-decline-confirmed`, `data-decline-cancel`, `data-actions` and the hidden logic.

Remove the now-unused `.connect-confirm__actions` rules (all their declarations and media-query blocks) from `telegram.css`; the new `.form__actions` block supplies their spacing and phone layout.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=TelegramTemplateTest,HomeTemplateTest`

Expected: PASS.

- [ ] **Step 5: Render-check and commit**

Open `v2/telegram.html?connected=1&disconnect=1` and `v2/index.html?decline=7` at 390/1440 and with JavaScript off; check the block, the icon, the actions and the hidden toggle. Then:

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/telegram.html \
        modules/ndopify-partner-central/src/main/resources/templates/index.html \
        modules/ndopify-partner-central/src/main/assets/css/telegram.css \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/telegram/TelegramTemplateTest.kt \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt
git commit -m "feat(npc): Telegram and assignment confirmations are the warning block" -m "Refs #628"
```

### Task 3: Partner Central — mandate match dismiss and cancellation

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (`data-match-confirm`, `data-end-form="cancel"`)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css` (remove the dead `.alert > div > .assignment__actions` rule)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1's `form.alert--warning` rule.
- Produces: `form[data-match-confirm]` as the warning block; `form#end-form-cancel` as the danger-zone block under the kept `h2#end-title`, with no `.alert__title`.

- [ ] **Step 1: Write the failing assertions**

In `matches - dismiss confirmation open`, replace `confirm.selectFirst("form")` with the confirm element's own attributes:

```kotlin
        assertTrue(confirm.hasClass("alert"))
        assertTrue(confirm.hasClass("alert--warning"))
        assertEquals("svg", confirm.children().first().tagName())
        assertNull(confirm.selectFirst(".alert--warning, .alert--info"))
        assertEquals("/mandates/201/matches/9001/dismiss", confirm.attr("action"))
        assertEquals("post", confirm.attr("method"))
```

In `cancel form`, add:

```kotlin
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        assertNull(form.selectFirst(".alert__title"))
        assertEquals("end-title", form.selectFirst("h2")?.id())
        assertEquals("Confirmer l'annulation", form.selectFirst(".form__actions button[type=submit]")?.text())
        assertEquals("Retour", form.selectFirst(".form__actions a")?.text())
```

Keep the existing heading text, sale wording and field assertions.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=MandateTemplateTest`

Expected: FAIL — the match confirm is a `div` and the cancel form has no alert classes.

- [ ] **Step 3: Port both confirmations**

Match dismiss: make the `div.alert…data-match-confirm` a `<form class="alert alert--warning assignment__confirm" method="post" th:action="@{/mandates/{mid}/matches/{id}/dismiss(mid=${m.id},id=${match.id})}" data-match-confirm th:attr="hidden=${confirming} ? null : 'hidden'">`; icon first, one content div with `p.alert__title` (*Écarter ce bien ?*), the sentence (*Il ne vous sera plus proposé pour ce mandat.*) and `.form__actions` (`Annuler` outline first, `Confirmer` primary last).

Cancel: add `alert alert--warning` to the existing `form#end-form-cancel` class list (`form mandate-close__form`); the warning icon is the form's first child, one content div follows, and the existing `h2#end-title` (class `mandate-panel__title`) stays as the content div's first child — it is the kept danger-zone heading, not `.alert__title`. Move the `.mandate-panel__actions` to `.form__actions` inside the content div, `Retour` (`btn--outline`) first and `Confirmer l'annulation` (`btn--danger`) last. Keep the hidden attribute, the fields and the sale wording.

With both the home decline and the match dismiss now on `.form__actions`, remove the now-unused `.alert > div > .assignment__actions` rule from `home.css`.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=MandateTemplateTest`

Expected: PASS.

- [ ] **Step 5: Render-check and commit**

Open `v2/mandate.html?id=204` (Écarter) and `v2/mandate.html?id=201` (Annuler) at 390/1440 and without JavaScript; check the kept heading, the anchor, the block and the actions. Then:

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
        modules/ndopify-partner-central/src/main/assets/css/home.css \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): the mandate dismiss and cancellation are warning blocks" -m "Refs #628"
```

### Task 4: Partner Central — document deletion as the danger zone

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate/document.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/js/mandate-document.js` (`initDocument`'s delete block)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/document.css` (remove the dead `.doc-manage__box`, `.doc-manage__box > * + *`, `.doc-manage .alert form` and `.doc-manage .alert__title:focus` rules; add `#delete-title:focus { outline: none; }`)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs` (the document delete test)

**Interfaces:**
- Consumes: Task 1's `form.alert--warning` rule and the approved prototype's danger-zone placement.
- Produces: `section[data-document-delete-section]` as the document page's last section, `h2#delete-title`, `a[data-delete-open]`, `form#delete-confirm[data-delete-confirm][data-delete-form]` (no `.alert__title`), and a page script that hides the step-1 lead/buttons and focuses `#delete-title`.

- [ ] **Step 1: Write the failing assertions**

In `document - the delete confirmation open without JS`, delete the old `panel`, `.alert__title` and `aria-expanded` assertions and select the danger zone and its form:

```kotlin
        val zone = page.selectFirst("section[data-document-delete-section]")!!
        assertEquals("delete-title", zone.attr("aria-labelledby"))
        assertEquals("Supprimer le document", zone.selectFirst("h2#delete-title")?.text())
        assertNull(zone.nextElementSibling())
        val form = zone.selectFirst("form[data-delete-confirm]")!!
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        assertNull(form.selectFirst(".alert__title"))
        assertEquals("delete-title", form.attr("aria-labelledby"))
        assertEquals("/mandates/301/documents/3103/delete", form.attr("action"))
        assertNull(zone.selectFirst("a[data-delete-open]")) // step 2 replaces the step-1 link
```

Add a closed-state test:

```kotlin
    @Test
    fun `document - the delete danger zone is the last section`() {
        val page = render(get("/mandates/$MANDATE_ID/documents/$DOCUMENT_ID"))

        val zone = page.selectFirst("section[data-document-delete-section]")!!
        assertNull(zone.nextElementSibling())
        assertEquals("Supprimer le document", zone.selectFirst("h2#delete-title")?.text())
        assertTrue(zone.selectFirst("form[data-delete-confirm]")!!.hasAttr("hidden"))
        val link = zone.selectFirst("a[data-delete-open]")!!
        assertEquals(
            "/mandates/301/documents/3103?delete=1#delete-title",
            link.attr("href"),
        )
        assertEquals("btn btn--danger", link.className())
    }
```

Update `document - the delete confirmation of a one-page piece` to read the sentence from `zone.selectFirst("form[data-delete-confirm] p")`. Add `assertNull(page.selectFirst("section[data-document-delete-section]"))` to `document - read-only on a closed mandate`.

In `page-scripts.test.mjs`'s `mandate documents, document page: the delete confirmation opens in place`, after `assert.equal(confirm.hidden, false)` add:

```js
    assert.equal(page.document.activeElement.id, "delete-title");
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=MandateDocumentTemplateTest` and then `node --test src/test/js/page-scripts.test.mjs`

Expected: FAIL — the section does not exist, the delete is still inside `doc-manage__box`, and the script focuses the removed `.alert__title`.

- [ ] **Step 3: Move the deletion and update the script**

In `templates/mandate/document.html`:

- leave `div.doc-manage` with only the Renommer block (update its comment);
- after it, add the last child of `div.stack`:

```html
<section class="home-section mandate-close" aria-labelledby="delete-title"
         th:if="${d.writable}" data-document-delete-section>
    <h2 class="mandate-panel__title" id="delete-title" tabindex="-1">Supprimer le document</h2>
    <p data-delete-lead th:unless="${deleting}">Le document et ses pages seront supprimés définitivement.</p>
    <div class="mandate-panel__actions mandate-close__buttons" th:unless="${deleting}">
        <a class="btn btn--danger"
           th:href="@{/mandates/{id}/documents/{documentId}(id=${d.mandateId},documentId=${d.id},delete=1)}#delete-title"
           th:attr="aria-expanded=${deleting},aria-controls=delete-confirm" data-delete-open>Supprimer le document</a>
    </div>
    <form id="delete-confirm" class="alert alert--warning" method="post"
          th:action="@{/mandates/{id}/documents/{documentId}/delete(id=${d.mandateId},documentId=${d.id})}"
          th:hidden="${!deleting}" aria-labelledby="delete-title"
          data-delete-confirm data-delete-form>
        <svg th:replace="~{fragments/icon :: warning}"></svg>
        <div>
            <p><span th:text="${#lists.size(d.pages) > 1 ? 'Ses ' + #lists.size(d.pages) + ' pages seront supprimées' : 'Sa page sera supprimée'}">Ses 2 pages seront supprimées</span> définitivement.</p>
            <div class="form__actions">
                <a class="btn btn--outline"
                   th:href="@{/mandates/{id}/documents/{documentId}(id=${d.mandateId},documentId=${d.id})}"
                   data-delete-cancel>Annuler</a>
                <button type="submit" class="btn btn--danger">Supprimer</button>
            </div>
        </div>
    </form>
</section>
```

Update the page's header comment: the deletion is the page's last section, the danger zone, under the kept heading.

In `src/main/assets/js/mandate-document.js`'s `initDocument` delete block:

```js
        var buttons = open.closest(".mandate-close__buttons");
        var lead = $("[data-delete-lead]", documentRoot);

        function show(visible) {
            confirm.hidden = !visible;
            if (buttons) buttons.hidden = visible;
            if (lead) lead.hidden = visible;
            open.setAttribute("aria-expanded", visible ? "true" : "false");
            if (visible) {
                var heading = $("#delete-title", documentRoot);
                if (heading) heading.focus();
            }
        }
```

Keep the `?delete=1` no-JS branch and the cancel listener unchanged (they call `show`).

In `document.css`, remove the now-unused `.doc-manage__box`, `.doc-manage__box > * + *`, `.doc-manage .alert form` and `.doc-manage .alert__title:focus` rules; add `#delete-title:focus { outline: none; }` for the kept heading the script focuses.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=MandateDocumentTemplateTest` then `node --test src/test/js/page-scripts.test.mjs`

Expected: PASS — the section is the last child, the form carries the block and the kept heading, the JS focuses `#delete-title`, and the page-script test sees `activeElement.id === "delete-title"`.

- [ ] **Step 5: Render-check and commit**

Open `v2/mandate/document.html?id=301&document=3103&delete=1#delete-title` and the same page without `delete=1` at 390/1440 and without JavaScript; check the danger zone is last, the anchor scrolls to the kept heading, the step-1 lead/buttons hide when the form opens, and no title is inside the block. Then:

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/mandate/document.html \
        modules/ndopify-partner-central/src/main/assets/js/mandate-document.js \
        modules/ndopify-partner-central/src/main/assets/css/document.css \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/document/MandateDocumentTemplateTest.kt \
        modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs
git commit -m "feat(npc): document deletion is the page's danger zone" -m "Refs #628"
```

### Task 5: Partner Central — visit refusals, cancellations and absence

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/visit.html` (`data-close-form="refuse"`, `"cancel"` in the CONFIRMED and WINDOW panels, `"no-show"`)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1's `form.alert--warning` rule.
- Produces: the four visit close forms with classes `form visit-close__form alert alert--warning`, icons first, one content div, their `h2.alert__title` titles, the no-show consequence and no nested warning.

- [ ] **Step 1: Write the failing assertions**

In `requested close refuse`, `confirmed close cancel` and `window close cancel`, take the form element as `val form` (e.g. `val form = close.selectFirst("[data-close-form=cancel]")!!`) and add:

```kotlin
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        assertEquals("btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--danger", form.selectFirst(".form__actions button[type=submit]")?.className())
```

In `window close no show`, take `val form = close.selectFirst("[data-close-form=no-show]")!!`, add the same block assertions and assert the consequence:

```kotlin
        val form = close.selectFirst("[data-close-form=no-show]")!!
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        assertEquals(
            "L'absence ou le refus du code sera enregistré avec votre position. Faites la déclaration devant le bien.",
            form.selectFirst(".alert__title")?.nextElementSibling()?.text(),
        )
```

Replace `the no-show warning says the declaration is geolocated` with `the no-show block states the geolocation consequence`: select the no-show form, assert the sentence above, assert no nested `.alert--warning`, and assert the hidden `latitude`/`longitude`/`accuracyMeters` inputs remain.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=VisitTemplateTest`

Expected: FAIL — the forms have no alert classes and the no-show block still contains the *Déclaration géolocalisée* nested alert.

- [ ] **Step 3: Port the four confirmations**

For each form (`close-form-refuse`, `confirmed-cancel-form`, `noshow-form`, `window-cancel-form`):

- add `alert alert--warning` to the class list, keeping `form visit-close__form`;
- make the warning icon the form's first child (`fragments/icon :: warning`);
- wrap the title, consequence, fields and actions in one `<div>`;
- change the title's class from `visit-form__title` to `alert__title`, keeping its `th:id` (`close-title-refuse`, `close-title-cancel`, `close-title-noshow`);
- keep the consequence and the fields;
- move `.mandate-panel__actions` to `.form__actions` inside the content div, `Retour` (`btn--outline`) first and the submit (`btn--danger`) last.

For `noshow-form`, remove the nested `<div class="alert alert--warning">` that carries the *Déclaration géolocalisée* title; the consequence becomes *« L'absence ou le refus du code sera enregistré avec votre position. Faites la déclaration devant le bien. »*. Keep the hidden latitude/longitude/accuracy inputs and the `visit-position` status block unchanged.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=VisitTemplateTest`

Expected: PASS.

- [ ] **Step 5: Render-check and commit**

Open `v2/visit.html?id=7001` (Refuser), `?id=7004` (Annuler), `?id=7007&close=no-show`, `?id=7007&close=cancel` at 390/1440 and without JavaScript; check the block, the titles, the actions and the no-show consequence. Then:

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/visit.html \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt
git commit -m "feat(npc): the visit confirmations are warning blocks" -m "Refs #628"
```

### Task 6: Partner Central — the offer's send, forward and relay confirmations

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html` (`data-offer-send-form`, `data-offer-forward-form`, `data-offer-relay-form`; the page header comment)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1's `form.alert--warning` rule and the approved prototype's folded copy.
- Produces: the three forms with classes `form offer-ending__form alert alert--warning`, icons first, one content div, their `h3.alert__title` / `h2.alert__title` titles, the folded consequences and `.form__actions`.

- [ ] **Step 1: Write the failing assertions**

In `the send confirmation opens in the draft's panel as a POST form` and `the forward confirmation is a POST form with the version`, add to each form:

```kotlin
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--primary", form.selectFirst(".form__actions button[type=submit]")?.className())
```

In `the own inventory relays the owner's refusal with the four reasons and no Accepter`, add the same class/icon/no-nested assertions, but the submit is the refusal's `btn btn--danger`:

```kotlin
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--danger", form.selectFirst(".form__actions button[type=submit]")?.className())
```

Update each expected consequence:

- send: `"... à signer avant le $deadline. Une fois envoyée, l'offre ne pourra plus être modifiée."`
- forward: `"... Ses conditions ne pourront plus être modifiées."`
- relay: `"Vous déclarez le refus de votre propriétaire, pour son compte. L'offre s'arrêtera là."`

and assert the title is the content div's first child: `assertEquals("send-title", form.selectFirst(".alert__title")?.id())` (resp. `forward-title`, `relay-title`).

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=OfferTemplateTest`

Expected: FAIL — the forms have no alert classes and each still contains a nested warning.

- [ ] **Step 3: Port the three forms**

For each form:

- add `alert alert--warning` to `class="form offer-ending__form"`;
- make the warning icon (`fragments/icon :: warning`) the form's first child;
- wrap the title, consequence, fields and actions in one content `<div>`;
- change the title's class to `alert__title`, keeping `send-title`, `forward-title`, `relay-title`;
- replace the nested warning with the folded sentence from the *Global Constraints*;
- move `.form__actions` inside the content div, `Retour` (`btn--outline`) first and the submit last.

Keep the hidden `version`, the fields, the `data-offer-*-form` hooks and the existing `aria-labelledby` unchanged. Update the page's header comment so it says the send, forward and relay confirmations are the warning block itself, never a nested alert.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=OfferTemplateTest`

Expected: PASS.

- [ ] **Step 5: Render-check and commit**

Open `v2/offer/show.html?id=8002&send=1`, `?state=forward-confirm` and `?state=relay-form-own` at 390/1440 and without JavaScript; check the block, the folded consequence and the actions. Then:

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt
git commit -m "feat(npc): the offer send, forward and relay confirmations are warning blocks" -m "Refs #628"
```

### Task 7: Partner Central — the offer's close, fall-through, draft deletion and withdrawal

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html` (`data-offer-close-form`, `data-offer-fall-through-form`, `data-offer-delete-form`, `data-offer-withdraw-form`)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1's `form.alert--warning` rule; Task 6's page header comment.
- Produces: the four forms as warning blocks; close/delete/withdraw have no `.alert__title` (kept `close-title` / `delete-title` / `withdraw-title`); the fall-through keeps `h3.alert__title#fall-through-title` and its `alert--error` summary first.

- [ ] **Step 1: Write the failing assertions**

In `an accepted offer offers the close, and close=1 opens the server-rendered confirmation`:

```kotlin
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        assertNull(form.selectFirst(".alert__title"))
        assertEquals("close-title", form.attr("aria-labelledby"))
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--primary", form.selectFirst(".form__actions button[type=submit]")?.className())
```

In `an accepted offer offers the fall-through, and fall-through=1 opens the server-rendered confirmation`:

```kotlin
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        assertEquals("fall-through-title", form.selectFirst(".alert__title")?.id())
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--danger", form.selectFirst(".form__actions button[type=submit]")?.className())
```

In `a refused declaration keeps the answers and shows the errors`, add:

```kotlin
        assertEquals("alert alert--error", form.selectFirst(".alert--error")?.className())
        assertEquals(form.selectFirst(".alert--error"), form.selectFirst("div")?.children()?.first())
```

In `the deletion confirmation opens in the danger zone and keeps the page` and `the withdrawal confirmation is a POST form in the danger zone`:

```kotlin
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        assertNull(form.selectFirst(".alert__title"))
        assertEquals("delete-title", form.attr("aria-labelledby")) // withdraw: withdraw-title
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--danger", form.selectFirst(".form__actions button[type=submit]")?.className())
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=OfferTemplateTest`

Expected: FAIL — the forms have no alert classes.

- [ ] **Step 3: Port the four forms**

For each form:

- add `alert alert--warning` to `class="form mandate-close__form"`;
- make the warning icon (`fragments/icon :: warning`) the form's first child;
- wrap the content in one `<div>`;
- **close, delete and withdraw:** no `.alert__title`; the kept `h2#close-title` / `#delete-title` / `#withdraw-title` stays outside and the form's `aria-labelledby` keeps pointing at it;
- **fall-through:** keep the existing `alert alert--error` summary as the content div's first child, then `h3.alert__title#fall-through-title`, then the consequence and fields;
- move `.form__actions` inside the content div, `Retour` (`btn--outline`) first and the submit last.

Keep all hidden `version` inputs, fields, `data-*` hooks and the existing actions. The page header comment already covers the danger zone; add the close/fall-through sentence if needed.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=OfferTemplateTest`

Expected: PASS.

- [ ] **Step 5: Render-check and commit**

Open `v2/offer/show.html?state=close-confirm`, `?state=sans-suite-form-error`, `?state=with-b&withdraw=1` and `?id=8002` (delete draft) at 390/1440 and without JavaScript; check the kept headings, the fall-through error summary and the actions. Then:

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt
git commit -m "feat(npc): the offer close, fall-through, deletion and withdrawal are warning blocks" -m "Refs #628"
```

### Task 8: Partner Central — the received offer's relayed refusal

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html` (`data-received-relay-form`)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`

**Interfaces:**
- Consumes: Task 1's `form.alert--warning` rule; Task 7's danger-zone pattern.
- Produces: `form[data-received-relay-form]` as the warning block under the kept `h2#relay-title` (no `.alert__title`), with the folded consequence and `.form__actions`.

- [ ] **Step 1: Write the failing assertions**

In `the relay form has the four reasons and 1 000 characters`, add:

```kotlin
        assertTrue(form.hasClass("alert"))
        assertTrue(form.hasClass("alert--warning"))
        assertEquals("svg", form.children().first().tagName())
        assertNull(form.selectFirst(".alert--warning, .alert--info"))
        assertNull(form.selectFirst(".alert__title"))
        assertEquals("relay-title", form.attr("aria-labelledby"))
        assertEquals(
            "Vous déclarez le refus de votre propriétaire, pour son compte. L'agent de l'acheteur en est prévenu. L'offre s'arrêtera là.",
            form.selectFirst("div > p")?.text(),
        )
        assertEquals("btn btn--outline", form.selectFirst(".form__actions a")?.className())
        assertEquals("btn btn--danger", form.selectFirst(".form__actions button[type=submit]")?.className())
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=ReceivedOfferTemplateTest`

Expected: FAIL — the form has no alert classes and still contains a nested warning.

- [ ] **Step 3: Port the form**

Add `alert alert--warning` to `class="form mandate-close__form"`; make the warning icon the form's first child; wrap the consequence, fields and actions in one content div; keep the kept `h2#relay-title` outside (no `.alert__title`); replace the nested warning with the folded consequence; move `.form__actions` inside the content div, `Retour` first and `Déclarer le refus` (`btn--danger`) last. Keep the hidden `version`, the four reasons, the Précisions field and the `data-received-relay-form` hook.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn -Pfast test -Dtest=ReceivedOfferTemplateTest`

Expected: PASS.

- [ ] **Step 5: Render-check and commit**

Open `v2/offer/received.html?state=relay-form` at 390/1440 and without JavaScript; check the kept heading, the block and the actions. Then:

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/received.html \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt
git commit -m "feat(npc): the received offer's relay is a warning block" -m "Refs #628"
```

### Task 9: The design-system rule

**Files:**
- Modify: `docs/references/design/patterns.md` (replace *Consequential confirmations* with *Confirmations*)
- Modify: `DESIGN.md` (the index row)
- Modify: `docs/references/design/do-and-donts.md` (the audit line)

**Interfaces:**
- Consumes: the implemented block and the story's approved design rule.
- Produces: the one design-system record of the rule; no other document repeats it.

- [ ] **Step 1: Replace the pattern in `patterns.md`**

Delete the `## Consequential confirmations` section. Add, where it sat:

```markdown
## Confirmations

A step 2 confirmation is the `alert alert--warning` block itself, never an alert nested inside a card:

- the step 2 `<form>` carries `alert alert--warning`; its warning icon comes first, then one `<div>` holding the
  title (the question, `.alert__title`; none in a danger zone, whose kept heading names the action), the consequence,
  the fields, the outcome error and the actions (`.form__actions`);
- the consequence is one or two sentences; say "cannot be undone" only when it is true;
- never an `alert--warning` or `alert--info` inside it; a refused submit's `alert--error` summary is the only nested
  alert and comes first;
- fields keep their white surface; the submit keeps its style (`btn--danger` destructive, `btn--primary`
  consequential), with the way back `btn--outline` first;
- the danger zone (placement above) keeps its heading and anchor, and its confirmation has no title of its own.
```

- [ ] **Step 2: Update the `DESIGN.md` index and `do-and-donts.md`**

Replace the index row:

```markdown
| [Consequential confirmations](docs/references/design/patterns.md#consequential-confirmations) | `patterns.md` |
```

with:

```markdown
| [Confirmations](docs/references/design/patterns.md#confirmations) | `patterns.md` |
```

Add to `do-and-donts.md`:

```markdown
- Do [make a step 2 confirmation the warning block itself, never an alert inside it](patterns.md#confirmations).
- Don't [nest a warning or info alert inside a confirmation](patterns.md#confirmations).
```

- [ ] **Step 3: Verify the record**

Run:

```bash
rg -n "Consequential confirmations|consequential-confirmations" docs/references DESIGN.md
rg -n "Confirmations|#confirmations" docs/references/design/patterns.md DESIGN.md docs/references/design/do-and-donts.md
```

Expected: the first command prints nothing; the second prints the new section, the index row and the audit line.

- [ ] **Step 4: Commit**

```bash
git add docs/references/design/patterns.md DESIGN.md docs/references/design/do-and-donts.md
git commit -m "docs(design): record the confirmation warning-block pattern" -m "Refs #628"
```

### Task 10: Full verification and the no-JavaScript walk

**Files:** none.

- [ ] **Step 1: Run both modules' test suites and coverage gates**

```bash
cd modules/ndopify-partner-central && mvn verify
cd ../ndopify-esignature && mvn verify
```

Expected: PASS in both, ktlint clean, the JaCoCo gate green, and Partner Central's page-script tests green.

- [ ] **Step 2: Walk every confirmation without JavaScript at 390 px and 1440 px**

Open the prototype URLs from the story's *Prototype approved* section in a browser with JavaScript off, at 390 px and 1440 px, then with JavaScript on to check the in-place toggles. For each: the form is the warning block, the icon is first, the title (or the kept danger-zone heading) is right, the consequence is one sentence or two, no warning/info alert is nested, the way back is `btn--outline` first, the submit last, and the page has no horizontal scroll.

Expected: every confirmation matches the approved prototype; the document deletion's anchor lands on `#delete-title` and its script focuses that heading.

- [ ] **Step 3: Report**

Report the two `mvn verify` results and any deviation from the approved prototype by name; the story is ready for review, not implemented here.
