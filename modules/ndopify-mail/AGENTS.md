# ndopify-mail

> **Scope:** conventions and rules only — a line stays only if it is a rule an agent could break and no test or KDoc
> enforces (`DOC-3`). Budget: 3,000 B (`DOC-7`).

A library (jar, no `Application`, not deployed): every e-mail template, its renderer (`MailBodyResolver`) and the SMTP
sender (`MailService`), in `com.wutsi.ndopify.platform.mail`. `ndopify-server` and `ndopify-sandbox` use it.

- It depends on no other module of the repository and declares no Spring bean: each app wires its own sender, since the
  server sends through its relay and the sandbox only to its local inbox.
- **One copy**: a template (`resources/mail/<domain>/<name>.mjml`) and the renderer's settings
  (`MailBodyResolver.create()`) are changed here, once, for both apps. A template holds the wording; its values come from
  each app's mailet, never from here. A new key is given by every mailet that uses the template, in the same PR.
- What only the server needs stays there: the mailets, `MailImages` and the address verification
  (`platform/mail/verification`).
- A template takes its styles and button classes from `mail/fragments/styles.mjml`, never its own.

## Tests

Plain unit tests: GreenMail on a free port for SMTP, no Spring context, no MySQL. A test that reads a template as a file
lives here, since an app sees the templates in a jar. A test of what one mailet renders lives in that mailet's module.

## Versioning

Never released, like `ndopify-dto`: the apps build it from source, so a change ships with them. The server's workflows
reuse a tested jar by a key built from its sources: this module stays in that key (`ndopify-server-{pr,main}.yml`).
