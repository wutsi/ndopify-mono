# Keep ended mandates on the Espace agent home and make the home grace window 7 days — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #732 · **Epic:** none · **Blocked by:** none (builds on the merged #724 and #726)

**Goal:** Keep a `CLOSED` or `CANCELLED` mandate in a read-only *Terminés* group of *Mes mandats* for 7 days after its `closedAt`, and move the home's offers and visits windows to the same configurable 7 days, with the *Offres* intro copy following the configuration.

**Architecture:** `SearchMandateRequest` gains an optional `closed-from` instant and `MandateSummary` an optional `closedAt`. `MandateService.search` applies `closed-from` only to `CLOSED` / `CANCELLED` (`closedAt >= closed-from`), the #726 `ended-from` pattern. ndopify-server's `ndopify.offer.home.ended-days` default goes from 3 to 7. Partner Central gets one key, `ndopify.partner-central.home.ended-days` (default 7), read once by `HomeController`, which turns it into one cutoff instant (`HomeGrace.from`) used by the visits read and cards (replacing the fixed `VisitRules.GRACE`), by a new bounded ended-mandates read (`NdMandateClient.ended`), by `MandateCards.ended` (local filter + newest-closed-first order), and by the *Offres* intro copy. The template ports the approved prototype's *Terminés* group with an ended card fragment that shares the card's title and facts with `mandateCard`. No migration, endpoint, CSS, JavaScript or token is added.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA Criteria API, MySQL 8, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, `MockRestServiceServer`, `MockMvc` with jsoup.

