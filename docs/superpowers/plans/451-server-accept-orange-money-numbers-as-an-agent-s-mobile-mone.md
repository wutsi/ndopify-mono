# Server: Accept Orange Money Numbers as an Agent's Mobile Money Account — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An agent can sign up with an Orange Money Cameroon number. KYC leaves that number `PENDING_VERIFICATION` without calling any operator, and a number without a leading `+` gets `400 PAYMENT_METHOD_NUMBER_NOT_VALID` instead of a 500.

**Architecture:** A new prefix-only gateway, `platform/momo/orange/MoMoGatewayOrange`, is wired into `MoMoGatewayProvider` next to MTN, so `PaymentMethodService.ensureMobileMoneyIsValid` accepts its numbers with no change of its own. `MoMoGateway` gains `supportsKycMatch()`. `KycCaseVerifierMoMo` records no verification for a method whose gateway answers `false`, so `KycService.updatePaymentMethodStatus` never touches it. `MoMoGatewayProvider.getByPhoneNumber` answers `null` for a number libphonenumber can't parse, and the existing `PAYMENT_METHOD_NUMBER_NOT_VALID` check handles it.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, libphonenumber, JUnit 5 with `kotlin.test`, mockito-kotlin, `TestRestTemplate` against MySQL for the endpoint tests.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/451 is the enriched story, with acceptance criteria AC-1 to AC-7 and the decisions settled with the user.

**Prerequisite:** #453 merged. This plan extends its `MoMoGatewayPrefixesTest` and its MTN list (`23767`, `23768`, `237650`–`237654`). Before starting, check that `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayPrefixesTest.kt` exists on `main`. If it doesn't, stop.

**Acceptance criteria → tests:**

