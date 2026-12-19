# City and neighbourhood selects without slim-select — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The five location steps of Partner Central (`/find-property` *area*, `/offer-property` *address*, `/join`
*area*, `/profile`, `/mandate/{id}/edit`) keep working as plain native `<select>`s when slim-select is switched off for
the deployment or when its CDN script is blocked, slow, unparsable or throws — and a `ndopify.partner-central.slim-select.enabled`
setting lets operations turn the library off without a deploy.

**Architecture:** `fragments/head.html` renders one `<meta name="slim-select" content="true|false">` from a new
`SlimSelectAdvice` (a `@ControllerAdvice` reading the property) and loads the two slim-select CDN assets only when it is
on; a missing meta means on. `util.js` gains one `window.NdUtil.locations` helper: `search`/`searchAll`/`fold` (moved
from its four copies), the caps and copy, `cities`/`neighborhoods` fetches (the 200 most populated cities, 200
neighbourhoods per city) and `select(el, settings, events)`, which returns a uniform handle over slim-select or, when
the meta is off, `SlimSelect` is missing or its construction throws, over the native `<select>` itself. The four page
scripts keep their own step wiring (empty hint, counter/status, *Suivant* refresh, field errors, init and city-change
reload) expressed over that handle, so the switched-off path and the slim-failed path are the same native code. The
approved prototype under `modules/ndopify-partner-central/src/main/html/v2` is the visual baseline.

**Tech Stack:** Kotlin, Spring Boot `@ControllerAdvice` + Thymeleaf, `kotlin.test`, Jsoup template tests, `node:test` +
jsdom (`src/test/js/page-scripts.test.mjs`), esbuild bundle (`build-assets.mjs`), plain ES5 page scripts.

**Spec:** story https://github.com/wutsi/ndopify-mono/issues/406 — the enriched body is the design (*Context*,
*Acceptance criteria* 1-9, *Prototype (approved 2026-11-28)*, *Assumptions*), with the approved prototype under
`modules/ndopify-partner-central/src/main/html/v2` (`find-property.html`, `offer-property.html`, `rejoindre.html`,
`profile/edit.html`, `mandate/edit.html`, `assets/js/location-native.js`, `assets/css/rejoindre.css`, `README.md`).

## Global Constraints

- `modules/ndopify-partner-central` only: no `ndopify-dto`, `ndopify-server`, `ndopify-web-core` or `LocationController`
  change, no new dependency, no properties class, no controller constructor change.
- The switch is `ndopify.partner-central.slim-select.enabled`, declared in `application.yml` as
  `${SLIM_SELECT_ENABLED:true}`; a deployment sets `SLIM_SELECT_ENABLED=false` to turn slim-select off. It is not per
  tenant nor per user.
- The head contract: `<meta name="slim-select" content="true|false">` when the advice set the model attribute, **no
  meta when it is absent** (every existing template test renders without it), and the scripts read a missing meta as
  *on*. When it is off, neither `slimselect.css` nor `slimselect.iife.js` is loaded; the intl-tel-input assets the same
  pages load today still load.
- The slim path is unchanged: with the meta on/absent and `window.SlimSelect` a function, the five steps behave
  exactly as today (server-side city search, chips, `maxSelected`, counter, *Suivant* gating).
- The native path is one implementation for both the switched-off and the slim-failed case.
- Page scripts stay **ES5 syntax**: `var`, `function`, no `let`/`const`, arrow functions, template literals, `?.`,
  `??`, and no `Array.prototype.map`/`forEach` on NodeLists. `build-assets.mjs` passes no esbuild target, so the
  sources must parse as written on exactly the old devices this story serves.
