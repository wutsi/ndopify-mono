# Linked Entities Print and Compare Safely Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give the five server entities that own a back-reference — a contract and its parties, a KYC case and its verifications and images — an identity that prints and compares by class and id only, so a loaded entity is safe to log and to compare.

**Architecture:** The entities stay immutable Kotlin `data class`es with their JPA mappings and their generated `copy()`/`componentN()`. Each of the five classes explicitly overrides `toString()`, `equals()` and `hashCode()`: the printed form is the literal `"<ClassSimpleName>(id=<id>)"`, equality is same-class-same-non-null-id, and the hash is the id's (an identity hash when the id is null). `KycVerificationEntity`'s id is nullable, so a transient verification matches only itself. Nothing else in the server changes.

**Tech Stack:** Kotlin, Spring Boot, Hibernate/JPA, Maven, `kotlin.test`, Spring `@Transactional` integration tests with the existing `@Sql` fixtures.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/679 — the enriched story body is the design of record.

## Global Constraints

- **SOC-1, SOC-4** — each entity owns one concern: its own identity. The change is confined to the five entity files and their tests; no other domain file moves.
- **DRY-2** — the five overrides share a shape, not a body of knowledge that changes for one reason. Do not extract a base class, interface or helper; each class names itself.
- **KISS-1, KISS-5** — no new abstraction, dependency or configuration; keep the `data class` declaration and the existing JPA mapping exactly as they are.
- **YAGNI-1, YAGNI-2** — only these five entities change. No log statement, field, endpoint, refactor or "while we're here" sweep rides along.
- **TDD-1, TDD-4** — the regression tests come first and are seen to fail before the override exists; report the red → green sequence in the PR.
- **TDD-2, TDD-3** — assert the observable output and equality with `kotlin.test`; use the existing endpoint fixtures; do not test a private detail.
- **DOC-2** — each class's KDoc states the non-obvious identity rule (why not the generated one, and the nullable-id case).
- **PRIV-13** — no signature salt, hash, IP address or user agent may appear in any printed entity.
- **API-2, API-3** — the entities are not wire types; no DTO, mapping output, endpoint, error code, migration or configuration changes.
- **BIND-1** — every mechanism this plan uses already exists in the repository; invent none.

## Review Focus

- **The loaded-graph test builds no cycle.** Two immutable instances cannot point at each other through their constructors, so a fabricated graph passes even with the generated `toString`. The test must load the entity from the database inside one transaction and touch its collection; Task 1 Step 3 and Task 2 Step 3 prove it fails (with a `StackOverflowError`) before the override.
- **The lazy collection is read outside its session.** Without `@Transactional` the loaded test dies with `LazyInitializationException` before it reaches the assertion, or resolves the back-reference to a different instance and proves nothing. Both loaded tests carry `@Transactional`.
- **A proxy prints its generated class name.** `javaClass.simpleName` on a Hibernate proxy prints `ContractEntity$HibernateProxy…`; the format is a literal string per entity, and the loaded tests also print the back-reference (`party.contract`, `verification.case`, `image.kycCase`).
- **`KycVerificationEntity` has a nullable id.** An unguarded `id == other.id` makes every transient verification equal to every other; the class requires a non-null id to match (and is equal to itself), pinned by `KycCaseEntityTest`.
- **The signature evidence survives in another field.** The printed string is asserted exactly, not only "not empty", and the salt, hash, IP address and user agent are each asserted absent from the contract graph.
- **The sweep widens.** A repository-wide `git status` in Task 3 must show only the five entity files and the four test files.

---

### Task 1: Contract and contract party identity

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/domain/ContractEntity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/domain/ContractPartyEntity.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/domain/ContractEntityTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/endpoint/GetContractEndpointTest.kt`

**Interfaces:**
- Consumes: `ContractRepository.findById(id: String): Optional<ContractEntity>` and the `c-1` fixture of `GetContractEndpoint.sql` (two parties, `cp-1` carrying the signature salt, hash, IP address and user agent).
- Produces: `ContractEntity.toString() == "ContractEntity(id=<id>)"`, `ContractPartyEntity.toString() == "ContractPartyEntity(id=<id>)"`; both compare equal only to their own class with the same id and hash that id; `copy()` and `componentN()` are unchanged.

- [ ] **Step 1: Write the failing unit test**

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/domain/ContractEntityTest.kt`:

