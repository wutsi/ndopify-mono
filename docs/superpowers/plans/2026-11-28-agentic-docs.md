# Agentic workflow documentation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give a human teammate one canonical page describing how work moves through the agents, keep README product-facing and CONTRIBUTING setup-facing, and delete the superseded `/init-*` commands.

**Architecture:** A new `docs/agentic-workflow.md` owns the process (board, agents, commands, review loop, rule locations). `README.md` shrinks its AI section to a pointer; `CONTRIBUTING.md` gains the agent-runtime prerequisites and a pointer; `CLAUDE.md` loses the command reference and its Claude-Code-only framing. The four command files are deleted.

**Tech Stack:** Markdown only. No code, no build impact.

**Spec:** `docs/superpowers/specs/2026-11-28-agentic-docs-design.md`

## Global Constraints

- Docs are in English; UI copy and e-mails stay French (do not translate anything in the product).
- Do not change agent prompts, permissions or models; `.claude/agents/*.md` and `opencode.jsonc` are read-only for this plan.
- Do not touch `DESIGN.md`, `modules/*/src/main/html/`, or any worktree under `.worktrees/`.
- Do not edit module `README.md` files; their CI badges must be preserved if ever touched.
- All links are relative to the file they live in.
- Status labels come from `.claude/project-profile.md`: Backlog, Triaged, Ready, In progress, In review, Done.
- Models come from `opencode.jsonc`: analyst/designer `deepseek/deepseek-flash#high`, developer/deployer `deepseek/deepseek-flash`, reviewer `moonshotai/kimi-k3.1-pro#high`.

## Review Focus

- A teammate reads "How we build" and dispatches `analyst`/`developer` directly instead of the `story` skill. The page must say, early, that `story <mode> <id>` is the entry point and list the modes.
- A stale `/init-*` or `.claude/commands/` reference survives the deletion. Grep the root docs for both after Task 5.
- The page contradicts `.claude/project-profile.md` or the agent files on statuses, commands, models or permissions. Task 6 diffs the page's tables against those sources.
- A teammate without `MOONSHOT_API_KEY` sends a review that fails on the reviewer's model. CONTRIBUTING must state the key and which agent needs it.
- Deleting the commands leaves a claim that the third-party design skills are "used by" them. Both tables leave README in Task 2.

---

### Task 1: Write `docs/agentic-workflow.md`

**Files:**
- Create: `docs/agentic-workflow.md`

**Interfaces:**
- Consumes: `opencode.jsonc` (`agents` block), `.claude/agents/*.md`, `.claude/skills/story/SKILL.md`, `.claude/skills/ship-sprint/SKILL.md`, `.claude/project-profile.md`.
- Produces: the page linked by `README.md` and `CONTRIBUTING.md` as `docs/agentic-workflow.md`.

- [ ] **Step 1: Create the page with these sections, in this order**

1. `# How we build` — one paragraph: every change is a story on the GitHub board; the five agents do the work; the human files and triages stories, answers gates, and approves prototypes.
2. `## The board` — a table of the six statuses and who moves each: human files (Backlog) and moves to Triaged; `analyst` moves to Ready; `developer` opens the PR (In progress → In review); `deployer` moves to Done. State that the `story` skill performs the moves from the profile's labels and never hardcodes them.
3. `## The agents` — a table with columns Agent, Role, Model, May / may not:
   - `analyst` — enriches the story, has the UI prototype built, writes the plan, pushes it to the default branch — may launch only `designer`.
   - `designer` — builds the static prototype — writes only under the module's `src/main/html/`; no production code, no git, no issue edits.
   - `developer` — implements the plan on the story branch, with tests, opens the PR, fixes substantive review findings — cannot merge, review or close the PR.
   - `reviewer` — reviews the PR, fixes trivial findings, hands substantive ones to the developer, approves — never merges, never force-pushes.
   - `deployer` — merges the approved PR, waits for deployment, closes the story, moves it to Done — does not edit files or push.
   Add one line: `designer` is dispatched by `analyst`, never by the teammate.
