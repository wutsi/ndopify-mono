# Retro — 2026-12-24-visit-fee-and-renewal

2026-12-24 to 2026-12-25, 23:07–07:29 UTC; 4 lanes; 7 shipped / 0 dropped / 1 skipped / 0 left; wall 8h21m, active 8h21m, stopped 0m; 0 stops, 0 resumes, 0 wake-ups.

## In short

Most elapsed time went to waiting on the #886 dependency chain: 11h47m of waits, lanes at 22% use.
Most work went to #891: 5h01m lead, 2h55m of it developer time, after a plan revision and two review rounds.
The one change worth making: validate each plan's snippets, task order, expected counts and touched tests and KDocs against the base before publishing it.

## Where the time went

| | Time |
|---|---|
| agents (by agent) | developer 5h16m · reviewer 1h54m · presenter 1h01m · deployer 25m · analyst 7m |
| your gates | 0m |
| waiting for a lane (by cause) | #886 11h47m (#893 7h28m · #891 2h26m · #890 1h11m · #887 20m · #889 20m) |
| merge queue | 1h11m |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| #886 | shipped | 19m | 19m | 0m | 0m | 1 | 0 | 0 | 0 | 4 |
| #887 | shipped | 38m | 38m | 0m | 20m | 2 | 0 | 0 | 2 | 8 |
| #888 | skipped | — | 0m | 0m | 0m | 0 | 0 | 0 | 0 | 0 |
| #889 | shipped | 50m | 42m | 0m | 20m | 1 | 0 | 0 | 0 | 4 |
| #890 | shipped | 1h13m | 1h13m | 0m | 1h11m | 2 | 0 | 0 | 5 | 14 |
| #891 | shipped | 5h01m | 5h00m | 0m | 2h26m | 2 | 1 | 0 | 4 | 11 |
| #893 | shipped | 20m | 19m | 0m | 7h28m | 1 | 1 | 0 | 0 | 4 |
| #898 | shipped | 32m | 31m | 0m | 0m | 1 | 0 | 0 | 0 | 9 |

## Against the past 7 sprints

Compared with the previous 5 finished sprints (the history holds no sixth before this one):
`2026-12-19-telegram-onboarding`, `2026-12-20-glossary-onboarding`, `2026-12-21-visit-fee-amenities`,
`2026-12-22-telegram-chat-and-email`, `2026-12-23-visits-chat-calendar`.
The median is the baseline; lower is better except shipped stories.

| Metric | This sprint | Past 5 median | Change |
|---|---|---|---|
| Shipped stories | 7 | 5 | +40% |
| Active time per shipped story | 1h 11m | 1h 47m | -33% |
| Median lead time per shipped story | 38m | 1h 39m | -61% |
| Agent time per shipped story | 1h 15m | 1h 33m | -20% |
| Your gates per shipped story | 0m | 1m | -100% |
| Wait for a lane per shipped story | 1h 41m | 59m | +71% |
| Merge queue per shipped story | 10m | 2m | +317% |
| Stopped time per shipped story | 0m | 0m | — |
| Review rounds per shipped story | 1.43 | 1.14 | +25% |
| Plan revisions per shipped story | 0.29 | 0.5 | -42% |
| Handoffs per shipped story | 0 | 0 | — |
| Blocking findings per shipped story | 1.57 | 0 | — |

Improved 6 of 12 metrics against the median.

| Sprint | Shipped | Active/story | Lead | Agents/story | Gates/story | Rounds/story | Findings/story |
|---|---|---|---|---|---|---|---|
| 2026-12-19-telegram-onboarding | 5 | 2h 40m | 2h 31m | 2h 08m | 1h 29m | 1.6 | 0 |
| 2026-12-20-glossary-onboarding | 7 | 1h 51m | 1h 32m | 41m | 0m | 1.14 | 0.14 |
| 2026-12-21-visit-fee-amenities | 4 | 1h 40m | 1h 44m | 1h 37m | 1m | 2.25 | 2 |
| 2026-12-22-telegram-chat-and-email | 10 | 1h 47m | 1h 04m | 1h 16m | 41m | 1 | 0 |
| 2026-12-23-visits-chat-calendar | 4 | 44m | 1h 39m | 1h 33m | 0m | 1 | 0 |
| 2026-12-24-visit-fee-and-renewal | 7 | 1h 11m | 38m | 1h 15m | 0m | 1.43 | 1.57 |

