# Sprint 2026-12-24

Resume: ship-sprint --resume 2026-12-24-visit-fee-and-renewal; deployer #889 (merge, session ses_d5574abf1ffeP6yV9oDOSrPBri); waiting: #890, #891, #893, #898; merges: 897; skipped: #888 (epic — 0/3 children closed)
Ids: none
Lanes: 0 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 886 | - | npc, web: hide the visit fee from the agent and public pages | - | demo, partner-central, web | no blocker, priority unset |
| 887 | - | npc: move cancelling a visit to the danger zone on the visit page | - | partner-central | blocked by #886, priority unset |
| 889 | - | dto, npc, server: auto-renewal is chosen at contract send and written in the contract | #888 | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #886, priority unset |
| 890 | - | dto, esignature, npc, server: a signed contract renews at its end date and shows its renewal history | #888 | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #886, #889, priority unset |
| 891 | - | dto, esignature, npc, server: the agent or the customer stops the next renewal before the end date | #888 | dto, web-core, server, cli, demo, partner-central, esignature, web | blocked by #886, #889, #890, priority unset |
| 893 | - | npc: the requested visit card on the home page shows two CTAs while its form is open | #860 | partner-central | blocked by #887, #891, #889, #886, priority unset |
| 898 | - | npc: remove the "Confirmer" button from the requested visit on a mandate page | - | partner-central | added mid-run — blocked by #890, #891, #893, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|
| 897 | #889 | 2026-12-24T23:58:54Z |

## Progress

| # | Status | PR | Phase | Outcome | QA left | Notes |
|---|---|---|---|---|---|---|
| 886 | In Testing | 895 | merge | deployed (attempt 1/1 green: partner-central, web, demo); worktree+branch removed; issue closed; demo https://github.com/wutsi/ndopify-mono/issues/886#issuecomment-8049437462 (couldn't replay: AC2 step 3, AC4 step 1, AC5 step 1, AC6 step 1) | AC1, AC2, AC3, AC4, AC5, AC6 (manual) | FRICTION kit: re-implemented #886 after plan gate fix on main; FRICTION plan: review-focus sweep matches pre-existing visit-feedback and out-of-scope MVP deck; FRICTION plan: demo data gaps; FRICTION tooling: playwright-cli Chrome channel fallback |
| 887 | In Testing | 896 | merge | deployed (attempt 1/1 green: partner-central); worktree+branch removed; issue closed; demo https://github.com/wutsi/ndopify-mono/issues/887#issuecomment-8050269498 (couldn't replay: AC2 step 2, AC3 step 3; prototype images show 7001; fonts.googleapis.com blocked) | AC1, AC2, AC3, AC5 (manual) | FRICTION plan: old-copy grep matches plan's own AC2 negative assertion; FRICTION env: narrowed mvn -Dtest still runs npm page-script tests; FRICTION plan: AC7/AC8 QA notes mark covered while describing PR checks; FRICTION repo: mvn -Pfast test with -Dtest also runs page-script-tests; FRICTION env: playwright-cli Chrome channel fallback; FRICTION kit: demo.py prototype cannot open visit.html?id=7004; OFF_PLAN Task 1 Step 1 AC2 negative assertion; OFF_PLAN Task 3 Step 2 visit.css comment |
| 889 | In review | 897 | merge | staged: reviewer round 1 approved head b81332126 (3 non-blocking notes); demo https://github.com/wutsi/ndopify-mono/issues/889#issuecomment-8050466395 (no couldn't replay; fonts.googleapis.com blocked; AC3 ran on mock, POST request-approval 501, plan note: run on TEST); deployer merged 7938d8c, waiting deployment runs, resumed (ses_d5574abf1ffeP6yV9oDOSrPBri); plan.drift expected (1 commit from #886) | - | FRICTION env: ndopify-web-pr Maven Central 429 passed on rerun; FRICTION tooling: gh pr checks --watch GraphQL EOF, polled REST |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|---|
