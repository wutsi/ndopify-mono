# Listing visibility on the Internet

**PRD:** PRD-006 · **Status:** ready
**UI:** yes
**Created:** 2026-12-21
**Sources:** `PRODUCT.md` · `GLOSSARY.md` · interview of 2026-12-21 (no issue filed) · existing listing, wizard, publication and co-brokerage flows

## 1. Problem & why now

Every verified Listing is published on the public site, and the Owner has no say in it. In some markets, for
security reasons — a property that must never be exposed on the Internet — an Owner cannot accept that exposure: today
they either stay off Ndopify or ask their Agent to work outside the platform, losing verification, matching,
co-brokerage and offers. The Owner needs a way to keep their Listing off the Internet while it still enters the
Agents' inventory and can still lead to visits, offers and a Closing.

Nothing about the request is urgent beyond that gap: the publication and matching levers already exist, and the choice
rides on them.

## 2. Users & jobs

The personas are `PRODUCT.md`'s (*Users*) and `GLOSSARY.md`'s: the Owner (the Customer behind a Listing mandate,
whether they let or sell), the Agent (both kinds), the Buyer and the Visitor.

| Persona | Job to be done | Must be able to |
|---|---|---|
| Owner | Keep their property off the public Internet while still letting or selling it through Ndopify's Agents | Choose *Réservée aux agents Ndopify* in the *Proposer un bien* wizard (default *Visible sur Internet*), see the choice on the mandate contract, ask their Agent to change it at any time |
| Listing's Agent | Respect the Owner's choice and apply it | See the current visibility on the mandate and the Listing, switch it from the mandate page in Partner Central, confirm before making a Listing public, alert the Owner |
| Other Agent of the tenant | Work a Listing that is reserved to Agents | Read it, match it, co-broke it and propose it as today, without a public link |
| Buyer | Answer a Proposal on such a Listing | See it only through their Agent's private proposal or visit link |

## 3. Outcomes

**Goals** — an Owner can keep a Listing off the public Internet (default: visible); an agent-only Listing keeps the
full agent-side chain (verification, matching, co-brokerage, proposals, visits, offers, Closing); the public site,
public search and every share surface never show it; the choice is recorded, visible and reversible.

**Success metrics** — names to instrument, no targets: Listing mandates with Internet visibility off (count and share,
by Tenant and Listing type); switches made by Agents (visible → reserved, reserved → visible); answers on the wizard
step; cancelled make-public confirmations; requests answered 404 on hidden Listing URLs; agent-only Listings reaching
verification, agent availability, matches, proposals, visits, offers and Closings; Owner change e-mails sent.

**Non-goals** — a tenant-level default off; hiding a Listing from Agents; skipping verification, content generation or
the ownership gate; an Owner self-service portal; partial redaction of a public page; an admin console or CLI action;
changing how visible Listings look publicly; changing match scoring or co-brokerage rules.

**Anti-goals** — an agent-only Listing appearing on the public site, public search, Open Graph/Twitter preview or a
share link; a public URL still showing property details after opt-out; an agent-only Listing no longer matched or
co-brokered; a change made without the Owner's instruction; a 404 that reveals the property exists; a verification
bypass; any other Tenant reaching the Listing; a Listing made public by mistake.

## 4. Solution overview

*Internet visibility* is the Owner's choice per Listing mandate, on by default. The Owner answers a dedicated
*Visibilité de votre annonce* step in *Proposer un bien*. The Listing goes through the unchanged checklist, verification,
ownership gate and content generation; it is then published as today, except that with visibility off it has no public
page nor public-search presence: it is visible to the Tenant's Agents (the Listing's Agent and, through matching and
co-brokerage, the others) and to a Buyer only through their Agent's tokenized proposal or visit link; visits, offers
and Closing work unchanged. The Listing's Agent can switch the setting at any time from the mandate page in Partner
Central, on the Owner's instruction: hiding is immediate, making public requires an explicit confirmation, and every
Agent change e-mails the Owner. The Listing page only shows the setting as a one-line note. The mandate contract
records the Owner's initial choice.

