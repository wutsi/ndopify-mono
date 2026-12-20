# A KYC case whose verifications pass resolves VERIFIED — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** #824 · **Epic:** none · **Blocked by:** none
**Base:** ec6c5c375ad7fd44942a8edafcaf7e9c631f97e7
**Builds on:** none

**Goal:** Restore the pre-#356 KYC case outcome: a submitted KYC case whose Identification and Selfie verifications
are VERIFIED resolves VERIFIED — case and party `kycStatus` VERIFIED, empty `errorCode`, the verified KYC e-mail sent,
the agent's `joinedAt` set — while a failing Identification or Selfie verification resolves REJECTED with
`IDENTIFICATION_REJECTED` / `SELFIE_REJECTED`; every other #356 hardening stays.

**Architecture:** `KycService.updateCaseStatus` derives the case status from the verification verdicts again
(VERIFIED when the Identification verification is VERIFIED and the Selfie verification is VERIFIED or absent, REJECTED
otherwise), keeping the score and error-code rules unchanged. `KycService.resolve`, `KycCaseCompletedEvent`,
`KycEventListener`, `KycMailet` and `AgentKycEventListener` already work for either final status, so only the KDocs
that claim a rejection-only posture change. `VerifyKycCaseEndpointTest` is restored to expect VERIFIED for passing
cases and REJECTED for failing ones. No signature, DTO, schema, endpoint, UI or prototype changes.

**Tech Stack:** Kotlin, Spring Boot 4, JPA + MySQL, JUnit 5 + `kotlin.test`, mockito-kotlin, `TestRestTemplate` +
GreenMail endpoint tests, Maven.

