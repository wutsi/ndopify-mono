# Privacy and data-protection principles

**Audience:** the `developer` agent before and after writing code that stores, reads, sends or deletes personal data,
the `analyst` agent when the story adds a data category or a recipient, the `designer` agent when a prototype shows
personal data, and the `reviewer` agent when reviewing a pull request. The rule IDs below are the vocabulary reviews
cite (`PRIV-4`, not "this feels intrusive").

**Precedence:** the repository's agent instructions (`AGENTS.md`, or `CLAUDE.md` when there is no `AGENTS.md`), the
touched module's instructions and the story's plan win over this document, except where the plan requires a MUST
violation — a plan defect, not an override (§0). This document wins over the agents' generic defaults, and the law
of the jurisdiction the product serves wins over both. When they disagree, they win and this file is wrong — fix it.

**Portability:** this document is project-agnostic: it names no repository, module or framework, and its code samples
are illustrative. The placeholders — "the data classification", "the retention policy", "the provider register" —
bind to what the repository's agent instructions designate.

## 0. How to read this

Every rule carries an ID and one of three levels, the same as the coding principles:

| Level | Meaning for the developer agent | Meaning for the reviewer |
| --- | --- | --- |
| **MUST** | Do it, or stop and ask. | Blocking finding. |
| **SHOULD** | Do it unless there is a reason not to. | Finding, unless the PR states the reason. |
| **CONSIDER** | Weigh it, decide, move on. | Suggestion at most. |

**Deviation protocol.** You may break a MUST. You may not break it silently. Any deviation goes in the PR
description, and a deviation from the law is not the PR's to grant:

```
Deviation: PRIV-12 — the provider keeps the text prompt for 30 days; the product does
not send identity documents to it, only the extracted address fields (see PRIV-15).
```

A deviation with a real reason is engineering. A deviation without one is a finding.

**Binding.** Before applying these rules, read the repository's agent instructions and the touched module's: they name
the data classification, the retention policy and the provider register. If they are silent on a mechanism a rule
depends on, the binding is undecided: ask, do not choose.

**BIND-1 (MUST).** If the repository has no mechanism that a rule depends on, report it — do not invent one as part of
an unrelated story.

**Plan defect.** A plan that requires a MUST violation is a plan defect, not an override. Raise it — the developer
before starting, the reviewer as a finding against the plan — and never inherit it.

**The governing question.** *Whose data is this, would they agree to where it just went, and does it still need to
exist?* If a rule stops serving that question in a specific case, say so rather than obeying its letter.

---

## 1. Purpose, minimisation and retention

> Every field is a liability with a purpose, and a date after which it is only a liability.

- **PRIV-1 (MUST).** Every personal field has a stated purpose and the feature that needs it. A field without a
  purpose is removed, not kept "in case".
- **PRIV-2 (MUST).** Collect and store the minimum: no optional field that is always empty, no copy into a second
  store for convenience, no full document where a derived value serves.
- **PRIV-3 (MUST).** Each category has a retention rule — document, record, event, log, backup — enforced by a job or
  a time-to-live, not by intention.
- **PRIV-4 (MUST).** Sensitive categories (identity documents, financial data, health, biometrics, precise location)
  are marked as such in the model and the plan, and they follow the stricter rules of §2.
- **PRIV-5 (SHOULD).** A new field or a new recipient changes the data classification in the same PR. A classification
  that lags the code is a finding.

### Anti-patterns

```kotlin
// Violates PRIV-1 and PRIV-2: a field with no feature, kept because it might help.
data class Person(val fullName: String, val birthDate: LocalDate?, val notes: String?)
```

Also: a scanned document kept after its data was extracted; a "temporary" export used once and forgotten; a copy of
production data in a test fixture.

### Reviewer checks

- Which feature reads this field? If none, why is it in the diff?
- Can a derived value replace the raw document here?
- What is the retention rule, and what enforces it?
- Which store now holds a second copy of this data?

---

## 2. Sensitive data and access

> Access follows the subject, not the operator's convenience.

