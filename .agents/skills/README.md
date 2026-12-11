# The repository skills

Four skills ship with this repository. `story` and `ship-sprint` are the entry points that drive the
[story agents](../agents/README.md); `prd` is the procedure the `product-manager` agent runs to write the product
requirements document a UI feature is designed and planned from, and `prd-to-story` cuts that document into an epic
and its vertical-slice stories. Unlike the agents they dispatch, they need no install or rendering: OpenCode and Codex
read `.agents/skills/` directly, and Claude Code reads it through the `.claude/skills` symlink.

| Skill | When to invoke it | What it does | Dispatches |
| --- | --- | --- | --- |
| [`story`](story/SKILL.md) | grooming, implementing, reviewing, merging or shipping **one** story | validates the argument, dispatches one agent per mode, relays its gates, follows its `NEXT` | `analyst`, `developer`, `reviewer`, `deployer` — and the analyst's `designer` |
| [`ship-sprint`](ship-sprint/SKILL.md) | shipping **every** story in Ready (or an explicit list), several at a time | computes the queue, fills the lanes under the resource locks, runs each lane's developer and reviewer itself on the `story` skill's routing, merges the approved PRs one at a time through the deployer, records progress — it needs background subagents | `developer`, `reviewer`, `deployer` |
| [`prd`](prd/SKILL.md) | writing a **UI feature's** product requirements document before design and planning | reads the profile and product document, interviews with `brainstorming` then `grill-with-docs`, creates the `PRD-NNN` folder (README, prototype, images) and its index row, stops at the user's approval | the `product-manager` runs it; the `designer` builds the prototype |
| [`prd-to-story`](prd-to-story/SKILL.md) | turning **one PRD** into an epic and its stories, all in Backlog | reads the PRD as a slicing brief, cuts it into vertical slices (one `writing-plans` session each), files the epic and its sub-issues, links the PRD, stops at the user's approval | no agent |

The two story skills are orchestrators: the main thread never writes code, commits, pushes, reviews, merges or edits
the board. The agents own the work, and each ends with a report in the shape of
[`../agent-report.md`](../agent-report.md) — that file is a template and is never edited. `prd` is the
`product-manager`'s procedure: the agent asks the user its questions, runs the skill, writes the document, and has
the designer build the prototype for a UI feature. `prd-to-story` is not an orchestrator either: it runs where it is
invoked, asks for the split's approval, and dispatches no agent.

## Running them

The literal prompt is enough; the skill's `description` is what the harness matches:

```text
Run the story skill for ship 123
Run the ship-sprint skill for 123 127
Run the product-manager for reschedule a visit
Run the prd-to-story skill for PRD-001
```

`story`'s modes and the status each one ends on are in
[`../../docs/agentic-workflow.md#running-it`](../../docs/agentic-workflow.md#running-it).

## Required skills

`story` and `ship-sprint` load no skill themselves: what they dispatch does. The list is the agents' —
[`../agents/README.md#required-skills`](../agents/README.md#required-skills). A run needs the four agents registered
and, for a `UI: yes` story, the three design skills; a missing agent, skill or profile value is a stop, never a
fallback.

`prd` is the exception: the `product-manager` runs it directly, so it can ask the user, and it loads `brainstorming`
and `grill-with-docs` (which loads `grilling` and `domain-modeling`). It reads the profile's `references.product_doc`
and `prd.dir`; a missing skill or value is a stop, not a fallback. `prd-to-story` loads no skill: it reads the
profile's board values, `prd.dir` and `plans.dir`, and needs a user to approve the split.

## Harness requirements

These apply to the two story skills; `prd` needs the skills above, a user to answer its rounds, and the `designer`
for a UI feature; `prd-to-story` a `gh` login with board write access and a user to approve the split.

- **The agents must be registered** under the IDs above; a missing agent is reported as a block, never replaced by a
  generic one.
- **A nesting depth of 2** — the skill → the phase agents → the developer's implementation agents and the analyst's
  designer, for `story` and `ship-sprint` alike. OpenCode sets it in [`../../opencode.jsonc`](../../opencode.jsonc)
  (`experimental.subagent_depth`); see [`../references/harnesses.md`](../references/harnesses.md#nesting).
- **Background subagents at the root** for `ship-sprint`: up to the profile's `sprint.lanes` phase agents (four when
  absent) plus one deployer; each phase agent dispatches its helpers in the foreground, so it cannot park with one
  still running. Without background, `ship-sprint` runs one lane and says so.
- **A `gh` login with board access and a `platform: github` profile** — the board read, the PR search and every status
  move go through `gh`, and the profile supplies the labels; see
  [`../agents/README.md#what-a-run-also-needs`](../agents/README.md#what-a-run-also-needs).

`ship-sprint` writes its queue to `docs/superpowers/sprints/YYYY-MM-DD-<slug>.md` (gitignored) and reads it first on a
re-run, so an interrupted sprint resumes instead of restarting.

## When editing a skill

- **The directory name and the frontmatter `name` are the invocation id.** A skill is `skills/<id>/SKILL.md`; renaming
  one without the other makes it unreachable.
- **The `description` is the trigger,** not documentation: it says when the skill fires and, as `ship-sprint` does,
  which neighbouring skill to prefer instead. Keep it specific enough to route.
- **Keep the skill project-agnostic.** Repository values belong in [`../project-profile.md`](../project-profile.md);
  the skill names the profile key, never the value.
- **The repository wins.** `AGENTS.md`, the touched module's `AGENTS.md` and the approved prototype outrank a skill.