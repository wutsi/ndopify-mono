# Lease agreement from an accepted offer

**PRD:** PRD-008 · **Status:** ready
<!-- Status becomes `ready` when the owner approves the PRD, together with its index row. -->
**UI:** yes
**Created:** 2026-12-28
**Sources:** `PRODUCT.md` · interview of 2026-12-28 (no issue filed) · the offer, mandate and contract domains · PRD-007

## 1. Problem & why now

When the owner accepts an offer on a rental, the deal is *Sous offre*: the offer holds the terms both customers agreed to (rent, advance rent, security deposit, lease term) and the listing mandate holds the property and the owner. The lease agreement is the contract of that deal, and the platform cannot produce it: the contract type exists, is numbered `BAIL` per tenant and already carries auto-renewal, yet no screen creates one and no template renders it. The listing agent drafts the bail outside Ndopify, re-keys terms already accepted, collects the parties' identity documents by hand and has them sign on paper. Every re-keyed figure risks disagreeing with what the owner accepted, and the signed document leaves no trace on the mandate. The accepted offer is the moment the terms are known and fixed, so it is the moment to create the lease agreement.

## 2. Users & jobs

Personas are `PRODUCT.md`'s (*Users*): agents, customers and contract parties.

| Persona | Job to be done | Must be able to |
|---|---|---|
| Listing agent (the Agent of the listing mandate) | Turn an accepted rental offer into a lease agreement signed by both customers | Create it from the *Sous offre* mandate, complete it, send it to the parties, follow their signatures, correct or cancel it while unsigned, find the signed copy |
| Owner (the Customer behind the listing mandate; a Contract party) | Read and sign the lease agreement for the property | Open the e-signature link, read the lease agreement, sign it, keep the signed copy |
| Renter (the Buyer behind the search mandate; a Contract party) | Read and sign the lease agreement for the property they chose | Same as the Owner |

The buyer's agent and the agent's other screens get no new job.

## 3. Outcomes

**Goals** — a rental listing mandate under offer gives its listing agent a lease agreement prefilled from the mandate and the accepted offer; the agent adds the few facts the offer does not carry; both customers sign it on the e-signature portal; the signed document is verifiable and the mandate keeps the trace.

**Success metrics** (names to instrument, no targets) — lease agreements created (count, per Tenant); share of accepted rental offers that get one; time from the offer's acceptance to sending; time from sending to the last signature; agreements cancelled or expired before signature; agreements sent with a field missing; agreements whose figures differ from the accepted offer (must be 0); signature-request e-mails sent; signature verifications from the signed PDF's QR code.

**Non-goals** — a guarantor party; a contract for a sale; creating the lease agreement automatically at closing; creating it from the buyer's side or by the buyer's agent; per-tenant or custom legal wording; editing the document after the first signature; cancelling a signed agreement; collecting the rent or deposit; the renewal rules themselves (PRD-007 owns them); changing closing; an admin console or CLI; redesigning the e-signature portal.

**Anti-goals** — a lease agreement term that disagrees with the accepted offer; an identity document number visible to anyone outside that contract's parties and the listing agent; a signature by anyone other than the party themselves; a lease agreement on a sale or on a mandate not under offer; one Tenant reading another's data; a lease agreement for a deal that fell through before signature; an agent unable to fix an unsigned draft.

## 4. Solution overview

The listing mandate page gains a *Contrat de bail* section only while a rental mandate is *Sous offre* with an accepted offer. From it the listing agent creates the lease agreement: the form is prefilled and locked from the listing mandate and the accepted offer — property, Owner, Renter, rent, advance rent, security deposit, lease term, the agent — and the agent enters only what the offer lacks: the lease start date, the Owner's and Renter's proof of identity (type and number), the permitted use and restrictions of the property, who bears the taxes and registration duties (the Renter by default), how upkeep, major repairs, alterations and utilities are allocated (sensible defaults, changeable), and optional *conditions particulières*. Saving the form leads to the agreement's page, which shows the parties (with their phone numbers from the platform's records) and the terms; Partner Central shows no contract-text preview. The French *Contrat de bail* template merges those facts, amounts and dates in the tenant's format; its *Entre les soussignés* names each party with their proof of identity and the Agent with their phone and e-mail. The *Renouvellement automatique* field, off by default, adds its own clause to the contract when checked. Sending happens from the agreement's page: it freezes the document, e-mails the Owner and the Renter their signature links on the e-signature portal — where the full contract text is read before signing — and the last signature yields the signed PDF with its public verification code. The agreement stays editable and resendable until the first signature, and the listing agent may cancel it while unsigned; the section and the agreement's page show its state and each party's signature. A declared fall-through cancels an unsigned agreement; closing neither creates nor requires one.

