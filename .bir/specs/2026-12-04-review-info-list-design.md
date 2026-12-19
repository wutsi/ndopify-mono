# Review / info list — design

## Intent

Partner Central's `.review` list does two jobs: the wizard's recap (a value with a *Modifier* link) and a read-only
sheet of an entity (a mandate's terms and criteria, a completed visit, a document's fields, a listing's specs). It is
used in 10 templates (48 rows) and copied in the e-signature portal (`esignature.css:592`), where `--compact` was
invented separately.

The look drifts because the layout is redefined per page: `join.css:311` reshapes every non-media `.review` in the
bundle, `[data-mandate]` (`home.css:785`) undoes it, and `.doc-data`, `.contract-preview` / `.assignment__details`,
`.visit-summary`, `.close-recap` and the e-signature `--compact` each rebuild the same two-column row with different
widths and padding. The listing page uses a second component, `.listing-specs` (`listing.css:775`), with the same
anatomy and another look. New entity pages would add a seventh variant.

The goal is one documented component with named variants, no page-level overrides, and one way to render a list the
view already builds.

## Goals

- One anatomy for every label/value list, with three declared variants plus the media list.
- Delete the page-scoped layout overrides, including the `[data-mandate]` undo of `join.css`.
- A Thymeleaf fragment and row view for lists built in the view model, so a new page writes a list of rows, not a
  `<dl>`.
- Record the component in `DESIGN.md`, where it is currently missing.

## Non-goals

- No entity-sheet view model (sections, actions, empty states). Each entity's sheet has bespoke sections, so this
  would become a template mini-language with little reuse.
- Rich-value rows keep their inline markup: photos, hint blocks, badges, `tel:`/WhatsApp links, a share-and-amount
  (`co-brokerage`), or the contract preview's term-with-hint.
- No JavaScript, server or DTO change. The prototype keeps its own JS-built review.
- The public web app has no `.review`; it is untouched.

## Anti-goals

- A page stylesheet restyling `.review__item` again.
- The fragment growing per-row slots or options until every rich row fits it.
- A trailing hairline after the last row (the reason `.signature` and `.co-brokerage` carry one-off rules today).

## Constraints

- Pages work without JavaScript; the fragment is server-rendered.
- One concatenated `app.min.css` in `build-assets.mjs` order (`partner-central`, `join`, `find-property`,
  `offer-property`, `home`, `listing`, `visit`, …), so a later page sheet can still win. The variants therefore live in
  `partner-central.css` (first), and the page sheets lose their review rules.
- UI text French; code and docs English. Values go through `TenantFormatter`.
- The prototypes under `src/main/html/` mirror the served markup and CSS; they are updated, never deleted.
- e-signature ships separately but carries the same component; it is aligned in this pass or the spec forks.

## Approaches

- **A. CSS variants only** — fix the cascade and document the component; markup stays hand-written. Rejected as the
  end state: a new page can still drift, and the view-built lists keep duplicating rows.
- **B. Variants + fragment for plain rows (chosen)** — A, plus `ReviewRowView` and `fragments/review.html`. Covers the
  lists the view builds; rich rows stay inline under the same classes.
- **C. Entity-sheet view model** — sections of rows, actions, missing state. Rejected: a Thymeleaf mini-DSL whose
  configuration grows with every entity.

## Design

### Anatomy

`<dl class="review review--{variant}">`, one `.review__item` per fact: `.review__term` (600), then one or two
`.review__value` (the second holds `.review__edit`). The hairline is a `border-top` on `.review__item + .review__item`,
never after the last row; the first item loses its top padding. `.review__multiline` keeps the line breaks the user
typed.

### Variants

| Variant | Where | Layout |
|---|---|---|
| `--edit` | Wizard recaps: join, offer-property, find-property | Term full width; value and *Modifier* on one line (value left, edit right); `xl` block padding. Replaces the unscoped `join.css` rules. |
| `--reference` | Mandate terms, co-brokerage, criteria; assignment details; completed visit; close recap; contract preview; document fields; e-signature summary | Label above its value below 640px; two columns `minmax(6.5rem, 12rem) minmax(0, 1fr)` from 640px, `lg` gutter, `md` block padding, term at hint size. Replaces `[data-mandate]`, `.contract-preview`, `.assignment__details`, `.doc-data`, `.visit-summary`, `.close-recap`, `.co-brokerage` and the e-signature `--compact`. |
| `--specs` | Listing sheet (*Le bien*, *Loyer et conditions*) | Label above its value below 640px; from 640px, label left at hint size and value right (`text-align: end`, 600), `md` block padding. Replaces `.listing-specs`. |
| `--media` | KYC photos | Unchanged: term left, edit right from 640px, thumbnails full width under it. |

`--reference` replaces the two-column layouts that stack below 640px today (contract terms, assignment details) and
the bold values of `.visit-summary` / `.close-recap`; below 640px the label sits above its value, and the pair from
640px is the distinction, not weight. Every list carries one variant; the bare `.review` is the anatomy, not a look.

### Fragment and row view

- `ui/common/ReviewRowView.kt` — `ReviewRowView(label, value, multiline = false)`.
- `fragments/review.html :: items(rows)` — renders one `.review__item` per row, nothing else. The page owns the
  `<dl class="review review--{variant}">` so its `data-*` hooks and any rich row stay in the page; the fragment renders
  only the plain rows.
- The fragment renders **text values only**. A row with markup (photo, hint, badge, link, two values) is written
  inline with the same classes and still carries the variant.
- `[data-review-value]` (the prototype JS and the template tests read it) and `.review__edit` keep their names.
- Used first for the lists the view already builds: document fields, mandate key/more criteria, assignment details,
  close recap, completed visit. The wizard recaps keep their static rows (fixed wording stays in the template) and
  only gain `--edit`.

### Files

- `src/main/assets/css/partner-central.css`: anatomy + `--edit` + `--reference` + `--specs` + `--media`; own
  `.review__multiline` (today in `find-property.css` / `home.css` / `visit.css`).
- Remove the review rules from `join.css`, `home.css` (`[data-mandate]`, `.contract-preview`, `.assignment__details`,
  `.close-recap`, `.co-brokerage`, `.mandate-more`), `document.css`, `listing.css` (`.listing-specs`), `visit.css`.
- Templates: add the variant (`--edit` on the three recaps; `--reference` on the sheets; `--specs` on the listing),
  replace the view-built lists with the fragment, delete `listing-specs`.
- Prototypes: same CSS edits in `src/main/html/assets/css/` (`partner-central`, `rejoindre`, `home`, `listing`), the
  class added in the prototype pages and their JS-rendered lists; never deleted.
- `DESIGN.md`: new *Info lists (`.review`)* under Components — anatomy, the variants table, when to keep a rich row
  inline, no page overrides, no trailing rule — plus two lines in *Do's and Don'ts*. Prose only: the component needs no
  new token, like *Navigation* and *Multi-step forms*.
- `modules/ndopify-partner-central/CLAUDE.md`: one line pointing at the fragment and the row view, and at
  `DESIGN.md` for the variants.
- e-signature: rename `--compact` to `--reference` in `sign.html`, delete its local compact rule, align the base
  padding with the spec.

### Tests

- Existing template tests keep passing: `JoinTemplateTest` asserts `[data-review-value]` and `.review__edit`; the
  home, find-property and KYC template tests select `.review__item` / `.review__value` / `.review--media`.
- Extend the template test of a page whose list moves to the fragment (document fields, criteria, assignment details)
  with label/value/edit assertions, so the fragment's output is covered.
- Visual check at 390px and 1024px on the join review, the mandate page, a document, a visit and the listing sheet.
  `mvn verify` (ktlint, tests, JaCoCo) for both modules.

## Calls made by Claude (correct if wrong)

- Keep the class names (`.review`, `__item`, `__term`, `__value`, `__edit`, `__multiline`); add only modifiers.
- Keep `--media` as it ships; it is a photo list, not a fourth density.
- `--reference` stacks to one column below 640px (label above its value) and is two columns from 640px, like the
  layouts it replaces; `--specs` follows the same breakpoint, with the value left-aligned under the label on a phone.
- Drop the bold values of the completed visit and close recap.
- Four variants, not a density × layout matrix.
- The component is documented as *Info list*; "review" stays the class name.
- The wizards' review rows stay in the templates, so the fragment does not pull fixed French labels into Kotlin.