Alternatives rejected: Agent-only entry (the Owner's choice must be theirs at intake); a tenant-wide default off (the
Owner chose per-Listing default visible in every Tenant); hiding from other Agents too (breaks co-brokerage and
matching; the request says available to Agents); locking the setting away from the Agent (the Owner has no account, and
chat-onboarded mandates have no Owner entry); skipping verification (the trust chain stays intact); a separate
"private listing" model outside publication (the existing publication gate already owns availability).

## 5. Scope & constraints

**In scope**

1. **Wizard step** *Visibilité de votre annonce*, after *Vos coordonnées* and before the review (step 8; step 7 for a
   building sale): *Visible sur Internet* preselected, *Réservée aux agents Ndopify* as the other option, with the
   helper copy; the review shows the answer with *Modifier*; the confirmation repeats it. The answer is recorded on the
   Listing mandate; mandates without an answer (chat onboarding) default to visible.
2. **Mandate contract**: a line *Diffusion de l'annonce : Visible sur Internet* or *Réservée aux agents Ndopify* on the
   rental and sale Listing mandate templates.
3. **Agent control**: the visibility is shown and editable on the mandate page only (in every state, also before a
   Listing exists); the Listing page shows it as a single line beneath its mandate metadata, with no control. On the
   mandate page the action is a light-blue button on the *Visibilité* section title line, like the other sections.
   Only the Listing's Agent may change it, other Agents read it read-only. Server-rendered forms. Hiding applies
   immediately; making a Listing visible requires a confirmation page; the Agent changes it only on the Owner's
   instruction.
4. **Public behaviour**: an agent-only Listing has no public page, no public search or index presence, no Open
   Graph/Twitter preview, no share link and no *Contacter l'agent* form. Its public URL answers 404 exactly like an
   unknown Listing, with no title, image, price, location or hint that it exists. Shown again, the same canonical URL
   works again. SOLD, RENTED and CANCELLED Listings keep the chosen visibility.
5. **Agent-side chain unchanged**: checklist, verification, ownership gate, generated content, matching (own inventory
   and co-brokerage), proposals, visits, offers, e-signature pages and Closing work as today; a hidden Listing stays
   readable by any signed-in Agent of the Tenant, read-only, as today; its Buyer reaches it only through the tokenized
   proposal, visit and offer links.
6. **Communication**: the Listing page keeps the *Publiée* badge and shows the visibility as one line of meta text
   beneath its mandate metadata, in the same font style and size as the mandate metadata, with a web icon when visible
   on the Internet and a lock icon when reserved to Agents (*Visible sur Internet* or *Réservée aux agents Ndopify*;
   when reserved, it drops *Voir l'annonce en ligne* and *Partager* and reads *Visible uniquement par les agents
   Ndopify*); a discreet *Réservée aux agents*
   marker appears on agent-facing Listing cards and matches, never on the Buyer's proposal page; the publication
   notice (Telegram/e-mail) carries no public link nor button. Every visibility change made by the Agent sends the
   Owner an e-mail in the Agent's voice stating the new setting.
7. **Public search and index**: every public surface that lists published Listings excludes agent-only ones.

**Out of scope** — tenant-level default; Owner self-service change link; hiding from other Agents; hiding from the
Buyer once proposed; partial redaction; per-section hiding; admin UI or CLI; changes to public pages of visible
Listings; re-verification on a visibility change.

**Constraints** — modules: `ndopify-server` (visibility on the Listing mandate/Listing, public read restriction,
Buyer token-link access, contract templates, Owner e-mail, publication notice, matching/co-brokerage unchanged),
`ndopify-dto` (contracts if shared), `ndopify-partner-central` (wizard, review, mandate page — the only place
visibility is changed, Listing page one-line note, confirmation, cards/matches marker), `ndopify-web` (public 404;
match and visit pages keep working);
`ndopify-esignature` unchanged. Tenant-scoped: no Tenant sees another's Listing. No new personal data; the Owner is not
identity-verified. French UI; tenant-formatted dates and amounts; server-rendered, mobile-first, works without
JavaScript; a 404 and public responses reveal nothing of a hidden Listing.

## 6. Experience

### Flows

- **Choose in the wizard:** after *Vos coordonnées* → *Visibilité de votre annonce*, *Visible sur Internet*
  preselected → keep it or pick *Réservée aux agents Ndopify* → *Suivant* → the review shows the choice with
  *Modifier* → submit → confirmation repeats it.