Alternatives rejected: **auto-creating it at closing** (the earlier plan in `PRODUCT.md`: the lease is signed before the transaction settles, and closing stays an independent record); **the buyer's agent creating it** (the lease belongs to the property and its listing agent); **editable offer figures** (the lease could contradict the offer the owner signed); **uploading a freely drafted document** (no reusable data, no trace, no verification); **a new signing surface** (the e-signature portal already reads and signs any contract).

## 5. Scope & constraints

**In scope**

1. **Trigger and link.** A rental listing mandate under offer with an accepted offer gets a lease agreement attached to that mandate and that offer; one active agreement per accepted offer; a new one may be created after a cancellation or after a later offer is accepted. A sale offer gets none.
2. **Creation and form.** The listing agent only creates, fills, sends, resends, cancels and reads it; the offer and mandate facts are read-only; the agent enters the lease start date, the proof of identity type (*Carte nationale d'identité* or *Passeport*) and number for the Owner and the Renter, *Usage autorisé* and *Restrictions* (optional, free text), who bears the *Taxes et droits d'enregistrement* (the Locataire by default, changeable to the Propriétaire), the allocation of *Entretien courant et petites réparations*, *Gros travaux de structure*, *Transformations* and *Énergies et charges* between Propriétaire and Locataire (defaults: upkeep, alterations and utilities to the Locataire, structural repairs to the Propriétaire; each changeable), and optional *conditions particulières*. The start date and both proofs of identity are required to send; a draft may be incomplete. The form offers only *Annuler* and *Enregistrer*, in creation and edit alike; sending and resending happen on the agreement's page. The contract text is read by the parties on the e-signature portal contract page before they sign, and in the signed PDF.
3. **Contract document.** One generic French *Contrat de bail* template, with fixed clauses and the merged facts, numbered `BAIL` per tenant, dates and amounts tenant-formatted; its *Entre les soussignés* names each party with their proof of identity type and number (Owner and Renter) and the listing Agent with their phone and e-mail, who does not sign. Its clauses name the permitted use and the restrictions (each left out when blank), who bears the taxes and registration duties, and the allocation of upkeep, structural repairs, alterations and utilities; a *Renouvellement automatique* clause of its own appears only when the option is checked.
4. **Send and sign.** Sending e-mails the Owner and the Renter their signature links (existing contract e-mails); each signs for themselves on the portal's existing contract page; the last signature makes it signed, with its signed PDF and public verification QR code.
5. **Lifecycle.** Draft editable and resendable until the first signature; locked after it; cancellable while unsigned; a declared fall-through cancels an unsigned agreement; an unsigned agreement expires on the contract signature deadline; a signed agreement is untouched by fall-through or closing.
6. **Renewal.** The form carries PRD-007's *Renouvellement automatique* field, off by default; when checked the contract states its own auto-renewal clause; reminders, renewals and stopping work as for any contract.
7. **Visibility.** The listing mandate page's *Contrat de bail* section exists only while the mandate is *Sous offre*, and shows the state and next action; the agreement's page shows the parties (with their phone numbers), the terms, each party's signature state, the send and resend actions, and the signed copy — no contract-text preview; the e-signature portal reuses its contract page (where the parties read the contract text) and type label. The lease agreement is named by its number alone (`BAIL-xxxx`), never *Contrat de bail n° BAIL-xxxx*.
8. **Closing.** Unchanged: closing neither creates the lease agreement nor requires one.

**Out of scope** — a guarantor; a sale contract; auto-creation at closing; a closing gate; any screen for the buyer's agent; per-tenant wording; payment of the rent or deposit; cancelling a signed agreement; renewal rules; admin console or CLI; e-signature redesign.

**Constraints** — modules: `ndopify-dto` (the contract's link to a mandate and an offer), `ndopify-server` (creation by the listing agent, the lease content, cancellation on fall-through, contract e-mails and access rules), `ndopify-partner-central` (the mandate section and the agreement's pages), `ndopify-esignature` (existing contract page, type label exists). Tenant-scoped by the existing contract rules. Personal data: the proof of identity type and number of the Owner and the Renter are new, held only on that contract, printed on the document and the signed PDF, shown only to that contract's parties and the listing agent (read-only admins as for any contract), never in lists, e-mails or the public verification page. No new role. French UI and clauses; tenant-formatted dates and amounts; server-rendered, mobile-first, works without JavaScript.

## 6. Experience

### Flows

- **Create:** rental listing mandate page (*Sous offre*) → *Contrat de bail* section → *Créer le contrat de bail* → prefilled form → agent enters start date, both proofs of identity, permitted use, restrictions, the taxes and upkeep allocations and optional *conditions particulières*, ticks *Renouvellement automatique* if wanted → *Enregistrer* (the form has no preview) → back to the agreement's page, which shows the parties (with their phone numbers) and the terms; contact details and clauses are read in the contract itself on the e-signature portal.
- **Send:** from the agreement's page → *Envoyer aux parties* → confirmation → the Owner and the Renter each receive a signature link; the mandate page and the agreement's page show *En attente de signature* with each party's state.
- **Fix before signature:** while no party has signed → *Modifier* → the form again, with *Annuler* and *Enregistrer* → save, back to the agreement's page, then resend to the parties from there.
- **Sign:** party opens the e-mail link → e-signature portal contract page → reads the lease agreement → signs (existing consent and evidence) → the other party is reminded if needed; the last signature shows *Signé* to the agent and the parties, with the signed copy.
- **Cancel:** agreement page → its danger zone → *Annuler le contrat de bail* → confirmation → cancelled; any unsigned party's link no longer signs. The mandate page's section offers no cancel action.
- **Fall-through:** the buyer's agent declares the deal *Sans suite* → an unsigned lease agreement is cancelled; a signed one stays.
- **Failure cases:** the form shows its missing required fields (start date, proofs of identity); a party's link once the agreement expired, was cancelled or was signed shows the portal's existing unavailable state; a non-listing agent, a sale, or a mandate not under offer sees no section and no form (the section disappears as soon as the mandate leaves *Sous offre*).

### Screens

| Screen | Entry point | Purpose | Data shown | Actions | Roles | States |
|---|---|---|---|---|---|---|
| Listing mandate page — *Contrat de bail* section | listing mandate page (rental, *Sous offre* only) | Show the lease agreement and its next action | state; the parties' signature states; signed date and validity end; the agreement's number only (`BAIL-xxxx`) | *Créer le contrat de bail*; open the agreement (no cancel action here) | listing agent | empty (*Sous offre*, no agreement); draft; awaiting signature (none / one signed); signed; cancelled; expired; absent when not *Sous offre*; mobile |
| Lease agreement form | mandate section (*Créer le contrat de bail* or *Modifier*) | Fill and save the lease agreement (no contract preview on this page) | read-only property, Owner, Renter, rent, advance rent, security deposit, lease term, agent; editable start date, Owner and Renter proof of identity type and number, *Usage autorisé*, *Restrictions*, *Taxes et droits d'enregistrement* bearer (default *Locataire*), *Entretien et modifications* allocations (defaults: upkeep, alterations and utilities *Locataire*, structural repairs *Propriétaire*), *Conditions particulières*, *Renouvellement automatique* (off by default) | *Annuler*; *Enregistrer* (create and edit alike) | listing agent | create (blank extras, prefilled facts, defaults); edit (draft, or before first signature); errors (missing start date, proof of identity type or number; invalid fields); denied (not the listing agent, sale, not *Sous offre*); saving; mobile |
| Lease agreement page | mandate section | Show the parties and terms, send the agreement and follow its signatures (no contract-text preview) | *Les parties*: each party's name, phone number, and signature state and date, the Agent's phone number and e-mail; *Conditions du bail*: the terms and extras (read-only, including the new clauses); in force until date when signed; renewal state (existing); signed copy | *Modifier*; *Envoyer aux parties* (send happens here) and *Renvoyer aux parties* (while unsigned); *Annuler le contrat de bail* in the page's danger zone (while unsigned); open or download the signed copy | listing agent | draft (send); awaiting signature (none / one / both pending); signed; cancelled; expired; mobile |
| E-signature portal — contract page | e-mail link | Read and sign the lease agreement | the lease agreement's content (*Entre les soussignés* with identities and the Agent's contact; the new clauses; the renewal clause when on); the parties; the caller's own signature step | *Signer* (existing consent and evidence); read the signed copy | Owner; Renter | to sign; signed; unavailable (cancelled, expired or already signed); mobile — no redesign |

