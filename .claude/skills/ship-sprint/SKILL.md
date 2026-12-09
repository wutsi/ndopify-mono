---
name: ship-sprint
description: Use when asked to ship a whole sprint — every story in Ready, several lanes in parallel with merges serialized — e.g. "ship the sprint", "ship all ready stories", "run the sprint", "ship-sprint". Not for one story (use `story`'s `ship`).
---

# Ship sprint

You ship the stories in `tracker.statuses.ready` in up to `sprint.lanes` parallel lanes (four when the profile has no
such value). A lane is one subagent running the `story` skill's `ship <id> --to-review`: it takes the story from
`ready` to an approved pull request and stops. You merge the approved pull requests one at a time. You compute the
queue, fill the lanes under the resource locks, dispatch, relay gates, merge and record progress. You never ship,
review, merge, push or edit the board yourself.

**Arguments:** `$ARGUMENTS` is an optional list of story ids, e.g. `ship-sprint 360 375`. Without it, every story in
Ready. An id that is not in Ready is not added.

**Read first:** the repository's agent instructions (`AGENTS.md`, or `CLAUDE.md` when there is no `AGENTS.md`),
`MEMORY.md`, and the project profile (`.claude/project-profile.md`), including the reference documents it lists under
`references` — notably the GitHub API budget (`GHB-*`). Their rules win. The profile
supplies `tracker.project`, `tracker.statuses.*`, `repository.story_ref`, `repository.default_branch`, `plans.dir`,
`plans.prd_subdir`, `prd.dir`, `design.branch`, `version_file`, `shared_modules` and, optionally, `sprint.lanes` (four
when absent). If the profile is missing or its `platform` is not `github`, stop and ask.

## Preconditions

- `experimental.subagent_depth` must be at least 3: the chain is you → the story subagent → its phase agents → their
  own subagents (the developer's implementation agents, the analyst's designer). Read the effective value:

  ```bash
  opencode debug config | jq -r '[.[] | .info.experimental.subagent_depth // empty] | last // "unset"'
  ```

  `unset` or lower than 3 — stop with the line to add to `opencode.json`/`opencode.jsonc`:
  `"experimental": { "subagent_depth": 3 }`. Never fall back to running the stories in the main thread.
- The dispatched `general` subagent must load the `story` skill. If it reports that it cannot, it reads
  `.claude/skills/story/SKILL.md` and follows it; if that is unreadable, stop.
- The harness must run subagents in the background: `sprint.lanes` lanes plus the merge child. They are the run's only
  background subagent dispatch: every dispatch below them is in the foreground (the `story` skill's *Dispatch*), so a
  lane cannot end its turn with a phase still running. When the harness cannot run them in the background, run one
  lane and say so in the report; when it can run fewer lanes at once, run as many as it can and say so.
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
reader — never run `gh project list`, `item-list` or `field-list` here or in a lane.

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

### Plan modules

Fetch `origin <design.branch>` once, then read each queued story's plan from the design branch, not the checkout:
under `origin/<design.branch>:<plans.dir>/<id>-*.md`, or, when the story's epic cites a PRD, under
`origin/<design.branch>:<prd.dir>/<NNN>-<slug>/<plans.prd_subdir>/<id>-*.md` (`git ls-tree --name-only
origin/<design.branch> -- <dir>`, then `git show origin/<design.branch>:<path>`). Collect every `modules/<name>` path it
names in *Global Constraints* and *File Structure*, and note whether it names the profile's `version_file` or
`.github/workflows/`. A story whose plan is missing, whose epic's PRD link does not resolve, or whose modules cannot be
read there, is a stop and ask — never guess them from the title. These paths are the *Modules* column of the run file
and the input of the resource locks.

## Lanes and resource locks

- **Up to `sprint.lanes` lane children at once** (four when the profile has no value). Fill them from the queue: for
  each free lane, take the earliest story still waiting whose blockers are closed and whose locks are all free, and
  count its locks as held. When a story's lock is held, leave it waiting and try the next one — a held lock never
  idles a lane, and a story never starts ahead of an earlier one that could have started. An open blocker that is
  still in the queue is a wait; one that is not is the queue stop above.
- **The story locks.** A plan takes every lock its paths name, and a lock admits one story at a time:

  | Lock | Taken by a plan that names | Why |
  |---|---|---|
  | server | `modules/ndopify-server` | its endpoint tests share one MySQL schema and one GreenMail port (3025), so two suites at once corrupt each other |
  | shared | a `shared_modules[].path`, `version_file` or `.github/workflows/` | a release and a `fix dependencies` commit race in the `version_file`, and two workflow edits race in CI |

  Two stories run together only when they share no lock: at most one story touching `ndopify-server`, at most one
  touching a shared module, `version_file` or `.github/workflows/` — a story may take both, and a story that takes no
  lock runs beside anything. Two stories may share any other module: their merges are serial, so an overlap surfaces
  as a merge conflict in the second one. The deployer resolves it when every conflicted file is mechanical (at most
  twice) and sends the PR back to review, or hands it to that story's author — `MEMORY.md` included, where both lesson
  lines are kept.
- **One merge child at most.** A staged pull request is merged by its own `merge <pr-number>` child, dispatched only
  when no other merge child is running. It is not a lane and does not count against the lane cap; a merge child builds
  nothing locally — the deployer only merges, watches CI and restarts a failed run (up to twice). The lanes keep running while a merge does. Merges go in
  approval order: a story is dispatched only once its blockers are closed, so its branch already carries them and
  approval order never inverts the queue.
- **A lane is free again when its child reports `staged`, `done`, `gate` or `blocked`**; a staged story does not
  occupy its lane, and neither does one that finished — both release their locks. A shared story has already pushed
  its library release and version bump to the default branch by the time it stages — its pull request carries only
  the consumers — so the next shared story branches from them. A gated child is paused, occupies no lane, and keeps
  its locks while it waits; when its answer comes back, resume it even when every lane is full — it is short, and
  its questions live only in its session.
- **The merge slot is free when its child reports `done`, `handoff`, `gate` or `blocked`**; the reports table says what
  to dispatch next.
- **A lane's gate does not stop the other lanes**, and the merge slot does not gate the lanes.

## Run file

Write `docs/superpowers/sprints/YYYY-MM-DD-<slug>.md` before the first dispatch. The directory is gitignored: the
developer stops on a dirty primary checkout, so never commit the run file and never leave it untracked in the
repository.

```markdown
# Sprint <date>

Resume: lane A #<id> (<phase>); lane B …; lane C …; merges: <pr>, <pr>
Lanes: <n> of <cap> — merges: 1 at a time

| # | Lane | Title | Parent | Modules | Reason in the queue |
|---|---|---|---|---|---|
| <id> | A | … | #<parent> | server, dto | P0, no blocker |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Progress

| # | Status | PR | Outcome | Notes |
|---|---|---|---|---|
```

Update it after each report **and before stopping on a gate or a block**, including the `Resume:` line: every running
lane's story and phase, one clause per lane, and the merge queue in order. A re-run reads it first: skip the stories
already shipped, finish or drop the merge queue, re-check the blockers and the resource locks, and continue from the
resume point. A queue head left blocked — a deployment still red after its restarts, a refused merge — is re-dispatched as `merge <pr-number>`
once its cause is fixed. Without a file, start from a fresh snapshot.

## Dispatch

### A lane

Dispatch with the `general` agent, the story id and the repository path:

```text
Run the `story` skill's `ship <id> --to-review` mode in <repository path>: developer then reviewer, stopping before
the deployer. You are its orchestrator: dispatch the developer and reviewer agents as it says, in the foreground and
never in the background — your turn ends only when the phase reports — and relay its gates.
A library-only story ends the chain at the developer. End your final message with exactly:

SPRINT-STORY: #<id>
OUTCOME: staged|done|gate|blocked
GATE: question|prototype|-
PR: <number>|-
STATUS: <board status>|-
NOTES: <one or more lines; for GATE, one question per line or the prototype paths>
```

Start a lane in the background and wait for its completion; up to the lane cap may run together, and you never poll
for a report. Keep each lane's session id and read only its final report, never its tool transcript. Read the whole
report: `NOTES` carries the questions or the prototype paths, one per line. A report that still names a running phase
is a parked lane, not a completion: resume that session, and never record it or free its locks.

### A merge

Only when no other merge child is running:

```text
Run the `merge <pr-number>` mode of the `story` skill in <repository path>. End your final message with exactly:

SPRINT-MERGE: #<pr>
OUTCOME: done|handoff|gate|blocked
STATUS: <board status>|-
NOTES: <one or more lines>
```

## Wake-up

A completion below this session is a notification, and a lost one must cost latency, never silence. Before the first
dispatch, and again each time an alarm fires, start one alarm: the `shell` tool with `background: true` running a
`sleep` of `sprint.watchdog` minutes (40 when absent) and nothing else. Its finish is a wake-up — re-read the run
file and the board, resume any lane still in flight without a report, then start the next alarm. One alarm pending at
a time, and none once the run is finished. A lane's own report ends its wait the moment it arrives; the alarm only
covers the case where none does.

## Before each dispatch

- Re-read the story's status from the snapshot (`bash .claude/scripts/gh-board.sh status <id>`, one
  `snapshot <tracker.project> --refresh` when it is missing — a lane clears the cache after a board write, GHB-5);
  already shipped (`tracker.statuses.in_testing` or `tracker.statuses.done`) → skip it and update the run file.
- Re-read its `blockedBy`; a blocker still open is a wait when it is in the queue — skip the story and try the next
  one — and a stop when it is not, with the blocker's id, its state and `ship <blocker>`.
- An item that gained open sub-issues since the snapshot → skip it and report it as an epic.
- A lane dispatch: re-read every other in-flight story's paths — running or gated — and check that the locks this
  story needs are still free.
- A board write is one `item-edit` followed by `bash .claude/scripts/gh-board.sh clear`, never a retry loop across
  lanes (GHB-3, GHB-6).

## Reports

| Report | You |
|---|---|
| lane `staged`, `STATUS` is `tracker.statuses.review` | record the PR, add it to the merge queue, free the lane, dispatch the next story |
| lane `done`, `STATUS` is `tracker.statuses.done` (library-only) | record it, free the lane, dispatch the next story |
| lane `done`, any other status | stop: the report and the board disagree |
| lane `gate` | show `NOTES` labelled with its story id — several lanes can gate at once, so label each — wait for the answer, send it to that lane's session, wait again |
| lane `blocked` | record the reason, stop the run; when the reason is an unmerged story prerequisite, name the exact `gh issue edit <story> --add-blocked-by <blocker>` command and record it in the run file |
| merge `done`, `STATUS` is `tracker.statuses.in_testing` | record it, drop it from the merge queue, dispatch the next merge or story |
| merge `handoff`, `NEXT: review <pr>` — a mechanical conflict resolved, new head | record it, drop the PR from the merge queue, dispatch a lane (`ship <id> --to-review`) for that story when its locks are free: the new head needs a review before it merges |
| merge `handoff`, `NEXT: implement <id>` — a semantic conflict or the exhausted cap, nothing pushed | record it, drop the PR from the merge queue, dispatch a lane that runs `implement <id>` then `ship <id> --to-review` for that story when its locks are free — the approved head is unchanged, so never dispatch `ship --to-review` alone: it would stage the same PR straight back into the merge queue |
| merge `blocked` — a deployment still red after its restarts, a refused merge, a surviving worktree or branch | record the reason, stop the run; a story whose merge succeeded stays in `tracker.statuses.deploying` (a refused merge, before any deployment, leaves it in `tracker.statuses.review`) |
| missing, unreadable, no contract block, or a report that still names a running phase | resume the lane's session, or stop; never guess |

If the harness cannot resume the child session, stop and ask. Never dispatch a new child to answer a gate: the
questions and the answers live only in the session that asked.

A stop never kills a lane already running: let it finish, record its report in the run file, and dispatch nothing new
— not even the merge of a pull request it stages.

A child that reports the subagent depth limit is a blocked run: report the `experimental.subagent_depth` line and
stop.

## Report

One table — story, lane, title, PR, status, outcome — then the merge queue left over, the epics with their child
progress, the stories skipped or deferred and why, the leftover work, the run file path and the command to resume. Do
not repeat the children's tool output.

## Stop and ask

- the profile is missing or its `platform` is not GitHub;
- `experimental.subagent_depth` is below 3, or a child hits the limit;
- the board cannot be resolved to exactly one project;
- the queue has a cycle, or a blocker that is neither closed nor in the queue;
- a queued story's plan is missing, or its modules cannot be read from it;
- a gate needs the user's answer, a child is blocked, or its report and the board disagree;
- the child session cannot be resumed.

## Done when

Every queued story is `tracker.statuses.in_testing` (or `tracker.statuses.done` for a library-only story) and the
merge queue is empty, or the run stopped on a gate or a block with the run file naming the state of every lane, the
merge queue and the exact resume point.
