# The Offer Page's Parties, the Always-Shown Listing and the Removed Signature and Relay — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Both Partner Central offer pages open with a *Les parties* list (seller, seller's agent, buyer, buyer's agent, in the offer's words, the signed-in agent omitted, each agent a plain row with a light-blue *WhatsApp* button), always show *L'annonce*, name the owner deadline *Réponse attendue avant*, badge a closed deal *Clôturée* `success` and a fallen-through one *Annulée* `danger`, and drop the *Signature* section and the relayed refusal while the history keeps a relayed refusal.

**Architecture:**
- `ndopify-dto` gains three additive `Offer` fields — the seller's name and the two agents' ids — and is released first.
- `ndopify-server` maps them only on the offer's agent-side read (`GET /v1/offers/{id}`); the e-signature link read keeps today's data.
- `ndopify-partner-central` loads the one other agent (`NdAgentClient`, the shared agent-card identity), builds the plain parties list, ports the approved prototype into `offer/show.html`, `offer/received.html` and the standing `src/main/html/v2/` pages, removes the two relay routes and the Signature sections, and keeps the historical relayed refusal's display.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, Spring Data JPA, Thymeleaf 3, JUnit 5 with `kotlin.test`, mockito-kotlin, MockMvc with jsoup, `MockRestServiceServer`.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/629 — the enriched story is the design artifact (AC-1 to AC-10, *Grooming decisions (2026-12-08)*, *Prototype (approved 2026-12-08)*, *Assumptions*, *Out of scope*). Product input: https://github.com/wutsi/ndopify-mono/blob/main/docs/prd/001-offer-process/README.md (§6 *Experience*, §7 *Roles, data & permissions*). Approved prototype (2026-12-08, on the default branch with this plan, the baseline to port, never design again): https://github.com/wutsi/ndopify-mono/tree/main/docs/prd/001-offer-process/prototype — `offer-a.html`, `offer-b.html`, `mandate-listing.html`, `index.html`, `assets/css/app.css`, `assets/js/prototype.js`, `README.md`. The two review rounds are in the story: the agents are plain info-list rows (not the boxed `fragments/agent-card`) with the shipped light-blue `btn btn--secondary btn--compact` *WhatsApp* button, no icon.

## File Structure

