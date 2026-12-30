# PRD-004 — Ajouter un bien par messagerie · prototype

Static prototype for **PRD-004, Property onboarding via messaging (Telegram first)**
(`.bir/prd/004-telegram-property-onboarding/README.md` on the `bir` branch, §6, §7 and §11; §4–§5 for the constraints). It is a **phone
chat prototype of the Ndopify bot** — not a Partner Central page — with four surfaces:

- **`onboarding.html`** — the onboarding conversation: entry from the bot menu *Ajouter un bien* / `/add`, one
  question at a time (transaction, type, city and neighbourhood from tenant reference data, optional key facts as
  three structured prompts — rooms and bathrooms from buttons, area typed in m² —, price and terms, owner contact,
  optional photos), recap and attestation, correction (sale price refusals, sale recap picker and price edit,
  key-facts edit, owner edit, transaction change with the branch-specific questions and updated recap), atomic
  confirmation with retry, handoff to the mandate page, cancel from the menu or typed (with the idle reply when
  nothing is in progress) and expiry. The owner WhatsApp question and refusal
  use the tenant country's mobile example **without** its country code, as plain text (`6 71 23 45 67` for the
  Cameroonian sample tenant; production breaks Telegram's phone-link detection with invisible U+2060 word joiners
  inside the groups), a number typed without its `+<country-code>` prefix is read in the tenant's country and shown
  in international format, and variants show a Senegalese tenant (`70 123 45 67`), a tenant country without a mobile
  example (example omitted), the blank and invalid refusals, and the owner edit round trip. Every question prompt is
  bold; a choice answered by tapping a button appends `Réponse : <label>` to the bot's question message and removes
  its keyboard, while typed answers stay the agent's own message; navigation and utility buttons append nothing
  (story #817, with the representative edit state `recap-edit-answer-kept`). Step 4 then asks *Meublé ?* and the
  amenities *Eau*, *Électricité* (several choices, ticked in place) and *Accès*, each with *Passer* (story #834).
  **116 pre-rendered states; default `entry`.**
- **`position.html`** — the separate, later position capture (story #851 short chooser labels): menu *Capturer la
  position d'un bien* / `/position`, choosing among **all** the agent's draft listings — positioned ones included,
  replaceable — each choice button labelled with `🔑` (Listing mandate, story #871) and the same four short details
  `🔑 n° <mandat> · <prix compact> · <prénom du propriétaire> · <quartier>` (e.g. *🔑 n° 203 · 150K · Étienne ·
  Bastos*; property type, the word
  *mandat*, the owner's last name, currency and position status absent from the button; a missing detail omitted
  with its separator, `entry-partial`) and rendered at regular weight in the prototype (`btn--choice`), so two
  similar apartments in Bastos are told apart without being cut off; the bot's messages after a tap (pin request,
  replacement notice, confirmations, errors) keep the chosen listing's full identity — type, neighbourhood,
  *mandat n°*, owner's full name, compact price with currency and `/ mois` for a rental — and its position status
  (*position enregistrée* / *position non enregistrée*); sole draft offered directly with the same short label and
  full-identity body; no draft listing at all pointing to Partner Central; pin request, saved / replaced /
  outside-the-neighbourhood, unsolicited pin, save failure, cancel (`/cancel`) and expiry, `/done` with no photo to
  finish (the pending capture is kept), mandate ended since the choice (story #869), channel without pin support.
  **20 pre-rendered states; default `entry`.**
- **`photos.html`** — the separate, later photo upload (story #841 delta, PRD-004 §6 *Photo upload entry* / *Photo
  upload*; stories #848 refused-at-the-cap delta, #851 short chooser labels and #852 *Terminer*): menu *Ajouter des
  photos* / `/photos`, choosing among **all** the agent's draft listings — with or without photos, including those
  at the 20-photo limit — each choice button labelled with `🔑` (Listing mandate, story #871) and the four short
  details `🔑 n° <mandat> · <prix compact> · <prénom du propriétaire> · <quartier>` (e.g. *🔑 n° 203 · 150K ·
  Étienne · Bastos*; property type, *mandat*, owner's last name and photo count absent from the button; a missing
  detail omitted with its separator, `entry-partial`),
  in ascending listing id order so two similar apartments in Bastos are told apart; the bot's messages after a tap
  (photo request, acknowledgements, refusals, cap notice, left-draft refusal) keep the chosen listing's full identity
  — type, neighbourhood, *mandat n°*, owner's full name, compact price with currency and `/ mois` for a rental — and
  its photo count (`N photos / 20`); sole draft offered directly with the same short label; no draft listing at all
  pointing to Partner Central; photo added and an album acknowledged by one count message updated in place (`N photos
  sur 20 enregistrées`), with *Terminer* and the line *Envoyez d'autres photos, ou touchez Terminer.* below 20; invalid
  file refused with the selection kept; 20-photo cap when choosing a listing already at the limit (still *Annuler*, no
  photo saved) and when reaching it (*Terminer*), a photo refused at the cap updating the batch acknowledgement in
  place — or the cap notice as the first acknowledgement when the batch accepted none — with the final paragraph
  *1 photo non enregistrée : limite de 20 photos atteinte.* / *N photos non enregistrées : limite de 20 photos
  atteinte.* (`limit-refused`, `limit-refused-album`, `limit-selected-refused`); a refusal after at least one saved
  photo shows *Terminer* (`invalid-after-saved`, `save-failed-after-saved`); unsolicited photo explained; listing left
  draft or mandate ended (story #869) refused; save failure retryable; cancel and expiry. Once at least one
  photo has been saved, tapping *Terminer*, sending `/done` or `/cancel`, or tapping an earlier *Annuler* ends
  the selection and the bot replies *Photo ajoutée à [bien].* / *N photos ajoutées à [bien].* (the photos
  accepted since the choice) with *Ouvrir Partner Central* to the listing's photos page (omitted when the
  tenant has no URL), no total line, refused paragraph or *Annuler*; `/done` without a saved photo (or with
  nothing to finish) answers *Aucune photo à terminer.* and keeps the selection, and without a saved photo
  *Annuler* and `/cancel` keep today's reply. **31 pre-rendered states; default `entry`.**
- **`mandates.html`** — the open-mandates list (story #853 delta): the bot menu *Mes mandats* / `/mandates`, the
  linked agent's open mandates (Search and Listing, for rent and for sale, newest first) five per page, each choice
  button labelled with the #851 short chooser label prefixed with `🔑` for a Listing mandate or `🔍` for a Search
  mandate (story #871): `🔑 n° <mandat> · <prix compact> · <prénom du client> · <quartier>` (e.g. *🔑 n° 203 ·
  150K · Étienne · Bastos*), with no status, the emoji alone giving the mandate's kind; *Précédent* and *Suivant*
  update the same message instead of posting a new one; five
  mandates or fewer show the total alone; the last page may hold fewer than five rows; a requested page that no
  longer exists shows the current last page; a missing customer first name, price or neighbourhood is omitted with
  its separator and the mandate number is always shown, several neighbourhoods show the first with the count of the
  others (*Bastos +2*); tapping a mandate opens its Partner Central page (`{partnerCentralUrl}/mandates/{id}`; the
  static sample links to the standing prototype's `mandate.html?id=…`); no open mandate says so and offers
  *Ajouter un bien*; a tenant without `partnerCentralUrl` gets the dedicated refusal copy and no mandate, while the
  global bot menu still lists *Mes mandats*; mandates asked during `/add`, `/photos` or `/position` show the
  list and keep the action in progress. **10 pre-rendered states; default `list`.**
- **`index.html`** — hub: links every state of the four screens with its `?state=` id, the design note and the
  Partner Central pages the bot hands off to.
- **`assets/`** — `css/partner-central.css` (the shipped shared stylesheet, copied verbatim from
  `docs/prototype/partner-central/v2/assets/css/`), `css/chat.css` (prototype stylesheet, tier-2 tokens only),
  `js/prototype.js` (state switcher), `images/` (logo and icon copied from the standing prototype, placeholder
  photos and demo maps).

Since story #854 the typed bot commands are English (`/add`, `/cancel`, `/done`, `/photos`, `/position`, and
`/mandates` from story #853); the bot menu descriptions, the buttons and the bot replies stay in French. The bot menu
lists *Ajouter un bien* (`/add`), *Annuler l'ajout d'un bien* (`/cancel`), *Ajouter des photos* (`/photos`),
*Capturer la position d'un bien* (`/position`, where the channel supports pins) and *Mes mandats* (`/mandates`) in
that order (PRD decisions 22–23, assumption 22); `/done` is typed only. The previous French command names stay
accepted, unlisted, as aliases of `/add` and `/cancel` (assumption 19).

Open `index.html` in a browser. Everything is local under this folder; the only external reference is the Google
Fonts stylesheet for Lora and Montserrat (DESIGN.md's brand faces). No serving and no build step.

## State switch and no-JavaScript proof

The **default state of each screen is rendered in HTML and fully readable without JavaScript**: all other states
carry `hidden` until `assets/js/prototype.js` reveals the one named by `?state=<id>` (or the default when the id is
unknown), updates `document.title` from `data-title`, and marks the matching state-index link
`aria-current="page"`. No data is fetched or built by script; in production the bot renders the reply for the
conversation state it holds.

Each state is an **excerpt of the conversation ending at that state**: a day chip, the last useful exchanges and the
current bot question with its inline keyboard. Earlier answers are carried by the progress line and appear in full
in the recap states. Inline keyboards use real anchors to the next state where the sample continues (the rental
sample `Bastos` → `facts` → `facts-bathrooms` → `facts-area`, its typed `120` shown in `facts-furniture` →
`amenities-water` → `amenities-water-ticked` → `amenities-electricity` → `amenities-electricity-ticked` →
`amenities-access` → `rent`; the *Passer* chain
`facts` → `facts-bathrooms-skipped` → `facts-area-skipped` → `facts-skipped` → `amenities-skipped`; the key-facts edit path `recap-modify`
→ `recap-edit-facts-rooms` → `recap-edit-facts-bathrooms` → `recap-edit-facts-area` → `recap-edited-facts`; the
prefix-less WhatsApp path `owner-whatsapp-no-prefix` → `recap-whatsapp-no-prefix`; the owner edit path
`recap-modify` → `recap-edit-owner-firstname` → `recap-edit-owner-lastname` → `recap-edit-owner-email` →
`recap-edit-owner-whatsapp` → `recap-edited-owner`; sale recap, sale picker and price edit, transaction change
and its kept-answer sample `recap-change-transaction` → `recap-to-location` / `recap-to-sale` →
`recap-edit-answer-kept`; position capture; photo upload: `entry` → `prompt` / `prompt-similar` /
`limit-selected`, `entry-partial` (static partial-listing choices), `one-listing` → `prompt`, `added` → `finished`,
`count` → `finished-many`, `limit-reached` / `limit-refused` → `finished-cap`, `limit-refused-album` →
`finished-cap-similar`, `invalid-after-saved` / `save-failed-after-saved` → `finished`, the typed commands `/done` →
`finished-done`, `/cancel` → `finished-annuler`, and the `?state=cancelled` / `?state=entry` restarts); `/done` with
nothing to finish keeps the pending selection or draft on `photos.html`, `position.html` and `onboarding.html`
(`done-nothing`, `done-draft`); choices without a
next state in the sample are rendered as static `.btn` pills of the snapshot, never as dead links. Since story #817, a choice tap is rendered on the bot's question
message itself — question still bold, `Réponse : <label>` appended as a regular line, keyboard removed, no agent
bubble; a typed answer stays the agent's `msg--me` bubble under its question, and a navigation/utility tap shows the
tapped message with its keyboard removed and no answer line. The header's menu button is an anchor to
`?state=menu`.

On **`mandates.html`** the default is `list` (page 1 of 3); `page-2` and `page-3` are the *same* bot message after
*Suivant* / *Précédent* (the original `/mandates` bubble above, no new agent bubble), `page-clamped` is that message
showing the current last page of a shortened list, and `partial`, `page-clamped` and the partial snapshot choices
are static `.btn` pills where the sample does not continue. The bot menu sheet (`menu` on every screen, and the
pin-less `unsupported-menu` of `position.html`) lists *Ajouter un bien* (`/add`), *Annuler l'ajout d'un bien*
(`/cancel`), *Ajouter des photos* (`/photos`), *Capturer la position d'un bien* (`/position`, where pins exist) and
*Mes mandats* (`/mandates`, last). Every menu's *Annuler l'ajout d'un bien* links to the shared idle reply
`onboarding.html?state=cancel-idle` (the menu states show an empty chat, so nothing is in progress); the existing
`cancelled` and `finished-annuler` states show the same `/cancel` bubble the menu entry sends when an action is
pending.

## UX-1 — Journey, audience, emotional risk points

The module's journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`) covers the
prospect (*Rejoindre*), sign-in by code and KYC flows of Partner Central; it does not cover property onboarding via
messaging or later position capture. The flow is taken from **PRD-004 §4–§6**; the map is not contradicted and is not
edited (as PRD-001 and PRD-003 recorded for their flows).

- **Flow 1 — onboarding conversation.** A linked, KYC-verified agent opens the bot menu *Ajouter un bien* or sends
  `/add` in a private chat → introduction (nothing for the client to sign, draft kept 48 h, `/cancel`) and
  step 1 → one question at a time: transaction (*Location* / *Vente*), property type, city (registered city
  preselected) and neighbourhood (covered neighbourhoods first, explicit *Autre quartier* path to any other
  neighbourhood of the city, search by name, never free-form), optional key facts as three consecutive optional
  questions at the same step — rooms (*Combien de pièces ?*: *1*, *2*, *3*, *4*, *5 et +*, *Passer*), bathrooms
  (*Combien de salles de bain ?*: *1* to *4*, *Passer*), area (*Quelle est la surface ? (en m²)*: typed value alone,
  *Passer*) — each asked for every property type — price and terms (Location: monthly rent, deposit and advance in
  months, lease term, availability; Vente: sale price) — the currency is
  optional on price entry: *150 000* (no currency), *150 000 FCFA* or *150K FCFA* are accepted and stored in the
  tenant's currency; a foreign currency is refused; availability is a choice between *Maintenant*, *1 mois*,
  *3 mois* and *Autre date* resolving to an exact date (today, +1 or +3 calendar months in the tenant's time
  zone, or a date typed in the tenant's format JJ/MM/AAAA between today and 12 months ahead) — owner first name,
  last name, e-mail, WhatsApp,
  optional photos → recap with the attestation; any answer is changeable through *Modifier* (for a sale: *Transaction*,
  *Type de bien*, *Ville*, *Quartier*, *Informations clés*, *Prix de vente*, *Propriétaire*, *Photos*; the price edit
  re-asks *Nouveau prix de vente ? Actuel : 45M FCFA* and shows the updated sale recap; *Transaction* re-asks *Location
  ou vente ?*, keeps the shared answers, clears the non-applicable terms and asks the chosen branch's questions before
  the updated recap) → *Confirmer* creates the active mandate, the customer record and the draft listing together, or
  fails keeping the draft for retry →
  confirmation with *Voir le mandat*, the later-capture reminder, and *Ajouter un autre bien*. Unlinked chats get
  linking instructions, unverified agents a KYC link, group chats are sent to a private chat; a second `/add`
  with a draft offers *Reprendre* or *Recommencer*; `/cancel` and the 48 h expiry discard the draft and say so;
  `/done` while a draft is in progress deletes and submits nothing and replies *Aucune photo à terminer.* with the
  reminder to finish the current step or send `/cancel` to abandon the draft (`done-draft`), and with nothing in
  progress it points to `/add` or `/photos` (`done-nothing`). The bot menu lists *Ajouter un bien* (`/add`),
  *Annuler l'ajout d'un bien* (`/cancel`), *Ajouter des photos* (`/photos`), *Capturer la position d'un bien*
  (`/position`) and *Mes mandats* (`/mandates`); `/done` is typed only (PRD decision 22).
- **Cancel from the menu (PRD decisions 22–24).** *Annuler l'ajout d'un bien* sits in the bot menu right after
  *Ajouter un bien* (`/add`) on every channel — order `/add`, `/cancel`, `/photos`, `/position` (where the channel
  supports pins), `/mandates`, `/done` typed only — and sends `/cancel` like the typed command. The menu's `/cancel`
  clears a pending `/position` selection, then a pending `/photos` selection, then an `/add` draft, each with its
  existing cancellation reply: position *Sélection annulée. Aucune position n'a été modifiée. Envoyez /position pour
  recommencer.* (`position.html` `cancelled`), photos without a saved photo *Sélection annulée. Aucune photo n'a été
  modifiée. Envoyez /photos pour recommencer.* (`photos.html` `cancelled`), photos with saved photos the #852 finish
  reply (`photos.html` `finished-annuler`), onboarding *Brouillon supprimé : Location · Appartement · Yaoundé —
  Bastos. Aucun mandat n'a été créé. Envoyez /add ou Ajouter un bien pour recommencer.* (`onboarding.html`
  `cancelled`). With nothing in progress a linked, KYC-verified agent gets *Aucune action en cours à annuler. Envoyez
  /add pour ajouter un bien.* with an *Ajouter un bien* button (`onboarding.html` `cancel-idle`, shared by every
  screen's menu entry); a group is refused (`group`), an unlinked chat gets the link guidance (`unlinked`), an
  unverified agent gets no message, as today.
- **Flow 2 — later position capture (story #851 short chooser labels).** On site, the agent opens *Capturer la
  position d'un bien* / `/position` → *Choisissez le bien parmi tous vos biens en brouillon :*: **all** the agent's
  draft listings are listed — whatever created them, positioned ones included and replaceable — each choice button
  labelled with `🔑` (Listing mandate, story #871) and the four short details `🔑 n° <mandat> · <prix compact> ·
  <prénom du propriétaire> · <quartier>` (the tenant formatter's compact K/M/G amount with the tenant decimal
  separator, no currency, no `/ mois`; property type, the word *mandat*, the owner's last name and the position
  status are absent from the button), so two similar apartments in Bastos (*🔑 n° 203 · 150K · Étienne · Bastos*;
  *🔑 n° 208 · 175K · Chantal · Bastos*) and the positioned house (*🔑 n° 197 · 45M · Mireille · Bonapriso*) are
  distinct choices that fit a phone width without being cut off; a missing owner first name, price or
  neighbourhood is omitted with its separator, the mandate number always shown (`entry-partial`: *🔑 n° 203 ·
  150K · Bastos*, *🔑 n° 204 · Étienne · Bastos*, *🔑 n° 205 · 150K · Étienne*); a sole draft listing is offered directly with the same short label while its body keeps the full
  identity with *position non enregistrée*; the list is empty only when the agent has no draft listing at all, then
  it points to Partner Central → the chosen property is named in full with its position status and the bot requests
  *Envoyer la position du bien* (or warns that the new position replaces the recorded one) → the pin is saved and
  confirmed for that listing in full (or replaces the earlier position if the agent chose a positioned listing). A
  pin sent without a chosen listing attaches to nothing and the bot explains; a failed save keeps the selection and
  asks to resend; `/cancel` and the 48 h expiry clear the selection without change, and `/done` with no photo saved
  replies *Aucune photo à terminer.* and keeps the pending capture (`done-nothing`); a channel without pin support
  omits the menu action or answers `/position` with the explanation and the Partner Central fallback.
- **Flow 3 — later photo upload (story #841 delta; stories #848 refused-at-the-cap delta, #851 short chooser
  labels and #852 *Terminer*).** When the agent has more photos of the property on the phone, they open *Ajouter des
  photos* / `/photos` → *Choisissez le bien parmi tous vos biens en brouillon :*: **all** the agent's draft listings
  are listed in ascending listing id order — whatever created them, with or without photos and including those at
  the 20-photo limit — each choice button labelled with `🔑` (Listing mandate, story #871) and the four short
  details `🔑 n° <mandat> · <prix compact> · <prénom du propriétaire> · <quartier>` (the tenant formatter's compact
  K/M/G amount with the tenant decimal separator, no currency, no `/ mois`; property type, the word *mandat*, the
  owner's last name and the photo count are absent from the button), so the two Bastos apartments (*🔑 n° 203 ·
  150K · Étienne · Bastos*; *🔑 n° 208 · 175K · Chantal · Bastos*) and the house at the limit (*🔑 n° 197 · 45M ·
  Mireille · Bonapriso*) are distinct choices that fit
  a phone width without being cut off; a missing owner first name, price or neighbourhood is omitted with its
  separator, never leaving an empty or doubled separator, and the mandate number is always shown (`entry-partial`:
  *🔑 n° 203 · 150K · Bastos*, *🔑 n° 204 · Étienne · Bastos*, *🔑 n° 205 · 150K · Étienne*); a sole draft listing is offered
  directly with the same short label; no draft listing at all says so and points to Partner Central → choosing a
  listing below the limit binds the selection and the bot asks for the photos naming the listing in full (type,
  neighbourhood, *mandat n°*, owner's full name, compact price with currency and `/ mois` for a rental) with its
  photo count and reusing the photo rules (*Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20
  photos au plus.*) with *Annuler* — no photo saved yet, so the choice, the request and the 20-photo limit notice
  keep *Annuler* (AC4); choosing a listing already at 20 photos binds the selection and immediately explains the
  cap naming the listing in full with the Partner Central fallback and *Annuler* → each image sent attaches to the
  chosen draft listing under the listing photo rules (JPEG/PNG/WEBP, 5 MB, 20 per listing counting existing photos)
  and the bot acknowledges the photo naming the listing with the updated total (*3 photos sur 20 enregistrées*), one
  acknowledgement per album updated in place; from the first accepted photo the cancel-slot button reads *Terminer*
  and, while the listing is below 20 photos, the acknowledgement says *Envoyez d'autres photos, ou touchez Terminer.*
  (story #852); at the 20-photo cap the approved total/cap copy stays and only the button becomes *Terminer*; a photo
  sent at the cap updates the batch acknowledgement in place (or the cap notice as the first acknowledgement when the
  batch accepted none) with *1 photo non enregistrée : limite de 20 photos atteinte.* / *N photos non enregistrées :
  limite de 20 photos atteinte.*, one message per batch, keeping *Ouvrir Partner Central* and *Terminer* → an
  invalid file is refused in French with the selection kept and retry possible (*Annuler* before any saved photo,
  *Terminer* after one), reaching 20 explains the cap and points to Partner Central, a later photo refused at the cap
  (invalid file, failed save or limit reached) also shows *Terminer* (AC5), a photo with no chosen listing attaches
  to nothing and explains how to add with *Ajouter des photos*, a listing that left draft or whose mandate has ended
  (story #869) is refused and the selection cleared, a failed save is retryable (*Annuler* before any saved
  photo, *Terminer* after one) → tapping *Terminer*, sending `/done` or `/cancel`, or tapping an earlier
  *Annuler* after at least one saved photo ends the selection, keeps every saved photo on the listing and
  replies *Photo ajoutée à [bien].* (one photo) or *N photos ajoutées à [bien].* (N = the photos accepted
  since the choice, not the listing's total) with *Ouvrir Partner Central* opening the listing's photos page
  (omitted when the tenant has no Partner Central URL), no total line, no cap paragraph and no *Annuler*
  button; the tapped message's keyboard is removed, and a photo sent after finishing with no chosen listing
  gives today's guidance to choose a listing with *Ajouter des photos* (AC6) → `/done` without a saved photo
  replies *Aucune photo à terminer.* and keeps the selection, inviting to send a photo or `/cancel`
  (`done-nothing`) → without any saved photo, *Annuler* and `/cancel` keep today's reply (*Sélection annulée.
  Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.*), the 48 h expiry clears the selection
  without touching any listing, and `/photos` with nothing pending lists the drafts and changes nothing. Only
  adding is offered from the chat.

- **Flow 4 — open mandates (story #853).** In the private chat with the bot, the linked, KYC-verified agent opens
  *Mes mandats* in the bot menu or sends `/mandates` (`/mandates@<bot>`, case-insensitive) → the bot lists **the
  agent's own open mandates** in the linked tenant — the same four statuses as the Partner Central home page's
  mandates in progress (`MandateRules.ACTIVE`: `ASSIGNED`, `PENDING_APPROVAL`, `APPROVED`, `UNDER_OFFER`), Search and
  Listing alike, for rent and for sale, newest first across all open mandates (not the home page's triage order), at
  most five per page → *Mes mandats en cours* carries the total and the page (`12 mandats · page 1 sur 3`) and one
  button per mandate, each labelled with the shared short label of #851 prefixed with `🔑` for a Listing mandate or
  `🔍` for a Search mandate (story #871): `🔑 n° <mandat> · <prix compact> · <prénom du client> · <quartier>` (no
  status; the kind is given by the emoji, not in words), a missing detail omitted with its separator and
  the mandate number always shown, several neighbourhoods shown as the first plus the count of the others (*Bastos
  +2*). Tapping a mandate opens its Partner Central page (`{partnerCentralUrl}/mandates/{id}`); an agent who is not
  signed in signs in first, then lands on that page. More than five open mandates add the page number and *Suivant*
  unless the last page, *Précédent* unless the first; tapping either updates the same message in place (no new
  message) and re-reads the current open mandates, a page that no longer exists showing the current last page.
  Five mandates or fewer show the total only, with no page number or page buttons. No open mandate replies
  *Vous n'avez aucun mandat en cours.* and offers *Ajouter un bien*. Unlinked chats, unverified agents and group
  chats get the `/photos` refusals (the onboarding `unlinked`, `unverified` and `group` states and copy) and show no
  mandate. A tenant without `partnerCentralUrl` gets the dedicated refusal copy (*La liste de vos mandats n'est pas
  disponible dans cette conversation. Consultez vos mandats dans Partner Central.*) and no mandate, while the global
  bot menu still lists *Mes mandats*. Sending `/mandates` during `/add`, `/photos` or `/position` shows the list
  and keeps the action in progress.
- **Audience.** Field agents and agency-attached agents on a phone, in French, often on mobile data: Aïcha
  (agency-attached, registered in Yaoundé, covers Bastos, Biyem-Assi and Nlongkak) onboarding a rental at the
  office and a sale outside her city; the same agent later on site capturing a position, while the listing is
  still in draft adding the photos already on her phone, and between two visits opening her open mandates from the
  chat to jump to one of their Partner Central pages. The owner is not a participant and receives no message.
  The map's core fears (being bypassed, handing an ID to an unknown platform) and the product truth (verification
  is what makes visibility credible) frame the flow; the messaging intake adds the risks below.

| Risk | Where | Design answer |
| --- | --- | --- |
| A long phone conversation is abandoned at the office | Whole onboarding | One short question per bot message, progress in every question (`Étape X sur 8 · …`), optional facts and photos with *Passer*, draft kept 48 h and resumable at the interrupted step (`draft-exists`, `resumed`). |
| Scrolling back, the thread does not show which choice was chosen, or bold looks like the progress line | All onboarding prompts (story #817) | The asking text of every question prompt is bold while the progress/title line and any confirmation, `Reprenons : …` or draft-summary line stay regular; a choice tap edits the bot's question message to append a regular `Réponse : <label>` line and removes its keyboard; typed answers stay the agent's `msg--me` bubble; navigation/utility taps append nothing; `recap-edit-answer-kept` shows the earlier answer kept beside the new one. |
| Key facts are ambiguous, mistyped or hard to type as one free-text line | `facts`, `facts-bathrooms`, `facts-bathrooms-skipped`, `facts-area`, `facts-area-invalid`, `facts-skipped`, `recap-five-plus`, `recap-edit-facts-rooms`, `recap-edit-facts-bathrooms`, `recap-edit-facts-area`, `recap-edited-facts` | Three short optional questions at the same step — rooms from buttons (*1*, *2*, *3*, *4*, *5 et +*, *Passer*), bathrooms from buttons (*1* to *4*, *Passer*), area typed as the value alone in m² (*Passer*) — each asked for every property type and independently skippable; an invalid area is explained in French with an example and re-asked; the recap keeps *Pièces* / *Salles de bain* / *Surface* and shows *Pièces : 5 et +* for the last rooms bucket; *Modifier* → *Informations clés* re-walks the three prompts and *Passer* keeps the existing answer before the updated recap and attestation. |
| Furnishing, water, electricity and access stay empty, so the listing matches badly until completed in Partner Central (story #834) | `facts-furniture`, `amenities-water`, `amenities-water-ticked`, `amenities-water-unticked`, `amenities-water-typed`, `amenities-electricity`, `amenities-electricity-ticked`, `amenities-access`, `amenities-skipped`, `amenities-water-commercial`, `sale-building-no-amenities`, `resumed-amenities`, `recap-amenities-none`, `recap-edit-facts-furniture`, `recap-edit-amenities-water`, `recap-edit-amenities-electricity`, `recap-edit-amenities-access`, `recap-edited-amenities` | Four optional questions inside step 4 (no new step number): *Meublé ?* closes the key facts for a residential property other than land; *Eau*, *Électricité* and *Accès* follow under *Équipements (optionnel)* for every property except a building sold as a whole. Partner Central's labels are reused verbatim. The two several-choice questions tick in place on the same message (`✓ <label>`, a second tap unticks), the last button reads *Passer* until a choice is ticked and *Valider* after, so the agent never gets one message per tap; the recap names each answer and says `Équipements : Non renseignés` when none was given; *Modifier* › *Équipements* reopens them with the current ticks. |
| The client is asked to re-sign something or the agent doubts the rule | `entry`, `recap`/`recap-sale` | The intro says *Votre client n'a rien à signer.*; the attestation sentence is quoted before *Confirmer*; no contract or document is requested. |
| A mis-typed owner e-mail creates a wrong customer | `recap`, `recap-modify`, `recap-edited` | The recap shows every answer as entered, owner *Prénom*, *Nom*, *E-mail*, *Numéro WhatsApp* included; every answer is changeable via *Modifier* before confirming; invalid e-mail is explained and re-asked. |
| The owner's WhatsApp number is typed without its country code, or the agent copies a fixed example that is not from the tenant's country | `owner-whatsapp`, `owner-whatsapp-required`, `owner-whatsapp-invalid`, `owner-whatsapp-other-country`, `owner-whatsapp-other-country-invalid`, `owner-whatsapp-no-example`, `owner-whatsapp-no-example-invalid`, `owner-whatsapp-no-prefix`, `recap-whatsapp-no-prefix`, `recap-edit-owner-firstname`, `recap-edit-owner-lastname`, `recap-edit-owner-email`, `recap-edit-owner-whatsapp`, `recap-edited-owner` | The question and the refusal carry the tenant country's mobile example **without** its country code (`6 71 23 45 67` for the Cameroonian sample tenant, `70 123 45 67` for the Senegalese variant; the example is omitted when the tenant country has no mobile example); a number typed without its `+<country-code>` prefix is prefixed with the tenant's calling code, read in the tenant's country, stored E.164 and always advances (photo prompt, or *Réponse mise à jour.* in the owner edit); a `+`-prefixed number is accepted as given; the recap shows the stored number in international format and a blank answer keeps the required-field message. |
| The owner WhatsApp example is rendered as a tappable phone/call link and the agent calls it by accident | `owner-whatsapp`, `owner-whatsapp-required`, `owner-whatsapp-invalid`, `owner-whatsapp-other-country`, `owner-whatsapp-other-country-invalid`, `owner-whatsapp-no-prefix`, `recap-whatsapp-no-prefix`, `recap-edit-owner-whatsapp`, `recap-edited-owner` | The example is plain text inside the bot bubble — never an `<a href="tel:…">` link; in production the server inserts invisible word-joiner characters (U+2060) inside the example digit groups so Telegram does not auto-detect a phone number, while the visible text stays exactly the national copy (`6 71 23 45 67`, `70 123 45 67`); a number without its country code is now prefixed and accepted, so the conversation does not stall at the question. |
| A price is typed without or with a currency, or in another currency | `rent-no-currency`, `rent-foreign-currency`, `sale-price-no-currency`, `rent-invalid` | Currency is optional: *150 000*, *150 000 FCFA* and *150K FCFA* (and *45 000 000*, *45 000 000 FCFA*, *45M FCFA* for a sale) are accepted and stored in the tenant's currency; another currency (*150 000 EUR*) gets a French error and retry; invalid input is explained. |
| The availability choice is unclear or resolves to the wrong day | `availability`, `availability-now`, `availability-one-month`, `availability-three-months`, `availability-other`, `availability-other-date`, `availability-bad-format`, `availability-out-of-range` | *Maintenant*, *1 mois* and *3 mois* resolve to exact dates in the tenant's time zone (18 déc. 2026, 18 janv. 2027, 18 mars 2027), *Autre date* takes JJ/MM/AAAA and validates today..12 months; the bot states the resolved date and the recap shows it. |
| A sale price is unreadable, typed in another currency or below the Partner Central floor | `sale-price-invalid`, `sale-price-foreign-currency`, `sale-price-below-minimum`, `recap-edit-sale-price`, `recap-edited-sale` | Each refusal is a French sentence naming what to send and re-asks without storing (*Indiquez un prix de vente en chiffres, par exemple 45M FCFA.*, *Indiquez le montant en FCFA, ou sans devise.*, *Indiquez un prix d'au moins 1M FCFA.*); the edit re-asks with the current price and shows the updated recap before *Confirmer*. |
| The wrong transaction was chosen, or the transaction changes before confirmation | `recap-change-transaction`, `recap-to-location`, `recap-to-location-recap`, `recap-to-sale`, `recap-to-sale-recap` | *Modifier* → *Transaction* re-asks *Location ou vente ?*; the shared answers (type, city, neighbourhood, key facts, owner, photos) stay and the updated recap shows them; the non-applicable terms are cleared and the chosen branch's questions are asked again (sale price for Vente; rent, deposit, advance, lease term and availability for Location); nothing is created before *Confirmer*. |
| A failed confirmation leaves a partial record | `confirm-failed` | *L'enregistrement a échoué. Rien n'a été créé ; vos réponses sont conservées.* with *Réessayer* keeping the draft and *Annuler*. |
| The draft disappears silently or cannot be restarted | `draft-exists`, `draft-discarded`, `cancelled`, `done-draft`, `done-nothing`, `expired` | *Reprendre* / *Recommencer* (consequence stated), `/cancel` names what was discarded and how to restart, `/done` deletes nothing and keeps the draft (reminding to finish the current step or send `/cancel`), expiry uses the PRD sentence and offers *Ajouter un bien*. |
| Client data reaches a group, or an unlinked/unverified chat creates a draft | `group`, `unlinked`, `unverified` | Group refused and pointed to a private chat with the bot; unlinked gets the linking steps; unverified gets the Partner Central KYC link; none starts a draft or names an owner. |
| The city or neighbourhood is wrong or outside tenant reference data | `city`, `city-list`, `neighbourhood`, `neighbourhood-other`, `neighbourhood-search`, `neighbourhood-other-city`, `neighbourhood-invalid`, `city-no-match`, `neighbourhood-no-match` | Buttons and search from the tenant's reference data only; registered city preselected; covered neighbourhoods first with an explicit *Autre quartier* path to the rest of the city; a free-form answer is re-explained and re-asked; no match says so and asks for another name. |
| A stray pin lands on the wrong listing | `position.html`: `entry`, `entry-partial`, `one-listing`, `pin-request`, `pin-request-similar`, `pin-request-replace`, `unsolicited-pin`, `cancelled`, `done-nothing`, `expired` | A pin attaches only to a listing explicitly chosen in the same chat; the short choice label starts with `🔑` (story #871) and names the mandate number, compact price, owner's first name and neighbourhood, the tapped echo repeats it, and the pin request or replacement notice names the chosen property in full with its position status; an unsolicited pin attaches to nothing and explains how to capture; `/done` with no photo saved keeps the pending capture and replies *Aucune photo à terminer.*; cancel/expiry says no position was changed. |
| Similar properties in the same neighbourhood are confused | `entry`, `entry-partial`, `pin-request-similar`, `saved-similar`, `pin-request`, `saved` | Every choice button shows `🔑` (story #871) and the four short differentiators — mandate number, compact price, owner's first name and neighbourhood — so the two similar Bastos apartments (mandats 203 and 208) are distinct choices; the pin request and confirmation keep the full identity (type, neighbourhood, *mandat n°*, owner's full name, compact price) and the position status, and name the exact mandate, owner and price chosen. |
| Positioned draft listings are missing from the selection or cannot be corrected | Stale or uncorrectable position | All draft listings are listed, positioned ones shown *position enregistrée* and selectable to replace the position; the empty message appears only when the agent has no draft listing at all. |
| An old position stays after moving the pin | `pin-request-replace`, `replaced` | A positioned listing stays offered; choosing it warns that the new position replaces the recorded one; the confirmation names the listing. |
| A position outside the neighbourhood is silently refused | `saved-outside` | Kept as sent and confirmed; the bot says it is outside the neighbourhood and will be flagged at verification. |
| A failed position save loses the choice | `save-failed` | The selection stays pending; the bot explains and asks to send the position again; *Annuler* is available. |
| The channel does not support pins | `unsupported`, `unsupported-menu` | The menu omits *Capturer la position d'un bien*; `/position` answers with the PRD sentence and points to Partner Central; the fallback GPS section is always available. |
| Coordinates or owner data leak publicly | All states | Exact coordinates appear only in the agent's own chat (synthetic samples) and in Partner Central (agent and admin only); no public page, no owner message, no identity document requested; the group sample shows no data. |
| A photo attaches to the wrong or an unselected listing | `photos.html`: `entry`, `entry-partial`, `one-listing`, `prompt`, `prompt-similar`, `added`, `count` | Every choice button starts with `🔑` (story #871) and carries the four short differentiators — *n° du mandat · prix compact · prénom du propriétaire · quartier* — so two Bastos apartments (203 at 2 photos / 20, 208 at 0 photo / 20) fit a phone width without being cut; a missing detail is omitted with its separator (`entry-partial`), the mandate number always shown; the tapped echo repeats that short label; the bot's request, acknowledgements and cap notice repeat the chosen listing in full with its count; a photo without a chosen listing attaches to nothing (`unsolicited-photo`). |
| A photo slips onto a listing that has left draft or is already at 20 photos | `photos.html`: `limit-selected`, `limit-reached`, `limit-refused`, `limit-refused-album`, `limit-selected-refused`, `left-draft` | Choosing a listing at 20 photos with no photo saved yet explains the cap at once with *Ouvrir Partner Central* and *Annuler* (AC4); the 20th photo is counted, then the cap notice points to Partner Central with no further photo request and shows *Terminer*; a photo sent at the cap updates the batch acknowledgement in place (or the cap notice as the first acknowledgement when the batch accepted none) with *1 photo non enregistrée : limite de 20 photos atteinte.* / *N photos non enregistrées : limite de 20 photos atteinte.*, one message per batch, keeping *Ouvrir Partner Central* and *Terminer*; a later photo refused at the cap keeps *Terminer* (AC5); a photo sent after the listing left draft is refused, the selection cleared and `/photos` offered. |
| The mandate ends between the choice and the send, so a photo or a position lands on a property the agent no longer represents, or a false reason ("left draft", "expired") sends the agent looking for the wrong cause (story #869) | `photos.html`: `mandate-ended`; `position.html`: `mandate-ended` | The reply gives the real reason first, naming the listing in full, then says what was sent was not saved; the selection is cleared and one button reopens the chooser. |
| An invalid file or a failed save loses the choice or the photos already there | `photos.html`: `invalid`, `invalid-after-saved`, `save-failed`, `save-failed-after-saved`, `added`, `count` | The refusal names what to send (*Photo refusée : envoyez une image de 5 Mo au plus.*), the selection stays bound and the cancel-slot button follows the selection: *Annuler* before any saved photo, *Terminer* after one (AC4, AC5); a failed save says the photo was not recorded and asks to resend, with the same button rule; each accepted photo names the listing and the updated total (*3 photos sur 20 enregistrées*), one message per album updated in place. |
| The agent does not know which action adds photos, or sends a photo at another step | `photos.html`: `unsolicited-photo`, `menu`, `finished` | A photo with no chosen listing and no onboarding photo step attaches to nothing and replies with *Ajouter des photos*, which opens the chooser — including a photo sent after finishing (AC6); the bot menu lists *Ajouter un bien* (`/add`), *Annuler l'ajout d'un bien* (`/cancel`), *Ajouter des photos* (`/photos`), *Capturer la position d'un bien* (`/position`, where pins exist) and *Mes mandats* (`/mandates`) in that order, with French descriptions (PRD decisions 22–23). |
| The agent expects to delete, reorder or pick a cover photo from the chat | All photos states | Only adding photos and ending the selection (*Annuler* or *Terminer*) are offered; no remove, reorder or cover action appears; the cap notice points to Partner Central for anything more (AC10). |
| After a photo is saved, *Annuler* reads as "undo the photos", the old reply says nothing changed, and the line contradicts the button (story #852) | `photos.html`: `added`, `count`, `limit-reached`, `limit-refused`, `limit-refused-album`, `finished`, `finished-many`, `finished-annuler`, `finished-done`, `finished-earlier-annuler`, `finished-cap`, `finished-cap-similar` | Once at least one photo is saved the button reads *Terminer*, the line says *Envoyez d'autres photos, ou touchez Terminer.* below 20 photos, and ending the selection (*Terminer*, `/done`, `/cancel` or an earlier *Annuler*) replies *Photo ajoutée à [bien].* / *N photos ajoutées à [bien].* with *Ouvrir Partner Central* — the photos accepted since the choice (18 for 203 at the cap, 20 for 208), kept on the listing; without a saved photo the button stays *Annuler*, `/done` replies *Aucune photo à terminer.* keeping the selection (`done-nothing`), and `cancelled` keeps today's reply (AC2, AC3, AC4). |
| Command names mix French and English, an old French command is typed, or `/done` is sent with nothing to finish (story #854) | All four screens: `menu`, `entry`, `cancelled`, `finished-annuler`, `finished-done`, `done-nothing`, `done-draft`, `mid-action`, `unlinked`, `unverified`, `group` | The bot menu lists *Ajouter un bien* `/add`, *Annuler l'ajout d'un bien* `/cancel`, *Ajouter des photos* `/photos`, *Capturer la position d'un bien* `/position` and *Mes mandats* `/mandates` in that order with French descriptions (PRD decision 22 adds the `/cancel` entry right after `/add`); `/done` is typed only, with no menu entry; every bot message names the English command (*Envoyez /add ou Ajouter un bien pour recommencer.*, *Envoyez /cancel pour effacer.*); `/done` after a saved photo finishes like *Terminer* and keeps the photos (`finished-done`); `/done` with nothing to finish deletes nothing and replies *Aucune photo à terminer.* with the contextual next step (`done-nothing`, `done-draft`); the previous French commands stay accepted, unlisted, as aliases of `/add` and `/cancel` (assumption 19); `<command>@<bot>` and any letter case are recognized by the server (AC4). |
| The agent cannot find a mandate from the chat or scrolls back to an old message (story #853) | `mandates.html`: `menu`, `list`, `page-2`, `page-3`, `few` | *Mes mandats* in the global bot menu and `/mandates` list the agent's own open mandates — Search and Listing, rent and sale — newest first, five per page; each choice button carries the mandate number, compact price, customer first name and neighbourhood (the #851 short label prefixed with `🔑` for a Listing mandate or `🔍` for a Search mandate, story #871, so the two kinds are told apart at a glance; no status, no kind in words); *Suivant* / *Précédent* update the same message in place; tapping a mandate opens its Partner Central page `{partnerCentralUrl}/mandates/{id}`; five or fewer show the total only, with no page number or page buttons. |
| A displayed page is stale because mandates changed since the list was shown | `mandates.html`: `page-clamped` | Every page tap re-reads the current open mandates; a page that no longer exists shows the current last page with the updated total (*6 mandats · page 2 sur 2*). |
| The list is empty, partial or unavailable, or looks like a dead end | `mandates.html`: `empty`, `no-partner-central`, `partial` | No open mandate replies *Vous n'avez aucun mandat en cours.* with *Ajouter un bien*; a tenant without `partnerCentralUrl` gets the dedicated refusal copy and no mandate, while the global bot menu still lists *Mes mandats*; a missing customer first name, price or neighbourhood is omitted with its separator and the mandate number always stays; several neighbourhoods read *Bastos +2*. |
| `/mandates` interrupts an action in progress or arrives from an unlinked, unverified or group chat | `mandates.html`: `mid-action`; onboarding `unlinked`, `unverified`, `group` | The list is shown as a new message while the pending question stays above and the draft or selection is kept; access refusals reuse the `/photos` copy and show no mandate. |

## UX-2 — States covered

Every state below is a `data-screen-state` block on the named page; the hub and the state index link each one.

| Screen | Default / success | Empty | Error / denied | Partial / interrupted | Narrow (390 px) |
| --- | --- | --- | --- | --- | --- |
| **Onboarding entry and access** (`onboarding.html`) | `menu`, `entry` (default: menu command `/add`, intro, step 1 *Location / Vente*), `draft-discarded` (restart after discarding) | — | `unlinked` (link instructions), `unverified` (KYC link), `group` (private chat requested), `expired` (draft expired copy + restart) | `draft-exists` (resume or discard), `resumed` (interrupted step 4), `unavailable` (service unavailable, answer kept) | One column, phone full width, flow switch hidden from the header, state index below the phone |
| **Bien et localisation** | `type`, `type-more`, `city` (Yaoundé preselected), `city-list`, `neighbourhood` (Bastos, Biyem-Assi, Nlongkak first), `neighbourhood-other` (81 Yaoundé neighbourhoods), `neighbourhood-search` (« ek »), `neighbourhood-other-city` (Douala, 117 neighbourhoods) | `city-no-match`, `neighbourhood-no-match`, `neighbourhood-invalid` (free-form answer re-asked) | — | — | Pills stack full width; long lists and search instructions wrap |
| **Key facts, price and terms** | `facts` (rooms prompt: *1*, *2*, *3*, *4*, *5 et +*, *Passer*), `facts-bathrooms` (after *3*), `facts-bathrooms-skipped` (after *Passer* on rooms), `facts-area` (after *3*, *2*), `facts-area-bathrooms-skipped` (after *3*, *Passer*), `facts-area-skipped` (after *Passer*, *Passer*), `rent` (typed *120* shown), `rent-no-currency` (amount *150 000* accepted without currency), `deposit`, `advance` (months, no currency), `lease-term`, `availability` (choices *Maintenant*, *1 mois*, *3 mois*, *Autre date*), `availability-now`, `availability-one-month`, `availability-three-months` (resolved dates shown), `availability-other`, `availability-other-date` (*15/01/2027* → *15 janv. 2027*), `sale-price`, `sale-price-no-currency` (*45 000 000* accepted without currency) | — | `facts-area-invalid` (*100 mètres* → *Indiquez une surface en m², par exemple 120.*), `rent-invalid`, `rent-foreign-currency` (*150 000 EUR* refused, *Indiquez le montant en FCFA, ou sans devise.*), `sale-price-invalid` (*45 millions* → *Indiquez un prix de vente en chiffres, par exemple 45M FCFA.*), `sale-price-foreign-currency` (*45 000 000 EUR* → *Indiquez le montant en FCFA, ou sans devise.*), `sale-price-below-minimum` (*900 000* → *Indiquez un prix d'au moins 1M FCFA.*), `availability-bad-format` (*15 janvier* → *Indiquez une date au format JJ/MM/AAAA, par exemple 15/01/2027.*), `availability-out-of-range` (*15/01/2028* → *Choisissez une date entre aujourd'hui et dans 12 mois.*), `invalid-required` (*Ce champ est obligatoire.*), `unavailable` | `facts-skipped` (last *Passer* on area → rent prompt; the *Passer* chain `facts` → `facts-bathrooms-skipped` → `facts-area-skipped` → `facts-skipped` walks all three questions, then *Meublé ?* and the *Eau* prompt; `amenities-skipped` passes the three amenity questions → rent prompt). Story #834: `facts-furniture` (*Meublé*, *Non meublé*, *Passer*), `amenities-water` (nothing ticked, *Passer*), `amenities-water-ticked` (two ticked, *Valider*, same message), `amenities-water-unticked` (second tap on *Forage*), `amenities-electricity`, `amenities-electricity-ticked`, `amenities-access` (single choice → rent), `amenities-water-commercial` (Bureau: area → *Eau*, no *Meublé ?*), `sale-building-no-amenities` (*Immeuble entier* sale: area → sale price), `amenities-water-typed` (typed text → refusal and the same question re-asked, ticks kept, nothing stored), `resumed-amenities` (draft resumed at *Eau* with its ticks) | Full-width pills and text answers, no overflow; toggle keyboards keep one pill per row, the longest labels (*Piste accessible à pied seulement*, *Compteur électrique individuel*) wrap to two lines inside the pill at 390 px |
| **Owner and photos** | `owner-firstname`, `owner-lastname`, `owner-email`, `owner-whatsapp` (CM tenant national example `6 71 23 45 67`, plain text, no country code), `owner-whatsapp-other-country` (SN tenant, national example `70 123 45 67`), `owner-whatsapp-no-example` (question without example), `owner-whatsapp-no-prefix` (`6 90 00 00 42` typed without prefix, photo prompt next), `photos` (`+237 6 90 00 00 42` typed with its prefix, accepted as given → photo prompt, AC4), `photos-skipped`, `photos-attached` (2 placeholder photos), `photos-limit` (20 reached) | — | `owner-email-invalid`, `owner-whatsapp-required` (blank answer, required message), `owner-whatsapp-invalid` (`abc` → refusal naming the CM national example, draft stays on the question), `owner-whatsapp-other-country-invalid` (`70 12` → refusal naming the SN national example), `owner-whatsapp-no-example-invalid` (refusal without example), `photos-invalid` (PDF refused, retry or *Passer*) | `photos-skipped`, `photos-attached`, `photos-limit` | Two-photo grid and single photo fit the bubble; file name never wraps mid-word; long WhatsApp questions and refusals wrap inside the bubble; the national example stays on one line inside a bubble (`&nbsp;` between groups) |
| **Recap, confirmation, handoff** | `recap` (all answers + owner details + attestation), `recap-five-plus` (same rental with *Pièces : 5 et +*, *Salles de bain : 2*, *Surface : 120 m²*), `recap-whatsapp-no-prefix` (rental with `6 90 00 00 42` typed without prefix, photos skipped, recap *Numéro WhatsApp : +237 6 90 00 00 42*), `recap-edited` (*Modifier* → *Loyer*, `Réponse : Loyer`, typed 165K FCFA, *Loyer mis à jour.*, recap), `recap-edited-owner` (*Modifier* → *Propriétaire*, typed `6 90 00 00 43`, *Réponse mise à jour.*, recap *Numéro WhatsApp : +237 6 90 00 00 43*), `recap-sale` (Vente, key facts skipped, no photos, outside registered city), `recap-edited-sale` (sale price changed to 50M FCFA, same sale recap + attestation), `recap-to-location-recap` (Vente → Location: shared answers kept, rental terms shown), `recap-to-sale-recap` (Location → Vente: shared answers kept, *Prix de vente : 45M FCFA*), `handoff` (Location), `handoff-sale` (Vente) | `recap-sale` / `recap-edited-sale` with *Non renseignées* / *Aucune* for skipped optional answers; `recap-whatsapp-no-prefix` with *Photos : Aucune* | `confirm-failed` (nothing created, retry kept) | `recap-modify` (Location: every answer reachable; *Informations clés* opens `recap-edit-facts-rooms`, *Propriétaire* opens `recap-edit-owner-firstname`), `recap-edit-facts-rooms` (*Informations clés* → *Combien de pièces ?*, *Passer*), `recap-edit-facts-bathrooms` (*Passer* keeps 3 pièces, *Passer* to surface), `recap-edit-facts-area` (*Passer* keeps 2 salles de bain, typed *130*), `recap-edited-facts` (*Informations clés mises à jour.*, recap *Pièces : 3*, *Salles de bain : 2*, *Surface : 130 m²* + attestation and *Confirmer* / *Modifier* / *Annuler*), `recap-edit-owner-firstname` (*Propriétaire* → *Prénom du propriétaire :*), `recap-edit-owner-lastname` (typed *Étienne* → *Nom du propriétaire :*), `recap-edit-owner-email` (typed *Nkoulou* → *E-mail du propriétaire :*), `recap-edit-owner-whatsapp` (typed e-mail → the same tenant-aware WhatsApp question), `recap-modify-sale` (Vente picker: *Transaction*, *Type de bien*, *Ville*, *Quartier*, *Informations clés*, *Prix de vente*, *Propriétaire*, *Photos*, *Retour au récapitulatif* — no rental entries), `recap-edit-sale-price` (*Nouveau prix de vente ? Actuel : 45M FCFA*), `recap-change-transaction` (*Location ou vente ?*), `recap-to-location` (Vente → Location: rent prompt, then the existing `deposit`, `advance`, `lease-term`, `availability` questions), `recap-to-sale` (Location → Vente: sale price prompt), `recap-edit-answer-kept` (*Modifier* → *Transaction*: the earlier `Location ou vente ?` keeps `Réponse : Location`, the picker records `Réponse : Transaction`, the new `Location ou vente ?` records `Réponse : Vente`, then the sale price prompt — AC4). Story #834: every recap shows `Meublé : …`, `Eau : …`, `Électricité : …`, `Accès : …` after the key facts, or `Équipements : Non renseignés` (`recap-amenities-none`, `recap-sale` and its Maison siblings); `recap-modify` / `recap-modify-sale` add *Équipements* after *Informations clés*; `recap-edit-facts-furniture` (area typed `130` → *Meublé ?*, *Passer* keeps *Non meublé* in `recap-edited-facts`), `recap-edit-amenities-water` (current ticks + *Valider*), `recap-edit-amenities-electricity`, `recap-edit-amenities-access`, `recap-edited-amenities` (*Équipements mis à jour.* + recap with *Accès : Piste accessible en voiture*) | Keypad 2 columns at 390 px; recap values wrap inside the bubble; bold questions and `Réponse : <label>` lines wrap inside the bubble |
| **Cancel, expiry, `/done` without photos** | `cancelled` (`/cancel`, menu entry or typed, mid-flow: discarded summary + restart, `/add` guidance), `cancel-idle` (`/cancel` with nothing in progress: *Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.* + *Ajouter un bien*, shared by every screen's menu entry), `done-draft` (`/done` during a draft: *Aucune photo à terminer.* + finish the current step or `/cancel`, draft kept) | — | `expired` (48 h), `done-nothing` (`/done` with nothing in progress: *Aucune photo à terminer.* + `/add` or `/photos`) | — | — |
| **Position — entry and selection** (`position.html`) | `menu` (five commands; the pin-less `unsupported-menu` lists four without `/position`), `entry` (default: all draft listings — three samples like two similar Bastos apartments plus the Bonapriso house, each choice button with the short label *🔑 n° 203 · 150K · Étienne · Bastos*, *🔑 n° 208 · 175K · Chantal · Bastos*, *🔑 n° 197 · 45M · Mireille · Bonapriso* — story #851), `one-listing` (sole draft 203 offered directly with the same short label; its message body keeps the full identity and *position non enregistrée*), `pin-request-similar` (the second Bastos apartment chosen, mandat n° 208: tapped echo *🔑 n° 208 · 175K · Chantal · Bastos*) | `no-eligible` (no draft listing at all: PRD copy + Partner Central link) | `unsupported`, `unsupported-menu` (channel without pins: command explains, action omitted) | `pin-request` / `pin-request-similar` / `pin-request-replace` (selection pending); `entry-partial` (representative partial listings: owner's first name, price or neighbourhood missing, each omitted with its separator — *🔑 n° 203 · 150K · Bastos*, *🔑 n° 204 · Étienne · Bastos*, *🔑 n° 205 · 150K · Étienne*; mandate number always shown) | Every short label is fully visible at 390 px inside the pill, one or two lines, never cut or clipped; the full identity and position status stay readable in the bot's message at 390 px (words, no colour-only cue) |
| **Position — capture and outcomes** | `pin-request`, `pin-request-similar`, `pin-request-replace` (tap echoes use the short label; the bot's request/replacement notice keeps the full identity and status), `saved` (exact PRD confirmation for mandat n° 203), `saved-similar` (mandat n° 208), `saved-outside` (kept as sent, flagged at verification), `replaced` | — | `unsolicited-pin` (attaches to nothing), `save-failed` (resend to retry), `cancelled` (`/cancel`, menu entry or typed), `done-nothing` (`/done` with no photo saved: *Aucune photo à terminer.* + send the pin or `/cancel`, capture kept), `mandate-ended` (story #869: 203's mandate ended after the choice: position not saved, selection cleared, *Capturer la position d'un bien*), `expired` | `cancelled` / `expired` state that no position changed | Pin bubble 14.5 rem capped at 100%; coordinates readable |
| **Photo upload entry** (`photos.html`) | `menu` (five commands: *Ajouter un bien* `/add`, *Annuler l'ajout d'un bien* `/cancel`, *Ajouter des photos* `/photos`, *Capturer la position d'un bien* `/position`, *Mes mandats* `/mandates`), `entry` (default: all draft listings in ascending id order — three samples like two similar Bastos apartments plus the Bonapriso house, each choice button with the short label *🔑 n° 197 · 45M · Mireille · Bonapriso*, *🔑 n° 203 · 150K · Étienne · Bastos*, *🔑 n° 208 · 175K · Chantal · Bastos* — story #851), `one-listing` (sole draft 203 offered directly with the same short label; its message body keeps the full identity and `(2 photos / 20)`), `prompt` (203 chosen: tapped echo *🔑 n° 203 · 150K · Étienne · Bastos*, request naming 203 in full with `(2 photos / 20)` and *Annuler*), `prompt-similar` (208 chosen: tapped echo *🔑 n° 208 · 175K · Chantal · Bastos*, request naming 208 in full with `(0 photo / 20)` and *Annuler*) — the chooser and the request keep *Annuler* until a photo is saved (AC4) | `no-eligible` (no draft listing at all: copy + *Ouvrir Partner Central*) | — (access denied reuses the onboarding `unlinked`, `unverified`, `group` states and copy, as `position.html` does) | `prompt`, `prompt-similar` (selection pending); `entry-partial` (representative partial listings: owner's first name, price or neighbourhood missing, each omitted with its separator — *🔑 n° 203 · 150K · Bastos*, *🔑 n° 204 · Étienne · Bastos*, *🔑 n° 205 · 150K · Étienne*; mandate number always shown) | Every short label is fully visible at 390 px inside the shipped pill, one or two lines, never cut or clipped; the full identity and photo count stay readable in the bot's message at 390 px (words, no colour-only cue) |
| **Photo upload** (`photos.html`) | `added` (1 photo → *Photo ajoutée à [full identity]* + *3 photos sur 20 enregistrées. Envoyez d'autres photos, ou touchez Terminer.* + *Terminer*), `count` (album of 2 photos, one acknowledgement updated in place → *4 photos sur 20 enregistrées. Envoyez d'autres photos, ou touchez Terminer.* + *Terminer*), `limit-selected` (listing 197 already at 20 photos, no photo saved: tapped echo *🔑 n° 197 · 45M · Mireille · Bonapriso*, cap notice naming 197 in full + *Ouvrir Partner Central* + *Annuler*, AC4), `limit-reached` (20th photo on 203 counted, cap notice naming 203 in full + *Ouvrir Partner Central* + *Terminer*), `limit-refused` (one more photo on 203 at 20 updates the acknowledgement in place with *1 photo non enregistrée : limite de 20 photos atteinte.* + *Terminer*), `limit-refused-album` (25 photos on 208: one message ending *5 photos non enregistrées : limite de 20 photos atteinte.* + *Terminer*), `limit-selected-refused` (listing 197 already at 20, no accepted photo: one new message, cap notice + *2 photos non enregistrées : limite de 20 photos atteinte.* + *Annuler*) | — | `invalid` (PDF refused before any saved photo, selection kept, retry, *Annuler*), `invalid-after-saved` (one photo saved then PDF refused: *Terminer* on both messages), `unsolicited-photo` (attaches to nothing, *Ajouter des photos* button; also today's guidance after finishing, AC6), `left-draft` (listing 203 no longer draft: refused naming it in full, selection cleared, *Ajouter des photos*), `mandate-ended` (story #869: 203's mandate ended after the choice: photo not saved, selection cleared, *Ajouter des photos*), `save-failed` (resend to retry before any saved photo, *Annuler*), `save-failed-after-saved` (one photo saved then the next save fails: *Terminer*), `cancelled` (`/cancel`, no photo saved: *Sélection annulée. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.*), `done-nothing` (`/done` with no saved photo: *Aucune photo à terminer. Envoyez une photo du bien, ou /cancel pour annuler la sélection.*, selection kept), `expired` | `added`, `count`, `invalid-after-saved`, `save-failed-after-saved`, `limit-reached` (selection still bound for the next image); `limit-refused`, `limit-refused-album`, `limit-selected-refused` (tap echoes use the short label, bot replies stay full); `finished` (tapped *Terminer* after 1 photo: acknowledgement message without keyboard, reply *Photo ajoutée à [bien].* + *Ouvrir Partner Central*), `finished-many` (after 2 photos: *2 photos ajoutées à [bien].*), `finished-done` (`/done` after 1 saved photo: same finish reply as *Terminer*), `finished-annuler` (`/cancel` after 1 saved photo), `finished-earlier-annuler` (tapped an earlier *Annuler*), `finished-cap` (18 photos accepted since 203's 2 existing photos: *18 photos ajoutées à [bien].*), `finished-cap-similar` (208 from 0 to 20: *20 photos ajoutées à [bien].*) | Photo album (single 11 rem, pair in the 14.5 rem bubble) fits the column; the long listing identity and count sentences wrap inside the bubble; errors and status in words; the finish reply and its *Ouvrir Partner Central* pill fit the 390 px column |

| **Open mandates** (`mandates.html`, story #853) | `menu` (bot menu sheet with the five commands, *Annuler l'ajout d'un bien* `/cancel` second and *Mes mandats* / `/mandates` last), `list` (default: `/mandates`, *12 mandats · page 1 sur 3*, five short-label buttons, `🔑` Listing or `🔍` Search, *Suivant*), `page-2` (*12 mandats · page 2 sur 3*, *Précédent* and *Suivant*, same message updated in place), `page-3` (*12 mandats · page 3 sur 3*, two rows, *Précédent* only), `page-clamped` (*6 mandats · page 2 sur 2* after a stale page request, one row, static *Précédent*), `few` (*5 mandats*, total only, no page number or page buttons) | `empty` (no open mandate: *Vous n'avez aucun mandat en cours.* + *Ajouter un bien*) | `no-partner-central` (tenant without `partnerCentralUrl`: dedicated refusal copy, no mandate, the global bot menu still lists *Mes mandats*); access denied reuses the onboarding `unlinked`, `unverified`, `group` states and `/photos` copy | `partial` (representative partial rows: missing customer first name, price or neighbourhood omitted with its separator; several neighbourhoods *Bastos +2*; mandate number always shown), `mid-action` (list displayed during `/add`, the pending question kept above) | Every `🔑` / `🔍` label stays fully visible at 390 px inside the pill on one or two lines; *Précédent* and *Suivant* share one row; the aside note names the Partner Central target `{partnerCentralUrl}/mandates/{id}` |

**Not shown, with reason.** *Loading*: the bot is a text channel — Telegram renders the sending/delivery marks and the
typing indicator, and Ndopify renders no async section or skeleton; there is no loading view to design (the service
error that follows a failed save is `unavailable` / `save-failed`). *Other channels (WhatsApp, Messenger UI)*:
only the two channel-neutral fallback samples (`unsupported`, `unsupported-menu`) are shown, because the core
conversation is text, pill buttons, links and images; no channel-specific flow is redesigned. *Public or customer
view*: none exists for this feature (owner is not a participant, exact coordinates are never public). *Identity
documents*: none is collected or shown (PRIV-2). *Loading/disabled keyboard*: Telegram disables a tapped inline
button itself; no product disabled state is drawn. *Empty, loading and denied for the WhatsApp delta (story #793)*:
no new state — the WhatsApp prompt is a text question with no list or empty view (a first-time tenant country does
not create an empty state), the bot renders no skeleton or spinner while a typed answer is read, and access denial
(`unlinked`, `unverified`, `group`) is unchanged from the access states above; the new variants are the tenant-country
examples (`owner-whatsapp-other-country`, `owner-whatsapp-no-example`) and their refusals. *Empty, loading and denied
for the WhatsApp national-example delta (story #818):* no new state — the copy-only delta reuses the existing WhatsApp
states (`AC4`'s `+`-prefixed accepted number is the existing `photos` state's typed `+237 6 90 00 00 42` → photo
prompt; the sale owner questions share the same owner-whatsapp bubbles and `recap-sale` keeps the international
format; the Senegalese stored number follows the same recap convention as `recap-whatsapp-no-prefix`; an invalid
answer during the owner edit reuses `owner-whatsapp-invalid`'s refusal on `recap-edit-owner-whatsapp`), and the
prompt has no empty, loading or denied variant beyond the states above. *Empty, loading and denied for the
bold-question / chosen-answer delta (story #817):* no new empty, loading or denied state — the delta changes the
weight of the asking text and, for a choice tap, the content of the bot's question message (`Réponse : <label>`
appended, keyboard removed); the existing states cover the default, error, partial, denied and interrupted views,
and `recap-edit-answer-kept` is the single new representative state (the earlier answer kept beside the new one,
AC4). The server slice's category prompt (*Résidentiel* / *Commercial*) follows the same rule but is not drawn
separately: this approved full-design prototype predates the category-first slice and shows the property-type
prompt (`type`, `type-more`). *Empty, loading and denied for the photo-upload delta (story #841):* the empty state is
`no-eligible` (no draft listing at all); *loading* is not drawn — the bot is a text channel with Telegram delivery
marks and no skeleton; access denial is not redrawn — `/photos` reuses the onboarding `unlinked`, `unverified`,
`group` states and copy unchanged, with no new copy; a channel without pin support still carries `/photos` (AC1),
shown by the updated `position.html` `unsupported-menu` (*Ajouter un bien* and *Ajouter des photos* only). *Empty, loading and denied for the short-label delta (story #851):* no new empty, loading,
error or denied state — the delta shortens the chooser button label on both `/photos` and `/position` and adds one
representative `entry-partial` state per chooser (`photos.html` and `position.html`) for missing owner first name,
price and neighbourhood (AC4); `entry` is the default, `no-eligible` the empty state, access denial unchanged. The
regular-weight chooser label (`btn--choice`) is a prototype-only view of the label as plain text (AC8): Telegram's
Bot API has no font-weight control and its client draws inline button text in its own weight, so production keeps
the text plain and relies on the shorter label for the gain. *Empty, loading and denied for the Terminer delta
(story #852):* no new empty, loading or denied state — the delta changes the cancel-slot button of the
acknowledgement and of every refusal after at least one saved photo from *Annuler* to *Terminer*, the acknowledgement
line below 20 photos, and adds the finish replies; the empty state stays `no-eligible`, access denial (`unlinked`,
`unverified`, `group`) is unchanged, and a photo sent after finishing reuses `unsolicited-photo`; `cancelled` remains
the no-photo `/cancel` reply.
 *Empty, loading and denied for the English-command / `/done` delta (story #854):* no new empty, loading or denied
state — access denial (`unlinked`, `unverified`, `group`) is unchanged and reused for `/add`, `/cancel` and `/done`
(AC4), the `<command>@<bot>` form and any letter case are server parsing with no UI state, and the menu showed no
entry for `/cancel` or `/done` (it listed `/add`, `/photos`, `/position` and `/mandates`, last — the `/cancel`
exclusion is reversed by PRD decision 22, see the cancel-menu delta below; `/done` stays typed only); the delta renames the typed commands in copy and the menu, renames the `/cancel` bubbles and captions of `cancelled` and
`finished-annuler`, and adds the representative `/done` states: `finished-done` (`/done` after a saved photo: the
finish reply), `done-nothing` on `photos.html` (selection kept) and `position.html` (capture kept), `done-draft` and
`done-nothing` on `onboarding.html`; the previous French commands stay accepted as unlisted aliases and are not
drawn (assumption 19).
 *Empty,
loading and denied for the mandates-list delta (story #853):* the empty state is `empty` (no open mandate); the
dedicated refusal of a tenant without `partnerCentralUrl` is `no-partner-central`; *loading* is not drawn — the bot
is a text channel with Telegram delivery marks and no skeleton; access denial is not redrawn — `/mandates` reuses
the onboarding `unlinked`, `unverified`, `group` states and copy, as `/photos` does, with no new copy; a list read
failure has no specified copy and no state; an action in progress is represented by `mid-action`.
*Empty, loading and denied for the ended-mandate delta (story #869):* no new empty, loading or denied state — an agent
whose draft listings are all on ended mandates gets `no-eligible` (AC2), the choosers only leave those listings out
(`entry`, `one-listing`, AC1), a tap on an earlier choice button creates no selection (AC3), and access denial is
unchanged; the delta adds one refusal per screen, `mandate-ended` (AC4).
*Empty, loading and denied for the cancel-menu delta (PRD decisions 22–24):* no new empty, loading or denied state —
access denial reuses the onboarding `unlinked`, `unverified`, `group` states and copy for `/cancel` (a group is
refused, an unlinked chat gets the link guidance, an unverified agent gets no message); the idle reply is
`cancel-idle` on `onboarding.html`, shared by every screen's menu entry; the priority order (`/position`, then
`/photos`, then `/add`) is server behaviour shown by each flow's existing `cancelled` state (and `finished-annuler`
after a saved photo); `/done` stays typed only.

## Design system reuse (DS-1, DS-2, UX-3)

No new colour, type size, radius or spacing-scale value; no DESIGN.md change; `assets/css/chat.css` uses the shipped
tier-2 tokens only (plus `--rounded-none: 0` from DESIGN.md, which the copied `partner-central.css` predates — as
PRD-003 did). Layout dimensions (phone width, media bubble width, chat minimum height) are page composition values
from the spacing scale, not new tokens.

- **Reused shipped components and patterns:** `.card` (hub cards: white fill, border-default keyline, square
  corners, `xl` inset), `.hint` (info panel on the hub), `.btn` with its shipped variants (`btn--primary` with the
  primary glow, `btn--secondary`, `btn--outline`) for every inline keyboard action and link button, `.skip-link`,
  `.visually-hidden`, `.site-header`, `.page`, `.page-intro`, the type scale and focus-visible ring, and the
  `.proto-link` pill pattern from the PRD-003 hub. Icons are authored inline SVGs in the shipped 20 px `icon`
  manner (`aria-hidden`, `focusable="false"`); no emoji as icons.
- **Brand tokens applied to the channel:** Lora for page/caption headings, Montserrat for body and buttons; white
  surface, `surface-low` chat background, `background-info` user bubbles (text-default, contrast ≈ 16:1), white bot
  bubbles with `border-default`; pill radius (`rounded.full` 30 px) on bubbles and controls; square-cornered cards and
  photos; 44 px minimum target (`--target`); spacing scale `sm/md/lg/xl`. Coordinates use the tenant's decimal
  format as in the existing listing prototype (`3.8925, 11.5114`); amounts and dates follow the tenant formatter's
  sample output (full amounts in the recap as entered, `&nbsp;` rendered between thousands and before FCFA, date
  `15 janv. 2027`).
- **Channel chrome is prototype-only.** The phone bar, message bubbles, inline-keyboard layout, bot menu sheet,
  location bubble and decorative composer (marked `aria-hidden`) represent **Telegram's own UI**; they are not new
  Ndopify product components and no template is built from them. The conversation uses only the PRD §5 primitives:
  text, buttons/quick replies, links and optional images (plus Telegram's location message for position capture).
- **Contrast and non-colour cues:** body and hint text use `text-default` on white / `background-info` / `surface-low`
  (all far above 4.5:1); status words (*position enregistrée* / *position non enregistrée*, errors, success) are
  written in the bot's sentences, never colour alone. White on `primary` (4.12:1) is DESIGN.md's documented brand
  exception on the primary pill.
- **Sale correction delta (story #750):** no stylesheet rule, token or component was added or changed. The sale
  picker (`recap-modify-sale`) is the approved `recap-modify` grid (`keys keys--grid`, two pills per row, a full-width
  *Retour au récapitulatif*), the price-edit round trip reuses `recap-edited`'s bubble sequence, the refusal states
  reuse `rent-invalid`'s three-message sequence, and the transaction-change states reuse the existing question, text
  prompt, recap and attestation bubbles. `assets/css/chat.css`, `assets/css/partner-central.css` and
  `assets/js/prototype.js` are unchanged; the state switcher already handles the new `data-screen-state` sections.
- **Key facts delta (story #783):** no stylesheet rule, token or component was added or changed. The rooms and
  bathrooms prompts reuse the approved `type` / `availability` inline keyboard (`msg--has-keys`, `keys`,
  `btn btn--secondary` for choices, `btn btn--outline` for *Passer*), the area prompt reuses the single-*Passer*
  keyboard of `photos`, the invalid-area refusal reuses `rent-invalid`'s three-message sequence, and the recap,
  edit confirmation and attestation reuse the existing recap and `recap-edited` bubbles. `recap-modify`'s
  *Informations clés* pill now links into the edit path; `assets/css/chat.css`, `assets/css/partner-central.css`
  and `assets/js/prototype.js` are unchanged. `resumed` and `expired` show the rooms question instead of the
  replaced free-text key-facts question. The prototype keeps the full PRD-004 design and its
  `Étape 4 sur 8 · Informations clés (optionnel)` line on the three prompts; the #783 server slice counts six steps
  (`Étape 3 sur 6 · Informations clés (optionnel)`) — the same full-design vs implementation-slice difference
  already recorded for #750.
- **WhatsApp country-code delta (story #793):** no stylesheet rule, token or component was added or changed. The
  new states reuse the approved `owner-whatsapp` question bubble, `owner-email-invalid`'s three-bubble refusal
  sequence (question, typed reply, refusal), `invalid-required`'s blank-answer pattern (question, attachment without
  text, required message), `photos`' photo prompt and `Passer` keyboard, and the existing recap bubble and
  attestation with *Confirmer* / *Modifier* / *Annuler*. `recap-modify`'s *Propriétaire* pill is the approved
  `keys keys--grid` secondary pill, now a link into the owner edit walk; the edit prompts reuse the existing
  `owner-firstname`, `owner-lastname`, `owner-email` and `owner-whatsapp` bubbles. `assets/css/chat.css`,
  `assets/css/partner-central.css` and `assets/js/prototype.js` are unchanged; the state switcher already handles
  the new `data-screen-state` sections.
- **WhatsApp national-example delta (story #818):** no stylesheet rule, token or component was added or changed. The
  nine updated states reuse the approved `owner-whatsapp` question bubble, `owner-email-invalid`'s three-bubble
  refusal sequence (question, typed reply, refusal), `invalid-required`'s blank-answer pattern, `photos`' photo
  prompt and `Passer` keyboard, and the existing recap bubble and attestation with *Confirmer* / *Modifier* /
  *Annuler*; only the example text inside the existing bubbles changes — the tenant country's national mobile
  example without its country code, as plain text (no `<a>`, no `tel:` link). In production the server inserts
  invisible U+2060 word-joiner characters inside the digit groups so Telegram does not auto-link the example; the
  prototype renders the visible text only (with `&nbsp;` between groups, as the prototype already did). The state
  captions, index labels, hub and source links are unchanged; `assets/css/chat.css`, `assets/css/partner-central.css`
  and `assets/js/prototype.js` are unchanged.
- **Bold-question and chosen-answer delta (story #817):** no stylesheet rule, token or component was added or changed.
  The asking text of a question prompt is wrapped in `<strong>` inside the existing `.msg__bubble` paragraph (semantic
  bold; no new class; the loaded Montserrat faces render the body at 400 and the bold question at 700, while
  `.msg__meta` keeps its existing label style), and the chosen-answer line `Réponse : <label>` is a regular `<p>`
  appended in the same bubble. A message whose keyboard was removed is the existing `msg msg--bot` bubble without
  `msg--has-keys` / `.keys`; utility/navigation taps keep the message text and weight unchanged without keys and show
  no agent bubble; typed answers keep the existing `msg--me` bubble. The new state reuses the existing transaction,
  edit-picker, prompt and bubble markup; `assets/css/chat.css`, `assets/css/partner-central.css` and
  `assets/js/prototype.js` are unchanged; `index.html` and the onboarding state index add the new state link and a
  one-sentence note on the bold/answer behaviour.
- **Furnishing and amenities delta (story #834):** no stylesheet rule, token or component was added or changed.
  Single-choice prompts (*Meublé ?*, *Accès*) reuse the key-facts prompt and #817's tap rendering. The several-choice
  prompts (*Eau*, *Électricité*) reuse the same single-column `.keys` pills: a ticked choice is the same
  `btn--secondary` pill whose text starts with `✓ ` — Telegram inline buttons carry text only, so the tick is the
  channel's own affordance, not an icon stand-in — and the closing button is `btn--outline` *Passer* while nothing is
  ticked, `btn--primary` *Valider* once one is (as *Confirmer* / *Reprendre*). A toggle tap is one state of the same
  message (no agent bubble, no answer line); *Valider* / *Passer* append `Réponse : <ticked labels in button order>`
  / `Réponse : Passer` and remove the keyboard. The new asking lines keep a non-breaking space before `?` so the mark
  never wraps alone (the existing prompts are unchanged). The recap adds `.msg__key` lines in the existing bubble; the
  *Modifier* grid re-flows two per row with *Photos* alone on its row. `chat.css`, `partner-central.css` and
  `prototype.js` are unchanged.
- **Photo upload delta (story #841):** no stylesheet rule, token or component was added or changed; `chat.css`,
  `partner-central.css` and `prototype.js` are unchanged. `photos.html` reuses `position.html`'s phone chrome,
  `.msg` / `.msg__bubble` / `.msg__meta`, the media bubble (`.msg__bubble--media`, `.msg__photos`,
  `.msg__photos--single`), the `.msg__file` attachment, `.keys` with `btn--secondary` (listing choices, restart),
  `btn--outline` (*Annuler*) and `btn--primary` (*Ouvrir Partner Central*, *Ajouter des photos* after an unsolicited
  photo), the `.menu-sheet` bot menu and the state index. The new page applies story #817's bold asking text (the
  chooser prompt, *Choisissez le bien :*, the photo request) and the approved position convention for a listing tap
  (originally the short identity `Type, Quartier · mandat n° N` as the agent's line; since story #851 the tapped
  echo is the four-detail short button label; *Annuler* and the restart buttons append
  nothing, no agent bubble). The bot menu state of `onboarding.html` and the menu states of `position.html`
  (`menu` and the pin-less `unsupported-menu`, which now lists *Ajouter un bien* and *Ajouter des photos* only,
  since `/photos` is on every channel) gain *Ajouter des photos* between *Ajouter un bien* and *Capturer la
  position d'un bien*; the header flow link *Photos* is added on the three screens and the hub; no other state
  changes. Listing identity, count format, cap sentence and cancellation/expiry sentences follow the approved
  position wording.
- **Photo upload refused-at-the-cap delta (story #848):** no stylesheet rule, token or component was added or
  changed; `chat.css`, `partner-central.css` and `prototype.js` are unchanged. The three new states reuse the
  existing bot bubble, its `.msg__meta` label, the `.keys` buttons (`btn--primary` *Ouvrir Partner Central* and
  `btn--outline` *Annuler*) and the media bubble; the refused paragraph is a regular `<p>` in the existing
  acknowledgement or cap-notice bubble, and the hub's state list gains the three links (its note unchanged).

- **Photo and position chooser short-label delta (story #851):** no colour, type size, radius or spacing token and
  no DESIGN.md change; `partner-central.css` and `prototype.js` are unchanged. `assets/css/chat.css` gains one
  prototype-only modifier, `.keys .btn--choice { font-weight: 400; }`, applied to the mandate chooser choice pills
  on both `photos.html` (`entry`, `entry-partial`, `one-listing`) and `position.html` (`entry`, `entry-partial`,
  `one-listing`) so the prototype previews the plain-text label at regular weight (AC8); every other chat pill
  (*Annuler*, *Ouvrir Partner Central*, *Ajouter des photos*, restart buttons) keeps the shipped `.btn` weight, and
  the rule is a channel-representation exception like the rest of the chat chrome (DS-2: named, documented here,
  reused on both screens, never a product component — the Bot API cannot set a font weight and Telegram's client
  draws its own). The chooser buttons stay the shipped `.keys` pills with `btn--secondary` (listing choices, links
  to the next state; static `.btn btn--secondary` pills for the partial-listing sample of `entry-partial`, as
  onboarding's snapshot choices are) and `btn--outline` (*Annuler*). The delta shortens the button label to the four
  details `n° <mandat> · <prix compact> · <prénom> · <quartier>` (prefixed with `🔑 ` since story #871) in `entry`, `one-listing` and the agent's tapped
  echo (`msg__bubble`) on both screens; on `position.html` the position status moves off the button and stays in
  the sole-listing body, the pin request, the replacement notice and the confirmations; on `photos.html` the photo
  count moves off the button and stays in the sole-listing body, the request, the acknowledgements and the cap
  notice. Each screen adds the representative `entry-partial` state (same message, prompt and keyboard as `entry`)
  with the caption *Entrée par /photos — détails manquants omis* / *Entrée par /position — détails manquants
  omis*, the index label *Entrée — détail manquant (séparateur omis)* and its hub link. Bot replies after a tap keep
  the full identity with its photo count or position status verbatim (AC6); the listings offered, ascending listing
  id order, *Annuler*, callback actions, selections and following messages are unchanged (AC7).
- **Terminer delta (story #852):** no colour, type size, radius or spacing token and no DESIGN.md change;
  `chat.css`, `partner-central.css` and `prototype.js` are unchanged. The cancel-slot button keeps the shipped
  `btn btn--outline` pill in the same keyboard position, width and weight (600), changing only its label from
  *Annuler* to *Terminer* on the acknowledgement and on every refusal after a saved photo; the states with no saved
  photo keep *Annuler*. The finish reply reuses the approved bot bubble (`msg msg--bot msg--has-keys`) with its
  single *Ouvrir Partner Central* `btn btn--primary` link; the tapped message is the existing `msg msg--bot` bubble
  without `msg--has-keys` / `.keys` (story #817's utility-tap rendering); the `/cancel` route reuses `cancelled`'s
  `msg--me` command bubble; `invalid-after-saved` and `save-failed-after-saved` reuse `added`'s photo and
  acknowledgement bubbles followed by `invalid`'s `msg__file` / refusal and `save-failed`'s photo / failure. No new
  component or variant is proposed.
- **English-command and `/done` delta (story #854):** no stylesheet rule, token or component was added or changed;
  `chat.css`, `partner-central.css` and `prototype.js` are unchanged. The menu sheets keep the approved `.menu-sheet`
  rows with the French descriptions and the `/add`, `/photos`, `/position` and `/mandates` (last) commands; the typed commands keep the
  existing `msg--me` agent bubble (`/cancel`, `/done`); the finish reply of `finished-done` and `/cancel` reuse
  `finished`'s `msg--bot msg--has-keys` bubble with the single *Ouvrir Partner Central* pill; the `/done`
  nothing-to-finish replies reuse the approved plain `msg--bot` bubble (`owner-whatsapp-required` / refusal
  rendering) under the still-pending prompt or step, whose keyboard stays on its message; `onboarding.html`
  `done-nothing` reuses the restart pills (`btn--secondary`) of `cancelled`. No new component or variant is
  proposed.
- **Mandates-list delta (story #853):** no colour, type size, radius or spacing token and no DESIGN.md change;
  `chat.css`, `partner-central.css` and `prototype.js` are unchanged. The list reuses the approved bot message
  (`msg msg--bot msg--has-keys`, `.msg__meta` *Mes mandats en cours* + count line), the shipped pill choices in the
  existing `.keys keys--grid` layout (`btn--secondary btn--choice keys__wide` — story #851's regular-weight
  modifier — for each mandate URL button), the two-up `.keys__row` for *Précédent* / *Suivant* (`btn--outline`,
  both updating the same message), the primary `btn--primary` for the empty state's *Ajouter un bien*, the existing
  `.menu-sheet` bot menu with *Mes mandats* / `/mandates` added last, and the `phone`, `.chat`, `.msg`, `.msg__meta`
  and `.keys` chat chrome. The `🔑` / `🔍` prefix (story #871) is plain text inside the button label (Telegram inline
  buttons carry text only and the Bot API has no icon slot); it is part of the label, not an icon stand-in. The
  `/photos` and `/position` choices and their tapped echoes carry the same `🔑` prefix (story #871), with the same
  markup. The `partial` and
  `page-clamped` choices that do not continue are static `.btn` pills as elsewhere. The bot menu sheet of
  `onboarding.html`, `photos.html`, `position.html` (including the pin-less `unsupported-menu`) and `mandates.html`
  gains *Mes mandats*; the header flow link *Mandats* is added on the four screens and the hub. No new component or
  variant is proposed.
- **Ended-mandate delta (story #869):** no stylesheet rule, token or component was added or changed; `chat.css`,
  `partner-central.css` and `prototype.js` are unchanged. Each `mandate-ended` state repeats its neighbour's markup:
  `left-draft` on `photos.html` (request, photo bubble, `msg--bot msg--has-keys` reply with one `btn--secondary`
  pill), `expired` on `position.html` (pin request, `msg__bubble--pin`, the same reply and pill). No new component or
  variant is proposed.
- **Cancel-menu delta (PRD decisions 22–24):** no stylesheet rule, token or component was added or changed; `chat.css`,
  `partner-central.css` and `prototype.js` are unchanged. The five bot menu sheets (onboarding `menu`, photos `menu`,
  position `menu` and `unsupported-menu`, mandates `menu`) keep the approved `.menu-sheet` row and gain *Annuler
  l'ajout d'un bien* (`/cancel`) right after *Ajouter un bien* (`/add`). The idle reply reuses the approved `cancelled`
  / `done-nothing` pattern: the `msg--me` `/cancel` command bubble, then a `msg--bot msg--has-keys` bubble with one
  `btn--secondary` *Ajouter un bien* pill. No existing state changes. No new component or variant is proposed.

## Copy

The labels and strings of PRD-004 §6 (and, for the key-facts delta, story #783) are used verbatim: *Ajouter un bien*,
*Location*, *Vente*, *Ville*, *Quartier*,
*Autre quartier*, *Loyer*, *Prix de vente*, *Dépôt de garantie*, *Avance*, *Durée du bail*, *Disponible à partir
du*, *Propriétaire*, *Prénom*, *Nom*, *E-mail*, *Numéro WhatsApp*, *Photos (optionnel)*, *Passer*,
*Combien de pièces ?*, *Combien de salles de bain ?*, *Quelle est la surface ? (en m²)*, *Pièces*, *Salles de bain*,
*Meublé ?*, *Meublé*, *Non meublé*, *Compteur d'eau*, *Compteur d'eau individuel*, *Citerne*, *Forage*, *Compteur
électrique*, *Compteur électrique individuel*, *Groupe électrogène*, *Panneaux solaires*, *Route bitumée*, *Piste
accessible en voiture*, *Piste accessible à pied seulement* (Partner Central's labels, story #834), *Valider*,
*Équipements*, *Équipements (optionnel)*, *Équipements : Non renseignés*, *Équipements mis à jour.*,
*Surface*, *Récapitulatif*, *Modifier*, *Confirmer*, *Annuler*, *Terminer*, *Ajouter un autre bien*, *Voir le mandat*,
*Capturer la position d'un bien*, *Choisissez le bien*, *Envoyer la position du bien*; the attestation *Je confirme
avoir l'accord de mon client pour enregistrer ce mandat.*; *Aucune ville ne correspond. Essayez un autre nom.*; *Ce champ est obligatoire.*; *Ce
brouillon a expiré. Envoyez Ajouter un bien pour recommencer.*; the handoff reminder *Quand vous serez sur place,
envoyez /position pour relever la position GPS du bien, ou complétez-la dans Partner Central.*; *Position du bien
enregistrée pour [bien].*; *Vous n'avez aucune annonce en brouillon pour le moment. Relevez la position GPS dans
Partner Central.*; *Sélectionnez d'abord un bien avec Capturer la position d'un bien.*; *La capture de position
n'est pas disponible sur ce canal. Relevez la position GPS dans Partner Central.* Prices are shown in the tenant's
compact K/M/G format (*150K FCFA / mois*, *45M FCFA*), never in full digits.

**Additional French lines authored for the prototype (to approve with it):**

- Opening: *Enregistrez le mandat d'un bien que vous gérez déjà pour un client. Votre client n'a rien à signer.* /
  *Vos réponses sont conservées 48 h ; envoyez /cancel pour effacer.* / *Location ou vente ?*
- Access: unlinked steps (mirroring the existing `/start` bot copy) + *Ouvrir Partner Central*; *Votre compte agent
  doit être vérifié pour ajouter un bien.* + *Vérifier mon identité*; group refusal + *Ouvrir la discussion privée*.
- Draft: *Vous avez un brouillon en cours : … Reprendre ou recommencer ? Recommencer efface ce brouillon.* /
  *Reprendre* / *Recommencer* / *Brouillon supprimé. Aucun mandat n'a été créé.* / *Reprenons : …*
- Questions and examples: *Quel type de bien ?* + *Autre type* / *Autres types de bien :* / *Retour*; *Votre ville
  enregistrée est Yaoundé. On continue à Yaoundé ?* / *Autre ville* / *Choisissez la ville. Écrivez son nom ou
  choisissez dans la liste :*; *Votre secteur à Yaoundé :*; *Tous les quartiers de Yaoundé (81). Écrivez le nom du
  quartier pour le rechercher, ou choisissez dans la liste :*; *Quartiers de Yaoundé pour « ek » :*; *Aucun quartier
  ne correspond. Essayez un autre nom.* (mirrors the city sentence); *Choisissez un quartier dans la liste, ou Autre
  quartier pour tous les quartiers de Yaoundé.*; *Choisissez le quartier à Douala (117 quartiers)…*; *Quel est le
  loyer mensuel ? Ex. : 150K FCFA*; *Combien de mois ? (0 pour aucun / aucune)*; *Durée du bail … Ex. : 12 mois*; *À
  quelle date le bien est-il disponible ? Ex. : 15 janv. 2027*; *Quel est le prix de vente ? Ex. : 45M FCFA*;
  *Prénom / Nom / E-mail du propriétaire :*; the owner WhatsApp question's example follows the tenant's country
  and is the national mobile example without its country code (*Numéro WhatsApp du propriétaire : Ex. : 6 71 23 45 67*
  for the Cameroonian sample tenant, *… Ex. : 70 123 45 67* for the Senegalese variant, *Numéro WhatsApp du
  propriétaire :* when the tenant country has no mobile example — see the story #793 and #818 lines below).
- Key facts (story #783): the three prompts and their choices are the story's strings — *Combien de pièces ?*
  (*1*, *2*, *3*, *4*, *5 et +*, *Passer*), *Combien de salles de bain ?* (*1*, *2*, *3*, *4*, *Passer*),
  *Quelle est la surface ? (en m²)* (*Passer* alone, the value typed alone, e.g. *120*; *m²* appears only in the
  question and the recap); recap labels *Pièces*, *Salles de bain*, *Surface*, with *Pièces : 5 et +* for the `5+`
  bucket. Authored for the prototype: the invalid-area refusal *Indiquez une surface en m², par exemple 120.* (sample
  invalid reply *100 mètres*); the edit confirmation *Informations clés mises à jour.* (sample edit: rooms *Passer*
  keeps 3, bathrooms *Passer* keeps 2, area *130* → updated recap *Surface : 130 m²*); state captions and index
  labels *Informations clés — pièces*, *Informations clés — salles de bain*, *Salles de bain — pièces passées*,
  *Informations clés — surface*, *Surface — salles de bain passées*, *Surface — pièces et salles de bain passées*,
  *Surface — réponse invalide*, *Informations clés passées — loyer demandé*, *Récapitulatif — Pièces 5 et +*,
  *Modifier — pièces*, *Modifier — salles de bain*, *Modifier — surface*, *Informations clés modifiées —
  récapitulatif mis à jour*.
- Owner WhatsApp country-code delta (story #793; example format revised by story #818): the question and refusal
  use the tenant's country mobile example — since story #818, its national format without the country code, as
  plain text (see the story #818 lines below): *Numéro WhatsApp du propriétaire : Ex. : 6 71 23 45 67* and *Ce
  numéro n'est pas un numéro mobile valide. Exemple : 6 71 23 45 67* for the Cameroonian sample tenant; *Numéro
  WhatsApp du propriétaire : Ex. : 70 123 45 67* and *Ce numéro n'est pas un numéro mobile valide. Exemple : 70 123
  45 67* for the Senegalese variant; *Numéro WhatsApp du propriétaire :* and *Ce numéro n'est pas un numéro mobile
  valide.* when the tenant country has no mobile example. The blank answer keeps *Ce champ est obligatoire. Envoyez
  le numéro WhatsApp du propriétaire.* (sample `owner-whatsapp-required`: attachment without text, as
  `invalid-required`). Samples: invalid *abc* (CM) and *70 12* (SN); prefix-less *6 90 00 00 42* accepted, photo
  prompt next, then `recap-whatsapp-no-prefix` shows *Numéro WhatsApp : +237 6 90 00 00 42* (photos skipped,
  *Photos : Aucune*). The owner edit sample re-asks *Prénom du propriétaire :*, *Nom du propriétaire :*, *E-mail du
  propriétaire :*, then the same tenant-aware WhatsApp question; after *6 90 00 00 43* the bot replies *Réponse mise
  à jour.* (the existing server owner-edit confirmation) and shows the recap with *Numéro WhatsApp : +237 6 90 00 00
  43*. State captions and index labels: *Propriétaire — Numéro WhatsApp — réponse vide*, *Propriétaire — Numéro
  WhatsApp — réponse invalide*, *Propriétaire — Numéro WhatsApp (Sénégal)*, *… — réponse invalide*, *Propriétaire —
  Numéro WhatsApp (pays sans exemple mobile)*, *… — réponse invalide*, *Numéro WhatsApp sans indicatif — accepté*,
  *Numéro WhatsApp sans indicatif — récapitulatif*, *Modifier — propriétaire : prénom / nom / e-mail / numéro
  WhatsApp*, *Propriétaire modifié — récapitulatif mis à jour*.
- Owner WhatsApp national-example delta (story #818): the question and the invalid-number refusal show the tenant
  country's mobile example **without** its country code, as plain text inside the same bubble — never an
  `<a href="tel:…">` link. Exact copy: *Numéro WhatsApp du propriétaire : Ex. : 6 71 23 45 67* and *Ce numéro n'est
  pas un numéro mobile valide. Exemple : 6 71 23 45 67* (CM); *Numéro WhatsApp du propriétaire : Ex. : 70 123 45
  67* and *Ce numéro n'est pas un numéro mobile valide. Exemple : 70 123 45 67* (SN); the no-example tenant keeps
  *Numéro WhatsApp du propriétaire :* and *Ce numéro n'est pas un numéro mobile valide.*; the blank answer keeps
  *Ce champ est obligatoire. Envoyez le numéro WhatsApp du propriétaire.* **Telegram rendering convention:** in
  production the server breaks Telegram's phone-number detection by inserting invisible word-joiner characters
  (U+2060) inside the example digit groups (`6 71 23 45 67`, `70 123 45 67`), while the visible text stays exactly
  the copy above. The prototype renders the visible text only (with `&nbsp;` between the digit groups, as the
  prototype already did) and no link — a static page has no Telegram auto-link detection to break. The recap keeps
  showing the stored number in international format (*Numéro WhatsApp : +237 6 90 00 00 42*, *+237 6 90 00 00 43*),
  and a `+`-prefixed answer is accepted as given (the `photos` state's typed *+237 6 90 00 00 42* → photo prompt).
- Bold questions and chosen answers (story #817): every question prompt's asking text is bold — the question line
  including its example (*Quel est le loyer mensuel ? Ex. : 150K FCFA*, *Numéro WhatsApp du propriétaire : Ex. : 6 71
  23 45 67*), the draft-resume line (*Reprendre ou recommencer ? Recommencer efface ce brouillon.*), the optional
  photos prompt (*Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20 photos au plus.*), the edit
  picker (*Que voulez-vous modifier ?*), the other-types prompt (*Autres types de bien :*), and every typed or choice
  question. The progress/title lines (*Étape X sur 8 · …*, *Récapitulatif*, *Brouillon en cours*, *Ajouter un bien*),
  the confirmation line (*Disponible à partir du … .*), the *Reprenons : …* line, the draft summary, and every
  acknowledgement, refusal/error, photo count/limit/invalid notice, recap, attestation, cancellation/expiry,
  unavailable/failed-confirmation and handoff message stay regular (unchanged). A button that answers a question
  appends the exact line `Réponse : <label>` (one space after the colon) as a new regular line in the bot's question
  message and removes its keyboard; `<label>` is the button's visible label — samples: `Réponse : Location`,
  `Réponse : Vente`, `Réponse : Appartement`, `Réponse : Yaoundé`, `Réponse : Douala`, `Réponse : Autre ville`,
  `Réponse : Autre quartier`, `Réponse : Bastos`, `Réponse : 3`, `Réponse : 2`, `Réponse : Passer`,
  `Réponse : Maintenant`, `Réponse : 1 mois`, `Réponse : 3 mois`, `Réponse : Autre date`, `Réponse : Reprendre`,
  `Réponse : Recommencer`, `Réponse : Informations clés`, `Réponse : Propriétaire`, `Réponse : Loyer`,
  `Réponse : Prix de vente`, `Réponse : Transaction`. Navigation/utility buttons (*Retour*, *Retour au récapitulatif*, *Confirmer*, *Modifier*,
  *Annuler*, *Continuer*, *Réessayer*, *Passer* on the photos prompt, *Ajouter un bien*, *Ajouter un autre bien*, link
  buttons) append nothing and keep the message text/weight unchanged; typed answers keep the agent's bubble. Authored
  state caption and index label: *Modifier — l'ancienne réponse reste, la nouvelle est enregistrée*
  (`recap-edit-answer-kept`).
- Invalid answers: *Indiquez un loyer en chiffres, par exemple 150K FCFA.*; *Indiquez une surface en m², par
  exemple 120.*; *Indiquez le montant en FCFA, ou sans devise.* (a foreign currency); *Indiquez un prix de vente en chiffres, par exemple 45M FCFA.*; *Indiquez un
  loyer d'au moins 5K FCFA par mois.*; *Indiquez un prix d'au moins 1M FCFA.*; *Adresse e-mail invalide. Exemple :
  nom@exemple.test.*; *Ce champ est obligatoire. Envoyez le prénom du propriétaire.*
- Price entry (currency optional): the questions stay *Quel est le loyer mensuel ? Ex. : 150K FCFA* and *Quel est
  le prix de vente ? Ex. : 45M FCFA*; accepted answers include *150 000* (no currency), *150 000 FCFA* (tenant
  currency) and *150K FCFA* (compact), and *45 000 000*, *45 000 000 FCFA* or *45M FCFA* for a sale; the bot
  stores the amount in the tenant's currency; deposit and advance ask *Combien de mois ? (0 pour aucun / aucune)*
  — months, not amounts.
- Availability: *Quand le bien est-il disponible ?* with *Maintenant*, *1 mois*, *3 mois* and *Autre date*; the
  relative choices resolve in the tenant's time zone to *Disponible à partir du 18 déc. 2026.*, *… 18 janv.
  2027.* and *… 18 mars 2027.*; *Autre date* asks *Quelle date ? Ex. : 15/01/2027* and confirms *Disponible à
  partir du 15 janv. 2027.*; errors *Indiquez une date au format JJ/MM/AAAA, par exemple 15/01/2027.* and
  *Choisissez une date entre aujourd'hui et dans 12 mois.*; the recap shows *Disponible à partir du : 15 janv.
  2027* (the resolved date in the tenant's format, even when a relative choice was tapped).
- Photos: *Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20 photos au plus.*; *Aucune photo
  ajoutée. Vous pourrez en ajouter dans Partner Central.*; *2 photos sur 20 enregistrées. Envoyez d'autres photos ou
  continuez.*; *Photo refusée : envoyez une image de 5 Mo au plus, ou passez.*; *Vous avez atteint la limite de 20
  photos. Continuez ; vous pourrez compléter dans Partner Central.*
- Recap, correction and outcomes: *En appuyant sur Confirmer, vous attestez :*; *Que voulez-vous modifier ?* +
  *Retour au récapitulatif*; *Nouveau loyer mensuel ? Actuel : 150K FCFA* / *Loyer mis à jour.*; *Nouveau prix de
  vente ? Actuel : 45M FCFA* / *Prix de vente mis à jour.* (sale edit; the picker offers *Transaction*, *Type de bien*,
  *Ville*, *Quartier*, *Informations clés*, *Prix de vente*, *Propriétaire*, *Photos*, no rental entry); the
  key-facts edit confirms *Informations clés mises à jour.* and shows the updated recap with the attestation; the
  transaction change reuses *Location ou vente ?* and the existing branch questions (*Quel est le loyer mensuel ?
  Ex. : 150K FCFA*; *Quel est le prix de vente ? Ex. : 45M FCFA*) before the updated recap; *Mandat créé.* /
  *Le mandat est actif, le propriétaire est enregistré et l'annonce est en brouillon jusqu'à sa soumission pour
  vérification.*; *L'enregistrement a échoué. Rien n'a été créé ; vos réponses sont conservées. Réessayez dans un
  instant.* / *Réessayer*; *Brouillon supprimé : Location · Appartement · Yaoundé — Bastos. Aucun mandat n'a été
  créé. Envoyez /add ou Ajouter un bien pour recommencer.*; *Le service est indisponible pour le moment. Votre
  réponse n'a pas été enregistrée ; renvoyez-la dans un instant.*
- Photo upload (story #841): the bot menu lists *Ajouter un bien* (`/add`), *Ajouter des photos* (`/photos`)
  and *Capturer la position d'un bien* (`/position`) in that order (the pin-less channel omits only `/position`);
  the command names are `/add`, `/photos` and `/position` since story #854.
  The chooser and sole-listing prompts reuse the position wording (*Choisissez le bien parmi tous vos biens en
  brouillon :*, *Choisissez le bien :* + *Un seul bien en brouillon — [bien] (N photos / 20).*). Chooser button
  label (story #851; replaces the #841 long label *[type], [quartier] · mandat n° N · [propriétaire] · [prix] —
  N photos / 20*; prefixed with `🔑 ` since story #871): *🔑 n° [mandat] · [prix compact] · [prénom du
  propriétaire] · [quartier]* — samples *🔑 n° 197 · 45M · Mireille · Bonapriso*, *🔑 n° 203 · 150K · Étienne ·
  Bastos*, *🔑 n° 208 · 175K · Chantal · Bastos*; the compact price
  is `TenantFormatter.compactNumber` (tenant decimal separator, K/M/G, no currency, no `/ mois`); the property type,
  the word *mandat*, the owner's last name and the photo count are absent from the button; a missing owner's first
  name, price or neighbourhood is omitted with its separator — samples *🔑 n° 203 · 150K · Bastos* (no first name),
  *🔑 n° 204 · Étienne · Bastos* (no price), *🔑 n° 205 · 150K · Étienne* (no neighbourhood), the mandate number always
  shown (`entry-partial`); the full listing identity [type], [quartier] · mandat n° N · [propriétaire] · [prix]
  stays verbatim in every bot message after a tap (request, acknowledgement, cap notice, left-draft refusal); in
  the request and cap notice the count is in parentheses right after the identity
  (*… (2 photos / 20).*, *… (0 photo / 20).*, *… (20 photos / 20).*); 0 and 1 take the singular (`0 photo / 20`,
  `1 photo / 20`), 2 and more the plural (`N photos / 20`). Photo request: *[bien] (N photos / 20).* followed by the
  reused onboarding photo rules copy *Envoyez les photos du bien. Images uniquement, 5 Mo au plus chacune, 20
  photos au plus.* with *Annuler*. Acknowledgement: *Photo ajoutée à [bien].* (one photo) / *N photos ajoutées à
  [bien].* (an album), followed by *N photos sur 20 enregistrées. Envoyez d'autres photos, ou touchez Terminer.*
  (*1 photo sur 20 enregistrée. Envoyez d'autres photos, ou touchez Terminer.* for one; the count is the listing's
  updated total, existing photos included; story #852 replaces the #841 line *Envoyez d'autres photos, ou /cancel
  pour terminer.*) with *Terminer* — one acknowledgement message per batch, updated in place. Refusal: *Photo
  refusée : envoyez une image de 5 Mo au plus.* (the onboarding sentence without *, ou passez*) with *Annuler*
  before any saved photo and *Terminer* after one (AC4, AC5). Cap: *Vous avez atteint la limite de 20 photos. Pour
  en ajouter d'autres, complétez dans Partner Central.* (the onboarding sentence with *Continuez ; vous pourrez
  compléter* adapted) with *Ouvrir Partner Central* and *Terminer* on `limit-reached`, `limit-refused` and
  `limit-refused-album` (a photo has been accepted), and *Annuler* on `limit-selected` and
  `limit-selected-refused` (no photo accepted, AC4); on reaching the cap it follows the count: *20 photos sur 20
  enregistrées. Vous avez atteint la limite de 20 photos. Pour en ajouter d'autres, complétez dans Partner Central.*
  No draft listing:
  *Vous n'avez aucune annonce en brouillon pour le moment. Complétez vos annonces dans Partner Central.* + *Ouvrir
  Partner Central*. Unsolicited photo: *Aucune photo n'a été enregistrée. Sélectionnez d'abord un bien avec Ajouter
  des photos.* + *Ajouter des photos*. Listing left draft: *L'annonce [bien] n'est plus en brouillon. Aucune photo
  n'a été enregistrée. Envoyez /photos pour choisir un autre bien.* + *Ajouter des photos*. Save failure: *La photo
  n'a pas pu être enregistrée. Renvoyez la photo pour réessayer.* with *Annuler* before any saved photo and
  *Terminer* after one (AC5). Cancelled (no photo saved, AC4): *Sélection annulée.
  Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.* + *Ajouter des photos*. Expired: *La sélection
  du bien a expiré. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.* + *Ajouter des photos*. The
  user's listing tap is echoed as the short button label it tapped (story #851): *🔑 n° 203 · 150K · Étienne ·
  Bastos* (or *🔑 n° 208 · 175K · Chantal · Bastos*, or *🔑 n° 197 · 45M · Mireille · Bonapriso*); in the #841
  prototype it was
  *Appartement, Bastos · mandat n° 203* (or 208, or *Maison, Bonapriso · mandat n° 197*). State captions and index
  labels: *Menu du bot — Ajouter des photos*, *Entrée par /photos — choisir le bien*, *Entrée par /photos — détails
  manquants omis*, *Un seul bien en brouillon, offert directement*, *Aucune annonce en
  brouillon*, *Demande de photos*, *Demande de photos — bien similaire sans photo*, *Photo ajoutée — 3 photos sur
  20*, *Album de 2 photos — un seul accusé, 4 photos sur 20*, *Bien déjà à 20 photos — limite atteinte*, *Limite de
  20 photos atteinte après ajout*, *Photo refusée*, *Photo envoyée sans bien choisi*, *Annonce sortie du brouillon —
  photo refusée*, *Échec d'enregistrement de la photo*, *Sélection annulée (/cancel)*, *Sélection expirée (48 h)*.
- Photo upload refused-at-the-cap delta (story #848): a photo refused because the chosen listing already has 20 photos
  appends a final paragraph to the batch acknowledgement — *1 photo non enregistrée : limite de 20 photos atteinte.*
  (one) / *N photos non enregistrées : limite de 20 photos atteinte.* (two and more) — updating it in place with
  *Ouvrir Partner Central* and *Annuler*; when the batch accepted no photo yet (the listing was chosen at the cap) the
  first refused photo sends that paragraph on the cap notice and becomes the batch acknowledgement, and later
  refusals update it with the running count. State captions: *Photo de plus à la limite — accusé mis à jour*,
  *Album de 25 photos sur un bien sans photo — un seul message*, *Bien déjà à 20 photos — 2 photos envoyées, un seul
  message*; index labels: *Photo de plus à la limite (accusé mis à jour)*, *Album de 25 photos (un seul message, 5 non
  enregistrées)*, *Bien déjà à 20 photos — 2 photos envoyées*.
- Terminer delta (story #852): the acknowledgement line *Envoyez d'autres photos, ou /cancel pour terminer.* becomes
  *Envoyez d'autres photos, ou touchez Terminer.* and the cancel-slot button becomes *Terminer* once at least one
  photo has been saved since the choice (AC1); at the 20-photo cap the approved total/cap copy stays and only the
  button becomes *Terminer*; a refusal after a saved photo (*invalid-after-saved*, *save-failed-after-saved*,
  `limit-refused`, `limit-refused-album`) also shows *Terminer* (AC5); the states with no saved photo keep *Annuler*
  (AC4). The finish reply reuses the acknowledgement's batch line and the listing's full identity: *Photo ajoutée à
  [bien].* for one photo, *N photos ajoutées à [bien].* otherwise, with *Ouvrir Partner Central*
  (`{partnerCentralUrl}/listings/{id}/photos`, omitted when blank) as its only button — no total line, no
  refused-at-cap paragraph, no *Annuler* button — and the tapped message's keyboard is removed; N is the photos
  accepted since the choice (the selection's batch count), not the listing's total. Tapping *Terminer*, sending
  `/cancel` (`finished-annuler`) or tapping an earlier *Annuler* (`finished-earlier-annuler`) after at least one
  saved photo gives the same reply. Samples: `finished` and `finished-annuler` and `finished-earlier-annuler` →
  *Photo ajoutée à Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois.*; `finished-many` → *2
  photos ajoutées à …*; `finished-cap` → *18 photos ajoutées à Appartement, Bastos · mandat n° 203 · Étienne Nkoulou
  · 150K FCFA / mois.* (203 started at 2 existing photos, so 18 accepted since the choice); `finished-cap-similar`
  → *20 photos ajoutées à Appartement, Bastos · mandat n° 208 · Chantal Mbarga · 175K FCFA / mois.* (208 started at
  0). New state captions and index labels: *Sélection terminée — une photo ajoutée* (`finished`), *Sélection terminée
  — deux photos ajoutées* (`finished-many`), *Sélection terminée — /cancel après un ajout* (`finished-annuler`),
  *Sélection terminée — bouton Annuler antérieur* (`finished-earlier-annuler`), *Sélection terminée — 18 photos
  ajoutées à la limite* (`finished-cap`), *Sélection terminée — 20 photos ajoutées à la limite*
  (`finished-cap-similar`), *Photo refusée après un ajout* (`invalid-after-saved`), *Échec d'enregistrement après un
  ajout* (`save-failed-after-saved`); index and hub labels clarify the no-photo variants (*Photo refusée (aucune
  photo enregistrée)*, *Échec d'enregistrement (aucune photo enregistrée)*, *Sélection annulée (sans photo
  enregistrée)*, *Bien déjà à 20 photos (aucune photo ajoutée — Annuler)*, *Bien déjà à 20 photos — 2 photos
  envoyées (Annuler)*).
- Position: the selection lists **all** the agent's draft listings (*Choisissez le bien parmi tous vos biens en
  brouillon :*), positioned ones included and replaceable; the chooser button label uses the same short format as
  the photo upload (story #851, prefixed with `🔑 ` since story #871): *🔑 n° [mandat] · [prix compact] · [prénom du
  propriétaire] · [quartier]* — samples *🔑 n° 203 · 150K · Étienne · Bastos*, *🔑 n° 208 · 175K · Chantal ·
  Bastos*, *🔑 n° 197 · 45M · Mireille · Bonapriso* —
  the mandate is still named (`n° N`, PRD §9 decision 17), with the tenant formatter's compact number (no currency,
  no `/ mois`); property type, the word *mandat*, the owner's last name and the position status are absent from the
  button; a missing owner's first name, price or neighbourhood is omitted with its separator — samples *🔑 n° 203 ·
  150K · Bastos*, *🔑 n° 204 · Étienne · Bastos*, *🔑 n° 205 · 150K · Étienne* (`entry-partial`), the mandate
  number
  always shown. The single-listing body keeps the full identity and status: *Un seul bien en brouillon —
  Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois (position non enregistrée).* The pin
  requests and confirmations repeat the chosen listing in full with its position status:
  *Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois (position non enregistrée). Envoyez la
  position du bien : pièce jointe › Position.*; *Appartement, Bastos · mandat n° 208 · Chantal Mbarga · 175K FCFA
  / mois (position non enregistrée). Envoyez la position du bien : pièce jointe › Position.*; *Maison, Bonapriso ·
  mandat n° 197 · Mireille Ebongue · 45M FCFA (position enregistrée). Envoyez la nouvelle position du bien : elle
  remplacera la position enregistrée.*; *Position du bien enregistrée pour Appartement, Bastos · mandat n° 203 ·
  Étienne Nkoulou · 150K FCFA / mois.*; *Position du bien enregistrée pour Appartement, Bastos · mandat n° 208 ·
  Chantal Mbarga · 175K FCFA / mois.*; *Position du bien remplacée pour Maison, Bonapriso · mandat n° 197 ·
  Mireille Ebongue · 45M FCFA.*; *Position · 3.8925, 11.5114*; *La position est hors du quartier : elle est
  enregistrée telle quelle et signalée à la vérification.*; *Aucune position n'a été enregistrée. Sélectionnez
  d'abord un bien avec Capturer la position d'un bien.*; *La position n'a pas pu être enregistrée. Renvoyez la
  position du bien pour réessayer.*; *Sélection annulée. Aucune position n'a été modifiée. Envoyez /position pour
  recommencer.*; *La sélection du bien a expiré. Aucune position n'a été modifiée. Envoyez /position pour
  recommencer.*; *Vous n'avez aucune annonce en brouillon pour le moment. Relevez la position GPS dans Partner
  Central.*; *Ouvrir Partner Central*. The user's choice is echoed as the short button label it tapped (story
  #851): *🔑 n° 203 · 150K · Étienne · Bastos* (or *🔑 n° 208 · 175K · Chantal · Bastos*, or *🔑 n° 197 · 45M ·
  Mireille · Bonapriso*); in the #841 prototype it was *Appartement, Bastos · mandat n° 203* (or 208, or *Maison, Bonapriso ·
  mandat n° 197*). State captions and index labels include the new *Entrée par /position — détails manquants omis*
  and *Entrée — détail manquant (séparateur omis)* (`entry-partial`).
- Open mandates (story #853): the bot menu entry *Mes mandats* (`/mandates`, last after *Capturer la position d'un
  bien*) and the command `/mandates`. List message title *Mes mandats en cours*, count line *12 mandats · page 1
  sur 3* (or *N mandats* alone when five or fewer; *1 mandat* singular), buttons *Précédent* / *Suivant*, empty
  reply *Vous n'avez aucun mandat en cours.* + *Ajouter un bien*, dedicated refusal for a tenant without
  `partnerCentralUrl`: *La liste de vos mandats n'est pas disponible dans cette conversation. Consultez vos mandats
  dans Partner Central.* Each mandate button is the #851 short label prefixed with `🔑 ` (Listing) or `🔍 ` (Search,
  story #871) — `🔑 n° <mandat> · <prix compact> · <prénom du client> · <quartier>` — samples *🔍 n° 216 · 350K ·
  Sandrine · Bastos +2*, *🔍 n° 214 · 60M · Boris · Bonamoussadi +1*, *🔑 n° 208 · 175K · Chantal · Bastos*, *🔑
  n° 203 · 150K · Étienne · Bastos*, *🔑 n° 197 · 45M · Mireille · Bonapriso*; no status and no kind in words
  appears, the emoji gives the kind; several neighbourhoods show the first plus the count of the others (*Bastos
  +2*, *Bonamoussadi +1*); partial samples *🔑 n° 204 · 150K · Bastos* (no first name), *🔑 n° 205 · Étienne ·
  Bastos* (no price), *🔑 n° 206 · 150K · Étienne* (no neighbourhood), *🔍 n° 207 · 350K · Sandrine · Bastos +2*
  (several neighbourhoods). State captions and index labels: *Menu du bot — Mes mandats*,
  *Liste — page 1 sur 3*, *Page 2 sur 3 — même message mis à jour*, *Page 3 sur 3 — dernière page, deux mandats*,
  *Page demandée disparue — dernière page à jour*, *Cinq mandats ou moins — total seul, sans pagination*, *Détails
  manquants et plusieurs quartiers — n° toujours affiché*, *Mandats demandés pendant /add — action conservée*,
  *Aucun mandat en cours — proposer Ajouter un bien*, *Tenant sans URL Partner Central — refus dédié*. The `🔑 ` /
  `🔍 ` prefix joins the shared chooser label; the `/photos` and `/position` chooser buttons and tapped echoes take
  the same prefix since story #871 (always `🔑 ` in the samples: every one is a Listing mandate).
- English-command and `/done` delta (story #854): the typed bot commands are `/add`, `/cancel`, `/done`, `/photos`,
  `/position` and `/mandates`; the bot menu keeps its French descriptions and lists *Ajouter un bien* (`/add`), *Ajouter des
  photos* (`/photos`), *Capturer la position d'un bien* (`/position`) and *Mes mandats* (`/mandates`, story #853)
  in that order — no menu entry for `/cancel` or `/done` at the time (PRD decision 22 later adds the `/cancel` entry —
  see the cancel-menu delta below; `/done` stays typed only) — and `/cancel`, `/done` were typed only; the buttons *Annuler*,
  *Terminer*, *Ajouter un bien*, *Ajouter des photos* keep their French labels, and the previous French command names
  stay accepted, unlisted, as aliases of `/add` and `/cancel` (assumption 19). Exact new replies: `/done` after at
  least one saved photo gives the #852 finish reply (*Photo ajoutée à [bien].* / *N photos ajoutées à [bien].* +
  *Ouvrir Partner Central*, no *Annuler*, keyboard removed); `/done` with nothing to finish starts with *Aucune photo
  à terminer.* — *Aucune photo à terminer. Envoyez une photo du bien, ou /cancel pour annuler la sélection.* (pending
  `/photos` selection, no saved photo, selection kept); *Aucune photo à terminer. Envoyez la position du bien : pièce
  jointe › Position, ou /cancel pour annuler la sélection.* (pending `/position` capture, capture kept); *Aucune
  photo à terminer. Terminez l'étape en cours, ou envoyez /cancel pour abandonner le brouillon.* (`/add` draft in
  progress, draft kept); *Aucune photo à terminer. Envoyez /add pour ajouter un bien, ou /photos pour ajouter des
  photos.* (nothing in progress, with *Ajouter un bien* and *Ajouter des photos* buttons). The `/cancel` replies are
  unchanged apart from the command name: onboarding *Brouillon supprimé : Location · Appartement · Yaoundé — Bastos.
  Aucun mandat n'a été créé. Envoyez /add ou Ajouter un bien pour recommencer.*; photos without a saved photo
  *Sélection annulée. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.*; position *Sélection
  annulée. Aucune position n'a été modifiée. Envoyez /position pour recommencer.* The intro keeps *Vos réponses sont
  conservées 48 h ; envoyez /cancel pour effacer.* State captions and index labels: *Entrée par /add — introduction
  et étape 1* (`entry`), *Annuler — /cancel* (`cancelled` on onboarding), *Sélection annulée (/cancel)*
  (`cancelled` on photos and position), *Sélection terminée — /cancel après un ajout* (`finished-annuler`, id kept
  from #852), *Sélection terminée — /done après un ajout* (`finished-done`), *Commande /done — aucune photo à
  terminer (sélection conservée)* (`done-nothing` on photos and position), *Commande /done — brouillon en cours
  (étape à finir ou /cancel)* (`done-draft`), *Commande /done — rien en cours* (`done-nothing` on onboarding);
  index and hub labels: *Terminer — /cancel après un ajout*, *Terminer — /done après un ajout*, */done — aucune
  photo à terminer (sélection conservée)*, */done — brouillon en cours (étape à finir ou /cancel)*, */done — rien
  en cours*.
- Ended-mandate delta (story #869): photo — *Le mandat du bien [bien] est terminé. Cette photo n'a pas été
  enregistrée. Envoyez /photos pour choisir un autre bien.* + *Ajouter des photos*; position — *Le mandat du bien
  [bien] est terminé. La position n'a pas été enregistrée. Envoyez /position pour choisir un autre bien.* +
  *Capturer la position d'un bien*. *[bien]* is the listing's full identity, without its photo count or position
  status; both samples use *Appartement, Bastos · mandat n° 203 · Étienne Nkoulou · 150K FCFA / mois*. State captions:
  *Mandat terminé — photo refusée*, *Mandat terminé — position refusée*; index and hub label: *Mandat terminé*.
- Cancel-menu delta (PRD decisions 22–24): the bot menu gains the entry *Annuler l'ajout d'un bien* (`/cancel`) right
  after *Ajouter un bien* (`/add`) on every channel, menu order `/add`, `/cancel`, `/photos`, `/position` (where the
  channel supports pins), `/mandates`; `/done` stays typed only. The idle reply (linked KYC-verified agent, nothing in
  progress) is verbatim *Aucune action en cours à annuler. Envoyez /add pour ajouter un bien.* with an *Ajouter un
  bien* button. The existing replies are unchanged: onboarding *Brouillon supprimé : Location · Appartement · Yaoundé
  — Bastos. Aucun mandat n'a été créé. Envoyez /add ou Ajouter un bien pour recommencer.*; photos without a saved photo
  *Sélection annulée. Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.*; photos with saved photos the
  #852 finish reply (*Photo ajoutée à [bien].* / *N photos ajoutées à [bien].* + *Ouvrir Partner Central*,
  `finished-annuler`); position *Sélection annulée. Aucune position n'a été modifiée. Envoyez /position pour
  recommencer.* The menu entry sends `/cancel`, so each flow's `cancelled` state (and `finished-annuler`) renders it.
  State caption and index label: *Annuler — aucune action en cours*; hub label: *Annuler — aucune action en cours
  (réponse inactive)* (`cancel-idle`).


## Sample data (synthetic — PRIV-19)

No real person, owner, e-mail, phone number, property or map. E-mails use the reserved `.test` TLD; sample owner
answers use an obviously reserved `6 90 00 00 xx` pattern; the WhatsApp question and refusal examples are
libphonenumber's mobile example for the tenant's country in its national format (`6 71 23 45 67` for CM, `70 123 45
67` for SN), not real numbers; photos and maps are authored placeholder SVGs.

| Item | Values |
| --- | --- |
| Agent (linked, KYC-verified) | **Aïcha Tchoumi** (synthetic); registered city **Yaoundé**; covered neighbourhoods **Bastos, Biyem-Assi, Nlongkak** (3). Group sample: *Agence Bonanjo*, 4 members, sender *Aïcha T.* |
| Tenant formatting | FCFA, `dd MMM yyyy` → **15 janv. 2027**; conversation prices in the tenant's compact K/M/G form through `TenantFormatter.compactMoney` → **150K FCFA / mois**, **175K FCFA / mois**, **45M FCFA**, **165K FCFA / mois** (French decimal comma: 152,5K FCFA, 1,25M FCFA, 1,5G FCFA); full digits never shown in chat; price entry accepts the currency optionally in the tenant currency (*150 000*, *150 000 FCFA*, *150K FCFA*, *45 000 000*, *45 000 000 FCFA*, *45M FCFA*) and refuses a foreign currency (*150 000 EUR* → *Indiquez le montant en FCFA, ou sans devise.*); coordinates with a dot as on the existing Partner Central listing prototype |
| Rental — inside registered city | **Appartement, Bastos** (Yaoundé) · Location · Appartement · key facts entered as *3* (rooms tap), *2* (bathrooms tap), *120* (area typed alone, m² implied) → *3 pièces, 2 salles de bain, 120 m²* · loyer **150K FCFA / mois** (entered *150 000* without currency, or *150 000 FCFA*, or *150K FCFA*) · dépôt de garantie 2 mois · avance 1 mois · durée du bail 12 mois · disponible le **15 janv. 2027** (entered via *Autre date* `15/01/2027`; *Maintenant* on 18 déc. 2026 → `18 déc. 2026`, *1 mois* → `18 janv. 2027`, *3 mois* → `18 mars 2027`) · 2 placeholder photos (`photo-1.svg` séjour, `photo-2.svg` cuisine) · owner **Étienne Nkoulou**, `etienne.nkoulou@exemple.test`, `+237 6 90 00 00 42`. Edited-answer sample: rent **165K FCFA / mois**. |
| Key facts (story #783 samples) | Sample path: `facts` (*Combien de pièces ?*) → *3* → `facts-bathrooms` (*Combien de salles de bain ?*) → *2* → `facts-area` (*Quelle est la surface ? (en m²)*) → typed *120* → `rent`; recap *Pièces : 3*, *Salles de bain : 2*, *Surface : 120 m²*. *Passer* path: `facts` → `facts-bathrooms-skipped` → `facts-area-skipped` → `facts-skipped` (three skips, then *Loyer*); skipping all three leaves *Informations clés : Non renseignées* as in `recap-sale`. *5 et +* recap sample: same rental with *Pièces : 5 et +*, *Salles de bain : 2*, *Surface : 120 m²* (`recap-five-plus`). Invalid area sample: *100 mètres* → *Indiquez une surface en m², par exemple 120.* Edit sample: *Modifier* → *Informations clés* → *Passer* (rooms kept at 3) → *Passer* (bathrooms kept at 2) → typed *130* → *Informations clés mises à jour.*, recap *Pièces : 3*, *Salles de bain : 2*, *Surface : 130 m²* before *Confirmer*. |
| Sale — outside registered city | **Maison, Bonapriso** (Douala) · Vente · Maison · key facts skipped (*Non renseignées*) · no photos (*Aucune*) · prix de vente **45M FCFA** (entered *45 000 000* without currency, or *45 000 000 FCFA*, or *45M FCFA*) · owner **Mireille Ebongue**, `mireille.ebongue@exemple.test`, `+237 6 90 00 01 17`. Edited-answer sample: **50M FCFA** (entered *50M FCFA* → *Prix de vente mis à jour.*, updated recap with *Prix de vente : 50M FCFA*). Price refusals: *45 millions* → *Indiquez un prix de vente en chiffres, par exemple 45M FCFA.*; *45 000 000 EUR* → *Indiquez le montant en FCFA, ou sans devise.*; *900 000* → *Indiquez un prix d'au moins 1M FCFA.* |
| Owner WhatsApp (stories #793, #818 samples) | **Cameroonian tenant (CM):** national mobile example without its country code in the question and the refusal `6 71 23 45 67` (in production, invisible U+2060 word joiners inside the groups prevent Telegram from auto-linking the example); sample invalid answers `abc` (and `70 12` for the Senegalese variant); sample no-prefix answer `6 90 00 00 42` → photos prompt → `recap-whatsapp-no-prefix` with `Numéro WhatsApp : +237 6 90 00 00 42` and `Photos : Aucune`; a `+237`-prefixed answer is accepted as given (`photos` shows the typed `+237 6 90 00 00 42` → photo prompt). **Senegalese variant tenant (SN):** national example `70 123 45 67` at the question and in the refusal; synthetic owner e-mail `aida.diop@exemple.test` as the previous answer. **Tenant country without a mobile example:** question `Numéro WhatsApp du propriétaire :`, refusal `Ce numéro n'est pas un numéro mobile valide.`, synthetic owner e-mail `mariam.issa@exemple.test`; the prototype does not name the country, only the omitted-example copy. **Owner edit sample:** `Propriétaire` → `Étienne` → `Nkoulou` → `etienne.nkoulou@exemple.test` → typed `6 90 00 00 43` → `Réponse mise à jour.` → recap `Numéro WhatsApp : +237 6 90 00 00 43`. Phone numbers are libphonenumber's national mobile examples (CM, SN) or the reserved `6 90 00 00 xx` synthetic pattern; owners, e-mails and answers are synthetic. |
| Transaction change (samples) | **Vente → Location** keeps the sale's shared answers (Maison, Douala, Bonapriso, key facts skipped, Mireille Ebongue, no photos), clears the sale price, asks the rental terms (*175K FCFA / mois* — entered *175 000* —, dépôt 2 mois, avance 1 mois, bail 12 mois, disponibilité *15 janv. 2027* via *Autre date* `15/01/2027`), and shows the updated Location recap. **Location → Vente** keeps the rental's shared answers (Appartement, Yaoundé, Bastos, 3 pièces, 2 salles de bain, 120 m², Étienne Nkoulou, 2 photos), clears the rental terms, asks the sale price (*45M FCFA*) and shows the updated sale recap (*Prix de vente : 45M FCFA*, no rental line). Both samples use amounts, dates and owners already in this table. |
| Draft listings (position — all draft listings) | **Appartement, Bastos** · mandat n° **203** · Location · draft · owner **Étienne Nkoulou** · 150K FCFA / mois · **position non enregistrée** (*🔑 n° 203 · 150K · Étienne · Bastos*). **Appartement, Bastos** · mandat n° **208** · Location · draft · owner **Chantal Mbarga** · 175K FCFA / mois · **position non enregistrée** (similar property in the same neighbourhood; *🔑 n° 208 · 175K · Chantal · Bastos*). **Maison, Bonapriso** · mandat n° **197** · Vente · draft · owner **Mireille Ebongue** · 45M FCFA · **position enregistrée** (listed and selectable to replace its position; *🔑 n° 197 · 45M · Mireille · Bonapriso*). Partial-listing samples for `entry-partial` (AC4): mandat n° 203 without owner's first name (*🔑 n° 203 · 150K · Bastos*), mandat n° 204 without price (*🔑 n° 204 · Étienne · Bastos*), mandat n° 205 without neighbourhood (*🔑 n° 205 · 150K · Étienne*) — the same synthetic representative drafts as the photo chooser, mandate number always shown. The selection lists **all** the agent's draft listings, whatever their origin; the chosen label is echoed short, while the sole-listing body, pin request, replacement notice and confirmation keep the full identity and position status; `one-listing` shows the sole draft *Appartement, Bastos* (mandat 203); `no-eligible` assumes the agent has no draft listing at all. |
| Positions (synthetic, approximate) | Bastos pin **3.8925, 11.5114** (`map-bastos.svg`); outside-neighbourhood pin toward Biyem-Assi **3.8480, 11.4990** (`map-biyem.svg`); Bonapriso replacement pin **4.0471, 9.7032** (`map-bonapriso.svg`). Maps are abstract demo grids, not real maps. |
| Draft listings (photo upload — photo counts) | The same three drafts with photo counts, in ascending listing id order, each with its short chooser label (story #851): **Maison, Bonapriso** · mandat n° **197** · Mireille Ebongue · 45M FCFA · **20 photos / 20** (*🔑 n° 197 · 45M · Mireille · Bonapriso*; at the limit → `limit-selected`; `limit-selected-refused`: two refused photos → one new message, cap notice + *2 photos non enregistrées : limite de 20 photos atteinte.*); **Appartement, Bastos** · mandat n° **203** · Étienne Nkoulou · 150K FCFA / mois · **2 photos / 20** (*🔑 n° 203 · 150K · Étienne · Bastos*; `prompt` → `added`: one placeholder photo → *3 photos sur 20 enregistrées*; `count`: an album of two → one acknowledgement, *4 photos sur 20 enregistrées*; both start from the `prompt` excerpt at 2 photos / 20; `limit-reached` shows the 20th photo arriving on 203 in the same bound selection, and `limit-refused`: one more photo refused at 20 → the acknowledgement updated in place with *1 photo non enregistrée : limite de 20 photos atteinte.*); **Appartement, Bastos** · mandat n° **208** · Chantal Mbarga · 175K FCFA / mois · **0 photo / 20** (*🔑 n° 208 · 175K · Chantal · Bastos*; `prompt-similar`; `limit-refused-album`: 25 photos → one message ending *5 photos non enregistrées : limite de 20 photos atteinte.*). Partial-listing samples for `entry-partial` (AC4): mandat n° 203 without owner's first name (*🔑 n° 203 · 150K · Bastos*; 150K rental in Bastos, owner first name missing), mandat n° 204 without price (*🔑 n° 204 · Étienne · Bastos*; owner Étienne, Bastos), mandat n° 205 without neighbourhood (*🔑 n° 205 · 150K · Étienne*; 150K rental, owner Étienne) — synthetic representative drafts, mandate number always shown. Placeholder photos `photo-1.svg` (séjour) and `photo-2.svg` (cuisine); invalid sample `dossier.pdf` (6,2 Mo); `one-listing` assumes 203 is the sole draft; `no-eligible` assumes no draft listing at all. Finish samples (story #852): `finished`, `finished-annuler`, `finished-done` (story #854) and `finished-earlier-annuler` show one photo accepted since the choice (*Photo ajoutée à …*), `finished-many` two (*2 photos ajoutées à …*), `finished-cap` 18 on 203 (2 existing photos → 20; the accepted count since the choice, not the 20 total), `finished-cap-similar` 20 on 208 (0 → 20); `invalid-after-saved` and `save-failed-after-saved` reuse the one-photo selection (photo 1 accepted, then `dossier.pdf` / photo 2 failing). |

| Open mandates (story #853) | Twelve synthetic open mandates of agent **Aïcha Tchoumi**, newest first across all open mandates, across the four open statuses (`ASSIGNED`, `PENDING_APPROVAL`, `APPROVED`, `UNDER_OFFER`), Search and Listing, rent and sale, five per page. Page 1: **n° 216** Search Location, buyer **Sandrine**, Yaoundé [Bastos, Biyem-Assi, Nlongkak], 350K FCFA / mois (*🔍 n° 216 · 350K · Sandrine · Bastos +2*); **n° 214** Search Vente, buyer **Boris**, Douala [Bonamoussadi, Akwa], 60M FCFA (*🔍 n° 214 · 60M · Boris · Bonamoussadi +1*); **n° 208** Listing Location, owner **Chantal Mbarga**, Yaoundé Bastos, 175K FCFA / mois (*🔑 n° 208 · 175K · Chantal · Bastos*); **n° 203** Listing Location, owner **Étienne Nkoulou**, Yaoundé Bastos, 150K FCFA / mois (*🔑 n° 203 · 150K · Étienne · Bastos*); **n° 197** Listing Vente, owner **Mireille Ebongue**, Douala Bonapriso, 45M FCFA (*🔑 n° 197 · 45M · Mireille · Bonapriso*). Page 2: **n° 195** Listing Location, owner **Josiane**, Yaoundé Biyem-Assi, 225K FCFA / mois (*🔑 n° 195 · 225K · Josiane · Biyem-Assi*); **n° 193** Search Vente, buyer **Landry**, Yaoundé [Ekounou, Anguissa], 80M FCFA (*🔍 n° 193 · 80M · Landry · Ekounou +1*); **n° 191** Listing Location, owner **Carine**, Yaoundé Nlongkak, 120K FCFA / mois (*🔑 n° 191 · 120K · Carine · Nlongkak*); **n° 190** Search Location, buyer **Hervé**, Douala Akwa, 180K FCFA / mois (*🔍 n° 190 · 180K · Hervé · Akwa*); **n° 188** Listing Vente, owner **Inès**, Douala Bonapriso, 28M FCFA (*🔑 n° 188 · 28M · Inès · Bonapriso*). Page 3: **n° 186** Search Vente, buyer **Yannick**, Douala Bonamoussadi, 52M FCFA (*🔍 n° 186 · 52M · Yannick · Bonamoussadi*); **n° 185** Listing Location, owner **Nadia**, Yaoundé Bastos, 100K FCFA / mois (*🔑 n° 185 · 100K · Nadia · Bastos*). `few` keeps the five newest (216, 214, 208, 203, 197) with *5 mandats*; `page-clamped` assumes mandates 193 to 185 closed since the display and shows the current page 2 sur 2 of 6 mandates (row 195); `partial` uses representative rows **n° 204** Listing (no customer first name, *🔑 n° 204 · 150K · Bastos*), **n° 205** Listing (no price, *🔑 n° 205 · Étienne · Bastos*), **n° 206** Listing (no neighbourhood, *🔑 n° 206 · 150K · Étienne*) and **n° 207** Search (three neighbourhoods, *🔍 n° 207 · 350K · Sandrine · Bastos +2*); `mid-action` shows 3 mandates (208, 203, 197); `empty` assumes no open mandate; `no-partner-central` assumes a tenant without `partnerCentralUrl`. Closed, cancelled and not-yet-accepted mandates are never listed; the buyer/owner first names beyond the established owners, the new mandate numbers and all details are synthetic. |
| Seeds | Cities and neighbourhoods are from the tenant seed (`refdata/neighbourhood/CM.csv`): Yaoundé (81), Douala (117), Bamenda, Bafoussam, Kribi; Yaoundé names include Bastos, Biyem-Assi, Nlongkak, Ekounou, Ekié, Ekoudou, Ekoumdoum, Anguissa, Awae, Biteng, Briqueterie, Carrière; Douala names include Akwa, Bonanjo, Bonapriso, Bonamoussadi, Deïdo. |

**Handoff links in the static prototype** point to the existing standing prototype pages (production uses the
tenant's `partnerCentralUrl`): *Voir le mandat* → `../../../prototype/partner-central/v2/mandate.html?id=203`;
*Vérifier mon identité* → `…/v2/kyc.html`; *Ouvrir Partner Central* (unlinked) → `…/v2/telegram.html`; Partner
Central position fallback → `…/v2/listing/position.html?id=706`; the private-chat button links to
`https://t.me/ndopify_bot` (synthetic bot handle). Photo upload: *Ouvrir Partner Central* on `limit-selected` and
`limit-selected-refused` → `…/v2/listing/photos.html?id=197`, on `limit-reached`, `limit-refused` and the finish
replies for 203 (`finished`, `finished-many`, `finished-annuler`, `finished-earlier-annuler`, `finished-cap`) →
`?id=203`, on `limit-refused-album` and `finished-cap-similar` → `?id=208` (production uses
`{partnerCentralUrl}/listings/{id}/photos` for the chosen listing, omitted from the finish reply when the tenant has
no Partner Central URL, as recorded in assumption 14); the no-draft `no-eligible` fallback →
`…/v2/index.html` (production target recorded in assumption 14). Open mandates: each of the twelve sample mandate
buttons links to `../../../prototype/partner-central/v2/mandate.html?id=<numéro>` (`203`, `208`, `197`, `216`,
`214`, `195`, `193`, `191`, `190`, `188`, `186`, `185`; the `mid-action` sample repeats 208, 203 and 197;
production uses `{partnerCentralUrl}/mandates/{id}`); the bot menu's *Mes mandats* entry links to
`mandates.html?state=list`, the empty state's *Ajouter un bien* to `onboarding.html?state=entry`, and *Précédent* /
*Suivant* to the sibling `mandates.html?state=…` states of the same message.

## UX-4 — Critique record

**Tooling.** `impeccable context` ran on the PRD folder; `impeccable detect` ran on `index.html`, `onboarding.html`,
`position.html` and `assets/css/chat.css` (re-run after the story #750 sale-correction delta, again after the
story #783 key-facts delta, again after the story #793 WhatsApp country-code delta, again after the story #818
WhatsApp national-example delta, again after the story #817 bold-question / chosen-answer delta (95 onboarding
states), and again after the story #834 furnishing and amenities delta (113 onboarding states), the story #841,
#851 and #852 passes, the story #854 English-command / `/done` pass (115 onboarding, 30 photo, 19 position and 10
mandates states), the story #869 ended-mandate and #871 mandate-kind emoji passes, and the PRD decisions 22–24
cancel-menu pass (116 onboarding, 31 photo, 20 position and 10 mandates states)). On the story #793, #818 and #817 passes the detector also scanned the locally served pages
(`http://127.0.0.1:8766/…`), so the element-level rules (tiny-text, low-contrast, line length, etc.) ran on the
changed states and the hub. The detector was re-run in file mode and on the locally served pages
(`http://127.0.0.1:8767/…`) for the photo-upload delta (story #841), the short-label delta (story #851), the
*Terminer* delta (story #852) and the mandates-list delta (story #853), at 390x844, 768x900 and 1440x900 — see the
story #852 and #853 passes below — and for the mandate-kind emoji delta (story #871), in file mode only; the
cancel-menu pass (PRD decisions 22–24) ran both in file mode and on the locally served pages at 390x844, 768x900 and
1440x900.

The file-mode detector reports that element-level rules need a parsed page and do not run that way, so those were
checked with the served-page run and by hand against the token table and the rendered states.

**Detector findings on the final files.**

| Finding | Files | Disposition |
| --- | --- | --- |
| `overused-font` — Montserrat | all three pages | **Stands:** Montserrat is DESIGN.md's body face, as on every shipped Ndopify page. |
| `em-dash-overuse` (advisory: 108 / 168 / 20 em-dashes) | hub, onboarding, position | **Stands:** prototype state labels and the PRD's own sample place notation (*Yaoundé — Bastos*) use em dashes; the delta's labels (*Vente → Location — loyer demandé*, *Modifier une réponse — Vente*, *Informations clés — pièces*, *Modifier — propriétaire : numéro WhatsApp*) follow the same house punctuation. Copy follows PRD-004 §6/§7. Advisory only. |
| `flat-type-hierarchy` (earlier run) | onboarding, position | **Fixed:** the state-index title went from `--step-h4` to `--step-h3` and group headings from `--step-hint` to `--step-body`; absent from the final run. |
| `low-contrast` — 4.1:1 (#ffffff on #1d7edf), served-page run | onboarding (`recap-whatsapp-no-prefix`, `recap-edited-owner`, like the existing recap states) | **Stands:** the primary pill is DESIGN.md's documented brand exception (*Standing limitations*); no token change in this delta. |
| `line-length` — ~89 chars on 2 of 4 rendered lines, served-page run | hub (`index.html`) | **Stands:** the hub's intro and hint use the shipped `.hub-page` (60 rem) / `.page-intro` / `.hint` measure from `partner-central.css`, read-only for this prototype; it is demo chrome, not a product page, and was not introduced by this delta. |
| `tight-leading` — line-height 1.25x | `position.html` lines 89–91, 125 | **Stands:** untouched file, pre-existing; outside this delta. |
| `straggler` (advisory) | onboarding recap states (`recap-whatsapp-no-prefix`, `recap-edited-owner`) | **Stands:** the fixed 88 % message column and the existing recap copy produce single-word last lines (*Central.*, *2027*, *mandat.*) as in the approved `recap` states; the 390 px column was not widened for the delta. Advisory only. |

**Critique rubric (story #750 delta).** The eleven new states are excerpts built from the reviewed bubbles and
pills only. Walked at 390, 768 and 1440 px:

- *Sale picker (`recap-modify-sale`):* nine pills (eight fields + *Retour au récapitulatif*) is above the 4-item
  working-memory guideline, but it mirrors the approved Location picker (`recap-modify`, twelve pills) and groups
  the fields in the same two-column scan order; **stands** as the approved pattern, with no rental entry in the sale
  branch.
- *Sale price edit (`recap-edit-sale-price`, `recap-edited-sale`):* the question repeats the current price
  (*Actuel : 45M FCFA*), the confirmation (*Prix de vente mis à jour.*) names what changed, and the full recap
  follows before *Confirmer* — the same sequence as the approved rent edit (`recap-edited`).
- *Transaction change (`recap-change-transaction`, `recap-to-location`, `recap-to-sale`):* the question is the
  approved *Location ou vente ?*; the branch prompt is the approved question for that transaction; the updated
  recaps (`recap-to-location-recap`, `recap-to-sale-recap`) show the kept shared answers and only the chosen
  branch's terms (no rental line in the sale recap, no sale price in the location recap), so the agent can verify
  before confirming.
- *Sale price refusals (`sale-price-invalid`, `sale-price-foreign-currency`, `sale-price-below-minimum`):* each
  says in words what to send and repeats no other content; the layout is the approved `rent-invalid` sequence.
- No new finding needed a CSS fix; `chat.css`, `partner-central.css` and `prototype.js` are untouched by the delta.

**Critique rubric (story #783 key-facts delta).** The eleven new states and the modified states reuse the reviewed
bubbles and pills only, and were walked at 390, 768 and 1440 px:

- *Rooms and bathrooms prompts (`facts`, `facts-bathrooms`, `facts-bathrooms-skipped`, `facts-area`,
  `facts-area-bathrooms-skipped`, `facts-area-skipped`):* the same six-pill maximum as the approved `type` keyboard
  (rooms: five choices + *Passer*; bathrooms: four choices + *Passer*) and the single-*Passer* `photos` keyboard for
  the area; there is no free-text hint — the question carries the unit (*en m²*) and the refusal carries the example.
- *Invalid area (`facts-area-invalid`):* the approved `rent-invalid` three-bubble layout (question, typed reply,
  French refusal naming the unit and an example); no repeated question bubble, no colour-only cue.
- *Recap with 5 et + (`recap-five-plus`):* the same recap bubble and attestation as `recap`; *Pièces : 5 et +* is a
  text value, never colour or icon alone; skipped recap (`recap-sale`) still reads *Informations clés : Non
  renseignées*.
- *Edit path (`recap-edit-facts-rooms`, `recap-edit-facts-bathrooms`, `recap-edit-facts-area`, `recap-edited-facts`):*
  the same questions and buttons in edit mode; *Passer* is an outline pill, the two prompts with a walkable *Passer*
  carry it as a link; the confirmation (*Informations clés mises à jour.*) names what changed and the full recap,
  attestation and *Confirmer* / *Modifier* / *Annuler* follow before anything is created.
- No new finding needed a CSS fix; `chat.css`, `partner-central.css` and `prototype.js` are untouched by the delta.

**Critique rubric (story #793 WhatsApp country-code delta).** The thirteen new states and the two modified states
(`owner-whatsapp`, `recap-modify`) reuse the reviewed bubbles and pills only, and were walked at 390, 768 and
1440 px:

- *Question and refusals (`owner-whatsapp`, `owner-whatsapp-required`, `owner-whatsapp-invalid`):* the question
  and the refusal carry the same tenant-country example in the same place as the approved question and the
  `owner-email-invalid` refusal; the refusal is the approved three-bubble layout (question, typed reply, refusal)
  with no repeated question bubble and no colour-only cue; a blank answer keeps the required-field message and
  the draft stays on the question.
- *Tenant variants (`owner-whatsapp-other-country`, `owner-whatsapp-other-country-invalid`,
  `owner-whatsapp-no-example`, `owner-whatsapp-no-example-invalid`):* the same bubble and three-bubble layout;
  the captions name the tenant-country variant so the approver can tell which example (or omitted example) is
  shown; the no-example copy ends cleanly at the colon / period; no Cameroonian number appears in another tenant's
  state.
- *Accepted without prefix (`owner-whatsapp-no-prefix`, `recap-whatsapp-no-prefix`):* the typed answer moves the
  bot to the photo prompt (progress line `Étape 7 sur 8`), showing acceptance without an extra acknowledgement;
  the recap keeps the stored international format (*Numéro WhatsApp : +237 6 90 00 00 42*), and *Photos : Aucune*
  matches the skipped photo prompt in the same excerpt.
- *Edit path (`recap-edit-owner-firstname`, `recap-edit-owner-lastname`, `recap-edit-owner-email`,
  `recap-edit-owner-whatsapp`, `recap-edited-owner`):* *Propriétaire* is a link pill in the approved two-column
  picker; the edit walk re-asks the four owner questions with the same bubbles and the tenant-aware WhatsApp
  question (an invalid answer during the edit gets the same refusal as `owner-whatsapp-invalid` and keeps the
  edit on that question); the confirmation (*Réponse mise à jour.*) names that an answer changed and the full
  recap, attestation and *Confirmer* / *Modifier* / *Annuler* follow before anything is created.
- No new finding needed a CSS fix; `chat.css`, `partner-central.css` and `prototype.js` are untouched by the delta.

**Renders at 390, 768 and 1440 px (first pass).** No browser engine could start in this sandbox at the time:
Playwright's Chrome, Chrome for Testing, Chromium headless shell, WebKit and Firefox all abort before opening a page
(Chromium fails at `MachPortRendezvousServer` bootstrap; WebKit aborts; Firefox exits with `SIGABRT`), `qlmanage`
and Safari are unavailable and there is no display for `screencapture`; `bir doctor` reports only kit/skill checks.
To avoid
reviewing the CSS unrendered, each checked state was laid out with **WeasyPrint 70** (a real CSS layout/render engine,
no JavaScript) at 390, 768 and 1440 px — all states present at the time of that pass at 390 px, and default plus
representative states of both screens and the hub at 768 and 1440 px — with the page's `hidden` attribute lifted
for the chosen state and the stylesheet breakpoints evaluated for the target width. The states added after the
approver's review — similar listings (`pin-request-similar`, `saved-similar`), currency entry
(`rent-no-currency`, `rent-foreign-currency`, `sale-price-no-currency`) and availability choices
(`availability-now`, `availability-one-month`, `availability-three-months`, `availability-other`,
`availability-other-date`, `availability-bad-format`, `availability-out-of-range`) — reuse the reviewed
`pin-request`, `saved`, `rent`, `sale-price` and `availability` layouts; their longer labels use the existing
`.keys .btn` wrapping (`white-space: normal; overflow-wrap: anywhere`), so no new style was introduced.
WeasyPrint has no full flex fidelity and does not load the Google Fonts stylesheet, so the renders show the
declared fallbacks; the reviewer should still glance at 390 px and the JavaScript state switch in a real
browser.

**Story #750 sale-correction pass.** The browser engines were tried again (Playwright's Chromium headless shell,
Chrome for Testing and WebKit all abort at launch; no Chrome/Firefox/Safari install is available), so the delta was
rendered with **WeasyPrint 70** too. All eleven new states — `sale-price-invalid`,
`sale-price-foreign-currency`, `sale-price-below-minimum`, `recap-modify-sale`, `recap-edit-sale-price`,
`recap-edited-sale`, `recap-change-transaction`, `recap-to-location`, `recap-to-location-recap`, `recap-to-sale`,
`recap-to-sale-recap` — plus the two modified approved states (`recap-sale`, `recap-modify`) and the hub were laid
out at **390, 768 and 1440 px** with the chosen section's `hidden` lifted, the other states removed, and every
`@media (min-width/max-width)` block of both stylesheets evaluated and inlined for the target width (WeasyPrint 70
checks only the media type, not width, so the harness does the breakpoint selection). What the renders showed:

- at 390 px the two-column sale picker fits inside the phone column (*Informations clés* wraps on two lines as in
  `recap-modify`), the `recap-edited-sale` and converted recap bubbles wrap long values (e-mail, *Disponible à
  partir du*, *Informations clés*) without horizontal overflow, and the refusal states fit the approved
  three-message layout;
- at 768 px the single column, the 24 rem phone and the state index below it are unchanged; at 1440 px the phone
  sits left of the state index with the four header links; WeasyPrint lays the sticky aside out in flow and does
  not scroll it, so the long state index makes the 1440 px capture tall — a browser-fidelity note, not a layout
  change;
- no prototype defect was found in the delta, so no CSS was changed. The first harness pass had omitted the
  width breakpoints (mobile header not applied); the harness was corrected (inline media blocks) and the renders
  above are from the corrected pass.

WeasyPrint still shows the declared font fallbacks and does not run the JavaScript state switch; the reviewer
should still glance at the new states in a real browser.

Fixed from those renders:

- mobile header wrapped its links into several rows and pushed the logo off the hub at 390 px → the flow-switch
  links are hidden below 768 px, links never wrap, and gaps tighten on phones (header is one row with the logo at
  390 px on the hub and both screens);
- a bot bubble was narrower than its inline keyboard → `.msg--has-keys` stretches the bubble to the keyboard's 88 %
  column;
- *dossier.pdf* wrapped mid-word in the file bubble → file name `nowrap`;
- the recap field picker's two-column pills overlapped → paired rows (`keys__row`) with two equal pills per row and a
  full-width *Retour au récapitulatif*;
- the unlinked instructions were one dense paragraph → one paragraph per numbered step;
- empty chat area in the two menu states had a stray day chip → removed;
- side-by-side desktop layout (phone left, state index right from 960 px; state index below the phone at 390/768),
  hub two columns from 768 px, one column at 390 px — all checked for wrapping inside the 390 px column.

**Story #783 key-facts pass — real Chromium renders.** Playwright CLI's default channel still has no Chrome/WebKit
build, but the cached Playwright Chromium headless shell (`chrome-headless-shell` 159) launches with
`--single-process --no-zygote --disable-crash-reporter`, so this delta was rendered in a real browser engine rather
than WeasyPrint. All eleven new states, the modified key-facts states (`facts`, `facts-skipped`, `rent`, `resumed`,
`expired`, `recap-modify`) and the hub were captured at **390, 768 and 1440 px** with JavaScript on — the `?state=`
switcher shows the chosen state and the default `entry` render was checked without a query. What the renders showed:
at 390 px the rooms and bathrooms keyboards stack as full-width pills like `type`, the three-bubble invalid-area
refusal, the `5 et +` recap and the edit confirmation fit the phone column with no horizontal overflow, and the
state index follows below; at 768 px the single column and state index below are unchanged; at 1440 px the phone sits
left of the sticky state index and the hub cards reflow in two columns. No prototype defect was found in the delta,
so no CSS was changed. The external Google Fonts stylesheet may not load in an offline run (the declared fallback
then renders), and the sticky aside is checked by a browser glance on the full list.

**Story #793 WhatsApp country-code pass — real Chromium renders.** The cached Playwright Chrome for Testing
(`chromium-1255`) launched headless for this delta, and the prototype was served locally (read-only) for the
renders and the served-page detector run. All thirteen new states — `owner-whatsapp-required`,
`owner-whatsapp-invalid`, `owner-whatsapp-other-country`, `owner-whatsapp-other-country-invalid`,
`owner-whatsapp-no-example`, `owner-whatsapp-no-example-invalid`, `owner-whatsapp-no-prefix`,
`recap-whatsapp-no-prefix`, `recap-edit-owner-firstname`, `recap-edit-owner-lastname`, `recap-edit-owner-email`,
`recap-edit-owner-whatsapp`, `recap-edited-owner` — plus the modified states (`owner-whatsapp`, `recap-modify`),
reviewed neighbours (`recap`, `recap-sale`, `owner-email-invalid`, `rent-invalid`), the default `entry` render and
the hub were captured at **390, 768 and 1440 px** with JavaScript on. What the renders showed: every state
renders alone (one visible `[data-screen-state]`, the matching state-index link marked `aria-current="page"`),
no state or the hub has horizontal overflow or overlapping hub cards at 390/768/1440 px; at 390 px the longer
question/refusal captions and the two-line labels wrap inside the phone column and the recap values wrap inside
the bubble; at 768 px the single column and the state index below are unchanged; at 1440 px the phone sits left
of the sticky state index and the hub cards reflow in two columns. The `recap-modify` link pill measures the same
46 px height as the adjacent `Photos` span (paired rows stay aligned). No prototype defect was found in the
delta, so no CSS was changed. As in the #783 pass, the external Google Fonts stylesheet may not load offline and
the sticky aside is checked by a browser glance on the full list.

**Story #818 WhatsApp national-example pass.** `impeccable context` ran on the PRD folder and `impeccable detect`
scanned the four files again (identical to the baseline: 7 pre-existing anti-patterns — `overused-font` on all
three pages and `tight-leading` on the untouched `position.html` — plus the same 3 advisories; the delta adds no
file-mode finding) and the locally served pages at **390x844, 768x900 and 1440x900** for all nine updated states,
the AC4/AC5/AC6 neighbours (`photos`, `recap-sale`) and the unchanged no-example states
(`owner-whatsapp-no-example`, `owner-whatsapp-no-example-invalid`), plus the hub. The served-page run repeats only
the standing findings (`overused-font`, `em-dash-overuse`, `low-contrast` on the primary pill of the recap states,
the hub's `line-length`, the page-intro `straggler` « synthétiques » at 390 px and the recap's existing « 2027 » /
« Central. » / « mandat. » single-word lines); no finding lands on the new national-example question or refusal
bubbles. Real Chromium renders (Playwright's cached Chrome for Testing `chromium-1255`, headless) were captured with
JavaScript on at **390, 768 and 1440 px** for every updated state, the neighbours, the default `entry` render and
the hub: each state renders alone (one visible `[data-screen-state]`, the matching state-index link
`aria-current="page"`) and no page or state scrolls horizontally at the three widths; the national example stays
whole on one line inside the bubble (the `&nbsp;` groups prevent a mid-number break), the longer CM question and
refusal wrap inside the 390 px bubble as before, at 768 px the single column and state index below are unchanged,
and at 1440 px the phone sits left of the sticky state index and the hub cards reflow in two columns. No prototype
defect was found in the delta, so no CSS, JS, caption or hub note was changed. As before, the external Google Fonts
stylesheet may not load offline (the declared fallback renders) and the sticky aside is checked by a browser
glance on the full list.

**Story #817 bold-question / chosen-answer pass.** `impeccable context` ran on the PRD folder and `impeccable detect`
scanned the four files again (the same 7 pre-existing anti-patterns — `overused-font` on all three pages and
`tight-leading` on the untouched `position.html` — plus the same 3 advisories; the delta adds no file-mode finding)
and the locally served pages at **390x844, 768x900 and 1440x900** for the changed and representative states (`entry`,
`city`, `facts-bathrooms`, `availability-now`, `availability-other`, `sale-price`, `owner-whatsapp`,
`owner-whatsapp-invalid`, `photos`, `photos-skipped`, `photos-attached`, `recap`, `recap-modify`,
`recap-edit-facts-rooms`, `recap-edit-owner-whatsapp`, `recap-edited`, `recap-edit-answer-kept`, `recap-to-location`,
`confirm-failed`, `handoff`, `cancelled`, `expired`, `resumed`, `draft-exists`, `type-more`) and the hub. The
served-page run repeats only the standing findings (`overused-font`, `em-dash-overuse`, `low-contrast` 4.1:1 on the
primary pill where one is present — `photos-attached`, `recap`, `recap-edited`, `confirm-failed`, `handoff`,
`draft-exists`, the documented brand exception — and the recap stragglers `2027` / `Central.` / `mandat.`); the
advisory `straggler` also flags the `?` of the bold availability question at 390 px, the unchanged French spacing
before `?` and approved copy. No finding lands on the bold question lines, the `Réponse : <label>` lines or the new
state. Real Chromium renders (Playwright's cached Chrome for Testing `chromium-1255`, headless) were captured with
JavaScript on at **390, 768 and 1440 px** for every changed and representative state and the hub, and all **95**
states were measured at the three widths: each renders alone (one visible `[data-screen-state]`, the matching
state-index link `aria-current="page"`), no page or state scrolls horizontally, no JavaScript error occurs, and the
default `entry` state is readable with JavaScript off. Computed styles confirm the question `<strong>` at weight 700
against body 400 and the `Réponse :` line at 400; the `.msg__meta` line keeps its existing 600 label style and hint
size. At 390 px bold questions, `Réponse : <label>` lines and the added `recap-edit-answer-kept` excerpt wrap inside
the bubble; at 768 px the single column and the state index below are unchanged; at 1440 px the phone sits left of
the sticky state index and the hub cards reflow in two columns. Critique rubric: the bold question is the single
emphasis inside the bubble and the regular `Réponse :` line sits under it without competing; the progress/title line,
confirmations, acknowledgements, refusals, notice, recap, attestation and handoff keep their existing weight;
navigation/utility taps leave the message text unchanged without keys (`recap-modify`, `confirm-failed`, `handoff`,
`photos-skipped`); the new `recap-edit-answer-kept` excerpt shows the earlier answer kept beside the new one and its
caption names the rule; no new component or variant is proposed (DS-2 — the bold is text emphasis in the prototype's
chat chrome). No prototype defect was found in the delta, so `chat.css`, `partner-central.css` and `prototype.js`
are unchanged.

**Standing limitations.** White on `primary` is 4.12:1 (DESIGN.md documents the brand primary and hover; not
"fixed" here). The 390 px render shows the state index after the phone; at 768 px the layout is a single centred
column and the index follows; at 1440 px the phone and sticky state index sit side by side. No horizontal scroll path
is designed in: bubbles, pills, code and long e-mails wrap (`overflow-wrap: anywhere`), media are capped at 100 %,
and no fixed width exceeds 14.5 rem.

**Story #834 furnishing and amenities pass.** `impeccable context` and `impeccable detect` ran on `onboarding.html` and
`index.html`; renders via `impeccable shot` at 390 × 844 (full page), 768 × 1024 and 1440 × 900 of
`amenities-water-ticked`, `amenities-electricity-ticked`, `amenities-access`, `recap-modify` and `recap-modify-sale`.
Findings: the detector repeats the standing *overused-font* (Montserrat is DESIGN.md's body face — stands) and the
em-dash advisory (state captions use the existing `—` naming convention — stands). Render: the longest pills
(*Piste accessible à pied seulement*, *Compteur électrique individuel*) wrap to two centred lines inside their full-
width pill at 390 px with no overflow; at 768 and 1440 px they sit on one line. *Comment accède-t-on au bien ?*
wrapped its `?` alone at 1440 px — fixed with a non-breaking space in the four new asking lines. The rental
*Modifier* grid keeps two pills per row; *Informations clés* and *Disponible à partir du* wrap to two lines at 390 px
as before. The `✓ ` text prefix stands against the "glyph as icon" rule: Telegram buttons carry text only, and the
tick is what the agent will see. Critique rubric: each toggle tap keeps the conversation one message long (no
noise), *Passer* → *Valider* makes the next step visible without a hint, and the recap's
`Équipements : Non renseignés` makes a skip visible before confirmation.

**Story #841 photo-upload pass.** `impeccable context` ran on the PRD folder; `impeccable detect` scanned
`photos.html`, `index.html`, `onboarding.html`, `position.html` and `assets/css/chat.css` in file mode, and the
locally served (read-only) `photos.html` states at 390x844, `photos.html` default at 768x900 and 1440x900,
`index.html` at 390x844 and 1440x900, and the updated menu states (`onboarding.html?state=menu`,
`position.html?state=menu`, `position.html?state=unsupported-menu`) at 390x844. Findings: `overused-font`
(Montserrat — DESIGN.md's body face — stands); `low-contrast` 4.1:1 on the primary pill where one is present
(`limit-selected`, `limit-reached`, `no-eligible`, `unsolicited-photo`: *Ouvrir Partner Central* / *Ajouter des
photos*) — DESIGN.md's documented brand exception, stands; `tight-leading` (line-height 1.25x) on the long listing
pills of `entry` and `one-listing` — the shipped `.btn` style, the same finding as the approved `position.html`
chooser — stands; `line-length` ~88 chars on the page intro at 768/1440 px — the shipped `.page-intro` measure from
`partner-central.css`, demo chrome shared with the other pages — stands. Advisories: `em-dash-overuse` (state
captions and listing labels follow the house `—` convention — stands); `straggler` « synthétiques » on the page
intro at 390 px and « Central. » on `limit-reached` at 390 px — the same copy and 88 % column as the approved pages
— stand. Real Chromium renders (Playwright's cached headless shell, headless) were captured with JavaScript on at
**390, 768 and 1440 px** for all 16 states and the hub: every state renders alone (one visible
`[data-screen-state]`, the matching state-index link `aria-current="page"`), no page or state scrolls horizontally
at the three widths, no JavaScript error occurs, the default `entry` state is readable with JavaScript off, and the
flow switch (`entry` → `prompt` → `cancelled` → `entry`) updates the state, the title and `aria-current`. Computed
styles confirm the `<strong>` asking lines at weight 700 against body 400. At 390 px the long listing pills, the
request and acknowledgement bubbles wrap inside the phone column; the updated bot menu and the pin-less menu fit
one column; the header with four flow links stays on one row at 768 and 1440 px; the hub's 12 cards do not overlap
at any width. Critique rubric: the chooser lists all drafts in id order with the photo count in words (no
colour-only cue); the request and the acknowledgement repeat the chosen listing's full identity with its count, so
the thread reads without scrolling back; the cap notice names the listing and offers exactly two actions (*Ouvrir
Partner Central*, *Annuler*); the invalid refusal keeps the selection and stays retryable; nothing offers removing,
reordering or choosing a cover (AC10). No prototype defect was found, so `chat.css`, `partner-central.css` and
`prototype.js` are unchanged.

**Story #851 short-label pass (both `/photos` and `/position`, regular-weight preview).** `impeccable context`
ran on the PRD folder; `impeccable detect` scanned `photos.html`, `position.html` and `index.html` in file mode
and reports only the standing findings: `overused-font` (Montserrat is DESIGN.md's body face — stands) and the
advisory `em-dash-overuse` (the state captions and hub text keep the house `—` convention — stands); the delta
adds no finding, and the one new rule in `assets/css/chat.css` (`.keys .btn--choice { font-weight: 400; }`) is
not flagged. Real Chromium renders (Playwright's cached Chrome for Testing `chromium-1255`, headless) were
captured with JavaScript on at **390, 768 and 1440 px** for `photos.html` (`entry`, `entry-partial`,
`one-listing`, `prompt`, `prompt-similar`, `limit-selected`), `position.html` (`entry`, `entry-partial`,
`one-listing`, `pin-request`, `pin-request-similar`, `pin-request-replace`, `saved`, `saved-similar`, `replaced`,
`save-failed`) and the hub; all 20 `photos.html` states and all 18 `position.html` states were measured at the
three widths: every state renders alone (one visible `[data-screen-state]`, the matching state-index link
`aria-current="page"`), no page or state scrolls horizontally, no JavaScript error occurs, and each default
`entry` stays readable with JavaScript off. Computed styles confirm the chooser labels at weight 400 against
*Annuler* and every other chat pill at 600 on both screens (the regular-weight preview, AC8). Render finding —
button label wrapping at 390 px: the prototype's phone column leaves chooser pills 286 px, so at 390 px
*n° 203 · 150K · Étienne · Bastos*, *n° 208 · 175K · Chantal · Bastos* and *n° 197 · 45M · Mireille · Bonapriso*
wrap to two centred lines inside the pill (46 → 66 px) on both screens; at 768 and 1440 px the pills are 315 px
wide and all three labels fit one line (46 px) at weight 400, *Bonapriso* included; it **stands**: every character
of the four details stays visible (no clipping, no ellipsis, `scrollWidth = clientWidth` on every button and no
horizontal overflow), the wrap is the shipped `.btn` typography/padding and the shared `.keys .btn`
`white-space: normal`, not restyled (DS-1/DS-2), and Telegram wraps inline button labels the same way — the
shortened label replaces a 3–4-line cut-off label with one or two readable lines. The three `entry-partial` labels
(*n° 203 · 150K · Bastos*, *n° 204 · Étienne · Bastos*, *n° 205 · 150K · Étienne*) fit on one line each at 390 px
on both screens. The hub's updated photo and position notes and the two new `entry-partial` links fit their cards
at 390 and 1440 px; at 768/1440 px the phone sits left of the sticky state index and the hub cards reflow in two
columns. Limitation recorded (AC8): the Bot API has no font-weight option and Telegram's client draws inline
button text in its own weight; `btn--choice` is a prototype-only view of the plain-text label, the server sends
plain text with no bold markup, and the gain in Telegram comes from the shorter label. Critique rubric: both
choosers carry the four differentiators in a fixed order with the mandate number first; the tapped echo repeats
the exact short label (both prefixed with `🔑 ` since story #871) while the bot's reply keeps the full identity with its photo count or position status, so
the thread still reads without scrolling back; `entry-partial` shows no empty or doubled separator and the mandate
number always present; the regular-weight label stays legible on the shipped pill fill (same text-default on
background-info contrast, far above 4.5:1). No prototype defect was found in the delta; `partner-central.css`
and `prototype.js` are unchanged.


**Story #852 Terminer pass (`photos.html`, `index.html`).** `impeccable context` ran on the PRD folder; `impeccable
detect` scanned `photos.html`, `index.html` and `assets/css/chat.css` in file mode and the locally served pages at
**390x844, 768x900 and 1440x900** for the changed and new states (`added`, `count`, `limit-reached`, `limit-refused`,
`limit-refused-album`, `limit-selected`, `limit-selected-refused`, `invalid`, `invalid-after-saved`, `save-failed`,
`save-failed-after-saved`, `finished`, `finished-many`, `finished-annuler`, `finished-earlier-annuler`,
`finished-cap`, `finished-cap-similar`, `cancelled`) and the hub. File mode repeats only the standing findings:
`overused-font` (Montserrat is DESIGN.md's body face — stands) on both pages and the `em-dash-overuse` advisory
(state captions keep the house `—` convention — stands); the delta adds no finding and no CSS rule. The served-page
run repeats only the standing findings: `low-contrast` 4.1:1 on the primary *Ouvrir Partner Central* pill
(DESIGN.md's documented brand exception — stands), the page intro's `line-length` ~88 chars at 768/1440 px and its
`straggler` « synthétiques » at 390 px (shipped `.page-intro` measure — stands), the approved cap copy's `straggler`
« Central. » on the cap states and the finish replies after it — stands (same copy and 88 % column as the approved
`limit-reached`), the existing recap/expiry stragglers, and the `em-dash-overuse` advisory. One new advisory: the
`straggler` « Terminer). » on the hub's *demande et ajout* note at 390 px — stands (the shipped `.hub-note` hint
size and measure, shared with the other hub notes; the text stays readable and the link sits below). Real Chromium
renders (Playwright's cached Chrome for Testing `chromium-1255`, headless) were captured with JavaScript on at
**390, 768 and 1440 px** for the new states and the changed ones, and all **28** `photos.html` states were measured
at the three widths: every state renders alone (one visible `[data-screen-state]`, the matching state-index link
`aria-current="page"`, `document.title` from `data-title`), no page or state scrolls horizontally, no JavaScript
error occurs, and the default `entry` stays readable with JavaScript off. The flow links resolve: `added` →
`finished`, `count` → `finished-many`, `limit-reached` / `limit-refused` → `finished-cap`, `limit-refused-album` →
`finished-cap-similar`, `invalid-after-saved` / `save-failed-after-saved` → `finished`, `prompt` → `cancelled`.
Assertions confirm *Terminer* is the cancel-slot button on `added`, `count`, `limit-reached`, `limit-refused`,
`limit-refused-album`, `invalid-after-saved` and `save-failed-after-saved`, and *Annuler* stays on `entry`,
`entry-partial`, `one-listing`, `prompt`, `prompt-similar`, `limit-selected`, `limit-selected-refused`, `invalid`,
`save-failed`; `cancelled` keeps the no-photo sentence and `unsolicited-photo` today's guidance. Computed styles
confirm the *Terminer* pill stays the shipped `.btn--outline` at weight 600 and the finish reply's *Ouvrir Partner
Central* is the primary pill; the tapped acknowledgement is rendered without `msg--has-keys` / `.keys`. The hub's
13 cards do not overlap at 390, 768 or 1440 px, carry 28 unique `photos.html?state=` links and no horizontal
overflow. Critique rubric: the ambiguous *Annuler* is gone once a photo is saved — the button says *Terminer*, the
line says *Envoyez d'autres photos, ou touchez Terminer.* and finishing announces *Photo ajoutée à [bien].* /
*N photos ajoutées à [bien].* naming the listing in full, so the agent sees the photos are kept and can open the
listing's photos page; the count is the accepted-since-choice count (1, 2, 18, 20 samples) and never the listing
total; without any saved photo the button is still *Annuler* and the no-photo reply is unchanged (AC4); a refusal
after a saved photo keeps the selection with *Terminer* (AC5); a photo sent after finishing gives today's guide
(AC6). No prototype defect was found in the delta, so `chat.css`, `partner-central.css` and `prototype.js` are
unchanged.

**Story #853 open-mandates pass (`mandates.html`, `index.html`, menu sheets).** `impeccable context` ran on the
PRD folder; `impeccable detect` scanned `mandates.html` and `index.html` in file mode and the locally served
(read-only) pages at **390x844, 768x900 and 1440x900**: all ten `mandates.html` states, `index.html`, and the
updated menu states (`onboarding.html?state=menu`, `photos.html?state=menu`, `position.html?state=menu`,
`position.html?state=unsupported-menu`). File mode and the served runs repeat only the standing findings:
`overused-font` (Montserrat is DESIGN.md's body face — stands), `low-contrast` 4.1:1 on the primary
*Ajouter un bien* pill of `empty` (DESIGN.md's documented brand exception on the primary pill — stands), the
advisory `em-dash-overuse` (state captions and the hub keep the house `—` convention — stands), the page intro's
`straggler` « synthétiques » at 390 px (the
shipped `.page-intro` measure shared with the other screens — stands), one new advisory `straggler` « (optionnel) »
on the `mid-action` onboarding meta line at 390 px (the approved `Étape 4 sur 8 · Informations clés (optionnel)`
label reused verbatim — stands), and the hub notes' existing stragglers; the delta adds no blocking finding and no
CSS rule. Real Chromium renders (Playwright's cached Chrome for Testing `chromium-1255`, headless) were captured
with JavaScript on at **390, 768 and 1440 px** for all ten states, the hub and the updated menu states: every state
renders alone (one visible `[data-screen-state]`, the matching state-index link `aria-current="page"`,
`document.title` from `data-title`), no page or state scrolls horizontally, no JavaScript error occurs, the
default `list` state is readable with JavaScript off, all buttons are at least 44 px high with no clipped label,
and the flow links resolve (`list` → `page-2` → `page-3` → `page-2` → `list`; `empty` → `onboarding.html?state=entry`;
menu entries to `onboarding.html?state=entry`, `photos.html?state=entry`, `position.html?state=entry`,
`mandates.html?state=list`). At 390 px the prefixed labels (`📋` at the time of this pass, `🔑` / `🔍` since story #871) wrap to one or two centred lines inside the pill with every
character visible (the same shipped `.btn` wrap as the story #851 chooser labels); the `Précédent` / `Suivant` row
fits two pills on one line; at 768 and 1440 px the phone sits left of the sticky state index and the hub's 15 cards
reflow in two columns (10 unique `mandates.html?state=` links, no overlap). Critique rubric: the list is one bot
message updated in place by *Suivant* / *Précédent* (same `/mandates` bubble above, no new agent bubble; the count
and page line always match the rows shown); each mandate button carries the four differentiators with the mandate
number first and no status or kind in words (the prefix gives the kind since story #871), so Search and Listing mandates (rent and sale) mix in one newest-first list
without a second list to choose from; the total is written in words (*12 mandats · page 1 sur 3*, *5 mandats*) and
five or fewer show no page number or page buttons; *Précédent* and *Suivant* are labelled in words (no icon-only
navigation); `empty` says why the list is empty and offers *Ajouter un bien*; `no-partner-central` says the list is
unavailable and points to Partner Central without showing a mandate or a dead link; `partial` never shows an empty
or doubled separator and always keeps the mandate number; `page-clamped` shows the current total and the last page
instead of an error. No prototype defect was found in the delta, so `chat.css`, `partner-central.css` and
`prototype.js` are unchanged.

**Story #854 English-command / `/done` pass.** `impeccable context` ran on the PRD folder; `impeccable detect`
scanned `index.html`, `onboarding.html`, `photos.html`, `position.html`, `mandates.html` and `assets/css/chat.css`
in file mode and repeats only the standing findings: `overused-font` (Montserrat is DESIGN.md's body face — stands)
on all five pages
and the advisory `em-dash-overuse` (state captions keep the house `—` convention — stands); the delta adds no
finding and no CSS rule. Real Chromium renders (`impeccable shot`, cached Chrome for Testing, JavaScript on) were
captured at **390, 768 and 1440 px** for the new and changed states — `menu`, `entry`, `unlinked`, `unverified`,
`group`, `draft-exists`, `cancelled`, `done-draft`, `done-nothing` on `onboarding.html`; `menu`, `cancelled`,
`finished-annuler`, `finished-done`, `done-nothing` on `photos.html`; `menu`, `unsupported-menu`, `cancelled`,
`done-nothing` on `position.html`; `menu` and `mid-action` on `mandates.html`; and the hub. Each render shows one
visible state with the matching state-index link marked `aria-current="page"`; the four menu sheets list *Ajouter un bien* `/add`, *Ajouter des photos*
`/photos`, *Capturer la position d'un bien* `/position` and *Mes mandats* `/mandates` (last; the pin-less
`unsupported-menu` omits `/position`) with the French descriptions, `/add` fits on one line beside its description
at 390 px, and no menu entry exists for `/cancel` or `/done`; `mid-action` on `mandates.html` names `/add` in its
caption and keeps the pending question above; the
`finished-done` and `/cancel` finish bubbles repeat the listing in full with the single *Ouvrir Partner Central*
pill; the `done-nothing` photos and position states keep the pending prompt or pin request with its *Annuler* pill
and put the plain *Aucune photo à terminer.* reply under the `/done` bubble; `done-draft` keeps the step 4 rooms
keyboard; `done-nothing` on onboarding fits its two restart pills; the longer captions (*Commande /done — aucune
photo à terminer (sélection conservée)*, *Commande /done — brouillon en cours (étape à finir ou /cancel)*) wrap
inside the phone column at 390 px with no horizontal overflow, no cut label and no clipped bubble, and at 768 and
1440 px the page keeps the single centred column and the phone-left / sticky state-index-right layout. No prototype
defect was found in the delta, so `chat.css`, `partner-central.css` and `prototype.js` are unchanged. Critique
rubric: the menu names one command per entry and every bot message names the English command while the menu
descriptions, buttons and replies stay French (AC1, AC5); `/done` with nothing to finish says nothing was lost and
names one next step in French while the pending selection or draft keeps its own keyboard and nothing is deleted
(AC7, AC10); `/done` after a saved photo names the photos kept with *Ouvrir Partner Central* and no *Annuler*
(AC6); the `/cancel` states keep what they did before with the English command name (AC3, AC9).

**Story #869 ended-mandate pass.** `impeccable detect` on `index.html`, `photos.html` and `position.html` repeats only
the standing findings (`overused-font`, advisory `em-dash-overuse`). Real Chromium renders (`playwright-cli`) of both
`mandate-ended` states at **390, 768 and 1440 px**, beside `left-draft` and `expired`: one visible state, its
state-index link current, no horizontal overflow, no clipped bubble or pill, pills at least 46 px high. With JavaScript
off each page shows its default `entry`; the two new states, un-hidden in a scratch copy without the script, render
the same. All 185 hub state links resolve. Critique rubric: the reply names the cause, what was not saved and one next
step, in words only. One wording finding stands for the approver: *mandat* is said twice before the verb (*Le mandat
du bien Appartement, Bastos · mandat n° 203 · …*), kept as briefed. As with `left-draft`, the button opens the shared
`entry` sample, which still shows n° 203; production leaves it out (AC1).

**Story #871 mandate-kind emoji pass.** `impeccable detect` scanned `mandates.html` and `index.html` in file mode and
repeats only the standing findings: `overused-font` (Montserrat is DESIGN.md's body face — stands) and the advisory
`em-dash-overuse` (house `—` convention — stands). Real Chromium renders of `list`, `page-2` and `partial` were captured
at 390, 768 and 1440 px: `🔑` and `🔍` are legible and distinct in shape and colour on the pill. At 390 px every
button of the seven changed states has the same height as with `📋`, so the labels wrap as before, with no clipped
label and no horizontal scroll. The same checks ran on `photos.html` and `position.html`, where `🔑 ` is new text on a
label that had no prefix, with the same standing detector findings. At 390 px `entry`, `entry-partial` and
`one-listing` and every tapped echo keep the height they had without the prefix: at most two lines, fully visible, no
horizontal scroll. At 768 and 1440 px one label, *🔑 n° 197 · 45M · Mireille · Bonapriso*, now takes two lines in the
button and its echo instead of one; it stands, nothing being cut and the wrap being the shipped `.btn` one. No defect
was found in the delta and no CSS rule changed.

**Cancel-menu delta pass (PRD decisions 22–24).** `impeccable context` ran on the PRD folder; `impeccable detect`
scanned `onboarding.html`, `photos.html`, `position.html`, `mandates.html` and `index.html` in file mode, and the
locally served pages at **390x844, 768x900 and 1440x900** for the changed states (`onboarding.html?state=menu`,
`onboarding.html?state=cancel-idle`, `photos.html?state=menu`, `position.html?state=menu`,
`position.html?state=unsupported-menu`, `mandates.html?state=menu`), the hub and the state indexes. File mode repeats
only the standing findings: `overused-font` (Montserrat is DESIGN.md's body face — stands) on the five product pages,
and the advisory `em-dash-overuse` (state captions keep the house `—` convention — stands). The served-page run
repeats only the standing findings: `overused-font`, the shipped `.page-intro` `line-length` ~88 chars on
`photos.html?state=menu` at 768/1440 px (the same shipped measure already recorded for the hub and photo pages —
stands), and the page-intro stragglers — the delta adds no blocking finding and no CSS rule. Real Chromium renders
(`impeccable shot`, cached Chrome for Testing, JavaScript on) were captured at **390, 768 and 1440 px** for the
changed states and the hub: one visible state per page with the matching state-index link `aria-current="page"`, no
horizontal overflow, no clipped bubble or pill; the menu entry *Annuler l'ajout d'un bien* sits right after *Ajouter
un bien* on every menu, on one line beside `/cancel` at 390 px; the pin-less `unsupported-menu` lists four entries
(`/add`, `/cancel`, `/photos`, `/mandates`); the idle reply bubble and its *Ajouter un bien* pill fit the 390 px
column; at 768 px the single column and the state index below are unchanged; at 1440 px the phone sits left of the
sticky state index and the hub cards reflow in two columns. All 177 states are linked from the hub and each state
index matches its page's states; every internal link resolves (0 broken). Critique rubric: every menu state names the
French entry with its English command beside it and leaves `/done` out; the idle reply says in words that nothing is
in progress and offers one next step (*Ajouter un bien*), in the same secondary pill as `cancelled` and `expired`;
the existing cancellation states stay unchanged and now also read as the menu entry's reply; no new component, token,
CSS or JS is proposed.

## UX-5 — Walkthrough personas

- **Jordan (confused first-timer).** Sees one short question per message, a progress line (`Étape 3 sur 8 ·
  Quartier`) and an example wherever the format is not obvious (amount, area, date). Optional steps say *(optionnel)*
  and offer *Passer*; key facts are three short prompts — buttons for rooms and bathrooms, a typed value in m²
  with the example repeated only on a refusal. The question is bold while the progress line, the confirmation line
  and *Reprenons : …* stay regular; a choice answered by button keeps its `Réponse : <label>` under the question, so
  scrolling back reads as a list of questions and answers. The recap repeats every answer as entered and quotes the
  attestation before *Confirmer*; *Modifier* opens a labelled picker instead of free-text editing. The map's Partner
  Central steppers use a `role="progressbar"`; in a text channel there is no stepper to label — the progress is text
  inside the bot message, read in order by the screen reader.
- **Sam (keyboard / screen reader).** Each state is a `<section>` with a visible `<h2>` caption naming the state;
  the transcript is an ordered list; every action is a real anchor (focus ring from `.focus-visible`, ≥ 44 px
  target); static choices are plain text, not fake controls; the composer and phone chrome are decorative
  (`aria-hidden`). The bold question is real `<strong>` text, not colour or size alone, and the regular
  `Réponse : <label>` line reads right after it. Status and errors are written in words (*position enregistrée*,
  *Photo refusée*, *Ce champ est obligatoire.*). The header menu and state-index links are ordinary links.
- **Casey (distracted mobile user).** One 390 px column, one primary pill per message at most, actions full width
  within thumb reach, no hover-only affordance. Leaving mid-flow keeps the draft; coming back offers *Reprendre*;
  `/cancel` or expiry says exactly what was lost and offers the restart. A failed confirmation keeps the answers
  and offers *Réessayer*. A choice tap leaves the question and its chosen answer in place, so the thread still reads
  without a separate agent bubble; typed answers stay the agent's own message. On site, choosing the listing is an
  explicit first step, so a stray pin can never land on a property by accident.
- **Photo upload and position capture (story #841; short chooser labels story #851; story #852 *Terminer*).**
  *Jordan* (confused first-timer) reads each bot message in the same three parts: the label (*Ajouter des photos* /
  *Capturer la position d'un bien*), the listing named in full with its photo count or position status, then the
  request; the chooser button carries only `🔑` (story #871) and the four details that tell two properties apart
  (*🔑 n° 203 · 150K · Étienne · Bastos*) at regular weight so the prototype previews the plain-text label, a tapped
  listing is echoed by
  that same short label, and the bot's reply (request, acknowledgement, replacement notice, confirmation) repeats
  the listing in full with its count or status so nothing has to be remembered. Once a photo is saved, the
  acknowledgement's button reads *Terminer* and the line says *Envoyez d'autres photos, ou touchez Terminer.*;
  tapping it replies *Photo ajoutée à [bien].* / *N photos ajoutées à [bien].* with *Ouvrir Partner Central*, so
  the agent knows the photos are kept and where to find them; before any saved photo the button stays *Annuler*.
  *Sam* (keyboard / screen reader) meets either
  chooser as real anchors whose labels carry the `🔑` prefix (story #871), the mandate number, compact price, owner's first name and
  neighbourhood in text (a missing detail omitted with its separator, the mandate number always present), and the
  full identity with its photo count or position status stays in the bot's messages; the count is always written
  (*3 photos sur 20 enregistrées*), never a bar alone; the refusal, cap, left-draft, replacement and failure states
  say what happened in words, and *Terminer* is a real anchor like *Annuler* and *Ouvrir Partner Central*. *Casey*
  (distracted mobile user) reads each chooser button on a phone without its
  details being cut off, sees one thing to tap at a time, the cap and the left-draft refusal each offer the next
  step (*Ouvrir Partner Central* or *Ajouter des photos*), and an invalid file or a failed save keeps the selection
  so the photo can be sent again without re-choosing the listing; the position status is no longer squeezed onto the
  button (*position enregistrée* / *position non enregistrée*), it sits in the bot's request or confirmation right
  after the tap.
- **Open mandates (story #853).** *Jordan* (confused first-timer) finds *Mes mandats* in the bot menu and
  `/mandates`; the bot reply opens with the title *Mes mandats en cours*, the total and the page, then one labelled
  button per mandate with the same emoji prefix and four details as the `/photos` and `/position` choosers, so the mandate number
  and the customer, price and neighbourhood are read in a fixed order; *Suivant* and *Précédent* sit under the
  list and update the same message, so the thread does not grow with one message per page; five or fewer hide
  pagination altogether; the empty state says so and offers *Ajouter un bien*; a tenant without Partner Central
  reads a plain refusal instead of a dead button. *Sam* (keyboard / screen reader) gets a real anchor for each
  mandate (its visible text carries the mandate number, compact price, customer first name and neighbourhood,
  missing details omitted with their separator), real anchors for *Précédent* / *Suivant* and *Ajouter un bien*,
  the total and page number in text beside the buttons, and a bot bubble that names the page before the keyboard;
  the `🔑` / `🔍` prefix (story #871) is text inside the anchor, not a colour cue, and is the only cue to the
  mandate's kind, read by its emoji name; the static sample pills of `partial`
  and `page-clamped` are plain spans, not fake controls. *Casey* (distracted mobile user) reads every `🔑` / `🔍` label
  fully at 390 px on one or two lines with no clipping, one mandate per full-width pill, pagination in one row
  under the list, the tap opening the mandate's Partner Central page in one step, and the pending onboarding
  question still above the list when she checks her mandates mid-action.

- **English command names and `/done` (story #854).** *Jordan* types `/done` and the first sentence *Aucune photo à
  terminer.* tells them nothing was lost, followed by one next step (send a photo, send the location pin, finish the
  current step, or `/add` / `/photos`); once a photo is saved `/done` ends the selection like *Terminer* and says how
  many photos were kept. *Sam* reads the English command names in the menu and in every bot message while the menu
  descriptions and buttons stay French; each command is the agent's `msg--me` bubble followed by a plain bot reply,
  the pending selection or draft keeps its own keyboard, and `/cancel` is the single way out of a draft or
  selection. *Casey* on a phone still gets the same French *Annuler* and *Terminer* buttons; the previous French
  commands stay accepted as unlisted aliases, so nothing breaks for an agent used to them.

- **Mandate-kind emoji (story #871).** *Jordan* and *Casey* tell a Listing mandate (`🔑`) from a Search mandate (`🔍`)
  at the start of each button, before reading its details. *Sam* hears the emoji's name at the start of the link; no
  word gives the kind, as decided for this story. The `/photos` and `/position` choices and the tapped echoes start
  with the same `🔑`, so a listing's mandate looks the same in all three lists.
- **Cancel from the menu (PRD decisions 22–24).** *Jordan* finds *Annuler l'ajout d'un bien* in the bot menu right
  under *Ajouter un bien*, taps it instead of typing a command, and when nothing is pending reads *Aucune action en
  cours à annuler. Envoyez /add pour ajouter un bien.* with one *Ajouter un bien* button, so the silence no longer
  reads as a broken bot. *Sam* meets the menu entry as a real link with the same visible label and `/cancel` command
  as the typed command; the idle reply is a plain bot bubble with one named link, and a `/cancel` with a pending action
  renders the same reply as before. *Casey* on a phone reaches `/cancel` with one tap from the menu right below
  `/add`, and the idle reply names what was not in progress and gives one next step.

## Assumptions and questions for the approver

1. **DS-2 — chat chrome is channel representation.** The Telegram frame (phone bar, bubbles, inline keyboard layout,
   bot menu sheet, location bubble, decorative composer) is not a Ndopify product component; it applies the design
   tokens and the shipped pill button to the channel UI. No new Ndopify component or variant is proposed. Confirm
   this reading of the design system for a messaging surface.
2. **Authored microcopy** listed under *Copy*: confirm the wording, in particular *Reprendre / Recommencer*, the
   neighbourhood no-match sentence mirroring the city sentence, the position messages (replaced, outside the
   neighbourhood, save failed, cancelled, expired), the `unavailable` state sentence, and the story #750 sale lines
   (*Nouveau prix de vente ? Actuel : 45M FCFA*, *Prix de vente mis à jour.*, *Modifier une réponse — Vente*), and
   the story #783 key-facts lines (*Indiquez une surface en m², par exemple 120.*, *Informations clés mises à jour.*,
   the new state captions and *Pièces : 5 et +*), and the story #793 WhatsApp lines (the tenant-country question and
   refusal, *Réponse mise à jour.*, the new state captions) and the story #818 national-example copy
   (*Ex. : 6 71 23 45 67*, *Exemple : 6 71 23 45 67*, *Ex. : 70 123 45 67*, *Exemple : 70 123 45 67*).
3. **Step numbering** stays `Étape X sur 8` for every sub-question inside a numbered step (e.g. step 5 asks *Loyer*,
   *Dépôt de garantie*, *Avance*, *Durée du bail*, *Disponible à partir du* one at a time, still step 5; the
   availability choice and an *Autre date* entry stay Étape 5, then the next question is Étape 6). Say if you
   prefer sub-steps such as 5a/5b.
4. **Sale branch and sale correction (story #750).** `sale-price` shows the Vente branch at the *Prix de vente*
   question as an excerpt after *Vente*; type, city, neighbourhood, key facts and owner questions share the Location
   states' wording. `recap-sale`'s *Modifier* now links to the sale picker `recap-modify-sale` (*Transaction*, *Type
   de bien*, *Ville*, *Quartier*, *Informations clés*, *Prix de vente*, *Propriétaire*, *Photos*, *Retour au
   récapitulatif* — no rental terms); the Location picker `recap-modify`'s *Transaction* links to
   `recap-change-transaction`. Confirm the authored sale wording: *Nouveau prix de vente ? Actuel : 45M FCFA*,
   *Prix de vente mis à jour.*, updated sale price *50M FCFA* (mirroring the *165K FCFA* rent-edit sample), and the
   transaction-change samples (*Vente → Location* keeps the sale's shared answers and asks *175K FCFA / mois*, dépôt
   2 mois, avance 1 mois, bail 12 mois, disponibilité 15 janv. 2027; *Location → Vente* keeps the rental's shared
   answers and asks *45M FCFA*). Points to confirm: (a) the sale picker keeps the *Photos* pill, consistent with
   `recap-modify` and the full PRD-004 recap, although photos are deferred in the #750 implementation slice;
   (b) *Quartier* in the sale picker links to the shared Douala state `neighbourhood-other-city` (the sale sample is
   in Douala), as *Quartier* in `recap-modify` links to `neighbourhood`; (c) in the two converted recaps
   (`recap-to-location-recap`, `recap-to-sale-recap`) *Confirmer* is a static pill because the sample handoff states
   cover only the two canonical samples (*Appartement, Bastos · Location* and *Maison, Bonapriso · Vente*), while
   *Modifier* opens that branch's picker; (d) the prototype remains the full PRD-004 8-step design (`Étape X sur
   8`, photos and the 48 h//cancel line included), while the #750 implementation slice omits the photos step and
   numbers the flow 7 steps per its acceptance criteria.
5. **`unavailable`** is assumed to be a failed save of an answer (service unavailable, answer not stored, retry);
   adjust the wording or drop it if the intended meaning of the screen table's *unavailable* differs.
6. **Partner Central handoff links** use the standing v2 prototype's sample mandate (203), KYC, Telegram and GPS
   pages as stand-ins; production uses the tenant's own URLs and the created mandate id.
7. **"Voir le mandat"** hands off to the mandate page, not the listing (PRD decision 6); no listing URL is shown in
   the chat.
8. **No message or notification to the owner**: the owner exists only as fields entered by the agent and shown in
   the recap; the prototype includes no owner-facing state.
9. **Key facts delta (story #783).** Confirm the authored lines (*Indiquez une surface en m², par exemple 120.*,
   *Informations clés mises à jour.*), the recap label *Pièces : 5 et +* for the `5+` rooms bucket (bathrooms offer
   *1* to *4* only), the sample edit path (`recap-edit-facts-rooms` → *Passer* → `recap-edit-facts-bathrooms` →
   *Passer* → `recap-edit-facts-area` → typed *130*: *Passer* keeps rooms 3 and bathrooms 2, area becomes *130 m²*),
   and the progress-line difference: the prototype keeps the full PRD-004 design (`Étape 4 sur 8 · Informations clés
   (optionnel)`) while the #783 server slice counts six steps and answers `Étape 3 sur 6 · Informations clés
   (optionnel)`.
10. **WhatsApp country-code delta (story #793).** Confirm: the tenant-country examples are libphonenumber's mobile
    example for the tenant's country (in the national format since story #818: `6 71 23 45 67` for CM, `70 123 45
    67` for SN, omitted when the country has no mobile example — see item 11); the Senegalese and no-example
    variants are synthetic placeholders (previous answer e-mails `aida.diop@exemple.test`,
    `mariam.issa@exemple.test`; SN invalid sample `70 12`; the
    no-example country is not named in the UI, only the omitted-example copy); the owner edit path walks the four
    owner prompts as the server slice does (*Modifier* → *Propriétaire* → *Prénom* → *Nom* → *E-mail* → *Numéro
    WhatsApp*), with the server's existing generic confirmation *Réponse mise à jour.* and sample `6 90 00 00 43`;
    `recap-modify-sale`'s *Propriétaire* stays a static pill (the owner prompts are shared with the rental edit
    walk and the sale recaps already show *Numéro WhatsApp : +237 6 90 00 01 17* in international format);
    `recap-whatsapp-no-prefix` shows *Photos : Aucune* because its sample path skips the photo prompt; and the
    new state captions and index labels listed under *Copy*.
11. **WhatsApp national-example delta (story #818).** Confirm: the question and refusal show the tenant country's
    national mobile example **without** its country code (`6 71 23 45 67` for CM, `70 123 45 67` for SN; omitted
    when the country has no mobile example), as plain text and never a link; in production the server inserts
    invisible word-joiner characters (U+2060) inside the example digit groups so Telegram does not render the
    example as a tappable phone/call link, while the visible text stays exactly the copy — the prototype shows the
    visible text only (with `&nbsp;` between the groups, as before) and records the convention here. No new state
    was added: AC4's `+`-prefixed accepted number is the existing `photos` state's typed `+237 6 90 00 00 42` →
    photo prompt; the sale owner questions share the same owner-whatsapp bubbles and `recap-sale` keeps the
    international format; AC3's Senegalese accepted number follows the same international recap convention as
    `recap-whatsapp-no-prefix`; an invalid answer during the owner edit reuses `owner-whatsapp-invalid`'s refusal on
    `recap-edit-owner-whatsapp`. State captions, index labels, `index.html`, CSS and JS are unchanged; the recap
    keeps showing the stored number in international format.
12. **Bold-question and chosen-answer delta (story #817).** Confirm: (a) the exact answer line `Réponse : <label>`
    (one space after the colon) appended as a new regular line to the bot's question message, which stays bold and
    loses its keyboard; typed answers leave the question untouched and stay the agent's bubble. (b) The bold asking
    text includes an example sharing the line (*Quel est le loyer mensuel ? Ex. : 150K FCFA*, *Numéro WhatsApp du
    propriétaire : Ex. : 6 71 23 45 67*), the whole draft-resume line (*Reprendre ou recommencer ? Recommencer
    efface ce brouillon.* — its consequence shares the prompt line), the optional photos prompt, the edit picker
    (*Que voulez-vous modifier ?*) and *Autres types de bien :*; progress/title lines, the confirmation *Disponible à
    partir du … .*, *Reprenons : …*, the draft summary, acknowledgements, refusals/errors, photo count/limit/invalid
    notices, recap, attestation, expiry/cancellation, unavailable/failed confirmation and handoff stay regular as
    before. (c) *Autre type* on the property-type prompt is treated as navigation into *Autres types de bien :* —
    keyboard removed, no `Réponse :` line — because it opens another list and the server slice's category-first type
    prompt has only *Retour*; *Retour* likewise appends nothing. The server slice's category prompt (*Résidentiel* /
    *Commercial*) is not drawn separately because the approved full-design prototype predates it; it follows the same
    bold-question + `Réponse : <label>` rule. (d) Utility taps (*Modifier*, *Confirmer*, *Passer* on the photos
    prompt, *Retour au récapitulatif*, etc.) append nothing: the prototype shows the tapped message with its keyboard
    removed and unchanged weight, with no agent bubble (`recap-modify`, `recap-modify-sale`, `confirm-failed`,
    `handoff`, `handoff-sale`, `photos-skipped`). (e) `expired` shows the old rooms question edited with `Réponse : 3`
    (the tapped answer) and the unchanged regular expiry reply; `unavailable` keeps `Bastos` as a typed neighbourhood
    search bubble and the unchanged regular error. (f) The new representative state `recap-edit-answer-kept`
    (caption/index label *Modifier — l'ancienne réponse reste, la nouvelle est enregistrée*) shows the earlier
    `Location ou vente ?` answer kept (`Réponse : Location`), the picker answer (`Réponse : Transaction`) and the new
    `Location ou vente ?` prompt's answer (`Réponse : Vente`) before the sale price prompt — 95 onboarding states;
    `position.html` and the PRD README/index are unchanged.
13. **Furnishing and amenities delta (story #834).** Approved by the user on 2026-12-21, (a)–(e) confirmed as written: (a) the proposed asking lines *Quel accès à l'eau ?
    (plusieurs choix possibles)*, *Quel accès à l'électricité ? (plusieurs choix possibles)* and *Comment accède-t-on
    au bien ?*, and the typed-answer refusal *Choisissez une ou plusieurs réponses avec les boutons.* (re-sent with the
    question and the ticks kept; the earlier copy of the question loses its keyboard). (b) *Valider* drawn as the
    primary pill and *Passer* as outline, both in the last position. (c) The building sale is labelled *Immeuble
    entier*, as the server's sale offer label; the property-type list of this approved prototype still shows
    *Immeuble* (it predates the category-first slice). (d) A single tap ticks one choice; the `amenities-water`
    → `amenities-water-ticked` link jumps to two ticks to show the plural answer in one step. (e) The key-facts edit
    walks area → *Meublé ?*; *Passer* keeps *Non meublé* (`recap-edited-facts`). 113 onboarding states.
14. **Photo-upload delta (story #841).** Confirm: (a) the authored lines and labels listed under *Copy* — the chooser
    and sole-listing prompts (*Choisissez le bien parmi tous vos biens en brouillon :*, *Choisissez le bien :*), the
    photo-count format `N photos / 20` in the listing label and `(N photos / 20)` in the request and cap notice
    (`0 photo / 20` and `1 photo / 20` singular, `2 photos / 20`, `20 photos / 20`), the acknowledgement *Photo
    ajoutée à [bien].* / *N photos ajoutées à [bien].* followed by *N photos sur 20 enregistrées. Envoyez d'autres
    photos, ou /cancel pour terminer.* (the count is the listing's updated total including existing photos; one
    acknowledgement message per batch, updated in place; the line, the *Annuler* button and the finish reply are
    changed by story #852 — assumption 17), the refusal *Photo refusée : envoyez une image de 5 Mo au plus.* (the
    onboarding sentence without *, ou passez*), the cap *Vous avez atteint la limite de 20 photos. Pour
    en ajouter d'autres, complétez dans Partner Central.* (the onboarding sentence with *Continuez ; vous pourrez
    compléter* adapted), the no-draft sentence, the unsolicited, left-draft, save-failure, cancelled and expired
    sentences, and the state captions and index labels. (b) The chooser lists drafts in ascending listing id order
    (197, 203, 208 — AC2), unlike `position.html`'s sample order; a tapped listing is echoed as its short identity
    (`Type, Quartier · mandat n° N`) as `position.html` does, and *Annuler* / restart buttons append nothing
    (#817). (c) **Unsolicited-photo precedence:** a photo sent with no chosen listing and not at the onboarding
    photo step — including while an onboarding draft sits at another step — attaches to nothing and receives the
    `unsolicited-photo` reply (*Aucune photo n'a été enregistrée. Sélectionnez d'abord un bien avec Ajouter des
    photos.* + *Ajouter des photos*), replacing #751's current-prompt reply for that case, per PRD-004 §6 ("a photo
    with no chosen listing and no onboarding photo step attaches to nothing and the bot explains how to add"); the
    onboarding photo step (`onboarding.html` `photos*`) is unchanged. (d) **Partner Central targets:** chosen listing
    → `../../../prototype/partner-central/v2/listing/photos.html?id=[id]` in the sample (production
    `{partnerCentralUrl}/listings/{id}/photos`); no-draft fallback → `…/v2/index.html`, assumed production
    `{partnerCentralUrl}` (the agent's Partner Central home) — to confirm; when the tenant has no
    `partnerCentralUrl`, *Ouvrir Partner Central* is omitted (no state is drawn without it). (e) Access gating
    reuses the onboarding `unlinked`, `unverified`, `group` states and copy unchanged (as `position.html` does):
    `/photos` answers with the same refusals; the approved onboarding `unlinked` state keeps its *Ouvrir Partner
    Central* link to the telegram page, whereas production's unlinked reply has no URL button — no new copy is
    authored. (f) `limit-reached` is shown as an excerpt without its earlier request message: the bound selection
    continues from 203's 2 photos / 20 until the 20th photo; further images store nothing and return the same cap
    notice, with no photo request (superseded by story #848, item 15: a refused photo now updates the batch
    acknowledgement with the refused count). (g) The bot menu state of `onboarding.html` and the menu states of
    `position.html` (including the pin-less `unsupported-menu`, which lists *Ajouter un bien* and *Ajouter des
    photos* only, since `/photos` is on every channel) gain *Ajouter des photos*, and the clickable header flow link
    *Photos* is added on the three screens and the hub; no other state changes. `photos.html` has 19 states (three
    added by story #848, item 15).
15. **Photo-upload refused-at-the-cap delta (story #848).** Confirm: the refused paragraph *1 photo non enregistrée :
    limite de 20 photos atteinte.* / *N photos non enregistrées : limite de 20 photos atteinte.* appended as the last
    paragraph of the batch acknowledgement (and of the cap notice when the batch has not accepted a photo yet), the
    three new states and their captions and index labels listed under *Copy*, and that #841's per-photo cap notice
    for a photo refused at 20 is replaced: a refused photo updates the held acknowledgement in place (or sends the
    cap notice once as the batch acknowledgement) with no new message while the edit succeeds. `photos.html` and
    `index.html` only; CSS and JS unchanged.
16. **Photo and position chooser short-label delta (story #851).** Labels prefixed with `🔑 ` by #871, assumption 21.
    Confirm: (a) the short chooser button label
    on both `/photos` and `/position`: `n° <mandat> · <prix compact> · <prénom du propriétaire> · <quartier>`,
    mandate number first, the neighbourhood last; the property type, the word *mandat*, the owner's last name and
    the photo count or position status are absent from the button; the compact price uses the tenant formatter's
    `compactNumber` (tenant decimal separator, K/M/G, no currency, no `/ mois`) — samples *n° 197 · 45M · Mireille ·
    Bonapriso*, *n° 203 · 150K · Étienne · Bastos*, *n° 208 · 175K · Chantal · Bastos*. (b) A missing owner's first
    name, price or neighbourhood is omitted with its separator, the mandate number always shown — representative
    `entry-partial` state in both `photos.html` and `position.html`, samples *n° 203 · 150K · Bastos*, *n° 204 ·
    Étienne · Bastos*, *n° 205 · 150K · Étienne* (synthetic drafts, not the three main samples). (c) A sole draft
    listing uses the same short button label on both screens, while its message body keeps the full identity with
    its photo count or position status; the agent's tapped echo repeats the short button label it tapped, and the
    bot's following messages (photo request, acknowledgements, cap notice, left-draft refusal; pin request,
    replacement notice, confirmations, errors) keep the chosen listing's full identity and its photo count or
    position status verbatim (AC5, AC6). (d) The `entry`, `one-listing` and tap-echo labels change on both screens;
    the listings offered, their ascending listing id order, *Annuler*, the callback action, the binding, the
    following messages and every other Telegram message (onboarding included) are unchanged (AC7). (e) **Bold
    limitation:** the server sends the label as plain text with no bold markup; the Bot API has no font-weight
    option and Telegram's client applies its own weight to inline button text. The prototype renders the chooser
    labels at regular weight through the named prototype-only modifier `.keys .btn--choice { font-weight: 400; }`
    in `assets/css/chat.css` (used on both screens, every other pill unchanged) as a view of that plain text; this
    is not a typography change to production and no production code may try to remove Telegram's weight. (f)
    `photos.html` has 20 pre-rendered states (19 before this delta) and `position.html` has 18 (17 before); both new
    `entry-partial` states have their captions, state-index links and hub links, and `index.html`'s photo and
    position hub notes describe the short labels; no other file or state changes.
17. **Terminer delta (story #852).** Confirm: (a) once at least one photo has been saved since the choice, the
    acknowledgement and every later refusal (invalid file, save failure, limit reached) show *Terminer* in the
    cancel-slot position (same `btn--outline` pill, label only); below 20 photos the acknowledgement line reads
    *Envoyez d'autres photos, ou touchez Terminer.*; at the 20-photo cap the approved total/cap copy stays and only
    the button becomes *Terminer*. (b) Tapping *Terminer*, sending `/cancel` or tapping an earlier *Annuler* after
    at least one saved photo ends the selection and replies *Photo ajoutée à [bien].* (one) / *N photos ajoutées à
    [bien].* (plural), where N is the photos accepted since the choice (the selection's batch count), not the
    listing's total — `finished-cap` shows 18 for 203 (2 existing → 20) and `finished-cap-similar` 20 for 208 (0 →
    20); the reply carries only *Ouvrir Partner Central* (`{partnerCentralUrl}/listings/{id}/photos`, omitted when
    blank) with no total line, refused-at-cap paragraph or *Annuler* button, and the tapped message's keyboard is
    removed. (c) The states with no saved photo keep *Annuler* and today's behaviour (chooser `entry`,
    `entry-partial`, `one-listing`; request `prompt`, `prompt-similar`; 20-photo limit notice `limit-selected`,
    `limit-selected-refused`; first-photo refusals `invalid`, `save-failed`; `cancelled` keeps *Sélection annulée.
    Aucune photo n'a été modifiée. Envoyez /photos pour recommencer.*), and `unsolicited-photo` keeps today's
    guidance after finishing (AC6). (d) Eight representative states were added (`finished`, `finished-many`,
    `finished-annuler`, `finished-earlier-annuler`, `finished-cap`, `finished-cap-similar`, `invalid-after-saved`,
    `save-failed-after-saved`) plus the state-index and hub links; `photos.html` has 28 states; `onboarding.html`,
    `position.html`, `chat.css`, `partner-central.css`, `prototype.js` and the PRD README are unchanged. (e) The
    earlier *Annuler* button is represented by `finished-earlier-annuler` (the prompt message with its keyboard
    removed, the saved photo and acknowledgement, then the finish reply); stale keyboards on earlier messages behave
    as Telegram leaves them, while the story's server slice decides finish vs cancel from whether at least one
    photo was accepted in the current selection.
18. **Mandates-list delta (story #853).** Confirm: (a) the authored copy — the list title *Mes mandats en cours* and
    count line *12 mandats · page 1 sur 3* (or *N mandats* alone when five or fewer; *1 mandat* singular), the page
    buttons *Précédent* / *Suivant* (outline pills, both updating the same message — `page-2` and `page-3` are that
    message, with no new agent bubble), the empty reply *Vous n'avez aucun mandat en cours.* with *Ajouter un bien*
    (primary), and the dedicated refusal of a tenant without `partnerCentralUrl`: *La liste de vos mandats n'est
    pas disponible dans cette conversation. Consultez vos mandats dans Partner Central.* (no button, no mandate;
    the menu sheet still lists *Mes mandats*). (b) The label is the #851 short label prefixed with `📋 ` (prefix
    replaced by #871, assumption 21, which also prefixes the `/photos` and `/position` chooser buttons; plain text
    inside the button — the Bot API has no icon slot); a missing customer first name, price or neighbourhood is
    omitted with its separator and the mandate number always stays; several neighbourhoods show the first plus
    the count of the others (*Bastos +2*, *Bonamoussadi +1*). (c) The bot menu lists *Mes mandats* / `/mandates`
    last, after *Ajouter un bien*, *Ajouter des photos* and *Capturer la position d'un bien* (omitting `/position`
    on the pin-less channel), on every screen's menu sheet, and the header gains the flow link *Mandats*. (d) The
    sample order is creation date descending, with mandate numbers descending (216 → 185) so the order reads on the
    buttons; page 1 keeps *n° 203* and *n° 197* from the story's proposed display among the five; 12 mandates fill
    3 pages (5/5/2); `few` uses the five newest; `page-clamped` assumes mandates 193–185 closed since the display
    and shows *6 mandats · page 2 sur 2*; `mid-action` shows 3 mandates (208, 203, 197) under the pending
    `/add` question; `partial` uses representative mandates 204–207 (no first name, no price, no
    neighbourhood, three neighbourhoods); `no-partner-central` names no link and shows no mandate. (e) Access denial
    reuses the onboarding `unlinked`, `unverified`, `group` states and copy (as `/photos` and `/position` do) and is
    not redrawn; a list read failure is not specified and has no state. `mandates.html` has 10 states; label to
    confirm: *Mes mandats en cours* and the count/page wording.
19. **English command-name and `/done` delta (story #854).** Confirm: (a) The typed bot commands are `/add`,
    `/cancel`, `/done`, `/photos`, `/position` and `/mandates`; the bot menu lists *Ajouter un bien* (`/add`),
    *Ajouter des photos* (`/photos`), *Capturer la position d'un bien* (`/position`) and *Mes mandats* (`/mandates`,
    story #853) in that order with the French descriptions unchanged; `/cancel` and `/done` were typed only, with no
    menu entry (PRD decision 22 later adds the *Annuler l'ajout d'un bien* `/cancel` entry right after `/add` —
    assumption 22; `/done` stays typed only). (b) The previous French commands `/ajouter` and `/annuler` keep working, unlisted, as aliases
    of `/add` and `/cancel` (settled with the user); they appear in no menu entry, bot message, caption or index
    label. (c) `/done` after at least one saved photo in `/photos` behaves like tapping *Terminer* (#852):
    selection ended, photos kept, reply *Photo ajoutée à [bien].* / *N photos ajoutées à [bien].* with *Ouvrir
    Partner Central* (omitted when the tenant has no Partner Central URL), no *Annuler*, the tapped message's
    keyboard removed (`finished-done`). (d) `/done` with nothing to finish deletes and submits nothing and replies
    *Aucune photo à terminer.* followed by the contextual next step — *Aucune photo à terminer. Envoyez une photo
    du bien, ou /cancel pour annuler la sélection.* (`photos.html` `done-nothing`, pending selection kept with its
    *Annuler* keyboard); *Aucune photo à terminer. Envoyez la position du bien : pièce jointe › Position, ou
    /cancel pour annuler la sélection.* (`position.html` `done-nothing`, pending capture kept); *Aucune photo à
    terminer. Terminez l'étape en cours, ou envoyez /cancel pour abandonner le brouillon.* (`onboarding.html`
    `done-draft`, draft and current step kept with its keyboard); *Aucune photo à terminer. Envoyez /add pour
    ajouter un bien, ou /photos pour ajouter des photos.* (`onboarding.html` `done-nothing`, with *Ajouter un
    bien* and *Ajouter des photos* pills). (e) `/cancel` keeps today's behaviour with the English name: onboarding
    `cancelled` discards the draft (*Brouillon supprimé : Location · Appartement · Yaoundé — Bastos. Aucun mandat
    n'a été créé. Envoyez /add ou Ajouter un bien pour recommencer.*); the pending `/position` and `/photos`
    selections clear without change (`cancelled` on both screens); a `/photos` selection with saved photos keeps
    them with the #852 finish reply (`finished-annuler`, state id kept from #852, bubble and caption now `/cancel`).
    (f) Every bot message naming a command names the English one; the French buttons (*Annuler*, *Terminer*,
    *Ajouter un bien*, *Ajouter des photos*) and the menu descriptions are unchanged (AC1, AC5). (g) Access denial
    (`unlinked`, `unverified`, `group`) is unchanged and shared by every command; the `<command>@<bot>` form and
    any letter case are server parsing with no prototype state (AC4). (h) Counts: `onboarding.html` 115 states
    (+`done-draft`, `done-nothing`), `photos.html` 30 (+`finished-done`, `done-nothing`), `position.html` 19
    (+`done-nothing`) and `mandates.html` 10 (no new state: its menu sheet and the `mid-action` caption now name
    `/add`); captions, state-index links and hub links are added for each new state; `chat.css`,
    `partner-central.css` and `prototype.js` are untouched.
20. **Ended-mandate delta (story #869).** Confirm: (a) when the chosen listing's mandate has ended (closed or
    cancelled) and the agent then sends a photo or a location, nothing is saved, the selection is cleared and the bot
    gives the new reply of *Copy* — one wording for both ends, with no other bubble. (b) *Cette photo* rather than
    *Aucune photo*: photos saved earlier in the same selection stay on the listing. (c) A listing that has left draft
    and whose mandate has also ended keeps today's `left-draft` reply. (d) The choosers keep their approved
    rendering; which listings they offer is server behaviour (AC1, AC2, AC3, AC5) with no new state. (e) Counts:
    `photos.html` 31 states and `position.html` 20 (+`mandate-ended` each), with their state-index and hub links;
    `onboarding.html` (115) and `mandates.html` (10), every earlier state, `chat.css`, `partner-central.css` and
    `prototype.js` are untouched.
21. **Mandate-kind emoji delta (story #871).** Confirm: (a) In the mandate list a Listing mandate's button starts with
    `🔑 ` and a Search mandate's with `🔍 `, for rent and for sale alike, on every page of the list; both replace the
    single `📋 ` of assumption 18 (b). (b) The rest of each label, the order, the paging, the links and the layout are
    unchanged; no legend and no kind in words are added, so the emoji is the only cue to the kind. (c) The `partial`
    samples, which had no kind, are 204, 205 and 206 Listing and 207 Search. (d) The *Nouveau mandat* notification
    takes the same two emojis in the server but has no prototype screen. (e) Every `/photos` and
    `/position` choice button (`entry`, `entry-partial`, `one-listing`) and every tapped echo starts with `🔑 `, for
    visual consistency: the samples are all Listing mandates. The bot's own sentences, which name the property in full
    with *mandat n°*, carry no emoji, including the `one-listing` body. (f) No state is added: `photos.html` 31,
    `position.html` 20, `mandates.html` 10; `chat.css`, `partner-central.css` and `prototype.js` are unchanged.
22. **Cancel-menu delta (PRD decisions 22–24).** Confirm: (a) the bot menu lists *Annuler l'ajout d'un bien* (`/cancel`)
    right after *Ajouter un bien* (`/add`) on every screen and channel — order `/add`, `/cancel`, `/photos`,
    `/position` (where pins exist), `/mandates`; the pin-less `unsupported-menu` lists `/add`, `/cancel`, `/photos`,
    `/mandates`; `/done` stays typed only. (b) With nothing in progress a linked KYC-verified agent gets *Aucune action
    en cours à annuler. Envoyez /add pour ajouter un bien.* with an *Ajouter un bien* button (`btn--secondary`, like the
    restart pills of `cancelled` and `expired`), drawn once as `cancel-idle` on `onboarding.html`; every menu's
    `/cancel` entry links to it (the menu states show an empty chat, so nothing is in progress), and the other screens
    reuse the onboarding states as they do for access denial. (c) The menu's `/cancel` clears a pending `/position`
    selection, then a `/photos` selection, then an `/add` draft with each flow's existing reply (`cancelled` on
    position, photos and onboarding; `finished-annuler` on photos after a saved photo); the priority order is server
    behaviour and has no separate state. (d) Access denial is unchanged: a group is refused, an unlinked chat gets the
    link guidance, an unverified agent gets no message (`group`, `unlinked`, `unverified` on `onboarding.html`).
    (e) Counts: `onboarding.html` 116 states (+`cancel-idle`), `photos.html` 31, `position.html` 20, `mandates.html`
    10; every menu sheet, the state index and the hub updated; `chat.css`, `partner-central.css` and `prototype.js`
    are unchanged.
