# How we build

Every change is a story on the `ndopify` GitHub board, taken from its PRD to In Testing by six agents and to Done once
you have tested it. The agents, skills and rule sets are the [bir](https://github.com/wutsi/bir) kit, installed once per machine at
`~/.bir` and shared by every repository — none of it is copied here; **how the workflow runs — the board, the
commands, the review loop, attribution, what you still do yourself — is
[bir's `WORKFLOW.md`](https://github.com/wutsi/bir/blob/main/kit/WORKFLOW.md).** This page holds only what is ndopify's: the board's labels, the
models, and the GitHub rules. `.github/tools/check_agents.py` checks both tables against the profile and
`opencode.jsonc`.

## The board

| Status | Who moves it | What it means |
| --- | --- | --- |
| Backlog | you | the story is filed |
| Triaged | you | the story is worth grooming |
| Ready | `analyst` | enriched, prototype approved for a UI story, plan on the `design` branch |
| In progress | `developer` | the story branch is being worked |
| In review | `developer` | the pull request is open and references the story |
| Deploying | `deployer` | merged; waiting for the deployment workflow to finish |
| In Testing | `deployer` | merged, deployed and the issue closed — waiting for your QA |
| Done | you | the QA passed |

## The agents

| Agent | Role | Model | May / may not |
| --- | --- | --- | --- |
| `product-manager` | Writes the PRD, and has the UI prototype built for a UI feature | `deepseek/deepseek-flash#high` | may edit only `docs/prd/`, run shell commands, and launch only `designer`; never files the story, writes production code or a plan |
| `analyst` | Enriches the story, has the UI prototype built, writes the plan, publishes it to the `design` branch | `deepseek/deepseek-flash#high` | may edit, run shell commands, and launch only the `designer`; never implements the story |
| `designer` | Builds or updates the static prototype | `deepseek/deepseek-flash#high` | writes only under `prototype.dir` or a PRD's `prototype/`; no production code, no git, no issue edits; launched by the analyst or the product-manager, never by you |
| `developer` | Implements the plan on the story branch with tests, opens the pull request, fixes substantive review findings | `deepseek/deepseek-flash#high` | may edit, run shell commands, launch `general` and `explore`; cannot merge, review or close the pull request |
| `reviewer` | Reviews the pull request and fixes the trivial findings itself, or hands the whole pass to the developer when any finding is substantive | `deepseek/deepseek-v4-pro#high` | may edit and run shell commands, may launch `explore`; never opens or closes a pull request or issue, never merges, never force-pushes — it merges the default branch instead of rebasing |
| `deployer` | Merges the approved pull request, moves the card to Deploying, waits for its deployment (restarting a failed run up to twice), closes the story, moves it to In Testing; resolves a mechanical conflict and sends the pull request back to review | `deepseek/deepseek-flash` | may edit only the conflict-resolution allowlist (both `MEMORY.md` lessons, a file CI regenerates — the profile's `conflicts.generated`) and push only the story's branch — never the default branch, never force; no pull-request creation, never merges a head no review approved, never moves a story to Done |

The *May / may not* column is enforced by each agent's frontmatter on OpenCode and is instructions on Claude Code. On
GitHub, the `protect-main-branch` ruleset blocks force-pushes to and deletion of `main` on every harness; nothing more
is enforced there — every agent acts as the same GitHub user, so an approval or a per-agent limit cannot be. See
[*What holds where*](https://github.com/wutsi/bir/blob/main/kit/references/harnesses.md#what-holds-where).

Models are set in [`opencode.jsonc`](../opencode.jsonc) under `agents` for OpenCode, and in the profile's `agent_models.claude`
([`.agents/project-profile.yaml`](../.agents/project-profile.yaml)) for Claude Code (passed at dispatch) — never in the
agent sources; the keys each agent needs are in [CONTRIBUTING.md](../CONTRIBUTING.md#agent-runtime).

## Updating the kit

The kit is never edited here: change it in bir and release it. Every machine picks the release up with
`update`; this repository changes only when it needs a newer kit (`kit.min_version` in the profile).

```bash
python3 ~/.bir/tools/bir.py update                # the newest bir release, agents re-rendered
python3 ~/.bir/tools/bir.py doctor .              # installed state, missing skills, this repository's fit
python3 .github/tools/check_agents.py             # the kit's checks and this repository's (CI runs it too)
```
