# PRD-001 — Offres sur un mandat · prototype

Static prototype for **PRD-001, Offres sur un mandat** (`docs/prd/001-offer-process/README.md`, §5–§7 and §11), with
decision 13 (2026-12-05) applied. Eight screens across Partner Central, the e-signature portal and the public site,
plus the final-PDF annex.

- **Open:** `index.html` (hub). It links every screen and every state, and marks the states that belong to story
  **#514**.
- **State switch:** `?state=<id>` on a screen. All states are pre-rendered in the page; the default state is the real,
  no-JavaScript render. `assets/js/prototype.js` only reveals the chosen state, the matching offer sheet and the
  outcome flash named by `?flash=`; production renders all three on the server.
- **Data:** synthetic (PRIV-19); no real person, no contact detail, no identity document.
- **Surface:** French UI, code and comments in English. Amounts are short on lists and cards (`235K FCFA / mois`) and
  in full on the offer sheet and the PDF (`235 000 FCFA / mois`), as DESIGN.md's *Displaying values* requires.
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

---

## 2. States (UX-2)

Every screen has a **default** state that renders without JavaScript. *Empty* says why and what happens next; a failed
read is *unavailable*, never an empty list; *loading* is the submit's busy state; *denied* / *locked* are the
server-rendered locked views. Screen 2 is the accepted match's *Offre* card, on the same page as screen 1 (anchor
`#matches-title`); the PRD §6 numbering is kept.

| # | Screen | File | States (`?state=`) | Story |
|---|---|---|---|---|
| 1 | Search mandate — Offres (A) | `mandate-search.html` | `offers` (default, with the draft), `offers-deleted`, `empty`, `unavailable`, `unsigned` | **#514** |
|   |   |   | `under-offer`, `closed` (names its offer), `closed-sale` | later |
| 2 | Match card — Offre (A) | `mandate-search.html#matches-title` | on `offers`: accepted + draft (`#match-9008`), accepted + no offer (`#match-9011`), non-accepted + no action (`#match-9014`); on `offers-deleted` / `empty`: accepted + no offer, action back | **#514** |
| 3 | Offer form (A) | `offer-form.html` | `rental` (default), `sale`, `errors`, `no-documents`, `edit`, `edit-sale`, `changed` (stale version), `conflict` (existing offer), `locked-match` (match not accepted), `locked-mandate` (mandate not active), `listing-unpublished` (locked), `saving` (busy submit) | **#514** |
| 4 | Offer page — A | `offer-a.html` | `draft` (default), `draft-sale`, `draft-delete`, `draft-delete-sale` | **#514** |
|   |   |   | `awaiting-buyer`, `buyer-declined`, `signed`, `signed-own`, `with-owner-own`, `relay-form-own`, `refused-own`, `with-b`, `with-owner`, `accepted`, `refused`, `expired`, `withdrawn`, `sans-suite`, `sans-suite-form`, `close-confirm`, `closed`, `accepted-sale`, `closed-sale`, `withdraw-form`, `empty`, `denied` | later |
| 5 | Listing mandate — Offres reçues (B) | `mandate-listing.html` | `offers` (default), `under-offer`, `empty`, `unavailable` | later |
| 6 | Offer page — B | `offer-b.html` | `to-send` (default), `with-owner`, `approved`, `refused`, `expired`, `relay-form`, `forward-error`, `to-send-sale`, `with-owner-sale` | later |
| 7 | Offer page — customer | `offer-customer.html` | `buyer-sign` (default), `buyer-sign-sale`, `buyer-signed`, `buyer-refused`, `buyer-refuse-form`, `owner-review`, `owner-review-sale`, `owner-approve-confirm`, `owner-approved`, `owner-refused`, `owner-refuse-form`, `expired` | later |
| 8 | Public listing | `listing-public.html` | `published` (default), `under-offer`, `under-offer-sale`, `closed` (Loué), `closed-sale` (Vendu) | later |
| — | Annex — final PDF | `offer-pdf.html` | `approved` (default), `refused` | later |

