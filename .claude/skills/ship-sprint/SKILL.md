---
name: ship-sprint
description: Use when asked to ship a whole sprint — every story in Ready, several lanes in parallel with merges serialized — e.g. "ship the sprint", "ship all ready stories", "run the sprint", "ship-sprint". Not for one story (use `story`'s `ship`).
---

# Ship sprint

You ship the stories in `tracker.statuses.ready` in up to `sprint.lanes` parallel lanes (four when the profile has no
such value). A lane is one story going from `ready` to an approved pull request: you run the `story` skill's
`ship <id> --to-review` chain for it yourself, dispatching its developer and reviewer one phase at a time. You merge
the approved pull requests one at a time, each through a deployer. You compute the queue, fill the lanes under the
resource locks, dispatch the phase agents, route their reports, relay gates and record progress. You never code,
review, merge, push or edit the board yourself.

There is one level of orchestration: you dispatch every phase agent directly, and each may dispatch its own helpers
(the developer's implementation agents, the analyst's designer). The nesting is the same as the `story` skill's.

**Arguments:** `$ARGUMENTS` is an optional list of story ids, e.g. `ship-sprint 360 375`. Without it, every story in
Ready. An id that is not in Ready is not added.

**Read first:** the repository's agent instructions (`AGENTS.md`, or `CLAUDE.md` when there is no `AGENTS.md`),
`MEMORY.md`, the project profile (`.claude/project-profile.md`), including the reference documents it lists under
`references` — notably the GitHub API budget (`GHB-*`) and the harnesses — and the `story` skill
(`.claude/skills/story/SKILL.md`): its *Dispatch*, its *Ship* start-point table and its routing are this skill's,
except where *Dispatch* below says otherwise. Their rules win. The profile supplies `tracker.project`,
`tracker.statuses.*`, `repository.story_ref`, `repository.default_branch`, `plans.dir`, `plans.prd_subdir`,
`prd.dir`, `design.branch`, `components`, `locks`, `agent_models` and, optionally, `sprint.lanes` (four when absent)
and `sprint.watchdog`. If the profile is missing or its `platform` is not `github`, stop and ask.

## Preconditions

- The harness must allow a subagent to dispatch its own: the phase agents' helpers are one level below them, as under
  the `story` skill (`.claude/references/harnesses.md`, *Nesting*). A phase agent that reports the nesting limit is a
  blocked run: report the harness setting it names and stop.
- The harness must run subagents in the background: up to `sprint.lanes` phase agents plus one deployer. They are the
  run's only background dispatches: each phase agent dispatches its own helpers in the foreground, so it cannot end
  its turn with a helper still running. When the harness cannot run them in the background, run one lane and say so
  in the report; when it can run fewer at once, run as many as it can and say so.
- Never guess a story, a blocker or a pull request. When a value is ambiguous, stop and ask.

## Snapshot

Before the first board read, check `bash .claude/scripts/gh-board.sh rate`; below 500 GraphQL points left, wait for the
reset (GHB-4). Then take the board snapshot once — the board is GraphQL (Projects v2 has no REST API) and every agent
of the run reuses it (GHB-1). Resolve it from the profile, not from a story: a run without arguments has no story to
start from.

```bash
CACHE=$(bash .claude/scripts/gh-board.sh snapshot <tracker.project>)   # writes the cache, prints its path
jq -r --arg status "<tracker.statuses.ready>" \
  '.items[] | select(.content.type=="Issue" and .status==$status) | "\(.content.number)\t\(.title)"' "$CACHE"
```

The script stops when no project, or several, match that title (it tries `--owner @me` once). It is the only board
reader — never run `gh project list`, `item-list` or `field-list` here or in a dispatched agent.

Read the Ready items, then enrich each with one GraphQL call — the snapshot returns neither dependencies, hierarchy
nor the Priority field. On a rate-limit error make one wait and one retry, never a loop (GHB-3):

```bash
gh api graphql -f query='
query($owner:String!, $repo:String!, $n:Int!) {
  repository(owner:$owner, name:$repo) {
    issue(number:$n) {
      number title state
      parent { number state }
      subIssues(first:100) { totalCount nodes { number state } }
      blockedBy(first:50) { totalCount nodes { number title state } }
      projectItems(first:10) {
        nodes { fieldValues(first:50) { nodes {
          ... on ProjectV2ItemFieldSingleSelectValue {
            name
            field { ... on ProjectV2SingleSelectField { name } }
          }
        } } }
      }
    }
  }
}' -f owner=<repository owner> -f repo=<repository name> -F n=<id>
```

`<repository owner>` and `<repository name>` come from `gh repo view --json nameWithOwner`; they are not the project
owner when the board belongs to a user and the repository to an organization. Priority is the value whose
`field.name` is `Priority`. A page that fills `subIssues(first:100)` or `blockedBy(first:50)` is a stop and ask, never
a silently truncated queue.

## Queue

Build the queue once, in this order:

1. **Keep the explicit ids**, when given: intersect them with the Ready items. A story that is not Ready is not added.
2. **Drop an epic.** An item with at least one open sub-issue is a parent: never queued. Report it as
   `#<id> — <closed>/<total> children closed`. Its own status is irrelevant: a child ships while its parent is in
   `tracker.statuses.backlog`.
3. **Drop a story already shipped.** `tracker.statuses.in_testing` or `tracker.statuses.done`.
4. **Check the blockers.** Every `blockedBy` node must be closed (the deployer closes a story when it ships, at
   `tracker.statuses.in_testing`; its pending QA does not gate a dependent). A blocker in the queue is ordered before
   its dependent. A blocker that is neither closed nor in the queue stops the run before the first dispatch, with the
   `ship <blocker>` command to run first.
5. **Sort** topologically on `blockedBy`; a cycle stops the run.
6. **Break ties** by Priority (`P0`, `P1`, `P2`, unset), then issue number ascending.
7. **Explicit ids order the result**, when given: the order you were given wins among the selected stories, except
   where `blockedBy` constrains them. It never bypasses a blocker and never adds a story that is not Ready.

Hierarchy says "child before parent", never "sibling 1 before sibling 2". Dependencies come only from `blockedBy`;
prose such as "Part of #294" or "after #297" is ignored.

### Plan components

Fetch `origin <design.branch>` once, then read each queued story's plan from the design branch, not the checkout:
under `origin/<design.branch>:<plans.dir>/<id>-*.md`, or, when the story's epic cites a PRD, under
`origin/<design.branch>:<prd.dir>/<NNN>-<slug>/<plans.prd_subdir>/<id>-*.md` (`git ls-tree --name-only
origin/<design.branch> -- <dir>`, then `git show origin/<design.branch>:<path>`). Collect every path it names in
*Global Constraints* and *File Structure* and map it to the profile's `components` by `path`. Its **touched
components** are the developer's (§2): the components those paths fall in — every component when a path is outside
all of them, such as a root build file or `.github/workflows/` — plus every component that depends on one
(`components[].depends_on`, transitively), because their verification runs too. A story whose plan is missing, whose
epic's PRD link does not resolve, or whose paths cannot be read there, is a stop and ask — never guess them from the
title. The touched components are the *Components* column of the run file and the input of the resource locks.

## Lanes and resource locks

- **Up to `sprint.lanes` lanes at once** (four when the profile has no value). A lane holds one story and runs one
  phase agent at a time. Fill them from the queue: for each free lane, take the earliest story still waiting whose
  blockers are closed and whose locks are all free, and count its locks as held. When a story's lock is held, leave it
  waiting and try the next one — a held lock never idles a lane, and a story never starts ahead of an earlier one that
  could have started. An open blocker that is still in the queue is a wait; one that is not is the queue stop above.
- **The story locks.** A story takes the `components[].locks` of every touched component, and each lock — named in
  the profile's `locks`, with the reason two stories cannot share it — admits one story at a time. Two stories run
  together only when they share no lock; a story that takes no lock runs beside anything. A library change takes the
  locks of every component that depends on it, since their suites run. Two stories may share any other component:
  their merges are serial, so an overlap surfaces as a merge conflict in the second one. The deployer resolves it when
  every conflicted file is mechanical (at most twice) and sends the PR back to review, or hands it to that story's
  author — `MEMORY.md` included, where both lesson lines are kept.
- **One merge at a time.** A staged pull request is merged by a deployer, dispatched only when no other deployer is
  running. The merge is not a lane and does not count against the lane cap; it builds nothing locally — the deployer
  only merges, watches CI and restarts a failed run (up to twice). The lanes keep running while a merge does. Merges
  go in approval order: a story is dispatched only once its blockers are closed, so its branch already carries them
  and approval order never inverts the queue.
- **A lane stays busy from its first phase to its last**: a developer report routed to the reviewer, or a reviewer
  handoff routed to the developer, dispatches the next phase in the same lane at once, under the locks it already
  holds. **A lane is free again when its story is staged or blocked**, and both release their locks. A gated phase is
  paused, occupies no lane, and keeps its story's locks while it waits; when its answer comes back, resume it even
  when every lane is full — it is short, and its questions live only in its session — and its story takes the next
  free lane for the phases after it.
- **The merge slot is free when its deployer reports** `done`, `handoff`, `gate` or `blocked`; the reports table says
  what to dispatch next.
- **A lane's gate does not stop the other lanes**, and the merge slot does not gate the lanes.

## Run file

Write `docs/superpowers/sprints/YYYY-MM-DD-<slug>.md` before the first dispatch. The directory is gitignored: the
developer stops on a dirty primary checkout, so never commit the run file and never leave it untracked in the
repository.

```markdown
# Sprint <date>

Resume: lane A #<id> (<agent>, session <id>); lane B …; gated: #<id> (<agent>, session <id>); merges: <pr>, <pr>
Lanes: <n> of <cap> — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| <id> | A | … | #<parent> | server, dto | P0, no blocker |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Progress

| # | Status | PR | Phase | Outcome | Notes |
|---|---|---|---|---|---|
```

Update it after each report **and before stopping on a gate or a block**, including the `Resume:` line: every running
or gated phase — its story, agent and session id, one clause each — and the merge queue in order. A re-run reads it
first: skip the stories already shipped, finish or drop the merge queue, re-check the blockers and the resource locks,
and continue each story from the `story` skill's *Ship* start-point table, which rebuilds the phase from git, the pull
request and the board — the session ids only serve to resume a gate. A queue head left blocked — a deployment still
red after its restarts, a refused merge — is merged again by a deployer once its cause is fixed. Without a file, start
from a fresh snapshot.

## Dispatch

Dispatch each phase agent as the `story` skill's *Dispatch* says — the agent ID, never a generic agent; the prompt
with the repository path and the `Harness:` and `Model:` lines; the model from `agent_models` where the harness takes
one — with one difference: **you dispatch in the background**, which that skill reserves for this one. Keep each
session id and read only the agent's final report (`.claude/agent-report.md`), never its tool transcript. Read the
whole report: `NOTES` carries the questions or the prototype paths, one per line. You never poll for a report; a
report that still names a running child is a parked phase, not a completion: resume that session, and never record
it or free its locks.

- **A story's first phase** comes from the `story` skill's *Ship* start-point table, read once per story when its lane
  starts. A start at the deployer (an approved head, or a merge already done) is a staged story: add it to the merge
  queue without dispatching anyone in the lane. A start that stops (Backlog, a `Final` review, a status the pull
  request contradicts) skips the story and records why.
- **A lane's next phase** follows that skill's routing: developer `NEXT: review <pr>` → reviewer; reviewer
  `NEXT: implement <id>` → developer; reviewer `NEXT: merge <pr>` → staged, never a deployer from the lane.
- **A merge** is `deployer <pr-number>`, only when no other deployer is running.

## Wake-up

A background completion is a notification, and a lost one must cost latency, never silence. Before the first
dispatch, and again each time an alarm fires, start one alarm: the harness's background shell
(`.claude/references/harnesses.md`) running a `sleep` of `sprint.watchdog` minutes (40 when absent) and nothing else.
Its finish is a wake-up — re-read the run file and the board, resume any phase still in flight without a report, then
start the next alarm. One alarm pending at a time, and none once the run is finished. A phase's own report ends its
wait the moment it arrives; the alarm only covers the case where none does.

## Before each dispatch

- A story's first phase: re-read its status from the snapshot (`bash .claude/scripts/gh-board.sh status <id>`, one
  `snapshot <tracker.project> --refresh` when it is missing — an agent clears the cache after a board write, GHB-5);
  already shipped (`tracker.statuses.in_testing` or `tracker.statuses.done`) → skip it and update the run file.
