---
version: alpha
name: Ndopify Design System
description: Design tokens and UI guidance for the Ndopify website, sourced from the canonical Ndopify design doc.
colors:
    primary: "#1d7edf"
    background-default: "#ffffff"
    background-secondary: "#e4edf7"
    background-success: "#f0fdf4"
    background-info: "#dbeafe"
    background-warning: "#fef3c7"
    background-error: "#fef2f2"
    background-disabled: "#808080"
    text-default: "#040404"
    text-disabled: "#ffffff"
    text-success: "#155724"
    text-info: "#1e3a8a"
    text-warning: "#78350f"
    text-error: "#8b0000"
    border-default: "#dfdfdf"
    border-success: "#dcfce7"
    border-info: "#bfdbfe"
    border-warning: "#fef08a"
    border-error: "#fee2e2"
    surface-lowest: "#ffffff"
    surface-low: "#f8f8f8"
    surface-default: "#dbeafe"
    surface-high: "#1d7edf"
typography:
    h1:
        fontFamily: Lora
        fontWeight: 700
        fontSize: "3.2rem"
    h2:
        fontFamily: Lora
        fontWeight: 700
        fontSize: "2.4rem"
    h3:
        fontFamily: Lora
        fontWeight: 700
        fontSize: "1.6rem"
    h4:
        fontFamily: Lora
        fontWeight: 700
        fontSize: "1.2rem"
    body-md:
        fontFamily: Montserrat
        fontSize: "1rem"
        fontWeight: 400
    label-success:
        fontFamily: "{typography.body-md.fontFamily}"
        fontSize: "{typography.body-md.fontSize}"
    label-info:
        fontFamily: "{typography.body-md.fontFamily}"
        fontSize: "{typography.body-md.fontSize}"
    label-warning:
        fontFamily: "{typography.body-md.fontFamily}"
        fontSize: "{typography.body-md.fontSize}"
    label-error:
        fontFamily: "{typography.body-md.fontFamily}"
        fontSize: "{typography.body-md.fontSize}"
    button:
        fontFamily: "{typography.body-md.fontFamily}"
        fontSize: "1rem"
        fontWeight: 600
spacing:
    sm: "0.25rem"
    md: "0.50rem"
    lg: "0.75rem"
    xl: "1.5rem"
rounded:
    none: "0"
    full: "30px"
assets:
    logo-light: src/main/html/assets/images/logo.png
    logo-dark: src/main/html/assets/images/logo-dark.png
    icon-light: src/main/html/assets/images/icon.png
components:
    button-primary:
        backgroundColor: "{colors.primary}"
        textColor: "#ffffff"
        typography: "{typography.button}"
        rounded: "{rounded.full}"
        padding: "{spacing.lg} {spacing.xl}"
    button-primary-hover:
        backgroundColor: "#111184"
        textColor: "#ffffff"
    button-secondary:
        backgroundColor: "{colors.background-secondary}"
        textColor: "{colors.text-default}"
        typography: "{typography.button}"
        rounded: "{rounded.full}"
        padding: "{spacing.lg} {spacing.xl}"
    button-outline:
        backgroundColor: "{colors.background-default}"
        textColor: "{colors.text-default}"
        borderColor: "{colors.border-default}"
        typography: "{typography.button}"
        rounded: "{rounded.full}"
        padding: "{spacing.lg} {spacing.xl}"
    button-disabled:
        backgroundColor: "{colors.background-disabled}"
        textColor: "{colors.text-disabled}"
        typography: "{typography.button}"
        rounded: "{rounded.full}"
        padding: "{spacing.lg} {spacing.xl}"
    alert-success:
        backgroundColor: "{colors.background-success}"
        textColor: "{colors.text-success}"
        borderColor: "{colors.border-success}"
        typography: "{typography.label-success}"
    alert-info:
        backgroundColor: "{colors.background-info}"
        textColor: "{colors.text-info}"
        borderColor: "{colors.border-info}"
        typography: "{typography.label-info}"
    alert-warning:
        backgroundColor: "{colors.background-warning}"
        textColor: "{colors.text-warning}"
        borderColor: "{colors.border-warning}"
        typography: "{typography.label-warning}"
    alert-error:
        backgroundColor: "{colors.background-error}"
        textColor: "{colors.text-error}"
        borderColor: "{colors.border-error}"
        typography: "{typography.label-error}"
    table-header:
        backgroundColor: "{colors.surface-high}"
        textColor: "#ffffff"
        typography: "{typography.body-md}"
    table-row-default:
        backgroundColor: "{colors.surface-lowest}"
        textColor: "{colors.text-default}"
        typography: "{typography.body-md}"
    table-row-alt:
        backgroundColor: "{colors.surface-low}"
        textColor: "{colors.text-default}"
        typography: "{typography.body-md}"
    card:
        backgroundColor: "{colors.surface-lowest}"
        textColor: "{colors.text-default}"
        borderColor: "{colors.border-default}"
        typography: "{typography.body-md}"
        rounded: "{rounded.none}"
        padding: "{spacing.xl}"
    card-title:
        typography: "{typography.body-md}"
        textAlign: center
