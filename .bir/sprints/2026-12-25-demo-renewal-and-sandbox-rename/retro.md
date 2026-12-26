# Retro — 2026-12-25-demo-renewal-and-sandbox-rename

2026-12-25 23:03 to 2026-12-26 00:42 UTC. 1 lane of 4 used. 2 shipped, 0 dropped, 0 skipped, 0 left.

## In short

Both stories shipped in 1h 38m with no question for you. Both plans needed a revision, against a past median of 0.5 per
shipped story. The change most worth making: when a plan states what the server does, the analyst reads the server code first.

## Where the time went

| | Time |
|---|---|
| agents | developer 49m, deployer 21m, analyst 16m, reviewer 9m |
| your gates | 0m |
| waiting for a lane | 29m (#912, on its blocker #911) |
| merge queue | 0m |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| [#911](https://github.com/wutsi/ndopify-mono/issues/911) | shipped | 29m | 28m | 0m | 0m | 2 | 1 | 0 | 4 | 10 |
| [#912](https://github.com/wutsi/ndopify-mono/issues/912) | shipped | 1h 08m | 1h 08m | 0m | 29m | 1 | 1 | 0 | 0 | 5 |

## Against the past 7 sprints

The median of the 7 finished sprints before this one, in name order, is the baseline. Lower is better except shipped stories.
`2026-12-25-visit-card-and-demo-visits` ran earlier the same day but sorts after this sprint, so the script leaves it out.

| Metric | This sprint | Past 7 median | Change |
|---|---|---|---|
| Shipped stories | 2 | 5 | -60% |
| Active time per shipped story | 49m | 1h 43m | -53% |
| Median lead time per shipped story | 49m | 1h 35m | -49% |
| Agent time per shipped story | 48m | 1h 24m | -43% |
| Your gates per shipped story | 0m | 0m | -100% |
| Wait for a lane per shipped story | 14m | 1h 20m | -81% |
| Merge queue per shipped story | 0m | 3m | -97% |
| Stopped time per shipped story | 0m | 0m | — |
| Review rounds per shipped story | 1.5 | 1.28 | +17% |
| Plan revisions per shipped story | 1 | 0.5 | +100% |
| Handoffs per shipped story | 0 | 0 | — |
| Blocking findings per shipped story | 2 | 0.07 | +2757% |

Improved on 6 of 12 metrics.

| Sprint | Shipped | Active/story | Lead | Agents/story | Gates/story | Rounds/story | Findings/story |
|---|---|---|---|---|---|---|---|
| 2026-12-19-telegram-onboarding | 5 | 2h 40m | 2h 31m | 2h 08m | 1h 29m | 1.6 | 0 |
| 2026-12-20-glossary-onboarding | 7 | 1h 51m | 1h 32m | 41m | 0m | 1.14 | 0.14 |
| 2026-12-21-visit-fee-amenities | 4 | 1h 40m | 1h 44m | 1h 37m | 1m | 2.25 | 2 |
| 2026-12-22-telegram-chat-and-email | 10 | 1h 47m | 1h 04m | 1h 16m | 41m | 1 | 0 |
| 2026-12-23-visits-chat-calendar | 4 | 44m | 1h 39m | 1h 33m | 0m | 1 | 0 |
| 2026-12-24-visit-fee-and-renewal | 7 | 1h 11m | 38m | 1h 15m | 0m | 1.43 | 1.57 |
| 2026-12-24-visit-fee-renewal | 0 | — | — | — | — | — | — |
| 2026-12-25-demo-renewal-and-sandbox-rename | 2 | 49m | 49m | 48m | 0m | 1.5 | 2 |

Active time per shipped story is down on the median (49m against 1h 43m), and in the two latest sprints that shipped it was
1h 11m, then 49m. Blocking findings per shipped story were 0 on 2026-12-22 and 2026-12-23, then 1.57 and now 2. All 4 of this
sprint's findings come from one plan defect (finding 1). With 2 small stories, one defect moves every per-story figure.

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| plan | 7 | `ctr-3011`'s wrong status (3 of the 7), no AC3 test listed, three faults in #912's rename script |
| off-plan | 4 | #911: two dates that follow the server, three extra tests; #912: a comment realigned |
| kit | 3 | `/verify` before a commit, no list of a revision's changed steps, `verify.py fast` and `.kt` paths |
| repo | 1 | Partner Central's `npm test` fails under a reactor-wide `-Dtest` filter |

Findings: testing 2, plan 1, readiness 1.

## Findings

### 1. #911's plan gave a contract a state the server never produces

- **Cost:** a plan gate, a revision (214 s), a second developer phase (314 s) and all 4 blocking findings.
- **Evidence:** [round 1 of PR #913](https://github.com/wutsi/ndopify-mono/pull/913#pullrequestreview-6510942418);
  [the revision's comment](https://github.com/wutsi/ndopify-mono/issues/911#issuecomment-8078918902).
- **Cause:** the plan kept a cancelled mandate's contract `SIGNED`, but the server cancels it with the mandate (seen, in the
  review). The analyst assumed the status and did not read `MandateService.cancel` (reported, by the analyst).
- **Proposal (Kit):** `kit/playbooks/analyst/plan.md`: when a plan states what other code produces (a status, a refusal, a
  date), it cites the method or test that proves it. The reviewer found this one by reading that code.

### 2. #912's rename script had three faults

- **Cost:** part of the 776 s revision. One fault reached `main`: "sales-sandbox persona" in the module's README, line 24.
- **Evidence:** the three `plan` notes on #912 in `events.log`; `modules/ndopify-sandbox/README.md:24` on `main`.
- **Cause:** `git mv` carried the ignored `target/` along, and a `\b` search matched nothing on macOS (both reported). A
  pattern for "demo persona" also matched "sales-demo persona" (seen, in the README).
- **Proposal (Work):** a plan that ships a script runs it from a checkout that was already built, and reads the prose lines
  it changed, not only the leftovers. The drift revision's trial is what caught the first two.

### 3. `verify.py fast` can pass without running a test

- **Cost:** no wrong result here. The developer noticed, and the later agents were warned in their dispatch.
- **Evidence:** `test_classes` in `~/.bir/kit/scripts/verify.py` (lines 252 to 261) strips only `.java`.
- **Cause:** a `.kt` path keeps its extension, so it matches no test class (seen in the code; the green build with no test
  run is reported). Every module here is Kotlin.
- **Proposal (Kit):** `kit/scripts/verify.py`: strip `.kt` too, and fail when a `fast` run given `--tests` ran no test.

### 4. #912 waited on full-repository builds

- **Cost:** the developer phase took 1997 s and the merge 1128 s. The same phases took 944 s (two passes) and 185 s on #911.
- **Evidence:** [the `main` run](https://github.com/wutsi/ndopify-mono/actions/runs/51870466265) ran from 00:24:31 to
  00:42:05 UTC. The two module runs had finished by 00:26:41.
- **Cause:** #912 changes the root `pom.xml`, which starts the full build on the PR and again on `main` (seen). How much of
  the developer's phase was this wait is inferred from the PR's open time and its runs.
- **Proposal (Process):** none for the build, which is the right check for a root change. Expect it for such stories.
  The watchdog called this wait `stuck`, so it needs a way to know a phase is waiting on CI (Kit, `sprint-watchdog.py`).

### 5. An agent is told both to run `/verify` and not to

- **Cost:** not measured. The developer reported it in both of its #911 phases.
- **Evidence:** the `kit` note on #911 in `events.log`; the `verify` skill's description ("Never use it from another skill,
  from an agent … or on your own initiative").
- **Cause:** the harness asks for `/verify` before each commit, and bir's skill of that name checks a story's criteria
  instead (seen in both texts).
- **Proposal (Kit):** `kit/agents/developer.md`: say that `verify.py` is the check before a commit, and that the `verify`
  skill is not used there.

## Recommendations

1. Make a plan cite the code or test behind each server behaviour it states (Kit; finding 1).
2. Make `verify.py fast` accept `.kt` paths and fail when no test ran (Kit; finding 3).
3. Try a plan's script from an already built checkout, and read the prose it changes (Work; finding 2).
4. Tell the developer which check runs before a commit (Kit; finding 5).
5. Let the watchdog tell a wait on CI from a stuck agent (Kit; finding 4).

## Open questions

- #911 is Done on the board, but its six manual QA items are unticked and no comment says who moved it. Was its QA run?
- bir went from 0.4.20 to 0.4.21 during the run. The run kept the rules it started with, so no tester checked either story.
  Should an update wait for a running sprint to end?

<sub>claude · anthropic/claude-opus-5-6 · via Claude Code · from events.log and metrics.json</sub>
