# Retro — 2026-12-28-mandate-offer-assignment-stats

Run of 2026-12-28, 16:33:21–17:22:04 UTC: 48m wall, 0m stopped, 48m active, 3 lanes of 4 (48% used); shipped 3, dropped 0, skipped 0, left 0.

## In short

The longest lead was #926 at 47m, over 1.5× the 30m median; its 17m deployer phase waited on one 16m06s `ndopify-server-main` workflow run.
The most expensive recurring friction was `verify.py fast` keeping `.kt` on `-Dtest` and silently running zero tests: 4 `kit` notes in 3 of 3 stories, also reported by #911, #918 and #920.
The one change most worth making: strip `.kt` as well as `.java` in `kit/scripts/verify.py`'s `test_classes()`.

## Where the time went

| | Time |
|---|---|
| agents (by agent) | developer 1h 01m, reviewer 7m, deployer 25m, tester 2m |
| your gates | 0m |
| waiting for a lane (by cause) | none |
| merge queue | 0m (11s) |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| #924 | shipped | 17m | 17m | 0m | 0m | 1 | 0 | 0 | 0 | 4 |
| #925 | shipped | 30m | 30m | 0m | 0m | 1 | 0 | 0 | 0 | 3 |
| #926 | shipped | 47m | 48m | 0m | 0m | 1 | 0 | 0 | 0 | 2 |

## Against the past 7 sprints

Compared with the previous 7 finished sprints: `2026-12-22-telegram-chat-and-email`, `2026-12-23-visits-chat-calendar`, `2026-12-24-visit-fee-and-renewal`, `2026-12-24-visit-fee-renewal`, `2026-12-25-demo-renewal-and-sandbox-rename`, `2026-12-25-visit-card-and-demo-visits`, `2026-12-26-offer-proposal-resend`. The median is the baseline; lower is better except shipped stories.

| Metric | This sprint | Past 7 median | Change |
|---|---|---|---|
| Shipped stories | 3 | 3 | 0% |
| Active time per shipped story | 16m | 50m | -68% |
| Median lead time per shipped story | 30m | 43m | -31% |
| Agent time per shipped story | 32m | 1h 04m | -50% |
| Your gates per shipped story | 0m | 0m | — |
| Wait for a lane per shipped story | 0m | 30m | -100% |
| Merge queue per shipped story | 0m | 2m | -98% |
| Stopped time per shipped story | 0m | 0m | — |
| Review rounds per shipped story | 1 | 1 | 0% |
| Plan revisions per shipped story | 0 | 0.42 | -100% |
| Handoffs per shipped story | 0 | 0 | — |
| Blocking findings per shipped story | 0 | 0 | — |

Improved 6 of 12 metrics against the median.

| Sprint | Shipped | Active/story | Lead | Agents/story | Gates/story | Rounds/story | Findings/story |
|---|---|---|---|---|---|---|---|
| 2026-12-22-telegram-chat-and-email | 10 | 1h 47m | 1h 04m | 1h 16m | 41m | 1 | 0 |
| 2026-12-23-visits-chat-calendar | 4 | 44m | 1h 39m | 1h 33m | 0m | 1 | 0 |
| 2026-12-24-visit-fee-and-renewal | 7 | 1h 11m | 38m | 1h 15m | 0m | 1.43 | 1.57 |
| 2026-12-24-visit-fee-renewal | 0 | — | — | — | — | — | — |
| 2026-12-25-demo-renewal-and-sandbox-rename | 2 | 49m | 49m | 48m | 0m | 1.5 | 2 |
| 2026-12-25-visit-card-and-demo-visits | 2 | 6m | 11m | 10m | 0m | 1 | 0 |
| 2026-12-26-offer-proposal-resend | 3 | 51m | 34m | 53m | 0m | 1 | 0 |
| 2026-12-28-mandate-offer-assignment-stats | 3 | 16m | 30m | 32m | 0m | 1 | 0 |

