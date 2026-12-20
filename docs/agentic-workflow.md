# How we build

Every change is a story on the `ndopify` GitHub board, taken from its PRD to In Testing by seven agents and to Done once
you have tested it. The agents, skills and rule sets are the [bir](https://github.com/wutsi/bir) kit, installed once per machine at
`~/.bir` and shared by every repository — none of it is copied here; **how the workflow runs — the board, the
commands, the review loop, attribution, what you still do yourself — is
[bir's `WORKFLOW.md`](https://github.com/wutsi/bir/blob/main/kit/WORKFLOW.md).** This page holds only what is ndopify's: the board's labels, the
models, and the GitHub rules.

## The board

| Status | Who moves it | What it means |
| --- | --- | --- |
| Backlog | you | the story is filed |
| Triaged | you | the story is worth grooming |
| Ready | `analyst` | enriched, prototype approved for a UI story, plan on the `bir` branch |
| In progress | `developer` | the story branch is being worked |
| In review | `developer` | the pull request is open and references the story |
| Deploying | `deployer` | merged; waiting for the deployment workflow to finish |
| In Testing | `deployer` | merged, deployed and the issue closed — waiting for your QA |
| Done | you | the QA passed |

## The agents

| Agent | Role | Model | May / may not |
| --- | --- | --- | --- |
| `product` | Writes the PRD, and has the UI prototype built for a UI feature | `deepseek/deepseek-flash#high` | may edit only `.bir/prd/`, run shell commands, and launch only `designer`; never files the story, writes production code or a plan |
| `analyst` | Enriches the story, has the UI prototype built, writes the plan, publishes it to the `bir` branch | `deepseek/deepseek-flash#high` | may edit, run shell commands, and launch only the `designer`; never implements the story |
| `designer` | Builds or updates the static prototype | `deepseek/deepseek-flash#high` | writes only a PRD's `prototype/` (`.bir/prd/<NNN>-<slug>/prototype/`); no production code, no git, no issue edits, no questions; launched by the analyst or `product`, never by you |
| `developer` | Implements the plan on the story branch with tests, opens the pull request, fixes every review finding | `deepseek/deepseek-flash#high` | may edit, run shell commands, launch `general` and `explore`; cannot merge, review or close the pull request |
| `reviewer` | Reviews the pull request against the story, plan and rules, posts its findings for the developer, approves the head once it has none | `deepseek/deepseek-v4-pro#high` | never edits, commits, pushes or merges — not even a trivial fix; never opens or closes a pull request or issue |
| `deployer` | Merges the approved pull request, moves the card to Deploying, waits for its deployment (restarting a failed run up to twice), closes the story, moves it to In Testing; resolves a mechanical conflict and sends the pull request back to review | `deepseek/deepseek-flash` | may edit only the conflict-resolution allowlist (both `MEMORY.md` lessons, a file CI regenerates — the profile's `conflicts.generated`) and push only the story's branch — never the default branch, never force; no pull-request creation, never merges a head no review approved, never moves a story to Done |
| `presenter` | Replays the plan's manual QA scripts from the pull request head against the `ndopify-demo` mock and posts them on the story as screenshots (`demo.auto`: before every merge) — a walkthrough, never a verification | `deepseek/deepseek-flash` | may edit only `.bir/demos/`; never edits, moves or closes an issue, never reviews, merges or opens a pull request |

The *May / may not* column is enforced by each agent's frontmatter on OpenCode and is instructions on Claude Code. On
GitHub, the `protect-main-branch` ruleset blocks force-pushes to and deletion of `main` on every harness; nothing more
is enforced there — every agent acts as the same GitHub user, so an approval or a per-agent limit cannot be. See
[*What holds where*](https://github.com/wutsi/bir/blob/main/kit/references/harnesses.md#what-holds-where).

Models are set in [`opencode.jsonc`](../opencode.jsonc) under `agents` for OpenCode — never in the agent sources. On
Claude Code the profile sets no `agent_models.claude`, so every agent runs on the session's model; add one there
(passed at dispatch) to pin them. The keys each agent needs are in [CONTRIBUTING.md](../CONTRIBUTING.md#agent-runtime).

## Updating the kit

The kit is never edited here: change it in bir and release it. Every machine picks the release up with
`update`; this repository changes only when it needs a newer kit (`kit.min_version` in the profile).

```bash
python3 ~/.bir/tools/bir.py update                # the newest bir release, agents re-rendered
python3 ~/.bir/tools/bir.py doctor .              # installed state, missing skills, this repository's fit
```
