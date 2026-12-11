# Coding principles

**Audience:** the `developer` agent before and after writing code, and the `reviewer` agent when reviewing a pull
request. The rule IDs below are the vocabulary reviews cite (`KISS-3`, not "I'd prefer it without the interface").

**Precedence:** the repository's agent instructions (`AGENTS.md`, or `CLAUDE.md` when there is no `AGENTS.md`), the
touched module's instructions and the story's plan win over this document, except where the plan requires a MUST
violation — a plan defect, not an override (§0). This document wins over the agents' generic defaults. When they
disagree, they win and this file is wrong — fix it.

**Portability:** this document is project-agnostic and is meant to be reused by other repositories: it names no
repository, module or framework, and its code samples are illustrative. Repository values live in the repository's
agent instructions and in its project profile.

## 0. How to read this

Every rule carries an ID and one of three levels:

| Level | Meaning for the developer agent | Meaning for the reviewer |
| --- | --- | --- |
| **MUST** | Do it, or stop and ask. | Blocking finding. |
| **SHOULD** | Do it unless there is a reason not to. | Finding, unless the PR states the reason. |
| **CONSIDER** | Weigh it, decide, move on. | Suggestion at most. |

**Deviation protocol.** You may break a MUST. You may not break it silently. Any deviation goes in the PR description:

```
Deviation: KISS-3 — added the dispatcher interface because the plan requires
two implementations (e-mail and messaging) in the same story.
```

A deviation with a real reason is engineering. A deviation without one is a finding.

**Binding.** These rules are project-agnostic. Before applying them, read the repository's agent instructions and the
touched module's: they supply the names, frameworks and invariants this document deliberately omits. Where a rule is
phrased generically — "the module's formatter", "the repository's assertion library", "the verification command" — it
binds to whatever those files designate. If they are silent, the binding is undecided: ask, do not choose.

**BIND-1 (MUST).** If the repository has no mechanism that a rule depends on, report it — do not invent one as part of
an unrelated story.

**Plan defect.** A plan that requires a MUST violation is a plan defect, not an override: the plan is authoritative
only where it does not contradict a MUST. Raise it — the developer before starting, the reviewer as a finding against
the plan — and never inherit it.

**The governing question.** None of these rules is about aesthetics. Each answers one question: *can someone with no
memory of your session safely change this code?* If a rule stops serving that question in a specific case, say so
rather than obeying its letter.

---

## 1. Modularity — Separation of Concerns

> One unit, one reason to change.

The concern is a *concept*, not a file and not a layer. Splitting a cohesive component across five files to satisfy a
diagram is a violation of this principle, not an application of it.

### Rules

- **SOC-1 (MUST).** A class or function has one concern, nameable as a single noun phrase with no "and" in it.
  "Formats an order for display" passes. "Validates, persists and e-mails an order" fails.
- **SOC-2 (MUST).** Follow the module's existing layering. A controller does not reach into a repository behind the
  service; a template does not compute a business rule.
- **SOC-3 (MUST).** Shared infrastructure lives in the module the repository designates for it — its agent
  instructions say which. Never copy it into a second module to avoid a release.
- **SOC-4 (SHOULD).** A change to one concern touches one package. If adding a field requires edits in five unrelated
  packages, the boundary is in the wrong place: say so in the PR instead of quietly widening it.
- **SOC-5 (CONSIDER).** Prefer colocation of tightly coupled parts (the markup, style and behaviour of one component)
  over file-level purity. Conceptual separation, physical colocation.

### Anti-patterns

```kotlin
// Violates SOC-1: validation, persistence, presentation and delivery in one method.
fun createOrder(request: CreateOrderRequest): OrderDto {
    require(request.total > 0)
    val entity = repository.save(OrderEntity(total = request.total))
    mailer.send("Order received", formatter.money(request.total))
    return entity.toDto()
}
```

Also: `OrderManager`, `*Util`, `*Helper` as a dumping ground for functions that share nothing but their importer.

### Reviewer checks

- Can I state this unit's concern in one sentence without "and"?
- Does this diff mix a behaviour change with an unrelated refactor? (One concern per PR.)
- Is there a new "util" package? What holds it together other than convenience?

