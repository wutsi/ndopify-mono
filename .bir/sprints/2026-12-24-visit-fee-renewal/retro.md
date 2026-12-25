# Retro — 2026-12-24-visit-fee-renewal

2026-12-24, 21:57–22:32 UTC; 4 lanes; 0 shipped / 5 dropped / 0 skipped / 0 left; wall 35m, active 35m, stopped 0m; 0 stops, 0 resumes, 0 wake-ups.

## In short

The 23m gate on #886's plan took most of the 35m run; the user refused the plan revision over a stale visit-fee rule
in `modules/ndopify-web/AGENTS.md`, so #886 and the four stories blocked by it were dropped (0 shipped).
The one change worth making: have the plan carry the `AGENTS.md` update whenever a story contradicts a rule in one.

## Where the time went

| | Time |
|---|---|
| agents (by agent) | developer 9m · reviewer 1m |
| your gates | 23m |
| waiting for a lane (by cause) | none |
| merge queue | 0m |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| #886 | dropped | 35m | 11m | 23m | 0m | 1 | 0 | 0 | 0 | 2 |
| #887 | dropped | — | 0m | 0m | 0m | 0 | 0 | 0 | 0 | 0 |
| #889 | dropped | — | 0m | 0m | 0m | 0 | 0 | 0 | 0 | 0 |
| #890 | dropped | — | 0m | 0m | 0m | 0 | 0 | 0 | 0 | 0 |
| #891 | dropped | — | 0m | 0m | 0m | 0 | 0 | 0 | 0 | 0 |

## Against the past 7 sprints

Compared with the previous 6 finished sprints (the history holds no seventh before this one):
`2026-12-19-telegram-onboarding`, `2026-12-20-glossary-onboarding`, `2026-12-21-visit-fee-amenities`,
`2026-12-22-telegram-chat-and-email`, `2026-12-23-visits-chat-calendar`, `2026-12-24-visit-fee-and-renewal`.
The median is the baseline; lower is better except shipped stories.

| Metric | This sprint | Past 6 median | Change |
|---|---|---|---|
| Shipped stories | 0 | 6 | -100% |
| Active time per shipped story | — | 1h 43m | — |
| Median lead time per shipped story | — | 1h 35m | — |
| Agent time per shipped story | — | 1h 24m | — |
| Your gates per shipped story | — | 0m | — |
| Wait for a lane per shipped story | — | 1h 20m | — |
| Merge queue per shipped story | — | 3m | — |
| Stopped time per shipped story | — | 0m | — |
| Review rounds per shipped story | — | 1.28 | — |
| Plan revisions per shipped story | — | 0.5 | — |
| Handoffs per shipped story | — | 0 | — |
| Blocking findings per shipped story | — | 0.07 | — |

Improved 0 of 1 comparable metrics against the median.

| Sprint | Shipped | Active/story | Lead | Agents/story | Gates/story | Rounds/story | Findings/story |
|---|---|---|---|---|---|---|---|
| 2026-12-19-telegram-onboarding | 5 | 2h 40m | 2h 31m | 2h 08m | 1h 29m | 1.6 | 0 |
| 2026-12-20-glossary-onboarding | 7 | 1h 51m | 1h 32m | 41m | 0m | 1.14 | 0.14 |
| 2026-12-21-visit-fee-amenities | 4 | 1h 40m | 1h 44m | 1h 37m | 1m | 2.25 | 2 |
| 2026-12-22-telegram-chat-and-email | 10 | 1h 47m | 1h 04m | 1h 16m | 41m | 1 | 0 |
| 2026-12-23-visits-chat-calendar | 4 | 44m | 1h 39m | 1h 33m | 0m | 1 | 0 |
| 2026-12-24-visit-fee-and-renewal | 7 | 1h 11m | 38m | 1h 15m | 0m | 1.43 | 1.57 |
| 2026-12-24-visit-fee-renewal | 0 | — | — | — | — | — | — |

