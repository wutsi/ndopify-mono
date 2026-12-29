# Commission at closing and closure e-mail

**PRD:** PRD-009 · **Status:** ready
<!-- Status becomes `ready` when the owner approves the PRD, together with its index row. A change to a `ready` PRD
puts both back to `draft`, until the owner approves it again. -->
**UI:** yes
**Created:** 2026-12-29
**Sources:** `PRODUCT.md` · `GLOSSARY.md` · interview with the product owner of 2026-12-29 (no issue filed) · the offer, mandate, contract, co-brokerage and agent-stats domains · PRD-003 · PRD-008

## 1. Problem & why now

When a deal closes, both mandates close together at the accepted offer's price, yet no agent is told the deal closed and no record of what each agent earned exists. The closed mandate's *Commission* row is a live figure built from the mandate's own price and lease term — a buyer's budget or an owner's asking rent — which can differ from the terms the accepted offer froze. Co-brokerage makes the arithmetic harder: the listing agent's commission is shared with the agent who brought the buyer, and both agents need to know what they earn. Meanwhile *Ma performance* totals the value of closed deals but not the commissions an agent earned. Now that the accepted offer is the deal's record and a commission is a rate of the sale price or the signed lease's total rent, the closing is the one moment to compute each agent's commission from facts both customers agreed to, record it, announce it and total it.

## 2. Users & jobs

Personas are `PRODUCT.md`'s (*Users*).

