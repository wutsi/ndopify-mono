# Retro — 2026-12-22-telegram-chat-and-email

2026-12-22 to 2026-12-23; 4 lanes; 10 shipped / 0 dropped / 0 skipped / 0 left; wall 17h57m, active 17h57m.

## In short

The 6h54m wait on #865's PROD-confirmation gate and the `lock:db` serialization (8h06m waiting, 16% lane use) cost
the most elapsed time; five plan revisions cost the analyst 50m.
The one change worth making: split the `db` test lock (per-lane schema and GreenMail port) so server stories can
actually use the lanes, and capture the PROD-confirmation gate before the run goes unattended.

## Where the time went

| | Time |
|---|---|
| agents (by agent) | developer 8h11m · reviewer 2h19m · presenter 32m · deployer 50m · analyst 50m |
| your gates | 6h54m |
| waiting for a lane (by cause) | #851 11h32m · lock:db 8h06m · #856 5h24m · #857 29m |
| merge queue | 51m |
| stopped | 0m |

| Story | Outcome | Lead | Agents | Gates | Wait | Rounds | Revisions | Handoffs | Findings | Notes |
|---|---|---|---|---|---|---|---|---|---|---|
| #851 | shipped | 58m | 58m | 0m | 0m | 1 | 0 | 0 | 0 | 3 |
| #852 | shipped | 57m | 44m | 0m | 1h55m | 1 | 1 | 0 | 0 | 2 |
| #853 | shipped | 1h45m | 1h44m | 0m | 3h27m | 1 | 1 | 0 | 0 | 5 |
| #854 | shipped | 3h36m | 3h35m | 0m | 6h08m | 1 | 1 | 0 | 0 | 6 |
| #856 | shipped | 1h07m | 1h06m | 0m | 54m | 1 | 0 | 0 | 0 | 6 |
| #857 | shipped | 28m | 28m | 0m | 0m | 1 | 0 | 0 | 0 | 6 |
| #858 | shipped | 1h01m | 45m | 0m | 1h58m | 1 | 0 | 0 | 0 | 4 |
| #861 | shipped | 1h42m | 1h41m | 0m | 3h26m | 1 | 1 | 0 | 0 | 5 |
| #862 | shipped | 27m | 27m | 0m | 29m | 1 | 1 | 0 | 0 | 8 |
| #865 | shipped | 8h08m | 1h12m | 6h54m | 7h11m | 1 | 0 | 0 | 0 | 3 |

## What the agents reported

| Kind | Count | Notes |
|---|---|---|
| plan | 16 | Missed test files, mismatched assumptions, stale prototypes, QA scripts that cannot replay on the mock |
| off-plan | 10 | Test names, extra prototype JS, reloading a detached mandate, a dedicated V58 database, multipart mail body helper |
| env | 7 | 16–18-minute build checks, host stalls, missing `TELEGRAM_BOT_USERNAME`, GitHub refusing self-approval |
| tooling | 7 | Playwright Chrome/channel setup (5 notes), `-Pfast` page-script fixtures, a `gh pr merge` timeout |
| repo | 6 | Slow or flaky tests, stale local `main`, standing-prototype JS, demo home path |
| kit | 2 | PRD prototype tip already carried later deltas; revise playbook unclear about merged blockers |

Findings by category: nothing reported.

## Findings

### 1. #865 waited 6h54m on the user's PROD confirmation

