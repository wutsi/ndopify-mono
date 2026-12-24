# Story 886 — prototype: hide the visit fee from the agent and public pages

Baseline: copied from `docs/prototype/partner-central/v2/` (`mandate.html`, `visit.html`, `index.html` and
`assets/`) and `docs/prototype/web/v2/` (`proposition.html`, `visite.html`, `index.html`, the five marketing pages
and `assets/`), then extended. The repository prototypes stay as they are: this record is the story's reference for
the fee-free pages. The API, DTOs, stored fees and the demo stay unchanged (AC8).

Review index with every state, its URL and its AC: `index.html`.

## Delta — the baseline minus the fee elements

Partner Central:

- `mandate.html`: the *Frais de visite* section leaves (title, review row, `Modifier` link and its aria-label); no
  visit-fee wording remains for any mandate type or status, whatever stored fee it carries. Every other section,
  action and copy is unchanged.
- `visit.html`: the fee line under the visit type leaves; every visit status states no fee.
- `404.html`: the existing not-found page (`templates/error/404.html`, *Page introuvable*, one action back to the
  agent space) recorded for AC3. No `mandate/visit-fee.html` page is copied and nothing links to it; a GET or POST
  to `/mandates/{id}/visit-fee` answers this page.
- `assets/js/partner-central.js`: `visitFeeOf`, `renderVisitFee`, its render call and the `mandate-visit-fee`
  initialiser/mapping leave. Stored fixture fees stay (204 is 5 000 FCFA; 301, 7004, 7010 and 7012 carry 5 000 FCFA
  so the review states are fee-bearing).
- `assets/js/visit.js`: the fee visibility line leaves.
- `assets/css/visit.css`: the `.visit-fee` rules leave; a stale fee comment leaves `home.css`.
- `mandate-204.html`, `mandate-301.html`, `mandate-314.html`: static no-JavaScript renders of the interactive
  mandate page (scripts removed), for the critique. The interactive `mandate.html` stays the baseline script-driven
  sample renderer.

Public site:

- `proposition.html`: both conditions notes keep `Les visites sont organisées par votre agent.`; the price-card
  hint reads `Serge vous confirme la date par e-mail.`; the `#accepted` popup loses its two fee paragraphs (title,
  listing, price, *Planifier une visite* / *Contacter … sur WhatsApp* and *Fermer* stay); the `#visit` form loses its
  fee paragraph (type, contact line, day, time, note, submit and privacy line stay).
- `visite.html`: the fee notice leaves the summary and the `5K FCFA pour les frais de visite` item leaves
  *À prévoir*; every visit status states no fee.
- `assets/js/proposition.js`: the `&fee=none` branch leaves; `assets/css/proposition.css`: the
  `.visit-request__fee` and `[data-fee]` rules leave.
- `index.html`, `louer.html`, `acheter.html`, `bailleur.html`, `vendre.html`, `agent.html`: baseline copies for
  working navigation, unchanged. Links to pages not copied keep their baseline names.

No new component, variant, token, CSS value, script or copy is introduced: this is a removal. Every copied HTML page
has its source comments removed; the baseline CSS/JS assets keep their existing comments except the removed fee
rules and blocks.

## Journey and states (UX-1, UX-2)

