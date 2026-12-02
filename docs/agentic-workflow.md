# How we build

Every change is a story on the GitHub board, and five agents take it from Backlog or Triaged to In Testing — and to Done
once you have tested it. You file and triage the story, answer the questions the agents raise, approve the prototype when the
story changes UI, and decide when to ship. You do not write the plan, the code or the review yourself unless you
choose to.

For a single story, the entry point is the `story` skill; a whole sprint uses `ship-sprint`. Do not dispatch
`analyst`, `developer`, `reviewer` or `deployer` directly — they rely on the skill to pass the mode, the id and the
repository path. What each skill does is in [`.claude/skills/README.md`](../.claude/skills/README.md).

## The board

| Status | Who moves it | What it means |
| --- | --- | --- |
| Backlog | you | the story is filed |
| Triaged | you | the story is worth grooming |
| Ready | `analyst` | enriched, prototype approved for a UI story, plan on the default branch |
| In progress | `developer` | the story branch is being worked |
| In review | `developer` | the pull request is open and references the story |
| In Testing | `deployer` | merged, deployed and the issue closed — waiting for your QA |
| Done | you | the QA passed |

The `story` skill reads the labels from [`.claude/project-profile.md`](../.claude/project-profile.md) and never
hardcodes a board, a field id or a status label. Triage stays yours: a story may be groomed from Backlog directly or from
Triaged, and the analyst moves it to Ready.

To file a story: create an issue with a title and a paragraph, add it to the `ndopify` project, and leave it in
Backlog. Groom it from there, or move it to Triaged first when you want to mark it as worth grooming — the analyst then
rewrites the body, asks its questions, adds the acceptance criteria and the `UI: yes|no` flag, and has the prototype
built when the story changes UI.

## The agents

| Agent | Role | Model | May / may not |
| --- | --- | --- | --- |
| `analyst` | Enriches the story, has the UI prototype built, writes the plan, publishes it to the default branch | `deepseek/deepseek-flash#high` | may edit, run the commands in *What each agent may run*, and launch only the `designer`; never implements the story |
| `designer` | Builds or updates the static prototype | `deepseek/deepseek-flash#high` | writes only under the module's `src/main/html/`; runs only `impeccable`; no production code, no git, no issue edits |
| `developer` | Implements the plan on the story branch with tests, opens the pull request, fixes substantive review findings | `deepseek/deepseek-flash` | may edit, run the commands in *What each agent may run*, launch `general` and `explore`; cannot merge, review or close the pull request |
| `reviewer` | Reviews the pull request and fixes the trivial findings itself, or hands the whole pass to the developer when any finding is substantive | `deepseek/deepseek-v4-pro#high` | may edit, run the commands in *What each agent may run*, launch `explore`; never opens or closes a pull request or issue, never merges, no force-push except `--force-with-lease` after a rebase |
| `deployer` | Merges the approved pull request, waits for its deployment, closes the story, moves it to In Testing | `deepseek/deepseek-flash` | no file edits, no push, no pull-request creation; runs only the merge/deploy commands in *What each agent may run*; only merges an approved head; never moves a story to Done |