**Spec:** [story #732](https://github.com/wutsi/ndopify-mono/issues/732): the enriched body, acceptance criteria AC1–AC10, assumptions and the approved-prototype mapping are the design artifact.

**Approved prototype (approved 2026-12-16):** [docs/prototype/partner-central/v2/index.html](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/index.html), its [assets/js/partner-central.js](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/js/partner-central.js), [assets/js/visit.js](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/assets/js/visit.js) and the #732 row and *To review #732* section of [README.md](https://github.com/wutsi/ndopify-mono/blob/main/docs/prototype/partner-central/v2/README.md). It is committed on `main` and is already the standing prototype: port it, never redesign it. No CSS, component or token was added there.

## File Structure

- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/SearchMandateRequest.kt`: optional `closedFrom: Instant?` bound to `closed-from`.
- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/mandate/dto/MandateSummary.kt`: optional `closedAt: Date? = null`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`: the `closed-from` predicate in `search`.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/mapper/MandateMapper.kt`: `toMandateSummary` maps `closedAt`.
- `modules/ndopify-server/src/main/resources/application.yml`: `ndopify.offer.home.ended-days: 7`, its comment naming Partner Central's mirror key.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/SearchEndedMandateEndpointTest.kt` (new) and `modules/ndopify-server/src/test/resources/db/test/mandate/SearchEndedMandateEndpoint.sql` (new).
- `modules/ndopify-partner-central/src/main/resources/application.yml`: `ndopify.partner-central.home.ended-days: 7`, its comment: *Mirrors ndopify.offer.home.ended-days on ndopify-server: the mandates' and visits' home window and the Offres intro copy*.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeGrace.kt` (new): `from(now, days)` and `within(endedAt, from)`, the one cutoff rule of the home.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitRules.kt`: `GRACE` and `graceFrom` removed; `inGrace(visit, from: Instant)` delegates to `HomeGrace.within`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/visit/VisitCards.kt`: `of(…, endedFrom: Instant? = null)`; null builds no grace group (the mandate and listing pages).
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdMandateClient.kt`: `ended(agentId, closedFrom)` and `ENDED_LIMIT = 100`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateRules.kt`: `ENDED = setOf(CLOSED, CANCELLED)` and the close-date word (*Clôturé le* / *Annulé le*).
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateSummaries.kt`: maps `closedAt`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateCardView.kt` and `MandateCards.kt`: `closedOn: String? = null`; `MandateCards.ended(mandates, from)` and the ended card.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/home/HomeController.kt`: the `@Value` key, one cutoff, the ended read, `endedMandates` and `endedDays` model attributes.
- `modules/ndopify-partner-central/src/main/resources/templates/index.html` and `templates/fragments/mandate-card.html`: the *Terminés* group, the empty-state condition, the configured copy, template comments.
- Tests under `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/`: `HomeGraceTest.kt` (new), `VisitRulesTest.kt`, `VisitCardsTest.kt`, `NdMandateClientTest.kt`, `MandateCardsTest.kt`, `MandateSummariesTest.kt` (if present, else in `MandateCardsTest`), `HomeControllerTest.kt`, `HomeTemplateTest.kt`.

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | Task 5 `MandateCardsTest` (`AC1 - closed mandate ended card`); Task 7 `HomeTemplateTest` (`AC1 - closed mandate renders read-only in Terminés`) |
| AC2 | Task 5 `MandateCardsTest` (`AC2 - cancelled mandate ended card`); Task 7 `HomeTemplateTest` (`AC2 - cancelled mandate renders read-only in Terminés`) |
| AC3 | Task 3 `HomeGraceTest` (`AC3 - inclusive cutoff`); Task 5 `MandateCardsTest` (`AC3 - ended window, statuses and order are exact`); Task 1 `SearchEndedMandateEndpointTest` boundary tests |
| AC4 | Task 7 `HomeTemplateTest` (`AC4 - Terminés follows the active mandates and their fold`, `AC4 - Terminés omitted when empty`, `AC4 - empty state only without any card`) |
| AC5 | Task 6 `HomeControllerTest` (`AC5 - fold label and preview count active mandates only`); Task 7 `HomeTemplateTest` (`AC5 - triage counts ignore ended mandates`) |
| AC6 | Task 1 `SearchEndedMandateEndpointTest` (all tests); Task 4 `NdMandateClientTest` (`AC6 - ended sends statuses, closed-from and limit`) |
| AC7 | Task 2 `HomeEndedOfferWindowEndpointTest` / offer tests (`AC7 - default window keeps an offer ended 5 days ago, drops 8`) |
| AC8 | Task 3 `VisitCardsTest` (`AC8 - visits ended 5 days ago stay, 8 days ago go`); Task 6 `HomeControllerTest` (`AC8 - visits read uses the configured cutoff`) |
| AC9 | Task 6 `HomeControllerTest` (`AC9 - configured days drive every cutoff and the copy`); Task 7 `HomeTemplateTest` (`AC9 - Offres intro follows the configured days`); Task 2 the existing `@TestPropertySource(ended-days=5)` test |
| AC10 | Task 6 `HomeControllerTest` (`AC10 - failed ended read leaves Terminés out`); Task 7 `HomeTemplateTest` (`AC10 - no banner without ended mandates`) |

## Global Constraints

- **Modules:** `modules/ndopify-dto`, `modules/ndopify-server`, `modules/ndopify-partner-central`. `ndopify-web-core`, `ndopify-esignature`, `ndopify-web`, `ndopify-cli`, `DESIGN.md`, CSS and JavaScript are untouched; nothing under `docs/prototype/` changes (it is already ported there).
- **SOC-1, SOC-4:** the query filter lives in `MandateService.search`; the cutoff arithmetic in `HomeGrace`; ended selection and order in `MandateCards.ended`; card words in `MandateRules`; `HomeController` only reads the key, computes one cutoff and joins reads; the template only loops over the view model.
- **DRY-1, DRY-4:** one Partner Central key, read once (`HomeController`), one cutoff instant per request shared by visits, mandates and the copy; one inclusive comparison (`HomeGrace.within`) used by `VisitRules.inGrace` and `MandateCards.ended`; one status set (`MandateRules.ENDED`) used by the client and the cards; the ended card shares the title and facts fragments with `mandateCard`; no number 3, 7 or 72 h is hard-coded in main code.
- **KISS-1, YAGNI-1:** no new endpoint, error code, status, migration, CSS rule, JavaScript, fold or per-tenant setting; extend the existing search with one optional filter, the #726 pattern.
- **TDD-2, TDD-8:** every new behaviour starts as a failing test through its public surface (endpoint against MySQL, client URL, pure rules, view model, MockMvc, rendered Thymeleaf); each test carries the `AC<n>` it proves in its name; `kotlin.test` assertions and mockito-kotlin only.
- **DOC-3:** KDoc on `HomeGrace`, `closedFrom`, `closedAt`, `NdMandateClient.ended`, `MandateCards.ended` and the edited `HomeController` doc; template comments updated; no `AGENTS.md` change.
- **API-3, BIND-1 (DTO changes):** `closed-from` and `closedAt` are additive and optional; a request without `closed-from` returns exactly today's results and order; Partner Central filters locally, so against an older server (no `closedAt`) *Terminés* is simply empty; the read is bounded at `ENDED_LIMIT = 100` (`OffsetLimitPageRequest`'s cap).
- **AUTH / TEN-2:** the search stays behind `MandateAccessService.restrict` and Hibernate's `@TenantId` filter; the endpoint test proves another agent's and another tenant's recently ended mandates are never returned.
- **SEC / PRIV-2:** the summary gains only `closedAt` (no cancellation reason, final price or deal id); Thymeleaf escapes every text; no new log line carries personal data; fixtures are synthetic.
- **WEB-1, A11Y-4:** server-rendered, works without JavaScript; the status tag carries its word (*Clôturé* / *Annulé*); the group title is an `h3` and the ended card's title an `h4`, as the prototype; the client name is the card's only link; dates go through `TenantFormatter.date` (the tenant pattern, with the year, never shortened).
- **OPS-1:** the ended read is a secondary read: on `RestClientException` it logs a warning and yields an empty list, never a banner and never a failed page.

