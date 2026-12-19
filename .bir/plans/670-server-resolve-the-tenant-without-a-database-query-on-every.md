# Resolve the Tenant Without a Database Query on Every Call Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Serve a tenant's reference row from memory after its first read in the process, so a request resolves its
tenant without a `T_TENANT` query, while an unknown or an already-disabled tenant is still refused with today's 400.

**Architecture:** `refdata/server/service/TenantService` keeps a `ConcurrentHashMap` of tenant id → cached row with an
expiry (`ndopify.tenant.cache.ttl`, default `1d`). `findByIdOrNull` answers from the entry and reads the repository only
on a miss or after the TTL; `findById` goes through it; `search` stays uncached. `TenantContextFilter`, the mailets, the
services and the jobs keep calling `TenantService` and change nowhere. Tenant rows are read-only reference data (no
write endpoint), so the TTL is only a safety valve: no eviction, event or invalidation ships.

**Tech Stack:** Kotlin, Spring Boot 4 (Spring MVC, Spring Data JPA, `@ConfigurationProperties`), Maven, `kotlin.test`,
mockito-kotlin.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/670 — the enriched story body is the design of record (AC-1 …
AC-8). It records the product owner's decision of 2026-12-12: tenant records are read-only for this slice, so the cache
may hold them for the process lifetime and no invalidation is built.

## Global Constraints

- **SOC-1** — the tenant's reference data and its cache are one concern and live in `TenantService`; the filter, the
  mailets and the services keep calling the service and own no caching code.
- **DRY-1** — one lookup path and one TTL setting. No per-caller cache, no second copy of the expiry rule, no second
  configuration key.
- **KISS-1** — no new dependency and no cache framework. The repository's `spring-boot-starter-cache` is enabled but has
  no TTL provider wired (`ConcurrentMapCacheManager`, no eviction), so wiring Spring Cache would mean adding Caffeine for
  one map; a `ConcurrentHashMap` plus an expiry is the smallest thing that passes the tests.
- **KISS-5** — follow the module's existing TTL-cache pattern, a `Clock` plus an `expiresAt` field, as
  [`SesEmailVerifierHealthIndicator`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/verification/SesEmailVerifierHealthIndicator.kt)
  does, not Spring Cache.
- **TDD-1, TDD-2, TDD-3** — the failing tests come first, use `kotlin.test` and mockito-kotlin, and pin the repository
  call count and the expiry boundary through `TenantService`'s public methods only.
- **DOC-2, DOC-3** — the service and its properties class document why a tenant is cached, that a miss is not cached and
  that the TTL is the safety valve; the YAML comments say why the `qa` profile disables it. Nothing goes in `AGENTS.md`.
- **YAGNI-1, YAGNI-2, YAGNI-6** — no invalidation, eviction, warm-up, negative cache or `search` caching; the story is
  the scope contract.
- **API-3, API-5** — no endpoint, DTO, response field, error code, migration or release changes; the server is one
  module, so nothing is versioned across a boundary.
- **TEN-1, TEN-7** — `TenantEntity` is global reference data (no `@TenantId`, documented as such in the module
  instructions). The entry is keyed by the id `TenantContextFilter` resolved and never by a request field; the filter
  still sets `TenantContext` from the verified token before the endpoint runs.
- **TRUST-4, AUTH-5** — the tenant id still comes from the verified JWT on every authenticated request (the header only
  on the public surfaces), so no grant is cached. AUTH-5 is not engaged: no role, membership or permission is cached,
  only the tenant's reference row; the story's read-only product decision fixes the `active` flag's bound.
- **PRIV-2, PRIV-13** — the entry holds tenant reference data only, no personal data, and nothing is logged.
- **OPS-19** — the new `ndopify.tenant.cache.ttl` has a documented default (`1d` in `TenantCacheProperties` and
  `application.yml`) and a documented disable (`0s`).
- **BIND-1** — every mechanism this plan uses exists in the repository (`Clock` bean, `@ConfigurationProperties`,
  `ConcurrentHashMap`, a test-only `qa` profile); invent none.

## Review Focus

