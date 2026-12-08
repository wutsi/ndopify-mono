# Offers on a mandate

**PRD:** PRD-001 · **Status:** ready for design
**Created:** 2026-12-04
**Sources:** `PRODUCT.md` · grooming conversation of 2026-12-04 (no issue filed)

## 1. Problem & why now

A mandate jumps from the visit to the close: the agent records a final price — through a match or outside one — and
the mandate closes. Nothing records the proposal the buyer agreed to or the owner's answer, and "both sides agreed"
is conflated with "the transaction is settled". A collapsed deal has no state; the buyer cannot show what he
approved, the owner's decision leaves no trace, and neither agent can prove what was negotiated. The workaround is a
call, a WhatsApp message and a price in the closing wizard.

This PRD records the offer and the answer, and gives an agreed deal a *Sous offre* state until settlement. No urgency
is claimed beyond that gap.

## 2. Users & jobs

The personas are `PRODUCT.md`'s (*Users*); this feature adds none. Agent A is the buyer's agent; agent B the listing's.

| Persona | Job to be done | Must be able to |
|---|---|---|
| A — buyer's agent | Turn interest into a signed offer and an answer | Create, edit, send, withdraw; fall-through; close |
| B — listing's agent | Relay the offer and bring back the answer | Forward; relay a refusal; follow the offers |
| Buyer / tenant | Approve the terms he commits to | Read, sign or refuse, keep a copy |
| Owner / seller | Decide with a trace | Read the offer, approve or refuse, keep a copy |

## 3. Outcomes

**Goals:** every offer is recorded and answered with a signed trace; an agreed deal has a *Sous offre* state and can
still fall through; closing records the accepted offer's price and no mandate closes another way.

**Success metrics** — names to instrument, no targets: offers created; mandates with an offer; buyer approval rate;
owner acceptance rate; time from the owner receiving the offer to the answer; fall-through rate; time spent *Sous
offre*.

**Non-goals** — collecting the deal's money; producing the lease or sale contract; a negotiation chat or an
owner-owned counter-offer; an offer on a property that never matched the search mandate.

**Anti-goals** — a deal closed without both signatures; an under-contract mandate taking offers; the mandates closing
separately; a signature without consent; identity documents leaving the buyer's side.

## 4. Solution overview

An offer is the negotiation record of a buyer's interest in a published property. A creates it from an **accepted
match** of the search mandate — price, the project's terms, comment, mandate documents (never identity documents). The
buyer signs on a link, which transmits the offer straight to the owner; when a handoff check fails it stays with B,
who sends it on. The owner gets the offer's link on the e-signature portal and signs approve or refuse there; B is
told, follows the answer and may relay a refusal. Acceptance puts both mandates *Sous offre*: the listing stays
visible and visitable, takes no offers. A closes at the offer's price once the transaction settles; if the deal
collapses, he records *Sans suite* and both return to approved.

Alternatives rejected: closing at acceptance (deals fall through); B recording the owner (the trace must be
first-hand); offering on any published listing (an offer starts from the match the customer accepted); a
contract-like document (it is a record, not a lease or sale).

## 5. Scope & constraints

**In scope**

1. Create an offer on an **accepted match** of the search mandate, own inventory included when it matched; a property
   that never matched is not offered.
2. Terms: rental — rent, advance, deposit, lease term, comment; sale — price, arrhes, comment.
3. Mandate documents with extracted data; never an identity document.
4. Buyer signs with link and code; the signature transmits the offer to the owner, and B is told (when a handoff
   check fails it stays with B, who transmits it); a refusal returns the offer to A, editable. Once the buyer has
   signed, the offer is locked: A may only forward it (fallback) or withdraw it until it reaches the owner, and
   changing a term requires a new offer, signed again by the buyer.
5. The signature sends the offer to the owner, who gets a link to it on the e-signature portal; B transmits it only
   when the automatic hand-off could not run. The owner signs approve or refuse there; B may relay a refusal, never an
   acceptance.
