# The public listing page reads the listing once (#671) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A public listing page view (canonical URL) reads ndopify-server's listing exactly once, starts the images read at the same time as the listing read, then reads the locations; a stale-slug redirect answers `301` without waiting for either. The *Contacter l'agent* submission reads the listing once per request (today up to three times across submit, redirect and page), and every visible outcome — page, redirect, form errors, confirmation — is unchanged.

**Architecture:** `ndopify-web` only, plus one shared helper moved to `ndopify-web-core`: `ListingController.index` reads the listing once (canonical check) and starts `images(id)` in parallel with it; `page(...)` takes that listing and the in-flight images future, starts the locations read, joins both, and rethrows a `CompletionException`'s cause so `HttpClientErrorHandler` still answers `404`/`401`. `interest(...)` reads the listing once and reuses it for the sale wording, the re-render and the confirmation URL. The `Parallel` helper (`npc/config/Parallel.kt`) moves to `ndopify-web-core` so both web apps share one copy (`DRY-4`, `AGENTS.md` *Shared web code lives in web-core*).

**Tech Stack:** Kotlin, Spring MVC standalone `MockMvc`, `kotlin.test`, `mockito-kotlin`, virtual threads (`Parallel`), `MockRestServiceServer`.

**Spec:** story #671 (its body is the design). `UI: no`, no prototype, no PRD. The epic (#673) cites no PRD, so this plan lives in `docs/superpowers/plans/` on the `design` branch.

## Baseline (measured on `origin/main` 9db5116b8)

- `ListingController.index` (`modules/ndopify-web/.../ui/listing/ListingController.kt`, ~line 58) calls `listingClient.get(id)` for the canonical check, then `page(...)` (~line 120) calls `get(id)` again, then `images(id)`, then `locationClient.search(...)` — four sequential calls per page view. `page(...)` is also the re-render path of `interest(...)`.
- `ListingController.interest` (~line 86) calls `isSale(id)` (a `get`) to word a missing moving period, then `page(...)` (a second `get`); on a valid submission or a honey-pot it calls `confirmation(id)`, which reads the listing for its `url`; the browser then re-requests the page, which reads it twice more.
- `Parallel` (`modules/ndopify-partner-central/.../npc/config/Parallel.kt`) and its bean (`ParallelConfiguration`, same package) run independent reads on virtual threads, re-binding the caller's `RequestAttributes` so web-core's `Authorization` / `X-Tenant-ID` interceptors still work. Used by `HomeController`, `AgentProfileController`, `VisitAgents`, `MandateController` and 9 test files (all importing `com.wutsi.ndopify.npc.config.Parallel`). `ndopify-web` has no equivalent.
- `Parallel.async` wraps a task's failure in `java.util.concurrent.CompletionException`; `HttpClientErrorHandler` matches `HttpClientErrorException.{Forbidden,NotFound,Unauthorized}` — a joined failure must be unwrapped to its cause.
- `ListingControllerTest` (`MockMvc` standalone, all clients mocked) pins today's counts: `the listing is read once more to word a missing horizon` asserts `get` twice; `no extra read of the listing on a valid submission` asserts once; `redirects a stale slug to the listing's URL` asserts `images` never called.
- AGENTS budgets: `modules/ndopify-partner-central/AGENTS.md` 15,735 B / 16,000; `modules/ndopify-web-core/AGENTS.md` 3,551 B / 4,000 (`.github/tools/check_agents.py`).

## Global Constraints

- Rules this change commits to: **SOC-1** (the controller keeps one concern: build the page; the concurrency plumbing stays in `Parallel`), **DRY-4 / SOC-3** (shared infrastructure lives in `ndopify-web-core`, never copied into a second app), **KISS-1 / KISS-5** (the module's existing `Parallel` pattern and virtual threads, no new abstraction), **YAGNI-1** (no cache, no new endpoint, no speculative flag), **TDD-2** (tests assert the call counts and the rendered model through the controller/`ListingPages`, not internals), **DOC-3** (the KDocs and the two `AGENTS.md` files ship in the same change), **OPS-1** (the clients keep their `spring.http.clients` timeouts; concurrency does not bypass them), **OPS-3** (at most two tasks per request on the shared virtual-thread executor), **TEN-2** (each concurrent task re-binds the request, so the tenant header is still sent — `Parallel` already does this), **WEB-1 / WEB-2** (no template, asset or JavaScript change; the page is server-rendered as today).
- Every response is unchanged: the `301` to the canonical `url`, the `302` to `{url}?interest=done#visit`, the French field messages and typed values, the `404` for an unpublished listing, the `401` cookie-clearing redirect.
- `src/main/html/` and `src/main/assets/` are never touched.
- Any failure inside a concurrent read is rethrown as its cause, never as `CompletionException` (`HttpClientErrorHandler` must keep matching `HttpClientErrorException`).
- No listing or page cache, no location cache, no ndopify-server / DTO change (out of scope).