- **The `qa` profile's cache disabled.** The suite shares one Spring context: a cached row outliving its fixture serves
  a stale name, URL or format, or a tenant its `clean.sql` deleted. Pinned by `application-qa.yml`'s `ttl: 0s` and
  `TenantServiceTest`'s zero-TTL case; a missing override is the likely miss.
- **A cached miss.** Negative caching would refuse a newly provisioned tenant for the whole TTL. Pinned by
  `findByIdOrNull - a miss is not cached`.
- **The expiry boundary and the clock.** The entry must expire at exactly `read + ttl` (exclusive `isBefore`) and read
  the injected `Clock`, never `Instant.now()`; a boundary off by one or a real clock makes the test flaky. Pinned by
  `findByIdOrNull - a read at the ttl reads the row again`.
- **A second read path.** `findById` calling the repository (or a cached copy of the lookup) would leave the mailets
  uncached while the filter is cached; `findById` must go through `findByIdOrNull`. Pinned by
  `findById - answers from the row findByIdOrNull cached` and Task 2's grep.
- **Keying by anything but the resolved id.** A wrong key, or an entry shared across ids, would serve one tenant's brand
  to another tenant's request — the multi-tenancy line. Pinned by `findByIdOrNull - each id keeps its own row`.
- **A partly loaded cached row.** `TenantEntity` must stay flat and read-only: a detached instance with a lazy
  association fails on the next read. The diff adds no association and no writer; the KDoc says the row is stored whole.
- **An invalidation path sneaking in.** No event, eviction, endpoint or warm-up belongs in this change (YAGNI-2); the
  story's product decision is that a runtime tenant change is unsupported. Pinned by the Task 2 diff scope.

---

## File Structure

Created:

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantCacheProperties.kt` — the
  `ndopify.tenant.cache` configuration and its documented default.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantServiceTest.kt` — the cache's
  behaviour: one read per TTL, a miss never cached, the expiry boundary, per-id entries, `findById` sharing the entry.

Modified:

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantService.kt` — the cache and
  the `Clock`/properties dependencies.
- `modules/ndopify-server/src/main/resources/application.yml` — the `ndopify.tenant.cache.ttl` default (`1d`).
- `modules/ndopify-server/src/test/resources/application-qa.yml` — `ttl: 0s`, the test-only disable.

---

### Task 1: Serve a tenant read from memory after the first one (TDD)

**Files:**
- Create: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantCacheProperties.kt`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantService.kt`
- Modify: `modules/ndopify-server/src/main/resources/application.yml`
- Modify: `modules/ndopify-server/src/test/resources/application-qa.yml`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantServiceTest.kt`

**Interfaces:**
- Consumes: `TenantRepository.findById(id: Long): Optional<TenantEntity>`, `TenantRepository.findAll()`,
  `TenantRepository.findByActive(active: Boolean)`, the `Clock` bean (`ClockConfiguration`).
- Produces:
  - `@ConfigurationProperties("ndopify.tenant.cache") data class TenantCacheProperties(val ttl: Duration = Duration.ofDays(1))`
  - `@Service @EnableConfigurationProperties(TenantCacheProperties::class) class TenantService(dao: TenantRepository, clock: Clock, properties: TenantCacheProperties)`
  - `fun findById(id: Long): TenantEntity` (unchanged signature; cached), `fun findByIdOrNull(id: Long): TenantEntity?`
    (cached), `fun search(status: Boolean?): List<TenantEntity>` (unchanged, uncached).

- [ ] **Step 1: Write the failing test**

Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantServiceTest.kt`:

```kotlin
package com.wutsi.ndopify.refdata.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.refdata.server.dao.TenantRepository
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import org.junit.jupiter.api.BeforeEach
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * The tenant cache: a row read once is served from memory until its TTL expires; a missing id is never cached.
 */
class TenantServiceTest {
    private val dao = mock<TenantRepository>()
    private val clock = mock<Clock>()
    private val tenant = TenantEntity(id = 1L, name = "Wutsi", active = true)

    private var now = Instant.parse("2026-12-12T09:00:00Z")

    @BeforeEach
    fun setUp() {
        doReturn(now).whenever(clock).instant()
    }

    private fun service(ttl: Duration = ONE_DAY) = TenantService(dao, clock, TenantCacheProperties(ttl))

    private fun advance(duration: Duration) {
        now = now.plus(duration)
        doReturn(now).whenever(clock).instant()
    }

