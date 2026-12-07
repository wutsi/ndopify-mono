# The Received Offer's Refusal Is One Action, in the Danger Zone — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Agent B's received offer page (`/mandates/{id}/offers-received/{offerId}`) offers *Mon client refuse* once, as the page's last section — the danger zone — with one sentence and one `btn--danger` link that opens the reason form in that section. The `to-send` panel keeps only its sentence and *Transmettre au propriétaire*; the *Chez votre propriétaire* and *Délai dépassé* alerts keep no action.

**Architecture:** Markup and copy change in `templates/offer/received.html`; the relay section moves from the state panel's place to after *Signature*, reusing the mandate page's `.mandate-close` classes instead of the `.offer-ending` ones. The two `[data-page="offer-received"] .offer-ending` overrides leave `offers.css`. `ReceivedOfferTemplateTest` pins the placement, the copy and the no-action states with jsoup. The standing prototype (`src/main/html/v2/offer/received.html`, its page logic in `partner-central.js`, and `v2/README.md`) is aligned first. No controller, view, rules, script, DTO, server or web-core change. `Shared code: none`.

**Tech Stack:** Spring Boot + Thymeleaf 3; CSS in the esbuild bundle (`build-assets.mjs`); JUnit 5 with `kotlin.test` and jsoup in the module's real-Thymeleaf `ReceivedOfferTemplateTest`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/590 — the enriched story (its *Context*, *Acceptance criteria*, *Risks*, *Assumptions* and *Prototype* sections) is the design artifact. The approved prototype is the baseline to port, never to redesign:

- [PRD-001 — Offers on a mandate](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/README.md) — §6 *Offer page — B*, §9 decisions 2, 3 and 11;
- [prototype/offer-b.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/offer-b.html) — the delta on `to-send`, `forward-error`, `with-owner`, `expired`, `relay-form`, `to-send-sale`, `with-owner-sale`, `relay-form-sale`, and the danger zone that is the page's last section;
- [prototype/README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/prototype/README.md) — the #590 story record, approved 2026-12-07.

There is no open story-level prerequisite: #516, #518, #519, #520 and #552 are merged, and a closed story is not a `blockedBy` link. #589 touches the same relay form's warning; this plan moves the form and leaves its inner content untouched (see *Review Focus* 3).

## Global Constraints

- **Modules:** `modules/ndopify-partner-central` only. `Shared code: none`, so there is no release. No `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-web`, controller, view, rules, page-script, `pom.xml` or migration change. `DESIGN.md` is the rule this change follows, not a file it edits.
- **Exact copy** (approved prototype):
  - danger-zone heading: `Déclarer le refus de mon client`;
  - danger-zone sentence: `Vous déclarez le refus de votre propriétaire : l'offre s'arrêtera là, sans retour possible.`;
  - step-1 link: `Mon client refuse`;
  - the form keeps its current content — the introduction paragraph, the four reasons (*Prix*, *Conditions*, *Bien indisponible*, *Autre*), the optional *Précisions* (1 000 max), *Retour* and the *Déclarer le refus* submit.
- **Label:** production says *votre propriétaire* in every state of this page, sale included; the approved prototype's sale samples say *vendeur* only because they are separate samples. The port keeps *propriétaire* (the deviation is named in the PR, as #589's plan does for the same page).
- **Classes:** reuse, without a new component, variant, token or CSS value — `home-section mandate-close`, `mandate-panel__title`, `mandate-panel__actions mandate-close__buttons`, `form mandate-close__form`, `.form`, `.choices` / `.choice`, `.field`, `.input--textarea`, `.form__actions`, `btn--danger` / `btn--outline` (**DS-1, DS-2**). The port keeps the shipped alerts of the states it does not touch.
- **Placement:** the zone is the page's last section in every relayable state, after *Signature* (or after *Conditions de l'offre* when there is no signature). It renders only when the relay is possible: no empty section, no disabled `btn--danger` (**DS-6**).
- **Two steps, no JavaScript:** step 1 is a real `<a href="?relay=1#relay-title">`; step 2 is the server-rendered `method="post"` form under the kept heading, in place of the sentence and the link (**WEB-1, DS-6**).
- **Shared template:** `templates/offer/received.html` renders for B and for A reading the same received offer on his own listing (`ReceivedOfferController.actor`). The zone is gated on `received.relayable`, so the own-inventory received page moves with B's; A's own-listing relay (`templates/offer/show.html`, `relay-form-own`) is out of scope and untouched. No new view flag or read distinguishes own inventory.
- **Accessibility and mobile:** headings stay in document order (`h1`, panel/alert `h2`, *Signature* `h2`, danger-zone `h2`), every `aria-labelledby` resolves, the section and the form are `aria-labelledby="relay-title"`, the anchor lands on that heading, and the page stays one column with no horizontal overflow at 390 px and 200 % zoom (**A11Y-1, A11Y-3, A11Y-8, WEB-3**).
- **Tests:** TDD first — each changed template behaviour is driven by an assertion in `ReceivedOfferTemplateTest`, written and seen red, using `kotlin.test` and the existing fixtures; the assertions check the rendered HTML, not a template expression (**TDD-1, TDD-2, TDD-3, TDD-4**).
- **Documentation:** the template's header comment and the standing prototype's `v2/README.md` update in the same change; no `CLAUDE.md`, PRD `README.md` or new prose elsewhere (**DOC-3**).
- **No collateral refactor:** no new model attribute, view field, fragment or script; no dead selector left behind in a touched file (**KISS-1, YAGNI-1, YAGNI-2**).

