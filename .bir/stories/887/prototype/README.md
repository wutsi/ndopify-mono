# Story 887 — prototype: move cancelling a visit to the danger zone on the visit page

Baseline: copied from `docs/prototype/partner-central/v2/` — `visit.html`, `index.html` (working navigation),
`assets/css/` (partner-central, rejoindre, home, listing, offers, visit), `assets/js/` (partner-central, visit) and the
images the Visit page and home use. The repository baseline and `docs/references/design/patterns.md` stay as they are:
this record is the story's reference for the changed Visit page. The API, DTOs, error codes and the demo stay
unchanged (AC8).

Review index with every state, its URL and its AC: `index.html`.

## Delta — Partner Central

- `visit.html`:
  - **CONFIRMED panel:** the `.visit-close` cancel block (trigger « Annuler la visite… » and its
    `confirmed-cancel-form`) leaves. The panel ends at « Vous n'avez rien à faire d'ici là. » and has no cancel link or
    form (AC1).
  - **WINDOW panel:** « Je ne peux pas assurer cette visite » and `window-cancel-form` leave. The
    `.visit-problem` problem chooser keeps only the no-show declaration and is hidden until a no-show can be declared
    (AC2, AC6); it is also hidden while « Déclarer l'absence » is open.
  - **Danger zone:** one new last section, `.section.mandate-close`, the page's last element after the state panels
    and the prototype-only « Autres visites (prototype) » selector (production has no selector and ends on the
    danger zone). It is rendered only for CONFIRMED and WINDOW (a CONFIRMED Visit in its check-in window) — never
    for REQUESTED, CHECKED_IN, COMPLETED, CANCELLED, EXPIRED or NO_SHOW (AC4):
    - heading `h2.mandate-panel__title#cancel-title` « Annuler la visite » (tabindex −1, anchor target);
    - one sentence: « La visite sera annulée ; le client est prévenu par e-mail. » (the baseline WINDOW choice's
      sentence, reused);
    - a `btn btn--danger` **link** « Annuler la visite » linking to
      `visit.html?id=<id>&close=cancel&back=…#cancel-title` (`aria-expanded`, `aria-controls="visit-cancel-form"`);
    - the confirmation `form#visit-cancel-form.mandate-close__form.alert.alert--warning`, `aria-labelledby="cancel-title"`,
      with **no** `.alert__title` (the kept heading names the action), the same consequence sentence, the optional
      reason (`Raison (facultatif, envoyée au client)`, 500 characters, name `reason`), a `btn--outline` **Retour**
      link to the Visit page keeping `back`, and the `btn--danger` « Annuler la visite » submit. Its POST is the
      existing `/visits/{id}/cancel` with `?back=` (AC3, AC5).
- `assets/js/visit.js`: the danger zone is shown only for the CONFIRMED and WINDOW panels; its link opens the
  confirmation in place (no navigation, focus on the reason, lead and link hidden) and Retour restores the link,
  the lead and focus; the form, link and Retour carry the Visit id and the validated `back` origin; the prototype
  also simulates the server's no-JS `?close=` routes (`cancel`, `refuse`, `no-show`, `problem`) when the current panel
  and threshold offer them; the problem chooser is shown only from the no-show threshold and hidden while the
  no-show form is open. The danger form submits through the existing cancel simulation (CANCELLED, outcome flash
  « Visite annulée : le client est prévenu par e-mail. »).
- `assets/css/visit.css`, `partner-central.css`, `home.css`, `listing.css`, `rejoindre.css`, `offers.css`: baseline
  copies, unchanged. The danger zone reuses the shipped `.section.mandate-close`, `.mandate-panel__title`,
  `.mandate-panel__actions`, `.mandate-close__buttons`, `.mandate-close__form`, `form.alert--warning`, `.form__actions`,
  `.field`, `.input--textarea`, `.btn--danger` and `.btn--outline`. No new component, variant, token or CSS value.
- `partner-central/index.html`: baseline copy for working navigation and the `back` origin (comments removed from the
  copied HTML pages, as in story 886).
- `visit-cancel.html`: one static no-JavaScript render of 7004 with `?close=cancel` (scripts removed) for AC3.
- `README.md`, `index.html`: this note and the review index.

## Journey and states (UX-1, UX-2)

