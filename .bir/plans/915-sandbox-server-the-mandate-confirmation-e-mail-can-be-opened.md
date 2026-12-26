# The mandate confirmation e-mail in the sandbox — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Story:** [#915](https://github.com/wutsi/ndopify-mono/issues/915) (`UI: no`)
**Base:** 588aaa86883d8e1ab24b0d54ae9bbf14e4eabfc7
**Builds on:** none (#912, the rename to `ndopify-sandbox`, is merged and in the base)

**Goal:** A visitor's form in the sandbox puts the server's real confirmation e-mail in a local inbox, and its button
confirms the address on the public site.

**Architecture:** The server's mail templates, renderer and sender move, unchanged, into a new library `ndopify-mail`.
`ndopify-sandbox` uses it to send one e-mail to a private Mailpit that `sandbox.sh` starts, and answers the two
confirmation routes from the link itself, since the mock keeps no write.

**Tech Stack:** Kotlin, Spring Boot 4, MJML + Mustache, Angus Mail, GreenMail (tests), Mailpit, Bash, GitHub Actions.

**Spec:** the story body of #915 (`AC1`–`AC7`, *Decisions*) and the module's
[`AGENTS.md`](https://github.com/wutsi/ndopify-mono/blob/main/modules/ndopify-sandbox/AGENTS.md).

The code of this plan was trialled on the base: the library, the server, the sandbox, the script and the workflow files.
The suites of the three modules pass with their coverage gates, and a browser followed the e-mail to "Adresse e-mail
confirmée". The documents of Tasks 1 and 3 were not trialled, except the server's `AGENTS.md`, and the workflows did not run
on GitHub.

One server test class may answer HTML 404s when IntelliJ is open: Tomcat then drew port 63342, which IntelliJ holds. Run
that class again.

## File Structure

| Path | Change |
|---|---|
| `modules/ndopify-mail/` | New library: `pom.xml`, `AGENTS.md`, `CLAUDE.md`, `README.md`, and the files moved from the server |
| `modules/ndopify-server/src/main/kotlin/com/wutsi/ndopify/platform/mail/` | Loses `Email`, `EmailAttachment`, `EmailCalendar`, `MailBodyResolver`, `MailFilter`, `MailService`, `Receipient`, `filter/`; keeps `MailImages` and `verification/` |
| `modules/ndopify-server/src/main/resources/mail/` | Moves whole to the library |
| `modules/ndopify-server/src/test/…/platform/mail/`, `src/test/resources/mail/test.mjml` | `MailBodyResolverTest`, `MailButtonTemplateTest`, `AgentFooterLayoutTest`, `AgentSignatureTest`, `MailServiceTest`, `filter/` and `test.mjml` move; `MailImagesTest`, `MailImagesTestSupport`, `verification/` stay |
| `modules/ndopify-server/…/config/platform/MailConfiguration.kt`, new `MailSendingConfigurationTest.kt` | The wiring, and its test |
| `modules/ndopify-sandbox/…/config/InboxConfiguration.kt` | New: the only mail sender, bound to `127.0.0.1` |
| `modules/ndopify-sandbox/…/mail/{ConfirmationToken,MandateConfirmationMailet}.kt` | New: the link's content, the e-mail |
| `modules/ndopify-sandbox/…/endpoint/MandateConfirmationEndpoints.kt` | New: the two routes |
| `modules/ndopify-sandbox/…/endpoint/MandateEndpoints.kt`, `…/security/SandboxAuthenticationFilter.kt`, `application.yml` | Send the e-mail; two public routes; the inbox's port |
| `modules/ndopify-sandbox/sandbox.sh` | Starts and stops the inbox |
| `.github/workflows/ndopify-mail-{pr,main}.yml` | New |
| `.github/workflows/ndopify-{server,sandbox}-{pr,main}.yml` | Build and watch the library |
| `pom.xml`, both modules' `pom.xml`, `.agents/project-profile.yaml`, docs | The new module, the inbox |

## Global Constraints

- **DRY-1.** One copy of each template and of the renderer's settings.
- **SOC-3, DEEP-1.** `ndopify-mail` depends on no module of the repository and declares no Spring bean; each app wires it.
- **YAGNI-1.** One e-mail, one journey. No generic e-mail layer in the sandbox, no expired or already-used link.
- **TDD-6.** A moved test keeps its assertions. The only one dropped is `AC4 - GreenMail binds the configured SMTP port`:
  the server's new `MailSendingConfigurationTest` replaces it.
- **SEC-4, PRIV-13.** No log line holds the address, the token or the link.
- **OPS-1.** Every connection to the inbox has a 2-second timeout.
- **OPS-4.** An inbox that is down never fails the form.
- **API-4.** The two routes keep the server's paths, DTOs, status codes and error code.
- **DOC-3, DOC-7.** Each `AGENTS.md` stays in its byte budget (`.github/scripts/check-agent-docs.sh`).
- `PRODUCT.md` and `GLOSSARY.md` are not edited.

## Review Focus

- **A stale server jar on TEST.** Both server workflows find a tested jar by a key built from its sources. If
  `modules/ndopify-mail` is missing from one key, a template change deploys the old jar. Pinned in Task 2.
- **A real address e-mailed from the sandbox.** Look for any way to change the host: a property, an `MP_*` variable, a
  relay option. Pinned in Tasks 2 and 3.
- **An inbox that accepts and never answers.** The form is delayed by seconds, not blocked. Pinned in Task 2.
- **An address no e-mail can be sent to** (empty, malformed). The form answers as today. Pinned in Task 2.
- **A `|` in the visitor's address.** It is the token's separator, so the address is its last field. Pinned in Task 2.

---

### Task 1: The library `ndopify-mail`

**Files:** the `ndopify-mail`, `ndopify-server`, root `pom.xml` and workflow rows of *File Structure*.

**Interfaces:**

- Produces, in the unchanged package `com.wutsi.ndopify.platform.mail`:
  - `MailBodyResolver.create(): MailBodyResolver`, new: the renderer every sender uses;
  - `MailBodyResolver.resolve(path: String, context: Map<String, Any?>): String`, unchanged;
  - `MailService(mail: JavaMailSender, from: String = …)` and `send(email: Email)`, unchanged.
- Callers must know: a template path is a classpath path (`/mail/<domain>/<name>.mjml`), and `send` throws Spring's
  `MailException`.
- Dependencies (`DEEP-5`): the templates and MJML are in-process and tested for real; SMTP is crossed with GreenMail.
- Weighed against (`DEEP-7`): a new package `com.wutsi.ndopify.mail`. Rejected: it changes the imports of about 40
  mailets and 60 tests, and gives nothing. Also a Spring auto-configuration. Rejected: the server and the sandbox need
  different senders.

- [ ] **Step 1: Create the module and move the files.** `modules/ndopify-mail/pom.xml`: parent as
  `modules/ndopify-web-core`, artifact `ndopify-mail`, version `1.0.0-SNAPSHOT`, `jar`. Dependencies, with the versions
  the root POM's properties hold:
  - main: `com.github.spullara.mustache.java:compiler`, `dev.jcputney:mjml-java-core`,
    `org.apache.commons:commons-text`, `org.eclipse.angus:angus-mail`, `org.springframework:spring-context-support`;
  - test: `com.icegreen:greenmail` (excluding `junit:junit`), `org.jsoup:jsoup`.

  Add `modules/ndopify-mail` after `modules/ndopify-dto` in the root `pom.xml`. Move every file with `git mv`, so that
  its history follows. `MailButtonTemplateTest` must move: it reads `mail.css` as a file, which a jar does not allow.

- [ ] **Step 2: Write the library's failing test**, in `MailBodyResolverTest`:

```kotlin
@Test
fun `AC6 - the shared resolver renders the confirmation e-mail with its styles, its link and its accents`() {
    val html = MailBodyResolver.create().resolve(
        "/mail/mandate/confirmation.mjml",
        mapOf(
            "tenant_name" to "Ndopify",
            "tenant_logo_url" to "https://cdn.ndopify.com/logo.png",
            "recipient_name" to "Ray Sponsible",
            "confirm_url" to "http://localhost:8082/confirm-mandate?token=abc",
            "ttl_hours" to 72,
        ),
    )

    assertTrue("href=\"http://localhost:8082/confirm-mandate?token=abc\"" in html)
    assertTrue("#1d7edf" in html, "The shared button style is missing")
    assertTrue("enregistr&eacute;e" in html, "Accents are escaped for old mail clients")
    assertFalse("{{" in html, "A value or a partial is not resolved")
}
```

- [ ] **Step 3: Implement `MailBodyResolver.create()`** in its companion object, with exactly what the server's
  `MailConfiguration` builds today: `MjmlConfiguration` (direction `ltr`, `ClasspathIncludeResolver`, `sanitizeOutput(true)`),
  `DefaultMustacheFactory(ClasspathResolver())`, `listOf(HtmlEscapeFilter())`. Read the resources with the Kotlin
  standard library, and throw `java.io.FileNotFoundException`: `commons-io` and `okio` are not dependencies here.

- [ ] **Step 4: Free `MailServiceTest` from Spring.** GreenMail on port `0`, and
  `MailService(JavaMailSenderImpl())` with host `127.0.0.1`, that port and `UTF-8`. Drop the test named in *TDD-6*.

- [ ] **Step 5: Wire the server.** In its `pom.xml`, add `ndopify-mail` at `${project.version}` and remove the direct
  `angus-mail`. In `MailConfiguration`, remove the `mjmlRenderer` bean, make `mailBodyResolver()` return
  `MailBodyResolver.create()`, and keep `mustacheFactory`: `SignedContractRenderer` and `OfferFinalPdfRenderer` use it.
  Update the class's KDoc.

- [ ] **Step 6: Test the server's wiring.** New `config/platform/MailSendingConfigurationTest` (`@SpringBootTest`,
  profile `qa`), with GreenMail on `spring.mail.properties.mail.smtp.port` and
  `smtp.setUser(username, password)` from `spring.mail.username` / `password`. Without that user, the send fails with 535.

```kotlin
@Test
fun `AC6 - the server sends through its configured port, from its configured address`() {
    service.send(
        Email(
            sender = Receipient(displayName = "Tenant1"),
            recipient = Receipient(email = "ray.sponsible@gmail.com"),
            subject = "Hello",
            body = "Yo man",
        ),
    )

    assertEquals("Tenant1 <no-reply@wutsi.com>", smtp.receivedMessages.single().from.single().toString())
}
```

- [ ] **Step 7: Workflows.**
  - `ndopify-mail-{pr,main}.yml`: copies of `ndopify-web-core-{pr,main}.yml` with the module's name, without the
    `ndopify-dto` paths and its install line.
  - `ndopify-server-{pr,main}.yml` and `ndopify-sandbox-{pr,main}.yml`: add the paths `'modules/ndopify-mail/**'` and
    `'!modules/ndopify-mail/*.md'`, and install `-pl modules/ndopify-dto,modules/ndopify-mail`.
  - Both server workflows: the key's list becomes
    `for p in modules/ndopify-server modules/ndopify-dto modules/ndopify-mail pom.xml settings.xml …`.

- [ ] **Step 8: Documents of the new module.**
  - `modules/ndopify-mail/AGENTS.md` (`Budget: 3,000 B`): what it holds; no bean and no other module of the repository;
    a template is changed here once and its values come from each app's mailet; a test that reads a template as a file
    lives here. `CLAUDE.md`: `@AGENTS.md`. `README.md`: the three badges first, then what it is and who uses it.
  - Server `AGENTS.md` has 28 bytes free. Line 15: "Flyway, MJML, contract templates" becomes "Flyway, contract
    templates". The *Mailets* bullet starts: "build the `Email` and hand it to `ndopify-mail`'s `MailService`;
    type-specific wording lives in its template (`resources/mail/<domain>/`), not the mailet;". Result: 15,961 B.
  - Server `README.md`: the `platform.mail` line says that sending and templates are in `ndopify-mail`.
  - Root `AGENTS.md`: nine modules, a line for `ndopify-mail`, its two arrows in *Module Dependency* (server, sandbox),
    and its name beside the two libraries that are never released.
  - Root `README.md`: "Nine modules", rows for `ndopify-mail` and `ndopify-sandbox` (missing today), the same arrows, and
    the `platform.mail` mention.
  - `.agents/project-profile.yaml`: component `mail` (`path: modules/ndopify-mail`, `kind: library`,
    `title_prefix: mail`) after `dto`; `depends_on: [ dto, mail ]` for `server` and `sandbox`.

- [ ] **Step 9: Verify, then commit.**

```bash
mvn -pl modules/ndopify-mail verify                 # BUILD SUCCESS, coverage gate met
mvn -pl modules/ndopify-server -am verify           # BUILD SUCCESS; needs MySQL
bash .github/scripts/check-agent-docs.sh            # every line starts with ok
git commit -m "refactor(mail): move the e-mail templates and sender to ndopify-mail"
```

### Task 2: The sandbox sends the e-mail and answers its link

**Files:** the `ndopify-sandbox` rows of *File Structure*, but `sandbox.sh`.

**Interfaces:**

- Consumes: Task 1's `MailBodyResolver.create()` and `MailService`.
- Produces, under `com.wutsi.ndopify.sandbox`:
  - `config.InboxConfiguration`: `const val HOST = "127.0.0.1"`, `mailService(smtpPort: Int)`, `mailBodyResolver()`;
  - `mail.ConfirmationToken` (object): `issue(request: CreateMandateRequest, maskedEmail: String): String` and
    `read(token: String): MandateConfirmation?`;
  - `mail.MandateConfirmationMailet`: `send(request: CreateMandateRequest, token: String)`;
  - `GET /v1/mandates/confirmation?token=` → `GetMandateConfirmationResponse`; `POST` with `ConfirmMandateRequest` → 204.
- Callers must know: `send` never throws for a mail failure, and a token is readable by anyone and proves nothing.
- Dependencies (`DEEP-5`): the inbox is the only one out of process, crossed with GreenMail in the tests.
- Weighed against (`DEEP-7`): an opaque token and an in-memory map of requests. Rejected: the mock keeps no write, and a
  restart would break the links already in the inbox.

- [ ] **Step 1: Test set-up.** In the sandbox's `pom.xml`, add `ndopify-mail`, and `greenmail` for tests (excluding
  `junit`). Give `SandboxTest`'s `@SpringBootTest` `properties = ["ndopify.sandbox.inbox.smtp-port=1"]`, so that no test
  writes to a running sandbox's inbox.