4. `## Running it` — the commands exactly as the skill defines them: `story groom <story-id>`, `story implement <story-id>` (`push` is an alias), `story review <pr-number>`, `story merge <pr-number>`, `story ship <story-id>` (`--to-review` stops at the approved PR), and `ship-sprint` for every Ready story. Give the literal prompt `Run the story skill for ship <id>`.
5. `## The review loop` — three rounds plus one final review; the reviewer fixes trivial findings itself and hands substantive ones to the developer; one fixer per pass; approval is on the PR head with green checks; the merge belongs to `deployer`.
6. `## Where the rules live` — root `CLAUDE.md` (and its `AGENTS.md` symlink), each module's `CLAUDE.md`, `.claude/project-profile.md` (statuses, plan location, verification command), `.claude/agents/*.md` (prompts and permissions), `.claude/agent-report.md` (report format). Say they win over this page.
7. `## What you still do yourself` — file and triage stories, answer `GATE: question` and approve `GATE: prototype`, decide product questions the agents escalate, and choose when to ship.

- [ ] **Step 2: Check the tables against their sources**

Run:
```bash
grep -n '"model"' opencode.jsonc
grep -n '^mode:' .claude/agents/*.md
grep -n 'backlog\|triaged\|ready\|in_progress\|review\|done' .claude/project-profile.md | head
```
Expected: the model column matches `opencode.jsonc`, the five agents match the files, and the six status labels match the profile.

- [ ] **Step 3: Check the links resolve**

Run:
```bash
f=docs/agentic-workflow.md; d=$(dirname "$f")
grep -oE '\]\([^)#]+\)' "$f" | sed 's/^](//;s/)$//' | while read -r l; do
  case "$l" in http*|mailto:*) ;; *) test -e "$d/$l" || echo "MISSING $l";; esac
done
```
Expected: no `MISSING` output.

---

### Task 2: Rework README's AI section

**Files:**
- Modify: `README.md:145-175` (the `## AI Commands & Skills` section)

**Interfaces:**
- Consumes: `docs/agentic-workflow.md` from Task 1.
- Produces: a README with no `/init-*` or third-party-skill tables.

- [ ] **Step 1: Replace the whole `## AI Commands & Skills` section**

Keep only:
- a `## How we build` heading and three or four lines: every change is a story on the board; five agents (`analyst`, `designer`, `developer`, `reviewer`, `deployer`) run the lifecycle through the `story` skill; the agent definitions live in [`.claude/`](.claude) and their models in [`opencode.jsonc`](opencode.jsonc);
- one link: `See [docs/agentic-workflow.md](docs/agentic-workflow.md) for the board, the agents and the review loop.`

Delete the `/init-*` table, the "Skills" table's duplication, the "Third-party skills" paragraph and table, and the "AI tooling for Claude Code" sentence (their content moves to Task 1 or is obsolete).

- [ ] **Step 2: Add the CONTRIBUTING pointer to Getting Started**

At the end of `## Getting Started`, add one line: `Full local setup — database, Mailpit, the agent runtime and API keys — is in [CONTRIBUTING.md](CONTRIBUTING.md).`

- [ ] **Step 3: Verify**

Run:
```bash
grep -n 'init-\|Claude Code\|third-party' README.md
```
Expected: no output.

Run:
```bash
grep -n 'agentic-workflow.md\|How we build\|CONTRIBUTING.md' README.md
```
Expected: the new heading, the workflow link, and the CONTRIBUTING link.

---

### Task 3: Add the agent runtime to CONTRIBUTING

**Files:**
- Modify: `CONTRIBUTING.md` (insert after `## Environment variables`, before `## External services`)

**Interfaces:**
- Consumes: `docs/agentic-workflow.md`, `opencode.jsonc`, `CLAUDE.md`.
- Produces: the setup steps a teammate needs before running an agent.

- [ ] **Step 1: Insert `## Agent runtime` with these points**

