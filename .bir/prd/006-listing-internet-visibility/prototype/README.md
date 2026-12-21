# PRD-006 — Visibilité sur Internet des annonces · prototype

Static prototype for **PRD-006, Listing visibility on the Internet** (`.bir/prd/006-listing-internet-visibility/README.md`,
§6, §7, §9 D12 and §11), across `ndopify-partner-central`, `ndopify-web` and the two server messages. The owner's
prototype review of 2026-12-21 is applied (PRD §9 D12): visibility is changed **on the mandate page only**, through a
light-blue compact button on the *Visibilité* section's title line like the other sections; the Listing page shows it
as one line of meta text beneath its mandate metadata — shipped web icon + *Visible sur Internet* or shipped lock
icon + *Visible uniquement par les agents Ndopify*, same font style and size as the mandate metadata — with no
control.

- **Open:** `index.html` (hub). It links every screen and every state, grouped by surface: Partner Central, the public
  site, the messages — plus the synthetic sample data.
- **State switch:** `?state=<id>` on a screen. Every state is pre-rendered in the page; the default (`data-default`)
  is the real, no-JavaScript render. `assets/js/prototype.js` only reveals the chosen state, writes its name in the
  prototype strip and updates `document.title`; it also lets the wizard's *Suivant* follow the visibility radio picked.
  With JavaScript off every default state works; the other states are reached through the links the prototype pages
  click (for instance *Réservée aux agents Ndopify* on a visible mandate posts the GET form and lands on the success
  flash; *Visible sur Internet* opens the confirmation page, whose form lands on the mandate page's visible flash).
- **Baseline:** `docs/prototype/partner-central/v2/` and `docs/prototype/web/v2/` (the standing prototypes). The
  unchanged public pages and their assets — `web/index.html`, `acheter.html`, `louer.html`, `bailleur.html`,
  `vendre.html`, `agent.html`, `annonce.html`, `proposition.html`, `visite.html`, `confirm-mandate.html` — are copied
  from `docs/prototype/web/v2/` as-is; the Partner Central pages are new static pages built on the shipped Partner
  Central stylesheets (`partner-central.css`, `home.css`, `listing.css`, `join.css`, …) and the shipped templates'
  markup, with the same tokens and components. Both baselines stay untouched.
- **Surface:** French UI, code and comments in English. Amounts are the tenant formatter's sample output (short on
  cards: `250M FCFA`, `235K FCFA / mois`; in full in the contract preview: `250 000 000 FCFA`); dates are the
  tenant's format. The pages state today's truth only: no promise the server does not make.
