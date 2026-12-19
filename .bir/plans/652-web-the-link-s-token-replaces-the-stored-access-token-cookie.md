# The link's token replaces the stored access-token cookie (#652) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `GET /match/{id}?token=…` and `GET /visits/{id}?token=…` store a well-formed token in the access-token cookie **even when the visitor is already signed in**, then redirect to the same address without the token. A malformed token still renders `match-link` / `visit-link` (`expired`) and leaves the existing cookie untouched.

**Architecture:** `ndopify-web` only: two controllers lose their "signed in → drop the token" branch, their KDocs and the module `CLAUDE.md` state the new rule and the accepted login-CSRF risk, and the controller tests flip. No template, no CSS, no DTO, no web-core release (`AccessTokenService.set` already overwrites the same-named cookie).

**Tech Stack:** Kotlin, Spring MVC standalone `MockMvc`, `kotlin.test`, `mockito-kotlin`.

**Spec:** story #652 (its body is the design). `UI: no`, `Shared code: none`, no prototype, no PRD.

## Baseline (measured on `origin/main` c5c2cccc2)

- `MatchController.index` (`ui/match/MatchController.kt`, ~line 98) and `VisitController.index` (`ui/visit/VisitController.kt`, ~line 98) both start with `if (!token.isNullOrBlank()) { if (signedIn()) return redirect(PortalLink.withoutToken(request)); if (!PortalLink.isToken(token)) return link(REASON_EXPIRED, model); accessTokenService.set(token); return redirect(...) }`.
- The private no-arg `signedIn()` is also used by the `signedIn(call, model, action)` overload, so it stays; only its KDoc ("a live session the link must never replace") changes. `PortalLink` and `AccessTokenService` are untouched.
- Tests to flip: `MatchControllerTest` and `VisitControllerTest`, both named ``a link never replaces a live session``. Existing and kept: `tokenIsStoredAndStripped`, `tokenIsSetInTheCookie` (match), ``token that is not a JWT is not kept`` / ``invalid token shape``.
- Prose that states the old rule (grep `never replaces\|live session\|forwarded e-mail` in `modules/ndopify-web`): the two controller KDocs and two bullets of `modules/ndopify-web/CLAUDE.md` *Cross-cutting rules* ("A match link's `?token=` goes into the cookie and is stripped … only without a live session" and "A visit link's `?token=` takes the match link's handling"). `modules/ndopify-web/CLAUDE.md` is 11,535 B of a 16,000 B budget.

## Global Constraints

- Rules this change commits to: TRUST-2 (a decoded-but-unverified token still never authorizes: the controller does not decode the token, it only stores it; ndopify-server checks it on every call and a 401 still clears the cookie), SEC-4 (the token is never logged, not even in the new path), AUTH-2 (authorization stays on the server), DOC-3 (KDoc and `CLAUDE.md` ship in the same PR), DRY-1 / DRY-4 (the token handling stays identical in the two controllers, as today; no shared helper is extracted for a 4-line block, that is a DRY-4 call the module already made), KISS-1 and YAGNI-1 (delete the branch; no flag, no comparison of identities, no confirmation page), TDD-2 (tests assert the redirect, the `set` call and the page rendered with the new cookie, not internals).
- The accepted risk is the product owner's decision, recorded in the story: a link can sign the visitor in as the token's customer (login CSRF); the link is the customer's credential, the newest wins. It is documented, not mitigated: do **not** add a confirmation step, an identity comparison (the web app reads claims without verifying them) or a new parameter.
- A malformed token keeps the existing cookie: `accessTokenService.set` and `.remove` are both never called in that path.
- Every page keeps working without JavaScript; no template changes.
- `src/main/html/` is never touched.

## Review Focus

