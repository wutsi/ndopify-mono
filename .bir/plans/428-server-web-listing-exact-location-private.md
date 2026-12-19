# Keep a listing's exact location out of public reads — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Serve `accessDirections`, `latitude` and `longitude` only to a listing's own agent or an admin-console admin, and remove the `geo` block from the public listing page's JSON-LD.

**Architecture:** `GET /v1/listings/{id}` is the only read that maps a full `Listing`. `ListingEndpoints.get` asks `ListingAccessService` whether the verified caller may see the exact location, and passes that decision to `ListingMapper.toListing`, which leaves the three fields null otherwise. `landmark` stays public. `ndopify-web` only consumed the coordinates for the JSON-LD `geo` block; it drops that block and the now-unused coordinate fields from its page model.

**Tech Stack:** Kotlin, Spring Boot, JUnit 5 + `kotlin.test`, `mockito-kotlin`, `TestRestTemplate` against MySQL (`ndopify-server`), simple-Template/MockMvc tests and real Thymeleaf (`ndopify-web`), ktlint, JaCoCo.

**Spec:** GitHub issue #428 (the enriched story body is the design; its "Analyst notes" hold the decisions).

## Global Constraints

- `UI: no` — no visible page, copy or state changes; `src/main/html/` (the static prototype) is not touched.
- `Shared code: none` — the `Listing` DTO keeps its nullable `accessDirections` / `latitude` / `longitude`; do not change `ndopify-dto` or `ndopify-web-core`, bump no version, run no release.
- The decision is made on the server from the verified caller (`ListingAccessService` / `CallerService`) and applied before serialization; never from a request field.
- `accessDirections`, `latitude` and `longitude` are null for every caller who is neither an admin-console admin nor the listing's own agent; `landmark` stays public.
- `GET /v1/listings` (search, `ListingSummary`) keeps no location field; the visit flow (`VisitMapper`) is unchanged.
- The public listing page's JSON-LD has no `geo` member at all — not `"geo": null`.
- No migration and no schema change.
- Do not change `ndopify-partner-central`: its read-only listing view already builds `privateLocation` only for `owner = true` (`PublishedListingViews`), so another agent never displayed the exact location; the owner still receives it from the server.
- Rule IDs this change commits to: SOC-1, SOC-2, KISS-1, YAGNI-2, DRY-1, TDD-1, TDD-2, DOC-2, DOC-3, API-1, API-3, AUTH-2, AUTH-3, TEN-4, PRIV-2, PRIV-4, PRIV-6, WEB-4.

## Review Focus

1. A public read that still returns `accessDirections`, `latitude` or `longitude` because the mapper's new parameter has a default of `true`, or because a new call site omitted it — the parameter has no default, and `get` is its only call site.
2. The caller read from a request field, an unverified token, or the client — it must come from `ListingAccessService` (JWT → membership → party), as the rest of the listing access rules do.
3. The public page emitting `"geo"` again (as null or values) — the template assertion must prove the key is absent.
4. `landmark` accidentally nulled: the listing page's *Emplacement* section and the visit mails still show it.
5. The DRAFT/other-status 404 and the agent's/admin's full read regressing — the access matrix test must cover both.

---

## File Structure

**`ndopify-server`**
- `listing/server/service/ListingAccessService.kt` — add the exact-location predicate (one place, next to the other read rules).
- `listing/server/mapper/ListingMapper.kt` — map the location fields only when the caller may see them.
- `listing/server/endpoint/ListingEndpoints.kt` — pass the caller's decision to the mapper; update the KDoc.
- `listing/server/endpoint/ListingAccessEndpointTest.kt` + `src/test/resources/db/test/listing/ListingAccessEndpoint.sql` — the access matrix gains the location cases.

**`ndopify-web`**
- `ui/listing/ListingPage.kt` / `ui/listing/ListingPages.kt` — remove the now-unused `latitude` / `longitude`.
- `templates/fragments/structured-data.html` — remove the `geo` member.
- `ui/listing/ListingTemplateTest.kt` — assert there is no `geo` member.

---

### Task 1: Redact the exact location on the server read

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingAccessService.kt:35-120`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/mapper/ListingMapper.kt:15-80`
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingEndpoints.kt:91-95`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingAccessEndpointTest.kt`
- Test data: `modules/ndopify-server/src/test/resources/db/test/listing/ListingAccessEndpoint.sql`

