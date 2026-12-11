# API and data principles

**Audience:** the `developer` agent before and after writing code, the `analyst` agent when the plan changes a
contract or the schema, and the `reviewer` agent when reviewing a pull request. The rule IDs below are the vocabulary
reviews cite (`API-3`, not "this might break a consumer").

**Precedence:** the repository's agent instructions (`AGENTS.md`, or `CLAUDE.md` when there is no `AGENTS.md`), the
touched module's instructions and the story's plan win over this document, except where the plan requires a MUST
violation — a plan defect, not an override (§0). This document wins over the agents' generic defaults. When they
disagree, they win and this file is wrong — fix it.

**Portability:** this document is project-agnostic: it names no repository, module or framework, and its code samples
are illustrative. The placeholders — "the shared contract module", "the migration tool", "the repository's release
step" — bind to what the repository's agent instructions designate.

## 0. How to read this

Every rule carries an ID and one of three levels, the same as the coding principles:

| Level | Meaning for the developer agent | Meaning for the reviewer |
| --- | --- | --- |
| **MUST** | Do it, or stop and ask. | Blocking finding. |
| **SHOULD** | Do it unless there is a reason not to. | Finding, unless the PR states the reason. |
| **CONSIDER** | Weigh it, decide, move on. | Suggestion at most. |

**Deviation protocol.** You may break a MUST. You may not break it silently. Any deviation goes in the PR description:

```
Deviation: API-3 — the field is renamed now because the only consumer is released in
the same deployment (module Y, version 2.4.0); no deprecation window is needed.
```

A deviation with a real reason is engineering. A deviation without one is a finding.

**Binding.** Before applying these rules, read the repository's agent instructions and the touched module's: they name
the shared contract module, the migration tool, the release step and the compatibility rules. If they are silent on a
mechanism a rule depends on, the binding is undecided: ask, do not choose.

**BIND-1 (MUST).** If the repository has no mechanism that a rule depends on, report it — do not invent one as part of
an unrelated story.

**Plan defect.** A plan that requires a MUST violation is a plan defect, not an override. Raise it — the developer
before starting, the reviewer as a finding against the plan — and never inherit it.

**The governing question.** *Can a client that has not been redeployed, and a database already in production, survive
this change?* If a rule stops serving that question in a specific case, say so rather than obeying its letter.

---

## 1. Contracts

> A contract is what someone else already depends on, whether or not you documented it.

- **API-1 (MUST).** The contract is the shared type plus its documented behaviour: status codes, error codes,
  ordering, nullability, units, time zone. Behaviour that is not in the contract is not promised; behaviour that is
  cannot change silently.
- **API-2 (MUST).** Wire types are not persistence types. Never expose an entity, an ORM proxy, a lazy association or
  a column name: the moment storage is the contract, every migration becomes an API change and every API change a
  migration.
- **API-3 (MUST).** Changes are additive by default: a new optional field, a new endpoint, a new enumeration value
  consumers must tolerate. Removing, renaming, retyping, narrowing or tightening is a breaking change with a stated
  path — version, parallel field, deprecation window — and the consumer's migration is part of the plan.
- **API-4 (MUST).** Error codes are part of the contract: stable identifiers, one meaning each, checked in the order
  the boundary documents, and documented where the contract is. A human-readable message may change; the code may not.
- **API-5 (MUST).** A shared contract change reaches its consumers deliberately. Built from source, it ships in the
  same change as the consumers that use it, and stays compatible with whichever side deploys first when they deploy
  separately (API-3). Released, it is bumped, released, then deployed, never consumed as an unpublished snapshot. Never
  route around the shared module by copying the type or vendoring it.
- **API-6 (MUST).** An operation that can be retried is idempotent: a creation carries a client-supplied key, a money
  movement and a state change are guarded by a transition, a webhook redelivery produces the same state, not a second
  effect.
- **API-7 (SHOULD).** Collections are paginated and bounded by default. Filters and sorts are part of the contract,
  not an accident of the current query.
- **API-8 (SHOULD).** The consumer's view is tested: a contract test, a generated example, or the consumer's own test
  against the published artifact. The API documentation changes in the same pull request as the behaviour.
- **API-9 (SHOULD).** An external payload is mapped at the edge into the repository's own model. A vendor's field
  names, enums and quirks stop at the adapter; they never reach the contract.

### Anti-patterns

```kotlin
// Violates API-2: the response is the table.
fun get(id: Long): OrderEntity = repository.findById(id)
```

Also: removing an enum value "because nothing uses it" while an old consumer still sends it; a nullable field that
becomes non-nullable without a default; an error code whose meaning changes between endpoints; a contract type with
`@JsonIgnore` on the field that made it correct.

### Reviewer checks

- Name the consumers of this type. Does the change keep each of them working without redeploying?
- Is any storage detail visible in the payload — id type, column name, lazy association, database default?
- What does a retry of this request do? Where is the deduplication?
- Did the error code change, or its meaning, or its order of checks?
- Does a shared-module change stay compatible with consumers deploying on either side of it — or, if it is released, was
  it released before this PR, never consumed as an unpublished version?

---

## 2. Schema and migrations

