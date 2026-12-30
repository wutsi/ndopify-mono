# E-mail delivery to Mailpit on TEST

**PRD:** PRD-011 · **Status:** ready
**UI:** no
**Created:** 2026-12-29
**Sources:** [`PRODUCT.md`](https://github.com/wutsi/ndopify-mono/blob/main/PRODUCT.md) · conversations with the product
owner of 2026-12-29 and 2026-12-30 (no issue filed) · PRD-010 · `AGENTS.md` · `modules/ndopify-server/README.md`

## 1. Problem & why now

TEST sends its e-mail over SMTP, like PROD, so a check involving e-mail is hard to automate: the message leaves for a
real mailbox the automation cannot read; PRD-010 left the e-mailed sign-in code and message content to the owner. Yet
TEST also serves real recipients outside the QA personas, so it cannot stop sending real e-mail. The owner hosts
Mailpit on Heroku, reached over HTTP with the `MAILPIT_SERVER_URL`, `MAILPIT_USER` and `MAILPIT_PASSWORD` secrets and
readable through its HTTP API. Routing QA-domain e-mail to Mailpit while the rest stays on SMTP gives automation a
readable inbox without cutting TEST off.

## 2. Users & jobs

The product roles are those `PRODUCT.md` defines; internal users only, as in PRD-010.

| Persona | Job to be done | Must be able to |
|---|---|---|
| **bir's tester** (AI agent) | Verify a story involving an e-mail | Trigger a QA-persona action on TEST, read its message in Mailpit, extract code, link or content |
| **Product owner** | Trust verifications; receive TEST e-mail as today | Inspect QA-domain messages in Mailpit; still receive real TEST e-mail at real addresses |
| **Developer** (AI agent) | Route QA-domain e-mail to Mailpit, the rest on SMTP | Configure the QA domain, Mailpit settings and TEST without touching PROD |

## 3. Outcomes

**Goals**
- Every TEST e-mail to the QA domain lands in Mailpit and never goes over SMTP.
- Every other TEST e-mail goes over SMTP to its real recipient, as today.
- Automation reads QA-domain e-mail through Mailpit's HTTP API; PROD and local development deliver as today.

**Success metrics** (names only): e-mails delivered to Mailpit; automated checks reading one; checks left to the owner
for want of a readable e-mail; QA-domain e-mails sent over SMTP and non-QA e-mails sent to Mailpit; Mailpit failures.

**Non-goals**: reading messages in platform code or UI; changing PROD, local or the sandbox; the iCalendar part on
Mailpit copies; the e-mail checks and the QA sign-in (PRD-010); Mailpit hosting, authentication and retention;
removing TEST's SMTP settings.

**Anti-goals**: a QA-domain e-mail leaves over SMTP or a non-QA e-mail goes to Mailpit; PROD routes to Mailpit; a
Mailpit failure fails an action; a credential appears in the repository, logs, an issue or evidence; Mailpit holds
real-person data.

## 4. Solution overview

The shared sender posts an e-mail addressed to the QA domain to Mailpit's HTTP send endpoint; every other e-mail goes
over SMTP as today. The TEST profile enables the routing and reads the QA domain, the Mailpit URL and credentials from
environment values that the TEST deployment sets from GitHub secrets and the owner's value. Mailpit stores QA-domain
messages and relays nothing; TEST keeps its SMTP settings. PROD and local development keep SMTP only.

The QA domain is the domain PRD-010 reserved for QA personas' addresses. PRD-011 supersedes two PRD-010 statements —
reading e-mail content and stories on the e-mailed sign-in code are out of scope; PRD-010's real-e-mail assumption
stands, and its e-mail-domain question is this routing's value. PRD-010 itself is unchanged.

Rejected: every TEST e-mail to Mailpit (the first revision; it cut TEST off from real recipients); reading a real
mailbox; SMTP to the hosted Mailpit (it exposes HTTP); a catch-all mailbox over SMTP; a platform read API or UI;
routing PROD to Mailpit.

## 5. Scope & constraints

**In scope**
1. A Mailpit HTTP delivery path in `ndopify-mail`'s sender, routed by the recipient's domain: the QA domain to Mailpit,
   every other e-mail over SMTP; SMTP stays the default and the only path outside TEST.
2. The TEST profile enables the routing and reads the QA domain, the Mailpit URL, user and password from environment
   values; the TEST deploy sets the three `MAILPIT_*` values on `ndopify-server-test` from GitHub secrets and the QA
   domain from a configured value. The server does not start with the routing on and a value missing.
3. Every QA-domain e-mail takes the Mailpit path — all templates, sender display names, language headers, HTML body and
   attachments — and never goes over SMTP; every other TEST e-mail goes over SMTP as today. The setup is documented
   where the server's mail and TEST environment are described.

**Out of scope**: reading messages in platform code or UI; PROD, local and sandbox routing; the automation and any
sign-in change; Mailpit hosting, credentials at rest and retention; removing TEST's SMTP settings.

**Constraints**
- Routing is on TEST only; PROD, local development and the sandbox never take the Mailpit path.
- An address at the QA domain (its domain part, matched case-insensitively) goes to Mailpit; any other recipient over
  SMTP. No QA-domain message falls back to SMTP; no non-QA message goes to Mailpit.
- Both paths keep today's send semantics: the action completes; a failure is only logged (identifiers, never
  credentials), never fails the action, with no retry.
