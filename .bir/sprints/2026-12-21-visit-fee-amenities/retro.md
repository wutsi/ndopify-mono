# Retro — 2026-12-21-visit-fee-amenities

Run 2026-12-21 15:51Z → 2026-12-21 22:32Z (6h 40m wall, 0m stopped, 6h 40m active; 24051s), 4 lanes configured (21% used; 0.2137), 4 shipped / 1 dropped / 0 skipped / 0 left; 1 gate, 3 revisions, 0 handoffs, 0 stops, 1 resume, 0 wake-ups.

## In short

What cost the most was waiting and re-review: the blocker chain `#834 → #835 → #836` and the shared `db` lock kept lane use at 21% (0.2137), while #835 alone took 2h 45m (9951s) over four review rounds and a plan gate, and #836 spent 4h 37m (16643s) waiting only to be dropped in 6m (395s).
The one change most worth making: stop plans carrying facts that go stale before they are built (concrete migration numbers, whole-folder prototype copies, exact test names, manual-QA preconditions) — plan notes hit 9 notes in 4 stories and forced 3 revisions.

## Where the time went

| | Time |
|---|---|
| agents (by agent) | developer 4h 59m (17947s) · deployer 42m (2541s) · reviewer 30m (1816s) · analyst 13m (818s) · presenter 9m (545s) |
| your gates | 5m (323s) |
| waiting for a lane (by cause) | blocked on #834 1h 51m (6660s) · blocked on #835 4h 37m (16643s) · lock:db 29m (1798s) |
| merge queue | 9m (583s) |
| stopped | 0m (0s) |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| #834 | shipped | 1h 50m | 1h 50m | 0m | 0m | 2 | 0 | 0 | 1 | 7 |
| #835 | shipped | 2h 45m | 2h 39m | 5m | 1h 51m | 4 | 1 | 0 | 6 | 13 |
| #836 | dropped | 6m | 6m | 0m | 4h 37m | 0 | 1 | 0 | 0 | 1 |
| #841 | shipped | 1h 38m | 1h 37m | 0m | 0m | 2 | 1 | 0 | 1 | 5 |
| #845 | shipped | 20m | 20m | 0m | 29m | 1 | 0 | 0 | 0 | 5 |

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| plan | 9 | 4 stories: #834, #835, #836, #841 |
| tooling | 8 | 3 stories: #834, #835, #845 |
| off-plan | 6 | 3 stories: #834, #835, #841 |
| env | 4 | #835 only |
| repo | 4 | 3 stories: #834, #835, #845 |

Findings by category: plan 1 · quality 2 · readiness 4 · testing 1.

## Findings

### 1. #835 took 2h 45m and four review rounds

