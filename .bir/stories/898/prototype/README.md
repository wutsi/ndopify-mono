# Story 898 — prototype: remove the "Confirmer" button from the requested visit on a mandate page

Baseline: copied from `docs/prototype/partner-central/v2/` — `mandate.html` (the mandate page, with this story's
delta), `index.html` (Espace agent home, unchanged comparison for AC6), `visit.html` (Visit page, unchanged comparison
for AC4 and AC5), `mandate/visit.html` (*Planifier une visite*, unchanged comparison for AC3), and `assets/` (the
stylesheets, scripts and images they load). The repository baseline stays as it is: this record is the story's
reference for the removal. Review index with every state and its URL: `index.html`. The design note is this file.

## Delta — Partner Central

- `partner-central/mandate.html`: in both *Suivi des correspondances* visit fragments — the Search mandate's match card
  (`data-match-visit`) and the Listing mandate's Proposal card (`data-proposal-visit`) — removed the requested Visit's
  `data-visit-schedule` button and the inline `data-visit-schedule-form` form it opened (hidden `from=mandate`, hidden
  `type`, day and time fields, *Retour* and *Confirmer*). The card keeps its calendar icon, the linked date/title
  (`data-visit-title` opening the Visit page with its origin back link), the state badge, the medium line, the
  countdown *Il reste … pour confirmer*, and the co-brokerage agent footer. The empty *Aucune visite* / *Planifier une
  visite* fragments (`data-match-schedule`, `data-proposal-schedule`) and the read-only ended-mandate history are
  untouched (AC3).
- `partner-central/assets/js/partner-central.js`: `fillVisit` no longer creates or reveals a CTA nor the inline form;
  the requested-visit form setup (day/time/type prefill, open/back/submit handlers, `?visit=<id>` open-on-load) is
  removed. A requested Visit keeps its title link, state badge, medium and countdown (the countdown is still omitted on
  read-only history). `visit=<id>` in the mandate page URL opens nothing; the existing plan-visit flash path
  (`visit=<matchId>` from `mandate/visit.html`) is unchanged.
- `partner-central/assets/css/visit.css`: removed the now-dead `.match-fragment__form` rule and its #857 comment;
  trimmed the stale clause from the `.visit-detail--match a.match-fragment__title` comment (the wrapping rule itself
  stays). No other CSS change, no new token, component or variant.
- `partner-central/mandate/visit.html`, `partner-central/index.html`, `partner-central/visit.html`: baseline copies
  for comparison on AC3, AC4, AC5 and AC6. `visit.js` is untouched, so the Espace agent home's requested cards keep
  #860's button and inline form.
- Every copied HTML page has its source comments removed; the baseline CSS and JS assets keep their existing comments
  except the changed blocks, as in story 893.
- `README.md`, `index.html`: this note and the review index.

## Journey and states (UX-1, UX-2)