- The order inside the `token` block: the shape check must run **before** `set`, and `set` must never be reached for a malformed token, signed in or not. A refactor that sets first and validates after would overwrite a good cookie with garbage.
- Both controllers must change identically (match and visit): a one-sided fix reproduces the bug on the other link.
- Any remaining statement of the old rule: grep `never replaces`, `live session`, `forwarded e-mail`, `never kept` in `modules/ndopify-web` (KDoc, `CLAUDE.md`, test names, comments).
- The redirect keeps every parameter but `token` (`?answer=`, `?visit=`, `?cancel=`, `?feedback=`) so a flash survives the swap.
- No log line carries the token (SEC-4).

---

### Task 1: `MatchController` stores the token even when signed in

**Files:**
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/match/MatchController.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/match/MatchControllerTest.kt`

- [ ] **Step 1: Write the failing tests.** In `MatchControllerTest`, replace ``a link never replaces a live session`` with:

```kotlin
@Test
fun `a link's token replaces a live session's cookie`() {
    MatchFixtures.signIn()

    val result = request("/match/12?token=aaa.bbb.ccc&utm=mail")

    verify(accessTokenService).set("aaa.bbb.ccc")
    assertEquals(302, result.response.status)
    assertEquals("/match/12?utm=mail", result.response.getHeader(HttpHeaders.LOCATION))
    verify(matchClient, never()).get(any())
}

