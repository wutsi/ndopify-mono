# Accepting an offer lands on the mandate — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make accepting a mandate offer land the agent on that mandate with a confirmation that says the agent calls
the customer, and drop the home page's accepted outcome.

**Architecture:** `AssignmentController.accept` reads `GET /v1/assignments/{id}` for its `mandateId` before accepting
(a failed read must not consume the offer), then accepts, then redirects to `/mandates/{mandateId}` with the mandate
page's `outcome` flash. `MandateController` gains the `accepted` outcome and words it with `MandateRules.PartyWords`;
`templates/index.html` loses its `accepted` case. No server, DTO or API change.

**Tech Stack:** Kotlin, Spring Boot MVC + Thymeleaf, `RestClient` + `MockRestServiceServer`, `MockMvc` standalone
setup, JUnit 5 + `kotlin.test`, mockito-kotlin, esbuild for the web app's CSS bundle.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/409 and
`docs/superpowers/specs/2026-11-28-accepted-assignment-redirect-design.md`. The approved prototype is
`modules/ndopify-partner-central/src/main/html/v2/` (`index.html`, `mandate.html`, `assets/js/partner-central.js`);
it is ported by Task 2 and Task 3 — its JavaScript simulation becomes a server redirect, never production code.

> **The design doc's *Prototype* section is stale:** it still says the prototype is left as it is, while the
> approved v2 prototype now navigates to `mandate.html?id=<id>&outcome=accepted` and renders the accepted flash. The
> human corrects that file on `main`; **no task edits it** — do not "fix" it in this branch.

## Global Constraints

- Scope: `modules/ndopify-partner-central` only. No `ndopify-server`, no `ndopify-dto`, no `ndopify-web-core` change,
  no release, no new endpoint, no new DTO field.
- The accept message is exactly: *Mandat accepté. `<Le client|Le bailleur|Le vendeur|L'acheteur>` est prévenu et
  reçoit vos coordonnées : contactez-le dès maintenant pour démarrer l'accompagnement.* — the party from
  `MandateRules.PartyWords.theUpper`, never a hard-coded *Le client*.
- A lookup failure never accepts the offer: 403/404/409 → `closed`, anything else or a `mandateId <= 0` → `error`,
  both back on `/#assignments-title` with the `assignment` flash.
- The two outcomes live under different flash keys: `assignment` (offers) carries only `declined`, `closed`, `error`;
  `outcome` (mandate page) carries the new `accepted`. `AssignmentController.ACCEPTED` is deleted.
- The redirect is a server redirect: no JavaScript is required and `home.js` is untouched (WEB-1).
- UI text is French; code, comments, logs and docs are English (DOC-4). Fixed page wording stays in the controller and
  the templates, never in `messages.properties`.
- Every changed behaviour carries a test that fails before it; the fix's first test is the regression test (TDD-1,
  TDD-4). Tests use `kotlin.test` assertions and mockito-kotlin (TDD-3).
- Rule IDs this change commits to: SOC-1, SOC-2, DRY-1, KISS-1, KISS-5, TDD-2, TDD-4, YAGNI-1, YAGNI-2, DOC-2, DOC-3,
  AUTH-2, API-3, WEB-1, WEB-5, A11Y-4, DS-4, DS-5.
- `docs/superpowers/specs/2026-11-28-accepted-assignment-redirect-design.md` is not edited here.
- Coverage and ktlint are gates: `mvn verify` must pass for the module.

## Review Focus

- **An accept whose read says the offer is gone (403, 404, 409):** the offer must not be accepted, and the agent must
  see *Ce mandat n'est plus disponible* on the offers. Covered in Task 3.
- **A read that answers an empty body or `mandateId <= 0`:** no accept, the *Action impossible* message — never a
  redirect to `/mandates/-1`. Covered in Task 1 (the default `Assignment()`), Task 3.