### Content & language

French, direct. Glossary terms: *contrat de bail* (lease agreement), *propriétaire* (Owner), *locataire* (Renter), *mandat de mise en location* (listing mandate), *sous offre* (under offer). Key labels: *Contrat de bail*; *Créer le contrat de bail*; the agreement named by its number alone (`BAIL-xxxx`), never *Contrat de bail n° BAIL-xxxx*; *Date de début du bail*; *Justificatif d'identité* (options *Carte nationale d'identité*, *Passeport*) and *Numéro du justificatif*; *Usage autorisé* (facultatif); *Restrictions* (facultatif); *Taxes et droits d'enregistrement* — who bears them: *Locataire* (default) or *Propriétaire*; *Entretien et modifications* — *Entretien courant et petites réparations*, *Gros travaux de structure*, *Transformations*, *Énergies et charges*, each *Locataire* or *Propriétaire*; *Conditions particulières (facultatif)*; *Renouvellement automatique* (form field, off by default); *Les parties*; *Conditions du bail*; *Envoyer aux parties*; *Renvoyer aux parties*; *Enregistrer*; *Modifier*; *Annuler*; *Annuler le contrat de bail*; *En attente de signature*; *Signé le*; *Valable jusqu'au*. Under *Entre les soussignés*: each party with their e-mail and proof of identity type and number, the listing Agent with their phone and e-mail. The national identity card always reads *Carte nationale d'identité*, never *CNI*, in the form, the lease page and the contract. Empty state: *Aucun contrat de bail.* with the line *Créez le contrat de bail pour le faire signer au propriétaire et au locataire.* Proof of identity numbers are shown on the contract page only, as entered.

