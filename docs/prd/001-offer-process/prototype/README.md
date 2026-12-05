# PRD-001 — Offres sur un mandat · prototype

Static prototype for **PRD-001, Offres sur un mandat** (`docs/prd/001-offer-process/README.md`, §5–§7 and §11).
Eight screens across Partner Central, the e-signature portal and the public site, plus the final-PDF annex.

- **Open:** `index.html` (hub). It links every screen and every state, and marks the states that belong to story
  **#514**.
- **State switch:** `?state=<id>` on a screen. All states are pre-rendered in the page; the default state is the real,
  no-JavaScript render. `assets/js/prototype.js` only reveals the chosen state and the matching offer sheet.
- **Data:** synthetic (PRIV-19); no real person, no contact detail, no identity document.
- **Surface:** French UI, code and comments in English. Amounts are short on lists and cards (`235K FCFA / mois`) and
  in full on the offer sheet and the PDF (`235 000 FCFA / mois`), as DESIGN.md's *Displaying values* requires.
- **Portability:** the CSS, JS, logo and photos are local under `assets/`. The only external reference is the Google
  Fonts stylesheet for Lora and Montserrat (DESIGN.md's brand faces); offline, the declared fallbacks apply and no
  layout depends on the webfont. `assets/images/logo.svg` is a stand-in for the shipped `logo.png`.

**This slice — story #514.** It covers the draft only: the property picker, the offer form, the saved draft (number
`OFF-2026-000042`, *Brouillon*, only *Modifier* / *Supprimer*) and its deletion. It does **not** send the offer: no
buyer link, no signature, no forwarding, no owner answer, no *Sous offre*, no deadline, no *Sans suite*, no close, no
PDF. The other screens and states are the later stories' samples, kept so the PRD's whole flow stays readable; §2 and
§3 say which state belongs to which story.

---

## 1. Journey and emotional risk points (UX-1)