- **Portability:** CSS, JS, images and logos are local under `partner-central/assets/`, `web/assets/`,
  `server/assets/` and `assets/`. The only external reference is the Google Fonts stylesheet for Lora and Montserrat
  (DESIGN.md's brand faces); offline the declared fallbacks apply.

## Screens and states (UX-1, UX-2)

### UX-1 — journey, audiences, emotional risk points

The journey map the module keeps (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`) covers
onboarding, KYC and the agent app's early flows; visibility on the Internet is a new flow, recorded here as the
`ndopify-web` prototype (#743, #759) recorded its own. The audiences, the flow and its emotional risk points:

| Audience | Flow | Emotional risk points | Design response |
|---|---|---|---|
| **Owner** (Customer behind a Listing mandate, no account, not identity-verified) | *Proposer un bien* → after *Vos coordonnées*: *Visibilité de votre annonce* → keeps *Visible sur Internet* or picks *Réservée aux agents Ndopify* → review shows the answer with *Modifier* → submit → confirmation repeats it. Sees the line on the contract. | Fear of exposure on the Internet for security reasons; fear of losing the agent-side service by choosing the reserved option; doubt whether the choice was taken into account. | The helper copy says the default is public and that some markets let the owner stay with agents only; each option states its consequence in one line (*Publiée sur le site public et dans la recherche* / *Visible uniquement par les agents Ndopify, pas sur Internet*); the review row and the confirmation repeat the chosen label; *Modifier* returns to the step with the saved answer. |
| **Owner** (afterwards, by e-mail) | Receives the owner visibility e-mail at every agent change. | Worry that the setting changed behind their back; not knowing how to ask for it back. | The e-mail comes in the agent's voice, says the new setting and what changes, and says how to ask for a change (WhatsApp). |
| **Listing's Agent** (Serge Ngono in the samples) | Sees the setting on the mandate page and, as one read-only line, on the Listing page; hides immediately from the mandate page; makes public only from the mandate page after a confirmation page; alerted by the publication notice. | Making a listing public by mistake against the owner's will; looking for the control on the listing page; believing a hidden listing dropped out of the agent chain. | *Visibilité* is a section of its own on the mandate (also before a Listing exists), its action the light-blue compact button on the section's title line like the other sections; hiding is one click and confirms by a flash; making public goes through a confirmation page with the listing's identity, reached from the mandate page only; the Listing page stays a read-only sheet whose one line of meta text under the mandate metadata reads, with a web icon, *Visible sur Internet* (with public link and share) or, with a lock icon, *Visible uniquement par les agents Ndopify* (without either); the hidden listing keeps its activity line, its matches and its proposals, and the notice says how to work it. |
| **Other Agent of the Tenant** (Awa Nkoulou in the samples) | Reads an agent-only listing, matches it, co-brokes it; cannot change its visibility. | Believing it is a public listing and trying to share a public URL; looking for a control that isn't theirs. | A discreet *Réservée aux agents* marker sits on agent-facing Listing cards and match cards; the read-only Listing page carries the same one-line note, no public link, no share and no control. |
| **Buyer** | Opens the tokenized proposal or visit link on an agent-only listing. | Seeing a marker that suggests a lesser property, or missing the answer controls. | The buyer pages are unchanged and never show the *Réservée aux agents* marker. |
| **Visitor** | Opens an old shared link to a hidden listing. | Learning that the property exists. | The 404 page is the same as for an unknown listing: no title, image, price, location or hint, no Open Graph / Twitter card. |
| **Listing's Agent** (notice recipient) | Gets the publication notice on Telegram or by e-mail. | Looking for a public link that must not exist. | A hidden listing's notice has no public URL, the cover is not clickable, and its one button opens Partner Central. |

### UX-2 — states, per screen

Every screen opens on its default (no-JavaScript) state; `?state=` shows the others.

| Screen (PRD §6) | Prototype file | States rendered |
|---|---|---|
| *Visibilité de votre annonce* | `partner-central/offer-property.html` | `step-visible` (default, *Visible sur Internet* preselected, step 7 of 8), `step-reserved`, `returned-reserved`, `returned-visible` (opened from *Modifier*, answer kept, *Revenir à la revue*). Narrow (390), tablet (768), desktop (1440). |
| Review and confirmation | `partner-central/offer-property.html` | `review-visible`, `review-reserved` (row *Visibilité de votre annonce* with its value and *Modifier*, step 8 of 8), `review-error` (submit failed, every answer kept), `confirmation-visible`, `confirmation-reserved` (the confirmation repeats the choice). |
| Mandate page — *Visibilité* (the only place visibility is changed) | `partner-central/mandate.html` | `reserved` (default; light-blue *Visible sur Internet* button on the *Visibilité* title line), `visible` (light-blue *Réservée aux agents Ndopify* button on the title line), `no-listing` (no Listing yet), `unavailable` (visibility read failed; the rest of the mandate renders, no button), `error` (switch failed), `flash-reserved` (hidden at once), `flash-visible` (shown again). |
| Listing page — visibility note (read-only) | `partner-central/listing.html` | `published-hidden` (default; lock icon + *Visible uniquement par les agents Ndopify* as meta text under the mandate metadata, no public link nor *Partager*, no section nor button), `published-visible` (web icon + *Visible sur Internet*, public link and *Partager*), `draft`, `verification` (in verification), `under-offer`, `closed` (RENTED), `unavailable` (listing read failed), `readonly` (another agent's reserved listing: lock icon + *Visible uniquement par les agents Ndopify*, no control), `readonly-visible` (another agent's visible listing: web icon + *Visible sur Internet*, no control). |
| Make-public confirmation | `partner-central/listing-public-confirm.html` | `confirm` (default; reached from the mandate page only — *Annuler* returns to the mandate still reserved, *Afficher sur Internet* to the mandate visible), `failed` (refused; nothing changed). |
| Agent cards and matches | `partner-central/agent-cards.html` | `home` (default; *Espace agent — Mes mandats*: listing lines with and without the marker), `matches` (*Suivi des correspondances*: reserved match with marker, visible match without, unreadable card), `listing-cards` (the shared Listing card: reserved, visible, unavailable). |
| Mandate contract line (PRD §5.2) | `partner-central/contract.html` | `reserved` (default, sale mandate 301), `visible` (rental mandate 203) — *Diffusion de l'annonce* line. |
| Public Listing page | `web/annonce.html` | Visible listing page, unchanged (copied from the baseline; `?sale=1` for the sale variant). |
| Public 404 | `web/404.html` | One page for a hidden listing's old URL and an unknown listing; no Open Graph / Twitter card. |
| Buyer proposal and visit pages | `web/proposition.html`, `web/visite.html` | Unchanged baseline pages (copied as-is): proposal PENDING, ACCEPTED, visit requested, unavailable; visit confirmed, requested…; never the *Réservée aux agents* marker. |
| Publication notice | `server/publication-notice.html` | `hidden` (default; Telegram and e-mail, no public link, *Ouvrir Partner Central*), `visible` (unchanged: *Voir l'annonce*). |
| Owner visibility e-mail | `server/owner-visibility-email.html` | `reserved` (default; became reserved), `visible` (became visible). |

**States the PRD names beyond the happy path (UX-2).** Empty: *no-listing* on the mandate page; the listing card's
*Photo indisponible* / *Annonce* fallback; the unreadable match card (*Annonce n° 606*). Loading: none — every page
is server-rendered on one request, no in-page fetch (the same reason the baseline records). Error: wizard submit
error (answers kept), visibility switch error (a flash at the top of the *Visibilité* section, on the mandate page —
the only place the switch exists), refused make-public confirmation (error inside the warning block), *Annonce
indisponible* (listing read failed), *Visibilité indisponible* (mandate page, secondary read). Denied: another
agent's listing is read-only — one-line note, no control; the public 404 for a hidden listing. Success:
*flash-reserved* and *flash-visible* flashes on the mandate page, the confirmation states. Partial: the mandate page
renders when only its visibility read failed; a card that cannot be read keeps its link and fallback identity,
without a marker. Interrupted and returning: *returned-reserved* / *returned-visible* (the owner comes back from
the review to change the choice; *Revenir à la revue* goes back); the mandate's *flash-visible* state and the
listing's *published-visible* state after a listing is shown again (the same URL works again and the listing's
one-line note reads *Visible sur Internet*). Narrow 390 px, tablet 768 px, desktop 1440 px; no JavaScript (defaults
render, state links and forms are real links / GET forms); keyboard focus and reduced motion (no page-owned
animation).

## Design system (UX-3, DS-1, DS-2)

- **Components reused, not restyled:** `.section` / `.section-list` and their h2/h3 scale; `.alert`
  (`--success`, `--error`, `--warning`, `--info`), including `form.alert--warning` as the step 2 confirmation
  (DESIGN.md › Confirmations); `.hint`; `.status-tag` (`--success`, `--warning`, `--info`, `--neutral`, `--type`,
  its `--hold` not needed here); `.btn` (`--primary`, `--outline`, `--secondary`, `--compact`, `--block`);
  `.review.review--edit` (wizard review) and `.review.review--reference` (mandate terms, contract preview);
  `.choices` / `.choice.choice--described` (the visibility radio group); `.progress` (step 7 of 8, project tag
  *Vente* / *Location*); `.form__actions` (Précédent first, forward button last); `.confirmation` and `.next-steps`;
  `.listing-card` and `.listing-facts`; `.mandate-card` and `.assignment` / `.assignment.match` /
  `.proposal-card`; `.co-brokerage-highlight`; `.agent-card`; `.activity-stats`; `.listing-gallery`;
  `.listing-sheet`; `.checklist`; `.listing-origin`; `.listing-public`; `.page-intro.mandate-intro`;
  `.back-link`; `.section-empty`; `.section-head` / `.section-head__title` (from `document.css`) with the light-blue
  compact action `.btn.btn--secondary.btn--compact` on the title line, exactly like *Envoyer au client* (mandate
  terms) and *Modifier l'annonce* / *Créer l'annonce* (mandate *L'annonce*). On the public site: the production 404
  DOM (`band`, `container`, `hero`, `site-header`, `site-footer`, `btn btn-primary`). Tokens: the tier-2 semantic
  tokens only (`--color-*`, `--space-*`, `--step-*`, `--radius-control`, `--target`, `--font-*`); no new hex, size,
  radius or spacing was introduced in the Partner Central pages.
- **Additions, page-level and composed from existing tokens (no new design-system component or variant):**
  - `.listing-visibility` — the Listing page's one-line visibility note beneath `.mandate__meta`, as **meta text**:
    same font and size as the mandate metadata (`--step-hint` = 0.875 rem, Montserrat 400, line-height 1.6, ink
    `--color-fg`, no badge, no control), with the **shipped** icon inline before the words at 1 rem (gap
    `--space-1`): the web/globe icon (the one `mandate.html`'s contact card already uses for *Nationalité*:
    `<circle r="10"/>` + `M2 12h20` + the two 15.3 arcs) for *Visible sur Internet*, the lock icon (the one
    `listing.html`'s *Accès et position* block already uses: `<rect x="4" y="10" width="16" height="10" rx="2"/>` +
    `M8 10V7a4 4 0 0 1 8 0v3`) for *Visible uniquement par les agents Ndopify*. Both icons are taken verbatim from
    the shipped Partner Central templates — the inline icon fragment (`fragments/icon.html`) and the web sprite
    (`fragments/icon-sprite.html`) carry neither, so the shipped templates draw them inline and the prototype does
    the same (no icon was invented). Spacing is the `.page-intro > * + *` 12 px rhythm under `.mandate__meta`. On
    another agent's listing (no mandate metadata line) the same line sits under the origin and co-brokerage lines.
    The mandate page's *Visibilité* value line uses the same shipped web icon.
  - `.visibility-note` — the discreet *Réservée aux agents* marker on agent-facing cards and matches only (the
    shared Listing card's aside, the mandate card's listing line, the match card): the lock icon and the word at
    `--step-hint`, weight 600, in `--color-fg` (not a muted grey: `#808080` on white is 3.95:1, below AA for small
    text). It follows the established *Meublé* line of the Listing card (icon + word at hint size) and is **not** a
    status badge — PRD D10 keeps the *Publiée* badge and asks for a marker, no new badge vocabulary.
  - `.visibility__current` / `.visibility__explain` — the *Visibilité* section's content on the mandate page only
    (the value line with its icon and one explanation sentence); the section is the shipped `.section` block, its
    action the shipped light-blue section-head button, its states the shipped `.alert`s. `.visibility .section-head
    .btn` only lets the button label wrap inside the button on the narrowest phones.
  - `.confirm-target` — the listing identity (title, mandate and listing numbers) above the confirmation block, a
    white keyline block like `.card`.
  - `.proto-bar` (prototype strip), the hub (`.hub-*`) and the message mockups' own review sheet
    (`server/assets/server.css`, `.tg-*`): prototype-only chrome, not product UI.
- **No DS-2 question:** no component or variant absent from the design system is needed; the one-line note, the
  marker and the section are compositions of documented components and tokens. If the design owner later wants
  *Réservée aux agents* named in `DESIGN.md`, that is a design-system change of its own (the prototype does not edit
  `DESIGN.md`).

## Critique (UX-4)

`impeccable detect` on every new page reports only the standing findings already recorded in DESIGN.md and in the
baseline prototypes, plus the message mockups' own tokens:

- **white on `--primary` 4.12:1** (primary buttons, `.proto-bar` links on the hub) — DESIGN.md › *Colors* documents
  the 4.12:1 brand exception for the primary button; the focus ring is the same token. Stands.
- **Montserrat** as primary font — the brand face (DESIGN.md › *Typography*). Stands.
- **`cramped-padding` / `tight-leading`** on `.review__item`, `.listing-facts`, `.project-tag` — the components' own
  shipped rules; the prototype does not restyle them (DESIGN.md › *Info lists*, *Listing card*). Stands.
- **`design-system-color/radius/font-size`** on `server/publication-notice.html` and
  `server/owner-visibility-email.html` — the e-mails' inline styles are the shipped MJML tokens (`mail.css`: page
  `#dbeafe`, card radius 30 px, reply note `#f1f5f9` / `#334155`, 13–15 px type) and the review sheet's neutral
  greys; they mirror the server templates, not the app sheets. Stands.
