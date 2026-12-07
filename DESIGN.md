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
- Do store and send phone numbers in E.164 (`+237677123456`) only; don't persist the formatted display value or a
  number without its country code — see "Form fields › Phone number" above.
- Do keep every form field's `name`/`id`/`for`/`aria-labelledby`/`value` in English even on French-language pages
  (e.g. `name="city"` with label text "Ville"); don't translate the visible label and then mirror that French
  word into the identifier too — see "Form fields" above.
