# npc: make the home page's offer card clickable — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Each offer card in the home page's *Offres* section (*Reçues*, *Envoyées*) opens its offer on a click anywhere on the card, as an Interactive card, with its layout and content unchanged.

**Architecture:** Markup only, in `ndopify-partner-central`'s `templates/index.html`: each home offer `li` adds the class `mandate-card` next to `offer-row`, and its title link adds `mandate-card__link` — the shipped interactive-card rules in `home.css` (stretched `::after`, ink keyline on hover, title underline, `:has()` focus ring) then apply, exactly as the visit card reuses them (`fragments/visit-card.html`). No CSS, JS, Kotlin, DTO or server change.

**Tech Stack:** Spring Boot + Thymeleaf, Jsoup template tests, esbuild CSS bundle.

**Spec:** the story, [#720](https://github.com/wutsi/ndopify-mono/issues/720) (enriched body and its acceptance criteria 1–7). Approved prototype: [`docs/prototype/partner-central/v2/index.html`](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/index.html), *Offres* section (approved 2026-12-15 as is, including the title in ink with no resting underline). Design rule: [Interactive card](https://github.com/wutsi/ndopify-mono/blob/main/docs/references/design/components.md#cards).

## Global Constraints

- DRY-1: one implementation of the Interactive card on the page — reuse `.mandate-card` / `.mandate-card__link`; never copy their rules into a new `.offer-row` block.
- SOC-1: `.offer-row` (offers.css) is shared with the mandate page's offer list: change the home template's markup only, never `offers.css`, `home.css` or `fragments/mandate-offers-received.html`.
- KISS-1 / YAGNI-1: no generic card-link refactor, no new class, no JavaScript.
- WEB-1: the whole-card link works without JavaScript (a CSS-stretched `<a>`).
- A11Y-4: exactly one link per card, its accessible name the offer title; the focus ring is drawn on the card.
- TDD-2: every acceptance criterion is pinned by a template or bundle test; `kotlin.test` assertions only.
- The standing prototype (`docs/prototype/partner-central/v2/`) is already updated and committed on `main`: do not edit it.

## Review Focus

- The mandate page: a careless port touching `fragments/mandate-offers-received.html` or `.offer-row` CSS makes its rows card-wide links too (criterion 6) — check the diff touches only `templates/index.html` and tests.
- Padding: `.mandate-card` sets `space-4`; the home card must stay `space-3`, which only `[data-page="agent-home"] .home-offers .offer-row` guarantees — pinned in the bundle test, so a future removal of that rule fails.
- A second link inside a card (e.g. a link added in the context line later) would sit under the stretched `::after` and be unclickable — the test asserts exactly one `a` per card.
- Both groups: the sent group is a separate `th:each`; a port that changes only *Reçues* passes a first-card-only test — the test checks every card in both groups.
- The resting title style changes (ink, no underline): intended and approved; not a finding.

---

### Task 1: Port the approved prototype: home offer cards become Interactive cards

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/index.html` (the two `li.offer-row` in `[data-home-offers-group="received"]` and `[data-home-offers-group="sent"]`, around lines 235–256)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt`

**Interfaces:**
- Consumes: the shipped `.mandate-card`, `.mandate-card:hover`, `.mandate-card:has(.mandate-card__link:focus-visible)`, `.mandate-card__link`, `.mandate-card__link::after`, `.mandate-card:hover .mandate-card__link` (home.css) and `[data-page="agent-home"] .home-offers .offer-row { padding: var(--space-3) }` (home.css).
- Produces: home offer cards as `li.offer-row.mandate-card` with one `a.mandate-card__link` in `h4.offer-row__title`.

- [ ] **Step 1: Write the failing home test**

In `HomeTemplateTest`, next to the existing live-offers test (reuse its stubbing: `stubHomeOffers` with two received and one sent offer, the same fixture as the test asserting `cards.size == 3`):

```kotlin
@Test
fun `each home offer card is one interactive card opening its offer`() {
    // same stubHomeOffers(...) as the three-card test above
    val section = render(get("/")).selectFirst("[data-home-offers-section]")!!
    val cards = section.select("[data-home-offers-group] .offer-row")

    assertEquals(3, cards.size)
    assertEquals(listOf("received", "received", "sent"), cards.map { it.closest("[data-home-offers-group]")!!.attr("data-home-offers-group") })
    cards.forEach { card ->
        assertTrue(card.hasClass("offer-row") && card.hasClass("mandate-card"), card.className())
        val links = card.select("a")
        assertEquals(1, links.size)
        val link = links.first()!!
        assertTrue(link.hasClass("mandate-card__link"))
        assertEquals(link, card.selectFirst(".offer-row__title a"))
        assertTrue(link.text().startsWith("Offre n° "))
    }
    assertEquals("/mandates/301/offers-received/8100", cards[0].selectFirst("a.mandate-card__link")!!.attr("href"))
    assertEquals("/offers/8101", cards[2].selectFirst("a.mandate-card__link")!!.attr("href"))
}
```

The existing three-card test stays unchanged (it pins content and order: criterion 5).

- [ ] **Step 2: Write the mandate-page regression test**

In `MandateTemplateTest`, next to `the listing thread reads Annulee in error and Cloturee in success` (reuse its stubbing):

```kotlin
@Test
fun `the mandate page offer rows stay plain cards`() {
    // same mandate + searchByListingMandate stubs as the Annulee/Cloturee test
    val rows = render(get("/mandates/201")).select("[data-offers-received-list] .offer-row")

    assertEquals(2, rows.size)
    rows.forEach { row ->
        assertFalse(row.hasClass("mandate-card"))
        assertNull(row.selectFirst(".mandate-card__link"))
    }
}
```

- [ ] **Step 3: Write the bundle test**

In `BundledAssetsTest`:

```kotlin
@Test
fun theHomeOfferCardKeepsItsInsetUnderTheInteractiveCard() {
    val css = resource("public/assets/dist/app.min.css")
    assertTrue(Regex("\\.mandate-card__link::?after\\{[^}]*inset:0").containsMatchIn(css), "the title link covers the card")
    assertTrue(css.contains(".mandate-card:has(.mandate-card__link:focus-visible)"), "the focus ring is on the card")
    assertTrue(
        Regex("\\[data-page=\"?agent-home\"?\\] \\.home-offers \\.offer-row\\{padding:var\\(--space-3\\)\\}").containsMatchIn(css),
        "the home offer card keeps its space-3 inset over .mandate-card's",
    )
}
```

Adjust only the quoting/whitespace in the regexes to what esbuild actually emits (inspect `target/classes/public/assets/dist/app.min.css`); keep the three facts asserted.

- [ ] **Step 4: Run the tests to see the home test fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeTemplateTest,MandateTemplateTest,BundledAssetsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: `each home offer card is one interactive card opening its offer` FAILS (no `mandate-card` class); the mandate and bundle tests PASS (they pin the existing baseline).

- [ ] **Step 5: Port the prototype markup into `templates/index.html`**

In both groups, exactly as the approved prototype: `<li class="offer-row mandate-card" th:each="o : ${offers.received}">` / `${offers.sent}`, and `<a class="mandate-card__link" th:href="@{${o.href}}" th:text="${o.title}">`. Add a one-line Thymeleaf comment (`<!--/* … */-->`) above the received `ul`: "#720: an Interactive card like the visit card (mandate-card on the li, mandate-card__link on the title); the home-offers rule keeps its space-3 inset." Nothing else in the template changes.

- [ ] **Step 6: Run the tests to see them pass**

Run: the command of Step 4. Expected: all PASS.

- [ ] **Step 7: Full verification**

Run: `mvn -pl modules/ndopify-partner-central -am verify`
Expected: BUILD SUCCESS (ktlint, all tests including `page-scripts.test.mjs`, JaCoCo gate).

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/index.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt
git commit -m "feat(npc): make the home page's offer card clickable" -m "Refs #720"
```

## Acceptance coverage

| # | Criterion | Pinned by |
|---|-----------|-----------|
| 1 | Click anywhere opens the offer | home test (class + single stretched link + href) and bundle test (`::after` inset 0) |
| 2 | Hover keyline + title underline | shipped `.mandate-card:hover` rules, reached through the class (home test) |
| 3 | Focus ring on the card | bundle test (`:has()` rule) + home test (class) |
| 4 | One link, named by the title | home test |
| 5 | Layout and content unchanged | existing three-card home test + bundle test (inset) |
| 6 | Mandate page unchanged | mandate regression test |
| 7 | Works without JavaScript | CSS-only link; no script added (review) |

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so the browser checks are `manual` with the reason no
runner checks them; AC4–AC6 are pinned by the module's tests. Run these on TEST after the deployment, signed in as an
agent who has both received and sent offers on the home page.

```yaml
- ac: AC1
  type: manual
  title: A click anywhere on an offer card opens its offer
  expect:
    - On the home page's *Offres* section, clicking the title, status tag, facts line or context line of a received offer card and of a sent offer card opens that offer's page.
  note: no runner on — the profile configures no qa.ui; the browser confirms the whole-card link the home template and bundle tests pin.

- ac: AC2
  type: manual
  title: Hovering an offer card turns its keyline ink and underlines its title
  expect:
    - Hovering any home offer card turns its keyline ink and underlines its title, with no fill change and no lift.
  note: no runner on — the profile configures no qa.ui; hover styles are the shipped .mandate-card rules, observable only in a browser.

- ac: AC3
  type: manual
  title: Keyboard focus draws the ring around the whole offer card
  expect:
    - Tabbing to an offer card's title link draws the focus ring around the whole card, not around the title text alone.
  note: no runner on — the profile configures no qa.ui; the :has() focus ring is a browser input state.

- ac: AC4
  type: covered
  title: Each offer card has one link named by the offer title
  note: HomeTemplateTest pins exactly one anchor per home offer card with the offer title as its text; the rendered markup comes from one template and the deployed environment cannot change it.

- ac: AC5
  type: covered
  title: The offer card's content and layout are unchanged
  note: the existing home template test pins the card's lines and order and BundledAssetsTest pins its space-3 inset; the deployed environment cannot change the template or bundle.

- ac: AC6
  type: covered
  title: The mandate page's offer rows stay plain cards
  note: MandateTemplateTest pins that the mandate page's offer rows carry neither mandate-card nor mandate-card__link; the deployed environment cannot change the rendered markup.

- ac: AC7
  type: manual
  title: The whole-card click works with JavaScript disabled
  expect:
    - With JavaScript disabled in the browser, clicking anywhere on a home offer card still opens that offer's page.
  note: no runner on — the profile configures no qa.ui; the card is a real link stretched by CSS and no script is added.
```
