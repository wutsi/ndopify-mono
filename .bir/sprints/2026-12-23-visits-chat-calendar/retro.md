# Retro — 2026-12-23-visits-chat-calendar

2026-12-23, 17:34–20:32 UTC; 4 lanes; 4 shipped / 0 dropped / 0 skipped / 0 left; wall 2h57m, active 2h57m, stopped 0m.

## In short

#869 took 2h10m and kept its dependent #871 waiting the whole time; lanes ran at 47% use.
Plans were the main friction: 8 plan notes, 7 off-plan notes, and 2 drift revisions.
The one change worth making: serialize full server verify runs across lanes so a blocking story finishes sooner.

## Where the time went

| | Time |
|---|---|
| agents (by agent) | developer 4h56m · reviewer 31m · presenter 24m · deployer 12m · analyst 8m |
| your gates | 0m |
| waiting for a lane (by cause) | #869 2h10m |
| merge queue | 25m |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| #860 | shipped | 1h45m | 1h44m | 0m | 0m | 1 | 1 | 0 | 0 | 9 |
| #869 | shipped | 2h10m | 2h09m | 0m | 0m | 1 | 0 | 0 | 0 | 4 |
| #871 | shipped | 46m | 46m | 0m | 2h10m | 1 | 1 | 0 | 0 | 5 |
| #878 | shipped | 1h33m | 1h32m | 0m | 0m | 1 | 0 | 0 | 0 | 3 |

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| plan | 8 | Missing test assertions and fixtures, prototype deltas, QA scripts the mock cannot replay |
| off-plan | 7 | Test fixtures and extra tests, prototype outcome switches, historical samples, README clause |
| tooling | 3 | `gh pr checks` (transient GraphQL EOF, 120 s tool timeout), Playwright Chrome channel |
| env | 2 | Concurrent full-verify timeouts, Playwright Chrome channel default |
| repo | 1 | `home.js` countdown interval keeps jsdom alive |

Findings by category: nothing reported.

## Findings

### 1. #869 took 2h10m, #871 waited all of it, and lanes ran at 47% use

