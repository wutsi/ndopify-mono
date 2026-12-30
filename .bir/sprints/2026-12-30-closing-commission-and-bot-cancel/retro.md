# Retro — 2026-12-30-closing-commission-and-bot-cancel

2026-12-30, 22:44–23:18 UTC: one 34-minute active run, a single lane (one runnable story). Shipped 1 (#945), dropped 3 (#941, #942, #943), skipped 1 (#940), left 0. No gates, one plan revision, no handoffs, no findings.

## In short

The sprint shipped only 1 of its 5 stories: the closing-commission chain (#940–#943) collapsed at queue-build because #940 was still *Deploying*, not *Ready*, so it was skipped and its three dependents dropped in turn. The one change most worth making is to start a sprint only once its leading story is Ready — or wait for a mid-deployment blocker instead of skipping it.

## Where the time went

| | Time |
|---|---|
| agents (analyst 1m, developer 21m, reviewer 3m, deployer 4m, tester 2m) | 32m |
| your gates | 0m |
| waiting for a lane (by cause) | none |
| merge queue | 0m |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes | Cost |
|---|---|---|---|---|---|---|---|---|---|---|---|
| #940 | skipped | — | 0m | 0m | 0m | 0 | 0 | 0 | 0 | 0 | — |
| #941 | dropped | — | 0m | 0m | 0m | 0 | 0 | 0 | 0 | 0 | — |
| #942 | dropped | — | 0m | 0m | 0m | 0 | 0 | 0 | 0 | 0 | — |
| #943 | dropped | — | 0m | 0m | 0m | 0 | 0 | 0 | 0 | 0 | — |
| #945 | shipped | 32m | 32m | 0m | 0m | 1 | 1 | 0 | 0 | 4 | $0.37 |

## What it cost

$0.39 total, as the harness recorded it (deepseek). 569.3k tokens in, 127.9k out, 0 cache writes, 29.4M cache reads. The past 7 sprints recorded no cost, so there is no cost trend to compare against.

| Agent | Cost | Output tokens |
|---|---|---|
| analyst | $0.03 | 15.3k |
| developer | $0.13 | 61.7k |
| reviewer | $0.17 | 17.6k |
| deployer | $0.01 | 6.1k |
| tester | $0.03 | 17.9k |
| bir | $0.02 | 9.2k |

## Against the past 7 sprints

Compared with the previous 7 finished sprints; the median is the baseline, lower is better except shipped stories.

| Metric | This sprint | Past 7 median | Change |
|---|---|---|---|
| Shipped stories | 1 | 3 | -67% |
| Active time per shipped story | 34m | 50m | -31% |
| Median lead time per shipped story | 32m | 41m | -22% |
| Agent time per shipped story | 32m | 51m | -36% |
| Your gates per shipped story | 0m | 0m | — |
| Wait for a lane per shipped story | 0m | 21m | -100% |
| Merge queue per shipped story | 0m | 0m | -67% |
| Stopped time per shipped story | 0m | 0m | — |
| Review rounds per shipped story | 1 | 1 | 0% |
| Plan revisions per shipped story | 1 | 0.54 | +85% |
| Handoffs per shipped story | 0 | 0 | — |
| Blocking findings per shipped story | 0 | 0 | — |
| LLM cost per shipped story | $0.37 | — | — |

Improved 5 of 12 metrics against the median.

| Sprint | Shipped | Active/story | Lead | Agents/story | Gates/story | Rounds/story | Findings/story | Cost/story |
|---|---|---|---|---|---|---|---|---|
| 2026-12-24-visit-fee-renewal | 0 | — | — | — | — | — | — | — |
| 2026-12-25-demo-renewal-and-sandbox-rename | 2 | 49m | 49m | 48m | 0m | 1.5 | 2 | — |
| 2026-12-25-visit-card-and-demo-visits | 2 | 6m | 11m | 10m | 0m | 1 | 0 | — |
| 2026-12-26-offer-proposal-resend | 3 | 51m | 34m | 53m | 0m | 1 | 0 | — |
| 2026-12-28-mandate-offer-assignment-stats | 3 | 16m | 30m | 32m | 0m | 1 | 0 | — |
| 2026-12-29-lease-agreement | 4 | 58m | 56m | 1h 01m | 0m | 1.25 | 0.25 | — |
| 2026-12-29-test-verification | 4 | 3h 42m | 1h 23m | 1h 07m | 0m | 1 | 0 | — |
| 2026-12-30-closing-commission-and-bot-cancel | 1 | 34m | 32m | 32m | 0m | 1 | 0 | $0.37 |

Shipped stories fell from a median of 3 to 1 (-67%), yet every per-story time improved — active 34m vs 50m (-31%), lead 32m vs 41m (-22%), agent time 32m vs 51m (-36%), wait 0m vs 21m (-100%). The drop is not slowness: the closing-commission chain fell at queue-build (finding 1), leaving a single-story run with no lane contention, so the time "improvements" mostly reflect the collapsed queue rather than real gains. Plan revisions per shipped story rose to 1.0 from 0.54 (+85%), but with one shipped story that sample is noise.

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| env | 1 | tester — Telegram manual checks cannot be followed on TEST (no Telegram origin or persona) |
| kit | 1 | reviewer — `gh pr review --approve` refused on the shared identity, verdict posted as a comment |
| plan | 1 | developer — Task 1 check used `grep -c` which counts lines, not occurrences |
| repo | 1 | developer — a Telegram endpoint test held an old `/annuler` expectation not listed in the plan |

No blocking findings.

## Findings

### 1. The closing-commission chain collapsed at queue-build: #940 skipped, #941–#943 dropped

- **Cost:** 4 of 5 stories not shipped (1 skipped, 3 dropped).
- **Evidence:** `run.md` Progress table; `events.log` `story.skipped` 940 `not in Ready: Deploying`, `story.dropped` 941/942/943 `blocked by #940/#941/#942`; #940's PR #984 merged 22:41Z, deployed 22:45Z and verified PASS 22:46Z — two minutes after the sprint's 22:44Z start.
- **Cause:** seen — the sprint's queue was built at 22:44Z while its leading story #940 was in *Deploying*, not *Ready*, so it was skipped and its three dependents dropped in turn.
- **Proposal (Process):** build a sprint's queue only from Ready stories, and when a Ready story's blocker is mid-deployment, wait for it (or start the sprint after it) rather than skipping the blocker and dropping the whole chain. The closing-commission epic should have run after #940 reached In Testing/Done.

### 2. Telegram stories cannot be verified end-to-end on TEST

- **Cost:** 3 criteria (AC1–AC3) left *not verified*, manual QA for the user.
- **Evidence:** tester `env` note — *Telegram manual checks cannot be followed on TEST (no Telegram origin or persona, PRD-010 excludes Telegram conversations)*; `story.verified` `pass=0 fail=0 not_verified=3`, `qa_left="AC1, AC2, AC3, 2 Decided"`.
- **Cause:** seen — TEST has no Telegram origin or persona (PRD-010 excludes Telegram conversations), so only the test-covered AC4 was verifiable.
- **Proposal (Process):** accept that Telegram-dependent stories always leave manual QA, or add a Telegram persona/origin to the TEST environment so AC1–AC3 can be exercised.

### 3. An unescaped newline in a tester note corrupted the events log

- **Cost:** 1 anomaly; the *PRD-010 excludes Telegram conversations* half of the note was recorded as an unknown note kind and lost from the `env` note count.
- **Evidence:** `metrics.json` anomalies — *unknown note kind PRD-010 excludes Telegram conversations)*; `events.log` lines 30–31 split one `phase.note` into two.
- **Cause:** seen — the tester's `FRICTION` text held a line break that `sprint.py` did not escape (the events-log table says a line break is written as `\n`), so the line split and the second half became a malformed event.
- **Proposal (Kit):** `sprint.py` should escape newlines in `FRICTION` note text when writing the log, so a multi-line note stays one line.

### 4. #945's plan drifted on four shared test files, forcing a revision

- **Cost:** 1 plan revision (analyst 89s).
- **Evidence:** `events.log` `plan.drift` `story=945 commits=2 revise=yes`; `git log ea2608c4..cd27aaaff` on the four test files shows `35e9d8dbc` (share Spring contexts across tests, #974) and `8a2ccdc82` (boot a fresh context for the Telegram registration test).
- **Cause:** seen — story #974 shared the Spring test contexts across the Telegram test files after #945's plan was groomed, so the plan's base was stale.
- **Proposal (Work):** when a story's tests share files with a recently-merged test-infrastructure change (#974), re-base the plan before the sprint. `plan.drift` caught it, but grooming #945 after #974 merged would have avoided the revision.

### 5. A brittle plan check counted lines instead of occurrences

- **Cost:** developer friction — a check that cannot pass as written.
- **Evidence:** developer `plan` note — *Task 1 check expects `grep -c 'cancel-idle' index.html` to print at least 2 but the link line carries both occurrences on one line*; plan line 274 confirms the check `grep -c 'cancel-idle' …/index.html` prints at least `2`.
- **Cause:** seen — `grep -c` counts matching lines, and both `cancel-idle` occurrences in `index.html` sit on one line, so the check undercounts.
- **Proposal (Work):** plan QA greps that count occurrences should use `grep -o <pattern> | wc -l`, or count states/links rather than raw string occurrences.

## Recommendations

1. Start a sprint only once its leading story is Ready, or wait for a mid-deployment blocker instead of skipping it (Process; finding 1).
2. Decide how Telegram-dependent stories are verified on TEST — accept the manual QA, or add a Telegram persona/origin (Process; finding 2).
3. Escape newlines in `FRICTION` note text in `sprint.py` so a note never splits the log (Kit; finding 3).
4. Re-base a plan whose tests share files with a merged test-infrastructure change before the sprint runs (Work; finding 4).
5. Use `grep -o | wc -l` for occurrence-counting checks in plans (Work; finding 5).

## Open questions

- Was the closing-commission epic meant to run in this sprint, or was #940 already being shipped separately by `bir-ship 940`? If the latter, the sprint should not have re-queued a story already in flight.
- Can a Telegram persona/origin be added to TEST, or is leaving Telegram stories to manual QA the standing decision?

<sub>investigator · deepseek/deepseek-v4-pro#high · via OpenCode · from events.log and metrics.json</sub>