- **Cost:** lead 9951s (2h 45m), the longest shipped lead; developer 6303s, reviewer 935s, analyst 108s, gate 323s; 4 review rounds, 1 plan revision, findings plan 1 / quality 1 / readiness 4 and 13 notes.
- **Evidence:** [PR #843](https://github.com/wutsi/ndopify-mono/pull/843) reviews — Round 1 asked for the glossary-term proposal in the PR body and fresh prototype comments and KDoc (`MandateListingPublication`, `MatchPage`); Round 2 caught a missing flash on POST to a published listing (`MandateVisitFeeController`) plus an unused `sale` parameter; Round 3 caught a stale CSS comment (`home.css:870`); Round 4 approved. Gate opened 18:27:29Z and answered 18:32:52Z (`events.log`). [Plan](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/835-server-partner-central-move-the-visit-fee-from-the-contract.md) history: `ee4faf2b1` → `5ed433763`.
- **Cause:** seen — moving the fee left references and comments behind across prototypes, KDoc and CSS, and one refusal path (published listing) went unflagged; the plan also asked to edit `GLOSSARY.md`, which the rules forbid, so the reviewer gated on it first.
- **Proposal (Work):** in the plan's move-a-field steps, add a single references-to-update sweep (prototype comments, KDoc, CSS headers) and a contract-fee refusal-path check; keep the glossary term as proposed text for the user.

### 2. #836 waited 4h 37m and was dropped in 6m on an unticked manual QA item

- **Cost:** wait 16643s (4h 37m); lead 395s (6m); analyst 355s; developer 25s; dropped.
- **Evidence:** `events.log` `story.wait` #836 on #835, then `story.dropped` at 20:35:56Z: `plan Task 0 precondition unmet: #835's AC8 QA item is unticked on TEST`; `unblock: tick #835's AC8 QA item on TEST, then ship 836`. [Issue #835](https://github.com/wutsi/ndopify-mono/issues/835) QA still reads `- [ ] AC8 — After the deployment, every mandate has the fee its contract had (manual)`; the issue is closed In Testing. [Plan #836](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/836-server-dto-drop-the-visit-fee-from-the-contract.md) Task 0 says no code change until that box is ticked.
- **Cause:** seen — the queue treats a closed blocker as unblocked, but #836's plan gates on a manual QA item the deployer never ticks (and must not tick).
- **Proposal (Process):** keep a story whose plan depends on a manual QA item out of the queue (or let it wait) until that QA item is ticked, instead of dispatching it and dropping it after the wait.

### 3. In practice one lane ran: blocker chain and `db` lock

- **Cost:** lane utilisation 0.2137 (21%) over 24051s; waits 6660s (1h 51m) on #834, 16643s (4h 37m) on #835, 1798s (29m) on lock:db.
- **Evidence:** `run.md` Components column is all eight components for every story; `events.log` has `lane.assign ... locks="db"` for #834, #835, #836, #841 and #845; #845 arrived at 21:41:32Z with `story.wait on="lock:db"` and took lane A at 22:11:30Z. The queue chain was #834 → #835 → #836.
- **Cause:** seen — the blocker chain serialised three stories, and every plan's paths (for example `docs/prototype/server/telegram-onboarding/` outside every component, or `dto` with all dependents) mapped to all components, so every story also needed server's `db` lock; only #845's wait was actually on `lock:db`.
- **Proposal (Kit):** `kit/skills/ship-sprint/SKILL.md` *Plan components* — do not expand a non-code path outside components (such as `docs/prototype/…`) to every component; map it to the owning component (or ignore it for locks) so a prototype-only change does not take `server`'s `db` lock.

### 4. Plans carried details that went stale before implementation

- **Cost:** 9 plan notes in 4 stories (#834, #835, #836, #841); 3 revisions; analyst 818s (13m); 13 notes on #835 alone.
- **Evidence:** plan histories on `bir`: #835 `ee4faf2b1` → `5ed433763`, #836 `7426abadd` → `60c24d4ee`, #841 `c2b963710` → `3ee582bb3`. Reported notes — #835 Global Constraints named a concrete migration version that moved when #834 merged; #836's plan predated #835's merge and had stale files, KDoc notes and a `gh issue view --json` precondition check against GHB-2; #841's test names used `;` and `/` that Kotlin backtick methods reject, and its base/migration head went stale; #834's Task 2 copy broke four out-of-scope tests; #835's Task 4 Step 5 named the root `mandate/contract.html` while `v2/` also carried the delta; #841's Task 6 omitted the `TelegramWebhookRegistrationTest` menu assertion and expected a 48 h + 1 ms boundary MySQL DATETIME cannot hold.
- **Cause:** reported with seen plan revisions — plans written before blockers merge and naming concrete versions, folders and test names drift; the drift check revises code-tied sections but not every prose, fixture or precondition detail.
- **Proposal (Work):** plan-writing checklist — use “next free migration version at implementation”, prototype deltas by state rather than whole folders, Kotlin-safe `@DisplayName` test names, and re-verify precondition commands/KDoc/fixtures when a plan is revised.

### 5. #841 took 1h 38m over two review rounds and a drift revision

- **Cost:** lead 5901s (1h 38m); developer 5002s, analyst 355s, reviewer 290s, presenter 25s, deployer 201s; 2 review rounds, 1 revision, testing finding 1, notes 5.
- **Evidence:** [PR #846](https://github.com/wutsi/ndopify-mono/pull/846) Round 1 requested changes with a testing finding: untested new branches in `PhotoUploadService.kt:114,229,108` (the `PHOTO_UPLOAD` restart action, the locked-write `NotEligible` outcome, the unverified `onAction` guard) and two stale KDoc notes; Round 2 approved after `9ad5bb4e8`. `events.log` records `plan.drift` with `revise=yes` at 20:36:47Z before implementation; [plan](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/prd/004-telegram-property-onboarding/plans/841-server-add-photos-to-a-draft-listing-from-the-chat.md) history `c2b963710` → `3ee582bb3`.
- **Cause:** seen (review) and reported (notes) — the plan's action branches and Kotlin-safe test naming were not fully pinned, and the plan drifted while #834/#835 merged.
- **Proposal (Work):** list every new service/action branch in the plan's test list and use `@DisplayName` for strings Kotlin method names reject.

### 6. #834 took 1h 50m and two review rounds for a dead test helper

- **Cost:** lead 6635s (1h 50m); developer 5948s, reviewer 416s, presenter 19s, deployer 218s; 2 review rounds, quality finding 1, notes 7.
- **Evidence:** [PR #842](https://github.com/wutsi/ndopify-mono/pull/842) Round 1 F1 (quality:1): dead test helper (`accessChoices` never used; `amenityButtons` `access` parameter always false, YAGNI-2) plus a doubled-parenthesis note; Round 2 approved after `ec9e93c3e`. Reported plan note: Task 2's recap/picker copy changes broke four out-of-scope conversation/sale tests until Tasks 3 and 5.
- **Cause:** seen — the test refactor left dead helper code and a typo, caught in review; the plan's copy changes broke out-of-scope tests.
- **Proposal (Work):** have the plan name the shared test helper before coding and run the out-of-scope conversation/sale tests when changing copy.

### 7. Tooling and environment friction hit three stories

- **Cost:** 8 tooling notes in 3 stories (#834, #835, #845); 4 env notes in #835.
- **Evidence:** reported notes — Playwright's default Chrome/Chromium-1259 absent in both presenter runs (#835, #845), needing `PLAYWRIGHT_MCP_EXECUTABLE_PATH` pointed at cached Chromium-1255; `gh` CLI limits (no path args or `--stat` on `gh pr diff`, `gh run view --log` prints no lines, polling reported a run pending for 30 minutes though all 8 runs finished by 20:00:38Z, `gh issue edit` failing from a non-git cwd); `gh-board.sh snapshot` failing outside the git checkout; an empty non-round COMMENTED review on the head when resuming. Env notes: `ndopify-server-pr` checks took about 18 minutes and 16m 32s; `ndopify-web-pr` failed on a Maven Central 429 and passed on rerun; local main diverged from `origin/main`.
- **Cause:** reported — recurring machine/tooling papercuts rather than code failures.
- **Proposal (Kit):** capture the workarounds in the kit: `kit/agents/presenter.md` (and `harnesses.md`) name the cached Chromium path for Playwright, `kit/agents/deployer.md` / `reviewer.md` prefer `gh api` for run checks/logs and `git -C`, and `gh-board.sh` resolve the git root itself.

### 8. Off-plan and repo notes: workarounds forced by repo and plan assumptions

- **Cost:** 6 off-plan notes in 3 stories (#834, #835, #841); 4 repo notes in 3 stories (#834, #835, #845).
- **Evidence:** off-plan — #834 inserted the AC8 legacy draft in-test via `draftDao.save` instead of leaking a shared-fixture row, and moved a colon-bearing test name to `@DisplayName`; #835 left `GLOSSARY.md` to the user and also updated the `v2` prototype baseline; #841 aged a fixture by 48 h + 60 s instead of 48 h + 1 ms because MySQL DATETIME drops sub-second precision (the 1 ms boundary lives in `PhotoUploadServiceTest`). Repo — Kotlin/JVM rejects `:` in backtick test method names; the main checkout was 131 commits behind `origin/main`; `mvn -Pfast -Dtest=<one template test>` still runs the page-script suite and fails on fixtures other tests write; `mvn -Pfast ... test` still runs the frontend plugin's `npm ci` and asset build.
- **Cause:** reported — plan steps and local commands did not match repo/tool behaviour.
- **Proposal (Work):** fold these into the module testing conventions / plan checklist: Kotlin-safe test names via `@DisplayName`, MySQL DATETIME precision in expiry fixtures, isolated fixture rows, and the real side effects of `mvn -Pfast` in partner-central.

## Keep

- The review and ship pipeline was clean: 4 stories shipped and deployed, 0 handoffs, 0 stops, 0 wake-ups, 0 anomalies and 0 unparsed lines in `metrics.json`; merge queue 583s total.
- Demos worked where there was UI: #835 and #845 posted demo comments; server-only #834 and #841 correctly reported nothing to demo (presenter total 545s).
- Plan drift and the user gate kept plans current: 3 revisions, gate answered in 323s (5m). #845 went from queue to In Testing in 20m (1234s) with one review round and no findings.

## Open questions

- Should `docs/prototype/<component>/` paths trigger every component in *Plan components* and therefore the `db` lock, or map to / be ignored for the component they mirror?
- Should a story gated by a plan's manual-QA precondition be kept out of the Ready queue until the QA item is ticked, rather than being dispatched and dropped?
- Are the Playwright/`gh`/`gh-board.sh`/stale-checkout workarounds worth encoding in the kit, or should each project's profile note them?

<sub>retro-sprint · deepseek/deepseek-flash · via OpenCode · from events.log and metrics.json</sub>
