# How we build

Every change is a story on the GitHub board, and six agents take it from the feature's product definition to In
Testing — and to Done once you have tested it. The `product-manager` writes the PRD (and has its UI prototype built)
before the story; the story agents then take it from Backlog or Triaged. You file and triage the story, answer the
questions the agents raise, approve the PRD and the prototype, and decide when to ship. You do not write the plan,
the code or the review yourself unless you choose to.

For a single story, the entry point is the `story` skill; a whole sprint uses `ship-sprint`. Do not dispatch
`analyst`, `developer`, `reviewer` or `deployer` directly — they rely on the skill to pass the mode, the id and the
repository path. `product-manager` is the exception: invoke it directly for a feature's PRD. What each skill does is in [`.agents/skills/README.md`](../.agents/skills/README.md).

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

The `story` skill reads the labels from [`.agents/project-profile.yaml`](../.agents/project-profile.yaml) and never
hardcodes a board, a field id or a status label. Triage stays yours: a story may be groomed from Backlog directly or from
Triaged, and the analyst moves it to Ready.

To file a story: create an issue with a title and a paragraph, add it to the `ndopify` project, and leave it in
Backlog. Groom it from there, or move it to Triaged first when you want to mark it as worth grooming — the analyst then
rewrites the body, asks its questions, adds the acceptance criteria and the `UI: yes|no` flag, and has the prototype
built when the story changes UI.

