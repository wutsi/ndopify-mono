# The story agents

The five agent definitions that run the story workflow. Each file is an agent prompt with its permissions in the
frontmatter; OpenCode reads them through the `.opencode → .claude` symlink and Claude Code reads the same files. Their
models are set in [`../../opencode.jsonc`](../../opencode.jsonc) under `agents`, never in these files, and the
repository values they read live in [`../project-profile.md`](../project-profile.md).

| Agent | Role | Model | May / may not |
| --- | --- | --- | --- |
| [`analyst`](analyst.md) | Enriches the story, has the UI prototype built and approved, writes the plan, publishes it | `deepseek/deepseek-flash#high` | may edit, run shell, and launch only `designer`; never implements |
| [`designer`](designer.md) | Builds or updates the static prototype | `deepseek/deepseek-flash#high` | writes only under `*src/main/html/*`; no production code, no git, no issue edits; launched by the analyst only |
| [`developer`](developer.md) | Implements the plan with tests, opens the PR, addresses substantive review findings | `deepseek/deepseek-flash` | may edit, run shell, launch `general` and `explore`; cannot merge, review or close |
| [`reviewer`](reviewer.md) | Reviews the PR, fixes the trivial findings, hands substantive ones back | `moonshotai/kimi-k3.1-pro#high` | may edit and run shell, launch `explore`; never opens/closes a PR or issue, never merges |
| [`deployer`](deployer.md) | Merges the approved PR, waits for deployment, closes the story, moves it to In Testing | `deepseek/deepseek-flash` | no edits, no push, no PR creation; never moves a story to Done |

`designer` is the analyst's child: the analyst dispatches it for a story that changes UI. No other agent dispatches
it. Every agent's final message is its report, in the shape of [`../agent-report.md`](../agent-report.md) — that file
is a template and is never edited.

## The pipeline

The [story skill](../skills/story/SKILL.md) owns orchestration and dispatches one agent per mode; the
[ship-sprint skill](../skills/ship-sprint/SKILL.md) runs the chain for several stories in parallel lanes.

| Mode | Agent | Ends at |
| --- | --- | --- |
| `groom <story-id>` | `analyst` (with `designer` for `UI: yes`) | Ready, plan published on the default branch |
| `implement <story-id>` | `developer` | In review, PR open |
| `review <pr-number>` | `reviewer` | Approval of the head, or a handoff back to the author |
| `merge <pr-number>` | `deployer` | In Testing |
| `ship <story-id>` | `developer` → `reviewer` → `deployer` | In Testing |

## Required skills

The agents are prompts only: what they do comes from the skills the harness loads. Three groups, and only the first
two need installing. A missing skill is not silent — the `designer` returns `GATE: question` naming it — but for the
others, check the list before a run rather than discovering it mid-story.

### 1. The Superpowers plugin (every agent except `designer` and `deployer`)

Add the plugin to `~/.config/opencode/opencode.json`:

```json
{ "plugins": ["superpowers@git+https://github.com/obra/superpowers.git"] }
```

| Agent | Skills it must be able to load |
| --- | --- |
| `analyst` | `superpowers:brainstorming`, `superpowers:writing-plans` |
| `developer` | `superpowers:using-git-worktrees`, `superpowers:subagent-driven-development` (or `superpowers:executing-plans` when subagents are unavailable), `superpowers:test-driven-development`, `superpowers:verification-before-completion` |
| `reviewer` | `superpowers:receiving-code-review`, `superpowers:verification-before-completion` |
| `deployer` | none — it merges, waits and reports |

### 2. The three design skills (`designer` only)

Installed in the agent environment under `~/.config/opencode/skills/` (or `~/.claude/skills/`), not vendored here:

| Skill | Source | Install |
| --- | --- | --- |
| `ux-journey-architect` | <https://github.com/Cornjebus/neo-user-journey> | clone the repository into `~/.config/opencode/skills/ux-journey-architect` |
| `power-design` | <https://github.com/ItsssssJack/power-design> | `git clone https://github.com/ItsssssJack/power-design ~/.config/opencode/skills/power-design` — the repo root is the skill |
| `impeccable` | <https://github.com/pbakaus/impeccable> | through its own installer (`impeccable install`, global harness) or the repository's instructions |

Check with `ls ~/.config/opencode/skills` — each directory must contain its `SKILL.md`.

The designer loads them in this order: `ux-journey-architect` for the journey and the states, `power-design` for the
visual language, `impeccable` for the critique. Their output is governed by the prototype process (`UX-1`–`UX-5`) in
[`../references/engineering/web-principles.md`](../references/engineering/web-principles.md).

`impeccable` also ships the `impeccable` CLI the designer and the plans use (`impeccable detect`); its launcher lives
next to its `SKILL.md` in `scripts/`.

### 3. Skills in this repository (nothing to install)

| Skill | Who uses it |
| --- | --- |
| [`story`](../skills/story/SKILL.md) | The session that runs `groom`/`implement`/`review`/`merge`/`ship`, and any `general` subagent `ship-sprint` dispatches — it must load `story` or read its `SKILL.md` and follow it |
| [`ship-sprint`](../skills/ship-sprint/SKILL.md) | The session that ships a whole sprint |

## Also required

- `gh auth login` with an account that can read this repository and edit the `ndopify` project board — the agents do
  their board and PR work through `gh`.
- `DEEPSEEK_API_KEY` for the analyst, designer, developer and deployer; `MOONSHOT_API_KEY` for the reviewer's
  `moonshotai` provider. A review fails to start without it.
- A profile whose `platform` is `github`: an agent stops and asks when the profile is missing or a value it needs is
  absent.

[`../../CONTRIBUTING.md`](../../CONTRIBUTING.md) has the full setup, and
[`../../docs/agentic-workflow.md`](../../docs/agentic-workflow.md) the board, the review loop and the commands.

## When editing an agent

- **Models stay in `opencode.jsonc`.** The Markdown files are shared with Claude Code, whose `model` field accepts only
  its own aliases; a model set here wins over the config block and breaks the other harness.
- **Keep the prompt project-agnostic.** Repository values (paths, statuses, branch pattern, prototype directory) belong
  in [`../project-profile.md`](../project-profile.md); the static permissions bound to `plans.dir` and
  `prototype.dir` are the one exception, and the profile's closing note says to update the agent if either moves.
- **The repository wins.** `AGENTS.md`, the touched module's `CLAUDE.md` and the approved prototype outrank an agent
  prompt; a rule that has to change for a repository belongs in those files.
