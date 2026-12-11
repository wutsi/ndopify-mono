# The agent kit

The agents, skills, rule sets and scripts that take a story from a PRD to a shipped change — how they work together
is [`WORKFLOW.md`](WORKFLOW.md). Everything here is harness-neutral: no file names a harness's directory or format,
and each harness reads it through a thin adapter.

This directory is vendored from [bir](https://github.com/wutsi/bir) at the version in `kit.lock`. **Never edit a kit
file here:** change it upstream and sync again — the sync refuses to overwrite a kit file that differs from its lock,
and the kit check reports it. The two files the project owns are `project-profile.yaml` and `kit.lock`.

## Layout

| Path | What | Read by |
| --- | --- | --- |
| [`WORKFLOW.md`](WORKFLOW.md) | the board, the agents, the commands, the review loop | you |
| [`agents/`](agents/README.md) | the agent sources: one prompt each, with a harness-neutral frontmatter | no harness directly: rendered (below) |
| [`skills/`](skills/README.md) | the skills (`SKILL.md` folders, the Agent Skills format) | OpenCode and Codex natively; Claude Code through `.claude/skills` |
| `references/` | the rule sets (`engineering/`), the GitHub API budget and [`harnesses.md`](references/harnesses.md) | the agents, through the profile's `references` |
| `scripts/` | `gh-board.sh` (the board snapshot), `render_agents.py`, `check_kit.py` | the agents; whoever edits an agent; CI |
| `agent-report.md` | the report every agent ends with | the agents and the orchestrator skills |
| `project-profile.schema.json` | the profile's JSON Schema | your editor, `check_kit.py` |
| `project-profile.yaml` | **project-owned:** board, branches, components, verify commands, models | the agents and skills |
| `kit.lock` | **project-owned, written by the sync:** the kit version and a checksum per kit file | the sync, `check_kit.py` |

The instructions every agent reads first are the repository's `AGENTS.md`, outside this directory; each `CLAUDE.md` is
the one-line import `@AGENTS.md`.

## Adapters

| Harness | Agents | Skills |
| --- | --- | --- |
| OpenCode | `.opencode/agents/` (rendered) | `.agents/skills/` |
| Claude Code | `.claude/agents/` (rendered) | `.claude/skills` → symlink to `../.agents/skills` |

The rendered agent files are committed, since each harness discovers agents in the tree; the sync renders them, and so
does:

```bash
python3 .agents/scripts/render_agents.py           # rewrites .opencode/agents/ and .claude/agents/
python3 .agents/scripts/render_agents.py --check   # nothing written, exit 1 when stale
python3 .agents/scripts/check_kit.py               # every kit invariant, the render and the lock included
```

The renderer maps the neutral frontmatter to each harness: `subagent_only` becomes OpenCode's `mode`, and the
`permissions` are copied for OpenCode and become `disallowedTools` on Claude Code for an action denied outright. What
holds on which harness is in [`references/harnesses.md`](references/harnesses.md#what-holds-where).

## The profile

`project-profile.yaml` holds the repository's values; the agent instructions are project-agnostic, and a project value
never goes in them. Its first line names [`project-profile.schema.json`](project-profile.schema.json), so an editor with
a YAML language server validates it as you type.

- **Precedence:** the repository's `AGENTS.md` and the touched module's win over the profile. The profile wins over the
  agents' generic defaults. An agent stops and asks when a value it needs is missing. Only `platform: github` (with
  `tracker.provider: github-projects`) is supported.
- **Models:** the agent sources never name a model. OpenCode reads them from `opencode.jsonc` (`agents.<id>.model`);
  Claude Code from `agent_models.claude`, which the renderer writes into each rendered agent.
- **Static permissions:** the layout is a fixed convention — PRDs in `docs/prd/<NNN>-<slug>/`, standing prototypes in
  `docs/prototype/<component>/` — so the agents' permission globs are constants: the product-manager's `edit`
  permission is bound to `docs/prd/`, the designer's to `docs/prototype/` and every PRD's `prototype/` folder. The
  analyst's `edit` is not path-bound.
