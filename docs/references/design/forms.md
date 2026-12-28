# Forms

Part of the [Ndopify design system](../../../DESIGN.md).

## Form fields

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
    - **CDN:** when wiring the library from a CDN, verify the exact file path exists for the pinned version — some
      versions only publish an unminified CSS build (no `.min.css`); a guessed filename 404s silently and the
      component renders unstyled. For intl-tel-input `25.11.2` specifically, cdnjs lists the version but serves none
      of its files (every path 404s); load it from jsDelivr instead:
      `https://cdn.jsdelivr.net/npm/intl-tel-input@25.11.2/build/` (`css/intlTelInput.min.css`,
      `js/intlTelInput.min.js`, `js/utils.js`, `js/i18n/fr/index.js`).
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
- **Duration-in-months fields (e.g. `advanceRent` on `offer-property.html`):** when a field expresses a number of
  months rather than a sum, use a plain `<select>` with options `0` (visible text "pas d'avance"/"pas de caution")
  through `24` ("24 mois") — not an AutoNumeric/FCFA-masked text input. Don't conflate "duration" fields with
  "amount" fields just because both relate to rent terms.
- **Checkbox / radio option groups:** stack options in a single column, one option per row — not a horizontal/wrapping
  grid. Each option is its own row: `1px solid` `border-default`, `md` radius, `lg` padding, 44px minimum height
  (touch-target size), `md` gap between rows, the input itself fixed at 20×20px. This isn't a source-doc rule (the
  source doc doesn't specify option-group layout) but is now the established implementation pattern — follow it for
  any new checkbox/radio group rather than reintroducing a horizontal/auto-fit layout.

### Field hints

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

## Multi-step forms (wizards)

Not a source-doc rule either, but the established implementation pattern for Partner Central's `find-property.html` /
`offer-property.html` / `join.html` — follow it for any new multi-step form:

- **Progress indicator:** one `role="progressbar"` element per form, with real `aria-valuemin`/`aria-valuemax`/
  `aria-valuenow`/`aria-valuetext` (e.g. `"Étape 2 sur 6"`), paired with a visible text label — not a bar-only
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
  server-driven wizards (Join, KYC, find-property, offer-property) every step is its own `<form>`, so "Suivant" is that step's `type="submit"`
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