---

## 2. Clarity — Document your code

> Code says *what*. Documentation says *why*, and only when the code cannot.

The reader has no memory of your reasoning, and the reader may be an agent working from the code alone.

### Rules

- **DOC-1 (MUST).** Rename before you comment. A comment compensating for a bad name is a rename request, not
  documentation.
- **DOC-2 (MUST).** Public documentation on every public class and public method: what it is for, plus the non-obvious
  rules (error codes in the order they are checked, why something is deliberately not validated). No comment that
  restates the code.
- **DOC-3 (MUST).** Documentation updates ship in the same PR as the behaviour change. A stale doc is worse than no
  doc: delete it rather than leave it wrong. A feature's behaviour is documented where it lives — the doc comment of its
  class, the names of its tests, its plan — never in the agent instructions files (`AGENTS.md` / `CLAUDE.md`). Those
  change only when a convention or a cross-cutting rule changes, and never narrate an endpoint, a page, a message's
  wording or a field: a paragraph that describes one feature is a finding, moved to its doc comment or test or dropped.
- **DOC-4 (SHOULD).** One language per audience: the product's language for anything a user reads (pages, e-mails,
  contracts), the team's working language for code, comments, logs and docs. Never mix the two inside a file.
- **DOC-5 (SHOULD).** If a function needs more than two sentences of documentation to be understandable, that is a KISS
  finding, not a documentation task. Split it.
- **DOC-6 (SHOULD).** Prefer executable documentation where the repository already has it: a test name that states
  behaviour beats a paragraph describing it.
