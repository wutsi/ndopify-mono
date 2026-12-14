# PRD-003 — Performance des agents · prototype

Static prototype for **PRD-003, Agent performance metrics** (`docs/prd/003-agent-metrics/README.md`, §6, §7 and §11)
in **Partner Central** (`ndopify-partner-central`, Thymeleaf, French UI). Two surfaces, one read model:

- **`performance.html`** — *Ma performance* (`GET /performance`), the signed-in agent's own page, reached from the
  account menu item *Ma performance*.
- **`agent.html`** — the existing agent profile (`GET /agent?id=<id>`, template `agent.html`) with its compact
  **Performance** section. Peer profile (Clarisse Mbarga); any signed-in agent of the tenant can read it.
- **`agent-own.html`** — the same profile page opened by the signed-in agent (Serge Ngono): the compact section keeps
  the same rows and reads *Ma performance* for one's own profile.
- **`index.html`** — the hub linking every screen and every state, including the entry points.

Open `index.html` in a browser. Every page is self-contained under this folder (CSS, JS, logo, icon copied from the
standing Partner Central prototype); the only external reference is the Google Fonts stylesheet for Lora and Montserrat
(DESIGN.md's brand faces). No serving, no build step.

**Product-owner feedback applied (2026-12-14).** The trailing 12 months (*12 derniers mois*) is shown first and
selected by default; all time (*Tout le temps*) is the second period link. This applies to *Ma performance*, the peer
*Performance* section and the own-profile section, including the default render, query parameters and sample data.
PRD-003 §5.6, §6 and decision 13 were updated to match.

## State switch and no-JavaScript proof

The **default state of each page is the trailing 12 months** (*12 derniers mois*), rendered server-side and fully
visible without JavaScript. All states are already in the HTML; the other states carry `hidden` until the prototype
switcher reveals one:

- `?period=all` on `performance.html`, `agent.html` and `agent-own.html` selects the all-time sample (*Tout le
  temps*, the second period link). `?period=12m` is kept as an alias for the default 12-month state, and
  `?state=last-12-months` / `?state=all-time` work on both pages.
- `?state=inactive-type` / `?state=zero-closed` / `?state=no-activity` / `?state=unavailable` on `performance.html`;
- `?state=inactive-type` / `?state=no-activity` / `?state=unavailable` on `agent.html` (only the Performance section
  swaps; the hero, listings and À propos stay intact).

`?state=zero-closed` covers an active transaction type with no closed mandate in the selected period: Location is
active through visits only (zero answered offers, zero mandates took on), so its card shows the approved
`Total des locations` row after *Clôturés* with the formatted zero total `0 FCFA`, its zero-denominator rates keep `—`
with `0 sur 0`, and Vente stays *Aucune activité* with no total row.

Period links are ordered *12 derniers mois* first, *Tout le temps* second, on every state and page; the current period
carries `aria-current="page"`. `assets/js/prototype.js` is prototype-only: it reveals the pre-rendered state named by
the query, and toggles the existing account menu (the shipped `fragments/user-menu.html` button + hidden list pattern).
In production the server renders the requested period and state; the period links are ordinary anchors
(`performance.html?period=all`, `agent.html?period=all`; the default 12-month view has no period parameter). With
JavaScript disabled, the default render is complete: the *12 derniers mois* period is selected, both type cards, labels
and counts are plain HTML; no content is fetched or built by script.

## UX-1 — Journey, audience, emotional risk points

The module's journey map (`modules/ndopify-partner-central/ux/journeys/partner-central-journeys.md`) covers the
prospect, sign-in and KYC flows, not the performance flow. As PRD-001 did for offers, the flow is taken from
**PRD-003 §6**; the map does not contradict it and is not edited.

- **Flows.** (1) Signed-in agent opens the account menu → *Ma performance* → sees the trailing 12 months by default,
  with all time as the second period link (`?period=all`, encoded in the URL) → reads Location and Vente side by
  side: each rate with its counts and definition, the three mandate buckets, the total value of closed deals
  (`Total des locations` / `Total des ventes`) and visits completed. (2) Any signed-in agent
  opens a peer's profile from an agent card or listing → reads the compact *Performance* section per type and period,
  trailing 12 months first and default; no rank, no comparison widget.
- **Audience.** Field agents/démarcheurs on a phone, in French, often on mobile data (Serge, active in both types;
  Aïcha, new with no activity yet); and the peer agent choosing whom to work with (Clarisse's profile).
- **Emotional risk points and design answers.**

  | Risk | Where | Design answer |
  |---|---|---|
  | A low rate is read as a judgment, worse on a tiny sample (1 sur 1) | *Ma performance*, profile | Counts next to every rate on the full page; compact profile keeps the raw figures only; no rank, score, target or colour-only signal. |
  | Peer visibility feels like a leaderboard or a surveillance tool | Profile | One compact section inside the existing profile; Location and Vente plain cards; no comparison, ordering or badge of merit; tenant-scoped aggregate only. |
  | An inactive type looks like a zero score or a bug | Both | *Aucune activité* in the card, never `0 %`; the type keeps its place side by side. |
  | An active type with zero closed mandates looks like a missing figure or a loading failure | *Ma performance* | The active card keeps the approved `Total des locations` / `Total des ventes` row after *Clôturés* and shows the formatted zero total `0 FCFA` (the sum of an empty set), never a dash or a missing row; zero-denominator rates keep `—` with `0 sur 0`; the inactive type keeps *Aucune activité* and no total row. |
  | A period with no activity looks broken | Both | *Pas encore d'activité sur cette période*; on *Ma performance* one short line says statistics appear after accepting, closing and visiting. |
  | A failed performance read breaks the profile or hides the way forward | Both | Inline warning in the profile section with the rest of the profile intact; on *Ma performance* the page says it is unavailable and offers `Réessayer`. |
  | A saved or shared link forgets the period | Both | The default is the trailing 12 months; all time is encoded in the link (`?period=all`); the current period is marked `aria-current="page"`. |
  | One-handed phone use between visits | Both | Two cards side by side at every width, one readable column, 44 px period links, no horizontal scrolling at 390 px. |

## UX-2 — States covered

| Screen | Default / success (12 months) | Partial | Empty | Error | Narrow (390) | Other |
|---|---|---|---|---|---|---|
| *Ma performance* | `last-12-months`: trailing 12 months, both types active, total rows shown (no-JS default) | `inactive-type`: Vente *Aucune activité*, Location with the 12-month numbers; `zero-closed`: Location active through visits only, zero closed → `Total des locations` `0 FCFA`, zero-denominator rates `—` / `0 sur 0`, Vente *Aucune activité* without a total row | `no-activity`: 12 months selected, period message + both cards *Aucune activité* | `unavailable`: *Performance indisponible pour le moment. Réessayez plus tard.* + `Réessayer` | Card pair side by side, labels wrap | `all-time` via `?period=all` (second period link); `zero-closed` via `?state=zero-closed` |
| Agent profile (`agent.html`) | `last-12-months`: trailing 12 months, both types active | `inactive-type`: Vente *Aucune activité*, 12 months selected | `no-activity`: 12 months selected, *Pas encore d'activité sur cette période* + both cards *Aucune activité* | `unavailable`: inline warning, hero/listings/À propos intact | Card pair side by side, rest of profile intact | `all-time` via `?period=all`; unknown/other-tenant agent keeps the existing *Agent introuvable* panel (unchanged, in production) |
| Own profile (`agent-own.html`) | `last-12-months`: trailing 12 months, heading *Ma performance* | — | — | — | Same compact section | `all-time` via `?period=all`; numbers match `performance.html` for both periods |

**Not shown, with reason.** *Loading*: both pages are a single server-rendered live read — there is no async section
or skeleton to show. *Denied*: *Ma performance* has no agent id in its URL; the server resolves the agent from the
token, so no other agent's page is reachable and a signed-out request takes the existing sign-in redirect. On the
profile, an unknown or other-tenant agent answers as today (*Agent introuvable*); the profile is already visible to
any signed-in agent of the tenant. *Interrupted-and-returning*: covered by the period-in-URL links above.

## Sample data (synthetic — PRIV-19)

No real person, customer, contact, document or mandate detail. Rates are whole percentages, rounded half-up, matching
the counts shown beside them on *Ma performance*; the three mandate buckets always sum to the mandates took on, and
their shares to 100 %. The compact profile cards show the same rates and closed/visit counts as the corresponding
*Ma performance* numbers (counts are not repeated on the peer summary, per decision 10).

### Serge Ngono — signed-in agent (*Ma performance* and `agent-own.html`)

| Period · type | Answered offers (accepted / declined / expired) | Taux d'acceptation | Took on = En cours + Annulés + Clôturés | Taux de conversion / annulation | Visits completed / assigned | Taux de visite | Visites réalisées |
|---|---|---|---|---|---|---|---|
| 12 derniers mois · Location | 9 (7 / 1 / 1) | 78 % (7/9) | 7 = 2 + 1 + 4 | 57 % (4/7) / 14 % (1/7) | 11 / 15 | 73 % | 11 |
| 12 derniers mois · Vente | 6 (5 / 1 / 0) | 83 % (5/6) | 5 = 2 + 1 + 2 | 40 % (2/5) / 20 % (1/5) | 4 / 6 | 67 % | 4 |
| Tout le temps · Location | 15 (12 / 2 / 1) | 80 % (12/15) | 12 = 4 + 2 + 6 | 50 % (6/12) / 17 % (2/12) | 18 / 24 | 75 % | 18 |
| Tout le temps · Vente | 8 (5 / 3 / 0) | 63 % (5/8) | 5 = 2 + 1 + 2 | 40 % (2/5) / 20 % (1/5) | 6 / 10 | 60 % | 6 |

- The default (`last-12-months`) and `inactive-type` use the 12-month Location row; `inactive-type` shows Vente
  *Aucune activité*.
- `all-time` (`?period=all`) uses the all-time rows.
- `no-activity` is a new agent with no activity in the last 12 months.

### Agent actif sans mandat clôturé — `zero-closed`

A synthetic new agent active on Location through visits only, with no answered offer and no mandate took on in the
trailing 12 months; Vente inactive. The page header keeps the illustrative signed-in account (Serge Ngono), as in
the other states.

| Period · type | Answered offers (accepted / declined / expired) | Taux d'acceptation | Took on = En cours + Annulés + Clôturés | Taux de conversion / annulation | Visits completed / assigned | Taux de visite | Visites réalisées | Total |
|---|---|---|---|---|---|---|---|---|
| 12 derniers mois · Location | 0 (0 / 0 / 0) | — (0 sur 0) | 0 = 0 + 0 + 0 | — (0 sur 0) / — (0 sur 0) | 3 / 4 | 75 % | 3 | `Total des locations` : `0 FCFA` |
| 12 derniers mois · Vente | — | — | — | — | — | — | — | *Aucune activité*, no total row |

- Zero-denominator rates render `—` with `0 sur 0` (production `PerformanceRules.rate`); Location is active through
  its 4 assigned visits and keeps its list.
- Zero closed mandates read the formatted zero total `0 FCFA` (compact money, non-breaking space) in the
  `Total des locations` row after *Clôturés* — the sum of an empty set, never a dash or a missing row.

### Clarisse Mbarga — peer agent (`agent.html`)

| Period · type | Answered (accepted / declined / expired) | Taux d'acceptation | Took on = En cours + Annulés + Clôturés | Conversion / annulation | Visits / assigned | Taux de visite | Mandats clôturés · Visites réalisées |
|---|---|---|---|---|---|---|---|
| 12 derniers mois · Location | 13 (11 / 1 / 1) | 85 % (11/13) | 11 = 2 + 1 + 8 | 73 % / 9 % | 18 / 22 | 82 % | 8 · 18 |
| 12 derniers mois · Vente | 5 (4 / 1 / 0) | 80 % (4/5) | 4 = 1 + 1 + 2 | 50 % / 25 % | 5 / 8 | 63 % | 2 · 5 |
| Tout le temps · Location | 23 (20 / 2 / 1) | 87 % (20/23) | 20 = 5 + 3 + 12 | 60 % / 15 % | 24 / 30 | 80 % | 12 · 24 |
| Tout le temps · Vente | 10 (8 / 2 / 0) | 80 % (8/10) | 8 = 2 + 2 + 4 | 50 % / 25 % | 9 / 12 | 75 % | 4 · 9 |

- The default (`last-12-months`) and `inactive-type` use the 12-month rows; `inactive-type` shows Vente *Aucune
  activité*.
- `all-time` (`?period=all`) uses the all-time rows.
- Bucket shares: Location 12 m 18 + 9 + 73 = 100; Vente 12 m 25 + 25 + 50 = 100; Location all time 25 + 15 + 60 = 100;
  Vente all time 25 + 25 + 50 = 100. Same check holds for Serge (29 + 14 + 57 = 100; 40 + 20 + 40 = 100;
  33 + 17 + 50 = 100; 40 + 20 + 40 = 100).

## Design system reuse (DS-1, DS-2, UX-3)

No new component, variant or visual language; no DESIGN.md edit. Composed only from shipped components and tokens:

- **Cards** — `.card` box from DESIGN.md › Cards (white fill, `border-default` keyline, square corners, `xl` inset),
  with `.performance-card` declaring a denser `--space-3` inset on phones (DESIGN.md › Cards allows a deliberately
  denser card; the two columns share a 390 px screen) and `xl` from 640 px.
- **Info lists** — `.review.review--reference` for every label/value list (metrics, buckets, profile facts), no page
  override of `.review`.
- **Total row** — the approved totals delta: after *Clôturés*, `Total des locations` / `Total des ventes` is a
  `.review__item` whose value carries `.performance-total` (bold `700`, `--color-fg`, `white-space: nowrap`, compact
  money). `zero-closed` reuses it with `0 FCFA`; no new component, variant or token.
- **Alerts** — `.alert.alert--info` (empty period) and `.alert.alert--warning` (unavailable, matching the existing
  profile's unavailable warning), with shipped icon SVGs.
- **Buttons** — `.btn.btn--primary` for the single retry action; `.alert .btn` full width below 640 px per DESIGN.md
  › State actions.
- **Navigation** — `.period-nav` uses the header navigation pill pattern of DESIGN.md › Navigation (pill, 44 px
  target, `background-secondary` / `text-info` current state, `surface-low` / `text-info` hover); real anchors,
  ordered *12 derniers mois* then *Tout le temps*.
- **Existing profile / header** — `.site-header`, `.user-menu`, `.agent-hero`, `.agent-listing`, `.section`,
  `.agent-back` copied from the standing Partner Central prototype; the account menu gains the *Ma performance* item
  and keeps *Modifier mon profil* and *Déconnexion* (links point at the standing prototype for those out-of-scope
  pages). The own profile's account link points to `agent-own.html`.
- **Tokens** — tier-1 values come from DESIGN.md only (copied `partner-central.css`); the new
  `performance.css` uses tier-2 tokens only and adds no hex, size, radius or spacing value. `--rounded-none: 0`
  mirrors DESIGN.md `rounded.none` (the copied stylesheet predates the token). Typography uses `--step-h1`, `--step-h3`,
  `--step-h4`, `--step-body`, `--step-hint`; `.performance-value` and `.performance-definition` are page-level
  typography on those tokens.
- **Layout** — Location and Vente stay side by side at every width (`grid-template-columns: repeat(2, minmax(0, 1fr))`),
  matching decision 5. `performance.html` uses the existing `.column--wide` (44 rem); `agent.html` and `agent-own.html`
  widen their existing `.column` to `.column--wide` so the two compact cards and the reference list fit at 768 and
  1440 px. Profile order: hero → **Performance** → *Ses annonces* → *À propos*.
- **Copy** — exact French labels from PRD §6: *Ma performance*, *Performance* (peer heading), *Location*, *Vente*,
  *Taux d'acceptation*, *Taux de conversion*, *Taux d'annulation*, *Taux de visite réalisée*, *Mandats pris en charge*,
  *En cours*, *Annulés*, *Clôturés*, *Mandats clôturés*, *Visites réalisées*, period links *12 derniers mois* first
  then *Tout le temps*, *Aucune activité*, *Pas encore d'activité sur cette période*, *Performance indisponible pour
  le moment. Réessayez plus tard.* On *Ma performance*, each rate's numerator/denominator is written under its label
  (*Acceptées sur offres répondues*, etc.) and the count next to it (`7 sur 9`), so a rate never stands without its
  definition. No hint explaining how the feature works; the only explanatory line is the PRD's required one on the
  own page's empty period.
- **Privacy** — aggregate counts/rates only; no customer identity, contact, document, mandate list or new personal
  field; synthetic fixtures only; no profile metric contradicts the own page.

## Accessibility and truth (A11Y, WEB, PRIV)

- Semantic landmarks (`header`, `nav[aria-label="Compte"]`, `main#main`, `section[aria-labelledby]`), one `h1` per
  page, headings in order, definition lists for `dt`/`dd` pairs, real anchors for period switches, real button for
  the account menu, skip link on every page.
- Period links are 44 px targets ordered *12 derniers mois*, *Tout le temps*, with `aria-current="page"` on the
  selected one; the account menu keeps the shipped toggle behaviour (`aria-expanded`, Escape, outside click, focus
  return).
- No colour-only signal: values, counts, *Aucune activité* and the error sentence are words in the text; alert icons
  are decorative (`aria-hidden="true"`).
- Contrast: default ink on white, status alert triads and current-period `text-info` on `background-secondary` pass;
  the primary button keeps DESIGN.md's documented white-on-`#1d7edf` (4.12:1) token, flagged below rather than
  silently darkened.
- Every sentence is true today; no ranking, target, composite, trend or export is shown or implied.

## Verification (UX-4 critique record)

`impeccable detect` was run on `performance.html`, `agent.html`, `agent-own.html`, `index.html` and
`assets/css/performance.css` (re-run after the period-order change); real renders were captured with `impeccable shot`
using Playwright's Chromium (no Chrome installed) at **390 × 844, 768 × 1024 and 1440 × 900**, full page, for every
screen and state — including the new default 12-month render and the all-time `?period=all` state. A Playwright check
(`chromium`, Chromium executable) confirmed at those widths: no horizontal overflow, exactly one visible state per
page, one `h1`, no duplicate ids, no broken internal link; the default state is `last-12-months` on all three pages;
`?period=all` selects `all-time`, `?period=12m` still selects `last-12-months`, and with JavaScript disabled the
default state is the only visible state with all content present and *12 derniers mois* marked `aria-current`.
Screenshots and logs live outside the worktree in `/tmp/designer-prd-003/` (`v2-*` folders are the period-order
re-check).

### Detector findings

| Finding | Where | Disposition |
|---|---|---|
| `cramped-padding` on `.review__item` (76 rows) | All three metric pages | **Stands** — the shipped `.review--reference` uses `md` block padding by DESIGN.md › Info lists; "a page stylesheet never restyles `.review`". Not changed (same standing finding as PRD-001). |
| `overused-font` — Montserrat | All pages | **Stands** — DESIGN.md body face. |
| `low-contrast` 4.1:1 white on `#1d7edf` | `agent.html` line 92, existing WhatsApp `btn--primary` (same token on `Réessayer`) | **Stands** — DESIGN.md documents the primary token and asks not to darken it silently; pre-existing shipped button. |
| `em-dash-overuse` advisory on the hub | `index.html` | **Fixed** — replaced with colons. |

No new finding from the period-order change. No new CSS token, size or colour; no `DS-2` question.

**Delta re-check (`zero-closed`, 2026-12-14).** `impeccable detect` on `performance.html`, `index.html` and
`assets/css/performance.css` returned only the standing findings above (`.review__item` `cramped-padding`, Montserrat
`overused-font`); no new finding and no CSS change. Real renders of `?state=zero-closed` and the updated hub were
captured with `impeccable shot` using Playwright's Chromium at **390 × 844, 768 × 1024 and 1440 × 900**, full page,
in `/tmp/designer-713/zero/` and `/tmp/designer-713/hub-zero/`. A Playwright check at those widths confirmed: zero
horizontal overflow, exactly one visible state, one `h1`, no duplicate id, no broken internal link; in `zero-closed`
the Location card shows `Total des locations` `0 FCFA` with `.performance-total` computed bold `700`, `rgb(4, 4, 4)`,
`white-space: nowrap`, on one line inside the card, three `—` rate values each with `0 sur 0`, and no total row on
the `Aucune activité` Vente card; the default, all-time, inactive-type, no-activity and unavailable states and both
profile pages are unchanged, and with JavaScript off the default 12-month render is the only visible state with both
totals as text.

### 390 / 768 / 1440 critique pass

Fixed during the earlier design pass (kept after the period-order change):

1. **Full count sentences wrapped five lines in the right column at 768/1440** — `.review--reference` switches to two
   columns from 640 px and its value column is narrow inside the half-width card. Fixed by moving the definition
   under the term and keeping the count short (`7 sur 9`), inside the shipped list anatomy; cards now read in two
   columns with one-line counts at 768 and 1440, and stack cleanly at 390.
2. **Profile compact cards broke `87 %` into single characters at 768/1440** — the existing profile column (34 rem)
   gave each side-by-side card 260 px, leaving almost nothing to the reference list's second column from 640 px.
   Fixed by widening the profile page container from `.column` to the shipped `.column--wide` (44 rem) on `agent.html`
   and `agent-own.html`; cards now get 334–340 px and read cleanly at all three widths. Hero, listings and À propos
   stay intact and gain the same width.
3. **Hub links wrapped awkwardly and the 3-column hub made 220 px cards at 1440** — state links are inline-block with a
   44 px row height, the hub is two columns from 768 px, and the inline `style` margin moved into the stylesheet.
4. **Em-dash saturation on the hub** — replaced with colons.

Period-order re-check: at 390/768/1440 the selected pill is *12 derniers mois* in the default render and *Tout le
temps* after `?period=all`; the link order is unchanged in every state; numbers in the default cards are the 12-month
sample (Serge 78 %, 57 %, 14 %, 73 % / 83 %, 40 %, 20 %, 67 %; Clarisse 85 %, 73 %, 82 % / 80 %, 50 %, 63 %) and the
all-time state shows the previous all-time samples; no overflow was introduced. With JavaScript off, the first
period link *12 derniers mois* is current and the 12-month content is visible.

Persona walk (UX-5): the distracted mobile user (Aïcha) gets the period pills under the heading with the 12-month
view already selected, the type pair side by side at 390 and the empty-period message before the two *Aucune
activité* cards; the screen-reader user gets `dl` pairs, heading order, `aria-current` on the current period, hidden
states excluded from the tree and the unavailable message as plain text; the keyboard user gets the skip link,
visible focus rings, real links and Escape closing the account menu. The peer agent (Clarisse's visitor) reads the
compact summary before the listings with no rank or comparison widget.

## Assumptions and questions

1. **Own-profile heading.** A peer profile reads *Performance*; the signed-in agent's own profile (`agent-own.html`)
   reads *Ma performance*, following the brief and PRD §6's "peer-section heading *Performance*". Same rows, same
   numbers as `performance.html` for the same agent and period.
2. **Profile column width.** The existing `/agent?id=<id>` container is widened from 34 rem to the shipped 44 rem
   (`column--wide`) to give the two compact cards room at 768/1440 px. If the production agent profile must keep its
   34 rem column, the compact section needs a different layout question for design.
3. **Rates round to whole percentages** (half-up) in the prototype samples, with counts beside them on the full page;
   production formats numbers/percentages through the tenant formatter. The definition line under each rate and the
   count next to it are the plain-language definition the PRD requires on the full page.
4. **No-activity layout keeps the two type cards** under the period message, each marked *Aucune activité* — the
   stable Location/Vente layout of decision 5 never collapses. The period selector stays active with *12 derniers
   mois* selected.
5. **Period URL encoding.** The default (no period parameter) is the trailing 12 months; all time is `?period=all`;
   `?period=12m` remains accepted as an alias for the 12-month state. In production the server renders the period
   named by the query.
6. **Account menu / profile links outside the PRD scope** point to the standing prototype's existing pages
   (`profile/edit.html`, `login.html`) and listing cards point to `listing.html` there; the new *Ma performance* and
   profile routes live in this folder.
7. **Static prototype state switching** is the same prototype-only mechanism as PRD-001: `?state=` / `?period=all`
   reveals a pre-rendered block via `prototype.js`; production renders the requested period server-side. With
   JavaScript off, every screen shows its complete default 12-month render.
8. **Zero-closed sample.** A synthetic new agent active on Location through visits only (3 of 4 visits completed,
   75 %), zero answered offer and zero mandate took on in the trailing 12 months; Vente inactive. The active Location
   card shows `0 FCFA` in the approved total row and `—` with `0 sur 0` for its zero-denominator rates; the inactive
   Vente card keeps *Aucune activité* and no total row. The compact *Performance* profile section shows no total
   (PRD-003 decision 10, story scope).