6. Acceptance: both mandates *Sous offre*; listing visible and visitable, no offers; other open offers close.
7. Owner deadline: seven days, tenant-configurable; an expired offer can be re-offered.
8. *Sans suite* with a reason: both mandates return to approved; A can re-offer.
9. Close from *Sous offre* at the offer's price: both mandates close, the listing leaves the market, visits are
   cancelled.
10. Offers are numbered and listed on the mandate and the listing; once the owner has answered, one final PDF with
    both signatures is e-mailed to both customers; every signature keeps its evidence.

**Out of scope** — payments or escrow; the lease/sale contract; an owner-initiated counter-offer record; public or
anonymous offers; negotiation chat; deadline extension; admin actions; SMS.

**Constraints** — modules: `ndopify-server` (lifecycle, *Sous offre*, closing), `ndopify-dto` (contracts),
`ndopify-partner-central` (A, B), `ndopify-esignature` (customer pages), `ndopify-web` (public notice), shared code in
`ndopify-web-core`. One tenant per offer. No government ID; no contact details across sides; evidence kept with the
offer. Server-rendered pages, no JavaScript required; French UI; tenant-formatted dates and amounts. Customers are
not identity-verified: the signature proves control of the e-mail, not identity.

## 6. Experience

### Flows

- **Make an offer:** A opens the search mandate → on an accepted match's card, *Faire une offre* → sets price, terms,
  comment and documents → sends it to the buyer. The match card carries the property's offer section: *Faire une
  offre* until one exists, then its number and state.
- **Buyer signs:** opens the link → reads the offer and extracted data → signs (link, code, consent) or refuses; a
  refusal returns it to A, editable. The signature transmits the offer to the owner and tells B (or, when a handoff
  check fails, it stays with B, who transmits it). Once signed, the offer is locked: A can only forward it (fallback)
  or withdraw it, and a change needs a new offer, signed again by the buyer.
- **Relay:** the buyer's signature transmits the offer to the owner → the owner gets its link on the e-signature
  portal and signs approve or refuse there → B follows the answer and may relay a refusal.
- **Accept:** both mandates read *Sous offre* → the listing stays public, badged *Sous offre*, and keeps taking
  visits → the other open offers on the listing and the buyer's other offers close as refused.
- **Follow:** the *Espace agent* lists every negotiation still running — the offers another agent's buyer made on the
  agent's listings (*Reçues*, to follow the owner's answer and relay a refusal) and the agent's own (*Envoyées*, from
  the draft to the accepted deal *sous offre*). Each row opens the offer page; an ended offer stays on its mandate.
- **Refuse or expire:** A sees the refusal or expiry → he may make a new offer, signed again by the buyer.
- **Answer copy:** once the owner has answered (approved or refused), one final PDF is e-mailed to both customers.
- **Fall through:** A records *Sans suite* with a reason → both mandates return to approved → the listing loses *Sous
  offre* → A may re-offer.
- **Close:** A confirms settlement → both mandates close at the offer's price → the listing leaves the market, visits
  are cancelled, and the closed mandates name the offer.

### Screens

| Screen | Entry point | Purpose | Data shown | Actions | Roles | States |
|---|---|---|---|---|---|---|
| Espace agent — *Offres* | Agent home | Follow the received and sent negotiations still running | Number, price, state, wait date, buyer, property | Open | A, B | received and sent; empty (section hidden); unavailable |
| Search mandate — *Suivi des correspondances* | Mandate page | Follow each property by whose turn it is, start or follow its offer | Property, visit, offer (number, price, date, state), group | Faire une offre; open the offer; confirm/send a visit; dismiss | A | new/kept, to confirm, to do, waiting, under offer, empty, unavailable, visits/offers unavailable, closed names the offer |
| Match card — *Offre* | Search mandate | Start and follow the property's offer | Number, price, state | Faire une offre; open | A | none; draft; in progress; ended |
| Offer form | *Faire une offre* on an accepted match | Set terms, attach documents | Property (fixed), price, terms, comment, documents (no ID) | Save; send | A | validation; no documents |
| Offer page — A | *Offres* | Follow and act | Terms, extracted data, state, dates, signatures | Send on (fallback); withdraw until the owner has it; *Sans suite*; close | A | draft; awaiting buyer; signed; with B (fallback); with owner; accepted; refused; expired; withdrawn; *Sans suite*; closed; empty; denied; mobile |
| Listing mandate — *Offres reçues* | Listing mandate | Offers to follow | Number, buyer, price, state | Open; relay refusal | B | empty; unavailable |
| Offer page — B | *Offres reçues* | Follow the answer, relay a refusal | Terms, extracted data, buyer, deadline | Mon client refuse; Transmettre (fallback) | B | with owner; answered; expired; to send (fallback) |
| Offer page — customer | E-mailed link | Sign or decide | Property, terms, extracted data, buyer, deadline | Signer/Approuver; Refuser; PDF once answered | Buyer, owner | signed; approved; refused; expired |
| Public listing | Public site | Show the property and its state | Property, price, *Sous offre* | Request a visit | Visitor | published; under offer; closed |