- Caps and page sizes, verbatim: 50 locations per request (the BFF's `LocationController.MAX_LIMIT`), city pages until
  a short page with a hard cap of **20 pages**, the **200** most populated cities (population descending, then
  accent-insensitive name ascending), **200** neighbourhoods per city (4 pages), **3** neighbourhoods at most. The
  already-chosen city stays an option outside the 200, and so do the already-chosen neighbourhoods.
- French copy, exactly: `Chargement des villes…`, `Chargement des quartiers…`,
  `Nous ne pouvons pas charger les villes pour l'instant. Rechargez la page.`,
  `Nous ne pouvons pas charger les quartiers pour l'instant. Rechargez la page.`,
  `Aucun quartier répertorié dans cette ville.`, `Vous avez choisi 3 quartiers, le maximum.`
- A select is never `disabled` while its list loads: a disabled `<select>` is dropped from the POST and cannot be
  focused. The native path marks loading with `data-loading` and one placeholder option instead, and the city comes
  back selected once the list is in (the required-field gating keeps *Suivant* inactive meanwhile).
- Markup keeps the existing hooks the scripts and tests use: `#cityId`, `#neighborhoodIds` / `#neighborhoodId`,
  `class="input select"`, `data-group`, `data-locations-url`, `data-city-id`, `[data-neighborhoods-empty]`,
  `[data-neighborhood-counter]`, `[data-neighborhood-status]`, the `-error` paragraphs with `[data-error-text]`,
  `[data-next]`; the multiple selects take `size="5"` as the prototype does.
- `cd modules/ndopify-partner-central && mvn verify` passes (ktlint, Kotlin tests, the bundle, then `page-scripts`
  after surefire); no MySQL, no running server. Assertions use `kotlin.test`, mocks `mockito-kotlin`.

## Review Focus

1. **A city change while the previous neighbourhood request is in flight** must not paint the old city's list over
   the new one — the existing `pending` counter guard must survive the refactor on both paths. Pinned in Task 3
   (`join-area: a city change empties then reloads the neighbourhoods`, which changes city twice before answering).
2. **A chosen city outside the 200, and chosen neighbourhoods outside their city's 200**, must stay selected and post
   (a step reopened from the review, `/profile`, `/mandate/{id}/edit`). Pinned in Task 3
   (`join-area: the chosen city outside the list stays an option` and `mandate-edit: the chosen neighbourhoods stay
   selected`), and by the `join-area` / `mandate-edit` fixtures.
3. **A loading select must never be `disabled`** (a disabled select is dropped from the POST and cannot be focused).
   Pinned in Task 3 (`join-area: the city select is never disabled while its list loads`).
4. **A fourth pick delivered as a whole set** (a mobile picker reporting all selected options at once) must leave
   exactly three selected, not four. Pinned in Task 3 (`join-area: a whole set of five picks keeps three`).
5. **A page whose city cannot change** (`/mandate/{id}/edit`) and **a failed `/locations`** must show the error on the
   right field, leave the other fields and *Suivant* usable, and throw nothing. Pinned in Task 3
   (`mandate-edit: a failed neighbourhood list is its field's error`, `join-area: a failed city list is the city
   field's error`).
6. **A missing meta must mean on**: no page may silently take the native path in production, and the existing template
   tests (which render without the advice) must keep their slim-select tags. Pinned in Task 1
   (`the head renders the slim-select switch on`, where the advice's absence is covered by every other template test).

---

### Task 1: The switch — advice, setting and head fragment

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/layout/SlimSelectAdvice.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/application.yml` (the `ndopify:` block)
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/head.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/layout/SlimSelectAdviceTest.kt` (new)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinTemplateTest.kt`

**Interfaces:**
- Consumes: nothing (the property is read by `@Value`).
- Produces: `SlimSelectAdvice(enabled: Boolean)` exposing the model attribute `slimSelect: Boolean` on every page; and
  the head fragment's `<meta name="slim-select" content="true|false">` (absent when the attribute is absent), which the
  page scripts read in Task 3.

- [ ] **Step 1: Write the failing advice test**

`SlimSelectAdviceTest`, beside `SignedInAdviceTest`, in package `com.wutsi.ndopify.npc.ui.layout`:

```kotlin
class SlimSelectAdviceTest {
    @Test
    fun `slim select is on`() {
        assertTrue(SlimSelectAdvice(true).slimSelect())
    }

    @Test
    fun `slim select is off`() {
        assertFalse(SlimSelectAdvice(false).slimSelect())
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=SlimSelectAdviceTest`
Expected: compilation failure, `SlimSelectAdvice` unresolved.

- [ ] **Step 3: Implement the advice**

`ui/layout/SlimSelectAdvice.kt`, next to `SignedInAdvice`, whose KDoc says it is the deployment's operations lever for
slim-select (not a tenant nor user preference) and that the meta it feeds means *on* when absent:

```kotlin
@ControllerAdvice
class SlimSelectAdvice(
    @Value("\${ndopify.partner-central.slim-select.enabled:true}") private val enabled: Boolean,
) {
    @ModelAttribute("slimSelect")
    fun slimSelect(): Boolean = enabled
}
```

- [ ] **Step 4: Run it to verify it passes**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=SlimSelectAdviceTest`
Expected: `Tests run: 2, Failures: 0`.

- [ ] **Step 5: Declare the setting**

In `application.yml`'s `ndopify:` block, after `server:` (the module's env-override style, as
`ndopify.telegram.username`):

```yaml
    partner-central:
        slim-select:
            # Operations lever: off, every page loads no slim-select and the city/neighbourhood fields stay native.
            enabled: ${SLIM_SELECT_ENABLED:true}
```

- [ ] **Step 6: Write the failing head tests**

In `JoinTemplateTest`, add a `private fun render(request: MockHttpServletRequestBuilder, advice: SlimSelectAdvice? = null)`
that builds its `MockMvc` with that advice, and two tests that render `/join?step=area` with the switch on and off
(the tests that need no advice keep calling `render(request)`):

```kotlin
    @Test
    fun `the head renders the slim-select switch on`() {
        val page = render(get("/join?step=area"))

        assertEquals("true", page.selectFirst("meta[name=slim-select]")?.attr("content"))
        assertNotNull(page.selectFirst("link[href*=slim-select@4.3.0]"))
        assertNotNull(page.selectFirst("script[src*=slim-select@4.3.0]"))
        assertNotNull(page.selectFirst("link[href*=intl-tel-input@25.11.2]"))
    }

    @Test
    fun `the head renders the slim-select switch off without its assets`() {
        val page = render(get("/join?step=area"), SlimSelectAdvice(false))

        assertEquals("false", page.selectFirst("meta[name=slim-select]")?.attr("content"))
        assertNull(page.selectFirst("[href*=slim-select]"))
        assertNull(page.selectFirst("[src*=slim-select]"))
        assertNotNull(page.selectFirst("link[href*=intl-tel-input@25.11.2]"))
        assertNotNull(page.selectFirst("script[src*=intlTelInput.min.js]"))
    }
```

- [ ] **Step 7: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='JoinTemplateTest'`
Expected: FAIL — `meta[name=slim-select]` is null.

- [ ] **Step 8: Render the meta and gate the two assets in `fragments/head.html`**

Inside the head fragment, after `<meta name="theme-color" …>`:

```html
    <meta th:if="${slimSelect != null}" name="slim-select" th:content="${slimSelect} ? 'true' : 'false'">
```

and, in the two `<th:block th:if="${cdn}">` blocks, keep intl-tel-input unconditional and add
`th:if="${slimSelect == null or slimSelect}"` to the `slimselect.css` link and the `slimselect.iife.js` script only.
Add a one-line HTML comment above the meta: the attribute is absent in a render without the advice, which the scripts
read as *on*.

- [ ] **Step 9: Run the module's tests**

Run: `cd modules/ndopify-partner-central && mvn test`
Expected: PASS, including `JoinTemplateTest`, `MandateEditTemplateTest` (which renders without the advice and still
sees its `script[src*=slim-select@4.3.0]` and `link[href*=slim-select@4.3.0]`) and every other template test.

- [ ] **Step 10: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/layout/SlimSelectAdvice.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/layout/SlimSelectAdviceTest.kt \
  modules/ndopify-partner-central/src/main/resources/application.yml \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/head.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinTemplateTest.kt
git commit -m "feat(npc): switch slim-select off from configuration"
```

---

### Task 2: The five area-step fixtures and the failing page-script tests

**Files:**
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/join/JoinTemplateTest.kt`
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/findproperty/FindPropertyTemplateTest.kt`
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offerproperty/OfferPropertyTemplateTest.kt`
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/profile/ProfileTemplateTest.kt`
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateEditTemplateTest.kt`
- Modify: `modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs`

**Interfaces:**
- Consumes: `ScriptFixtures.write(name, page)` and `SlimSelectAdvice` (Task 1).
- Produces: the fixtures `join-area`, `find-area`, `offer-address`, `profile-edit`, `mandate-edit` under
  `target/script-fixtures/<name>.html`, each rendered with a chosen city and neighbourhoods (`join-area` and
  `find-area` with the meta `true`, the other three with no meta); and the page-script tests of Task 3, which must
  fail now.

- [ ] **Step 1: Write the five fixtures from the existing template tests**

One test per page, in the style of `OfferPropertyTemplateTest`'s "renders the steps the page-script test runs …",
each putting the page's answers in the session (or the mocked clients) and writing the fixture:

- `JoinTemplateTest` — `PendingJoin` with `cityId = 2220957` (Yaoundé) and `neighborhoodIds = listOf(1001, 1002)`
  (Bastos, Essos), `ScriptFixtures.write("join-area", render(get("/join?step=area"), SlimSelectAdvice(true)))` so the
  meta reads `true`.
- `FindPropertyTemplateTest` — a `PendingMandate` with the same city and neighbourhoods,
  `GET /find-property?step=area` → `find-area`, also with `SlimSelectAdvice(true)`.
- `OfferPropertyTemplateTest` — a `PendingListing` with `cityId` and `neighborhoodId` (a single one),
  `GET /offer-property?step=address` → `offer-address`.
- `ProfileTemplateTest` — `GET /profile` (the returning agent it already renders) → `profile-edit`, **without** the
  advice: its head then has no meta, which the scripts must read as on.
- `MandateEditTemplateTest` — `GET /mandates/201/edit` (mandate 201, Douala, its neighbourhoods) → `mandate-edit`,
  without the advice (`SlimSelectAdvice` is not the only advice a page may register; leave that `MockMvc` as is).

- [ ] **Step 2: Generate the fixtures**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='JoinTemplateTest,FindPropertyTemplateTest,OfferPropertyTemplateTest,ProfileTemplateTest,MandateEditTemplateTest'`
Expected: PASS; `ls target/script-fixtures` lists the five new files beside the existing ones.

- [ ] **Step 3: Write the page-script tests (before the fix)**

In `page-scripts.test.mjs`, add a stub helper and the tests. `load()` stays as is; add:

```js
/* GET /locations as the page fetches it: rows sliced by offset/limit, per type, or a failure. */
function stubLocations(page, { cities = [], neighborhoods = {}, fail = null } = {}) {
    const calls = [];
    page.window.fetch = (url) => {
        const query = new URL(url, "http://localhost:8081/").searchParams;
        const type = query.get("type");
        const offset = Number(query.get("offset") || 0);
        const limit = Number(query.get("limit") || 20);
        calls.push(type + ":" + offset);
        if (fail === "all" || fail === type) return Promise.reject(new Error("offline"));
        const rows = type === "NEIGHBORHOOD" ? (neighborhoods[query.get("parent-id")] || []) : cities;
        return Promise.resolve({ ok: true, json: () => Promise.resolve({ locations: rows.slice(offset, offset + limit) }) });
    };
    return calls;
}
```

The native tests (all on the fixtures, no `SlimSelect` in jsdom):

```js
const AREA_FIXTURES = ["join-area", "find-area", "offer-address", "profile-edit", "mandate-edit"];

test("join-area: the city list is the tenant's cities, largest first, with the chosen city kept", ...)
test("join-area: the chosen city outside the list stays an option", ...)
test("join-area: a city change empties then reloads the neighbourhoods", ...)
test("join-area: a fourth neighbourhood is reverted and the maximum announced", ...)
test("join-area: a whole set of five picks keeps three", ...)
test("join-area: a failed city list is the city field's error", ...)
test("join-area: the city select is never disabled while its list loads", ...)
test("mandate-edit: the chosen neighbourhoods stay selected", ...)
test("mandate-edit: a failed neighbourhood list is its field's error", ...)
test("join-area: the switch off still takes the native path with a SlimSelect present", ...)
test("find-area: the switch on keeps the combobox and fetches no city", ...)
```

Assertions each test must make (values pinned by the story):

- **largest first:** stub five cities whose returned order is `Akom II` 9 000, `Bafoussam` 450 000, `Foumban`
  90 000, `Dschang` 90 000, `Yaoundé` 3 700 000; after `eventually(...)` the fixture's `#cityId` options, placeholder
  aside, read `Yaoundé`, `Bafoussam`, `Dschang`, `Foumban`, `Akom II` (the tie broken by name), and the fixture's
  chosen city (`Yaoundé`) is selected.
- **chosen city outside the list:** 250 stubbed cities whose first page does not hold the fixture's chosen id; the
  fetched list stops at the 200 most populated, and the select's last option is the chosen city, selected.
- **city change:** stub two neighbourhoods for the first city and three for the second; change `#cityId`, dispatch
  `change`, then assert that before the promise settles the list holds no neighbourhood option (`showNotice`) and
  `[data-neighborhood-counter]` reads `0 sur 3 sélectionné`, and after `eventually` it holds the second city's three;
  change to the second city immediately after the first to pin the `pending` guard.
- **fourth / whole set:** select options one by one dispatching `change` each time; assert three selected, the fourth
  not, and `[data-neighborhood-status]` eventually reads `Vous avez choisi 3 quartiers, le maximum.`; then set five
  `selected = true` at once and dispatch one `change`; assert exactly three selected.
- **failed city list:** stub `fail: "CITY"`; assert `#cityId-error` is shown with
  `Nous ne pouvons pas charger les villes pour l'instant. Rechargez la page.`, `#cityId` has `aria-invalid="true"`, and
  `page.errors` is empty.
- **never disabled:** with a stub whose promise never settles, assert `#cityId.disabled === false` (and that the
  loading option is the only one).
- **mandate-edit's chosen neighbourhoods:** stub Douala's neighbourhoods, Bonapriso among them; after `eventually` the
  list box holds them and `Bonapriso` is selected, `[data-neighborhood-counter]` reads `1 sur 3 sélectionné`.
- **failed neighbourhoods:** fixture `mandate-edit`, `fail: "NEIGHBORHOOD"`; assert `#neighborhoodIds-error` shows
  `Nous ne pouvons pas charger les quartiers pour l'instant. Rechargez la page.` and `aria-invalid="true"`, nothing
  thrown.
- **switch off with a stub library:** `load("join-area", { slim: true, meta: false })` — `load` gains an options
  argument that injects a fake `window.SlimSelect` in `beforeParse` and rewrites `<meta name="slim-select"
  content="true">` to `content="false"` in the HTML; assert the fake was never constructed and the city list was
  fetched.
- **switch on with a stub library:** `load("find-area", { slim: true })`; assert the fake was constructed once, the
  combobox is in place, and no `fetch` call asked for `CITY`.

The fake `SlimSelect` stub answers what the pages read from the library and records its constructions:

```js
function fakeSlimSelect(page) {
    const built = [];
    page.window.SlimSelect = function (options) {
        built.push(options);
        const control = page.document.createElement("div");
        control.className = "ss-main input select";
        options.select.parentNode.appendChild(control);
        return {
            render: { main: { main: control } },
            settings: options.settings,
            setData(data) { this.data = data; },
            enable() {}, disable() {}, getSelected() { return []; }, search() {}, render() {}
        };
    };
    return built;
}
```

- [ ] **Step 4: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && npm test`
Expected: FAIL — `join-area` and `find-area` raise `SlimSelect is not a constructor` (the page scripts construct it
unguarded), `mandate-edit` leaves its neighbourhood select with only the rendered options.

- [ ] **Step 5: Commit the fixtures and the red tests**

```bash
git add modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/{join/JoinTemplateTest.kt,findproperty/FindPropertyTemplateTest.kt,offerproperty/OfferPropertyTemplateTest.kt,profile/ProfileTemplateTest.kt,mandate/MandateEditTemplateTest.kt} \
  modules/ndopify-partner-central/src/test/js/page-scripts.test.mjs
git commit -m "test(npc): pin the location steps without slim-select"
```

---

### Task 3: `NdUtil.locations` and the four page scripts

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/js/util.js`
- Modify: `modules/ndopify-partner-central/src/main/assets/js/join.js` (serves `/join` and `/profile`)
- Modify: `modules/ndopify-partner-central/src/main/assets/js/find-property.js`
- Modify: `modules/ndopify-partner-central/src/main/assets/js/offer-property.js`
- Modify: `modules/ndopify-partner-central/src/main/assets/js/mandate.js`

**Interfaces:**
- Consumes: the `slim-select` meta rendered by Task 1; the fixtures and tests of Task 2.
- Produces: `window.NdUtil.locations`, used by the four page scripts:

```js
window.NdUtil.locations = {
    PAGE_SIZE: 50,            // one /locations request, the BFF's cap
    CITY_PAGES: 20,           // hard cap, 1000 cities
    CITY_LIMIT: 200,          // cities offered
    NEIGHBORHOOD_PAGES: 4,    // 200 neighbourhoods per city
    search(url, params),      // Promise<Location[]>; rejects on !response.ok or a network failure
    searchAll(url, params, maxPages),   // pages of PAGE_SIZE until a short page or maxPages
    neighborhoods(url, cityId),         // searchAll({type: "NEIGHBORHOOD", "parent-id": cityId}, NEIGHBORHOOD_PAGES)
    cities(url),              // searchAll({type: "CITY"}, CITY_PAGES), sorted population desc then fold(name) asc,
                              //   sliced to CITY_LIMIT
    fold(text),
    select(el, settings, events)  // settings: { url, placeholderText, ariaLabel, searchPlaceholder, maxSelected }
                                  // events:   { search(text), searchFilter(option, search) }   (slim only)
};
```

`select` returns a handle with `native: Boolean`, `slim: instance|null`, `control: Element` (the `.ss-main` element on
the slim path, the `<select>` on the native one) and:

```js
    load()                  // native: showNotice("Chargement des villes…"), cities(settings.url), then
                            //   setOptions(rows, [the value rendered before the notice]); slim: Promise.resolve()
    setOptions(rows, keep)  // rows: [{id, name}]; keep: [String] values to keep selected; the options already in the
                            //   select when it was built label kept values that are not in rows
    showNotice(text)        // native: one selected placeholder option with text; slim: setData([]) + disable()
    setEnabled(on)          // native: data-loading on/off, never the disabled attribute; slim: enable()/disable()
    values(): [String]      // selected values
    value(): String         // the single selected value ("" when none)
    search(text), focusSearch(), isOpen()   // slim only; native no-ops / false
```

- [ ] **Step 1: Move the four copies into `util.js`**

Delete `fold`, `searchLocations` and `searchAllLocations` (and the page-local `PAGE_SIZE`/`MAX_PAGES` constants) from
`join.js`, `find-property.js`, `offer-property.js` and `mandate.js`, and the `slimSelect` helper from the first three;
add `locations` to the object `util.js` already assigns to `window.NdUtil`, with the signatures above. `searchAll`
rejects when any page rejects; `cities` sorts with one comparator and slices to `CITY_LIMIT`:

```js
function compareCities(a, b) {
    if (b.population !== a.population) return b.population - a.population;
    return fold(a.name) < fold(b.name) ? -1 : (fold(a.name) > fold(b.name) ? 1 : 0);
}
```

The native `select` handle: capture `value → text` of the select's options before replacing them; `setOptions` renders
the placeholder first for a single select (`settings.placeholderText`, `value=""`), then the rows in the order given,
then the kept values it knows and rows did not hold, selected; `setEnabled(false)` sets `data-loading`, never
`disabled`; with `settings.maxSelected` it also keeps a snapshot of the selection and, on `change`, restores a selection
over the cap by dropping the newly added values beyond `maxSelected - previous.length` in DOM order (so a picker
delivering five at once leaves three). The slim path wraps the existing settings, `events.searchFilter` defaulting to
`fold`, and the construction in a `try/catch`: any throw takes the native path. `search` rejects (never throws) when
`window.fetch` is missing, on a non-2xx answer and on a network failure, so the pages' field errors are the only
outcome of a failed fetch (Acceptance criterion 5, and the jsdom fixtures that run without a `fetch` stub).

- [ ] **Step 2: Rewire `join.js`**

`initSector` keeps its own wiring — the `initial` values read before the handle replaces the options, the counter and
its `role="status"` announcement, `refresh()` and the error clearing — over the handles:

- `city = NdUtil.locations.select(citySelect, { placeholderText: "Choisissez une ville", ariaLabel: "Ville principale
  d'intervention", searchPlaceholder: "Tapez le nom de votre ville…" }, { search: … })` with the page's existing
  `events.search` (unchanged body, now reading `NdUtil.locations.search`);
- `neighborhoods = NdUtil.locations.select(neighborhoodSelect, { placeholderText: "Choisissez vos quartiers", ariaLabel:
  "Quartiers", maxSelected: MAX_NEIGHBORHOODS })`;
- `city.load().then(function () { loadNeighborhoods(initial); refresh(); }, function () { setFieldError(city.control,
  $("#cityId-error", form), "Nous ne pouvons pas charger les villes pour l'instant. Rechargez la page.");
  if (city.value()) loadNeighborhoods(initial); refresh(); })` — a failed city list keeps the chosen city and still
  loads its neighbourhoods (Acceptance criterion 5);
- `loadNeighborhoods(keep)` uses `neighborhoods.showNotice("Chargement des quartiers…")` and `setEnabled`, calls
  `NdUtil.locations.neighborhoods(url, cityId)` and then `setOptions(rows, keep)`; an empty city shows
  `showNotice("Aucun quartier répertorié dans cette ville.")`; its failure is the existing neighbourhood message. The
  `pending` guard stays. `selected()` reads `neighborhoods.values()`; the change listener's `.slim.search("")` /
  `searchFocus()` become `neighborhoods.search("")` / `neighborhoods.focusSearch()`.

- [ ] **Step 3: Run `join-area` and `profile-edit`**

Run: `cd modules/ndopify-partner-central && mvn test -DskipTests && npm test`
(`-DskipTests` still rebuilds the bundle in `generate-resources` and skips the page-script phase, which is still red.)
Expected: the `join-area` and `profile-edit` tests and their fixture loop pass; the find, offer and mandate tests still
fail.

- [ ] **Step 4: Rewire `find-property.js`**

`initArea` gets the same shape as `initSector` (`ariaLabel: "Ville"`, `"Tapez le nom de la ville…"`,
`"Choisissez les quartiers"`), keeping its `data-loading` attribute on the select and its counter, status and
`refresh()`.

- [ ] **Step 5: Run `find-area`**

Run: `cd modules/ndopify-partner-central && mvn test -DskipTests && npm test`
Expected: `find-area` and the switch-on test pass; the offer and mandate tests still fail.

- [ ] **Step 6: Rewire `offer-property.js`**

`initAddress` uses one single neighbourhood select (`#neighborhoodId`, `{ placeholderText: "Choisissez le quartier",
ariaLabel: "Quartier" }`); a city change calls `showNotice("Chargement des quartiers…")`, then `setOptions(rows, [])`;
the placeholder comes from the handle, so the page no longer prepends its own option.

- [ ] **Step 7: Rewire `mandate.js`**

`initNeighborhoods` keeps the counter, the `names()` accessor and `onChange`, over a handle built from the
`data-city-id` city (no city select, so no `city.load()`), `{ placeholderText: "Toute la ville", ariaLabel: "Quartiers",
maxSelected: MAX_NEIGHBORHOODS }`, `NdUtil.locations.neighborhoods(url, cityId)` and the same loading sentence and
error; the read-only city's id is the fallback when `SlimSelect` is absent.

- [ ] **Step 8: Run the whole module**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: PASS — ktlint, every Kotlin test, the bundle and `page-scripts` (the five fixtures, the native tests, the two
switch tests and the existing ones).

- [ ] **Step 9: Commit**

```bash
git add modules/ndopify-partner-central/src/main/assets/js/util.js \
  modules/ndopify-partner-central/src/main/assets/js/join.js \
  modules/ndopify-partner-central/src/main/assets/js/find-property.js \
  modules/ndopify-partner-central/src/main/assets/js/offer-property.js \
  modules/ndopify-partner-central/src/main/assets/js/mandate.js
git commit -m "fix(npc): the location selects work without slim-select"
```

---

### Task 4: The native list box, the markup and the docs

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/assets/css/join.css`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/join.html`,
  `find-property.html`, `offer-property.html`, `profile/edit.html`, `mandate/edit.html` (the multiple selects' `size`)
- Modify: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/findproperty/FindPropertyTemplateTest.kt`,
  `mandate/MandateEditTemplateTest.kt` (assert `size="5"`)
- Modify: `modules/ndopify-partner-central/CLAUDE.md`

**Interfaces:**
- Consumes: nothing (visual and documentation only).
- Produces: nothing later tasks use.

- [ ] **Step 1: Add the list-box rule**

In `assets/css/join.css`, under the `.select` rules and before the `.ss-main` block:

```css
/*
 * #406: without slim-select a multiple select is an ordinary list box — no house chevron, no appearance: none, the
 * browser's own selected-option highlight. Five rows (the templates' size="5"), scrolls, at 360 px as at 1024 px;
 * the single selects keep the pill and its chevron. Ported from the approved prototype's rejoindre.css.
 */
.select[multiple] {
    appearance: auto;
    padding: var(--space-2);
    background-image: none;
    cursor: default;
    height: auto;
    min-height: calc(6.25em + 1rem + 2px);
    overflow-y: auto;
}
```

- [ ] **Step 2: Assert `size="5"` in the templates**

Add `size="5"` to the four `<select … multiple>` (join, find-property, profile/edit, mandate/edit) and, in
`FindPropertyTemplateTest` and `MandateEditTemplateTest`, one assertion each next to the area/sector tests:

```kotlin
        assertEquals("5", page.selectFirst("#neighborhoodIds")?.attr("size"))
```

- [ ] **Step 3: Run the module**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: PASS.

- [ ] **Step 4: Update `modules/ndopify-partner-central/CLAUDE.md`**

Targeted edits only:

- the **bundle/head** paragraph (before `src/main/html/` is the prototype): `fragments/head.html` also renders the
  `slim-select` meta from `SlimSelectAdvice` and loads the two slim-select CDN assets only when
  `ndopify.partner-central.slim-select.enabled` (env `SLIM_SELECT_ENABLED`, default `true`) is on; a missing meta means
  on, and off leaves the city/neighbourhood fields native;
- the **Rejoindre Ndopify** bullet: `join.js` enhances the city and neighbourhoods through
  `window.NdUtil.locations` and falls back to native selects when slim-select is off or unavailable, the city list being
  the tenant's 200 most populated cities and a city change reloading the neighbourhoods;
- the **Trouver un bien** and **Proposer un bien** bullets: the same fallback on the *area* / *address* steps, the
  single neighbourhood select included;
- the **profile** paragraph: `/profile`'s sector uses the same fallback (`join.js`, `data-page="profile-edit"`);
- the **mandate** paragraph: `/mandates/{id}/edit`'s neighbourhoods are a native multiple select with the same fallback,
  at most 3, the read-only city fixed by `data-city-id`;
- the **LocationController** bullet: unchanged, and say the pages fetch it 50 at a time (the proxy's cap).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/assets/css/join.css \
  modules/ndopify-partner-central/src/main/resources/templates \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/findproperty/FindPropertyTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateEditTemplateTest.kt \
  modules/ndopify-partner-central/CLAUDE.md
git commit -m "docs(npc): style and document the native location selects"
```
