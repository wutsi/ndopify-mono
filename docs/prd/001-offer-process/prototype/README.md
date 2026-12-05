# PRD-001 — Offres sur un mandat · prototype

Static prototype for **PRD-001, Offres sur un mandat** (`docs/prd/001-offer-process/README.md`, §5–§7 and §11).
Seven screens across Partner Central, the e-signature portal and the public site, plus the final-PDF annex.

- **Open:** `index.html` (hub). It links every screen and every state.
- **State switch:** `?state=<id>` on a screen. All states are pre-rendered in the page; the default state is the real,
  no-JavaScript render. `assets/js/prototype.js` only reveals the chosen state and the matching offer sheet.
- **Data:** synthetic (PRIV-19); no real person, no contact detail, no identity document.
- **Surface:** French UI, code and comments in English. Amounts are short on lists and cards (`235K FCFA / mois`) and
  in full on the offer sheet and the PDF (`235 000 FCFA / mois`), as DESIGN.md's *Displaying values* requires.
- **Portability:** the CSS, JS, logo and photos are local under `assets/`. The only external reference is the Google
  Fonts stylesheet for Lora and Montserrat (DESIGN.md's brand faces); offline, the declared fallbacks apply and no
  layout depends on the webfont. `assets/images/logo.svg` is a stand-in for the shipped `logo.png`.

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
| **A, the buyer's agent** (Serge) | Partner Central | Turn an interested client into a signed offer, get an answer, close at that price | Being bypassed after the visits; freezing the wrong terms; losing the trace of what was agreed |
| **B, the listing's agent** (Marlyse) | Partner Central | Relay an offer she did not negotiate, bring the owner's answer back | Being asked to accept for her owner; carrying a refusal with no record |
| **The buyer** (Sandrine / Ariane) | e-signature link | Read exactly what he commits to, sign or refuse, keep a copy | A scam, a hidden fee, a commitment taken for him |
| **The owner** (Mme Ngo Bassong) | e-signature link | Decide with the full offer in front of her, keep the proof | Losing control of the property or the rent; a decision with no trace |
| **The public visitor** | Public listing | See the property and ask for a visit | Arriving on a home that is already gone |

**Risk points and the answers in the prototype.**

| Risk | Where it bites | Design answer |
|---|---|---|
| The terms are **frozen at send** | Draft → offer page | The send step says it before sending; after the buyer's approval the sheet has no *Modifier*; a new offer is the only way to change it |
| A fumbles the buyer's approval | Page A, after signing | The page states *Envoyée à l'agent du bien* as the next step; withdrawing stays possible until B has it, then stops |
| The buyer's **no** leaks to the other side | Page B | B never sees a draft, an awaiting-buyer offer or a buyer's refusal; the refusal returns to A, editable |
| B is asked to **accept for the owner** | Page B | There is no *Accepter* anywhere; B only transmits, and may relay a refusal it heard on the phone |
| The owner **never opens the link** | Page B, offer expiry | The deadline is a date, not a timer; after expiry B can still declare the refusal; A can re-offer |
| The deal's end has **no trace** | Closed mandates | The closed mandate and the offer page name the offer, its price and both approval dates; the PDF keeps the evidence |
| The buyer fears a **scam** | e-signature page | No payment on the page; the terms and the announced documents are readable before signing; the page says it is a negotiation record, not a lease |
| The owner fears **losing control** | e-signature page | She sees the offer the buyer approved, the deadline, and chooses approve or refuse herself |
| The visitor learns too late that **offers are closed** | Public listing | *Sous offre* sits beside the price, the page explains it, and the visit action stays |

---

## 2. States (UX-2)

Every screen has a **default** state that renders without JavaScript. *Empty* says why and what happens next; a failed
read is *unavailable*, never an empty list; *loading* is the form's busy state; *denied* is the locked offer view.

| Screen | File | States (`?state=`) |
|---|---|---|
| 1. Search mandate — Offres (A) | `mandate-search.html` | `offers` (default), `under-offer`, `empty`, `unavailable`, `closed` (names its offer), `closed-sale` |
| 2. Offer form (A) | `offer-form.html` | `rental` (default), `sale`, `errors`, `no-documents` |
| 3. Offer page — A | `offer-a.html` | `draft` (default), `awaiting-buyer`, `buyer-declined`, `signed`, `signed-own`, `with-owner-own`, `relay-form-own`, `refused-own`, `with-b`, `with-owner`, `accepted`, `refused`, `expired`, `withdrawn`, `sans-suite`, `sans-suite-form`, `close-confirm`, `closed`, `draft-sale`, `accepted-sale`, `closed-sale`, `withdraw-form`, `draft-delete`, `empty`, `denied` |
| 4. Listing mandate — Offres reçues (B) | `mandate-listing.html` | `offers` (default), `under-offer`, `empty`, `unavailable` |
| 5. Offer page — B | `offer-b.html` | `to-send` (default), `with-owner`, `approved`, `refused`, `expired`, `relay-form`, `forward-error`, `to-send-sale`, `with-owner-sale` |
| 6. Offer page — customer | `offer-customer.html` | `buyer-sign` (default), `buyer-sign-sale`, `buyer-signed`, `buyer-refused`, `buyer-refuse-form`, `owner-review`, `owner-review-sale`, `owner-approve-confirm`, `owner-approved`, `owner-refused`, `owner-refuse-form`, `expired` |
| 7. Public listing | `listing-public.html` | `published` (default), `under-offer`, `under-offer-sale`, `closed` (Loué), `closed-sale` (Vendu) |
| Annex — final PDF | `offer-pdf.html` | `approved` (default), `refused` |

**Coverage of the brief's required states.** Default, empty, loading, error, success, partial, denied and the
interrupted-and-returning state are all present: the offer's draft/awaiting/signed/with-B/with-owner are the partial
states; the unavailable reads and the forward/validation errors are the errors; accepted/approved/closed are the
successes; the denied view and the unknown offer are the denied/empty views. The "interrupted" agent returns to the
same offer state (draft saved, offer state kept); the prototype's state switcher shows the page as the server would
re-render it. Mobile is the same markup at 390 px; every screen is one column below 640 px.

---

## 3. Flows walked (PRD §6)

| Flow | Where to walk it |
|---|---|
| **Make an offer** | `mandate-search.html?state=offers` → `offer-form.html?state=rental` → `offer-a.html?state=draft` |
| **Buyer signs** | `offer-a.html?state=awaiting-buyer` → `offer-a.html?state=signed`; the buyer's view is `offer-customer.html?state=buyer-sign` |
| **Relay** | `offer-a.html?state=signed` → `with-b` → `offer-b.html?state=to-send` → `with-owner` |
| **Accept** | `offer-b.html?state=with-owner` → `approved`; `offer-a.html?state=accepted`; `mandate-search.html?state=under-offer`; `listing-public.html?state=under-offer` |
| **Refuse or expire** | `offer-b.html?state=refused` / `expired`; `offer-a.html?state=refused` / `expired` |
| **Answer copy** | `offer-customer.html?state=owner-approved` (the PDF is e-mailed; its content is the annex `offer-pdf.html?state=approved`), or `owner-refused` / `offer-pdf.html?state=refused` |
| **Fall through** | `offer-a.html?state=accepted` → `sans-suite-form` → `sans-suite`; the mandates return to active and the listing loses *Sous offre* |
| **Close** | `offer-a.html?state=accepted` → `close-confirm` → `closed`; `mandate-search.html?state=closed` names the offer; the listing is off the market in its closed public state |

The prototype's transitions are links (the state switcher) so the chain can be walked in one browser; each link is
labelled *Prototype :* where it stands for an action that production posts. The offer page and the PDF share the same
content: property, terms, documents, dates and signatures.

The offer form only saves drafts: **Enregistrer** lands on the offer page's draft state
(`offer-a.html?state=draft`, or `draft-sale` for a sale); **Annuler** returns to
`mandate-search.html?state=offers`. Sending happens from the draft, on the offer page.

Every completed action lands on the next state with `?flash=<key>`; the target page shows a one-line success flash
(role="status") above its content.

**A == B (own inventory).** `signed-own` goes directly to `with-owner-own`: the buyer-signed terms stay read-only,
withdrawal is possible only until the transmission, and the agent never accepts for the owner. The same page carries
B's relay-refusal action (`relay-form-own` → `refused-own`).

**Sample thread vs. offer page.** Screens 1 and 4 list a thread of several offers (`8001/8003/8004` on A,
`8001/8011–8013` on B). The offer pages are the *state* samples of the main offer 8001; a row opens the matching
state, not a separate per-offer sheet. The hub is the authoritative index of states.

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

**Page-level compositions, not new system variants.** `.sign-block` (a bordered panel holding a heading, the consent
row and the actions) is composed of the existing panel/heading/choice/actions; `.price-card__status` and
`.price-card__note` add *Sous offre* and the visit note inside the existing price card; `.pdf-sheet` is the
prototype-only paper frame for the final PDF, not a product screen. If the design owner wants any of these as a
DESIGN.md component, it is a design-system change, not a prototype decision.

**Display rules.** Short amounts on lists and cards, full amounts on the offer sheet, the PDF and every legal-looking
block; dates with their year, tenant-formatted in production (`TenantFormatter`); one status badge per item plus one
type badge; the badge's tone follows the reader's next action. The *Sous offre* badge is `info` (in progress, nothing
for the visitor to do), not `warning`.

---

## 5. Privacy (PRIV)

- **No contact details across sides.** A sees its own client's name and the listing agent's name (an agent, not the
  owner); B and the owner see the buyer's name and the terms/extracted data, never a phone or e-mail. The buyer never
  sees the owner's or B's identity. The public page carries no agent contact beyond the *Contacter l'agent* action.
- **No identity document.** The form offers only the mandate's financial/employment documents, each as a type and
  its extracted values; the offer sheet and the PDF repeat the extracted values and say the original is presented in
  person. No file, image, path or storage URL appears.
- **One file for both customers.** The final PDF omits the owner's identity (it goes to the buyer too) and keeps the
  buyer's name (the owner may see it). It shows the signature date, time, method and a document fingerprint, not an
  IP address or device identifier.
- **Synthetic fixtures.** Names, amounts, dates, addresses and documents are invented (PRIV-19). The public visit
  block collects the visitor's own contact exactly as the shipped public page does; it is not part of the offer record.
- **No admin view.** The brief's admin role is out of scope; no screen shows a bypass.

---

## 6. Accessibility and responsive checks

- Semantic landmarks, one visible `h1` per state, headings in order; a skip link on every page.
- Every field has a visible label; the validation state has a summary with links to the fields, `aria-invalid`,
  `aria-describedby`, the typed answers kept, and the summary first in focus order.
- Statuses carry words, never colour alone; the *Sous offre* state is text in the price card, the notice and the bar.
- 44px targets from `--target`; focus-visible ring from `--color-focus`; no hover-only action.
- 390 px: one column, full-width actions; 768 px: two-column cards and the public gallery grid; 1440 px: the wide
  column and the sticky public price card. The public gallery's horizontal swipe strip is the shipped component; the
  page itself never scrolls sideways.
- With JavaScript off, each default state is the complete page; the state switcher is review-only.

**Critique (UX-4).** `impeccable detect` ran on the nine HTML files and the stylesheet. Fixed during the pass: the
public price card and gallery used a spacing token as a radius (now `rounded-none`); two font sizes were off the
DESIGN.md ramp (`0.8125rem` → `--step-hint`, `1.125rem` → `--step-h4`); the customer page's two adjacent headings had
the same size (the decision block now uses `--step-h3`). Remaining findings, with why they stand:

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

1. **A → B label.** The PRD names *Envoyer au client* (A → buyer) and *Transmettre au propriétaire* (B → owner), not
   A → B. The page uses **Envoyer à l'agent du bien**.
2. **Withdrawal window.** The PRD says A may withdraw but not until when. The prototype allows it on a draft, an
   awaiting-buyer offer and a buyer-approved offer, and removes it once B has the offer. Confirm.
3. **Owner's refusal reason.** The PRD only says the owner signs approve or refuse. The page reuses B's four reasons
   (*Prix*, *Conditions*, *Bien indisponible*, *Autre*) and an optional comment, so the answer has the same trace as a
   relayed refusal.
4. **One PDF for both customers.** The PDF cannot show the owner's identity to the buyer, so it names only the buyer
   and says *Le propriétaire du bien (identité non reproduite)*. If the owner's copy must name the owner, the PRD's
   "one final PDF" becomes two variants; confirm.
5. **Sale close confirmation.** The sale sample links `accepted-sale` straight to `closed-sale`; the two-step close
   (`close-confirm`) is prototyped on the rental. Confirm the sale needs its own confirmation page or the same one.
6. **The e-signature link/code step.** The prototype starts on the offer, signed in. The shipped `sign.html` OTP step
   is reused unchanged; the offer page is what this PRD adds.
7. **`Sous offre` tone.** Chosen as `info` (in progress), not `warning`; the visitor has nothing to do and the visits
   continue.
8. **Public visit action.** The shipped public page opens its *Contacter l'agent* popup. The prototype shows an inline
   visit block so the "keeps taking visits" state is visible; the implementation should keep the shipped popup.
9. **Deadline.** The owner's answer is due seven days after B transmits the offer; the dates in the samples are
   synthetic. The tenant's setting is not shown as a countdown (a date, as DESIGN.md asks).
10. **Sale matrix.** The rental offer 8001 carries the full state set. The sale samples cover the form, the buyer and
    owner decision, acceptance, closing and the public states (`draft-sale`, `accepted-sale`, `closed-sale`,
    `to-send-sale`, `with-owner-sale`, `buyer-sign-sale`, `owner-review-sale`, `under-offer-sale`, `closed-sale`
    public). A second full sale matrix would duplicate every state without a new component; say so if it is needed.

No DESIGN.md component or token is missing for this story: the screens reuse the shipped inventory. If the design
owner wants a new component (a signature-recorder block, a PDF frame, a public status line in the price card), it is a
design-system question, not a prototype decision.

---

## 8. Files

```
prototype/
  index.html                    hub: every screen and state
  mandate-search.html           screen 1 — search mandate, Offres
  offer-form.html               screen 2 — offer form
  offer-a.html                  screen 3 — offer page, agent A
  mandate-listing.html          screen 4 — listing mandate, Offres reçues
  offer-b.html                  screen 5 — offer page, agent B
  offer-customer.html           screen 6 — e-signature offer page (buyer and owner)
  listing-public.html           screen 7 — public listing
  offer-pdf.html                annex — final PDF
  README.md                     this note
  assets/css/app.css            DESIGN.md tokens + the reused components
  assets/js/prototype.js        state switcher (review only; default works without it)
  assets/images/                local logo and photo placeholders (SVG)
```