Shipped stories rose to 7 (+40% over the 5 median) while active time per shipped story fell to 1h11m (-33% against
the 1h47m median) and median lead time to 38m (-61% against 1h39m); 6 of 12 metrics improved. Merge queue per shipped
story rose every sprint, from 9s in `2026-12-19-telegram-onboarding` to 10m (609s) this sprint, +317% over the 2m
median. Blocking findings per shipped story went from 0 in the previous sprint to 1.57 (past median 0; history 0, 0.14,
2, 0, 0, 1.57), and review rounds reached 1.43 against a 1.14 median (+25%).

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| env | 5 | Maven Central 429 reruns (#889, #890); local `mvn` stalls (#891); narrowed `mvn -Dtest` runs page-script tests (#887); Playwright Chrome channel (#887) |
| kit | 5 | #886 re-implemented from a closed PR #892 and stale board state; `demo.py` prototype page/JS-off gaps (#887, #889, #890); `gh-board.sh item` needed a snapshot first (#890) |
| off-plan | 17 | task order reorder, `application-qa.yml` cron, swapped test counts, extra tests and coverage cases, KDoc and README adjustments (#887, #890, #891, #898) |
| plan | 17 | QA scripts cannot replay on the demo (#886, #891, #893, #898); Review Focus sweeps matching pre-existing hits (#886, #887); compile order and swapped counts (#890); stale snippets, missing tests and stale comments (#890, #891, #893, #898) |
| repo | 2 | `mvn -Pfast ... -Dtest` also runs page-script tests with missing fixtures (#887, #893) |
| tooling | 8 | Playwright Chrome channel (#886, #889, #890, #891, #893, #898); `gh pr checks --watch` GraphQL EOF (#889); `mvn -q` hung on the page-script goal (#891) |

Findings by category: acceptance 5 · testing 4 · architecture 1 · quality 1 (in 3 stories).

## Findings

### 1. #891 took 5h01m, the most of any story, with a plan revision and two review rounds

- **Cost:** #891 lead 5h01m (18074s) against a 38m (2311s) median shipped lead; agents 5h00m, developer 2h55m
  (10476s), reviewer 1h27m (5203s), analyst 5m (308s), presenter 30m (1824s), deployer 4m (230s); wait 2h26m
  (8796s); merge queue 30m (1835s); 2 review rounds, 1 revision, 4 findings (testing 2, acceptance 1, quality 1),
  11 notes.
- **Evidence:** [issue #891](https://github.com/wutsi/ndopify-mono/issues/891),
  [PR #900](https://github.com/wutsi/ndopify-mono/pull/900),
  [plan](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/007-contract-auto-renewal/plans/891-dto-esignature-npc-server-the-agent-or-the-customer-stops-th.md).
  `events.log`: `lane.assign` #891 01:34:49Z; `plan.drift` 01:34:49Z `commits="11" expected="7" revise="yes"`;
  analyst revise 01:34:55Z–01:40:03Z (308s); developer 01:40:07Z–03:00:00Z (4793s); reviewer round 1
  03:00:05Z–03:52:40Z (3155s) `outcome="handoff" findings="testing:2,acceptance:1,quality:1"`; developer fix
  03:52:43Z–05:27:26Z (5683s); reviewer round 2 05:27:30Z–06:01:38Z (2048s); `merge.staged` 06:01:38Z;
  `story.shipped` 06:36:03Z. Plan revision `632f996d7` (01:39:35Z) moved the base to `ce125de7b` and absorbed
  #890's merged state, including off-plan changes; the reviewer's round 1 findings were a missing cross-tenant stop
  test (F1, TEN-6), the AC5 per-term reminder not proven (F2), two stale KDocs (F3) and no red → green report (F4).
- **Cause:** seen — the plan needed revision because #890 merged off its plan (11 commits against 7 expected), and
  the reviewer's blocking findings were gaps in the plan's test and KDoc coverage; the developer then spent 5683s on
  the fix round.
- **Proposal (Work):** have the plan include the tenant-isolation test, the renewed-term reminder fixture and the
  KDocs the change makes stale, and report the base state it was verified against.

### 2. One dependency chain left the sprint mostly serial: 11h47m of waits and 22% lane use

- **Cost:** total wait 11h47m (42437s) on cause #886; #893 waited 7h28m (26892s), #891 2h26m (8796s), #890 1h11m
  (4295s), #887 and #889 20m (1227s) each; `run.lane_utilization` 0.2192 (22%) with `run.lanes` 4.
- **Evidence:** `events.log`: `story.queued` positions 1–6 — #886 no blocker; #887 and #889 blocked by #886; #890 by
  #886, #889; #891 by #886, #889, #890; #893 by #887, #891, #889, #886 — and `story.wait` for all of them at
  23:08:13Z. `lane.assign`: #886 23:08:13Z (lane A), #887 and #889 23:28:40Z (lanes A and B), #890 00:19:48Z (A),
  #891 01:34:49Z (A), #893 06:36:25Z (A). `metrics.json`: `time.wait_seconds` `{"#886": 42437}`, per-story waits
  26892/8796/4295/1227/1227, `stories[893].wait_seconds` 26892. `run.md` queue table.
- **Cause:** seen — the queue was one chain rooted at #886, so only one or two lanes could ever be busy; the
  `db` lock on #889, #890 and #891 serialized the server stories further, and #893 waited for #891 and #887.
- **Proposal (Process):** run a one-chain queue as a serial (1–2 lane) sprint, or add independent Ready stories to
  fill lanes, instead of opening four lanes for a chain that cannot use them.

### 3. Reviewers raised 11 blocking findings in 3 stories, all on coverage the plan claimed

- **Cost:** 11 blocking findings across 3 shipped stories (#887 acceptance 2; #890 acceptance 2, testing 2,
  architecture 1; #891 testing 2, acceptance 1, quality 1); 1.57 per shipped story against a past median of 0; 3
  stories needed 2 review rounds; reviewer 1h54m (6845s) total, 1h27m (5203s) of it on #891.
- **Evidence:** [PR #896](https://github.com/wutsi/ndopify-mono/pull/896) round 1 (23:44:01Z): F1 AC7 has no
  `AC7 - …` test, F2 AC8 has no `AC8 - …` test. [PR #899](https://github.com/wutsi/ndopify-mono/pull/899) round 1
  (00:57:28Z): F1 agent renewal copy sent without a mandate (AC7/KDoc), F2 ended note on a closed/cancelled
  attested mandate with no contract (AC5), F3 AC7 has no labelled test, F4 cancelled-contract and unchanged
  number/content assertions missing although the QA note claims them (AC4, AC1), F5 new `/contracts/{id}` 401
  redirects to `/error`. [PR #900](https://github.com/wutsi/ndopify-mono/pull/900) round 1 (03:52:26Z): F1 no
  cross-tenant stop test (TEN-6), F2 AC5 per-term reminder not proven, F3 stale `ContractEndpoints` and
  `ContractAccessService` KDocs (DOC-3), F4 no red → green report (TDD-1). `metrics.json` `counts.findings` and
  `stories[*].findings`; `events.log` `phase.end` handoffs #887 23:44:10Z, #890 00:57:44Z, #891 03:52:40Z.
- **Cause:** seen — the plans marked acceptance criteria covered by tests that did not assert them (AC7/AC8 labels,
  cancelled contract, per-term reminder, cross-tenant stop) or missed the pages and KDocs the change touched.
- **Proposal (Work):** in each plan's QA table, name the actual test that proves each criterion (including the
  cross-tenant and per-term cases) or say no repository test can reach it, instead of marking it covered.

### 4. Plans were inaccurate: 17 plan notes and 17 off-plan notes across the shipped stories

- **Cost:** 17 `plan` notes in 6 shipped stories (#886, #887, #890, #891, #893, #898) and 17 `off-plan` notes in 4
  (#887, #890, #891, #898); 2 plan revisions (`revises` 2), analyst 7m (478s: 308s on #891, 170s on #893);
  developer 5h16m (18980s) and three 2-round reviews.
- **Evidence:** `metrics.json` `counts.notes` plan 17 / off-plan 17, `counts.revises` 2, `time.agent_seconds.analyst`
  478. Notes and edits: #890 "Tasks 1–3 named a constructor type built in a later task, forcing a compile-driven
  reorder"; "RenewContractsJobTest expected renewal counts listed c-3 and c-4 swapped"; reviewer "two Task code
  snippets contradicted the plan's own assumptions"; #890 "Task 2 step 5: added `ndopify.contract.renew.cron` to
  `application-qa.yml` (plan omitted the file)"; #891 "StopContractRenewalEndpoint.sql lacked mandates for c-2..c-5
  so its 409 assertions would have been 403s"; #893 "Task 3 Step 1 named a stale comment … that does not exist in
  v2"; #898 "Task 1 test edit omitted two existing MandateTemplateTest tests that asserted the removed button";
  #887 "Review Focus old-copy grep matches the plan's own AC2 negative assertion". `events.log` `plan.drift` #891
  01:34:49Z (11 commits, 7 expected) and #893 06:36:25Z (6 commits, 5 expected); plan revisions `632f996d7` and
  `378009eb5`.
- **Cause:** seen — plan snippets, task order, fixture counts and file lists did not match the base: tasks were
  ordered so the code would not compile, expected counts were swapped, and existing tests and files the change
  touched were missed.
- **Proposal (Work):** before publishing, validate the plan against the base: compile its snippets in task order,
  run its grep and count expectations, and list every existing test, KDoc and QA claim the change touches.

### 5. Every presenter hit the missing Chrome channel: 7 notes across 6 stories

- **Cost:** 7 notes across 6 shipped stories — 6 `tooling` (#886, #889, #890, #891, #893, #898) and 1 `env` (#887);
  presenter 1h01m (3704s) total.
- **Evidence:** `metrics.json` notes: #886 "playwright-cli aims at the Chrome channel, opened chromium via
  PLAYWRIGHT_MCP_BROWSER=chromium"; #887 "playwright-cli defaulted to the Chrome channel with no Google Chrome
  installed, so browser calls ran with PLAYWRIGHT_MCP_BROWSER=chromium"; #889 "playwright-cli open defaults to the
  missing Chrome channel so sessions needed PLAYWRIGHT_MCP_BROWSER=chromium"; #890, #891, #893 and #898 report the
  same; `run.md` FRICTION tooling lines on all six.
- **Cause:** seen — `playwright-cli` defaults to a Chrome channel not installed on this machine, and every
  presenter works around it with `PLAYWRIGHT_MCP_BROWSER=chromium`.
- **Proposal (Kit):** make chromium the presenter's default browser — set the variable in the presenter's
  `playwright-cli` invocation or document `PLAYWRIGHT_MCP_BROWSER=chromium` in the presenter agent — so the
  workaround is not rediscovered on every demo.

### 6. Manual QA scripts could not replay on the local demo

- **Cost:** 4 presenter `plan` notes (#886, #891, #893, #898); couldn't-replay steps in 6 of 7 shipped stories
  (#886, #887, #890, #891, #893, #898); presenter 1h01m (3704s) total, 30m (1824s) on #891 alone.
- **Evidence:** `metrics.json` notes: #886 "AC2 step 3 and AC4-AC6 start on data the local demo does not serve
  (ended visit, TEST match/visit links)"; #891 "all four manual QA scripts could not replay at step 1 because the
  demo mock has no contract with auto-renewal on and serves no stop endpoint"; #893 "AC1 step 1 could not replay —
  the demo has no Customer persona or proposal e-mail link"; #898 "both QA scripts start with a Customer requesting
  a Visit from a proposal e-mail the demo does not have". `run.md` demo links: #887 couldn't replay AC2 step 2 and
  AC3 step 3, #890 couldn't replay AC5 step 1 and AC6 step 1; #889 notes AC3's mock POST answers 501; only #889
  reports no couldn't-replay.
- **Cause:** seen — the QA scripts assume demo data the local mock does not seed or serve: an ended visit, TEST
  match/visit links, an auto-renewal contract with a stop endpoint, and a Customer persona with a proposal e-mail
  link.
- **Proposal (Work):** write manual QA steps against the local demo's seeded personas and data, add the missing
  fixtures to `ndopify-demo`, or mark the TEST-only steps up front so the presenter does not try to replay them.

### 7. Targeted Maven test runs also execute the page-script tests: 3 notes in 2 stories

- **Cost:** 3 notes across 2 stories (#887 `env` + `repo`; #893 `repo`); #887 developer 1187s, #893 developer 514s.
- **Evidence:** `metrics.json` notes: #887 "narrowed mvn -Dtest run still executes npm page-script tests and fails
  on missing fixtures"; #887 "mvn -Pfast test with -Dtest also runs page-script-tests whose fixtures need every
  template test"; #893 "mvn -Pfast test -Dtest=… in a fresh worktree also runs page-script-tests whose fixtures the
  filtered run did not generate, so targeted runs used surefire:test and node --test filters". Root `AGENTS.md`
  *Build & Test Commands* advises `mvn -Pfast test -Dtest='FooTest'`; `.agents/project-profile.yaml` `verify.fast`
  is `mvn -Pfast -pl {path} -am test -Dtest='{tests}' -Dsurefire.failIfNoSpecifiedTests=false`.
- **Cause:** seen — the documented targeted command still triggers the bound npm page-script tests, which need
  fixtures the filtered run did not generate; the working alternative (`surefire:test` plus `node --test` filters)
  is not in the instructions.
- **Proposal (Work):** change the targeted-run guidance in `AGENTS.md` and `verify.fast` to run `surefire:test` and
  the page-script tests separately (or skip the npm goal when `-Dtest` is set).

### 8. `demo.py` prototype/open lacks the page id and JavaScript-off option: 3 kit notes in 3 stories

- **Cost:** 3 `kit` notes across 3 stories (#887, #889, #890); presenter 1h01m (3704s) across the sprint.
- **Evidence:** `metrics.json` notes: #887 "demo.py prototype cannot open the plan's visit.html?id=7004, so the
  prototype images show the default 7001 page"; #889 "demo.py open has no JavaScript-off option so AC2's session
  config was edited to set javaScriptEnabled false"; #890 "demo.py prototype takes a path only, so partner-central
  prototype rendered its locked default page".
- **Cause:** seen — `demo.py` prototype/open takes no page id/query and no JavaScript-off flag, so prototype
  screenshots render the wrong default page unless the session config is edited by hand.
- **Proposal (Kit):** extend `kit/scripts/demo.py` `prototype` and `open` to accept the prototype page/query and a
  JavaScript-off flag.

## Recommendations

1. Validate each plan against the base before publishing: compile its snippets in task order, run its counts and
   greps, and name every existing test, KDoc and QA claim the change touches (Work; findings 1, 3, 4).
2. Run a one-chain queue as a serial (1–2 lane) sprint, or add independent Ready stories to fill the lanes
   (Process; finding 2).
3. Write manual QA steps against the local demo's seeded personas and data, or add the missing fixtures to the
   demo, and mark TEST-only steps up front (Work; finding 6).
4. Make the presenter default to chromium and extend `demo.py` prototype/open with the page/query and a
   JavaScript-off flag (Kit; findings 5, 8).
5. Change the targeted-run guidance and `verify.fast` so `-Dtest` does not trigger page-script tests, or document
   `surefire:test` plus `node --test` (Work; finding 7).

## Open questions

- #886's kit note says its closed PR #892 and Ready board state from the earlier plan gate needed the sprint log to
  understand: should a dropped gate close its PR, branch and worktree and reset the board card?
- The reviewer noted on PR #899 that PRD-007 §10 and #890's story say no glossary exists though the profile sets
  `GLOSSARY.md`: should the PRD and story be corrected?
- Maven Central 429s on #889 and #890, two stalled local `mvn` runs on #891, and `mvn -q` hanging on the page-script
  goal (#891): transient external flakiness, or the same page-script bind as finding 7?

<sub>retro-sprint · deepseek/deepseek-flash · via OpenCode · from events.log and metrics.json</sub>