- Install [OpenCode](https://opencode.ai) with the `superpowers` plugin, as the global config does.
- `gh auth login` for the account that can read the repo and edit the `ndopify` project board (the agents use `gh`).
- `DEEPSEEK_API_KEY` for the application and the analyst/designer/developer/deployer agents (already documented above).
- `MOONSHOT_API_KEY` for the reviewer agent's `moonshotai` provider; a review fails to start without it.
- The agent prompts live in `.claude/agents/` (shared with Claude Code through the `AGENTS.md` and `.opencode` symlinks); their models are set in `opencode.jsonc`, not in the Markdown files.
- Link: `See [docs/agentic-workflow.md](docs/agentic-workflow.md) for the board and the commands.`

- [ ] **Step 2: Verify**

Run:
```bash
grep -n 'Agent runtime\|MOONSHOT_API_KEY\|agentic-workflow.md\|gh auth login' CONTRIBUTING.md
```
Expected: one hit per item.

---

### Task 4: Update CLAUDE.md

**Files:**
- Modify: `CLAUDE.md:3` and the `.claude/commands/` bullet in Repository Layout (around line 46)

**Interfaces:**
- Consumes: the new page.
- Produces: no command reference in the agent instructions.

- [ ] **Step 1: Reword the opening**

Replace "This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository." with a line naming the coding agents (OpenCode, or Claude Code) and noting that the agent files are shared.

- [ ] **Step 2: Replace the `.claude/commands/` bullet**

Delete the bullet describing `/init-partner-central`, `/init-esignature`, `/init-website`, `/init-website-design`. Keep the `.claude/skills/` and `.claude/agents/` description; add `docs/agentic-workflow.md` as the human-facing workflow page.

- [ ] **Step 3: Verify**

Run:
```bash
grep -n 'init-\|commands\|Claude Code' CLAUDE.md
```
Expected: only the compatibility mention of Claude Code; no `/init-*` and no `.claude/commands/`.

---

### Task 5: Delete the commands

**Files:**
- Delete: `.claude/commands/init-esignature.md`, `.claude/commands/init-partner-central.md`, `.claude/commands/init-website-design.md`, `.claude/commands/init-website.md`

**Interfaces:**
- Consumes: nothing.
- Produces: no `.claude/commands/` directory.

- [ ] **Step 1: Delete the files and the directory**

Run:
```bash
rm .claude/commands/init-esignature.md .claude/commands/init-partner-central.md \
   .claude/commands/init-website-design.md .claude/commands/init-website.md
rmdir .claude/commands
```

- [ ] **Step 2: Verify nothing references them**

Run:
```bash
grep -rn -E 'init-website|init-partner-central|init-esignature|\.claude/commands' \
  README.md CONTRIBUTING.md CLAUDE.md docs/agentic-workflow.md .claude/agents .claude/skills 2>/dev/null
```
Expected: no output.

- [ ] **Step 3: Verify the directory is gone**

Run:
```bash
test ! -e .claude/commands && echo gone
```
Expected: `gone`.

---

### Task 6: Whole-change consistency check

**Files:**
- Read only: `README.md`, `CONTRIBUTING.md`, `CLAUDE.md`, `docs/agentic-workflow.md`, `.claude/agents/*.md`, `.claude/project-profile.md`, `opencode.jsonc`

- [ ] **Step 1: Grep the root docs for stale strings**

Run:
```bash
grep -n -E 'init-website|init-partner-central|init-esignature|\.claude/commands' README.md CONTRIBUTING.md CLAUDE.md docs/agentic-workflow.md
```
Expected: no output.

- [ ] **Step 2: Check the workflow page against the sources**

Compare the agent table with `.claude/agents/*.md` (names, modes, may/may not) and `opencode.jsonc` (models); compare the six statuses with `.claude/project-profile.md`; compare the command list with `.claude/skills/story/SKILL.md` and `.claude/skills/ship-sprint/SKILL.md`. Fix the page, not the sources, on any mismatch.

- [ ] **Step 3: Check the links in the edited files**

Run:
```bash
for f in README.md CONTRIBUTING.md CLAUDE.md docs/agentic-workflow.md; do
  echo "== $f"
  d=$(dirname "$f")
  grep -oE '\]\([^)#]+\)' "$f" | sed 's/^](//;s/)$//' | while read -r l; do
    case "$l" in http*|mailto:*) ;; *) test -e "$d/$l" || echo "MISSING $l in $f";; esac
  done
done
```
Expected: no `MISSING` lines.

- [ ] **Step 4: Review the diff**

Run:
```bash
git status --short
git diff --stat
```
Expected: `README.md`, `CONTRIBUTING.md`, `CLAUDE.md`, `docs/agentic-workflow.md` (new), the deletions, and the earlier `opencode.jsonc` / `.claude/agents/*.md` / design-doc changes already in the tree.

- [ ] **Step 5: Stop — do not commit**

Do not commit or open a PR: the user decides when the docs change and the already-uncommitted agent-model change ship. Report the files changed and the verification output.
