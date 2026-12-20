# Glossary

The shared language of Ndopify, for people and agents. Each term is given in English (code, docs, plans) and then in
French (UI, e-mails, contracts). This file says what a word *means*; [PRODUCT.md](PRODUCT.md) says why the product
exists and what it does. If they disagree on a word, this file wins.

## People

**Agent** · *Agent*:
A professional on the platform who receives mandates and works them through to a closed deal. There are two kinds:
an Independent agent or a Real estate agent.
_Avoid_: broker, realtor, partner, user. For bir's coding agents, say "AI agent", never just "agent".

**Independent agent** · *Démarcheur*:
An Agent who works on their own, without an agency.
_Avoid_: freelancer, independent (as a noun)

**Real estate agent** · *Agent immobilier*:
An Agent attached to a real estate agency.
_Avoid_: agency agent, professional agent

**Customer** · *Client*:
The person who holds a Mandate: someone searching for a property, or someone offering one.
_Avoid_: lead, prospect, user, client (in English)

**Buyer** · *Acheteur*:
The Customer behind a Search mandate, whether they want to buy or rent.
_Avoid_: acquirer, purchaser, seeker

**Renter** · *Locataire*:
A Buyer who wants to rent.
_Avoid_: tenant (that word means a Tenant, see *Platform*), lessee

**Owner** · *Propriétaire*:
The Customer behind a Listing mandate, whether they want to sell or let.
_Avoid_: seller, landlord, lessor, *bailleur*

**Party** · *Partie*:
Any person or organisation the platform keeps an identity for, such as an Agent or a Customer. A contract names some of
them as its Contract parties.
_Avoid_: entity, person, account

**Contract party** · *Contractant*:
A Party named on a Contract, in a role: Mandator, Agent or Guarantor. Only a Contract party signs, and only for
themselves.
_Avoid_: signatory (not every party signs)

**Mandator** · *Mandant*:
The Contract party who gives the mandate: the Customer.
_Avoid_: principal, client

**Guarantor** · *Garant*:
A Contract party who vouches for the Renter on a Lease agreement.
_Avoid_: surety, co-signer

**Admin** · *Administrateur*:
A platform operator with administrative rights. An Admin never signs a contract on anyone's behalf.
_Avoid_: superuser, operator, staff

**Visitor** · *Visiteur*:
Anyone who reaches a public page (the marketing site, a Listing, a Proposal) without being signed in.
_Avoid_: guest, anonymous user, prospect

## Mandate

**Mandate** · *Mandat*:
A Customer's need, entrusted to one Agent: a Search mandate or a Listing mandate, for rent or for sale. It is the unit
of work, and it exists to close.
_Avoid_: request, demand, lead, case, *demande*

**Search mandate** · *Mandat de recherche* (UI: *Trouver un bien*):
A Mandate to find a property for a Buyer.
_Avoid_: search request, wish, alert

**Listing mandate** · *Mandat de mise en vente / en location* (UI: *Proposer un bien*):
A Mandate to rent out or sell an Owner's property.
_Avoid_: property offer, listing request

**Listing type** · *Type d'annonce*:
Whether a Mandate or Listing is a Rental (*Location*) or a Sale (*Vente*).
_Avoid_: transaction type, deal type

**Dispatch** · *Répartition*:
Routing a new Mandate, exclusively and for a limited time, to the best-scoring Agent. If the Agent doesn't answer in
time, the Mandate is dispatched again.
_Avoid_: allocation, routing, distribution

**Assignment** · *Attribution*:
One Dispatch of a Mandate to one Agent, which the Agent accepts or declines before it expires.
_Avoid_: invitation, offer (an Offer is something else)

**Approval** · *Approbation*:
The Customer signing the Mandate contract, which approves the Mandate. Without it, no visibility work starts.
_Avoid_: validation, confirmation (that word means e-mail confirmation)

**Chat onboarding** · *Ajouter un bien* (bot command `/ajouter`):
An Agent bringing a Listing mandate they already hold outside Ndopify into the platform from a chat conversation. It
creates the Mandate already approved, on the Agent's Attestation, with a draft Listing.
_Avoid_: import, migration, upload

**Attestation** · *Attestation*:
An Agent's recorded statement that their Customer agreed to the Mandate, which stands in for the Mandate contract on
a Chat onboarding. It is not a Signature: the Customer signs nothing.
_Avoid_: signature, approval, consent

**Under offer** · *Sous offre*:
The state of a Buyer's mandate and an Owner's mandate once the Owner accepts an Offer. Both wait together for the deal
to close.
_Avoid_: under contract, reserved, pending sale

**Closing** · *Clôture*:
The end of a Mandate that is Under offer, recorded by the Buyer's Agent once the transaction settles, at the accepted
Offer's price.
_Avoid_: completion, finalisation, win

**Deal** · *Affaire*:
The transaction an accepted Offer leads to, between a Buyer and an Owner. It ends at Closing, or falls through.
_Avoid_: sale (a Deal can be a rental), transaction, order

