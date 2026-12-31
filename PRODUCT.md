# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

- **Primary: agents, of two kinds.** Independent agents (*démarcheurs*) and real estate agents attached to an agency —
  the sign-up and profile record them as `INDEPENDANT` and `REAL_ESTATE_AGENT` (*Démarcheur* and *Agent immobilier*).
  They work in the field, mostly from a phone, in French; they receive mandates, give them visibility, run visits and
  close the deal. Ndopify exists to feed them mandates and get those mandates to a closed deal, so their app (Partner
  Central) sets the bar for every other surface.
- **Customers.** The mandate holders: a buyer searching for a property to buy or rent — a renter when renting —
  (*Trouver un bien*, a search mandate) and an owner offering a property for sale or rent (*Proposer un bien*, a
  listing mandate). They enter their need through a public wizard — or, for a buyer, by asking about a published
  listing on its public page — confirm their e-mail, sign the mandate contract that approves it, then answer
  proposals and sign offers. An owner whose agent onboards an existing mandate from the chat does none of this: no
  wizard, no e-mail confirmation, no mandate contract (see *Chat onboarding*).
- **Contract parties.** The customers named on a contract — with a guarantor on a lease agreement — who read and sign
  it, or an offer, from the e-signature portal.
- **Visitors.** The audience a mandate's visibility reaches. They browse a tenant's public site, a published listing
  or a proposal — and much of that reach happens in WhatsApp groups and channels, where agents build their audiences
  and share listing links.

Vocabulary: [GLOSSARY.md](GLOSSARY.md) defines every domain word used here, in English and in French; where this file
and the glossary disagree on a word, the glossary wins.

## Product Purpose

Ndopify matches each mandate — a search mandate or a listing mandate, for rent or for sale — with the right agent,
then gives that mandate the maximum visibility: a published listing, matches reaching into other agents' inventories
through co-brokerage, and active proposals to the buyer. The point of that visibility is concrete: turn the mandate
into visits, the visits into an offer both customers sign, and the offer into a closed deal — a rental or a sale at
the accepted offer's price — as quickly as possible.

Success means mandates do not stall. Each one reaches the right agent, is seen by the customers it can serve, produces
visits and an offer both customers sign, and closes at that offer's price once the transaction settles; an agent can
carry several mandates at once without losing track of the next step on any of them.

## Positioning