- [ ] **Step 2: Write the failing tests.** `mail/MandateConfirmationEmailTest : SandboxTest`, with GreenMail on port `0`
  given through `@DynamicPropertySource`. The request: SEARCH, RENTAL, Douala, Bonanjo, 250 000 XAF MONTHLY,
  `Visiteur (démo)`, `visiteur@demo.invalid`. Unescape the HTML before reading links: Mustache writes `=` as `&#61;` in
  one of the two.

| Test | Asserts |
|---|---|
| `AC1 - a submitted request puts one confirmation e-mail in the inbox` | one message, to `Visiteur (démo) <visiteur@demo.invalid>`; `Return-Path` `<no-reply@demo.invalid>`; subject "Confirmez votre adresse e-mail — Ndopify (démo) · mandat 3999"; body with "Confirmer mon adresse e-mail", "72 heures" and one distinct link, on `http://localhost:8082/confirm-mandate?token=` |
| `AC1 - an offered property and a listing's contact form send it too` | LISTING + SALE, then `originListingId = 5101L`: two messages |
| `AC2 - the link's request is still to confirm, before and after each click` | twice: the read returns `MandateConfirmation(3999, READY, SEARCH, RENTAL, "Douala", "Bonanjo", 250 000 XAF MONTHLY, "vi•••@demo.invalid", 72)`, then the write returns 204 |
| `AC2 - a request without a neighbourhood has a link too` | the read's `neighborhoodName` is null |
| `AC2 - an address holding the token's separator is kept whole` | `issue(request, "a\|•••@demo.invalid")`, then `read`: the same address |
| `AC3 - a token the sandbox did not issue is not found` | empty, not Base64, two fields, unknown type, amount `three`: 404 `MANDATE_CONFIRMATION_NOT_FOUND` on both routes |
| `AC4 - the sandbox sends to the loopback interface only` | `HOST` is `127.0.0.1`; `InboxConfiguration.kt` is the only main source naming `JavaMailSenderImpl` |
| `AC5 - an address no e-mail can be sent to never fails the form` | `""`, `pas une adresse`, `a@b@c`: 200 |

  `mail/MandateConfirmationWithoutInboxTest : SandboxTest`, with `OutputCaptureExtension`:

