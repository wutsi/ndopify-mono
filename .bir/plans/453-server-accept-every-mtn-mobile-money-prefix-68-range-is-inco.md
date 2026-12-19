# Server: Accept Every MTN Mobile Money Prefix — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An MTN Cameroon number in the 685–689 range is accepted as an agent's Mobile Money account, and a test guards that no two Mobile Money prefixes overlap.

**Architecture:** One constant changes: `MoMoGatewayMtn.getPhoneNumberPrefixes("CM")` returns `23767`, `23768`, `237650`–`237654` (`23768` replaces `237680`–`237684`). Its callers (`MoMoGatewayProvider.getByPhoneNumber`, then `PaymentMethodService.ensureMobileMoneyIsValid` and `KycCaseVerifierMoMo`) are unchanged. A new unit test, `MoMoGatewayPrefixesTest`, checks the prefixes of every gateway for overlap. #451 adds the Orange gateway to that test.

**Tech Stack:** Kotlin 2.3, Spring Boot 4, JUnit 5 with `kotlin.test`, mockito-kotlin, `TestRestTemplate` against MySQL for the endpoint test.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/453 is the enriched story, with acceptance criteria AC-1 to AC-5.

**Acceptance criteria → tests:**

| AC | Pinned by |
|---|---|
| AC-1 | Task 1: `CreateAgentEndpointTest` `create with an MTN number of the 685-689 range` |
| AC-2 | Task 1: `MoMoGatewayProviderTest` `MTN numbers resolve to the MTN gateway` |
| AC-3 | Task 1: `MoMoGatewayProviderTest` `numbers without an MTN prefix resolve to no gateway`; `CreateAgentEndpointTest` `invalid method payment number` (existing, unchanged) |
| AC-4 | Task 1: `MoMoGatewayMtnTest` `get phone number prefixes` |
| AC-5 | Task 2: `MoMoGatewayPrefixesTest` |

## Global Constraints