- **DOC-7 (MUST).** An agent instructions file stays within its size budget, measured in bytes because that is what a
  session pays for it (the repository's instructions set the budget; a check enforces it). A line survives only if it
  is a rule an agent could break and no test or doc comment enforces it — a line a gate, a test or the code already settles
  is dropped. A change that would exceed the budget replaces or prunes text in the same PR rather than appending.

### Anti-patterns

```kotlin
// Increments the counter.            ← restates the code
counter++

// Skips the credit check for prospects: they have no history yet,
// and the check would reject a legitimate first contact (#1042).
if (customer.isProspect) return true
```

### Reviewer checks

- Does any comment describe *what* the next line does?
- Does the diff change behaviour that a README, the public documentation or a module's instructions describe, without
  touching it?
- If a README was edited, is every CI-managed block (badges, generated tables) intact?

---

## 3. Unification — Don't Repeat Yourself

> Every piece of *knowledge* has one authoritative representation.

The unit is knowledge: a business rule, a threshold, an error code, a format. It is not text.

### Rules

- **DRY-1 (MUST).** Business rules, validation thresholds, error codes, date and amount formats, user-visible strings
  and status mappings exist in exactly one place. User-visible formatting goes through the module's formatter — never
  a hard-coded pattern or currency symbol.
- **DRY-2 (MUST).** Two identical blocks that change for different reasons stay separate. Naming the two rules
  differently in the PR is enough; unifying them is the bug.
- **DRY-3 (SHOULD).** Rule of three: tolerate the second occurrence, abstract on the third. Do not file a duplication
  finding against two occurrences of a genuinely business-rule-shaped thing — that is DRY-1.
- **DRY-4 (MUST).** Contracts and shared infrastructure live in released modules. A change there is a release — a
  deliberate step with its own version bump — never something to route around by copying the code or adding a
  dependency.
- **DRY-5 (MUST).** A shared abstraction must also pass SOC-1. An extraction that groups unrelated helpers is a DRY win
  and a SOC loss; SOC wins (see §7).
- **DRY-6 (SHOULD).** Tests get shared fixtures and builders, not a private framework. Three lines of setup repeated
  in two tests do not need an abstraction.

### Anti-patterns

```kotlin
// Two copies, one knowledge: the maximum number of items per order.
// Correct fix: one constant used by the validation, the API message and the form.
const val MAX_ITEMS = 20
```

And the inverse: extracting `fun process(x: Any)` because two call sites looked alike this week.

### Reviewer checks

- If this rule changes tomorrow, how many places must I edit?
- Are these two blocks the same knowledge, or only the same shape?
- Does the new shared thing have a single concern, or is it a junk drawer?

---

## 4. Simplicity — Keep It Simple

> Add no complexity the requirement did not ask for.

"Simple" means few moving parts and nothing tangled — not "short", not "familiar", not "fewer files".

### Rules

- **KISS-1 (MUST).** Implement the simplest thing that satisfies the plan and its tests. Extra layers, generics,
  configuration flags, interfaces with one implementation and new dependencies are all complexity with a cost, paid by
  every future reader.
- **KISS-2 (MUST).** Readability beats cleverness. No chained one-liners that need a comment to decode, no reflection
  where a direct call works, no clever type tricks.
- **KISS-3 (SHOULD).** Every new abstraction is justified by a requirement that exists *now* (see YAGNI-1). "It will be
  cleaner later" is not a justification; "the plan requires two implementations" is.
- **KISS-4 (SHOULD).** Do not add accidental complexity on top of essential complexity. The domain may be hard; your
  code adds nothing to it.
- **KISS-5 (SHOULD).** Prefer the pattern the module already uses over a better pattern you know. Consistency is a
  simplification for the reader.
- **KISS-6 (CONSIDER).** When two designs both pass the tests, choose the one you can explain in one paragraph, and say
  in the PR which one you chose and why.

### Reviewer checks

- Count the new abstractions in this diff. Is each one load-bearing today?
- Can I follow the happy path in one read, without opening another file? If not, is that essential or accidental?
- Is this "simple" only because it is familiar to its author?

---

## 5. Confidence — Tests first

> The test defines the behaviour; the code is written to satisfy it.

### Rules

- **TDD-1 (MUST).** For new behaviour, write the failing test first, and report the red → green sequence in the PR. If
  you wrote the code first, say so — the reviewer will judge the tests harder.
- **TDD-2 (MUST).** Tests assert observable behaviour through the public surface, not private internals. A test that
  breaks when the implementation is refactored but the behaviour is unchanged is a defect in the test.
- **TDD-3 (MUST).** Use the test framework, assertion library, mocking library and fixture conventions the repository
  already uses. Never introduce a second one, and never mix assertion styles inside a file.
- **TDD-4 (MUST).** Every bug fix starts with a regression test that fails before the fix.
- **TDD-5 (MUST).** Coverage is a gate, not a goal. Never write a test whose only purpose is to touch a line, and never
  claim quality from a coverage number.
- **TDD-6 (SHOULD).** A refactor is a step of its own, not the epilogue of every green test. When the story or the plan
  calls for one, the existing tests pass before and after, and the PR names the suite that proved it. Never refactor
  code merely because you touched it (YAGNI-1, YAGNI-6).
- **TDD-7 (SHOULD).** Test names state the behaviour and the condition: `"rejects an order without a total"`, not
  `"testCreate2"`.

### Reviewer checks

- If I revert the production change, does a test fail? Name it.
- Does any test assert an implementation detail rather than a behaviour?
- Are there new public branches with no test, or tests that only execute code?
- Does the diff refactor code the plan did not ask about? Name the planned step that covers it (TDD-6).

---

## 6. Focus — You Ain't Gonna Need It

> Build what the story asks for, and nothing else.

### Rules

- **YAGNI-1 (MUST).** The story and its plan are the scope contract. No speculative fields, parameters, endpoints,
  enum values, configuration keys or feature flags. If you believe one is needed, propose it — do not ship it.
- **YAGNI-2 (MUST).** No dead code, no commented-out code, no "for future use" hooks. Delete what is unused; version
  control remembers it.
- **YAGNI-3 (SHOULD).** Extension points arrive with the second real case, not in anticipation of it (pairs with
  DRY-3).
- **YAGNI-4 (SHOULD).** Do not invent backward compatibility nobody asked for. A change to a shared contract is a
  release decision, not something to work around with an unused field.
- **YAGNI-5 (MUST).** YAGNI is not an excuse for a design that cannot be extended. Build today's requirement cleanly and
  in a way that does not preclude tomorrow's, without building tomorrow's.
- **YAGNI-6 (SHOULD).** Do not gold-plate the plan: no unrequested polish, extra validation, logging, metrics or
  refactors travelling with the story. File them as follow-ups. The `MEMORY.md` entry for a correction you received is
  exempt: it is a lesson, not polish.

### Reviewer checks

- Delete this addition: does any test fail? Does any line of the story break?
- Is there a requirement in the story for this, or a guess about the future?
- Did this PR grow beyond its plan? Which part of the diff is unrequested?
- Is dead, commented-out or "for later" code left where this change could remove it? (YAGNI-2)

---

## 7. When the principles collide

Rules conflict. Do not improvise; apply this order.

| Conflict | Resolution |
| --- | --- |
| DRY vs SOC | **SOC wins.** A shared abstraction spanning unrelated concepts is worse than the duplication. |
| DRY vs KISS | **Duplication wins until the third occurrence.** Unwinding a wrong abstraction costs more than the copy. |
| YAGNI vs SOC | **YAGNI wins.** Do not build a layer for a concern that does not exist yet. |
| YAGNI vs TDD | Never in conflict: tests are today's requirement, not speculation. |
| YAGNI-2 vs YAGNI-6 | **YAGNI-2 wins where the change can reach the code.** Dead code in a touched file or its immediate callers is deleted; a sweep past that is its own change. |
| TDD vs KISS | **Write the minimum to green, then stop.** Minimum-to-green may be ugly, deliberately, and it stays until a planned step cleans it (TDD-6). |
| KISS-1 vs KISS-5 | **The module's pattern wins for structure.** KISS-1 judges only the code the change adds inside it. |
| DOC vs KISS | Document the *why* only. Documenting the *what* duplicates the code (DRY-1). |
| This document vs another rule set | **The stricter rule wins.** A genuine tie stops and asks; nothing in another rule set licenses weakening a rule here. |
| Any principle vs a module boundary | **The boundary wins.** Contracts, shared modules, tenancy, authentication and signing are architecture, not style. |

When a case is genuinely not covered here, stop and ask the human rather than picking a side silently.

---

## 8. Definition of done

Copy into the PR body.

- [ ] Each changed unit has one nameable concern (SOC-1)
- [ ] No new shared code outside its home module (SOC-3)
- [ ] Behaviour changes are documented in the same PR, in doc comments/tests/plan — not in the agent instructions (DOC-2, DOC-3, DOC-7)
- [ ] Every business rule exists once (DRY-1); no wrong abstraction created (DRY-2)
- [ ] No abstraction, flag or dependency without a present requirement (KISS-1, YAGNI-1)
- [ ] A failing test was written first for each new behaviour (TDD-1); a regression test for each fix (TDD-4)
- [ ] Tests assert behaviour and fail if the behaviour is reverted (TDD-2)
- [ ] No refactor rode along with the change; one the plan asked for kept the tests green before and after (TDD-6)
- [ ] No dead or speculative code (YAGNI-2, YAGNI-6)
- [ ] The repository's verification command passes locally
- [ ] A `Deviation:` line for every MUST that was not followed

---

## 9. Reviewer protocol

- **Cite the rule, not your taste.** "KISS-3: this interface has one implementation and no requirement for a second" is
  reviewable. "I'd prefer it without the interface" is not.
- **Blocking** is a MUST, or a rule whose violation cannot be reverted cheaply. **Finding** is a SHOULD without a
  stated reason. **Suggestion** is a CONSIDER. Nothing else blocks.
- **Judge intent, not the checklist's letter.** A PR that ticks every box while producing an `OrderManager` has failed
  the governing question in §0 — say so.
- **Do not demand a refactor the plan does not ask for (TDD-6)**, nor one the tests cannot protect. The missing safety
  net is a TDD finding first.
- **Do not widen the scope.** An improvement outside the story is a follow-up, not a review comment (YAGNI-6); a
  `MEMORY.md` entry for a recurring correction is not scope.
- **Approve when the code can be changed safely by a stranger**, not when it is perfect.
