# A second verified Agent QA persona for two-Agent TEST checks: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-010
**Story:** [#973](https://github.com/wutsi/ndopify-mono/issues/973) (`UI: no`)
**Base:** 660775f96171dee11eda065d07c941583a7c7507
**Builds on:** none

**Stands on:** merged #952 (TEST QA sign-in, the three Agent personas, the reserved cities), #953 (`contract-party`), #954 (`qa-setup.py`, `qa-cleanup.py`, `qa_common.py`, `signed-mandate.json`, the TEST data rule), #955 (the profile's `environment.test` and the `tester` on TEST), #965 (QA-domain TEST e-mail to Mailpit), and the glossary terms **QA persona** and **QA domain** (already in `GLOSSARY.md`). #971 merged on `main` as PR #972 (`8f9e78868`, commits `8fe0a04a1`, `022e48b4a`, `7e643248d`), and its merged code — not its plan — is the ground the steps below stand on: `QaSignInService.PERSONAS` already names `buyer` and maps `busy-agent`, `new-agent`, `rejected-agent` to Partner Central; `db/migration/test/` holds `V65_0__qa-personas.sql`, `V66_0__qa-contract-party.sql` and `V67_0__qa-buyer.sql` (the highest TEST version is `V67_0`); `scripts/qa_common.py` has `PERSONA_KEYS`, `RESERVED_CITIES` (one persona per city), `sign_in`, `claims`, `busy_agent`, `wait_until`, `retry_on_version_conflict`, `is_error`, `wait_for_pending_assignment`, `accept_assignment`, the mandate/listing/match/offer/lease helpers, `accepted_offer_for_mandate`, `fall_through_offer`, `end_mandate`, `end_open_qa_mandates(server_url, token, busy_agent_id, story_id) -> (offers, mandates)`, `check_persona_addresses` and `check_reserved_cities`; `scripts/qa-setup.py` signs in `busy-agent` and `contract-party` and builds `936`'s two Under-offer states; `scripts/qa-cleanup.py` calls `end_open_qa_mandates`; `.agents/project-profile.yaml`'s `environment.test.personas` lists the five account personas (`busy-agent`, `new-agent`, `rejected-agent`, `contract-party`, `buyer`) and `visitor`, with `before[0].timeout: 1800`; `modules/ndopify-server/README.md` has *QA persona sign-in on TEST* and *QA data on TEST*; `QaSignInEndpoint.sql`/`QaSignInEndpointTest.kt`, `QaSetUpScriptEndpoint.sql`/`QaSetUpScriptEndpointTest.kt`, `QaTestEnvironmentConfigTest.kt` and `QaTestDataInstructionsTest.kt` have #971's fixtures, helpers and assertions. None of #971's steps is planned again. No other Ready or In progress story's plan (#940, #941, #942, #943, #945, #958, #959) touches a path this plan changes: #971 was the only one, and it is merged and closed. Paths below are relative to the repository root.

**Goal:** TEST holds a sixth account QA persona, `second-agent` — a verified Agent of *Ville Test Occupée* — so a check can play a Deal whose Listing and Search sides belong to two different Agents. The QA scripts sign in as both QA Agents, the reserved-city guard admits exactly `busy-agent` and `second-agent` in *Ville Test Occupée* (and only `new-agent` in *Ville Test Nouvelle*), the address guard checks the new persona (reporting every offending key), the QA helpers ensure the intended Agent takes each Mandate (the other QA Agent declines the first Assignment), both Agents' labelled Mandates are discovered and ended (each by its own Agent, the accepted Offer fallen through by the Buyer's Agent), and the profile and server README document it. No product behaviour, UI, route, table or DTO changes; the new account lives in a TEST-only seed and the fixed QA persona list.

**Architecture:** `ndopify-server` gets one TEST-only Flyway seed (`db/migration/test/`, loaded by `application-test.yml` only) creating `second-agent`, and one map entry in the TEST-only `QaSignInService.PERSONAS` (`"second-agent" to ApplicationCode.PARTNER_CENTRAL`). The QA scripts stay Python 3 standard library only and act through the product's existing endpoints: `scripts/qa_common.py` gains an Agent-session mapping (`agents`: persona key → `(token, agent id)` from `sign_in_agents`), an intended-Agent `take_assignment` built on `wait_until` (decline by the other QA Agent through `POST /v1/assignments/{id}/decline`, accept by the intended one), agent-keyed versions of its existing helpers (each taking the `agents` mapping and an Agent key, defaulting to `busy-agent`), a widened `RESERVED_CITIES` guard (`{9520001: ("busy-agent", "second-agent"), 9520002: ("new-agent",)}`), the `second-agent` entry in `PERSONA_KEYS` and in `check_persona_addresses`, and a cross-Agent `end_open_qa_mandates` that reads each Mandate with whichever QA Agent token can and resolves the Offer's Buyer's Agent before a fall-through. `scripts/qa-setup.py` and `scripts/qa-cleanup.py` sign in both QA Agents and pass the session map. `.agents/project-profile.yaml` lists `second-agent` under `environment.test.personas`; `modules/ndopify-server/README.md` documents the persona, the guard, the assignment handling and the clean-up. No web app, sandbox, dto, mail, cli or web-core change; no new route, table, column, DTO or product rule.

**Tech Stack:** Python 3 standard library only (`urllib.request`, `urllib.parse`, `json`, `subprocess`, `tempfile`, `pathlib`, `re`, `base64`, `sys`, `os`, `time`, `hashlib`); Kotlin/Spring Boot TEST-only service and Flyway TEST migration; `kotlin.test`, `TestRestTemplate`, `JdbcTemplate`, `ScriptUtils`, Maven with ktlint and JaCoCo.

