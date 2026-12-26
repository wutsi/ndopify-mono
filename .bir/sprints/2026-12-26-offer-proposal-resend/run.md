# Sprint 2026-12-26

Resume: none — sprint complete (3 shipped, 0 dropped, 0 skipped; merge queue and verify queue empty)
Ids: none
Lanes: 0 of 4 — merges: 1 at a time

| # | Lane | Title | Parent | Components | Reason in the queue |
|---|---|---|---|---|---|
| 918 | A | npc: show and make an own Buyer's Offer from its Proposal card on the Listing mandate | - | partner-central | no blocker, priority unset |
| 919 | A | npc: send an Offer to the Buyer in one step from its page | - | partner-central | after its blocker #918, priority unset |
| 920 | A | server, npc: an Offer's e-mail that fails is sent again, by the system or by the Agent | - | dto,web-core,server,cli,demo,partner-central,esignature,web | after its blockers #918, #919, priority unset |

## Merge queue

| PR | Story | Staged at |
|---|---|---|

## Verify queue

| Story | Shipped at |
|---|---|

## Progress

| # | Status | PR | Phase | Outcome | Verified | QA left | Notes |
|---|---|---|---|---|---|---|---|
| 918 | In Testing | 921 | verify | done | sandbox: 0 pass, 0 fail, 1 not verified | AC4 (not verified), 5 Decided (user confirms) | merged PR #921, deployment run 51998854429@1 green; worktree & local branch removed; 9 criteria covered by tests not rerun; AC4 steps 1-2 passed on sandbox, step 3 blocked by mock 501 SANDBOX_NOT_IMPLEMENTED; test env not configured; tester comment https://github.com/wutsi/ndopify-mono/issues/918#issuecomment-8101784917 |
| 919 | In Testing | 922 | verify | done | sandbox: 1 pass, 0 fail, 2 not verified | AC2, AC4 (not verified) | merged PR #922, deployment run 52000906482 attempt 1 green; worktree & branch removed; 3 criteria covered by tests not rerun (AC3, AC5, AC6); tester comment https://github.com/wutsi/ndopify-mono/issues/919#issuecomment-8102167445 |
| 920 | In Testing | 923 | verify | done | sandbox: 1 pass, 0 fail, 1 not verified | AC2 (not verified) | merged PR #923; 8 deployment runs green attempt 1; worktree & branch removed; 7 criteria covered by tests not rerun; AC1 ticked, AC2 not verified (sandbox serves no Offer awaiting the Owner); environment sandbox @ 3c22b843e87dd987745c6491514b7012281962e7; tester comment https://github.com/wutsi/ndopify-mono/issues/920#issuecomment-8104005629 |

## Open gates

| # | Agent | Session | Gate | Questions | Answers so far |
|---|---|---|---|---|---|