```kotlin
package com.wutsi.ndopify.contract.server.domain

import com.wutsi.ndopify.contract.dto.ContractStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ContractEntityTest {
    @Test
    fun `equals and hashCode use the id only`() {
        val contract = ContractEntity(id = "c-1", number = "MNDT-2024-000001")
        assertEquals(contract, contract.copy(number = "MNDT-2024-000002"))
        assertEquals(contract.hashCode(), contract.copy(number = "MNDT-2024-000002").hashCode())
        assertNotEquals(contract, contract.copy(id = "c-2"))

        val party = ContractPartyEntity(id = "cp-1", legalName = "Ray Sponsible")
        assertEquals(party, party.copy(legalName = "John Smith"))
        assertEquals(party.hashCode(), party.copy(legalName = "John Smith").hashCode())
        assertNotEquals(party, party.copy(id = "cp-2"))
        assertNotEquals(party, contract)
    }

    @Test
    fun `copy keeps the id and the fields it did not change`() {
        val contract = ContractEntity(id = "c-1", number = "MNDT-2024-000001", durationMonths = 6)

        val copy = contract.copy(status = ContractStatus.SIGNED)

        assertEquals("c-1", copy.id)
        assertEquals("MNDT-2024-000001", copy.number)
        assertEquals(6, copy.durationMonths)
        assertEquals(ContractStatus.SIGNED, copy.status)
    }
}
```

- [ ] **Step 2: Add the failing loaded-graph test**

In `GetContractEndpointTest.kt`, add the two imports:

```kotlin
import com.wutsi.ndopify.contract.server.dao.ContractRepository
import org.springframework.transaction.annotation.Transactional
```

Add the repository beside `tokenService`:

```kotlin
    @Autowired
    private lateinit var dao: ContractRepository
```

Add the test method:

```kotlin
    @Test
    @Transactional
    fun `a loaded contract with its parties prints the class and id only`() {
        val contract = dao.findById("c-1").get()
        assertEquals(2, contract.contractParties.size) // Loads the parties in this transaction: the graph is cyclic

        assertEquals("ContractEntity(id=c-1)", contract.toString())
        assertEquals(
            listOf("ContractPartyEntity(id=cp-1)", "ContractPartyEntity(id=cp-2)"),
            contract.contractParties.map { party -> party.toString() }.sorted(),
        )
        contract.contractParties.forEach { party ->
            assertEquals("ContractEntity(id=c-1)", party.contract.toString())
        }

        val printed = contract.toString() + contract.contractParties.joinToString { party -> party.toString() }
        assertFalse(printed.contains(SIGNATURE_SALT))
        assertFalse(printed.contains(SIGNATURE_HASH))
        assertFalse(printed.contains("10.0.0.1"))
        assertFalse(printed.contains("Mozilla/5.0"))
    }
```

- [ ] **Step 3: Run the tests to verify they fail**

`ndopify-server` endpoint tests need the local MySQL (root, no password) and SMTP on `localhost:1025`.

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='ContractEntityTest,GetContractEndpointTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD FAILURE`. `ContractEntityTest` fails its same-id assertions — `contract` and `party` copies differ by a field yet are expected equal, and their `hashCode`s differ (the generated members read every field). `GetContractEndpointTest` fails its new method with `StackOverflowError` when `contract.toString()` follows `contractParties` back into the same instance. A `LazyInitializationException` instead means the method lost its `@Transactional`.

- [ ] **Step 4: Implement the identity on `ContractEntity`**

Add the class KDoc above `@Entity`:

```kotlin
/**
 * A contract. Prints and compares by `id` only, so a loaded contract can be logged or compared without following
 * [contractParties] back into itself and a party's signature evidence is never printed.
 */
```

Add the three overrides after the `successCommissionRate` property, inside the class body:

```kotlin
    override fun toString(): String = "ContractEntity(id=$id)"

    override fun equals(other: Any?): Boolean = other is ContractEntity && other.id == id

    override fun hashCode(): Int = id.hashCode()
```

- [ ] **Step 5: Implement the identity on `ContractPartyEntity`**

Add the class KDoc above `@Entity`:

```kotlin
/**
 * A contract's party. Prints and compares by `id` only, so its signature salt, hash, IP address and user agent never
 * reach a log, and a loaded contract can print it without recursing through [contract].
 */
```

Add the three overrides at the end of the class body:

```kotlin
    override fun toString(): String = "ContractPartyEntity(id=$id)"

    override fun equals(other: Any?): Boolean = other is ContractPartyEntity && other.id == id

    override fun hashCode(): Int = id.hashCode()
```