- **`overused-font`**, **`em-dash-overuse`** — brand font; em-dashes are French typography in the copy. Stands.
- **`low-contrast`** on the mockups' `#64748b` helper text (13 px) — the mail templates' `link-fallback` colour;
  copy only, not a control. Stands.

No finding was found on the new `.visibility*`, `.listing-visibility`, `.confirm-target` or `.proto-bar` rules (the
hub carries only the prototype's own state descriptions: `repeated-container-text`, `design-system-font` on the monospace
path labels — advisory, not product UI). Renders with `impeccable shot` and Playwright (`IMPECCABLE_BROWSER` =
Playwright Chromium) at **390 × 844, 768 × 1024 and 1440 × 900** on every screen and on the states listed above.

**Second pass — owner's review of 2026-12-21 (PRD §9 D12).** Re-rendered after the changes: the mandate page
(`reserved`, `visible`, `no-listing`, `unavailable`, `error`, `flash-reserved`, `flash-visible` — the *Visibilité*
section captured alone at the three widths) and the listing page (`published-hidden`, `published-visible`, `draft`,
`verification`, `under-offer`, `closed`, `readonly`, `readonly-visible`), the confirmation page (`confirm`, `failed`)
and the hub. Checked: the light-blue *Visible sur Internet* / *Réservée aux agents Ndopify* button sits on the
*Visibilité* title line at 390, 768 and 1440 px (the `.section-head` pattern of *Envoyer au client* / *Modifier
l'annonce*; the long label fits on the title line at 390 px and wraps inside the button below that), the section's
head → flash → value → explanation rhythm is the shipped `.section > * + *` spacing (12 px — the prototype sheet no
longer sets `margin: 0` on those lines), the listing page carries the one-line note 12 px under `.mandate__meta` and
no *Visibilité* section, button, form, marker or share control in any state, the confirmation's back link and
*Annuler* return to the mandate still reserved and its submit to the mandate's visible flash. No-JavaScript: one
state block visible on each page, the mandate's hide form is a real GET form, the listing shows its one-line note and
no control. Clicked flows re-run: mandate visible → hide → `flash-reserved`; mandate reserved → confirmation →
*Annuler* → mandate reserved; mandate reserved → confirmation → *Afficher sur Internet* → `flash-visible`. Fixes
made across the two passes: duplicate `id`s across pre-rendered states (suffixed per state so `aria-labelledby` stays
valid), the read-only gallery's 3-column grid filled with four thumbnails beside the hero, hub section spacing, dead
links pointed at pages that exist, and the listing cards' links updated to the remaining listing states. The wizard
flow was clicked through (step → review → confirmation).

**Third pass — owner's review of 2026-12-21, visibility note as meta text.** The Listing page's one-line note now
carries the shipped web or lock icon and the exact style of `.mandate__meta`. Re-rendered the listing page at 390, 768
and 1440 px in `published-hidden`, `published-visible`, `draft`, `verification`, `under-offer`, `closed`, `readonly`
and `readonly-visible` (full page and the intro block captured on its own). Checked in the browser: `.listing-visibility`
computes to the same font as `.mandate__meta` (Montserrat, 14 px, weight 400, line-height 22.4 px, `#040404`), sits
12 px under it (`.page-intro > * + *`), its 16 × 16 px icon is vertically centred (3 px from the 22 px line's top) and
does not change the line height; the line fits on one line at 390 px in both versions (web icon + *Visible sur
Internet*; lock icon + *Visible uniquement par les agents Ndopify*) and on the read-only listing under the origin and
co-brokerage lines; the reserved listing shows no public link, no *Partager* and no control. No-JavaScript: the
default state renders with the lock icon and the note; `impeccable detect` on the changed pages returns only the
standing findings above. The mandate page's *Visibilité* value line now uses the shipped web icon too (it was a
hand-drawn variant in the second pass); no icon was invented and no CSS token was added.

## Personas (UX-5)

- **Confused first-timer (the owner in the wizard):** the step's title and the helper copy say what is at stake
  without jargon; each option states its consequence in one line; the chosen option is outlined and tinted
  (`:has(input:checked)`); the review and confirmation repeat the answer in words.
- **Keyboard / screen-reader user:** wizard step is a `fieldset` with hidden legend + visible `h3`; the radio group
  is a named `fieldset` with a visible legend; the review's *Modifier* links keep a visually hidden context (*la
  visibilité de l'annonce*); the mandate's *Visibilité* section is a labelled `section` whose action is a real link
  (reserved → confirmation) or a real submit button (visible → hide), in the `.section-head` like the other sections;
  flashes use `role="status"` / `role="alert"` and `tabindex="-1"`; the prototype bar's state label is plain text.
- **Distracted mobile user:** the visibility step's two options stack full width (44 px minimum, 20 px radio); the
  confirmation's actions stack full width with the forward action on top; on the mandate page the *Visibilité*
  title line carries its action; on the listing page the visibility is one line under the mandate metadata, before
  the gallery and the public link/share.

## Assumptions and points to confirm

1. **Step number.** PRD §5.1 says the visibility step comes after *Vos coordonnées* and before the review, "(step 8;
   step 7 for a building sale)". Read with the screen table's "progress (x of 8)", the wizard now has 8 steps (7 for
   a building sale): *Visibilité de votre annonce* is **Étape 7 sur 8** and the review **Étape 8 sur 8** (building
   sale: 6 and 7). The building-sale variant is not rendered separately.