Shipped stories fell to 0 this sprint, from 7 in the previous sprint and a median of 6 over the six sprints before it
(-100%; the history reads 5, 7, 4, 10, 4, 7, then 0). It is the only comparable metric this sprint: every
per-shipped metric is `—` because nothing shipped, and 0 of 1 comparable metrics improved.

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| plan | 1 | #886 developer: the plan's Review Focus sweep expects only `MandateContractRules` in `src/main`, but pre-existing `visit-feedback` and the out-of-scope web MVP deck also match |
| tooling | 1 | #886 developer: deleted `MandateVisitFee` test classes kept running from stale `target` until `mvn clean` |

Findings by category: nothing reported.

## Findings

### 1. A plan gate over a stale `modules/ndopify-web/AGENTS.md` rule took 23m and dropped all five stories

- **Cost:** #886 gate 23m (1424s) of a 35m (2136s) wall; 5 stories dropped, 0 shipped; #886 lead 35m (2136s),
  developer 9m (594s), reviewer 1m (100s).
- **Evidence:** [issue #886](https://github.com/wutsi/ndopify-mono/issues/886),
  [PR #892](https://github.com/wutsi/ndopify-mono/pull/892),
  [plan](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/886-npc-web-hide-the-visit-fee-from-the-agent-and-public-pages.md).
  `events.log`: `gate.open` #886 at 22:08:58Z, `gate.answer` `decision="drop"` at 22:32:42Z, five
  `story.dropped` at 22:32:42Z. `metrics.json`: `stories[886].gates[0]` is `{type: plan, decision: drop,
  seconds: 1424}`, `counts.stories.dropped` 5. At PR #892's base `6f74afce`,
  `modules/ndopify-web/AGENTS.md` line 53 still read "the visit fee only while the visit is open (never once ended)",
  while plan line 83 said "No `AGENTS.md`, `GLOSSARY.md`, `PRODUCT.md` or `docs/references/design/` edit". The
  reviewer's gate said `next="revise 886"`; `run.md` records "user refused plan revision (stale visit-fee clause in
  modules/ndopify-web/AGENTS.md left unchanged)". Later [PR #894](https://github.com/wutsi/ndopify-mono/pull/894)
  (commit `c1b54fdac`, merged 22:44:01Z) rewrote that clause and added the root *Visit fee: off for now* rule, and
  [PR #895](https://github.com/wutsi/ndopify-mono/pull/895) shipped #886 at 23:25:26Z.
- **Cause:** seen — the plan forbade `AGENTS.md` edits while the module's `AGENTS.md` rule contradicted the story,
  so the reviewer raised a plan gate and the user dropped the story rather than revise.
- **Proposal (Work):** when a story contradicts a rule in any `AGENTS.md`, include the rule update in the plan; do
  not add `AGENTS.md` to the plan's no-edit list (the story's *Out of scope* never forbade it).

### 2. A one-chain queue left three of four lanes idle and turned one dropped story into a dropped sprint

- **Cost:** lane use 8% (0.0833), 1 of 4 lanes; 4 stories dropped only because #886 was dropped; 0 shipped against a
  past median of 6.
- **Evidence:** `events.log`: `story.queued` positions 1–5, where only #886 has no blocker; `story.wait` #887 and
  #889 on `#886`, #890 on `#886` and `#889`, #891 on `#886`, `#889` and `#890`; `story.dropped` #887, #889, #890,
  #891 at 22:32:42Z. `metrics.json`: `run.lanes` 4, `run.lane_utilization` 0.0833, `counts.stories.dropped` 5.
  `run.md`: the queue table and the five rows.
- **Cause:** seen — the queue was a single dependency chain rooted at #886, so no other story could take a lane and
  the refused gate at its root dropped the whole chain.
- **Proposal (Process):** when the only unblocked queued story is the blocker of every other queued story, check
  its plan before dispatching the developer (or wait for an independent Ready story) instead of opening four lanes
  for one story's chain.

### 3. The plan's Review Focus sweep predicted a grep result the code cannot produce

- **Cost:** 1 `plan` note (`counts.notes.plan` 1); the developer had to explain the extra matches in the PR body.
- **Evidence:** plan lines 93–95 (and 447–448) say the case-insensitive grep returns "only `MandateContractRules.kt`'s
  `visitFee = null` ... and no template, view, CSS or script line". On [PR #892](https://github.com/wutsi/ndopify-mono/pull/892)'s
  head `d7b407f7`, the same grep also matches `visit-feedback` (both `visit-fee` and `visitFee` are prefixes of
  `visit-feedback` and `VisitFeedback`) in `modules/ndopify-partner-central/src/main/assets/css/visit.css:581`,
  `.../templates/visit.html:483`, `modules/ndopify-web/src/main/kotlin/.../NdVisitClient.kt` and `VisitController.kt`,
  plus `modules/ndopify-web/src/main/deck/mvp/index.html:795` ("frais de visite"). The developer's note and the
  [PR #895](https://github.com/wutsi/ndopify-mono/pull/895) body report the same.
- **Cause:** seen — the plan's expected grep output ignored pre-existing case-insensitive matches, so the criterion
  can never be met as written.
- **Proposal (Work):** run the Review Focus sweep on the base commit and list its expected matches, or scope the grep
  to exclude `visit-feedback`/`VisitFeedback` and `deck/`.

### 4. Deleted test classes kept running from stale `target` until `mvn clean`

- **Cost:** 1 `tooling` note (`counts.notes.tooling` 1); no duration in `metrics.json`.
- **Evidence:** `events.log` `phase.note` #886 at 22:07:13Z; plan line 110 deletes the three `MandateVisitFee*Test`
  classes; `.agents/project-profile.yaml` `verify.fast` runs `mvn -Pfast -pl {path} -am test ...` with no `clean`;
  root `AGENTS.md` *Build & Test Commands* names no `clean` after deleting tests.
- **Cause:** reported — the developer's note. The profile's fast command has no clean phase, so compiled classes of
  deleted tests can stay in `target/test-classes` and still run (inferred from the profile).
- **Proposal (Process):** run `mvn clean` after deleting test classes before trusting a `mvn -Pfast test` result, and
  add `clean` to the profile's `verify.fast` command.

## Recommendations

1. Include the `AGENTS.md` rule update in any plan whose story contradicts a rule in one; never add `AGENTS.md` to the
   plan's no-edit list on your own (Work; finding 1).
2. When the only unblocked queued story blocks every other queued story, check its plan before dispatching the
   developer, or wait for an independent Ready story, instead of opening four lanes for one chain (Process; finding 2).
3. Run the plan's Review Focus grep on the base commit and record its expected matches, or exclude
   `visit-feedback`/`VisitFeedback` and `deck/` from the sweep (Work; finding 3).
4. Run `mvn clean` after deleting test classes before relying on `mvn -Pfast test`, and add it to `verify.fast`
   (Process; finding 4).

## Open questions

- Why did the user refuse the plan revision: time cost, or disagreement that the stale `AGENTS.md` clause was in
  scope? `run.md` records only "user refused plan revision".
- Should a dropped gate close its open PR, branch and worktree at drop time? `run.md` left PR #892, branch
  `feat/886-npc-web-hide-visit-fee` and worktree `.worktrees/886-npc-web-hide-visit-fee` open; #886 later shipped as
  PR #895 after PR #894 fixed the `AGENTS.md` files.
- Would a pre-implementation plan check on chain-root stories fit `ship-sprint`, or is the reviewer's
  post-implementation plan gate the intended place?

<sub>retro-sprint · deepseek/deepseek-flash · via OpenCode · from events.log and metrics.json</sub>