## Review Focus

1. **The boundary or the status scope drifts.** `closedAt >= now − N days` is inclusive on both sides (server predicate and `HomeGrace.within`); `closed-from` must leave every non-ended status, and a `NULL` status, untouched, or the active read (which never sends it) and other callers change. Pin: Task 1 `closed-from leaves other statuses unaffected`, `without closed-from the search is unchanged`, the boundary tests; Task 3 `HomeGraceTest`.
2. **The window is still hard-coded somewhere.** `VisitRules.GRACE`, the `3 jours` copy and any `3 * DAY` / `Duration.ofDays(3)` must be gone from main code; the visits read, `VisitCards`, the ended read and the copy must all take the cutoff from the one key. Pin: Task 6 `AC9 - configured days drive every cutoff and the copy` with a non-default value (e.g. 5).
3. **Other pages regress.** `VisitCards.of` is also called by `MandateController` and `ListingViews`; with `endedFrom = null` they build no grace group and their `requested` / `upcoming` stay identical. `MandateCards.of` and the `mandateCard` fragment keep rendering active cards exactly as today. Pin: existing `MandateController`, `ListingViews` and home tests stay green unchanged except for the constructor argument.
4. **An ended card becomes actionable or leaks data.** No listing line, no activity line, no form or button; only `closedAt` is new on the wire. Pin: Task 5 card tests, Task 7 `AC1` / `AC2` template tests.
5. **Counts and fold drift.** The preview size, *Voir les N autres mandats* and the header counts come from the active list only; the empty state needs both lists empty. Pin: Task 6 `AC5`, Task 7 `AC4` / `AC5`.
6. **Offer tests that assumed 3 days.** Raising the default to 7 can silently change server offer tests built on "4 days ago is out"; adjust their dates, never their meaning, and keep `HomeEndedOfferWindowEndpointTest`'s explicit override.

---

### Task 1: `closed-from` on the server mandate search (AC6)

**Module:** `modules/ndopify-dto`, `modules/ndopify-server`

- [ ] **Step 1: the contract.** In `SearchMandateRequest` add, last, with KDoc:

```kotlin
/**
 * Keeps the recently ended mandates from this instant (inclusive): `CLOSED` and `CANCELLED` ones only when their
 * `closedAt` is at or after it. Every other status is unaffected.
 */
@param:BindParam("closed-from") val closedFrom: Instant? = null,
```

In `MandateSummary` add `val closedAt: Date? = null` (KDoc: *when the mandate closed or was cancelled; null while it is active*).

