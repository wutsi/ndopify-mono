# E-mail delivery to Mailpit on TEST

**PRD:** PRD-011 · **Status:** ready
**UI:** no
**Created:** 2026-12-29
**Sources:** [`PRODUCT.md`](https://github.com/wutsi/ndopify-mono/blob/main/PRODUCT.md) · conversation with the product
owner of 2026-12-29 (no issue filed) · PRD-010 · `AGENTS.md` · `modules/ndopify-server/README.md`

## 1. Problem & why now

TEST sends its e-mail over SMTP, like PROD, to the recipients named on each message. A check that involves e-mail is
therefore hard to automate: the message leaves for a real mailbox the automation cannot read. PRD-010, which brings
story verification to TEST, left the e-mailed sign-in code and message content to the owner for that reason.

The owner has set up a Mailpit server on Heroku, reached over HTTP with basic-auth credentials, and recorded the
`MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD` GitHub secrets. Mailpit keeps every message and exposes it
through its HTTP API, so one TEST inbox becomes readable by automation. Without this, each story touching an e-mail
waits for a manual check.

## 2. Users & jobs

The product roles are those `PRODUCT.md` defines; internal users only, as in PRD-010.

| Persona | Job to be done | Must be able to |
|---|---|---|
| **bir's tester** (AI agent) | Verify a story whose criteria involve an e-mail | Trigger the action on TEST, read the message from Mailpit, extract its code, link or content |
| **Product owner** | Trust a verified story; inspect TEST e-mail by hand | See the messages TEST sent in the inbox, without managing a real mailbox |
| **Developer** (AI agent) | Make TEST deliver every e-mail to the readable inbox | Configure the TEST transport and deployment without touching PROD |

## 3. Outcomes

**Goals**
- Every e-mail the TEST server sends lands in the hosted Mailpit inbox.
- Automation reads TEST e-mail through Mailpit's HTTP API, with no person in the loop.
- TEST never sends an e-mail to a real recipient; PROD and local development deliver as today.

**Success metrics** (names only)
- E-mails delivered to the TEST Mailpit inbox.
- Automated checks that read a TEST e-mail.
- Checks left to the owner for want of a readable TEST e-mail.
- Mailpit delivery failures.

**Non-goals**: reading messages in platform code or UI; changing PROD, local development or the sandbox; preserving
the iCalendar part on TEST (§5); building the e-mail checks or the QA sign-in (PRD-010's stories); hosting,
authenticating or retaining messages in Mailpit (the owner's setup).

**Anti-goals**: PROD sends to Mailpit, or TEST falls back to real SMTP when Mailpit fails; a Mailpit failure fails a
business action; a credential appears in the repository, logs, an issue or evidence; a message in the TEST inbox
carries real-person data.

## 4. Solution overview

The shared mail sender gains a path that posts each rendered e-mail to Mailpit's HTTP send endpoint instead of SMTP;
the TEST profile selects it, reading its URL and credentials from environment values the TEST deployment sets from the
`MAILPIT_*` GitHub secrets. Mailpit stores every message and relays nothing: TEST's e-mail becomes a closed inbox that
automation reads through Mailpit's HTTP API. PROD and local development keep SMTP.

This PRD supersedes three statements of PRD-010 for TEST — that reading e-mail content is out of scope, that stories
about the e-mailed sign-in code are out of scope, and that TEST sends real e-mail. PRD-010 itself stays unchanged; its
stories now have a readable TEST inbox to build on.

Rejected: reading a real mailbox (the obstacle itself, slow and rate-limited; already rejected by PRD-010); pointing
TEST's SMTP settings at the hosted Mailpit (it exposes HTTP with credentials); SMTP to a catch-all mailbox (e-mail
would still leave TEST for real addresses); a read API or UI in the platform (duplicates Mailpit's own API); sending
PROD through Mailpit (production e-mail must reach real recipients).

## 5. Scope & constraints

**In scope**
1. A Mailpit HTTP delivery path in `ndopify-mail`'s sender, selected by configuration; SMTP stays the default.
2. The TEST profile selects it and reads the server URL, user and password from environment values; the TEST deploy
   workflow sets them on `ndopify-server-test` from the `MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD`
   GitHub secrets. The server does not start with the Mailpit path selected and a value missing.
3. Every e-mail TEST sends goes to Mailpit: all templates, sender display names, language headers, HTML body and
   attachments.
4. The TEST inbox is closed: no e-mail leaves TEST for a real recipient.
5. The setup is documented where the server's mail and TEST environment are described.

**Out of scope**: reading messages in platform code or a UI (automation uses Mailpit's HTTP API); PROD, local and
sandbox delivery; the automation that performs checks, and any change to the sign-in flows; Mailpit hosting,
credentials at rest and retention.

**Constraints**
- Only the TEST profile selects Mailpit; PROD keeps SMTP, and no default configuration selects Mailpit.
- Sending keeps today's semantics: the triggering action completes, and a Mailpit outage or rejection is only logged
  (identifiers, never credentials) — never a failure of the action, no retry, no SMTP fallback.
- The credentials come from GitHub secrets, are set on the TEST Heroku app only, and never appear in the repository,
  logs, this PRD, an issue or evidence.
- Mailpit exposes `POST /api/v1/send` to deliver a message, and `GET /api/v1/search` and `GET /api/v1/message/{id}` to
  find and read it, behind basic authentication with the same credentials.
- **Known limitation:** visit e-mails carry an iCalendar part, and Mailpit's HTTP send API has no calendar field, so a
  TEST copy arrives with its HTML body and attachments but without the calendar invitation. The calendar part stays
  covered by unit tests and checked by hand outside TEST.
- One check runs on TEST at a time (PRD-010); automation finds its message by recipient in the shared inbox.
- The repository, its issues and the evidence are public.

## 6. Experience

UI: no. No product screen is added or changed.

### Flows

**An action sends an e-mail on TEST:** the action commits and triggers an e-mail as today; the server posts the
rendered message to Mailpit's HTTP API; Mailpit stores it in the TEST inbox; the action completes as before.

**A check reads a TEST e-mail:** the action triggers the message; automation searches the inbox by recipient and
fetches the message through Mailpit's HTTP API; it extracts the code, link or content and continues. If no message
arrives within its wait, the check reports the missing e-mail and the criterion is not verified by automation.

**Mailpit is unreachable or refuses a message:** the action completes, the failure is logged, and the next check sees
the missing message. **On PROD or locally:** unchanged, SMTP.

### Screens

N/A: no screen is added or changed.

### Content & language

N/A: TEST messages are the product's French e-mails, unchanged; logs and docs are in English.

## 7. Roles, data & permissions

- **Users:** bir's tester, the product owner and the developer (§2). No new product role.
- **Readers of the TEST inbox:** the owner and the automation environment, with the Mailpit credentials; the inbox is
  TEST-wide, shared, and holds test data only.
- **Data:** messages sent on the QA personas' invented data (PRD-010) — invented addresses, names and records, codes
  and links that work on TEST only. No real-person data.
- **Credentials:** the `MAILPIT_*` values stay secrets; never in the repository, a log, an issue, evidence or this PRD.
  How automation receives them is open question #1.
- **Tenancy:** unchanged; each message remains the tenant-resolved e-mail it is today.

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| Mailpit unreachable, slow, or unreachable from the automation environment | TEST e-mails missing; checks cannot read them | Failures logged; action still succeeds; automation reports the missing message; owner verifies reachability (open question #1) |
| A configuration mistake selects Mailpit on PROD | Real customers' e-mail lost | Only the TEST profile selects it; a test pins PROD on SMTP |
| A credential leaks into logs or evidence, or the inbox is reachable without it | Access to TEST e-mails and their links | Never logged or printed; the server requires the credentials; the owner protects the hosted Mailpit |
| Calendar invitation absent from TEST visits | TEST visit e-mails differ from PROD | Accepted TEST-only limitation; MIME part covered by unit tests and manual check outside TEST |
| Two checks read the shared inbox at once | One reads the other's message | One check at a time (PRD-010); lookup by recipient |

## 9. Decisions & open questions

### Decisions

Made by the product owner on 2026-12-29; the product agent proposed each one and the owner confirmed it.

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| 1 | The platform only delivers; automation reads messages from Mailpit's HTTP API | Reading needs no platform change | A platform read endpoint or helper |
| 2 | Only TEST switches to Mailpit; PROD, local dev and sandbox unchanged | A test-only transport must never reach PROD | Any profile-selectable transport |
| 3 | The TEST inbox is closed: no e-mail leaves TEST for a real recipient | Replaces PRD-010's real-e-mail assumption | Relaying messages; a catch-all mailbox |
| 4 | Accept a TEST-only limitation: visit e-mails lose their calendar part on TEST | Mailpit's HTTP send API has no calendar field | Preserving the calendar part on TEST |
| 5 | PRD-011 stands alone and notes it supersedes PRD-010's statements; PRD-010 untouched | PRD-010's stories need no rewrite | Revising PRD-010 in this run |
| 6 | Delivery failure unchanged: logged only, no retry, no SMTP fallback | Same semantics as PROD; e-mail never blocks an action | Failing the request; retrying; SMTP fallback |
| 7 | The transport lives in `ndopify-mail`'s sender, enabled in `ndopify-server`'s test config and TEST deploy workflow | One shared sender, one profile switch | A server-only sender; changing the sandbox |
| 8 | The owner provides the URL and credentials privately to the agent environment, never in the repo or evidence | GitHub secrets are not readable by agents; non-blocking open question #1 | Committing values; passing them through the repo |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| 1 | The Mailpit URL, user and password, and how the automation environment receives them | Product owner | No |

## 10. Glossary

N/A: no term is added or changed. The PRD uses the terms of
[`GLOSSARY.md`](https://github.com/wutsi/ndopify-mono/blob/main/GLOSSARY.md); Mailpit is the name of the tool.

| Term | Meaning | Avoid | Change |
|---|---|---|---|
| — | — | — | — |

## 11. Handoff to design

N/A: UI: no.

- **Story:** [#964](https://github.com/wutsi/ndopify-mono/issues/964) · PRD-011
- **Module(s):** `ndopify-mail`, `ndopify-server`, `.github/workflows/ndopify-server-main.yml` (TEST deploy), and the
  docs describing the server's mail and TEST environment
- **Prototype directory:** N/A
- **Plans:** `.bir/stories/<id>/plan.md`, one per story
- **Sample data:** the QA personas and invented data of PRD-010