## Review Focus

- **The failure unwrap.** A `404` or `401` raised inside the images or locations task must reach `HttpClientErrorHandler` as `HttpClientErrorException`, not as `CompletionException` (which would be a `500`). Pin it: `404 when its images are gone` must still answer `404`.
- **The read count per request**, for every path: canonical page = 1 listing read; stale-slug redirect = 1; invalid submission = 1 (the `isSale` and `page` reads are the same read); valid submission / honey-pot / 409 = 1 for the redirect; and the following GET = 1. A second `get` anywhere is the bug this story exists to remove.
- **The redirect does not wait.** A stale-slug request must answer before the images or locations read completes. The images future is started but never joined on that path.
- **No visible change.** `ListingPages.of(...)` receives the same `listing`, `images`, `locations`, `tenant`, `formatter` and `today`; amounts and dates still go through `TenantFormatter`; the page model is identical.
- **No statement of the old call order left.** Grep `read once more`, `config/Parallel`, `costs one read of the listing` in `modules/ndopify-web`, `modules/ndopify-partner-central` and `modules/ndopify-web-core`.

---

### Task 1: Move the parallel-call helper to `ndopify-web-core`

**Files:**
- Create: `modules/ndopify-web-core/src/main/kotlin/com/wutsi/ndopify/web/core/client/Parallel.kt`
- Create: `modules/ndopify-web-core/src/test/kotlin/com/wutsi/ndopify/web/core/client/ParallelTest.kt`
- Delete: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/Parallel.kt`
- Delete: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/config/ParallelTest.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/config/ParallelConfiguration.kt`
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/{home/HomeController,agent/AgentProfileController,visit/VisitAgents,mandate/MandateController}.kt` (import)
- Modify: the 9 `modules/ndopify-partner-central/src/test/kotlin/**` files importing `com.wutsi.ndopify.npc.config.Parallel` (import)
- Create: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/ParallelConfiguration.kt`
- Modify: `modules/ndopify-web-core/AGENTS.md` (*Code Organization*), `modules/ndopify-partner-central/AGENTS.md` (`config/` bullet and *Parallel reads*)

**Interfaces:**
- Produces: `class com.wutsi.ndopify.web.core.client.Parallel(executor: ExecutorService = Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("parallel-", 0).factory())) : AutoCloseable`, with `fun <T> async(block: () -> T): CompletableFuture<T>` and `override fun close()` — unchanged behaviour from `npc/config/Parallel`, only the package and the thread-name prefix change.
- Produces: `@Bean(destroyMethod = "close") fun parallel(): Parallel` in both `ndopify-partner-central`'s and `ndopify-web`'s `config/ParallelConfiguration.kt`.
- Consumes (later tasks): `Parallel.async { ... }: CompletableFuture<T>` from `com.wutsi.ndopify.web.core.client`.

- [ ] **Step 1: Move the class.** Create `web/core/client/Parallel.kt` with the current body of `npc/config/Parallel.kt`, changing only the `package` to `com.wutsi.ndopify.web.core.client` and the thread-name prefix to `"parallel-"`. Its KDoc keeps the `RequestAttributes` re-binding explanation (the two interceptors and `TenantContext` read the incoming request through ThreadLocals).

```kotlin
package com.wutsi.ndopify.web.core.client

import org.springframework.web.context.request.RequestContextHolder
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class Parallel(
    private val executor: ExecutorService = Executors.newThreadPerTaskExecutor(
        Thread.ofVirtual().name("parallel-", 0).factory(),
    ),
) : AutoCloseable {
    fun <T> async(block: () -> T): CompletableFuture<T> {
        val attributes = RequestContextHolder.getRequestAttributes()
        return CompletableFuture.supplyAsync(
            {
                RequestContextHolder.setRequestAttributes(attributes, true)
                try {
                    block()
                } finally {
                    RequestContextHolder.resetRequestAttributes()
                }
            },
            executor,
        )
    }

    override fun close() = executor.close()
}
```

- [ ] **Step 2: Move its test.** Move `npc/config/ParallelTest.kt` to `web/core/client/ParallelTest.kt`, change its `package` to `com.wutsi.ndopify.web.core.client`, and drop the now-same-package imports of `AuthorizationClientHttpRequestInterceptor` and `TenantIdClientHttpRequestInterceptor` (keep `com.wutsi.ndopify.web.core.service.TenantContext`). Leave every test body unchanged: they pin the request-attribute binding, the two headers, that two tasks start together (`runs the tasks at the same time`), the thread-local cleanup, and the `CompletionException` wrapping.

- [ ] **Step 3: Delete the old class and test; update Partner Central.**
  - Delete `npc/config/Parallel.kt` and `npc/config/ParallelTest.kt`.
  - In `npc/config/ParallelConfiguration.kt` add `import com.wutsi.ndopify.web.core.client.Parallel` (the bean stays in `config/`).
  - In `HomeController.kt`, `AgentProfileController.kt`, `VisitAgents.kt`, `MandateController.kt` and the 9 test files, replace `import com.wutsi.ndopify.npc.config.Parallel` with `import com.wutsi.ndopify.web.core.client.Parallel`. Find them all with `grep -rl 'com.wutsi.ndopify.npc.config.Parallel' modules/ndopify-partner-central/src`.

- [ ] **Step 4: Declare the bean in `ndopify-web`.** Create `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/ParallelConfiguration.kt`, mirroring Partner Central's:

```kotlin
package com.wutsi.ndopify.web.config

import com.wutsi.ndopify.web.core.client.Parallel
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** The executor behind a page's parallel REST calls (see [Parallel]). */
@Configuration
class ParallelConfiguration {
    @Bean(destroyMethod = "close")
    fun parallel(): Parallel = Parallel()
}
```

- [ ] **Step 5: Build and test both apps.**

  Run: `mvn -Pfast -pl modules/ndopify-web-core,modules/ndopify-partner-central,modules/ndopify-web -am test -Dtest='ParallelTest,HomeControllerTest,MandateControllerTest' -Dsurefire.failIfNoSpecifiedTests=false`
  Expected: PASS (the moved `ParallelTest` runs in web-core; the npc tests compile against the web-core import).

- [ ] **Step 6: Update the instructions files.** In `modules/ndopify-web-core/AGENTS.md` *Code Organization*, add one bullet: `client/Parallel` runs a page's independent REST calls on virtual threads, re-binding the request attributes the interceptors read (Partner Central's home/mandate pages and the public listing page). In `modules/ndopify-partner-central/AGENTS.md`, change the `config/` bullet's `Parallel` to `ParallelConfiguration`, and in *Parallel reads* change `(config/Parallel)` to `(web-core's Parallel, its bean in ParallelConfiguration)`. Stay within the budgets (`python3 .github/tools/check_agents.py` if runnable locally, otherwise the byte counts above).

- [ ] **Step 7: Commit.**

```bash
git add modules/ndopify-web-core modules/ndopify-partner-central modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/config/ParallelConfiguration.kt
git commit -m "refactor(web-core): share the parallel-call helper with the web apps"
```

---

### Task 2: The listing page reads the listing once and fetches images alongside

**Files:**
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingController.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingControllerTest.kt`

**Interfaces:**
- Consumes: `com.wutsi.ndopify.web.core.client.Parallel` (Task 1).
- Produces: `private fun page(id: Long, listing: Listing, images: CompletableFuture<List<ListingImage>>?, model: Model, form: ListingInterestForm, errors: Map<String, String>, done: Boolean): String` and `private fun <T> CompletableFuture<T>.await(): T` (both private to `ListingController`; Task 3 reuses the new `page` signature).

- [ ] **Step 1: Adjust the test harness and write the failing tests.** In `ListingControllerTest`:
  - add `private val parallel = Parallel()` and pass it as the last argument to `ListingController(...)`; add `import org.junit.jupiter.api.AfterEach` and `@AfterEach fun closeParallel() = parallel.close()`.
  - in `listing page`, add `verify(listingClient, times(1)).get(123)` and `verify(listingClient, times(1)).images(123)`.
  - replace `redirects a stale slug to the listing's URL`'s `verify(listingClient, never()).images(any())` with `verify(listingClient, times(1)).get(123)` (the images read may be in flight in the background; the redirect does not await it).
  - add the concurrency pin:

```kotlin
@Test
fun `the images are read while the listing is still loading`() {
    val listingStarted = CountDownLatch(1)
    val releaseListing = CountDownLatch(1)
    val imagesCalled = CountDownLatch(1)
    doAnswer {
        listingStarted.countDown()
        assertTrue(releaseListing.await(2, TimeUnit.SECONDS))
        listing
    }.whenever(listingClient).get(123)
    doAnswer {
        imagesCalled.countDown()
        listOf(ListingImage(id = 1, url = "https://cdn/1.jpg"))
    }.whenever(listingClient).images(123)

    val executor = Executors.newSingleThreadExecutor()
    try {
        val rendered = executor.submit<MvcResult> { request("/douala/bonapriso/listing/123/appartement") }
        assertTrue(listingStarted.await(2, TimeUnit.SECONDS))
        assertTrue(imagesCalled.await(2, TimeUnit.SECONDS), "the images must be read while the listing read is blocked")
        releaseListing.countDown()
        assertEquals(ListingController.VIEW, rendered.get(5, TimeUnit.SECONDS).modelAndView?.viewName)
    } finally {
        executor.shutdownNow()
    }
}
```

(Add `doAnswer`, `CountDownLatch`, `TimeUnit`, `Executors` imports as needed.)

- [ ] **Step 2: Run and watch them fail.** `cd modules/ndopify-web && mvn -Pfast test -Dtest='ListingControllerTest'`. Expected: `listing page` fails on `images`/`get` counts? (it currently renders, so it fails only on the new `times(1).get` — the render does read twice), and `the images are read while the listing is still loading` fails because `index` calls `images` only after the blocked `get` returns.

- [ ] **Step 3: Implement.** In `ListingController`:
  - add `private val parallel: Parallel` to the constructor (after `clock`) and the imports `com.wutsi.ndopify.listing.dto.Listing`, `com.wutsi.ndopify.listing.dto.ListingImage`, `com.wutsi.ndopify.web.core.client.Parallel`, `java.util.concurrent.CompletableFuture`, `java.util.concurrent.CompletionException`.
  - rewrite `index` to start the images read first, read the listing once, and pass it to `page`:

```kotlin
@GetMapping(
    "/{city}/listing/{id}",
    "/{city}/listing/{id}/{slug}",
    "/{city}/{neighborhood}/listing/{id}",
    "/{city}/{neighborhood}/listing/{id}/{slug}",
)
fun index(@PathVariable id: Long, request: HttpServletRequest, model: Model): Any {
    val images = parallel.async { listingClient.images(id) }
    val listing = listingClient.get(id)
    val url = listing.url
    if (url != null && url != request.requestURI) {
        return RedirectView(url).apply {
            setStatusCode(HttpStatus.MOVED_PERMANENTLY)
            setExposeModelAttributes(false)
        }
    }

    return page(
        id = id,
        listing = listing,
        images = images,
        model = model,
        form = ListingInterestForm(),
        errors = emptyMap(),
        done = request.getParameter("interest") == "done",
    )
}
```

  - rewrite `page` to take the listing and an optional in-flight images future, start the locations read, and join both:

```kotlin
private fun page(
    id: Long,
    listing: Listing,
    images: CompletableFuture<List<ListingImage>>?,
    model: Model,
    form: ListingInterestForm,
    errors: Map<String, String>,
    done: Boolean,
): String {
    val imagesCall = images ?: parallel.async { listingClient.images(id) }
    val locationsCall = parallel.async {
        locationClient.search(listOfNotNull(listing.cityId, listing.neighborhoodId))
    }
    val tenant = model.getAttribute("tenant") as Tenant
    val formatter = TenantFormatter(tenant)
    model.addAttribute(
        "page",
        ListingPages.of(listing, imagesCall.await(), locationsCall.await(), tenant, formatter, formatter.today(clock)),
    )
    model.addAttribute("interestForm", form)
    model.addAttribute("errors", errors)
    model.addAttribute("done", done)
    return VIEW
}

/** A concurrent read's failure is surfaced as its cause, so `HttpClientErrorHandler` still maps the 404/401. */
private fun <T> CompletableFuture<T>.await(): T =
    try {
        join()
    } catch (ex: CompletionException) {
        throw ex.cause ?: ex
    }
```

  - update the class KDoc: the page reads the listing once per request and fetches its images alongside the listing read, then the location names.

- [ ] **Step 4: Fix the callers of `page`.** `interest` still calls `page(id = id, model = model, ...)`; change it to pass `listing = listingClient.get(id), images = null` for now (Task 3 collapses that read). Every path compiles.

- [ ] **Step 5: Run and watch them pass.** `cd modules/ndopify-web && mvn -Pfast test -Dtest='ListingControllerTest'`. Expected: PASS — the page renders with one listing read and one images read; a stale slug still `301`s; `404 when its images are gone` still `404`s (the unwrap works).

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingController.kt modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingControllerTest.kt
git commit -m "perf(web): read the public listing once and fetch its images alongside"
```

---

### Task 3: The interest submission reads the listing once

**Files:**
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingController.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingControllerTest.kt`

**Interfaces:**
- Consumes: `page(id, listing, images, model, form, errors, done)` and `Parallel` (Task 2).
- Produces: `private fun confirmation(listing: Listing): RedirectView` (replaces the `confirmation(id: Long)` overload that read the listing itself).

- [ ] **Step 1: Write the failing tests.** In `ListingControllerTest`, replace `the listing is read once more to word a missing horizon` with:

```kotlin
@Test
fun `a missing horizon reads the listing once`() {
    interest("firstName" to "Awa", "lastName" to "Ndiaye", "email" to "awa.ndiaye@gmail.com", "whatsappNumber" to "+237650000001")

    verify(listingClient, times(1)).get(123)
}
```

Keep `no extra read of the listing when another field is invalid` and `no extra read of the listing on a valid submission` at `times(1)` — they now pin the single read on those paths. Add a test that the re-render still renders the page (popup, errors) with the listing read once — `invalid contact details re-render the form with French errors` already covers the render; append `verify(listingClient, times(1)).get(123)` to it.

- [ ] **Step 2: Run and watch the new test fail.** `cd modules/ndopify-web && mvn -Pfast test -Dtest='ListingControllerTest'`. Expected: `a missing horizon reads the listing once` fails — `get` is called twice (the `isSale` read, then `page`'s own read).

- [ ] **Step 3: Implement.** Rewrite `interest` so the listing is read once for the whole request and every branch reuses it; delete the `isSale(id)` helper and change `confirmation` to take the listing:

```kotlin
@PostMapping("/listings/{id}/interest")
fun interest(@PathVariable id: Long, @ModelAttribute form: ListingInterestForm, model: Model): Any {
    val listing = listingClient.get(id)
    if (form.isHoneypotFilled()) {
        return confirmation(listing)
    }
    val errors = ListingInterestRules.validate(form).toMutableMap()
    if (errors["movingPeriod"] != null && listing.listingType == ListingType.SALE) {
        errors["movingPeriod"] = ListingInterestRules.movingPeriodError(sale = true)
    }
    if (errors.isNotEmpty()) {
        return page(id = id, listing = listing, images = null, model = model, form = form, errors = errors, done = false)
    }

    return try {
        mandateClient.create(form.toRequest(id))
        confirmation(listing)
    } catch (ex: HttpClientErrorException.Conflict) {
        confirmation(listing) // Rate limited: the same screen, nothing created
    } catch (ex: HttpClientErrorException.BadRequest) {
        val errors = if (errorCode(ex) == ErrorCode.EMAIL_ADDRESS_INVALID) {
            mapOf("email" to INVALID_EMAIL)
        } else {
            mapOf("global" to "Votre demande n'a pas pu être envoyée. Vérifiez vos informations.")
        }
        page(id = id, listing = listing, images = null, model = model, form = form, errors = errors, done = false)
    }
}

private fun confirmation(listing: Listing): RedirectView =
    RedirectView("${listing.url ?: "/"}?interest=done#visit").apply {
        setStatusCode(HttpStatus.FOUND)
        setExposeModelAttributes(false)
    }
```

  Remove `import java.time.Clock`'s neighbours no longer used: delete the `isSale(id)` method and the `com.wutsi.ndopify.web.client.ndopify` / `RestClientException` imports it alone used (`RestClientException` stays only if nothing else uses it). Update `interest`'s KDoc: the listing is read once per request and reused for the sale wording, the re-render and the confirmation — no longer "which costs one read of the listing — and only then". Keep the note that reading the listing before `create` means an unpublished listing is a `404` without a mandate created.

- [ ] **Step 4: Run and watch them pass.** `cd modules/ndopify-web && mvn -Pfast test -Dtest='ListingControllerTest'`. Expected: PASS — every `interest` path reads the listing once; the valid, honey-pot and 409 paths still `302` to `{url}?interest=done#visit`; the `400` paths still re-render with the global/field errors.

- [ ] **Step 5: Full module verification.** `mvn -pl modules/ndopify-web -am -Pfast test` (all `ndopify-web` tests), then `mvn -pl modules/ndopify-web-core,modules/ndopify-partner-central,modules/ndopify-web -am verify` for ktlint and the coverage gate.

- [ ] **Step 6: Commit.**

```bash
git add modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/listing/ListingController.kt modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/listing/ListingControllerTest.kt
git commit -m "perf(web): read the listing once for the interest form"
```

---

## Verification (whole change)

- `git grep -n 'com.wutsi.ndopify.npc.config.Parallel' -- modules` returns nothing; `git grep -n 'npc/config/Parallel' -- modules` returns nothing.
- `ListingController` has exactly one `listingClient.get(` in `index` and one in `interest`; `page` has none (it receives the listing).
- `ListingControllerTest` pins: page view `get` once + `images` once; redirect `get` once and no awaited `images`; invalid submission `get` once for every invalid-field branch; valid/honey-pot/409 `get` once.
- `mvn -pl modules/ndopify-web-core,modules/ndopify-partner-central,modules/ndopify-web -am verify` passes (ktlint + tests + coverage).
- `python3 .github/tools/check_agents.py` passes if it runs locally (the `AGENTS.md` edits stay within budget).
