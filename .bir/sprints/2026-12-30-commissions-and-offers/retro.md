# Retro — 2026-12-30-commissions-and-offers

Run 2026-12-31 00:55 → 14:29 UTC (13h 33m), 4 lanes, 18% used. 6 stories shipped, 0 dropped / skipped / left, run one at a time in lane A along a strict chain #941 → #942 → #943 → #958 → #959 → #977. 2 gates, 5 plan revisions, 0 handoffs.

## In short

Waiting for the serial queue cost the most: 7h 34m per shipped story against a 14m median. The one change most worth making: stop slicing a PRD into a six-story chain that fills one lane of four.

## Where the time went

| | Time |
|---|---|
| agents (developer 4h 02m, reviewer 3h 11m, analyst 1h 48m, tester 1h 31m, deployer 55m) | 11h 29m |
| your gates | 2h 36m |
| waiting for a blocker to ship (on #941 9h 31m, on #942 10h 12m, on #958 12h 33m, on #959 13h 08m) | 45h 25m |
| merge queue | 0m |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes | Cost |
|---|---|---|---|---|---|---|---|---|---|---|---|
| #941 | shipped | 3h 52m | 1h 23m | 2h 36m | 0m | 3 | 0 | 0 | 2 | 5 | $0.97 |
| #942 | shipped | 1h 46m | 2h 37m | 0m | 3h 52m | 1 | 1 | 0 | 0 | 7 | $0.73 |
| #943 | shipped | 4h 33m | 4h 25m | 0m | 5h 38m | 1 | 1 | 0 | 0 | 5 | $0.45 |
| #958 | shipped | 2h 20m | 2h 05m | 0m | 10h 12m | 1 | 1 | 0 | 0 | 6 | $0.34 |
| #959 | shipped | 35m | 34m | 0m | 12h 33m | 1 | 1 | 0 | 0 | 6 | $0.70 |
| #977 | shipped | 20m | 23m | 0m | 13h 08m | 1 | 1 | 0 | 0 | 2 | $0.36 |

## What it cost

$3.66, as the harness recorded it. 4.7M tokens in, 1.3M out, 264.9M cache reads.

| Agent | Cost | Output tokens |
|---|---|---|
| reviewer | $1.75 | 305,375 |
| developer | $0.85 | 428,973 |
| analyst | $0.61 | 368,753 |
| tester | $0.22 | 148,484 |
| deployer | $0.13 | 37,806 |
| bir | $0.10 | 42,559 |

## Against the past 7 sprints

Compared with the previous 7 finished sprints: `2026-12-25-demo-renewal-and-sandbox-rename`, `2026-12-25-visit-card-and-demo-visits`, `2026-12-26-offer-proposal-resend`, `2026-12-28-mandate-offer-assignment-stats`, `2026-12-29-lease-agreement`, `2026-12-29-test-verification`, `2026-12-30-closing-commission-and-bot-cancel`. The median is the baseline; lower is better except shipped stories.

| Metric | This sprint | Past 7 median | Change |
|---|---|---|---|
| Shipped stories | 6 | 3 | +100% |
| Active time per shipped story | 2h 15m | 49m | +175% |
| Median lead time per shipped story | 2h 03m | 34m | +259% |
| Agent time per shipped story | 1h 54m | 48m | +137% |
| Your gates per shipped story | 26m | 0m | — |
| Wait for a lane per shipped story | 7h 34m | 14m | +2956% |
| Merge queue per shipped story | 0m | 0m | -50% |
| Stopped time per shipped story | 0m | 0m | — |
| Review rounds per shipped story | 1.33 | 1 | +33% |
| Plan revisions per shipped story | 0.83 | 0.75 | +11% |
| Handoffs per shipped story | 0 | 0 | — |
| Blocking findings per shipped story | 0.33 | 0 | — |
| LLM cost per shipped story | $0.59 | $0.37 | +59% |

Improved 2 of 13 metrics against the median.

| Sprint | Shipped | Active/story | Lead | Agents/story | Gates/story | Rounds/story | Findings/story | Cost/story |
|---|---|---|---|---|---|---|---|---|
| 2026-12-25-demo-renewal-and-sandbox-rename | 2 | 49m | 49m | 48m | 0m | 1.5 | 2 | — |
| 2026-12-25-visit-card-and-demo-visits | 2 | 6m | 11m | 10m | 0m | 1 | 0 | — |
| 2026-12-26-offer-proposal-resend | 3 | 51m | 34m | 53m | 0m | 1 | 0 | — |
| 2026-12-28-mandate-offer-assignment-stats | 3 | 16m | 30m | 32m | 0m | 1 | 0 | — |
| 2026-12-29-lease-agreement | 4 | 58m | 56m | 1h 01m | 0m | 1.25 | 0.25 | — |
| 2026-12-29-test-verification | 4 | 3h 42m | 1h 23m | 1h 07m | 0m | 1 | 0 | — |
| 2026-12-30-closing-commission-and-bot-cancel | 1 | 34m | 32m | 32m | 0m | 1 | 0 | $0.37 |
| 2026-12-30-commissions-and-offers | 6 | 2h 15m | 2h 03m | 1h 54m | 26m | 1.33 | 0.33 | $0.59 |

Two things stand out against the median. First, throughput doubled (6 vs 3 shipped, +100%) but each story's wall time roughly tripled (lead 34m → 2h 03m, +259%), and almost all of that is the wait for a lane (14m → 7h 34m, +2956%) — the four lanes were left idle at 18% use. Second, the cost per shipped story rose 59% ($0.37 → $0.59) while agent time per story more than doubled (48m → 1h 54m, +137%), from larger stories and five plan revisions. Verification is the third, hidden regression: five of the six stories shipped with 0 pass / 0 fail because the TEST server answered 503 all sprint, which the comparison table does not capture.

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| env | 8 | TEST ndopify-server returned HTTP 503 (Heroku Application Error) to every QA sign-in across five stories; one sandbox deploy failed then passed on restart; one sandbox-origins allowlist miss |
| plan | 10 | test snippets named fixtures/ids absent from the merged code, wrong test lists, QA scripts that did not create the needed data |
| off-plan | 6 | the code also updated files or resolved a role the plan did not name |
| tooling | 5 | a `mvn -Dtest` run staying alive ~16 min after surefire, a stale compiled test class, a `gh pr review --approve` self-approval refusal, a `Permission denied` on git merge-base, playwright channel default |
| kit | 2 | a developer "Decided" line recorded for a DEC-4 glossary contradiction; a plan placing a code block in the wrong AC test |

Findings by category: domain 2 (both on #941, the closure e-mail copy vs GLOSSARY.md).

## Findings

### 1. The six-story chain filled one lane of four

- **Cost:** 7h 34m wait per shipped story (+2956% vs the 14m median); lane use 18%; wall 13h 33m.
- **Evidence:** `events.log` queues each story "after" the previous one (#941 → #942 → #943 → #958 → #959 → #977); `lane_utilization: 0.183`; per-story `wait_seconds` (#977 waited 13h 08m).
- **Cause:** seen — every story is a `story.wait` on its predecessor, so a lane only frees when the previous story ships, and the other three lanes stay empty.
- **Proposal (Process):** do not slice a PRD into a six-deep serial chain. Merge the chain into fewer, larger stories, or check each "after" link against the plans' actual shared paths and let the independent ones (e.g. #958/#959/#977, all partner-central-only) run in parallel lanes.

### 2. The TEST server was down all sprint, so verification did not happen

- **Cost:** 5 of 6 stories shipped with 0 pass, 0 fail; only #942 verified (2 pass, on sandbox). 8 env notes.
- **Evidence:** the `story.verified` lines (#941, #943, #958, #959, #977 → `pass="0" fail="0"`); the tester's comment on #941 (`GET <server-url>/v1/tenants?active=true -> HTTP 503 (Heroku Application Error)`); the env notes naming releases v355 and f5232df7.
- **Cause:** reported — every tester notes the TEST ndopify-server returned HTTP 503 to the QA sign-in across the whole sprint; I could not check the Heroku app itself.
- **Proposal (Process):** check the TEST environment's health before a sprint's verify phase, and fall back to the sandbox for manual criteria when TEST is down, as #942 did.

### 3. Five plans drifted and needed a revision

- **Cost:** 5 revise phases; the analyst spent 1h 48m, most of it revising.
- **Evidence:** the `plan.drift` events — #942 found 10 commits vs 1 expected, #943 6/1, #958 4/2, #959 5/2, #977 6/2, each `revise="yes"`.
- **Cause:** inferred — the plans were groomed against a base that moved as the chained stories merged, and their `**Builds on:**` declared fewer commits than actually landed on their paths.
- **Proposal (Work):** for a chained sprint, re-groom each story's plan when its turn comes, so the revise cost is planned rather than discovered mid-lane.

### 4. One glossary term cost three review rounds and a 2h 36m gate

- **Cost:** 3 review rounds; 2 gates = 2h 36m (61s + 2h 35m); 2 domain findings; #941's $0.97 (the sprint's costliest story).
- **Evidence:** PR #986 reviews (round 1 F1, round 2 F1 re-raised, round 3 approved); the story's kit note — "Round 1's answer recorded a developer Decided line for a DEC-4 GLOSSARY.md term contradiction, so Round 2 re-raises it as GATE: question".
- **Cause:** seen — the closure e-mail's French copy uses "Part de co-courtage" / "Commission nette", contradicting GLOSSARY.md's "Part de commission" / "Commission acquise"; the developer first recorded a "Decided" line (an agent cannot settle a DEC-4 glossary contradiction), the reviewer correctly re-raised it, and the user answered the gate ~2h 35m later.
- **Proposal (Work):** settle new French-label glossary terms at PRD/grooming time. PRD-009 §10 proposed only two renames and missed "Co-brokerage share" and "Commission nette" — the exact terms the reviewer had to block.

### 5. The plans' test and QA snippets were repeatedly wrong

- **Cost:** 10 plan notes across all six stories, plus 6 off-plan notes.
- **Evidence:** the plan notes — snippets naming fixtures/ids absent from the merged code (#959), wrong test lists (#942), QA scripts not creating the needed data (#941), a block placed in the wrong AC test (#959); the recurring "`mvn -Dtest` also runs page-script-tests, failing unless every template fixture is present" (#958, #977).
- **Cause:** seen — the plan's test snippets and test lists are written against a stale or imagined fixture set, and the plans prescribe a `-Dtest` command that the repo's build does not honour in isolation.
- **Proposal (Work):** the analyst should verify each plan's test snippets and test lists against the actual merged fixtures at grooming, and the repository's agent instructions should state the `-Dtest` / page-script-tests behaviour so plans stop prescribing a command that fails.

### 6. Two malformed note lines in the log

- **Cost:** 2 anomalies; the two reviewer notes' text is lost.
- **Evidence:** `metrics.json` anomalies — "#943 reviewer … unknown note kind `worked around via gh pr diff`", "#958 reviewer … unknown note kind `verdict posted as --comment`".
- **Cause:** inferred — the reviewer wrote two FRICTION entries without a `<kind>:` prefix, so the log put the whole text in the kind field and dropped the text.
- **Proposal (Kit):** the reviewer's FRICTION serialization should reject an entry with no `<kind>:` prefix (or the reviewer should not write one), instead of emitting an unknown kind.

## Recommendations

1. Do not slice into a six-story serial chain — merge it or run the independent stories in parallel lanes (Process; finding 1).
2. Pre-check the TEST environment before verifying, and allow a sandbox fallback when it is down (Process; finding 2).
3. Settle new French-label glossary terms at PRD/grooming time, not at review (Work; finding 4).
4. Re-groom a chained story's plan when its turn comes, and verify its test snippets against the merged fixtures (Work; findings 3 and 5).
5. Reject a FRICTION entry without a `<kind>:` prefix in the reviewer's report (Kit; finding 6).

## Open questions

- Were the "after" links on #958/#959/#977 real (their plans sharing the same partner-central files), or over-declared? Reading the three plans would settle whether more lanes could have run.
- Is the TEST Heroku 503 a capacity or configuration issue worth its own investigation, given it blocked verification for an entire sprint?

<sub>investigator · deepseek/deepseek-v4-pro#high · via OpenCode · from events.log and metrics.json</sub>