## Review Focus

1. **A second refusal left in the panel or an alert.** The page must contain exactly one *Mon client refuse* entry point and no `btn--danger` in the `to-send` panel, the `with-owner` alert or the `expired` alert. Pinned by Task 2's `the page shows the buyer, the full sheet and one action, never Accepter`, `with the owner the alert keeps no action…` and `the expired page…`.
2. **A danger zone in a state that cannot relay.** `owner-approved`, `owner-refused`, `closed`, `sans-suite`, `closed-by-acceptance`, the denied/unknown/unavailable views and an admin/observer render neither the zone nor the form, even with `?relay=1`. Pinned by Task 2's `an offer B may not relay has no danger zone, even with relay=1`, `an admin or observer reads both states without any action`, and the existing closed/fall-through tests extended with `assertNull(page.selectFirst("section[data-received-danger]"))`.
3. **The form's inner content drifts (#589's warning).** The form moves, its paragraph and fields do not. #589 adds the *Sans retour possible* warning and shortens the introduction; #590 must not add, remove or reword them, or the two stories conflict. Pinned by the diff: Task 2 moves the `<form>` block unchanged, and `the relay form has the four reasons and 1 000 characters` keeps the existing assertions on the reasons and *Précisions* only.
4. **Two `#relay-title` headings, or an anchor that misses.** Step 1 and step 2 render one heading each, never both; the rendered document has exactly one `id="relay-title"` and the link's fragment points at it. Pinned by `assertEquals(1, page.select("#relay-title").size)` in both tests.
5. **The danger zone is not last.** A zone inserted before *Conditions de l'offre* or *Signature* reopens the double-action problem in reading order. Pinned by `assertNull(zone.nextElementSibling())` and by Task 1's render check.
6. **The standing prototype and production drift.** `src/main/html/v2/offer/received.html` and `partner-central.js` are the design record; both carry the same placement as `templates/offer/received.html`. Pinned by Task 1 and Task 2 both moving the same section, and Task 1's render check.
7. **The shared template silently changes the own-inventory received page.** The same template serves B and A on his own listing, so gating the zone on `received.relayable` moves both. A's own-listing relay (`offer/show.html`, `relay-form-own`) is out of scope; the PR names the shared-template effect, and the diff touches no `offer/show.html`. Pinned by `the refusal is the page's last section` (the regular B render) and by the diff's file list.

---

### Task 1: Align the standing prototype with the approved danger zone

The standing prototype is the design record the template is derived from, so it is corrected first. `src/main/html/` is never served and nothing tests it; the verification is a render check, not a test.

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/received.html`
- Modify: `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js` (`initReceivedOffer`)
- Modify: `modules/ndopify-partner-central/src/main/html/v2/README.md`

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/offer-b.html` (the danger zone and the relay-form states) and the existing `received.html` markup and `initReceivedOffer` script.
- Produces: the standing prototype the production template mirrors — `[data-received-danger]` as the last section, `[data-received-relay-step]` as its step 1, `[data-received-relay]` as the wrapper of its form (the existing `$("[data-received-relay] form")` selector keeps working), and a panel/alert set with no refusal action.

- [ ] **Step 1: Move the relay section to the end of `received.html`**

Remove the `data-received-relay-open` button from `[data-received-state-actions]`; keep only the transmit button. Remove the `<section class="offer-ending" hidden data-received-relay>` block from its place above the dates and re-add it after `[data-received-signatures]`, as the page's last section:

```html
<!-- #590: the relay is the page's last section, the danger zone (DESIGN.md, Danger zone (placement)). Step 1
     names the action and states the irreversibility; step 2 opens the reason form in the same section. -->