- **Audience and flow.** The signed-in Agent (a field agent on a phone, often on costly mobile data) opens a Visit
  page from the Espace agent home or a Mandate, reads when/where/who, then acts: confirm a request, start a Visit in
  its window, end it, or end it before it happens. The module journey map
  (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`) records the agent audiences and flows
  A–C and the core fear of being bypassed; it does not map the Visit screens. Their flow is the one the baseline
  prototype READMEs record (visit management). This story moves one action and invents no flow; if the map should
  cover the Visit screens, that is its owner's edit. The audience served here is Partner Central's signed-in Agent
  on the Visit page.
- **Emotional risk points.**
  1. *Accidental cancellation:* ending a Visit before it happens is destructive, so it leaves the action panel and
     becomes the page's last section, behind two steps.
  2. *Unclear consequence:* the heading names the action, the sentence says the Visit will be cancelled and the
     Customer e-mailed, before the link and again in the confirmation.
  3. *Stress at the property (WINDOW):* the panel keeps only starting the Visit and the no-show; the cancel path
     sits at the bottom, away from the action the Agent normally takes. Before the no-show threshold there is no
     problem chooser, only the line announcing when the no-show opens — no empty chooser or dead end.
  4. *Losing the way back:* the `back` origin (Espace agent home or Mandate) survives on the danger-zone link, the
     cancel form action and Retour (AC5).
  5. *No empty or disabled action:* the danger zone is absent when cancelling is impossible (AC4).
- **States covered.**
  - CONFIRMED before the check-in window: 7004 (desktop and mobile), default and JS in-place confirmation.
  - WINDOW before the no-show threshold: 7006 — no chooser, danger zone present.
  - WINDOW after the no-show threshold: 7007 — chooser with only the no-show choice, its options and
    « Déclarer l'absence » form, and the danger zone.
  - Video WINDOW after the threshold: 7021 — the choice reads « Le client ne répond pas ».
  - Confirmation open without JavaScript: `?close=cancel` for 7004 and 7007, plus the static `visit-cancel.html`.
  - No danger zone and no cancel action: 7001 (REQUESTED, « Refuser la demande » kept in its panel), 7008
    (CHECKED_IN), 7010 (COMPLETED), 7013 (CANCELLED), 7015 (EXPIRED), 7017 (NO_SHOW).
  - Origin preserved from the Espace agent home and from a Mandate, for the danger-zone link and the confirmation.
  - Locked page (`visit.html?id=9999`), unchanged; Espace agent home copy for navigation.
  - Empty, loading, error, partial and denied: no list is added and no new read exists; the page is
    server-rendered and its existing states are unchanged. The locked view is the denied state; the existing
    `visitOutcome` flashes cover the server's error and stale outcomes. Interrupted-and-returning is the
    `?close=cancel` + `back` return, which restores the link or re-renders the outcome flash as today.
- **Walk-through (UX-5).** The confused first-timer finds « Annuler la visite » at the end of the page with the
  consequence stated before acting. The keyboard and screen-reader user reaches the link in reading order, gets
  `aria-expanded` / `aria-controls`, focus moves to the reason when the confirmation opens, Retour returns focus to
  the link, and the section and form share the kept heading through `aria-labelledby`. The distracted mobile user
  gets 46 px full-width targets, no hover-only control and no horizontal scroll at 390, 768 and 1440 px. Nothing in
  the map's baseline disagrees with this prototype.

## Critique (UX-4) — 390, 768 and 1440 px

- **Renders.** Real Playwright Chromium renders at 390, 768 and 1440 px, JavaScript on for every shown state and
  JavaScript off for the static `visit-cancel.html` and the locked view (screenshots and scripts in
  `/tmp/designer-887/`, outside the tree). 101 automated checks passed: no page error or console error, no horizontal
  overflow at any width, the danger zone visible only for the CONFIRMED and WINDOW fixtures (7003–7007, 7020, 7021)
  and absent for every other fixture and the locked view, no cancel link or form inside the CONFIRMED or WINDOW
  panel, the old « Je ne peux pas assurer cette visite » and « Annuler la visite… » wording gone, one danger heading
  with no `.alert__title`, the static render showing the form open with its link and lead hidden and no script, and
  the JS interaction (open in place, focus on the reason, Retour restoring the link and its focus, submit changing
  the Visit to CANCELLED with its flash) at all three widths, with `back` preserved for both origins.
- **Detector.** `impeccable detect` on `visit.html`, `visit-cancel.html`, `index.html`, the stylesheet and the rendered
  states at 390, 768 and 1440 px reports only standing baseline findings: white on primary 4.1:1 (the documented
  primary button — Confirmer, Démarrer, Ouvrir WhatsApp), Montserrat (the brand font), the `listing-facts` cramped
  padding and the baseline radius/font-size advisories. They are unchanged from the baseline and stand under DS-5.
  The new elements pass on their own: the danger-zone link is 10.01:1 (white on `#8b0000`), the confirmation text
  8.15:1 on the warning surface, Retour 20.5:1, all targets 44 px or taller with a visible 2 px focus outline; no
  detector finding names the danger zone or the confirmation. The review index's em-dashes are English record prose,
  not product UI.
- **Findings fixed.** No new design finding needed a change: the first renders matched the existing danger-zone
  pattern and the states above. No finding is left unfixed.

## Assumptions

- The prototype's script simulates the server's no-JS `?close=cancel|refuse|no-show|problem` routes; an unavailable
  value is ignored, as production's `closeFor` does. `visit-cancel.html` is the one static server-rendered snapshot
  (7004 with `?close=cancel`) for review without JavaScript.
- The danger-zone lead and the confirmation consequence reuse the baseline WINDOW choice's sentence « La visite sera
  annulée ; le client est prévenu par e-mail. »: no new copy is invented. The optional reason label is the baseline's.
- Retour is an `<a>` link (as the production template's way back), keeping the `back` origin without JavaScript; the
  script cancels the navigation and restores the link in place.
- `docs/references/design/patterns.md` (the danger-zone exception, AC7) and the standing
  `docs/prototype/partner-central/v2/` updates are folded back by the shipping PR; this record changes only files
  under `.bir/stories/887/prototype/`.
- The baseline v2 copy carried here still shows the visit fee line; story 886's fee removal is its own story's delta
  and is not folded into this record.
- No new design-system component or variant is proposed (DS-2), so there is no design-system question. No user
  question blocks approval.