- **Audience and flow.** The signed-in Agent on a Search or Listing mandate page in Partner Central, in *Suivi des
  correspondances*. The module journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`,
  revision 2026-10-11) fixes the audience — field agents on Android phones, short French sentences in the vouvoiement,
  core fear of being bypassed — but maps onboarding only; the visit flow is the one the baseline prototype records
  (#630, #756, #857, #860). The flow this story restores: mandate page → *Suivi des correspondances* → a requested
  Visit card shows its date and hour, *À confirmer* badge, medium and countdown → the date and hour link opens the
  Visit page (`visit.html?id=…&back=…`) → *Confirmer la visite* still confirms it there → the Agent lands on the
  Visit's mandate page with the existing top flash *Visite confirmée : le client a reçu date, adresse et code par
  e-mail.*, where the card reads *Confirmée*. The Espace agent home keeps its #860 card controls.
- **Emotional risk points.**
  1. *One decision in one place:* a requested Visit used to offer an inline confirmation on the mandate card that
     duplicated the Visit page and diverged from it (#857). The card now only shows the Visit and links to its page,
     where the client's slot, note and type live; the agent confirms where they can see what they confirm.
  2. *A false affordance:* a hand-edited or bookmarked `?visit=<id>` on the mandate page used to open the inline form;
     it now opens nothing and shows no flash, leaving the card unchanged.
  3. *Losing the deadline:* the requested slot, the *À confirmer* badge and the countdown *Il reste … pour confirmer*
     stay on the card, so the agent still sees what expires and when.
  4. *Losing the way in:* the date and hour remain the card's one link, with its visually hidden suffix naming the
     card and the medium (*visite sur place* / *visite vidéo*), so the Visit page is still one tap away.
  5. *Losing the agent's place after confirming:* a confirmation from the Visit page lands on the Visit's mandate
     page with the top success flash, focused (`role="status"`), and no in-card outcome duplicates it.
  6. *Breaking the rest of the page:* the *Aucune visite* / *Planifier une visite* scheduling state, the read-only
     ended-mandate history, the co-brokerage agent footer and the Espace agent home's requested cards are unchanged.
- **States covered.**
  - Requested Visit card on a Search mandate (AC1): `mandate.html?id=204` — match 9001 Sandrine Eboa (*À confirmer*,
    *Sur place*, countdown, date 29 déc. 2026 à 10h30 linking to visit 7001), match 9006 (video, *Visite vidéo*,
    linking to visit 7019), match 9009 (co-brokerage requested Visit and Clarisse Mbarga's agent footer); no button and
    no form. Confirmed visit 9004 is unchanged.
  - Requested Visit card on a Listing mandate (AC2): `mandate.html?id=203&listing=published` — proposal 2041
    Sandrine Eboa (*À confirmer*, *Sur place*, countdown, date 26 déc. 2026 à 10h00 linking to visit 7301 with its
    `back` origin); no button and no form. Confirmed Visit 7302 (proposal 2071) and the hosted Visits (2033, 2044)
    are unchanged.
  - Hand-edited `visit=<id>` ignored (AC1, AC2): `mandate.html?id=204&visit=7001`,
    `mandate.html?id=204&visit=7019`, `mandate.html?id=203&listing=published&visit=7301` — no form opens, no flash.
  - *Aucune visite* / *Planifier une visite* unchanged (AC3): `mandate.html?id=204#match-9011` (search; match 9011
    and 9008 still link to `mandate/visit.html?id=204&match=…`) and
    `mandate.html?id=203&listing=published#proposal-2061` (listing; own Buyer's accepted proposal 2061 still shows
    *Aucune visite* and *Planifier une visite*). `mandate/visit.html?id=204&match=9011` still renders the schedule
    page.
  - Read-only ended-listing history unchanged: `mandate.html?id=319` (proposal 19 keeps the requested Visit link,
    *À confirmer* badge and *Sur place* medium with no countdown, no button and no form) and `mandate.html?id=314`.
  - Visit page confirms a requested Visit (AC4, AC5): `visit.html?id=7001` REQUESTED panel keeps *Confirmer la visite*
    (date field, 25 times, type, *Confirmer*); `visit.html?id=7019` is the video requested Visit. Confirming lands on
    `mandate.html?id=204` with the success flash above the contact card and match 9001 (or 9006) reading *Confirmée*
    with no in-card outcome; `mandate.html?id=204&visitConfirmed=7001` and `&visitConfirmed=7019` are the cold review
    URLs.
  - Espace agent home unchanged (AC6): `index.html` keeps 7001 (*Confirmer la visite*), 7019 (*Confirmer la visite*,
    video) and 7002 (*Déplacer la visite*) with their inline forms; `index.html?visit=7001` and `?visit=7002` open
    them; confirming stays on the home with its outcome.
  - Error, partial and denied: no read changes; the baseline's `?visits=unavailable`, `?proposals=none`,
    `?offers=unavailable`, failed reads, locked mandate (`mandate.html?id=999`), visit locked view and home outcome
    failures are unchanged. Loading: none new — the pages are server-rendered; the prototype's cards are its existing
    script-rendered baseline. Interrupted-and-returning: a hand-edited `visit=<id>` is ignored; a Visit opened from a
    mandate card carries its mandate origin back link.
  - Widths: 390 px (the design), 768 px and 1440 px.