<section class="home-section mandate-close" hidden data-received-danger>
    <h2 class="mandate-panel__title" id="received-relay-title">Déclarer le refus de mon client</h2>
    <div data-received-relay-step>
        <p>Vous déclarez le refus de votre <span data-received-owner-word>propriétaire</span> : l'offre s'arrêtera là,
            sans retour possible.</p>
        <div class="mandate-panel__actions mandate-close__buttons">
            <button type="button" class="btn btn--danger" aria-expanded="false"
                    aria-controls="received-relay" data-received-relay-open>Mon client refuse</button>
        </div>
    </div>
    <div hidden data-received-relay>
        <form class="form mandate-close__form" id="received-relay" novalidate
              aria-labelledby="received-relay-title">
            <!-- the form's existing intro, choices, Précisions and actions, unchanged -->
        </form>
    </div>
</section>
```

Keep the form's inner markup exactly as it is today (the introduction paragraph, the fieldset, the *Précisions* field, the *Retour* / *Déclarer le refus* actions). Do not add or reword #589's warning.

- [ ] **Step 2: Drive the zone from `initReceivedOffer`**

In `partner-central.js`, in `initReceivedOffer`:

- remove the `with-owner`/`expired` refusal-button creation from `stateActions`; `stateActions` keeps only the `to-send` transmit button and is hidden unless `key === "to-send"`;
- add references `var relayZone = $("[data-received-danger]");`, `var relayStep = $("[data-received-relay-step]");`, and text the sentence's owner word with `$("[data-received-owner-word]", relayZone).textContent = ownerWord;`;
- set `relayZone.hidden = !(key === "to-send" || key === "with-owner" || key === "expired");`;
- make `showRelay(show)` toggle `relayStep.hidden = show; relayBox.hidden = !show;`, keep the step-1 button's `aria-expanded` in sync (`show`), and focus `reasons[0]` when opening; it must no longer hide `stateActions` (the panel's transmission stays visible);
- wire `[data-received-relay-open]` to `showRelay(true)`, and extend the opening condition to `relayOpen && (key === "to-send" || key === "with-owner" || key === "expired")`.

- [ ] **Step 3: Record the change in `v2/README.md`**

Add a `#590` row after the #558 row, naming `offer/received.html`, `assets/js/partner-central.js` and what changed: B's refusal is one action, the page's last danger zone; the `to-send` panel keeps only *Transmettre au propriétaire*; the `with-owner` and `expired` alerts keep no action; the reason form opens in that section; `to-send-own` and A's own-listing relay keep the #527 in-panel exception. Include the review URLs `offer/received.html?state=to-send`, `with-owner`, `expired`, `relay-form`.

- [ ] **Step 4: Render-check the changed states**

Open `v2/offer/received.html?state=to-send`, `?state=with-owner`, `?state=expired`, `?state=relay-form`, `?state=to-send-sale`, `?state=with-owner-sale` and `?state=relay-form-sale` at 390 px and 1440 px, then with JavaScript off where the mock supports it. Check: the zone is the last section; the panel/alert has no refusal button; the link opens the form in the zone and *Retour* brings the link back; the heading stays; no horizontal overflow.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/html/v2/offer/received.html \
        modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js \
        modules/ndopify-partner-central/src/main/html/v2/README.md
git commit -m "docs(npc): move B's received-offer refusal to the danger zone in the standing prototype" -m "Refs #590"
```

### Task 2: The received offer page — one refusal, in the danger zone

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`
- Modify: `modules/ndopify-partner-central/src/main/assets/css/offers.css` (remove the `[data-page="offer-received"] .offer-ending` overrides)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`

**Interfaces:**
- Consumes: the existing model (`received.relayable`, `received.transmittable`, `received.listingMandateId`, `received.id`, `offerVersion`, `relaying`, `relayForm`, `relayErrors`, `relayError`). Nothing new.
- Produces: `section[data-received-danger]` as the page's last section, `h2#relay-title`, `a[data-received-relay-open]`, `form[data-received-relay-form]` inside it. These are the test hooks.

- [ ] **Step 1: Change the tests first**

In `ReceivedOfferTemplateTest`:

- In `the page shows the buyer, the full sheet and one action, never Accepter`, replace the panel's relay-link assertion with:
  ```kotlin
  assertNull(panel.selectFirst("a[data-received-relay-open]"))
  assertNull(panel.selectFirst(".btn--danger"))
  assertEquals(listOf("Transmettre au propriétaire"), panel.select(".mandate-panel__actions .btn").map { it.text() })
  ```