| Test | Asserts |
|---|---|
| `AC5 - without an inbox the form still answers and one line says so, without the address nor the link` | 200; exactly one line with `mail-not-sent`, holding neither `visiteur` nor `token` |
| `AC5 - an inbox that never answers delays the form by a few seconds only` | a `ServerSocket` that never replies: `send` returns within 10 s (`assertTimeoutPreemptively`) |

  `SandboxIsolationTest`, two more:

| Test | Asserts |
|---|---|
| `AC6 - the sandbox takes its templates from ndopify-mail, never from the server nor a copy` | the POM's only in-repo dependencies are `ndopify-dto` and `ndopify-mail`; `mail/mandate/confirmation.mjml` exists once under `modules/` (skip `target`) |
| `AC6 - a change to ndopify-mail runs the server's and the sandbox's workflows, and never reuses an older server jar` | the four workflows watch `modules/ndopify-mail/**`; the two `KEY=$(for p in` lines hold ` modules/ndopify-mail ` |

- [ ] **Step 3: Run them.** `mvn -o -Pfast -pl modules/ndopify-sandbox -am test -Dtest='MandateConfirmation*Test' -Dsurefire.failIfNoSpecifiedTests=false`.
  Expected: they do not compile yet.

- [ ] **Step 4: Implement `InboxConfiguration`.** A `JavaMailSenderImpl` on `HOST` and
  `ndopify.sandbox.inbox.smtp-port` (`1026` in `application.yml`), UTF-8, with `mail.smtp.connectiontimeout`, `timeout` and
  `writetimeout` at `2000`. `mail.smtp.from` and the service's `from` are `no-reply@demo.invalid`: by default JavaMail
  sends the developer's login and host name. The host is a constant on purpose; say why in the KDoc.