    @Test
    fun `findByIdOrNull - a second read within the ttl serves the row from memory`() {
        doReturn(Optional.of(tenant)).whenever(dao).findById(1L)
        val service = service()

        assertEquals(tenant, service.findByIdOrNull(1L))
        assertEquals(tenant, service.findByIdOrNull(1L))

        verify(dao, times(1)).findById(1L)
    }

    @Test
    fun `findByIdOrNull - a read at the ttl reads the row again`() {
        val updated = TenantEntity(id = 1L, name = "Wutsi SA", active = true)
        doReturn(Optional.of(tenant)).doReturn(Optional.of(updated)).whenever(dao).findById(1L)
        val service = service()

        assertEquals(tenant, service.findByIdOrNull(1L))
        advance(ONE_DAY)

        assertEquals(updated, service.findByIdOrNull(1L))
        verify(dao, times(2)).findById(1L)
    }

    @Test
    fun `findByIdOrNull - a miss is not cached`() {
        doReturn(Optional.empty<TenantEntity>()).whenever(dao).findById(999L)
        val service = service()

        assertNull(service.findByIdOrNull(999L))
        assertNull(service.findByIdOrNull(999L))

        verify(dao, times(2)).findById(999L)
    }

    @Test
    fun `findByIdOrNull - each id keeps its own row`() {
        val other = TenantEntity(id = 2L, name = "Other", active = true)
        doReturn(Optional.of(tenant)).whenever(dao).findById(1L)
        doReturn(Optional.of(other)).whenever(dao).findById(2L)
        val service = service()

        assertEquals(tenant, service.findByIdOrNull(1L))
        assertEquals(other, service.findByIdOrNull(2L))
        assertEquals(tenant, service.findByIdOrNull(1L))
        assertEquals(other, service.findByIdOrNull(2L))

        verify(dao, times(1)).findById(1L)
        verify(dao, times(1)).findById(2L)
    }

    @Test
    fun `findById - answers from the row findByIdOrNull cached`() {
        doReturn(Optional.of(tenant)).whenever(dao).findById(1L)
        val service = service()

        service.findByIdOrNull(1L)

        assertEquals(tenant, service.findById(1L))
        verify(dao, times(1)).findById(1L)
    }

    @Test
    fun `findById - throws TENANT_NOT_FOUND when the row disappeared after the ttl`() {
        doReturn(Optional.of(tenant)).doReturn(Optional.empty<TenantEntity>()).whenever(dao).findById(1L)
        val service = service()
        service.findByIdOrNull(1L)
        advance(ONE_DAY)

        val ex = assertFailsWith<NotFoundException> { service.findById(1L) }

        assertEquals(ErrorCode.TENANT_NOT_FOUND, ex.error.code)
        verify(dao, times(2)).findById(1L)
    }

    @Test
    fun `findByIdOrNull - a ttl of zero reads the row on every call`() {
        doReturn(Optional.of(tenant)).whenever(dao).findById(1L)
        val service = service(Duration.ZERO)

        service.findByIdOrNull(1L)
        service.findByIdOrNull(1L)

        verify(dao, times(2)).findById(1L)
    }

