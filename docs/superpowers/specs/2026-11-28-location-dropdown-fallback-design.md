# City / neighbourhood selects without slim-select — design

**Date:** 2026-11-28
**Status:** proposed
**Approach:** A — guard slim-select and fall back to the native `<select>`s, filling them over `/locations`, with a
configuration switch that turns slim-select off entirely.

## Intent

An agent on an old device in Africa reports that the city/neighbourhood dropdowns sometimes do not work. The fields
are already native `<select>`s; slim-select (loaded from jsDelivr, `fragments/head.html`) replaces them with its own
combobox. Two failures explain the report:

- the server renders **only the placeholder and the already-chosen value** in the city `<select>`, so when slim-select
  is absent nothing can be picked;
- `find-property.js`, `join.js` and `offer-property.js` construct `new window.SlimSelect(...)` unguarded, so when the
  CDN is blocked, slow or unparsable by the device, the whole area step throws: no city, no neighbourhoods, and
  *Suivant* stays inactive because the required city is empty. `mandate.js` is the only page that guards it, and its
  native select only holds the chosen neighbourhoods, so it cannot add any.

When slim-select is missing or fails to start, the fields must still work as plain native selects: one for the city,
one for its neighbourhoods, the neighbourhoods emptied and reloaded when the city changes. Operations must also be able
to turn slim-select off for the whole app from configuration, without a deploy, if the field reports continue.

## Goals

- The city and neighbourhood fields work with slim-select absent, failed to load, or throwing on start.
- A configuration switch, default on, turns slim-select off completely: its assets are not even loaded and every page
  uses the native path. On (the default), slim-select is used when it starts, with the same fallback.
- A city change always resets the neighbourhoods (options and selection) before the new ones load.
- Native multi-select keeps at most 3 neighbourhoods, by reverting the extra pick.
- The native fallback fetches at most 200 cities and 200 neighbourhoods per city; cities come largest first, so a cut
  never hides a major city.
- Same behaviour on all five pages: `/find-property` *area*, `/offer-property` *address*, `/join` *area*,
  `/profile` edit, `/mandate/{id}/edit`.
- The no-slim path is covered by `src/test/js/page-scripts.test.mjs` (today no fixture renders an area step).

## Non-goals

- Working without JavaScript: picking a city still needs it (as today).
- Self-hosting slim-select, changing its version, or replacing it on the happy path.
- A per-tenant or per-user switch; the setting is per deployment (`application.yml` / environment variable).
- Capture of the neighbourhoods in preference order — the select posts in DOM order today, with slim or without.
- The listing wizard (`listing/section.html`): read-only city, server-rendered neighbourhoods, no slim-select.
- Any change on the server: 200 cities and 200 neighbourhoods fit `LocationController`'s 50-per-page cap.

## Anti-goals

- A fallback that can itself throw on the devices it is meant to rescue.
- Silently dropping the city a returning user already chose (it stays an option even beyond the 200).
- A flag that makes the two paths diverge in behaviour: the same native code serves "switch off" and "slim-select
  failed".

## Approaches considered

1. **Guard + fill lazily in JS, with a configuration kill switch** — chosen. Smallest change, keeps today's UX wherever
   slim-select works, and gives operations a lever that needs no deploy.
2. **Server-render every city into the `<select>`** — rejected for now: heavier every area-step render, and it needs a
   new server-side search; it is the better long-term shape if slim-select is later dropped.
3. **Remove slim-select from these fields** — rejected: loses the searchable city field, and a ~200-row native picker
   is painful on iOS.

## Design

### Configuration switch

- `ndopify.partner-central.slim-select.enabled` in `application.yml`, default `true`, overridable by
  `SLIM_SELECT_ENABLED` (the explicit-placeholder style already used for `TELEGRAM_BOT_USERNAME`).
- Exposed to every page by a `@ControllerAdvice` in the `npc` web layer that adds a `slimSelect` model attribute
  (`@Value`, no new `@ConfigurationProperties` class, no controller constructor change), emitted once in
  `fragments/head.html` as `<meta name="slim-select" content="true|false">` — absent attribute means `true`.
- `head.html` keeps `cdn` for intl-tel-input and gates the slim-select `<link>` and `<script>` on `cdn and slimSelect`:
  off means the browser never downloads them (about 80 KB of JS plus the CSS).
- `util.js` reads the meta once; `false` means "native path, do not even look at `window.SlimSelect`". `true` means
  "slim-select if it starts, native otherwise" — the same native code, so the two degraded paths cannot drift.