- **Cost:** #871 wait 2h10m (7824s); #869 lead 2h10m (7800s) with developer 2h03m (7391s); lane use 47% (0.4744).
- **Evidence:** [PR #882](https://github.com/wutsi/ndopify-mono/pull/882), [PR #883](https://github.com/wutsi/ndopify-mono/pull/883); `metrics.json` `wait_seconds["#869"]` 7824, `stories[869].lead_seconds` 7800, `agent_seconds.developer` 7391, `run.lane_utilization` 0.4744; `events.log` `story.wait` #871 on #869 at 17:34:26Z and `lane.assign` #871 at 19:44:50Z, after `story.shipped` #869 at 19:44:26Z.
- **Cause:** seen — #871's plan is blocked by #869, so it could not start before #869 merged; #869's developer phase alone took 2h03m. The developer's env note says the full server verify timed out twice under concurrent sprint lanes (reported).
- **Proposal (Process):** serialize full `mvn verify` runs across lanes (a `verify` lock or lower `sprint.lanes`) so a blocking server story finishes sooner.

### 2. Two demos spent 24m and #878's merge waited 21m, only to report scripts the mock cannot replay

- **Cost:** presenter 24m (1486s; #878 1263s, #860 199s); #878 merge queue 21m (1278s); demos could not replay 2 of #860's manual criteria and 3 of #878's.
- **Evidence:** [demo #860 comment](https://github.com/wutsi/ndopify-mono/issues/860#issuecomment-8005564044), [demo #878 comment](https://github.com/wutsi/ndopify-mono/issues/878#issuecomment-8005177973); `metrics.json` presenter notes: #878 QA start `/home` 404s, scripts need visit booking returning 501 and Gmail/Outlook/Yahoo; #860 QA needs a Customer visit request and requested visit card the mock does not seed; both hit the `fonts.googleapis.com` allowlist. `metrics.json` presenter 1263s/199s, `merge_queue_seconds` #878 1278.
- **Cause:** reported — the plan QA scripts assume data and services the local demo does not seed or serve, and `demo.auto` still runs the presenter before merge on a server-only story.
- **Proposal (Process):** skip the pre-merge presenter when the plan's manual QA starts on a non-web component, and have the analyst mark non-demo-replayable QA steps up front (as #869 and #871 reported in 12s each).

### 3. Plans missed tests, fixtures and prototype state in all four stories

- **Cost:** 8 plan notes and 7 off-plan notes (in 4 and 3 stories); 2 drift revisions; analyst 8m (528s: 205s + 323s).
- **Evidence:** `metrics.json` notes and `revises` 2; plan revisions 5c6dd0fcc ([plan #860](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/860-npc-confirm-a-requested-visit-on-the-home-card.md)) and 6c70d3b71 ([plan #871](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/871-server-tell-listing-and-search-mandates-apart-by-emoji-in-th.md)); #860's original plan snippet called `.size()` on jsoup `Elements` (failed Kotlin compilation) and omitted `MandateVisitTemplateTest`'s date assertion; #869's note says the PRD prototype also carried #871's emoji delta; #871's README delta had to be mapped by hand; `events.log` `plan.drift` #860 and #871 (blockers #857/#862/#869 merged off plan).
- **Cause:** seen — plans missed existing test assertions, fixture values and prototype deltas; blockers merged off plan and their commits were unexpected for dependents (some specifics are agent-reported notes).
- **Proposal (Work):** at grooming, compile the plan's test snippets and list every existing test/assertion and prototype file the change touches, with the fixture values it expects.

### 4. The watchdog called two working developers stuck four times

- **Cost:** 4 wake-ups (`wakeups` 4), all on stuck flags for #860 and #869 while both were committing.
- **Evidence:** `events.log` `run.wakeup` stuck #860, #869 at 18:25:24Z, 18:43:30Z, 19:04:39Z and stuck #869 at 19:19:46Z; the watchdog entries for both phases had empty `branch` and `worktree`; worktrees `.worktrees/860-npc-confirm-home-visit` and `.worktrees/fix-869-server-ended-mandate-chat-choices` had commits, and both developers later reported `done`.
- **Cause:** seen — a developer's first phase is started without `--branch`/`--worktree`, so the watchdog has no progress sign and classifies silence as `stuck`.
- **Proposal (Kit):** in `kit/scripts/sprint-watchdog.py` (and `ship-sprint`'s wake-up), look up the story's worktree and branch at check time, or let the root attach them once created, so silence with new commits is `alive`/`wait`, not `stuck`.

### 5. Two tooling workarounds recurred across three stories

- **Cost:** 4 notes across 3 stories: `gh pr checks` in #871 and #878, Playwright Chrome channel in #860 and #878.
- **Evidence:** `metrics.json` notes: #871 developer "`gh pr checks` without `--watch` blocked past the 120 s tool timeout"; #878 developer "`gh pr checks --watch` exited on a transient GitHub GraphQL EOF"; #878 and #860 presenters "playwright-cli defaulted to a Chrome channel absent here and needed `PLAYWRIGHT_MCP_BROWSER=chromium`".
- **Cause:** reported — the agents' commands assume a responsive `gh pr checks` and a Chrome channel this machine does not have.
- **Proposal (Kit):** document in the kit's harness/agent notes the working forms: set `PLAYWRIGHT_MCP_BROWSER=chromium` for Playwright, and wait for checks with a retryable poll that tolerates a transient GraphQL EOF and the tool timeout.

## Keep

- All 4 stories shipped with 0 gates, 0 handoffs, one review round each and 0 blocking findings; every deployment was green on attempt 1 and worktrees/branches were removed.
- Plan drift caught the unexpected commits on #860 and #871 before any developer dispatch; both revisions were short (205s and 323s).
- Deployers took 12m (767s) total, reviewers 31m (1868s), with a 25m (1523s) merge queue.

## Open questions

- Why did #869's full verify time out twice under concurrent lanes: host saturation, or the test setup? The agent note is the only evidence.
- Would bundling #869 and #871, which share prototype/test files and have a blocker edge, have removed the 2h10m wait?
- Why did #878's reviewer take 21m (1280s) when the other three reviewers took 148–261s? Was it a full verify?

<sub>ship-sprint · deepseek/deepseek-flash · via OpenCode · from events.log and metrics.json</sub>
