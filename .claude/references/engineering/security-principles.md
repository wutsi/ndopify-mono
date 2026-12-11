# Security principles

**Audience:** the `developer` agent before and after writing code, the `analyst` agent when the plan touches
authentication, authorization, trust boundaries or personal data, and the `reviewer` agent when reviewing a pull
request. The rule IDs below are the vocabulary reviews cite (`AUTH-3`, not "this looks unsafe").

**Precedence:** the repository's agent instructions (`AGENTS.md`, or `CLAUDE.md` when there is no `AGENTS.md`), the
touched module's instructions and the story's plan win over this document, except where the plan requires a MUST
violation — a plan defect, not an override (§0). This document wins over the agents' generic defaults. When they
disagree, they win and this file is wrong — fix it.

**Portability:** this document is project-agnostic and is meant to be reused by other repositories: it names no
repository, module or framework, and its code samples are illustrative. The placeholders — "the identity resolver",
"the signing key", "the public surface list" — bind to what the repository's agent instructions designate.

## 0. How to read this

Every rule carries an ID and one of three levels, the same as the coding principles:

| Level | Meaning for the developer agent | Meaning for the reviewer |
| --- | --- | --- |
| **MUST** | Do it, or stop and ask. | Blocking finding. |
| **SHOULD** | Do it unless there is a reason not to. | Finding, unless the PR states the reason. |
| **CONSIDER** | Weigh it, decide, move on. | Suggestion at most. |

**Deviation protocol.** You may break a MUST. You may not break it silently. Any deviation goes in the PR description:

```
Deviation: AUTH-3 — the report endpoint is readable by any authenticated member of
the account because the story's acceptance criteria say so (AC-4).
```

A deviation with a real reason is engineering. A deviation without one is a finding.

**Binding.** Before applying these rules, read the repository's agent instructions and the touched module's: they
supply the names and mechanisms this document deliberately omits — which component resolves the caller, which list
enumerates the public surfaces, where secrets come from. If they are silent on a mechanism a rule depends on, the
binding is undecided: ask, do not choose.

**BIND-1 (MUST).** If the repository has no mechanism that a rule depends on, report it — do not invent one as part of
an unrelated story.

**Plan defect.** A plan that requires a MUST violation is a plan defect, not an override: the plan is authoritative
only where it does not contradict a MUST. Raise it — the developer before starting, the reviewer as a finding against
the plan — and never inherit it.

**The governing question.** *Can someone outside the trust boundary get something they were never granted, or keep
access after it was withdrawn?* None of these rules is about aesthetics. If a rule stops serving that question in a
specific case, say so rather than obeying its letter.

---

## 1. Authentication and authorization

> Deny by default; grant by name.

- **AUTH-1 (MUST).** Every endpoint, route, command and job is authenticated by default. A public surface is an
  explicit, enumerated exception in the component the repository designates. Adding a public route is a reviewable act,
  never a side effect of adding a route.
- **AUTH-2 (MUST).** Authorization is enforced on the server, where the data is read or written, from the
  authenticated principal. Never in the client, never from a request field, never by hiding a control: a hidden button
  is not a permission.
- **AUTH-3 (MUST).** The check names the subject and the object: "the caller owns this resource" or "the caller holds
  the role that may act on this kind of resource". "Any authenticated user" is a decision to be stated, not a default.
- **AUTH-4 (MUST).** A caller asking for another party's object gets the repository's not-found answer, not a
  forbidden that confirms the object exists. Information disclosure is a finding like any other.
- **AUTH-5 (MUST).** A role, membership or permission change takes effect on the next request. Cached claims must not
  outlive the grant they encode, or the revocation must be explicit.
- **AUTH-6 (MUST).** A sensitive operation that belongs to a person — signing, deleting one's own data, exporting
  one's own record — is performed by that person. An operator may enable, suspend or audit it; an operator does not
  perform it on the person's behalf.
- **AUTH-7 (SHOULD).** Every new route ships with the tests that call it without credentials and with insufficient
  ones. The refusal is part of the behaviour, so it is part of the test.

### Anti-patterns

```kotlin
// Violates AUTH-2: the server trusts the form.
fun delete(id: Long, isAdmin: Boolean) {
    if (isAdmin) repository.deleteById(id)
}
```

Also: an `if (user.role == ADMIN)` scattered through a domain instead of one access service; an authorization rule
implemented only in the template; a check disabled "for local development" that ships.

### Reviewer checks

- Which line refuses this call when the caller is the wrong one? If that line is in the client, it is absent.
- Is this route on the public list, and is that deliberate and documented?
- Does the refusal leak whether the object exists?
- Does the diff add a new principal, role or permission without the test that proves the refusal?

---

## 2. Trust boundaries

> A claim is data until the boundary verifies it.

- **TRUST-1 (MUST).** Only the service that issues a token or a session holds the key that verifies it. A consumer
  that can read claims without verifying decides nothing from them: it uses them to ask the issuer, which verifies.
- **TRUST-2 (MUST).** A decoded-but-unverified token never authorizes a read or a write. The issuer's refusal ends
  the session at the consumer.
- **TRUST-3 (MUST).** Verification checks signature, algorithm, expiry and issuer/audience as applicable, and rejects
  unsigned tokens and algorithm substitution.