---

## Overview

Ndopify is a rental platform whose brand promise is trust and verification — tagline "Logements vérifiés.
Locations fiables" (French) / "Verified homes. Trusted rentals" (English). The UI should read as clean,
trustworthy, and mobile-money-oriented: a bright white surface, a single confident blue accent (`primary`) for
calls to action, soft pill-shaped buttons, and a serif/sans pairing (Lora headings over Montserrat body copy) that
feels approachable but credible. Favor generous whitespace and one clear primary action per screen over dense,
busy layouts.

Logo and icon assets checked into this repo, under `src/main/html/assets/images/`:

- `logo.png` — full wordmark, dark/black-on-transparent, for use on light surfaces (Background/Default,
  Background/Secondary). Matches the source doc's "Logo (Light variant)" Canva design.
- `logo-dark.png` — full wordmark, light/white-on-transparent, for use on dark surfaces (the primary blue or other
  dark backgrounds). Renders as just the blue-and-black mark with no visible text when previewed on a white
  background — that's expected, the wordmark is white. Matches the source doc's "Logo (Dark variant)" Canva design.
- `icon.png` — mark only (no wordmark), dark/black-on-transparent, for use on light surfaces. Matches the source
  doc's "Icon (Light variant)".

## Colors

- **Primary (`#1d7edf`):** the sole accent color — used for the primary button and other core interactive elements.
- **Background (`#ffffff` default, `#e4edf7` secondary):** white is the base surface; the soft blue-tinted
  secondary is used for secondary buttons.
- **Surface (`#ffffff` lowest, `#f8f8f8` low, `#dbeafe` default, `#1d7edf` high):** a separate palette the source
  doc defines specifically for layered/elevated content — currently only consumed by the Tables component
  (`surface-lowest`/`surface-low` alternating rows, `surface-high` header). `surface-high` and `surface-low`
  happen to share hex values with `primary` and the table's old literal gray respectively, but they're distinct
  named tokens in the source doc — don't collapse them into `primary`/`background-*`. `surface-default`
  (`#dbeafe`, incidentally identical to `background-info`) isn't consumed by any component yet.
- **Text (`#040404` default, `#ffffff` disabled):** near-black for readable body/heading text; white for text on a
  disabled control. `text-disabled` was `#808080` (gray) before the source doc moved that gray to
  `background-disabled` — it's now the *fill* of a disabled control, not a text color. Don't use `text-disabled`
  on a light background: white on white is invisible.
- **Disabled (`#808080` background, `#ffffff` text):** the pair for a disabled button (`button-disabled`). The
  source doc defines them as color tokens; their use for buttons is the design owner's direction.
- **Status colors (success / info / warning / error):** each status has a matching background, text, and border
  triad (e.g. success = `#f0fdf4` background / `#155724` text / `#dcfce7` border) used together for alerts, badges,
  and form validation — never mixed across statuses. The source doc lists a single value per status/text/border
  row (no distinct dark-theme values), i.e. there is no separate dark-theme palette defined yet.

### Tokens in CSS

The token names above are canonical: a stylesheet declares each value once, as `--<token>` (`--background-info:
#dbeafe`, `--spacing-lg`, `--rounded-full`). A module may give a token a semantic alias that points at it
(Partner Central's `--color-info-bg: var(--background-info)`), and its rules may use either name — but an alias never
re-declares a hex, and no module adds a new set of names. A value missing from the table is added to the table first
(see *Do's and Don'ts*), never to one stylesheet.

## Typography

- **Headings:** `Lora`, weight 700 (bold) — sizes H1 `3.2rem`, H2 `2.4rem`, H3 `1.6rem`, H4 `1.2rem`.
- **Body:** `Montserrat`, weight 400, base size `1rem`.
- **Buttons:** `Montserrat`, weight 600 (semi-bold), size `1rem`, normal case (no uppercase transform).
- **Font source:** the source doc now explicitly tags both `Lora` and `Montserrat` as Google Fonts. Load them via
  the Google Fonts stylesheet/`@import` (or self-host the same families) rather than assuming a system font
  fallback is acceptable — this isn't a `typography.*` sub-token the DESIGN.md spec models (there's no
  `fontProvider`/`fontUrl` field), so it's documented here as implementation guidance instead.
- The source doc doesn't specify a distinct typeface/size for table or card text — both default to body typography
  (`Montserrat`, `1rem`, weight 400) until the source doc says otherwise.

