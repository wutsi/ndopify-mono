# The AI pre-screen never verifies a KYC case — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An AI-passing KYC case ends REJECTED like a failing one (never VERIFIED), the two remaining producers of
`REQUIRES_MANUAL_VERIFICATION` produce REJECTED instead, an exhausted or interrupted verification resolves as a normal
rejection, the selfie is required at submit for every identification type, and the two KYC prompts send their
instructions in a system message.

**Architecture:** `KycService.updateCaseStatus` stops deriving VERIFIED: it always resolves the case REJECTED, keeping
the score and the error code it computes from the verifications, through a new private `resolve(case)` that persists
the case, moves the party's `kycStatus` and publishes `KycCaseCompletedEvent` (so the rejected e-mail is sent by
`KycEventListener` after commit). `retry` sends a case REJECTED once `MAX_RETRIES` is spent and resolves it the same
way. `requiredImages` adds SELFIE for every type, and `KycCaseVerifierMoMo.match` answers REJECTED when no gateway
serves the number. The two `KycInfoExtractor…` classes put their prompt in `.system(…)` and keep only the images in
the user message. `KycStatus` is untouched: the value stays for the rows written before this story.

**Tech Stack:** Kotlin, Spring Boot 4, Spring AI 2.1 (`ChatClient`, `Prompt.getSystemMessage()`), JPA + MySQL,
JUnit 5 / `kotlin.test`, mockito-kotlin, `TestRestTemplate` + GreenMail endpoint tests, Maven.

**Spec:** GitHub issue #356 — https://github.com/wutsi/ndopify-mono/issues/356 — enriched body (*Context*,
*Decisions*, *Acceptance criteria*, *Risks*, *Assumptions*, *Out of scope*).

## Global Constraints

- `UI: no`, `Shared code: none`: **`ndopify-dto` is not modified and nothing is released** — `KycStatus` keeps
  `REQUIRES_MANUAL_VERIFICATION` (and its KDoc), Partner Central and the e-signature/web apps are not touched, no
  prototype, no Flyway migration.
- The case outcome of every completed verification is `REJECTED`; **no code path may store a case as `VERIFIED` nor
  as `REQUIRES_MANUAL_VERIFICATION`**. The per-verification rows (`KycVerificationEntity.status`) keep the AI's own
  verdict, and the payment-method verdict keeps not affecting the case.
- A resolved case always does three things together: the case is saved with its final status, the party's `kycStatus`
  is set to that status, and `KycCaseCompletedEvent` is published. Nothing resolves a case silently.
- `MAX_RETRIES = 3` is unchanged. A retry below the limit still goes back to `SUBMITTED`.
- The selfie is required for **every** `IdentificationType` (passport included), refused with the existing
  `KYC_CASE_MISSING_IDENTIFICATION_IMAGE` code; the error order of `submit` is unchanged (404, 403, 400
  `KYC_CASE_NOT_PENDING`, then the missing images).
- The KYC prompts: placeholders (`{{ID_TYPES}}`, `{{TODAY}}`) replaced before the call, instructions in
  `.system(instructions)`, `.user { … }` carrying the images and no instruction text. The other extractors (listing,
  mandate documents) are not touched.
- Test conventions: `kotlin.test` assertions (`assertEquals`, `assertNull`, `assertTrue`), mockito-kotlin,
  endpoint tests against MySQL with their SQL fixture under `src/test/resources/db/test/party/`. `mvn verify` green in
  `ndopify-server` (needs a local MySQL; Flyway-migrated).
- Every commit ends with `Refs #356`.
- Documentation that restates the behaviour (`modules/ndopify-server/CLAUDE.md`, the KDocs of the methods changed)
  ships in the same task as the change; Task 6 owns the module page.

## Review Focus

1. **A case the AI passes ends REJECTED** — case, party `kycStatus` and the *rejected* e-mail — and no path stores a
   case VERIFIED any more: a stray VERIFIED write would silently restore auto-approval.
2. **An exhausted or interrupted verification resolves completely**: REJECTED with its error code and retries kept,
   the party REJECTED, one rejected e-mail, and no case left `SUBMITTED` / `UNDER_VERIFICATION`.
