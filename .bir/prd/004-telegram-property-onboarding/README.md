# Property onboarding via messaging (Telegram first)

**PRD:** PRD-004 · **Status:** ready
**UI:** yes
**Created:** 2026-12-18
**Sources:** `PRODUCT.md` · interviews of 2026-12-18 and 2026-12-29 (no issue filed) · existing Telegram bot and mandate/listing lifecycle

## 1. Problem & why now

Agents already hold property mandates and listings for clients they work with outside Ndopify: the owner
agreement is in place, the details and photos are on the agent's phone. Today a mandate only enters through a
customer's public wizard, then exclusive scored dispatch; a listing exists only from a signed listing mandate
completed in Partner Central. An agent cannot bring an existing mandate in without asking the client to start the
wizard and wait for dispatch, so that inventory stays off the platform — not public, not co-brokered, not matched.

Telegram already links the agent's account and delivers notifications. A guided conversation lets a linked,
verified agent register an existing property mandate from the phone at the office; the property's position is
captured later, on site, as an optional channel capability. The flow is channel-neutral so Messenger or WhatsApp
can follow later.

## 2. Users & jobs

The persona is `PRODUCT.md`'s agent, both kinds (démarcheur and real estate agent attached to an agency); no new
persona. The client (owner) does not participate.

| Persona | Job to be done | Must be able to |
|---|---|---|
| KYC-verified agent with a linked messaging account | Bring an existing property mandate into Ndopify from the phone without the client re-entering the public wizard | Start from the bot menu, answer the conversation, send optional photos, correct answers, attest the client agreement, open the mandate in Partner Central, and later, on site, capture the property's position from the bot and add photos to a draft listing |

## 3. Outcomes

**Goals** — an agent onboards an existing property mandate (rent or sale) from a chat conversation and gets an
active mandate attached to them, a registered customer and a draft listing; later, at the property, they capture
its geographic position in the same chat where the channel supports a pin and add more photos to a draft listing
from the same chat; the client signs nothing new; the flow works on other channels later; the agent cancels any
pending bot action from the menu, with an explicit reply when nothing is in progress.

**Success metrics** — names to instrument, no targets: conversations started, completed, abandoned, expired;
mandates created through messaging; customers registered or reused; draft listings created; listings reaching
verification and publication; time from start to mandate creation; confirmation failures; conversations with
photos; later photo uploads; later position captures; position replacements; `/cancel` menu invocations; idle
`/cancel` replies.

**Non-goals** — SEARCH mandates; customer chat or notification; contract or e-signature; a new web onboarding
screen; editing from the chat other than adding photos to a draft listing; batch onboarding; Messenger or
WhatsApp code; duplicate detection; position capture or photo upload for listings that have left draft;
scheduled reminders; changes to verification, photo rules, publication or dispatch; staff views.

**Anti-goals** — an onboarded listing skipping verification or publication gates; a client asked to re-sign or
re-enter the wizard; partial records left by a failed confirmation; a draft or listing reaching another agent or
tenant; onboarding by an unlinked or unverified chat; a pin or a photo attached to an unselected or wrong
listing; a flow needing redesign for the next channel.

## 4. Solution overview

A guided conversation in the Ndopify bot where a linked, KYC-verified agent registers an existing property
mandate at the office: transaction, property, city and neighbourhood from tenant reference data, key facts, price
and terms, owner contact, optional photos, then recap and confirmation. On confirmation the platform creates an
active mandate assigned to that agent on their simple attestation that the client agreement is in place,
registers the customer (or reuses the one matching the e-mail) and prefills a draft listing. No Ndopify contract
is generated or signed. The bot links to the mandate page in Partner Central — the unit of work, reaching the
customer, listing and search — where the agent completes the checklist and submits for verification and
publication under unchanged gates; the confirmation also reminds that the property's position can be captured
later from the bot.

Later, once at or near the property, the agent opens the bot menu *Capturer la position d'un bien* (`/position`),
chooses one of their listings still in draft — every draft listing of the agent is listed, including those
created outside the onboarding conversation and those that already have a position — each choice identifies the
listing by type, neighbourhood, mandate number, owner name, compact price and position status, and the agent
sends a location pin where the channel supports it.
The pin sets that listing's geographic position (latitude and longitude) — its GPS position — and choosing the
listing again replaces it. A channel without pin support omits the action, or explains and points to Partner
Central; if never captured, the agent completes the GPS position in Partner Central as today.

Later, when the agent has more photos of the property, they open the bot menu *Ajouter des photos* (`/photos`)
and choose one of their listings still in draft — every draft listing of the agent is listed, including those
created outside the onboarding conversation and those that already have photos — each choice identifies the
listing by type, neighbourhood, mandate number, owner name, compact price and photo count. The photos sent attach
to that listing under the existing listing photo rules (images only, 5 MB each, 20 per listing counting the
photos already there), follow the same verification and publication gates, and appear in Partner Central;
`/cancel` or 48 hours clears a pending choice. Only adding photos is offered from the chat: removing, reordering
and every other edit stay in Partner Central.

The bot menu lists *Annuler l'ajout d'un bien* (`/cancel`) right after *Ajouter un bien* (`/add`) on every channel;
`/done` stays typed only. The menu's `/cancel` clears any pending position capture, photo upload selection or
onboarding draft in that order, as typed `/cancel` does; with nothing in progress a linked KYC-verified agent gets
*Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.* with an *Ajouter un bien* button (group
refusal, unlinked guidance and silent unverified agent unchanged).

Prices shown in the conversation use the tenant's compact format (K/M/G, tenant currency; e.g. 150K FCFA / mois,
45M FCFA), and price entry accepts the currency optionally, always storing the tenant's currency. The draft
conversation saves each step for 48 hours (one system-wide setting, the same for every tenant) and resumes on the next
message; `/annuler` discards it. The core flow uses only text, buttons or quick replies, links and optional
images; position capture is an optional channel enhancement. Telegram is the only channel built now.

Alternatives rejected: capturing the position inside the office conversation (owner: later, on site); adding
photos only in Partner Central (owner: the agent already has them on the phone); photos on listings that have
left draft; enforcing a new contract signature (owner: friction); the public wizard (defeats the purpose);
dispatch (the agent already holds the client); a link to the listing (the mandate is the unit of work); the full
checklist in chat (chat is intake); a Telegram-specific flow (channel neutrality required).

## 5. Scope & constraints

**In scope**

1. **Entry** from the bot menu / `/ajouter` (*Ajouter un bien*) in a private 1-1 chat: linked, KYC-verified agents
   only; unlinked chats get the link instructions, unverified agents a KYC link in Partner Central, groups are
   refused.
2. **One LISTING mandate, Location or Vente**, through: (1) transaction, (2) property category/type, (3) city and
   neighbourhood from tenant reference data — city defaults to the agent's registered city, covered
   neighbourhoods are offered first with an explicit *Autre quartier* path to any other neighbourhood of the
   city, never free-form, (4) key facts (rooms, bathrooms, area — skippable), (5) price and terms (Location:
   monthly rent, deposit and advance **in months of rent**, lease term, availability — asked as a choice between
   *Maintenant*, *1 mois*, *3 mois* and *Autre date*, resolving to an exact date within today and 12 months
   ahead — and for Vente: sale price) — the currency is optional on every price entry and the amount is always
   stored in the tenant's currency, (6)
   owner first name, last name, e-mail, WhatsApp, (7) optional photos, (8) recap and confirmation. **No position
   pin in this conversation.**
