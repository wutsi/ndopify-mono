# Agent report

> **This file is the template, not a destination.** Never write a report into it: an agent's final message *is* the
> report, in the shape below. Overwriting it breaks the contract for every agent.

Every agent in `.claude/agents/` ends its run with this report, one key per line, in this order. Your final message is
the report and nothing else; put any explanation in `NOTES`. Use `-` when a value does not apply. The orchestrator reads
it. Never write it while a child you dispatched is still running: dispatch children in the foreground, so the report is
emitted only after they return. An idle session is not a finished phase.

```
OUTCOME: done|handoff|gate|blocked
GATE: question|prototype|approval|-
STORY: #<id>|-
PRD: <path or URL>|-
BRANCH: <branch>|-
WORKTREE: <path>|-
PR: <number or URL>|-
PLAN: <path or URL>|-
PROTOTYPE: <paths>|-
STATUS: <board status>|-
RELEASES: <module@version, …>|-
APPROVAL: yes|no|-
NEXT: <one line the orchestrator can act on>
LESSON: <one line for MEMORY.md, or ->
NOTES: <one or two lines; for GATE: question, one question per line>
```

- `OUTCOME: done` — the agent's *Done when* is met.
- `OUTCOME: handoff` — the phase ended as expected and another agent continues; `NEXT` names it (a reviewer handing a
  pass to the author; the deployer handing a resolved conflict to review, or a semantic one to the author). It is not
  `blocked`: the chain continues.
- `OUTCOME: gate` — a human decision is needed; `GATE` names it and `NOTES` carries the question(s) or the prototype
  paths.
- `OUTCOME: blocked` — the agent stopped on an error or an unresolvable conflict; `NOTES` says why.
- `staged` is not an agent outcome: the `story` skill reports it under `--to-review`, and a skill's own child contract
  may define others — they never appear in an agent's `OUTCOME`.
- `NEXT` — the exact next action, e.g. `review 42`, `merge 42`, `answer the questions`, `approve the prototype`.
- `LESSON` — a correction you received this run that outlives the story, in `MEMORY.md`'s format; repeated lines are
  fine; `-` when there is none. The fixer of the pass appends it and commits it on its own; the orchestrator never edits
  that file.
