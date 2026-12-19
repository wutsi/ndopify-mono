# Make Server Error Responses Carry Only the Code and the Trace Id — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An unexpected server exception and an optimistic or pessimistic lock failure answer the caller with the error
code and the trace id only; the exception's text stays in the server log under that trace id, while a `WutsiException`'s
designed message and the framework 4xx messages keep being returned as today.

**Architecture:** One class changes, `ndopify-server`'s `com.wutsi.ndopify.error.endpoint.ControllerErrorHandler`. Its
generic `Throwable` handler stops falling back to `e.message` for a non-`WutsiException`, and the two locking handlers
stop copying `e.message`; every other handler keeps its message. The full exception still reaches the log because
`ControllerErrorHandler.log` keeps calling `KVLogger.setException(e)`, and the request log already carries the
`X-Trace-ID` the response echoes. No DTO, endpoint, migration or web-app change.

**Tech Stack:** Kotlin, Spring Boot (Spring MVC `@RestControllerAdvice`), Maven, `kotlin.test`, mockito-kotlin.

**Spec:** https://github.com/wutsi/ndopify-mono/issues/666 — the enriched story body is the design of record; its
acceptance criteria AC1–AC6 are cited by label in the tests and the QA scripts.

## Global Constraints

- **SEC-4, SEC-5** — no exception text, SQL, table/index name, submitted value or entity class name in the response of
  an unexpected error or a lock failure; the error carries its code and trace id, and the log keeps the rest.
- **API-1, API-3, API-4** — the `Error`/`ErrorResponse` contract, every error code, its meaning and its status are
  unchanged; `message` stays an optional human-readable field, so leaving it unset is compatible.
- **SEC-4 / PRIV-13** — the change removes data from an outbound response; it adds none to a log, and the log line
  still carries only ids, statuses and the throwable.
- **TDD-1, TDD-2, TDD-4** — the three leaking behaviours get a failing test first; the tests assert the response body
  through the handler's public methods, and the unchanged branches get regression tests that fail if their message is
  stripped.
- **SOC-1, DRY-1** — one place owns the mapping from a throwable to an `ErrorResponse`: the handler. No endpoint adds a
  try/catch, and the rule is not copied into a filter or a service.
- **KISS-1, YAGNI-1, YAGNI-2** — no new error code, DTO field, configuration key, log key or abstraction; only the
  three named responses change.
- **DOC-2, DOC-3** — the handler's KDoc says why an unexpected error and a lock failure echo no text and why a
  `WutsiException` and the framework 4xx still do; nothing goes in an `AGENTS.md`.
- **OPS-14** — the structured log keeps the trace id and the exception (class, message, stack trace); no new log field
  repeats the text the response dropped.
- **BIND-1** — every mechanism the plan uses already exists: `Error.message`, `HttpHeader.TRACE_ID`,
  `KVLogger.setException`, and the `non_null` Jackson inclusion that omits a null field.

## Review Focus

1. **A lock handler still copying `e.message`.** The optimistic and pessimistic handlers each pass `message = e.message`
   today; leaving either line turns a deadlock or a version race back into a SQL/entity-name leak (AC2/AC3).
2. **The generic handler falling back to `e.message`.** `onException` decides `message` between a `WutsiException`'s
   `Error` and the raw throwable; the fallback is the unexpected-error leak (AC1).
3. **Over-stripping.** Removing the message from a `WutsiException` or a framework 4xx breaks a page that shows it; a
   `BadRequestException` with a message and a missing-parameter request must both keep their text (AC4/AC5).
4. **The trace id dropped.** The response must still echo the request's `X-Trace-ID` on all three paths, or AC6's log
   lookup has nothing to join on.
5. **The exception no longer reaching the log.** `log` must keep `setException(e)`; the KV entry `error_message` becomes
   null, and only `exception_message` plus the stack trace still carry the text (AC6).
6. **A web-app or DTO change sneaking in.** The story keeps the contract and the pages as they are; the diff is one
   server class and its test.

---

## File Structure

Modified:

- `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/error/server/endpoint/ControllerErrorHandler.kt` — the three
  response paths and a class KDoc stating the rule.

Test:

- `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/error/server/endpoint/ControllerErrorHandlerTest.kt` — the
  failing tests for AC1–AC3, the regression tests for AC4/AC5, and the logger regression for AC6.

---

### Task 1: Strip the raw exception text from the three leaking responses (TDD)

**Files:**
- Modify: `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/error/server/endpoint/ControllerErrorHandler.kt`
- Test: `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/error/server/endpoint/ControllerErrorHandlerTest.kt`

**Interfaces:**
- Consumes: `ControllerErrorHandler.onException(HttpServletRequest, Throwable)`,
  `onObjectOptimisticLockingFailureException(HttpServletRequest, ObjectOptimisticLockingFailureException)`,
  `onPessimisticLockingFailureException(HttpServletRequest, PessimisticLockingFailureException)`,
  `onMissingServletRequestParameterException(HttpServletRequest, MissingServletRequestParameterException)`,
  `Error(code, message, …)`, `ErrorCode.*`, `HttpHeader.TRACE_ID`, `KVLogger.setException(Throwable)`.