- **PRIV-6 (MUST).** A person's data is reachable by that person and by the role the repository designates for it.
  There is no operator "view as" that bypasses the access check, and no shared account that reaches everyone's data.
- **PRIV-7 (MUST).** A sensitive document or image is served through a short-lived, scoped, authenticated URL. Never a
  permanent public link, never an unauthenticated proxy, never a predictable path that only looks private.
- **PRIV-8 (MUST).** Access to sensitive data is logged with who, what, when and why — never the content — and that
  log is retained as long as the repository or the law requires.
- **PRIV-9 (MUST).** A sensitive action belongs to its subject: deletion, export, signature. An operator may enable,
  suspend, audit; an operator does not perform the action on the subject's behalf.
- **PRIV-10 (SHOULD).** Sensitive data at rest is encrypted or stored encrypted by the provider, and backups follow
  the same access rules as the live store.

### Anti-patterns

```kotlin
// Violates PRIV-7 and PRIV-8: a guessable, permanent, unauthenticated document URL,
// opened with no trace.
return "/files/identity/$caseId/front.jpg"
```

Also: an admin page that lists every case's documents; a download URL with no expiry; a support tool that reads the
document instead of the extracted fields.

### Reviewer checks

- Who may read this, and where is that check?
- Is the URL short-lived, scoped and authenticated?
- Would the subject be surprised by who can see this?
- Does the access leave a trace without copying the content?

---

## 3. Third parties and models

> A provider is a recipient, and a recipient is a data-protection decision.

- **PRIV-11 (MUST).** A third-party call carries only what it needs: derived values over raw documents where
  possible, the minimum prompt, no identifier that the task does not require.
- **PRIV-12 (MUST).** The vendor's retention, training and sub-processor terms are a recorded decision in the
  repository's provider register. A provider that keeps data longer than the purpose is not used for that purpose.
- **PRIV-13 (MUST).** Personal data never reaches a log, an error tracker, an analytics event, an e-mail subject or a
  push title. The access log PRIV-8 requires is the single exception: it names who and what, never the content.
- **PRIV-14 (MUST).** A call to a model service is a recipient like any other: the prompt, the data and the output
  are classified, the model's output is untrusted input, and a human decision the product depends on is not delegated
  to the model silently.
- **PRIV-15 (SHOULD).** The register names each recipient, its purpose, the categories it receives and the country of
  processing. A new recipient is a PR change, not a support ticket.

### Anti-patterns

```kotlin
// Violates PRIV-11, PRIV-13 and PRIV-14: the raw document, an identifier, and the
// result used as the final decision.
val answer = model.ask("Who is ${person.email}? Here is the ID: $documentBase64")
```

Also: an analytics SDK added for a dashboard; a prompt containing every field of the record "for context"; a model
output written to the database with no validation.

### Reviewer checks

- Which recipient receives this, and what is the minimum it needs?
- Does the register cover this call and these categories?
- Does the prompt or the payload carry an identifier the task does not need?
- Is the model's output treated as untrusted input?

---

## 4. Rights and lifecycle

> Access, rectification, export and deletion are features, not favours.

- **PRIV-16 (MUST).** Each right the product owes its users — access, rectification, export, deletion — has a route,
  an authorization rule and a test. It is not an operator's manual query.
- **PRIV-17 (MUST).** Deletion removes or anonymises the data across every store it reached — database, files, search
  index, caches, derived copies — and states what it cannot remove, such as backups under a retention policy.
- **PRIV-18 (MUST).** The legal basis (consent or other) is recorded with its version, timestamp and source. A new
  purpose re-asks; a reuse of an old consent for a different purpose is a finding.
- **PRIV-19 (MUST).** Production personal data is never copied into tests, a development database or a prototype.
  Fixtures are synthetic.
- **PRIV-20 (SHOULD).** A person can see what the product holds about them without contacting support, and correct
  what is wrong.
- **PRIV-21 (SHOULD).** An export is complete and machine-readable, and it is itself protected like the data it
  contains.

### Reviewer checks

