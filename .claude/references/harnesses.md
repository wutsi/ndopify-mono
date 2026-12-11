# Harnesses

The agents and skills run on more than one harness. Nothing in an agent or a skill names one: every value that differs
between harnesses is here, and the dispatcher tells each agent which harness and model it runs on.

## What the dispatcher passes

The `story` and `ship-sprint` skills, which dispatch the analyst, developer, reviewer and deployer, add two lines to the dispatch
prompt. The designer writes no commit or comment, so its dispatchers pass neither:

```text
Harness: <id>
Model: <provider/model>
```

- `Harness` is the dispatcher's own harness: its id in the table below, the same key as the profile's
  `agent_models.<harness>`.
- `Model` is the model the dispatcher passes for that agent: the profile's `agent_models.<harness>.<agent>` written as
  `anthropic/<value>` under Claude Code, or the agent's `model` in `opencode.jsonc` under OpenCode. For `inherit`, or
  when no entry exists, it is the dispatcher's own model when it knows it, else `unknown`.

An agent started by hand gets neither line: it writes the harness and model it is certain of, otherwise `unknown`.
Never copy an example value, and never guess.

## The harnesses

| | `opencode` | `claude` |
|---|---|---|
| Name in a footer | OpenCode | Claude Code |
| Co-author trailer | `Co-authored-by: OpenCode <noreply@opencode.ai>` | `Co-authored-by: Claude <noreply@anthropic.com>` |
| Model source | `opencode.jsonc` (`agents.<agent>.model`) | the profile's `agent_models.claude.<agent>` |
| General-purpose helper subagent | `general` | `general-purpose` |
| Read-only explore subagent | `explore` | `Explore` |
| Background shell (the sprint alarm) | `shell` with `background: true` | `Bash` with `run_in_background: true` |
| Nesting limit | `experimental.subagent_depth` in `opencode.jsonc`, default 1 | no setting; the agent's `tools:` must allow dispatch |
| Agent frontmatter `permissions:` | enforced | not read (its format takes `tools:`): instructions only |

The agent files keep OpenCode's `permissions:` block. On Claude Code those limits hold only as instructions. The
limits that matter most — nothing reaches the default branch without a reviewed pull request, no force-push — belong
in the repository's GitHub rules, which hold on every harness.

## Nesting

The orchestrator skills dispatch the phase agents, and a phase agent may dispatch its own helpers (the developer's
implementation agents, the analyst's designer): two levels below the main session, for `story` and `ship-sprint`
alike. A harness with a nesting limit needs it at 2 or more; OpenCode's default of 1 forbids the helpers.

## Attribution

Every commit, pull request, review, review reply and comment an agent writes says which agent wrote it, on which
harness and with which model. A GitHub body with no footer is a human's.

- **A commit** ends with one trailer paragraph: the harness's co-author trailer, then `AI-Agent: <agent>`,
  `AI-Harness: <id>` and `AI-Model: <provider/model>`:

  ```bash
  git commit -m "<subject>" -m $'<co-author trailer>\nAI-Agent: <agent>\nAI-Harness: <id>\nAI-Model: <provider/model>'
  ```

- **A GitHub body** — a pull request, a review, a review reply, a PR or story comment — ends with this footer. Inline
  review comments belong to the review whose body carries it, so they do not repeat it. The orchestrators find an
  agent's comment by its `ai-agent: <agent>` marker, so the HTML comment keeps that exact form:

  ```text
  ---
  🤖 <agent> · <provider/model> · via <harness name>
  <!-- ai-agent: <agent>; ai-model: <provider/model>; ai-harness: <id> -->
  ```

- **A skill run in the session** (`prd-to-story`, `prd`) names the session's agent, never the skill.