- Add the new test:
  ```kotlin
  @Test
  fun `the refusal is the page's last section, in the danger zone`() {
      val page = render(get("/mandates/203/offers-received/8002"))

      val zone = page.selectFirst("section[data-received-danger]")!!
      assertTrue(zone.hasClass("mandate-close"))
      assertEquals("relay-title", zone.attr("aria-labelledby"))
      assertEquals("Déclarer le refus de mon client", zone.selectFirst("h2#relay-title")?.text())
      assertEquals(
          "Vous déclarez le refus de votre propriétaire : l'offre s'arrêtera là, sans retour possible.",
          plain(zone.selectFirst("p")),
      )
      val link = zone.selectFirst(".mandate-close__buttons a[data-received-relay-open]")!!
      assertEquals("/mandates/203/offers-received/8002?relay=1#relay-title", link.attr("href"))
      assertEquals("Mon client refuse", link.text())
      assertTrue(link.hasClass("btn--danger"))
      assertNull(zone.selectFirst("form"))
      assertNull(zone.nextElementSibling())
      assertEquals(1, page.select("#relay-title").size)
  }
  ```
- Add the step-2 test:
  ```kotlin
  @Test
  fun `the relay form opens in the danger zone under the kept heading`() {
      val page = render(get("/mandates/203/offers-received/8002").param("relay", "1"))

      val zone = page.selectFirst("section[data-received-danger]")!!
      assertEquals("relay-title", zone.attr("aria-labelledby"))
      assertEquals("Déclarer le refus de mon client", zone.selectFirst("h2#relay-title")?.text())
      assertNull(zone.selectFirst("a[data-received-relay-open]"))
      val form = zone.selectFirst("form[data-received-relay-form]")!!
      assertEquals("/mandates/203/offers-received/8002/relay-refusal", form.attr("action"))
      assertEquals(1, page.select("#relay-title").size)
  }
  ```
- In `an admin or observer reads both states without any action`, add for both renders:
  ```kotlin
  assertNull(toSend.selectFirst("section[data-received-danger]"))
  assertNull(withOwner.selectFirst("section[data-received-danger]"))
  ```
- Rename `with the owner only the refusal is offered` to `with the owner the alert keeps no action and the danger zone holds the refusal`; replace the alert link assertion with:
  ```kotlin
  val state = page.selectFirst("[data-received-state]")!!
  assertEquals("Chez votre propriétaire", state.selectFirst("h2")?.text())
  assertNull(state.selectFirst("a[data-received-relay-open]"))
  assertNull(state.selectFirst(".btn--danger"))
  assertEquals(
      "/mandates/203/offers-received/8002?relay=1#relay-title",
      page.selectFirst("section[data-received-danger] a[data-received-relay-open]")?.attr("href"),
  )
  ```
- In `the expired page says the owner did not answer and still offers the relay`, replace the state's link assertion with the alert's no-action assertions plus the zone's link:
  ```kotlin
  assertNull(state.selectFirst("a[data-received-relay-open]"))
  assertNull(state.selectFirst(".btn--danger"))
  assertEquals(
      "/mandates/203/offers-received/8002?relay=1#relay-title",
      page.selectFirst("section[data-received-danger] a[data-received-relay-open]")?.attr("href"),
  )
  ```
- Add `assertNull(page.selectFirst("section[data-received-danger]"))` to `the owner's acceptance links the listing under offer`, `a competing offer closed by an acceptance hides the sheet`, `a closed accepted offer says the deal is over with both dates and no action` and `a fall-through says the deal ended with its reason and Precisions and no action`.
- Add the non-relayable `?relay=1` test:
  ```kotlin
  @Test
  fun `an offer B may not relay has no danger zone, even with relay=1`() {
      doReturn(withAgent.copy(status = OfferStatus.OWNER_APPROVED, transmittedAt = OfferFixtures.DECIDED))
          .whenever(offerClient).get(8002)

      val page = render(get("/mandates/203/offers-received/8002").param("relay", "1"))

      assertNull(page.selectFirst("section[data-received-danger]"))
      assertNull(page.selectFirst("form[data-received-relay-form]"))
      assertNull(page.selectFirst("a[data-received-relay-open]"))
  }
  ```