- **TRUST-4 (MUST).** Identity or scope selected by request data — header, path, query or body — counts only on the
  surfaces the repository designates as public. On an authenticated request the verified claim wins, and a conflicting
  request value is refused, never merged or preferred.
- **TRUST-5 (MUST).** Secrets come from the environment or a secret store: never the repository, never an image,
  never a log line, never a URL. A missing required secret stops the application from starting.
- **TRUST-6 (SHOULD).** A webhook or callback endpoint authenticates itself with its own shared secret or signature
  before acting, and tolerates redelivery (see API-6 and OPS-7).

### Anti-patterns

```kotlin
// Violates TRUST-2: the claims are decoded, never verified, and then trusted.
val userId = jwtDecoder.decode(token).subject
service.deleteEverythingOf(userId)
```

Also: a client application that "knows" the user is an admin because the menu says so; an identity or a scope read from
a header on an authenticated request; a token logged while debugging.

### Reviewer checks

- Where is this token verified, by the party that holds the key?
- If the claim is forged, what breaks first?
- Does this path accept an identity or a scope from request data, and why is that surface public?

---

## 3. Tenant isolation

Tenant isolation (`TEN-*`) is its own rule set, `tenancy-principles.md`, read only by a multi-tenant repository that
registers it under the profile's `references`. The section number is kept so that §4 onwards keep their numbers.

---

## 4. Input, output and disclosure

> Validate what comes in, encode for where it goes, reveal only what the caller may know.

- **SEC-1 (MUST).** Validate at the boundary against a stated rule: type, range, length, enumeration, ownership.
  Unknown or extra fields in a contract are refused, not ignored.
- **SEC-2 (MUST).** Encode for the sink: HTML, attribute, URL, SQL/query language, shell, log, e-mail. No query built
  by string concatenation, no unescaped user data in a template, no user data in a shell command.
- **SEC-3 (MUST).** Uploads are checked by content (not only by extension), capped in size, stored outside the served
  root, and served with a safe content type and disposition. A URL is fetched only from an allow-list, or not at all.
- **SEC-4 (MUST).** No personal data, secret, token, full document or raw prompt in logs, error messages, analytics
  or a third-party call that does not need it. The access log the privacy principles require (PRIV-8) is the only
  exception, and it carries identifiers, never content.
- **SEC-5 (MUST).** An error response names its error code and the fix, never the internals: no stack trace, no SQL,
  no provider payload, no file path.
- **SEC-6 (SHOULD).** Outbound calls are allow-listed by destination and bounded (see the operations principles);
  a user-supplied destination is a server-side request forgery waiting to happen.
- **SEC-7 (SHOULD).** A dependency or base-image update gets the same review as code; a scanner finding is fixed or
  waived with a reason and a date, never ignored silently.

### Reviewer checks

- What is the stated rule for each new input, and where is it enforced?
- Which sink does this user data end in, and is it encoded for that sink?
- Does any new log line, error or third-party payload carry data it does not need?
- Does this diff introduce a fetch of a user-supplied URL or a shell call with user data?

---

## 5. When the principles collide

| Conflict | Resolution |
| --- | --- |
| Security vs KISS | **Security wins.** The extra check is the requirement, not accidental complexity. |
| Security vs YAGNI | **Security wins.** A control the data's classification requires is not speculative. |
| Security vs DRY | **Security wins.** Two identical checks in different trust boundaries are not the same knowledge. |
| Security vs UX | **Neither trades the control for a click.** Prefer the flow that does not need the data; if the data is needed, ask for it properly. |
| This document vs another rule set | **The stricter rule wins.** A genuine tie stops and asks; nothing in another rule set licenses weakening a rule here. |
| Any rule vs a module boundary | **The boundary wins.** Isolation, authentication and signing are architecture, not style. |

When a case is genuinely not covered here, stop and ask the human rather than picking a side silently.

---

## 6. Definition of done

Copy into the PR body when the story touches a trust boundary.

- [ ] Every new surface is authenticated by default and public only on purpose (AUTH-1)
- [ ] Each new read and write states who may perform it and enforces it on the server (AUTH-2, AUTH-3)
- [ ] Refusals do not disclose existence (AUTH-4); a new role or permission has its refusal test (AUTH-7)
- [ ] No consumer acts on an unverified token or on request-supplied identity (TRUST-1, TRUST-2, TRUST-4)
- [ ] Required secrets come from the environment and are absent from the diff (TRUST-5)
- [ ] Inputs are validated, outputs encoded, uploads capped (SEC-1, SEC-2, SEC-3)
- [ ] No personal data or secret added to a log, an error or a third-party call (SEC-4, SEC-5)
- [ ] A `Deviation:` line for every MUST that was not followed

---

## 7. Reviewer protocol

- **Cite the rule, not your instinct.** "AUTH-3: this write never checks that the caller owns the row" is reviewable.
  "This feels unsafe" is not.
- **Blocking** is a MUST, or a rule whose violation cannot be reverted cheaply. **Finding** is a SHOULD without a
  stated reason. **Suggestion** is a CONSIDER. Nothing else blocks.
- **Judge the path, not the diff.** Follow the request, job or callback from entry to storage; a control that exists
  somewhere else in the codebase does not protect this path.
- **Do not accept "the UI does not show it".** The rule is about what the server allows, and the next client is not
  this UI.
