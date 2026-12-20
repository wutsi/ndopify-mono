# Retro — 2026-12-19-telegram-onboarding

Run 2026-12-20 00:20Z → 13:43Z (13h 23m wall, 0m stopped), 4 lanes configured (10 % used), 5 shipped / 0 dropped / 0 skipped / 1 left, 0 stops, 8 wake-ups.

## In short

What cost the most was waiting, not working: the #786 plan gate alone accounts for 7h 19m of gates, and the same blocked session delayed #783's deployer report by 7h 15m; all five stories needed the one `db` lock, so lane use was 10 % and lane waits 3h 58m.
The one change most worth making: make a gate visible in the reply text before any question UI, so an interrupted question tool cannot hide the gate (finding 1).

## Where the time went

| | Time |
|---|---|
| agents (by agent) | developer 1h 45m · reviewer 21m · deployer 8h 26m · analyst 10m |
| your gates | 7h 25m |
| waiting for a lane (by cause) | lock:db 3h 58m · #752 56m |
| merge queue | 0m |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| #752 | shipped | 2h 31m | 54m | 0m | 0m | 2 | 0 | 1 | 0 | 0 |
| #753 | shipped | 1h 48m | 35m | 5m | 56m | 2 | 2 | 0 | 0 | 0 |
| #759 | shipped | 1h 16m | 40m | 0m | 0m | 1 | 0 | 0 | 0 | 0 |
| #783 | shipped | 8h 10m | 8h 00m | 0m | 1h 31m | 2 | 0 | 0 | 0 | 0 |
| #786 | shipped | 8h 23m | 33m | 7h 19m | 2h 26m | 1 | 2 | 0 | 0 | 0 |
| #793 | left | — | 0m | 0m | 0m | 0 | 0 | 0 | 0 | 0 |

