# Matcher Considers a Rental's Lease Term — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** For a rental pair, the matcher adds a lease-term partial score with a weight of 0.05. The partial is the shorter term divided by the longer, and 1.0 when either side has no term. Rentals get their own weight set. Partner Central's match cards and the public proposition page word the term.

**Architecture:** `Matcher` computes `leaseTerm` and `MatchScore` sums it with a rental weight set. The weight set is chosen by a `rental` flag, the same way the `building` flag picks the building weights. `MatchService` stores the partial in a new `T_MATCH.lease_term_score` column, and the DTO exposes it as `Match.leaseTermScore`. `ListingSummary.leaseTerm` carries the listing's effective term (its own, else its mandate's) to Partner Central. `MatchRules.fit` and `MatchPages` add one wording line each.

**Tech Stack:** Kotlin, Spring Boot, JPA + Flyway (MySQL), Thymeleaf, JUnit 5 + `kotlin.test`, mockito-kotlin, `TestRestTemplate` endpoint tests, standalone MockMvc.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/446. The enriched story is the design artifact.

**Approved prototype (on the default branch with this plan). Port it; don't design it again:**

- `modules/ndopify-partner-central/src/main/html/v2/assets/js/partner-central.js`, `mandate.html?id=204`. The lease line comes last in *Pourquoi ce bien ?*: *Bail de 12 mois, comme demandé* (check), card 9003 *Bail de 6 mois au lieu de 12* (gap), card 9002 *Durée du bail non précisée* (gap). Mandate 201 (no term) and the sales show no line.
- `modules/ndopify-web/src/main/html/v2/proposition.html`. The rental *Pourquoi ce logement ?* list ends with *Bail de 12 mois, comme demandé*, after the availability line. `?lease=other` shows no line. The `.proposal__fit[hidden]` CSS rule is a prototype-only fix and is not ported.
- The #446 records in both `README.md` files hold the states, the journey and the critique.

The UI changes no template. Both pages render their fit lines from a list that the rules object builds, so the prototype is ported in Tasks 4 and 5 (the wording). Those tasks come after the contract they read (Tasks 1–3).

## Global Constraints

- **Modules and order:** `ndopify-dto` (Task 1, released first), then `ndopify-server` (Tasks 2–3), then `ndopify-partner-central` (Task 4) and `ndopify-web` (Task 5), on the released DTO. `ndopify-web-core` and `ndopify-esignature` are untouched.
- **API-3 / API-5 / DRY-4:** the contract change is additive: `Match.leaseTermScore: Double = 1.0` and `ListingSummary.leaseTerm: Int? = null`. Release `ndopify-dto` 0.0.123 through `ndopify-dto-main.yml`, then bump `<ndopify-dto.version>` in the root `pom.xml` before Tasks 2–5 use the fields (see *Versioning and Release* in `modules/ndopify-dto/CLAUDE.md`).
- **DATA-1 / DATA-2 / DATA-3:** add a new script, `V31_0__match-lease-term-score.sql`, with `lease_term_score DOUBLE NOT NULL DEFAULT 1 AFTER levels_score`. Never edit an applied script. Existing rows read 1.0, which is right both before and after the deploy.
- **Weights (verbatim):** a rental pair (`search.listingType == RENTAL`) uses neighbourhood 0.30, price 0.25, rooms 0.15, amenities **0.10**, availability 0.10, furniture 0.05 and **lease term 0.05**. Every other pair keeps its current weights: today's six, or the building set for a building sold as a whole.
- **Partial (verbatim):** `min(search, listing) / max(search, listing)`. It is 1.0 when either term is missing or ≤ 0, and for any non-rental pair. The listing's term is `listing.leaseTerm ?: listing.mandate.leaseTerm`. **Never a rule-out:** no new `MatchRuleOut`.
- **KISS-5 / DRY-1:** the weights are `Matcher` constants next to the existing ones, and the effective listing term has one home, `ListingEntity.effectiveLeaseTerm()`, used by `Matcher` and `ListingMapper`. Do not copy the fallback to `ListingCoBrokerageService` in this story. Making it use the helper is allowed, but is not required.
- **SOC-1 / SOC-4:** scoring stays in `Matcher` / `MatchScore`, storage in `MatchService`, wording in `MatchRules` (Partner Central) and `MatchPages` (ndopify-web).
- **Copy (verbatim):** Partner Central shows *Bail de N mois, comme demandé* (check), *Bail de N mois au lieu de M* (gap), and *Durée du bail non précisée* (gap) when only the listing has no term. The public page shows *Bail de N mois, comme demandé*. *mois* never takes an *s*.
- **WEB-1:** both lines are rendered on the server. No script is involved.
- **TEN-2:** there are no new queries. The match job already runs in each tenant's context.
- **TDD-2 / TDD-3:** use `kotlin.test` assertions, prove `MatcherTest` case by case, and run the endpoint tests against MySQL.
- **YAGNI-1:** no veto and no tolerance band. The ±1-month rule-out was discussed and deferred as a possible follow-up. No co-brokerage e-mail change, and no matching on advance, deposit or notice.
- **DOC-3:** update the match bullet of `modules/ndopify-server/CLAUDE.md` (Task 3), the *Pourquoi ce bien ?* bullet of `modules/ndopify-partner-central/CLAUDE.md` (Task 4), the *Pourquoi ce logement ?* bullet of `modules/ndopify-web/CLAUDE.md` (Task 5), and the `Matcher` / `MatchScore` KDoc (Task 2), each in the same PR as its behaviour.