- [ ] **Step 5: Implement `ConfirmationToken`.** Unpadded URL-safe Base64 of eight fields joined by `|`, in this order:
  `mandateType`, `listingType`, `cityId`, first `neighbourhoodIds` or empty, `price.amount`, `price.currency`,
  `price.periodicity`, `maskedEmail`. `read` splits with a limit of 8, looks the place names up in `SandboxLocations`,
  always answers `READY` with `CREATED_MANDATE_ID` and `CONFIRMATION_TTL_HOURS`, and returns null on a wrong field count or
  an `IllegalArgumentException`.

- [ ] **Step 6: Implement `MandateConfirmationMailet`.** Template `/mail/mandate/confirmation.mjml`, language `fr`, the
  keys the server's own mailet gives (`tenant_logo_url`, `tenant_name`, `recipient_name`, `confirm_url`, `ttl_hours`), the
  link `${SandboxTenant.PUBLIC_PORTAL_URL}/confirm-mandate?token=<token>`, and no `sender`, as on the server. Catch
  `MailException` and log at WARN
  `mail-not-sent template={} cause={}: is the sandbox's inbox running?`, the cause being its class name only.

- [ ] **Step 7: Routes.** `MandateConfirmationEndpoints` as in *Interfaces*; a null read throws
  `NotFoundException(ErrorCode.MANDATE_CONFIRMATION_NOT_FOUND)`. In `SandboxAuthenticationFilter`, add
  `/v1/mandates/confirmation` to `PUBLIC_GET_PATHS` and `PUBLIC_POST_PATHS`. `MandateEndpoints` takes
  `confirmationMailet: MandateConfirmationMailet` before `clock`, and `create` sends the e-mail before it answers. Update
  the KDoc of both classes.