(`Revisions` counts the analyst `revise` phases, two per revised plan: gate + resumed `done` — two plans were revised, #753 and #786.)

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| — | 0 | nothing reported in `metrics.json` |

Nothing in `metrics.json` (`counts.findings: {}`, `counts.notes: {}`) — the events log has no keys for them (finding 7).

## Findings

### 1. The #786 plan gate held the run for 7h 19m and hid #783's deployer report for 7h 15m

- **Cost:** gates 7h 25m overall, 7h 19m on #786 (lead 8h 23m); #783's deployer phase 7h 15m of its 8h 10m lead.
- **Evidence:** events.log `gate.open` #786 05:22:01Z → `gate.answer` 12:37:14Z (26113 s in `metrics.json`), then analyst `gate.open` 12:39:49Z → `gate.answer` 12:43:55Z; #783 deployer `phase.start` 05:20:02Z, issue #783 closed 05:37:32Z (GitHub `updated_at`), `phase.end` logged only 12:34:51Z; the 05:41Z alarm and the deployer's report surfaced at 12:34Z together with the user's message.
- **Cause:** seen — the gate's `question` tool call was interrupted at 05:22Z ("Tool execution interrupted") and the session sat waiting until the user asked "are you stalled?" at 12:34:45Z, when the gate was re-shown as text. Reported by the user (follow-up): the gate went unanswered because they were asleep, and they have since updated bir to auto-answer gates after 30 minutes.
- **Proposal (Kit):** `kit/skills/ship-sprint/SKILL.md` *Reports* (gate rows) — put the gate's `NOTES` in the reply text before asking, so an aborted or unsupported question UI never leaves the gate invisible, and state the pause in `run.md` as waiting on the answer; the 30-minute auto-answer update covers the absent-user wait, not the hidden-gate window before the user noticed.

### 2. All five stories needed the one `db` lock: 10 % lane use and 3h 58m waiting for a lane

- **Cost:** lane utilization 0.103 of 4 lanes; wait `lock:db` 3h 58m (#783 1h 31m, #786 2h 26m) plus #752 56m; five stories ran one at a time in lane A.
- **Evidence:** run.md *Components* column (all include `server`); `.agents/project-profile.yaml` (`server.locks: [db]`); `metrics.json` `run.lane_utilization` and `time.wait_seconds`; events.log `story.wait` #783 and #786 on `lock:db` at 02:53:05Z, `lane.assign` #786 at 05:19:58Z.
- **Cause:** seen — `server` declares `locks: [db]` and every queued story touched `server` (four of five were server-only).
- **Proposal (Kit):** `kit/skills/ship-sprint/SKILL.md` *Lanes and resource locks* + `kit/scripts/sprint-retro.py` — compute the effective lane cap from the queue's locks before `run.start` (1 here) and report utilization against it, not the profile's 4.

### 3. Every watchdog wake-up was a false alarm and each left an anomaly in the log

- **Cost:** 8 wake-ups, 8 recovered phases, 8 anomalies (`phase.start` twice without `phase.end`); every recovered phase was healthy and ended `done`.
- **Evidence:** `metrics.json` `run.wakeups: 8` and the 8 `anomalies` lines; events.log `run.wakeup` at 01:00:27Z, 01:40:36Z, 02:20:58Z, 03:01:11Z, 03:41:20Z, 04:21:27Z, 05:01:40Z, 13:17:26Z; e.g. #783 developer `phase.start` 04:24:53Z, resumed 05:01:40Z, `phase.end` 05:18:54Z.
- **Cause:** seen — `sprint.watchdog` (40 min) is shorter than several real phases (developer 42m on #783, deployer 43m on #786, 13–17m CI builds); `ship-sprint` logs a new `phase.start` with `resume=yes` for a session still open, which `sprint-retro.py` flags as an anomaly.
- **Proposal (Kit):** `kit/scripts/sprint-retro.py` — treat a `phase.start` with `resume=yes` for an open session as a continuation, not an anomaly; and `kit/skills/ship-sprint/SKILL.md` *Wake-up* — check whether the session is still alive before injecting a resume prompt, and raise the default watchdog above typical phase length.

### 4. Three of five stories needed a second review round, mostly for tests and stale names

- **Cost:** #752, #753, #783 each had 2 review rounds; second developer passes 12m (#752, 734 s), 2m (#753, 114 s), 17m (#783, 1034 s); reviewer time 21m total.
- **Evidence:** PR #805 Round 1 (01:09:20Z: F1 dead `OnboardingPhotoService.clear()`, F2 TTL fixture); PR #808 Round 1 (03:52:24Z: F1 stale `AC10` test name in `OnboardingCopyTest.kt:1036`, two notes); PR #809 Round 1 (F1 AC4 "skipped key facts" not proven by a test, two notes); each closed on round 2.
- **Cause:** seen — the reviewers found tests or names the change left stale, or an acceptance criterion without its named test; no logic error was the cause.
- **Proposal (Work):** the plan's test list should name every existing test, KDoc and helper the change renames or removes, and the developer updates them in the same task.

### 5. Both plans the developer gated on were stale against `main`

- **Cost:** 2 plan gates (#753, #786), 4 analyst `revise` phases, analyst time 10m across both, developer gate time 3m.
- **Evidence:** #753 gate NOTES — the plan required the per-tenant TTL column and `V49_0` that #752 dropped; #786 gate NOTES — the plan required `V45_1` after `V50_0`, six-step copy against the merged eight-step transaction-first flow, a rental-only type list against merged #750, and omitted the merged test files; plan revisions on `bir`: `9ecfc6b58` (#753) and `b39655600` (#786); events.log analyst phases 02:57:10Z–03:03:35Z and 12:37:23Z–12:47:04Z.
- **Cause:** seen — sibling stories of epic #748 were groomed before #750–#753 merged; the plans' migration versions, copy and file/test lists predated `main`.
- **Proposal (Work):** re-check the Ready plans of an epic against `origin/main` (migration head, step/copy meta, merged test list) when a sibling merges, before a developer picks them up.

### 6. The reviewer posted two opposite verdicts on #752's head, and the deployer refused to merge

- **Cost:** 1 `merge.handoff` (`unapproved`), PR #805's merge delayed 26m (review 01:55:02Z → merged 02:21:17Z), #752 lead 2h 31m.
- **Evidence:** PR #805 reviews: `Round 2 — Approved` at 01:54:45Z and `Round 2 — Changes requested (author)` at 01:55:02Z, both on head `28b500e7e`; the root's report said `APPROVAL: yes`; deployer phase 01:55:05Z → handoff 01:55:42Z with `NEXT: review 805`; Round 3 approved 02:18:49Z on `a5c3e9045`.
- **Cause:** seen — the reviewer session posted an approval and a changes-requested review 17 s apart on the same head and reported approval.
- **Proposal (Kit):** `kit/agents/reviewer.md` *The loop* — after posting, re-read the PR's reviews and make the newest review on the head the verdict reported; one review per round/head.

### 7. The events log cannot carry the agents' findings or notes, so the retro reports none

- **Cost:** `metrics.json` `counts.findings: {}` and `counts.notes: {}` for a sprint whose reviews carried findings in three stories and non-blocking notes in several.
- **Evidence:** `metrics.json` lines for `counts.findings`/`counts.notes`; events.log `phase.end` lines carry only agent, session, outcome, gate, approval, next, pr; `ship-sprint` *Events log* table accepts no notes/findings key; review bodies on PR #805, #808, #809.
- **Cause:** seen — `phase.end` has no key for findings/notes.
- **Proposal (Kit):** `kit/skills/ship-sprint/SKILL.md` *Events log* + `kit/scripts/sprint-retro.py` — add optional `findings`/`notes` counts or kinds to `phase.end` (the agents already report them), and parse them.

### 8. #793 is counted as `left` although it was never queued

- **Cost:** `counts.stories.left: 1` and a `left` row in this retro for a story with no events and no agent time.
- **Evidence:** events.log has no `story.queued`, `lane.assign` or phase for #793; the 00:20Z snapshot's five Ready items were #752, #753, #759, #783, #786; the board shows #793 `Ready`, updated 02:33:49Z; run.md contains a #793 row that the root did not write.
- **Cause:** seen — reported by the user (follow-up): they added the #793 row to run.md and will fix the skill; the log has no `story.queued` event for it, so metrics counts it as `left`.
- **Proposal (Kit):** `kit/skills/ship-sprint/SKILL.md` *Queue* — make a user-added story log `story.queued` when it is admitted (or keep the root as the only writer of run.md), so run.md rows and `events.log` stay consistent; a story that becomes Ready mid-run is shipped by the next `ship-sprint`.

## Keep

- Five for five shipped and deployed with no drops and no stops; four of five first deployments succeeded on attempt 1 (#752's deploy run needed attempt 2/3).
- Merges stayed in approval order and overlapped the next story; merge queue time was 0m.
- The developer plan gates caught real plan defects in #753 and #786 before any code; the #786 acceptance-criteria changes were approved through the gate.
- The deployer refused to merge PR #805 when the head had no valid approval — the guard held.

## Open questions

- Who pushed `a038c05f7` and `a5c3e9045` to PR #805 at 02:03:28Z and posted its Round 3 approval at 02:18:49Z? The sprint log shows no developer or reviewer phase between 01:55:42Z and 02:20:58Z. The user does not know (they were asleep); the commits carry a `developer` agent footer and the approval a `reviewer` agent footer (OpenCode, deepseek/deepseek-flash#high), so a session outside this sprint's dispatches operated the PR.

<sub>retro-sprint · deepseek/deepseek-flash · via OpenCode · from events.log and metrics.json</sub>
