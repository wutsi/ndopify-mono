# Tenancy principles

**Audience:** the `developer` agent before and after writing code, the `analyst` agent when the plan touches
tenant-scoped data, jobs or surfaces, and the `reviewer` agent when reviewing a pull request. The rule IDs below are
the vocabulary reviews cite (`TEN-2`, not "this looks unsafe").

**Applies to:** a multi-tenant system — one deployment serving several isolated customers, organizations or
workspaces. A repository opts in by registering this file under the profile's `references`; a single-tenant one does
not register it, and nobody reads it.

**Precedence:** the repository's agent instructions (`AGENTS.md`, or `CLAUDE.md` when there is no `AGENTS.md`), the
touched module's instructions and the story's plan win over this document, except where the plan requires a MUST
violation — a plan defect, not an override. This document wins over the agents' generic defaults. When they disagree,
they win and this file is wrong — fix it.

**Portability:** this document is project-agnostic: it names no repository, module or framework, and its code samples
are illustrative. The placeholders — "the isolation mechanism", "the tenant context", "the public surface list" — bind
to what the repository's agent instructions designate.

## 0. How to read this

The levels (**MUST**, **SHOULD**, **CONSIDER**), the deviation protocol (a `Deviation:` line in the PR for every MUST
not followed) and the binding rule (BIND-1: a missing mechanism is reported, never invented) are the security
principles' §0, and hold here unchanged.

---

## 1. Isolation

> Isolation is the storage layer's job; a hand-written predicate is a second, drifting copy of it.

- **TEN-1 (MUST).** Isolation is enforced by the mechanism the repository designates — applied to every tenant-scoped
  entity, table, collection or bucket — never by a manual predicate that duplicates it. A manual predicate is a
  finding: it will drift from what the mechanism actually filters.
- **TEN-2 (MUST).** Every storage operation runs inside an explicit tenant context. An unset context fails closed —
  no rows or an error — and never means "all tenants".
- **TEN-3 (MUST).** Background work, scheduled jobs, event consumers and callbacks set the tenant explicitly before
  touching data. A thread or a consumer inherits nothing, however it was started.
- **TEN-4 (MUST).** A tenant identifier taken from request data is accepted only on the public surfaces the
  repository designates. An authenticated request carrying a different tenant is refused, not honoured.
- **TEN-5 (MUST).** A cross-tenant reference is refused at the write boundary: a foreign key, a party id or a file
  path naming another tenant's row is an error, never an insertion.
- **TEN-6 (MUST).** Tests prove isolation: in tenant A, a list, a get-by-id and a search never return tenant B's rows.
  One test that runs as a single tenant proves nothing about isolation.
- **TEN-7 (SHOULD).** Reference data is global by explicit decision and documented as such; anything else is
  tenant-scoped by default.
- **TEN-8 (MUST).** A tenant-scoped table carries its tenant key from its first migration, together with the indexes
  its queries need. Adding isolation later means rewriting every row and every query. (Formerly DATA-4.)

### Anti-patterns

```kotlin
// Violates TEN-1 (if the entity is already filtered) and TEN-2 (if it is not):
// the tenant predicate looks like enforcement and is not.
repository.findByStatusAndTenantId(status, tenantId)
```

Also: a scheduled job that runs for "every row" with no tenant loop; an event consumer that uses the producer's
tenant context by accident; a fixture that seeds two tenants but asserts against one; a tenant read from a header on
an authenticated request.

### Reviewer checks

- Where is the tenant context set for this path: request, job, event, callback?
- Which entity, table or file this diff touches is tenant-scoped, and how is it marked?
- Does this query depend on a manual predicate, and what happens when the mechanism changes?
- Does the test ever run as a second tenant?

---

## 2. When the principles collide

| Conflict | Resolution |
| --- | --- |
| Tenant isolation vs DRY | **Isolation wins.** A cross-tenant abstraction is not a DRY win. |
| This document vs another rule set | **The stricter rule wins.** A genuine tie stops and asks. |
| Any rule vs a module boundary | **The boundary wins.** Tenancy is architecture, not style. |

---

## 3. Definition of done

Copy into the PR body when the story touches tenant-scoped data.

- [ ] Every new tenant-scoped entity, table or file is marked, and its access runs in a tenant context (TEN-1, TEN-2)
- [ ] A new tenant-scoped table carries its tenant key and indexes from its first migration (TEN-8)
- [ ] Jobs, consumers and callbacks set their tenant themselves (TEN-3)
- [ ] Isolation is proven by a test that runs as a second tenant (TEN-6)

---

## 4. Reviewer protocol

The security principles' reviewer protocol applies. One addition: **judge every entry point**. Follow each request,
job, event and callback that reaches the new data to the place its tenant context is set; one isolated path does not
make the others isolated.
