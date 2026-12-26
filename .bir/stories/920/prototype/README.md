# Story #920 — prototype design note

`server, npc: an Offer's e-mail that fails is sent again, by the system or by the Agent`

## Baseline

This prototype is a copy of the standing Partner Central prototype `docs/prototype/partner-central/v2/` (main at
grooming time, before #918 and #919), extended with this story's delta only. `docs/prototype/` is untouched. The
baseline `index.html` and `README.md` are replaced by the review index and this note; the other baseline pages and
assets stay as copied.

Delta files:

- `offer/show.html` — baseline comments removed, three flash icons carry `data-offer-flash-icon`, asset query
  versions bumped.
- `offer/received.html` — baseline comments removed, outcome flash gains the warning and error icons
  (`data-received-flash-icon`), asset query versions bumped.
- `assets/js/partner-central.js` — `offer/show.html` and `offer/received.html` state switches and the resend action.
- `assets/css/offers.css` — one layout rule for a form inside the offer state panel's actions.
- `assets/css/home.css` — the production flash focus rule (`.alert[tabindex="-1"]:focus`).
- `index.html` — review index listing every state's URL.
- `README.md` — this note.

## Flow and states covered (UX-1, UX-2)

The module journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`) covers the
onboarding, sign-in and KYC flows only. This flow comes from story #920 and its settled product answers.

**Audience.** Partner Central field agents, mostly on a phone in French (vouvoiement). Two sides:

- **Agent A (the Buyer's agent)** on `offer/show.html`: the Offer waits for the Buyer (`AWAITING_BUYER`, panel
  *Envoyée à votre client*).
- **Agent B (the Listing's agent)** on `offer/received.html`: the Offer waits for the Owner (`WITH_OWNER`, panel
  *Chez votre propriétaire*; *Chez votre vendeur* on a sale), on an active listing mandate.

**Flow.** The Customer says they did not receive the Offer's e-mail. The right agent opens the Offer page, finds
*Renvoyer l'e-mail* in the waiting panel, activates it once (a POST form, no confirmation step), and the page comes
back with a flash saying the e-mail was sent again. The Offer keeps its number, link and deadline date. If a send was
just made (15-minute window per Customer and Offer), the page comes back with a warning to wait a few minutes. If the
Offer moved on meanwhile, or the server failed, the page comes back with the Offer-changed warning or the generic
error sentence; never a silent refusal.

**Emotional risk points (UX-2).**

- The Customer's missed e-mail: the agent needs a fast recovery that does not redo the Offer or change its terms,
  link or deadline.
- Fear of spamming the Customer: the throttle warning says one was just sent and what to do (wait).
- Double tap or stale page: a second tab may have advanced the Offer; the changed warning says to check before
  starting again.
- A failed send (5xx or network): a clear generic error, not a silent refusal; the Offer stays as it was.
- Authority and privacy: the action is the side's own Agent's only; never the other side, another agent, an Admin, an
  ended listing mandate, nor A's *Chez le propriétaire* panel (the Owner's e-mail belongs to B).
- Trust in the result: the success flash names what happened in one sentence; the panel still shows the same Offer
  and the same deadline.

**States named and covered.**

| # | State | URL | Shows |
|---|---|---|---|
| A1 | A's awaiting, before deadline | `offer/show.html?state=awaiting` | *Envoyée à votre client*, *Renvoyer l'e-mail* |
| A2 | A's resend success | `offer/show.html?state=awaiting&outcome=resent` | success flash, same panel, same deadline, action still present |
| A3 | A's throttle warning | `offer/show.html?state=awaiting&outcome=rate-limited` | warning flash, AC4 sentence verbatim |
| A4 | A's Offer-changed warning | `offer/show.html?state=awaiting&outcome=changed` | warning flash, Offer-changed sentence |
| A5 | A's generic error | `offer/show.html?state=awaiting&outcome=error` | error flash, generic sentence |
| A6 | A's awaiting past deadline (before the expiry job) | `offer/show.html?state=awaiting-overdue` | same panel, no action, deadline date in the past |
| A7 | A's Admin read | `offer/show.html?state=awaiting&as=admin` | waiting panel, no action |
| A8 | A's *Chez le propriétaire* panel | `offer/show.html?state=with-owner` | no action (Owner's e-mail is B's to resend) |
| A9 | Expired | `offer/show.html?id=8008&status=EXPIRED` | *Offre expirée*, no action |
| B1 | B's with-owner, before deadline | `offer/received.html?state=with-owner` | *Chez votre propriétaire*, *Renvoyer l'e-mail* |
| B2 | B's resend success | `offer/received.html?state=with-owner&flash=resent` | success flash, same panel, same deadline, action still present |
| B3 | B's throttle warning | `offer/received.html?state=with-owner&flash=rate-limited` | warning flash, AC4 sentence verbatim |
| B4 | B's Offer-changed warning | `offer/received.html?state=with-owner&flash=changed` | warning flash, Offer-changed sentence |
| B5 | B's generic error | `offer/received.html?state=with-owner&flash=error` | error flash, generic sentence |
| B6 | B's active sale with-owner | `offer/received.html?state=with-owner-sale` | *Chez votre vendeur*, same action |
| B7 | B's with-owner past deadline (before the expiry job) | `offer/received.html?state=with-owner-overdue` | same panel, no action |
| B8 | Ended listing mandate (read-only) | `offer/received.html?id=8051&state=with-owner` and `...?id=8052&state=with-owner-sale` | *Offre transmise*, *Échéance de réponse*, no action |
| B9 | B's Admin read | `offer/received.html?state=with-owner&as=admin` | panel, no action |
| B10 | Other reader / other mandate | `offer/received.html?id=8051&mandate=320` | denied view, no action |
| D | Expired / other states | `offer/received.html?state=expired`, `offer/show.html?id=8010&as=a` | expired / other agent locked view, no action |

Other states with no action (unchanged): show draft, buyer-signed, with listing's agent, accepted, refused, withdrawn,
closed; received to-send, approved, refused, closed-by-acceptance, closed, sans-suite. Every URL is listed in
`index.html`.

**Narrow viewport.** Every state is verified at 390, 768 and 1440 px. Below 640 px the action is one full-width
button in its panel row; from 640 px it is its natural width (at least `10rem`). No state scrolls sideways.

## Components and tokens reused

- `.offer-state` state panel: `.mandate-panel` on A's awaiting state; `.alert.alert--info` (the baseline and
  production rendering of that state) on B's with-owner state.
- `.mandate-panel__actions` for the action row, and a real `<form method="post">` with a `<button type="submit">`
  (server-rendered POST; no JavaScript needed in production).
- `.btn .btn--outline` for the secondary state action; the shipped `.btn` target size (`--target`, 44 px).
- Shared outcome flashes: `.alert.alert--success` (`role="status"`), `.alert.alert--warning` (`role="status"`),
  `.alert.alert--error` (`role="alert"`), with the shipped check, warning and close icons and `tabindex="-1"` focus.
- `.review.review--reference.offer-dates` for the unchanged deadline dates; `.status-tag` unchanged.
- No new component, variant or token; no design-system question (DS-2).

## Decisions

1. Decided: the success flash copy → *Un e-mail a été renvoyé au client.* (one sentence, no title, on both pages) —
   the brief left the exact copy open; it mirrors AC4's fixed *au client* wording and the glossary (Owner is a
   Customer, *Client*), giving one label per concept, and matches the one-sentence success flashes of both pages.
2. Decided: the throttle warning is AC4's sentence verbatim (*Un e-mail vient d'être envoyé au client. Réessayez
   dans quelques minutes.*), with no title; the Offer-changed warning is *Cette offre a changé entre-temps :
   vérifiez-la avant de recommencer.* and the generic error is *Action impossible pour le moment. Réessayez dans
   quelques instants.* (the existing `OfferOutcomes` / `ReceivedOfferController` vocabulary), all without a title —
   the same single-sentence shape as the mandate page's resend flashes; no invented copy.
3. Decided: the button style → `.btn .btn--outline` — the shipped secondary state-action style on these pages
   (draft *Modifier*, closed *Voir le mandat fermé*); it keeps the page's single blue primary CTA and stays legible
   on the info alert of B's panel, where the light-blue `.btn--secondary` fill would sit low-contrast.
4. Decided: form layout → the `<form>` sits in `.mandate-panel__actions` with one layout rule,
   `.offer-state .mandate-panel__actions > form { display: contents; }` — the shipped pattern of
   `.assignment__actions form`; the button stays the flex item: full width under 640 px, natural width (min
   `10rem`) from 640 px (*State actions*). No new token or variant.
5. Decided: outcome parameter names → `resent`, `rate-limited`, `changed`, `error` (the `MatchController` resend
   outcomes), read from `?outcome=` on `offer/show.html` and from `?flash=` (or `?outcome=`) on
   `offer/received.html` — keeps each page's existing review convention and mirrors post-redirect-get.
6. Decided: show the action whenever the Offer waits for that Customer before the deadline, whatever happened to the
   previous e-mail; the success flash keeps the action available — the settled answers forbid a pre-click delivery
   failure indicator; the server's throttle answers with the warning flash.
7. Decided: "before the deadline" is checked in the UI: A needs `AWAITING_BUYER` with `deadline > now`; B needs
   `with-owner` with `ownerDeadline > now` — reflects AC3's `OFFER_EXPIRED` refusal before the expiry job closes the
   Offer, as production's `withdrawable` rule does.
8. Decided: a prototype-only `?as=admin` review switch on both pages renders the state with no action — the baseline
   only modeled A, B and the locked views, while production lets an Admin read every state and act on none (AC3);
   `offer/received.html` had no reader switch before. The signed-in header stays the page's baseline persona; the
   switch only drives the read view.
9. Decided: fix the baseline flash/state icon toggle to set or remove the `hidden` attribute (`.hidden` on SVG does
   not reflect), and add the shipped production rule `.alert[tabindex="-1"]:focus { outline: none; }` plus flash
   focus on the received page — required so the new warning and error flashes show the right icon and follow
   *Alerts and outcome flashes*.
10. Decided: the prototype keeps its baseline harness; the review states are opened by URL and the script only
    simulates the POST's redirect with the success outcome (one click, no confirmation). In production the same
    `<form method="post">` with a submit button is rendered server-side; no JavaScript is involved.

## Prototype-only switches

- `?state=awaiting`, `?state=awaiting-overdue` on `offer/show.html`.
- `?state=with-owner-overdue` on `offer/received.html`.
- `?as=admin` on both pages (Admin read-only view).
- Existing baseline switches unchanged: `?id=`, `?as=a|b`, `?status=`, `?state=`, `?outcome=`, `?flash=`, `?error=`,
  `?mandate=`.

## UX-4 critique record

Critiqued the real renders at 390, 768 and 1440 px (screenshots kept outside the repository) and ran the detector on
the three HTML pages.

Fixed:

- The baseline `showFlash` set `.hidden` on SVG elements, which does not reflect: warning flashes showed the success
  check instead of the warning triangle. The icons now toggle the `hidden` attribute; the state icons use the same
  fix. Verified on the success, warning and error flashes of both pages.
- Programmatic flash focus drew a visible outline in the prototype. Added the production rule
  `.alert[tabindex="-1"]:focus { outline: none; }` and focused the received flash after an outcome; verified with no
  ring and no console error.
- Em-dash saturation in the review index (detector advisory): replaced the dashes with `·`.

Standing, not introduced by this delta:

- Detector `low-contrast` 4.1:1 white on `#1d7edf`: the shipped `button-primary` token (DESIGN.md `primary`); the new
  action uses `.btn--outline` (dark text on white), unaffected.
- Detector `tight-leading` 1.25x on `.btn`: the shipped `.btn` typography shared by every button.
- Detector `overused-font` Montserrat: the project's brand body font in DESIGN.md.

Render checks: no horizontal scroll at 390, 768 or 1440 px on every listed state; the new button is full width below
640 px and its natural width from 640 px; flashes fit in two lines at 390 px and announce through `role="status"` /
`role="alert"`; the button is a native submit control with the shipped 44 px target and visible focus ring; the
deadline rows and the rest of the panels are unchanged.
