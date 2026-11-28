# The story and sprint skills

Two skills ship with this repository: they are the entry points that drive the [story agents](../agents/README.md).
Unlike the agents they dispatch, they need no install — OpenCode finds them through the `.opencode → .claude` symlink,
and Claude Code reads the same directories.

| Skill | When to invoke it | What it does | Dispatches |
| --- | --- | --- | --- |
| [`story`](story/SKILL.md) | grooming, implementing, reviewing, merging or shipping **one** story | validates the argument, dispatches one agent per mode, relays its gates, follows its `NEXT` | `analyst`, `developer`, `reviewer`, `deployer` — and the analyst's `designer` |
| [`ship-sprint`](ship-sprint/SKILL.md) | shipping **every** story in Ready (or an explicit list), two at a time | computes the queue, pairs the lanes, runs `story ship <id> --to-review` in each, merges the approved PRs one at a time, records progress | `general` subagents, each running `story` |

Both are orchestrators: the main thread never writes code, commits, pushes, reviews, merges or edits the board. The
agents own the work, and each ends with a report in the shape of [`../agent-report.md`](../agent-report.md) — that
file is a template and is never edited.

## Running them

The literal prompt is enough; the skill's `description` is what the harness matches:

```text
Run the story skill for ship 123
Run the ship-sprint skill for 123 127
```

`story`'s modes and the status each one ends on are in
[`../../docs/agentic-workflow.md#running-it`](../../docs/agentic-workflow.md#running-it).

## Required skills

Neither skill loads a skill itself: what they dispatch does. The list is the agents' —
[`../agents/README.md#required-skills`](../agents/README.md#required-skills). A run needs the four agents registered
and, for a `UI: yes` story, the three design skills; a missing agent, skill or profile value is a stop, never a
fallback.

## Harness requirements

- **The agents must be registered** under the IDs above; a missing agent is reported as a block, never replaced by a
  generic one.
- **`experimental.subagent_depth: 3`** for `ship-sprint` — the chain is the skill → the sprint subagent → the story's
  phase agents → the developer's implementation agents and the analyst's designer. `story` alone needs depth 2 for the
  same nesting. It is set in [`../../opencode.jsonc`](../../opencode.jsonc).
- **Background subagents** for two lanes; without them, `ship-sprint` runs one lane and says so.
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
- **The repository wins.** `AGENTS.md`, the touched module's `CLAUDE.md` and the approved prototype outrank a skill.