- Produces: no new type or signature. The three handlers return `Error.message == null` for an unexpected exception and
  for either lock failure; the response's `Error.code` and `Error.traceId` are unchanged, and every other handler is
  unchanged.

- [ ] **Step 1: Write the failing tests for AC1–AC3**

In `ControllerErrorHandlerTest.kt`, hold the mock logger in a field and add a request helper, then the three tests.
Keep the two existing tests (they assert status/code and still pass):

```kotlin
class ControllerErrorHandlerTest {
    private val logger = mock<KVLogger>()
    private val handler = ControllerErrorHandler(logger)

    private fun request(traceId: String = "trace-666") =
        MockHttpServletRequest().apply { addHeader(HttpHeader.TRACE_ID, traceId) }

    @Test
    fun `unexpected exception - 500 with the code and trace id only`() {
        val response = handler.onException(
            request(),
            IllegalStateException("Table T_MANDATE is locked by transaction 42"),
        )

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.statusCode)
        assertEquals(ErrorCode.HTTP_INTERNAL, response.body?.error?.code)
        assertNull(response.body?.error?.message)
        assertEquals("trace-666", response.body?.error?.traceId)
    }

    @Test
    fun `optimistic locking failure - 409 with the code and trace id only`() {
        val response = handler.onObjectOptimisticLockingFailureException(
            request(),
            ObjectOptimisticLockingFailureException(MandateEntity::class.java, 1L),
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.MANDATE_VERSION_CONFLICT, response.body?.error?.code)
        assertNull(response.body?.error?.message)
        assertEquals("trace-666", response.body?.error?.traceId)
    }

    @Test
    fun `lock not acquired - 409 with the code and trace id only`() {
        val response = handler.onPessimisticLockingFailureException(
            request(),
            CannotAcquireLockException("Deadlock found when trying to get lock; try restarting transaction"),
        )

        assertEquals(HttpStatus.CONFLICT, response.statusCode)
        assertEquals(ErrorCode.HTTP_VERSION_CONFLICT, response.body?.error?.code)
        assertNull(response.body?.error?.message)
        assertEquals("trace-666", response.body?.error?.traceId)
    }
}
```

Imports to add: `com.wutsi.ndopify.common.dto.HttpHeader`, `com.wutsi.ndopify.platform.logger.KVLogger`,
`kotlin.test.assertNull` (and keep the existing `mock`, entity and Spring imports). The two existing tests keep using
`handler`; replace their `ControllerErrorHandler(mock())` construction with the field.

- [ ] **Step 2: Run the tests to verify they fail**

Run:
`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ControllerErrorHandlerTest' -Dsurefire.failIfNoSpecifiedTests=false`

Expected: the three new tests FAIL on `assertNull(...)` — the message is the raw exception text. The two existing
tests PASS.

- [ ] **Step 3: Change the three response paths in `ControllerErrorHandler.kt`**

In `onException`, replace the message expression (the current line falls back to `e.message` for a non-`WutsiException`):

```kotlin
            // Only a WutsiException's designed Error is echoed; an unexpected exception's text stays in the log (SEC-5)
            message = error?.message,
```

In `onObjectOptimisticLockingFailureException` and `onPessimisticLockingFailureException`, delete their
`message = e.message,` argument; the code and status stay as they are.

Above `@RestControllerAdvice`, add the class KDoc that states the rule:

```kotlin
/**
 * Turns the server's errors into [ErrorResponse]s. A `WutsiException`'s designed `Error` and the framework 4xx
 * messages are echoed; an unexpected exception or a lock failure answers its code and trace id only, and its text
 * stays in the log (SEC-5).
 */
```

Leave `onAccessDeniedException`, `onAuthenticationException`, the framework 4xx handlers and `handleBadRequest`
unchanged: they still pass `e.message` (AC4/AC5).

- [ ] **Step 4: Run the tests to verify they pass**

Run the same command as Step 2. Expected: all five tests PASS.

- [ ] **Step 5: Add the regression tests for AC4, AC5 and AC6**

Add to the same class:

```kotlin
    @Test
    fun `a WutsiException keeps its designed message`() {
        val error = Error(code = ErrorCode.HTTP_INVALID_PARAMETER, message = "The title is too long")
        val response = handler.onException(request(), BadRequestException(error))

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, response.body?.error?.code)
        assertEquals("The title is too long", response.body?.error?.message)
    }

    @Test
    fun `a framework 4xx keeps its message`() {
        val response = handler.onMissingServletRequestParameterException(
            request(),
            MissingServletRequestParameterException("limit", "int"),
        )

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.HTTP_MISSING_PARAMETER, response.body?.error?.code)
        assertNotNull(response.body?.error?.message)
    }

    @Test
    fun `the exception still reaches the logger`() {
        val ex = IllegalStateException("boom")
        handler.onException(request(), ex)

        verify(logger).setException(ex)
    }
```