- **Cost:** 6h54m gate time (24893s); #865 lead 8h08m.
- **Evidence:** [plan](https://github.com/wutsi/ndopify-mono/blob/bir/.bir/plans/865-server-drop-the-legacy-e-mail-conversation-table-and-columns.md) Global Constraints merge gate; [PR #874](https://github.com/wutsi/ndopify-mono/pull/874); `metrics.json` `gate_seconds` 24893, gates `[question, answered, 24893]`.
- **Cause:** seen — the destructive schema drop required the user to confirm #856 was live in PROD; the deployer opened the question at 04:54 UTC and the answer came at 11:49 UTC.
- **Proposal (Process):** collect the PROD confirmation before starting a sprint that contains a merge-gated destructive story, or pause such a story in the queue until the user is present to answer.

### 2. Four lanes ran at 16% use because `lock:db` serialized the server stories

- **Cost:** lane use 16% (0.1617); waits: `lock:db` 8h06m, `#851` 11h32m, `#856` 5h24m, `#857` 29m.
- **Evidence:** `.agents/project-profile.yaml` `locks.db` (shared MySQL schema and GreenMail port 3025); `metrics.json` `lane_utilization`, `wait_seconds`; stories #853, #854, #861, #862, #865 all serialized on `db`.
- **Cause:** seen — the profile defines one `db` lock, so only one server story can verify at a time even when four lanes are free.
- **Proposal (Process):** give each lane its own test schema and GreenMail port (or set `sprint.lanes: 1` for all-server queues so orchestration matches reality).

### 3. Five of ten stories needed a plan revision

- **Cost:** 5 plan revisions; analyst 50m (3054s); 16 plan notes and 10 off-plan notes.
- **Evidence:** `metrics.json` `revises: 5`, stories #852, #853, #854, #861, #862 each have `revises: 1`; notes for #851/#857/#856 record off-plan deviations that triggered drift in dependents.
- **Cause:** seen — blockers merged with off-plan deviations (test-name differences, extra prototype JS, injectable services), then `plan.drift` treated their commits as unexpected for dependents.
- **Proposal (Kit):** in `kit/skills/story/plan-drift.md`, treat test-name-only and label-only `OFF_PLAN` entries as expected (or require exact test names in the plan at grooming) so cosmetic deviations do not force an analyst revision.

### 4. Presenter scripts could not replay on the local demo in five stories

- **Cost:** presenter 32m (1928s); 5 of 10 stories have presenter plan notes (#856, #857, #858, #861, #862).
- **Evidence:** `metrics.json` presenter notes for those stories: TEST mailboxes, visit booking returning 501 in the mock, `/home` returning 404 (home is `/`), no requested visit, no accepted own Buyer's Proposal card, no proposal e-mail link.
- **Cause:** reported — the plan QA scripts assume TEST data/flows that the local mock does not serve.
- **Proposal (Work):** make the analyst write QA scripts against the demo's existing seed/data and routes, and mark TEST-only steps as not demo-replayable.

### 5. Every presenter hit the same Playwright browser setup failure

- **Cost:** 5 of 7 tooling notes; presenter 32m (1928s).
- **Evidence:** `metrics.json` tooling notes in #856, #857, #858, #861, #862: default Chrome/channel missing, fixed with `PLAYWRIGHT_MCP_BROWSER=chromium`, `install-browser chromium`, or `PLAYWRIGHT_MCP_EXECUTABLE_PATH`; blocked `https://fonts.googleapis.com` noted on several demos.
- **Cause:** reported — the local Playwright setup is not pinned in the project profile, so each presenter rediscovers the browser channel.
- **Proposal (Process):** put the Playwright browser/channel environment and `https://fonts.googleapis.com` in `demo.before` / `demo.origins` in `.agents/project-profile.yaml`.

### 6. Two kit notes point at gaps in the analyst's revise playbook

- **Cost:** 2 kit notes; analyst 50m (3054s) total across five revisions.
- **Evidence:** `metrics.json` kit notes: #852 "shared PRD prototype already carried #853/#854 deltas so Task 1 had to exclude them explicitly"; #862 "revise playbook leaves open whether a merged blocker stays in Builds on and blockedBy".
- **Cause:** reported — the analyst had to invent how to handle a later-delta PRD prototype and a merged blocker during revision.
- **Proposal (Kit):** in the analyst plan/revise playbook, state that only the story's delta is folded from the PRD prototype (pin the prototype commit) and state whether a merged blocker stays in `Builds on`/`blockedBy`.

### 7. #852's reviewer phase is orphaned in the events log

- **Cost:** 2 anomalies; #852's reviewer phase is missing from its story phases and agent totals.
- **Evidence:** `metrics.json` anomalies: "#852 reviewer session ses_d608a89ffe2pMx2xIG8gewFo ended without a phase.start" and "#852 reviewer session ses_d608aed89ffe2pMx2xIG8gewFo has no phase.end".
- **Cause:** seen — a `phase.end` was logged with a mistyped session id, so the retro cannot pair it with its `phase.start`.
- **Proposal (Kit):** make `kit/scripts/sprint-log.sh` reject a `phase.end` whose session has no open `phase.start`, or warn on the mismatch.

## Keep

- 10/10 stories shipped, 0 dropped, 0 skipped, 0 left; every story passed review in one round with 0 findings and 0 handoffs.
- Every deployment succeeded on attempt 1; 0 stops, 0 resumes, 0 wake-ups.

## Open questions

- Can the `db` lock be split into per-lane MySQL schemas and GreenMail ports without making endpoint tests flaky?
- Should remaining QA items (AC1 on #861/#865; AC1–AC3 etc. on the others) be ticked only after the user's manual verification, even when a card was moved to Done?
- Which of the six presenter plan-note scripts should be rewritten for the mock versus declared TEST-only up front?

<sub>ship-sprint · deepseek/deepseek-flash · via OpenCode · from events.log and metrics.json</sub>
