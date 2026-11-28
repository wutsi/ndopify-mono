# Agentic workflow documentation — design

## Intent

A new human teammate should be able to clone the repo, set it up, and drive a story through the agent workflow —
board, agents, review loop — without reading the agent prompts first. Today that knowledge is scattered and partly
stale:

- `README.md` has an **AI Commands & Skills** section framed for Claude Code: commands and skills, no agents, no story
  lifecycle, no mention that the agents now run in OpenCode with per-agent models in `opencode.jsonc`.
- `CONTRIBUTING.md` stops at environment setup: a teammate never learns how work flows.
- `CLAUDE.md` is written for the agents; it does not describe the lifecycle and still opens with "guidance to Claude
  Code".
- `.claude/project-profile.md` holds the workflow values (statuses, plans, verification) but nothing human-facing
  points at it.
- The `/init-website`, `/init-partner-central`, `/init-esignature` and `/init-website-design` commands are superseded
  by the analyst → designer flow; they are the only reason README lists the third-party design skills.

## Goals

- One human-facing page that owns the workflow: `docs/agentic-workflow.md`.
- `README.md` stays product/architecture-facing, with a three-line "How we build" pointer.
- `CONTRIBUTING.md` stays setup-facing, gains the agent-runtime prerequisites, and links the workflow page.
- Remove the superseded slash commands and every doc reference to them.
- No contradiction between the human docs and the agent/Profile files.

## Non-goals

- No change to agent prompts, permissions, models or the workflow itself.
- No new tooling, no doc generator.
- No change to `DESIGN.md` or the committed prototypes.

## Approaches

- **A — fold the workflow into CONTRIBUTING.** One entry point, but the setup page doubles in length and mixes two
  jobs.
- **B — dedicated page (chosen).** `docs/agentic-workflow.md` owns the workflow; README and CONTRIBUTING link it. Each
  file keeps one job and the long content has a home that can grow.
- **C — thin pointers to CLAUDE.md.** No duplication, but CLAUDE.md is agent-directed and would have to serve two
  audiences.

## Decisions

1. **New page `docs/agentic-workflow.md`** covering, in order:
   - the board and its statuses (`Backlog → Triaged → Ready → In progress → In review → Done`), and that the agent
     moves the story, not the human;
   - the five agents in a table: role, model (from `opencode.jsonc`), and what each may and may not do;
   - the `story` skill commands (`groom`, `implement`, `review`, `merge`, `ship`) and `ship-sprint`;
   - the review loop: three rounds plus a final review, who fixes trivial vs substantive findings, that the reviewer
     never merges;
   - where the rules live: `CLAUDE.md`/`AGENTS.md`, each module's `CLAUDE.md`, `.claude/project-profile.md`;
   - how to add a story and the one-line answer to "what do I type?".
2. **Delete `.claude/commands/*.md`** (four files) and the empty directory. The prototypes they generated stay.
   `DESIGN.md` stays as the design-system reference. The developer's worktree copies are untouched.
3. **README**: replace "AI Commands & Skills" with "How we build" (three lines + link to the workflow page); drop the
   commands table and the third-party-skills table; keep the product, modules, architecture, Getting Started and
   license sections. Getting Started gets a one-line link to CONTRIBUTING for the full setup.
4. **CONTRIBUTING**: add an "Agent runtime" section (OpenCode install, `gh auth login` and board access,
   `DEEPSEEK_API_KEY` for the app, `MOONSHOT_API_KEY` for the reviewer) and a link to the workflow page. Keep the
   setup, external services, running and build sections as they are; the Conventions section already defers to
   `CLAUDE.md`.
5. **Fix the stale framing**: README, `CONTRIBUTING` and `CLAUDE.md` line 3 say OpenCode, noting the agent files are
   Claude Code compatible (`.claude/agents/`, `AGENTS.md` symlink). `CLAUDE.md`'s Repository Layout drops the
   `.claude/commands/` bullet.
6. **Source of truth**: the workflow page describes behaviour; `CLAUDE.md`, the agent files and `project-profile.md`
   stay authoritative for rules and values. The page links to them rather than copying their rules.

## File plan

| File | Change |
| --- | --- |
| `docs/agentic-workflow.md` | new |
| `README.md` | AI section replaced by "How we build"; two tables removed; Getting Started link |
| `CONTRIBUTING.md` | "Agent runtime" section; workflow link; OpenCode wording |
| `CLAUDE.md` | line 3 wording; drop the `.claude/commands/` bullet |
| `.claude/commands/*.md` | delete four files and the directory |
| `docs/superpowers/specs/2026-11-28-agentic-docs-design.md` | this design |

## Verification

- `grep` finds no remaining `/init-`, `.claude/commands`, or "Claude Code" framing (except the compatibility note).
- Every relative link in the edited files resolves.
- The agent table, statuses and commands match `.claude/agents/*.md`, `.claude/skills/*/SKILL.md` and
  `.claude/project-profile.md`.

## Left to the builder

- Exact prose and table layout of the new page.
- Whether the "How we build" pointer in README needs its own short code block.
