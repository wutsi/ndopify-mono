# How the agents build

Every change is a story on a GitHub Projects board, and six agents take it from the feature's product definition to
the testing status — and to done once you have tested it. The `product-manager` writes the PRD (and has its UI
prototype built) before the story; the story agents then take it from the backlog. You file and triage the story,
answer the questions the agents raise, approve the PRD and the prototype, and decide when to ship. You do not write the
plan, the code or the review yourself unless you choose to.

For a single story, the entry point is the `story` skill; a whole sprint uses `ship-sprint`. Do not dispatch
`analyst`, `developer`, `reviewer` or `deployer` directly — they rely on the skill to pass the mode, the id and the
repository path. `product-manager` is the exception: invoke it directly for a feature's PRD. What each skill does is in
[`skills/README.md`](skills/README.md).

## The board

The labels are the project's, from `tracker.statuses` in [`project-profile.yaml`](project-profile.yaml); no agent or
skill hardcodes a board, a field id or a status label.

| Status key | Who moves it | What it means |
| --- | --- | --- |
| `backlog` | you | the story is filed |
| `triaged` | you | the story is worth grooming |
| `ready` | `analyst` | enriched, prototype approved for a UI story, plan on the `design.branch` branch |
| `in_progress` | `developer` | the story branch is being worked |
| `review` | `developer` | the pull request is open and references the story |
| `deploying` | `deployer` | merged; waiting for the deployment workflow to finish |
| `in_testing` | `deployer` | merged, deployed and the issue closed — waiting for your QA |
| `done` | you | the QA passed |

Triage stays yours: a story may be groomed from the backlog directly or from triaged, and the analyst moves it to
ready. To file a story: create an issue with a title and a paragraph, add it to the board (`tracker.project`), and
leave it in the backlog. The analyst then rewrites the body, asks its questions, adds the acceptance criteria and the
`UI: yes|no` flag, and has the prototype built when the story changes UI.

A feature that needs a product description first goes through the `product-manager` agent: it runs the `prd` skill and
creates `<prd.dir>/<NNN>-<slug>/`, then — for a `UI: yes` feature — has the designer build and approve `prototype/` in
that folder. The story cites `PRD-NNN`, and the analyst reuses the approved prototype instead of dispatching the
designer again — except for a screen or a state the prototype does not show, which the designer adds as a delta. When
the PRD is several stories, the `prd-to-story` skill cuts it into an epic and its vertical-slice sub-issues, all filed
in the backlog for you to triage.

## The agents

| Agent | Role | May / may not |
| --- | --- | --- |
| `product-manager` | Writes the PRD, and has the UI prototype built for a UI feature | may edit only the PRD folder, run shell commands, and launch only `designer`; never files the story, writes production code or a plan |
| `analyst` | Enriches the story, has the UI prototype built, writes the plan, publishes it to the design branch | may edit, run shell commands, and launch only the `designer`; never implements the story |
| `designer` | Builds or updates the static prototype | writes only under `prototype.dir` or a PRD's `prototype/`; no production code, no git, no issue edits; launched by the analyst or the product-manager, never by you |
| `developer` | Implements the plan on the story branch with tests, opens the pull request, fixes substantive review findings | may edit, run shell commands, launch the general-purpose and explore helpers; cannot merge, review or close the pull request |
| `reviewer` | Reviews the pull request and fixes the trivial findings itself, or hands the whole pass to the developer when any finding is substantive | may edit and run shell commands, may launch the explore helper; never opens or closes a pull request or issue, never merges, never force-pushes — it merges the default branch instead of rebasing |
| `deployer` | Merges the approved pull request, moves the card to deploying, waits for its deployment (restarting a failed run up to twice), closes the story, moves it to testing; resolves a mechanical conflict and sends the pull request back to review | may edit only the conflict-resolution allowlist (both `MEMORY.md` lessons, a file CI regenerates — `conflicts.generated`) and push only the story's branch — never the default branch, never force; never merges a head no review approved, never moves a story to done |