| AC | Pinned by |
|---|---|
| AC-1 | Task 1: `CreateAgentEndpointTest` `create with an Orange Money number` |
| AC-2 | Task 1: `MoMoGatewayProviderTest` `Orange numbers resolve to the Orange gateway`, `orange` |
| AC-3 | Task 1: `MoMoGatewayOrangeTest` `get phone number prefixes`, `unsupported country` |
| AC-4 | Task 1: `MoMoGatewayProviderTest` `MTN numbers resolve to the MTN gateway` (from #453) and `numbers of no operator resolve to no gateway`; `CreateAgentEndpointTest` `invalid method payment number` (existing) |
| AC-5 | Task 1: `MoMoGatewayPrefixesTest` with the Orange gateway added |
| AC-6 | Task 2: `KycCaseVerifierMoMoTest` `number of an operator without KYC check is skipped` and the existing cases |
| AC-7 | Task 3: `MoMoGatewayProviderTest` `number without a leading plus resolves to no gateway`; `CreateAgentEndpointTest` `mobile money number without a leading plus` |

## Global Constraints

- **Modules:** `modules/ndopify-server` only. No DTO change (`MoMoGatewayType.ORANGE` already exists in `ndopify-dto`), no migration, no web-app change.
- **Shared code:** none. Nothing is released.
- **Exact values (AC-3):** `MoMoGatewayOrange.getPhoneNumberPrefixes("CM")` returns, in this order: `"23769"`, `"237655"`, `"237656"`, `"237657"`, `"237658"`, `"237659"`. Any other country throws `MoMoException(MoMoError(code = MoMoErrorCode.UNSUPPORTED_COUNTRY), …)`, as MTN does.
- **No Orange API (decision Q1):** `MoMoGatewayOrange` has no constructor parameter, no HTTP client, no `ndopify.mobile-money.orange.*` property and no health indicator. Its `kycMatch` throws `MoMoException(MoMoError(code = MoMoErrorCode.MOBILE_NETWORK_NOT_SUPPORTED), …)`.
- **KYC (decision Q2):** for a gateway whose `supportsKycMatch()` is `false`, `KycCaseVerifierMoMo` returns no `KycVerificationEntity` for that payment method and never calls `kycMatch`. The method stays `PENDING_VERIFICATION`. A number with no gateway is still a `REJECTED` verification (#356, unchanged).
- **SOC-1 / SOC-4:** each gateway owns its prefix list and its KYC capability. `KycCaseVerifierMoMo` asks the gateway (`supportsKycMatch()`) and never names a concrete gateway class. `PaymentMethodService` is unchanged.
- **API-4:** no new error code. Orange numbers stop getting `PAYMENT_METHOD_NUMBER_NOT_VALID`. A number with no `+` now gets `PAYMENT_METHOD_NUMBER_NOT_VALID` (400) instead of an unhandled `NumberParseException` (500). Every other error is unchanged.
- **KISS-1 / YAGNI-1:** no Orange API, no Partner Central change, no other country, no change to `PhoneNumberUtils`. The missing-`+` fix is a catch in `MoMoGatewayProvider.getByPhoneNumber`, nowhere else.
- **TDD-1 / TDD-4:** every new behaviour starts with a failing test. AC-7 is a bug fix: its regression tests fail on `main` (500 / `NumberParseException`) before the fix, and the PR reports that red → green.
- **TDD-2 / TDD-3:** provider tests use a **real** `MoMoGatewayOrange()` and `MoMoGatewayMtn(mock())`, not mocked prefix lists. Use `kotlin.test` assertions and `mockito-kotlin`, never `org.junit.jupiter.api.Assertions`.
- **DOC-2 / DOC-3:** KDoc on `MoMoGateway.supportsKycMatch` (what `false` means for KYC), on `MoMoGatewayOrange` (prefix-only, no API: #451) and on `KycCaseVerifierMoMo.match` / the skip. Update `modules/ndopify-server/CLAUDE.md` *platform/momo*, which says "Only `MTN` (`mtn/MoMoGatewayMtn`) is wired up today": MTN with its API, and Orange with its prefixes only and no KYC check.
- **OPS-1:** no new network call is added.

## Review Focus

- **Mock defaults hide the skip.** `KycCaseVerifierMoMoTest` mocks `MoMoGateway`, and a Mockito mock answers `false` to `supportsKycMatch()`. Without `doReturn(true)` in `setUp`, every existing case would skip silently and the assertions on `kycMatch` would fail, or worse, would be deleted to get a green build. Check that the existing cases still run `kycMatch`.
- **Gateway list drift.** `MoMoGatewayProvider.all()` and `MoMoGatewayPrefixesTest`'s `gateways` must both list MTN and Orange. Check that the provider's KDoc from #453 still points to the guard.
- **Range boundaries.** `+237690…` and `+237699…` (both ends of `23769`), `+237655…` and `+237659…` (Orange), next to `+237654…` (MTN) and `+23766…` (Nexttel, no gateway). Pinned in Task 1's provider tests.
- **Only parse errors are caught.** The Task 3 catch is for `NumberParseException` only. A broad `catch (Exception)` would hide a real gateway bug as "number not valid".
- **One skipped method doesn't drop the others.** `verify(case)` maps each pending Mobile Money method on its own. A skipped Orange method must not stop an MTN method of the same party from being checked. Pinned in Task 2.

---

### Task 1: The Orange gateway accepts Orange numbers

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo/orange/MoMoGatewayOrange.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayProvider.kt` (constructor, `get`, `all`)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/MoMoConfiguration.kt` (a `moMoGatewayOrange()` bean, passed to the provider)
- Modify: `modules/ndopify-server/CLAUDE.md` (*platform/momo*)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo/orange/MoMoGatewayOrangeTest.kt` (create)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayProviderTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayPrefixesTest.kt` (from #453)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/endpoint/CreateAgentEndpointTest.kt`

**Interfaces:**
- Consumes: `MoMoGateway` and `MoMoGatewayPrefixesTest` (#453).
- Produces: `class MoMoGatewayOrange : MoMoGateway` (no-arg constructor); `MoMoGatewayProvider(mtn: MoMoGateway, orange: MoMoGateway)`; `get(MoMoGatewayType.ORANGE)` returns `orange`; `all()` = `listOf(mtn, orange)`.

- [ ] **Step 1: Write the failing tests**

`MoMoGatewayOrangeTest`:
- `get phone number prefixes`: `assertEquals(listOf("23769", "237655", "237656", "237657", "237658", "237659"), MoMoGatewayOrange().getPhoneNumberPrefixes("CM"))`.
- `unsupported country`: `assertFailsWith<MoMoException> { MoMoGatewayOrange().getPhoneNumberPrefixes("SN") }`, and its `error.code` is `UNSUPPORTED_COUNTRY`.
- `kyc match is not supported`: `kycMatch(MoMoKycMatchRequest("+237699123456", "Ray Sponsible", "CM"))` throws `MoMoException` with `error.code == MOBILE_NETWORK_NOT_SUPPORTED`.

`MoMoGatewayProviderTest`: build the mocked provider with both gateways, `MoMoGatewayProvider(mtnGateway, orangeGateway)` with `orangeGateway = mock<MoMoGatewayOrange>()`. Change the existing `orange` test to `assertEquals(orangeGateway, provider.get(MoMoGatewayType.ORANGE))`. The real-gateway provider from #453 becomes `MoMoGatewayProvider(MoMoGatewayMtn(mock()), MoMoGatewayOrange())`. Add:

```kotlin
@Test
fun `Orange numbers resolve to the Orange gateway`() {
    listOf("+237690000000", "+237699123456", "+237699999999", "+237655000000", "+237655123456", "+237659999999")
        .forEach { number -> assertTrue(realProvider.getByPhoneNumber(number) is MoMoGatewayOrange, number) }
}
```

In #453's `numbers without an MTN prefix resolve to no gateway`, take out the Orange numbers (`+237655…`, `+237690…`, `+237699…`) and rename it `numbers of no operator resolve to no gateway`. Keep `+237660000044` and add `+237620000000`.

`MoMoGatewayPrefixesTest`: `gateways = listOf<MoMoGateway>(MoMoGatewayMtn(mock()), MoMoGatewayOrange())`.

`CreateAgentEndpointTest`: add `create with an Orange Money number`. Post the `create()` request with `email = "orange.money@gmail.com"` and `mobileMoneyNumber = "+237699123456"`. Assert `HttpStatus.OK`, then reload the payment method as `create()` does and assert `"+237699123456"` as its number, `PaymentMethodType.MOBILE_MONEY` as its type and `PaymentMethodStatus.PENDING_VERIFICATION` as its status. Check that the e-mail and the number aren't already in `db/test/agent/CreateAgentEndpoint.sql`.

- [ ] **Step 2: Run the tests and confirm they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='MoMoGatewayOrangeTest,MoMoGatewayProviderTest,MoMoGatewayPrefixesTest,CreateAgentEndpointTest'`
Expected: compilation FAILS on `MoMoGatewayOrange`. Once Step 3 has added an empty class, the endpoint test gets `400 PAYMENT_METHOD_NUMBER_NOT_VALID`.

- [ ] **Step 3: Implement**

Create `MoMoGatewayOrange` with the prefix list and the `kycMatch` from *Global Constraints*, plus its KDoc (DOC-2). Add `orange: MoMoGateway` to `MoMoGatewayProvider`: `MoMoGatewayType.ORANGE -> orange` and `all() = listOf(mtn, orange)`. Add the `moMoGatewayOrange()` bean to `MoMoConfiguration` and pass it as `orange`. Update `modules/ndopify-server/CLAUDE.md` *platform/momo* (DOC-3).

- [ ] **Step 4: Run the tests and confirm they pass**

Run: the command from Step 2.
Expected: PASS. `MoMoGatewayPrefixesTest` shows no overlap between MTN and Orange.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/MoMoConfiguration.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/endpoint/CreateAgentEndpointTest.kt \
  modules/ndopify-server/CLAUDE.md
git commit -m "feat(server): accept Orange Money numbers as Mobile Money accounts" -m "Refs #451"
```

### Task 2: KYC skips a number whose operator has no KYC check

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo/MoMoGateway.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo/mtn/MoMoGatewayMtn.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo/orange/MoMoGatewayOrange.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycCaseVerifierMoMo.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycCaseVerifierMoMoTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo/mtn/MoMoGatewayMtnTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo/orange/MoMoGatewayOrangeTest.kt`

**Interfaces:**
- Consumes: `MoMoGatewayOrange` and `MoMoGatewayProvider` from Task 1.
- Produces: `MoMoGateway.supportsKycMatch(): Boolean` (abstract, no default): `MoMoGatewayMtn` returns `true`, `MoMoGatewayOrange` returns `false`.

- [ ] **Step 1: Write the failing tests**

- `MoMoGatewayMtnTest` `supports kyc match`: `assertTrue(MoMoGatewayMtn(mock()).supportsKycMatch())`.
- `MoMoGatewayOrangeTest` `does not support kyc match`: `assertFalse(MoMoGatewayOrange().supportsKycMatch())`.
- `KycCaseVerifierMoMoTest`: add `doReturn(true).whenever(gateway).supportsKycMatch()` to `setUp`, so the existing cases keep calling `kycMatch`. Add:
  - `number of an operator without KYC check is skipped`: stub `supportsKycMatch()` to `false`, with one pending method. `verifier.verify(case)` is empty, and `verify(gateway, never()).kycMatch(any())`.
  - `skipped method does not drop the other methods`: two pending methods, `+237699123456` on a gateway mock answering `false` and `+237671234567` on one answering `true` (stub `getByPhoneNumber` per number), with `setUpMatch()`. The result is one `VERIFIED` verification, for the MTN method.

- [ ] **Step 2: Run the tests and confirm they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='KycCaseVerifierMoMoTest,MoMoGatewayMtnTest,MoMoGatewayOrangeTest'`
Expected: compilation FAILS on `supportsKycMatch`.

- [ ] **Step 3: Implement**

Add `fun supportsKycMatch(): Boolean` to `MoMoGateway`, with KDoc: `false` means the operator has no KYC check, and the Mobile Money KYC verifier records nothing for its numbers, which stay `PENDING_VERIFICATION`. Implement it in both gateways. In `KycCaseVerifierMoMo`, look up the gateway once per method and return no verification (`mapNotNull`) when it is non-null and `supportsKycMatch()` is `false`. Log the skip with `addToLogger("skipped", true, suffix)` and an INFO line. A `null` gateway keeps its `REJECTED` verification (#356). Update the KDoc of `match` to say both.

- [ ] **Step 4: Run the tests and confirm they pass**

Run: the command from Step 2.
Expected: PASS, with every existing `KycCaseVerifierMoMoTest` case unchanged.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycCaseVerifierMoMo.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/service/kyc/KycCaseVerifierMoMoTest.kt
git commit -m "feat(server): leave Orange Money numbers pending in the KYC check" -m "Refs #451"
```

### Task 3: A number without a leading `+` is not valid, not a 500

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayProvider.kt` (`getByPhoneNumber`)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayProviderTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/endpoint/CreateAgentEndpointTest.kt`

**Interfaces:**
- Consumes: `MoMoGatewayProvider` from Task 1.
- Produces: `getByPhoneNumber(phoneNumber: String): MoMoGateway?` returns `null` when `PhoneNumberUtils.extractCountryCode` throws `NumberParseException`.

- [ ] **Step 1: Write the failing tests**

- `MoMoGatewayProviderTest` `number without a leading plus resolves to no gateway`: `assertNull(realProvider.getByPhoneNumber("237671234567"))`, and the same for `"237699123456"`.
- `CreateAgentEndpointTest` `mobile money number without a leading plus`: post a `CreateAgentRequest` like `invalid method payment number`, with `email = "no.plus@gmail.com"` and `mobileMoneyNumber = "237671234567"`. Assert `HttpStatus.BAD_REQUEST` and `ErrorCode.PAYMENT_METHOD_NUMBER_NOT_VALID`, and that no party has that e-mail.

- [ ] **Step 2: Run the tests and confirm they fail (TDD-4)**

Run: `cd modules/ndopify-server && mvn test -Dtest='MoMoGatewayProviderTest,CreateAgentEndpointTest'`
Expected: FAIL. The provider test throws `NumberParseException`, and the endpoint test gets `500`. Report this in the PR.

- [ ] **Step 3: Implement**

In `getByPhoneNumber`, catch `com.google.i18n.phonenumbers.NumberParseException` (only that) around `extractCountryCode` and return `null`. Add a KDoc to `getByPhoneNumber`: `null` when no gateway serves the number, including a number libphonenumber can't parse (no leading `+`).

- [ ] **Step 4: Run the module's verification**

Run: `cd modules/ndopify-server && mvn verify` (needs local MySQL).
Expected: BUILD SUCCESS, with ktlint, all tests and the JaCoCo gate green.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayProvider.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayProviderTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/endpoint/CreateAgentEndpointTest.kt
git commit -m "fix(server): answer a Mobile Money number without + as not valid" -m "Refs #451"
```