**Fall through** · *Désistement*:
A Deal collapsing after acceptance. Both Mandates go back to approved.
_Avoid_: cancellation (that word means a Mandate cancelled)

**Ownership verification** · *Vérification du propriétaire*:
Checking that an Owner really holds the property they list, from their title documents.
_Avoid_: title check, due diligence

**Title document** · *Titre de propriété*:
A document that proves ownership, such as a *Titre foncier*, a *Certificat de propriété* or a *Plan de bornage*.
_Avoid_: deed, property paper

## Visibility

**Property** · *Bien*:
The physical real estate a Mandate is about: a room, an apartment, a house, a piece of land, and so on.
_Avoid_: asset, unit, real estate, *logement*

**Listing** · *Annonce*:
The public presentation of an Owner's Property, built from an on-site checklist, verified, then published.
_Avoid_: ad, post, offer, property (the Property is the thing, the Listing is its presentation)

**Section** · *Section*:
One part of a Listing's on-site checklist, such as a room or the exterior, with its photos.
_Avoid_: step, part, tab

**Publication** · *Publication*:
Putting a verified Listing on its public page and in the public search.
_Avoid_: going live, posting

**Co-brokerage** · *Co-courtage*:
Two Agents working one Deal: the Buyer's Agent brings the Buyer to another Agent's Listing.
_Avoid_: inter-agency sharing, partnership, collaboration

**Match** · *Correspondance*:
A pairing of a Search mandate with a Listing that fits it, scored by the platform for the Buyer's Agent.
_Avoid_: recommendation, suggestion, hit, result

**Shortlist** · *Retenir*:
A Match the Agent keeps, to propose later.
_Avoid_: favourite, bookmark, save

**Dismiss** · *Rejeter*:
A Match the Agent decides not to propose.
_Avoid_: reject (a Customer rejects, an Agent dismisses), delete, hide

**Proposal** · *Proposition*:
A Match sent to the Buyer, who accepts or rejects it before it expires.
_Avoid_: recommendation, suggestion

## Visit and Offer

**Visit** · *Visite*:
A scheduled showing of a Property to a Buyer, either On-site or Video.
_Avoid_: viewing, tour, appointment, *rendez-vous*

**On-site visit** · *Visite sur place*:
A Visit where the Buyer comes to the Property.
_Avoid_: physical visit, in-person visit

**Video visit** · *Visite vidéo*:
A Visit where the Agent, at the Property, shows it to the Buyer over a WhatsApp video call.
_Avoid_: virtual tour, remote visit, live

**Check-in code** · *Code de visite*:
The 4-digit code that proves the Agent and the Buyer met for a Visit.
_Avoid_: PIN, OTP, password

**No-show** · *Absence*:
A Visit where someone expected did not come.
_Avoid_: missed visit, absent

**Offer** · *Offre*:
A Buyer's signed proposal on a published Property (price and terms), made by the Buyer's Agent and forwarded to the
Owner, who accepts or refuses it.
_Avoid_: bid, proposal (a Proposal is a Match sent to a Buyer)

## Contract and trust

**Contract** · *Contrat*:
A numbered document that Contract parties sign from the E-signature portal. Its Signature can be publicly verified.
_Avoid_: agreement, deed, document

**Mandate contract** · *Contrat de mandat*:
The Contract by which a Customer entrusts a Mandate to an Agent. The Customer signs it; the Agent is named on it but
does not sign it.
_Avoid_: mandate agreement, engagement letter

**Lease agreement** · *Contrat de bail* (number prefix *BAIL*):
The Contract between an Owner and a Renter for a rental.
_Avoid_: rental contract, lease

**Signature** · *Signature*:
A Contract party's electronic signature, with its evidence (consent, terms, time, address).
_Avoid_: approval, acceptance, e-sign

**KYC** · *CTC (Connais ton client)*:
Verifying an Agent's identity from an identity document and their mobile-money account. Customers are not
identity-verified.
_Avoid_: onboarding, background check, certification

**Identification** · *Pièce d'identité*:
An identity document an Agent submits for KYC.
_Avoid_: ID card (it can be a passport), identity

**Payment method** · *Moyen de paiement*:
An Agent's mobile-money account, recorded with its gateway.
_Avoid_: wallet, account, MoMo (as a noun)

## Platform

**Tenant** · *Tenant*:
A brand and market running on Ndopify, with its own URLs, reference data and formats. It never sees another Tenant's
data.
_Avoid_: client, organisation, white label, site. Never use "Tenant" for a Renter.

**Partner Central** · *Partner Central*:
The app Agents work in.
_Avoid_: back office, dashboard, NPC (in UI text)

**E-signature portal** · *Portail de signature*:
Where Contract parties read and sign Contracts and Offers.
_Avoid_: signing page, DocuSign

**Public site** · *Site public*:
The Tenant's marketing site, with its public search and its Listing and Proposal pages.
_Avoid_: website, front office, landing page

**Location** · *Localité*:
A city or neighbourhood from a Tenant's reference data.
_Avoid_: area, zone, place, address