- **Publish an agent-only Listing:** checklist and verification unchanged → the Listing is published to the Agents'
  inventory without a public URL → the Agent's publication notice has no public link → the Listing page reads
  *Publiée* and its one-line visibility note beneath the mandate metadata reads *Visible uniquement par les agents
  Ndopify*.
- **Hide a Listing:** mandate page → *Visibilité* section, light-blue action button on the section title line →
  *Réservée aux agents Ndopify* → applied at once: the public page answers 404 and disappears from public search →
  the Owner is e-mailed → the Listing page's one-line note reads *Visible uniquement par les agents Ndopify* → matches,
  proposals, visits and offers continue.
- **Show a Listing again:** mandate page → *Visibilité* section action → confirmation page (*Cette annonce sera de
  nouveau visible sur Internet : sa page publique et son lien partagé seront accessibles à tous.* — *Afficher sur
  Internet* / *Annuler*) → confirm: the same public URL works again and the Listing page's one-line note reads
  *Visible sur Internet*; cancel leaves it hidden → the Owner is e-mailed.
- **Visitor opens an old shared link:** gets the 404 page, identical to an unknown Listing.
- **Buyer receives a Proposal on a hidden Listing:** the private token link shows the Listing and the answer/visit
  controls as today, without any public link.

### Screens

| Screen | Entry point | Purpose | Data shown | Actions | Roles | States |
|---|---|---|---|---|---|---|
| *Visibilité de votre annonce* | *Proposer un bien*, after *Vos coordonnées* | Capture the Owner's choice | Two options, helper copy, progress (x of 8) | Pick an option; *Suivant*; *Précédent* | Owner | visible preselected; reserved selected; returned from review; mobile |
| Review and confirmation | Wizard review step; after submit | Show and confirm the choice | Chosen label with *Modifier*; confirmation line | Modify; submit; leave | Owner | visible; reserved; submit error keeps answers |
| Mandate page — *Visibilité* | Listing mandate page | Show and change the setting (the only place it is changed) | Current value; public/reserved explanation; light-blue action button on the section title line, like the other sections | Switch to reserved; switch to visible (opens confirmation) | Listing's Agent (editable); other Agents (read-only marker) | visible; reserved; no Listing yet; unavailable; switch error |
| Listing page — visibility note | `/listings/{id}`, all states | Show the setting, read-only | *Publiée* badge; one line of meta text beneath the mandate metadata, in the same font style and size as the mandate metadata: web icon + *Visible sur Internet* with public link and share, or lock icon + *Visible uniquement par les agents Ndopify* without public link nor share | None (change is made on the mandate page) | Listing's Agent (owner view); other Agents (read-only) | draft; in verification; published visible; published hidden; under offer; closed hidden; unavailable |
| Make-public confirmation | *Visible sur Internet* action on the mandate page | Prevent accidental exposure | Warning copy, Listing identity | *Afficher sur Internet*; *Annuler* | Listing's Agent | confirm; cancel; failed |
| Agent cards and matches | *Espace agent*, mandate, *Suivi des correspondances* | Mark hidden Listings to Agents | Discreet *Réservée aux agents* marker | Open the Listing | Any signed-in Agent of the Tenant | reserved; visible (no marker); card unavailable |
| Public Listing page | The Listing's public URL | Show a public Listing, or nothing | Unchanged for visible Listings; 404 page for hidden ones | None (404) | Visitor, Buyer | visible; hidden (404) |
| Buyer proposal and visit pages | Token link from the Agent | Let the Buyer answer and book | Unchanged; never the *Réservée aux agents* marker | Accept/reject; request visit | Buyer | proposed; accepted; visit open; listing unavailable |
| Publication notice | Telegram or e-mail to the Agent | Announce agent availability | Listing identity; no public link or button for a hidden Listing | Open Partner Central | Listing's Agent | hidden; visible |
| Owner visibility e-mail | Sent on every Agent change | Tell the Owner the new setting | New setting in the Agent's voice; how to ask for a change | None | Owner | became reserved; became visible |

### Content & language