**Mandate-to-deal speed, on verified ground.** A competitor can copy a listing board or a CRM. It cannot truthfully
copy the chain: a mandate is dispatched exclusively to the best-scoring local agent, then distributed on three
channels at once (publication, matching across agents' inventories, active proposals), over an agent who passed KYC,
a property that passed an on-site checklist, and a mandate contract signed with a publicly verifiable signature — or,
for a listing mandate the agent onboards from the chat, the agent's recorded attestation of the client's agreement. Trust
is what makes the visibility worth acting on; speed is what the visibility is for — and both exist to close the deal,
not to collect a signature.

## Operating Context

- **The mandate is the unit of work.** One mandate follows one chain: the customer's public wizard and e-mail
  confirmation → exclusive scored dispatch to an agent → the customer signs the mandate contract, which approves the
  mandate → follow-up, listing publication and/or proposals → visits → an offer made by the buyer's agent, signed by
  the buyer, then accepted by the owner → both mandates under offer (*Sous offre*) → the closing, at the accepted
  offer's price once the transaction settles. Every surface is a step on that chain, not a destination of its own;
  the chain ends on the closing, never on the signature.
- **Two ways in.** A customer's mandate comes in through the public site and dispatch, as above. A listing mandate an
  agent already holds outside Ndopify comes in through the chat onboarding instead, and joins the chain at
  *approved*: no wizard, no dispatch, no mandate contract, the agent's attestation standing in for the customer's
  signature. It never skips the listing's checklist, verification or publication gates. Search mandates have only
  the first way.
- **Visibility has three levers, all required.** (1) Public exposure: a PUBLISHED listing with its public page and the
  tenant's public search. (2) Matching reach: matches drawn from the agent's own inventory first, then — through
  co-brokerage — from other agents' published listings. (3) Active matching: the platform notifies the agent, sends
  proposals to the buyer, and expires unanswered ones. Lean on one lever and the mandate underperforms.
- **WhatsApp is where the audience already is.** Agents build their audience in WhatsApp groups and
  channels and share the listing or match link there. WhatsApp is also the contact rail: agents and mandates carry a
  WhatsApp number (`Agent.whatsappNumber`, the mandate's contact), and a VIDEO visit is a WhatsApp video call. The
  public page must arrive as a credible, previewable link (title, image) on a phone, without an app install. There is
  no WhatsApp Business API integration or automated WhatsApp messaging: the share and the call are the agent's, the
  page is the platform's.
- **Telegram is the agent's bot; e-mail is the customer's channel.** An agent links their Telegram account from
  Partner Central (an e-mailed `t.me` deep link). A linked agent receives their notifications there — text first,
  with *Contacter sur WhatsApp* always the last button — and by e-mail otherwise, or when a Telegram send fails; the
  closing commission e-mail is always sent by e-mail, even to a linked agent. A linked, KYC-verified agent also
  onboards an existing listing mandate and captures a draft listing's photos and GPS
  position from the bot. Customers never use the bot: they get e-mails in their agent's voice, and reply over WhatsApp. The
  onboarding flow is channel-neutral, so another chat channel can follow; Telegram is the only one built.
- **Time-boxed dispatch.** A mandate is dispatched exclusively to one agent: the assignment expires if the agent
  doesn't accept it in time, and the platform dispatches the mandate again. Designs must show the deadline and the
  consequence of missing it.
- **Field-first agents.** Agent work happens on a phone, often on mobile data; pages are server-rendered and must
  work without JavaScript, which only enhances. Actions are short, resumable and explicit about their state.
- **Multi-tenant.** Each tenant is a separate brand and market with its own URLs (`partnerCentralUrl`,
  `publicPortalUrl`, `eSignaturePortalUrl`), reference data (cities, neighbourhoods) and formatting (locale, time
  zone, currency). A request is resolved to its tenant by the URL it arrives on. No tenant ever sees another tenant's
  data.
- **Cameroon now, Africa-wide later.** Current evidence is Cameroonian: the +237 phone example, E.164 storage, MTN
  Mobile Money as the only wired gateway. The product targets mobile-money payment integrations across Africa, so
  country, currency, language and payment-gateway assumptions stay tenant-level, never hard-coded.
- **French product surface.** UI, e-mails and contracts are in French; code, comments, logs and docs are in English.

## Capabilities and Constraints

- **Mandate intake:** public five-step *Rejoindre Ndopify* sign-up (records the agent type, independent vs
  agency-attached), the seven-step *Trouver un bien* (search mandate) and *Proposer un bien* (listing mandate)
  wizards, both worded for a rental or a sale. The wizards' rules carry most of a mandate's validation;
  ndopify-server checks only the request's required fields and a few terms (such as the rental deposit and advance).
  A mandate carries a listing type, rent or sale, and a sale carries its financing and ownership documents. A
  wizard's mandate waits in `PENDING_CONFIRMATION` until the customer opens the e-mail confirmation link, on the
  public site (`/confirm-mandate`, confirmed in one click, a link prefetch never counts). There is no mailbox
  deliverability check any more. *Contacter l'agent* on a public listing records the visitor's interest: on a
  search mandate they already have for that city and type, or on a new search mandate seeded from the listing.
- **Chat onboarding (Telegram):** a linked, KYC-verified agent onboards an existing listing mandate, for rent or for
  sale, in an eight-step conversation: the transaction, the property category and type, the city and
  neighbourhood, key facts (rooms, bathrooms, area, furnishing, amenities), the price and terms, the owner's contact, optional photos (20 at
  most), then a recap and the agent's attestation (*Je confirme avoir l'accord de mon client pour enregistrer ce
  mandat.*). Confirming creates, in one transaction, the customer (or reuses the one with that e-mail), an APPROVED
  listing mandate with no contract (`attestationText`, `attestationSource`), and a DRAFT listing prefilled from the
  answers. The agent then completes the checklist in Partner Central. A draft is saved at each step and resumes on
  the next message; it is purged 48 hours after it was abandoned (`ndopify.onboarding.draft.ttl-hours`), and
  `/cancel` discards it. No search mandate, no customer message and no notification come from it. Later, on site,
  `/position` sets or replaces the GPS position of any of the agent's DRAFT listings from a Telegram location pin,
  `/photos` adds photos to one, and `/mandates` lists the agent's open mandates.
- **Agent matching and dispatch:** search and listing mandates with a lifecycle (`PENDING_CONFIRMATION`, until the
  customer confirms their e-mail → `PENDING_ASSIGNMENT` → `ASSIGNED`, or `MANUAL_ASSIGNMENT` when no agent took it
  in time → `PENDING_APPROVAL` → `APPROVED` → `UNDER_OFFER` → `CLOSED`; `CANCELLED` on the way), where signing the
  mandate contract is what moves a mandate to approved (an onboarded listing mandate is created `APPROVED`);
  exclusive scored dispatch whose expired
  assignments lead to a new dispatch, and agent follow-up.