**Spec:** [story #824](https://github.com/wutsi/ndopify-mono/issues/824) — its enriched body (AC1–AC4, the `## Failing
QA` entry, assumptions, out of scope) is the design artifact. `UI: no`: no prototype, no page, no endpoint, no DTO
change. Glossary terms used: **KYC**, **Identification**, **Selfie**, **Party**, **Agent**.

## File Structure

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/KycService.kt` — `updateCaseStatus`
  (lines 510–547: the status derivation and its KDoc; `resolve` KDoc at 486–489).
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/event/KycCaseCompletedEvent.kt` — KDoc only
  (lines 5–9: drops the "every resolved case is REJECTED" claim).
- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/event/AgentKycEventListener.kt` — KDoc only
  (lines 13–17: a `VERIFIED` event sets `joinedAt`; drops the "no VERIFIED case event" claim). The listener body
  already calls `service.onKycVerified` on `VERIFIED` and stays unchanged.
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/VerifyKycCaseEndpointTest.kt` —
  expectations and test names for AC1–AC4 (lines 174–178 helper, 193–537 tests).
- **Untouched:** `ndopify-dto` (`KycStatus`, `KycErrorCode`), `ndopify-partner-central`, `ndopify-web`,
  `ndopify-web-core`, `ndopify-esignature`, `ndopify-cli`, `ndopify-demo`; Flyway migrations; `KycMailet` and its
  templates; `KycEventListener`; `KycJobs.kt` (named in the report, but on `main` it has no "never VERIFIED" claim —
  the #356 wording fix replaced its `verified` counter with `processed`); `KycServiceRecoverInterruptedTest`;
  `SubmitKycCaseEndpointTest`; `KycCaseVerifierMoMoTest`; `KycInfoExtractorIdentificationTest` /
  `KycInfoExtractorSelfieTest`; `modules/ndopify-server/AGENTS.md` and `README.md`; `GLOSSARY.md`; `PRODUCT.md`.

## Global Constraints

- **Scope** (YAGNI-1, API-3, BIND-1): `ndopify-server` only, and no contract or schema change. `KycStatus` and
  `KycErrorCode` are untouched; no endpoint, route, error code, event payload field, log key, migration or UI change.
- **Outcome rule** (DRY-1, KISS-1): `updateCaseStatus` sets `KycStatus.VERIFIED` when
  `idVerification.status == KycStatus.VERIFIED && (selfieVerification == null || selfieVerification.status == KycStatus.VERIFIED)`,
  and `KycStatus.REJECTED` otherwise. Keep the score (mean of the two verification scores with a missing score counted
  as 0, or the Identification score alone when no Selfie verification exists) and the error-code rule
  (`IDENTIFICATION_REJECTED` when Identification is not `VERIFIED`, else `SELFIE_REJECTED` when a Selfie verification
  exists and is not `VERIFIED`, else null) exactly as they are. Per-verification rows keep their own verdict and score;
  the payment-method verdict never changes the case status or score.
- **One resolution, three effects** (SOC-1, DOC-3): every resolved case (VERIFIED or REJECTED) stays saved with its
  final status, moves the party's `kycStatus` to it and publishes `KycCaseCompletedEvent` with that status; the
  listeners send the matching e-mail and set `joinedAt` on `VERIFIED` only, inside the transaction.
- **#356 hardening stays** (YAGNI-1): selfie required at submit for every identification type (400
  `KYC_CASE_MISSING_IDENTIFICATION_IMAGE`); an exhausted or interrupted verification resolves REJECTED
  (`GATEWAY_ERROR` / `INTERRUPTED`) with the party REJECTED, the rejected e-mail and no `joinedAt`; a mobile-money
  number served by no gateway gets a REJECTED payment-method verification; the two KYC prompts keep their
  instructions in the system message and only images in the user message; nothing stores
  `REQUIRES_MANUAL_VERIFICATION`.
- **Docs and tests** (DOC-2, DOC-3, TDD-1, TDD-2, TDD-3, TDD-4, TDD-7, TDD-8): correct the four KDocs that state the
  rejection-only rule (`KycService.resolve`, `KycService.updateCaseStatus`, `KycCaseCompletedEvent`,
  `AgentKycEventListener`); no `AGENTS.md` feature prose; `kotlin.test`, mockito-kotlin and the existing fixtures;
  write the failing AC1 test first, then make it pass; every acceptance criterion's test is named after its `AC<n>`
  label through the endpoint (`POST /v1/kyc/cases/{id}/verify`).
- **Glossary** (DOC-4): use **KYC**, **Identification** (*Pièce d'identité*), **Selfie** (*Selfie*), **Party**
  (*Partie*), **Agent** (*Agent*); never "ID card" or "identity" for the document. `GLOSSARY.md` is not edited by
  the plan (the user adds the Selfie term).
- **Verification:** while editing
  `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VerifyKycCaseEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`;
  final `mvn -pl modules/ndopify-server -am verify` (ktlint + tests + coverage gate; endpoint tests need the local
  MySQL and SMTP described in `modules/ndopify-server/AGENTS.md`).

## Review Focus

1. **A passing case still resolves REJECTED, or the wrong verdict decides the status and error code.**
   `updateCaseStatus` returns VERIFIED only when Identification is VERIFIED and Selfie is VERIFIED or absent; a
   missing Selfie verification (the `no selfie verification` edge) follows the pre-#356 rule — VERIFIED, score from
   Identification, empty error code; Identification failing yields `IDENTIFICATION_REJECTED` before `SELFIE_REJECTED`;
   a failed Selfie alone yields `SELFIE_REJECTED`; the score is the mean with missing scores as 0 and stays the
   Identification score when no Selfie verification exists. Pinned by AC1–AC3 tests in `VerifyKycCaseEndpointTest`.
2. **The verified-case flow stops short or fires on a rejection.** A VERIFIED case saves the status, sets party
   `kycStatus` VERIFIED, publishes `KycCaseCompletedEvent(VERIFIED)`, sends the verified e-mail (subject
   `Ndopify: Votre vérification KYC a réussi`, body with `http://localhost:8081/partner-central`) and sets the agent's
   `joinedAt` once (an already-set value is kept; a non-agent party gets no agent). A rejected case sends only the
   rejected e-mail and never sets `joinedAt`. Pinned by the AC1 tests (`assertVerifiedEmail`, `joinedAt`,
   `agent already joined`, `party not an agent`, `email delivery failure`) and the AC2/AC3 tests.
3. **A failing verdict, the payment-method row or the retry paths change.** Identification or Selfie rejected still
   resolves REJECTED with its error code, party REJECTED and the rejected e-mail; verification rows keep the
   verifier's verdict and score; the payment-method verdict never affects case status or score (`AC4`,
   `AC1 - payment method rejected`, `AC2 - identification rejected - payment method still verified`); the gateway
   failure, last-retry and non-submitted-case tests keep their behaviour.
