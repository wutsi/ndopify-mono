# PRD-007 — Contract auto-renewal: prototype

Static prototype for Contract auto-renewal. Never served. It extends the standing baselines:

- Partner Central: `docs/prototype/partner-central/v2/` copied to `partner-central/`.
- E-signature portal: `docs/prototype/esignature/` copied to `esignature/`.

Changed pages: `partner-central/mandate/contract.html`, `partner-central/mandate.html`,
`esignature/sign.html`; new: `esignature/contract.html`, `esignature/contract-document.html`,
`emails/`, and `assets/js/renewal.js` + `assets/css/renewal.css` in both apps. Pages touched had
their baseline comments removed.

## Journey (UX-1)

Audiences: the mandate's agent in Partner Central; the contract party (customer) in the e-signature
portal. Flows mapped on the existing journey maps (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`,
`modules/ndopify-esignature/ux/journeys/esignature-journeys.md`):

- Send with auto-renewal: mandate page → *Envoyer au client* → duration, *Renouvellement automatique*
  → preview clause → send → customer signs → terms show *Activé* and *Valable jusqu'au*.
- Stop by the agent: mandate page → *Termes du contrat* → *Arrêter le renouvellement* → confirmation
  → *Désactivé*, end date unchanged, outcome flash.
- Renewal: reminder e-mail → *Gérer mon contrat* → e-mail code → contract page → stop → confirmation
  → *Désactivé*; or at end date the history line is added.
- Mandate closed/cancelled: renewal off on both pages.

Emotional risk points: a customer surprised by an automatic commitment (answered by the preview
clause, the reminder e-mail and the state shown before any action); an accidental stop by the agent
(two-step confirmation naming the end date and that it cannot be undone); the customer's fear that
stopping fails silently (result flash and explicit error `Le renouvellement n'a pas pu être modifié.
Réessayez.`); wrong-party access (no contract data in the unavailable state).

## States (UX-2) and review URLs

Partner Central (`partner-central/`):

| Screen | State | URL |
|---|---|---|
| Send | New (off) | `mandate/contract.html?id=201` |
| Send | Resent with on | `mandate/contract.html?id=202` |
| Send | Validation error keeps the answer | `mandate/contract.html?id=201&renewal=1&error=commission` (or submit an invalid commission after ticking) |
| Send | Unavailable | `mandate/contract.html?id=201&state=unavailable` |
| Terms | Not sent | `mandate.html?id=201` |
| Terms | Pending signature, option on | `mandate.html?id=202` |
| Terms | Signed on, mid-term | `mandate.html?id=204` |
| Terms | Signed off | `mandate.html?id=203` |
| Terms | Stopped by customer | `mandate.html?id=301` |
| Terms | Renewed twice | `mandate.html?id=302` |
| Terms | Closed mandate (ended) | `mandate.html?id=313` |
| Stop confirmation (PC) | Confirm | `mandate.html?id=204&stop=1` |
| Stop confirmation (PC) | Cancel | `Annuler` returns to `mandate.html?id=204` |
| Stop confirmation (PC) | Failed | `mandate.html?id=204&stop=failed` |
| Stop confirmation (PC) | Result | `mandate.html?id=204&stop=done` |

E-signature portal (`esignature/`):

| Screen | State | URL |
|---|---|---|
| Contract page | Signed on | `contract.html?state=on` (default) |
| Contract page | Renewed twice | `contract.html?state=renewed` |
| Contract page | Off | `contract.html?state=off` |
| Contract page | Stopped | `contract.html?state=stopped` (stopped by customer) |
| Contract page | Stopped by agent | `contract.html?state=stopped-agent` |
| Contract page | Ended | `contract.html?state=ended` |
| Contract page | Unavailable (not yours) | `contract.html?state=unavailable` |
| Contract page | Sign-in, e-mail then code | `contract.html?step=intro&state=on`, `contract.html?step=code&state=on` |
| Stop confirmation (e-signature) | Confirm | `contract.html?state=on&stop=1` |
| Stop confirmation (e-signature) | Cancel | `Annuler` returns to `contract.html?state=on` |
| Stop confirmation (e-signature) | Failed | `contract.html?state=on&stop=failed` |
| Stop confirmation (e-signature) | Result | `contract.html?state=on&stop=done` |
| Signing page with clause | With / without | `sign.html` → sign step with `?renewal=on` (default without) |
| Contract document | With / without clause | `contract-document.html`, `contract-document.html?renewal=off` |

E-mails (`emails/`): `index.html` lists them. `reminder-customer.html`, `reminder-agent.html`,
`renewal-customer.html`, `renewal-agent.html`, `stop-by-agent-customer.html`,
`stop-by-customer-agent.html`. Stopped renewal → no reminder e-mail (stated on `index.html`).
Sample contract dates are fixed to match the pages: 204 signed 24 Sept. 2026, end 24 Mar. 2027;
302 signed 29 Nov. 2025, renewals 29 May 2026 → 29 Nov. 2026 and 29 Nov. 2026 → 29 May 2027;
301 stopped, end 14 June 2027; 203 off; 313 closed.

## Design system reused

- Partner Central: `.section/.section-head`, `.review review--reference`, `.review__multiline`,
  `.status-tag` / `.status-tag--success`, `.alert` (`--success`, `--warning`, `--error`),
  `.choice` checkbox row from `rejoindre.css`, `.field__hint`, `.stack`, `.form__actions`,
  `.btn--danger`, `.btn--outline`, `.btn--primary`, `.contract-preview*` from `home.css`.
- E-signature: `.page/.column--wide`, `.section-list/.section`, `.review review--reference`,
  `.alert`, `.progress`, `.step`, `.field`, `.form__actions`, `.btn--danger`, `.contract`,
  `.status-tag` and the existing `.status-tag--success` tone (its rule lives in `renewal.css`
  because this app's sheet only shipped `--warning` and `--type`).
- Small page-level rules in `renewal.css`: focus without visible outline on outcome flashes
  (`patterns.md` *Alerts and outcome flashes*), `text-wrap: pretty` on the new long sentences, and
  no hairline after the last review row on the contract page. No new component, variant or token.

## Owner review fixes

1. **Layout shift on *Renouvellement automatique* (send page) — fixed.** Cause: the live preview
   rewrote the `.review__value` clause on every checkbox change; the on-state clause is longer, so
   the row grew, pushing the form and the rest of the page down. Fix: no script updates
   `.review__value` on click or change. The month count (1–12) is pre-rendered as stacked
   `.preview-clause__months` inline-grid spans; the renewal sentence is an inline span kept in the
   layout box with `visibility: hidden` when off. CSS `:has()` on `#autoRenewal` and
   `#contractDuration` toggles their visibility, so the row always holds the full on-state clause's
   height. Verified at 390, 768 and 1440 px: the preview height and the position of the duration
   select, the checkbox and the submit do not move on toggle or duration change. The preview shows
   the existing sentence when off and the full clause (with the chosen duration) when on, with or
   without JavaScript. The reserved height leaves blank space below the shorter off sentence; that
   is the intentional trade for zero shift.

## Assumptions

- The visit fee is not on the send page: baseline/production #835 moved it to the mandate page's
  *Frais de visite* section; the send page keeps duration and commission as the baseline does.
- The send page preview is CSS-driven (`:has()`), so it stays truthful without JavaScript and with
  it; without JavaScript the form still posts and a validation error re-renders the answers,
  keeping the checkbox and the clause.
- The e-signature contract page defaults to the signed contract view; `?step=intro` and `?step=code`
  show the e-mail-code sign-in (forms are GET, state carried in the query). The prototype stores
  renewal sample data in the baseline's session storage; a fresh tab resets it.
- Stop e-mails: the customer receives *Gérer mon contrat* when the agent stops; the agent receives
  *Voir le mandat* when the customer stops (PRD §6 lists the agent's action; the customer's link
  follows the reminder/contract path).
- The clause appends the PRD renewal sentence to the existing duration sentence, which stays
  unchanged with its comma; without auto-renewal the existing sentence alone is shown.

## Critique (UX-4)

Rendered and reviewed at 390, 768 and 1440 px with Playwright Chromium; `impeccable detect` run on
the source and on the live URLs. No horizontal scroll at any width. Fixed during critique:
skipped heading in `contract-document.html`, off-ramp font size and em-dashes in `emails/`, orphan
last lines, flash focus outline, last-row hairline on the contract page, unbreakable dates, and the
send-page checkbox layout shift (owner review item 1 above).

Findings that stand, with the reason: primary button contrast 4.1:1 (`#ffffff` on `#1d7edf`) is the
design system's documented brand constraint (`foundations.md` *Colors*: don't silently darken);
Montserrat is the brand body face (`DESIGN.md` typography); `.status-tag` compact padding is the
standing component's shipped style. No missing state or blocking finding remains.