French, direct, field-appropriate. Labels: *Visibilité de votre annonce*, *Visible sur Internet*, *Réservée aux agents
Ndopify*, *Visibilité*, *Réservée aux agents*, *Visible uniquement par les agents Ndopify*, *Modifier*, *Confirmer*,
*Annuler*, *Afficher sur Internet*. Listing page one-line note (meta text, same style and size as the mandate
metadata): web icon + *Visible sur Internet* or lock icon + *Visible uniquement par les agents Ndopify*. Helper: *Par
défaut, votre annonce est publiée sur le site public et dans la
recherche. Sur certains marchés, pour des raisons de sécurité, vous pouvez choisir qu'elle ne soit visible que par les
agents Ndopify.* Confirmation: *Cette annonce sera de nouveau visible sur Internet : sa page publique et son lien
partagé seront accessibles à tous.* Contract line: *Diffusion de l'annonce : Visible sur Internet* / *Réservée aux
agents Ndopify*. Error: *La visibilité n'a pas pu être modifiée. Réessayez.*

## 7. Roles, data & permissions

- **Owner:** picks the choice in the wizard; may ask their Agent to change it; receives the change e-mail; sees the
  line on the contract. No account, not identity-verified.
- **Listing's Agent:** sees the visibility on the mandate and the Listing, and changes it on the mandate page only,
  on the Owner's instruction, in every Listing state; only they may change it. The Listing page shows it read-only as
  a one-line note.
- **Other Agents of the Tenant:** read an agent-only Listing (matching, co-brokerage, read-only Listing page) as today;
  cannot change its visibility; never see the Owner's contact beyond today's rules.
- **Buyer:** sees an agent-only Listing only through the Agent's tokenized proposal, visit and offer links, never from
  the public site or public search.
- **Visitor:** gets the same 404 as for an unknown Listing; no existence, location or price leak.
- **Other Tenants:** no access; tenant scoping is unchanged.
- **Data:** the visibility choice is held with the Listing mandate/Listing; no new personal field is collected. The
  Owner e-mail uses the address already on the Customer; no owner address or phone in logs, no visibility detail in
  public responses or the 404.
- **Sample data for the prototype:** synthetic Owner, Agent and Tenant locations; a rental Listing mandate visible; a
  sale Listing mandate reserved to Agents; the published agent-only Listing with photos, description, matches and a
  co-brokerage match; a DRAFT agent-only Listing; a closed (RENTED) agent-only Listing; a Buyer Proposal on the
  agent-only Listing; a visitor 404. No real names, real people or customer data.

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| An Agent turns a hidden Listing public by mistake | Property exposed against the Owner's will | Confirmation page before making it visible; Owner e-mailed on every change; Agent acts on the Owner's instruction only (§9 D3, D8, D9) |
| An old shared link, browser cache or search index still shows the Listing briefly | Exposure | Public URL answers 404 at once with no data; search de-indexing follows the engine; the public page is never served again |
| An agent-only Listing misses public exposure, weakening PRODUCT.md principle 3 | Fewer public leads; product-doc tension | Owner's explicit choice; matching and co-brokerage untouched; opt-out share instrumented (§9 D2) |
| The Buyer cannot see the Listing on proposal, visit or offer pages | Deal stalls | Buyer token links keep reading it; acceptance checks those pages |
| A hidden Listing drops out of matching or co-brokerage | Agent-only promise broken | Agent-side chain unchanged; acceptance checks matches, co-brokerage and proposals |
| The Owner has no account to change the choice later | Owner stuck with a wrong setting | Agent can change it on the Owner's instruction; Owner e-mailed on every change |
| A chat-onboarded mandate has no wizard answer | Wrong default | Default visible; the Agent sees and can change it on the mandate page |
| A cross-tenant leak on the read-only Listing page | Security | Tenant scoping unchanged; acceptance checks another Tenant's 404 |

## 9. Decisions & open questions