Imports to add: `com.nhaarman.mockitokotlin2.verify`, `com.wutsi.ndopify.error.dto.Error`,
`com.wutsi.ndopify.error.server.exception.BadRequestException`,
`org.springframework.web.bind.MissingServletRequestParameterException`, `kotlin.test.assertNotNull`.

- [ ] **Step 6: Run the tests and the formatter**

Run:
`mvn -Pfast -pl modules/ndopify-server -am test -Dtest='ControllerErrorHandlerTest' -Dsurefire.failIfNoSpecifiedTests=false`

Expected: all eight tests PASS.

Then run `mvn -pl modules/ndopify-server antrun:run@ktlint-format` and expect it to leave no violation.

- [ ] **Step 7: Run the module's full verification before the push**

Run: `mvn -pl modules/ndopify-server -am verify`

Expected: BUILD SUCCESS (the endpoint tests need the local MySQL on `root` with no password and SMTP on
`localhost:1025`; see the module `AGENTS.md`).

- [ ] **Step 8: Commit**

```bash
git add modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/error/server/endpoint/ControllerErrorHandler.kt \
        modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/error/server/endpoint/ControllerErrorHandlerTest.kt
git commit -m "fix(server): answer unexpected and lock errors with the code and trace id only (#666)"
```

---

## QA

The profile configures no `qa` block (`qa.ui`/`qa.api` are off), so every script is `manual`, with the reason no runner
checks it. Run these on TEST after the deployment: AC1 and AC5 are plain `curl`; AC4 needs a valid sign-in credential;
AC2 and AC3 need a concurrent-write race; AC6 needs the server log.

```yaml
- ac: AC1
  type: manual
  title: An unexpected 500 carries the code and the trace id, not the exception text
  expect:
    - A `POST /v1/otp` with the TEST tenant's `X-Tenant-ID`, `X-Trace-ID: qa-666-1` and a malformed JSON body (`{`) answers HTTP 500 with `error.code` `urn:wutsi:ndopify:error:http:unexpected-error` and `error.traceId` `qa-666-1`.
    - The response has no `error.message`, and its text contains no parser or exception wording, class name or submitted content.
  note: no runner on — the project profile configures no qa.api; the malformed body is the deterministic request that reaches the generic handler.

- ac: AC2
  type: manual
  title: A lost optimistic-lock race carries the code and the trace id, not the exception text
  expect:
    - Two concurrent updates of the same versioned record (e.g. the same mandate from two sessions) leave one 200 and one HTTP 409; the 409 carries that record's `*_version-conflict` code (or `urn:wutsi:ndopify:error:http:version-conflict`), no `error.message`, and echoes the `X-Trace-ID` it was sent.
  note: concurrency — the TEST API cannot lose this race on demand; the handler test pins it.

- ac: AC3
  type: manual
  title: An unacquired row lock carries the code and the trace id, not the exception text
  expect:
    - A write that cannot acquire its row lock (two transactions locking the same rows in opposite order, or a lock-wait timeout) answers HTTP 409 `urn:wutsi:ndopify:error:http:version-conflict`, with no `error.message`, echoing the `X-Trace-ID` it was sent.
  note: concurrency — a deadlock must be induced; the handler test pins it.

- ac: AC4
  type: manual
  title: A WutsiException's designed message is still returned
  expect:
    - A request that raises a WutsiException with a message still answers its status, its code and that exact text — e.g. `POST /v1/auth` with a valid credential and an unknown `applicationCode` answers `urn:wutsi:ndopify:error:application:not-found` with `Application not found: <code>`.
  note: no runner on — the sign-in case needs a valid credential; the handler test pins it.

- ac: AC5
  type: manual
  title: Missing-parameter, wrong-method and not-found messages are unchanged
  expect:
    - A request missing a required query parameter answers HTTP 400 `urn:wutsi:ndopify:error:http:missing-parameter` with a non-empty `error.message` naming the parameter.
    - A request with an unsupported method answers HTTP 404 `urn:wutsi:ndopify:error:http:method-not-supported` with a non-empty framework message.
    - A request to an unknown path answers HTTP 404 `urn:wutsi:ndopify:error:http:not-found` with a non-empty framework message.
  note: no runner on — plain `curl` against TEST; the handler test pins the same branches.

- ac: AC6
  type: manual
  title: The trace id still finds the full exception in the server log
  expect:
    - For the AC1 request's `X-Trace-ID` (and any AC2/AC3 failure's), the server log line with that trace id carries the exception's class, message and stack trace.
  note: server log — needs access to the TEST log; the handler test pins `setException` with the original throwable.
```
