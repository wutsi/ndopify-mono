# ndopify-web — v2 prototype: property sales

The public site's prototype with property sales next to rentals. Built from `../mvp/` (copied, then changed); the
MVP prototype stays as is. Never serve this folder, and never delete or "clean up" anything in it.

The site's job is unchanged: **match a customer with a verified agent through a mandate**. Sales add two customers,
not a catalogue. Every verified agent handles rentals and sales (since 2026-11-22): no page asks for, or promises,
an agent specialisation.

| Goal | Page (route) | Mandate | Call to action (Partner Central) |
|---|---|---|---|
| Louer | `louer.html` (`/louer`) | SEARCH · RENTAL | `/find-property` |
| Acheter | `acheter.html` (`/acheter`) | SEARCH · SALE | `/find-property?type=SALE` |
| Mettre en location | `bailleur.html` (`/owner`) | LISTING · RENTAL | `/offer-property` |
| Vendre | `vendre.html` (`/owner/sell`) | LISTING · SALE | `/offer-property?type=SALE` |
| (agent) | `agent.html` (`/agent`) | — | `/join` |

The DTOs already carry `listingType` (`SALE` / `RENTAL`) on `Mandate` and `Listing`, and `ListingStatus.SOLD`.

## Changes from mvp

| Page | Change |
|---|---|
| `index.html` (`/`) | New home: *Quel est votre projet immobilier ?* — four cards in two groups (*Je cherche un bien*: Louer, Acheter; *J'ai un bien*: Mettre en location, Vendre), each a plain link to its landing page. Then the shared promise (verified agent, agent of your area, signed mandate, nothing to pay up front), the 4 steps, and a band for agents. Works without JavaScript. |
| `louer.html` (`/louer`) | The MVP's `index.html` (tenant page) moved to `/louer`, with a *Louer / Acheter* switch in the hero. It now carries the decks' argument in the site's register: *Ce qui se passe aujourd'hui* (the WhatsApp-group failure), the mandate chain in five numbered steps — one agent at a time, the signature, the three visibility channels, and the closing at the lease — *Nos garanties*, the *Ce que ça change* comparison table (Aujourd'hui / Avec Ndopify, five rows), then seven questions taken from the visitor's fears. Its three stats are **100 %** des agents vérifiés, **100 %** des propriétés vérifiées, **1 agent** pour le mandat de recherche. It quotes **no commission**: the platform does not handle the transaction, so the figure and the *« quand dois-je payer »* question are gone. One accent button per screen: the hero's and the last one are primary, the two in between secondary (filled on the white band, outline on the pale-blue one) so no viewport shows two primary buttons. |
| `acheter.html` (`/acheter`) | The buyer's page, carrying the same argument as `/louer`: *Ce qui se passe aujourd'hui* (the mispriced listing, the cancelled visit, the doubt added by distance), *De votre projet à la vente conclue* in five numbered steps (one agent at a time, the signature, the three visibility channels, the visit, the closing at the final price with the deed at the notary), *Nos garanties* plus the *Vous achetez depuis l'étranger ?* callout, the *Ce que ça change* comparison table (five rows), then seven questions from the buyer's fears (twenty calls, video visit, land, title deed, the deed). Its stats are **100 %** des agents vérifiés, **100 %** des propriétés vérifiées, **1 agent** pour le mandat de recherche. It quotes **no commission**. |
| `bailleur.html` (`/owner`) | A *Mettre en location / Vendre* switch in the hero, and the same argument as `/louer` for an owner: *Ce qui se passe aujourd'hui* (the relayed listing, the mismatched visits, the photos nobody on site took), *De votre bien au bail signé* in six numbered steps (one agent, the signature, the audit, the three visibility channels, the choice of tenant and the closing at the lease), *Nos garanties*, the comparison table (five rows), then seven questions (agent choice, audit, who is presented, who picks the tenant, mandate, refusal, no app). Stats: **0 FCFA** pour l'audit et les photos, **100 %** de vos loyers versés directement à vous, **1 seul** agent sur votre bien. No commission. |
| `vendre.html` (`/owner/sell`) | The seller's page, same argument: *Ce qui se passe aujourd'hui* (the stale listing, the curious visitors, the price given away), *De votre bien au prix final* in six numbered steps (the audit with the ID and title read, the three channels, the visits, the notary and the closing at the final price), *Nos garanties* (no land-registry check), the comparison table (five rows), then seven questions (agent choice, who sets the price, land, what is read before publication, the deed at the notary, letting instead, no app). Stats: **0 FCFA** pour l'audit et les photos, **100 %** du prix de vente versé directement à vous, **1 seul** agent sur votre bien. No commission. |
| `agent.html` (`/agent`) | Sale mandates next to rental ones. No specialisation: every verified agent receives the rental and sale mandates of its neighbourhoods. |
| `annonce.html` | A listing's public page. Its SALE variant is opened with `?sale=1` (a villa in Bonapriso, 250M FCFA): badge *À vendre*, price without *« / mois »*, conditions block *Prix et conditions* with the price and the availability only (never caution, advance, lease term, notice or furniture), the interest form asking *Quand souhaitez-vous acheter ?* (three horizons), and the sale photos. `?sale=1&state=sold` is the SOLD state: badge *Vendu*, the price card keeps the last published price with its notice, and there is no conditions block, no call to action and no interest form (the popup is taken out of the page). The rental page is the default, unchanged. |
| `proposition.html` | The proposition page of a search (the link e-mailed by the agent). Its SALE variant is opened with `?sale=1` (a villa of 4 bedrooms, 240M FCFA, for a buyer searching up to 250 000 000 FCFA): *Serge vous propose ce bien*, *Pourquoi ce bien ?*, the search summary without *« / mois »*, the availability reason *Disponible avant votre achat*, and the answers *Ce bien vous intéresse* / *Pourquoi pas ce bien ?*. Every state is kept: PENDING, ACCEPTED (and ACCEPTED_NO_VISIT), VISIT_REQUESTED, REJECTED, EXPIRED, UNAVAILABLE, with `&state=` (`?sale=1&state=unavailable`, `?sale=1&state=rejected`…). The rental page is the default, unchanged. |
| `visite.html` | The visit page (the link of the visit e-mails). Its SALE variant is opened with `?sale=1` (add `&state=` and `&type=video` as for a rental): the listing block is *Le bien*, never *logement* / *dossier* / *bail*, the price carries no *« / mois »*, and once interested the page says *Serge vous recontacte pour la suite de votre achat*. The fee, the slots, the cancel and the feedback states are unchanged; the rental page is the default. |
| all pages | Nav *Louer · Acheter · Propriétaires · Agents* (the logo goes to the goal picker). |
| `assets/css/styles.css` | `.goal-switch` (segmented pill of two links), `.goal-groups` / `.goal-card` (home picker), `.callout`. No new JS: every page works without it. |
| `assets/js/annonce.js` | Only toggles the SALE variant (`[data-sale-only]` / `[data-rental-only]` / `[data-sold-only]` / `[data-sold-hide]`, `?sale=1`), picks the sale photo list, words the interest form's error for a purchase, and on the SOLD page takes its form out of the document (its popup never opens). The sale text itself is in the HTML. |
| `annonce.html` (#274) | A building sold as a whole, opened with `?building=1` (`?sale=1&building=1` works too): badge *À vendre*, 180M FCFA, the same *Prix et conditions* block and interest form as a sale; *En bref* reads **12 unités · 3 étages · 850 m²**, *Caractéristiques* *Type de bien* Immeuble, *Unités* 12, *Étages* 3, *Surface* 850 m² — no bedrooms, no bathrooms, no parking, no furniture; no *Équipements vérifiés* block (no water, electricity, road, security or access line anywhere); the description names the étages and the units. Its photos are a building set (`#listing-photos-building`). `?building=1&state=sold` is the SOLD page (badge *Vendu*, no conditions block, no form). The villa's `?sale=1` and the rental page are unchanged. |
| `proposition.html` (#274) | A buyer's proposition of a building, opened with `?building=1` (or `?sale=1&building=1`): a 12-unit, 3-étages, 850 m² building at 240M FCFA for a search of a 12-unit, 3-étages building up to 250M. *Pourquoi ce logement ?* (sale wording: *Pourquoi ce bien ?*) lists the neighbourhood, the budget, "12 unités, comme demandé", "3 étages, comme demandé" — no bedroom, amenity, furniture or parking line; the search summary reads "immeuble de 12 unités sur 3 étages à Bonapriso, jusqu'à 250 000 000 FCFA" and the searched-amenities list is absent; the facts block and *Caractéristiques* read units, étages and surface. Every state stays reachable (`&state=accepted|accepted-no-visit|visit-requested|rejected|expired|unavailable`, `&type=video`). The villa's `?sale=1` and the rental page are unchanged. |
| `assets/js/annonce.js`, `assets/js/proposition.js` (#274) | The building switch, next to the sale one: `[data-property-only]` (the villa's sale blocks) and `[data-building-only]` (the building's), plus `[data-no-building]` for the blocks a building never has (the *Équipements vérifiés* section, the searched amenities) — the text itself is in the markup, so every variant reads without JavaScript. `?building=1` implies the sale (`isSale`), picks `#listing-photos-building`, words the tab title and the description, and keeps the answer and the visit links on that variant. |
| `annonce.html`, `proposition.html`, `acheter.html`, `vendre.html` (#300) | The owner's identity and title are read before publication (the gate shipped in #297/#299). A single head badge **Propriété auditée** (shield icon) carries the state, with the same words in every variant — rental, villa, building and SOLD alike: `badge--success` when the owner was verified at publication, `badge--warning` (same three warning tokens) when the listing was audited but the owner was not — the state is also spoken, a `visually-hidden` suffix « propriétaire non vérifié » inside the badge, never colour alone — and no badge at all when the listing was never audited (`verifiedAt` null). The audit note is the lead « Propriété auditée par Ndopify le … » followed by `ul.audit-note__list`, five items: the visit (« Un agent a visité le logement. » on a rental, « … a visité le bien. » on a sale or a building; the agent's name on the match page), « Position GPS contrôlée sur place. », « Identité du propriétaire vérifiée. », « Titre de propriété vérifié. », then, last with the info icon (a check would read as verified), « Ndopify ne consulte pas le registre foncier. » — the limit smaller (0.8125rem, opacity .85, still AA on both backgrounds) and spanning the grid's full width (`grid-column: 1 / -1`). The note replaces the old false « Ndopify vérifie l'agent, pas les documents du bien ». In the yellow state the block takes `audit-note--warning` (same three tokens), the two owner items read « Identité du propriétaire non vérifiée. » / « Titre de propriété non vérifié. » with the warning icon, and the lead stays. The list's items are 0.875rem; one column below 640 px, exactly two equal columns from 640 px (`repeat(2, minmax(0, 1fr))`, so the 1024 px content column keeps its pairs), the four facts pairing visit | GPS and identity | title. The note is the same on the public page and the match page (production's `fragments/listing-body.html`); `proposition.html` shows the same green badge and always the verified state (no ownership suffix; the switches do nothing there). `?owner=unverified` and `?audit=none` are the prototype's switches; the badge and the note read without JavaScript (the green state is the markup's). The buyer's title-deed FAQ and the seller's notarial FAQ start with the read fact and keep the limits (no land-registry check, no notarial act, no payment); the two mock descriptions lose their *« Ndopify ne les contrôle pas »* clause. |
| `annonce.html` (#401) | Every call to action that opens `#visit` reads **Contacter l'agent** — the price card button (with its search icon) and the bottom bar's link below 1024 px, both keeping `data-modal-open` and the `#visit` target — and so does the popup's own heading `#visit-title`, at the top of the sheet. The rest of the `#visit` popup (subtitle, fields, confirmation) is unchanged. The v2 page has no *Poser une question* drawer (it only exists in `v1/`), so there is no drawer link to rename. The audit note's check marks now render in `--color-text-success` (#155724) in **both** states — the verified note and the amber one, where only the unverified rows' alert glyph and the registry footnote keep the note's amber; the checked text keeps the note's colour. 8.3:1 on `#f0fdf4`, 7.8:1 on `#fef3c7`: AA. |
| `annonce.html` (#517) | The under-offer state, opened with `?state=under-offer` (`?sale=1&state=under-offer` for the villa; a building sale reuses the sale variant): the published price, conditions, photos and *Contacter l'agent* action stay, and an info alert above the content (*Sous offre* — *Une offre a été acceptée par le propriétaire. L'annonce reste visible et les visites continuent ; aucune nouvelle offre n'est acceptée.*), a *Sous offre* `badge--info` above the price in the price card and under the price in the fixed bar, and the short note below the hint (*Une offre a été acceptée. L'annonce reste visible et visitable ; aucune nouvelle offre n'est acceptée.*) say the state in words, never colour alone. The document title names it (*… — Sous offre — Douala \| Ndopify*); the canonical URL and description stay the listing's. The blocks are `[data-under-offer-only]` (hidden in the markup, revealed by `annonce.js`'s switch next to `?state=sold`, never on a SOLD page) and reuse the existing alert, badge and price-card components with the standing tokens — no new colour, size or variant. The published page is the no-script default and the SOLD variant is unchanged. |
| `proposition.html`, `visite.html` (#355) | The header carries **Déconnexion** next to the nav, `li.site-nav__logout` last in `#primary-nav-list`: a `form[method=post][data-logout]` with a `button`, never a link (Partner Central's `user-menu.html`). Production posts `/logout`, which clears the cookie and the HTTP session and lands on `/` (never back on the match or visit page, which would read as an expired link); the link token itself stays valid until its 30-day `exp`. Below 768 px the control is the drawer's last item, set off by a hairline rule, and the logo and the *Menu* button keep their place; from 768 px it follows the nav links behind the same rule, and at 768–1023 px the nav links tighten (`:has(.site-nav__logout)`) so the header never overflows. The expired-link pages (`match-link.html`, `visit-link.html`) do not change. |
| `annonce.html` | The head's share button (a published or closed listing) is a light-blue pill (`btn-secondary`) instead of an outlined one, like Partner Central's share button: on the white page the fill sets it apart. It is still shown only where the browser can share, still `hidden` without JavaScript, and still the icon alone below 640 px. |
| all pages and `assets/css/styles.css`, `annonce.css`, `proposition.css`, `visite.css` (#743) | **One section block across the three web apps.** The marketing bands are renamed `.band` / `.band--secondary` / `.band__head` (and `.band__head--prose`); their padding, background colours and lead paragraphs are unchanged. `.section` now means the shared in-page section block: no margin, padding or border of its own; a `.section-list` (`display: flex; flex-direction: column; gap: var(--space-2xl)`) owns the gap between sections; `> * + *` inside a section is `--space-lg`; the base heading/paragraph margins are reset on a section's direct children. `h2` is the section label at `--step-h3` (aliased to this site's `--h3-size`) and `h3` a sub-block title in Lora at `--step-h4` (`--h4-size`); the `.listing__section h2/h3`, `.visit-state h2` and `.visit-block h3` overrides are removed. The listing and proposition in-page sections are `.section` blocks in a `.section-list`; the match answer blocks are `.section` blocks in a `.section-list` inside the price card; the visit's confirmed blocks are `.section` blocks in a `.section-list` inside `.visit-state`, which keeps its own panel box and paragraph. A global `[hidden] { display: none !important; }` replaces the per-component/variant hidden overrides. |
| `confirm-mandate.html` (#759) | The public confirmation page of a mandate's confirmation e-mail, moved from Partner Central to ndopify-web (`GET/POST /confirm-mandate`): a personal page with the brand alone in the header (no site nav, no footer), a 42 rem column and the same six states and French copy as the Partner Central page (which stays as a historical record): `ready` (prefetch/HEAD/headerless fallback: *Votre demande est enregistrée*, the recap as a `review review--reference` info list — *Demande*, *Budget*, *Votre adresse* masked — the real `POST /confirm-mandate` form with *Confirmer mon adresse e-mail* and the 72-heure notice), `success` (the shared `.confirmation` box with its check mark, *Adresse e-mail confirmée*, *Retour à l'accueil* to the public home, no form), `expired` and `invalid` (warning `.alert` with a body-size title, *Refaites votre demande pour recevoir un nouveau lien.*, *Retour à l'accueil* and *Refaire ma demande* to Partner Central's `/find-property` — or `/offer-property` for a listing, omitted without a `partnerCentralUrl`), `already-confirmed` (the success layout), `unavailable` (error `.alert` with `role="alert"`, *Confirmation indisponible*, *Retour à l'accueil* and *Réessayer* back to `/confirm-mandate?token=<token>`). `?state=` switches the state (success by default, also without JavaScript); `&type=listing` and `&partner=none` show the redo-link branches. New files: `assets/css/review.css` (the design system's info list on the web tokens), `assets/css/confirm-mandate.css`, `assets/js/confirm-mandate.js` (prototype-only). |

A contact e-mail refused by ndopify-server (#380) — historical since #717: the server no longer verifies the
mandate's contact e-mail with SES nor answers `400 EMAIL_ADDRESS_INVALID` (the state is historical since #717); any
400 on `POST /v1/mandates` now keeps the popup's global *Votre demande n'a pas pu être envoyée…* line. This
prototype keeps the removed state as its record: `#visit` open (`is-open`), the typed values kept, the e-mail flagged
(`aria-invalid`) and the same sentence « Cette adresse email n'est pas valide. » under it, without the global line.
The sentence is static markup; the `?state=` switch is `annonce.js`'s, like `?sale=1` / `?state=sold`, and it works on
the rental page as on the villa and the building.

| URL | State |
|---|---|
| `annonce.html?state=email-invalid` | Historical since #717 — the rental listing with `#visit` open and every field filled, the e-mail flagged. Also `annonce.html?sale=1&state=email-invalid` (the villa) and `annonce.html?building=1&state=email-invalid`. |
| `annonce.html?state=email-invalid-empty` | Historical since #717 — the same with only the e-mail typed: the sentence stays above the fold inside the sheet at 320 px and 390 px. |

The loading state doesn't apply (one full-page post, no in-page spinner); a valid submission is unchanged, and the
prototype's submit stays simulated (it never posts — production's 400 now keeps the popup's global message). At
320 px and 390 px the sentence wraps under the e-mail without pushing the fields; at 1024 px the popup is centred and
the same line takes one row.

The lease term in *Pourquoi ce logement ?* (#446): the rental list ends with *Bail de 12 mois, comme demandé*
(check) only when the listing's term equals the searched one; a different term, a term missing on either side and a
sale have no line — a renter is told what fits, never argued with about what doesn't (Partner Central's card carries
the gaps). The line is static markup, last after the availability (the property, its occupancy, then the contract's
condition), the rental list's own `li`; `?lease=other` is the prototype's switch that removes it.

| URL | State |
|---|---|
| `proposition.html` | Default, equal terms: six reasons, *Bail de 12 mois, comme demandé* last. The static render. |
| `proposition.html?lease=other` | Different term, or none on the listing or the search: five reasons, no lease line. |
| `proposition.html?sale=1` / `?building=1` | Sale: no lease line. |
| any of the above at 390 px | Narrow: one column, the line on one row; from 768 px the two columns read three even rows. |

Empty, error, loading: the page's existing states (`?state=expired`, `?state=unavailable`…), unchanged. The rental,
villa and building lists are a grid (`.check-list`), so their `hidden` attribute didn't hide them: the rental page
showed the building's reasons under its own. `.proposal__fit[hidden] { display: none; }` (proposition.css) fixes that
in the prototype; production renders one list only.

Critique: rendered at 390, 768 and 1440 px and run through the detector; nothing on the list (its reports are the
page's own: Montserrat, the flat h2/h3/h4 sizes). No new component, icon or token.

## Reviewing the sale states

- Goal picker and landing pages: `index.html`, `louer.html`, `acheter.html`, `bailleur.html`, `vendre.html`,
  `agent.html`.
- Sale listing: `annonce.html?sale=1` (published: badge *À vendre*, no *« / mois »*, *Prix et conditions*, the interest
  form's errors on an empty submit); its SOLD state `annonce.html?sale=1&state=sold` (badge *Vendu*, the price and its
  notice only — no conditions block, no call to action, no form, even from `#visit`).
- Sale proposal: `proposition.html?sale=1` (PENDING), `?sale=1&state=accepted`,
  `?sale=1&state=accepted-no-visit` (the search isn't signed yet: the agent's contact only),
  `?sale=1&state=visit-requested` (add `&type=video` for a video visit), `?sale=1&state=rejected`,
  `?sale=1&state=expired`, `?sale=1&state=unavailable` (the listing is gone: no form, the agent's WhatsApp); a rejected
  answer is the same page's `#reject` popup.
- Sale visit: `visite.html?sale=1` (CONFIRMED), `?sale=1&state=requested`, `?sale=1&state=completed` (the feedback),
  `?sale=1&state=expired`, `?sale=1&type=video` (or `&state=requested&type=video`); a sale's `#cancel` popup names the
  villa.
- Phones (390 px): the goal cards, the price cards and the conditions tables.
- A building sold as a whole (#274): `annonce.html?building=1` (badge *À vendre*, 180M FCFA, *12 unités · 3 étages ·
  850 m²* in *En bref*, *Caractéristiques* with *Unités* and *Étages*, no *Équipements vérifiés* block and no
  bedroom, bathroom, parking or utility line, the building's photos) and `annonce.html?building=1&state=sold` (badge
  *Vendu*, the price with its notice only, no conditions block and no form); `annonce.html?sale=1` (the villa) and the
  rental page are unchanged. `proposition.html?building=1` (a 12-unit, 3-étages building at 240M for a 12-unit,
  3-étages search up to 250M: *Pourquoi ce bien ?* with "12 unités, comme demandé" and "3 étages, comme demandé", no
  searched-amenities list, the search summary worded for a building), its states `?building=1&state=accepted`,
  `&state=accepted-no-visit`, `&state=visit-requested` (add `&type=video`), `&state=rejected`, `&state=expired`,
  `&state=unavailable`; `proposition.html?sale=1` (the villa) is unchanged. At 390 px the fact chips wrap on two lines
  and the spec list stacks; at 1024 px they sit on one line. Without JavaScript the page is the rental one until
  `annonce.js`/`proposition.js` picks a variant, as for the sale (the building's text is in the markup).
  Assumptions: `?building=1` implies the sale (`?sale=1&building=1` is equivalent); the building's price (180M on the
  listing, 240M in the proposition) is this prototype's mock data; the building's photos reuse `picsum` seeds like the
  villa's. Two points settled with the requester: the count reads *étages* (its field stays `levels`), and a building
  shows no bathroom — neither in *En bref*, *Caractéristiques* nor the manager's *Le bien* — nor any parking.
- Verified owner (#300): green state (the markup's) on `annonce.html` (rental), `annonce.html?sale=1`,
  `annonce.html?building=1` and the SOLD pages `annonce.html?sale=1&state=sold` / `?building=1&state=sold` — the head
  badge is *Propriété auditée* in green, the audit note opens on « Propriété auditée par Ndopify le … » and lists the
  visit and the GPS check, then the verified identity and title, then the registry limit; at two columns the four facts
  pair visit | GPS and identity | title, and the limit spans the full width in one column as in two;
  `annonce.html?owner=unverified` (also `?sale=1`, `?building=1`, and `&state=sold`)
  turns the same badge and the whole note warning-yellow, the two owner items reading « Identité du propriétaire non
  vérifiée. » / « Titre de propriété non vérifié. »; `annonce.html?audit=none` (any variant) has no badge and no note,
  every other block unchanged. `proposition.html?sale=1` and `?building=1` show the same green badge and always the
  verified note (the switches do nothing there). At 390 px the note is one column and each item stays on its own line;
  from 640 px it is always two equal columns (`repeat(2, minmax(0, 1fr))`) at 640, 768, 1024 and 1280 px, the facts
  pairing visit | GPS and identity | title; the limit spans the full width below them, and the items (0.875rem) wrap to
  two or three lines at the narrowest (1024 px, ~195 px per column) without falling to one word per line. The badge
  never wraps.
- Listing CTA and audit ticks (#401): on `annonce.html` (and `?sale=1`, `?building=1`), the price card's button and the
  bottom bar's link both read **Contacter l'agent** and open `#visit`; the popup's heading (`#visit-title`) reads the
  same words, and the rest of the popup is unchanged. The four ticks of the verified note are green (#155724); on
  `annonce.html?owner=unverified` the visit and GPS ticks stay the same green, the two owner rows show the alert glyph
  and the footnote the info glyph in the note's amber, and the text keeps each state's colour.
  `annonce.html?audit=none` is unchanged: no badge, no note.
  `annonce.html?sale=1&state=sold` still has no call to action. At 390 px the price card is hidden, the bottom bar's
  *Contacter l'agent* is the only CTA, and the note is one column.
- Sign-out (#355): `proposition.html` (any `?state=`, `?sale=1`, `?building=1`) and `visite.html` (any `?state=`,
  `&type=video`, `?sale=1`) carry **Déconnexion** in the header — from 768 px after the nav links, behind a 1 px rule
  (`--color-border-default`), in the nav links' type and hover (pill, `surface-low`, `text-info`); at 320 px and
  390 px it is the last item of the opened *Menu* drawer, under the same rule, with a ≥ 44 px target. It stays put
  on the error-looking states (`proposition.html?state=expired`, `?state=unavailable`, `visite.html?state=expired`,
  `?state=no-show`): the same header, the same control. It is a POST form button; in this static prototype
  `main.js` takes the browser to `index.html` (production posts `/logout` and lands on `/`). At 768–1023 px the
  header's links tighten slightly so the row never overflows; nothing moves at 1024 px.

## To review #743 — one section block: spacing, headings, empty state

The shared section contract (see `DESIGN.md` › *Sections* and *Band*, proposed in the design note). Review URLs:

| URL | What to see |
|---|---|
| `index.html`, `louer.html`, `acheter.html`, `bailleur.html`, `vendre.html`, `agent.html` | The full-bleed marketing blocks are `.band` / `.band--secondary` with their `.band__head` lead paragraphs; padding, background colours and lead copy unchanged. |
| `annonce.html` (`?sale=1`, `?building=1`, `?state=under-offer`) | The in-page sections (*À propos*, *Caractéristiques*, *Équipements vérifiés*, *Conditions*, *Emplacement*) are `.section` blocks in one `.section-list`; h2 at `--step-h3`, h3 (Eau, Électricité…) in Lora at `--step-h4`; hidden variant sections collapse without a gap. |
| `proposition.html` (`?sale=1`, `?building=1`, every `?state=`) | The same listing sections plus *Votre agent*; the answer block is a `.section` in a `.section-list` inside the price card, with no border-top; hidden answers collapse cleanly. |
| `visite.html` (`?state=confirmed`, `?type=video`, `?state=requested`) | The `.visit-state` panel keeps its box and paragraph; its blocks (*Le logement*, *Votre agent*, *À prévoir*, *Le jour J*) are `.section` blocks in a `.section-list`; hidden type blocks leave no gap; h3 in Lora at `--step-h4`. |
| any marketing page at 390, 768 and 1440 px | Bands, section lists and visit state panels reflow without horizontal scroll; the static pages work without JavaScript. |

Journey (UX-1): the public visitor (a tenant, buyer, owner or seller, often on a phone from a WhatsApp link) scans a
listing, a proposition or a visit page for the one fact that matters (price, condition, next step). The shared section
block removes the drifting per-page spacing and restores one label scale; the risk point is a page where a section
title competes with the page title or where an empty/hidden variant leaves a stray gap.

States (UX-2): default pages, hidden variant sections (`data-rental-only`, `data-sale-only`, `data-building-only`,
`data-sold-hide`, `data-no-building`, hidden answers, hidden visit types), empty (not applicable to these pages beyond
the existing state panels), error/unavailable (`?state=unavailable`, `?state=expired`), loading (none: server-rendered
pages), denied (expired match/visit link pages, outside this scope), narrow 390 / tablet 768 / desktop 1440, and
no-JavaScript (the rental/SOLD/PENDING static markup; the global `[hidden]` rule collapses every hidden variant).

Critique (UX-4): `impeccable detect` on the modified templates returns only the standing project findings (white on
`--primary` 4.12:1, Montserrat, the existing cramped insets and image placeholders). Browser renders at 390/768/1440
could not run in this worktree environment: Playwright's Chromium aborts at launch with
`bootstrap_check_in org.chromium.Chromium.MachPortRendezvousServer`, WebKit aborts (`Abort trap: 6`) and `bir doctor`
reports no browser inventory; the structural, selector and token checks were run statically instead, and the render
pass is confirmed at approval on a machine with a working browser.

Assumptions: `.section-list` gap is `--space-2xl` = `calc(var(--space-xl) * 2)` (3 rem), matching Partner Central's
`--space-5` and the old effective spacing of `.listing__section` / `.visit-block`; `.section-empty` uses `--space-xl`
(1.5 rem) on `--surface-low`; the band headings now follow the global h2 scale (`--step-h3`), while band padding,
backgrounds and lead paragraphs are unchanged. No copy changed and no JS changed.

## To review #759 — customer e-mail confirmation page on the public portal

The confirmation page (`/confirm-mandate`) moves from Partner Central (the agent app) to the public portal: the
confirmation e-mail is the public continuation of a mandate submitted from a public form, not an agent action. The
page keeps its six states and its French copy unchanged and takes the ndopify-web shell, header brand alone (no site
nav, no footer, as the link-failure pages `match-link` / `visit-link`: the logo leads home and the state's actions are
the only way out), the web tokens and components. Partner Central's prototype `../partner-central/confirm-mandate.html`
and the server mail prototype stay untouched as records. Review URLs:

| URL | What to see |
|---|---|
| `confirm-mandate.html` (`?state=success`) | Default, what a normal navigation lands on: the shared `.confirmation` green box (`.confirmation__mark` check, H2 *Adresse e-mail confirmée*, the 24-heure sentence) and *Retour à l'accueil* (`index.html`, the public home) as the only action; no form. |
| `confirm-mandate.html?state=ready` | Prefetch / `HEAD` / headerless fallback (token not consumed): the `.confirm-panel` recap — *Votre demande est enregistrée*, the intro sentence, the `.review.review--reference` info list (*Demande* `Recherche d'un logement à louer · Bonapriso, Douala`, *Budget* `Jusqu'à 250K FCFA / mois`, *Votre adresse* `ra•••@gmail.com`) — the real `POST /confirm-mandate` form with its token hidden field and *Confirmer mon adresse e-mail*, and the info `.notice` *Confirmez sous 72 heures : passé ce délai, votre demande expire.* Submitting moves to the success state. |
| `confirm-mandate.html?state=expired` | Warning `.alert` (triangle icon, body-size title) *Ce lien a expiré* / *Votre demande n'a pas été envoyée aux agents.*, the sentence *Refaites votre demande pour recevoir un nouveau lien.*, then *Retour à l'accueil* (outline) and *Refaire ma demande* (primary) to `https://partner.ndopify.com/find-property`. |
| `confirm-mandate.html?state=expired&type=listing` | The same with *Refaire ma demande* to `https://partner.ndopify.com/offer-property` (a LISTING mandate; search or unknown type keeps `/find-property`). |
| `confirm-mandate.html?state=expired&partner=none` | A tenant without `partnerCentralUrl`: *Refaire ma demande* is omitted, *Retour à l'accueil* stays. Same switch on `?state=invalid`. |
| `confirm-mandate.html?state=already-confirmed` | The success layout with *Adresse e-mail déjà confirmée* and *Votre demande a bien été transmise aux agents de votre secteur.* |
| `confirm-mandate.html?state=invalid` | Warning `.alert` *Ce lien n'est pas valide* / *Votre demande n'a pas été envoyée aux agents.* with the same redo actions as `expired`. |
| `confirm-mandate.html?state=unavailable` | Error `.alert` (`role="alert"`, cross icon) *Confirmation indisponible* / *La confirmation n'a pas abouti. Réessayez dans quelques minutes.*, then *Retour à l'accueil* (outline) and *Réessayer* (primary) back to `confirm-mandate.html?token=prototype` (production: `/confirm-mandate?token=<token>`). |
| any state at 390, 768 and 1440 px | One column; no horizontal scroll at 390 px; H1 (`--h2-size`, 42 rem column) and the success H2 on one line on desktop; the review list is one column below 640 px (label above value, hairlines between rows) and two columns from 640 px; below 640 px every action is full width, one per row, forward action on top, from 640 px the row is horizontal with the forward action pinned right; focus rings on every button and the brand link, 44 px targets. |
| JavaScript disabled | Only the success state renders (the other five keep `hidden`), the page every e-mail link lands on; real links and form. `?state=` is the prototype's switch (`confirm-mandate.js`), as `visite.js` is the visit page's. |

Layout, components and tokens: `.confirm` (a 42 rem column in `.container`, as the visit page's `.visit`); H1 at
`--h2-size` (the listing and visit utility-page title); `.confirm-panel` (the visit page's `.visit-state` box, same
tokens); the shared `.confirmation` box plus `.confirmation__mark` / `.confirmation__icon` (4 rem check mark from the
Partner Central component); the shared `.alert` (`annonce.css`) with two new tone rules (`--warning`, `--error`) and
the body-size `.alert__title` rule (DESIGN.md › Message length) — all in `confirm-mandate.css` because the prototype's
alert sheet ships only `--info`; the shared `.notice.notice--info` and icons (`i-clock`, `i-alert`, `i-close`) from
`visite.css` / `annonce.css`; the `.review.review--reference` info list from DESIGN.md › Info lists, ported to the web
tokens in its own `review.css` (a page stylesheet never restyles `.review`; the 0.875 rem hint size and the token
mapping `--space-md`, `--space-lg`, `--color-border-default` are the component's own rules, no new value); `.btn.btn-primary`
/ `.btn.btn-outline`; `.confirm-actions` (DESIGN.md › State actions: full width stacked with the forward action on top
below 640 px, natural width with the forward action pinned right from 640 px). No new token, hex, font-size or spacing
value; no existing page or stylesheet changed. The brand link is brought to a 44 px target and a `--focus-ring` focus
state in `confirm-mandate.css` (scoped to the page's `data-page`).

Journey (UX-1): the customer — a tenant, buyer, owner or seller, often on a phone — has just submitted a public
mandate form (*Trouver un bien*, *Proposer un bien* or *Contacter l'agent*) and opens the confirmation e-mail link; a
scanner or prefetcher may open it first. The flow: e-mail link → a normal navigation confirms in one click and lands
on the success screen (request sent, an agent contacts within 24 h on WhatsApp); a prefetcher, `HEAD` or headerless
client gets the ready recap and the real confirm button (one tap); the same link reopened shows already-confirmed;
past 72 h it shows expired with a redo link to the right wizard; a malformed link shows invalid with the same redo;
a server failure shows unavailable with a retry that keeps the token. The `web` module keeps no journey map file;
this flow is recorded here, as #743's was. Emotional risk points: (1) after confirming, the customer must know
without doubt that the request really went out and what happens next — the success copy says both and the token-free
`?done=1` URL makes a reload safe; (2) landing on a public site must not feel like a stray marketing page or invite
wandering away before confirming — no site nav, one focused column, one primary action per state; (3) expired or
invalid must not read as losing the request — the page says plainly that nothing was sent and offers *Refaire ma
demande* directly in the matching wizard, plus *Retour à l'accueil*; (4) unavailable must not claim whether the request
was sent, and its retry keeps the token; (5) reopening the e-mail link must reassure (*déjà confirmée*, *bien été
transmise*), not look like an error. Privacy: masked e-mail only, personal-page head metadata (`noindex, nofollow`,
`no-referrer`), synthetic demo data.

States (UX-2): the six states `ready`, `success`, `expired`, `already-confirmed`, `invalid`, `unavailable`; the
interrupted-and-returning states are `already-confirmed` (a reopened link) and `ready` (a prefetch/headerless fallback
waiting for the click); error is `unavailable` (plus `expired` / `invalid`); empty, loading and denied do not apply:
a public, server-rendered page with no list to fill, no in-page fetch (one server lookup before render) and no
sign-in; narrow 390 px, tablet 768 px, desktop 1440 px; no-JavaScript (the success markup is the static default, the
global `[hidden]` rule collapses the other five); keyboard focus and reduced motion (no page-owned animation; the
global reduced-motion reset covers the button transition).

Critique (UX-4): `impeccable detect` on `confirm-mandate.html` and the new stylesheets reports only the standing
project findings — white on `--primary` 4.12:1 (the documented DESIGN.md exception for the primary button), Montserrat
(the brand font) and the primary button's blue glow (DESIGN.md › Elevation) — plus one advisory on the `0.875rem` hint
size in `review.css` (the standing hint size across the web CSS, and the info list's own rule). Browser renders at
390, 768 and 1440 px could not run in this worktree environment:
Playwright's Chromium aborts at launch with `bootstrap_check_in org.chromium.Chromium.MachPortRendezvousServer`,
WebKit aborts (`Abort trap: 6`), Firefox aborts (`SIGABRT`) and `bir doctor` reports no browser inventory — the same
limitation #743 recorded. Static checks were run instead: HTML parse (no mismatched or unclosed tag, no duplicate id,
every class defined in the loaded sheets, every sprite symbol defined), font-metric widths of the H1 and H2s at 1440
and 768 px (H1 ≈ 586 px and 482 px in the 672 px column, H2s ≤ 558 px) and at 390 px (wraps, no overflow), contrast
of the state token pairs (warning 8.15:1, error 9.15:1, success 8.29:1, notice 8.49:1; focus ring 4.12:1 against
white), and the 44 px targets. The render pass is confirmed at approval on a machine with a working browser.

Assumptions: the demo request is synthetic (a search in Bonapriso, Douala, up to 250K FCFA / mois, at
`ra•••@gmail.com`, 72 h) — a listing request reads *Bien à louer · Appartement 3 chambres à Bonapriso, Douala* with
*Loyer* (or *Bien à vendre* / *Prix* on a sale) and is not duplicated in the markup; `partner.ndopify.com` stands for
the tenant's `partnerCentralUrl` in the prototype, as in `louer.html` / `bailleur.html`; `&type=listing` and
`&partner=none` are prototype-only switches (production renders the single right link server-side); `Réessayer` points
to `confirm-mandate.html?token=prototype` and lands on the default success state (production retries
`GET /confirm-mandate?token=<token>`); the alert's `--warning` / `--error` tones and the `.review` component live in
the new stylesheets in the prototype — production puts the tones beside the shared alert component and `.review` in a
shared sheet when a second page uses it. No new component or variant of the design system is introduced, so there is
no DS-2 question.

## Out of scope, never promised here

As in the MVP, plus, for sales:

- A land-registry check, or any title verification beyond reading the owner's ID and the title and matching the name
  before publication (#300); buyer vetting or solvency, valuation.
- The deed of sale, the notary as a service, any payment through the platform (the price is paid to the seller
  directly), an offer between the buyer and the seller.
- A catalogue of properties for sale to browse, and off-market inventory: listing pages remain an entry point to a
  SEARCH mandate only.
- An agent specialisation: no page asks for one, and no mandate is filtered on it.

The commission of a sale is a percentage of the sale price, written in the mandate: the pages give no figure and never
say who pays it (#257).

## Open questions

1. **Sale commission figure and payer.** The pages say "un pourcentage du prix de vente, écrit dans le mandat", with
   no figure and no promise about who pays (seller, buyer, both). #257 owns the commission field; the public copy
   follows it.
2. **Timing.** A sale takes months: match expiry (`ndopify.match.expire.days`), mandate duration and the visit fee
   may need their own values for `SALE`.
3. **Order.** Ship sellers or buyers first? Sellers bring the stock that buyers' mandates are matched against.

## Not built yet

- `/`: only `/`, `/louer`, `/acheter`, `/owner`, `/owner/sell` and `/agent` exist in `templates/` (and
  `SecurityConfiguration`) — the served landing pages now carry this prototype's argument as served.
- The confirmation page (`confirm-mandate.html`, #759) is prototyped here; the served `ndopify-web` templates do not
  carry it yet (it is still served by Partner Central until the move ships).
- The emitted pages of the sale flows: the sale wording of the listing, proposition and visit pages is prototyped
  here, not yet in the served templates; e-mails and Telegram messages are approved copy, not pages.
- The sale branches of Partner Central's wizards exist in its own `v2/` prototype, not in its served templates.
