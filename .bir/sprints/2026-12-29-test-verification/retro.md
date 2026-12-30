# Retro — 2026-12-29-test-verification

Four stories shipped in one serial chain, 2026-12-30 00:24–15:14 UTC (wall 14h 50m): 4 shipped, 0 dropped, 0 skipped, 0 left; 4 lanes configured, 24% used; no gates, no handoffs, no stops, no resumes.

## In short

The sprint shipped its four stories but verified zero acceptance criteria: the profile has no `environment.test`, so the tester fell back to the mocked sandbox or hit unset secrets.
The four stories were one dependency chain, so one lane of four ran and ~8h went to waiting on the previous story, plus a ~9h overnight idle on #955.
The one change most worth making: configure `environment.test` (URLs, `QA_SIGN_IN_SECRET`, `QA_EMAIL_DOMAIN`) before the next TEST-verification sprint.

## Where the time went

| | Time |
|---|---|
| agents — analyst | 21m |
| agents — developer | 1h 44m |
| agents — reviewer | 1h 08m |
| agents — deployer | 42m |
| agents — tester | 33m |
| your gates | 0m |
| waiting for a lane — on #952 | 4h 32m |
| waiting for a lane — on #954 | 3h 28m |
| merge queue | 41s |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| #952 | shipped | 1h 45m | 1h 52m | 0m | 0m | 1 | 1 | 0 | 0 | 7 |
| #953 | shipped | 1h 00m | 54m | 0m | 1h 45m | 1 | 1 | 0 | 0 | 5 |
| #954 | shipped | 41m | 58m | 0m | 2h 46m | 1 | 0 | 0 | 0 | 5 |
| #955 | shipped | 11h 20m | 44m | 0m | 3h 28m | 1 | 1 | 0 | 0 | 7 |

## Against the past 7 sprints

Compared with the previous 7 finished sprints. The median is the baseline; lower is better except shipped stories.

| Metric | This sprint | Past 7 median | Change |
|---|---|---|---|
| Shipped stories | 4 | 3 | +33% |
| Active time per shipped story | 3h 42m | 50m | +342% |
| Median lead time per shipped story | 1h 23m | 36m | +129% |
| Agent time per shipped story | 1h 07m | 51m | +32% |
| Your gates per shipped story | 0m | 0m | — |
| Wait for a lane per shipped story | 2h 00m | 21m | +448% |
| Merge queue per shipped story | 0m | 0m | +67% |
| Stopped time per shipped story | 0m | 0m | — |
| Review rounds per shipped story | 1 | 1.12 | -11% |
| Plan revisions per shipped story | 0.75 | 0.31 | +142% |
| Handoffs per shipped story | 0 | 0 | — |
| Blocking findings per shipped story | 0 | 0.12 | -100% |

Improved 3 of 12 metrics against the median.

| Sprint | Shipped | Active/story | Lead | Agents/story | Gates/story | Rounds/story | Findings/story |
|---|---|---|---|---|---|---|---|
| 2026-12-24-visit-fee-and-renewal | 7 | 1h 11m | 38m | 1h 15m | 0m | 1.43 | 1.57 |
| 2026-12-24-visit-fee-renewal | 0 | — | — | — | — | — | — |
| 2026-12-25-demo-renewal-and-sandbox-rename | 2 | 49m | 49m | 48m | 0m | 1.5 | 2 |
| 2026-12-25-visit-card-and-demo-visits | 2 | 6m | 11m | 10m | 0m | 1 | 0 |
| 2026-12-26-offer-proposal-resend | 3 | 51m | 34m | 53m | 0m | 1 | 0 |
| 2026-12-28-mandate-offer-assignment-stats | 3 | 16m | 30m | 32m | 0m | 1 | 0 |
| 2026-12-29-lease-agreement | 4 | 58m | 56m | 1h 01m | 0m | 1.25 | 0.25 |
| 2026-12-29-test-verification | 4 | 3h 42m | 1h 23m | 1h 07m | 0m | 1 | 0 |

Active time per shipped story tripled (50m → 3h 42m, +342%) and median lead time more than doubled (36m → 1h 23m, +129%), while agent time rose only +32% (51m → 1h 07m): the slow-down is queueing, not work. Wait-for-lane per story went 21m → 2h 00m (+448%), and #955 idled ~9h overnight. Plan revisions doubled to 0.75/story (+142%) because the chained epic's plans drifted as each earlier merge touched the shared QA scripts.

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| env | 9 | missing `environment.test`, CI builds ~17.5 min, unset secrets, a connection reset |
| kit | 5 | `verify.py fast --tests` keeps the `.kt` suffix; `app-run.py open` sets no browser; an AC names a secret the profile lacks |
| off-plan | 5 | developer deviations, each small and explained (AC6 userId, a server_url argument, assertion scope) |
| plan | 2 | an AC expecting 403 where a search returns 200 empty; a plan step naming a kit file that does not ship |
| repo | 3 | the shared checkout sat on the stale `docs/network-environment-hygiene` branch |

## Findings

### 1. The TEST environment was never configured, so nothing was actually verified

- **Cost:** 4 stories shipped, 0 pass / 0 fail, 11 criteria "not verified" (4 + 3 + 2 + 2) — the whole epic's purpose (PRD-010, verify deployed stories on TEST) fell to the owner's manual QA.
- **Evidence:** profile `.agents/project-profile.yaml` has only `environment.sandbox` (no `environment.test`); tester notes #952/#953/#954 "the profile has no `environment.test.urls`"; #955 "QA_SIGN_IN_SECRET and QA_EMAIL_DOMAIN are unset"; metrics `verified` rows all `pass: 0, fail: 0`.
- **Cause:** the TEST URLs and secrets were never added to the profile or the checking machine before the sprint (seen).
- **Proposal (Process):** add `environment.test` (URLs, personas, `QA_SIGN_IN_SECRET`, `QA_EMAIL_DOMAIN`) before a TEST-verification sprint, and have the tester stop-and-ask rather than silently fall back to the mocked sandbox.

