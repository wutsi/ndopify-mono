# Stop the mandate's Amazon SES e-mail verification — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#717](https://github.com/wutsi/ndopify-mono/issues/717) — `UI: no`. Follow-up (blocked by this one):
[#718](https://github.com/wutsi/ndopify-mono/issues/718) drops `T_EMAIL_ADDRESS`.

**Goal:** Creating a mandate no longer calls Amazon SES. Every profile runs `ndopify.mail.verification.provider: none`.
The code that served only the mandate's verification goes, and so does the three forms' `EMAIL_ADDRESS_INVALID` case.

**Architecture:** The platform port `platform/mail/verification/` stays as it is, kept for a future use, with no
caller. The mandate-only policy `email/server/` is deleted, along with the `clientIp` plumbing that fed its throttle.
The web apps fall back to their existing generic 400 handling.

**Tech Stack:** Kotlin, Spring Boot, Thymeleaf, JUnit + `kotlin.test`, mockito-kotlin, `TestRestTemplate` against
MySQL (server).

**Spec:** the story body of #717 (scope, acceptance criteria 1–6, assumptions).

## Acceptance coverage

| AC | Test / proof |
| --- | --- |
| AC1 | `MailVerificationConfigurationTest` — `AC1 - the default boot creates no SES client, verifier or health bean` (context test) and `AC1 - the shipped TEST and PROD profiles override no SES provider` (YAML test); `SesEmailVerifierHealthDisabledTest` and `SesEmailVerifierHealthEndpointTest` stay green (provider `ses` still boots). |
| AC2 | `CreateMandateEmailEndpointTest` — `AC2 - creating a mandate never calls the e-mail verifier`. |
| AC3 | `MandateConfirmationEndpointsTest` — `AC3 - a public-form mandate waits for confirmation with its e-mail; the link confirms and dispatches` and `AC3 - an already-confirmed address is dispatched directly, without a confirmation e-mail`. |
| AC4 | `MandateEmailVerificationRemovalTest` — `AC4 - the mandate-only e-mail verification classes and ClientIp are gone` and `AC4 - the platform verification port and its table stay`; plus the plan's greps and `mvn verify`. |
| AC5 | `ListingControllerTest` — `AC5 - a 400 EMAIL_ADDRESS_INVALID from a server not yet deployed keeps the global message`; `FindPropertyControllerTest` / `OfferPropertyControllerTest` — `AC5 - a 400 EMAIL_ADDRESS_INVALID from a server not yet deployed keeps the review error`; plus `git grep -n EMAIL_ADDRESS_INVALID -- 'modules/*/src/main'` names only `ndopify-dto`'s `ErrorCode.kt`. |
| AC6 | the three modules' `mvn verify` runs (the build gate itself — no test carries its label). |

## Global Constraints

- **YAGNI-1 / KISS-1.** Remove code. Add nothing to replace it: no server-side syntax check, no new error code, no
  flag. `ClientIp` is deleted because it has no caller left.
- **API-3.** `ErrorCode.EMAIL_ADDRESS_INVALID` stays in
  [`ErrorCode.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-dto/src/main/kotlin/com/wutsi/ndopify/error/dto/ErrorCode.kt).
  `ndopify-dto` is not touched.
- **DATA-2 / DATA-3 / DATA-6.** No migration in this story. `T_EMAIL_ADDRESS`, V21, V42 and the
  `DELETE FROM T_EMAIL_ADDRESS;` line of `src/test/resources/db/test/clean.sql` stay as they are (#718 drops them).
- **DOC-3.** Each KDoc, comment and `AGENTS.md` line that names the mandate's verification changes in the same task
  as the code it describes. `AGENTS.md` never narrates a feature's page, message or error sentence: the interest
  popup's 400/error-line clause leaves `modules/ndopify-web/AGENTS.md` (Task 3) and stays in `ListingController`'s KDoc
  and tests. The standing prototypes' stale `#380` notes/comments are updated in Task 5, not left claiming the server
  still answers `400 EMAIL_ADDRESS_INVALID` or calls SES.
- **TDD-2.** Tests assert through the public surface: `/v1/mandates`, the application context and configuration, and
  the controllers' models and rendered pages.
- **TDD-8.** Every acceptance criterion AC1–AC5 has a test named with an `AC<n> - ` prefix, at its level: the
  endpoint/config integration tests for AC1–AC4 (server) and the controller tests for AC5. AC6 is the `mvn verify`
  gate itself, so no test carries its label. See *Acceptance coverage*.
- **Prototypes.** AGENTS.md *Prototypes* forbids deleting or "cleaning up" anything under `docs/prototype/`: every
  sample, markup block and script branch stays. The `#380` notes and comments that still describe the server
  returning `400 EMAIL_ADDRESS_INVALID` or calling SES become stale with #717, so Task 5 updates those notes/comments
  to mark the samples historical.
- **Testing conventions.** Use `kotlin.test` assertions and mockito-kotlin (AGENTS.md *Testing Conventions*).
- **Unused imports.** ktlint does not report unused imports here. After each removal, grep the file's imports
  (MEMORY #520).

## Review Focus

- **Rollout order.** The web apps can deploy before the server, so for a while the old server still answers
  `400 EMAIL_ADDRESS_INVALID`. Each form must then show its generic 400 message, not crash and not show a blank page.
  Task 3 and Task 4 pin this with the `AC5 -` tests.
- **Malformed address through a direct API call.** `POST /v1/mandates` with `email = "ray@"` is now accepted
  (`@NotEmpty` only). The confirmation mail is sent `@Async` after commit, so creation does not fail. That is the
  accepted trade-off, and `local` already behaves this way. Do not add a check back. The forms validate syntax
  themselves (`ListingInterestRules`, `JoinRules.email`).
- **Profiles.** `application-test.yml` and `application-prod.yml` must lose the whole `mail.verification.provider`
  override. Leaving an empty `mail:` key behind is harmless but untidy, so remove it too. Task 2 verifies this with
  the shipped-profile `AC1 -` test and the grep, and its default-boot context test pins no `SesV2Client` bean.
- **Leftover references.** After the deletion,
  `git grep -n "EmailVerificationService\|EmailAddressRepository\|EmailAddressEntity\|ClientIp\|ensureDeliverable" modules`
  must print nothing. A KDoc that still names the deleted policy is a DOC-3 finding. Task 5 brings the standing
  prototype notes in line with the removed behavior.
- **Test labels.** Every AC1–AC5 criterion is pinned by a test named `AC<n> - …` (see *Acceptance coverage*); AC6 is
  the build gate itself, not a behaviour with its own test. Renaming the pre-existing tests in Task 1 keeps their
  assertions unchanged.
- **Coverage gate.** Deleting covered code shifts the server's JaCoCo ratio. `mvn verify` decides. Do not add tests
  for code nobody calls.

---

### Task 1: server — mandate creation stops verifying the e-mail

**Files:**
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/CreateMandateEmailEndpointTest.kt`
  (rewrite: one case, named `AC2 - …`)
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateConfirmationEndpointsTest.kt`
  (two existing tests prefixed `AC3 - `, assertions unchanged)
- Add: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/mandate/server/MandateEmailVerificationRemovalTest.kt`
  (the two `AC4 -` tests)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/service/MandateService.kt`
  (constructor, `create`, KDoc at ~227)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/mandate/server/endpoint/MandateEndpoints.kt:125-131`
- Delete: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/email/server/` (the whole directory:
  `dao/EmailAddressRepository.kt`, `domain/EmailAddressEntity.kt`, `service/EmailVerificationService.kt`)
- Delete: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/email/server/` (`EmailAddressRepositoryTest.kt`,
  `EmailVerificationServiceTest.kt`)
- Delete: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/util/http/ClientIp.kt`
- Modify (KDoc only): in `platform/mail/verification/`, `EmailVerifier.kt:3-6`, `EmailVerifierSES.kt:~14`,
  `EmailVerification.kt:~7` and `EmailVerificationThrottle.kt:11-17`

**Interfaces:**
- Produces: `MandateService.create(request: CreateMandateRequest): MandateEntity`, with the `clientIp` parameter
  removed. `MandateEndpoints.create(@RequestBody @Valid request: CreateMandateRequest): CreateMandateResponse`, with
  the `HttpServletRequest` parameter removed.

- [ ] **Step 1: Write the failing AC2/AC4 tests and label the AC3 tests**

  In `CreateMandateEmailEndpointTest`, keep the class name, `@Sql`, the `request` fixture,
  `@MockitoBean verifier: EmailVerifier`, `mandateDao` and
  `@TestPropertySource("ndopify.mail.verification.provider=ses", …throttle…=1000)`. `ses` makes the SES beans exist,
  which proves the mandate ignores them. Delete the seven cases, the `emailDao`, `ds`, `customerDao` and `partyDao`
  fields if nothing else reads them, and `hashOf`. Add one case, named with its `AC2` label:

  ```kotlin
  @Test
  fun `AC2 - creating a mandate never calls the e-mail verifier`() {
      val mandates = mandateDao.count()

      val response = rest.postForEntity("/v1/mandates", request, CreateMandateResponse::class.java)

      assertEquals(HttpStatus.OK, response.statusCode)
      assertEquals(mandates + 1, mandateDao.count())
      verify(verifier, never()).verify(any())
  }
  ```

  Rewrite the class KDoc (if any) to say what the test pins: even with an `EmailVerifier` configured, mandate
  creation does not call it (#717).

  In `MandateConfirmationEndpointsTest`, rename the two cases that already cover AC3, keeping every assertion:
  - `a new address waits, gets its e-mail, and the link confirms and dispatches` →
    `AC3 - a public-form mandate waits for confirmation with its e-mail; the link confirms and dispatches`
  - `an OTP-confirmed address is dispatched directly, with no confirmation e-mail` →
    `AC3 - an already-confirmed address is dispatched directly, without a confirmation e-mail`

  Add `MandateEmailVerificationRemovalTest` (package `com.wutsi.ndopify.mandate.server`, `@SpringBootTest`,
  `@ActiveProfiles("qa")`, an `@Autowired DataSource`, `kotlin.test` assertions) with two tests:
  - `AC4 - the mandate-only e-mail verification classes and ClientIp are gone`: `assertFailsWith<ClassNotFoundException>`
    around `Class.forName` for `com.wutsi.ndopify.email.server.service.EmailVerificationService`,
    `com.wutsi.ndopify.email.server.dao.EmailAddressRepository`,
    `com.wutsi.ndopify.email.server.domain.EmailAddressEntity` and
    `com.wutsi.ndopify.platform.util.http.ClientIp`.
  - `AC4 - the platform verification port and its table stay`: `Class.forName` succeeds for
    `EmailVerifier`, `EmailVerifierNone`, `EmailVerifierSES`, `SesEmailVerifierHealthIndicator`, `EmailAddress`,
    `EmailSyntax`, `EmailVerificationThrottle`, `Verdict`, `VerificationReason` and `EmailVerification`; a
    `SELECT COUNT(*) FROM T_EMAIL_ADDRESS` on `dataSource.connection` executes.

- [ ] **Step 2: Run and check the new tests fail**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='CreateMandateEmailEndpointTest,MandateConfirmationEndpointsTest,MandateEmailVerificationRemovalTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: `CreateMandateEmailEndpointTest` FAILS (`verifier.verify(...)` was invoked — `ensureDeliverable` still
  calls it); `MandateEmailVerificationRemovalTest`'s `AC4 - … gone` FAILS (the classes still exist);
  `MandateConfirmationEndpointsTest` stays green.

- [ ] **Step 3: Remove the call and the code that served only it**

  - `MandateService`: delete the `emailVerification: EmailVerificationService` constructor parameter, its import and
    the first line of `create`. Drop `clientIp`. Rewrite the KDoc's first sentence to "The customer's nationality is
    checked first (400 `HTTP_INVALID_PARAMETER` on `nationality` …), before `LISTING_NOT_FOUND` and
    `MANDATE_RATE_LIMITED`, so a refused code writes nothing." The rest of the KDoc stays.
  - `MandateEndpoints.create`: drop `http: HttpServletRequest`, then the `ClientIp` and `HttpServletRequest` imports
    if they have no other use. Call `service.create(request)`.
  - Delete `email/server/` (main and test) and `platform/util/http/ClientIp.kt`.
  - Fix any other constructor call of `MandateService` in tests (`git grep -n "MandateService(" modules/ndopify-server/src/test`).
  - KDoc in `platform/mail/verification/`: remove every mention of `EmailVerificationService`, "the policy" and the
    mandate. Suggested wording:
    - `EmailVerifier`: "…It throws when the provider fails; fail-open and caching are the caller's. No caller
      today: kept for a future use (#717)."
    - `EmailVerifierSES`: "…the caller's problem."
    - `EmailVerification`: "…so that a caller's cache can keep them."
    - `EmailVerificationThrottle`: "…A call is a paid call: a caller asks only on a cache miss" and "…when spent,
      the caller accepts without verifying (fail open)…".

- [ ] **Step 4: Run the touched tests and check that they pass**

  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='CreateMandateEmailEndpointTest,MandateConfirmationEndpointsTest,MandateEmailVerificationRemovalTest,CreateMandate*,Mandate*EndpointTest,EmailVerifierSESTest,SesEmailVerifierHealth*,EmailVerificationThrottleTest,EmailAddressTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: PASS. Then
  `git grep -n "EmailVerificationService\|EmailAddressRepository\|EmailAddressEntity\|ClientIp\|ensureDeliverable" modules`
  prints nothing.

- [ ] **Step 5: Commit**

  `refactor(server): stop verifying the mandate's e-mail with SES` with `Refs #717`.

### Task 2: server — `provider: none` in every profile

**Files:**
- Add: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/platform/MailVerificationConfigurationTest.kt`
- Modify: `modules/ndopify-server/src/main/resources/application-test.yml:~50-52` (delete the
  `mail: / verification: / provider: ses` block)
- Modify: `modules/ndopify-server/src/main/resources/application-prod.yml:~55-58` (same, plus the blank line after it)
- Modify: `modules/ndopify-server/src/main/resources/application.yml:~305,313`

- [ ] **Step 1: Write the failing AC1 tests**

  Add `MailVerificationConfigurationTest` (package `com.wutsi.ndopify.config.platform`, `kotlin.test` assertions)
  with two tests:
  - `AC1 - the default boot creates no SES client, verifier or health bean`: a `@SpringBootTest(webEnvironment =
    SpringBootTest.WebEnvironment.RANDOM_PORT)` `@ActiveProfiles("qa")` test with an `@Autowired ApplicationContext`. It
    asserts `ndopify.mail.verification.provider` is `none`, `getBeanNamesForType(SesV2Client::class.java)` and
    `getBeanNamesForType(EmailVerifierSES::class.java)` and
    `getBeanNamesForType(SesEmailVerifierHealthIndicator::class.java)` are empty, and the `EmailVerifier` bean is an
    `EmailVerifierNone`.
  - `AC1 - the shipped TEST and PROD profiles override no SES provider`: loads `application-test.yml` and
    `application-prod.yml` with `YamlPropertySourceLoader` (as `TestProfileConfigurationTest` does) and asserts
    `ndopify.mail.verification.provider` is absent, while `application.yml` still sets `none`.

  Expected before Step 2: the shipped-profile test FAILS (`application-test.yml` and `application-prod.yml` still set
  `provider: ses`); the default-boot context test pins the existing `none` default and no `SesV2Client` bean.

- [ ] **Step 2: Edit the profiles**

  - `application.yml`: change `provider: none   # none | ses; ses in TEST and PROD` to
    `provider: none   # none | ses; none everywhere since #717 (the mandate's confirmation e-mail proves the address)`.
  - Change `timeout-seconds: 2   # A slow SES never holds a mandate submission` to `# A slow SES never holds a request`.
  - Leave the other `ndopify.mail.verification.*` keys as they are.

- [ ] **Step 3: Verify**

  Run: `git grep -n "provider: ses" modules/ndopify-server/src/main/resources` → no output.
  Run: `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MailVerificationConfigurationTest,SesEmailVerifierHealthDisabledTest,SesEmailVerifierHealthEndpointTest,SesEmailVerifierHealthIndicatorTest,EmailVerifierSESTest,EmailVerificationThrottleTest,EmailAddressTest' -Dsurefire.failIfNoSpecifiedTests=false`
  → PASS. `MailVerificationConfigurationTest`'s two `AC1 -` tests pin the default boot and the shipped profiles;
  `SesEmailVerifierHealthDisabledTest` is the default `none` boot with no SES health component and
  `SesEmailVerifierHealthEndpointTest` is the `ses` boot (AC1, "still boots"; unchanged apart from KDoc, AC4).

- [ ] **Step 4: Run the server's full suite and commit**

  Run: `mvn -pl modules/ndopify-server -am verify` → BUILD SUCCESS (ktlint, tests, JaCoCo gate; needs local MySQL and
  SMTP on 1025). Commit `chore(server): run the e-mail verifier as none in every profile` with `Refs #717`.

### Task 3: web — the interest popup drops the refused-e-mail case

**Files:**
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingController.kt` (KDoc at
  ~95-106, the `BadRequest` branch at ~150-155, `INVALID_EMAIL` at 61, `errorCode` at ~228, the `ErrorCode` import)
- Modify: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingControllerTest.kt:~476-494`
- Modify: `modules/ndopify-web/AGENTS.md:~61-63`

- [ ] **Step 1: Turn the refused-e-mail test into the labelled rollout test (failing)**

  Rename `a refused e-mail re-renders the popup with its field error` to
  `AC5 - a 400 EMAIL_ADDRESS_INVALID from a server not yet deployed keeps the global message`. Keep the
  `doThrow(badRequest(ErrorCode.EMAIL_ADDRESS_INVALID))` and the `interest(...)` call. Assert:
  `assertNotNull(errors["global"])`, `assertNull(errors["email"])`, the `interestForm` is kept and `done == false`.

- [ ] **Step 2: Run it** — `mvn -Pfast -pl modules/ndopify-web -am test -Dtest='ListingControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
  → FAIL (`errors["email"]` is set).

- [ ] **Step 3: Implement.** The `BadRequest` branch always builds
  `mapOf("global" to "Votre demande n'a pas pu être envoyée. Vérifiez vos informations.")`. Delete `INVALID_EMAIL`,
  the private `errorCode(...)` and the `ErrorCode` import once nothing else reads them (grep the file). In the KDoc,
  replace "A refused e-mail (400 `EMAIL_ADDRESS_INVALID`) reopens the popup on its e-mail field; any other 400 keeps
  the global message." with "A 400 keeps the global message." In `AGENTS.md`, delete the interest paragraph's closing
  clause starting "an invalid form or a 400 re-renders the page with the popup open, the French messages and the typed
  values, a 400 EMAIL_ADDRESS_INVALID flagging the e-mail field and any other 400 keeping the global error line." so
  the sentence ends at "…still show the waiting screen (?interest=done#visit)." The 400 behaviour stays in
  `ListingController`'s KDoc and tests (DOC-3).

- [ ] **Step 4: Verify** — the same test → PASS. Then `mvn -pl modules/ndopify-web -am verify` → BUILD SUCCESS.
  `git grep -n "EMAIL_ADDRESS_INVALID\|any other 400\|global error line" modules/ndopify-web/AGENTS.md` prints
  nothing.

- [ ] **Step 5: Commit** `refactor(web): drop the refused e-mail case of the interest popup` with `Refs #717`.

### Task 4: npc — find-property and offer-property drop the refused-e-mail case

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/findproperty/FindPropertyController.kt`
  (KDoc 343-348, the `if` at 377-380, `INVALID_EMAIL` at 82)
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/offerproperty/OfferPropertyController.kt`
  (KDoc ~369-372, the `if` at 403-406, `INVALID_EMAIL` at 85)
- Modify: `…/test/kotlin/com/wutsi/ndopify/npc/ui/findproperty/FindPropertyControllerTest.kt:~1361-1377`
  and `FindPropertyTemplateTest.kt:~933-948`
- Modify: `…/test/kotlin/com/wutsi/ndopify/npc/ui/offerproperty/OfferPropertyControllerTest.kt:~1366-1382`
  and `OfferPropertyTemplateTest.kt:~1239-1253`

- [ ] **Step 1: Tests (failing).** In both `*ControllerTest`, rename `a refused e-mail comes back to the contact step`
  to `AC5 - a 400 EMAIL_ADDRESS_INVALID from a server not yet deployed keeps the review error`. Keep the stub. Assert
  `step == "review"`, `model["error"] == "Envoi impossible pour le moment. Réessayez dans quelques instants."`,
  `model["errors"]` empty or absent (use whatever form the sibling `another refusal keeps the review error` asserts),
  the pending answers kept and no `Submitted*` attribute. In both `*TemplateTest`, delete
  `a refused e-mail comes back to the contact step with its error`: the generic review alert is already pinned at the
  render level (`FindPropertyTemplateTest` ~957, `OfferPropertyTemplateTest` ~1148).

- [ ] **Step 2: Run** `mvn -Pfast -pl modules/ndopify-partner-central -am test -Dtest='FindPropertyControllerTest,OfferPropertyControllerTest,FindPropertyTemplateTest,OfferPropertyTemplateTest' -Dsurefire.failIfNoSpecifiedTests=false`
  → the two renamed controller tests FAIL (step is `contact`).

- [ ] **Step 3: Implement.** In both controllers, delete the `EMAIL_ADDRESS_INVALID` `if` and its comment, then
  `INVALID_EMAIL`. Keep `errorCode` and the `ErrorCode` import, because `MANDATE_RATE_LIMITED` still reads them, and
  keep `RETURN_TO_REVIEW` (other uses). In each KDoc, replace "A refused contact e-mail comes back to the contact
  step, the review would show a dead end; any other refusal keeps the review error." with "Any other refusal keeps the
  review error." Grep both files and both test files for unused imports.

- [ ] **Step 4: Verify** — the same tests → PASS. `mvn -pl modules/ndopify-partner-central -am verify` → BUILD
  SUCCESS. Then `git grep -n EMAIL_ADDRESS_INVALID -- 'modules/*/src/main'` prints only `ndopify-dto`'s `ErrorCode.kt`
  (AC5).

- [ ] **Step 5: Commit** `refactor(npc): drop the refused e-mail case of the mandate forms` with `Refs #717`.

### Task 5: prototypes — mark the `#380` e-mail-refusal notes historical

**Files:**
- Modify: `docs/prototype/web/v2/README.md` (the `#380` section and its URL table, ~45-59)
- Modify: `docs/prototype/web/v2/annonce.html` (comments at ~550-551, ~588-589, ~612)
- Modify: `docs/prototype/web/v2/assets/js/annonce.js` (comments at ~3, ~35, ~133, ~240, ~305)
- Modify: `docs/prototype/partner-central/v2/README.md` (the `#380` section and sample table ~764-778, and the
  `#448` sample row at ~785)
- Modify: `docs/prototype/partner-central/v2/find-property.html` (comment at ~635)
- Modify: `docs/prototype/partner-central/v2/offer-property.html` (comment at ~695)
- Modify: `docs/prototype/partner-central/v2/assets/js/find-property.js` (comments at ~69, ~99, ~506, ~572, ~584,
  ~1580, ~2077)
- Modify: `docs/prototype/partner-central/v2/assets/js/offer-property.js` (comments at ~91, ~111, ~564, ~644, ~657,
  ~1687, ~2164)

- [ ] **Step 1: Update the notes and comments only**

  Since #717, ndopify-server no longer verifies the mandate's contact e-mail with SES and never answers
  `400 EMAIL_ADDRESS_INVALID`; any 400 on `POST /v1/mandates` keeps the form's global message (web: the interest
  popup's global line; Partner Central: the review step's *Envoi impossible pour le moment…* line). Rewrite each
  `#380` note and comment that still claims the server answers `400 EMAIL_ADDRESS_INVALID` or calls SES to say that
  state is historical, naming #717. Keep every `?state=email-invalid` / `?sample=email-invalid` / `-empty` sample,
  markup block, CSS and JS branch exactly as they are: AGENTS.md *Prototypes* forbids deleting or "cleaning up"
  anything under `docs/prototype/`, so the samples stay as the record of the removed state and the comments must not
  claim production still produces it.

- [ ] **Step 2: Verify and commit**

  Run `git grep -n "EMAIL_ADDRESS_INVALID\|SES" -- docs/prototype/web/v2 docs/prototype/partner-central/v2` and
  confirm every hit is a historical note naming #717 (none still says the server currently answers
  `EMAIL_ADDRESS_INVALID` or calls SES). Run `git diff --name-only` — only the prototype files above.
  Commit `docs(prototype): mark the #380 e-mail-refusal notes historical` with `Refs #717`.

## QA

The profile configures no `qa` block (`qa.ui` / `qa.api` are off), so the criteria the deployed environment can change
are `manual`, with the reason no runner checks them; AC2, AC4 and AC6 are `covered` by the repository's own tests and
checks. Run the manual checks on TEST after the deployment.

```yaml
- ac: AC1
  type: manual
  title: The server boots with provider none and no SES health component in TEST
  expect:
    - GET <TEST server>/actuator/health answers HTTP 200 with status UP after the deployment.
    - The deployed TEST configuration has no ndopify.mail.verification.provider=ses override and /actuator/health exposes no sesEmailVerifier component; the TEST profile hides health details, so the response carries only status UP.
  note: no runner on — the project profile configures no qa.api; the TEST profile hides health details (show-details never), so the provider is checked in the deployed configuration while MailVerificationConfigurationTest's default-boot context test and shipped-profile test (`AC1 - …`) pin the provider none and the lack of a SesV2Client bean locally, and SesEmailVerifierHealthDisabledTest / SesEmailVerifierHealthEndpointTest pin both provider branches.

- ac: AC2
  type: covered
  title: Mandate creation never calls the e-mail verifier, even with provider ses
  note: the provider ses + mocked EmailVerifier setup exists only in CreateMandateEmailEndpointTest (`AC2 - creating a mandate never calls the e-mail verifier`); TEST runs provider none and cannot observe a verifier call, so the endpoint test is the proof.

- ac: AC3
  type: manual
  title: A public-form mandate waits for confirmation with its e-mail; a confirmed address is dispatched
  expect:
    - Submitting a public form on TEST with a fresh address answers 200 with confirmationRequired true and confirmationTtlHours 72, and the confirmation e-mail arrives in that inbox with the subject "Confirmez votre adresse e-mail — <tenant>" and a confirm-mandate?token= link; the mandate is PENDING_CONFIRMATION.
    - Submitting with an already-confirmed address answers 200 with confirmationRequired false and no confirmation e-mail arrives; the mandate is PENDING_ASSIGNMENT.
  note: email — the confirmation e-mail lands in a real inbox; no runner on (the profile configures no qa.api); MandateConfirmationEndpointsTest's `AC3 - …` tests pin the public-form mandate as PENDING_CONFIRMATION with its confirmation e-mail and an already-confirmed address as PENDING_ASSIGNMENT.

- ac: AC4
  type: covered
  title: platform/mail/verification is unchanged apart from KDoc; email/server and ClientIp are gone; T_EMAIL_ADDRESS stays
  note: source tree and migration state — MandateEmailVerificationRemovalTest's `AC4 - …` tests pin the deleted classes, the kept platform port and T_EMAIL_ADDRESS; the plan's git greps and mvn verify prove the rest, and TEST cannot alter a merged tree or the immutable migration.

- ac: AC5
  type: manual
  title: A 400 on mandate creation shows each form's global message, and no main code but ndopify-dto reads EMAIL_ADDRESS_INVALID
  expect:
    - On the public listing page, when POST /v1/mandates answers 400 EMAIL_ADDRESS_INVALID (during the web-first rollout window, or with the response stubbed in DevTools), the "Contacter l'agent" popup stays open showing "Votre demande n'a pas pu être envoyée. Vérifiez vos informations." as its global line, with no e-mail field error and the typed values kept.
    - In Partner Central, the same 400 on "Trouver un bien" and "Proposer un bien" leaves the review step open with "Envoi impossible pour le moment. Réessayez dans quelques instants.", the pending answers kept and no return to the contact step.
  note: no runner on — the project profile configures no qa.ui; the 400 is stubbed in the web/npc controller tests (`AC5 - …`), so TEST checks the deployed pages' rendering, and the EMAIL_ADDRESS_INVALID grep stays with Task 4.

- ac: AC6
  type: covered
  title: mvn verify passes for ndopify-server, ndopify-web and ndopify-partner-central
  note: build gate — the three modules' mvn verify runs (ktlint, tests, JaCoCo coverage gate) in CI decide it; a check on TEST adds nothing.
```