- [ ] **Step 2: failing endpoint tests.** New `SearchEndedMandateEndpointTest : AuthorizationAwareEndpointIntegrationTest` with `SearchEndedMandateEndpoint.sql` (copy the `SearchMandateEndpoint.sql` shape): for agent A of tenant 1, an `APPROVED` mandate, a `CLOSED` one closed at the cutoff exactly, a `CLOSED` one 1 s before it, a `CANCELLED` one after it, a `CANCELLED` one with `closed_at` NULL; a recent `CLOSED` one of agent B; a recent `CLOSED` one of tenant 2. Tests (named `AC6 - …`):
  - `closed-from keeps ended mandates closed at or after it` — `?agent-id=A&status=CLOSED&status=CANCELLED&closed-from=<cutoff>` returns exactly the at-cutoff `CLOSED` and the later `CANCELLED`, each with its `closedAt`;
  - `closed-from leaves other statuses unaffected` — `?agent-id=A&closed-from=<cutoff>` also returns the `APPROVED` one;
  - `without closed-from the search is unchanged` — every mandate of A, in id order, as today;
  - `agent and tenant restrictions still apply` — B's and tenant 2's mandates never appear; a non-admin caller naming another agent is refused or restricted as `SearchMandateEndpointTest` already pins.
- [ ] **Step 3: run them, see them fail** (`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='SearchEndedMandateEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`).
- [ ] **Step 4: implement.** In `MandateService.search`, after the status predicate:

```kotlin
request.closedFrom?.let { from ->
    val ended = listOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)
    predicates.add(
        cb.or(
            cb.isNull(root.get<MandateStatus>("status")),
            cb.not(root.get<MandateStatus>("status").`in`(ended)),
            cb.greaterThanOrEqualTo(root.get<Date>("closedAt"), Date.from(from)),
        ),
    )
}
```

In `MandateMapper.toMandateSummary` set `closedAt = entity.closedAt`.
- [ ] **Step 5: run Task 1's tests and `SearchMandateEndpointTest`: green.** Commit `feat(server): select recently ended mandates with closed-from` (`Refs #732`).

### Task 2: offers' home window defaults to 7 days (AC7, AC9)

**Module:** `modules/ndopify-server`

- [ ] **Step 1:** add the test `AC7 - default window keeps an offer ended 5 days ago, drops 8` next to the existing ended-offer home tests (no `@TestPropertySource`, the default configuration), failing on today's 3.
- [ ] **Step 2:** `application.yml`: `ended-days: 7   # Ended offers stay on the agent home this many days; mirrored by ndopify.partner-central.home.ended-days (the Offres intro copy)`. Check `application-test.yml` / `application-prod.yml` set no override.
- [ ] **Step 3:** run the offer suite (`-Dtest='*Offer*'`); fix any test whose dates assumed the 3-day default by moving its dates, never its meaning. Keep `HomeEndedOfferWindowEndpointTest` (`ended-days=5`) as the configurability proof. Commit `feat(server): keep ended offers on the home for 7 days` (`Refs #732`).

### Task 3: one configurable home cutoff, visits on it (AC3, AC8)

**Module:** `modules/ndopify-partner-central`

- [ ] **Step 1: failing tests.** `HomeGraceTest`: `AC3 - inclusive cutoff` — `from(now, 7)` is `now − 7 days`; `within(from.toEpochMilli(), from)` true, `within(from − 1 ms, from)` false, `within(null, from)` false. `VisitRulesTest`: replace the `GRACE` / `graceFrom` tests with `inGrace(visit, from)` on the same boundaries. `VisitCardsTest`: `AC8 - visits ended 5 days ago stay, 8 days ago go` with `endedFrom = HomeGrace.from(NOW, 7)`, and `no grace groups without endedFrom`.
- [ ] **Step 2: implement.**

```kotlin
/** The Espace agent's grace window: what ended at or after [from] stays on the home (#724, #726, #732). */
object HomeGrace {
    /** The inclusive cutoff: [now] minus [days] days. */
    fun from(now: Long, days: Long): Instant = Instant.ofEpochMilli(now).minus(Duration.ofDays(days))

    /** True when [endedAt] (ms) is at or after [from]; false without an end. */
    fun within(endedAt: Long?, from: Instant): Boolean = endedAt != null && endedAt >= from.toEpochMilli()
}
```