### Content & language

French, field-appropriate. Key labels: *Faire une offre*, *Envoyer au client*, *Signer*, *Refuser*, *Transmettre au
propriétaire*, *Mon client refuse*, *Sous offre*, *Sans suite*, *Clôturer*. Empty state: *Aucune offre pour ce
mandat. Quand votre client s'intéresse à un bien, faites-lui une offre.* The *Espace agent*'s *Offres* is not shown
when nothing runs; a failed read says *Les offres sont indisponibles pour le moment. Rechargez la page.* An
under-offer listing shows *Sous offre* beside the price and keeps the visit action. A refusal names who refused; a
relayed one says so.

## 7. Roles, data & permissions

- **A** sees every offer of his mandates; creates, edits a draft, sends, withdraws until the owner has it, records
  *Sans suite*, closes. A signed offer is read-only: it can only be forwarded (when the automatic hand-off failed) or
  withdrawn until it reaches the owner.
- **The buyer** sees only his own offer and terms; never B's or the owner's identity or contact.
- **B** sees an offer once its buyer has signed; follows the owner's answer and may relay a refusal; transmits it
  only when the automatic hand-off failed. He sees the buyer's name and extracted data, never his contact.
- **The owner** sees an offer once the buyer has signed: the buyer's name, terms and extracted data, never contact
  details.
- **An admin** reads everything and acts on nothing.

The form carries price, terms, comment and 0..N mandate documents (identity documents excluded). The offer page shows
the property, terms, extracted data, offer number, dates, signatures and deadline; the owner reviews that page; once
the owner answers, one final PDF with both signatures and the evidence is e-mailed to both customers. Mock data: rental and sale offers in every state, an own-inventory and a co-brokerage offer, a relayed
refusal, a fall-through, a closed deal — no contact details, no identity document.

The tenant comes from the URL (web apps) or token (server); no offer crosses tenants. The customers' e-mail addresses
are for delivery only and never returned. A signature keeps consent, time, address, the terms shown and a hash.
Customers remain unverified and must not be presented as verified.

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| The owner never uses the link | The offer stalls | The deadline expires it; B may relay a refusal |
| The owner receives an offer B would have stopped | B's relationship with his client | B is told at once, follows the answer and may relay a refusal; the agents call before the offer goes out |
| A never records a fall-through | Both mandates stay *Sous offre* | A reminder to A; no second recorder |
| Two acceptances at once | Two contracts on one listing | The first locks both; the second is refused |
| A customer has no e-mail | The offer cannot be signed | A or B adds one before sending |
| Extracted data is wrong | A bad figure decides the owner | The original is reviewed in person; the PDF marks it extracted |
| The deal is settled off-platform | The close is A's word | The platform records the declaration; it does not verify it |
| An under-offer listing is visited | A visitor learns it cannot offer | The page says *Sous offre*; offers are refused |
| The customer points at a property that never matched | A cannot offer on it | Out of scope: the offer starts from an accepted match. A manual match is a later decision, not this epic |
| Customers are not identity-verified | The signature proves less than identity | Record the evidence; never claim verification |

## 9. Decisions & open questions

