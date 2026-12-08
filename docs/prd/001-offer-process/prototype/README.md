# PRD-001 — Offres sur un mandat · prototype

Static prototype for **PRD-001, Offres sur un mandat** (`docs/prd/001-offer-process/README.md`, §5–§7 and §11), with
decision 13 (2026-12-05) applied. Thirteen screens across Partner Central, the e-signature portal and the public site,
plus the final-PDF annex.

- **Open:** `index.html` (hub). It links every screen and every state, and marks the states that belong to story
  **#550**, **#552**, **#555**, **#556**, **#557**, **#590**, **#591**, **#592**, **#596**, **#597**, **#600**,
  **#601** and **#629** (the current slices); #514's, #515's, #516's, #517's, #518's, #519's, #520's, #527's, #534's,
  #535's and #543's are the approved baseline.
- **State switch:** `?state=<id>` on a screen. All states are pre-rendered in the page; the default state is the real,
  no-JavaScript render. `assets/js/prototype.js` only reveals the chosen state, the matching offer sheet and the
  outcome flash named by `?flash=`, and hides the page's back link on a denied or unknown offer; production renders
  those on the server.
- **Data:** synthetic (PRIV-19); no real person, no contact detail, no identity document image. The final PDF shows
  only a synthetic masked identity (`CNI •••• 6789` / `Passeport •••• 1234`), never a full number. The #601 document
  page shows a synthetic national ID's and passport's extracted fields; their `Numéro` is masked and no full number is
  written anywhere.
- **Surface:** French UI, code and comments in English. Amounts are short on lists, cards, rows, summaries and
  budgets (`235K FCFA / mois`) and in full on the offer sheet, the customer pages, the close/legal statements and the
  document figures (`235 000 FCFA / mois`), as DESIGN.md's *Displaying values* requires. **An offer line is two rows —
  the linked number with its status badge, then the compact price with its date —** on the search page and on the
  listing page, so no card state drops either.
  **These pages show `TenantFormatter`'s output for the sample tenant** (`FCFA` is its `currencySymbol`): `money` groups
  thousands with non-breaking spaces, rendered here as `&nbsp;` between the groups and before the currency, and
  `compactMoney` uses the tenant's compact form and decimal separator; the ` / mois` suffix belongs to the view, with
  normal spaces.
  Production calls `TenantFormatter` and never hard-codes a currency, a pattern or `&nbsp;`; this is sample data, not
  the rule. A free-text comment and a quoted customer's words keep their own wording: they are not formatter output.
- **Portability:** the CSS, JS, logo and photos are local under `assets/`. The only external reference is the Google
  Fonts stylesheet for Lora and Montserrat (DESIGN.md's brand faces); offline, the declared fallbacks apply and no
  layout depends on the webfont. `assets/images/logo.svg` is a stand-in for the shipped `logo.png`.

**This slice — story #514.** It covers the draft only: the accepted match's *Offre* card, the offer form it opens, the
saved draft (number `OFF-2026-000042`, *Brouillon*, only *Modifier* / *Supprimer*) and its deletion. An offer starts
only from an **accepted match** of the search mandate, from *Faire une offre* on that match's card; the property is
fixed. **The property picker is gone** (decision 13): the *Offres* thread has no *Faire une offre* of its own, and a
property that never matched is never offered. This slice does **not** send the offer: no buyer link, no signature, no
forwarding, no owner answer, no *Sous offre*, no deadline, no *Sans suite*, no close, no PDF. The other screens and
states are the later stories' samples, kept so the PRD's whole flow stays readable; §2 and §3 say which state belongs
to which story.

**Layout fix — story #527** (DESIGN.md › *Destructive actions* › *Danger zone (placement)*). Every agent state of
`offer-a.html` and `offer-b.html` follows one layout:

- The status panel stands apart from the property line, with a `var(--space-4)` top margin.
- The panel says the state in **one sentence**. Data stays in the panel's info list; a refusal's comment is now a
  *Précisions* row and the *Sans suite* reason a *Déclarée le* row.
- The panel holds the non-destructive actions.
- The actions that delete or cancel the offer itself sit in the **danger zone**, the page's last section after
  *Conditions de l'offre*: *Supprimer le brouillon* and *Retirer l'offre*.
- On an accepted offer the zone holds both ways to end it (DESIGN.md e744ae42, *Other final actions*), under
  « Fin de l'offre », each keeping its own style: *Clôturer la location* / *Clôturer la vente* (the normal end,
  `btn--outline`) beside *Déclarer Sans suite* (the abnormal end, `btn--danger`). This mirrors the mandate page's
  *Fermer le mandat* / *Annuler le mandat*. The accepted panel keeps only its sentence.
- The danger zone reuses the mandate page's `.mandate-close`:
  - a visible heading that names the action (« Fin de l'offre » when it holds both endings), which also labels the
    section;
  - one sentence on what will happen and that it can't be undone;
  - the `btn--danger` link in the light-blue box.
- Its step 2 opens **in the same section**, in place of the sentence and the link. The heading stays, and the link's
  anchor points at it (`?state=draft-delete#delete-title` here, `?delete=1#delete-title` in production).
- A state with no such action has no danger zone, and no state has an empty one or a disabled `btn--danger`.
- *Retirer l'offre* is in the danger zone in **every** state, `awaiting-buyer` included (decision 2026-12-05): the
  page doesn't exist for the withdrawal decision.
- The exception kept in the panel, still `btn--danger` and two steps, with the confirmation rendered in the panel in
  place of its actions: *Mon client refuse* / *Déclarer le refus de mon client*. They relay the owner's answer, the
  decision the page exists for (exception *the page exists for that decision*). **#590 supersedes this for B's page**:
  *Mon client refuse* is now B's danger zone and the panel keeps only the state and *Transmettre au propriétaire*.
  The exception still covers A's own-listing states (`offer-a.html`).

**This slice — story #515** (the buyer signs or refuses; grooming decisions of 2026-12-05). The #514 draft and the
#527 layout are the baseline and are not redesigned. The delta:

- **Send (A).** The draft's panel gains *Envoyer au client* (primary) beside *Modifier*. Its confirmation is
  server-rendered **in the panel**, in place of its actions (the decision the page exists for):
  it names the buyer, gives the deadline (send + 7 days) and says the terms can no longer be changed. The sheet stays
  below, so A reads what will freeze. A refused send is a warning flash (*Offre non envoyée*) with the reason and the
  way back: listing no longer published, match no longer accepted, mandate not active (the draft then has no
  *Envoyer* and no *Modifier*, only its deletion), stale version (`send-changed`), already sent (`already-sent`).
- **Sent = frozen (decisions 2, 6).** *Attente client* has no *Modifier*, *Supprimer* or *Envoyer*; only *Retirer
  l'offre*, in the danger zone. The panel's info list gains *À signer avant le*.
- **Signed (`signed-515`).** *À transmettre*, the sentence *Sandrine Eboa a signé ces conditions, qui ne changent
  plus.*, the buyer's signature row (QR code, name, date and time, hash) and *Retirer l'offre* in the danger zone.
  No *Envoyer à l'agent du bien*: that is #516, whose sample stays as `signed`. **#552 removes `signed-515`**: the
  signature now forwards, and the only buyer-signed state is the fallback `signed`.
- **Closed by the buyer or the clock (decisions 3, 7).** `buyer-declined` is now closed: *Refusée par votre client*,
  the buyer's comment as a *Précisions* row, *Faire une nouvelle offre*. `buyer-expired` is new: the buyer did not
  sign in time. `withdrawn`'s sentence now fits a withdrawal before the buyer answered as well as after.
- **Match card and thread (AC-17).** An open offer shows its number and badge and **no** *Faire une offre*; a closed
  one shows the last offer's number and badge **and** *Faire une offre* again.
- **The buyer's page (e-signature portal).** Signed out, nothing of the offer: the contract sign page's e-mail then
  code steps and messages. A *not yours* view. *Signer l'offre* and *Refuser l'offre* both wait for the one consent box
  (a script enhancement, see §4). The sign block gains the deadline, a consent error for each answer (the
  no-JavaScript fallback), the frozen
  content's *Offre mise à jour* flash; the refusal is final with an optional *Précisions* (500 max, counter); the
  confirmation shows the signature's QR code, date and time and hash, and **no final-PDF promise** (#521). New
  closed views: withdrawn, expired. The terms now show **in full** (an offer to sign, DESIGN.md *Displaying values*).
- **The public check page (`verify-offer.html`).** The contracts' `verify.html`, for an offer signature: number,
  signer, date and time, hash, and never the terms (decided 2026-12-05); *non valide* for an unknown hash; an error
  page for anything else.

**This slice — story #516** (B relays the offer, the owner decides; PRD-001 §5.5, §5.6, §7, §9 decisions 2, 3, 11
and 12; grooming decisions of 2026-12-05). The #514 draft, the #515 buyer signature, the #527 layout and the #534/#535
mandate pages are the baseline and are not redesigned. The delta:

- **Owner deadline is #518; final PDF is #521.** No #516 state shows an owner deadline or a date the code does not
  enforce: the pages say only that the owner's answer is awaited. `offer-a`'s `with-owner`, `with-owner-own` and
  `relay-form-own`, `offer-b`'s `with-owner`, `with-owner-sale`, `relay-form` and `relay-form-sale`, and
  `offer-customer`'s `owner-review` / `owner-review-sale` (whose *Date limite* row is gone) are reworded; the
  `mandate-listing` thread facts read *en attente de la réponse du propriétaire* instead of *réponse attendue avant
  le …*. Every **#515 buyer deadline** stays (`À signer avant le 16 déc. 2026`, the send confirmation,
  `awaiting-buyer`, the buyer's sign block). The owner's `expired` state stays **#518**'s sample. *Le PDF final avec
  les deux signatures vous sera envoyé.* is gone from `owner-approve-confirm`, which now says the buyer's agent is
  told; no #516 state promises a copy.
- **The buyer reads the answer.** `offer-customer` gains `buyer-approved` and `buyer-refused-owner`, read-only: the
  owner's answer, no decision, no owner identity or contact, no PDF promise. The frozen sheet stays below
  (`data-sheet-after`) as the buyer's only reread; `buyer-signed` stays the pre-answer view with its proof.
- **Competing offers close by acceptance.** `mandate-listing`'s `under-offer` thread already worded the closed offer
  *fermée par l'acceptation de l'offre n° …*; it now opens `offer-b.html?state=closed-by-acceptance`, which shows that
  reason, the buyer's name, the frozen amount and **no action** (the `refused` state stays the owner's or agent's own
  refusal). `mandate-search`'s `under-offer` thread adds the buyer's other offer, *Refusée* `neutral`,
  *Votre client a accepté une autre offre · fermée le 13 déc. 2026*, opening `offer-a.html?state=closed-by-acceptance`
  (same reason, no action). Both closed states set `data-nosheet`: the page's shared sheet belongs to the accepted
  offer, not to this one.
- **Withdrawal stops at the handoff (decision 11).** The `signed` and `signed-own` states keep *Retirer l'offre* in
  the danger zone; `with-b`, `with-owner`, `with-owner-own` and the later states offer none. **#552 moves the stop to
  `WITH_AGENT`**: `with-b` and `with-b-own` are withdrawable, `with-owner` onward are not, and `signed-own` is gone.
- **Own inventory (decision 12).** `signed-own` → `with-owner-own` keeps one *Transmettre au propriétaire* step (no
  *Envoyer à l'agent du bien*); `with-owner-own` and `relay-form-own` keep *Mon client refuse*, with **no**
  *Approuver* and no owner deadline in #516 (#518 adds the date); `refused-own` is the outcome. **#552 removes the
  pre-transmit `signed-own`**: A lands on `with-b-own`, opens the received page (`to-send-own`) and transmits from
  there.
- **B's page.** `offer-b` has no *Accepter* and no edit; it carries *Transmettre au propriétaire* and *Mon client
  refuse*. The relay form keeps the four reasons (*Prix*, *Conditions*, *Bien indisponible*, *Autre*) and the
  optional *Précisions* (1 000 max); its copy now says the refusal is declared **for the owner's account**. The
  buyer's name and the frozen terms are shown on the sheet **in full** (amounts no longer short), with the *Données
  lues sur les documents du mandat. L'original est présenté en main propre.* note and the buyer's signature date and
  time. No contact detail, no identity document.
- **The owner's page.** `owner-review` keeps the buyer's name, the frozen sheet in full, the documents' figures and
  note, the negotiation-record sentence, the consent box and *Approuver l'offre* / *Refuser l'offre*;
  `owner-refuse-form` keeps the reason list and *Précisions*. No buyer contact, no identity document, no owner
  identity to the buyer, no *vérifié*, no deadline and no PDF promise.
- **Mandates.** `mandate-search?state=under-offer` and `mandate-listing?state=under-offer` both read *Sous offre*
  (`success`); the listing stays published; the threads name the accepted offer. `listing-public.html` is untouched
  (#517).

**#516 states.** `offer-a.html`: `signed` (now #552's fallback), `signed-own` (removed by #552), `with-b`,
`with-owner`, `with-owner-own`, `relay-form-own`,
`refused-own`, `accepted`, `refused`, `accepted-sale`, `closed-by-acceptance`. `offer-b.html`: `to-send`,
`with-owner`, `approved`, `refused`, `closed-by-acceptance`, `relay-form`, `forward-error`, `to-send-sale`,
`with-owner-sale`, `relay-form-sale`. `offer-customer.html`: `owner-review`, `owner-review-sale`,
`owner-approve-confirm`, `owner-approved`, `owner-refused`, `owner-refuse-form`, `buyer-approved`,
`buyer-refused-owner`. `mandate-listing.html`: `under-offer`. `mandate-search.html`: `under-offer`. All are linked
from `index.html`, marked **#516**; `offer-b`'s and `offer-a`'s `expired` stay #518's. The default, empty, error and
denied states are the baseline's.

**#516 journey and risk (UX-1, UX-2).** The flow is A hands the buyer-signed offer to B (or transmits it directly on
his own listing), B transmits it to the owner, the owner decides on the e-signature portal from the `e-signature`
JWT's party, and the buyer reopens his link to read the answer. The audience and its voice are the journey maps'
field agents and the two customers (UX-1: A fears being bypassed; B fears being asked to accept for her owner and
carrying a refusal with no record; the owner fears deciding without the full offer or a trace; the buyer fears a
commitment taken for him). The states the flow implies (UX-2) are the default `to-send` / `owner-review` /
`buyer-sign`, the empty and unavailable reads (the baseline), the refused transmission (`forward-error`), the denied
views (`offer-a?state=denied`, `not-yours`, signed out), the owner's refusal with its reason and the relayed refusal,
the competing offers closed by the acceptance, and the interrupted-and-returning buyer and owner links.

The risk points this slice answers:

| Risk | Where | Design answer |
|---|---|---|
| B is asked to accept for her owner | B's page | There is no *Accepter* anywhere; *Transmettre au propriétaire* and *Mon client refuse* only, and the refusal says it is declared for the owner's account. |
| The owner decides on a half-read offer | Owner review | The full frozen sheet, the document figures with the in-person note, the negotiation-record sentence, the consent box; *Approuver* / *Refuser* below it. |
| The owner's answer is a deadline the code does not enforce | Owner review, A, B | No date and no countdown in #516; only *la réponse … est attendue*. #518 adds the deadline. |
| The buyer reopens the link and thinks he must sign again | Buyer link | `buyer-approved` / `buyer-refused-owner`: the outcome, no action, no owner identity or contact, no PDF promise; the signed proof remains the pre-answer view. |
| A competing offer disappears with no trace | Threads, B/A offer | The thread's *fermée par l'acceptation de l'offre n° …* / *votre client a accepté une autre offre* and the `closed-by-acceptance` page, dated, with no action. |
| A relayed refusal is mistaken for the owner's own signature | B relay form, A `refused` | The form says *pour son compte*; A's page says *Refus déclaré par l'agent du bien, pour le compte du propriétaire.*; no QR or owner signature is claimed. |
| The buyer's data crosses sides | B and owner pages | Buyer's name and frozen figures only; never a contact, an identity document, a file, a page, a path or a URL. |
| Own inventory becomes a self-acceptance | `signed-own`, `with-owner-own` | One *Transmettre au propriétaire* step, *Mon client refuse* available, no *Approuver* anywhere for an agent. |

**#516 reuse (DS-1, DS-2).** No new component, variant, token or CSS. The states reuse `alert--success` /
`alert--info` / `alert--warning`, `status-tag--success` / `--info` / `--warning` / `--neutral` / `--type`,
`offer-head`, `offer-meta`, `mandate-panel` and its actions, `review review--reference` (+ `signature-list`),
`sign-block`, `.signature-qr` (the buyer's and A's proof, already shipped), `.form`, `.choices` / `.choice`,
`.field`, `.input--textarea`, `.field__counter`, `.form__actions`, `btn--primary` / `--outline` / `--danger`.
`closed-by-acceptance` is the info alert + the shipped info list, not a new component. B's sheet now uses full
amounts because it is an offer to read in full (DESIGN.md *Displaying values*), while the thread keeps the short
form. The closed states set `data-nosheet` so the accepted offer's sheet is never shown under another offer.

**#516 assumptions.** (1) `buyer-approved` / `buyer-refused-owner` are the brief's names; the buyer sees the outcome
only, not the owner's reason or *Précisions* — the owner's words stay on the owner's side, as the buyer's contact
never reaches the owner. (2) The owner's approval keeps the approved baseline (alert + frozen sheet); AC-12's
date/time/hash/QR confirmation is the template's reuse of the shipped `.signature-qr` block (the buyer's), not
redrawn here. (3) The closed competing offers are samples on offerings that are not the accepted offer, so their
pages show the reason and facts in an info list rather than the accepted offer's sheet; the thread keeps the short
amount. (4) The sale keeps its samples (`owner-review-sale`, `to-send-sale`, `with-owner-sale`, `relay-form-sale`,
`accepted-sale`); the buyer's post-answer states are the rental sample, the same template rendering the sale sheet.

**#516 critique (UX-4).** `impeccable detect` ran on `offer-a.html`, `offer-b.html`, `offer-customer.html`,
`mandate-listing.html`, `mandate-search.html`, `index.html` and `app.css`. No new finding from this delta; the standing
findings below remain, with the reason they stand: the info list's *cramped-padding* (DESIGN.md's `md` block padding
on every `.review__item`), *overused font* (Montserrat is DESIGN.md's body face), *low contrast* on `btn--primary`
(white on the brand primary, pre-existing), the monospace hash (`design-system-font`, the e-signature portal's shipped
`.hash`) and the hub's *em-dash* advisory (house style). There is no new CSS and no new component. The 390/768/1440
pass is a CSS/structure review plus the detector (the environment has no Chrome for `impeccable shot`, as in #515):
the new states are one column, the info list stacks its term above the value under 640 px, the alert's review list
wraps, and the badges carry their words. The owner review, the buyer's answer and the closed states add no horizontal
overflow path; B's full amounts wrap inside the existing `.review` value column.

**This slice — story #534** (the mandate stats count its offers; grooming decisions of 2026-12-05). Nothing else
is redesigned. The delta adds an offer segment, always **last**, to the two existing activity lines, and leaves a zero
out as the other segments already are:

- **Search line** (`.search-stats`, *Activité de la recherche*): « 12 biens · 1 intéressé · 3 visites · 2 offres »,
  « 1 offre » for one. The figure is the mandate's *Offres* thread total, **every state** (draft, sent, signed,
  refused, withdrawn, expired…); each sample's thread on `mandate-search.html` has exactly that many rows. A search
  with offers but no pool nor visit still shows its line (« 1 offre », `stats-offers-only`).
- **Listing line** (`.listing-stats`, *Activité de l'annonce*): « 2 personnes intéressées · 3 visites · 3 offres »,
  « 1 offre » for one (the user's call at approval, 2026-12-05: no « reçues »). The figure is #516's *Offres reçues* set, the thread on `mandate-listing.html`;
  an offer still on A's side is never in it. The count travels inside `ListingStats` (the same read as the interest
  and the visits), so there is no partial line: when `ListingStats` can't be read (`stats-unavailable`), the whole
  listing line is left out, as today and as on the card, while the *Offres reçues* thread (a separate read) still shows.
- **Mandate page.** The line sits under the mandate's meta line in `page-intro` (this prototype has no APPROVED
  panel; production keeps it where it is, in that panel and in the listing panel). On the search page, when the
  offers can't be read (`stats-unavailable`), the line shows **without** its offer segment, never « 0 offre », above
  the existing *Offres indisponibles* alert.
- **Mes mandats** (`mandates.html`, new, screen 10). The cards are `fragments/mandate-card.html`'s structure with the
  standing prototype's markup: search with 2 offers, with 1, with none, with offers only; listing with 3 received,
  with 1, with none. `stats-unavailable`: the stats can't be read, so every activity line is left out, as today. The
  search line still links to the mandate's *Biens correspondants*.
- **Wrap (one CSS change).** The search line used to stay on one line with an ellipsis (`white-space: nowrap`); with
  the offer segment last, a larger pool (« 124 biens · 12 intéressés · 10 visites · 12 offres ») or a 320px phone
  would cut exactly the new figure. It now wraps like `.listing-stats`. Within a segment the number and its word,
  and the `·` and the segment before it, are joined by a no-break space, so a line breaks only between segments.
- **No JavaScript.** Each state is a server render; `prototype.js` only picks the state.

**#534 states.** `mandate-search.html`: `stats`, `stats-one`, `stats-zero`, `stats-unavailable`,
`stats-offers-only`. `mandate-listing.html`: `stats`, `stats-one`, `stats-zero`, `stats-unavailable`.
`mandates.html`: `cards` (default), `stats-unavailable`. All are linked from `index.html`, marked **#534**.

**#534 reuse (DS-1, DS-2).** No new component, variant or token: the activity lines, the mandate card, its listing
line, the status and type tags and the chart / magnifier / key icons are the shipped ones, ported into `app.css`
under *#534* with their class names, so the implementation keeps `home.css` and `partner-central.css` as they are
except the search line's wrap. The copy adds no hint.

**#534 journey and risk (UX-1, UX-2).** A scans *Mes mandats* on a phone between visits; the risk is a mandate under
offer that looks like the others and gets no follow-up. B's risk is the same on a listing that has received offers.
The segment answers it at a glance, in the place they already read. The other risk is a false figure: a « 0 » after a
failed read would tell A there is no offer when there may be several, so a failed read drops the segment (page) or
the line (search card, listing page and listing card), never shows zero.

**#534 critique (UX-4).** `impeccable detect` on the three pages and the hub, and captures at 360, 390, 768 and
1440 px (no horizontal scroll at any width). Fixed: `mandates.html` went from `h1` straight to the cards' `h3`; it now
has the page `h1` *Espace agent* and the section `h2` *Mes mandats*, as on the real home page. Standing, with reason:
*overused font* (Montserrat is DESIGN.md's brand face); *low contrast* on `btn--primary` (DESIGN.md's primary token,
pre-existing on every page); the hub's *cramped padding* on `review__item` and its em-dash advisory (unchanged by this
slice). Long names on a 360px card push *Actif* under the title, as on the shipped cards.

**#534 assumptions and questions.** Decided by the analyst (2026-12-05): the listing side's received-offer count is
part of `ListingStats`, so a failed read leaves the whole listing line out; there is no partial line.

- The search line now wraps instead of truncating (above). Accept, or keep one line and let the segment be cut?
- The Partner Central listing page (`listing.html`) shows the same `.listing-stats` markup as the card; it is now
  drawn as screen 12 (#556), with that line in the owner's lens.

**This slice — story #541** (the empty offer box carries the offer icon; PRD-001 §6, 2026-12-05). The
#514/#515/#516/#534 baseline is not redesigned: this adds one decorative icon to the `none` state of the match card's
offer box and touches nothing else.

- **What changed.** An accepted match with no offer still renders *Aucune offre* in the same grey
  `.match__offer-box`, but the line now starts with the **same decorative price-tag icon** #535 gave the filled offer
  line (`.match__offer-icon`, the shipped `svg.icon` with its 24 × 24 viewBox, `aria-hidden="true"`,
  `focusable="false"`), before the text. *Aucune offre* and the light-blue *Faire une offre* action are unchanged; so
  is every filled line, its linked number, its badge and the rest of the card. The icon is decorative: the state
  stays carried by the visible text (AC-3).
- **CSS.** `.match__offer-none` now shares the filled line's rule: `.match__offer-line, .match__offer-none` share one
  flex rule (`display: flex`, `flex-wrap: wrap`, `align-items: center`, `gap: var(--space-2)`, `min-width: 0`,
  `font-size: var(--step-hint)`), and the old one-line `.match__offer-none` block is folded into it; since the #596
  layout revision the filled line lays its two rows out in a column, and the empty box stays one row. The icon keeps
  `--color-info-fg` from `.match__offer-icon`. No new token, size, colour or hard-coded value. The icon and the text
  stay one group at the left; the action keeps `margin-inline-start: auto`, and the box's `flex-wrap` moves it to its
  own line before anything collides.
- **States and screens.** `mandate-search.html`, the match card's `none` box, in **every** state that renders one:
  `offers` (match 9011), `offers-deleted` (2), `offers-sent`, `offers-signed`, `offers-client-refused`,
  `offers-expired`, `offers-withdrawn`, `stats-zero` and `empty` (2) — 11 boxes. The filled line (`offers`,
  `#match-9008`, *Brouillon*) is the unchanged default; `unavailable` (no cards: an error is not *Aucune offre*) and
  the non-accepted match (no box) are unchanged. No new screen and no new state.
- **Journey and risk (UX-1, UX-2).** A, the buyer's agent, scans the accepted matches of a signed search between
  visits; the risk is that the empty row reads as a note while the filled one reads as an object, so the entry point
  (*Faire une offre*) is missed. The shared icon makes both rows the same object at a glance. The personas walked are
  the distracted mobile user (one column at 390 px) and the screen-reader user (*Aucune offre* is announced, the icon
  is not), and the flow is the mandate's match cards (#514) — the maps cover the agent's field journey, the offer
  flow still rests on PRD-001 §6, as §1 records. States covered: default (`offers`, filled + empty), empty/none (the
  list above), unavailable (unchanged), loading (the submit's busy state, unchanged).
- **Critique (UX-4).** `impeccable detect` ran on `mandate-search.html` and `assets/css/app.css`: only the standing
  findings (Montserrat; the monospace hash; the 13 px `.search-stats` line under 360 px; the primary's documented
  contrast), none from this change and no new value. `impeccable shot` has no Chrome/Chromium here, so the
  390/768/1440 px look was checked by rendering the exact cards and stylesheet through macOS QuickLook's WebKit: the
  full cards at 1440 px, then the same cards in fixed 390 px and 195 px (390 at 200 %) columns. At 390 px the icon
  and *Aucune offre* sit left and *Faire une offre* right on one row; at 195 px the box reflows to icon, text, action
  with no horizontal overflow and no collision; 768 px is the 390 layout with more room. The reviewer should still
  glance at 390 px in a device emulator.
- **Reuse (DS-1, DS-2).** The shipped #535 price-tag SVG and `.match__offer-icon`, the `--color-info-fg` role,
  `--space-2`, `--step-hint`, the shipped `.match__offer-box` and `.match__offer-new`. No new component, variant,
  token or value; no DESIGN.md change, and no production template or standing prototype touched here.

**This slice — story #517** (the public listing says *Sous offre*; PRD-001 §5.6, §6 *Accept* and the *Public listing*
screen, §9 decisions 3 and 9). The approved PRD prototype is the baseline and is not redesigned: `listing-public.html`
already carried the `under-offer` (rental) and `under-offer-sale` samples, and `index.html` links them. The delta is
this record and the truthfulness fixes below.

- **The page stays on the market.** The under-offer samples keep the PUBLISHED price, conditions, photos and the
  *Contacter l'agent* action, which still opens the same visit form (`#visit-under-offer` /
  `#visit-under-offer-sale`). *Sous offre* is the `badge--info` in `.price-card__status` (above the price on desktop)
  and under the price in the narrow-screen `.cta-bar`, with the info alert at the top of the content and the short
  `.price-card__note`.
- **The visit action is unchanged** (AC-2). The under-offer samples render the same `.form` as `published`; production
  posts it to the listing's interest endpoint and shows the same `?interest=done#visit` confirmation. No offer action
  is added, and the page never invites an offer.
- **The note says only what is true** (AC-1, AC-4): *Une offre a été acceptée par le propriétaire. L'annonce reste
  visible et les visites continuent ; aucune nouvelle offre n'est acceptée.* The rental and the sale share the one
  sentence — a rental has a tenant, not a buyer — and neither says the deal is closed or the property sold. The
  price-card note is the short form: *Une offre a été acceptée. L'annonce reste visible et visitable ; aucune
  nouvelle offre n'est acceptée.*
