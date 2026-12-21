# Retro — 2026-12-20-glossary-onboarding

Run 2026-12-20 19:17Z → 2026-12-21 08:20Z (13h 03m wall, 0m stopped), 4 lanes configured (24 % used), 7 shipped / 0 dropped / 0 skipped / 0 left, 0 stops, 10 wake-ups.

## In short

What cost the most was waiting: every queued story touched `server` and needed the one `db` lock, so all seven ran one at a time in lane A — 17h 49m alone waited on `lock:db`, at 24 % lane use. The work itself was short: developer 2h 06m, deployer 1h 53m, reviewer 37m, analyst 9m, presenter 2m.
The one change most worth making: make `ship-sprint`'s alarm measure silence since the last phase event instead of a fixed 40-minute sleep — it resumed phases that were still working (finding 2).

## Where the time went

| | Time |
|---|---|
| agents (by agent) | developer 2h 06m · deployer 1h 53m · reviewer 37m · analyst 9m · presenter 2m |
| your gates | 0m |
| waiting for a lane (by cause) | lock:db 17h 49m · #816 10h 00m · #818 10h 37m · #813 3h 00m |
| merge queue | 4m |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| #813 | shipped | 2h 07m | 24m | 0m | 0m | 1 | 0 | 0 | 0 | 7 |
| #815 | shipped | 1h 12m | 27m | 0m | 10h 00m | 1 | 1 | 0 | 0 | 6 |
| #816 | shipped | 2h 03m | 1h 04m | 0m | 3h 00m | 1 | 1 | 0 | 0 | 4 |
| #817 | shipped | 1h 32m | 31m | 0m | 10h 37m | 1 | 1 | 0 | 0 | 9 |
| #818 | shipped | 1h 26m | 43m | 0m | 1h 51m | 2 | 0 | 0 | 1 | 7 |
| #819 | shipped | 6h 12m | 26m | 0m | 4h 08m | 1 | 0 | 0 | 0 | 4 |
| #824 | shipped | 1h 11m | 1h 11m | 0m | 11h 49m | 1 | 0 | 0 | 0 | 4 |