Where each limit holds — the repository's GitHub rules, the rendered agent frontmatter, or the instructions alone —
is in [*What holds where*](references/harnesses.md#what-holds-where). Models are set per harness, never in the agent
sources: OpenCode's in the project's `opencode.jsonc` (`agents.<id>.model`), Claude Code's in the profile's
`agent_models.claude`.

The `designer` runs three design skills in sequence — the journey, the visual language, then its own critique; the
skills each agent needs are in [`agents/README.md`](agents/README.md#required-skills). Their output is governed by the
prototype process (`UX-1`–`UX-5`) in [`references/engineering/web-principles.md`](references/engineering/web-principles.md):
the journey, the states and the critique are part of the gate, not a suggestion.

## Requirements

- **A harness that runs subagents:** OpenCode or Claude Code (see [`references/harnesses.md`](references/harnesses.md)),
  with the [`superpowers`](https://github.com/obra/superpowers) skills the agents load (`agents/README.md`), and
  `grill-with-docs` from [mattpocock/skills](https://github.com/mattpocock/skills) for the `prd` skill.
- **The design skills the designer loads**, installed in the harness's user skills directory:
  [`ux-journey-architect`](https://github.com/Cornjebus/neo-user-journey),
  [`power-design`](https://github.com/ItsssssJack/power-design) and
  [`impeccable`](https://github.com/pbakaus/impeccable).
- **A `gh` login** that can read the repository and edit the board (`gh auth login`): the agents create branches, pull
  requests and board updates through `gh`.
- **The model provider keys** of the models the project configures.
- **A profile with `platform: github`** — an agent stops and asks when the profile is missing or a value it needs is
  absent.

## Running it

| Command | Agent | What it does |
| --- | --- | --- |
| `Run the product-manager for <feature>` | `product-manager` (with `designer` for UI) | PRD in `<prd.dir>/<NNN>-<slug>/` with its approved prototype; then file the story citing `PRD-NNN` |
| `story groom <story-id>` | `analyst` (with `designer` for UI) | backlog/triaged → ready: enriched story, approved prototype, plan on the design branch |
| `story implement <story-id>` | `developer` | ready → review: branch, code, tests, pull request (`story push` is an alias) |
| `story review <pr-number>` | `reviewer` | the review loop on the pull request |
| `story merge <pr-number>` | `deployer` | merge (review → deploying), wait for deployment (restarting a failed run up to twice), close the story, testing — or hand it back: a mechanical conflict resolved (`NEXT: review`) or a semantic one left to the author (`NEXT: implement`) |
| `story ship <story-id>` | developer → reviewer → deployer | the whole chain |
| `story ship <story-id> --to-review` | developer → reviewer | stops at the approved pull request |
| `ship-sprint` | — | every story in ready (or the ids you pass), up to `sprint.lanes` in parallel under the story locks (`components[].locks`), one merge at a time; the queue lives in `docs/superpowers/sprints/` |

The literal prompt is enough:

```text
Run the story skill for ship <story-id>
```

## The review loop

At most three review rounds, then one final review. The reviewer approves the pull request's head when it finds
nothing. A pass where every finding is trivial (a missing test for defined behavior, formatting, a comment, a label,
an obvious guard) is fixed by the reviewer itself. A pass with any substantive finding (behavior, contracts,
migrations, architecture, security, performance, a plan deviation) is handed to the developer, who fixes the whole
pass — the reviewer changes nothing on it. One fixer per pass, so two sessions never write the branch between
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
the model and the harness (with the same values in an HTML comment). A comment with neither is a human's. The
dispatching skill tells each agent its harness and model; the trailers, the footer and the per-harness values are in
[`references/harnesses.md`](references/harnesses.md).

## Where the rules live

These win over this page:

- the repository's `AGENTS.md` — its instructions (`CLAUDE.md` only imports it, for Claude Code);
- each touched module's `AGENTS.md` — its structure, tests and conventions;
- [`project-profile.yaml`](project-profile.yaml) — the board labels, the plan location, the components with their
  `verify` commands, dependencies and locks, the branch pattern and the registered reference documents;
- [`references/engineering/`](references/engineering) — the rule sets reviews cite by ID;
- [`agents/`](agents) — the agents' sources, rendered per harness ([`README.md`](README.md));
- [`agent-report.md`](agent-report.md) — the report format every agent ends with.

Below all of them: the repository's `MEMORY.md` — the lessons with no other home.

## What you still do yourself

- file and triage stories, and keep the board honest;
- run the QA on a story in testing and move it to done once it passes. When it fails, the story is not done: leave its
  card in testing, file the failure as a new story that cites the original and the failing scenario, and let it go
  through groom → implement → review → merge. The deployer removed the original's branch and merged its pull request,
  so a second merge cannot reuse them; when the fix ships, move the original to done;
- prune `MEMORY.md` at done: promote an entry that generalises, delete the one that went stale;
- answer `GATE: question` (a product or plan decision), approve the PRD, and approve `GATE: prototype` after reviewing
  the changed paths;
- decide the product questions the agents escalate, one at a time;
- choose when to `ship` or to `ship-sprint`; if the final review is blocked, fix its findings (or run
  `story implement <id>`, the only mode that addresses a final review) and rerun `story review <pr-number>`, which
  starts a new count.
