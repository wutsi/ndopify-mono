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
    logo-light: docs/prototype/partner-central/assets/images/logo.png
    logo-dark: docs/prototype/partner-central/assets/images/logo-dark.png
    icon-light: docs/prototype/partner-central/assets/images/icon.png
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

Logo and icon assets checked into this repo, under `docs/prototype/partner-central/assets/images/`:

- `logo.png` — full wordmark, dark/black-on-transparent, for use on light surfaces (Background/Default,
  Background/Secondary). Matches the source doc's "Logo (Light variant)" Canva design.
- `logo-dark.png` — full wordmark, light/white-on-transparent, for use on dark surfaces (the primary blue or other
  dark backgrounds). Renders as just the blue-and-black mark with no visible text when previewed on a white
  background — that's expected, the wordmark is white. Matches the source doc's "Logo (Dark variant)" Canva design.
- `icon.png` — mark only (no wordmark), dark/black-on-transparent, for use on light surfaces. Matches the source
  doc's "Icon (Light variant)".

## Index

A rule's prose lives in exactly one fragment. A citation of the form `DESIGN.md › <heading>` — in a PRD, a
prototype or a stylesheet — resolves to that heading's row below.

| Rule | Home |
| --- | --- |
| [Colors](docs/references/design/foundations.md#colors) | `foundations.md` |
| [Tokens in CSS](docs/references/design/foundations.md#tokens-in-css) | `foundations.md` |
| [Typography](docs/references/design/foundations.md#typography) | `foundations.md` |
| [Layout](docs/references/design/foundations.md#layout) | `foundations.md` |
| [Elevation & Depth](docs/references/design/foundations.md#elevation--depth) | `foundations.md` |
| [Shapes](docs/references/design/foundations.md#shapes) | `foundations.md` |
| [Buttons](docs/references/design/components.md#buttons) | `components.md` |
| [Status badges](docs/references/design/components.md#status-badges) | `components.md` |
| [Tables](docs/references/design/components.md#tables) | `components.md` |
| [Info lists (review)](docs/references/design/components.md#info-lists-review) | `components.md` |
| [Signature block](docs/references/design/components.md#signature-block) | `components.md` |
| [Cards](docs/references/design/components.md#cards) | `components.md` |
| [Listing card](docs/references/design/components.md#listing-card) | `components.md` |
| [Activity line](docs/references/design/components.md#activity-line) | `components.md` |
| [Navigation](docs/references/design/components.md#navigation) | `components.md` |
| [Sections](docs/references/design/components.md#sections) | `components.md` |
| [Band](docs/references/design/components.md#band) | `components.md` |
| [Not yet specified](docs/references/design/components.md#not-yet-specified) | `components.md` |
| [Destructive actions](docs/references/design/patterns.md#destructive-actions) | `patterns.md` |
| [Danger zone (placement)](docs/references/design/patterns.md#danger-zone-placement) | `patterns.md` |
| [Confirmations](docs/references/design/patterns.md#confirmations) | `patterns.md` |
| [Alerts and outcome flashes](docs/references/design/patterns.md#alerts-and-outcome-flashes) | `patterns.md` |
| [Message length (mobile first)](docs/references/design/patterns.md#message-length-mobile-first) | `patterns.md` |
| [State actions](docs/references/design/patterns.md#state-actions) | `patterns.md` |
| [Match fragments (visit and offer)](docs/references/design/patterns.md#match-fragments-visit-and-offer) | `patterns.md` |
| [Live regions](docs/references/design/patterns.md#live-regions) | `patterns.md` |
| [Empty states](docs/references/design/patterns.md#empty-states) | `patterns.md` |
| [Form fields](docs/references/design/forms.md#form-fields) | `forms.md` |
| [Field hints](docs/references/design/forms.md#field-hints) | `forms.md` |
| [Multi-step forms (wizards)](docs/references/design/forms.md#multi-step-forms-wizards) | `forms.md` |
| [Displaying values](docs/references/design/values.md#displaying-values) | `values.md` |
| [Do's and Don'ts](docs/references/design/do-and-donts.md#dos-and-donts) | `do-and-donts.md` |
