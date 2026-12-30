# mail, server: every TEST e-mail lands in Mailpit for automation to read — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**PRD:** PRD-011
**Story:** [#965](https://github.com/wutsi/ndopify-mono/issues/965) (`UI: no`)
**Base:** ab4610b760eff903fdb99418e75fcfe7453c20cc
**Builds on:** none

**Stands on:** merged #952/#953 (the TEST QA personas and the QA persona section of `modules/ndopify-server/README.md`), merged #954 (PR #963; the *QA data on TEST* section of `modules/ndopify-server/README.md`, which this plan keeps), the TEST deploy workflow `.github/workflows/ndopify-server-main.yml`, the shared mail library `modules/ndopify-mail` (`MailService`, `Email`, `EmailAttachment`, `EmailCalendar`, `Receipient`), the server's `MailConfiguration` and the TEST profile `application-test.yml`. It edits the mail paragraph and deployed-profiles list of the server README and inserts *E-mail delivery on TEST (Mailpit)* before *QA persona sign-in on TEST*; no code, test or script from #954 is used.

**Goal:** On TEST every e-mail the server sends is delivered through Mailpit's HTTP send API (`POST /api/v1/send`, basic authentication of the `MAILPIT_USER` / `MAILPIT_PASSWORD` credentials) to the hosted, closed Mailpit inbox instead of SMTP: every template, with its sender address and display name, recipient, subject, `Content-Language` header, HTML body and attachments (a visit e-mail arrives without its iCalendar part — the accepted TEST-only limitation of PRD-011 §9 #4). The shared sender in `ndopify-mail` gains the Mailpit path, selected by configuration and selected only by the TEST profile; SMTP stays the default for local development, PROD, the sandbox and the test suite. The TEST deployment sets `MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD` from GitHub secrets on `ndopify-server-test`; the server refuses to start when the Mailpit transport is selected and any value is missing. TEST carries no SMTP setting, so no TEST e-mail reaches a real recipient. A Mailpit outage or rejection is logged without credentials and never fails the action: one attempt, no retry, no SMTP fallback, the existing semantics of a failed SMTP send. The setup is documented in the server README and the mail library README.

**Architecture:** `ndopify-mail` adds `MailpitSender` (`com.wutsi.ndopify.platform.mail`): it builds Mailpit's `SendRequest` JSON from `Email` with Jackson and the JDK `HttpClient`, posts it with Basic authentication, sets 10 s connect and request timeouts, validates its url/user/password in the constructor, drops `Email.calendar` and throws `MailSendException` on a connection failure, an interrupt or a non-2xx answer. `MailService` adds an optional third constructor parameter `mailpit: MailpitSender? = null`; when set, `send` delegates to it and never touches the `JavaMailSender`; when null (the default, used by `ndopify-sandbox` and existing callers) the SMTP path is unchanged. `ndopify-server`'s `MailConfiguration` selects `ndopify.mail.transport` (`smtp` default, `mailpit`; any other value fails startup), builds `MailService(mail, from, MailpitSender(url, user, password))` when `mailpit`, and fails startup when one of `ndopify.mail.mailpit.url|user|password` is missing. `application.yml` sets `ndopify.mail.transport: smtp` with the empty Mailpit keys; `application-test.yml` sets `ndopify.mail.transport: mailpit`, maps the three values from `${MAILPIT_SERVER_URL}`, `${MAILPIT_USER}` and `${MAILPIT_PASSWORD}` with no default, removes its `spring.mail` SMTP block and disables Spring Boot's SMTP `mail` health check. `.github/workflows/ndopify-server-main.yml`'s `deploy-test` sets the three `MAILPIT_*` secrets on `ndopify-server-test` and no longer sets `SMTP_*`. No new module, build dependency, endpoint, DTO, migration, template or UI; `ndopify-sandbox` is unchanged. No structural change to `ARCHITECTURE.md`: no module, build dependency or server domain/endpoint is added; the module line still calls `ndopify-mail` the SMTP sender, which stays its default transport, and the TEST-only Mailpit path is documented in the server README (log a contradiction with `--after-merge` if the reviewer judges that line wrong; never edit the file in this story).

**Tech Stack:** Kotlin, Spring Boot 4, `ndopify-mail`'s `MailService` with Jackson 2 (`jackson-module-kotlin` inherited from the root POM) and the JDK 25 `HttpClient`, `org.springframework.mail.MailSendException`, `ApplicationContextRunner`, `com.sun.net.httpserver.HttpServer` on ephemeral loopback ports for the tests, `YamlPropertySourceLoader`, `kotlin.test`, `mockito-kotlin`; Maven with ktlint and JaCoCo.

**Spec:** the enriched body of story #965 (AC1–AC6, Decisions, Dependencies, Risks, Assumptions, Out of scope) and PRD-011 §5.1–§5.5, §6, §7, §8, §9 #1–#8 (`.bir/prd/011-mailpit-email-delivery/README.md`). Paths below are relative to the repository root.

## File Structure

| File | Change |
| --- | --- |
| `modules/ndopify-mail/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailpitSender.kt` | New: Mailpit HTTP send transport (`POST /api/v1/send`, basic auth, bounded timeouts, settings validation, calendar omitted, no retry or fallback) |
| `modules/ndopify-mail/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailService.kt` | Add the optional `mailpit` constructor parameter and delegate `send` to it when set; the SMTP path is unchanged |
| `modules/ndopify-mail/README.md` | List `MailpitSender` and `MailService`'s Mailpit path in the contents table (targeted edit under the badge block) |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/MailConfiguration.kt` | Read `ndopify.mail.transport` and `ndopify.mail.mailpit.*`; build the Mailpit or SMTP `MailService`; fail startup on missing Mailpit value or unknown transport; KDoc |
| `modules/ndopify-server/src/main/resources/application.yml` | Add `ndopify.mail.transport: smtp` and the documented empty `ndopify.mail.mailpit` keys |
| `modules/ndopify-server/src/main/resources/application-test.yml` | Select `ndopify.mail.transport: mailpit`, map the three Mailpit values from `${MAILPIT_SERVER_URL}`, `${MAILPIT_USER}`, `${MAILPIT_PASSWORD}` with no default, remove the `spring.mail` block, set `management.health.mail.enabled: false` |
| `.github/workflows/ndopify-server-main.yml` | `deploy-test` passes `MAILPIT_SERVER_URL`, `MAILPIT_USER`, `MAILPIT_PASSWORD` from GitHub secrets to `ndopify-server-test`; removes `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD` from it |
| `modules/ndopify-server/README.md` | Update the mail paragraph and the deployed-profiles environment list; add the *E-mail delivery on TEST (Mailpit)* section before *QA persona sign-in on TEST* (targeted edit under the badge block) |
| `modules/ndopify-mail/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailpitSenderTest.kt` | New: AC1, AC2, AC4, AC5 — HTTP request shape and basic auth, every content field, attachment bytes, calendar omission, no SMTP, validation, one-attempt failures and interrupt, no credential in exceptions |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/platform/MailConfigurationTest.kt` | Extend: AC3 the default SMTP context starts without Mailpit values; AC1 the Mailpit transport posts and never builds SMTP; AC4 missing Mailpit values or unknown transport fail the startup |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/MailpitConfigTest.kt` | New: AC3 base/PROD vs TEST transport; AC4 TEST environment mappings and TEST deploy secrets; AC5 no SMTP setting, no SMTP health check and no SMTP secret; AC6 README documentation |
| `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/event/OtpEventListenerTest.kt` | New: AC5 a `MailSendException` from the send is never rethrown, and the tenant and logger are cleared |

No `ndopify-dto`, web app, sandbox, CLI, `ndopify-web-core`, database migration or template changes. `MailSendingConfigurationTest` (qa profile -> SMTP to GreenMail) stays unchanged and keeps proving the default SMTP path. No POM change: `ndopify-mail` already inherits `jackson-module-kotlin` from the root POM and uses the JDK `HttpClient`; tests use the JDK `HttpServer`.

## Global Constraints

- **SEC-4, TRUST-5.** `MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD` come only from the environment (GitHub secrets set on `ndopify-server-test`); never in the repository, a default, a URL, a log line, an exception message, an issue or a test fixture (tests use fake `mailpit-user` / `mailpit-secret` values). `MailpitSender` puts them only in the `Authorization: Basic` header; its exception messages carry the HTTP status and Mailpit's error text, never the credentials. No message body or personal data is logged.
- **OPS-1, OPS-4, OPS-5, OPS-19.** The Mailpit call sets explicit connect and request timeouts (10 s each). A Mailpit outage or refusal degrades only e-mail delivery: one attempt, no retry, no SMTP fallback, and the after-commit listeners keep catching and logging the `MailSendException`. A required Mailpit setting missing when the transport is `mailpit` fails the startup and names the setting; `ndopify.mail.transport` has the documented default `smtp` and only TEST selects `mailpit`; an unknown transport value fails the startup.
- **PRIV-13, SEC-4.** Mailpit's message content is the existing product e-mail and goes only to the hosted Mailpit; no new recipient or data category reaches a log, error or analytics event. The server README names the environment keys, never their values.
- **SOC-1, SOC-3, DRY-1, KISS-1, KISS-5.** The Mailpit transport lives in `ndopify-mail`'s sender next to the SMTP path, so the server and the sandbox share one sender; `MailpitSender` reuses `Receipient.toInternetAddress()` (display-name sanitisation), its payload has one place (`payload`) and one sender per path. No extra interface, factory, property class or dependency (`KISS-1`, `YAGNI-1`).
- **TDD-1, TDD-2, TDD-8, DOC-3.** Write each test first and see it fail; every criterion has a test named after its `AC<n>` at its level; `MailpitSender` and `MailConfiguration` KDoc state the non-obvious rules (calendar omitted on TEST, no retry/fallback, startup validation); the READMEs ship in the same PR; no edit to `PRODUCT.md`, `DESIGN.md`, `GLOSSARY.md`, `ARCHITECTURE.md`, `AGENTS.md` or `MEMORY.md`.
- **API, DATA, TEN.** No shared DTO, endpoint, error code, migration or tenant predicate changes; the TEST inbox is TEST-wide shared test data (PRD-011 §7) and every e-mail remains the tenant-resolved message it is today.
- **A11Y, WEB.** Not applicable: `UI: no`, no page or prototype changes.

## Review Focus

- **Credentials must not leak.** Check every exception path (`IOException`, `InterruptedException`, non-2xx) and the tests' failure assertions: no message contains the password or user; the URL never embeds userinfo; no body/headers are logged; the Basic header is built from the configured values only.
- **Configuration and CGLIB.** Kotlin `@Configuration` classes may not give their constructor parameters defaults when CGLIB-enhanced: keep `MailConfiguration`'s new `@param:Value` parameters without Kotlin defaults (their Spring placeholders carry the defaults) and update `MailConfigurationTest.configuration(...)` to pass all four. Confirm an unknown `ndopify.mail.transport` fails startup and missing `url`, `user` or `password` fails naming its key.
- **Mailpit payload shape.** Verify the JSON keys against Mailpit's `SendRequest`: `From`/`To` `{Email,Name}`, `Subject`, `HTML`, `Headers` with `Content-Language` only when `language != null`, `Attachments` `{Filename,ContentType,Content(base64)}`; nulls are omitted (`NON_NULL`), no `Reply-To` and no `Text`. Confirm `Email.calendar` is ignored (the same test asserts `METHOD:REQUEST`/`VCALENDAR` is absent while HTML and attachments are present), and that the SMTP `MailServiceTest` calendar tests stay green.
- **No SMTP path when Mailpit is set.** `MailService.send` must not call `createMimeMessage()` or cast the `JavaMailSender` when `mailpit != null`; the tests construct `MailService` with a mocked `JavaMailSender` and send through a local `HttpServer`. `ndopify-sandbox`'s `MailService(sender, FROM)` and existing tests must compile untouched (optional third parameter).
- **TEST profile is closed.** `application-test.yml` has no `spring.mail` key and `management.health.mail.enabled: false` (Spring Boot's SMTP health indicator would otherwise check the inherited localhost SMTP and report DOWN on TEST); base `application.yml` and PROD keep SMTP as default; `deploy-test` sets the three `MAILPIT_*` secrets and no `SMTP_*` secret. Old Heroku `SMTP_*` config vars become inert because the YAML no longer references them (removing them from Heroku is the owner's, not this story's).
- **Failure semantics.** A Mailpit rejection or outage throws one `MailSendException` after exactly one POST; `OtpEventListenerTest` pins that the after-commit listener never rethrows it; `OfferEmailService`/notifiers keep their existing catch-and-log behaviour, so the triggering action completes (the offer retry job remains PROD's existing behaviour, not a transport retry).
- **Docs and budgets.** Target the README edits (never rewrite the badge block, and keep #954's *QA data on TEST* section untouched); `modules/ndopify-server/AGENTS.md` and `modules/ndopify-mail/AGENTS.md` are untouched; `modules/ndopify-mail/README.md` names the new class.

## Task 1: `MailpitSender` in `ndopify-mail`

Files:
- Create `modules/ndopify-mail/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailpitSender.kt`
- Create `modules/ndopify-mail/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailpitSenderTest.kt`

- [ ] Write `MailpitSenderTest` first and see it fail (the class is missing). Start a local `HttpServer` on `InetSocketAddress("127.0.0.1", 0)` in `@BeforeTest`, record `method`, path, `Authorization`, `Content-Type` and body in an `AtomicReference`, count attempts in an `AtomicInteger`, answer `status`/`responseBody` (default 200 `{"ID":"1"}`) from a context on `/`, and stop it in `@AfterTest`. Cover:
  - `AC2 - the sender display name, recipient, subject, language header and HTML body reach Mailpit`
  - `AC2 - a blank sender address falls back to the configured from address and nameless addresses are omitted`
  - `AC2 - a message with no sender uses the configured from address`
  - `AC2 - a sender without display name and a message without language omit their keys`
  - `AC2 - a display name cannot inject a Mailpit address key`
  - `AC2 - attachments keep their name, content type and bytes`
  - `AC2 - a visit e-mail's calendar part is omitted and its HTML body and attachments are sent`
  - `AC5 - a Mailpit error answer throws MailSendException once, with no retry or SMTP fallback`
  - `AC5 - an unreachable Mailpit throws MailSendException without leaking its credentials`
  - `AC5 - an interrupted Mailpit call restores the interrupt flag and throws MailSendException`
  - `AC4 - MailpitSender refuses a blank url, user or password naming the setting`

  Assert the posted JSON with `jacksonObjectMapper().readTree(body)` (`From.Email`, `From.Name`, `To[0]`, `Subject`, `HTML`, `Headers.Content-Language`, `Attachments[0].Filename`/`ContentType`/decoded `Content`, and `ReplyTo`, `Text`, `Headers`, `Attachments` absent where expected). For `AC5` the error test builds `MailService(mail, "no-reply@wutsi.com", sender())` with a mocked `JavaMailSender`, asserts one attempt, `MailSendException` message contains `500` and not `mailpit-secret`, and `verify(mail, never()).createMimeMessage()`. The unreachable test binds and closes a `ServerSocket(0)` to get a free port; the interrupt test passes a mocked `HttpClient` whose `send(...)` throws `InterruptedException`, then asserts `Thread.interrupted()` after the call.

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
 * Sends an [Email] to Mailpit's HTTP send API (`POST /api/v1/send`) with basic authentication, the TEST-only
 * transport selected by `ndopify.mail.transport: mailpit` in ndopify-server.
 *
 * The message keeps its sender (address and display name; an empty address falls back to `from`), recipient,
 * subject, `Content-Language` header when set, HTML body and attachments (name, content type and bytes). Mailpit's
 * HTTP send API has no calendar field, so [Email.calendar] is not sent: on TEST a visit e-mail arrives with its
 * HTML body and attachments but without its iCalendar part, the accepted TEST-only limitation of PRD-011.
 *
 * One attempt, no retry and no SMTP fallback: a connection failure or a non-2xx answer throws [MailSendException],
 * like an SMTP failure, which the after-commit listeners log without failing the action. Neither the exception nor
 * its message carries the credentials.
 */
class MailpitSender(
    url: String,
    user: String,
    password: String,
    private val client: HttpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build(),
) {
    companion object {
        private val CONNECT_TIMEOUT: Duration = Duration.ofSeconds(10)
        private val REQUEST_TIMEOUT: Duration = Duration.ofSeconds(10)

        const val SEND_PATH = "/api/v1/send"
    }

    private val endpoint: URI
    private val authorization: String
    private val mapper = jacksonObjectMapper().setSerializationInclusion(JsonInclude.Include.NON_NULL)

    init {
        require(url.isNotBlank()) { "ndopify.mail.mailpit.url is required when ndopify.mail.transport is mailpit" }
        require(user.isNotBlank()) { "ndopify.mail.mailpit.user is required when ndopify.mail.transport is mailpit" }
        require(password.isNotBlank()) {
            "ndopify.mail.mailpit.password is required when ndopify.mail.transport is mailpit"
        }
        endpoint = URI.create(url.trimEnd('/') + SEND_PATH)
        authorization = "Basic " + Base64.getEncoder().encodeToString("$user:$password".toByteArray(Charsets.UTF_8))
    }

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

## Task 2: `MailService` selects the Mailpit transport

Files:
- Modify `modules/ndopify-mail/src/main/kotlin/com/wutsi/ndopify/platform/mail/MailService.kt`
- Extend `modules/ndopify-mail/src/test/kotlin/com/wutsi/ndopify/platform/mail/MailpitSenderTest.kt`

- [ ] Add the first test to `MailpitSenderTest` and see it fail (the third constructor argument is missing):

  `AC1 - MailService sends through the configured Mailpit sender and never touches SMTP` — construct `MailService(mock<JavaMailSender>(), "no-reply@wutsi.com", sender())`, call `send(message)`, assert the local `HttpServer` received one `POST` to `/api/v1/send` with `Authorization: Basic base64("mailpit-user:mailpit-secret")` and `Content-Type: application/json`, and `verify(mail, never()).createMimeMessage()`.

- [ ] Change `MailService` to take the optional transport and delegate. Rename the existing `send` method to `private fun sendSmtp(email: Email)` and keep its body and every helper (`protocol`, `prepare`, `createMessage`, `createContent`, `calendarPart`, `attachmentPart`) untouched:

```kotlin
class MailService(
    private val mail: JavaMailSender,
    val from: String = "no-reply@wutsi.com",
    private val mailpit: MailpitSender? = null,
) {
    /**
     * Sends the message through the configured transport: Mailpit's HTTP send API when a [MailpitSender] is set
     * (TEST only), SMTP otherwise. Each SMTP send takes its own transport; JavaMail generates the `Message-ID` in
     * `saveChanges()`.
     */
    fun send(email: Email) {
        if (mailpit != null) {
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

- [ ] Run `mvn -Pfast -pl modules/ndopify-mail test -Dtest='MailpitSenderTest,MailServiceTest'` (the SMTP tests, including the calendar tests and the `MailSendException` error test, stay green). Then run `mvn -pl modules/ndopify-mail verify` and confirm the 0.98 line / 0.95 class coverage gate passes (the new class's null-sender, interrupt and unreference branches are covered by the tests above).

## Task 3: `MailConfiguration` selects the transport and fails fast

Files:
- Modify `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/config/platform/MailConfiguration.kt`
- Modify `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/platform/MailConfigurationTest.kt`

- [ ] Extend `MailConfigurationTest` first and see the new tests fail. Add a `runner` built from `ApplicationContextRunner().withUserConfiguration(MailConfiguration::class.java).withBean(JavaMailSender::class.java, { mock<JavaMailSender>() }).withBean(Clock::class.java, { Clock.systemUTC() }).withPropertyValues(...)` with the `ndopify.mail.verification.*` values (`ses.region=us-east-1`, `ses.access-key=`, `ses.secret-key=`, `timeout-seconds=2`, `health.up-ttl-minutes=1`, `health.down-ttl-seconds=15`). Add:
  - `AC3 - smtp is the default and starts without any Mailpit setting` — no transport property: `context.startupFailure` is null and `MailService` bean exists.
  - `AC1 - the mailpit transport posts the message to Mailpit and never builds an SMTP message` — start a local `HttpServer` on `/api/v1/send` that records the body and answers 200; set `ndopify.mail.transport=mailpit`, `ndopify.mail.mailpit.url=http://127.0.0.1:<port>/`, `user=mailpit-user`, `password=mailpit-secret`; send an `Email` through the `MailService` bean, assert one request whose body contains `"Subject":"Hello"` and `"HTML":"<p>Yo man</p>"`, and `verify(context.getBean(JavaMailSender::class.java), never()).createMimeMessage()`.
  - `AC4 - the mailpit transport fails startup when its url, user or password is missing` — for each of `ndopify.mail.mailpit.url`, `ndopify.mail.mailpit.user`, `ndopify.mail.mailpit.password`, set the other two plus `ndopify.mail.transport=mailpit` and assert `context.startupFailure` whose cause chain mentions that key.
  - `AC4 - an unknown transport value fails startup naming the property` — `ndopify.mail.transport=sendmail`: startup failure mentions `ndopify.mail.transport`.
  - Update the existing `configuration(accessKey, secretKey)` helper to pass the four new constructor arguments (`"smtp", "", "", ""`); keep the three SES tests green.

- [ ] Change `MailConfiguration` (no Kotlin default values on constructor parameters — CGLIB `@Configuration` refuses them; the Spring placeholders hold the defaults):

```kotlin
@Configuration
open class MailConfiguration(
    private val mail: JavaMailSender,
    @param:Value("\${ndopify.mail.verification.ses.region}") private val region: String,
    @param:Value("\${ndopify.mail.verification.ses.access-key}") private val accessKey: String,
    @param:Value("\${ndopify.mail.verification.ses.secret-key}") private val secretKey: String,
    @param:Value("\${ndopify.mail.verification.timeout-seconds}") private val timeoutSeconds: Long,
    @param:Value("\${ndopify.mail.verification.health.up-ttl-minutes}") private val upTtlMinutes: Long,
    @param:Value("\${ndopify.mail.verification.health.down-ttl-seconds}") private val downTtlSeconds: Long,
    private val clock: Clock,
    @param:Value("\${ndopify.mail.transport:smtp}") private val transport: String,
    @param:Value("\${ndopify.mail.mailpit.url:}") private val mailpitUrl: String,
    @param:Value("\${ndopify.mail.mailpit.user:}") private val mailpitUser: String,
    @param:Value("\${ndopify.mail.mailpit.password:}") private val mailpitPassword: String,
) {
    @Bean
    open fun mailService(
        @Value("\${spring.mail.properties.mail.smtp.from:\${spring.mail.username:no-reply@wutsi.com}}") from: String,
    ): MailService {
        return when (transport) {
            "smtp" -> MailService(mail, from)
            "mailpit" -> MailService(mail, from, MailpitSender(mailpitUrl, mailpitUser, mailpitPassword))
            else -> throw IllegalArgumentException("Unknown ndopify.mail.transport: $transport (smtp or mailpit)")
        }
    }
    // the Mustache, MailBodyResolver and SES bean methods stay unchanged
}
```

  Import `com.wutsi.ndopify.platform.mail.MailpitSender`; update the class KDoc to name `ndopify.mail.transport`, the Mailpit path and the startup refusal. `MailConfigurationTest` and `MailSendingConfigurationTest` must compile and pass (the latter is `@SpringBootTest` with the `qa` profile and needs local MySQL; run it if available).

## Task 4: TEST profile, deploy workflow and failure contract

Files:
- Modify `modules/ndopify-server/src/main/resources/application.yml`
- Modify `modules/ndopify-server/src/main/resources/application-test.yml`
- Modify `.github/workflows/ndopify-server-main.yml`
- Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/config/MailpitConfigTest.kt`
- Create `modules/ndopify-server/src/test/kotlin/com/wutsi/ndopify/security/server/event/OtpEventListenerTest.kt`

- [ ] Write `MailpitConfigTest` first and see it fail while the YAML and workflow are unchanged. It loads YAML with `YamlPropertySourceLoader` (`source("application.yml")`, `source("application-prod.yml")`, `source("application-test.yml")`) and reads the workflow as `File("../..", ".github/workflows/ndopify-server-main.yml").readText()` (tests run from `modules/ndopify-server`):
  - `AC3 - smtp stays the default and only the TEST profile selects Mailpit` — base `ndopify.mail.transport` == `smtp`; PROD has neither `ndopify.mail.transport` nor `ndopify.mail.mailpit.url`; TEST `ndopify.mail.transport` == `mailpit`.
  - `AC4 - the TEST profile reads the Mailpit url, user and password from the environment with no default` — TEST `ndopify.mail.mailpit.url` == `\${MAILPIT_SERVER_URL}`, `.user` == `\${MAILPIT_USER}`, `.password` == `\${MAILPIT_PASSWORD}` (raw YAML strings, no `:default`).
  - `AC5 - the TEST profile carries no SMTP setting and disables the SMTP health check` — no key of the TEST YAML starts with `spring.mail`; `management.health.mail.enabled` == `false`.
  - `AC4 - the TEST deploy workflow sets the Mailpit secrets on ndopify-server-test and no SMTP secret` — for each of `MAILPIT_SERVER_URL`, `MAILPIT_USER`, `MAILPIT_PASSWORD` the workflow contains `NAME: ${{secrets.NAME}}` and `heroku config:set --app "$HEROKU_APP" NAME="$NAME"`; and it contains no `secrets.SMTP_`.
  - `AC6 - the server README documents the TEST Mailpit settings and the closed inbox` — reads `File("README.md")` and asserts it mentions `MAILPIT_SERVER_URL`, `MAILPIT_USER`, `MAILPIT_PASSWORD`, `ndopify.mail.transport` and `/api/v1/send`.

- [ ] Write `OtpEventListenerTest` first (it passes against the existing listener and pins the contract our transport relies on): `AC5 - a Mailpit failure is logged, never rethrown, and the tenant is cleared` — `mock<OtpService>()`, `doThrow(MailSendException("Mailpit rejected the e-mail: HTTP 500")).whenever(service).sendEmail(1L, "123456")`, call `OtpEventListener(service).onOtpCreated(OtpCreatedEvent(authFactorId = 1L, code = "123456", tenantId = 7L))`, assert the service was called and `TenantContext.get()` and `KVLoggerThreadLocal.get()` are null.

- [ ] In `application.yml` under `ndopify.mail:` add:
```yaml
    mail:
        transport: smtp                       # smtp (local, PROD) | mailpit (TEST only): Mailpit's HTTP send API
        mailpit:
            url: ""                           # ${MAILPIT_SERVER_URL} in TEST; required when transport is mailpit
            user: ""                          # ${MAILPIT_USER} in TEST
            password: ""                      # ${MAILPIT_PASSWORD} in TEST; never logged
        verification:
            # unchanged from here
```

- [ ] In `application-test.yml` add `management.health.mail.enabled: false` (with a one-line comment: TEST sends through Mailpit, never SMTP), delete the `spring.mail:` block (`host`, `username`, `password`, `properties.mail.smtp.*` from `${SMTP_*}`), and under `ndopify:` add:
```yaml
    mail:
        transport: mailpit
        mailpit:                           # No default: the server does not start without all three
            url: ${MAILPIT_SERVER_URL}
            user: ${MAILPIT_USER}
            password: ${MAILPIT_PASSWORD}
```

- [ ] In `.github/workflows/ndopify-server-main.yml` in `deploy-test`, replace the `SMTP_USER`/`SMTP_PASSWORD`/`SMTP_HOST`/`SMTP_PORT` entries of the *Prepare Heroku Files* `env:` block with `MAILPIT_SERVER_URL: ${{secrets.MAILPIT_SERVER_URL}}`, `MAILPIT_USER: ${{secrets.MAILPIT_USER}}`, `MAILPIT_PASSWORD: ${{secrets.MAILPIT_PASSWORD}}`, and replace the four `heroku config:set ... SMTP_*` lines with the three `heroku config:set --app "$HEROKU_APP" MAILPIT_SERVER_URL="$MAILPIT_SERVER_URL"` (and `MAILPIT_USER`, `MAILPIT_PASSWORD`) lines. Leave `SPRING_PROFILES_ACTIVE=test` and every other setting unchanged.

- [ ] Run `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MailpitConfigTest,OtpEventListenerTest,MailConfigurationTest' -Dsurefire.failIfNoSpecifiedTests=false` and see all green.

## Task 5: Documentation

Files:
- Modify `modules/ndopify-server/README.md`
- Modify `modules/ndopify-mail/README.md`

- [ ] In `modules/ndopify-server/README.md` (targeted edits under the badge block, never a rewrite):
  - In the mail paragraph of *Environment Setup*, say that locally and on PROD e-mails go to the SMTP server under `spring.mail` (`localhost:1025` by default), and that on TEST they go to the hosted Mailpit's HTTP send API (link to the new section).
  - In the deployed-profiles paragraph, move `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD` to `prod`, and give `test` `MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD` (no default: missing one prevents startup), beside the existing `QA_*` values.
  - Add the section `## E-mail delivery on TEST (Mailpit)` before `## QA persona sign-in on TEST` documenting: `ndopify.mail.transport: mailpit` is selected by TEST only (`smtp` is the base and PROD default); the sender posts each message to `POST <MAILPIT_SERVER_URL>/api/v1/send` with basic authentication of `MAILPIT_USER`/`MAILPIT_PASSWORD`; Mailpit stores in a closed inbox and relays nothing (no TEST e-mail reaches a real recipient), readable through `GET /api/v1/search` and `GET /api/v1/message/{id}` or its inbox page; the deploy sets the three values on `ndopify-server-test` from the `MAILPIT_*` GitHub secrets (never in the repository, logs, issue or evidence); `application-test.yml` maps them with no default so startup fails when one is missing, carries no `spring.mail` setting and disables the SMTP health check; every message keeps its sender address and display name, recipient, subject, `Content-Language`, HTML body and attachments, while a visit e-mail loses its iCalendar part on TEST (Mailpit's HTTP send API has no calendar field); a Mailpit outage or rejection is logged without credentials and never fails the action (one attempt, no retry, no SMTP fallback).
- [ ] In `modules/ndopify-mail/README.md` (targeted edit preserving the badge block): add the `MailpitSender` row to the contents table (`POST /api/v1/send`, basic authentication, no calendar part, one attempt, no SMTP fallback) and note `MailService`'s Mailpit path in its row.
- [ ] Run `mvn -q -pl modules/ndopify-mail,modules/ndopify-server -am validate` (ktlint) and the AC tests: `mvn -pl modules/ndopify-mail verify` and `mvn -Pfast -pl modules/ndopify-server -am test -Dtest='MailpitConfigTest,OtpEventListenerTest,MailConfigurationTest' -Dsurefire.failIfNoSpecifiedTests=false`; run `MailSendingConfigurationTest` when local MySQL is available to keep the qa-profile SMTP proof green. Do not edit `PRODUCT.md`, `DESIGN.md`, `GLOSSARY.md`, `ARCHITECTURE.md`, `AGENTS.md` or `MEMORY.md`.

## QA

```yaml
- ac: AC1
  type: manual
  title: "An e-mail TEST sends lands in the hosted Mailpit inbox and is readable there, with no real mailbox in the loop"
  as: "visitor"
  start: "partner-central: /find-property"
  steps:
    - "Open Partner Central's public *Trouver un bien* wizard (/find-property) in a fresh browser session."
    - "Complete its steps with any valid answers (Louer / Résidentiel, a city and neighbourhood the form offers, a property type, budget and move-in date) and, at the contact step, the unique invented address qa-965-<run>@example.org (e.g. qa-965-20261229-1), an invented name and WhatsApp number, then submit with *Envoyer ma demande*."
    - "On the *Demande enregistrée* confirmation, read that the request waits for the e-mail address confirmation."
    - "Search the TEST Mailpit inbox for messages to qa-965-<run>@example.org (its inbox page or GET /api/v1/search?query=to:<address>), then open the message with GET /api/v1/message/{id}."
  expect:
    - "The confirmation page says the request is registered and waits for the address confirmation."
    - "The TEST Mailpit inbox holds one message to qa-965-<run>@example.org, and no message reaches any real mailbox."
    - "Its subject is Confirmez votre adresse e-mail — <tenant name> · mandat <id>, its sender is no-reply@wutsi.com, its Content-Language header is fr, and its HTML body carries the public site's /confirm-mandate?token=<token> link."
    - "Mailpit's inbox page shows the same message."
  note: "Needs the TEST Mailpit URL and basic-auth credentials the product owner gives privately (PRD-011 open question #1) and the TEST public URLs; never write them in the report. The unique address makes the script independent of earlier runs. Sender display names and attachments are covered by the AC2 tests (this e-mail has neither), and the closed inbox/no-SMTP setting by the AC4 and AC5 tests."
- ac: AC2
  type: covered
  title: "The Mailpit message keeps the sender display name, recipient, subject, language header, HTML body and attachments, without the calendar part or a Reply-To"
  note: "MailpitSenderTest reads the posted JSON: sender and recipient addresses and display names (blank sender falls back to from, blank name omitted), subject, Content-Language only when set, HTML body, attachments name/content type/decoded bytes, no Reply-To, and a visit e-mail's VCALENDAR/METHOD:REQUEST absent with HTML and attachments present; Mailpit adds no logic to those fields."
- ac: AC3
  type: covered
  title: "SMTP remains the default for local development, PROD, the sandbox and the test suite; only TEST selects Mailpit"
  note: "MailConfigurationTest starts the default context with no Mailpit setting; MailpitConfigTest reads application.yml (transport smtp), application-prod.yml (no override) and application-test.yml (mailpit); MailSendingConfigurationTest keeps sending through the qa profile's SMTP GreenMail port; ndopify-sandbox's MailService(sender, FROM) is untouched."
- ac: AC4
  type: covered
  title: "The TEST profile requires the Mailpit url, user and password from the environment and the TEST deploy sets them from secrets, with no SMTP setting"
  note: "MailConfigurationTest fails the context when any Mailpit value is missing or the transport value is unknown; MailpitConfigTest asserts the TEST profile maps ${MAILPIT_SERVER_URL}, ${MAILPIT_USER} and ${MAILPIT_PASSWORD} with no default, has no spring.mail key, disables the SMTP health check, and the deploy-test workflow sets the three MAILPIT_* secrets on ndopify-server-test and no SMTP secret."
- ac: AC5
  type: covered
  title: "A Mailpit outage or refusal is logged, never fails the action, and makes one attempt without retry or SMTP fallback"
  note: "MailpitSenderTest proves exactly one POST and a MailSendException on a 500, an unreachable host and an interrupt, never touching the JavaMailSender when Mailpit is configured and never putting the credentials in the exception; OtpEventListenerTest proves the after-commit listener catches the MailSendException, logs it and never rethrows it."
- ac: AC6
  type: covered
  title: "The server README documents the TEST Mailpit setup, its environment values and the closed inbox"
  note: "MailpitConfigTest reads modules/ndopify-server/README.md for MAILPIT_SERVER_URL, MAILPIT_USER, MAILPIT_PASSWORD, ndopify.mail.transport and /api/v1/send; the README ships in the same pull request as the code."
```