3. **Attestation** of the client agreement, recorded with the mandate; no contract, e-signature or document.
4. **All-or-nothing creation at confirmation:** active mandate assigned to the initiating agent (no dispatch),
   customer (reused if the e-mail matches, else registered) and prefilled draft listing; nothing before
   confirmation; a retryable failure keeps the draft and offers retry.
5. **Optional photos**, attached to the draft listing as sent under existing listing photo rules (images only,
   5 MB each, 20 per listing), skippable; invalid file explained in French, retry or skip; more later through
   *Ajouter des photos* (`/photos`) while draft, or in Partner Central.
6. **Recap and correction:** answers as entered, owner details included; any answer changeable before confirming.
7. **Draft conversation** saved per step and resumable; one active draft per agent (starting again offers resume
   or discard); `/cancel` discards; the 48h expiry (system-wide, every tenant) explained, creating nothing.
8. **Handoff:** link to the mandate page in Partner Central, reminder of the later position capture, and offer to
   add another property; the listing stays draft until submitted for verification.
9. **Position capture later (optional channel enhancement):** from the bot menu *Capturer la position d'un bien*
   / `/position`, a linked KYC-verified agent picks one of their listings still in draft — **all** of the
   agent's draft listings are listed, whatever created them, including those that already have a position
   (replaceable; the position status stays in the sole-listing body, pin request and confirmation) — each
   listing's choice button carries the short label
   `n° <mandat> · <prix compact> · <prénom> · <quartier>`: mandate number first, then the compact price in the
   tenant formatter's K/M/G form without currency or `/ mois`, the owner's first name and the neighbourhood
   last; a missing owner first name, price or neighbourhood is omitted with its separator, the mandate number
   always shown; the property type, the word *mandat*, the owner's last name and the position status are absent
   from the button, which is plain text (the server sends plain text; Telegram controls the button font weight
   and the Bot API has no weight option); a sole listing is offered directly with the same choice button, its
   message body keeping the full identity (type, neighbourhood, *mandat n° N*, owner full name, compact price
   with currency and `/ mois` for a rent) and position status; the list is empty only when the agent has no
   draft listing at all — then sends a location pin where the channel supports it; the pin sets the listing's
   GPS position and the bot confirms naming the chosen listing in full with its position status; a choice tap
   echoes the short label, while the pin request, replacement notice and confirmation keep the chosen listing's
   full identity and position status;
   picking an already-positioned listing replaces its position; a listing that has left draft is not offered; a
   pin sent without a chosen listing attaches to nothing and the bot explains how to capture; a pin outside the
   neighbourhood is kept as sent and verification flags it; `/cancel` or the 48h TTL clears an unfinished
   selection; a channel without pin support omits the action and, if the command is sent, explains and points to
   Partner Central; if never captured, the agent completes the GPS position in Partner Central.
10. **Channel-neutral flow:** text, buttons or quick replies, links and optional images; city and neighbourhood
    from tenant reference data via buttons or numbered search with name search; core onboarding needs no pin,
    map or channel-specific menu; position capture is an optional enhancement where the channel offers a pin.
11. **After creation** adding photos to a draft listing is available from the chat (*Ajouter des photos* /
    `/photos`) and Partner Central; other editing and deleting happen in Partner Central; no duplicate-property
    detection (one owner may have several properties).
12. **Photo upload later:** from the bot menu *Ajouter des photos* / `/photos`, a linked KYC-verified agent picks
    one of their listings still in draft — **all** the agent's draft listings are listed, whatever created them,
    including those that already have photos — each listing's choice button carries the same short label
    `n° <mandat> · <prix compact> · <prénom> · <quartier>`: mandate number first, then the compact price in the
    tenant formatter's K/M/G form without currency or `/ mois`, the owner's first name and the neighbourhood
    last; a missing owner first name, price or neighbourhood is omitted with its separator, the mandate number
    always shown; the property type, the word *mandat*, the owner's last name and the photo count are absent from
    the button, which is plain text (the server sends plain text; Telegram controls the button font weight and
    the Bot API has no weight option); a sole listing is offered directly with the same choice button, its
    message body keeping the full identity (type, neighbourhood, *mandat n° N*, owner full name, compact price
    with currency and `/ mois` for a rent) and photo count; the list is empty only when the agent has no draft
    listing at all — then sends images that attach to the chosen listing under existing listing photo rules
    (images only, 5 MB each, 20 per listing counting its existing photos) and follow the same verification and
    publication gates; each photo is counted and acknowledged, an invalid file is explained in French and can be
    retried, reaching 20 photos is explained and points to Partner Central for more; a photo sent without a
    chosen listing attaches to nothing and the bot explains how to add; a choice tap echoes the short label,
    while the photo request, acknowledgements, cap notice, left-draft refusal and confirmations keep the chosen
    listing's full identity and photo count; a listing that has left draft is not offered; `/cancel` or the
    48h TTL clears an unfinished selection; only adding is offered, no removal, reorder or cover choice.
13. **Cancel from the bot menu:** `/cancel` (*Annuler l'ajout d'un bien*) sits in the bot menu right after
    *Ajouter un bien* (`/add`) on every channel — the menu order is `/add`, `/cancel`, `/photos`, `/position` (where
    the channel supports pins), `/mandates` — while `/done` stays typed only. The menu's `/cancel` clears any
    pending `/position` selection, then any pending `/photos` selection, then any `/add` draft, using each flow's
    existing cancellation reply. With nothing in progress a linked KYC-verified agent gets *Aucune action en cours
    à annuler. Envoyez /add pour ajouter un bien.* with an *Ajouter un bien* button; a group is refused, an
    unlinked chat gets the link guidance and an unverified agent gets no message, as today.

**Out of scope** — SEARCH mandates; customer messages; WhatsApp/Messenger; contract generation or signature;
onboarding documents; batch; duplicate detection; position capture or photo upload for listings that have left
draft; removing, reordering or choosing a cover photo from the chat; scheduled reminders; a `/done` menu entry;
changes to verification, photo rules, publication, public wizards or dispatch; staff views; CLI.

**Constraints** — modules: `ndopify-server` (conversation flow, channel adapter, mandate/customer/listing
creation, position capture, photo upload), `ndopify-dto` if needed, existing `ndopify-partner-central` mandate
page, listing photos and GPS checklist as handoff/fallback. Tenant from the linked chat; one agent per chat;
French UI; tenant-formatted amounts and dates; minimal fields, no identity documents, private chat only; Telegram
is a third-party recipient of the conversation, of a location pin and of the photos sent; exact coordinates
follow existing exact-location rules — listing agent and admin only, never public; position capture and photo
upload bind to the chosen listing, cover every draft listing of the agent whatever its origin, and apply only
while draft; photo upload follows existing listing photo rules; conversation prices go through the tenant
formatter in compact K/M/G form.

## 6. Experience

### Flows

- **Start onboarding:** *Ajouter un bien* or `/ajouter` → introduction and step 1; unlinked chat gets link
  instructions, unverified agent a KYC link, group a request to continue in private.
- **Answer:** one question at a time in French; invalid answer explained and asked again; city preselected to the
  agent's registered city and covered neighbourhoods offered first with *Autre quartier* for the rest of the
  city; anything changeable to another tenant place; key facts skippable.
