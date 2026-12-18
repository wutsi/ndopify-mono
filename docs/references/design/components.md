# Components

Part of the [Ndopify design system](../../../DESIGN.md).

## Buttons

| Variant   | Background           | Text          | Border                     | Elevation    |
|-----------|----------------------|---------------|----------------------------|--------------|
| Primary   | Primary              | White         | none                       | Primary glow |
| Secondary | Background/Secondary | Text/Default  | none                       | none         |
| Outline   | transparent          | Text/Default  | `1px solid` Border/Default | none         |
| Disabled  | Background/Disabled  | Text/Disabled | none                       | none         |

All variants share button typography and `lg`/`xl` padding, and are pill-shaped. On hover, the primary variant
darkens to `#111184` background with white text (`button-primary-hover`). The source doc does not define hover
states for the Secondary or Outline variants — don't invent one; leave them unstyled on hover until specified.

A disabled button of any variant (`disabled` attribute or `aria-disabled="true"`) takes `button-disabled`: gray
`#808080` fill with white text, the same typography, padding and pill shape, no hover change and no glow (the
primary glow marks the active call to action). The source doc doesn't say whether a disabled Outline button keeps
its border; drop it, since the fill already outlines the shape. Don't fade an enabled variant with `opacity` instead.

Established implementation variants (not in the source doc):