- [ ] **Step 6: Run the tests to verify they pass**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='ContractEntityTest,GetContractEndpointTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`, with `a loaded contract with its parties prints the class and id only` passing and no test deleted or weakened.

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/domain/ContractEntity.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/contract/server/domain/ContractPartyEntity.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/domain/ContractEntityTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/contract/server/endpoint/GetContractEndpointTest.kt
git commit -m "refactor(server): compare contract entities by id" -m "Refs #679"
```

### Task 2: KYC case, verification and image identity

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/domain/KycCaseEntity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/domain/KycVerificationEntity.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/domain/KycImageEntity.kt`
- Create: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/domain/KycCaseEntityTest.kt`
- Modify: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/GetKycCaseEndpointTest.kt`

**Interfaces:**
- Consumes: `KycCaseRepository.findById(id: String): Optional<KycCaseEntity>` and the `kyc-case-100` fixture of `GetKycCaseEndpoint.sql` (two verifications and three images).
- Produces: `KycCaseEntity.toString() == "KycCaseEntity(id=<id>)"`, `KycVerificationEntity.toString() == "KycVerificationEntity(id=<id>)"`, `KycImageEntity.toString() == "KycImageEntity(id=<id>)"`; each compares equal only to its own class with the same id and hashes that id. A `KycVerificationEntity` with a null id is equal only to itself.

- [ ] **Step 1: Write the failing unit test**

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/domain/KycCaseEntityTest.kt`:

```kotlin
package com.wutsi.ndopify.party.server.domain

import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class KycCaseEntityTest {
    @Test
    fun `equals and hashCode use the id only`() {
        val case = KycCaseEntity(id = "kyc-case-1", score = 10)
        assertEquals(case, case.copy(score = 20))
        assertEquals(case.hashCode(), case.copy(score = 20).hashCode())
        assertNotEquals(case, case.copy(id = "kyc-case-2"))

        val verification = KycVerificationEntity(id = "verification-1", score = 10)
        assertEquals(verification, verification.copy(score = 20))
        assertEquals(verification.hashCode(), verification.copy(score = 20).hashCode())
        assertNotEquals(verification, verification.copy(id = "verification-2"))

        val image = KycImageEntity(id = "kyc-image-1", path = "kyc/1.png")
        assertEquals(image, image.copy(path = "kyc/2.png"))
        assertEquals(image.hashCode(), image.copy(path = "kyc/2.png").hashCode())
        assertNotEquals(image, image.copy(id = "kyc-image-2"))

        assertNotEquals(case, verification)
        assertNotEquals(verification, image)
    }

    @Test
    fun `a transient verification is equal only to itself`() {
        val case = KycCaseEntity(id = "kyc-case-1")
        val now = Date(0)

        assertNotEquals(
            KycVerificationEntity(case = case, createdAt = now, modifiedAt = now),
            KycVerificationEntity(case = case, createdAt = now, modifiedAt = now),
        )
    }

    @Test
    fun `copy keeps the id and the fields it did not change`() {
        val image = KycImageEntity(id = "kyc-image-1", path = "kyc/1.png")

        val copy = image.copy(mimeType = "image/png")

        assertEquals("kyc-image-1", copy.id)
        assertEquals("kyc/1.png", copy.path)
        assertEquals("image/png", copy.mimeType)
    }
}
```

- [ ] **Step 2: Add the failing loaded-graph test**

In `GetKycCaseEndpointTest.kt`, add the three imports:

```kotlin
import com.wutsi.ndopify.party.server.dao.KycCaseRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.transaction.annotation.Transactional
```

Add the repository inside the class:

```kotlin
    @Autowired
    private lateinit var dao: KycCaseRepository
```

Add the test method:

```kotlin
    @Test
    @Transactional
    fun `a loaded case with its verifications and images prints the class and id only`() {
        val case = dao.findById("kyc-case-100").get()
        assertEquals(2, case.verifications.size) // Loads both collections in this transaction: the graph is cyclic
        assertEquals(3, case.images.size)

        assertEquals("KycCaseEntity(id=kyc-case-100)", case.toString())
        assertEquals(
            listOf("KycVerificationEntity(id=verification-100)", "KycVerificationEntity(id=verification-200)"),
            case.verifications.map { verification -> verification.toString() }.sorted(),
        )
        assertEquals(
            listOf(
                "KycImageEntity(id=kyc-image-100-back)",
                "KycImageEntity(id=kyc-image-100-front)",
                "KycImageEntity(id=kyc-image-100-selfie)",
            ),
            case.images.map { image -> image.toString() }.sorted(),
        )
        case.verifications.forEach { verification ->
            assertEquals("KycCaseEntity(id=kyc-case-100)", verification.case.toString())
        }
        case.images.forEach { image ->
            assertEquals("KycCaseEntity(id=kyc-case-100)", image.kycCase.toString())
        }
    }