2. **Labels.** Step and review term *Visibilité de votre annonce*; values *Visible sur Internet* / *Réservée aux
   agents Ndopify*; switch buttons carry the target state's label (*Réservée aux agents Ndopify*, *Visible sur
   Internet*); the confirmation page's h1 asks *Afficher l'annonce sur Internet ?*, its submit is *Afficher sur
   Internet* and its way back *Annuler*; the contract line is *Diffusion de l'annonce : …*.
3. **Copy the PRD does not spell out** (to review): the success flashes *L'annonce est désormais réservée aux agents
   Ndopify.* / *L'annonce est de nouveau visible sur Internet.*; the wizard submit error *Votre bien n'a pas pu être
   enregistré. Réessayez.* (on the review, answers kept); the mandate page's unavailable line *La visibilité de
   l'annonce est indisponible pour le moment.*; the explanations in the *Visibilité* section (*Visible uniquement par
   les agents Ndopify. Elle n'apparaît ni sur le site public ni dans la recherche.* / *Votre annonce est publiée sur
   le site public et dans la recherche.*); the option details in the wizard.
4. **Publication notice of a hidden listing.** PRD §6 lists *Open Partner Central* as its action and says it has no
   public link or button: the mockup keeps the existing text and photo, adds the line *Réservée aux agents Ndopify*
   to the Telegram caption, says in the e-mail's *Prochaine étape* that the listing is not on the Internet, and shows
   one button, *Ouvrir Partner Central* (`partner.ndopify.com/listings/601`). The visible notice is unchanged
   (*Voir l'annonce*). If "no button at all" was meant, remove that one button.
5. **Owner e-mail.** One neutral subject for both directions (*La visibilité de votre annonce a changé* — no personal
   data), the agent's voice (*Comme vous me l'avez demandé…*), the consequence sentence of the PRD's confirmation in
   the "became visible" e-mail, and the reply path on WhatsApp (secondary button + reminder, no `Reply-To`) as in
   every customer e-mail.