- Which route exercises this right, and who may call it?
- When this row is deleted, which stores still hold it?
- Is this consent recorded with its version and purpose?
- Does any fixture or seed in this diff contain a real person?

---

## 5. Transparency and truth

> The policy describes the code; the code does not get to outrun the policy.

- **PRIV-22 (MUST).** The user-visible privacy text matches what the code does: categories, purposes, recipients,
  retention. A new recipient or purpose ships its text change in the same PR.
- **PRIV-23 (MUST).** No invented certification, guarantee, figure or partner appears in legal, marketing or security
  text. A claim is either implemented or removed.
- **PRIV-24 (SHOULD).** The text is in the product's language, at the reading level of its users, and names a contact
  for the right it describes.
- **PRIV-25 (SHOULD).** A breach has a written path: who detects, who decides, who notifies, within which deadline.
  The path exists before it is needed.

### Reviewer checks

- Does the policy text still describe this code after the change?
- Is every claim on this page backed by the code or an approval?
- Is there a named contact for the right this page describes?

---

## 6. When the principles collide

| Conflict | Resolution |
| --- | --- |
| Privacy vs observability | **Privacy wins.** Log the event, never the content; a metric is not a licence to log a payload. |
| Privacy vs UX speed | **Privacy wins.** Do not collect a field to avoid designing a step; do not hide a purpose to avoid a sentence. |
| Privacy vs DRY | **A copy is not reuse.** A second store of personal data has its own purpose, retention and deletion. |
| Privacy vs YAGNI | **A retention job for data you already hold is not scope creep.** |
| Privacy vs marketing | **Truth wins.** An unverified claim is a finding, not a tone. |
| Privacy vs security | **Neither weakens the other.** Access control and data minimisation are the same requirement seen from two sides. |
| This document vs another rule set | **The stricter rule wins.** A genuine tie stops and asks; nothing in another rule set licenses weakening a rule here. |
| Legal requirement vs product | **The law wins.** Escalate; a PR does not grant a deviation from it. |

When a case is genuinely not covered here, stop and ask the human rather than picking a side silently.

---

## 7. Definition of done

Copy into the PR body when the story touches personal or sensitive data.

- [ ] Every new field has a purpose, a feature and a retention rule (PRIV-1, PRIV-3)
- [ ] No raw document or second copy where a derived value serves (PRIV-2)
- [ ] Sensitive categories are marked, and the plan says so (PRIV-4)
- [ ] Access follows the subject, with no operator bypass (PRIV-6, PRIV-9)
- [ ] Sensitive documents are served through short-lived, scoped, authenticated URLs (PRIV-7)
- [ ] Access is logged without the content (PRIV-8)
- [ ] Every recipient receives the minimum, and is in the register (PRIV-11, PRIV-15)
- [ ] Model input and output are classified; the output is untrusted (PRIV-14)
- [ ] No personal data in a log, an error, an analytics event or an e-mail subject beyond the access log PRIV-8 requires (PRIV-13)
- [ ] The rights this change affects have a route and a test (PRIV-16)
- [ ] Deletion covers every store this change writes to (PRIV-17)
- [ ] Consent or legal basis is recorded with version and purpose (PRIV-18)
- [ ] Fixtures are synthetic (PRIV-19)
- [ ] The user-visible text changed with the behaviour (PRIV-22)
- [ ] A `Deviation:` line for every MUST that was not followed

---

## 8. Reviewer protocol

- **Cite the rule, not your discomfort.** "PRIV-7: this document URL never expires and needs no session" is
  reviewable. "This feels wrong" is not.
- **Blocking** is a MUST, or a rule whose violation cannot be reverted cheaply. **Finding** is a SHOULD without a
  stated reason. **Suggestion** is a CONSIDER. Nothing else blocks.
- **Follow the data, not the diff.** Name the field or document, the stores it reaches, the recipients it meets and
  the rule that removes it.
- **Do not accept "it is only for support".** The operator's convenience is not a purpose, and an unfiltered view is
  a breach with a friendly name.
