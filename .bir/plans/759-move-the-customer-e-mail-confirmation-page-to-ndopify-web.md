# Move the customer e-mail confirmation page to ndopify-web — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #759 · **Epic:** none · **Blocked by:** none (builds on the merged #678 / #700 and #733)

**Goal:** The customer e-mail confirmation page (`/confirm-mandate`) moves from Partner Central to `ndopify-web`, the server's confirmation e-mail links to `{publicPortalUrl}/confirm-mandate`, and Partner Central's old route, page, CSS, rules and client methods are removed — with all six states, the one-click/fallback token behaviour and the French copy unchanged, and the redo links still opening Partner Central's public wizards.

**Architecture:** `ndopify-server`'s `MandateConfirmationMailet` builds the link from `tenant.publicPortalUrl` (warning instead of sending when absent). `ndopify-web` gains `ui/confirmmandate/ConfirmMandateRules` (the #733 navigation predicate), `ConfirmMandatePages` (request label, amount term/amount and redo URL wording), `ConfirmMandateController` (GET/POST `/confirm-mandate`, public in `SecurityConfiguration`, reading the tenant from the model), the ported template and the approved prototype's CSS (`review.css`, `confirm-mandate.css`, appended to `build-assets.mjs`); `NdMandateClient` gains the confirmation lookup/confirm calls. `ndopify-partner-central` loses the page, its public matcher, its page-scoped CSS, its unused client methods and tests; its public wizards stay unchanged.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, `MockRestServiceServer`, `MockMvc` with jsoup, esbuild CSS bundle, Maven.