### 2. #955 sat idle ~9 hours overnight

- **Cost:** #955 lead time 11h 20m, the only story over 1.5× the shipped median (1h 23m).
- **Evidence:** `events.log` — #954 verified 04:11:33Z, #955 revise 13:15:50Z, a 9h 04m gap with no event; metrics `lead_seconds` 40822; no `run.wakeup`, `run.stop` or `run.resume`.
- **Cause:** the run sat overnight between human checkpoints with no agent dispatched (inferred from the timestamps and the empty gap).
- **Proposal (Process):** none proven — the gap is a person stepping away, not an agent defect; see open questions.

### 3. The four stories were one serial chain, so one lane of four ran

- **Cost:** ~8h 00m waiting for a lane (on #952 4h 32m, on #954 3h 28m); lane utilization 24%.
- **Evidence:** run.md queue reasons "after #952", "after #952, #953", "after #954"; `events.log` `story.wait` lines; metrics `wait_seconds` and `lane_utilization` 0.2372.
- **Cause:** the epic is a strict chain #952 → #953 → #954 → #955, each building on the previous, and #955 also waits on bir#188 (seen).
- **Proposal (Process):** a strictly serial chain cannot use more than one lane — run it with one lane, and don't charge its "wait for a lane" against the sprint.

### 4. `verify.py fast --tests` keeps the `.kt` suffix, so Maven ran no test

- **Cost:** hit in 3 stories (#953, #954, #955); each agent re-ran `mvn` directly after a silent empty test pass.
- **Evidence:** `verify.py:256` strips only `.java` (`if name.endswith(".java")`); notes #953 developer, #954 developer, #955 analyst all report surefire ran no test.
- **Cause:** the class-name helper only strips `.java`, not `.kt` (seen).
- **Proposal (Kit):** strip `.kt` too in `verify.py` `test_classes` — with `-DfailIfNoTests=false`, an empty pass is silent.

### 5. The shared checkout sat on a stale branch

- **Cost:** two reviewers (#952, #955) read the project documents from `origin/main` and the PR worktree because the checkout lacked `ARCHITECTURE.md` and `scripts/`.
- **Evidence:** reviewer notes #952 and #955; `git branch --show-current` → `docs/network-environment-hygiene`.
- **Cause:** the main checkout was left on a stale feature branch (seen).
- **Proposal (Work/Process):** return the shared checkout to `main` after work, or have agents read the project documents from `origin/main` regardless of the checked-out branch.

### 6. Three plans drifted and needed revision

- **Cost:** 3 revisions (0.75/story vs the 0.31 median, +142%); ~21m of analyst time plus a `plan.drift` check each.
- **Evidence:** `plan.drift` events for #952, #953, #955 (`revise=yes`, paths `scripts/qa-*.py`, `AGENTS.md`, `README.md`); metrics `revises_per_shipped` 0.75.
- **Cause:** all four plans were based on commit `b50f980…`, and each earlier merge touched the shared QA scripts the later plans also edit (seen).
- **Proposal (Work):** for a chained epic, rebase each later plan onto the previous story's merge before grooming, so the drift is caught then rather than at the lane.

### 7. CI build ~17.5 min dominated the merge phase

- **Cost:** the deployer spent 42m across four stories, mostly waiting for the PR build check (17m 59s for #952, 17m 28s for #955).
- **Evidence:** deployer/developer notes #952 and #955; metrics `deployer` agent time 2568s.
- **Cause:** the server PR build check on CI takes ~17.5 min (seen).
- **Proposal (Process):** none proven — CI speed is not an agent's lever; noted so the merge phase's "agent time" is not read as deployer work.

### 8. Two malformed FRICTION notes

- **Cost:** two `phase.note` lines the retro could not classify ("unknown note kind").
- **Evidence:** anomalies in metrics — #953 developer `kind="ran mvn directly as the plan names" text="-"`; #955 reviewer `kind="resolved by reading origin/main and the PR head" text="-"`.
- **Cause:** the agent put the note text in the `kind` field and left `text` empty (seen in the log).
- **Proposal (Kit):** have the report schema reject or normalize a `FRICTION` entry whose kind is not one of the fixed values.

## Recommendations

1. Configure `environment.test` in the profile — URLs, QA personas, `QA_SIGN_IN_SECRET`, `QA_EMAIL_DOMAIN` — before any TEST-verification sprint; without it the tester cannot verify anything (Process; finding 1).
2. Fix `verify.py` to strip the `.kt` suffix, so `fast --tests` actually runs the named Kotlin tests (Kit; finding 4).
3. Keep the shared checkout on `main`, or read project documents from `origin/main`, so agents don't read a stale tree (Work/Process; finding 5).
4. Run a strictly serial chain with one lane, and treat its "wait for a lane" as by design rather than sprint overhead (Process; findings 2, 3).

## Open questions

- Was the ~9h overnight gap on #955 the person stepping away, or did the sprint stop dispatching a story that already had a lane? The log has no `run.stop`, `run.wakeup` or `run.resume` to say which.
- Did #955's wait on bir#188 (the PRD names it) add to its lead time beyond the #954 blocker?

<sub>investigator · deepseek/deepseek-v4-pro#high · via OpenCode · from events.log and metrics.json</sub>