Models are set in [`opencode.jsonc`](../opencode.jsonc) under `agents`, not in the agent Markdown files; the keys
each agent needs are in [CONTRIBUTING.md](../CONTRIBUTING.md#agent-runtime).

The `designer` runs three design skills in sequence — the journey, the visual language, then its own critique; the
skills each agent needs, and where they are installed, are in
[`.claude/agents/README.md`](../.claude/agents/README.md#required-skills). Their output is governed by the prototype
process (`UX-1`–`UX-5`) in
[.claude/references/engineering/web-principles.md](../.claude/references/engineering/web-principles.md): the
journey, the states and the critique are part of the gate, not a suggestion.

## What each agent may run

OpenCode asks before every shell command unless an allow rule grants it. Every agent gets one shared read-only list,
defined once in [`opencode.jsonc`](../opencode.jsonc) — inspection verbs such as `grep`, `head`, `cat`, `sed`, `find`
and `jq`. The agent-specific allow-list lives in the agent's frontmatter for the five named agents; the primary
orchestrator and its `general` child get their read-only rules in `opencode.jsonc`. A compound command is checked one
subcommand at a time, so a chain runs only when every part is allowed; `cd` is allowed because it only sets the next
subcommand's working directory, which is checked on its own. Everything outside those lists asks — `heroku`, `curl`,
`wget`, `gh secret`, `gh api` outside the narrow review/actions reads, a push outside the agent's branch (the
analyst's `HEAD:main` plan publish and the developer/reviewer `HEAD:main` releases excepted). The in-place forms
`sed -i`, `find -delete`/`-exec`, `tee` and `xargs` ask, and a cross-repository `--repo` (or `-R`) and a `gh api --hostname`
are denied.

| Agent | Runs without asking (besides the shared read-only list) |
| --- | --- |
| `analyst` | `git fetch`, `git worktree add/remove` under `.worktrees/`, `git -C <worktree> status/merge-base/rebase/add/diff/commit`, `git log`, `git branch -D <story-branch>`, `git -C <worktree> push origin HEAD:main`, `gh repo view`, `gh issue view/edit/comment`, `gh project list/item-list/field-list/item-edit` |
| `designer` | `impeccable …` and `npx impeccable …` |
| `developer` | read-only `git`, branch pushes and `HEAD:main` releases, `git add/commit/checkout -- pom.xml/rebase/cherry/worktree`, `gh repo view`, `gh issue view/edit/comment/close`, `gh pr create/view/checks/comment`, `gh run list/watch`, `gh project list/item-list/field-list/item-edit`, `mvn …`, the narrow `gh api` review-comment read and reply |
| `reviewer` | read-only `git`, branch pushes and `HEAD:main` releases, `gh pr view/diff/checks/review/comment`, `gh issue view/comment`, `gh project list/item-list/field-list`, `gh run list/watch/view`, `mvn …`, the narrow `gh api` review reads, posts and replies |
| `deployer` | `gh pr view/checks/merge`, `gh issue view/close/comment`, `gh project list/item-list/field-list/item-edit`, `gh run view/watch`, `git worktree list/remove`, `git branch --list/-D <story-branch>`, `git status`, the narrow `gh api` review and actions reads |

`build` and `general` (the `story` and `ship-sprint` orchestrators) may run only the shared read-only list plus
`gh repo view`, `gh issue view`, `gh pr list`, `gh pr view`, `gh project list` and `gh project item-list` without
asking; their `gh api` routing and GraphQL reads ask.

The exact rules are the shared list in `opencode.jsonc` and each agent file's frontmatter; this table is the summary.
An unknown command asks, and a rejected command is reported, never worked around.

## Running it

| Command | Agent | What it does |
| --- | --- | --- |
| `story groom <story-id>` | `analyst` (with `designer` for UI) | Backlog/Triaged → Ready: enriched story, approved prototype, plan on the default branch |
| `story implement <story-id>` | `developer` | Ready → In review: branch, code, tests, pull request (`story push` is an alias) |
| `story review <pr-number>` | `reviewer` | the review loop on the pull request |
| `story merge <pr-number>` | `deployer` | merge, wait for deployment, close the story, In Testing |
| `story ship <story-id>` | developer → reviewer → deployer | the whole chain |
| `story ship <story-id> --to-review` | developer → reviewer | stops at the approved pull request |
| `ship-sprint` | — | every story in Ready (or the ids you pass), up to two lanes at a time under the pairing rule, one merge at a time; the queue lives in `docs/superpowers/sprints/` |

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

## Attribution

Every commit, pull request, review and comment an agent writes is attributable: a commit ends with the
`Co-authored-by: OpenCode` trailer plus `AI-Agent` and `AI-Model`, and a GitHub body ends with a footer naming the agent
and the model (with the same pair in an HTML comment). A comment with neither is a human's. The model is the one
configured for that agent in `opencode.jsonc`.

## Where the rules live

These win over this page:

- [`CLAUDE.md`](../CLAUDE.md) — the repository instructions (`AGENTS.md` is a symlink to it);
- each touched module's `CLAUDE.md` — its structure, tests and conventions;
- [`.claude/project-profile.md`](../.claude/project-profile.md) — the board labels, the plan location, the verification
  command, the branch pattern, the shared modules and the registered reference documents;
- [`.claude/references/engineering/`](../.claude/references/engineering) — the project-agnostic rule sets reviews cite
  by ID (coding, security & tenancy, API & data, web & UX, operations, privacy);
- [`.claude/agents/`](../.claude/agents) — the agents' prompts and permissions (shared with Claude Code);
- [`.claude/agent-report.md`](../.claude/agent-report.md) — the report format every agent ends with.

Below all of them: [`MEMORY.md`](../MEMORY.md) — the lessons with no other home.

## What you still do yourself

- file and triage stories, and keep the board honest;
- run the QA on a story in In Testing and move it to Done once it passes;
- prune `MEMORY.md` at `Done`: promote an entry that generalises, delete the one that went stale;
- answer `GATE: question` (a product or plan decision) and approve `GATE: prototype` after reviewing the changed paths;
- decide the product questions the agents escalate, one at a time;
- choose when to `ship` or to `ship-sprint`; if the final review is blocked, fix its findings (or run
  `story implement <id>`, the only mode that addresses a final review) and rerun `story review <pr-number>`, which
  starts a new count.