## 7. Roles, data & permissions

- **Listing agent** — the only Partner Central role that sees the lease agreement: creates it on their own rental listing mandate while it is *Sous offre*; edits and resends until the first signature; cancels while unsigned from the agreement page's danger zone only; reads the signed copy. The mandate page's section shows the state and actions to create or open the agreement, never a cancel action. The section and its pages exist only while the mandate is *Sous offre* — outside it (approved, closed, fallen through) they are not shown.
- **Buyer's agent** — no new screen, no new state; the renter and the agreement are not shown on the search mandate.
- **Owner and Renter** — the two contract parties and the only signers, each from their own e-signature link; they see the full lease agreement and their own signature step. The listing agent is named on the agreement as the Agent, with their phone and e-mail, and does not sign. No other agent, party or Tenant can read it (existing contract access rules).
- **Data** — from the listing mandate and the accepted offer, read-only: property (category, type, rooms, area, furnishing, city, neighbourhoods, amenities), Owner's name, e-mail and phone number (the WhatsApp number on their customer record), Renter's name, e-mail and phone number (the same on their customer record), rent, advance rent, security deposit, lease term, the agent's name, phone number (their profile's WhatsApp number) and e-mail, the offer's reference. The parties' phone numbers are platform data, never entered by the agent, and shown in the lease page's *Les parties* section only — the contract text keeps only the Agent's phone and e-mail under *Entre les soussignés*; a party with no number on record shows none. Entered by the listing agent: lease start date; Owner's and Renter's proof of identity type and number; *Usage autorisé* and *Restrictions* (optional); *Taxes et droits d'enregistrement* bearer (default *Locataire*); the *Entretien et modifications* allocations (defaults: upkeep, alterations and utilities *Locataire*, structural repairs *Propriétaire*); *Conditions particulières* (optional). Derived: the tenant-`BAIL` number, the signature evidence and the signed PDF; automatic renewal state.
- **Mock data** — the existing `busy-agent` persona's rental listing mandate: one under offer with no lease agreement; drafts, an agreement awaiting signature with one party signed, a signed one and a cancelled one; the new fields filled with sample values and their defaults, and the Agent's phone and e-mail; French tenant-formatted dates and amounts; no real names or identity numbers (use visibly fake ones).

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| The generic clause wording does not suit a Tenant's practice | A lease the parties would not sign | Wording reviewed on the contract page of the e-signature portal's prototype at approval; per-tenant wording is a later PRD |
| An identity document number leaks outside its contract | Personal data exposed | Held on the contract only; shown to its parties and its listing agent; never in lists, e-mails or the public verification page |
| An incomplete or mistaken proof of identity is sent | Wrong data in a signed document | Required at send; editable and resendable until the first signature; once signed, a correction is a new agreement, outside this PRD |
| A signed lease agreement on a deal that falls through | The platform keeps a signed document of a dead deal | The signed agreement is not undone; fall-through only cancels an unsigned one |
| The lease agreement disagrees with the accepted offer | Dispute over what was agreed | Offer and mandate facts locked in the form; impossible to change them |
| Closing waits for the lease agreement | A deal unable to close | Closing stays independent (a decision in §9) |
| A party never signs | An unsigned lease after the deadline | The contract signature deadline expires it; the agent can create a new one while the deal is under offer |

