# Foundations

Part of the [Ndopify design system](../../../DESIGN.md).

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
- **Note:** white text on `background-disabled` (`#808080`) measures 3.95:1, also below AA's 4.5:1. WCAG exempts
  disabled controls from the contrast requirement, so this is acceptable for `button-disabled` only — don't reuse
  the pair for anything users must read.
- **Note:** white text on `primary` (`#1d7edf`) measures 4.12:1 contrast, below WCAG AA's 4.5:1 minimum for normal
  text. This comes directly from the source doc's brand color and hover state — don't silently "fix" it by darkening
  `primary` or lightening the button text; flag it to design instead if AA compliance is required.

### Tokens in CSS

The token names above are canonical: a stylesheet declares each value once, as `--<token>` (`--background-info:
#dbeafe`, `--spacing-lg`, `--rounded-full`). A module may give a token a semantic alias that points at it
(Partner Central's `--color-info-bg: var(--background-info)`), and its rules may use either name — but an alias never
re-declares a hex, and no module adds a new set of names. A value missing from the table is added to the table first
(see [*Do's and Don'ts*](do-and-donts.md)), never to one stylesheet.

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
fill to define its edge. Cards are square (`rounded/none`, see [*Cards*](components.md#cards)). The source doc defines no radius for
tables — leave their corners unstyled (square) until specified.
