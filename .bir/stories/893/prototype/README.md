# Story 893 — prototype: one CTA at a time on the Espace agent home's requested visit card

Baseline: copied from `docs/prototype/partner-central/v2/` — `index.html` (Espace agent home), `mandate.html`
(mandate page, for the unchanged match card), `visit.html` (visit page), and `assets/` (the stylesheets, scripts and
images they load). The repository baseline stays as it is: this record is the story's reference for the changed home
card. Review index with every state and its URL: `index.html`. The design note is this file.

## Delta — Partner Central

- `partner-central/index.html` (Espace agent home):
  - the static server-rendered fallback of the two requested cards (7002 Carine Ndongo, 7001 Sandrine Eboa) and the
    card template (`data-visit-card-template`): the form's submit reads « Confirmer la visite » (with the visually
    hidden « — Customer » suffix), no longer « Confirmer » (AC1, AC3).
  - the static fallback of the two requested cards is refreshed to the 24 December 2026 fixture so the no-JavaScript
    page and the static open renders agree with the script's render: the visible requested dates, the date field
    bounded to the seven bookable days (25–31 December 2026) with 7001's requested day chosen (29 December) and
    7002's first bookable day (25 December), and the 25 half-hour time options (08h00–20h00) with 10h30 selected for
    7001 and 08h00 for 7002.
  - the asset query strings are bumped (`home.css?v=9`, `visit.js?v=7`) so a `file://` review reloads them.
- `partner-central/assets/js/visit.js`: on the Espace agent home's requested card only, opening the form — by the
  card's button, or on load by `?visit=<id>` (the script's mirror of the server-rendered open state) — hides the
  card's button (`hidden`, no `aria-disabled` / `role="link"` any more) instead of showing it disabled; the form's
  only submit reads « Confirmer la visite » whatever the closed button's label (*Confirmer la visite* or *Déplacer la
  visite*); *Retour* resets and closes the form, shows the button again with its label and link, and returns focus to
  it (AC1, AC2, AC3, AC4). The mandate page's match card (`partner-central.js`'s `fillVisit`) is untouched: its
  button stays visible and disabled while the form is open and its submit still reads « Confirmer » (AC5).
- `partner-central/assets/css/home.css`: one rule added —
  `.visit-card__actions:has(> [hidden]) { display: none; }`. With the button hidden, its `.visit-card__actions`
  wrapper would otherwise keep its grid row: 16 px between the card body and the open form on a phone against 8 px
  from 640 px. The rule collapses the empty row, so the gap is 8 px at every width. No other CSS change, no new
  token, no new component or variant.
- `partner-central/home-visit-7001-open.html`, `partner-central/home-visit-7002-open.html`: static no-JavaScript
  renders (script tags removed) of the home with 7001 and 7002 rendered open server-side — the card's button hidden,
  the form open with its submit « Confirmer la visite », the 25 time options rendered, *Retour* a link back to the
  closed card (`index.html#visit-<id>-title`). Snapshots of 24 December 2026 (AC4).
- `partner-central/mandate.html`, `partner-central/visit.html`, the rest of `partner-central/assets/`: baseline
  copies for comparison (AC5). Every copied HTML page has its source comments removed; the baseline CSS and JS
  assets keep their existing comments except the changed blocks, as in stories 886 and 887.
- `README.md`, `index.html`: this note and the review index.

## Journey and states (UX-1, UX-2)