- [ ] **Step 8: Verify, then commit.** `mvn -pl modules/ndopify-sandbox -am verify`: BUILD SUCCESS. Then
  `git commit -m "feat(sandbox): send the mandate confirmation e-mail and answer its link"`.

### Task 3: The inbox in `sandbox.sh`, and the documents

**Files:** `modules/ndopify-sandbox/{sandbox.sh,README.md,AGENTS.md}`, `SandboxIsolationTest.kt`, `CONTRIBUTING.md`,
`.agents/project-profile.yaml`.

**Interfaces:** consumes Task 2's port `1026`. Produces the inbox at `http://localhost:8026`.

- [ ] **Step 1: Write the failing test** in `SandboxIsolationTest`:

```kotlin
@Test
fun `AC4 - the inbox listens on the loopback interface and inherits no Mailpit setting`() {
    val command = File("sandbox.sh").readText().substringAfter("start \"The sandbox inbox\"").substringBefore("\nstart ")

    assertTrue("env -i PATH=\"\$PATH\" HOME=\"\$HOME\" mailpit " in command, command)
    assertTrue("--smtp \"127.0.0.1:\${INBOX_SMTP_PORT}\"" in command)
    assertTrue("--listen \"127.0.0.1:\${INBOX_PORT}\"" in command)
    assertTrue("relay" !in command && "forward" !in command && "database" !in command)
}
```