4. **The #356 hardening regresses.** Submit requires a selfie, recovered interrupted cases and exhausted retries end
   REJECTED with party status and e-mail, a no-gateway payment method is REJECTED, and the prompts stay in the system
   message; pinned by the existing `SubmitKycCaseEndpointTest`, `VerifyKycCaseEndpointTest` retry/failure tests,
   `KycServiceRecoverInterruptedTest`, `KycCaseVerifierMoMoTest`, `KycInfoExtractorIdentificationTest` and
   `KycInfoExtractorSelfieTest`.
5. **Stale KDocs survive or unrelated docs/behaviour change.** The rejection-only claims in `KycService.resolve`,
   `KycService.updateCaseStatus`'s comment and KDoc, `KycCaseCompletedEvent` and `AgentKycEventListener` are gone;
   `KycJobs.kt`, `AGENTS.md`, `README.md` and `GLOSSARY.md` stay untouched; no other status, error-code or log-key
   behaviour changes.

---

### Task 1: Restore the VERIFIED outcome, its endpoint tests and its KDocs (AC1–AC4)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/KycService.kt` (lines 486–489,
  510–547)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/event/KycCaseCompletedEvent.kt`
  (lines 5–9)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/event/AgentKycEventListener.kt`
  (lines 13–17)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/VerifyKycCaseEndpointTest.kt`
  (lines 174–178, 193–537)

**Interfaces:**
- Produces: `KycService.updateCaseStatus(case: KycCaseEntity, verifications: List<KycVerificationEntity>): KycCaseEntity`
  (private, unchanged signature) resolves `KycStatus.VERIFIED` when the Identification verification's status is
  `KycStatus.VERIFIED` and the Selfie verification is absent or `KycStatus.VERIFIED`, else `KycStatus.REJECTED`,
  through the existing private `resolve(case)`; `resolve` persists the case, updates the party's `kycStatus` to
  `case.status` and publishes `KycCaseCompletedEvent(caseId, tenantId, partyId, status = case.status)`.
- Consumes: existing `resolve`, `KycCaseCompletedEvent`, `partyService.updateKyStatus`, `eventPublisher`,
  `KycMailet` and `AgentKycEventListener` — no signature or event change. No new module or seam is introduced: the
  rule stays in the existing private `updateCaseStatus`, weighed against extracting a verdict-rule object (rejected:
  one call site and no second implementation, KISS-1, DEEP-1); the tests cross the endpoint seam in-process with the
  real server, MySQL and GreenMail (DEEP-5).
- No new public API, DTO field, endpoint, error code or migration; no ordered identifier is introduced.

- [ ] **Step 1: Rewrite `VerifyKycCaseEndpointTest` for AC1–AC4 and restore the verified-email helper**

In `VerifyKycCaseEndpointTest.kt`, add the `assertNotNull` import next to `assertNull`, add the helper below
`assertRejectedEmail`, and replace the assertions and names of the tests as listed.

```kotlin
private fun assertVerifiedEmail() = assertStatusEmail(
    "Ndopify: Votre vérification KYC a réussi",
    "http://localhost:8081/partner-central",
)
```

- **AC1** — `identification and selfie verified - case and party rejected, no joinedAt` (line 204) becomes:

```kotlin
@Test
fun `AC1 - identification and selfie verified - case and party verified with email and joinedAt`() {
    setUpVerifier(idVerifier, KycVerificationType.IDENTIFICATION, KycStatus.VERIFIED, 90)
    setUpVerifier(selfieVerifier, KycVerificationType.SELFIE, KycStatus.VERIFIED, 100)

    val start = System.currentTimeMillis()
    val response = verify()

    assertEquals(HttpStatus.OK, response.statusCode)
    assertCase(KycStatus.VERIFIED, 95)
    assertPartyKycStatus(KycStatus.VERIFIED)
    assertPaymentMethodStatus(PaymentMethodStatus.VERIFIED)
    assertVerifiedEmail()

    val joinedAt = joinedAt()
    assertNotNull(joinedAt)
    assertTrue(joinedAt.time >= start - 1000) // DATETIME drops the milliseconds

    val isSubmittedCase = { c: KycCaseEntity -> c.id == "kyc-case-submitted" }
    verify(idVerifier).verify(argThat(isSubmittedCase))
    verify(selfieVerifier).verify(argThat(isSubmittedCase))
    verify(paymentMethodVerifier).verify(argThat(isSubmittedCase))
}
```

- `no selfie verification - case rejected, score from identification only` (line 251) becomes
  `AC1 - no selfie verification - case status and score from identification only`, with
  `assertCase(KycStatus.VERIFIED, 90)` and `assertPartyKycStatus(KycStatus.VERIFIED)`.
- `missing scores - counted as zero in the case score` (line 263) becomes
  `AC1 - missing scores - counted as zero in the case score`, with `assertCase(KycStatus.VERIFIED, 40)`.
- `payment method rejected - payment method rejected, without affecting the case status nor score` (line 274) becomes
  `AC1 - payment method rejected - payment method rejected, without affecting the case status nor score`, with
  `assertCase(KycStatus.VERIFIED, 95)`, `assertPartyKycStatus(KycStatus.VERIFIED)` and
  `assertPaymentMethodStatus(PaymentMethodStatus.REJECTED)`.
- `payment verifier failure - ignore` (line 342) becomes `AC1 - payment verifier failure - ignore`, with
  `assertCase(KycStatus.VERIFIED, 100)` and `assertPartyKycStatus(KycStatus.VERIFIED)`.
- `retried case verified - previous error cleared, retries kept` (line 395) becomes
  `AC1 - retried case verified - previous error cleared, retries kept`, with
  `assertCase(KycStatus.VERIFIED, 95, "kyc-case-retried")`, `assertRetry(1, null, "kyc-case-retried")`,
  `assertPartyKycStatus(KycStatus.VERIFIED)` and `assertVerifiedEmail()`.
- `agent already joined - joinedAt kept` (line 409) becomes `AC1 - agent already joined - joinedAt kept`, with
  `assertCase(KycStatus.VERIFIED, 95, "kyc-case-already-joined")` and the existing `2024-06-11` date check.
- `party not an agent - case rejected, no agent created` (line 421) becomes
  `AC1 - party not an agent - case verified, no agent created`, with
  `assertCase(KycStatus.VERIFIED, 95, "kyc-case-not-an-agent")`,
  `assertPartyKycStatus(KycStatus.VERIFIED, 500L)` and the existing `assertNull` on the agent.
- `email delivery failure - case still rejected` (line 434) becomes `AC1 - email delivery failure - case still verified`,
  with `assertCase(KycStatus.VERIFIED, 95)` and `assertPartyKycStatus(KycStatus.VERIFIED)`.

- **AC2** — `identification rejected - case and party rejected` (line 224) becomes
  `AC2 - identification rejected - case and party rejected` (assertions unchanged: REJECTED 70, error code
  `IDENTIFICATION_REJECTED`, party REJECTED, rejected e-mail, `joinedAt` null).
  `identification rejected - payment method still verified on its own result` (line 288) becomes
  `AC2 - identification rejected - payment method still verified on its own result` (assertions unchanged).
- **AC3** — `selfie rejected - case and party rejected` (line 238) becomes
  `AC3 - selfie rejected - case and party rejected` (assertions unchanged: REJECTED 60, `SELFIE_REJECTED`, party
  REJECTED, rejected e-mail).
- **AC4** — `verifications saved with their final status` (line 494) becomes
  `AC4 - verifications saved with their final status` (assertions unchanged).

Leave every other test in the class untouched: `a non-admin is forbidden and nothing is verified`,
`payment method not pending verification - status unchanged`,
`payment method verification without payment method - no payment method updated`,
`ID verifier failure - case back to pending, retry counted`,
`no identification verification - case back to submitted, retry counted`,
`verifier failure on a retried case - retries incremented`,
`verifier failure on the last retry - case and party rejected, rejected email`, `case pending - bad request, not
submitted for review yet`, `case already verified - bad request`, `case not found`,
`case of another tenant - not found`, `verifier failure - no verification saved`.

- [ ] **Step 2: Run `VerifyKycCaseEndpointTest` to see the AC1 tests fail**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VerifyKycCaseEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: FAIL on the AC1 tests (the case, party and email are REJECTED / rejected); the renamed AC2, AC3 and AC4
tests pass because they carry today's failing-verdict expectations.

- [ ] **Step 3: Implement the restored status rule in `KycService.updateCaseStatus`**

In `KycService.kt`, replace the constant status and its comment:

```kotlin
        // The vision model is a pre-screen: no human or independent check exists yet, so a case it accepts resolves
        // REJECTED like one it rejects (#356). Never VERIFIED.
        val status = KycStatus.REJECTED