### Decisions

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| D1 | The actor is the Owner, not the Renter or seller | Only an Owner has a Listing mandate; glossary terms | "renter/seller" wording |
| D2 | Per-Listing choice, default visible, in every Tenant | Owner's wording: in by default, for all Tenants | tenant-level default off; opt-in |
| D3 | The Owner answers in a dedicated wizard step; the Listing's Agent can change it any time from the mandate page in Partner Central on the Owner's instruction | Owner has no account; chat-onboarded mandates have no Owner entry | Agent-only entry; Owner private link; locked setting |
| D4 | Hidden means no public page, search, preview or share; public URL 404; visible to the Tenant's Agents and to a Buyer only through token links | Owner's security reason without breaking the agent side | hidden only from search; hidden from other Agents |
| D5 | Verification, ownership gate, content generation, matching, co-brokerage, visits, offers and Closing unchanged | The trust chain stays intact | skipping verification; removing from matching |
| D6 | Reversible at any time; immediate; closed Listings keep the setting; same URL returns | Owner can change their mind; no re-verification needed | fixed at creation; re-verification |
| D7 | Making a Listing visible needs a confirmation page; hiding is immediate | Public exposure is hard to take back once shared | no confirmation |
| D8 | Every Agent change e-mails the Owner, in the Agent's voice | The Owner's security promise stays visible to them | no e-mail; only on making public |
| D9 | The mandate contract records the initial choice (rental and sale) | The Owner's instruction is written down | no contract line |
| D10 | The *Publiée* badge stays; no public link/share when reserved; discreet *Réservée aux agents* marker on agent-facing cards and matches, never on the Buyer's proposal page | Owner's modification; Agents see the state without a new badge vocabulary | replacing the badge with *Réservée aux agents* |
| D11 | PRODUCT.md and GLOSSARY.md are the Owner's to update; §10 proposes the terms | No agent writes either file | editing them here |
| D12 | Visibility is changed only on the mandate page; the Listing page shows it as a one-line meta note beneath its mandate metadata (web icon when visible on the Internet, lock icon when reserved to Agents; same font style and size as the mandate metadata) with no control; the mandate action is a light-blue button on the *Visibilité* section title line, like the other sections | Owner's prototype review: one place to change it, the Listing page stays a read-only sheet, and the visibility reads as meta information | a toggle on both pages; a *Visibilité* section on the Listing page |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| — | None: every decision is settled in the interview | — | — |

## 10. Glossary

`GLOSSARY.md` defines the domain language; the entries below are proposals for the Owner to make (no agent edits it).
*Owner* is unchanged and replaces the request's "renter/seller".

| Term | Meaning | Avoid | Change |
|---|---|---|---|
| **Internet visibility** · *Visibilité sur Internet* | The Owner's choice, recorded on a Listing mandate and its Listing, whether the Listing is exposed on the public site and public search (*Visible sur Internet*) or kept to Agents (*Réservée aux agents Ndopify*); on by default | publication (which covers Agents), publication status | add |
| **Agent-only Listing** · *Annonce réservée aux agents* | A published Listing whose Owner turned Internet visibility off: no public page nor public-search presence; visible to Agents of the Tenant, and to a Buyer only through their Agent's tokenized proposal, visit or offer link | private listing, hidden listing, unpublished listing | add |
| **Listing** · *Annonce* | The presentation of an Owner's Property, built from an on-site checklist, verified, then published — publicly unless the Owner turned Internet visibility off | ad, post, offer, property | change |
| **Publication** · *Publication* | Putting a verified Listing into the Tenant's live inventory: visible to Agents and — unless the Owner turned Internet visibility off — on its public page and in the public search | going live, posting | change |

## 11. Handoff to design

- **Story:** no issue filed · PRD-006
- **Module(s):** `ndopify-partner-central` (wizard step, review, confirmation, mandate page — the only place
  visibility is changed, Listing page one-line note, make-public confirmation, cards/matches marker);
  `ndopify-server` (visibility on the Listing mandate/Listing, public
  read restriction, Buyer token-link access, contract templates, e-mails and publication notice);
  `ndopify-dto` (contracts if shared); `ndopify-web` (public 404; match and visit pages keep working);
  `ndopify-esignature` unchanged.
- **Prototype directory:** `prototype/` in this PRD's folder
- **Plans:** `plans/` in this PRD's folder
- **Screens & states:** see §6 (do not repeat)
- **Sample data:** see §7
- **Design constraints:** `DESIGN.md` (and `docs/references/design/`) governs components and tokens; UX-1/UX-2
  states are in §6. French UI, tenant-formatted amounts and dates, server-rendered, works without JavaScript and on
  mobile.