@Test
fun `a malformed token keeps a live session's cookie`() {
    MatchFixtures.signIn()

    listOf("abc", "a.b", "a.b.c.d", "a.b;c.d", "a.b c.d").forEach { token ->
        val result = perform(get("/match/12").param("token", token))

        assertEquals(MatchController.VIEW_LINK, result.modelAndView?.viewName, token)
        assertEquals(MatchController.REASON_EXPIRED, result.modelAndView?.model?.get("reason"), token)
    }
    verify(accessTokenService, never()).set(any())
    verify(accessTokenService, never()).remove()
}
```

Keep every other test unchanged. Follow the file's existing helpers (`request`, `perform`, `MatchFixtures.signIn()`); if `signIn()` leaves a security context between tests, the file already clears it, reuse that pattern. Optionally add one test that signs in as customer A, sends B's token with the real `AccessTokenService` (`realTokens()`) and asserts the `Set-Cookie` header carries B's token (copy `tokenIsSetInTheCookie`).

- [ ] **Step 2: Run them and watch the first fail.** `cd modules/ndopify-web && mvn -Pfast test -Dtest='MatchControllerTest'`. Expected: ``a link's token replaces …`` fails (`set` never called); the malformed-token test already passes (it pins the behaviour so it cannot regress).

- [ ] **Step 3: Implement.** In `MatchController.index`, replace the `token` block with:

```kotlin
if (!token.isNullOrBlank()) {
    if (!PortalLink.isToken(token)) {
        // Not a token: setting it as a cookie value could even fail (`;`, space, `"`, `,`); the existing cookie stays
        return link(REASON_EXPIRED, model)
    }
    // The newest link wins, even over a live session: a stale cookie from an earlier link was sending the customer to
    // `not-yours` (login CSRF accepted: the link is the customer's credential).
    accessTokenService.set(token)
    return redirect(PortalLink.withoutToken(request))
}
```

Then update the class KDoc: replace the sentence "A `token` arriving while the visitor is already signed in is never kept: it is dropped, the address cleaned (302) and the page rendered with the existing session, since a forwarded e-mail must not take over a signed-in customer (the web app reads claims without verifying them, so it never compares identities)." with: "A well-formed `token` replaces the cookie even when the visitor is already signed in: the newest link wins, because a stale cookie from an earlier link (another match, customer or mandate) would otherwise send the customer to `not-yours`. The accepted risk is login CSRF, a link signing the visitor in as the token's customer: the link is the customer's credential, and the web app never compares identities (it reads claims without verifying them), ndopify-server checks the token on every call. A `token` that is not JWT-shaped is never kept and leaves the existing cookie untouched: `match-link` with `reason = \"expired\"`." (Adjust the paragraph's first sentence, "With a `token`, it is kept…", so the two do not repeat each other.) Update the private `signedIn()` KDoc to "True when the security context already holds a sign-in." Remove no import unless it became unused (grep it: ktlint does not report unused imports here).

- [ ] **Step 4: Run the class again, expect green.** `mvn -Pfast test -Dtest='MatchControllerTest'`.

- [ ] **Step 5: Commit** (`feat(web): the match link's token replaces the stored access-token cookie`, `Refs #652`).

### Task 2: `VisitController` does the same

**Files:**
- Modify: `modules/ndopify-web/src/main/kotlin/com/wutsi/ndopify/web/ui/visit/VisitController.kt`
- Test: `modules/ndopify-web/src/test/kotlin/com/wutsi/ndopify/web/ui/visit/VisitControllerTest.kt`

- [ ] **Step 1: Write the failing tests.** Replace ``a link never replaces a live session`` with the visit twins of Task 1's two tests (`/visits/9?token=aaa.bbb.ccc&cancel=done` → `set("aaa.bbb.ccc")`, 302 to `/visits/9?cancel=done`, `visitClient.get` never called; and the malformed-token test for a signed-in visitor asserting `VisitController.VIEW_LINK`, `REASON_EXPIRED`, no `set`, no `remove`). Keep ``invalid token shape`` and the signed-out token test unchanged.

- [ ] **Step 2: Run and watch the first fail.** `mvn -Pfast test -Dtest='VisitControllerTest'`.

- [ ] **Step 3: Implement.** Same block as Task 1 in `VisitController.index`. Update the class KDoc the same way: the sentence "A `token` arriving while the visitor is already signed in is never kept either: it is dropped, … never compares identities)." becomes the replace-the-cookie rule and the accepted login-CSRF risk (it may point to `MatchController`'s KDoc for the reasoning instead of repeating it). Update the private `signedIn()` KDoc as in Task 1.

- [ ] **Step 4: Run the class, expect green.** `mvn -Pfast test -Dtest='VisitControllerTest'`.

- [ ] **Step 5: Commit** (`feat(web): the visit link's token replaces the stored access-token cookie`, `Refs #652`).

### Task 3: Documentation

**Files:**
- Modify: `modules/ndopify-web/CLAUDE.md`

- [ ] **Step 1: Rewrite the two bullets.** In *Cross-cutting rules*, the match-link bullet's first sentence ("A match link's `?token=` goes into the cookie and is stripped from the address only without a live session; with one, any incoming token is dropped instead and an incoming token never replaces a live session, so a forwarded link never swaps the customer.") becomes: "A match link's `?token=` always goes into the cookie, replacing a live session's (the newest link wins: a stale cookie from an earlier link sent customers to `not-yours`; login CSRF is the accepted risk, the link being the customer's credential), and is stripped from the address." Keep the rest of the bullet; its clause "a `token` that isn't JWT-shaped → `expired`, never set as a cookie" gains "and the existing cookie is kept". The visit-link bullet ("takes the match link's handling") needs no change. Net size must not grow past the 16,000 B budget (`python3 .github/tools/check_agents.py`).

- [ ] **Step 2: Grep for leftovers.** `grep -rn "never replaces\|live session\|never kept\|forwarded e-mail" modules/ndopify-web/src modules/ndopify-web/CLAUDE.md` finds nothing that states the old rule.

- [ ] **Step 3: Commit** (`docs(web): the link's token replaces the access-token cookie`, `Refs #652`).

### Task 4: Verify

- [ ] `cd modules/ndopify-web && mvn verify` (ktlint, the whole module suite, the JaCoCo gate). Then `python3 .github/tools/check_agents.py` from the repository root.
- [ ] Manual check (optional, local server): sign in with link A, open link B: B's page, address clean; open `?token=abc`: the `expired` page, then reload `/match/{id}` without a token still shows B's page.