- **Closing:** only a mandate under offer (*Sous offre*) closes. An offer accepted by the owner puts both
  mandates — the buyer's search mandate and the owner's listing mandate — under offer; the deal can still fall
  through, returning both to approved. The buyer's agent records the closing once the transaction settles, at the
  accepted offer's price: both mandates become CLOSED together, the listing becomes SOLD or RENTED (its public page
  stays, marked *Vendu* / *Loué*, with no call to action) and its open visits are cancelled. There is no
  direct close and no outside-match close any more; the accepted offer is the deal's record (`dealOfferId`, the offer
  it closed on), and the mandate keeps `finalPrice`, `closedAt` and its `age` (whole days from approval to closing).
  The price is recorded, not collected: the platform holds no transaction or payment record of the deal.
- **Closing commission:** closing records each closed mandate's earned commission — the mandate contract's rate on
  the accepted offer's terms (its price, or on a rental its rent over the offer's lease term), less or plus the
  co-brokerage share when two agents shared the deal — and e-mails that mandate's agent the closure with their own
  figures; a mandate whose contract states no rate records none. The closed mandate page reads the recorded figures
  and *Ma performance* totals an agent's own recorded commissions.
- **Offers:** an offer is a buyer's signed proposal to buy or rent a published property, made by the buyer's agent —
  price, terms and announced documents (never identity documents) — signed by the buyer, transmitted to the owner as
  soon as the buyer signs (by the listing's agent when that fails) and signed (accepted) or refused by the owner; both
  customers receive a copy. Acceptance puts both mandates under offer (*Sous offre*): the listing stays visible and
  visitable, closed to new offers. A refusal or an expiry lets the agent offer again. Each signature carries its
  evidence (consent, terms, time, address), so an accepted deal has a trace.
- **Visibility — public:** on-site checklist per section with photos, asynchronous verification, LLM-generated
  description and hero image, publication to a public URL, public search of PUBLISHED listings — a listing whose
  mandate is under offer stays published with its *Sous offre* notice — the listing's public page and the tenant's
  public site. The public pages carry Open Graph/Twitter card metadata, so a link pasted into a WhatsApp group
  previews with its title and image.
- **Visibility — matching:** listings scored against approved search mandates, the agent's own inventory first, then
  other agents' published listings (co-brokerage: two agents working one deal, the buyer's agent bringing the buyer
  to the other's listing).
- **Visibility — active matching:** matches notified to the agent, shortlisted or dismissed by the agent, sent to the
  buyer as proposals, accepted or rejected by the buyer, and expired when unanswered. A visitor's interest from a
  public listing is an ACCEPTED match when the request carries that customer's own link token, a PROPOSED one
  otherwise. Reminders keep accepted matches moving: the customer who accepted without booking a visit, the agent
  48 hours after an accepted match still has no visit, and the agent once, 24 hours after a public-page interest
  still has no visit — never on each interest. `ListingStats` reports a listing's interested matches, visits and
  received offers — the activity signal, since listings carry no counters of their own.
- **Visits:** ON_SITE or VIDEO visits on an accepted proposal, requested by the buyer from the proposal's page or
  booked by the agent, with a 4-digit check-in code; checked in/out, marked no-show or cancelled, then answered with
  the buyer's interest and feedback. A VIDEO visit is a WhatsApp video call.
- **Agent performance:** *Ma performance* shows an agent their own figures per transaction type (*Location*,
  *Vente*), over the last 12 months or all time: assignments answered and accepted; mandates taken on, in progress,
  cancelled and closed; visits assigned and completed; the total value of their closed deals; and the total of their
  recorded commissions. Any agent of the tenant sees a compact *Performance* summary on another agent's profile,
  without their commissions. There is no ranking, composite score or customer data, and the figures don't feed
  dispatch scoring yet (a later PRD).
- **Contracts:** numbered per tenant, one type per need — a rental search or listing (`SEARCH`, `LISTING`), a sale
  search or listing (`SALE_SEARCH`, `SALE_LISTING`), and the lease agreement (`LEASE_AGREEMENT`, numbered `BAIL`). The
  mandate contract is signed by the customer only (the agent is a party, not a signer); the last required signature
  makes the contract SIGNED and, in the same transaction, the mandate APPROVED. An onboarded listing mandate has no
  mandate contract: never show it as signed. A signed contract with automatic renewal continues for another term at
  its end date, after a reminder to the customer and the agent, unless the renewal was stopped or its mandate has
  ended. Only the party itself can sign, from
  the e-signature portal; the signed PDF carries a QR code opening a public verification page. Closing a mandate does
  not create the lease agreement automatically: the listing agent creates one on a rental listing mandate under
  offer, from its accepted offer, the Owner and the Renter sign it, and a declared fall-through cancels an unsigned
  one.
- **Payments:** mobile-money gateway abstraction; only MTN is implemented today (an Orange number is recognised, but its
  account can't be checked). It backs the agent's mobile-money
  payment method and the KYC match, not the collection of the deal price: the mandate contract states a
  commission rate (1–20 %, of the sale price or of the signed lease's total rent), settled outside the platform. The
  visit fee is off for now: the API still stores one, but no page or contract shows it.
- **Verification, and its limit:** agent KYC (an identity document, a selfie and the mobile-money account, verified
  offline by jobs; an exhausted verification is a rejection, never a manual review), listing review, the owner's
  ownership verification from an identity document and a proof of ownership, and signature verification are real.
  **Customers are not identity-verified today** — their details come from the wizard, or from their agent on an
  onboarded mandate, and only their e-mail is confirmed (a wizard's mandate). Do not present customers as verified; if
  that changes, record it here first.
- **Surfaces today:** agent app (Partner Central), e-signature portal, public site, and the shared
  `ndopify-web-core` library. All web apps are stateless clients of `ndopify-server` over REST, and all
  user-visible dates and amounts go through the tenant's formatter. Behind them: the admins' read-only
  investigation CLI (`ndopify-cli`) and a local, never-deployed mock of the server for demos (`ndopify-sandbox`).
- **Not built yet (do not assume):** admin console, SDK, tracking server, messaging broker, and a payment/transaction
  record of a closed deal. Tokens and roles for them may exist in contracts, but no code does.
- **Prototypes:** `docs/prototype/<component>/` for each web app is the reviewed static prototype. Never serve it, never delete
  or clean it up; implementation follows it.
- **Tenant formatting is a rule, not a detail:** no hard-coded currency symbol, date pattern or time zone anywhere
  users can see it.

## Brand Commitments

- **Name:** Ndopify.
- **Voice:** French, direct, field-appropriate.
- **Tenant identity:** each tenant presents as its own brand on its own URLs; the platform name is not imposed on the
  tenant's customer-facing pages beyond what the tenant's site does.
- **Visual system:** recorded separately in `DESIGN.md` (Ndopify Design System); product truth lives here, visual
  rules live there.

## Evidence on Hand

- Root and per-module `README.md` files: product scope, module responsibilities, per-surface features.
- `AGENTS.md` files: architecture, tenancy, token trust, formatting and prototype rules; `DESIGN.md` and its
  do/don't guidance.
- The mandate, offer and contract domains: `OfferCloseService.close` → `MandateService.closeOnOffer`, `MandateStatus`,
  `ContractType`, `MandateEntity.age` — the lifecycle and closing model this document describes.
- The onboarding domain (`OnboardingCreationTransaction`, `MandateService.createOnboarded`) and the agent stats read
  model (`AgentStats`).
- PRD-001…007 on the `bir` branch (`.bir/prd/`): the offer process, the CLI, agent metrics, chat onboarding, the demo
  backend, listing visibility on the internet and contract auto-renewal.
- `docs/prototype/*/`: the approved static prototypes for Partner Central, the e-signature portal and the
  public site.
- Local seed data (`db/migration/local/`) with tenants, cities and neighbourhoods.
- **Absences future work must not fabricate:** no real customer testimonials, named agencies, benchmarks, press,
  pricing page, production metrics, time-to-visit or time-to-closing figures, or customer counts exist in the
  repository. Do not invent them.

## Product Principles

1. **Every mandate exists to close.** The measure of a mandate is visits and a deal closed at a final price — not a
   listing published, a contract signed or a status advanced. Optimize the chain, end to end.
2. **Match the right agent first.** Exclusive, scored, time-boxed dispatch gets a mandate into capable hands before
   visibility work starts; don't dilute it across agents.
3. **Maximum visibility means all three levers.** Public exposure, co-brokerage reach and active matching together;
   a page, a report or a notification alone is not distribution. Public exposure must travel as a shareable,
   previewable link into the agent's WhatsApp groups.
4. **Speed is the scoreboard — and it must be real.** Collapse the steps between mandate, first visit and closing;
   show the deadline and the true next action, and never imply progress that has not happened.
5. **Verification makes the visibility credible.** KYC on the agent, the on-site checklist, the reviewed listing and
   the verifiable signature are what let a customer act on a fast proposal and sign. Keep the trust chain intact when
   adding speed. An onboarded mandate rests on the agent's attestation rather than a signature: say so wherever it
   matters, and never let it skip the listing's gates.