## Layout

Spacing follows a small, fixed scale rather than a grid system: `sm` (`0.25rem`), `md` (`0.50rem`), `lg`
(`0.75rem`), and `xl` (`1.5rem`). Buttons use `lg` for vertical padding and `xl` for horizontal padding; apply the
same scale for consistent rhythm between other UI elements until a grid/breakpoint system is defined.

## Elevation & Depth

The design is otherwise flat — the only elevation cue is a soft blue glow under the primary button
(`0px 4px 12px rgba(29, 126, 223, 0.25)`), signaling it as the page's main call to action. Secondary and outline
buttons, tables, cards, and all other surfaces stay shadow-free — the source doc defines no elevation beyond the
primary button glow.

## Shapes

Every interactive control is fully rounded ("pill", `30px` radius) — there are no sharp-cornered buttons. The
outline button variant additionally uses a `1px solid` border in `border-default` (`#dfdfdf`) since it has no
fill to define its edge. Cards are square (`rounded/none`, see *Cards*). The source doc defines no radius for
tables — leave their corners unstyled (square) until specified.

## Components

### Buttons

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
  disconnect Telegram. See *Destructive actions* below.
- **Compact (`btn--compact`):** any variant, smaller padding and the hint font size, no glow. For a secondary action
  inside a card or a line (*Ajouter un document*, the WhatsApp button beside a number) — never the page's main call to
  action.
- **Inline link button (`link-button--inline`):** a `<button type="submit">` styled as a link, for a one-word action on
  a card's status line (*Renvoyer le lien*). It's exempt from the 44px target so the card keeps its height; use it only
  inside a line of text, never as a standalone action.

### Destructive actions

Never a JavaScript `confirm()`. A destructive action takes two steps, both working without JavaScript:

1. A link (often `btn--danger`) to the same page with a query parameter and an anchor (`?end=cancel#end-title`,
   `?disconnect=1`), which renders the confirmation server-side: what will happen, and what can't be undone.
2. A `btn--danger` submit that names the action ("Confirmer l'annulation", "Déconnecter Telegram", "Supprimer"),
   never "OK" or "Oui", next to a non-danger way back.

The result comes back as an outcome flash (below).

#### Danger zone (placement)

An action that deletes or cancels the page's own object (delete a document or a draft offer, cancel a mandate,
disconnect Telegram) sits in a danger zone: the page's last section, after everything else, away from the
page's other actions.

- **Content:** a heading that names the action ("Supprimer le document", "Annuler le mandat"), never "Zone de
  danger" or "Danger"; one sentence on what will happen and what can't be undone; the `btn--danger` link of
  step 1. Several such actions share one section, under a heading that names what they end ("Fin du mandat") or a
  neutral one ("Actions irréversibles").
- **Confirmation:** step 2 renders in the same section, in place of the link, and the link's anchor points at the
  section's heading (`#end-title`).
- **State:** render the section only when the action is possible; never an empty section or a disabled
  `btn--danger`.
- **Other final actions:** an action that ends the object normally (*Fermer le mandat*) is final too, so it shares
  the danger zone with the destructive one (*Annuler le mandat*), each keeping its own style (`btn--outline` and
  `btn--danger`); the reader picks between the ways to end the object in one place.

Exceptions — the action stays where it is, still `btn--danger` and still two steps:

- **The page exists for that decision:** a visit request's *Refuser la demande* sits beside *Accepter*, and
  *Annuler la visite* / *Déclarer l'absence* sit in the visit's action panel. Moving one answer to the bottom
  would hide half of the decision.
- **The action targets an item, not the page's object:** removing a row of a list goes on that row, or on the
  item's own page.
- **The page has nothing else:** when the destructive action is the page's only action (Telegram once
  connected), it needs no separate section.
- **The confirmation view itself:** step 2's `btn--danger` submit is that view's main action, next to the way
  back.
- **Not an object's page:** wizards, forms and public pages have no danger zone; leaving one is *Retour* or
  *Annuler*, never `btn--danger`.

### Status badges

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
  | `error`   | a failure                               | outcome flashes only — never a status badge                                                  |

  So the same word can take two tones: an expired match is `warning` (re-sendable), an expired visit `neutral`.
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

### Alerts and outcome flashes

Each status (success, info, warning, error) pairs its background and text tokens; add the matching border token
(e.g. `border-success` with `alert-success`) when a bordered treatment is needed.

An action is post-redirect-get: it redirects back to the page with an outcome (a flash attribute, ex: `OUTCOME`), which
the controller turns into a French sentence and a style:

- `error` — the action failed (`FAILED`); `role="alert"`.
- `warning` — nothing was done because the page was out of date (`CHANGED`, a 409) or the action was refused for now
  (rate limited, too early); the sentence says what to do (reload, wait).