> Production data cannot be `git checkout`-ed.

- **DATA-1 (MUST).** Schema changes are versioned migration files, applied in order and reviewed as code. No manual
  DDL in any environment, no ORM auto-update, no "the migration runs on boot" surprise.
- **DATA-2 (MUST).** An applied migration is immutable. A mistake is fixed by a new forward migration; editing history
  works locally and lies everywhere else.
- **DATA-3 (MUST).** A migration is compatible with the code running on either side of the deployment: expand (add,
  nullable, backfill) first, deploy the code that uses it, contract (constrain, drop, rename) in a later release. One
  migration never breaks the previous release.
- **DATA-4 (MUST).** A tenant-scoped table carries its tenant key from its first migration, together with the indexes
  its queries need. Adding isolation later means rewriting every row and every query.
- **DATA-5 (MUST).** A new constraint arrives only when the existing rows satisfy it: the backfill ships in the same
  or an earlier migration, in bounded batches, and the constraint is added after the data, not before it.
- **DATA-6 (MUST).** Destructive or locking work — drop, retype, large backfill, index build on a hot table — is its
  own story with a measured plan and explicit approval. It never travels inside a feature migration.
- **DATA-7 (SHOULD).** The migration runs against an empty database and against a populated one before the pull
  request merges, and its estimate on production-sized data is in the PR when it touches every row.
- **DATA-8 (SHOULD).** Seed and reference data are versioned data, not a hand-run script: the repository designates
  where they live, and the same set reaches every environment.
- **DATA-9 (SHOULD).** Every write loop is bounded and batched. A query that must scan is indexed or paginated, and
  its plan is stated in the PR.

### Anti-patterns

```sql
-- Violates DATA-3 and DATA-5: a deploy-time rewrite of every row, and a
-- constraint that fails on the first NULL the backfill has not fixed yet.
ALTER TABLE orders RENAME COLUMN total TO amount;
ALTER TABLE orders ALTER COLUMN amount SET NOT NULL;
```

Also: a migration whose name or order proves it ran after a code deploy instead of before; a backfill that locks the
table for minutes with no batching; a "temporary" column that stays for a year.

### Reviewer checks

- Which release of the code is running while this migration executes, and does it still work?
- Does this migration run on production-sized data inside the deployment window? What is the estimate?
- Is the new constraint true for every existing row, and where is that proven?
- Is the destructive step separate from the feature, and approved?
- Would rolling the deploy back break the schema?

---

## 3. When the principles collide

| Conflict | Resolution |
| --- | --- |
| API compatibility vs YAGNI | **Compatibility wins when a consumer exists.** A deprecation window is today's requirement, not speculation. |
| DATA safety vs speed | **Safety wins.** The deploy order is the plan; a migration does not get simpler because the story is urgent. |
| API-2 vs KISS | **The separate wire type wins.** Sharing the entity is the complexity, not the mapping. |
| DATA-6 vs SOC | **One concern per change.** A destructive migration is its own story, even when it shares a domain. |
| Contract clarity vs DRY | **One meaning per type.** A field reused for two purposes is a contract defect, not a reuse. |
| This document vs another rule set | **The stricter rule wins.** A genuine tie stops and asks; nothing in another rule set licenses weakening a rule here. |
| Any rule vs a module boundary | **The boundary wins.** Contracts and shared modules are architecture, not style. |

When a case is genuinely not covered here, stop and ask the human rather than picking a side silently.

---

## 4. Definition of done

Copy into the PR body when the story touches a contract or the schema.

- [ ] Every changed contract field is either additive or has a stated migration path (API-3)
- [ ] Wire types are separate from storage, with no entity or column name exposed (API-2)
- [ ] Error codes keep their identifiers, meanings and check order (API-4)
- [ ] A shared contract change is compatible with consumers deploying on either side of it, or released before them (API-5)
- [ ] Every retryable operation has an idempotency key or a guarded transition (API-6)
- [ ] Collections are paginated; filters and sorts are contract (API-7)
- [ ] The API documentation changed in the same PR (API-8)
- [ ] Migrations are new files, forward-only, and compatible with the previous release (DATA-1, DATA-2, DATA-3)
- [ ] Every tenant-scoped table carries its tenant key and indexes from the start (DATA-4)
- [ ] Constraints arrive after the backfill, in bounded batches (DATA-5)
- [ ] Destructive or locking work is separate and approved (DATA-6)
- [ ] The migration was run on an empty and a populated database (DATA-7)
- [ ] A `Deviation:` line for every MUST that was not followed

---

## 5. Reviewer protocol

- **Cite the rule, not your preference.** "API-3: this removes `status` from the response and no consumer was
  migrated" is reviewable. "I'd keep it for compatibility" is not.
- **Blocking** is a MUST, or a rule whose violation cannot be reverted cheaply. **Finding** is a SHOULD without a
  stated reason. **Suggestion** is a CONSIDER. Nothing else blocks.
- **Trace one consumer.** A contract change is understood through a caller that is not in this diff; say which one
  you traced.
- **Read the migration as an operator.** Name the deploy order, the lock, the row count and the rollback before you
  accept it.