3. **A submit without a selfie is refused for every type**, a passport included, with nothing written and the case
   still `PENDING_VERIFICATION`.
4. **A mobile-money number no gateway serves is REJECTED** (no score, no error code), and
   `REQUIRES_MANUAL_VERIFICATION` is written nowhere — the enum value only reads back on older rows.
5. **The instructions travel only in the system message and the images only in the user message**, for both
   extractors; the identification extractor, also used by the mandate document reading, still returns the same
   `KycInfo`.

---

### Task 1: A passing verification never verifies the case

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/KycService.kt:468-521`
  (`updateCaseStatus`; add `resolve` next to it)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/VerifyKycCaseEndpointTest.kt:210-455`

**Interfaces:**
- Produces: `private fun resolve(case: KycCaseEntity): KycCaseEntity` — `KycService` saves the case it is given (it
  already carries its final `status`, `score` and `errorCode`), calls
  `partyService.updateKyStatus(case.party, case.status)` and publishes
  `KycCaseCompletedEvent(caseId = case.id, tenantId = case.tenantId!!, partyId = case.party.id!!, status = case.status)`;
  returns the saved case. Only a REJECTED case reaches it.
- Consumes: the existing `dao.save`, `partyService.updateKyStatus`, `eventPublisher.publishEvent`.

- [ ] **Step 1: Rewrite the tests that expect VERIFIED** (`VerifyKycCaseEndpointTest`), keeping each test's verifier
  stubs:

  - `identification and selfie verified - case and party rejected, no joinedAt`:
    `assertCase(KycStatus.REJECTED, 95)`, `assertPartyKycStatus(KycStatus.REJECTED)`,
    `assertPaymentMethodStatus(PaymentMethodStatus.VERIFIED)`, `assertRejectedEmail()`, `assertNull(joinedAt())`,
    then the three `verify(…).verify(argThat(isSubmittedCase))` calls unchanged. Drop the `start` timestamp, the
    `assertNotNull(joinedAt)` and the now unused `assertNotNull` import.
  - `no selfie verification - case rejected, score from identification only`: `assertCase(KycStatus.REJECTED, 90)`,
    `assertPartyKycStatus(KycStatus.REJECTED)`.
  - `missing scores - counted as zero in the case score`: `assertCase(KycStatus.REJECTED, 40)`.
  - `payment method rejected - payment method rejected, without affecting the case status nor score`:
    `assertCase(KycStatus.REJECTED, 95)`, `assertPartyKycStatus(KycStatus.REJECTED)`,
    `assertPaymentMethodStatus(PaymentMethodStatus.REJECTED)`.
  - `payment verifier failure - ignore`: `assertCase(KycStatus.REJECTED, 100)`,
    `assertPartyKycStatus(KycStatus.REJECTED)`.
  - `retried case - previous error cleared, retries kept`: `assertCase(KycStatus.REJECTED, 95, "kyc-case-retried")`,
    `assertRetry(1, null, "kyc-case-retried")`, `assertPartyKycStatus(KycStatus.REJECTED)`, `assertRejectedEmail()`.
  - `agent already joined - joinedAt kept`: `assertCase(KycStatus.REJECTED, 95, "kyc-case-already-joined")` and the
    existing `2024-06-11` assertion on `joinedAt(400L)!!`.
  - `party not an agent - case rejected, no agent created`: `assertCase(KycStatus.REJECTED, 95,
    "kyc-case-not-an-agent")`, `assertPartyKycStatus(KycStatus.REJECTED, 500L)`, and the existing `assertNull` on the
    agent.
  - `email delivery failure - case still rejected`: `assertCase(KycStatus.REJECTED, 95)`,
    `assertPartyKycStatus(KycStatus.REJECTED)`.

  Leave `identification rejected…`, `selfie rejected…`, `case already verified - bad request` and the retry/failure
  tests alone.

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=VerifyKycCaseEndpointTest`
Expected: FAIL on the rewritten tests (the case is VERIFIED, the party VERIFIED, the verified e-mail is sent).

- [ ] **Step 3: Implement it in `KycService`**

  In `updateCaseStatus`, replace the derived status with the constant, with a KDoc line saying why:

  ```kotlin
  // The vision model is a pre-screen: no human or independent check exists yet, so a case it accepts resolves
  // REJECTED like one it rejects (#356). Never VERIFIED.
  val status = KycStatus.REJECTED
  ```

  Keep the score, `errorCode`, logger keys and the `dao.save(case.copy(...))` arguments as they are; move the tail
  (`dao.save`, the party update, the `LOGGER.info` and the `publishEvent`) into:

  ```kotlin
  /**
   * Resolves a case that reached its final status: persists it, moves its party's KYC status to the case's and
   * publishes [KycCaseCompletedEvent] — [KycEventListener] mails the status after commit, `AgentKycEventListener`
   * acts inside this transaction. Only a REJECTED case reaches it (#356).
   */
  private fun resolve(case: KycCaseEntity): KycCaseEntity
  ```

  and end `updateCaseStatus` with
  `return resolve(case.copy(status = status, score = score, errorCode = errorCode, modifiedAt = Date(clock.millis())))`.
  Update `updateCaseStatus`'s KDoc: the case is REJECTED whatever the verifications say.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=VerifyKycCaseEndpointTest`