Assumptions: the accepted rental offer always carries rent, advance rent, security deposit and lease term (the offer form requires them); the existing contract signature deadline, evidence and signed PDF apply unchanged; the listing mandate's agent is still the agent when the offer is accepted; a blank *Usage autorisé* or *Restrictions* leaves its clause out of the contract text; the default taxes and upkeep allocations are edited by the agent when the parties agreed otherwise. Every assumption points to a decision in §9.

## 9. Decisions & open questions

### Decisions

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| D1 | The listing agent creates the lease agreement once a rental offer is accepted (mandate *Sous offre*); it is attached to the listing mandate and the accepted offer | The lease is signed before closing; the accepted offer is where terms are fixed | auto-creation at closing; staying off-platform |
| D2 | Rentals only; a sale offer gets no contract | The lease agreement is the rental's contract | a sale contract |
| D3 | Only the listing agent acts in Partner Central; the buyer's agent gets nothing new | Feature names the listing agent; least surface | buyer's agent co-creating or viewing |
| D4 | A *Contrat de bail* section on the mandate page while *Sous offre* only, a create/edit form page, an agreement page that shows the parties and terms and sends; the e-signature portal's existing contract page is reused | Mirrors the mandate contract send page; the portal already signs any contract; the section is the under-offer deal's next action | inline form; new signing flow; a section kept after closing or fall-through |
| D5 | Owner and Renter are the signing parties; the listing agent is named as Agent and does not sign; the buyer's agent is not named | Lease agreement is between Owner and Renter; agent does not sign the mandate contract either | agent signing; buyer's agent as a party |
| D6 | No guarantor in this PRD | Owner's scope call for now | adding a guarantor |
| D7 | Mandate and offer facts prefilled and locked; the agent enters the start date, both proofs of identity, *Usage autorisé*, *Restrictions*, the taxes and upkeep allocations and optional *conditions particulières* | The lease must not contradict the accepted offer | editable offer figures; free-form upload |
| D8 | One generic French *Contrat de bail* template in the plan; no per-tenant wording | Matches the four mandate contract templates | per-tenant wording; agent-uploaded document |
| D9 | Editable and resendable until the first signature, locked after; cancellable while unsigned; signed PDF with public verification; unsigned expiry follows the contract signature deadline | Matches the existing contract model | editable after signature; cancelling a signed agreement |
| D10 | A declared fall-through cancels an unsigned agreement and leaves a signed one alone; closing neither creates nor requires the lease agreement; this replaces `PRODUCT.md`'s plan to auto-create it at closing (the owner updates that file) | Closing stays an independent record of the deal | blocking closing; auto-creation at closing |
| D11 | The lease agreement inherits PRD-007's automatic renewal option as a form field, off by default; when checked the contract states its own auto-renewal clause in the text the parties read and sign | Same contract model; the signed document carries the clause on its own | leaving renewal out; a sentence inside the duration clause |
| D12 | The lease start date and both proofs of identity are required to send; a draft may be incomplete | A signable bail needs its start date and party identities | sending incomplete documents |
| D13 | The *Contrat de bail* section and its pages exist only while the mandate is *Sous offre*; closed, fallen-through or approved mandates show none | Owner's review: the section is the under-offer deal's action | keeping a read-only section after closing or fall-through |
| D14 | The contract's *Entre les soussignés* names each party with their proof of identity type and number and the listing Agent with their phone and e-mail | The signers' identities and the agent's contact belong on the document; Owner's review | identities only in a separate clause; no agent contact |
| D15 | New clauses entered by the agent: *Usage autorisé* and *Restrictions* (free text, optional — left out when blank); *Taxes et droits d'enregistrement* borne by the *Locataire* by default (changeable); *Entretien et modifications* allocates upkeep, structural repairs, alterations and utilities (defaults: upkeep, alterations and utilities to the *Locataire*, structural repairs to the *Propriétaire*; each changeable) | Owner's review: the bail must state who pays the taxes and who maintains what | fixed clauses only; no default responsibility |
| D16 | The lease agreement form offers only *Annuler* and *Enregistrer*, in creation and edit alike; sending and resending happen on the agreement's page | Owner's review: the form only fills and saves the agreement | a creation form with a send button (superseded D16); three buttons |
| D17 | Wherever the lease agreement is named by reference, it reads its number alone (`BAIL-xxxx`), never *Contrat de bail n° BAIL-xxxx* | Owner's review: the number is the reference | the prefixed label |
| D18 | No contract-text preview in Partner Central: the form only fills and saves, the agreement's page shows the parties and terms and sends; the contract text is read by the parties on the e-signature portal contract page before signing, and in the signed PDF | Owner's review: the preview section left both the form and the lease page; the agent reviews the structured terms and the parties before sending, the document itself lives where it is signed | preview in the form (superseded); preview on the lease agreement page (superseded); no reading at all before signing |
| D19 | The lease agreement page's *Les parties* section shows each party's phone number — Owner and Renter from the WhatsApp number on their customer record, the Agent from their profile — never entered by the agent and not added to the contract text | Owner's review: the agent needs to call the parties from the page; the numbers are already on the platform | hand-entered phone fields in the form; no phone numbers; phones added to the contract text |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| — | None: every decision is settled in the interview | — | — |