- [ ] **Step 2: Edit `sandbox.sh`.**
  - `INBOX_SMTP_PORT=1026` and `INBOX_PORT=8026` beside `MOCK_PORT`, both in `PORTS`. Not `1025` / `8025`: a
    developer's own Mailpit uses them.
  - After the `lsof` check, before the build: without `mailpit`, print this on stderr and exit 1:
    `mailpit is required, for the sandbox's inbox: install it (brew install mailpit), then run sandbox.sh again.`
  - The first `start`, in every mode. `env -i` drops the developer's `MP_*` settings, which can relay e-mails; without
    `--database`, Mailpit deletes its e-mails when it stops:

```bash
start "The sandbox inbox" "http://127.0.0.1:${INBOX_PORT}/readyz" 15 \
  env -i PATH="$PATH" HOME="$HOME" mailpit --quiet --disable-version-check --smtp-disable-rdns \
  --smtp "127.0.0.1:${INBOX_SMTP_PORT}" --listen "127.0.0.1:${INBOX_PORT}"
```

  - After the apps' URLs: `Inbox (every e-mail the sandbox sends): http://localhost:8026`. The header comment says it too.

- [ ] **Step 3: Documents.**
  - Sandbox `README.md`: `mailpit` is required; ports `1026` and `8026`; the inbox for a person, and
    `GET http://localhost:8026/api/v1/messages` for an agent; in the `partner-central` mode the link does not open, since the
    public site is not started. Correct the two paragraphs saying the confirmation e-mail and its link are not in the
    sandbox. The other e-mails still are not.
  - Sandbox `AGENTS.md`: it depends on `ndopify-dto` and `ndopify-mail` only; e-mails go through `InboxConfiguration` to
    the local inbox and nowhere else; an e-mail uses the server's template with the server's subject and values. In
    *Tests*, "no SMTP" becomes "GreenMail for the inbox".
  - `CONTRIBUTING.md`, *Email (Mailpit)*: the sandbox starts its own Mailpit, separate from the developer's.
  - `.agents/project-profile.yaml`, `environment.sandbox`: add `http://localhost:8026` to `origins`, with the comment
    `# the inbox: every e-mail the sandbox sends`; the `timeout` comment says "builds the modules first".

- [ ] **Step 4: Check the script by hand.** Run `modules/ndopify-sandbox/sandbox.sh all`, and follow *QA* `AC1`, `AC2` and
  `AC7`.

- [ ] **Step 5: Verify, then commit.** `mvn -pl modules/ndopify-sandbox -am verify` and
  `bash .github/scripts/check-agent-docs.sh` succeed. Then
  `git commit -m "feat(sandbox): start a local inbox with the sandbox"`.

## QA