Expected: PASS (no VERIFIED case, party REJECTED, rejected e-mail, joinedAt null).

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/KycService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/VerifyKycCaseEndpointTest.kt
git commit -m "feat(server): never verify a KYC case on the AI verdict alone" -m "Refs #356"
```

---

### Task 2: Exhausted retries and interrupted verifications resolve as a rejection

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/KycService.kt:391-396`
  (`recoverInterrupted` KDoc), `:455-466` (`retry`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/VerifyKycCaseEndpointTest.kt:392-402`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/service/KycServiceRecoverInterruptedTest.kt`

**Interfaces:**
- Consumes: `KycService.resolve(case)` from Task 1.
- Produces: `retry`'s contract — below `MAX_RETRIES` the case is `SUBMITTED` (saved only); at the limit it is
  `REJECTED`, saved, its party's `kycStatus` REJECTED and `KycCaseCompletedEvent` published.

- [ ] **Step 1: Rewrite the two tests**

  `VerifyKycCaseEndpointTest` — replace `verifier failure on the last retry - case requires manual review` with
  `verifier failure on the last retry - case and party rejected, rejected email`:
  `assertCase(KycStatus.REJECTED, null, "kyc-case-last-retry", KycErrorCode.GATEWAY_ERROR)`,
  `assertRetry(3, "java.lang.RuntimeException: Gateway down", "kyc-case-last-retry")`,
  `assertPartyKycStatus(KycStatus.REJECTED)`, `assertRejectedEmail()`.

  `KycServiceRecoverInterruptedTest` — autowire `PartyRepository` (`partyDao`) and replace
  `interrupted case on its last retry - requires manual review` with `interrupted case on its last retry - rejected`:
  `assertEquals(KycStatus.REJECTED, case.status)`, `assertEquals(3, case.retries)`,
  `assertEquals(KycErrorCode.INTERRUPTED, case.errorCode)`,
  `assertEquals(KycStatus.REJECTED, partyDao.findById(100L).orElseThrow().kycStatus)`, and
  `assertTrue(smtp.waitForIncomingEmail(5000, 1))` with
  `assertEquals("Ndopify: Mise à jour concernant votre vérification KYC", smtp.receivedMessages[0].subject)`.

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=VerifyKycCaseEndpointTest#verifier*failure*last*retry+KycServiceRecoverInterruptedTest`
Expected: FAIL (`REQUIRES_MANUAL_VERIFICATION` still stored, no e-mail, party untouched).

- [ ] **Step 3: Implement it**

  ```kotlin
  private fun retry(case: KycCaseEntity, errorCode: String, errorMessage: String?): KycCaseEntity {
      val retries = (case.retries ?: 0) + 1
      val failed = case.copy(
          status = if (retries < MAX_RETRIES) KycStatus.SUBMITTED else KycStatus.REJECTED,
          retries = retries,
          errorCode = errorCode,
          errorMessage = errorMessage,
          modifiedAt = Date(clock.millis()),
      )
      return if (failed.status == KycStatus.SUBMITTED) dao.save(failed) else resolve(failed)
  }
  ```

  A verifier failure and an interrupted verification never produce VERIFIED nor `REQUIRES_MANUAL_VERIFICATION`; they
  end REJECTED and are resolved like any rejection. Update `recoverInterrupted`'s KDoc: "… ends up REJECTED, resolved
  like any rejection (party status and e-mail included)."

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=VerifyKycCaseEndpointTest+KycServiceRecoverInterruptedTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/KycService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/VerifyKycCaseEndpointTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/service/KycServiceRecoverInterruptedTest.kt
git commit -m "feat(server): resolve an exhausted KYC verification as a rejection" -m "Refs #356"
```

---

### Task 3: The selfie is required at submit

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/KycService.kt:320-345`
  (`submit` KDoc), `:610-622` (`ensureIdentificationImages` → `ensureImages`), `:624-632` (`requiredImages`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/SubmitKycCaseEndpointTest.kt:67-139`
- Test fixture: `modules/ndopify-server/src/test/resources/db/test/party/SubmitKycCaseEndpoint.sql`

**Interfaces:**
- Produces: `private fun requiredImages(type: IdentificationType): List<KycImageType>` — `[FRONT, SELFIE]` for a
  one-sided type, `[FRONT, BACK, SELFIE]` for `NATIONAL_ID`, `DRIVER_LICENSE`, `RESIDENT_CARD`. `submit` refuses a
  missing one with 400 `KYC_CASE_MISSING_IDENTIFICATION_IMAGE`.

- [ ] **Step 1: Add or change the fixture rows** in `SubmitKycCaseEndpoint.sql`

  - A `passport-selfie` row in `T_KYC_IMAGE` for `kyc-case-passport` (`PASSPORT`, `SELFIE`, `LOCAL`, a
    `kyc/kyc-case-passport/images/passport-selfie.jpg` path, `image/jpeg`).
  - A party `(700, 1, 'passport.no.selfie@gmail.com', 'PassportNoSelfie', 'Party', 'PENDING_VERIFICATION', …)`, a case
    `('kyc-case-passport-no-selfie', 1, 700, 'PASSPORT', NULL, 'PENDING_VERIFICATION', NULL, …)` and its one
    `passport-no-selfie-front` (`PASSPORT`, `FRONT`, `LOCAL`, a `kyc/kyc-case-passport-no-selfie/images/…jpg` path,
    `image/jpeg`) image row.

- [ ] **Step 2: Write the failing tests**

  - `case without selfie - bad request`: `submitWithError("kyc-case-no-selfie")` → `HttpStatus.BAD_REQUEST`,
    `ErrorCode.KYC_CASE_MISSING_IDENTIFICATION_IMAGE`, then `assertStatus(KycStatus.PENDING_VERIFICATION,
    "kyc-case-no-selfie")`.
  - `passport with front and selfie - submitted, a passport has no back` (rename of `passport with front only …`):
    `submit("kyc-case-passport")` → 200, `assertStatus(KycStatus.SUBMITTED, "kyc-case-passport")`.
  - `passport without selfie - bad request`: `submitWithError("kyc-case-passport-no-selfie")` → 400
    `KYC_CASE_MISSING_IDENTIFICATION_IMAGE`, case still `PENDING_VERIFICATION`.

- [ ] **Step 3: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=SubmitKycCaseEndpointTest`
Expected: FAIL — a case without a selfie is submitted, and a passport with its front only is submitted too.

- [ ] **Step 4: Implement it**

  Rename `ensureIdentificationImages` to `ensureImages` and give it the KDoc: "The document's front, its back for
  two-sided documents and the selfie must be uploaded before submitting; a missing one is 400
  `KYC_CASE_MISSING_IDENTIFICATION_IMAGE`." `requiredImages`:

  ```kotlin
  /** Front, back for a two-sided document, and the selfie — required for every type. */
  private fun requiredImages(type: IdentificationType): List<KycImageType> = when (type) {
      IdentificationType.NATIONAL_ID,
      IdentificationType.DRIVER_LICENSE,
      IdentificationType.RESIDENT_CARD,
          -> listOf(KycImageType.FRONT, KycImageType.BACK, KycImageType.SELFIE)

      else -> listOf(KycImageType.FRONT, KycImageType.SELFIE)
  }
  ```

  `submit`'s KDoc: "Requires the document's front, its back for two-sided documents and the selfie (every type); the
  images are frozen from then on."

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=SubmitKycCaseEndpointTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/KycService.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/SubmitKycCaseEndpointTest.kt \
  modules/ndopify-server/src/test/resources/db/test/party/SubmitKycCaseEndpoint.sql
git commit -m "feat(server): require a selfie to submit a KYC case" -m "Refs #356"
```

---

### Task 4: A mobile-money number without a gateway is rejected

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycCaseVerifierMoMo.kt:77-84`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycCaseVerifierMoMoTest.kt:163-175`

**Interfaces:**
- Consumes: nothing new. The verification keeps `score = null`, `errorCode = null` and now `status = REJECTED`.

- [ ] **Step 1: Rewrite the failing test**

  `no gateway for the number - rejected`: `assertEquals(KycStatus.REJECTED, result.status)`, `assertNull(result.score)`,
  `assertNull(result.errorCode)`, and the existing `verify(gateway, never()).kycMatch(any())`.

- [ ] **Step 2: Run it to see it fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=KycCaseVerifierMoMoTest#no*gateway*`
Expected: FAIL (`REQUIRES_MANUAL_VERIFICATION` returned).

- [ ] **Step 3: Implement it**

  `status = KycStatus.REJECTED` in the `gateway == null` branch; a KDoc line on `match`: a number no gateway serves is
  REJECTED (no score, no error code), never left awaiting a manual review (#356).

- [ ] **Step 4: Run the test class to verify it passes**

Run: `cd modules/ndopify-server && mvn test -Dtest=KycCaseVerifierMoMoTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycCaseVerifierMoMo.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycCaseVerifierMoMoTest.kt
git commit -m "feat(server): reject a mobile-money verification without a gateway" -m "Refs #356"
```

---

### Task 5: The KYC prompts send their instructions in a system message

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycInfoExtractorIdentification.kt:77-91`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycInfoExtractorSelfie.kt:41-55`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycInfoExtractorSelfieTest.kt:89-104`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycInfoExtractorIdentificationTest.kt`

**Interfaces:**
- Produces: the model call is `client.prompt().system(instructions).user { media… }.call().entity(KycInfo::class.java)`
  in both classes; `instructions` is the prompt after placeholder replacement; the user message has no text.

- [ ] **Step 1: Rewrite the selfie prompt test and add the identification one**

  `KycInfoExtractorSelfieTest#prompt contains instructions in the system message and every image`:

  ```kotlin
  val prompt = captor.firstValue
  val system = prompt.systemMessage.text
  assertTrue(system.contains("selfie verification"))
  assertFalse(system.contains("{{ID_TYPES}}"))
  IdentificationType.entries.forEach { type -> assertTrue(system.contains(type.name)) }

  val message = prompt.userMessage
  assertTrue(message.text.isNullOrBlank())
  assertEquals(2, message.media.size)
  assertEquals(MimeTypeUtils.IMAGE_PNG, message.media[0].mimeType)
  assertEquals(MimeTypeUtils.IMAGE_JPEG, message.media[1].mimeType)
  ```

  In `KycInfoExtractorIdentificationTest`, add
  `prompt puts the instructions in the system message and the images in the user message`: mock a
  `{"type":"NATIONAL_ID","valid":true}` answer, extract the two CM images, capture the `Prompt` with
  `argumentCaptor<Prompt>()` (add the `argumentCaptor`/`verify` imports), then assert the system message contains
  `identity verification`, contains every `IdentificationType.name` and no `{{ID_TYPES}}` nor `{{TODAY}}`, and that
  `prompt.userMessage.text.isNullOrBlank()` with 2 media entries.

- [ ] **Step 2: Run them to see them fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=KycInfoExtractorSelfieTest+KycInfoExtractorIdentificationTest`
Expected: FAIL — `prompt.systemMessage` is empty and the user message carries the instructions.

- [ ] **Step 3: Implement it in both extractors**

  ```kotlin
  return client.prompt()
      .system(instructions)
      .user { user ->
          images.forEach { file ->
              val mediaType = MediaType.parseMediaType(MimeUtils.getMimeTypeFromExtension(file.extension))
              user.media(mediaType, FileSystemResource(file))
          }
          user
      }
      .call()
      .entity(KycInfo::class.java)
      ?: KycInfo()
  ```

  Add a KDoc line on both `extract` overrides: the instructions go in the system message and the user message carries
  the images only (#356); the identification one also states that the mandate document reading shares this call.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=KycInfoExtractorSelfieTest+KycInfoExtractorIdentificationTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycInfoExtractorIdentification.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycInfoExtractorSelfie.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycInfoExtractorSelfieTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycInfoExtractorIdentificationTest.kt
git commit -m "feat(server): send the KYC prompts as system messages" -m "Refs #356"
```

---

### Task 6: Document the new KYC posture

**Files:**
- Modify: `modules/ndopify-server/CLAUDE.md:127-131` (the KYC case lifecycle paragraph of the **party** domain)

**Interfaces:**
- Consumes: the behaviour of Tasks 1–5; this task changes documentation only.

- [ ] **Step 1: Edit the lifecycle paragraph**

  Replace "`SUBMITTED` (requires FRONT, plus BACK for two-sided documents: `NATIONAL_ID`, `DRIVER_LICENSE`,
  `RESIDENT_CARD`; SELFIE optional server-side, Partner Central requires it; images frozen) → `POST .../verify` →
  `UNDER_VERIFICATION` → `VERIFIED` / `REJECTED`" with the required selfie and the pre-screen-only outcome, for
  example: "`SUBMITTED` (requires FRONT, BACK for two-sided documents: `NATIONAL_ID`, `DRIVER_LICENSE`,
  `RESIDENT_CARD`, and SELFIE for every type; images frozen) → `POST .../verify` → `UNDER_VERIFICATION` →
  `REJECTED` (#356: the vision model is a pre-screen only — no human or independent check exists yet, so a case it
  passes is rejected like a failing one, with its score and no error code; no case is ever `VERIFIED`, and
  `REQUIRES_MANUAL_VERIFICATION` stays in the enum for older rows but is produced by nothing, a retry limit or an
  interrupted verification included)". Keep the rest of the sentence (the `KycCaseCompletedEvent` and `KycMailet`
  clause) and add that an exhausted retry / interrupted verification ends `REJECTED`, resolved like any rejection
  (party status and e-mail).