- **Price entry (monthly rent, sale price, changed rent):** the agent may send the amount alone — digits with
  or without thousands separators/spaces, or compact K/M/G as displayed (*150 000*, *150000*, *150K*, *45M*) —
  or include the currency text; the currency is optional and the bot always stores the amount in the tenant's
  currency, no currency question; the tenant's currency text (symbol or code, e.g. *FCFA* or *XAF*) and a
  trailing */ mois* or *par mois* on a rent are accepted; another currency (e.g. *150 000 EUR*) or an unreadable
  amount is refused in French and asked again; the same floors as Partner Central's forms apply (5K FCFA / mois
  minimum rent, 1M FCFA minimum sale price). Deposit and advance are asked in months of rent, not amounts — no
  currency.
- **Availability:** the bot asks *Quand le bien est-il disponible ?* with the choices *Maintenant*, *1 mois*,
  *3 mois* and *Autre date*; the first three resolve in the tenant's time zone to today's date, today + 1
  calendar month and today + 3 calendar months (month-end clamps to the month's last day), all within the
  existing 12-month limit; *Autre date* asks *Quelle date ? Ex. : 15/01/2027* in the tenant's date format
  (JJ/MM/AAAA for the sample tenant) and validates the date is a real date between today and 12 months ahead;
  invalid format, past date or date beyond 12 months get a French error and re-ask; after any choice the bot
  states the resolved date in the tenant's format (*Disponible à partir du 18 déc. 2026.*) and the recap repeats
  it.
- **Photos:** images attach to the draft listing; invalid file (not an image, over 5 MB, over 20 photos)
  explained, retry or skip.
- **Review & confirm:** recap lists all answers, owner details included, and the attestation; change any answer
  or confirm → mandate, customer and draft listing created together; failure leaves nothing partial and keeps
  the draft.
- **Handoff:** confirmation, link to the mandate page, reminder that the position can be captured later on site
  from *Capturer la position d'un bien* or `/position` (or in Partner Central), then *Ajouter un autre bien*.
- **Interrupt & resume:** within 48h the next message resumes the interrupted step; a new start with a draft
  offers resume or discard; `/cancel` discards; expiry discards with an explanation.
- **Cancel from the menu:** *Annuler l'ajout d'un bien* or `/cancel` clears a pending `/position` selection, then
  a pending `/photos` selection, then an `/add` draft — each with its existing cancellation reply; with nothing in
  progress a linked KYC-verified agent gets *Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.*
  with an *Ajouter un bien* button; a group is refused, an unlinked chat gets the link guidance and an unverified
  agent gets no message, as today.
- **Start position capture:** *Capturer la position d'un bien* or `/position` lists **all** the agent's draft
  listings, whatever created them, including those that already have a position (*position enregistrée*), each
  identified by type, neighbourhood, mandate number, owner name and compact price (a sole draft listing is
  offered directly with the same details; no draft listing at all says so and points to Partner Central) →
  choose the right mandate → bot asks for the location pin naming the chosen listing the same way, or says there
  is no draft listing.
- **Capture or replace:** a location pin captures the property's geographic location (latitude and longitude) as
  the chosen listing's GPS position; the bot confirms naming the chosen listing by type, neighbourhood, mandate
  number, owner and compact price; choosing and capturing an already-positioned listing replaces its position.
- **Unselected pin or problem:** a pin with no chosen listing attaches to nothing and the bot explains; a pin
  outside the neighbourhood is saved as sent and verification flags it; a save failure is explained and
  retryable; a channel without pin support omits the action or explains and points to Partner Central;
  `/cancel` or 48h clears a selection without change.
- **Never captured:** the listing stays draft; the agent completes the GPS position in Partner Central before
  verification.
- **Start photo upload:** *Ajouter des photos* or `/photos` lists **all** the agent's draft listings, whatever
  created them, including those that already have photos, each identified by type, neighbourhood, mandate number,
  owner name, compact price and photo count (a sole draft listing is offered directly with the same details; no
  draft listing at all says so and points to Partner Central) → choose the right mandate → bot asks for the photos
  naming the chosen listing the same way.
- **Add photos:** images sent attach to the chosen listing under listing photo rules (images only, 5 MB each, 20
  per listing counting existing photos), follow the same verification and publication gates, and are counted and
  acknowledged; invalid file (not an image, over 5 MB) explained, retry; reaching 20 explained and points to
  Partner Central; a photo sent during an onboarding photo step still belongs to the onboarding draft.
- **Unselected photo or problem:** a photo with no chosen listing and no onboarding photo step attaches to nothing
  and the bot explains how to add; a save failure is explained and retryable; a listing that has left draft before
  the photo is refused with an explanation and no change; `/cancel` or 48h clears a selection without change.

### Screens

| Screen | Entry point | Purpose | Data shown | Actions | Roles | States |
|---|---|---|---|---|---|---|
| Bot entry | Menu, `/ajouter`, any message with no draft | Open onboarding | Introduction, first question | Start; menu entry | Linked verified agent | started; unlinked; unverified; group refused; draft exists (resume/discard); expired |
| Conversation question | Bot message | Collect one answer | Question, examples, progress | Reply; choice; skip where allowed | Same | default; invalid; skipped; change earlier answer; unavailable |
| Price entry | Monthly rent, sale price, changed rent | Capture the amount in the tenant's currency | Question, compact example, progress; currency optional | Type amount with or without separators/spaces or K/M/G, with or without tenant currency text; retry | Same | accepted without currency; accepted with tenant currency; compact accepted; invalid amount; foreign currency refused; below minimum; unavailable |
| Availability choice | *Disponible à partir du* question | Capture when the property is available | Question *Quand le bien est-il disponible ?*; choices *Maintenant*, *1 mois*, *3 mois*, *Autre date* | Tap a choice; type a date for *Autre date*; retry | Same | now; 1 month; 3 months; other date prompt; resolved date shown; invalid format; past date; beyond 12 months; unavailable |
| Location choice | City and neighbourhood questions | Pick from tenant reference data, agent's sector first | City or neighbourhood names; registered city preselected, covered neighbourhoods first, *Autre quartier* for the rest of the city | Tap; search; narrowed list; back; another neighbourhood or city | Same | default city; covered first; other neighbourhood/city; short/long list; no match; invalid |
| Photos | Optional photo step | Attach photos to draft listing | Count, limit, photos acknowledged | Send images; skip; continue | Same | skipped; attached; invalid file; limit reached |
| Recap & attestation | After last answer | Verify and confirm | All answers, owner details, attestation | Modify; confirm; cancel | Same | complete; optional skipped; failed (retry kept) |
| Confirmation & handoff | Successful confirmation | Confirm, remind later capture, continue | Summary, mandate link, later-capture reminder, next offer | Open mandate link; add another | Same | created; failure retry |
| Cancel or expiry | `/cancel` (menu *Annuler l'ajout d'un bien* or typed), message after 48h | Discard a pending action or draft | What was discarded, how to restart; the idle reply when nothing is in progress | Start again; *Ajouter un bien* | Same | cancelled; expired; nothing in progress (idle reply) |
| Position capture entry | Menu *Capturer la position d'un bien*, `/position` | Choose the draft listing to locate | All the agent's draft listings (whatever their origin, positioned ones included): type, neighbourhood, mandate number, owner name, compact price, position recorded or not | Pick a listing; cancel | Linked verified agent | one offered directly; list (including similar properties in the same neighbourhood and positioned listings); no draft listing at all; selection pending; unsupported channel |
| Position capture pin | After choosing a listing, or an unsolicited pin | Capture the property's geo-location as GPS position | Chosen listing by type, neighbourhood, mandate number, owner name and compact price; position status; pin request | Send a location pin; cancel | Same | saved; replaced; unsolicited pin explained; save failed; cancelled; expired |
| Photo upload entry | Menu *Ajouter des photos*, `/photos` | Choose the draft listing to add photos to | All the agent's draft listings (whatever their origin, with or without photos): type, neighbourhood, mandate number, owner name, compact price, photo count | Pick a listing; cancel | Linked verified agent | one offered directly; list (including similar properties in the same neighbourhood and listings with photos or at the limit); no draft listing at all; selection pending |
| Photo upload | After choosing a listing, or an unsolicited photo | Attach photos to the chosen draft listing | Chosen listing by type, neighbourhood, mandate number, owner name, compact price and photo count; photo request | Send images; cancel | Same | added; count acknowledged; invalid file; limit reached; unsolicited photo explained; save failed; cancelled; expired |

### Content & language

French, direct, field-appropriate. Labels: *Ajouter un bien*, *Ajouter des photos*, *Location*, *Vente*, *Ville*,
*Quartier*, *Autre quartier*, *Loyer*, *Prix de vente*, *Dépôt de garantie*, *Avance*, *Durée du bail*,
*Disponible à partir du*, *Propriétaire*, *Prénom*, *Nom*, *E-mail*, *Numéro WhatsApp*, *Photos (optionnel)*,
*Passer*, *Récapitulatif*, *Modifier*, *Confirmer*, *Annuler*, *Annuler l'ajout d'un bien*, *Ajouter un autre bien*,
*Voir le mandat*, *Capturer la position d'un bien*, *Choisissez le bien*, *Envoyer la position du bien*. Attestation: *Je confirme avoir
l'accord de mon client pour enregistrer ce mandat.* Copy: *Aucune ville ne correspond. Essayez un autre nom.*;
*Ce champ est obligatoire.*; a French line for an invalid photo; *Ce brouillon a expiré. Envoyez Ajouter un bien
pour recommencer.*; *Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.* with an *Ajouter un bien*
button when `/cancel` finds nothing in progress. Handoff reminder: *Quand vous serez sur place, envoyez /position pour relever la position GPS
du bien, ou complétez-la dans Partner Central.* **Amounts shown in the conversation use the tenant's compact
format through the tenant formatter — K for thousands, M for millions, G for billions, the tenant's decimal
separator and currency: *150K FCFA*, *152,5K FCFA*, *1,25M FCFA*, *45M FCFA*; a rental adds */ mois*.** **Price entry accepts the currency optionally, always in the tenant's
currency: *Quel est le loyer mensuel ? Ex. : 150K FCFA*; *Quel est le prix de vente ? Ex. : 45M FCFA*; *Nouveau
loyer mensuel ? Actuel : 150K FCFA*; the agent may answer *150 000*, *150 000 FCFA* or *150K*, and sale
*45 000 000*, *45 000 000 FCFA* or *45M*; errors *Indiquez un loyer en chiffres, par exemple 150K FCFA.*,
*Indiquez un prix de vente en chiffres, par exemple 45M FCFA.*, *Indiquez le montant en FCFA, ou sans devise.*,
*Indiquez un loyer d'au moins 5K FCFA par mois.*, *Indiquez un prix d'au moins 1M FCFA.*; the rental deposit and
advance questions ask *Combien de mois ? (0 pour aucun / aucune)*. **Availability: *Disponible à partir du* asks
*Quand le bien est-il disponible ?* with *Maintenant*, *1 mois*, *3 mois*, *Autre date*; *Autre date* asks
*Quelle date ? Ex. : 15/01/2027*; the bot confirms *Disponible à partir du 18 déc. 2026.* (tenant-formatted date);
errors *Indiquez une date au format JJ/MM/AAAA, par exemple 15/01/2027.* and *Choisissez une date entre
aujourd'hui et dans 12 mois.*; the recap shows *Disponible à partir du : 15 janv. 2027* (the resolved date, even
when a relative choice was tapped).** Listing
choices, pin requests and confirmations always name the listing: *type, quartier · mandat n° N · propriétaire ·
prix — position enregistrée / non enregistrée* — for example *Appartement, Bastos · mandat n° 203 · Étienne
Nkoulou · 150K FCFA / mois — position non enregistrée* and *Appartement, Bastos · mandat n° 208 · Chantal
Mbarga · 175K FCFA / mois — position non enregistrée*; request *Appartement, Bastos · mandat n° 203 · Étienne
Nkoulou · 150K FCFA / mois (position non enregistrée). Envoyez la position du bien : pièce jointe › Position.*;
confirmation *Position du bien enregistrée pour Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K
FCFA / mois.*; replacement *Position du bien remplacée pour Maison, Bonapriso · mandat n° 197 · Mireille
Ebongue · 45M FCFA.*; *Vous n'avez aucune annonce en brouillon pour le moment. Relevez la position GPS dans
Partner Central.*; *Sélectionnez d'abord un bien avec Capturer la position d'un bien.*; *La capture de position
n'est pas disponible sur ce canal. Relevez la position GPS dans Partner Central.* The photo-upload chooser and
its prompt and confirmations name the listing the same way with its photo count (*N photos* or *N photos / 20*);
the prompt reuses the existing onboarding photo rules copy (*Envoyez les photos du bien. Images uniquement, 5 Mo
au plus chacune, 20 photos au plus.*), and the refusal, count and cap messages reuse the onboarding photo copy.
The mandate number is the same *mandat n°* shown on the mandate and listing pages in Partner Central. Dates use
the tenant's formats; no colour-only cues.