- `success` — everything else; `role="status"`.

The flash sits at the top of the section it concerns, is focusable (`tabindex="-1"`, no visible outline on focus) and
says what happened in one sentence ("Annonce n° 3012 envoyée au client."), never a bare "Succès".

#### Message length (mobile first)

Alerts, flashes, banners and field errors are read on a 390px phone, at a glance. Keep them compact:

- **Title:** body size (`--step-body`), weight 600, line-height 1.3, whatever its heading level — the `h1`/`h2` is
  for the document outline only. It fits one line at 390 px: about 28 characters at most. The 6-word cap below does
  not guarantee that on its own.
- **Shape:** an optional title (a noun phrase or past participle, 6 words at most, no final period: "Lien envoyé",
  "Code bloqué"), then one sentence, about 20 words at most (two lines at 390px). A second sentence only when it is
  the action.
- **Order:** what happened, then what to do. Leave out the why unless it changes what the user does, and any detail
  they don't need to act (it goes on the item's page, or nowhere — not in a field hint, see *Field hints*).
- **The action** is an imperative or a link with the verb ("Contactez le support", "Voir les documents du mandat"), not
  a description of what the user could do.
- **No padding:** no apology, no "Veuillez", no "Nous vous informons que", and the body never repeats the title.
- **Field errors** are one clause that says what to fix ("Saisissez un numéro mobile."), never why the field exists.

| Before                                                                                                                                                                                                 | After                                                                                                         |
|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------|
| **Publication en cours** — L'annonce est vérifiée. Sa publication est en cours et peut prendre quelques minutes. Si elle n'apparaît pas, vérifiez les documents du mandat, qui sont la cause probable. | **Publication en cours** — Quelques minutes. Si l'annonce n'apparaît pas, vérifiez les documents du mandat.   |
| **Lien envoyé** — Consultez l'adresse e-mail de votre compte et ouvrez le lien depuis l'appareil où Telegram est installé. Il expire dans 15 minutes et ne peut servir qu'une fois.                    | **Lien envoyé** — Ouvrez-le depuis votre e-mail, sur l'appareil où Telegram est installé. Valable 15 minutes. |

`borderColor` isn't one of the DESIGN.md spec's recognized component sub-tokens (only `backgroundColor`, `textColor`,
`typography`, `rounded`,
`padding`, `size`, `height`, `width` are) — the linter will warn on it, but it's kept here anyway since it's the
most direct way to express a real, source-doc-defined border color per component; don't drop it just to silence
the warning.

#### State actions

A state section is a `.mandate-panel` or an `.alert` that reports where an item stands. The alert's content fills the
alert, so the sentence never sizes its action. Below 640px, every CTA of a state section is full width, one per row,
whatever the length of the sentence above it; from 640px it keeps its natural or compact width. A long label wraps
inside the button, never widening the page.

### Tables

- **Header (`table-header`):** `surface-high` (`#1d7edf`) background, white text.
- **Content rows:** alternate between `surface-lowest` (`table-row-default`, `#ffffff`) and `surface-low`
  (`table-row-alt`, `#f8f8f8`) for readability on long rows; both use `text-default` for text. Use the `surface-*`
  tokens here, not `primary`/`background-default`/`background-secondary` — the source doc ties Tables
  specifically to the Surface palette, even though some values coincide numerically. The source doc specifies
  the alternation itself but not a starting row (first row default vs. alt) — pick either, consistently, per
  table.

### Info lists (review)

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

### Signature block

A signed answer's proof: the offer page's *Signature* section (established pattern, in `offers.css`). One block per
signer, repeated from the list the view builds.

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

### Cards

- **Title (`card-title`):** center-aligned. This is the only card styling the source doc defines. `textAlign` isn't
  one of the spec's recognized component sub-tokens, same caveat as `borderColor` above: kept anyway since it's the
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
  bold and short, see *Displaying values*); then the badges; then at most one line of status text ("Envoyé le …"),
  which may carry an inline link button. A card is for phones first: what doesn't fit those lines (description,
  remarks, the full address) is on the item's page, not wrapped onto the card.

### Displaying values

Every value shown to a user goes through the module's `TenantFormatter` (tenant's locale, time zone, formats and
currency) — never a hard-coded pattern, separator or "FCFA". Which method depends on what the value is:

- **Amounts, displayed: short.** `compactMoney` — "80K FCFA", "152,5K FCFA", "1,25M FCFA", "1,5G FCFA": K with one
  decimal at most, M and G with two, rounded half-up, trailing zeros dropped, the tenant's decimal separator; the unit
  is the smallest that reads under 1000 (999 950 → "1M", never "1000K"); under 1 000 the amount is exact ("750 FCFA").
  A page script that shows an amount (ex: a live price preview) formats it the same way, reading the separator from
  `data-decimal-separator`, never re-deriving it. A period follows with " / mois".
