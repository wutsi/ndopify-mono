# Location Lookups Cached and Indexed Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Stop the three web apps re-reading global location reference data on every page render, and make the server's city type-ahead search use an index instead of scanning every imported location — with identical names, results and order.

**Architecture:** A `LocationCache` in `ndopify-web-core` (the shared home for the three apps' infrastructure) keeps an in-memory, TTL-bounded map of `Location` by id. Each app's `NdLocationClient` asks the cache first and calls the server only for the ids it cannot answer. On the server, a new migration adds a functional composite index whose expressions match the unchanged `UPPER(country) = ?`, `type IN (?)` and `UPPER(ascii_name) LIKE ?` predicates, so the query is narrowed to one country, its types and the name prefix.

**Tech Stack:** Kotlin, Spring Boot (Spring MVC, Spring Data JPA, Hibernate multi-tenancy), Maven, `kotlin.test`, `mockito-kotlin`, MySQL 8+, Flyway.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/669 — the enriched story body is the design of record.

## Global Constraints

- **SOC-1, SOC-3** — the cache has one concern and lives in `ndopify-web-core`, the module the repository designates for the three web apps' shared infrastructure; the per-app `NdLocationClient` stays in its app.
- **DRY-1** — the TTL and the miss-only logic exist once, in `LocationCache`; the three clients delegate to it and never re-implement it.
- **KISS-1, KISS-5** — no new dependency, no cache framework, no configuration key; follow the existing `@Service` + `@Import` client pattern and the existing client test style.
- **YAGNI-1, YAGNI-2** — no negative cache, no server-side keyword cache, no `get(id)` cache, no eviction policy beyond expiry; delete every import the change makes dead.
- **TDD-2, TDD-7** — tests assert observable behaviour (the loader is called only for the missing ids; an expired entry is fetched again), never internals.
- **DOC-2, DOC-3** — KDoc on `LocationCache`, `NdLocationClient.locations` / `.search`, and the class stays the home of the behaviour; no feature prose in an `AGENTS.md`.
- **DATA-1, DATA-2, DATA-3** — the index is a new, forward-only Flyway migration in `common/`; it only adds an index, so the previous release and the next one both work during the deploy.
- **API-3** — no DTO, endpoint path, status code or error code changes; `SearchLocationRequest` / `Location` and `GET /v1/locations` are untouched.
- **TEN-7** — locations are global reference data by explicit decision; the cache is not tenant-scoped and adds no tenant predicate.
- **OPS-1** — the loader uses the existing `RestClient.Builder`, whose connect/read timeouts come from `spring.http.clients`; no new outbound client.

## Review Focus

- **The index expression must match the query exactly.** MySQL only uses a functional index whose expression is written identically in the query (`UPPER(country)` and `UPPER(ascii_name)`). The `EXPLAIN` step in Task 1 is the gate: if `possible_keys` does not list `I_LOCATION_search`, the index does not match — raise it, do not weaken the story.
- **A stale name must never live forever.** An entry must expire (`LocationCache.TTL`) and an id the server does not return must not be cached, or a duplicated import/rename never appears (AC-3, AC-4). Pinned by `LocationCacheTest`.
- **Only the missing ids may reach the server.** A bug that forwards the whole id list on every render re-introduces exactly the calls this story removes. Pinned by the request URLs asserted in each client test.
- **The miss logic must not be copied into the three clients.** It lives once in `LocationCache` (DRY-1); a second copy is the most likely regression when the three tasks look alike.
- **The keyword type-ahead stays uncached and unchanged.** Only id lookups use the cache; the `/locations` proxy keeps calling the server for every query and its browser cache is untouched.
- **Concurrency.** Two requests can fetch the same missing id once each; that is acceptable for an idempotent read, but the map must stay a `ConcurrentHashMap`, and the lookup must not lock while the loader runs.

---

## File Structure

- `modules/ndopify-server/src/main/resources/db/migration/common/V41_0__location-search-index.sql` — new functional index on `T_LOCATION`.
- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/endpoint/SearchLocationEndpointTest.kt` — pins the unchanged keyword behaviour and case-insensitivity.
- `modules/ndopify-web-core/src/main/kotlin/com/wutsi/ndopify/web/core/service/LocationCache.kt` — the one TTL cache.
- `modules/ndopify-web-core/src/test/kotlin/com/wutsi/ndopify/web/core/service/LocationCacheTest.kt` — its unit tests.
- `modules/ndopify-partner-central/.../client/ndopify/NdLocationClient.kt` — id lookup through the cache.
- `modules/ndopify-partner-central/.../ui/location/SectorValidator.kt` — call the cached id lookup.
- `modules/ndopify-partner-central/.../config/WebCoreConfiguration.kt` — import the cache bean.
- `modules/ndopify-partner-central/.../client/ndopify/NdLocationClientTest.kt` — wiring and miss-only test.
- `modules/ndopify-web/.../client/ndopify/NdLocationClient.kt`, `.../config/WebCoreConfiguration.kt`, `.../client/ndopify/NdLocationClientTest.kt` — same for the public site.
- `modules/ndopify-esignature/.../client/ndopify/NdLocationClient.kt`, `.../config/WebCoreConfiguration.kt`, `.../client/ndopify/NdLocationClientTest.kt` — same for the e-signature portal.

---

### Task 1: Index the server location search

**Files:**
- Create: `modules/ndopify-server/src/main/resources/db/migration/common/V41_0__location-search-index.sql`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/endpoint/SearchLocationEndpointTest.kt`

**Interfaces:**
- Consumes: `LocationService.search(SearchLocationRequest)` — unchanged, still filtering `UPPER(ascii_name) LIKE ?`, `UPPER(country) = ?` and `type IN (?)`.
- Produces: index `I_LOCATION_search` on `((UPPER(country)), type, (UPPER(ascii_name)))`.

- [ ] **Step 1: Add the regression test that pins the unchanged keyword behaviour**

In [`SearchLocationEndpointTest.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/endpoint/SearchLocationEndpointTest.kt), add this test next to `by keyword`:

```kotlin
    @Test
    fun `by keyword ignores case`() {
        val lowercase = rest.getForEntity("/v1/locations?q=baf", SearchLocationResponse::class.java).body!!.locations
        val uppercase = rest.getForEntity("/v1/locations?q=BAF", SearchLocationResponse::class.java).body!!.locations

        assertEquals(listOf("Bafang", "Bafou", "Bafoussam"), lowercase.map { it.name })
        assertEquals(lowercase.map { it.id }, uppercase.map { it.id })
    }
```

Accent-insensitivity is already pinned by `LocationServiceFindCityTest` (`exact city name matches case and accents`), which calls `LocationService.findCity`, and therefore `search`, with `"YAOUNDÉ"`; it needs no new endpoint test.

- [ ] **Step 2: Run the tests to verify they pass before the index**

The query is unchanged by this task, so both tests already pass; they pin AC-7 against a future regression. `ndopify-server` endpoint tests need the local MySQL (root, no password) and SMTP on `localhost:1025`.

Run:

```bash
mvn -Pfast -pl modules/ndopify-server -am test \
  -Dtest='SearchLocationEndpointTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: `BUILD SUCCESS`; `by keyword ignores case` and `by keyword ignores accents` pass.

- [ ] **Step 3: Add the migration**

Create `modules/ndopify-server/src/main/resources/db/migration/common/V41_0__location-search-index.sql`:

```sql
-- The city type-ahead filters UPPER(ascii_name) LIKE 'PREFIX%', UPPER(country) = ? and type IN (?).
-- A functional index on those exact expressions lets MySQL narrow to one country and its types before matching
-- the name prefix, instead of scanning every imported location of every country.
CREATE INDEX I_LOCATION_search ON T_LOCATION ((UPPER(country)), type, (UPPER(ascii_name)));
```

- [ ] **Step 4: Re-run the tests so Flyway applies the migration**

Run the same command as Step 2. Expected: `BUILD SUCCESS`; the tests still pass with the new index in place.

- [ ] **Step 5: Verify the query's plan uses the index**

After the test run migrated the `qa` database, check the index and the plan:

```bash
mysql -u root ndopify -e "SHOW INDEX FROM T_LOCATION WHERE Key_name = 'I_LOCATION_search'\G"
mysql -u root ndopify -e "EXPLAIN SELECT id FROM T_LOCATION WHERE UPPER(country) = 'CM' AND type IN ('CITY') AND UPPER(ascii_name) LIKE 'BAF%'\G"
```

Expected: the first prints the three key parts; the second lists `I_LOCATION_search` in `possible_keys`. On a table with imported locations the optimizer chooses it as `key` (no `type: ALL` full scan). An empty test table may leave `key` empty while still proving the expressions match through `possible_keys`; record both lines in the PR. If `possible_keys` does not list the index, the expression does not match the query — raise it before continuing.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-server/src/main/resources/db/migration/common/V41_0__location-search-index.sql \
  modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/refdata/server/endpoint/SearchLocationEndpointTest.kt
git commit -m "perf(server): index the location search" -m "Refs #669"
```

---

### Task 2: Add the shared location cache to ndopify-web-core

**Files:**
- Create: `modules/ndopify-web-core/src/main/kotlin/com/wutsi/ndopify/web/core/service/LocationCache.kt`
- Test: `modules/ndopify-web-core/src/test/kotlin/com/wutsi/ndopify/web/core/service/LocationCacheTest.kt`

**Interfaces:**
- Produces: `@Service class LocationCache(private val clock: Clock)` with `val TTL: Duration = Duration.ofHours(1)` and `fun lookup(ids: Collection<Long>, loader: (List<Long>) -> List<Location>): Map<Long, Location>`. Tasks 3–5 inject it.

- [ ] **Step 1: Write the failing tests**

Create `LocationCacheTest.kt`:

```kotlin
package com.wutsi.ndopify.web.core.service

import com.wutsi.ndopify.refdata.dto.Location
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class LocationCacheTest {
    private val clock = MutableClock()
    private val cache = LocationCache(clock)
    private val requested = mutableListOf<List<Long>>()

    private fun load(ids: List<Long>): List<Location> {
        requested.add(ids)
        return ids.map { Location(id = it, name = "L$it") }
    }

    @Test
    fun `a second lookup of the same ids does not fetch`() {
        cache.lookup(listOf(1, 2), ::load)
        val result = cache.lookup(listOf(1, 2), ::load)

        assertEquals(listOf(listOf(1L, 2L)), requested)
        assertEquals(setOf(1L, 2L), result.keys)
    }

    @Test
    fun `only the ids it has never seen are fetched`() {
        cache.lookup(listOf(1, 2), ::load)
        val result = cache.lookup(listOf(2, 3), ::load)

        assertEquals(listOf(listOf(1L, 2L), listOf(3L)), requested)
        assertEquals(mapOf(2L to "L2", 3L to "L3"), result.mapValues { it.value.name })
    }

    @Test
    fun `an expired entry is fetched again`() {
        cache.lookup(listOf(1), ::load)
        clock.now = clock.now.plus(LocationCache.TTL).plusSeconds(1)
        cache.lookup(listOf(1), ::load)

        assertEquals(listOf(listOf(1L), listOf(1L)), requested)
    }

    @Test
    fun `an id the loader does not return is not cached`() {
        val calls = mutableListOf<List<Long>>()
        cache.lookup(listOf(1, 99)) { ids ->
            calls.add(ids)
            listOf(Location(id = 1, name = "L1"))
        }
        cache.lookup(listOf(1, 99)) { ids ->
            calls.add(ids)
            listOf(Location(id = 99, name = "L99"))
        }

        assertEquals(listOf(listOf(1L, 99L), listOf(99L)), calls)
    }

    private class MutableClock(var now: Instant = Instant.parse("2026-01-01T00:00:00Z")) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = now
    }
}
```

JUnit builds a fresh test instance per method, so the class-level `requested` starts empty in each test; the fourth test keeps its own `calls` list to record what its two loaders receive.

- [ ] **Step 2: Run the tests to verify they fail**

Run:

```bash
mvn -Pfast -pl modules/ndopify-web-core -am test \
  -Dtest='LocationCacheTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: compilation failure (`LocationCache` does not exist).

- [ ] **Step 3: Implement `LocationCache`**

Create `LocationCache.kt`:

```kotlin
package com.wutsi.ndopify.web.core.service

import com.wutsi.ndopify.refdata.dto.Location
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/**
 * A TTL-bounded, in-memory cache of the global location reference data (cities, neighbourhoods), by id.
 *
 * A caller passes the ids it needs and the loader that reads the rest; only the ids the cache cannot answer reach
 * the loader, so a page asks the server once per location it has never seen. A location imported or renamed after it
 * was cached is read again once its entry expires. An id the loader does not return is not remembered, so a later
 * call asks again and a newly imported location is never hidden by a negative entry. Locations are global reference
 * data: the cache is not tenant-scoped.
 */
@Service
class LocationCache(
    private val clock: Clock,
) {
    companion object {
        /** How long a cached location is trusted. Matches the `/locations` proxy's browser cache. */
        val TTL: Duration = Duration.ofHours(1)
    }

    private val entries = ConcurrentHashMap<Long, Entry>()

    /**
     * The locations of [ids] the cache still holds, plus the ones [loader] returns for the rest. The result is keyed
     * by id; the loader is called once, with only the missing ids, in the order they were first asked for.
     */
    fun lookup(ids: Collection<Long>, loader: (List<Long>) -> List<Location>): Map<Long, Location> {
        val now = clock.millis()
        val found = HashMap<Long, Location>()
        val missing = ArrayList<Long>()
        for (id in ids.distinct()) {
            val entry = entries[id]
            if (entry != null && entry.expiresAt > now) {
                found[id] = entry.location
            } else {
                if (entry != null) entries.remove(id, entry)
                missing.add(id)
            }
        }
        if (missing.isNotEmpty()) {
            val expiresAt = now + TTL.toMillis()
            for (location in loader(missing)) {
                entries[location.id] = Entry(location, expiresAt)
                found[location.id] = location
            }
        }
        return found
    }

    private data class Entry(val location: Location, val expiresAt: Long)
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run the Step 2 command. Expected: `BUILD SUCCESS`; all four tests pass.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-web-core/src/main/kotlin/com/wutsi/ndopify/web/core/service/LocationCache.kt \
  modules/ndopify-web-core/src/test/kotlin/com/wutsi/ndopify/web/core/service/LocationCacheTest.kt
git commit -m "feat(web-core): cache the location reference data by id" -m "Refs #669"
```

---

### Task 3: Use the cache in Partner Central

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdLocationClient.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/location/SectorValidator.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/WebCoreConfiguration.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdLocationClientTest.kt`

**Interfaces:**
- Consumes: `LocationCache.lookup(ids, loader)` from Task 2.
- Produces: `NdLocationClient.locations(ids: List<Long>): Map<Long, Location>`; `SectorValidator.locations(ids)` delegates to it.

- [ ] **Step 1: Write the failing client test**

In `NdLocationClientTest.kt`, add the cache to `setUp` (import `com.wutsi.ndopify.web.core.service.LocationCache` and `java.time.Clock`):

```kotlin
        client = NdLocationClient("http://localhost:8080", builder, LocationCache(Clock.systemUTC()))
```

Add:

```kotlin
    @Test
    fun `locations reads only the ids it has never seen`() {
        server.expect(requestTo("http://localhost:8080/v1/locations?id=1&id=2&limit=2"))
            .andRespond(
                withSuccess(
                    """{"locations":[{"id":1,"name":"A"},{"id":2,"name":"B"}]}""",
                    MediaType.APPLICATION_JSON,
                ),
            )
        server.expect(requestTo("http://localhost:8080/v1/locations?id=3&limit=1"))
            .andRespond(withSuccess("""{"locations":[{"id":3,"name":"C"}]}""", MediaType.APPLICATION_JSON))

        val first = client.locations(listOf(1, 2))
        val second = client.locations(listOf(2, 3))

        server.verify()
        assertEquals(setOf(1L, 2L), first.keys)
        assertEquals(setOf(2L, 3L), second.keys)
    }
```

- [ ] **Step 2: Run the test to verify it fails**

Run:

```bash
mvn -Pfast -pl modules/ndopify-partner-central -am test \
  -Dtest='NdLocationClientTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: compilation failure (`locations` and the three-argument constructor do not exist).

- [ ] **Step 3: Implement the cached id lookup**

In [`NdLocationClient.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdLocationClient.kt), add the constructor parameter and the method; leave `get` and `search` unchanged:

```kotlin
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.web.core.service.LocationCache
...
class NdLocationClient(
    @Value("\${ndopify.server.api.base-url}") baseUrl: String,
    builder: RestClient.Builder,
    private val cache: LocationCache,
) {
    ...
    /** The locations of [ids], asking the server only for the ids the cache does not hold. */
    fun locations(ids: List<Long>): Map<Long, Location> =
        cache.lookup(ids) { missing ->
            search(SearchLocationRequest(ids = missing, limit = missing.size)).locations
        }
```

In [`SectorValidator.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/location/SectorValidator.kt), replace `locations` with:

```kotlin
    fun locations(ids: List<Long>): Map<Long, Location> =
        if (ids.isEmpty()) emptyMap() else locationClient.locations(ids.distinct())
```

Remove the now-unused `SearchLocationRequest` import (keep `Location` and `LocationType`).

In [`WebCoreConfiguration.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/WebCoreConfiguration.kt), import `com.wutsi.ndopify.web.core.service.LocationCache` and extend the import:

```kotlin
@Import(NdTenantClient::class, NdTokenClient::class, LocationCache::class)
```

- [ ] **Step 4: Run the tests to verify they pass**

Run the Step 2 command. Expected: `BUILD SUCCESS`; `locations reads only the ids it has never seen` passes, and the existing `get`, `notFound`, `search`, `searchWithDefaults` and `import` tests still pass.

- [ ] **Step 5: Compile the whole module**

Run:

```bash
mvn -Pfast -pl modules/ndopify-partner-central -am test-compile
```

Expected: `BUILD SUCCESS` (the controllers that build `SectorValidator` compile unchanged).

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdLocationClient.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/location/SectorValidator.kt \
  modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/WebCoreConfiguration.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdLocationClientTest.kt
git commit -m "perf(npc): read location names from the shared cache" -m "Refs #669"
```

---

### Task 4: Use the cache on the public site

**Files:**
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/client/ndopify/NdLocationClient.kt`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/WebCoreConfiguration.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/client/ndopify/NdLocationClientTest.kt`

**Interfaces:**
- Consumes: `LocationCache.lookup(ids, loader)` from Task 2.
- Produces: `NdLocationClient.search(ids: List<Long>): List<Location>` — same signature as today, now cache-backed and returned in the requested id order.

- [ ] **Step 1: Write the failing client test**

In `NdLocationClientTest.kt`, add the cache to `setUp` (import `com.wutsi.ndopify.web.core.service.LocationCache` and `java.time.Clock`):

```kotlin
        client = NdLocationClient("http://localhost:8080", builder, LocationCache(Clock.systemUTC()))
```

Add:

```kotlin
    @Test
    fun `search reads only the ids it has never seen`() {
        server.expect(requestTo("http://localhost:8080/v1/locations?id=2370201&id=5&limit=2"))
            .andRespond(
                withSuccess(
                    json(SearchLocationResponse(locations = listOf(Location(id = 2370201, name = "Douala"), Location(id = 5, name = "Bonapriso")))),
                    MediaType.APPLICATION_JSON,
                ),
            )
        server.expect(requestTo("http://localhost:8080/v1/locations?id=6&limit=1"))
            .andRespond(withSuccess(json(SearchLocationResponse(locations = listOf(Location(id = 6, name = "Bafoussam")))), MediaType.APPLICATION_JSON))

        val first = client.search(listOf(2370201, 5))
        val second = client.search(listOf(5, 6))

        server.verify()
        assertEquals(listOf("Douala", "Bonapriso"), first.map { it.name })
        assertEquals(listOf("Bonapriso", "Bafoussam"), second.map { it.name })
    }
```

- [ ] **Step 2: Run the test to verify it fails**

Run:

```bash
mvn -Pfast -pl modules/ndopify-web -am test \
  -Dtest='NdLocationClientTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: compilation failure (the three-argument constructor does not exist).

- [ ] **Step 3: Implement the cache-backed search**

In [`NdLocationClient.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/client/ndopify/NdLocationClient.kt), replace the class body's `search` with:

```kotlin
import com.wutsi.ndopify.web.core.service.LocationCache
...
class NdLocationClient(
    @Value("\${ndopify.server.api.base-url}") baseUrl: String,
    builder: RestClient.Builder,
    private val cache: LocationCache,
) {
    private val rest: RestClient = builder
        .baseUrl(baseUrl)
        .build()

    /** The locations of [ids], asking the server only for the ids the cache does not hold, in the requested order. */
    fun search(ids: List<Long>): List<Location> {
        val found = cache.lookup(ids) { missing ->
            rest.get()
                .uri { uri ->
                    missing.forEach { uri.queryParam("id", it) }
                    uri.path("/v1/locations")
                        .queryParam("limit", missing.size)
                        .build()
                }
                .retrieve()
                .body<SearchLocationResponse>()
                ?.locations
                ?: emptyList()
        }
        return ids.distinct().mapNotNull { found[it] }
    }
}
```

In [`WebCoreConfiguration.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/WebCoreConfiguration.kt), import `com.wutsi.ndopify.web.core.service.LocationCache` and extend the import:

```kotlin
@Import(NdTenantClient::class, NdTokenClient::class, LocationCache::class)
```

- [ ] **Step 4: Run the tests to verify they pass**

Run the Step 2 command. Expected: `BUILD SUCCESS`; the existing `search` test and the new one pass.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/client/ndopify/NdLocationClient.kt \
  modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/WebCoreConfiguration.kt \
  modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/client/ndopify/NdLocationClientTest.kt
git commit -m "perf(web): read location names from the shared cache" -m "Refs #669"
```

---

### Task 5: Use the cache on the e-signature portal

**Files:**
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/client/ndopify/NdLocationClient.kt`
- Modify: `modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/config/WebCoreConfiguration.kt`
- Test: `modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/client/ndopify/NdLocationClientTest.kt`

**Interfaces:**
- Consumes: `LocationCache.lookup(ids, loader)` from Task 2.
- Produces: `NdLocationClient.search(ids: List<Long>): List<Location>` — same signature as today, now cache-backed.

- [ ] **Step 1: Write the failing client test**

In `NdLocationClientTest.kt`, pass a cache to the constructor (import `com.wutsi.ndopify.web.core.service.LocationCache` and `java.time.Clock`):

```kotlin
        val locations = NdLocationClient("http://localhost:8080", builder, LocationCache(Clock.systemUTC())).search(listOf(11, 22))
```

Add:

```kotlin
    @Test
    fun `search reads only the ids it has never seen`() {
        val builder = RestClient.builder()
        val server = MockRestServiceServer.bindTo(builder).build()
        val client = NdLocationClient("http://localhost:8080", builder, LocationCache(Clock.systemUTC()))
        server.expect(requestTo("http://localhost:8080/v1/locations?id=11&id=22&limit=2"))
            .andRespond(
                withSuccess(
                    json.writeValueAsString(
                        SearchLocationResponse(listOf(Location(id = 11, name = "Bonapriso"), Location(id = 22, name = "Douala"))),
                    ),
                    MediaType.APPLICATION_JSON,
                ),
            )
        server.expect(requestTo("http://localhost:8080/v1/locations?id=33&limit=1"))
            .andRespond(
                withSuccess(
                    json.writeValueAsString(SearchLocationResponse(listOf(Location(id = 33, name = "Bafoussam")))),
                    MediaType.APPLICATION_JSON,
                ),
            )

        client.search(listOf(11, 22))
        val second = client.search(listOf(22, 33))

        server.verify()
        assertEquals(listOf("Douala", "Bafoussam"), second.map { it.name })
    }
```

- [ ] **Step 2: Run the test to verify it fails**

Run:

```bash
mvn -Pfast -pl modules/ndopify-esignature -am test \
  -Dtest='NdLocationClientTest' -Dsurefire.failIfNoSpecifiedTests=false
```

Expected: compilation failure (the three-argument constructor does not exist).

- [ ] **Step 3: Implement the cache-backed search**

Apply the same body as Task 4's Step 3 to [`NdLocationClient.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/client/ndopify/NdLocationClient.kt).

In [`WebCoreConfiguration.kt`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/config/WebCoreConfiguration.kt), import `com.wutsi.ndopify.web.core.service.LocationCache` and extend the import (this app imports no `NdTokenClient`):

```kotlin
@Import(NdTenantClient::class, LocationCache::class)
```

- [ ] **Step 4: Run the tests to verify they pass**

Run the Step 2 command. Expected: `BUILD SUCCESS`; the existing `search locations` test and the new one pass.

- [ ] **Step 5: Compile the whole module**

Run:

```bash
mvn -Pfast -pl modules/ndopify-esignature -am test-compile
```

Expected: `BUILD SUCCESS` (`OfferSignController` compiles unchanged).

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/client/ndopify/NdLocationClient.kt \
  modules/ndopify-esignature/src/main/kotlin/com/wutsi/ndopify/esignature/config/WebCoreConfiguration.kt \
  modules/ndopify-esignature/src/test/kotlin/com/wutsi/ndopify/esignature/client/ndopify/NdLocationClientTest.kt
git commit -m "perf(esignature): read location names from the shared cache" -m "Refs #669"
```

---

## Final verification

- [ ] Run the web-core, Partner Central, public-site and e-signature fast suites touched above, plus the server endpoint class:
  `mvn -Pfast -pl modules/ndopify-web-core -am test -Dtest='LocationCacheTest' -Dsurefire.failIfNoSpecifiedTests=false`,
  the three client tests, and `SearchLocationEndpointTest`.
- [ ] Run `mvn -pl modules/ndopify-web-core -am verify`, then `mvn -pl modules/ndopify-partner-central -am verify`,
  `mvn -pl modules/ndopify-web -am verify`, `mvn -pl modules/ndopify-esignature -am verify`, and
  `mvn -pl modules/ndopify-server -am verify` (the last needs the local MySQL and SMTP).
- [ ] Record the `SHOW INDEX` and `EXPLAIN` lines from Task 1 in the PR (AC-6).
- [ ] Confirm no DTO, endpoint path, status code or error code changed (API-3).