## 7. Roles, data & permissions

- **Onboarding agent:** linked, KYC-verified, private 1-1 chat; chat link supplies tenant and agent; one active
  draft per agent; no other agent, chat or tenant reaches it; unlinked, unverified or group chats create nothing.
  The menu's `/cancel` follows the same chat rules; its idle reply (nothing in progress) goes only to a linked
  KYC-verified agent — unverified agents stay silent, groups are refused, unlinked chats get the link guidance.
- **Position capture:** all the agent's own listings while draft, whatever created them — those created
  outside the onboarding conversation included — and positioned ones included, shown *position enregistrée*
  and replaceable; a pending selection is bound to the agent, chat and chosen listing; a pin never attaches
  without an explicit selection; listings that left draft are not offered; the list is empty only when the agent
  has no draft listing at all; same chat restrictions as onboarding. The choice list names each listing's
  mandate number, owner name and compact price in the agent's private chat so similar properties are told apart;
  no new data category is shown beyond what the agent already sees in Partner Central.
- **Photo upload:** the agent's own listings while draft, whatever created them — those created outside the
  onboarding conversation included — with or without photos; a pending selection is bound to the agent, chat and
  chosen listing; a photo never attaches without an explicit selection; listings that left draft are not
  offered; the list is empty only when the agent has no draft listing; same chat restrictions as onboarding. The
  choice list names each listing's mandate number, owner name, compact price and photo count in the agent's
  private chat so similar properties are told apart; no new data category is shown beyond what the agent already
  sees in Partner Central; the photos are the listing's gallery.
- **Client (owner):** not a participant, no message; the agent enters identity and contact under the attested
  agreement; customer reused when the e-mail matches, else registered; no contract, signature or identity
  document; attestation recorded with the mandate.