### Detection

With the switch on, `window.NdUtil.locations` uses slim-select when `typeof window.SlimSelect === "function"` **and**
constructing it does not throw; otherwise it takes the native path. Construction is wrapped in `try/catch` so a library
that loads but fails on start falls back too. The scripts are `defer`, so by `DOMContentLoaded` a missing CDN request is
known. On engines too old for the bundle's syntax (public class fields, `?.`, `??` — below Chrome/Android WebView 80,
Safari 13.1) the file fails to compile, so `SlimSelect` is never declared and the same check fires.

### Shared helper (`src/main/assets/js/util.js`)

One module replaces the four copies of `slimSelect()`, `searchLocations()`, `searchAllLocations()` and `fold()`:

- `NdUtil.locations.search(url, params)` / `searchAll(url, params, max)` — as today, paged at `limit=50`, stopping at
  `max` (200) or when a page comes back short.
- `NdUtil.locations.citySelect(select, {url, placeholder, searchPlaceholder, ariaLabel, error, max})` returns a facade:
  - `control` — the element that carries `aria-invalid` and `aria-describedby` (the slim control, or the `<select>`);
  - `value` — the selected city id;
  - native path only: on init, disables the select while it fetches up to `max` (200) cities, sorts them by population
    descending then name, keeps the server-rendered selected city as an option even when it falls outside the 200,
    appends them and re-enables; a failed fetch writes *« Nous ne pouvons pas charger les villes pour le moment.
    Rechargez la page. »* to the field's error element.
- `NdUtil.locations.neighborhoodSelect(select, {url, multiple, maxSelected, placeholder, ariaLabel, error, status})`
  returns `{control, selected(), load(cityId, keep), enable(), disable()}`:
  - slim path: today's `setData`/`disable`/`enable`, search cleared after a pick;
  - native path: `load` empties the options, adds the single-select placeholder when the field is not `multiple`,
    then the city's neighbourhoods, up to 200 (4 pages at 50), keeping `keep`; no city means an empty select;
  - native path, `multiple` with `maxSelected`: on `change`, if the selection exceeds the cap, unselect the newly
    added options from the end until it fits (a mobile picker delivers the whole set at once; a desktop Ctrl-click
    one pick at a time). The page's existing `change` wiring then updates the counter and announces
    *« Vous avez choisi 3 quartiers, le maximum. »* — the helper does not announce.
- `fold()` and `announce()` move here too (currently duplicated in each page script).

### Page wiring

`initArea` (find-property), `initAddress` (offer-property), `initSector` (join and profile edit) and
`initNeighborhoods` (mandate edit) keep their page-specific behaviour — the empty hint, the counter, `refresh()`,
the field errors, `loadNeighborhoods(initial)` at init, reset on city change — and call the helper instead of
`new window.SlimSelect`. Calls that only exist for slim (`neighborhoods.slim.search("")`,
`slim.render.searchFocus()`) live inside the helper. `mandate.js` drops its early `!window.SlimSelect` return and
loads the mandate city's neighbourhoods natively when slim is unavailable.

### CSS

`select.input.select[multiple]` in `join.css` undoes the pill (no chevron background, `appearance: auto`, normal
right padding) and gives the list box a sensible height (about three tap targets), keeping the border and radius of
`.input`.

### Tests

`ScriptFixtures.kt` gains five area-step fixtures (`find-area`, `join-area`, `offer-address`, `profile-edit`,
`mandate-edit`), written by the existing template tests. `page-scripts.test.mjs` loads them with no `SlimSelect` and a
stubbed `window.fetch` serving cities and neighbourhoods, and asserts:

- the page scripts raise no error (the regression this change fixes);
- the city `<select>` is filled, largest city first, capped at 200;
- choosing a city fills the neighbourhood select (at most 200 options) and choosing another city empties and reloads
  it;
- a fourth neighbourhood is reverted and the counter reads *3 sur 3*;
- a failed `/locations` call shows the field error instead of throwing.

Meta and flag: one test with `<meta name="slim-select" content="false">` and a stubbed `SlimSelect` proves the native
path wins when the switch is off; one with the meta `true` (or absent) and a stubbed `SlimSelect` proves the happy path
is unchanged. A Kotlin template test asserts the meta is rendered from the property.

## What is left to the builder

The exact facade names, the helper's file layout inside `util.js`, the wording of the two fetch-failure messages, and
how much of `initArea` / `initAddress` / `initSector` is rewritten rather than moved.