- **The flash key crossing the redirect:** `outcome=accepted` must arrive on the mandate page; a flash written under
  `assignment` silently shows nothing. Covered in Task 3 (the redirect's flash) and Task 2 (the wording).
- **A landlord's, a seller's or a buyer's mandate:** the confirmation must read *Le bailleur*, *Le vendeur*,
  *L'acheteur* — the *Le client* copy is exactly the bug. Covered in Task 2.
- **The home page still rendering an accepted outcome:** a stale `accepted` flash must render no alert at all rather
  than an empty gap or a module error. Covered in Task 4.

---

## Task 1: `NdAssignmentClient.get(id)`

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClient.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClientTest.kt`

**Interfaces:**
- Consumes: `GetAssignmentResponse` / `Assignment` from `ndopify-dto` (both already on `main`).
- Produces: `NdAssignmentClient.get(id: Long): Assignment` — the offer with its `mandateId`; an empty body answers the
  DTO's default `Assignment()` (`mandateId = -1`), which the caller treats as unreadable.

- [ ] **Step 1: Write the failing tests**

In `NdAssignmentClientTest`, after `pending()`:

```kotlin
@Test
fun get() {
    server.expect(requestTo("http://localhost:8080/v1/assignments/7"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(
            withSuccess(
                """{"assignment":{"id":7,"mandateId":201,"agentId":20,"status":"PENDING","score":0.8,""" +
                    """"createdAt":0,"modifiedAt":0,"expiresAt":4102444800000}}""",
                MediaType.APPLICATION_JSON,
            ),
        )

    val assignment = client.get(7)

    server.verify()
    assertEquals(7L, assignment.id)
    assertEquals(201L, assignment.mandateId)
}

@Test
fun `get - not the assignee`() {
    server.expect(requestTo("http://localhost:8080/v1/assignments/7"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withStatus(HttpStatus.FORBIDDEN))

    assertFailsWith<HttpClientErrorException> { client.get(7) }
}
```

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=NdAssignmentClientTest`
Expected: compilation failure — `get` is unresolved.

- [ ] **Step 3: Implement `get`**

Add the imports `com.wutsi.ndopify.mandate.dto.Assignment` and `com.wutsi.ndopify.mandate.dto.GetAssignmentResponse`,
and after `pending`:

```kotlin
/**
 * The offer, for its mandate id. Like accept and decline, ndopify-server answers it only to the offer's agent (or an
 * admin): a stranger's is a 403, a gone one a 404.
 */
fun get(id: Long): Assignment =
    rest.get()
        .uri("/v1/assignments/{id}", id)
        .retrieve()
        .body<GetAssignmentResponse>()
        ?.assignment
        ?: Assignment()
```

- [ ] **Step 4: Run them to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=NdAssignmentClientTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClient.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/client/ndopify/NdAssignmentClientTest.kt
git commit -m "feat(npc): read an assignment for its mandate id" -m "Refs #409"
```

---

## Task 2: The mandate page's `accepted` outcome

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt` (the
  outcome constants and `outcome()`)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt`
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (the mandate page's outcome sentence)

**Interfaces:**
- Consumes: `MandateView.words` (`MandateRules.PartyWords`), unchanged.
- Produces: `MandateController.ACCEPTED = "accepted"` and its `outcome` flash wording — Task 3 redirects with it.
  `outcomeStyle` stays `success` (the `else` branch), and `mandate.html` needs no change: its
  `[data-mandate-flash]` alert already renders `outcomeText` / `outcomeStyle` above the contact card.

- [ ] **Step 1: Write the failing tests**

In `MandateControllerTest`, after `outcome - sent`:

```kotlin
@Test
fun `outcome - accepted`() {
    // What an acceptance leaves: the mandate is ASSIGNED (MANDATE's own status)
    doReturn(MANDATE).whenever(mandateClient).get(201)

    val result = mvc.perform(get("/mandates/201").flashAttr("outcome", MandateController.ACCEPTED)).andReturn()

    assertEquals(
        "Mandat accepté. Le client est prévenu et reçoit vos coordonnées : contactez-le dès maintenant pour démarrer " +
            "l'accompagnement.",
        model(result)["outcomeText"],
    )
    assertEquals("success", model(result)["outcomeStyle"])
}

@Test
fun `outcome - accepted names the mandate's party`() {
    doReturn(MANDATE.copy(mandateType = MandateType.LISTING)).whenever(mandateClient).get(201)
    val landlord = mvc.perform(get("/mandates/201").flashAttr("outcome", MandateController.ACCEPTED)).andReturn()

    doReturn(MANDATE.copy(listingType = ListingType.SALE)).whenever(mandateClient).get(201)
    val buyer = mvc.perform(get("/mandates/201").flashAttr("outcome", MandateController.ACCEPTED)).andReturn()

    doReturn(MANDATE.copy(mandateType = MandateType.LISTING, listingType = ListingType.SALE))
        .whenever(mandateClient).get(201)
    val seller = mvc.perform(get("/mandates/201").flashAttr("outcome", MandateController.ACCEPTED)).andReturn()

    assertTrue((model(landlord)["outcomeText"] as String).startsWith("Mandat accepté. Le bailleur est prévenu"))
    assertTrue((model(buyer)["outcomeText"] as String).startsWith("Mandat accepté. L'acheteur est prévenu"))
    assertTrue((model(seller)["outcomeText"] as String).startsWith("Mandat accepté. Le vendeur est prévenu"))
}
```

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateControllerTest`
Expected: compilation failure — `MandateController.ACCEPTED` is unresolved.

- [ ] **Step 3: Implement it**

In the companion object of `MandateController`, next to `SENT`:

```kotlin
// The offer just accepted on the Espace agent: AssignmentController redirects here with it
const val ACCEPTED = "accepted"
```

As the first branch of `outcome()`'s `when`:

```kotlin
ACCEPTED ->
    "Mandat accepté. ${view.words.theUpper} est prévenu et reçoit vos coordonnées : " +
        "contactez-le dès maintenant pour démarrer l'accompagnement."
```

The style needs nothing: `success` is the `else` branch. In `modules/ndopify-partner-central/CLAUDE.md`, in the mandate
page paragraph, add `accepted` to the outcomes the `outcome` flash words (`cancelled`, `changed`, `error`, `sent`,
`resent`, …), saying it is the confirmation after accepting an offer on the Espace agent and that it names the party
through `MandateRules.PartyWords`.

- [ ] **Step 4: Run them to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=MandateControllerTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateController.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/mandate/MandateControllerTest.kt \
  modules/ndopify-partner-central/CLAUDE.md
git commit -m "feat(npc): word the accepted outcome on the mandate page" -m "Refs #409"
```

---

## Task 3: Accepting reads the mandate, accepts, then lands on it

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt`
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentControllerTest.kt`
- Modify: `modules/ndopify-partner-central/CLAUDE.md` (the Espace agent paragraph on `AssignmentController`)

**Interfaces:**
- Consumes: `NdAssignmentClient.get` (Task 1), `MandateController.OUTCOME` / `MandateController.ACCEPTED` (Task 2).
- Produces: `POST /assignments/{id}/accept` → `redirect:/mandates/{mandateId}` with
  `flash("outcome" = "accepted")`; `POST /assignments/{id}/decline` unchanged
  (`redirect:/#assignments-title`, `flash("assignment" = "declined")`). `AssignmentController.ACCEPTED` is removed.

- [ ] **Step 1: Write the failing tests**

Replace `AssignmentControllerTest`'s `accept()` and the accept failure tests with (the decline tests stay, plus the
`decline` `verify` below):

```kotlin
private fun offer(mandateId: Long) = Assignment(id = 7, mandateId = mandateId, agentId = 20, status = AssignmentStatus.PENDING)

@Test
fun accept() {
    doReturn(offer(201)).whenever(client).get(7)

    val result = mvc.perform(post("/assignments/7/accept")).andReturn()

    verify(client).accept(7)
    assertEquals("/mandates/201", result.response.redirectedUrl)
    assertEquals("accepted", result.flashMap["outcome"])
    assertNull(result.flashMap["assignment"])
}

@Test
fun decline() {
    val result = mvc.perform(post("/assignments/7/decline")).andReturn()

    verify(client).decline(7)
    verify(client, never()).get(7)
    assertEquals("/#assignments-title", result.response.redirectedUrl)
    assertEquals("declined", result.flashMap["assignment"])
}

@Test
fun `accept - a read that says the offer is gone does not accept it`() {
    for (status in listOf(HttpStatus.FORBIDDEN, HttpStatus.NOT_FOUND, HttpStatus.CONFLICT)) {
        doThrow(HttpClientErrorException(status)).whenever(client).get(7)

        val result = mvc.perform(post("/assignments/7/accept")).andReturn()

        assertEquals("/#assignments-title", result.response.redirectedUrl)
        assertEquals("closed", outcome(result))
    }
    verify(client, never()).accept(7)
}

@Test
fun `accept - an unreadable offer is an error and is not accepted`() {
    doThrow(HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR)).whenever(client).get(7)
    assertEquals("error", outcome(mvc.perform(post("/assignments/7/accept")).andReturn()))

    doThrow(ResourceAccessException("timeout")).whenever(client).get(7)
    assertEquals("error", outcome(mvc.perform(post("/assignments/7/accept")).andReturn()))

    verify(client, never()).accept(7)
}

@Test
fun `accept - a response without a mandate is an error and is not accepted`() {
    doReturn(Assignment(id = 7, mandateId = -1, agentId = 20)).whenever(client).get(7)

    val result = mvc.perform(post("/assignments/7/accept")).andReturn()

    assertEquals("/#assignments-title", result.response.redirectedUrl)
    assertEquals("error", outcome(result))
    verify(client, never()).accept(7)
}
```

Keep `accept - no longer pending` (409), `accept - unknown offer` (404), `accept - bad request` (400),
`accept - server error` (500) and `decline - not the assignee` / `decline - unreachable`: each accept one stubs
`doReturn(offer(201)).whenever(client).get(7)` before the failing accept. Imports to add: `com.nhaarman.mockitokotlin2.never`,
`com.wutsi.ndopify.mandate.dto.Assignment`, `com.wutsi.ndopify.mandate.dto.AssignmentStatus`, `kotlin.test.assertNull`.

- [ ] **Step 2: Run them to verify they fail**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=AssignmentControllerTest`
Expected: FAIL — `accept` still redirects to `/#assignments-title` with `accepted` under `assignment`.

- [ ] **Step 3: Implement it**

Rewrite the controller as (the class KDoc gains the read-before-accept paragraph):

```kotlin
/**
 * Accepting or declining an offer of the Espace agent.
 *
 * Accepting reads the offer first for its mandate id and only then accepts: the agent lands on the mandate it just
 * took (its contact details and its next step), so a page we cannot route to must not consume the offer — a failed
 * read leaves it untouched. The two outcomes live under different flash keys because they show on different pages:
 * [OUTCOME] (`declined`, [CLOSED], [FAILED]) on the offers, `MandateController.OUTCOME` (`accepted`) on the mandate.
 *
 * The assignment id comes from the URL: ndopify-server only lets the offer's agent (from the token) act on it. An
 * offer that's no longer open (expired, already answered: 409; someone else's: 403; gone: 404) is [CLOSED], not an
 * error: the page it was on was just stale.
 */
```

```kotlin
    @PostMapping("/{id}/accept")
    fun accept(@PathVariable id: Long, redirect: RedirectAttributes): String {
        val mandateId =
            try {
                client.get(id).mandateId
            } catch (ex: RestClientException) {
                return offers(failure(id, "readable", ex), redirect)
            }
        if (mandateId <= 0) {
            LOGGER.warn("Offer $id carries no mandate")
            return offers(FAILED, redirect)
        }

        try {
            client.accept(id)
        } catch (ex: RestClientException) {
            return offers(failure(id, "accepted", ex), redirect)
        }
        redirect.addFlashAttribute(MandateController.OUTCOME, MandateController.ACCEPTED)
        return "redirect:/mandates/$mandateId"
    }

    @PostMapping("/{id}/decline")
    fun decline(@PathVariable id: Long, redirect: RedirectAttributes): String {
        try {
            client.decline(id)
        } catch (ex: RestClientException) {
            return offers(failure(id, "declined", ex), redirect)
        }
        return offers(DECLINED, redirect)
    }

    /** The outcome for a call that failed on offer [id]: [CLOSED] when the offer is no longer open, [FAILED] otherwise. */
    private fun failure(id: Long, action: String, ex: RestClientException): String {
        if (ex is HttpClientErrorException) {
            LOGGER.warn("Offer $id not $action: ${ex.statusCode}")
            return if (ex.statusCode.value() in CLOSED_STATUSES) CLOSED else FAILED
        }
        LOGGER.error("Offer $id not $action", ex)
        return FAILED
    }

    private fun offers(outcome: String, redirect: RedirectAttributes): String {
        redirect.addFlashAttribute(OUTCOME, outcome)
        // The outcome shows at the top of the offers, below the profile: land there, not at the top of the page.
        return "redirect:/#assignments-title"
    }
```

Delete `accepted` from the companion object (`ACCEPTED`), and the old `answer(...)`.

In `modules/ndopify-partner-central/CLAUDE.md`, in the Espace agent paragraph, replace the `AssignmentController`
sentence: accepting reads `GET /v1/assignments/{id}` for its `mandateId`, accepts, and redirects to
`/mandates/{id}` with the mandate page's `outcome=accepted`; a failed read (403/404/409 → `closed`, else `error`) or a
missing mandate id does not accept the offer; declining stays on `/#assignments-title` with `assignment=declined`, and
the `assignment` vocabulary is now `declined`, `closed`, `error`.

- [ ] **Step 4: Run them to verify they pass**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=AssignmentControllerTest,MandateControllerTest,NdAssignmentClientTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentController.kt \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/assignment/AssignmentControllerTest.kt \
  modules/ndopify-partner-central/CLAUDE.md
git commit -m "feat(npc): accept an offer by landing on its mandate" -m "Refs #409"
```

---

## Task 4: The Espace agent loses its accepted outcome

**Files:**
- Modify: `modules/ndopify-partner-central/src/main/resources/templates/index.html` (the outcome switch and the head
  comment)
- Modify: `modules/ndopify-partner-central/src/main/assets/css/home.css` (the `.alert__link` comment only)
- Test: `modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt`

**Interfaces:**
- Consumes: the `assignment` flash vocabulary after Task 3 (`declined`, `closed`, `error`).
- Produces: no `accepted` case in `templates/index.html`; `.alert__link` kept for `mandate/document-new.html`.

- [ ] **Step 1: Write the failing test**

In `HomeTemplateTest`, delete the `"accepted, Mandat accepté",` row of the `outcome` `@CsvSource` and add:

```kotlin
@Test
fun `an accepted outcome renders nothing on the offers`() {
    val page = render(get("/").flashAttr("assignment", "accepted"))

    assertNull(page.selectFirst("[data-assignment-outcome]"))
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=HomeTemplateTest`
Expected: FAIL — the accepted block still renders *Mandat accepté*.

- [ ] **Step 3: Remove the case**

In `templates/index.html`, delete the `th:case="'accepted'"` block (the success alert with *Mandat accepté*, *Le client
est prévenu et reçoit vos coordonnées : il va vous contacter.* and the *Voir mes mandats* link), keeping `declined`,
`closed` and `error` as they are. In the file's head comment, change `("accepted", "declined", "closed" or "error")` to
`("declined", "closed" or "error")`.

In `src/main/assets/css/home.css`, reword the comment above `.alert__link` (keep the rule: `mandate/document-new.html`
still uses it) to say it is the link under an outcome message, on the mandate document pages.

- [ ] **Step 4: Run it to verify it passes**

Run: `cd modules/ndopify-partner-central && mvn test -Dtest=HomeTemplateTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add modules/ndopify-partner-central/src/main/resources/templates/index.html \
  modules/ndopify-partner-central/src/main/assets/css/home.css \
  modules/ndopify-partner-central/src/test/kotlin/com/wutsi/ndopify/npc/ui/home/HomeTemplateTest.kt
git commit -m "feat(npc): drop the Espace agent's accepted outcome" -m "Refs #409"
```

---

## Task 5: Full verification

**Files:** none (verification only).

- [ ] **Step 1: Run the module's gate**

Run: `cd modules/ndopify-partner-central && mvn verify`
Expected: BUILD SUCCESS — ktlint, the unit tests and the coverage gate pass (the frontend build needs network for
`npm ci`; no MySQL and no ndopify-server needed).

- [ ] **Step 2: Confirm the scope**

Run: `git diff --name-only origin/main -- modules/ndopify-dto modules/ndopify-server modules/ndopify-web modules/ndopify-esignature modules/ndopify-web-core`
Expected: no output.
Run: `git status --porcelain`
Expected: clean, and no change to `docs/superpowers/specs/2026-11-28-accepted-assignment-redirect-design.md` nor to
`modules/ndopify-partner-central/src/main/html/` (the prototype was approved and committed before this branch's work).

- [ ] **Step 3: Report**

Report the test counts and the module gate, and state that no DTO or server change (hence no release) was needed and
that the design doc's stale *Prototype* section is left to the human.