- **Modules:** `modules/ndopify-server` only, and only the package `platform/momo` plus the one endpoint test. There is no DTO change, no migration and no web-app change.
- **Shared code:** none. `ndopify-dto` and `ndopify-web-core` are untouched, so nothing is released.
- **Exact values (AC-4):** `getPhoneNumberPrefixes("CM")` returns, in this order: `"23767"`, `"23768"`, `"237650"`, `"237651"`, `"237652"`, `"237653"`, `"237654"`. Any other country still throws `MoMoException(UNSUPPORTED_COUNTRY)`.
- **TDD-4 / TDD-1:** this is a bug fix. The regression tests (Task 1, Step 1) fail on `main` before the constant changes, and the PR reports that red → green.
- **TDD-2 / TDD-3:** tests go through the public surface: `getPhoneNumberPrefixes`, `MoMoGatewayProvider.getByPhoneNumber` built with a **real** `MoMoGatewayMtn(mock())` (not a mocked prefix list), and `POST /v1/agents`. Use `kotlin.test` assertions and `mockito-kotlin`, never `org.junit.jupiter.api.Assertions`.
- **API-4:** the error contract is unchanged. A number with no gateway is still `400 PAYMENT_METHOD_NUMBER_NOT_VALID`.
- **SOC-1 / SOC-4:** the prefix list stays in the gateway that owns it (`MoMoGatewayMtn`). No shared prefix table, no config property and no change to `MoMoGatewayProvider`'s logic.
- **KISS-1 / YAGNI-1:** the overlap guard is a unit test, not a startup check. There is no Orange gateway (#451), no other country, and no fix for `PhoneNumberUtils.extractCountryCode` without `+` (#451).
- **DOC-2 / DOC-3:** add KDoc to `MoMoGateway.getPhoneNumberPrefixes` that states the format (country calling code plus the national prefix, digits only, no `+`), the rule that no prefix starts with another prefix of any gateway for the same country, and the test that enforces it (`MoMoGatewayPrefixesTest`). Add KDoc to `MoMoGatewayProvider` saying that a gateway added to `all()` must be added to `MoMoGatewayPrefixesTest`. `modules/ndopify-server/CLAUDE.md` lists no prefixes, so it needs no edit.

## Review Focus

- **Gateway list drift.** `MoMoGatewayPrefixesTest` names its gateways itself, while `MoMoGatewayProvider.all()` is private. A gateway wired into the provider but left out of the test escapes the guard. Check that the test's list matches `all()` and that both KDocs point to it.
- **Range boundaries.** `+237680…` and `+237689…` (both ends of the new range), and `+237690…` (Orange, stays unmatched until #451). Pinned in Task 1's provider test.
- **Prefix length.** `23768` with a wrong-length tail (for example `+2376812345`, 8 national digits) still matches the prefix. Length is not this gateway's concern: Partner Central's `^\+237\d{9}$` and the MTN KYC call reject it. Do not add a length check here (YAGNI-6).
- **Order dependence.** A test that passes only because MTN is first in `all()` hides an overlap. The guard compares every pair of prefixes, including two from the same gateway.
- **Mocked prefixes.** The existing `MoMoGatewayProviderTest` cases mock `getPhoneNumberPrefixes`, so they would stay green with the bug. The new cases must use the real gateway.

---

### Task 1: The MTN prefixes include the whole 68 range

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo/mtn/MoMoGatewayMtn.kt` (the `"CM"` list)
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo/MoMoGateway.kt` (KDoc only)
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo/mtn/MoMoGatewayMtnTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayProviderTest.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/endpoint/CreateAgentEndpointTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `MoMoGatewayMtn.getPhoneNumberPrefixes("CM"): List<String>` with the values in *Global Constraints*.

- [ ] **Step 1: Write the failing tests**

In `MoMoGatewayMtnTest`, change the expected list of `get phone number prefixes` to:

```kotlin
listOf("23767", "23768", "237650", "237651", "237652", "237653", "237654")
```

In `MoMoGatewayProviderTest`, add a provider built with the real gateway, `MoMoGatewayProvider(MoMoGatewayMtn(mock()))`, and two tests:

```kotlin
@Test
fun `MTN numbers resolve to the MTN gateway`() {
    listOf(
        "+237671234567", "+237680000000", "+237685123456", "+237686123456", "+237689999999",
        "+237650000000", "+237654999999",
    ).forEach { number -> assertTrue(realProvider.getByPhoneNumber(number) is MoMoGatewayMtn, number) }
}

@Test
fun `numbers without an MTN prefix resolve to no gateway`() {
    listOf("+237655000000", "+237660000044", "+237690000000", "+237699999999")
        .forEach { number -> assertNull(realProvider.getByPhoneNumber(number), number) }
}
```

In `CreateAgentEndpointTest`, add `create with an MTN number of the 685-689 range`. Post the `create()` request with `email = "sixty.eight@gmail.com"` and `mobileMoneyNumber = "+237686123456"`. Assert `HttpStatus.OK`, then reload the payment method as `create()` does (`paymentMethodService.findByParty(party).first()`) and assert `"+237686123456"` as its number and `PaymentMethodStatus.PENDING_VERIFICATION` as its status. Check that the e-mail and number are not already in `db/test/agent/CreateAgentEndpoint.sql`.

- [ ] **Step 2: Run the tests and confirm they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest='MoMoGatewayMtnTest,MoMoGatewayProviderTest,CreateAgentEndpointTest'`
Expected: FAIL. `get phone number prefixes` fails on the list, `MTN numbers resolve…` fails on `+237685123456`, and the endpoint test gets `400` with `PAYMENT_METHOD_NUMBER_NOT_VALID`.

- [ ] **Step 3: Implement the change**

Replace the `"CM"` list of `MoMoGatewayMtn.getPhoneNumberPrefixes` with the seven values from *Global Constraints*, in that order. Add the KDoc to `MoMoGateway.getPhoneNumberPrefixes` described under DOC-2.

- [ ] **Step 4: Run the tests and confirm they pass**

Run: the command from Step 2.
Expected: PASS. The existing `invalid method payment number` test still answers `400 PAYMENT_METHOD_NUMBER_NOT_VALID`.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/agent/server/endpoint/CreateAgentEndpointTest.kt
git commit -m "fix(server): accept the MTN 685-689 Mobile Money prefixes" -m "Refs #453"
```

### Task 2: Guard that no two Mobile Money prefixes overlap

**Files:**
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayPrefixesTest.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayProvider.kt` (KDoc only)

**Interfaces:**
- Consumes: `MoMoGateway.getPhoneNumberPrefixes(countryCode)` from Task 1.
- Produces: the guard that #451 extends by adding its Orange gateway to `gateways`.

- [ ] **Step 1: Write the guard test**

`MoMoGatewayPrefixesTest` holds `gateways = listOf<MoMoGateway>(MoMoGatewayMtn(mock()))` (the same gateways as `MoMoGatewayProvider.all()`) and `countries = listOf("CM")`. It has one test, `no prefix starts with another prefix of any gateway`. For each country, it collects every `(gateway class simple name, prefix)` pair across all gateways. For every two distinct pairs `a` and `b`, it fails with `assertFalse(b.prefix.startsWith(a.prefix), "<a> overlaps <b>")`. Comparing the pairs, not the bare strings, catches the same prefix listed twice too.

- [ ] **Step 2: Check that the guard fails on an overlap**

Temporarily add `"237680"` to the MTN `"CM"` list and run `mvn test -Dtest=MoMoGatewayPrefixesTest`. Expected: FAIL with `MoMoGatewayMtn:23768 overlaps MoMoGatewayMtn:237680`. Revert the temporary entry and report the check in the PR (TDD-1).

- [ ] **Step 3: Document the guard**

Add a KDoc to `MoMoGatewayProvider` saying that `getByPhoneNumber` returns the first gateway with a matching prefix, so prefixes must not overlap, and that every gateway added to `all()` must be added to `MoMoGatewayPrefixesTest`.

- [ ] **Step 4: Run the module's verification**

Run: `cd modules/ndopify-server && mvn verify` (needs local MySQL).
Expected: BUILD SUCCESS, with ktlint, all tests and the JaCoCo gate green.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayPrefixesTest.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/momo/MoMoGatewayProvider.kt
git commit -m "test(server): guard Mobile Money prefixes against overlap" -m "Refs #453"
```
