# Contract auto-renewal

**PRD:** PRD-007 · **Status:** ready
<!-- Status becomes `ready` when the owner approves the PRD, together with its index row. -->
**UI:** yes
**Created:** 2026-12-24
**Sources:** `PRODUCT.md` · interview of 2026-12-24 (no issue filed) · contract domain and job · the four mandate contract templates (`mandate/contract/*.mjml`) · Partner Central mandate contract page and mandate page · e-signature portal

## 1. Problem & why now

Every contract has a fixed duration: a mandate contract is sent for 1–12 months (6 by default), its end date is set
from its last signature, and past that date the contract expires. When the end date comes, the agent has to negotiate
again, send a new contract and have the customer sign it, or work without a valid mandate. In the field, mandates and
leases are commonly renewed by *reconduction tacite*: the contract carries on for the same duration unless a party
stops it. Without that option, mandates lapse while the agent is still working the property, and customers are asked
to sign again a document they already agreed to.

## 2. Users & jobs

The personas are `PRODUCT.md`'s (*Users*): agents (both kinds), customers and contract parties.

| Persona | Job to be done | Must be able to |
|---|---|---|
| Agent (the mandate's agent) | Keep a mandate contract in force from one term to the next without sending it again | Choose auto-renewal when sending the contract; see its state, end date and renewal history on the mandate; stop a renewal before the end date; receive reminder, renewal and stop e-mails |
| Customer (the contract party who signs) | Know whether they are committed for another term and stop it | Read the renewal clause before signing; see the auto-renewal state, end date and renewal history on their contract page; stop a renewal before the end date; receive reminder, renewal and stop e-mails |
| Contract party of a lease agreement | Same as the customer, on a multi-signer contract | Same, once the lease agreement flow exists |

## 3. Outcomes

**Goals** — a contract can carry auto-renewal, off by default, chosen at send; the signed document states it; at each
end date the contract renews for the same duration without a new signature; the agent or the customer can stop a
renewal before the end date; every renewal and stop leaves a trace.

**Success metrics** (names to instrument, no targets): contracts sent with auto-renewal on (count and share, by
type and Tenant); renewals (count, by type and Tenant); renewals stopped by agent and by customer; stops made from
the reminder e-mail link and from the contract page; reminder e-mails sent; renewal e-mails sent; renewals of a closed
or cancelled mandate (must be 0); renewing terms with no reminder; renewals whose end date is not the previous end
date plus the duration.

**Non-goals** — renewal by signing a new contract; changing the duration or any other term at renewal; a notice
period or penalty; auto-renewal on an unsigned contract; auto-creating the lease agreement when a rental mandate
closes; offers; a customer account; tenant-level defaults; admin console or CLI; turning auto-renewal on after
signature; changing what expiry does to a mandate.

**Anti-goals** — a contract renewing after its mandate was closed or cancelled; a cancelled contract renewing; a
customer who cannot stop a renewal before the end date; a renewal with a new contract number or a new signature; a
signed PDF whose clause contradicts the renewal setting; auto-renewal on by default; a renewal that silently changes
the duration, commission or visit fee; another Tenant reading or stopping a contract; a hidden renewal the customer
was never told about.

## 4. Solution overview

*Auto-renewal* is a per-contract option, off by default. The agent ticks *Renouvellement automatique* when sending a
mandate contract, next to its duration; the contract's text then states that the mandate renews tacitly for the same
duration at each end date, unless a party stops it before the end date. When the last party signs, the end date is the
signature date plus the duration. With auto-renewal on, the contract stays in force at the end date and runs another
term of the same duration — same number, same signed PDF, no new signature — repeating each term until stopped. With
it off, the contract expires at its end date exactly as today. Before the end date, the agent (on the mandate page) or
the customer (on the e-signature contract page, reached from the reminder e-mail) can stop the next renewal; stopping
leaves the current term unchanged and is final. A closed or cancelled mandate stops any renewal, and a cancelled
contract never renews. A reminder e-mail goes out 30 days before each end date (at the term's start when the term is
shorter than 30 days), a renewal e-mail on each renewal, and a stop is e-mailed. The renewal history is shown on both
pages.

Rejected alternatives: **renewal by signing a new contract** (a new document and signature each term — the opposite
of common practice, and a lapsed mandate during the signature window); **an open-ended contract** (loses the fixed
commitment the customer consented to and the *Valable jusqu'au* date); **auto-renewal on by default** (binds a
customer past the signed term without explicit consent); **a notice period before the end date** (adds a hidden
deadline; the end date already shown is the rule); **turning auto-renewal back on after signature** (changes signed
terms without the customer's consent); **a tenant-level default** (the choice belongs to each contract).

## 5. Scope & constraints

**In scope**

1. **Option at send.** The mandate contract send page gets a *Renouvellement automatique* checkbox, off by default,
   included in *Ce que le client signera*; the option is saved with the contract's terms and may change until the
   contract is signed (reopening the send page before signature).
2. **Contract clause.** The four mandate contract templates state the renewal when the option is on, and keep today's
   fixed-duration sentence when it is off; existing contracts keep their content.
3. **Renewal at the end date.** A signed contract with auto-renewal on extends by its duration for a new term at its
   end date, anchored on the previous end date, without a new signature, number or PDF. Contracts with auto-renewal off
   expire as today.
4. **Stopping a renewal.** The mandate's agent stops it on the mandate page; the customer stops it on the e-signature
   contract page after signing in with their e-mail code, or from the reminder e-mail's link. Any time before the end
   date; next renewal only; final. The action names what it will do, asks once and announces the result. A cancelled
   contract never renews; a closed or cancelled mandate stops its contract's renewal.
5. **Communication.** Reminder e-mails (customer and agent) 30 days before each end date, or at the term's start when
   the term is shorter than 30 days, with the renewal date and how to stop it; a renewal e-mail (customer and agent) on
   each renewal with the new end date; a stop e-mails the agent and confirms to the customer.
6. **Visibility.** The mandate page's *Termes du contrat* section shows the auto-renewal state, the end date and the
   renewal history, with the stop action for the agent; the e-signature portal has a page for the signed contract
   showing the same and the stop action for the customer.
7. **Lease agreement.** The option and the renewal rules live on the contract, so a lease agreement gets them through
   the same model; its creation flow and template do not exist yet and are out of scope.

**Out of scope** — renewal by signing a new contract; changing terms at renewal; notice period; lease agreement
creation flow or template; changing expiry's effect on a mandate; offers; customer accounts; tenant defaults; admin
or CLI.

**Constraints** — modules: `ndopify-dto` (shared contract fields), `ndopify-server` (terms, renewal job, templates,
e-mails, contract access), `ndopify-partner-central` (send page, preview, mandate page state/history/stop),
`ndopify-esignature` (signed contract page and stop action). Tenant-scoped; no new personal data (the contract
parties' e-mail addresses are already held); no new role; the server enforces who may stop; French UI and clauses;
tenant-formatted dates; server-rendered, mobile-first, works without JavaScript.

## 6. Experience

### Flows

- **Send with auto-renewal:** mandate page → *Envoyer au client* → send page → pick the duration, tick
  *Renouvellement automatique* → preview shows the clause → send → customer signs → mandate page shows
  *Renouvellement automatique : Activé* and *Valable jusqu'au* [date].
- **Renewal:** 30 days before the end date (or at term start when shorter), customer and agent get the reminder → at
  the end date the contract renews for the same duration, a history line is added, both get the renewal e-mail.
- **Agent stops:** mandate page → *Termes du contrat* → *Arrêter le renouvellement* → confirmation → state
  *Désactivé*, current end date unchanged, customer e-mailed.
- **Customer stops:** reminder e-mail → *Gérer mon contrat* → sign in by e-mail code → contract page → *Arrêter le
  renouvellement* → confirmation → state *Désactivé*, agent e-mailed.
- **Mandate ends:** mandate closed or cancelled → contract no longer renews; the mandate page and contract page show
  renewal off.
- **No renewal:** auto-renewal off or stopped → at the end date the contract expires as today; the mandate is
  unchanged.

### Screens

| Screen | Entry point | Purpose | Data shown | Actions | Roles | States |
|---|---|---|---|---|---|---|
| Contract send page | Mandate page, *Envoyer au client* / *Renvoyer* | Set the terms before signing | Duration, commission, visit fee, *Renouvellement automatique* checkbox, *Ce que le client signera* preview with the clause | Tick/untick; send or resend | Mandate's agent | New (off); resent with on; validation error keeps the answer; unavailable |
| Mandate page — *Termes du contrat* | Mandate page | Show the terms and manage renewal | Duration, *Renouvellement automatique : Activé/Désactivé*, *Valable jusqu'au*, renewal history | *Arrêter le renouvellement* (when on and signed) | Mandate's agent (action); other agents read-only | Not sent; pending signature; signed on; signed off; stopped; renewed; ended |
| Stop confirmation (Partner Central) | Mandate page stop action | Prevent an accidental stop | What stops: the contract ends on [date] and will not renew | *Arrêter le renouvellement*; *Annuler* | Mandate's agent | Confirm; cancel; failed |
| E-signature contract page | Reminder e-mail link; sign-in by e-mail code | Show the signed contract and manage renewal | Contract type and number, signed date, auto-renewal state, end date, renewal history | *Arrêter le renouvellement* | Contract party | Signed on; off; stopped; ended; unavailable (not yours) |
| Stop confirmation (e-signature) | E-signature contract page stop action | Prevent an accidental stop | Same consequence copy | *Arrêter le renouvellement*; *Annuler* | Contract party | Confirm; cancel; failed |
| Reminder e-mail | Job, 30 days before the end date (or term start if shorter) | Warn before renewal and give the stop path | Contract type and number, renewal date, how to stop | *Gérer mon contrat* (customer) / *Voir le mandat* (agent) | Customer; agent | On (each term); stopped (no e-mail) |
| Renewal e-mail | Each renewal | Record the new term | New end date, how to stop the next one | *Gérer mon contrat* / *Voir le mandat* | Customer; agent | Renewed |
| Stop e-mail | A stop by either side | Confirm the outcome | Contract, end date, who stopped | *Voir le mandat* | Agent; customer | Stopped by agent; stopped by customer |
| Contract document | Preview; signing page; signed PDF | State the optional renewal | Duration sentence plus the renewal clause when on | — | Customer, agent | With clause; without |

### Content & language

French, direct, field-appropriate. Labels: *Renouvellement automatique*, *Activé*, *Désactivé*, *Arrêter le
renouvellement*, *Gérer mon contrat*, *Valable jusqu'au*, *Renouvelé le [date] jusqu'au [date]*. Checkbox helper: *Le
mandat sera renouvelé automatiquement pour la même durée à chaque échéance. Vous ou le client pourrez arrêter le
renouvellement avant l'échéance.* Clause when on: *Le présent mandat est conclu pour une durée de [N] mois à compter
de la date de sa signature. Il est renouvelé tacitement pour cette même durée à chaque échéance, sauf opposition de
l'une des parties notifiée avant l'échéance.* When off, the existing sentence is unchanged. Stop confirmation: *Le
renouvellement automatique sera arrêté. Le contrat prendra fin le [date] et ne sera pas renouvelé. Cette décision ne
peut pas être annulée.* Result: *Le renouvellement automatique est arrêté.* Error: *Le renouvellement n'a pas pu être
modifié. Réessayez.*

## 7. Roles, data & permissions

- **Mandate's agent:** sets the option at send; sees the state, end date and history on the mandate; stops the renewal;
  receives reminder, renewal and stop e-mails. Other agents of the Tenant read the terms as today, without the action.
- **Customer (contract party):** reads the clause before signing; signs in to the e-signature portal by e-mail code as
  today; sees the state, end date and history on the signed contract page; stops the renewal; receives notification
  e-mails. On a multi-signer contract, any signing party may stop.
- **Refusals:** the server enforces who may stop; another party or another Tenant gets the not-found answer; no
  cross-tenant read or write.
- **Data:** the option and the renewal history are held on the contract; no new personal field; e-mails use the
  addresses already held on the contract parties; no personal data in logs beyond identifiers.
- **Sample data for the prototype:** synthetic Tenant, agents, customers and mandates: a signed contract mid-term
  with auto-renewal on; one renewed twice (history); one stopped by the customer; one with auto-renewal off; one
  pending signature with the option on; a closed mandate. French tenant-formatted dates. No real names or data.

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| The renewal job fails or runs late | A contract passes its end date without renewing | Renewal anchors on the previous end date, not the run date; the job catches up and records each renewal once |
| Renewal on a closed or cancelled mandate, or a cancelled contract | A mandate renewed after it ended | Closed or cancelled mandate stops renewal; cancelled contract never renews; acceptance checks it |
| Signed PDF contradicts the renewal setting | False legal record | Clause generated with the terms; off-only after signature |
| A short term (1 month) reminder falls before the term starts | No reminder | Reminder at the term's start when the term is shorter than 30 days |
| Customer never learns of the renewal | Surprise commitment, dispute | Clause in the contract, reminder e-mail, state and stop on the contract page |
| Lease agreement has no template yet | Option unused on leases | Option held on the contract; lease flow gets the clause when built |

Assumptions: existing contracts have auto-renewal off and keep their signed content; the customer returns through
the reminder e-mail and signs in by e-mail code, as today.

## 9. Decisions & open questions

### Decisions

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| D1 | Auto-renewal exists on all contract types; offered today on the mandate contract send page, on the lease agreement when its flow exists | Common practice; same contract model | mandate only; lease only |
| D2 | Tacit renewal: same contract, same duration, no new signature, same number and signed PDF, repeated until stopped | Common practice; the signed evidence stands | re-sign each term; open-ended |
| D3 | Off by default, chosen by the agent at send | Explicit consent | on by default; tenant default |
| D4 | The clause is in the contract's text when on; unchanged sentence when off | The signed document states the terms | no clause |
| D5 | After signature, renewal can only be stopped, never turned on | Signed PDF carries the clause; no term change without consent | toggle both ways; amendment to sign |
| D6 | Agent stops on the mandate page; customer stops on the e-signature contract page or the reminder link | No customer account; e-mail-code sign-in as today | agent only; customer by phone |
| D7 | Stop any time before the end date; next renewal only; current term unchanged | End date already shown; no hidden deadline | notice period; per-contract notice |
| D8 | Reminder 30 days before each end date (at term start if shorter), renewal e-mail, stop e-mails | Owner's answers | renewal e-mail only; no e-mail |
| D9 | Closed or cancelled mandate stops renewal; cancelled contract never renews | No renewal after the mandate is over | renew until manually stopped |
| D10 | Renewal history on the mandate page and the customer's contract page | Trace for both sides | current end date only |
| D11 | Without renewal, expiry is unchanged: contract expires at the end date, mandate unchanged | Today's behaviour, out of scope | cancel the mandate at expiry |
| D12 | Lease agreement gets the option through the contract model; no flow or template here | Scope agreed | lease flow in this PRD |
| D13 | `PRODUCT.md` and the glossary are the Owner's; §10 proposes the terms | No agent writes them | editing them here |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| — | None: every decision is settled in the interview | — | — |

## 10. Glossary

No glossary exists in the repository yet; the terms below are proposals for the Owner to add (no agent writes it).

| Term | Meaning | Avoid | Change |
|---|---|---|---|
| **Auto-renewal** · *Renouvellement automatique* | The per-contract option, off by default, under which a signed contract extends for a new term of the same duration at each end date without a new signature, until stopped | subscription, abonnement, payment | add |
| **Renewal** · *Renouvellement* (clause: *reconduction tacite*) | Each automatic extension of a contract at its end date under auto-renewal | re-signature, new contract | add |
| **End date** · *Échéance* / *Valable jusqu'au* | The date the contract's current term ends; a renewing contract extends at it, a non-renewing one expires | expiry date; deadline (signature deadline) | add |
| **Renewal history** · *Historique des renouvellements* | The list of a contract's past renewals, each with its renewal date and new end date | — | add |

## 11. Handoff to design

- **Story:** — (no issue filed) · PRD-007
- **Module(s):** `ndopify-partner-central` (contract send page checkbox and preview clause, mandate page terms section, stop confirmation); `ndopify-esignature` (signed contract page, stop confirmation); `ndopify-server` (option, templates, renewal job, e-mails, access rules); `ndopify-dto` (shared contract fields).
- **Prototype directory:** `prototype/` in this PRD's folder
- **Plans:** `plans/` in this PRD's folder
- **Screens & states:** see §6 (do not repeat)
- **Sample data:** see §7
- **Design constraints:** `DESIGN.md` (and `docs/references/design/`) governs components and tokens; UX-1/UX-2 states are in §6. French UI, tenant-formatted dates, server-rendered, works without JavaScript and on mobile. Standing prototypes `docs/prototype/partner-central/` and `docs/prototype/esignature/` are the baseline.
