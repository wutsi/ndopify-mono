# Visit, offer and received-offer back links return to the page the agent came from — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #765 · **Epic:** none · **Blocked by:** none

**Goal:** The top back link of the visit page, the offer page and the received-offer page returns to the page the agent came from — the Espace agent home for an entry from the home's *Visites* / *Offres* section, the originating mandate page for an entry from a mandate page — and keeps that origin across in-page confirmations, actions and their outcomes; absent or invalid origins fall back to each page's existing fixed default, and an off-site or script value is never rendered.

**Architecture:** `ndopify-partner-central` only. A new pure `OriginRules` in `ui/common` validates the same-origin `back` path (the convention already used by `listing.html` and `agent.html`: the Espace agent home `/` with an optional section anchor, or a mandate page `/mandates/<numeric id>` with an optional query/fragment) and builds URLs with the encoded origin. Entry links from the home and the mandate page carry that origin; the three page controllers resolve it into `back`, `backLabel`, `pageQuery` and `backQuery` model attributes, which their templates apply to the top back link, self-navigation/confirmation links and form actions; POST actions carry `back` through to their redirects. No production CSS, JavaScript, endpoint, DTO or server change; the approved standing prototype is the design record.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, Maven.

**Spec:** [story #765](https://github.com/wutsi/ndopify-mono/issues/765) — its enriched body, acceptance criteria AC1–AC7, assumptions and approved prototype mapping are the design artifact.

**Approved prototype (approved 2026-12-18, on `main`):** [docs/prototype/partner-central/v2/README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md) (*To review #765*) and the changed prototype files [visit.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/visit.html), [index.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/index.html), [assets/js/visit.js](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/js/visit.js), [assets/js/partner-central.js](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/js/partner-central.js) (`offer/show.html` and `offer/received.html` are script-driven by that file). No PRD. Port its behaviour; never redesign or edit it.

## File Structure

- New: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/common/OriginRules.kt` — the `Origin` value, same-origin validation, mandate/home URL builders, `withBack`/`suffix` helpers and the three short labels.
- New test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/common/OriginRulesTest.kt`.
- Entry links:
  - `ui/offer/HomeOfferViews.kt`, `ui/visit/VisitCards.kt`, `ui/visit/VisitCardView.kt`, `ui/offer/MatchOfferViews.kt`, `ui/offer/ReceivedOfferViews.kt`, `ui/mandate/MandateViews.kt`, `ui/listing/ListingViews.kt` (pass `back` into `VisitCards.of`), `ui/mandate/MandateController.kt` (offer-line and VisitCards origins).
  - `src/main/resources/templates/fragments/visit-card.html`, `src/main/resources/templates/fragments/visit-detail.html`, `src/main/resources/templates/mandate.html` (closed-deal links).
- Visit page: `ui/visit/VisitController.kt`, `ui/visit/VisitViews.kt` (agent-profile back URL), `src/main/resources/templates/visit.html`.
- Offer page: `ui/offer/OfferController.kt`, `src/main/resources/templates/offer/show.html`.
- Received-offer page: `ui/offer/ReceivedOfferController.kt`, `src/main/resources/templates/offer/received.html`.
- Tests: `OriginRulesTest`, `HomeOfferViewsTest`, `VisitCardsTest`, `HomeTemplateTest`, `MandateTemplateTest`, `MatchOfferViewsTest`, `ReceivedOfferViewsTest`, `MandateViewsTest`, `ListingViewsTest` (if an expected `VisitCardView` URL is asserted), `VisitControllerTest`, `VisitTemplateTest`, `VisitViewsTest`, `OfferControllerTest`, `OfferTemplateTest`, `ReceivedOfferControllerTest`, `ReceivedOfferTemplateTest`.

URL propagation convention: build `back` values with `OriginRules.withBack(url, back)` in Kotlin view code; in Thymeleaf, interpolate the controller-provided `pageQuery` (`?back=<encoded>` or `""`) or `backQuery` (`&back=<encoded>` or `""`) into a literal link expression (`@{|...${backQuery}#...|}`), so no template re-encodes a value already encoded and a request without a valid origin leaves the existing URLs unchanged. `OriginRules.suffix` uses the same `UriComponentsBuilder` encoding as `ListingRules.url`/`AgentProfileRules.profileUrl` (`/#visits-title` → `/%23visits-title`).

## Global Constraints

- **Scope:** `modules/ndopify-partner-central` only; `ndopify-server`, `ndopify-dto`, `ndopify-web-core`, `ndopify-web`, `ndopify-esignature`, `ndopify-cli`, `DESIGN.md`, `docs/references/design/` and the already-approved prototype are untouched (SOC-1, SOC-4, YAGNI-1, BIND-1).
- **One place per concern:** origin validation, URL encoding and the short labels live once in `OriginRules`; entry-link URL building stays in the view/controller that already builds it; page back resolution stays in the page's controller; no new bean, configuration flag, DTO or dependency (SOC-1, DRY-1, KISS-1, KISS-5).
- **Same-origin validation (SEC-1, SEC-2):** accept only the two origin shapes — the Espace agent home with no query and an optional `#section` anchor, or `/mandates/<numeric id>` with an optional query/fragment — after rejecting blank values, control characters, `:`, `\` and `//`; any other value is dropped so no off-site or script URL is rendered. Build every URL from the validated value, encoded for the query/attribute sink.
- **Port, don't redesign (DS-1, DS-2, DS-5, DS-9):** labels and destinations are the approved prototype's — « ← Accueil », « ← Mandat », « ← Offres reçues »; no new component, variant, token, CSS or JavaScript; the same `.back-link` / `[data-back-link]` link.
- **No-JavaScript baseline (WEB-1, WEB-2, WEB-3, WEB-5):** every page is server-rendered, real anchors and real form posts; the origin travels in the URL, never in a script; all visible copy stays French.
- **Accessibility (A11Y-1, A11Y-2, A11Y-3, A11Y-4, A11Y-6):** the top back link stays a real anchor with its text label and existing 44 px target/focus ring; confirmation and form controls keep their existing names and order.
- **No data or tenancy change (TEN-2, PRIV-2, PRIV-19):** no new read, field or store; fixtures stay synthetic.
- **Docs ship with the code (DOC-2, DOC-3):** update the template comments and controller/view KDocs that describe the top back link or the URLs being built; no `AGENTS.md` edit.
- **Tests (TDD-1, TDD-2, TDD-4, TDD-8):** every criterion is pinned by a controller/template/view test named `AC<n> - …`, using `kotlin.test` assertions, `mockito-kotlin` mocks and `MockMvc`; existing no-origin URLs and #754/#756 behaviour stay pinned.
- **Verification:** while editing `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`; final `mvn -pl modules/ndopify-partner-central -am verify` (ktlint + full suite including `page-scripts.test.mjs` + JaCoCo gate; no MySQL or server needed).

## Review Focus

1. **An origin value becomes an open redirect or script link.** The `back` parameter is client-supplied: `OriginRules.of` must reject `https://…`, `javascript:…`, `//host`, backslashes, control characters, `/listings/501`, `/mandates/abc` and a home path with a query; every controller/template falls back to its own default instead of rendering the value (AC7). Pin: `OriginRulesTest` and the AC7 controller/template tests on all three pages.
2. **An entry link misses the origin.** Check every entry from the home (*Visites* cards through `VisitCards.visitUrl`; *Offres* Reçues/Envoyées through `HomeOfferViews`) and from a mandate page (search match visit and offer line, listing proposal visit and received-offer card + *Ouvrir et transmettre*, closed listing's *Offres reçues* rows, under-offer and closed-deal links). A missing one leaves that path stuck on the fixed default (AC1–AC3). Pin: the AC1–AC3 view/template tests.
3. **The origin resets after acting.** In-page confirmations (`?close=…`, `?send=1`, `?forward=1`, `?withdraw=1`, `?close=1`, `?fall-through=1`, `?delete=1`), their *Retour* links, self-navigation after validation errors, form action URLs and POST redirects must all carry the validated origin; #756's confirmed-visit landing on `/mandates/{mandateId}`, the home `from=home` confirmation and draft deletion to the mandate stay unchanged (AC4–AC6). Pin: the AC4–AC6 controller/template tests.
4. **Labels, anchors and defaults drift from the approved prototype.** Home origin labels are « ← Accueil » and destinations `/#visits-title` (visit) or `/#home-offers-title` (offer / received); mandate origin labels are « ← Mandat » (visit / offer) and « ← Offres reçues » (received), with `#matches-title` on a search, `#proposals-title` on a listing, `#offers-title` on a closed listing's received list and no anchor for a closed-deal offer link; no-origin defaults are visit → `/#visits-title`, offer → `/mandates/{offer.mandateId}#matches-title`, received → `/mandates/{id}#offers-title`. Pin: exact text/href assertions in the AC1–AC3/AC7 tests.
5. **Encoding or existing URLs regress.** A `back` carrying `#` or `?` must be encoded once (`%23`, existing query kept); a request with no valid origin must keep today's URLs exactly (many existing tests stay green), and production's existing guards stay — unknown/denied offer renders no top back link, locked/unknown received-offer views keep no top back link, the visit locked view keeps its top back link. Pin: `OriginRulesTest`, the kept existing assertions and the new fallback tests.

---

### Task 1: Add the shared origin rules and their tests (AC7)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Create: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/common/OriginRules.kt`
- Create: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/common/OriginRulesTest.kt`

**Interfaces:**
- Produces: `OriginRules.Kind { HOME, MANDATE }`, `OriginRules.Origin(kind, url)`, `HOME_VISITS = "/#visits-title"`, `HOME_OFFERS = "/#home-offers-title"`, `ACCUEIL = "← Accueil"`, `MANDAT = "← Mandat"`, `OFFRES_RECUES = "← Offres reçues"`, `of(value: String?): Origin?`, `mandate(id: Long, anchor: String? = null): String`, `withBack(url: String, back: String?): String`, `suffix(back: String?, separator: Char): String`.

- [ ] **Step 1: Write the failing `OriginRulesTest`**

Cover:
- `AC7 - only the Espace agent home and a numeric mandate page are valid origins`: `of("/")`, `of("/#visits-title")`, `of("/#home-offers-title")` are HOME; `of("/mandates/204")`, `of("/mandates/204#matches-title")`, `of("/mandates/203#proposals-title")`, `of("/mandates/314#offers-title")`, `of("/mandates/203?listing=published#proposals-title")` are MANDATE; `of(null)`, `of("")`, `of(" ")`, `of("https://evil.example/x")`, `of("javascript:alert(1)")`, `of("//evil.example/x")`, `of("/\\evil")`, `of("/listings/501")`, `of("/mandates/abc")`, `of("/mandates/204/../x")`, `of("/?x=1")`, `of("/mandates/204#bad fragment")` and a control character are null.
- `withBack keeps an existing query and fragment`: `withBack("/offers/8002", "/#home-offers-title") == "/offers/8002?back=/%23home-offers-title"`; `withBack("/offers/8002?outcome=sent", "/mandates/204#matches-title") == "/offers/8002?outcome=sent&back=/mandates/204%23matches-title"`; `withBack("/visits/7001?close=refuse#close-title-refuse", "/#visits-title") == "/visits/7001?close=refuse&back=/%23visits-title#close-title-refuse"`; `withBack("/offers/8002", null) == "/offers/8002"`.
- `suffix encodes the origin for templates`: `suffix("/mandates/204#matches-title", '?') == "?back=/mandates/204%23matches-title"`, `suffix("/mandates/204#matches-title", '&') == "&back=/mandates/204%23matches-title"`, `suffix(null, '?') == ""`.
- `mandate builds the mandate URL with its anchor`: `mandate(204, "matches-title") == "/mandates/204#matches-title"`, `mandate(314) == "/mandates/314"`.

- [ ] **Step 2: Run the test to verify it fails**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OriginRulesTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: compilation failure (class missing).

- [ ] **Step 3: Implement `OriginRules.kt`**

```kotlin
package com.wutsi.ndopify.npc.ui.common

import org.springframework.web.util.UriComponentsBuilder

/**
 * The origin of a visit, offer or received-offer page (#765): the Espace agent home or a mandate page, carried as
 * the same-origin `back` path of the `listing.html` / `agent.html` convention. Only those two shapes are accepted;
 * anything else is dropped so a hand-edited value can never become an open redirect, a script link or a link to an
 * unrelated page. [withBack] and [suffix] encode the origin the same way [ListingRules.url] encodes a listing's back.
 */
object OriginRules {
    enum class Kind { HOME, MANDATE }
    data class Origin(val kind: Kind, val url: String)

    const val HOME_VISITS = "/#visits-title"
    const val HOME_OFFERS = "/#home-offers-title"
    const val ACCUEIL = "← Accueil"
    const val MANDAT = "← Mandat"
    const val OFFRES_RECUES = "← Offres reçues"

    private val MANDATE_PATH = Regex("^/mandates/\\d+$")
    private val FRAGMENT = Regex("^[A-Za-z0-9_-]+$")
    private val QUERY = Regex("^[A-Za-z0-9._~!$&'()*+,;=@/?%-]*$")

    fun of(value: String?): Origin? {
        val raw = value?.takeIf { it.isNotBlank() } ?: return null
        if (raw.any { it.code < 0x20 || it.code == 0x7F }) return null
        if (!raw.startsWith("/") || raw.startsWith("//") || ':' in raw || '\\' in raw) return null
        val hash = raw.indexOf('#')
        val beforeHash = if (hash >= 0) raw.substring(0, hash) else raw
        val fragment = if (hash >= 0) raw.substring(hash + 1) else null
        if (fragment != null && !FRAGMENT.matches(fragment)) return null
        val mark = beforeHash.indexOf('?')
        val path = if (mark >= 0) beforeHash.substring(0, mark) else beforeHash
        val query = if (mark >= 0) beforeHash.substring(mark + 1) else null
        if (query != null && !QUERY.matches(query)) return null
        return when {
            path == "/" -> if (query == null) Origin(Kind.HOME, raw) else null
            MANDATE_PATH.matches(path) -> Origin(Kind.MANDATE, raw)
            else -> null
        }
    }

    fun mandate(id: Long, anchor: String? = null): String =
        "/mandates/$id" + (anchor?.let { "#$it" } ?: "")

    fun withBack(url: String, back: String?): String {
        if (back == null) return url
        val hash = url.indexOf('#')
        val base = if (hash >= 0) url.substring(0, hash) else url
        val fragment = if (hash >= 0) url.substring(hash) else ""
        val separator = if (base.contains('?')) '&' else '?'
        return base + suffix(back, separator) + fragment
    }

    fun suffix(back: String?, separator: Char): String =
        back?.let {
            val pair = UriComponentsBuilder.fromPath("/")
                .queryParam("back", it)
                .build()
                .encode()
                .toUriString()
                .substringAfter("?")
            "$separator$pair"
        }.orEmpty()
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OriginRulesTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/common/OriginRules.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/common/OriginRulesTest.kt
git commit -m "feat(npc): add the shared origin rules for back links" -m "Refs #765"
```

---

### Task 2: Carry the origin from visit cards and make `VisitCardView` expose its visit URL (AC1)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardView.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCards.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-card.html`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-detail.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Consumes: `VisitCards.of(..., back = ...)` already passed by `HomeController` (`"/#visits-title"`), `MandateController` (`"/mandates/${mandate.id}#matches-title"`) and `ListingViews.clients` (its `back` parameter is `"/mandates/${listing.mandateId}#proposals-title"`).
- Produces: `VisitCardView.visitUrl: String` = `OriginRules.withBack("/visits/${visit.id}", back)` (default `/visits/${id}` when no back); `visit-card.html` and `visit-detail.html` anchors use `th:href="${v.visitUrl}"`; `ListingViews.clients` passes `back = back` to `VisitCards.of`.

- [ ] **Step 1: Write the failing assertions**

In `VisitCardsTest`, add `AC1 - a visit card's link returns to its origin`:

```kotlin
@Test
fun `AC1 - a visit card's link returns to its origin`() {
    val cards = VisitCards.of(
        listOf(VisitFixtures.summary(requested())),
        emptyMap(),
        emptyMap(),
        LOCATIONS,
        NOW,
        TENANT,
        VisitFixtures.FORMATTER,
        back = "/mandates/204#matches-title",
    )
    assertEquals("/visits/7001?back=/mandates/204%23matches-title", cards.requested.single().visitUrl)
    assertEquals(
        "/visits/7001?back=/%23visits-title",
        VisitCards.of(
            listOf(VisitFixtures.summary(requested())), emptyMap(), emptyMap(), LOCATIONS, NOW, TENANT,
            VisitFixtures.FORMATTER, back = "/#visits-title",
        ).requested.single().visitUrl,
    )
    assertEquals(
        "/visits/7001",
        VisitCards.of(listOf(VisitFixtures.summary(requested())), emptyMap(), emptyMap(), LOCATIONS, NOW, TENANT,
            VisitFixtures.FORMATTER).requested.single().visitUrl,
    )
}
```

Update the existing home visit-link assertions in `HomeTemplateTest` (e.g. lines asserting `"/visits/7001"`, `"/visits/7002"`, `"/visits/7003"`) to `/visits/<id>?back=/%23visits-title`. In `MandateTemplateTest`, update the search match visit links (`data-visit-title` / `data-visit-link`, e.g. `"/visits/7001"`) to `/visits/7001?back=/mandates/201%23matches-title` and the listing-proposal visit links to `/visits/7001?back=/mandates/201%23proposals-title`; add one `AC1 - a mandate visit link returns to its mandate` assertion on the `[data-proposal-visit] a.match-fragment__title` anchor.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitCardsTest,HomeTemplateTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: `visitUrl` does not compile / the href assertions fail with the old `/visits/<id>` URLs.

- [ ] **Step 3: Add `visitUrl` and use it in the two visit fragments**

In `VisitCardView`, add near `id`:

```kotlin
/** `/visits/{id}` with the encoded origin the agent came from (`?back=...`), or `/visits/{id}` without one. */
val visitUrl: String = "/visits/$id",
```

In `VisitCards.of`, compute `val visitUrl = OriginRules.withBack("/visits/${visit.id}", back)` and set `visitUrl = visitUrl` in the requested, upcoming and `endedCard(...)` `VisitCardView` constructions (pass `back` into `endedCard` as it already does). Update the class KDoc to say the card's page link carries the origin. In `ListingViews.clients`, pass `back = back` to its `VisitCards.of(...)` call so a listing proposal's visit card carries `#proposals-title`.

In `templates/fragments/visit-card.html`, replace both `th:href="@{/visits/{id}(id=${v.id})}"` anchors (in `visitCard` and `requestedVisitCard`) with `th:href="${v.visitUrl}"`. In `templates/fragments/visit-detail.html`, replace both `th:href="@{/visits/{id}(id=${v.id})}"` anchors (title and *Confirmer la visite*) with `th:href="${v.visitUrl}"`; update the fragment comment (`v.visitUrl` carries the origin).

- [ ] **Step 4: Run the tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitCardsTest,HomeTemplateTest,MandateTemplateTest,ListingViewsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS; update any other exact `/visits/` assertion in those test classes to the encoded `back` URL it now renders (no-origin `VisitCards` calls stay `/visits/<id>`).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardView.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCards.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/listing/ListingViews.kt \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-card.html \
  modules/ndopify-partner-central/src/main/resources/templates/fragments/visit-detail.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCardsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): carry the origin on visit links" -m "Refs #765"
```

---

### Task 3: Carry the origin on offer and received-offer entry links from the home and the mandate page (AC2, AC3)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/mandate.html` (closed-deal links)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`

**Interfaces:**
- Produces: `HomeOfferView.href` carries `OriginRules.HOME_OFFERS`; `MatchOfferViews.byMatch(..., back: String? = null)` builds `OriginRules.withBack("/offers/${offer.id}", back)`; `ReceivedOfferViews.byMatch(...)` builds `OriginRules.withBack("/mandates/$listingMandateId/offers-received/$offerId", OriginRules.mandate(listingMandateId, "proposals-title"))`; `ReceivedOfferViews.section(...)` builds its row href with `OriginRules.mandate(listingMandate.id, "offers-title")`; `MandateViews.underOffer` builds its href with `OriginRules.mandate(mandate.id, if (listing) "proposals-title" else "matches-title")`; closed-deal links in `mandate.html` append `?back=/mandates/${m.id}`.

- [ ] **Step 1: Write the failing tests**

Add/update view assertions:
- `HomeOfferViewsTest`: `AC2 - the home's sent offer card returns to the home's Offres section` expects `/offers/8100?back=/%23home-offers-title` (and the missing-listing fallback `/offers/8111?back=/%23home-offers-title`); `AC3 - the home's received offer card returns to the home's Offres section` expects `/mandates/302/offers-received/8110?back=/%23home-offers-title` (update the existing exact href assertions on lines asserting `/offers/8100`, `/mandates/302/offers-received/8110`, `/offers/8111`, `/offers/8002`, `/mandates/302/offers-received/8070`, `/offers/8071`).
- `MatchOfferViewsTest`: `AC2 - a match's offer line returns to its mandate` calls `MatchOfferViews.byMatch(offers, formatter, back = "/mandates/204#matches-title")` and expects `/offers/8001?back=/mandates/204%23matches-title`; the existing calls without `back` stay `/offers/8001`.
- `ReceivedOfferViewsTest`: `AC3 - a received-offer card returns to its listing mandate` expects `card.href == "/mandates/203/offers-received/8010?back=/mandates/203%23proposals-title"` for `byMatch`; `AC3 - a closed listing's received-offer row returns to its offers list` expects `closed.href == "/mandates/203/offers-received/8009?back=/mandates/203%23offers-title"` for `section`.
- `MandateViewsTest` / `MandateTemplateTest`: `AC2 - a mandate offer link returns to the mandate` expects the search offer line `/offers/8002?back=/mandates/201%23matches-title`; `AC3 - a listing's received-offer link returns to the mandate` expects the proposal offer card and *Ouvrir et transmettre* `/mandates/201/offers-received/8010?back=/mandates/201%23proposals-title` and the under-offer notice `/offers/8010?back=/mandates/201%23matches-title` or `/mandates/201/offers-received/8010?back=/mandates/201%23proposals-title` as the case is; closed-deal links (`data-closed-offer-link`) expect `?back=/mandates/<id>`.
- `HomeTemplateTest`: assert the home *Offres* card links carry `?back=/%23home-offers-title` (both *Reçues* and *Envoyées* cards).

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeOfferViewsTest,MatchOfferViewsTest,ReceivedOfferViewsTest,MandateViewsTest,HomeTemplateTest,MandateTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: the new/updated href assertions FAIL with the old URLs.

- [ ] **Step 3: Implement the entry-link origins**

- In `HomeOfferViews.receivedCard` and `sentCard`, wrap each href with `OriginRules.withBack(href, OriginRules.HOME_OFFERS)` (both the received `/mandates/.../offers-received/...` and fallback `/offers/...`, and the sent `/offers/...`).
- In `MatchOfferViews.byMatch(offers, formatter, reoffer = true, back: String? = null)`, build `href = OriginRules.withBack("/offers/${offer.id}", back)`. In `MandateController` where `matchOffers` is built, pass `back = OriginRules.mandate(mandate.id, "matches-title")`.
- In `ReceivedOfferViews.url(listingMandateId, offerId)`, return `OriginRules.withBack("/mandates/$listingMandateId/offers-received/$offerId", OriginRules.mandate(listingMandateId, "proposals-title"))` for `byMatch`; for `section`'s rows use a helper that applies `OriginRules.mandate(listingMandate.id, "offers-title")` (a separate private `url(listingMandateId, offerId, anchor)` or build the two call sites; keep one helper so the path and encoding are not duplicated).
- In `MandateViews.underOffer`, wrap the href:
  ```kotlin
  val listing = mandate.mandateType == MandateType.LISTING
  val href = OriginRules.withBack(
      if (listing) "/mandates/${mandate.id}/offers-received/${acceptedOffer.id}"
      else "/offers/${acceptedOffer.id}",
      OriginRules.mandate(mandate.id, if (listing) "proposals-title" else "matches-title"),
  )
  ```
- In `templates/mandate.html`, append `?back=/mandates/${m.id}` to the two closed-deal offer anchors (`th:href="@{|/mandates/${m.id}/offers-received/${m.dealOfferId}?back=/mandates/${m.id}|}"` and `th:href="@{|/offers/${m.dealOfferId}?back=/mandates/${m.id}|}"`).
- Update the KDoc of `HomeOfferViews`, `MatchOfferViews`, `ReceivedOfferViews`, `MandateViews.underOffer` and the `mandate.html` template comment to state that the links carry the origin.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='HomeOfferViewsTest,MatchOfferViewsTest,ReceivedOfferViewsTest,MandateViewsTest,HomeTemplateTest,MandateTemplateTest,ListingViewsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS; update every remaining exact href assertion in those classes that now carries `back` (never drop the origin from an expected value).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViews.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferViews.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViews.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViews.kt \
  modules/ndopify-partner-central/src/main/resources/templates/mandate.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/HomeOfferViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/MatchOfferViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateViewsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt
git commit -m "feat(npc): carry the origin on offer and received-offer links" -m "Refs #765"
```

---

### Task 4: Make the visit page return to its origin and keep it while acting (AC1, AC4, AC7)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitController.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitViews.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/visit.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitViewsTest.kt`

**Interfaces:**
- Consumes: `back` request parameter on `GET /visits/{id}` and all visit POST actions (`schedule`, `cancel`, `check-in`, `no-show`, `check-out`), `OriginRules`.
- Produces: model attributes `back` (effective href), `backLabel` (« ← Accueil » or « ← Mandat »), `pageQuery` (`?back=…` or `""`), `backQuery` (`&back=…` or `""`); `visit.html` top link `[data-back-link]`, close/open links, *Retour* links and form actions carry them; POST redirects keep `back`; `VisitViews.of(..., visitUrl)` uses the origin-preserving URL for the listing-agent profile link.

- [ ] **Step 1: Write the failing tests**

In `VisitControllerTest`, add:
- `AC1 - the visit page opened from a mandate returns to that mandate`: `get("/visits/7001").param("back", "/mandates/204#matches-title")` → model `back == "/mandates/204#matches-title"`, `backLabel == "← Mandat"`.
- `AC1 - the visit page opened from the home returns to the home visits section`: `get("/visits/7001").param("back", "/#visits-title")` → `back == "/#visits-title"`, `backLabel == "← Accueil"`; without `back` → `/#visits-title`, `← Accueil`.
- `AC7 - an invalid visit origin falls back to the home visits section`: off-site, `javascript:…`, `//evil`, `/listings/501`, `/mandates/abc` all give `/#visits-title`, `← Accueil`.
- `AC4 - the visit actions keep the origin they were opened from`: post each of cancel (requested and confirmed), check-in, no-show and check-out with `.param("back", "/mandates/204#matches-title")`, asserting the `redirectedUrl` is `/visits/7001?back=/mandates/204%23matches-title` and the outcome is unchanged; post a failed schedule (`/visits/7001/schedule` with a stale/invalid slot) with the same `back`, asserting the redirect is `/visits/7001?back=/mandates/204%23matches-title` with `invalid-slot`; keep the #756 success test asserting `/mandates/204` with no `back`, and the `from=home` test asserting `/#visits-title`.
- `AC4 - the visit page keeps the origin on its close confirmation`: `get("/visits/7001").param("close", "refuse").param("back", "/mandates/204#matches-title")` asserts model `back`/`backLabel` still the mandate origin.

In `VisitTemplateTest`, add:
- `AC1 - the visit page's top back link returns to its mandate origin` (and the existing home AC1 test stays): `get("/visits/7001").param("back", "/mandates/204#matches-title")` → `.back-link a` href `/mandates/204#matches-title`, text `← Mandat`; home origin `/ #visits-title`, text `← Accueil`.
- `AC4 - the visit page's confirmations and actions keep the origin`: with `back=/mandates/204#matches-title`, assert `[data-close-open=refuse]` href `/visits/7001?close=refuse&back=/mandates/204%23matches-title#close-title-refuse`, `[data-close-form=refuse]` action `/visits/7001/cancel?back=/mandates/204%23matches-title`, `[data-close-back]` href `/visits/7001?back=/mandates/204%23matches-title`, schedule form action `/visits/7001/schedule?back=/mandates/204%23matches-title`, and check-in/no-show/check-out forms and `?close=` links likewise; also the listing-agent profile link keeps `/visits/7001?back=/mandates/204%23matches-title` in its `back` parameter when a co-brokerage agent is present.
- `AC7 - an invalid visit origin renders the home default`: for `back=https://evil.example/x`, `javascript:alert(1)`, `//evil`, `/listings/501`, `/mandates/abc`, the top link href is `/#visits-title` and text `← Accueil`; no off-site or script value appears in the link.

In `VisitViewsTest`, add `AC4 - the listing agent profile returns to the visit page with its origin` (passing `visitUrl = "/visits/7001?back=/mandates/204%23matches-title"` → `agent.profileUrl` ends with `back=%2Fvisits%2F7001%3Fback%3D%2Fmandates%2F204%2523matches-title` or assert the decoded `back` query parameter equals `/visits/7001?back=/mandates/204#matches-title`); the existing default test stays.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitControllerTest,VisitTemplateTest,VisitViewsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: new tests FAIL on the missing model attributes/parameters; existing no-origin tests still pass.

- [ ] **Step 3: Implement the visit page origin**

In `VisitController`:
- `show` takes `@RequestParam(required = false) back: String?`. At the top (before the locked returns), resolve:
  ```kotlin
  val origin = OriginRules.of(back)
  val backUrl = origin?.url ?: OriginRules.HOME_VISITS
  val backLabel = if (origin?.kind == OriginRules.Kind.MANDATE) OriginRules.MANDAT else OriginRules.ACCUEIL
  model.addAttribute("back", backUrl)
  model.addAttribute("backLabel", backLabel)
  model.addAttribute("pageQuery", OriginRules.suffix(origin?.url, '?'))
  model.addAttribute("backQuery", OriginRules.suffix(origin?.url, '&'))
  ```
  Pass `visitUrl = OriginRules.withBack("/visits/$visitId", origin?.url)` into `VisitViews.of` (new optional `visitUrl: String = "/visits/${visit.id}"` in `VisitViews.of`, used in `AgentCardViews.of(it, visitUrl)` instead of `"/visits/${visit.id}"`).
- Each POST (`schedule`, `cancel`, `checkIn`, `noShow`, `checkOut`) takes `@RequestParam(required = false) back: String?` and computes `val origin = OriginRules.of(back)?.url`. Replace `back(id)` with `private fun back(id: Long, back: String? = null) = "redirect:" + OriginRules.withBack("/visits/$id", back)`. Pass the validated `origin` to every early return (`current(...) ?: return back(visitId, origin)`), to `flashed(...)` and to `perform(...)` (add `back: String? = null` or `returnUrl` handling so failures return to `back(id, origin)`); keep `schedule`'s `fromHome` `returnUrl = "redirect:/#visits-title"` and its `successUrl = "redirect:/mandates/${visit.mandateId}"` (no `back`) unchanged, and the `from=home` inline form unchanged.
- Update the controller KDoc: the page's top back link follows the validated `back` origin (home or mandate), and every action returning to the page keeps it; the successful visit-page confirmation of #756 still lands on `/mandates/{mandateId}`.

In `templates/visit.html`:
- Top back link: `<p class="back-link"><a th:href="${back}" data-back-link th:text="${backLabel}">← Accueil</a></p>`.
- Close/open links (`?close=refuse|cancel|no-show|problem`): append `${backQuery}` before the fragment, e.g. `th:href="@{|/visits/${p.id}?close=refuse${backQuery}#close-title-refuse|}"`.
- Every *Retour* (`data-close-back`) link: `th:href="@{|/visits/${p.id}${pageQuery}|}"`.
- Every form action (`schedule`, `cancel`, `check-in`, `no-show`, `check-out`): append `${pageQuery}`, e.g. `th:action="@{|/visits/${p.id}/cancel${pageQuery}|}"`.
- Update the template comment to say the top back link and every self-navigation carry the validated origin, while the successful confirmation still lands on the mandate page.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='VisitControllerTest,VisitTemplateTest,VisitViewsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS; existing no-origin tests remain green (empty `pageQuery`/`backQuery` keeps today's URLs).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitController.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitViews.kt \
  modules/ndopify-partner-central/src/main/resources/templates/visit.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitTemplateTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitViewsTest.kt
git commit -m "feat(npc): make the visit page return to its origin" -m "Refs #765"
```

---

### Task 5: Make the offer page return to its origin and keep it while acting (AC2, AC5, AC7)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`

**Interfaces:**
- Consumes: `back` request parameter on `GET /offers/{id}` and on `POST /offers/{id}/send|forward|withdraw|close|fall-through` (the `?back=` appended to the form action), `OriginRules`.
- Produces: model attributes `back`, `backLabel` (« ← Accueil » or « ← Mandat »), `pageQuery`, `backQuery` on the offer page; the top link renders `[data-back-link]` with the origin; self links and confirmation links carry `${backQuery}`/`${pageQuery}`; POST redirects carry `back` via `OriginRules.withBack`; unknown/denied offers stay without a top back link; delete draft still redirects to `/mandates/{offer.mandateId}#offers-title` unchanged.

- [ ] **Step 1: Write the failing tests**

In `OfferControllerTest`, add:
- `AC2 - the offer page opened from its mandate returns to that mandate`: `get("/offers/8002").param("back", "/mandates/204#matches-title")` → model `back == "/mandates/204#matches-title"`, `backLabel == "← Mandat"`; without `back` → `"/mandates/204#matches-title"`, `← Mandat`.
- `AC2 - the offer page opened from the home returns to the home Offres section`: `get("/offers/8002").param("back", "/#home-offers-title")` → `back == "/#home-offers-title"`, `backLabel == "← Accueil"`.
- `AC7 - an invalid offer origin falls back to the mandate page`: off-site, `javascript:alert(1)`, `//evil`, `/listings/501`, `/mandates/abc` → `back == "/mandates/204#matches-title"`, `← Mandat`; keep the existing unknown/denied tests asserting no top link (`model["back"] == null` or no `back` attr) unchanged.
- `AC5 - the offer actions keep the origin they were opened from`: post each of send, forward, withdraw, close and fall-through with `.param("back", "/#home-offers-title")` (and one mandate-origin case), asserting the success and refusal `redirectedUrl` carries `?back=/%23home-offers-title` (or `&back=...` as the URL builder does) and the outcome/flash is unchanged; for fall-through with a missing reason or a server 400, assert the re-rendered model keeps `back == "/#home-offers-title"`, `backLabel == "← Accueil"`, `pageQuery`, `backQuery`; keep the delete test asserting `redirect:/mandates/204#offers-title` with no back.

In `OfferTemplateTest`, add:
- `AC2 - the offer page's top back link returns to its origin`: home origin renders `← Accueil` + `/ #home-offers-title`; mandate origin renders `← Mandat` + `/mandates/204#matches-title`.
- `AC5 - the offer page's confirmations, links and forms keep the origin`: with `back=/#home-offers-title`, assert top link `/ #home-offers-title`/`← Accueil`; `[data-offer-send]` href `/offers/8002?send=1&back=/%23home-offers-title#send-title`; with `send=1`, `[data-offer-send-form]` action `/offers/8002/send?back=/%23home-offers-title` and its *Retour* href `/offers/8002?back=/%23home-offers-title`; likewise forward, withdraw, close, fall-through, delete confirmation links/actions/Retour; a fall-through validation error re-render keeps the origin; the delete POST action stays `/offers/8002/delete` unchanged.
- `AC7 - an invalid offer origin renders the mandate default`: off-site/script values render `← Mandat` + `/mandates/204#matches-title` and never the malicious value.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferControllerTest,OfferTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: new tests FAIL on missing `back`/label/redirect parameters; existing no-origin tests remain green.

- [ ] **Step 3: Implement the offer page origin**

In `OfferController`:
- `show` takes `@RequestParam(required = false) back: String?` and passes it to `showPage(..., back = back)`. `showPage` takes `back: String? = null`; after loading the offer, add model attributes:
  ```kotlin
  val origin = OriginRules.of(back)
  val backUrl = origin?.url ?: BACK.format(offer.mandateId)
  val backLabel = if (origin?.kind == OriginRules.Kind.HOME) OriginRules.ACCUEIL else OriginRules.MANDAT
  model.addAttribute("back", backUrl)
  model.addAttribute("backLabel", backLabel)
  model.addAttribute("pageQuery", OriginRules.suffix(origin?.url, '?'))
  model.addAttribute("backQuery", OriginRules.suffix(origin?.url, '&'))
  ```
  (Unknown/denied returns before these attributes and the template's `th:if="${offer != null}"` guard stays, so no top back link renders there.)
- `forward`, `send`, `withdraw`, `close`, `fallThrough` take `@RequestParam(required = false) back: String?` and build their redirects with `OriginRules.withBack(url, OriginRules.of(back)?.url)`; use one private helper `offerUrl(offerId, outcome, back)` so success/403/404/409/error redirects all keep the valid origin. `fallThrough` passes `back` to its validation re-render `showPage(... back = back)` and its server-400 re-render. `delete` stays unchanged (returns to `/mandates/${offer.mandateId}#offers-title`).
- Update the controller KDoc: the offer page's top back link follows the validated `back` origin (home or the offer's mandate) and every action returning to the page keeps it; unknown/denied views and draft deletion are unchanged.

In `templates/offer/show.html`:
- Top link: `<a th:href="${back}" data-back-link th:text="${backLabel}">← Mandat</a>` (keep `th:if="${offer != null}"`).
- Confirmation/open links append `${backQuery}` before their fragment: `?send=1`, `?forward=1`, `?delete=1`, `?withdraw=1`, `?close=1`, `?fall-through=1`.
- Every `Retour` link (`/offers/{id}`) appends `${pageQuery}`; every form action for send/forward/withdraw/close/fall-through appends `${pageQuery}` (the delete form action stays `/offers/{id}/delete` unchanged); leave the other mandate/listing links in the page unchanged.
- Update the template comment (`"back"` = the origin, `"backLabel"` its label, `pageQuery`/`backQuery` keep it on the page's own links).

- [ ] **Step 4: Run the tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='OfferControllerTest,OfferTemplateTest,OfferFormTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS; update any exact off-page or no-origin assertions only where the new origin is expected.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt \
  modules/ndopify-partner-central/src/main/resources/templates/offer/show.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt
git commit -m "feat(npc): make the offer page return to its origin" -m "Refs #765"
```

---

### Task 6: Make the received-offer page return to its origin and keep it on transmit (AC3, AC6, AC7)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt`
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferControllerTest.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`

**Interfaces:**
- Consumes: `back` request parameter on `GET /mandates/{id}/offers-received/{offerId}` and on `POST .../transmit`, `OriginRules`.
- Produces: model attributes `back` (origin URL or `BACK.format(mandate.id)`), `backLabel` (« ← Accueil » for a home origin, « ← Offres reçues » otherwise), `pageQuery`, `backQuery`; top link `[data-back-link]` renders the origin; transmit form action appends `${pageQuery}`; transmit redirects keep `back`; locked/unknown/unavailable views keep no top back link as today.

- [ ] **Step 1: Write the failing tests**

In `ReceivedOfferControllerTest`, add:
- `AC3 - the received-offer page opened from its listing mandate returns to that mandate`: `get("/mandates/203/offers-received/8002").param("back", "/mandates/203#proposals-title")` → model `back == "/mandates/203#proposals-title"`, `backLabel == "← Offres reçues"`; without `back` → `"/mandates/203#offers-title"`, `← Offres reçues`.
- `AC3 - the received-offer page opened from the home returns to the home Offres section`: `.param("back", "/#home-offers-title")` → `back == "/#home-offers-title"`, `backLabel == "← Accueil"`.
- `AC7 - an invalid received-offer origin falls back to the listing mandate`: off-site, `javascript:…`, `//evil`, `/listings/501`, `/mandates/abc` → `"/mandates/203#offers-title"`, `← Offres reçues`.
- `AC6 - transmitting the offer keeps the origin it was opened from`: post `/mandates/203/offers-received/8002/transmit` with `version=4` and `back=/#home-offers-title`, asserting `redirectedUrl` starts `/mandates/203/offers-received/8002?outcome=transmitted` and carries the encoded `back`; repeat for a refused transmit (`changed`) and a server failure (`error`), asserting the same origin is kept; the existing no-origin transmit test stays `/mandates/203/offers-received/8002?outcome=transmitted`.

In `ReceivedOfferTemplateTest`, add:
- `AC3 - the received-offer page's top back link returns to its origin`: home origin `← Accueil` + `/ #home-offers-title`; mandate origin `← Offres reçues` + `/mandates/203#proposals-title`.
- `AC6 - the received-offer transmit form keeps the origin`: with `back=/ #home-offers-title`, `[data-received-transmit]` action is `/mandates/203/offers-received/8002/transmit?back=/%23home-offers-title` and top link stays home; after `outcome=transmitted&back=/%23home-offers-title` the top link still reads `← Accueil` / `/ #home-offers-title`.
- `AC7 - an invalid received-offer origin renders the mandate default`: off-site/script values render `← Offres reçues` + `/mandates/203#offers-title` and never the malicious value; the locked/unknown/unavailable views keep no top link.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ReceivedOfferControllerTest,ReceivedOfferTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: new tests FAIL on missing `backLabel`/redirect parameters; existing tests remain green.

- [ ] **Step 3: Implement the received-offer origin**

In `ReceivedOfferController`:
- `show` and `showPage` take `@RequestParam(required = false) back: String?`; compute `val origin = OriginRules.of(back)`, `val backUrl = origin?.url ?: BACK.format(mandate.id)` (after `mandate` is loaded), `val backLabel = if (origin?.kind == OriginRules.Kind.HOME) OriginRules.ACCUEIL else OriginRules.OFFRES_RECUES`, `pageQuery = OriginRules.suffix(origin?.url, '?')`, `backQuery = OriginRules.suffix(origin?.url, '&')`, and add them to the model (before `return VIEW`; denied/unknown/unavailable keep their existing model and the template's `th:if="${received != null}"` guard stays).
- `transmit` takes `@RequestParam(required = false) back: String?`; change `back(mandateId, offerId, outcome)` to accept the validated origin URL and return `"redirect:" + OriginRules.withBack("/mandates/$mandateId/offers-received/$offerId" + (outcome?.let { "?outcome=$it" } ?: ""), originUrl)`; every success/403/404/409/error redirect uses it. Update the controller KDoc.

In `templates/offer/received.html`:
- Top link: `<a th:href="${back}" data-back-link th:text="${backLabel}">← Offres reçues</a>` (keep `th:if="${received != null}"`).
- Transmit form action: `th:action="@{|/mandates/${listingMandateId}/offers-received/${received.id}/transmit${pageQuery}|}"`.
- Update the template comment.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='ReceivedOfferControllerTest,ReceivedOfferTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS; existing no-origin tests remain green.

- [ ] **Step 5: Full verification and commit**

Run: `mvn -pl modules/ndopify-partner-central -am verify`
Expected: BUILD SUCCESS (ktlint, every test including page-script tests, JaCoCo gate).

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferController.kt \
  modules/ndopify-partner-central/src/main/resources/templates/offer/received.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt
git commit -m "feat(npc): make the received-offer page return to its origin" -m "Refs #765"
```

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), and these criteria are server-rendered links,
redirects and validation logic that `ndopify-partner-central`'s controller/template/view tests decide; no TEST
configuration, gateway, data or cross-component flow can change them. Every criterion is therefore `covered` and has
tests named after its `AC<n>` label; a person needs no manual check on TEST.

```yaml
- ac: AC1
  type: covered
  title: The visit page's top back link returns to its origin
  note: VisitControllerTest, VisitTemplateTest, VisitCardsTest, HomeTemplateTest and MandateTemplateTest render the page and both entry links through the controllers/templates and assert the exact label, encoded origin href, mandate anchors and home fallback; TEST cannot change that rendering.
- ac: AC2
  type: covered
  title: The offer page's top back link returns to its origin
  note: OfferControllerTest, OfferTemplateTest, HomeOfferViewsTest, HomeTemplateTest, MatchOfferViewsTest and MandateTemplateTest assert the offer page's home/mandate label and destination and every home/mandate offer entry link; the rendered HTML is decided in this module.
- ac: AC3
  type: covered
  title: The received-offer page's top back link returns to its origin
  note: ReceivedOfferControllerTest, ReceivedOfferTemplateTest, ReceivedOfferViewsTest, HomeOfferViewsTest and MandateTemplateTest assert the received-offer page's home/mandate label and destination and every received-offer entry link and CTA; TEST cannot change them.
- ac: AC4
  type: covered
  title: The visit page keeps its origin while acting on it
  note: VisitControllerTest and VisitTemplateTest post/read each confirmation and action with an origin and assert the top link, close links, Retour links, form actions and redirects keep it, while #756's confirmed-visit landing and the home from=home confirmation stay unchanged.
- ac: AC5
  type: covered
  title: The offer page keeps its origin while acting on it
  note: OfferControllerTest and OfferTemplateTest cover every confirmation link, Retour link, form action, success/refusal redirect and fall-through validation re-render with a home or mandate origin, and assert draft deletion still lands on the mandate; no deployed setting affects these links.
- ac: AC6
  type: covered
  title: The received-offer page keeps its origin while acting on it
  note: ReceivedOfferControllerTest and ReceivedOfferTemplateTest assert the transmit form action and the transmitted, changed and error redirects keep the origin and its label, with no-origin behaviour unchanged.
- ac: AC7
  type: covered
  title: No origin or an invalid origin falls back to the page's fixed default
  note: OriginRulesTest pins the two accepted origin shapes and the rejected off-site, script, backslash, control-character and non-origin values; the visit, offer and received-offer controller/template tests pin each page's default label and destination for absent or invalid origins and that no off-site/script href is rendered.
```