**Spec:** the enriched body of story #973 (AC1–AC7, decisions, dependencies, risks, assumptions and out of scope) on the issue. No prototype: `UI: no`. The PRD-010 rules it builds on were read on the `bir` branch (`.bir/prd/010-test-environment-verification/README.md`), and the merged code of #971 as it stands on the default branch (`origin/main`, `8f9e78868`).

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-server/src/main/resources/db/migration/test/V{next}_0__qa-second-agent.sql` | New TEST-only seed (`V{next}_0` is the next free version in `db/migration/test/` when implemented — after `V67_0` it is `V68_0` unless another migration landed first, the naming rule `V<n>_0__qa-second-agent.sql`, profile `conflicts.ordered`): the `second-agent` QA persona Agent with `${qaEmailDomain}`, idempotent |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/QaSignInService.kt` | Add `"second-agent" to ApplicationCode.PARTNER_CENTRAL` to `PERSONAS` (after `"rejected-agent"`); KDoc names the four Agents (`busy-agent`, `new-agent`, `rejected-agent`, `second-agent`) and the two Customers (`contract-party`, `buyer`) |
| `scripts/qa_common.py` | `QA_AGENT_KEYS`, `PERSONA_KEYS` + `second-agent`, `RESERVED_CITIES` per city as a tuple of persona keys, `current_agent` (renamed from `busy_agent`), `sign_in_agents`, `pending_assignment`, `take_assignment` (replaces `wait_for_pending_assignment` and `accept_assignment`), agent-keyed `request_approval` / `submit_and_sign_mandate` / `request_unsigned_contract` / `create_and_publish_listing` / `accept_match` / `create_and_accept_offer` / `create_lease_agreement` / `cancel_lease_agreement`, `agent_key_for`, `offer_search_agent_key`, cross-Agent `end_mandate` / `end_open_qa_mandates`, widened `check_reserved_cities`, `check_persona_addresses` naming every offending key |
| `scripts/qa-setup.py` | Sign in both QA Agents; pass `agents` to every helper and to `create_under_offer_state`; leftovers and guard run across both Agents; same-Agent story states keep `busy-agent` as the intended Agent |
| `scripts/qa-cleanup.py` | Sign in both QA Agents and call the cross-Agent `end_open_qa_mandates`; output keys unchanged |
| `.agents/project-profile.yaml` | `environment.test.personas`: add `second-agent` (command sign-in to Partner Central); reword `busy-agent`'s description (no longer alone in *Ville Test Occupée*) |
| `modules/ndopify-server/README.md` | *QA persona sign-in on TEST* and *QA data on TEST*: the six account personas plus `visitor`, the new seed (`qa-second-agent.sql`), the widened guard, the address guard over all six keys, the intended-Agent handling and the two-Agent clean-up |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaSecondAgentSeedTest.kt` | New: AC1 — the `second-agent` TEST seed, its Agent row, KYC case, neighbourhoods, Partner Central access only and idempotency |
| `modules/ndopify-server/src/test/resources/db/test/security/QaSignInEndpoint.sql` | Add the `second-agent` persona (user 1005, party 1105, membership 1205, Partner Central access 1305, Agent 1404, verified KYC case `qa-kyc-second-agent`) |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSignInEndpointTest.kt` | Extend the fixed-persona map with `second-agent`; add AC1 — `second-agent` signs in as its Partner Central Agent |
| `modules/ndopify-server/src/test/resources/db/test/security/QaSetUpScriptEndpoint.sql` | Add the `second-agent` persona (user 46, party 146, membership 46, Partner Central access 4306, Agent 1404, its two neighbourhoods; no customer, confirmed e-mail, role or KYC case, like the fixture's other Agents); header comment lists the six QA personas |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSetUpScriptEndpointTest.kt` | Extend: AC2 widened reserved-city guard, AC3 address guard on `second-agent`, AC4 intended-Agent decline path, AC5 co-brokered Under-offer leftover ended across both Agents, AC6 clean-up across both Agents; align `second-agent`'s party e-mail in #971's address-guard test |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaTestEnvironmentConfigTest.kt` | Extend AC1 — the `second-agent` persona and its command sign-in in the profile; add AC7 — the profile names the two verified Agents of *Ville Test Occupée* |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaTestDataInstructionsTest.kt` | Add AC7 — the README names `second-agent`, `qa-second-agent.sql`, the widened guard, the assignment handling and the cross-Agent clean-up; `AGENTS.md` and `CONTRIBUTING.md` unchanged and within budget |

No other file changes: `scripts/qa-sign-in.py`, `scripts/qa-templates/*`, `scripts/qa-fixtures/*`, the sandbox, the web apps, `ndopify-dto`, `ndopify-mail`, `ndopify-cli`, `ndopify-web-core`, `AGENTS.md`, `CONTRIBUTING.md`, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md` and `MEMORY.md` stay as they are.

## Global Constraints

- **API-1, API-3, API-4, API-8.** No shared contract, endpoint, DTO, enum or error code changes: the scripts keep calling the existing endpoints (`GET /v1/agents`, `GET /v1/agents/me`, `GET /v1/assignments`, `POST /v1/assignments/{id}/accept`, `POST /v1/assignments/{id}/decline`, `GET/POST /v1/mandates…`, `GET /v1/offers?…`, `POST /v1/offers/{id}/fall-through`, `GET /v1/users/{id}`, `POST /v1/qa/sign-in`) and read their existing responses. `QaSignInService.PERSONAS` gains one fixed key on the existing TEST-only endpoint.
- **AUTH-1, AUTH-2, AUTH-3, AUTH-4, AUTH-6, TRUST-5, SEC-1, SEC-4, SEC-5.** No new route or public surface; the TEST-only sign-in still requires the shared secret, takes a persona key from the fixed list only (never an e-mail), issues a one-hour non-renewable token for the persona's own application and tenant, and logs the fixed key only. Every QA write stays the QA persona's own act through its own token (each Agent accepts/declines only its own Assignment and cancels only its own Mandate; the Offer fall-through is the search mandate's Agent's alone); no admin, operator key, database write or signing bypass. `QA_SIGN_IN_SECRET`, `QA_EMAIL_DOMAIN`, `MAILPIT_*` come from the environment only; no secret, token, Mailpit credential, e-mail address or other persona's data reaches an output or an error.
- **TEN-1, TEN-2, TEN-4.** The tenant still comes from the persona token (`TenantContextFilter`), never a hand-written predicate nor `X-Tenant-ID` beside a token; the new seed rows belong to tenant 1 as the other TEST personas do; the guard searches with a signed-in Agent's token.
- **PRIV-2, PRIV-13, PRIV-19.** Every persona name, address and number is invented and visibly fictitious (`Claire Partagée (fictif)`, `second-agent@<QA_EMAIL_DOMAIN>`, `+237699000006`); no real person, phone, address, identity document or KYC image; logs, errors and outputs name persona keys, city ids, Agent ids and Mandate ids — never an e-mail address.
- **OPS-1, OPS-19, OPS-21.** Every HTTP call keeps its explicit timeout (`TIMEOUT_SECONDS = 15`); every wait is bounded (`wait_until` with `POLL_TIMEOUT_SECONDS = 60`, `LISTING_POLL_TIMEOUT_SECONDS = 600`), with at most one decline per QA Agent per Mandate and no retry loop; the existing `retry_on_version_conflict`/`fall_through_offer` retries stay (`RETRY_ATTEMPTS = 3`). The QA sign-in stays off outside TEST (`ndopify.qa.sign-in.enabled: false`), and the new migration lives in `db/migration/test/` only (never `common/`, `seed/` or `local/`).
- **DATA-1, DATA-2, DATA-8.** A new versioned TEST seed migration, never an edit of an existing migration, every insert a no-op when its row exists (idempotent, keyed on its natural key as `V65_0`/`V66_0`/`V67_0`), using the `${qaEmailDomain}` placeholder.
- **TDD-1, TDD-2, TDD-3, TDD-4, TDD-8.** A failing test first for each behaviour and refusal; every criterion has an `AC<n>` test at its level: the seed and sign-in by endpoint/seed tests (AC1), the QA scripts through the command line against the real test server (AC2–AC6), the profile and README by file-reading tests (AC7). Assertions use `kotlin.test`; mocks `mockito-kotlin`.
- **DRY-1, DRY-3, SOC-1, KISS-1, KISS-5, YAGNI-2.** One place for the QA Agent keys, the persona keys, the reserved cities, the assignment waiting/declining and the Mandate ending; the new helper names replace the single-agent ones (no dead `busy_agent`/`wait_for_pending_assignment`/`accept_assignment` left behind); the invented values stay in the templates, never in the Python.
- **DOC-2, DOC-3, DOC-4.** Code comments and error messages are English; the invented names are French and visibly fictitious; KDoc/README say why. `AGENTS.md` stays within 15,000 B and is not edited; `GLOSSARY.md` already defines **QA persona** and **QA domain** and is untouched.
- **Exact names and labels.** Persona key `second-agent`, name `Claire Partagée (fictif)`, address `second-agent@<QA_EMAIL_DOMAIN>`, WhatsApp `+237699000006`, Agent type `INDEPENDANT`, experience `INTERMEDIATE`, city `9520001` (*Ville Test Occupée*), neighbourhoods `9520011` and `9520012`, Partner Central access only, KYC `VERIFIED` with KYC case `qa-kyc-second-agent`. Reserved cities: `9520001` → `busy-agent` and `second-agent`; `9520002` → `new-agent`. Output keys keep #971's shape: `mandate`, `contract`, `label`, `unsigned-*`, `awaiting-*`, `cancelled-*`, `ended leftover offer`, `ended leftover mandate`, `ended offer`, `ended mandate`, `nothing to end`.
- **Do not change:** `scripts/qa-sign-in.py`; any existing migration; the product endpoints, DTOs, `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md`, `MEMORY.md`, `AGENTS.md`, `CONTRIBUTING.md`, PRD-010, PRD-011; the plans and checklists of the other stories (#941, #959 and #942 add their own co-brokered starting states in their own plans/PRs); the web apps, sandbox, `ndopify-mail`, `ndopify-cli`, `ndopify-web-core`.

## Review Focus

- **The fixed list stays fixed and TEST-only.** `QaSignInService.PERSONAS` maps `second-agent` to `ApplicationCode.PARTNER_CENTRAL`, no other key or application changes, an unknown value or an e-mail is still 400 without echo, and the `@ConditionalOnProperty` gate and every 401/409 path are untouched. The new seed is under `db/migration/test/` only, never `common/`, `seed/` or `local/`, is idempotent row by row, and creates no Customer, confirmed address, identity document, KYC image, payment method, auth factor or role.
- **The reserved-city guard compares the whole set, and names no address.** `check_reserved_cities` requires *Ville Test Occupée* to hold exactly the verified Agents `busy-agent@<QA_EMAIL_DOMAIN>` and `second-agent@<QA_EMAIL_DOMAIN>`, and *Ville Test Nouvelle* exactly `new-agent@<QA_EMAIL_DOMAIN>`; an extra verified Agent, a missing one or another address stops the set-up before any write, naming the city id, the expected persona keys and the found Agent ids — never an e-mail. `check_persona_addresses` covers every key of `PERSONA_KEYS` (including `second-agent`), signs every persona in, and names **all** the persona keys whose `GET /v1/users/{id}` address does not end with the QA domain (a single wrong account still names its one key) — never an address.
- **The intended Agent takes each Mandate.** `take_assignment` polls `pending_assignment` (each QA Agent's PENDING Assignment for the Mandate) through `wait_until`; a PENDING Assignment on another QA Agent is declined once with that Agent's own token (`POST /v1/assignments/{id}/decline`; one decline per Agent at most, never a loop), and the intended Agent's Assignment is accepted with its own token; the bounded wait fails with a `QaError` naming the intended key and the Mandate id. Dispatch re-offers after the decline's commit (`AssignmentEventListener.onAssignmentClosed`, `@Async @TransactionalEventListener(AFTER_COMMIT)`), and a declined Agent is excluded for that Mandate (`MandateDispatcher.findCandidates`'s `declinedIds`). A Mandate is never accepted by both Agents, and the existing same-Agent story states (#953, #936) still target `busy-agent`.
- **The clean-up reaches both Agents and falls through as the right one.** `end_open_qa_mandates` unions the Assignments of both QA Agents, reads each Mandate with the first QA Agent token that can, and ends only `Vérification QA #<story> (fictif)` Mandates of the story (all stories when None). For an Under-offer Mandate whose Agent is a QA Agent it reads the accepted Offer from that Mandate's offers thread with that Mandate's Agent's token (`mandate-id` for a search mandate, `listing-mandate-id` for a listing mandate), resolves the Offer's search mandate's Agent (`offer.mandateId` → its `agentId`, read as a QA Agent) and calls `POST /v1/offers/{id}/fall-through` with the **Buyer's Agent's** token only (the listing's Agent is refused 403 `MANDATE_ACCESS_DENIED`); a 409 `offer:not-owner-approved` skips, a 409 `offer:version-conflict` retries as #971's `fall_through_offer` does. Each Mandate is then cancelled by its own Agent's token, after that Agent accepts its PENDING Assignment when it has one; a Mandate of neither QA Agent is an error naming ids only; other stories' and non-QA Mandates are untouched.
- **Nothing leaks and nothing else moves.** No output, error or log carries a secret, token, Mailpit credential or e-mail address; the printed keys stay #971's; the scripts sign in both QA Agents on every set-up and clean-up (so both Agents' leftovers are always discovered); `qa-setup.py` still needs `MAILPIT_*` only for story 936; `AGENTS.md`, `CONTRIBUTING.md`, `GLOSSARY.md` and the four project documents are untouched; `scripts/qa-sign-in.py` is unchanged because it already accepts any key the server accepts.
- **Glossary and vocabulary.** QA persona, QA domain, Agent, Dispatch, Assignment, Mandate, Deal, Offer, Under offer, Buyer's Agent, Listing's Agent, Partner Central, E-signature portal are used as `GLOSSARY.md` defines them; no *Avoid* word is introduced. `second-agent` is the persona key, not a UI label.

---

### Task 1: The `second-agent` TEST seed and fixed sign-in key (AC1)

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/test/V{next}_0__qa-second-agent.sql` (next free version when implemented: `V68_0` after `V67_0` unless another migration landed first)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/security/server/service/QaSignInService.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaSecondAgentSeedTest.kt`
- Modify: `modules/ndopify-server/src/test/resources/db/test/security/QaSignInEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSignInEndpointTest.kt`

**Interfaces:**
- `QaSignInService.PERSONAS` gains `"second-agent" to ApplicationCode.PARTNER_CENTRAL,` after `"rejected-agent"`: the fixed list becomes `busy-agent`, `new-agent`, `rejected-agent`, `second-agent`, `contract-party`, `buyer`. Its KDoc names the four Agents (`busy-agent`, `new-agent`, `rejected-agent`, `second-agent`) and the two Customers (`contract-party`, `buyer`). No other branch changes: an unknown value or an e-mail is still 400 without echo, a missing account/membership/access still 409, the log names only a fixed key.
- The seed `V{next}_0__qa-second-agent.sql` mirrors `V65_0__qa-personas.sql`'s Agent blocks and `V67_0__qa-buyer.sql`'s idempotent style, with the header comment `-- PRD-010 §7 / #973: the second-agent QA persona: a second verified Agent of Ville Test Occupée for two-Agent deals. TEST only (loaded by application-test.yml, never LOCAL or PROD). ... Invented data only: no identity document, image, payment method, Customer or role; Partner Central access without role. Every insert is a no-op when the row exists, keyed on its natural key.`:

  ```sql
  INSERT INTO T_USER (email)
  SELECT 'second-agent@${qaEmailDomain}' FROM DUAL
  WHERE NOT EXISTS (SELECT 1 FROM T_USER WHERE email = 'second-agent@${qaEmailDomain}');

  INSERT INTO T_PARTY (tenant_id, first_name, last_name, email, kyc_status)
  SELECT 1, 'Claire', 'Partagée (fictif)', 'second-agent@${qaEmailDomain}', 'VERIFIED' FROM DUAL
  WHERE NOT EXISTS (
      SELECT 1 FROM T_PARTY WHERE tenant_id = 1 AND email = 'second-agent@${qaEmailDomain}'
  );

  INSERT INTO T_MEMBERSHIP (tenant_id, user_id, party_id)
  SELECT 1, u.id, p.id
  FROM T_USER u
  JOIN T_PARTY p ON p.tenant_id = 1 AND p.email = u.email
  WHERE u.email = 'second-agent@${qaEmailDomain}'
    AND NOT EXISTS (SELECT 1 FROM T_MEMBERSHIP m WHERE m.tenant_id = 1 AND m.user_id = u.id);

  INSERT INTO T_USER_APPLICATION (membership_id, application_id)
  SELECT m.id, a.id
  FROM T_MEMBERSHIP m
  JOIN T_USER u ON u.id = m.user_id
  JOIN T_APPLICATION a ON a.code = 'partner-central'
  WHERE m.tenant_id = 1 AND u.email = 'second-agent@${qaEmailDomain}'
    AND NOT EXISTS (
        SELECT 1 FROM T_USER_APPLICATION ua WHERE ua.membership_id = m.id AND ua.application_id = a.id
    );

  INSERT INTO T_AGENT (tenant_id, party_id, whatsapp_number, agent_type, experience_level, city_id, joined_at)
  SELECT 1, p.id, '+237699000006', 'INDEPENDANT', 'INTERMEDIATE', 9520001, NOW()
  FROM T_PARTY p
  WHERE p.tenant_id = 1 AND p.email = 'second-agent@${qaEmailDomain}'
    AND NOT EXISTS (SELECT 1 FROM T_AGENT a WHERE a.party_id = p.id);

  INSERT INTO T_AGENT_NEIGHBORHOOD (agent_id, neighborhood_id)
  SELECT a.id, 9520011
  FROM T_AGENT a JOIN T_PARTY p ON p.id = a.party_id
  WHERE p.tenant_id = 1 AND p.email = 'second-agent@${qaEmailDomain}'
    AND NOT EXISTS (
        SELECT 1 FROM T_AGENT_NEIGHBORHOOD nb WHERE nb.agent_id = a.id AND nb.neighborhood_id = 9520011
    );

  INSERT INTO T_AGENT_NEIGHBORHOOD (agent_id, neighborhood_id)
  SELECT a.id, 9520012
  FROM T_AGENT a JOIN T_PARTY p ON p.id = a.party_id
  WHERE p.tenant_id = 1 AND p.email = 'second-agent@${qaEmailDomain}'
    AND NOT EXISTS (
        SELECT 1 FROM T_AGENT_NEIGHBORHOOD nb WHERE nb.agent_id = a.id AND nb.neighborhood_id = 9520012
    );

  INSERT INTO T_KYC_CASE (id, tenant_id, party_id, status)
  SELECT 'qa-kyc-second-agent', 1, p.id, 'VERIFIED'
  FROM T_PARTY p
  WHERE p.tenant_id = 1 AND p.email = 'second-agent@${qaEmailDomain}'
    AND NOT EXISTS (SELECT 1 FROM T_KYC_CASE c WHERE c.id = 'qa-kyc-second-agent');
  ```
- `QaSignInEndpoint.sql` adds, beside #971's rows (max user 1004, party 1104, membership 1204, access 1304, Agent 1403): user 1005 `second-agent@qa.invalid`, party 1105 `1|Claire|Partagée (fictif)|VERIFIED`, membership 1205, `T_USER_APPLICATION` 1305 → application 3 (partner-central), Agent 1404 → party 1105 (`+237699000006`, `INDEPENDANT`, `INTERMEDIATE`, city 9520001, `NOW()`), and KYC case `qa-kyc-second-agent` `VERIFIED`.
- `QaSignInEndpointTest` adds `SECOND_USER_ID = 1005L`, `SECOND_PARTY_ID = 1105L`; `"second-agent" to (SECOND_USER_ID to SECOND_PARTY_ID)` to the `personas` map of `AC2 - each fixed QA persona signs in as its own partner-central Agent in the tenant`; and a new `AC1 - the second-agent QA persona signs in as its Partner Central Agent in the tenant` calling `success("second-agent")`, asserting 200, a token decoding to user 1005, party 1105, tenant 1, `ApplicationCode.PARTNER_CENTRAL`, no `ADMIN` role, and `verify(log).success("second-agent", SECOND_USER_ID)`.
- `QaSecondAgentSeedTest` mirrors `QaBuyerSeedTest` (`@Sql("/db/test/clean.sql")`, `TenantAwareEndpointIntegrationTest`): its `seed()` inserts the `T_TENANT` row 1 if absent **and** the three `T_LOCATION` rows the Agent needs — `9520001` *Ville Test Occupée* (`CITY`, CM) and its `9520011` *Quartier Test Occupé 1* and `9520012` *Quartier Test Occupé 2* (`NEIGHBORHOOD`, parent `9520001`) — because `clean.sql` empties `T_LOCATION` and `T_AGENT`/`T_AGENT_NEIGHBORHOOD` have foreign keys to it; then it reads the one `V[0-9._]+__qa-second-agent\.sql` in `db/migration/test/` with `${qaEmailDomain}` replaced by `qa.example` and executes it with `ScriptUtils`.
  - `AC1 - the TEST seed creates the second-agent QA persona as a verified Agent of Ville Test Occupée` asserts the user `second-agent@qa.example`, party `1|Claire|Partagée (fictif)|VERIFIED`, membership `1|false|second-agent@qa.example|<partyId>`, applications `[partner-central]`, zero `T_USER_APPLICATION_ROLE` and zero `T_CUSTOMER`/`T_IDENTIFICATION`/`T_KYC_IMAGE`/`T_PAYMENT_METHOD`/`T_AUTH_FACTOR` rows, the `T_AGENT` row `1|9520001|INDEPENDANT|INTERMEDIATE|+237699000006`, its `T_AGENT_NEIGHBORHOOD` rows `[9520011, 9520012]`, and KYC case `qa-kyc-second-agent` `VERIFIED|null`.
  - `AC1 - re-applying the seed keeps one account, one Agent and two neighbourhoods` runs it twice and asserts one row each in `T_USER`, `T_PARTY`, `T_MEMBERSHIP`, `T_USER_APPLICATION`, `T_AGENT`, `T_KYC_CASE`, two `T_AGENT_NEIGHBORHOOD` rows and the three seeded locations.

**Steps:**
- [ ] **Step 1: Write the seed and sign-in tests first.**
  - `QaSecondAgentSeedTest` as above.
  - `QaSignInEndpointTest` changes as above.
- [ ] **Step 2: Run the tests red**: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSecondAgentSeedTest,QaSignInEndpointTest'`.
- [ ] **Step 3: Add the seed and the persona.** Create `V{next}_0__qa-second-agent.sql` (take the next free TEST version; after `V67_0` it is `V68_0` unless another migration landed) and add `"second-agent" to ApplicationCode.PARTNER_CENTRAL,` to `QaSignInService.PERSONAS`; update its KDoc.
- [ ] **Step 4: Run the tests green** with the same command.

---

### Task 2: The QA scripts — Agent sessions, widened guard, intended-Agent assignment and cross-Agent clean-up (AC2–AC6)

**Files:**
- Modify: `scripts/qa_common.py`
- Modify: `scripts/qa-setup.py`
- Modify: `scripts/qa-cleanup.py`

**Interfaces:**
- `scripts/qa_common.py` changes (Python 3 standard library only; every HTTP call through `api()`/`upload()` with the existing 15 s timeout; `wait_until`, `retry_on_version_conflict` and `is_error` reused; no dead single-agent helper left):
  - Constants:
    ```python
    QA_AGENT_KEYS = ("busy-agent", "second-agent")
    PERSONA_KEYS = ("busy-agent", "new-agent", "rejected-agent", "second-agent", "contract-party", "buyer")
    RESERVED_CITIES = {9520001: ("busy-agent", "second-agent"), 9520002: ("new-agent",)}
    ```
  - `current_agent(server_url, token) -> dict` (renamed from `busy_agent`): `GET /v1/agents/me`; its existing error (`QaError("the caller has no agent account in this tenant")`) stays.
  - `sign_in_agents(server_url, partner_central_url) -> dict[str, tuple[str, int]]`: for each key of `QA_AGENT_KEYS`, `token = sign_in(key, server_url, partner_central_url)`, `agent = current_agent(server_url, token)`, mapping `key -> (token, int(agent["id"]))`.
  - `pending_assignment(server_url, agents, mandate_id) -> tuple[str, dict] | None`: for each key of `agents`, `GET /v1/assignments?agent-id=<id>&mandate-id=<mandate_id>&status=PENDING` with that Agent's token; returns the first `(key, assignment)` or None.
  - `take_assignment(server_url, agents, mandate_id, intended="busy-agent") -> None`: bounded poll through `wait_until(f"no assignment was offered to {intended} for mandate {mandate_id}", ...)`, `POLL_TIMEOUT_SECONDS`: when the PENDING Assignment belongs to `intended`, accepts it with that Agent's own token; when it belongs to another QA Agent not yet declined on this Mandate, declines it with that Agent's own token (`POST /v1/assignments/{id}/decline`, no body) once, then keeps polling; a PENDING Assignment offered again to an already-declining Agent raises `QaError(f"mandate {mandate_id} was offered again to {key} after its decline")` instead of looping; the timeout raises the `wait_until` `QaError` naming the intended key, the Mandate id and the bound. Replaces `wait_for_pending_assignment` and `accept_assignment`, which are deleted.
    ```python
    def take_assignment(server_url: str, agents: dict[str, tuple[str, int]], mandate_id: int,
                        intended: str = "busy-agent") -> None:
        declined: set[str] = set()

        def poll():
            pending = pending_assignment(server_url, agents, mandate_id)
            if pending is None:
                return None
            key, assignment = pending
            if key == intended:
                api(server_url, "POST", f"/v1/assignments/{assignment['id']}/accept", token=agents[key][0])
                return True
            if key in declined:
                raise QaError(f"mandate {mandate_id} was offered again to {key} after its decline")
            api(server_url, "POST", f"/v1/assignments/{assignment['id']}/decline", token=agents[key][0])
            declined.add(key)
            return None

        wait_until(
            f"no assignment was offered to {intended} for mandate {mandate_id}",
            poll,
            lambda accepted: accepted,
            POLL_TIMEOUT_SECONDS,
        )
    ```
  - Agent-keyed helpers replace their `busy_token`/`busy_id` parameters by the `agents` mapping; each takes an optional intended/Agent key defaulting to `"busy-agent"` and uses `agents[key][0]` for the acting Agent's token, so a future co-brokered story state can pass `second-agent`:
    - `request_approval(server_url, agents, mandate_id, agent="busy-agent") -> str`
    - `submit_and_sign_mandate(server_url, template_body, submitter_token, agents, intended="busy-agent") -> tuple[int, str]` — creates the Mandate as the submitter, `take_assignment(..., mandate_id, intended)`, requests approval as `intended`, has the submitter sign, and confirms APPROVED/SIGNED with `agents[intended][0]` and the submitter's token.
    - `request_unsigned_contract(server_url, template_body, submitter_token, agents, intended="busy-agent") -> tuple[int, str, str]` — same until request-approval, no signature; returns `(mandate_id, contract_id, partyId)`.
    - `create_and_publish_listing(server_url, agents, mandate_id, listing_template, fixture_dir, agent="busy-agent") -> int` — same flow as today (checklist sections, five photo uploads, `verify`, `publish` with the 409 `listing:not-verified` tolerance, the bounded verify/publish polls) with `agents[agent][0]`.
    - `accept_match(server_url, agents, buyer_token, search_mandate_id, listing_id, search_agent="busy-agent") -> int` — `search_agent` is the search mandate's Agent, the only one that proposes its Match; `buyer_token` accepts.
    - `create_and_accept_offer(server_url, agents, buyer_token, owner_token, search_mandate_id, listing_mandate_id, match_id, template, email_domain, search_agent="busy-agent", listing_agent="busy-agent") -> int` — acts as `search_agent` (the Buyer's Agent: creates, sends, reads the Offer and reads the Mailpit link, with `retry_on_version_conflict` on send/sign/approve as today) and reads each Mandate with **its own** Agent's token while waiting for both to be Under offer (`search_agent` for the search mandate, `listing_agent` for the listing mandate), so a co-brokered Deal works.
    - `create_lease_agreement(server_url, agents, listing_mandate_id, template, listing_agent="busy-agent") -> tuple[str, str, str]` — keeps the `retry_on_version_conflict` calls on create/send.
    - `cancel_lease_agreement(server_url, agents, lease_id, listing_agent="busy-agent") -> None` — keeps the retry.
  - Agent resolution helpers:
    ```python
    def agent_key_for(agents: dict[str, tuple[str, int]], agent_id: int | None) -> str | None:
        return next((key for key, (_, aid) in agents.items() if aid == agent_id), None)


    def offer_search_agent_key(server_url: str, agents: dict[str, tuple[str, int]],
                               offer_id: int, reader_token: str) -> str:
        offer = get_offer(server_url, reader_token, offer_id)
        search_mandate_id = int(offer.get("mandateId", -1))
        mandate = next(
            (found for token, _ in agents.values()
             if (found := get_mandate_or_none(server_url, token, search_mandate_id)) is not None),
            None,
        )
        key = agent_key_for(agents, (mandate or {}).get("agentId"))
        if search_mandate_id <= 0 or mandate is None or key is None:
            raise QaError(f"offer {offer_id}'s search mandate {search_mandate_id} is not a QA agent's")
        return key
    ```
  - `end_mandate(server_url, agents, assignments_by_agent, mandate) -> str | None`: skips CLOSED/CANCELLED; resolves the Mandate's Agent key from `mandate["agentId"]` through `agent_key_for`; when unset, finds the Mandate's PENDING Assignment across `assignments_by_agent` and accepts it with that Agent's token; a Mandate of neither QA Agent with no pending Assignment raises `QaError(f"mandate {mandate_id} is not a QA agent's and has no pending assignment to accept")`; cancels with that Agent's token (`CANCELLATION_CODE`/`CANCELLATION_REASON`), re-reads and requires CANCELLED, returns `str(mandate_id)`.
  - `end_open_qa_mandates(server_url, agents, story_id) -> tuple[list[int], list[int]]`:
    1. `assignments_by_agent = {key: list_assignments(server_url, token, agent_id) for key, (token, agent_id) in agents.items()}`; the candidate `mandate_ids` are the sorted union of their `mandateId`s.
    2. For each Mandate id, find `reader_key`, the first key of `agents` whose token's `get_mandate_or_none` returns it; skip when none does. Skip a non-QA label, another story when `story_id` is set, and CLOSED/CANCELLED.
    3. Resolve `owner_key = agent_key_for(agents, mandate.get("agentId")) or reader_key` and `owner_token = agents[owner_key][0]`. For an UNDER_OFFER Mandate, call `accepted_offer_for_mandate(server_url, owner_token, mandate)`; when an accepted Offer is found, resolve `buyer_key = offer_search_agent_key(server_url, agents, offer_id, owner_token)` and call `fall_through_offer(server_url, agents[buyer_key][0], offer_id)`; on true record `offer_id` in `ended_offers` and re-read the Mandate with `owner_token` (continue when gone or CLOSED/CANCELLED).
    4. Call `end_mandate(server_url, agents, assignments_by_agent, mandate)` and collect the ended id.
    5. Return `(sorted(ended_offers), ended_mandates)` (mandates in the order they were ended, as #971 returns).
  - `check_reserved_cities(server_url, token, email_domain)`: for each city id and its tuple of persona keys, `GET /v1/agents?city-id=<id>&kyc-status=VERIFIED&limit=100` must return exactly the verified Agents whose lowercased party e-mail is `<key>@<email_domain>` for those keys (same count and same set); on any extra, missing or other-address Agent raise `QaError(f"reserved city {city_id} must hold only the verified QA personas {', '.join(personas)}; found agent(s): {found}")` with `found` the sorted Agent ids joined or `none` — never an e-mail.
  - `check_persona_addresses(server_url, partner_central_url, esignature_portal_url, email_domain)`: the portal map adds `"second-agent": partner_central_url`; it signs in and reads `GET /v1/users/{userId}` for every key of `PERSONA_KEYS`, collects every persona whose account address does not end with `@<email_domain>`, and raises once after the loop naming the offending keys alone — `QA persona <key> address is not at the QA domain` for one, `QA personas <keys> addresses are not at the QA domain` for several (comma-joined) — never an address. Why all keys: every persona the server signs in has its account at the server's single QA domain, so a `QA_EMAIL_DOMAIN` mismatch offends every key; naming them all pins that `second-agent` is checked, while one wrong account still names its one key.
- `scripts/qa-setup.py`:
  - module docstring names both QA Agents.
  - `main`: after the environment checks, `step = "sign in as the QA agents"; agents = qa_common.sign_in_agents(server_url, partner_central_url)`; keep `resolve_tenant` and the `contract-party` sign-in; `step = "end the earlier QA leftovers"; leftover_offers, leftover_mandates = qa_common.end_open_qa_mandates(server_url, agents, None)` and print each `ended leftover offer:` / `ended leftover mandate:`; `step = "check the reserved cities"; qa_common.check_reserved_cities(server_url, agents["busy-agent"][0], email_domain)`; `step = "check the persona addresses"; qa_common.check_persona_addresses(server_url, partner_central_url, tenant["eSignaturePortalUrl"], email_domain)`; create the signed Mandate with `submit_and_sign_mandate(server_url, load_template("signed-mandate.json", story, email_domain), contract_party_token, agents)`; story 953 with `request_unsigned_contract(..., contract_party_token, agents)`; story 936 as today (keeping `step = "sign in as buyer"` and `buyer_token` there) via `create_under_offer_state(server_url, story, email_domain, agents, contract_party_token, buyer_token, state, available_from, lease_start_date)` whose Agent actions pass `agents` (default intended `busy-agent`, same-Agent deals) to `submit_and_sign_mandate`, `create_and_publish_listing`, `accept_match`, `create_and_accept_offer`, `create_lease_agreement` and `cancel_lease_agreement`. No `busy_token`/`busy_id` local remains.
- `scripts/qa-cleanup.py`: docstring names both QA Agents; `agents = qa_common.sign_in_agents(server_url, partner_central_url)`; `offers, mandates = qa_common.end_open_qa_mandates(server_url, agents, story)`; the output (`ended offer: <id>`, `ended mandate: <id>`, `nothing to end`) and error shape stay. It still needs only `QA_SIGN_IN_SECRET`.

**Steps:**
- [ ] **Step 1: Write the endpoint tests that pin the scripts first** (Task 3): AC2's widened guard, AC3's address guard, AC4's decline path, AC5's co-brokered leftover and AC6's cross-Agent clean-up. Run them red: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSetUpScriptEndpointTest'`.
- [ ] **Step 2: Implement** the `qa_common.py` changes and update `qa-setup.py` and `qa-cleanup.py` as above.
- [ ] **Step 3: Check the Python compiles**: `python3 -m py_compile scripts/qa_common.py scripts/qa-setup.py scripts/qa-cleanup.py scripts/qa-sign-in.py`.

---

### Task 3: Endpoint tests for the widened guard, intended-Agent routing and cross-Agent data (AC2–AC6)

**Files:**
- Modify: `modules/ndopify-server/src/test/resources/db/test/security/QaSetUpScriptEndpoint.sql`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/endpoint/QaSetUpScriptEndpointTest.kt`

**Interfaces:**
- `QaSetUpScriptEndpoint.sql` adds, beside #971's rows (max user 45, party 145, membership 45, access 4305, Agent 1403): user 46 `second-agent@qa.invalid`, party 146 `1|Claire|Partagée (fictif)|VERIFIED`, membership 46, `T_USER_APPLICATION` 4306 → application 3 (partner-central), Agent 1404 → party 146 (`+237699000006`, `INDEPENDANT`, `INTERMEDIATE`, city 9520001, `NOW()`), `T_AGENT_NEIGHBORHOOD` (1404, 9520011) and (1404, 9520012); no customer, confirmed e-mail, role or KYC case, like the fixture's other Agents. The header comment lists the six QA personas (four Agents, two Customers).
- `QaSetUpScriptEndpointTest` adds `SECOND_AGENT_ID = 1404L`, `SECOND_AGENT_PARTY_ID = 146L`; reuses its existing helpers (`runSetup`/`runCleanup`, `status`, `row`, `printedValue`, `printedState`, `assertNoSecretOrToken`, `insertMandate`, `insertAssignment`, `insertContract`, `insertVerifiedAgent`, `assertReservedCityStopsSetUp`, `mandateCount`, `assignmentStatus`). Existing #971 tests stay as they are and remain green, except `AC5 - a QA persona whose address is not at the QA domain stops the set-up before it creates anything`, which also sets `second-agent`'s party e-mail to `second-agent@autre.invalid` (`UPDATE T_PARTY SET email = 'second-agent@autre.invalid' WHERE id = ?, SECOND_AGENT_PARTY_ID`) so the widened reserved-city guard passes and the address guard is the guard that refuses.
- New tests (names carry their `AC<n>` label, no `:`, reusing the existing helpers):
  - `AC2 - a missing second Agent in Ville Test Occupée stops the set-up before it creates anything`: `UPDATE T_PARTY SET kyc_status = 'REJECTED' WHERE id = ?, SECOND_AGENT_PARTY_ID`; the set-up exits non-zero, prints `9520001`, `busy-agent`, `second-agent` and the remaining verified Agent id `1401`, prints no e-mail address and creates no Mandate. (#971's existing test that rejects `busy-agent`'s KYC still covers the other missing persona; its two intruder tests still cover an extra verified Agent in either city, the error naming the city id and the intruder Agent id.)
  - `AC2 - the set-up passes when Ville Test Occupée holds both QA Agents and Ville Test Nouvelle only new-agent`: `runSetup()` (the default fixture, with `second-agent` verified) exits 0, prints `mandate`, `contract` and `label`, and the created Mandate is APPROVED in 9520001 held by `BUSY_AGENT_ID`.
  - `AC3 - the address guard checks the address of the second QA Agent`: align the three reserved Agents' party e-mails with another domain (`UPDATE T_PARTY SET email = '<key>@autre.invalid' WHERE id IN (...)` for `BUSY_AGENT_PARTY_ID`, `SECOND_AGENT_PARTY_ID`, `NEW_AGENT_PARTY_ID`), run `runSetup(env = baseEnv(emailDomain = "autre.invalid"))`; exits non-zero, output contains `check the persona addresses` and `second-agent`, contains no `autre.invalid` and no `@qa.invalid`, and creates no Mandate.
  - `AC4 - the intended Agent takes the Mandate when the other QA Agent declines the first offer`: `UPDATE T_AGENT SET last_assigned_at = NOW() WHERE id = ?, BUSY_AGENT_ID` so `second-agent` (never assigned, fairness 1.0 with the disabled jitter of the `qa` profile) wins the first Dispatch; run `runSetup(STORY)`; exits 0, no secret/token/email; the printed Mandate's `T_MANDATE.agent_id` is `BUSY_AGENT_ID`; its `T_ASSIGNMENT` rows are one `DECLINED` for `SECOND_AGENT_ID` and one `ACCEPTED` for `BUSY_AGENT_ID`; the Mandate is APPROVED and its Contract SIGNED.
  - `AC5 - the set-up ends a co-brokered Under-offer leftover held by the two QA Agents`: run `runSetup(STORY_UNDER_OFFER)` first (936's two real Under-offer Deals, both same-Agent `busy-agent`); make them co-brokered by reassigning one Deal's search mandate (`UPDATE T_MANDATE SET agent_id = SECOND_AGENT_ID WHERE id = ?` with the `mandate_id` of its Offer) and its ACCEPTED Assignment to `SECOND_AGENT_ID`, and the other Deal's listing mandate (`cancelled.mandateId`) and its ACCEPTED Assignment to `SECOND_AGENT_ID`; insert a non-labelled Mandate 903 (`insertMandate(903, MandateStatus.APPROVED, "Portail bleu", agentId = BUSY_AGENT_ID)` + ACCEPTED assignment); then run `runSetup(STORY)`. Exits 0, no secret/token/email; the two Offers are OWNER_APPROVED with `closed_at` set and `close_reason` FALL_THROUGH and printed as `ended leftover offer: <id>` (the Buyer's Agent — `second-agent` for the reassigned search side, `busy-agent` for the other — fell them through); every labelled mandate (the base mandate, `awaiting`/`cancelled` mandates and both search mandates) is CANCELLED and printed as `ended leftover mandate: <id>`; the unsigned Lease agreements are CANCELLED; Mandate 903 stays APPROVED; the new set-up's Mandate is APPROVED and held by `busy-agent`; the personas' states are unchanged (`new-agent` owns nothing, `rejected-agent` REJECTED, `busy-agent` and `second-agent` VERIFIED).
  - `AC6 - the clean-up ends the labelled Mandates of the story held by either QA Agent`: seed Mandate 931 (APPROVED, label, `agentId = SECOND_AGENT_ID`, ACCEPTED assignment to `SECOND_AGENT_ID`), Mandate 932 (PENDING_ASSIGNMENT, label, PENDING assignment to `SECOND_AGENT_ID`), Mandate 933 (APPROVED, non-labelled, `agentId = SECOND_AGENT_ID`, ACCEPTED assignment) and a Mandate held by `BUSY_AGENT_ID` from `runSetup(STORY)`; run `runCleanup()`; exits 0, prints `ended mandate:` for 931, 932 and the set-up Mandate, leaves 933 APPROVED, all ended Mandates CANCELLED with no PENDING Assignment left on 932, and a second `runCleanup()` prints `nothing to end`. The existing `AC6` clean-up tests (#971's) stay green unchanged.

**Steps:**
- [ ] **Step 1: Extend the SQL fixture and the test class** as above; the new tests run red against #971's scripts.
- [ ] **Step 2: Run the security/QA suite green** after Task 2:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSetUpScriptEndpointTest,QaSignInEndpointTest,QaTestEnvironmentConfigTest,QaTestDataInstructionsTest,QaBuyerSeedTest,QaSecondAgentSeedTest,QaContractPartySeedTest,QaPersonasSeedTest'`.
- [ ] **Step 3: Run the module's full verify before the push**: `python3 ~/.bir/kit/scripts/verify.py full server` (ktlint, tests, JaCoCo gate; needs the local MySQL and SMTP).

---

### Task 4: Profile and documentation (AC7)

**Files:**
- Modify: `.agents/project-profile.yaml`
- Modify: `modules/ndopify-server/README.md`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaTestEnvironmentConfigTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/service/QaTestDataInstructionsTest.kt`

**Interfaces:**
- `.agents/project-profile.yaml` under `environment.test.personas`:
  - reword `busy-agent`'s description (today `A verified agent who receives the checks' mandates, alone in Ville Test Occupée (Partner Central)`) to `One of the two verified agents of Ville Test Occupée, who receive the checks' mandates (Partner Central)`;
  - add, after `rejected-agent` (anywhere in the block):
    ```yaml
          second-agent:
            description: The second verified agent of Ville Test Occupée, for two-Agent deals (Partner Central)
            auth:
              type: command
              run: python3 scripts/qa-sign-in.py second-agent ${NDOPIFY_SERVER_URL} https://ndopify-partner-central-test-1c1ff4528350.herokuapp.com {state}
    ```
  - no `fresh` command, no secret, no domain; `before[0].timeout: 1800` from #971 and the sandbox block stay as they are.
- `modules/ndopify-server/README.md` (targeted edits under the badge block):
  - *QA persona sign-in on TEST*: the TEST migrations `V65_0`, `V66_0`, `V67_0` and the new `V{next}_0__qa-second-agent.sql` create the six fixed QA persona accounts — the four Agents `busy-agent` (verified, one of the two verified Agents of *Ville Test Occupée*), `second-agent` (Claire Partagée (fictif), verified, the second verified Agent of *Ville Test Occupée*), `new-agent` (verified and owning nothing, alone in *Ville Test Nouvelle*) and `rejected-agent` (KYC rejected, *Ville Test Occupée*) with Partner Central access only, plus the two Customers `contract-party` and `buyer` with E-signature access only; the profile lists the six account personas and `visitor`; the fixed list accepts the six persona keys, Partner Central tokens for its Agents and E-signature tokens for its Customers; add the `python3 scripts/qa-sign-in.py second-agent <TEST server URL> <TEST Partner Central URL> <state file>` example.
  - *QA data on TEST*: the set-up signs in as both QA Agents (`busy-agent` and `second-agent`) and `contract-party` (and `buyer` for 936); ends earlier QA-labelled leftovers of any story across both Agents (accepted Offers fallen through by the Buyer's Agent, then each Mandate cancelled by its own Agent); the reserved-city guard requires *Ville Test Occupée* to hold exactly the two verified QA Agents `busy-agent` and `second-agent`, and *Ville Test Nouvelle* only `new-agent`, any other or missing verified Agent stopping it naming the city and Agent ids; the address guard checks all six persona keys and names every offending persona key; the assignment handling: when Dispatch offers a Mandate to the other QA Agent, that Agent declines the Assignment once and the intended Agent accepts it; the clean-up ends the story's open labelled Mandates whichever QA Agent holds them, the Buyer's Agent falling each accepted Offer through first. The README names the new migration as `qa-second-agent.sql`.
- `QaTestEnvironmentConfigTest`:
  - the TEST persona set in `AC1` becomes `setOf("busy-agent", "new-agent", "rejected-agent", "second-agent", "contract-party", "buyer", "visitor")`; add `signIn(personas, "second-agent", PARTNER_CENTRAL)`; the sandbox persona set stays #971's.
  - add `AC7 - the profile lists the second-agent persona and names the two verified Agents of Ville Test Occupée`: the `second-agent` description names *Ville Test Occupée*, the `busy-agent` description names *Ville Test Occupée*, the `new-agent` description says `alone` in *Ville Test Nouvelle* (without pinning the exact wording), and `second-agent` has no `fresh` command.
- `QaTestDataInstructionsTest`: add `AC7 - the server README documents the second-agent persona, the widened guard and the two-Agent clean-up`: `modules/ndopify-server/README.md` contains `second-agent`, `qa-second-agent.sql`, `six fixed QA personas`, `decline`, `Buyer's Agent` and `Ville Test Nouvelle`; `AGENTS.md` and `CONTRIBUTING.md` need no change and `AGENTS.md` stays ≤ 15,000 B (its existing tests keep that budget check).

**Steps:**
- [ ] **Step 1: Write the profile and README assertions first**, run them red: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaTestEnvironmentConfigTest,QaTestDataInstructionsTest'`.
- [ ] **Step 2: Edit the profile and README as above** (targeted README edits; keep the badge block); run `bash .github/scripts/check-agent-docs.sh` and confirm `AGENTS.md` is within 15,000 B.
- [ ] **Step 3: Run the tests green** with the same command.

---

### Task 5: Final checks

- [ ] **Step 1: Run the whole QA/security suite and the server verification**:
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='QaSetUpScriptEndpointTest,QaSignInEndpointTest,QaTestEnvironmentConfigTest,QaTestDataInstructionsTest,QaBuyerSeedTest,QaSecondAgentSeedTest,QaContractPartySeedTest,QaPersonasSeedTest'`, then `python3 ~/.bir/kit/scripts/verify.py full server`. Expected: every suite, ktlint and the JaCoCo gate pass (local MySQL and SMTP).
- [ ] **Step 2: Check the tree and the untouched files**: `git status` shows no `.bir/` record, no `GLOSSARY.md`, `PRODUCT.md`, `DESIGN.md`, `ARCHITECTURE.md`, `AGENTS.md`, `CONTRIBUTING.md` or `MEMORY.md` change and no change outside the files listed above; `bash .github/scripts/check-agent-docs.sh` prints ok for `AGENTS.md` and `ARCHITECTURE.md`; the developer adds `MEMORY.md` only if this story taught a lesson with no other home.

---

## QA

The story is checked on TEST for the persona and the set-up on real TEST data; the guard, routing and clean-up logic are pinned by endpoint tests against the real server.

```yaml
- ac: AC1
  type: manual
  title: "The second-agent QA persona exists on TEST only and signs in to Partner Central"
  as: second-agent
  start: "partner-central: /"
  steps:
    - "With QA_SIGN_IN_SECRET set to the TEST QA sign-in secret, run python3 scripts/qa-sign-in.py second-agent <TEST server URL> <TEST Partner Central URL> <state file>."
    - "Open Partner Central on TEST using <state file> as the browser storage state."
    - "Send POST /v1/qa/sign-in with X-Tenant-ID 1, the X-QA-Secret header and body {\"persona\":\"second-agent\"}; decode the returned accessToken."
    - "Send GET /v1/users/<second-agent userId> with that token, and POST /v1/qa/sign-in with {\"persona\":\"someone-else\"}."
  expect:
    - "The sign-in command exits 0, prints no token or secret, and writes <state file> with the __npc_access_token cookie for the TEST Partner Central host."
    - "Partner Central opens signed in as Claire Partagée (fictif), a verified Agent of Ville Test Occupée, with no e-mail or code step."
    - "The token's application is partner-central, its tenant is 1, and it lasts 1 hour; its account has no admin role and no E-signature application."
    - "GET /v1/users/<userId> answers the address second-agent@<QA_EMAIL_DOMAIN>; an unknown persona is refused 400 HTTP_INVALID_PARAMETER."
  note: "The account is created by the TEST-only migration db/migration/test/V{next}_0__qa-second-agent.sql (V68_0 unless another migration landed first), never LOCAL or PROD; never write the secret, token or QA domain in a report."
- ac: AC2
  type: manual
  title: "The reserved-city guard admits the two QA Agents of Ville Test Occupée and new-agent alone in Ville Test Nouvelle"
  as: busy-agent
  start: "server: scripts/qa-setup.py 973 <TEST server URL> <TEST Partner Central URL>"
  steps:
    - "From the repository root, with QA_SIGN_IN_SECRET and QA_EMAIL_DOMAIN set, run python3 scripts/qa-setup.py 973 <TEST server URL> <TEST Partner Central URL>."
    - "Read the mandate, contract and label lines printed by the command."
    - "Sign in to Partner Central on TEST as busy-agent with scripts/qa-sign-in.py and open /mandates/<mandate id>."
    - "Run python3 scripts/qa-cleanup.py 973 <TEST server URL> <TEST Partner Central URL>."
  expect:
    - "The set-up exits 0 and prints mandate, contract and label Vérification QA #973 (fictif); no secret, token or e-mail address appears in its output."
    - "Partner Central shows the Mandate approved in Ville Test Occupée, held by busy-agent."
    - "The clean-up exits 0, ends that Mandate, and prints no secret, token or e-mail address."
  note: "Runs against TEST's real reserved-city data: a third verified Agent in either reserved city, or a missing busy-agent or second-agent, makes the set-up exit non-zero before creating anything, naming the city and Agent ids. The TEST server URL is given privately; never write QA_SIGN_IN_SECRET or QA_EMAIL_DOMAIN in a report."
- ac: AC3
  type: covered
  title: "The address guard checks the second-agent persona's address at the QA domain"
  note: "QaSetUpScriptEndpointTest aligns the reserved cities' party e-mails with another domain and runs the set-up with QA_EMAIL_DOMAIN autre.invalid: it exits non-zero naming the offending persona keys including second-agent (never the address) before creating any Mandate; the guard reads GET /v1/users/{id}, which the TEST deployment serves unchanged."
- ac: AC4
  type: covered
  title: "The intended QA Agent takes each Mandate, the other declining the first offer"
  note: "QaSetUpScriptEndpointTest makes busy-agent the most recently assigned Agent so Dispatch first offers the Mandate to second-agent; the set-up declines as second-agent (POST /v1/assignments/{id}/decline), waits for busy-agent's Assignment and accepts it, leaving the Mandate held by busy-agent with a DECLINED and an ACCEPTED row. The re-dispatch after the decline and the exclusion of the declining Agent are the server's real behaviour, the same on TEST."
- ac: AC5
  type: covered
  title: "The set-up ends earlier co-brokered Under-offer leftovers held by both QA Agents"
  note: "QaSetUpScriptEndpointTest runs the 936 set-up to create real Under-offer Deals, reassigns one search mandate and the other listing mandate to second-agent, then runs the set-up: each Offer falls through as its Buyer's Agent, each Mandate is cancelled by its own Agent and printed, non-QA data stays. No TEST story state creates a co-brokered leftover yet (#941 and #959 add theirs); the endpoints are the same as TEST's."
- ac: AC6
  type: covered
  title: "The clean-up ends the story's labelled Mandates held by either QA Agent"
  note: "QaSetUpScriptEndpointTest seeds an approved Mandate and a pending Assignment held by second-agent plus a non-labelled one; the clean-up accepts as second-agent, cancels each labelled Mandate with its own Agent, leaves the non-labelled one and a second run prints nothing to end; the endpoints are unchanged from TEST's."
- ac: AC7
  type: covered
  title: "The profile and the server README document the second-agent persona, the widened guard and the two-Agent clean-up"
  note: "QaTestEnvironmentConfigTest reads .agents/project-profile.yaml (the second-agent command sign-in, the descriptions) and QaTestDataInstructionsTest reads modules/ndopify-server/README.md (the persona, the seed, the guard, the assignment handling and the two-Agent clean-up); .github/scripts/check-agent-docs.sh enforces the AGENTS.md budget in CI; no runtime behaviour is deployed."
```
