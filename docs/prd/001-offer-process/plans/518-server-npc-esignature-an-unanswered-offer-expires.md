# An Unanswered Offer Expires — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An offer transmitted to the owner gets a deadline of `ndopify.offer.owner.ttl-days` (seven days) from the transmission, shown as a date only; past it, A, B and the customer's link read *Expirée*, the owner can no longer decide, B may still relay a refusal he heard, and A can make a new offer on the same property, signed again by the buyer.

**Architecture:**
- `ndopify-dto` gains the additive `Offer.ownerDeadline` / `OfferSummary.ownerDeadline` and is released first.
- `ndopify-server` stores the owner deadline (`T_OFFER.owner_deadline`), sets it in the two handoff transitions to `WITH_OWNER`, extends `OfferStatuses.isLate` and the existing expiry job to the owner stage, refuses the owner's late answer under the lock, makes the owner-stage expired offer readable and relayable for B, and adds the `OWNER_EXPIRED` notification.
- `ndopify-partner-central` renders the owner deadline on A's and B's open states and the received/search thread rows, the expired pages, the freed match card and the relay after expiry; `ndopify-esignature` renders the deadline on the owner's review and the shared *Cette offre a expiré* state.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, Flyway on MySQL 8, Thymeleaf 3, MJML mail templates, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, `MockRestServiceServer`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/518 — the enriched story is the design artifact (AC-1 to AC-12, *Decisions taken in grooming*, *Assumptions*, *Prototype (approved 2026-12-06)*). Product input: `docs/prd/001-offer-process/README.md` (§5.7, §6 *Refuse or expire*). Approved prototype (2026-12-06, on the default branch with this plan — the baseline to port, never design again): `docs/prd/001-offer-process/prototype/` — `offer-a.html` (`with-owner`, `with-owner-own`, `relay-form-own`, `expired`), `offer-b.html` (`with-owner`, `with-owner-sale`, `relay-form`, `relay-form-sale`, `expired`), `offer-customer.html` (`owner-review`, `owner-review-sale`, `expired`), `mandate-listing.html` (`offers`), `mandate-search.html` (`offers`), `index.html`, `README.md`. The #514/#515/#516/#517/#520 states are the approved baseline and are not redesigned.

## File Structure

- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/Offer.kt`, `OfferSummary.kt` — the owner deadline.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/` — `domain/OfferEntity.kt`, `domain/OfferStatuses.kt`; `dao/OfferRepository.kt`; `service/OfferHandoffService.kt`, `service/OfferAnswerService.kt`, `service/OfferAcceptanceService.kt`, `service/OfferService.kt`; `mapper/OfferMapper.kt`; `event/OfferAnsweredEvent.kt`; `mail/OfferAnsweredMailet.kt`; `bot/OfferAnsweredBotlet.kt`; `job/OfferJobs.kt`.
- `modules/ndopify-server/src/main/resources/db/migration/common/` — a new `V36_0__offer-owner-deadline.sql` (next free at implementation; never edit `V33_0`/`V34_0`/`V35_0`).
- `modules/ndopify-server/src/main/resources/application.yml`, `mail/offer/answered.mjml`.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/` — `OfferView.kt`, `OfferViews.kt`, `ReceivedOfferView.kt`, `ReceivedOfferViews.kt`, `MandateOfferViews.kt`, `ReceivedOfferController.kt`.
- `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`, `received.html`, `fragments/mandate-offers-received.html`; `src/main/html/v2/offer/show.html`, `v2/offer/received.html`, `v2/mandate.html`, `v2/README.md`, `v2/assets/js/partner-central.js` (the fixtures/state switch).
- `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignView.kt`, `OfferSignViews.kt`; `src/main/resources/templates/offer.html`; `src/main/html/offer.html`, `src/main/html/README.md`.
- Tests: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/{endpoint,service,job,mapper,mail,bot}/...`; `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/...`; `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/...`.
- Module docs: `modules/ndopify-server/CLAUDE.md`, `modules/ndopify-partner-central/CLAUDE.md`, `modules/ndopify-esignature/CLAUDE.md`.

**Acceptance criteria → tests:**

