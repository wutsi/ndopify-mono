# The agents

The six agent definitions that run the workflow — `product-manager`, `analyst`, `designer`, `developer`, `reviewer`,
`deployer`. Their roles, models and permissions are in
[`docs/agentic-workflow.md`](../../docs/agentic-workflow.md#the-agents); this page covers what each one needs in order
to run.

Each file is the source of one agent: its prompt, and its permissions in a harness-neutral frontmatter. No harness
reads this directory: [`../scripts/render_agents.py`](../scripts/render_agents.py) writes each harness's copy
(`.opencode/agents/`, `.claude/agents/`) — see [`../README.md`](../README.md). Models live in
[`../../opencode.jsonc`](../../opencode.jsonc) for OpenCode and the profile's `agent_models.claude` for Claude Code; the
repository values in [`../project-profile.yaml`](../project-profile.yaml).

`designer` is the child of the `analyst` (a story) or the `product-manager` (a PRD): each dispatches it for a feature
that changes UI, and no other agent does. Which mode dispatches whom is in
[`docs/agentic-workflow.md`](../../docs/agentic-workflow.md#running-it). Every
agent's final message is its report, in the shape of [`../agent-report.md`](../agent-report.md) — that file is a
template and is never edited.

## Required skills

The agents are prompts only: what they do comes from the skills the harness loads. A missing skill is not silent — the
`designer` returns `GATE: question` naming it — but for the others, check the list before a run rather than discovering
it mid-story. Installation (the plugin, the three repositories, the keys) is in
[`../../CONTRIBUTING.md#agent-runtime`](../../CONTRIBUTING.md#agent-runtime).

### The Superpowers plugin

| Agent | Skills it must be able to load |
| --- | --- |
| `product-manager` | `superpowers:brainstorming`, and the `prd` skill (which loads the rest) |
| `analyst` | `superpowers:brainstorming`, `superpowers:writing-plans` |
| `developer` | `superpowers:using-git-worktrees`, `superpowers:subagent-driven-development` (or `superpowers:executing-plans` when subagents are unavailable), `superpowers:test-driven-development`, `superpowers:verification-before-completion` |
| `reviewer` | `superpowers:receiving-code-review`, `superpowers:verification-before-completion` |
| `deployer` | none — it merges, waits, restarts a failed run and reports |

### The design skills

`designer` only, in this order:

| Skill | Role in the sequence |
| --- | --- |
| `ux-journey-architect` | reads the journey map and the personas the story's flow touches |
| `power-design` | applies the visual language and the project's tokens |
| `impeccable` | critiques the result, and ships the `impeccable` CLI the plans use (`impeccable detect`) |

Their output is governed by the prototype process (`UX-1`–`UX-5`) in
[`../references/engineering/web-principles.md`](../references/engineering/web-principles.md).

### Skills in this repository

`prd`, `story` and `ship-sprint` ship here and need no install; see [`../skills/README.md`](../skills/README.md).
`product-manager` also loads `prd`, and through it `grill-with-docs` (`grilling` and `domain-modeling`), installed in
the agent environment like the Superpowers skills.

## What a run also needs

Beyond the skills: story runs need a `gh` login that can read this repository and edit the board named by the profile's
`tracker.project`, the agents' API keys, and a profile with `platform: github` — an agent stops and asks when the
profile is missing or a value it needs is absent.
All of it is in [`../../CONTRIBUTING.md#agent-runtime`](../../CONTRIBUTING.md#agent-runtime), with the board and the
review loop in [`../../docs/agentic-workflow.md`](../../docs/agentic-workflow.md).

## When editing an agent

- **Edit the source, then render.** Change the file here and run `python3 .agents/scripts/render_agents.py`; never
  edit `.claude/agents/` or `.opencode/agents/`, which it overwrites. The `agents` CI check fails on a stale copy.
- **No model in the agent files.** OpenCode's models are in `opencode.jsonc`, Claude Code's in the profile's
  `agent_models.claude`, which the renderer writes into Claude Code's copy. The frontmatter keys are `name`,
  `description`, `subagent_only` and `permissions`; the renderer refuses any other.
- **Keep the prompt project-agnostic.** Repository values (paths, statuses, branch pattern, prototype directory) belong
  in [`../project-profile.yaml`](../project-profile.yaml); the static permissions are bound to the fixed layout
  (`docs/prd/`, `docs/prototype/`), not to profile values — see *Static permissions* in [`../README.md`](../README.md).
- **Keep the prompt harness-neutral.** A co-author trailer, a footer, a helper subagent's name or a model source
  differs per harness: it lives in [`../references/harnesses.md`](../references/harnesses.md), and the agent says
  "the trailer and footer that file defines". `check_agents.py` fails on a hard-coded one.
- **The repository wins.** `AGENTS.md`, the touched module's `AGENTS.md` and the approved prototype outrank an agent
  prompt; a rule that has to change for a repository belongs in those files.