## Review Focus

- **A sale pair's score must not move.** A SALE pair, a building sale included, gets `leaseTerm = 1.0` and today's total, even when both mandates carry a stray `leaseTerm`. Pinned in Task 2 (`sale pair ignores lease terms`).
- **Missing or nonsensical terms.** A `null`, `0` or negative term on either side is neutral (1.0) and never divides by zero. A listing with no term of its own falls back to its mandate's. Pinned in Task 2.
- **A rental's amenities now weigh 0.10, not 0.15.** A rental with every partial at 1.0 still totals 1.0 (the weights sum to 1). Pinned in Task 2 (`rental weights sum to one`).
- **Re-scoring existing rows.** The daily rematch re-scores ACTIVE rental rows with the new weights. A row near `min-score` (0.5) may drop out, which deletes it for own inventory and keeps it for co-brokerage (sticky), exactly as today. Rows in other statuses are not touched. No new code: Task 3 pins that the stored `leaseTermScore` is updated on a re-run.
- **Partner Central's wording on an accepted interest.** A pair the customer asked for (`scoreInterest`, no rule) can have any gap, such as *Bail de 1 mois au lieu de 12*. A search without a term gets no line. Pinned in Task 4.

---

### Task 1: `ndopify-dto` — `Match.leaseTermScore`, `ListingSummary.leaseTerm`, release

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/match/dto/Match.kt` (after `levelsScore`)
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/listing/dto/ListingSummary.kt` (after `availableFrom`)
- Modify: `pom.xml` (`<ndopify-dto.version>`, after the release)

**Interfaces:**
- Produces: `Match.leaseTermScore: Double = 1.0`. Its KDoc reads: "Closeness of a rental's lease terms, shorter / longer; 1.0 when either side states none, or for any other pair."
- Produces: `ListingSummary.leaseTerm: Int? = null`. Its KDoc reads: "In months: the listing's own, else its mandate's."