**Spec:** [story #759](https://github.com/wutsi/ndopify-mono/issues/759) — its enriched body, acceptance criteria AC1–AC8, assumptions and approved-prototype mapping are the design artifact.

**Approved prototype (approved 2026-12-18, on `main`):** [docs/prototype/web/v2/confirm-mandate.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/web/v2/confirm-mandate.html), its [assets/css/confirm-mandate.css](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/web/v2/assets/css/confirm-mandate.css), [assets/css/review.css](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/web/v2/assets/css/review.css), [assets/js/confirm-mandate.js](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/web/v2/assets/js/confirm-mandate.js) (prototype-only switch, never ported) and [README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/web/v2/README.md) (*#759* row and *To review #759*). No PRD. Port its markup and styles into `ndopify-web`'s component and tokens; never edit the prototype.

## File Structure

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateConfirmationMailet.kt` — link base `publicPortalUrl`; KDoc/warning updated.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateConfirmationMailetTest.kt` — AC1 unit tests (publicPortalUrl link, missing URL).
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpointsTest.kt` — AC1 SMTP link assertion and AC8 contract pin.
- `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/client/ndopify/NdMandateClient.kt` — `confirmation(token)`, `confirm(token)`.
- `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/client/ndopify/NdMandateClientTest.kt` — client GET/POST tests.
- `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateRules.kt` — navigation predicate (moved verbatim).
- `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandatePages.kt` — request label, amount term/amount, redo URL.
- `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateController.kt` — public GET/POST `/confirm-mandate`, six-state mapping, 303 redirect.
- `modules/ndopify-web/src/main/resources/templates/confirm-mandate.html` — ported template from the approved prototype.
- `modules/ndopify-web/src/main/assets/css/review.css` — the design system's info list on web tokens (from the prototype).
- `modules/ndopify-web/src/main/assets/css/confirm-mandate.css` — the page styles (from the prototype).
- `modules/ndopify-web/build-assets.mjs` — append `review`, `confirm-mandate` to the CSS bundle order.
- `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/SecurityConfiguration.kt` — permit GET and POST `/confirm-mandate`.
- Tests under `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/`: `ui/confirmmandate/{ConfirmMandateRulesTest,ConfirmMandatePagesTest,ConfirmMandateControllerTest,ConfirmMandateTemplateTest}.kt`, `BundledAssetsTest.kt`, `config/SecurityFilterChainTest.kt`.
- `modules/ndopify-partner-central`: delete `npc/ui/confirmmandate/ConfirmMandateController.kt`, `ConfirmMandateRules.kt`, `templates/confirm-mandate.html`, `test/.../ui/confirmmandate/{ConfirmMandateControllerTest,ConfirmMandateRulesTest,ConfirmMandateTemplateTest}.kt`; modify `config/SecurityConfiguration.kt`, `client/ndopify/NdMandateClient.kt`, `assets/css/partner-central.css`, `test/.../BundledAssetsTest.kt`, `test/.../config/SecurityConfigurationTest.kt`, `test/.../client/ndopify/NdMandateClientTest.kt`.

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | Task 1 `MandateConfirmationMailetTest` (`AC1 - …`), `MandateConfirmationEndpointsTest` (`AC1 - …`) |
| AC2 | Task 2 `ConfirmMandateRulesTest` (`AC2 - …`), Task 3 `ConfirmMandateControllerTest` (`AC2 - …`), Task 4 `ConfirmMandateTemplateTest` (`AC2 - …`), `SecurityFilterChainTest` (`AC2 - …`) |
| AC3 | Task 2 `ConfirmMandateRulesTest` (`AC3 - …`), Task 3 `ConfirmMandateControllerTest` (`AC3 - …`), Task 4 `ConfirmMandateTemplateTest` (`AC3 - …`) |
| AC4 | Task 2 `ConfirmMandatePagesTest` (`AC4 - …`), Task 3 `ConfirmMandateControllerTest` (`AC4 - …`), Task 4 `ConfirmMandateTemplateTest` (`AC4 - …`) |
| AC5 | Task 2 `ConfirmMandatePagesTest` (`AC5 - …`), Task 3 `ConfirmMandateControllerTest` (`AC5 - …`), Task 4 `ConfirmMandateTemplateTest` (`AC5 - …`) |
| AC6 | Task 4 `ConfirmMandateTemplateTest` (`AC6 - …`), `BundledAssetsTest` (`AC6 - …`) |
| AC7 | Task 5 `SecurityConfigurationTest` (`AC7 - …`), `BundledAssetsTest` (`AC7 - …`) |
| AC8 | Task 1 `MandateConfirmationEndpointsTest` (`AC8 - …`), existing confirmation endpoint tests kept green |

## Global Constraints

- **Modules:** `modules/ndopify-server`, `modules/ndopify-web`, `modules/ndopify-partner-central` only; `ndopify-dto`, `ndopify-web-core`, `ndopify-esignature`, `ndopify-cli`, `DESIGN.md`, `docs/references/design/`, `.agents/project-profile.yaml` and `AGENTS.md` are untouched. `docs/prototype/partner-central/confirm-mandate.html` and `docs/prototype/server/mail/mandate-confirm.html` stay untouched as historical records; the new web prototype is already on `main` — port it, never edit it (SOC-1, SOC-4, KISS-1, YAGNI-1, BIND-1).
- **Server (AC1, AC8):** build `confirm_url` from `tenant.publicPortalUrl` (trimmed, trailing `/` removed); a missing or blank URL sends no e-mail and logs a warning naming tenant id and mandate id, never the token or address; the MJML template, French subject/body copy, DTOs, endpoints, error codes and 72-hour window are unchanged (SEC-4, PRIV-2, PRIV-13, TEN-2, API-3, OPS-18).
- **ndopify-web route and tenancy:** `SecurityConfiguration` permits only `GET` and `POST /confirm-mandate` (every other path stays denied); the tenant comes from `TenantAdvice` in the model, never a `@ModelAttribute` request parameter; no sign-in is required; the token is never logged and only rendered in the form's hidden field/page URL (WEB-1, WEB-2, WEB-3, SEC-4, TEN-2, PRIV-2).
- **Behaviour moved, not changed (AC2–AC5):** `ConfirmMandateRules.isUserNavigation` keeps the #733 rule (GET, `Sec-Fetch-Mode: navigate` case-insensitive, no `prefetch`/`prerender` `Purpose`/`Sec-Purpose`); a navigation consumes the token once and answers `303 See Other` to `/confirm-mandate?done=1`; non-navigation requests (HEAD, headerless, non-`navigate`, prefetch/prerender) render the ready recap and never call confirm; `done=1` makes no server call; blank token renders invalid with no call; the error-code mapping and French copy are exactly the current page's; the redo link uses `PartnerCentralUrls.of`: `LISTING` lookup → `/offer-property`, `SEARCH`, unknown type or failed confirm → `/find-property`, omitted without `partnerCentralUrl`; *Retour à l'accueil* is `/` (SOC-1, DRY-1, DRY-4, KISS-1, YAGNI-1).
- **Design port (AC6):** port the approved prototype's markup and styles onto existing `ndopify-web` tokens/components (`--color-*`, `--space-*`, `--radius-full`, `--focus-ring`, `.confirmation`, `.alert`, `.notice`, `.btn-primary`, `.btn-outline`, `.review`); no new token, hex, font-size or spacing value; no new JS bundle entry (the prototype's `confirm-mandate.js` is prototype-only); actions full width stacked below 640 px, horizontal above; 44 px targets and visible focus; alert titles body size; no horizontal scroll at 390 px; parser-level `<!--/* … */-->` comments only; works with JavaScript disabled (DS-1, DS-2, DS-5, DS-9, A11Y-1, A11Y-4, WEB-1, WEB-2, WEB-5, DOC-4).
- **Partner Central removal (AC7):** delete the confirmation controller/rules/template/tests, the page-scoped CSS block, the `confirm-mandate` public matcher, the unused `NdMandateClient.confirmation`/`confirm` methods and their tests; add no redirect; `/find-property` and `/offer-property` stay public and unchanged (YAGNI-1, DOC-3, KISS-5).
- **Tests and docs:** every behaviour starts as a failing test named with its `AC<n>`, using `kotlin.test` and mockito-kotlin; server endpoint tests use `TestRestTemplate`/MySQL; KDocs and template comments ship with the change (TDD-1, TDD-2, TDD-3, TDD-8, DOC-2, DOC-3, DOC-6).
- **Verification:** fast loop with `mvn -Pfast -pl modules/<module> -am test -Dtest='<classes>' -Dsurefire.failIfNoSpecifiedTests=false`; final per module `mvn -pl modules/ndopify-server -am verify` (needs local MySQL and SMTP `localhost:1025`), `mvn -pl modules/ndopify-web -am verify` (builds CSS/JS assets; needs network for `npm ci` on a clean run), `mvn -pl modules/ndopify-partner-central -am verify`; formatter fix `mvn -pl modules/<module> antrun:run@ktlint-format`.

## Review Focus

1. **The e-mail still links to Partner Central or sends without a URL (AC1).** `MandateConfirmationMailet` must read `publicPortalUrl`, trim a trailing slash, and on a missing/blank URL send nothing and log a warning without token or address; the SMTP test must see `{publicPortalUrl}/confirm-mandate?token=…` and never the `partnerCentralUrl` host. Pin: Task 1 `MandateConfirmationMailetTest` and `AC1 - …` in `MandateConfirmationEndpointsTest`.
2. **Token consumed by a prefetcher/HEAD/headerless request, or not consumed on a navigation (AC2, AC3).** The predicate must stay the #733 rule (Safari sends no `Sec-Fetch-User`); a navigation must call `confirm` once and answer `303` (not `302`) to `/confirm-mandate?done=1`; HEAD, headerless, non-`navigate`, prefetch and prerender must render ready without calling `confirm`; the ready form's POST must confirm and redirect `303`. Pin: Task 2 `ConfirmMandateRulesTest`; Task 3 `ConfirmMandateControllerTest`.
3. **A state's copy, mapping or action drifts (AC4).** All six states must keep the current French strings, `noindex,nofollow`/`no-referrer`, success with no form, warning/error alert tones and title size, `role="alert"` on unavailable, retry keeping the token, and no server call for `done=1` or a blank token. Pin: Task 3 `ConfirmMandateControllerTest` and Task 4 `ConfirmMandateTemplateTest`.
4. **Redo links point to the wrong place or render broken (AC5).** A listing lookup must link `{partnerCentralUrl}/offer-property`, a search or unknown type/failed confirm `/find-property`; a tenant without `partnerCentralUrl` must omit *Refaire ma demande*, not render an empty href; *Retour à l'accueil* must be `/`. Pin: Task 2 `ConfirmMandatePagesTest`, Task 3 `ConfirmMandateControllerTest`, Task 4 `ConfirmMandateTemplateTest`.
5. **ndopify-web's route/asset port regresses another page or ships plain comments (AC2, AC6).** `SecurityConfiguration` must leave every other path denied; `TemplateCommentsTest` must pass; the new CSS sheets must be bundled after the existing ones and use the shared tokens without redeclaring a hex or breaking the listing page's `.alert__title`/`.alert`; the page must carry the prototype's hooks (`.confirm`, `.confirm-panel`, `.review.review--reference`, `.confirmation__mark`, `.confirm-actions`) and no site nav/footer. Pin: Task 4 `SecurityFilterChainTest`, `BundledAssetsTest`, `ConfirmMandateTemplateTest` and the module's existing template/bundle tests.
6. **Partner Central keeps a stale fragment or breaks its public wizards (AC7).** The old controller/rules/template/tests, CSS block, public matcher and confirmation client methods must be gone; anonymous GET/POST `/confirm-mandate` must no longer serve the confirmation page; `/find-property` and `/offer-property` stay reachable. Pin: Task 5 `SecurityConfigurationTest`, `BundledAssetsTest` and the existing client/wizard tests.

---

### Task 1: Server — the confirmation e-mail links to the public portal (AC1, AC8)

**Module:** `modules/ndopify-server`

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateConfirmationMailet.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateConfirmationMailetTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpointsTest.kt`

**Interfaces:**
- Consumes: `TenantEntity.publicPortalUrl: String?` (already on the entity).
- Produces: `confirm_url = "{publicPortalUrl.trim().trimEnd('/')}/confirm-mandate?token={token}"`; when `publicPortalUrl` is null/blank, no `MailService.send` and a warning containing `tenant_id`, `mandate_id` and `publicPortalUrl` (never token or address).

- [ ] **Step 1: Write the failing tests.**

In `MandateConfirmationMailetTest`:
- In the `tenant` fixture set `partnerCentralUrl = "https://partner.ndopify.com/"` and `publicPortalUrl = "https://www.ndopify.com/"`; change the expected `confirm_url` to `"https://www.ndopify.com/confirm-mandate?token=raw-token"` and assert `assertFalse((context.firstValue["confirm_url"] as String).contains("partner.ndopify.com"))` (import `assertFalse`).
- Rename the second test to `a tenant without publicPortalUrl sends nothing and logs neither token nor address`, copy the tenant with `publicPortalUrl = " "`, and assert `appender.list.any { it.formattedMessage.contains("publicPortalUrl") }` in addition to the existing assertions.

In `MandateConfirmationEndpointsTest`:
- Add a helper reuse and the AC1 test:

```kotlin
@Test
fun `AC1 - the confirmation e-mail links to the public portal`() {
    create(request)

    val body = bodyOf(confirmationMessage(request.email))

    assertTrue(
        body.contains("https://ndopify-web-test-97e7bcf0539c.herokuapp.com/confirm-mandate?token="),
        "the confirmation e-mail links to the tenant's public portal",
    )
    assertFalse(body.contains("ndopify-partner-central-test"), "never to the Partner Central host")
}
```

where `confirmationMessage(email)` is the existing wait-and-single lookup split out of `tokenSentTo`, which becomes `Regex("""token=([A-Za-z0-9_-]+)""").find(bodyOf(confirmationMessage(email)))!!.groupValues[1]`.

- Add the AC8 contract pin:

```kotlin
@Test
fun `AC8 - the confirmation contract keeps its lookup, confirm, replay and error mapping`() {
    val response = create(request)
    val token = tokenSentTo(request.email)
    assertEquals(true, response.confirmationRequired)

    val lookup = rest.getForEntity("/v1/mandates/confirmation?token=$token", GetMandateConfirmationResponse::class.java)
    assertEquals(HttpStatus.OK, lookup.statusCode)
    assertEquals(MandateConfirmationState.READY, lookup.body!!.confirmation.state)
    assertEquals("ra•••@gmail.com", lookup.body!!.confirmation.maskedEmail)

    assertEquals(
        HttpStatus.NO_CONTENT,
        rest.postForEntity("/v1/mandates/confirmation", ConfirmMandateRequest(token), Void::class.java).statusCode,
    )
    awaitAsyncTasks()
    val replay = rest.postForEntity(
        "/v1/mandates/confirmation",
        ConfirmMandateRequest(token),
        ErrorResponse::class.java,
    )
    assertEquals(HttpStatus.CONFLICT, replay.statusCode)
    assertEquals(ErrorCode.MANDATE_ALREADY_CONFIRMED, replay.body?.error?.code)

    val unknown = rest.getForEntity("/v1/mandates/confirmation?token=unknown", ErrorResponse::class.java)
    assertEquals(HttpStatus.NOT_FOUND, unknown.statusCode)
    assertEquals(ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND, unknown.body?.error?.code)
}
```

- [ ] **Step 2: Run the tests to see AC1 fail.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateConfirmationMailetTest,MandateConfirmationEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: the mailet tests fail on `https://partner.ndopify.com/...` vs the public portal URL, and `AC1` fails because the SMTP body carries the Partner Central host; `AC8` and the other existing tests pass.

- [ ] **Step 3: Implement the change in `MandateConfirmationMailet`.**

Read `val baseUrl = tenant.publicPortalUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }`; when null, log `"Mandate confirmation e-mail not sent: tenant_id={} mandate_id={} has no publicPortalUrl"` and return; keep `"confirm_url" to "$baseUrl/confirm-mandate?token=$token"` and the rest of the template context. Update the class KDoc to say the link goes to the public portal confirmation page built from the tenant's `publicPortalUrl` (missing URL sends nothing and warns).

- [ ] **Step 4: Run the tests to see them pass.**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MandateConfirmationMailetTest,MandateConfirmationEndpointsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 5: Full server verification.**

Run: `mvn -pl modules/ndopify-server -am verify`
Expected: BUILD SUCCESS (ktlint, all tests, coverage gate; local MySQL and SMTP on `localhost:1025`).

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateConfirmationMailet.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/mail/MandateConfirmationMailetTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpointsTest.kt
git commit -m "feat(server): link the confirmation e-mail to the public portal" -m "Refs #759"
```

---

### Task 2: ndopify-web — confirmation rules, page wording and client calls (AC2–AC5)

**Module:** `modules/ndopify-web`

**Files:**
- Create: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateRules.kt`
- Create: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandatePages.kt`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/client/ndopify/NdMandateClient.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateRulesTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandatePagesTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/client/ndopify/NdMandateClientTest.kt`

**Interfaces:**
- `object ConfirmMandateRules` — `fun isUserNavigation(method: String, purpose: String?, secPurpose: String?, secFetchMode: String?): Boolean` (port of npc's #733 rule: GET, no `prefetch`/`prerender` token in either purpose header, `Sec-Fetch-Mode` equals `navigate` ignoring case; `HEAD` and absent mode false).
- `object ConfirmMandatePages`:
  - `fun requestLabel(confirmation: MandateConfirmation): String` — `Bien à vendre` (LISTING+SALE), `Bien à louer` (LISTING), `Recherche d'un bien à acheter` (SEARCH+SALE), `Recherche d'un logement à louer`, then ` · {neighborhood}, {city}` (non-blank place components joined `, `; omitted when empty).
  - `fun amountTerm(confirmation: MandateConfirmation): String` — `Prix` for a listing sale, `Loyer` for a listing rental, `Budget` otherwise.
  - `fun amount(confirmation: MandateConfirmation, formatter: TenantFormatter): String` — compact price (`formatter.compactMoney(price.amount, price.currency)`) plus ` / mois` only for `MONTHLY`, prefixed `Jusqu'à ` for a SEARCH, bare for a LISTING.
  - `fun rebookUrl(tenant: Tenant, confirmation: MandateConfirmation?): String?` — `PartnerCentralUrls.of(tenant, "/offer-property")` when `confirmation?.mandateType == LISTING`, else `PartnerCentralUrls.of(tenant, "/find-property")`; null without `partnerCentralUrl`.
- `NdMandateClient` adds `fun confirmation(token: String): MandateConfirmation` (GET `/v1/mandates/confirmation?token=…` → `GetMandateConfirmationResponse.confirmation`, default `MandateConfirmation()` when missing) and `fun confirm(token: String)` (POST `/v1/mandates/confirmation`, JSON body `ConfirmMandateRequest(token)`, `toBodilessEntity()`).

- [ ] **Step 1: Write the failing unit tests.**

`ConfirmMandateRulesTest`:

```kotlin
@Test fun `AC3 - a GET navigating is a user navigation`() {
    assertTrue(ConfirmMandateRules.isUserNavigation("GET", null, null, "navigate"))
    assertTrue(ConfirmMandateRules.isUserNavigation("GET", null, null, "NAVIGATE"))
}
@Test fun `AC2 - a GET without Sec-Fetch-Mode navigate is not a navigation`() {
    assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, null, null))
    assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, null, "cors"))
}
@Test fun `AC2 - a HEAD is never a navigation`() {
    assertFalse(ConfirmMandateRules.isUserNavigation("HEAD", null, null, "navigate"))
}
@Test fun `AC2 - a prefetch or prerender purpose wins`() {
    assertFalse(ConfirmMandateRules.isUserNavigation("GET", "prefetch", null, "navigate"))
    assertFalse(ConfirmMandateRules.isUserNavigation("GET", "prefetch;prerender", null, "navigate"))
    assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, "prefetch", "navigate"))
    assertFalse(ConfirmMandateRules.isUserNavigation("GET", null, "prerender", "navigate"))
}
```

`ConfirmMandatePagesTest` — build `MandateConfirmation` fixtures (`SEARCH`/`LISTING`, `RENTAL`/`SALE`, `cityName = "Douala"`, `neighborhoodName = "Bonapriso"`, `price = Money(250_000, "XAF", MONTHLY)` or `Money(25_000_000, "XAF", NONE)`, `maskedEmail`, `ttlHours = 72`), `val formatter = TenantFixtures.FORMATTER`, `val tenant = TenantFixtures.TENANT.copy(partnerCentralUrl = "https://partner.ndopify.cm/")`:
- `AC4 - the request label names every type and place`: four type/listing combinations and one with blank place components → `"Recherche d'un logement à louer · Bonapriso, Douala"`, `"Recherche d'un bien à acheter · Bonapriso, Douala"`, `"Bien à louer · Bonapriso, Douala"`, `"Bien à vendre · Bonapriso, Douala"`, and no ` · ` when both place names are blank.
- `AC4 - the amount term is Budget, Loyer or Prix`: search rental/sale → `"Budget"`, listing rental → `"Loyer"`, listing sale → `"Prix"`.
- `AC4 - the amount is compact, with Jusqu'à on a search and mois only when monthly`: search monthly 250 000 → `"Jusqu'à 250K\u00a0FCFA / mois"`; listing sale 25 000 000 none → `"25M\u00a0FCFA"`.
- `AC5 - a listing lookup links offer-property, a search or unknown type find-property`: `rebookUrl(tenant, listing)` → `"https://partner.ndopify.cm/offer-property"`; `rebookUrl(tenant, search)` and `rebookUrl(tenant, null)` → `"https://partner.ndopify.cm/find-property"`.
- `AC5 - a missing partnerCentralUrl omits the redo link`: `rebookUrl(TenantFixtures.TENANT, listing)` is null.

`NdMandateClientTest`: add `confirmation reads the link state without consuming it` (GET `/v1/mandates/confirmation?token=t`, JSON `GetMandateConfirmationResponse(MandateConfirmation(...))`, assert id/state/maskedEmail/ttlHours) and `confirm posts the token as JSON and expects 204` (POST `/v1/mandates/confirmation`, content type JSON, body `{"token":"t"}`, 204). A `confirm - conflict` test responding 409 asserts `HttpClientErrorException.Conflict` propagates.

- [ ] **Step 2: Run to see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='ConfirmMandateRulesTest,ConfirmMandatePagesTest,NdMandateClientTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: compilation fails on the missing classes/methods.

- [ ] **Step 3: Implement.**

Port `ConfirmMandateRules` from npc's removed file verbatim (minus npc package) with its KDoc. Add `ConfirmMandatePages` as specified (reuse `PartnerCentralUrls.of`; no duplicated URL string building). Extend `NdMandateClient` with the two calls and update its class KDoc (confirmation endpoints are public; tenant via `X-Tenant-ID`). Add the imports (`ConfirmMandateRequest`, `GetMandateConfirmationResponse`, `MandateConfirmation`, `RestClient`, `body`).

- [ ] **Step 4: Run the tests to see them pass.**

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='ConfirmMandateRulesTest,ConfirmMandatePagesTest,NdMandateClientTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateRules.kt \
  modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandatePages.kt \
  modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/client/ndopify/NdMandateClient.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateRulesTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandatePagesTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/client/ndopify/NdMandateClientTest.kt
git commit -m "feat(web): move the confirmation rules, wording and client calls" -m "Refs #759"
```

---

### Task 3: ndopify-web — the public controller and route (AC2–AC5)

**Module:** `modules/ndopify-web`

**Files:**
- Create: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateController.kt`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/SecurityConfiguration.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateControllerTest.kt`

**Interfaces:**
- Consumes: `NdMandateClient`, `ConfirmMandateRules.isUserNavigation`, `ConfirmMandatePages`, `TenantFormatter`, the `tenant` model attribute from `TenantAdvice`.
- Produces: `@Controller @RequestMapping("/confirm-mandate")` with `GET` (`token`, `done`, `HttpServletRequest`, `Model`) and `POST` (`token`, `Model`), view `"confirm-mandate"`, states `ready`/`success`/`expired`/`already-confirmed`/`invalid`/`unavailable`, model attributes `state`, `token`, `rebookUrl`, and (when a confirmation was looked up) `confirmation`, `requestLabel`, `amountTerm`, `amount`; `303` redirect to `/confirm-mandate?done=1` on success. `SecurityConfiguration` permits `GET` and `POST /confirm-mandate`.

- [ ] **Step 1: Write the failing `ConfirmMandateControllerTest`.**

Setup: mocked `NdMandateClient`; `val tenantContext = mock<TenantContext> { on { getTenant() } doReturn TENANT.copy(partnerCentralUrl = "https://partner.ndopify.cm", publicPortalUrl = "https://www.ndopify.cm") }`; standalone `ConfirmMandateController(client)` with `.setControllerAdvice(TenantAdvice(tenantContext))` and `InternalResourceViewResolver("/templates/", ".html")`; helper `conflict(code)` with `setBodyConvertFunction`. Fixture `ready()` is the ported `MandateConfirmation` (SEARCH, RENTAL, Douala, Bonapriso, `Money(250_000, "XAF", MONTHLY)`, `ra•••@gmail.com`, 72).

Tests (each named with its AC):
- `AC4 - no token renders invalid without calling the server`
- `AC2 - a lookup without navigation headers renders ready and does not consume the token`
- `AC2 - a non-navigate Sec-Fetch-Mode renders ready and does not consume`
- `AC2 - prefetch and prerender hints keep the ready fallback`
- `AC2 - a HEAD request never consumes the token` (with `Sec-Fetch-Mode: navigate`)
- `AC3 - a user navigation confirms and redirects 303 to the token-free success URL` (assert `verify(client).confirm("t")`, `never().confirmation`, 303, Location `/confirm-mandate?done=1`; include an uppercase `NavIgAtE` variant)
- `AC4 - the lookup states map to already-confirmed and expired`
- `AC4 - a 404 lookup renders invalid, any other failure unavailable`
- `AC3 - the POST confirms and redirects 303`
- `AC4 - a used or expired link on POST renders its state; 404 invalid and 500 unavailable`
- `AC4 - done renders success without any call`
- `AC5 - a listing lookup exposes the offer-property redo URL` (confirmation `STATE_EXPIRED`, `mandateType = LISTING`, assert `model["rebookUrl"] == "https://partner.ndopify.cm/offer-property"`)
- `AC5 - a search lookup and an unknown type link find-property` (search lookup and POST-conflict/no-confirmation, assert `"https://partner.ndopify.cm/find-property"`)
- `AC5 - a tenant without partnerCentralUrl has no redo URL` (tenant context returns `TENANT` with no `partnerCentralUrl`, assert `model["rebookUrl"] == null`)

- [ ] **Step 2: Run to see it fail.**

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='ConfirmMandateControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: compilation fails on the missing controller.

- [ ] **Step 3: Implement `ConfirmMandateController` and the route permission.**

Port the npc controller logic with the web module's conventions:
- no injected `TenantContext`; read `val tenant = model.getAttribute("tenant") as Tenant` inside `state(...)` and pass it to `ConfirmMandatePages.rebookUrl(tenant, confirmation)`; build `TenantFormatter(tenant)` for `ConfirmMandatePages.amount(confirmation, formatter)`; use `ConfirmMandateRules.isUserNavigation(method, header("Purpose"), header("Sec-Purpose"), header("Sec-Fetch-Mode"))`;
- keep `done != null → success`, blank token → invalid without calling the client, navigation → `confirmLink`, lookup → `confirmation`/`stateOf`/`failure`; `confirmLink` calls `client.confirm(token)` and returns `RedirectView(SUCCESS_URL).apply { setStatusCode(HttpStatus.SEE_OTHER) }`; `failure` keeps the error-code order (`MANDATE_ALREADY_CONFIRMED` → already-confirmed, `MANDATE_CONFIRMATION_EXPIRED` → expired, `MANDATE_CONFIRMATION_NOT_FOUND` or 404 → invalid, else unavailable) and calls `state(state, model, token = token)`;
- add `ConfirmMandateController`'s class KDoc (the #733 navigation rule, six states, 303, no JS, copy the token-free URL, the redo links to Partner Central's wizards).
- In `SecurityConfiguration.filterChain`, beside the match/visit matchers, add `.requestMatchers(HttpMethod.GET, "/confirm-mandate").permitAll()` and `.requestMatchers(HttpMethod.POST, "/confirm-mandate").permitAll()`.

- [ ] **Step 4: Run the controller tests to pass.**

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='ConfirmMandateControllerTest,ConfirmMandateRulesTest,ConfirmMandatePagesTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 5: Commit.**

```bash
git add modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateController.kt \
  modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/SecurityConfiguration.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateControllerTest.kt
git commit -m "feat(web): own the public confirm-mandate controller and route" -m "Refs #759"
```

---

### Task 4: ndopify-web — the template, the ported styles and rendering tests (AC2–AC6)

**Module:** `modules/ndopify-web`

**Files:**
- Create: `modules/ndopify-web/src/main/resources/templates/confirm-mandate.html`
- Create: `modules/ndopify-web/src/main/assets/css/review.css`
- Create: `modules/ndopify-web/src/main/assets/css/confirm-mandate.css`
- Modify: `modules/ndopify-web/build-assets.mjs`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateTemplateTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/BundledAssetsTest.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/config/SecurityFilterChainTest.kt`

**Interfaces:**
- Consumes: the controller and model attributes from Task 3; the approved prototype's CSS/markup from `docs/prototype/web/v2/`.
- Produces: template `confirm-mandate` using parser-level comments (`<!--/* … */-->` only), `fragments/head` with title `Confirmation de votre demande — Ndopify`, description `Votre adresse e-mail est confirmée : votre demande part aux agents Ndopify.`, robots `noindex, nofollow`, referrer `no-referrer`, `brand = true`, no structured data; `fragments/site-header :: header(null, null, true, false)` (brand only, no nav); `fragments/icon-sprite :: sprite`; `<body data-page="confirm-mandate">`; one `section.confirm-state` per state with `data-confirm-state` and the ids from the prototype; bundled CSS order `styles, listing, proposal, visit, review, confirm-mandate`.

- [ ] **Step 1: Write the failing template, bundle and chain tests.**

`ConfirmMandateTemplateTest`: actual `ConfirmMandateController(client)` with the mocked client, `TenantAdvice(tenantContext)` returning `TENANT.copy(name = "Ndopify Cameroun", logoUrl = "https://cdn.ndopify.cm/logo.png", iconUrl = "...", partnerCentralUrl = "https://partner.ndopify.cm", publicPortalUrl = "https://www.ndopify.cm")`, a real `SpringTemplateEngine`/`ThymeleafViewResolver` on `templates/`, and jsoup `render(request)`. Add tests named:
- `AC2 - the ready state recaps the request and offers a real form`: `#ready-title` is `Votre demande est enregistrée`; text contains `Recherche d'un logement à louer · Bonapriso, Douala`, `Budget`, `Jusqu'à`, `250K`, `ra•••@gmail.com`, `72`; `form[method=post][action=/confirm-mandate]` with `input[name=token][value=t]`; `section[data-confirm-state=ready].confirm-panel`; `.review.review--reference`; `.notice.notice--info`; `#i-clock` referenced.
- `AC2 - the page carries no-referrer and noindex metadata`: `meta[name=referrer][content=no-referrer]`, `meta[name=robots][content=noindex, nofollow]`.
- `AC3 - the success state has no form and links home`: `?done=1`; `#success-title` is `Adresse e-mail confirmée`; `.confirmation`, `.confirmation__mark`; copy `Votre demande a été envoyée aux agents de votre secteur. Un agent vous contacte sous 24 heures sur WhatsApp, au numéro indiqué.`; `a[href="/"]` text `Retour à l'accueil`; no `form`.
- `AC4 - the expired state says the link expired`: lookup EXPIRED; `#expired-title` `Ce lien a expiré`; copy `Votre demande n'a pas été envoyée aux agents.` and `Refaites votre demande pour recevoir un nouveau lien.`; `.alert.alert--warning`; `a[href="/"]`; `a[href="https://partner.ndopify.cm/find-property"]` text `Refaire ma demande`.
- `AC4 - the already-confirmed state uses the success layout`: lookup ALREADY_CONFIRMED; `#already-confirmed-title` `Adresse e-mail déjà confirmée`; copy `Votre demande a bien été transmise aux agents de votre secteur.`; `.confirmation`, `.confirmation__mark`; Retour link.
- `AC4 - an invalid link says it is not valid`: no token; `#invalid-title` `Ce lien n'est pas valide`; copy `Votre demande n'a pas été envoyée aux agents.`; warning alert; redo href `/find-property`; `verify(client, never())` for both calls.
- `AC4 - an unavailable confirmation offers a retry with the token`: lookup throws 500; `#unavailable-title` `Confirmation indisponible`; copy `La confirmation n'a pas abouti. Réessayez dans quelques minutes.`; `.alert.alert--error[role=alert]`; `a[href="/confirm-mandate?token=t"]` text `Réessayer`.
- `AC5 - a listing expired state links offer-property`: lookup EXPIRED with `mandateType = LISTING`; `a[href="https://partner.ndopify.cm/offer-property"]` text `Refaire ma demande`.
- `AC5 - a tenant without partnerCentralUrl omits the redo action`: tenant without `partnerCentralUrl`; invalid state; no `Refaire ma demande` text and no link to `find-property`/`offer-property`; Retour `/` stays.
- `AC6 - the page carries the approved prototype hooks and no site nav`: `body[data-page=confirm-mandate]`; `.confirm` with `h1` `Confirmation de votre demande`; `.confirm-state[data-confirm-state]` has exactly one rendered section per state and the ready/success/already-confirmed/expired/invalid/unavailable ids; `.confirm-panel`, `.review.review--reference`, `.confirmation__mark`, `.confirm-actions`; `.site-header__logo[href="/"]`; no `.site-nav`, no `footer`; no inline `<script>`; each state's actions carry the expected `btn btn-outline` / `btn btn-primary` order (outline first, primary forward last).

`BundledAssetsTest`: update `cssBundleIsBuiltInOrder` to assert `.confirm-panel`/`.review--reference` in the bundle and after `.visit-address`; add `AC6 - the confirmation page styles are bundled on the shared tokens` that reads the bundle with `replace(" ", "")` and asserts it contains `.confirm{max-width:42rem`, `.confirm-panel`, `.review--reference`, `.confirm-actions{display:flex;flex-direction:column-reverse`, `@media(min-width:640px){.confirm-actions{flex-direction:row`, `.confirmation__mark`, `.alert--warning{background:var(--color-bg-warning)`, `.alert--error{background:var(--color-bg-error)`, and reads `Path.of("src/main/assets/css/confirm-mandate.css")` and `Path.of("src/main/assets/css/review.css")` to assert neither declares a raw hex value (`Regex("#[0-9a-fA-F]{3,8}\\b")` finds none).

`SecurityFilterChainTest`: add `AC2 - the confirmation page is open to anonymous GET and POST`: stub `tenantContext.getTenant()` with `TENANT.copy(partnerCentralUrl = "https://partner.ndopify.cm", publicPortalUrl = "https://www.ndopify.cm")`; assert `GET /confirm-mandate` answers 200 and renders `Ce lien n'est pas valide`; `POST /confirm-mandate` without a token answers 200 and renders `Ce lien n'est pas valide`.

- [ ] **Step 2: Run to see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='ConfirmMandateTemplateTest,BundledAssetsTest,SecurityFilterChainTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — no `confirm-mandate` view, no new bundle sheets/tests.

- [ ] **Step 3: Implement the template, CSS and bundle order.**

- Write `templates/confirm-mandate.html` from the approved prototype (`docs/prototype/web/v2/confirm-mandate.html`), converted to Thymeleaf:
  - head fragment arguments as above; no `canonical`, `og*`, structured data; `robots='noindex, nofollow'`, `referrer='no-referrer'`.
  - `<th:block th:replace="~{fragments/site-header :: header(null, null, true, false)}"></th:block>` and `<th:block th:replace="~{fragments/icon-sprite :: sprite}"></th:block>` (do not duplicate the sprite inline).
  - each state section gets `th:if="${state == '…'}"`; the ready fields use `th:text` on `requestLabel`, `amountTerm`, `amount`, `confirmation.maskedEmail`, `confirmation.ttlHours`; the ready form is `method="post" th:action="@{/confirm-mandate}"` with `<input name="token" type="hidden" th:value="${token}">`; the success/already-confirmed *Retour à l'accueil* is `th:href="@{/}"`; the expired/invalid *Refaire ma demande* link is `th:if="${rebookUrl != null}" th:href="${rebookUrl}"`; the unavailable *Réessayer* is `th:href="${token != null} ? @{/confirm-mandate(token=${token})} : @{/}"`; the alert icons `<svg aria-hidden="true" class="icon"><use href="#i-alert"/></svg>` etc.; keep the `&nbsp;` in `24&nbsp;heures`, `72&nbsp;heures` and the exact French copy; parser-level `<!--/* … */-->` comments only (no plain `<!--`).
  - body `data-page="confirm-mandate"`; no page script.
- Copy the approved prototype's `review.css` into `src/main/assets/css/review.css` and `confirm-mandate.css` into `src/main/assets/css/confirm-mandate.css` (keep the same rules and comments, drop any prototype-only wording; keep the `.alert--warning`/`.alert--error` tones and body-size `.alert__title` beside the shared alert in `confirm-mandate.css` as approved).
- In `build-assets.mjs`, change `const CSS = ["styles", "listing", "proposal", "visit"];` to include `"review", "confirm-mandate"` at the end; leave `JS` unchanged.

- [ ] **Step 4: Run the web tests to pass.**

Run: `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='ConfirmMandateTemplateTest,ConfirmMandateControllerTest,BundledAssetsTest,SecurityFilterChainTest,TemplateCommentsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS. If `BundledAssetsTest` cannot find the built bundle under `-Pfast`, run `mvn -pl modules/ndopify-web -am verify` instead and expect PASS.

- [ ] **Step 5: Full web verification.**

Run: `mvn -pl modules/ndopify-web -am verify`
Expected: BUILD SUCCESS (ktlint, assets build, all tests, coverage gate).

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-web/src/main/resources/templates/confirm-mandate.html \
  modules/ndopify-web/src/main/assets/css/review.css \
  modules/ndopify-web/src/main/assets/css/confirm-mandate.css \
  modules/ndopify-web/build-assets.mjs \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/confirmmandate/ConfirmMandateTemplateTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/BundledAssetsTest.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/config/SecurityFilterChainTest.kt
git commit -m "feat(web): port the confirmation page template and styles" -m "Refs #759"
```

---

### Task 5: Partner Central — remove the old confirmation page and its wiring (AC7)

**Module:** `modules/ndopify-partner-central`

**Files:**
- Delete: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateController.kt`
- Delete: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateRules.kt`
- Delete: `modules/ndopify-partner-central/src/main/resources/templates/confirm-mandate.html`
- Delete: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateControllerTest.kt`
- Delete: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateRulesTest.kt`
- Delete: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateTemplateTest.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/SecurityConfiguration.kt` — remove the `/confirm-mandate`, `/confirm-mandate/**` permitAll matcher.
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt` — remove `confirmation`/`confirm` and the imports `ConfirmMandateRequest`, `GetMandateConfirmationResponse`, `MandateConfirmation`.
- Modify: `modules/ndopify-partner-central/src/main/assets/css/partner-central.css` — remove the closing `confirm-mandate` page-scoped block (`/* ---------- confirm-mandate: page-scoped heading hierarchy (story #733) ---------- */` through the end of the file).
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/config/SecurityConfigurationTest.kt` — add the AC7 check.
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt` — replace the #733 `AC3 - the confirm-mandate heading treatment…` test with an AC7 removal pin; remove its `confirm-mandate` selector entry from the forbidden-heading list.
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClientTest.kt` — remove the two confirmation tests and their now-unused imports (`GetMandateConfirmationResponse`, `MandateConfirmation`, `MandateConfirmationState`).

**Interfaces:**
- Produces: Partner Central no longer maps or permits `/confirm-mandate`; `NdMandateClient` keeps every other mandate method unchanged; `/find-property` and `/offer-property` stay public.

- [ ] **Step 1: Write the failing AC7 tests.**

In `SecurityConfigurationTest` (import `post`, `assertFalse`):

```kotlin
@Test
fun `AC7 - the old confirm-mandate path is no longer public`() {
    val get = mvc().perform(get("/confirm-mandate")).andReturn().response
    assertFalse(get.contentAsString.contains("Confirmation de votre demande"), "the confirmation page is gone")
    assertTrue(get.contentAsString.contains("/login"), "the anonymous request goes to sign-in")

    val post = mvc().perform(post("/confirm-mandate")).andReturn().response
    assertEquals(302, post.status)
    assertTrue(post.getHeader("Location").orEmpty().contains("/login"), "POST is not public either")
}
```

In `BundledAssetsTest`, replace `AC3 - the confirm-mandate heading treatment…` with:

```kotlin
@Test
fun `AC7 - Partner Central no longer carries the confirmation page styles`() {
    val css = resource("public/assets/dist/app.min.css")
    assertFalse(css.contains("confirm-mandate"), "the page-scoped confirmation styles are removed")
    assertTrue(css.contains("--column: 34rem"), "the shared column token is unchanged")
}
```

and remove the `body\[data-page=["']?confirm-mandate["']?\]\s*\[data-confirm-state\]\s*>\s*h2` string from the heading-override list.

- [ ] **Step 2: Run to see them fail.**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='SecurityConfigurationTest,BundledAssetsTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL — the old route still renders the confirmation page and the CSS block is still present.

- [ ] **Step 3: Remove the page and its wiring.**

Delete the controller, rules, template and the three test files; remove the permitAll matcher, the client methods/imports, the CSS block and the tests from `NdMandateClientTest`; keep every other partner-central route and public wizard matcher untouched. Update any KDoc/comments that still mention Partner Central's confirmation page (grep `confirm-mandate\|ConfirmMandate` in `modules/ndopify-partner-central/src` — only the historical prototype and public wizard pages should remain outside `main`).

- [ ] **Step 4: Run the tests to see them pass.**

Run: `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='SecurityConfigurationTest,BundledAssetsTest,NdMandateClientTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS.

- [ ] **Step 5: Full Partner Central verification.**

Run: `mvn -pl modules/ndopify-partner-central -am verify`
Expected: BUILD SUCCESS (ktlint, all tests including page-script tests, coverage gate).

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateController.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateRules.kt \
  modules/ndopify-partner-central/src/main/resources/templates/confirm-mandate.html \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateControllerTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateRulesTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/confirmmandate/ConfirmMandateTemplateTest.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/SecurityConfiguration.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt \
  modules/ndopify-partner-central/src/main/assets/css/partner-central.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/config/SecurityConfigurationTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/BundledAssetsTest.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClientTest.kt
git commit -m "feat(npc): remove the moved confirmation page" -m "Refs #759"
```

---

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` off), so the deployed browser and e-mail checks are `manual`
with the reason no runner checks them; the logic and copy pinned by the modules' tests are `covered`. Run the manual
checks on TEST after the deployment with a fresh confirmation e-mail link for a never-confirmed address, a browser
(including Safari/WebKit), a terminal for header variants, and the approved prototype
`docs/prototype/web/v2/confirm-mandate.html` open for comparison.

```yaml
- ac: AC1
  type: manual
  title: The confirmation e-mail links to the public portal
  expect:
    - Submitting a public mandate form on TEST with an e-mail address not confirmed before sends a confirmation e-mail whose button and copyable fallback link both start with the tenant's publicPortalUrl and path /confirm-mandate?token=... (never the tenant's partnerCentralUrl host).
    - The existing French subject, body copy and 72-hour notice of the e-mail are unchanged.
  note: no runner on — the profile configures no qa.ui/qa.api; needs a real e-mail sent by TEST and the TEST tenant's publicPortalUrl. MandateConfirmationMailetTest and MandateConfirmationEndpointsTest pin the publicPortalUrl link, the Partner Central host absence and the missing-URL warning.

- ac: AC2
  type: manual
  title: ndopify-web serves the ready fallback and never consumes the token for non-navigations
  expect:
    - Fetching a fresh TEST link with curl (no Sec-Fetch-* headers) returns the ndopify-web page in the ready state: "Votre demande est enregistrée", the recap (Demande, Budget/Loyer/Prix, masked address, 72 heures) and the "Confirmer mon adresse e-mail" form posting to /confirm-mandate with the token hidden; opening the same link in a browser afterwards still confirms, so the token was not consumed.
    - curl -I with Sec-Fetch-Mode: navigate, and requests with Sec-Fetch-Mode: navigate plus Purpose: prefetch or Sec-Purpose: prerender, show the same ready state and do not consume the token.
    - The page carries noindex, nofollow and no-referrer metadata and works with JavaScript disabled.
  note: no runner on — the profile configures no qa.ui; needs a fresh token link and terminal header variants against the deployed page.
  prototype: docs/prototype/web/v2/confirm-mandate.html

- ac: AC3
  type: manual
  title: A normal browser click confirms in one step and redirects to the token-free success page
  expect:
    - Opening a fresh confirmation link from the e-mail in Safari/WebKit, or any browser sending Sec-Fetch-Mode: navigate without a prefetch/prerender purpose, lands directly on /confirm-mandate?done=1 showing "Adresse e-mail confirmée" and "Votre demande a été envoyée aux agents de votre secteur" — no recap and no "Confirmer mon adresse e-mail" button.
    - A curl request with Sec-Fetch-Mode: navigate on a fresh link answers 303 with Location /confirm-mandate?done=1 and consumes the token once.
    - Submitting the ready form (POST /confirm-mandate with the token) confirms and redirects 303 to /confirm-mandate?done=1; reopening the used link shows "Adresse e-mail déjà confirmée".
  note: no runner on — the profile configures no qa.ui; needs a fresh e-mail token, a real Safari/WebKit browser and terminal header variants.
  prototype: docs/prototype/web/v2/confirm-mandate.html

- ac: AC4
  type: covered
  title: All six states keep their French copy and outcome mapping
  note: ConfirmMandateControllerTest and ConfirmMandateTemplateTest pin every state, the error-code mapping, the exact French copy, no form on success, the token-preserving retry and the no-referrer/noindex metadata; TEST cannot change this mapping.

- ac: AC5
  type: manual
  title: The redo links point to Partner Central's public wizards
  expect:
    - Opening the ndopify-web confirmation page on TEST with a missing token shows "Ce lien n'est pas valide", "Retour à l'accueil" leading to the public portal home /, and "Refaire ma demande" leading to the TEST tenant's partnerCentralUrl + /find-property.
    - With an expired listing mandate link, "Refaire ma demande" leads to the tenant's partnerCentralUrl + /offer-property (a search link or an unknown/failed type keeps /find-property).
    - A tenant without partnerCentralUrl shows no "Refaire ma demande" link; "Retour à l'accueil" stays.
  note: no runner on — the profile configures no qa.ui; the listing-expired and missing-partnerCentralUrl branches are pinned by ConfirmMandatePagesTest, ConfirmMandateControllerTest and ConfirmMandateTemplateTest, and the deployed check uses the TEST tenant's partnerCentralUrl.
  prototype: docs/prototype/web/v2/confirm-mandate.html

- ac: AC6
  type: manual
  title: The page matches the approved ndopify-web design at 390, 768 and 1440 px without JavaScript
  expect:
    - At 390, 768 and 1440 px, every state matches the approved docs/prototype/web/v2/confirm-mandate.html layout: brand-only header (no site nav, no footer), 42 rem column, H1/state headings hierarchy, body-size alert titles, success in the green .confirmation box with its check mark, warning/error alert tones, info-list recap and notice.
    - At 390 px there is no horizontal scroll; state actions are full-width stacked with the forward action first, and from 640 px they are horizontal with the forward action right; every action has a visible focus ring and at least a 44 px target.
    - With JavaScript disabled all six states render from the server markup (no script-only state).
  note: no runner on — the profile configures no qa.ui; needs a browser render of the deployed page and the approved prototype for comparison; BundledAssetsTest and ConfirmMandateTemplateTest pin the CSS rules, tokens and markup hooks.
  prototype: docs/prototype/web/v2/confirm-mandate.html

- ac: AC7
  type: covered
  title: Partner Central no longer serves the old /confirm-mandate page
  note: SecurityConfigurationTest pins that anonymous GET/POST /confirm-mandate no longer render the confirmation page and go to sign-in; BundledAssetsTest pins the removal of the page CSS; the controller, rules, template, tests and client methods are removed, while /find-property and /offer-property stay public. No TEST configuration can re-enable a removed route.

- ac: AC8
  type: covered
  title: The existing server confirmation contract is unchanged
  note: MandateConfirmationEndpointsTest's AC8 test and the kept lookup, confirm, conflict, expired, tenant-isolation and token-secrecy tests pin the existing GET/POST /v1/mandates/confirmation contract against MySQL; no DTO, endpoint, error code or migration changes.
```