- [ ] **Step 2: Check no other server doc still states the old outcome**

Run: `grep -rn "SELFIE optional\|requires manual\|REQUIRES_MANUAL" modules/ndopify-server/CLAUDE.md modules/ndopify-server/src/main`
Expected: no hit outside `KycStatus`'s own KDoc in `ndopify-dto` (untouched) and the historical code review.

- [ ] **Step 3: Commit**

```bash
git add modules/ndopify-server/CLAUDE.md
git commit -m "docs(server): document the pre-screen-only KYC posture" -m "Refs #356"
```

---

### Task 7: Verify the module

- [ ] **Step 1: Run the module's gate**

Run: `cd modules/ndopify-server && mvn verify`
Expected: BUILD SUCCESS — ktlint clean, every test green (endpoint tests need the local MySQL), JaCoCo threshold met.

- [ ] **Step 2: Confirm no `REQUIRES_MANUAL_VERIFICATION` is produced any more**

Run: `grep -rn "REQUIRES_MANUAL_VERIFICATION" modules/ndopify-server/src/main modules/ndopify-partner-central/src/main`
Expected: no hit in `ndopify-server/src/main`; Partner Central keeps reading the value (`KycRules.status`,
`HomeControllerTest`) for older rows, which is expected.

- [ ] **Step 3: Confirm Partner Central still words the legacy status (nothing to change there)**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=KycRulesTest`
Expected: PASS — `KycRules.status(KycCase(status = REQUIRES_MANUAL_VERIFICATION))` is still `"pending"`.
