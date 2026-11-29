# Operations principles

**Audience:** the `developer` agent before and after writing code that calls, schedules or deploys something, the
`analyst` agent when the plan adds an integration or a background job, and the `reviewer` agent when reviewing a pull
request. The rule IDs below are the vocabulary reviews cite (`OPS-1`, not "this could hang").

**Precedence:** the repository's agent instructions (`AGENTS.md`, or `CLAUDE.md` when there is no `AGENTS.md`), the
touched module's instructions and the story's plan win over this document, except where the plan requires a MUST
violation — a plan defect, not an override (§0). This document wins over the agents' generic defaults. When they
disagree, they win and this file is wrong — fix it.

**Portability:** this document is project-agnostic: it names no repository, module or framework, and its code samples
are illustrative. The placeholders — "the verification command", "the deployment workflow", "the health check" — bind
to what the repository's agent instructions and project profile designate.

## 0. How to read this

Every rule carries an ID and one of three levels, the same as the coding principles:

| Level | Meaning for the developer agent | Meaning for the reviewer |
| --- | --- | --- |
| **MUST** | Do it, or stop and ask. | Blocking finding. |
| **SHOULD** | Do it unless there is a reason not to. | Finding, unless the PR states the reason. |
| **CONSIDER** | Weigh it, decide, move on. | Suggestion at most. |

**Deviation protocol.** You may break a MUST. You may not break it silently. Any deviation goes in the PR description:

```
Deviation: OPS-6 — the first run back-fills every row in one batch because the table
holds 40 rows today; the batched version ships with story #312.
```

A deviation with a real reason is engineering. A deviation without one is a finding.

**Binding.** Before applying these rules, read the repository's agent instructions and the project profile: they name
the deployment workflow, the health endpoint, the configuration source and the verification command. If they are silent
on a mechanism a rule depends on, the binding is undecided: ask, do not choose.

**BIND-1 (MUST).** If the repository has no mechanism that a rule depends on, report it — do not invent one as part of
an unrelated story.

**Plan defect.** A plan that requires a MUST violation is a plan defect, not an override. Raise it — the developer
before starting, the reviewer as a finding against the plan — and never inherit it.

**The governing question.** *When a dependency fails at 3 a.m., what does the customer see, and who finds out before
they complain?* If a rule stops serving that question in a specific case, say so rather than obeying its letter.

---

## 1. Every external call is bounded

> An unbounded call is an outage waiting for its dependency to have a bad day.

- **OPS-1 (MUST).** Every network call has a connect timeout and a read timeout, explicitly set. A request path makes
  no call without one; the library's default is not a decision.
- **OPS-2 (MUST).** Retry only what is safe to retry — an idempotent read or a write with a deduplication key — with
  exponential backoff and jitter, a capped number of attempts, and a total budget below the caller's own timeout.
- **OPS-3 (MUST).** Concurrency to a dependency is bounded — a pool, a semaphore, a queue with a maximum — so the
  application sheds load instead of exhausting threads, connections or memory.
- **OPS-4 (MUST).** An optional integration degrades its own feature, never the application. Startup and health checks
  do not depend on it, and its unavailability has a defined, user-visible fallback.
- **OPS-5 (SHOULD).** A required dependency missing at startup fails fast with a message that names it, rather than
  starting in a half-working state.
- **OPS-6 (SHOULD).** A call that can be slow has a stated budget in the plan (what the user waits for, what happens
  after) and, where the flow allows, moves off the request path.

### Anti-patterns

```kotlin
// Violates OPS-1, OPS-2 and OPS-3: a default timeout, a blind retry of a write,
// and one thread per call.
repeat(5) { client.postWithoutTimeout(payload) }
```

Also: a health check that calls a slow provider; a retry loop that multiplies with the caller's retry; a thread pool
whose queue is unbounded; a "temporary" bypass of the timeout that stays.

### Reviewer checks

- Which timeout applies to this call, and is it set here?
- Is this operation safe to retry, and what stops a duplicated effect?
- What bounds the concurrency of this path, and what happens when the bound is hit?
- Is this dependency optional? What does the user see when it is down?

---

## 2. Background work

> A job has a cadence, a batch, an owner and a failure mode.

- **OPS-7 (MUST).** Every job, consumer and webhook handler is idempotent and resumable: running it twice produces
  the same state; a crash mid-batch leaves the work recoverable.
- **OPS-8 (MUST).** Delivery is at-least-once; consumers deduplicate. An event carries identifiers and scope, never a
  serialized entity, so the consumer reads the current state rather than a stale copy.
- **OPS-9 (MUST).** Work is processed in bounded batches with a fair share per tenant, account or customer. No
  unbounded scan, no "load everything and filter in memory", no job that starves tenant B while it drains tenant A.
- **OPS-10 (MUST).** A scheduled job has an owner, a cadence, a failure alert and a documented catch-up. A job that
  stopped silently is an incident, not a backlog.
- **OPS-11 (MUST).** Long work leaves the request path: the request acknowledges, the work reports its outcome
  through a status, a notification or an event.
- **OPS-12 (SHOULD).** Work that must not happen twice — money, signature, publication — is guarded by a state
  transition or a unique key, not by timing or by hope.
- **OPS-13 (SHOULD).** A job that changes data is safe to run while the application is deploying: it checks the
  version it expects, or it is paused for the window.

### Anti-patterns

```kotlin
// Violates OPS-9 and OPS-11: every row, in one request, for every tenant.
fun resendAll() = repository.findAll().forEach { mailer.send(it) }
```