```

with:

```kotlin
        // The verifications decide: VERIFIED when the Identification passes and the Selfie passes or is absent, as
        // before #356; any failing verification rejects the case.
        val status = if (idVerification.status == KycStatus.VERIFIED &&
            (selfieVerification == null || selfieVerification.status == KycStatus.VERIFIED)
        ) {
            KycStatus.VERIFIED
        } else {
            KycStatus.REJECTED
        }
```

Keep the score block, the error-code block, the logger keys and `resolve(case.copy(status = status, score = score,
errorCode = errorCode, modifiedAt = Date(clock.millis())))` unchanged. Do not touch `retry`, `recoverInterrupted`,
`submit`, `ensureImages`, `requiredImages`, the verifiers or `KycMailet`.

- [ ] **Step 4: Correct the four KDocs that state the rejection-only rule**

In `KycService.kt`:

```kotlin
    /**
     * Resolves a case that reached its final status — VERIFIED or REJECTED: persists it, moves its party's KYC status
     * to the case's and publishes [KycCaseCompletedEvent] — `KycEventListener` mails the status after commit,
     * `AgentKycEventListener` acts inside this transaction.
     */
    private fun resolve(case: KycCaseEntity): KycCaseEntity
```

```kotlin
    /**
     * Resolves the case from the verification verdicts: VERIFIED when the Identification verification is VERIFIED
     * and the Selfie verification is VERIFIED or absent, REJECTED otherwise. The score is the mean of the two
     * verification scores (a missing score counts as 0), or the Identification score alone when there is no Selfie
     * verification; the error code names the first failing verification (`IDENTIFICATION_REJECTED`, else
     * `SELFIE_REJECTED`, else empty).
     */
    private fun updateCaseStatus(case: KycCaseEntity, verifications: List<KycVerificationEntity>): KycCaseEntity