`VisitRules`: delete `GRACE` and `graceFrom`; `fun inGrace(visit: Visit, from: Instant): Boolean = HomeGrace.within(endedAt(visit), from)`; update the KDoc. `VisitCards.of` gains `endedFrom: Instant? = null`; `expired` / `completed` are `emptyList()` when it is null, else filtered with `VisitRules.inGrace(it, endedFrom)`; KDoc names the parameter instead of `VisitRules.GRACE`.
- [ ] **Step 3:** run `HomeGraceTest`, `VisitRulesTest`, `VisitCardsTest`, then the mandate and listing page tests: green. Commit `refactor(npc): take the home grace window as a cutoff` (`Refs #732`).

### Task 4: the ended-mandates read (AC6)

**Module:** `modules/ndopify-partner-central`

- [ ] **Step 1: failing test.** `NdMandateClientTest`: `AC6 - ended sends statuses, closed-from and limit` — `MockRestServiceServer` expects `GET /v1/mandates?agent-id=7&status=CLOSED&status=CANCELLED&closed-from=<ISO instant>&limit=100` and returns two summaries with `closedAt`, which come back.
- [ ] **Step 2: implement.** `MandateRules.ENDED: Set<MandateStatus> = setOf(MandateStatus.CLOSED, MandateStatus.CANCELLED)` (KDoc: *ended, shown read-only in Terminés while in the home's grace window*). `NdMandateClient`:

```kotlin
/** The agent's mandates that ended ([MandateRules.ENDED]) at or after [closedFrom], at most [ENDED_LIMIT]. */
fun ended(agentId: Long, closedFrom: Instant): List<MandateSummary>
```

built like `active` (one `status` parameter each, `closed-from`, `limit = ENDED_LIMIT`, `const val ENDED_LIMIT = 100`). `MandateSummaries.toMandate` maps `closedAt = summary.closedAt`.
- [ ] **Step 3:** green; commit `feat(npc): read the recently ended mandates` (`Refs #732`).

### Task 5: the ended cards (AC1, AC2, AC3)

**Module:** `modules/ndopify-partner-central`

- [ ] **Step 1: failing tests** in `MandateCardsTest`:
  - `AC1 - closed mandate ended card` — a `CLOSED` mandate closed on 2026-12-14: tag `Clôturé` / `neutral`, `closedOn == "Clôturé le " + formatter.date(closedAt)`, `listing == null`, `stats == null`, `searchStats == null`, client name and facts as an active card's;
  - `AC2 - cancelled mandate ended card` — `Annulé`, `Annulé le …`;
  - `AC3 - ended window, statuses and order are exact` — `MandateCards.ended(list, from)` keeps `CLOSED` / `CANCELLED` with `closedAt >= from` (the boundary in, 1 ms before out), drops one without `closedAt` and every other status (even with a `closedAt`), orders by `closedAt` desc then id desc;
  - an active card's `closedOn` stays null.
- [ ] **Step 2: implement.** `MandateCardView.closedOn: String? = null` (KDoc: *an ended mandate only: "Clôturé le …" / "Annulé le …"*). `MandateRules.closedWord(status)`: `Clôturé le` / `Annulé le` next to `TAGS`. `MandateCards.ended(mandates, from): List<Mandate>` with `HomeGrace.within(it.closedAt?.time, from)`; in `MandateCards.of`, when `mandate.status in MandateRules.ENDED`, set `closedOn` from `mandate.closedAt` through `formatter.date(Date)` and force `listing`, `stats`, `searchStats` to null.
- [ ] **Step 3:** green; commit `feat(npc): build the ended mandate cards` (`Refs #732`).

### Task 6: `HomeController` wiring (AC5, AC8, AC9, AC10)

**Module:** `modules/ndopify-partner-central`

- [ ] **Step 1: failing tests** in `HomeControllerTest` (construct the controller with `endedDays = 7`, and a second one with 5):
  - `AC9 - configured days drive every cutoff and the copy` — with 5: `visitClient.search(…, endedFrom = HomeGrace.from(now, 5))`, `mandateClient.ended(AGENT.id, HomeGrace.from(now, 5))`, model `endedDays == 5`;
  - `AC8 - visits read uses the configured cutoff` — with 7, the existing HOME read with `HomeGrace.from(now, 7)` (replace the three `VisitRules.graceFrom` usages);
  - `AC5 - fold label and preview count active mandates only` — 6 active + 2 ended: `mandates` 5, `foldedMandates` 1, label *Voir l'autre mandat*, `endedMandates` 2;
  - `AC10 - failed ended read leaves Terminés out` — `ended` throws `RestClientException`: `endedMandates` empty, `mandatesUnavailable` false, the active cards unchanged; and the reverse (active read fails, ended cards still in the model);
  - the ended mandates' customers and locations are in the existing single customer and names reads.
- [ ] **Step 2: implement.** Constructor: `@param:Value("\${ndopify.partner-central.home.ended-days}") private val endedDays: Long`. In `show`, `val endedFrom = HomeGrace.from(now, endedDays)` once; wave 1 adds `endedMandatesCall = parallel.async { endedMandates(agent, endedFrom) }` (`MandateCards.ended(mandateClient.ended(…).map(MandateSummaries::toMandate), endedFrom)`, empty list and a warn log on `RestClientException`); `loadVisits(agent, endedFrom)`; `VisitCards.of(…, endedFrom = endedFrom)`; customers and names over `mandates.orEmpty() + ended`; model `endedMandates` (cards through the same `card` lambda) and `endedDays`. Update the class KDoc (*… and its mandates ended within the grace window, read-only in Terminés*) and `loadVisits`' KDoc. `application.yml` gains the key (see File Structure).
- [ ] **Step 3:** green; commit `feat(npc): keep ended mandates on the home` (`Refs #732`).

### Task 7: port the prototype into the template (AC1, AC2, AC4, AC5, AC9, AC10)

**Module:** `modules/ndopify-partner-central`

- [ ] **Step 1: failing tests** in `HomeTemplateTest` (render with ended cards, after the existing fixtures):
  - `AC1 - closed mandate renders read-only in Terminés` / `AC2 - cancelled …` — `[data-mandate-group=ended] h3` is *Terminés*; the card has `.status-tag--neutral` *Clôturé* / *Annulé*, `[data-mandate-closed-on]` *Clôturé le …*, one link to `/mandates/<id>`, no `form`, `button`, `[data-listing-line]`, `[data-listing-stats]`, `[data-search-stats]`;
  - `AC4 - Terminés follows the active mandates and their fold` — in document order after `[data-mandate-more]` (or `[data-mandates]` without a fold); `AC4 - Terminés omitted when empty`; `AC4 - empty state only without any card` (ended only: no empty state; neither: the empty state);
  - `AC5 - triage counts ignore ended mandates` — the header counts are unchanged by ended cards;
  - `AC9 - Offres intro follows the configured days` — `endedDays = 7`: *Les offres terminées restent visibles 7 jours après leur fin.* (replace the existing 3-day assertion), and 5 renders *5 jours*;
  - `AC10 - no banner without ended mandates` — no `[data-mandates-unavailable]` when only the ended read failed.
- [ ] **Step 2: implement.** `fragments/mandate-card.html`: extract the head's title block and the facts `dl` into fragments, used by `mandateCard(m)` (unchanged `h3` output) and a new `endedMandateCard(m)` (`h4` title, neutral tag, the facts, the `visit-card__when` calendar line with `[data-mandate-closed-on]`, nothing else), after the prototype's markup for 313 / 311. `index.html`: after the fold `details`, the `visit-group` `[data-mandate-group=ended]` with `h3.visit-group__title` *Terminés* and `ul.assignments` of `endedMandateCard`, `th:unless` empty; the empty-state condition becomes `#lists.isEmpty(mandates) and #lists.isEmpty(endedMandates) and !mandatesUnavailable`; the *Offres* intro becomes (escaped `th:text`, never `th:utext`) `th:text="|Les négociations reçues et envoyées. Les offres terminées restent visibles ${endedDays} jours après leur fin.|"` keeping the non-breaking space before *fin* (`\u00a0`) as today; update the template's header comment (the mandates' *Terminés* and the visits' window: the configured days, no more 72 h). Thymeleaf comments only (`<!--/* … */-->`).
- [ ] **Step 3:** run the module's full suite (`mvn -pl modules/ndopify-partner-central -am verify`), then `mvn -pl modules/ndopify-server -am verify`; commit `feat(npc): show the Terminés mandates on the home` (`Refs #732`).
- [ ] **Step 4:** compare the rendered home (local run, `mvn spring-boot:run`) with the prototype at 390 and 1440 px: group order, words, date line, no horizontal scroll.

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so no runner runs on TEST: the browser checks are `manual` with that reason, the rest is pinned by the repository's tests (`covered`). Run the manual checks on TEST after the deployment, signed in as a verified agent, with the approved prototype open for comparison; create the ended mandates for the check yourself (close a deal or cancel a mandate of your own), with a name unique to the run.

```yaml
- ac: AC1
  type: manual
  title: A recently closed mandate shows read-only in Terminés
  expect:
    - On the Espace agent home, Mes mandats shows a group headed Terminés after the active mandates and their fold.
    - A mandate closed within the last 7 days appears there with the status tag Clôturé and the line "Clôturé le <date>" in the tenant date format with the year.
    - Its client name links to /mandates/<id>; the card has no button, no form, no listing line and no activity line.
  note: no runner on — the profile configures no qa.ui; needs a signed-in agent with a recently closed mandate and a browser.
  prototype: docs/prototype/partner-central/v2/index.html

- ac: AC2
  type: manual
  title: A recently cancelled mandate shows read-only in Terminés
  expect:
    - A mandate cancelled within the last 7 days appears in Terminés with the status tag Annulé and the line "Annulé le <date>" in the tenant date format with the year.
    - Its client name links to /mandates/<id>; the card has no button or form.
  note: no runner on — the profile configures no qa.ui; needs a signed-in agent who cancels a mandate and a browser.
  prototype: docs/prototype/partner-central/v2/index.html

- ac: AC3
  type: covered
  title: The grace window, statuses and newest-closed ordering are exact
  note: HomeGraceTest, MandateCardsTest and SearchEndedMandateEndpointTest pin the inclusive now − N days boundary, CLOSED / CANCELLED only, a missing closedAt and the order; nothing on TEST changes the arithmetic.

- ac: AC4
  type: covered
  title: Terminés follows the active mandates and is omitted when empty
  note: HomeTemplateTest pins the group after the fold, its omission when empty and the empty state only when both lists are empty; the rendering is the template's alone.

- ac: AC5
  type: covered
  title: Active mandates, the fold and the counts ignore ended mandates
  note: HomeControllerTest and HomeTemplateTest pin the five-card preview, the fold label and the header counts on active mandates only.

- ac: AC6
  type: covered
  title: GET /v1/mandates?closed-from= selects the recently ended mandates
  note: SearchEndedMandateEndpointTest calls the endpoint against MySQL (inclusive boundary, other statuses, no-parameter behaviour, agent and tenant scope) and NdMandateClientTest pins the request Partner Central sends.

- ac: AC7
  type: manual
  title: Ended offers stay 7 days on the home
  expect:
    - An offer of the agent that ended 4 to 6 days ago still shows in Offres with its ended pill.
    - An offer that ended more than 7 days ago is not shown.
  note: no runner on — the profile configures no qa.ui; the window is TEST's configuration (ndopify.offer.home.ended-days), which only the deployed environment shows.

- ac: AC8
  type: manual
  title: Expired and completed visits stay 7 days on the home
  expect:
    - A visit that expired or was completed 4 to 6 days ago shows in Expirées or Terminées of the Visites section.
    - A visit that ended more than 7 days ago is not shown.
  note: no runner on — the profile configures no qa.ui; the window is TEST's configuration (ndopify.partner-central.home.ended-days), which only the deployed environment shows.

- ac: AC9
  type: manual
  title: The Offres intro says 7 jours
  expect:
    - The Offres section's intro reads "Les négociations reçues et envoyées. Les offres terminées restent visibles 7 jours après leur fin."
  note: no runner on — the profile configures no qa.ui; the copy follows TEST's configured value, which the repository's tests (configured days 5 and 7) cannot see.
  prototype: docs/prototype/partner-central/v2/index.html

- ac: AC10
  type: covered
  title: A failed ended read only drops Terminés
  note: HomeControllerTest and HomeTemplateTest pin the empty ended list on a RestClientException, the unchanged active cards and the absence of a banner; TEST cannot fail the read on demand.
```