- **Title and social preview** (AC-3): the state's `data-title` names *Sous offre* (`… — Sous offre — Douala |
  Ndopify`, rental and sale); the description stays the listing's and the canonical URL is unchanged. The static file
  has one `<head>` — the published one — so the state title is the review's document title through the switcher; in
  production the server renders the same document title (and its social title) per read, with the listing's
  description and canonical.
- **Nothing of the deal crosses to the public page** (AC-6): no buyer or owner identity, offer number, mandate,
  document or contact. Only *le propriétaire* as a role, in the note. The audit block is the published one. The notice
  follows the mandate's current state, derived on each read and never stored (AC-7); the page only renders the flag.
- **Unchanged states** (AC-4): `published` (the default) and the closed `closed` (Loué) / `closed-sale` (Vendu)
  samples are untouched: no *Sous offre* badge, note, alert or title; the closed samples keep *Loué* / *Vendu* and
  no call to action.

**#517 states.** `listing-public.html`: `under-offer` (rental) and `under-offer-sale`; the unchanged `published`
(default), `closed` and `closed-sale`. No new screen or state. `index.html` marks the two under-offer states #517.

**#517 journey and risk (UX-1, UX-2).** The persona is the public visitor (§1): he opens a listing shared in a
WhatsApp group, wants to see the property and ask for a visit, and fears arriving on a home that is already gone. The
flow is the listing link → the page (price, photos, conditions, visit action) → *Contacter l'agent* → the visit form.
The risk this slice answers: the deal is parked, so the page must not look closed (a visitor who believes the home is
gone leaves, and the visits are still needed if the deal falls through) and must not look open to a second offer (the
owner accepts no other). States the flow implies (UX-2): the default under-offer render, rental and sale; the
not-under-offer `published` (unchanged); the closed `closed` / `closed-sale` (unchanged, no action); the narrow
viewport (390 px, one column, the fixed bar carries the price, the badge and the action). The public page has no empty
list, no loading view (the visit submit is the baseline's) and no denied view; a failed read is the app's 404, not a
state of this page.

**#517 reuse (DS-1, DS-2).** No new component, variant, token or CSS. The samples reuse `alert alert--info` (title and
one sentence), `.badge badge--info` in `.price-card__status` and `.cta-bar`, `.price-card__note` (the info-tinted
short note), the shipped `.price-card`, `.price-card__price`, `.price-card__terms`, `.price-card__hint`,
`.price-card__cta`, the `.gallery`, `.review review--reference`, the visit `.form` and the `.cta-bar`. Amounts and dates
are the tenant formatter's sample output, as the prototype header says. The public badge stays `info`, as the approved
sample has it (the visitor has nothing to do); the agents' *Sous offre* tags remain #516's `success`.

**#517 assumptions.** (1) The public note does not say *acheteur*: a rental has a tenant, so the shared sentence says
*une offre a été acceptée par le propriétaire*, true for a rental and a sale. (2) The price-card hint keeps the
published visit promise (*Un agent vous contacte sous 24 h pour organiser la visite.*), so the visit action reads
exactly as on a listing that is not under offer (AC-2); the offer fact sits in the note and the alert. (3) The static
prototype has one `<head>`; AC-3's per-state title is the `data-title` the switcher shows, while production renders the
title (and its social title) per read. (4) The narrow bar keeps the badge only — the short note is the price card's —
because the bar has room for the price, the badge and the 44 px action, under a page that already carries the alert.

**#517 critique (UX-4).** A delegated read-only critique (`⚠️ DEGRADED: single-context (delegated read-only run)`:
Assessment A inline, Assessment B by the detector; no sub-agent isolation and no browser). `impeccable detect` ran on
`listing-public.html` and `index.html`: only the standing findings — *low contrast* on `btn--primary` (white on the
brand primary, 4.1:1, documented in DESIGN.md and pre-existing), *cramped padding* on `.review__item` (DESIGN.md's
`md` block padding), *overused font* (Montserrat is the brand face) and the hub's *em-dash* advisory (house style). No
new finding and no new CSS. The heuristic pass is strong on status visibility, real-world language, consistency and
recognition (the badge, the alert and the note name the state; nothing to memorise), weaker on minimalism only because
the offer fact is repeated at the price, over the content and in the fixed bar — each in its own reading position.
Personas: Casey (390 px, thumb-reachable action in the fixed bar), Jordan (the note defines *Sous offre* in plain
language) and Sam (the word carries the state, the alert precedes the sections in document order). No new P1.
`impeccable shot` has no Chrome/Chromium here (as in #515/#541), so the 390/768/1440 pass is a CSS/structure review:
at 390 px the aside is
hidden and the fixed `.cta-bar` carries the price, the badge and *Contacter l'agent*; the page is one column, the alert
and the review rows stack, the note wraps. At 768 px the same column. At 1440 px the sticky price card shows the badge,
the note and the CTA, and the bar is hidden. No horizontal overflow; the badge carries its word, never colour alone.
Fixed during the pass: the rental alert's *acheteur* (now *le propriétaire*, true for a rental and a sale), the
rental's dropped *Disponible le* (restored on the review list and the price card, as on `published`), and the
price-card hint (back to the published visit promise, the offer fact in the note).

**This slice — story #543** (the offer page moves its signatures into a two-column *Signature* section; PRD-001 §6,
2026-12-05). The #514/#515/#516/#518/#527 baseline is not redesigned: the signature leaves the state panel and becomes
a page section, after *Conditions de l'offre* and before the danger zone. No server, DTO, e-signature portal or
standing-prototype change; `offer-customer.html` is unchanged.

- **What changed.** On `offer-a.html` and `offer-b.html`, every state that showed a signature or an agreement date in
  its panel now renders `<section class="home-section offer-signatures" aria-labelledby="…">`, headed
  `<h2>Signature</h2>`, after the shared `offer-sheet` and before the danger zone (B has no danger zone before #590;
  since #590 its relay danger zone is the last section after the signature). Each signed signature is one
  `<article class="signature card">` with its `<h3>` signer
  label and the shipped `.signature-qr` block: the QR link on the left, the details on the right. The panels keep
  only their own sentence, actions and own dates (transmission, refusal, deadline, created/sent/withdrawn, etc.); no
  `signature-list` row, QR, legal name, signature date/time or hash remains in a panel. The remaining date lists keep
  the shipped `.signature-list` spacing class for their current look; it no longer carries a signature, and the port
  may rename it without a visual change.
- **States changed.**
  `offer-a.html`: `signed`, `signed-listing`, `signed-unpublished`, `signed-generic`, `with-b`, `with-b-own`,
  `with-owner`, `with-owner-own`, `relay-form-own`,
  `refused-own`, `accepted`, `refused`, `expired`, `accepted-sale`, `close-confirm`, `close-confirm-sale`,
  `sans-suite-form`, `sans-suite-form-sale`, `withdraw-form-signed`, `withdraw-form-with-b`, `withdraw-form-own`,
  `sans-suite`, `closed`, `closed-sale` (the #552 fallback and own states replace `signed-515` and `signed-own`).
  The owner's block is added where the owner approved: `accepted`, `accepted-sale`, `close-confirm`,
  `close-confirm-sale`, `sans-suite-form`, `sans-suite-form-sale`, `sans-suite`, `closed`, `closed-sale`.
  `offer-b.html`: `to-send` (default), `with-owner`, `approved` (the owner's block too), `refused`, `expired`,
  `relay-form`, `forward-error`, `to-send-sale`, `with-owner-sale`, `relay-form-sale`.
  The later states that reuse the accepted panel (`close-confirm`, `close-confirm-sale`, `sans-suite-form`,
  `sans-suite-form-sale`) and `expired` are included so every state panel is clean (AC-7) and every signed offer
  carries the section (AC-1); `sans-suite`, `closed` and `closed-sale` gain it because the offer still carries both
  signatures. Left without the section, as AC-2 requires: `draft`, `awaiting-buyer`, `send-confirm*`,
  `send-unpublished`, `send-match`, `send-mandate`, `buyer-declined`, `buyer-expired`, `withdrawn`,
  `closed-by-acceptance`, `draft-delete*`, `empty`, `denied` (A); `closed-by-acceptance` (B); no *Signature*
  section, QR or hash appears there.
- **The component (the plan's DESIGN.md input; AC-11).**
  - **Section.** `.home-section.offer-signatures`, `aria-labelledby` its `h2`; the heading text is *Signature*
    (singular), after *Conditions de l'offre* and its *Documents* group, before the danger zone. One section per
    rendered offer; the prototype keeps one per state, and the switcher shows one.
  - **Block.** `.signature.card`, one per signer, in server order; no per-signer class or variant. It reuses the
    shipped card (white fill, `1px solid var(--color-border)`, square corners, no shadow) but declares its own
    `--space-3` inset: DESIGN.md's *Cards* allows a deliberately denser card that states its own inset, and the
    signature record is short. Its `h3` (`.signature__title`, the `--step-h4` size) names the side: *Votre client* on
    A / *L'acheteur* on B; *Le propriétaire* (or *Le vendeur* on a sale) on A / *Votre propriétaire* on B. The same
    markup renders the buyer and the owner (AC-4).
  - **Left column — the QR link.** The shipped `.signature-qr__code` anchor contains the 96 × 96 QR image only
    (`width="96" height="96"`, `assets/images/qr-placeholder.svg` here, the server's `qrCodeUrl` in production); there
    is no visible caption and no second link. The image's `alt` is the link's accessible name:
    *Vérifier la signature de Sandrine Eboa (QR code)* on A, *Vérifier la signature de l'acheteur Sandrine Eboa
    (QR code)* on B, and a distinct *Vérifier la signature du propriétaire Mme Ngo Bassong (QR code)* /
    *Vérifier la signature du vendeur M. Etoundi (QR code)* for the owner's block. The alt names the signer, so the
    two links are distinct when the offer has two signatures; no visually hidden duplicate is added (AC-5, AC-6).
    The anchor's `href` is the signature's `verifyUrl`; a signature without a QR renders no anchor, so there is no
    empty link (the details stay). The image link is keyboard-operable with the page's focus ring.
  - **Right column — the details.** The shipped `.signature-qr__lines` at the hint step (`--step-hint`): the legal
    name (`.signature__name`, weight 600), *Signée le {date} à {time}* in the tenant format, and *Hash : {hash}* with
    the shipped monospace `.hash`, which inherits the hint size (`overflow-wrap: anywhere`). It adds no claim:
    *Vérifier la signature* (the link's accessible name) describes the public check, never a verified identity or a
    verified customer (AC-10).
  - **Layout.** Two columns from 640 px: QR block left, details right (the shipped `.signature-qr` flex row); below
    640 px — and so at 390 px and 200 % zoom — the block stacks QR above details, and the hash wraps anywhere
    (AC-8). The card's `--space-3` inset keeps the 96 px QR inside the card at 195 px.
  - **Tokens.** `.home-section` (`--space-4` rhythm, `--color-border` hairline), `.card` (`--color-surface`,
    `--color-border`, `--rounded-none`, its inset overridden to `--space-3`), the shipped `.signature-qr*`
    (`--space-3`, `--space-1`, `--color-border`), `.hash`, `--step-h4` (signer label), `--step-hint` (details),
    `--space-3` (block inset and gaps), `--color-focus`. No new hex, size, radius or spacing value. The e-signature
    portal (`offer-customer.html` and `esignature.css`) already ships `.signature-qr` / `.hash`; it is unchanged, and
    the `.signature` scope leaves its block as it is.
- **The QR link.** The QR image alone is the link: a 96 × 96 image inside the shipped `.signature-qr__code` anchor,
  with no visible caption and no second text link. Its `alt` is the accessible name — *Vérifier la signature de
  Sandrine Eboa (QR code)* on A, *Vérifier la signature de l'acheteur Sandrine Eboa (QR code)* on B, and a distinct
  owner alt — so the programmatic name comes from the image itself (A11Y-2); no `.visually-hidden` duplicate is
  added, and the alt is the link name rather than a duplicate of it. A signature without a QR renders no anchor, so
  there is no empty link. The focus ring is the visible focus cue.
- **Journey and risk (UX-1, UX-2).** The flow is A reads a signed offer, B relays it and reads the owner's answer;
  the audience is the journey maps' field agents on a phone (they already fear being bypassed and need the trace at a
  glance) and the two customers, whose signature is the record they can show. The maps cover the contract journey,
  not the offer flow (PRD-001 §6 is the source; §1 records this). The signature used to sit in the state panel; the
  move makes it a section of its own, so the risk points are: the proof no longer read as part of the state (the panel
  must keep the state and the section the proof), the owner's second block read as a copy (same component, server
  order, a side label), and the hash or QR overflow on a 390 px phone at 200 % zoom. States covered: the default of
  the changed pages is unchanged (A `draft`, B `to-send`); the signed states above; the no-signature states (AC-2,
  no section); the two-signer states (`accepted`, `accepted-sale`, `close-confirm`, `close-confirm-sale`,
  `sans-suite-form`, `sans-suite-form-sale`, `sans-suite`, `closed`, `closed-sale`, B `approved`); the narrow/200 %
  stack; and the no-JavaScript render (the default state is the real page, and the switcher only reveals another
  state). No new loading or error state is introduced by this delta.
- **Critique (UX-4).** `impeccable detect` ran on `offer-a.html`, `offer-b.html` and `assets/css/app.css`: the only
  findings are the standing ones — Montserrat as the brand face, the monospace `.hash` (`design-system-font`, now also
  seen on `offer-b.html` because the hashes moved there), the documented white-on-primary contrast, and the info
  list's `md` row padding. No new finding from this delta; the denser `--space-3` inset (12 px, the stated reason)
  keeps the block off its border, and the hash wraps. `impeccable shot` still has no Chrome/Chromium here, so the
  390/768/1440 px pass is a CSS/structure review plus the detector: the block is two columns from 640 px, stacks
  below it, the 96 px QR sits inside the card at 195 px with no caption to wrap, and the hash breaks anywhere; 768
  and 1440 are the same two-column card with more room. The reviewer should still glance at 390 px in a device
  emulator.
- **Assumptions.** (1) The QR image alone is the link, with the alt as its accessible name (buyer/owner wording per
  page) and no visible caption or visually hidden duplicate; a no-QR signature renders no anchor. (2) The owner's
  legal names (*Mme Ngo Bassong* on the rental, *M. Etoundi* on the sale) are synthetic samples, clearly #516: #516's
  owner data is not live today; production shows the server's `legalName` and never an owner contact. (3) The later
  states that reuse the accepted panel, `expired`, and `sans-suite` / `closed` / `closed-sale` carry the section for
  AC-1 and AC-7; if the product wants the section only on the states that showed it before, those later states keep
  their old look, but their panels must still drop the signature rows. (4) On B, `forward-error`'s sentence loses the
  approval date and time (it is in the block now). (5) A signature without a QR is a template branch
  (`qrCodeUrl != null`), not a new sample state; the e-signature portal's `offer.html` already renders that branch.
  (6) The static prototype keeps one section per state; production renders one section and one block per signature
  the server returns. (7) `DESIGN.md` is not edited here; the plan writes the component record from this note
  (AC-11). (8) AC-2's *refused* / *expired* are the **buyer's** `buyer-declined` / `buyer-expired` (nothing signed);
  the **owner's** `refused`, `refused-own` and `expired` keep the buyer's block, because the buyer did sign — the
  brief lists them among the states where a signature is shown.

**Story #520 (approved baseline)** (close at the offer's price; PRD-001 §5.9, §5.10 and §6 *Close*; AC-8..AC-11 and AC-14
matter most). The #514/#515/#516/#517/#527/#534/#543 baseline is not redesigned. This is the per-story record the
"later" closed samples did not have (MEMORY.md 2026-12-05 #517).

- **A closes the accepted offer.** `offer-a.html`'s `accepted` and `accepted-sale` already carry the *Fin de
  l'offre* zone: *Clôturer la location* / *Clôturer la vente* (`btn--outline`, the normal end) beside *Déclarer Sans
  suite* (`btn--danger`, the fall-through, #519). The accepted panel keeps only its sentence; no other action.
- **The confirmation.** `close-confirm` and `close-confirm-sale` name the offer number, the non-editable price in
  full, the listing and what the close does: **both mandates** close at the offer's price, the listing leaves the
  market and its open visits are cancelled. The submission is a server-rendered form (`GET` is the confirmation, a
  `POST` performs it; the prototype's real submit form stands for the post), never a JavaScript `confirm()`. Its busy
  render is
  `close-busy` / `close-busy-sale`, the shipped pattern (`aria-busy`, "Quelques secondes. Ne fermez pas la page.",
  a visually-hidden `role="status"`).
- **Closed.** `closed` and `closed-sale` read *Clôturée* (`neutral`: over, nothing left to do), no close, withdraw,
  *Sans suite*, edit or send action. The alert says *Location conclue* / *Vente conclue* and, in one sentence, the
  close date (*Clôturée le 22 déc. 2026.* / *Clôturée le 21 déc. 2026.*), with *Voir le mandat fermé* as its only
  action; the price and the two approval dates stay where the page already shows them, in *Conditions de l'offre*
  and the *Signature* section (story #560 removed the repetition from the alert). The *Signature* section keeps both
  proofs. The public listing reads *Loué* / *Vendu*.
- **A refused close is an outcome, not a lost action.** `close-changed` (409, the offer changed), `close-not-accepted`
  (no longer accepted) and `close-not-under-offer` (a mandate left *Sous offre*, e.g. a racing fall-through) are
  warning flashes; nothing is written and the page keeps its way forward. They are not `status-tag--error`; DESIGN.md
  reserves `error` for outcome flashes only, and a badge carries the state's word, never a failure.
- **A's closed search mandate.** `mandate-search.html`'s `closed` / `closed-sale` read *Clôturé le …* (`neutral`), the
  offer number linked to `offer-a.html?state=closed|closed-sale`, the offer price in full, the buyer's signature date,
  the owner's approval date and the close date (the samples' previous line had no approval dates). `closed-legacy`
  (AC-10) is a mandate closed before offers existed, with no `dealOfferId`: status, close date and price, no offer
  line and no dead link. `closed-offer-unavailable` is a failed offer read on a closed mandate: the mandate stays
  readable and the *Offre* section says *Offre indisponible*, never an empty list.
- **B follows, never closes.** `mandate-listing.html` gains `closed` / `closed-sale`: *Clôturé le …* (`neutral`), the
  offer number linked to `offer-b.html?state=closed|closed-sale`, the price in full, *Accord de l'acquéreur* /
  *Accord du propriétaire* and the close date, the listing off the market, no action. `offer-b.html` gains `closed` /
  `closed-sale`: the offer stays *Acceptée* (its status is still `OWNER_APPROVED`; the close is the mandates' and the
  listing's fact) with the *Location conclue* / *Vente conclue* alert, the price, both dates and no action. The
  `approved` state keeps no close action.
- **The public baseline.** `listing-public.html`'s `closed` (Loué) and `closed-sale` (Vendu) already ship: the last
  published price, no call to action, and no offer, buyer, owner or mandate data. They are the #520 closed baseline
  and are not redesigned.

**#520 states.** `offer-a.html`: `close-confirm`, `close-confirm-sale`, `close-busy`, `close-busy-sale`, `closed`,
`closed-sale`; flashes `close-changed`, `close-not-accepted`, `close-not-under-offer`; the close actions on
`accepted` / `accepted-sale`. `mandate-search.html`: `closed`, `closed-sale`, `closed-legacy`,
`closed-offer-unavailable`. `mandate-listing.html`: `closed`, `closed-sale`. `offer-b.html`: `closed`,
`closed-sale`. `listing-public.html`: `closed`, `closed-sale` (unchanged baseline). All linked from `index.html`,
marked **#520**. The default, empty, error, denied and narrow-viewport states are the baseline's.

**#520 acceptance coverage.** AC-8: `mandate-search?state=closed|closed-sale` and
`mandate-listing?state=closed|closed-sale` name the offer (linked), its price and both approval dates, with the close
date. AC-9: the rental shows its monthly price and the sale its full price, full amounts, and no page claims a payment,
a lease/sale contract or a final PDF. AC-10: `closed-legacy` shows status, close date and price with no offer line and
no link; `closed-offer-unavailable` keeps the mandate readable and shows the *Offre* section as unavailable. AC-11:
`offer-a?state=closed|closed-sale` reads *Clôturée*, keeps the frozen sheet and both signatures, and offers no close,
withdraw, *Sans suite*, edit or send action; `offer-b?state=closed|closed-sale` carries the accepted/closed outcome
with no action; the listing mandate reads closed. AC-14: a server-rendered confirmation with no JavaScript
`confirm()`, French copy, one column at 390 px, named controls, badges that carry their word, and an outcome flash for
the close and each refusal.

**#520 reuse (DS-1, DS-2).** No new component, variant, token or CSS. The close states reuse `.mandate-close` and its
in-place confirmation (the shipped danger zone, #527), `.offer-head`, `.offer-meta`, `.alert--success` /
`--warning` and `alert--flash`, `.status-tag--neutral` / `--success` / `--type`, `.review review--reference` with
`.review__term` / `.review__value`, `.mandate-panel__actions`, `btn--outline` / `--primary` / `--danger`, and the
`aria-busy` + visually-hidden `role="status"` busy pattern of `offer-form.html`'s `saving`. Dates and amounts are the
tenant formatter's sample output. Amounts are **full** on the close confirmation and on every closed-mandate
statement (a close statement, DESIGN.md *Displaying values*); the mandate pages' existing budget line keeps its short
form. No `DESIGN.md` change.

**#520 journey and risk (UX-1, UX-2).** The flow is A reopens the accepted offer after the transaction settled,
confirms the close once, and both mandates close at the offer's price; B reads the closed listing mandate and the
offer and never acts. The audience and voice are the journey maps' field agents (A fears losing the trace of what was
agreed and being bypassed after the visits; B fears a closing she did not decide and a mandate that stops making
sense) and the customers, who are not on this slice. The states the flow implies: the default accepted offer, the
rental and sale confirmations, the busy submit, the closed rental and sale, the three refused closes, the closed
search mandate (naming the offer), the legacy closed mandate (no offer line) and the failed offer read
(*indisponible*), the closed listing mandate (rental and sale), B's closed offer, the public closed baseline, the
existing `denied` view, and the 390 px single column. The risk points answered:

| Risk | Where | Design answer |
|---|---|---|
| A closes the wrong price, or thinks the price is editable | Confirmation | The offer number, the full price and the listing are in one read-only list; the sentence says the price is the accepted offer's and cannot be modified here. |
| A thinks one mandate closes | Confirmation, closed pages | Both the sentence and the list say *les deux mandats*; the closed mandate page names the same offer and close date, so the two sides reconcile. |
| The close's irreversibility is hidden in a script | Confirmation | A server-rendered confirmation asks once; no JavaScript `confirm()`, and the confirmation works without JavaScript. |
| A double-taps and the second close is refused | Busy, flashes | The busy render stops the second tap visually and announces progress; a refused close is a warning flash with the way forward and writes nothing. |
| A close races a fall-through | `close-not-under-offer` | The copy says a mandate is no longer *Sous offre* and sends A to the mandates; the page keeps the action's state readable. |
| A closed mandate hides which offer it closed on | Search and listing mandate pages | The offer number is linked, with its full price and both approval dates; the legacy state omits the line rather than showing a dead link. |
| A failed offer read breaks the mandate page | `closed-offer-unavailable` | The mandate stays readable (status, date, price) and the *Offre* section says unavailable, never an empty list. |
| B is asked to close, or reads a closed deal as still under offer | B's mandate and offer pages | B's closed mandate and `closed` offer state say *Location conclue* / *Vente conclue*, the listing is off the market, and there is no action anywhere. |
| The close claims a payment or a contract | Every #520 page | The copy records the declaration only: no payment, no lease/sale contract, no final PDF, no verified customer. |

**#520 assumptions.** (1) The sale shares the rental confirmation (already approved): `close-confirm-sale` and
`closed-sale`. (2) On B's offer page the status stays *Acceptée* (`success`): the offer is still `OWNER_APPROVED`, and
the deal-closed fact is carried by the *Location conclue* / *Vente conclue* alert, the dates and the listing, so no
second status badge is added. (3) The closed search and listing mandate samples show the buyer's and owner's approval
dates from the offer's two signatures; production reads them from the offer and formats them with `TenantFormatter`.
(4) B's sale closes use the existing B sale sample (offer 8021, Georges Nkoulou, villa 601), as the prototype's sale
matrix is a second sample, not a second full matrix (assumption j). (5) `closed-legacy` and
`closed-offer-unavailable` are A's search-mandate samples; the same template branch serves B's listing mandate, not
redrawn twice.

**#520 critique (UX-4).** `impeccable detect` ran on `offer-a.html`, `offer-b.html`, `mandate-search.html`,
`mandate-listing.html`, `listing-public.html`, `index.html` and `assets/css/app.css`: only the standing findings
(Montserrat as DESIGN.md's body face; the documented white-on-primary contrast; the info list's `md` row padding; the
monospace hash; the hub's em-dash advisory; the 13 px `.search-stats` line noted in #541). No new finding and no new
CSS. `impeccable shot` has no Chrome/Chromium
here, so the 390/1440 px look was checked by rendering the exact pages through macOS QuickLook's WebKit at 390 and
1440 px (the close confirmation, the closed offer, the closed mandates): one column at 390 px, the info list stacks
its term above its value, the danger-zone buttons are full width and stacked, the full amounts and offer numbers wrap
with no horizontal scroll, and the 1440 px view is the same column widened. 768 px is the 390 layout with more room.
The reviewer should still glance at 390 px in a device emulator and with JavaScript off.

**This slice — story #518** (an unanswered offer expires; PRD-001 §5.7 and §6 *Refuse or expire*; grooming decisions
1–9 of 2026-12-06). The #514/#515/#516/#517/#520/#527/#534/#541/#543 baseline is not redesigned. The delta adds the
owner's seven-day deadline (a date only) to the open owner states and confirms the `expired` states the #520 pass had
left as later samples.

- **The deadline.** It starts at the transmission to the owner, not at the send: seven days by default, the
  deployment's `ndopify.offer.owner.ttl-days: 7` (#515's model, not per tenant). It is a date, never a countdown or a
  reminder. An offer still with B (`with-b`, B's `to-send`) has none; an own-inventory offer that went straight to the
  owner gets it. The samples: offer OFF-2026-000042 transmitted 11 déc. 2026 → *Réponse attendue avant le 18 déc.
  2026* and *Délai dépassé le 18 déc. 2026*; the own-inventory OFF-2026-000045 transmitted 10 déc. → 17 déc.; the sale
  OFF-2026-000041 transmitted 6 déc. → 13 déc.
- **A (`offer-a.html`).** `with-owner` and `with-owner-own` add *Réponse attendue avant le* the date beside *Transmise
  au propriétaire*, in the existing info list: no new sentence, no countdown. The own-inventory panel keeps *Mon client
  refuse*; `relay-form-own` keeps the same open row under its confirmation. `expired` reads *Expirée* (`warning`),
  *Le propriétaire n'a pas répondu à temps*, *Délai dépassé le 18 déc. 2026*, *Faire une nouvelle offre* and no other
  action; its info list now also shows *Transmise au propriétaire* 11 déc. 2026, so the trace and the seven days are
  readable.
- **B (`offer-b.html`).** `with-owner`, `with-owner-sale`, `relay-form` and `relay-form-sale` add the deadline beside
  the transmission date. `expired` keeps its `warning` status and *Délai dépassé* title, *Votre propriétaire n'a pas
  répondu à temps*, *Délai dépassé le 18 déc. 2026* and no *Transmettre*; since #590 its refusal is the danger zone's
  *Mon client refuse*. It now also shows the transmission date. The relay form's panel sentence stays #516's; since
  #590 the prototype samples the form in the danger zone (`relay-form`, after the *Signature* section), and production
  renders it in the same last section from any relayable state, expired included.
- **The owner and the buyer (`offer-customer.html`).** `owner-review` and `owner-review-sale` add *Réponse attendue
  avant le* 18 / 13 décembre 2026 to the info list, next to the buyer's approval sentence; the consent box and
  *Approuver l'offre* / *Refuser l'offre* are unchanged. `expired` is the shared buyer/owner view: the `info` alert
  *Cette offre a expiré*, *Le délai est dépassé. Aucune réponse n'a été enregistrée.*, *Contactez votre agent si vous
  souhaitez reprendre l'offre*, no action. It shows no offer header or sheet, so no buyer or owner identity, contact or
  term crosses sides.
- **The threads.** `mandate-listing.html` (`offers`, and the #534 thread samples): the *Chez le propriétaire* row
  (Georges Nkoulou, offer 48) reads *réponse attendue avant le 18 déc. 2026*; the expired row (Ariane Tchouta, offer
  50) keeps *Expirée* (`warning`), *délai dépassé le 15 déc. 2026* and opens `offer-b.html?state=expired`.
  `mandate-search.html` (`offers`): the default thread gains the owner-expired *OFF-2026-000040 · 205K FCFA / mois*
  (*Expirée*, `warning`, *Délai dépassé le 8 déc. 2026*, annonce 2975), and the accepted match card (match 2975) keeps
  the offer number and the badge and shows *Faire une offre* again. The buyer-stage expiry (`offers-expired`, #515) is
  untouched and never appears on B's side (AC-9).
- **No new component, token or CSS.** The deadline is a `review review--reference` row on the pages and a
  `.offer-row__facts` line on the threads; the states reuse
  `alert--warning` / `alert--info`, `status-tag--warning`, `.mandate-panel`, `.offer-row`, `.match__offer*`,
  `btn--primary` / `btn--danger` and the shipped info-list spacing. No new hex, size, radius or breakpoint, and
  `app.css` is unchanged.

**#518 states.** `offer-a.html`: `with-owner`, `with-owner-own`, `relay-form-own`, `expired`. `offer-b.html`:
`with-owner`, `with-owner-sale`, `relay-form`, `relay-form-sale`, `expired`. `offer-customer.html`: `owner-review`,
`owner-review-sale`, `expired`. `mandate-listing.html`: the `offers` thread's with-owner and expired rows (and the
#534 samples that repeat the thread). `mandate-search.html`: the `offers` thread's owner-expired row and match 2975.
All are linked from `index.html`, marked **#518**. The default, empty, error, denied and narrow-viewport states are the
baseline's.

**#518 journey and risk (UX-1, UX-2).** The flow is A sends the buyer-signed offer to B, B transmits it to the owner,
the owner has seven days to answer, and past the deadline A, B and the customer's link read the expiry; B may still
relay a refusal he heard, and A makes a new offer from the same match, signed again by the buyer. The audience and
voice are the journey maps' field agents (A fears a silent stall and losing the trace of what is agreed; B fears
carrying the owner's answer with no record) and the two customers (the owner fears a deadline she never saw; the buyer
fears a decision taken for him). Neither map covers the offer flow — PRD-001 §6 is the source, and §1 records this.
The states the flow implies (UX-2) are the open owner state (`with-owner`, `owner-review`), the expired state on A, B
and the customer's link, the own-inventory open state, the sale open state, the relay after the expiry, the threads'
closed rows and the freed match card, the narrow one-column viewport and the no-JavaScript render.

The risk points this slice answers:

| Risk | Where | Design answer |
|---|---|---|
| A does not know the owner's deadline | A's and B's open pages, the owner's review | The date sits in the info list, beside the transmission date; the same date on the three pages, never a countdown. |
| The owner decides after the deadline | Customer `expired` | No approve, refuse or sign action; the info alert says the delay passed and nothing was recorded, with the way back to the agent. |
| B thinks the expired offer still needs a transmission | B `expired` | No *Transmettre*; only the danger zone's *Mon client refuse* (#590), the relay he heard. |
| B's expired offer is mistaken for the buyer's missed deadline | Threads, B's page | The owner-expired row shows the deadline and the buyer; the buyer-stage expiry stays on A's side (#515, AC-9). |
| A loses the property after the expiry | Match card | The expired offer keeps its number and badge; *Faire une offre* returns on the accepted match. |
| The expired customer page leaks the other side | Customer `expired` | No offer header or sheet: no owner or buyer identity, contact or term; only the state and the way back. |

**#518 assumptions.** (1) The dates are the tenant formatter's sample output and the seven days are
`ndopify.offer.owner.ttl-days`. (2) The `relay-form*` samples keep the open deadline row so the confirmation view
shows the same trace; since #590 production renders the confirmation in the danger zone, reached from any relayable
state (expired included). (3) The customer `expired` state is
shared by the buyer and the owner and carries no date (AC-4's copy has none). (4) The default `mandate-search` thread
gains a fourth historical offer (OFF-2026-000040, annonce 2975) and its accepted match card, so AC-2's thread row and
freed card are visible in the no-JavaScript default; the other states keep their own threads. (5) The owner's
post-relay refusal view is the shipped `owner-refused` template (with `relayedBy`), not redrawn here; this slice adds
the pre-relay expired state. (6) The buyer-stage expiry (#515) is unchanged and is not shown on B's side (AC-9).

**#518 critique (UX-4).** `impeccable detect` ran on `offer-a.html`, `offer-b.html`, `offer-customer.html`,
`mandate-listing.html`, `mandate-search.html`, `index.html` and `assets/css/app.css`: only the standing findings —
Montserrat (DESIGN.md's body face), the documented white-on-primary contrast, the info list's `md` row padding, the
monospace hash (`design-system-font`), the 13 px `.search-stats` line and the hub's em-dash advisory. No new finding
and no new CSS. `impeccable shot` still has no Chrome/Chromium here, so the 390/768/1440 px pass is a CSS/structure
review plus macOS QuickLook WebKit renders of the changed pages in fixed-width frames: at 390 px the info list stacks
its term above the value, *Réponse attendue avant le 18 déc. 2026* wraps inside the value column, the thread rows and
the match cards are one column, and the alert's action keeps its 44 px target without overflowing; 768 px is the same
column widened; 1440 px is the same wide column (QuickLook's square thumbnail is not a full-page 1440 px capture). The
reviewer should still glance at 390 px in a device emulator and with JavaScript off.


**This slice — story #519** (a fall-through returns both mandates; PRD-001 §5.8 and §6 *Fall through*). The
#514/#515/#516/#517/#520/#527/#534/#543 baseline is not redesigned. The `sans-suite`, `sans-suite-form` and
`sans-suite-form-sale` samples already existed as "later"; this slice owns them and adds the server-rendered POST, the
validation and busy states, and the *Précisions* row. The delta:

- **A declares Sans suite.** `offer-a.html`'s `accepted` and `accepted-sale` keep « Fin de l'offre »: *Clôturer la
  location* / *Clôturer la vente* (`btn--outline`, #520) beside *Déclarer Sans suite* (`btn--danger`). *Déclarer
  Sans suite* opens `sans-suite-form` / `sans-suite-form-sale`, a server-rendered `POST` (`method="post"`, the
  *Déclarer Sans suite* submit) with the four reasons — *Le financement de l'acheteur est refusé*
  (`FINANCING_DECLINED`), *Le client renonce* (`BUYER_WITHDRAWS`), *Le bien n'est plus disponible*
  (`PROPERTY_UNAVAILABLE`), *Autre* (`OTHER`) — and the optional *Précisions* (`maxlength="1000"`, counter). *Retour*
  keeps the accepted page; no JavaScript `confirm()`.
- **Validation (AC-11).** `sans-suite-form-error` (no reason) and `sans-suite-form-too-long` (*Précisions* over
  1 000) re-render the confirmation with an `alert--error` summary linking the field, `.field__error` beside the
  group or the textarea, `aria-invalid`, the chosen reason and the typed *Précisions* kept.
- **Busy.** `sans-suite-busy` / `sans-suite-busy-sale` reuse the #520 `aria-busy` + visually-hidden `role="status"`
  pattern while the POST is in flight.
- **The result.** `sans-suite` reads *Sans suite* (`warning`: A may re-offer), the declaration date, the reason and
  the *Précisions* when present; the offer keeps its frozen sheet, its documents and its two signatures (*Signature*
  section); only *Faire une nouvelle offre*. The rental sample; the sale reuses the template.
- **The search mandate.** `mandate-search.html?state=fall-through`: *Actif* again (no *Sous offre*), the *Offres*
  thread's accepted row reads *Sans suite* with the declaration date and reason, and the accepted match's card shows
  the same offer number, *Sans suite* and *Faire une offre*; the competitor closed by the acceptance stays *Refusée*.
- **The listing mandate.** `mandate-listing.html?state=fall-through`: *Actif* again, no *Sous offre* banner and no
  action; the *Offres reçues* row reads *Sans suite* with the declaration date and reason; the competitor stays
  *Refusée*.
- **B's offer.** `offer-b.html?state=sans-suite`: *Sans suite* (`neutral`: over for B, nothing to do), the
  declaration date, the reason and the *Précisions*; the frozen sheet and both signatures stay; no transmit, relay or
  close action.
- **Public listing.** `listing-public.html?state=published` is the fall-through's public state and is unchanged: no
  *Sous offre*, the published price, conditions, photos and visit action (AC-6). No new sample.
- **No notification.** No e-mail is sent; the accepted offer keeps its accepted status and both signatures; the
  customers' e-signature link is unchanged (customer pages are out of this slice).

**#519 states.** `offer-a.html`: `sans-suite`, `sans-suite-form`, `sans-suite-form-sale`, `sans-suite-form-error`,
`sans-suite-form-too-long`, `sans-suite-busy`, `sans-suite-busy-sale`; the *Déclarer Sans suite* action on
`accepted` / `accepted-sale`. `mandate-search.html`: `fall-through`. `mandate-listing.html`: `fall-through`.
`offer-b.html`: `sans-suite`. `listing-public.html`: `published` (unchanged baseline). All linked from `index.html`,
marked **#519**. The default, empty, error, denied and narrow-viewport states are the baseline's.

**#519 coverage.** Default: A's `accepted` / `accepted-sale` with the *Fin de l'offre* zone, B's `approved`. Success:
`mandate-search` / `mandate-listing` / `offer-b` `sans-suite` and the `sans-suite` flash. Loading: `sans-suite-busy` /
`sans-suite-busy-sale`. Error: `sans-suite-form-error` (reason missing) and `sans-suite-form-too-long` (over 1 000),
answers kept, nothing written. Denied: the baseline's `denied` view on `offer-a.html`. Partial: the *Précisions* is
optional — `sans-suite` shows the row in the sample, and the same template omits it when empty. Empty: the baseline's
`empty` / `unavailable`; no new empty list. Mobile: one column at 390 px; the choice group stacks, the fields and the
danger-zone actions are full width, the reason and *Précisions* rows stack in the info list. Non-JS: every state is
pre-rendered and the confirmation is a server-rendered form; the switcher only reveals a state.

**#519 reuse (DS-1, DS-2).** No new component, variant, token or CSS. The states reuse `.mandate-close` and its
in-place form (the shipped danger zone, #527), `.offer-head`, `.offer-meta`, `alert--warning` / `--info` /
`--error`, `alert--flash`, `status-tag--warning` on A (re-offerable) and `status-tag--neutral` on B (over, nothing to
do), `.review review--reference` with `.review__term` / `.review__value`, `.offer-row` and `.match__offer-box`,
`mandate-panel__actions`, `btn--outline` / `--danger` / `--primary` / `--secondary`, the `.choices` / `.choice` group,
`.field`, `.input--textarea`, `.field__hint`, `.field__counter`, `.field__error`, `.form__actions`, the shipped
`.signature` / `.signature-qr` block, and the `aria-busy` + visually-hidden `role="status"` busy pattern. Dates and
amounts are the tenant formatter's sample output.

**#519 journey and risk (UX-1, UX-2).** The flow is A reopens the accepted offer after the deal collapses, records
*Sans suite* with a reason, both mandates return to approved, the listing loses *Sous offre*, and A may re-offer from
the same accepted match; B reads the ended offer and does nothing. The audience and voice are the journey maps' field
agents: A fears a temporary collapse being recorded as a close, or an unexplained end he cannot show his client;
B fears the *Sous offre* she announced to her owner flipping silently, and being asked to act on a deal she did not
end. The states the flow implies are the default accepted offer, the confirmation, the busy submit, the two
validation failures, the result with and without *Précisions*, A's reopened mandate and match card, B's reopened
listing and received offer, the public published listing, and the 390 px single column. The risk points answered:

| Risk | Where | Design answer |
|---|---|---|
| A thinks the fall-through closes the deal | Confirmation, result | The sentence says both mandates *redeviendront actifs* and the listing drops *Sous offre*; the result names the declaration and its reason, and offers *Faire une nouvelle offre*. |
| A records an end he cannot explain | Confirmation, result, B, thread | The four reasons are required; the optional *Précisions* is kept and shown on every read (A's result, A's thread, B's thread and B's offer page). |
| A cannot offer again from the same property | Result, match card | *Faire une nouvelle offre* on the result; the accepted match's card shows the ended offer and *Faire une offre* again. |
| B is asked to act on a deal she did not end | B's page, B's thread | No transmit, relay or close action anywhere; the copy says no action is expected; the badge is `neutral`. |
| B's owner learns of the reversal by chance | B's listing page | The *Sous offre* banner is gone and the row reads *Sans suite* with the date and reason. |
| The public page keeps *Sous offre* | Public listing | `published` is the state, unchanged: no badge, no note, the visit action kept. |
| A closed competitor reopens | Threads | The competitor closed by the acceptance stays *Refusée*. |

**#519 critique (UX-4).** `impeccable detect` ran on `offer-a.html`, `offer-b.html`, `mandate-search.html`,
`mandate-listing.html`, `index.html` and `assets/css/app.css`: only the standing findings — Montserrat as DESIGN.md's
body face; the documented white-on-primary contrast; the info list's `md` row padding; the monospace hash; the hub's
em-dash advisory. No new finding and no new CSS. `impeccable shot` has no Chrome/Chromium here (as in #515/#517/#541),
so the 390/768/1440 pass is a CSS/structure review: the confirmation is one column, the choice group and the fields
stack, the danger-zone buttons are full width, the reason and *Précisions* rows stack, and the offer numbers wrap. The
reviewer should still glance at 390 px in a device emulator and with JavaScript off.

**#519 assumptions.** (1) *Sans suite* is `warning` on A's side (A may re-offer) and `neutral` on B's (nothing left to
do), the two-tone rule DESIGN.md states for an expired match versus an expired visit. (2) The result sample carries
*Précisions*; when absent, the row is omitted, not left empty. (3) The confirmation is a `POST` form; the prototype's
submit stands for the production post. The over-1 000 sample keeps a crafted value (1 168 characters) so the field
error is visible; the server still checks a crafted post. (4) The sale has its confirmation (`sans-suite-form-sale`) and busy render
(`sans-suite-busy-sale`); its success reuses the rental `sans-suite` result sample, as the sale matrix is not a second
full matrix (assumption j). (5) The declaration date is the server's, tenant-formatted; the
sample says 20 déc. 2026. (6) A's thread row and match card keep the same offer number and link to the same
`sans-suite` result. (7) The search mandate's activity line (#534) is not redrawn here; the sample is the post-#534
baseline. (8) No e-mail or notification, and the buyer's/owner's e-signature pages are out of this slice. (9) No admin
view exists in the prototype (the baseline records none); B's `sans-suite` page is the sample for any reader who is not
A, and it has no action.

**This slice — story #550** (the home lists the mandates under offer in *Mes mandats*; PRD-001 §6, 2026-12-06). The
#534 cards are the baseline and are not redesigned: the `under-offer` state is the same card anatomy, one status badge
per card and two card behaviours.

- **The state.** `mandates.html?state=under-offer` lists, after two *Actif* cards (Yannick Mballa, a search; Emmanuel
  Tchoua, a listing), a SEARCH mandate under offer (Sandrine Eboa, mandate 204) with the *Sous offre* tag, a search
  card's facts and **no** `[data-search-stats]` line, then a LISTING mandate under offer (Mme Ngo Bassong, mandate 203)
  with the same tag, a listing card's facts, its `[data-listing-line]` (*Annonce* + *Publiée*) and its
  `[data-listing-stats]` line (« 2 personnes intéressées · 3 visites · 3 offres »). Both open the mandate page
  (`mandate-search.html?state=under-offer`, `mandate-listing.html?state=under-offer`).
- **The rank (AC-3).** The under-offer cards come after every *Actif* card, so a newer under-offer card still comes
  after an older *Actif* one; the sample puts two *Actif* cards first to show it. The card shows no date, so the order
  is the rank.
- **Unchanged (AC-6).** The `cards` default and `stats-unavailable` keep their cards, lines and statuses. A listing
  under offer is still PUBLISHED: its listing line reads *Publiée* (the existing sub-line, not a new listing status)
  and its activity line is the #534 one. The tag is `status-tag--success`, as on `mandate-search.html?state=under-offer`
  and `mandate-listing.html?state=under-offer`.
- **No new component, token or CSS.** No new hex, size, radius or spacing; `app.css` is unchanged.

**#550 states.** `mandates.html`: `under-offer`; the default `cards` and `stats-unavailable` are unchanged. Linked from
`index.html`, marked **#550**.

**#550 journey and risk (UX-1, UX-2).** A scans *Mes mandats* on a phone between visits; the risk is a mandate under
offer that looks like the others and gets no follow-up, or a search under offer whose activity line suggests matching is
still the next step. The *Sous offre* badge names the state at a glance; the listing card keeps its announcement and
activity, and a search under offer drops the search line (production keeps `MatchRules.matched` = APPROVED only) so the
card never claims matching is still the work. States covered: default (`cards`), under offer (search and listing), and
the unchanged `stats-unavailable`; the page has no empty, loading, error or denied state of its own (the baseline's).

**#550 reuse (DS-1, DS-2).** No new component, variant, token or CSS. The cards reuse `.mandate-card`,
`.assignment__head` / `__facts`, `.mandate-title*`, `.mandate-card__link`, `.mandate-card__listing`, `.listing-stats`
and `.status-tag--success` / `--type`, with the shipped icons and DESIGN.md's list-card content order (title link,
facts, status badge, the listing sub-line).

**#550 critique (UX-4).** `impeccable detect` ran on `mandates.html`, `index.html` and `assets/css/app.css`: only the
standing findings — Montserrat (DESIGN.md's body face), the info list's `md` row padding, the shipped monospace hash
(`design-system-font`), the 13 px `.search-stats` line under 360 px (`design-system-font-size`) and the hub's em-dash
advisory. No new finding and no new CSS. `impeccable shot` has no Chrome/Chromium here (as in #515/#518/#519), so the
390/768/1440 px pass is a CSS/structure review: one column, the card facts stack below 640 px, the badge keeps its word,
and the listing line and its activity wrap inside the card; 768 and 1440 px widen the same column. No horizontal
overflow. The reviewer should still glance at 390 px in a device emulator and with JavaScript off.

**#550 assumptions.** (1) The under-offer cards use the existing mandate samples (204 search, 203 listing), while the
two *Actif* cards above them are other existing samples (209, 211): one mandate cannot be both. (2) The rank is the card
order; no date is shown, so the sample demonstrates *Sous offre* after *Actif* without showing acceptance recency. (3)
A search under offer shows no activity line at all, not a line without its offer segment, because production keeps
`MatchRules.matched` = APPROVED only (AC-5). (4) One status badge per card: *Sous offre* is the card's status; the
listing's *Publiée* stays the existing sub-line.
**This slice — story #552** (the buyer's signature forwards the offer to B; PRD-001 §5.4, §5.5, §6 *Relay*, §7 and
decisions 9, 11, 12; grooming decisions of 2026-12-06). The #514/#515/#516/#517/#518/#519/#520/#527/#534/#541/#543
baseline is not redesigned. The delta moves the A→B handoff into the signature and makes the manual send the failure
path only:

- **The signature forwards.** A opens the offer after the buyer signed and finds *Chez l'agent du bien* (`with-b`); the
  forward is no longer a manual step. On A's own listing the same signature gives `with-b-own`, whose panel says A is
  also the listing's agent and whose only action is *Ouvrir l'offre reçue* → `offer-b.html?state=to-send-own`; A
  transmits to the owner from that received page, as any B. The old `signed-own` state is gone, and the withdrawal
  closes when the offer is transmitted to the owner (not at the signature).
- **The fallback is the only buyer-signed state.** `signed-515` is gone: a buyer-signed offer either forwarded or is in
  the fallback. `signed`, `signed-listing`, `signed-unpublished` and `signed-generic` each keep the buyer's *Signature*
  section, *Retirer l'offre* in the danger zone and the primary *Envoyer à l'agent du bien*. The panel's sentence names
  the failed check: *L'envoi automatique n'a pas eu lieu : le mandat de recherche n'est plus actif.* / *… le mandat de
  l'annonce n'est plus actif.* / *… l'annonce n° 3012 n'est plus publiée.* The generic sample (a pre-existing
  `BUYER_SIGNED` offer whose checks now pass) says only *L'envoi automatique n'a pas eu lieu.* — no false reason.
  *Transmettre au propriétaire* never appears on these states.
- **Withdrawal moves to `WITH_AGENT`.** `with-b` gains *Retirer l'offre* in its danger zone (confirmation
  `withdraw-form-with-b`, back to `with-b`); `with-b-own` uses `withdraw-form-own`, back to `with-b-own`. `with-owner`
  and the later states have none. The `withdrawn` sample now carries the transmission date as well as the withdrawal
  date, so a withdrawal from `WITH_AGENT` reads *Retirée* with its date and no offer action (*Faire une nouvelle offre*
  stays, as the baseline next step).
- **B's received set starts at `WITH_AGENT`.** `mandate-listing`'s default panel, rows and empty copy say an offer
  arrives when the buyer's agent forwards it, not when the buyer approves; there is no buyer-signed row. A withdrawn
  offer leaves the thread. `offer-b`'s `to-send` panel says the buyer's agent forwarded the signed offer. The own
  inventory adds `to-send-own`, the same B page on offer 000045.
- **The thread follows.** `mandate-search`'s `offers-signed` row and `#match-9008-signed` card now read *Chez l'agent du
  bien* (`info`) and open `with-b`; the thread's withdrawn row already covers the new maximum.