- **Amounts, edited: in full.** An amount input shows and accepts the whole number ("10 000 FCFA", see *Form fields ›
  Amount*), pre-filled with `#numbers.formatInteger(value, 1, 'WHITESPACE')` — never the short form.
- **Amounts in a contract, an offer to sign or any legal text: in full**, never short.
- **Counts and areas:** `count` — the tenant's `numberFormat`, no decimals, a non-breaking thousands space ("1 200
  m²"). Never the K/M/G form, which is for money only.
- **Dates:** the tenant's `dateFormat`, always with the year, never shortened to fit a phone. Within a few days of the
  tenant's today (`formatter.today(clock)`, its time zone, never the server's), a relative label may replace the date:
  "Aujourd'hui", "Demain", "Aujourd'hui · 10:30". A date with its weekday uses `date(date, pattern)` in the tenant's
  locale ("sam. 7 novembre 2026 à 10:30").
- **Phone numbers:** shown in the international format (see *Form fields › Phone number › Display*) as a `tel:` link,
  with a WhatsApp button beside it (`btn--compact`, `https://wa.me/<digits>`, the E.164 digits without the `+`). The
  customer replies to the agent on WhatsApp, so a contact block leads with it; no `mailto:` reply path.

### Live regions

A change a script makes without a page load (a status that updates, a list reloaded, "Envoi en cours…", a link copied)
is announced through one `<p class="visually-hidden" role="status">` per region, present in the server-rendered page
(empty) and named by a `data-*-status` attribute (ex: `data-share-status`). An error the script reports uses
`role="alert"` instead. Never announce through a `title`, a toast that disappears, or colour alone.

### Empty states

A list that can be empty says, in one or two sentences, why it is empty and what happens or what to do next —
"Aucune visite prévue. Quand un client demande à visiter un bien que vous lui avez envoyé, …"; "Aucun de vos biens ne
correspond à cette recherche pour le moment. Dès qu'une de vos annonces …". Never "Aucun résultat" alone. When the
section couldn't be read (the server failed), it says so instead ("indisponible pour le moment") — an error is not an
empty list.

### Form fields

- **Field identifiers are always English, regardless of page language:** every `name`, `id`, `for`, and
  `aria-labelledby` on a form control (and the matching group-label `id`, e.g. `*-label`) must be an English
  token — `city`, `rent`, `firstname`, `property_type`, `category`, etc. — even on fully French-language pages.
  Only the visible label text, placeholder, hint, and option text stay in the page's language; the DOM-facing
  identifier never does. When the same concept appears on more than one form under a different French name (e.g.
  the "property type" concept was `type_propriete` on one wizard and `type_bien` on another), standardize on one
  English name across all forms rather than translating each literally — this is what makes the field names
  reusable/greppable across pages. This isn't a source-doc rule (the source doc only specifies visible copy) but
  is now the established implementation pattern — don't reintroduce a French `name`/`id`/`value` when adding or
  regenerating a field.
- **Radio/checkbox `value`s are English tokens too** (e.g. `value="yes"`/`"no"`/`"morning"`, not
  `"oui"`/`"non"`/`"matin"`), for the same reason — they're data, not copy.