- **Walk-through (UX-5).** The confused first-timer sees one date-and-hour link on the requested card, tagged *À
  confirmer*, and no competing button. The keyboard and screen-reader user finds the title link as the fragment's
  only control (44 px tall), whose accessible name carries the date, the card and the medium; there is no duplicate
  or hidden control after the removal. The distracted mobile user gets the same compact card at 390 px with no
  horizontal scroll, the countdown and date still readable, and the Visit page's full-width *Confirmer* still one tap
  away. The Espace agent home's requested cards disagree by design (AC6): they keep #860's one button and inline
  form. Nothing in the map's baseline disagrees with this prototype.

## Critique (UX-4) — 390, 768 and 1440 px

- **Renders.** Real Playwright Chromium renders at 390, 768 and 1440 px, JavaScript on, for the 17 review URLs; 180
  automated checks passed (no page error, no horizontal overflow — `scrollWidth == clientWidth` — on every URL and
  width; every page has an `<h1>`; every requested Visit card on 204 and 203 shows its badge, medium, countdown and
  linked title with zero `data-visit-schedule` or `data-visit-schedule-form` elements; the `?visit=` URLs open no
  form and show no flash; AC3's *Planifier une visite* links resolve; read-only 319 omits the countdown; the Visit
  page's confirmation lands on 204 with a focused success flash and no visible alert in the card; the home's
  requested cards still open their forms and confirm in place). Screenshots and the log are in `/tmp/designer-898/`,
  outside the tree.
- **Measurements.** 390 px: card 351 px, visit fragment 325×100 px, title link 147×44 px, badge 103×28 px. 768 px:
  visit fragment 665×100 px. 1440 px: visit fragment 678×100 px. The title fits on one line beside the badge at every
  width, and the countdown line wraps normally on a phone. There is no horizontal scroll at any width.
- **Detector.** `impeccable detect` on the review index, `mandate.html`, `index.html`, `visit.html` and
  `mandate/visit.html` reports only standing baseline findings: Montserrat (the brand font), white on primary 4.1:1
  (the documented `button-primary` token), the button's 1.25 line-height (the design system's `typography.button`),
  cramped padding on `.listing-facts`, `.status-tag` and `.activity-stats` (the shipped baseline rules), the
  baseline visit form's background colour (a baseline colour token outside the DESIGN.md sample list, on the
  unchanged Visit page), and the advisory em-dash count in the review index's English record prose. They stand: a
  design-system token is not changed by a story prototype (DS-1, DS-5), and none names the changed Visit fragment.
- **Findings fixed.** None: the removal leaves the shipped `.match-fragment` layout (now the same no-CTA grid as a
  confirmed Visit fragment) and introduces no new visual finding; none is left unjustified.

## Assumptions

- No new design-system component or variant is proposed (DS-2), so there is no design-system question. The
  `.match-fragment` layout, `.status-tag`, `.btn--secondary.btn--compact` (on the *Planifier une visite* fragment) and
  the existing tokens are reused; only the dead `.match-fragment__form` rule is removed from `visit.css`.
- Production's port removes the `visit-schedule` button/form include and the `openVisit` / `?visit=` handling from
  `templates/fragments/visit-detail.html`, plus the mandate page's in-card outcome; the mandate's top flash and the
  Visit page's confirmation stay as #756 left them. The Espace agent home's `visit-card.html` and `visit-card`
  script are untouched (AC6).
- The review URLs use the existing synthetic fixtures (PRIV-19) unchanged: Search mandate 204's requested Visits are
  match 9001 (visit 7001) and match 9006 (visit 7019), and the Listing mandate 203's requested Visit is proposal
  2041 (visit 7301), not proposal 9002 — 9002 is a Search match id in the fixtures; the brief's `9002` is therefore
  read as the Search match, and the Listing review URL uses the real fixture 2041 / visit 7301.
- `partner-central/mandate/visit.html` is copied only as the unchanged link target of *Planifier une visite* (AC3);
  the other linked pages are outside this removal's review.
- No user question blocks approval.