| AC | Pinned by |
|---|---|
| AC-1 | Task 3 `TransmitOfferEndpointTest` (`sets the owner deadline`), `ForwardOfferEndpointTest` (`own inventory gets the owner deadline`), `OfferMapperTest`; Task 6 `OfferViewsTest` (`with-owner carries the owner deadline`), `ReceivedOfferViewsTest`, `MandateOfferViewsTest`; Task 7 `OfferSignViewsTest` (`owner review carries the deadline`) |
| AC-2 | Task 4 `GetOfferEndpointTest` (`a late owner offer reads expired for A`); Task 6 `OfferViewsTest`, `OfferTemplateTest` (`expired by the owner`, `Délai dépassé le`, `Faire une nouvelle offre`) |
| AC-3 | Task 4 `SearchOfferEndpointTest`, `GetOfferEndpointTest` (B read); Task 6 `ReceivedOfferViewsTest`, `ReceivedOfferTemplateTest`, `MandateTemplateTest` |
| AC-4 | Task 5 `ApproveOfferEndpointTest` / `RefuseOfferByOwnerEndpointTest` (late); Task 7 `OfferSignViewsTest`, `OfferSignTemplateTest` |
| AC-5 | Task 5 `ApproveOfferEndpointTest` / `RefuseOfferByOwnerEndpointTest` (`409 OFFER_EXPIRED`, nothing written), `OfferAcceptanceTest`; Task 7 `OfferSignControllerTest` |
| AC-6 | Task 5 `ExpireOfferTest`, `OfferJobsTest`, `OfferAnsweredNotifierTest`, `OfferAnsweredMailetTest`, `OfferAnsweredBotletTest` |
| AC-7 | Task 4 `CreateOfferEndpointTest` (`a new offer after the expiry`); Task 6 `OfferViewsTest` (`reoffer after expiry`), `OfferTemplateTest`, `MandateTemplateTest` |
| AC-8 | Task 4 `RelayOfferRefusalEndpointTest` (`relays after the owner's expiry`); Task 5 `ExpireOfferTest` (relay race); Task 6 `ReceivedOfferTemplateTest`, `OfferTemplateTest` |
| AC-9 | Task 4 `SearchOfferEndpointTest` (`a buyer-stage expiry is not received`), `GetOfferEndpointTest` (B 403); Task 5 `RelayOfferRefusalEndpointTest` (buyer-stage 409) |
| AC-10 | Tasks 4–5 access tests (search agent, listing agent, owner, admin, another tenant); Task 6 controller tests |
| AC-11 | Task 1 and Tasks 6–7 template tests (no JS, words, tenant date, 390 px), Task 8 manual walk |
| AC-12 | Task 5 `OfferAnsweredMailetTest`/`OfferAnsweredBotletTest` (`never a figure`, no contact); Task 6/7 `OfferTemplateTest`, `ReceivedOfferTemplateTest`, `OfferSignTemplateTest` |

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-partner-central`, `modules/ndopify-esignature`. `ndopify-web`, `ndopify-web-core` and `DESIGN.md` are untouched; `Shared code: ndopify-dto`.
- **API-1, API-2, API-3, API-4, API-5:** additive DTO fields with defaults; no new status, endpoint or error code (`EXPIRED`, `OFFER_EXPIRED`, `OFFER_NOT_RELAYABLE` keep their meanings); no entity, foreign id, contact or storage detail reaches a DTO; the DTO is released and `<ndopify-dto.version>` bumped before the server and the web apps build against it.
- **DATA-1, DATA-2, DATA-3, DATA-4:** one new forward-only migration (the next free version at implementation), an additive nullable `T_OFFER.owner_deadline DATETIME` and the index its query needs (`(tenant_id, status, owner_deadline)`); the previous release ignores the column. Never edit an applied script.
- **TEN-1, TEN-2, TEN-3, TEN-5, TEN-6:** `OfferEntity` stays `@TenantId`; the job sets `TenantContext` per tenant; a foreign offer is not found; every endpoint test includes a second tenant.
- **AUTH-2, AUTH-3, AUTH-4, AUTH-6, AUTH-7, TRUST-1:** A reads its search mandate's offers, B reads the offers its listing received, the owner answers from the e-signature portal with a JWT whose party is the listing mandate customer's; an admin reads, never acts; refusals do not confirm existence; the web apps decide nothing from an unverified token.
- **SEC-1, SEC-4, SEC-5:** validate the status, version, deadline, reason and comment at the boundary; no personal data, evidence, link id or figure in a log or an error; errors name a code and a parameter, never a value.
- **PRIV-2, PRIV-4, PRIV-6, PRIV-7, PRIV-13, PRIV-19:** B and the owner read the frozen projection only (no buyer contact, identity document, file, page, path or URL); no contact or figure in a notification subject/body; fixtures are synthetic.
- **SOC-1, SOC-4; DRY-1, DRY-4:** one owner deadline, one `isLate`, one received definition, one status→tag map, one `TenantFormatter`; the shared contracts live in the released module, never a copy.
- **KISS-1, KISS-5, YAGNI-1, YAGNI-2:** one deadline, one job, the existing notifier; no new status, page, component, notification channel, per-tenant setting, re-offer shortcut or owner reminder.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-7:** write the failing test first and report the red → green sequence; assert behaviour through endpoints, services, controllers, rendered templates and pure rules; `kotlin.test` and mockito-kotlin only; a regression test for the late-answer guard.
- **DOC-2, DOC-3:** the services' KDoc lists their error codes in check order; the touched module docs change in the same PR; feature behaviour stays in KDoc/tests/plan, not in the agent instruction files.
- **BIND-1:** the repository has no data-classification or provider register to update; say so in the PR, do not invent one.
- **OPS-1, OPS-7, OPS-9, OPS-10, OPS-12:** the expiry job keeps its bounded batch, per-tenant loop and per-offer transaction; it is idempotent and resumable; every transition is guarded by its status and deadline under the offer's lock.
- **WEB-1, WEB-2, WEB-3, WEB-5; A11Y-1..A11Y-5; DS-1..DS-6:** every page and action works without JavaScript; one column at 390 px; every date through `TenantFormatter`; the status is carried by its word; port the approved states and copy, reuse their alerts, badges, info lists and panels; no new component, hex, size or token.
- **Formatting (DRY-1):** all dates and amounts go through the module's `TenantFormatter`; the owner deadline is a date only, never a countdown; no hard-coded pattern or currency.

## Review Focus

1. **One `EXPIRED` status, two sides.** B's read, received thread and relay must accept only an offer that reached the owner (`transmittedAt != null`); a buyer-stage expired offer reaching B is a leak and a wrong action. Pinned by Task 4's `SearchOfferEndpointTest` and `GetOfferEndpointTest`, Task 6's `ReceivedOfferViewsTest`.
2. **The owner's late answer.** Approve and refuse-by-owner re-check the owner deadline under the offer's lock, not only the stored status; a late `WITH_OWNER` offer must 409 `OFFER_EXPIRED` and write nothing. Pinned by Task 5's `ApproveOfferEndpointTest` / `RefuseOfferByOwnerEndpointTest`, `OfferAcceptanceTest`, and Task 7's controller test.
3. **The expiry job and the three races.** The job, the owner's answer and B's relay lock the offer and re-check status and deadline; the loser gets the outcome, not a second write. Pinned by Task 5's `ExpireOfferTest` (`an answer racing the job`, `a relay racing the job`) and Task 4's `RelayOfferRefusalEndpointTest`.
4. **The relay after expiry.** Only an owner-stage expired offer is relayable; the refusal is recorded as the owner's, marked relayed with B's identity, no owner signature or QR; A reads it as *Refusée*. Pinned by Task 4's `RelayOfferRefusalEndpointTest` and Task 6's `ReceivedOfferTemplateTest` / `OfferTemplateTest`.
5. **The property is freed.** An expired offer no longer holds the listing: the match card offers *Faire une offre*, a new draft can be created on the same match and listing, and the expired offer keeps its number and signatures. Pinned by Task 4's `CreateOfferEndpointTest` and Task 6's `OfferViewsTest`.
6. **The DTO release and the read matrix.** The two fields are additive; the DTO is released before the server builds; no entity or foreign id leaks. Pinned by Task 2's release gate and Task 3's `OfferMapperTest`.
7. **The approved copy and tones.** A and B read *warning*, the customer page *info*; the open owner states show *Réponse attendue avant le* the deadline as a date, the expired states *Délai dépassé le*; the owner's sentence is *Le propriétaire n'a pas répondu à temps* on A/B and *Cette offre a expiré* on the link. Pinned by Task 1/6/7 template tests.
8. **The notification.** An owner-stage expiry tells A and B once (deduplicated), a relayed refusal tells A only; never a figure, comment or contact. Pinned by Task 5's `OfferAnsweredNotifierTest`, `OfferAnsweredMailetTest`, `OfferAnsweredBotletTest`.

---

### Task 1: Port the approved #518 delta into the standing prototypes

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`, `v2/offer/received.html`, `v2/mandate.html`, `v2/README.md`, `v2/assets/js/partner-central.js` (the fixtures and state switch).
- Modify: `modules/ndopify-esignature/src/main/html/offer.html`, `src/main/html/README.md`.