- **Audience and flow.** The signed-in Agent on the Espace agent home (`/`), in *Visites* > *À confirmer*. The
  module journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`, revision
  2026-10-11) fixes the audience — field agents on Android phones, short French sentences in the vouvoiement, core
  fear of being bypassed — but does not map the visit cards; the flow is the one the baseline prototype records
  (#857, #860). The flow: Espace agent home → *Visites* → a requested visit card → its one button (*Confirmer la
  visite*, or *Déplacer la visite* when the requested slot can no longer be booked) → the form opens in place, the
  button hidden → « Confirmer la visite » (or « Retour ») → back on the home at *Visites* with the success outcome,
  or the card with its button again.
- **Emotional risk points.**
  1. *Two CTAs for one action:* while the form was open, the card's disabled « Confirmer la visite » (or « Déplacer
     la visite ») sat beside the form's « Confirmer » — the QA bug of #860. The agent now sees one CTA at a time.
  2. *A submit that doesn't name the action:* « Confirmer » said nothing of what was confirmed; the form's only
     submit now reads « Confirmer la visite » like the closed card's button.
  3. *Losing the card's state:* on a *Déplacer la visite* card the open form's submit still names the action done
     (« Confirmer la visite ») and *Retour* brings the card's own label (*Déplacer la visite*) back.
  4. *Losing a way out:* *Retour* stays beside the submit, closes the form without confirming or keeping the changed
     answers, and returns the card's button and focus; without JavaScript it is a link back to the card.
  5. *Losing the agent's place:* confirming stays on the Espace agent home at *Visites* with the outcome naming the
     Customer, the date and the time; a failed confirmation leaves the card answerable.
- **States covered.**
  - Closed requested cards: 7001 Sandrine Eboa (*Confirmer la visite*, requested slot still bookable), 7002 Carine
    Ndongo (*Déplacer la visite*, requested slot gone), 7019 Sandrine Eboa (video visit, type `VIDEO`).
  - Open form on a valid-slot card: `index.html?visit=7001` — the button is hidden; the form shows the requested day
    (29 Dec 2026) and 10h30, *Retour* and the only submit « Confirmer la visite ».
  - Open form on a gone-slot card: `index.html?visit=7002` — the button is hidden; the form shows the first bookable
    day (25 Dec 2026) and the first hour (08h00, the requested 18h10 is not offered), submit « Confirmer la visite ».
  - Open form on the video visit: `index.html?visit=7019` — the hidden type is `VIDEO`, the requested day and 18h00
    are chosen, submit « Confirmer la visite ».
  - No JavaScript: `home-visit-7001-open.html` and `home-visit-7002-open.html` (no script at all) render the same
    open state server-side; the `?visit=<id>` URLs mirror it through the prototype's script, as in the baseline.
  - *Retour*: closes the form, resets the day and the time, restores the card's button (*Confirmer la visite* or
    *Déplacer la visite*) with its link and focus.
  - Success: the visit is confirmed at the chosen or requested slot with the requested type; the success outcome
    names the Customer, the date and the time; the card leaves *À confirmer* for the upcoming group as *Confirmée*
    with no button; the page stays on the home at *Visites*.
  - Failures: `?visits=outcome-slot`, `outcome-changed`, `outcome-whatsapp`, `outcome-unavailable` — the alert shows
    and the requested card stays answerable (button visible, form closed).
  - Mandate match card and visit page unchanged (AC5): `mandate.html?id=204&visit=7001` — visible disabled button,
    submit « Confirmer »; `visit.html?id=7001` keeps its own controls.
  - Empty, loading, partial and denied: no list is added and no read changes; the pages stay server-rendered and the
    baseline's `?visits=empty`, `?visits=partial` and outcome states are unchanged. Interrupted-and-returning is the
    no-JavaScript `?visit=<id>` route, re-rendered open, and *Retour* back to the closed card.
- **Walk-through (UX-5).** The confused first-timer sees one button on the requested card, then one submit that
  repeats the same words (« Confirmer la visite ») and a *Retour* beside it. The keyboard and screen-reader user
  focuses the card's button, opens the form (focus moves to the date field), reaches the date, the time, *Retour*
  and the submit in reading order; *Retour* returns focus to the button and confirming moves focus to the outcome
  alert (`role="status"`, `tabindex="-1"`). The distracted mobile user gets full-width 46 px targets at 390 px, no
  hover-only control, no horizontal scroll at 390, 768 or 1440 px, and the requested date and time stay visible
  above the form while choosing. The mandate card's #857 controls disagree by design (AC5). Nothing in the map's
  baseline disagrees with this prototype.

## Critique (UX-4) — 390, 768 and 1440 px

- **Renders.** Real Playwright Chromium renders at 390, 768 and 1440 px, JavaScript on for every interactive state
  and no script for `home-visit-7001-open.html` and `home-visit-7002-open.html` (screenshots and checks in
  `/tmp/designer-893/`, outside the tree). 56 automated checks passed: no page or console error, no horizontal
  overflow at any width (`scrollWidth == clientWidth`); the closed cards keep their one button and their labels; on
  `?visit=7001`, `?visit=7002` and `?visit=7019` the card's button is `hidden` (`display: none`) and the other cards
  stay closed; the form's only submit reads « Confirmer la visite »; 7001 is prefilled with the requested day and
  10h30, 7002 with the first bookable day and 08h00, 7019 with `VIDEO` and the requested day and 18h00; clicking the
  closed card opens the form with the date field focused; *Retour* after changing the day and the time closes the
  form, resets both fields, restores the button (*Confirmer la visite* or *Déplacer la visite*), its link and its
  focus; submitting confirms the visit in place with the success alert naming Sandrine Eboa, the date and the time,
  and the *Confirmée* card with no button; the four failure outcomes render their alert and leave the requested
  cards answerable; the static no-JavaScript renders have no script, one open card with the button hidden, the
  submit « Confirmer la visite », 25 time options and *Retour* pointing at the closed card;
  `mandate.html?id=204&visit=7001` keeps its visible, disabled button (`aria-disabled="true"`, `role="link"`) and its
  « Confirmer » submit; `visit.html?id=7001` has no visit-card form.
- **Measurements.** 390 px: card 351 px, body 325 px; date 325×48, time 325×46 stacked; submit 325×46 full width
  on one line (the longer « Confirmer la visite » does not clip or wrap), *Retour* 325×46; body-to-form gap 8 px.
  768 px: form 665 px, date 435×48 beside time 218×48, *Retour* 106×46 on the left and the submit 200×46 on the
  right, gap 8 px. 1440 px: form 678 px, date 444×48, time 222×48, *Retour* 106×46 and the submit 200×46, gap
  8 px. Every target is at least 44 px tall with the existing 2 px focus outline.
- **Detector.** `impeccable detect` on `index.html`, `home-visit-7001-open.html`, `home-visit-7002-open.html`,
  `mandate.html` and the review index reports only standing baseline findings: white on primary 4.1:1 (the
  documented `button-primary` token of `DESIGN.md`, carried by the submit before and after the change), the button's
  1.25 line-height (the design system's `typography.button`), `activity-stats` cramped padding, the mandate page's
  `status-tag` and `listing-facts` padding, and Montserrat (the brand font). They stand: a design-system token is
  not changed by a story prototype (DS-1, DS-5); nothing else names the changed card. The review index's em-dashes
  are English record prose, not product UI.
- **Findings fixed.** The first render showed the hidden button leaving an empty `.visit-card__actions` grid row on
  a phone (16 px between the card body and the open form against 8 px from 640 px): fixed by the single `home.css`
  rule listed above. No other finding; none is left unjustified.

## Assumptions

- The home card's button is hidden with `hidden` on the button element; its `.visit-card__actions` wrapper stays in
  the template and the new `home.css` rule collapses it when its button is hidden, so production needs no other
  wrapper change.
- The home form's submit always reads « Confirmer la visite », including on a *Déplacer la visite* card; the mandate
  match card keeps #857's controls (visible disabled button, submit « Confirmer ») — AC5.
- The static no-JavaScript pages and the refreshed static requested cards in `index.html` are snapshots of
  24 December 2026: the seven bookable days are 25–31 December 2026 (tomorrow + 7 days); the script computes the
  same dates relative to the page load.
- `?visit=<id>` in the prototype mirrors the server-rendered open state through `visit.js`, as in the baseline;
  `home-visit-7001-open.html` and `home-visit-7002-open.html` are the same state with no script at all.
- The baseline's static default keeps its timer wording (e.g. 7001 « Il reste 42 h pour confirmer ») in the static
  render; the script renders it relative to the page load (« Il reste 4 j pour confirmer »), as in the baseline.
- No new design-system component or variant is proposed (DS-2), so there is no design-system question. No user
  question blocks approval.