```

- [ ] **Step 3: Run the tests to verify they fail**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='KycCaseEntityTest,GetKycCaseEndpointTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD FAILURE`. `KycCaseEntityTest` fails its same-id assertions — each `case`, `verification` and `image` copy differs by a field yet is expected equal, and the hashes differ; the two transient verifications built with the same case and dates are also field-equal, so `assertNotEquals` fails. `GetKycCaseEndpointTest` fails its new method with `StackOverflowError` when `case.toString()` follows `verifications`/`images` back into the same instance.

- [ ] **Step 4: Implement the identity on `KycCaseEntity`**

Add the class KDoc above `@Entity`:

```kotlin
/**
 * A KYC case. Prints and compares by `id` only, so a loaded case can be logged or compared without following
 * [verifications] or [images] back into itself.
 */
```

Add the three overrides at the end of the class body:

```kotlin
    override fun toString(): String = "KycCaseEntity(id=$id)"

    override fun equals(other: Any?): Boolean = other is KycCaseEntity && other.id == id

    override fun hashCode(): Int = id.hashCode()
```

- [ ] **Step 5: Implement the identity on `KycVerificationEntity`**

Add the class KDoc above `@Entity`:

```kotlin
/**
 * A KYC verification. Prints and compares by `id` only, so a loaded case can print it without recursing through
 * [case]. Its id is nullable: a transient verification is equal only to itself.
 */
```

Add the three overrides at the end of the class body:

```kotlin
    override fun toString(): String = "KycVerificationEntity(id=$id)"

    override fun equals(other: Any?): Boolean =
        this === other || (other is KycVerificationEntity && id != null && id == other.id)

    override fun hashCode(): Int = id?.hashCode() ?: System.identityHashCode(this)
```

- [ ] **Step 6: Implement the identity on `KycImageEntity`**

Add the class KDoc above `@Entity`:

```kotlin
/**
 * A KYC image. Prints and compares by `id` only, so a loaded case can print it without recursing through [kycCase].
 */
```

Add the three overrides at the end of the class body:

```kotlin
    override fun toString(): String = "KycImageEntity(id=$id)"

    override fun equals(other: Any?): Boolean = other is KycImageEntity && other.id == id

    override fun hashCode(): Int = id.hashCode()
```

- [ ] **Step 7: Run the tests to verify they pass**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='KycCaseEntityTest,GetKycCaseEndpointTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`, with `a loaded case with its verifications and images prints the class and id only` passing and no test deleted or weakened.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/domain/KycCaseEntity.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/domain/KycVerificationEntity.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/party/server/domain/KycImageEntity.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/server/domain/KycCaseEntityTest.kt \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/party/endpoint/GetKycCaseEndpointTest.kt
git commit -m "refactor(server): compare KYC entities by id" -m "Refs #679"
```

### Task 3: Prove the change is confined and the server suite is green

**Files:**
- Verify only: no file changes.

**Interfaces:**
- Consumes: the identity methods produced by Tasks 1 and 2.
- Produces: the evidence that no other entity, module, DTO or configuration changed and that the full server verification passes.

- [ ] **Step 1: Prove only the expected files changed**

```bash
git status --porcelain
git diff --name-only origin/main...HEAD
```

Expected: exactly nine paths, all under `modules/ndopify-server/`: the five domain entity files, `ContractEntityTest.kt`, `KycCaseEntityTest.kt`, `GetContractEndpointTest.kt` and `GetKycCaseEndpointTest.kt`. No other entity, no `ndopify-dto`, no web module, no `AGENTS.md` and no migration.

- [ ] **Step 2: Prove no other entity gained an identity override**

```bash
grep -rln "override fun hashCode" modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/*/server/domain
```

Expected: only `contract/server/domain/ContractEntity.kt`, `contract/server/domain/ContractPartyEntity.kt`, `party/server/domain/KycCaseEntity.kt`, `party/server/domain/KycVerificationEntity.kt` and `party/server/domain/KycImageEntity.kt`.

- [ ] **Step 3: Run the full server verification**

```bash
mvn -pl modules/ndopify-server -am verify
```

Expected: `BUILD SUCCESS` — ktlint, every server test (the two loaded-graph tests and the two unit tests included) and the JaCoCo gate pass.