    private companion object {
        val ONE_DAY: Duration = Duration.ofDays(1)
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

```bash
mvn -Pfast -pl modules/ndopify-server -am test -Dtest='TenantServiceTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD FAILURE` with `Unresolved reference: TenantCacheProperties` (the cache and its constructor parameters do
not exist yet).

- [ ] **Step 3: Create the properties class**

Create `TenantCacheProperties.kt`:

```kotlin
package com.wutsi.ndopify.refdata.server.service

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * `ndopify.tenant.cache`: how long a tenant row read once is served from memory. Tenant records are reference data with
 * no write endpoint, so this is a safety valve, not an invalidation guarantee: [ttl] is the most a changed row can stay
 * stale. `0s` disables the cache — the `qa` profile uses it so no row outlives a test fixture.
 */
@ConfigurationProperties("ndopify.tenant.cache")
data class TenantCacheProperties(
    val ttl: Duration = Duration.ofDays(1),
)
```

- [ ] **Step 4: Rewrite `TenantService` with the cache**

Replace the file with:

```kotlin
package com.wutsi.ndopify.refdata.server.service

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.refdata.server.dao.TenantRepository
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * A tenant's reference data. Tenants are global, write-less rows, so a row read once is served from memory until
 * [TenantCacheProperties.ttl] expires: the request filter, the mailets, the services and the jobs all resolve a tenant
 * through here, and a page that makes many calls reads `T_TENANT` at most once per TTL. A missing id is not cached, so
 * a tenant provisioned after a miss resolves on its next read; [search] always reads, as it lists rather than resolves.
 */
@Service
@EnableConfigurationProperties(TenantCacheProperties::class)
class TenantService(
    private val dao: TenantRepository,
    private val clock: Clock,
    private val properties: TenantCacheProperties,
) {
    /** A tenant row and the instant its entry stops being served; the detached row is shared read-only across threads. */
    private data class CachedTenant(val tenant: TenantEntity, val expiresAt: Instant)

    private val tenants = ConcurrentHashMap<Long, CachedTenant>()

    fun findById(id: Long): TenantEntity {
        return findByIdOrNull(id)
            ?: throw NotFoundException(Error(ErrorCode.TENANT_NOT_FOUND))
    }

    fun findByIdOrNull(id: Long): TenantEntity? {
        val now = clock.instant()
        tenants[id]?.let { cached ->
            if (now.isBefore(cached.expiresAt)) {
                return cached.tenant
            }
            tenants.remove(id, cached)
        }

        val tenant = dao.findById(id).orElse(null) ?: return null
        tenants[id] = CachedTenant(tenant, now.plus(properties.ttl))
        return tenant
    }

    fun search(status: Boolean?): List<TenantEntity> {
        return if (status == null) {
            dao.findAll().toList()
        } else {
            dao.findByActive(status)
        }
    }
}
```

- [ ] **Step 5: Add the configuration key and the test-only disable**

In `modules/ndopify-server/src/main/resources/application.yml`, under `ndopify:`, after the `endpoints:` block, add:

```yaml
    tenant:
        cache:
            ttl: 1d                        # Tenant rows are read-only reference data: the TTL is only a safety valve (the qa profile disables it)
```

In `modules/ndopify-server/src/test/resources/application-qa.yml`, under `ndopify:`, after the `database:` block, add:

```yaml
    tenant:
        cache:
            ttl: 0s # Disabled: the suite shares one Spring context, so no cached tenant may outlive its fixture
```

- [ ] **Step 6: Run the tests to verify they pass**

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='TenantServiceTest,TenantContextFilterTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS` — 7 `TenantServiceTest` cases and `TenantContextFilterTest` unchanged, including
`unknown tenant is a bad request` and `inactive tenant is a bad request` (AC-4).

- [ ] **Step 7: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantService.kt \
  modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/refdata/server/service/TenantCacheProperties.kt \
  modules/ndopify-server/src/main/resources/application.yml \
  modules/ndopify-server/src/test/resources/application-qa.yml \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/service/TenantServiceTest.kt
git commit -m "perf(server): serve a tenant read from memory after the first" -m "Refs #670"
```

---

### Task 2: Verify the whole change

**Files:** none.

- [ ] **Step 1: Prove the repository has one injection point**

```bash
grep -rn "TenantRepository" modules/ndopify-server/src/main/kotlin | grep -v "refdata/server/dao/TenantRepository.kt"
```

Expected: only `refdata/server/service/TenantService.kt` (its import and constructor). Every tenant read shares the cache
(AC-2); any other match means a caller bypasses it.

- [ ] **Step 2: Run the server's full verification**

`ndopify-server` endpoint tests need the local MySQL (root, no password) and SMTP on `localhost:1025`.

```bash
mvn -pl modules/ndopify-server -am verify
```

Expected: `BUILD SUCCESS` — ktlint, every test (the endpoint suite runs with the `qa` profile's `ttl: 0s`) and the JaCoCo
coverage gate.

- [ ] **Step 3: Report the diff scope**

```bash
git diff --stat origin/main
git status --porcelain
```

Expected: only the five files of Task 1 under `modules/ndopify-server/`; no `ndopify-dto`, endpoint, migration, other
module or `AGENTS.md` change (AC-8), and a clean tree.