- Re-read its `blockedBy`; a blocker still open is a wait when it is in the queue — skip the story and try the next
  one — and a stop when it is not, with the blocker's id, its state and `ship <blocker>`.
- An item that gained open sub-issues since the snapshot → skip it and report it as an epic.
- A story's first phase: re-read every other in-flight story's paths — running or gated — and check that the locks
  this story needs are still free.
- A board write is one `item-edit` followed by `bash .claude/scripts/gh-board.sh clear`, never a retry loop across
  lanes (GHB-3, GHB-6).

## Reports

Each row is a phase agent's report (`.claude/agent-report.md`); the agent is the one you dispatched for that session.

| Report | You |
|---|---|
| developer `OUTCOME: done`, `NEXT: review <pr>` | record the PR, dispatch the reviewer for it in the same lane |
| reviewer `OUTCOME: handoff`, `NEXT: implement <id>` | record the round, dispatch the developer for the story in the same lane |
| reviewer `OUTCOME: done`, `APPROVAL: yes`, `NEXT: merge <pr>`, `STATUS` is `tracker.statuses.review` | the story is staged: record it, add the PR to the merge queue, free the lane and its locks, dispatch the next story — and the merge when the slot is free |
| reviewer `OUTCOME: blocked`, `APPROVAL: no` on a `Final` review | record the findings, free the lane, stop the run: the three rounds are spent and the user fixes them, then reruns `review <pr>` |
| deployer `OUTCOME: done`, `NEXT: none`, `STATUS` is `tracker.statuses.in_testing`, the story's worktree and local branch removed | record it, drop it from the merge queue, dispatch the next merge or story |
| deployer `OUTCOME: handoff`, `NEXT: review <pr>` — a mechanical conflict resolved, new head | record it, drop the PR from the merge queue; when the story's locks are free, give it a lane and dispatch the reviewer: the new head needs a review before it merges |
| deployer `OUTCOME: handoff`, `NEXT: implement <id>` — a semantic conflict or the exhausted cap, nothing pushed | record it, drop the PR from the merge queue; when the story's locks are free, give it a lane and dispatch the developer: its next report routes to the reviewer as above |
| any agent `OUTCOME: gate` | show `NOTES` labelled with the story id and the agent — several phases can gate at once, so label each — wait for the answer, send it to that session, wait again |
| a phase agent `OUTCOME: blocked` | record the reason, stop the run; when the reason is an unmerged story prerequisite, name the exact `gh issue edit <story> --add-blocked-by <blocker>` command and record it in the run file |
| deployer `OUTCOME: blocked` — a deployment still red after its restarts, a refused merge, a surviving worktree or branch | record the reason, stop the run; a story whose merge succeeded stays in `tracker.statuses.deploying` (a refused merge, before any deployment, leaves it in `tracker.statuses.review`) |
| a report whose `STATUS` and the board disagree, or a `NEXT` the row of its agent does not route | stop: never guess |
| missing, unreadable, no contract block, or a report that still names a running child | resume the agent's session, or stop; never guess |

If the harness cannot resume a session, stop and ask. Never dispatch a new agent to answer a gate: the questions and
the answers live only in the session that asked.

A stop never kills a phase already running: let it finish, record its report in the run file, and dispatch nothing
new — not even the next phase of its story, nor the merge of a pull request it stages.

## Report

One table — story, lane, title, PR, status, last phase, outcome — then the merge queue left over, the epics with their
child progress, the stories skipped or deferred and why, the leftover work, the run file path and the command to
resume. Do not repeat the agents' tool output.

## Stop and ask

- the profile is missing or its `platform` is not GitHub;
- a phase agent hits the harness's nesting limit;
- the board cannot be resolved to exactly one project;
- the queue has a cycle, or a blocker that is neither closed nor in the queue;
- a queued story's plan is missing, or its components cannot be read from it;
- a gate needs the user's answer, an agent is blocked, or its report and the board disagree;
- an agent session cannot be resumed.

## Done when

Every queued story is `tracker.statuses.in_testing` and the merge queue is empty, or the run stopped on a gate or a
block with the run file naming the state of every lane, every gated phase, the merge queue and the exact resume point.
