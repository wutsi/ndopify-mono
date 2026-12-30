# ndopify-mail

[![main](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-mail-main.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-mail-main.yml)
[![pull_request](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-mail-pr.yml/badge.svg)](https://github.com/wutsi/ndopify-mono/actions/workflows/ndopify-mail-pr.yml)
[![JaCoCo](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-mail-jacoco.svg)](https://github.com/wutsi/ndopify-mono/blob/main/.github/badges/ndopify-mail-jacoco.svg)

A library (jar, no `Application`, not deployed) holding the platform's e-mail templates and the code that renders and
sends them. [ndopify-server](../ndopify-server) uses it for every e-mail, and [ndopify-sandbox](../ndopify-sandbox) for
the ones it shows in its local inbox, so both send the same e-mail. It depends on no other module.

## Contents

Package `com.wutsi.ndopify.platform.mail`:

| Class / folder                        | Purpose                                                                                          |
|---------------------------------------|--------------------------------------------------------------------------------------------------|
| `MailBodyResolver`                    | Renders a template (MJML + Mustache) with its values into HTML. `create()` gives the one every app uses. |
| `MailService`                         | Sends an `Email` (HTML body, attachments, calendar part) through the `JavaMailSender` it is given; a recipient at the QA domain takes the `MailpitSender` when one is configured. |
| `MailpitSender`                       | Posts an `Email` addressed to the QA domain to Mailpit's HTTP send API (`POST /api/v1/send`, basic authentication): no calendar part, one attempt, no SMTP fallback. |
| `src/main/resources/mail/<domain>/`   | The templates; their shared styles are in `mail.css` and `fragments/`.                            |

## Build & Test

```bash
cd modules/ndopify-mail
mvn verify
```

Tests are plain unit tests (no Spring context, no MySQL): GreenMail receives what `MailService` sends.

## Versioning

Not released or published, like [ndopify-dto](../ndopify-dto/README.md#versioning): the apps build it from source, so a
change here ships in the same pull request as the code that uses it.
