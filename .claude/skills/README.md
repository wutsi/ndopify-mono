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

| Mode | Agent | Ends at |
| --- | --- | --- |
| `groom <story-id>` | `analyst` (with `designer` for `UI: yes`) | Ready, plan published on the default branch |
| `implement <story-id>` (`push` is an alias) | `developer` | In review, PR open |
| `review <pr-number>` | `reviewer` | Approval of the head, or a handoff to the author |
| `merge <pr-number>` | `deployer` | In Testing |
| `ship <story-id>` | `developer` → `reviewer` → `deployer` | In Testing (`--to-review` stops at the approved PR) |

## Required skills

The skills here load nothing themselves. What they dispatch does: the same requirements as the agents, listed once in
[`../agents/README.md#required-skills`](../agents/README.md#required-skills).

| To run | Also needed on the machine |
| --- | --- |
| `story` | the four agents registered (`analyst`, `developer`, `reviewer`, `deployer`), the Superpowers plugin, and the three design skills for a `UI: yes` story |
| `ship-sprint` | everything `story` needs, plus the harness requirements below |

`ship-sprint` failing to find an agent, a skill or a config value is a stop, never a fallback: it reports the block
rather than doing the phase itself.

## Harness requirements

- **The agents must be registered** under the IDs above; a missing agent is reported as a block, never replaced by a
  generic one.
- **`experimental.subagent_depth: 3`** for `ship-sprint` — the chain is the skill → the sprint subagent → the story's
  phase agents → the developer's implementation agents and the analyst's designer. `story` alone needs depth 2 for the
  same nesting. It is set in [`../../opencode.jsonc`](../../opencode.jsonc).
- **Background subagents** for two lanes; without them, `ship-sprint` runs one lane and says so.
- **`gh auth login`** with access to the repository and the `ndopify` project board: the board read, the PR search and
  every status move go through `gh`.
- **A profile with `platform: github`** — [`../project-profile.md`](../project-profile.md) supplies the board, the
  statuses, the branch pattern, the plan directory and the shared modules. Neither skill hardcodes any of them; a
  missing value is a stop.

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