- **Data collected:** transaction, property category/type, city and neighbourhood, key facts, price and terms
  (rent or sale price stored as an amount in the tenant's currency — no currency field is asked or chosen;
  deposit and advance are counts of months, not amounts; availability is stored as an exact date, a relative
  choice resolved in the tenant's time zone), owner name/e-mail/WhatsApp, optional photos, attestation; later an
  optional GPS position from a location pin where the channel supports it and optional photos added to a draft
  listing from `/photos`; no extra field; recap shows owner details as entered.
- **Visibility:** answers live in the conversation and draft; Telegram receives the conversation, any location pin
  and the photos sent; photos follow listing image rules; exact coordinates follow existing exact-location rules —
  listing agent and admin only, never public; unsolicited pins and photos attach to nothing; in Partner Central
  the mandate sits with the agent's mandates, active with its draft listing; nothing public before publication;
  no staff view added.
- **Sample data:** synthetic agent, owners, e-mails, phone numbers, Cameroonian cities and neighbourhoods from the
  tenant seed, rental and sale properties with compact prices (150K FCFA / mois, 175K FCFA / mois, 45M FCFA),
  placeholder photos; several similar draft listings in the same neighbourhood (two apartments in Bastos with
  distinct mandate numbers and owners), draft listings with and without a position, saved and replaced pins,
  draft listings with and without photos and at the 20-photo limit, no draft listing at all,
  channel-without-pin variant; unlinked, unverified, invalid-answer, expired, failed-confirmation, resumed and
  price-entry states (amount without currency, with tenant currency, compact, foreign currency refused, below
  minimum); no real person or data.

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| Attested agreement not actually held | Listing without consent | Attestation recorded; verification and publication gates stay; `PRODUCT.md` records the path |
| No contract signature weakens the documented trust chain | Product/code drift | Owner decided; `PRODUCT.md` updated by its owner |
| Mis-typed owner e-mail creates a wrong customer | Wrong customer | Recap shows owner details; reuse by e-mail; fix later in Partner Central |
| Long conversation abandoned | Low completion | Minimal fields, optional facts/photos, 48h resume, rest in Partner Central |
| Personal data in a messaging platform | Third-party exposure | Private chat, minimal fields, no identity documents, no customer message; record platform as recipient |
| Channel differences break a later channel | Redesign | Channel-neutral primitives and adapter boundary; optional capture omitted elsewhere |
| Duplicate mandates or properties | Clutter | Deliberate v1: no detection; edit/delete in Partner Central |
| Position captured at the office or wrong spot | Misleading coordinates | Separate later action; replaceable; verification flags outside the neighbourhood; exact coordinates agent/admin only |
| Several similar properties in the same neighbourhood are confused | Pin saved on the wrong listing | Every choice, request and confirmation shows type, neighbourhood, mandate number, owner name and compact price; the mandate number matches Partner Central |
| A positioned draft listing is missing from the list and cannot be corrected | Stale position | All draft listings are listed, positioned ones shown *position enregistrée* and replaceable; the empty message appears only when there is no draft listing |
| A stray pin attaches to the wrong listing | Wrong position; privacy | Capture requires choosing the listing in the same chat; unsolicited pins attach to nothing |
| A photo attaches to the wrong or an unselected listing, or to a listing that has left draft | Wrong gallery; photos on a published listing | Explicit draft-listing choice naming the listing and its photo count; selection bound to the agent, chat and chosen listing and re-checked while draft; unsolicited photos attach to nothing; existing photo verification and publication gates unchanged |
| Position never captured or channel lacks pins | Listing cannot pass verification | Confirmation reminder; Partner Central GPS section always available; no gate relaxed |
| Agent types another currency or an ambiguous amount | Wrong price stored | Currency text is optional but must be the tenant's; another currency, unreadable input or below-floor amount is refused in French and re-asked; no currency is ever chosen or stored per listing; recap shows the compact tenant amount |
| A relative availability choice lands on the wrong day (time zone, month-end) | Listing available on the wrong date | Resolved in the tenant's time zone with calendar months (31 Jan + 1 month → 28 Feb); the bot states the resolved date and the recap shows it for correction before confirming; same 12-month bound as Partner Central |
| Agent taps *Annuler l'ajout d'un bien* with nothing in progress | Agent thinks the bot is broken | Explicit idle reply naming the state and offering *Ajouter un bien*; verified agent always gets an answer |
| The menu's `/cancel` ends a pending `/photos` or `/position` selection the agent meant to keep | Lost selection | Same cancellation reply as typed `/cancel` names what was discarded; `/photos` or `/position` restarts the selection |

Assumptions: a linked chat identifies tenant and agent today; KYC status is readable; existing listing photo
rules, GPS section and verification/publication gates are reusable; an active listing mandate without a signed
contract can carry a draft listing; customers match by e-mail; a pin carries coordinates the GPS section accepts;
a draft listing can receive more photos from the bot while it stays draft.

## 9. Decisions & open questions

### Decisions

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| 1 | LISTING mandates only, rent and sale | Property onboarding; search mandates are another job | SEARCH too |
| 2 | Existing client agreement accepted on simple attestation; no contract, e-signature or document | Owner: a new signature adds friction | Signature; signed PDF upload |
| 3 | Mandate assigned to the initiating agent and active immediately; no dispatch | The agent already holds the client | Dispatch; awaiting signature |
| 4 | Agent-only chat; no customer message | Owner: agent-only | Customer chat or e-mail |
| 5 | Prefilled draft listing from chat; remaining checklist, verification and publication in Partner Central; more photos through *Ajouter des photos* (`/photos`) while draft or in Partner Central | Chat is intake; Partner Central owns the gates | Full listing in chat; auto-publication |
| 6 | Handoff link opens the mandate page, not the listing | Owner: the mandate is the unit of work reaching customer, listing and search | Link to the listing |
| 7 | Linked, KYC-verified agents only in private chat; groups, unlinked, unverified guided elsewhere | Trust and client-data protection | Open to unverified; groups |
| 8 | Minimal steps, skippable key facts; city/neighbourhood from tenant reference data via buttons or numbered search, never free-form; registered city defaulted, covered neighbourhoods first, any other neighbourhood of the city still selectable | Short phone flow, tenant-consistent, channel-neutral; an agent covers one city and up to three neighbourhoods but may hold property elsewhere | Full wizard; free-text location; maps; restricting to the sector; unfiltered list first |
| 9 | Photos optional in chat, attached to draft listing under existing rules; more later | Owner asked for optional chat photos | Required; none in chat |
| 10 | Any answer changeable at recap; nothing before confirmation; atomic creation; retry keeps draft; no duplicate detection; edit/delete in Partner Central, except adding photos to a draft listing from the bot (decision 21) | No partial records; v1 scope | Progressive creation; duplicate check; chat editing |
| 11 | Per-step resumable draft, one active per agent (resume or discard), `/annuler`, 48h expiry for every tenant | Owner: 48h, one system-wide setting (not per tenant); resumable phone flow | Single session; per-tenant expiry |
| 12 | Channel-neutral core primitives; Telegram only built now; optional channel enhancements where supported | Owner: later Messenger/WhatsApp without redesign; Telegram may add capabilities others lack | Telegram-only core; WhatsApp/Messenger now |
| 13 | Position capture is a separate later action from the bot menu *Capturer la position d'un bien* / `/position`: choose one of the agent's draft listings, send a location pin where supported; channels without pins omit it or explain and point to Partner Central; never captured means Partner Central completion | Owner: mandate at the office, position later on site; listing already has a GPS section required before verification | Pin inside the onboarding conversation; requiring it; pin in the core flow |
| 14 | The chosen listing binds the next pin in that chat; **all** the agent's draft listings are listed whatever created them, already-positioned ones shown *position enregistrée* and offered so a new pin replaces it; a listing that left draft is not offered; the list is empty only when the agent has no draft listing; an unsolicited pin attaches to nothing and is explained | Owner: every draft listing can be located or corrected from the bot; a pin must never land on the wrong listing | Auto-attach to the only listing; one-shot capture without correction; listing only onboarded or only positioned listings |
| 15 | No scheduled reminder; onboarding confirmation mentions the later capture and the menu action stays available | Channel-neutral; no proactive messaging dependency | Reminder jobs or push messages |
| 16 | `PRODUCT.md` records the agent-attested intake path (owner updates it) | Current document says public wizard then dispatch, signature approves | Leaving the contradiction unresolved |
| 17 | Every position-capture choice, pin request and confirmation identifies the listing by type, neighbourhood, mandate number (*mandat n° N*), owner name, compact price and position status; a sole listing is offered with the same details | The agent may hold several similar properties in the same neighbourhood; the mandate number matches Partner Central and the owner and price make the right mandate recognizable | Type and neighbourhood alone; mandate number alone; asking the agent to type the mandate id |
| 18 | Conversation prices are displayed in the tenant's compact format through the tenant formatter — K/M/G, tenant decimal separator and currency (*150K FCFA / mois*, *152,5K FCFA*, *1,25M FCFA*, *45M FCFA*) — never full digits in chat | Owner: compact K/M/G reads better and matches Partner Central's cards (TenantFormatter.compactMoney); full digits restate contracts only | Full digits (*150 000 FCFA*); raw numbers without unit; dropping the rental period |
| 19 | On price entry (monthly rent, sale price, changed rent) the currency is optional: the agent may type the amount alone (digits with or without thousands separators/spaces, or compact K/M/G) or include the tenant's currency text (symbol or code, optional trailing */ mois* on a rent); the bot always stores the amount in the tenant's currency, with the Partner Central forms' floors (5K FCFA / mois rent, 1M FCFA sale price); another currency or invalid amount gets a French error and retry; deposit and advance are months of rent, not amounts | Owner: currency is optional since the tenant currency is used; amounts always stored in the tenant's currency as the mandate and listing forms do, with the currency shown as a suffix there | Asking for a currency; accepting a foreign currency; storing the currency text in the price; asking deposit/advance as amounts |
| 20 | *Disponible à partir du* offers *Maintenant*, *1 mois*, *3 mois* and *Autre date*; relative choices resolve to an exact date in the tenant's time zone (today, +1 and +3 calendar months, month-end clamped), still within today and 12 months ahead as Partner Central's availability rule; *Autre date* accepts the tenant's date format (JJ/MM/AAAA for the sample tenant), validates real/not-past/within-12-months and re-asks in French on error; the bot states the resolved date and the recap shows the tenant-formatted date | Faster on a phone than typing a date; matches the domain's required date within [today, +12 months] and shows a concrete date rather than a vague relative label | Free-text date only; relative choices without *Autre date*; storing a relative period instead of a date |
| 21 | Photo upload is a separate later action from the bot menu *Ajouter des photos* (`/photos`): choose any of the agent's draft listings whatever its origin, with or without photos, shown with its photo count; send photos under existing listing photo rules (images only, 5 MB each, 20 per listing counting existing photos) that follow the same verification and publication gates; invalid files and the 20-photo cap explained with retry or Partner Central; an unsolicited photo attaches to nothing; `/annuler` or 48h clears the selection; only adding is offered, no removal, reorder or cover choice | Owner: the agent has photos on the phone after onboarding; the same draft-only selection and photo rules keep the gates unchanged | Photos only in Partner Central; uploading to published listings from the chat; deleting or reordering photos from the chat; a new web screen |
| 22 | The bot menu adds *Annuler l'ajout d'un bien* (`/cancel`) right after *Ajouter un bien* (`/add`) on every channel; `/done` stays typed only — reversing the earlier menu decision (prototype delta #854) that neither `/cancel` nor `/done` has a menu entry | Owner: the agent finds cancel in the menu instead of typing it; `/done` remains a typed guide | Keeping `/cancel` typed only; adding `/done` too; contextual per-chat menus |
| 23 | The menu's `/cancel` keeps clearing every pending bot action in order — a `/position` selection, then a `/photos` selection, then an `/add` draft — each with its existing cancellation reply | Owner: one consistent `/cancel` across the bot; `/photos` and `/position` selections stay cancellable | Clearing only the `/add` draft; separate cancel commands |
| 24 | With nothing in progress, `/cancel` replies *Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.* with an *Ajouter un bien* button to a linked KYC-verified agent; group refusal, unlinked guidance and silent unverified agent unchanged | Owner: the agent gets an explicit answer instead of today's silence; matches `/done`'s idle reply | Silence (previous behavior); text without a button |
| Prototype delta, #750 | Sale price refusal states (`sale-price-invalid`, `sale-price-foreign-currency`, `sale-price-below-minimum`), sale correction states (`recap-modify-sale`, `recap-edit-sale-price`, `recap-edited-sale`) and transaction-change states (`recap-change-transaction`, `recap-to-location`, `recap-to-location-recap`, `recap-to-sale`, `recap-to-sale-recap`) added to the prototype; sale edit copy *Nouveau prix de vente ? Actuel : …* and *Prix de vente mis à jour.* | AC3, AC5 | - |
| Prototype delta, #783 | Key-facts states added/replaced in the prototype: rooms prompt (`facts`), bathrooms prompts (`facts-bathrooms`, `facts-bathrooms-skipped`), area prompts (`facts-area`, `facts-area-bathrooms-skipped`, `facts-area-skipped`), invalid area (`facts-area-invalid`), all-skipped (`facts-skipped`), recap with `5 et +` (`recap-five-plus`), edit path (`recap-modify` → `recap-edit-facts-rooms`, `recap-edit-facts-bathrooms`, `recap-edit-facts-area`, `recap-edited-facts`); authored copy *Indiquez une surface en m², par exemple 120.*, *Informations clés mises à jour.* and *Pièces : 5 et +* | AC1, AC2, AC3, AC4, AC5, AC6 | - |
| Prototype delta, #793 | Owner WhatsApp country-code states added/replaced in the prototype: CM question updated to the tenant-country example (`owner-whatsapp`), blank answer (`owner-whatsapp-required`), CM refusal (`owner-whatsapp-invalid`), Senegal tenant question and refusal (`owner-whatsapp-other-country`, `owner-whatsapp-other-country-invalid`), no-example tenant question and refusal (`owner-whatsapp-no-example`, `owner-whatsapp-no-example-invalid`), number without prefix accepted (`owner-whatsapp-no-prefix`, `recap-whatsapp-no-prefix`) and the owner edit walk (`recap-modify` → `recap-edit-owner-firstname`, `recap-edit-owner-lastname`, `recap-edit-owner-email`, `recap-edit-owner-whatsapp`, `recap-edited-owner`); question and refusal copy name the tenant country's mobile example (`+237 6 71 23 45 67` for CM, `+221 70 123 45 67` for SN) and omit it when the country has no mobile example | AC1, AC2, AC3, AC4, AC5 | - |
| Prototype delta, #818 | Owner WhatsApp national-example states updated in the prototype: `owner-whatsapp`, `owner-whatsapp-required`, `owner-whatsapp-invalid`, `owner-whatsapp-other-country`, `owner-whatsapp-other-country-invalid`, `owner-whatsapp-no-prefix`, `recap-whatsapp-no-prefix`, `recap-edit-owner-whatsapp`, `recap-edited-owner`; question and refusal copy show the tenant country's mobile example without its country code (`6 71 23 45 67` for CM, `70 123 45 67` for SN) as plain text, rendered in production with invisible U+2060 word joiners so Telegram does not make it a clickable phone/call link; no new state | AC1, AC2, AC3, AC4, AC5, AC6 | - |
| Prototype delta, #817 | Bold question and chosen-answer states across the onboarding prototype: every question prompt's asking text in bold (progress/title, confirmation, resume and draft-summary lines regular; examples, photos prompt, edit picker and draft-resume question included), choice taps editing the bot's question message with a regular `Réponse : <label>` line and its keyboard removed (all choice-tap states updated, e.g. `resumed`, `draft-discarded`, `expired`, `type`, `city`, `city-list`, `neighbourhood*`, the facts chain, `rent`, `availability-*`, `sale-price`, `photos-skipped`, `recap-modify*`, `recap-edit-facts-*`, `recap-edit-owner-*`, `recap-edited*`, `recap-edit-sale-price`, `recap-change-transaction`, `recap-to-location`, `recap-to-sale`, `confirm-failed`, `handoff*`), typed answers and navigation/utility taps unchanged, plus the new representative state `recap-edit-answer-kept` (earlier `Réponse : Location` kept, picker `Réponse : Transaction`, new prompt `Réponse : Vente`, then sale price prompt); 95 onboarding states, `position.html` unchanged | AC1, AC2, AC3, AC4, AC5 | - |
| Prototype delta, #834 | Furnishing and amenities states added/updated in the onboarding prototype: *Meublé ?* closes the key facts for a residential property other than land (`facts-furniture`, `recap-edit-facts-furniture`), *Eau* and *Électricité* tick in place with *Passer*/*Valider* and *Accès* is a single choice, under `Étape 4 sur 8 · Équipements (optionnel)` (`amenities-water`, `amenities-water-ticked`, `amenities-water-unticked`, `amenities-water-typed`, `amenities-electricity`, `amenities-electricity-ticked`, `amenities-access`, `amenities-skipped`, `amenities-water-commercial`, `sale-building-no-amenities`, `resumed-amenities`), recap lines `Meublé :`, `Eau :`, `Électricité :`, `Accès :` or `Équipements : Non renseignés` (`recap-amenities-none` and the updated recaps), *Modifier* › *Équipements* (`recap-edit-amenities-water`, `recap-edit-amenities-electricity`, `recap-edit-amenities-access`, `recap-edited-amenities`); Partner Central's labels verbatim; 113 onboarding states | AC1, AC2, AC3, AC4, AC5, AC6, AC8 | - |
| Prototype delta, #841 | Photo-upload states added to the prototype: `photos.html` with `menu`, `entry`, `one-listing`, `no-eligible`, `prompt`, `prompt-similar`, `added`, `count`, `limit-selected`, `limit-reached`, `invalid`, `unsolicited-photo`, `left-draft`, `save-failed`, `cancelled`, `expired`, and *Ajouter des photos* added to the menu states of `onboarding.html` and `position.html`; chooser prompts, listing label with photo count (`N photos / 20`), acknowledgements *Photo ajoutée à [bien].* / *N photos ajoutées à [bien].* then *N photos sur 20 enregistrées. Envoyez d'autres photos, ou /annuler pour terminer.* (one message per batch, updated in place), refusal *Photo refusée : envoyez une image de 5 Mo au plus.*, cap *Vous avez atteint la limite de 20 photos. Pour en ajouter d'autres, complétez dans Partner Central.*, no-draft, unsolicited, left-draft, save-failed, cancelled and expired lines; Partner Central targets (`{partnerCentralUrl}/listings/{id}/photos` for a chosen listing, `{partnerCentralUrl}` for the no-draft fallback); 16 photo-upload states | AC1, AC2, AC3, AC4, AC5, AC6, AC7, AC8, AC9 | - |
| Prototype delta, #848 | Photo-upload refused-at-the-cap states added to `photos.html` (and its hub `index.html`): `limit-refused` (one more photo at 20 updates the batch acknowledgement in place with *1 photo non enregistrée : limite de 20 photos atteinte.*, no new message), `limit-refused-album` (25 photos onto a listing at 0: one message ending *5 photos non enregistrées : limite de 20 photos atteinte.*, the album shown as 10/10/5 groups) and `limit-selected-refused` (listing already at 20: one new message, the cap notice plus *2 photos non enregistrées : limite de 20 photos atteinte.*); *Ouvrir Partner Central* and *Annuler* kept; 19 photo-upload states | AC1, AC2, AC3 | - |
| Prototype delta, #851 | Photo-upload and position-capture chooser buttons shortened to `n° <mandat> · <prix compact> · <prénom du propriétaire> · <quartier>` (no property type, *mandat*, owner last name, photo count, currency/period or position status on the button); the agent tap echoes repeat the short label, while the sole-listing bodies and every bot message after a tap keep the full identity with the photo count or position status; representative `entry-partial` states added to `photos.html` and `position.html` for a missing owner first name, price or neighbourhood omitted with its separator (mandate number always kept); prototype-only regular-weight `.keys .btn--choice` rule for the chooser pills (the Bot API has no button font-weight control; Telegram's client renders its own weight); 20 photo-upload states, 18 position states | AC1, AC2, AC3, AC4, AC5, AC6, AC7, AC8 | - |
| Prototype delta, #852 | Photo-upload *Terminer* states added/updated in `photos.html` (and its hub `index.html`): once at least one photo has been saved since the choice, the acknowledgement and every later refusal (invalid file, save failure, limit reached) show *Terminer* and, below 20 photos, the line *Envoyez d'autres photos, ou touchez Terminer.*; new finish states `finished`, `finished-many`, `finished-annuler`, `finished-earlier-annuler`, `finished-cap`, `finished-cap-similar` show *Photo ajoutée à [bien].* / *N photos ajoutées à [bien].* with *Ouvrir Partner Central* to the listing's photos page (count = photos accepted since the choice); `invalid-after-saved`, `save-failed-after-saved` show *Terminer*; states with no saved photo (`limit-selected`, `limit-selected-refused`, `cancelled` and the chooser/request states) keep *Annuler*; 28 photo-upload states | AC1, AC2, AC3, AC4, AC5, AC6 | - |
| Prototype delta, #853 | Open-mandates screen `mandates.html` added (10 states: `menu`, `list`, `page-2`, `page-3`, `page-clamped`, `few`, `partial`, `mid-action`, `empty`, `no-partner-central`) with the *Mes mandats* / `/mandates` bot-menu entry added to the menu sheet of `onboarding.html`, `photos.html`, `position.html` and `mandates.html`; each mandate button carries the shared short label prefixed with `📋` (`📋 n° <mandat> · <prix compact> · <prénom du client> · <quartier>`; several neighbourhoods as *Bastos +2*; a missing detail omitted with its separator; mandate number always shown); title *Mes mandats en cours*, total/page line (*12 mandats · page 1 sur 3*, or *5 mandats* alone when 5 or fewer), *Précédent*/*Suivant* updating the same message, empty *Vous n'avez aucun mandat en cours.* + *Ajouter un bien*, tenant without `partnerCentralUrl` refusal *La liste de vos mandats n'est pas disponible dans cette conversation. Consultez vos mandats dans Partner Central.* with no mandate, and a mid-action state keeping an `/ajouter` question; hub `index.html` and design note updated | AC1, AC2, AC3, AC4, AC5, AC6, AC7, AC8, AC9, AC10 | - |
| Prototype delta, #854 | English typed commands (`/add`, `/cancel`, `/done`, `/photos`, `/position`, `/mandates`) in every bot menu, bubble and copy line across `onboarding.html`, `photos.html`, `position.html`, `mandates.html` and the hub, with French menu descriptions and buttons kept; the menus list *Ajouter un bien* (`/add`), *Ajouter des photos* (`/photos`), *Capturer la position d'un bien* (`/position` where the channel supports pins) and *Mes mandats* (`/mandates`, story #853) in that order, with no entry for `/cancel` or `/done`; `/cancel` reuses `cancelled` and `finished-annuler` (id kept) with `/cancel`; new states `finished-done` and `done-nothing` in `photos.html` (30 states), `done-nothing` in `position.html` (19), `done-draft` and `done-nothing` in `onboarding.html` (115); the `mandates.html` menu and `mid-action` caption use `/add`; hub links, notes, counts and design note assumption 18 updated (the `/cancel` menu exclusion is reversed by decision 22) | AC1, AC2, AC3, AC4, AC5, AC6, AC7, AC8, AC9, AC10 | - |
| Prototype delta, #869 | State `mandate-ended` added to `photos.html` (31 states) and `position.html` (20): a photo or a location sent after the chosen listing's mandate ended is not saved, the selection is cleared, and the bot replies *Le mandat du bien [bien] est terminé. Cette photo n'a pas été enregistrée. Envoyez /photos pour choisir un autre bien.* + *Ajouter des photos*, or *Le mandat du bien [bien] est terminé. La position n'a pas été enregistrée. Envoyez /position pour choisir un autre bien.* + *Capturer la position d'un bien*; hub links and notes, counts and design note assumption 19 updated | AC4 | - |
| Prototype delta, #871 | In `mandates.html`, each mandate button starts with `🔑` for a Listing mandate or `🔍` for a Search mandate, in place of #853's single `📋`, in the states `list`, `page-2`, `page-3`, `page-clamped`, `few`, `partial` and `mid-action`; the rest of the label, the order, the paging and the links are unchanged, and no kind is written in words. In `photos.html` and `position.html`, each short choice label starts with `🔑`, the emoji of the listing's mandate, in `entry`, `entry-partial`, `one-listing` and the tapped echoes; the sentences naming a property in full are unchanged. No new state (10, 31 and 20); hub notes and design note updated. The *Nouveau mandat* notification takes the same emojis (AC3, AC4) and has no prototype screen | AC1, AC2, AC5 | - |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| — | None — every decision is settled; the product-document update belongs to its owner after approval | — | No |

## 10. Glossary

| Term | Meaning |
|---|---|
| **Onboarding conversation** | Guided chat flow registering an existing property mandate at the office |
| **Onboarded mandate** | Listing mandate created from the conversation, assigned to the initiating agent, active on attestation |
| **Attestation** | The agent's recorded statement that the client agreement is in place |
| **Owner agreement** | Existing agent-owner agreement accepted instead of a new Ndopify signature |
| **Draft conversation** | Saved answers of an interrupted conversation, resumed for 48h (one system-wide setting) or discarded |
| **Mandate page** | Partner Central page of a mandate, the unit of work reaching its customer, listing and search |
| **Channel-neutral flow** | Conversation using only text, buttons/quick replies, links and optional images, adapted to another channel without redesign |
| **Agent's sector** | The agent's registered city and covered (preferred) neighbourhoods (up to three); the flow defaults to that city and offers those neighbourhoods first while any other neighbourhood of the city remains selectable |
| **Position capture** | Optional later bot action (*Capturer la position d'un bien* / `/position`): choose any of the agent's draft listings, positioned ones included, and send a location pin to set or replace its GPS position; the list is empty only when there is no draft listing |
| **Photo upload** | Optional later bot action (*Ajouter des photos* / `/photos`): choose any of the agent's draft listings, shown with their photo count, and send images that attach under existing listing photo rules; only adding while draft, no removal or reorder |
| **Compact amount** | A price shown through the tenant formatter in K/M/G form with the tenant currency (*150K FCFA / mois*, *45M FCFA*); used everywhere the conversation shows a price |
| **Optional currency** | On price entry the agent may omit the currency or add the tenant's; the amount is always stored in the tenant's currency, never another |
| **Availability date** | The date the property is available, stored as an exact date between today and 12 months ahead in the tenant's time zone; *Maintenant*, *1 mois* and *3 mois* resolve to exact dates and the recap shows the tenant-formatted date |
| **Dépôt de garantie / Avance** | A rental's security deposit and advance, counted in months of rent (not currency amounts) |
| **Mandate number** | The mandate's reference in Partner Central (*mandat n° N*), shown with the listing type, neighbourhood, owner name and price to tell similar properties apart in the position-capture chat |
| **Location pin** | Location message capturing the property's geographic location (latitude and longitude), sent during a position capture where the channel supports it; channels without pin support omit the action |
| **GPS position** | The listing's latitude and longitude, one of its checklist sections, required before verification and rendered only for the listing's agent and an admin |

Product-wide terms live in `GLOSSARY.md`.

## 11. Handoff to design

- **Story:** #944 · PRD-004
- **Module(s):** `ndopify-server` (conversation flow, channel adapter, mandate/customer/listing creation,
  position capture, photo upload), `ndopify-dto` if needed; existing `ndopify-partner-central` mandate page,
  listing photos and GPS checklist as handoff/fallback
- **Prototype directory:** `.bir/prd/004-telegram-property-onboarding/prototype/`
- **Plans:** `plans/` in this PRD's folder
- **Screens & states:** see §6 — phone chat prototype covering onboarding (entry, question types, location
  search, price entry with and without currency or in compact form and refused foreign currency, availability
  choices (*Maintenant*, *1 mois*, *3 mois*, *Autre date*, invalid/past/out-of-range date), photos,
  recap/attestation, confirmation/handoff with reminder, cancel/expiry, idle cancel reply, the `/cancel` menu
  entry, unlinked, unverified, invalid-answer, failed-confirmation, resumed), later position capture (menu entry,
  listing choice with
  all draft listings including similar properties in the same neighbourhood and positioned ones, pin request,
  saved, replaced, unsolicited pin, no draft listing, unsupported channel, cancel/expiry) and photo upload (menu
  entry, listing choice with photo counts, prompt, added, count acknowledged, invalid file, limit reached,
  unsolicited photo, no draft listing, cancel/expiry)
- **Sample data:** synthetic rented and sold properties inside and outside the agent's registered city with
  compact prices (150K FCFA / mois, 175K FCFA / mois, 45M FCFA), price entries without currency (*150 000*,
  *45 000 000*), with the tenant currency (*150 000 FCFA*), compact (*150K*, *45M*) and a refused foreign
  currency (*150 000 EUR*), and availability samples for *Maintenant* (18 déc. 2026), *1 mois* (18 janv. 2027),
  *3 mois* (18 mars 2027) and *Autre date* (15 janv. 2027) — Cameroonian cities and neighbourhoods from the tenant
  seed, synthetic owner names,
  e-mails and WhatsApp numbers, placeholder photos; two similar apartments
  in Bastos with distinct mandate numbers, owners and rents; all the agent's draft listings with and without
  GPS (positioned ones shown *position enregistrée*), saved and replaced pins, draft listings with and without
  photos and at the 20-photo limit, channel-without-pin variant; no real people or data
- **Design constraints:** the design system named by the profile (`references.design_system`) governs components
  and tokens; UX-1/UX-2 states are in §6; French, phone-first, channel-neutral, primitives in §5