**Coverage of the brief's required states.** Default, empty, loading, error, success, partial, denied and the
interrupted-and-returning state are all present. #514 adds: the match card's three states (accepted with the draft,
accepted with no offer, non-accepted with no action), the card's action on both accepted matches, and the card's return
to *Aucune offre* after a deletion; the form's validation errors, no-document state, edit, stale version, existing-offer
conflict, match-not-accepted, mandate-not-active and unpublished-listing locked views; the draft's created date and
sheet; the delete confirmation and the deleted thread. The thread's *Brouillon* row is the partial state; the *draft
saved / updated* flash is the success; the conflict and the locked views (unpublished listing, inactive mandate,
non-accepted match, another agent's offer) are the denied states. Mobile is the same markup at 390 px; every screen is
one column and the match cards stack.

**No *Offres* without an approved search.** A search mandate that the customer has not signed (`unsigned`) has no
*Offres* section, no match cards and no *Faire une offre*: it says the offers open at signature. A LISTING mandate
(screen 5) has no *Faire une offre* and no A-side *Offres* thread — only its later-story *Offres reçues*; a listing
mandate can never draft an offer.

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
| **Delete the draft** | `offer-a.html?state=draft` → *Supprimer* → `offer-a.html?state=draft-delete` → *Supprimer le brouillon* (a POST form) → `mandate-search.html?state=offers-deleted&flash=draft-deleted` (the offer is gone from the thread, the card returns to *Aucune offre* + *Faire une offre*) |
| **Existing offer** | `offer-form.html?state=conflict` → the existing offer `offer-a.html?state=draft` |
| **Locked** | `offer-form.html?state=locked-match` (match not accepted), `offer-form.html?state=locked-mandate` (mandate not active), `offer-form.html?state=listing-unpublished` (listing withdrawn), `offer-a.html?state=denied` (another agent's offer) |
| **Buyer signs** | `offer-a.html?state=awaiting-buyer` → `offer-a.html?state=signed`; the buyer's view is `offer-customer.html?state=buyer-sign` |
| **Relay** | `offer-a.html?state=signed` → `with-b` → `offer-b.html?state=to-send` → `with-owner` |
| **Accept** | `offer-b.html?state=with-owner` → `approved`; `offer-a.html?state=accepted`; `mandate-search.html?state=under-offer`; `listing-public.html?state=under-offer` |
| **Fall through / close** | `offer-a.html?state=accepted` → `sans-suite-form` / `close-confirm` → `closed` |

The prototype's transitions are links (the state switcher) so the chain can be walked in one browser; each link stands
for an action that production posts. The offer form's *Enregistrer le brouillon* is the no-JavaScript form post's
result (post-redirect-get with the flash); the page itself has no production submit. The server's `?delete=1`
confirmation is prototyped as `?state=draft-delete` / `draft-delete-sale`; production renders it from the query
parameter before deleting. A refused save re-renders the form with its answers and a French message, never a lost
submit.

**Sample timeline.** Screen 1's default state samples the mandate **after** the draft was saved: match 9008 (listing
3012) carries `OFF-2026-000042`, match 9011 (listing 3021) is another accepted property with no offer, and match 9014
(listing 3008) is ACTIVE and has no offer action. `offers-deleted` samples the same mandate **after** the draft was
deleted: 3012's card is back to *Aucune offre* with *Faire une offre*, and the thread keeps the two historical offers.
`empty` samples a mandate with no offer at all. The two historical offers sit on other listings (2990, 2985) so one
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

**Display rules.** Short amounts on lists and cards, full amounts on the offer sheet, the PDF and every legal-looking
block. Dates with their year, tenant-formatted in production (`TenantFormatter`); one status badge per item plus one
type badge; the badge's tone follows the reader's next action. *Brouillon* keeps the shipped `neutral` tone (it is the
tone the earlier prototype used); if design prefers "in progress", it is `info`. *Votre annonce* / *Annonce d'un
confrère* uses the ink `--type` kind badge, never a status tone.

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
  attached and the original is presented in person. Never a file, a page, a path or a URL (PRIV-7). The offer
  references the mandate's documents, so the sheet shows their **current** figures: a replaced or re-read document
  changes what the offer shows, and a deleted one is left out. The prototype shows that current read.
- **No other agent's customer.** The match cards show published listings, never a customer's name; the only people
  named are A's own client and, later, the listing agent B (an agent, not the owner).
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

**Personas walked (UX-5).** The distracted mobile user finds the entry point on the accepted match's card itself, one
column at 390 px, with the action at the right of the grey box and no hover-only control. The keyboard and screen-reader
user gets a heading link per card, a real link for the offer number and for *Faire une offre*, visible focus, 44px
targets and the state in words. The confused first-timer reads *Aucune offre* / *Faire une offre* in place, the form
says the property is the one the client accepted, and every locked view says why and offers the way back. The
deliberate stress tester meets the empty list, the unavailable read, the stale card's conflict and the three locked
views, and the form keeps every answer when the server refuses.

**Critique (UX-4).** `impeccable detect` ran on the changed HTML files and the stylesheet. Fixed during this pass: the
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
4. **Delete confirmation.** Production renders the confirmation on `?delete=1` and **POSTs** the deletion to its own
   action, never through a GET link; the prototype's confirmation is a real `method="post"` form whose action points at
   the deleted thread so the walk continues. The state switch uses `?state=draft-delete` (rental) and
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

No DESIGN.md component or token is missing for this story: the screens reuse the shipped inventory, and the match
card's offer section is the shipped #486/#487 pattern. If the design owner wants that box named in DESIGN.md, it is a
design-system change, not a prototype decision.

---

## 8. Files

```
prototype/
  index.html                    hub: every screen and state, #514 marked
  mandate-search.html           screens 1–2 — search mandate, Offres thread + Biens correspondants match cards
  offer-form.html               screen 3 — offer form (rental, sale, errors, no documents, edit, edit-sale, changed, conflict, locked-match, locked-mandate, listing-unpublished, saving)
  offer-a.html                  screen 4 — offer page, agent A (draft, draft-sale, delete)
  mandate-listing.html          screen 5 — listing mandate, Offres reçues
  offer-b.html                  screen 6 — offer page, agent B
  offer-customer.html           screen 7 — e-signature offer page (buyer and owner)
  listing-public.html           screen 8 — public listing
  offer-pdf.html                annex — final PDF
  README.md                     this note
  assets/css/app.css            DESIGN.md tokens + the reused components + the match-card layout
  assets/js/prototype.js        state switcher (review only; default works without it)
  assets/images/                local logo and photo placeholders (SVG)
```