| Persona | Job to be done | Must be able to |
|---|---|---|
| Buyer's agent (the search mandate's Agent; records the closing) | Know the deal closed and what they earned | Receive a short e-mail confirming the closure with the property, the price, the signed date and their own commission — and, in a co-brokered deal, the co-brokerage percentage and the share they receive — with a link to the closed mandate; read the recorded commission on the closed mandate; see their total commission earnings on *Ma performance* |
| Listing agent (the listing mandate's Agent) | Same, for their own mandate; know the co-brokerage share they owe when another agent brought the buyer | Receive their closure e-mail with the property, the price, the signed date, their own commission and, when co-brokered, the co-brokerage percentage and the share they owe, with a link to the closed mandate; read the recorded commission and co-brokerage share on the closed mandate; see their total on *Ma performance* |
| Customer (Buyer, Owner) | Already follow the deal through the offer and mandate pages | No new e-mail or screen in this PRD |

## 3. Outcomes

**Goals** — at each closing, every closed mandate's agent commission is computed from its contract's rate and the accepted offer's terms, recorded — with the co-brokerage split when two agents shared the deal — e-mailed to its agent, and totalled on *Ma performance* per transaction type and period.

**Success metrics** (names to instrument, no targets) — closings with a commission recorded; closings with no commission rate stipulated; co-brokered closings with a share recorded; closure e-mails sent; closure e-mail send failures; *Ma performance* commission-row views; agents whose all-time commission total is above zero.

**Non-goals** — collecting or paying a commission; a payment/transaction record of the deal; changing closing, offers, contract templates or rates, or the lease agreement; customer closure e-mails; a Telegram closure message; re-sending closure e-mails; commissions on the peer-visible profile *Performance* section; retroactive commissions for mandates closed before this release; admin console or CLI; changing any existing *Ma performance* metric or *Ma performance*'s peer visibility.

**Anti-goals** — an amount that differs between the e-mail, the closed mandate page and the stats total; a commission computed on a mandate's budget or asking rent instead of the accepted offer's terms; an invented rate when the mandate states none; a commission recorded on a cancellation or a fall-through; a customer receiving the commission e-mail; one agent seeing another agent's rate or commission; totals mixing transaction types or tenants; a failed e-mail preventing the closing or rolling it back.

## 4. Solution overview

At the closing of an accepted offer (the one close path, which parks then closes both mandates), the server computes and records each closed mandate's agent commission from the deal's stored facts: the mandate contract's rate, the accepted offer's price (sale) or rent × its lease term (rental), and the listing mandate's co-brokerage rate when the listing and search agents differ. The recorded figure is what the agent earned: the listing agent's own commission less the co-brokerage share it owes, the buyer's agent's own search commission plus the share it receives. After the closing commits, each closed mandate's agent receives one e-mail confirming the closure and stating their own commission figures — and, in a co-brokered deal, the co-brokerage percentage and the share; the closed mandate's *Commission* row (and the closed listing's *Co-courtage* row) reads the recorded figures; *Ma performance* adds a commission total per transaction type and period.

Alternatives rejected: computing on read from the current mandate and offer (the owner requires a stored record, so the e-mail, page and stats total share one frozen figure and survive later edits); deriving a rental's base from the mandate's lease term (the accepted offer's lease term is what the agents agreed); one combined e-mail for a co-brokered deal (two mandates, two contracts, two commissions); a Telegram closure message (the e-mail is the record).

## 5. Scope & constraints

**In scope**

1. **Earned commission recorded at closing.** Each closed mandate records its agent's earned commission: rate from the mandate's contract; base = the accepted offer's price on a sale, or its rent × its lease term on a rental; amount rounded half-up to the nearest 1 000 units of the mandate's currency (a positive amount never below 1 000); the closing date, agent and transaction type. When co-brokered (listing agent ≠ buyer's agent at closing), the listing mandate also records its co-brokerage share (its co-brokerage rate applied to the listing agent's rounded commission, rounded by the same rule): the listing agent earns its own rounded commission less the share it owes, the buyer's agent earns its own search-mandate commission plus the share it receives. A mandate whose contract states no rate (a chat-onboarded listing mandate) records none. Nothing is recorded on a cancellation or a fall-through; a recorded commission is frozen.
2. **Closure e-mail.** After the closing commits, one e-mail per closed mandate to that mandate's agent, always by e-mail — even when the agent linked Telegram, an exception to `PRODUCT.md`'s agent channel rule that the owner records there. The e-mail stays short because the agent opens the mandate for the rest: it confirms the mandate is closed and shows only the property description, the price (the final sale price; on a rental the rent and its lease term), the signed date (the date the deal closed) and the recipient's own commission (rate, base, amount) — the commission values in bold and the primary colour — plus, only when the deal was co-brokered, the co-brokerage percentage (the listing mandate's share rate), the share received or owed (the amount only when the listing mandate states a rate) and the net commission; when it was not co-brokered, no co-brokerage percentage nor share appears — and the *Voir le mandat* link to the closed mandate. A mandate with no rate stated gets the closure confirmation, the same deal facts and a line that no commission rate was stipulated; when its deal was co-brokered, the co-brokerage percentage still appears, without a share amount. The e-mail leaves out the mandate's terms block (contract duration, auto-renewal state, signature date, validity end), the offer number and every other detail the mandate page holds. Only the recipient's own figures appear, and no customer is e-mailed. A failed send is logged and not retried; nothing is sent for a cancellation or a rolled-back closing.
3. **Closed mandate page.** The *Commission* row of a closed mandate reads the recorded commission (rate, amount, base note naming the deal's lease term on a rental); the closed listing's *Co-courtage* row reads the share recorded at closing. No other mandate-page change.
4. ***Ma performance* commissions total.** Each active transaction-type card gains a commissions total row after *Total des locations* / *Total des ventes*: the sum of the agent's recorded earned commissions for that type and period, in tenant-formatted money; an active type with none shows the zero total. It follows the selected period, selecting recorded commissions by closing date. It is not shown on the peer-visible profile *Performance* section.
5. **One word, *Commission*.** A rental's commission and a sale's commission carry the same UI word: *Commission* in every label this PRD sets — the closure e-mails, the closed mandate page and *Ma performance* (*Commissions* on Location and Vente alike) — with no *frais de service* label on a rental. The glossary's *Commission* entry drops its rental *frais de service* UI note and lists *frais de service* among the words to avoid.
6. **Rounding of every commission amount.** The live *Commission* estimate (the mandate page's row, the contract send page's estimate and its preview as a rate is typed) and the co-brokerage estimate (the mandate page, the co-brokerage page, other agents' listings, match and proposal cards and e-mails), as well as the earned commission, the co-brokerage share and the net recorded at closing, round half-up to the nearest 1 000 units of the mandate's currency, any positive amount never below 1 000. The co-brokerage estimate and the closing share use the same formula — the mandate's rounded commission × the co-brokerage rate, rounded by the same rule — so the estimate and the final figure agree. Prices, rents, leases' bases, deal values and the closed-deals totals are not rounded. Example: 245 000 FCFA/month for 12 months at 8,33 % gives a base of 2 940 000 FCFA and a commission of 245 000 FCFA, not 244 902.

**Out of scope** — payment or collection; a deal payment record; closing, offer, contract or rate changes; the lease agreement; customer e-mails; Telegram; resending closure e-mails; peer-profile commissions; admin/CLI; retroactively recording earlier closings; changing existing metrics; rounding anything but commission amounts (prices, rents, deal values); re-wording pre-existing copy outside this PRD's screens that still says *frais de service* (the offer form's rental hint) — a listed drift, named in the story's plan or PR.

**Constraints** — modules: `ndopify-server` (record at closing, closure e-mail, stats read), `ndopify-dto` (the stats contract's added field, wire-compatible: an optional field the older server omits), `ndopify-mail` (the e-mail template), `ndopify-partner-central` (*Ma performance* row, closed mandate page). Tenant-scoped; only the agent reads its own commission records and total; no new customer personal data; French UI, e-mails and labels; dates, amounts and rates tenant-formatted; server-rendered, works without JavaScript.

## 6. Experience

### Flows

- **Closing:** buyer's agent closes the accepted offer (unchanged flow) → both mandates become CLOSED → each mandate records its agent's earned commission and, when co-brokered, the listing share → after commit, one e-mail per mandate to its agent.
- **Buyer's agent e-mail (sale):** closure of the search mandate at the offer's final price → the property, the final sale price, the signed date, the agent's own commission (*Commission : 5 % — 25 000 000 FCFA*) in bold primary, plus — when the deal was co-brokered — the co-brokerage percentage (*Co-courtage : 50 %*), *Part de co-courtage reçue* and the net earned → *Voir le mandat*.
- **Listing agent e-mail (sale):** closure of the listing mandate → the property, the final sale price, the signed date, the listing agent's own commission in bold primary, plus — when co-brokered — the co-brokerage percentage (*Co-courtage : 50 %*), *Part de co-courtage due* and *Commission nette* → *Voir le mandat*.
- **Rental e-mails:** the same with *Loyer* and *Durée du bail* as its price; *Commission* is the word on a rental too.
- **Short e-mail and link:** each e-mail carries only those facts and one *Voir le mandat* link to the closed mandate page; the mandate's terms block, the offer number and other details stay on the mandate page.
- **No-rate e-mail:** confirms the closure and states that no commission rate was stipulated; no amount, no share; the co-brokerage percentage appears only when the deal was co-brokered.
- **Same-agent close:** the agent holds both mandates; each closure e-mail is about its own mandate (the same deal facts, its own commission and its *Voir le mandat* link) — no co-brokerage percentage, no share, no net line.
- **Closed mandate page:** the *Commission* row shows the recorded rate and amount with its base hint (the deal's lease term on a rental); the closed listing's *Co-courtage* row shows the recorded share.
- **Ma performance:** Location and Vente cards show their commissions total below the closed-deals total; switching the period recomputes it; an active type with no recorded commission shows the zero total; an inactive type keeps *Aucune activité*; a read from an older server omits the row.

### Screens

| Screen | Entry point | Purpose | Data shown | Actions | Roles | States |
|---|---|---|---|---|---|---|
| Closure e-mail — sale | Closing commit | Confirm the closure and the recipient's commission | Property description, final sale price, signed date (closing date), the agent's commission rate and amount (values in bold primary), and — only when co-brokered — the co-brokerage percentage, the share received (buyer's agent) or owed and net commission (listing agent); no mandate terms block, no offer number | *Voir le mandat* (link to the closed mandate) | The closed mandate's agent only | buyer's agent; listing agent; same-agent close (no co-brokerage line); co-brokered; no rate stated; mobile |
| Closure e-mail — rental | Closing commit | Same, with the rental's price | Property description, rent and lease term (*Loyer*, *Durée du bail*), signed date (closing date), *Commission* rate and amount (values in bold primary), and — only when co-brokered — the co-brokerage percentage and the share; no mandate terms block, no offer number | *Voir le mandat* (link to the closed mandate) | Same | Same |
| Closed mandate page — *Commission* / *Co-courtage* rows | Mandate page, CLOSED | Show the closing record's figures | Recorded rate and amount; base hint (final sale price, or N months of the agreed rent); the listing's recorded co-brokerage share | None | The mandate's agent | recorded; no rate (no *Commission* row); mobile |
| *Ma performance* — commissions total | Account menu → *Ma performance* | Show total commission earnings per type and period | *Commissions* total (Location and Vente alike) after *Total des locations* / *Total des ventes* | Switch period | Signed-in agent (own page only) | 12 months; all time; active with commissions; active with zero; inactive type; unavailable read (existing); mobile |

### Content & language

French, direct. Glossary terms: *clôture* (Closing), *commission* for a rental and a sale alike (GLOSSARY, *Commission*), *part de co-courtage* (Co-brokerage share), *offre acceptée*, *prix*, *loyer*, *durée du bail*, *mandat*. Key copy:

- E-mail subject: `{tenant} : Votre mandat à {city} est clôturé` with the existing mandate suffix (`· mandat 12`); platform voice, signed `L'équipe {tenant}`, as the other agent e-mails.
- E-mail lines: the opening sentence names the closed mandate only (no offer number), e.g. *Votre mandat de recherche n° 331 est clôturé.*; *Bien* (property description); *Prix* (final sale price) or on a rental *Loyer* and *Durée du bail*; the signed date (*Clôturé le*, the date the deal closed); *Commission* on both a rental and a sale, worded *8,33 % — 1 200 000 FCFA*; *Co-courtage : 50 %*, *Part de co-courtage reçue* / *Part de co-courtage due* as an amount, and *Commission nette*, only when the deal was co-brokered — a same-agent close shows none of these; no-rate line *Aucune commission n'est stipulée sur ce mandat.*; button *Voir le mandat*, linking to the closed mandate page.
- Emphasis (UI note for the designer): the recipient's commission values — the *Commission* value and, when co-brokered, the share and *Commission nette* amounts — are bold and in the primary colour (`#1d7edf`, the mails' `.text-primary` class wrapped in `<strong>`, as the existing e-mails emphasise *approuvé* / *en ligne*); the labels and every other fact stay the default text colour. `#1d7edf` on white measures 4.12:1 (`DESIGN.md` › *Colors*): below WCAG AA's 4.5:1 for 16 px body text, and above AA's 3:1 large-text threshold only when bold at 18.66 px or more — so the designer sizes the emphasised value for that threshold (or records the exception) and never darkens the primary; the *Voir le mandat* button keeps its primary fill, the commission value the primary text colour.
- Mandate page hints (existing words): *Calculée sur le prix de vente final.* on a sale; *Calculée sur N mois du loyer convenu.* on a rental, with the deal's lease term.
- *Ma performance* label: *Commissions*, on Location and Vente alike; the row sits after *Total des locations* / *Total des ventes*.
- Commission amounts are whole thousands (*245 000 FCFA*, never *244 902 FCFA*): the contract send page's estimate, the mandate page's *Commission* row, the co-brokerage estimate, the closure e-mails and the recorded figures all follow the one rounding rule (§5 item 6).

## 7. Roles, data & permissions

- **Buyer's agent** — closes as today; receives its own search mandate's closure e-mail (when co-brokered, with the co-brokerage percentage and the share received); reads the recorded commission on its closed search mandate; sees its commission total on *Ma performance*. Never sees the listing agent's rate or commission.
- **Listing agent** — receives its own listing mandate's closure e-mail (when co-brokered, with the co-brokerage percentage, the share owed and its net); reads the recorded commission and co-brokerage share on its closed listing mandate; sees its total on *Ma performance*. Never sees the buyer's agent's rate or commission.
- **Same agent on both mandates** — receives two e-mails, one per mandate, each showing its own commission alone (no co-brokerage line); its total adds both commissions; no share is applied (not co-brokered).
- **Customers** — nothing new: no commission e-mail, no change to their offer or mandate pages; the mandate contract keeps stating the rate, not an amount.
- **Other agents, parties and tenants** — no access to an agent's commission record or total; the peer profile *Performance* section keeps its existing rows only.
- **Data** — from the closed deal: the mandate contract's rate, the accepted offer's price, lease term and currency, the listing mandate's co-brokerage rate, the agents' ids, the mandate's id and the closing date. Recorded per closed mandate: agent, transaction type, closing date, rate, base, gross commission amount, co-brokerage share amount when co-brokered, earned amount, currency — each amount rounded by the rule of §5 item 6. No new customer personal data, no document, no payment data.
- **Mock data** — the `busy-agent` persona's closed mandates: a sale and a rental, a co-brokered listing with a share, a same-agent close, a chat-onboarded listing without a rate, and an agent with no closed deal; visibly fake numbers, French tenant-formatted amounts, dates and rates.

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| A commission computed on the mandate's price or lease term instead of the accepted offer's terms | An agent disputes the amount | Base always the accepted offer's frozen terms, recorded once at closing; acceptance pins a mandate whose budget and lease term differ from the offer |
| A rental's recorded base differs from a later signed lease agreement | Disagreement between records | The lease agreement locks its rent and lease term from the accepted offer (PRD-008); the closing record is the commission's record |
| Co-brokerage share misunderstood (buyer's agent also earns its own search commission) | Dispute between agents | Owner's decision, recorded in §9; each e-mail shows only the recipient's own breakdown; contracts unchanged |
| Earlier closings have no commission record | All-time total starts at the release | Owner's decision not to retro-compute; the page shows recorded commissions only; a later measured backfill can add them |
| E-mail repeated or sent for a rolled-back closing | Wrong or duplicate notice | Sent after commit from the closing, only for CLOSED; no retry job; an ordinary failure is logged |
| The stats total disagrees with the e-mail and the page | Trust in the figures | One recorded figure read by all three; one rounding rule (half-up to the nearest 1 000) |
| Rounding moves the commission from the exact percentage (e.g. 244 902 → 245 000) | An agent's hand calculation disagrees by a few hundred | One rule on every surface (estimate, page, e-mail, stats); the recorded rate and base stay on the mandate page; the estimate equals the final figure |
| Commission totals keyed differently from the other rows | Confusing mismatch with the closed-deals total | Commissions selected by closing date and defined so; existing rows keep their cohorts |
| Primary-colour commission text on white measures 4.12:1, below WCAG AA 4.5:1 for normal-size text | Some agents read the emphasised amount less comfortably | `DESIGN.md` says never to darken the primary: the designer sizes the emphasised value for the large-text threshold (bold ≥ 18.66 px, AA 3:1) or records the exception; labels stay default text |

Assumptions: closing always records the accepted offer on both mandates (#520); a signed contract's rate does not change after closing; a rental offer requires its lease term; the mandate's currency is the deal's currency; a chat-onboarded listing mandate has no contract rate. Every assumption rests on a decision in §9 or existing behaviour.

## 9. Decisions & open questions

### Decisions

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| D1 | Each closed mandate records its agent's earned commission at closing — rate, base, gross amount, co-brokerage share when co-brokered, earned amount, currency, closing date, transaction type | The owner requires a stored record; the e-mail, the page and the stats total read one frozen figure | computing on read |
| D2 | Base: a sale's accepted offer price; a rental's accepted offer rent × the accepted offer lease term | The terms both customers accepted; the mandate's price is a budget or asking rent and its lease term may differ | the mandate's own price and lease term; a signed lease agreement only |
| D3 | Co-brokered deal: listing agent earns its own commission less the co-brokerage share; buyer's agent earns its own search commission plus the share received; share = co-brokerage rate × the listing agent's rounded commission, rounded half-up to the nearest 1 000; the listing agent's net is its rounded commission less the rounded share | Owner's decision; each contract is due independently; the share already exists on the listing mandate | each mandate's own commission only; share only to the buyer's agent |
| D4 | One closure e-mail per closed mandate to its agent, always e-mail; the same agent on both mandates gets two; a failed send is logged, never retried | Owner's decision; each mandate has its own agent, contract, commission and page; the e-mail is the record | one combined e-mail; a per-offer e-mail; Telegram-first channel; a retry job |
| D5 | Only the recipient's own figures appear — plus, in a co-brokered deal, the deal's co-brokerage percentage, already visible on the listing — never the other agent's rate or commission; no customer e-mail | Agents already know their own contract and the listing's co-brokerage share; customers are not the audience | customer closure e-mail; cross-agent figures |
| D6 | A mandate with no commission rate: the e-mail confirms the closure with no rate or amount; nothing is recorded; no share is computed from it | Never invent a rate; the mandate has no contract | applying a default rate |
| D7 | *Ma performance* adds a per-type total after *Total des locations* / *Total des ventes*: *Commissions* on both Location and Vente; own page only | Owner's decision; an agent's earnings are business-sensitive | peer-visible commissions; no total |
| D8 | The commissions total selects recorded commissions by closing date; existing metrics keep their start-event cohorts | The commission is earned at closing, so the 12-month window means commissions earned in it | selecting by mandate taken-on date |
| D9 | Mandates closed before this release have no record and contribute 0; no retro-computation in this PRD | No stored facts give a frozen legacy figure (legacy closes lack a deal offer; legacy rental contracts may lack a rate); a later measured backfill can add them | backfilling from determinable facts; recomputing on read |
| D10 | The closed mandate page's *Commission* row and the closed listing's *Co-courtage* row read the recorded figures; no other page change | One figure everywhere | keeping the live estimate formula |
| D11 | The closure e-mail is always sent by e-mail, even to a Telegram-linked agent, with no Telegram message | Owner's decision: the e-mail is the commission record; the owner records the exception in `PRODUCT.md` | following the Telegram-first channel rule |
| D12 | The closure e-mail states the co-brokerage percentage (the listing mandate's share rate) only when the deal was co-brokered — with the share received or owed and the net; a same-agent close shows no co-brokerage percentage, share or net line | Owner's prototype review of 2026-12-29: the co-brokerage share belongs to a deal two agents shared, so its percentage appears only there (reverses the earlier always-shown rule) | showing the percentage on every closure (tried, then reversed) |
| D13 | The closure e-mail is short and per mandate: it confirms the closure and shows only the property description, the price, the signed date (the date the deal closed), the recipient's own commission and — only when co-brokered — the co-brokerage info, plus the *Voir le mandat* link to the closed mandate; the mandate's terms block (duration, auto-renewal state, signature date, validity end), the offer number and other details stay on the mandate page | Owner's prototype review of 2026-12-29: too many details for an e-mail; the agent opens the linked mandate for the rest (reverses the terms block tried before) | a full mandate terms block in the e-mail (tried, then reversed); link only, with no facts |
| D15 | The closure e-mail shows the recipient's commission values — the *Commission* value and, when co-brokered, the share and *Commission nette* — in bold and the primary colour (`#1d7edf`, the mails' `.text-primary` class); labels and other facts stay default text | Owner's prototype review of 2026-12-29: the commission is the e-mail's point and should stand out; the mails already emphasise key words in the primary colour | default text only; a different colour or a filled badge |
| D16 | Every commission amount — the live estimate (mandate page, contract send page, typed-rate preview), the co-brokerage estimate and the earned commission, share and net recorded at closing — rounds half-up to the nearest 1 000 units of the mandate's currency, a positive amount never below 1 000; the share is the rounded commission × the co-brokerage rate rounded the same way, the net the rounded commission less the rounded share | Owner's prototype review of 2026-12-29: 245 000/month × 12 at 8,33 % must read 245 000, not 244 902; whole thousands match how agents read amounts and the 8,33 % one-month rationale, and the estimate equals the final figure | rounding to the whole unit (tried, then reversed); nearest 500; rounding the rate (8,33 % as 1/12) |
| D14 | *Commission* is the one UI word for a rental's and a sale's commission — closure e-mails, closed mandate page, *Ma performance* (*Commissions* on Location and Vente); no *frais de service* label; the glossary's *Commission* entry drops its rental *frais de service* UI note and avoids *frais de service* | Owner's prototype review of 2026-12-29: one concept, one word across transaction types; the existing mandate page and contracts already say *Commission* on a rental | *frais de service* on a rental (tried, then reversed) |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| — | None — every decision is settled | — | No |

## 10. Glossary

| Term | Meaning | Avoid | Change |
|---|---|---|---|
| **Earned commission** · *Commission acquise* | The Commission an Agent earns when their Mandate closes: the Mandate contract's rate applied to the Deal's base — the accepted Offer's sale price, or its rent × its lease term — less the Co-brokerage share it owes, or plus the share it receives, when the Deal was co-brokered. The platform records it at Closing; it is settled outside the platform. | payout, payment, remuneration, gain, *honoraires* | add |
| **Commission** · *Commission* | The Agent's success fee, a rate stated in the Mandate contract and due only if the Mandate succeeds. It is used for a rental and a sale alike: no separate *frais de service* label. At Closing the platform computes and records the agent's Earned commission from that rate and the accepted Offer's terms. It is settled outside the platform. | fee (a visit fee is something else), *honoraires*, *frais de service* | change |

## 11. Handoff to design

- **Story:** — (not yet sliced) · PRD-009
- **Module(s):** `ndopify-server`, `ndopify-dto`, `ndopify-mail`, `ndopify-partner-central`
- **Prototype directory:** `prototype/` in this PRD's folder
- **Plans:** `.bir/stories/<id>/plan.md`, one per story
- **Screens & states:** see §6 (do not repeat)
- **Sample data:** the `busy-agent` persona's closed mandates — a sale and a rental, a co-brokered listing with a share, a same-agent close, a chat-onboarded listing without a rate; one agent with no closed deal; visibly fake amounts, dates and rates, French tenant-formatted; commission amounts rounded by the rule (§5 item 6) — a 245 000/month rental at 8,33 % reads 245 000, not 244 902, and the co-brokerage share, e-mail, mandate page and *Ma performance* total show the same rounded figures
- **Design constraints:** `DESIGN.md` governs components and tokens; the closure e-mails start from the `docs/prototype/server/mail/` baseline (table layout, inline styles, 600 px and 375 px frames) and the *Ma performance* and mandate-page deltas from the `docs/prototype/partner-central/` baseline (v2); server-rendered, works without JavaScript, phone-first, French; UX-1/UX-2 states are in §6