(`wait_seconds` is keyed by the first recorded wait cause: `#813` is #816 waiting on its blocker, `#816` is #815 waiting on #816, `#818` is #817 waiting on #818, `lock:db` is the wait of #818, #819 and #824.)

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| plan | 10 | #813 (1), #815 (2), #816 (1), #817 (2), #818 (3), #824 (1) — stale cross-references, non-compiling test names, wrong snippets/commands |
| off-plan | 8 | #813 (2), #815 (1), #817 (4), #818 (1) — deviations the developer had to make from the plan |
| env | 9 | #813 (1), #815 (2), #816 (2), #817 (1), #819 (2), #824 (1) — stale checkout, slow CI/deploys, Maven Central 429, flaky endpoint test |
| tooling | 9 | #813 (1), #815 (1), #816 (1), #817 (1), #818 (3), #819 (1), #824 (1) — mostly GitHub refusing review verdicts on the account's own PRs |
| repo | 3 | #813 (1), #817 (1), #824 (1) — primary checkout stale vs `origin/main`, stale instructions/profile |
| kit | 2 | #813 (1) story-PR search matched two open PRs; #819 (1) `gh-board.sh item` refused after `clear` |

Findings by category: readiness 1 (#818 reviewer round 1 — stale prototype README item orphaned under item 11, fixed in `3e2306237`).

## Findings

### 1. All seven stories serialized on the one `db` lock

- **Cost:** lane utilization 24 % (`0.2372` of 4 lanes); waiting for a lane `lock:db` 17h 49m, `#816` 10h 00m, `#818` 10h 37m, `#813` 3h 00m; per-story waits #824 11h 49m, #817 10h 37m, #815 10h 00m, #819 4h 08m, #816 3h 00m, #818 1h 51m.
- **Evidence:** `run.md` *Components* (all seven include `server`); `.agents/project-profile.yaml` `server.locks: [db]`; `metrics.json` `run.lane_utilization` and `time.wait_seconds`; events.log `story.wait` → `lane.assign` for each story; #813 ran alone in lane A from 19:17Z, every later story started only when its predecessor staged.
- **Cause:** seen — every queued story touched `ndopify-server`, whose endpoint tests share one MySQL schema and GreenMail port 3025 (`locks.db`), so only one lane could hold work at a time.
- **Proposal (Work):** give `ndopify-server` endpoint tests an isolated MySQL schema and GreenMail port per worktree so the `db` lock can be dropped; until then a server-only sprint is a single-lane run.

### 2. Watchdog wake-ups resumed phases that were still working

- **Cost:** 10 wake-ups, all of them resumes; 14 log anomalies (finding 3); #819 developer resumed four times (00:20:19Z, 01:58:32Z, 04:44:56Z, 05:12:19Z); #813, #815, #817, #818 twice, #816 twice, #824 also resumed.
- **Evidence:** `metrics.json` `run.wakeups: 10`; events.log `run.wakeup` 20:59:08Z, 21:44:54Z, 22:25:14Z, 00:20:19Z, 01:58:32Z, 05:12:19Z, 05:39:55Z, 06:20:16Z, 07:00:23Z, 07:40:29Z; #824 reviewer `phase.start` 07:39:57Z, resumed 07:40:29Z (32 s later); #816 developer `phase.start` 22:20:42Z, resumed 22:25:14Z; #818 deployer `phase.start` 22:18:29Z, resumed 22:25:14Z.
- **Cause:** seen — the alarm is a fixed `sleep` of `sprint.watchdog` (40 min) armed once per wake-up, independent of when the current phase started; *Wake-up* then resumes any phase "still in flight without a report" even when it is producing output. None of the ten had lost a report; every phase eventually ended `done` or was cancelled externally (#819).
- **Proposal (Kit):** `kit/skills/ship-sprint/SKILL.md` *Wake-up* — re-arm the alarm at every report and every new phase so it measures silence since the last event, and check for recent activity (worktree, branch, PR) before resuming a session.

### 3. Each resumed `phase.start` with no `phase.end` is a log anomaly and drops agent time

- **Cost:** 14 anomalies ("started twice without a phase.end") over 10 sessions; `metrics.json` agent time keeps only the leg after the last resume — #819 developer 198 s, #813 developer 114 s, #817 developer 252 s for phases that spanned hours; the 2h 06m developer total is an undercount.
- **Evidence:** `metrics.json` `anomalies` (14 lines), `stories[*].agent_seconds.developer` 114 / 198 / 252 for #813 / #819 / #817; events.log #819 developer `phase.start` 2026-12-20T23:26:27Z, resumed 00:20:19Z, 01:58:32Z, 04:44:56Z, 05:12:19Z, `phase.end` 05:15:37Z.
- **Cause:** seen — *Wake-up* logs `phase.start resume=yes` for an already-open session without closing `phase.end`; `sprint-retro.py` flags a second start on an open session as an anomaly and restarts its clock (a previous retro already proposed treating `resume=yes` as a continuation).
- **Proposal (Kit):** `kit/scripts/sprint-retro.py` + `kit/skills/ship-sprint/SKILL.md` *Events log* — treat `phase.start resume=yes` as continuing the open phase (keep the original start and count the whole span), or log a `phase.end` before the resumed `phase.start`.

### 4. Plans carried stale facts and non-compiling snippets: 18 plan/off-plan notes in 6 of 7 stories

- **Cost:** 10 `plan` + 8 `off-plan` notes across #813, #815, #816, #817, #818, #824; 3 plan revisions (analyst 9m total; #815, #816, #817).
- **Evidence:** events.log `phase.note` lines — #817 "Task 4 and Task 5 briefs used Kotlin test names containing ':' that cannot compile, and Task 5's example asserted empty buttons on the next category prompt which legitimately has two choice buttons"; #818 "Task 1 Step 7's whole-file prototype copy had to be narrowed to the #818 delta because origin/bir also carries the unmerged #817 bold-question delta" (developer and two reviewer notes, PR #826); #816 analyst "header, blockedBy and overlap notes still named #813 after it merged on the default branch"; #824 "Step 4's grep expected no `#356` hit yet the plan's own new status comment includes 'as before #356'"; #813 "MatchInterestMailetTest plan AC3 snippet calls context() twice against a single-verify helper"; plans on `bir` (`817-…`, `818-…`).
- **Cause:** seen — the plans were written against earlier `main` and their snippets, test names and commands were not run or compiled on the plan's base before grooming; sibling PRs merged in between.
- **Proposal (Work):** before marking a plan Ready, the analyst compiles or runs every snippet, test name and grep/verify command it prescribes against the plan's base commit, and drops cross-references to unmerged stories.

### 5. Plan drift treats "Untouched" paths as plan paths

- **Cost:** 1 of the 3 drift defects (#815) carried 2 unrelated onboarding-prototype commits beside the one path the plan edits; analyst revise 135 s.
- **Evidence:** events.log `plan.drift` #815 2026-12-21T05:18:29Z base `f7fc99bc6` commits=3 paths=`…/AssignmentRepository.kt, docs/prototype/server/telegram-onboarding/README.md, docs/prototype/server/telegram-onboarding/onboarding.html`; plan 815 *Global Constraints* lists `docs/prototype/` under **Untouched**; analyst note "the Untouched `docs/prototype/` entry made two unrelated onboarding prototype commits appear as drift".
- **Cause:** seen — the `story` skill's *Plan drift* collects "every path it names in Global Constraints and File Structure", including paths listed as untouched.
- **Proposal (Kit):** `kit/skills/story/SKILL.md` *Plan drift* — collect only paths the plan changes (File Structure), never paths Global Constraints mark untouched.

### 6. The reviewer cannot approve the user's PR: 6 self-review refusals in 5 stories

- **Cost:** self-review tooling notes in 5 of 7 stories (#816, #817, #818 ×2, #819, #824); in #818 a typo in the first approval could not be patched or deleted and left a duplicate Round 2 approval on PR #826.
- **Evidence:** events.log `phase.note` kind=tooling — #816 "gh refuses APPROVE on the developer's own PR, verdict posted via gh pr review --comment"; #817, #819, #824 "gh pr review --approve is refused on the user's own PR…"; #818 "GitHub refuses REQUEST_CHANGES on the user's own PR so the verdict posted as COMMENT" and "GitHub can neither patch nor delete a submitted review so a typo in the first approval body left a duplicate Round 2 approval"; PRs #827, #829, #830, #826, #831.
- **Cause:** seen — every PR is authored by the same GitHub account the agents run as, so `--approve` and `--request-changes` are always refused; `harnesses.md` already documents the self-approval limit, yet the reviewer attempts it first each time.
- **Proposal (Kit):** `kit/agents/reviewer.md` *Post the verdict* — when the PR author is the authenticated user, post the verdict directly as one `--comment` review (and edit the review while pending, never after submitting), without attempting `--approve`/`--request-changes`.

### 7. Slow and flaky CI/deploy runs added retries to most stories

- **Cost:** 9 `env` notes in 6 stories; deployments needed a second attempt in #816 (`ndopify-partner-central-main`), #815 (`ndopify-web-main` after a Maven Central 429) and #824 (`VerifyKycCaseEndpointTest` flake); one PR build failed on a Maven Central 429 (#816 demo); PR checks and deploys took 17–18 min each (#815, #817, #819) and the full server verify 82 min (#819).
- **Evidence:** events.log `phase.note` kind=env — #816 "first ndopify-demo-pr run failed on a Maven Central 429 and passed on rerun", "ndopify-partner-central-main deployment failed on attempt 1 and succeeded on attempt 2"; #815 "ndopify-web-main deployment run failed on Maven Central 429 and was restarted as attempt 2/3"; #824 "deployment run 50753418228 attempt 1 failed on VerifyKycCaseEndpointTest.case not found (no email expected); rerun succeeded at attempt 2/3"; #819 "full server verify on the merged tree took 82 min with multi-minute machine pauses and unrelated email-wait flakes that required reruns", "deployment run ndopify-server-main took about 18 minutes after the 12-minute PR build"; #817 "PR checks and the main deployment run each took ~17 minutes".
- **Cause:** reported — Maven Central 429s, a flaky email-wait endpoint test and long Maven runs; the notes were not independently checked.
- **Proposal (Work):** make the email-wait assertion behind `VerifyKycCaseEndpointTest` deterministic and cache Maven dependencies in CI so dependency 429s stop failing PR builds and deployments.

### 8. Agents read the user's stale primary checkout

- **Cost:** 3 stories (#813 reviewer, #817 presenter, #824 developer) spent a step on a primary checkout behind `origin/main`; #817's profile there lacked the `glossary` key and #824's `GLOSSARY.md` was absent locally.
- **Evidence:** events.log `phase.note` — #813 env "local origin/main was 77 commits behind; git fetch origin main needed before diffing the PR"; #817 repo "local main checkout was behind origin/main and its profile lacked the glossary key, so instructions and GLOSSARY.md were read from origin/main"; #824 repo "primary checkout AGENTS.md was stale vs origin/main (GLOSSARY.md absent locally, present in worktree)".
- **Cause:** seen — agents read `AGENTS.md`, the profile and the glossary from the primary checkout, which the developer agent itself is told never to touch; the story worktree is cut from `origin/main` and holds the current files.
- **Proposal (Kit):** `kit/agents/developer.md`, `reviewer.md`, `presenter.md` — after `git fetch origin`, read the repository's instructions, profile and glossary from the story's worktree (or `git show origin/<default_branch>:<path>`), never from the primary checkout.

## Keep

- Seven for seven shipped and deployed, no drops, no stops, no gates; three of seven left no manual QA (#813, #815, #816 — all items covered by tests).
- Every PR was approved in round 1 except #818 (one readiness finding, fixed in `3e2306237`, approved in round 2); the merge queue totalled 4m and every merge landed cleanly.
- Plan drift caught three stale plans before any developer started (#815, #816, #817) and each was revised in an analyst pass.
- Demo auto dispatch behaved as designed: none of the seven had a `web` manual QA entry, and each presenter reported "nothing to demo" without creating a run or comment.
- Every deployer removed its story's worktree and local branch; all seven issues closed and every card sits In Testing.

## Open questions

- The story-PR search (`"Refs #<id>" in:body`) matches unrelated PRs: for #813 it found two open PRs (#823 docs prototype removal and #825 feat copy), which the presenter flagged as a stop-and-ask; PR #823 is still open outside the sprint. Should the search ignore PRs not opened for the story (branch pattern or agent footer)?
- `gh-board.sh item` refused after `clear` until a fresh snapshot (#819 note); is that the intended contract (GHB-5) or should `item` rebuild the cache once?
- With the `db` lock serializing every `server` story, would reporting lane use against an effective cap of 1 be more meaningful than against the profile's 4?

<sub>retro-sprint · deepseek/deepseek-flash · via OpenCode · from events.log and metrics.json</sub>
