# mail, server: route QA-domain TEST e-mail to Mailpit — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-011
**Story:** [#965](https://github.com/wutsi/ndopify-mono/issues/965) (`UI: no`)
**Base:** ab4610b760eff903fdb99418e75fcfe7453c20cc
**Builds on:** none

**Stands on:** merged #952/#953 (the TEST QA personas and the QA persona section of `modules/ndopify-server/README.md`), merged #954 (PR #963; the *QA data on TEST* section of `modules/ndopify-server/README.md`, which this plan keeps), the TEST deploy workflow `.github/workflows/ndopify-server-main.yml`, the shared mail library `modules/ndopify-mail` (`MailService`, `Email`, `EmailAttachment`, `EmailCalendar`, `Receipient`), the server's `MailConfiguration` and the TEST profile `application-test.yml` with its existing `QA_EMAIL_DOMAIN` value. It edits the mail paragraph and deployed-profiles list of the server README and inserts *E-mail delivery on TEST (Mailpit)* before *QA persona sign-in on TEST*; no code, test or script from #954 is used.

**Goal:** On TEST, an e-mail addressed to the QA domain is delivered through Mailpit's HTTP send API (`POST /api/v1/send`, basic authentication of the `MAILPIT_USER` / `MAILPIT_PASSWORD` credentials) to the hosted Mailpit inbox and never over SMTP, while every other TEST e-mail goes over SMTP to its real recipient as today: every template, with its sender address and display name, recipient, subject, `Content-Language` header, HTML body and attachments (a QA-domain visit e-mail arrives without its iCalendar part — the accepted TEST-only limitation of PRD-011 §9 #4; SMTP copies keep it). The shared sender in `ndopify-mail` gains the Mailpit path and routes by the recipient's domain part; SMTP stays the default for local development, PROD, the sandbox and the test suite, and no route outside TEST ever takes Mailpit. The TEST profile enables the routing and reads the QA domain (`QA_EMAIL_DOMAIN`, the value TEST already sets for the QA personas) and `MAILPIT_SERVER_URL`, `MAILPIT_USER`, `MAILPIT_PASSWORD` from environment values with no default; the server refuses to start when the routing is enabled and any value is missing. The TEST deployment sets the three `MAILPIT_*` secrets on `ndopify-server-test` and keeps `QA_EMAIL_DOMAIN` and TEST's SMTP settings/secrets. A Mailpit outage or rejection on a QA-domain message is logged without credentials and never fails the action: one attempt, no retry, no SMTP fallback. The setup is documented in the server README and the mail library README.

**Architecture:** `ndopify-mail` adds `MailpitSender` (`com.wutsi.ndopify.platform.mail`): it holds the Mailpit URL, user, password and QA domain (validated in its constructor), builds Mailpit's `SendRequest` JSON from `Email` with Jackson and the JDK `HttpClient`, posts it with Basic authentication, sets 10 s connect and request timeouts, drops `Email.calendar` and throws `MailSendException` on a connection failure, an interrupt or a non-2xx answer. `MailpitSender.handles(recipient)` matches the recipient address's domain part against the QA domain case-insensitively. `MailService` adds an optional third constructor parameter `mailpit: MailpitSender? = null`: when set, a recipient at the QA domain goes to `MailpitSender` and never touches the `JavaMailSender`, while every other recipient takes the unchanged SMTP path; when null (the default, used by `ndopify-sandbox` and existing callers) every recipient takes SMTP as today. `ndopify-server` adds `MailpitProperties` (`@ConfigurationProperties("ndopify.mail.mailpit")`): `enabled` (`false` by default), `qa-domain`, `url`, `user`, `password`; when `enabled`, a blank value fails startup naming the property (same pattern as `QaSignInProperties`). `MailConfiguration` enables that properties class and builds `MailService(mail, from, MailpitSender(url, user, password, qaDomain))` only when `enabled`, else `MailService(mail, from)`. `application.yml` sets `ndopify.mail.mailpit.enabled: false` with the empty keys; `application-test.yml` sets `enabled: true` and maps `qa-domain` from `${QA_EMAIL_DOMAIN}`, `url` from `${MAILPIT_SERVER_URL}`, `user` from `${MAILPIT_USER}`, `password` from `${MAILPIT_PASSWORD}` with no default, keeping its `spring.mail` block and its SMTP health check. `.github/workflows/ndopify-server-main.yml`'s `deploy-test` adds the three `MAILPIT_*` secrets on `ndopify-server-test` and keeps `QA_EMAIL_DOMAIN`, `SMTP_*` and every other setting. No new module, build dependency, endpoint, DTO, migration, template or UI; `ndopify-sandbox` is unchanged. No structural change to `ARCHITECTURE.md`: no module, build dependency or server domain/endpoint is added; the module line still calls `ndopify-mail` the SMTP sender, which stays its default transport, and the TEST-only Mailpit routing is documented in the server README (log a contradiction with `--after-merge` if the reviewer judges that line wrong; never edit the file in this story).

**Interface (DEEP-7).** Callers know only `MailService(mail, from, mailpit = null)` and its unchanged `send(Email)`; the Mailpit transport sits behind it in `MailpitSender` (the dependency is a hosted external HTTP server: the tests cross the seam with a loopback `HttpServer`, and the SMTP path with GreenMail). The design was weighed against an interface `MailSender` with SMTP and Mailpit implementations behind a `MailServerProvider` that picks one by the recipient address; that design lost because `MailService` is the only caller, so the provider is a one-line dispatch that vanishes when inlined (`DEEP-1`), lifting the existing SMTP body into a new class is a refactor the story does not ask for (`TDD-6`), `MailSender` collides with Spring's `org.springframework.mail.MailSender` (the parent of the `JavaMailSender` the server already imports), and `ndopify-mail`'s server and sandbox callers already know one sender, `MailService`, with no transport to choose (`DEEP-2`, `KISS-1`, `KISS-5`, `YAGNI-1`). The routing predicate stays one place, `MailpitSender.handles`, called only by `MailService.send`.

**Tech Stack:** Kotlin, Spring Boot 4, `ndopify-mail`'s `MailService` with Jackson 2 (`jackson-module-kotlin` inherited from the root POM) and the JDK 25 `HttpClient`, `org.springframework.mail.MailSendException`, `ApplicationContextRunner`, `com.sun.net.httpserver.HttpServer` on ephemeral loopback ports for the tests, `YamlPropertySourceLoader`, `kotlin.test`, `mockito-kotlin`; Maven with ktlint and JaCoCo.

**Spec:** the enriched body of story #965 (AC1–AC6, Decisions, Dependencies, Risks, Assumptions, Out of scope) and PRD-011 §5.1–§5.3, §6, §7, §8, §9 #1–#10 (`.bir/prd/011-mailpit-email-delivery/README.md`). Paths below are relative to the repository root.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-mail/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailpitSender.kt` | New: Mailpit HTTP send transport (`POST /api/v1/send`, basic auth, bounded timeouts, settings validation, QA-domain match via `handles`, calendar omitted, no retry or fallback) |
| `modules/ndopify-mail/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailService.kt` | Add the optional `mailpit` constructor parameter; route a QA-domain recipient to it and every other recipient to the unchanged SMTP path |
| `modules/ndopify-mail/README.md` | List `MailpitSender` and `MailService`'s Mailpit routing in the contents table (targeted edit under the badge block) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/MailpitProperties.kt` | New: `ndopify.mail.mailpit.*` properties with startup validation when enabled |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/MailConfiguration.kt` | Enable `MailpitProperties`, build the Mailpit or SMTP `MailService`, KDoc |
| `modules/ndopify-server/src/main/resources/application.yml` | Add the documented `ndopify.mail.mailpit` keys (`enabled: false`, empty values) |
| `modules/ndopify-server/src/main/resources/application-test.yml` | Enable the routing and map `qa-domain`, `url`, `user`, `password` from `${QA_EMAIL_DOMAIN}`, `${MAILPIT_SERVER_URL}`, `${MAILPIT_USER}`, `${MAILPIT_PASSWORD}` with no default; keep `spring.mail` and the SMTP health check |
| `.github/workflows/ndopify-server-main.yml` | `deploy-test` passes `MAILPIT_SERVER_URL`, `MAILPIT_USER`, `MAILPIT_PASSWORD` from GitHub secrets to `ndopify-server-test`; keeps `QA_EMAIL_DOMAIN` and `SMTP_*` |
| `modules/ndopify-server/README.md` | Update the mail paragraph and the deployed-profiles environment list; add the *E-mail delivery on TEST (Mailpit)* section before *QA persona sign-in on TEST* (targeted edit under the badge block) |
| `modules/ndopify-mail/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailpitSenderTest.kt` | New: AC1, AC2, AC4, AC5 — HTTP request shape and basic auth, QA-domain matching, every content field, attachment bytes, calendar omission, validation, one-attempt failures and interrupt, no credential in exceptions |
| `modules/ndopify-mail/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailServiceRoutingTest.kt` | New: AC1, AC3, AC5 — QA-domain recipient through Mailpit and never SMTP, other domain over SMTP with Mailpit configured, no Mailpit sender means all SMTP, a Mailpit outage leaves non-QA SMTP untouched |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/platform/MailConfigurationTest.kt` | Extend: AC3 the default context starts SMTP-only without Mailpit values; AC1 the enabled routing posts a QA-domain message and never builds SMTP; AC4 missing Mailpit values or a non-boolean switch fail startup |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/platform/MailpitPropertiesTest.kt` | New: AC3, AC4 — defaults disabled, blank values, each missing value fails naming the property, enabled with all values is valid |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/MailpitConfigTest.kt` | New: AC3 base/PROD/qa profile/TEST routing; AC4 TEST environment mappings, deploy secrets, TEST SMTP kept; AC6 READMEs |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/event/OtpEventListenerTest.kt` | New: AC5 a `MailSendException` from the send is never rethrown, and the tenant and logger are cleared |

No `ndopify-dto`, web app, sandbox, CLI, `ndopify-web-core`, database migration or template changes. `MailSendingConfigurationTest` (qa profile -> SMTP to GreenMail) stays unchanged and keeps proving the default SMTP path. No POM change: `ndopify-mail` already inherits `jackson-module-kotlin` from the root POM and uses the JDK `HttpClient`; tests use the JDK `HttpServer`.

## Global Constraints

- **SEC-4, TRUST-5.** `QA_EMAIL_DOMAIN`, `MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD` come only from the environment (GitHub secrets set on `ndopify-server-test`); never in the repository, a default, a URL, a log line, an exception message, an issue or a test fixture (tests use fake `qa.invalid`, `mailpit-user`, `mailpit-secret` values). `MailpitSender` puts the credentials only in the `Authorization: Basic` header; its exception messages carry the HTTP status and Mailpit's error text, never the credentials. No message body or personal data is logged.
- **OPS-1, OPS-4, OPS-5, OPS-19.** The Mailpit call sets explicit connect and request timeouts (10 s each). A Mailpit outage or refusal degrades only the QA-domain e-mail: one attempt, no retry, no SMTP fallback, and the after-commit listeners keep catching and logging the `MailSendException`. A required routing value missing when enabled fails the startup and names the setting; `ndopify.mail.mailpit.enabled` has the documented default `false` and only TEST sets it `true`; a value Spring cannot bind fails the startup.
- **PRIV-13, SEC-4.** Mailpit's message content is the existing product e-mail and goes only to the hosted Mailpit; no new recipient or data category reaches a log, error or analytics event. The server README names the environment keys, never their values.
- **SOC-1, SOC-3, DRY-1, KISS-1, KISS-5.** The Mailpit transport and the QA-domain routing live in `ndopify-mail`'s sender next to the SMTP path, so the server and the sandbox share one sender; `MailpitSender` reuses `Receipient.toInternetAddress()` (display-name sanitisation), its payload has one place (`payload`), `handles` is the single routing predicate and each transport has one caller path. No extra interface, factory or dependency (`KISS-1`, `YAGNI-1`, `DEEP-7`: the `MailSender` interface plus `MailServerProvider` alternative was weighed and rejected in **Architecture**); `MailpitProperties` mirrors the existing `QaSignInProperties` pattern for a TEST-only feature.
- **TDD-1, TDD-2, TDD-8, DOC-3.** Write each test first and see it fail; every criterion has a test named after its `AC<n>` at its level; `MailpitSender`, `MailService` and `MailpitProperties` KDoc state the non-obvious rules (QA-domain match, calendar omitted on the Mailpit path, no retry/fallback, startup validation); the READMEs ship in the same PR; no edit to `PRODUCT.md`, `DESIGN.md`, `GLOSSARY.md`, `ARCHITECTURE.md`, `AGENTS.md` or `MEMORY.md`.
- **API, DATA, TEN.** No shared DTO, endpoint, error code, migration or tenant predicate changes; the TEST Mailpit inbox holds QA-domain test data only (PRD-011 §7) and every e-mail remains the tenant-resolved message it is today.
- **A11Y, WEB.** Not applicable: `UI: no`, no page or prototype changes.

## Review Focus

- **Routing direction.** `MailService.send` may route to Mailpit only when `mailpit != null` **and** `mailpit.handles(email.recipient)`; every other call takes `sendSmtp`. `handles` compares the address's domain part (`substringAfterLast('@')`, trimmed) case-insensitively with the normalized QA domain (trimmed, leading `@` removed, lowercased) — never a substring, suffix or prefix match on the whole address: `user@sub.qa.invalid` and `user@qa.invalid.com` stay on SMTP. No SMTP fallback on the Mailpit path and no Mailpit path when a `MailpitSender` is null.
- **Credentials must not leak.** Check every exception path (`IOException`, `InterruptedException`, non-2xx) and the tests' failure assertions: no message contains the password or user; the URL never embeds userinfo; no body/headers are logged; the Basic header is built from the configured values only.
- **Configuration and CGLIB.** `MailConfiguration` is a Kotlin `@Configuration`: keep its constructor parameters without Kotlin defaults (the Spring placeholders carry the defaults) and enable `MailpitProperties` with `@EnableConfigurationProperties` (the `QaSignInProperties` pattern), not by adding defaulted constructor parameters. Update `MailConfigurationTest.configuration(...)` to pass `MailpitProperties()`. Confirm the startup fails, naming the property, when `ndopify.mail.mailpit.enabled` is true and `qa-domain`, `url`, `user` or `password` is missing or blank, and when `enabled` is not a boolean.
- **Mailpit payload shape.** Verify the JSON keys against Mailpit's `SendRequest`: `From`/`To` `{Email,Name}`, `Subject`, `HTML`, `Headers` with `Content-Language` only when `language != null`, `Attachments` `{Filename,ContentType,Content(base64)}`; nulls are omitted (`NON_NULL`), no `Reply-To` and no `Text`. Confirm `Email.calendar` is ignored (the same test asserts `METHOD:REQUEST`/`VCALENDAR` is absent while HTML and attachments are present), and that the SMTP `MailServiceTest` calendar tests stay green.
- **No SMTP call on the Mailpit path.** `MailService.send` must not call `createMimeMessage()` or cast the `JavaMailSender` when the recipient is at the QA domain and `mailpit != null`; the lib tests construct `MailService` with a mocked `JavaMailSender` (not a `JavaMailSenderImpl`) and send to a local `HttpServer`. `ndopify-sandbox`'s `MailService(sender, FROM)` and existing tests must compile untouched (optional third parameter).
- **TEST keeps both transports.** `application-test.yml` keeps its `spring.mail` block (SMTP settings from `${SMTP_*}`), enables `ndopify.mail.mailpit.enabled: true` and maps the four values with no default; `management.health.mail.enabled` stays unset (default SMTP health check stays on); `deploy-test` adds the three `MAILPIT_*` secrets and keeps `QA_EMAIL_DOMAIN` and the four `SMTP_*` secrets. Base `application.yml` disables the routing and PROD and the qa test profile carry no `ndopify.mail.mailpit` override.
- **Failure semantics.** A Mailpit rejection or outage throws one `MailSendException` after exactly one POST, with no SMTP fallback; `OtpEventListenerTest` pins that the after-commit listener never rethrows it; `OfferEmailService`/notifiers keep their existing catch-and-log behaviour, so the triggering action completes (the offer retry job remains PROD's existing behaviour, not a transport retry). A non-QA recipient keeps today's SMTP path and failure semantics.
- **Docs and budgets.** Target the README edits (never rewrite the badge block, and keep #954's *QA data on TEST* section untouched); `modules/ndopify-server/AGENTS.md` and `modules/ndopify-mail/AGENTS.md` are untouched; `modules/ndopify-mail/README.md` names the new class.

## Task 1: `MailpitSender` in `ndopify-mail`

Files:
- Create `modules/ndopify-mail/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailpitSender.kt`
- Create `modules/ndopify-mail/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailpitSenderTest.kt`

- [ ] Write `MailpitSenderTest` first and see it fail (the class is missing). Start a local `HttpServer` on `InetSocketAddress("127.0.0.1", 0)` in `@BeforeTest`, record `method`, `path`, `Authorization`, `Content-Type` and body in `AtomicReference`s, count attempts in an `AtomicInteger`, answer `status`/`responseBody` (default 200 `{"ID":"1"}`) from a context on `/`, and stop it in `@AfterTest`. Build senders as `MailpitSender("http://127.0.0.1:$port/", "mailpit-user", "mailpit-secret", "qa.invalid")`; use a recipient at `qa.invalid`. Cover:
  - `AC2 - the sender display name, recipient, subject, language header and HTML body reach Mailpit` — assert `POST /api/v1/send`, `Authorization: Basic base64("mailpit-user:mailpit-secret")`, `Content-Type: application/json`, and the JSON with `jacksonObjectMapper().readTree(body)`: `From.Email`/`From.Name`, `To[0].Email`/`To[0].Name`, `Subject`, `HTML`, `Headers.Content-Language`, and `ReplyTo`/`Text` absent.
  - `AC2 - a blank sender address falls back to the configured from address and nameless addresses are omitted`
  - `AC2 - a message with no sender uses the configured from address`
  - `AC2 - a sender without display name and a message without language omit their keys`
  - `AC2 - a display name cannot inject a Mailpit address key` (a `\r\nBcc: ...` display name keeps the posted `From.Name` free of line breaks)
  - `AC2 - attachments keep their name, content type and bytes` (`Attachments[0].Filename`/`ContentType`/decoded `Content`)
  - `AC2 - a visit e-mail's calendar part is omitted and its HTML body and attachments are sent` (the raw body contains no `VCALENDAR` / `METHOD:REQUEST`, `HTML` and `Attachments` present)
  - `AC1 - handles matches the QA domain case-insensitively by the address domain part only` — `qa-1@qa.invalid` and `qa-1@QA.INVALID` match; `qa-1@sub.qa.invalid`, `qa-1@qa.invalid.com`, `qa-1@other.invalid` and `qa-1` do not.
  - `AC5 - a Mailpit error answer throws MailSendException once, with no retry or SMTP fallback` — status 500 with a body; build `MailService(mock<JavaMailSender>(), "no-reply@wutsi.com", sender())`, send to `qa.invalid`, assert one attempt, `MailSendException` message contains `500` and not `mailpit-secret`, and `verify(mail, never()).createMimeMessage()`.
  - `AC5 - an unreachable Mailpit throws MailSendException without leaking its credentials` — bind and close a `ServerSocket(0)` to get a free port; assert the exception message contains neither `mailpit-secret` nor `mailpit-user`.
  - `AC5 - an interrupted Mailpit call restores the interrupt flag and throws MailSendException` — `val client = mock<HttpClient>()` with `doThrow(InterruptedException("interrupted")).whenever(client).send(any<HttpRequest>(), any<HttpResponse.BodyHandler<String>>())`; after the call `assertTrue(Thread.interrupted())`.
  - `AC4 - MailpitSender refuses a blank url, user, password or qa domain naming the setting` — each `IllegalArgumentException` message contains its `ndopify.mail.mailpit.*` key.

- [ ] Implement `MailpitSender`:

```kotlin
package com.wutsi.ndopify.platform.mail

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.springframework.mail.MailSendException
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Base64

/**
 * Sends an [Email] addressed to the QA domain to Mailpit's HTTP send API (`POST /api/v1/send`) with basic
 * authentication, the TEST-only Mailpit path selected by `ndopify.mail.mailpit.enabled` in ndopify-server.
 *
 * [qaDomain] is the domain an address must have for [handles] to route it here (the address's domain part, trimmed and
 * compared case-insensitively); an address at any other domain never takes this path and stays on SMTP ([MailService]).
 * The message keeps its sender (address and display name; an empty address falls back to `from`), recipient, subject,
 * `Content-Language` header when set, HTML body and attachments (name, content type and bytes). Mailpit's HTTP send API
 * has no calendar field, so [Email.calendar] is not sent: a QA-domain visit e-mail arrives with its HTML body and
 * attachments but without its iCalendar part, while SMTP copies keep it (the accepted TEST-only limitation of PRD-011).
 *
 * One attempt, no retry and no SMTP fallback: a connection failure or a non-2xx answer throws [MailSendException], like
 * an SMTP failure, which the after-commit listeners log without failing the action. Neither the exception nor its
 * message carries the credentials.
 */
class MailpitSender(
    url: String,
    user: String,
    password: String,
    qaDomain: String,
    private val client: HttpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build(),
) {
    companion object {
        private val CONNECT_TIMEOUT: Duration = Duration.ofSeconds(10)
        private val REQUEST_TIMEOUT: Duration = Duration.ofSeconds(10)

        const val SEND_PATH = "/api/v1/send"
    }

    /** The QA domain, trimmed, without a leading `@`, lowercased, matched against an address's domain part. */
    private val domain: String = qaDomain.trim().removePrefix("@").lowercase()
    private val endpoint: URI
    private val authorization: String
    private val mapper = jacksonObjectMapper().setSerializationInclusion(JsonInclude.Include.NON_NULL)

    init {
        require(domain.isNotBlank()) {
            "ndopify.mail.mailpit.qa-domain is required when ndopify.mail.mailpit.enabled is true"
        }
        require(url.isNotBlank()) {
            "ndopify.mail.mailpit.url is required when ndopify.mail.mailpit.enabled is true"
        }
        require(user.isNotBlank()) {
            "ndopify.mail.mailpit.user is required when ndopify.mail.mailpit.enabled is true"
        }
        require(password.isNotBlank()) {
            "ndopify.mail.mailpit.password is required when ndopify.mail.mailpit.enabled is true"
        }
        endpoint = URI.create(url.trimEnd('/') + SEND_PATH)
        authorization = "Basic " + Base64.getEncoder().encodeToString("$user:$password".toByteArray(Charsets.UTF_8))
    }

    /** True when [recipient]'s address is at the configured QA domain; the only condition for the Mailpit path. */
    fun handles(recipient: Receipient): Boolean =
        recipient.email.trim().substringAfterLast('@', "").equals(domain, ignoreCase = true)

    fun send(email: Email, from: String) {
        val request = HttpRequest.newBuilder(endpoint)
            .timeout(REQUEST_TIMEOUT)
            .header("Authorization", authorization)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload(email, from))))
            .build()
        val response = try {
            client.send(request, HttpResponse.BodyHandlers.ofString())
        } catch (ex: InterruptedException) {
            Thread.currentThread().interrupt()
            throw MailSendException("Mailpit request interrupted", ex)
        } catch (ex: IOException) {
            throw MailSendException("Mailpit request failed", ex)
        }
        if (response.statusCode() / 100 != 2) {
            throw MailSendException("Mailpit rejected the e-mail: HTTP ${response.statusCode()} ${response.body()}")
        }
    }

    private fun payload(email: Email, from: String): MailpitSendRequest {
        val sender = email.sender ?: Receipient()
        val fromAddress = Receipient(email = sender.email.ifBlank { from }, displayName = sender.displayName)
            .toInternetAddress()
        val toAddress = email.recipient.toInternetAddress()
        return MailpitSendRequest(
            from = MailpitAddress(fromAddress.address, fromAddress.personal),
            to = listOf(MailpitAddress(toAddress.address, toAddress.personal)),
            subject = email.subject,
            html = email.body,
            headers = email.language?.let { mapOf("Content-Language" to it) },
            attachments = email.attachments.takeIf { it.isNotEmpty() }?.map {
                MailpitAttachment(
                    filename = it.name,
                    contentType = it.contentType,
                    content = Base64.getEncoder().encodeToString(it.content),
                )
            },
        )
    }

    private data class MailpitSendRequest(
        @get:JsonProperty("From") val from: MailpitAddress,
        @get:JsonProperty("To") val to: List<MailpitAddress>,
        @get:JsonProperty("Subject") val subject: String,
        @get:JsonProperty("HTML") val html: String,
        @get:JsonProperty("Headers") val headers: Map<String, String>?,
        @get:JsonProperty("Attachments") val attachments: List<MailpitAttachment>?,
    )

    private data class MailpitAddress(
        @get:JsonProperty("Email") val email: String,
        @get:JsonProperty("Name") val name: String?,
    )

    private data class MailpitAttachment(
        @get:JsonProperty("Filename") val filename: String,
        @get:JsonProperty("ContentType") val contentType: String,
        @get:JsonProperty("Content") val content: String,
    )
}
```

- [ ] Run `mvn -Pfast -pl modules/ndopify-mail test -Dtest='MailpitSenderTest'` and see every test green.

## Task 2: `MailService` routes QA-domain e-mail to Mailpit, every other recipient over SMTP

Files:
- Modify `modules/ndopify-mail/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailService.kt`
- Create `modules/ndopify-mail/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailServiceRoutingTest.kt`

- [ ] Write `MailServiceRoutingTest` first and see it fail (the third constructor argument is missing). Set up a GreenMail SMTP server on `ServerSetup(0, "127.0.0.1", ServerSetup.PROTOCOL_SMTP)` and a local `HttpServer` on `InetSocketAddress("127.0.0.1", 0)` in `@BeforeTest` that counts requests; stop both in `@AfterTest`. Build the SMTP sender as `JavaMailSenderImpl().apply { host = "127.0.0.1"; port = smtp.smtp.port; defaultEncoding = "UTF-8" }` and the Mailpit sender with the `http.address.port` URL, `mailpit-user`/`mailpit-secret` and QA domain `qa.invalid`. Cover:
  - `AC1 - MailService routes a QA-domain recipient to Mailpit and never touches SMTP` — `MailService(mock<JavaMailSender>(), "no-reply@wutsi.com", mailpit())` (a mock, not a `JavaMailSenderImpl`, proves the SMTP path is never cast), send to `qa-1@qa.invalid`, assert one HTTP request and zero SMTP messages.
  - `AC1 - MailService routes a recipient at another domain over SMTP when Mailpit is configured` — send to `Receipient(email = "ray.sponsible@gmail.com", displayName = "Ray")`; assert zero HTTP requests, one GreenMail message whose `TO` is `Ray <ray.sponsible@gmail.com>`.
  - `AC3 - MailService without a MailpitSender sends every recipient over SMTP` — `MailService(smtpSender(), "no-reply@wutsi.com")` sends to `qa-1@qa.invalid`; assert zero HTTP requests and one GreenMail message.
  - `AC5 - a non-QA recipient still takes SMTP when Mailpit is configured` — send to `customer@example.com`; assert zero HTTP requests, one GreenMail message.

- [ ] Change `MailService` to take the optional Mailpit sender and route by recipient domain. Keep the existing SMTP body and every helper (`protocol`, `prepare`, `createMessage`, `createContent`, `calendarPart`, `attachmentPart`) untouched, moved into `private fun sendSmtp(email: Email)`:

```kotlin
class MailService(
    private val mail: JavaMailSender,
    val from: String = "no-reply@wutsi.com",
    private val mailpit: MailpitSender? = null,
) {
    /**
     * Sends the message through the configured transport: an address at the [MailpitSender]'s QA domain takes
     * Mailpit's HTTP send API when one is configured (TEST only), every other address SMTP — no recipient ever takes
     * the other path. Each SMTP send takes its own transport; JavaMail generates the `Message-ID` in `saveChanges()`.
     */
    fun send(email: Email) {
        if (mailpit != null && mailpit.handles(email.recipient)) {
            mailpit.send(email, from)
            return
        }
        sendSmtp(email)
    }

    private fun sendSmtp(email: Email) {
        val sender = mail as JavaMailSenderImpl
        // ... the existing body of send, unchanged ...
    }
}
```

- [ ] Run `mvn -Pfast -pl modules/ndopify-mail test -Dtest='MailpitSenderTest,MailServiceRoutingTest,MailServiceTest'` (the SMTP tests, including the calendar tests and the `MailSendException` error test, stay green). Then run `mvn -pl modules/ndopify-mail verify` and confirm the line/class coverage gate passes.

## Task 3: `MailpitProperties` and `MailConfiguration` select the routing

Files:
- Create `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/MailpitProperties.kt`
- Modify `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/MailConfiguration.kt`
- Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/platform/MailpitPropertiesTest.kt`
- Modify `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/platform/MailConfigurationTest.kt`

- [ ] Write `MailpitPropertiesTest` first (it fails while `MailpitProperties` is missing), mirroring `QaSignInPropertiesTest`: a local `@Configuration @EnableConfigurationProperties(MailpitProperties::class)` class driven by `ApplicationContextRunner`, with the helper `failureMessages(failure)` walking the cause chain. Cover:
  - `the defaults are disabled with blank settings` — `enabled` false, `qaDomain`/`url`/`user`/`password` `""`.
  - `AC4 - enabled without a QA domain fails the startup naming the setting` — `enabled=true` plus `url`/`user`/`password`: failure message contains `ndopify.mail.mailpit.qa-domain`.
  - `AC4 - enabled without a Mailpit url fails the startup naming the setting`
  - `AC4 - enabled without a Mailpit user fails the startup naming the setting`
  - `AC4 - enabled without a Mailpit password fails the startup naming the setting`
  - `AC3 - enabled with the QA domain and the three Mailpit values is valid` — `enabled=true`, `qa-domain=qa.invalid`, `url=http://127.0.0.1:8025/`, `user=mailpit-user`, `password=mailpit-secret`: no startup failure and the bound values.

- [ ] Create `MailpitProperties`:

```kotlin
package com.wutsi.ndopify.config.platform

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * `ndopify.mail.mailpit`: the TEST-only routing of QA-domain e-mail to Mailpit. Off by default (`enabled: false`), and
 * only the TEST profile reads the environment to enable it; every other recipient and every other environment stays on
 * SMTP. When enabled, a blank `qaDomain`, `url`, `user` or `password` fails the startup, naming the missing property,
 * so QA-domain e-mail can never silently fall back to SMTP.
 */
@ConfigurationProperties("ndopify.mail.mailpit")
data class MailpitProperties(
    val enabled: Boolean = false,
    val qaDomain: String = "",
    val url: String = "",
    val user: String = "",
    val password: String = "",
) {
    init {
        if (enabled) {
            require(qaDomain.isNotBlank()) {
                "ndopify.mail.mailpit.qa-domain must be set when ndopify.mail.mailpit.enabled is true"
            }
            require(url.isNotBlank()) {
                "ndopify.mail.mailpit.url must be set when ndopify.mail.mailpit.enabled is true"
            }
            require(user.isNotBlank()) {
                "ndopify.mail.mailpit.user must be set when ndopify.mail.mailpit.enabled is true"
            }
            require(password.isNotBlank()) {
                "ndopify.mail.mailpit.password must be set when ndopify.mail.mailpit.enabled is true"
            }
        }
    }
}
```

- [ ] Extend `MailConfigurationTest` first and see the new tests fail (the constructor parameter is missing). Add a `MailServiceConfiguration` style `runner`:
  `ApplicationContextRunner().withUserConfiguration(MailConfiguration::class.java).withBean(JavaMailSender::class.java, { mail }).withBean(Clock::class.java, { clock })` — the test field `private val mail = mock<JavaMailSender>()` — with the `ndopify.mail.verification.*` values (`ses.region=us-east-1`, `ses.access-key=`, `ses.secret-key=`, `timeout-seconds=2`, `health.up-ttl-minutes=1`, `health.down-ttl-seconds=15`). Add:
  - `AC3 - smtp is the default and starts without any Mailpit setting` — no mailpit property: `context.startupFailure` is null and the `MailService` bean exists.
  - `AC1 - the enabled Mailpit routing posts a QA-domain message to Mailpit and never builds an SMTP message` — start a local `HttpServer` with a context on `/api/v1/send` recording the body and answering 200; set `ndopify.mail.mailpit.enabled=true`, `qa-domain=qa.invalid`, `url=http://127.0.0.1:<port>/`, `user=mailpit-user`, `password=mailpit-secret`; send an `Email` to `qa-1@qa.invalid` through the `MailService` bean; assert the recorded body contains `"Subject":"Hello"` and `"HTML":"<p>Yo man</p>"`, and `verify(mail, never()).createMimeMessage()`.
  - `AC4 - the enabled Mailpit routing fails the startup when its url, user, password or QA domain is missing` — iterate over the four keys, removing one from the full set each time, and assert `context.startupFailure` whose cause chain mentions that `ndopify.mail.mailpit.*` key.
  - `AC4 - a non-boolean Mailpit routing switch fails the startup` — `ndopify.mail.mailpit.enabled=maybe`: `context.startupFailure` is not null.
  - Update the existing `configuration(accessKey, secretKey)` helper to pass `MailpitProperties()` as the last constructor argument; keep the three SES tests green.

- [ ] Change `MailConfiguration` (no Kotlin default values on constructor parameters — CGLIB `@Configuration` refuses them; the Spring placeholders hold the defaults). Add the imports `MailpitSender` and `EnableConfigurationProperties`:

```kotlin
@Configuration
@EnableConfigurationProperties(MailpitProperties::class)
open class MailConfiguration(
    private val mail: JavaMailSender,
    @param:Value("\${ndopify.mail.verification.ses.region}") private val region: String,
    @param:Value("\${ndopify.mail.verification.ses.access-key}") private val accessKey: String,
    @param:Value("\${ndopify.mail.verification.ses.secret-key}") private val secretKey: String,
    @param:Value("\${ndopify.mail.verification.timeout-seconds}") private val timeoutSeconds: Long,
    @param:Value("\${ndopify.mail.verification.health.up-ttl-minutes}") private val upTtlMinutes: Long,
    @param:Value("\${ndopify.mail.verification.health.down-ttl-seconds}") private val downTtlSeconds: Long,
    private val clock: Clock,
    private val mailpitProperties: MailpitProperties,
) {
    @Bean
    open fun mailService(
        @Value("\${spring.mail.properties.mail.smtp.from:\${spring.mail.username:no-reply@wutsi.com}}") from: String,
    ): MailService {
        val mailpit = if (mailpitProperties.enabled) {
            MailpitSender(
                url = mailpitProperties.url,
                user = mailpitProperties.user,
                password = mailpitProperties.password,
                qaDomain = mailpitProperties.qaDomain,
            )
        } else {
            null
        }
        return MailService(mail, from, mailpit)
    }
    // the mustacheFactory, mailBodyResolver and SES bean methods stay unchanged
}
```

  Update the class KDoc to name the TEST-only Mailpit routing behind `ndopify.mail.mailpit.*` (`MailpitProperties`: off by default, QA-domain e-mail to Mailpit when enabled). `MailConfigurationTest` and `MailSendingConfigurationTest` must compile and pass (the latter is `@SpringBootTest` with the `qa` profile and needs local MySQL; run it if available).

## Task 4: TEST profile, deploy workflow and failure contract

Files:
- Modify `modules/ndopify-server/src/main/resources/application.yml`
- Modify `modules/ndopify-server/src/main/resources/application-test.yml`
- Modify `.github/workflows/ndopify-server-main.yml`
- Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/MailpitConfigTest.kt`
- Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/event/OtpEventListenerTest.kt`

- [ ] Write `MailpitConfigTest` first and see it fail while the YAML, workflow and README are unchanged. It loads YAML with `YamlPropertySourceLoader` (`source("application.yml")`, `source("application-prod.yml")`, `source("application-test.yml")`, and `source("application-qa.yml")` for the test-suite profile — a classpath resource, never `src/test/resources/...`) and reads the workflow as `File("../..", ".github/workflows/ndopify-server-main.yml").readText()` (tests run from `modules/ndopify-server`). Cover:
  - `AC3 - routing stays off by default and only the TEST profile enables it` — base `ndopify.mail.mailpit.enabled` == `false`; no `ndopify.mail.mailpit*` key in `application-prod.yml`; none in `application-qa.yml`; TEST `ndopify.mail.mailpit.enabled` == `true`.
  - `AC4 - the TEST profile reads the QA domain and the Mailpit url, user and password from the environment` — TEST `ndopify.mail.mailpit.qa-domain` == `\${QA_EMAIL_DOMAIN}`, `.url` == `\${MAILPIT_SERVER_URL}`, `.user` == `\${MAILPIT_USER}`, `.password` == `\${MAILPIT_PASSWORD}` (raw YAML strings, no `:default`).
  - `AC4 - the TEST deploy sets the Mailpit secrets and keeps the QA domain` — for each of `MAILPIT_SERVER_URL`, `MAILPIT_USER`, `MAILPIT_PASSWORD` the workflow contains `NAME: ${{secrets.NAME}}` and `heroku config:set --app "$HEROKU_APP" NAME="$NAME"`; it still contains `QA_EMAIL_DOMAIN: ${{secrets.QA_EMAIL_DOMAIN}}`.
  - `AC4 - TEST keeps its SMTP settings, SMTP secrets and the SMTP health check` — TEST YAML keeps `spring.mail.host` == `\${SMTP_HOST}`, `.username` == `\${SMTP_USER}`, `.password` == `\${SMTP_PASSWORD}`, `spring.mail.properties.mail.smtp.port` == `\${SMTP_PORT}` and no `management.health.mail.enabled` key; the workflow still contains `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD` from their secrets.
  - `AC6 - the server README documents the TEST QA-domain routing and the mail README lists MailpitSender` — reads `File("README.md")` and asserts it mentions `QA_EMAIL_DOMAIN`, `MAILPIT_SERVER_URL`, `MAILPIT_USER`, `MAILPIT_PASSWORD`, `ndopify.mail.mailpit.enabled`, `/api/v1/send` and an `E-mail delivery on TEST` section; reads `File("../ndopify-mail/README.md")` and asserts it mentions `MailpitSender`.

- [ ] Write `OtpEventListenerTest` first (it passes against the existing listener and pins the contract our transport relies on): `AC5 - a Mailpit failure is logged, never rethrown, and the tenant is cleared` — `mock<OtpService>()`, `doThrow(MailSendException("Mailpit rejected the e-mail: HTTP 500")).whenever(service).sendEmail(1L, "123456")`, call `OtpEventListener(service).onOtpCreated(OtpCreatedEvent(authFactorId = 1L, code = "123456", tenantId = 7L))`, assert the service was called and `TenantContext.get()` and `KVLoggerThreadLocal.get()` are null.

- [ ] In `application.yml` under `ndopify.mail:` add the Mailpit block before `verification:`:
```yaml
    mail:
        mailpit:
            enabled: false                    # TEST-only: QA-domain e-mail to Mailpit, every other recipient over SMTP
            qa-domain: ""                     # ${QA_EMAIL_DOMAIN} in TEST; required when enabled
            url: ""                           # ${MAILPIT_SERVER_URL} in TEST; required when enabled
            user: ""                          # ${MAILPIT_USER} in TEST
            password: ""                      # ${MAILPIT_PASSWORD} in TEST; never logged
        verification:
            provider: none                    # ... unchanged from here
```

- [ ] In `application-test.yml`, keep the `spring.mail` block and `management` settings as they are, and under `ndopify:` add:
```yaml
    mail:
        mailpit:                           # No default: the server does not start with the routing on and a value missing
            enabled: true
            qa-domain: ${QA_EMAIL_DOMAIN}
            url: ${MAILPIT_SERVER_URL}
            user: ${MAILPIT_USER}
            password: ${MAILPIT_PASSWORD}
```

- [ ] In `.github/workflows/ndopify-server-main.yml` in `deploy-test`, in the *Prepare Heroku Files* `env:` block keep every existing entry (including `SMTP_*` and `QA_EMAIL_DOMAIN`) and add:
```yaml
                    MAILPIT_SERVER_URL: ${{secrets.MAILPIT_SERVER_URL}}
                    MAILPIT_USER: ${{secrets.MAILPIT_USER}}
                    MAILPIT_PASSWORD: ${{secrets.MAILPIT_PASSWORD}}
```
  and after the `heroku config:set --app "$HEROKU_APP" SMTP_PORT="$SMTP_PORT"` line add:
```bash
                    heroku config:set --app "$HEROKU_APP" MAILPIT_SERVER_URL="$MAILPIT_SERVER_URL"
                    heroku config:set --app "$HEROKU_APP" MAILPIT_USER="$MAILPIT_USER"
                    heroku config:set --app "$HEROKU_APP" MAILPIT_PASSWORD="$MAILPIT_PASSWORD"
```
  Leave `SPRING_PROFILES_ACTIVE=test`, the `QA_*` lines and every other setting unchanged.

- [ ] Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MailpitConfigTest,OtpEventListenerTest,MailConfigurationTest,MailpitPropertiesTest' -Dsurefire.failIfNoSpecifiedTests=false` and see all green.

## Task 5: Documentation

Files:
- Modify `modules/ndopify-server/README.md`
- Modify `modules/ndopify-mail/README.md`

- [ ] In `modules/ndopify-server/README.md` (targeted edits under the badge block, never a rewrite):
  - In the mail paragraph of *Environment Setup*, add that on TEST e-mail addressed to the QA domain goes to the hosted Mailpit's HTTP send API instead while every other recipient stays on SMTP (see *E-mail delivery on TEST (Mailpit)*).
  - In the deployed-profiles paragraph, add to what `test` adds `MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD` (no default: missing one prevents startup; see *E-mail delivery on TEST (Mailpit)*) beside `QA_SIGN_IN_ENABLED`, `QA_SIGN_IN_SECRET` and `QA_EMAIL_DOMAIN`; keep `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD` under the deployed profiles (both `test` and `prod`).
  - Add the section `## E-mail delivery on TEST (Mailpit)` before `## QA persona sign-in on TEST` documenting: `ndopify.mail.mailpit.enabled` is off by default (`false`) and selected only by TEST (`smtp` stays the default everywhere); an e-mail whose recipient's domain part is the QA domain (`QA_EMAIL_DOMAIN`, the QA personas' domain, matched case-insensitively) is posted to `POST <MAILPIT_SERVER_URL>/api/v1/send` with basic authentication of `MAILPIT_USER`/`MAILPIT_PASSWORD` and never over SMTP; every other recipient goes over SMTP as today, with TEST's `spring.mail` settings, `SMTP_*` secrets and SMTP health check unchanged; Mailpit stores QA-domain messages in an inbox that holds QA-domain mail only and relays nothing, readable through `GET /api/v1/search`, `GET /api/v1/message/{id}` or its inbox page; the deploy sets the three `MAILPIT_*` values and `QA_EMAIL_DOMAIN` on `ndopify-server-test` from GitHub secrets (never in the repository, logs, issue or evidence); `application-test.yml` maps them with no default so startup fails with the routing on and a value missing; every QA-domain message keeps its sender address and display name, recipient, subject, `Content-Language`, HTML body and attachments, while a QA-domain visit e-mail loses its iCalendar part (Mailpit's HTTP send API has no calendar field; SMTP copies keep it); a Mailpit outage or rejection is logged without credentials and never fails the action (one attempt, no retry, no SMTP fallback).
- [ ] In `modules/ndopify-mail/README.md` (targeted edit preserving the badge block): add the `MailpitSender` row to the contents table (`POST /api/v1/send`, basic authentication, matched by QA domain, no calendar part, one attempt, no SMTP fallback) and note `MailService`'s Mailpit routing in its row.
- [ ] Run `mvn -q -pl modules/ndopify-mail,modules/ndopify-server -am validate` (ktlint) and the AC tests: `mvn -pl modules/ndopify-mail verify` and `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MailpitConfigTest,OtpEventListenerTest,MailConfigurationTest,MailpitPropertiesTest,MailSendingConfigurationTest' -Dsurefire.failIfNoSpecifiedTests=false` (run `MailSendingConfigurationTest` when local MySQL is available to keep the qa-profile SMTP proof green). Do not edit `PRODUCT.md`, `DESIGN.md`, `GLOSSARY.md`, `ARCHITECTURE.md`, `AGENTS.md` or `MEMORY.md`.

## QA

```yaml
- ac: AC1
  type: manual
  title: "A QA-domain e-mail TEST sends lands in the hosted Mailpit inbox and is readable there, never over SMTP, while other recipients stay on SMTP"
  as: "visitor"
  start: "partner-central: /find-property"
  steps:
    - "Open Partner Central's public *Trouver un bien* wizard (/find-property) in a fresh browser session."
    - "Complete its steps with any valid answers (Louer / Résidentiel, a city and neighbourhood the form offers, a property type, budget and move-in date) and, at the contact step, an invented address at the QA domain (the domain of the QA personas' addresses, QA_EMAIL_DOMAIN) with a unique local part: qa-965-<run>@<QA domain> (e.g. qa-965-20261230-1@<QA domain>), an invented name and WhatsApp number, then submit with *Envoyer ma demande*."
    - "On the *Demande enregistrée* confirmation, read that the request waits for the e-mail address confirmation."
    - "Search the TEST Mailpit inbox for messages to qa-965-<run>@<QA domain> (its inbox page or GET /api/v1/search?query=to:<address>), then open the message with GET /api/v1/message/{id}."
  expect:
    - "The confirmation page says the request is registered and waits for the address confirmation."
    - "The TEST Mailpit inbox holds one message to qa-965-<run>@<QA domain>, and no copy of it reaches a real mailbox."
    - "Its subject is Confirmez votre adresse e-mail — <tenant name> · mandat <id>, its sender is no-reply@wutsi.com, its Content-Language header is fr, and its HTML body carries the public site's /confirm-mandate?token=<token> link."
    - "Mailpit's inbox page shows the same message."
  note: "Needs the TEST public URLs, the TEST Mailpit URL and basic-auth credentials (PRD-011 open question #1) and the QA domain (open question #2), all given privately; never write them in the report. The unique address makes the script independent of earlier runs. The routing itself (QA domain to Mailpit, every other domain over SMTP, case-insensitively) and the non-QA SMTP path are covered by the AC1 and AC3 tests; sender display names and attachments by AC2; startup validation and the TEST deploy by AC4; the failure semantics by AC5."
- ac: AC2
  type: covered
  title: "The Mailpit message keeps the sender display name, recipient, subject, language header, HTML body and attachments, without the calendar part or a Reply-To"
  note: "MailpitSenderTest reads the posted JSON: sender and recipient addresses and display names (blank sender falls back to from, blank name omitted), subject, Content-Language only when set, HTML body, attachments name/content type/decoded bytes, no Reply-To, and a QA-domain visit e-mail's VCALENDAR/METHOD:REQUEST absent with HTML and attachments present; the SMTP MailServiceTest calendar tests stay green."
- ac: AC3
  type: covered
  title: "SMTP remains the default for local development, PROD, the sandbox and the test suite; only TEST enables the QA-domain routing and its non-QA recipients stay on SMTP"
  note: "MailConfigurationTest starts the default context with no Mailpit setting; MailpitConfigTest reads application.yml (routing disabled), application-prod.yml (no override), application-qa.yml (test suite, no override) and application-test.yml (routing enabled); MailServiceRoutingTest sends through SMTP when no MailpitSender is set and for a non-QA recipient when one is; MailSendingConfigurationTest keeps sending through the qa profile's SMTP GreenMail port; ndopify-sandbox's MailService(sender, FROM) is untouched."
- ac: AC4
  type: covered
  title: "The TEST profile requires the QA domain and the Mailpit url, user and password from the environment, fails startup when one is missing, and the TEST deploy sets the Mailpit secrets while keeping SMTP"
  note: "MailpitPropertiesTest and MailConfigurationTest fail the startup when the routing is enabled without qa-domain, url, user or password (naming the property) or with a non-boolean switch; MailpitConfigTest asserts the TEST profile maps ${QA_EMAIL_DOMAIN}, ${MAILPIT_SERVER_URL}, ${MAILPIT_USER} and ${MAILPIT_PASSWORD} with no default, keeps its spring.mail block and SMTP health check, and deploy-test sets the three MAILPIT_* secrets and keeps QA_EMAIL_DOMAIN and the SMTP_* secrets."
- ac: AC5
  type: covered
  title: "A Mailpit outage or refusal is logged, never fails the action, and makes one attempt without retry or SMTP fallback for a QA-domain e-mail"
  note: "MailpitSenderTest proves exactly one POST and a MailSendException on a 500, an unreachable host and an interrupt, never touching the JavaMailSender for a QA-domain recipient and never putting the credentials in the exception; MailServiceRoutingTest proves a non-QA recipient still takes SMTP even with Mailpit configured; OtpEventListenerTest proves the after-commit listener catches the MailSendException, logs it and never rethrows it."
- ac: AC6
  type: covered
  title: "The server README documents the TEST QA-domain routing to Mailpit and the mail README lists the Mailpit sender"
  note: "MailpitConfigTest reads modules/ndopify-server/README.md for QA_EMAIL_DOMAIN, MAILPIT_SERVER_URL, MAILPIT_USER, MAILPIT_PASSWORD, ndopify.mail.mailpit.enabled, /api/v1/send and the E-mail delivery on TEST section, and modules/ndopify-mail/README.md for MailpitSender; both READMEs ship in the same pull request as the code."
```