**Interfaces:**
- Consumes: `ListingAccessService` (its `CallerService` / `AgentService` dependencies, already injected), `ListingEntity`, `ListingSectionSummary`.
- Produces:
  - `ListingAccessService.canSeeExactLocation(listing: ListingEntity): Boolean`
  - `ListingMapper.toListing(entity: ListingEntity, sections: List<ListingSectionSummary>, includeExactLocation: Boolean): Listing`

- [ ] **Step 1: Give listing 100 a location in the fixture**

In `ListingAccessEndpoint.sql`, replace the `T_LISTING` insert (listing 100 is the PUBLISHED one of agent 20; 101 is its DRAFT and 102 the DRAFT of agent 30) with:

```sql
INSERT INTO T_LISTING(id, tenant_id, mandate_id, agent_id, status, city_id, landmark, access_directions, longitude, latitude) VALUES
    (100, 1, 1, 20, 'PUBLISHED', 2370201, 'Near the embassy', 'Second street on the left', 11.5, 3.9),
    (101, 1, 2, 20, 'DRAFT', 2370201, 'Draft landmark', 'Draft directions', 11.6, 3.8),
    (102, 1, 3, 30, 'DRAFT', 2370201, NULL, NULL, NULL, NULL);
```

- [ ] **Step 2: Write the failing tests**

In `ListingAccessEndpointTest`, add the imports `com.wutsi.ndopify.listing.dto.Listing` and `kotlin.test.assertNull`, then these tests:

```kotlin
@Test
fun `anonymous reads a published listing without its exact location`() {
    anonymousUser = true

    val listing = listing(100)
    assertEquals("Near the embassy", listing.landmark)
    assertNull(listing.accessDirections)
    assertNull(listing.latitude)
    assertNull(listing.longitude)
}

@Test
fun `user who isn't an agent reads a published listing without its exact location`() {
    userId = 13L

    val listing = listing(100)
    assertEquals("Near the embassy", listing.landmark)
    assertNull(listing.accessDirections)
    assertNull(listing.latitude)
    assertNull(listing.longitude)
}

@Test
fun `agent reads the exact location of its listing`() {
    val listing = listing(100)

    assertEquals("Second street on the left", listing.accessDirections)
    assertEquals(11.5, listing.longitude)
    assertEquals(3.9, listing.latitude)
}

@Test
fun `agent reads the exact location of its draft listing`() {
    val listing = listing(101)

    assertEquals("Draft directions", listing.accessDirections)
    assertEquals(11.6, listing.longitude)
    assertEquals(3.8, listing.latitude)
}

@Test
fun `admin reads the exact location`() {
    admin = true

    val listing = listing(100)

    assertEquals("Second street on the left", listing.accessDirections)
    assertEquals(11.5, listing.longitude)
    assertEquals(3.9, listing.latitude)
}
```

and this helper beside the existing `get(id)`:

```kotlin
private fun listing(id: Long): Listing {
    val response = rest.getForEntity("/v1/listings/$id", GetListingResponse::class.java)
    assertEquals(HttpStatus.OK, response.statusCode)
    return response.body!!.listing
}
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `cd modules/ndopify-server && mvn test -Dtest=ListingAccessEndpointTest`
Expected: the two "without its exact location" tests FAIL with `expected null, but was: ...`; the agent (published and draft) and admin tests PASS.

- [ ] **Step 4: Add the exact-location predicate**

In `ListingAccessService`, after `ensureCanRead`, add (and extend the class KDoc's read sentence with: the exact location is only for an admin or the listing's agent):

```kotlin
/**
 * Whether the caller may read [listing]'s exact location (`accessDirections`, `latitude`, `longitude`): an
 * admin-console admin, or the listing's own agent. Everybody else reads the public view, without them.
 */
fun canSeeExactLocation(listing: ListingEntity): Boolean = canReadAll(listing)
```

- [ ] **Step 5: Map the location only when allowed**

In `ListingMapper`, change the signature to `fun toListing(entity: ListingEntity, sections: List<ListingSectionSummary>, includeExactLocation: Boolean): Listing` — no default value — and map the three fields with `takeIf`:

```kotlin
landmark = entity.landmark,
accessDirections = entity.accessDirections.takeIf { includeExactLocation },
longitude = entity.longitude.takeIf { includeExactLocation },
latitude = entity.latitude.takeIf { includeExactLocation },
```

Add a KDoc line: when `includeExactLocation` is false, `accessDirections` and the exact coordinates are left out; `landmark` is always public.

- [ ] **Step 6: Pass the caller's decision from the endpoint**

