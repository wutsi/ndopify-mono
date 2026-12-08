# The operator CLI ships its agent skill

**Date:** 2026-12-07 · **PRD:** PRD-002 · **Epic:** #609 · **Story:** #618 · **Status:** approved

**Decision:** approach B — a `ndopify skill install` command writes a `SKILL.md` embedded in the CLI jar.

## Intent

An operator drives a coding agent through an investigation: the agent asks `ndopify` for records and reads the JSON.
Installing the binary alone does not tell the agent that the tool exists, what it may ask, or what not to do with the
key. The skill teaches it; having the CLI write it keeps the two in lockstep.

## Goals

- After `ndopify skill install`, a coding agent (Claude Code, OpenCode, any harness reading `SKILL.md`) finds and uses
  the CLI.
- The skill names exactly the commands the installed CLI offers.
- One local step, no network beyond the existing binary install.

## Non-goals

- No MCP server and no product AI assistant (PRD-002 non-goals).
- No detection beyond the known harness directories, and no shell-profile or agent-config edits.
- No change to authentication, tenancy or the read commands.

## Anti-goals

- A skill that teaches the agent to read, echo or log the key.
- A skill that invites a bulk export.
- A skill that drifts from the CLI it ships with.

## Constraints

- The CLI's rules hold: compact JSON on stdout by default, one `ndopify: …` line on stderr on failure, exit 0/1, no
  prompt, pager or colour. English, like the rest of the CLI.
- Data flow decision (a): the agent may read what the admin key reads; the skill narrows queries and forbids dumping.
- No new dependency and no change to the shaded-jar packaging.

## The command

`ndopify skill install [--dir <path>]`

- `--dir <path>` installs there only.
- Without it, detect the harness roots that exist — `~/.claude/skills` and `${XDG_CONFIG_HOME:-$HOME/.config}/opencode/skills`
  — and write `<root>/ndopify/SKILL.md` into each one found.
- No root found: one `ndopify: …` line on stderr, exit 1, naming `--dir`.
- An existing file is overwritten: the `SKILL.md` is a generated artifact owned by the CLI, and a stale one must not
  survive an upgrade.
- Standard output: `{"installed":["<path>", …]}`; `--pretty` prints one human line per path.
- `ndopify skill` with no subcommand is a usage error, exit 1.

## The skill

`modules/ndopify-cli/src/main/resources/skills/ndopify/SKILL.md`, loaded from the jar.

- Frontmatter: `name: ndopify`, and a `description` that triggers on questions about ndopify tenant data when the CLI
  is installed.
- Body: what the CLI is; configuration (`NDOPIFY_SERVER_URL`, `NDOPIFY_API_KEY`, presence only); the command reference
  as implemented by #611 and #612 (`whoami`, `key`, `search`, `get`); the investigation loop (prove the key with
  `whoami`, search narrowly, follow ids with `get`, answer with ids); the output contract; the safety rules (never
  read, echo or paste the key; never list or page the whole tenant; one tenant per key; no identity documents or
  signature evidence; no writes).

## Packaging

The skill rides inside the shaded jar as a classpath resource: `install.sh`, the release archive and the main workflow
do not change.

## Story

Filed in Backlog as story #618, the last slice of epic #609, ordered after #612. Groomed once #612 lands, when the
command set is fixed. `modules/ndopify-cli/CLAUDE.md` gains one rule: a change to a command updates the skill.

## Left to the builder

- The detection list and `--dir` edge cases.
- The skill's final wording against #611 and #612's real grammar.
- Tests: the argument router, the install paths, the embedded resource and its frontmatter, and the key-sentinel rule.