- In `the relay form has the four reasons and 1 000 characters`, select the form inside the zone:
  ```kotlin
  val zone = page.selectFirst("section[data-received-danger]")!!
  val form = zone.selectFirst("form[data-received-relay-form]")!!
  ```
  Keep its reason, `maxlength` and hint assertions as they are.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ReceivedOfferTemplateTest`

Expected: FAIL — `section[data-received-danger]` does not exist, the panel still carries `a[data-received-relay-open]`, and the alerts still carry `btn--danger`.

- [ ] **Step 3: Change the template**

In `templates/offer/received.html`:

- `to-send` panel: let `[data-received-transmit]` be the only action. Change the actions wrapper's guard to `th:if="${received.transmittable}"` and delete the `a.btn.btn--danger` with `data-received-relay-open`.
- `with-owner` alert: delete its `.mandate-panel__actions` block (the refusal link).
- `expired` alert: delete its `.mandate-panel__actions` block (the refusal link).
- Delete the `<section class="offer-ending" th:if="${relaying}" data-received-relay>` block from above the dates. Add, after the `data-received-signatures` section and before the closing `</th:block>`, the page's last section:

```html
<!--/*
    #590: B's refusal is the page's last section, the danger zone (DESIGN.md, Danger zone (placement)). The heading
    names the action and is the link's anchor; one sentence says what it ends and that it cannot be undone; the
    btn--danger link opens the reason form in this same section, under the kept heading. The state panel keeps only
    its sentence and its transmission, the with-owner and expired alerts no action. The form's content is #589's.
*/-->
<section class="home-section mandate-close" aria-labelledby="relay-title"
         th:if="${received.relayable}" data-received-danger>
    <h2 class="mandate-panel__title" id="relay-title">Déclarer le refus de mon client</h2>
    <th:block th:unless="${relaying}">
        <p>Vous déclarez le refus de votre propriétaire : l'offre s'arrêtera là, sans retour possible.</p>
        <div class="mandate-panel__actions mandate-close__buttons">
            <a class="btn btn--danger" data-received-relay-open
               th:href="@{|/mandates/${received.listingMandateId}/offers-received/${received.id}?relay=1#relay-title|}">Mon
                client refuse</a>
        </div>
    </th:block>
    <form class="form mandate-close__form" method="post" novalidate data-received-relay-form
          th:if="${relaying}"
          th:action="@{/mandates/{id}/offers-received/{offerId}/relay-refusal(id=${received.listingMandateId}, offerId=${received.id})}"
          aria-labelledby="relay-title">
        <!-- the form's existing content, moved unchanged: version, intro, choices, Précisions, errors, actions -->
    </form>
</section>
```

  Move the existing form's `<input type="hidden" name="version">`, intro paragraph, `<fieldset>`, `.field`, error alert and `.form__actions` inside the new `<form>`; change only its class from `form offer-ending__form` to `form mandate-close__form` and its `th:if` stays on the form. Keep the intro sentence, the four reasons, the `maxlength="1000"`, the `aria-describedby` ids and the *Retour* / *Déclarer le refus* actions exactly as they are (their copy is #589's, not this story's).
- Update the template's header comment: the next step is *Transmettre* in the panel; the refusal is the page's last section (danger zone), its form opened under the kept heading.

- [ ] **Step 4: Remove the dead `offer-received` overrides**

In `assets/css/offers.css`, delete the two rules that only served B's old in-panel form:

```css
[data-page="offer-received"] .offer-ending { margin-top: 0; padding-top: 0; border-top: 0; }
[data-page="offer-received"] .offer-ending__form { margin-top: 0; }
```

Keep `.offer-ending` and `.offer-ending__form` themselves (A's own-inventory page still uses them) and keep `[data-page="offer-received"] .field__hint`. No new CSS: the danger zone reuses `home.css`'s `.home-section + .mandate-close` / `.offer-sheet + .mandate-close`, `.mandate-close__buttons` and `.mandate-close__form`, because the zone follows the `home-section offer-signatures` (or the `home-section offer-sheet` when there is no signature).

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=ReceivedOfferTemplateTest`

Expected: PASS — the zone is last and holds the copy and link, the panel and the two alerts have no refusal action, the form opens only inside the zone, and the non-relayable states have none.

- [ ] **Step 6: Run the page's wider suite and the bundle check**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest='ReceivedOffer*Test,OfferTemplateTest,OfferViewsTest'`

Expected: PASS. `ReceivedOfferControllerTest` stays green: the controller, `relaying` and the four outcome flashes are untouched. The CSS change is exercised by the bundle build in `mvn verify`; run `mvn -DskipTests package` if the local build needs the assets, and confirm the page renders with the zone's spacing at 390 px and 1440 px (no new CSS, `home.css`'s rules apply).

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/offer/received.html \
        modules/ndopify-partner-central/src/main/assets/css/offers.css \
        modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt
git commit -m "feat(npc): put the received offer's refusal in the danger zone" -m "Refs #590"
```