- **Danger (`btn--danger`):** white on `text-error` (`#8b0000`, 10:1), darkened on hover. Only for a destructive or
  irreversible action — cancel a mandate or a visit, refuse a request, declare an absence, delete a document,
  disconnect Telegram. See [*Destructive actions*](patterns.md#destructive-actions).
- **Compact (`btn--compact`):** any variant, smaller padding and the hint font size, no glow. For a secondary action
  inside a card or a line (*Ajouter un document*, the WhatsApp button beside a number) — never the page's main call to
  action.
- **Inline link button (`link-button--inline`):** a `<button type="submit">` styled as a link, for a one-word action on
  a card's status line (*Renvoyer le lien*). It's exempt from the 44px target so the card keeps its height; use it only
  inside a line of text, never as a standalone action.

## Status badges

A status badge is a small pill that names an item's state in words. Partner Central's class is `.status-tag`
(`--info`, `--success`, `--warning`, `--error`, `--neutral`, plus `--type`, `--profile` and `--hold`), the public web
app's is `.badge` (`--info`, `--success`, `--warning`, `--state`); a new variant uses its module's class, with the tone
names below.

- **Style:** `rounded/full`, a `1px solid` border, the hint font size (`0.875rem`), weight 600, `nowrap`; the
  status's background / text / border triad. `--neutral` is ink on the page background with the strong border.
- **The tone says what the reader must do, not which word the label uses:**

  | Tone      | Means                                   | Examples                                                                                     |
      |-----------|-----------------------------------------|----------------------------------------------------------------------------------------------|
  | `info`    | new, or in progress — nothing to do yet | Assigné, Nouveau, En cours, En cours d'analyse                                               |
  | `warning` | the agent has something to do           | En approbation, À confirmer, À corriger, Absence, Expirée (a match, which can be sent again) |
  | `success` | done, or a positive answer              | Actif, Confirmée, Terminée, Intéressé, Analysé, Vérifié                                      |
  | `neutral` | over, nothing left to do                | Fermé, Annulé(e), Expirée (a visit), En attente (the customer's move)                        |
  | `error`   | a failure                               | outcome flashes, and the one offer end-state exception below                                 |

  So the same word can take two tones: an expired match is `warning` (re-sendable), an expired visit `neutral`.
  The exception (#629): the offer end states use `error` — the *Annulée* badge (a fallen-through deal) and the
  *Sans suite* state panel's alert — because that failure is what the reader must see; every other status badge
  stays out of `error`.
- **Kind badges:** `--type` (Vente / Location) says what the item is, not its state: an ink keyline (`text-default`
  border and text on white), never a status colour. A time marker such as *Expirée* on a document sits beside the
  status the same way. `--profile` (*Expat*, #448) says what the **customer** is: a filled ink pill (`text-default`
  background and border, white text), the same shape and size as `--type`, never a status colour and always with its
  word. At most one, beside the attribute it qualifies (the contact card's *Nationalité* line) — or, on a card that
  shows no such attribute (the offer card), on the left of its CTA row, wrapping above the buttons below 640 px —
  never in an item's header or title row.
- **One status badge per item**, plus at most one `--type` badge and one `--profile` badge, never side by side. Never
  two status colours side by side.
- **Labels** are short French words: a past participle for a state (Confirmée, Analysé), "À + infinitif" for a pending
  action (À confirmer, À corriger). Never the raw enum value, and never *En cours* for a state the server didn't
  report (an unknown or not-yet-read state has no badge).
- **Wrapping:** a badge never wraps, except `--hold`, whose label is a sentence (it wraps within the page instead of
  widening it).
- **Not colour alone:** the badge always carries its text; never a coloured dot or border without words.
- The tones and labels live in the view rules (`MandateRules.Tag(label, style)`, `MatchRules`, `VisitRules`,
  `MandateDocumentLabels`), never in a template.

## Tables

- **Header (`table-header`):** `surface-high` (`#1d7edf`) background, white text.
- **Content rows:** alternate between `surface-lowest` (`table-row-default`, `#ffffff`) and `surface-low`
  (`table-row-alt`, `#f8f8f8`) for readability on long rows; both use `text-default` for text. Use the `surface-*`
  tokens here, not `primary`/`background-default`/`background-secondary` — the source doc ties Tables
  specifically to the Surface palette, even though some values coincide numerically. The source doc specifies
  the alternation itself but not a starting row (first row default vs. alt) — pick either, consistently, per
  table.

## Info lists (review)

A label/value sheet of one entity: a wizard recap, a mandate's terms, a completed visit, a document's fields, a
listing's specs. Established pattern, in `partner-central.css` (and the e-signature stylesheet, which ships the same
component):

- **Anatomy:** `<dl class="review review--{variant}">`, one `.review__item` per fact: a `.review__term` (600) and one
  `.review__value` (a second `.review__value` holds a `.review__edit` link). The hairline is a `border-top` on
  `.review__item + .review__item`, never after the last row; the first row has no top padding.
  `.review__multiline` keeps the line breaks the user typed.
- **One variant per list**, in the list's class; the bare `.review` is the anatomy, not a look:

  | Variant | Where | Layout |
  |---|---|---|
  | `--edit` | Wizard recaps (join, offer-property, find-property) | Term full width; the value and *Modifier* on one line, value left, edit right. |
  | `--reference` | Mandate terms, co-brokerage, key and more criteria; assignment details; completed visit; close recap; contract preview; document fields; e-signature summary | Label above its value below 640px; two columns `minmax(6.5rem, 12rem) minmax(0, 1fr)` from 640px, `md` block padding, term at hint size. |
  | `--specs` | Listing sheet (*Le bien*, *Loyer et conditions*) | Label above its value below 640px; from 640px, label left at hint size, value right and bold. |
  | `--media` | KYC photos | Term left, edit right from 640px, thumbnails full width under it. |

- **Rows the view builds go through the fragment.** A `List<ReviewRowView>` (label, value, multiline) renders with
  `fragments/review.html :: items(rows)` inside the page's own `<dl>`; the page keeps its variant class and its
  `data-*` hooks. A row with markup (photo, hint, badge, link, share, two values) stays inline with the same classes
  and still carries the variant. Values go through the module's `TenantFormatter`.
- **No page overrides and no trailing rule:** a page stylesheet never restyles `.review`; its layout lives in the
  component's own sheet.

## Signature block

A signed answer's proof: the **e-signature portal's** offer page *Signature* section (established pattern, in
`offers.css`). The agent offer pages dropped theirs in #629, so this block is never a guarantee for them; the state
panels there keep only their own dates. One block per signer, repeated from the list the view builds.

- **Anatomy:** the section is `.home-section.offer-signatures`, `aria-labelledby` its `h2` *Signature*; one
  `article.signature.card` per signed answer, in the server's order, with an `h3.signature__title` naming the
  signer's side as the reader sees it: on the search mandate's agent's page (A), *Votre client* for the buyer and
  *Le propriétaire* (*Le vendeur* on a sale) for the owner; on the listing mandate's agent's page (B), *L'acheteur*
  and *Votre propriétaire*. The label and the QR `alt` are built once by the view, never hard-coded in the template.
- **Two columns:** `.signature-qr` holds the QR link left and `.signature-qr__lines` right, from 640 px; below it the
  columns stack (QR above the details) and the `.hash` wraps anywhere, so nothing scrolls sideways at 390 px or at
  200 % zoom.
- **The QR link:** `.signature-qr__code` is an anchor holding the 96 × 96 image alone (`width="96" height="96"`), with
  no visible caption and no visually hidden duplicate. The image's `alt` is the link's accessible name and names the
  action and the signer (*Vérifier la signature de {legal name} (QR code)*), so repeated blocks stay distinct; a
  signature without a QR renders no anchor.
- **The details:** `.signature-qr__lines` at `--step-hint`; the legal name at 600 (`.signature__name`), *Signée le
  {date} à {time}* in the tenant's format, and *Hash : {hash}* with the monospace `.hash`.
- **Tokens:** the shipped `.home-section` (`--space-4` rhythm, `--color-border`), `.card` (`--color-surface`,
  `--color-border`, `--rounded-none`) with its inset overridden to `--space-3` (a deliberately denser card, see
  *Cards*), `.signature-qr*` (`--space-3`, `--space-1`), `--step-h4` (signer label), `--step-hint` (details),
  `--color-focus`. No new hex, size, radius or spacing value.
- **Truth:** the block shows the signature's record only — the legal name, the date and time, the hash and the
  QR/verify URL. Never the IP address, browser, salt, a contact detail or an identity document, and *Vérifier la
  signature* describes the public check, never a verified identity or a verified customer.

## Cards

- **Title (`card-title`):** center-aligned. This is the only card styling the source doc defines. `textAlign` isn't
  one of the spec's recognized component sub-tokens, same caveat as [`borderColor`](patterns.md#alerts-and-outcome-flashes): kept anyway since it's the
  most direct expression of a real, source-doc-defined rule.
- **Box (established pattern, not in the source doc — Partner Central's `.assignment` / `.mandate-card` and the
  public web app's `.card` already ship it identically):** a `surface-lowest` fill (white), a `1px solid`
  `border-default` keyline, `xl` (`1.5rem`) inset on every side, and **square corners** (`rounded/none`, no radius)
  with no shadow. The fill is the same white as `background-default`, so on a white page the keyline is what draws
  the card: don't drop it, don't add a radius, don't add a shadow. A card that is deliberately denser (a match row,
  `.match`; the boxed agent card, `.agent-card--standalone`) declares its own smaller inset and says why where it's
  defined — the default stays `xl`.
- **Interactive card:** a card that is one link makes the title's link cover the whole box (the card is
  `position: relative`, the link's `::after` is `inset: 0`), so the target is the card, not the words. On hover the
  keyline turns ink (`text-default`) and the title underlines; keyboard focus draws the focus ring on the card
  itself, never on the covered link. The card never gets a fill change or a lift on hover.
- **Content order on a list card (established pattern, Partner Central's mandate, match and visit cards):** the title
  is the link to the item; then one line of facts joined by " · " (score · quartier · **loyer en bref**, the amount in
  bold and short, see [*Displaying values*](values.md#displaying-values)); then the badges; then at most one line of status text ("Envoyé le …"),
  which may carry an inline link button. A card is for phones first: what doesn't fit those lines (description,
  remarks, the full address) is on the item's page, not wrapped onto the card.

## Listing card

One listing, shown the same way wherever a page names it (#721). Partner Central's class is `.listing-card`, one
shared fragment. It is an [Interactive card](#cards): the whole card opens the listing.

- **Where:** the mandate page's *L'annonce*, the agent profile's *Ses annonces* and the visit page. Not for a card
  that carries actions of its own (the search mandate's match cards, which can't be one link), nor for the *Mes
  mandats* listing line.
- **Anatomy, in order:**
  1. **Media:** the listing's hero photo, cropped to its frame (`object-fit: cover`, decorative `alt=""`: the title
     names the card). Without one, the placeholder on the `background-secondary` fill: the house icon and its words, *Aucune
     photo* (the listing has none) or *Photo indisponible* (its images, or the listing itself, could not be read).
     Never the icon alone.
  2. **Title:** the card's **only link**: the listing's generated title without its *Annonce ·* prefix: the short
     type, then the neighbourhood, else the city (*Appartement, Bonapriso*). The same rule applies for every status,
     including a draft, and the rooms stay in the facts. Weight 600, body size on a phone, `h4` size from 640 px. Its
     element follows the page outline (a heading under a section heading, else a `<p>`).
  3. **Facts:** the shared `.listing-facts` line without its box: rooms, bathrooms, area, each icon + value at the
     hint size, wrapping between facts, never inside one. Only the stated facts; with none, no line. No furnishing,
     no parking.
  4. **Price:** short (`compactMoney`, see [*Displaying values*](values.md#displaying-values)), the amount bold
     (600), *" / mois"* on a rental only; a sale reads *45M FCFA*. Never wraps.
  5. ***Meublé*:** its own line (sofa icon + word, hint size) only when the listing is furnished. Never *Non meublé*,
     never on a sale, and never repeated in the facts.
  6. **Status badge:** the listing's [status badge](#status-badges) (`ListingRules.tag`) for every status **except
     *Publiée***: *Brouillon* (`info`), *À corriger*, *En vérification*, *En attente* (`warning`), *Vérifiée*, *Sous
     offre* (`success`), *Fermée* (`neutral`). A published listing whose mandate is under offer shows *Sous offre*.
- **No visible listing number.** The link's accessible name may end with a visually hidden *, annonce n° 501*.
- **Layout (as the #632 mandate card):** the card has no inset of its own. The photo is flush with its edges (no
  padding or margin, the card's `overflow: hidden`), and the details carry the default `xl` inset. Below 640 px the
  card is stacked: the photo on top, full card width at 3/2, then the details. From 640 px it has two columns: the
  photo fills a `14rem` column edge to edge, top to bottom (at least its 3/2 height, `object-fit: cover`), and the
  details sit in the other column. The details are the title, the facts, then one wrapping row with the price,
  *Meublé* and the badge, at every width. Never the photo beside the text on a phone, and never a third column.
- **Interactive behaviour:** the Interactive card's rule, unchanged. The title's link covers the card. On hover the
  keyline turns ink and the title underlines. Keyboard focus draws the focus ring on the card (`:has()`), and the
  link keeps its own ring where `:has()` is unsupported. No fill change and no lift. Nothing else on the card is
  interactive, so a page action about the listing (the draft's *Modifier l'annonce*) sits in the section head, never
  on the card.
- **Unavailable listing:** a listing that cannot be read still renders the card as one link to it: the *Photo
  indisponible* placeholder and the title *Annonce*, with no facts, price, *Meublé* or badge. The rest of the page
  renders.

## Activity line

One line that counts what a mandate has produced: a signed search's activity (*6 biens · 3 intéressés · 3 visites*)
or a published listing's (*128 vues · 3 intéressés · 3 visites*). Established pattern (Partner Central
`.activity-stats`, the one class that replaced `.search-stats` and `.listing-stats`).

- **Anatomy:** a `p.activity-stats` holding the bar-chart icon (`aria-hidden`), a visually-hidden prefix (*Activité de
  la recherche :* / *Activité de l'annonce :*) so a screen reader says what the numbers are, then the counts joined by
  " · " at the hint size (`step-hint`). No label, no title, no helper text.
- **The band:** a light-gray fill (`surface-alt`), `space-2` above and below, `space-3` on the sides, no keyline, no
  radius, the full width of its container (the global `p` measure is lifted). It is the same band on every page: a rule
  of the component, never a per-page override.
- **Wrapping:** a long line wraps **between** counts, never inside one (a count's words are joined by no-break
  spaces); the icon stays with the first line.
- **Linked variant (`.activity-stats--link`):** a signed search's line on a Mes mandats card, whose text is the link to
  the mandate's *Suivi des correspondances*. It keeps to **one line**, cut with an ellipsis, and the link is the
  band's whole height (the touch target).
- **Zero rule:** a count of 0 is left out (*128 vues · 2 visites*, never *Aucune visite*). A line where every count is
  0 is **not rendered** (no empty band, no *Aucun bien correspondant*). The rule belongs to the line, not to the
  wording another screen gives the same figure.
- **Wording:** *N intéressé(s)* on every page, the same word the search's line uses: the number and the word are joined
  by a no-break space, with no *personnes* and no feminine form. The zero rule above is unchanged.
- **Where:** Mes mandats' cards (search, linked; listing), the mandate page under the steps (search and listing) and the listing page; each keeps its own gate: a search's `APPROVED` (on its card and the mandate page), a listing's `PUBLISHED` state on its card and the listing page, and on the mandate page its `PUBLISHED` listing or a `CLOSED` / `CANCELLED` listing mandate with a listing (whatever the listing's status).

## Navigation

Established implementation pattern (not specified in the source doc):

- **Header links (desktop, from `768px`):** Locataires / Propriétaires / Agents are pill-shaped links. The current
  section (`aria-current="page"`) is the only one filled: `background-secondary` (`#e4edf7`) with `text-info`
  (`#1e3a8a`); hovering another link uses `surface-low` (`#f8f8f8`) with `text-info`. Links use `rounded/full` and
  `md`/`lg` padding; the current state never relies on an underline.
- **Don't fill the current item with `primary`:** the header stays quiet so the page's primary call to action remains
  the only strong blue.
- **Below `768px`:** the list moves into the drawer opened by the `.nav-toggle` button; the desktop pill styling does
  not apply there.

## Sections

One section block across Partner Central, the e-signature portal and ndopify-web (established pattern; #743).

- **Container:** a page's sections live in a `.section-list` (`display: flex; flex-direction: column; gap: var(--space-5)`
  in Partner Central and the e-signature portal, `--space-2xl` = `calc(var(--space-xl) * 2)` in ndopify-web, both 3 rem).
  The list owns the gap; a `.section` has no margin, padding or border of its own, so a `[hidden]` section collapses
  and leaves no gap or separator. Every app keeps `[hidden] { display: none !important; }`. Nested sections (the
  listing verification checklist) use a nested `.section-list`.
- **Inside a section:** the direct-child rhythm stays (`> * + *` is `--space-3` in Partner Central and the e-signature
  portal, `--space-lg` in ndopify-web); not a flex column, which would stretch buttons and lone links to full width. In
  ndopify-web the base heading and paragraph margins are reset inside a section so it reads like Partner Central's.
- **Headings:** `h2` is a section title, a label: one size, `--step-h3`, set once in the base styles (ndopify-web
  aliases `--step-h3` to its responsive `--h3-size`). `h3` is a sub-block title: Lora at `--step-h4` in all three apps.
  No page overrides a section's h2/h3. Alert titles (`h1.alert__title`, `h2.alert__title`) keep their body-size rule;
  the e-signature contract's legal HTML (`.contract h3` / `h4`) keeps its own scale.
- **No intro paragraph:** the content starts under the h2; an explanation belongs in the empty state or a field hint.
  State panels (`.mandate-panel`, `.visit-panel`, `.visit-state`) are the exception: their paragraph is the content.
- **Empty state (`.section-empty`):** one light box — light surface fill (`--surface-low` / `--color-surface-alt`),
  `--space-4`-scale inset (`--space-xl` on ndopify-web), centred text, existing tokens. The copy rule is
  [*Empty states*](patterns.md#empty-states); a fragment's own empty label (`.match-fragment--empty`) is not a section
  empty state.
- **Where:** Partner Central's page sections (home, mandate, offer, listing, agent, login, performance, documents),
  the e-signature offer sheet, and ndopify-web's in-page listing, match (including the answer block) and visit
  sections. The visit state panels keep their own panel box and paragraph. The offer form's *Le bien* block and the
  document page's *Données lues* / *Pages* blocks are `.section` blocks in a `.section-list`, not exceptions.

## Band

The full-bleed marketing band of ndopify-web (established pattern, out of the Sections rule; #743). Partner Central
and the e-signature portal have no band.

- **Anatomy:** `<section class="band">` or `<section class="band band--secondary">`, with its content in a `.container`
  and an optional `.band__head` (`.band__head--prose` for a run of body copy) holding the band's h2 and lead paragraph.
- **Look:** `.band` keeps the marketing band padding (`clamp(3rem, 2rem + 6vw, 6rem)` block,
  `clamp(1rem, 5vw, 4rem)` inline) and the default white background; `.band--secondary` paints the pale blue
  `background-secondary`; `.band__head` keeps its spacing below the heading and its lead paragraphs' base copy and
  margins unchanged.
- **Not a section:** a band carries no `.section-list` gap and no `.section-empty`; it is not renamed `.section` so
  that `.section` / `.section-list` mean the shared section block across the three apps. Its headings follow the
  global heading scale (`h2` = `--step-h3`).

## Not yet specified

The source doc does not define Tabs — don't invent styling for them; flag them as missing if needed before the
source doc is updated.