**#552 states.** `offer-a.html`: `signed`, `signed-listing`, `signed-unpublished`, `signed-generic`, `with-b`,
`with-b-own`, `withdraw-form-with-b`, `withdraw-form-own`; `withdraw-form-signed` now returns to `signed`.
`offer-b.html`: `to-send-own`. `mandate-listing.html`: `offers`, `empty`, `stats`, `stats-one`, `stats-zero`,
`stats-unavailable` (copy only). `mandate-search.html`: `offers-signed` (row and card). All are linked from
`index.html`, marked **#552**. The default, empty, error, denied and narrow-viewport states are the baseline's.

**#552 journey and risk (UX-1, UX-2).** The flow is the buyer signs on the e-signature portal; the offer moves to B in
the same transaction; A reads *Chez l'agent du bien* (or the fallback with its reason) and B transmits to the owner. The
audience and voice are the journey maps' field agents: A fears a stall caused by a click he forgets, and a signature
that silently disappears; B fears seeing an offer before the buyer's agent has endorsed it, or being dragged into A's
side. The states the flow implies are the automatic success (A `with-b` / B `to-send`), the own-inventory success
(`with-b-own` / `to-send-own`), the four fallback reasons, the withdrawal from `WITH_AGENT`, B's empty thread, the
failed read and the baseline denied views, and the 390/768/1440 px single column. The risk points answered:

| Risk | Where | Design answer |
|---|---|---|
| A forgets to forward and the offer stalls | A `with-b` | The signature forwards; A lands on *Chez l'agent du bien*, and B's thread already shows it. |
| A sends a dead offer and cannot see why | A `signed*` | The panel names the failed check; *Envoyer à l'agent du bien* is the fallback, never *Transmettre au propriétaire*. |
| A pre-existing signed offer gets a false reason | A `signed-generic` | The generic sentence says only that the automatic forward did not happen. |
| A's own listing looks like a separate flow | A `with-b-own` | The panel says A is also the listing's agent and sends him to the received page; no *Transmettre* on A's page. |
| A withdraws after B has it | A `with-b` / `with-b-own` | *Retirer l'offre* is in the danger zone with its confirmation; it is absent from `with-owner` onward. |
| B sees an offer before A endorsed it | B `to-send`, `mandate-listing` | No buyer-signed state or row; the page says the buyer's agent forwarded it; a withdrawn offer leaves the thread. |
| B reads a withdrawn offer as still actionable | B `mandate-listing` | The row is gone; the empty copy says when an offer appears. |

**#552 reuse (DS-1, DS-2).** No new component, variant, token or CSS. The states reuse `.offer-head`, `.offer-meta`,
`.mandate-panel` and its actions, `alert--warning` / `alert--info`, `status-tag--warning` / `--info`,
`.review review--reference` (dates), the shipped `.signature` / `.signature-qr` block, `.mandate-close` and its
`.mandate-close__form`, `btn--primary` / `--outline` / `--danger`, and the `.offer-row` / `.match__offer-*` thread
pieces. The only new thing is copy and four state IDs; `app.css` is unchanged.

**#552 assumptions and questions.** (1) The failed-check wording is the designer's, for approval: the three named
sentences and the generic one are above. (2) The own-inventory link is a primary button *Ouvrir l'offre reçue* in the
panel, next to the panel sentence, and opens the received page's own sample `to-send-own` (same template as `to-send`;
the shared `to-send` sample is listing 3012, not A's 4025). (3) `with-owner-own`, `relay-form-own` and `refused-own` stay
as the post-transmit own-inventory samples; only the pre-transmit `signed-own` is gone. (4) The withdrawal sample shows
a `WITH_AGENT` withdrawal (sent 9 déc., transmitted 10 déc., withdrawn 11 déc.); production omits the transmission row
when the offer was withdrawn earlier. (5) B's empty copy is *Aucune offre reçue. Quand l'agent de l'acheteur transmet
une offre signée par son client, elle apparaît ici, prête à être transmise à votre propriétaire.* (6) `signed-515` is
removed rather than reworded: with the automatic forward it has no reachable state; the fallback `signed` carries the
buyer's signature. (7) The prototype's `signed` fallback's *Envoyer à l'agent du bien* still walks to the success
sample `with-b`; production re-checks the forward's rules and can refuse with today's error codes.

**#552 critique (UX-4).** `impeccable detect` ran on `offer-a.html`, `offer-b.html`, `mandate-listing.html`,
`mandate-search.html`, `index.html` and `assets/css/app.css`: only the standing findings — Montserrat as DESIGN.md's
body face, the documented white-on-primary contrast, the info list's `md` row padding, the monospace hash, the hub's
em-dash advisory and the 13 px `.search-stats` line. No new finding and no new CSS. The heuristic pass is strong on
status visibility (the badge and the panel sentence name the state), match with the agents' language (buyer's agent,
listing agent, owner), consistency (the shipped panel and danger zone) and recognition over recall (the failed check is
in the panel); it is weaker on minimalism only because the state repeats in the badge and the panel, each in its own
reading position. `impeccable shot` still has no Chrome/Chromium it can drive, so the 390/768/1440 px pass used the
cached Playwright Chromium headless shell on `signed`, `with-b`, `with-b-own`, `to-send-own` and the empty listing
thread: at 390 px the panels are one column, the primary and danger-zone buttons stack full width, the review rows put
their term above the value, and the long sentences wrap; at 768 px the same column widens; at 1440 px the same column
sits in the wide page. No horizontal scroll, and every state is pre-rendered so it works with JavaScript off.

**This slice — story #555** (the Espace agent lists its received and sent offers; PRD-001 §6 and §7, 2026-12-06).
This records the approved v2 Espace agent in the PRD prototype's shell; it does not redesign it. The look is
`modules/ndopify-partner-central/src/main/html/v2/index.html` (the home intro counts, the *Offres* section and the
offer-row template), `home.css` (`.home-intro__counts`, `.home-offers`, the `.offer-row` card), `offers.css`
(`.offer-row__*` anatomy) and `partner-central.js` (`homeOffers`, `receivedRank`/`sentRank`, `homeOfferFacts`/
`homeOfferContext`, `offerTag`). The delta:

- **The screen (`agent-home.html`, screen 11).** A new section after *Mandats proposés* and before *Visites*, headed
  *Offres*, with the approved intro *Les négociations en cours, reçues et envoyées. Les offres terminées restent sur
  la fiche de leur mandat.*, and the triage header's count *N offres à suivre* (*1 offre à suivre*), linked to the
  section, hidden when nothing runs. The other triage counts (mandates, visits) are unchanged and are not drawn on
  this screen.
- **Two groups, live only.** *Reçues*: another agent's buyer on the agent's listings — `WITH_AGENT` (*À transmettre*,
  `warning`: the agent forwards it), `WITH_OWNER` (*Attente du propriétaire*, `info`), `OWNER_APPROVED` (*Acceptée*,
  `success`, *sous offre*) — ranked `WITH_AGENT`, `WITH_OWNER`, `OWNER_APPROVED`, then most recent. The own-inventory
  offers never enter this group. *Envoyées*: the agent's own live offers — `DRAFT` (*Brouillon*, `info`), an
  own-inventory `BUYER_SIGNED` (*À transmettre*, `warning`), `OWNER_APPROVED` (*Acceptée*, `success`), then the rest
  (`WITH_OWNER` *Chez le propriétaire*, `AWAITING_BUYER` *Attente client*, `info`), most recent first. The labels are
  the approved ones; the tones follow the v2 `OFFER_TAGS` / `offerTag` (*Brouillon* and *Attente client* `info`,
  *À transmettre* `warning`, *Chez le propriétaire* (sent) and *Attente du propriétaire* (received) `info`,
  *Acceptée* `success`); a sent `WITH_AGENT` would read
  *Chez l'agent du bien* (`info`), which no sample needs. The offer pages keep their #514/#515 tones. An ended
  offer (`BUYER_REFUSED`, `OWNER_REFUSED`, `WITHDRAWN`, `EXPIRED`, `CLOSED_BY_ACCEPTANCE`, an `AWAITING_BUYER` past
  its deadline) never appears: it stays on its mandate.
- **The card.** The visit card's bordered box (the shipped `.offer-row`: `--color-surface`, `--color-border`, square
  corners, `--space-3` inset), the title link `Offre n° … · 235K FCFA / mois` (short amounts, `&nbsp;` before the
  currency as the samples already do), the status pill with its word, one date line (*accord de l'acheteur le
  10 déc. 2026*, *réponse attendue avant le 18 déc. 2026*, *acceptée le 13 déc. 2026 · sous offre*, *à envoyer à
  votre client · brouillon du 9 déc. 2026*, *envoyée au client le 9 déc. 2026*), then `buyer · property type ·
  neighbourhood`. No terms, document or contact detail. The link opens the offer page (`offer-a.html` for a sent
  offer, `offer-b.html` for a received one).
- **Empty and unavailable.** Empty: the section is not rendered at all and the count is hidden; the prototype adds a
  review note where it would have been. Unavailable: the section stays with the error alert *Les offres sont
  indisponibles pour le moment. Rechargez la page.* and no group; the count is hidden — a failed read is neither an
  empty list nor a zero.
- **States.** `agent-home.html`: `default` (both groups, 8 offers), `received` (Reçues only, 3), `sent` (Envoyées
  only, 5), `empty`, `unavailable`. The offer pages linked from the cards are the state samples of
  OFF-2026-000042 (A and B); each card's number and amount are its own live sample. All are linked from `index.html`,
  marked **#555**.

**#555 journey and risk (UX-1, UX-2).** The flow is the agent opens the Espace agent between visits and sees, on one
screen, the negotiations to move (forward a received offer, follow the owner's answer, send a draft, transmit an
own-inventory signature) and the accepted ones *sous offre*. The audience and voice are the journey maps' field
agents on a phone (WhatsApp, irregular days), whose core fear is being bypassed: the home must make the live
negotiations scannable at a glance and never present an ended offer as actionable. The states the flow implies are
the default (both groups), each group alone, the empty home (no section), the failed read (error, not zero), and the
390 px single column. The risk points answered: an ended offer looking live (it is not rendered; its mandate keeps
it), a count promising offers the failed read did not return (the count is hidden on error), a received offer looking
like a sent one (the group headings, the labels and the context line separate them), and the accepted deal being lost
among the rest (rank 2 in both groups, *sous offre* in its date line).