```

In `KycCaseCompletedEvent.kt`:

```kotlin
/**
 * Published by `KycService.resolve` when a case is resolved — VERIFIED or REJECTED — inside the transaction that
 * completes it. Carries ids rather than the entity; [tenantId] is the case's tenant, since the asynchronous
 * listeners run on a thread that has none. [partyId] and [status] let other domains (ex: agent) react without
 * reloading the case.
 */
```

In `AgentKycEventListener.kt`:

```kotlin
    /**
     * Synchronous, inside the KYC transaction: a VERIFIED event sets `joinedAt`, committing (or rolling back) with it.
     * Lets the party domain stay unaware of agents.
     */
    @EventListener
    fun onKycCaseCompleted(event: KycCaseCompletedEvent)
```

Then confirm the stale claims are gone and `KycJobs.kt` needed no edit:

Run: `grep -rn "never VERIFIED\|Only a REJECTED\|no VERIFIED\|#356" modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent`
Expected: only the surviving #356 hardening sentences (`recoverInterrupted`, `retry`, `KycCaseVerifierMoMo`,
`KycInfoExtractorIdentification`/`Selfie`); no rejection-only status claim, and no hit in `KycJobs.kt`.

- [ ] **Step 5: Run the endpoint tests and the server gate**

Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='VerifyKycCaseEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false`
Expected: PASS — every AC1–AC4 test green.

