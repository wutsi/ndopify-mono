# MEMORY.md

Lessons learned the hard way in this repository that no other rule file holds yet. Every agent reads this file before
acting; the `reviewer`, `developer` and `analyst` write to it (see their instructions), and the human prunes it at
`Done`.

**Precedence.** `CLAUDE.md`, the touched module's `CLAUDE.md`, the engineering rule sets and the project profile win
over this file. An entry that contradicts them is wrong: delete it, never follow it. A memory never overrides
anything — it only fills what the others do not say.

**What belongs here.** A correction that (1) recurs, (2) is true of this repository for every agent, and (3) has no
home yet: a tooling or environment trap, a step a workflow forgets, a cross-module coupling nobody wrote down. Not a
module fact (its `CLAUDE.md`), not a general principle (it becomes a rule ID), not a one-off of one story (its plan or
review), and nothing a test can enforce — write the test instead.

**Format.** One line per lesson; repeated lines are fine.

```text
- YYYY-MM-DD · [agent] <the lesson> — <the cost it caused>. (#<source>)
```

Ex:

```text
- 2026-11-28 · [reviewer] `gh pr checks --watch` hangs on the deploy job — pass `--interval 30`. (#412)
```

**Size.** 40 lesson lines at most. This file is read on every run, by every agent: a line that stopped paying for itself
is debt, and the weakest one goes when the cap is reached.

**Appending.** Two lanes that each add a lesson conflict at the end of this list: the resolution is to keep both lines,
in either order. Never rebase a lesson away.

**Promotion.** When an entry generalises, it becomes a module-doc line or a rule ID and leaves this file; when it goes
stale, it is deleted. The human does this at `Done`. No entry without a source.

## Lessons

<!-- empty: no correction has met all three conditions above yet -->