Active time per shipped story fell to 16m (974s), down 68% from the 50m median (3020s) and from 51m in the previous sprint (3077s); agent time per shipped story fell 50% to 32m (1921s) from a 1h 04m median (3864s), and median lead time fell 31% to 30m (1804s) from 43m (2632s). Wait for a lane per shipped story fell 100% to 0s (median 1848s) and merge queue to 4s (-98%, median 176s), as three stories ran in three lanes with no lock or blocker waits. Shipped stories stayed at 3 and review rounds at 1.0, with no plan revisions, handoffs, stopped time or blocking findings.

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| kit | 4 | `verify.py fast` keeps `.kt` on `-Dtest` and runs 0 tests (#924, #925, #926); #924: a fresh worktree's fast run fails `page-script-tests` before the template fixtures are written |
| off-plan | 1 | #925 Task 2 Step 6: skipped local `mvn verify` — developer instructions forbid `verify.full` before push and CI ran it green |
| plan | 1 | #926 Task 1 Step 5 expects AC4 green while Task 2 still names the old fields |
| repo | 1 | #924 reviewer: profile still names `ndopify-demo` while HEAD has `ndopify-sandbox` |
| tooling | 1 | #924 reviewer: own-PR approval had to be posted as a `COMMENT` review |
| env | 1 | #925 deployer: PR check build ran 13m51s |

Findings by category: none reported.

## Findings

### 1. `verify.py fast` keeps `.kt` on `-Dtest` and silently runs zero tests

- **Cost:** 4 `kit` notes, in 3 of 3 stories (#924, #925, #926); the same note appears in earlier sprint logs: #911 (2026-12-25), #918 and #920 (2026-12-26).
- **Evidence:** `~/.bir/kit/scripts/verify.py:252-260` strips only `.java` from a `--tests` path, and line 312 passes the result to `-Dtest`; events.log notes at 16:44:30 (#924), 16:56:28 (#925) and 17:01:15 (#926). The #924 developer also notes a fresh worktree's fast run fails `page-script-tests` before the template fixtures exist (`modules/ndopify-partner-central/AGENTS.md:190-193` says the page-script test needs the fixtures the template tests write).
- **Cause:** seen (the script strips only `.java`).
- **Proposal (Kit):** in `kit/scripts/verify.py`, `test_classes()` strips `.kt` as well as `.java`, so a Kotlin test path becomes the class name `-Dtest` runs.

### 2. Plans still prescribe a local full `mvn verify` that the developer rules forbid before the push

- **Cost:** 1 `off-plan` note (#925) and #926's developer notes defer the full verify to CI; repeated in the logs of #898 (2026-12-25), #918 and #920 (2026-12-26).
- **Evidence:** plan #925 Task 2 Step 6, `mvn -pl modules/ndopify-server -am verify` (plan lines 453-457); `~/.bir/kit/agents/developer.md:351` "Do not run `verify.full` before the push"; events.log note at 16:56:28 (#925).
- **Cause:** seen (the plan step contradicts the agent rule).
- **Proposal (Work):** analyst plans ask for targeted `verify.fast` / `verify.compile` only, and say that CI runs the module's full verify.

### 3. #926's 47m lead is the longest, driven by a 16m `ndopify-server-main` workflow run

- **Cost:** lead 2864s, over 1.5× the sprint's 1804s median lead; deployer 1029s of the story's 48m agent time.
- **Evidence:** metrics.json; PR #929 merged 17:04:18; the 8 deployment runs started 17:04:20-21, and `ndopify-server-main` (run 52343366040) ended 17:20:27 (16m06s) while the other seven ended 17:05:20–17:09:10; #925's merge at 16:59:04 saw `ndopify-server-main` finish in 2m47s. The #926 deployer report lists eight run URLs without a duration.
- **Cause:** seen for the wait (run timestamps); the cause of the slow run is not verified (see open questions).
- **Proposal (Kit):** in `kit/agents/deployer.md`'s report, `NOTES` names the workflow run that held the merge and its duration, so the retro can attribute the wait without reading eight run URLs.

### 4. Lane use 47.71% is a 3-story queue against a 4-lane cap, not idle lanes

- **Cost:** `run.lane_utilization` 0.4771, under the retro's 50% outlier line.
- **Evidence:** events.log `run.start` at 16:33:21 has `queued=3 cap=4`; run.md lists 3 stories; lanes A and B were free from 16:47:23 and 16:58:32 (`lane.free`) while #926 ran alone.
- **Cause:** seen (three Ready stories for four lanes).
- **Proposal (Kit):** in `kit/skills/retro-sprint/SKILL.md` §3, compare lane use with the queue-to-cap ratio (at most 75% here) so an under-filled queue is not flagged as an outlier.

### 5. #926 Plan Task 1 Step 5 expects the cross-module AC4 scan green before Task 2 removes the Partner Central references

- **Cost:** 1 `plan` note (#926).
- **Evidence:** plan #926 lines 337-341 (Task 1 Step 5 expects `AgentStatsLegacyFieldTest` PASS) against line 262 (the test scans every module's `src/main`) and Task 2's Partner Central files; developer note at 17:01:15 says AC4 stayed red after Task 1 until Task 2 removed the last old names, then re-ran green.
- **Cause:** seen (plan ordering).
- **Proposal (Work):** in #926's plan the AC4 green check belongs to Task 2, or its Task 1 scan covers only `dto` and `server`.

## Recommendations

1. Strip `.kt` as well as `.java` in `kit/scripts/verify.py`'s `test_classes()` (Kit; finding 1).
2. Stop writing a local full `mvn verify` step into plans; ask for targeted `verify.fast` and state that CI runs the module's full verify (Work; finding 2).
3. Correct #926's plan so the cross-module AC4 check is expected in Task 2, not Task 1 Step 5 (Work; finding 5).
4. Have the deployer's report name the workflow run that held the merge and its duration (Kit; finding 3).
5. Qualify the retro's lane-use outlier by the queue-to-cap ratio (Kit; finding 4).

## Open questions

- Why did `ndopify-server-main` run 52343366040 take 16m06s against 2m47s for the same workflow in #925's merge five minutes earlier? Runner queueing or a slow step was not looked at.
- Did the #924 reviewer read `.agents/project-profile.yaml` from the primary checkout? That checkout is at `291a4c0a2`, behind `origin/main` `3c22b843e`, whose profile already names `ndopify-sandbox` (`modules/ndopify-sandbox`, lines 71 and 141-144), not `ndopify-demo`.
- Is a `COMMENT` review still the intended way to record an approval on the user's own PR, or does this workflow need a separate GitHub identity for approvals (`~/.bir/kit/references/harnesses.md`, *What holds where*)?

<sub>build · deepseek/deepseek-flash · via OpenCode · from events.log and metrics.json</sub>