A feature that needs a product description first goes through the `product-manager` agent: it runs the `prd` skill and
creates `docs/prd/<NNN>-<slug>/`, then — for a `UI: yes` feature — has the designer build and approve `prototype/` in
that folder. The story cites `PRD-NNN`, and the analyst reuses the approved prototype instead of dispatching the
designer again — except for a screen or a state the prototype does not show, which the designer adds as a delta. When
the PRD is several stories, the `prd-to-story` skill cuts it into an epic and its vertical-slice sub-issues, all
filed in Backlog for you to triage.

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
[*What holds where*](../.agents/references/harnesses.md#what-holds-where).

Models are set in [`opencode.jsonc`](../opencode.jsonc) under `agents` for OpenCode, and in the profile's `agent_models.claude`
([`.agents/project-profile.yaml`](../.agents/project-profile.yaml)) for Claude Code (written into its rendered agents) — never in the agent sources; the keys
each agent needs are in [CONTRIBUTING.md](../CONTRIBUTING.md#agent-runtime).

The `designer` runs three design skills in sequence — the journey, the visual language, then its own critique; the
skills each agent needs, and where they are installed, are in
[`.agents/agents/README.md`](../.agents/agents/README.md#required-skills). Their output is governed by the prototype
process (`UX-1`–`UX-5`) in
[.agents/references/engineering/web-principles.md](../.agents/references/engineering/web-principles.md): the
journey, the states and the critique are part of the gate, not a suggestion.

## Running it

| Command | Agent | What it does |
| --- | --- | --- |
| `Run the product-manager for <feature>` | `product-manager` (with `designer` for UI) | PRD in `docs/prd/<NNN>-<slug>/` with its approved prototype; then file the story citing `PRD-NNN` |
| `story groom <story-id>` | `analyst` (with `designer` for UI) | Backlog/Triaged → Ready: enriched story, approved prototype, plan on the `design` branch |
| `story implement <story-id>` | `developer` | Ready → In review: branch, code, tests, pull request (`story push` is an alias) |
| `story review <pr-number>` | `reviewer` | the review loop on the pull request |
| `story merge <pr-number>` | `deployer` | merge (In review → Deploying), wait for deployment (restarting a failed run up to twice), close the story, In Testing — or hand it back: a mechanical conflict resolved (`NEXT: review`) or a semantic one left to the author (`NEXT: implement`) |
| `story ship <story-id>` | developer → reviewer → deployer | the whole chain |
| `story ship <story-id> --to-review` | developer → reviewer | stops at the approved pull request |
| `ship-sprint` | — | every story in Ready (or the ids you pass), up to the profile's `sprint.lanes` in parallel under the story locks (`components[].locks`: one story per lock, such as the server's database), one merge at a time; the queue lives in `docs/superpowers/sprints/` (it dispatches each lane's developer and reviewer, and the deployer, itself; it needs background subagents at the root and a background-shell alarm) |

The literal prompt is enough:

```text
Run the story skill for ship <story-id>
```

## The review loop

At most three review rounds, then one final review. The reviewer approves the pull request's head when it finds
nothing. A pass where every finding is trivial (a missing test for defined behavior, formatting, a comment, a label,
an obvious guard) is fixed by the reviewer itself. A pass with any substantive finding (behavior, contracts,
migrations, architecture, tenancy, security, performance, a plan deviation) is handed to the developer, who fixes the
whole pass — the reviewer changes nothing on it. One fixer per pass, so two sessions never write the branch between
reviews, and a handed-off pass costs a round. Approval is on the head with every check green; the reviewer never
merges — that is the deployer's step.

A fix pass never rebases: it merges the default branch into the story branch and pushes plainly, so the branch's
history is never rewritten, and a conflicting merge is the author's to resolve. A head moved by a
conflict-resolution merge — the deployer's `Conflict-Pass` commit or the author's `chore: merge` — is re-reviewed under
the same round label, not a new round. A conflict the deployer cannot resolve mechanically comes back to the author;
one it can resolve goes straight back to review.

## Attribution

Every commit, pull request, review and comment an agent writes is attributable: a commit ends with the harness's
co-author trailer plus `AI-Agent`, `AI-Harness` and `AI-Model`, and a GitHub body ends with a footer naming the agent,
the model and the harness (with the same values in an HTML comment). A comment with neither is a human's. The `story`
skill tells each agent its harness and model when it dispatches it; the trailers, the footer and the per-harness values
are in [`.agents/references/harnesses.md`](../.agents/references/harnesses.md).

## Where the rules live

These win over this page:

- [`AGENTS.md`](../AGENTS.md) — the repository instructions (`CLAUDE.md` only imports it, for Claude Code);
- each touched module's `AGENTS.md` — its structure, tests and conventions;
- [`.agents/project-profile.yaml`](../.agents/project-profile.yaml) — the board labels, the plan location, the components
  with their `verify` commands, dependencies and locks, the branch pattern and the registered reference documents;
- [`.agents/references/engineering/`](../.agents/references/engineering) — the project-agnostic rule sets reviews cite
  by ID (coding, security, tenancy, API & data, web & UX, operations, privacy);
- [`.agents/agents/`](../.agents/agents) — the agents' sources, rendered per harness (`.agents/README.md`);
- [`.agents/agent-report.md`](../.agents/agent-report.md) — the report format every agent ends with.

Below all of them: [`MEMORY.md`](../MEMORY.md) — the lessons with no other home.

## What you still do yourself

- file and triage stories, and keep the board honest;
- run the QA on a story in In Testing and move it to Done once it passes. When it fails, the story is not Done: leave
  its card in In Testing, file the failure as a new story that cites the original and the failing scenario, and let it
  go through groom → implement → review → merge. The deployer removed the original's branch and merged its pull
  request, so a second merge cannot reuse them; when the fix ships, move the original to Done;
- prune `MEMORY.md` at `Done`: promote an entry that generalises, delete the one that went stale;
- answer `GATE: question` (a product or plan decision), approve the PRD, and approve `GATE: prototype` after reviewing
  the changed paths;
- decide the product questions the agents escalate, one at a time;
- choose when to `ship` or to `ship-sprint`; if the final review is blocked, fix its findings (or run
  `story implement <id>`, the only mode that addresses a final review) and rerun `story review <pr-number>`, which
  starts a new count.