## 10. Glossary

`GLOSSARY.md` exists and already defines *Lease agreement* · *Contrat de bail*, *Owner* · *Propriétaire*, *Renter* · *Locataire*, *Under offer* · *Sous offre* and *Contract party* · *Contractant*. Proposed additions and changes for the owner to make (no agent writes the glossary):

| Term | Meaning | Avoid | Change |
|---|---|---|---|
| **Contract party** · *Contractant* | On a lease agreement the signing parties are the Owner and the Renter; the listing Agent is named on it and does not sign | — | change |
| **Proof of identity** · *Justificatif d'identité* | The identity document (*Carte nationale d'identité* or *Passeport*) and its number that a Lease agreement records for the Owner and the Renter, distinct from an Agent's Identification | ID number, ID, Identification | add |
| **CNI** · *Carte nationale d'identité* | The national identity card accepted as a Party's Proof of identity on a Lease agreement; written in full as *Carte nationale d'identité* in UI copy and contracts, never *CNI* | ID card, national ID, carte d'identité | add |
| **Special conditions** · *Conditions particulières* | The optional free-text clauses the listing agent adds to a Lease agreement | clauses, remarks | add |
| **Permitted use** · *Usage autorisé* | The use the Lease agreement allows for the Property, entered by the listing agent | destination, usage | add |
| **Restrictions** · *Restrictions* | The limits the Lease agreement places on the Renter's use of the Property, entered by the listing agent | prohibitions, bans | add |
| **Taxes and registration duties** · *Taxes et droits d'enregistrement* | The taxes and stamp or registration duties of a Lease agreement, borne by the Renter unless the listing agent assigns them to the Owner | stamp duty, registration fee | add |
| **Maintenance and alterations** · *Entretien et modifications* | The split between the Owner and the Renter of routine upkeep, major structural repairs, alterations and utilities in a Lease agreement | repairs, works | add |

## 11. Handoff to design

- **Story:** not filed · PRD-008
- **Module(s):** `ndopify-partner-central` (the mandate page section, the lease agreement form and page); `ndopify-esignature` (existing contract page and type label); `ndopify-server` (creation, lease content, cancellation on fall-through, contract e-mails and access); `ndopify-dto` (the contract's link to the mandate and offer).
- **Prototype directory:** `prototype/` in this PRD's folder
- **Plans:** `plans/` in this PRD's folder
- **Screens & states:** see §6 (do not repeat; the form adds *Usage autorisé*, *Restrictions*, *Taxes et droits d'enregistrement*, *Entretien et modifications* and *Renouvellement automatique* with no preview on it; the agreement's page shows the parties with their phone numbers and the terms, and sends, with no contract-text preview; the contract read on the portal gains its clauses and *Entre les soussignés* identities and Agent contact)
- **Sample data:** see §7
- **Design constraints:** `DESIGN.md` (and `docs/references/design/`) governs components and tokens; UX-1/UX-2 states are in §6. French UI, tenant-formatted dates and amounts, server-rendered, works without JavaScript and on mobile. Standing prototypes `docs/prototype/partner-central/v2/` and `docs/prototype/esignature/` are the baseline; the mandate contract send page (`mandate/contract.html`) and the e-signature contract page (`contract.html`) are the models for the new pages.