6. **Placement (D12).** On the mandate page the *Visibilité* section sits under *L'annonce*, its action the light-blue
   compact button on the title line (`.section-head`); the confirmation page is reached from there only and returns
   to the mandate (*Annuler* → still reserved, *Afficher sur Internet* → visible). On the listing page the visibility
   is one line of meta text under `.mandate__meta` — shipped web icon + *Visible sur Internet*, shipped lock icon +
   *Visible uniquement par les agents Ndopify* — same font style and size as the mandate metadata, with no section,
   button, flash or error state; on another agent's listing, which has no mandate metadata line, the same note sits
   under the origin and co-brokerage lines; the page has no share or public link when reserved. The icons are the
   shipped inline ones (the icon fragment and the web sprite carry neither), not new drawings.
7. **Radio field token:** `name="internetVisibility"`, values `PUBLIC` (Visible sur Internet) and `AGENTS`
   (Réservée aux agents Ndopify) — the prototype's placeholder; production names the field on the mandate DTO.
8. **Prototype-only mechanics:** the hide form and the confirmation form are GET forms that land on the mandate
   page's flash state (production POSTs and redirects); the wizard's *Suivant* and *Enregistrer mon bien* are links
   updated by `prototype.js`; other wizard steps' *Modifier* and *Précédent* are inert here (steps outside PRD-006
   are not reproduced).
9. **Sample data** (synthetic, PRIV-19): listed on the hub (`index.html#samples`); the wizard's sample is the sale
   mandate 301. The buyer pages keep the baseline's own sample (villa in Bonapriso) since they are unchanged; the
   *Contacter l'agent* form of a hidden listing never exists publicly (the 404 replaces the page).
10. **No new component or variant** is raised as a DS-2 question (see *Design system*).