- [ ] **Step 1:** Add both fields with the defaults above. `ndopify-dto` has no tests, so run `cd modules/ndopify-dto && mvn verify` and expect BUILD SUCCESS.
- [ ] **Step 2:** Commit `feat(dto): add the match's lease-term score and the listing summary's lease term` with `Refs #446`, and push to `main` (the developer's release flow). Wait for `ndopify-dto-main.yml` to tag `ndopify-dto-0.0.123`.
- [ ] **Step 3:** Set `<ndopify-dto.version>0.0.123</ndopify-dto.version>` in the root `pom.xml`, and commit it as `fix dependencies: ndopify-dto 0.0.123`.

### Task 2: `ndopify-server` — the lease-term partial and the rental weights

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/Matcher.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchScore.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/domain/ListingEntity.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/service/MatcherTest.kt`

**Interfaces:**
- Produces: `Matcher.WEIGHT_RENTAL_AMENITIES = 0.10` and `Matcher.WEIGHT_LEASE_TERM = 0.05`.
- Produces: `MatchScore.leaseTerm: Double = 1.0` and `MatchScore.rental: Boolean = false`. `total` uses the rental set when `rental` is true: neighbourhood, price, rooms, `WEIGHT_RENTAL_AMENITIES` × amenities, availability, furniture and `WEIGHT_LEASE_TERM` × leaseTerm, times `type`. `building` keeps precedence, although a building pair is always a SALE.
- Produces: `ListingEntity.effectiveLeaseTerm(): Int?`, which returns `leaseTerm ?: mandate.leaseTerm`.

- [ ] **Step 1: Write the failing tests** in `MatcherTest`, building on its existing rental fixtures (search and listing RENTAL, same city, all other partials 1.0):
  - `rental lease term - same term scores one`: search 12, listing 12 → `leaseTerm == 1.0`, `rental == true`, `total == 1.0`.
  - `rental lease term - half the term`: search 12, listing 6 → `leaseTerm == 0.5`, `total == 1.0 - 0.05 * 0.5` (with `assertEquals(…, …, 1e-9)`).
  - `rental lease term - twice the term`: search 12, listing 24 → `leaseTerm == 0.5`.
  - `rental lease term - shortest against a year`: search 1, listing 12 → `leaseTerm == 1.0 / 12`.
  - `rental lease term - listing falls back to its mandate`: listing `leaseTerm = null`, its mandate 6, search 12 → `leaseTerm == 0.5`.
  - `rental lease term - missing term is neutral`: search `null` → 1.0; listing and its mandate `null` → 1.0; search `0` → 1.0. Never `RuledOut` (`rule(...) == null`).
  - `rental weights - amenities weigh a tenth`: rental, one amenity requested and missing (amenities 0.0), every other partial 1.0 → `total == 0.90`.
  - `rental weights sum to one`: assert `0.30 + 0.25 + 0.15 + WEIGHT_RENTAL_AMENITIES + 0.10 + 0.05 + WEIGHT_LEASE_TERM == 1.0` (±1e-9).
  - `sale pair ignores lease terms`: SALE search 12 and listing 6 → `leaseTerm == 1.0`, `rental == false`, total unchanged from the same pair with no terms. The same holds for a SALE `BUILDING`↔`BUILDING` pair.
  - `interest score carries the lease term`: `scoreInterest` on rental 12 vs 3 → `leaseTerm == 0.25`.
- [ ] **Step 2:** Run `cd modules/ndopify-server && mvn test -Dtest=MatcherTest`. Expect a compilation FAIL on `leaseTerm` / `rental`.
- [ ] **Step 3: Implement.** Add `effectiveLeaseTerm()` with a one-line KDoc. In `Matcher.partials`, set `rental = search.listingType == ListingType.RENTAL` and `leaseTerm = if (rental) leaseTerm(search.leaseTerm, listing.effectiveLeaseTerm()) else 1.0`, where `private fun leaseTerm(wanted: Int?, offered: Int?): Double` returns 1.0 unless both are > 0, and otherwise `min / max`. Add the constants and the third branch of `MatchScore.total`. Update the KDoc of `Matcher` (the score paragraph: the rental weight set and the lease term, which is never a rule-out) and of `MatchScore`.
- [ ] **Step 4:** Run `mvn test -Dtest=MatcherTest` and expect PASS, then `mvn test -Dtest='Match*Test'` and expect PASS (existing totals for sales are unchanged; fix any rental-total assertion that encoded the 0.15 amenities weight, and note it in the PR).
- [ ] **Step 5:** Commit `feat(server): score a rental's lease term in the matcher` with `Refs #446`.

### Task 3: `ndopify-server` — store and expose the score, the listing summary's term, docs

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V31_0__match-lease-term-score.sql`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/domain/MatchEntity.kt` (`leaseTermScore: Double = 1.0` after `levelsScore`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/service/MatchService.kt`: `store`, `proposed` and `accepted` set `leaseTermScore = score.leaseTerm`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/match/server/mapper/MatchMapper.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/mapper/ListingMapper.kt` (`toListingSummary`: `leaseTerm = entity.effectiveLeaseTerm()`)
- Modify: `modules/ndopify-server/CLAUDE.md` (the match bullet)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/match/server/endpoint/RunMatchEndpointTest.kt`, `GetMatchEndpointTest.kt`, `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/SearchListingEndpointTest.kt`, and their SQL fixtures

**Interfaces:**
- Consumes: `MatchScore.leaseTerm` and `ListingEntity.effectiveLeaseTerm()` (Task 2), and the DTO fields (Task 1).

- [ ] **Step 1: Write the failing tests:**
  - `RunMatchEndpointTest`: an APPROVED rental search with `lease_term = 12` and a published rental listing of the same agent with `lease_term = 6`. After `POST /v1/matches/run?mandate-id=`, `GET` the match: `leaseTermScore == 0.5`. Seed an existing ACTIVE row of that pair with `lease_term_score = 1`; after the run it reads 0.5 (re-scored).
  - `GetMatchEndpointTest`: an existing fixture row without the column set reads `leaseTermScore == 1.0`.
  - `SearchListingEndpointTest`: a listing with `lease_term = NULL` whose mandate has `lease_term = 6` → summary `leaseTerm == 6`; a listing with its own 24 → 24.
- [ ] **Step 2:** Run `mvn test -Dtest='RunMatchEndpointTest,GetMatchEndpointTest,SearchListingEndpointTest'` (needs local MySQL). Expect FAIL.
- [ ] **Step 3: Implement.** The migration is `ALTER TABLE T_MATCH ADD COLUMN lease_term_score DOUBLE NOT NULL DEFAULT 1 AFTER levels_score;`, then the entity field, the three copies in `MatchService` and the two mappers. In `CLAUDE.md`'s match bullet, state the rental weight set (amenities 0.10, lease term 0.05), the partial (shorter / longer, 1.0 when either side states none, never a rule-out, the listing's own term else its mandate's), `leaseTermScore` (`T_MATCH`, `V31_0`), and that `ListingSummary.leaseTerm` is the effective term.
- [ ] **Step 4:** Run the same tests and expect PASS, then `mvn verify` for the module and expect BUILD SUCCESS (ktlint and the coverage gate).
- [ ] **Step 5:** Commit `feat(server): store and expose the match's lease-term score` with `Refs #446`.

### Task 4: `ndopify-partner-central` — the lease line in *Pourquoi ce bien ?*

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRules.kt`
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (the *Pourquoi ce bien ?* bullet)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/match/MatchRulesTest.kt` (fixtures in `MatchFixtures.kt`)

**Interfaces:**
- Consumes: `Match.leaseTermScore`, `ListingSummary.leaseTerm` and `Mandate.leaseTerm`.
- Produces: `private fun leaseTerm(match: Match, mandate: Mandate, listing: ListingSummary): FitLine?`, appended last to the non-building branch of `fit`, for a rental only.

- [ ] **Step 1: Write the failing tests** (`fit(...)` last line):
  - `fit - rental same lease term`: mandate RENTAL 12, listing 12, score 1.0 → last line `FitLine(true, "Bail de 12 mois, comme demandé")`.
  - `fit - rental other lease term`: mandate 12, listing 6, score 0.5 → `FitLine(false, "Bail de 6 mois au lieu de 12")`.
  - `fit - rental listing without lease term`: mandate 12, listing `null` → `FitLine(false, "Durée du bail non précisée")`.
  - `fit - rental one month`: mandate 12, listing 1 → `"Bail de 1 mois au lieu de 12"`.
  - `fit - rental search without lease term`: mandate `null` → no line starting with `Bail` or `Durée du bail`.
  - `fit - sale has no lease line`: SALE mandate 12, listing 12 → no lease line. The same holds for a building sale.
- [ ] **Step 2:** Run `cd modules/ndopify-partner-central && mvn test -Dtest=MatchRulesTest`. Expect FAIL.
- [ ] **Step 3: Implement** `leaseTerm(...)`. It returns null unless the listing type is RENTAL (`!FindPropertyRules.isSale(...)`) and `mandate.leaseTerm` is set. It returns the gap line when `listing.leaseTerm` is null, *comme demandé* when `match.leaseTermScore >= FULL`, and *au lieu de* otherwise. Add `fun months(count: Int): String = "$count mois"` next to `rooms`/`units`. Update `fit`'s KDoc (lease term last, rental only) and the module `CLAUDE.md` bullet.
- [ ] **Step 4:** Run `mvn test -Dtest='Match*Test'` and expect PASS (`MatchViewsTest` renders the list unchanged), then `mvn verify` and expect BUILD SUCCESS.
- [ ] **Step 5:** Commit `feat(npc): word a rental match's lease term` with `Refs #446`.

### Task 5: `ndopify-web` — the lease reason in *Pourquoi ce logement ?*

**Files:**
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/match/MatchPages.kt` (the fit reasons, around the non-building `listOfNotNull`)
- Modify: `modules/ndopify-web/CLAUDE.md` (the *Pourquoi ce logement ?* bullet)
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/match/MatchPagesTest.kt` and `MatchTemplateTest.kt`

**Interfaces:**
- Consumes: `Match.leaseTermScore`, `Mandate.leaseTerm` and `Listing.leaseTerm` (the listing's own term).

- [ ] **Step 1: Write the failing tests:**
  - `MatchPagesTest` `fit - rental same lease term`: rental mandate 12, listing 12, `leaseTermScore = 1.0` → the last reason is `"Bail de 12 mois, comme demandé"`, after the availability reason.
  - `fit - rental other lease term`: listing 6, score 0.5 → no reason contains `Bail`.
  - `fit - rental listing without own term`: listing `null`, score 1.0 → no lease reason.
  - `fit - rental search without lease term`: mandate `null` → no lease reason.
  - `fit - sale has no lease reason`: SALE 12/12 → none.
  - `MatchTemplateTest`: the rendered rental page lists `Bail de 12 mois, comme demandé` in `.proposal__fit`.
- [ ] **Step 2:** Run `cd modules/ndopify-web && mvn test -Dtest='MatchPagesTest,MatchTemplateTest'`. Expect FAIL.
- [ ] **Step 3: Implement.** In the non-building, non-sale list, after `availability`, add `mandate.leaseTerm?.takeIf { !sale && match.leaseTermScore == 1.0 && listing.leaseTerm == it }?.let { "Bail de $it mois, comme demandé" }`. Update the KDoc paragraph on *Pourquoi ce logement ?* and the module `CLAUDE.md` bullet.
- [ ] **Step 4:** Run `mvn test -Dtest='Match*Test'` and expect PASS, then `mvn verify` and expect BUILD SUCCESS.
- [ ] **Step 5:** Commit `feat(web): say when a proposal's lease term is the one searched` with `Refs #446`.
