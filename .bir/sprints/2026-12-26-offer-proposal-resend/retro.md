# Retro — 2026-12-26-offer-proposal-resend

2026-12-26 19:11 to 2026-12-26 21:45 UTC. 1 lane, 91% used. 3 shipped, 0 dropped, 0 skipped, 0 left.

## In short

The developer's 5074 s on #920 and the serialized wait behind #918 → #919 (1h 26m) cost the most.
All 3 stories shipped with manual QA still unverified on the sandbox (4 not verified across the 3 stories): make a real test environment usable by the testers.
The same `verify.py` Kotlin `--tests` bug proposed by yesterday's retro recurred.

## Where the time went

| | Time |
|---|---|
| agents (by agent) | developer 1h 59m, reviewer 14m, tester 12m, deployer 10m, analyst 4m |
| your gates | 0m |
| waiting for a lane (by cause) | #918 1h 26m (stories: #919 34m, #920 52m) |
| merge queue | 17 s |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| [#918](https://github.com/wutsi/ndopify-mono/issues/918) | shipped | 34m | 37m | 0m | 0m | 1 | 0 | 0 | 0 | 5 |
| [#919](https://github.com/wutsi/ndopify-mono/issues/919) | shipped | 18m | 23m | 0m | 34m | 1 | 0 | 0 | 0 | 6 |
| [#920](https://github.com/wutsi/ndopify-mono/issues/920) | shipped | 1h 37m | 1h 40m | 0m | 52m | 1 | 1 | 0 | 0 | 11 |

## Against the past 7 sprints

Compared with the previous 7 finished sprints: `2026-12-21-visit-fee-amenities`, `2026-12-22-telegram-chat-and-email`, `2026-12-23-visits-chat-calendar`, `2026-12-24-visit-fee-and-renewal`, `2026-12-24-visit-fee-renewal`, `2026-12-25-demo-renewal-and-sandbox-rename`, `2026-12-25-visit-card-and-demo-visits`.
The median is the baseline; lower is better except shipped stories.

| Metric | This sprint | Past 7 median | Change |
|---|---|---|---|
| Shipped stories | 3 | 4 | -25% |
| Active time per shipped story | 51m | 1h 00m | -15% |
| Median lead time per shipped story | 34m | 56m | -39% |
| Agent time per shipped story | 53m | 1h 15m | -29% |
| Your gates per shipped story | 0m | 0m | — |
| Wait for a lane per shipped story | 28m | 33m | -15% |
| Merge queue per shipped story | 0m | 3m | -97% |
| Stopped time per shipped story | 0m | 0m | — |
| Review rounds per shipped story | 1 | 1.21 | -17% |
| Plan revisions per shipped story | 0.33 | 0.5 | -34% |
| Handoffs per shipped story | 0 | 0 | — |
| Blocking findings per shipped story | 0 | 0.79 | -100% |

Improved 8 of 12 metrics against the median.

| Sprint | Shipped | Active/story | Lead | Agents/story | Gates/story | Rounds/story | Findings/story |
|---|---|---|---|---|---|---|---|
| 2026-12-21-visit-fee-amenities | 4 | 1h 40m | 1h 44m | 1h 37m | 1m | 2.25 | 2 |
| 2026-12-22-telegram-chat-and-email | 10 | 1h 47m | 1h 04m | 1h 16m | 41m | 1 | 0 |
| 2026-12-23-visits-chat-calendar | 4 | 44m | 1h 39m | 1h 33m | 0m | 1 | 0 |
| 2026-12-24-visit-fee-and-renewal | 7 | 1h 11m | 38m | 1h 15m | 0m | 1.43 | 1.57 |
| 2026-12-24-visit-fee-renewal | 0 | — | — | — | — | — | — |
| 2026-12-25-demo-renewal-and-sandbox-rename | 2 | 49m | 49m | 48m | 0m | 1.5 | 2 |
| 2026-12-25-visit-card-and-demo-visits | 2 | 6m | 11m | 10m | 0m | 1 | 0 |
| 2026-12-26-offer-proposal-resend | 3 | 51m | 34m | 53m | 0m | 1 | 0 |

Against the median, 8 of 12 metrics improved: median lead time fell to 34m from 56m (-39%), active time per shipped story to 51m from 1h 00m (-15%) and agent time to 53m from 1h 15m (-29%). Shipped stories fell to 3 from 4 (-25%), while blocking findings per shipped story fell to 0 from 0.79 (-100%), matching the zero-finding sprints of 2026-12-22, 2026-12-23 and 2026-12-25-visit-card. Plan revisions per shipped story were 0.33 against 0.5 (-34%), from #920's one drift revision, and review rounds were 1.00 against 1.21 (-17%).

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| env | 4 | sandbox mock gaps (POST /v1/offers 501, Offer 9001 stays a draft, no admin persona, no Offer awaiting the Owner); missing `environment.test`; Maven Central 429 |
| kit | 3 | `verify.py` Kotlin `--tests` handling in #918 and #920; tester fell back to sandbox because the profile has no `environment.test` |
| off-plan | 6 | #919 1 (prototype header comment); #920 5 (migration `V63_0`, `resend.min-interval` placement, extra fixture agent, targeted verify instead of full, final-review fix) |
| plan | 5 | #918 2 (full module `mvn verify` before push, Query separators note); #919 1 (prototype predated #918's fold); #920 2 (stale `?as=admin` delta, missing section, omitted CSS `?v=` bumps) |
| tooling | 4 | Playwright default Chrome channel in all 3 tester runs; `gh pr diff` truncated in #919 review |

Findings: nothing reported (0 blocking findings in every story; the reviews left only non-blocking notes: PR #921 N1–N2, PR #922 N1–N2, PR #923 N1–N2).

## Findings

### 1. #920 took 5874 s of lead time, with 5074 s in one developer phase

- **Cost:** lead 5874 s, agent time 6037 s of which developer 5074 s; 5 off-plan notes and 11 notes on the story.
- **Evidence:** [PR #923](https://github.com/wutsi/ndopify-mono/pull/923) and [plan #920](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/920-server-npc-an-offer-s-e-mail-that-fails-is-sent-again-by-the.md); `events.log` 20:08:16 → 21:32:50 for the developer phase; `gh pr checks 923` at 21:24Z showed one `build` job failed and one still pending, then all 8 were green on head `c26136759`.
- **Cause:** seen — the plan's File Structure spans `modules/ndopify-dto`, `modules/ndopify-server` and `modules/ndopify-partner-central`, the story took 5 off-plan notes, and a `build` check failed during the phase before `c26136759` went green.
- **Proposal (Work):** slice a story that changes the shared DTO, the server and Partner Central into smaller deliverables, or plan the Partner Central prototype fold separately from the server work, so the one lane is not held for 5074 s by one story.

### 2. The blocker chain serialized the sprint

- **Cost:** wait #920 3155 s and #919 2062 s; `time.wait_seconds["#918"]` 5217 s; `run.lanes` 1 with `lane_utilization` 0.9063.
- **Evidence:** `events.log` 19:11:15 `run.start`, 19:45:37 `story.shipped` #918 and `lane.assign` #919, 20:03:38 `story.shipped` #919, 20:03:50 `lane.assign` #920.
- **Cause:** seen — #919 was `blockedBy #918` and #920 `blockedBy` both; the deployer closes a blocker only when it ships, so the three stories ran back to back on one lane.
- **Proposal (Process):** treat a chain of blocked stories as one critical path when sizing a sprint: do not expect parallel lanes, and slice or defer work that would otherwise sit in the chain.

### 3. #920 needed a plan revision because #919 merged off its plan

- **Cost:** 1 revision, analyst 249 s, and #920's plan base moved to `7bde5695f` with `Builds on: none`.
- **Evidence:** `events.log` 20:03:50 `plan.drift` #920 recorded 5 commits, 3 expected and 2 unexplained; the unexplained commits `e8c1fafcb` and `8b802e1a1` (PR #922) touch `docs/prototype/partner-central/v2/offer/show.html`; #919's off-plan note names `Task 3 Step 1` updating that file's header comment; [plan revision `3f3903ccb`](https://github.com/wutsi/ndopify-mono/commit/3f3903ccb).
- **Cause:** seen — the header-comment update was off #919's plan, so #920's drift check could not treat #919's commits as "merged on its plan" and sent the plan to `analyst revise`.
- **Proposal (Work):** in a prototype-fold task, name the standing prototype's header-comment update in the step itself, so the developer's change stays on plan and a downstream story does not trigger a drift revision.

### 4. All 3 stories shipped with manual QA still unverified

- **Cost:** verified on sandbox — #918 0 pass, 0 fail, 1 not verified; #919 1 pass, 0 fail, 2 not verified; #920 1 pass, 0 fail, 1 not verified; env notes 4.
- **Evidence:** tester comments on [#918](https://github.com/wutsi/ndopify-mono/issues/918#issuecomment-8101784917), [#919](https://github.com/wutsi/ndopify-mono/issues/919#issuecomment-8102167445) and [#920](https://github.com/wutsi/ndopify-mono/issues/920#issuecomment-8104005629); `.agents/project-profile.yaml` configures `environment.sandbox` and no `environment.test`; the sandbox answers `POST /v1/offers` with 501 `SANDBOX_NOT_IMPLEMENTED`, leaves Offer 9001 a draft, has no admin persona and serves no Offer awaiting the Owner.
- **Cause:** seen — every tester fell back to the sandbox, and the sandbox mock cannot exercise the manual criteria the plans define for test.
- **Proposal (Process):** configure a usable `environment.test.urls` in `.agents/project-profile.yaml` (or add those endpoints and states to the sandbox mock) so the tester verifies manual criteria during the sprint instead of leaving every story to the user's QA.

### 5. `verify.py fast` can report BUILD SUCCESS after running zero tests for a `.kt` path

- **Cost:** kit notes 3 across 2 stories; #920's developer reports `verify.py fast` ran 0 tests and printed `BUILD SUCCESS`, worked around with `mvn -Dtest=<class>`.
- **Evidence:** `~/.bir/kit/scripts/verify.py`: `test_classes` (lines 252–261) strips only `.java`, and `fast` adds `-DfailIfNoTests=false` and `-Dsurefire.failIfNoSpecifiedTests=false` (lines 312–314); the kit notes on #918 and #920; yesterday's retro already proposed this in finding 3 of [2026-12-25-demo-renewal-and-sandbox-rename](../2026-12-25-demo-renewal-and-sandbox-rename/retro.md).
- **Cause:** seen in the code; the green build with zero tests is reported by the developer.
- **Proposal (Kit):** `kit/scripts/verify.py`: strip `.kt` alongside `.java` in `test_classes`, and make `fast` fail when the given `--tests` ran no test; add a test for a `.kt` path.

### 6. Plans carried stale or wrong concrete details in all 3 stories

- **Cost:** plan notes 5 across 3 stories and off-plan notes 6 across 2 stories; one plan revision (#920).
- **Evidence:** #918's plan asked for a full module `mvn verify` that the developer rules forbid before push and got the Query separators wrong; #919's plan folded a prototype record that predated #918's fold; #920's plan listed `?as=admin` as its delta after #919 shipped it, cited a missing "Delta — Partner Central" section and omitted the CSS `?v=` bumps; off-plan entries named `V63_0`, `resend.min-interval` placement, an extra fixture agent, targeted verify and the final-review fix.
- **Cause:** seen in the plan notes and the plan revision — the plans were written against neighbours that had not merged yet, and their concrete instructions were not checked against `origin/main`.
- **Proposal (Work):** at grooming or revise, have the analyst check the plan's concrete facts against `origin/main` before Ready — next free migration, config key placement, exact verify mode, and the standing prototype's current state.

### 7. The default Playwright Chrome channel was absent in every tester run

- **Cost:** tooling notes 4 across 3 stories (3 Playwright notes and 1 truncated `gh pr diff`).
- **Evidence:** tester notes on #918, #919 and #920; reviewer note on PR #922; `metrics.json` tooling count 4.
- **Cause:** reported — each tester opened sessions with `PLAYWRIGHT_MCP_BROWSER=chromium`; the `gh pr diff` truncation is reported by the reviewer and not reproduced here.
- **Proposal (Process):** set `PLAYWRIGHT_MCP_BROWSER=chromium` in the runner environment or install the default Chrome channel, and check Playwright launches before the next sprint.

## Recommendations

1. Configure a usable `environment.test` (or extend the sandbox mock's draft, awaiting-owner and admin states) so the testers can verify manual criteria (Process; finding 4).
2. Fix `verify.py` to strip `.kt` selectors and fail when `--tests` ran no test (Kit; finding 5).
3. Check plans against `origin/main` before Ready, including header-comment updates in prototype-fold steps (Work; findings 3 and 6).
4. Plan blocked chains on the critical path and slice wide cross-component stories such as #920 (Process; findings 1 and 2).
5. Set up Playwright's browser in the runner environment before the next sprint (Process; finding 7).

## Open questions

- Should `.agents/project-profile.yaml` gain `environment.test.urls`, or should the sandbox mock grow the draft/awaiting-owner/admin states? Both address the same verified gap.
- Should plan drift keep treating a comment-only off-plan change as unexplained, or should prototype-fold steps list the header-comment update so it stays on plan?
- Was the `build` check failure on PR #923 at 21:24Z a flake or fixed by `c26136759`? Only the final green head was inspected.

<sub>build · deepseek/deepseek-flash · via OpenCode · from events.log and metrics.json</sub>
