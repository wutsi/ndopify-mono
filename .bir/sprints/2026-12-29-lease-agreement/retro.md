# Retro — 2026-12-29-lease-agreement

Run 2026-12-29T20:14:03Z → 2026-12-30T00:07:48Z, wall 3h 53m, 3 lanes (29 % used), no stops. 4 shipped (#934, #935, #936, #956), 0 dropped, 1 skipped (#958, blocked by #940), 0 left; 0 gates, 3 plan revisions, 0 handoffs.

## In short

One sequential dependency chain (the PRD-008 lease epic) ran on a single lane while the other two sat idle, so "wait for a lane" doubled the median lead time.
The first story merged off its plan in six places, and every later story's plan was written against that plan — not the merged code — so each of the three successors needed a revision.
The one change most worth making: rebase a dependent story's plan on its predecessor's merged code before it reaches the lane.

## Where the time went

| | Time |
|---|---|
| agents — developer | 2h 41m |
| agents — tester | 32m |
| agents — reviewer | 26m |
| agents — deployer | 13m |
| agents — analyst | 11m |
| your gates | 0m |
| waiting for a lane — #934 (blocker) | 3h 47m |
| waiting for a lane — #936 (blocker) | 23m |
| merge queue | 0m |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| #934 | shipped | 1h 07m | 1h 11m | 0m | 0m | 1 | 0 | 0 | 0 | 10 |
| #935 | shipped | 1h 32m | 1h 38m | 0m | 1h 07m | 2 | 1 | 0 | 1 | 9 |
| #936 | shipped | 44m | 48m | 0m | 2h 39m | 1 | 1 | 0 | 0 | 6 |
| #956 | shipped | 14m | 27m | 0m | 23m | 1 | 1 | 0 | 0 | 2 |
| #958 | skipped | — | 0m | 0m | 0m | 0 | 0 | 0 | 0 | 0 |

## Against the past 7 sprints

Compared with the previous 7 finished sprints; the median is the baseline; lower is better except shipped stories.

| Metric | This sprint | Past 7 median | Change |
|---|---|---|---|
| Shipped stories | 4 | 3 | +33% |
| Active time per shipped story | 58m | 46m | +25% |
| Median lead time per shipped story | 56m | 36m | +54% |
| Agent time per shipped story | 1h 01m | 51m | +21% |
| Your gates per shipped story | 0m | 0m | — |
| Wait for a lane per shipped story | 1h 02m | 21m | +185% |
| Merge queue per shipped story | 0m | 0m | -92% |
| Stopped time per shipped story | 0m | 0m | — |
| Review rounds per shipped story | 1.25 | 1 | +25% |
| Plan revisions per shipped story | 0.75 | 0.31 | +142% |
| Handoffs per shipped story | 0 | 0 | — |
| Blocking findings per shipped story | 0.25 | 0 | — |

Improved 2 of 12 metrics against the median.

| Sprint | Shipped | Active/story | Lead | Agents/story | Gates/story | Rounds/story | Findings/story |
|---|---|---|---|---|---|---|---|
| 2026-12-23-visits-chat-calendar | 4 | 44m | 1h 39m | 1h 33m | 0m | 1 | 0 |
| 2026-12-24-visit-fee-and-renewal | 7 | 1h 11m | 38m | 1h 15m | 0m | 1.43 | 1.57 |
| 2026-12-24-visit-fee-renewal | 0 | — | — | — | — | — | — |
| 2026-12-25-demo-renewal-and-sandbox-rename | 2 | 49m | 49m | 48m | 0m | 1.5 | 2 |
| 2026-12-25-visit-card-and-demo-visits | 2 | 6m | 11m | 10m | 0m | 1 | 0 |
| 2026-12-26-offer-proposal-resend | 3 | 51m | 34m | 53m | 0m | 1 | 0 |
| 2026-12-28-mandate-offer-assignment-stats | 3 | 16m | 30m | 32m | 0m | 1 | 0 |
| 2026-12-29-lease-agreement | 4 | 58m | 56m | 1h 01m | 0m | 1.25 | 0.25 |

This sprint shipped more (+33 %, 4 vs 3) but paid more per story: the wait for a lane nearly tripled (1h 02m vs 21m, +185 %) and the median lead time rose 54 % (56m vs 36m), both because the queue was one dependency chain that serialized on a single lane. Plan revisions also nearly tripled (+142 %, 0.75 vs 0.31) as each successor's plan went stale against its predecessor's merged code. Only the merge queue (−92 %) and review rounds improved.

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| off-plan | 9 | six from #934: added a `PhoneNumbers` helper (no `formatter.phone`), one shared `LeaseAgreementEndpoint.sql` fixture, 403 not 404 on the contract read, a `Contract.version` field, controller re-reads the source on local errors, two stale README expectations |
| repo | 7 | `AssignmentWordingTest` broken on `origin/main` by a docs alignment; entities' `equals` by id only; a session on the stale `docs/network-environment-hygiene` branch; the PR diff overstated against a stale `main` (110 vs 64 files); #935 tests pinned `CANCELLED` as absent |
| plan | 3 | the plan names `TenantFormatter.phone` (does not exist), per-test fixtures the codebase replaces with one shared fixture, and a version-stays-unchanged rule the `@Version` write rule contradicts |
| kit | 3 | `verify.py fast` passes the `.kt` suffix to `-Dtest` (0 tests); `qa-checklist.py apply` mis-reports the ticked set; `app-run.py open` has no JavaScript-disable option |
| tooling | 3 | `playwright-cli` defaults to the uninstalled Chrome channel (needs `PLAYWRIGHT_MCP_BROWSER=chromium`) |
| env | 2 | sandbox contract/signed-copy URLs use `127.0.0.1` outside the `localhost` origins allowlist; `fonts.googleapis.com` blocked |

Findings by category: readiness 1 — the signed contract dropped the security deposit when there was no advance rent.

## Findings

### 1. One sequential dependency chain ran on a single lane while two sat idle

- **Cost:** wall 3h 53m; wait for a lane 1h 02m per shipped story (+185 % vs 21m); lane utilization 29 %.
- **Evidence:** events.log — #935 and #936 queued `after #934`, #936 `after #934, #935`; every story took lane `A`. `metrics.json` `lane_utilization` 0.2926, `wait_seconds` #934 13623, #936 1395. The `plan.drift` lines for #935/#936 show the same lease-agreement files, so the chain is genuine.
- **Cause:** the lease epic (#933) was sliced into three stories that each build on the previous merged code; #958 was skipped (blocked by #940) and #956 arrived mid-run, so the two spare lanes had nothing else to run. (seen)
- **Proposal (Process):** when the queue is one dependency chain, fill the idle lanes with independent Ready stories, or run the chain in a low-lane sprint instead of leaving 3 lanes mostly empty.

### 2. #934 merged off its plan in six places, and the drift cascaded into a revision of every successor's plan

- **Cost:** 3 plan revisions (0.75 per story vs median 0.31, +142 %); 9 off-plan notes (6 from #934); the analyst's 11m plus rework in each successor.
- **Evidence:** #935 analyst note "merged off its plan, so the lease plan's per-test fixtures, TenantFormatter phone rule and 'no client call' local-error steps were stale"; #936 analyst note "Task 1 named per-story fixtures and #935 helper names that the merged code replaces". The #935 revision (commit `10efece72`) drops `Builds on: #934` and rewrites the fixtures, the phone helper and the error-rebuild steps to match the merged code. #934's 6 off-plan notes (`metrics.json`).
- **Cause:** #934's plan named things the code does not have — `formatter.phone`, per-test fixtures instead of one shared `LeaseAgreementEndpoint.sql`, 403 vs 404 on the contract read — so the developer deviated and merged. The successors' plans were written against #934's plan, not its merged code, so each was stale and went through the revise phase. (seen)
- **Proposal (Work):** write each dependent story's plan against its predecessor's merged code (not its plan), and have the developer's off-plan deviations recorded in a form the analyst applies to the dependent plans at once, so they do not each hit the revise phase.

### 3. The plan defects themselves: a nonexistent method, a wrong fixture strategy, a wrong write rule

- **Cost:** the developer's off-plan rework in #934 (the `PhoneNumbers` helper, the shared fixture, the `Contract.version` field, the controller re-read), plus three `plan` notes.
- **Evidence:** #934 developer note "TenantFormatter has no phone method the plan names, so a PhoneNumbers helper was added"; #936 developer note "Task 1 Step 1 expected cancel to leave the Contract's version unchanged, against the module's @Version write rule"; the #935/#936 `plan` notes.
- **Cause:** the plans name identifiers and a fixture strategy that do not match the codebase — the analyst did not check them against the code before filing. (seen)
- **Proposal (Work):** when grooming, verify each named method, fixture and write rule against the code (or a quick compile) before the plan reaches Ready.

### 4. `verify.py fast` keeps the `.kt` suffix and runs 0 tests

- **Cost:** a wasted `-Pfast` test run in #935; the developer had to pass the class name by hand.
- **Evidence:** #935 developer note "verify.py fast keeps the .kt file suffix and passes it to -Dtest, running 0 tests"; `~/.bir/kit/scripts/verify.py:252-257` strips only the `.java` suffix (`if name.endswith(".java")`), so `FooTest.kt` reaches `-Dtest` as `FooTest.kt`.
- **Cause:** `test_classes` never strips `.kt`. (seen)
- **Proposal (Kit):** in `verify.py`, strip the `.kt` suffix (as `.java` already is) when building `-Dtest`.

### 5. `playwright-cli` defaults to the uninstalled Chrome channel, so every verify session needs a workaround

- **Cost:** repeated set-up in three verifies (#934, #935, #956), each reopening sessions with `PLAYWRIGHT_MCP_BROWSER=chromium` / `browserName chromium`.
- **Evidence:** tester `tooling` notes in #934, #935 and #956, all naming the missing Chrome channel and the `chromium` workaround. `~/.bir/kit/scripts/app-run.py` sets `PLAYWRIGHT_MCP_*` env but no `browserName`. (reported — three independent tester notes agree; the kit file does not set a channel)
- **Proposal (Kit):** make `app-run.py` (or `playwright-cli`) default to `chromium`, and add a JavaScript-disable option to `app-run.py open`.

### 6. The sandbox's contract and signed-copy URLs use `127.0.0.1`, which the origins allowlist blocks

- **Cost:** the AC5 signed-copy download was blocked during #935's verify.
- **Evidence:** #935 tester note "the sandbox's signed-copy and contract-content URLs use http://127.0.0.1:8090, outside environment.sandbox.origins (http://localhost:8090), which blocked the download in AC5"; `SandboxMandates.kt:159` `CONTRACT_CONTENT_URL = "http://127.0.0.1:…"` while `SandboxListings.kt` `IMAGE_BASE_URL` uses `localhost` (its comment even notes the allowlist tells the two apart).
- **Cause:** the photos were fixed to `localhost` but the contract-content and signed-copy URLs were not. (seen)
- **Proposal (Work):** switch the sandbox's contract-content and signed-copy URLs to `localhost` to match `environment.sandbox.origins` and `IMAGE_BASE_URL`.

### 7. A malformed note line in `events.log`

- **Cost:** one note with an "unknown note kind"; the retro cannot read the second half of the developer's `kit` note.
- **Evidence:** `events.log` line 47: `kind="passed the class name instead" text="-"`, split from line 46's `kit` note about `verify.py fast`; reported by `sprint-retro.py` as an anomaly.
- **Cause:** the note text contained a line break that the log writer did not escape, so `sprint.py` split it into a second `phase.note` whose `kind` field took the leftover text. (inferred from the two adjacent lines)
- **Proposal (Kit):** escape newlines in `phase.note` text (or have the report format not emit raw newlines in a `FRICTION` entry), and treat an unknown `kind` as text, not a new kind.

## Recommendations

1. Fill idle lanes with independent Ready stories, or run a single dependency chain in a low-lane sprint (Process; finding 1).
2. Rebase each dependent story's plan on its predecessor's merged code and record off-plan deviations so the successors stop needing a revise (Work; finding 2).
3. In `verify.py`, strip the `.kt` suffix for `-Dtest`; default the test browser to `chromium` and add a no-JS option to `app-run.py`; escape newlines in `phase.note` text (Kit; findings 4, 5, 7).
4. Align the sandbox's contract-content and signed-copy URLs with the `localhost` origins allowlist (Work; finding 6).
5. Check named methods, fixtures and write rules against the code when grooming a plan, so the plan stops naming what does not exist (Work; finding 3).

## Open questions

- Was there other Ready work the sprint could have pulled into the idle lanes, or was the board empty outside this epic? (The run file shows only #958 skipped as blocked and #956 added mid-run.)
- Why did the reviewer categorize the security-deposit finding (PR #950, round 1) as `readiness` rather than a functional defect, and does that category cost anything in reporting?

<sub>investigator · deepseek/deepseek-v4-pro#high · via OpenCode · from events.log and metrics.json</sub>