In `ListingEndpoints.get`, make the mapping:

```kotlin
return GetListingResponse(
    listing = mapper.toListing(
        listing,
        sectionService.summaries(listing),
        accessService.canSeeExactLocation(listing),
    ),
)
```

Update the class KDoc to say the reads are public but the exact location is only for an admin or the listing's agent.

- [ ] **Step 7: Run the tests to verify they pass**

Run: `cd modules/ndopify-server && mvn test -Dtest=ListingAccessEndpointTest,GetListingEndpointTest`
Expected: PASS. `GetListingEndpointTest` (an admin caller) still asserts the full `accessDirections`, `latitude` and `longitude`, so it proves the privileged view is unchanged.

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/service/ListingAccessService.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/mapper/ListingMapper.kt \
        modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingEndpoints.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/listing/server/endpoint/ListingAccessEndpointTest.kt \
        modules/ndopify-server/src/test/resources/db/test/listing/ListingAccessEndpoint.sql
git commit -m "feat(listing): redact a listing's exact location from public reads" -m "Refs #428"
```

---

### Task 2: Drop the geo block and the unused coordinates from ndopify-web

**Files:**
- Modify: `modules/ndopify-web/src/main/resources/templates/fragments/structured-data.html:28-29`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPage.kt:42-43`
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPages.kt:175-176`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingTemplateTest.kt:195`

**Interfaces:**
- Consumes: none new — `ListingPage` loses two properties; `ListingPages.of` keeps its signature.
- Produces: a `ListingPage` with no `latitude` / `longitude`; a `structured-data.html` `listing` fragment with no `geo`.

- [ ] **Step 1: Write the failing assertion**

In `ListingTemplateTest`, in `listing content`, replace:

```kotlin
assertTrue(ld.contains("\"geo\": null"), ld)
```

with:

```kotlin
assertFalse(ld.contains("\"geo\""), ld)
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd modules/ndopify-web && mvn test -Dtest=ListingTemplateTest`
Expected: FAIL — the rendered JSON-LD still contains `"geo"`.

- [ ] **Step 3: Remove the geo member from the fragment**

In `structured-data.html`, delete the `"geo"` line and the trailing comma on the `"address"` line above it, leaving:

```html
            "address": {"@type": "PostalAddress", "addressLocality": /*[[${page.city}]]*/ null, "addressCountry": /*[[${page.countryCode}]]*/ "CM"}
```

- [ ] **Step 4: Remove the now-unused coordinates from the page model**

In `ListingPage.kt`, delete `val latitude: Double?,` and `val longitude: Double?,`. In `ListingPages.of`, delete `latitude = listing.latitude,` and `longitude = listing.longitude,`.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `cd modules/ndopify-web && mvn test -Dtest=ListingTemplateTest,ListingPagesTest,ListingControllerTest`
Expected: PASS. The listing page still renders `Bonapriso, Douala` and its `landmark`; only the JSON-LD `geo` is gone.

- [ ] **Step 6: Commit**

```bash
git add modules/ndopify-web/src/main/resources/templates/fragments/structured-data.html \
        modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPage.kt \
        modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingPages.kt \
        modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingTemplateTest.kt
git commit -m "feat(web): drop the geo block from the public listing JSON-LD" -m "Refs #428"
```

---

### Task 3: Whole-change verification

**Files:** none.

- [ ] **Step 1: Confirm no public read still maps the fields**

Run: `grep -rn "toListing(" modules/ndopify-server/src/main`
Expected: one definition in `ListingMapper` and one call in `ListingEndpoints.get`, both with the `includeExactLocation` argument.

- [ ] **Step 2: Confirm no production reference to the removed fields remains**

Run: `grep -rn "page\.latitude\|page\.longitude\|latitude = listing\.latitude\|longitude = listing\.longitude" modules/ndopify-web/src/main`
Expected: no output.

- [ ] **Step 3: Run the module verifications**

Run: `cd modules/ndopify-server && mvn verify` (needs the local MySQL, per the module docs)
Run: `cd modules/ndopify-web && mvn verify`
Expected: ktlint, tests and the coverage gate pass for both.

- [ ] **Step 4: Confirm the JSON-LD has no geo**

Run: `cd modules/ndopify-web && mvn test -Dtest=ListingTemplateTest`
Expected: PASS; the `listing content` test asserts the rendered JSON-LD contains no `geo`.

- [ ] **Step 5: No commit** — Task 3 only verifies; the two commits are Task 1's and Task 2's.
