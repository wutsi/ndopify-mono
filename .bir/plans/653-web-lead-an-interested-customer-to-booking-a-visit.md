# web: lead an interested customer to booking a visit — Implementation Plan

> **For agentic workers:** use `superpowers:subagent-driven-development` or `superpowers:executing-plans`; steps use `- [ ]`.

**Story:** [#653](https://github.com/wutsi/ndopify-mono/issues/653) · **Module:** `ndopify-web` only (no server, DTO or shared-module change; no release).

**Goal:** after "Ça m'intéresse" the customer lands on a confirmation popup that leads to a visit request; an open visit shows its date and "Voir ma visite" in the page's top block, with no booking button.

**Design (approved prototype, ported, never redesigned):**
[`proposition.html`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-web/src/main/html/v2/proposition.html) in `modules/ndopify-web/src/main/html/v2/` (states `?state=accepted&answer=accepted`, `accepted-no-visit&answer=accepted`, `&fee=none`, `visit-requested`, `visit-confirmed`, `accepted`), with its
[`proposition.css`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-web/src/main/html/v2/assets/css/proposition.css) delta (the `#653` block) and
[`proposition.js`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-web/src/main/html/v2/assets/js/proposition.js). Live template:
[`match.html`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-web/src/main/resources/templates/match.html).
Approved assumptions: the top block says "l'agent" literally; the not-approved popup shows the fee and the WhatsApp CTA only; an agent with no WhatsApp number gives a popup with only "Fermer"; the slot keeps its `<type> · <date>` form; CHECKED_IN keeps "Visite en cours : <slot>".

## Global Constraints

SOC-1, SOC-4 (the controller redirects, `MatchPages` decides what shows, the template only renders), DRY-1 (the open-visit line is one fragment used by the top block, the price card and the unavailable block — do not paste a third copy), DRY-4, KISS-1 (no server "just accepted" signal: `?answer=accepted` is the trigger, as the flash already was), YAGNI-1, TDD-2, DOC-3 (module `CLAUDE.md` stays under its budget), BIND-1, TEN-2 (unchanged: `X-Tenant-ID`/token flow is not touched), WEB-1 (every page works without JavaScript: `:target`), A11Y-4 (popup focus, `Fermer` label, WhatsApp button's visually-hidden agent name), PRIV-2 (never `agentRemarks`; no new personal data on the page), DS-1 (existing tokens/components only: `modal`, `answer-sheet`, `visit-request__fee`, `answer__visit`).

## Review Focus

- **Redirect fragment:** the fragment `#accepted` goes only on the 2xx accept redirect. The 409 path (`/match/{id}`), the reject redirect and `?answer=rejected` carry none (MEMORY: a redirect branch must hand on what it is given — here, must not invent a popup).
- **Flash vs popup:** the accepted flash (`"C'est noté : ce logement vous intéresse…"`) must not show together with the popup; keep it only when the popup is not rendered.
- **A third copy of the open-visit block:** `match.html` already repeats it in the price card and the UNAVAILABLE block.
- **Popup conditions:** `answer=accepted` AND state ACCEPTED AND listing readable AND no open visit; the CTA follows `page.visit.form` (APPROVED), never a re-read of the mandate in the template.
- **One popup at a time** without JavaScript: `#accepted`, `#visit`, `#answer`, `#reject` are distinct `:target`s; with JavaScript `listing.js` opens the one in the hash and closes the others (verify the `#accepted` → `#visit` hand-over, the new `data-modal-open` link).
- **Bundled CSS:** every declaration of the prototype's `#653` block is copied, not summarized (see the `align-items: center` lesson of #580) and pinned in `BundledAssetsTest`.
- **Hand-typed `?answer=accepted` on a later visit** shows the popup again: accepted, known and harmless (the former flash behaved the same); it is documented in the KDoc, not defended against.

## File map

- Modify `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/match/MatchController.kt` — `answered()` takes the fragment.
- Modify `.../ui/match/MatchPage.kt`, `MatchPages.kt` — a `confirmation` on the page.
- Modify `modules/ndopify-web/src/main/resources/templates/match.html`; create `fragments/open-visit.html` only if a fragment is the way to avoid the third copy (the template test pins it).
- Modify `modules/ndopify-web/src/main/assets/css/proposal.css`, `assets/js/proposal.js`.
- Modify tests: `MatchControllerTest`, `MatchPagesTest`, `MatchTemplateTest`, `BundledAssetsTest` (all under `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/`).
- Modify `modules/ndopify-web/CLAUDE.md` (the accept redirect and the popup), and the `match.html` header comment. The standing prototype under `src/main/html/` is already updated; never delete anything in it.

## Task 1 — Redirect carries the fragment (`ndopify-web`)

- [ ] **Test first** in `MatchControllerTest`: `accept` redirects to `/match/12?answer=accepted#accepted` (replace the assertion at the existing `…?answer=accepted` check); `reject` still redirects to `/match/12?answer=rejected` with no fragment; the 409 on accept still redirects to `/match/12`.
- [ ] `answered(id, answer, fragment: String? = null)`: on success `redirect("/match/$id?answer=$answer" + (fragment?.let { "#$it" } ?: ""))`; `accept` passes `"accepted"`. `RedirectView` keeps the fragment (`setExposeModelAttributes(false)` is already set); assert the exact `Location` header.
- [ ] KDoc of the class: "A posted accept redirects with `?answer=accepted#accepted` for the confirmation popup."
- [ ] Run `mvn -Pfast test -Dtest='MatchControllerTest'` in `modules/ndopify-web`.

## Task 2 — The page says what the popup shows (`ndopify-web`)

- [ ] **Tests first** in `MatchPagesTest` (fixtures in `MatchFixtures`): with `answer = "accepted"`, state ACCEPTED, listing readable, no open visit:
  - mandate APPROVED, visit fee 5 000 → `page.confirmation` set, `visitFee` = the short formatted fee, `canPlanVisit = true`, `page.flash == null`;
  - mandate not APPROVED → `canPlanVisit = false`, WhatsApp URL from the page's `agentWhatsappUrl`;
  - no fee → `visitFee == null` (the template says "Aucun frais de visite");
  - open visit present, or listing gone (UNAVAILABLE), or `answer = "rejected"`, or no `answer` → `confirmation == null`; the flash is unchanged in those cases (`accepted` still gives its flash when the popup is not rendered).
- [ ] `MatchPage`: `val confirmation: AcceptedConfirmation?` with `data class AcceptedConfirmation(val visitFee: String?, val canPlanVisit: Boolean)` (KDoc: shown only right after accepting, replaces the flash). `MatchPages.of`: build it from the existing `visitFee` (already `formatter`-formatted — never a hard-coded amount or "FCFA") and `panel.form != null`; the existing accepted `flash` branch returns null only when `confirmation != null`.
- [ ] Update the `MatchPages` KDoc paragraph on the flash.
- [ ] Run `mvn -Pfast test -Dtest='MatchPagesTest'`.

## Task 3 — Template: top block and confirmation popup (`ndopify-web`)

- [ ] **Tests first** in `MatchTemplateTest` (real Thymeleaf engine), ported from the prototype states:
  - open visit REQUESTED: the `.proposal-next` block contains "Visite demandée : <slot> — l'agent vous confirme la date" and a `Voir ma visite` link to `/visits/{id}`; **no** "Demander une visite" anywhere in the document (top block, price card, bar). CONFIRMED: "Visite confirmée : <slot>" (no "l'agent vous confirme"). CHECKED_IN: "Visite en cours : <slot>".
  - ACCEPTED with the form (APPROVED), no open visit: the booking button is present, no `#accepted` popup without confirmation.
  - confirmation APPROVED with fee: `#accepted` popup titled "C'est noté, Serge est prévenu", fee `5K FCFA` shown, a `Planifier une visite` link `href="#visit"` with `data-modal-open`, no WhatsApp link; without fee: "Aucun frais de visite".
  - confirmation not approved: a `Contacter … sur WhatsApp` link to `agentWhatsappUrl` (agent name in a `visually-hidden` span), no "Planifier"; no WhatsApp number: only "Fermer".
  - the `#answer` popup and the PENDING markup are absent in the ACCEPTED page (they sit in the PENDING block already — assert it).
  - with and without a `partnerCentralUrl` as the other `*TemplateTest`s do.
- [ ] Port the prototype's markup, not a summary: the `.proposal-next` open-visit line (`.proposal-next__visit`, calendar icon, the two wordings, then the link) and the `#accepted` modal (same structure as `#answer`: backdrop, `modal__panel`, header with `modal__close`, `answer-sheet` body, `visit-request__fee` line, the CTA, a secondary `Fermer` `data-modal-close href="#main"`). Place `#accepted` with the other popups, rendered only `th:if="${page.confirmation}"`.
- [ ] Remove the old flash only through `page.flash` (already null with the popup). Do not touch the visit flash.
- [ ] Update the template's header comment (the ACCEPTED bullet and the "popups open with :target" sentence).
- [ ] Run `mvn -Pfast test -Dtest='MatchTemplateTest'`.

## Task 4 — CSS and JS (`ndopify-web`)

- [ ] **Test first** in `BundledAssetsTest`: the bundled stylesheet contains each declaration of the prototype's `#653` block verbatim: `.proposal-next__visit { display: flex; flex: 1 1 100%; align-items: flex-start; gap: var(--space-md); margin: 0; }`, `.proposal-next__visit .icon { flex: none; margin-top: 0.2em; color: var(--color-text-info); }`, `.answer-sheet .visit-request__fee { margin: 0; }`, `.answer-sheet__btn { display: inline-flex; align-items: center; justify-content: center; gap: var(--space-sm); }` — and `.answer-sheet__btn` still comes after `.answer-sheet__btn { width: 100% }` in source order (a later rule must not drop `width`).
- [ ] Copy that block into `src/main/assets/css/proposal.css` (append; never reorder). Leave the prototype-only `[hidden]` guards (`[data-fee]`, `[data-accepted-cta]`) out: the server renders only what shows.
- [ ] `proposal.js`: add `accepted` to `FIRST` (the popup's first control: its primary CTA) so focus lands in it; nothing else. Keep "scripts only enhance".
- [ ] With JavaScript, verify by hand in the running app (or a note in the PR if no server is available): `/match/{id}?answer=accepted#accepted` opens `#accepted`; its "Planifier une visite" closes it and opens `#visit` (one popup at a time); closing removes the hash. If `listing.js` leaves both open, fix it in `listing.js`'s `open` (close the other `.modal.is-open` first) with a test where one exists, and say so in the PR.
- [ ] Run `mvn -Pfast test -Dtest='BundledAssetsTest'`.

## Task 5 — Documentation and verification

- [ ] `modules/ndopify-web/CLAUDE.md` (*Cross-cutting rules*, match paragraph): the answer redirect becomes `?answer=accepted#accepted` (accept) / `?answer=rejected`; add the confirmation popup (shown only right after accepting, replacing the flash; CTA "Planifier une visite" when the visit form exists, else the agent's WhatsApp) and that an open visit shows its slot and "Voir ma visite" in the top block with no booking button anywhere. Replace text rather than append; stay under its 16,000 B budget (`python3 .github/tools/check_agents.py`).
- [ ] `cd modules/ndopify-web && mvn verify` (ktlint, tests, coverage gate).
- [ ] No DTO, server or shared-module release; `Shared code: none`.

## Out of scope

Server or DTO changes, a success metric, the visit page, REJECTED / EXPIRED / UNAVAILABLE copy, the public listing page, any "just accepted" server flag.