- `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/Offer.kt` — the seller's name and the two agents' ids.
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mapper/OfferMapper.kt`, `service/OfferService.kt` — the agent-side mapping.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/GetOfferEndpointTest.kt`, `GetOfferLinkEndpointTest.kt`, `mapper/OfferMapperTest.kt`; `src/test/resources/db/test/offer/OfferEndpoint.sql`, `OfferReceivedEndpoint.sql` — the parties' fixture.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`, `OfferViews.kt` — `OfferPartyView`, the A view's parties/listings, the shrunk owner-signature view, the tag.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt`, `ReceivedOfferViews.kt` — the B view's parties/listing, the thread tags.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferRules.kt`, `OfferOutcomes.kt` — the badge tones, the relay outcome removed.
- `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`, `ReceivedOfferController.kt` — the agent read and the parties, the relay routes removed; `client/ndopify/NdOfferClient.kt` — the relay call removed; `OfferRelayForm.kt` deleted.
- `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`, `received.html` — the parties, the always-shown listing, the deadline label, no Signature, no relay, the alert tones.
- `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`, `v2/offer/received.html`, `v2/mandate.html`, `v2/assets/css/home.css`, `v2/README.md` — the standing prototype port.
- Tests: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/{OfferViewsTest,OfferRulesTest,OfferOutcomesTest,ReceivedOfferViewsTest,OfferControllerTest,ReceivedOfferControllerTest,OfferTemplateTest,ReceivedOfferTemplateTest,NdOfferClientTest}.kt`, `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`, `.../ui/offer/OfferFixtures.kt`.
- Docs: `modules/ndopify-partner-central/CLAUDE.md`, `docs/references/design/components.md`.

**Acceptance criteria → tests:**

| AC | Pinned by |
|---|---|
| AC-1 | Task 7 `OfferTemplateTest` (`the owner's panel reads Reponse attendue avant`), Task 8 `ReceivedOfferTemplateTest` (`the with-owner page reads Reponse attendue avant`); Task 1 the v2 walk |
| AC-2 | Task 4 `OfferRulesTest` (`a closed accepted offer reads Cloturee in success`, `a fallen-through accepted offer reads Annulee in error`), `OfferViewsTest`; Task 5 `ReceivedOfferViewsTest` (`the closed badge is Cloturee`, `the fall-through badge is Annulee`), `MandateTemplateTest` (the thread); Task 7/8 `OfferTemplateTest`, `ReceivedOfferTemplateTest` |
| AC-3 | Task 4 `OfferViewsTest` (rental/sale parties, the self omitted, the own inventory, the admin, the unreadable agent), Task 5 `ReceivedOfferViewsTest`; Task 6 `OfferControllerTest`/`ReceivedOfferControllerTest` (which agent is loaded); Task 7/8 `OfferTemplateTest`/`ReceivedOfferTemplateTest` (the rows, the light-blue WhatsApp button, no `.agent-card`) |
| AC-4 | Task 4/5 the view tests; Task 7/8 the template tests |
| AC-5 | Task 7/8 `OfferTemplateTest`/`ReceivedOfferTemplateTest` (the terms list has no party row) |
| AC-6 | Task 7/8 `OfferTemplateTest` (`a failed listing read keeps L'annonce and says it is unavailable`), `ReceivedOfferTemplateTest`; the `closed-by-acceptance` tests; Task 1 the v2 |
| AC-7 | Task 7/8 `OfferTemplateTest`/`ReceivedOfferTemplateTest` (no `.offer-signatures`; the panels' dates) |
| AC-8 | Task 6 `OfferControllerTest`/`ReceivedOfferControllerTest` (the two POST routes are 404, `?relay=1` ignored), `NdOfferClientTest` (no relay call); Task 7/8 (no relay markup); Task 4/5 (`refused-own`'s historical `relayed`/`relayedBy` stays) |
| AC-9 | Task 2 the release gate; Task 3 `GetOfferEndpointTest` (A, B, admin), `GetOfferLinkEndpointTest` (no parties), `OfferMapperTest` |
| AC-10 | Tasks 1–9; Task 9 the docs and the full `mvn verify` |

## Global Constraints

- **Modules:** `modules/ndopify-dto` (released first), `modules/ndopify-server`, `modules/ndopify-partner-central`, the approved PRD prototype (already committed by this groom) and the standing `src/main/html/v2/`. `ndopify-esignature`, `ndopify-web`, `ndopify-web-core`, `DESIGN.md`, `pom.xml` (except the `ndopify-dto.version` bump) and migrations are untouched; `Shared code: ndopify-dto`.
- **API-1, API-2, API-3, API-4, API-5:** three additive `Offer` fields with defaults; no existing field, status, endpoint or error code changes; no entity, customer id, phone number or storage detail reaches a DTO; the DTO is merged, released and `<ndopify-dto.version>` bumped before the server and Partner Central build against it (Task 2 is the gate).
- **SOC-1, SOC-2, SOC-4; DRY-1, DRY-4:** the parties list is built once in `OfferViews` and reused by both pages; the tag map stays `OfferRules`'s single source; the seller's name and the two agents' ids are mapped by the server, never recomputed in the page; the shared contracts live in the released module, never a copy.
- **KISS-1, KISS-5, YAGNI-1, YAGNI-2:** no new endpoint, component, token or abstraction; the removed relay form/outcome/client method and the unused signature QR fields are deleted, not left dead; the light-blue WhatsApp button is the shipped `btn btn--secondary btn--compact`.
- **TDD-1..TDD-4, TDD-7:** write the failing test first and report the red → green sequence; assert behaviour through endpoints, views, rendered templates and pure rules; `kotlin.test` and mockito-kotlin only; a regression test for the relay route removal and the link read's privacy.
- **DOC-2, DOC-3, DOC-7:** the touched services/views keep their KDoc accurate (the read matrix, the parties, the removed action); the NPC module rule and the design components doc change in the same PR; the module file stays within its byte budget; feature behaviour stays in KDoc/tests/plan, not in the agent instructions.
- **AUTH-2, AUTH-3, AUTH-4; SEC-2, SEC-4, SEC-5:** the server maps the parties only for the search agent, the listing agent and an admin; the e-signature buyer/owner link read never carries the other side's name or an agent id; a refusal does not confirm existence; no personal data in a log or an error; the page encodes what it renders.
- **PRIV-2, PRIV-6, PRIV-13, PRIV-19:** the offer-level parties are the approved exception (no party before an offer exists); never a phone number, an e-mail or a contact — only the agent's name and the tenant's `wa.me` link; fixtures stay synthetic.
- **TEN-1, TEN-2, TEN-6:** `OfferEntity` stays `@TenantId`; every server test proves a second tenant does not read the offer or its parties.
- **WEB-1, WEB-2, WEB-3, WEB-5; A11Y-1..A11Y-5; DS-1..DS-6:** every page works without JavaScript; one column at 390 px; the values go through `TenantFormatter`; the status is carried by its word; port the approved prototype (plain info-list rows, the shipped secondary button, the shipped `.status-tag--error`); no hard-coded colour, size or pattern.
- **BIND-1:** the repository has no data-classification or provider register to update; say so in the PR, do not invent one.

## Review Focus

1. **The parties payload's audience.** The three fields are mapped only by `OfferService.find`; a buyer's or owner's e-signature link read must carry none of them. Pinned by Task 3's `GetOfferLinkEndpointTest` and `GetOfferEndpointTest` (A, B, admin), Task 2's release gate.
2. **Whose row is omitted.** The signed-in agent's row disappears (A on the sent page, B on the received page, both on an own-inventory offer); the customers always show; an admin sees both agents. A view that keys on the *viewer's* role instead of the offer's agent ids is the likely bug. Pinned by Task 4/5's view tests and Task 7/8's template tests.
3. **The badge and alert tones.** *Clôturée* is `success` on the page and the thread; *Annulée* is `error` on the page and the thread; the state panel's *Sans suite* alert is `alert--error`; the outcome flash of the declaration stays a success. Pinned by Task 4's `OfferRulesTest`, Task 5's `ReceivedOfferViewsTest`/`MandateTemplateTest`, Task 7/8's template tests.
4. **The removed routes and the historical trace.** `POST /offers/{id}/relay-refusal` and `POST /mandates/{id}/offers-received/{offerId}/relay-refusal` must be gone (404), `?relay=1` ignored, and no relay markup left; a refusal relayed before the change still reads as relayed on the page. Pinned by Task 6's controller tests, Task 7/8's template tests, Task 4/5's `refused-own` view.
5. **The Signature removal.** No `.offer-signatures` block on either agent page; the state panels keep the buyer/owner approval dates, the refusal date and the declaration date; the e-signature portal's signature card and the final PDF are untouched. Pinned by Task 7/8's template tests.
6. **L'annonce always, and the unavailable branch.** Both pages render the section in every state, `closed-by-acceptance` included; a failed listing read keeps the section and says it is unavailable; the parties do not disappear with the listing. Pinned by Task 7/8's template tests, Task 5's view test.
7. **The DTO release and the read matrix.** The three fields are additive; the DTO is released before the server builds; no customer id or phone number leaks; the parties survive a failed secondary listing read because the ids travel in the offer. Pinned by Task 2's release gate, Task 3's mapper test, Task 4's view test.
8. **The deadline copy and the no-JavaScript page.** *Réponse attendue avant* on both pages, no leftover *avant le*; every `?state=` is a pre-rendered server render and the default works with scripts off. Pinned by Task 7/8's template tests and Task 1's v2 walk.

---

### Task 1: Port the approved #629 delta into the standing v2 prototype

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/html/v2/offer/show.html`, `v2/offer/received.html`, `v2/mandate.html`, `v2/assets/css/home.css`, `v2/README.md`.

**Interfaces:**
- Consumes: the approved prototype `docs/prd/001-offer-process/prototype/` — `offer-a.html` (`draft`, `with-owner`, `with-owner-own`, `accepted`, `accepted-sale`, `closed`, `closed-sale`, `closed-by-acceptance`, `sans-suite`, `refused-own`), `offer-b.html` (`to-send`, `to-send-own`, `with-owner`, `with-owner-sale`, `approved`, `closed`, `closed-sale`, `closed-by-acceptance`, `sans-suite`, `expired`), `mandate-listing.html` (`fall-through`, `closed`, `closed-sale`), `assets/css/app.css` (`.status-tag--error`), `assets/js/prototype.js` (the `L'annonce` unavailable swap).
- Produces: the standing v2 markup Tasks 7–8 port; the v2 record of the #629 states.

- [ ] **Step 1:** In `v2/offer/show.html`, add the *Les parties* section from `offer-a.html` above *Conditions de l'offre* (the plain `.review.review--reference` rows: *Propriétaire* / *Locataire*, *Agent du propriétaire* with the light-blue `btn btn--secondary btn--compact` *WhatsApp* button, no icon; the signed-in agent and the own-inventory agent rows omitted), remove the *Votre client* term row, change the owner deadline to *Réponse attendue avant*, remove every `.offer-signatures` section, remove the own-inventory *Mon client refuse* action and its form, change the fallen-through badge/alert to *Annulée* / `status-tag--error` / `alert--error` and the closed badge to *Clôturée* / `status-tag--success`, and keep *L'annonce* in every state, including `closed-by-acceptance`, with the unavailable sentence when the listing can't be read. Keep the #628 warning-block confirmations (send, withdraw/delete, close, sans-suite) as the v2 baseline; this story removes only the relay one.
- [ ] **Step 2:** In `v2/offer/received.html`, add the *Les parties* section from `offer-b.html` (the seller, *Locataire*, *Agent de l'acheteur*; B omitted), remove the *Acheteur* term row, change the deadline label, remove every `.offer-signatures` section and the relay danger zone / `?relay=1` form, add the *L'annonce* section (the listing's facts and asks, or the unavailable sentence), and change the fallen-through / closed badges and the alert tone as on A's page. Keep the #628 warning-block confirmations for the other actions.
- [ ] **Step 3:** In `v2/mandate.html`, change the listing thread's fall-through offer badge to *Annulée* `status-tag--error` and the closed offer badges to *Clôturée* `status-tag--success`; keep the thread's state words *Sans suite* where they are the state, not the badge.
- [ ] **Step 4:** Add `.status-tag--error` to `v2/assets/css/home.css` (the rule the v2 offer pages load; copy it from `v2/assets/css/documents.css`, the `--color-error-*` tokens).
- [ ] **Step 5:** Update `v2/README.md` with the #629 record (the parties, the deadline copy, the always-shown listing, the removed Signature and relay, the badge tones; no new component, no new token beyond the shipped `--error` status rule). Keep its structure and badge block.
- [ ] **Step 6:** Open `v2/offer/show.html?state=with-owner`, `?state=sans-suite`, `?status=CLOSED`, `v2/offer/received.html?state=with-owner`, `?state=sans-suite`, `?state=closed`, `v2/mandate.html` at 390 px with JavaScript off; the parties render as plain rows, the WhatsApp button is light blue with no icon, no Signature section, no relay action; no horizontal scroll.
- [ ] **Step 7:** Commit `docs(npc): port the #629 offer-page prototype` (`Refs #629`).

### Task 2: DTO — the offer's parties (release gate)

**Files:**
- Modify: `modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/offer/dto/Offer.kt`.

**Interfaces:**
- Consumes: `Offer.customerName` (the buyer), `Offer.listingId`, `Offer.mandateId`.
- Produces:
  - `Offer.sellerName: String = ""` — KDoc: the listing mandate customer's full name — the owner on a rental, the seller on a sale; mapped only for the offer's agent-side read.
  - `Offer.sellerAgentId: Long = -1` — KDoc: the listing's agent — the seller's agent; mapped only for the offer's agent-side read.
  - `Offer.buyerAgentId: Long = -1` — KDoc: the search mandate's agent — the buyer's agent; mapped only for the offer's agent-side read.

- [ ] **Step 1:** Add the three fields after `customerName` with the KDoc above.
- [ ] **Step 2:** `mvn -pl modules/ndopify-dto install`; the module has no tests.
- [ ] **Step 3:** Commit `feat(dto): expose the offer's parties on the agent read` (`Refs #629`), merge it to `main`, let `ndopify-dto-main.yml` release it, then bump `<ndopify-dto.version>` in the root `pom.xml` to the released version (a `fix dependencies` commit). **Do not start the server/NPC tasks before the release is on GitHub Packages.**

### Task 3: Server — map the parties on the agent-side read

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/offer/server/mapper/OfferMapper.kt`, `service/OfferService.kt`.
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/offer/server/endpoint/GetOfferEndpointTest.kt`, `GetOfferLinkEndpointTest.kt`, `mapper/OfferMapperTest.kt`.
- Modify: `modules/ndopify-server/src/test/resources/db/test/offer/OfferEndpoint.sql`, `OfferReceivedEndpoint.sql` (a distinct listing-mandate customer, so the seller's name differs from the buyer's).

**Interfaces:**
- Consumes: `OfferEntity.mandate` (the search mandate), `OfferEntity.listing.agent`, `OfferEntity.listing.mandate`, `OfferService.customerName(mandate)`, `OfferReadRole` (the reader is `find`'s caller).
- Produces: `OfferMapper.toOffer(..., sellerName: String = "", sellerAgentId: Long = -1, buyerAgentId: Long = -1)`; `OfferService.find` passes `customerName(offer.listing.mandate)`, `offer.listing.agent.id ?: -1`, `offer.mandate.agentId ?: -1`. `OfferService.update` and `OfferAnswerService.findByLink` pass nothing (their offers keep the defaults).

- [ ] **Step 1: Write the failing tests.** `GetOfferEndpointTest`: `A's read carries the seller and both agents` (`sellerName` = the listing mandate customer's full name, `sellerAgentId` = the listing agent, `buyerAgentId` = the search agent), `B's read carries the seller and both agents`, `an admin's read carries the parties`; `GetOfferLinkEndpointTest`: `the link read carries no seller name nor agent id` (`""`, `-1`, `-1`); `OfferMapperTest`: `maps the parties on the offer`.
- [ ] **Step 2: Run them; expect failure** on the missing mapper parameters/fields.
- [ ] **Step 3: Implement** the three `toOffer` parameters with their defaults and assignments, and the three values in `OfferService.find`. Add the distinct listing-mandate customer to `OfferEndpoint.sql` (a new party/customer id that `OfferReceivedEndpoint.sql` does not add — e.g. party 104 / customer 13 — and listing 107's mandate 10's `customer_id`), so the seller's name is not the buyer's; `OfferReceivedEndpoint.sql` already has the distinct owner (party 102 / customer 12, listing 130's mandate 30, agent 30).
- [ ] **Step 4: Run the tests; expect pass.** Re-run `GetOfferLinkEndpointTest`'s existing privacy tests and `UpdateOfferEndpointTest` to prove the edit path is untouched.
- [ ] **Step 5: Commit** `feat(server): map the offer's parties for its agents` (`Refs #629`).

### Task 4: NPC — A's view, the shared parties and the badge tones

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferView.kt`, `OfferViews.kt`, `OfferRules.kt`, `OfferOutcomes.kt`.
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferViewsTest.kt`, `OfferRulesTest.kt`, `OfferOutcomesTest.kt`.

**Interfaces:**
- Consumes: `Offer.sellerName`, `Offer.sellerAgentId`, `Offer.buyerAgentId`, `AgentCardView` (name, whatsappUrl), `PublishedListingViews.facts`, `OfferRules.listingAsks`.
- Produces:
  - `data class OfferPartyView(val role: String, val name: String, val whatsappUrl: String? = null)`.
  - `OfferView` gains `parties: List<OfferPartyView>`; keeps `listing: OfferListingView?`; loses `signatures` and `relayable`; `ownerSignature` becomes the shrunk `OfferSignatureView`.
  - `data class OfferSignatureView(val legalName: String, val decidedAt: String)` (no QR, hash or role label — the section it served is gone).
  - `OfferViews.of(..., sellerAgent: AgentCardView? = null, buyerAgent: AgentCardView? = null, agentId: Long = -1)`; `OfferViews.parties(offer, sale, buyerName, sellerAgent, buyerAgent, agentId)`; `OfferViews.listingView(listing, formatter)` (the shared `OfferListingView` builder).
  - `OfferRules.tag`: `fallThrough -> MandateRules.Tag("Annulée", "error")`; `closed -> MandateRules.Tag("Clôturée", "success")`; the `OWNER_REFUSED` branches unchanged.
  - `OfferOutcomes.RELAYED` and its sentence removed.

- [ ] **Step 1: Write the failing view/rules tests.** `OfferViewsTest`: `the parties list the seller, the seller's agent and the buyer, and omit A`; `the sale parties read Vendeur, Acheteur and their agents`; `an own-inventory offer shows only the two customers`; `an admin sees both agents`; `an unreadable agent reads un autre agent`; `the parties survive a failed listing read` (the view takes the agents independently of `listing`); `a closed accepted offer reads Cloturee in success`; `a fallen-through accepted offer reads Annulee in error`; `the owner signature keeps its name and date, no proof`; the existing listing tests unchanged. `OfferRulesTest`: the two badge cases. `OfferOutcomesTest`: remove the relay case.
- [ ] **Step 2: Run them; expect failure** on the missing types/fields/tags.
- [ ] **Step 3: Implement** the `OfferPartyView`, the parties builder (the roles from `sale`; skip the row whose id is `agentId`; `"un autre agent"` when the agent read is null; the customers' names), the `listingView` helper, the `OfferSignatureView` shrink, and the two tag values. Remove `OfferView.signatures`, `OfferView.relayable`, `OfferViews.relayable`/`RELAYABLE`, `OfferViews.signatureLabel` and `OfferOutcomes.RELAYED`/its sentence.
- [ ] **Step 4: Run the tests; expect pass.** Re-run `OfferViewsTest`'s remaining status/list tests.
- [ ] **Step 5: Commit** `feat(npc): build the offer's parties and the end-state tones` (`Refs #629`).

### Task 5: NPC — B's view, the thread and the home

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferView.kt`, `ReceivedOfferViews.kt`.
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferViewsTest.kt`, `src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateTemplateTest.kt`.

**Interfaces:**
- Consumes: Task 4's `OfferPartyView`, `OfferViews.parties`, `OfferViews.listingView`, the shrunk `OfferSignatureView`; the `Offer`'s three new fields; `AgentCardView`s.
- Produces: `ReceivedOfferView` gains `parties: List<OfferPartyView>` and `listing: OfferListingView?`; loses `signatures`, `relayable` and `listingMandateId`; `ReceivedOfferViews.of(..., sellerAgent: AgentCardView? = null, buyerAgent: AgentCardView? = null, agentId: Long = -1)` drops its `listingMandateId` parameter; `ReceivedOfferViews.tag(status, closed = false, fallThrough = false)` passes `closed` to `OfferRules.tag(status, forListing = true, closed = true)`; `byMatch`/`row`/`of` compute `ended`/`closed` and pass it.

- [ ] **Step 1: Write the failing tests.** `ReceivedOfferViewsTest`: `the closed badge is Cloturee in success`; `the fall-through badge is Annulee in error`; `the parties list the seller, the buyer's agent, and omit B`; `the sale parties read Vendeur and Acheteur`; `the page carries the listing's facts and asks`; `the historical relayed refusal keeps its relayed mark` (the existing owner-refusal test, with no action). Remove the signature-block and relayable assertions. `MandateTemplateTest`: the listing thread's fall-through row reads *Annulée* `error` and its closed rows *Clôturée* `success`.
- [ ] **Step 2: Run them; expect failure** on the missing fields/tags.
- [ ] **Step 3: Implement** the fields, the `of` parameters, the parties/listing build (the buyer agent from `buyerAgentId`; B's own seller-agent row skipped; the seller's name from `sellerName`; the buyer's from `customerName`), the `tag` with `closed`, and the removal of the signature list/relayable/listingMandateId.
- [ ] **Step 4: Run the tests; expect pass.** Re-run `ReceivedOfferViewsTest`'s card/thread tests.
- [ ] **Step 5: Commit** `feat(npc): build B's offer parties, listing and end-state badges` (`Refs #629`).

### Task 6: NPC — the controllers, the routes and the agent read

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferController.kt`, `ReceivedOfferController.kt`, `client/ndopify/NdOfferClient.kt`; delete `ui/offer/OfferRelayForm.kt`.
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferControllerTest.kt`, `ReceivedOfferControllerTest.kt`, `NdOfferClientTest.kt`, `OfferFixtures.kt`.

**Interfaces:**
- Consumes: `NdAgentClient.get(id)`, `AgentCardViews.of(agent, back)`, `CurrentAgent`, the offer's three fields.
- Produces: `OfferController(..., agentClient: NdAgentClient, ...)` (after `customerClient`); `ReceivedOfferController(..., agentClient: NdAgentClient, ...)` (after `listingClient`); `showPage` loads the non-signed-in agent(s) with `lookup("agent n") { agentClient.get(n) }` and passes the `AgentCardView`s and `agent.id` to the views; the relay GET parameter, the `relaying` model, the `relayRefusal` handlers, `OfferController.REASON_REQUIRED`, the `OFFER_NOT_RELAYABLE` outcome, and `NdOfferClient.relayRefusal` are removed.
- `OfferFixtures`: `RENTAL_OFFER`/`SALE_OFFER` gain `sellerName = "Mme Ngo Bassong"`, `sellerAgentId = 30`, `buyerAgentId = 20`; add `val OTHER_AGENT = ProfileFixtures.AGENT.copy(id = 30, party = party("Marlyse", "Tchana"), whatsappNumber = "+237677123456")`; the received tests copy the offer with `sellerAgentId = 20`, `buyerAgentId = 30`.

- [ ] **Step 1: Write the failing controller tests.** `OfferControllerTest`: `the page loads the seller's agent and omits A` (`verify(agentClient).get(30)`, `verify(agentClient, never()).get(20)`), `an admin loads both agents`, `a failed agent read still renders`, `a relay query is ignored` (`get("/offers/8002").param("relay", "1")` has no relay form/model), `the relay route is gone` (`post("/offers/8002/relay-refusal")` is 404). Remove the relay tests. `ReceivedOfferControllerTest`: the mirror (`get(30)`, never `get(20)`), `?relay=1` ignored, the POST 404, the historical relayed refusal. `NdOfferClientTest`: remove the relay call.
- [ ] **Step 2: Run them; expect failure** on the constructor/route/model.
- [ ] **Step 3: Implement** the constructor dependencies, the agent loads (the secondary read degrades to null), the view arguments, and the removals; delete `OfferRelayForm.kt`; remove the relay method from `NdOfferClient` and its test. Update every controller construction in the tests (the two template tests add the mock too).
- [ ] **Step 4: Run the tests; expect pass.** Re-run the existing send/withdraw/close/fall-through controller tests.
- [ ] **Step 5: Commit** `feat(npc): read the offer's agents and drop the relay routes` (`Refs #629`).

### Task 7: NPC — A's offer template

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/show.html`.
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/OfferTemplateTest.kt`.

**Interfaces:**
- Consumes: `OfferView.parties`, `OfferView.listing`, `OfferView.state`, `OfferView.tag`, `OfferView.ownerSignature`; the controller's `outcome`/`blocked`/`sending`/`withdrawing`/`forwarding`/`closing`/`declaring` models.
- Produces: the A page: *Les parties* above *Conditions de l'offre*; the terms with no *Votre client* row; the deadline *Réponse attendue avant*; *L'annonce* in every state (the facts/asks or the unavailable sentence); no *Signature*; no relay markup; the *Annulée* badge and the *Sans suite* `alert--error`; the *Clôturée* `success` badge.

- [ ] **Step 1: Write the failing template tests.** `the parties list the seller, the seller's agent and the buyer, A omitted` (the `h2` *Les parties*, the three rows, the `btn btn--secondary btn--compact` *WhatsApp*, no `.agent-card`); `the terms carry no party row` (no *Votre client*); `the owner's panel reads Reponse attendue avant`; `a failed listing read keeps L'annonce and says it is unavailable` (replaces the old omission test); `the closed-by-acceptance page shows L'annonce`; `no Signature section`; `no relay action`; `the sans-suite alert is danger and the badge reads Annulee`; `the closed badge reads Cloturee in success`. Remove the signature/relay tests.
- [ ] **Step 2: Run them; expect failure** on the missing section/tone/label.
- [ ] **Step 3: Implement** the template: the parties `<section class="offer-sheet" aria-labelledby="parties-title" data-offer-parties>` with a `.review.review--reference` loop over `offer.parties` (`<dd><span th:text="${party.name}"></span><a th:if="${party.whatsappUrl}" class="btn btn--secondary btn--compact" th:href="${party.whatsappUrl}" ... th:attr="aria-label=|WhatsApp — ${party.name}|">WhatsApp</a></dd>`); remove the *Votre client* row; change the deadline `<dt>`; remove the `offer-signatures` section and the relay section/form; make the *L'annonce* section unconditional with `data-offer-listing` and a `th:if`/`th:unless` pair for the comparison and the unavailable sentence; change the sans-suite alert to `alert--error`.
- [ ] **Step 4: Run the tests; expect pass.** Re-run the send/withdraw/close/fall-through template tests.
- [ ] **Step 5: Commit** `feat(npc): port the #629 offer page into A's template` (`Refs #629`).

### Task 8: NPC — B's received template and the thread

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/offer/received.html`.
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/offer/ReceivedOfferTemplateTest.kt`.

**Interfaces:**
- Consumes: `ReceivedOfferView.parties`, `ReceivedOfferView.listing`, `ReceivedOfferView.state`, `ReceivedOfferView.tag`, `ReceivedOfferView.ownerSignature`; the controller's `outcome`/`relaying`-free models.
- Produces: the B page: *Les parties* above *Conditions de l'offre* (the seller, *Locataire*, *Agent de l'acheteur*; B omitted); the terms with no *Acheteur* row; the deadline *Réponse attendue avant*; the new *L'annonce* section (the listing's facts/asks or the unavailable sentence); no *Signature*; no relay danger zone/form; the *Annulée* badge and the *Sans suite* `alert--error`; the *Clôturée* `success` badge.

- [ ] **Step 1: Write the failing template tests.** `the parties list the seller and the buyer's agent, B omitted`; `the terms carry no buyer row`; `the with-owner page reads Reponse attendue avant`; `the page carries L'annonce` (and the unavailable branch); `no Signature section`; `no relay danger zone, even with relay=1`; `the sans-suite alert is danger and the badge reads Annulee`; `the closed badge reads Cloturee in success`; `a competing offer closed by an acceptance shows L'annonce` (replaces the hide test). Remove the signature/relay tests.
- [ ] **Step 2: Run them; expect failure** on the missing section/tone/label.
- [ ] **Step 3: Implement** the template: the parties section (the same plain rows; B's seller-agent row comes from the view already omitted); remove the *Acheteur* row; change the deadline `<dt>`; remove the `offer-signatures` section and the relay danger zone/form; add the *L'annonce* section (`data-received-listing`) with the comparison/unavailable pair; change the sans-suite alert to `alert--error`.
- [ ] **Step 4: Run the tests; expect pass.** Re-run the transmit/closed/fall-through template tests.
- [ ] **Step 5: Commit** `feat(npc): port the #629 offer page into B's template` (`Refs #629`).

### Task 9: Docs, verification and review

**Files:**
- Modify: `modules/ndopify-partner-central/CLAUDE.md`, `docs/references/design/components.md`.

**Interfaces:**
- Consumes: the approved decisions in the story; Task 1's v2 record; the code of Tasks 2–8.
- Produces: the module rule and the design-system record the reviewer checks.

- [ ] **Step 1:** Amend `modules/ndopify-partner-central/CLAUDE.md` *Customer data and other agents*: another agent's client is named only at the offer level — by the buyer B's received offer carries (#596) and by the seller A's sent offer carries (#629), never linked — and its customer is never requested from ndopify-server; nothing exposes a party before an offer exists. Keep the file within its 16,000 B budget.
- [ ] **Step 2:** Amend `docs/references/design/components.md`: *Status badges* records that the offer end states *Annulée* (a fallen-through deal) and *Sans suite* (the panel's alert) use the `error` tone — the failure the reader must see — while `error` stays out of every other status badge; *Signature block* says the block is the e-signature offer page's (the agent offer pages dropped theirs in #629), never a guarantee for the agent pages. Keep the *Info lists* section as is: the parties rows are its established pattern and the WhatsApp action is the shipped `btn--secondary btn--compact`.
- [ ] **Step 3:** Run `mvn verify` for the reactor (or `mvn -pl modules/ndopify-dto,modules/ndopify-server,modules/ndopify-partner-central -am verify` with the local MySQL): ktlint, the server endpoint tests, the Partner Central template/view/controller tests, the page-script test and the coverage gate. Expect green.
- [ ] **Step 4:** Walk both offer pages with JavaScript off at 390 px (`with-owner`, `accepted`, `closed`, `closed-by-acceptance`, `sans-suite`, `refused-own` on A; `to-send`, `with-owner`, `approved`, `closed`, `closed-by-acceptance`, `sans-suite`, `expired` on B): the parties, the WhatsApp button, *L'annonce*, the badge tones, the deadline label, no Signature, no relay; no horizontal scroll.
- [ ] **Step 5:** Open the PR with the *Definition of done* checklists (coding, security, API/data, web) and a `Deviation:` line for each MUST not followed: the design-system `error`-tone exception (approved by the product decision of 2026-12-08, recorded in the components doc), and the offer-level parties exception (approved, recorded in the module rule). Note `BIND-1`: no data-classification or provider register exists to update.
- [ ] **Step 6:** Request the review.