### Decisions

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| 1 | An offer is a negotiation record, not a contract | The lease/sale stays outside | A contract-like document |
| 2 | Both customers sign on their own link; B may relay a refusal, never an acceptance | A trace both can show; acceptance locks the deal | Only the buyer; B records the owner |
| 3 | Acceptance parks the deal *Sous offre*; *Sans suite* reverses it; the listing stays visible and visitable but takes no offers | A deal can still collapse; the property is not sold | Closing at acceptance; an irreversible state; unpublishing |
| 4 | A records the end (fall-through and close); B's side follows | One owner of the offer's end | B recording; two agents acting |
| 5 | ~~Any published listing; no prior match~~ — superseded by 13 (2026-12-05) | The customer may point anywhere | A match required |
| 6 | Documents from the mandate; no ID; extracted data only | Protects the buyer's data | Uploading or sending files |
| 7 | The final price is the offer's; the offer is the only closure path | One agreed price, one record | A price typed at closing; direct/outside close |
| 8 | One open offer per customer × property; owner deadline seven days, tenant-configurable | No duplicates; the tenant decides | Unlimited offers; no deadline; one fixed value |
| 9 | ~~B → owner stays manual; the buyer's signature forwards the offer to B~~ — superseded by 14 (2026-12-07) | The agents call first; two different things | A manual A→B click after the signature; one word for both |
| 10 | One final PDF, e-mailed to both customers once the owner has answered | One document with both answers and the evidence; no half-signed copy | A PDF at each signature; no PDF |
| 11 | A buyer-signed offer is locked: the signature transmits it to the owner (or leaves it with B when a handoff check fails); until it reaches the owner, A may only forward it (fallback) or withdraw it. Changing a term needs a new offer, signed again by the buyer | The buyer signed specific terms; no silent edit; one trace | Editing after signature; changing terms in place |
| 12 | When A is also B (own inventory), the signature transmits the offer to the owner like any other: no extra B step and no self-acceptance; the buyer-signed terms stay read-only | One person, two roles; same trace; no special case; no self-acceptance | Editing as B; self-acceptance; a separate B step for show |
| 13 | An offer starts only from an **accepted match** of the search mandate, from the match card's *Offre* section; a property that never matched is not offered | The agent offers on the property the customer accepted; one entry point, the match card | Offering on any published listing; a manual match; a free-text property |
| 14 | The buyer's signature transmits the offer to the owner; B is told, follows the answer and may relay a refusal, but has no forward step. The manual transmit remains the fallback when a handoff check fails | B is a relay: the agents call before the offer is sent, so the extra hop only delays the owner; a failed check still has a path | A mandatory B→owner step; auto-send only when B opted in |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| 1 | The story is not filed yet | Product | No |

## 10. Glossary

| Term | Meaning |
|---|---|
| Offre | A buyer's proposal on a property his search mandate matched and he accepted, made by his agent and signed by both customers |
| *Sous offre* | Both mandates and the listing, after the owner accepted, before the deal settles |
| *Sans suite* | The recorded end of an accepted offer when the deal falls through, with a reason |
| Mandat proposé | The mandate the platform offers to an agent — not this *offre* |
| Announced documents | The mandate documents the buyer offers, by type and extracted data |
| Fall-through | The collapse of a deal after the owner accepted |

No project glossary exists; these terms move to `GLOSSARY.md` when the offer model is adopted.

## 11. Handoff to design

- **Story:** #513 · PRD-001
- **Module(s):** `ndopify-server`, `ndopify-dto`, `ndopify-partner-central`, `ndopify-esignature`, `ndopify-web`
- **Prototype directory:** `prototype/` in this PRD's folder
- **Plans:** [`docs/prd/001-offer-process/plans/`](https://github.com/wutsi/ndopify-mono/tree/design/docs/prd/001-offer-process/plans) on the `design` branch
- **Screens & states:** see §6 (do not repeat)
- **Sample data:** rental and sale offers in every state, each started from an accepted match and its card; an
  own-inventory one; a co-brokerage one; a relayed refusal; a fall-through; a closed deal naming its offer
- **Design constraints:** `DESIGN.md` governs components and tokens; French UI; tenant-formatted dates and amounts;
  pages work without JavaScript; the offer page and the final PDF share their content.