- **Phone number:** use the `intl-tel-input` library (https://github.com/jackocnr/intl-tel-input), version
  `25.11.2`, **together with its `utils.js`** (libphonenumber) — don't hand-roll phone input masking/validation.
  Without `utils.js` the library only draws the country picker: no formatting, no validation, no E.164.
    - **Data format — E.164, always.** Phone numbers are stored, sent to the API and posted by forms in E.164:
      `+` country code + national number, no spaces or punctuation (e.g. `+237677123456`). Never store the
      formatted display string, a national number without its country code, or a `00`-prefixed number. Read the
      value with `iti.getNumber(intlTelInput.utils.numberFormat.E164)`, and only once `isValidNumberPrecise()` is
      true — an invalid number has no E.164 value (send nothing rather than a partial number).
    - **Form submission:** the visible `type="tel"` input has **no `name`**; a hidden input carries the field's
      English name (e.g. `name="whatsappNumber"`) and the E.164 value, via the library's `hiddenInput` option. Keep
      it in sync on every `input`/`countrychange`, not only on native submit, so script-driven wizards read the
      same value a plain form post sends.
    - **Formatting as you type:** `formatAsYouType` (on by default with `utils.js`) groups digits in the selected
      country's national format (Cameroon: `6 77 12 34 56`); `strictMode: true` rejects letters and digits beyond
      the country's maximum length. Use `separateDialCode: true` so the dial code (`+237`) shows next to the flag,
      outside the editable text. Let the library's example-number placeholder stand (`autoPlaceholder`), rather
      than a hand-written one.
    - **Display:** show a stored number with `intlTelInput.utils.formatNumber(e164, null, numberFormat.INTERNATIONAL)`
      (e.g. `+237 6 77 12 34 56`) — e.g. on review pages. Fall back to the raw E.164 string if `utils.js` hasn't
      loaded.
    - **Countries:** default to Cameroon (`initialCountry: "cm"`), with Cameroon and its CEMAC neighbours first
      (`countryOrder: ["cm", "ga", "cg", "td", "cf", "gq"]`). Lock the country (`onlyCountries: ["cm"]`,
      `allowDropdown: false`) when only a Cameroonian number makes sense, e.g. a Mobile Money number. Validate as
      mobile numbers (`validationNumberTypes: ["MOBILE"]`).
    - **Language:** load the French translation (`build/js/i18n/fr/index.js`) and pass it as `i18n`, so country
      names and the search box are in French on French pages.
    - **Errors:** map `getValidationError()` codes (`TOO_SHORT`, `TOO_LONG`, `INVALID_COUNTRY_CODE`, …) to a French
      message that says what to fix, with a generic fallback ("Ce numéro n'est pas un numéro mobile valide…").
    - **Loading:** `utils.js` and the translations are ES modules — load them with `import()` (`attachUtils` for
      `utils.js`), not a `<script>` tag. If `utils.js` can't load, numbers can't be checked: show a warning and keep
      the step's submit/next button inactive rather than accepting unvalidated input.
    - **Partner Central:** this is wrapped by `NdUtil` in `assets/js/util.js` (`phoneReady()`, `bindPhone()`,
      `toE164()`, `formatPhone()`) — use it instead of calling `intlTelInput` directly from page scripts.
- **Country:** use a dropdown populated with the full list of countries, not a free-text field.
- **Amount / currency (FCFA):** use the `AutoNumeric.js` library (https://github.com/autoNumeric/autoNumeric) —
  don't hand-roll currency masking/validation. Per the source doc's exact spec:
    - Element: `<input type="text" inputmode="decimal">`.
    - Suffix: `FCFA`, placed after the amount with a space (e.g. `10 000 FCFA`).
    - Thousands separator: a space (e.g. `1 000 000`).
    - Decimal precision: `0` (`decimalPlaces: 0`) — XAF/FCFA has no subunit in practice.
    - Minimum value: `0` (`minimumValue: '0'`).
- **Duration-in-months fields (e.g. `advance`/`deposit` on `louer.html`):** when a field expresses a number of
  months rather than a sum, use a plain `<select>` with options `0` (visible text "pas d'avance"/"pas de caution")
  through `24` ("24 mois") — not an AutoNumeric/FCFA-masked text input. Don't conflate "duration" fields with
  "amount" fields just because both relate to rent terms.
- **Checkbox / radio option groups:** stack options in a single column, one option per row — not a horizontal/wrapping
  grid. Each option is its own row: `1px solid` `border-default`, `md` radius, `lg` padding, 44px minimum height
  (touch-target size), `md` gap between rows, the input itself fixed at 20×20px. This isn't a source-doc rule (the
  source doc doesn't specify option-group layout) but is now the established implementation pattern — follow it for
  any new checkbox/radio group rather than reintroducing a horizontal/auto-fit layout.

#### Field hints

Users don't read helper text; they are trained and know the app. A hint (`field__hint`), or a helper line under a
heading or a section, is the exception, not the default:

- **Only when the user would otherwise get it wrong:** a format, a unit, a limit or a constraint they can't guess
  ("En m²", "5 Mo max", "Recto et verso"). Never to explain how the feature works, where a value comes from, what
  happens next or why the field exists.
- **Length:** one clause, about 10 words, no final period; never two sentences, never chained with ";" or ":".
- **Show, don't tell:** a value the user can't change is a read-only field, not a hint saying so; a group of fields
  with a shared trait gets at most one line above the group, never the same hint repeated on each field.
- **The public wizards and the e-signature portal** serve occasional users: the same test applies, so they may need
  a few more format hints — still one clause each.
- **Exempt:** legal, consent and privacy notices (PRIV) and the contract text, which keep their full wording.

| Before                                                                                       | After                         |
|----------------------------------------------------------------------------------------------|-------------------------------|
| Le prix est celui de l'offre acceptée ; il n'est pas modifiable.                             | *(read-only field, no hint)*  |
| Le bien est celui que votre client a accepté : il ne peut pas être changé ici.               | *(read-only field, no hint)*  |
| Données lues sur les documents du mandat. Le document n'est pas joint ; … (on every field)   | *(no hint)*                   |
| Indiquez la surface habitable du bien en mètres carrés, hors balcons et terrasses.           | Hors balcons et terrasses, m² |

### Multi-step forms (wizards)

Not a source-doc rule either, but the established implementation pattern for `rechercher.html` / `louer.html` /
`joindre.html` — follow it for any new multi-step form:

- **Progress indicator:** one `role="progressbar"` element per form, with real `aria-valuemin`/`aria-valuemax`/
  `aria-valuenow`/`aria-valuetext` (e.g. `"Étape 2 sur 6""`), paired with a visible text label — not a bar-only
  indicator.
- **One `<fieldset class="step">` per step**, toggled via the `hidden` attribute so only one step is in the layout
  at a time.
- **Step titles:** each step's `<legend>` is kept (it's the fieldset's accessible name) but visually hidden via the
  `.visually-hidden` utility class, paired with a visible `<h3 aria-hidden="true">` carrying the same text — this
  avoids double-announcing the title to screen readers while still showing it to sighted users. Precede the `<form>`
  with one `<h2 class="visually-hidden">Étapes du formulaire</h2>` so the heading order (`h1` → `h2` → `h3`×N) never
  skips a level. The confirmation step is the exception: it uses a plain visible `<h2>` inside `.confirmation`, not
  the legend/h3 pattern, since it's the form's terminal state rather than a step.
- **Navigation:** `btn-outline` "Précédent" / `btn-primary` "Suivant" per step; the real submit button
  (`btn-primary`, type `submit`) appears only on the final data step, never earlier. In Partner Central's
  server-driven wizards (Join, KYC) every step is its own `<form>`, so "Suivant" is that step's `type="submit"`
  posting to `/{wizard}/{step}`; the final "send" button is still only on the review step.
- **Button order and placement:** inside `.form__actions`, "Précédent" comes first and the forward button
  ("Suivant", "Revenir à la revue", or the final submit) is always the **last** child. From 640px up the row is
  horizontal and the forward button is pinned right (`margin-inline-start: auto` on the last child), including
  when there is no "Précédent" (first step, or not rendered/hidden) — never let a lone "Suivant" fall to the left.
  Below 640px the buttons are full-width and stacked, forward button on top (`flex-direction: column-reverse`).
- **When "Suivant" is active:** it stays inactive (`button-disabled`) until every required field of the current
  step is filled, then turns active; emptying a field turns it inactive again.
    - "Required" is declarative: mark each required control with `required` (text inputs, `<select>`, a
      `<select multiple>`, each radio of a group) — the script reads `[required]`, not a hand-kept list. Keep
      `novalidate` on the form so the browser doesn't show its own bubbles.
    - "Filled" means: a non-blank value (spaces alone don't count), at least one checked radio/checkbox in the
      group, at least one selected option in a `<select multiple>`. For a photo step: a photo chosen on the page,
      or one the case already has (the server rendered its preview); a file rejected in the browser (type, size)
      doesn't count.
    - It gates on *presence*, not format: a filled but malformed value (e-mail, phone) still enables "Suivant"; the
      server validates and answers with the field's French message.
    - Use `aria-disabled="true"`, never the `disabled` attribute, so the button stays focusable and its
      `aria-describedby` hint is still read. While it's inactive, also cancel the form's `submit` (Enter in a text
      field submits too).
    - Re-check after changes no `input`/`change` event reports: a value set by script (e.g. "Utiliser mon numéro
      WhatsApp"), options reloaded by slim-select, a photo taken with the in-page camera.
    - A step re-opened with its answers already there (e.g. from the review) shows "Suivant" active at once.
    - Progressive enhancement: the server renders "Suivant" active and only the script makes it inactive, so every
      step still posts without JavaScript.
    - A button with nothing to fill (the review's final submit) isn't gated; it only guards against a double
      submit.
- **Validation:** required fields validate inline on `next`, blocking advance until valid; focus moves to the first
  invalid field.

### Navigation

Established implementation pattern (not specified in the source doc):

- **Header links (desktop, from `768px`):** Locataires / Propriétaires / Agents are pill-shaped links. The current
  section (`aria-current="page"`) is the only one filled: `background-secondary` (`#e4edf7`) with `text-info`
  (`#1e3a8a`); hovering another link uses `surface-low` (`#f8f8f8`) with `text-info`. Links use `rounded/full` and
  `md`/`lg` padding; the current state never relies on an underline.
- **Don't fill the current item with `primary`:** the header stays quiet so the page's primary call to action remains
  the only strong blue.
- **Below `768px`:** the list moves into the drawer opened by the `.nav-toggle` button; the desktop pill styling does
  not apply there.

### Not yet specified

The source doc does not define Tabs — don't invent styling for them; flag them as missing if needed before the
source doc is updated.

## Do's and Don'ts

- Do use `primary` for exactly one call to action per screen — it's the only accent color in the system.
- Do keep every button pill-shaped; don't introduce sharp-cornered or differently-rounded buttons.
- Do alternate table row backgrounds between `surface-lowest` (`#ffffff`) and `surface-low` (`#f8f8f8`) for
  readability; don't skip the alternation, don't substitute `background-default`/`background-secondary`, and
  don't invent a third row color.
- Don't give secondary or outline buttons a shadow — only the primary button has elevation.
- Do give every info list one variant and keep its layout in `partner-central.css`; don't restyle `.review__item`
  from a page stylesheet.
- Do put the hairline between rows; don't draw a rule after the last row.
- Do give a card the `surface-lowest` fill, a `1px solid` `border-default` keyline, `xl` padding and square corners
  (see *Cards*); don't add a radius or a shadow to it.
- Do repeat the signature block once per signer and give its QR link an accessible name that names the signer; don't
  copy a per-signer block, and don't rely on the image alone.
- Do keep a wizard's forward button last in `.form__actions` and on the right; don't reorder the markup to move it.
- Don't let "Suivant" submit an incomplete step: keep it `aria-disabled` until the step's `[required]` fields are
  filled — and don't render it inactive from the server, or the step can't be posted without JavaScript.
- Don't mix a status's background with a different status's text or border color.
- Do show an amount short (`compactMoney`, "245K FCFA") on a page or a card, and in full in an input or a contract;
  don't use the K/M/G form for anything but money.
- Do pick a badge's tone by what the reader must do (*Status badges*); don't give a status badge the `error` tone, and
  don't put two status badges on one item.
- Don't confirm a destructive action with JavaScript `confirm()`; render the confirmation server-side, with a
  `btn--danger` button that names the action.
- Do put the actions that delete, cancel or end the page's own object together in a last section (*Danger zone*);
  don't place them beside the page's other actions, unless one is the decision the page exists for.
- Do answer every action with an outcome flash (`error` / `warning` / `success`); don't redirect silently.
- Do keep a message to a short title and one sentence (what happened, then what to do); don't explain the cause or
  add details the user doesn't need to act — see *Message length*.
- Do keep an alert title at body size and one line at 390 px, whatever its heading level; don't let the heading tag
  set its size — see *Alerts and outcome flashes › Message length*.
- Do give a state section's CTA the panel's full width below 640px; don't size it by the sentence above it, and don't
  add a page-level width or flex rule — see *Alerts and outcome flashes › State actions*.
- Do give a field a hint only for a format, unit or limit the user would otherwise get wrong, in one clause; don't
  explain how the feature works — see *Field hints*.
- Don't show a date without its year, except as "Aujourd'hui" / "Demain".
- Don't re-declare a token's hex in a module stylesheet; alias the token instead.
- Don't invent new hex values, font sizes, or spacing values — extend the token tables above instead.
- Do stack checkbox/radio option groups vertically (one option per row); don't reintroduce a horizontal/auto-fit
  grid for them.
- Do pair a visually-hidden `<legend>` with a visible `<h3 aria-hidden="true">` for wizard step titles, preceded by
  one visually-hidden `<h2>` per form — don't use a bare `<h3>`/`<legend>` alone (loses either the accessible name
  or the heading hierarchy).
- When wiring a CDN asset (e.g. intl-tel-input), verify the exact file path actually exists for the pinned
  version — some versions only publish an unminified CSS build (no `.min.css`); a guessed filename 404s silently
  and the component renders unstyled. For intl-tel-input `25.11.2` specifically, cdnjs lists the version but
  serves none of its files (every path 404s); load it from jsDelivr instead:
  `https://cdn.jsdelivr.net/npm/intl-tel-input@25.11.2/build/` (`css/intlTelInput.min.css`,
  `js/intlTelInput.min.js`, `js/utils.js`, `js/i18n/fr/index.js`).
- Do store and send phone numbers in E.164 (`+237677123456`) only; don't persist the formatted display value or a
  number without its country code — see "Form fields › Phone number" above.
- Do keep every form field's `name`/`id`/`for`/`aria-labelledby`/`value` in English even on French-language pages
  (e.g. `name="city"` with label text "Ville"); don't translate the visible label and then mirror that French
  word into the identifier too — see "Form fields" above.
- Note: white text on `background-disabled` (`#808080`) measures 3.95:1, also below AA's 4.5:1. WCAG exempts
  disabled controls from the contrast requirement, so this is acceptable for `button-disabled` only — don't reuse
  the pair for anything users must read.
- Note: white text on `primary` (`#1d7edf`) measures 4.12:1 contrast, below WCAG AA's 4.5:1 minimum for normal
  text. This comes directly from the source doc's brand color and hover state — don't silently "fix" it by
  darkening `primary` or lightening the button text; flag it to design instead if AA compliance is required.