Then run the module gate: `mvn -pl modules/ndopify-server -am verify`
Expected: BUILD SUCCESS — ktlint clean, every test green (MySQL and SMTP needed per
`modules/ndopify-server/AGENTS.md`), JaCoCo coverage gate met.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/KycService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/event/KycCaseCompletedEvent.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/agent/server/event/AgentKycEventListener.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/VerifyKycCaseEndpointTest.kt
git commit -m "fix(server): verify a KYC case whose verifications pass" -m "Refs #824"
```

---

## Acceptance Criteria → Tests

| AC | Pinned by |
|---|---|
| AC1 | `VerifyKycCaseEndpointTest`: `AC1 - identification and selfie verified - case and party verified with email and joinedAt`, `AC1 - no selfie verification - case status and score from identification only`, `AC1 - missing scores - counted as zero in the case score`, `AC1 - payment method rejected - payment method rejected, without affecting the case status nor score`, `AC1 - payment verifier failure - ignore`, `AC1 - retried case verified - previous error cleared, retries kept`, `AC1 - agent already joined - joinedAt kept`, `AC1 - party not an agent - case verified, no agent created`, `AC1 - email delivery failure - case still verified` |
| AC2 | `VerifyKycCaseEndpointTest`: `AC2 - identification rejected - case and party rejected`, `AC2 - identification rejected - payment method still verified on its own result` |
| AC3 | `VerifyKycCaseEndpointTest`: `AC3 - selfie rejected - case and party rejected` |
| AC4 | `VerifyKycCaseEndpointTest`: `AC4 - verifications saved with their final status`; payment-method independence also pinned by `AC1 - payment method rejected...` and `AC2 - identification rejected - payment method still verified...` |

## QA

```yaml
- ac: AC1
  type: manual
  title: A KYC case whose Identification and Selfie verifications are VERIFIED resolves VERIFIED
  as: an Admin of the TEST tenant, with the admin-console token that may call the ops verify endpoint
  start: "api: POST /v1/kyc/cases/<id>/verify on a SUBMITTED case whose Identification and Selfie verifications are VERIFIED, then GET /v1/kyc/cases/<id>"
  steps:
    - With an Admin token, find or submit a SUBMITTED KYC case whose Identification and Selfie verifications are both VERIFIED.
    - Call POST /v1/kyc/cases/<id>/verify for that case (or let the tenant's KycJobs verify it).
    - Read the case with GET /v1/kyc/cases/<id>.
    - Read the party's kycStatus, the agent's joinedAt and the party's mailbox.
    - On a SUBMITTED case whose Identification verification fails, call POST /v1/kyc/cases/<id>/verify.
    - Read that case's status, errorCode, party kycStatus, mailbox and the agent's joinedAt.
    - On a SUBMITTED case whose Identification passes and Selfie fails, call POST /v1/kyc/cases/<id>/verify.
    - Read that case's status, errorCode, party kycStatus, mailbox and the agent's joinedAt.
  expect:
    - On the passing case, case status is VERIFIED.
    - On the passing case, score is the mean of the two verification scores.
    - On the passing case, errorCode is empty.
    - On the passing case, party kycStatus is VERIFIED.
    - On the passing case, the party received the verified KYC e-mail.
    - On the passing case, the agent's joinedAt is set.
    - When Identification fails, case status is REJECTED.
    - When Identification fails, errorCode is IDENTIFICATION_REJECTED.
    - When Identification fails, party kycStatus is REJECTED.
    - When Identification fails, the party received the rejected KYC e-mail.
    - When Identification fails, the agent's joinedAt is not set.
    - When only Selfie fails, case status is REJECTED.
    - When only Selfie fails, errorCode is SELFIE_REJECTED.
    - When only Selfie fails, party kycStatus is REJECTED.
    - When only Selfie fails, the party received the rejected KYC e-mail.
    - When only Selfie fails, the agent's joinedAt is not set.
  note: was #356 AC1
- ac: AC2
  type: covered
  title: An Identification verification that is not VERIFIED rejects the case
  note: "The verdict-to-status rule is decided inside ndopify-server and the AC2 endpoint tests pin REJECTED, IDENTIFICATION_REJECTED, the party status and the rejected e-mail; the AC1 manual script also runs a failing Identification case on TEST."
- ac: AC3
  type: covered
  title: A Selfie verification that is not VERIFIED rejects the case
  note: "The verdict-to-status rule is decided inside ndopify-server and the AC3 endpoint test pins REJECTED, SELFIE_REJECTED and the party status; the AC1 manual script also runs a failing Selfie case on TEST."
- ac: AC4
  type: covered
  title: Per-verification rows and the payment-method verdict keep their own outcomes
  note: "Verification rows and the payment-method outcome are stored and read by one module; the AC4 endpoint test and the payment-method tests pin the saved verdicts and scores, so a check on TEST adds nothing."
```