- `MAILPIT_*` values come from GitHub secrets, are set on the TEST Heroku app only, never in the repository, logs, this
  PRD, an issue or evidence; the QA domain is configured on TEST too (open question #2).
- Mailpit exposes `POST /api/v1/send` to deliver, `GET /api/v1/search` and `GET /api/v1/message/{id}` to read, behind
  basic authentication with the same credentials.
- **Known limitation:** visit e-mails carry an iCalendar part; Mailpit's send API has no calendar field, so a QA-domain
  copy has its HTML body and attachments but no calendar invitation, while SMTP copies keep it. Unit tests cover the
  calendar part; a manual check covers an SMTP recipient.
- One check runs on TEST at a time (PRD-010); automation finds its message by recipient in the shared inbox.
- The repository, its issues and the evidence are public.

## 6. Experience

UI: no. No product screen is added or changed.

### Flows

**On TEST, to the QA domain:** the action commits and triggers an e-mail; the server posts the rendered message to
Mailpit's HTTP API; Mailpit stores it; the action completes as before.

**On TEST, to any other recipient:** unchanged — the message goes over SMTP as today.

**A check reads a TEST e-mail:** the action triggers the message to the QA persona; automation searches the inbox by
recipient, fetches it through Mailpit's HTTP API, extracts the code, link or content and continues; if none arrives in
its wait, it reports the missing e-mail and leaves the criterion unverified by automation.

**Mailpit unreachable or refuses a QA-domain message:** the action completes, the failure is logged, nothing falls back
to SMTP, and the next check sees the missing message. **On PROD or locally:** unchanged, SMTP.

### Screens

N/A: no screen is added or changed.

### Content & language

N/A: messages are the product's French e-mails, unchanged; logs and docs are in English.

## 7. Roles, data & permissions

- **Users:** bir's tester, the product owner and the developer (§2). No new product role.
- **Readers of the Mailpit inbox:** the owner and the automation environment, with the Mailpit credentials; it holds
  QA-domain messages only, TEST-wide and shared.
- **Data:** Mailpit holds messages to QA personas' invented addresses on invented data (PRD-010) — invented names and
  records, codes and links working on TEST only; no real-person data. Non-QA e-mail goes over SMTP as today.
- **Credentials:** `MAILPIT_*` values stay secrets, never in the repository, a log, an issue, evidence or this PRD (open
  question #1); the QA domain is open question #2.
- **Tenancy:** unchanged; each message remains the tenant-resolved e-mail it is today.

## 8. Risks & assumptions

| Risk | Impact | Mitigation |
|---|---|---|
| A QA persona's address is not at the QA domain | Its e-mail leaves over SMTP; automation cannot read it | Persona addresses all use the QA domain (PRD-010); the check reports the missing message |
| A non-QA e-mail reaches Mailpit | Its real recipient never receives it | Routing by exact recipient domain; configuration tests; SMTP stays configured on TEST |
| Routing is enabled on PROD | Real customers' e-mail misrouted | Enabled only by the TEST profile; a test pins PROD on SMTP |
| Mailpit unreachable or slow | QA-domain messages missing; checks cannot read them | Logged; action succeeds; no SMTP fallback; the check reports it; owner verifies reachability (#1) |
| A credential leaks, or the inbox is open without it | Access to QA-domain e-mails and links | Never logged or printed; the server requires the credentials; the owner protects Mailpit |
| Calendar absent from Mailpit visit copies | QA-persona visit e-mails differ from SMTP copies | Accepted TEST-only limitation; unit tests and a manual SMTP-recipient check |

## 9. Decisions & open questions

### Decisions

Made by the product owner on 2026-12-29 (#1–#8, proposed by the product agent) and amended on 2026-12-30: #2, #3, #5,
#6 and #7 revised, #9 and #10 added, keeping SMTP beside Mailpit on TEST; #1, #4 and #8 stand.

| # | Decision | Why | Alternatives rejected |
|---|---|---|---|
| 1 | Platform delivers only; automation reads Mailpit's HTTP API | Reading needs no platform change | A platform read endpoint |
| 2 | Routing on TEST only; PROD, local dev and sandbox stay SMTP-only | Must never reach PROD | Anywhere else |
| 3 | Mailpit captures the QA domain only, never falls back to SMTP; other TEST e-mail goes over SMTP to real recipients | TEST must still e-mail real recipients (owner, 2026-12-30) | All TEST mail to Mailpit; relaying; catch-all |
| 4 | Visit e-mails to the QA domain lose their calendar part on the Mailpit path; SMTP copies keep it | Mailpit's send API has no calendar field | Preserving it on the Mailpit path |
| 5 | PRD-011 stands alone, superseding PRD-010's two statements (reading e-mail content; e-mailed sign-in-code stories); "TEST sends real e-mail" stands and the QA domain is its controlled domain; PRD-010 untouched | Only the readable inbox changes PRD-010's premise | Revising PRD-010 now |
| 6 | Both paths keep today's failure semantics: one attempt, logged only, action not blocked, no retry; no SMTP fallback for QA-domain mail | Same as PROD; fallback would send QA mail to a real mailbox | Failing the request; retrying; fallback |
| 7 | Mailpit path and routing live in `ndopify-mail`'s sender; the TEST profile enables them with the QA domain and keeps TEST's SMTP settings and secrets | One shared sender; TEST needs both | Server-only sender; dropping TEST's SMTP |
| 8 | Owner provides the Mailpit URL and credentials privately to the agent environment, never in the repo or evidence | GitHub secrets are unreadable by agents; open question #1 | Committing values |
| 9 | TEST keeps both transports, routed by recipient domain: QA domain to Mailpit, others over SMTP | Owner, 2026-12-30: TEST must keep reaching real recipients | All TEST mail to Mailpit |
| 10 | QA domain configured on TEST as an environment value, never in the repository | The domain is the owner's setup (PRD-010 open question #2) | Hard-coding a domain; matching every address |

### Open questions

| # | Question | Owner | Blocks design? |
|---|---|---|---|
| 1 | The Mailpit URL, user and password, and how the automation environment receives them | Product owner | No |
| 2 | The QA domain, and how the TEST deployment and the automation environment receive it | Product owner | No |

## 10. Glossary

The canonical terms are in
[`GLOSSARY.md`](https://github.com/wutsi/ndopify-mono/blob/main/GLOSSARY.md). One is missing; Mailpit is the name of
the tool. The approval of this PRD covers the words below.

| Term | Meaning | Avoid | Change |
|---|---|---|---|
| **QA domain** · *Domaine de test* | The e-mail domain reserved for QA personas' addresses. On TEST, e-mail addressed to it goes to Mailpit instead of SMTP. | test domain, dummy domain, QA mailbox | add |

## 11. Handoff to design

N/A: UI: no.

- **Story:** [#964](https://github.com/wutsi/ndopify-mono/issues/964) · PRD-011 · story
  [#965](https://github.com/wutsi/ndopify-mono/issues/965)
- **Module(s):** `ndopify-mail`, `ndopify-server`, `.github/workflows/ndopify-server-main.yml` (TEST deploy), and the
  docs describing the server's mail and TEST environment
- **Prototype directory:** N/A
- **Plans:** story #965 is in Ready with a plan, acceptance criteria and QA written against the previous revision (every
  TEST e-mail to Mailpit, closed inbox, no SMTP on TEST); revise them to this PRD before implementation
- **Sample data:** the QA personas and invented data of PRD-010, at the QA domain
