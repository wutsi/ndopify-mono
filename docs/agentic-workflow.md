# How we build

Every change is a story on the `ndopify` GitHub board, taken from its PRD to Done by ten agents. `bir` is the one
you talk to; it dispatches the other nine, and you check what its `tester` could not. On request, `bir` also dispatches
the `presenter` to record a demo video, published per the profile's `demo.publish`. The agents, skills and rule sets
are the [bir](https://github.com/wutsi/bir) kit, installed once per machine at
`~/.bir` and shared by every repository — none of it is copied here; **how the workflow runs — the board, the
commands, the review loop, attribution, what you still do yourself — is
[bir's `WORKFLOW.md`](https://github.com/wutsi/bir/blob/main/kit/WORKFLOW.md).** This page holds only what is ndopify's: the board's labels, the
models, and the GitHub rules.

## The board

The labels are the profile's ([`tracker.statuses`](../.agents/project-profile.yaml)): Backlog, Triaged, Ready, In progress,
In review, Deploying, In Testing, Done. Who moves a story to each one, and what it means, is
[bir's *The board*](https://github.com/wutsi/bir/blob/main/kit/WORKFLOW.md#the-board).

## The agents

What each agent does and may do — roles, permissions, what holds on which harness — is
[bir's `WORKFLOW.md`](https://github.com/wutsi/bir/blob/main/kit/WORKFLOW.md#the-agents); it is not restated here, so it
cannot drift. Only the models are ndopify's:

| Agent | Model on OpenCode |
| --- | --- |
| `product` | `deepseek/deepseek-flash#high` |
| `analyst` | `deepseek/deepseek-flash#high` |
| `designer` | `deepseek/deepseek-flash#high` |
| `developer` | `deepseek/deepseek-flash#high` |
| `reviewer` | `deepseek/deepseek-v4-pro#high` |
| `deployer` | `deepseek/deepseek-flash` |
| `tester` | `deepseek/deepseek-flash#high` |
| `presenter` | `deepseek/deepseek-flash` |
| `investigator` | `deepseek/deepseek-v4-pro#high` |
| `bir` | `deepseek/deepseek-flash` |

They are set in [`opencode.jsonc`](../opencode.jsonc) under `agents` — never in the agent sources; this table mirrors
it. That file also sets each agent's `mode`: `primary` for `bir`, `subagent` for the others.
On Claude Code the profile sets no `agent_models.claude`, so every agent runs on the session's model; add one there
(passed at dispatch) to pin them. The keys each agent needs are in [CONTRIBUTING.md](../CONTRIBUTING.md#agent-runtime).

On GitHub, the `protect-main-branch` ruleset blocks force-pushes to and deletion of `main` on every harness; nothing more
is enforced there — every agent acts as the same GitHub user, so an approval or a per-agent limit cannot be.

## Updating the kit

The kit is never edited here: change it in bir and release it. Every machine picks the release up with
`update`; this repository changes only when it needs a newer kit (`kit.min_version` in the profile).

```bash
python3 ~/.bir/tools/bir.py update                # the newest bir release, agents re-rendered
python3 ~/.bir/tools/bir.py doctor .              # installed state, missing skills, this repository's fit
```