Also: a consumer that trusts the message order; a job whose only alert is "it usually runs"; a webhook that does its
work before acknowledging, so the provider retries it.

### Reviewer checks

- Run this twice: what changes the second time?
- What is the batch size, and what happens to tenant 10,000?
- Who is told when this job fails, and how do they catch up?
- Does this event carry an entity, or ids and scope?

---

## 3. Observability

> If it failed and nobody saw it, it is still failing.

- **OPS-14 (MUST).** Logs are structured, one event per line, with a correlation identifier, the scope (tenant,
  account, job) and the outcome. No personal data, secret or document content (see SEC-4); the access log PRIV-8
  requires is the exception, and it carries identifiers, never content.
- **OPS-15 (MUST).** Each critical path has the four signals: request rate, error rate, duration and saturation. A
  dependency failure shows up as errors, not only as slower responses.
- **OPS-16 (MUST).** Health checks distinguish liveness from readiness and do not synchronously call a slow optional
  dependency. A health check that lies is worse than none.
- **OPS-17 (SHOULD).** Alerts are actionable: a named owner, a first diagnostic step, and no alert that fires
  routinely enough to be ignored.
- **OPS-18 (SHOULD).** A new failure mode gets its log line or metric in the same PR as the code that can fail.

### Reviewer checks

- If this path fails in production, which log line or metric tells me, and does it name the object?
- Does the log line carry something it should not?
- Does the health check still answer when the dependency is down, and does it answer honestly?

---

## 4. Configuration and change safety

> A deploy is a planned event; a rollback is part of the plan.

- **OPS-19 (MUST).** Configuration is external and per environment, with a documented default, or an explicit
  required-and-fail-fast designation, for every key. A setting that must never be on in production defaults to off
  and requires an explicit enablement.
- **OPS-20 (MUST).** The deploy order respects the data migrations (see the API and data principles). When a change is
  irreversible, the PR states the rollback or the forward fix.
- **OPS-21 (MUST).** An operational or administrative surface is off in production unless deliberately enabled, and
  requires the repository's administrative authorization when on.
- **OPS-22 (MUST).** A feature switch or compatibility shim is removed when its rollout ends. A flag without a removal
  condition is debt with a deadline nobody wrote.
- **OPS-23 (SHOULD).** The capacity is stated: expected volume, memory per unit of work, and the point at which the
  design breaks. If the answer is "it should be fine", the story is not done.

### Anti-patterns

```yaml
# Violates OPS-19: a production-unsafe default and no way to tell it is on.
features:
  bypass_verification: true
```

Also: an admin route enabled "temporarily" since last year; an environment variable read with an empty fallback; a
memory-hungry image pipeline sized against a developer laptop.

### Reviewer checks

- Which environments read this setting, and what happens when it is absent?
- Can this change be rolled back? If not, where is the forward fix?
- Is this switch removed by a story that exists, or by an intention?
- What is the expected volume, and what happens at ten times it?

---

## 5. When the principles collide

| Conflict | Resolution |
| --- | --- |
| OPS vs KISS | **The timeout, the bound and the alert are not accidental complexity.** They are the feature's operating cost. |
| OPS vs YAGNI | **Observability and bounds for a shipped path are today's requirement**, not speculation. |
| OPS vs speed | **Ship the bounded version or do not ship.** An unbounded path is not a shortcut; it is a deferred incident. |
| OPS vs DRY | **One policy per dependency.** Two retry policies for the same provider is a defect, not reuse. |
| OPS-4 vs UX | **Degrade, do not fail.** A missing optional feature is a message; a missing database is a stop. |
| This document vs another rule set | **The stricter rule wins.** A genuine tie stops and asks; nothing in another rule set licenses weakening a rule here. |
| Any rule vs a module boundary | **The boundary wins.** |

When a case is genuinely not covered here, stop and ask the human rather than picking a side silently.

---

## 6. Definition of done

Copy into the PR body when the story calls a provider, schedules work or changes deployment.

- [ ] Every network call has explicit timeouts (OPS-1)
- [ ] Retries are safe, bounded, jittered and inside the caller's budget (OPS-2)
- [ ] Concurrency to each dependency is bounded (OPS-3)
- [ ] Optional integrations degrade without taking the app down (OPS-4)
- [ ] Jobs, consumers and webhooks are idempotent, batched and fair (OPS-7, OPS-8, OPS-9)
- [ ] Every job has an owner, an alert and a catch-up (OPS-10)
- [ ] Long work is off the request path (OPS-11)
- [ ] Logs are structured and free of personal data beyond the audit identifiers PRIV-8 requires (OPS-14)
- [ ] The four signals exist for the new path (OPS-15)
- [ ] Health checks stay honest (OPS-16)
- [ ] Configuration has safe defaults and production defaults off (OPS-19)
- [ ] Deploy order and rollback are stated (OPS-20)
- [ ] Operational surfaces are off in production (OPS-21)
- [ ] No switch ships without a removal condition (OPS-22)
- [ ] A `Deviation:` line for every MUST that was not followed

---

## 7. Reviewer protocol

- **Cite the rule, not the worry.** "OPS-1: this client is built without a read timeout" is reviewable. "This could
  hang" is not.
- **Blocking** is a MUST, or a rule whose violation cannot be reverted cheaply. **Finding** is a SHOULD without a
  stated reason. **Suggestion** is a CONSIDER. Nothing else blocks.
- **Read the failure, not the happy path.** Name the dependency, the failure mode, the user-visible effect and the
  signal.
- **Do not accept an untested operational surface.** A route, a job or a flag that ships enabled and unobserved is a
  finding even when the code is correct.