The sandbox is never deployed: the `manual` scripts run on this machine, with `modules/ndopify-sandbox/sandbox.sh all` from
the merged code.

```yaml
- ac: AC1
  type: manual
  title: The confirmation e-mail of a public form arrives in the sandbox's inbox
  as: visitor
  start: "partner-central: /find-property"
  steps:
    - Choose "Louer" and "Résidentiel", then click "Suivant"
    - Choose the city "Douala" and the neighbourhood "Bonanjo", and continue
    - Choose "Appartement", 2 bedrooms and "Non meublé", and continue; skip the optional criteria
    - Enter the budget 250000, "Dans moins d'1 mois" and a 12-month lease, and continue
    - Enter the first name "Awa", a last name made of letters only and never used before, "Cameroun", a new address ending in "@demo.invalid", the WhatsApp number 6 99 00 00 09 and "Le matin"
    - Click "Envoyer ma demande"
    - Open http://localhost:8026
    - Open http://localhost:8026/api/v1/messages
  expect:
    - After the form, the page shows "Vérifiez votre adresse e-mail"
    - The inbox shows one e-mail to the address typed, with the subject "Confirmez votre adresse e-mail — Ndopify (démo) · mandat 3999"
    - The e-mail greets the name typed and shows the button "Confirmer mon adresse e-mail"
    - The API's answer lists the same address and subject
  note: Take more than 3 seconds to fill in the form, or it is silently dropped as a robot's. The other two forms are covered by the tests.
- ac: AC2
  type: manual
  title: The e-mail's button confirms the address on the public site, each time it is clicked
  as: visitor
  start: "partner-central: /find-property"
  steps:
    - Submit a request as in AC1, with another new address
    - Open http://localhost:8026 and open the e-mail sent to that address
    - Click "Confirmer mon adresse e-mail"
    - Go back to the e-mail and click the button again
  expect:
    - The public site opens at http://localhost:8082/confirm-mandate and shows "Adresse e-mail confirmée"
    - The second click shows "Adresse e-mail confirmée" again
  note: The page with the recap, for a client that is not a browser navigation, is covered by the tests of the sandbox's answer and of the public site.
- ac: AC3
  type: covered
  title: A link the sandbox did not send is refused
  note: One module decides the 404, and the public site's page for it already has its own tests.
- ac: AC4
  type: covered
  title: The sandbox's e-mails never leave the machine
  note: The host is a constant and the script's command is tested; nothing deployed can change them.
- ac: AC5
  type: covered
  title: The form still works when the inbox is stopped
  note: The tests run the mock with no inbox, a silent one and unusable addresses.
- ac: AC6
  type: covered
  title: The server's e-mails are unchanged and each template exists once
  note: The server's e-mail tests stay and render the moved templates from the library, and AC1 renders one from a packaged jar.
- ac: AC7
  type: manual
  title: The sandbox's inbox starts and stops with the sandbox, beside a developer's own Mailpit
  as: a developer with mailpit installed
  start: "sandbox: modules/ndopify-sandbox/sandbox.sh all, run from the repository's root"
  steps:
    - Before starting the sandbox, run "mailpit" in another terminal, unless one is already running, and open http://localhost:8025
    - Start the sandbox, and open http://localhost:8026
    - Submit a request as in AC1, with another new address
    - Reload http://localhost:8025
    - Stop the sandbox with Ctrl-C, then reload both addresses
    - Start the sandbox again, and open http://localhost:8026
    - Stop it, then run "env PATH=/usr/bin:/bin:/usr/sbin:/sbin modules/ndopify-sandbox/sandbox.sh all"
  expect:
    - The script prints "Inbox (every e-mail the sandbox sends)" with http://localhost:8026
    - The new e-mail is in http://localhost:8026 and not in http://localhost:8025
    - After Ctrl-C, http://localhost:8026 no longer answers and http://localhost:8025 still does
    - After the second start, the inbox at http://localhost:8026 is empty
    - The last command stops at once, before any build, with "mailpit is required" and "brew install mailpit"
  note: No test of the repository starts the script. Stop only the Mailpit you started yourself.
```
