# Retro — 2026-12-25-visit-card-and-demo-visits

2026-12-25, 21:07 to 21:21 UTC. 2 lanes. 2 shipped, 0 dropped, 0 skipped, 0 left.

## In short

A clean, short run: two small, independent stories, each approved in one round, with no gate, revision or handoff.
The one change most worth making: stop plans from asking for a full local verify before the commit.

## Where the time went

| | Time |
|---|---|
| agents (by agent) | developer 12m, deployer 5m, reviewer 4m |
| your gates | 0m |
| waiting for a lane (by cause) | none |
| merge queue | 1m |
| stopped | 0m |

The run took 13m of wall time, all of it active. Lane use was 62%.

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| [#904](https://github.com/wutsi/ndopify-mono/issues/904) ([#908](https://github.com/wutsi/ndopify-mono/pull/908)) | shipped | 10m | 9m | 0m | 0m | 1 | 0 | 0 | 0 | 2 |
| [#907](https://github.com/wutsi/ndopify-mono/issues/907) ([#909](https://github.com/wutsi/ndopify-mono/pull/909)) | shipped | 13m | 11m | 0m | 0m | 1 | 0 | 0 | 0 | 2 |

## Against the past 7 sprints

Compared with the previous 7 finished sprints: `2026-12-19-telegram-onboarding`, `2026-12-20-glossary-onboarding`, `2026-12-21-visit-fee-amenities`, `2026-12-22-telegram-chat-and-email`, `2026-12-23-visits-chat-calendar`, `2026-12-24-visit-fee-and-renewal`, `2026-12-24-visit-fee-renewal`.
The median is the baseline; lower is better except shipped stories.

| Metric | This sprint | Past 7 median | Change |
|---|---|---|---|
| Shipped stories | 2 | 5 | -60% |
| Active time per shipped story | 6m | 1h 43m | -93% |
| Median lead time per shipped story | 11m | 1h 35m | -88% |
| Agent time per shipped story | 10m | 1h 24m | -87% |
| Your gates per shipped story | 0m | 0m | -100% |
| Wait for a lane per shipped story | 0m | 1h 20m | -100% |
| Merge queue per shipped story | 0m | 3m | -81% |
| Stopped time per shipped story | 0m | 0m | — |
| Review rounds per shipped story | 1 | 1.28 | -22% |
| Plan revisions per shipped story | 0 | 0.5 | -100% |
| Handoffs per shipped story | 0 | 0 | — |
| Blocking findings per shipped story | 0 | 0.07 | -100% |

Improved 9 of 12 metrics against the median.

| Sprint | Shipped | Active/story | Lead | Agents/story | Gates/story | Rounds/story | Findings/story |
|---|---|---|---|---|---|---|---|
| 2026-12-19-telegram-onboarding | 5 | 2h 40m | 2h 31m | 2h 08m | 1h 29m | 1.6 | 0 |
| 2026-12-20-glossary-onboarding | 7 | 1h 51m | 1h 32m | 41m | 0m | 1.14 | 0.14 |
| 2026-12-21-visit-fee-amenities | 4 | 1h 40m | 1h 44m | 1h 37m | 1m | 2.25 | 2 |
| 2026-12-22-telegram-chat-and-email | 10 | 1h 47m | 1h 04m | 1h 16m | 41m | 1 | 0 |
| 2026-12-23-visits-chat-calendar | 4 | 44m | 1h 39m | 1h 33m | 0m | 1 | 0 |
| 2026-12-24-visit-fee-and-renewal | 7 | 1h 11m | 38m | 1h 15m | 0m | 1.43 | 1.57 |
| 2026-12-24-visit-fee-renewal | 0 | — | — | — | — | — | — |
| 2026-12-25-visit-card-and-demo-visits | 2 | 6m | 11m | 10m | 0m | 1 | 0 |

Time per shipped story is far below the median: active time 6m against 1h 43m, and agent time 10m against 1h 24m. Agent
time per story ranged from 41m to 2h 08m in the earlier sprints that shipped. This sprint had only 2 stories against a
median of 5, with no wait for a lane (median 1h 20m), so the gap does not show that the process got faster. Review rounds
are at 1, level with the two best earlier sprints and under the median of 1.28.

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| off-plan | 2 | #904: the full suite ran in CI, not locally. #907: an existing literal `10.0` now uses the new constant, same value |
| plan | 1 | #904: the plan asks for a local full verify, which the developer's instructions forbid before the push |
| env | 1 | #907: the shared session scratchpad let another run overwrite its saved copy of the plan |

Blocking findings: none.

## Findings

### 1. Both plans ask for a full local verify that the developer must not run before the push

- **Cost:** 2 of the 4 notes, both on #904. No time was measured against it.
- **Evidence:** Task 1 Step 5 of [#904's plan](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/904-npc-the-requested-visit-card-on-the-home-page-shows-an-empty.md)
  runs `verify.py full partner-central` before its commit step. Step 5 of
  [#907's last task](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/907-demo-the-busy-agent-s-own-customers-visit-its-own-listing.md) runs
  `mvn … verify` before its commit step. `kit/agents/developer.md` says "Do not run `verify.full` before the push",
  because CI runs the same suite.
- **Cause:** the plans and the developer's instructions contradict each other (seen). The verify lines I found in the
  analyst's plan playbook do not mention the rule (inferred, from a search of that file and not a full read).
- **Proposal (Kit):** in `kit/playbooks/analyst/plan.md`, where it covers verify commands, say that a plan's steps use
  `verify.fast` or `verify.compile`, and never the full verify before the push.

### 2. Two parallel developers wrote to the same temporary folder

- **Cost:** 1 note. #907's developer had to extract its plan from git again.
- **Evidence:** the `env` note at 21:13:40Z in the events log. After the run, the shared scratchpad still holds files
  with generic names: `plan.md`, `pr.md`, `red.log`, `green.log`.
- **Cause:** the overwrite is reported by the developer. The shared folder and the generic names are seen. Neither
  `kit/agents/developer.md` nor `kit/references/agent-contract.md` mentions temporary files (seen, by search).
- **Proposal (Kit):** in `kit/references/agent-contract.md`, tell each agent to keep its temporary files in a subfolder
  named after its story. A pull request body or a test log from the wrong story would be worse than a lost plan.

## Recommendations

1. Keep the full verify out of plan steps before the push (Kit; finding 1).
2. Give each story its own temporary subfolder (Kit; finding 2).

## Open questions

- Is it worth widening the page-reads test of #907? The reviewer's non-blocking note
  ([N1](https://github.com/wutsi/ndopify-mono/pull/909#pullrequestreview-6510400543)) says it leaves out some reads of the two new search pages.

<sub>claude · anthropic/claude-opus-5-6 · via Claude Code · from events.log and metrics.json</sub>