**Interfaces:**
- Consumes: the approved `docs/prd/001-offer-process/prototype/` — `offer-a.html` (`with-owner`, `with-owner-own`, `relay-form-own`, `expired`), `offer-b.html` (`with-owner`, `with-owner-sale`, `relay-form`, `relay-form-sale`, `expired`), `offer-customer.html` (`owner-review`, `owner-review-sale`, `expired`), `mandate-listing.html` (`offers`), `mandate-search.html` (`offers`).
- Produces: the standing markup Tasks 6–7 port; the prototype record of the #518 states.

- [ ] **Step 1:** In `v2/offer/show.html` (and the `partner-central.js` fixture/state switch), add the owner deadline row to the open `with-owner` and `with-owner-own` states (*Réponse attendue avant le* `<date>`) and the owner `expired` state from `offer-a.html?state=expired` (*Expirée*, *Le propriétaire n'a pas répondu à temps*, *Délai dépassé le* `<date>`, *Faire une nouvelle offre*, the transmission date). Keep the #515 buyer-expired and the #516 states.
- [ ] **Step 2:** In `v2/offer/received.html`, add the deadline to `with-owner`, `with-owner-sale`, `relay-form` and `relay-form-sale`, and the `expired` state from `offer-b.html?state=expired` (*Expirée*, *Délai dépassé*, *Votre propriétaire n'a pas répondu à temps*, *Délai dépassé le* `<date>`, *Déclarer le refus de mon client*, the transmission date, no *Transmettre*).
- [ ] **Step 3:** In `v2/mandate.html`, add the listing side's deadline row (*Georges Nkoulou · réponse attendue avant le 18 déc. 2026*) and the expired row (*Ariane Tchouta · délai dépassé le 15 déc. 2026*, *Expirée* warning), opening B's expired page; on the search side add the owner-expired row and the freed match card.
- [ ] **Step 4:** In `modules/ndopify-esignature/src/main/html/offer.html`, add *Réponse attendue avant le* `<date>` to `owner-review` / `owner-review-sale` and the shared buyer/owner `expired` state from `offer-customer.html?state=expired` (*Cette offre a expiré*, *Le délai est dépassé. Aucune réponse n'a été enregistrée.*, *Contactez votre agent…*, no action). Keep `buyer-expired`.
- [ ] **Step 5:** Update both standing prototypes' READMEs with the #518 record (states, no new component, the approved copy). Keep the badge blocks and existing structure.
- [ ] **Step 6:** Open `v2/offer/show.html?state=with-owner`, `v2/offer/show.html?status=EXPIRED`, `v2/offer/received.html?state=with-owner`, `v2/offer/received.html?state=expired`, `v2/mandate.html`, and the e-signature `offer.html?state=owner-review` / `?state=expired` at 390 px with JavaScript off; no build.
- [ ] **Step 7:** Commit `docs(npc, esignature): port the owner deadline and expired offer prototype` (`Refs #518`).

### Task 2: DTO — the owner deadline (release gate)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/Offer.kt`, `OfferSummary.kt`.

**Interfaces:**
- Consumes: `OfferStatus.EXPIRED`, `Offer.transmittedAt`, `OfferSummary.modifiedAt`.
- Produces:
  - `Offer.ownerDeadline: Date? = null` — KDoc: the date the owner must answer by, set when the offer is transmitted to him; null until then.
  - `OfferSummary.ownerDeadline: Date? = null` — KDoc: the owner's answer deadline; null until the offer reaches him.

- [ ] **Step 1:** Add `ownerDeadline: Date? = null` to `Offer` after `deadline`, and to `OfferSummary` after `deadline`, with the KDoc above.
- [ ] **Step 2:** `mvn -pl modules/ndopify-dto install`; the module has no tests.
- [ ] **Step 3:** Commit `feat(dto): expose the owner's deadline on an offer` (`Refs #518`), merge it to `main`, let `ndopify-dto-main.yml` release it, then bump `<ndopify-dto.version>` in the root `pom.xml` to the released version (a `fix dependencies` commit). **Do not start the server tasks before the release is on GitHub Packages.**

### Task 3: Server — the owner deadline at transmission

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferEntity.kt` (after `deadline`), `service/OfferHandoffService.kt`, `mapper/OfferMapper.kt`.
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V36_0__offer-owner-deadline.sql` (next free; never edit V33/V34/V35).
- Modify: `modules/ndopify-server/src/main/resources/application.yml`.
- Test: `src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/TransmitOfferEndpointTest.kt`, `ForwardOfferEndpointTest.kt`, `mapper/OfferMapperTest.kt`; `src/test/resources/db/test/offer/HandoffOfferEndpoint.sql` if the fixture needs the new column.

**Interfaces:**
- Consumes: `OfferHandoffService.transmit` / `forward` (the two paths to `WITH_OWNER`), `OfferRepository.save`, `Clock`.
- Produces: `OfferEntity.ownerDeadline: Date? = null`; `OfferHandoffService(..., @param:Value("\${ndopify.offer.owner.ttl-days}") private val ownerTtlDays: Long)`; both transitions set `ownerDeadline = Date(now.time + Duration.ofDays(ownerTtlDays).toMillis())`; `OfferMapper.toOffer`/`toSummary` map it.

- [ ] **Step 1: Write the failing tests.** `TransmitOfferEndpointTest` (`transmits and sets the owner deadline`: the stored `ownerDeadline` is `transmittedAt + 7 days`); `ForwardOfferEndpointTest` (`the own inventory sets the owner deadline`); `OfferMapperTest` (`maps the owner deadline on the offer and the summary`).
- [ ] **Step 2: Run them; expect failure** on the missing field / null deadline.
- [ ] **Step 3: Implement.** Add the entity field, the migration (`ALTER TABLE T_OFFER ADD COLUMN owner_deadline DATETIME NULL; CREATE INDEX I_OFFER_status_owner_deadline ON T_OFFER(tenant_id, status, owner_deadline);`), the `@Value` parameter and the two `ownerDeadline` assignments, and the mapper fields. Add `ndopify.offer.owner.ttl-days: 7` under `offer` in `application.yml` with the comment `The owner has 7 days from the transmission to answer, then it expires` (the test profile inherits it).
- [ ] **Step 4: Run the tests; expect pass.** Re-run the existing `SendOfferEndpointTest` / `OfferSendServiceTest` to prove the buyer deadline is untouched.
- [ ] **Step 5: Commit** `feat(server): give the owner a deadline at the transmission` (`Refs #518`).

### Task 4: Server — the late read, the received read and the relay after expiry

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/domain/OfferStatuses.kt`, `service/OfferService.kt`, `service/OfferHandoffService.kt`, `dao/OfferRepository.kt`.
- Test: `src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/GetOfferEndpointTest.kt`, `SearchOfferEndpointTest.kt`, `RelayOfferRefusalEndpointTest.kt`, `CreateOfferEndpointTest.kt`, `dao/OfferRepositoryTest.kt`; `src/test/resources/db/test/offer/OfferReceivedEndpoint.sql`, `HandoffOfferEndpoint.sql` (add an owner-stage expired offer and a buyer-stage expired offer).

**Interfaces:**
- Consumes: the `ownerDeadline` from Task 3, `OfferEntity.transmittedAt`, the existing received query, `OfferAccessService`.
- Produces:
  - `OfferStatuses.isLate(offer, now): Boolean` — `AWAITING_BUYER` past `deadline`, or `WITH_OWNER` past `ownerDeadline`.
  - `OfferStatuses.isReceived(offer): Boolean` — `status in RECEIVED`, or `EXPIRED` with `transmittedAt != null`.
  - `OfferRepository.findReceivedByListingId(listingId: Long, statuses: Collection<OfferStatus>, expired: OfferStatus, page: Pageable): List<OfferEntity>` and `countReceivedByListingId(...)`, with `(status in :statuses or (status = :expired and transmittedAt is not null))`.
  - `OfferHandoffService.relayRefusal` accepts `WITH_AGENT`, `WITH_OWNER`, or `EXPIRED` with `transmittedAt != null`; `OfferService.find` / `searchByListingMandate` / `countByListingMandate` use the received definition.

- [ ] **Step 1: Write the failing tests.** `GetOfferEndpointTest` (`a late owner offer reads expired for A`, `B reads the owner-stage expired offer`, `B does not read the buyer-stage expired offer`); `SearchOfferEndpointTest` (`the received thread lists the owner-stage expired offer`, `the received thread excludes the buyer-stage expired offer`); `RelayOfferRefusalEndpointTest` (`relays a refusal after the owner's expiry`, `refuses to relay a buyer-stage expired offer`); `CreateOfferEndpointTest` (`a new offer after the owner's expiry`); `OfferRepositoryTest` (the received query's two sides).
- [ ] **Step 2: Run them; expect failure.**
- [ ] **Step 3: Implement** `isLate`, `isReceived`, the received query/count, the service reads and the relay gate. Keep `RECEIVED` for the non-expired statuses; do not add `EXPIRED` to it blindly.
- [ ] **Step 4: Run the task tests and the existing offer endpoint suite; expect pass.**
- [ ] **Step 5: Commit** `feat(server): read and relay an owner-stage expired offer` (`Refs #518`).

### Task 5: Server — the expiry job, the late answer guard and the owner-expired notification

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/service/OfferAnswerService.kt`, `service/OfferAcceptanceService.kt`, `job/OfferJobs.kt`, `dao/OfferRepository.kt`, `event/OfferAnsweredEvent.kt`, `mail/OfferAnsweredMailet.kt`, `bot/OfferAnsweredBotlet.kt`.
- Modify: `modules/ndopify-server/src/main/resources/mail/offer/answered.mjml`.
- Test: `src/test/kotlin/com/wutsi/ndopify/offer/server/service/ExpireOfferTest.kt`, `service/OfferAcceptanceTest.kt`, `job/OfferJobsTest.kt`, `endpoint/ApproveOfferEndpointTest.kt`, `RefuseOfferByOwnerEndpointTest.kt`, `mail/OfferAnsweredMailetTest.kt`, `bot/OfferAnsweredBotletTest.kt`, `service/OfferAnsweredNotifierTest.kt`; `src/test/resources/db/test/offer/OwnerAnswerEndpoint.sql` (add an offer past its owner deadline).

**Interfaces:**
- Consumes: `isLate` (Task 4), `OfferAnsweredEvent`, `OfferAnsweredNotifier`, `TenantFormatter`.
- Produces:
  - `OfferOwnerOutcome.OWNER_EXPIRED` — the owner did not answer before the deadline.
  - `OfferAnswerService.expireDue(): Int` — AWAITING_BUYER and WITH_OWNER past their deadline, one transaction each.
  - `OfferAnswerService.expire(id): Boolean` — picks `OfferAnswerOutcome.EXPIRED` for the buyer stage and `OfferOwnerOutcome.OWNER_EXPIRED` for the owner stage.
  - `OfferAnswerService.approve` / `refuseByOwner` — after the status check, under the lock, 409 `OFFER_EXPIRED` when `isLate`; `OfferAcceptanceService.accept` re-checks `OfferStatuses.isLate(locked, now)` after it refreshes the locked offer and before saving `OWNER_APPROVED`, and its KDoc adds the 409 to the ordered list.
  - `OfferRepository.findIdsByStatusAndOwnerDeadlineBefore(status, now, page)`.
  - `OfferAnsweredMailet` context `owner_expired` and the `answered.mjml` copy; `OfferAnsweredBotlet`'s `OWNER_EXPIRED` line.

- [ ] **Step 1: Write the failing tests.** `ExpireOfferTest` (`expires the owner-stage offer with its expiry date and publishes OWNER_EXPIRED`, `an answer racing the job ends in one outcome`, `a relay racing the job ends in one outcome`, `the buyer-stage expiry keeps its outcome`); `OfferAcceptanceTest` (`a late acceptance is OFFER_EXPIRED and writes nothing`); `OfferJobsTest` (`runs both stages per tenant`); `ApproveOfferEndpointTest` / `RefuseOfferByOwnerEndpointTest` (`a late owner answer is 409 OFFER_EXPIRED and writes nothing`); `OfferAnsweredNotifierTest` (`the owner's expiry tells A and B once`); `OfferAnsweredMailetTest` (`the owner's expiry copy, no figure, no contact`); `OfferAnsweredBotletTest` (`the owner's expiry line`).
- [ ] **Step 2: Run them; expect failure.**
- [ ] **Step 3: Implement** the outcome, the job's second query, the outcome selection in `expire`, the late-answer guard in `OfferAcceptanceService` (under the refreshed offer lock, before the save) and `refuseByOwner`, the mailet/botlet copy and the KDoc error order. The mailet's owner copy: *Le propriétaire n'a pas répondu à temps à l'offre n° … pour le bien … L'offre a expiré.* (B: *Votre propriétaire…*). Never a figure or a contact.
- [ ] **Step 4: Run the task tests and the existing offer answer suite; expect pass.**
- [ ] **Step 5: Commit** `feat(server): expire an unanswered owner offer and tell the agents` (`Refs #518`).

### Task 6: Partner Central — the deadline on the open states, the expired pages and the freed match card

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`, `OfferViews.kt`, `ReceivedOfferView.kt`, `ReceivedOfferViews.kt`, `MandateOfferViews.kt`, `ReceivedOfferController.kt`.
- Modify: `src/main/resources/templates/offer/show.html`, `offer/received.html`, `fragments/mandate-offers-received.html`.
- Test: `src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt`, `ReceivedOfferViewsTest.kt`, `MandateOfferViewsTest.kt`, `OfferTemplateTest.kt`, `ReceivedOfferTemplateTest.kt`, `MandateTemplateTest.kt`, `OfferControllerTest.kt`, `ReceivedOfferControllerTest.kt`.

**Interfaces:**
- Consumes: `Offer.ownerDeadline`, `Offer.transmittedAt`, `OfferStatus.EXPIRED`, the relay client, `TenantFormatter`.
- Produces:
  - `OfferView.ownerDeadline: String?` (a date only), `expiredByOwner: Boolean`; `OfferViews.relayable(offer)` = `WITH_AGENT`, `WITH_OWNER`, or `EXPIRED` with `transmittedAt != null`; `OfferViews.RELAYABLE` no longer used alone.
  - `ReceivedOfferView.ownerDeadline: String?`; `ReceivedOfferViews.STATES[EXPIRED] = "expired"`; `relayable = actor && OfferViews.relayable(offer)`; `dateLine` for `WITH_OWNER` = *réponse attendue avant le <ownerDeadline>*, for `EXPIRED` = *délai dépassé le <ownerDeadline>*.
  - `MandateOfferViews.dateLine` for `WITH_OWNER` = *Transmise au propriétaire le <changed> · réponse attendue avant le <ownerDeadline>*; for `EXPIRED` = *Délai dépassé le <ownerDeadline>* when `ownerDeadline != null`, else #515's *Non signée avant le <deadline>*.
  - `ReceivedOfferController.RECEIVED` accepts `EXPIRED` only with `transmittedAt != null`.

- [ ] **Step 1: Write the failing tests.** `OfferViewsTest` (`with-owner carries the owner deadline`, `expired by the owner carries the owner deadline and the reoffer`, `expired at the buyer stage is not relayable`); `ReceivedOfferViewsTest` (`the with-owner row carries the deadline`, `the expired state is relayable`, `the date line reads délai dépassé le`); `MandateOfferViewsTest` (`the with-owner row carries the deadline`, `the owner-expired row`, `the buyer-expired row`); `OfferTemplateTest` (`the open owner panel: Réponse attendue avant le`, `the owner's expired page: Délai dépassé le, Faire une nouvelle offre, no client sentence`); `ReceivedOfferTemplateTest` (`the open row: Réponse attendue avant le`, `the expired page: Délai dépassé, Mon client refuse, no Transmettre`); `MandateTemplateTest` (the received with-owner and expired rows); `OfferControllerTest` / `ReceivedOfferControllerTest` (the expired page and the relay).
- [ ] **Step 2: Run them; expect failure.**
- [ ] **Step 3: Implement** the view fields, the relayable rule, the states, the date lines and the templates. Reuse the approved prototype's `.alert--warning`, `.alert--info`, `.status-tag--warning`, `.review--reference` and `.mandate-panel`; no new CSS. The A page's open panel adds *Réponse attendue avant le* `ownerDeadline`; its expired block chooses the owner sentence when `expiredByOwner`, the buyer sentence otherwise, the *Délai dépassé le* row uses `ownerDeadline` or `deadline`, and the *Faire une nouvelle offre* link stays. B's open panel adds the deadline; its new expired block uses the prototype's copy and the existing relay form.
- [ ] **Step 4: Run the task tests and the existing offer page suite; expect pass.**
- [ ] **Step 5: Commit** `feat(npc): show the owner deadline and act on an expired offer` (`Refs #518`).

### Task 7: E-signature — the owner's deadline, the shared expired state and the late answer

**Files:**
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignView.kt`, `OfferSignViews.kt`.
- Modify: `src/main/resources/templates/offer.html`.
- Test: `src/test/kotlin/com/wutsi/ndopify/esignature/ui/offer/OfferSignViewsTest.kt`, `OfferSignTemplateTest.kt`, `OfferSignControllerTest.kt`.

**Interfaces:**
- Consumes: `Offer.status`, `Offer.transmittedAt`, `Offer.ownerDeadline`, `Offer.callerRole`.
- Produces:
  - `OfferSignView.ownerDeadline: String?` — the owner's answer deadline, a date only; set on `owner-review` / `owner-review-sale`.
  - `OfferSignView.STEP_OWNER_EXPIRED = "owner-expired"`.
  - `OfferSignViews.buyerView`: `EXPIRED` with `transmittedAt != null` → `STEP_OWNER_EXPIRED`; without → `STEP_EXPIRED` (#515's buyer expiry).
  - `OfferSignViews.ownerView`: `WITH_OWNER` past `ownerDeadline` → `STEP_OWNER_EXPIRED`; `EXPIRED` → `STEP_OWNER_EXPIRED`; `WITH_OWNER` → `ownerDeadline` set on the review.

- [ ] **Step 1: Write the failing tests.** `OfferSignViewsTest` (`the owner review carries the deadline`, `the buyer reads the owner's expiry`, `the owner reads the expiry`, `the owner's review is past the deadline`); `OfferSignTemplateTest` (`the owner review: Réponse attendue avant le`, `the owner-expired copy, no action, no contact`); `OfferSignControllerTest` (`a late approve goes to the expired step`, `a late refuse goes to the expired step`).
- [ ] **Step 2: Run them; expect failure.**
- [ ] **Step 3: Implement** the field, the step, the two `when`s and the template rows: *Réponse attendue avant le* `view.ownerDeadline` in the owner review's info list; the expired block *Cette offre a expiré* / *Le délai est dépassé. Aucune réponse n'a été enregistrée.* / *Contactez votre agent si vous souhaitez reprendre l'offre.* (the approved prototype's copy). Use the existing warning/info alert and icon; no new CSS. The page never shows the owner's identity/contact to the buyer nor the buyer's to the owner.
- [ ] **Step 4: Run the task tests and the existing offer sign suite; expect pass.**
- [ ] **Step 5: Commit** `feat(esignature): the owner's deadline and the expired offer` (`Refs #518`).

### Task 8: Configuration, documentation and verification

**Files:**
- Modify: `modules/ndopify-server/src/main/resources/application.yml` (already in Task 3; verify), `modules/ndopify-server/CLAUDE.md`, `modules/ndopify-partner-central/CLAUDE.md`, `modules/ndopify-esignature/CLAUDE.md`.

**Interfaces:**
- Consumes: the tasks above.
- Produces: the documented default and the module docs; no code.

- [ ] **Step 1:** Confirm `ndopify.offer.owner.ttl-days: 7` under `offer` and the `ndopify.offer.expire.cron` comment says both sides expire.
- [ ] **Step 2:** In `modules/ndopify-server/CLAUDE.md`, update the **offer** domain line to say an offer expires for its buyer or its owner (convention only, no behaviour narration).
- [ ] **Step 3:** In `modules/ndopify-partner-central/CLAUDE.md`, add `ndopify.offer.owner.ttl-days` to the *Mirrored settings and windows* line.
- [ ] **Step 4:** In `modules/ndopify-esignature/CLAUDE.md`, update the offer page paragraph: the owner's deadline is shown on the review and the expired state.
- [ ] **Step 5: Verification.** From the repository root: `mvn -pl modules/ndopify-server test` (local MySQL), `mvn -pl modules/ndopify-partner-central test`, `mvn -pl modules/ndopify-esignature test`; then `mvn verify`. Walk the open and expired states at 390 px with JavaScript off.
- [ ] **Step 6:** Fill the PR description: the DTO release and the version bump, the migration (next free version), the approved prototype paths (`docs/prd/001-offer-process/prototype/offer-a.html`, `offer-b.html`, `offer-customer.html`, `mandate-listing.html`, `mandate-search.html`), the fact that there is no new endpoint, page or component, the configuration key, and the definition-of-done checklists (coding, API/data, security/tenancy, web/UX, operations, privacy), with a `Deviation:` line for any MUST not followed. Say the repository has no data-classification/provider register (`BIND-1`).
- [ ] **Step 7: Commit** `docs(offer): document the owner deadline` (`Refs #518`).