- **Audience and flow — Partner Central.** The signed-in Agent (a field agent on a phone, often on costly mobile
  data) opens a mandate page to follow a Mandate, reads its terms, co-brokerage and next actions, and opens a Visit
  page from it to confirm or follow a Visit. The module journey map
  (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`) covers the agent audience and its
  core fear (being bypassed, losing the commission) but not these mandate/visit screens; their flows are the
  baseline prototype READMEs' recorded flows (#835 mandate fee, visit management). This story only removes a
  surface and invents no flow. If the map must cover these screens, that is its owner's edit.
- **Audience and flow — public site.** The Customer (Buyer) opens a match link from an e-mail or WhatsApp, reads the
  conditions and price card, answers *Ça m'intéresse*, sees the confirmation popup, requests a Visit through the
  `#visit` form, then follows the Visit page. The web module keeps no journey map file; this flow is the one the
  baseline prototype READMEs record (#653, #759). The story removes fee wording only.
- **Emotional risk points.** (1) An unexpected fee after accepting a match reads as a hidden cost and breaks trust;
  the fee line leaves, while the agent-confirms-by-e-mail hint keeps the next step explicit. (2) A missing fee line
  must not leave a visible gap or a vague confirmation popup: the popup keeps its title, listing, price and
  actions. (3) The agent's mandate page must still read as complete after its fee section goes; terms and
  co-brokerage stay in place. (4) An old bookmark or e-mail to `/mandates/{id}/visit-fee` must land on the app's
  clear *Page introuvable* with a way back, not on a form or an error.
- **States.** Shown: Partner Central mandate active search (204), active listing with co-brokerage (301), closed
  listing with co-brokerage (314); Partner Central Visit open (CONFIRMED, 7004) and ended (COMPLETED, 7010); 404
  page for the removed direct URL; public match proposed (PENDING), accepted, `#visit` request form, `#accepted`
  confirmation popup on an approved and on an unsigned mandate; public Visit open (CONFIRMED, REQUESTED) and ended
  (COMPLETED). Existing denied/error states were spot-checked unchanged (`visit.html?id=9999` locked,
  `mandate.html?id=9999` locked, `proposition.html?state=expired|unavailable`,
  `visite.html?state=expired|no-show-agent`). Empty and loading do not apply: these server-rendered pages have no
  list introduced by the change and no in-page fetch; partial does not apply (the whole fee markup leaves).

## Critique (UX-4) — 390, 768 and 1440 px

- **Renders.** Real renders with Playwright Chromium at 390, 768 and 1440 px, JavaScript on and off (screenshots and
  scripts in `/tmp/designer-886`, outside the tree): 60 checks over the ten shown states, plus the index and the
  existing denied/error states. All report no visit-fee wording in the visible text, no horizontal overflow and no
  page error. The removed blocks leave no empty gap: `.section-list`, `.visit-header`, `.visit-summary` and the
  modal bodies reflow as the baseline does.
- **JavaScript off.** `proposition.html` (default PENDING, and `#visit` / `#accepted` via `:target`),
  `visite.html` (CONFIRMED), `partner-central/visit.html` (REQUESTED), `404.html` and the index render their static
  markup with no fee wording. The interactive `mandate.html` is the baseline script-driven sample renderer: with
  JavaScript off it shows only its shell. The static `mandate-204.html`, `mandate-301.html` and `mandate-314.html`
  renders cover those states for the no-JavaScript critique; the shipped template is server-rendered and the fee
  section is removed from the markup, not hidden by script.
- **Detector.** `impeccable detect` on the changed pages and stylesheets reports only standing baseline findings:
  white on primary 4.1:1 (the documented primary button), #808080 on white 3.9:1, Montserrat (the brand font),
  cramped padding on `listing-facts` and `status-tag`, tight leading on the home `activity-stats`, a skipped h2→h4
  heading on `proposition.html`, the primary button's coloured glow, and baseline font-size/radius/colour
  advisories. None comes from the fee removal; nothing is restyled, so they stand as baseline (DS-5).
- **Discovery.** `proposition.html` and `visite.html` default to the rental variant; `?state=` and `&type=video` are
  the baseline prototype switches. The fee-bearing baseline pages are otherwise unchanged: the same sections,
  actions, copy, scripts and styles, minus the fee elements above.

## Assumptions

- The stored fee is mock data in the prototype: 204 already carries 5 000 FCFA in the baseline; it is also set on
  301, 7004, 7010 and 7012 to make the review states fee-bearing. The API, DTOs, stored fees and demo are untouched
  (AC8).
- The static `mandate-*.html` renders are critique artefacts only; the interactive `mandate.html` remains the
  baseline sample renderer.
- No new design-system component or variant is proposed (DS-2), so there is no design-system question.
- No user question blocks the approval.