**The maps.** The flow is read against `modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`
(revision 2026-10-11) and `modules/ndopify-esignature/ux/journeys/esignature-journeys.md`. The public site keeps no
journey map. Both maps cover the *existing* login/KYC and contract-signing journeys, **not the offer flow**: PRD-001 §6
and the 2026-12-04 grooming are the source of this flow. The map owners are the only ones who edit the maps; this note
is the record they can lift from.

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
| A **picks the wrong property** | Picker → form | The picker shows one card per published listing with its title, place and asked amount, and marks *Votre annonce*; the form repeats *Le bien* and its *Loyer / Prix demandé*, and carries *← Changer de bien* back to the picker. |
| A **loses which offer he is editing** | Draft → form | The edit form's heading names the offer number; the property is read-only and says so; the save returns to the same number with a success flash. |
| A **freezes the wrong terms** | Form → draft | The form is only a draft: the offer page states that nothing has left, and the sheet is shown in full before he sends (later story). |
| A **second offer on the same property** | Save | The conflict view names the existing offer and links it; deleting a draft frees the property (the thread's deleted state says so). |
| The **property leaves the market** between the picker and the save | Save | A server-rendered locked view, *Ce bien n'est plus publié*, with *Choisir un autre bien*. |
| The **mandate stops being approved** | Picker | The locked view says the mandate is no longer approved and sends the agent back to it. |
| A **shares the wrong document** | Form documents | Only the mandate's extracted figures are shown, the identity documents never appear, and the form says the document itself is not attached. |
| A **loses his place** on a phone | Whole flow | One column at 390 px, visible labels, full-width actions, no hover-only control, every state reachable by URL. |

---

## 2. States (UX-2)

Every screen has a **default** state that renders without JavaScript. *Empty* says why and what happens next; a failed
read is *unavailable*, never an empty list; *loading* is the submit's busy state or the next page of listings;
*denied* / *locked* are the server-rendered locked views.

| # | Screen | File | States (`?state=`) | Story |
|---|---|---|---|---|
| 1 | Search mandate — Offres (A) | `mandate-search.html` | `offers` (default, with the draft), `offers-deleted`, `empty`, `unavailable`, `unsigned` | **#514** |
|   |   |   | `under-offer`, `closed` (names its offer), `closed-sale` | later |
| 2 | Property picker (A) | `offer-picker.html` | `default` (mandate's city), `all-cities`, `sale`, `sale-all-cities`, `empty`, `unavailable`, `loading`, `locked` | **#514** |
| 3 | Offer form (A) | `offer-form.html` | `rental` (default), `sale`, `errors`, `no-documents`, `edit`, `edit-sale`, `changed` (stale version), `conflict` (existing offer), `listing-unpublished` (locked), `saving` (busy submit) | **#514** |
| 4 | Offer page — A | `offer-a.html` | `draft` (default), `draft-sale`, `draft-delete`, `draft-delete-sale` | **#514** |
|   |   |   | `awaiting-buyer`, `buyer-declined`, `signed`, `signed-own`, `with-owner-own`, `relay-form-own`, `refused-own`, `with-b`, `with-owner`, `accepted`, `refused`, `expired`, `withdrawn`, `sans-suite`, `sans-suite-form`, `close-confirm`, `closed`, `accepted-sale`, `closed-sale`, `withdraw-form`, `empty`, `denied` | later |
| 5 | Listing mandate — Offres reçues (B) | `mandate-listing.html` | `offers` (default), `under-offer`, `empty`, `unavailable` | later |
| 6 | Offer page — B | `offer-b.html` | `to-send` (default), `with-owner`, `approved`, `refused`, `expired`, `relay-form`, `forward-error`, `to-send-sale`, `with-owner-sale` | later |
| 7 | Offer page — customer | `offer-customer.html` | `buyer-sign` (default), `buyer-sign-sale`, `buyer-signed`, `buyer-refused`, `buyer-refuse-form`, `owner-review`, `owner-review-sale`, `owner-approve-confirm`, `owner-approved`, `owner-refused`, `owner-refuse-form`, `expired` | later |
| 8 | Public listing | `listing-public.html` | `published` (default), `under-offer`, `under-offer-sale`, `closed` (Loué), `closed-sale` (Vendu) | later |
| — | Annex — final PDF | `offer-pdf.html` | `approved` (default), `refused` | later |

**Coverage of the brief's required states.** Default, empty, loading, error, success, partial, denied and the
interrupted-and-returning state are all present. #514 adds: the picker's city widening, its empty and unavailable
reads, its busy next page and its locked mandate; the form's validation errors, no-document state, edit, stale version,
existing-offer conflict and unpublished listing; the draft's created date and sheet; the delete confirmation and the
deleted thread. The thread's *Brouillon* row is the partial state; the *draft updated* flash is the success; the
conflict and the locked views (unpublished listing, unapproved mandate, another agent's offer) are the denied
states. Mobile is the same markup at 390 px; every screen is one
column below 640 px and the picker is two columns from 768 px.

**No *Offres* without an approved search.** A search mandate that the customer has not signed (`unsigned`) has no
*Offres* section and no *Faire une offre*: it says the offers open at signature. A LISTING mandate (screen 5) has no
*Faire une offre* and no A-side *Offres* thread — only its later-story *Offres reçues*; a listing mandate can never
draft an offer.

---

## 3. Flows walked (PRD §6)

| Flow | Where to walk it |
|---|---|
| **Make an offer — pick the property** | `mandate-search.html?state=offers` → *Faire une offre* → `offer-picker.html?state=default` (city of the mandate) or `?state=all-cities` → a card → `offer-form.html?state=rental` |
| **Make an offer — set the terms** | `offer-form.html?state=rental` → *Enregistrer le brouillon* → `offer-a.html?state=draft&flash=draft-saved` |
| **Edit the draft** | `offer-a.html?state=draft` → *Modifier* → `offer-form.html?state=edit` → *Enregistrer le brouillon* → `offer-a.html?state=draft&flash=draft-updated` |
| **Stale edit** | `offer-form.html?state=changed` (the warning, the answers kept, the save still possible) |
| **Delete the draft** | `offer-a.html?state=draft` → *Supprimer* → `offer-a.html?state=draft-delete` → *Supprimer le brouillon* (a POST form) → `mandate-search.html?state=offers-deleted&flash=draft-deleted` (the offer is gone from the thread, the property is free) |
| **Existing offer** | `offer-form.html?state=conflict` → the existing offer `offer-a.html?state=draft`, or *Choisir un autre bien* |
| **Locked** | `offer-picker.html?state=locked` (mandate no longer approved), `offer-form.html?state=listing-unpublished` (listing withdrawn), `offer-a.html?state=denied` (another agent's offer) |
| **Buyer signs** | `offer-a.html?state=awaiting-buyer` → `offer-a.html?state=signed`; the buyer's view is `offer-customer.html?state=buyer-sign` |
| **Relay** | `offer-a.html?state=signed` → `with-b` → `offer-b.html?state=to-send` → `with-owner` |
| **Accept** | `offer-b.html?state=with-owner` → `approved`; `offer-a.html?state=accepted`; `mandate-search.html?state=under-offer`; `listing-public.html?state=under-offer` |
| **Fall through / close** | `offer-a.html?state=accepted` → `sans-suite-form` / `close-confirm` → `closed` |

The prototype's transitions are links (the state switcher) so the chain can be walked in one browser; each link stands
for an action that production posts. The offer form's *Enregistrer le brouillon* is the no-JavaScript form post's
result (post-redirect-get with the flash); the page itself has no production submit. The server's `?delete=1`
confirmation is prototyped as `?state=draft-delete` / `draft-delete-sale`; production renders it from the query
parameter before deleting.

**Sample timeline.** Screen 1 samples the mandate **after** the draft was saved; screen 2 samples a **new** offer before
it. That is deliberate: picking annonce 3012 again after the draft exists is the conflict (`offer-form.html?state=conflict`),
and deleting the draft is what frees 3012 again (`offers-deleted`). The two historical offers sit on other listings
(2990, 2985) because one non-deleted offer per mandate × listing would otherwise conflict with the draft on 3012.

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

**Page-level compositions, not new system variants.** The property picker is the DESIGN.md card with the established
list-card content order: title link, one facts line with the short amount in bold, the listing reference and date, then
one action. Its only new classes are layout: `.picker-filter` (the city links), `.picker-list` (one column, two from
768 px), `.picker-card` (the card's internal rhythm) and `.picker-pagination` (count + next link). They reuse the
existing `.card`, `.offer-row__*`, `.btn--compact`, `.status-tag--type` and `.empty-state`, and add no colour, size,
radius or spacing value. `.sign-block`, `.price-card__status` / `__note` and `.pdf-sheet` remain the earlier
compositions. If the design owner wants any of these as a DESIGN.md component, it is a design-system change, not a
prototype decision.

**Display rules.** Short amounts on lists and cards, full amounts on the offer sheet, the PDF and every legal-looking
block. This pass also fixed the offer sheet, which still showed `235K` while the note and DESIGN.md require the full
form; it now reads `235 000 FCFA / mois`. Dates with their year, tenant-formatted in production (`TenantFormatter`);
one status badge per item plus one type badge; the badge's tone follows the reader's next action. *Brouillon* keeps the
shipped `neutral` tone (it is the tone the earlier prototype used); if design prefers "in progress", it is `info`.
*Votre annonce* / *Annonce d'un confrère* uses the ink `--type` kind badge, never a status tone.

**Document types.** The form uses the real `DocumentType`s and their French labels — *Bulletin de paie*
(`PAY_SLIP`), *Accord de principe bancaire* (`BANK_PRE_APPROVAL`), *Justificatif de fonds* (`PROOF_OF_FUNDS`),
*Contrat de bail* (`LEASE_CONTRACT`), *Facture d'eau ou d'électricité* (`UTILITY_BILL`), *Quittance d'impôt*
(`TAX_RECEIPT`) and *Document* (`OTHER`, with its own title). A mandate holds five documents at most, so **every form
offers at most five, never seven**: the rental sample lists `PAY_SLIP`, `BANK_PRE_APPROVAL`, `PROOF_OF_FUNDS`,
`LEASE_CONTRACT` and `OTHER`; the sale sample lists `BANK_PRE_APPROVAL`, `PROOF_OF_FUNDS`, `TAX_RECEIPT`,
`LEASE_CONTRACT` and `OTHER`. The validation sample keeps four eligible documents plus the rejected identity row
(five rows in all), so the only document error is the identity refusal, never a cap the mandate cannot reach. No
`NATIONAL_ID` / `PASSPORT` is offered. The previous invented `EMPLOYMENT_CONTRACT`, `TAX_NOTICE` and `BANK_STATEMENT`
are gone; the bank statement is now an `OTHER` document with its title.

---

## 5. Privacy (PRIV)

- **No identity document.** The form offers only the mandate's documents; the identity piece appears once, in the
  validation error, as a rejected answer with no figure, file, image, path or storage URL. The error says identity
  documents are never attached. No screen shows one.
- **Extracted figures only.** Each document is a type, a title and its figures; the sheet says the document is not
  attached and the original is presented in person. Never a file, a page, a path or a URL (PRIV-7). The offer
  references the mandate's documents, so the sheet shows their **current** figures: a replaced or re-read document
  changes what the offer shows, and a deleted one is left out. The prototype shows that current read.
- **No other agent's customer.** The picker shows published listings, never a customer's name; the only people named
  are A's own client and, later, the listing agent B (an agent, not the owner).
- **Synthetic fixtures.** Names, amounts, dates, addresses, offer numbers and documents are invented (PRIV-19). The
  customer names are the PRD's synthetic ones; no phone, e-mail or address of a person appears.
- **No admin view.** The brief's admin role is out of scope; no screen shows a bypass.

---

## 6. Accessibility and responsive checks

- Semantic landmarks, one visible `h1` per state, headings in order; a skip link on every page.
- The picker's filter is a labelled group of real links, so it works without JavaScript and its current value is
  exposed with `aria-current`. Each listing card has a heading link and a named action ("Faire une offre sur …").
- Every field has a visible label; the validation state has a summary with links to the fields, `aria-invalid`,
  `aria-describedby`, the typed answers kept, and the summary first in focus order. The busy state uses `aria-busy`
  and a visually-hidden `role="status"`.
- Statuses carry words, never colour alone; the *Brouillon*, *Votre annonce* and *Annonce d'un confrère* markers are
  text in a badge.
- 44px targets from `--target`; focus-visible ring from `--color-focus`; no hover-only action. Destructive actions are
  server-rendered confirmations, never `confirm()`.
- 390 px: one column, full-width actions, the cards and the form inside the page's 16 px gutter; 768 px: the picker is
  two columns; 1440 px: the same two columns inside the wide column. No page scrolls sideways.
- With JavaScript off, each default state is the complete page; the state switcher is review-only. Every non-default
  state is pre-rendered with `hidden`, so the default is what a no-script browser sees.

**Critique (UX-4).** `impeccable detect` ran on the HTML files and the stylesheet. Fixed during the pass: the offer
sheet's short amounts (now full); the invented document types (now the real `DocumentType`s, at most five eligible per
form, four plus the rejected identity row in the error); the draft's *Envoyer à mon client* action (removed — #514 does
not send); *Documents* (now *Documents annoncés*); the delete confirmation (now a POST form, not a GET link; its copy
says the deletion is definitive and frees the property); the 4-digit offer numbers (now `OFF-2026-0000NN`); the
picker's city filter (links, not a script-only control). Remaining findings, with why they stand:

| Finding | Where | Why it stands |
|---|---|---|
| White on `primary` at 4.12:1 | every primary button | DESIGN.md documents this brand-token conflict and forbids silently darkening `primary`; a fix is a brand decision |
| Montserrat as the primary face | every page | DESIGN.md's brand typeface; changing it is a brand decision |
| `.review__item` hairline has 8px above the row | all info lists | DESIGN.md's info-list component (`md` block padding); the detector counts it as cramped, but changing it would restyle the shared component |
| Em-dash density (advisory) | hub, offer form | French typographic house style, used in the shipped copy; the detector marks it advisory only |

`impeccable shot` could not render: the environment has no Chrome/Chromium. The 390/768/1440 pass is therefore a
breakpoint/CSS review plus the detector, not a screenshot pass; the reviewer should open the hub at those widths.

---

## 7. Assumptions and open questions

These are the choices the PRD leaves open; the prototype is the place to confirm or change them.

1. **City filter.** The prototype switches *Douala* / *Toutes les villes* with two state links; production posts a GET
   with a `city` parameter (the mandate's city by default, `all` for every city). The listing count is synthetic.
2. **Pagination.** The picker shows five cards and a bounded next link; the loading state is that button's busy
   enhancement. Production pages the result set server-side.
3. **One sample form for every card.** Every picker card links to the same static form (`?listing=` carries the chosen
   id); the prototype always renders annonce 3012 (rental) and 601 (sale). The conflict state is the intended way to
   see that picking 3012 after the draft exists is refused.
4. **The sample timeline.** Screen 1 is after the draft, screen 2 before it; the delete lands on the thread without the
   draft. The historical offers sit on 2990 and 2985 so the mandate × listing rule is not broken in the samples.
5. **Delete confirmation.** Production renders the confirmation on `?delete=1` and **POSTs** the deletion to its own
   action, never through a GET link; the prototype's confirmation is a real `method="post"` form whose action points at
   the deleted thread so the walk continues. The state switch uses `?state=draft-delete` (rental) and
   `draft-delete-sale` (sale). Deletion is definitive and frees the property, as decision 5 of the grooming says.
6. **Draft tone.** *Brouillon* keeps the earlier prototype's `neutral` badge. If design reads it as "something to do",
   `info` is the tone the badge table gives a state in progress.
7. **Property read-only on edit.** A draft's property cannot change (AC-8): to offer on another property the agent
   deletes the draft and makes a new offer. The edit page says so in one hint.
8. **Comment overflow.** The error sample keeps a 1 457-character comment (counter `1 457 / 1 000`) so the field error
   and the summary are visible; a real browser would block the extra characters on input, but the server still checks
   a crafted post.
9. **Identity-document error.** The error is shown as a rejected answer (a checked, flagged fifth row with no figure),
   alongside four eligible documents, so the only document error is the identity refusal — never a five-document cap,
   which the mandate cannot reach. It exists to make AC-7's refusal visible, not to suggest the form ever offers an
   identity document.
10. **Sale sample.** The sale offer `OFF-2026-000041` has its own picker, form, edit and delete states; it is a second
    sample, not a second full state matrix. The other later-story samples (buyer, B, owner, public) are unchanged in
    behaviour and only carry the new offer numbers.
11. **Later-story copy.** *Envoyer à mon client*, *Sous offre*, *Sans suite* and *Clôturer* remain on the later-story
    states' pages; they are not actions of #514 and the draft page does not show them.
12. **A → B label, withdrawal window, refusal reason, PDF, deadline, `Sous offre` tone.** The earlier note's
    questions still stand for the later stories; nothing in #514 answers them.

**Carried over for the later stories** (unchanged from the first prototype pass; kept so the whole PRD's record
stays in one place):

| # | Assumption |
|---|---|
| a | A → B is labelled *Envoyer à l'agent du bien* (the PRD names *Envoyer au client* and *Transmettre au propriétaire*, not A → B). |
| b | A may withdraw a draft, an awaiting-buyer offer and a buyer-approved one; withdrawal stops once B has it. |
| c | The owner's refusal reuses B's four reasons (*Prix*, *Conditions*, *Bien indisponible*, *Autre*) and an optional comment. |
| d | The final PDF names only the buyer (*Le propriétaire du bien, identité non reproduite*); if the owner's copy must name the owner, the one PDF becomes two variants. |
| e | The sale close reuses the rental's two-step confirmation; the sale sample links `accepted-sale` to `closed-sale` directly for brevity. |
| f | The e-signature link/code step is the shipped `sign.html` OTP step; the prototype starts on the offer, signed in. |
| g | *Sous offre* is `info` (in progress; the visitor has nothing to do and the visits continue). |
| h | The public visit action keeps the shipped *Contacter l'agent* popup; the prototype shows an inline visit block so the "keeps taking visits" state is visible. |
| i | The owner's answer is due seven days after B transmits the offer; the samples are synthetic and show a date, never a countdown. |
| j | The rental offer carries the full state set; the sale samples cover the form, the buyer and owner decision, acceptance, closing and the public states, not a second full matrix. |

No DESIGN.md component or token is missing for this story: the screens reuse the shipped inventory. The picker's
listing card is the shipped card with the established list-card content order, not a new component; if the design
owner wants it named in DESIGN.md, that is a design-system change, not a prototype decision.

---

## 8. Files

```
prototype/
  index.html                    hub: every screen and state, #514 marked
  mandate-search.html           screen 1 — search mandate, Offres (draft row, deleted, unsigned)
  offer-picker.html             screen 2 — property picker (city, all cities, sale, empty, unavailable, loading, locked)
  offer-form.html               screen 3 — offer form (rental, sale, errors, no documents, edit, edit-sale, changed, conflict, locked, saving)
  offer-a.html                  screen 4 — offer page, agent A (draft, draft-sale, delete)
  mandate-listing.html          screen 5 — listing mandate, Offres reçues
  offer-b.html                  screen 6 — offer page, agent B
  offer-customer.html           screen 7 — e-signature offer page (buyer and owner)
  listing-public.html           screen 8 — public listing
  offer-pdf.html                annex — final PDF
  README.md                     this note
  assets/css/app.css            DESIGN.md tokens + the reused components + the picker layout
  assets/js/prototype.js        state switcher (review only; default works without it)
  assets/images/                local logo and photo placeholders (SVG)
```