**#555 reuse (DS-1, DS-2).** No new component, variant or token. The section is `.home-section`; the groups are
`.home-offers` with `.home-offers__title`; the cards are the shipped `.offer-list` / `.offer-row` /
`.offer-row__head` / `.offer-row__title` / `.offer-row__facts` / `.offer-row__context` (the #535 bordered card); the
pills are `.status-tag--warning` / `--info` / `--success`; the count is the approved `.home-intro__counts` of
`home.css`, reproduced in `app.css` with its tokens; the intro is the approved copy; the error is `.alert--error`.
`app.css` adds only the `.home-intro__date` / `.home-intro__counts` rules, the smaller home section heading (a
page-level `.home-offers-section` hook on the `.home-section`, so the other prototype pages keep their heading), the
`.home-offers` group rhythm and heading, and the home card's `--space-3` inset. No new hex, size, radius or spacing
value; no `DESIGN.md` change.

**#555 critique (UX-4).** `impeccable detect` ran on `agent-home.html`, `index.html` and `assets/css/app.css`: only
the standing findings — Montserrat (DESIGN.md's body face), the documented white-on-primary contrast, the info
list's `md` row padding, the monospace hash, the hub's em-dash advisory, and the 13 px `.search-stats` line. No new
finding. `impeccable shot` still has no Chrome/Chromium here, so the 390/768/1440 px pass used macOS QuickLook's
WebKit: the page at 1440 px, and the same page in fixed 390 px and 768 px iframes. At 390 px the card head wraps the
title and moves the pill to its own line, the facts and context lines wrap, and the count pill stays one line; at
768 px the title and pill share one line; at 1440 px the column widens. No horizontal scroll. Without JavaScript the
default is the complete page (the switcher only reveals another state), and the empty / unavailable states are
pre-rendered the same way.

**#555 assumptions.** (1) The received and sent samples are two different offer sets; the same offer never appears in
both groups. (2) The offer pages linked from the home are the state samples of OFF-2026-000042 (A and B); a card's
number and amount are its own sample, as the mandate threads already do. (3) The singular *1 offre à suivre* is a
copy rule; no static state samples a single offer (the default shows 8, `received` 3, `sent` 5). (4) The `received`
and `sent` states are review isolations; production renders one section with both groups and sets the count to their
total. (5) The other triage counts are unchanged and out of this screen's scope.

**This slice — story #557** (the search mandate's *Suivi des biens* follows the properties by whose turn it is;
PRD-001 §5.10 and §6, 2026-12-06). The #514/#515/#516/#517/#518/#519/#520/#534/#543/#550/#552/#555 baseline is not
redesigned: the page's header, tags, outcome flash and closed states stay; the match list becomes the single
follow-up. The delta:

- **One section, renamed.** The search mandate drops its separate *Offres* thread; the match list is *Suivi des
  biens* (the anchor stays `matches-title` and the `data-matches-section` hook stays). The listing mandate's
  *Offres reçues* is untouched by this slice; #596 rebuilds it as *Propositions et visites* on the same cards.
  The draft-deletion flash moves into *Suivi des biens*.
- **Groups.** The cards are grouped, in order: *Nouveaux · Retenus*, *À confirmer*, *À faire*, *En attente*,
  *Sous offre*. The story's grouping table is evaluated per card, first match wins; a requested visit leads
  *À confirmer* even when an offer waits on someone else, and keeps its offer line. Refused and dismissed matches
  stay out of the groups and are counted in the existing small lines. Within a group: requested visits by soonest
  expiry, confirmed visits soonest first, every other card best score first.
- **Summary, no paragraph.** The old explanatory paragraph is replaced by one line of counts per non-empty group, in
  that order; the group headings carry only the label. A group with no card renders no heading and no count.
- **The card.** Each accepted match keeps one primary state, its visit line and its offer line. The offer line is two
  rows: the linked number with the badge, then the compact price (`235K FCFA / mois` for a rental) with the relevant
  date in the tenant's format. The date is the deadline for *Attente client*, the owner's answer date for
  *Acceptée*/*Refusée*, the closure date for *Fermée par l'acceptation de l'offre*, and the offer's last change
  otherwise. A match with no offer shows *Aucune offre* and *Faire une offre*; an open offer hides the action; a
  closed re-offerable offer shows the line and the action again; an accepted or competing-closed offer shows none.
- **The narrow wrap.** On a card narrower than 640 px the *Faire une offre* action sits on its own line under the
  offer line, right-aligned; at 640 px and wider it stays on the offer line, right-aligned. `app.css` implements it
  with a container query on `.match__offer` (the card's own width, not the viewport's); the production port mirrors
  it.
- **No shortlist.** The prototype's *Retenir* action, *Envoyer les N biens retenus* button and shortlist behaviour
  are not on this page. A `SHORTLISTED` match is displayed in *Nouveaux · Retenus*; sending stays individual.

**#557 states.** `mandate-search.html`: `tracking` (default; the five groups, a new match, a retained match, a
requested visit with a waiting offer, a draft, a re-offerable refused offer, a match with no offer, an offer with the
owner, an accepted offer), `under-offer` (the accepted offer last, no *Faire une offre* anywhere), `empty`,
`unavailable`, `visits-unavailable` (cards without visit lines and the visits alert), `offers-unavailable` (cards
without offer lines and the offers alert, never an empty state), `unsigned` (the locked view: the mandate awaits the
client's signature, no section), `closed`, `closed-sale` (the #520 baseline, the section absent), plus the unchanged
#520 `closed-legacy` and `closed-offer-unavailable`. All are linked from `index.html`; the new states are marked
**#557**, `unsigned` is the baseline's locked view, and the #520 closed states stay marked #520. The old `offers*`,
`stats*` and `fall-through` state samples of the previous page are superseded by these grouped states; the offer
pages and the #520 closed baseline they linked to are unchanged. The #534 activity line stays in the page intro of
`tracking`/`under-offer` (and loses its visits or offers segment when that read fails), so the *Mes mandats* links
land on the default page and its activity line; the `stats*` variants are folded into it.

**#557 journey and risk (UX-1, UX-2).** The flow is A opens a signed search between visits and follows each property
by whose turn it is: propose a new or kept match, confirm the visit the client asked for, finish or re-offer a
draft/closed offer, wait on the client, the other agent, the owner or a visit, and read the deal *Sous offre*. The
audience and voice are the journey maps' field agents on a phone (WhatsApp, irregular days), whose core fear is being
bypassed; the maps cover the contract journey, not the offer flow (PRD-001 §6 is the source; §1 records this). The
states the flow implies are the default grouped page, the under-offer page, the empty search, the failed
matches/listings read, the failed visits read (cards without visit lines), the failed offers read (cards without
offer lines), the unsigned mandate (the locked view, no section), the narrow card, the closed page that names the
offer, and the no-JavaScript render. Another agent's or an unknown mandate is the app's 403/404 page, not a state of
this screen; the page is server-rendered and has no loading state (the offer form's busy render is unchanged). The
risk points
answered: a property whose next move is the agent's gets lost in a flat list (the five group headings and the
summary line); a requested visit is buried under an offer that waits on someone else (it leads *À confirmer* and
keeps its offer line); the offer's price or date is invented (the card shows the offer's own compact price and step
date); a failed read looks like an empty list (the section says so, no card or no line, never *Aucune offre*); and
the offer action collides with the long offer line on a phone (it drops under it, right-aligned, below 640 px).

**#557 reuse (DS-1, DS-2).** No new component, variant or token. The section is `.home-section`; the groups reuse
`.home-offers` / `.home-offers__title` (#555); the cards are the shipped `.card` / `.match-list` / `.match-card` /
`.offer-row__*`; the visit line is the shipped `.visit-detail` / `.visit-detail--match` component (ported to
`app.css` with its tokens); the offer box is `.match__offer` / `.match__offer-box` / `.match__offer-line` /
`.match__offer-none` / `.match__offer-new` (#514/#541); the badges are `.status-tag--info` / `--success` /
`--warning` / `--neutral`; the flash and the failure alerts are `.alert--success` / `--warning`; the counts line is
`.section-intro`; the small lines are `.match__outcomes` / `.matches__dismissed`. The only new CSS is the container
query on `.match__offer` and the ported `.visit-detail*` rules; both use existing tokens. The offer action's
`flex: 0 0 auto` and `white-space: nowrap` keep its label on one line; no new size, colour, radius or spacing value.
No `DESIGN.md` change.

**#557 critique (UX-4).** `impeccable detect` ran on `mandate-search.html`, `index.html` and `assets/css/app.css`:
only the standing findings — *cramped padding* on `.review__item` (DESIGN.md's `md` block padding on the #520 closed
lists and the hub), *overused font* (Montserrat is DESIGN.md's body face), the monospace `.hash`
(`design-system-font`, the e-signature portal's shipped component), the 13 px `.search-stats` line under 360 px
(`design-system-font-size`, #534's), and the hub's *em-dash* advisory (house style). No new finding from this delta.
The 390/768/1440 px pass used WebKit through Playwright (the environment has no Chrome): full-page captures of
`tracking`, `under-offer`, `visits-unavailable` and `offers-unavailable` at 390, 768 and 1440 px, plus a
no-JavaScript capture at 390 px. No horizontal scroll at 320, 390, 768 or 1440 px. At 390 px the summary wraps into
two lines, the groups are one column, the offer line wraps its number, price/date and badge, and the *Faire une
offre* action sits on its own line under the offer line, right-aligned (measured: container 301 px). At 768 px the
card's `.match__offer` measures 641 px, so the action is on the offer line, right-aligned; at 766 px it measures
639 px and moves under the line, the exact 640 px boundary. At 1440 px the same row layout. Without JavaScript the
default `tracking` is the complete page: one visible state, five group headings and the summary line; the switcher
only reveals another state.

**#557 assumptions.** (1) The sample keeps the approved synthetic mandate 204 and adds a new match (9014), a
retained match (9005), a requested visit with a waiting offer (2975), a draft (9008), a re-offerable buyer-refused
offer (2985) to show the action rule, a match with no offer (9011), an offer with the owner (2990) and an accepted
offer (3050). The counts are those cards: `2 · 1 · 3 · 1 · 1`. (2) The reference date labels are sample output of the
tenant formatter; production uses the offer's own step date and the tenant's format. (3) The visit lines reuse the
shipped component; the prototype's visit CTAs point to `visit.html`, a placeholder for the production `/visits/{id}`
page, which is outside PRD-001's prototype. (4) In `under-offer` the other offers are shown closed by the acceptance
(`CLOSED_BY_ACCEPTANCE`, neutral) and no card offers *Faire une offre*; the re-offerable refused offer keeps its line
without the action. (5) `visits-unavailable` regroups the requested-visit card by its offer (the visit is unknown)
and removes every visit block; `offers-unavailable` drops every offer line and regroups the accepted no-offer cards
into *À faire* / *En attente* by their visit. (6) The grouping rows the sample does not draw (a `PROPOSED` match, an
`EXPIRED` match, an accepted match with a confirmed visit and no offer) are the plan's template tests; the prototype
shows the five groups and the offer action's four cases. (7) The #534 `stats*` states are not redrawn separately: the
activity line stays in the page intro and the *Mes mandats* links land on the default page. (8) The page's
`matches-title` anchor stays on the default state; the other pre-rendered states use unique heading ids, so no
duplicate id remains. (9) A new or retained match keeps the production's individual *Envoyer au client* action; the
prototype does not redraw it, because this delta is the grouping and the offer line, and the *Retenir* action and
the group send are removed from this page. (10) `tracking` is a composite sample of all five groups, *Sous offre*
included, so the headings and the summary line are reviewable together; a real active search has no *Sous offre*
card, and `under-offer` is the real under-offer page.

**This slice — story #556** (the listing page says *Sous offre*, the offer form explains the refusal; PRD-001 §6,
2026-12-06). The #514–#557 baseline is not redesigned. The delta:

- **The listing page's tag.** `listing.html` is new (screen 12): the published listing's two lenses. A PUBLISHED
  listing whose mandate is under offer reads *Sous offre* (`success`) with no publication date — the same derived flag
  #517's public notice and #516's mandate panel already read. The owner's lens (the listing's own agent) adds nothing
  else: mandate number, *créée le*, public link, activity line and private location stay. A PUBLISHED listing not
  under offer keeps *Publiée le 20 oct. 2026* (the tag's date); a RENTED / SOLD one keeps *Fermée* (`neutral`). No
  new read, no server/DTO/web-core/migration change (AC-7).
- **The read-only sentence.** On another agent's lens (from a *Biens correspondants* card or an agent profile), the
  state adds **one** `.hint` info sentence: *L'annonce reste visible et visitable, mais n'accepte plus d'offres.* It
  names no offer, buyer, owner, price or date. The owner's lens has no such sentence (AC-3). The existing *Bien d'un
  autre agent* line and the co-brokerage note are unchanged; the sentence is the only addition.
- **The offer form's locked view.** `offer-form.html` gains `listing-under-offer`, the form's existing locked pattern
  (`alert--warning`, heading, one sentence, way back): *Ce bien est sous offre* / *L'annonce reste visible et
  visitable, mais n'accepte plus d'offres.* / *Retour aux biens correspondants*. It is what
  `GET /mandates/{id}/offers/new` and a refused `POST /mandates/{id}/offers` show on `LISTING_UNDER_OFFER`, never the
  generic failure (AC-5, AC-6). No field error, no generic failure, no form.
- **Unchanged.** The photo gallery, the agent card, the co-brokerage note, the key facts, the sheet, the remarks, and
  the owner's public link, activity and private location are the shipped page's; `listing-public.html` (#517), the
  mandate page's *Sous offre* panel (#516), *Mes mandats* (#550) and *Suivi des biens* (#557) keep their own wording.

**#556 states.** `listing.html`: `under-offer` (default, read-only lens), `owner` (the same listing, the listing's own
agent's lens), `published` (unchanged), `closed` (RENTED, unchanged), `locked` and `unavailable` (the baseline's two
failed reads). `offer-form.html`: `listing-under-offer` (locked). All are linked from `index.html`, marked **#556**. No
other state changes. The page has no empty or loading state of its own: the published branch always has content, a
failed read is `unavailable`, and the form's locked view is a server render.

**#556 journey and risk (UX-1, UX-2).** The flow is an agent opens a published listing — his own or another agent's —
and reads its state; another agent then opens the offer form from an accepted match and is refused. The audience and
voice are the journey maps' field agents (the core fear is being bypassed; a second agent also needs to know what the
property can still give him before he calls his client). The maps cover the contract journey, not the offer flow
(PRD-001 §6 is the source; §1 records this). The states the flow implies (UX-2) are the read-only lens under offer
(default), the owner's lens under offer, the unchanged *Publiée le …* and *Fermée*, the locked and unavailable reads,
the form's locked view on open and on submit, the narrow viewport and the no-JavaScript render. The risk points:

| Risk | Where | Design answer |
|---|---|---|
| The listing still looks open to a second offer | listing page, offer form | The tag *Sous offre* plus one info sentence on the page; the form refuses with the same state and the way back, never a generic failure. |
| The state leaks the deal | listing page | No offer, buyer, owner, price or date; the sentence only says the property stays visible and visitable. |
| The owner's page is changed for a second agent's benefit | owner's lens | The tag changes, nothing else; no sentence. |
| A closed listing looks available again | listing page | *Fermée* (`neutral`) unchanged; *Publiée le …* only for a published listing not under offer. |
| The tag contradicts the form | listing page, form | One derived flag; the form's locked view says the same state. |

**#556 reuse (DS-1, DS-2).** No new component, variant or token. The tag is `.status-tag--success` (the same *Sous
offre* as #516/#550) and `.status-tag--neutral` (*Fermée*); the sentence is the shipped `.hint`; the form view is the
shipped `alert--warning` plus `.mandate-panel__actions`. The listing page's composition is ported from Partner
Central's `home.css`, `listing.css` and `partner-central.css` (`.mandate-intro`, `.listing-origin*`,
`.listing-gallery*`, `.listing-facts`, `.listing-sheet*`, `.listing-place*`, `.listing-private*`,
`.listing-amenities*`, `.listing-notes`, `.agent-card*` and the `review--specs` variant) with their tokens under
*#556* in `app.css`; the ported rules keep the shipped values and add no new token. No `DESIGN.md` change.

**#556 assumptions.** (1) The tag replaces the publication date (*Sous offre*, not *Sous offre le …*); the owner's
meta keeps *Mandat n° 203 · créée le 20 oct. 2026*. (2) The AC-3 sentence sits on the read-only lens only. (3) The
form's copy splits into the locked pattern's heading (*Ce bien est sous offre*) and one sentence (*L'annonce reste
visible et visitable, mais n'accepte plus d'offres.*); the recommended wording is kept, split into the pattern's
heading and sentence. (4) The agent card's name is not a link in this prototype: the agent profile is outside
PRD-001's prototype; production links `/agent?id=…&back=…`. (5) The verification disclosure (the collapsed owner-only
`<details>`) is not redrawn; the owner's lens shows the blocks the tag sits among (mandate meta, public link, activity,
private location). (6) The page is the published (or closed) branch; a DRAFT / sent listing's checklist page is
unchanged and not sampled. (7) `locked` / `unavailable` are the existing page's failed reads, sampled for DS-3. (8) No
new read: the page branches on `Listing.underOffer` only, as #516 and #517 do.

**#556 critique (UX-4).** `impeccable detect` ran on `listing.html`, `offer-form.html`, `index.html` and
`assets/css/app.css`: only the standing findings — Montserrat as DESIGN.md's body face, the documented white-on-primary
contrast, the info list's `md` row padding, the monospace hash, the 13 px `.search-stats` line and the hub's em-dash
advisory — plus one advisory from this page: the *flat type hierarchy* between the sheet's `h3` block titles and the
amenities' `h4` group labels. It stands: the sheet uses the shipped scale (`h3` at `--step-h4`; the group label at
`--step-hint`, weight 600), where the block's hairline and spacing carry the structure, and the detector reads the
raw heading sizes. No new failure. `impeccable shot` has no Chrome/Chromium here, so the 390/768/1440 px pass is a
CSS/structure review: at 390 px the listing head wraps the tag under the title, the read-only sentence and the
co-brokerage note wrap, the gallery is the shipped swipeable strip, the agent card keeps its three columns (avatar,
name, WhatsApp) and the sheet's spec rows stack the term above the value; the owner's private-location block and the
form's locked alert are one column, and the form's action is full width. At 768 px the gallery is the 2fr/1fr/1fr
grid and the sheet's spec rows put the value right; 1440 px is the same wide column. At 195 px (390 px at 200 % zoom)
the facts' longest line wraps instead of widening the page. No horizontal scroll at 320, 390, 768 or 1440 px, and
every state is pre-rendered so it works with JavaScript off. The reviewer should still glance at 390 px in a device
emulator and with JavaScript off.

**This slice — story #590** (the received offer's refusal is one action, in the danger zone; PRD-001 §6, 2026-12-07).
The #514/#515/#516/#518/#519/#520/#527/#543 baseline is not redesigned, and A's own-listing relay is out of this
slice. The delta moves B's *Mon client refuse* out of the state panel/alert into the page's danger zone:

- **One action.** On `offer-b.html`, in every state where B may relay (`to-send`, `forward-error`, `with-owner`,
  `expired`, `to-send-sale`, `with-owner-sale`), *Mon client refuse* appears exactly once, as the page's last section,
  after the *Signature* section: a `mandate-close` heading that names the action (*Déclarer le refus de mon client*),
  one sentence on what it ends and that it cannot be undone (*Vous déclarez le refus de votre propriétaire/vendeur :
  l'offre s'arrêtera là, sans retour possible.*), and one `btn--danger` link in `.mandate-close__buttons`. `to-send`
  and `forward-error` are the same to-send render (the failed transmission), so the latter keeps the action too.
- **The panels and alerts stay quiet.** `to-send` and `forward-error` keep only their sentence and *Transmettre au
  propriétaire*; `with-owner` / `with-owner-sale` keep their sentence and dates; `expired` keeps *Délai dépassé*, its
  sentence and dates. No `btn--danger` remains in any of them.
- **Step 2.** The link opens `relay-form` / `relay-form-sale#relay-title` (`#relay-sale-title`), which renders the
  reason form in that same last section in place of the sentence and link, under the kept heading, as
  `form mandate-close__form`. Its content is unchanged: the four reasons, the optional *Précisions* (1 000 max), the
  #589 *Sans retour possible* warning, the non-danger *Retour*, and the *Déclarer le refus* submit. The relay panel
  above keeps its sentence and dates and no action.
- **No danger zone elsewhere.** `approved`, `refused`, `closed-by-acceptance`, `sans-suite`, `closed`, `closed-sale`
  and the denied views render none; `?relay=1` opens nothing there. `to-send-own` (A's own inventory) and A's
  `relay-form-own` keep the #527 in-panel exception, out of this slice.
- **No new component, token or CSS.** The zone is the shipped `.mandate-close` (`.mandate-panel__title`,
  `.mandate-panel__actions.mandate-close__buttons`, `.mandate-close__form`), `.form`, `.choices`, `.choice`, `.field`,
  `.input--textarea`, `.form__actions`, `.alert--warning`, `btn--danger` / `--outline`; `app.css` is unchanged.

**#590 states.** `offer-b.html`: `to-send` (default; #592 makes `with-owner` the default and leaves this zone as the
fallback's), `forward-error`, `with-owner`, `expired`, `relay-form`, `to-send-sale`, `with-owner-sale`,
`relay-form-sale`. No new state ID; the link-state headings use unique `*-end-title` ids (the #527 pattern), while the
anchor targets the form's kept `relay-title` / `relay-sale-title`.

**#590 journey and risk (UX-1, UX-2).** B, the listing's agent (Marlyse), forwards an offer she did not negotiate and
carries the owner's answer back; her fear is being asked to accept for her owner and carrying a refusal with no
record. The flow this story fixes is her reading the state, deciding to relay, opening the reason form in the same
last section and submitting. The risk is two identical actions in different places, so the reader cannot tell which
one acts; the danger zone answers it by placing the one action where the page ends, away from *Transmettre*, with the
irreversibility stated once. States covered: the default `to-send`; the failed transmission `forward-error`; the open
`with-owner` (rental and sale); the expired `expired`; the form step of each deal; the non-relayable states above
(no zone); the narrow 390 px one-column view and the no-JavaScript render (the default state is the real page, the
switcher only reveals another state).

**#590 critique (UX-4).** `impeccable detect` ran on `offer-b.html` and `assets/css/app.css`: only the standing
findings — Montserrat (DESIGN.md's body face), the documented white-on-primary contrast, the info list's `md` row
padding, the monospace hash and the hub's em-dash advisory. No new finding and no new CSS. The 390/768/1440 px pass
used the cached Playwright Chromium headless shell: `impeccable shot` on the default state at 390/768/1440, plus
direct headless renders of `with-owner`, `expired` and `relay-form` at 390 px. The zone is one column, its heading
wraps inside the column, the blue `.mandate-close__buttons` box and its danger button are full width below 640 px, the
form's choices and fields stack, the no-JS default shows the zone once, and there is no horizontal overflow. The
heading order is h1 → panel/alerts h2 → Signature h2 → danger-zone h2. The reviewer should still glance at 390 px in a
device emulator and with JavaScript off.

**#590 assumptions.** (1) The danger-zone heading and sentence are the designer's, for approval: *Déclarer le refus de
mon client* names the action, and *Vous déclarez le refus de votre propriétaire/vendeur : l'offre s'arrêtera là, sans
retour possible.* states what it ends and that it cannot be undone. (2) The action word stays *Mon client refuse* on
the button in every relayable state, so the expired state no longer needs its longer *Déclarer le refus de mon client*
label. (3) `forward-error` is the failed-transmission render of `to-send`, so its refusal moves to the danger zone as
well; otherwise the action would remain in a panel, contrary to AC-1. (4) The prototype pre-renders one section per
state; production renders one section toggled by `?relay=1`. (5) The link-state headings carry `*-end-title` ids to
keep the pre-rendered document free of duplicate ids (the #527 `draft-end-title` → `delete-title` pattern); the link's
anchor is the form section's kept heading, `relay-title` / `relay-sale-title`. (6) `to-send-own` and A's
`relay-form-own` are out of this slice and keep the #527 in-panel confirmation.

**This slice — story #591** (the offer page and form compare the offer with its listing; PRD-001 §6, 2026-12-07).
The #514–#557 baseline is not redesigned. The delta:

- **Three full sections.** `offer-a.html` renders *Conditions de l'offre* → *Documents* → *L'annonce* as three sibling
  `.offer-sheet` sections, each with its own `h2` (previously *Documents* and the new comparison were `h3` blocks
  inside *Conditions*). The shared `[data-sheet]` wrapper per deal still switches with the state.
- **L'annonce.** The new section shows the property's key facts (`.listing-facts`: rooms, bathrooms, area, furnished,
  parkings — a sale omits the furnishing), the listing's asks in `review--specs` (*Loyer/Prix demandé*, *Avance
  demandée*, *Caution demandée*, *Durée du bail demandée*; a sale shows only the price), and one *Voir l'annonce* link
  (never a second *annonce n°* reference). The asks are full amounts, the listing's current figures.
- **Unreadable listing.** `draft-listing-unreadable` marks a failed listing read: the offer line reads only *Annonce
  n° 3012*, *Conditions* and *Documents* still render, and `prototype.js` hides *L'annonce* (a secondary read). A
  listing that is merely unpublished or closed is still read, so `send-unpublished` / `signed-unpublished` keep the
  comparison.
- **Empty Documents.** The *Documents* section swaps its list for *Aucun document transmis.* when the state carries
  `data-no-documents`; `draft-no-documents` is the sample.
- **The form.** `offer-form.html` removes the *Un brouillon garde ces conditions…* `.hint` (rental and sale). *Le bien*
  becomes a real `h2` section with its value; *Conditions de la location / de la vente* and *Documents* keep their
  `legend` and are styled as the same larger section title (`--step-h4`, heading face). Each term field carries the
  listing's ask for that term (*Demandé : 300 000 FCFA / mois*, *3 mois*…), and the rent/price field puts the ask left
  and a signed compact delta right: below → `-65K FCFA / mois` in the error tone; above → `+20K FCFA / mois` in the
  success tone; equal, empty or invalid → the delta is hidden. `offer-compare.js` restates the delta as A types and
  never changes the input's value; without JavaScript the static ask and signed delta remain and the form posts the same
  value. No hero image, no new read.
- **Unchanged.** The state panels, signature, relay and danger-zone sections, the offer terms, the documents and the
  offer form's other states keep their content; the offer's frozen terms stay authoritative, while *L'annonce* shows
  the listing as read now.

**#591 states.** `offer-a.html`: `draft`, `draft-sale`, `accepted`, `accepted-sale` (the comparison on the three
deals), `draft-listing-unreadable` (failed read), `draft-no-documents` (empty Documents); the other offer states keep
their sheet and show the comparison. `offer-form.html`: `rental`, `sale` (equal, delta hidden), `errors` (below),
`no-documents` (above), `edit` (below), `edit-sale` (below), `changed` (below), `edit-no-listing` (no ask). All are
linked from `index.html`, marked **#591**.

**#591 journey and risk (UX-1, UX-2).** A reads an offer or fills its form on a phone between visits; the comparison
keeps the owner's asks visible while he proposes. The risk is proposing a figure disconnected from the owner's ask and
losing the owner's trust; the listing facts and asks remove that memory bridge. The states the flow implies (UX-2) are
the rental and sale defaults, the later offer states, the failed listing read, the empty Documents section, the form's
equal/below/above deltas, the no-listing edit, the 390 px render and the no-JavaScript render.

**#591 reuse (DS-1, DS-2).** The sections reuse `.offer-sheet`, `.listing-facts`, `review--specs`, the shipped
`.field__hint` and `.input-unit`; the ask/delta row is a `field__reference` flex wrapper and a `field__delta` using
`--step-hint`, `--color-error-fg` and `--color-success-fg`; `offer-compare.js` uses the tenant's compact money rule.
The form's section titles are a page-level exception scoped to `[data-page="offer-form"]` (DESIGN.md has no
section-title variant for a legend; other pages' `.review` / `.choices` legends are untouched). No new colour, size or
radius token, and no DESIGN.md change.

**#591 assumptions.** (1) The sale and own *Voir l'annonce* links open `listing.html?state=published` as a stand-in: the
agent listing page samples only the rental apartment (production opens `/listings/{id}`). (2) A sale compares only its
price; the listing has no arrhes. (3) The form's old *Loyer/Prix demandé* row is removed because the ask now sits with
its field. (4) The delta is compact while the ask stays full: the ask is a restated figure, the delta a summary. (5) A
listing read failure hides only *L'annonce*; an unpublished or closed listing is still read and compared. (6) No server,
DTO, web-core, migration or new read.

**#591 critique (UX-4).** The detector's findings are the baseline's (the shipped `.review__item` padding, the
white-on-primary contrast, the webfont and em-dash advisories); no finding comes from the delta. `impeccable shot` has
no Chromium here, so the 390/768/1440 px pass is a CSS/structure review: the form's ask/delta row wraps under the ask,
the three section titles fit, the facts and specs stack, and no state scrolls sideways; every state is pre-rendered so
it works with JavaScript off.

**This slice — story #592** (the buyer's signature transmits the offer to the owner; PRD-001 §4, §5.4–5.5, §6 *Buyer
signs*, *Relay*, *Follow*, §7 and decisions 12 and 14; 2026-12-07). It builds on **#590's approved danger zone** and on
#552's signature handoff. #590's layout is the baseline and is **not moved or reworded**: the refusal stays the page's
last section on `offer-b.html`, once per relayable state, under *Déclarer le refus de mon client*, with its sentence,
its one danger link and the reason form opening in that same section. The delta:

- **The signature transmits.** On the normal path the offer goes `AWAITING_BUYER` → `WITH_OWNER` at the signature. A
  opens it as `with-owner` (*Chez le propriétaire*, *Transmise au propriétaire*, the owner's deadline, no withdrawal);
  on A's own listing the same signature gives `with-owner-own` directly.
- **The fallback.** When a handoff check fails (the search mandate or the listing mandate is no longer `APPROVED`, or
  the listing is no longer `PUBLISHED`), the signature is recorded and the offer stays `BUYER_SIGNED`. A reads one of
  the four `signed*` panels — *Signée par votre client*, the failed check and *Envoyer à l'agent du bien* — and the
  withdrawal stays in the danger zone. A's send reaches B, whose received page is `to-send` (*Transmettre au
  propriétaire*, once, no owner deadline). On A's own listing the chain is `with-b-own` → *Ouvrir l'offre reçue* → B's
  `to-send-own` → `with-owner-own`; `to-send-own` keeps the #527 in-panel refusal #590 left out of scope.
- **B follows instead of forwarding.** `offer-b`'s default is now `with-owner`: *Chez votre propriétaire*, the
  transmission date and the owner's deadline, no *Transmettre*, and #590's danger zone below carries the one *Mon client
  refuse*. `to-send`, `to-send-own` and `to-send-sale` keep the one manual transmission, and their copy says the
  automatic handoff did not run and A sent the offer on. The `denied` state is the server's 403 on a `BUYER_SIGNED`
  offer A has not sent yet; `unknown` and `unavailable` are the app's failed reads.
- **B's received thread.** `mandate-listing`'s default thread shows an offer once the buyer signed and it reached the
  owner: *Attente du propriétaire* (info) with the owner's deadline. `to-send` is the fallback-only sample (*À
  transmettre*, *Ouvrir et transmettre* once). The intro and the empty copy say an offer appears when the buyer signs
  it, not when A forwards it; the #534 activity states repeat the same thread and copy.
- **The two notifications (recorded here, not drawn on a page).** At the signature B receives one message on the
  listing mandate's conversation — Telegram when his chat is linked, e-mail otherwise, a failed Telegram send falling
  back to e-mail: **« Offre n° OFF-2026-000042 transmise au propriétaire »** — « Sandrine Eboa a signé l'offre sur
  Appartement, Bonapriso. Suivez la réponse de votre propriétaire : [lien vers votre offre reçue]. » It names the buyer,
  the offer and the property, never an amount, a document or a contact. The fallback keeps today's message: **« Offre
  n° OFF-2026-000042 à transmettre au propriétaire »** — « L'agent de l'acheteur vous a envoyé l'offre signée par
  Sandrine Eboa. Transmettez-la à votre propriétaire : [lien]. » On own inventory both messages reach the same agent;
  that double notification is accepted, as #552 already accepted the duplicate.
- **Own inventory.** The signature transmits to the owner like any other offer (`with-owner-own`), with no B step and
  no self-acceptance. `with-b-own` and `to-send-own` remain only on the fallback chain; A may relay a refusal from
  `with-owner-own` (#527), never approve for the owner.
- **The refusal does not move.** `to-send`, `forward-error`, `with-owner`, `expired` and their sale variants keep
  #590's `relay-end-*` section, heading, sentence, danger link and `relay-form` / `relay-form-sale` step verbatim; no
  state's panel or alert carries *Mon client refuse*. #592 only switches which of those zones the default state shows:
  `with-owner` is the default, so `relay-end-with-owner-title` is the visible zone and `relay-end-title` is the
  fallback's.

**#592 states.** `offer-b.html`: `with-owner` is the new default, `to-send`, `to-send-own` and `to-send-sale` are the
fallback, `denied`, `unknown` and `unavailable` are new; `approved`, `refused`, `closed-by-acceptance`, `expired`,
`relay-form`, `relay-form-sale`, `forward-error`, `sans-suite`, `closed`, `closed-sale` and `with-owner-sale` are
unchanged, and #590's danger zones keep their six `relay-end-*` hooks. `mandate-listing.html`: `offers` (default),
`to-send` (new fallback), `empty` and `stats*` (copy and rows); `under-offer`, `fall-through`, `closed*` and
`unavailable` are unchanged. `offer-a.html`: `with-owner` and `with-owner-own` are the normal post-signature states,
`with-b` and `with-b-own` the fallback chain; the `signed*` panels keep their four reasons and their withdrawal, and
`withdraw-form-*` is unchanged. All are linked from `index.html`, marked **#592**; the default, empty, error, denied
and narrow-viewport states are covered below and by the baseline.

**#592 journey and risk (UX-1, UX-2).** The flow is the buyer signs on the e-signature portal; the signature transmits
the offer to the owner and tells B; B opens the received offer to follow the answer and, from #590's last-section zone,
relay a refusal, while A reads *Chez le propriétaire*. When a handoff check fails, the offer stays with A, who sends it
to B, and B transmits it. The audience and voice are the journey maps' field agents: A fears a stall caused by a click
and a signed offer that disappears; B fears being bypassed on his own listing and being asked to decide for the owner.
The states the flow implies are the normal transmit (A `with-owner`, B `with-owner` with #590's zone, the thread
*Attente du propriétaire*), the four fallback reasons (A `signed*`, B `to-send`, the thread *À transmettre*), the
own-inventory normal and fallback chains, B's denial on a buyer-signed offer, the failed reads, the empty thread, and
the 390/768/1440 px single column.

| Risk | Where | Design answer |
|---|---|---|
| B still looks for a *Transmettre* button on the normal offer | B `with-owner` | The panel is *Chez votre propriétaire* with the deadline and no *Transmettre*; *Transmettre* exists only on `to-send*`. |
| The refusal is duplicated or moves back into the panel | B `with-owner`, `to-send` | #590's danger zone is the only refusal action in every relayable state; #592 changes the default state, not the zone. |
| A's signature looks like it went to B again | A `with-owner` | The state is *Chez le propriétaire* with *Transmise au propriétaire* and the deadline, and no withdrawal; B's page and the thread say the same. |
| A failed check strands the signature | A `signed*` | The offer stays signed; the panel names the check, keeps the signature proof and *Retirer l'offre*, and offers *Envoyer à l'agent du bien*. |
| B receives a signed offer he must not read yet | B `denied` | The page says the offer is unavailable because A has not sent it yet; no term, buyer or document is shown. |
| The empty thread promises an offer on A's forward | `mandate-listing` empty | The copy says an offer appears when the buyer signs it, not when A forwards it. |
| Own inventory gets a special step or a self-acceptance | A `with-owner-own`, B `to-send-own` | The normal path is *Chez votre propriétaire* with only #527's *Mon client refuse*; the B step exists only in the fallback chain, and no state offers *Approuver*. |

**#592 reuse (DS-1, DS-2).** No new component, variant, token or CSS; `app.css` is unchanged. #590's `.mandate-close`
zone (`.mandate-panel__title`, `.mandate-panel__actions.mandate-close__buttons`, `.mandate-close__form`) is reused
exactly as approved. The other states reuse `.offer-head`, `.offer-meta`, `.mandate-panel` and its actions,
`.alert--warning` / `--info`, `.status-tag--info` / `--warning` / `--neutral`, `.review review--reference`, the shipped
`.signature` / `.signature-qr` block, `.offer-row` / `.offer-row__*`, `.section-intro`, `.empty-state` and the
`btn--primary` / `--danger` variants. The new `denied` / `unknown` / `unavailable` views are the app's shipped
`alert--warning` / `alert--info` locked pattern, with the copy of `offer/received.html`. The only new text is copy, one
state ID (`mandate-listing` `to-send`) and three `offer-b` read states. The only script addition is one generic rule in
`prototype.js`: the page's back link (`data-state-back`) is hidden on a state flagged `data-no-back` (the denied and
unknown offers), as the shipped view does; the defaults render with JavaScript off.

**#592 assumptions.** (1) #552 and #590 are amended, not redesigned: #552's `signed*`, `with-b`, `with-b-own` and
`withdraw-*` samples stay, reachable only through the fallback, and #590's danger zone stays the refusal's only place.
(2) The `signed*` panel title becomes *Signée par votre client* (from *Offre approuvée par votre client*) to match the
story's wording and the buyer's action; the sentence, the signature proof and *Envoyer à l'agent du bien* are
unchanged. (3) The default thread samples 000042 with *Attente du propriétaire* and the fallback thread samples it with
*À transmettre*; the other rows are the #518/#534 samples. (4) B's two notification texts are the designer's approved
proposal, recorded here, not rendered on a page; production keeps the server's channel rule and listing-mandate
conversation. (5) The `denied` copy is the shipped `offer/received.html` 403 sentence (*Elle concerne une autre
annonce, ou l'agent de l'acheteur ne vous l'a pas encore transmise.*); `unknown` / `unavailable` use the same
template's copy. (6) The owner's e-mail, the buyer's e-signature page, the deadline, the final PDF, the fall-through
and the close are unchanged. (7) `to-send-own` keeps the #527 in-panel refusal because #590 left it out of scope; only
B's own page uses the danger zone.

**#592 critique (UX-4).** `impeccable detect` ran on `offer-a.html`, `offer-b.html`, `mandate-listing.html`,
`index.html` and `assets/css/app.css`: only the standing findings — Montserrat as DESIGN.md's body face, the documented
white-on-primary contrast, the info list's `md` row padding, the monospace hash, the hub's em-dash advisory and the
13 px `.search-stats` line. No new finding and no new CSS. The 390/768/1440 px pass used the cached Playwright
Chromium headless shell: full-page captures at 390 and 1440 px of `offer-b` `with-owner` and `to-send`,
`mandate-listing` `offers` and `to-send`, and `offer-a` `with-owner`, plus `offer-b` `denied` and `offer-a`
`with-b-own` at 390 px and `mandate-listing` at 768 px. At 390 px the panels are one column, #590's danger zone stays
last with its full-width danger link, the thread rows wrap the title, badge and facts inside the card, and the review
rows put their term above the value; at 768 px the same column widens; at 1440 px the same column sits in the wide
page. No horizontal scroll, the denied view hides the page's back link, and every state is pre-rendered so it works
with JavaScript off. The one fix made during this pass is that back link (it was showing above the 403 alert); the
#590 zone and the panel/thread copy needed no change after the render.

**This slice — story #596** (a listing's received offer sits on its client's card in *Propositions et visites*;
PRD-001 §5.10 and §6, §9 decision 12; grooming decisions of 2026-12-07). The #514–#592 baseline is not redesigned: the
page's header, tags, activity line and closed panel stay; the listing mandate's separate *Offres reçues* thread becomes
its client cards. The grouping and the offer box are #557's; the received set (`WITH_AGENT` onward) and the fallback's
`to-send` page are #592's. The delta:

- **One section, no thread (AC-1).** The *Offres reçues* thread and the two page-level panels (*Une offre attend votre
  transmission*, *Une offre attend la réponse du propriétaire*) are gone. `mandate-listing.html` is *Propositions et
  visites*: one section of client cards, grouped by whose turn it is; the received offers sit on the cards. The page
  shell (intro, mandate/listing head, activity line, back link) and the assets stay.
- **The groups (AC-3).** In display order: *À confirmer · Visites à venir · À faire · Intéressés · En attente · Sous
  offre*, each heading carrying its count. A card falls in the first that applies: a visit the client asked for; an
  offer waiting for the listing's agent; an offer with the buyer (never on B's side) or the owner; an accepted offer
  whose deal runs; a confirmed, started or hosted visit; an accepted client with no offer or only ended ones; anything
  else. Refused and unanswered matches are not cards; the section's outcomes line counts them.
- **The offer line's rule.** Every rendered offer line is two rows — the linked number with its badge, then the compact
  price with its date — on both mandate screens; this slice carries that rule to the listing side, while the #557
  search side already keeps it.
- **The card (AC-2).** The listing's proposal-card anatomy (client name, co-brokerage block, visit, hosted visit,
  sent/interest line, the other agent's standard card) with the newest received offer in the search side's grey
  `.match__offer-box`: the linked number with B's badge, then the compact price with the relevant date. A client with no
  received offer has no offer line (no *Aucune offre*: B cannot make an offer). The date is the buyer's signature for
  *À transmettre*, the owner's deadline for *Attente du propriétaire*, the owner's answer for accepted or refused, the
  closure for a competing closure and a closed deal, the declaration for *Sans suite*, the deadline for *Expirée*. One
  offer per card (the newest); older ended offers keep their own page.
- **The fallback action (AC-4).** *Ouvrir et transmettre* sits on the offer line of every card in *À faire* (the place
  where the search side puts *Faire une offre*), opening B's offer page (`offer-b.html?state=to-send`); no page-level
  panel, and no other card has an offer action. The own-inventory card (A is also B) carries the same action.
- **Co-brokered (AC-5).** Another agent's client keeps the listing agent's *Votre co-courtage* block and the other
  agent's standard card; it is named only when it has a received offer (the offer's buyer name, unlinked), and reads
  *Client d'un autre agent* without one. Nothing of the other agent's mandate is linked.
- **Under offer (AC-6).** The listing stays published and its client cards remain. The accepted offer sits in *Sous
  offre* with its badge and no action; a competing offer closed by the acceptance sits in *Intéressés* as *Refusée*
  (neutral) with its closure date and no action. The *Sous offre* alert stays #516's.
- **Fall-through.** The mandate is active again; the ended offer stays on its card as *Sans suite* (neutral) with its
  declaration date, the competing closure beside it, and no action.
- **Closed (AC-7).** A CLOSED mandate has no client cards (ndopify-server returns a listing's matches only while it is
  published). The #520 closed panel still names and links the deal's offer; a slim *Offres reçues* list follows, every
  offer the listing received, newest first, each opening its offer page with its badge and date. `closed-empty` is the
  legacy close (no deal offer: the panel keeps its price and date, and the list says *Aucune offre reçue : ce mandat a
  été clôturé sans offre.*); `closed-offers-unavailable` keeps the panel and says the list is unavailable, never empty.
  The sale sample reuses the same template.
- **Failed reads (AC-8).** `offers-unavailable`: the cards still show without offer lines, regrouped by what can still
  be read (the visits and the accepted clients), the section says the offers are unavailable, and the activity line
  drops its offer segment — never *Aucune offre*. `visits-unavailable`: the cards lose their visit blocks, the rest
  groups by the offers, the section says the visits are unavailable, and the activity line drops its visits segment. A
  failed matches or customers read keeps today's behaviour: no section (not sampled; it has no UI of its own).
- **Unchanged (AC-9).** No *Accepter* anywhere (the owner answers on the e-signature portal); a buyer's name only, never
  a contact detail; no owner identity beyond today's pages; every date and amount is the tenant formatter's sample
  output; every state is server-rendered; one column at 390 px; the received offer page, the search's *Suivi des
  biens*, the Espace agent and the Mes mandats cards are unchanged.

**#596 states.** `mandate-listing.html`: `published` (default; the six groups, 8 cards: a requested visit, a confirmed
visit, an own-inventory offer waiting for B, a co-brokered offer waiting for B, a refused offer, an interested client
of another agent without an offer, an offer with the owner, an accepted offer), `empty`, `offers-unavailable`,
`visits-unavailable`, `under-offer`, `fall-through`, `closed`, `closed-sale`, `closed-empty`,
`closed-offers-unavailable`. All linked from `index.html`, marked **#596**. The old `offers`, `to-send`, `unavailable`
and `stats*` samples are removed (their record in #516/#518/#534/#592 stays as history); links from screens outside
this story that still name them (the listing page's back link, B's offer's back link, Mes mandats' cards) land on the
default state, as the switcher falls back. The default, loading (the offer form's busy state), denied and
narrow-viewport states are the baseline's.

**#596 journey and risk (UX-1, UX-2).** The flow is B opens a listing mandate between visits and follows each client by
whose turn it is: confirm the visit the client asked for, read the visit to come, transmit the fallback offer, follow
the owner's answer, read the accepted deal, or read a closed mandate's offers. The audience and voice are the journey
maps' field agents on a phone (WhatsApp, irregular days; the core fear is being bypassed), and B in particular: she
relays an offer she did not negotiate and carries the owner's answer back, fearing being asked to accept for her owner
and carrying a refusal with no record. The maps cover the contract journey, not the offer flow (PRD-001 §6 is the
source; §1 records this). The states the flow implies are the grouped default, the empty listing, the failed offers
and visits reads, the under-offer page, the fall-through, the closed page with its offers list (and its empty and
unavailable variants), the narrow card and the no-JavaScript render; another agent's or an unknown mandate is the
app's 403/404, not a state of this screen. The risk points answered:

| Risk | Where | Design answer |
|---|---|---|
| The buyer is shown twice, his offer in a thread away from his card | Whole page | One card per client; the offer sits on it, in the search side's grey box. |
| The accepted buyer disappears once his search is under offer | Under offer | The card stays in *Sous offre* with the accepted offer and no action. |
| B is asked to transmit from a page-level panel, or twice | À faire, own client | *Ouvrir et transmettre* is on the card's offer line, once per card waiting for B, never in a page panel. |
| A co-brokered client is named before he has an offer | Co-brokered card | *Client d'un autre agent* until a received offer carries his name; the agent and the co-brokerage stay. |
| A failed offers read looks like an empty listing | Offers unavailable | The cards stay without offer lines, the section says the offers are unavailable, never *Aucune offre*. |
| A closed mandate loses its offers | Closed | The panel names the deal's offer; the slim list keeps every offer, newest first, with badge and date. |
| B is asked to accept for his owner | Every state | No *Accepter*, no owner action; the offer page keeps the relay. |

**#596 reuse (DS-1, DS-2).** No new component, variant or token. The section is `.home-section`; the groups reuse
`.home-offers` / `.home-offers__title` (#555/#557); the cards are the shipped `.card` / `.match-list` / `.match-card` /
`.offer-row__*`; the visit line is the shipped `.visit-detail--match`; the offer box is `.match__offer` /
`.match__offer-box` / `.match__offer-line` / `.match__offer-link` / `.match__offer-new` (#514/#541/#557); the badges are
`.status-tag--info` / `--success` / `--warning` / `--neutral`; the co-brokerage line is the shipped
`.co-brokerage-highlight`, ported from `home.css` with its class names and tokens (the only CSS addition, no new
value), and the other agent's card is the shipped `.agent-card` already in `app.css`; the closed panel is the #520
`alert--success` + `review review--reference`; the slim list is `.offer-list` / `.offer-row`; the empty state is
`.empty-state`; the failure alerts are `.alert--warning`; the counts lines are `.listing-stats` (#534) and
`.match__outcomes`. No `DESIGN.md` change.

**#596 critique (UX-4).** `impeccable detect` ran on `mandate-listing.html`, `index.html` and `assets/css/app.css`: only
the standing findings — *cramped padding* on `.review__item` (DESIGN.md's `md` block padding on the closed panels),
*overused font* (Montserrat is DESIGN.md's body face), the monospace `.hash` (`design-system-font`, the e-signature
portal's shipped component), the 13 px `.search-stats` line (`design-system-font-size`, #534's) and the hub's *em-dash*
advisory (house style). No new finding from this delta. `impeccable shot` has no Chrome/Chromium it can drive, so the
390/768/1440 px pass used the cached Playwright Chromium headless shell: full-page renders of `published` (390, 768,
1440), `under-offer`, `offers-unavailable`, `visits-unavailable`, `fall-through`, `closed`, `closed-sale`,
`closed-empty` and `closed-offers-unavailable` at 390 px. At 390 px the groups are one column, the card's title and its
*Intéressé* badge wrap, the offer line wraps its number, price/date and badge, *Ouvrir et transmettre* drops under the
offer line, right-aligned (the container query at 640 px of card width), the co-brokerage line wraps before its figure,
the agent card keeps its three columns, the closed list's rows wrap, and there is no horizontal overflow. At 768 px the
offer action is back on the offer line, right-aligned; at 1440 px the same row in the wide column. The reviewer should
still glance at 390 px in a device emulator and with JavaScript off.

**#596 assumptions.** (1) `published` is the composite sample of the six groups (as #557's `tracking`): a real active
listing has no *Sous offre* card, and `under-offer` is its real state. (2) The cast reuses the prototype's synthetic
names (Sandrine Eboa, Georges Nkoulou, Léa Mballa, Ariane Tchouta, Patrice Owona, Nadège Atangana, Carine Ndongo) and
adds Serge Kamdem and Clarisse Mbarga as the other agents; amounts, dates and counts are the tenant formatter's sample
output. (3) An own client's name links to the search page sample (`mandate-search.html#matches-title`), the production
`/mandates/{id}#matches-title` stand-in; the production groups are `ListingViews.clients`'s, whose *Visites à venir* and
*Sous offre* groups this story adds. The own-inventory card's action opens the same B page on its own offer (the
`to-send` sample, 000042 / 3012); the own chain's `to-send-own` sample stays on screen 6, because its offer and listing
are another sample. (4) The closed list's empty variant is a legacy close (the mandate closed without
an offer), the only honest way to have a closed mandate and no offer; its panel keeps its price and date and no offer
line. (5) The cards' *Intéressé* head badge and the offer line's badge are the two statuses of two items on one card,
as the approved #557 cards do. (6) A failed matches or customers read leaves the page without the section, today's
behaviour; it is not sampled because it has no UI of its own. (7) The removed state names still appear in links from
screens outside this story (the listing page's back link, B's offer's back link, Mes mandats' cards): the switcher
falls back to the default state, so they land on the new page; those screens are unchanged by this slice. (8) A client
with two offers shows only the newest, as the view does; the prototype does not sample both, since one card per client
is the point. (9) On B's side an offer "with the buyer" cannot be received (the received set starts at `WITH_AGENT`);
the group's rule is the generic AC-3 rule, not a sample. (10) A hosted visit (another agent's visit on the listing, or
a visit under way) is the template's branch, not sampled: it keeps the shipped hosted block, read-only, and puts the
card under *Visites à venir*.

**This slice — story #597** (both mandates read *Suivi des correspondances*; PRD-001 §5, §6 *Follow*, 2026-12-07).
The delta is a name, not a behaviour: the search mandate's *Suivi des biens* and the listing mandate's *Propositions
et visites* become one title, **« Suivi des correspondances »**. The search page's grouped cards, the listing page's
#596 section — its six groups, its cards, its offer lines and its states — the visits, the offers and #594's
one-sentence empty states keep their behaviour. In particular, this slice does **not** re-add the earlier no-offer
section and does **not** move an offer line: #596 is the listing section's record, and #597 only renames it. The
delta:

- **Both headings.** `mandate-search.html` reads *Suivi des correspondances* in every pre-rendered state (the section
  heading, `<title>`, meta description, `data-title` / `data-state-label` and footer name); `#matches-title` and
  `data-matches-section` stay. `mandate-listing.html` reads it in every section heading (`#proposals-title` on the
  default, the other state ids unchanged), in its `<title>`, its default `data-title` / `data-state-label`, its footer
  state name and its page comment; `data-listing-proposals` sits on the default section, as production carries it.
- **The empty sentence.** The listing's empty state is #596's copy with the section renamed: « … il apparaît dans son
  *Suivi des correspondances*, d'où vous l'envoyez au client. » The rest of the sentence is unchanged.
- **The return links.** The offer form's back link and its locked views' returns, and the listing page opened from a
  match, read « ← Retour au suivi des correspondances » (the secondary returns without the arrow, sentence case).
- **The record.** The hub card 1, the #557 paragraph, card 5, the #596 paragraph, the listing-page note, the
  sample-data term, the §2 screen table and the file tree name the section the same. The #596 and earlier slice
  records keep the names they shipped under; this record is the rename.

**#597 states.** `mandate-search.html`: `tracking` (default), `under-offer`, `empty`, `unavailable`,
`visits-unavailable`, `offers-unavailable`, `unsigned` (the locked view, the renamed sentence), and the #520
`closed*` states — every heading and title reads the new name. `mandate-listing.html`: `published` (default; the six
groups and the offer lines are #596's, unchanged, with the section heading, page title and footer renamed), `empty`
(the heading and the *Suivi des correspondances* reference renamed), `offers-unavailable`, `visits-unavailable`,
`under-offer`, `fall-through`, `closed`, `closed-sale`, `closed-empty` and `closed-offers-unavailable`. The states
that render the section have its heading renamed; the closed states have no client cards and keep their offers list.
No state is added or removed; all are linked from `index.html`, and the `published` and `empty` links are marked
**#596 · #597**.

**#597 journey and risk (UX-1, UX-2).** The flow is the agent reading either mandate: A follows the properties his
client accepted; B follows the clients his listing reached. The two sections are the same object seen from one side, so
the agent should recognise one name from either page. The audience and voice are the journey maps' field agents on a
phone; the maps cover the contract journey, not the offer flow (PRD-001 §6 is the source; §1 records this). The risk
point is a second name: a listing-side sentence that points at *Suivi des biens* sends B looking for a page label that
does not exist, and a return link with the old name undoes the rename at the exact moment the agent leaves. The states
the flow implies are the default, empty, failed reads, under-offer, closed, narrow card and the no-JavaScript render;
the page is server-rendered and has no loading state.

**#597 reuse (DS-1, DS-2).** No new component, variant, token or CSS rule. The listing section is #596's, and its
`.home-section`, `.home-offers` / `.home-offers__title`, `.card` / `.match-list` / `.match-card` / `.offer-row__*`,
`.visit-detail--match`, `.match__offer*`, `.co-brokerage-highlight`, `.agent-card`, `.offer-list` and `.alert--warning`
rules already carry it. `app.css` keeps #596's rules; the only change there is the match-card comment, which now names
*Suivi des correspondances*. The search page's rename needs no CSS either. No colour, size, radius or spacing value is
added; no `DESIGN.md` change.

**#597 critique (UX-4).** `impeccable detect` ran on `mandate-listing.html`, `index.html` and `assets/css/app.css`: only
the standing findings — *cramped padding* on `.review__item` (DESIGN.md's `md` block padding on the closed panels and
the hub), *overused font* (Montserrat is DESIGN.md's body face), the monospace `.hash` and the 13 px `.search-stats`
line. No new finding from this delta. The 390/768/1440 px pass used Chromium through Playwright: full-page renders of
`mandate-listing` `published` at 390, 768 and 1440 px, `empty` at 390 px, and `index` at 390 and 1440 px, plus the
`offers-unavailable`, `visits-unavailable`, `under-offer` and `closed` states for the heading. No horizontal scroll at
320, 390, 768 or 1440 px on the hub or those states. At 390 px *Suivi des correspondances* still fits its line above
the six groups, the cards, offer lines and actions are #596's unchanged, and the empty sentence wraps inside its box;
at 768 and 1440 px the same column widens. The page titles and footer state names are the new name on `published`, and
the section heading is the new name in every state that renders one. Without JavaScript the default `published` is the
complete page, with the new heading, title and footer state; the switcher only reveals another state.

**#597 assumptions.** (1) #596's listing section is the record: this slice renames it and never re-adds the earlier
no-offer section, moves an offer line or adds a state. (2) The empty sentence is #596's two-sentence copy with only
the section name changed. (3) The default section keeps `#proposals-title` and `data-listing-proposals`; the other
pre-rendered states keep their unique heading ids, as #557 did for `matches-title`. (4) The earlier slice records keep
the names they shipped under; the rename is this record, the hub, the screen table and the file tree above. (5) No
production template, test or `ndopify-server` file is touched by this prototype delta.

**This slice — story #599** (the e-signature offer page's sign step shows the signer and the date in the contract sign
page's signature card; PRD-001 §6 *Buyer signs*, 2026-12-07). The portal's contract page (`/sign`) shows the signer's
details in a subtle blue card — the shipped `.signature` box around a `review` list (*Signataire*, *Date de
signature*) — while the offer page drew them as a plain `review--reference` sheet instead. This delta makes the offer
page's sign step carry the same card, on the page as the contract page draws it. The product owner's review corrected
the wrapper: the section around the card is not a box either, so the four buyer-signing sections drop `.sign-block` and
become the contract page's plain `.form`:

- **The card.** `buyer-sign` (default, rental), `buyer-sign-sale`, `buyer-sign-error` and `buyer-refuse-error` render
  `<dl class="review signature" aria-label="Votre signature">` — the contract page's markup, from the served
  `templates/sign.html` — with its three rows in order (*Signataire*, *Date de signature*, *À signer avant le*). The
  offer page has no summary sheet above the card to carry the deadline, so the deadline stays its third row. The
  consent box, its hint, the error summary and the two actions (*Signer l'offre* / *Refuser l'offre*) keep their
  order and behaviour.
- **No box.** Those four sections are `<section class="form" aria-labelledby=… data-consent-scope>`, not
  `.sign-block`: the card, the consent box and the actions sit directly on the page, as the contract sign page's step
  does, with `.form > * + *`'s `--space-4` rhythm and no border, fill or inset. The owner's *Votre décision*
  (`owner-review`, `owner-review-sale`) and the `buyer-signed` proof keep their `.sign-block` card.
- **The box.** `app.css` gains the shipped `.signature` rule of `esignature.css` (subtle fill, hairline, `md`/`xl`
  inset) as `dl.review.signature`. #543's proof blocks are `article.signature.card`, so their rules are scoped to
  `.signature.card`: a bare `.signature` box or a `.signature > * + *` row gap would repaint them (or the new card's
  rows). The comment in `app.css` says so at both rules.
- **No deadline.** Production renders the third row only for an offer with a deadline (the served template's `th:if`).
  The two-row card was rendered from a throwaway copy of the block against the same `app.css`: the signer row, one
  hairline, the date row, no trailing hairline, the same fill and inset — the shipped card's two-row look.

**#599 states.** `offer-customer.html`: `buyer-sign` (default), `buyer-sign-sale`, `buyer-sign-error`,
`buyer-refuse-error` — four plain form sections, no card. The owner's `owner-review` / `owner-review-sale` (still the
`.sign-block` card and the `--reference` list), the closed states and `buyer-signed`'s `.sign-block` proof are
unchanged. No state is added, and there is no loading or empty state on this step.

**#599 journey and risk (UX-1, UX-2).** The flow is #515's: the buyer opens the e-mail link, proves his address by
code, reads the offer sheet and its terms, then signs or refuses. The audience and voice are that slice's. The
e-signature map's step 3 is the convention the card reuses — the signer sees their name and the date *as on paper*
after the text, one consent box, the action last — and the map covers contract signing, not the offer flow, whose
source is PRD-001 §6. The risk point this story answers is recognition: the buyer has already met the same card when he
signed his mandate's contract, so the card says "this is the moment you sign" in a way the plain reference sheet did
not, without giving the same act a second look. The second risk is the deadline: it is a fact of the offer, so the card
must not swallow it (it is the third row). The states the flow implies are the default, the sale, the consent error
for both actions, the narrow viewport and the no-JavaScript render.

**#599 reuse (DS-1, DS-2).** The card is the shipped one, not a new component: the contract sign page's
`dl.review.signature`, styled by the shipped `.signature` rule ported with the same tokens (`--space-2`, `--space-4`,
`--color-border`, `--color-bg-subtle`) over the existing `review` anatomy (`review__item`, `review__term`,
`review__value`). The wrapper is the existing `.form` (the contract page's sign step), not a new component, and the one
rule the correction needs — `.form[data-consent-scope] { margin-top: var(--space-4) }` — restores the top gap the
`.sign-block` card used to give, with an existing token. No colour, size, radius or spacing token is added; no
`DESIGN.md` change.

**#599 critique (UX-4).** `impeccable detect` ran on `offer-customer.html` and `app.css`: only the
standing findings — *cramped padding* on `.review__item` (DESIGN.md's `md` block padding, the shipped card's own rows
among them), the primary button's 4.12:1 white-on-primary (the brand token DESIGN.md forbids silently darkening),
*overused font* (Montserrat), the monospace `.hash` and the 13 px `.search-stats` line. No new finding. The
390/768/1440 px pass rendered `buyer-sign` at 390, 768 and 1440 px, `buyer-sign-sale`, `buyer-sign-error`,
`buyer-refuse-error`, `buyer-signed` and `owner-review` at 390 px, and `offer-b`'s *Signature* sections to confirm
#543's proof blocks are untouched. On the page, the four sections read as the contract page's step — heading, card,
consent, actions — with no border or fill of their own; the card spans the column, its rows put the term above the
value at every width (the shipped card's anatomy), and the card, the consent box and the two actions fit 390 px with no
horizontal scroll. The owner's and the proof's cards are unchanged.

**#599 assumptions.** (1) The deadline is the card's third row, as the brief decides: the offer page has no summary
sheet above the card to carry it. (2) The prototype samples the three-row card on all four states; production renders
two rows when the offer has no deadline. (3) The card keeps `aria-label="Votre signature"` exactly as the contract
page's — the approved markup (PR #598) — even though the section's `h2` says the same words; the label names the
group, it does not replace a control. (4) The wrapper is the product owner's correction: a signing section is not a
card, so the four buyer sections are `.form` and only the blue card remains; the owner's decision and the signed proof
are not signing moments and keep their card. (5) Dropping `.sign-block` also dropped its `margin-top`, which left the
heading glued to the sheet's last line; `.form[data-consent-scope]` restores exactly that `--space-4` gap, on the four
consent-gated forms only, with no new class or token. (6) The prototype-only *Prototype :* note under the actions keeps
its position (it sat at the card's old edge too); it is review chrome, not product spacing.

**This slice — story #600** (the final PDF's header, answer and parties; PRD-001 §5.10 and §6 *Answer copy*,
2026-12-07). The shipped document (#562) is the baseline: *Parties*, *Propriété*, *Conditions de l'offre*,
*Documents*, *Signatures* and the disclaimer, with one 96 × 96 QR per signature and the full fingerprint. The annex
`offer-pdf.html` predated #562 and was stale; it is rebuilt to print the whole document, then this slice's delta
applied. No other screen changes.

- **Header (AC-1).** The first line is the offer's title — *Offre de location* or *Offre de vente* — and no longer
  repeats the owner's answer. The second line is the offer number and the answer date (the owner's decision date),
  under a `2px` `--color-accent` rule. The tenant's name moves out of the leading position and stays printed in the
  document footer, in *Document généré par {tenantName}.* (the sample tenant is Ndopify).
- **Answer status (AC-2).** Immediately after *Parties*, the answer is one bold, centred word: *Approuvée* in
  `--color-success-fg` (`#155724`) or *Refusée* in `--color-error-fg` (`#8b0000`). The word, not the colour alone,
  carries the answer.
- **Parties (AC-3).** Each line prints its role (*Acheteur* / *Propriétaire*), the full legal name, the e-mail, and,
  when the mandate holds one, the identity document's type and masked number: `CNI •••• 6789` for a national ID,
  `Passeport •••• 1234` for a passport. It never prints the full number, an image, or another party's identity; when
  the mandate holds none, only the identity line is omitted (the sale's owner is that branch).
- **Signature blocks (AC-4, AC-5, AC-6).** The two blocks are stacked rows as in the printed document: the QR cell
  left, the details right. Neither repeats a party name (the parties are named once in *Parties*) nor the
  electronic-link/verification method line. The owner's block prints *Approuvée* or *Refusée* in the same dark
  green / dark red, with the answer date directly after the answer, before any reason or comment. A relayed refusal
  keeps the declaration *Refus déclaré par l'agent du bien, pour le compte du propriétaire.* and names no agent; it
  has no QR and no fingerprint, and keeps the empty QR cell so the buyer's and owner's detail columns align.
- **Whole document (AC-7, AC-8, AC-9).** The annex now carries *Propriété* (listing number, title, address with
  landmark, asking price and the published conditions), *Conditions de l'offre*, *Documents* with each announced
  document's extracted figures, and *Signatures* with the full 64-character fingerprint. The sale sample uses the
  same layout, *Offre de vente* and the sale terms (price, arrhes, no rental condition). Dates and amounts are the
  tenant formatter's sample output; every asset is local (the QR is `qr-placeholder.svg`), nothing is fetched.

**#600 states.** `offer-pdf.html`: `approved` (default, rental), `refused` (the owner's own refusal), `relayed` (a
refusal the listing's agent declared for the owner), `sale` (the approved sale sample). All are linked from
`index.html`, marked **#600**. The page has no empty, loading, error or denied state of its own: the document exists
once both signatures are recorded, and its variants are the answer's. The narrow and no-JavaScript renders are the
same pre-rendered sheets.

**#600 journey and risk (UX-1, UX-2).** The flow is the owner answers on the e-signature portal, the server renders
the one final PDF and e-mails it to both customers, and each customer keeps it as the record of what was answered.
The audience is the two customers, not the agents: the buyer fears a commitment taken for him and an identity leak,
the owner fears deciding with no trace and seeing a refusal she did not make. The states the flow implies are the
approved answer (default), the owner's refusal, the relayed refusal (a refusal the agent heard and declared for the
owner), the sale, the two parties with and without an identity, and the narrow 390 px and no-JavaScript renders.
The risk points answered: the title repeated the answer and read like a decision before the parties (the answer is
now after *Parties*, in words); a party's full identity could leak (only the last four, masked, on its own line);
the buyer's and owner's details drifted on a refusal (the empty QR cell keeps the columns aligned); a relayed refusal
read as the owner's own signature (the declaration says it is for the owner's account, and no agent is named).

**#600 reuse (DS-1, DS-2).** No product component, variant or token is added. The sheet and its rows reuse
`.pdf-sheet`, `.review review--reference` with `.review__term` / `.review__value`, the shipped `.signature-qr__code`
(96 px image, keyboard-operable link, focus ring), `.hash`, `.offer-documents` and `.field__hint`; the answer uses
`--color-success-fg` / `--color-error-fg`, the rule `--color-accent`, and the spacing and type steps already declared.
The document-only additions are the header's stacked layout, the centred `.pdf-answer`, the stacked
`.pdf-signature` row and the nested `.offer-documents__figures`; they are scoped to the annex (a document, not a
product page) and use the existing colour, type, radius and spacing tokens, no new hex. `offer-pdf.html` and `app.css`
(plus the hub card) are the only files touched; no production template, test or `ndopify-server` file.

**#600 critique (UX-4).** `impeccable detect` ran on `offer-pdf.html`, `index.html` and `assets/css/app.css`: only
the standing findings — Montserrat as DESIGN.md's body face, the info list's `md` row padding, the monospace `.hash`
(`design-system-font`, the shipped fingerprint), the 13 px `.search-stats` line (`design-system-font-size`) and the
hub's em-dash advisory. No new finding. `impeccable shot` ran against the cached Playwright Chromium
(`IMPECCABLE_BROWSER`) at 390, 768 and 1440 px; the `?state=` variants (`refused`, `relayed`, `sale`) were rendered
at 390 px with the same headless shell. The sheet is one column at every width; at 390 px the signature row keeps its
7rem QR cell and the details wrap beside it, the 64 character hash wraps anywhere, the parties' e-mail and identity
lines wrap in the value column, and the answer status is centred. At 768 and 1440 px the same sheet widens to its
46rem maximum. No horizontal overflow; every state is pre-rendered, so the default `approved` is the complete
no-JavaScript document.

**#600 assumptions.** (1) The tenant's name is printed in the footer (*Document généré par Ndopify.*); production
substitutes the tenant's name there, not in the header. (2) Identity is the last four characters of the mandate
document's number prefixed `•••• `; with fewer than four characters, no identity is printed. (3) The sale's owner
shows the no-identity branch; the rental shows both parties' masked identity. (4) The sale sample is offer
OFF-2026-000041 / listing 601, buyer Georges Nkoulou, owner M. Paul Etoundi, the prototype's existing sale cast.
(5) *Documents* shows the type plus the extracted figures; the sample omits the agent-entered document title when it
repeats the type. (6) A refusal has no QR and no fingerprint; the owner's answer line takes the date only, the
buyer's block keeps its date and time. (7) The annex is a document, not a responsive product page; the production
PDF is A4 and embeds its fonts.

**This slice — story #601** (a mandate document's identity number is always masked; epic #513, PRD-001; 2026-12-07).
The standing document page is the baseline and is not redesigned: its header, its *Données lues* section, its status
tag, its alerts, its hint and its info list stay exactly as shipped. The delta is one value and two template branches:

- **The value.** Wherever a mandate document's fields are shown, an identity document's (`NATIONAL_ID`, `PASSPORT`)
  `number` key renders `•••• ` followed by the last four characters of the number with every whitespace removed —
  AC-2's `•••• 6789`. The production server sends that masked string; the existing template prints it unchanged, so
  this page is the visual record of the value, not a new screen. The sample stores no full number: every masked value
  in the HTML is the only form of the number that exists there. No full number appears anywhere in the page (AC-2).
- **The short number (AC-4).** An identity number with fewer than four non-whitespace characters renders **no**
  `Numéro` row at all: no partial number, no placeholder. The `short-number` sample is that render.
- **The other types (AC-3).** Only the identity `number` is masked. A land title keeps its `Numéro du titre` (4521),
  and every other field of every type is unchanged; the `land-title` sample is the standing page's own default.
- **The reading states.** The mask does not depend on the document's state: the extracted default (national ID and
  passport), the reading hint (`UPLOADED` / `EXTRACTING`, no field row), the failed instructions (no field row), the
  expired warning (the fields are still read and the `Numéro` is masked; the copy and the way out are #433's) and the
  extracted-without-fields hint. A cancelled mandate keeps the page readable, fields and mask included, with the
  read-only notice and no action.
- **Privacy (PRIV-19).** The sample identity data is synthetic: invented holders on invented mandates, no real
  person, no document image, no full number. The masked value is the only identity `number` the page carries.

**#601 states.** `mandate-document.html`: `cni` (default; national ID, extracted, valid, all seven rows),
`passport` (passport, extracted, all seven rows), `extracting`, `uploaded` (the two reading hints, no row),
`failed` (two problem instructions, one per code, no row), `expired` (the warning, then the rows with the masked
number), `no-fields` (the older payload's hint), `short-number` (AC-4: every other row, no `Numéro`), `land-title`
(AC-3: the other type, `Numéro du titre` unchanged) and `closed` (cancelled mandate, read-only, fields and mask
kept). All are linked from `index.html`, marked **#601**. The page is server-rendered and has no loading, error or
denied state of its own beyond the document's existing ones; the states above are the whole delta.

**#601 journey and risk (UX-1, UX-2).** The flow is an agent opens one of a mandate's documents from the mandate page
to check what the platform read on the customer's identity piece, and decides whether it is usable. The audience and
voice are the journey maps' field agents on a phone (`modules/ndopify-partner-central/ux/journeys/
partner-central-journeys.md`): the core fear is being bypassed, and the second is handing a CNI to an unknown
platform; the map covers sign-up/KYC and contract signing, not the mandate-documents page — the standing document
page (#329/#331) and this story are the source, and the map owners can lift this note. The risk points: an identity
number readable at a glance in full (now masked to its last four characters, like an account, so the agent can still
recognise the piece without the number being usable), a number so short that the mask would leak it (no row at all),
and the mask spreading to a land title's own number (it does not). The states the flow implies are the extracted
default, the two identity types, the reading, failed, expired and no-field renders, the read-only closed page, the
390 px one-column view and the no-JavaScript render.

**#601 reuse (DS-1, DS-2).** No new component, variant, token or colour. The page reuses the standing page's
`doc-intro` / `doc-intro__head` and `doc-reading` / `doc-reading__intro` / `doc-problems` classes, ported into
`app.css` with their `documents.css` rules and the existing tokens (`--space-1`…`--space-4`, `--step-h2`,
`--step-h4`, `--step-hint`); the shipped `.review review--reference` info list (`review__item`, `review__term`,
`review__value`), `.status-tag` with `--success` / `--info` / `--warning` / `--neutral`, `.alert--warning`, `.hint`,
`.icon`, `.page-toolbar` / `.back-link`, `.stack` and `.offer-meta`; `mandate-panel__title` for the section heading.
The only CSS is the ported document anatomy, no new value. No `DESIGN.md` change.

**#601 critique (UX-4).** `impeccable detect` ran on `mandate-document.html`, `index.html` and `assets/css/app.css`:
62 findings, all the standing ones — *cramped padding* on `.status-tag` (the shipped badge's `0.125rem` vertical
inset, DESIGN.md's badge component) and on `.review__item` (the shipped info list's `md` block padding, DESIGN.md's
own), *overused font* (Montserrat is DESIGN.md's body face), the monospace `.hash` (`design-system-font`), the 13 px
`.search-stats` line (`design-system-font-size`) and the hub's *em-dash* advisory (house style). No new finding and no
new rule from this delta; none comes from the masked value. `impeccable shot` found no system Chrome or Chromium to
drive, so the 390/768/1440 px pass pointed it at the cached Playwright Chromium headless shell: full-page renders of
`cni` at 320, 390, 768 and 1440 px, and of `passport`, `extracting`, `uploaded`, `failed`, `expired`, `no-fields`,
`short-number`, `land-title` and `closed` at 390 px, plus `expired`, `failed` and `closed` at 768 and 1440 px. At
390 px the title and its two tags stack, the info list puts each term above its value, the warning alert and its
instruction list wrap, and the masked number stays on one line; at 768 px the two-column info list starts and the
alert keeps its inset; at 1440 px the narrow column is centred with the same anatomy. No horizontal scroll at 320,
390, 768 or 1440 px; the long land-title heading wraps inside its column; the read-only notice and the fields keep
their order; without JavaScript the default `cni` is the complete page and the switcher only reveals another state.

**#601 assumptions.** (1) The prototype writes the masked string directly, as the brief says; production computes it
on the server for every client that reads the document, so no client ever receives the full number. (2) The samples'
holders and dates are synthetic, and the masked values (`•••• 6789`, `•••• 4471`, `•••• 8215`, `•••• 9021`) stand in
for the real last four; no full number is stored in the prototype. (3) The document page's Pages, Renommer and
Supprimer sections are outside this delta and are not redrawn; the page renders the header and the *Données lues*
section, which is where the mask lives. (4) `short-number` and `land-title` are review samples of the two template
branches (AC-4, AC-3), not new screens. (5) The page's back link points to the mandate sample the document belongs
to; production derives it from the document's mandate. (6) The page has no new read, endpoint, DTO or migration.

**This slice — story #629** (the offer page names its parties, always shows the listing and drops the signatures and
the relayed refusal; PRD-001 §6 *Screens*, §7 *Roles, data & permissions*; approved product decisions of 2026-12-08).
The #514–#601 prototype is the approved baseline and is not redesigned: `offer-a.html` and `offer-b.html` keep their
shell, their state panels, their sheet sections and their danger zones, and `mandate-listing.html` keeps its grouped
cards, its offer lines and its closed lists. The delta:

- **Les parties at the offer level.** A new `offer-sheet` section, headed *Les parties*, opens the sheet directly
  above *Conditions de l'offre*, on both agent pages, in the order seller, seller's agent, buyer, buyer's agent.
  Customers show their names with the offer's kind wording — *Propriétaire* / *Locataire* for a rental, *Vendeur* /
  *Acheteur* for a sale. Each agent is a **plain parties row exactly like the customers'**: the same
  `.review__item` with a `<dt>` role (« Agent du propriétaire » / « Agent de l'acheteur », the sale's « Agent du
  vendeur ») and a `<dd>` holding the agent's full name in normal weight, then the shipped light-blue button
  `<a class="btn btn--secondary btn--compact">WhatsApp</a>` — **no icon**, never a phone number, its `aria-label`
  naming the agent so repeated buttons stay distinct. **No agent card, no avatar/initials box, no bold name, no card
  border or inset** — the user rejected the boxed `agent-card agent-card--standalone` treatment at the gate
  (2026-12-08), then asked for the light-blue button without the icon (same day). **An agent is
  not shown when it is the signed-in agent**: on A's page the buyer's agent (A) is omitted, on B's page the seller's
  agent (B) is omitted, and on the own-inventory sheets both agents are omitted so only the two customers show. No
  party is shown on a state without a sheet (`empty`, `denied`, `unknown`, `unavailable`): those pages carry no offer.
  The cast is the prototype's synthetic one: seller **Mme Ngo Bassong**, buyer **Sandrine Eboa**, seller's agent
  **Marlyse Tchana**, buyer's agent **Clarisse Mbarga**; the WhatsApp buttons point at the synthetic `wa.me` samples
  the listing and mandate pages already use. The plan will change AC-3 from the shared `fragments/agent-card` to this
  plain parties row with the light-blue WhatsApp button; this note is the record of that change.
- **The parties leave the terms.** The *Votre client* row (A) and the *Acheteur* row (B) are gone from *Conditions de
  l'offre*, which now holds only the offer's terms.
- **The deadline's label.** *Réponse attendue avant le* becomes *Réponse attendue avant* on both pages, in every
  state that shows it (`with-owner`, `with-owner-own`, `with-owner-sale`, and the relay forms the earlier slices
  sampled, which this delta removes). The customer page keeps its own label; it is out of this delta.
- **L'annonce always shows.** On `offer-a.html`, the unreadable-listing state (`draft-listing-unreadable`) keeps the
  *L'annonce* section and swaps its facts and asks for *L'annonce n'est pas disponible pour le moment.* rather than
  hiding the section; `prototype.js` toggles the pre-rendered comparison and message, and still does nothing but reveal
  a state. The `closed-by-acceptance` page, which carries no sheet (the sheet belongs to the accepted offer), gets its
  own *L'annonce* section: A's competing offer is on listing 3021, read for the closed offer only as a reason, so the
  section says *L'annonce n'est pas disponible pour cette offre close.*; B's competing offer is on listing 3012, still
  readable under offer, so B's section shows the listing's facts and asks. The section never disappears. Both
  closed-by-acceptance pages also render *Les parties* for their own offer, above *L'annonce*: the page holds no sheet
  for that offer, so the parties sit in a state-level section instead of the sheet's.
- **Signatures leave the offer pages.** Every `offer-signatures` section is removed from `offer-a.html` and
  `offer-b.html`; the state panels keep their own dates (the buyer's and owner's approval dates where the panel has
  them, the refusal date, the declaration date). `offer-customer.html` keeps its signing card and proof, and
  `offer-pdf.html` keeps both signatures: those two pages are untouched.
- **The relayed refusal's actions leave.** *Mon client refuse* is gone from A's `with-owner-own` panel and from B's
  `to-send-own` panel; the #590 danger zone and its reason form are gone from every B state; A's in-panel relay
  confirmation is gone. The now-dead states `relay-form` and `relay-form-sale` (B) and `relay-form-own` (A), their
  index rows and the `refused-relay` flash are removed. `refused-own` stays: a refusal relayed before this change
  reads as relayed in the history (*Vous avez relayé le refus de votre propriétaire le 10 déc. 2026, pour son
  compte.*), read-only, with only *Faire une nouvelle offre*.
- **The badges.** *Clôturée* becomes `status-tag--success` (`closed` and `closed-sale` on **both** pages; B's closed
  offer no longer reads *Acceptée*, which stays the `approved` state's badge). The fallen-through offer's badge reads
  **« Annulée »** with the new `status-tag--error` (the `--error` status-tag variant). Its panel still heads its alert
  *Sans suite* and the alert takes `alert--error` (the danger tone); A keeps *Faire une nouvelle offre*. *Déclarer Sans
  suite* keeps `btn--danger`, and no other state's badge changes. The same tones reach the listing mandate's thread:
  `mandate-listing.html`'s fall-through offer badge reads *Annulée* (`status-tag--error`) and its closed-offer rows
  read *Clôturée* (`status-tag--success`); the fall-through state's own title stays *Sans suite*.
- **The hub.** The hub's intro carries the #629 paragraph and the `#629` marks follow the states they changed: the
  parties on the default and the open accepted states, the always-shown listing, the two new badge tones, the
  historical relayed refusal, the listing mandate's fall-through and closed rows, and the removed relay/signature
  actions; the three relay-form rows are gone.

**#629 states.** `offer-a.html`: `draft` (default; the parties), `draft-listing-unreadable` (the listing unavailable
inside *L'annonce*), `with-owner` and `with-owner-own` (the renamed deadline, no relay on the own sheet),
`accepted` and `accepted-sale` (the parties, no signature section), `closed` and `closed-sale` (*Clôturée* in
`success`), `closed-by-acceptance` (its *Les parties* and *L'annonce*), `sans-suite` (*Annulée* in `error`, the panel's
*Sans suite* alert in `error`), `refused-own` (the historical relayed refusal, no action), `expired`, `denied`.
`offer-b.html`: `to-send` (the fallback, no relay), `to-send-own` (the own fallback, no relay), `with-owner`
(default; the parties, the renamed deadline, no relay), `with-owner-sale`, `approved` (the parties, no signature
section; the badge stays *Acceptée*), `sans-suite` (*Annulée* in `error`, the warning icon like A's), `closed` and
`closed-sale` (*Clôturée* in `success`, no signature section), `closed-by-acceptance` (its *Les parties* and
*L'annonce* with the readable listing), `expired` (no action), `unavailable`, `unknown`. `mandate-listing.html`:
`fall-through` (the offer badge *Annulée* in `error`; the state title stays *Sans suite*), `closed` and `closed-sale`
(the closed-offer rows' badge *Clôturée* in `success`).
Every state is pre-rendered and the switcher only reveals it, so both pages work without JavaScript. The default,
empty/denied, error (listing unavailable), loading (the existing busy states, unchanged) and the 390/768/1440 px
renders are covered.

**#629 reuse (DS-1, DS-2).** No new component and no new token. *Les parties* is one `.offer-sheet` section holding
the shipped `.review.review--reference` list; the customers and the agents are the same `.review__item` rows (a
`.review__term` role and a `.review__value`), so at 390 px each role sits above its value and from 640 px in the two
columns. The agent's value is the full name in the list's normal weight, then the shipped light-blue secondary button
`btn btn--secondary btn--compact` labelled « WhatsApp », no icon, with an `aria-label` naming the agent. The user
feedback at the gate rejected the boxed `agent-card agent-card--standalone` with its avatar and bold name, then asked
for this light-blue button without the icon; no `agent-card` class remains on either page. The badge tones are the
shipped `.status-tag` variants; `.status-tag--error` is the one CSS rule this delta adds, copied verbatim from
`ndopify-partner-central`'s `document.css` (`--color-error-border`, `--color-error-bg`, `--color-error-fg`), which the
prototype stylesheet already declares. The alerts are the shipped `alert--error`. The
removed sections need no CSS change; the `.signature.card` rules stay in `app.css` unused by these two pages, while
the pages that still render proofs — `offer-customer.html`'s `dl.review.signature` and `offer-pdf.html`'s
`.pdf-signature` — keep the shipped `.signature-qr`, `.hash` and their tokens. `DESIGN.md` is not edited here: the
`error` tone on a status badge contradicts the current tone table (*a failure — outcome flashes only*), and the plan
amends that table from this note (approved decision 2).

**#629 journey and risk (UX-1, UX-2).** The flow is A or B reopens an offer between visits to check who is committed
and on which property. The audience and voice are the journey maps' field agents on a phone
(`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`): their core fear is being bypassed and
losing the commission, and the second is handing a document to an unknown platform. The maps cover the contract
journey, not the offer flow; PRD-001 §6 is the source, and §1 records this. The states the flow implies (UX-2) are
the default with an offer, the own-inventory one, the accepted and closed offers, the fall-through, the unreadable
listing, the expired and the denied reads, and the two pages at 390, 768 and 1440 px. The risk points this slice
answers:

| Risk | Where | Design answer |
|---|---|---|
| A cannot tell which customer is which, or who the other agent is | Offer page, every state | *Les parties* names the four roles in one order, the customers in the offer's words, each agent in the standard card with a WhatsApp link. |
| The signed-in agent sees his own identity as a party | A's and B's pages | The signed-in agent's entry is omitted; on the own-inventory sheet both agents are, so only the two customers show — nobody is shown twice, and the page never pretends A is two people. |
| An empty or failed read leaks a party | `denied`, `unknown`, `unavailable`, `empty` | Those states render no sheet, so no party appears before an offer is readable. |
| A closed or unreadable listing loses the property, or the deal's parties | `closed-by-acceptance`, `draft-listing-unreadable` | *L'annonce* always renders — the readable listing is shown, the unreadable one is named unavailable in place, never hidden — and the closed competing offer keeps its *Les parties* above it. |
| An ended offer misreads its state on the listing thread | `mandate-listing` `fall-through`, `closed`, `closed-sale` | The fall-through offer badge reads *Annulée* (`error`), the closed offer's *Clôturée* (`success`); the state's own title keeps *Sans suite*. |
| The offer's terms are confused with its parties | *Conditions de l'offre* | The parties have their own section above the terms; the terms keep only price, advance, deposit, term and comment. |
| A dropped *Signature* section loses the trace | Offer pages | The final PDF keeps both signatures and their evidence; the panels keep their own dates; the customer portal keeps its proof. |
| An old relayed refusal looks actionable | `refused-own` | The history says it was relayed, for the owner's account, with only *Faire une nouvelle offre*; no relay action exists anywhere. |
| *Annulée* reads as a failure of the agent rather than the deal | `sans-suite` | The word is the deal's outcome (a status badge in the danger tone, as approved), the panel's *Sans suite* alert states the reversal and the way to re-offer, and the words carry the state, never colour alone. |

**#629 critique (UX-4).** `impeccable detect` ran on `offer-a.html`, `offer-b.html`, `mandate-listing.html`,
`index.html` and `assets/css/app.css`: only the standing findings — *cramped padding* on `.review__item` (DESIGN.md's
`md` block padding on the info list, now also inside the parties rows), *overused font* (Montserrat is DESIGN.md's
body face), *low contrast* on `btn--primary` (white on the brand primary, pre-existing), the monospace `.hash`
(`design-system-font`) and the hub's *em-dash* advisory (house style); no new finding from this delta.
`impeccable shot` ran against the cached Playwright Chromium (`IMPECCABLE_BROWSER`): full-page renders of every #629
state on both offer pages at 390 px, `draft`, `with-owner` and both closed-by-acceptance pages at 768 and 1440 px,
`mandate-listing` `fall-through`, `closed` and `closed-sale` at 390 px, and the hub at 390 and 1440 px. After the
user's feedback the parties treatment was re-rendered at the same widths: at 390 px every row — customer and agent —
puts its role above its value, and the agent's value reads *Marlyse Tchana* (normal weight) then the light-blue
« WhatsApp » button (no icon) on the same line, the button wrapping under the name only when the column is narrow; no
card, border, avatar or bold name remains. At 768 px the list becomes two columns and the name and the button share
the value column; at 1440 px the same column widens. The badge and the alert carry their words; the alert and the
danger zone stay one column. No
horizontal scroll and no new overflow path; the pages are pre-rendered, so the no-JavaScript default is
complete.

**#629 assumptions.** (1) The buyer's agent on B's page is Clarisse Mbarga, the prototype's existing other-agent
sample; A's own row is never rendered, so A's name does not appear. (2) The sale samples keep their own cast: A's
sale (OFF-2026-000041) has seller M. Etoundi and buyer Patrice Owona (the sheet's former *Votre client*), B's sale
(offer 8021) seller M. Etoundi and buyer Georges Nkoulou; the WhatsApp buttons point at the synthetic
`wa.me/237677123456` (Marlyse), `wa.me/237677123457` (Serge) and `wa.me/237677123458` (Clarisse), no real number.
(3) `closed-by-acceptance` has no sheet on either page (its offer is not the accepted one), so its *Les parties* is
a state-level section: A's closed competing offer (OFF-2026-000043, listing 3021) uses the existing synthetic
*M. Etoundi* as seller and *Serge Kamdem* as his agent, with A's client Sandrine Eboa as locataire and A omitted; B's
(OFF-2026-000048, listing 3012) uses Mme Ngo Bassong, Georges Nkoulou as locataire and Clarisse Mbarga as the buyer's
agent, with B omitted. Its *L'annonce* says the listing is unavailable on A (listing 3021 is not read) and shows the
listing on B (3012 is readable under offer). (4) The state is *Annulée* on the badge and in the hub, while the panel
keeps its *Sans suite* alert and the action stays *Déclarer Sans suite*; the two words are deliberate, as approved.
(5) `refused-own` is the historical relayed refusal, and the `refused-relay` flash is removed with the action that
produced it. (6) The only CSS addition is `.status-tag--error`; no `docs/references/design/` file is edited, the plan
records the tone-table amendment. (7) `prototype.js` gains one
reveal pair (comparison content / unavailable sentence); the default render needs no script. (8) The `Signature` sections' removal leaves `.signature.card` in
`app.css` unused by these two pages; it is kept as the shipped proof component's rules for the pages that still render
proofs (`offer-customer.html`, `offer-pdf.html`).

**This slice — story #630** (a match card's visit and offer read the same on both mandates; epic #513, PRD-001 §5/§6,
2026-12-08). The #514–#601 baseline is not redesigned: the page shells, the groups, the card headers, the
co-brokerage block and the agent card, the offer pages and every state stay. The delta is the two fragments inside a
card, one shared layout for each:

- **One layout (AC-1).** Both fragments are `.match-fragment`: column 1 holds line 1 (the decorative icon, the
  linked title — a visit's date and hour, an offer's number, at the hint step — then the status badge, on one nowrap
  row) and line 2 (the additional information at the hint size, its inherited top margin removed); the one CTA is the
  shipped `btn--secondary btn--compact`. Below 640 px every fragment, filled or empty, is one column — the body on
  row 1, the CTA on its own row 2, right-aligned at its natural compact width (never full width); from 640 px the CTA
  returns to the right-hand column beside the body. An empty state's message is body size at weight 400. No new
  colour, size, radius or spacing value.
- **The counts (AC-9).** #630 removes #557's summary line (`p.section-intro[data-match-summary]`) from every search
  state; a group heading shows its count only when the group holds more than one card, the number of cards rendered
  in that state: in `tracking` and `under-offer` *Nouveaux · Retenus (2)* and *À faire (3)*, the singles *À confirmer*,
  *En attente* and *Sous offre* bare; in `visits-unavailable` *Nouveaux · Retenus (2)*, *À faire (3)* and
  *En attente (2)*, *Sous offre* bare; in `offers-unavailable` *Nouveaux · Retenus (2)* and *À faire (4)*, *À confirmer*
  and *En attente* bare. The listing follows the same rule (*À faire (2)*, *Intéressés (2)*, *En attente (2)*,
  *Intéressés (6)* and *Intéressés (4)* stay counted; the singles are bare); every heading was checked against its
  cards in every state. `.section-intro` stays in `app.css` for the hub's intro.
- **The visit fragment.** Line 1 is the calendar icon and the visit's date and hour as the linked title (the link
  still opens the visit page), then the visit's badge (`À confirmer` warning, `Confirmée` success, plus `En cours`,
  `Terminée`, `Annulée`, `Expirée` and `Absence` from `VisitRules`); line 2 is the medium with its type icon — a house
  for *Sur place*, a camera for *Visite vidéo* — followed by the countdown sentence for a requested visit. The link's
  visually hidden text names the property (A) or the client (B) and the medium, so repeated visits stay distinct. A
  confirmed visit has no CTA — the title opens it, and the old « Voir la visite » button is gone. The visit badge is
  the hint step with its inline padding at `--space-2`, and the head never wraps. An accepted search
  match with no visit shows the scheduling state only when the mandate can book (APPROVED; `MandateVisitController`
  refuses the other statuses, under offer included): the same breakpoint, the calendar icon and the unlinked
  « Aucune visite » message (body size, weight 400), no badge and no line 2, CTA « Planifier une visite » in the
  right-hand cell from 640 px and on its own row below it (the #509 entry point). On a listing card with no visit, and
  on a search that cannot book, no visit fragment renders at all.
- **The offer fragment.** The title is the linked offer number with its badge; line 2 is the compact price and the
  always-rendered date. The badge keeps `OfferRules`' tones; in particular the draft now reads the rule's neutral
  `Brouillon` instead of the earlier info tone. The one CTA is the next action: « Faire une offre » on a closed,
  re-offerable offer or on an interested match with no offer (A, and only while the mandate can offer); « Ouvrir et
  transmettre » on B's `WITH_AGENT` offer; an open, accepted or refused offer has none. The empty state keeps the same
  breakpoint: the offer icon and « Aucune offre » (body size, weight 400) on the left; below 640 px the CTA for A
  (when he can offer) is on its own row 2, right-aligned, and from 640 px it sits in the right-hand cell; the message
  only for B.
- **Only when interested (AC-7).** The fragments render when the search `match.accepted` / the listing match is
  `ACCEPTED`; a `PROPOSED` (sent, unanswered) client card shows neither (the new *Yannick Fotso* sample), and a
  non-accepted search card (Nouveaux · Retenus) shows neither. A failed offers read shows no empty fragment and a
  failed visits read shows no visit block — an error is never « Aucune offre » or « Aucune visite ».
- **The card header.** A card that renders a visit hides the match tag, so the visit's badge is the card's one status
  (production's `match.visit == null` / `row.visit == null && row.hostedVisit == null` condition); the prototype
  removes the stale *Intéressé* tag from the confirmed-visit cards.
- **The meta line.** The listing card's `p.offer-row__answer` (`ProposalRow.sent`: « Envoyé le … » for a sent,
  unanswered client, « Intéressé le … » for an interested one) and the search card's `[data-match-status]` line now
  sit directly under the card header (the `h4` and its status tag), before the co-brokerage block, the facts/context
  lines and the fragments, on both pages. The search sample uses the listing's sample dates: « Envoyé le 28 oct.
  2026 » on the two visit cards, « Intéressé le 9 déc. 2026 » on the others; the unsent Nouveaux · Retenus cards carry
  no line.
- **Out of scope.** The hosted visit keeps its `visit-detail--hosted` block in production (not sampled, as #596's
  note records); the card grouping, the headers, the send / resend / dismiss actions and the object pages are
  unchanged.

**#630 states.** `mandate-search.html`: `tracking` (the five group headings, counted where over one, requested visit
with its countdown, the bookable mandate's scheduling state, draft, re-offerable refused offer, empty offer,
with-owner and accepted offers, the non-accepted cards without fragments), `under-offer` (no offer fragment offers a
CTA, and no scheduling fragment: the mandate cannot book), `visits-unavailable` (no visit block, the offer fragments
only), `offers-unavailable` (the visit fragments and the bookable mandate's scheduling state, no offer fragment), and
the unchanged `empty`, `unavailable`, `unsigned` and `closed*`. `mandate-listing.html`: `published` (requested and
confirmed visits, the empty offer for the interested clients with none, `WITH_AGENT`, with-owner, refused and
accepted offers, the `PROPOSED` card without fragments; the listing never shows the scheduling state),
`offers-unavailable` (cards and visits, no offer fragment), `visits-unavailable` (no visit block, the empty offer
fragments for the interested), `under-offer`, `fall-through`, and the unchanged `closed*` (offer rows only). No
search state has the summary line; a group heading on either page carries a count only when it holds more than one
card. No state is
added; the default of each page is the complete no-JavaScript render and `?state=` reveals a pre-rendered one.

**#630 journey and risk (UX-1, UX-2).** The flow and audience are #557's and #596's: A follows the properties his
client accepted, B follows the clients his listing reached, both on a phone, in French, with the maps' core fear of
being bypassed. This story answers the risk that the same deal reads differently on the two sides: one row to scan
(icon, title, badge, one hint line, one action), the title — not a second view button — is the way into the object,
and the one CTA is always the next move. The risk points answered: a view CTA competing with the action (removed);
the only booking entry point lost (kept as the scheduling state where the mandate can book, hidden where it cannot);
B asked to offer (the empty state has no CTA for B); a refused/expired offer losing its re-offer action (kept on the
closed re-offerable fragment); a failed read looking like an empty state (no empty fragment on `offers-unavailable`);
the CTA colliding with a long title on a phone (below 640 px every fragment, empty included, puts the CTA on its own
row under the body, right-aligned; from 640 px it keeps the right-hand column); a long date
or offer title and its badge wrapping (the head is nowrap; at 390 px the longest filled titles ellipsize, the badge
never does). The states the flow implies are the default, the two failed
reads, the under-offer, fall-through and closed pages, 390 / 768 / 1440 px and the no-JavaScript render; the page is
server-rendered and has no loading state.

**#630 reuse (DS-1, DS-2).** No new component variant, colour, size, radius or spacing value. The layout classes are
`.match-fragment` / `__body` / `__head` / `__icon` / `__title` / `__facts` / `__cta`, a page-level composition (like
`.signature-qr` or `.co-brokerage-highlight`) set inside the kind's `.visit-detail` / `.match__offer` wrapper and
built from the `.card` / `.match-card` / `.offer-row__*` card, `.status-tag` (`--warning`, `--success`, `--info`,
`--neutral` from the visit and offer rules), `.btn--secondary btn--compact`, and the existing roles
`--color-surface-alt`, `--color-border`, `--color-info-fg`, `--step-body` (the empty message at weight 400),
`--step-hint` (the title and the badge; the badge's inline padding at `--space-2`), `--space-1…3` and `--target`.
The head is `nowrap` and the title ellipsizes; the facts line resets its inherited top margin. Line 2's medium icon
reuses `.match-fragment__icon` and the shipped `.icon` (a `vertical-align` alignment, no new value). Every fragment,
filled or empty, is one column below 640 px (the CTA on its own row, right-aligned) and two columns from 640 px; the
`--empty` modifier only sets the message to body size at weight 400. No container query; the old `.match-card`
container query, the full-width
phone rule, and the `.visit-detail__when/__timer/__cta`, `.visit-detail--match` grid and
`.match__offer-box/__line/__none/__new` rules are removed. The markup keeps the
production hooks (`data-match-offer*`, `data-visit-*`, `data-match-schedule*`). No `DESIGN.md` change: AC-8's pattern
entry in `docs/references/design/patterns.md` is the implementation's, not the prototype's.

**#630 critique (UX-4).** `impeccable detect` ran on both pages and `app.css`: 27 findings, all the standing ones —
*cramped padding* on `.review__item` (the closed panels' info list, DESIGN.md's own `md` block padding), *overused
font* (Montserrat is DESIGN.md's body face), the monospace `.hash` and the 13 px `.search-stats` line. No new finding
from this delta. Screenshots at 390, 768 and 1440 px with the cached Playwright Chromium covered the default of both
pages, plus the search `under-offer` and `offers-unavailable` and the listing `offers-unavailable` and
`visits-unavailable` at 390 px (the first passes also covered the other failed reads and the listing's
`fall-through`). The shared layout is visibly the same on the two pages; the search page now opens on its first group
heading and its count, with no summary line, and every heading's count (shown only when over one) matches the cards
rendered under it; at
390 px every fragment, filled or empty, is one column, with the CTA on its own row under the body, right-aligned at
its natural width; the date or offer title and the badge sit on one line, and at 390 px the longest filled rows (the
visit date + « À confirmer », the offer number + « Attente du propriétaire ») exceed the 275 px head, so the title
ellipsizes while the badge stays whole; there is no horizontal scroll. On both pages, the sent/interest meta line now
sits directly under the card header, above the co-brokerage block, the facts/context lines and the fragments. At 768
and 1440 px the CTA returns to the right-hand column beside the body. The `under-offer` search sample has no
scheduling fragment; `tracking` and `offers-unavailable` keep it. No fragment carries a « Voir … » CTA — the title is
the link. The reviewer should still glance at a device emulator and with JavaScript off.

**#630 assumptions.** (1) The sample keeps #557's and #596's mandates and cast; #630 adds *Yannick Fotso* as the
`PROPOSED`/unanswered client (AC-7) in *En attente*, which makes the published group *En attente (2)*. (2) The
visit's visible title is its date and hour; the property (A) or the client (B) and the medium sit in the link's
visually hidden text, so repeated visits stay distinct; the CTA's `aria-label` names the action, the object and the
date. (3) Line 2 is one hint line — the medium with its type icon, then the countdown sentence for a requested visit;
the date moved to line 1 and the old timer's clock icon and separate row are gone. (4) The scheduling state reads
« Aucune visite » with the calendar icon, unlinked, no badge and no line 2; it renders only on a bookable search
mandate (the `tracking` and `offers-unavailable` samples, both Actif), never on the listing or the `under-offer`
search. It keeps the #509 entry point; the prototype's `visit.html` is the stand-in for
`/mandates/{id}/visits?match={id}`. (5) B's interested client with
no received offer now shows the empty offer fragment (message only), a change from #596's no-line rule, as AC-6 asks.
(6) The hosted visit is out of scope and not sampled; its production block is untouched. (7) The card-header tag is
hidden exactly when the card renders a visit, including the confirmed-visit cards whose sample still showed
*Intéressé*. (8) `offers-unavailable` renders no empty fragment and `visits-unavailable` no visit block; the
failed-read states keep their own card sets. (9) No production template, test, server or DTO file is touched;
`DESIGN.md` and its references are not edited. (10) At 390 px the hint-step title and badge still exceed the filled
fragment's 275 px head for the longest samples (the visit date + « À confirmer », the offer number + « Attente du
propriétaire »): the title is nowrap and ellipsizes, the full text stays in the link's accessible name and the badge
is never truncated; no smaller DESIGN.md type step exists, so the ellipsis is the documented fallback. The empty
states follow the same breakpoint (their CTA on its own row below 640 px).

**This slice — story #631** (the e-signature offer page's sign and decision forms drop their headings; epic #513,
PRD-001 §6, 2026-12-08). The #514–#630 prototype is the approved baseline and is not redesigned: the offer page's
shell, its terms sections, the sign-in steps, the confirmation steps and the closed states stay exactly as they were.
The delta removes markup on `offer-customer.html` and adds no CSS:

- **The buyer's forms.** `buyer-sign` (default, rental), `buyer-sign-sale`, `buyer-sign-error` and
  `buyer-refuse-error` lose their `.section-head` — the `h2` *Votre signature* and its `À signer`
  `status-tag--warning` — and the sentence *Lisez les conditions ci-dessus, puis signez-les ou refusez-les.* that
  repeated the sheet above them. Each section keeps its accessible name: `aria-label="Votre signature"`, replacing the
  `aria-labelledby` that pointed at the removed heading. The section still opens with the signature card
  (`dl.review.signature`, whose own `aria-label="Votre signature"` is the #599 markup and stays), then, on the two
  error states, the consent error summary before it — the error states' order is unchanged (summary first, then the
  card, the field error, the consent box, both actions).
- **The owner's forms.** `owner-review` and `owner-review-sale` lose their `.section-head` — the `h2`
  *Votre décision* and its `À décider` tag — and keep everything else, including the `.sign-block` card (border, fill
  and inset) and the buyer's approval sentence that now opens it. The section's accessible name is
  `aria-label="Votre décision"`.
- **Nothing else moves.** The six removed ids (`buyer-sign-title`, `buyer-sign-sale-title`,
  `buyer-sign-error-title`, `buyer-refuse-error-title`, `owner-review-title`, `owner-review-sale-title`) leave with
  their headings and nothing references them. The signature card and its rows, the consent box and its hint, both
  actions, the owner's approval line, buyer name, deadline row, consent box and both actions are untouched. No
  replacement state badge is added (grooming decision): the page title and the card's deadline row carry the state.
- **The top gap (AC-4).** Both forms keep their `--space-4` margin from the section above with the shipped rules
  only — `.form[data-consent-scope]` for the four buyer forms, `.sign-block` for the two owner ones. Measured in the
  browser at 390, 768 and 1440 px: `margin-top: 24px` on all six. `app.css` is unchanged and no new class, token, hex,
  size or rule is added.

**#631 states.** `offer-customer.html`: `buyer-sign` (default), `buyer-sign-sale`, `buyer-sign-error`,
`buyer-refuse-error`, `owner-review`, `owner-review-sale`. The other states are unchanged. The step has no empty or
loading state (the sign and decision forms always render their card, consent and actions; loading stays the submit's
busy state on the pages that have one). Every state is pre-rendered and `?state=` only reveals one, so the default
`buyer-sign` is the complete no-JavaScript render; `offer-sign.js` still only makes the two buyer actions
`aria-disabled` until the box is ticked.

**#631 journey and risk (UX-1, UX-2).** The flow is #515's and #516's: the buyer opens his link, proves his address by
code, reads the offer sheet in full, then signs or refuses; the owner opens hers, reads the frozen sheet and the
buyer's approval, then approves or refuses. The audience and voice are the e-signature journey map's
(`modules/ndopify-esignature/ux/journeys/esignature-journeys.md`) — the two customers, not the agents: the buyer fears
a commitment taken for him, the owner fears deciding without the full offer and a trace. The map covers contract
signing, not the offer flow; PRD-001 §6 is the source, as §1 records. The risk point this story answers is the
redundancy at the moment of decision: the form repeated *Votre signature* / *Votre décision* and the offer's state in
a tag right under a page that already names the offer and a card whose deadline row already says the deadline, and the
buyer's helper sentence told a trained user to read what he had just scrolled through (DESIGN.md › *Field hints*).
Removing both leaves one clear object at the decision point — the proof card or the buyer's approval line, then the
consent, then the actions — with the state carried by the page title and the deadline row instead of a second badge.
The states the flow implies are the two decisions (default), the sale variant of each, the consent error for both
buyer actions, the site without JavaScript, and the narrow viewport (390 px) and 200 % zoom; the action summary is
first in focus order on both error states.

**#631 reuse (DS-1, DS-2).** No new component, variant, class, token or CSS rule; `app.css` is not touched. The
sections are the shipped `.form[data-consent-scope]` (its `--space-4` top margin) and `.sign-block` (its card and
`--space-4` margin), the buyer's box is the shipped `dl.review.signature` from #599, the owner's list the shipped
`review review--reference`, and the form rows, consent `field`/`choice`, `sign-actions` and buttons are unchanged. The
`.section-head` / `.status-tag` markup this delta deletes needs no CSS retirement: `.section-head` and its title class
are shared with other screens and the badge variants stay in the stylesheet.

**#631 critique (UX-4).** `⚠️ DEGRADED: single-context (delegated read-only run)`: Assessment A inline, Assessment B
by the detector; no sub-agent isolation. `impeccable detect` ran on `offer-customer.html` (source) and on the page at
390 × 844, 768 × 1024 and 1440 × 900 for `buyer-sign` and `owner-review`. Source scan: 20 findings, all the standing
ones — *cramped padding* on the info list's rows (DESIGN.md's own `md` block padding, pre-existing), *low contrast* on
`btn--primary` (white on the brand primary, documented and pre-existing) and *overused font* (Montserrat is
DESIGN.md's body face). Browser scan: the same *low contrast* and *overused font* plus two *straggler* advisories on
copy this slice does not touch —
the consent hint's last word and the prototype-only *Prototype :* note — kept as they are (advisory, pre-existing, and
changing the copy is out of this delta). No new finding. The 390 / 768 / 1440 px renders of all six states were
captured with the cached Playwright Chromium (`IMPECCABLE_BROWSER`), plus `buyer-sign` and `owner-review` at 195 px
(390 at 200 %). At 390 px each form is one column — the proof card, the consent and both full-width actions, or the
owner's sentence, list, consent and actions — with no heading, no badge and no horizontal scroll; at 768 px the owner's
list goes to its two columns and the actions sit side by side; at 1440 px the column widens and the actions spread.
The card's top gap reads the same as before (24 px). At 195 px the consent label's long word (*électroniquement.*)
overflows by ~25 px — measured on the pre-#631 markup as well, so it is pre-existing on the shipped consent box, not
this delta, and no CSS rule is in this slice's scope.

**#631 assumptions.** (1) The section's `aria-label` repeats the signature card's *Votre signature* word for word, as
AC-5 asks and as the grooming decision keeps the card's label: the region and the list are announced with the same
name, which is the approved wording. (2) No replacement badge is drawn for either state (grooming decision): the page
title and the owner card's *Réponse attendue avant le* row carry it. (3) The owner's form keeps its `.sign-block` card
and only loses the heading and the badge, as decided. (4) `index.html` is unchanged: no state is added, renamed or
removed, so the hub's existing #515/#516/#518 rows already link every changed state. (5) The static prototype keeps one
page per state; production renders the same section once, with the accessible name on the element the template
labels.

**This slice — story #632** (the mandate page leads with Suivi and shows its listing; epic #513, PRD-001 §5/§6,
2026-12-08). The #514–#630 baseline is not redesigned: the page shells, the header, the contact block, the *Sous
offre* and closed alerts, the group cards (#630), co-brokerage, ownership, documents, *Sa recherche* / *Son bien*
and the danger zone stay. The delta is the page's order and the sections that carry it:

- **The order on an active mandate.** title/toolbar, contact card, the tracker (`ol.tracker.mandate-steps`) and its
  `.mandate-steps__summary`, the activity line directly under the steps and outside any panel, *Suivi des
  correspondances*, *Termes du contrat*, *L'annonce* (LISTING), then the unchanged sections. The prototype keeps the
  contact block out (another slice's), so the tracker follows the title; the default render shows the whole order,
  and the other states stop at the section they change.
- **The activity line (AC-2).** `.search-stats` on a signed search in `APPROVED` only, never in `UNDER_OFFER`; a line
  with no numbers renders nothing (`empty`, `unavailable`). `.listing-stats` on a listing whose listing is published,
  *Sous offre* included; nothing before publication (`no-listing`, `listing-draft`, `listing-sent`). It keeps its
  icon and its visually hidden label.
- **The removed panels (AC-3).** No `.mandate-panel[data-panel]`, no `.mandate-pending`, no *Et ensuite ?*, no
  `.matches__intro`: the prototype pages never had the panels, the search default no longer carries the section's
  intro summary (#630 removed it), and the under-offer state no longer carries a `.search-stats` line.
- **The terms (AC-9).** *Termes du contrat* gains *Envoyé le* and *À signer avant le* while `PENDING_APPROVAL`
  (the passed sample reads *8 déc. 2026 (dépassé)*); *Signé le* / *Valable jusqu'au* once signed; the send page's
  defaults and their note while `ASSIGNED`; a failed read is the shipped note (*Les termes du contrat ne peuvent pas
  être affichés pour le moment.*). *Envoyer au client* / *Renvoyer* stays on the heading's line.
- **L'annonce (AC-5–AC-8).** A LISTING mandate only, directly under the terms. With no listing, one sentence
  (*Aucune annonce : créez-la pour proposer le bien aux clients.*) and the creation control, a real POST. With a
  listing, one card: the first photo (the placeholder *Aucune photo* when it has none, *Photo indisponible* when
  the read fails), « Annonce n° … » linked to the listing's page, the `ListingRules` tag, and the title only once
  published. The heading's one light-blue action is `btn--secondary btn--compact`: *Modifier l'annonce* on the draft
  (`ListingRules.editable` is DRAFT), *Voir l'annonce* on the sent, published and under-offer cards; the creation
  control is the same variant. A search mandate renders no L'annonce.
- **What stays.** The *Sous offre* alert, the closed and cancelled alerts, the group cards (#630), the header,
  contact, co-brokerage, ownership, documents, *Sa recherche* / *Son bien* and the danger zone. The closed and
  cancelled states keep #520's render (no Suivi, no L'annonce, their alert naming the deal) and are untouched.

**#632 states.** `mandate-search.html`: `tracking` (default: steps, `.search-stats`, the five groups, the terms
signed, the unchanged sections), `empty` (no numbers, no activity line), `unavailable` (matches read failed, the
terms readable), `visits-unavailable` / `offers-unavailable` (their line and the terms kept), `terms-unavailable`
(a review alias of `tracking`: the rows give way to the shipped note), `under-offer` (no activity line, the *Sous
offre* alert, the terms signed), `assigned` (the defaults + note), `pending-approval` (*Envoyé le* / *À signer avant
le* + *Renvoyer*), and `pending-approval-passed` (the deadline *(dépassé)*); the `unsigned` and `closed*` baselines
are unchanged. `mandate-listing.html`: `published` (default: `.listing-stats`, Suivi, the terms, the published card
with its title and *Voir l'annonce*, the unchanged sections), `no-listing` (one sentence + *Créer l'annonce*, no
Suivi, no line), `listing-draft` (placeholder *Aucune photo*, number, *Brouillon*, no title, *Modifier l'annonce*),
`listing-sent` (photo, number, *En vérification*, no title, *Voir l'annonce*), `images-unavailable` (a review alias
of `published`: the hero gives way to *Photo indisponible*, the section stays), `empty`, `offers-unavailable`,
`visits-unavailable`, `under-offer` (the line and the card with *Sous offre*), `fall-through`, and the unchanged
`closed*`. No state adds a production component; the default of each page is the complete no-JavaScript render.

**#632 journey and risk (UX-1, UX-2).** The flow and audience are #557/#596's: A follows a search's properties, B
follows a listing's clients, both on a phone, in French, with the maps' core fear of being bypassed. The order this
story fixes answers the risk that the page's first screen is a status lecture rather than the day's work: the
activity and the Suivi come before the contract's terms, and the listing (the object a listing mandate exists for)
is a visible section instead of a folded panel. Risk points answered: a panel hiding the listing (removed); a search
under offer showing activity it no longer has (no line); a listing not yet published showing a false activity (no
line); a title shown for a listing not yet public (title only once published); a failed image read breaking the card
(placeholder, section kept); a failed read looking empty (the shipped note, never empty rows); the contract's dates
lost with the panel (moved into the terms); a published listing offered a *Modifier* it cannot honour (*Voir
l'annonce* on the read-only states). The states the flow implies — default, empty, unavailable, the two failed
reads, the pre-signature views, the no-listing / draft / sent cards, under-offer, the terms' failed read, 390 / 768
/ 1440 px and the no-JavaScript render — are the ones above; the page is server-rendered and has no loading state.

**#632 reuse (DS-1, DS-2).** No new component variant, colour, size, radius or spacing value. The tracker
(`.tracker`, `.mandate-steps*`, `.mandate-progress`, `.mandate-steps__summary`) and the terms' note
(`.section-note`) are ported from Partner Central's `partner-central.css` / `home.css` with the same class names and
tokens; the terms reuse `.home-section`, `.section-head` and `.review--reference`; *L'annonce* reuses the shipped
`.card` with a media inset of its own (0), the 3/2 photo treatment of `.listing-gallery__item`, the house-icon
placeholder, the `.status-tag` tones (`info` *Brouillon*, `warning` *En vérification*, `success` *Publiée* / *Sous
offre*) and `btn--secondary btn--compact`. The listing card is a page-level composition like `.match-fragment` or
`.signature-qr`, not a new `DESIGN.md` variant. The one change to a shipped rule is `.section-note`'s colour: the
production value (`--color-fg-disabled`, #808080, 3.9:1 on white) misses AA, so the prototype reads the note in ink
at the same hint size; the port should carry that fix. No `DESIGN.md` edit.

**#632 critique (UX-4).** `impeccable detect` ran on both pages, `index.html` and `app.css`: 122 findings, all the
standing ones — *cramped padding* on `.review__item` (DESIGN.md's own `md` block padding), *overused font*
(Montserrat is DESIGN.md's body face), the monospace `.hash` and the 13 px `.search-stats` / `.listing-stats` line,
and the hub's em-dash density (French house style). The one new finding, a *low contrast* `section-note`
(#808080 on white, 3.9:1), was fixed by reading the note in ink (see #632 reuse). No screenshot pass: the
environment has no Chrome/Chromium; the 390/768/1440 check is the CSS review at those widths (one column; the
tracker's four marks with the summary under 640 px and four columns above; the listing card one column on a phone and
photo + body from 640 px; the terms and the section heads stack), as #630 recorded. The reviewer should still glance
at a device emulator and with JavaScript off.

**#632 assumptions.** (1) The contact block is another slice's and is not redrawn; the tracker follows the title.
(2) *Modifier l'annonce* is the draft's action; a sent, published or under-offer listing is read-only
(`ListingRules.editable` is DRAFT) and reads *Voir l'annonce* — the story's risk note delegates the wording to the
prototype. (3) A sent listing may already have photos, so its card shows the hero; a draft with no photo shows the
placeholder; a published card whose image read fails keeps the placeholder (the `images-unavailable` review alias).
(4) The listing card's title is the listing's title only once published; before, the card carries the number, its
tag and no title. (5) The later sections are unchanged; the default state shows them compactly to prove the order
(co-brokerage one row and ownership one sentence on the listing — a search mandate has no ownership section —
documents one row, *Son bien* / *Sa recherche* three rows, the danger zone's link), and the other states stop at the
section they change. (6) The contract's *Envoyer au client* /
*Renvoyer* link stands for `/mandates/{id}/contract`; in the prototype it returns to the same state. (7) The sample
mandate dates are the story's (`1/2/8 déc. 2026` for the search, `15/17/19 oct. 2026` and a 20 oct. 2026
publication for the listing), tenant-formatted; the terms' amounts are the sample contract's (5 000 FCFA visit fee
on 204, none on 203). (8) `terms-unavailable` and `images-unavailable` are review aliases of `tracking` / `published`
(the prototype switcher swaps one pre-rendered block), because a full duplicate would add nothing; the default stays
the complete no-JavaScript render. (9) The closed and cancelled states are #520's baseline, untouched. (10) No
production template, test, server or DTO file is touched; `DESIGN.md` and its references are not edited.

---

## 1. Journey and emotional risk points (UX-1)

**The maps.** The flow is read against `modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`
(revision 2026-10-11) and `modules/ndopify-esignature/ux/journeys/esignature-journeys.md`. The public site keeps no
journey map. Both maps cover the *existing* login/KYC and contract-signing journeys, **not the offer flow**: PRD-001 §6
and the 2026-12-04 grooming (updated by decision 13 on 2026-12-05) are the source of this flow. The map owners are the
only ones who edit the maps; this note is the record they can lift from.

The maps' *Context that shapes every screen* still fixes the audience and the voice: field agents on Android, on mobile
data, living on WhatsApp and Mobile Money, with irregular income. Their **core fear is being bypassed** — doing the
visits and then losing the commission — and the product speaks in short French sentences in the vouvoiement.

**Who this flow serves.**

| Persona | Where | What they want | What they fear |
|---|---|---|---|
| **A, the buyer's agent** (Serge) | Partner Central | Turn an interested client into a recorded offer, keep it until he is ready, close at that price | Being bypassed after the visits; freezing the wrong property or terms; losing the trace of what was agreed |
| **B, the listing's agent** (Marlyse) | Partner Central | Relay an offer she did not negotiate, bring the owner's answer back | Being asked to accept for her owner; carrying a refusal with no record |
| **The buyer** (Sandrine / Ariane) | e-signature link | Read exactly what he commits to, sign or refuse, keep a copy | A scam, a hidden fee, a commitment taken for him |
| **The owner** (Mme Ngo Bassong) | e-signature link | Decide with the full offer in front of her, keep the proof | Losing control of the property or the rent; a decision with no trace |
| **The public visitor** | Public listing | See the property and ask for a visit | Arriving on a home that is already gone |

**Risk points this slice touches, and the answers in the prototype.**

| Risk | Where it bites | Design answer |
|---|---|---|
| A **offers on a property the customer did not accept** | Match card → form | The match card is the only entry point: the *Offres* thread has no *Faire une offre*, and a match that is not ACCEPTED (e.g. ACTIVE) has no offer box and no action. An accepted match with no offer shows *Aucune offre* and *Faire une offre*; the form's property is that match's listing, with no way to choose another. A stale *Faire une offre* (the match moved on) lands on the *Ce bien n'est pas accepté* locked view, with the way back. |
| A **loses which offer he is editing** | Draft → form | The edit form's heading names the offer number; the property is read-only and says so; the save returns to the same number with a success flash. |
| A **freezes the wrong terms** | Form → draft | The form is only a draft: the offer page states that nothing has left, and the sheet is shown in full before he sends (later story). |
| A **second offer on the same property** | Save | The match card hides *Faire une offre* while an open offer exists; a second attempt is refused by the conflict view, which names the existing offer and links it. Deleting a draft frees the property and the card returns to *Aucune offre* with the action. |
| The **property leaves the market** between the card and the save | Save | A server-rendered locked view, *Ce bien n'est plus publié*, with the way back to the mandate's match cards. |
| The **mandate stops being approved** | Form | The locked view *Le mandat n'est pas actif* says the mandate must be signed and sends the agent back to it. |
| A **shares the wrong document** | Form documents | Only the mandate's extracted figures are shown, the identity documents never appear, and the form says the document itself is not attached. |
| The **match card is stale** (it shows *Faire une offre* while an offer already exists) | Form save | The conflict view names the existing offer and links it; it points to the offer, never to another property. |
| A **loses his place** on a phone | Whole flow | One column at 390 px, visible labels, full-width actions, no hover-only control, every state reachable by URL; the offer box wraps rather than widening the page. |

**#515 risk points, and the answers in the prototype.** The journey is A → send → the buyer's link (sign-in by code)
→ sign or refuse → A told → A withdraws, or the deadline passes. Neither journey map covers it yet; this is the
record the map owners can lift from.

| Risk | Who, where | Design answer |
|---|---|---|
| A **sends the wrong terms**, then cannot fix them | A, draft → send | The confirmation sits above the full sheet and says *Ses conditions ne pourront plus être modifiées*; *Retour* keeps the draft. After the send the page has no edit path, only withdrawal and a new offer. |
| A **does not know how long the buyer has** | A, awaiting | *À signer avant le* (a date, decided 2026-12-05) on the confirmation, in the panel's info list and in the thread row; the buyer sees the same date. |
| A **sends twice** (double tap, two tabs) | A, send | The second send changes nothing and lands on *Attente client* with the *Offre déjà envoyée* warning. |
| A **sends a dead offer** (listing withdrawn, match dropped, mandate ended) | A, send | *Offre non envoyée* says which, with the way back (*Voir les biens du mandat* / *Voir le mandat*); the draft loses *Envoyer* and *Modifier* and keeps its deletion in the danger zone. |
| The buyer **fears a scam** when a link asks for his e-mail | Buyer, signed out | The portal's known steps and wording (e-mail, 6-digit code, *Cette adresse n'est pas la vôtre ? Ne continuez pas…*); nothing of the offer shows before the code. |
| **Someone else opens the link** (forwarded e-mail, shared phone) | Signed-out / other person | No offer data signed out; signed in as someone else: *Offre non disponible* and *Se déconnecter*, no data. |
| The buyer **signs something he did not read** | Buyer, sign | The full sheet in full amounts, the documents' frozen figures with the in-person note, the negotiation-document sentence, then the consent box. *Signer l'offre* and *Refuser l'offre* stay inactive until the box is ticked; without JavaScript, signing or refusing without the box re-renders with the error by the box and in the summary, and records nothing. |
| The buyer **signs a version that changed** | Buyer, sign | The hash mismatch re-shows the offer with *Offre mise à jour — Rien n'a été signé.* |
| The buyer **refuses by mistake** (a tap on the wrong button) | Buyer, refuse | The refusal needs the same consent box as the signature, then its own confirmation step. |
| The buyer **thinks a refusal can be undone** | Buyer, refuse | The confirmation says the offer stops there, *sans retour possible*; the result says his agent may propose a new offer. |
| The buyer **expects a copy** that does not exist yet | Buyer, signed | No PDF promise (#521). The link keeps showing what he signed, under his signature's proof, and the QR opens the public check. |
| A **is not sure the buyer really signed** | A, signed | The signature row: name, date and time, hash and the QR code, which opens the public check page. Never *vérifié*: the code proves the e-mail only. |
| A **loses the property** after a refusal, expiry or withdrawal | A, match card | The closed offer keeps its number and badge on the card, and *Faire une offre* is back beside it. |
| **A late link** after withdrawal or expiry | Buyer | *Offre retirée* / *Délai de signature dépassé*, no action, a way forward (*Contactez votre agent*). |

---

## 2. States (UX-2)

Every screen has a **default** state that renders without JavaScript. *Empty* says why and what happens next; a failed
read is *unavailable*, never an empty list; *loading* is the submit's busy state; *denied* / *locked* are the
server-rendered locked views. Screen 2 is the accepted match's *Offre* card, on the same page as screen 1 (anchor
`#matches-title`); the PRD §6 numbering is kept.

| # | Screen | File | States (`?state=`) | Story |
|---|---|---|---|---|
| 1 | Search mandate — Suivi des correspondances (A) | `mandate-search.html` | `tracking` (default; the five groups *Nouveaux · Retenus · À confirmer · À faire · En attente · Sous offre*, each heading with its count when over one, the visit and offer fragments), `under-offer`, `empty`, `unavailable`, `visits-unavailable`, `offers-unavailable`, `unsigned` | **#557 · #597 · #630** |
|   |   |   | `tracking` also carries the steps and their summary, the activity line under them and the terms signed; `assigned`, `pending-approval`, `pending-approval-passed`, `terms-unavailable` (a review alias of `tracking`) | **#632** |
|   |   |   | `under-offer` (the accepted offer's card in *Sous offre*, the other offers closed by the acceptance, no *Faire une offre*) | **#516 · #557** |
|   |   |   | `closed` (names its offer, its price and both approval dates), `closed-sale`, `closed-legacy` (no offer line), `closed-offer-unavailable` (offer read failed) | **#520** |
| 2 | Match card — Offre (A) | `mandate-search.html#matches-title` | on `offers`: accepted + draft (`#match-9008`), accepted + no offer (`#match-9011`), non-accepted + no action (`#match-9014`); on `offers-deleted` / `empty`: accepted + no offer, action back | **#514** |
|   |   |   | open offer, number + badge, no action (`#match-9008-sent`, `#match-9008-signed`); closed offer, number + badge + *Faire une offre* (`#match-9008-client-refused`, `-expired`, `-withdrawn`) | **#515** |
|   |   |   | on `offers`: accepted + owner-expired offer, number + badge + *Faire une offre* (`#match-2975`) | **#518** |
| 3 | Offer form (A) | `offer-form.html` | `rental` (default), `sale`, `errors`, `no-documents`, `edit`, `edit-sale`, `changed` (stale version), `conflict` (existing offer), `locked-match` (match not accepted), `locked-mandate` (mandate not active), `listing-unpublished` (locked), `listing-under-offer` (locked: the mandate is under offer, #556), `saving` (busy submit) | **#514 · #556** |
| 4 | Offer page — A | `offer-a.html` | `draft` (default), `draft-sale`, `draft-delete`, `draft-delete-sale` (danger zone and its step 2, #527) | **#514** |
|   |   |   | `send-confirm`, `send-confirm-sale`, `send-unpublished`, `send-match`, `send-mandate`, `awaiting-buyer`, `withdraw-form`, `withdraw-form-signed`, `buyer-declined`, `buyer-expired`, `withdrawn`; flashes `sent`, `already-sent`, `send-changed`, `withdrawn` | **#515** |
|   |   |   | `signed` (fallback: search mandate inactive), `signed-listing`, `signed-unpublished`, `signed-generic` (the four fallback handoff failures; each titled *Signée par votre client*, keeps *Envoyer à l'agent du bien* and *Retirer l'offre*), `with-b`, `with-b-own`, `withdraw-form-with-b`, `withdraw-form-own` (the fallback chain) | **#552 · #592** |
|   |   |   | `refused-own`, `accepted`, `refused`, `accepted-sale`, `closed-by-acceptance` | **#516** |
|   |   |   | `with-owner`, `with-owner-own` (the normal post-signature states since #592; #518 adds *Réponse attendue avant le* the deadline), `relay-form-own` (adds the deadline), `expired` (the owner's deadline; *Délai dépassé le*, *Faire une nouvelle offre*) | **#518 · #592** |
|   |   |   | `sans-suite` (the result, with its *Précisions*), `sans-suite-form`, `sans-suite-form-sale` (the confirmation), `sans-suite-form-error`, `sans-suite-form-too-long` (validation), `sans-suite-busy`, `sans-suite-busy-sale` (busy POST); the *Déclarer Sans suite* action on `accepted` / `accepted-sale` | **#519** |
|   |   |   | `withdraw-form-own`, `empty`, `denied` | later |
|   |   |   | `close-confirm`, `close-confirm-sale`, `close-busy`, `close-busy-sale`, `closed`, `closed-sale`; flashes `close-changed`, `close-not-accepted`, `close-not-under-offer`; the close actions on `accepted` / `accepted-sale` | **#520** |
| 5 | Listing mandate — Suivi des correspondances (B) | `mandate-listing.html` | `published` (default; the six groups *À confirmer · Visites à venir · À faire · Intéressés · En attente · Sous offre*, each heading with its count when over one; every interested client carries its newest offer or the empty offer fragment, an offer waiting for B sits in *À faire* with *Ouvrir et transmettre*, the own-inventory card too, and a sent, unanswered client shows neither fragment), `empty` (sent to no client yet), `offers-unavailable` (cards without offer fragments, never *Aucune offre*), `visits-unavailable` (cards without visit blocks) | **#596 · #597 · #630** |
|   |   |   | `published` also carries the steps, the activity line, the terms and L'annonce (hero, number, *Publiée*, title, *Voir l'annonce*); `no-listing` (*Créer l'annonce*), `listing-draft`, `listing-sent`, `images-unavailable` (a review alias of `published`) | **#632** |
|   |   |   | `under-offer` (the accepted offer's card in *Sous offre*, the competing offer closed by the acceptance in *Intéressés*), `fall-through` (active again; the ended offer on its card) | **#516 · #519 · #596** |
|   |   |   | `closed` (the panel names and links the deal's offer, then the slim list of the mandate's offers, newest first), `closed-sale`, `closed-empty` (a legacy close, no offer), `closed-offers-unavailable` (the list unavailable, the panel kept) | **#520 · #596** |
| 6 | Offer page — B | `offer-b.html` | `with-owner` (default; #592: the signature transmitted it, no *Transmettre*), `approved`, `refused`, `closed-by-acceptance`, `forward-error`; `to-send`, `to-send-sale`, `to-send-own` (the fallback, one transmission, no owner deadline; own inventory on `to-send-own`); `denied` (a buyer-signed offer A has not sent, 403), `unknown`, `unavailable` | **#516 · #552 · #592** |
|   |   |   | `with-owner-sale`, `relay-form`, `relay-form-sale` (adds the deadline), `expired` (the owner's deadline; *Délai dépassé*) | **#518 · #592** |
|   |   |   | the danger zone's *Mon client refuse* on `to-send`, `forward-error`, `with-owner`, `expired`, `to-send-sale`, `with-owner-sale`; its reason form on `relay-form` / `relay-form-sale` | **#590 · #592** |
|   |   |   | `sans-suite` (the fall-through; reason and *Précisions*, two signatures, no action) | **#519** |
|   |   |   | `closed` (Location conclue, no action), `closed-sale` | **#520** |
| 7 | Offer page — customer | `offer-customer.html` | `signin-intro`, `signin-intro-error`, `signin-code`, `signin-code-error`, `not-yours`, `buyer-sign` (default), `buyer-sign-sale`, `buyer-sign-error`, `buyer-refuse-error`, `buyer-refuse-form`, `buyer-signed`, `buyer-refused`, `buyer-withdrawn`, `buyer-expired`; flashes `signed`, `refused`, `content-changed` | **#515** |
|   |   |   | `owner-approve-confirm`, `owner-approved`, `owner-refused`, `owner-refuse-form`, `buyer-approved`, `buyer-refused-owner` | **#516** |
|   |   |   | `owner-review`, `owner-review-sale` (adds *Réponse attendue avant le* the deadline), `expired` (shared buyer/owner, no action) | **#518** |
| 9 | Signature check (public) | `verify-offer.html` | `valid` (default), `invalid`, `error` | **#515** |
| 8 | Public listing | `listing-public.html` | `published` (default), `closed` (Loué), `closed-sale` (Vendu) | baseline, confirmed for **#520**; `published` is also the **#519** fall-through state |
|   |   |   | `under-offer`, `under-offer-sale` (visible and visitable, no new offer) | **#517** |
| 10 | Mes mandats (cartes) | `mandates.html` | `cards` (default), `stats-unavailable` | **#534** |
|   |   |   | `under-offer` (the *Sous offre* search and listing after every *Actif* card) | **#550** |
| 11 | Espace agent — Offres | `agent-home.html` | `default` (both groups), `received` (Reçues only), `sent` (Envoyées only), `empty` (the section is not rendered), `unavailable` (the error alert, no group) | **#555** |
| 12 | Listing page (Partner Central) | `listing.html` | `under-offer` (default, another agent's read-only lens: *Sous offre* + the one info sentence), `owner` (the owner's lens: *Sous offre*, verbatim page), `published` (*Publiée le …*, unchanged), `closed` (*Fermée*, unchanged), `locked`, `unavailable` | **#556** |
| 13 | Mandate document — Données lues | `mandate-document.html` | `cni` (default; national ID, extracted, all rows, `Numéro` **•••• 6789**), `passport` (passport, extracted, `Numéro` **•••• 4471**), `extracting`, `uploaded` (the two reading hints, no row), `failed` (one instruction per code, no row), `expired` (warning, fields kept, mask kept), `no-fields` (older payload hint), `short-number` (AC-4: no `Numéro` row), `land-title` (AC-3: another type, `Numéro du titre` unchanged), `closed` (cancelled mandate, read-only, mask kept) | **#601** |
| — | Annex — final PDF | `offer-pdf.html` | `approved` (default, rental), `refused` (the owner's own refusal), `relayed` (a refusal the listing's agent declared for the owner), `sale` (the same layout, sale terms) | **#600** |

**#543** does not add a state ID: it adds the *Signature* section to the signed states of `offer-a.html` and
`offer-b.html` (the list is in *This slice — story #543* above) and leaves the no-signature states without it.

**#629 supersedes two columns of this table for screens 4 and 6**: `relay-form-own` (A) and `relay-form` /
`relay-form-sale` (B) are removed with the relay they carried; no state of either page renders a *Signature* section;
the *Signature* rows above this paragraph are that slice's history. `sans-suite` reads *Annulée* (`status-tag--error`)
with its panel's *Sans suite* alert in `alert--error`, and `closed` / `closed-sale` read *Clôturée* in
`status-tag--success` on both pages. Screen 5's `fall-through` offer badge reads *Annulée* (`status-tag--error`) and
its closed offers list's badges read *Clôturée* (`status-tag--success`). The #629 record below lists the states it
touches.

**Coverage of the brief's required states.** Default, empty, loading, error, success, partial, denied and the
interrupted-and-returning state are all present. #514 adds: the match card's three states (accepted with the draft,
accepted with no offer, non-accepted with no action), the card's action on both accepted matches, and the card's return
to *Aucune offre* after a deletion; the form's validation errors, no-document state, edit, stale version, existing-offer
conflict, match-not-accepted, mandate-not-active and unpublished-listing locked views; the draft's created date and
sheet; the delete confirmation and the deleted thread. The thread's *Brouillon* row is the partial state; the *draft
saved / updated* flash is the success; the conflict and the locked views (unpublished listing, inactive mandate,
non-accepted match, another agent's offer) are the denied states. Mobile is the same markup at 390 px; every screen is
one column and the match cards stack.

**#515 coverage.** Default: the buyer's `buyer-sign`, A's `awaiting-buyer`. Success: `sent`, `signed`, `refused`,
`withdrawn` flashes and the `signed-515` / `buyer-signed` proofs. Error: `buyer-sign-error` and `buyer-refuse-error` (consent;
field error and summary, nothing recorded), the sign-in's throttle and wrong-code messages. Warning (nothing done): `already-sent`, `send-changed`,
`content-changed`. Denied: `send-unpublished`, `send-match`, `send-mandate`, `not-yours`, and the signed-out steps
(no offer data). Closed: `buyer-declined`, `buyer-expired`, `withdrawn`, and the buyer's `buyer-refused`,
`buyer-withdrawn`, `buyer-expired`. Interrupted and returning: the signed-out link → code → the same offer; a link
reopened after an answer says which, with no action (AC-10). Public: `verify-offer.html`'s valid, invalid and
error. Loading stays the submit's busy state (#514 `saving`); no new loading view. Mobile: the same markup, one
column; the signature's QR stacks above its lines when the value column is narrow.

**#516 coverage.** Default: B's `to-send`, the owner's `owner-review`, the buyer's `buyer-sign` (pre-answer, #515).
Success: A's `accepted`, the owner's `owner-approved` alert, B's `approved`, the `buyer-approved` view, the
`forwarded`/`refused-relay` flashes. Warning/closed: `owner-refused`, A's `refused` and
`refused-own`, B's `refused`, the `closed-by-acceptance` states, the `buyer-refused-owner` view. Denied: the baseline's
`denied`, `not-yours`, signed out, and `forward-error` (a transmission that wrote nothing). Partial: B's relay form with
its reason and *Précisions*, the owner's refuse form. Empty: the baseline's `empty` / `unavailable`; no #516 state
invents a new empty list. Interrupted and returning: the owner's signed-out link → code → the review; the buyer's link
after the answer → the outcome only. Mobile: one column; the owner's sign block, the relay form and the closed-offer
info list stack, and the amounts wrap in the info list's value column. Loading stays the submit's busy state.

**#517 coverage.** Default: the under-offer rental (`under-offer`) and sale (`under-offer-sale`), each with the price
card, the *Sous offre* badge, the info alert, the short note, the photos and the visit form; the narrow bar repeats the
price, the badge and the action. Unchanged: `published` (the default, no notice) and the closed `closed` /
`closed-sale` (no notice, no action). Error/denied: a failed read remains the app's 404; the page has no empty list
and no loading view (the visit submit is the baseline's). Mobile: one column at 390 px; the aside is hidden and the
fixed bar carries the state and the action.

**#543 coverage.** Default: unchanged — A's `draft` has no signature, B's `to-send` carries the buyer's block.
Success: every signed state above renders the section, one block per signed signature; the two-signer states render
the same `.signature` markup twice in server order. Empty/no signature: `draft`, `awaiting-buyer`, `buyer-declined`,
`buyer-expired`, `withdrawn`, `closed-by-acceptance` and the send/draft states show no section, QR or hash. Partial:
a signature without a QR renders its details with no link. Narrow/zoom: the block stacks QR above details below
640 px, and the hash wraps. No-JS: the section is server-rendered; B's default `to-send` shows it with the page's CSS
and no script. No new loading or error view.

**#520 coverage.** Default: A's `accepted` / `accepted-sale` (the *Fin de l'offre* zone), B's `approved` (no close
action). Success: `close-confirm` / `close-confirm-sale` (the confirmation), `closed` / `closed-sale` (offer and both
mandates), `closed` / `closed-sale` on both mandates, `closed` / `closed-sale` on B's offer, and the `closed` /
`closed-sale` flashes. Loading: `close-busy` / `close-busy-sale`. Error/refused: `close-changed`,
`close-not-accepted`, `close-not-under-offer` — a warning flash, nothing written, the action still reachable. Denied:
the baseline's `denied` view on `offer-a.html`; no new denied view (a non-owner close is refused without an existence
leak). Partial/empty: `closed-legacy` (no offer line) and `closed-offer-unavailable` (the mandate readable, the offer
section unavailable); an empty offer list is never shown for a closed mandate. Non-JS: the confirmation is a
server-rendered form and every state is pre-rendered, the switcher only reveals it. Mobile: one column at 390 px; the
info list stacks, the danger-zone buttons stack full width, the signature block stacks, and the full amounts wrap.

**#518 coverage.** Default: the open owner states — A's `with-owner` / `with-owner-own` (and the `relay-form-own`
confirmation), B's `with-owner` / `with-owner-sale` (and the relay forms), the owner's `owner-review` /
`owner-review-sale` — each with *Réponse attendue avant le* the date. Closed: A's `expired` (*Expirée*, warning, *Le
propriétaire n'a pas répondu à temps*, *Délai dépassé le* 18 déc. 2026, *Faire une nouvelle offre*, no other action),
B's `expired` (*Délai dépassé*, *Votre propriétaire n'a pas répondu à temps*, the deadline, the relay danger zone's
*Mon client refuse* (#590), no *Transmettre*), the customer's shared `expired` (info alert, *Cette offre a expiré*, no action), the
`mandate-listing` expired row and the `mandate-search` owner-expired row and freed match card. Partial: the expired
offer keeps its number, signatures and history while a new draft can be created on the same match. Denied: the
baseline's `denied` / `not-yours` / signed-out views; the expired customer page shows no offer. Non-JS: every state
is pre-rendered, the switcher only reveals it. Mobile: one column at 390 px; the deadline row stacks under its term,
the thread rows and match cards stack, and the alert's action is full width.

**#592 coverage.** Default: A's `with-owner` / `with-owner-own` (*Chez le propriétaire*, *Transmise au propriétaire*,
the deadline, no withdrawal), B's `with-owner` (*Chez votre propriétaire*, no *Transmettre*, #590's danger zone as the
last section) and the `mandate-listing` default thread (*Attente du propriétaire*). Fallback: the four `signed*` panels
with their named check and *Envoyer à l'agent du bien*, B's `to-send` / `to-send-own` / `to-send-sale` (one
transmission, no owner deadline; `to-send-own` keeps the #527 in-panel refusal), and the `mandate-listing` `to-send`
thread (*À transmettre*, *Ouvrir et transmettre*). Denied/error: B's `denied` on a buyer-signed offer A has not sent,
`unknown`, `unavailable`; the empty thread and `stats-zero` say when an offer appears. Success: B's `with-owner` keeps
the buyer's signature and the transmission date; no state offers *Approuver* on B's side. #590's refusal stays in the
last section on `to-send`, `forward-error`, `with-owner`, `expired` and their sale variants; #592 does not move it into
a panel or an alert. Non-JS: every state is pre-rendered, the switcher only reveals it. Mobile: one column at 390 px;
the panel actions stack full width, the thread rows wrap the title, badge and facts, the owner deadline stacks under
its term, and the danger zone stays last.

**#519 coverage.** Default: A's `accepted` / `accepted-sale` with the *Fin de l'offre* zone, B's `approved`. Success:
`mandate-search` / `mandate-listing` / `offer-b` `sans-suite`, A's `sans-suite` result and the `sans-suite` flash.
Loading: `sans-suite-busy` / `sans-suite-busy-sale`. Error: `sans-suite-form-error` (no reason) and
`sans-suite-form-too-long` (*Précisions* over 1 000), with the summary, the field message, `aria-invalid` and the
answers kept; nothing is written. Denied: the baseline's `denied` view. Partial: *Précisions* is optional; the sample
shows it and the template omits the row when empty. Empty: the baseline's `empty` / `unavailable`; no new empty list.
Non-JS: the confirmation is a server-rendered POST and every state is pre-rendered. Mobile: one column; the choices,
fields, danger-zone buttons and the info rows stack.

**#555 coverage.** Default: the home with both groups (3 received, 5 sent), the count *8 offres à suivre* and the
section intro. Group: `received` (3) and `sent` (5) as review isolations. Empty: no section and no count (the review
note stands where the section would be). Error: `unavailable` keeps the section and the error alert, no group, no
count. Partial: a group is omitted when it has no card; the section stays for the other. Success: the accepted offers
render as *Acceptée* (`success`) with *sous offre* in their date line. Denied: the baseline's `denied` views, not
this screen (the home is the signed-in agent's own page). Mobile: one column at 390 px; the card head wraps the title
and the pill, the facts and context lines wrap, the count pills wrap; no horizontal scroll. Non-JS: the default is the
complete render and the switcher only reveals another state.

**#591 coverage.** Default: the offer page's `draft` / `draft-sale` render the three sections, with *L'annonce*'s
facts and asks; the form's `rental` / `sale` show the ask with the equal delta hidden. Below/above: `offer-form`
`edit`, `errors`, `no-documents`, `edit-sale` and `changed` show the signed compact delta in the error/success tone.
Empty: *L'annonce* is left out on `draft-listing-unreadable` (the offer line keeps *Annonce n° 3012*); *Documents*
reads *Aucun document transmis.* on `draft-no-documents`; `edit-no-listing` shows no ask. Error: the form's `errors`
state keeps the ask and delta; the failed listing read is the page's secondary-read error. Denied/loading: the
baseline's `denied` / busy states, not this slice. Mobile: the form's ask and delta share one row and wrap under the
ask at 390 px; the offer page's three sections stack; no horizontal scroll. Non-JS: the default render shows the
comparison and the static ask/delta; the switcher only reveals another state.

**#632 coverage.** Default: the search `tracking` (steps, activity line under them, Suivi, terms signed, the unchanged
sections) and the listing `published` (same order, L'annonce with the published card). Empty: the search `empty`
(no numbers, no line) and the listing `empty` (a published listing sent to no client); the `no-listing` listing
mandate is the section's own empty state (*Aucune annonce* + *Créer l'annonce*). Loading: none — the pages are
server-rendered; the creation control and the contract link are real posts/links. Error: `unavailable`,
`visits-unavailable`, `offers-unavailable`, `terms-unavailable` and `images-unavailable`; each keeps what could be
read and never shows an empty list for a failed read. Denied: none added (the pages are the agent's own; the
mandate's locked view is #514's). Pre-signature: `assigned`, `pending-approval` and `pending-approval-passed` (no
Suivi, no activity line; the terms carry the defaults or the send/deadline rows and the *(dépassé)* marker).
Under offer: the search `under-offer` (no line) and the listing `under-offer` (line and card kept, *Sous offre*).
Publication: `listing-draft` (no title), `listing-sent` (no title) and `published` (title). Non-JS: each default is
the complete render; `terms-unavailable` and `images-unavailable` are the switcher's one-block swaps. Mobile: one
column at 390 px; the tracker's marks and summary, the listing card and the terms stack; the section heads wrap.

**No *Offres* without an approved search.** A search mandate that the customer has not signed (`unsigned`) has no
*Offres* section, no match cards and no *Faire une offre*: it says the offers open at signature. A LISTING mandate
(screen 5) has no *Faire une offre* and no A-side *Offres* thread: its received offers sit on its client cards in
*Suivi des correspondances* (#596, renamed by #597), and a listing mandate can never draft an offer.

**A failed read is not an empty list.** `unavailable` shows the Offres section's *Offres indisponibles* alert; the match
cards are not shown in that state, because their *Offre* box comes from the same offer read — claiming *Aucune offre*
when the read failed would be false.

---

## 3. Flows walked (PRD §6)

| Flow | Where to walk it |
|---|---|
| **Make an offer — from the accepted match** | `mandate-search.html?state=offers#match-9011` (accepted, no offer) → *Faire une offre* → `offer-form.html?state=rental` (the 9008 / 3012 sample) |
| **Make an offer — set the terms** | `offer-form.html?state=rental` → *Enregistrer le brouillon* → `offer-a.html?state=draft&flash=draft-saved` |
| **Follow the draft from the match card** | `mandate-search.html?state=offers#match-9008` → the linked `OFF-2026-000042` → `offer-a.html?state=draft` |
| **Edit the draft** | `offer-a.html?state=draft` → *Modifier* → `offer-form.html?state=edit` → *Enregistrer le brouillon* → `offer-a.html?state=draft&flash=draft-updated` |
| **Stale edit** | `offer-form.html?state=changed` (the warning, the answers kept, the save still possible) |
| **Delete the draft** | `offer-a.html?state=draft` → the danger zone's *Supprimer le brouillon* → `offer-a.html?state=draft-delete#delete-title` (the form in the same section, the panel and the sheet still above) → *Supprimer le brouillon* (a POST form) → `mandate-search.html?state=offers-deleted&flash=draft-deleted` (the offer is gone from the thread, the card returns to *Aucune offre* + *Faire une offre*) |
| **Existing offer** | `offer-form.html?state=conflict` → the existing offer `offer-a.html?state=draft` |
| **Locked** | `offer-form.html?state=locked-match` (match not accepted), `offer-form.html?state=locked-mandate` (mandate not active), `offer-form.html?state=listing-unpublished` (listing withdrawn), `offer-a.html?state=denied` (another agent's offer) |
| **Send (#515)** | `offer-a.html?state=draft` → *Envoyer au client* → `send-confirm#send-title` (in the panel, the sheet below) → *Envoyer au client* → `awaiting-buyer&flash=sent`; sale: `draft-sale` → `send-confirm-sale#send-sale-title` |
| **Send refused (#515)** | `send-unpublished`, `send-match`, `send-mandate` (the way back, then only *Supprimer le brouillon*); `draft&flash=send-changed`; `awaiting-buyer&flash=already-sent` |
| **Buyer signs in (#515)** | `offer-customer.html?state=signin-intro` → `signin-code` → `buyer-sign`; errors `signin-intro-error`, `signin-code-error`; `not-yours` |
| **Buyer signs (#515 · #592)** | `buyer-sign` → (no box: `buyer-sign-error`) → *Signer l'offre* → `buyer-signed&flash=signed` (proof, QR → `verify-offer.html`); A: `offer-a.html?state=with-owner` (the signature transmitted the offer to the owner; own listing `with-owner-own`); the fallback is `offer-a.html?state=signed` |
| **The signature transmits (#592)** | `offer-a.html?state=with-owner` (*Chez le propriétaire*, *Transmise au propriétaire*, the deadline, no withdrawal) · `offer-b.html?state=with-owner` (B follows, no *Transmettre*, #590's danger zone below) · `mandate-listing.html?state=published` (the client's card in *En attente*, *Attente du propriétaire*) |
| **Buyer refuses (#515)** | `buyer-sign` → tick the box → *Refuser l'offre* (no box, no JavaScript: `buyer-refuse-error`) → `buyer-refuse-form` → `buyer-refused&flash=refused`; A: `buyer-declined` → *Faire une nouvelle offre* → `mandate-search.html?state=offers-client-refused#match-9008-client-refused` |
| **Expiry (#515)** | A: `awaiting-buyer` → `buyer-expired` → `offers-expired#match-9008-expired`; buyer: `buyer-expired` |
| **Withdraw (#515 · #552)** | `awaiting-buyer` → `withdraw-form#withdraw-title`, `signed` → `withdraw-form-signed#withdraw-signed-title`, `with-b` → `withdraw-form-with-b#withdraw-with-b-title`, or `with-b-own` → `withdraw-form-own#withdraw-own-title` → `withdrawn&flash=withdrawn` → `offers-withdrawn#match-9008-withdrawn`; buyer: `buyer-withdrawn` |
| **Check a signature (#515 · #552)** | the QR on `signed` or `buyer-signed` → `verify-offer.html?state=valid`; `invalid`, `error` |
| **The fallback hand-off (#552 · #592 · #596)** | `offer-a.html?state=signed` (fallback only: *Envoyer à l'agent du bien*) → `with-b&flash=sent-to-b`; B: `mandate-listing.html?state=published` → the *À faire* card's *Ouvrir et transmettre* → `offer-b.html?state=to-send` |
| **B cannot read a fallback offer yet (#592)** | `offer-b.html?state=denied` (the server's 403: a buyer-signed offer A has not sent); the failed reads: `unavailable`, `unknown` |
| **The automatic forward failed (#552)** | `offer-a.html?state=signed` / `signed-listing` / `signed-unpublished` (the named check and *Envoyer à l'agent du bien*), or `signed-generic` (a pre-existing signed offer whose checks pass); the withdrawal stays in the danger zone |
| **B transmits to the owner (#516 · #592 fallback)** | `offer-b.html?state=to-send` → *Transmettre au propriétaire* → `with-owner&flash=forwarded`; a refused transmission: `forward-error` |
| **The owner decides (#516)** | `offer-customer.html?state=owner-review` (the frozen sheet above, *Réponse attendue avant le* 18 déc. 2026) → *Approuver l'offre* → `owner-approve-confirm` → *Approuver l'offre* → `owner-approved&flash=approved`; or *Refuser l'offre* → `owner-refuse-form` → *Confirmer le refus* → `owner-refused&flash=refused` |
| **The buyer reads the answer (#516)** | `buyer-signed` → `buyer-approved` (owner approved) or `buyer-refused-owner` (owner refused), read-only, no owner identity or contact, no PDF promise |
| **Owner deadline and expiry (#518)** | the open states: `offer-a.html?state=with-owner` / `with-owner-own`, `offer-b.html?state=with-owner` / `with-owner-sale`, `offer-customer.html?state=owner-review` / `owner-review-sale` (each with *Réponse attendue avant le* the date); past it: `offer-a.html?state=expired` (no action but *Faire une nouvelle offre*), `offer-b.html?state=expired` (the danger zone's *Mon client refuse* only, #590), `offer-customer.html?state=expired` (no action); the mandate pages: `mandate-listing.html?state=published` (the *En attente* card's owner deadline) and `mandate-listing.html?state=closed` (the expired offer in the closed list), `mandate-search.html?state=offers#match-2975` (expired row and freed card); the relay after expiry reuses `offer-b.html?state=relay-form` |
| **Accept (#516)** | `owner-approved` → `offer-a.html?state=accepted`; `offer-b.html?state=approved`; `mandate-search.html?state=under-offer` and `mandate-listing.html?state=under-offer` (both *Sous offre*); `listing-public.html?state=under-offer` is #517's sample, unchanged |
| **Competing offers close (#516)** | `mandate-listing.html?state=under-offer` → the closed offer `offer-b.html?state=closed-by-acceptance` (reason, no action); `mandate-search.html?state=under-offer` → `offer-a.html?state=closed-by-acceptance` (*votre client a accepté une autre offre*) |
| **Own inventory (#516 · #592)** | normal: `offer-a.html?state=with-owner-own` (the signature transmitted it, *Mon client refuse*, no *Approuver*) → `relay-form-own#relay-own-title` → `refused-own&flash=refused-relay`; fallback: `offer-a.html?state=with-b-own` → *Ouvrir l'offre reçue* → `offer-b.html?state=to-send-own` → *Transmettre au propriétaire* (its #527 in-panel refusal stays) → `offer-a.html?state=with-owner-own&flash=forwarded` |
| **Withdraw (own listing, #552)** | `offer-a.html?state=with-b-own` → `withdraw-form-own#withdraw-own-title` (the form in the same section) → `withdrawn` |
| **Relay the owner's refusal (#516 · #590 · #592)** | `offer-b.html?state=to-send` / `forward-error` / `with-owner` / `expired` → the danger zone's *Mon client refuse* → `relay-form#relay-title` (the form in the same last section, declared *pour le compte* of the owner) → `refused&flash=refused-relay`; sale: `relay-form-sale`; A's own listing and B's `to-send-own` keep the in-panel exception: `offer-a.html?state=with-owner-own` / `offer-b.html?state=to-send-own` → *Mon client refuse* |
| **Close (#520)** | `offer-a.html?state=accepted` → the « Fin de l'offre » zone's *Clôturer la location* → `close-confirm#close-title` (the offer, the full price, the listing, what it does; *Retour* keeps the accepted page) → *Confirmer la clôture* → `closed&flash=closed`; sale: `accepted-sale` → `close-confirm-sale#close-sale-title` → `closed-sale&flash=sale-closed`. A slow submit is `close-busy` / `close-busy-sale`; a refused close is `accepted&flash=close-changed`, `accepted&flash=close-not-under-offer` or `sans-suite&flash=close-not-accepted`, with no write and the way forward. The closed offer links to its mandate; `mandate-search.html?state=closed` links back to the offer. |
| **Close at the offer's price — the mandates (#520)** | `mandate-search.html?state=closed` / `closed-sale` (offer link, full price, *Accord de votre client*, *Accord du propriétaire*, close date) → `offer-a.html?state=closed` / `closed-sale`; `mandate-listing.html?state=closed` / `closed-sale` → `offer-b.html?state=closed` / `closed-sale`; the legacy `closed-legacy` and the failed read `closed-offer-unavailable` stay on the mandate page. |
| **Fall through (#519)** | `offer-a.html?state=accepted` → the « Fin de l'offre » zone's *Déclarer Sans suite* → `sans-suite-form#sans-suite-title` (four reasons required, *Précisions* optional and ≤ 1 000, a server-rendered POST) → *Déclarer Sans suite* → `sans-suite&flash=sans-suite`; no reason: `sans-suite-form-error#sans-suite-error-title`; *Précisions* over 1 000: `sans-suite-form-too-long#sans-suite-long-title` (answers kept); slow submit: `sans-suite-busy` / `sans-suite-busy-sale`. Sale: `accepted-sale` → `sans-suite-form-sale#sans-suite-sale-title`. A's search mandate: `mandate-search.html?state=fall-through` (*Actif*, the thread row *Sans suite*, the card *Faire une offre*); B: `mandate-listing.html?state=fall-through` and `offer-b.html?state=sans-suite` (no action); public: `listing-public.html?state=published` (unchanged). |
| **Listing under offer (#556)** | `listing.html` (default: another agent's read-only lens, *Sous offre* + the one info sentence), `listing.html?state=owner` (the owner's lens), the unchanged `published` and `closed`; from an accepted match, `offer-form.html?state=listing-under-offer` is the locked view the `GET` and a refused `POST` render, with *Retour aux biens correspondants*. |
| **The listing's deals, by whose turn (#596)** | `mandate-listing.html?state=published` (the six groups; a card in *À faire* → *Ouvrir et transmettre* → `offer-b.html?state=to-send`, a card in *En attente* → the offer's page, a card in *Sous offre* → `offer-b.html?state=approved`) → `under-offer` (the accepted offer's card and the competing one closed by the acceptance) → `closed` (the panel and the offers list → `offer-b.html?state=closed`); `closed-empty` and `closed-offers-unavailable` are the list's empty and failed reads; `offers-unavailable` and `visits-unavailable` are the cards' failed reads; `empty` is a listing sent to no client. |
| **A mandate document's identity number (#601)** | `mandate-document.html?state=cni` (default, national ID) · `passport` (the other identity type) · `extracting` / `uploaded` (the reading hints) · `failed` (the instructions) · `expired` (the warning, then the masked fields) · `no-fields` (the older payload) · `short-number` (AC-4: no `Numéro` row) · `land-title` (AC-3: the other type, unchanged) · `closed` (read-only). |
| **The mandate page's order (#632)** | `mandate-search.html` (default: steps → activity line → Suivi → terms → the unchanged sections) · `mandate-listing.html` (default: steps → activity → Suivi → terms → L'annonce → the unchanged sections) · `mandate-search.html?state=assigned` / `pending-approval` / `pending-approval-passed` (no Suivi, no line, the terms' defaults or send/deadline rows) · `mandate-listing.html?state=no-listing` / `listing-draft` / `listing-sent` (L'annonce's no-listing, draft and sent cards) · `terms-unavailable` and `images-unavailable` (the two failed reads). |

The prototype's transitions are links (the state switcher) so the chain can be walked in one browser; each link stands
for an action that production posts. The offer form's *Enregistrer le brouillon* is the no-JavaScript form post's
result (post-redirect-get with the flash); the page itself has no production submit. The server's `?delete=1`
confirmation is prototyped as `?state=draft-delete` / `draft-delete-sale`; production renders it from the query
parameter before deleting. A refused save re-renders the form with its answers and a French message, never a lost
submit.

**Sample timeline.** Screen 1's default state samples the mandate **after** the draft was saved: match 9008 (listing
3012) carries `OFF-2026-000042`, match 9011 (listing 3021) is another accepted property with no offer, match 2975
(listing 2975) carries the owner-expired `OFF-2026-000040` and *Faire une offre* again (#518), and match 9014 (listing
3008) is ACTIVE and has no offer action. `offers-deleted` samples the same mandate **after** the draft was deleted:
3012's card is back to *Aucune offre* with *Faire une offre*, and the thread keeps the historical offers. `empty`
samples a mandate with no offer at all. The historical offers sit on other listings (2990, 2985, 2975) so one
non-deleted offer per mandate × listing is not broken by the samples; the conflict state is the intended way to see
that offering again on 3012 while `OFF-2026-000042` exists is refused.

---

## 4. Design system reuse (DS-1, DS-2)

**Tokens.** All colours, spacing, radii, type sizes and the 44px target come from `DESIGN.md`; the stylesheet declares
the Tier-1 values once and the Tier-2 semantic aliases, like `partner-central.css` does. No new hex, size, radius or
spacing value was added. The `--color-*` roles, `--space-*`, `--step-*`, `--target`, `--radius-control`, the primary
glow and the focus ring are the shipped ones.

**Components reused.** Buttons (`btn--primary`, `--secondary`, `--outline`, `--danger`, `--compact`, `aria-disabled`);
alerts (`info`/`success`/`warning`/`error`) and the hint panel; `status-tag` (`--info`, `--warning`, `--success`,
`--neutral`, `--type`) and the public `.badge` (`--info`, `--success`, `--warning`); the info list (`.review`,
`--reference`, `--compact`) with the hairline between rows; the card (white fill, `border-default` keyline, `xl` inset,
square corners); the grey `.mandate-panel`; `.section-head`; form fields (`.field`, `.input`, `.select`,
`.input--textarea`, `.input-unit`, `.field__error`, `.field__hint`, `.field__counter`, `.form__actions`); the
one-option-per-row `.choice` / `.choices` group and `.choice__detail`; the public `.gallery`, `.key-facts`,
`.audit-note`, `.listing-layout`, `.price-card`, `.cta-bar`; the prototype's `.proto-footer`.

**The danger zone (#527).** It is the mandate page's end section, reused (DS-2):

- markup: `<section class="home-section mandate-close" aria-labelledby="…">`, with a `.mandate-panel__title` h2,
  `.mandate-panel__actions mandate-close__buttons` and `form mandate-close__form`;
- CSS: the same class names and tokens as Partner Central's `home.css`. `app.css` adds only the `.offer-sheet ~
  .mandate-close` selector (gap, no separator), since on the offer page the section follows the sheet, not a
  `.home-section`;
- the panel's margin is `.offer-meta + .mandate-panel { margin-top: var(--space-4) }`, which the port adds to
  `offers.css` (`home.css`'s panel has none).

No new component, variant, token or value. The in-panel confirmations reuse `.offer-ending__form`, and the consequence
the action can't undo sits in an `alert--warning` inside it (title + one sentence; the form's fill stays the card's
white). In the prototype, each state's danger zone is its own `[data-screen-bar]` block. Production renders one
section, its buttons and form toggled by `hidden` from the query parameter, as `mandate.html` does. Since #590 B's
*Mon client refuse* is this danger zone on `offer-b.html`, and its form is a `.mandate-close__form` under the kept
heading, not the in-panel `.offer-ending__form`.

**The match card and its offer box.** The match card is the DESIGN.md card with the established list-card content
order — title link, one facts line with the short amount in bold, the listing reference, then the offer section. The
offer section is the **shipped #486/#487 pattern** (Partner Central's `offers.css`): a grey `.match__offer-box` with
the offer line and the light-blue secondary *Faire une offre* at its right, *Aucune offre* when there is none. Its
classes are the shipped ones (`.match__offer`, `.match__offer-box`, `.match__offer-line`, `.match__offer-link`,
`.match__offer-none`, `.match__offer-new`); only the `.match-list` / `.match-card` layout wrappers are page-level
compositions, replacing the removed `.picker-*` ones, and they add no colour, size, radius or spacing value. The
number is shown as the link's text (`Offre n° OFF-2026-000042`) rather than the shipped pattern's hidden number,
because AC-3 asks for the linked number; the box wraps so the longer line still reflows at 390 px and 200 % zoom. If
the design owner wants this as a named DESIGN.md component, it is a design-system change, not a prototype decision.
**#541.** The `none` box leads with the same `.match__offer-icon` (decorative) and shares the filled line's flex rule;
the two variants now differ only in the text, the link and the badge.

**#520 reuse.** The close reuses the #527 danger zone and its in-place confirmation as they are: *Clôturer* is the
normal end (`btn--outline`) beside *Déclarer Sans suite* (`btn--danger`), and the confirmation is the
`.mandate-close__form` with a `.review review--reference` recap. The busy render reuses the `saving` pattern (an
`aria-busy` section, "Quelques secondes. Ne fermez pas la page.", a visually-hidden `role="status"`). The closed
pages are the shipped `.offer-head`, `.offer-meta`, `.alert--success` / `--info` / `--warning`, `.status-tag` and
`.review--reference`; no new class. Amounts are full on the confirmation and every closed-mandate statement; the
mandate budget line stays short. No new token, variant or CSS.

**#518 reuse.** The deadline is one `review review--reference` row (*Réponse attendue avant le* / the date) inside the
existing `.mandate-panel` or `sign-block` info list, beside the transmission date, and one `.offer-row__facts` line on
the threads; the expired states reuse
`alert--warning` on A and B (status `status-tag--warning`, title and one sentence, the info list and the action) and
`alert--info` on the customer page, with `.status-tag--warning`, `.offer-row`, `.match__offer*` and `btn--primary` /
`btn--danger`. The thread row and the match card are the shipped #515/#516 closed-offer markup. No new class, token,
hex, size, radius or CSS; `app.css` is unchanged.

**#519 reuse.** The fall-through reuses the shipped inventory, no new class or value: the accepted offer's
`.mandate-close` zone and its `.mandate-close__form` (the server-rendered confirmation), the `.choices` / `.choice`
group, `.field`, `.input--textarea`, `.field__counter`, `.field__error`, `.form__actions` and the three button colours
(`btn--outline` *Retour*, `btn--danger` submit, `btn--primary` *Faire une nouvelle offre*); the outcome alert
(`alert--warning` on A, `alert--info` on B) with `.review--reference`; the status tags (`warning` on A, `neutral` on
B); the thread's `.offer-row` and the match card's `.match__offer-box`; the shipped `.signature` / `.signature-qr`
block; and the #520 busy pattern (`aria-busy`, the one sentence, a visually-hidden `role="status"`). No DESIGN.md
change; no CSS change.

**#556 reuse.** The listing page reuses the shipped page composition (`mandate-intro`, `listing-origin*`,
`listing-gallery*`, `listing-facts`, `listing-sheet*`, `listing-place*`, `listing-private*`, `listing-amenities*`,
`listing-notes`, `agent-card*`) and DESIGN.md's `review--specs` info-list variant, ported into `app.css` under *#556*
with the same class names and tokens; the ported rules keep the shipped component's own values and add no new token.
The story itself adds no component: the tag is `.status-tag--success` / `--neutral`, the read-only sentence is the
shipped `.hint`, and the form's refusal is the existing locked view (`alert--warning` +
`.mandate-panel__actions`). No new token; no `DESIGN.md` change.

**#592 reuse.** The delta adds no class, token or value; `app.css` is unchanged. #590's `.mandate-close` zone
(`.mandate-panel__title`, `.mandate-panel__actions.mandate-close__buttons`, `.mandate-close__form`) is reused exactly
as approved. The normal states reuse the shipped `.mandate-panel`, `.review--reference` for the transmitted date and
the deadline, `.status-tag--info` for *Attente du propriétaire* / *Chez le propriétaire*, `.status-tag--warning` for *À
transmettre*, `.status-tag--type`, the `.offer-row` thread card, `.section-intro`, `.empty-state`, the shipped
`.signature` block and the `btn--primary` / `--danger` variants. The new `denied` / `unknown` / `unavailable` views are
the app's shipped `alert--warning` / `alert--info` locked pattern (`offer/received.html`), with its copy; no new
component or variant.

**Display rules.** Short amounts on lists and cards, full amounts on the offer sheet, the PDF and every legal-looking
block. Dates with their year, tenant-formatted in production (`TenantFormatter`); one status badge per item plus one
type badge; the badge's tone follows the reader's next action. *Brouillon* keeps the shipped `neutral` tone (it is the
tone the earlier prototype used); if design prefers "in progress", it is `info`. *Votre annonce* / *Annonce d'un
confrère* uses the ink `--type` kind badge, never a status tone.

**#515 reuse.**

- *Envoyer au client* is `btn--primary` in `.mandate-panel__actions`, beside the outline *Modifier*: the page's one
  primary. Its confirmation is `.offer-ending__form` inside the panel (#527's in-panel pattern), `btn--primary`
  submit (sending is final but not destructive) beside *Retour*.
- The refused sends and the 409s are the outcome flash (`alert--warning alert--flash`, title + one sentence + the
  link); the closed states reuse the closed-offer alert (`refused` / `expired` / `withdrawn`) with its info list and
  *Faire une nouvelle offre*.
- The danger zone is #527's `.mandate-close`, unchanged: *Retirer l'offre* on `awaiting-buyer` and `signed-515`,
  *Supprimer le brouillon* on the three refused-send states; none while the send confirmation is open.
- The closed match card's box is the shipped `.match__offer-box`: the offer line (link + badge) and
  `.match__offer-new` together, which the box already wraps.
- The buyer's sign-in reuses `sign.html`'s copy and messages (`OtpLockMessage`, `SignController.CODE_WRONG`) with the
  prototype's `.form`, `.field`, `.input`, `.hint`, `.field__error` and `.form__actions`. The prototype has no
  `.progress` bar (not in its stylesheet), so the steps are titled instead; the port keeps the portal's own bar.
- **Consent gate (decided 2026-12-05).** *Signer l'offre* and *Refuser l'offre* both wait for the one consent box, as
  the contract sign page's *Signer électroniquement* does. It is an enhancement only. The markup renders both buttons
  active, so the page works without JavaScript. `assets/js/offer-sign.js` (the portal's `esignature.js` in
  production) sets `aria-disabled="true"` on both at load and removes it when the box is ticked.
  - The buttons stay focusable and announced, and take DESIGN.md's disabled button style. A click while inactive
    moves the focus to the box.
  - Both are described by the box's hint, *Cochez la case pour pouvoir signer ou refuser. Nous enregistrons la date,
    l'heure et l'appareil utilisés.* (sign.html's consent hint, extended; a consent notice, exempt from *Field
    hints*).
  - **The box's label changed** from *J'ai lu l'offre et j'accepte de la signer électroniquement.* to *J'ai lu l'offre
    et j'accepte d'y répondre électroniquement.*: ticking "j'accepte de la signer" to refuse would contradict the
    refusal.
  - Hooks: `data-consent-scope`, `data-consent`, `data-consent-submit`, on the rental, the sale and the two error sign
    blocks.
- **The no-JavaScript fallback, and the server's check behind the script.** In production *Refuser l'offre* is a
  submit of the same form as *Signer l'offre* (it posts the box), not a link. The server answers a refusal without the
  box with `buyer-refuse-error`, a signature without it with `buyer-sign-error`, and records nothing. A refusal with
  the box opens its confirmation (`buyer-refuse-form`), which carries the consent to its final submit. The
  prototype's buttons are links standing for those submits. Both error states reuse the offer form's error summary
  (`alert--error` with links) plus `.field__error` and `aria-invalid` on the box. The refusal's counter is
  `.field__counter`.
- `verify-offer.html` is `verify.html`'s structure (success / error alert, `review` list, `hint`) in this folder's
  stylesheet, without the download button (no PDF until #521, and no link to the offer).
- **New page-level composition (DS-2 note): `.signature-qr`.** The QR code beside the signer, the date and time and
  the hash. It is the shipped contract signature block (`ndopify-server` `contract/signatures.html`: 96 px QR, then the
  lines) laid out with tokens only (`--space-1`, `--space-3`, `--color-border`); `.hash` is the e-signature portal's
  shipped class, re-declared. No new token or value. Contracts show this block only in the PDF, so no web component
  exists yet: if the design owner wants it named in DESIGN.md (*Signature proof*), that is a design-system change.
- QR placeholder: `assets/images/qr-placeholder.svg`, synthetic and not scannable (PRIV-19); production shows the
  server's QR image of `/verify/offers/{offerId}/{hash}`.

**#515 badge tones** (DESIGN.md *Status badges*: the tone says what the reader must do).

| Label | Tone | Why |
|---|---|---|
| *Attente client* | `neutral` | The customer's move (DESIGN.md: *En attente*). It was `info` in the earlier later-story sample. Confirmed 2026-12-05, on the offer page, the thread and the match card. |
| *À transmettre* | `warning` | "À + infinitif", the agent's next action, which is #516's. Confirmed 2026-12-05: kept for both stories. |
| *Refusée par votre client* | `warning` | Closed, but A can offer again (like an expired match). |
| *Expirée* | `warning` | The same: re-offerable. |
| *Retirée* | `neutral` | A's own act, over. Unchanged. |

**#516 badge tones** (the same DESIGN.md rule; the tone says what the reader must do).

| Label | Tone | Why |
|---|---|---|
| *Chez l'agent du bien* | `info` | In progress, nothing for A to do; B has the move. |
| *Chez le propriétaire* | `info` | In progress, the owner's move; B may relay a refusal. |
| *Acceptée* | `success` | A positive answer; both mandates are under offer. |
| *Refusée* (A's own or relayed) | `warning` | A may make a new offer. |
| *Refusée* (B, and a competing offer) | `neutral` | Over for B; nothing left to do. |
| *Sous offre* | `success` | The deal is parked, the listing stays visible and visitable. |
| *À décider* (the owner's review) | `warning` | The owner has something to do. |

**#518 badge tones.** *Expirée* stays `warning` on A and B (the property can be re-offered, the owner-stage offer can
still be relayed), and the customer page's expired state is an `info` alert, never a status badge (AC-11).

**#592 badge tones.** *Attente du propriétaire* (the received thread) is `info`: in progress, the owner has the move.
*À transmettre* stays `warning` and is the fallback only.

**Document types.** The form uses the real `DocumentType`s and their French labels — *Bulletin de paie*
(`PAY_SLIP`), *Accord de principe bancaire* (`BANK_PRE_APPROVAL`), *Justificatif de fonds* (`PROOF_OF_FUNDS`),
*Contrat de bail* (`LEASE_CONTRACT`), *Facture d'eau ou d'électricité* (`UTILITY_BILL`), *Quittance d'impôt*
(`TAX_RECEIPT`) and *Document* (`OTHER`, with its own title). A mandate holds five documents at most, so **every form
offers at most five, never seven**: the rental sample lists `PAY_SLIP`, `BANK_PRE_APPROVAL`, `PROOF_OF_FUNDS`,
`LEASE_CONTRACT` and `OTHER`; the sale sample lists `BANK_PRE_APPROVAL`, `PROOF_OF_FUNDS`, `TAX_RECEIPT`,
`LEASE_CONTRACT` and `OTHER`. The validation sample keeps four eligible documents plus the rejected identity row
(five rows in all), so the only document error is the identity refusal, never a cap the mandate cannot reach. No
`NATIONAL_ID` / `PASSPORT` is offered.

---

## 5. Privacy (PRIV)

- **No identity document.** The form offers only the mandate's documents; the identity piece appears once, in the
  validation error, as a rejected answer with no figure, file, image, path or storage URL. The error says identity
  documents are never attached. No screen shows one.
- **Extracted figures only.** Each document is a type, a title and its figures; the sheet says the document is not
  attached and the original is presented in person. Never a file, a page, a path or a URL (PRIV-7). A **draft**
  shows the documents' current figures; from the **send** on (#515, decision 6), every page shows the figures frozen
  at sending, and a later re-read or deletion changes nothing.
- **#515, the buyer's page.** Signed out, nothing of the offer. It never names or contacts the listing's agent or the
  owner, and never says the buyer is verified. The *not yours* view shows no offer data. The buyer's e-mail appears
  only masked on the code step (`c•••@exemple.com`, synthetic).
- **#515, the public check.** Only the offer number, the signer's name, the date and time and the hash: no terms, no
  link to the offer, no IP address, browser or salt. The QR placeholder is not a real code.
- **#516, B and the owner.** Both read the buyer's name and the frozen type, title and figures only: never the
  buyer's e-mail or phone, the mandate's other data, an identity document, or a document's file, page, path or
  storage URL. The owner's sheet has the *Données lues sur les documents du mandat. L'original est présenté en main
  propre.* note. B's relayed refusal is recorded for the owner's account with B's identity and time, no owner
  signature and no QR.
- **#516, the buyer reads the answer.** `buyer-approved` / `buyer-refused-owner` show the outcome only: no owner
  identity or contact, no reason or *Précisions*, no decision, no PDF promise. The owner's page never shows the
  buyer's contact, and the buyer's page never shows the owner's.
- **#543, the signature section.** The block shows the signature's record — legal name, date and time, hash and QR —
  never a contact, an identity document or a verified-identity claim. The owner's block is the owner's signature
  evidence: #516's owner data is sample-only, and the legal name is the signature's, not a contact. The QR is the
  synthetic placeholder (PRIV-19).
- **#520, the closed pages.** The closed search and listing mandates read the offer's number, price and two
  signature dates only: the two approval dates are the offering record, not a contact, an identity document, a file,
  a page, a path, a URL, an IP address, a browser or a salt. The closed offer pages reuse the signature section
  already on `offer-a.html` / `offer-b.html` (legal name, date and time, hash, synthetic QR). The confirmation and the
  closed pages add no buyer or owner contact detail and no payment or contract claim. The public closed page shows no
  offer, buyer, owner or mandate data.
- **#518, the deadline and the expiry.** The open pages show a date only, never a contact. B's expired page keeps the
  buyer's name and the frozen figures (the offer it relays), never a contact; A's expired page keeps the offer's
  number, dates and terms; the customer's expired page shows no offer header or sheet, so neither side's identity,
  contact or terms crosses. The thread's expired row shows the buyer's name and the short price, as B's received
  thread already does. No page shows a reminder, a countdown or the owner's e-mail. The owner-expired notification is
  the server's and names the offer number and property, never a figure, comment or contact.
- **#555, the home offers.** A card shows the buyer's name (the agent's own client or another agent's buyer), the
  property type and the neighbourhood, the offer number, the short price, the status and one date. No contact detail,
  document, file, path or URL; the samples are synthetic (PRIV-19). The received group names another agent's buyer,
  as B's received thread already does; the home adds no identity document and no customer contact.
- **#556, the listing page and the form.** Another agent's lens shows the published sheet, the listing agent's card
  (initials, name, WhatsApp link, never a number) and the co-brokerage estimate; never the mandate, the customer, the
  exact position or the activity. The one under-offer sentence names no offer, buyer, owner, price or date. The
  owner's lens is the owner's own page (public link, activity, private location). The form's locked view names the
  property and the state only, and the way back.
- **#592, B's notification and the denied view.** The two notification texts record the buyer's name, the offer's
  number and the property, and B's own received-offer link: no amount, document, comment or contact. The `denied`
  view says only that the offer is unavailable because A has not sent it yet; it shows no term, buyer, document or
  date. The fallback `to-send` page keeps the buyer's name and the frozen figures, as #516's received page already
  does, and never the buyer's contact. #590's danger zone and its reason form add no new data.
- **No other agent's customer.** The match cards show published listings, never a customer's name; the only people
  named are A's own client, the listing agent B (an agent), and, once the owner has signed, the owner's legal name in
  the signature block (the signature's record, never a contact).
- **Synthetic fixtures.** Names, amounts, dates, addresses, offer numbers and documents are invented (PRIV-19). The
  customer names are the PRD's synthetic ones; no phone, e-mail or address of a person appears.
- **No admin view.** The brief's admin role is out of scope; no screen shows a bypass.

---

## 6. Accessibility and responsive checks

- Semantic landmarks, one visible `h1` per state, headings in order; a skip link on every page.
- The match card's title is a heading link; its offer number is a real link and *Faire une offre* is a real link, both
  with the 44px target, so the card works without JavaScript. The status is text in a badge, never colour alone.
- Every field has a visible label; the validation state has a summary with links to the fields, `aria-invalid`,
  `aria-describedby`, the typed answers kept, and the summary first in focus order. The busy state uses `aria-busy`
  and a visually-hidden `role="status"`.
- Statuses carry words, never colour alone; the *Brouillon*, *Intéressé* and *Nouveau* markers are text in a badge.
- 44px targets from `--target`; focus-visible ring from `--color-focus`; no hover-only action. Destructive actions are
  server-rendered confirmations, never `confirm()`.
- 390 px: one column, full-width actions, the match cards and the form inside the page's 16 px gutter; the offer box
  wraps (offer number, badge, action) instead of widening the page. 768 px: the same column widens; 1440 px: the same
  inside the wide column. No page scrolls sideways.
- With JavaScript off, each default state is the complete page; the state switcher is review-only. Every non-default
  state is pre-rendered with `hidden`, so the default is what a no-script browser sees.
- **#516.** The owner's review, the approve/refuse confirmations, the relay form and the buyer's post-answer views are
  server-rendered forms/alerts; every link and submit works without JavaScript. The buyer's answer states are read-only
  text, no control to reach. At 390 px the owner's sign block, the relay form and the closed-offer info list are one
  column; the badges carry their words. No new focus order or target size: the shipped buttons, fields and info-list
  rows are reused.
- **#541.** The empty box's price-tag icon is decorative (`aria-hidden="true"`, `focusable="false"`); *Aucune offre*
  stays the state a screen reader announces, then the *Faire une offre* link. The icon and text share one flex row;
  the link keeps its 44 px target, and the box's existing wrap moves the action below the row at 390 px and 200 % zoom.
- **#543.** The section is `h2` *Signature* then one `h3` per signer, in document order after the *Conditions de
  l'offre* `h2` / *Documents* `h3`; no level is skipped. Each QR link is a single anchor around the 96 × 96 image; the
  image's `alt` is the accessible name (*Vérifier la signature de … (QR code)*, with the page's buyer/owner wording
  and a distinct owner alt), so two links are distinct and no visually hidden duplicate is added. The link is
  keyboard-operable with the page's focus ring; no empty link renders without a QR. The details are at `--step-hint`,
  the name at weight 600, the hash monospace and wrapping anywhere. The block is two columns from 640 px and stacks
  QR above details below it, so 390 px and 200 % zoom reflow with no horizontal scroll. The section is
  server-rendered and present in the default state (B's `to-send`; A's signed states are one switch away), so it
  works without JavaScript.
- **#520.** The close confirmation is a server-rendered form whose submit names the action (*Confirmer la clôture*),
  with *Retour* as the non-final way back; no `confirm()`. The busy render is `aria-busy="true"` with a visually
  hidden `role="status"`. The closed pages keep one `h1`, ordered `h2`/`h3`, one status badge with its word in
  `neutral` (*Clôturée*, *Clôturé le …*), and text errors are the warning flashes (not an `error` status badge). At
  390 px the danger-zone buttons are full width and stacked, the info list stacks, and the full amounts and offer
  numbers wrap; no horizontal scroll. The review switcher only reveals pre-rendered states, so every #520 page works
  with JavaScript off.
- **#518.** The deadline is a `dt`/`dd` row in the info list, so it is announced with its term and stacks above its
  value below 640 px; the state is carried by the status word and the alert text, never colour alone. The expired
  customer page is one info alert with `h1` and no control to reach. At 390 px the thread rows, the match cards and
  the deadline rows are one column; the danger zone's *Mon client refuse* (#590) and *Faire une nouvelle offre* keep
  their 44 px targets and wrap inside their sections; no horizontal scroll. The states are server-rendered and the
  switcher only reveals them, so they work with JavaScript off.

- **#519.** The confirmation is a server-rendered `POST` whose submit names the action (*Déclarer Sans suite*), with
  *Retour* as the non-final way back; no `confirm()`. The four reasons are one `.choices` group with a real
  `<legend>`, and each option is a 44 px row. The validation state puts an `alert--error` summary first in focus
  order, links the field, sets `aria-invalid` and `aria-describedby`, and keeps every answer. The busy state is
  `aria-busy="true"` with a visually hidden `role="status"`. The result, the thread rows and B's page carry the state
  in words (`warning` on A, `neutral` on B), never colour alone. At 390 px the choices, fields, danger-zone buttons
  and info rows stack; the offer number and the *Sans suite* tag wrap inside the card box. Every state is
  pre-rendered, so the pages work with JavaScript off.

- **#555.** The count is a real link with the 44 px target; its name is the number and *offres à suivre*, and it
  points to the section's `h2`. The heading order is `h1` *Espace agent*, `h2` *Offres*, `h3` *Reçues* / *Envoyées*,
  `h4` per card, no level skipped. Each card has one real link carrying the offer number and the short price; the
  status pill carries its word; the date line and the context line are text. The card head wraps at 390 px. The
  empty state renders no section and no count; the failed read uses `role="alert"` and no group. Both are
  server-rendered, so the default works with JavaScript off.

- **#556.** The tag is a status pill carrying its word (*Sous offre*, *Publiée le …*, *Fermée*), never colour alone;
  the read-only sentence is one `.hint` whose icon is `aria-hidden`, so it is announced as text once. The heading order
  is the listing `h1`, the section `h2` (*À propos de ce bien*, *Détails de la propriété*) and the sheet's `h3`
  blocks; no level is skipped. The gallery images carry their alt, the agent card's WhatsApp link its accessible name,
  and the sheet is a real `<dl>`. At 390 px the head wraps the tag under the title, the gallery is the shipped
  swipeable strip, the agent card keeps its three columns without overflow, and the spec rows stack the term above the
  value. At 195 px (390 at 200 % zoom) the longest fact wraps instead of widening the page. The form's locked view is
  an `alert--warning` with a real link back and no form control. Every state is
  pre-rendered, so the default works with JavaScript off.

- **#592.** The default B page is `with-owner`: one `h1`, the panel `h2`, then the *Signature* `h2` and #590's danger
  zone `h2` last; the status word is in the badge. The fallback `to-send` keeps the primary *Transmettre* in the panel
  and #590's danger link in the last section, both real links; the `denied` / `unknown` / `unavailable` views are one
  `alert--warning` / `alert--info` with a real link back and no form control. The thread's *Attente du propriétaire*
  and *À transmettre* badges carry their words. At 390 px the panels and their actions stack full width, the thread
  title, badge and facts wrap inside the card, the deadline row puts its term above the value, and #590's danger zone
  stays last. Every state is pre-rendered, so the default works with JavaScript off.

- **#599.** The signer details stay a real `<dl>`, its terms and values, grouped by `aria-label="Votre signature"`
  under the section's `h2` and status badge; the section is a `<section aria-labelledby>` with no card, so the heading
  and the card's place in the reading order are unchanged. The card adds no focusable element, so the tab order is
  unchanged — the consent box, then *Signer l'offre*, then *Refuser l'offre*. Its rows stack the term above the value at
  every width, the fill is `--color-bg-subtle` with a `--color-border` keyline and `--color-fg` text on it (well above
  4.5:1), and the card's values wrap at 390 px. The four states are pre-rendered and the consent gate is the portal's
  enhancement, so without JavaScript the card, the box and both actions render.

- **#632.** The tracker is an `ol` in a `section` with a visually hidden `h2`; each step carries its `data-state` and
  the current one `aria-current="step"`, its name and date are text, and the summary is `aria-hidden` (the steps'
  own text stays for screen readers; the summary is for sighted users under 640 px). The activity line keeps its
  decorative icon (`aria-hidden`) and its visually hidden *Activité de la recherche* / *Activité de l'annonce*
  label. The terms are a real `dl` with `dt`/`dd`; the deadline's *(dépassé)* is text, never colour. L'annonce's
  heading action is a real link (or the creation form's real submit), the card's number is a link, the tag carries
  its word, and the photo's alt names the property (the placeholder is text, *Aucune photo* / *Photo indisponible*).
  The heading order is `h1`, the progress `h2` (visually hidden), the section `h2`s and the group `h3`/`h4`s, no
  level skipped. At 390 px the tracker is four marks with the summary under them, the listing card is one column
  (photo then body) and the terms stack; from 640 px the steps are four columns and the card is photo + body; no
  horizontal scroll. The failed-read notes are text, not colour; `terms-unavailable` and `images-unavailable` are
  the switcher's enhancement only, and every default works with JavaScript off.

**Personas walked (UX-5).** The distracted mobile user finds the entry point on the accepted match's card itself, one
column at 390 px, with the action at the right of the grey box and no hover-only control. The keyboard and screen-reader
user gets a heading link per card, a real link for the offer number and for *Faire une offre*, visible focus, 44px
targets and the state in words. The confused first-timer reads *Aucune offre* / *Faire une offre* in place, the form
says the property is the one the client accepted, and every locked view says why and offers the way back. The
deliberate stress tester meets the empty list, the unavailable read, the stale card's conflict and the three locked
views, and the form keeps every answer when the server refuses. For #632, the distracted mobile user reads the steps
and the activity line before the Suivi, and the listing's card before the long sections; the keyboard and screen
reader user gets the tracker as an ordered list with the current step, the terms as a `dl`, and the card's number and
action as real links; the stress tester meets the pre-signature views, the terms' failed read, the no-listing/draft/
sent cards and the failed photo without losing the section.

**#527 pass (UX-4).**

- `impeccable detect` ran on `offer-a.html`, `offer-b.html`, `index.html` and `app.css`. It raised only the
  standing findings in the table below, none from this change.
- Headless Chrome rendered `draft`, `draft-delete`, `accepted`, `sans-suite-form`, `awaiting-buyer`, `withdraw-form`
  (before decision 16 moved them to the danger zone, which now renders like `draft-delete`), `relay-form-own`, B's `to-send` and `relay-form` at 1440 px, and `draft-delete` at 768 px:
  - the danger zone is the last section, after the sheet;
  - its step 2 replaces the sentence and the link, under the kept heading;
  - the in-panel exceptions hold their form inside the grey panel;
  - the submit sits at the right, *Retour* at the left.
- At 390 px the buttons are full width and stacked, by the shared `.mandate-panel__actions` / `.form__actions` rules.
  Headless Chrome lays the page out at its 500 px minimum width and crops it to 390, so the 390 px captures are
  clipped on the right. The reviewer should check that width in a device emulator.
- Seen in the renders and left as it is: the sheet's *Commentaire* breaks where the source line breaks
  (`review__multiline` keeps the source's newlines). That predates this story; the production value has no such
  breaks.

**#515 pass (UX-4).**

- `impeccable detect` ran on `offer-a.html`, `offer-customer.html`, `mandate-search.html`, `verify-offer.html`,
  `index.html` and `app.css`. It raised the standing findings in the table below, plus one new: the monospace hash
  (`design-system-font`). It stands: it is the e-signature portal's shipped `.hash`, monospace so the 64 characters
  can be compared one by one.
- Headless Chrome rendered `send-confirm`, `signed-515`, `send-unpublished`, `draft` at 1440 px, `buyer-declined`,
  `buyer-signed`, `buyer-sign-error`, `signin-intro-error`, `verify-offer` at 768 px, and `offers-client-refused` at
  1440 px:
  - the send confirmation opens in the panel, the sheet below it;
  - the signature row's QR stacks above its lines in the info list's value column at every width, and the hash wraps
    inside it;
  - the closed card's box holds the number, the badge and *Faire une offre* on one row at 1440 px.
- Fixed during the pass: a thread row repeated its badge (*Refusée par votre client le …* → *Refusée le …*); the
  buyer's sheet showed short amounts (now full, an offer to sign); the buyer's comment differed from A's (now the same
  text); the buyer's refusal hint explained the field (removed, the counter gives the limit); `.cta-row` is not in
  this stylesheet (the sign-in steps use `.form__actions`); flashes on the buyer's page moved above the offer head.
- The 390 px check is the same as #527's: Chrome's headless minimum is 500 px, so the reviewer should look at 390 in
  a device emulator.

**Critique (UX-4), #514.** `impeccable detect` ran on the changed HTML files and the stylesheet. Fixed during this pass: the
property picker and every `.picker-*` rule are gone; *Changer de bien* and *Choisir un autre bien* are replaced by the
fixed property hint and the match-card way back; the conflict state points only to the existing offer; the three locked
views each say why nothing can be created and offer the way back; the match card's *Faire une offre* is a real link;
the offer box wraps instead of overflowing; the match cards are no longer drawn in `unavailable` (an error is not
*Aucune offre*). Remaining findings, with why they stand:

| Finding | Where | Why it stands |
|---|---|---|
| White on `primary` at 4.12:1 | every primary button | DESIGN.md documents this brand-token conflict and forbids silently darkening `primary`; a fix is a brand decision |
| Montserrat as the primary face | every page | DESIGN.md's brand typeface; changing it is a brand decision |
| `.review__item` hairline has 8px above the row | all info lists | DESIGN.md's info-list component (`md` block padding); the detector counts it as cramped, but changing it would restyle the shared component |
| Em-dash density (advisory) | hub, offer form | French typographic house style, used in the shipped copy; the detector marks it advisory only |
| The offer box wraps at 390 px / 200 % zoom | match cards | The shipped #486 box is `nowrap` because its link text is the short word *Offre*; AC-3 asks for the linked number, so the box wraps rather than overflow — same tokens, no new component |

`impeccable shot` could not render: the environment has no Chrome/Chromium. The 390/768/1440 pass is therefore a
breakpoint/CSS review plus the detector, not a screenshot pass; the reviewer should open the hub at those widths.

---

## 7. Assumptions and open questions

These are the choices the PRD leaves open; the prototype is the place to confirm or change them.

1. **One sample form for every card.** Every *Faire une offre* link in the static prototype opens the same form
   (match 9008, listing 3012, mandate 204); production passes `?mandate=<id>&match=<id>` and renders that match's
   listing. Match 9011 is the second accepted card whose action demonstrates the entry point; its own listing (3021)
   is not rendered as a separate form.
2. **The match cards' listing links.** All three cards open the same public listing sample (3012); the other reference
   numbers (3021, 3008) are synthetic context, so the prototype does not ship three public pages.
3. **The sample timeline.** The default state is after the draft, `offers-deleted` after its deletion, `empty` with no
   offer at all; the delete lands on the thread and the match card returns to *Aucune offre*. The historical offers sit
   on 2990 and 2985 so the mandate × listing rule is not broken in the samples.
4. **Delete confirmation.** Production renders the confirmation on `?delete=1#delete-title` in the danger zone (#527;
   the panel and the sheet stay on the page) and **POSTs** the deletion to its own action, never through a GET link;
   the prototype's confirmation is a real `method="post"` form whose action points at the deleted thread so the walk
   continues. The state switch uses `?state=draft-delete` (rental) and
   `draft-delete-sale` (sale). Deletion is definitive and frees the property, as AC-9 and decision 13 say.
5. **Draft tone.** *Brouillon* keeps the earlier prototype's `neutral` badge. If design reads it as "something to do",
   `info` is the tone the badge table gives a state in progress.
6. **Property read-only.** A draft's property cannot change (AC-8): to offer on another property the agent deletes the
   draft and makes a new offer from that property's accepted match. The draft page and the edit form say so in one
   sentence each.
7. **Comment overflow.** The error sample keeps a 1 457-character comment (counter `1 457 / 1 000`) so the field error
   and the summary are visible; a real browser would block the extra characters on input, but the server still checks
   a crafted post.
8. **Identity-document error.** The error is shown as a rejected answer (a checked, flagged fifth row with no figure),
   alongside four eligible documents, so the only document error is the identity refusal — never a five-document cap,
   which the mandate cannot reach. It exists to make AC-7's refusal visible, not to suggest the form ever offers an
   identity document.
9. **Sale sample.** The sale offer `OFF-2026-000041` has its own form, edit and delete states; it is a second sample,
   not a second full state matrix. Its synthetic match/listing is not prototyped as a separate mandate page, so its
   back link returns to the rental mandate page's match cards. The other later-story samples (buyer, B, owner, public)
   are unchanged in behaviour and only carry the new offer numbers.
10. **The non-accepted match.** It is ACTIVE and reads *Nouveau* (`MatchRules`'s info tag), with no offer box and no
    action. ACTIVE, PROPOSED, EXPIRED and REJECTED all behave the same on the card; only ACCEPTED gets the box.
11. **The conflict is reachable from a stale card.** The card hides *Faire une offre* while an open offer exists, so
    the conflict view is what a stale card (or a direct URL) meets on save; it names the existing offer and links it.
12. **Unavailable hides the match cards.** The section's *Offre* box comes from the same offer read as the thread;
    showing *Aucune offre* there after a failed read would be false. The error is shown once, in the thread.
13. **Later-story copy and links.** *Envoyer à mon client*, *Sous offre*, *Sans suite* and *Clôturer* remain on the
    later-story states' pages; they are not actions of #514 and the draft page does not show them. The later states'
    *Faire une nouvelle offre* returns to the mandate's match cards (the default sample); the later stories add the
    closed-offer variant of the card (the latest offer plus *Faire une offre*, which #486 ships), which this slice does
    not prototype.

14. **#527, one sentence per state.** The sentences are the designer's, for approval at this gate. A dropped
    detail is either a row of the panel's info list (date, reason, comment) or said by the next screen. For example,
    a new offer's need for a new client approval is said on the withdrawal confirmation.
15. **#527, the relay refusal is not in the danger zone (superseded for B's page by #590).** *Mon client refuse* /
    *Déclarer le refus de mon client* record the owner's answer. That answer is the decision the page exists for, so
    #527 kept them beside *Transmettre* (DESIGN.md exception *the page exists for that decision*). **#590 reverses this
    for `offer-b.html`**: the refusal is the page's last section, the danger zone, and the panel keeps only the state
    and *Transmettre au propriétaire*; the in-panel exception remains only on A's own listing (`offer-a.html`). The form
    stays `btn--danger` and two steps, rendered in the danger zone under the kept heading; the prototype samples it as
    `relay-form` (rental) and `relay-form-sale` (sale) after the *Signature* section.
16. **#527, the withdrawal is always in the danger zone (decided 2026-12-05; scope moved by #552).** *Retirer l'offre*
    and its confirmation sit in the danger zone while the offer is `AWAITING_BUYER`, `BUYER_SIGNED` or `WITH_AGENT`:
    `awaiting-buyer` (`withdraw-form`), the `signed*` fallbacks (`withdraw-form-signed`), `with-b`
    (`withdraw-form-with-b`) and `with-b-own` (`withdraw-form-own`). The page doesn't exist for the withdrawal
    decision, so DESIGN.md's exceptions don't apply. From `with-owner` onward there is no withdrawal and no section. On
    `awaiting-buyer` the panel keeps only its sentence and has no action.
17. **#527, Sans suite on a sale.** `accepted-sale` gets its own confirmation, `sans-suite-form-sale`, so *Retour*
    returns to the sale. B's sale samples now open the sale relay form (`relay-form-sale`) instead of the rental one.

18. **#527, Clôturer in the danger zone (DESIGN.md e744ae42).** The normal end shares « Fin de l'offre » with
    *Déclarer Sans suite*. Its sentence covers both: *Clôturer ferme les deux mandats au loyer de l'offre et Sans suite
    les rouvre, sans retour possible dans les deux cas.* (*au prix de l'offre* on a sale). `close-confirm` loses
    `data-nosheet` and opens in the zone like the other confirmations. Because the rental has a confirmation, the sale
    gets its own, `close-confirm-sale`, which replaces the direct `accepted-sale` → `closed-sale` link and supersedes
    assumption *e* below. Each step names its action under the shared heading (*Clôturer la location ?*, *Déclarer
    Sans suite ?*).

**#515 assumptions and questions.**

19. **The deadline shows a date only** (*À signer avant le 16 déc. 2026*), on A's page, the send confirmation, the
    thread and the buyer's page (decided 2026-12-05), like the contract sign page. The send, signature, refusal and
    withdrawal stamps keep their time. Which instant of that day the server takes as the cut-off is the plan's call;
    the page says only the date.
20. **The send confirmation's deadline** is computed when the confirmation renders; the send recomputes it. With a
    date only, the two differ only across midnight. Accepted as harmless.
21. **The refused-send draft keeps only its deletion.** With the listing unpublished, the match no longer accepted or
    the mandate inactive, *Modifier* would be refused too (#514's locked views), so the panel drops it.
22. **The QR on A's page is a link** to the check page, so it works on the phone that shows it; the buyer's is too.
23. **The buyer's confirmation keeps the sheet below his proof** (`data-sheet-after`): with no PDF until #521, the link
    is his only way to reread what he signed.
24. **No contact for A on the buyer's closed views** (expired, withdrawn): they say *Contactez votre agent* without a
    number. The contract sign page gives the agent's WhatsApp; adding it here means the buyer's read carries A's name
    and phone.
25. **`withdraw-form-signed` is now #515's** (no *Envoyer à l'agent du bien* in its panel); the #516 `signed` sample's
    danger zone still links to it.
26. **Sale samples.** The sale gets `send-confirm-sale` and `buyer-sign-sale`; the rest of the #515 matrix is the rental
    only (assumption *j*).

**#520 assumptions.** (1) The confirmation is a server-rendered form; the prototype's *Confirmer la clôture* is a
real submit in that form (its action stands for the production POST), as the delete confirmation is. (2) B's closed
offer keeps the *Acceptée* status
because the offer is still `OWNER_APPROVED`; the *Location conclue* / *Vente conclue* alert and the closed mandate
carry the deal's end. (3) The two approval dates are the offer's two signed signatures; a legacy mandate has none and
shows no offer line. (4) `closed-legacy` and `closed-offer-unavailable` are drawn on A's search mandate; B's listing
mandate uses the same template branch. No question is left open on this delta.

**#518 assumptions.** (1) The dates are the tenant formatter's sample output and the seven days are
`ndopify.offer.owner.ttl-days`; the date is the deadline day, with no countdown. (2) The `relay-form*` samples keep
the open deadline row so the confirmation view shows the same trace; production renders the confirmation inside the
expired panel. (3) The customer `expired` state is shared by the buyer and the owner and carries no date (AC-4's copy
has none). (4) The default `mandate-search` thread gains a fourth historical offer (OFF-2026-000040, annonce 2975) and
its accepted match card, so AC-2's thread row and freed card are visible in the no-JavaScript default; the other
states keep their own threads. (5) The owner's post-relay refusal view is the shipped `owner-refused` template (with
`relayedBy`), not redrawn here; this slice adds the pre-relay expired state. (6) The buyer-stage expiry (#515) is
unchanged and is not shown on B's side (AC-9).

**#519 assumptions.** (1) *Sans suite* is `warning` on A's side (A may re-offer) and `neutral` on B's (over, nothing
left to do), the two-tone rule DESIGN.md states for an expired match versus an expired visit. (2) The result sample
carries *Précisions*; when absent, the row is omitted, not left empty. (3) The confirmation is a `POST` form; the
prototype's submit stands for the production post; the over-1 000 sample keeps a crafted 1 168-character value so the
field error is visible. (4) The sale has its confirmation (`sans-suite-form-sale`) and busy
render (`sans-suite-busy-sale`); its success reuses the rental `sans-suite` result sample. (5) The declaration date is
the server's, tenant-formatted; the sample says 20 déc. 2026. (6) A's thread row and match card keep the same offer number and link
to the same `sans-suite` result. (7) The search mandate's activity line (#534) is not redrawn here. (8) No e-mail or
notification, and the buyer's/owner's e-signature pages are out of this slice.

**#556 assumptions.** (1) The tag replaces the publication date (*Sous offre*, not *Sous offre le …*); the owner's
meta keeps *Mandat n° 203 · créée le 20 oct. 2026*. (2) The AC-3 sentence sits on the read-only lens only; the
owner's lens is today's page with the new tag. (3) The form's copy is the locked pattern's heading (*Ce bien est sous
offre*) plus one sentence (*L'annonce reste visible et visitable, mais n'accepte plus d'offres.*) and the way back;
the recommended wording is kept, split into the pattern's heading and sentence. (4) The agent card's name is not a
link in this prototype; production
links `/agent?id=…&back=…`. (5) The collapsed owner-only verification disclosure is not redrawn. (6) The page is the
published (or closed) branch; the DRAFT / sent checklist page is unchanged. (7) `locked` / `unavailable` sample the
existing failed reads. (8) No new read: the page branches on `Listing.underOffer`, as #516 and #517 do.

**Decided at the 2026-12-05 review.** *Attente client* is `neutral`; *À transmettre* stays `warning`; the signed
panel's sentence stays (*Sandrine Eboa a signé ces conditions, qui ne changent plus.*); the deadline is a date only;
*Signer l'offre* and *Refuser l'offre* both wait for the one consent box (enhancement, with a no-JavaScript error for
each); `verify-offer.html` shows only the offer number, the signer, the date and time and the hash, never the terms. No
question is left open on this delta.

**Carried over for the later stories** (unchanged from the first prototype pass; kept so the whole PRD's record
stays in one place):

| # | Assumption |
|---|---|
| a | A → B is labelled *Envoyer à l'agent du bien* (the PRD names *Envoyer au client* and *Transmettre au propriétaire*, not A → B). |
| b | A may withdraw a draft, an awaiting-buyer offer and a buyer-approved one; withdrawal stops once B has it. |
| c | The owner's refusal reuses B's four reasons (*Prix*, *Conditions*, *Bien indisponible*, *Autre*) and an optional comment. |
| d | The final PDF names only the buyer (*Le propriétaire du bien, identité non reproduite*); if the owner's copy must name the owner, the one PDF becomes two variants. |
| e | The sale close reuses the rental's two-step confirmation (`close-confirm-sale`, now #520; the earlier direct `accepted-sale` → `closed-sale` link is gone). |
| f | The e-signature link/code step is the shipped `sign.html` OTP step; the prototype starts on the offer, signed in. |
| g | *Sous offre* is `success` (the deal is parked; the visitor has nothing to do and the visits continue). |
| h | The public visit action keeps the shipped *Contacter l'agent* popup; the prototype shows an inline visit block so the "keeps taking visits" state is visible. |
| i | The owner's seven-day deadline is #518's: #516 showed no date, no countdown and no deadline copy (the answer was only said to be awaited); #518 adds the date-only deadline to the open states and the expired state. |
| j | The rental offer carries the full state set; the sale samples cover the form, the buyer and owner decision, acceptance, closing and the public states, not a second full matrix. |
| k | Story #535 delta (mandate page, `mandate-search.html`, `mandate-listing.html`, `assets/css/app.css`): the Documents, Offres and Biens correspondants intros already share `.section-intro` (`--step-hint`), unchanged. `.offer-row` becomes a bordered card like the production `.doc-row` (`--color-border`, `--color-surface`, `--space-3` `--space-4` padding, `--space-3` under 360 px, first row included, `--space-2` between rows); the match cards use only the `.offer-row__*` children, so they are untouched. The accepted match's offer line gets a leading price-tag icon (`.match__offer-icon`, `--color-info-fg`, decorative). No new token. |

No DESIGN.md token is missing for #543; the `.signature` block is the one new component, and the plan writes its
DESIGN.md record from the note above (AC-11). The other screens reuse the shipped inventory, and the match card's
offer section remains the shipped #486/#487 pattern; naming that box in DESIGN.md is a design-system change, not a
prototype decision.

---

## 8. Files

```
prototype/
  index.html                    hub: every screen and state, #515/#516/#517/#518/#519/#520/#534/#550/#552/#555/#556/#557/#590/#592/#596/#597/#601/#629/#632 marked
  agent-home.html               screen 11 — Espace agent, Offres section (#555: received and sent live offers, count, empty, unavailable)
  mandate-search.html           screens 1–2 — search mandate, Suivi des correspondances (#557: one grouped section, summary line, visit and offer lines, narrow action wrap; #597: the section renamed in every state; tracking, under-offer, empty, unavailable, visits-unavailable, offers-unavailable; #520: closed, closed-sale, closed-legacy, closed-offer-unavailable; #632: steps + summary, activity line under them, terms before the tail, assigned / pending-approval / pending-approval-passed / terms-unavailable)
  offer-form.html               screen 3 — offer form (rental, sale, errors, no documents, edit, edit-sale, changed, conflict, locked-match, locked-mandate, listing-unpublished, listing-under-offer (#556), saving)
  offer-a.html                  screen 4 — offer page, agent A (draft, delete; #527 danger zone; #515 send, awaiting, refused, expired, withdrawn; #516 with-b, with-owner, own listing, accepted, refused, closed-by-acceptance; #518 owner deadline and expired; #519 sans-suite result, confirmation, validation, busy; #520 close-confirm, close-busy, closed and the close flashes; #552 signed fallbacks, with-b and with-b-own, withdraw-form-with-b; #592 with-owner/with-owner-own are the normal post-signature states, with-b and with-b-own the fallback chain; #629 Les parties, the renamed deadline, L'annonce always shown, no Signature section, no relay action, Annulée/Clôturée tones)
  mandate-listing.html          screen 5 — listing mandate, Suivi des correspondances (#596: one grouped section, each card with its newest offer, Ouvrir et transmettre in À faire, co-brokered cards, the closed offers list; #597: the section renamed, no content moved; empty, offers-unavailable, visits-unavailable, closed-empty, closed-offers-unavailable; #516: under-offer; #519: fall-through; #520: closed, closed-sale; #629: the fall-through offer badge Annulée, the closed offers' Clôturée; #632: steps + summary, activity line under them, terms and L'annonce, no-listing / listing-draft / listing-sent / images-unavailable)
  mandates.html                 screen 10 — Mes mandats cards (#534: activity lines with offers, stats unavailable; #550: under-offer search and listing after every Actif card)
  offer-b.html                  screen 6 — offer page, agent B (#516 relay, answer, relayed refusal, closed-by-acceptance; #518 owner deadline and expired; #519 sans-suite; #520: closed, closed-sale; #552: to-send-own; #590: the refusal danger zone in every relayable state; #592: with-owner default, to-send fallback, denied, unknown, unavailable; #629 Les parties, the renamed deadline, L'annonce always shown, no Signature section, no relay action, Annulée/Clôturée tones)
  offer-customer.html           screen 7 — e-signature offer page (buyer, #515: sign-in, sign, refuse, closed; #516: owner review/decision and the buyer's read-only answer; #518: owner deadline and the shared expired view; #599: the sign step's signature card, on the page — the buyer sections are not a card; #631: the sign and decision forms carry no heading, no state badge and no read-the-terms sentence, only their accessible name)
  verify-offer.html             screen 9 — public check of an offer signature (#515)
  listing-public.html           screen 8 — public listing (#517: under-offer rental/sale; #519: published is the fall-through state; closed Loué/Vendu confirmed as the #520 baseline, unchanged)
  listing.html                  screen 12 — Partner Central listing page (#556: under-offer read-only lens and owner's lens; published and closed unchanged; locked, unavailable)
  mandate-document.html         screen 13 — a mandate document's page (#601: the header and Données lues; the identity Numéro always masked; cni, passport, extracting, uploaded, failed, expired, no-fields, short-number, land-title, closed)
  offer-pdf.html                annex — final PDF
  README.md                     this note
  assets/css/app.css            DESIGN.md tokens + the reused components + the match-card layout + #534 cards and lines + #543 Signature section/block + #555 home count/offers + #556 listing page + #557 visit line and 640 px offer-action container query + #596 co-brokerage line + #599 signature card and the buyer sections' top gap + #601 document head and reading + #629 status-tag--error + #632 tracker, terms note and listing card
  assets/js/prototype.js        state switcher (review only; default works without it; hides the back link on a denied/unknown state; #629 swaps L'annonce's comparison for its unavailable sentence; #632 maps `terms-unavailable` and `images-unavailable` onto their page and swaps the affected block)
  assets/js/offer-sign.js       #515 enhancement: Signer l'offre waits for the consent box (esignature.js in production)
  assets/images/                local logo, photo and QR-code placeholders (SVG)
```
